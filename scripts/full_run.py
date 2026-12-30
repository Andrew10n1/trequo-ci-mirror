#!/usr/bin/env python3
"""Fail-closed bookkeeping for a full JUnit run (v2).
usage: full_run.py start                      -> fresh unique run dir (needs a clean tree), prints its path
       full_run.py begin RUN TAG              -> call BEFORE a group runs: records begin time + tree hash, creates RUN/TAG
       full_run.py group RUN TAG RC CLASSES.. -> call AFTER the group's XML was copied into RUN/TAG: records rc,
                                                 tree hash and sha256 of every XML
       full_run.py verify RUN                 -> exit 0 only if the run is fresh, unaltered and complete for the CURRENT HEAD
Not tamper-proof against someone who edits the JSON bookkeeping on purpose; it stops accidents:
stale/cached/hand-copied XML, partial or duplicated groups, mixed HEADs, edits during the run, silent skips."""
import glob, hashlib, json, os, re, subprocess, sys, time
import xml.etree.ElementTree as ET
from datetime import datetime, timezone

REPO = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
TAG_RE = re.compile(r'^[A-Za-z0-9][A-Za-z0-9_.-]{0,63}$')
# Skips that are expected (class, method). Anything else skipped fails the run.
ALLOWED_SKIPS = {('com.pitchcraft.coach.CoachApiLiveTest', 'realTokenGetsAReply')}
CLOCK_SLACK = 5.0  # seconds


def git(*a):
    return subprocess.run(['git', '-C', REPO, *a], capture_output=True, text=True, check=True).stdout


def head():
    return git('rev-parse', 'HEAD').strip()


def tree_state():
    """Hash of tracked changes + untracked files; '' ==> clean."""
    st = git('status', '--porcelain', '--untracked-files=all')
    if st == '':
        return ''
    return hashlib.sha256((st + git('diff', 'HEAD')).encode()).hexdigest()


def tree_clean():
    return tree_state() == ''


def strip_java(t):
    """Remove comments and string/char literals so annotations inside them are not counted."""
    out, i, n = [], 0, len(t)
    while i < n:
        c = t[i]
        if t.startswith('//', i):
            j = t.find('\n', i); i = n if j < 0 else j
        elif t.startswith('/*', i):
            j = t.find('*/', i + 2); i = n if j < 0 else j + 2
        elif t.startswith('"""', i):
            j = t.find('"""', i + 3); i = n if j < 0 else j + 3; out.append('""')
        elif c in '"\'':
            j = i + 1
            while j < n and t[j] != c:
                j += 2 if t[j] == '\\' else 1
            i = j + 1; out.append(c + c)
        else:
            out.append(c); i += 1
    return ''.join(out)


METHOD_RE = re.compile(r'@Test\b(?![\w.])(?:\s*\([^)]*\))?(?:\s*@[\w.]+(?:\s*\([^)]*\))?)*\s*(?:(?:public|protected|private|static|final|synchronized)\s+)*void\s+(\w+)\s*\(')


def discovered_methods():
    """class -> sorted list of @Test method names (comments/strings ignored). Count mismatch with raw @Test is kept as an error marker."""
    src = os.path.join(REPO, 'android', 'app', 'src', 'test', 'java')
    out = {}
    for p in glob.glob(src + '/**/*.java', recursive=True):
        t = strip_java(open(p, encoding='utf-8').read())
        if '@Test' not in t:
            continue
        pk = re.search(r'^\s*package\s+([\w.]+);', t, re.M)
        cls = (pk.group(1) + '.' if pk else '') + os.path.basename(p)[:-5]
        names = METHOD_RE.findall(t)
        raw = len(re.findall(r'@Test\b(?![\w.])', t))
        if raw != len(names):
            names = names + ['<UNPARSED @Test x%d>' % (raw - len(names))]
        out[cls] = sorted(names)
    return out


def discovered():
    return {c: len(m) for c, m in discovered_methods().items()}


def self_sha():
    return sha256(os.path.abspath(__file__))


def sha256(path):
    with open(path, 'rb') as f:
        return hashlib.sha256(f.read()).hexdigest()


