// City v2 part 5: the Job Board, work tools, and the outfits of the City's own trades. node scratchpad/v01811/bigcity/job_assets.js [preview.png]
const fs = require('fs'), zlib = require('zlib');
const src = fs.readFileSync(__dirname + '/office_assets.js', 'utf8');
const head = src.slice(src.indexOf('const A ='), src.indexOf('const cork ='));
const {A, D, json, Pic, rnd} = new Function('fs', 'zlib', 'require', head + ';return {A, D, json, Pic, rnd};')(fs, zlib, require);
const hex = c => (typeof c === 'string' ? parseInt(c, 16) * 256 + 255 : c) >>> 0;
const shade = (c, k) => { c = hex(c); const f = s => Math.max(0, Math.min(255, Math.round((c >>> s & 255) * k))); return ((f(24) << 24 | f(16) << 16 | f(8) << 8 | (c & 255)) >>> 0); };
const cloth = c => (i, j) => shade(c, [1, 0.96, 1.04, 0.98][rnd() * 4 | 0]);

// ---------------------------------------------------------------- outfits (villager overlay, 64 x 64)
const O = {
  mayor: {coat: '23304F', trim: 'D9AE3C', shirt: 'F2F2EE', tie: 'A3212B', hat: 'top', hatC: '1B1B22', band: 'A3212B', sash: 'C9352F'},
  detective: {coat: '9A7A50', trim: '6E5434', shirt: 'EDE7DA', tie: '3B3B46', hat: 'brim', hatC: '7D6140', band: '3A2C1C', belt: '4A3520'},
  banker: {coat: '3B3F48', trim: '565C68', shirt: 'F4F4F2', tie: '2F7A4C', hat: 'bowler', hatC: '26282E', band: '2F7A4C', chain: 'E0B84A'},
  chef: {coat: 'F3F3EF', trim: 'D8D8D2', shirt: 'F3F3EF', tie: 'C4342E', hat: 'chef', hatC: 'FAFAF7', band: 'E2E2DC', buttons: '35353B', apron: 'E4E4DE'},
  mechanic: {coat: '3A5F94', trim: '2B476F', shirt: 'B9BEC6', hat: 'cap', hatC: '2B476F', band: 'C93A2D', overall: true, stain: '22262E', belt: '7B5530'},
  engineer: {coat: 'E8862A', trim: 'F4E04D', shirt: '5A6472', hat: 'hard', hatC: 'F3F3F0', band: 'D8D8D4', vest: true, belt: '3E3E44'},
  scientist: {coat: 'F5F7F8', trim: 'D5DCE0', shirt: '6FB3C9', tie: '2E5D74', hat: 'goggles', hatC: '2F3A42', band: '7FE0E8', pens: true},
  jeweller: {coat: '5B2F6B', trim: 'D9B24A', shirt: 'EFE3F4', tie: 'D9B24A', hat: 'loupe', hatC: '3E1F49', band: 'D9B24A', chain: '6FE3E0'},
  tailor: {coat: '7A2E45', trim: 'F0D9A8', shirt: 'F6EFE2', hat: 'beret', hatC: '7A2E45', band: '5C2033', tape: 'F2D544'},
  courier: {coat: '7B4A22', trim: 'E9C24A', shirt: 'E9DEC8', hat: 'cap', hatC: '7B4A22', band: 'E9C24A', bag: 'B98A4E'},
  paramedic: {coat: '2F8F5B', trim: 'E9F3EC', shirt: 'FFFFFF', hat: 'cap', hatC: 'F2F6F3', band: '2F8F5B', cross: 'F4F4F4', stripe: 'E6F25A'},
  dock_worker: {coat: '2C4A5E', trim: '1F3544', shirt: 'C9CDD0', hat: 'beanie', hatC: 'C2562C', band: '9C4320', overall: true, belt: '6B4B2B'},
  reporter: {coat: 'B8A98C', trim: '978869', shirt: 'F2EFE6', tie: '9B2F2A', hat: 'brim', hatC: '6B5F4A', band: 'E9E2CF', press: true, camera: '22242A'},
  shopkeeper: {coat: 'D9D2C0', trim: 'B9B09A', shirt: 'F0EBDD', hat: 'visor', hatC: '3C7A46', band: '2C5C34', apron: '3C7A46', tag: 'F5F0C8'},
};
function outfit(o) {
  const p = new Pic(64, 64), B = (x, y, w, h, c) => p.box(x, y, w, h, typeof c === 'string' ? cloth(c) : c);
  // the coat: sides, front, back; darker towards the hem
  p.box(0, 44, 28, 20, (i, j) => shade(o.coat, (j > 17 ? 0.84 : j > 12 ? 0.92 : 1) * (i === 5 || i === 14 || i === 19 ? 0.88 : 1) * [1, 0.97, 1.03][rnd() * 3 | 0]));
  B(6, 38, 16, 6, shade(o.coat, 1.05));
  B(16, 26, 28, 12, shade(o.coat, 0.95)); // the body under it
  B(22, 20, 16, 6, o.coat);
  for (const [x, y, w, h] of [[44, 26, 16, 8], [48, 22, 8, 4], [40, 42, 24, 4], [44, 38, 16, 4]]) p.box(x, y, w, h, (i, j) => shade(o.coat, (h === 8 && j > 6 ? 0.85 : 0.98) * [1, 0.97, 1.03][rnd() * 3 | 0]));
  B(44, 33, 16, 1, o.trim);
  p.box(0, 34, 16, 4, shade('2A2A2E', 1)); // shoes
  // the front, 8 wide from 6, 44
  const F = 6, T = 44;
  if (o.shirt) { B(F + 2, T, 4, 5, o.shirt); B(F + 3, T + 5, 2, 2, o.shirt); B(F + 1, T, 1, 5, shade(o.coat, 0.8)); B(F + 6, T, 1, 5, shade(o.coat, 0.8)); B(F + 2, T + 5, 1, 2, shade(o.coat, 0.8)); B(F + 5, T + 5, 1, 2, shade(o.coat, 0.8)); }
  if (o.tie) { B(F + 3, T, 2, 1, shade(o.tie, 0.8)); B(F + 3, T + 1, 2, 5, o.tie); p.dot(F + 3, T + 6, shade(o.tie, 0.85)); }
  B(F, T + 19, 8, 1, o.trim); B(0, T + 19, 28, 1, o.trim);
  if (!o.overall && !o.vest) { p.box(F + 4, T + 7, 1, 12, shade(o.coat, 0.72)); [8, 11, 14].forEach(y => p.dot(F + 3, T + y, hex(o.buttons || o.trim))); }
  if (o.buttons) [2, 5, 8, 11].forEach(y => { p.dot(F + 2, T + y, hex(o.buttons)); p.dot(F + 5, T + y, hex(o.buttons)); });
  if (o.sash) for (let i = 0; i < 8; i++) { p.box(F + i, T + 1 + i, 1, 2, hex(o.sash)); p.dot(F + i, T + 3 + i, hex(o.trim)); p.box(27 - i, T + 1 + i, 1, 2, hex(o.sash)); }
  if (o.overall) { B(F + 1, T, 1, 5, o.coat); B(F + 6, T, 1, 5, o.coat); p.box(F, T, 1, 4, hex(o.shirt)); p.box(F + 7, T, 1, 4, hex(o.shirt)); p.box(F + 2, T, 4, 4, hex(o.shirt)); B(F + 1, T + 4, 6, 4, shade(o.coat, 1.08)); p.dot(F + 1, T + 4, 0xE8C860FF); p.dot(F + 6, T + 4, 0xE8C860FF); p.box(F + 3, T + 5, 2, 2, shade(o.coat, 0.75)); for (const x of [0, 14]) p.box(x, T, 6, 5, hex(o.shirt)); for (const [x, y, w, h] of [[44, 26, 16, 8], [48, 22, 8, 4], [40, 42, 24, 4], [44, 38, 16, 4]]) B(x, y, w, h, o.shirt); }
  if (o.vest) { for (const x of [F, F + 7]) p.box(x, T, 1, 16, hex(o.trim)); p.box(0, T + 8, 28, 2, hex(o.trim)); p.box(0, T + 10, 28, 1, 0xDDE3E6FF); p.box(F + 3, T, 2, 16, shade(o.shirt, 1)); for (const [x, y, w, h] of [[44, 26, 16, 8], [48, 22, 8, 4], [40, 42, 24, 4], [44, 38, 16, 4]]) B(x, y, w, h, o.shirt); p.box(21, T + 1, 1, 7, hex(o.trim)); p.box(26, T + 1, 1, 7, hex(o.trim)); }
  if (o.apron) { B(F + 1, T + 3, 6, 13, o.apron); B(F, T + 8, 8, 1, shade(o.apron, 0.8)); p.box(F + 2, T + 11, 4, 1, shade(o.apron, 0.8)); B(0, T + 8, 28, 1, shade(o.apron, 0.8)); B(F + 1, T, 1, 3, o.apron); B(F + 6, T, 1, 3, o.apron); }
  if (o.belt) { p.box(0, T + 9, 28, 1, hex(o.belt)); p.dot(F + 3, T + 9, 0xE8D27AFF); p.dot(F + 4, T + 9, 0xE8D27AFF); p.box(1, T + 10, 3, 3, shade(o.belt, 0.9)); p.box(15, T + 10, 3, 3, shade(o.belt, 0.9)); }
  if (o.stain) [[1, 10], [5, 13], [2, 15], [6, 8]].forEach(([x, y]) => p.dot(F + x, T + y, hex(o.stain)));
  if (o.chain) { [[5, 9], [6, 10], [7, 9]].forEach(([x, y]) => p.dot(F + x, T + y, hex(o.chain))); p.dot(F + 6, T + 11, hex(o.chain)); }
  if (o.pens) { p.box(F, T + 6, 2, 2, shade(o.coat, 0.85)); p.dot(F, T + 5, 0xC43A32FF); p.dot(F + 1, T + 5, 0x2E5DB0FF); }
  if (o.tape) { p.box(F + 1, T, 1, 8, hex(o.tape)); p.box(F + 6, T, 1, 10, hex(o.tape)); [1, 3, 5, 7].forEach(y => { p.dot(F + 1, T + y, 0x3A3A3AFF); p.dot(F + 6, T + y, 0x3A3A3AFF); }); p.box(22, T, 4, 1, hex(o.tape)); }
  if (o.bag) { for (let i = 0; i < 8; i++) p.dot(F + 7 - i, T + 1 + i, shade(o.bag, 0.7)); p.box(0, T + 9, 6, 6, cloth(o.bag)); p.box(0, T + 9, 6, 2, shade(o.bag, 0.8)); p.dot(3, T + 11, 0xE8D27AFF); }
  if (o.cross) { p.box(22, T + 3, 4, 2, hex(o.cross)); p.box(23, T + 2, 2, 4, hex(o.cross)); p.box(F, T + 2, 3, 1, hex(o.cross)); p.box(F + 1, T + 1, 1, 3, hex(o.cross)); p.box(0, T + 9, 28, 1, hex(o.stripe)); p.box(0, T + 10, 28, 1, 0xDDE3E6FF); p.box(44, 30, 16, 1, hex(o.stripe)); }
  if (o.camera) { p.box(F + 2, T + 7, 4, 3, hex(o.camera)); p.box(F + 3, T + 8, 2, 1, 0x7FB6D8FF); p.dot(F + 5, T + 6, 0xC8C8C8FF); p.dot(F + 1, T + 5, hex(o.camera)); p.dot(F + 6, T + 5, hex(o.camera)); }
  if (o.tag) { p.box(F + 1, T + 4, 3, 2, hex(o.tag)); p.dot(F + 2, T + 5, 0x555555FF); }
  // the hat: 8 x 10 x 8 over the head, top at 40, 0; its sides from y 8
  const side = (y, h, c) => p.box(32, 8 + y, 32, h, cloth(c)), top = c => B(40, 0, 8, 8, c), H = o.hatC, N = o.band;
  const rim = (r, c) => { for (const x of [31, 48]) p.box(x, 48, 16, 16, (i, j) => { const q = Math.hypot(i - 7.5, j - 7.5); return q <= r ? shade(c, q > r - 1 ? 0.8 : 1) : 0; }); };
  if (o.hat === 'top') { top(H); side(0, 4, H); side(3, 1, N); rim(7, H); }
  if (o.hat === 'brim') { top(H); p.box(40, 3, 8, 2, shade(H, 0.8)); side(0, 3, H); side(2, 1, N); rim(7.6, H); if (o.press) { p.box(45, 8, 3, 2, 0xF6F2E4FF); p.dot(46, 9, 0xA02A22FF); } }
  if (o.hat === 'bowler') { top(shade(H, 1.1)); side(0, 3, H); side(2, 1, N); rim(6.4, H); }
  if (o.hat === 'chef') { p.box(40, 0, 8, 8, (i, j) => shade(H, (i + j) % 3 ? 1 : 0.92)); p.box(32, 8, 32, 3, (i, j) => shade(H, i % 3 === 0 ? 0.88 : 1)); side(3, 1, N); }
  if (o.hat === 'cap' || o.hat === 'hard') { top(H); side(0, 3, H); side(2, 1, o.hat === 'cap' ? N : shade(H, 0.85)); for (const x of [31, 48]) p.box(x + 4, 48, 8, 5, shade(H, 0.8)); if (o.hat === 'cap') p.box(43, 8, 2, 2, hex(N)); else p.box(43, 0, 2, 8, shade(H, 0.88)); if (o.cross) { p.box(43, 8, 2, 2, 0xD0342CFF); } }
  if (o.hat === 'visor') { side(1, 2, H); for (const x of [31, 48]) p.box(x + 4, 48, 8, 5, hex(H)); }
  if (o.hat === 'goggles') { side(2, 1, H); p.box(41, 9, 3, 3, hex(H)); p.box(44, 9, 3, 3, hex(H)); p.box(42, 10, 1, 1, hex(N)); p.box(45, 10, 1, 1, hex(N)); }
  if (o.hat === 'loupe') { side(1, 1, H); p.box(44, 12, 3, 3, hex(N)); p.dot(45, 13, 0xBFF6FFFF); p.dot(46, 11, hex(N)); }
  if (o.hat === 'beret') { top(H); side(0, 2, H); side(2, 1, N); p.dot(44, 4, shade(H, 0.7)); }
  if (o.hat === 'beanie') { p.box(40, 0, 8, 8, (i, j) => shade(H, i % 2 ? 1 : 0.9)); p.box(32, 8, 32, 3, (i, j) => shade(H, i % 2 ? 1 : 0.9)); side(3, 1, N); }
  return p;
}
const sheet = new Pic(7 * 30 + 4, 2 * 44 + 4); sheet.p.fill(0x6F8F6FFF);
Object.entries(O).forEach(([id, o], n) => {
  const p = outfit(o);
  for (const who of ['villager', 'zombie_villager']) { p.save(A + `textures/entity/${who}/profession/${id}.png`); fs.writeFileSync(A + `textures/entity/${who}/profession/${id}.png.mcmeta`, JSON.stringify({villager: {hat: 'full'}}, null, 2) + '\n'); }
  // front and back, for a look at them
  const X = 4 + n % 7 * 30, Y = 4 + (n / 7 | 0) * 44, put = (sx, sy, w, h, x, y) => { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) { const c = p.p[(sy + j) * 64 + sx + i]; if (c & 255) sheet.dot(X + x + i, Y + y + j, c); } };
  for (const [k, hx, bx] of [[0, 40, 6], [14, 56, 20]]) { sheet.box(X + 2 + k - 0, Y + 4, 8, 10, 0xBD8B72FF); put(hx, 8, 8, 10, 2 + k, 4); put(bx, 44, 8, 20, 2 + k, 14); }
  put(44, 42, 8, 4, 2, 19);
});
sheet.save(process.argv[2] || 'build/outfits.png');

