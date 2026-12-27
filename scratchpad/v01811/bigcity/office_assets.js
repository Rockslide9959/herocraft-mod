// City v2 part 4: textures, models, blockstates, loot, recipes of the City Table and the Crime Board. node scratchpad/v01811/bigcity/office_assets.js
const fs = require('fs'), zlib = require('zlib');
const A = 'src/main/resources/assets/projecthero/', D = 'src/main/resources/data/projecthero/';
const json = (f, o) => { fs.mkdirSync(f.replace(/\/[^/]*$/, ''), {recursive: true}); fs.writeFileSync(f, JSON.stringify(o, null, 2) + '\n'); };
let seed = 7; const rnd = () => (seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff;
function png(w, h, px) {
  const crcT = [...Array(256)].map((_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ c >>> 1 : c >>> 1; return c >>> 0; });
  const crc = b => { let c = 0xffffffff; for (const x of b) c = crcT[(c ^ x) & 255] ^ c >>> 8; return (c ^ 0xffffffff) >>> 0; };
  const chunk = (t, d) => { const b = Buffer.concat([Buffer.from(t), d]), o = Buffer.alloc(b.length + 8); o.writeUInt32BE(d.length, 0); b.copy(o, 4); o.writeUInt32BE(crc(b), b.length + 4); return o; };
  const raw = Buffer.alloc(h * (w * 4 + 1));
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const c = px[y * w + x] >>> 0; raw.writeUInt32BE(c, y * (w * 4 + 1) + 1 + x * 4); }
  const hd = Buffer.alloc(13); hd.writeUInt32BE(w, 0); hd.writeUInt32BE(h, 4); hd[8] = 8; hd[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', hd), chunk('IDAT', zlib.deflateSync(raw, {level: 9})), chunk('IEND', Buffer.alloc(0))]);
}
class Pic {
  constructor(w, h) { this.w = w; this.h = h; this.p = new Array(w * h).fill(0); }
  dot(x, y, c) { x = Math.round(x); y = Math.round(y); if (x >= 0 && y >= 0 && x < this.w && y < this.h) this.p[y * this.w + x] = c; }
  box(x, y, w, h, c) { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) this.dot(x + i, y + j, typeof c === 'function' ? c(i, j) : c); }
  line(x0, y0, x1, y1, c, sag = 0) { const n = Math.ceil(Math.hypot(x1 - x0, y1 - y0) * 1.5); for (let i = 0; i <= n; i++) { const t = i / n; this.dot(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t + sag * 4 * t * (1 - t), c); } }
  ring(x, y, r, c) { for (let a = 0; a < 200; a++) this.dot(x + Math.cos(a / 31.8) * r, y + Math.sin(a / 31.8) * r, c); }
  save(f) { fs.mkdirSync(f.replace(/\/[^/]*$/, ''), {recursive: true}); fs.writeFileSync(f, png(this.w, this.h, this.p)); }
  cut(x, y, w, h) { const o = new Pic(w, h); for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) o.p[j * w + i] = this.p[(y + j) * this.w + x + i]; return o; }
}
const cork = () => [0xC8915BFF, 0xC38B55FF, 0xCD9862FF, 0xBC8450FF, 0xC8915BFF][rnd() * 5 | 0];
const WOOD = 0x3E2412FF, WOOD2 = 0x54331AFF, SH = 0x8F6238FF, PAPER = 0xF3EDDCFF, INK = 0x5B5348FF, RED = 0xC5352BFF, GREEN = 0x4B8F3EFF, TAN = 0xE6D7ACFF;
function note(b, x, y, w, h, c, pin = true) { b.box(x + 1, y + 1, w, h, SH); b.box(x, y, w, h, c); if (pin) { b.box(x + w / 2 - 1, y - 1, 2, 2, RED); } }
function lines(b, x, y, w, n, c = INK) { for (let i = 0; i < n; i++) b.box(x, y + i * 3, i === n - 1 ? w * 0.6 | 0 : w - (rnd() * 3 | 0), 1, c); }
// the whole board, 5 x 3 blocks, 32 pixels to a block
const b = new Pic(160, 96);
b.box(0, 0, 160, 96, (i, j) => (i + (j >> 2)) % 7 ? WOOD : WOOD2);
b.box(4, 4, 152, 88, cork);
note(b, 8, 8, 144, 9, PAPER, false); b.box(10, 11, 2, 2, RED); b.box(148, 11, 2, 2, RED);
const F = {C: ['111', '100', '100', '100', '111'], R: ['110', '101', '110', '101', '101'], I: ['1', '1', '1', '1', '1'], M: ['10001', '11011', '10101', '10001', '10001'], E: ['111', '100', '110', '100', '111'], B: ['110', '101', '110', '101', '110'], O: ['111', '101', '101', '101', '111'], A: ['111', '101', '111', '101', '101'], D: ['110', '101', '101', '101', '110'],
  W: ['10001', '10001', '10101', '11011', '10001'], N: ['101', '111', '111', '101', '101'], T: ['111', '010', '010', '010', '010']};
