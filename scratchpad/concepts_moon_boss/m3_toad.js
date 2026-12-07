// CONCEPT 3 - THE ECLIPSE TOAD: from the old story of the toad that swallows the Moon. Low, enormously wide, nearly all jaw: the mouth runs
// the full width of the body, with flat grinding teeth worn down on rock and one long slit eye over each side of it.
'use strict';
const { Beast } = require('./kit.js');
const M = new Beast('toad');
const B = (n, p, v) => M.bone(n, p, v);
B('root', null, [0, 0, 0]);
B('body', 'root', [0, 24, 24]); B('rump', 'body', [0, 24, 34]); B('head', 'body', [0, 40, 10]); B('jaw', 'body', [0, 30, 8]); B('sac', 'jaw', [0, 16, -12]);
B('tongue1', 'jaw', [0, 24, -2]); B('tongue2', 'tongue1', [0, 24, -20]); B('tongue3', 'tongue2', [0, 24, -34]);
for (const n of ['r', 'l']) {
	const s = n === 'r' ? -1 : 1;
	B(`eyelid_${n}`, 'head', [s * 22, 56, -30]); B(`lid_${n}`, 'head', [s * 23, 60, -36]); B(`pupil_${n}`, 'head', [s * 23, 58.2, -40.2]);
	B(`arm_${n}`, 'body', [s * 42, 26, 8]); B(`forearm_${n}`, `arm_${n}`, [s * 64, 28, 6]); B(`hand_${n}`, `forearm_${n}`, [s * 58, 6, -14]); for (const i of [1, 2, 3, 4]) B(`finger${i}_${n}`, `hand_${n}`, [s * (46 + i * 6), 4, -22]);
	B(`thigh_${n}`, 'rump', [s * 30, 24, 34]); B(`shin_${n}`, `thigh_${n}`, [s * 56, 34, 22]); B(`foot_${n}`, `shin_${n}`, [s * 52, 5, 40]);
}
const pit = (...l) => F => { if (F.f === 'up') for (const [x, y, r] of l) F.crater(F.w * x, F.h * y, r, 1.1); };
// ---------------------------------------------------------------- body: a sagging heap, widest at the bottom
M.b('body', [0, 28, 20], [86, 32, 44], 'hide', { folds: 1.3 });
M.b('body', [0, 45, 22], [70, 18, 42], 'hide', { r: [-6, 0, 0], tone: -0.2 });
M.m('body', [44, 25, 20], [14, 27, 38], 'hide', { warts: 1.3, r: [0, 0, 12], foldDir: 'v', tone: -0.2 });             // flank rolls
M.m('body', [43, 11, 19], [19, 13, 38], 'belly', { r: [0, 6, -8], tone: -0.9, cell: 5, folds: 2 });
M.b('body', [0, 9, 20], [78, 14, 46], 'belly', { tone: -1, cell: 5, folds: 2 });
M.b('rump', [0, 25, 46], [62, 28, 24], 'hide', { warts: 1.5, r: [-14, 0, 0], tone: -0.4, folds: 1.4 });
M.b('rump', [0, 22, 58], [34, 18, 12], 'hide', { r: [-24, 0, 0], tone: -0.8 });

