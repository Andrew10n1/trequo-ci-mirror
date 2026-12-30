"""Detection stage.

Two detectors share one interface: detect(frame_bytes, width, height) -> {class: [Detection]}.

- ColourBlobDetector: a stand-in that finds the synthetic clip's coloured discs by colour
  and connected components. It runs offline and needs no weights, so the tracker and the
  homography can be tested end to end.
- RfDetrDetector: adapter for RF-DETR (Apache-2.0 code). It imports the rfdetr package
  only when used, so the prototype runs without it. It is not executed in the tests and
  no weights are downloaded here. Weights licence is an open item (see README).
"""
import math
from dataclasses import dataclass


@dataclass
class Detection:
    cx: float
    cy: float
    half: float      # half box size in pixels, used for IoU
    score: float     # 0..1 confidence (fill ratio for the colour detector)


CLASSES = ("RED", "BLUE", "BALL")
EXPECTED_AREA = {"RED": math.pi * 4 ** 2, "BLUE": math.pi * 4 ** 2, "BALL": math.pi * 2 ** 2}
MIN_HALF_BOX = {"RED": 1.0, "BLUE": 1.0, "BALL": 6.0}


def _classify(r, g, b):
    if r >= 180 and g <= 90 and b <= 90:
        return "RED"
    if b >= 180 and r <= 90 and g <= 90:
        return "BLUE"
    if r >= 230 and g >= 230 and b >= 230:
        return "BALL"
    return None


def _components(mask, width, height):
    """4-connected components of a flat 0/1 mask. Returns a list of pixel-index lists."""
    seen = bytearray(width * height)
    out = []
    for start in range(width * height):
        if mask[start] and not seen[start]:
            seen[start] = 1
            stack = [start]
            pixels = []
            while stack:
                p = stack.pop()
                pixels.append(p)
                x = p % width
                y = p // width
                for q in ((p - 1) if x > 0 else -1,
                          (p + 1) if x < width - 1 else -1,
                          (p - width) if y > 0 else -1,
                          (p + width) if y < height - 1 else -1):
                    if q >= 0 and mask[q] and not seen[q]:
                        seen[q] = 1
                        stack.append(q)
            out.append(pixels)
    return out


class ColourBlobDetector:
    """Finds the synthetic clip's discs by colour. Score is the blob's fill of its expected area."""

    name = "colour-blob-stand-in"

    def __init__(self, min_pixels=4):
        self.min_pixels = min_pixels

    def detect(self, frame, width, height):
        n = width * height
        masks = {c: bytearray(n) for c in CLASSES}
        for p in range(n):
            i = p * 3
            label = _classify(frame[i], frame[i + 1], frame[i + 2])
            if label is not None:
                masks[label][p] = 1
        result = {}
        for label in CLASSES:
            dets = []
            for pixels in _components(masks[label], width, height):
                if len(pixels) < self.min_pixels:
                    continue
                xs = [p % width for p in pixels]
                ys = [p // width for p in pixels]
                cx = sum(xs) / len(xs)
                cy = sum(ys) / len(ys)
                radius = math.sqrt(len(pixels) / math.pi)
                score = min(1.0, len(pixels) / EXPECTED_AREA[label])
                # Detector boxes have a minimum size, as real detectors' boxes do. Without it a
                # 2 px-radius ball box cannot overlap its previous box once it moves ~5 px a frame.
                half = max(MIN_HALF_BOX[label], radius)
                dets.append(Detection(cx, cy, half, score))
            result[label] = dets
        return result


class RfDetrDetector:
    """Adapter for RF-DETR. Needs `pip install rfdetr` and a weights file chosen by the owner.

    Not run in this prototype. It is written against the rfdetr predict API as documented
    at the time of writing; verify the call names before use.
    """

    name = "rf-detr"

    # Owner rule (16 Dec 2026, via coordinator): Apache-2.0 sizes only. Platform Model License sizes
    # (Atto, Femto, Pico, XL, 2XL) are refused here.
    ALLOWED_SIZES = ("RFDETRNano", "RFDETRSmall")

    def __init__(self, model_size="RFDETRSmall", threshold=0.1):
        if model_size not in self.ALLOWED_SIZES:
            raise ValueError("RF-DETR size %r is not allowed: use Apache-2.0 sizes only %s"
                             % (model_size, self.ALLOWED_SIZES))
        try:
            import rfdetr  # noqa: F401
        except ImportError as exc:
            raise ImportError("RF-DETR is not installed. Install rfdetr only after the owner "
                              "approves the dependency and the weights licence.") from exc
        self._model_name = model_size
        self._threshold = threshold
        self._model = None

    def _load(self):
        import rfdetr
        self._model = getattr(rfdetr, self._model_name)()
        return self._model

    def detect(self, frame, width, height):
        import numpy as np
        from PIL import Image  # RF-DETR predict takes PIL images or arrays
        model = self._model or self._load()
        arr = np.frombuffer(frame, dtype=np.uint8).reshape(height, width, 3)
        out = model.predict(Image.fromarray(arr), threshold=self._threshold)
        # COCO category ids (91-id scheme): person = 1, sports ball = 37. Team split by jersey colour
        # is not done here, so players come back under "PLAYER", which the colour pipeline does not use.
        # Verified only that the call returns boxes; class-to-object accuracy is not verified.
        dets = {"PLAYER": [], "BALL": []}
        for (x1, y1, x2, y2), cls_id, score in zip(out.xyxy, out.class_id, out.confidence):
            label = {1: "PLAYER", 37: "BALL"}.get(int(cls_id))
            if label is None:
                continue
            cx, cy = (x1 + x2) / 2.0, (y1 + y2) / 2.0
            dets[label].append(Detection(float(cx), float(cy), float(max(x2 - x1, y2 - y1)) / 2.0,
                                         float(score)))
        return dets
