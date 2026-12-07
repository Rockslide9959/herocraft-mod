// CONCEPT 1 - THE GORGER: a knuckle-walking hulk whose lower jaw IS its chest. It carries a slab of the Moon's surface on its back.
'use strict';
const { Beast } = require('./kit.js');
const M = new Beast('gorger');
const B = (n, p, v) => M.bone(n, p, v);
B('root', null, [0, 0, 0]);
B('pelvis', 'root', [0, 36, 26]);
B('spine', 'pelvis', [0, 42, 22]);
B('chest', 'spine', [0, 54, 12]);
B('crust', 'chest', [0, 84, 10]);
B('head', 'chest', [0, 74, -4]);
B('jaw', 'chest', [0, 61, -8]);
B('tongue1', 'jaw', [0, 45, -10]); B('tongue2', 'tongue1', [0, 47, -22]); B('tongue3', 'tongue2', [0, 47, -32]);
for (const n of ['r', 'l']) {
	const s = n === 'r' ? -1 : 1;
	B(`eyelid_${n}`, 'head', [s * 11, 79, -42]);
	B(`arm_${n}`, 'chest', [s * 28, 74, 0]); B(`forearm_${n}`, `arm_${n}`, [s * 42, 44, 6]); B(`hand_${n}`, `forearm_${n}`, [s * 36, 13, -15]);
	for (const i of [1, 2, 3]) B(`finger${i}_${n}`, `hand_${n}`, [s * (36 + (i - 2) * 6), 8, -23]);
	B(`thumb_${n}`, `hand_${n}`, [s * 28, 9, -16]);
	B(`thigh_${n}`, 'pelvis', [s * 14, 37, 26]); B(`shin_${n}`, `thigh_${n}`, [s * 22, 20, 15]); B(`foot_${n}`, `shin_${n}`, [s * 20, 5, 26]);
}

// ---------------------------------------------------------------- trunk
M.b('pelvis', [0, 37, 28], [32, 22, 21], 'hide', { r: [-12, 0, 0], tone: -0.8 });
M.b('pelvis', [0, 27, 24], [19, 8, 16], 'dark', { r: [-6, 0, 0] });
M.b('spine', [0, 48, 18], [43, 27, 25], 'hide', { warts: 1, r: [14, 0, 0], folds: 1.8, tone: -0.2 });
M.b('spine', [0, 60, 24], [37, 26, 18], 'hide', { r: [-14, 0, 0], folds: 1.2, tone: -0.4 });      // back muscles under the crust
M.b('spine', [0, 37, 8], [32, 17, 18], 'belly', { r: [24, 0, 0], pleat: 6, tone: -0.6 });          // slung belly
M.b('chest', [0, 62, 6], [48, 32, 30], 'hide', { folds: 0.7 });
M.b('chest', [0, 82, 8], [43, 22, 31], 'hide', { r: [8, 0, 0] });
M.b('chest', [-2, 94, 12], [33, 14, 26], 'hide', { r: [2, 0, 4], tone: -0.3 });
M.m('chest', [20, 85, -3], [17, 14, 24], 'hide', { r: [18, 0, 22] });                          // traps rolling into the skull
M.m('chest', [13, 92, -3], [12, 10, 16], 'hide', { r: [34, 0, 14], tone: 0.3, foldDir: 'v' });
M.m('chest', [22, 56, 8], [10, 26, 26], 'hide', { r: [8, 0, -6], foldDir: 'v', tone: -0.4 });   // lat slabs
// ribs pressing through the left flank, uneven
for (const [y, z, l, r] of [[62, 4, 22, 20], [56, 5, 20, 24], [50.5, 7, 15, 30]]) M.b('chest', [26.5, y, z], [3, 3, l], 'hide', { r: [r, 4, 0], tone: 1.2, folds: 0 });
// throat: nested arches so the gullet really goes back, not a painted hole
M.b('chest', [0, 57, -11], [34, 24, 5], 'flesh', { tone: -1.6, ridgeDir: 'h', fx: F => { if (F.f !== 'north') return; for (let y = 0; y < F.h; y++) for (let x = 0; x < F.w; x++) { const d = Math.hypot((x - F.w / 2) / (F.w * 0.33), (y - F.h * 0.5) / (F.h * 0.42)); if (d < 1) F.set(x, y, d < 0.72 ? 0 : 1, 'flesh'); else if (d < 1.16) F.add(x, y, 1.6); } } });
M.m('chest', [17, 57, -14], [6, 25, 5], 'flesh', { r: [0, 10, 6], ridgeDir: 'h', tone: -0.4 });
M.m('chest', [13, 66, -14], [12, 4, 5], 'flesh', { r: [0, 0, -24], tone: -0.2 });
M.b('chest', [1, 64, -13.5], [4, 8, 3], 'flesh', { tone: 0.8, r: [0, 0, 5] });                                           // uvula
M.m('chest', [22, 63, -12], [9, 17, 15], 'hide', { r: [16, 0, 4], foldDir: 'v', tone: -0.3 });   // masseter: carries the jaw hinge

