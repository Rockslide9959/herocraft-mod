// node pose_act4.js <poses.json> <clip> <out.png> [cols] [rows] [yaw] : Act 4 in the poses TuskClips gives (dumped to JSON), no game needed.
// The same sums as Act4Render.pose. Keep the two alike.
const L = require('./lib.js'), fs = require('fs'), { V } = L;
const RA = 0, LA = 4, RL = 8, LL = 12, BODY = 16, HEAD = 19, LEAN = 21, ROLL = 22, TWIST = 23, FWD = 24, UP = 25, SIDE = 26;
const X = a => [[1, 0, 0], [0, Math.cos(a), -Math.sin(a)], [0, Math.sin(a), Math.cos(a)]], Y = a => [[Math.cos(a), 0, Math.sin(a)], [0, 1, 0], [-Math.sin(a), 0, Math.cos(a)]], Z = a => [[Math.cos(a), -Math.sin(a), 0], [Math.sin(a), Math.cos(a), 0], [0, 0, 1]];
const mul = (a, b) => a.map(r => [0, 1, 2].map(j => r[0] * b[0][j] + r[1] * b[1][j] + r[2] * b[2][j])), ap = (m, v) => m.map(r => r[0] * v[0] + r[1] * v[1] + r[2] * v[2]);
const zyx = (x, y, z) => mul(Z(z), mul(Y(y), X(x)));
function pose(p) {
	const R = {}, M = {}, set = (n, x, y, z) => R[n] = [x, y, z], yaw = p[BODY + 1];
	set('body', p[BODY], -yaw, -p[BODY + 2]); set('hip', p[BODY] * 0.5, 0, 0);
	set('face', L.clamp(p[HEAD], -0.45, 0.35), -L.clamp(p[HEAD + 1], -0.5, 0.5), 0);
	const B = zyx(...R.body);
	for (const [S, A, G, s] of [['R', RA, RL, -1], ['L', LA, LL, 1]]) {
		set('arm' + S, p[A], -(p[A + 1] + yaw), -p[A + 2]);
		const sh = [s * 5, 10, 0], q = ap(B, sh); M['arm' + S] = V.sub(q, sh);
		set('fore' + S, -p[A + 3], 0, 0); set('elbow' + S, -p[A + 3] / 2, 0, 0); set('hand' + S, 0, 0, 0);
		set('pad' + S, 0, 0, s * Math.max(0, Math.min(0.5, (Math.abs(p[A + 2]) - 0.3) * 0.5)));
		set('leg' + S, p[G], -p[G + 1], -p[G + 2]); set('shin' + S, p[G + 3], 0, 0); set('knee' + S, p[G + 3] / 2, 0, 0);
	}
	const down = -(p[BODY] + p[LEAN]) * 0.75;
	for (let i = 0; i < 16; i++) {
		const a = (i + 0.5) / 16 * 2 * Math.PI, fz = Math.cos(a), fx = Math.sin(a);
		let push = 0; for (const [G, s] of [[RL, -1], [LL, 1]]) { const side = L.clamp(0.55 + s * fx * 1.2, 0, 1), f = -p[G] + p[BODY]; push = Math.max(push, side * Math.max(0, f * fz) * Math.abs(fz) ** 0.3); }
		for (let k = 0; k < 3; k++) {
			const hang = [0.4, 0.35, 0.25][k] * down, out = push * [0.16, 0.62, -0.12][k];
			let sw = hang; if (fz * -sw < -0.1) sw = 0.1 / fz * 0.5 * Math.sign(1); // never through him
			set('sk' + i + '_' + k, sw - fz * out, 0, fx * out);
		}
	}
	return { R, M };
}
module.exports = { pose };
if (require.main === module) {
	const [, , file, clip, out, cols = 8, rows = 3, yaw = 35, from = 0, to = 1] = process.argv, all = JSON.parse(fs.readFileSync(file))[clip], m = require('./act4.js')(), n = cols * rows, views = [];
	for (let c = 0; c < n; c++) {
		const p = all[Math.min(all.length - 1, Math.round((+from + (to - from) * c / (n - 1)) * (all.length - 1)))], { R, M } = pose(p), W = [];
		const root = mul(Y(p[TWIST]), mul(X(p[LEAN]), Z(-p[ROLL]))), K = 16 / 0.0657 / 16, at = [-p[SIDE] * K, 12 + p[UP] * K, p[FWD] * K];
		const bones = m.bones.map((b, i) => {
			const r = zyx(...(R[b.name] || [0, 0, 0])), mv = M[b.name] || [0, 0, 0], P = b.parent < 0 ? null : W[b.parent];
			const f = v => { const q = V.add(V.add(ap(r, V.sub(v, b.pivot)), b.pivot), mv); return P ? P.f(q) : q; }, g = v => P ? P.g(ap(r, v)) : ap(r, v); W[i] = { f, g };
			return { name: b.name, quads: b.quads.map(q => ({ line: false, vs: q.vs.map(v => ({ uv: v.uv, p: V.add(ap(root, V.sub(f(v.p), [0, 12, 0])), at), n: ap(root, g(v.n)) })) })) };
		});
		views.push({ m: { bones, tex: m.tex, px: m.px, soft: m.soft }, yaw: +yaw, x: 120 + (c % cols) * 240, y: 235 + Math.floor(c / cols) * 270, s: 6, pitch: 8 });
	}
	L.preview(out, cols * 240, rows * 270, views, 0);
}
