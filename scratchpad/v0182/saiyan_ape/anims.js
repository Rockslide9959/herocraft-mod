// v0.18.2 Great Ape clips. A frame is [tick, pose, opts]; pose = rotation offsets on the hunched rest pose. Root height is solved so the
// lowest foot (opts.all: any part, opts.air: not at all) stands on the ground. Impact ticks match SaiyanApe's constants.
'use strict';
const L = require('./lib.js'); const { ARMOR } = require('./ape.js');
const AL = { hp: 'hips', t: 'torso', c: 'chest', n: 'neck', h: 'head', j: 'jaw', ra: 'right_arm', la: 'left_arm', rf: 'right_forearm', lf: 'left_forearm', rh: 'right_hand', lh: 'left_hand',
	rg: 'right_fingers', lg: 'left_fingers', rl: 'right_leg', ll: 'left_leg', rs: 'right_shin', ls: 'left_shin', rt: 'right_foot', lt: 'left_foot', re: 'right_ear', le: 'left_ear', pr: 'armor_pad_right', pl: 'armor_pad_left', ff: 'flap_front' };
const ALL = Object.values(AL);
const solid = c => !ARMOR.test(c.bone) && !/lock|shag|spike/.test(c.paint) && !/tail/.test(c.bone);
const FEET = c => /foot/.test(c.bone);
const ex = p => { const o = {}; for (const [k, v] of Object.entries(p)) if (k !== 'root') o[AL[k] || k] = typeof v === 'number' ? [v, 0, 0] : v; return o; };
/** Both sides at once: A = arm [x, out], F = forearm, L = leg [x, out], S = shin, T = foot, G = fingers, P = pads up. */
function both(o) {
	const p = Object.assign({}, o); const two = (K, a, b, f) => { if (o[K] == null) return; const v = Array.isArray(o[K]) ? o[K] : [o[K], 0]; p[a] = f(v, 1); p[b] = f(v, -1); delete p[K]; };
	two('A', 'ra', 'la', (v, s) => [v[0], (v[2] || 0) * s, v[1] * s]); two('F', 'rf', 'lf', (v, s) => [v[0], 0, v[1] * s]); two('L', 'rl', 'll', (v, s) => [v[0], (v[2] || 0) * s, v[1] * s]);
	two('S', 'rs', 'ls', v => [v[0], 0, 0]); two('T', 'rt', 'lt', v => [v[0], 0, 0]); two('G', 'rg', 'lg', v => [v[0], 0, 0]); two('H', 'rh', 'lh', v => [v[0], 0, 0]); two('P', 'pr', 'pl', (v, s) => [0, 0, v[0] * s]);
	return p;
}
const mirror = p => { const o = {}; for (const [k, v] of Object.entries(p)) { let m = k; if (/^[rl][aflshtge]$/.test(k)) m = (k[0] === 'r' ? 'l' : 'r') + k[1]; else if (k === 'pr') m = 'pl'; else if (k === 'pl') m = 'pr'; o[m] = Array.isArray(v) ? (k === 'root' ? [-v[0], v[1], v[2]] : [v[0], -v[1], -v[2]]) : v; } return o; };
/** Bends the elbow (and lifts the shoulder a little) until that hand is no longer under the ground. */
function plant(M, pose, root, S) {
	const hand = c => new RegExp('^' + S + '_(hand|fingers|thumb|forearm)$').test(c.bone) && solid(c), low = q => M.bounds(M.world(q, root), hand).lo[1];
	if (low(pose) >= -0.6) return;
	const a = pose[S + '_arm'] || [0, 0, 0], f = pose[S + '_forearm'] || [0, 0, 0]; let best = null;
	for (let da = -60; da <= 60; da += 5) for (let df = -110; df <= 30; df += 5) for (const dz of [0, 12, 24]) {
		const cost = Math.abs(da) * (da > 0 ? 3 : 1) + Math.abs(df) * (df > 0 ? 2 : 0.8) + dz; if (best && cost >= best.cost) continue;
		const q = Object.assign({}, pose, { [S + '_arm']: [a[0] + da, a[1], a[2] + (S === 'right' ? dz : -dz)], [S + '_forearm']: [f[0] + df, f[1], f[2]] });
		if (low(q) >= -0.6) best = { cost, q };
	}
	if (best) Object.assign(pose, best.q);
}
function clips(M) {
	const A = {}, frames = {};
	const clip = (name, len, loop, fr, opts = {}) => {
		const out = {}, list = [];
		for (const [tk, p0, o = {}] of fr) {
			const p = both(p0), pose = ex(p), r = (p.root || [0, 0, 0]).slice();
			if (!o.air) r[1] += -M.bounds(M.world(pose, [r[0], 0, r[2]]), o.all ? solid : FEET).lo[1] + (o.lift || 0);
			if (!o.air) for (const S of ['right', 'left']) plant(M, pose, r, S);
			const low = M.bounds(M.world(pose, r), c => solid(c) && /head|jaw|chest/.test(c.bone)).lo[1]; if (low < -1 && !o.air) console.log('head in the ground', name, tk, low.toFixed(1));
			list.push({ t: tk, pose, root: r });
			const key = (tk / 20).toFixed(3), ease = o.ease || 'catmullrom', R = v => v.map(x => Math.round(x * 100) / 100);
			for (const b of ALL) { if (!M.B[b]) throw new Error(b); (out[b] = out[b] || { rotation: {} }).rotation[key] = { vector: R(pose[b] || [0, 0, 0]), easing: ease }; }
			(out.root = out.root || { position: {} }).position[key] = { vector: R(r), easing: ease };
		}
		A['animation.great_ape.' + name] = Object.assign(loop === true ? { loop: true } : loop === 'hold' ? { loop: 'hold_on_last_frame' } : {}, { animation_length: len / 20, bones: out });
		frames[name] = list;
	};
	// ---- breathing: the whole chest heaves, jaw and ears follow late
	clip('idle', 72, true, [[0, {}], [26, both({ t: -2, c: -4, h: 3, j: 5, A: [3, 3], F: -3, P: 4, G: 6 })], [40, both({ t: -2, c: -3.5, h: [2, 5, 0], j: 6, A: [3, 3], F: -4, P: 4, G: 10, re: [0, 12, 0] })], [72, {}]]);
	// ---- walk: rolling shoulders, weight dropping onto each planted foot
	const st = { hp: [2, 6, -3], t: [3, -4, 2], c: [3, -10, 4], h: [-5, 8, -3], rl: [-26, 0, 0], rs: 2, rt: 12, ll: [34, 0, 0], ls: 14, lt: 16, ra: [30, 0, 4], rf: 4, la: [-28, 0, -6], lf: -22, j: 2 };
	const ps = { hp: [3, 0, 4], t: 2, c: [4, 0, -3], h: -4, rl: [8, 0, 0], rs: -4, ll: [-12, 0, 0], ls: 48, lt: 10, ra: [4, 0, 5], rf: -8, la: [0, 0, -5], lf: -10, j: 4 };
	clip('walk', 26, true, [[0, st], [6.5, ps], [13, mirror(st)], [19.5, mirror(ps)], [26, st]]);
	// ---- run: an ape's gallop, down on the knuckles; both arms reach, then both legs drive through
	const G1 = both({ hp: 24, t: 10, c: 10, n: -14, h: -32, j: 14, A: [-56, 4], F: 2, H: -8, G: 60, L: [34, 4], S: 18, T: 30 });
	const G2 = both({ hp: 34, t: 14, c: 8, n: -16, h: -36, j: 10, A: [-12, 8], F: -4, H: 10, G: 62, L: [-4, 8], S: 50, T: 14 });
	const G3 = both({ hp: 28, t: 18, c: 12, n: -16, h: -38, j: 8, A: [40, 10], F: -20, H: 20, G: 50, L: [-46, 12], S: 30, T: 16 });
	clip('run', 16, true, [[0, G1, { lift: 3 }], [5, G2], [9, G3], [13, both({ hp: 22, t: 12, c: 8, n: -14, h: -34, j: 12, A: [-20, 8], F: -34, G: 40, L: [-10, 6], S: 40, T: 20 }), { lift: 5 }], [16, G1, { lift: 3 }]]);
	clip('jump', 10, 'hold', [[0, both({ hp: 14, c: 8, A: [24, 8], L: [-20, 4], S: 40, T: -8 })], [4, both({ t: -8, c: -12, h: -10, j: 20, A: [-70, 20], F: -20, L: [36, 4], S: 0, T: 34 }), { air: 1, ease: 'easeOutQuad' }], [10, both({ t: -2, c: -4, h: 4, j: 14, A: [-50, 40], F: -34, L: [-24, 12], S: 44, T: 20 }), { air: 1 }]]);
	const deep = both({ hp: 24, t: 12, c: 8, n: -12, h: -26, A: [-34, 14], F: 0, G: 40, L: [-28, 14], S: 46, T: -18 });
	clip('land', 14, false, [[0, both({ hp: 10, c: 6, A: [-40, 30], F: -20, L: [-20, 8], S: 30, T: -10 })], [3, deep, { ease: 'easeOutQuad' }], [6, deep], [14, {}]]);
	// ---- stomps: impact ticks 6, 6, 10
	const up = { hp: [-6, 0, 8], t: [-6, 0, 4], c: [-8, 10, 4], h: [10, -8, 0], j: 12, rl: [-64, 0, 4], rs: 46, rt: 6, ll: [8, 0, -4], ls: -6, la: [-34, 0, -26], lf: -30, ra: [20, 0, 26], rf: -30, pr: [0, 0, 8] };
	const dn = { hp: [14, 0, -6], t: 10, c: [10, -12, 0], h: [6, 8, 0], j: 4, rl: [-30, 0, 2], rs: 10, rt: 20, ll: [14, 0, -4], ls: 20, lt: -10, la: [26, 0, -22], lf: -12, ra: [-18, 0, 20], rf: -16 };
	const s1 = [[0, {}], [3, up, { ease: 'easeOutQuad' }], [4, up], [6, dn, { ease: 'easeInQuad' }], [9, dn], [14, {}]];
	clip('stomp_right', 14, false, s1); clip('stomp_left', 14, false, s1.map(([t, p, o]) => [t, mirror(both(p)), o]));
	const hop = both({ hp: -4, t: -8, c: -12, h: 14, j: 26, A: [-110, 24], F: -40, L: [-62, 8], S: 78, T: 10, G: 50, P: 14 });
	const crash = both({ hp: 22, t: 12, c: 8, n: -10, h: -20, j: 30, A: [-24, 44], F: -14, L: [-26, 16], S: 44, T: -16, G: 50 });
	clip('stomp_both', 22, false, [[0, {}], [2, both({ hp: 16, c: 8, L: [-24, 4], S: 40, T: -14, A: [26, 10] })], [7, hop, { lift: 26, ease: 'easeOutQuad' }], [10, crash, { ease: 'easeInQuad' }], [14, crash], [22, {}]]);
	// ---- ground pound: impact tick 16
	const high = both({ hp: -10, t: -14, c: -18, n: -6, h: 4, j: 34, A: [-138, -10], F: -22, G: 64, L: [6, 4], S: -4, T: 4, P: 22 });
	const slam = both({ hp: 32, t: 16, c: 10, n: -16, h: -34, j: 26, A: [-46, -12], F: 10, H: 4, G: 66, L: [-22, 14], S: 38, T: -14 });
	clip('ground_pound', 32, false, [[0, {}], [5, both({ hp: 12, c: 10, A: [10, 14], F: -60, G: 60, L: [-18, 4], S: 30, T: -12 })], [11, high, { ease: 'easeOutQuad' }], [13, high, { lift: 4 }], [16, slam, { ease: 'easeInCubic' }], [17, Object.assign({}, slam, { root: [0, 2, 0] })], [22, slam], [32, {}]]);
	// ---- mouth blast: rears back as it gathers, then throws the head forward and braces
	const gather = both({ hp: -6, t: -8, c: -14, n: -4, h: 0, j: 30, A: [16, 26], F: -44, G: 64, L: [-6, 8], S: 10, T: -4, P: 10 });
	clip('blast_charge', 40, 'hold', [[0, {}], [8, both({ hp: 4, c: 4, h: 12, j: 2, A: [6, 14], F: -30, G: 60 })], [26, gather], ...[28, 30, 32, 34, 36, 38, 40].map((t, i) => [t, Object.assign({}, gather, { h: [i % 2 ? 1.5 : -1.5, i % 2 ? 2 : -2, 0] }), { ease: 'linear' }])]);
	const fire = both({ hp: 16, t: 8, c: 6, n: -12, h: -16, j: 48, A: [34, 30], F: -30, G: 66, L: [-30, 14], S: 44, T: -14, re: [0, 24, 0], le: [0, -24, 0] });
	clip('blast_fire', 12, true, [0, 3, 6, 9, 12].map((t, i) => [t, Object.assign({}, fire, { h: [-16 + (i % 2) * 1.6, (i % 2) * 1.5, 0], c: [6 - (i % 2) * 1.2, 0, 0] }), { ease: 'linear' }]));
	// ---- chest beat: fists hammer the chest on ticks 10 14 18 22 26, then the bellow (30)
	const cb = s => ({ hp: -6, t: -8, c: [-14, 4 * s, 0], n: -4, h: [-8, 6 * s, 0], j: 40, ra: s > 0 ? [2, 0, 34] : [4, 0, 60], rf: s > 0 ? [-78, 0, -58] : [-70, 0, -10], la: s > 0 ? [4, 0, -60] : [2, 0, -34], lf: s > 0 ? [-70, 0, 10] : [-78, 0, 58], rg: 66, lg: 66, rl: [-4, 0, 6], ll: [-4, 0, -6] });
	const bell = both({ hp: -8, t: -10, c: -18, n: -8, h: -24, j: 50, A: [20, 46], F: -34, G: 30, L: [-4, 8], P: 18 });
	clip('chest_beat', 46, false, [[0, {}], [6, cb(-1)], [10, cb(1), { ease: 'easeInQuad' }], [14, cb(-1), { ease: 'easeInQuad' }], [18, cb(1), { ease: 'easeInQuad' }], [22, cb(-1), { ease: 'easeInQuad' }], [26, cb(1), { ease: 'easeInQuad' }], [30, bell], [33, Object.assign({}, bell, { h: [-26, 3, 0] })], [36, Object.assign({}, bell, { h: [-24, -3, 0] })], [39, bell], [46, {}]]);
	clip('hurt', 9, false, [[0, {}], [2, both({ hp: -4, t: -6, c: [-8, 10, 0], h: [-10, -12, 8], j: 26, A: [14, 14], F: -20 }), { ease: 'easeOutQuad' }], [9, {}]]);
	// ---- the change (70 ticks; the body is the player's until 20). Heart pounds at 20 30 40, each beat a surge; moon roar at 54
	const curl = k => both({ hp: 16 + k, t: 12 + k, c: 10 + k, n: 2, h: 10 + k, j: 4, A: [-44, -8], F: [-96, -14], G: 60, L: [-26, 6], S: 44, T: -16 });
	const surge = both({ hp: 10, t: 4, c: 0, n: -6, h: -8, j: 30, A: [-20, 34], F: -50, G: 64, L: [-26, 10], S: 42, T: -14, P: 14 });
	const moon = both({ hp: -14, t: -16, c: -24, n: -16, h: -30, j: 52, A: [26, 44], F: -38, G: 20, L: [0, 8], S: 0, T: 2, P: 20 });
	clip('transform', 72, false, [[0, curl(0)], [20, curl(4)], [23, surge, { ease: 'easeOutQuad' }], [29, curl(2)], [33, surge, { ease: 'easeOutQuad' }], [39, curl(-6)], [43, surge, { ease: 'easeOutQuad' }], [49, both({ hp: 24, t: 12, c: 12, h: 12, A: [-10, 20], F: -60, G: 60, L: [-30, 8], S: 50, T: -18 })], [54, moon, { ease: 'easeOutQuad' }],
		...[56, 58, 60, 62, 64].map((t, i) => [t, Object.assign({}, moon, { h: [-30, i % 2 ? 4 : -4, 0] }), { ease: 'linear' }]), [66, moon], [72, {}]]);
	// ---- the change back (26 ticks): the strength goes, down on the hands, folding in
	clip('revert', 26, 'hold', [[0, {}], [6, both({ hp: -2, c: -6, h: -20, j: 30, A: [10, 20], F: -10 })], [14, Object.assign({}, deep, { h: [-2, 0, 0], j: 14 })], [26, curl(4)]]);
	return { json: { format_version: '1.8.0', animations: A }, frames };
}
module.exports = { clips };
