"""Run the offline tracker prototype on the synthetic clip. Stdlib only.

Usage:
    python3 tools/tracker-prototype/run_prototype.py --frames 100 --out /tmp/trackproto
Writes an IDSSE-format positions XML and a sidecar JSON labelled "detected".
No third-party footage or model weights are used.
"""
import argparse
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from trackproto.pipeline import run  # noqa: E402


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--frames", type=int, default=100)
    parser.add_argument("--out", default=None, help="directory for the XML and sidecar")
    args = parser.parse_args()
    summary = run(n_frames=args.frames, out_dir=args.out)
    print(json.dumps(summary, indent=2))


if __name__ == "__main__":
    main()
