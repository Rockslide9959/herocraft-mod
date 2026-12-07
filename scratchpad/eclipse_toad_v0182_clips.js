// v0.18.2 Eclipse Toad: every animation, written as tracks and baked to GeckoLib keys (scratchpad/eclipse_toad_v0182_assets.js).
// Limbs are never keyed by hand: the hands and feet have targets (default: where they stand at rest) and an IK solve per tick bends the
// limb to reach them, so whatever the body does, whatever is on the ground stays there. In game EclipseToadIk does the same again on the
// moving, turning body.
// Units are model units (4.7 = 1 block), ticks, degrees. rot x < 0 tips back / opens the upper jaw, jaw x > 0 drops the lower one.
'use strict';
const L = require('./lib_concept_models.js');
const { vadd, vsub, vsc, affApply, affMul, mv3, clamp } = L;
const DEG = Math.PI / 180;
const ease = { l: t => t, s: t => t * t * (3 - 2 * t), i: t => t * t * t, o: t => 1 - (1 - t) ** 3, q: t => 1 - (1 - t) ** 5, b: t => { const c = 1.9; return 1 + (c + 1) * (t - 1) ** 3 + c * (t - 1) ** 2; } };
// track: [[tick, value(s), ease into this key]...]
function at(tr, t) {
	if (t <= tr[0][0]) return tr[0][1];
	for (let i = 1; i < tr.length; i++) if (t <= tr[i][0]) { const a = tr[i - 1], b = tr[i], k = ease[b[2] || 's']((t - a[0]) / (b[0] - a[0] || 1)); return a[1].map((v, j) => v + (b[1][j] - v) * k); }
	return tr[tr.length - 1][1];
}

// ---------------------------------------------------------------- world matrices with positions and scales
function local(b, P) {
	const r = P[b.name] || [0, 0, 0], p = P[b.name + '.p'] || [0, 0, 0], s = P[b.name + '.s'] || [1, 1, 1];
	const m = L.pivotRot([0, 0, 0], [b.rot[0] + r[0], b.rot[1] + r[1], b.rot[2] + r[2]]).m.map(row => row.map((v, j) => v * s[j]));
	const mp = mv3(m, b.pivot);
	return { m, t: [0, 1, 2].map(i => b.pivot[i] - mp[i] + p[i]) };
}
function world(M, P) { const W = {}; for (const b of M.bones) W[b.name] = b.parent ? affMul(W[b.parent], local(b, P)) : local(b, P); return W; }
const LIMBS = ['r', 'l'].flatMap(s => [{ key: 'hand_' + s, up: 'arm_' + s, lo: 'forearm_' + s, end: 'hand_' + s }, { key: 'foot_' + s, up: 'thigh_' + s, lo: 'shin_' + s, end: 'foot_' + s }]);
const chain = (M, name) => { const o = []; for (let b = M.B[name]; b; b = M.B[b.parent]) o.unshift(b); return o; };
const chainW = (c, P) => c.reduce((W, b) => W ? affMul(W, local(b, P)) : local(b, P), null);
function eulerOf(m) { // inverse of rotJ: json degrees
	const q = [[m[0][0], -m[0][1], -m[0][2]], [-m[1][0], m[1][1], m[1][2]], [-m[2][0], m[2][1], m[2][2]]];
	return [-Math.atan2(q[2][1], q[2][2]) / DEG, -Math.asin(clamp(-q[2][0], -1, 1)) / DEG, Math.atan2(q[1][0], q[0][0]) / DEG];
}
const inv3 = m => [0, 1, 2].map(i => [0, 1, 2].map(j => m[j][i]));
const mm = (a, b) => a.map(r => [0, 1, 2].map(j => r[0] * b[0][j] + r[1] * b[1][j] + r[2] * b[2][j]));
const det = (a, b, c) => a[0] * (b[1] * c[2] - b[2] * c[1]) - a[1] * (b[0] * c[2] - b[2] * c[0]) + a[2] * (b[0] * c[1] - b[1] * c[0]);
function solveLimb(M, P, l, off, warm) {
	const T = vadd(M.B[l.end].pivot, off.slice(0, 3)), th = (warm || [0, 0, 0, 0, 0]).slice(), c = chain(M, l.lo);
	const set = () => { P[l.up] = [th[0], th[1], th[2]]; P[l.lo] = [th[3], 0, th[4]]; };
	const tip = () => { set(); return affApply(chainW(c, P), M.B[l.end].pivot); };
	for (let it = 0; it < 14; it++) {
		const p = tip(), e = vsub(T, p);
		const J = th.map((v, i) => { th[i] = v + 0.5; const q = tip(); th[i] = v; return vsc(vsub(q, p), 2); });
		const A = [0, 1, 2].map(i => [0, 1, 2].map(j => J.reduce((s, q) => s + q[i] * q[j], 0) + (i === j ? 0.004 : 0))), D = det(...A);
		const pull = th.map(v => (it < 8 ? -0.12 : 0) * v), b = vsub(e, [0, 1, 2].map(i => J.reduce((s, q, j) => s + q[i] * pull[j], 0)));
		const y = [0, 1, 2].map(k => det(...A.map((r, i) => r.map((v, j) => j === k ? b[i] : v))) / D);
		th.forEach((v, i) => { th[i] = clamp(v + clamp(L.vdot(J[i], y) + pull[i], -14, 14), -115, 115); });
	}
	set();
	// keep the palm / sole level (off[3] = pitch, off[4] = roll)
	P[l.end] = eulerOf(mm(inv3(chainW(c, P).m), L.pivotRot([0, 0, 0], [off[3] || 0, 0, off[4] || 0]).m));
	return th;
}

// ---------------------------------------------------------------- shared shapes
// lid: 0 open .. 1 shut; brow: > 0 pressed down (angry), < 0 wide
function faceOf(P, lid, brow) {
	for (const s of ['r', 'l']) { P['lid_' + s + '.p'] = [0, -4.9 * lid, -0.9 * Math.min(1, lid * 4)]; P['eyelid_' + s + '.p'] = [0, -1.3 * lid - 1.2 * brow, 0]; P['eyelid_' + s] = [3 * brow + 2 * lid, 0, 0]; }
}
const puff = (P, v) => { P['sac.s'] = [1 + 0.1 * v, 1 + 0.55 * v, 1 + 0.12 * v]; P['sac.p'] = [0, -0.4 * v, -0.6 * v]; };
const curl = (P, v) => { for (const s of ['r', 'l']) for (const i of [1, 2, 3, 4]) P[`finger${i}_${s}`] = [v, 0, 0]; };
const Z = [0, 0, 0], H = [0, 0, 0, 0, 0];
const wob = (t, per, ph = 0) => Math.sin((t / per + ph) * 2 * Math.PI);
const hump = (t, a, b) => Math.sin(clamp((t - a) / (b - a), 0, 1) * Math.PI);
const fixed = o => Object.fromEntries(Object.entries(o).map(([k, v]) => [k, [[0, v]]]));

