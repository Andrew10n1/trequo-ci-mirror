"""Detector backends for tools/tracking. All optional, lazily imported.

Licence summary (checked against direct sources 2026-12-24, LICENCES.md):
- ultralytics YOLO (any version, incl. football fine-tunes): AGPL-3.0.
  Personal, unpublished, non-networked use only in Trequo. Distribution
  or a network service triggers AGPL source-offer or needs the paid
  Ultralytics Enterprise licence. This is flagged, never hidden.
- RF-DETR Nano/Small/Medium/Large (rfdetr package): Apache-2.0.
  COCO classes only (person, sports ball) unless fine-tuned.
- YOLOX (Megvii): Apache-2.0 code and release weights. COCO classes.
Default imgsz is 1280 for every backend: at 640 the ball and far-side
players fall below reliable detection size in broadcast framing.
"""
from __future__ import annotations

from tracking_core import DEFAULT_IMGSZ, Detection

FOOTBALL_CLASSES = {0: "ball", 1: "goalkeeper", 2: "player", 3: "referee"}
# roboflow-jvuqo/football-players-detection class order (verify against
# the actual weights' names at runtime; the CLI prints them and refuses
# to guess when names are present but unrecognised).
NAME_MAP = {
    "ball": "ball", "sports ball": "ball",
    "goalkeeper": "goalkeeper", "player": "player", "person": "player",
    "referee": "referee",
}

BACKEND_LICENCES = {
    "yolo": "AGPL-3.0 (Ultralytics) - personal unpublished use only; "
            "distribution/network service requires AGPL source release "
            "or Ultralytics Enterprise licence",
    "rfdetr": "Apache-2.0 (RF-DETR Nano-Large, Roboflow)",
    "yolox": "Apache-2.0 (YOLOX, Megvii)",
    "replay-json": "n/a (precomputed detections supplied by owner)",
}


def _jersey_colour(frame_bgr, x1, y1, x2, y2):
    """Mean colour of the torso band of a box, or None. Used only for
    anonymous team clustering, never identification."""
    try:
        h, w = frame_bgr.shape[:2]
        xa, xb = max(0, int(x1 + 0.25 * (x2 - x1))), min(w, int(x1 + 0.75 * (x2 - x1)))
        ya, yb = max(0, int(y1 + 0.15 * (y2 - y1))), min(h, int(y1 + 0.45 * (y2 - y1)))
        if xb <= xa or yb <= ya:
            return None
        patch = frame_bgr[ya:yb, xa:xb].reshape(-1, 3)
        # Drop near-green (pitch bleed) pixels before averaging.
        keep = [p for p in patch if not (p[1] > p[2] + 25 and p[1] > p[0] + 25)]
        if len(keep) < 20:
            return None
        b = sum(float(p[0]) for p in keep) / len(keep)
        g = sum(float(p[1]) for p in keep) / len(keep)
        r = sum(float(p[2]) for p in keep) / len(keep)
        return (r, g, b)
    except Exception:
        return None


def detect_yolo(video, weights, imgsz=DEFAULT_IMGSZ, conf=0.10, stride=1):
    """Ultralytics YOLO. AGPL-3.0 - see module docstring."""
    import cv2
    from ultralytics import YOLO

    model = YOLO(weights)
    names = {int(k): str(v).lower() for k, v in model.names.items()}
    unknown = [v for v in names.values() if v not in NAME_MAP]
    if unknown:
        raise SystemExit(f"weights class names {names} not recognised "
                         f"(unknown: {unknown}); refusing to guess mapping")
    cap = cv2.VideoCapture(video)
    fps = cap.get(cv2.CAP_PROP_FPS) or 25.0
    dets, frame_idx, out_idx = [], 0, 0
    while True:
        ok, frame = cap.read()
        if not ok:
            break
        if frame_idx % stride == 0:
            res = model.predict(frame, imgsz=imgsz, conf=conf,
                                verbose=False)[0]
            for box in res.boxes:
                cls = NAME_MAP[names[int(box.cls)]]
                x1, y1, x2, y2 = (float(v) for v in box.xyxy[0])
                dets.append(Detection(
                    frame=out_idx, cls=cls, x=(x1 + x2) / 2, y=y2,
                    w=x2 - x1, h=y2 - y1, conf=float(box.conf),
                    jersey_rgb=_jersey_colour(frame, x1, y1, x2, y2)
                    if cls in ("player", "goalkeeper") else None))
            out_idx += 1
        frame_idx += 1
    cap.release()
    return dets, out_idx, fps / stride


def detect_rfdetr(video, size="small", imgsz=DEFAULT_IMGSZ, conf=0.20,
                  stride=1, weights=None):
    """RF-DETR Nano-Large, Apache-2.0. COCO person/sports-ball unless
    fine-tuned weights are supplied. imgsz is accepted for interface
    parity; RF-DETR uses its native resolution per size (Nano 384,
    Small 512, Medium 576, Large 704) unless resolution is set."""
    import cv2
    import rfdetr

    cls_name = {"nano": "RFDETRNano", "small": "RFDETRSmall",
                "medium": "RFDETRMedium", "large": "RFDETRLarge"}[size]
    kwargs = {}
    if weights:
        kwargs["pretrain_weights"] = weights
    model = getattr(rfdetr, cls_name)(**kwargs)
    cap = cv2.VideoCapture(video)
    fps = cap.get(cv2.CAP_PROP_FPS) or 25.0
    dets, frame_idx, out_idx = [], 0, 0
    while True:
        ok, frame = cap.read()
        if not ok:
            break
        if frame_idx % stride == 0:
            rgb = cv2.cvtColor(frame, cv2.COLOR_BGR2RGB)
            res = model.predict(rgb, threshold=conf)
            for xyxy, c, cid in zip(res.xyxy, res.confidence, res.class_id):
                name = {1: "player", 37: "ball"}.get(int(cid))
                if name is None:
                    continue
                x1, y1, x2, y2 = (float(v) for v in xyxy)
                dets.append(Detection(
                    frame=out_idx, cls=name, x=(x1 + x2) / 2, y=y2,
                    w=x2 - x1, h=y2 - y1, conf=float(c),
                    jersey_rgb=_jersey_colour(frame, x1, y1, x2, y2)
                    if name == "player" else None))
            out_idx += 1
        frame_idx += 1
    cap.release()
    return dets, out_idx, fps / stride


def detect_replay_json(path):
    """Precomputed detections JSON: {fps, n_frames, detections:[{frame,
    cls,x,y,w,h,conf,jersey_rgb?}]}. For evaluation and re-runs."""
    import json
    with open(path) as fh:
        data = json.load(fh)
    dets = [Detection(frame=d["frame"], cls=d["cls"], x=d["x"], y=d["y"],
                      w=d.get("w", 0), h=d.get("h", 0), conf=d["conf"],
                      jersey_rgb=tuple(d["jersey_rgb"])
                      if d.get("jersey_rgb") else None)
            for d in data["detections"]]
    return dets, data["n_frames"], data["fps"]
