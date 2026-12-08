// v0.18.2 Moon update (surface): blocks, items, biomes, tags, loot, recipes, the Maw's structure JSONs, sounds and lang.
// The mob skins and their 3D parts come from moon_mobs_v2.js.
//   node scratchpad/moon_v0182_assets.js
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
function art(rows, pal) { const im = img(); rows.forEach((r, y) => [...r].forEach((ch, x) => { if (ch !== '.') set(im, x, y, hex(pal[ch])); })); return im; }

const POWDER = ['#b9b8b3', '#cbcac5', '#d8d7d2', '#e3e2de', '#f0efec'];
const SHADOW = ['#14161d', '#20232c', '#2e323d', '#3e4350', '#545a6b'];
const FROST = ['#7f9db8', '#9fbad0', '#bfd4e4', '#d8e7f1', '#f1f9fd'];
const BLUE = ['#123a86', '#1f5fc0', '#3d8fe8', '#7cc0ff', '#d3eeff'];
// soft wind ripples
save(paint((x, y) => ramp(POWDER, 0.5 + 0.2 * Math.sin((y + 2.2 * Math.sin(x * Math.PI / 8)) * Math.PI / 4) + (fbm(x, y, 5, 3, 4) - 0.5) * 0.5 + (hash(x, y, 9) - 0.5) * 0.2)), 'block/moon_powder');
// moon glass: clear smoky green, a bright frame, streaks of trapped bubbles
save(paint((x, y) => {
  const edge = x === 0 || y === 0 || x === 15 || y === 15;
  if (edge) return hex((x + y) % 5 === 0 ? '#e6f2e4' : '#a9c4b0', 215);
  if (x + y === 9 || x + y === 10 && x < 7) return hex('#f2fbf1', 170);
  if (x + y === 23 && x > 10) return hex('#d5ebdc', 150);
  if (hash(x, y, 21) > 0.95) return hex('#eefaf0', 190);
  const c = ramp(['#5f7f74', '#7f9f90', '#9cbcaa'], fbm(x, y, 22)); c[3] = 92; return c;
}), 'block/moon_glass');
save(art(['................', '................', '................', '................', '.......w........', '.......wg.......', '......wgd...w...', '..w...wgd..wg...', '..wg..wggd.wgd..',
  '..wgd.wggd.wgd..', '...wgdwgggdwgd..', '...wggwgggdggd..', '....wggggggdd...', '....dgggggdd....', '.....dddddd.....', '................'], { w: '#eefaf0', g: '#a4c8b2', d: '#5f8674' }), 'block/moon_glass_shards');
const stone = (cols, s, cracks) => { const im = paint((x, y) => ramp(cols, fbm(x, y, s, 3, 4) * 0.8 + hash(x, y, s + 99) * 0.2 - 0.02)); for (let i = 0; i < cracks; i++) { let x = Math.floor(hash(i, 8, s) * 16), y = Math.floor(hash(i, 9, s) * 16); for (let k = 0; k < 6; k++) { set(im, x, y, hex(cols[0])); set(im, x, (y + 1) % 16, hex(cols[4])); x = (x + 1) % 16; if (hash(i, k, s) > 0.5) y = (y + 1) % 16; } } return im; };
save(stone(SHADOW, 31, 3), 'block/shadow_rock');
save(paint((x, y) => ramp(SHADOW, x === 0 || y === 0 ? 0.95 : x === 15 || y === 15 ? 0.05 : x === 1 || y === 1 ? 0.72 : 0.5 + (fbm(x, y, 33, 2, 2) - 0.5) * 0.3)), 'block/polished_shadow_rock');
save(paint((x, y) => { const row = Math.floor(y / 4), bx = (x + (row % 2 ? 4 : 0)) % 8, by = y % 4; return ramp(SHADOW, by === 3 || bx === 7 ? 0 : 0.5 + (fbm(x, y, 34, 2) - 0.5) * 0.4 + (by === 0 || bx === 0 ? 0.3 : 0)); }), 'block/shadow_rock_bricks');
// frost: feathery crystals over blue-white
save(paint((x, y) => ramp(FROST, 0.35 + fbm(x, y, 41, 3, 4) * 0.6 + ((x * 3 + y * 5) % 11 === 0 ? 0.25 : 0) - ((x - y + 32) % 9 === 0 ? 0.18 : 0))), 'block/lunar_frost');
// blue moon crystal: angular facets with bright seams
save(paint((x, y) => {
  const pts = [[2, 3], [9, 1], [14, 6], [5, 9], [11, 11], [1, 14], [15, 15], [8, 15]]; let b = [99, 0], c = 99;
  for (let i = 0; i < pts.length; i++) for (const ox of [-16, 0, 16]) for (const oy of [-16, 0, 16]) { const d = Math.hypot(x - pts[i][0] - ox, y - pts[i][1] - oy); if (d < b[0]) { c = b[0]; b = [d, i]; } else if (d < c) c = d; }
  return ramp(BLUE, c - b[0] < 0.9 ? 0.98 : 0.18 + 0.5 * hash(b[1], 3, 51) + (b[0] < 1.6 ? 0.12 : 0));
}), 'block/blue_moon_crystal');
save(art(['................', '.......w........', '......wc........', '......wcb..w....', '..w...wcb.wc....', '..wc..wcbdwcb...', '..wcb.wcbdwcb...', '...wcbwccbdcb...', '...wcbwccbdbd.w.', '.w.wccbwcbdbdwc.',
  '.wcdwcbwcbbddcb.', '.wcbdccccbbdcbd.', '..cbbccccbbbbd..', '..dbbbccbbbbd...', '...dddbbbddd....', '................'], { w: '#eaf8ff', c: '#7cc0ff', b: '#2f78d8', d: '#123a86' }), 'block/blue_moon_crystal_cluster');

