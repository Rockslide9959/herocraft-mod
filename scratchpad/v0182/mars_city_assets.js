// v0.18.2 Martian cities: every block and item texture, model, blockstate, loot table, tag and recipe. Skins: mars_city_skins.js, text: mars_city_lang.js.
// node scratchpad/v0182/mars_city_assets.js
'use strict';
const fs = require('fs'), path = require('path');
const { hash, hex, mix, img, set, save, pick } = require('./moon_village_paint.js');
const R = path.join(__dirname, '..', '..', 'src', 'main', 'resources'), A = path.join(R, 'assets', 'projecthero'), D = path.join(R, 'data', 'projecthero'), NS = 'projecthero:';
const fill = (m, f) => { for (let y = 0; y < m.H; y++) for (let x = 0; x < m.W; x++) { const c = f(x, y); if (c) set(m, x, y, c, c[3] === undefined ? 255 : c[3]); } return m; };
const block = (n, f) => save(fill(img(), f), 'block/' + n);
const soft = (x, y, s, cell = 4) => { const n = 16 / cell, X = Math.floor(x / cell), Y = Math.floor(y / cell), fx = x / cell - X, fy = y / cell - Y, h = (a, b) => hash((a + n) % n, (b + n) % n, s), q = t => t * t * (3 - 2 * t); return (h(X, Y) * (1 - q(fx)) + h(X + 1, Y) * q(fx)) * (1 - q(fy)) + (h(X, Y + 1) * (1 - q(fx)) + h(X + 1, Y + 1) * q(fx)) * q(fy); };
const art = (n, rows, pal) => { const m = img(16, rows.length); rows.forEach((r, y) => [...r].forEach((c, x) => c !== '.' && pal[c] && set(m, x, y, hex(pal[c])))); save(m, n); return m; };
const E = '................';

const DARK = ['#33161A', '#471E20', '#5C2826', '#70332D', '#854036', '#9B5142'];      // the bricks: dark oxblood stone
const PAVE = ['#4A3330', '#5D423B', '#705148', '#836156', '#967265', '#A98476'];      // paving: worn brown-grey
const GOLD = ['#6B3A14', '#96551B', '#C27D27', '#E5A63B', '#F9CF6A', '#FFEFB0'];
const FIRE = ['#7C1A10', '#B82E14', '#E9531C', '#FF8A2E', '#FFC25A', '#FFF0B4'];
const CLOTH = ['#4E0D14', '#70121A', '#921B22', '#B3282B', '#CC4038'];

// ------------------------------------------------------------------ stone
const brick = (x, y, ramp, s) => { const row = y >> 2, ox = row & 1 ? 4 : 0, bx = (x + ox) % 8, by = y & 3, id = ((x + ox) % 16) >> 3; if (by === 3 || bx === 7) return pick(ramp, 0.03 + hash(x, y, s) * 0.1);
  return pick(ramp, 0.42 + (hash(id, row, s + 1) - 0.5) * 0.3 + (by === 0 ? 0.2 : by === 2 ? -0.1 : 0) + (bx === 0 ? 0.08 : 0) + (hash(x, y, s + 2) - 0.5) * 0.16); };
block('ares_bricks', (x, y) => brick(x, y, DARK, 3));
block('ares_paving', (x, y) => { // big flags, each chipped a little
  const b = y < 8 ? (x < 10 ? 0 : 1) : (x < 5 ? 2 : 3), q = [[0, 0, 9, 7], [10, 0, 15, 7], [0, 8, 4, 15], [5, 8, 15, 15]][b];
  if (x === q[2] || y === q[3]) return pick(PAVE, hash(x, y, 4) * 0.18);
  return pick(PAVE, 0.48 + (hash(b, 1, 7) - 0.5) * 0.22 + (x === q[0] || y === q[1] ? 0.16 : 0) + (soft(x, y, 8, 4) - 0.5) * 0.28 + (hash(x, y, 9) - 0.5) * 0.14 - (hash(x, y, 10) > 0.96 ? 0.3 : 0)); });
