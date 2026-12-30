#!/usr/bin/env python3
"""Promote the named evidence set to visual baselines (verify P1-1).

Run ONLY after a person inspected every PNG from a settled head's
visual-evidence branch (MANIFEST.txt candidate SHA verified). Copies via
visual_compare.approve, which refuses blank/tiny/invalid images and
records sha256 + note in android/visual-baselines/manifest.json.
Usage: promote_visual_baselines.py <shots_dir> --note "Inspected CI #N ..."
"""
import argparse, glob, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import visual_compare

PROMOTE = ["rd-new-home.png", "rd-new-learn.png", "rd-new-analyse.png",
           "rd-new-create.png", "rd-new-profile.png",
           "capture-home-settled.png", "capture-learn-settle.png",
           # Lane D render-proof set: hero EditorialGlass Home, Board
           # (stale since CI #1001), narrow and German states. Promoting
           # these widens the pixel gate from 4 to 16 baselines; inspect
           # every one (contact-rp-01.png) before running this.
           "rp-hero-home.png", "rp-hero-board.png", "rp-hero-profile-dark.png",
           "rp-320-home.png", "rp-320xl-board.png", "rp-de-home.png",
           "rp-en-lesson-visual.png", "rd-new-board.png"]
# plus exactly one capture-gallery-t*.png (first sorted), resolved at run time.

def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("shots_dir")
    p.add_argument("--note", required=True,
                   help="inspection verdict naming CI run + head SHA")
    p.add_argument("--baseline-dir", default="android/visual-baselines")
    args = p.parse_args(argv)
    if "#" not in args.note:
        print("ERROR: --note must cite the CI run (e.g. 'Inspected CI #1065 ...')",
              file=sys.stderr); return 2
    gallery = sorted(glob.glob(os.path.join(args.shots_dir,
                                            "capture-gallery-t*.png")))
    if not gallery:
        print("ERROR: no capture-gallery-t*.png in shots dir", file=sys.stderr)
        return 2
    names = PROMOTE + [os.path.basename(gallery[0])]
    missing = [n for n in names
               if not os.path.isfile(os.path.join(args.shots_dir, n))]
    if missing:
        print("ERROR: missing evidence shots:", ", ".join(missing),
              file=sys.stderr); return 2
    try:
        visual_compare.approve(args.baseline_dir, args.shots_dir, names,
                               note=args.note)
    except visual_compare.ImageProblem as ex:
        print("ERROR:", ex, file=sys.stderr); return 2
    print("promoted", len(names), "baselines:", " ".join(names))
    print("next: commit baselines+manifest, delete visual-evidence branch "
          "after inspection, keep --unexpected warn until rest baselined")
    return 0

if __name__ == "__main__":
    sys.exit(main())
