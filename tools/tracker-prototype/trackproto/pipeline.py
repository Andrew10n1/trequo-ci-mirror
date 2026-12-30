"""End-to-end offline run: synthetic clip -> detection -> ByteTrack-style tracking -> pitch
homography -> IDSSE-format XML + sidecar, plus scoring against the ground truth.
"""
import math
import time

from . import synth
from .detect import ColourBlobDetector, CLASSES
from .homography import estimate_homography, apply_homography
from .idsse_out import track_rows, write_positions_xml, write_sidecar, write_matchinformation_xml
from .tracker import ByteTrackLite

TEAM_ID = {"RED": "PROTO-TEAM-RED", "BLUE": "PROTO-TEAM-BLUE", "BALL": "BALL"}
LICENCE_NOTES = [
    "ByteTrack reference code: MIT (LICENSE checked 16 Dec 2026). Algorithm re-implemented, no code copied.",
    "RF-DETR code: Apache-2.0 per Roboflow licence page. Weights: see README (open item). Not used in this run.",
    "No third-party footage or weights were used in this run.",
]


def _pitch_from_image(h_img_to_pitch, cx, cy):
    return apply_homography(h_img_to_pitch, cx, cy)


DFL_FRAME_OFFSET = 10000  # DFL frame numbers start at 10000 (IdsseParser doc)
KICKOFF = "2026-12-16T00:00:00+00:00"


def run(n_frames=100, out_dir=None, fps=synth.FPS, detector=None):
    detector = detector or ColourBlobDetector()
    # Image pixel corners -> pitch metres, estimated from the four known pitch corners.
    h_img_to_pitch = estimate_homography(
        [img for _, img in synth.PITCH_TO_IMAGE_CORNERS],
        [pitch for pitch, _ in synth.PITCH_TO_IMAGE_CORNERS])

    trackers = {c: ByteTrackLite() for c in CLASSES}
    points = {}            # person_id -> [(frame, x_m, y_m)]
    teams = {}
    per_frame_out = []     # frame -> list of (person_id, class, x_m, y_m)
    truth_frames = []
    det_counts = {c: 0 for c in CLASSES}
    start = time.time()

    for frame_index, frame, truth in synth.generate(n_frames):
        dets = detector.detect(frame, synth.WIDTH, synth.HEIGHT)
        truth_frames.append(truth)
        out_here = []
        for c in CLASSES:
            det_counts[c] += len(dets[c])
            for t in trackers[c].update(dets[c], frame_index):
                pid = "PROTO-%s-%03d" % (c, t.track_id)
                x, y = _pitch_from_image(h_img_to_pitch, t.cx, t.cy)
                points.setdefault(pid, []).append((frame_index, x, y))
                teams[pid] = TEAM_ID[c]
                out_here.append((pid, c, x, y))
        per_frame_out.append(out_here)
    elapsed = time.time() - start

    score = _score(per_frame_out, truth_frames)
    summary = {
        "frames": n_frames,
        "fps": fps,
        "detector": detector.name,
        "detections_per_class": det_counts,
        "tracker_stats": {c: trackers[c].stats for c in CLASSES},
        "tracks_per_class": {c: len({p for p in points if p.startswith("PROTO-%s-" % c)}) for c in CLASSES},
        "seconds_python_total": round(elapsed, 2),
        "score": score,
    }
    if out_dir:
        import os
        os.makedirs(out_dir, exist_ok=True)
        rows = track_rows(points, fps)
        write_positions_xml(os.path.join(out_dir, "PROTO-CLIP-positions.xml"), "PROTO-CLIP-0001",
                            rows, teams, fps, KICKOFF, n_frame_offset=DFL_FRAME_OFFSET)
        red = sorted(p for p in teams if teams[p] == TEAM_ID["RED"])
        blue = sorted(p for p in teams if teams[p] == TEAM_ID["BLUE"])
        write_matchinformation_xml(os.path.join(out_dir, "PROTO-CLIP-matchinformation.xml"), "PROTO-CLIP-0001",
                                   KICKOFF, [("home", TEAM_ID["RED"], red), ("guest", TEAM_ID["BLUE"], blue)],
                                   {TEAM_ID["RED"]: "Prototype Red", TEAM_ID["BLUE"]: "Prototype Blue"})
        counts = {"tracks": len(points), "frames_with_output": sum(1 for f in per_frame_out if f)}
        write_sidecar(os.path.join(out_dir, "PROTO-CLIP-positions.sidecar.json"), "PROTO-CLIP-0001",
                      detector.name, LICENCE_NOTES, counts, n_frames, fps)
        summary["written"] = sorted(os.listdir(out_dir))
    return summary


def _score(per_frame_out, truth_frames):
    """Compare output to truth in pitch metres.

    Error: each output point against the nearest truth object of the same class.
    Recall: each truth object (players and ball) with an output within 1 m in the same frame.
    ID switches: a truth object whose matched output id changes between consecutive frames.
    """
    errors = []
    class_of = {"RED": "RED", "BLUE": "BLUE", "BALL": "BALL"}
    found = 0
    total = 0
    prev_assign = {}
    id_switches = 0
    assigned_ids = {}
    for frame_out, truth in zip(per_frame_out, truth_frames):
        truth_by_class = {}
        for oid, (team, x, y) in truth.items():
            truth_by_class.setdefault(class_of[team], []).append((oid, x, y))
        for pid, c, x, y in frame_out:
            cands = truth_by_class.get(c, [])
            if not cands:
                continue
            best = min(cands, key=lambda t: math.hypot(t[1] - x, t[2] - y))
            errors.append(math.hypot(best[1] - x, best[2] - y))
        assign = {}
        for oid, team, x, y in [(oid, t, xx, yy) for oid, (t, xx, yy) in truth.items()]:
            total += 1
            cands = [(math.hypot(x - ox, y - oy), pid) for pid, c, ox, oy in frame_out
                     if c == class_of[team]]
            if not cands:
                continue
            dist, pid = min(cands)
            if dist <= 1.0:
                found += 1
                assign[oid] = pid
                assigned_ids.setdefault(oid, set()).add(pid)
        for oid, pid in assign.items():
            if oid in prev_assign and prev_assign[oid] != pid:
                id_switches += 1
        prev_assign = {**prev_assign, **assign}
    errors.sort()
    p95 = errors[int(0.95 * (len(errors) - 1))] if errors else None
    return {
        "output_points": len(errors),
        "mean_error_m": round(sum(errors) / len(errors), 3) if errors else None,
        "p95_error_m": round(p95, 3) if p95 is not None else None,
        "max_error_m": round(max(errors), 3) if errors else None,
        "recall_within_1m": round(found / total, 3) if total else None,
        "id_switches": id_switches,
        "ids_per_truth_object": {oid: len(ids) for oid, ids in sorted(assigned_ids.items())},
    }
