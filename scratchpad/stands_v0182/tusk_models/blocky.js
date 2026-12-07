// The blocky language of Acts 1-3: hard boxes, flat hand-placed pixels. One pixel is the same size in the world in every Act (1.8 px of Act 1).
const L = require('./lib.js');
const { V, Model, hex, inT } = L;
/** Model units per texture pixel, by Act: 0.0149 blocks each, from SmallStandRender.SCALE. */
const W = 1.8 * 0.375 / 45.44, PX = { 1: 1.8, 2: W * 44.09 / 0.5625, 3: W * 55.83 / 0.75 };
// pinks: l light, p pink, d deeper, h hot (armour), f fold, m maroon; gold Y G O; c cream, k black; r R red; n N b navy (base, light, dark); s S silver (light, shade)
const C = { l: 0xFFBAD9, p: 0xFF9AC8, d: 0xEE78AF, h: 0xF466A6, f: 0xD4558F, m: 0x5C1830, Y: 0xFFDD4A, G: 0xF6B92E, O: 0xEE8F2C, c: 0xFFF6CC, k: 0x24101E, r: 0xEE2E40, R: 0xC81C32, n: 0x2C458F, N: 0x4C6CBC, b: 0x1C2C62, s: 0xDDE2EC, S: 0xA9B1C4 };
for (const k in C) C[k] = hex(C[k]);
/** Paint from letter maps per face, rows top down. 'side' is written front edge first and used on both sides; a short map repeats its last row / letter. */
const paint = (maps, P) => c => {
	const M = typeof maps === 'string' ? [maps] : maps[c.f] || (c.f === 'left' || c.f === 'right') && maps.side || maps.all || ['p'];
	const nx = Math.round(2 * c.hw / P), ny = Math.round(2 * c.hh / P);
	let x = Math.min(nx - 1, Math.max(0, Math.floor((c.lx + c.hw) / P))), y = Math.min(ny - 1, Math.max(0, Math.floor((c.hh - c.ly) / P)));
	if (c.f === 'right' || maps.mirror && (c.f === 'front' || c.f === 'top' || c.f === 'bottom')) x = nx - 1 - x;
	if (maps.mirror === false && c.f === 'back') x = nx - 1 - x;
	const row = M[Math.min(y, M.length - 1)];
	return C[row[Math.min(x, row.length - 1)]];
};
const rad = a => a * Math.PI / 180;
/** A frame at o turned by pitch (x), yaw (y), roll (z), in degrees; its axes are the box axes. */
function turn(o, rx = 0, ry = 0, rz = 0) {
	const [a, b, c] = [rx, ry, rz].map(rad), R = v => {
		let [x, y, z] = v; [y, z] = [y * Math.cos(a) - z * Math.sin(a), y * Math.sin(a) + z * Math.cos(a)];
		[x, z] = [x * Math.cos(b) + z * Math.sin(b), z * Math.cos(b) - x * Math.sin(b)]; return [x * Math.cos(c) - y * Math.sin(c), x * Math.sin(c) + y * Math.cos(c), z];
	};
	return { o, x: R([1, 0, 0]), y: R([0, 1, 0]), z: R([0, 0, 1]) };
}
/** A frame at a hanging towards b: its -y points there, its z as near the front as it can. */
function hang(a, b) { const y = V.norm(V.sub(a, b)); let x = V.cross(y, [0, 0, 1]); if (x[0] < 0) x = V.mul(x, -1); x = V.norm(x); return { o: a, x, y, z: V.cross(x, y) }; }
/** A new pixel model of Act n; box(T, at, size, maps, o): middle and size in pixels, in frame T. */
function make(n, tex) {
	const P = PX[n], m = new Model('tusk_act' + n, tex, 3.999 / P); m.pixel = true; m.soft = 0.6;
	return { m, P, box: (T, at, size, maps, o = {}) => m.box(inT(T, ...at.map(v => v * P)), size.map(v => v * P), paint(maps, P), Object.assign({ T }, o)) };
}
/** Bakes it; undersides take the light of a side: the paint does the shading, and nothing goes grey. */
function finish(m) {
	m.bake();
	for (const b of m.bones) for (const q of b.quads) for (const v of q.vs) if (v.n[1] < -0.1) v.n = V.norm([v.n[0], -0.1, v.n[2] + (v.n[2] < -0.1 ? -0.2 : 0.2)]);
	return m;
}
/** A round sunburst, 7 x 7: the ends of Act 2's drum and its ears; a five-pointed star: Act 3's shoulders. */
const BURST = ['nnnYnnn', 'nYnOnYn', 'nnOOOnn', 'YOOROOY', 'nnOOOnn', 'nYnOnYn', 'nnnYnnn'], STAR = ['nnnYnnn', 'nnnrnnn', 'YrrrrrY', 'nnrrrnn', 'nnrrrnn', 'nrrnrrn', 'YrnnnrY'];
module.exports = { C, PX, paint, turn, hang, make, finish, BURST, STAR };
