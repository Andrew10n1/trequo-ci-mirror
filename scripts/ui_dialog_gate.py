#!/usr/bin/env python3
"""Stock-widget ratchet gate (complexity audit step 4, 14 Dec 2026;
stock-widget audit, 21 Dec 2026).

Counts raw dialog/toast call sites and remaining stock-widget construction
in the Android sources. The premium banner (ActivityStage.banner, also
behind PremiumUi.toast / MainActivity.toast / AnalyseStage.notify /
FeedbackStage.banner / PremiumComponentKit.notify) is the only transient
surface, and PremiumShell.banner may only be built there, so a second
banner plate counts as debt. Stock CheckBox/RadioButton/RadioGroup/
Spinner/Switch/ToggleButton/PopupMenu/ListView/GridView/picker-dialog/
options-menu construction counts wherever it appears, fully-qualified or
not; SeekBar/ProgressBar construction counts too, so new sliders/bars go
through the premium factories (ActivityStage.scrub, ShellWidgets) and the
baseline only ever holds the known remainder. A setClickable(true) site
without a nearby TrequoA11y.buttonRole for the same receiver also counts
(clickable_without_button_role): a tappable row/card/chip must announce as
a Button. The three honest non-Button shapes are recognised by their
central helpers next to the clickable site, not exempted: a checkable row
(TrequoA11y.checkableRole — CheckBox/RadioButton class, live checked
state), a decorative touch-blocker (TrequoA11y.decorative — never a
TalkBack stop), and a composite canvas whose tap is positional
(CompositeA11y.provider — virtual descendants per drawn part). The
baseline reached zero when those landed (21 Dec 2026) and stays there: a
new clickable site without one of the four pairings counts. The baseline
may only shrink: a slice that retires a call site lowers the count, and
the baseline is lowered in the same commit.

Usage: ui_dialog_gate.py <coach-source-dir> [--write-baseline]
Exit 0 when every count is <= baseline, 1 otherwise.
"""
import json
import re
import sys
from pathlib import Path

BASELINE = Path(__file__).resolve().parent / "ui_dialog_baseline.json"
PATTERNS = {
    "raw_toasts": re.compile(r"Toast\.makeText\("),
    # Fully-qualified builders count too: `new android.app.AlertDialog.Builder(`
    # evaded the first pattern, so the baseline undercounted the debt (45 sites
    # read as 10) until the legacy-chrome migration retired them all.
    "raw_dialogs": re.compile(r"new (?:android\.app\.)?AlertDialog\.Builder\("),
    # One banner plate builder: ActivityStage.banner. Any other
    # PremiumShell.banner construction is a second transient surface.
    "banner_plates": re.compile(r"PremiumShell\.banner\("),
    "stock_checkbox": re.compile(r"new (?:android\.widget\.)?CheckBox\("),
    "stock_radio": re.compile(r"new (?:android\.widget\.)?Radio(?:Button|Group)\("),
    "stock_spinner": re.compile(
        r"new (?:android\.widget\.)?Spinner\(|android\.R\.layout\.simple_spinner"),
    # Fully-qualified only: the app has a domain class named Switch.
    "stock_switch": re.compile(r"new android\.widget\.(?:Switch|ToggleButton)\("),
    "stock_popup_menu": re.compile(r"new (?:android\.widget\.)?PopupMenu\("),
    "stock_list_grid": re.compile(r"new (?:android\.widget\.)?(?:ListView|GridView)\("),
    "stock_picker_dialogs": re.compile(r"new (?:android\.app\.)?(?:DatePickerDialog|TimePickerDialog)\("),
    "stock_options_menu": re.compile(r"onCreateOptionsMenu|MenuInflater"),
    "stock_array_adapter": re.compile(
        r"new (?:android\.widget\.)?ArrayAdapter|import android\.widget\.ArrayAdapter;"),
    # Construction counts, not use: the premium factories are the one place
    # each is built (ActivityStage.scrub; ShellWidgets/ArticleWeb/TrequoUi
    # bars). The lesson-surface remainder retired 21 Dec 2026 (TickRow /
    # scrub / actionButton plates), so stock_checkbox is now zero.
    "seekbar_construction": re.compile(r"new (?:android\.widget\.)?SeekBar\("),
    "progressbar_construction": re.compile(r"new (?:android\.widget\.)?ProgressBar\("),
    # Remainder audit, 21 Dec 2026: classes the stock-widget sweep had not
    # gated. The stock MediaController overlay (grey system transport
    # buttons), stock android.R drawables/colours (notification icon,
    # window background) and ImageButton/ToggleButton/RatingBar/
    # NumberPicker/SearchView/AutoComplete construction are zero and stay
    # zero. Raw Button/EditText construction is counted as a ratchet:
    # every counted site was verified premium-plated/styled in the audit
    # (actionButton plate, own plate, styleInput or formSheet styling),
    # so a new raw site must retire an old one or go through a factory.
    # Decor access is counted so a second hand-rolled transient plate on
    # the decor (the DrillPreviewPicker action bar retired in this slice)
    # cannot reappear uncounted; the baseline holds the known hosts
    # (ActivityStage.banner, immersive/debrief overlays, ShellInsets).
    "stock_media_controller": re.compile(
        r"new (?:android\.widget\.)?MediaController\(|setMediaController\((?!null)"),
    "stock_android_drawable": re.compile(r"android\.R\.drawable\."),
    "stock_android_color": re.compile(r"android\.R\.color\."),
    # Stock window-theme shells (Theme_Translucent_NoTitleBar on the
    # tactical-board library was the last): premium plates host their own
    # ground, so android.R.style stays zero.
    "stock_android_style": re.compile(r"android\.R\.style\."),
    "stock_image_toggle_rating": re.compile(
        r"new (?:android\.widget\.)?(?:ImageButton|ToggleButton|RatingBar|"
        r"NumberPicker|SearchView|AutoCompleteTextView|CheckedTextView)\("),
    "raw_button_construction": re.compile(r"new (?:android\.widget\.)?Button\("),
    "raw_edittext_construction": re.compile(r"new (?:android\.widget\.)?EditText\("),
    "decor_view_access": re.compile(r"getDecorView\(\)"),
}


