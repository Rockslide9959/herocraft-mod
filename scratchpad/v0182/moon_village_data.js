// v0.18.2 Moon villages: block models, blockstates, loot, tags, recipes and world generation. Lang and sounds.json: moon_village_lang.js.
// node scratchpad/v0182/moon_village_data.js
'use strict';
const fs = require('fs'), path = require('path');
const R = path.join(__dirname, '..', '..', 'src', 'main', 'resources'), A = path.join(R, 'assets', 'projecthero'), D = path.join(R, 'data', 'projecthero');
const NS = 'projecthero:';
const json = (p, o) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, JSON.stringify(o, null, 2) + '\n'); };
const model = (n, o) => json(path.join(A, 'models/block', n + '.json'), o), item = (n, o) => json(path.join(A, 'models/item', n + '.json'), o), state = (n, o) => json(path.join(A, 'blockstates', n + '.json'), o);
const B = n => NS + 'block/' + n;
const one = (n, m = n) => state(n, { variants: { '': { model: B(m) } } });
const itemOf = n => item(n, { parent: B(n) }), flat = (n, t) => item(n, { parent: 'minecraft:item/generated', textures: { layer0: t } });
const loot = (n, pools) => json(path.join(D, 'loot_table/blocks', n + '.json'), { type: 'minecraft:block', pools });
const safe = [{ condition: 'minecraft:survives_explosion' }];
const self = n => loot(n, [{ rolls: 1, entries: [{ type: 'minecraft:item', name: NS + n }], conditions: safe }]);
const box = (from, to, tex, extra = {}) => { const { uv, faces = ['north', 'south', 'east', 'west', 'up', 'down'], ...rest } = extra; return { from, to, ...rest, faces: Object.fromEntries(faces.map(f => [f, { texture: tex, ...(uv && uv[f] ? { uv: uv[f] } : {}) }])) }; };

const cubes = { moonwood_planks: 1, moonmoss: 1, moonglow_cap_block: 1, moon_crystal: 1, moon_plaster: 1, moonweave_indigo: 1, moonweave_ochre: 1, moonweave_rose: 1 };
for (const n in cubes) { model(n, { parent: 'minecraft:block/cube_all', textures: { all: B(n) } }); one(n); itemOf(n); self(n); }
model('moonwood_stem', { parent: 'minecraft:block/cube_column', textures: { end: B('moonwood_stem_top'), side: B('moonwood_stem') } });
state('moonwood_stem', { variants: { 'axis=y': { model: B('moonwood_stem') }, 'axis=z': { model: B('moonwood_stem'), x: 90 }, 'axis=x': { model: B('moonwood_stem'), x: 90, y: 90 } } }); itemOf('moonwood_stem'); self('moonwood_stem');

// slab and stairs: the moon rock ones with another texture
const tx = { bottom: B('moonwood_planks'), top: B('moonwood_planks'), side: B('moonwood_planks') };
for (const [n, p] of [['moonwood_slab', 'slab'], ['moonwood_slab_top', 'slab_top'], ['moonwood_stairs', 'stairs'], ['moonwood_stairs_inner', 'inner_stairs'], ['moonwood_stairs_outer', 'outer_stairs']]) model(n, { parent: 'minecraft:block/' + p, textures: tx });
for (const k of ['slab', 'stairs']) fs.writeFileSync(path.join(A, 'blockstates', `moonwood_${k}.json`), fs.readFileSync(path.join(A, 'blockstates', `moon_rock_${k}.json`), 'utf8').replace(/moon_rock_(slab|stairs)/g, 'moonwood_$1').replace(/moon_rock/g, 'moonwood_planks').replace(/\r\n/g, '\n'));
itemOf('moonwood_slab'); itemOf('moonwood_stairs'); self('moonwood_stairs');
loot('moonwood_slab', [{ rolls: 1, entries: [{ type: 'minecraft:item', name: NS + 'moonwood_slab', functions: [{ function: 'minecraft:set_count', count: 2, conditions: [{ condition: 'minecraft:block_state_property', block: NS + 'moonwood_slab', properties: { type: 'double' } }] }, { function: 'minecraft:explosion_decay' }] }] }]);

