// City v2 part 6: skins of the crooks and bosses, the getaway car, the bomb. node scratchpad/v01811/bigcity/base_assets.js [preview.png]
const fs = require('fs'), zlib = require('zlib');
const src = fs.readFileSync(__dirname + '/office_assets.js', 'utf8');
const head = src.slice(src.indexOf('const A ='), src.indexOf('const cork ='));
const {A, D, json, Pic, rnd} = new Function('fs', 'zlib', 'require', head + ';return {A, D, json, Pic, rnd};')(fs, zlib, require);
const hex = c => (typeof c === 'string' ? parseInt(c, 16) * 256 + 255 : c) >>> 0;
const shade = (c, k) => { c = hex(c); const f = s => Math.max(0, Math.min(255, Math.round((c >>> s & 255) * k))); return ((f(24) << 24 | f(16) << 16 | f(8) << 8 | (c & 255)) >>> 0); };
const mix = (a, b, t) => { a = hex(a); b = hex(b); const f = s => Math.round((a >>> s & 255) * (1 - t) + (b >>> s & 255) * t); return ((f(24) << 24 | f(16) << 16 | f(8) << 8 | 255) >>> 0); };

// ---------------------------------------------------------------- player skins
const PARTS = { head: [0, 0, 8, 8, 8], hat: [32, 0, 8, 8, 8], body: [16, 16, 8, 12, 4], jacket: [16, 32, 8, 12, 4], rarm: [40, 16, 4, 12, 4], rsleeve: [40, 32, 4, 12, 4], larm: [32, 48, 4, 12, 4], lsleeve: [48, 48, 4, 12, 4], rleg: [0, 16, 4, 12, 4], rpants: [0, 32, 4, 12, 4], lleg: [16, 48, 4, 12, 4], lpants: [0, 48, 4, 12, 4] };
class Skin {
  constructor() { this.p = new Pic(64, 64); }
  face(part, f) { const [x, y, w, h, d] = PARTS[part]; return { top: [x + d, y, w, d], bottom: [x + d + w, y, w, d], right: [x, y + d, d, h], front: [x + d, y + d, w, h], left: [x + d + w, y + d, d, h], back: [x + 2 * d + w, y + d, w, h] }[f]; }
  /** c: colour or (i, j, face) => colour|0 */
  put(part, f, c, x = 0, y = 0, w = 99, h = 99) { const [a, b, W, H] = this.face(part, f); for (let j = Math.max(0, y); j < Math.min(H, y + h); j++) for (let i = Math.max(0, x); i < Math.min(W, x + w); i++) { const v = typeof c === 'function' ? c(i, j, f) : hex(c); if (v) this.p.dot(a + i, b + j, v); } }
  round(part, c, y = 0, h = 99) { for (const f of ['right', 'front', 'left', 'back']) this.put(part, f, c, 0, y, 99, h); }
  all(part, c) { for (const f of ['top', 'bottom', 'right', 'front', 'left', 'back']) this.put(part, f, c); }
  arms(c, y, h) { this.round('rarm', c, y, h); this.round('larm', c, y, h); }
  legs(c, y, h) { this.round('rleg', c, y, h); this.round('lleg', c, y, h); }
}
/** Cloth: folds that fall down it, darker to the sides and the hem, a little noise. */
const cloth = (c, o = {}) => (i, j, f) => {
  const fold = Math.sin(i * 1.9 + j * 0.45 + (o.s || 0)) * 0.05, side = f === 'right' || f === 'left' ? 0.9 : f === 'back' ? 0.94 : 1;
  const edge = f === 'front' || f === 'back' ? (i === 0 || i === 7 ? 0.92 : 1) : 1;
  return shade(c, (1.05 - j * (o.fall ?? 0.014) + fold) * side * edge * (0.97 + rnd() * 0.06));
};
const plain = (c, n = 0.05) => () => shade(c, 1 - n / 2 + rnd() * n);
const knit = c => (i, j, f) => shade(c, (j % 2 ? 0.9 : 1.05) * ((i + j) % 2 ? 0.96 : 1.02) * (f === 'back' ? 0.92 : 1));
function flesh(s, c, o = {}) {
  s.all('head', (i, j, f) => shade(c, (f === 'front' ? 1 : f === 'bottom' ? 0.8 : 0.93) * (j > 5 ? 0.95 : 1) * (0.98 + rnd() * 0.04)));
  s.put('head', 'front', shade(c, 0.86), 3, 4, 2, 1); s.put('head', 'front', shade(c, 1.07), 3, 3, 2, 1);
  s.put('head', 'front', shade(c, 0.78), 1, 5, 1, 1); s.put('head', 'front', shade(c, 0.78), 6, 5, 1, 1);
  if (o.mouth !== 0) s.put('head', 'front', o.mouth || shade(c, 0.62), 2, 6, 4, 1);
  eyes(s, o.eye || '3A2A1C', c, o.brow);
  s.all('rarm', (i, j) => shade(c, 1 - j * 0.01 + rnd() * 0.04)); s.all('larm', (i, j) => shade(c, 1 - j * 0.01 + rnd() * 0.04));
}
function eyes(s, e, c, brow) { s.put('head', 'front', 'F4F1EA', 1, 4, 1, 1); s.put('head', 'front', e, 2, 4, 1, 1); s.put('head', 'front', e, 5, 4, 1, 1); s.put('head', 'front', 'F4F1EA', 6, 4, 1, 1); if (brow) { s.put('head', 'front', brow, 1, 3, 2, 1); s.put('head', 'front', brow, 5, 3, 2, 1); } }
function boots(s, c, y, sole) { for (const l of ['rleg', 'lleg']) { s.round(l, cloth(c, { fall: 0 }), y, 12 - y); s.round(l, shade(c, 1.25), y, 1); s.round(l, sole || shade(c, 0.55), 11, 1); s.put(l, 'bottom', shade(c, 0.5)); s.put(l, 'front', shade(c, 1.5), 1, y + 1, 2, 1); s.put(l, 'front', shade(c, 1.5), 1, y + 3, 2, 1); } }
function gloves(s, c, y = 9) { for (const a of ['rarm', 'larm']) { s.round(a, plain(c, 0.12), y, 12 - y); s.round(a, shade(c, 1.5), y, 1); s.put(a, 'bottom', shade(c, 0.8)); } }
function trousers(s, c, o = {}) { for (const [l, k] of [['rleg', 0], ['lleg', 2]]) { s.all(l, cloth(c, { s: k })); s.put(l, 'front', shade(c, 0.82), l === 'rleg' ? 3 : 0, 0, 1, 9); if (o.knee) s.put(l, 'front', plain(o.knee, 0.1), 0, 4, 4, 3); if (o.stripe) { s.put(l, l === 'rleg' ? 'right' : 'left', o.stripe, 1, 0, 1, 12); s.put(l, l === 'rleg' ? 'right' : 'left', o.stripe, 3, 0, 1, 12); } } }
function belt(s, c, buckle) { s.round('body', plain(c, 0.1), 10, 1); s.put('body', 'front', buckle, 3, 10, 2, 1); }
const SK = {};
SK['city/robber'] = s => {
  flesh(s, 'D9A67E', { eye: '2F6B8F' });
  for (const f of ['top', 'bottom', 'right', 'left', 'back']) s.put('head', f, knit('24262C'));
  s.put('head', 'front', (i, j) => j === 4 && i > 0 && i < 7 || j === 6 && i > 1 && i < 6 ? 0 : knit('24262C')(i, j, 'front'));
  s.put('head', 'front', '8E2A2A', 1, 3, 2, 1); s.put('head', 'front', '8E2A2A', 5, 3, 2, 1); s.put('head', 'front', 'B0705C', 2, 6, 4, 1);
  s.round('hat', (i, j, f) => j > 5 ? knit('2C2F36')(i, j, f) : 0); s.put('hat', 'front', 0, 0, 0); s.put('hat', 'front', (i, j) => j === 7 || j === 0 ? knit('2C2F36')(i, j) : 0);
  s.all('body', cloth('343B48')); s.put('body', 'front', '20242C', 3, 0, 1, 10); s.put('body', 'front', 'A8ADB5', 4, 1, 1, 1); s.put('body', 'front', 'A8ADB5', 4, 5, 1, 1);
  s.put('body', 'front', '20242C', 1, 6, 2, 1); s.put('body', 'front', '20242C', 5, 6, 2, 1); s.put('body', 'front', shade('343B48', 1.2), 1, 0, 2, 1); s.put('body', 'front', shade('343B48', 1.2), 5, 0, 2, 1);
  s.put('body', 'back', '20242C', 1, 1, 6, 1);
  s.arms(cloth('343B48', { s: 1 }), 0, 12); s.put('rarm', 'top', cloth('343B48')); s.put('larm', 'top', cloth('343B48')); s.arms('8E2A2A', 3, 1); s.arms('20242C', 6, 1);
  for (let j = 0; j < 12; j++) { s.put('jacket', 'front', plain('9A7443', 0.15), Math.max(0, 7 - Math.round(j * 0.62)) - 1, j, 2, 1); s.put('jacket', 'back', plain('8A6639', 0.15), Math.min(6, Math.round(j * 0.62)), j, 2, 1); }
  s.put('jacket', 'front', 'D8C06A', 3, 5, 2, 2); s.put('jacket', 'left', plain('7E5D33', 0.2), 0, 8, 4, 4); s.put('jacket', 'left', '5A4122', 0, 8, 4, 1);
  trousers(s, '3D4032', { knee: '2B2D24' }); s.put('rpants', 'right', plain('4B4F3E', 0.1), 0, 4, 4, 4); s.put('rpants', 'right', '2B2D24', 0, 4, 4, 1); s.put('lpants', 'left', plain('4B4F3E', 0.1), 0, 4, 4, 4); s.put('lpants', 'left', '2B2D24', 0, 4, 4, 1);
  belt(s, '1C1712', 'B9BCC2'); gloves(s, '17181C'); boots(s, '231E1A', 8);
};
SK['city/gang_red'] = s => {
  const skin = 'B97A50'; flesh(s, skin, { eye: '2A1A10', brow: '1C1310' });
  for (const f of ['right', 'left', 'back']) s.put('head', f, plain('201713', 0.2), 0, 0, 8, 6); s.put('head', 'top', plain('201713', 0.2));
  s.put('head', 'front', plain(shade(skin, 0.75), 0.1), 1, 7, 6, 1); s.put('head', 'front', '6B3A2A', 6, 2, 1, 3); // a scar
  const ban = (i, j, f) => shade('C22B26', (j === 2 ? 0.75 : 1) * ((i * 3 + j * 5) % 7 === 0 ? 1.7 : 1) * (0.95 + rnd() * 0.1));
  s.round('hat', ban, 0, 3); s.put('hat', 'top', ban); s.put('hat', 'back', plain('9C1F1C', 0.1), 3, 2, 2, 5); s.put('hat', 'back', 0, 4, 5, 1, 1);
  s.all('body', cloth('E3DFD4')); s.put('body', 'front', shade(skin, 1), 2, 0, 4, 2); s.put('body', 'front', shade(skin, 0.85), 3, 2, 2, 1);
  s.put('body', 'front', 'E0B94A', 2, 1, 1, 2); s.put('body', 'front', 'E0B94A', 5, 1, 1, 2); s.put('body', 'front', 'F2D472', 3, 3, 2, 1); s.put('body', 'front', 'E0B94A', 3, 4, 2, 1);
  const vest = cloth('2A2325'); for (const f of ['right', 'left', 'back']) s.put('jacket', f, vest); s.put('jacket', 'front', vest, 0, 0, 2, 11); s.put('jacket', 'front', vest, 6, 0, 2, 11); s.put('jacket', 'top', vest);
  s.put('jacket', 'front', 'C8CCD2', 1, 1, 1, 1); s.put('jacket', 'front', 'C8CCD2', 6, 1, 1, 1); s.put('jacket', 'front', '4A3E41', 0, 6, 2, 1); s.put('jacket', 'front', '4A3E41', 6, 6, 2, 1);
  for (const [x, y, w, h] of [[2, 2, 4, 1], [1, 3, 6, 3], [2, 6, 4, 1], [3, 7, 2, 1]]) s.put('jacket', 'back', 'C22B26', x, y, w, h); s.put('jacket', 'back', '1A1415', 2, 4, 1, 1); s.put('jacket', 'back', '1A1415', 5, 4, 1, 1); s.put('jacket', 'back', 'F0D9A0', 3, 6, 2, 1);
  for (const a of ['rarm', 'larm']) { s.round(a, (i, j, f) => (i * 5 + j * 3 + (f === 'front' ? 1 : 0)) % 6 === 0 ? mix(skin, '2B3A55', 0.65) : 0, 2, 6); s.round(a, '1D1819', 9, 1); s.round(a, 'C22B26', 1, 1); }
  gloves(s, '1D1819', 10); trousers(s, '3F5674'); s.put('rleg', 'front', shade(skin, 0.9), 1, 4, 2, 1); s.put('rleg', 'front', '93A7BE', 0, 5, 3, 1); s.put('lleg', 'front', '93A7BE', 1, 2, 2, 1); s.put('lleg', 'front', shade(skin, 0.9), 1, 3, 2, 1);
  for (let j = 0; j < 4; j++) s.put('rpants', 'right', 'C8CCD2', j, 1 + (j === 1 || j === 2 ? 1 : 0), 1, 1);
  belt(s, '1C1415', 'D9B24A'); boots(s, '2B2120', 8);
};
SK['city/gang_blue'] = s => {
  const skin = 'EBC3A0'; flesh(s, skin, { eye: '2E6DA8', brow: '7A5A34' });
  for (const f of ['right', 'left', 'back']) s.put('head', f, plain('8A673B', 0.2), 0, 0, 8, 5); s.put('head', 'top', plain('8A673B', 0.2)); s.put('head', 'front', plain('8A673B', 0.2), 0, 1, 8, 1);
  const cap = cloth('1F5FB0', { fall: 0.03 }); s.put('hat', 'top', cap); s.round('hat', cap, 0, 3); s.put('hat', 'front', '16427C', 0, 2, 8, 1); s.put('hat', 'front', 'F0F2F5', 3, 0, 2, 2); s.put('hat', 'top', '16427C', 3, 3, 2, 2);
  s.all('body', cloth('2A66B4')); s.arms(cloth('2A66B4', { s: 2 }), 0, 12); s.put('rarm', 'top', cloth('2A66B4')); s.put('larm', 'top', cloth('2A66B4'));
  s.put('body', 'front', plain('1D4A86', 0.06), 1, 7, 6, 3); s.put('body', 'front', '163A6B', 1, 7, 6, 1); s.put('body', 'front', 'F0F2F5', 3, 1, 1, 4); s.put('body', 'front', 'F0F2F5', 5, 1, 1, 3); s.put('body', 'front', '163A6B', 2, 0, 5, 1);
  s.put('body', 'back', 'F0F2F5', 2, 3, 4, 1); s.put('body', 'back', 'F0F2F5', 5, 4, 1, 1); s.put('body', 'back', 'F0F2F5', 4, 5, 1, 2); s.put('body', 'back', 'F0F2F5', 3, 7, 1, 2);
  s.round('jacket', cloth('8E98A6'), 0, 2); s.put('jacket', 'back', cloth('7C8694'), 1, 0, 6, 3); s.put('jacket', 'front', 0, 2, 1, 4, 1); s.put('jacket', 'top', plain('8E98A6', 0.1)); s.put('jacket', 'bottom', 0); s.round('jacket', cloth('1D4A86'), 11, 1);
  s.arms('F0F2F5', 4, 1); s.arms('F0F2F5', 6, 1); s.arms(cloth('1D4A86'), 9, 1); for (const a of ['rarm', 'larm']) { s.round(a, plain(skin, 0.05), 10, 2); s.put(a, 'bottom', shade(skin, 0.9)); }
  trousers(s, '22262F', { stripe: 'E9ECF0' }); for (const l of ['rleg', 'lleg']) { s.round(l, plain('EEF0F2', 0.06), 9, 3); s.round(l, 'B9C0C9', 11, 1); s.put(l, 'front', '2A66B4', 1, 9, 2, 1); s.put(l, l === 'rleg' ? 'right' : 'left', '2A66B4', 1, 10, 2, 1); s.put(l, 'bottom', '8C949E'); }
};
SK['city/lair_guard'] = s => {
  flesh(s, 'C89B78', { eye: 'E8862A' });
  const hel = cloth('23252B', { fall: 0.02 }); for (const f of ['top', 'right', 'left', 'back']) s.put('head', f, hel); s.put('head', 'front', hel, 0, 0, 8, 3); s.put('head', 'front', hel, 0, 5, 8, 3);
  s.put('head', 'front', (i, j) => mix('FFB347', 'D8501E', i / 7), 0, 3, 8, 2); s.put('head', 'front', 'FFE1A8', 1, 3, 2, 1);
  s.round('hat', (i, j, f) => j === 0 || j === 2 && f !== 'front' ? hex('B3231F') : 0); s.put('hat', 'top', 'B3231F', 3, 0, 2, 8); s.put('hat', 'front', '3A3D46', 2, 6, 4, 2); s.put('hat', 'front', '101114', 3, 7, 2, 1); s.put('hat', 'left', '4A4E59', 2, 3, 3, 3); s.put('hat', 'right', '4A4E59', 3, 3, 3, 3); s.put('hat', 'left', 'E8862A', 3, 4, 1, 1); s.put('hat', 'right', 'E8862A', 4, 4, 1, 1);
  s.all('body', cloth('2B2D34')); s.arms(cloth('2B2D34'), 0, 12); s.put('rarm', 'top', '3A3D46'); s.put('larm', 'top', '3A3D46');
  const plate = cloth('3A3D46', { fall: 0.02 }); s.put('jacket', 'front', plate, 1, 1, 6, 6); s.put('jacket', 'back', plate, 1, 1, 6, 6); s.put('jacket', 'front', '23252B', 1, 4, 6, 1); s.put('jacket', 'front', 'B3231F', 3, 2, 2, 1); s.put('jacket', 'front', 'B3231F', 3, 3, 1, 1); s.put('jacket', 'back', 'B3231F', 3, 2, 2, 3);
  s.put('jacket', 'front', plain('4A4E59', 0.1), 1, 8, 2, 2); s.put('jacket', 'front', plain('4A4E59', 0.1), 5, 8, 2, 2); s.put('jacket', 'top', 'B3231F', 0, 0, 2, 4); s.put('jacket', 'top', 'B3231F', 6, 0, 2, 4);
  for (const a of ['rsleeve', 'lsleeve']) { s.round(a, plate, 0, 3); s.round(a, 'B3231F', 2, 1); s.put(a, 'top', plate); s.round(a, plate, 6, 2); }
  trousers(s, '26282E', { knee: '3A3D46' }); for (const l of ['rpants', 'lpants']) { s.put(l, 'front', plate, 0, 4, 4, 3); s.put(l, 'front', 'B3231F', 1, 5, 2, 1); }
  belt(s, '15161A', 'E8862A'); gloves(s, '15161A'); boots(s, '1A1B1F', 8);
};
SK['city/doctor_vex'] = s => {
  const skin = 'D8D9B8'; flesh(s, skin, { mouth: '5C2B3A' });
  const hair = (i, j) => shade('EDF3EE', (i * 7 + j * 3) % 5 === 0 ? 0.78 : 0.95 + rnd() * 0.08);
  s.put('head', 'top', hair); s.put('head', 'back', hair, 0, 0, 8, 7); s.put('head', 'left', hair, 3, 0, 5, 6); s.put('head', 'right', hair, 0, 0, 5, 6); s.put('head', 'front', hair, 0, 0, 8, 1); s.put('head', 'front', hair, 0, 1, 2, 1); s.put('head', 'front', hair, 6, 1, 2, 1);
  s.put('head', 'front', '6E8F5A', 1, 2, 1, 1); s.put('head', 'front', '6E8F5A', 5, 7, 1, 1);
  s.put('hat', 'front', '2A2C30', 0, 3, 8, 3); s.put('hat', 'front', '5CF07A', 1, 3, 2, 2); s.put('hat', 'front', '5CF07A', 5, 3, 2, 2); s.put('hat', 'front', 'D8FFE0', 1, 3, 1, 1); s.put('hat', 'front', 'D8FFE0', 5, 3, 1, 1); s.put('hat', 'left', '2A2C30', 0, 4, 8, 1); s.put('hat', 'right', '2A2C30', 0, 4, 8, 1); s.put('hat', 'back', '2A2C30', 0, 4, 8, 1);
  s.put('hat', 'top', (i, j) => (i * 3 + j * 5) % 4 < 2 ? hair(i, j) : 0); for (const f of ['left', 'right', 'back']) s.put('hat', f, (i, j) => j < 3 && (i + j) % 3 < 2 ? hair(i, j) : 0);
  s.all('body', cloth('4B3A5E')); s.put('body', 'front', '2F2440', 3, 0, 2, 10); s.put('body', 'front', '5CF07A', 3, 2, 1, 1); s.put('body', 'front', '5CF07A', 4, 5, 1, 1);
  const coat = cloth('EDF0EE', { fall: 0.022 }); for (const f of ['right', 'left', 'back']) s.put('jacket', f, coat); s.put('jacket', 'front', coat, 0, 0, 3, 12); s.put('jacket', 'front', coat, 5, 0, 3, 12); s.put('jacket', 'top', coat);
  s.put('jacket', 'front', 'C4CBC6', 2, 0, 1, 5); s.put('jacket', 'front', 'C4CBC6', 5, 0, 1, 5); s.put('jacket', 'front', 'C4CBC6', 5, 6, 3, 1); s.put('jacket', 'front', '5CF07A', 6, 4, 1, 2); s.put('jacket', 'front', 'E05A5A', 7, 4, 1, 2);
  for (const [f, x, y, w, h] of [['front', 0, 8, 2, 2], ['back', 5, 7, 2, 3], ['back', 4, 9, 1, 1], ['left', 1, 5, 2, 2], ['right', 2, 9, 2, 1]]) s.put('jacket', f, plain('7FC97A', 0.2), x, y, w, h);
  s.put('jacket', 'back', '6E777C', 1, 1, 6, 3); s.put('jacket', 'back', '5CF07A', 2, 1, 1, 3); s.put('jacket', 'back', '5CF07A', 5, 1, 1, 3);
  s.arms(coat, 0, 12); s.put('rarm', 'top', coat); s.put('larm', 'top', coat); s.round('lsleeve', (i, j, f) => (i + j) % 4 === 0 ? hex('5CF07A') : 0, 1, 7); gloves(s, '7A3FA0', 8);
  trousers(s, '35373D'); for (const l of ['rpants', 'lpants']) s.round(l, coat, 0, 5); s.put('rpants', 'front', 0, 3, 0, 1, 5); s.put('lpants', 'front', 0, 0, 0, 1, 5); belt(s, '201A28', '5CF07A'); boots(s, '26262B', 9);
};
SK['city/gutter_king'] = s => {
  flesh(s, '8FA07A', { mouth: 0 });
  const hood = cloth('4C5A34', { fall: 0.02 }); for (const f of ['top', 'right', 'left', 'back']) s.put('head', f, hood); s.put('head', 'front', hood, 0, 0, 8, 2); s.put('head', 'front', hood, 0, 2, 1, 6); s.put('head', 'front', hood, 7, 2, 1, 6);
  s.put('head', 'front', plain('2B2A26', 0.15), 1, 2, 6, 6); s.put('head', 'front', 'F2A93B', 1, 3, 2, 2); s.put('head', 'front', 'F2A93B', 5, 3, 2, 2); s.put('head', 'front', 'FFE3A0', 1, 3, 1, 1); s.put('head', 'front', 'FFE3A0', 5, 3, 1, 1);
  s.put('hat', 'front', '7A7466', 2, 5, 4, 3); s.put('hat', 'front', '3B382F', 3, 6, 2, 1); s.put('hat', 'left', '6A6558', 0, 5, 2, 3); s.put('hat', 'right', '6A6558', 6, 5, 2, 3); s.put('hat', 'left', '3B382F', 0, 6, 1, 1); s.put('hat', 'right', '3B382F', 7, 6, 1, 1);
  const crown = (i, j) => j === 1 ? shade('A8622E', 0.9 + rnd() * 0.25) : i % 2 === 0 ? shade('C27A3A', 0.85 + rnd() * 0.3) : 0; s.round('hat', crown, 0, 2);
  s.all('body', cloth('5B6B3E')); s.arms(cloth('5B6B3E', { s: 3 }), 0, 12); s.put('rarm', 'top', '4C5A34'); s.put('larm', 'top', '4C5A34');
  s.put('body', 'front', '3C4728', 3, 0, 1, 12); for (const y of [2, 5, 8]) s.put('body', 'front', 'C9B26A', 4, y, 1, 1);
  const muck = (i, j, f) => (i * 5 + j * 7 + f.length) % 9 < 2 ? shade('3A3322', 0.8 + rnd() * 0.4) : 0; s.round('body', muck, 6, 6); s.arms(muck, 5, 4);
  s.round('jacket', (i, j, f) => j < 2 ? shade('74603A', 0.9 + rnd() * 0.2) : f === 'back' && j < 9 && i > 1 && i < 6 ? shade('6E7A82', 0.8 + (i % 2) * 0.25) : 0); s.put('jacket', 'back', 'C2502E', 2, 4, 4, 1); s.put('jacket', 'front', 'B9BCC2', 6, 2, 1, 6); s.put('jacket', 'front', 'D88A3A', 5, 7, 2, 2);
  s.round('rsleeve', (i, j) => j > 7 ? shade('8A8F94', 0.8 + (j % 2) * 0.3) : 0); gloves(s, '2E3A2A');
  trousers(s, '3B3A2E', { knee: '5A4C30' }); for (const l of ['rpants', 'lpants']) s.round(l, (i, j) => j < 4 && !(j === 3 && i % 2) ? cloth('5B6B3E')(i, j + 6, 'back') : 0); boots(s, '33402B', 6, '1D2418');
  belt(s, '5A4326', 'C27A3A');
};
SK['city/madame_onyx'] = s => {
  const skin = 'F0D2BE'; flesh(s, skin, { mouth: 'A3164A', brow: 'C9CCD6' });
  const hair = (i, j, f) => shade('E9ECF4', (i % 3 === 1 ? 0.84 : 1) * (j > 5 ? 0.9 : 1)); for (const f of ['top', 'right', 'left', 'back']) s.put('head', f, hair); s.put('head', 'front', hair, 0, 0, 8, 2); s.put('head', 'front', hair, 0, 2, 1, 5); s.put('head', 'front', hair, 7, 2, 1, 5); s.put('head', 'front', hair, 1, 2, 3, 1);
  s.put('hat', 'left', hair, 1, 1, 7, 7); s.put('hat', 'right', hair, 0, 1, 7, 7); s.put('hat', 'back', hair, 0, 1, 8, 6); s.put('hat', 'front', '17121F', 1, 4, 2, 1); s.put('hat', 'front', '17121F', 5, 4, 2, 1); s.put('hat', 'front', 'B06CF0', 1, 4, 1, 1); s.put('hat', 'front', 'B06CF0', 5, 4, 1, 1); s.put('hat', 'front', '17121F', 3, 4, 2, 1);
  s.all('body', cloth('1F1B28')); s.put('body', 'front', 'F3EFF6', 3, 0, 2, 4); s.put('body', 'front', '7E35C4', 3, 1, 2, 5); s.put('body', 'front', '9B52E0', 3, 1, 1, 4);
  const suit = cloth('26202F'); for (const f of ['right', 'left', 'back']) s.put('jacket', f, suit); s.put('jacket', 'front', suit, 0, 0, 3, 12); s.put('jacket', 'front', suit, 5, 0, 3, 12); s.put('jacket', 'front', '3B3148', 2, 0, 1, 6); s.put('jacket', 'front', '3B3148', 5, 0, 1, 6); s.put('jacket', 'front', '7E35C4', 6, 3, 1, 1); s.put('jacket', 'front', 'D9B24A', 3, 8, 1, 1); s.put('jacket', 'top', suit);
  s.put('jacket', 'back', '7E35C4', 0, 11, 8, 1); s.round('jacket', (i, j, f) => j === 11 ? hex('7E35C4') : 0);
  s.arms(suit, 0, 12); s.put('rarm', 'top', '3B3148'); s.put('larm', 'top', '3B3148'); for (const a of ['rsleeve', 'lsleeve']) { s.round(a, '7E35C4', 1, 1); s.round(a, 'D9B24A', 8, 1); } gloves(s, '6A2BA8');
  trousers(s, '1F1B28'); s.put('rleg', 'right', '7E35C4', 1, 0, 1, 9); s.put('lleg', 'left', '7E35C4', 2, 0, 1, 9); belt(s, '0F0D14', 'D9B24A'); boots(s, '14111A', 7); s.put('rleg', 'front', 'D9B24A', 1, 8, 2, 1); s.put('lleg', 'front', 'D9B24A', 1, 8, 2, 1);
};
const made = [];
for (const [n, f] of Object.entries(SK)) { seedy(n); const s = new Skin(); f(s); s.p.save(A + 'textures/entity/syndicate/' + n + '.png'); made.push(s); }
function seedy(n) { for (let i = 0; i < n.length * 7; i++) rnd(); }

