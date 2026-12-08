// v0.18.2 Mars update (surface): the blocks, Crimsonite, biomes, tags, loot, recipes and lang.
//   node scratchpad/mars_v0182_assets.js
'use strict';
const fs = require('fs');
const path = require('path');
const PNG = require('./pnglib.js');
const RES = path.join(__dirname, '..', 'src', 'main', 'resources');
const A = path.join(RES, 'assets', 'projecthero'), D = path.join(RES, 'data', 'projecthero'), MC = path.join(RES, 'data', 'minecraft');
const NS = 'projecthero', id = n => `${NS}:${n}`;
const mk = p => fs.mkdirSync(path.dirname(p), { recursive: true });
const json = (p, o) => { mk(p); fs.writeFileSync(p, JSON.stringify(o, null, 2) + '\n'); };

// ------------------------------------------------------------------ textures
function hash(x, y, s) { let h = (x * 374761393 + y * 668265263 + s * 1442695041) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }
function vnoise(x, y, per, s) {
  const x0 = Math.floor(x), y0 = Math.floor(y), fx = x - x0, fy = y - y0, sx = fx * fx * (3 - 2 * fx), sy = fy * fy * (3 - 2 * fy), m = v => ((v % per) + per) % per;
  const a = hash(m(x0), m(y0), s), b = hash(m(x0 + 1), m(y0), s), c = hash(m(x0), m(y0 + 1), s), d = hash(m(x0 + 1), m(y0 + 1), s);
  return (a + (b - a) * sx) * (1 - sy) + (c + (d - c) * sx) * sy;
}
function fbm(x, y, s, oct = 3, base = 4) { let sum = 0, amp = 0.5, n = 0, f = base; for (let o = 0; o < oct; o++) { sum += amp * vnoise(x / 16 * f, y / 16 * f, f, s + o * 7); n += amp; amp *= 0.5; f *= 2; } return sum / n; }
const hex = (h, a = 255) => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16), a];
function ramp(cols, t) { t = Math.max(0, Math.min(0.9999, t)); const f = t * (cols.length - 1), i = Math.floor(f), a = hex(cols[i]), b = hex(cols[i + 1]); return [0, 1, 2].map(k => Math.round(a[k] + (b[k] - a[k]) * (f - i))).concat([255]); }
const img = () => ({ px: Buffer.alloc(16 * 16 * 4) });
function set(im, x, y, c) { if (x < 0 || y < 0 || x > 15 || y > 15 || !c) return; im.px.set(c, (y * 16 + x) * 4); }
function paint(fn) { const im = img(); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) set(im, x, y, fn(x, y)); return im; }
function save(im, rel) { const p = path.join(A, 'textures', rel + '.png'); mk(p); PNG.write(p, 16, 16, im.px); }
function art(rows, pal, base) { const im = base || img(); rows.forEach((r, y) => [...r].forEach((ch, x) => { if (ch !== '.') set(im, x, y, hex(pal[ch])); })); return im; }

