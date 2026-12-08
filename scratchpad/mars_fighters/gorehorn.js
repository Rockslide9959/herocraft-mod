// GOREHORN (match 5): about 5 blocks at the shoulder, 9 long (8 units = 1 block). A wall of a skull, one horn as long as a man, Ares crystal grown through
// the hump, the stumps of the spears that didn't stop it. Faces -Z.
'use strict';
const { Beast, FX, GLOW } = require('./mats.js');
const A = FX.all, M = new Beast('gorehorn'); M.k = 1 / 8; M.TW = 1024;
const B = (n, p, v) => M.bone(n, p, v);
B('root', null, [0, 0, 0]); B('body', 'root', [0, 26, 6]); B('chest', 'body', [0, 27, -6]); B('rump', 'body', [0, 27, 16]); B('neck', 'chest', [0, 27, -16]); B('head', 'neck', [0, 26, -24]); B('jaw', 'head', [0, 19, -26]);
B('tail1', 'rump', [0, 32, 30]); B('tail2', 'tail1', [0, 28, 40]);
for (const n of ['r', 'l']) {
	const s = n === 'r' ? -1 : 1;
	B(`ear_${n}`, 'head', [s * 10, 31, -26]);
	B(`arm_${n}`, 'chest', [s * 10, 26, -8]); B(`fore_${n}`, `arm_${n}`, [s * 13, 14, -5]); B(`hand_${n}`, `fore_${n}`, [s * 12.5, 3.5, -8]);
	B(`thigh_${n}`, 'rump', [s * 8, 26, 20]); B(`shin_${n}`, `thigh_${n}`, [s * 10, 14, 17]); B(`foot_${n}`, `shin_${n}`, [s * 10, 3.5, 23]);
}
const h = (b, c, s, o) => M.b(b, c, s, 'sand', Object.assign({ tone: -0.6, fx: FX.fibres(5, 0.35) }, o)), m = (b, c, s, o, mat = 'sand') => M.m(b, c, s, mat, Object.assign({ tone: -0.6 }, o));
// hide in slabs, darker toward the top: a hump over the shoulders, a tucked belly
h('chest', [0, 28, -6], [26, 24, 24], { fx: FX.scars(3, 14) }); h('chest', [0, 38, -5], [21, 12, 24], { tone: -1.2, r: [-6, 0, 0] }); h('chest', [0, 44, -3], [14, 6, 18], { tone: -1.7, r: [-8, 0, 0] });
m('chest', [12, 30, -7], [8, 20, 18], { r: [0, 0, 8], fx: FX.scars(2, 12) }); h('chest', [0, 16, -6], [18, 5, 20], { tone: 0.6 });
h('body', [0, 28, 8], [23, 21, 18], { tone: -0.8 }); h('body', [0, 37, 9], [16, 7, 20], { tone: -1.4, r: [8, 0, 0] }); h('body', [0, 18, 8], [17, 5, 17], { tone: 0.6 });
h('rump', [0, 28, 21], [22, 20, 18], { tone: -0.8, r: [8, 0, 0], fx: FX.scars(3, 12) }); h('rump', [0, 34, 24], [15, 8, 14], { tone: -1.2, r: [24, 0, 0] });
// neck and the plate of a skull
h('neck', [0, 28, -18], [20, 20, 12], { tone: -0.9 }); h('neck', [0, 37, -16], [14, 8, 12], { tone: -1.4, r: [16, 0, 0] });
const bone = (b, c, s, o) => M.b(b, c, s, 'horny', Object.assign({ fx: A(FX.dents(5)) }, o));
h('head', [0, 25, -28], [17, 15, 14], { tone: -0.5 }); h('head', [0, 21.5, -37], [11.5, 9, 10], { tone: -0.2, r: [10, 0, 0] });
bone('head', [0, 34, -29], [22, 7, 16], { r: [22, 0, 0], tone: 0.4 }); bone('head', [0, 31, -36.4], [16, 8, 7], { r: [38, 0, 0], tone: 0.8 }); m('head', [9.6, 31, -27], [7, 12, 13], { r: [10, 0, -16], tone: 0, fx: FX.dents(4) }, 'horny');
m('head', [7.4, 28.2, -35.2], [6, 2.5, 6], { r: [14, -18, -14], tone: 0.6 }, 'horny');                       // brows
m('head', [7.2, 25.8, -35.4], [1, 2, 3], { fx: F => { if (F.f === 'east' || F.f === 'west' || F.f === 'north') for (let i = 0; i < F.w * F.h; i++) F.glow[i] = (i % F.w) === 2 ? GLOW.amberL : GLOW.red; } }, 'void');
h('head', [0, 20, -42.4], [9.5, 7.5, 3], { tone: 0.2, fx: FX.on('north', F => { for (const x of [4, 13]) for (let y = 4; y < 8; y++) { F.set(x, y, 0, 'void'); F.set(x + 1, y, 1, 'void'); } }) });
bone('head', [0, 25.4, -42], [8, 4, 5], { r: [24, 0, 0], tone: 0.6 });
h('jaw', [0, 16.4, -34.5], [9, 4, 15], { tone: 0.2 }); m('jaw', [4.4, 19.2, -39.6], [1.6, 3.6, 1.6], { tone: 0 }, 'tusk'); M.b('head', [0, 18.4, -35], [8, 1.5, 12], 'void');
// the horn: ringed, chipped, the tip polished on other people's walls
M.taper('head', [[0, 26, -42.6], [0, 30.5, -49.6], [0, 37, -54.6], [0, 45, -57], [0, 51, -57]], [[7.5, 7.5], [6, 6], [4.5, 4.5], [2.6, 2.6]], 'tusk', { fx: F => { if (F.f !== 'up' && F.f !== 'down') for (let y = 2; y < F.h; y += 5) for (let x = 0; x < F.w; x++) { F.add(x, y, -1.4); F.add(x, y + 1, 0.8); } } });
M.b('head', [0, 28.6, -46.4], [9, 3, 9], 'bronze', { r: [44, 0, 0], fx: FX.rivets(4, 1) });
for (const s of [-1, 1]) M.taper('head', [[s * 11, 34, -28], [s * 18, 35, -32], [s * 23, 39, -38], [s * 23.4, 45, -43]], [[5.5, 5.5], [4.2, 4.2], [2.6, 2.6]], 'tusk', { tone: -0.6 });
m('ear_#', [12.4, 29, -23], [6, 4, 2], { r: [0, 20, 24], tone: -0.8 });
// frill spikes
for (const [x, y, z, r] of [[-11, 40, -21, 24], [-4, 42, -21, 8], [4, 42, -21, -8], [11, 40, -21, -24]]) M.b('head', [x, y, z], [3, 7, 3], 'horny', { r: [-34, 0, r], tone: 0.8 });
// legs
const leg = (u, l, f, p, k, w, o) => { M.mm(u, p, k, w, 'sand', { q: 4, tone: -0.7, fx: FX.fibres(5, 0.35) }); M.mm(l, [k[0], k[1] + 2, k[2]], o, [w[0] * 0.72, w[1] * 0.72], 'sand', { q: 3, tone: -0.9 }); };
leg('arm_#', 'fore_#', 'hand_#', [11, 28, -8], [13, 14, -5], [12, 14], [12.5, 4, -8]);
leg('thigh_#', 'shin_#', 'foot_#', [9, 28, 20], [10, 14, 17], [12, 16], [10, 4, 23]);
for (const [b, x, z] of [['hand_#', 12.5, -8.6], ['foot_#', 10, 22.4]]) { m(b, [x, 3.6, z], [10.5, 7, 11], { tone: -1 }); for (const i of [-1, 0, 1]) m(b, [x + i * 3.5, 2, z - 5.4], [3, 4, 3], { tone: 0.2, r: [10, 0, 0] }, 'horny'); m(b, [x, 8, z + 1], [9.6, 2.6, 9.8], { tone: -0.4, fx: A(FX.rivets(4, 0), FX.dents(2)) }, 'steel'); }
// tail
h('tail1', [0, 29.6, 35], [7, 7, 14], { r: [-24, 0, 0], tone: -1 }); h('tail2', [0, 25.4, 44], [5, 5, 12], { r: [-20, 0, 0], tone: -1 }); M.b('tail2', [0, 23, 50.6], [9, 8, 8], 'horny', { fx: FX.dents(4) }); for (const s of [-1, 1]) M.b('tail2', [s * 5.6, 23.6, 51], [5, 2.5, 2.5], 'tusk', { r: [0, 0, s * -12] });
// crystal through the hump, and what people left in it
const cr = (b, x, y, z, w, l, rx, rz) => M.b(b, [x, y, z], [w, l, w], 'crystal', { r: [rx, 20, rz], fx: A(FX.facets(), F => { if (F.f !== 'down') for (let y2 = 0; y2 < F.h; y2++) for (let x2 = 0; x2 < F.w; x2++) if (F.v[y2 * F.w + x2] > 5.4) F.glow[y2 * F.w + x2] = F.v[y2 * F.w + x2] > 7 ? GLOW.hot : GLOW.red; }) });
cr('chest', -3, 50, -4, 5, 14, -14, 8); cr('chest', 4, 49, -8, 4, 12, 16, -14); cr('chest', -7, 47, -10, 3.5, 9, 20, 22); cr('chest', 6, 48, 3, 4, 11, -24, -16); cr('chest', -6, 47, 5, 3, 9, -28, 14); cr('body', 2, 43, 13, 3.5, 9, -20, -8); cr('body', -4, 42, 17, 2.5, 7, -30, 12); cr('rump', 3, 40, 25, 2.5, 6, -36, -10); cr('chest', 14, 40, -2, 3, 8, -10, -44); cr('chest', -14.6, 38, 2, 3, 8, -16, 46);
for (const [b, x, y, z, rx, rz, l] of [['chest', 16, 34, -10, 30, -60, 16], ['body', -13, 34, 10, -20, 56, 14], ['rump', 10, 38, 22, -30, -34, 13]]) { M.b(b, [x, y, z], [1.5, l, 1.5], 'leather', { r: [rx, 0, rz] }); }
// a collar with the arena's chain still on it
M.b('neck', [0, 28, -20], [23.5, 23, 4], 'steel', { tone: -0.6, fx: A(FX.rivets(7, 2), FX.dents(6)) }); for (let i = 0; i < 4; i++) M.b('neck', [0, 14.6 - i * 3, -20], i % 2 ? [1.2, 4, 3] : [3, 4, 1.2], 'steel', { tone: 0.2 });
M.finish({});
module.exports = M;
