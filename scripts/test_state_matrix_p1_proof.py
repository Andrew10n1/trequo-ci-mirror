#!/usr/bin/env python3
"""State-matrix P1 pins: 268 cells = 8 state surfaces x
411/320/XL/320-DE + 59 routes fresh x 4 cells (fix-all
2026-12-31). Source pins only; Robolectric run at exact
head is the proof tier, never claimed here."""
import os, unittest
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f: return f.read()
class StateMatrixP1ProofTest(unittest.TestCase):
    def test_state_matrix_268_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/StateMatrixP1Test.java")
        for m in ("stateMatrix411","stateMatrix320","stateMatrixXl","stateMatrix320De",
                  '"search", "empty"','"notebook", "empty"','"players", "empty"',
                  '"coach", "offline"','"sync", "offline"','"clipimport", "error"',
                  '"unknown-route", "error"',"boot/loading","59/59",
                  "state-p1-search-empty-","state-p1-coach-offline-",
                  "Kein Treffer","No match","Coach K ist nicht eingerichtet"):
            self.assertIn(m, src)
        routes = src.split("static final String[] ROUTES")[1].split("};")[0]
        self.assertEqual(routes.count('"'), 59 * 2)
if __name__ == "__main__": unittest.main()
