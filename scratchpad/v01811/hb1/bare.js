// The short version for tight places: no pod, the same pieces unfold right beside you and slide in. 62 ticks.
'use strict';
const U = require('./up.js'), { Q, E, key, mul, rot, T, knock, ap } = U, { L, P, PF } = Q; const cl = (v, a = 0, b = 1) => Math.max(a, Math.min(b, v)), LIFT = 0.885 * 16 - 0.65, nrm = L.vnorm;
const B = { slam: 0, visor: 54, light: 55, eyes: 57, end: 62, free: 58, go: 62 };
const IN = [['back', 14, [0, 0, 9]], ['legF_r', 18, [-3, 0, -8]], ['legF_l', 20, [3, 0, -8]], ['chestF_r', 26, [-8, 0, -7]], ['chestF_l', 26, [8, 0, -7]], ['fore_r', 31, [-9, -3, 0]], ['fore_l', 31, [9, -3, 0]], ['shoulder_r', 34.5, [-3, 7, 0]], ['shoulder_l', 36, [3, 7, 0]], ['collar', 36, [0, 5, 0]],
	['plShin_r', 38, [0, 0, -6]], ['plShin_l', 39, [0, 0, -6]], ['plShinO_r', 40, [-6, 0, 0]], ['plShinO_l', 41, [6, 0, 0]], ['plThigh_r', 42, [0, 0, -6]], ['plThigh_l', 43, [0, 0, -6]], ['plThighO_r', 44, [-6, 0, 0]], ['plThighO_l', 45, [6, 0, 0]], ['plBelly', 46, [0, 0, -6]], ['plChest', 47.5, [0, 0, -7]],
	['helmB', 50, [0, 7, 5]], ['helmS_r', 51.5, [-6, 1, 0]], ['helmS_l', 51.5, [6, 1, 0]], ['visor', B.visor, [0, 3, -7]]];
const mid = {}; for (const [n] of IN) { const a = [1e9, 1e9, 1e9], b = [-1e9, -1e9, -1e9]; for (const q of P[n]) for (const p of q.p) for (let i = 0; i < 3; i++) { a[i] = Math.min(a[i], p[i]); b[i] = Math.max(b[i], p[i]); } mid[n] = a.map((v, i) => (v + b[i]) / 2); }
const HITS = IN.map(([n, t]) => [t, mid[n], n === 'back' || n.startsWith('chestF') ? .5 : n.startsWith('fore') || n.startsWith('shoulder') ? .35 : .22, 'clank']);
function state(t) {
	const inst = [], out = [], put = (n, fs, a) => { inst.push([n, fs, a]); for (const q of fs) out.push({ q, a }); }, S = { inst, out }; let sy = 0; for (const [n, d] of IN) sy -= (n === 'back' || n.startsWith('chestF') ? 0.4 : 0.15) * knock(t, d, 5, 0.6);
	const hang = T([0, sy, 0]), up = key(t, [[1, 0], [9, 1.04, 'io'], [11, 1]]); S.closed = t >= B.visor; S.root = mul(hang, T([0, 0.5 * E.io(cl((t - B.visor) / 6)), 0]));
	S.body = mul(hang, T([0, LIFT * up, 0])); const PM = S.limbs = {}; PM.head = rot([0, 22.5, 0], [key(t, [[0, 0], [5, 12], [18, 16], [26, 10], [32, 0]]), key(t, [[27, 0], [30, 26], [33, 0], [35, -22], [38, 0]]), 0]);
	for (const [s, m] of [['r', -1], ['l', 1]]) { const piv = [m * 4.6875, 20.625, 0], out1 = E.io(cl((t - 2) / 7)), tgt = [m * 9 + 0.02 * m * 8.6, 33 - LIFT - 8.6, 0], to = nrm(L.vsub(tgt, piv)), d = nrm([0, 1, 2].map(i => [m * (0.05 + 0.6 * out1), -1, 0][i] * (1 - E.io(cl((t - 20) / 7))) + to[i] * E.io(cl((t - 20) / 7)))); const y = d.map(v => -v), x = nrm([y[1], -y[0], 0]), M = [[x[0], y[0], 0], [x[1], y[1], 0], [0, 0, 1]], q = L.mv3(M, piv); PM['arm_' + s] = L.aff(M, piv.map((v, i) => v - q[i])); PM['leg_' + s] = T([0, 0, 0]); }
	if (!S.closed) for (const b in PF) put('pilot_' + b, PF[b], mul(S.body, PM[b] || T([0, 0, 0])));
	if (!S.closed) for (const [n, d, off] of IN) { if (t < d - 7) continue; const u = E.io(cl((t - d + 7) / 6.2)), k = Math.max(0.05, E.out(cl((t - d + 7) / 3.5))), c = mid[n], w = 1 - u; put(n, P[n], mul(hang, T(off.map((v, i) => v * w + c[i] * (1 - k))), L.aff([[k, 0, 0], [0, k, 0], [0, 0, k]], [0, 0, 0]))); }
	else { const a = 4 * cl((t - B.eyes) / 5), W = S.W = Q.bones({ arm_r: { r: [0, 0, a] }, arm_l: { r: [0, 0, -a] }, head: { r: [key(t, [[B.visor, 0], [B.visor + 1.5, 6], [B.eyes, 6], [B.eyes + 2, 0]]), 0, 0] } }); for (const q of Q.whole) out.push({ q, a: mul(S.root, W[q.b]) }); }
	S.lights = { eyes: t < B.eyes ? 0 : t < B.eyes + 1 ? 1 : t < B.eyes + 2 ? 0.1 : 1, reactor: t < B.light ? 0 : t < B.light + 1 ? 0.9 : t < B.light + 1.8 ? 0.2 : 1, pod: 0, one: 1 }; return S;
}
module.exports = { state, B, HITS };
