import hashlib, json, os, shutil, subprocess, sys, tempfile, time, unittest
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import full_run

TSF = '%Y-%m-%dT%H:%M:%SZ'


def xml(cls, methods, skipped=(), failed=(), ts=None):
    ts = time.strftime(TSF, time.gmtime()) if ts is None else ts
    body = ''
    for m in methods:
        inner = '<skipped/>' if m in skipped else ('<failure message="x"/>' if m in failed else '')
        body += '<testcase name="%s" classname="%s" time="0.1">%s</testcase>' % (m, cls, inner)
    return '<testsuite name="%s" tests="%d" skipped="%d" failures="%d" errors="0" timestamp="%s">%s</testsuite>' % (
        cls, len(methods), len(skipped), len(failed), ts, body)


def sha(p):
    return hashlib.sha256(open(p, 'rb').read()).hexdigest()


def make_run(groups, head='h1', started=None, run_name='r1', rc=0, tree=''):
    """groups: list of (tag, [(class, methods, kwargs)], declared_classes or None)."""
    base = tempfile.mkdtemp()
    run = os.path.join(base, run_name)
    os.makedirs(run)
    started = started if started is not None else time.time() - 100
    json.dump({'head': head, 'started': started, 'run_id': run_name}, open(run + '/RUN.json', 'w'))
    for tag, files, declared in groups:
        d = os.path.join(run, tag); os.makedirs(d)
        for cls, methods, kw in files:
            open(d + '/TEST-%s.xml' % cls, 'w').write(xml(cls, methods, **kw))
        json.dump({'tag': tag, 'rc': rc, 'classes': declared if declared is not None else [c.split('.')[-1] for c, _, _ in files],
                   'head_before': head, 'head_after': head, 'tree_before': tree, 'tree_after': tree,
                   'begin_at': started + 1, 'recorded_at': time.time(),
                   'xml': {f: sha(os.path.join(d, f)) for f in os.listdir(d) if f.endswith('.xml')}}, open(d + '/GROUP.json', 'w'))
    return run


DISC = {'a.A': 2, 'a.B': 1}
METH = {'a.A': ['m1', 'm2'], 'a.B': ['b1']}
GOOD = [('g1', [('a.A', ['m1', 'm2'], {}), ('a.B', ['b1'], {})], None)]


def v(run, head='h1', clean=True, disc=DISC, methods=METH, **kw):
    return full_run.verify(run, head, clean, disc, methods, **kw)