// ---------------------------------------------------------------- skull / upper jaw
M.b('head', [0, 77, -17], [33, 17, 25], 'hide', { r: [5, 0, 0] });
M.b('head', [0, 74, -34], [39, 13, 17], 'hide', { r: [4, 0, 0], folds: 0.6 });
M.b('head', [0, 83, -29], [27, 7, 23], 'hide', { r: [9, 0, 0], tone: -0.6 });
M.b('head', [-2, 86, -22], [17, 5, 17], 'crust', { r: [12, 3, 2] });
M.m('head', [19, 72, -26], [5, 11, 25], 'hide', { r: [5, 4, 0], tone: 0.5 });                  // zygomatic arch
// face: an angry V of heavy brow, the eyes sunk in a black groove under it and running right round the corner of the skull
M.m('eyelid_#', [8, 81.2, -42.4], [15, 5, 9], 'hide', { r: [16, 0, -17], folds: 1.2, tone: -0.5 });
M.m('eyelid_#', [19, 84, -39], [13, 5, 13], 'hide', { r: [10, 14, -20], folds: 0.8, tone: -0.7 });
M.b('eyelid_r', [-22, 88, -34], [8, 5, 13], 'crust', { r: [8, -20, 26], tone: -0.4 });
M.b('eyelid_l', [22, 87.5, -33], [5, 4, 8], 'crust', { r: [8, 24, -30], tone: -0.8 });
M.b('head', [0, 79.5, -41], [7, 8, 8], 'hide', { r: [18, 0, 0], folds: 2, tone: -0.9, cell: 3 });      // glabella, bunched
M.b('head', [0.5, 84, -36], [9, 5, 13], 'crust', { r: [12, 4, 3], tone: -0.5 });
M.m('head', [11.6, 77.8, -40.5], [20, 7, 4], 'horn', { r: [0, 0, -17], tone: -2.8, noEdge: true });
M.b('head', [-12.6, 78.3, -43.6], [20, 1.5, 2], 'eye', { r: [0, 0, 17], pupil: 0.68 });
M.b('head', [12.6, 78.3, -43.6], [20, 1.5, 2], 'eye', { r: [0, 0, -17], pupil: 0.32 });
M.b('eyelid_l', [20, 80.4, -43.6], [5, 3, 4], 'hide', { r: [0, 0, -30], tone: 0.2, folds: 0 });                            // scarred lid droops over the left eye
M.m('head', [13, 72.8, -41], [20, 6, 8], 'hide', { r: [-12, 8, -13], folds: 0.6, tone: 0.3, fx: F => { if (F.f === 'north' && F.c.from[0] > 0) { F.scar(20, -1, -0.45, 1, 14, 1); F.scar(27, 1, -0.4, 1, 9, 0); } } });
M.m('head', [20, 71, -35], [6, 9, 14], 'hide', { r: [0, 10, -8], folds: 0.6, tone: 0.1 });
M.b('head', [0, 73.5, -42.5], [13, 8, 8], 'hide', { r: [-14, 0, 0], folds: 0.6, cell: 4, fx: F => { if (F.f === 'north') for (const s of [0, 1]) for (let i = 0; i < 6; i++) { const x = s ? 16 + i : 9 - i; F.set(x, 10 - (i >> 1), 0); if (i < 4) F.set(x, 11 - (i >> 1), 1); F.add(x, 9 - (i >> 1), 1.2); } } });   // two low slit nostrils
M.m('head', [10, 69, -41.5], [19, 5, 9], 'hide', { r: [-3, 4, 6], folds: 1, tone: -0.2, cell: 3 });   // lips, curling up off the gums
M.b('head', [0, 65, -39], [35, 3, 11], 'flesh', { tone: 1.2, ridge: 4 });                        // gum
M.b('head', [0, 66, -23], [33, 5, 26], 'flesh', { ridgeDir: 'h', ridge: 6 });                    // palate
M.m('head', [17, 65.5, -25], [4, 4, 22], 'flesh', { tone: 1 });
const tooth = (bone, x, y, z, len, w, lean, mat = 'bone') => { const d = bone === 'jaw' ? 1 : -1; M.taper(bone, [[x, y, z], [x + lean * 0.35, y + d * len * 0.45, z - 0.4], [x + lean * 0.7, y + d * len * 0.8, z + 0.2], [x + lean, y + d * len, z + 1]], [w, w * 0.75, w * 0.42], mat); };
// upper row, hand-placed: two great tusks, a snapped stump, a gap where one was lost
tooth('head', -15.5, 65, -42, 9, 4, -0.5); tooth('head', -10.2, 65, -43, 14, 5, -1); tooth('head', -4.6, 65, -43.4, 6.5, 3.5, 0.5); tooth('head', -0.4, 65, -43.6, 5, 3, 0);
M.b('head', [4.6, 62.6, -43.4], [4.5, 5, 4], 'bone', { tone: -1, r: [0, 0, 6] });                 // snapped stump
tooth('head', 13.8, 65, -42.6, 11.5, 4.5, 1.2); tooth('head', 17.4, 65, -38, 5, 3, 0.4);
for (const [x, z, l] of [[-17.4, -36, 6.5], [-17.6, -31, 4.5], [-17.4, -25, 7], [17.6, -32, 7.5], [17.5, -26.5, 4], [17.4, -21, 5.5]]) tooth('head', x, 65, z, l, 3, 0);

