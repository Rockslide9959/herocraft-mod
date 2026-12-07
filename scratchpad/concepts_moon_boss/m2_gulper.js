// CONCEPT 2 - THE GULPER: a deep-sea gulper eel turned moon burrower. It rears out of the ground on an S-curved body, held up by two
// mole arms, and its pelican jaw hangs open on two thin mandibles with a ribbed skin pouch slung between them.
'use strict';
const { Beast } = require('./kit.js');
const M = new Beast('gulper');
const B = (n, p, v) => M.bone(n, p, v);
B('root', null, [0, 0, 0]);
// spine points: rises out of the ground, leans back, then sweeps forward over the player
const S = [[0, -10, 22], [0, 8, 25], [0, 24, 29], [1, 40, 31], [1, 55, 28], [0, 68, 20], [0, 77, 8], [0, 82, -5]];
const W = [[48, 44], [45, 41], [40, 37], [35, 33], [31, 29], [28, 25], [27, 21]];
S.slice(0, 7).forEach((p, i) => B(`seg${i + 1}`, i ? `seg${i}` : 'root', p));
B('head', 'seg7', [0, 82, -4]); B('jaw', 'head', [0, 78, -2]); B('pouch1', 'jaw', [0, 72, -14]); B('pouch2', 'pouch1', [0, 67, -8]);
B('tongue1', 'jaw', [0, 75, -8]); B('tongue2', 'tongue1', [0, 74, -22]); B('tongue3', 'tongue2', [0, 74, -34]);
for (const n of ['r', 'l']) { const s = n === 'r' ? -1 : 1; B(`eyelid_${n}`, 'head', [s * 10, 92, -20]); B(`arm_${n}`, 'seg2', [s * 20, 26, 22]); B(`forearm_${n}`, `arm_${n}`, [s * 36, 25, 8]); B(`hand_${n}`, `forearm_${n}`, [s * 38, 9, -8]); for (const i of [1, 2, 3, 4]) B(`claw${i}_${n}`, `hand_${n}`, [s * (28 + i * 4.4), 6, -14]); }
const lerp = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t), sub = (a, b) => a.map((v, i) => v - b[i]);
const nrm = v => { const l = Math.hypot(...v); return v.map(q => q / l); };

// ---------------------------------------------------------------- body: rings of muscle, pale pleated belly, dark back plates that overlap like roof slates
const plateW = [34, 33, 29, 27, 22, 20, 17], lost = new Set(['3l']);
for (let i = 0; i < 7; i++) {
	const a = S[i], b = S[i + 1], w = W[i], seg = `seg${i + 1}`, d = nrm(sub(b, a)), back = nrm([0, -d[2], d[1]]), at = (t, o, x = 0) => lerp(a, b, t).map((v, k) => v + back[k] * o + (k === 0 ? x : 0));
	const bk = p => p;
	M.limb(seg, a, b, [w[0] - 9, w[1]], 'hide', { over: 1.5, tone: -0.3, folds: 1.3 });
	M.limb(seg, lerp(a, b, 0.04), lerp(a, b, 0.94), [w[0], w[1] - 11], 'hide', { over: 0.5, tone: 0, folds: 1.2 });
	M.limb(seg, at(0.05, -w[1] / 2), at(1.02, -w[1] / 2 + 1), [w[0] - 15, 5], 'belly', { over: 1.2, scales: 8, tone: i < 2 ? -1.2 : -0.6 });   // belly
	// back plates: a broad scute with a narrower one riding on its lower lip; side scutes differ left / right, a few are missing
	const tilt = (t, o, x, sz, dr, tone) => { const c = at(t, o, x), r = require('../lib_concept_models.js').aimRot(d); M.b(seg, c, sz, 'crust', { r: [r[0] + dr[0], dr[1], dr[2]], tone, plain: i % 2 === 0, scute: 1, fx: F => { if (F.f === 'south' && sz[0] > 18 && i % 3 === 1) F.crater(F.w * 0.3, F.h * 0.5, 5); } }); };
	tilt(0.6, w[1] / 2 + 1, i % 2 ? 1 : -1.5, [plateW[i] - 6, 15, 5], [i === 3 ? 10 : 20, 0, i % 2 ? 2 : -3], -0.3);
	tilt(0.2, w[1] / 2 + 2, i % 2 ? -1 : 1, [plateW[i] * 0.5, 9, 5], [26, 0, i % 2 ? -5 : 4], 0.1);
	if (i !== 3) tilt(0.5, w[1] / 2 - 5, -w[0] / 2 + 2, [6, 13, 11], [6, 0, 3], -0.9);
	if (i !== 2 && i !== 5) tilt(0.42, w[1] / 2 - 6, w[0] / 2 - 2, [6, 12, 12], [7, 0, -3], -1);
}

