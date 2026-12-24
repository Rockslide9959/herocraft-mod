// node patch.js <edits.js> : applies exact, unique replacements and keeps each file's line endings
const fs = require('fs'), path = require('path');
const edits = require(path.resolve(process.argv[2]));
const byFile = {};
for (const [f, a, b] of edits) (byFile[f] = byFile[f] || []).push([a, b]);
const out = {}; let bad = 0;
for (const f in byFile) {
  let t = fs.readFileSync(f, 'utf8'); const crlf = t.includes('\r\n'); t = t.replace(/\r\n/g, '\n');
  for (const [a, b] of byFile[f]) {
    const n = t.split(a).length - 1;
    if (n !== 1) { console.log('MATCH ' + n + ' in ' + f + ': ' + a.slice(0, 110)); bad++; continue; }
    t = t.split(a).join(b);
  }
  out[f] = crlf ? t.replace(/\n/g, '\r\n') : t;
}
if (bad) { console.log('nothing written'); process.exit(1); }
for (const f in out) fs.writeFileSync(f, out[f]);
console.log('ok ' + Object.keys(out).length + ' files');