// fences: the wooden one is vanilla's shape; the rope rail is a thin post (half a block deeper, so it stands on a half-block bridge) and two ropes
const fence = n => { const m = { multipart: [{ apply: { model: B(n + '_post') } }, ...['north', 'east', 'south', 'west'].map((d, i) => ({ when: { [d]: 'true' }, apply: { model: B(n + '_side'), y: i * 90, uvlock: n !== 'rope_rail' } }))] }; state(n, m); self(n); };
for (const p of ['post', 'side', 'inventory']) model('moonwood_fence_' + p, { parent: 'minecraft:block/fence_' + p, textures: { texture: B('moonwood_planks') } });
fence('moonwood_fence'); item('moonwood_fence', { parent: B('moonwood_fence_inventory') });
model('rope_rail_post', { ambientocclusion: false, textures: { particle: B('moonwood_stem'), w: B('moonwood_stem'), r: B('woven_rope') }, elements: [box([7, -8, 7], [9, 15, 9], '#w', { uv: { north: [0, 0, 2, 16], south: [2, 0, 4, 16], east: [4, 0, 6, 16], west: [6, 0, 8, 16], up: [0, 0, 2, 2], down: [0, 0, 2, 2] } }), box([6.5, 11, 6.5], [9.5, 13, 9.5], '#r')] });
model('rope_rail_side', { ambientocclusion: false, textures: { particle: B('woven_rope'), r: B('rope_rail') }, elements: [{ from: [8, 0, 0], to: [8, 16, 8], shade: false, faces: { east: { uv: [8, 0, 16, 16], texture: '#r' }, west: { uv: [0, 0, 8, 16], texture: '#r' } } }] });
fence('rope_rail'); flat('rope_rail', B('rope_rail'));
model('woven_rope', { ambientocclusion: false, textures: { particle: B('woven_rope'), r: B('woven_rope') }, elements: [box([7.2, 0, 7.2], [8.8, 16, 8.8], '#r', { uv: { north: [0, 0, 2, 16], south: [2, 0, 4, 16], east: [4, 0, 6, 16], west: [6, 0, 8, 16], up: [0, 0, 2, 2], down: [0, 0, 2, 2] } })] });
state('woven_rope', { variants: { 'axis=y': { model: B('woven_rope') }, 'axis=z': { model: B('woven_rope'), x: 90 }, 'axis=x': { model: B('woven_rope'), x: 90, y: 90 } } }); itemOf('woven_rope'); self('woven_rope');