// ---------------------------------------------------------------- skull: a flat arrowhead, far wider than the neck. Each side of the arrow carries one
// very long slit eye, so both are in view from the front and one from either side.
M.b('head', [0, 85, -1], [29, 17, 19], 'hide', { r: [-10, 0, 0], tone: -0.2, folds: 1.5 });
M.b('head', [0, 88, -19], [39, 11, 25], 'hide', { r: [4, 0, 0] });
M.b('head', [0, 87.4, -30], [29, 10, 29], 'hide', { r: [0, 45, 0], folds: 0.8 });
M.m('head', [20, 84, -10], [8, 15, 17], 'hide', { warts: 1, r: [8, 12, -8], foldDir: 'v', tone: -0.3 });            // jaw muscle, swelling behind the eye
M.m('head', [17.5, 94.5, -10], [12, 6, 19], 'hide', { warts: 1, r: [6, 10, 14], tone: -0.3 });                       // venom-gland swell
M.m('eyelid_#', [9, 92.2, -44.2], [21, 4, 8], 'hide', { r: [14, -46, -13], tone: -0.6, folds: 1.4, cell: 4, dust: 0.4 });   // brow, two overlapping folds that press down to the beak
M.m('eyelid_#', [17.5, 95.6, -36.5], [19, 5, 10], 'hide', { r: [10, -50, -16], tone: -0.8, dust: 0.5 });
M.m('head', [11.6, 88.4, -41.2], [30, 7, 5], 'horn', { r: [0, -46, -13], tone: -2.8, noEdge: true });
M.b('head', [-13, 89.4, -43.2], [27, 1.5, 2], 'eye', { r: [0, 46, 13], pupil: 0.74 });
M.b('head', [13, 89.4, -43.2], [27, 1.5, 2], 'eye', { r: [0, -46, -13], pupil: 0.26 });
M.m('head', [12, 83.6, -41.4], [31, 7, 7], 'hide', { r: [-14, -46, -11], tone: 0.2, folds: 1, cell: 4, dust: 0, fx: F => { if (F.f === 'north' && F.c.from[0] < 0) { F.scar(14, 1, 0.8, 1, 11, 1); F.scar(21, 0, 0.7, 1, 9, 0); } } });  // cheek
M.m('head', [10.8, 81.8, -41], [30, 4, 6], 'hide', { r: [0, -46, 2], tone: -0.4, cell: 3, dust: 0 });      // lip
M.b('head', [0, 85, -53.4], [8, 12, 8], 'horn', { r: [12, 45, 0], tone: 0.8 });                            // digging beak
M.b('head', [0, 80, -52.4], [5, 6, 5], 'horn', { r: [4, 45, 0], tone: 1.4 });
M.b('head', [0.5, 92, -47], [11, 5, 13], 'crust', { r: [14, 4, 3], tone: -0.4 });
M.b('head', [-2, 96, -20], [22, 5, 21], 'crust', { r: [5, 6, 3], tone: -0.1, plain: 1, fx: F => { if (F.f === 'up') { F.crater(18, 20, 9, 1.1); F.crater(35, 33, 4); } } });
M.b('head', [3, 94.4, -36], [14, 4, 15], 'crust', { r: [7, -14, -3], tone: -0.4 });
M.b('head', [12, 95, -27], [9, 4, 12], 'crust', { r: [5, 24, 8], tone: -0.8 });
// palate + gums follow the arrow
M.b('head', [0, 81.6, -16], [36, 4, 28], 'flesh', { ridge: 6 }); M.b('head', [0, 81.4, -29], [27, 4, 27], 'flesh', { r: [0, 45, 0], ridge: 6, tone: 0.3 });
M.m('head', [18, 81, -16], [4, 4, 27], 'flesh', { tone: 1 }); M.m('head', [10.4, 81, -39.8], [28, 4, 4], 'flesh', { r: [0, -46, 0], tone: 1.2, ridge: 4 });
const fang = (bone, x, y, z, len, w, cx, cz) => { const d = bone === 'head' ? -1 : 1; M.taper(bone, [[x, y, z], [x + cx * 0.2, y + d * len * 0.4, z + cz * 0.15], [x + cx * 0.55, y + d * len * 0.75, z + cz * 0.5], [x + cx, y + d * len, z + cz]], [w, w * 0.72, w * 0.42], 'bone'); };
// anglerfish needles: long and short mixed by hand, curving inward, gaps where they broke
for (const a of [[-4.4, 81, -49.4, 17, 4, 0, 3], [4.4, 81, -49, 8, 3.5, 0, 2], [-9, 81, -45, 7, 3.5, 0, 2], [9.6, 81, -44.6, 19, 5, 0, 3], [-14.5, 81, -39.6, 15, 4.5, 0, 3], [15.4, 81, -38.6, 7, 3.5, 0, 2], [-19, 81, -34.6, 6, 3.5, 0, 2], [20, 81, -33, 13, 4, 0, 2], [-21, 82, -26, 11, 4, 0, 2], [21, 82, -24, 7, 3, 0, 1], [-21, 82, -17, 6, 3, 0, 1]]) fang('head', ...a);

