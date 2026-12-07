// v0.18.2 Eclipse Toad: every model, texture, animation, block / item json, recipe and loot table. node scratchpad/eclipse_toad_v0182_assets.js [preview.png]
// The body is concepts_moon_boss/m3_toad.js (the approved concept), the clips eclipse_toad_v0182_clips.js, the sounds eclipse_toad_v0182_sounds.js.
'use strict';
const fs = require('fs'), path = require('path');
const { Beast, RAMP, shot, orbit, L, encodePng } = require('./concepts_moon_boss/kit.js'), K = require('./eclipse_toad_v0182_clips.js'), T = require('./concepts_moon_boss/m3_toad.js');
const RES = path.join(__dirname, '../src/main/resources'), A = path.join(RES, 'assets/projecthero'), D = path.join(RES, 'data/projecthero');
const put = (f, d) => { fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, d); };
const json = (f, o, mini) => put(f, JSON.stringify(o, null, mini ? 0 : 2) + '\n');
function model(M, id, anim) { json(`${A}/geo/${id}.geo.json`, M.geoJson('geometry.' + id), 1); put(`${A}/textures/entity/${id}.png`, encodePng(M.TW, M.TH, M.tex)); put(`${A}/textures/entity/${id}_glowmask.png`, encodePng(M.TW, M.TH, M.glow)); json(`${A}/animations/${id}.animation.json`, anim, 1); console.log(id, M.cubes().length, 'cubes', M.TW + 'x' + M.TH, JSON.stringify(M.report)); }
model(T, 'eclipse_toad', K.bake(T));

// ================================================================ the heart: hangs from the stomach's roof by its own vessels
const H = new Beast('toad_heart'); H.k = 1 / 6;
H.bone('root', null, [0, 0, 0]); H.bone('heart', 'root', [0, 30, 0]); H.bone('atria', 'heart', [0, 22, 0]); H.bone('vent', 'heart', [0, 14, 0]);
const h = (b, c, s, o) => H.b(b, c, s, (o && o.mat) || 'flesh', Object.assign({ ridge: 13 }, o));
h('vent', [0, 11, 0], [17, 13, 14], { r: [4, 10, -12], tone: 0.6 }); h('vent', [3, 4, -1], [12, 10, 10], { r: [6, 14, -18], tone: 0.2 }); h('vent', [5.5, -1, -1.5], [7, 6, 6], { r: [8, 10, -24], tone: -0.2 });
h('vent', [-6, 10, -4], [9, 12, 9], { r: [-4, -16, 10], tone: 1 }); h('atria', [-7, 20, 1], [11, 9, 11], { r: [0, 14, 16], tone: 0.2 }); h('atria', [7, 20, 0], [12, 10, 12], { r: [0, -10, -14], tone: 0.4 }); h('atria', [0, 21, -4], [9, 8, 9], { r: [10, 0, 6], tone: 1 });
// vessels
for (const [a, z, w, t] of [[[-3, 24, 0], [-5, 35, 1], 6, 0.4], [[-5, 34, 1], [-2, 48, 2], 5.5, 0], [[4, 23, 1], [8, 33, -1], 5, 0.8], [[8, 32, -1], [7, 48, 2], 4.5, 0.4], [[-10, 21, 3], [-15, 31, 5], 3.5, -0.2], [[-15, 30, 5], [-14, 47, 4], 3, -0.4], [[0, 23, 5], [1, 47, 7], 4, -0.6]]) H.limb('heart', a, z, [w, w], 'flesh', { tone: t, over: 0.5, ridge: 8 });
// the coronary veins carry what it ate: the same light as its eyes
for (const [c, s, r] of [[[-2, 15, -8.6], [1.5, 10, 2], [4, 8, 24]], [[1.6, 7, -8], [1.5, 9, 2], [6, 12, -22]], [[-7, 8, -9], [1.5, 8, 1.5], [-4, -16, -14]], [[8.4, 12, -5.6], [1.5, 9, 2], [0, -20, -30]], [[5, 1, -6.6], [1.5, 6, 2], [8, 10, -34]], [[7.6, 12, 5.4], [2, 10, 2], [0, 10, -18]], [[-4, 11, 7.2], [2, 11, 2], [0, 0, 20]]]) { const q = [0.7, s[1] * 0.62, s[2]]; H.b('vent', c, q, 'eye', { r, pupil: 0 }); H.b('vent', [c[0] + (c[0] > 0 ? -1.6 : 1.6), c[1] - s[1] * 0.34, c[2] * 0.9], [0.6, s[1] * 0.45, s[2]], 'eye', { r: [r[0], r[1], r[2] * -0.8 + 14], pupil: 0 }); }
H.finish({});
const beat = (n, big) => { const B = { vent: {}, atria: {}, heart: {} }; for (let t = 0; t <= n; t += 2) { const p = t / n, a = Math.exp(-(((p - 0.14) / 0.07) ** 2)), v = Math.exp(-(((p - 0.36) / 0.09) ** 2)), R = x => Math.round(x * 1000) / 1000, k = (t / 20).toFixed(2); B.atria[k] = [1 + big * a, 1 - big * 0.6 * a, 1 + big * a].map(R); B.vent[k] = [1 + big * 1.25 * v, 1 - big * 0.7 * v, 1 + big * 1.25 * v].map(R); B.heart[k] = [R(6 * big * v), 0, R(14 * big * Math.sin(p * Math.PI * 2))]; } return { loop: true, animation_length: n / 20, bones: { vent: { scale: B.vent }, atria: { scale: B.atria }, heart: { rotation: B.heart } } }; };
model(H, 'toad_heart', { format_version: '1.8.0', animations: { 'animation.toad_heart.beat': beat(30, 0.11), 'animation.toad_heart.panic': beat(14, 0.16) } });

