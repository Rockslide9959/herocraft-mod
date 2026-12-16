// Adds keys from a JSON file to en_us.json one by one (before the closing brace), keeping CRLF and the file's layout.
// Existing keys are replaced in place.   node scratchpad/v0187/lang_add_keys.js <keys.json> [en_us.json]
const fs = require('fs');
const add = JSON.parse(fs.readFileSync(process.argv[2], 'utf8'));
const file = process.argv[3] || 'src/main/resources/assets/projecthero/lang/en_us.json';
let s = fs.readFileSync(file, 'utf8');
const nl = s.includes('\r\n') ? '\r\n' : '\n';
JSON.parse(s);
let added = 0, replaced = 0;
for (const [k, v] of Object.entries(add)) {
  const line = `  ${JSON.stringify(k)}: ${JSON.stringify(v)}`;
  const re = new RegExp('^  ' + JSON.stringify(k).replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + ': .*?(,?)\\r?$', 'm');
  if (re.test(s)) { s = s.replace(re, (m, comma) => line + comma); replaced++; continue; }
  const end = s.lastIndexOf('}');
  const body = s.slice(0, end).replace(/\s+$/, '');
  s = body + ',' + nl + line + nl + '}' + nl;
  added++;
}
JSON.parse(s);
fs.writeFileSync(file, s);
console.log(`added ${added}, replaced ${replaced}`);