// lanterns: a shard in a wooden cage
for (const n of ['crystal_lantern', 'ember_lantern']) {
  const cage = y => [box([5.5, y + 1, 5.5], [10.5, y + 8, 10.5], '#c', { shade: false }), box([4.5, y, 4.5], [11.5, y + 1, 11.5], '#w'), box([4.5, y + 8, 4.5], [11.5, y + 9, 11.5], '#w'), box([6.5, y + 9, 6.5], [9.5, y + 10, 9.5], '#w'),
    ...[[4.5, 4.5], [10.5, 4.5], [4.5, 10.5], [10.5, 10.5]].map(([x, z]) => box([x, y + 1, z], [x + 1, y + 8, z + 1], '#w', { faces: ['north', 'south', 'east', 'west'] }))];
  const t = { particle: B(n), c: B(n), w: B('moonwood_stem'), r: B('woven_rope') };
  model(n, { parent: 'minecraft:block/block', ambientocclusion: false, textures: t, elements: cage(0) });
  model(n + '_hanging', { parent: 'minecraft:block/block', ambientocclusion: false, textures: t, elements: [...cage(1), box([7.4, 11, 7.4], [8.6, 16, 8.6], '#r')] });
  state(n, { variants: { 'hanging=false': { model: B(n) }, 'hanging=true': { model: B(n + '_hanging') } } }); itemOf(n); self(n);
}
// plants
const cross = (n, t = n) => model(n, { parent: 'minecraft:block/cross', textures: { cross: B(t) } });
cross('moon_crystal_cluster');
state('moon_crystal_cluster', { variants: Object.fromEntries([['up', {}], ['down', { x: 180 }], ['north', { x: 90 }], ['south', { x: 90, y: 180 }], ['west', { x: 90, y: 270 }], ['east', { x: 90, y: 90 }]].map(([f, r]) => ['facing=' + f, { model: B('moon_crystal_cluster'), ...r }])) });
flat('moon_crystal_cluster', B('moon_crystal_cluster')); self('moon_crystal_cluster');
cross('moonmoss_strands'); one('moonmoss_strands'); flat('moonmoss_strands', B('moonmoss_strands')); self('moonmoss_strands');
cross('drying_mushrooms'); one('drying_mushrooms'); flat('drying_mushrooms', B('drying_mushrooms')); self('drying_mushrooms');
cross('air_bloom'); one('air_bloom'); flat('air_bloom', B('air_bloom')); self('air_bloom');
for (let i = 0; i < 4; i++) cross('moonglow_mushroom_' + i);
state('moonglow_mushroom', { variants: Object.fromEntries([0, 1, 2, 3].map(i => ['age=' + i, { model: B('moonglow_mushroom_' + i) }])) }); flat('moonglow_mushroom', B('moonglow_mushroom_1'));
loot('moonglow_mushroom', [{ rolls: 1, entries: [{ type: 'minecraft:item', name: NS + 'moonglow_mushroom' }], conditions: safe }, { rolls: 1, conditions: [{ condition: 'minecraft:block_state_property', block: NS + 'moonglow_mushroom', properties: { age: '3' } }], entries: [{ type: 'minecraft:item', name: NS + 'moonglow_cap', functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min: 1, max: 3 } }] }] }]);
// rugs, mats, jars
for (const c of ['indigo', 'ochre', 'rose']) { const n = 'moonweave_rug_' + c; model(n, { parent: 'minecraft:block/carpet', textures: { wool: B('moonweave_' + c) } }); one(n); itemOf(n); self(n); }
const mat = { particle: B('moonweave_mat'), m: B('moonweave_mat'), p: B('moonweave_pillow') };
model('sleeping_mat', { parent: 'minecraft:block/block', textures: mat, elements: [box([1, 0, 0], [15, 2, 16], '#m', { uv: { up: [0, 1, 16, 16] } })] });
model('sleeping_mat_head', { parent: 'minecraft:block/block', textures: mat, elements: [box([1, 0, 0], [15, 2, 16], '#m', { uv: { up: [0, 1, 16, 16] } }), box([2.5, 2, 1], [13.5, 4, 6], '#p')] });
state('sleeping_mat', { variants: Object.fromEntries(['north', 'east', 'south', 'west'].flatMap((f, i) => [false, true].map(h => [`facing=${f},head=${h}`, { model: B('sleeping_mat' + (h ? '_head' : '')), y: i * 90 }]))) }); item('sleeping_mat', { parent: B('sleeping_mat_head') }); self('sleeping_mat');
const jars = [[[3.5, 0, 3.5], [12.5, 8, 12.5], [5, 8, 5], [11, 10, 11], [4.5, 10, 4.5], [11.5, 11.5, 11.5]], [[4.5, 0, 4.5], [11.5, 10, 11.5], [6, 10, 6], [10, 13, 10], [5.5, 13, 5.5], [10.5, 14, 10.5]], [[3, 0, 3], [13, 6, 13], [4, 6, 4], [12, 7, 12], [3.5, 7, 3.5], [12.5, 8, 12.5]]];
jars.forEach((j, k) => { const s = { uv: Object.fromEntries(['north', 'south', 'east', 'west'].map(f => [f, [0, 4, 16, 13]])) }, r = j[5]; model('moon_jar_' + k, { parent: 'minecraft:block/block', textures: { particle: B('moon_jar_' + k), j: B('moon_jar_' + k), i: B('moon_jar_inside') }, elements: [box(j[0], j[1], '#j', s), box(j[2], j[3], '#j'), box(j[4], j[5], '#j'), box([j[4][0] + 1, r[1], j[4][2] + 1], [r[0] - 1, r[1] + 0.02, r[2] - 1], '#i', { faces: ['up'] })] }); });
state('moon_jar', { variants: Object.fromEntries([0, 1, 2].map(k => ['kind=' + k, [0, 90, 180, 270].map(y => ({ model: B('moon_jar_' + k), y }))])) }); item('moon_jar', { parent: B('moon_jar_0') }); self('moon_jar');
// the village's own: veil, hearth crystal, wall paintings
model('air_veil', { ambientocclusion: false, textures: { particle: B('air_veil'), v: B('air_veil') }, elements: [{ from: [0, 8, 0], to: [16, 8, 16], shade: false, faces: { up: { texture: '#v' }, down: { texture: '#v' } } }] }); one('air_veil');
const shard = (x, z, w, h, rot) => box([x - w, 0, z - w], [x + w, h, z + w], '#c', { shade: false, ...(rot ? { rotation: rot } : {}) });
model('village_heart', { ambientocclusion: false, textures: { particle: B('moon_crystal'), c: B('moon_crystal') }, elements: [shard(8, 8, 2.8, 30, { origin: [8, 0, 8], axis: 'y', angle: 45 }), shard(8, 8, 2.2, 24, { origin: [8, 0, 8], axis: 'x', angle: 22.5 }), shard(8, 8, 2, 20, { origin: [8, 0, 8], axis: 'x', angle: -22.5 }), shard(8, 8, 1.9, 22, { origin: [8, 0, 8], axis: 'z', angle: 22.5 }), shard(8, 8, 2.1, 17, { origin: [8, 0, 8], axis: 'z', angle: -22.5 })] }); one('village_heart');
for (const [n, t] of [['maw', 28], ['folk', 15], ['horn', 15]]) {
  for (let i = 0; i < t; i++) model(`mural/${n}_${i}`, { ambientocclusion: false, textures: { particle: B('moon_plaster'), m: B(`mural/${n}_${i}`) }, elements: [{ from: [0, 0, 15.9], to: [16, 16, 15.9], faces: { north: { texture: '#m', uv: [0, 0, 16, 16] } } }] });
  state('mural_' + n, { variants: Object.fromEntries(['north', 'east', 'south', 'west'].flatMap((f, y) => [...Array(28).keys()].map(i => [`facing=${f},tile=${i}`, { model: B(`mural/${n}_${i % t}`), y: y * 90 }]))) });
}
// items
for (const n of ['moonsteel_sword', 'crescent_axe', 'moonsteel_spear']) item(n, { parent: 'minecraft:item/handheld', textures: { layer0: NS + 'item/' + n } });
for (const n of ['bone_horn', 'moonglow_cap', 'moon_bun', 'moonglow_stew']) flat(n, NS + 'item/' + n);
item('moonfolk_spawn_egg', { parent: 'minecraft:item/template_spawn_egg' });

