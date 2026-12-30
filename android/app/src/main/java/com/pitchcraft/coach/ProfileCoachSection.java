package com.pitchcraft.coach;

import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Coach K context + call bridge for Profile/Learn/Create.
 * Split out of ProfileHub (Phase 6 god-file split, 2026-12-23) with no
 * behaviour change: ProfileHub keeps a delegating method with the same
 * name/signature, and this section instance lives as long as the hub, so
 * gate/busy state lifetime is unchanged.
 */
final class ProfileCoachSection {
    private final MainActivity a;
    // Stateless apart from the activity reference (tokens live in the
    // secrets store, the retry gate is per-ask), so a second instance
    // beside MainActivity's is safe and keeps this fix out of the shell.
    private final CoachBridge coachBridge;

    ProfileCoachSection(MainActivity activity) {
        this.a = activity;
        this.coachBridge = new CoachBridge(activity);
    }

    /** A Coach tool card: kicker, serif line, one supporting sentence, optional photo strip. */
    private boolean coachBusy;

    /** Replaces the host content with one shared state card, or clears it when kind is null. */
    private void showCoachState(LinearLayout host, String kind, String title, String detail, String retryLabel, Runnable retry) {
        host.removeAllViews();
        if (kind == null) return;
        host.addView(TrequoUi.stateCard(a, kind, title, detail, retryLabel, retry));
    }

    /**
     * Real network request: shows loading, then either the reply or an error card. On failure the previous valid reply
     * stays on screen. The retry repeats the prompt, mode and context captured at the original tap, not the field contents.
     */
    private void askCoachInto(LinearLayout host, TextView response, String prompt, String mode, String context) {
        if (coachBusy) return;
        coachBusy = true;
        showCoachState(host, "loading", "Asking Coach K", "This needs a network connection.", null, null);
        a.submitWorker(() -> {
            try {
                String reply = coachBridge.askMode(mode, context, prompt);
                a.store.put("coach.last", reply);
                a.runOnUiThread(() -> {
                    coachBusy = false;
                    response.setText(reply);
                    showCoachState(host, null, null, null, null, null);
                });
            } catch (Exception e) {
                String message = e.getMessage() == null ? "No details were returned." : e.getMessage();
                a.runOnUiThread(() -> {
                    coachBusy = false;
                    showCoachState(host, "error", "Coach K could not answer", message + " Your previous reply is kept above.",
                            "Try again", () -> askCoachInto(host, response, prompt, mode, context));
                });
            }
        });
    }

    /** Placeholder under RESPONSE before any answer exists. Matches what buildCoachContext sends. */
    String buildCoachContext() {
        CoachContextBuilder.Inputs in = new CoachContextBuilder.Inputs();
        in.lessonCount = a.curriculum.lessonCount();
        in.mastered = a.snapshotProgress().mastered;
        in.shareNotes = "1".equals(a.store.get(ProfileHub.COACH_SHARE_KEY, "0"));
        String contextLesson = a.lessonId == null ? a.store.get("active.lesson", "") : a.lessonId;
        if (!contextLesson.isEmpty()) {
            JSONObject lesson = a.curriculum.lesson(contextLesson);
            if (lesson != null) in.currentLessonTitle = lesson.optString("title");
            in.lessonAnswer = a.store.get("answer." + contextLesson, "");
            JSONObject contextTrack = a.curriculum.findTrackForLesson(contextLesson);
            if (contextTrack != null) in.currentTrackName = contextTrack.optString("name");
        }
        ProfileEvidence.Summary evidence = ProfileEvidence.compute(a.curriculum.tracks(), new StoreKeyValue(a.store));
        in.quizzedLessons = evidence.quizzed;
        for (ProfileEvidence.Track track : evidence.tracks) {
            for (String name : track.revisit) if (in.revisitLessons.size() < 3) in.revisitLessons.add(name);
        }
        if (in.shareNotes) {
            GameModelStore model = GameModelStore.peek(a.store);
            in.gameModelBuild = model.areaText("build");
            in.gameModelAttack = model.areaText("attack");
            in.gameModelDefence = model.areaText("defence");
            in.gameModelTransitions = model.areaText("transitions");
            in.sessionObjective = a.store.get("session.objective", "");
        }
        in.matchEventCount = a.store.getArray("match.events").length();
        in.notebookCount = a.store.getArray("notebook.entries").length();
        return CoachContextBuilder.build(in);
    }

    static String clip(String value, int limit) {
        return value.length() <= limit ? value : value.substring(0, limit);
    }

    String recentArray(String key, int limit) {
        JSONArray source = a.store.getArray(key);
        JSONArray recent = new JSONArray();
        for (int i = Math.max(0, source.length() - limit); i < source.length(); i++) recent.put(source.opt(i));
        return recent.toString();
    }

    String modeName(String label) {
        switch (label) {
            case "Analyst": return "analyst";
            case "Challenger": return "challenger";
            case "Session Designer": return "session-designer";
            case "Scout": return "scout";
            case "Game Model Mentor": return "game-model";
            case "Performance Mentor": return "performance-mentor";
            case "Reflective Coach": return "reflective-coach";
            default: return "tutor";
        }
    }

    void callCoach(String question, String mode, ReplyCallback callback) {
        callCoach(question, mode, callback, error -> a.toastError("Coach K unavailable: " + error.getMessage()));
    }

    void callCoach(String question, String mode, ReplyCallback callback, CoachFailureCallback failureCallback) {
        a.submitWorker(() -> {
            try {
                String reply = coachBridge.askMode(mode, buildCoachContext(), question);
                a.runOnUiThread(() -> callback.onReply(reply));
            } catch (Exception e) {
                a.runOnUiThread(() -> failureCallback.onError(e));
            }
        });
    }

    interface ReplyCallback {
        void onReply(String reply);
    }

    interface CoachFailureCallback {
        void onError(Exception error);
    }
}
