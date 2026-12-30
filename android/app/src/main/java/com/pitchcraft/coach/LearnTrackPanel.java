package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/**
 * Adds the track structure from the curriculum metadata (stage, prerequisites, competencies, mastery criteria,
 * capstone, revision, evidence basis) to an expanded track card. Every field is optional: a missing field adds nothing.
 *
 * <p>Exhibit plaque room (Learn3 whole-family redesign, 2026-12-30, base
 * b0b7d0b2): the expanded track was the last boxed grammar in Learn —
 * raised disclosure cards with tracked uppercase kickers and an accent
 * plus, a pill button for capstones, and English-only headings in the
 * German frame. Structure now speaks the hero plaque grammar: square
 * hairline disclosure rows with display titles and one quiet arrow,
 * capstones as a plaque action, headings/status from resources in both
 * languages from the first frame. Fields, routes, unlock and mastery
 * rules unchanged; missing fields still add nothing.
 */
final class LearnTrackPanel {
    private LearnTrackPanel() {
    }

    static void addStructure(MainActivity a, LinearLayout details, JSONObject track, JSONArray allTracks) {
        List<String> prereq = LearnModel.prerequisiteLabels(track, allTracks);
        String note = track.optString("prerequisiteNote", "");
        String competencies = LearnModel.bullets(track.optJSONArray("competencies"));
        String mastery = LearnModel.bullets(track.optJSONArray("masteryCriteria"));
        String capstone = track.optString("capstone", "");
        String revision = track.optString("revision", "");
        String evidence = track.optString("evidenceBasis", "");
        boolean hasAnything = !prereq.isEmpty() || !note.isEmpty() || !competencies.isEmpty()
                || !mastery.isEmpty() || !capstone.isEmpty() || !revision.isEmpty() || !evidence.isEmpty();
        if (hasAnything) {
            View rule = new View(a);
            rule.setBackgroundColor(TrequoTheme.BORDER);
            TrequoA11y.decorative(rule);
            details.addView(rule, new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(a, 1) / 2)));
        }
        if (!prereq.isEmpty() || !note.isEmpty()) {
            StringBuilder line = new StringBuilder();
            if (!prereq.isEmpty()) {
                line.append(a.getString(R.string.learn_panel_recommended,
                        String.join("; ", prereq)));
            }
            if (!note.isEmpty()) line.append(line.length() > 0 ? ". " : "").append(note);
            TextView recommended = a.text(line.toString(), 14,
                    TrequoTheme.TEXT_SECONDARY, false);
            recommended.setTypeface(TrequoType.sans(a));
            recommended.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 4));
            details.addView(recommended);
        }
        if (!competencies.isEmpty()) {
            addPlaqueDisclosure(a, details,
                    a.getString(R.string.learn_panel_competencies), competencies);
        }
        if (!mastery.isEmpty()) {
            addPlaqueDisclosure(a, details,
                    a.getString(R.string.learn_panel_mastery), mastery);
        }
        if (!capstone.isEmpty()) {
            addPlaqueDisclosure(a, details,
                    a.getString(R.string.learn_panel_capstone), capstone);
            // Lane E (12 Dec 2026): the capstone is an assessment now, not only text -
            // show its live status and open the Prove-it screen where it is submitted.
            CapstoneProtocol.Definition def = CapstoneProtocol.forTrack(track.optString("id", ""));
            if (def != null) {
                KeyValueStore kv = new StoreKeyValue(a.store);
                int transferred = new TransferProtocol(kv).transferredPrinciples().size();
                JSONArray lessons = track.optJSONArray("lessons");
                int total = lessons == null ? 0 : lessons.length();
                int proficient = 0;
                if (lessons != null) {
                    for (int i = 0; i < lessons.length(); i++) {
                        JSONObject lesson = lessons.optJSONObject(i);
                        if (lesson != null && kv.getInt("mastery." + lesson.optString("id"), 0) >= 2) proficient++;
                    }
                }
                CapstoneProtocol.Status status =
                        new CapstoneProtocol(kv).status(def, transferred, proficient, total);
                TextView statusLine = a.text(a.getString(
                        R.string.learn_panel_capstone_status, status.name()),
                        14, TrequoTheme.TEXT_SECONDARY, false);
                statusLine.setTypeface(TrequoType.sans(a));
                statusLine.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 4));
                details.addView(statusLine);
                details.addView(LearnHubBlocks.plaqueAction(a,
                        a.getString(R.string.learn_panel_open_capstones),
                        () -> a.showPage("proveit")));
            }
        }
        // Lane 6: graded artefact assignment + mastery map for every track
        // (capstones above remain the licence-stage completeness check).
        GradedAssignmentPanel.add(a, details, track);
        if (!revision.isEmpty()) {
            addPlaqueDisclosure(a, details,
                    a.getString(R.string.learn_panel_revision), revision);
        }
        if (!evidence.isEmpty()) {
            addPlaqueDisclosure(a, details,
                    a.getString(R.string.learn_panel_evidence), evidence);
        }
    }

    private static void addPlaqueDisclosure(MainActivity a, LinearLayout parent,
                                            String title, String value) {
        LearnHubBlocks.plaqueDisclosure(a, parent, title, value,
                "learn-panel-disclosure");
    }
}
