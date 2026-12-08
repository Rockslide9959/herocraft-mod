// v0.18.2 Oxygen Filler: the block model (json elements + textures/block/oxygen_filler.png), its moving parts (a SpaceGearMesh) and the
// item icons of the suit. node scratchpad/space_gear_v0182/filler.js . Coordinates: pixels from the block's top centre, y down, front -z.
'use strict';
const fs = require('fs'), path = require('path');
const { Mesh, D, hash, render, sheet, kit } = require('./mesh.js');
const A = path.join(__dirname, '../../src/main/resources/assets/projecthero');
const mul = (c, k) => [c[0] * k, c[1] * k, c[2] * k];
const COPPER = [198, 112, 74], IRON = [158, 162, 166], TEAL = [58, 136, 128], ENAMEL = [218, 212, 198], DARK = [60, 63, 70];
let seed = 100;
function metal(c, o = {}) { const s = seed++; return (x, y, W, H) => { const d = o.deco && o.deco(x, y, W, H); if (d) return d; let k = 0.98 + (hash(x >> 1, y, s) - 0.5) * 0.06 - 0.1 * y / H; if (y === 0) k = 1.2; else if (x === 0) k *= 1.08; if (y === H - 1 && H > 2) k *= 0.72; else if (x === W - 1 && W > 2) k *= 0.82; if (o.rivet && W > 6 && H > 6 && (x === 2 || x === W - 3) && (y === 2 || y === H - 3)) return mul(c, 0.55); if (o.patina && hash(x >> 1, y >> 1, s + 9) > 0.93 && y > H * 0.4) return mul([96, 152, 132], k); return mul(c, k); }; }
const copper = o => metal(COPPER, { patina: true, ...o }), iron = o => metal(IRON, o), dark = o => metal(DARK, o), enamel = o => metal(ENAMEL, o), flat = c => () => c;

// ---- the static block
const B = new Mesh(256), boxes = [];
const add = (b, mat) => { boxes.push([b, B.quads.length]); B.box('b', b, mat); boxes[boxes.length - 1].push(typeof mat === 'function' ? 'nsewud' : [...'nsewud'].filter(k => mat[k] === undefined ? mat.all : mat[k]).join('')); };
add([-8, 14, -8, 8, 16, 8], { all: dark(), u: dark(), n: dark({ deco: (x, y, W) => y === 1 && x % 4 < 2 ? [214, 164, 60] : null }) });
const vents = (x, y, W, H) => x > 6 && x < W - 7 && y > 7 && y < 18 ? (y % 3 === 0 ? [140, 138, 130] : [44, 46, 52]) : null;
add([-7, 5.5, 1, 7, 14, 7], { all: enamel(), s: enamel({ rivet: true, deco: vents }), n: metal([112, 116, 120], { deco: (x, y, W, H) => (x % 7 === 3 ? [84, 88, 92] : null) }) });
for (const s of [-1, 1]) add(s < 0 ? [-8, 5.5, -7, -7, 14, 7.5] : [7, 5.5, -7, 8, 14, 7.5], { all: enamel(), [s < 0 ? 'w' : 'e']: enamel({ rivet: true, deco: (x, y, W, H) => y > H - 6 && y < H - 2 ? mul(TEAL, 1.05) : null }) });
add([-7, 13, -6.6, 7, 14, 1], { all: copper(), u: (x, y, W, H) => { const c = [0, 1, 2, 3].map(i => Math.round((1.9 + i * 3.4) * D)), r = Math.min(...c.map(v => Math.hypot(x + 0.5 - v, y + 0.5 - 8))); return r < 3.6 ? r < 2.3 ? [42, 44, 50] : mul(COPPER, 1.2) : mul([120, 124, 128], 0.95 + 0.1 * hash(x, y, 5)); } });
add([-7, 8.6, -6.7, 7, 9.5, -6.0], iron());
// the console: a round dial, a sight glass, a name plate
const face = (x, y, W, H) => {
	const px = (x + 0.5) / D - 7.5, py = (y + 0.5) / D + 1.5, r = Math.hypot(px + 4.5, py - 3.5); if (r < 2) { if (r > 1.6) return mul(COPPER, py < 3.5 ? 1.15 : 0.8); const a = Math.atan2(px + 4.5, -(py - 3.5)) * 180 / Math.PI; return r > 0.95 && Math.abs(a) > 100 && a < 0 ? [206, 72, 52] : [240, 234, 216]; }
	if (px > -1.1 && px < 6.6 && py > 2.4 && py < 4.6) return px < -0.5 || px > 6 || py < 2.9 || py > 4.1 ? mul(IRON, py < 2.9 ? 1.15 : 0.8) : [26, 34, 38]; return null; };
