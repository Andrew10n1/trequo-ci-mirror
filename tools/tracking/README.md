# tools/tracking — DETECTED_FROM_VIDEO pipeline (lane W7)

Offline, owner-PC detection → tracking for footage the owner lawfully
holds. Output is a `trequo.tracking-clip/1` JSON the app already
imports, labelled **DETECTED_FROM_VIDEO** end to end (clip `source`,
`provenance`, app `TrackingSource.DETECTED_FROM_VIDEO`, sidecar
`*.provenance.json` with model, licence, weights SHA-256, imgsz and
quality gates).

Rules that are enforced in code, not just documented:

- **imgsz 1280 default** (CLI warns below 960). Ball/far-side players
  are lost at 640.
- **Never fabricate identities.** Anonymous integer track ids only.
  No name, shirt number, face or re-identification anywhere.
- Teams are jersey-colour clusters labelled "Team A/B (detected)";
  if colour separation fails the gate, players stay `role: "unknown"`
  (app validates, does not draw them as a team).
- Interpolated points are `observed: false`, gaps > 5 frames stay
  empty, no extrapolation, implausible-speed points removed,
  shot-change segments marked unusable, at most one ball per frame.
- Quality gates (homography error, player counts, ball observed rate)
  are printed and stored; a failed gate says so loudly.

## Owner PC, one step (Windows)

```powershell
powershell -ExecutionPolicy Bypass -File tools\tracking\run-owner-pc.ps1 `
  -Video "D:\clips\my-match.mp4" -Corners "200,150 1720,130 1880,950 40,980"
```

Corners = pitch corners in pixels, TL TR BR BL, from a representative
frame. First run creates a venv, installs deps and downloads the
football weights. Default route is AGPL-3.0 — read `LICENCES.md`.
Clean-licence fallback: `-Backend rfdetr` (Apache-2.0, COCO
person/ball only).

## Files

- `tracking_core.py` — stdlib-only homography, ByteTrack-style tracker,
  team clustering, gates, clip builder, ground-truth evaluator.
- `backends.py` — optional YOLO (AGPL) / RF-DETR (Apache) / replay-json.
- `trequo_detect.py` — CLI. `--ground-truth gt.json` prints honest
  precision/recall/position error/ID switches.
- `make_synthetic_sample.py` + `sample/` — lawful synthetic sample
  (generated, no footage/weights) proving plumbing and gates.
  It does **not** measure real-model accuracy.
- `test_tracking.py` — `python3 -m unittest discover -s tools/tracking`
- `requirements-owner-pc.txt` — desktop-only deps, never Android.

## Accuracy honesty

Real-footage accuracy is **not verified** until run on the owner PC
against hand-labelled ground truth (`--ground-truth`). Publisher
model-card numbers (ball recall ≈ 0.40–0.63) say the ball will have
gaps. Synthetic-sample numbers prove the pipeline maths only.
