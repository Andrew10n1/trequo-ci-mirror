#!/usr/bin/env python3
"""Tests for tools/pitch-replay-clip.py (the clip -> app JSON converter).

Run with the repository suite: python3 -m unittest discover -s scripts -p 'test_*.py'
or directly: python3 scripts/test_pitch_replay_clip.py

The fixtures are built here, not copied, so every expected number comes from
the rule it tests (frame window, stride, rounding, segment bounds).
"""
import contextlib
import gzip
import importlib.util
import io
import json
import os
import sys
import tempfile
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
TOOL = REPO / "tools" / "pitch-replay-clip.py"

spec = importlib.util.spec_from_file_location("pitch_replay_clip", TOOL)
clip_tool = importlib.util.module_from_spec(spec)
spec.loader.exec_module(clip_tool)


META = {
    "fps": 25.0,
    "home": {"name": "Home FC", "colour": "#E63946"},
    "away": {"name": "Away FC", "colour": "#2A6FDB"},
    "source": "unit-test clip",
    "n_frames": 60,
    "segments": [{"start_frame": 0, "end_frame": 39, "usable": True, "reason": None},
                 {"start_frame": 40, "end_frame": 59, "usable": False, "reason": "shot"}],
    "pitch_length": 105.0,
    "pitch_width": 68.0,
    "format_version": 1,
    "source_video": None,
    "video_start_s": 0.0,
    "home_attacks": "left",
}

# frame 0 has home 1, away 2 and the ball; frame 1 repeats them, home 1 extrapolated.
FRAME_ROWS = [
    (0, 0.00, 1, "home", -10.0, 5.0, True, 0.95),
    (0, 0.00, 2, "away", 10.0, -5.0, True, 0.90),
    (0, 0.00, 9, "ball", -8.0, 4.0, True, 0.80),
    (0, 0.00, 99, "referee", 0.0, 0.0, True, 0.70),
    (1, 0.04, 1, "home", -9.5, 5.2, False, 0.40),
    (1, 0.04, 2, "away", 9.8, -4.9, True, 0.91),
    (1, 0.04, 9, "ball", -7.6, 4.1, True, 0.81),
]
CSV_HEADER = "frame,t,track_id,role,x,y,observed,confidence"


def write_clip(folder, meta=None, rows=None):
    folder = Path(folder)
    folder.mkdir(parents=True, exist_ok=True)
    (folder / "match.json").write_text(json.dumps(meta or META), encoding="utf-8")
    lines = [CSV_HEADER]
    for frame, t, track_id, role, x, y, observed, confidence in (rows or FRAME_ROWS):
        lines.append(f"{frame},{t},{track_id},{role},{x},{y},{observed},{confidence}")
    (folder / "frames.csv").write_text("\n".join(lines) + "\n", encoding="utf-8")
    return folder


class ConvertTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.clip = write_clip(Path(self.tmp.name) / "clip")

    def convert(self, out="out.json", **kwargs):
        out = Path(self.tmp.name) / out
        payload, rows = clip_tool.convert(self.clip, out, **kwargs)
        return payload, rows, out

    def test_payload_shape_and_contract(self):
        payload, rows, out = self.convert()
        self.assertEqual(clip_tool.CONTRACT, payload["contract"])
        self.assertEqual("pitch-replay/match.json@1", payload["fromContract"])
        self.assertEqual(1, payload["formatVersion"])
        self.assertEqual(25.0, payload["fps"])
        self.assertEqual(60, payload["nFrames"])
        self.assertEqual({"length": 105.0, "width": 68.0}, payload["pitch"])
        self.assertEqual("left", payload["homeAttacks"])
        self.assertEqual("#E63946", payload["home"]["colour"])
        self.assertEqual(len(FRAME_ROWS), len(rows))

    def test_segments_are_renamed_and_kept(self):
        payload, _, _ = self.convert()
        self.assertEqual(
            [{"startFrame": 0, "endFrame": 39, "usable": True, "reason": None},
             {"startFrame": 40, "endFrame": 59, "usable": False, "reason": "shot"}],
            payload["segments"])

    def test_frames_grouped_sorted_by_track_id(self):
        payload, _, _ = self.convert()
        self.assertEqual([0, 1], [f["frame"] for f in payload["frames"]])
        first = payload["frames"][0]
        self.assertEqual([1, 2, 9, 99], [t["id"] for t in first["tracks"]])
        self.assertEqual(0.0, first["t"])
        self.assertEqual(0.04, payload["frames"][1]["t"])

    def test_extrapolated_position_is_marked_not_dropped(self):
        payload, _, _ = self.convert()
        home = [t for f in payload["frames"] for t in f["tracks"] if t["id"] == 1]
        self.assertEqual([True, False], [t["observed"] for t in home])
        self.assertEqual(0.4, home[1]["confidence"])

    def test_ball_and_referee_roles_survive(self):
        payload, _, _ = self.convert()
        roles = {t["role"] for f in payload["frames"] for t in f["tracks"]}
        self.assertEqual({"home", "away", "ball", "referee"}, roles)

    def test_window_and_stride_keep_absolute_frame_numbers(self):
        payload, rows, _ = self.convert(start_s=0.04, end_s=0.08, stride=2)
        frames = [f["frame"] for f in payload["frames"]]
        # start_s * fps = 1, so first kept frame is 1; end 0.08*25 = 2 (exclusive).
        self.assertEqual([1], frames)
        self.assertEqual(60, payload["nFrames"])

    def test_gzip_output_round_trips(self):
        payload, _, out = self.convert(out="out.json.gz")
        self.assertTrue(out.name.endswith(".gz"))
        with gzip.open(out, "rt", encoding="utf-8") as handle:
            self.assertEqual(payload, json.load(handle))

    def test_plain_output_round_trips(self):
        payload, _, out = self.convert(out="out.json")
        self.assertEqual(payload, json.loads(out.read_text(encoding="utf-8")))

    def test_report_counts_observed_and_extrapolated(self):
        payload, rows, _ = self.convert()
        text = clip_tool.report(payload, rows)
        observed = sum(1 for r in rows if r["observed"])
        extrapolated = len(rows) - observed
        self.assertEqual(len(FRAME_ROWS), observed + extrapolated)
        self.assertIn(f"rows {len(FRAME_ROWS)}, observed {observed}, "
                      f"extrapolated {extrapolated}", text)
        # 40 usable + 20 unusable frames, straight from META's segments.
        self.assertIn("usable frames 40, unusable frames 20", text)


class RejectTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)

    def convert_with(self, meta=None, rows=None):
        clip = write_clip(Path(self.tmp.name) / "clip", meta, rows)
        return clip_tool.convert(clip, Path(self.tmp.name) / "out.json")

    def assert_rejected(self, message, **kwargs):
        with self.assertRaises(clip_tool.ClipError) as caught:
            self.convert_with(**kwargs)
        self.assertIn(message, str(caught.exception))

    def test_wrong_format_version(self):
        self.assert_rejected("unsupported format_version",
                             meta={**META, "format_version": 2})

    def test_non_hex_colour(self):
        meta = {**META, "home": {"name": "Home", "colour": "red"}}
        self.assert_rejected("colour must be #RRGGBB", meta=meta)

    def test_non_canonical_pitch_is_rejected_not_rescaled(self):
        self.assert_rejected("geometry is 105.0x68.0",
                             meta={**META, "pitch_length": 100.0})

    def test_duplicate_frame_and_track(self):
        rows = FRAME_ROWS + [(0, 0.0, 1, "home", 0.0, 0.0, True, 0.9)]
        self.assert_rejected("duplicate (frame, track_id)", rows=rows)

    def test_unknown_role(self):
        rows = [(0, 0.0, 1, "coach", 0.0, 0.0, True, 0.9)]
        self.assert_rejected("must be one of home, away, referee, ball, unknown", rows=rows)

    def test_segment_outside_clip(self):
        meta = {**META, "segments": [
            {"start_frame": 0, "end_frame": 60, "usable": True, "reason": None}]}
        self.assert_rejected("segment bounds", meta=meta)

    def test_bad_segment_reason(self):
        meta = {**META, "segments": [
            {"start_frame": 0, "end_frame": 10, "usable": False, "reason": "weather"}]}
        self.assert_rejected("segment reason", meta=meta)

    def test_bad_home_attacks(self):
        self.assert_rejected("home_attacks must be left, right or null",
                             meta={**META, "home_attacks": "north"})

    def test_frame_outside_clip(self):
        rows = [(60, 0.0, 1, "home", 0.0, 0.0, True, 0.9)]
        self.assert_rejected("outside clip bounds", rows=rows)

    def test_unordered_frames(self):
        rows = [(1, 0.04, 1, "home", 0.0, 0.0, True, 0.9),
                (0, 0.0, 1, "home", 0.0, 0.0, True, 0.9)]
        self.assert_rejected("ordered by frame", rows=rows)

    def test_missing_clip_folder(self):
        with self.assertRaises(clip_tool.ClipError) as caught:
            clip_tool.convert(Path(self.tmp.name) / "nope", Path(self.tmp.name) / "o.json")
        self.assertIn("not a clip folder", str(caught.exception))


class CommandLineTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)

    def test_exit_zero_and_written_file(self):
        clip = write_clip(Path(self.tmp.name) / "clip")
        out = Path(self.tmp.name) / "app.json"
        with contextlib.redirect_stdout(io.StringIO()) as logged:
            code = clip_tool.main([str(clip), "-o", str(out), "--plain"])
        self.assertEqual(0, code)
        self.assertIn("frames written", logged.getvalue())
        self.assertEqual(clip_tool.CONTRACT,
                         json.loads(out.read_text(encoding="utf-8"))["contract"])

    def test_exit_two_on_invalid_clip(self):
        clip = write_clip(Path(self.tmp.name) / "clip",
                          meta={**META, "format_version": 9})
        with contextlib.redirect_stderr(io.StringIO()) as logged:
            code = clip_tool.main([str(clip), "-o", str(Path(self.tmp.name) / "o.json")])
        self.assertEqual(2, code)
        self.assertIn("unsupported format_version", logged.getvalue())

    def test_stride_must_be_positive(self):
        clip = write_clip(Path(self.tmp.name) / "clip")
        with self.assertRaises(clip_tool.ClipError) as caught:
            clip_tool.convert(clip, Path(self.tmp.name) / "o.json", stride=0)
        self.assertIn("--stride must be at least 1", str(caught.exception))


class ParquetInputTest(unittest.TestCase):
    """frames.parquet is the real clip input; CSV is only the CI fallback."""

    def test_parquet_frames_convert_like_csv(self):
        import numpy as np
        import pandas as pd

        with tempfile.TemporaryDirectory() as tmp:
            clip = write_clip(Path(tmp) / "clip")
            (clip / "frames.csv").unlink()
            if importlib.util.find_spec("pyarrow") is None:
                # Without the parquet engine the converter has to say what is missing
                # rather than read the file as something else.
                (clip / "frames.parquet").write_bytes(b"PAR1")
                with self.assertRaises(clip_tool.ClipError) as caught:
                    clip_tool.convert(clip, Path(tmp) / "out.json")
                self.assertIn("needs pandas + pyarrow", str(caught.exception))
                return
            rows = pd.DataFrame({
                "frame": [r[0] for r in FRAME_ROWS],
                "t": [r[1] for r in FRAME_ROWS],
                "track_id": [r[2] for r in FRAME_ROWS],
                "role": [r[3] for r in FRAME_ROWS],
                "x": [float(r[4]) for r in FRAME_ROWS],
                "y": [float(r[5]) for r in FRAME_ROWS],
                "observed": [r[6] for r in FRAME_ROWS],
                "confidence": [r[7] for r in FRAME_ROWS],
            })
            # One position with no confidence at all, as a CV pipeline emits.
            rows.loc[0, "confidence"] = np.nan
            rows.to_parquet(clip / "frames.parquet", index=False)

            payload, read_rows = clip_tool.convert(clip, Path(tmp) / "out.json")
            self.assertEqual([0, 1], [f["frame"] for f in payload["frames"]])
            self.assertEqual(len(FRAME_ROWS), len(read_rows))
            first = payload["frames"][0]["tracks"][0]
            self.assertEqual(1, first["id"])
            self.assertIsNone(first["confidence"])
            extrapolated = [t for f in payload["frames"] for t in f["tracks"]
                            if not t["observed"]]
            self.assertEqual(1, len(extrapolated))


if __name__ == "__main__":
    unittest.main()
