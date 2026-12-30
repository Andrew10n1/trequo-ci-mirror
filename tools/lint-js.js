#!/usr/bin/env node
// Fast equivalent of the old serial `node --check` per file lint:
// same file set, same verdict, same summary/exit code. In-process
// vm.Script compile first (0.6s vs ~20s spawning node per file);
// any file it rejects (ESM import/export, shebang, top-level return)
// falls back to the authoritative `node --check` spawn, so a file
// passes iff node --check passes it. No check weakened.
const fs = require('node:fs');
const cp = require('node:child_process');
const vm = require('node:vm');

// Explicit file args (npm run check's pinned list) or default full set.
const files = process.argv.length > 2 ? process.argv.slice(2)
  : ['api', 'js', 'tools', 'tests', 'scripts', 'cloudflare', 'tool',
    'android/screenshots']
    .flatMap(d => fs.globSync(d + '/**/*.js')
      .filter(f => !f.includes('node_modules')))
    .sort();
let bad = 0;
for (const f of files) {
  try {
    new vm.Script(fs.readFileSync(f, 'utf8'), { filename: f });
  } catch (e) {
    try {
      cp.execFileSync(process.execPath, ['--check', f], { stdio: 'pipe' });
    } catch (e2) {
      bad++;
      console.error(f + '\n' +
        String(e2.stderr || e2).split('\n').slice(0, 5).join('\n'));
    }
  }
}
console.log('lint: ' + files.length + ' JavaScript files parsed, ' +
  bad + ' with syntax errors');
process.exit(bad ? 1 : 0);
