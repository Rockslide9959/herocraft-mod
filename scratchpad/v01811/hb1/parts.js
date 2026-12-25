// Hulkbuster 1 suit-up concept: the suit's own model and skin cut into thick pieces, the workshop pod, the pilot.
// Units: model px (1/16 block). +Y up, the suit faces -Z, its right = -X. cine.js wants px * K.
'use strict';
const L = require('../../lib_concept_models.js'), SC = require('../hb2/scenes.js');
const HB = SC.hb1(), N = { north: [0, 0, -1], south: [0, 0, 1], east: [1, 0, 0], west: [-1, 0, 0], up: [0, 1, 0], down: [0, -1, 0] };
const AX = { north: [0, 1], south: [0, 1], east: [2, 1], west: [2, 1], up: [0, 2], down: [0, 2] }; // axis of s, axis of t
const inf = 1e3, ALL = [-inf, -inf, -inf, inf, inf, inf];
// ---- textures: the skin, its primed-metal undercoat (where an outer plate is still missing), the inside, plain edges
const SK = { tex: HB.tex, glow: HB.glow, TW: 64, TH: 64 };
const mk = f => { const M = { tex: Buffer.alloc(64 * 64 * 4), glow: Buffer.alloc(64 * 64 * 4), TW: 64, TH: 64 }; for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) { const i = (y * 64 + x) * 4, c = f(x, y, i); for (let k = 0; k < 3; k++) M.tex[i + k] = Math.max(0, Math.min(255, Math.round(c[k]))); M.tex[i + 3] = 255; } return M; };
const UNDER = mk((x, y, i) => { const h = L.hash3(x, y, 7), g = (HB.tex[i] * 0.5 + HB.tex[i + 1] * 0.3 + HB.tex[i + 2] * 0.2) / 100, b = (x % 4 === 0 || y % 4 === 0) ? 0.78 : (x % 4 === 2 && y % 4 === 2) ? 1.35 : 1; if (x % 4 === 2 && y % 4 === 2) return [126, 128, 136]; return [104, 30, 24].map(v => v * (0.6 + 0.4 * g) * b * (0.92 + 0.16 * h)); });
const DARK = mk((x, y) => { const h = L.hash3(x, y, 3), h2 = L.hash3(x >> 1, y >> 2, 5); if (x % 4 === 0 || y % 4 === 0) return [24, 25, 30]; if (h2 > 0.8) return y % 2 ? [108, 112, 122] : [72, 76, 86]; if (h2 > 0.7) return [138, 40, 26]; if (h2 > 0.65) return [160, 124, 56]; return [44 + h * 10, 46 + h * 10, 54 + h * 10]; });
const EDGE = mk((x, y) => { const h = L.hash3(x, y, 9); return [104 + h * 22, 106 + h * 22, 116 + h * 22]; });
const fp = L.facePoint, vsub = L.vsub;
const cubes = {}; for (const b of HB.bones) cubes[b.name] = b.name === 'backpack' ? [null, b.cubes[0]] : b.cubes.slice(0, 2); // the back's raised layer is a bone of its own
const opaque = (x, y) => x >= 0 && y >= 0 && x < 64 && y < 64 && HB.tex[(y * 64 + x) * 4 + 3] > 127;
// one face of one cube inside a clip box, snapped to the skin's pixels; T = thickness inward
function slab(out, bone, layer, f, clip, o = {}) {
	const c = cubes[bone][layer], r = c && c.uv[f]; if (!r) return; const [a, b] = AX[f], nw = Math.abs(r.w), nh = Math.abs(r.h);
	const rng = (ax, st, n) => { const v0 = fp(c, f, 0, 0)[ax], v1 = fp(c, f, st ? 0 : 1, st ? 1 : 0)[ax]; let p = (clip[ax] - v0) / (v1 - v0), q = (clip[ax + 3] - v0) / (v1 - v0); if (p > q) [p, q] = [q, p]; return [Math.max(0, Math.round(p * n)), Math.min(n, Math.round(q * n))]; };
	const [s0, s1] = rng(a, 0, nw), [t0, t1] = rng(b, 1, nh); if (s1 <= s0 || t1 <= t0) return; const n = N[f], pt = (s, t, d = 0) => fp(c, f, s / nw, t / nh).map((v, i) => v - n[i] * d), uv = (s, t) => [r.u + s / nw * r.w, r.v + t / nh * r.h];
	const Q = (S0, S1, T0, T1, d) => [pt(S0, T1, d), pt(S1, T1, d), pt(S1, T0, d), pt(S0, T0, d)], U = (S0, S1, T0, T1) => [uv(S0, T1), uv(S1, T1), uv(S1, T0), uv(S0, T0)];
	const lift = o.lift || 0, l = bone === 'head' ? 'eyes' : 'reactor', M = o.under ? UNDER : SK; const push = (p, nn, u, m, x = {}) => out.push(Object.assign({ p, n: nn, uv: u, M: m, l, metal: 0.75 }, x));
	push(Q(s0, s1, t0, t1, -lift), n, U(s0, s1, t0, t1), M, layer ? { cut: 1, two: 1 } : {});
	const Tn = s => vsub(pt(s + 1, 0), pt(s, 0)), sv = L.vnorm(Tn(0)), tv = L.vnorm(vsub(pt(0, 1), pt(0, 0))), neg = v => v.map(x => -x);
	if (layer) { // raised pixels: real little walls down to the plate under them
		const D = 0.5, tx = (s, t) => { const q = uv(s + 0.5, t + 0.5); return [Math.floor(q[0]), Math.floor(q[1])]; }, on = (s, t) => s >= s0 && s < s1 && t >= t0 && t < t1 && opaque(...tx(s, t));
		for (let t = t0; t < t1; t++) for (let s = s0; s < s1; s++) { if (!on(s, t)) continue; const u = [uv(s, t + 1), uv(s + 1, t + 1), uv(s + 1, t), uv(s, t)]; const w = (p1, p2, nn) => push([...[p1, p2].map(q => pt(q[0], q[1], D)), pt(p2[0], p2[1]), pt(p1[0], p1[1])], nn, u, SK);
			if (!on(s - 1, t)) w([s, t], [s, t + 1], neg(sv)); if (!on(s + 1, t)) w([s + 1, t], [s + 1, t + 1], sv); if (!on(s, t - 1)) w([s, t], [s + 1, t], neg(tv)); if (!on(s, t + 1)) w([s, t + 1], [s + 1, t + 1], tv); }
		return;
	}
	const T = o.T || 1.2; push(Q(s0, s1, t0, t1, T), neg(n), U(s0, s1, t0, t1), DARK, { metal: 0.3 }); const u = U(s0, s1, t0, t1);
	for (const [p1, p2, nn] of [[[s0, t0], [s0, t1], neg(sv)], [[s1, t0], [s1, t1], sv], [[s0, t0], [s1, t0], neg(tv)], [[s0, t1], [s1, t1], tv]]) push([pt(...p1, T), pt(...p2, T), pt(...p2, -lift), pt(...p1, -lift)].map(v => v.map((x, i) => x - nn[i] * 0.05)), nn, u, EDGE);
}
const P = {}, piece = (n, fn) => { P[n] = []; fn(P[n]); return P[n]; };
const both = (o, bone, f, clip, q) => { slab(o, bone, 0, f, clip, q); slab(o, bone, 1, f, clip, q); };
const LEG = ['thigh_', 'shin_', 'foot_'];
piece('back', o => { slab(o, 'chest', 0, 'south', ALL); slab(o, 'backpack', 1, 'south', ALL); for (const f of ['east', 'west']) both(o, 'chest', f, [-inf, -inf, 0, inf, 27.1, inf]); slab(o, 'chest', 0, 'down', [-inf, -inf, 0, inf, inf, inf]); for (const s of ['r', 'l']) for (const b of LEG) { both(o, b + s, 'south', ALL); slab(o, b + s, 0, s === 'r' ? 'west' : 'east', [-inf, -inf, 0, inf, inf, inf], { under: 1 }); if (b === 'foot_') slab(o, b + s, 0, 'down', [-inf, -inf, 0, inf, inf, inf]); } });
for (const [s, side] of [['r', 'west'], ['l', 'east']]) { const m = s === 'r' ? -1 : 1, X = (a, b) => m < 0 ? [-b, -a] : [a, b], cl = (x, y, z) => { const q = X(...x); return [q[0], y[0], z[0], q[1], y[1], z[1]]; };
	piece('legF_' + s, o => { for (const b of LEG) { slab(o, b + s, 0, 'north', ALL, { under: 1 }); slab(o, b + s, 0, side, [-inf, -inf, -inf, inf, inf, 0], { under: 1 }); if (b === 'foot_') slab(o, b + s, 0, 'down', [-inf, -inf, -inf, inf, inf, 0]); } });
	piece('chestF_' + s, o => { slab(o, 'chest', 0, 'north', cl([0, 9], [-inf, inf], [-inf, inf]), { under: 1, T: 1.1 }); both(o, 'chest', side, [-inf, -inf, -inf, inf, 27.1, 0]); slab(o, 'chest', 0, 'down', cl([0, 9], [-inf, inf], [-inf, 0])); });
	piece('fore_' + s, o => { for (const b of ['forearm_', 'hand_']) for (const f of ['north', 'south', 'east', 'west']) both(o, b + s, f, ALL, { T: 1 }); both(o, 'hand_' + s, 'down', ALL, { T: 1 }); });
	piece('shoulder_' + s, o => { for (const f of ['north', 'south', side, 'up']) both(o, 'arm_' + s, f, ALL, { T: 0.9 }); });
	piece('helmS_' + s, o => both(o, 'head', side, ALL, { T: 0.8 }));
	const pl = (n, bones, f, clip) => piece(n, o => { for (const b of bones) both(o, b, f, clip || ALL, { lift: 0.05, T: 1 }); });
	pl('plShin_' + s, ['shin_' + s, 'foot_' + s], 'north'); pl('plThigh_' + s, ['thigh_' + s], 'north'); pl('plShinO_' + s, ['shin_' + s, 'foot_' + s], side); pl('plThighO_' + s, ['thigh_' + s], side);
}
piece('plChest', o => both(o, 'chest', 'north', [-inf, 27.1, -inf, inf, inf, inf], { lift: 0.05, T: 1 })); piece('plBelly', o => both(o, 'chest', 'north', [-inf, -inf, -inf, inf, 27.1, inf], { lift: 0.05, T: 1 }));
piece('collar', o => slab(o, 'chest', 1, 'up', ALL)); { const q = P.collar[0]; if (q) for (const s of [0]) q.two = 1; }
piece('helmB', o => { both(o, 'head', 'south', ALL, { T: 0.8 }); both(o, 'head', 'up', ALL, { T: 0.8 }); }); piece('visor', o => both(o, 'head', 'north', ALL, { T: 1 }));
// ---- the whole suit, for once it is closed: every cube, posed by bones { r, p }
const whole = []; for (const b of HB.bones) cubes[b.name].forEach((c, i) => { if (!c) return; for (const f of L.FACES) if (c.uv[f]) { const o = []; slab(o, b.name, i, f, ALL, { T: 0.6 }); for (const q of o) if (q.M !== DARK && q.M !== EDGE) whole.push(Object.assign(q, { b: b.name })); } });
for (const s of ['r', 'l']) for (const [b, y0, y1] of [['thigh_', 6.8, 12], ['shin_', 5, 11]]) { const m = s === 'r' ? -1 : 1, c = { from: [m < 0 ? -5.7 : 0.4, y0, -2.7], to: [m < 0 ? -0.4 : 5.7, y1, 2.7] }; for (const f of L.FACES) whole.push({ p: [[0, 1], [1, 1], [1, 0], [0, 0]].map(([a, t]) => fp(c, f, a, t)), n: N[f], uv: [[4, 26], [8, 26], [8, 22], [4, 22]], M: UNDER, l: 'reactor', metal: 0.5, b: b + s }); } // the joint inside a bent knee
function bones(pose = {}) { const W = {}; for (const b of HB.bones) { const q = pose[b.name] || {}, m = L.rotJ(q.r || [0, 0, 0]), mp = L.mv3(m, b.pivot), o = q.p || [0, 0, 0], l = L.aff(m, b.pivot.map((v, i) => v + o[i] - mp[i])); W[b.name] = b.parent ? L.affMul(W[b.parent], l) : l; } return W; }
// ---- the pod: a plain box model with its own painted texture. Origin: under the suit's middle, on the ground
const R = new L.Model('pod', { TW: 512, D: 1 }), B = (n, par, piv) => R.bone(n, par || null, piv || [0, 0, 0]);
B('pod'); for (const s of [-1, 1]) for (const z of [-6, 11]) R.cbox('pod', [s * 15.5, 1, z], [4, 2, 4], 'steel');
R.box('pod', -18, 2, 6, 18, 7, 13, 'dark'); for (const s of [-1, 1]) { R.box('pod', s * 15, 2, -5, s * 18, 7, 6, 'dark'); R.box('pod', s * 15.5, 7, -5, s * 18, 72, 13, 'red'); R.box('pod', s * 14.8, 7, -5.4, s * 18.4, 72, -3.6, 'steel'); R.box('pod', s * 13.6, 9, 9.4, s * 14.8, 60, 10.2, 'lamp'); R.box('pod', s * 5, 9, 9, s * 6.4, 71, 10, 'rail'); }
for (const y of [41, 62]) R.box('pod', -15.5, y, 10.4, 15.5, y + 3, 12, 'steel'); R.box('pod', -18, 72, -8, 18, 75, 13, 'steel'); R.box('pod', -14, 75, -5, 14, 78, 10, 'red'); R.box('pod', -18, 63, -8, 18, 72, -7, 'band'); R.box('pod', -15.5, 64, -13, 15.5, 71, -8, 'hood'); R.box('pod', -14.5, 63.4, -12.4, 14.5, 64, -8, 'dark'); R.box('pod', -14, 70.6, -4, 14, 72, 9, 'wall'); R.box('pod', -8, 71, -2, 8, 71.6, 4, 'dark');
for (const [n, m] of [['bdoor_r', -1], ['bdoor_l', 1]]) { B(n, 'pod', [18 * m, 0, 13]); R.box(n, 0.1 * m, 7, 12.6, 18 * m, 72, 14.6, 'door'); R.box(n, 1.5 * m, 9, 12.2, 16.5 * m, 70, 12.6, 'rack'); }
for (const [n, m] of [['door_r', -1], ['door_l', 1]]) { B(n, 'pod', [18 * m, 0, -5]); R.box(n, 0.1 * m, 2, -8, 18 * m, 63, -5.6, 'door'); R.box(n, 1.5 * m, 5, -5.6, 16.5 * m, 60, -5, 'rack'); for (const y of [20, 34, 47]) R.box(n, 3 * m, y, -5.2, 15 * m, y + 1.2, -4.2, 'steel'); R.box(n, 2 * m, 56, -5.3, 16 * m, 58, -4.6, 'lamp'); }
B('mast', 'pod', [0, 38, 9]); R.box('mast', -2.2, 40.6, 4.6, 2.2, 44.4, 10.6, 'steel'); R.box('mast', -4.4, 40, 3.7, 4.4, 43, 5, 'gold');
for (const [s, m] of [['r', -1], ['l', 1]]) {
	B('post_' + s, 'pod', [13.6 * m, 64, -10.5]); R.box('post_' + s, m * 13.6 - 0.7, 10, -11.2, m * 13.6 + 0.7, 64, -9.8, 'rail'); R.box('post_' + s, m * 13.6 - 1.1, 9, -11.6, m * 13.6 + 1.1, 11, -9.4, 'gold');
	B('drop_' + s, 'pod', [9 * m, 72, 6]); R.box('drop_' + s, m * 9 - 0.7, 42, 5.3, m * 9 + 0.7, 72, 6.7, 'rail'); R.box('drop_' + s, m * 9 - 1.4, 40.6, 4.6, m * 9 + 1.4, 42.6, 7.2, 'gold');
	// the arm: shoulder block, two thick links (built along -Y from their joint), palm and two fingers
	B('sho_' + s, 'pod', [13 * m, 54, 5]); R.cbox('sho_' + s, [13 * m, 54, 5], [4.6, 5, 5], 'gold'); B('up_' + s, null, [0, 0, 0]); R.box('up_' + s, -1.7, -20, -1.7, 1.7, 0, 1.7, 'link'); R.cbox('up_' + s, [0, -20, 0], [4.2, 4.2, 4.2], 'gold'); R.box('up_' + s, -2.2, -13, -2.2, 2.2, -6, 2.2, 'red'); B('lo_' + s, null, [0, 0, 0]); R.box('lo_' + s, -1.5, -12, -1.5, 1.5, 0, 1.5, 'link'); R.box('lo_' + s, -1.9, -11, -1.9, 1.9, -5, 1.9, 'red'); B('rod_' + s, null, [0, 0, 0]); R.box('rod_' + s, -0.8, -20, -0.8, 0.8, 0, 0.8, 'rail');
	B('palm_' + s, null, [0, 0, 0]); R.box('palm_' + s, -2, -2, -2, 2, 2, 0, 'steel'); R.box('palm_' + s, -1.4, -1.4, -3.2, 1.4, 1.4, -2, 'gold'); for (const k of ['a', 'b']) { B('fin_' + k + '_' + s, null, [0, 0, 0]); R.box('fin_' + k + '_' + s, -1.3, -0.5, -0.6, 1.3, 0.5, 3.2, 'steel'); R.box('fin_' + k + '_' + s, -1.0, k === 'a' ? -0.9 : 0.5, 1.2, 1.0, k === 'a' ? -0.5 : 0.9, 3.0, 'dark'); }
}
B('car'); R.cbox('car', [0, 0, 0], [2.8, 2.6, 2.8], 'gold'); B('brk'); R.cbox('brk', [0, 0, 0], [1, 1, 1], 'steel');
R.paint((c, f, s, t, p, q) => { const h = L.hash3(Math.round(p[0] * 2) + 99, Math.round(p[1] * 2), Math.round(p[2] * 2) + 99), e = q.ePx, k = 0.92 + 0.16 * h, z = v => L.mul(v, k); const ed = q.i === 0 || q.j === 0 || q.i === q.w - 1 || q.j === q.h - 1, big = q.w > 5 && q.h > 5;
	switch (c.mat) {
		case 'red': case 'band': case 'hood': { if (big && ed) return [z([92, 14, 10])]; const y = Math.floor(p[1]); if (c.mat === 'red' && q.h > 40 && (y % 16 === 0)) return [z([84, 12, 10])]; if (c.mat === 'red' && q.h > 40 && y % 16 === 1) return [z([206, 164, 74])]; if (c.mat !== 'red' && big && (q.j === q.h - 2)) return [z([206, 164, 74])]; return [z([158, 26, 18])]; }
		case 'door': { if (f !== (c.bone[0] === 'b' ? 'south' : 'north')) return [z([70, 72, 80])]; const x = Math.abs(p[0]), y = p[1]; const r = Math.hypot(x, y - 40); if (r < 6.6) { if (r > 5.4) return [z([214, 172, 84])]; if (r > 4) return [z([72, 74, 84])]; return [z([150, 226, 246]), 255, [110, 205, 240]]; } if (x < 1.1) return [z([40, 42, 48])]; if (ed) return [z([92, 14, 10])]; const g = Math.abs(x - 12.5) < 0.6 || Math.abs((y - 40) % 13) < 0.5 && Math.abs(y - 40) > 6; if (g) return [z([206, 164, 74])]; const sh = y > 53 || y < 12 ? 0.8 : 1; return [z(L.mul([164, 27, 18], sh))]; }
		case 'rack': case 'wall': { if (ed) return [z([28, 30, 36])]; const x = Math.floor(p[0] + 40), y = Math.floor(p[1]); if (y % 8 === 0 || x % 8 === 0) return [z([34, 36, 42])]; if (x % 8 === 1 && y % 8 === 1) return [z([128, 132, 142])]; const g = L.hash3(x >> 2, y >> 2, 4); if (g > 0.93) return [z([110, 210, 240]), 255, [60, 150, 190]]; if (g > 0.8) return [z(y % 2 ? [86, 90, 100] : [62, 66, 76])]; return [z([56, 59, 68])]; }
		case 'lamp': return [[190, 240, 255], 255, [130, 215, 250]]; case 'gold': return [z(ed && big ? [150, 112, 46] : [204, 162, 76])]; case 'dark': return [z([42, 44, 52])];
		case 'rail': return [z((Math.floor(p[1]) % 4 === 0) ? [84, 88, 98] : [140, 145, 156])]; case 'link': return [z(Math.floor(p[1] + 40) % 5 === 0 ? [48, 50, 58] : [112, 116, 126])]; default: return [z(ed && big ? [92, 95, 104] : [132, 136, 146])]; } });
const RF = {}; const RN = N; for (const b of R.bones) RF[b.name] = b.cubes.flatMap(c => L.FACES.map(f => { const r = c.uv[f]; return { p: [[0, 1], [1, 1], [1, 0], [0, 0]].map(([s, t]) => fp(c, f, s, t)), n: RN[f], uv: [[0, 1], [1, 1], [1, 0], [0, 0]].map(([s, t]) => [r.u + s * r.w, r.v + t * r.h]), M: R, l: 'pod', metal: 0.7 }; }));
// ---- the pilot, 1.8 blocks, by parts
const PER = SC.person(), PF = {}; for (const b of PER.bones) PF[b.name] = b.cubes.flatMap(c => L.FACES.map(f => { const r = c.uv[f]; return { p: [[0, 1], [1, 1], [1, 0], [0, 0]].map(([s, t]) => fp(c, f, s, t).map(v => v * 0.9375)), n: N[f], uv: [[0, 1], [1, 1], [1, 0], [0, 0]].map(([s, t]) => [r.u + s * r.w, r.v + t * r.h]), M: PER, l: 'one', metal: 0 }; }));
module.exports = { L, P, whole, bones, RF, PF, HB, slab };