def parse_ts(s, started):
    """Epoch seconds of a JUnit timestamp. 'Z'/offset = exact; naive = accepted if UTC or local reading is fresh."""
    if not s:
        return None
    try:
        d = datetime.fromisoformat(s.replace('Z', '+00:00'))
    except ValueError:
        return None
    if d.tzinfo:
        return d.timestamp()
    # Gradle writes the naive timestamp in UTC (canary 2026-11-28: 19:55:31 for a run at 20:55 Europe/Berlin).
    return d.replace(tzinfo=timezone.utc).timestamp()


def read_suite(path):
    """-> dict or raises ValueError. Cross-checks header counts against testcase elements."""
    try:
        root = ET.parse(path).getroot()
    except ET.ParseError as e:
        raise ValueError('unparseable XML: %s' % e)
    if root.tag != 'testsuite':
        raise ValueError('root element is %s, not testsuite' % root.tag)
    cases = root.findall('testcase')
    sk = [c for c in cases if c.find('skipped') is not None]
    fl = [c for c in cases if c.find('failure') is not None]
    er = [c for c in cases if c.find('error') is not None]
    try:
        h = [int(root.get(k)) for k in ('tests', 'skipped', 'failures', 'errors')]
    except (TypeError, ValueError):
        raise ValueError('missing/invalid count attributes')
    if h != [len(cases), len(sk), len(fl), len(er)]:
        raise ValueError('header counts %s disagree with testcase elements %s' % (h, [len(cases), len(sk), len(fl), len(er)]))
    return dict(name=root.get('name'), counts=h, ts=root.get('timestamp'),
                methods=sorted(re.sub(r'\[.*\]$', '', c.get('name') or '') for c in cases),
                skipped=[c.get('name') for c in sk])


