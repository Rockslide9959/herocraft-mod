// v0.17.7 space travel, phase 1: every asset of the new blocks and items, reproducibly.
//   textures (blocks, items, the Space Helmet's armour layer), block/item models, blockstates, loot tables, tags, recipes,
//   the dimension / dimension type / biome JSONs, the vacuum damage type, and the English lang keys (merged key by key).
// node scratchpad/space_v0177_assets.js
'use strict';
const fs = require('fs');
const path = require('path');
const PNG = require('./pnglib.js');

const RES = path.join(__dirname, '..', 'src', 'main', 'resources');
const A = path.join(RES, 'assets', 'projecthero');
const D = path.join(RES, 'data', 'projecthero');
const MC = path.join(RES, 'data', 'minecraft');
const mk = p => fs.mkdirSync(path.dirname(p), { recursive: true });
const json = (p, o) => { mk(p); fs.writeFileSync(p, JSON.stringify(o, null, 2) + '\n'); };

// ------------------------------------------------------------------ texture helpers
let seed = 1;
function rng(s) { let x = s >>> 0 || 1; return () => { x ^= x << 13; x >>>= 0; x ^= x >>> 17; x ^= x << 5; x >>>= 0; return x / 4294967296; }; }
function hash(x, y, s) { let h = (x * 374761393 + y * 668265263 + s * 1442695041) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }
function vnoise(x, y, period, s) {
  const x0 = Math.floor(x), y0 = Math.floor(y), fx = x - x0, fy = y - y0;
  const sx = fx * fx * (3 - 2 * fx), sy = fy * fy * (3 - 2 * fy);
  const m = v => ((v % period) + period) % period;
  const a = hash(m(x0), m(y0), s), b = hash(m(x0 + 1), m(y0), s), c = hash(m(x0), m(y0 + 1), s), d = hash(m(x0 + 1), m(y0 + 1), s);
  return (a + (b - a) * sx) * (1 - sy) + (c + (d - c) * sx) * sy;
}
// tileable fbm on a 16x16 tile
function fbm(x, y, s, oct = 3, base = 4) { let sum = 0, amp = 0.5, n = 0, f = base; for (let o = 0; o < oct; o++) { sum += amp * vnoise(x / 16 * f, y / 16 * f, f, s + o * 7); n += amp; amp *= 0.5; f *= 2; } return sum / n; }
const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16), 255];
const lerpC = (a, b, t) => [0, 1, 2].map(i => Math.round(a[i] + (b[i] - a[i]) * t)).concat([255]);
function ramp(cols, t) { t = Math.max(0, Math.min(0.9999, t)); const f = t * (cols.length - 1), i = Math.floor(f); return lerpC(hex(cols[i]), hex(cols[i + 1]), f - i); }
function img(W = 16, H = 16) { return { W, H, px: Buffer.alloc(W * H * 4) }; }
function set(im, x, y, c) { if (x < 0 || y < 0 || x >= im.W || y >= im.H || !c) return; const i = (y * im.W + x) * 4; im.px[i] = c[0]; im.px[i + 1] = c[1]; im.px[i + 2] = c[2]; im.px[i + 3] = c[3] === undefined ? 255 : c[3]; }
function get(im, x, y) { const i = (y * im.W + x) * 4; return [im.px[i], im.px[i + 1], im.px[i + 2], im.px[i + 3]]; }
function save(im, rel) { const p = path.join(A, 'textures', rel + '.png'); mk(p); PNG.write(p, im.W, im.H, im.px); }
function shade(c, k) { return [Math.max(0, Math.min(255, Math.round(c[0] * k))), Math.max(0, Math.min(255, Math.round(c[1] * k))), Math.max(0, Math.min(255, Math.round(c[2] * k))), c[3]]; }