// ---------------------------------------------------------------- upper jaw: one broad shovel of a skull
M.b('head', [0, 47, -4], [82, 18, 34], 'hide', { r: [4, 0, 0] });
M.b('head', [0, 45, -27], [78, 14, 22], 'hide', { r: [7, 0, 0], folds: 0.8 });
M.b('head', [0, 43, -40], [52, 11, 12], 'hide', { r: [9, 0, 0], folds: 0.8, warts: 0.8, fx: F => { if (F.f === 'north') for (const s of [-1, 1]) for (let i = 0; i < 9; i++) { const x = F.w / 2 + s * (5 + i), y = 8 - Math.round(i * i * 0.05); F.set(x, y, 0); F.set(x, y + 1, i < 7 ? 0 : 2); F.add(x, y - 1, 1.3); F.add(x, y + 2, 0.8); } } });   // two wide nostril slits
M.m('head', [33, 43, -33.5], [29, 11, 14], 'hide', { warts: 1, r: [8, -33, 0], folds: 0.8 });                       // rounded lip corners
M.b('head', [0, 38, -42], [50, 5, 11], 'hide', { r: [4, 0, 0], tone: 0.3, cell: 3, folds: 1.6, dust: 0 });  // lip
M.m('head', [33, 38, -35], [29, 5, 12], 'hide', { r: [4, -33, 0], tone: 0.2, cell: 3, folds: 1.6, dust: 0 });
M.m('head', [42.5, 38.5, -12], [6, 8, 35], 'hide', { r: [0, 0, 0], tone: 0.1, cell: 4, dust: 0 });
// eyes: long slits riding high over the mouth, under fat brow rolls that fall to the middle
M.m('head', [22, 52.6, -36], [33, 8, 9], 'hide', { r: [-12, -12, -9], tone: 0.1, folds: 1, cell: 4 });          // lower lid bag
M.m('head', [22.4, 57.2, -36], [32, 6, 7], 'horn', { r: [0, -12, -11], tone: -2.8, noEdge: true });
M.b('head', [-23, 58.2, -40.2], [29, 1.5, 2], 'eye', { r: [0, 12, 11], pupil: -1 });
M.b('head', [23, 58.2, -40.2], [29, 1.5, 2], 'eye', { r: [0, -12, -11], pupil: -1 });
// the pupils slide along the slits (eye tracking), the lids drop out from under the brows (blinks)
M.b('pupil_r', [-17, 57.1, -41.9], [2.5, 1.5, 0.5], 'horn', { r: [0, 12, 11], tone: -4, noEdge: true, dust: 0 }); M.b('pupil_l', [17, 57.1, -41.9], [2.5, 1.5, 0.5], 'horn', { r: [0, -12, -11], tone: -4, noEdge: true, dust: 0 });
M.m('lid_#', [22.6, 62.8, -38.6], [31, 4.5, 4], 'hide', { r: [0, -12, -11], tone: -0.2, cell: 3, folds: 1.6, dust: 0 });
M.m('eyelid_#', [15, 61, -36], [21, 6, 13], 'hide', { r: [12, -8, -14], tone: -0.5, folds: 1.2 });
M.m('eyelid_#', [32, 64.8, -31.6], [20, 7, 17], 'hide', { r: [8, -20, -12], tone: -0.6, folds: 1 });
M.m('head', [27, 60, -20], [30, 12, 18], 'hide', { warts: 1.2, r: [-14, -8, -6], tone: -0.3 });                         // eye humps
M.b('head', [0, 50, -39], [15, 7, 11], 'hide', { r: [20, 0, 0], cell: 3, folds: 1.8, tone: -0.1 });
M.b('head', [0, 56, -32], [13, 8, 14], 'hide', { r: [14, 0, 0], tone: -0.6, cell: 3, folds: 2 });
M.b('eyelid_r', [-39, 67, -25], [9, 9, 10], 'crust', { r: [-8, 20, 22], tone: -0.3 }); M.b('eyelid_r', [-31, 70, -25], [7, 6, 9], 'crust', { r: [10, -10, 6], tone: 0 });     // rock horns, one side only
M.b('eyelid_l', [37, 67, -27], [8, 4, 9], 'crust', { r: [6, -24, -12], tone: -0.7 });
// palate, gums
M.b('head', [0, 37, -14], [78, 4, 40], 'flesh', { ridge: 7 }); M.b('head', [0, 35.6, -38], [48, 4, 9], 'flesh', { tone: 1, ridge: 4 });
M.m('head', [31.6, 35.6, -31.6], [27, 4, 9], 'flesh', { r: [0, -33, 0], tone: 1, ridge: 4 }); M.m('head', [40, 35.6, -8], [5, 4, 30], 'flesh', { tone: 0.8 });
// teeth: flat grinding slabs, every one worn to its own length; a run of stumps where it bit something too hard
const slab = (bone, x, z, len, w, yaw = 0, r = 0, tone = 0, y0) => { const d = bone === 'jaw' ? 1 : -1, y = y0 == null ? (bone === 'jaw' ? 25 : 36) : y0; M.b(bone, [x, y + d * len * 0.3, z], [w, len * 0.62, 5], 'bone', { r: [0, yaw, r], tone: tone - 1.1 }); M.b(bone, [x, y + d * len * 0.75, z - 0.2], [w - 1, len * 0.55, 4], 'bone', { r: [d * 4, yaw, r], tone: tone + 0.3 }); };
for (const [x, z, l, w, yaw, r, t] of [[-20.5, -40, 10, 7, 4, 2, 0], [-12.6, -41, 12, 8, 0, -1, 0.2], [-4.2, -41.4, 8, 7.5, 0, 2, -0.2], [4, -41.4, 4, 7, 0, -4, -1], [11, -41, 3, 6, 0, 5, -1.4], [18.6, -40.4, 9, 8, -5, 0, 0], [-28.5, -36.6, 8, 8, 33, 0, -0.2], [-36, -31.4, 11, 8, 33, 2, 0.1], [27, -37.4, 12, 8, -33, -2, 0.2], [35, -32, 6, 7, -33, 0, -0.4]]) slab('head', x, z, l, w, yaw, r, t);
for (const [x, z, l, w] of [[-40.6, -20, 7, 8], [-40.6, -10, 5, 7], [40.6, -21, 8, 8], [40.6, -12, 4, 7], [40.6, -3, 5, 6]]) slab('head', x, z, l, w, 90);