def verify(run, cur_head, clean, disc, methods=None, allowed_skips=ALLOWED_SKIPS):
    """Return (problems, totals). disc: class -> expected test count. methods: optional class -> method names."""
    problems = []
    try:
        meta = json.load(open(os.path.join(run, 'RUN.json')))
    except Exception:
        return ['no RUN.json: not a recorded run'], None
    started = meta.get('started', 0)
    if meta.get('head') != cur_head:
        problems.append('run head %s != current HEAD %s' % (meta.get('head'), cur_head))
    if not clean:
        problems.append('working tree is not clean')
    if meta.get('run_id') != os.path.basename(os.path.normpath(run)):
        problems.append('run_id does not match directory name (copied or renamed run)')
    gdirs = set()
    groups = [os.path.join(run, e, 'GROUP.json') for e in sorted(os.listdir(run))
              if os.path.isfile(os.path.join(run, e, 'GROUP.json'))]
    if not groups:
        problems.append('no recorded groups')
    ex, dups = {}, []
    for g in groups:
        d = os.path.dirname(g)
        gdirs.add(os.path.abspath(d))
        gm = json.load(open(g))
        tag = gm.get('tag')
        if tag != os.path.basename(d) or not TAG_RE.match(tag or ''):
            problems.append('group dir %s has bad or mismatching tag %r' % (os.path.basename(d), tag))
        if gm.get('head_before') != meta.get('head') or gm.get('head_after') != meta.get('head'):
            problems.append('group %s ran on another HEAD' % tag)
        if gm.get('rc') != 0:
            problems.append('group %s exit code %r (must be 0)' % (tag, gm.get('rc')))
        if gm.get('tree_before') != '' or gm.get('tree_after') != '':
            problems.append('group %s: working tree was not clean before/after the group (edited during run)' % tag)
        if not gm.get('begin_at') or gm['begin_at'] < started - CLOCK_SLACK:
            problems.append('group %s has no valid begin record' % tag)
        files = sorted(os.path.join(d, e) for e in os.listdir(d) if e.endswith('.xml'))
        if not files:
            problems.append('group %s has zero XML files' % tag)
        rec = gm.get('xml', {})
        if sorted(os.path.basename(f) for f in files) != sorted(rec):
            problems.append('group %s: XML files differ from the set recorded at group end (added/removed by hand)' % tag)
        suite_names = set()
        for f in files:
            b = os.path.basename(f)
            if rec.get(b) != sha256(f):
                problems.append('group %s: %s changed after it was recorded' % (tag, b))
            try:
                s = read_suite(f)
            except ValueError as e:
                problems.append('group %s: %s: %s' % (tag, b, e)); continue
            if not s['name'] or b != 'TEST-%s.xml' % s['name']:
                problems.append('group %s: file %s does not match suite name %r' % (tag, b, s['name']))
            ts = parse_ts(s['ts'], started)
            if ts is None:
                problems.append('%s: no usable timestamp attribute (cannot prove it ran in this run)' % s['name'])
            elif ts < max(started, gm.get('begin_at') or 0) - CLOCK_SLACK:
                problems.append('stale XML for %s (suite timestamp %s predates its group start; cached/copied result)' % (s['name'], s['ts']))
            if s['name'] in ex:
                dups.append(s['name'])
            ex[s['name']] = s
            suite_names.add((s['name'] or '').split('.')[-1])
        if suite_names != set(gm.get('classes', [])):
            problems.append('group %s: declared classes %s != XML suites %s' % (tag, sorted(gm.get('classes', [])), sorted(suite_names)))
    for root, _dirs, fnames in os.walk(run):
        if os.path.relpath(root, run).split(os.sep)[0] == '_abandoned':
            continue  # logged in RUN.json by `abandon`; never counted
        for fn in fnames:
            if fn.endswith('.xml') and os.path.abspath(root) not in gdirs:
                problems.append('XML outside a recorded group: %s' % os.path.relpath(os.path.join(root, fn), run))
    for c in sorted(set(dups)):
        problems.append('class %s appears in more than one XML (double-counted)' % c)
    missing = sorted(set(disc) - set(ex))
    if missing:
        problems.append('discovered but not executed: ' + ' '.join(missing))
    extra = sorted(set(ex) - set(disc))
    if extra:
        problems.append('executed but not discovered: ' + ' '.join(extra))
    for c, ms in sorted((methods or {}).items()):
        if any(m.startswith('<UNPARSED') for m in ms):
            problems.append('verifier cannot parse every @Test method of %s (inventory unreliable)' % c)
    for c, n in sorted(disc.items()):
        if c not in ex:
            continue
        s = ex[c]
        if s['counts'][0] != n:
            problems.append('class %s executed %d tests, expected %d @Test' % (c, s['counts'][0], n))
        if methods and c in methods and s['methods'] != sorted(methods[c]):
            problems.append('class %s: executed methods differ from source (omitted: %s, unexpected: %s)' % (
                c, sorted(set(methods[c]) - set(s['methods'])) or '-', sorted(set(s['methods']) - set(methods[c])) or '-'))
        for m in s['skipped']:
            if (c, re.sub(r'\[.*\]$', '', m or '')) not in allowed_skips:
                problems.append('unexpected skipped test %s.%s' % (c, m))
    tot = [sum(s['counts'][i] for s in ex.values()) for i in range(4)]
    if tot[2] or tot[3]:
        problems.append('failures=%d errors=%d' % (tot[2], tot[3]))
    gms = [json.load(open(g)) for g in groups]
    return problems, {'classes': len(ex), 'tests': tot[0], 'skipped': tot[1], 'failures': tot[2], 'errors': tot[3], 'head': meta.get('head'),
                      'groups': len(groups), 'abandoned': meta.get('abandoned', []),
                      'verifier_shas': sorted({g.get('verifier_sha') or 'unrecorded' for g in gms}),
                      'driver_shas': sorted({g.get('driver_sha') or 'unrecorded' for g in gms})}


def need_tag(tag):
    if not TAG_RE.match(tag):
        sys.exit('bad tag %r (letters, digits, _ . - only)' % tag)