const CSAND = ['#7d2419', '#94301e', '#a63a24', '#b7472c', '#c95a38'];
const SCORCH = ['#241817', '#342321', '#46302c', '#5a3d37', '#735045'];
const CRY = ['#4d0614', '#8c0f22', '#c41f30', '#f04a48', '#ffa08a'];
const BRIGHT = ['#c0142a', '#e82c38', '#ff4c44', '#ff7458', '#ffc09a'];
const CRIM = ['#3a0a10', '#5e0f18', '#8f1a22', '#b92a2c', '#e0503a', '#ffb070'];
const facet = (cols, s) => paint((x, y) => {
  const pts = [[2, 3], [9, 1], [14, 6], [5, 9], [11, 11], [1, 14], [15, 15], [8, 15]]; let b = [99, 0], c = 99;
  for (let i = 0; i < pts.length; i++) for (const ox of [-16, 0, 16]) for (const oy of [-16, 0, 16]) {
    const d = Math.abs(x - pts[i][0] - ox) * 1.35 + Math.abs(y - pts[i][1] - oy) * 0.75; // long upright facets
    if (d < b[0]) { c = b[0]; b = [d, i]; } else if (d < c) c = d;
  }
  return ramp(cols, c - b[0] < 0.8 ? 0.95 : 0.15 + 0.5 * hash(b[1], 3, s) + 0.02 * (15 - y) * hash(b[1], 5, s));
});
const scorch = () => paint((x, y) => ramp(SCORCH, fbm(x, y, 71, 3, 4) * 0.85 + hash(x, y, 72) * 0.22 - 0.06));
save(paint((x, y) => ramp(CSAND, 0.5 + 0.16 * Math.sin((y + 1.8 * Math.sin(x * Math.PI / 8)) * Math.PI / 4) + (fbm(x, y, 61, 3, 4) - 0.5) * 0.45 + (hash(x, y, 62) - 0.5) * 0.25)), 'block/crimson_sand');
save(scorch(), 'block/scorched_rock');
save(facet(CRY, 51), 'block/canyon_crystal');
save(facet(BRIGHT, 52), 'block/bright_canyon_crystal');
save(art(['................', '.......w........', '......wc........', '......wcb..w....', '..w...wcb.wc....', '..wc..wcbdwcb...', '..wcb.wcbdwcb...', '...wcbwccbdcb...', '...wcbwccbdbd.w.', '.w.wccbwcbdbdwc.',
  '.wcdwcbwcbbddcb.', '.wcbdccccbbdcbd.', '..cbbccccbbbbd..', '..dbbbccbbbbd...', '...dddbbbddd....', '................'], { w: '#ffe2d0', c: '#ff7a66', b: '#d42a36', d: '#6e0b1c' }), 'block/canyon_crystal_cluster');
// crimsonite ore: blood-red metal veins with ember glints in scorched rock
save(art(['................', '..okk.......ok..', '.ohmmk.....ohmk.', '.omgmk....ohmmk.', '..kmk......kkk..', '......okk.......', '.....ohmmk......', '....ohgmmmk.....', '....omgmmdk..ok.', '.....kmmdk..ohmk',
  '......kkk...omdk', '..ok.........kk.', '.ohmk....okk....', '.omgmk..ohgmk...', '..kkk...okmdk...', '.........kkk....'], { o: '#b92a2c', h: '#e0503a', m: '#b92a2c', g: '#ffb070', d: '#8f1a22', k: '#2c0a0e' }, scorch()), 'block/crimsonite_ore');
save(paint((x, y) => { const e = Math.min(x, y, 15 - x, 15 - y); const top = y === 0 || x === 0; return ramp(CRIM, e === 0 ? (top ? 0.8 : 0.12) : e === 1 ? 0.35 : e === 2 ? (x === 2 || y === 2 ? 0.28 : 0.72)
  : 0.5 + ((x + y) % 8 === 0 ? 0.3 : (x + y) % 8 === 1 ? 0.14 : 0) + (hash(x, y, 81) - 0.5) * 0.1); }), 'block/crimsonite_block');
// claw marks gouged in the planet's rock
{
  const rock = PNG.read ? PNG.read(path.join(A, 'textures', 'block', 'martian_rock.png')) : null;
  const im = img();
  if (rock) im.px = Buffer.from(rock.px || rock.data || rock.rgba); else throw new Error('no png reader');
  for (let k = 0; k < 4; k++) for (let i = 0; i < 13; i++) {
    const x = 1 + k * 4 + Math.floor((12 - i) / 5), y = 1 + i + (k % 2);
    set(im, x, y, hex('#3b160e')); if (i > 1 && i < 10) set(im, x + 1, y, hex('#5b2417')); set(im, x - 1, y, hex('#d98a5c'));
  }
  save(im, 'block/clawed_martian_rock');
}
save(art(['................', '................', '......oooo......', '....oohhhmo.....', '...ohghhmmmoo...', '..ohhhmmmmdmmo..', '..ohhmmgmmmdmo..', '.ohhmmmmmdmmmdo.', '.ohmmgmmmmmmgdo.', '.ommmmmdmmghmdo.', '.oddmmmmmmmmddo.',
  '..oddmmddmmddo..', '...oodddddoo....', '.....ooooo......', '................', '................'], { o: '#2c070c', h: '#e0503a', g: '#ffb070', m: '#a8242a', d: '#5e0f18' }), 'item/raw_crimsonite');
