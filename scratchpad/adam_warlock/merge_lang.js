// node scratchpad/adam_warlock/merge_lang.js -- merges lang_adam_warlock.json into en_us.json key by key (after Vision's last key),
// never rewriting the rest of the file. Existing keys are replaced in place. CRLF-safe.
'use strict';
const fs = require('fs');
const LANG = 'src/main/resources/assets/projecthero/lang/en_us.json';
const add = JSON.parse(fs.readFileSync('scratchpad/adam_warlock/lang_adam_warlock.json', 'utf8'));
const raw = fs.readFileSync(LANG, 'utf8');
const crlf = raw.includes('\r\n');
const lines = raw.replace(/\r\n/g, '\n').split('\n');
const keyOf = (l) => {
	const m = l.match(/^\s*"((?:[^"\\]|\\.)*)"\s*:/);
	return m ? JSON.parse('"' + m[1] + '"') : null;
};
const line = (k, v) => '  ' + JSON.stringify(k) + ': ' + JSON.stringify(v) + ',';
let replaced = 0;
const fresh = [];
for (const [k, v] of Object.entries(add)) {
	const i = lines.findIndex((l) => keyOf(l) === k);
	if (i >= 0) {
		const comma = lines[i].trimEnd().endsWith(',');
		lines[i] = comma ? line(k, v) : line(k, v).slice(0, -1);
		replaced++;
	} else {
		fresh.push(line(k, v));
	}
}
const at = lines.findIndex((l) => keyOf(l) === 'projecthero.guide.vision.commands.body');
if (at < 0) throw new Error('anchor missing');
if (!lines[at].trimEnd().endsWith(',')) lines[at] += ',';
lines.splice(at + 1, 0, ...fresh);
const close = lines.lastIndexOf('}');
let last = close - 1;
while (!lines[last].trim()) last--;
lines[last] = lines[last].replace(/,\s*$/, '');
const out = lines.join('\n');
JSON.parse(out);
fs.writeFileSync(LANG, crlf ? out.replace(/\n/g, '\r\n') : out);
console.log('added', fresh.length, 'replaced', replaced);