def main(argv):
    cmd = argv[1] if len(argv) > 1 else ''
    if cmd == 'start':
        if not tree_clean():
            sys.exit('refusing to start: working tree is not clean')
        h = head()
        run_id = '%s-%d' % (h[:10], int(time.time()))
        run = '/tmp/fr/' + run_id
        os.makedirs(run)
        json.dump({'head': h, 'started': time.time(), 'run_id': run_id}, open(run + '/RUN.json', 'w'))
        print(run)
    elif cmd == 'begin':
        run, tag = argv[2], argv[3]
        need_tag(tag)
        meta = json.load(open(run + '/RUN.json'))
        if os.path.exists(os.path.join(run, tag)):
            sys.exit('refusing to overwrite recorded group ' + tag)
        if head() != meta['head'] or tree_state() != '':
            sys.exit('refusing to begin %s: HEAD changed or tree not clean' % tag)
        os.makedirs(os.path.join(run, tag))
        json.dump({'begin_at': time.time(), 'tree_before': tree_state(), 'head_before': head(),
                   'verifier_sha': self_sha(), 'driver_sha': os.environ.get('FR_DRIVER_SHA', '')}, open(os.path.join(run, tag, 'BEGIN.json'), 'w'))
    elif cmd == 'group':
        run, tag, rc = argv[2], argv[3], int(argv[4])
        need_tag(tag)
        meta = json.load(open(run + '/RUN.json'))
        d = os.path.join(run, tag)
        if os.path.exists(os.path.join(d, 'GROUP.json')):
            sys.exit('refusing to overwrite recorded group ' + tag)
        try:
            b = json.load(open(os.path.join(d, 'BEGIN.json')))
        except Exception:
            sys.exit('group %s was not begun (run `begin` first)' % tag)
        xml = {os.path.basename(f): sha256(f) for f in glob.glob(d + '/*.xml')}
        json.dump({'tag': tag, 'rc': rc, 'classes': argv[5:], 'head_before': b['head_before'], 'head_after': head(),
                   'tree_before': b['tree_before'], 'tree_after': tree_state(), 'begin_at': b['begin_at'],
                   'recorded_at': time.time(), 'xml': xml,
                   'verifier_sha': b.get('verifier_sha', ''), 'driver_sha': b.get('driver_sha', '')}, open(os.path.join(d, 'GROUP.json'), 'w'))
    elif cmd == 'abandon':
        # RUN TAG REASON: move a group (recorded or half-done) into RUN/_abandoned and log it in RUN.json.
        run, tag, reason = argv[2], argv[3], ' '.join(argv[4:]) or 'unspecified'
        need_tag(tag)
        mp = os.path.join(run, 'RUN.json')
        meta = json.load(open(mp))
        d = os.path.join(run, tag)
        if not os.path.isdir(d):
            sys.exit('no such group dir ' + tag)
        rc = None
        try:
            rc = json.load(open(os.path.join(d, 'GROUP.json'))).get('rc')
        except Exception:
            pass
        os.makedirs(os.path.join(run, '_abandoned'), exist_ok=True)
        dest = os.path.join(run, '_abandoned', '%s-%d' % (tag, int(time.time())))
        os.rename(d, dest)
        meta.setdefault('abandoned', []).append({'tag': tag, 'rc': rc, 'recorded': rc is not None, 'reason': reason,
                                                 'at': time.time(), 'dir': os.path.basename(dest)})
        json.dump(meta, open(mp, 'w'))
    elif cmd == 'verify':
        run = argv[2]
        h0 = head()
        problems, tot = verify(run, h0, tree_clean(), discovered(), discovered_methods())
        exp = os.environ.get('FR_EXPECT_GROUPS')
        if exp and tot is not None and tot['groups'] != int(exp):
            problems.append('recorded groups %d != expected %s' % (tot['groups'], exp))
        if tot is not None:
            if len(tot['verifier_shas']) > 1 or len(tot['driver_shas']) > 1:
                print('NOTE: run mixes verifier/driver versions: verifier=%s driver=%s' % (tot['verifier_shas'], tot['driver_shas']))
            for a in tot['abandoned']:
                print('NOTE: abandoned group %s (rc=%s, recorded=%s): %s' % (a['tag'], a['rc'], a['recorded'], a['reason']))
        if head() != h0 or not tree_clean():
            problems.append('HEAD or tree changed while verifying')
        print(json.dumps(tot))
        for p in problems:
            print('PROBLEM:', p)
        sys.exit(1 if problems else 0)
    else:
        sys.exit(__doc__)


if __name__ == '__main__':
    main(sys.argv)