class Verify(unittest.TestCase):
    def has(self, problems, text):
        self.assertTrue(any(text in p for p in problems), problems)

    def test_fresh_complete_run_passes(self):
        p, t = v(make_run(GOOD))
        self.assertEqual(p, []); self.assertEqual(t['tests'], 3)

    def test_changed_head_dirty_tree(self):
        self.has(v(make_run(GOOD), head='h2')[0], 'current HEAD')
        self.has(v(make_run(GOOD), clean=False)[0], 'not clean')

    def test_incomplete_and_extra_classes(self):
        self.has(v(make_run([('g1', [('a.A', ['m1', 'm2'], {})], None)]))[0], 'not executed')
        g = GOOD + [('g2', [('a.Z', ['z'], {})], None)]
        self.has(v(make_run(g))[0], 'not discovered')

    def test_group_on_other_head_and_dirty_tree_during_run(self):
        run = make_run(GOOD)
        gj = json.load(open(run + '/g1/GROUP.json')); gj['head_before'] = 'h0'
        json.dump(gj, open(run + '/g1/GROUP.json', 'w'))
        self.has(v(run)[0], 'another HEAD')
        self.has(v(make_run(GOOD, tree='abc123'))[0], 'edited during run')

    # --- bypasses found in the v1 verifier ---
    def test_B1_hand_copied_xml_in_unrecorded_dir(self):
        run = make_run(GOOD)
        os.makedirs(run + '/hand'); open(run + '/hand/TEST-a.Z.xml', 'w').write(xml('a.Z', ['z']))
        self.has(v(run)[0], 'outside a recorded group')

    def test_B1b_xml_added_or_swapped_inside_recorded_group(self):
        run = make_run(GOOD)
        open(run + '/g1/TEST-a.Z.xml', 'w').write(xml('a.Z', ['z']))
        self.has(v(run)[0], 'differ from the set recorded')
        run = make_run(GOOD)
        open(run + '/g1/TEST-a.B.xml', 'w').write(xml('a.B', ['b1'], ts='2099-01-01T00:00:00Z'))  # rewritten after recording
        self.has(v(run)[0], 'changed after it was recorded')

    def test_B2_old_xml_with_fresh_mtime_is_stale(self):
        old = time.strftime(TSF, time.gmtime(time.time() - 86400))
        g = [('g1', [('a.A', ['m1', 'm2'], {'ts': old}), ('a.B', ['b1'], {})], None)]
        self.has(v(make_run(g))[0], 'stale XML for a.A')

    def test_B2b_missing_or_garbage_timestamp(self):
        for ts in ('', 'garbage'):
            g = [('g1', [('a.A', ['m1', 'm2'], {'ts': ts}), ('a.B', ['b1'], {})], None)]
            run = make_run(g)
            self.has(v(run)[0], 'usable timestamp')

    def test_naive_timestamp_is_utc_not_lenient_local(self):
        # real Gradle writes naive UTC; a naive stamp 90 minutes old must be stale even when read as Europe/Berlin
        old = time.strftime('%Y-%m-%dT%H:%M:%S', time.gmtime(time.time() - 5400))
        g = [('g1', [('a.A', ['m1', 'm2'], {'ts': old}), ('a.B', ['b1'], {})], None)]
        self.has(v(make_run(g, started=time.time() - 60))[0], 'stale XML for a.A')
        fresh = time.strftime('%Y-%m-%dT%H:%M:%S', time.gmtime())
        g = [('g1', [('a.A', ['m1', 'm2'], {'ts': fresh}), ('a.B', ['b1'], {})], None)]
        self.assertEqual(v(make_run(g, started=time.time() - 60))[0], [])

    def test_dotted_annotation_after_test_is_parsed(self):
        src = 'class A {\n @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "", fontScale = 1.3f)\n public void renderX() {}\n @Test public void y() {}\n}'
        names = full_run.METHOD_RE.findall(full_run.strip_java(src))
        self.assertEqual(sorted(names), ['renderX', 'y'])

    def test_unparsed_test_method_is_reported_not_miscounted(self):
        g = [('g1', [('a.A', ['m1', 'm2'], {}), ('a.B', ['b1'], {})], None)]
        p, _ = full_run.verify(make_run(g), 'h1', True, DISC, {'a.A': ['m1', 'm2'], 'a.B': ['<UNPARSED @Test x1>']})
        self.assertTrue(any('cannot parse' in x for x in p))

    def test_B3_skipped_tests_fail_unless_allowed(self):
        g = [('g1', [('a.A', ['m1', 'm2'], {'skipped': ['m1', 'm2']}), ('a.B', ['b1'], {})], None)]
        self.has(v(make_run(g))[0], 'unexpected skipped test a.A.m1')
        g = [('g1', [('a.A', ['m1', 'm2'], {'skipped': ['m2']}), ('a.B', ['b1'], {})], None)]
        p, t = v(make_run(g), allowed_skips={('a.A', 'm2')})
        self.assertEqual(p, []); self.assertEqual(t['skipped'], 1)

    def test_B4_nonzero_rc_fails_even_with_xml(self):
        self.has(v(make_run(GOOD, rc=124))[0], 'exit code 124')

    def test_B5_header_counts_must_match_testcases(self):
        run = make_run(GOOD)
        p = run + '/g1/TEST-a.A.xml'
        txt = open(p).read(); open(p, 'w').write(txt.replace('tests="2"', 'tests="5"'))
        gj = json.load(open(run + '/g1/GROUP.json')); gj['xml']['TEST-a.A.xml'] = sha(p)
        json.dump(gj, open(run + '/g1/GROUP.json', 'w'))
        self.has(v(run)[0], 'disagree with testcase')

    def test_truncated_or_garbage_xml(self):
        run = make_run(GOOD)
        p = run + '/g1/TEST-a.A.xml'
        txt = open(p).read(); open(p, 'w').write(txt[:60])
        gj = json.load(open(run + '/g1/GROUP.json')); gj['xml']['TEST-a.A.xml'] = sha(p)
        json.dump(gj, open(run + '/g1/GROUP.json', 'w'))
        self.has(v(run)[0], 'unparseable')

    def test_duplicate_class_in_two_groups(self):
        g = GOOD + [('g2', [('a.A', ['m1', 'm2'], {})], None)]
        self.has(v(make_run(g))[0], 'double-counted')

    def test_method_level_omission_with_matching_count(self):
        g = [('g1', [('a.A', ['m1', 'm1'], {}), ('a.B', ['b1'], {})], None)]  # right count, wrong methods
        self.has(v(make_run(g))[0], 'executed methods differ')

    def test_wrong_method_count(self):
        g = [('g1', [('a.A', ['m1'], {}), ('a.B', ['b1'], {})], None)]
        self.has(v(make_run(g))[0], 'expected 2')

    def test_parameterized_suffix_is_normalised(self):
        g = [('g1', [('a.A', ['m1[0]', 'm2'], {}), ('a.B', ['b1'], {})], None)]
        self.assertEqual(v(make_run(g))[0], [])

    def test_group_declares_class_it_did_not_run(self):
        g = [('g1', [('a.A', ['m1', 'm2'], {}), ('a.B', ['b1'], {})], ['A', 'B', 'C'])]
        self.has(v(make_run(g))[0], 'declared classes')

    def test_zero_xml_group_and_copied_run_and_bad_tag(self):
        self.has(v(make_run(GOOD + [('g2', [], None)]))[0], 'zero XML')
        run = make_run(GOOD)
        copy = os.path.join(os.path.dirname(run), 'other'); shutil.copytree(run, copy)
        self.has(v(copy)[0], 'run_id')
        run = make_run([('..x', [('a.A', ['m1', 'm2'], {}), ('a.B', ['b1'], {})], None)])
        self.has(v(run)[0], 'bad or mismatching tag')

    def test_failure_rejects(self):
        g = [('g1', [('a.A', ['m1', 'm2'], {'failed': ['m1']}), ('a.B', ['b1'], {})], None)]
        self.has(v(make_run(g))[0], 'failures=1')

    def test_unrecorded_dir(self):
        self.assertTrue(v(tempfile.mkdtemp())[0])