save(art(['................', '................', '................', '................', '.......ooooooo..', '.....oohhhhhgmo.', '...oohhhhgggmmo.', '.oohhhhggmmmmdo.', 'ohhhgggmmmmmddo.', 'ommmmmmmmmdddo..', 'ommmmmmddddoo...',
  'oddmdddddoo.....', '.oddddooo.......', '..oooo..........', '................', '................'], { o: '#2c070c', h: '#f0704a', g: '#ffb886', m: '#b92a2c', d: '#6e131c' }), 'item/crimsonite_ingot');

// a boot print pressed into sand: dark inside, a lit lip on the far side
{
  const rows = ['................', '................', '................', '....kkk..kkkkk..', '..kkddddkdddddk.', '.kdddddddddddddk', '.kdkdkdkddkdkddk', '.kdddddddddddddk', '.kdkdkdkddkdkddk', '.kdddddddddddddk', '..kkdddkkdddddk.', '....hhh..hhhhh..', '................', '................', '................', '................'];
  const im = img(); rows.forEach((r, y) => [...r].forEach((ch, x) => { if (ch !== '.') set(im, x, y, hex({ k: '#5a160e', d: '#7a2216', h: '#dc7a50' }[ch], ch === 'h' ? 130 : ch === 'k' ? 190 : 150)); }));
  save(im, 'effect/sand_print');
}

// ------------------------------------------------------------------ models, states, loot
const bm = (n, o) => json(path.join(A, 'models', 'block', n + '.json'), o), im = (n, o) => json(path.join(A, 'models', 'item', n + '.json'), o), bs = (n, o) => json(path.join(A, 'blockstates', n + '.json'), o);
const tex = n => id('block/' + n);
const silk = { condition: 'minecraft:match_tool', predicate: { predicates: { 'minecraft:enchantments': [{ enchantments: 'minecraft:silk_touch', levels: { min: 1 } }] } } };
const loot = (n, pool) => json(path.join(D, 'loot_table', 'blocks', n + '.json'), { type: 'minecraft:block', random_sequence: id('blocks/' + n), pools: [pool] });
const self = n => loot(n, { rolls: 1, entries: [{ type: 'minecraft:item', name: id(n) }], conditions: [{ condition: 'minecraft:survives_explosion' }] });
for (const n of ['crimson_sand', 'scorched_rock', 'canyon_crystal', 'bright_canyon_crystal', 'crimsonite_ore', 'crimsonite_block', 'clawed_martian_rock']) {
  bm(n, { parent: 'minecraft:block/cube_all', textures: { all: tex(n) } });
  bs(n, { variants: { '': n === 'scorched_rock' ? [0, 90, 180, 270].map(y => (y ? { model: tex(n), y } : { model: tex(n) })) : { model: tex(n) } } });
  im(n, { parent: tex(n) });
  if (n !== 'crimsonite_ore') self(n);
}
loot('crimsonite_ore', { rolls: 1, entries: [{ type: 'minecraft:alternatives', children: [{ type: 'minecraft:item', name: id('crimsonite_ore'), conditions: [silk] },
  { type: 'minecraft:item', name: id('raw_crimsonite'), functions: [{ function: 'minecraft:apply_bonus', enchantment: 'minecraft:fortune', formula: 'minecraft:ore_drops' }, { function: 'minecraft:explosion_decay' }] }] }] });
{
  const n = 'canyon_crystal_cluster';
  bm(n, { parent: 'minecraft:block/cross', textures: { cross: tex(n) }, render_type: 'minecraft:cutout' });
  const rot = { up: {}, down: { x: 180 }, north: { x: 90 }, south: { x: 90, y: 180 }, east: { x: 90, y: 90 }, west: { x: 90, y: 270 } }, variants = {};
  for (const [f, r] of Object.entries(rot)) for (const w of ['false', 'true']) variants[`facing=${f},waterlogged=${w}`] = Object.assign({ model: tex(n) }, r);
  bs(n, { variants }); im(n, { parent: 'minecraft:item/generated', textures: { layer0: tex(n) } }); self(n);
}
for (const n of ['raw_crimsonite', 'crimsonite_ingot']) im(n, { parent: 'minecraft:item/generated', textures: { layer0: id('item/' + n) } });