// a noisy stone-like tile from a palette (dark -> light)
function stone(cols, s, opts = {}) {
  const im = img();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    let t = fbm(x, y, s, 3, opts.base || 4) * 0.75 + hash(x, y, s + 99) * 0.25;
    if (opts.strata) t = t * 0.6 + 0.4 * (0.5 + 0.5 * Math.sin((y + fbm(x, y, s + 5) * 3) * 1.4));
    set(im, x, y, ramp(cols, t));
  }
  if (opts.pits) for (let i = 0; i < opts.pits; i++) { const x = Math.floor(hash(i, 3, s) * 16), y = Math.floor(hash(i, 4, s) * 16); set(im, x, y, hex(cols[0])); if (hash(i, 5, s) > 0.5) set(im, (x + 1) % 16, y, shade(hex(cols[1]), 0.95)); set(im, x, (y + 15) % 16, hex(cols[cols.length - 1])); }
  if (opts.cracks) for (let i = 0; i < opts.cracks; i++) { let x = Math.floor(hash(i, 8, s) * 16), y = Math.floor(hash(i, 9, s) * 16); for (let k = 0; k < 5; k++) { set(im, x, y, hex(cols[0])); x = (x + (hash(i, k, s) > 0.5 ? 1 : 0) + 16) % 16; y = (y + 1) % 16; } }
  return im;
}
// polished: smooth centre, bevelled border
function polished(cols, s) {
  const im = img();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    let t = 0.55 + (fbm(x, y, s, 2, 2) - 0.5) * 0.25;
    if (x === 0 || y === 0) t = 0.9; else if (x === 15 || y === 15) t = 0.12; else if (x === 1 || y === 1) t = 0.72; else if (x === 14 || y === 14) t = 0.32;
    set(im, x, y, ramp(cols, t));
  }
  return im;
}
// bricks: stone-brick layout, mortar lines
function bricks(cols, s) {
  const im = img();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const row = Math.floor(y / 4), off = row % 2 ? 4 : 0, bx = (x + off) % 8, by = y % 4;
    let t = 0.45 + (fbm(x, y, s, 2) - 0.5) * 0.4 + hash(x, y, s) * 0.08;
    if (by === 3 || bx === 7) t = 0.05; else if (by === 0 || bx === 0) t += 0.22; else if (by === 2) t -= 0.08;
    set(im, x, y, ramp(cols, t));
  }
  return im;
}
// scatter ore blobs over a base tile
function ore(base, oreCols, s, blobs = 5, size = 2) {
  const im = { W: 16, H: 16, px: Buffer.from(base.px) };
  for (let i = 0; i < blobs; i++) {
    const cx = 2 + Math.floor(hash(i, 1, s) * 12), cy = 2 + Math.floor(hash(i, 2, s) * 12);
    const n = size + Math.floor(hash(i, 3, s) * 2);
    const cells = [[0, 0], [1, 0], [0, 1], [-1, 0], [0, -1], [1, 1], [-1, 1], [1, -1]].slice(0, n + 1);
    cells.forEach(([dx, dy], k) => set(im, cx + dx, cy + dy, hex(oreCols[k === 0 ? oreCols.length - 1 : (k % (oreCols.length - 1))])));
    set(im, cx + 1, cy + 1, shade(hex(oreCols[0]), 0.7));
  }
  return im;
}

// ------------------------------------------------------------------ block textures
const MOON = ['#4a4b4f', '#606166', '#75767b', '#8a8b8f', '#9fa0a3'];
const REGO = ['#7f7f7b', '#97978f', '#aaa9a2', '#bdbcb5', '#d0cfc8'];
const MARS = ['#5c2414', '#7a321c', '#954126', '#ad5332', '#c26a43'];
const SAND = ['#8e3b1d', '#a94a25', '#bd5a2f', '#cf6d3c', '#de8551'];
const ROID = ['#26221f', '#332e2a', '#423b36', '#524942', '#655a51'];
const tex = {};
tex.regolith = stone(REGO, 11, { pits: 7, base: 8 });
tex.moon_rock = stone(MOON, 12, { cracks: 3 });
tex.polished_moon_rock = polished(MOON, 13);
tex.moon_rock_bricks = bricks(MOON, 14);
tex.helium3_ore = ore(tex.moon_rock, ['#2b7f93', '#5fd2e8', '#9ff0ff', '#e6fdff'], 15, 5, 3);
tex.martian_sand = stone(SAND, 21, { base: 8 });
tex.martian_rock = stone(MARS, 22, { strata: true });
tex.polished_martian_rock = polished(MARS, 23);
tex.martian_rock_bricks = bricks(MARS, 24);
tex.martian_iron_ore = ore(tex.martian_rock, ['#3a3d45', '#5a5f6a', '#8d93a0', '#c9ced8'], 25, 5, 3);
tex.ares_crystal_ore = ore(tex.martian_rock, ['#6a0810', '#c0141f', '#ff3b3b', '#ffb0a6'], 26, 4, 4);
// cryo ice: pale blue with cracks and a diagonal glint
{
  const im = stone(['#86c4e6', '#9fd4f0', '#b6e2f7', '#cdeefc', '#e4f8ff'], 31, { base: 2 });
  for (let i = 0; i < 4; i++) { let x = Math.floor(hash(i, 1, 31) * 16), y = Math.floor(hash(i, 2, 31) * 16); for (let k = 0; k < 6; k++) { set(im, x, y, hex('#f4fdff')); x = (x + 1) % 16; y = (y + (hash(i, k, 32) > 0.4 ? 1 : 0)) % 16; } }
  for (let k = 0; k < 4; k++) set(im, 3 + k, 11 - k, hex('#ffffff'));
  tex.cryo_ice = im;
}
// frozen methane: white-lilac with bubbles
{
  const im = stone(['#9aa9d8', '#b2bfe8', '#c6d1f2', '#d8e1fa', '#ecf1ff'], 41, { base: 4 });
  for (let i = 0; i < 9; i++) { const x = Math.floor(hash(i, 1, 41) * 15), y = Math.floor(hash(i, 2, 41) * 15); set(im, x, y, hex('#ffffff')); set(im, x + 1, y + 1, hex('#8894c4')); }
  tex.frozen_methane = im;
}
tex.asteroid_rock = stone(ROID, 51, { pits: 9 });
tex.meteoric_iron_ore = ore(tex.asteroid_rock, ['#5d636e', '#9aa0ab', '#c9ced6', '#f0f2f5'], 52, 5, 3);
{
  const im = ore(tex.asteroid_rock, ['#b8860b', '#ffd24a', '#fff3a0', '#ffffff'], 53, 3, 2);
  for (let i = 0; i < 10; i++) set(im, Math.floor(hash(i, 7, 54) * 16), Math.floor(hash(i, 8, 54) * 16), hex(i % 3 ? '#ffe680' : '#ffffff'));
  tex.stardust_ore = im;
}
for (const [k, im] of Object.entries(tex)) save(im, 'block/' + k);

