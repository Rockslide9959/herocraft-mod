// CRLF-safe edits: ed(file, [[old, new], ...]) ; every old must be there exactly once
const fs = require('fs');
module.exports = (f, list) => {
  let s = fs.readFileSync(f, 'utf8');
  const crlf = s.includes('\r\n');
  s = s.replace(/\r\n/g, '\n');
  for (const [a, b] of list) {
    const n = s.split(a).length - 1;
    if (n !== 1) { console.log(`!! ${f}: ${n}x  ${a.slice(0, 90).replace(/\n/g, '\\n')}`); continue; }
    s = s.replace(a, () => b);
  }
  fs.writeFileSync(f, crlf ? s.replace(/\n/g, '\r\n') : s);
};
