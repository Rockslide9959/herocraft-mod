// v0.18.7: merge a lang JSON into en_us.json key by key (new keys appended before the closing brace; existing keys replaced in place).
//   node scratchpad/v0187/lang_merge_v0187.js <keys.json>
const fs = require('fs'), path = require('path');
const LANG = path.join(__dirname, '../../src/main/resources/assets/projecthero/lang/en_us.json');
const add = JSON.parse(fs.readFileSync(process.argv[2], 'utf8'));
let s = fs.readFileSync(LANG, 'utf8');
const nl = s.includes('\r\n') ? '\r\n' : '\n';
const line = (k, v) => `  ${JSON.stringify(k)}: ${JSON.stringify(v)}`;
const fresh = [];
for (const [k, v] of Object.entries(add)) {
	const re = new RegExp(`^  ${JSON.stringify(k).replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}: .*?(,?)$`, 'm');
	if (re.test(s)) s = s.replace(re, (m, comma) => line(k, v) + comma); else fresh.push(line(k, v));
}
if (fresh.length) {
	const end = s.lastIndexOf('}');
	let body = s.slice(0, end).replace(/\s+$/, '');
	s = body + ',' + nl + fresh.join(',' + nl) + nl + '}' + nl;
}
JSON.parse(s);
fs.writeFileSync(LANG, s);
console.log(`merged ${Object.keys(add).length} keys (${fresh.length} new)`);