// ================================================================ 16 px block / item textures: the toad's own ramps, drawn stroke by stroke
class Px {
	constructor(w, hh, ramp, base) { this.w = w; this.h = hh; this.r = ramp; this.v = new Float32Array(w * hh).fill(base); this.c = {}; this.s = L.seeded(ramp.length + w * 7 + base * 31 | 0); }
	at(x, y) { return (Math.floor(y + this.h * 4) % this.h) * this.w + Math.floor(x + this.w * 4) % this.w; }
	add(x, y, d) { this.v[this.at(x, y)] += d; return this; } set(x, y, v) { this.v[this.at(x, y)] = v; return this; } col(x, y, c) { this.c[this.at(x, y)] = c; return this; }
	// a fold: dark line, lit lip under it
	fold(x, y, len, bow, d = 1.6, vert = 0) { for (let i = 0; i < len; i++) { const b = Math.round(Math.sin(i / len * Math.PI) * bow), p = vert ? [x + b, y + i] : [x + i, y + b]; this.add(p[0], p[1], -d); this.add(p[0] + (vert ? 1 : 0), p[1] + (vert ? 0 : 1), d * 0.6); } return this; }
	save(f) { const b = Buffer.alloc(this.w * this.h * 4); for (let i = 0; i < this.v.length; i++) { const c = this.c[i] || RAMP[this.r][Math.max(0, Math.min(8, Math.round(this.v[i])))]; b[i * 4] = c[0]; b[i * 4 + 1] = c[1]; b[i * 4 + 2] = c[2]; b[i * 4 + 3] = c[3] == null ? 255 : c[3]; } put(`${A}/textures/${f}.png`, encodePng(this.w, this.h, b)); return this; }
}
const AMB = [[96, 52, 18], [150, 88, 26], [214, 140, 48], [255, 200, 96], [255, 240, 190]];
// the stomach, 32 px and seamless: wet lumps between dark creases with pale veins, muscle cords, and bile with a skin of bubbles
const cell = (x, y, n, seed, sx = 1) => { let a = 9, b = 9, id = 0; for (let j = -1; j <= n; j++) for (let i = -1; i <= n; i++) { const r = L.seeded(((i + n) % n) * 31 + ((j + n) % n) * 57 + seed), px = (i + 0.15 + 0.7 * r()) / n, py = (j + 0.15 + 0.7 * r()) / n, d = Math.hypot((x - px) * sx, y - py) * n; if (d < a) { b = a; a = d; id = r(); } else if (d < b) b = d; } return [a, b - a, id]; };
const tile = (f, fn) => { const p = new Px(32, 32, 'flesh', 4); for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) { const q = fn((x + 0.5) / 32, (y + 0.5) / 32, x, y); Array.isArray(q) ? p.col(x, y, q) : p.set(x, y, q); } p.save(f); };
tile('block/toad_flesh', (u, v) => { const w = u + 0.05 * Math.sin(v * 12.566), [a, e, id] = cell(w, v, 2, 5), [, e2] = cell(u, v, 3, 77); return e < 0.07 ? 3 : e2 < 0.06 && id > 0.3 ? 5.6 : 4 + 0.7 * Math.sin((w * 3 + v) * 6.283) * (0.4 + id * 0.6) + (a < 0.3 ? 0.6 : 0); });
tile('block/toad_flesh_fold', (u, v, x) => { const w = u + 0.03 * Math.sin(v * Math.PI * 2), k = (w * 4 + 4) % 1; return 3.2 + 3.2 * Math.sin(k * Math.PI) + (k > 0.55 && k < 0.72 ? 0.9 : 0) + (Math.sin(v * Math.PI * 8 + Math.floor(w * 4) * 2) > 0.93 ? -0.9 : 0); });
tile('block/toad_bile', (u, v) => { const n = Math.sin((u + 0.12 * Math.sin(v * 6.283)) * 6.283) + Math.sin((v * 2 + 0.2 * Math.sin(u * 6.283)) * 6.283) * 0.6, [a, , id] = cell(u, v, 4, 19), r = id > 0.55 ? 0.1 + id * 0.22 : 0; return r && a < r ? AMB[a > r - 0.09 ? 3 : a < 0.07 ? 4 : 2] : n > 0.75 ? AMB[2] : n > -0.4 ? [184, 114, 36] : AMB[1]; });
new Px(16, 16, 'hide', 5).fold(0, 2, 10, 1).fold(11, 3, 6, -1).fold(4, 6, 9, 1).fold(0, 9, 7, -1).fold(9, 10, 7, 1).fold(2, 13, 11, 1).add(7, 1, 1).add(14, 7, 1).add(3, 11, 1).save('block/eclipse_toad_trophy_hide');
{ const p = new Px(16, 16, 'flesh', 1), X = [0, 3, 6, 8, 11, 14, 16], U = [4, 6, 2, 5, 4, 6], B = [5, 3, 6, 4, 6, 3]; for (let i = 0; i < 6; i++) for (let x = X[i]; x < X[i + 1]; x++) { const e = x === X[i + 1] - 1 ? -2 : x === X[i] ? 0.6 : 0; for (let y = 1; y < 1 + U[i]; y++) p.col(x, y, RAMP.bone[Math.round(6 + e - (y < 2 ? 2 : 0))]); for (let y = 15 - B[i]; y < 15; y++) p.col(x, y, RAMP.bone[Math.round(6 + e - (y > 13 ? 2 : 0))]); } p.save('block/eclipse_toad_trophy_teeth'); }
{ const p = new Px(16, 16, 'horn', 0); for (let x = 0; x < 16; x++) for (let y = 0; y < 16; y++) p.col(x, y, x < 2 || x > 13 ? [214, 140, 48] : x < 4 || x > 11 ? [255, 226, 132] : [255, 250, 214]); p.save('block/eclipse_toad_trophy_eye'); }
new Px(16, 16, 'crust', 5).fold(1, 4, 6, 1).fold(9, 11, 6, -1).add(10, 3, -2).add(11, 3, -2).add(12, 4, -2).add(9, 4, -2).add(9, 5, -1).add(12, 5, 1).add(11, 6, 1).add(10, 6, 1).add(3, 9, -1.5).add(4, 9, -1.5).add(4, 10, 1).save('block/eclipse_toad_trophy_crust');
// the tooth as an item: a flat worn slab with its root
const icon = (f, ramp, rows, pal) => { const p = new Px(16, 16, ramp, 0); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const q = (rows[y] || '')[x] || '.'; p.col(x, y, q === '.' ? [0, 0, 0, 0] : pal[q] || RAMP[ramp][+q]); } p.save(f); };
const root = { a: RAMP.flesh[2], b: RAMP.flesh[4], c: RAMP.flesh[6] };
icon('item/moon_eater_tooth', 'bone', ['', '.....11111......', '...1177888111...', '..167788777761..', '..178887776651..', '..178877766541..', '..167777665541..', '..167776665431..', '...16776655431..', '...1576653331...', '...146655331....', '....1a5b43a1....', '....aabcbba.....', '.....abcba......', '......aba.......', ''], root);
// the weapon's own sheet: tooth 0-15 x 0-15 of a 32 px texture, haft, wrap, band
{
	const p = new Px(32, 32, 'bone', 5); for (let y = 0; y < 20; y++) for (let x = 0; x < 20; x++) p.set(x, y, 6.4 - y * 0.12 + (x < 1 ? 1 : x > 18 ? -2 : 0)); p.fold(3, 2, 14, 3, 1.4, 1).fold(8, 5, 12, -2, 1.2, 1).fold(14, 1, 10, 2, 1.4, 1).fold(1, 11, 7, 1, 1).fold(11, 15, 7, 1, 1); for (let x = 0; x < 20; x++) p.set(x, 0, 8 - x % 3 * 0.6).set(x, 19, 2);
	for (let y = 20; y < 32; y++) for (let x = 0; x < 20; x++) p.col(x, y, RAMP.dark[Math.min(8, 2 + (x + y) % 4 + ((x + y) % 4 === 3 ? 1 : 0))]);   // hide wrap
	for (let y = 0; y < 16; y++) for (let x = 20; x < 32; x++) p.col(x, y, [[58, 66, 96], [86, 98, 136], [120, 136, 178], [168, 184, 218], [218, 230, 250]][y % 8 === 0 ? 4 : y % 8 === 7 ? 0 : 1 + ((x * 3 + y) % 7 < 2 ? 1 : 0) + (y % 8 < 3 ? 1 : 0)]);   // star alloy
	for (let y = 16; y < 32; y++) for (let x = 20; x < 32; x++) p.col(x, y, RAMP.horn[Math.max(0, Math.min(8, 4 + ((x - 20) % 6 < 2 ? 1 : (x - 20) % 6 > 4 ? -2 : 0) - (y % 9 === 4 ? 1 : 0)))]);   // haft
	p.save('item/moonbite');
}
const uvs = (u, faces) => Object.fromEntries((faces || ['north', 'south', 'east', 'west', 'up', 'down']).map(f => [f, { uv: u, texture: '#t' }]));
const el = (from, to, uv, rot, light) => ({ from, to, ...(rot ? { rotation: rot } : {}), ...(light ? { light_emission: light } : {}), faces: uvs(uv) });
const TOOTH = [0, 0, 10, 10], SIDE = [0, 1, 2, 9], WRAP = [0, 10, 3, 16], ALLOY = [10, 0, 16, 4], HAFT = [10, 8, 12, 16], rz = (angle, origin) => ({ angle, axis: 'z', origin });
const tooth = (f, t) => { const e = el(f, t, TOOTH); e.faces.east.uv = e.faces.west.uv = SIDE; e.faces.up.uv = [0, 0, 8, 2]; return e; };
json(`${A}/models/item/moonbite.json`, {
	textures: { t: 'projecthero:item/moonbite', particle: 'projecthero:item/moonbite' },
	elements: [
		el([7, -12, 7], [9, 14, 9], HAFT), el([6.7, -9, 6.7], [9.3, -1, 9.3], WRAP), el([6.4, -13.5, 6.4], [9.6, -11.5, 9.6], ALLOY), el([6.5, 8, 6.2], [9.5, 11, 9.8], ALLOY),
		tooth([1.5, 12, 5.5], [13, 27, 10.5]), tooth([2.2, 25.5, 6], [12, 30, 10]), tooth([0.2, 14, 6], [2.5, 25, 10]), el([0.8, 14.5, 5], [13.6, 17, 11], ALLOY), el([12, 18, 6.2], [14, 28, 9.8], TOOTH, rz(22.5, [13, 18, 8])),
		el([4.4, 10.6, 6], [10.6, 12.8, 10], [0, 10, 10, 11]),
	],
	display: {
		thirdperson_righthand: { rotation: [0, -90, 0], translation: [0, 7, 1], scale: [0.95, 0.95, 0.95] }, thirdperson_lefthand: { rotation: [0, 90, 0], translation: [0, 7, 1], scale: [0.95, 0.95, 0.95] },
		firstperson_righthand: { rotation: [0, -80, 12], translation: [1.5, 2.5, 0], scale: [0.36, 0.36, 0.36] }, firstperson_lefthand: { rotation: [0, 80, -12], translation: [1.5, 2.5, 0], scale: [0.36, 0.36, 0.36] },
		gui: { rotation: [18, -28, -42], translation: [-0.3, -0.3, 0], scale: [0.42, 0.42, 0.42] }, ground: { translation: [0, 3, 0], scale: [0.45, 0.45, 0.45] }, fixed: { rotation: [0, 180, 45], scale: [0.55, 0.55, 0.55] },
	},
});
json(`${A}/models/item/moon_eater_tooth.json`, { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/moon_eater_tooth' } });

// ================================================================ blocks
for (const b of ['toad_flesh', 'toad_flesh_fold']) { json(`${A}/models/block/${b}.json`, { parent: 'minecraft:block/cube_all', textures: { all: 'projecthero:block/' + b } }); json(`${A}/blockstates/${b}.json`, { variants: { '': b === 'toad_flesh' ? [0, 90, 180, 270].map(y => ({ model: 'projecthero:block/' + b, y })) : { model: 'projecthero:block/' + b } } }); }
json(`${A}/models/block/toad_bile.json`, { textures: { all: 'projecthero:block/toad_bile', particle: 'projecthero:block/toad_bile' }, elements: [{ from: [0, 0, 0], to: [16, 14, 16], light_emission: 15, faces: Object.fromEntries(['up', 'north', 'south', 'east', 'west', 'down'].map(f => [f, { texture: '#all', ...(f === 'down' ? { cullface: 'down' } : {}) }])) }] });
json(`${A}/blockstates/toad_bile.json`, { variants: { '': { model: 'projecthero:block/toad_bile' } } });
// the trophy: it, squatting on a cut slab, small enough for a shelf
const tb = (from, to, t, rot, o = {}) => ({ from, to, ...(rot ? { rotation: rot } : {}), ...(t === 'eye' ? { light_emission: 12, shade: false } : {}), faces: Object.fromEntries(['north', 'south', 'east', 'west', 'up', 'down'].map(f => { const z = [0, 1, 2].map(i => to[i] - from[i]), [w, hh] = /north|south/.test(f) ? [z[0], z[1]] : /east|west/.test(f) ? [z[2], z[1]] : [z[0], z[2]]; return [f, { uv: t === 'eye' ? [0, 0, 16, 2] : o.uv && f === 'north' ? o.uv : [0, 0, Math.min(16, w * 1.3), Math.min(16, hh * 1.3)], texture: '#' + (o.only && f !== 'north' ? o.only : t) }]; })) });
json(`${A}/models/block/eclipse_toad_trophy.json`, {
	ambientocclusion: false, textures: { hide: 'projecthero:block/eclipse_toad_trophy_hide', teeth: 'projecthero:block/eclipse_toad_trophy_teeth', eye: 'projecthero:block/eclipse_toad_trophy_eye', crust: 'projecthero:block/eclipse_toad_trophy_crust', base: 'projecthero:block/polished_shadow_rock', particle: 'projecthero:block/polished_shadow_rock' },
	elements: [
		tb([0.5, 0, 1], [15.5, 2, 15], 'base'), tb([3, 2, 5], [13, 8.6, 13.5], 'hide'), tb([4, 7, 7], [11.5, 9.6, 12.5], 'crust', rz(0, [8, 8, 8])), tb([5.5, 9.2, 8.2], [9, 10.2, 11.4], 'crust'),
		tb([2.6, 2.4, 2.4], [13.4, 4.6, 8], 'hide'), tb([3, 4, 2.9], [13, 6.6, 7], 'teeth', null, { uv: [0, 1, 16, 15], only: 'hide' }), tb([2.8, 6, 2.2], [13.2, 8.2, 8], 'hide'),
		tb([2.6, 8, 3.2], [7.8, 9.4, 7], 'hide', rz(-22.5, [7.8, 8, 5])), tb([8.2, 8, 3.2], [13.4, 9.4, 7], 'hide', rz(22.5, [8.2, 8, 5])), tb([3, 9.2, 2.9], [7.4, 9.7, 3.4], 'eye', rz(-22.5, [7.8, 8, 5])), tb([8.6, 9.2, 2.9], [13, 9.7, 3.4], 'eye', rz(22.5, [8.2, 8, 5])), tb([2.4, 9.6, 2.6], [7.8, 10.8, 7], 'hide', rz(-22.5, [7.8, 8, 5])), tb([8.2, 9.6, 2.6], [13.6, 10.8, 7], 'hide', rz(22.5, [8.2, 8, 5])), tb([2.2, 10.6, 3.6], [4, 12, 5.6], 'crust', rz(-22.5, [7.8, 8, 5])),
		tb([0.8, 3.4, 4.6], [3.4, 8, 8.6], 'hide'), tb([12.6, 3.4, 4.6], [15.2, 8, 8.6], 'hide'), tb([0.6, 2, 2.2], [3.2, 3.6, 6], 'hide'), tb([12.8, 2, 2.2], [15.4, 3.6, 6], 'hide'), tb([1.2, 2, 9.6], [4.2, 6.6, 14], 'hide'), tb([11.8, 2, 9.6], [14.8, 6.6, 14], 'hide'), tb([12.2, 7.4, 5], [15, 8.6, 8], 'crust'),
	],
	display: { gui: { rotation: [24, 215, 0], translation: [0, 2, 0], scale: [0.72, 0.72, 0.72] }, ground: { translation: [0, 3, 0], scale: [0.3, 0.3, 0.3] }, fixed: { rotation: [0, 180, 0], scale: [0.6, 0.6, 0.6] }, thirdperson_righthand: { rotation: [75, 45, 0], translation: [0, 2.5, 0], scale: [0.375, 0.375, 0.375] }, firstperson_righthand: { rotation: [0, 225, 0], translation: [0, 2, 0], scale: [0.42, 0.42, 0.42] }, firstperson_lefthand: { rotation: [0, 135, 0], translation: [0, 2, 0], scale: [0.42, 0.42, 0.42] } },
});
json(`${A}/models/item/eclipse_toad_trophy.json`, { parent: 'projecthero:block/eclipse_toad_trophy' });
json(`${A}/blockstates/eclipse_toad_trophy.json`, { variants: { 'facing=north': { model: 'projecthero:block/eclipse_toad_trophy' }, 'facing=east': { model: 'projecthero:block/eclipse_toad_trophy', y: 90 }, 'facing=south': { model: 'projecthero:block/eclipse_toad_trophy', y: 180 }, 'facing=west': { model: 'projecthero:block/eclipse_toad_trophy', y: 270 } } });
json(`${A}/models/item/eclipse_toad_spawn_egg.json`, { parent: 'minecraft:item/template_spawn_egg' });

// ================================================================ data
json(`${D}/loot_table/blocks/eclipse_toad_trophy.json`, { type: 'minecraft:block', pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: 'projecthero:eclipse_toad_trophy' }], conditions: [{ condition: 'minecraft:survives_explosion' }] }] });
const one = (name, min, max) => ({ rolls: 1, entries: [{ type: 'minecraft:item', name, functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } }] }] });
// rolled once for every fighter and handed to them
json(`${D}/loot_table/gameplay/eclipse_toad.json`, { type: 'minecraft:gift', pools: [one('projecthero:moon_eater_tooth', 1, 1), one('projecthero:eclipse_toad_trophy', 1, 1), one('projecthero:helium3_crystal', 24, 36), one('projecthero:blue_moon_shard', 8, 14), one('projecthero:star_alloy_ingot', 2, 4), one('minecraft:diamond', 3, 6)] });
json(`${D}/recipe/moonbite.json`, { type: 'minecraft:crafting_shaped', category: 'equipment', pattern: ['ATA', ' B ', ' B '], key: { T: { item: 'projecthero:moon_eater_tooth' }, A: { item: 'projecthero:star_alloy_ingot' }, B: { item: 'minecraft:bone' } }, result: { id: 'projecthero:moonbite', count: 1 } });

if (process.argv[2]) { const W = 700, HH = 560, cv = new L.Canvas(W * 2, HH); [20, 200].forEach((y, i) => cv.blit(shot({ W, H: HH, ss: 2, fov: 30, ground: false, items: [{ model: H, pose: {}, pos: [0, 0, 0] }], ...orbit([0, 3.4, 0], y, 4, 18) }), W, HH, i * W, 0)); cv.save(process.argv[2]); }