// tags
const tag = (file, values) => { let o = { replace: false, values: [] }, eol = '\n'; if (fs.existsSync(file)) { const s = fs.readFileSync(file, 'utf8'); if (s.includes('\r\n')) eol = '\r\n'; o = JSON.parse(s); } for (const v of values) if (!o.values.some(x => JSON.stringify(x) === JSON.stringify(v))) o.values.push(v); fs.mkdirSync(path.dirname(file), { recursive: true }); fs.writeFileSync(file, (JSON.stringify(o, null, 2) + '\n').replace(/\n/g, eol)); };
const mc = (t, ...v) => tag(path.join(R, 'data/minecraft/tags', t + '.json'), v.map(x => NS + x));
mc('block/mineable/axe', 'moonwood_stem', 'moonwood_planks', 'moonwood_slab', 'moonwood_stairs', 'moonwood_fence', 'rope_rail');
mc('block/mineable/pickaxe', 'moon_plaster', 'moon_crystal', 'moon_crystal_cluster', 'crystal_lantern', 'ember_lantern');
mc('block/mineable/hoe', 'moonmoss', 'moonglow_cap_block');
for (const k of ['block', 'item']) { mc(k + '/planks', 'moonwood_planks'); mc(k + '/wooden_fences', 'moonwood_fence', 'rope_rail'); mc(k + '/wooden_slabs', 'moonwood_slab'); mc(k + '/wooden_stairs', 'moonwood_stairs'); }
mc('item/swords', 'moonsteel_sword', 'moonsteel_spear'); mc('item/axes', 'crescent_axe');
tag(path.join(D, 'tags/worldgen/structure/locator/tier3.json'), [NS + 'moon_village']);
tag(path.join(D, 'tags/worldgen/biome/space/moon_village.json'), ['moon', 'moon_maria', 'moon_dunes', 'moon_shadow'].map(x => NS + x));

