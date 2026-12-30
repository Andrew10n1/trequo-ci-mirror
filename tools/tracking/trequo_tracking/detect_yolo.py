"""Optional Ultralytics YOLO detection adapter (owner's PC only).

Nothing here runs without `ultralytics` (+ its torch/opencv stack)
installed by the owner; the import is lazy and failure is a clear
message with install instructions, never a traceback or a silent
fallback to invented data. Model weights are the owner's to supply —
this tool downloads nothing by itself beyond what Ultralytics does
when handed a bare model name, so pass a local .pt path to stay offline.

Licence flag: Ultralytics YOLO code/weights are AGPL-3.0 (commercial
licence otherwise). Fine for this personal, unpublished use; it would
block distribution — see README.
"""
from __future__ import annotations

from .tracker import Detection

INSTALL_HINT = (
    "Ultralytics YOLO is not installed in this Python environment.\n"
    "On your PC (GPU optional, CPU works but is slow):\n"
    "  python -m pip install ultralytics\n"
    "then re-run with --model <weights.pt>. A football-specific model "
    "(classes player/goalkeeper/referee/ball) works far better than "
    "generic COCO (person/sports ball); either is accepted and mapped "
    "by class name. Weights are not downloaded by this tool: pass a "
    "local .pt path.\n"
    "Licence: Ultralytics is AGPL-3.0 — personal/unpublished use only "
    "unless you take their commercial licence."
)

# Detector class name -> pipeline class. Unknown names are ignored.
CLASS_MAP = {
    "player": "player", "person": "player",
    "goalkeeper": "goalkeeper", "keeper": "goalkeeper",
    "referee": "referee", "ball": "ball", "sports ball": "ball",
}


class DetectorUnavailable(Exception):
    pass


def _load_model(model_path):
    try:
        from ultralytics import YOLO
    except ImportError as exc:
        raise DetectorUnavailable(INSTALL_HINT) from exc
    return YOLO(model_path)


def _jersey_colour(frame_bgr, bbox):
    """Median colour of the torso band of the box (upper-middle),
    returned as RGB. Uses numpy via the frame array; no extra deps."""
    import numpy as np

    x1, y1, x2, y2 = (int(v) for v in bbox)
    h, w = frame_bgr.shape[:2]
    x1, x2 = max(0, x1), min(w, x2)
    # Torso: 25%-60% of box height, central 60% of width (avoids arms,
    # shorts, pitch background at the edges).
    ty1 = max(0, int(y1 + 0.25 * (y2 - y1)))
    ty2 = min(h, int(y1 + 0.60 * (y2 - y1)))
    cx1 = int(x1 + 0.2 * (x2 - x1))
    cx2 = int(x1 + 0.8 * (x2 - x1))
    if ty2 <= ty1 or cx2 <= cx1:
        return None
    patch = frame_bgr[ty1:ty2, cx1:cx2].reshape(-1, 3)
    median_bgr = np.median(patch, axis=0)
    return tuple(int(round(v)) for v in median_bgr[::-1])  # BGR -> RGB


def detect_video(video_path, model_path, *, stride=1, conf=0.15,
                 use_bytetrack=False, device=None, max_frames=None,
                 imgsz=1280):
    """Returns (detections, video_fps, n_output_frames).

    Output frames are renumbered 0..N-1 after striding; output fps is
    video_fps/stride. With use_bytetrack, Ultralytics' ByteTrack ids
    are carried through; otherwise the stdlib tracker associates.
    """
    model = _load_model(model_path)
    try:
        import cv2
    except ImportError as exc:
        raise DetectorUnavailable(
            "opencv-python (cv2) is required to read video and sample "
            "jersey colours; it normally arrives with ultralytics:\n"
            "  python -m pip install ultralytics") from exc
    cap = cv2.VideoCapture(str(video_path))
    if not cap.isOpened():
        raise DetectorUnavailable(f"cannot open video: {video_path}")
    video_fps = cap.get(cv2.CAP_PROP_FPS) or 25.0
    names = model.names  # {class_id: name}
    detections = []
    frame_idx = 0
    out_frame = 0
    try:
        while True:
            ok, frame = cap.read()
            if not ok:
                break
            if frame_idx % stride == 0:
                if use_bytetrack:
                    results = model.track(frame, conf=conf, imgsz=imgsz, persist=True,
                                          tracker="bytetrack.yaml",
                                          device=device, verbose=False)
                else:
                    results = model.predict(frame, conf=conf, imgsz=imgsz,
                                            device=device, verbose=False)
                boxes = results[0].boxes
                for i in range(len(boxes)):
                    cls_name = str(names[int(boxes.cls[i])]).lower()
                    mapped = CLASS_MAP.get(cls_name)
                    if mapped is None:
                        continue
                    bbox = tuple(float(v) for v in boxes.xyxy[i].tolist())
                    colour = (_jersey_colour(frame, bbox)
                              if mapped in ("player", "goalkeeper") else None)
                    track_id = None
                    if use_bytetrack and boxes.id is not None:
                        # Offset per class so player/ball ids never collide
                        # when grouped downstream.
                        base = {"player": 0, "goalkeeper": 100000,
                                "referee": 200000, "ball": 300000}[mapped]
                        track_id = base + int(boxes.id[i])
                    detections.append(Detection(
                        frame=out_frame, cls=mapped, bbox=bbox,
                        confidence=float(boxes.conf[i]), colour=colour,
                        track_id=track_id))
                out_frame += 1
                if max_frames is not None and out_frame >= max_frames:
                    break
            frame_idx += 1
    finally:
        cap.release()
    return detections, video_fps / stride, out_frame
