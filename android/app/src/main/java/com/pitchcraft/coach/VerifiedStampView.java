package com.pitchcraft.coach;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The reusable "last verified" stamp (transform lane 7b, P3-3, 11 Dec 2026).
 *
 * Every live-data surface should carry one: source, licence and the date the
 * data was last checked, from {@link DatasetColophon}. A surface whose data was
 * never verified fails soft as a quiet note — "Not verified yet — showing the
 * stored copy" — never an error banner. Lane C (12 Dec 2026) wired it into the
 * opposition workflow + audit, the set-piece studio, the season archive and the
 * cross-match trends; the archive/trends stamps are own-record stamps (the
 * learner's logged data, verified by nobody) and read as such.
 *
 * Tokens from {@link TrequoTheme} only; no hardcoded colours.
 */
final class VerifiedStampView {
    private VerifiedStampView() {
    }

    /** The stamp itself: kicker, "Last verified <date>" (or the quiet unverified note), source line. */
    static LinearLayout create(Context c, DatasetColophon.Meta meta) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pv = TrequoTheme.space(c, 3);
        box.setPadding(0, pv, 0, pv);

        boolean ownRecord = meta != null && meta.kind == DatasetColophon.Kind.OWN_RECORD;
        TextView kicker = TrequoUi.text(c, ownRecord
                        ? c.getString(R.string.studio_stamp_own_kicker)
                        : "DATA · STATSBOMB OPEN DATA",
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        kicker.setLetterSpacing(0.12f);
        box.addView(kicker);

        boolean verified = meta != null && meta.verified();
        String stampText;
        if (ownRecord) {
            stampText = verified
                    ? c.getString(R.string.studio_stamp_own_last_entry,
                            DatasetColophon.formatIsoDate(meta.verifiedOn))
                    : c.getString(R.string.studio_stamp_own_empty);
        } else {
            stampText = verified
                    ? c.getString(R.string.studio_stamp_verified,
                            DatasetColophon.formatIsoDate(meta.verifiedOn))
                    : c.getString(R.string.studio_stamp_unverified);
        }
        TextView stamp = TrequoUi.text(c, stampText,
                TrequoTheme.TEXT_BODY, verified ? TrequoTokens.GOLD : TrequoTheme.TEXT_SECONDARY, true);
        stamp.setPadding(0, TrequoTheme.space(c, 1), 0, 0);
        box.addView(stamp);

        if (meta != null && meta.source != null && !meta.source.isEmpty()) {
            TextView source = TrequoUi.text(c, c.getString(R.string.studio_stamp_source, meta.source),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            source.setPadding(0, TrequoTheme.space(c, 1), 0, 0);
            box.addView(source);
        }
        box.setContentDescription(stamp.getText()
                + (meta != null && meta.source != null && !meta.source.isEmpty() ? ". " + meta.source : ""));
        return box;
    }

    /** The full colophon: source, licence, how it was verified, the fetch rule, train/test note. */
    static LinearLayout colophon(Context c, DatasetColophon.Meta meta) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = TrequoTheme.space(c, 4);
        box.setPadding(p, p, p, p);
        box.setBackground(TrequoUi.fill(c, TrequoTheme.SURFACE, 4, TrequoTheme.BORDER, 1));

        TextView title = TrequoUi.text(c, c.getString(R.string.studio_colophon_title),
                TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true);
        box.addView(title);
        if (meta == null) {
            box.addView(TrequoUi.text(c, c.getString(R.string.studio_stamp_unverified),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
            return box;
        }
        addLine(box, c, meta.source);
        addLine(box, c, meta.licence);
        if (meta.verified()) addLine(box, c, c.getString(R.string.studio_stamp_verified,
                DatasetColophon.formatIsoDate(meta.verifiedOn)));
        addLine(box, c, meta.verifiedHow);
        addLine(box, c, meta.fetchRule);
        addLine(box, c, meta.trainTestNote);
        if (meta.matchCount > 0) {
            addLine(box, c, meta.matchCount + " " + c.getString(R.string.studio_colophon_matches));
        }
        return box;
    }

    private static void addLine(LinearLayout box, Context c, String line) {
        if (line == null || line.isEmpty()) return;
        TextView t = TrequoUi.text(c, line, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        t.setPadding(0, TrequoTheme.space(c, 2), 0, 0);
        box.addView(t);
    }
}