// recipes
const recipe = (n, o) => json(path.join(D, 'recipe', n + '.json'), o), I = n => ({ item: NS + n });
const shaped = (n, pattern, key, count = 1) => recipe(n, { type: 'minecraft:crafting_shaped', category: 'building', pattern, key, result: { id: NS + n, count } });
recipe('moonwood_planks', { type: 'minecraft:crafting_shapeless', category: 'building', ingredients: [I('moonwood_stem')], result: { id: NS + 'moonwood_planks', count: 4 } });
shaped('moonwood_slab', ['###'], { '#': I('moonwood_planks') }, 6); shaped('moonwood_stairs', ['#  ', '## ', '###'], { '#': I('moonwood_planks') }, 4);
shaped('moonwood_fence', ['#s#', '#s#'], { '#': I('moonwood_planks'), s: { item: 'minecraft:stick' } }, 3); shaped('rope_rail', ['rsr', 'rsr'], { r: { item: 'minecraft:string' }, s: I('moonwood_stem') }, 6);
for (const c of ['indigo', 'ochre', 'rose']) shaped('moonweave_rug_' + c, ['##'], { '#': I('moonweave_' + c) }, 3);
shaped('crystal_lantern', ['w', 'c', 'w'], { w: I('moonwood_slab'), c: I('moon_crystal') });
recipe('moonglow_stew', { type: 'minecraft:crafting_shapeless', category: 'misc', ingredients: [I('moonglow_cap'), I('moonglow_cap'), I('moonglow_cap'), { item: 'minecraft:bowl' }], result: { id: NS + 'moonglow_stew', count: 1 } });

// world generation, loot in the barrels
json(path.join(D, 'worldgen/structure/moon_village.json'), { type: NS + 'moon_village', biomes: '#projecthero:space/moon_village', step: 'underground_structures', spawn_overrides: { monster: { bounding_box: 'full', spawns: [] } } });
json(path.join(D, 'worldgen/structure_set/moon_village.json'), { structures: [{ structure: NS + 'moon_village', weight: 1 }], placement: { type: 'minecraft:random_spread', salt: 182071217, spacing: 24, separation: 10 } });
const e = (name, weight, min = 1, max = min) => ({ type: 'minecraft:item', name: name.includes(':') ? name : NS + name, weight, functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } }] });
json(path.join(D, 'loot_table/chests/space/moon_village.json'), { type: 'minecraft:chest', pools: [{ rolls: { type: 'minecraft:uniform', min: 3, max: 6 }, entries: [e('moonglow_cap', 12, 2, 6), e('moon_bun', 8, 1, 3), e('helium3_crystal', 7, 1, 3), e('woven_rope', 8, 2, 5), e('moonmoss', 6, 2, 5), e('moonweave_ochre', 4, 1, 3), e('moonweave_rose', 4, 1, 3), e('minecraft:string', 8, 2, 5), e('minecraft:bowl', 6, 1, 3), e('moon_crystal', 4, 1, 2), e('crystal_lantern', 3)] }] });
