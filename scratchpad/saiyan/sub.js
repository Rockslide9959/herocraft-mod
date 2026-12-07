// node sub.js <file> <edits.json|js>: exact, unique replacements that keep the file's line endings
const fs = require('fs');
module.exports = (file, edits) => {
  let s = fs.readFileSync(file, 'utf8'); const crlf = s.includes('\r\n'); s = s.replace(/\r\n/g, '\n');
  for (const [a, b, all] of edits) {
    const n = s.split(a).length - 1;
    if (n === 0 || (n > 1 && !all)) throw new Error(file + ': ' + n + ' matches for ' + JSON.stringify(a.slice(0, 90)));
    s = s.split(a).join(b);
  }
  fs.writeFileSync(file, crlf ? s.replace(/\n/g, '\r\n') : s);
};
