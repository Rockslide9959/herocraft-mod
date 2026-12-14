// v0.18.7 Luffy rework: A-tier damage text, the solid Gears, per-move damage label. Key-by-key edit of en_us.json.
const fs = require('fs');
const file = process.argv[2] || 'src/main/resources/assets/projecthero/lang/en_us.json';
let text = fs.readFileSync(file, 'utf8');
const set = {
  'projecthero.luffy.gear.gear5.desc': 'The cartoon body: solid white with a cloud of white hair, loose and bouncy. Moves at the top of each range. Stamina burns very fast, then 60 s exhausted.',
  'projecthero.luffy.move.gear5_hz.desc': 'An enormous fist dropped on the aimed spot: up to 60.',
  'projecthero.guide.luffy.damage_text': 'A tier. Regular moves do 15-24, area moves 11-18, strong moves 22-28, and ultimates up to 60 depending on the move (multi-hit moves count every blow on one target). Gear 5 sits at the top of each range or a little above, never past 60. Armament Haki adds 20%. Squadmates are never hit. Nothing breaks blocks: Ground Grab lifts copies of the ground.',
  'projecthero.luffy.dmg': '%s dmg',
  'projecthero.guide.luffy.gear2_look': 'Gear 2: the skin flushed pink-red, steam pouring off the body.',
};
const esc = s => JSON.stringify(s);
const q = k => esc(k).replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
let changed = 0, added = 0;
for (const [k, v] of Object.entries(set)) {
  const re = new RegExp('^(  ' + q(k) + ': )".*?"(,?)(\\r?)$', 'm');
  if (re.test(text)) { text = text.replace(re, (m, a, c, r) => a + esc(v) + c + r); changed++; }
  else { text = text.replace(/(  "projecthero\.luffy\.tough": .*?,)(\r?\n)/, (m, a, nl) => a + nl + '  ' + esc(k) + ': ' + esc(v) + ',' + nl); added++; }
}
JSON.parse(text);
fs.writeFileSync(file, text);
console.log({ changed, added });