// ---------------------------------------------------------------- the Job Board, 3 x 2 blocks at 32 pixels
const WOOD = 0x5A3D22FF, WOOD2 = 0x6E4B2AFF, FELT = ['2F6B4F', '2B6349', '33715A'], INK = 0x6A6458FF;
const b = new Pic(96, 64);
b.box(0, 0, 96, 64, (i, j) => (i + (j >> 2)) % 9 ? WOOD : WOOD2); b.box(0, 0, 96, 1, 0x8A6238FF); b.box(0, 63, 96, 1, 0x3C2814FF);
b.box(4, 4, 88, 56, () => hex(FELT[rnd() * 3 | 0]));
const F = {J: ['001', '001', '001', '101', '111'], O: ['111', '101', '101', '101', '111'], B: ['110', '101', '110', '101', '110'], S: ['111', '100', '111', '001', '111']};
b.box(30, 6, 36, 13, 0xF2C94AFF); b.box(30, 18, 36, 1, 0xB08A28FF);
let tx = 34; for (const c of 'JOBS') { F[c].forEach((r, j) => [...r].forEach((v, i) => v === '1' && b.box(tx + i * 2, 8 + j * 2, 2, 2, 0x3A2A12FF))); tx += 7; }
const cards = [[7, 22, '3F76D0'], [25, 23, 'D8452E'], [43, 22, 'E0A81E'], [61, 23, '9A6A3A'], [77, 22, '3FA86A'], [8, 42, '7A5AB0'], [27, 43, '4A4F58'], [46, 42, 'F3EDDC'], [66, 43, 'F3EDDC']];
cards.forEach(([x, y, c], n) => { const w = n > 6 ? 17 : n > 3 && n < 5 ? 13 : 14, h = 16; b.box(x + 1, y + 1, w, h, 0x1F4735FF); b.box(x, y, w, h, 0xF3EDDCFF); b.box(x, y, w, 4, hex(c)); for (let i = 0; i < 3; i++) b.box(x + 2, y + 6 + i * 3, w - 4 - (i === 2 ? 4 : 0), 1, INK); b.box(x + (w >> 1), y - 1, 2, 2, n % 2 ? 0xC5352BFF : 0xF2F2F2FF); });
b.box(50, 50, 8, 6, 0xD9A183FF); b.box(50, 50, 8, 2, 0x4A2F1DFF); b.box(70, 51, 5, 5, 0x41B35DFF); b.box(71, 52, 2, 2, 0xA8F0B8FF);
for (let r = 0; r < 2; r++) for (let c = 0; c < 3; c++) b.cut(c * 32, (1 - r) * 32, 32, 32).save(A + `textures/block/job_board/${c + r * 3}.png`);
const back = new Pic(16, 16); back.box(0, 0, 16, 16, (i, j) => j % 4 === 3 ? WOOD : WOOD2); back.save(A + 'textures/block/job_board/back.png');
const it = new Pic(32, 32); it.box(0, 5, 32, 22, WOOD); it.box(2, 7, 28, 18, () => hex(FELT[rnd() * 3 | 0])); it.box(9, 8, 14, 4, 0xF2C94AFF); it.box(11, 9, 10, 2, 0x3A2A12FF);
cards.slice(0, 6).forEach(([, , c], i) => { const x = 4 + i % 3 * 9, y = 13 + (i / 3 | 0) * 6; it.box(x, y, 6, 5, 0xF3EDDCFF); it.box(x, y, 6, 2, hex(c)); it.box(x + 1, y + 3, 4, 1, INK); });
it.save(A + 'textures/item/job_board.png');
json(A + 'models/item/job_board.json', {parent: 'minecraft:item/generated', textures: {layer0: 'projecthero:item/job_board'}});
const ROT = {north: 0, east: 90, south: 180, west: 270}, v = {};
for (const f in ROT) for (let i = 0; i < 6; i++) v[`facing=${f},part=${i}`] = {model: `projecthero:block/job_board/${i}`, ...(ROT[f] ? {y: ROT[f]} : {})};
json(A + 'blockstates/job_board.json', {variants: v});
for (let i = 0; i < 6; i++) { const side = {texture: '#back'}, c = i % 3, r = i / 3 | 0;
  json(A + `models/block/job_board/${i}.json`, {parent: 'minecraft:block/block', textures: {front: `projecthero:block/job_board/${i}`, back: 'projecthero:block/job_board/back', particle: 'projecthero:block/job_board/back'},
    elements: [{from: [0, 0, 14.5], to: [16, 16, 16], faces: {north: {texture: '#front', uv: [0, 0, 16, 16]}, south: {...side, cullface: 'south'}, ...(c === 0 ? {east: side} : {}), ...(c === 2 ? {west: side} : {}), ...(r === 0 ? {down: side} : {}), ...(r === 1 ? {up: side} : {})}}]}); }
