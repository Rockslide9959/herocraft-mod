// tiny CRLF-safe edit helper: ed(file, [[find, replace], ...]) -- every find must match exactly once (or be a RegExp)
const fs = require('fs');
module.exports = (f, edits) => {
	let s = fs.readFileSync(f, 'utf8'); const crlf = s.includes('\r\n'); s = s.replace(/\r\n/g, '\n');
	for (const [a, b] of edits) {
		if (a instanceof RegExp) { if (!a.test(s)) throw new Error(f + ': no match ' + a); a.lastIndex = 0; s = s.replace(a, b); continue; }
		const n = s.split(a).length - 1; if (n !== 1) throw new Error(f + ': ' + n + ' matches for ' + a.slice(0, 90));
		s = s.split(a).join(b);
	}
	fs.writeFileSync(f, crlf ? s.replace(/\n/g, '\r\n') : s);
};
