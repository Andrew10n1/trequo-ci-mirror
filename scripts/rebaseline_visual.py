#!/usr/bin/env python3
"""Rebaseline the cd-* pixel baselines from INSPECTED renders. No blind path.

The cd-* baselines (android/visual-baselines) predate the cinematic
elevation UI, so visual_compare.py correctly reports large DIFFs
(Semaphore 6ec800da: cd-1x 0.447, cd-320xl 0.173, cd-320xl-end 0.032,
cd-nomatch-1x 0.228). Those diffs are presumably the intentional redesign,
but a diff ratio cannot prove that: only a person looking at the renders
can. This tool therefore REFUSES (exit 2, nothing copied) unless given all
of:

  --candidate-sha SHA    exact commit the renders came from (7-40 hex)
  --renders DIR          dir holding the candidate cd-*.png renders
  --inspected-by NAME    who looked at the renders (not a placeholder)
  --contact-sheet PATH   the contact-sheet PNG they inspected
                         (render_contact_sheet.py: <shots>/contact/contact-cd-01.png);
                         its sha256 is recorded, so the inspected artifact
                         is pinned, not just claimed

It copies ONLY the cd-* baselines that already exist in --baseline-dir
(default android/visual-baselines), each verified present in --renders,
>2KB, a valid non-blank PNG (visual_compare.approve re-checks). A cd-*.png
in --renders with no existing baseline is refused, not silently added:
adding a baseline is a separate reviewed decision. Non-cd renders
(capture-/rd-/edit-/rp- evidence) are never copied here.

manifest.json entries gain candidate_sha, inspected_by, inspected_date
(UTC), contact_sheet {name, sha256} and render size, next to the sha256 +
note visual_compare.approve already records. Thresholds are untouched:
rebaselining is the inspected answer to a DIFF, never a wider tolerance.

Usage (after inspecting the cloud renders + contact sheet):
  python3 scripts/rebaseline_visual.py \
    --candidate-sha <full-40-hex-sha> \
    --renders android/app/build/shots \
    --inspected-by "<name>" \
    --contact-sheet android/app/build/shots/contact/contact-cd-01.png
"""
import argparse
import datetime
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import visual_compare as vc

MIN_RENDER_BYTES = 2048  # >2KB, same floor visual_evidence_gate.py uses
_PLACEHOLDER_INSPECTORS = frozenset(
    ('', '-', 'todo', 'tbd', 'unknown', 'none', 'n/a', 'me', 'x'))
_SHA_RE = re.compile(r'^[0-9a-fA-F]{7,40}$')


class Refusal(Exception):
    """Rebaseline refused; nothing was copied."""


def _is_within(path, directory):
    path = os.path.realpath(path)
    directory = os.path.realpath(directory)
    return path == directory or path.startswith(directory + os.sep)