// ---------------------------------------------------------------- lower jaw: a trough, underbite first
M.b('jaw', [0, 18, -42], [51, 16, 10], 'hide', { r: [-6, 0, 0], folds: 1, dust: 0, warts: 1.3, fx: F => { if (F.f === 'north') { F.scar(70, 2, 0.5, 1, 22, 1); F.scar(78, 6, 0.45, 1, 15, 0); F.scar(62, 8, 0.5, 1, 12, 0); } } });
M.m('jaw', [36, 18, -34.6], [31, 16, 11], 'hide', { warts: 1.2, r: [-4, -33, 0], folds: 1, dust: 0 });
M.m('jaw', [46, 20, -10], [8, 16, 42], 'hide', { warts: 1.3, folds: 1, dust: 0, tone: -0.1 });
M.m('jaw', [46, 29, 7], [9, 20, 13], 'hide', { r: [-8, 0, 0], foldDir: 'v', tone: -0.3 });                   // hinge
M.b('jaw', [0, 12, -15], [84, 8, 42], 'belly', { pleat: 7, tone: -0.4 });
M.b('jaw', [0, 10, -39.6], [47, 9, 11], 'belly', { r: [8, 0, 0], pleat: 7, tone: -0.2 }); M.m('jaw', [30, 10.5, -35.6], [25, 10, 11], 'belly', { r: [8, -33, 0], pleat: 7, tone: -0.2 });
M.b('sac', [0, 7, -22], [60, 9, 38], 'belly', { r: [4, 0, 0], pleat: 7, tone: 0.1 });                        // vocal sac
M.b('jaw', [0, 17, -14], [82, 4, 46], 'flesh', { ridge: 7, tone: -0.8 });
M.b('jaw', [0, 24.6, -40], [50, 4, 7], 'flesh', { tone: 1, ridge: 4 }); M.m('jaw', [33, 24.6, -32.6], [28, 4, 7], 'flesh', { r: [0, -33, 0], tone: 1, ridge: 4 }); M.m('jaw', [41.6, 25.6, -10], [4, 5, 38], 'flesh', { tone: 0.6 });
for (const [x, z, l, w, yaw, r, t] of [[-21, -43.6, 13, 8, 5, -2, 0.2], [-12.6, -44.6, 7, 7.5, 0, 2, -0.3], [-4.6, -45, 9, 8, 0, 0, 0], [4.2, -45, 11, 8, 0, 2, 0.1], [13, -44.6, 14, 8, 0, -2, 0.3], [21.6, -43.4, 6, 7, -6, 0, -0.5], [-30.6, -38.6, 7, 8, 33, 0, -0.2], [-38.4, -33.4, 10, 8, 33, -3, 0], [30, -39, 10, 8, -33, 2, 0], [38, -33.8, 12, 8, -33, 0, 0.2]]) slab('jaw', x, z, l, w, yaw, r, t);
for (const [x, z, l, w] of [[-43, -23, 8, 8], [-43, -13, 6, 8], [43, -22, 6, 8], [43, -11, 8, 8]]) slab('jaw', x, z, l, w, 90, 0, 0, 27);
M.b('tongue1', [0, 21, -8], [40, 6, 26], 'flesh', { tone: 1, ridgeDir: 'h' }); M.b('tongue2', [0, 22, -27], [33, 6, 17], 'flesh', { tone: 1.3, r: [-5, 2, 0] }); M.b('tongue3', [1, 23, -36], [24, 5, 8], 'flesh', { tone: 1.6, r: [8, 3, 0] });
// gullet
M.b('body', [0, 29, -2], [80, 20, 4], 'flesh', { tone: -1.4, ridge: 6, fx: F => { if (F.f === 'north') for (let y = 0; y < F.h; y++) for (let x = 0; x < F.w; x++) { const d = Math.hypot((x - F.w / 2) / (F.w * 0.3), (y - F.h / 2) / (F.h * 0.42)); if (d < 1) F.set(x, y, d < 0.8 ? 0 : 1, 'flesh'); else if (d < 1.14) F.add(x, y, 1.5); } } });
M.m('body', [37, 29, -5], [8, 21, 5], 'flesh', { r: [0, 20, 6], tone: -0.4 });