block('ares_pillar', (x, y) => { const f = x % 4; return y === 0 || y === 15 ? pick(GOLD, 0.3 + (x % 4 === 1 ? 0.25 : 0)) : pick(DARK, [0.12, 0.62, 0.78, 0.45][f] + (hash(x, y, 14) - 0.5) * 0.14 - (x > 11 ? 0.08 : 0)); });
block('ares_pillar_top', (x, y) => { const d = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5)); return d > 7 ? pick(DARK, 0.3) : d > 6 ? pick(GOLD, 0.42) : d > 5 ? pick(DARK, 0.15) : pick(DARK, 0.5 + 0.14 * (Math.hypot(x - 7.5, y - 7.5) % 3 < 1) + (hash(x, y, 15) - 0.5) * 0.14); });
// glowing writing: signs of the games cut in a dark band
const SIGNS = ['.#...#....#...#.', '##...##..#.#.##.', '.#.#.#...#.#..#.', '.###.#..##.##.#.', '...#.##...#...##'];
block('ares_glyphs', (x, y) => { if (y === 0 || y === 15) return pick(GOLD, 0.35 + (x & 1) * 0.1); if (y === 1 || y === 14) return pick(DARK, 0.05); const r = y >= 2 && y <= 6 ? SIGNS[y - 2] : y >= 9 && y <= 13 ? SIGNS[13 - y] : null, k = y >= 9 ? (x + 5) % 16 : x;
  return r && r[k] === '#' ? pick(FIRE, 0.62 + hash(x, y, 2) * 0.35) : mix(pick(DARK, 0.14 + hash(x, y, 16) * 0.2), hex('#A0301A'), r && (r[(k + 1) % 16] === '#' || r[(k + 15) % 16] === '#') ? 0.35 : 0.05); });
block('ember_window', (x, y) => { const bar = x === 0 || x === 15 || y === 0 || y === 15 || x === 7 || (y + Math.abs(x - 7)) % 8 === 7; return bar ? pick(DARK, 0.1 + hash(x, y, 5) * 0.2) : pick(FIRE, 0.95 - Math.hypot(x - 7.5, (y - 9) * 0.8) / 18 + (hash(x >> 1, y >> 1, 6) - 0.5) * 0.12); });
{ const F = 8, m = img(16, 16 * F); for (let f = 0; f < F; f++) for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const a = ((x * 2 + y + 32) % 11) / 11, g = ((x - 2 * y + 64) % 13) / 13, p = 0.5 + 0.5 * Math.sin(f / F * 2 * Math.PI + (x + y) * 0.39); set(m, x, y + 16 * f, pick(FIRE, 0.14 + 0.36 * a + 0.22 * g + 0.2 * p + (hash(x, y, 3) > 0.95 ? 0.25 : 0))); } save(m, 'block/heart_crystal', { animation: { frametime: 5, interpolate: true } }); }
block('martian_lantern', (x, y) => pick(FIRE, 0.55 + (1 - Math.abs(x - 7.5) / 8) * 0.45 - ((x + y) % 5 === 0 ? 0.16 : 0)));
block('ares_bronze', (x, y) => pick(GOLD, 0.25 + soft(x, y, 5, 4) * 0.35 + (y % 8 === 0 ? 0.15 : 0)));

// ------------------------------------------------------------------ carved murals: raised stone, gilded
const mural = (n, rows) => block('mural_' + n, (x, y) => { const c = rows[y][x], up = y ? rows[y - 1][x] : '.', base = pick(DARK, 0.1 + hash(x, y, 18) * 0.16);
  if (c === '.') return y === 0 || y === 15 ? pick(GOLD, 0.22 + (x & 1) * 0.12) : up !== '.' ? mix(base, [10, 4, 6], 0.45) : base;
  return c === 'g' ? pick(GOLD, 0.6 + (up !== 'g' ? 0.22 : 0)) : c === 'r' ? pick(FIRE, 0.5) : c === 'k' ? [16, 8, 10] : pick(['#8B5C48', '#AB7658', '#C99270', '#E2B18C'], 0.45 + (up === '.' ? 0.35 : 0) + (hash(x, y, 19) - 0.5) * 0.2); });
mural('champion', [E, '.............g..', '.gg...gg....gg..', '..g..gssg...g...', '..s...ss...s....', '..ss.ssss.ss....', '...ssggggss.....', '....ssssss......', '.....ssss.......', '.....gggg.......', '.....ssss.......', '....ss..ss......', '....ss..ss......', '...ss....ss.....', '.gggggggggggggg.', E]);
mural('beast', [E, '....ssssss......', '..sssssssss.....', '.sssgsssssss....', '.ssssssssssss...', 'ssskkkksssssss..', 'sskgkgkkssrsss..', 'ss.kkkkk.ssssss.', 'sskgkgkkssssssss', 'ssskkkkssss.ssss', '.sssssssss...sss', '..ssssss......ss', '.....g.....g..ss', '....sss...sss.ss', '.....s.....s..ss', E]);
mural('chains', [E, 'g.............g.', '.g...........g..', 'g......ss.....g.', '.g....ssss...g..', 'g......ss.....g.', '.g...ssssss..g..', 'ggs.ss.ss.ss.sgg', '..sss..ss..sss..', '.......ss.......', '......ssss......', '.....sss.ss.....', '....ss....sss...', '...ssss....ss...', '.gg.gg.gg.gg.gg.', E]);

