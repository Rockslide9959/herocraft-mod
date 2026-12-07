// node scratchpad/stands_v0182/tusk_models/preview_blocky.js : renders the blocky Act 1 (and beside the smooth one) into preview_blocky/. Writes nothing to the game (build.js act1 does).
const L = require('./lib.js'), { V } = L, out = __dirname + '/preview_blocky/', b = require('./act1_blocky.js')(), a = require('./act1.js')();
/** The model with some bones turned, as StandMesh does it (z-y-x about the pivot). */
function pose(m, rots) {
	const X = []; m.bones.forEach((bn, i) => {
		const [x, y, z] = rots[bn.name] || [0, 0, 0], r = v => { let [p, q, s] = v; [q, s] = [q * Math.cos(x) - s * Math.sin(x), q * Math.sin(x) + s * Math.cos(x)]; [p, s] = [p * Math.cos(y) + s * Math.sin(y), s * Math.cos(y) - p * Math.sin(y)]; return [p * Math.cos(z) - q * Math.sin(z), p * Math.sin(z) + q * Math.cos(z), s]; };
		const up = X[bn.parent] || { p: v => v, n: v => v }; X[i] = { p: v => up.p(V.add(bn.pivot, r(V.sub(v, bn.pivot)))), n: v => up.n(r(v)) };
	});
	return Object.assign(Object.create(m), { bones: m.bones.map((bn, i) => ({ ...bn, quads: bn.quads.map(q => ({ ...q, vs: q.vs.map(v => ({ ...v, p: X[i].p(v.p), n: X[i].n(v.n) })) })) })) });
}
const names = m => m.bones.map(q => q.name + ':' + (m.bones[q.parent] || {}).name).sort().join(); if (names(a) !== names(b)) throw new Error('bones differ from act1.js');
const line = 0.16, s = 15, y = 640;
L.preview(out + 'front.png', 900, 800, [{ m: b, yaw: 0, x: 450, y, s: 16 }]);
L.preview(out + 'angle.png', 900, 800, [{ m: b, yaw: 35, pitch: 10, x: 450, y: 660, s: 16 }]);
L.preview(out + 'side.png', 900, 800, [{ m: b, yaw: 90, x: 450, y, s: 16 }]);
L.preview(out + 'back.png', 900, 800, [{ m: b, yaw: 180, x: 450, y, s: 16 }]);
L.preview(out + 'side_by_side.png', 1500, 1500, [{ m: b, yaw: 0, x: 375, y, s }, { m: a, yaw: 0, x: 1125, y, s }, { m: b, yaw: 35, pitch: 10, x: 375, y: 1350, s }, { m: a, yaw: 35, pitch: 10, x: 1125, y: 1350, s }], line);
const face = (bl, ex, o = {}) => pose(b, { lidL: [1.45 * bl, 0, 0], lidR: [1.45 * bl, 0, 0], eyeL: [0, ex * 0.35, 0], eyeR: [0, ex * 0.35, 0], ...o });
L.preview(out + 'moving.png', 1800, 640, [{ m: face(0.5, 0), yaw: 0, x: 300, y: 500, s: 12 }, { m: face(1, 0), yaw: 15, x: 900, y: 500, s: 12 },
	{ m: face(0, 1, { head: [0.1, 0.35, 0.12], earL: [0, 0, 0.4], earR: [0, 0, -0.4], armL: [-0.9, 0, 0.3], foreL: [-0.6, 0, 0], tail: [0.35, 0, 0.15] }), yaw: 10, x: 1500, y: 500, s: 12 }]);
// normal play: 6 px tall in the world. Drawn at true screen sizes (1080p, normal FOV), then the same pixels enlarged 6x
const pnglib = require('../../pnglib.js'), cols = [100, 60, 32], W = 270, H = 120, vs = []; let x = 0;
for (const h of cols) { for (const m of [b, a]) { const w = h * 1.05; vs.push({ m, yaw: 25, pitch: 10, x: x + w / 2 + 4, y: 108 - h * 0.17, s: h / 45.5 }); x += w + 4; } }
L.preview(out + 'small_true_size.png', Math.ceil(x + 8), H, vs, line);
const t = pnglib.read(out + 'small_true_size.png'), w = t.W, h = t.H, d = t.px, k = 4, big = Buffer.alloc(w * h * k * k * 4);
for (let j = 0; j < h * k; j++) for (let i = 0; i < w * k; i++) d.copy(big, (j * w * k + i) * 4, (((j / k) | 0) * w + ((i / k) | 0)) * 4, (((j / k) | 0) * w + ((i / k) | 0)) * 4 + 4);
pnglib.write(out + 'small_enlarged.png', w * k, h * k, big);
console.log('blocky quads', b.count(), 'smooth quads', a.count(), 'atlas rows', b.used, '/', b.tex);
const n = ['front', 'angle', 'side', 'back'].map(q => pnglib.read(out + q + '.png')), o = Buffer.alloc(1800 * 1600 * 4); // the four views on one sheet
n.forEach((q, i) => { for (let r = 0; r < 800; r++) q.px.copy(o, ((r + (i >> 1) * 800) * 1800 + (i & 1) * 900) * 4, r * 3600, (r + 1) * 3600); }); pnglib.write(out + 'views.png', 1800, 1600, o);
