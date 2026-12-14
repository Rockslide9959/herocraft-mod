// v0.18.7 Luffy round 2: Gomu Gomu no Mi name, no boss drops, A-tier toughness. Key-by-key edit of en_us.json (CRLF kept).
const fs = require('fs');
const file = process.argv[2] || 'src/main/resources/assets/projecthero/lang/en_us.json';
let text = fs.readFileSync(file, 'utf8');
const set = {
  'item.projecthero.gum_gum_fruit': 'Gomu Gomu no Mi',
  'item.projecthero.gum_gum_fruit.tooltip': 'The Gum-Gum Fruit. Eat it to become Luffy: a rubber body and seven Gears. Replaces your Primary power.',
  'projecthero.jei.gum_gum_fruit': 'The Gomu Gomu no Mi (the Gum-Gum Fruit). Found only in shipwreck treasure chests and buried treasure (about 1 in 33 each), so a world can hold several. Eat it to become Luffy: a rubber body, Stamina and seven Gears (H). Takes 60% less damage (Gear 5: 70%). A second Devil Fruit kills you. Random serums never give it.',
  'message.projecthero.luffy.title': 'GOMU GOMU NO MI',
  'message.projecthero.luffy.acquired': 'You ate the Gomu Gomu no Mi. You are Luffy!',
  'message.projecthero.luffy.no_power': "You don't have the Gomu Gomu no Mi's power.",
  'projecthero.guide.luffy': 'Luffy (Gomu Gomu no Mi)',
  'projecthero.guide.luffy.tier': 'A-tier Hero power (Gear 5 is a lower S tier). Replaces your Primary power.',
  'projecthero.guide.luffy.body': 'Eat the Gomu Gomu no Mi (the Gum-Gum Fruit) and your body turns to rubber. Your arms and legs stretch into punches, grabs and swings, and seven Gears change every move you have.',
  'projecthero.guide.luffy.getting_text': 'The Gomu Gomu no Mi is purple with swirls. It turns up only in shipwreck treasure chests and buried treasure (about 1 in 33 each), so a world can hold several. Eating one plays a short scene, then you are Luffy. Random serums never give it.',
  'projecthero.guide.luffy.rubber_text': 'Takes 60% less damage from everything (A tier), 70% less in Gear 5. Swords, axes and tridents count the same as any hit, and armour still helps. No fall damage (you bounce; sneak to land without bouncing). Lightning does nothing. Arrows and bullets bounce off. Fully underwater the cut is gone with the rest of your powers.',
  'projecthero.luffy.tough': 'Takes %s%% less damage',
};
const drop = ['message.projecthero.luffy.fruit_drop'];
const esc = s => JSON.stringify(s);
let changed = 0, added = 0, removed = 0;
for (const [k, v] of Object.entries(set)) {
  const re = new RegExp('^(  ' + esc(k).replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + ': )".*?"(,?)\\r?$', 'm');
  if (re.test(text)) { text = text.replace(re, (m, a, c) => a + esc(v) + c + (m.endsWith('\r') ? '\r' : '')); changed++; }
  else {
    text = text.replace(/(  "projecthero\.luffy\.unlock\.gear3": .*?,)(\r?\n)/, (m, a, nl) => a + nl + '  ' + esc(k) + ': ' + esc(v) + ',' + nl); added++;
  }
}
for (const k of drop) {
  const re = new RegExp('^  ' + esc(k).replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + ': .*\\r?\\n', 'm');
  if (re.test(text)) { text = text.replace(re, ''); removed++; }
}
JSON.parse(text);
fs.writeFileSync(file, text);
console.log({ changed, added, removed });