// ---------------------------------------------------------------- lower jaw = breastbone
M.m('jaw', [20, 48, -25], [7, 13, 37], 'hide', { r: [9, 0, 0], folds: 0.8, dust: 0, tone: -0.2 });
M.m('jaw', [19, 54, -25], [4, 3, 33], 'flesh', { r: [9, 0, 0], tone: -0.8 });                         // wet inner lip
M.m('jaw', [21, 57, -10], [6, 12, 11], 'hide', { r: [-6, 0, 0] });                              // hinge horn
M.b('jaw', [0, 45.5, -42], [41, 9, 9], 'hide', { warts: 0.8, fx: F => { if (F.f === 'north') F.scar(22, 2, 1, 0.8, 14, 1); }, r: [3, 0, 0], folds: 1.1, dust: 0 });
M.m('jaw', [20, 43, -38.5], [8, 13, 10], 'hide', { r: [6, 24, 0], tone: -0.5, dust: 0 });                        // jaw corners
M.b('jaw', [0, 38.5, -39.5], [35, 10, 10], 'belly', { r: [24, 0, 0], pleat: 6 });                     // pleated chin, like a whale's throat
M.b('jaw', [0, 36, -23], [38, 8, 33], 'belly', { r: [4, 0, 0], pleat: 6 });
M.b('jaw', [0, 31, -17], [29, 9, 27], 'belly', { r: [10, 0, 0], pleat: 6, tone: -0.4 });
M.b('jaw', [0, 41.5, -24], [34, 4, 32], 'flesh', { tone: -0.6 });
M.b('jaw', [0, 49.5, -40], [35, 4, 7], 'flesh', { tone: 1.2, ridge: 4 });
M.m('jaw', [17, 52, -24], [4, 5, 28], 'flesh', { r: [9, 0, 0], tone: 1 });
tooth('jaw', -15, 50, -42, 11, 4.5, -0.8); tooth('jaw', -6.8, 51, -43, 6, 3.5, 0.6); tooth('jaw', -2.4, 51, -43.4, 8.5, 4, -0.4); tooth('jaw', 3, 51, -43.2, 5, 3, 0.6); tooth('jaw', 8.6, 51, -43, 13.5, 5, 0.8); tooth('jaw', 16, 50, -41, 7, 3.5, 0.6);
for (const [x, z, l] of [[-17.5, -35, 5], [-17.5, -28, 7.5], [-17.5, -21, 4.5], [17.5, -33, 5], [17.5, -23, 7]]) tooth('jaw', x, 53 + (z + 28) * -0.1, z, l, 3, 0);
M.b('tongue1', [0, 45, -17], [20, 6, 18], 'flesh', { tone: 1, r: [-8, 0, 0], ridgeDir: 'h' });
M.b('tongue2', [0.5, 46, -29], [17, 5, 14], 'flesh', { tone: 1.3, r: [4, 3, 0], ridgeDir: 'h' });
M.b('tongue3', [1.5, 45.5, -36], [12, 4, 7], 'flesh', { tone: 1.6, r: [12, 8, 0] });