// ------------------------------------------------------------------ cloth, soil, plants
block('ares_cloth', (x, y) => { const e = (x + y) % 8 === 0 || (x - y + 16) % 8 === 0; return e && (y >> 1) % 4 !== 1 ? pick(GOLD, 0.4) : pick(CLOTH, 0.4 + ((x + y) & 1 ? 0.14 : -0.05) + (hash(x, y, 31) - 0.5) * 0.15); });
const fold = x => Math.sin(x * 0.95) * 0.14;
const MARK = ['......gggg......', '....ggg..ggg....', '...gg..gg..gg...', '..gg.g.gg.g.gg..', '..g..gg..gg..g..', '..g...gggg...g..', '..g....gg....g..', '..g...gggg...g..', '..g..gg..gg..g..', '..gg.g.gg.g.gg..', '...gg..gg..gg...', '....ggg..ggg....', '......gggg......'];
const flag = (n, f) => block('ares_banner_' + n, (x, y) => { const o = f(x, y); return o === null ? null : o || (x === 1 || x === 14 ? pick(GOLD, 0.5 + fold(x)) : x < 1 || x > 14 ? null : pick(CLOTH, 0.48 + fold(x) + (hash(x, y, 33) - 0.5) * 0.1)); });
flag('0', (x, y) => y < 3 ? pick(GOLD, [0.75, 0.5, 0.2][y]) : y === 5 && x > 1 && x < 14 ? pick(GOLD, 0.5) : 0);
flag('1', (x, y) => y > 0 && y < 14 && MARK[y - 1][x] === 'g' ? pick(GOLD, 0.62 + fold(x)) : 0);
flag('2', (x, y) => { const e = 15 - Math.abs(x - 7.5) * 1.05 - 0.5; return y > e + 1 ? null : y > e - 1 ? pick(GOLD, 0.55 + fold(x)) : 0; });
block('red_soil', (x, y) => pick(['#3C1512', '#4F1E17', '#63281D', '#7A3524', '#92452E'], soft(x, y, 51, 4) * 0.55 + hash(x, y, 52) * 0.45));
const P = { a: '#4A0F1C', b: '#7A1826', c: '#AD2A30', d: '#DE4B3C', e: '#FF8B5A', s: '#5A2A22', t: '#8A4A32', k: '#2C0C14' };
art('block/bloodroot_0', [E, E, E, E, E, E, E, E, E, E, E, E, E, '...b....c....b..', '..cb...bc...bc..', '...b....b....b..'], P);
art('block/bloodroot_1', [E, E, E, E, E, E, E, E, E, '........c.......', '..c....cb....c..', '..bc...bc...cb..', '..cb..cbb...bc..', '...b.c.bc.c.b...', '..bbcb.bb.bcbb..', '...bb..b...bb...'], P);
art('block/bloodroot_2', [E, E, E, E, E, '.......cd.......', '..d....cb...d...', '..cd..dbc..dc...', '..bc..cbb..cb.d.', '.d.bc.bbcd.bccb.', '.cb.b.cb.bcb.b..', '..bcb..bb.cb.b..', '...bbc.bbcb.bb..', '..c.bb.cbb.bb.c.', '..bbabcab.bcabb.', '...ba.bab..ab...'], P);
art('block/bloodroot_3', [E, E, '...d...de...d...', '..dcd..cd..dcd..', '..cbc.dcbd.cbc..', '.d.b..cbbc..b.d.', '.cdb.d.bb.d.bdc.', '.bcbdc.bb.cdbcb.', '..bbcb.bb.bcbb..', '..tbb.ebbe.bbt..', '.tette.bb.etett.', '.tedettabteteet.', '..tett.abtteet..', '...tt.tetttett..', '..babb.tt.babb..', '...ab..ab..ba...'], P);
art('block/scarlet_fern', [E, E, '.......d........', '..d...dcd....d..', '..cd..cbc...dc..', '.d.cd.dbd..dc.d.', '.cd.b.cbc..b.dc.', '..cdbd.b.ddbdc..', '...cbcdbdcbc....', '.d..cb.b.bc..d..', '.cd..bcbcb..dc..', '..cddb.b.bddc...', '....cbbbbbc.....', '.....abbba......', '......aba.......', '.......a........'], P);
// the drum: hide on top, a painted barrel
block('war_drum_top', (x, y) => { const d = Math.hypot(x - 7.5, y - 7.5); return d > 7.2 ? pick(DARK, 0.2) : d > 6 ? pick(GOLD, 0.35 + (hash(x, y, 2) - 0.5) * 0.2) : Math.abs(d - 3.6) < 0.6 || d < 1 ? pick(CLOTH, 0.5) : pick(['#B08A5E', '#C9A678', '#DDBD92', '#EBD2AC'], soft(x, y, 61, 4) * 0.6 + 0.3); });
block('war_drum_side', (x, y) => y < 2 || y > 13 ? pick(GOLD, 0.35 + (y % 13 === 0 ? 0.2 : 0)) : Math.abs((x % 8) - 3.5 - (y < 8 ? (y - 7.5) / 2 : (7.5 - y) / 2)) < 0.6 ? pick(['#C9A678', '#EBD2AC'], 0.6) : pick(CLOTH, 0.3 + (x % 4 === 0 ? -0.2 : 0.1) + hash(x, y, 62) * 0.2));
block('martian_mat', (x, y) => y === 0 || x === 0 || x === 15 ? pick(GOLD, 0.2 + (x + y & 1) * 0.2) : (y % 5) === 2 ? pick(GOLD, 0.5 + (x & 1) * 0.15) : pick(CLOTH, 0.35 + (((x >> 1) + y) & 1) * 0.25 + hash(x, y, 8) * 0.1));
block('martian_pillow', (x, y) => (x + y) % 8 === 0 ? pick(CLOTH, 0.6) : pick(PAVE, 0.75 + ((x + y) & 1) * 0.12 + (y < 3 ? 0.1 : 0)));
// the seal: black metal with a burning line through it
block('martian_seal', (x, y) => { const d = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5)), e = Math.abs(x - 7.5) + Math.abs(y - 7.5); return d > 7 ? hex('#0E090C') : Math.abs(e - 6) < 0.6 ? pick(FIRE, 0.55 + hash(x, y, 4) * 0.2) : e < 1.6 ? pick(FIRE, 0.85) : pick(['#1A1216', '#261A1E', '#34242A', '#463238'], 0.25 + (x === 1 || y === 1 ? 0.4 : 0) + (e < 6 ? 0.18 : 0) + hash(x, y, 71) * 0.3); });

