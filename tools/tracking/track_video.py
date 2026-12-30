#!/usr/bin/env python3
"""Video -> Trequo tracking clip JSON + quality report. Personal use only.

  python3 tools/tracking/track_video.py match.mp4 \
      --model football-yolo.pt --calibration calibration.json \
      --out clip.json [--quality clip.quality.json] [--stride 3]

or from precomputed detections (no ML deps; also how tests drive it):

  python3 tools/tracking/track_video.py --detections dets.json \
      --calibration calibration.json --fps 10 --out clip.json

Detections JSON: {"fps": 10, "nFrames": 500, "detections":
  [{"frame":0,"cls":"player","bbox":[x1,y1,x2,y2],"confidence":0.9,
    "colour":[200,30,30]}]}   colour/trackId optional.

Output imports in the app via TrackingImport.fromClipJson
(trequo.tracking-clip/1). Provenance is DETECTED_FROM_VIDEO: estimated
positions from one camera, off-camera players absent, never measured.
Exit: 0 written, 2 refused by a quality gate / bad input, 3 detector
unavailable (install instructions printed).
"""
import argparse
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

from trequo_tracking.detect_yolo import DetectorUnavailable, detect_video
from trequo_tracking.geometry import load_calibration
from trequo_tracking.pipeline import GateRefusal, run_pipeline
from trequo_tracking.teams import hex_to_rgb
from trequo_tracking.tracker import Detection


def load_detections(path):
    data = json.loads(Path(path).read_text(encoding="utf-8"))
    dets = []
    for raw in data["detections"]:
        colour = raw.get("colour")
        dets.append(Detection(
            frame=int(raw["frame"]), cls=str(raw["cls"]),
            bbox=tuple(float(v) for v in raw["bbox"]),
            confidence=float(raw["confidence"]),
            colour=tuple(colour) if colour else None,
            track_id=raw.get("trackId")))
    return dets, data.get("fps"), data.get("nFrames")


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("video", nargs="?", help="input video (owner-recorded / lawfully cleared footage only)")
    ap.add_argument("--detections", help="precomputed detections JSON instead of video")
    ap.add_argument("--model", help="local YOLO weights .pt (football classes preferred)")
    ap.add_argument("--calibration", required=True,
                    help="calibration JSON: 4+ image->pitch points (see README)")
    ap.add_argument("--out", required=True, help="output clip JSON")
    ap.add_argument("--quality", help="quality report JSON (default: <out>.quality.json)")
    ap.add_argument("--stride", type=int, default=1,
                    help="process every Nth video frame (output fps = video fps / stride)")
    ap.add_argument("--fps", type=float, help="output fps (detections mode)")
    ap.add_argument("--conf", type=float, default=0.15,
                    help="detector confidence floor (low dets feed ByteTrack stage 2)")
    ap.add_argument("--imgsz", type=int, default=1280,
                    help="detector input size; 1280 roughly doubles small-player recall vs 640 on wide shots (verified 2026-12-23)")
    ap.add_argument("--tracker", choices=("stdlib", "bytetrack"), default="stdlib",
                    help="stdlib = built-in ByteTrack-style tracker; bytetrack = Ultralytics'")
    ap.add_argument("--device", help="e.g. 0 for first GPU, cpu to force CPU")
    ap.add_argument("--home-name", default="Home")
    ap.add_argument("--away-name", default="Away")
    ap.add_argument("--home-colour", help="#RRGGBB jersey hint so the right cluster is home")
    ap.add_argument("--home-attacks", choices=("left", "right"),
                    help="only if you actually know it; omitted = not stated")
    ap.add_argument("--fill-gaps", type=int, default=5,
                    help="fill gaps up to N frames as observed=false (0 = never)")
    ap.add_argument("--max-calibration-rms", type=float, default=1.0)
    ap.add_argument("--rights-attested", action="store_true",
                    help="attest this is owner-recorded / lawfully cleared "
                         "footage you may analyse (never publisher streams)")
    ap.add_argument("--allow-long", action="store_true",
                    help="write even over the app's 7500-frame import cap")
    args = ap.parse_args(argv)

    try:
        calibration = json.loads(Path(args.calibration).read_text(encoding="utf-8"))
        homography = load_calibration(calibration)
    except (OSError, ValueError, KeyError) as exc:
        print(f"calibration error: {exc}", file=sys.stderr)
        return 2

    model_label = ""
    source_video = None
    try:
        if args.detections:
            detections, fps, n_frames = load_detections(args.detections)
            fps = args.fps or fps
            if not fps or not n_frames:
                print("detections JSON needs fps and nFrames (or --fps)",
                      file=sys.stderr)
                return 2
            model_label = "precomputed detections"
        elif args.video:
            if not args.model:
                print("--model <weights.pt> is required for video input",
                      file=sys.stderr)
                return 2
            detections, fps, n_frames = detect_video(
                args.video, args.model, stride=max(1, args.stride),
                conf=args.conf, use_bytetrack=args.tracker == "bytetrack",
                device=args.device, imgsz=args.imgsz)
            model_label = f"YOLO {Path(args.model).name}"
            source_video = Path(args.video).name
        else:
            print("give a video path or --detections", file=sys.stderr)
            return 2
    except DetectorUnavailable as exc:
        print(str(exc), file=sys.stderr)
        return 3
    except (OSError, ValueError, KeyError) as exc:
        print(f"input error: {exc}", file=sys.stderr)
        return 2

    try:
        clip, quality = run_pipeline(
            detections, homography, fps=float(fps), n_frames=int(n_frames),
            home_name=args.home_name, away_name=args.away_name,
            home_colour=hex_to_rgb(args.home_colour) if args.home_colour else None,
            home_attacks=args.home_attacks, source_video=source_video,
            model_label=model_label, fill_gaps=args.fill_gaps,
            max_calibration_rms_m=args.max_calibration_rms,
            allow_long=args.allow_long,
            rights_attested=args.rights_attested)
    except GateRefusal as exc:
        print(f"REFUSED: {exc}", file=sys.stderr)
        return 2

    out = Path(args.out)
    out.write_text(json.dumps(clip), encoding="utf-8")
    quality_path = Path(args.quality) if args.quality else \
        out.with_suffix(".quality.json")
    quality_path.write_text(json.dumps(quality, indent=2), encoding="utf-8")
    print(f"wrote {out} ({quality['framesWritten']} frames, "
          f"{quality['playerTracks']} player tracks, mean "
          f"{quality['meanObservedPlayersPerFrame']} players/frame, "
          f"ball {quality['ballCoveragePct']}%, calibration RMS "
          f"{quality['calibration']['rmsErrorM']} m)")
    print(f"quality: {quality_path}")
    for warning in quality["warnings"]:
        print(f"warning: {warning}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
