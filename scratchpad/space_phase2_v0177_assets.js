// v0.17.7 space travel, phase 2 (terrain, features, structures): the assets and data that aren't structure templates.
//   the Ares Crystal Cluster and Cryo Geyser textures / models / blockstates / loot, the invisible structure markers' blockstates,
//   the planet biome variants (biomes + the dimensions' projecthero:planet biome sources), the structure biome tags, the
//   phase 2 tool tags, and the lang keys (space_phase2_v0177_lang.json, merged key by key into en_us.json).
// node scratchpad/space_phase2_v0177_assets.js     (run after space_v0177_assets.js)
// The structure templates, structures, sets and loot tables are written by space_structures_v0177.js.
'use strict';
const fs = require('fs');
const path = require('path');
const PNG = require('./pnglib.js');

const RES = path.join(__dirname, '..', 'src', 'main', 'resources');
const A = path.join(RES, 'assets', 'projecthero');
const D = path.join(RES, 'data', 'projecthero');
const MC = path.join(RES, 'data', 'minecraft');
const NS = 'projecthero';
const mk = p => fs.mkdirSync(path.dirname(p), { recursive: true });
const json = (p, o) => { mk(p); fs.writeFileSync(p, JSON.stringify(o, null, 2) + '\n'); };

function hash(x, y, s) { let h = (x * 374761393 + y * 668265263 + s * 1442695041) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }
const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16), 255];
function img(W = 16, H = 16) { return { W, H, px: Buffer.alloc(W * H * 4) }; }
function set(im, x, y, c) { if (x < 0 || y < 0 || x >= im.W || y >= im.H || !c) return; const i = (y * im.W + x) * 4; im.px[i] = c[0]; im.px[i + 1] = c[1]; im.px[i + 2] = c[2]; im.px[i + 3] = c[3] === undefined ? 255 : c[3]; }
function save(im, rel) { const p = path.join(A, 'textures', rel + '.png'); mk(p); PNG.write(p, im.W, im.H, im.px); }
function art(rows, pal) { const im = img(); rows.forEach((r, y) => [...r].forEach((ch, x) => { if (ch !== '.') set(im, x, y, hex(pal[ch])); })); return im; }

// ------------------------------------------------------------------ textures
// Ares Crystal Cluster: a cross sprite of red shards, bright edges, a dark core (like an amethyst cluster)
save(art([
  '................', '................', '.......w........', '......wr...w....', '..w...wrd.wr....', '..wr..wrd.wrd...', '..wrd.wrdkwrd...',
  '...rdkwrdkrd..w.', '...wrdwrrdrd.wr.', '.w.wrrwrrdrdkrd.', '.wrkwrrrrdrdwrd.', '.wrdkwrrrrrrrd..', '..rddwrrrrrdd...', '..mmmmrrrmmmm...', '...mmmmmmmmm....', '................'],
  { w: '#ffc2b8', r: '#ff3b3b', d: '#b0101b', k: '#ffe1da', m: '#5a0a10' }), 'block/ares_crystal_cluster');
// Cryo Geyser: the top is a dark vent ringed with frost and methane; the side is cryo ice with frost streaks
{
  const im = img();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const d = Math.hypot(x - 7.5, y - 7.5) + (hash(x, y, 7) - 0.5) * 1.2;
    let c;
    if (d < 2.6) c = hex(d < 1.4 ? '#0b1a2e' : '#16304f');
    else if (d < 3.8) c = hex(hash(x, y, 3) > 0.5 ? '#e9f7ff' : '#cfeaff');
    else if (d < 5.2) c = hex(hash(x, y, 4) > 0.6 ? '#c6d1f2' : '#9fb4e6');
    else c = hex(['#86c4e6', '#9fd4f0', '#b6e2f7', '#cdeefc'][Math.floor(hash(x, y, 5) * 4)]);
    set(im, x, y, c);
  }
  save(im, 'block/cryo_geyser_top');
  const side = img();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    let c = hex(['#7eb9dc', '#93cbea', '#a9daf3', '#bde6fa'][Math.floor(hash(x, y, 11) * 4)]);
    if (y < 3 + Math.floor(hash(x, 0, 12) * 3)) c = hex(hash(x, y, 13) > 0.4 ? '#eef9ff' : '#d4ecfb'); // frost lip
    if ((x === 4 || x === 11) && y > 3 && y < 12 && hash(x, y, 14) > 0.3) c = hex('#e4f6ff'); // streaks
    if (y > 13) c = hex('#6aa6cc');
    set(side, x, y, c);
  }
  save(side, 'block/cryo_geyser_side');
}

// ------------------------------------------------------------------ models, blockstates, loot
const bm = n => path.join(A, 'models', 'block', n + '.json');
const im_ = n => path.join(A, 'models', 'item', n + '.json');
const bs = n => path.join(A, 'blockstates', n + '.json');
const loot = n => path.join(D, 'loot_table', 'blocks', n + '.json');
const silk = { condition: 'minecraft:match_tool', predicate: { predicates: { 'minecraft:enchantments': [{ enchantments: 'minecraft:silk_touch', levels: { min: 1 } }] } } };