add([-7.5, 1.5, -3, 7.5, 5.5, 7.5], { all: enamel({ rivet: true }), n: enamel({ deco: face }), d: dark() });
add([-7.6, 1.2, -3.1, 7.6, 1.9, 7.6], { all: copper(), u: metal([206, 200, 186]) });
add([-5.9, 0.7, 0.6, 0.9, 1.3, 7.4], { all: copper(), u: (x, y, W, H) => { const e = Math.min(x, y, W - 1 - x, H - 1 - y); return e < 2 ? mul(COPPER, e ? 0.85 : 1.2) : [30, 32, 37]; } });
add([2.4, 0.2, 2.4, 5.6, 1.3, 5.6], { all: iron(), u: iron({ deco: (x, y, W, H) => Math.min(x, y, W - 1 - x, H - 1 - y) > 1 ? [34, 36, 40] : null }) });
add([2.6, 0.7, -1.9, 5.4, 1.3, 0.6], { all: dark(), u: flat([196, 60, 46]) });
// a pipe up the right side into the console
add([7.9, 3, 3, 8.0, 5.5, 5], { all: copper() });
{
	const els = [], F = { n: 'north', s: 'south', w: 'east', e: 'west', u: 'up', d: 'down' }, r = v => Math.round(v * 1e4) / 1e4;
	for (const [b, q0, faces] of boxes) { const f = {}; [...faces].forEach((k, i) => { const uv = B.quads[q0 + i].uv; f[F[k]] = { uv: [uv[0][0], uv[0][1], uv[2][0], uv[2][1]].map(v => r(v * 16)), texture: '#t', ...(k === 'u' ? { rotation: 180 } : {}) }; }); els.push({ from: [8 - b[3], 16 - b[4], 8 + b[2]].map(r), to: [8 - b[0], 16 - b[1], 8 + b[5]].map(r), faces: f }); }
	const J = (p, o) => { const f = path.join(A, '..', '..', p); fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, JSON.stringify(o, null, 2) + '\n'); };
	J('assets/projecthero/models/block/oxygen_filler.json', { parent: 'minecraft:block/block', ambientocclusion: false, textures: { t: 'projecthero:block/oxygen_filler', particle: 'minecraft:block/copper_block' }, elements: els });
	J('assets/projecthero/models/item/oxygen_filler.json', { parent: 'projecthero:block/oxygen_filler' });
	J('assets/projecthero/blockstates/oxygen_filler.json', { variants: Object.fromEntries([['north', 0], ['east', 90], ['south', 180], ['west', 270]].map(([d, y]) => ['facing=' + d, { model: 'projecthero:block/oxygen_filler', ...(y ? { y } : {}) }])) });
	fs.writeFileSync(path.join(A, 'textures/block/oxygen_filler.png'), kit.encode(256, 256, B.px));
	const keyed = (p, k) => ({ type: 'minecraft:crafting_shaped', category: k.cat, pattern: p, key: Object.fromEntries(Object.entries(k.key).map(([a, i]) => [a, i[0] === '#' ? { tag: i.slice(1) } : { item: i }])), result: { id: 'projecthero:' + k.out, count: 1 } });
	const I = 'minecraft:iron_ingot', C = 'minecraft:copper_ingot', R = 'minecraft:redstone', W = '#minecraft:wool', L = 'minecraft:leather';
	J('data/projecthero/recipe/space_suit_chestplate.json', keyed(['W W', 'CTC', 'IRI'], { cat: 'equipment', out: 'space_suit_chestplate', key: { W, C, T: 'projecthero:oxygen_tank', I, R } }));
	J('data/projecthero/recipe/space_suit_leggings.json', keyed(['WIW', 'L L', 'W W'], { cat: 'equipment', out: 'space_suit_leggings', key: { W, I, L } }));
	J('data/projecthero/recipe/space_suit_boots.json', keyed(['L L', 'CRC', 'I I'], { cat: 'equipment', out: 'space_suit_boots', key: { L, C, R, I } }));
	J('data/projecthero/recipe/oxygen_filler.json', keyed(['ICI', 'GPG', 'IRI'], { cat: 'misc', out: 'oxygen_filler', key: { I, C, G: 'minecraft:glass', P: 'minecraft:piston', R } }));
	J('data/projecthero/loot_table/blocks/oxygen_filler.json', { type: 'minecraft:block', pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: 'projecthero:oxygen_filler' }], conditions: [{ condition: 'minecraft:survives_explosion' }] }], random_sequence: 'projecthero:blocks/oxygen_filler' });
	for (const i of ['chestplate', 'leggings', 'boots']) J('assets/projecthero/models/item/space_suit_' + i + '.json', { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/space_suit_' + i } });
	// tags, added to without touching the rest
	const tag = (p, v) => { const f = path.join(A, '..', '..', 'data', p); let o = { replace: false, values: [] }; if (fs.existsSync(f)) o = JSON.parse(fs.readFileSync(f, 'utf8')); const n = v.filter(i => !o.values.includes(i)); if (n.length) { o.values.push(...n); J('data/' + p, o); } };
	tag('minecraft/tags/block/mineable/pickaxe.json', ['projecthero:oxygen_filler']); tag('minecraft/tags/item/chest_armor.json', ['projecthero:space_suit_chestplate']); tag('minecraft/tags/item/leg_armor.json', ['projecthero:space_suit_leggings']); tag('minecraft/tags/item/foot_armor.json', ['projecthero:space_suit_boots']);
	tag('minecraft/tags/item/freeze_immune_wearables.json', ['chestplate', 'leggings', 'boots'].map(i => 'projecthero:space_suit_' + i));
}

// ---- the moving parts
const M = new Mesh(64);
{
	const oct = (y, r) => [...Array(8)].map((_, i) => { const a = (i + 0.5) / 8 * Math.PI * 2 - Math.PI / 2; return [Math.cos(a) * r, y, -3 + Math.sin(a) * r]; }), t = metal(TEAL, { deco: (x, y) => y === 5 || y === 6 ? [230, 224, 206] : null });
	M.loft('tank', [oct(6.5, 0.7), oct(7.2, 1.4), oct(12.9, 1.4)], (i, r) => r ? t : metal(TEAL), { key: 'tank' }); M.loft('tank', [oct(5.5, 0.45), oct(6.6, 0.45)], iron(), { key: 'valve' });
	M.box('lamp', [-0.45, 5.15, -3.35, 0.45, 5.75, -2.75], flat([255, 255, 255]), { key: 'lamp' });
	for (let i = 0; i < 4; i++) { const a = i * Math.PI / 2, c = Math.cos(a), s = Math.sin(a), R = (x, y, z) => [x * c - z * s, y, x * s + z * c]; M.quad('fan', [R(-0.5, 0.75, 0.3), R(0.9, 0.45, 0.3), R(1.1, 0.45, 2.7), R(-0.7, 0.75, 2.7)], metal([186, 190, 194]), { key: 'blade' }); }
	M.box('fan', [-0.6, 0.2, -0.6, 0.6, 0.8, 0.6], copper());
	M.box('rod', [3.4, -1.2, 3.4, 4.6, 1.2, 4.6], iron()); M.box('rod', [3.0, -1.6, 3.0, 5.0, -0.9, 5.0], copper());
	M.box('needle', [-0.13, -1.25, -3.12, 0.13, 0.35, -3.04], { all: null, n: flat([150, 24, 18]) });
	M.box('sight', [0, 2.95, -3.06, 6.5, 4.05, -3.03], { all: null, n: (x, y, W, H) => y === 0 ? [206, 250, 252] : [86, 206, 220] });
}
M.save(path.join(A, 'textures/entity/oxygen_filler.png'), path.join(A, 'space_gear/oxygen_filler.json'));

// ---- item icons
const P = { o: [66, 58, 54], w: [238, 231, 214], v: [212, 203, 184], u: [176, 166, 148], k: [52, 54, 60], K: [84, 87, 94], c: [214, 128, 86], C: [150, 78, 50], t: [47, 118, 112], T: [70, 152, 142], l: [134, 88, 56], L: [92, 58, 38], g: [134, 190, 208, 150], G: [226, 246, 252, 200], y: [236, 184, 84], Y: [178, 116, 44], r: [255, 84, 56], s: [176, 180, 184], S: [118, 122, 128], b: [122, 236, 230], m: [255, 190, 90] };
const ICON = {
	space_helmet: ['............r...', '....oooooo..s...', '...owwttvvo.s...', '..oyyyyyyYYos...', '.oyGyyyyYYYYs...', '.occcccccCCkk...', '.ogGGggggggkCk..', '.ogGggggggGkck..', '.oGgggggggGkCk..', '.ogggggggGGkk...', '.oggggggGGgwo...', '.ogggggggggvo...', 'occccccccCCCCo..', 'oCCCCCCCCCCCCo..', '.okkkkkkkkkko...', '................'],
	space_suit_chestplate: ['................', '..oo..cccc..oo..', '.owwooCkkCoowvo.', 'owwwvlKwwKlvwvvo', 'owwvvlKwwKlvwvvo', 'owvoosssssSoovuo', 'ottoosyykkSoottoo'.slice(0, 16), 'okkoosykbkSookko', 'okkoossmbrSookko', 'owvoocccccCoovuo', 'occo.owwvvo.ocCo', 'ossooKwwvvvo.osSo'.slice(0, 16), '.oo.oKllcclo.oo.', '....oLLLCCLo....', '....owwvvvuo....', '.....oooooo.....'],
	space_suit_leggings: ['................', '...oooooooooo...', '..olllccccllLo..', '..okkkkkkkkkko..', '..owwwvvwwwvvo..', '..ottttTttttto..', '..lwwvoowwvvko..', '.llwwvoowwvvKo..', '.llllLoolllLKo..', '..olLLoolLLLo...', '..okkkookkkko...', '..owwvoowwvvo...', '..owvvoowvvuo...', '..owvuoowvuuo...', '...ooo..oooo....', '................'],
	space_suit_boots: ['................', '................', '................', '..occCo..occCo..', '..owwvo..owwvo..', '..owvvo..owvvo..', '..ollLo..ollLo..', '..owvuo..owvuo..', '.ollLLo.ollLLo..', 'occllLo.occlLLo.', 'occcLLoocccLLLo.', 'oCCCCLooCCCCLLo.', 'okrrrkookrrrkko.', 'okkkkkookkkkkko.', '.oooooo.oooooo..', '................'] };
const icons = [];
for (const [n, rows] of Object.entries(ICON)) { const px = Buffer.alloc(1024); rows.forEach((r, y) => [...r.slice(0, 16)].forEach((ch, x) => { const c = P[ch]; if (c) { const i = (y * 16 + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = c[3] || 255; } })); fs.writeFileSync(path.join(A, 'textures/item', n + '.png'), kit.encode(16, 16, px)); icons.push(kit.upscale({ w: 16, h: 16, px }, 16, true)); }

// the Oxygen Tank's icon in the cylinders' teal
{ const f = path.join(A, 'textures/item/oxygen_tank.png'), t = kit.decode(f); for (let i = 0; i < t.px.length; i += 4) { const c = { '61,143,224': [70, 152, 142], '42,100,168': [40, 104, 98] }[[...t.px.slice(i, i + 3)].join()]; if (c) c.forEach((v, j) => { t.px[i + j] = v; }); } fs.writeFileSync(f, kit.encode(t.w, t.h, t.px)); }

// ---- judge
const at = (x, y, z) => p => [p[0] + x, p[1] + y, p[2] + z], TB = { w: 256, h: 256, px: B.px }, TM = { w: 64, h: 64, px: M.px }, part = n => M.quads.filter(q => q.part === n);
const items = [{ tex: TB, quads: B.quads }, ...[0, 1, 2].map(i => ({ tex: TM, quads: part('tank'), m: at(-5.1 + i * 3.4, 0, 0) })), ...[0, 1, 2, 3].map(i => ({ tex: TM, quads: part('lamp'), m: at(-5.1 + i * 3.4, 0, 0) })), { tex: TM, quads: part('fan'), m: at(-2.5, 0, 4) }, { tex: TM, quads: part('rod') }, { tex: TM, quads: part('needle'), m: at(-4.5, 3.5, 0) }, { tex: TM, quads: part('sight'), m: p => [-0.5 + p[0] * 0.6, p[1], p[2]] }];
sheet(path.join(process.env.TMP, 'look_filler.png'), [[30, 25], [-35, 20], [160, 25]].map(([y, p]) => render(items, 460, 460, y, p, 18, 0, 7.5, [90, 110, 90])), 3);
sheet(path.join(process.env.TMP, 'look_icons.png'), icons, 4);
