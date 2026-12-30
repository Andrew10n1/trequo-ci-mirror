# capture-compare — reference vs Android motion comparison

> **Superseded/current-state note, 21 Dec 2026:** personal, unpublished, non-profit education/research for one owner (legal/hosting/signing not blockers); 570 lessons/12 tracks; reader visuals ENABLED=true, no reduced-motion blocker; CAF/Zamalek fresh via Koora personal fetch + API-Football archive (not link-only); D-Jugend entwurf, co-trainer approve-ready; translation checked, no native reviewer available (reviewed 0, drafts labelled); only four reference videos Qatar 7/Planets 5/Netflix 5/Awwwards 6; Resource Hub in Match Search; honest A60/B70/C60/D45. Detail: [STATE-2026-12-21.md](../../docs/STATE-2026-12-21.md). Lines below that disagree describe their date, not today.


Landed as `scripts/capture-compare/`. Reference clips are owner-local,
not in repo (see `references.json` file_glob). Local only, **not a CI gate** (IMPLEMENTATION-SPEC-P1 §5).
Needs `ffmpeg`/`ffprobe` + Python Pillow. No push from staging.

References: Qatar 21.42s 720×720, Planets 10.70s 720×720, Netflix 10.50s
720×540, Awwwards museum 12.05s 720×720 (brief said ~23s — owner to confirm).
**Only four reference videos are used (owner, 21 Dec 2026): Qatar, Planets, Netflix, Awwwards.** Reel is not coming and is not a blocker; Inside Run clip is absent. Commands may note them as optional absent references, never as gaps to close;
nothing is substituted or faked. Windows in `references.json` come from
REFERENCE-MAP.md (±0.5s, refine at 30fps during the slice).

## Commands (run from this directory)

```bash
python3 capture_compare.py verify [--android captures/learn-expand.mp4] [--strict]
python3 capture_compare.py probe --clip qatar            # or: probe file.mp4 [...]
python3 capture_compare.py cut-reference --clip qatar --window hero-swap --out cuts/qatar-hero-swap.mp4
python3 capture_compare.py cut-reference --clip netflix --all --outdir cuts
python3 capture_compare.py side-by-side --reference cuts/netflix-expand.mp4 \
    --android captures/learn-expand.mp4 --out compare/learn-expand.mp4 \
    --height 540 --fps 30 --frames-dir compare/learn-expand-frames \
    --report compare/CAPTURE-REPORT.md
python3 capture_compare.py side-by-side ... --slowmo     # 0.25x version
python3 capture_compare.py contact-sheet --reference cuts/qatar-hero-swap.mp4 \
    --android captures/home-swap.mp4 --out compare/home-sheet.png
python3 capture_compare.py contact-sheet --capture-dir ../../consolidated/android/app/build/shots \
    --out compare/capture-set-sheet.png                  # Robolectric capture-*.png grid
python3 capture_compare.py measure --a settled-before.png --b landed-after.png   # landing diff %
python3 capture_compare.py measure --sequence frames/    # frame-to-frame diff %
python3 capture_compare.py measure --geometry geometry.json
python3 -m unittest -v                                   # synthetic-image unit tests
```

`side-by-side` normalises both inputs to the same height/fps, trims to the
shorter cut, burns in REFERENCE|ANDROID labels, reports duration delta %,
and `--frames-dir` extracts start/mid/end PNGs from both sides (annotate
crop bounds / mask edge / peek on those; geometry numbers go through
`measure --geometry`, see below).

## When Android capture exists (the real workflow)

1. Record on device/emulator at fixed resolution/rotation, trigger at the
   same point as the reference window:
   `./record-android.sh learn-expand 6` on Linux/macOS, or
   `.\record-android.ps1 -Name learn-expand -Seconds 6` on Windows
   (adb `screenrecord` + `dumpsys gfxinfo` framestats for frame pacing;
   scripted `adb input tap/swipe` coordinates recorded per device).
   Full protocol: `docs/engineering/CAPTURE-PROTOCOL.md`. Uncut pilot (§5.5): library → Inside
   Run → commit → reveal → drill → edit/save/reopen → Game Model → Back
   restore, plus search / sheet / error-offline / animation-off states.
2. `verify --android captures/learn-expand.mp4` — durations/fps/resolution
   + gaps (Reel/Inside Run noted as optional absent references only).
3. Cut the matching reference window, `side-by-side` (+ `--slowmo`),
   `contact-sheet`. Compare pixel by pixel: crop bounds, mask edge and
   direction, parallax, type position, neighbour peek, settle frame.
4. `measure` landing diff (critique method: % sampled pixels, stride 6,
   luminance Δ>12; tolerance <0.5%) on settled-before vs landed-after
   frames — from Robolectric `capture-{home,learn,reader}-{fwd,rev}-t{000,
   100,200,300,385,500,700}.png` in `build/shots` and/or video frames.
   Peek/mask/dock: write the `CAPTURE` log numbers to `geometry.json`
   (`{"density":3,"peek_px":…,"frame_width_px":1080,"mask_ramp_px":…,
   "dock_bounds_px":[l,t,r,b],"hero_bounds_px":[…],"frame_height_px":2280}`)
   and run `measure --geometry geometry.json` for dp + shares
   (peek reference range 3–8% of width; current strip ≈19% — known gap).
5. Fill the gap/reason/next-correction lines in `CAPTURE-REPORT.md`.
   Outside ±10% duration tolerance or landing ≥0.5% = not done.
   **Never "done" on stills**: Robolectric frames are fraction-stepped and
   prove geometry, not frame pacing — pacing needs the device/emulator
   recording + gfxinfo tier, reported separately.

## Test outputs

`test-output/` holds a TEST-ONLY end-to-end run using a reference cut as a
stand-in for the Android side (labelled `TEST-ONLY` in-frame). It proves
the tooling pipeline only — no Android capture exists yet, and it says
nothing about Trequo's actual motion or frame pacing.