// ---------------------------------------------------------------- jaw: two thin mandibles meeting at a point, with a huge skin pouch slung between them
M.m('jaw', [19, 79, -3], [7, 13, 13], 'hide', { r: [16, 0, 0], tone: -0.3 });
M.m('jaw', [17.5, 75, -16], [6, 7, 26], 'hide', { r: [4, -2, 0], folds: 1, dust: 0 });
M.m('jaw', [9.2, 73.8, -37], [26, 7, 6], 'hide', { r: [0, -46, 0], folds: 1, tone: 0.2, dust: 0 });
M.b('jaw', [0, 72.6, -46], [8, 8, 8], 'hide', { r: [8, 45, 0], tone: 0.4, folds: 0 });
M.m('jaw', [15, 77.4, -16], [4, 3, 24], 'flesh', { tone: 0.6 }); M.m('jaw', [8, 77, -35], [23, 3, 4], 'flesh', { r: [0, -46, 0], tone: 1.1, ridge: 4 });
for (const a of [[-4.6, 77, -40.6, 15, 4, 0, 4], [0, 77, -44, 7, 3.5, 0, 2], [4.8, 77, -40.4, 11, 3.5, 0, 3], [10, 77, -35, 6, 3, -1, 2], [-10, 77, -35, 8, 3, 1, 2], [14, 77, -30, 14, 4, -1, 4], [-14.6, 77, -27, 12, 4, 1, 4], [15, 78, -19, 6, 3, 0, 2], [-15, 78, -17, 6, 3, 0, 2]]) fang('jaw', ...a);
M.b('pouch1', [0, 69, -13], [34, 13, 23], 'belly', { r: [-12, 0, 0], pleat: 6, tone: -0.2 });
M.b('pouch1', [0, 69.5, -26], [25, 10, 25], 'belly', { r: [0, 45, 0], pleat: 6 });
M.b('pouch2', [0, 61, -17], [30, 11, 21], 'belly', { r: [-6, 0, 0], pleat: 6, tone: 0.2 });
M.b('pouch2', [0, 63, -26], [21, 9, 21], 'belly', { r: [4, 45, 0], pleat: 6, tone: 0.3 });
M.b('pouch2', [6, 54, -18], [17, 9, 15], 'belly', { r: [4, 16, 12], pleat: 6, tone: 0.6 });               // something swallowed whole, still bulging
M.b('pouch1', [0, 74.4, -14], [31, 3, 26], 'flesh', { ridge: 6, tone: -0.9 }); M.b('pouch1', [0, 74.2, -25.5], [22, 3, 22], 'flesh', { r: [0, 45, 0], ridge: 6, tone: -0.6 });
M.b('tongue1', [0, 77, -12], [15, 5, 18], 'flesh', { tone: 1 }); M.b('tongue2', [0, 77, -27], [11, 4, 15], 'flesh', { tone: 1.3, r: [-4, 3, 0] }); M.b('tongue3', [0.6, 77.2, -38], [7, 3, 10], 'flesh', { tone: 1.6, r: [-8, 6, 0] });
// gullet: dark back wall with a lit ring, and skin stretched across the hinge
M.b('seg7', [0, 78, -3], [32, 17, 5], 'flesh', { r: [10, 0, 0], tone: -1.4, fx: F => { if (F.f === 'north') for (let y = 0; y < F.h; y++) for (let x = 0; x < F.w; x++) { const d = Math.hypot((x - F.w / 2) / (F.w * 0.3), (y - F.h / 2) / (F.h * 0.38)); if (d < 1) F.set(x, y, d < 0.75 ? 0 : 1, 'flesh'); else if (d < 1.2) F.add(x, y, 1.5); } } });
M.b('head', [0, 78, -9.5], [31, 9, 6], 'flesh', { tone: -2.6 }); M.m('head', [16.4, 79, -13], [4, 8, 10], 'flesh', { tone: -0.8, ridgeDir: 'v' }); M.b('jaw', [0, 76, -3.5], [29, 8, 4], 'flesh', { tone: -2.2 });
M.m('seg7', [17, 77, -5], [4, 17, 9], 'flesh', { r: [14, 0, -4], ridgeDir: 'v', tone: -0.4 });

