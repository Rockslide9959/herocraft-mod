// v0.18.3: backpack equip / take off / bed slot lang keys, set key by key (never rewrites other keys).
// usage: node scratchpad/add_backpack_equip_lang.js
const fs = require('fs'), path = require('path');
const p = path.join(__dirname, '..', 'src/main/resources/assets/projecthero/lang/en_us.json');
let s = fs.readFileSync(p, 'utf8');
const eol = s.includes('\r\n') ? '\r\n' : '\n';
const keys = {
  "item.projecthero.backpack.hint": "Right-click to open it. In its screen, press Equip on back to wear it; then %s opens it without holding it.",
  "item.projecthero.backpack.bed_hint": "Put a bed in its bed slot to lay out a bedroll anywhere at night.",
  "item.projecthero.backpack.bed": "Bedroll: %s",
  "message.projecthero.backpack.none": "No backpack on your back. Right-click one, then press Equip on back.",
  "message.projecthero.backpack.dropped": "Your inventory is full: the backpack was dropped at your feet.",
  "message.projecthero.backpack.no_bed": "Put a bed in the backpack's bed slot first.",
  "message.projecthero.backpack.migrated": "Backpacks now have a back slot: the one you carried is on your back. Press %s to open it; its Take off button puts it back in your inventory.",
  "container.projecthero.backpack.equip": "Equip on back",
  "container.projecthero.backpack.equip.tip": "Wear this backpack on your back, contents and all. Then the Open Backpack key opens it. A backpack already on your back swaps into this slot.",
  "container.projecthero.backpack.take_off": "Take off",
  "container.projecthero.backpack.take_off.tip": "Put this backpack back in your inventory, contents and all. If your inventory is full it is dropped at your feet.",
  "container.projecthero.backpack.bed": "Bed",
  "container.projecthero.backpack.bedroll": "Lay out bedroll",
  "container.projecthero.backpack.bedroll.tip": "Sleep where you stand. Works like a bed at night or in a thunderstorm and skips the night, but your spawn point never moves. The bed stays in the backpack.",
  "container.projecthero.backpack.bed_empty": "Put any bed here to sleep on the go. It isn't used up.",
  "container.projecthero.backpack.bed_ready": "Skips the night. Your spawn doesn't move.",
  "projecthero.jei.backpack": "A backpack is a chest you carry: right-click it to open it, and press Equip on back in its screen to wear it; then Open Backpack (B) opens it and its Take off button puts it back in your inventory. Put any bed in its bed slot to lay out a bedroll: sleep where you stand, skip the night, and keep your spawn point. It keeps its contents when dropped, stored or upgraded. Backpacks and shulker boxes never go inside one. Dye it like leather armour; a cauldron washes the dye off.",
  "projecthero.guide.devices.backpacks.body": "A backpack is a chest you carry. Right-click with it to open it. Shift-click moves stacks in and out. Everything stays inside the item, so it keeps its contents when you drop it, put it in a chest or upgrade it. A backpack never goes inside another backpack, and shulker boxes never go inside a backpack. While the screen is open the backpack itself is locked in its slot.",
  "projecthero.guide.devices.backpacks.wearing": "Wearing it: open a backpack from your hand and press Equip on back in the panel beside it. It moves onto your back, contents and all (one at a time; equipping another swaps them). Only then does Open Backpack (B, rebindable under Controls > Inventory) open it without holding it; press it again to close. The worn backpack's screen has a Take off button that puts it back in your inventory, or at your feet if that is full. Picking one up or carrying it never puts it on your back. On death it drops with your things unless keepInventory is on. A cape is hidden while you wear one, and a Captain America shield slung on your back hangs over the bag. Dye any backpack like leather armour; a water cauldron washes the dye off.",
  "projecthero.guide.devices.backpacks.bedroll": "Bedroll: every backpack has a bed slot in the panel beside its storage. Put any bed in it (it is never used up) and a Lay out bedroll button appears. It works like Aizawa's Sleeping Bag: you lie down where you stand on a mat in the bed's colour and the night is skipped like in a bed, but your spawn point never moves. Same rules as a bed: only at night or in a thunderstorm, on solid ground, with no monsters close by, enough players asleep on a server, and not in the Nether or the End."
};
const lines = s.split(eol);
for (const [k, v] of Object.entries(keys)) {
  const val = JSON.stringify(v);
  const idx = lines.findIndex(l => l.trimStart().startsWith(JSON.stringify(k) + ':'));
  if (idx >= 0) {
    const comma = lines[idx].trimEnd().endsWith(',') ? ',' : '';
    lines[idx] = '  ' + JSON.stringify(k) + ': ' + val + comma;
  } else {
    // insert after the last backpack key
    let after = -1; lines.forEach((l, i) => { if (l.includes('"item.projecthero.netherite_backpack.hint"') || l.includes('backpack')) after = i; });
    if (!lines[after].trimEnd().endsWith(',')) lines[after] += ',';
    lines.splice(after + 1, 0, '  ' + JSON.stringify(k) + ': ' + val + ',');
  }
}
// fix a trailing comma before the closing brace, if an insert landed last
let out = lines.join(eol).replace(/,(\s*)\}\s*$/, '$1}' + eol);
JSON.parse(out);
fs.writeFileSync(p, out);
console.log('ok');