// ---------------------------------------------------------------- arms
M.m('arm_#', [32, 74, 0], [20, 19, 23], 'hide', { r: [0, 0, 18], folds: 0.7 });
M.m('arm_#', [38.5, 67, -1], [12, 18, 20], 'hide', { warts: 1, r: [6, 0, -10], foldDir: 'v', tone: 0.2 });   // deltoid
M.m('arm_#', [30, 64, -9], [13, 12, 8], 'hide', { r: [10, -14, 12], tone: -0.1 });                // pec strap
M.mm('arm_#', [35, 70, 1], [43, 45, 6], [15, 18], 'hide', { foldDir: 'h', tone: -0.5 });
M.m('forearm_#', [41.5, 44, 7], [17, 14, 18], 'dark', { r: [-24, 0, 6], tone: 0.2 });               // elbow mass
M.m('forearm_#', [44.5, 34, 1], [12, 24, 18], 'dark', { r: [-38, 6, 16], foldDir: 'h', tone: 0.5, dust: 0 });   // outer muscle, bulging high
M.m('forearm_#', [37, 32, -1], [13, 25, 15], 'dark', { r: [-32, -8, 2], foldDir: 'h', tone: 0 });       // inner muscle
M.m('forearm_#', [40.5, 33, -5.6], [15, 25, 9], 'dark', { r: [-38, 2, 9], foldDir: 'v', tone: 0.4, dust: 0 });       // long flexor on top
M.m('forearm_#', [38, 18, -12], [14, 17, 14], 'dark', { dust: 0, r: [-32, 0, 12], tone: 0.2 });
M.m('forearm_#', [37, 13, -16.5], [17, 6, 15], 'dark', { r: [4, 0, 4], tone: -0.6, cell: 3, folds: 2 });  // wrist rolls
M.taper('forearm_r', [[-43, 47, 14], [-43.5, 50, 20], [-43, 55, 24]], [7, 4.5], 'horn'); M.taper('forearm_l', [[43, 47, 14], [43.5, 49, 19]], [7, 5], 'horn');   // elbow spurs, the left one snapped
for (const s of [-1, 1]) {
	const n = s < 0 ? 'r' : 'l';
	M.b(`hand_${n}`, [s * 36, 9.5, -18], [21, 10, 14], 'dark', { r: [12, 0, 0], tone: -0.4 });
	for (const i of [1, 2, 3]) {
		const x = s * (36 + (i - 2) * 6.7), z = -24 - (i === 2 ? 1.5 : 0);
		M.b(`finger${i}_${n}`, [x, 8.5, z], [6, 7, 8], 'dark', { r: [28, 0, 0], tone: 0.2, folds: 0 });
		M.b(`finger${i}_${n}`, [x, 3.4, z - 2], [5.5, 7, 6], 'dark', { r: [-12, 0, 0], tone: -0.5, folds: 0 });
		if (!(s > 0 && i === 3)) M.taper(`finger${i}_${n}`, [[x, 3, z - 3.5], [x, 2.6, z - 7.5], [x, 0.8, z - 11]], [3.5, 2.5], 'horn');
	}
	M.b(`thumb_${n}`, [s * 26, 6.5, -17], [6, 8, 7], 'dark', { r: [10, 0, s * 24], folds: 0 });
	M.taper(`thumb_${n}`, [[s * 24.5, 4, -19], [s * 24, 2, -23], [s * 24.5, 0.8, -25.5]], [3.5, 2], 'horn');
}
// ---------------------------------------------------------------- short bowed hind legs
M.mm('thigh_#', [15, 39, 27], [22, 19, 13], [19, 21], 'hide', { tone: -1 });
M.mm('shin_#', [22, 21, 14], [20, 5, 26], [13, 14], 'dark', { tone: 0.2 });
M.m('shin_#', [22, 20, 11], [13, 10, 8], 'dark', { r: [16, 0, 0], tone: 0.6 });
M.m('foot_#', [20.5, 3, 19], [15, 6, 22], 'dark', { tone: -0.2 });
for (const s of [-1, 1]) for (const i of [-1, 0, 1]) M.taper(`foot_${s < 0 ? 'r' : 'l'}`, [[s * 20.5 + i * 5, 2.6, 9], [s * 20.5 + i * 5.4, 2, 5], [s * 20.5 + i * 5.6, 0.8, 2.5]], [4, 2.5], 'horn');