class Resume(unittest.TestCase):
    def test_v2_style_records_without_new_fields_still_verify(self):
        p, t = v(make_run(GOOD))
        self.assertEqual(p, [])
        self.assertEqual(t['groups'], 1); self.assertEqual(t['verifier_shas'], ['unrecorded']); self.assertEqual(t['abandoned'], [])

    def test_abandoned_dir_xml_never_counts(self):
        run = make_run(GOOD)
        os.makedirs(run + '/_abandoned/g9-1'); open(run + '/_abandoned/g9-1/TEST-a.Z.xml', 'w').write(xml('a.Z', ['z']))
        self.assertEqual(v(run)[0], [])  # ignored, and a.Z is not counted as executed

    def test_other_underscore_dirs_are_still_flagged(self):
        run = make_run(GOOD)
        os.makedirs(run + '/_other'); open(run + '/_other/TEST-a.Z.xml', 'w').write(xml('a.Z', ['z']))
        self.assertTrue(any('outside a recorded group' in p for p in v(run)[0]))


class Source(unittest.TestCase):
    def test_strip_and_method_discovery(self):
        t = full_run.strip_java('// @Test\n/* @Test void c(){} */ String s="@Test"; @Test public void real() {}\n@Test @Config(a=1) void two() {}\n@TestOnly void no(){}')
        self.assertEqual(full_run.METHOD_RE.findall(t), ['real', 'two'])