// items
save(art(['................', '.........w......', '........wcb.....', '.......wccb.....', '......wcccbd....', '......wccbbd....', '.....wcccbbd....', '.....wccbbd.....', '....wccbbbd.....', '....wcbbbd......', '....wcbbd.......',
  '.....cbbd.......', '.....dbd........', '......d.........', '................', '................'], { w: '#eaf8ff', c: '#7cc0ff', b: '#2f78d8', d: '#123a86' }), 'item/blue_moon_shard');
save(art(['................', '...........oo...', '.........oohho..', '........ohhmmo..', '.......ohhmmo...', '......ohhmmo....', '.....ohhmmo.....', '....ohhmmdo.....', '....ohmmmdo.....', '...ohmmmmdo.....', '...ohmmmddoo....', '..ossmmddspso...',
  '..osssssppspo...', '..ospsspspso....', '...ooooooo......', '................'], { o: '#2b2a2c', h: '#f4efe2', m: '#b9b2a2', d: '#6f695e', s: '#8d8a86', p: '#5c5a58' }), 'item/lurker_claw');
save(art(['................', '..oooooooooooo..', '.owwwwwwwwwwwgo.', '.owkkkkkkkkkkgo.', '.owkttttttktkgo.', '.owkkkkkkkkkkgo.', '.owktttktttkkgo.', '.owkkkkkxkkkkgo.', '.owkttkxkkttkgo.', '.owkkkkxkkkkkgo.', '.owkkkkkkkkkkgo.', '.owgggggggggggo.',
  '.owrgbbbbbbggyo.', '.ogggggggggggdo.', '..oooooooooooo..', '................'], { o: '#26282c', w: '#e4e6e6', g: '#a9adae', d: '#7c8082', k: '#10221c', t: '#55e39a', x: '#dfe9e4', r: '#d6452f', b: '#3b4046', y: '#e8b33c' }), 'item/astronaut_log');
save(art(['...oooooooooo...', '..ohhhhhhcbhmo..', '..ohhhhhhcmmmo..', '..ohhhhhcbhmmo..', '..ohhhhhchhmmo..', '..ohhhhcchhmmo..', '..ohhhhcbhhmmo..', '..ohhhhbchhmmo..', '..omhhcchchmdo..', '..omkhckkhkmdo..', '..okkkkkkkkkko..',
  '...okhkckhkko...', '...ohhhcbhmdo...', '...omhhhcmmdo...', '....oddddddo....', '.....oooooo.....'], { o: '#34302f', h: '#e0d5b8', m: '#bfb293', d: '#8d8169', k: '#0d0c12', c: '#8ff0ff', b: '#2f9fe8' }), 'item/hollow_mask');