// ---------------------------------------------------------------- the piece of the Moon on its back
const crater = (x, y, r) => F => { if (F.f === 'up') F.crater(F.w * x, F.h * y, r, 1.1); };
M.b('crust', [-6, 101, 17], [33, 7, 29], 'crust', { r: [-13, 4, 7], plain: 1, fx: F => { if (F.f === 'up') { F.crater(56, 50, 5); F.crater(10, 50, 3); } } });
M.b('crust', [9, 99.5, 10], [16, 7, 21], 'crust', { r: [-4, -16, 13], plain: 1, tone: -0.2, fx: crater(0.6, 0.4, 5) });
M.b('crust', [-14, 99, 0], [15, 9, 10], 'crust', { r: [16, 18, 3], tone: -0.3 });
M.b('crust', [-3, 103.5, 2], [8, 6, 8], 'crust', { r: [20, 35, -8], tone: 0.1 });
// a real crater, built: eight rim stones of different heights around a sunken floor, one side collapsed
{ const C = [-6, 104.5, 15]; [[0, 9, 5], [45, 8, 4], [90, 10, 6], [135, 8, 5], [180, 9, 4], [225, 7, 3], [270, 6, 2.5], [315, 8, 4]].forEach(([a, w, h]) => { const t = a * Math.PI / 180; M.b('crust', [C[0] + Math.cos(t) * 11, C[1] - Math.sin(t) * 11 * 0.22 + h * 0.35 - Math.cos(t) * 11 * 0.12, C[2] + Math.sin(t) * 11], [5, h, w], 'crust', { r: [-13, -a, 7], plain: 1, tone: 0.4 }); });
M.b('crust', [C[0], C[1] - 0.4, C[2]], [17, 1.5, 17], 'crust', { r: [-13, 0, 7], plain: 1, tone: -2.6, dust: 0.3 }); }
M.b('crust', [17, 95, 20], [17, 8, 27], 'crust', { r: [-20, -12, 24], fx: crater(0.5, 0.4, 6) });
M.b('crust', [-20, 97, 2], [11, 12, 12], 'crust', { r: [12, 20, 16], tone: -0.2 });                  // boulder
M.b('crust', [-4, 88, 31], [35, 9, 20], 'crust', { r: [-52, 4, 3], fx: crater(0.35, 0.5, 8) });
M.b('crust', [4, 72, 35], [27, 8, 19], 'crust', { r: [-64, -6, -4], tone: -0.3, fx: crater(0.6, 0.5, 5) });
M.b('spine', [-2, 57, 33], [20, 7, 15], 'crust', { r: [-60, 5, 4], tone: -0.6 });
M.b('pelvis', [1, 44, 39], [13, 6, 12], 'crust', { r: [-50, -8, 0], tone: -0.8 });
// right shoulder is plated, the left one lost its plate and healed badly
M.b('arm_r', [-35, 85, -1], [25, 6, 27], 'crust', { r: [8, 6, -20], fx: F => { if (F.f === 'up') F.crater(26, 26, 10, 1.1); } });
M.b('arm_r', [-39, 89, 4], [13, 5, 15], 'crust', { r: [4, 18, -24], tone: 0.3 });
M.b('arm_r', [-47, 76, 0], [6, 13, 19], 'crust', { r: [0, 4, 14], tone: -0.5 });
M.b('arm_l', [35, 83.5, 6], [13, 4, 14], 'crust', { r: [4, 12, 22], tone: -0.6 });

M.closed = { jaw: [0, 0, 0] };
M.open = { jaw: [41, 0, 0], head: [-13, 0, 0], tongue1: [-10, 0, 0], tongue2: [-6, 8, 0], tongue3: [22, 10, 0], chest: [-3, 0, 0], arm_r: [3, 0, 0], arm_l: [3, 0, 0] };
M.k = 1 / 4.4;
M.finish({ jaw: [26, 0, 0], head: [-6, 0, 0] });
module.exports = M;