class EndToEnd(unittest.TestCase):
    """Real CLI against a throwaway git repo."""
    def setUp(self):
        self.repo = tempfile.mkdtemp()
        os.makedirs(self.repo + '/scripts')
        shutil.copy(full_run.__file__, self.repo + '/scripts/full_run.py')
        d = self.repo + '/android/app/src/test/java/p'; os.makedirs(d)
        open(d + '/ATest.java', 'w').write('package p;\npublic class ATest {\n @Test public void one() {}\n // @Test public void ghost() {}\n}\n')
        for c in (['git', 'init', '-q'], ['git', 'add', '-A'], ['git', '-c', 'user.name=t', '-c', 'user.email=t@t', 'commit', '-qm', 'x']):
            subprocess.run(c, cwd=self.repo, check=True, timeout=60)
        self.fr = self.repo + '/scripts/full_run.py'
        self.out = tempfile.mkdtemp()

    def cli(self, *a):
        return subprocess.run([sys.executable, self.fr, *a], capture_output=True, text=True, timeout=60, cwd=self.repo)

    def start(self):
        r = self.cli('start'); self.assertEqual(r.returncode, 0, r.stderr)
        return r.stdout.strip()

    def run_group(self, run, tag, methods=('one',), cls='p.ATest', rc='0', declared='ATest'):
        self.assertEqual(self.cli('begin', run, tag).returncode, 0)
        for m in methods:
            pass
        open('%s/%s/TEST-%s.xml' % (run, tag, cls), 'w').write(xml(cls, list(methods)))
        return self.cli('group', run, tag, rc, declared)

    def test_happy_path_then_head_change_rejects(self):
        run = self.start()
        self.assertEqual(self.run_group(run, 'g1').returncode, 0)
        r = self.cli('verify', run); self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        subprocess.run(['git', '-c', 'user.name=t', '-c', 'user.email=t@t', 'commit', '-q', '--allow-empty', '-m', 'y'], cwd=self.repo, check=True, timeout=60)
        r = self.cli('verify', run); self.assertEqual(r.returncode, 1); self.assertIn('current HEAD', r.stdout)
        shutil.rmtree(run)

    def test_edit_during_group_then_revert_is_caught(self):
        run = self.start()
        self.assertEqual(self.cli('begin', run, 'g1').returncode, 0)
        f = self.repo + '/android/app/src/test/java/p/ATest.java'
        orig = open(f).read(); open(f, 'w').write(orig + '\n// edit\n')
        open('%s/g1/TEST-p.ATest.xml' % run, 'w').write(xml('p.ATest', ['one']))
        self.assertEqual(self.cli('group', run, 'g1', '0', 'ATest').returncode, 0)
        open(f, 'w').write(orig)  # reverted before verify, tree clean again
        r = self.cli('verify', run); self.assertEqual(r.returncode, 1); self.assertIn('edited during run', r.stdout)
        shutil.rmtree(run)

    def test_refuses_start_dirty_begin_unbegun_overwrite_and_bad_tags(self):
        run = self.start()
        self.assertEqual(self.cli('group', run, 'g1', '0', 'ATest').returncode, 1)  # never begun
        self.assertEqual(self.run_group(run, 'g1').returncode, 0)
        self.assertEqual(self.cli('begin', run, 'g1').returncode, 1)  # overwrite refused
        for bad in ('../x', 'a/b', '', '.hidden'):
            self.assertEqual(self.cli('begin', run, bad).returncode, 1, bad)
        open(self.repo + '/dirty.txt', 'w').write('x')
        self.assertEqual(self.cli('start').returncode, 1)
        self.assertEqual(self.cli('begin', run, 'g2').returncode, 1)
        shutil.rmtree(run)

    def test_retry_of_failed_group_is_logged_and_run_can_pass(self):
        run = self.start()
        self.assertEqual(self.run_group(run, 'g1', rc='1').returncode, 0)  # failed attempt recorded rc=1
        r = self.cli('verify', run); self.assertEqual(r.returncode, 1); self.assertIn('exit code 1', r.stdout)
        self.assertEqual(self.cli('begin', run, 'g1').returncode, 1)  # cannot silently overwrite
        self.assertEqual(self.cli('abandon', run, 'g1', 'gradle OOM').returncode, 0)
        self.assertEqual(self.run_group(run, 'g1').returncode, 0)
        r = self.cli('verify', run); self.assertEqual(r.returncode, 0, r.stdout)
        self.assertIn('NOTE: abandoned group g1 (rc=1, recorded=True): gradle OOM', r.stdout)
        shutil.rmtree(run)

    def test_expected_group_count_and_driver_sha_note(self):
        run = self.start()
        env = dict(os.environ, FR_DRIVER_SHA='aa')
        subprocess.run([sys.executable, self.fr, 'begin', run, 'g1'], env=env, check=True, timeout=60)
        open('%s/g1/TEST-p.ATest.xml' % run, 'w').write(xml('p.ATest', ['one']))
        self.assertEqual(self.cli('group', run, 'g1', '0', 'ATest').returncode, 0)
        r = subprocess.run([sys.executable, self.fr, 'verify', run], capture_output=True, text=True, timeout=60, env=dict(os.environ, FR_EXPECT_GROUPS='18'))
        self.assertEqual(r.returncode, 1); self.assertIn('recorded groups 1 != expected 18', r.stdout)
        r = subprocess.run([sys.executable, self.fr, 'verify', run], capture_output=True, text=True, timeout=60, env=dict(os.environ, FR_EXPECT_GROUPS='1'))
        self.assertEqual(r.returncode, 0, r.stdout)
        shutil.rmtree(run)

    def test_ghost_commented_test_not_counted(self):
        run = self.start()
        self.assertEqual(self.run_group(run, 'g1').returncode, 0)  # source has exactly one real @Test
        r = self.cli('verify', run); self.assertEqual(r.returncode, 0, r.stdout)
        shutil.rmtree(run)


if __name__ == '__main__':
    unittest.main()