// ------------------------------------------------------------------ block models, states, loot
const bm = (n, o) => json(path.join(A, 'models', 'block', n + '.json'), o), im = (n, o) => json(path.join(A, 'models', 'item', n + '.json'), o), bs = (n, o) => json(path.join(A, 'blockstates', n + '.json'), o);
const tex = n => id('block/' + n);
const survives = { condition: 'minecraft:survives_explosion' };
const silk = { condition: 'minecraft:match_tool', predicate: { predicates: { 'minecraft:enchantments': [{ enchantments: 'minecraft:silk_touch', levels: { min: 1 } }] } } };
const loot = (n, pool) => json(path.join(D, 'loot_table', 'blocks', n + '.json'), { type: 'minecraft:block', random_sequence: id('blocks/' + n), pools: [pool] });
const self = n => loot(n, { rolls: 1, entries: [{ type: 'minecraft:item', name: id(n) }], conditions: [survives] });
const shards = (n, min, max, silkToo) => loot(n, { rolls: 1, entries: [{ type: 'minecraft:alternatives', children: [
  ...(silkToo ? [{ type: 'minecraft:item', name: id(n), conditions: [silk] }] : []),
  { type: 'minecraft:item', name: id('blue_moon_shard'), functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } },
    { function: 'minecraft:apply_bonus', enchantment: 'minecraft:fortune', formula: 'minecraft:uniform_bonus_count', parameters: { bonusMultiplier: 1 } },
    { function: 'minecraft:explosion_decay' }] }] }] });
for (const n of ['moon_powder', 'moon_glass', 'shadow_rock', 'polished_shadow_rock', 'shadow_rock_bricks', 'lunar_frost', 'blue_moon_crystal']) {
  bm(n, Object.assign({ parent: 'minecraft:block/cube_all', textures: { all: tex(n) } }, n === 'moon_glass' ? { render_type: 'minecraft:translucent' } : {}));
  bs(n, { variants: { '': n === 'moon_glass' || n.includes('polished') || n.includes('bricks') ? { model: tex(n) } : [0, 90, 180, 270].slice(0, n === 'moon_powder' ? 1 : 4).map(y => (y ? { model: tex(n), y } : { model: tex(n) })) } });
  im(n, { parent: tex(n) });
  if (n !== 'blue_moon_crystal') self(n);
}
shards('blue_moon_crystal', 3, 4, true);
for (const n of ['moon_glass_shards', 'blue_moon_crystal_cluster']) {
  bm(n, { parent: 'minecraft:block/cross', textures: { cross: tex(n) }, render_type: 'minecraft:cutout' });
  const rot = { up: {}, down: { x: 180 }, north: { x: 90 }, south: { x: 90, y: 180 }, east: { x: 90, y: 90 }, west: { x: 90, y: 270 } }, variants = {};
  for (const [f, r] of Object.entries(rot)) for (const w of ['false', 'true']) variants[`facing=${f},waterlogged=${w}`] = Object.assign({ model: tex(n) }, r);
  bs(n, { variants });
  im(n, { parent: 'minecraft:item/generated', textures: { layer0: tex(n) } });
}
self('moon_glass_shards');
shards('blue_moon_crystal_cluster', 1, 2, true);
// slab + stairs copied from the moon rock brick ones
{
  const S = 'moon_rock_brick', T = 'shadow_rock_brick';
  const swap = s => s.replace(/polished_moon_rock/g, 'polished_shadow_rock').replace(/moon_rock/g, 'shadow_rock');
  for (const dir of ['models/block', 'models/item', 'blockstates']) for (const f of fs.readdirSync(path.join(A, dir)).filter(f => f.startsWith(S + '_slab') || f.startsWith(S + '_stairs')))
    fs.writeFileSync(path.join(A, dir, f.replace(S, T)), swap(fs.readFileSync(path.join(A, dir, f), 'utf8')));
  for (const k of ['slab', 'stairs']) { const p = path.join(D, 'loot_table', 'blocks'); fs.writeFileSync(path.join(p, `${T}_${k}.json`), swap(fs.readFileSync(path.join(p, `${S}_${k}.json`), 'utf8'))); }
}
for (const n of ['moon_maw_marker', 'shadow_veil']) {
  bm(n, { textures: { particle: 'minecraft:block/barrier' } });
  bs(n, { variants: n === 'shadow_veil' ? { '': { model: tex(n) } } : { 'awake=false': { model: tex(n) }, 'awake=true': { model: tex(n) } } });
}
for (const n of ['blue_moon_shard', 'lurker_claw', 'astronaut_log', 'hollow_mask']) im(n, { parent: 'minecraft:item/generated', textures: { layer0: id('item/' + n) } });
for (const n of ['lost_astronaut', 'dust_lurker', 'hollow']) im(n + '_spawn_egg', { parent: 'minecraft:item/template_spawn_egg' });