const text = (x, y, s, c) => { for (const ch of s) { if (ch === ' ') { x += 3; continue; } F[ch].forEach((r, j) => [...r].forEach((v, i) => v === '1' && b.dot(x + i, y + j, c))); x += F[ch][0].length + 1; } };
text(16, 10, 'CRIME BOARD', 0x6B2A20FF); lines(b, 110, 12, 34, 1);
[[8, 0x333333FF], [21, GREEN], [34, RED], [47, 0xA9691FFF]].forEach(([x, c]) => { note(b, x, 21, 11, 11, PAPER); b.box(x + 3, 23, 5, 5, c); b.box(x + 5, 24, 1, 3, PAPER); lines(b, x + 2, 30, 7, 1, 0x9A9284FF); });
note(b, 8, 36, 50, 24, PAPER); lines(b, 11, 39, 14, 1);
[7, 5, 9, 12, 5, 10, 7].forEach((h, i) => { b.box(11 + i * 6.5, 57 - h, 5, h, GREEN); if (i % 3 !== 1) b.box(11 + i * 6.5, 57 - h - 3, 5, 3, RED); });
[8, 25, 42].forEach((x, k) => { note(b, x, 64, 16, 25, TAN); b.box(x + 3, 66, 10, 2, 0x6B2A20FF); b.box(x + 4, 70, 8, 8, [0xD9A183FF, 0x9C6B4EFF, 0xE3B793FF][k]); b.box(x + 4, 70, 8, 2, [0x2B2B2BFF, 0x4A2F1DFF, 0x5A5A5AFF][k]); b.box(x + 5, 73, 2, 1, 0x1A1A1AFF); b.box(x + 9, 73, 2, 1, 0x1A1A1AFF); b.box(x + 6, 76, 4, 1, 0x7A4434FF); lines(b, x + 3, 80, 10, 2); b.box(x + 6, 86, 4, 2, 0x2FA84FFF); });
// the map
note(b, 62, 21, 58, 68, PAPER); b.box(64, 23, 54, 64, 0x5FA046FF);
for (let j = 0; j < 5; j++) for (let i = 0; i < 4; i++) for (let k = 0; k < 4; k++) { const c = [0xB9BCC0FF, 0x8C8F94FF, 0xD9D9D4FF, 0x9A5A3CFF, 0x5FA046FF, 0x6FB3C9FF, 0x77797DFF][rnd() * 7 | 0]; b.box(66 + i * 13 + (k & 1) * 6, 25 + j * 12 + (k >> 1) * 5, 5, 4, c); }
for (let i = 0; i < 5; i++) b.box(64 + i * 13, 23, 1, 64, 0x3A3C40FF); for (let j = 0; j < 6; j++) b.box(64, 23 + j * 12, 54, 1, 0x3A3C40FF);
b.box(104, 23, 5, 64, 0x3F76D0FF);
b.ring(88, 52, 6, RED); b.ring(88, 52, 5.4, RED); b.box(87, 51, 3, 3, RED);
note(b, 124, 21, 29, 38, 0xFBF08CFF); [0, 1, 2].forEach(i => { b.box(127, 27 + i * 10, 1, 7, i ? 0xF0A028FF : RED); lines(b, 130, 28 + i * 10, 20, 2, 0x5B5330FF); }); 
note(b, 124, 64, 29, 25, 0xDCCBF2FF); lines(b, 128, 69, 21, 5, 0x6A4FA0FF);
b.line(89, 52, 125, 33, RED, 5); b.box(124, 32, 2, 2, RED); b.line(50, 74, 80, 72, RED, 4); b.box(79, 71, 2, 2, RED);
for (let r = 0; r < 3; r++) for (let c = 0; c < 5; c++) b.cut(c * 32, (2 - r) * 32, 32, 32).save(A + `textures/block/crime_board/${c + r * 5}.png`);
const back = new Pic(16, 16); back.box(0, 0, 16, 16, (i, j) => j % 4 === 3 ? WOOD : WOOD2); back.save(A + 'textures/block/crime_board/back.png');
b.save(process.argv[2] || 'build/crime_board_whole.png');
// the item: the board, small
const it = new Pic(32, 32); it.box(0, 5, 32, 21, WOOD); it.box(1, 6, 30, 19, cork); it.box(2, 7, 28, 3, PAPER); it.box(3, 8, 9, 1, 0x6B2A20FF);
it.box(2, 11, 9, 5, PAPER); [2, 3, 1, 3].forEach((h, i) => it.box(3 + i * 2, 15 - h, 1, h, i % 2 ? RED : GREEN)); [2, 7].forEach(x => { it.box(x, 17, 4, 7, TAN); it.box(x + 1, 18, 2, 2, 0xD9A183FF); });
it.box(13, 11, 10, 13, 0x5FA046FF); for (let i = 0; i < 8; i++) it.box(14 + (i % 3) * 3, 12 + (i / 3 | 0) * 4, 2, 3, [0xB9BCC0FF, 0x9A5A3CFF, 0xD9D9D4FF][i % 3]); it.box(17, 17, 2, 2, RED);
it.box(25, 11, 5, 6, 0xFBF08CFF); it.box(25, 19, 5, 5, 0xDCCBF2FF); it.line(18, 17, 26, 13, RED); it.save(A + 'textures/item/crime_board.png');
json(A + 'models/item/crime_board.json', {parent: 'minecraft:item/generated', textures: {layer0: 'projecthero:item/crime_board'}});
const ROT = {north: 0, east: 90, south: 180, west: 270};
const states = (name, n) => { const v = {}; for (const f in ROT) for (let i = 0; i < n; i++) v[`facing=${f},part=${i}`] = {model: `projecthero:block/${name}/${i}`, ...(ROT[f] ? {y: ROT[f]} : {})}; json(A + `blockstates/${name}.json`, {variants: v}); };
states('crime_board', 15); states('city_table', 4);
for (let i = 0; i < 15; i++) { const side = {texture: '#back'}, c = i % 5, r = i / 5 | 0;
  json(A + `models/block/crime_board/${i}.json`, {parent: 'minecraft:block/block', textures: {front: `projecthero:block/crime_board/${i}`, back: 'projecthero:block/crime_board/back', particle: 'projecthero:block/crime_board/back'},
    elements: [{from: [0, 0, 14.5], to: [16, 16, 16], faces: {north: {texture: '#front', uv: [0, 0, 16, 16]}, south: {...side, cullface: 'south'}, ...(c === 0 ? {east: side} : {}), ...(c === 4 ? {west: side} : {}), ...(r === 0 ? {down: side} : {}), ...(r === 2 ? {up: side} : {})}}]}); }