// ------------------------------------------------------------------ recipes, tags
const recipe = (n, o) => json(path.join(D, 'recipe', n + '.json'), o);
for (const [from, suf] of [['raw_crimsonite', ''], ['crimsonite_ore', '_from_ore']]) for (const [type, t] of [['smelting', 200], ['blasting', 100]])
  recipe(`crimsonite_ingot${suf}_from_${type}`, { type: 'minecraft:' + type, category: 'misc', ingredient: { item: id(from) }, result: { id: id('crimsonite_ingot'), count: 1 }, experience: 1.5, cookingtime: t });
recipe('crimsonite_block', { type: 'minecraft:crafting_shaped', category: 'building', pattern: ['###', '###', '###'], key: { '#': { item: id('crimsonite_ingot') } }, result: { id: id('crimsonite_block'), count: 1 } });
recipe('crimsonite_ingot_from_block', { type: 'minecraft:crafting_shapeless', category: 'misc', ingredients: [{ item: id('crimsonite_block') }], result: { id: id('crimsonite_ingot'), count: 9 } });
recipe('glass_from_crimson_sand_from_smelting', { type: 'minecraft:smelting', category: 'blocks', ingredient: { item: id('crimson_sand') }, result: { id: 'minecraft:red_stained_glass', count: 1 }, experience: 0.1, cookingtime: 200 });
const tag = (rel, values) => json(path.join(D, 'tags', rel), { replace: false, values });
function addTo(p, value) {
  const old = fs.existsSync(p) ? fs.readFileSync(p, 'utf8') : null, o = old ? JSON.parse(old) : { replace: false, values: [] };
  if (o.values.includes(value)) return;
  o.values.push(value);
  const eol = old && old.includes('\r\n') ? '\r\n' : '\n';
  mk(p); fs.writeFileSync(p, JSON.stringify(o, null, 2).replace(/\n/g, eol) + eol);
}
tag('block/mars_mineable_pickaxe.json', ['scorched_rock', 'canyon_crystal', 'bright_canyon_crystal', 'canyon_crystal_cluster', 'crimsonite_ore', 'crimsonite_block', 'clawed_martian_rock'].map(id));
addTo(path.join(MC, 'tags', 'block', 'mineable', 'pickaxe.json'), '#' + id('mars_mineable_pickaxe'));
addTo(path.join(D, 'tags', 'block', 'space_mineable_shovel.json'), id('crimson_sand'));
for (const n of ['crimsonite_ore', 'crimsonite_block']) addTo(path.join(D, 'tags', 'block', 'space_needs_diamond_tool.json'), id(n));
tag('item/crimsonite_ingots.json', [id('crimsonite_ingot')]);

