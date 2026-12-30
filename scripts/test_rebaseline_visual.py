import datetime
import hashlib
import json
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(__file__))
from PIL import Image
import rebaseline_visual as rb
import visual_compare as vc

SHA = '6ec800da' + '0' * 32  # 40-hex candidate, Semaphore-shaped
CD = ['cd-1x.png', 'cd-320xl.png', 'cd-320xl-end.png', 'cd-nomatch-1x.png']


def noisy(size=(200, 240), seed=0):
    """Non-blank PNG comfortably over 2KB (deterministic random pixels;
    a smooth gradient compresses under the 2KB floor)."""
    import random
    data = random.Random(seed).randbytes(size[0] * size[1] * 3)
    return Image.frombytes('RGB', size, data).convert('RGBA')


def tiny(size=(70, 70)):
    """Non-blank PNG under 2KB (solid + patch compresses small)."""
    im = Image.new('RGBA', size, (20, 30, 40, 255))
    for x in range(30):
        for y in range(30):
            im.putpixel((x, y), (200, 10, 10, 255))
    return im


class Rebaseline(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.base = os.path.join(self.tmp.name, 'baselines')
        self.renders = os.path.join(self.tmp.name, 'shots')
        os.makedirs(self.base)
        os.makedirs(os.path.join(self.renders, 'contact'))
        for i, n in enumerate(CD):
            noisy(seed=i).save(os.path.join(self.base, n))       # old UI
            noisy(seed=100 + i).save(os.path.join(self.renders, n))  # new UI
        man = {n: {'sha256': vc.sha256(os.path.join(self.base, n)),
                   'note': 'old'} for n in CD}
        json.dump(man, open(os.path.join(self.base, 'manifest.json'), 'w'))
        self.sheet = os.path.join(self.renders, 'contact', 'contact-cd-01.png')
        noisy((400, 300), seed=7).save(self.sheet)
        # Evidence renders sit next to cd-* in a real shots dir.
        noisy(seed=3).save(os.path.join(self.renders, 'rp-hero-home.png'))
        self.before = {n: vc.sha256(os.path.join(self.base, n)) for n in CD}

    def tearDown(self):
        self.tmp.cleanup()

    def run_rb(self, **over):
        kw = dict(candidate_sha=SHA, renders=self.renders,
                  inspected_by='Andrew', contact_sheet=self.sheet,
                  baseline_dir=self.base,
                  today=datetime.date(2026, 12, 25))
        kw.update(over)
        return rb.rebaseline(**kw)

    def assert_unchanged(self):
        self.assertEqual(
            {n: vc.sha256(os.path.join(self.base, n)) for n in CD},
            self.before)
        self.assertEqual(vc.pngs(self.base), sorted(CD))

    def test_happy_path_copies_only_cd_and_records_provenance(self):
        names = self.run_rb()
        self.assertEqual(names, sorted(CD))
        for n in CD:
            self.assertEqual(vc.sha256(os.path.join(self.base, n)),
                             vc.sha256(os.path.join(self.renders, n)))
        # Evidence render was not copied into baselines.
        self.assertEqual(vc.pngs(self.base), sorted(CD))
        self.assertEqual(vc.verify_manifest(self.base), [])
        man = json.load(open(os.path.join(self.base, 'manifest.json')))
        sheet_sha = hashlib.sha256(open(self.sheet, 'rb').read()).hexdigest()
        for n in CD:
            entry = man[n]
            self.assertEqual(entry['candidate_sha'], SHA)
            self.assertEqual(entry['inspected_by'], 'Andrew')
            self.assertEqual(entry['inspected_date'], '2026-12-25')
            self.assertEqual(entry['contact_sheet'],
                             {'name': 'contact-cd-01.png',
                              'sha256': sheet_sha})
            self.assertIn(SHA, entry['note'])
        # And the gate now passes against the same renders.
        ok, rep = vc.compare_dirs(self.base, self.renders, unexpected='warn')
        self.assertTrue(ok)
        self.assertEqual(vc.summarize(rep)['untracked-evidence'], 1)

    def test_refuses_bad_or_missing_candidate_sha(self):
        for bad in ('', 'xyz', '6ec800', 'g' * 40, SHA + '0', None):
            with self.assertRaises(rb.Refusal, msg=repr(bad)):
                self.run_rb(candidate_sha=bad)
        self.assert_unchanged()

    def test_refuses_placeholder_inspector(self):
        for bad in ('', '  ', 'TODO', 'unknown', 'none', '-', 'x', None):
            with self.assertRaises(rb.Refusal, msg=repr(bad)):
                self.run_rb(inspected_by=bad)
        self.assert_unchanged()

    def test_refuses_missing_renders_or_contact_sheet(self):
        with self.assertRaises(rb.Refusal):
            self.run_rb(renders=os.path.join(self.tmp.name, 'nope'))
        with self.assertRaises(rb.Refusal):
            self.run_rb(contact_sheet=os.path.join(self.tmp.name, 'nope.png'))
        with self.assertRaises(rb.Refusal):
            self.run_rb(contact_sheet='')
        self.assert_unchanged()

    def test_refuses_tiny_blank_or_invalid_contact_sheet(self):
        tiny_path = os.path.join(self.tmp.name, 'tiny.png')
        tiny().save(tiny_path)
        self.assertLessEqual(os.path.getsize(tiny_path), 2048)
        with self.assertRaises(rb.Refusal):
            self.run_rb(contact_sheet=tiny_path)
        blank = os.path.join(self.tmp.name, 'blank.png')
        Image.new('RGBA', (400, 300), (32, 20, 56, 255)).save(blank)
        # Pad past 2KB so the blank check, not the size check, refuses.
        with open(blank, 'ab') as f:
            f.write(b'\0' * 4096)
        with self.assertRaises(rb.Refusal):
            self.run_rb(contact_sheet=blank)
        junk = os.path.join(self.tmp.name, 'junk.png')
        open(junk, 'wb').write(b'not a png' * 1000)
        with self.assertRaises(rb.Refusal):
            self.run_rb(contact_sheet=junk)
        self.assert_unchanged()

    def test_refuses_missing_tiny_blank_or_invalid_render(self):
        os.remove(os.path.join(self.renders, 'cd-320xl.png'))
        with self.assertRaises(rb.Refusal):
            self.run_rb()
        tiny().save(os.path.join(self.renders, 'cd-320xl.png'))
        self.assertLessEqual(
            os.path.getsize(os.path.join(self.renders, 'cd-320xl.png')), 2048)
        with self.assertRaises(rb.Refusal):
            self.run_rb()
        blank = os.path.join(self.renders, 'cd-320xl.png')
        Image.new('RGBA', (400, 300), (32, 20, 56, 255)).save(blank)
        with open(blank, 'ab') as f:
            f.write(b'\0' * 4096)
        with self.assertRaises(rb.Refusal):
            self.run_rb()
        open(blank, 'wb').write(b'junk' * 1000)
        with self.assertRaises(rb.Refusal):
            self.run_rb()
        self.assert_unchanged()  # all-or-nothing: no cd-* copied

    def test_refuses_new_cd_baseline_and_self_rebaseline(self):
        noisy(seed=9).save(os.path.join(self.renders, 'cd-new-state.png'))
        with self.assertRaises(rb.Refusal):
            self.run_rb()
        os.remove(os.path.join(self.renders, 'cd-new-state.png'))
        with self.assertRaises(rb.Refusal):
            self.run_rb(renders=self.base)
        with self.assertRaises(rb.Refusal):
            self.run_rb(contact_sheet=os.path.join(self.base, 'cd-1x.png'))
        self.assert_unchanged()

    def test_refuses_contact_manifest_candidate_mismatch(self):
        manifest = os.path.join(self.renders, 'contact', 'MANIFEST.json')
        json.dump({'candidate_sha': 'f' * 40}, open(manifest, 'w'))
        with self.assertRaises(rb.Refusal):
            self.run_rb()
        self.assert_unchanged()
        json.dump({'candidate_sha': SHA}, open(manifest, 'w'))
        self.assertEqual(self.run_rb(), sorted(CD))

    def test_refuses_when_no_cd_baselines(self):
        empty = os.path.join(self.tmp.name, 'empty')
        os.makedirs(empty)
        with self.assertRaises(rb.Refusal):
            self.run_rb(baseline_dir=empty)

    def test_cli_refusal_exit_2_and_happy_exit_0(self):
        argv = ['--candidate-sha', SHA, '--renders', self.renders,
                '--inspected-by', 'Andrew', '--contact-sheet', self.sheet,
                '--baseline-dir', self.base]
        self.assertEqual(rb.main(argv[:-2] + ['--baseline-dir', self.base]), 0)
        # Missing a required flag is argparse exit 2, never a copy.
        with self.assertRaises(SystemExit) as cm:
            rb.main(['--renders', self.renders])
        self.assertEqual(cm.exception.code, 2)
        bad = ['--candidate-sha', 'nope', '--renders', self.renders,
               '--inspected-by', 'Andrew', '--contact-sheet', self.sheet,
               '--baseline-dir', self.base]
        self.assertEqual(rb.main(bad), 2)


if __name__ == '__main__':
    unittest.main()
