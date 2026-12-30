# Offline player and ball tracker prototype (R17, R20, R22)

Status: **prototype, offline, synthetic clip only.** Not connected to the Android app.
Branch: `claude/project-thread-i0fhkh` (from `claude/project-thread-zgmsbv`). Nothing merged to `main`.

## What it does

Run on a clip, it produces tracking in the same layout as the IDSSE positions files
(`android/app/src/main/assets/tracking/idsse`):

1. **Detection** (`trackproto/detect.py`): a colour-blob stand-in finds red and blue discs and the
   white ball by colour and connected components. An `RfDetrDetector` adapter is written but
   not run (see licence notes). No weights are downloaded.
2. **Tracking** (`trackproto/tracker.py`): a ByteTrack-style two-stage tracker, one pool per class.
   High-score detections are matched first, then low-score detections may rescue tracks that
   missed. Constant-velocity prediction, greedy IoU matching.
3. **Pitch homography** (`trackproto/homography.py`): image pixels to pitch metres (0..105 x 0..68),
   from four or more pitch-corner pairs, by least squares (DLT). Pure Python.
4. **Output** (`trackproto/idsse_out.py`): `PutDataRequest` XML with `Positions/MetaData/PitchSize`
   and one `FrameSet` per tracked person or ball, `Frame` with `N T X Y D S A M`. Coordinates are
   centre-origin metres, y bottom-to-top, as `IdsseParser` expects (X = x - 52.5, Y = y - 34).
   A sidecar JSON labels the file `data_label: "detected"`, following the existing DFL sidecar
   pattern. The IDSSE sample files do not carry a source label.
5. **Scoring** (`trackproto/pipeline.py`): against ground truth in pitch metres.

Standard library only. No dependency was added, as AGENTS.md requires owner approval for new dependencies.

## Status on the RF-DETR step

- The adapter accepts only `RFDETRNano` and `RFDETRSmall`. It raises on any other size, including the
  Platform Model License sizes. This follows the rule from the coordinator, 16 Dec 2026.
- `rfdetr==1.13.2` is pinned in `requirements-rfdetr.txt`. Owner approved it on 16 Dec 2026 ("yes").
  It is a desktop-only dependency, installed in a separate virtualenv. It is not part of the Android build.
- Checked in a temp venv (outside the repo): RFDETRNano and RFDETRSmall load. Their weights download
  from Roboflow's CDN on first use (Nano 349 MB, MD5 checked). Predict returns boxes on a synthetic
  frame. Nano returned spurious boxes at threshold 0.1; Small returned none at 0.3.
- **Not verified:** whether the COCO class ids (person 1, sports ball 37) match real players and ball.
  No real footage was used, so accuracy is unknown. The adapter is not wired into the pipeline, which
  still uses the colour detector.
- Android model runtime: not added, as instructed. Waiting for a phone speed test.

## Run

```bash
python3 tools/tracker-prototype/run_prototype.py --frames 100 --out /tmp/trackproto
python3 -m unittest discover -s tools/tracker-prototype -p 'test_*.py'
```

## Results (run 16 Dec 2026, this container, 4 vCPU, Python 3.13)

Also run: the repo's Java `IdsseParser` on the output (see verify/). Passed (format only).

Synthetic 100-frame clip (4 s at 25 fps; 12 players, 1 ball; no real footage):

| Measure | Result |
|---|---|
| Unit tests (11) | all pass |
| Player and ball recall within 1 m | 100% (1300 of 1300 object-frames) |
| Mean / p95 / max position error (m) | 0.18 / 0.29 / 0.40 |
| ID switches | 0; one track per object |
| Detections (red / blue / ball) | 600 / 600 / 100 |
| Python run time, 100 frames | about 1.9 s |

What these results do and do not show:
- They show the pipeline works end to end and the XML is well formed in the IDSSE layout.
- The homography was estimated from the same corners the synthetic camera was built with, so the
  error is close to a self-check. A real clip needs pitch-line keypoints or a user's four-corner
  tap, and the error will be larger.
- The synthetic ball moves about 0.9 m per frame and players never overlap. Crowded scenes, occlusion
  and camera motion are untested.
- The low-score second stage has unit-test coverage only. This clip produced no low-score detections.
- The IDSSE XML was checked by the repo's own `IdsseParser` (Java, compiled from the repo sources
  with `org.json` from Maven Central, test-only, not added to the repo). Result: 12 players mapped
  from the matchinformation file, 100 frames parsed from frame 10000, ball present. Command:
  see `verify/IdsseCheck.java`. This checks the format only, not that the Android app shows it.
- `M` is written as "2", as in the sample. The parser reads `M` other than "0" as detected, and its
  doc comment says 1 = measured. Our output is detected data, so the sidecar carries the label.

## Licence findings (checked 16 Dec 2026)

| Item | Licence | How checked | Use in prototype |
|---|---|---|---|
| ByteTrack code (github.com/FoundationVision/ByteTrack) | MIT | Read the LICENSE file on the default branch | Algorithm re-implemented; no code copied. If code is copied later, keep the MIT notice |
| RF-DETR code (`rfdetr` package) | Apache-2.0 | Roboflow licence page (roboflow.com/model-licenses/rf-detr) | Adapter written, not run. Not added as a dependency (see Status) |
| RF-DETR weights, Nano and Small | Apache-2.0 | Roboflow licence page | The only sizes the adapter accepts (enforced in code and in a unit test). Downloaded once to a temp cache, outside the repo |
| RF-DETR weights, Medium and Large | Apache-2.0 | Roboflow licence page | Not used in this prototype |
| RF-DETR weights, Atto/Femto/Pico/XL/2XL | Roboflow Platform Model License 1.0 | Roboflow licence page | **Not usable offline on own hardware without a Roboflow Enterprise add-on**; needs a plan in good standing. Do not use without owner decision |
| RF-DETR COCO-pretrained weights: training-data terms | Not verified | The licence page does not list COCO or Objects365 checkpoints | **Open item.** COCO annotations are CC BY 4.0, but the images carry varied Flickr-source terms. Needs a check before any weights ship |
| Synthetic clip | Generated by this repo's code | n/a | No third-party footage used |

The GitHub repositories for RF-DETR were not read: this session's GitHub access covers only the
Trequo repository. The RF-DETR licence was taken from Roboflow's published licence page.

## Android feasibility (for the owner's decision; nothing measured on a device)

- **Homography, tracker, XML writer**: small pure-Java ports are feasible. They are arithmetic and
  greedy matching on at most a few dozen objects per frame. No new dependency needed.
- **Detection**: the detector is the hard part. Running RF-DETR on Android means exporting a model
  (e.g. to ONNX or TFLite), adding an inference runtime, and checking the speed on a real phone.
  Those are new dependencies and need owner approval. **Not verified.**
- **Offline step**: a 90-minute match would take many hours of detection on this container's
  CPU, so full-match detection needs a desktop or a one-off offline run, with the output file
  then loaded on the phone. That matches R22's "analysed on the device" only if a phone can
  manage the run. This is a choice for the owner.
- **Licence gate before any weights ship on device**: see the open items above. The Roboflow
  Platform Model License variants are not usable offline on own hardware without an Enterprise add-on.
- **Next proof steps** (R17 order): (1) one real clip the owner has rights to, with a four-corner tap for the
  homography; (2) the same clip through a real detector, with the detected output in the same replay
  view; (3) the full 90 minutes only after both pass.

## Not done in this thread

- No real footage, no third-party video, no weights downloaded.
- No Android code changed, no UI changed, no lessons or TifoStyle touched.
- No test on the real IDSSE match through the Java parser.
