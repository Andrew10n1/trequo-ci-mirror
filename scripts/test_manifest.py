#!/usr/bin/env python3
"""Compare discovered JUnit test classes with executed result XML.
usage: test_manifest.py RESULT_DIR [RESULT_DIR ...]   (dirs holding TEST-*.xml, searched recursively)
Prints unique executed classes/tests, discovered-but-not-executed classes, and executed-but-not-discovered."""
import glob, os, re, sys
def main(argv=None):
    src = os.path.join(os.path.dirname(__file__), '..', 'android', 'app', 'src', 'test', 'java')
    disc = {}
    for p in glob.glob(src + '/**/*.java', recursive=True):
        t = open(p, encoding='utf-8').read()
        if '@Test' in t:
            pk = re.search(r'^package\s+([\w.]+);', t, re.M)
            disc[(pk.group(1) + '.' if pk else '') + os.path.basename(p)[:-5]] = len(re.findall(r'@Test\b', t))
    ex = {}
    for d in (sys.argv[1:] if argv is None else argv):
        for f in glob.glob(d + '/**/*.xml', recursive=True):
            m = re.search(r'name="([^"]+)" tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"', open(f, encoding='utf-8').read(2000))
            if m: ex[m.group(1)] = tuple(map(int, m.groups()[1:]))  # later dirs win
    print('discovered classes:', len(disc), ' @Test annotations:', sum(disc.values()))
    print('executed unique classes:', len(ex), ' tests/skipped/failures/errors:', [sum(v[i] for v in ex.values()) for i in range(4)])
    print('discovered, NOT executed:', ' '.join(sorted(set(disc) - set(ex))) or 'none')
    print('executed, not discovered:', ' '.join(sorted(set(ex) - set(disc))) or 'none')

if __name__ == '__main__':
    main()