// ------------------------------------------------------------------ item textures (pixel art)
function art(rows, pal) { const im = img(); rows.forEach((r, y) => [...r].forEach((ch, x) => { if (ch !== '.') set(im, x, y, hex(pal[ch])); })); return im; }
const items = {};
items.helium3_crystal = art([
  '................', '.........w......', '........wcd.....', '.......wccd.....', '......wccdd.....', '.....wccddk.....', '....wcccdk......',
  '....wccdk..w....', '...wccdk..wcd...', '...wcdk..wccd...', '..wcdk...wcdk...', '..wcd....cdk....', '..kdk...kdk.....', '...k............', '................', '................'],
  { w: '#e6fdff', c: '#5fd2e8', d: '#2b9bb3', k: '#174f5c' });
items.helium3_canister = art([
  '................', '......kkkk......', '.....kssssk.....', '......kddk......', '....kkkkkkkk....', '...kwsssssssk...', '...kwsssssddk...',
  '...kcccccccck...', '...kwcwccccck...', '...kcccccccck...', '...kwsssssddk...', '...kwsssssddk...', '...kwsssssddk...', '....kkkkkkkk....', '................', '................'],
  { k: '#2a2e35', s: '#b9c0c9', d: '#7d848e', w: '#eef2f6', c: '#5fd2e8' });
items.raw_martian_iron = art([
  '................', '................', '.....kkkk.......', '....kossok......', '...kossrrok.....', '...kosrrrrokk...', '..kossrrgrrrok..',
  '..kosrrgggrrok..', '..korrrggrrrok..', '...korrrrrrok...', '...kkorrrrokk...', '.....kkookk.....', '.......kk.......', '................', '................', '................'],
  { k: '#3a160c', o: '#c26a43', s: '#e09068', r: '#954126', g: '#6e7380' });
const ingot = (hi, mid, lo, dk) => art([
  '................', '................', '................', '................', '.....hhhhhhh....', '....hmmmmmmmh...', '...hmmmmmmmmlk..',
  '..hmmmmmmmmlkk..', '.hhhhhhhhhlkk...', '.hmmmmmmmmlk....', '.hmmmmmmmmlk....', '.kllllllllk.....', '..kkkkkkkk......', '................', '................', '................'],
  { h: hi, m: mid, l: lo, k: dk });
items.martian_iron_ingot = ingot('#f0c2b0', '#c48a78', '#8e5a4c', '#4a2a22');
items.meteoric_iron_ingot = ingot('#e8ecf2', '#a5abb6', '#6c727d', '#30343b');
{
  const im = ingot('#fff6c8', '#9b7cf0', '#4e5fd8', '#1c1a4a');
  // the iridescent sweep across the face and a sparkle
  for (let x = 1; x < 11; x++) { const y = 9 + (x % 2); const c = get(im, x, y); if (c[3]) set(im, x, y, lerpC(hex('#7fd8ff'), hex('#ffcf5a'), x / 10)); }
  set(im, 4, 5, hex('#ffffff')); set(im, 12, 3, hex('#ffffff')); set(im, 13, 2, hex('#fff3a0')); set(im, 11, 2, hex('#fff3a0'));
  items.star_alloy_ingot = im;
}
items.ares_crystal = art([
  '................', '................', '.......kk.......', '......kwrk......', '.....kwrrrk.....', '....kwrrrdrk....', '...kwwrrrddrk...',
  '...krrrrrdddk...', '...krrrrdddmk...', '....krrdddmk....', '.....krddmk.....', '......kdmk......', '.......kk.......', '................', '................', '................'],
  { k: '#3a0306', w: '#ffb0a6', r: '#ff3b3b', d: '#c0141f', m: '#6a0810' });
items.raw_meteoric_iron = art([
  '................', '................', '......kkkk......', '....kkddddk.....', '...kdddsdddk....', '...kddsdddsdk...', '..kdddddsdddk...',
  '..kdsdddddddk...', '..kdddddsddk....', '...kdsddddk.....', '...kkdddkk......', '.....kkk........', '................', '................', '................', '................'],
  { k: '#151311', d: '#4a423c', s: '#c9ced6' });
items.stardust = art([
  '................', '.......w........', '......wyw.......', '.......w....w...', '...w.......wyw..', '..wyw.......w...', '...w..y.........',
  '.......yw.......', '.....yyyyw......', '....yyggyyw.....', '...ygyyygyy.....', '..ggyggyyggy....', '..gggggggggg....', '................', '................', '................'],
  { w: '#ffffff', y: '#ffe680', g: '#d4a017' });
items.space_helmet = art([
  '................', '.....wwwwww.....', '...wwgggggaww...', '..wggggggggaaw..', '..wgggggggggaw..', '.wgggggggggggaw.', '.wgggggggggggaw.',
  '.wgggggggggggaw.', '.wwgggggggggaww.', '..wwgggggggaww..', '..ssswwwwwwsss..', '.sdddddddddddds.', '.sooddddddddoos.', '..ssssssssssss..', '................', '................'],
  { w: '#e8f4ff', g: '#7fb8e0', a: '#4a86b8', s: '#9aa3ad', d: '#d5dbe2', o: '#ff8a2a' });