json(D + 'loot_table/blocks/job_board.json', {type: 'minecraft:block', pools: [{rolls: 1, bonus_rolls: 0, entries: [{type: 'minecraft:item', name: 'projecthero:job_board'}], conditions: [{condition: 'minecraft:survives_explosion'}, {condition: 'minecraft:block_state_property', block: 'projecthero:job_board', properties: {part: '0'}}]}], random_sequence: 'projecthero:blocks/job_board'});
const shaped = (id, pattern, key) => json(D + `recipe/${id}.json`, {type: 'minecraft:crafting_shaped', category: 'misc', pattern, key, result: {id: 'projecthero:' + id, count: 1}});
const I = x => ({item: 'minecraft:' + x}), P = {tag: 'minecraft:planks'};
shaped('job_board', ['PPP', 'AGE', 'PPP'], {P, A: I('paper'), G: I('green_dye'), E: I('emerald')});
shaped('fire_extinguisher', [' T ', 'IWI', 'IRI'], {T: I('tripwire_hook'), I: I('iron_ingot'), W: I('water_bucket'), R: I('red_dye')});
shaped('builders_trowel', ['  I', ' I ', 'S  '], {I: I('iron_ingot'), S: I('stick')});
shaped('first_aid_kit', ['LRL', 'WHW', 'LLL'], {L: I('leather'), R: I('red_dye'), W: {tag: 'minecraft:wool'}, H: I('honey_bottle')});
shaped('magnifying_glass', [' G', 'S '], {G: I('glass_pane'), S: I('gold_ingot')});