// ------------------------------------------------------------------ recipes
const recipe = (n, o) => json(path.join(D, 'recipe', n + '.json'), o);
const shaped = (n, pattern, key, count) => recipe(n, { type: 'minecraft:crafting_shaped', category: 'building', pattern, key: { '#': { item: id(key) } }, result: { id: id(n), count } });
shaped('polished_shadow_rock', ['##', '##'], 'shadow_rock', 4);
shaped('shadow_rock_bricks', ['##', '##'], 'polished_shadow_rock', 4);
shaped('shadow_rock_brick_slab', ['###'], 'shadow_rock_bricks', 6);
shaped('shadow_rock_brick_stairs', ['#  ', '## ', '###'], 'shadow_rock_bricks', 4);
shaped('blue_moon_crystal', ['##', '##'], 'blue_moon_shard', 1);
for (const [out, from, count] of [['polished_shadow_rock', 'shadow_rock', 1], ['shadow_rock_bricks', 'shadow_rock', 1], ['shadow_rock_brick_slab', 'shadow_rock_bricks', 2], ['shadow_rock_brick_stairs', 'shadow_rock_bricks', 1]])
  recipe(out + '_stonecutting', { type: 'minecraft:stonecutting', ingredient: { item: id(from) }, result: { id: id(out), count } });
recipe('moon_glass', { type: 'minecraft:smelting', category: 'blocks', ingredient: { item: id('moon_powder') }, result: { id: id('moon_glass') }, experience: 0.1, cookingtime: 200 });
recipe('light_blue_dye_from_blue_moon_shard', { type: 'minecraft:crafting_shapeless', category: 'misc', ingredients: [{ item: id('blue_moon_shard') }], result: { id: 'minecraft:light_blue_dye', count: 1 } });

// ------------------------------------------------------------------ tags
const tag = (rel, values) => json(path.join(D, 'tags', rel), { replace: false, values });
tag('block/moon_mineable_pickaxe.json', ['shadow_rock', 'polished_shadow_rock', 'shadow_rock_bricks', 'shadow_rock_brick_slab', 'shadow_rock_brick_stairs', 'blue_moon_crystal', 'blue_moon_crystal_cluster', 'moon_glass_shards'].map(id));
tag('block/moon_mineable_shovel.json', ['moon_powder', 'lunar_frost'].map(id));
function addTo(p, value) {
  const old = fs.existsSync(p) ? fs.readFileSync(p, 'utf8') : null, o = old ? JSON.parse(old) : { replace: false, values: [] };
  if (o.values.includes(value)) return;
  o.values.push(value);
  const eol = old && old.includes('\r\n') ? '\r\n' : '\n';
  mk(p); fs.writeFileSync(p, JSON.stringify(o, null, 2).replace(/\n/g, eol) + eol);
}
addTo(path.join(MC, 'tags', 'block', 'mineable', 'pickaxe.json'), '#' + id('moon_mineable_pickaxe'));
addTo(path.join(MC, 'tags', 'block', 'mineable', 'shovel.json'), '#' + id('moon_mineable_shovel'));
for (const [t, b] of [['slabs', 'shadow_rock_brick_slab'], ['stairs', 'shadow_rock_brick_stairs']]) for (const k of ['block', 'item']) addTo(path.join(MC, 'tags', k, t + '.json'), id(b));
addTo(path.join(D, 'tags', 'worldgen', 'structure', 'locator', 'tier3.json'), id('moon_maw'));
addTo(path.join(D, 'tags', 'worldgen', 'biome', 'space', 'lunar_base.json'), id('moon_dunes'));
tag('worldgen/biome/space/moon_maw.json', [id('moon_shadow')]);

// ------------------------------------------------------------------ biomes, the dimension, the Maw
const biome = (effects) => ({ carvers: {}, downfall: 0.0, effects: Object.assign({ fog_color: 0, sky_color: 0, water_color: 4159204, water_fog_color: 329011 }, effects),
  features: [[], [], [], [], [], [], [], [], [], [], []], has_precipitation: false, spawn_costs: {},
  spawners: { ambient: [], axolotls: [], creature: [], misc: [], monster: [], underground_water_creature: [], water_ambient: [], water_creature: [] }, temperature: 0.0 });
json(path.join(D, 'worldgen', 'biome', 'moon_dunes.json'), biome({}));
json(path.join(D, 'worldgen', 'biome', 'moon_shadow.json'), biome({ ambient_sound: 'minecraft:ambient.soul_sand_valley.loop',
  additions_sound: { sound: 'minecraft:ambient.soul_sand_valley.additions', tick_chance: 0.004 } }));
