package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Season archive (R6 part C presentation replacement, 12 Dec 2026; logic,
 * grouping, labels and honesty rules unchanged from transform lane 7b / Lane C).
 *
 * <p>An editorial season timeline / trophy room: a ghost-year hero, month
 * chapters on a gold-node spine, each dated issue a plate led by its day and
 * scoreline numerals, then the judged-evidence shelf as dated proof plates.
 * There are still no totals and no averages — no "season so far" number, no
 * average-as-identity, no match count turning the shelf into a tally. The
 * numerals are dates and scores, never sums. The own-record stamp (Lane C,
 * P3-3) stays visible under the hero, naming the last entry, never a
 * "verified" claim.
 */
final class SeasonArchiveView {
    private SeasonArchiveView() {
    }

    static LinearLayout create(Context c, List<MatchHistoryStore.Summary> matches,
                               List<ProfileEvidence.Proof> proof) {
        LinearLayout box = ArchiveTrainerStage.column(c);

        long latestEntry = 0;
        if (matches != null) for (MatchHistoryStore.Summary s : matches) {
            if (s != null) latestEntry = Math.max(latestEntry, s.at);
        }
        if (proof != null) for (ProfileEvidence.Proof item : proof) {
            if (item != null) latestEntry = Math.max(latestEntry, item.at);
        }

        // Trophy-room hero: ghost year, tracked title, one caption line.
        LinearLayout heroCopy = ArchiveTrainerStage.column(c);
        heroCopy.addView(PremiumUi.kicker(c,
                c.getString(R.string.studio_archive_title).toUpperCase(Locale.ROOT)));
        TextView caption = ArchiveTrainerStage.display(c,
                c.getString(R.string.studio_archive_caption),
                PremiumUi.HEADLINE_SP, TrequoTheme.TEXT);
        heroCopy.addView(caption, ArchiveTrainerStage.matchWrap(8, c));
        // No entry yet: no ghost year at all (a dash read as a strike-through across the title).
        String ghost = latestEntry > 0 ? new SimpleDateFormat("yyyy", Locale.UK).format(new Date(latestEntry)) : "";
        View hero = ArchiveTrainerStage.ghostHero(c, ghost, heroCopy);
        hero.setContentDescription(c.getString(R.string.studio_archive_title)
                + ". " + c.getString(R.string.studio_archive_caption));
        box.addView(hero);
        ArchiveTrainerStage.entrance(hero, 0);
        box.addView(VerifiedStampView.create(c, DatasetColophon.ownRecord(latestEntry,
                c.getString(R.string.studio_stamp_own_source_archive))));

        int stagger = 1;
        if (matches == null || matches.isEmpty()) {
            View empty = ArchiveTrainerStage.emptyPlate(c,
                    c.getString(R.string.studio_archive_empty_title),
                    c.getString(R.string.studio_archive_empty));
            box.addView(empty, ArchiveTrainerStage.matchWrap(12, c));
            ArchiveTrainerStage.entrance(empty, stagger++);
        } else {
            // Group by month, newest month first; matches inside a month stay in archive order.
            Map<String, List<MatchHistoryStore.Summary>> byMonth = new LinkedHashMap<>();
            for (int i = matches.size() - 1; i >= 0; i--) {
                MatchHistoryStore.Summary s = matches.get(i);
                String month = new SimpleDateFormat("yyyy-MM", Locale.UK).format(new Date(s.at));
                List<MatchHistoryStore.Summary> list = byMonth.get(month);
                if (list == null) {
                    list = new ArrayList<>();
                    byMonth.put(month, list);
                }
                list.add(s);
            }
            for (Map.Entry<String, List<MatchHistoryStore.Summary>> entry : byMonth.entrySet()) {
                LinearLayout chapter = ArchiveTrainerStage.column(c);
                chapter.addView(PremiumUi.sectionHead(c,
                        new SimpleDateFormat("MM", Locale.UK).format(
                                parseMonth(entry.getKey())),
                        monthTitle(entry.getKey())));
                for (MatchHistoryStore.Summary s : entry.getValue()) {
                    View issue = issuePlate(c, s);
                    chapter.addView(issue, ArchiveTrainerStage.matchWrap(12, c));
                    ArchiveTrainerStage.entrance(issue, stagger++);
                }
                box.addView(chapter);
            }
        }

        // Judged-evidence shelf: the proof, with dates, no scores.
        box.addView(PremiumUi.sectionHead(c, "§", c.getString(R.string.studio_evidence_title)));
        if (proof == null || proof.isEmpty()) {
            View empty = ArchiveTrainerStage.emptyPlate(c,
                    c.getString(R.string.studio_evidence_empty_title),
                    c.getString(R.string.studio_evidence_empty));
            box.addView(empty);
            ArchiveTrainerStage.entrance(empty, stagger);
        } else {
            for (ProfileEvidence.Proof item : proof) {
                View plate = proofPlate(c, item);
                box.addView(plate, ArchiveTrainerStage.matchWrap(12, c));
                ArchiveTrainerStage.entrance(plate, stagger++);
            }
        }
        return box;
    }