// ------------------------------------------------------------------ food
art('item/bloodroot', [E, '....d....d......', '...dcd..dcd.....', '....cbddbc......', '.....bccb.d.....', '......bb.dcd....', '.....kttkbc.....', '....kteettk.....', '...kteedettk....', '...ktedeettk....', '...kttettttk....', '....kttettk.....', '.....kttkk......', '......ktk.......', '.......kk.......', E], P);
art('item/dust_bread', [E, E, E, E, '......oooooo....', '....oobccdcboo..', '..oobcrdccrdcbo.', '.obccdccrdcccbo.', '.obrdccdccbbbao.', '.obccrdccbbbaao.', '.oabcccbbbaaao..', '..oaabbbaaaoo...', '...ooaaaooo.....', '.....ooo........', E, E], { o: '#4A2412', a: '#93512A', b: '#BC7440', c: '#DB9C62', d: '#F2C48C', r: '#A82B22' });
art('item/fire_skewer', [E, '............oo..', '...........odwo.', '.........ooecwo.', '........oedco...', '.......oecdbo...', '......ogocbo....', '.....oegbgo.....', '....oedcoo......', '...oecdbo.......', '...odcbo........', '..owobo.........', '.owoo...........', '.wo.............', E, E], { o: '#34120E', w: '#C9A678', b: '#7E2A18', c: '#B4461F', d: '#E0742F', e: '#FFB25A', g: '#7F9A3C' });
art('item/bloodroot_stew', [E, E, E, '......oooo......', '...ooodcedooo...', '..odccedcccdco..', '.owcdcceecdcdwo.', '.obwwcdccdcwwbo.', '.obbwwwwwwwwbbo.', '.oabbbbbbbbbbao.', '..oaabbbbbbaao..', '...oaaabbaaao...', '....ooaaaaoo....', '......oooo......', E, E], { o: '#2E1712', w: '#C08A60', a: '#5C3524', b: '#8A5638', c: '#AD2A30', d: '#DE4B3C', e: '#FFB070' });

