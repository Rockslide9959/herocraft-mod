// v0.18.2 Trials of Ares: clips written as tracks, solved with IK every tick and baked to GeckoLib keys.
// A rig: { limbs: { key: { up, lo, end, space?, elbow: [min, max], start } }, hang: [bones that keep hanging down], always: /bones always keyed/ }
// Limb tracks. feet (no space): [dx dy dz pitch roll yaw] from where the foot stands at rest, in model space.
//              hands (space = a bone): [x y z  ux uy uz  ex ey ez]: the wrist's place, the weapon's up and its edge, all in that bone's resting space.
// Units: model units, ticks, degrees. rot x > 0 tips the top forward.
'use strict';
const L = require('../lib_concept_models.js');
const { vadd, vsub, vsc, vdot, vnorm, affApply, affMul, mv3, clamp } = L;
const DEG = Math.PI / 180;
const ease = { l: t => t, s: t => t * t * (3 - 2 * t), i: t => t * t * t, o: t => 1 - (1 - t) ** 3, q: t => 1 - (1 - t) ** 5, b: t => { const c = 1.9; return 1 + (c + 1) * (t - 1) ** 3 + c * (t - 1) ** 2; } };
function at(tr, t) {
	if (t <= tr[0][0]) return tr[0][1];
	for (let i = 1; i < tr.length; i++) if (t <= tr[i][0]) { const a = tr[i - 1], b = tr[i], k = ease[b[2] || 's']((t - a[0]) / (b[0] - a[0] || 1)); return b[1].map((v, j) => { const q = a[1][j] || 0; return q + (v - q) * k; }); }
	return tr[tr.length - 1][1];
}
function local(b, P) {
	const r = P[b.name] || [0, 0, 0], p = P[b.name + '.p'] || [0, 0, 0], s = P[b.name + '.s'] || [1, 1, 1];
	const m = L.pivotRot([0, 0, 0], [b.rot[0] + r[0], b.rot[1] + r[1], b.rot[2] + r[2]]).m.map(row => row.map((v, j) => v * s[j])), mp = mv3(m, b.pivot);
	return { m, t: [0, 1, 2].map(i => b.pivot[i] - mp[i] + p[i]) };
}
const world = (M, P) => { const W = {}; for (const b of M.bones) W[b.name] = b.parent ? affMul(W[b.parent], local(b, P)) : local(b, P); return W; };
const chain = (M, name) => { const o = []; for (let b = M.B[name]; b; b = M.B[b.parent]) o.unshift(b); return o; };
const chainW = (c, P) => c.reduce((W, b) => W ? affMul(W, local(b, P)) : local(b, P), null);
function eulerOf(m) { // inverse of rotJ
	const q = [[m[0][0], -m[0][1], -m[0][2]], [-m[1][0], m[1][1], m[1][2]], [-m[2][0], m[2][1], m[2][2]]];
	return [-Math.atan2(q[2][1], q[2][2]) / DEG, -Math.asin(clamp(-q[2][0], -1, 1)) / DEG, Math.atan2(q[1][0], q[0][0]) / DEG];
}
const inv3 = m => [0, 1, 2].map(i => [0, 1, 2].map(j => m[j][i])), mm = (a, b) => a.map(r => [0, 1, 2].map(j => r[0] * b[0][j] + r[1] * b[1][j] + r[2] * b[2][j]));
const det = (a, b, c) => a[0] * (b[1] * c[2] - b[2] * c[1]) - a[1] * (b[0] * c[2] - b[2] * c[0]) + a[2] * (b[0] * c[1] - b[1] * c[0]);
const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
// rotation that takes +Y to up and -Z (about) to edge
function frame(up, edge) { const y = vnorm(up); let z = vsc(edge, -1); z = vsub(z, vsc(y, vdot(z, y))); if (vdot(z, z) < 1e-4) z = Math.abs(y[2]) < 0.9 ? vsub([0, 0, 1], vsc(y, y[2])) : [1, 0, 0]; z = vnorm(z); const x = cross(y, z); return [0, 1, 2].map(i => [x[i], y[i], z[i]]); }
function solveLimb(M, P, l, v, warm) {
	const c = chain(M, l.lo), piv = M.B[l.end].pivot; let T, want;
	if (l.space) { const S = chainW(chain(M, l.space), P); T = affApply(S, v.slice(0, 3)); want = mm(S.m, frame(v.slice(3, 6), v.slice(6, 9))); } else { T = vadd(piv, v.slice(0, 3)); want = L.pivotRot([0, 0, 0], [v[3] || 0, v[5] || 0, v[4] || 0]).m; }
	const th = (warm || l.start || [0, 0, 0, 0, 0]).slice(), rest = l.start || [0, 0, 0, 0, 0], E = l.elbow || [-150, 0], lim = [[-190, 190], [-70, 70], [-120, 120], E, [-18, 18]];
	const set = () => { P[l.up] = [th[0], th[1], th[2]]; P[l.lo] = [th[3], 0, th[4]]; }, tip = () => { set(); return affApply(chainW(c, P), piv); };
	for (let it = 0; it < 22; it++) {
		const p = tip(), e = vsub(T, p), J = th.map((q, i) => { th[i] = q + 0.5; const r = tip(); th[i] = q; return vsc(vsub(r, p), 2); });
		const A = [0, 1, 2].map(i => [0, 1, 2].map(j => J.reduce((s, q) => s + q[i] * q[j], 0) + (i === j ? 0.002 : 0))), D = det(...A);
		const pull = th.map((q, i) => (it < 14 ? -0.06 : 0) * (q - rest[i])), b = vsub(e, [0, 1, 2].map(i => J.reduce((s, q, j) => s + q[i] * pull[j], 0)));
		const y = [0, 1, 2].map(k => det(...A.map((r, i) => r.map((q, j) => j === k ? b[i] : q))) / D);
		th.forEach((q, i) => { th[i] = clamp(q + clamp(vdot(J[i], y) + pull[i], -16, 16), lim[i][0], lim[i][1]); });
	}
	const miss = Math.hypot(...vsub(T, tip())); if (miss > 1.5) M.miss = Math.max(M.miss || 0, miss);
	P[l.end] = eulerOf(mm(inv3(chainW(c, P).m), want));
	return th;
}
function poseAt(M, R, clip, t, warm = {}) {
	const c = R.clips[clip], P = {}, g = (k, d) => c.tr[k] ? at(c.tr[k], t) : R.base && R.base[k] ? at(R.base[k], t) : d;
	for (const k of new Set([...Object.keys(c.tr), ...Object.keys(R.base || {})])) if (!R.limbs[k] && M.B[k.replace(/\.[ps]$/, '')]) P[k] = g(k).slice();
	for (const k of R.zero || []) P[k] = P[k] || [0, 0, 0];
	const lt = {}; for (const k of Object.keys(R.limbs)) lt[k] = g(k, R.limbs[k].rest || [0, 0, 0, 0, 0, 0]).slice();
	if (R.every) R.every(P, t, g, lt, c); if (c.x) c.x(P, t, lt);
	for (const [k, l] of Object.entries(R.limbs)) warm[k] = solveLimb(M, P, l, lt[k], warm[k]);
	for (const [b, k] of Object.entries(R.hang || {})) { const p = M.B[b].parent, W = chainW(chain(M, p), P), e = eulerOf(inv3(W.m)); const sw = 5 * Math.sin(t * 0.21 + (b.endsWith('r') ? 0 : 1.7)); P[b] = [e[0] * k + (P[b] ? P[b][0] : 0) + sw * k, e[1] * k, e[2] * k + (P[b] ? P[b][2] : 0)]; }
	return P;
}
function bake(M, R, id) {
	const out = {}, Q = v => Math.round(v * 100) / 100;
	for (const [name, c] of Object.entries(R.clips)) {
		const warm = {}; let frames = []; M.miss = 0;
		for (let t = 0; t <= c.n; t++) frames.push(poseAt(M, R, name, t, warm));
		if (c.loop) { frames = frames.map((f, t) => poseAt(M, R, name, t, warm)); frames[c.n] = frames[0]; }
		if (M.miss > 2) console.log('  ' + id + ' ' + name + ': a limb misses its target by ' + M.miss.toFixed(1));
		const bones = {};
		for (const k of new Set(frames.flatMap(Object.keys))) {
			const [b, ch] = k.split('.'), d = ch === 's' ? 1 : 0, v = frames.map(f => (f[k] || [d, d, d]).slice()); if (!M.B[b]) throw new Error(name + ' ' + k);
			if (!ch) for (let i = 1; i < v.length; i++) v[i] = v[i].map((q, j) => { while (q - v[i - 1][j] > 180) q -= 360; while (q - v[i - 1][j] < -180) q += 360; return q; });
			if (!(R.always && R.always.test(b)) && v.every(q => q.every(x => Math.abs(x - d) < (d ? 0.002 : 0.02)))) continue;
			const tol = ch === 's' ? 0.004 : ch === 'p' ? 0.05 : 0.15, keep = [0];
			for (let i = 0; i < v.length - 1;) { let j = i + 1; while (j + 1 < v.length) { let ok = true; for (let m = i + 1; m <= j && ok; m++) ok = v[m].every((q, a) => Math.abs(q - (v[i][a] + (v[j + 1][a] - v[i][a]) * (m - i) / (j + 1 - i))) < tol); if (!ok) break; j++; } keep.push(j); i = j; }
			const tr = {}; for (const i of keep) tr[(i / 20).toFixed(2)] = v[i].map(ch === 's' ? x => Math.round(x * 1000) / 1000 : Q); // "1.00", never "1": JS moves whole-number keys to the front
			(bones[b] = bones[b] || {})[ch === 's' ? 'scale' : ch === 'p' ? 'position' : 'rotation'] = tr;
		}
		out[`animation.${id}.${name}`] = { loop: c.loop ? true : 'hold_on_last_frame', animation_length: c.n / 20, bones };
	}
	return { format_version: '1.8.0', animations: out };
}
const wob = (t, per, ph = 0) => Math.sin((t / per + ph) * 2 * Math.PI), hump = (t, a, b) => Math.sin(clamp((t - a) / (b - a), 0, 1) * Math.PI);
module.exports = { at, world, poseAt, bake, wob, hump, clamp, vadd };
