import io, json, os, sys, tempfile, unittest
sys.path.insert(0, os.path.dirname(__file__))
from PIL import Image
import visual_compare as vc


def img(size=(100, 120), color=(20, 30, 40, 255), patch=None):
    im = Image.new('RGBA', size, color)
    if patch:
        x0, y0, x1, y1, c = patch
        for x in range(x0, x1):
            for y in range(y0, y1):
                im.putpixel((x, y), c)
    return im


class Base(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.b = os.path.join(self.tmp.name, 'base'); self.a = os.path.join(self.tmp.name, 'act')
        os.makedirs(self.b); os.makedirs(self.a)

    def tearDown(self):
        self.tmp.cleanup()

    def put(self, d, name, im):
        im.save(os.path.join(d, name))


class CompareImages(unittest.TestCase):
    def test_identical(self):
        r = vc.compare_images(img(), img())
        self.assertTrue(r['ok']); self.assertEqual(r['diff_pixels'], 0); self.assertIsNone(r['diff_image'])

    def test_one_pixel_change_over_zero_tolerance_fails(self):
        r = vc.compare_images(img(), img(patch=(5, 5, 6, 6, (255, 0, 0, 255))), pixel_tol=0, max_ratio=0)
        self.assertFalse(r['ok']); self.assertEqual(r['diff_pixels'], 1)

    def test_small_channel_delta_within_pixel_tol(self):
        r = vc.compare_images(img(), img(color=(25, 30, 40, 255)), pixel_tol=8, max_ratio=0)
        self.assertTrue(r['ok']); self.assertEqual(r['diff_pixels'], 0)

    def test_delta_just_over_pixel_tol_counts(self):
        r = vc.compare_images(img((10, 10)), img((10, 10), color=(29, 30, 40, 255)), pixel_tol=8, max_ratio=0)
        self.assertFalse(r['ok']); self.assertEqual(r['diff_pixels'], 100)

    def test_delta_exactly_at_tol_passes(self):
        r = vc.compare_images(img((10, 10)), img((10, 10), color=(28, 30, 40, 255)), pixel_tol=8, max_ratio=0)
        self.assertTrue(r['ok'])

    def test_alpha_difference_detected(self):
        r = vc.compare_images(img(), img(color=(20, 30, 40, 100)), pixel_tol=8, max_ratio=0)
        self.assertFalse(r['ok'])

    def test_ratio_threshold(self):
        patch = (0, 0, 10, 12, (255, 255, 255, 255))  # 120 of 12000 = 0.01
        self.assertFalse(vc.compare_images(img(), img(patch=patch), 0, 0.005)['ok'])
        self.assertTrue(vc.compare_images(img(), img(patch=patch), 0, 0.01)['ok'])

    def test_run_247_within_tolerance_diff_passes(self):
        # CI run #247 reported a 13 px diff (ratio 0.000069 = 0.0069%) failing the
        # gate. At the CI defaults (pixel tol 4, max ratio 0.0005) such a diff passes:
        # a gate must not fail a diff it reports as within tolerance.
        base = img((434, 434))
        act = img((434, 434), patch=(0, 0, 13, 1, (255, 255, 255, 255)))
        r = vc.compare_images(base, act)
        self.assertTrue(r['ok']); self.assertEqual(r['diff_pixels'], 13)
        self.assertAlmostEqual(r['ratio'], 0.000069, places=5)

    def test_run_245_large_diffs_still_fail(self):
        # Runs #245/#246 failed on 31% and 14% diffs; real changes that large must
        # keep failing at the CI defaults.
        for ratio, patch in ((0.31, (0, 0, 31, 100, (255, 255, 255, 255))),
                             (0.14, (0, 0, 14, 100, (255, 255, 255, 255)))):
            r = vc.compare_images(img((100, 100)), img((100, 100), patch=patch))
            self.assertFalse(r['ok']); self.assertAlmostEqual(r['ratio'], ratio, places=2)

    def test_size_mismatch(self):
        r = vc.compare_images(img((100, 120)), img((100, 121)))
        self.assertFalse(r['ok']); self.assertIn('size mismatch', r['reason'])

    def test_diff_image_marks_changed_pixels(self):
        r = vc.compare_images(img(), img(patch=(0, 0, 4, 4, (255, 255, 255, 255))), 0, 0)
        px = r['diff_image'].getpixel((1, 1))
        self.assertGreater(px[0], 200); self.assertLess(px[2], 100)


class CompareDirs(Base):
    def test_all_match_passes(self):
        for d in (self.b, self.a):
            self.put(d, 's.png', img())
        ok, rep = vc.compare_dirs(self.b, self.a)
        self.assertTrue(ok); self.assertEqual(rep[0]['status'], 'OK')

    def test_missing_actual_fails(self):
        self.put(self.b, 's.png', img())
        ok, rep = vc.compare_dirs(self.b, self.a)
        self.assertFalse(ok); self.assertEqual(rep[0]['status'], 'MISSING')

    def test_unexpected_modes(self):
        self.put(self.b, 's.png', img()); self.put(self.a, 's.png', img()); self.put(self.a, 'new.png', img())
        ok, rep = vc.compare_dirs(self.b, self.a, unexpected='fail')
        self.assertFalse(ok); self.assertIn('UNEXPECTED', [r['status'] for r in rep])
        ok, rep = vc.compare_dirs(self.b, self.a, unexpected='warn')
        self.assertTrue(ok); self.assertIn('UNTRACKED', [r['status'] for r in rep])
        ok, rep = vc.compare_dirs(self.b, self.a, unexpected='ignore')
        self.assertTrue(ok); self.assertEqual(len(rep), 1)

    def test_untracked_actuals_warn_only_like_ci(self):
        # CI runs compare with --unexpected warn. CycleDrillShotsTest renders
        # cd-320xl-end.png and cd-nomatch-1x.png, which have no baseline; they are
        # reported UNTRACKED and must not fail the gate.
        self.put(self.b, 'cd-1x.png', img()); self.put(self.a, 'cd-1x.png', img())
        self.put(self.a, 'cd-320xl-end.png', img()); self.put(self.a, 'cd-nomatch-1x.png', img())
        ok, rep = vc.compare_dirs(self.b, self.a, unexpected='warn')
        self.assertTrue(ok)
        self.assertEqual(sorted(r['status'] for r in rep if r['name'] != 'cd-1x.png'),
                         ['UNTRACKED', 'UNTRACKED'])

    def test_invalid_actual_fails(self):
        self.put(self.b, 's.png', img())
        open(os.path.join(self.a, 's.png'), 'wb').write(b'not a png at all')
        ok, rep = vc.compare_dirs(self.b, self.a)
        self.assertFalse(ok); self.assertEqual(rep[0]['status'], 'INVALID')

    def test_empty_actual_file_fails(self):
        self.put(self.b, 's.png', img())
        open(os.path.join(self.a, 's.png'), 'wb').close()
        self.assertEqual(vc.compare_dirs(self.b, self.a)[1][0]['status'], 'INVALID')

    def test_truncated_png_fails(self):
        self.put(self.b, 's.png', img())
        buf = io.BytesIO(); img().save(buf, 'PNG')
        open(os.path.join(self.a, 's.png'), 'wb').write(buf.getvalue()[:60])
        self.assertEqual(vc.compare_dirs(self.b, self.a)[1][0]['status'], 'INVALID')

    def test_non_png_content_rejected(self):
        self.put(self.b, 's.png', img())
        img().convert('RGB').save(os.path.join(self.a, 's.png'), 'JPEG')
        self.assertEqual(vc.compare_dirs(self.b, self.a)[1][0]['status'], 'INVALID')

    def test_invalid_baseline_fails(self):
        open(os.path.join(self.b, 's.png'), 'wb').write(b'junk')
        self.put(self.a, 's.png', img())
        self.assertEqual(vc.compare_dirs(self.b, self.a)[1][0]['status'], 'BAD_BASELINE')

    def test_size_mismatch_fails(self):
        self.put(self.b, 's.png', img((100, 120))); self.put(self.a, 's.png', img((120, 100)))
        ok, rep = vc.compare_dirs(self.b, self.a)
        self.assertFalse(ok); self.assertEqual(rep[0]['status'], 'SIZE')

    def test_diff_written(self):
        self.put(self.b, 's.png', img()); self.put(self.a, 's.png', img(patch=(0, 0, 50, 50, (255, 255, 255, 255))))
        dd = os.path.join(self.tmp.name, 'diffs')
        ok, _ = vc.compare_dirs(self.b, self.a, diff_dir=dd)
        self.assertFalse(ok); self.assertTrue(os.path.exists(os.path.join(dd, 'diff-s.png')))

    def test_missing_dirs_and_empty_baseline_are_setup_errors(self):
        with self.assertRaises(FileNotFoundError):
            vc.compare_dirs(os.path.join(self.tmp.name, 'nope'), self.a)
        with self.assertRaises(FileNotFoundError):
            vc.compare_dirs(self.b, os.path.join(self.tmp.name, 'nope'))
        with self.assertRaises(FileNotFoundError):
            vc.compare_dirs(self.b, self.a)  # baseline dir empty: a gate that checks nothing must not pass


class Approve(Base):
    def test_approve_records_hash_and_verifies(self):
        self.put(self.a, 's.png', img((100, 120), patch=(0, 0, 30, 30, (200, 10, 10, 255))))
        vc.approve(self.b, self.a, ['s.png'], note='inspected')
        self.assertEqual(vc.verify_manifest(self.b), [])
        self.assertEqual(json.load(open(os.path.join(self.b, 'manifest.json')))['s.png']['note'], 'inspected')

    def test_refuses_blank(self):
        self.put(self.a, 's.png', img())
        with self.assertRaises(vc.ImageProblem):
            vc.approve(self.b, self.a, ['s.png'])
        self.assertEqual(vc.pngs(self.b), [])

    def test_refuses_tiny_invalid_missing_and_paths(self):
        self.put(self.a, 'tiny.png', img((10, 10), patch=(0, 0, 5, 5, (1, 2, 3, 255))))
        open(os.path.join(self.a, 'bad.png'), 'wb').write(b'x')
        for n in ('tiny.png', 'bad.png', 'gone.png', '../x.png', 'a.txt'):
            with self.assertRaises(vc.ImageProblem, msg=n):
                vc.approve(self.b, self.a, [n])

    def test_all_or_nothing(self):
        self.put(self.a, 'ok.png', img(patch=(0, 0, 30, 30, (9, 9, 9, 255)))); self.put(self.a, 'blank.png', img())
        with self.assertRaises(vc.ImageProblem):
            vc.approve(self.b, self.a, ['ok.png', 'blank.png'])
        self.assertEqual(vc.pngs(self.b), [])

    def test_manifest_detects_tamper_and_unapproved(self):
        self.put(self.a, 's.png', img(patch=(0, 0, 30, 30, (9, 9, 9, 255))))
        vc.approve(self.b, self.a, ['s.png'])
        self.put(self.b, 'extra.png', img())
        self.put(self.b, 's.png', img(patch=(0, 0, 31, 31, (9, 9, 9, 255))))
        errs = vc.verify_manifest(self.b)
        self.assertEqual(len(errs), 2)

    def test_missing_manifest(self):
        self.put(self.b, 's.png', img())
        self.assertTrue(vc.verify_manifest(self.b))


class Thresholds(Base):
    def test_bad_thresholds_rejected(self):
        for tol, ratio in [(-1, 0.001), (65, 0.001), (8.5, 0.001), (True, 0.001), (8, float('nan')),
                           (8, float('inf')), (8, -0.1), (8, 0.5), (8, 1.0), (8, '0.1'), (8, None)]:
            with self.assertRaises(ValueError, msg=(tol, ratio)):
                vc.compare_images(img(), img(), tol, ratio)
            with self.assertRaises(ValueError, msg=(tol, ratio)):
                vc.compare_dirs(self.b, self.a, pixel_tol=tol, max_ratio=ratio)

    def test_cli_bad_thresholds_exit_2(self):
        self.put(self.a, 's.png', img(patch=(0, 0, 30, 30, (9, 9, 9, 255))))
        vc.approve(self.b, self.a, ['s.png'])
        for extra in (['--max-diff-ratio', 'nan'], ['--max-diff-ratio', 'inf'], ['--max-diff-ratio', '-1'],
                      ['--max-diff-ratio', '1'], ['--pixel-tol', '-1'], ['--pixel-tol', '300']):
            self.assertEqual(vc.main(['compare', self.b, self.a] + extra), 2, extra)

    def test_empty_actual_dir_fails_and_manifest_mismatch_fails_cli(self):
        self.put(self.a, 's.png', img(patch=(0, 0, 30, 30, (9, 9, 9, 255))))
        vc.approve(self.b, self.a, ['s.png'])
        empty = os.path.join(self.tmp.name, 'empty'); os.makedirs(empty)
        self.assertEqual(vc.main(['compare', self.b, empty]), 1)
        self.put(self.b, 's.png', img(patch=(0, 0, 30, 30, (9, 9, 9, 254))))  # tampered after approval
        self.put(self.a, 's.png', img(patch=(0, 0, 30, 30, (9, 9, 9, 254))))  # actual matches tampered file
        self.assertEqual(vc.main(['compare', self.b, self.a]), 1)


class Cli(Base):
    def test_exit_codes(self):
        self.put(self.a, 's.png', img(patch=(0, 0, 30, 30, (9, 9, 9, 255))))
        self.assertEqual(vc.main(['approve', self.b, self.a, 's.png']), 0)
        self.assertEqual(vc.main(['compare', self.b, self.a]), 0)
        self.put(self.a, 's.png', img(patch=(0, 0, 60, 60, (200, 9, 9, 255))))
        self.assertEqual(vc.main(['compare', self.b, self.a]), 1)
        self.assertEqual(vc.main(['compare', self.b, os.path.join(self.tmp.name, 'none')]), 2)
        self.assertEqual(vc.main(['approve', self.b, self.a, 'missing.png']), 2)

    def test_manifest_failure_fails_compare(self):
        self.put(self.a, 's.png', img(patch=(0, 0, 30, 30, (9, 9, 9, 255))))
        self.put(self.b, 's.png', img(patch=(0, 0, 30, 30, (9, 9, 9, 255))))  # no manifest
        self.assertEqual(vc.main(['compare', self.b, self.a]), 1)


if __name__ == '__main__':
    unittest.main()


class TightenedDefaults(unittest.TestCase):
    """Lane D 2026-12-25: defaults must catch a vanished dock label."""

    def test_defaults_pinned(self):
        self.assertEqual(vc.DEFAULT_PIXEL_TOL, 4)
        self.assertEqual(vc.DEFAULT_MAX_RATIO, 0.0005)

    def test_label_sized_loss_fails_at_defaults(self):
        # ~60x28px label glyphs on a 1233x2589 frame = 1680px > 0.0005.
        base = img((1233, 2589))
        act = img((1233, 2589), patch=(100, 2400, 160, 2428, (255, 255, 255, 255)))
        r = vc.compare_images(base, act)
        self.assertFalse(r['ok'])
        self.assertEqual(r['diff_pixels'], 60 * 28)

    def test_single_step_aa_noise_passes_at_defaults(self):
        r = vc.compare_images(img(), img(color=(24, 30, 40, 255)))
        self.assertTrue(r['ok'])
        self.assertEqual(r['diff_pixels'], 0)

    def test_diff_image_written_on_passing_nonzero_diff(self):
        import tempfile as _tf
        with _tf.TemporaryDirectory() as td:
            b, a, d = (os.path.join(td, x) for x in ('b', 'a', 'd'))
            os.makedirs(b); os.makedirs(a)
            img().save(os.path.join(b, 'x.png'))
            img(patch=(0, 0, 2, 2, (255, 255, 255, 255))).save(
                os.path.join(a, 'x.png'))
            ok, rep = vc.compare_dirs(b, a, diff_dir=d)
            self.assertTrue(ok)
            self.assertTrue(os.path.isfile(os.path.join(d, 'diff-x.png')))
            self.assertEqual(rep[0]['diff_pixels'], 4)


class GroupedDeterministicReport(Base):
    """Lane D 2026-12-25: missing/diff/untracked-evidence classified
    separately, evidence prefixes non-failing, stable sorted output,
    JSON summary counts. Semaphore 6ec800da buried 4 cd-* DIFFs under
    dozens of capture-/rd-/edit- UNTRACKED lines."""

    def _scene(self):
        # cd-1x diffs, cd-320xl missing, cd-nomatch ok; evidence untracked;
        # one stray non-evidence untracked.
        self.put(self.b, 'cd-1x.png', img())
        self.put(self.a, 'cd-1x.png',
                 img(patch=(0, 0, 60, 60, (255, 255, 255, 255))))
        self.put(self.b, 'cd-320xl.png', img())
        self.put(self.b, 'cd-nomatch-1x.png', img())
        self.put(self.a, 'cd-nomatch-1x.png', img())
        for n in ('rp-hero-home.png', 'capture-home-settled.png',
                   'rd-new-home.png', 'edit-home.png', 'stray.png'):
            self.put(self.a, n, img())

    def test_classification_and_non_failing_evidence(self):
        self._scene()
        ok, rep = vc.compare_dirs(self.b, self.a, unexpected='warn')
        self.assertFalse(ok)  # cd-1x DIFF + cd-320xl MISSING still fail
        by_name = {r['name']: r for r in rep}
        self.assertEqual(by_name['cd-320xl.png']['category'], 'missing')
        self.assertTrue(by_name['cd-320xl.png']['failing'])
        self.assertEqual(by_name['cd-1x.png']['category'], 'diff')
        self.assertTrue(by_name['cd-1x.png']['failing'])
        self.assertEqual(by_name['cd-nomatch-1x.png']['category'], 'ok')
        for n in ('rp-hero-home.png', 'capture-home-settled.png',
                   'rd-new-home.png', 'edit-home.png'):
            self.assertEqual(by_name[n]['status'], 'UNTRACKED-EVIDENCE', n)
            self.assertEqual(by_name[n]['category'], 'untracked-evidence', n)
            self.assertFalse(by_name[n]['failing'], n)
        self.assertEqual(by_name['stray.png']['category'], 'untracked')
        self.assertFalse(by_name['stray.png']['failing'])

    def test_evidence_never_fails_even_unexpected_fail(self):
        self.put(self.b, 'cd-1x.png', img()); self.put(self.a, 'cd-1x.png', img())
        for n in ('rp-hero-home.png', 'capture-x.png', 'rd-x.png', 'edit-x.png'):
            self.put(self.a, n, img())
        ok, rep = vc.compare_dirs(self.b, self.a, unexpected='fail')
        self.assertTrue(ok)
        self.assertEqual(vc.summarize(rep)['untracked-evidence'], 4)
        # ...but a stray non-evidence file still fails under fail mode.
        self.put(self.a, 'stray.png', img())
        ok, rep = vc.compare_dirs(self.b, self.a, unexpected='fail')
        self.assertFalse(ok)
        self.assertEqual(vc.summarize(rep)['unexpected'], 1)

    def test_sorted_stable_grouped_output_and_summary(self):
        self._scene()
        ok1, rep1 = vc.compare_dirs(self.b, self.a, unexpected='warn')
        ok2, rep2 = vc.compare_dirs(self.b, self.a, unexpected='warn')
        self.assertEqual(rep1, rep2)
        order = [(vc.GROUP_ORDER.index(r['category']), r['name']) for r in rep1]
        self.assertEqual(order, sorted(order))
        self.assertEqual([r['name'] for r in rep1[:2]],
                         ['cd-320xl.png', 'cd-1x.png'])  # missing before diff
        summary = vc.summarize(rep1, ['x: hash differs from manifest'])
        self.assertEqual(summary, {
            'missing': 1, 'diff': 1, 'invalid': 0, 'unexpected': 0,
            'untracked': 1, 'untracked-evidence': 4, 'ok': 1,
            'failing': 2, 'non_failing': 6, 'manifest_errors': 1, 'total': 8})
        groups = vc.grouped_names(rep1)
        self.assertEqual(groups['untracked-evidence'],
                         ['capture-home-settled.png', 'edit-home.png',
                          'rd-new-home.png', 'rp-hero-home.png'])
        lines = vc.format_report(rep1, ['x: hash differs from manifest'])
        text = '\n'.join(lines)
        self.assertIn('FAIL missing (baseline render not produced) (1):', text)
        self.assertIn('FAIL diff (pixel/size change vs baseline', text)
        self.assertIn('NON-FAILING untracked-evidence '
                      '(capture-/rd-/edit-/rp- evidence renders', text)
        self.assertIn('SUMMARY missing=1 diff=1 invalid=0 unexpected=0 '
                      'untracked=1 untracked-evidence=4 ok=1 '
                      'manifest_errors=1 total=8', text)
        self.assertLess(text.index('FAIL missing'),
                        text.index('NON-FAILING untracked-evidence'))

    def test_cli_json_summary_counts(self):
        self._scene()
        man = {n: {'sha256': vc.sha256(os.path.join(self.b, n)), 'note': 'x'}
               for n in vc.pngs(self.b)}
        json.dump(man, open(os.path.join(self.b, 'manifest.json'), 'w'))
        out = os.path.join(self.tmp.name, 'compare.json')
        self.assertEqual(
            vc.main(['compare', self.b, self.a, '--unexpected', 'warn',
                     '--json-out', out]), 1)
        data = json.load(open(out))
        self.assertFalse(data['ok'])
        self.assertEqual(data['summary']['missing'], 1)
        self.assertEqual(data['summary']['diff'], 1)
        self.assertEqual(data['summary']['untracked-evidence'], 4)
        self.assertEqual(data['groups']['missing'], ['cd-320xl.png'])
        self.assertEqual(data['evidence_prefixes'],
                         ['capture-', 'rd-', 'edit-', 'rp-'])

    def test_baselined_evidence_still_compared(self):
        # Promoted rp-* baseline: a diff must fail, not hide as evidence.
        self.put(self.b, 'rp-hero-home.png', img())
        self.put(self.a, 'rp-hero-home.png',
                 img(patch=(0, 0, 60, 60, (255, 255, 255, 255))))
        ok, rep = vc.compare_dirs(self.b, self.a, unexpected='warn')
        self.assertFalse(ok)
        self.assertEqual(rep[0]['category'], 'diff')

    def test_evidence_gate_grouped_classification(self):
        import visual_evidence_gate as gate
        shots = os.path.join(self.tmp.name, 'shots'); os.makedirs(shots)
        from pathlib import Path
        problems = gate.check_detailed(Path(shots))
        summary = gate.summarize(problems)
        # Every required render + gallery missing, plus the count floor.
        self.assertEqual(summary['missing'], len(gate.REQUIRED) + 1)
        self.assertEqual(summary['count'], 1)
        self.assertEqual(summary['total'], len(problems))
        names = [p['name'] for p in problems if p['category'] == 'missing']
        self.assertEqual(names, sorted(names))
        self.assertTrue(all(p['failing'] for p in problems))
        text = '\n'.join(gate.format_problems(problems))
        self.assertIn('FAIL missing (%d):' % summary['missing'], text)
        self.assertIn('SUMMARY missing=%d' % summary['missing'], text)
        # CLI: missing dir is setup error 2, empty dir fails grouped.
        self.assertEqual(gate.main([os.path.join(self.tmp.name, 'nope')]), 2)
        self.assertEqual(gate.main([shots]), 1)


class ShotsTierCoversEvidenceGate(unittest.TestCase):
    """Every visual_evidence_gate REQUIRED prefix must be rendered by a
    class in the shotsTest tier (gated + evidence), or cleanShots wipes
    the fast-tier PNGs and the gate fails missing (rp-* 2026-12-25:
    RenderProofShotsTest was in neither list)."""

    # Required-shot prefix -> the only class that writes it.
    PRODUCERS = {
        'cd-': 'CycleDrillShotsTest',
        'capture-': 'CaptureSetShotsTest',
        'rd-': 'RedesignShotsTest',
        'edit-': 'RedesignShotsTest',
        'rp-': 'RenderProofShotsTest',
        'set-': 'SettingsDetailShotsTest',
    }

    def test_required_producers_in_shots_tier(self):
        import re
        root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
        gradle = open(os.path.join(root, 'android/app/build.gradle')).read()
        tier = set()
        for var in ('gatedShotClasses', 'evidenceShotClasses'):
            m = re.search(r'def %s = \[([^\]]*)\]' % var, gradle)
            self.assertIsNotNone(m, var + ' not found in build.gradle')
            tier.update(re.findall(r"'([A-Za-z0-9]+)'", m.group(1)))
        sys.path.insert(0, os.path.join(root, 'scripts'))
        import visual_evidence_gate as gate
        for name in gate.REQUIRED:
            prefix = next((p for p in self.PRODUCERS if name.startswith(p)), None)
            self.assertIsNotNone(prefix, name + ': no producer mapped')
            self.assertIn(self.PRODUCERS[prefix], tier,
                          '%s producer %s not in shots tier %s'
                          % (name, self.PRODUCERS[prefix], sorted(tier)))