// ================================================================== models
const json = (p, o) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, JSON.stringify(o, null, 2) + '\n'); };
const model = (n, o) => json(path.join(A, 'models/block', n + '.json'), o), item = (n, o) => json(path.join(A, 'models/item', n + '.json'), o), state = (n, o) => json(path.join(A, 'blockstates', n + '.json'), o);
const B = n => NS + 'block/' + n, one = (n, m = n) => state(n, { variants: { '': { model: B(m) } } }), itemOf = (n, m = n) => item(n, { parent: B(m) }), flat = (n, t) => item(n, { parent: 'minecraft:item/generated', textures: { layer0: t } });
const loot = (n, pools) => json(path.join(D, 'loot_table/blocks', n + '.json'), { type: 'minecraft:block', pools }), safe = [{ condition: 'minecraft:survives_explosion' }];
const self = n => loot(n, [{ rolls: 1, entries: [{ type: 'minecraft:item', name: NS + n }], conditions: safe }]);
const box = (from, to, tex, extra = {}) => { const { uv, faces = ['north', 'south', 'east', 'west', 'up', 'down'], ...rest } = extra; return { from, to, ...rest, faces: Object.fromEntries(faces.map(f => [f, { texture: tex, ...(uv && uv[f] ? { uv: uv[f] } : {}) }])) }; };
for (const n of ['ares_bricks', 'ares_paving', 'ares_glyphs', 'ember_window', 'heart_crystal', 'mural_champion', 'mural_beast', 'mural_chains', 'ares_cloth', 'red_soil']) { model(n, { parent: 'minecraft:block/cube_all', textures: { all: B(n) } }); one(n); itemOf(n); self(n); }
model('martian_seal', { parent: 'minecraft:block/cube_all', textures: { all: B('martian_seal') } }); one('martian_seal'); itemOf('martian_seal');
model('ares_pillar', { parent: 'minecraft:block/cube_column', textures: { end: B('ares_pillar_top'), side: B('ares_pillar') } });
state('ares_pillar', { variants: { 'axis=y': { model: B('ares_pillar') }, 'axis=z': { model: B('ares_pillar'), x: 90 }, 'axis=x': { model: B('ares_pillar'), x: 90, y: 90 } } }); itemOf('ares_pillar'); self('ares_pillar');
for (const [k, full] of [['ares_brick', 'ares_bricks'], ['ares_paving', 'ares_paving']]) {
  const t = { bottom: B(full), top: B(full), side: B(full) };
  for (const [n, p] of [['slab', 'slab'], ['slab_top', 'slab_top'], ['stairs', 'stairs'], ['stairs_inner', 'inner_stairs'], ['stairs_outer', 'outer_stairs']]) model(`${k}_${n}`, { parent: 'minecraft:block/' + p, textures: t });
  for (const q of ['slab', 'stairs']) fs.writeFileSync(path.join(A, 'blockstates', `${k}_${q}.json`), fs.readFileSync(path.join(A, 'blockstates', `moon_rock_${q}.json`), 'utf8').replace(/moon_rock_(slab|stairs)/g, '@_$1').replace(/moon_rock/g, full).replace(/@/g, k).replace(/\r\n/g, '\n'));
  itemOf(k + '_slab'); itemOf(k + '_stairs'); self(k + '_stairs');
  loot(k + '_slab', [{ rolls: 1, entries: [{ type: 'minecraft:item', name: NS + k + '_slab', functions: [{ function: 'minecraft:set_count', count: 2, conditions: [{ condition: 'minecraft:block_state_property', block: NS + k + '_slab', properties: { type: 'double' } }] }, { function: 'minecraft:explosion_decay' }] }] }]);
}
for (const [n, p] of [['post', 'template_wall_post'], ['side', 'template_wall_side'], ['side_tall', 'template_wall_side_tall'], ['inventory', 'wall_inventory']]) model('ares_brick_wall_' + n, { parent: 'minecraft:block/' + p, textures: { wall: B('ares_bricks') } });
state('ares_brick_wall', { multipart: [{ when: { up: 'true' }, apply: { model: B('ares_brick_wall_post') } }, ...['north', 'east', 'south', 'west'].flatMap((d, i) => [['low', 'side'], ['tall', 'side_tall']].map(([h, m]) => ({ when: { [d]: h }, apply: { model: B('ares_brick_wall_' + m), y: i * 90, uvlock: true } })))] });
itemOf('ares_brick_wall', 'ares_brick_wall_inventory'); self('ares_brick_wall');
{ const cage = y => [box([5, y + 1, 5], [11, y + 8, 11], '#c', { shade: false }), box([4, y, 4], [12, y + 1.2, 12], '#w'), box([4, y + 8, 4], [12, y + 9, 12], '#w'), box([6, y + 9, 6], [10, y + 10, 10], '#w'), ...[[4.2, 4.2], [10.8, 4.2], [4.2, 10.8], [10.8, 10.8]].map(([x, z]) => box([x, y + 1, z], [x + 1, y + 8, z + 1], '#w', { faces: ['north', 'south', 'east', 'west'] }))], t = { particle: B('ares_bronze'), c: B('martian_lantern'), w: B('ares_bronze') };
  model('martian_lantern', { parent: 'minecraft:block/block', ambientocclusion: false, textures: t, elements: cage(0) }); model('martian_lantern_hanging', { parent: 'minecraft:block/block', ambientocclusion: false, textures: t, elements: [...cage(1), box([7.2, 11, 7.2], [8.8, 16, 8.8], '#w')] });
  state('martian_lantern', { variants: { 'hanging=false': { model: B('martian_lantern') }, 'hanging=true': { model: B('martian_lantern_hanging') } } }); itemOf('martian_lantern'); self('martian_lantern'); }