def validate(candidate_sha, renders, inspected_by, contact_sheet,
             baseline_dir):
    """Return sorted cd-* baseline names to copy, or raise Refusal.

    Pure validation: reads only, copies nothing, so every refusal path is
    all-or-nothing."""
    if not candidate_sha or not _SHA_RE.match(candidate_sha.strip()):
        raise Refusal('--candidate-sha must be a 7-40 hex commit SHA, got %r'
                      % (candidate_sha,))
    inspector = (inspected_by or '').strip()
    if inspector.lower() in _PLACEHOLDER_INSPECTORS or len(inspector) < 2:
        raise Refusal('--inspected-by must name who inspected the renders, '
                      'got %r' % (inspected_by,))
    if not renders or not os.path.isdir(renders):
        raise Refusal('--renders dir not found: %s' % (renders,))
    if not os.path.isdir(baseline_dir):
        raise Refusal('baseline dir not found: %s' % (baseline_dir,))
    if _is_within(renders, baseline_dir) and _is_within(baseline_dir, renders):
        raise Refusal('--renders and --baseline-dir are the same dir; '
                      'rebaselining from the baselines themselves proves nothing')
    if not contact_sheet or not os.path.isfile(contact_sheet):
        raise Refusal('--contact-sheet file not found: %s' % (contact_sheet,))
    if _is_within(contact_sheet, baseline_dir):
        raise Refusal('--contact-sheet is inside the baseline dir; it must be '
                      'the inspected render artifact, not a baseline')
    if os.path.getsize(contact_sheet) <= MIN_RENDER_BYTES:
        raise Refusal('--contact-sheet %s is <=2KB (%d bytes); not a real '
                      'contact sheet' % (contact_sheet,
                                          os.path.getsize(contact_sheet)))
    try:
        sheet = vc.load(contact_sheet)
    except vc.ImageProblem as e:
        raise Refusal('--contact-sheet %s: %s' % (contact_sheet, e))
    if vc.is_blank(sheet):
        raise Refusal('--contact-sheet %s is a single colour (blank)'
                      % (contact_sheet,))
    # If render_contact_sheet.py left a MANIFEST.json next to the sheet, the
    # candidate it names must be the candidate being rebaselined: inspecting
    # one commit's renders must not bless another commit's baselines.
    contact_manifest = os.path.join(os.path.dirname(
        os.path.abspath(contact_sheet)), 'MANIFEST.json')
    if os.path.isfile(contact_manifest):
        try:
            recorded = json.load(open(contact_manifest)).get('candidate_sha')
        except (OSError, ValueError, AttributeError):
            recorded = None
        if recorded and not str(recorded).lower().startswith(
                candidate_sha.strip().lower()) \
                and not candidate_sha.strip().lower().startswith(
                    str(recorded).lower()):
            raise Refusal('contact MANIFEST.json candidate_sha %s does not '
                          'match --candidate-sha %s'
                          % (recorded, candidate_sha))

    names = sorted(n for n in vc.pngs(baseline_dir) if n.startswith('cd-'))
    if not names:
        raise Refusal('no cd-*.png baselines in %s; nothing to rebaseline'
                      % (baseline_dir,))
    extra = sorted(n for n in vc.pngs(renders)
                   if n.startswith('cd-') and n not in names)
    if extra:
        raise Refusal('renders contain cd-* with no existing baseline (%s); '
                      'adding a baseline is a separate reviewed decision, '
                      'refusing to add it silently' % ', '.join(extra))
    for n in names:
        src = os.path.join(renders, n)
        if not os.path.isfile(src):
            raise Refusal('%s: missing from --renders %s' % (n, renders))
        size = os.path.getsize(src)
        if size <= MIN_RENDER_BYTES:
            raise Refusal('%s: render is <=2KB (%d bytes) in %s'
                          % (n, size, renders))
        try:
            im = vc.load(src)
        except vc.ImageProblem as e:
            raise Refusal('%s: %s' % (n, e))
        if min(im.size) < vc.MIN_SIDE:
            raise Refusal('%s: render too small (%dx%d)' % ((n,) + im.size))
        if vc.is_blank(im):
            raise Refusal('%s: render is a single colour (blank), refusing '
                          'to baseline' % n)
    return names


def rebaseline(candidate_sha, renders, inspected_by, contact_sheet,
               baseline_dir='android/visual-baselines', today=None):
    """Validate, then copy cd-* baselines + record provenance. Returns names."""
    names = validate(candidate_sha, renders, inspected_by, contact_sheet,
                     baseline_dir)
    sha = candidate_sha.strip().lower()
    inspector = inspected_by.strip()
    date = (today or datetime.datetime.now(datetime.timezone.utc).date()
            ).isoformat()
    sizes = {}
    for n in names:
        im = vc.load(os.path.join(renders, n))
        sizes[n] = '%dx%d' % im.size
    metadata = dict(
        candidate_sha=sha,
        inspected_by=inspector,
        inspected_date=date,
        contact_sheet=dict(name=os.path.basename(contact_sheet),
                           sha256=vc.sha256(contact_sheet)),
    )
    note = ('Rebaselined from inspected renders at %s by %s on %s; '
            'contact sheet %s sha256 %s.'
            % (sha, inspector, date, metadata['contact_sheet']['name'],
               metadata['contact_sheet']['sha256']))
    # approve re-validates every image before copying any, and records
    # sha256 + note + metadata per manifest entry.
    vc.approve(baseline_dir, renders, names, note=note, metadata=metadata)
    for n in names:
        print('rebaselined %s (%s, sha256 %s)'
              % (n, sizes[n], vc.sha256(os.path.join(baseline_dir, n))))
    print('candidate %s inspected by %s on %s; contact sheet %s sha256 %s'
          % (sha, inspector, date, metadata['contact_sheet']['name'],
             metadata['contact_sheet']['sha256']))
    print('next: run visual_compare.py compare (expect cd-* OK), commit '
          'baselines + manifest.json together')
    return names


def main(argv=None):
    p = argparse.ArgumentParser(
        description=__doc__,
        formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument('--candidate-sha', required=True,
                   help='exact commit SHA the renders came from')
    p.add_argument('--renders', required=True,
                   help='dir holding the candidate cd-*.png renders')
    p.add_argument('--inspected-by', required=True,
                   help='who inspected the renders/contact sheet')
    p.add_argument('--contact-sheet', required=True,
                   help='contact-sheet PNG that was inspected')
    p.add_argument('--baseline-dir', default='android/visual-baselines')
    args = p.parse_args(argv)
    try:
        rebaseline(args.candidate_sha, args.renders, args.inspected_by,
                   args.contact_sheet, args.baseline_dir)
    except (Refusal, vc.ImageProblem) as e:
        print('REFUSED:', e, file=sys.stderr)
        return 2
    return 0


if __name__ == '__main__':
    sys.exit(main())