// Every clip: n ticks, loop, tr = tracks ('body' rot, 'body.p' offset, 'hand_r' [dx dy dz pitch roll] from rest, lid, brow, puff, curl), x(P, t) extras
const C = {};
C.idle = { n: 120, loop: 1, tr: {}, x(P, t) {
	const b = wob(t, 60), b2 = wob(t, 60, -0.12), c = t % 60;
	P['body.p'] = [0, 1.1 + 1.1 * b, 0]; P.body = [-0.8 * b, 0, 0.7 * wob(t, 120)]; P.rump = [1.4 * b2, 0, 0]; P.head = [-1 - 1.4 * b2, 1.2 * wob(t, 120, 0.2), 0]; P.jaw = [0.6 + 0.8 * b2, 0, 0];
	puff(P, 0.18 + 0.14 * b + (c < 27 ? 0.5 * Math.max(0, Math.sin(c / 9 * Math.PI * 2 - 1.2)) : 0)); // three quick throat gulps, then a rest
	P.finger2_l = [-11 * hump(c, 40, 48), 0, 0]; P.finger3_l = [-11 * hump(c, 43, 51), 0, 0];
} };
// body only: the limbs walk by themselves (EclipseToadIk). One heave every 20 ticks; the server moves the same way (EclipseToadMoves.heave)
C.crawl = { n: 40, loop: 1, tr: {}, x(P, t) {
	const c = t % 20, push = hump(c, 0, 12), drop = hump(c, 11, 19.5), a = (t < 20 ? 1 : -1) * push;
	P['body.p'] = [1.6 * a, 1 + 3.4 * push, -2.2 * push]; P.body = [3 * push - 1.6 * drop, 3.4 * a, 3.2 * a]; P.rump = [-3 * push, -5 * a, 0]; P.head = [-3.4 * push + 2.4 * drop, -3 * a, -2 * a]; P.jaw = [1 + 2.4 * drop, 0, 0]; puff(P, 0.15 + 0.5 * drop);
} };
C.roar = { n: 64, tr: {
	body: [[0, Z], [14, [6, 0, 0]], [22, [-13, 0, 0], 'q'], [50, [-11, 0, 0]], [64, Z]],
	'body.p': [[0, Z], [14, [0, -1, 3]], [22, [0, 8, -5], 'q'], [50, [0, 7, -5]], [64, Z]],
	head: [[0, Z], [14, [5, 0, 0]], [22, [-30, 0, 0], 'q'], [48, [-28, 0, 0]], [60, [2, 0, 0], 'i'], [64, Z]],
	jaw: [[0, Z], [14, Z], [22, [17, 0, 0], 'b'], [48, [15, 0, 0]], [59, Z, 'i'], [64, Z]],
	rump: [[0, Z], [14, [-5, 0, 0]], [24, [7, 0, 0]], [64, Z]],
	lid: [[0, [0]], [10, [0.8]], [20, [0], 'o']], brow: [[0, [0]], [14, [1]], [22, [-0.6], 'o'], [50, [0.6]], [64, [0]]],
	puff: [[0, [0]], [14, [1]], [24, [0.1], 'o'], [50, [0.2]], [56, [0.6]], [64, [0]]], curl: [[0, [0]], [16, [10]], [50, [8]], [64, [0]]],
}, x(P, t) {
	const k = clamp((t - 20) / 3, 0, 1) * clamp((51 - t) / 3, 0, 1);
	P.head[2] += k * 1.6 * Math.sin(t * 2.1); P.jaw[0] += k * 1.5 * Math.sin(t * 2.7); P.body[1] += k * 3 * Math.sin(t * 0.22);
	P.tongue1 = [k * (-4 + 3 * Math.sin(t * 1.9)), 0, 0]; P.tongue2 = [k * (-8 + 5 * Math.sin(t * 1.9 - 1)), 0, 0]; P.tongue3 = [k * (14 + 8 * Math.sin(t * 1.9 - 2)), 0, 0];
} };
// rocks back and opens, then the whole skull snaps shut on the spot in front of it (19)
C.bite = { n: 44, tr: {
	'body.p': [[0, Z], [13, [0, 5, 11]], [15, [0, 5.5, 11.5]], [19, [0, 1, -15], 'i'], [26, [0, 0, -13]], [44, Z]],
	body: [[0, Z], [13, [-10, 0, 0]], [15, [-11, 0, 0]], [19, [9, 0, 0], 'i'], [24, [6, 0, 0], 'o'], [44, Z]],
	head: [[0, Z], [13, [-27, 0, 0]], [16, [-34, 0, 0]], [19, [5, 0, 0], 'i'], [22, [1, 0, 0]], [25, [3, 0, 0]], [44, Z]],
	jaw: [[0, Z], [13, [9, 0, 0]], [16, [13, 0, 0]], [19, [-4, 0, 0], 'i'], [22, [1, 0, 0]], [44, Z]],
	rump: [[0, Z], [14, [7, 0, 0]], [20, [-9, 0, 0]], [44, Z]],
	lid: [[0, [0]], [15, [0]], [18, [0.9], 'o'], [27, [0.6]], [34, [0]]], brow: [[0, [0]], [13, [0.9]], [19, [1.4]], [44, [0]]],
	puff: [[0, [0]], [13, [0.1]], [20, [0.8], 'o'], [34, [0]]], curl: [[0, [0]], [12, [0]], [18, [14]], [30, [6]], [44, [0]]],
} };
// rears up on its hind legs, hangs there, and comes down with everything it weighs (32)
C.slam = { n: 70, tr: {
	'body.p': [[0, Z], [8, [0, -1, 5]], [24, [0, 15, 8], 'o'], [28, [0, 16.5, 7]], [32, [0, -1.5, -8], 'i'], [37, [0, 2.4, -7], 'o'], [42, [0, 0, -6]], [70, Z]],
	body: [[0, Z], [8, [5, 0, 0]], [24, [-35, 0, 0], 'o'], [28, [-37, 0, 0]], [32, [4, 0, 0], 'i'], [37, [-1.5, 0, 0], 'o'], [42, [1.5, 0, 0]], [70, Z]],
	head: [[0, Z], [8, [4, 0, 0]], [24, [8, 0, 0]], [29, [2, 0, 0]], [32, [-12, 0, 0], 'i'], [36, [7, 0, 0], 'o'], [42, Z], [70, Z]],
	jaw: [[0, Z], [20, [6, 0, 0]], [29, [10, 0, 0]], [32, [2, 0, 0], 'i'], [35, [-1, 0, 0]], [44, [3, 0, 0]], [70, Z]],
	rump: [[0, Z], [8, [-5, 0, 0]], [24, [26, 0, 0], 'o'], [28, [27, 0, 0]], [32, Z, 'i'], [37, [4, 0, 0]], [42, Z]],
	hand_r: [[0, H], [8, H], [24, [-6, 50, -8, -42, 0], 'o'], [28, [-7, 53, -8, -48, 0]], [32, [-3, 0, -9, 0, 0], 'i'], [56, [-3, 0, -9, 0, 0]], [61, [-1, 5, -4, 8, 0]], [66, H]],
	hand_l: [[0, H], [7, H], [23, [7, 47, -10, -38, 0], 'o'], [28, [8, 51, -10, -46, 0]], [32, [4, 0, -11, 0, 0], 'i'], [50, [4, 0, -11, 0, 0]], [55, [2, 5, -5, 8, 0]], [60, H]],
	lid: [[0, [0]], [28, [0]], [31, [1]], [40, [0.7]], [48, [0]]], brow: [[0, [0]], [20, [1]], [32, [1.5]], [60, [0]]],
	puff: [[0, [0]], [24, [0.9]], [31, [0.2]], [34, [1.3], 'o'], [46, [0.2]], [60, [0]]], curl: [[0, [0]], [14, [22]], [28, [-10]], [32, [0], 'i']],
} };
// one hand for whoever is beside it (18)
for (const s of ['r', 'l']) {
	const d = s === 'r' ? -1 : 1;
	C['swat_' + s] = { n: 40, tr: {
		body: [[0, Z], [12, [-3, -9 * d, 9 * d]], [14, [-3, -10 * d, 10 * d]], [18, [3, 9 * d, -8 * d], 'i'], [24, [2, 7 * d, -5 * d]], [40, Z]],
		'body.p': [[0, Z], [12, [-5 * d, 4, 2]], [18, [5 * d, 0, -3], 'i'], [26, [4 * d, 0, -2]], [40, Z]],
		head: [[0, Z], [12, [0, -10 * d, 0]], [18, [2, 8 * d, 0]], [40, Z]], jaw: [[0, Z], [13, [5, 0, 0]], [18, Z], [40, Z]], rump: [[0, Z], [12, [0, 5 * d, 0]], [18, [0, -6 * d, 0]], [40, Z]],
		['hand_' + s]: [[0, H], [12, [12 * d, 34, 6, -30, 0], 'o'], [14, [13 * d, 36, 6, -34, 0]], [18, [2 * d, 0, -9, 0, 0], 'i'], [28, [2 * d, 0, -9, 0, 0]], [33, [d, 5, -4, 6, 0]], [38, H]],
		brow: [[0, [0]], [14, [1]], [28, [0.6]], [40, [0]]], lid: [[0, [0]], [16, [0]], [19, [0.6]], [26, [0]]], puff: [[0, [0]], [19, [0.1]], [22, [0.6]], [32, [0]]], curl: [[0, [0]], [12, [16]], [18, [-6]], [26, [0]]],
	} };
}
// plants itself, throat flat, mouth to its fullest
const OPEN = { body: [-9, 0, 0], 'body.p': [0, 7.5, 2], head: [-37, 0, 0], jaw: [15, 0, 0], rump: [5, 0, 0] };
C.inhale_start = { n: 24, tr: {
	'body.p': [[0, Z], [10, [0, -1.5, -4]], [24, OPEN['body.p'], 'o']], body: [[0, Z], [10, [5, 0, 0]], [24, OPEN.body, 'o']], head: [[0, Z], [10, [4, 0, 0]], [24, OPEN.head, 'b']], jaw: [[0, Z], [10, Z], [24, OPEN.jaw, 'b']], rump: [[0, Z], [24, OPEN.rump]],
	puff: [[0, [0]], [9, [1.3]], [24, [-0.35]]], brow: [[0, [0]], [24, [0.8]]], lid: [[0, [0]], [8, [0.5]], [14, [0]]], curl: [[0, [0]], [10, [0]], [24, [16]]],
	tongue1: [[0, Z], [24, [5, 0, 0]]], tongue2: [[0, Z], [24, [3, 0, 0]]], tongue3: [[0, Z], [24, [-8, 0, 0]]],
} };
C.inhale_loop = { n: 20, loop: 1, tr: { ...fixed(OPEN), brow: [[0, [0.8]]], curl: [[0, [16]]] }, x(P, t) {
	const a = wob(t, 20), b = wob(t, 10);
	P.head = [OPEN.head[0] - 1.2 * a, 0, 0.5 * b]; P.jaw = [OPEN.jaw[0] + 1.6 * b, 0, 0]; P['body.p'] = [0, 7.5 + 0.8 * a, 2]; P.rump = [5 + a, 0, 0]; puff(P, -0.35 + 0.12 * b);
	P.tongue1 = [5 + 2 * b, 0, 0]; P.tongue2 = [3 + 5 * wob(t, 10, -0.15), 2 * a, 0]; P.tongue3 = [-8 + 9 * wob(t, 10, -0.3), 4 * a, 0];
} };
C.chomp = { n: 34, tr: {
	'body.p': [[0, OPEN['body.p']], [4, [0, 1, -9], 'i'], [9, [0, 0, -7]], [34, Z]], body: [[0, OPEN.body], [4, [6, 0, 0], 'i'], [9, [3, 0, 0]], [34, Z]], head: [[0, OPEN.head], [4, [5, 0, 0], 'i'], [7, Z], [10, [2, 0, 0]], [34, Z]],
	jaw: [[0, OPEN.jaw], [4, [-4, 0, 0], 'i'], [7, [2, 0, 0]], [12, [-1, 0, 0]], [17, [2, 0, 0]], [22, [-1, 0, 0]], [34, Z]], rump: [[0, OPEN.rump], [5, [-6, 0, 0]], [34, Z]],
	lid: [[0, [0]], [4, [1], 'o'], [12, [0.7]], [20, [0]]], brow: [[0, [0.8]], [4, [1.4]], [34, [0]]], puff: [[0, [-0.35]], [6, [0.9], 'o'], [12, [0.2]], [18, [0.6]], [34, [0]]], curl: [[0, [16]], [10, [8]], [34, [0]]],
} };
// something blew up in there: it rears off the ground, smacks down and lies with its mouth hanging open
const LIMP = { 'body.p': [0, -1.8, -2], body: [2, 0, 3], head: [-13, 0, 5], jaw: [5, 0, 0], rump: [-3, 0, 0] };
const LR = [-5, 0, -5, 0, 0], LL = [6, 0, -7, 0, 0];
C.gag = { n: 34, tr: {
	'body.p': [[0, OPEN['body.p']], [4, [0, 14, 12], 'q'], [10, [0, 13, 11]], [16, [0, -2.5, 0], 'i'], [20, [0, 0.5, -1]], [34, LIMP['body.p']]], body: [[0, OPEN.body], [4, [-24, 0, 4], 'q'], [10, [-20, 0, -4]], [16, [4, 0, 2], 'i'], [20, [0, 0, 3]], [34, LIMP.body]],
	head: [[0, OPEN.head], [4, [-30, 0, -8], 'q'], [10, [-26, 0, 8]], [16, [-4, 0, 2], 'i'], [20, [-20, 0, 6], 'o'], [34, LIMP.head]], jaw: [[0, OPEN.jaw], [4, [20, 0, 0], 'q'], [10, [16, 0, 0]], [16, [2, 0, 0], 'i'], [22, [7, 0, 0]], [34, LIMP.jaw]], rump: [[0, OPEN.rump], [5, [16, 0, 0]], [16, [-4, 0, 0]], [34, LIMP.rump]],
	hand_r: [[0, H], [5, [-4, 16, -8, -30, 0], 'o'], [10, [-4, 15, -8, -26, 0]], [16, LR, 'i']], hand_l: [[0, H], [4, [5, 20, -6, -34, 0], 'o'], [10, [5, 18, -6, -28, 0]], [17, LL, 'i']],
	lid: [[0, [0]], [3, [1], 'o'], [14, [0.8]], [34, [0.55]]], brow: [[0, [0.8]], [4, [-1]], [34, [-0.8]]], puff: [[0, [-0.35]], [4, [1.5], 'o'], [12, [0.8]], [34, [0.3]]], curl: [[0, [16]], [6, [30]], [34, [-6]]],
	tongue1: [[0, [5, 0, 0]], [6, [-14, 4, 0]], [20, [2, 0, 0]], [34, [4, 3, 0]]], tongue2: [[0, [3, 0, 0]], [6, [-20, 6, 0]], [34, [8, 7, 0]]], tongue3: [[0, [-8, 0, 0]], [6, [30, 6, 0]], [34, [20, 8, 0]]],
} };
C.stun_loop = { n: 40, loop: 1, tr: { ...fixed(LIMP), curl: [[0, [-6]]], hand_r: [[0, LR]], hand_l: [[0, LL]] }, x(P, t) {
	const a = wob(t, 40), b = wob(t, 40, -0.15);
	P['body.p'] = [0, -1.8 + 0.8 * (1 + a), -2]; P.head = [-13 - 3 * a, 2.5 * b, 5 + 3 * b]; P.jaw = [5 + 2 * b, 0, 0]; puff(P, 0.3 + 0.25 * (1 + a)); faceOf(P, 0.6 + 0.2 * b, -0.8);
	P.tongue1 = [4, 3 + 2 * b, 0]; P.tongue2 = [8, 7 + 3 * b, 0]; P.tongue3 = [20, 8 + 4 * b, 0];
} };
C.stun_end = { n: 24, tr: {
	...Object.fromEntries(Object.entries(LIMP).map(([k, v]) => [k, [[0, v], [10, k === 'head' ? [8, 0, 0] : v.map(q => q * 0.5), 'o'], [24, Z]]])),
	hand_r: [[0, LR], [12, LR], [16, [-2, 4, -2, 5, 0]], [20, H]], hand_l: [[0, LL], [5, LL], [9, [3, 4, -3, 5, 0]], [13, H]],
	lid: [[0, [0.55]], [6, [1]], [12, [0]], [15, [0.9]], [20, [0]]], brow: [[0, [-0.8]], [18, [0.8]], [24, [0]]], puff: [[0, [0.3]], [10, [0.6]], [24, [0]]],
}, x(P, t) { if (t > 9 && t < 21) P.head[2] += 8 * Math.sin((t - 9) / 12 * Math.PI * 4) * (1 - (t - 9) / 12); } };
// the tongue: settles low, dead still, then the jaws jerk; the server's tongue leaves the mouth at 22
const AIM = { 'body.p': [0, -1.5, -3], body: [3, 0, 0], head: [-13, 0, 0], jaw: [6, 0, 0], rump: [-4, 0, 0] };
C.tongue_ready = { n: 26, tr: {
	'body.p': [[0, Z], [14, [0, -1.5, 0]], [20, [0, -1, 5]], [22, [0, -1.5, -7], 'q'], [26, AIM['body.p']]], body: [[0, Z], [20, [2, 0, 0]], [26, AIM.body]], head: [[0, Z], [14, [-4, 0, 0]], [20, [-3, 0, 0]], [22, [-24, 0, 0], 'q'], [26, AIM.head]], jaw: [[0, Z], [14, [2, 0, 0]], [20, [1, 0, 0]], [22, [12, 0, 0], 'q'], [26, AIM.jaw]], rump: [[0, Z], [14, AIM.rump]],
	brow: [[0, [0]], [14, [1.4]], [22, [1.6]], [26, [1]]], puff: [[0, [0]], [20, [1.1]], [23, [-0.2], 'o']], lid: [[0, [0]], [14, [0.4]], [21, [0.4]], [23, [0]]], curl: [[0, [0]], [14, [14]]],
} };
C.tongue_hold = { n: 16, loop: 1, tr: { ...fixed(AIM), brow: [[0, [1]]], curl: [[0, [14]]] }, x(P, t) { const b = wob(t, 8); P['body.p'] = [0, -1.5, -3 + 1.4 * b]; P.head = [-13 + b, 0, 0]; P.jaw = [6 - b, 0, 0]; puff(P, -0.1 + 0.15 * b); } };
// toads swallow with their eyes: both sink into the skull to push it down
C.gulp = { n: 50, tr: {
	'body.p': [[0, AIM['body.p']], [4, [0, 3, 2], 'i'], [14, [0, 8, 5]], [32, [0, 7, 5]], [50, Z]], body: [[0, AIM.body], [4, [-3, 0, 0]], [14, [-14, 0, 0]], [32, [-13, 0, 0]], [50, Z]],
	head: [[0, [-24, 0, 0]], [4, [4, 0, 0], 'i'], [14, [-4, 0, 0]], [20, [2, 0, 0]], [26, [-4, 0, 0]], [32, [2, 0, 0]], [50, Z]], jaw: [[0, [11, 0, 0]], [4, [-4, 0, 0], 'i'], [12, Z], [20, [-3, 0, 0]], [26, Z], [32, [-3, 0, 0]], [50, Z]], rump: [[0, AIM.rump], [16, [10, 0, 0]], [32, [9, 0, 0]], [50, Z]],
	lid: [[0, [0]], [12, [0.2]], [18, [1]], [23, [0.4]], [29, [1]], [38, [0.6]], [46, [0]]], brow: [[0, [0.6]], [12, [0.6]], [18, [2.6]], [23, [1]], [29, [2.6]], [38, [0]]], puff: [[0, [0.1]], [8, [1.9], 'o'], [18, [0.9]], [23, [1.6]], [30, [0.2]], [50, [0]]], curl: [[0, [14]], [16, [20]], [40, [0]]],
} };
// with somebody inside: hunched, hiccuping
const SICK = { 'body.p': [0, 0.5, 2], body: [1, 0, 0], head: [5, 0, 0], rump: [-3, 0, 0] };
C.queasy = { n: 44, loop: 1, tr: { ...fixed(SICK), curl: [[0, [12]]] }, x(P, t) {
	const h = Math.exp(-(((t - 12) / 3) ** 2)), h2 = Math.exp(-(((t - 30) / 3) ** 2)), k = h + h2, a = wob(t, 44);
	P['body.p'] = [1.5 * (h - h2), 0.5 + 4.5 * k, 2 + 0.8 * a]; P.body = [1 - 4 * k, 2 * a, 4 * (h - h2)]; P.head = [5 - 6 * k, 3 * a, 2 * a]; P.jaw = [3 * k, 0, 0]; P.rump = [-3 + 6 * k, 0, 0]; puff(P, 0.25 + 1.1 * k); faceOf(P, 0.35 + 0.5 * k, 0.6);
} };
C.spit = { n: 48, tr: {
	'body.p': [[0, SICK['body.p']], [8, [0, -1, 8]], [14, [0, 2, 12]], [18, [0, 8, -10], 'q'], [28, [0, 5, -9]], [48, Z]], body: [[0, SICK.body], [14, [6, 0, 0]], [18, [-8, 0, 0], 'q'], [28, [-5, 0, 0]], [48, Z]],
	head: [[0, SICK.head], [14, [10, 0, 0]], [18, [-35, 0, 0], 'q'], [28, [-27, 0, 0]], [40, [2, 0, 0]], [48, Z]], jaw: [[0, Z], [14, Z], [18, [17, 0, 0], 'q'], [28, [13, 0, 0]], [40, [-1, 0, 0]], [48, Z]], rump: [[0, SICK.rump], [14, [-10, 0, 0]], [18, [12, 0, 0], 'q'], [48, Z]],
	tongue1: [[0, Z], [15, Z], [18, [-6, 0, 0], 'q'], [30, [6, 0, 0]], [42, Z]], tongue2: [[0, Z], [15, Z], [18, [10, 0, 0], 'q'], [30, [16, 3, 0]], [42, Z]], tongue3: [[0, Z], [15, Z], [18, [24, 0, 0], 'q'], [30, [34, 4, 0]], [42, Z]],
	lid: [[0, [0.3]], [10, [1]], [18, [1]], [32, [0.6]], [40, [0]]], brow: [[0, [0.6]], [12, [2.2]], [18, [0], 'o']], puff: [[0, [0.3]], [8, [0.8]], [14, [2]], [18, [0], 'q']], curl: [[0, [12]], [14, [24]], [48, [0]]],
} };
// the leap: sinks until the thighs are loaded, goes off like a spring
const LOAD = { 'body.p': [0, -2, 9], body: [-7, 0, 0], head: [-3, 0, 0], rump: [8, 0, 0] };
C.leap_ready = { n: 26, tr: { ...Object.fromEntries(Object.entries(LOAD).map(([k, v]) => [k, [[0, Z], [18, v]]])), brow: [[0, [0]], [18, [1.2]]], puff: [[0, [0]], [10, [0.4]], [18, [1.3]], [26, [1.5]]], lid: [[0, [0]], [6, [0.8]], [11, [0]]], curl: [[0, [0]], [18, [20]]] },
	x(P, t) { const k = clamp((t - 15) / 5, 0, 1); P.body[2] += k * 0.8 * Math.sin(t * 2.6); P['body.p'] = vadd(P['body.p'], [k * 0.5 * Math.sin(t * 2.6), 0, 0]); } };