for (let i = 0; i < 3; i++) model('ares_banner_' + i, { ambientocclusion: false, textures: { particle: B('ares_cloth'), b: B('ares_banner_' + i), w: B('ares_bronze') }, elements: [{ from: [0, 0, 15], to: [16, 16, 15], faces: { north: { texture: '#b', uv: [0, 0, 16, 16] }, south: { texture: '#b', uv: [16, 0, 0, 16] } } }, ...(i ? [] : [box([-0.5, 13.5, 14.2], [16.5, 15.5, 15.8], '#w')])] });
state('ares_banner', { variants: Object.fromEntries(['north', 'east', 'south', 'west'].flatMap((f, y) => [0, 1, 2].map(i => [`facing=${f},part=${i}`, { model: B('ares_banner_' + i), y: y * 90 }]))) }); flat('ares_banner', B('ares_banner_1')); self('ares_banner');
for (let i = 0; i < 4; i++) model('bloodroot_' + i, { parent: 'minecraft:block/crop', textures: { crop: B('bloodroot_' + i) } });
state('bloodroot', { variants: Object.fromEntries([0, 0, 1, 1, 2, 2, 2, 3].map((m, a) => ['age=' + a, { model: B('bloodroot_' + m) }])) });
loot('bloodroot', [{ rolls: 1, entries: [{ type: 'minecraft:item', name: NS + 'bloodroot' }] }, { rolls: 1, conditions: [{ condition: 'minecraft:block_state_property', block: NS + 'bloodroot', properties: { age: '7' } }], entries: [{ type: 'minecraft:item', name: NS + 'bloodroot', functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min: 1, max: 3 } }] }] }]);
model('scarlet_fern', { parent: 'minecraft:block/cross', textures: { cross: B('scarlet_fern') } }); one('scarlet_fern'); flat('scarlet_fern', B('scarlet_fern')); self('scarlet_fern');
model('war_drum', { parent: 'minecraft:block/block', textures: { particle: B('war_drum_side'), t: B('war_drum_top'), s: B('war_drum_side') }, elements: [{ from: [1, 0, 1], to: [15, 14, 15], faces: { ...Object.fromEntries(['north', 'south', 'east', 'west'].map(f => [f, { texture: '#s', uv: [0, 0, 16, 16] }])), up: { texture: '#t', uv: [0, 0, 16, 16] }, down: { texture: '#t', uv: [0, 0, 16, 16] } } }] }); one('war_drum'); itemOf('war_drum'); self('war_drum');
const mat = { particle: B('martian_mat'), m: B('martian_mat'), p: B('martian_pillow') }, pad = box([1, 0, 0], [15, 2, 16], '#m', { uv: { up: [0, 1, 16, 16] } });
model('martian_mat', { parent: 'minecraft:block/block', textures: mat, elements: [pad] }); model('martian_mat_head', { parent: 'minecraft:block/block', textures: mat, elements: [pad, box([2.5, 2, 1], [13.5, 4, 6], '#p')] });
state('martian_mat', { variants: Object.fromEntries(['north', 'east', 'south', 'west'].flatMap((f, i) => [false, true].map(h => [`facing=${f},head=${h}`, { model: B('martian_mat' + (h ? '_head' : '')), y: i * 90 }]))) }); itemOf('martian_mat', 'martian_mat_head'); self('martian_mat');
for (const n of ['bloodroot', 'dust_bread', 'bloodroot_stew']) flat(n, NS + 'item/' + n);
item('fire_skewer', { parent: 'minecraft:item/handheld', textures: { layer0: NS + 'item/fire_skewer' } });

