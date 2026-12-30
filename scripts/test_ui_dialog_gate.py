#!/usr/bin/env python3
"""Tests for ui_dialog_gate.count_debt.

Runs under both runners:
  python3 -m pytest scripts/
  python3 -m unittest discover -s scripts -p 'test_*.py'
  python3 -m unittest scripts.test_ui_dialog_gate
A plain `def test_...` module is invisible to unittest, so the cases are a
TestCase: unittest must execute them, not report a vacuous pass.
"""
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from ui_dialog_gate import count_debt  # noqa: E402


def _tree(files):
    tmp = tempfile.mkdtemp()
    for name, text in files.items():
        p = Path(tmp, name)
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text)
    return Path(tmp)


class UiDialogGateTest(unittest.TestCase):
    def test_every_file_counted_no_owner_exemption(self):
        root = _tree({
            "PremiumUi.java": "Toast.makeText(ctx, msg, 0).show();",
            "Screen.java": ("Toast.makeText(ctx, a, 0).show();"
                            "new AlertDialog.Builder(ctx);"),
            "Other.java": "new AlertDialog.Builder(ctx).create();",
        })
        counts = count_debt(root)
        self.assertEqual(counts["raw_toasts"], 2)
        self.assertEqual(counts["raw_dialogs"], 2)

    def test_fully_qualified_dialog_counted(self):
        root = _tree({
            "Screen.java": "new android.app.AlertDialog.Builder(ctx).show();",
            "Other.java": "new AlertDialog.Builder(ctx).show();",
        })
        counts = count_debt(root)
        self.assertEqual(counts["raw_dialogs"], 2)

    def test_stock_widgets_counted_fully_qualified_too(self):
        root = _tree({
            "Screen.java": ("new CheckBox(ctx); new android.widget.RadioButton(ctx);"
                            "new RadioGroup(ctx); new Spinner(ctx);"
                            "android.R.layout.simple_spinner_item;"
                            "new android.widget.Switch(ctx); new PopupMenu(ctx, v);"
                            "new ListView(ctx); new DatePickerDialog(ctx, null, 1, 1, 1);"
                            "onCreateOptionsMenu(menu); new ArrayAdapter(ctx, 0);"
                            "new SeekBar(ctx); new android.widget.ProgressBar(ctx);"
                            "PremiumShell.banner(ctx, msg);"),
            # The domain Switch class is not the stock widget.
            "Domain.java": "new Switch(a, b, dt, mps, fast);",
        })
        counts = count_debt(root)
        self.assertEqual(counts["stock_checkbox"], 1)
        self.assertEqual(counts["stock_radio"], 2)
        self.assertEqual(counts["stock_spinner"], 2)
        self.assertEqual(counts["stock_switch"], 1)
        self.assertEqual(counts["stock_popup_menu"], 1)
        self.assertEqual(counts["stock_list_grid"], 1)
        self.assertEqual(counts["stock_picker_dialogs"], 1)
        self.assertEqual(counts["stock_options_menu"], 1)
        self.assertEqual(counts["stock_array_adapter"], 1)
        self.assertEqual(counts["seekbar_construction"], 1)
        self.assertEqual(counts["progressbar_construction"], 1)
        self.assertEqual(counts["banner_plates"], 1)

    def test_remainder_classes_counted(self):
        root = _tree({
            "Screen.java": ("new MediaController(ctx); v.setMediaController(c);"
                            "v.setMediaController(null);"
                            "setSmallIcon(android.R.drawable.ic_dialog_info);"
                            "w.setBackgroundDrawableResource(android.R.color.transparent);"
                            "new ImageButton(ctx); new android.widget.RatingBar(ctx);"
                            "new Button(ctx); new android.widget.EditText(ctx);"
                            "a.getWindow().getDecorView();"),
        })
        counts = count_debt(root)
        self.assertEqual(counts["stock_media_controller"], 2)
        self.assertEqual(counts["stock_android_drawable"], 1)
        self.assertEqual(counts["stock_android_color"], 1)
        self.assertEqual(counts["stock_image_toggle_rating"], 2)
        self.assertEqual(counts["raw_button_construction"], 1)
        self.assertEqual(counts["raw_edittext_construction"], 1)
        self.assertEqual(counts["decor_view_access"], 1)

    def test_clickable_without_button_role_counted(self):
        root = _tree({
            "Screen.java": ("row.setClickable(true); TrequoA11y.buttonRole(row);"
                            "card.setClickable(true);"
                            "setClickable(true);"),
            "Other.java": "chip.setClickable(true);\n" + "// filler\n" * 30
                          + "TrequoA11y.buttonRole(chip);",
        })
        counts = count_debt(root)
        # card and the bare this-site lack a role; chip's role is too far
        # away to belong to its clickable site, so it counts too.
        self.assertEqual(counts["clickable_without_button_role"], 3)

    def test_clickable_honest_pairings_recognised(self):
        root = _tree({
            # Checkable row, decorative blocker and composite canvas are
            # honest non-Button shapes when their central helper sits next
            # to the clickable site for the same receiver.
            "Tick.java": ("setClickable(true);"
                          "TrequoA11y.checkableRole(this, radio, () -> checked);"),
            "Host.java": ("TrequoA11y.decorative(this); setClickable(true);"),
            "Canvas.java": ("setClickable(true);"
                            "p = CompositeA11y.provider(this, this::items);"),
            # The pairing must name the same receiver: a checkable role on
            # another view does not cover this clickable site.
            "Wrong.java": ("row.setClickable(true);"
                           "TrequoA11y.checkableRole(other, false, () -> true);"),
            "Dialog.java": "new Dialog(a, android.R.style.Theme_Translucent_NoTitleBar);",
        })
        counts = count_debt(root)
        self.assertEqual(counts["clickable_without_button_role"], 1)
        self.assertEqual(counts["stock_android_style"], 1)

    def test_non_java_files_ignored(self):
        root = _tree({
            "Screen.java": "Toast.makeText(ctx, a, 0).show();",
            "notes.md": "Toast.makeText(",
            "sub/Other.java": "",
        })
        counts = count_debt(root)
        self.assertEqual(counts["raw_toasts"], 1)
        self.assertEqual(counts["raw_dialogs"], 0)


if __name__ == "__main__":
    unittest.main()