// ---------------------------------------------------------------- the tools, 32 x 32
const outline = (p, c = 0x1C1A1EFF) => { const q = p.p.slice(); for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) if (!(q[y * 32 + x] & 255) && [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([a, d]) => x + a >= 0 && x + a < 32 && y + d >= 0 && y + d < 32 && q[(y + d) * 32 + x + a] & 255)) p.dot(x, y, c); };
const done = (p, id, held) => { outline(p); p.save(A + `textures/item/${id}.png`); json(A + `models/item/${id}.json`, {parent: held ? 'minecraft:item/handheld' : 'minecraft:item/generated', textures: {layer0: 'projecthero:item/' + id}}); };
{ const p = new Pic(32, 32); p.box(10, 11, 12, 18, (i, j) => shade('C8281F', i < 2 ? 1.3 : i > 9 ? 0.65 : i > 7 ? 0.82 : 1)); p.box(12, 9, 8, 2, hex('A81F18')); p.box(14, 5, 4, 4, hex('9BA1A8')); p.box(10, 3, 9, 2, hex('3A3D44')); p.box(9, 6, 6, 1, hex('3A3D44')); p.box(19, 5, 4, 2, hex('2A2C31')); p.box(23, 6, 2, 9, hex('2A2C31')); p.box(22, 15, 4, 5, hex('17181B')); p.box(12, 16, 8, 7, hex('F1EEE2')); p.box(15, 17, 2, 3, hex('E8862A')); p.box(14, 19, 4, 2, hex('D8452E')); p.box(13, 22, 6, 1, hex('8A857A')); p.box(10, 27, 12, 2, hex('8A1812')); done(p, 'fire_extinguisher'); }
{ const p = new Pic(32, 32); for (let i = 0; i < 13; i++) for (let j = 0; j <= Math.min(i, 9); j++) { const x = 27 - i + j, y = 4 + i * 0 + j + (i - j) * 0; p.dot(28 - i, 3 + j, shade('C9D0D6', j < 2 ? 1.15 : i - j < 2 ? 0.8 : 1)); } p.line(16, 14, 12, 18, hex('8B9299')); p.line(17, 15, 13, 19, hex('6F757B')); for (let i = 0; i < 9; i++) { p.box(3 + i, 26 - i, 3, 3, shade('9A5B2C', i % 3 ? 1 : 0.85)); } p.box(3, 27, 3, 2, hex('E0A81E')); done(p, 'builders_trowel', true); }
{ const p = new Pic(32, 32); p.box(3, 10, 26, 18, (i, j) => shade('F3F3F0', j > 15 ? 0.8 : i > 23 ? 0.88 : 1)); p.box(3, 17, 26, 1, hex('B9BDC0')); p.box(11, 6, 10, 2, hex('8E9499')); p.box(11, 6, 2, 4, hex('8E9499')); p.box(19, 6, 2, 4, hex('8E9499')); p.box(14, 12, 4, 13, hex('D0342C')); p.box(9, 16, 14, 5, hex('D0342C')); p.box(6, 16, 2, 3, hex('8E9499')); p.box(24, 16, 2, 3, hex('8E9499')); done(p, 'first_aid_kit'); }
{ const p = new Pic(32, 32); for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) { const q = Math.hypot(x - 19.5, y - 11.5); if (q <= 9.5) p.dot(x, y, q > 7 ? shade('D9A83A', x + y < 31 ? 1.15 : 0.8) : x + y < 26 && x + y > 22 ? 0xF4FDFFFF : 0xA9DDEBFF); } for (let i = 0; i < 9; i++) p.box(3 + i, 26 - i, 3, 3, shade('6B3F22', i % 2 ? 1.1 : 0.95)); done(p, 'magnifying_glass', true); }
{ const p = new Pic(32, 32); p.box(4, 9, 24, 19, (i, j) => shade('B98A4E', j < 5 ? 1.12 : i > 20 ? 0.82 : [1, 0.97, 1.03][rnd() * 3 | 0])); p.box(14, 9, 4, 19, hex('D8C08A')); p.box(4, 13, 24, 1, hex('8E6733')); p.box(6, 17, 7, 6, hex('F3EDDC')); p.box(7, 18, 5, 1, INK); p.box(7, 20, 4, 1, INK); p.box(21, 16, 5, 5, hex('C5352B')); p.box(22, 17, 3, 3, hex('F0B8A8')); done(p, 'parcel'); }
const axe = 'src/main/resources/data/minecraft/tags/block/mineable/axe.json'; let t = fs.readFileSync(axe, 'utf8'); if (!t.includes('job_board')) { t = t.replace('"projecthero:crime_board"', `"projecthero:crime_board",${t.includes('\r\n') ? '\r\n' : '\n'}    "projecthero:job_board"`); JSON.parse(t); fs.writeFileSync(axe, t); }
const items = new Pic(6 * 34, 66 + 34); items.p.fill(0x8B8B8BFF); b.p.forEach((c, i) => items.dot(i % 96, i / 96 | 0, c));
module.exports = {b};
b.save((process.argv[2] || 'build/outfits.png').replace('.png', '_board.png'));