CLICKABLE = re.compile(r"([A-Za-z_]\w*)\.setClickable\(true\)|(?<![\w.])setClickable\(true\)")


def count_debt(source_dir: Path) -> dict:
    counts = {key: 0 for key in PATTERNS}
    counts["clickable_without_button_role"] = 0
    for path in sorted(source_dir.rglob("*.java")):
        text = path.read_text(encoding="utf-8", errors="replace")
        for key, pattern in PATTERNS.items():
            counts[key] += len(pattern.findall(text))
        lines = text.splitlines()
        for i, line in enumerate(lines):
            for match in CLICKABLE.finditer(line):
                receiver = match.group(1) or "this"
                window = lines[max(0, i - 25):i + 26]
                # Four honest pairings for a clickable site, each the
                # central helper for that shape, same receiver, nearby:
                # Button role, checkable role, decorative (never a stop),
                # or composite virtual descendants.
                paired = any(
                    re.search(r"(?:buttonRole|checkableRole|decorative|expandableRole)\("
                              + receiver + r"[,)]", w)
                    or re.search(r"CompositeA11y\.provider\(" + receiver + r",", w)
                    for w in window)
                if not paired:
                    counts["clickable_without_button_role"] += 1
    return counts


def main(argv) -> int:
    if len(argv) < 2:
        print("usage: ui_dialog_gate.py <coach-source-dir> [--write-baseline]")
        return 2
    source_dir = Path(argv[1])
    if not source_dir.is_dir():
        print(f"FAIL: source directory not found: {source_dir}")
        return 2
    counts = count_debt(source_dir)
    if "--write-baseline" in argv:
        BASELINE.write_text(json.dumps(counts, indent=2, sort_keys=True) + "\n", encoding="utf-8")
        print(f"baseline written: {counts}")
        return 0
    try:
        baseline = json.loads(BASELINE.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        print(f"FAIL: baseline unreadable ({exc}); run --write-baseline once on green main")
        return 1
    failed = False
    for key, value in counts.items():
        limit = baseline.get(key)
        if limit is None:
            print(f"FAIL: {key} has no baseline entry")
            failed = True
        elif value > limit:
            print(f"FAIL: {key} {value} > baseline {limit} (debt may only shrink)")
            failed = True
        else:
            print(f"ok: {key} {value} (baseline {limit})")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