// ================================================================== tags, recipes
const tag = (file, values) => { let o = { replace: false, values: [] }, eol = '\n'; if (fs.existsSync(file)) { const s = fs.readFileSync(file, 'utf8'); if (s.includes('\r\n')) eol = '\r\n'; o = JSON.parse(s); } for (const v of values) if (!o.values.some(x => JSON.stringify(x) === JSON.stringify(v))) o.values.push(v); fs.mkdirSync(path.dirname(file), { recursive: true }); fs.writeFileSync(file, (JSON.stringify(o, null, 2) + '\n').replace(/\n/g, eol)); };
const mc = (t, ...v) => tag(path.join(R, 'data/minecraft/tags', t + '.json'), v.map(x => NS + x));
mc('block/mineable/pickaxe', 'ares_bricks', 'ares_brick_slab', 'ares_brick_stairs', 'ares_brick_wall', 'ares_paving', 'ares_paving_slab', 'ares_paving_stairs', 'ares_pillar', 'ares_glyphs', 'martian_lantern', 'heart_crystal', 'mural_champion', 'mural_beast', 'mural_chains');
mc('block/mineable/shovel', 'red_soil'); mc('block/mineable/axe', 'war_drum'); mc('block/crops', 'bloodroot');
for (const k of ['block', 'item']) { mc(k + '/walls', 'ares_brick_wall'); mc(k + '/slabs', 'ares_brick_slab', 'ares_paving_slab'); mc(k + '/stairs', 'ares_brick_stairs', 'ares_paving_stairs'); }
tag(path.join(D, 'tags/worldgen/biome/space/martian_city.json'), [NS + 'mars']);
tag(path.join(D, 'tags/worldgen/structure/locator/tier3.json'), [NS + 'martian_city']);
json(path.join(D, 'worldgen/structure/martian_city.json'), { type: NS + 'martian_city', biomes: '#projecthero:space/martian_city', step: 'underground_structures', spawn_overrides: {} });
const recipe = (n, o) => json(path.join(D, 'recipe', n + '.json'), o), I = n => ({ item: n.includes(':') ? n : NS + n });
const shaped = (n, pattern, key, count = 1) => recipe(n, { type: 'minecraft:crafting_shaped', category: 'building', pattern, key: Object.fromEntries(Object.entries(key).map(([k, v]) => [k, I(v)])), result: { id: NS + n, count } });
const loose = (n, list, count = 1) => recipe(n, { type: 'minecraft:crafting_shapeless', category: 'misc', ingredients: list.map(I), result: { id: NS + n, count } });
shaped('ares_bricks', ['bs', 'sb'], { b: 'martian_rock_bricks', s: 'scorched_rock' }, 4); shaped('ares_paving', ['bs', 'sb'], { b: 'polished_martian_rock', s: 'scorched_rock' }, 4);
for (const [k, f] of [['ares_brick', 'ares_bricks'], ['ares_paving', 'ares_paving']]) { shaped(k + '_slab', ['###'], { '#': f }, 6); shaped(k + '_stairs', ['#  ', '## ', '###'], { '#': f }, 4); }
shaped('ares_brick_wall', ['###', '###'], { '#': 'ares_bricks' }, 6); shaped('ares_pillar', ['#', '#'], { '#': 'ares_bricks' }, 2);
shaped('ares_glyphs', [' # ', '#g#', ' # '], { '#': 'ares_bricks', g: 'minecraft:glowstone_dust' }, 4); shaped('ember_window', ['g#g', '#g#'], { '#': 'ares_bricks', g: 'minecraft:orange_stained_glass' }, 4);
shaped('martian_lantern', ['c', 'a', 'c'], { c: 'minecraft:copper_ingot', a: 'canyon_crystal' }, 2); shaped('war_drum', ['lll', 'p p', 'ppp'], { l: 'minecraft:leather', p: 'minecraft:red_terracotta' });
shaped('ares_cloth', [' g ', '#r#', ' # '], { g: 'minecraft:gold_nugget', r: 'bloodroot', '#': 'minecraft:red_wool' }, 3); shaped('ares_banner', ['s', 'c', 'c'], { s: 'minecraft:stick', c: 'ares_cloth' }, 3); shaped('martian_mat', ['cc'], { c: 'ares_cloth' });
loose('red_soil', ['martian_sand', 'martian_sand', 'minecraft:bone_meal', 'minecraft:dirt'], 4); shaped('dust_bread', ['bwb'], { b: 'bloodroot', w: 'minecraft:wheat' }, 2);
loose('bloodroot_stew', ['bloodroot', 'bloodroot', 'bloodroot', 'minecraft:bowl']); loose('fire_skewer', ['minecraft:cooked_beef', 'bloodroot', 'minecraft:blaze_powder', 'minecraft:stick']);