// ------------------------------------------------------------------ chests of the surface finds
const it = (name, weight, min = 1, max = min) => ({ type: 'minecraft:item', name, weight, functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } }] });
const chest = (n, pools) => json(path.join(D, 'loot_table', 'chests', 'space', n + '.json'), { type: 'minecraft:chest', pools: pools.map(([min, max, ...entries]) => ({ rolls: { type: 'minecraft:uniform', min, max }, entries })) });
chest('mars_cache', [[1, 1, it(id('raw_crimsonite'), 4, 1, 2), it(id('ares_crystal'), 4, 1, 3), it('minecraft:diamond', 3, 1, 2), it('minecraft:golden_apple', 1)],
  [3, 5, it(id('martian_iron_ingot'), 6, 2, 5), it('minecraft:gold_ingot', 4, 2, 5), it('minecraft:emerald', 3, 1, 4), it('minecraft:bone', 3, 2, 5), it('minecraft:chain', 2, 2, 5), it('minecraft:arrow', 3, 6, 14), it(id('canyon_crystal_cluster'), 2, 1, 3)]]);
chest('mars_probe', [[1, 1, it(id('oxygen_tank'), 5), it(id('helium3_canister'), 3), it(id('star_alloy_ingot'), 1)],
  [3, 5, it('minecraft:iron_ingot', 6, 2, 6), it('minecraft:redstone', 5, 3, 9), it('minecraft:copper_ingot', 5, 3, 9), it('minecraft:gold_nugget', 4, 4, 12), it('minecraft:quartz', 3, 2, 6), it('minecraft:compass', 2), it('minecraft:spyglass', 1), it('minecraft:lightning_rod', 2)]]);

// ------------------------------------------------------------------ biomes and the dimension
const biome = (fog, sky, effects) => ({ carvers: {}, downfall: 0.0, effects: Object.assign({ fog_color: fog, sky_color: sky, water_color: 4159204, water_fog_color: 329011 }, effects),
  features: [[], [], [], [], [], [], [], [], [], [], []], has_precipitation: false, spawn_costs: {},
  spawners: { ambient: [], axolotls: [], creature: [], misc: [], monster: [], underground_water_creature: [], water_ambient: [], water_creature: [] }, temperature: 0.0 });
json(path.join(D, 'worldgen', 'biome', 'mars_dunes.json'), biome(0xC0673F, 0xCF7A4E, {}));
json(path.join(D, 'worldgen', 'biome', 'mars_olympus.json'), biome(0x6A4A42, 0x7E5A4C, { ambient_sound: 'minecraft:ambient.basalt_deltas.loop' }));
json(path.join(D, 'worldgen', 'biome', 'mars_crystal.json'), biome(0xB05A58, 0xC77468, {}));
json(path.join(D, 'dimension', 'mars.json'), { type: id('mars'), generator: { type: id('planet'), planet: 'mars',
  biome_source: { type: id('planet'), biomes: Object.fromEntries(['mars', 'mars_canyon', 'mars_polar', 'mars_dunes', 'mars_olympus', 'mars_crystal'].map(v => [v, id(v)])) } } });

// ------------------------------------------------------------------ lang (key by key)
{
  const lp = path.join(A, 'lang', 'en_us.json'), L = JSON.parse(fs.readFileSync(path.join(__dirname, 'mars_v0182_lang.json'), 'utf8'));
  let s = fs.readFileSync(lp, 'utf8'); const eol = s.includes('\r\n') ? '\r\n' : '\n', have = JSON.parse(s), add = Object.entries(L).filter(([k]) => !(k in have));
  if (add.length) s = s.replace(/\s*\}\s*$/, () => ',' + eol + add.map(([k, v]) => '  ' + JSON.stringify(k) + ': ' + JSON.stringify(v)).join(',' + eol) + eol + '}' + eol);
  let ch = 0;
  for (const [k, v] of Object.entries(L)) if (k in have && have[k] !== v) { s = s.replace(JSON.stringify(k) + ': ' + JSON.stringify(have[k]), () => JSON.stringify(k) + ': ' + JSON.stringify(v)); ch++; }
  JSON.parse(s); fs.writeFileSync(lp, s);
  console.log('lang: added', add.length, 'changed', ch);
}
