#!/usr/bin/env python3
"""Trequo DETECTED_FROM_VIDEO pipeline CLI (lane W7).

Example (owner PC, personal unpublished use):
  python trequo_detect.py --video clip.mp4 --backend yolo \
      --weights football.pt --corners "120,140 1820,120 1900,980 40,1000" \
      --out clip.tracking.json
Corners are the four pitch corners in pixels, order TL TR BR BL as seen
in a representative frame. Without a trustworthy homography the output
is refused, not fudged. imgsz defaults to 1280.
"""
from __future__ import annotations

import argparse
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import backends
from tracking_core import DEFAULT_IMGSZ, build_clip, evaluate, sha256_file


def parse_corners(text):
    pts = []
    for part in text.replace(";", " ").split():
        x, y = part.split(",")
        pts.append((float(x), float(y)))
    if len(pts) != 4:
        raise SystemExit("--corners needs exactly 4 'x,y' points (TL TR BR BL)")
    return pts


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--video", help="lawfully held video file (personal use)")
    ap.add_argument("--backend", choices=sorted(backends.BACKEND_LICENCES),
                    default="yolo")
    ap.add_argument("--weights", help="weights file (yolo) / checkpoint (rfdetr)")
    ap.add_argument("--rfdetr-size", default="small",
                    choices=["nano", "small", "medium", "large"])
    ap.add_argument("--detections", help="precomputed detections JSON "
                                         "(backend replay-json)")
    ap.add_argument("--corners", required=True,
                    help="'x,y x,y x,y x,y' pitch corners TL TR BR BL, pixels")
    ap.add_argument("--imgsz", type=int, default=DEFAULT_IMGSZ)
    ap.add_argument("--stride", type=int, default=1,
                    help="process every Nth frame (fps divided accordingly)")
    ap.add_argument("--out", required=True)
    ap.add_argument("--ground-truth", help="optional GT clip JSON to score "
                                           "against (honest accuracy report)")
    args = ap.parse_args(argv)

    if args.imgsz < 960:
        print(f"WARNING: imgsz={args.imgsz} below 960; ball recall in "
              "broadcast framing drops sharply. Default is 1280.",
              file=sys.stderr)
    if args.backend == "yolo":
        print("LICENCE FLAG: Ultralytics YOLO weights/code are AGPL-3.0. "
              "Personal unpublished use only; distribution or a network "
              "service requires AGPL source release or an Ultralytics "
              "Enterprise licence.", file=sys.stderr)
        if not (args.video and args.weights):
            raise SystemExit("--backend yolo needs --video and --weights")
        dets, n_frames, fps = backends.detect_yolo(
            args.video, args.weights, imgsz=args.imgsz, stride=args.stride)
        model_name = f"YOLO ({os.path.basename(args.weights)})"
        video_name = os.path.basename(args.video)
        wsha = sha256_file(args.weights)
    elif args.backend == "rfdetr":
        if not args.video:
            raise SystemExit("--backend rfdetr needs --video")
        dets, n_frames, fps = backends.detect_rfdetr(
            args.video, size=args.rfdetr_size, imgsz=args.imgsz,
            stride=args.stride, weights=args.weights)
        model_name = f"RF-DETR {args.rfdetr_size}"
        video_name = os.path.basename(args.video)
        wsha = sha256_file(args.weights) if args.weights else None
    elif args.backend == "replay-json":
        if not args.detections:
            raise SystemExit("--backend replay-json needs --detections")
        dets, n_frames, fps = backends.detect_replay_json(args.detections)
        model_name = "precomputed detections"
        video_name = os.path.basename(args.detections)
        wsha = None
    else:
        raise SystemExit("yolox backend: use replay-json with detections "
                         "exported from YOLOX (Apache-2.0) for now; see "
                         "LICENCES.md route C")

    clip, sidecar = build_clip(
        dets, n_frames, fps, parse_corners(args.corners),
        model_name=model_name,
        model_licence=backends.BACKEND_LICENCES[args.backend],
        video_name=video_name, weights_sha256=wsha, imgsz=args.imgsz)

    with open(args.out, "w") as fh:
        json.dump(clip, fh)
    sidecar_path = args.out + ".provenance.json"
    with open(sidecar_path, "w") as fh:
        json.dump(sidecar, fh, indent=2)
    print(json.dumps(sidecar["quality_gates"], indent=2))
    print(f"wrote {args.out} and {sidecar_path}")
    if not sidecar["quality_gates"]["usable"]:
        print("QUALITY GATE FAILED: clip written for inspection but marked "
              "not usable; do not present its positions as analysis.",
              file=sys.stderr)
    if args.ground_truth:
        with open(args.ground_truth) as fh:
            gt = json.load(fh)
        print("accuracy vs ground truth:",
              json.dumps(evaluate(clip, gt), indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
