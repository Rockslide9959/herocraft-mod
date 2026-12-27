// v0.18.11: Galactus' Helmet Crest, the trophy block: his helmet of galactus_kirby.js at a third of a block-pixel per model
// pixel, empty, with the "< >" horns (45 degrees: all a block model can turn). Same paint as the giant.
// node scratchpad/gen_galactus_crest.js   writes models/block/galactus_helmet_crest.json + textures/block/galactus_helmet_crest.png
'use strict';
const fs = require('fs'), path = require('path');
const L = require('./lib_concept_models.js'), K = require('./galactus_kirby.js');
const RES = path.join(__dirname, '..', 'src/main/resources/assets/projecthero');
const M = new L.Model('crest', { TW: 256, D: 2 });
M.bone('helmet', null, [0, 0, 0]);
const box = (x0, x1, y0, y1, z0, z1, p, k = {}, mat = 'k_pink', o = {}) => { const c = M.box('helmet', x0, y0, z0, x1, y1, z1, mat, Object.assign({ paint: p, seed: 3 }, o)); c.k = Object.assign({ p }, k); return c; };
const two = (x0, x1, ...r) => { box(x0, x1, ...r); box(-x1, -x0, ...r); };
box(-5.8, 5.8, 103, 112.6, -6.6, 6, 'ink', { ol: 'none' }, 'k_ink');       // nobody inside
box(-8.6, 8.6, 112.6, 119.2, -8.5, 9, 'dome', { ol: 'none' });
box(-9.4, 9.4, 118.6, 124.4, -8.0, 8.6, 'dome', { ol: 'tb' });
box(-7.9, 7.9, 118.8, 124.2, -8.7, 9.3, 'dome', { ol: 'tb' });
box(-7.6, 7.6, 124.2, 126, -7.6, 7.9, 'dome', { ol: 'tb' });
box(-5.7, 5.7, 125.9, 128.5, -7.8, 6.2, 'dome', { ol: 'tb' });
box(-2.4, 2.4, 128.3, 130.9, -8.3, 4.4, 'crown', { ol: 'tb' });
two(2.7, 5.3, 128.3, 129.6, -8.0, 2.6, 'crown', { ol: 'tb' });
box(-5.9, 5.9, 112.4, 125.98, -9.5, -7, 'front', { ol: 'lr' });
box(-5.6, 5.6, 112.7, 120.4, -10.3, -9, 'plate', { ol: 'none' });
box(-3.9, 3.9, 120.2, 121.9, -10.24, -9, 'plate', { ol: 'none' });
box(-5.8, 5.8, 114.4, 116.3, -12.2, -9.8, 'bar');
two(5.7, 8.0, 101.6, 113, -7.2, 8.6, 'shell');
two(5.75, 7.5, 104.8, 125.4, -9.0, -6.4, 'pillar', { ol: 'lr' });
two(4.9, 7.8, 104.8, 112.5, -9.9, -6.2, 'cheek');
two(4.5, 6.8, 101.2, 105.0, -9.84, -6.0, 'cheek');
two(8.1, 11.4, 104.4, 111.6, -3.6, 4.0, 'ear');
box(-5.2, 5.2, 100.2, 102.3, -10.0, -5, 'chin');
box(-6.4, 6.4, 100, 104, -5.2, 8, 'shell');
box(-7.4, 7.4, 100, 124, 7, 10.4, 'helmback');
box(-8.0, 8.0, 100, 103.6, 5.6, 11.6, 'nape');
for (const s of [-1, 1]) {
	const E = [s * 20.3, 118.6, 0.2], w = 4.5, ext = 2.25;
	const strip = (up, len, d, u0, u1, from, k) => {
		const dir = [s * -Math.SQRT1_2, up * Math.SQRT1_2, 0], st = L.vsub(E, L.vsc(dir, from)), a = up > 0 ? s : -s;
		box(st[0] + Math.min(a * u0, a * u1), st[0] + Math.max(a * u0, a * u1), st[1], st[1] + len, st[2] - d / 2, st[2] + d / 2, 'horn',
			Object.assign({ ol: 'lr', horn: [st, len, u0, u1, a] }, k), 'k_pink', { rot: [0, 0, up > 0 ? -s * 45 : -s * 135], pivot: st });
	};
	strip(-1, 14.6 + ext, 3.0, -w / 2, w / 2, ext, { low: 1 });
	strip(1, 13 + ext, 3.2, -w / 2, w / 2, ext, {});
	for (let i = 0; i < 4; i++) strip(1, (i + 0.6) * w / 4 + 0.4, 3.2, -w / 2 + i * w / 4, -w / 2 + (i + 1) * w / 4, -12.6, { ol: 'none', tip: 1 });
	const cap = [s * 9.0, s * 9.9].sort((a, b) => a - b);
	box(cap[0], cap[1], 126.1, 132.7, -1.45, 1.85, 'tipcap', { ol: 'none' });
}
for (let i = 0; i < 12 && K.flicker(M, true).length; i++);
K.cull(M);
M.layout(); // packs on a 256 wide sheet; a block sprite has to be square
if (M.TH > 256) throw new Error(`sheet ${M.TH} high`);
M.paint(K.shade(M));
const px = Buffer.alloc(256 * 256 * 4); Buffer.from(M.tex.buffer, M.tex.byteOffset, M.TW * M.TH * 4).copy(px);
const q = 0.336, r = v => Math.round(v * 1000) / 1000, P = (x, y, z) => [r(8 - x * q), r((y - 100) * q), r(8 + z * q)];
const FLIP = { north: 'north', south: 'south', east: 'west', west: 'east', up: 'up', down: 'down' }; // his -X is the block's +X
const elements = M.cubes().map(c => {
	const a = P(...c.from), b = P(...c.to), e = { from: a.map((v, i) => Math.min(v, b[i])), to: a.map((v, i) => Math.max(v, b[i])), faces: {} };
	let turn = c.rot ? c.rot[2] : 0, half = false;
	if (Math.abs(turn) > 90) { half = true; turn -= Math.sign(turn) * 180; } // a block model turns 45 at most: the other half turn is made by hand
	const piv = c.rot && P(...c.pivot);
	if (half) { const f = e.from.slice(), t = e.to.slice(); for (const i of [0, 1]) { e.from[i] = r(2 * piv[i] - t[i]); e.to[i] = r(2 * piv[i] - f[i]); } }
	if (c.rot) e.rotation = { origin: piv, axis: 'z', angle: turn };
	for (const f of L.FACES) {
		if (c.skip && c.skip.has(f)) continue;
		const uv = c.uv[f], k = 16 / 256;
		const box4 = [uv.u, uv.v, uv.u + uv.w, uv.v + uv.h];
		const face = { uv: box4.map(v => r(v * k)), texture: '#crest' };
		let to = FLIP[f];
		if (half) { to = { east: 'west', west: 'east', up: 'down', down: 'up' }[to] || to; if (f === 'north' || f === 'south') face.rotation = 180; }
		e.faces[to] = face;
	}
	return e;
});
fs.writeFileSync(path.join(RES, 'textures/block/galactus_helmet_crest.png'), L.encodePng(256, 256, px));
fs.writeFileSync(path.join(RES, 'models/block/galactus_helmet_crest.json'), JSON.stringify({ parent: 'minecraft:block/block', textures: { crest: 'projecthero:block/galactus_helmet_crest', particle: 'projecthero:block/galactus_helmet_crest' }, elements }, null, '\t') + '\n');
console.log(`crest: ${elements.length} boxes, sheet ${M.TH} high of 256`);