C.leap_air = { n: 20, loop: 1, tr: { 'body.p': [[0, [0, 12, 0]]], body: [[0, [-14, 0, 0]]], head: [[0, [8, 0, 0]]], jaw: [[0, [2, 0, 0]]], rump: [[0, [12, 0, 0]]], hand_r: [[0, [6, 6, 22, 60, 0]]], hand_l: [[0, [-6, 6, 22, 60, 0]]], foot_r: [[0, [4, 6, 46, 62, 0]]], foot_l: [[0, [-4, 6, 46, 62, 0]]], curl: [[0, [-14]]], brow: [[0, [0.8]]], puff: [[0, [-0.2]]] }, x(P, t) { P.body[2] += 1.5 * wob(t, 20); } };
const FALL = { 'body.p': [0, 14, 0], body: [12, 0, 0], head: [-26, 0, 0], jaw: [6, 0, 0], rump: [4, 0, 0] }, FHR = [-8, 24, -14, -34, 0], FHL = [8, 24, -14, -34, 0], FFR = [-8, 12, 6, 20, 0], FFL = [8, 12, 6, 20, 0];
C.leap_fall = { n: 20, loop: 1, tr: { ...fixed(FALL), hand_r: [[0, FHR]], hand_l: [[0, FHL]], foot_r: [[0, FFR]], foot_l: [[0, FFL]], curl: [[0, [-16]]], brow: [[0, [1.2]]], puff: [[0, [0.4]]] }, x(P, t) { P.body[2] += 1.2 * wob(t, 20); P.jaw = [6 + wob(t, 10), 0, 0]; } };
C.land = { n: 46, tr: {
	'body.p': [[0, FALL['body.p']], [3, [0, -2.6, -3], 'i'], [8, [0, 4, -2], 'o'], [14, [0, -0.6, -1]], [46, Z]], body: [[0, FALL.body], [3, [3, 0, 0], 'i'], [8, [-3, 0, 0]], [14, [1, 0, 0]], [46, Z]], head: [[0, FALL.head], [3, [-8, 0, 0]], [5, [10, 0, 0], 'o'], [14, [-2, 0, 0]], [46, Z]], jaw: [[0, FALL.jaw], [3, [5, 0, 0]], [6, [-1, 0, 0]], [14, [3, 0, 0]], [46, Z]], rump: [[0, FALL.rump], [4, [-8, 0, 0]], [9, [5, 0, 0]], [16, Z]],
	hand_r: [[0, FHR], [3, [-5, 0, -4, 0, 0], 'i'], [30, [-5, 0, -4, 0, 0]], [34, [-2, 4, -2, 6, 0]], [38, H]], hand_l: [[0, FHL], [3, [5, 0, -6, 0, 0], 'i'], [22, [5, 0, -6, 0, 0]], [26, [2, 4, -2, 6, 0]], [30, H]], foot_r: [[0, FFR], [3, H, 'i']], foot_l: [[0, FFL], [3, H, 'i']],
	lid: [[0, [0]], [3, [1]], [12, [0.8]], [20, [0]]], brow: [[0, [1.2]], [4, [2]], [40, [0]]], puff: [[0, [0.4]], [4, [1.9], 'o'], [12, [0.3]], [18, [0.7]], [28, [0]]], curl: [[0, [-16]], [4, [0]]],
} };
// the dive: head down, hands raking the ground apart, gone
C.dive = { n: 40, tr: {
	body: [[0, Z], [10, [-10, 0, 0]], [18, [16, 0, 0], 'i'], [40, [38, 0, 0]]], 'body.p': [[0, Z], [10, [0, 8, 6]], [18, [0, -4, -8], 'i'], [40, [0, -78, -22], 'i']], head: [[0, Z], [10, [-6, 0, 0]], [18, [8, 0, 0]], [40, [10, 0, 0]]], rump: [[0, Z], [18, [-6, 0, 0]], [40, [-16, 0, 0]]], jaw: [[0, Z], [12, [6, 0, 0]], [18, Z]],
	hand_r: [[0, H], [10, [4, 18, -10, -26, 0]], [16, [6, -3, -14, 10, 0], 'i'], [22, [-8, -2, 8, 20, 0]], [28, [4, 4, -8, -16, 0]], [34, [-6, -12, 8, 20, 0]], [40, [-4, -66, 10, 30, 0]]],
	hand_l: [[0, H], [8, H], [14, [-4, 16, -10, -26, 0]], [20, [-6, -3, -14, 10, 0], 'i'], [26, [8, -4, 8, 20, 0]], [32, [-4, 0, -8, -16, 0]], [40, [4, -66, 10, 30, 0]]],
	foot_r: [[0, H], [24, H], [31, [0, 14, 12, 40, 0]], [40, [0, -60, -6, 60, 0]]], foot_l: [[0, H], [20, H], [27, [0, 14, 12, 40, 0]], [40, [0, -62, -6, 60, 0]]],
	lid: [[0, [0]], [14, [0]], [18, [1]]], brow: [[0, [0]], [10, [1]]], puff: [[0, [0]], [10, [0.8]], [18, [0]]], curl: [[0, [0]], [10, [-14]], [18, [16]]],
} };
// mouth first, straight up out of the floor, jaws shut at 9, then it falls back onto its feet (17)
C.burst = { n: 60, tr: {
	'body.p': [[0, [0, -84, 12]], [2, [0, -60, 12]], [7, [0, 26, 4], 'o'], [11, [0, 30, 4]], [17, [0, -2, 0], 'i'], [22, [0, 2.6, 0], 'o'], [27, [0, -0.4, 0]], [60, Z]], body: [[0, [-62, 0, 0]], [7, [-52, 0, 0]], [11, [-40, 0, 0]], [17, [4, 0, 0], 'i'], [22, [-2, 0, 0]], [60, Z]],
	head: [[0, [-26, 0, 0]], [6, [-32, 0, 0]], [9, [6, 0, 0], 'i'], [14, [2, 0, 0]], [17, [-8, 0, 0]], [21, [7, 0, 0]], [28, Z]], jaw: [[0, [16, 0, 0]], [6, [18, 0, 0]], [9, [-4, 0, 0], 'i'], [16, Z], [20, [-1, 0, 0]], [28, [3, 0, 0]], [44, Z]], rump: [[0, [-12, 0, 0]], [10, [14, 0, 0]], [17, [-6, 0, 0]], [28, Z]],
	hand_r: [[0, [10, -70, 20, 30, 0]], [4, [2, -30, 10, 0, 0]], [9, [-8, 44, -2, -40, 0], 'o'], [12, [-8, 46, -4, -40, 0]], [17, [-5, 0, -4, 0, 0], 'i'], [40, [-5, 0, -4, 0, 0]], [44, [-2, 4, -2, 6, 0]], [48, H]],
	hand_l: [[0, [-10, -70, 20, 30, 0]], [4, [-2, -30, 10, 0, 0]], [9, [8, 48, -4, -40, 0], 'o'], [12, [8, 50, -6, -40, 0]], [17, [5, 0, -6, 0, 0], 'i'], [32, [5, 0, -6, 0, 0]], [36, [2, 4, -2, 6, 0]], [40, H]],
	foot_r: [[0, [0, -74, 0, 50, 0]], [7, [0, 0, 4, 30, 0], 'o'], [17, H, 'i']], foot_l: [[0, [0, -74, 0, 50, 0]], [7, [0, 0, 4, 30, 0], 'o'], [17, H, 'i']],
	lid: [[0, [0]], [16, [0]], [18, [1]], [26, [0.7]], [34, [0]]], brow: [[0, [1.4]], [40, [0.4]], [60, [0]]], puff: [[0, [-0.3]], [10, [0.6]], [18, [1.7], 'o'], [28, [0.2]], [60, [0]]], curl: [[0, [-10]], [10, [20]], [17, [0]]],
} };
// 20-66 the ground shakes and the brow lifts; 70 the eyes open and look round; 112-157 hands, shoulders, feet; 172 the mouth
const WR = [-4, 0, -9, 0, 0], WL = [5, 0, -10, 0, 0];
C.wake = { n: 214, tr: {
	'body.p': [[0, [0, -84, 10]], [20, [0, -84, 10]], [66, [0, -49, 10]], [112, [0, -47, 10]], [124, [0, -44, 8]], [134, [0, -28, 8], 'o'], [142, [0, -26, 8]], [158, [0, 4, 6], 'o'], [164, [0, 0, 4]], [170, [0, -1.5, 5]], [178, [0, 9, -6], 'q'], [202, [0, 8, -6]], [214, Z]],
	body: [[0, [-6, 0, 0]], [112, [-6, 0, 0]], [120, [-6, 0, 7]], [134, [-9, 0, -6]], [148, [-8, 0, 4]], [160, Z], [170, [6, 0, 0]], [178, [-15, 0, 0], 'q'], [202, [-13, 0, 0]], [214, Z]],
	head: [[0, [2, 0, 0]], [72, [2, 0, 0]], [88, [2, -7, 0]], [102, [2, 7, 0]], [112, [2, 0, 0]], [134, [-4, 0, 0]], [160, Z], [170, [6, 0, 0]], [178, [-34, 0, 0], 'q'], [200, [-31, 0, 0]], [210, [3, 0, 0], 'i'], [214, Z]], jaw: [[0, Z], [170, Z], [178, [18, 0, 0], 'q'], [200, [16, 0, 0]], [209, Z, 'i'], [214, Z]], rump: [[0, Z], [160, Z], [170, [-5, 0, 0]], [180, [8, 0, 0]], [214, Z]],
	hand_r: [[0, [4, -60, 6, -20, 0]], [110, [4, -56, 6, -60, 0]], [116, [-4, 22, -6, -50, 0], 'o'], [119, [-5, 24, -8, -44, 0]], [123, WR, 'i'], [204, WR], [209, [-2, 4, -4, 6, 0]], [213, H]], hand_l: [[0, [-4, -60, 6, -20, 0]], [124, [-4, -50, 6, -60, 0]], [130, [5, 26, -6, -50, 0], 'o'], [133, [6, 28, -8, -44, 0]], [137, WL, 'i'], [198, WL], [203, [2, 4, -4, 6, 0]], [207, H]],
	foot_r: [[0, [0, -60, 0, 20, 0]], [138, [0, -40, 0, 20, 0]], [146, [-2, 10, 0, 20, 0], 'o'], [151, H, 'i']], foot_l: [[0, [0, -60, 0, 20, 0]], [144, [0, -36, 0, 20, 0]], [152, [2, 10, 0, 20, 0], 'o'], [157, H, 'i']],
	lid: [[0, [1]], [70, [1]], [84, [0.1]], [93, [0]], [95, [1]], [98, [0]], [170, [0]], [174, [0.8]], [178, [0], 'o']], brow: [[0, [1.4]], [68, [1.4]], [84, [0]], [112, [0.8]], [170, [1.6]], [178, [-0.6], 'o'], [200, [0.8]], [214, [0]]],
	puff: [[0, [0]], [160, [0.3]], [170, [1.3]], [180, [0.1], 'o'], [202, [0.2]], [208, [0.7]], [214, [0]]], curl: [[0, [0]], [112, [0]], [118, [-16]], [123, [18]], [200, [14]], [214, [0]]], tongue1: [[0, Z], [172, Z], [180, [-6, 0, 0]], [200, [-4, 0, 0]], [208, Z]], tongue3: [[0, Z], [172, Z], [180, [20, 0, 0]], [200, [16, 0, 0]], [208, Z]],
}, x(P, t) { const k = clamp((t - 176) / 3, 0, 1) * clamp((203 - t) / 3, 0, 1), r = hump(t, 18, 68); P.head[2] += k * 1.7 * Math.sin(t * 2.1); P.jaw[0] += k * 1.6 * Math.sin(t * 2.7); P['body.p'] = vadd(P['body.p'], [r * 0.6 * Math.sin(t * 2.4), 0, 0]); } };
C.sink = { n: 60, tr: {
	'body.p': [[0, Z], [10, [0, 3, 0]], [60, [0, -86, 8], 'i']], head: [[0, Z], [12, [-8, 0, 0]], [24, [4, 0, 0]]], lid: [[0, [0]], [14, [0.5]], [30, [1]]], puff: [[0, [0]], [12, [0.9]], [40, [0]]],
	hand_r: [[0, H], [34, H], [60, [4, -70, 6, -20, 0], 'i']], hand_l: [[0, H], [34, H], [60, [-4, -70, 6, -20, 0], 'i']], foot_r: [[0, H], [20, H], [60, [0, -80, 0, 20, 0], 'i']], foot_l: [[0, H], [20, H], [60, [0, -80, 0, 20, 0], 'i']],
} };
// staggers, one last croak at a sky it never reached, then the front legs go, then the rest; the jaw hits after the body and the light goes out
C.death = { n: 150, tr: {
	'body.p': [[0, Z], [6, [4, 6, 8], 'q'], [16, [7, 1, 4]], [26, [-6, 3, 2]], [36, [-3, 0, 4]], [52, [0, 13, 4]], [74, [0, 14, 3]], [82, [3, 4, -5], 'i'], [85, [3, 7, -5], 'o'], [94, [6, -3.2, -8], 'i'], [99, [6, -1.6, -8], 'o'], [104, [6, -3.2, -8], 'i'], [150, [6, -4.2, -8]]],
	body: [[0, Z], [6, [-14, 5, 4], 'q'], [16, [3, 5, 7]], [26, [2, -5, -8]], [36, [4, 0, -2]], [52, [-25, 0, 0]], [74, [-27, 0, 0]], [82, [6, 2, 7], 'i'], [85, [5, 2, 7]], [94, [3, 3, 10], 'i'], [99, [2, 3, 8]], [104, [3, 3, 9]]],
	head: [[0, Z], [6, [-20, 0, 8], 'q'], [16, [6, 8, 4]], [26, [4, -8, -5]], [36, [8, 0, 0]], [52, [-24, 0, 0]], [74, [-27, 0, 0]], [84, [4, 0, 6], 'i'], [94, [-10, 4, 8]], [99, [-18, 5, 9], 'o'], [106, [-3, 6, 8], 'i'], [110, [-5, 6, 8]], [116, [-2, 6, 8]], [150, [-1, 6, 8]]],
	jaw: [[0, Z], [6, [14, 0, 0], 'q'], [20, [4, 0, 0]], [36, Z], [52, [12, 0, 0]], [74, [10, 0, 0]], [84, [4, 0, 0]], [96, [3, 0, 0]], [150, [2, 0, 0]]], rump: [[0, Z], [16, [4, 6, 0]], [26, [4, -6, 0]], [52, [16, 0, 0]], [74, [16, 0, 0]], [94, [-4, 0, 4], 'i'], [99, [1, 0, 4]], [104, [-4, 0, 4]]],
	hand_r: [[0, H], [12, H], [16, [-5, 7, -4, -10, 0]], [20, [-9, 0, -4, 0, 0], 'i'], [76, [-9, 0, -4, 0, 0]], [84, [-16, 0, -12, 0, 0]], [150, [-17, 0, -13, 0, 0]]], hand_l: [[0, H], [22, H], [26, [6, 7, -3, -10, 0]], [30, [9, 0, -5, 0, 0], 'i'], [74, [9, 0, -5, 0, 0]], [82, [15, 0, 2, 0, 0]], [150, [17, 0, 5, 0, 0]]],
	lid: [[0, [0]], [4, [1], 'o'], [14, [0.2]], [24, [0.7]], [34, [0.3]], [48, [0]], [74, [0]], [94, [0.6]], [112, [0.45]], [132, [1]]], brow: [[0, [0]], [8, [-1]], [40, [-0.4]], [74, [-1]], [100, [0.4]], [130, [1]]],
	puff: [[0, [0]], [8, [1]], [30, [0.2]], [44, [1.8]], [54, [0.6], 'o'], [62, [1.4]], [70, [0.3]], [96, [1.6], 'o'], [150, [-0.5]]], curl: [[0, [0]], [50, [22]], [74, [18]], [96, [-8]], [150, [10]]],
	tongue1: [[0, Z], [90, Z], [106, [5, 6, 0]]], tongue2: [[0, Z], [90, Z], [106, [9, 10, 0]]], tongue3: [[0, Z], [90, Z], [106, [24, 12, 0]]],
}, x(P, t) { const k = hump(t, 50, 76); P.head[2] += k * 1.4 * Math.sin(t * 1.9); P.jaw[0] += k * 2 * Math.sin(t * 1.2); } };