// glass glints on the dome
set(items.space_helmet, 4, 3, hex('#ffffff')); set(items.space_helmet, 5, 4, hex('#ffffff')); set(items.space_helmet, 4, 5, hex('#cfe9ff'));
items.oxygen_tank = art([
  '.......kk.......', '......kssk......', '.......kk.......', '.....kkkkkk.....', '....kwwwwwbk....', '....kwbbbbbk....', '....kwbbbbdk....',
  '....kwwwwwwk....', '....kycyyyyk....', '....kwwwwwwk....', '....kwbbbbdk....', '....kwbbbbdk....', '....kwbbbbdk....', '....kwbbbbdk....', '.....kkkkkk.....', '................'],
  { k: '#1f2a36', s: '#b9c0c9', w: '#f4f8fb', b: '#3d8fe0', d: '#2a64a8', y: '#ffd24a', c: '#ff5555' });
for (const [k, im] of Object.entries(items)) save(im, 'item/' + k);

// the Space Helmet's armour layer (64x32): the head box's six faces at (0,0) -- a white frame and neck ring, the glass left clear
// (armour layers are cut out, so clear pixels show the face) with a few glints.
{
  const im = img(64, 32);
  const face = (ox, oy, front) => {
    for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) {
      const edge = x === 0 || x === 7 || y === 0;
      if (y >= 6) set(im, ox + x, oy + y, hex(y === 6 ? '#d5dbe2' : '#9aa3ad')); // the neck ring
      else if (edge) set(im, ox + x, oy + y, hex('#e8f4ff'));
    }
    if (front) { set(im, ox + 2, oy + 1, hex('#ffffff')); set(im, ox + 3, oy + 2, hex('#ffffff')); set(im, ox + 2, oy + 3, hex('#cfe9ff')); set(im, ox + 6, oy + 5, hex('#ff8a2a')); }
  };
  // top (8,0) and bottom (16,0) -- the top a ring of frame, the bottom the collar
  for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) {
    if (x === 0 || x === 7 || y === 0 || y === 7 || x === 3 || x === 4) set(im, 8 + x, y, hex('#e8f4ff'));
    set(im, 16 + x, y, hex('#9aa3ad'));
  }
  face(0, 8, false); face(8, 8, true); face(16, 8, false); face(24, 8, false);
  const p = path.join(A, 'textures', 'models', 'armor', 'space_helmet_layer_1.png'); mk(p); PNG.write(p, 64, 32, im.px);
}

// ------------------------------------------------------------------ models, blockstates, loot
const NS = 'projecthero';
const cubes = ['regolith', 'moon_rock', 'polished_moon_rock', 'moon_rock_bricks', 'helium3_ore', 'martian_sand', 'martian_rock',
  'polished_martian_rock', 'martian_rock_bricks', 'martian_iron_ore', 'ares_crystal_ore', 'cryo_ice', 'frozen_methane', 'asteroid_rock',
  'meteoric_iron_ore', 'stardust_ore'];
const sets = [ // [slab id, stairs id, texture block]
  ['moon_rock_slab', 'moon_rock_stairs', 'moon_rock'], ['polished_moon_rock_slab', 'polished_moon_rock_stairs', 'polished_moon_rock'],
  ['moon_rock_brick_slab', 'moon_rock_brick_stairs', 'moon_rock_bricks'], ['martian_rock_slab', 'martian_rock_stairs', 'martian_rock'],
  ['polished_martian_rock_slab', 'polished_martian_rock_stairs', 'polished_martian_rock'],
  ['martian_rock_brick_slab', 'martian_rock_brick_stairs', 'martian_rock_bricks']];
const bm = n => path.join(A, 'models', 'block', n + '.json');
const im_ = n => path.join(A, 'models', 'item', n + '.json');
const bs = n => path.join(A, 'blockstates', n + '.json');
const loot = n => path.join(D, 'loot_table', 'blocks', n + '.json');
const selfLoot = id => ({ type: 'minecraft:block', pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: `${NS}:${id}` }], conditions: [{ condition: 'minecraft:survives_explosion' }] }], random_sequence: `${NS}:blocks/${id}` });
const silk = { condition: 'minecraft:match_tool', predicate: { predicates: { 'minecraft:enchantments': [{ enchantments: 'minecraft:silk_touch', levels: { min: 1 } }] } } };
const oreLoot = (id, drop, min, max) => ({
  type: 'minecraft:block', random_sequence: `${NS}:blocks/${id}`,
  pools: [{ rolls: 1, entries: [{ type: 'minecraft:alternatives', children: [
    { type: 'minecraft:item', name: `${NS}:${id}`, conditions: [silk] },
    { type: 'minecraft:item', name: `${NS}:${drop}`, functions: [
      ...(min !== 1 || max !== 1 ? [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } }] : []),
      { function: 'minecraft:apply_bonus', enchantment: 'minecraft:fortune', formula: 'minecraft:ore_drops' },
      { function: 'minecraft:explosion_decay' }] }] }] }]
});
const ORES = { helium3_ore: ['helium3_crystal', 1, 2], martian_iron_ore: ['raw_martian_iron', 1, 1], ares_crystal_ore: ['ares_crystal', 1, 1],
  meteoric_iron_ore: ['raw_meteoric_iron', 1, 1], stardust_ore: ['stardust', 2, 4] };