json(path.join(D, 'dimension', 'moon.json'), { type: id('moon'), generator: { type: id('planet'), planet: 'moon',
  biome_source: { type: id('planet'), biomes: Object.fromEntries(['moon', 'moon_dunes', 'moon_maria', 'moon_shadow'].map(v => [v, id(v)])) } } });
json(path.join(D, 'worldgen', 'structure', 'moon_maw.json'), { type: id('moon_maw'), biomes: '#' + id('space/moon_maw'), step: 'surface_structures', spawn_overrides: {} });
json(path.join(D, 'worldgen', 'structure_set', 'moon_maw.json'), { structures: [{ structure: id('moon_maw'), weight: 1 }], placement: { type: id('moon_maw'), salt: 0 } });

// ------------------------------------------------------------------ entity loot
const cnt = (min, max) => ({ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } });
const looting = { function: 'minecraft:enchanted_count_increase', enchantment: 'minecraft:looting', count: { type: 'minecraft:uniform', min: 0, max: 1 } };
const pool = (name, min, max) => ({ rolls: 1, entries: [{ type: 'minecraft:item', name, functions: [cnt(min, max), looting] }] });
const chance = (name, p, per = 0.04) => ({ rolls: 1, conditions: [{ condition: 'minecraft:killed_by_player' }, { condition: 'minecraft:random_chance_with_enchanted_bonus', enchantment: 'minecraft:looting',
  unenchanted_chance: p, enchanted_chance: { type: 'minecraft:linear', base: p + per, per_level_above_first: per } }], entries: [{ type: 'minecraft:item', name }] });
const mob = (n, pools) => json(path.join(D, 'loot_table', 'entities', n + '.json'), { type: 'minecraft:entity', pools });
mob('lost_astronaut', [pool('minecraft:rotten_flesh', 0, 2), pool('minecraft:iron_nugget', 0, 3), chance(id('astronaut_log'), 0.25), chance(id('oxygen_tank'), 0.04, 0.01)]);
mob('dust_lurker', [pool(id('moon_powder'), 1, 3), pool('minecraft:bone', 0, 2), chance(id('lurker_claw'), 0.25), chance(id('moon_glass_shards'), 0.3)]);
mob('hollow', [pool('minecraft:bone', 0, 2), pool(id('blue_moon_shard'), 0, 2), chance(id('hollow_mask'), 0.25)]);

// ------------------------------------------------------------------ sounds.json (text-level: only missing or changed entries move)
{
  const sp = path.join(A, 'sounds.json'), raw = fs.readFileSync(sp, 'utf8'), eol = raw.includes('\r\n') ? '\r\n' : '\n', have = JSON.parse(raw);
  const S = JSON.parse(fs.readFileSync(path.join(__dirname, 'moon_v0182_sounds.json'), 'utf8'));
  let n = 0;
  for (const [k, list] of Object.entries(S)) {
    const v = { subtitle: 'subtitles.projecthero.' + k, sounds: list.map(([name, pitch, volume]) => ({ name: 'minecraft:' + name, pitch, volume })) };
    if (JSON.stringify(have[k]) !== JSON.stringify(v)) { have[k] = v; n++; }
  }
  if (n) fs.writeFileSync(sp, JSON.stringify(have, null, 2).replace(/\n/g, eol) + eol);
  console.log('sounds changed', n);
}
// ------------------------------------------------------------------ lang (key by key)
{
  const lp = path.join(A, 'lang', 'en_us.json'), L = JSON.parse(fs.readFileSync(path.join(__dirname, 'moon_v0182_lang.json'), 'utf8'));
  let s = fs.readFileSync(lp, 'utf8'); const eol = s.includes('\r\n') ? '\r\n' : '\n', have = JSON.parse(s), add = Object.entries(L).filter(([k]) => !(k in have));
  if (add.length) s = s.replace(/\s*\}\s*$/, () => ',' + eol + add.map(([k, v]) => '  ' + JSON.stringify(k) + ': ' + JSON.stringify(v)).join(',' + eol) + eol + '}' + eol);
  let ch = 0;
  for (const [k, v] of Object.entries(L)) if (k in have && have[k] !== v) { s = s.replace(JSON.stringify(k) + ': ' + JSON.stringify(have[k]), () => JSON.stringify(k) + ': ' + JSON.stringify(v)); ch++; }
  JSON.parse(s); fs.writeFileSync(lp, s);
  console.log('lang: added', add.length, 'changed', ch);
}