json(bm('ares_crystal_cluster'), { parent: 'minecraft:block/cross', textures: { cross: `${NS}:block/ares_crystal_cluster` }, render_type: 'minecraft:cutout' });
{
  const rot = { up: {}, down: { x: 180 }, north: { x: 90 }, south: { x: 90, y: 180 }, east: { x: 90, y: 90 }, west: { x: 90, y: 270 } };
  const variants = {};
  for (const [f, r] of Object.entries(rot)) for (const w of ['false', 'true']) variants[`facing=${f},waterlogged=${w}`] = Object.assign({ model: `${NS}:block/ares_crystal_cluster` }, r);
  json(bs('ares_crystal_cluster'), { variants });
}
json(im_('ares_crystal_cluster'), { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:block/ares_crystal_cluster` } });
json(loot('ares_crystal_cluster'), {
  type: 'minecraft:block', random_sequence: `${NS}:blocks/ares_crystal_cluster`,
  pools: [{ rolls: 1, entries: [{ type: 'minecraft:alternatives', children: [
    { type: 'minecraft:item', name: `${NS}:ares_crystal_cluster`, conditions: [silk] },
    { type: 'minecraft:item', name: `${NS}:ares_crystal`, conditions: [
      { condition: 'minecraft:match_tool', predicate: { items: '#minecraft:cluster_max_harvestables' } },
      { condition: 'minecraft:random_chance', chance: 0.35 }],
      functions: [{ function: 'minecraft:apply_bonus', enchantment: 'minecraft:fortune', formula: 'minecraft:ore_drops' }] }] }] }]
});

json(bm('cryo_geyser'), { parent: 'minecraft:block/cube_bottom_top', textures: { top: `${NS}:block/cryo_geyser_top`, bottom: `${NS}:block/cryo_ice`, side: `${NS}:block/cryo_geyser_side` } });
json(bs('cryo_geyser'), { variants: { '': { model: `${NS}:block/cryo_geyser` } } });
json(im_('cryo_geyser'), { parent: `${NS}:block/cryo_geyser` });
json(loot('cryo_geyser'), { type: 'minecraft:block', random_sequence: `${NS}:blocks/cryo_geyser`, pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: `${NS}:cryo_geyser` }], conditions: [{ condition: 'minecraft:survives_explosion' }] }] });

// the invisible markers (render shape INVISIBLE; the blockstate only keeps the model loader quiet)
for (const m of ['ares_colossus_marker', 'pirate_spawner_marker']) {
  json(bm(m), { textures: { particle: 'minecraft:block/barrier' } });
  json(bs(m), { variants: { 'awake=false': { model: `${NS}:block/${m}` }, 'awake=true': { model: `${NS}:block/${m}` } } });
}

// ------------------------------------------------------------------ tags
json(path.join(D, 'tags', 'block', 'space2_mineable_pickaxe.json'), { replace: false, values: [`${NS}:ares_crystal_cluster`, `${NS}:cryo_geyser`] });
function addRef(rel, value) {
  const p = path.join(MC, 'tags', rel);
  let o = fs.existsSync(p) ? JSON.parse(fs.readFileSync(p, 'utf8')) : { replace: false, values: [] };
  if (!o.values.includes(value)) o.values.push(value);
  const eol = fs.existsSync(p) && fs.readFileSync(p, 'utf8').includes('\r\n') ? '\r\n' : '\n';
  mk(p); fs.writeFileSync(p, JSON.stringify(o, null, 2).replace(/\n/g, eol) + eol);
}
addRef('block/mineable/pickaxe.json', `#${NS}:space2_mineable_pickaxe`);

// ------------------------------------------------------------------ biomes and biome sources
const biome = (sky, fog, temp) => ({ carvers: {}, downfall: 0.0, effects: { fog_color: fog, sky_color: sky, water_color: 4159204, water_fog_color: 329011 },
  features: [[], [], [], [], [], [], [], [], [], [], []], has_precipitation: false, spawn_costs: {},
  spawners: { ambient: [], axolotls: [], creature: [], misc: [], monster: [], underground_water_creature: [], water_ambient: [], water_creature: [] }, temperature: temp });
json(path.join(D, 'worldgen', 'biome', 'moon_maria.json'), biome(0, 0, 0.0));
json(path.join(D, 'worldgen', 'biome', 'mars_canyon.json'), biome(0xD7A878, 0xB88A5E, 0.0));
json(path.join(D, 'worldgen', 'biome', 'mars_polar.json'), biome(0xD7A878, 0xD8C0A8, -0.5));
json(path.join(D, 'worldgen', 'biome', 'icy_geyser_fields.json'), biome(0, 0x0A0F18, -0.7));
const VARIANTS = { moon: ['moon', 'moon_maria'], mars: ['mars', 'mars_canyon', 'mars_polar'], icy_moon: ['icy_moon', 'icy_geyser_fields'] };
for (const [p, vs] of Object.entries(VARIANTS))
  json(path.join(D, 'dimension', p + '.json'), { type: `${NS}:${p}`, generator: { type: `${NS}:planet`, planet: p,
    biome_source: { type: `${NS}:planet`, biomes: Object.fromEntries(vs.map(v => [v, `${NS}:${v}`])) } } });
// the structures' biome tags
const btag = (n, vs) => json(path.join(D, 'tags', 'worldgen', 'biome', 'space', n + '.json'), { replace: false, values: vs.map(v => `${NS}:${v}`) });
btag('lunar_base', ['moon', 'moon_maria']);
btag('martian_ruins', ['mars']);
btag('crashed_ship', ['icy_moon', 'icy_geyser_fields']);
btag('pirate_outpost', ['space']);

// ------------------------------------------------------------------ lang
{
  const langPath = path.join(A, 'lang', 'en_us.json');
  const extra = JSON.parse(fs.readFileSync(path.join(__dirname, 'space_phase2_v0177_lang.json'), 'utf8'));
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
  console.log('phase 2 lang: +' + add.length + ', ' + ch + ' updated');
}
console.log('space phase 2 assets written');