for (const c of cubes) {
  json(bm(c), { parent: 'minecraft:block/cube_all', textures: { all: `${NS}:block/${c}` } });
  json(bs(c), { variants: { '': { model: `${NS}:block/${c}` } } });
  json(im_(c), { parent: `${NS}:block/${c}` });
  json(loot(c), ORES[c] ? oreLoot(c, ...ORES[c]) : selfLoot(c));
}
for (const [slab, stairs, t] of sets) {
  const T = `${NS}:block/${t}`;
  json(bm(slab), { parent: 'minecraft:block/slab', textures: { bottom: T, top: T, side: T } });
  json(bm(slab + '_top'), { parent: 'minecraft:block/slab_top', textures: { bottom: T, top: T, side: T } });
  json(bs(slab), { variants: { 'type=bottom': { model: `${NS}:block/${slab}` }, 'type=top': { model: `${NS}:block/${slab}_top` }, 'type=double': { model: `${NS}:block/${t}` } } });
  json(im_(slab), { parent: `${NS}:block/${slab}` });
  json(loot(slab), { type: 'minecraft:block', random_sequence: `${NS}:blocks/${slab}`, pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: `${NS}:${slab}`, functions: [
    { function: 'minecraft:set_count', count: 2, add: false, conditions: [{ condition: 'minecraft:block_state_property', block: `${NS}:${slab}`, properties: { type: 'double' } }] },
    { function: 'minecraft:explosion_decay' }] }] }] });
  for (const [suf, parent] of [['', 'stairs'], ['_inner', 'inner_stairs'], ['_outer', 'outer_stairs']])
    json(bm(stairs + suf), { parent: 'minecraft:block/' + parent, textures: { bottom: T, top: T, side: T } });
  json(im_(stairs), { parent: `${NS}:block/${stairs}` });
  json(loot(stairs), selfLoot(stairs));
  // the vanilla stairs blockstate: facing x half x shape
  const variants = {};
  const baseY = { east: 0, south: 90, west: 180, north: 270 };
  for (const facing of ['east', 'south', 'west', 'north']) for (const half of ['bottom', 'top']) for (const shape of ['straight', 'inner_left', 'inner_right', 'outer_left', 'outer_right']) {
    let y = baseY[facing];
    const model = `${NS}:block/${stairs}` + (shape.startsWith('inner') ? '_inner' : shape.startsWith('outer') ? '_outer' : '');
    if (half === 'bottom' && shape.endsWith('left')) y -= 90;
    if (half === 'top' && shape.endsWith('right')) y += 90;
    y = ((y % 360) + 360) % 360;
    const v = { model };
    if (half === 'top') v.x = 180;
    if (y) v.y = y;
    if (half === 'top' || y) v.uvlock = true;
    variants[`facing=${facing},half=${half},shape=${shape}`] = v;
  }
  json(bs(stairs), { variants });
}
for (const it of Object.keys(items)) json(im_(it), { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/${it}` } });

// ------------------------------------------------------------------ tags (our own, referenced once from the vanilla ones)
const allBlocks = [...cubes, ...sets.flatMap(s => [s[0], s[1]])];
const pick = allBlocks.filter(b => b !== 'regolith' && b !== 'martian_sand');
json(path.join(D, 'tags', 'block', 'space_mineable_pickaxe.json'), { replace: false, values: pick.map(b => `${NS}:${b}`) });
json(path.join(D, 'tags', 'block', 'space_mineable_shovel.json'), { replace: false, values: [`${NS}:regolith`, `${NS}:martian_sand`] });
json(path.join(D, 'tags', 'block', 'space_needs_stone_tool.json'), { replace: false, values: [`${NS}:asteroid_rock`] });
json(path.join(D, 'tags', 'block', 'space_needs_iron_tool.json'), { replace: false, values: [`${NS}:helium3_ore`, `${NS}:martian_iron_ore`] });
json(path.join(D, 'tags', 'block', 'space_needs_diamond_tool.json'), { replace: false, values: [`${NS}:ares_crystal_ore`, `${NS}:meteoric_iron_ore`, `${NS}:stardust_ore`] });
function addRef(rel, value) {
  const p = path.join(MC, 'tags', rel);
  let o = fs.existsSync(p) ? JSON.parse(fs.readFileSync(p, 'utf8')) : { replace: false, values: [] };
  if (!o.values.includes(value)) o.values.push(value);
  const eol = fs.existsSync(p) && fs.readFileSync(p, 'utf8').includes('\r\n') ? '\r\n' : '\n';
  mk(p); fs.writeFileSync(p, JSON.stringify(o, null, 2).replace(/\n/g, eol) + eol);
}
addRef('block/mineable/pickaxe.json', `#${NS}:space_mineable_pickaxe`);
addRef('block/mineable/shovel.json', `#${NS}:space_mineable_shovel`);
addRef('block/needs_stone_tool.json', `#${NS}:space_needs_stone_tool`);
addRef('block/needs_iron_tool.json', `#${NS}:space_needs_iron_tool`);
addRef('block/needs_diamond_tool.json', `#${NS}:space_needs_diamond_tool`);
addRef('item/head_armor.json', `${NS}:space_helmet`);
addRef('damage_type/bypasses_armor.json', `${NS}:vacuum`);

// ------------------------------------------------------------------ recipes
const R = n => path.join(D, 'recipe', n + '.json');
const I = id => ({ item: id.includes(':') ? id : `${NS}:${id}` });
const res = (id, count = 1) => ({ id: id.includes(':') ? id : `${NS}:${id}`, count });
const shaped = (name, pattern, key, out, count = 1, cat = 'misc') => json(R(name), { type: 'minecraft:crafting_shaped', category: cat, pattern, key: Object.fromEntries(Object.entries(key).map(([k, v]) => [k, I(v)])), result: res(out, count) });
const shapeless = (name, ings, out, count = 1) => json(R(name), { type: 'minecraft:crafting_shapeless', category: 'misc', ingredients: ings.map(I), result: res(out, count) });
const cook = (name, input, out, xp, blast = true) => {
  json(R(name + '_from_smelting'), { type: 'minecraft:smelting', category: 'misc', ingredient: I(input), result: res(out), experience: xp, cookingtime: 200 });
  if (blast) json(R(name + '_from_blasting'), { type: 'minecraft:blasting', category: 'misc', ingredient: I(input), result: res(out), experience: xp, cookingtime: 100 });
};
const cut = (name, input, out, count = 1) => json(R(name + '_stonecutting'), { type: 'minecraft:stonecutting', ingredient: I(input), result: res(out, count) });
cook('martian_iron_ingot', 'raw_martian_iron', 'martian_iron_ingot', 0.8);
cook('martian_iron_ingot_from_ore', 'martian_iron_ore', 'martian_iron_ingot', 0.8);
cook('meteoric_iron_ingot', 'raw_meteoric_iron', 'meteoric_iron_ingot', 1.2);
cook('meteoric_iron_ingot_from_ore', 'meteoric_iron_ore', 'meteoric_iron_ingot', 1.2);
cook('helium3_crystal_from_ore', 'helium3_ore', 'helium3_crystal', 0.9);
cook('stardust_from_ore', 'stardust_ore', 'stardust', 1.0);
cook('ares_crystal_from_ore', 'ares_crystal_ore', 'ares_crystal', 1.0);
cook('glass_from_regolith', 'regolith', 'minecraft:glass', 0.1, false);
cook('glass_from_martian_sand', 'martian_sand', 'minecraft:glass', 0.1, false);
shaped('helium3_canister', [' I ', 'HGH', ' I '], { I: 'minecraft:iron_ingot', G: 'minecraft:glass', H: 'helium3_crystal' }, 'helium3_canister');
shapeless('star_alloy_ingot', ['meteoric_iron_ingot', 'meteoric_iron_ingot', 'stardust', 'stardust', 'martian_iron_ingot'], 'star_alloy_ingot');
shaped('space_helmet', ['IGI', 'G G'], { I: 'minecraft:iron_ingot', G: 'minecraft:glass' }, 'space_helmet', 1, 'equipment');
shaped('oxygen_tank', [' C ', 'IBI', 'III'], { C: 'minecraft:copper_ingot', I: 'minecraft:iron_ingot', B: 'minecraft:bucket' }, 'oxygen_tank', 1, 'equipment');
shapeless('oxygen_tank_refill_cryo_ice', ['oxygen_tank', 'cryo_ice'], 'oxygen_tank');
shapeless('oxygen_tank_refill_frozen_methane', ['oxygen_tank', 'frozen_methane'], 'oxygen_tank');
shapeless('oxygen_tank_refill_helium3', ['oxygen_tank', 'helium3_canister'], 'oxygen_tank');
for (const [rock, pol, brk] of [['moon_rock', 'polished_moon_rock', 'moon_rock_bricks'], ['martian_rock', 'polished_martian_rock', 'martian_rock_bricks']]) {
  shaped(pol, ['##', '##'], { '#': rock }, pol, 4, 'building');
  shaped(brk, ['##', '##'], { '#': pol }, brk, 4, 'building');
  cut(pol, rock, pol); cut(brk, rock, brk); cut(brk + '_from_polished', pol, brk);
}
for (const [slab, stairs, t] of sets) {
  shaped(slab, ['###'], { '#': t }, slab, 6, 'building');
  shaped(stairs, ['#  ', '## ', '###'], { '#': t }, stairs, 4, 'building');
  cut(slab, t, slab, 2); cut(stairs, t, stairs);
}

// ------------------------------------------------------------------ dimensions, dimension types, biomes, damage type
const dimType = (o) => Object.assign({ ultrawarm: false, natural: false, piglin_safe: false, respawn_anchor_works: false, bed_works: false, has_raids: false,
  has_ceiling: false, coordinate_scale: 1, infiniburn: '#minecraft:infiniburn_overworld', monster_spawn_light_level: 0, monster_spawn_block_light_limit: 0 }, o);
json(path.join(D, 'dimension_type', 'space.json'), dimType({ has_skylight: false, ambient_light: 0.6, min_y: 0, height: 1024, logical_height: 1024, effects: `${NS}:space` }));
json(path.join(D, 'dimension_type', 'moon.json'), dimType({ has_skylight: true, ambient_light: 0.08, min_y: -64, height: 384, logical_height: 384, effects: `${NS}:moon` }));
json(path.join(D, 'dimension_type', 'mars.json'), dimType({ has_skylight: true, ambient_light: 0.05, min_y: -256, height: 576, logical_height: 576, effects: `${NS}:mars` }));
json(path.join(D, 'dimension_type', 'icy_moon.json'), dimType({ has_skylight: true, ambient_light: 0.1, min_y: -64, height: 384, logical_height: 384, effects: `${NS}:icy_moon` }));
json(path.join(D, 'dimension', 'space.json'), { type: `${NS}:space`, generator: { type: `${NS}:space`, biome_source: { type: 'minecraft:fixed', biome: `${NS}:space` } } });
// phase 2: the planets use projecthero:planet biome sources (variant -> biome); scratchpad/space_phase2_v0177_assets.js writes them
for (const p of ['moon', 'mars', 'icy_moon'])
  if (!fs.existsSync(path.join(D, 'dimension', p + '.json')))
    json(path.join(D, 'dimension', p + '.json'), { type: `${NS}:${p}`, generator: { type: `${NS}:planet`, planet: p, biome_source: { type: 'minecraft:fixed', biome: `${NS}:${p}` } } });
const biome = (sky, fog, temp) => ({ carvers: {}, downfall: 0.0, effects: { fog_color: fog, sky_color: sky, water_color: 4159204, water_fog_color: 329011 },
  features: [[], [], [], [], [], [], [], [], [], [], []], has_precipitation: false, spawn_costs: {},
  spawners: { ambient: [], axolotls: [], creature: [], misc: [], monster: [], underground_water_creature: [], water_ambient: [], water_creature: [] }, temperature: temp });
json(path.join(D, 'worldgen', 'biome', 'space.json'), biome(0, 0, 0.0));
json(path.join(D, 'worldgen', 'biome', 'moon.json'), biome(0, 0, 0.0));
json(path.join(D, 'worldgen', 'biome', 'mars.json'), biome(0xD7A878, 0xC89A6A, 0.0));
json(path.join(D, 'worldgen', 'biome', 'icy_moon.json'), biome(0, 0x0A0F18, -0.7));
json(path.join(D, 'damage_type', 'vacuum.json'), { message_id: `${NS}.vacuum`, scaling: 'never', exhaustion: 0.0, effects: 'freezing' });

// ------------------------------------------------------------------ lang (merged key by key into en_us.json)
const names = {
  regolith: 'Regolith', moon_rock: 'Moon Rock', polished_moon_rock: 'Polished Moon Rock', moon_rock_bricks: 'Moon Rock Bricks',
  moon_rock_slab: 'Moon Rock Slab', moon_rock_stairs: 'Moon Rock Stairs', polished_moon_rock_slab: 'Polished Moon Rock Slab',
  polished_moon_rock_stairs: 'Polished Moon Rock Stairs', moon_rock_brick_slab: 'Moon Rock Brick Slab', moon_rock_brick_stairs: 'Moon Rock Brick Stairs',
  helium3_ore: 'Helium-3 Ore', martian_sand: 'Martian Sand', martian_rock: 'Martian Rock', polished_martian_rock: 'Polished Martian Rock',
  martian_rock_bricks: 'Martian Rock Bricks', martian_rock_slab: 'Martian Rock Slab', martian_rock_stairs: 'Martian Rock Stairs',
  polished_martian_rock_slab: 'Polished Martian Rock Slab', polished_martian_rock_stairs: 'Polished Martian Rock Stairs',
  martian_rock_brick_slab: 'Martian Rock Brick Slab', martian_rock_brick_stairs: 'Martian Rock Brick Stairs', martian_iron_ore: 'Martian Iron Ore',
  ares_crystal_ore: 'Ares Crystal Ore', cryo_ice: 'Cryo Ice', frozen_methane: 'Frozen Methane', asteroid_rock: 'Asteroid Rock',
  meteoric_iron_ore: 'Meteoric Iron Ore', stardust_ore: 'Stardust Ore',
};
const L = {};
for (const [k, v] of Object.entries(names)) L[`block.${NS}.${k}`] = v;
Object.assign(L, {
  'item.projecthero.helium3_crystal': 'Helium-3 Crystal',
  'item.projecthero.helium3_crystal.desc': 'Mined from the Moon\'s dark maria. Two, with iron and glass, make a Helium-3 Canister.',
  'item.projecthero.helium3_canister': 'Helium-3 Canister',
  'item.projecthero.helium3_canister.desc': 'Arc reactor fuel. Right-click in an Iron Man suit to refill a quarter of its energy. Also refills an Oxygen Tank.',
  'item.projecthero.helium3_canister.no_suit': 'Wear an Iron Man suit to fuel its reactor.',
  'item.projecthero.helium3_canister.full': 'The suit\'s reactor is already full.',
  'item.projecthero.helium3_canister.used': 'Helium-3 burned: suit energy %s%%',
  'item.projecthero.raw_martian_iron': 'Raw Martian Iron',
  'item.projecthero.raw_martian_iron.desc': 'Smelt it into a Martian Iron Ingot.',
  'item.projecthero.martian_iron_ingot': 'Martian Iron Ingot',
  'item.projecthero.martian_iron_ingot.desc': 'A tough red alloy for suits and tools. Part of Star Alloy.',
  'item.projecthero.ares_crystal': 'Ares Crystal',
  'item.projecthero.ares_crystal.desc': 'A warm red power gem from deep under Mars.',
  'item.projecthero.raw_meteoric_iron': 'Raw Meteoric Iron',
  'item.projecthero.raw_meteoric_iron.desc': 'Smelt it into a Meteoric Iron Ingot.',
  'item.projecthero.meteoric_iron_ingot': 'Meteoric Iron Ingot',
  'item.projecthero.meteoric_iron_ingot.desc': 'Iron from the asteroid belt. Part of Star Alloy.',
  'item.projecthero.stardust': 'Stardust',
  'item.projecthero.stardust.desc': 'Glittering dust from the asteroid belt. Part of Star Alloy.',
  'item.projecthero.star_alloy_ingot': 'Star Alloy Ingot',
  'item.projecthero.star_alloy_ingot.desc': 'The strongest metal in the mod, made from Meteoric Iron, Stardust and Martian Iron.',
  'item.projecthero.space_helmet': 'Space Helmet',
  'item.projecthero.space_helmet.desc': 'A sealed glass dome. Wear it with an Oxygen Tank in your inventory to breathe in space.',
  'item.projecthero.oxygen_tank': 'Oxygen Tank',
  'item.projecthero.oxygen_tank.charge': 'Air: %s',
  'item.projecthero.oxygen_tank.desc': 'Feeds a Space Helmet from anywhere in your inventory. Without a helmet, right-click for a breath. Craft with Cryo Ice, Frozen Methane or Helium-3 to refill.',
  'itemGroup.projecthero.space': 'Project Hero: Space',
  'death.attack.projecthero.vacuum': '%1$s ran out of air in the void',
  'death.attack.projecthero.vacuum.player': '%1$s ran out of air in the void while fighting %2$s',
  'projecthero.space.body.moon': 'Moon', 'projecthero.space.body.mars': 'Mars', 'projecthero.space.body.giant': 'Ringed Giant',
  'projecthero.space.body.icy_moon': 'Icy Moon', 'projecthero.space.body.earth': 'Earth',
  'projecthero.space.storm': 'The giant\'s storm throws you back. You can\'t fly into it.',
  'hud.projecthero.space.oxygen': 'O2',
  'hud.projecthero.space.sealed': 'Sealed',
  'hud.projecthero.space.tank': 'Tank %s',
  'hud.projecthero.space.suit': 'Suit %s',
  'hud.projecthero.space.altitude': 'Alt %s',
  'hud.projecthero.space.nearest': '%s %s',
  'hud.projecthero.space.no_air': 'No air!',
});
const langPath = path.join(A, 'lang', 'en_us.json');
{
  let s = fs.readFileSync(langPath, 'utf8');
  const eol = s.includes('\r\n') ? '\r\n' : '\n';
  const have = JSON.parse(s);
  const add = Object.entries(L).filter(([k]) => !(k in have));
  if (add.length) {
    const body = add.map(([k, v]) => '  ' + JSON.stringify(k) + ': ' + JSON.stringify(v)).join(',' + eol);
    s = s.replace(/\s*\}\s*$/, ',' + eol + body + eol + '}' + eol);
    JSON.parse(s);
    fs.writeFileSync(langPath, s);
  }
  // update changed values of keys this script owns
  let s2 = fs.readFileSync(langPath, 'utf8'); const cur = JSON.parse(s2); let changed = 0;
  for (const [k, v] of Object.entries(L)) if (cur[k] !== v) { s2 = s2.replace(JSON.stringify(k) + ': ' + JSON.stringify(cur[k]), JSON.stringify(k) + ': ' + JSON.stringify(v)); changed++; }
  if (changed) { JSON.parse(s2); fs.writeFileSync(langPath, s2); }
  console.log('lang: +' + add.length + ' keys, ' + changed + ' updated');
}
// guide / extra lang keys live in space_v0177_lang.json next to this script (merged the same way)
{
  const extraPath = path.join(__dirname, 'space_v0177_lang.json');
  if (fs.existsSync(extraPath)) {
    const extra = JSON.parse(fs.readFileSync(extraPath, 'utf8'));
    let s = fs.readFileSync(langPath, 'utf8');
    const eol = s.includes('\r\n') ? '\r\n' : '\n';
    const have = JSON.parse(s);
    const add = Object.entries(extra).filter(([k]) => !(k in have));
    if (add.length) {
      s = s.replace(/\s*\}\s*$/, ',' + eol + add.map(([k, v]) => '  ' + JSON.stringify(k) + ': ' + JSON.stringify(v)).join(',' + eol) + eol + '}' + eol);
      JSON.parse(s); fs.writeFileSync(langPath, s);
    }
    let s2 = fs.readFileSync(langPath, 'utf8'); const cur = JSON.parse(s2); let ch = 0;
    for (const [k, v] of Object.entries(extra)) if (cur[k] !== v) { s2 = s2.replace(JSON.stringify(k) + ': ' + JSON.stringify(cur[k]), JSON.stringify(k) + ': ' + JSON.stringify(v)); ch++; }
    if (ch) { JSON.parse(s2); fs.writeFileSync(langPath, s2); }
    console.log('extra lang: +' + add.length + ', ' + ch + ' updated');
  }
}
console.log('space assets written:', Object.keys(tex).length, 'block textures,', Object.keys(items).length, 'item textures');