// ================================================================== chests
const e = (name, weight, min = 1, max = min) => ({ type: 'minecraft:item', name: name.includes(':') ? name : NS + name, weight, functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } }] });
const chest = (n, ...pools) => json(path.join(D, 'loot_table/chests', n + '.json'), { type: 'minecraft:chest', pools: pools.map(([min, max, ...entries]) => ({ rolls: { type: 'minecraft:uniform', min, max }, entries })) });
chest('mars_city_home', [2, 5, e('bloodroot', 14, 2, 6), e('dust_bread', 10, 1, 3), e('fire_skewer', 6, 1, 2), e('ares_cloth', 6, 1, 3), e('minecraft:gold_nugget', 10, 3, 9), e('minecraft:string', 6, 1, 4), e('martian_iron_ingot', 4, 1, 2), e('ares_crystal', 2), e('minecraft:bowl', 4, 1, 2)]);
chest('mars_city_smithy', [3, 6, e('martian_iron_ingot', 14, 1, 4), e('raw_martian_iron', 10, 2, 5), e('raw_crimsonite', 5, 1, 2), e('minecraft:coal', 10, 3, 8), e('minecraft:gold_ingot', 6, 1, 3), e('minecraft:iron_ingot', 8, 2, 5), e('crimsonite_ingot', 1), e('minecraft:lava_bucket', 2)]);
chest('mars_city_temple', [3, 6, e('ares_crystal', 10, 1, 3), e('minecraft:gold_ingot', 10, 2, 5), e('minecraft:experience_bottle', 8, 2, 6), e('ares_banner', 5, 2, 4), e('crimsonite_ingot', 3), e('minecraft:golden_apple', 4), e('minecraft:diamond', 4, 1, 2), e('heart_crystal', 3)]);
chest('mars_vault', [4, 7, e('ares_crystal', 12, 2, 5), e('crimsonite_ingot', 7, 1, 2), e('raw_crimsonite', 8, 1, 4), e('minecraft:diamond', 8, 1, 4), e('minecraft:gold_block', 5, 1, 2), e('minecraft:golden_apple', 6, 1, 2), e('minecraft:experience_bottle', 8, 4, 10), e('heart_crystal', 4, 1, 2)], [1, 1, e('minecraft:enchanted_golden_apple', 1), e('minecraft:netherite_scrap', 3, 1, 2), e('crimsonite_ingot', 6, 2, 3), e('minecraft:totem_of_undying', 1)]);

if (process.env.PREVIEW) { const L = ['ares_bricks', 'ares_paving', 'ares_pillar', 'ares_pillar_top', 'ares_glyphs', 'ember_window', 'heart_crystal', 'martian_lantern', 'mural_champion', 'mural_beast', 'mural_chains', 'ares_cloth', 'ares_banner_0', 'ares_banner_1', 'ares_banner_2', 'red_soil', 'bloodroot_1', 'bloodroot_2', 'bloodroot_3', 'scarlet_fern', 'war_drum_top', 'war_drum_side', 'martian_mat', 'martian_seal', '../item/bloodroot', '../item/dust_bread', '../item/fire_skewer', '../item/bloodroot_stew'], PNG = require('../pnglib.js'), S = 6, m = img(7 * 17 * S, 4 * 17 * S);
  fill(m, () => [70, 70, 78]); L.forEach((n, i) => { const t = PNG.read(path.join(A, 'textures/block', n + '.png')), w = t.W || t.width || t.w, px = t.px || t.data; for (let y = 0; y < 16 * S; y++) for (let x = 0; x < 16 * S; x++) { const o = ((y / S | 0) * w + (x / S | 0)) * 4; if (px[o + 3]) set(m, (i % 7) * 17 * S + x, (i / 7 | 0) * 17 * S + y, [px[o], px[o + 1], px[o + 2]]); } }); PNG.write(path.join(process.env.PREVIEW, 'mars_blocks.png'), m.W, m.H, m.px); }
