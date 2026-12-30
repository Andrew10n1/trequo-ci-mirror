# Lawful weights + footage routes (checked 2026-12-24, direct sources)

Trequo scope: one personal user, unpublished, non-profit, education/
research. Nothing here is legal advice; licences must be re-checked
before any change of scope (distribution, publication, network service).

## Route A — football YOLO weights now (AGPL-3.0, flagged)

- Ultralytics YOLO (v5/v8/11/26), code, pretrained weights **and models
  trained/fine-tuned with it**, are AGPL-3.0 per Ultralytics' own
  licensing page; the alternative is the paid Enterprise licence.
  https://www.ultralytics.com/license
- Football fine-tunes inherit that: e.g.
  `gianpaj/football-players-detection-1` (YOLOv8x, classes
  ball/goalkeeper/player/referee, `weights/best.pt`, AGPL-3.0 on the
  model card, trained on the CC BY 4.0 dataset below) and
  `FrankImLate/detector` (YOLO26s, imgsz 1280 training, AGPL-3.0;
  publisher-reported mAP50 90.7%, ball recall 63.3% — publisher
  numbers, not verified by Trequo).
  https://huggingface.co/gianpaj/football-players-detection-1
  https://huggingface.co/FrankImLate/detector
- AGPL obligations are triggered by distribution and by offering the
  software over a network. Running it privately on the owner's PC for
  personal, unpublished analysis does not by itself trigger the
  source-offer duty. **Hard flag:** if Trequo or the weights are ever
  distributed, published, or served to anyone else, Route A requires
  open-sourcing the whole project under AGPL-3.0 or an Ultralytics
  Enterprise licence. Do not ship these weights in the APK.
- Weak-ball warning from the same model cards: ball recall ~0.40–0.63.
  Ball positions will have gaps; the pipeline reports
  `ball_observed_rate` and never invents the ball.

## Route B — clean licence (Apache-2.0), build our own football weights

- RF-DETR Nano/Small/Medium/Large code + weights: Apache-2.0,
  commercially usable, self-hostable, no fee. Atto/Femto/Pico/XL/2XL
  are Roboflow Platform Model License 1.0 — **do not use** those.
  https://docs.roboflow.com/models/model-licenses
  https://roboflow.com/model-licenses/rf-detr
- Training data: Roboflow `roboflow-jvuqo/football-players-detection-3zvbc`
  (player/goalkeeper/referee/ball) is CC BY 4.0 — attribution required.
  https://universe.roboflow.com/roboflow-jvuqo/football-players-detection-3zvbc
  Caveat, stated on a downstream model card and true generally: CC BY
  covers the annotations/dataset as published; it does not clear
  underlying broadcast-frame rights. Personal unpublished training/use
  only; do not redistribute frames, and do not publish weights trained
  on them without a fresh rights check.
- COCO-pretrained RF-DETR/YOLOX without fine-tuning only gives
  person + sports ball (no referee/goalkeeper split) and a weak ball.
  Usable as a fallback, not the football product.
- YOLOX (Megvii) code and release weights: Apache-2.0.
  https://github.com/Megvii-BaseDetection/YOLOX
- Tracker: ByteTrack algorithm re-implemented in `tracking_core.py`
  (no code copied). `supervision` is MIT if ever needed.
  https://supervision.roboflow.com/llms.txt

## Rejected / not verified

- Random "MIT" YOLOv8 football weights (e.g. aabyzov/easychamp…):
  an MIT label cannot override Ultralytics AGPL on a YOLOv8 fine-tune.
  Treated as AGPL / unusable until proven otherwise.
- RF-DETR football pilots with private datasets or teacher-model
  pseudo-labels (e.g. SAM-distilled, ball AP50:95 ≈ 0.055): licence
  and accuracy both fail the gate.
- COCO-nano at imgsz 640: already known unusable for football ball/
  far-side players; imgsz 1280 is the default everywhere here.

## Footage usable for personal unpublished analysis

1. **Owner-recorded footage** (own matches/training, with the usual
   consent care for minors) — cleanest, always usable.
2. **SoccerNet**: broadcast video is copyrighted; access is NDA-gated,
   research/non-commercial, no redistribution. Owner must personally
   accept the NDA; Trequo must not bundle or share the footage.
   https://www.soccer-net.org/faq · https://www.soccer-net.org/data
3. **CC BY 4.0 dataset frames** (Route B dataset): personal training/
   evaluation with attribution; underlying broadcast rights not
   cleared — no redistribution, no publication.
4. **Never**: scraped publisher streams/embeds, downloaded broadcast
   matches without a licence/NDA, or frames captured from the in-app
   official player (repo AGENTS.md match-study rules).
