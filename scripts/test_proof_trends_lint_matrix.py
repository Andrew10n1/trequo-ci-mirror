#!/usr/bin/env python3
"""Proof trends lint + TalkBack/motion/states pins.

Denominators pinned so coverage cannot silently shrink:
  - lint SetTextI18n in CrossMatchTrendsView: 2 warnings
    (mirror run 52846357232, lint 0 errors / 2 warnings)
    -> 0 by construction: both selected-tab setText calls
    use the localised ui_two_parts_dot format string
    (values + values-en + values-de, "%1$s \\u00b7 %2$s")
    with the EN/DE selected word from recordWord, rendered
    text byte-identical to the concatenation it replaces.
    No suppression, no ceiling/baseline change.
  - TalkBack trends states 12/12 state-cells (3 states x
    411/320/XL/320-DE; was 0/12): profile/trends-empty,
    profile/trends-picker, profile/trends-switched.
  - motion: selected state moves synchronously on click,
    asserted before any animation settle is waited for;
    state is a visible+spoken word, never motion/gold alone.
Pixels cannot assert labels and stills cannot assert pacing:
unlabelled stays Robolectric/traversal, pacing emulator/device.
"""
import os
import unittest

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class ProofTrendsLintMatrixTest(unittest.TestCase):
    def test_set_text_i18n_fixed_en_de_no_suppression(self):
        src = read("android/app/src/main/java/com/pitchcraft/"
                   "coach/CrossMatchTrendsView.java")
        self.assertEqual(
            src.count("R.string.ui_two_parts_dot"), 2)
        self.assertEqual(
            src.count('recordWord("selected", german)'), 2)
        self.assertNotIn("SetTextI18n", src)
        self.assertNotIn("tools:ignore", src)
        for locale in ("values", "values-en", "values-de"):
            res = read("android/app/src/main/res/" + locale
                       + "/strings_bugscan_lanee.xml")
            self.assertIn(
                '<string name="ui_two_parts_dot">'
                "%1$s \u00b7 %2$s</string>", res)

    def test_talkback_trends_states_12_of_12(self):
        src = read("android/app/src/test/java/com/pitchcraft/"
                   "coach/CoachSearchMatchLabTalkBackTest.java")
        for marker in (
                "proofTrendsStatesClickablesAreLabelled()",
                "proofTrendsStatesClickablesAreLabelledAt320",
                "proofTrendsStatesClickablesAreLabelledAtXl",
                "proofTrendsStatesClickablesAreLabelledAt320De",
                'states=profile/trends-empty,',
                '"profile/trends-picker"',
                '"profile/trends-switched"',
                '"profile.licence-studios-toggle"',
                '"matchlab-trends-room"',
                '"matchlab-trends-picker"',
                '"matchlab-empty-plaque"',
                '"match.history.v1"',
                "proof-trends cell="):
            self.assertIn(marker, src)

    def test_selected_word_visible_spoken_exactly_one(self):
        src = read("android/app/src/test/java/com/pitchcraft/"
                   "coach/CoachSearchMatchLabTalkBackTest.java")
        for marker in (
                "assertTrendsSelected(a, picker, 0, word, cell)",
                "assertTrendsSelected(a, picker, 1, word, cell)",
                "exactly one visible selected",
                "exactly one spoken selected",
                "ausgew\\u00e4hlt"):
            self.assertIn(marker, src)

    def test_motion_state_moves_synchronously(self):
        src = read("android/app/src/test/java/com/pitchcraft/"
                   "coach/CoachSearchMatchLabTalkBackTest.java")
        click = src.index(
            "((ViewGroup) picker).getChildAt(1).performClick();")
        after = src[click:click + 300]
        # Selected assertion immediately after click, before
        # idleMainLooper: no animation settle is depended on.
        self.assertLess(
            after.index("assertTrendsSelected"),
            after.index("ShadowLooper.idleMainLooper"))


if __name__ == "__main__":
    unittest.main()