// the table: a slab of dark oak on corner legs, on it streets and a small model of the City. gx to the right, gz away, in sixteenths over both blocks
seed = 11;
const T = {wood: 'minecraft:block/dark_oak_planks', leg: 'minecraft:block/dark_oak_log', street: 'minecraft:block/gray_concrete', walk: 'minecraft:block/smooth_stone', white: 'minecraft:block/white_concrete', glass: 'minecraft:block/light_blue_concrete', dark: 'minecraft:block/cyan_terracotta', brick: 'minecraft:block/bricks', sand: 'minecraft:block/smooth_sandstone', park: 'minecraft:block/green_concrete_powder', water: 'minecraft:block/blue_concrete_powder', leaf: 'minecraft:block/lime_concrete_powder', gold: 'minecraft:block/gold_block'};
const all = [];
const cube = (x0, y0, z0, x1, y1, z1, t, bottom) => all.push([x0, y0, z0, x1, y1, z1, t, bottom]);
const lots = []; for (let j = 0; j < 4; j++) for (let i = 0; i < 4; i++) lots.push([1.5 + i * 7.5 + (i > 1 ? 0.5 : 0), 1.5 + j * 7.5 + (j > 1 ? 0.5 : 0), i, j]);
for (const [x, z, i, j] of lots) {
  const mid = (i === 1 || i === 2) && (j === 1 || j === 2), k = j * 4 + i;
  if (k === 2) { cube(x, 13, z, x + 6, 13.3, z + 6, 'park'); cube(x + 1.5, 13.3, z + 1.5, x + 4, 13.4, z + 4, 'water'); [[0.5, 0.5], [4.6, 1], [4.4, 4.6], [0.7, 4.2]].forEach(([a, c]) => cube(x + a, 13.3, z + c, x + a + 1, 14.6, z + c + 1, 'leaf')); continue; }
  if (i === 3) { cube(x + 1, 13, z - 0.7, x + 5, 13.15, z + 6.7, 'water'); continue; }
  cube(x, 13, z, x + 6, 13.3, z + 6, 'walk');
  if (mid) { const h = 5 + rnd() * 5; const t = ['glass', 'dark', 'white', 'glass'][(i + j * 2) & 3]; cube(x + 0.8, 13.3, z + 0.8, x + 5.2, 13.3 + h * 0.6, z + 5.2, t); cube(x + 1.8, 13.3 + h * 0.6, z + 1.8, x + 4.2, 13.3 + h, z + 4.2, t); if (k === 5) cube(x + 2.7, 13.3 + h, z + 2.7, x + 3.3, 15 + h, z + 3.3, 'gold'); }
  else for (let q = 0; q < 4; q++) { if (rnd() < 0.12) { cube(x + 0.7 + (q & 1) * 3, 13.3, z + 0.7 + (q >> 1) * 3, x + 2 + (q & 1) * 3, 14.4, z + 2 + (q >> 1) * 3, 'leaf'); continue; } cube(x + 0.4 + (q & 1) * 2.8, 13.3, z + 0.4 + (q >> 1) * 2.8, x + 2.7 + (q & 1) * 2.8, 14 + rnd() * 2.4, z + 2.7 + (q >> 1) * 2.8, ['brick', 'sand', 'white', 'brick', 'dark'][rnd() * 5 | 0]); }
}
const r2 = v => Math.round(v * 100) / 100;
function faces(x0, y0, z0, x1, y1, z1, bottom) { // the texture at its real size, wherever the box stands
  const w = Math.min(16, x1 - x0), h = Math.min(16, y1 - y0), d = Math.min(16, z1 - z0), uv = (a, c) => [0, 0, r2(a), r2(c)];
  return {north: uv(w, h), south: uv(w, h), east: uv(d, h), west: uv(d, h), up: uv(w, d), ...(bottom ? {down: uv(w, d)} : {})};
}
const el = (e, t) => ({from: e.slice(0, 3).map(r2), to: e.slice(3, 6).map(r2), faces: Object.fromEntries(Object.entries(faces(...e.slice(0, 6), e[7])).map(([f, uv]) => [f, {uv, texture: '#' + e[6]}]))});
const parts = [];
for (let p = 0; p < 4; p++) {
  const col = p % 2, row = p >> 1, list = [];
  const add = (x0, y0, z0, x1, y1, z1, t, bottom) => list.push(el([16 - (x1 - col * 16), y0, z0 - row * 16, 16 - (x0 - col * 16), y1, z1 - row * 16, t, bottom]));
  const X = col * 16, Z = row * 16;
  add(X, 10, Z, X + 16, 12.5, Z + 16, 'wood', true);
  add(col ? X : 1, 12.5, row ? Z : 1, col ? 31 : 16, 13, row ? 31 : 16, 'street');
  add(col ? 27 : 2, 0, row ? 27 : 2, col ? 30 : 5, 10, row ? 30 : 5, 'leg');
  for (const e of all) if ((e[0] >= 16) === !!col && (e[2] >= 15.4) === !!row) add(...e);
  parts.push(list); 
  json(A + `models/block/city_table/${p}.json`, {parent: 'minecraft:block/block', ambientocclusion: false, textures: {...T, particle: T.wood}, elements: list});
}
// in the hand: all four, half the size
const small = []; for (let p = 0; p < 4; p++) for (const e of parts[p]) { const f = v => [r2((v[0] + (p % 2 ? 0 : 16)) / 2), r2(v[1] / 2), r2((v[2] + (p >> 1) * 16) / 2)]; small.push({from: f(e.from), to: f(e.to), faces: e.faces}); }
json(A + 'models/item/city_table.json', {parent: 'minecraft:block/block', textures: {...T, particle: T.wood}, elements: small, display: {gui: {rotation: [30, 225, 0], translation: [0, 1.5, 0], scale: [0.72, 0.72, 0.72]}}});
for (const n of ['city_table', 'crime_board']) json(D + `loot_table/blocks/${n}.json`, {type: 'minecraft:block', pools: [{rolls: 1, bonus_rolls: 0, entries: [{type: 'minecraft:item', name: 'projecthero:' + n}],
  conditions: [{condition: 'minecraft:survives_explosion'}, {condition: 'minecraft:block_state_property', block: 'projecthero:' + n, properties: {part: '0'}}]}], random_sequence: 'projecthero:blocks/' + n});