// ---------------------------------------------------------------- arms: elbows out, knuckles in, like a wrestler
M.m('arm_#', [47, 32, 8], [22, 21, 25], 'hide', { warts: 1.2, r: [0, 8, -14], tone: -0.2 });
M.m('arm_#', [60, 30, 6], [19, 17, 20], 'hide', { warts: 1.2, r: [0, 0, 24], tone: 0, foldDir: 'v' });
M.m('forearm_#', [66, 29, 3], [18, 15, 20], 'dark', { r: [-18, 0, 14], tone: 0.1, warts: 1 });
M.m('forearm_#', [59.5, 20, -3], [11, 21, 16], 'dark', { r: [-34, -8, 2], tone: 0, foldDir: 'v' });
M.m('forearm_#', [65.5, 20, -4], [12, 22, 15], 'dark', { r: [-28, 6, 8], tone: 0.5 });
M.m('forearm_#', [70, 24, 0], [8, 17, 13], 'dark', { r: [-26, 8, -4], tone: 0.8, foldDir: 'v' });
M.m('forearm_#', [61, 11, -11], [17, 12, 15], 'dark', { r: [-24, 0, 8], tone: 0.1, cell: 4, folds: 1.8 });
M.m('hand_#', [60, 5, -17], [25, 9, 16], 'dark', { r: [8, 10, 0] });
for (const s of [-1, 1]) for (const i of [1, 2, 3, 4]) { const n = `finger${i}_${s < 0 ? 'r' : 'l'}`, x = s * (45 + i * 6.4), o = s * (i - 2.5) * 2.4, l = [12, 15, 14, 10][i - 1]; if (s < 0 && i === 4) { M.b(n, [x, 3.5, -25], [6, 6, 5], 'dark', { r: [0, 0, 0], tone: -0.6, folds: 0 }); continue; } M.b(n, [x + o * 0.4, 3.6, -22 - l * 0.4], [6, 6, l], 'dark', { r: [6, -o * 3, 0], folds: 0 }); M.b(n, [x + o, 3, -23 - l], [7.5, 5.5, 7], 'dark', { r: [4, -o * 3, 0], tone: 0.6, folds: 0 }); M.b(n, [x + o * 1.2, 4, -27 - l], [4, 3, 4], 'horn', { r: [16, -o * 3, 0], tone: 2 }); }
// hind legs folded high beside the rump
M.m('thigh_#', [42, 30, 32], [34, 20, 21], 'hide', { warts: 1.4, r: [0, 24, -24], tone: -0.4 });
M.m('shin_#', [54, 22, 36], [17, 34, 17], 'dark', { r: [30, 0, 8], tone: 0.1 });
M.m('foot_#', [56, 4, 34], [18, 8, 30], 'dark', { r: [0, -16, 0], tone: -0.2 });
for (const s of [-1, 1]) for (const i of [-1, 0, 1]) M.b(`foot_${s < 0 ? 'r' : 'l'}`, [s * (60 + i * 6.5), 3, 16 - (i === 0 ? 2 : 0)], [6, 5, 13], 'dark', { r: [4, -s * (16 + i * 10), 0], tone: 0.4, folds: 0 });

