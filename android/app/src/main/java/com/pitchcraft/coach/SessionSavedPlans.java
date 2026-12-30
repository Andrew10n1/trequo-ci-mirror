package com.pitchcraft.coach;

import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/**
 * Saved training plans list (newest first, plus archive restore/
 * export/delete), extracted from SessionDesignActivity in the CI-1135
 * god-file debt paydown. Opening a plan never overwrites another;
 * saves update only their own entry (SessionDesignStore contract).
 */
final class SessionSavedPlans {
    private final SessionDesignActivity a;

    SessionSavedPlans(SessionDesignActivity activity) {
        this.a = activity;
    }

    /* Saved sessions, newest first. Opening one never overwrites another; saves update only their own entry. */
    void paintSaved() {
        if (a.savedBox == null) return;
        a.savedBox.removeAllViews();
        if (a.restoreError != null) {
            // real error state; no retry (re-reading the same entry cannot succeed), nothing valid is wiped
            a.savedBox.addView(TrequoUi.stateCard(a, "error", "Could not reopen that session", a.restoreError, null, null));
        }
        List<JSONObject> plans = a.store.savedPlans();
        // Shared saved plans, said out loud: one list behind every
        // Plan-from-a-problem door, distinct from today's learning session.
        // Shown even when empty so the empty state explains where plans land.
        TextView savedTitle = a.text(a.getString(R.string.session_saved_title, plans.size()),
                TrequoTheme.TEXT_HEADING, SessionDesignActivity.TEXT, true);
        savedTitle.setTag("session-saved-title");
        a.savedBox.addView(savedTitle);
        TextView savedShared = a.text(a.getString(plans.isEmpty()
                        ? R.string.session_saved_empty : R.string.session_saved_shared),
                TrequoTheme.TEXT_CAPTION, SessionDesignActivity.MUTED, false);
        savedShared.setTag("session-saved-shared");
        savedShared.setPadding(0, PremiumUi.dpTruncating(a, 4), 0, PremiumUi.dpTruncating(a, 8));
        a.savedBox.addView(savedShared);
        // F-04: archived plans/reviews reachable — restore/export/delete.
        java.util.List<JSONObject> archived = a.store.archivedPlans();
        if (!archived.isEmpty() || !a.store.archivedReviews().isEmpty()) {
            a.savedBox.addView(a.text(a.getString(R.string.coaching_archive_title)
                    + " (" + archived.size() + ")", TrequoTheme.TEXT_HEADING, SessionDesignActivity.TEXT, true));
            if (archived.size() >= SessionDesignStore.MAX_ARCHIVE) {
                a.savedBox.addView(a.text(a.getString(R.string.coaching_archive_full,
                        SessionDesignStore.MAX_ARCHIVE), TrequoTheme.TEXT_CAPTION, SessionDesignActivity.MUTED, false));
            }
            for (int i = 0; i < archived.size(); i++) {
                final int index = i;
                final JSONObject ap = archived.get(i);
                JSONObject ain = ap.optJSONObject("input");
                String aproblem = ain == null ? "Session" : ain.optString("problem", "Session");
                a.savedBox.addView(a.text(aproblem, TrequoTheme.TEXT_BODY, SessionDesignActivity.TEXT, false));
                a.savedBox.addView(a.button(a.getString(R.string.coaching_restore), () -> {
                    if (!a.store.restoreArchivedPlan(index)) {
                        a.restoreError = a.getString(R.string.coaching_restore_blocked);
                    }
                    paintSaved();
                }, false));
                a.savedBox.addView(a.button(a.getString(R.string.coaching_export_archived), () -> {
                    android.content.Intent send = new android.content.Intent(
                            android.content.Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(android.content.Intent.EXTRA_TEXT, ap.toString());
                    a.startActivity(android.content.Intent.createChooser(send,
                            a.getString(R.string.coaching_export_archived)));
                }, false));
                TextView delPlan = a.button(a.getString(R.string.coaching_delete_archived),
                        () -> { }, false);
                final boolean[] armedPlan = {false};
                delPlan.setOnClickListener(v -> {
                    if (!armedPlan[0]) {
                        armedPlan[0] = true;
                        delPlan.setText(R.string.lint_session_delete_archived_question);
                        return;
                    }
                    a.store.deleteArchivedPlan(index);
                    paintSaved();
                });
                a.savedBox.addView(delPlan);
            }
            java.util.List<JSONObject> archivedReviews = a.store.archivedReviews();
            for (int i = 0; i < archivedReviews.size(); i++) {
                final int index = i;
                a.savedBox.addView(a.text("Review: "
                        + archivedReviews.get(i).optString("saw", ""),
                        TrequoTheme.TEXT_CAPTION, SessionDesignActivity.MUTED, false));
                a.savedBox.addView(a.button(a.getString(R.string.coaching_restore), () -> {
                    if (!a.store.restoreArchivedReview(index)) {
                        a.restoreError = a.getString(R.string.coaching_restore_blocked);
                    }
                    paintSaved();
                }, false));
                final JSONObject archivedReview = archivedReviews.get(i);
                a.savedBox.addView(a.button(a.getString(R.string.coaching_export_archived), () -> {
                    android.content.Intent send = new android.content.Intent(
                            android.content.Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(android.content.Intent.EXTRA_TEXT,
                            archivedReview.toString());
                    a.startActivity(android.content.Intent.createChooser(send,
                            a.getString(R.string.coaching_export_archived)));
                }, false));
                TextView delReview = a.button(a.getString(R.string.coaching_delete_archived),
                        () -> { }, false);
                final boolean[] armedReview = {false};
                delReview.setOnClickListener(v -> {
                    if (!armedReview[0]) {
                        armedReview[0] = true;
                        delReview.setText(R.string.lint_session_delete_archived_question);
                        return;
                    }
                    a.store.deleteArchivedReview(index);
                    paintSaved();
                });
                a.savedBox.addView(delReview);
            }
        }
        if (plans.isEmpty()) return;
        java.text.DateFormat df = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM);
        for (final JSONObject p : plans) {
            JSONObject in = p.optJSONObject("input");
            String problem = in == null ? "" : in.optString("problem", "");
            if (problem.length() > 60) problem = problem.substring(0, 57) + "...";
            int total = 0;
            JSONArray steps = p.optJSONArray("steps");
            if (steps != null) for (int i = 0; i < steps.length(); i++) total += steps.optJSONObject(i) == null ? 0 : steps.optJSONObject(i).optInt("minutes", 0);
            String label = (problem.isEmpty() ? "Session" : "\"" + problem + "\"")
                    + " · " + total + " min · " + df.format(new java.util.Date(p.optLong("at", 0)));
            if (p.optBoolean("imported", false)) label += " · from review";
            TextView row = a.text(label, TrequoTheme.TEXT_BODY, SessionDesignActivity.TEXT, false);
            row.setMinHeight(PremiumUi.dpTruncating(a, 48));
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setClickable(true);
            TrequoA11y.buttonRole(row);
            row.setFocusable(true);
            row.setContentDescription(a.getString(R.string.session_saved_open_cd, label));
            row.setOnClickListener(v -> a.openSaved(p));
            a.savedBox.addView(row);
        }
    }
}
