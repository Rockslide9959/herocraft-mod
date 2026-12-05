// v0.18.2 Dino Charge: add the five Energem "Kwamis" to every exhaustive switch over Kwami (CRLF-safe).
const fs = require('fs');
const RS = 'RED_ENERGEM, BLACK_ENERGEM, BLUE_ENERGEM, GREEN_ENERGEM, PINK_ENERGEM';
const edits = [
  ['src/main/java/com/projecthero/mod/miraculous/Miraculous.java', /(\t+)case LONGG -> net\.minecraft\.world\.item\.Items\.COOKED_SALMON; \/\/ v0\.17\.3/, (m, t) => `${m}\n${t}case ${RS} -> net.minecraft.world.item.Items.AIR; // v0.18.2: Rangers eat nothing (the Charger recharges)`],
  ['src/main/java/com/projecthero/mod/miraculous/MiraculousPhrases.java', /(\t+)case LONGG -> "Ryuko"; \/\/ v0\.17\.3/, (m, t) => `${m}\n${t}case RED_ENERGEM -> "Red Ranger"; // v0.18.2\n${t}case BLACK_ENERGEM -> "Black Ranger";\n${t}case BLUE_ENERGEM -> "Blue Ranger";\n${t}case GREEN_ENERGEM -> "Green Ranger";\n${t}case PINK_ENERGEM -> "Pink Ranger";`],
  ['src/main/java/com/projecthero/mod/miraculous/MiraculousPhrases.java', /(\t+)case LONGG -> "Longg, bring the storm!";/, (m, t) => `${m}\n${t}case ${RS} -> "Dino Charger, ready! Energize!"; // v0.18.2`],
  ['src/main/java/com/projecthero/mod/miraculous/MiraculousPhrases.java', /(\t+)case LONGG -> "Calm the storm!";/, (m, t) => `${m}\n${t}case ${RS} -> "Power down!"; // v0.18.2`],
  ['src/main/java/com/projecthero/mod/miraculous/MiraculousSequence.java', /(\t+)case LONGG -> com\.projecthero\.mod\.miraculous\.ryuko\.RyukoSequence\.TIMELINE; \/\/ v0\.17\.3/, (m, t) => `${m}\n${t}case ${RS} -> null; // v0.18.2: the Rangers morph with the quick sequence`],
  ['src/main/java/com/projecthero/mod/miraculous/item/MiraculousItems.java', /(\t+)case LONGG -> DRAGON_CHOKER;/, (m, t) => `${m}\n${t}case ${RS} -> com.projecthero.mod.dinocharge.DinoChargeItems.energemOf(kwami); // v0.18.2`],
  ['src/main/java/com/projecthero/mod/miraculous/entity/KwamiEntity.java', /(\t+)case LONGG -> base\.add\(0, owner\.getBbHeight\(\) \* 0\.8, 0\)\.add\(fwd\.scale\(0\.2\)\);/, (m, t) => `${m}\n${t}// v0.18.2: the Rangers have no Kwami (never spawned); the Dino Com is on the left wrist\n${t}case ${RS} -> base.add(0, owner.getBbHeight() * 0.44, 0).add(right.scale(-0.38));`],
  ['src/main/java/com/projecthero/mod/hero/guide/HeroPackGuide.java', /(\t+)case LONGG -> CH_RYUKO;/, (m, t) => `${m}\n${t}case ${RS} -> CH_DINO_CHARGE; // v0.18.2: one chapter for the team`],
  ['src/client/java/com/projecthero/mod/client/miraculous/MiraculousJewelLayer.java', /(\t+)case LONGG -> com\.projecthero\.mod\.client\.miraculous\.ryuko\.RyukoRender\.renderChoker\(pose, buffers, light, m\.body, on\);/, (m, t) => `${m}\n${t}// v0.18.2: the Dino Com on the left wrist (detransformed; the suit paints its own Morpher)\n${t}case ${RS} -> com.projecthero.mod.client.dinocharge.RangerRender.renderDinoCom(pose, buffers, light, m.leftArm, k, on);`],
  ['src/client/java/com/projecthero/mod/client/miraculous/MiraculousSequenceClient.java', /(\t+)case LONGG -> com\.projecthero\.mod\.client\.miraculous\.ryuko\.RyukoSequenceClient\.SCENE; \/\/ v0\.17\.3/, (m, t) => `${m}\n${t}case ${RS} -> null; // v0.18.2`],
];
for (const [f, re, fn] of edits) {
  let s = fs.readFileSync(f, 'utf8'); const crlf = s.includes('\r\n'); s = s.replace(/\r\n/g, '\n');
  if (!re.test(s)) { console.log('MISS', f, re); continue; }
  s = s.replace(re, fn);
  fs.writeFileSync(f, crlf ? s.replace(/\n/g, '\r\n') : s); console.log('ok', f);
}
