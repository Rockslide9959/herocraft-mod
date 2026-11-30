// v0.17.7 Max Steel revamp: key-by-key en_us merge. Replaces the value of keys that already exist (in place) and inserts the
// new keys after an anchor key -- never rewrites the whole file.
// node scratchpad/v0177/merge_lang_maxsteel.js src/main/resources/assets/projecthero/lang/en_us.json scratchpad/v0177/maxsteel_lang.json projecthero.guide.max_steel.emergency.body
const fs = require('fs');
const [file, addFile, anchor] = process.argv.slice(2);
let s = fs.readFileSync(file, 'utf8');
const nl = s.includes('\r\n') ? '\r\n' : '\n';
const add = JSON.parse(fs.readFileSync(addFile, 'utf8'));
const esc = (k) => k.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
const fresh = [];
let replaced = 0;
for (const [k, v] of Object.entries(add)) {
	const re = new RegExp('^(  ' + esc(JSON.stringify(k)) + ': )"(?:[^"\\\\]|\\\\.)*"', 'm');
	if (re.test(s)) {
		s = s.replace(re, (m, pre) => pre + JSON.stringify(v));
		replaced++;
	} else {
		fresh.push('  ' + JSON.stringify(k) + ': ' + JSON.stringify(v));
	}
}
const aRe = new RegExp('^  ' + esc(JSON.stringify(anchor)) + ': [^\\r\\n]*', 'm');
const m = s.match(aRe);
if (!m) throw new Error('anchor not found');
if (fresh.length) {
	const line = m[0];
	const hadComma = line.endsWith(',');
	const head = hadComma ? line : line + ',';
	s = s.replace(aRe, () => head + nl + fresh.join(',' + nl) + (hadComma ? ',' : ''));
}
JSON.parse(s);
fs.writeFileSync(file, s);
console.log('replaced', replaced, 'added', fresh.length);