// ---------------------------------------------------------------- the Moon it lay under: crater warts and slabs of crust
M.b('body', [-6, 56, 24], [44, 8, 35], 'crust', { r: [-7, 5, 3], plain: 1, fx: pit([0.3, 0.75, 5], [0.85, 0.2, 5], [0.86, 0.72, 3]) });
{ const C = [-7, 60.6, 23]; [[0, 10, 5], [45, 9, 4], [90, 11, 6], [135, 9, 6], [180, 10, 5], [225, 8, 4], [270, 6, 2.5], [315, 9, 4]].forEach(([a, w, h]) => { const t = a * Math.PI / 180; M.b('body', [C[0] + Math.cos(t) * 12, C[1] - Math.sin(t) * 1.5 + h * 0.3 - Math.cos(t) * 0.6, C[2] + Math.sin(t) * 12], [5, h, w], 'crust', { r: [-7, -a, 3], plain: 1, tone: 0.3 }); }); M.b('body', [C[0], C[1] - 0.3, C[2]], [19, 1.5, 19], 'crust', { r: [-7, 0, 3], plain: 1, tone: -2.6, dust: 0.3 }); }
M.b('body', [25, 54, 18], [23, 8, 27], 'crust', { r: [-4, -12, 15], tone: -0.2, fx: pit([0.5, 0.45, 8]) });
M.b('body', [-33, 51, 17], [17, 7, 25], 'crust', { r: [-2, 10, -22], tone: -0.4, fx: pit([0.5, 0.6, 5]) });
M.b('rump', [4, 44, 46], [40, 7, 21], 'crust', { r: [-34, -5, -3], tone: -0.4, fx: pit([0.3, 0.5, 7], [0.75, 0.6, 4]) });
M.b('rump', [-8, 35, 59], [23, 6, 16], 'crust', { r: [-54, 8, 4], tone: -0.8 });
M.b('head', [-9, 57, -10], [26, 5, 18], 'crust', { r: [0, 8, 2], tone: -0.3, fx: pit([0.4, 0.5, 6]) }); M.b('head', [13, 56.6, -8], [15, 5, 15], 'crust', { r: [2, -18, -3], tone: -0.6 });
M.b('arm_l', [52, 43.5, 8], [18, 5, 21], 'crust', { r: [2, -14, 18], tone: -0.4, fx: pit([0.5, 0.5, 6]) }); M.b('arm_l', [63, 39, 7], [10, 5, 14], 'crust', { r: [2, -6, 34], tone: -0.8 });
M.b('thigh_r', [-47, 43, 30], [18, 5, 16], 'crust', { r: [0, -20, -20], tone: -0.7 });

for (const [b, x, y, z, s, rr] of [['arm_r', -54, 42, 2, 6, 20], ['arm_r', -48, 43.6, 12, 4, 10], ['arm_r', -61, 38.4, 10, 4, -20], ['head', 40, 51, -24, 5, 24], ['head', -41, 52, -17, 6, 12], ['head', -42, 49, -26, 3.5, 30], ['jaw', -49.6, 24, -20, 5, 12], ['jaw', -49.8, 19, -11, 3.5, 30], ['jaw', 50, 17, -24, 6, 16], ['thigh_l', 50, 41, 28, 6, 24], ['thigh_l', 42, 42, 36, 4, 10]]) M.b(b, [x, y, z], [s, s * 0.8, s], 'hide', { r: [10, rr, rr * 0.4], tone: 0.4, folds: 0 });   // the biggest warts are real lumps
M.closed = { jaw: [0, 0, 0] };
M.open = { body: [-4, 0, 0], head: [-27, 0, 0], jaw: [7, 0, 0], tongue1: [-3, 0, 0], tongue2: [-4, 5, 0], tongue3: [18, 5, 0] };
M.lookAt = [0, 8, 0]; M.lookDist = 60; M.manAt = [3, 0, -16];
M.k = 1 / 4.7;
M.finish({ head: [-18, 0, 0] });
module.exports = M;