// ---------------------------------------------------------------- stubby mole arms hauling it out of the hole
M.m('arm_#', [23, 23, 17], [20, 15, 16], 'hide', { warts: 1, r: [10, 26, 14], tone: -0.5 });
M.m('arm_#', [32, 24, 10], [14, 15, 17], 'hide', { r: [-10, 10, 20], tone: -0.2, foldDir: 'v' });
M.b('arm_r', [-28, 32, 13], [18, 5, 17], 'crust', { r: [10, 22, -10], tone: -0.4, fx: F => { if (F.f === 'up') F.crater(16, 16, 6); } });
M.b('arm_l', [30, 32, 14], [11, 4, 12], 'crust', { r: [10, -32, 8], tone: -0.7 });
M.m('forearm_#', [35, 22, 4], [15, 12, 16], 'dark', { r: [-24, 0, 10], tone: 0.2 });
M.m('forearm_#', [33, 17, -1], [9, 18, 13], 'dark', { r: [-36, -6, 2], tone: 0.1, foldDir: 'v' });
M.m('forearm_#', [37.5, 16, -2], [9, 16, 15], 'dark', { r: [-30, 4, 6], tone: 0.5, foldDir: 'v' });
M.m('forearm_#', [36, 11, -6], [17, 5, 14], 'dark', { r: [-8, 0, 3], tone: -0.4, cell: 3, folds: 2 });
M.m('forearm_#', [40, 19, 3], [8, 15, 11], 'dark', { r: [-30, 8, -6], tone: 0.8, foldDir: 'v' });
M.m('hand_#', [37, 7.5, -8], [25, 9, 15], 'dark', { r: [16, -8, 0] });
M.m('hand_#', [37, 10.5, -11], [20, 5, 9], 'dark', { r: [26, -8, 0], tone: 0.5, cell: 3 });
for (const s of [-1, 1]) for (const i of [1, 2, 3, 4]) { const n = `claw${i}_${s < 0 ? 'r' : 'l'}`, x = s * (23.4 + i * 5.6), l = [13, 18, 17, 11][i - 1], o = s * (i - 2) * 1.4; M.taper(n, s > 0 && i === 2 ? [[x, 7, -14], [x, 6, -21]] : [[x, 7, -14], [x + o * 0.5, 6.5, -14 - l * 0.5], [x + o, 1, -14 - l]], s > 0 && i === 2 ? [[5, 5]] : [[5, 5], [4, 3]], 'horn', { tone: 0.4 }); }

// the ground it broke through (scenery for the picture, its own model, not part of the creature)
const R = new Beast('rubble'); R.bone('root', null, [0, 0, 0]);
for (const [a, d, w, h, t, l] of [[-150, 34, 18, 11, 12, 30], [-118, 38, 14, 8, 10, 24], [-85, 33, 20, 13, 12, 34], [-52, 36, 12, 7, 11, 20], [-20, 34, 17, 10, 10, 26], [8, 37, 15, 13, 13, 36], [40, 35, 19, 9, 11, 25], [75, 33, 16, 14, 12, 38], [108, 37, 13, 8, 10, 22], [140, 34, 18, 12, 12, 32], [172, 36, 15, 9, 11, 24], [-100, 50, 8, 5, 7, 12], [25, 51, 9, 6, 8, 16], [120, 50, 7, 5, 6, 10], [-35, 52, 6, 4, 6, 8]]) { const q = a * Math.PI / 180; R.b('root', [Math.sin(q) * d, h * 0.22, 22 - Math.cos(q) * d], [w, h, t], 'crust', { r: [-l, -a, (w % 5) * 3 - 6], tone: -1.1 }); }
R.report = {}; R.layoutOnly = true; M.prop = R; R.finish({});

M.closed = { head: [9, 0, 0], jaw: [-1, 0, 0], pouch2: [4, 0, 0] };
M.open = { seg7: [-3, 0, 0], head: [-13, 0, 0], jaw: [62, 0, 0], pouch1: [-4, 0, 0], pouch2: [-8, 0, 0], tongue1: [-10, 0, 0], tongue2: [-12, 6, 0], tongue3: [-20, 12, 0] };
M.lookAt = [0, 13, -1]; M.lookDist = 66;
M.manAt = [5, 0, -13];
M.k = 1 / 4.2;
M.finish({ jaw: [46, 0, 0], head: [-14, 0, 0] });
module.exports = M;
