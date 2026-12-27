// City v2 part 7: skins of the supervillains and their armies. node scratchpad/v01811/bigcity/attack_assets.js
const fs = require('fs');
const src = fs.readFileSync(__dirname + '/base_assets.js', 'utf8').replace(/\r\n/g, '\n');
const helpers = src.slice(src.indexOf("const fs ="), src.indexOf("const SK = {};"));
const h = new Function('require', '__dirname', helpers + ';return {A, Pic, rnd, hex, shade, mix, Skin, cloth, plain, knit, flesh, eyes, boots, gloves, trousers, belt};')(require, __dirname);
const {A, rnd, hex, shade, mix, Skin, cloth, plain, flesh, boots, gloves, trousers, belt} = h;
const SK = {};
/** Zigzag down a part. */
const bolt = (s, part, f, c, x, y, n, d = 1) => { let i = x; for (let j = 0; j < n; j++) { s.put(part, f, c, i, y + j, 1, 1); if (j % 3 === 1) { i += d; s.put(part, f, c, i, y + j, 1, 1); } if (j % 6 === 5) i -= 2 * d; } };

// ---- Overload: an engineer who became the grid: black rubber suit, copper coils, a glass dome over glowing eyes
SK.overload = s => {
  const suit = cloth('161B26'), cu = (i, j) => shade('C9793A', (j % 2 ? 0.72 : 1.12) * (0.95 + rnd() * 0.1)), g = '58E2FF', w = 'E6FCFF';
  flesh(s, 'BFE9F5', { mouth: '2A6C86' }); s.put('head', 'front', w, 1, 4, 2, 1); s.put('head', 'front', w, 5, 4, 2, 1); s.put('head', 'front', g, 1, 3, 2, 1); s.put('head', 'front', g, 5, 3, 2, 1);
  bolt(s, 'head', 'front', '7FE4FF', 6, 4, 4, -1); for (const f of ['right', 'left', 'back', 'top']) s.put('head', f, suit); s.put('head', 'front', suit, 0, 0, 8, 2); s.put('head', 'front', suit, 0, 2, 1, 6); s.put('head', 'front', suit, 7, 2, 1, 6);
  s.round('hat', (i, j, f) => j === 0 || j === 1 ? cu(i, j) : f !== 'front' && j > 5 ? cu(i, j) : 0); s.put('hat', 'top', (i, j) => Math.hypot(i - 3.5, j - 3.5) < 2.2 ? hex(Math.hypot(i - 3.5, j - 3.5) < 1.2 ? w : g) : shade('2A3040', 0.9 + rnd() * 0.2));
  s.put('hat', 'right', g, 3, 3, 2, 2); s.put('hat', 'left', g, 3, 3, 2, 2); s.put('hat', 'right', w, 3, 3, 1, 1); s.put('hat', 'left', w, 4, 3, 1, 1);
  s.all('body', suit); s.arms(suit, 0, 12); s.put('rarm', 'top', suit); s.put('larm', 'top', suit);
  s.put('body', 'front', (i, j) => { const r = Math.hypot(i - 3.5, j - 3.5); return r < 1.1 ? hex(w) : r < 2.1 ? hex(g) : r < 3.1 ? cu(i, j) : 0; }, 0, 0, 8, 8);
  bolt(s, 'body', 'front', g, 1, 6, 5); bolt(s, 'body', 'front', g, 6, 6, 5, -1); s.put('body', 'back', cu, 1, 2, 2, 7); s.put('body', 'back', cu, 5, 2, 2, 7); s.put('body', 'back', g, 3, 2, 2, 7); s.put('body', 'back', w, 3, 4, 1, 3);
  s.round('jacket', (i, j) => j < 2 && (i + j) % 4 !== 3 ? shade('3A4254', 0.9 + rnd() * 0.2) : 0); s.put('jacket', 'top', '3A4254');
  for (const a of ['rsleeve', 'lsleeve']) { s.round(a, (i, j) => j >= 1 && j < 7 && j % 3 !== 0 ? cu(i, j) : 0); s.round(a, (i, j) => j === 8 ? hex(g) : j > 8 ? shade('2A3040', 0.9 + rnd() * 0.2) : 0); s.put(a, 'bottom', g); s.put(a, 'top', cu); }
  trousers(s, '161B26'); for (const l of ['rleg', 'lleg']) { bolt(s, l, 'front', g, 1, 0, 7); } for (const l of ['rpants', 'lpants']) s.round(l, (i, j) => j === 7 || j === 9 ? cu(i, j) : 0); boots(s, '2A3040', 8, g); belt(s, '7E4A22', g);
};
SK.volt_trooper = s => {
  flesh(s, 'C89B78'); const hel = cloth('2E3A4C', { fall: 0.02 }); for (const f of ['top', 'right', 'left', 'back']) s.put('head', f, hel); s.put('head', 'front', hel);
  s.put('head', 'front', (i, j) => mix('BFF4FF', '2C9FD0', Math.min(1, j / 4 + i / 16)), 1, 2, 6, 3); s.put('head', 'front', '1A2230', 2, 6, 4, 1); s.put('head', 'front', '1A2230', 3, 7, 2, 1);
  s.round('hat', (i, j, f) => f !== 'front' && j === 3 ? hex('3CC8FF') : j === 0 ? shade('44546C', 1) : 0); s.put('hat', 'top', '3CC8FF', 3, 1, 2, 6); s.put('hat', 'left', '56657C', 2, 2, 3, 4); s.put('hat', 'right', '56657C', 3, 2, 3, 4);
  s.all('body', cloth('27313F')); s.arms(cloth('27313F', { s: 2 }), 0, 12); s.put('rarm', 'top', '44546C'); s.put('larm', 'top', '44546C');
  const pl = cloth('44546C', { fall: 0.02 }); s.put('jacket', 'front', pl, 1, 0, 6, 8); s.put('jacket', 'back', pl, 1, 0, 6, 9); bolt(s, 'jacket', 'front', '58E2FF', 4, 1, 6, -1); s.put('jacket', 'back', '1A2230', 2, 2, 4, 6); s.put('jacket', 'back', '58E2FF', 3, 3, 2, 1); s.put('jacket', 'back', '58E2FF', 3, 5, 2, 1);
  for (const a of ['rsleeve', 'lsleeve']) { s.round(a, pl, 0, 3); s.round(a, '3CC8FF', 3, 1); s.put(a, 'top', pl); }
  trousers(s, '222B38', { knee: '44546C' }); s.put('rpants', 'right', '3CC8FF', 1, 0, 1, 8); s.put('lpants', 'left', '3CC8FF', 2, 0, 1, 8); belt(s, '12161E', '58E2FF'); gloves(s, 'D9A02E'); boots(s, '171C25', 8);
};
// ---- the Cinder Queen: charred skin with embers in the cracks, hair of flame, a gown of soot and gold
SK.cinder_queen = s => {
  const fire = (i, j) => mix('FFE58A', 'D2300E', Math.min(1, j / 7 + (i * 5 + j * 3) % 4 * 0.09)), char = (i, j) => (i * 7 + j * 5) % 11 === 0 ? hex('FF8A2A') : (i * 3 + j * 11) % 17 === 0 ? hex('C43A10') : shade('3A2522', 0.9 + rnd() * 0.25);
  flesh(s, '7A4A3C', { mouth: 'FF9A3A' }); s.put('head', 'front', 'FFD35A', 1, 4, 2, 1); s.put('head', 'front', 'FFD35A', 5, 4, 2, 1); s.put('head', 'front', 'FFF6D0', 2, 4, 1, 1); s.put('head', 'front', 'FFF6D0', 5, 4, 1, 1); s.put('head', 'front', '2A1512', 1, 3, 2, 1); s.put('head', 'front', '2A1512', 5, 3, 2, 1);
  s.put('head', 'front', 'FF7A1E', 0, 5, 1, 2); s.put('head', 'front', 'FF7A1E', 7, 6, 1, 2); s.put('head', 'front', 'E0591A', 1, 6, 1, 1);
  for (const f of ['right', 'left', 'back', 'top']) s.put('head', f, fire); s.put('head', 'front', fire, 0, 0, 8, 2); s.put('head', 'front', fire, 0, 2, 1, 2); s.put('head', 'front', fire, 7, 2, 1, 2);
  for (const f of ['right', 'left', 'back']) s.put('hat', f, (i, j) => (i * 3 + j) % 5 < 4 - j / 3 ? fire(i, j + 1) : 0, 0, 1, 8, 7); s.round('hat', (i, j) => j === 1 ? hex('E9B23C') : j === 0 && i % 2 === 0 ? hex('FFD978') : 0); s.put('hat', 'front', 'E23A1A', 3, 0, 2, 1); s.put('hat', 'top', (i, j) => (i + j) % 3 ? fire(i, j / 3) : 0);
  s.all('body', cloth('2B1B1E')); s.put('body', 'front', char, 2, 0, 4, 3); s.put('body', 'front', 'E9B23C', 1, 2, 2, 1); s.put('body', 'front', 'E9B23C', 5, 2, 2, 1); s.put('body', 'front', 'E9B23C', 3, 3, 2, 1); s.put('body', 'front', 'FF5A1E', 3, 4, 2, 2); s.put('body', 'front', 'FFE58A', 3, 4, 1, 1);
  for (const x of [1, 6]) s.put('body', 'front', 'B3431A', x, 4, 1, 6); s.put('body', 'back', char, 2, 0, 4, 6); s.put('body', 'back', 'E9B23C', 2, 6, 4, 1);
  s.round('jacket', (i, j, f) => j > 9 ? fire(i, j - 8) : f === 'back' && j > 7 ? fire(i, j - 6) : 0); s.put('jacket', 'top', (i) => i < 2 || i > 5 ? hex('E9B23C') : 0);
  for (const a of ['rarm', 'larm']) { s.all(a, char); s.round(a, 'E9B23C', 2, 1); s.round(a, 'E9B23C', 7, 1); } for (const a of ['rsleeve', 'lsleeve']) { s.round(a, (i, j) => j > 8 && (i + j) % 3 ? fire(i, j - 8) : j === 0 ? hex('E9B23C') : 0); s.put(a, 'bottom', 'FFE58A'); }
  for (const l of ['rleg', 'lleg']) { s.all(l, char); s.round(l, 'E9B23C', 8, 1); } for (const l of ['rpants', 'lpants']) s.round(l, (i, j, f) => { const len = f === 'front' ? 5 + i % 2 : 9 + (i * 3) % 4; return j > len ? 0 : j > len - 3 ? fire(i, j - len + 5) : shade(j % 4 === 3 ? '4A2A22' : '2B1B1E', 0.95 + rnd() * 0.1); });
  belt(s, 'E9B23C', 'E23A1A');
};
SK.cinder_raider = s => {
  flesh(s, 'A9714E'); const hood = cloth('4A2620', { fall: 0.02 }); for (const f of ['top', 'right', 'left', 'back']) s.put('head', f, hood); s.put('head', 'front', hood, 0, 0, 8, 2);
  s.put('head', 'front', plain('1C1717', 0.2), 0, 5, 8, 3); s.put('head', 'front', '3A3032', 1, 3, 6, 2); s.put('head', 'front', 'FF9A2A', 1, 3, 2, 2); s.put('head', 'front', 'FF9A2A', 5, 3, 2, 2); s.put('head', 'front', 'FFE9A8', 1, 3, 1, 1); s.put('head', 'front', 'FFE9A8', 5, 3, 1, 1);
  s.put('hat', 'front', '7E766E', 2, 5, 4, 3); s.put('hat', 'front', '2A2624', 3, 6, 2, 2); s.round('hat', (i, j) => j === 2 ? hex('2A2624') : 0); s.put('hat', 'left', 'C2501E', 4, 4, 3, 3); s.put('hat', 'right', 'C2501E', 1, 4, 3, 3);
  s.all('body', cloth('5A3024')); s.arms(cloth('5A3024', { s: 1 }), 0, 12); s.put('rarm', 'top', '3A221C'); s.put('larm', 'top', '3A221C'); const soot = (i, j, f) => (i * 5 + j * 7 + f.length) % 8 < 2 ? shade('241816', 0.8 + rnd() * 0.5) : 0; s.round('body', soot); s.arms(soot, 0, 12);
  const ap = cloth('2E2523'); s.put('jacket', 'front', ap, 1, 1, 6, 11); s.put('jacket', 'front', 'E0611E', 2, 3, 4, 1); s.put('jacket', 'front', 'FFB84A', 3, 2, 2, 3); s.put('jacket', 'front', 'FFF0B8', 3, 4, 1, 1); s.put('jacket', 'back', plain('B8442A', 0.15), 1, 1, 3, 8); s.put('jacket', 'back', plain('B8442A', 0.15), 5, 1, 2, 8); s.put('jacket', 'back', 'D9C9A0', 1, 3, 6, 1); s.put('jacket', 'back', 'D9C9A0', 1, 1, 2, 1);
  trousers(s, '33262A', { knee: '1F1819' }); belt(s, '1A1413', 'E9B23C'); gloves(s, '201918', 7); boots(s, '1D1716', 7); s.round('rpants', 'E0611E', 6, 1); s.round('lpants', 'E0611E', 6, 1);
};
// ---- Landslide: a mountain that walks: slabs of stone over earth, ore in the cracks, moss on the shoulders
SK.landslide = s => {
  const rock = (c = '7C756B') => (i, j, f) => { const slab = (Math.floor((i + (Math.floor(j / 3) % 2) * 2) / 4) * 7 + Math.floor(j / 3) * 5 + f.length) % 5; const crack = j % 3 === 2 && (i + slab) % 4 !== 1 || (i + Math.floor(j / 3) * 2) % 4 === 3; return shade(c, (crack ? 0.62 : 0.92 + slab * 0.06) * (0.94 + rnd() * 0.12)); };
  const moss = c => (i, j) => (i * 5 + j * 3) % 7 < 5 - j ? shade(c, 0.85 + rnd() * 0.3) : 0, ore = 'FFB03A';
  for (const p of ['head', 'body', 'rarm', 'larm', 'rleg', 'lleg']) s.all(p, rock());
  s.put('head', 'front', shade('7C756B', 0.45), 0, 3, 8, 2); s.put('head', 'front', ore, 1, 4, 2, 1); s.put('head', 'front', ore, 5, 4, 2, 1); s.put('head', 'front', 'FFF0B0', 2, 4, 1, 1); s.put('head', 'front', 'FFF0B0', 5, 4, 1, 1); s.put('head', 'front', shade('7C756B', 0.4), 1, 6, 6, 1); for (const i of [1, 3, 5]) s.put('head', 'front', 'C9C2B4', i, 6, 1, 1);
  const brow = rock('948C80'); s.put('hat', 'front', brow, 0, 1, 8, 2); s.put('hat', 'front', brow, 1, 7, 6, 1); s.put('hat', 'top', (i, j) => (i * 3 + j * 5) % 7 < 5 ? shade('6E8F4A', 0.8 + rnd() * 0.35) : 0); for (const f of ['left', 'right', 'back']) s.put('hat', f, moss('6E8F4A'), 0, 0, 8, 4);
  s.put('body', 'front', ore, 3, 3, 2, 1); s.put('body', 'front', ore, 4, 4, 1, 3); s.put('body', 'front', ore, 2, 6, 2, 1); s.put('body', 'front', 'FFF0B0', 4, 4, 1, 1); s.put('body', 'back', ore, 2, 4, 4, 1); s.put('body', 'back', ore, 5, 5, 1, 3);
  const slab = rock('948C80'); s.put('jacket', 'front', slab, 0, 0, 8, 3); s.put('jacket', 'front', slab, 0, 3, 2, 5); s.put('jacket', 'front', slab, 6, 3, 2, 5); s.put('jacket', 'back', slab, 0, 0, 8, 4); s.put('jacket', 'back', slab, 1, 7, 6, 3); s.put('jacket', 'top', moss('6E8F4A')); s.round('jacket', (i, j) => j > 9 ? shade('6A4A30', 0.85 + rnd() * 0.3) : 0);
  for (const a of ['rsleeve', 'lsleeve']) { s.round(a, (i, j) => j < 4 ? slab(i, j, a) : j > 7 ? slab(i, j, 'x') : 0); s.put(a, 'top', (i, j) => shade('6E8F4A', 0.8 + rnd() * 0.35)); s.round(a, moss('6E8F4A'), 0, 3); s.put(a, 'bottom', slab); s.put(a, 'front', ore, 1, 5, 1, 3); }
  for (const l of ['rpants', 'lpants']) { s.round(l, (i, j) => j > 7 ? slab(i, j, l) : j < 2 ? shade('6A4A30', 0.85 + rnd() * 0.3) : 0); } for (const l of ['rleg', 'lleg']) s.put(l, 'front', ore, 2, 3, 1, 3);
};
SK.landslide_crew = s => {
  flesh(s, 'B98560', { eye: '3A2A1C', brow: '2A1C12' }); const hat = cloth('E0A52A', { fall: 0.03 }); s.put('head', 'top', hat); s.round('head', plain('2A1C12', 0.2), 0, 3); s.put('head', 'front', '4A3524', 1, 6, 6, 2); s.put('head', 'front', '8A5240', 3, 6, 2, 1);
  s.round('hat', hat, 0, 3); s.put('hat', 'top', hat); s.round('hat', shade('E0A52A', 0.75), 2, 1); s.put('hat', 'front', 'FFF3C4', 3, 0, 2, 2); s.put('hat', 'front', '3A3D44', 2, 0, 1, 2); s.put('hat', 'front', '3A3D44', 5, 0, 1, 2);
  s.all('body', cloth('6A5A48')); s.arms(cloth('6A5A48', { s: 1 }), 0, 5); s.put('rarm', 'top', '5A4C3C'); s.put('larm', 'top', '5A4C3C'); s.arms(plain('B98560', 0.06), 5, 5); const dust = (i, j, f) => (i * 5 + j * 7 + f.length) % 9 < 2 ? shade('9A8A72', 0.85 + rnd() * 0.3) : 0; s.round('body', dust); s.arms(dust, 3, 8);
  const vest = cloth('C25A22'); for (const f of ['right', 'left', 'back']) s.put('jacket', f, vest, 0, 0, 8, 10); s.put('jacket', 'front', vest, 0, 0, 3, 10); s.put('jacket', 'front', vest, 5, 0, 3, 10); s.put('jacket', 'top', vest); s.round('jacket', (i, j, f) => (j === 4 || j === 7) && !(f === 'front' && (i === 3 || i === 4)) ? hex('F2E9A8') : 0);
  s.put('jacket', 'back', '3A2E26', 3, 1, 2, 2); trousers(s, '4A4438', { knee: '2E2A24' }); s.legs(dust, 4, 6); belt(s, '2A1F16', 'C9CED6'); gloves(s, 'A8905C', 9); boots(s, '3A2A1C', 8);
};
// ---- the Crypt Lord's dead: bones in rags and old mail, violet light in their eyes
SK.crypt_soldier = s => {
  const bone = (i, j) => shade('D8D0BC', 0.86 + rnd() * 0.16 - (j > 6 ? 0.08 : 0)), dark = '1C1524', v = 'C56BFF';
  s.all('head', bone); s.put('head', 'front', dark, 1, 3, 2, 2); s.put('head', 'front', dark, 5, 3, 2, 2); s.put('head', 'front', v, 2, 4, 1, 1); s.put('head', 'front', v, 5, 4, 1, 1); s.put('head', 'front', '6A5F52', 3, 5, 2, 1); s.put('head', 'front', (i) => i % 2 ? hex(dark) : bone(i, 7), 1, 7, 6, 1); s.put('head', 'back', '8A7F6C', 2, 2, 1, 4); s.put('head', 'top', '8A7F6C', 5, 2, 1, 4);
  const mail = (i, j) => shade('5A5A66', (i + j) % 2 ? 0.8 : 1.1), rag = cloth('43305A', { fall: 0.03 });
  s.round('hat', (i, j, f) => j < 2 ? shade('6E6A72', (j ? 0.8 : 1) * (0.9 + rnd() * 0.2)) : f !== 'front' && j < 6 ? mail(i, j) : f === 'front' && (i === 0 || i === 7) && j < 6 ? mail(i, j) : 0); s.put('hat', 'top', plain('6E6A72', 0.2)); s.put('hat', 'front', 'A8622E', 3, 0, 2, 3);
  s.all('body', dark); for (const y of [1, 3, 5, 7]) { s.put('body', 'front', bone, 1, y, 6, 1); s.put('body', 'back', bone, 1, y, 6, 1); s.put('body', 'left', bone, 0, y, 4, 1); s.put('body', 'right', bone, 0, y, 4, 1); } s.put('body', 'front', bone, 3, 0, 2, 11); s.put('body', 'back', bone, 3, 0, 2, 11);
  s.put('jacket', 'front', mail, 0, 0, 3, 7); s.put('jacket', 'front', mail, 0, 7, 2, 2); s.put('jacket', 'back', rag, 0, 0, 8, 10); s.round('jacket', (i, j) => j > 8 && (i * 3 + j) % 4 ? rag(i, j, 'x') : 0); s.put('jacket', 'top', mail); s.put('jacket', 'front', v, 5, 4, 1, 1);
  for (const a of ['rarm', 'larm']) { s.all(a, dark); s.round(a, (i) => i === 1 || i === 2 ? bone(i, 3) : 0); s.round(a, bone, 5, 1); s.round(a, bone, 10, 2); s.put(a, 'bottom', bone); } s.round('rsleeve', (i, j) => j < 4 ? mail(i, j) : 0); s.put('rsleeve', 'top', mail); s.round('lsleeve', (i, j) => j < 3 + i % 3 ? rag(i, j, 'x') : 0); s.put('lsleeve', 'top', rag);
  for (const l of ['rleg', 'lleg']) { s.all(l, dark); s.round(l, (i) => i === 1 || i === 2 ? bone(i, 3) : 0); s.round(l, bone, 5, 2); s.round(l, bone, 11, 1); } for (const l of ['rpants', 'lpants']) s.round(l, (i, j) => j < 4 + (i * 3) % 4 ? rag(i, j, 'x') : 0); belt(s, '3A2A1C', 'A8622E');
};
fs.mkdirSync(A + 'textures/entity/syndicate/city', {recursive: true});
for (const [n, f] of Object.entries(SK)) { for (let i = 0; i < n.length * 7; i++) rnd(); const s = new Skin(); f(s); s.p.save(A + 'textures/entity/syndicate/city/' + n + '.png'); }
fs.copyFileSync(A + 'textures/entity/hideout/crypt_lord.png', A + 'textures/entity/syndicate/city/crypt_lord.png'); // the Crypt Lord as in the approved picture