// ---------------------------------------------------------------- the getaway car, 128 x 128: painted by area, four colours
const PAINTS = ['B3231F', '23252B', '2E5C9A', 'E0A52A'];
PAINTS.forEach((c, k) => {
  const p = new Pic(128, 128), body = (i, j) => shade(c, 1.06 - j * 0.012 + (rnd() - 0.5) * 0.03);
  p.box(0, 0, 128, 128, body);
  p.box(0, 96, 128, 32, plain('16171A', 0.2));
  p.box(0, 96, 20, 20, (i, j) => { const r = Math.hypot(i - 9.5, j - 9.5); return r > 9.4 ? hex('101113') : r > 6.3 ? shade('1B1C20', 0.9 + rnd() * 0.3) : r > 5.4 ? hex('C9CED6') : r > 1.8 ? (Math.floor((Math.atan2(j - 9.5, i - 9.5) + Math.PI) / (Math.PI / 4)) % 2 ? hex('9AA1AB') : hex('3A3D44')) : hex('E2E6EC'); });
  p.box(24, 96, 24, 14, (i, j) => mix('4A6375', '1D2830', j / 13 + (i + j) % 9 / 40)); for (let i = 0; i < 8; i++) { p.dot(28 + i, 107 - i, hex('8FB0C4')); p.dot(29 + i, 107 - i, hex('8FB0C4')); }
  p.box(52, 96, 8, 6, hex('FFF3C4')); p.box(53, 97, 3, 2, hex('FFFFFF')); p.box(64, 96, 8, 6, hex('D8211C')); p.box(65, 97, 3, 2, hex('FF7A6A'));
  p.box(76, 96, 24, 8, (i, j) => j % 2 ? hex('101113') : hex('4A4E57')); // grille
  p.box(104, 96, 12, 6, hex('E8E4D2')); for (const x of [105, 107, 110, 112, 114]) p.box(x, 97, 1, 4, hex('2A2C32')); // number plate
  p.box(76, 108, 24, 6, (i, j) => shade('B9BEC6', 1 - j * 0.07)); // chrome
  p.box(104, 40, 24, 16, (i, j) => j === 3 ? hex('7A5A30') : shade('C9AE7C', 1.05 - j * 0.03 + rnd() * 0.05)); // sacks
  p.save(A + 'textures/entity/city/getaway_car_' + k + '.png');
});
// ---------------------------------------------------------------- the bomb, 32 x 32
{
  const p = new Pic(32, 32);
  p.box(0, 0, 32, 16, (i, j) => shade('C4342E', (i % 4 === 0 ? 0.6 : i % 4 === 1 ? 1.18 : 0.98) * (j % 11 === 5 ? 0.85 : 1))); // sticks
  p.box(0, 16, 16, 16, plain('2A2C32', 0.2)); p.box(1, 17, 10, 5, hex('0C1A10')); // clock case
  p.box(16, 16, 8, 8, plain('E0C23A', 0.1)); p.box(24, 16, 8, 8, plain('3C78D8', 0.1)); p.box(16, 24, 8, 8, plain('D8D8D2', 0.1)); p.box(24, 24, 8, 8, plain('4A4E57', 0.15));
  p.save(A + 'textures/entity/city/time_bomb.png');
}
if (process.argv[2]) { const o = new Pic(64 * 5, 64 * 2); made.forEach((s, n) => { for (let j = 0; j < 64; j++) for (let i = 0; i < 64; i++) o.p[(j + 64 * (n / 5 | 0)) * o.w + i + 64 * (n % 5)] = s.p.p[j * 64 + i] || 0x777788FF; }); o.save(process.argv[2]); }
// ---------------------------------------------------------------- the two maps, 32 x 32
for (const whole of [true, false]) {
  const p = new Pic(32, 32), out = (i, j) => whole ? i < 3 || i > 28 || j < 5 || j > 27 : i < 5 || j < 6 || j > 26 || i > 22 + [0, 2, 1, 3, 1, 4, 2, 0, 1, 3, 2][j % 11] || i + j > 44;
  const G = (i, j) => (i % 8 < 1 || j % 7 < 1);
  for (let j = 0; j < 32; j++) for (let i = 0; i < 32; i++) { if (out(i, j)) continue;
    const fold = whole && (i === 11 || i === 20);
    p.dot(i, j, G(i, j) ? shade('A8946A', 1) : shade((i * 7 + j * 3) % 11 < 3 ? '9DB98A' : 'E4D5AC', (fold ? 0.8 : 1) * (0.96 + rnd() * 0.08))); }
  if (whole) { for (let k = -3; k <= 3; k++) for (const s of [k, -k]) { p.dot(22 + k, 12 + s, hex('C8281F')); p.dot(23 + k, 12 + s, hex('9A1C15')); } [[6, 24], [8, 23], [10, 22], [12, 21], [13, 19], [15, 18], [17, 17], [19, 16]].forEach(([x, y]) => p.dot(x, y, hex('C8281F'))); }
  else [[8, 22], [10, 21], [12, 19], [14, 18], [16, 16], [18, 15]].forEach(([x, y]) => p.dot(x, y, hex('C8281F')));
  const q = p.p.slice(); for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) if (!(q[y * 32 + x] & 255) && [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([a, d]) => x + a >= 0 && x + a < 32 && y + d >= 0 && y + d < 32 && q[(y + d) * 32 + x + a] & 255)) p.dot(x, y, 0x3A2C1CFF);
  const id = whole ? 'base_map' : 'torn_base_map'; p.save(A + `textures/item/${id}.png`); json(A + `models/item/${id}.json`, {parent: 'minecraft:item/generated', textures: {layer0: 'projecthero:item/' + id}});
}