function poseAt(M, clip, t, warm = {}) {
	const c = C[clip], P = {}, g = (k, d) => c.tr[k] ? at(c.tr[k], t) : d;
	for (const k of Object.keys(c.tr)) if (M.B[k.replace(/\.[ps]$/, '')] && !/^(hand|foot)_/.test(k)) P[k] = g(k).slice();
	for (const k of ['body', 'head', 'jaw', 'rump', 'tongue1', 'tongue2', 'tongue3', 'body.p']) P[k] = P[k] || [0, 0, 0];
	faceOf(P, g('lid', [0])[0], g('brow', [0])[0]); puff(P, g('puff', [0])[0]); curl(P, g('curl', [0])[0]);
	if (c.x) c.x(P, t);
	P.jaw[0] = Math.max(P.jaw[0], P.head[0] - 2.5); // the jaws meet at the teeth, they never pass through each other
	for (const l of LIMBS) warm[l.key] = solveLimb(M, P, l, g(l.key, H), warm[l.key]);
	return P;
}
function bake(M) {
	const out = {}, R = v => Math.round(v * 100) / 100;
	for (const [name, c] of Object.entries(C)) {
		const warm = {}; let frames = [];
		for (let t = 0; t <= c.n; t++) frames.push(poseAt(M, name, t, warm));
		if (c.loop) { frames = frames.map((f, t) => poseAt(M, name, t, warm)); frames[c.n] = frames[0]; } // second lap: the solver has settled
		const bones = {};
		for (const k of new Set(frames.flatMap(Object.keys))) {
			const [b, ch] = k.split('.'), d = ch === 's' ? 1 : 0, v = frames.map(f => f[k] || [d, d, d]); if (!M.B[b]) throw new Error(name + ' ' + k);
			if (!ch) for (let i = 1; i < v.length; i++) v[i] = v[i].map((q, j) => { while (q - v[i - 1][j] > 180) q -= 360; while (q - v[i - 1][j] < -180) q += 360; return q; });
			if (!/^(lid|eyelid|jaw|rump|head)/.test(b) && v.every(q => q.every(x => Math.abs(x - d) < (d ? 0.002 : 0.02)))) continue; // the game adds to those bones, so they are always keyed
			const tol = ch === 's' ? 0.004 : ch === 'p' ? 0.05 : 0.12, keep = [0]; // drop keys a straight line already covers
			for (let i = 0; i < v.length - 1;) { let j = i + 1; while (j + 1 < v.length) { let ok = true; for (let m = i + 1; m <= j && ok; m++) ok = v[m].every((q, a) => Math.abs(q - (v[i][a] + (v[j + 1][a] - v[i][a]) * (m - i) / (j + 1 - i))) < tol); if (!ok) break; j++; } keep.push(j); i = j; }
			const tr = {}; /* "1.00", never "1": JS moves whole-number keys to the front, and GeckoLib plays them in file order */ for (const i of keep) tr[(i / 20).toFixed(2)] = v[i].map(ch === 's' ? x => Math.round(x * 1000) / 1000 : R);
			(bones[b] = bones[b] || {})[ch === 's' ? 'scale' : ch === 'p' ? 'position' : 'rotation'] = tr;
		}
		out['animation.eclipse_toad.' + name] = { loop: c.loop ? true : 'hold_on_last_frame', animation_length: c.n / 20, bones };
	}
	return { format_version: '1.8.0', animations: out };
}
module.exports = { C, poseAt, bake, world, LIMBS };