json(D + 'recipe/city_table.json', {type: 'minecraft:crafting_shaped', category: 'misc', pattern: ['GMG', 'PPP', 'F F'], key: {G: {item: 'minecraft:gold_ingot'}, M: {item: 'minecraft:map'}, P: {tag: 'minecraft:planks'}, F: {tag: 'minecraft:wooden_fences'}}, result: {id: 'projecthero:city_table', count: 1}});
json(D + 'recipe/crime_board.json', {type: 'minecraft:crafting_shaped', category: 'misc', pattern: ['PPP', 'ARS', 'PPP'], key: {P: {tag: 'minecraft:planks'}, A: {item: 'minecraft:paper'}, R: {item: 'minecraft:red_dye'}, S: {item: 'minecraft:string'}}, result: {id: 'projecthero:crime_board', count: 1}});
const axe = 'src/main/resources/data/minecraft/tags/block/mineable/axe.json'; let t = fs.readFileSync(axe, 'utf8'); for (const n of ['city_table', 'crime_board']) if (!t.includes(n)) t = t.replace('"projecthero:repair_bench"', `"projecthero:repair_bench",${t.includes('\r\n') ? '\r\n' : '\n'}    "projecthero:${n}"`); JSON.parse(t); fs.writeFileSync(axe, t);