    /**
     * One dated issue on the timeline spine: gold node, day numeral, opponent
     * headline, giant scoreline with its W/D/L pip, the scout note in the
     * learner's own words, and per-match xG/shots numerals where the record
     * carries them (never totals across issues).
     */
    private static LinearLayout issuePlate(Context c, MatchHistoryStore.Summary s) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        // Spine: gold node over a hairline, the season line.
        LinearLayout spine = ArchiveTrainerStage.column(c);
        spine.setGravity(Gravity.CENTER_HORIZONTAL);
        View node = new View(c);
        android.graphics.drawable.GradientDrawable dot = new android.graphics.drawable.GradientDrawable();
        dot.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        dot.setColor(PremiumUi.GOLD);
        node.setBackground(dot);
        int nodeSize = PremiumUi.dp(c, 12);
        LinearLayout.LayoutParams nodeLp = new LinearLayout.LayoutParams(nodeSize, nodeSize);
        nodeLp.topMargin = PremiumUi.dp(c, 22);
        spine.addView(node, nodeLp);
        View line = new View(c);
        line.setBackgroundColor(PremiumUi.HAIRLINE);
        LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                Math.max(1, PremiumUi.dp(c, 1)), 0, 1f);
        lineLp.topMargin = PremiumUi.dp(c, 6);
        spine.addView(line, lineLp);
        row.addView(spine, new LinearLayout.LayoutParams(PremiumUi.dp(c, 28), -1));

        LinearLayout plate = ArchiveTrainerStage.raisedPlate(c, false);
        LinearLayout top = new LinearLayout(c);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout dateBox = ArchiveTrainerStage.column(c);
        dateBox.addView(ArchiveTrainerStage.display(c,
                new SimpleDateFormat("d", Locale.UK).format(new Date(s.at)),
                PremiumUi.NUMERAL_SP, PremiumUi.GOLD));
        TextView mon = ArchiveTrainerStage.text(c,
                new SimpleDateFormat("MMM yyyy", Locale.UK).format(new Date(s.at))
                        .toUpperCase(Locale.ROOT),
                PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
        mon.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        dateBox.addView(mon);
        top.addView(dateBox);
        LinearLayout copy = ArchiveTrainerStage.column(c);
        TextView opponent = ArchiveTrainerStage.display(c, s.opponent,
                PremiumUi.TITLE_SP, TrequoTheme.TEXT);
        copy.addView(opponent);
        if (s.note != null && !s.note.isEmpty()) {
            TextView note = ArchiveTrainerStage.caption(c, s.note);
            note.setTypeface(EditorialUi.italic(c));
            copy.addView(note, ArchiveTrainerStage.matchWrap(4, c));
        }
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(0, -2, 1f);
        copyLp.leftMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        top.addView(copy, copyLp);
        LinearLayout scoreBox = ArchiveTrainerStage.column(c);
        scoreBox.setGravity(Gravity.END);
        String score = s.goalsUs + "–" + s.goalsThem;
        TextView scoreView = ArchiveTrainerStage.display(c, score,
                PremiumUi.NUMERAL_SP, TrequoTheme.TEXT);
        scoreView.setGravity(Gravity.END);
        scoreBox.addView(scoreView);
        char kind = ArchiveTrainerStage.resultKind(s.goalsUs, s.goalsThem);
        scoreBox.addView(ArchiveTrainerStage.wdlPips(c,
                kind == 'W' ? 1 : 0, kind == 'D' ? 1 : 0, kind == 'L' ? 1 : 0));
        top.addView(scoreBox);
        plate.addView(top);
        if (s.xgUs > 0 || s.xgThem > 0 || s.shotsUs > 0 || s.shotsThem > 0) {
            plate.addView(PremiumUi.statRow(c, new String[][]{
                    {String.format(Locale.ROOT, "%.2f", s.xgUs), "XG US"},
                    {String.valueOf(s.shotsUs), "SHOTS US"},
                    {String.valueOf(s.shotsThem), "SHOTS THEM"},
                    {String.format(Locale.ROOT, "%.2f", s.xgThem), "XG THEM"},
            }));
        }
        row.addView(plate, new LinearLayout.LayoutParams(0, -2, 1f));
        row.setContentDescription(new SimpleDateFormat("d MMMM yyyy", Locale.UK).format(new Date(s.at))
                + ". " + s.opponent + " " + score
                + (s.note == null || s.note.isEmpty() ? "" : ". " + s.note));
        return row;
    }

    /** One proof plate: kind kicker, label headline, detail, date numeral. No scores. */
    private static LinearLayout proofPlate(Context c, ProfileEvidence.Proof item) {
        LinearLayout plate = ArchiveTrainerStage.theatre(c, 0);
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout copy = ArchiveTrainerStage.column(c);
        copy.addView(PremiumUi.kicker(c, proofKindLabel(item.kind)));
        copy.addView(ArchiveTrainerStage.display(c, item.label,
                PremiumUi.TITLE_SP, TrequoTheme.TEXT),
                ArchiveTrainerStage.matchWrap(6, c));
        if (item.detail != null && !item.detail.isEmpty()) {
            copy.addView(ArchiveTrainerStage.caption(c, item.detail),
                    ArchiveTrainerStage.matchWrap(4, c));
        }
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        if (item.at > 0) {
            LinearLayout dateBox = ArchiveTrainerStage.column(c);
            dateBox.setGravity(Gravity.END);
            TextView day = ArchiveTrainerStage.display(c,
                    new SimpleDateFormat("d", Locale.UK).format(new Date(item.at)),
                    PremiumUi.NUMERAL_SP, PremiumUi.GOLD);
            day.setGravity(Gravity.END);
            dateBox.addView(day);
            TextView mon = ArchiveTrainerStage.text(c,
                    new SimpleDateFormat("MMM yyyy", Locale.UK).format(new Date(item.at))
                            .toUpperCase(Locale.ROOT),
                    PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
            mon.setLetterSpacing(PremiumUi.LABEL_TRACKING);
            mon.setGravity(Gravity.END);
            dateBox.addView(mon);
            LinearLayout.LayoutParams dateLp = new LinearLayout.LayoutParams(-2, -2);
            dateLp.leftMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
            row.addView(dateBox, dateLp);
        }
        plate.addView(row);
        plate.setContentDescription(item.label
                + (item.detail == null || item.detail.isEmpty() ? "" : ". " + item.detail)
                + (item.at > 0 ? ". " + new SimpleDateFormat("d MMMM yyyy", Locale.UK)
                        .format(new Date(item.at)) : ""));
        return plate;
    }

    /** Same kind labels as ProfileHub, so the shelf reads as the same record. */
    private static String proofKindLabel(String kind) {
        if ("practice".equals(kind)) return "BEWERTETE PRAXIS";
        if ("cycle".equals(kind)) return "COACHING-ZYKLUS";
        if ("plan".equals(kind)) return "EINHEITEN-PLAN";
        if ("review".equals(kind)) return "SPIELANALYSE";
        if ("clip".equals(kind)) return "VIDEO-CLIP";
        return "BELEG";
    }

    private static Date parseMonth(String monthKey) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM", Locale.UK).parse(monthKey);
            return d == null ? new Date(0) : d;
        } catch (Exception e) {
            return new Date(0);
        }
    }

    /** "2026-12" -> "December 2026"; an unparseable key is shown as-is. */
    static String monthTitle(String monthKey) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM", Locale.UK).parse(monthKey);
            return new SimpleDateFormat("MMMM yyyy", Locale.UK).format(d);
        } catch (Exception e) {
            return monthKey;
        }
    }
}
