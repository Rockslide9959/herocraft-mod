// DUST HOUND (match 1): a lean sand-coloured runner, a bit over a block at the shoulder (20 units = 1 block). Bone crest, no ears to speak of, a jaw that opens too far.
'use strict';
const { Beast, FX, GLOW } = require('./mats.js');
const A = FX.all, M = new Beast('dust_hound'); M.k = 1 / 20; M.TW = 256;
const B = (n, p, v) => M.bone(n, p, v);
B('root', null, [0, 0, 0]); B('body', 'root', [0, 18, 2]); B('chest', 'body', [0, 18, -3]); B('rump', 'body', [0, 18, 8]); B('neck', 'chest', [0, 20, -9]); B('head', 'neck', [0, 23, -14]); B('jaw', 'head', [0, 21.5, -15]); B('tail1', 'rump', [0, 20, 14]); B('tail2', 'tail1', [0, 19, 21]);
for (const n of ['r', 'l']) { const s = n === 'r' ? -1 : 1; B(`arm_${n}`, 'chest', [s * 3.6, 17, -6]); B(`fore_${n}`, `arm_${n}`, [s * 3.8, 9.5, -3.5]); B(`hand_${n}`, `fore_${n}`, [s * 3.8, 2, -6]); B(`thigh_${n}`, 'rump', [s * 3.4, 17, 10]); B(`shin_${n}`, `thigh_${n}`, [s * 3.8, 10, 7.5]); B(`foot_${n}`, `shin_${n}`, [s * 3.8, 2, 13]); }
const s = (b, c, z, o) => M.b(b, c, z, 'sand', o), m = (b, c, z, o, mat = 'sand') => M.m(b, c, z, mat, o);
s('chest', [0, 18, -4.5], [9, 10.5, 12], { fx: A(FX.on('east west', F => { for (let x = 4; x < F.w - 2; x += 4) for (let y = 7; y < F.h - 2; y++) { F.add(x, y, -1.5); F.add(x + 1, y, 0.9); } })) });
s('chest', [0, 22.4, -4], [6, 3, 12], { tone: -1.6 }); s('body', [0, 18.6, 4], [6.5, 7, 9], { tone: -0.2 }); s('body', [0, 22, 4], [4.6, 1.6, 10], { tone: -1.6 }); s('rump', [0, 18.2, 10], [7.5, 8.5, 8], { tone: -0.1 }); s('rump', [0, 22.2, 9.6], [5, 2, 7], { tone: -1.6 });
M.limb('neck', [0, 20, -8], [0, 23.4, -13.6], [6, 7.5], 'sand', { over: 1, tone: -0.1 }); s('neck', [0, 24.4, -10], [4, 2, 6], { tone: -1.6, r: [28, 0, 0] });
// head
s('head', [0, 24, -15.6], [6.5, 5.5, 6.5], {}); s('head', [0, 23, -21], [4, 3.2, 7], { tone: 0.3, r: [4, 0, 0] }); M.b('head', [0, 24.6, -24.2], [3, 1.6, 1.6], 'void', { tone: 1.5 });
M.b('head', [0, 27, -15], [5, 1.6, 8], 'horny', { r: [-6, 0, 0], tone: 1, fx: FX.dents(2) }); M.b('head', [0, 25.8, -20], [2.6, 1.4, 5], 'horny', { r: [10, 0, 0], tone: 1 });
m('head', [2.8, 25.2, -18.4], [1.4, 1.4, 2], { r: [0, 0, 0], fx: F => { for (let i = 0; i < F.w * F.h; i++) F.glow[i] = F.f === 'down' || F.f === 'up' ? null : i % F.w === 1 ? GLOW.amberL : GLOW.amber; } }, 'void');
m('head', [2.8, 27.8, -12.6], [1.5, 1.5, 7], { r: [-22, -10, 0], tone: 1.4 }, 'horny');                        // swept-back spines for ears
for (const [x, z] of [[1.6, -23.6], [1.6, -21.4], [1.6, -19.4]]) m('head', [x, 21.2, z], [0.6, z < -23 ? 2 : 1.2, 0.8], { tone: 1 }, 'tusk');
s('jaw', [0, 20.6, -19.6], [3.6, 1.6, 9], { tone: 0.4, r: [-2, 0, 0] }); M.b('jaw', [0, 21.4, -19.6], [2.6, 0.6, 7.4], 'flesh'); m('jaw', [1.3, 22.2, -23.2], [0.6, 2, 0.8], { tone: 1 }, 'tusk'); m('jaw', [1.4, 21.8, -20.6], [0.5, 1, 0.8], {}, 'tusk');
// spines down the back
for (let i = 0; i < 7; i++) M.b(i < 4 ? 'chest' : i < 6 ? 'body' : 'rump', [0, 24.4 - i * 0.1, -8 + i * 2.8], [1, 3.4 - Math.abs(i - 2) * 0.35, 1.5], 'horny', { r: [-32, 0, 0], tone: 1.2 });
// legs
const leg = (u, l, f, a, k, z, w) => { M.mm(u, a, k, [w, w * 1.5], 'sand', { q: 1, tone: -0.1 }); M.mm(l, [k[0], k[1] + 0.6, k[2]], z, [w * 0.66, w * 0.76], 'sand', { q: 0.6, tone: -0.6 }); m(f, [z[0], 1.1, z[2] - 1.2], [3, 2.2, 4.6], { tone: -1.2 }); for (const i of [-1, 0, 1]) m(f, [z[0] + i, 0.7, z[2] - 4], [0.7, 1.2, 1.6], { tone: -0.6 }, 'horny'); };
leg('arm_#', 'fore_#', 'hand_#', [3.8, 18.4, -6], [3.8, 9.5, -3.5], [3.8, 2, -6], 3.6); leg('thigh_#', 'shin_#', 'foot_#', [3.6, 18.4, 10], [3.8, 10, 7.5], [3.8, 2, 13], 4.2);
M.limb('tail1', [0, 20.6, 13], [0, 19.4, 21.4], [2.6, 2.6], 'sand', { tone: -0.6 }); M.limb('tail2', [0, 19.4, 21], [0, 20.6, 29], [1.6, 1.6], 'sand', { tone: -1.2 }); M.b('tail2', [0, 21, 30], [1, 1, 3.4], 'horny', { r: [-12, 0, 0], tone: 1.4 });
// the pack's iron: a spiked collar
M.limb('neck', [0, 21, -9.6], [0, 22, -11.2], [7.4, 9], 'steel', { tone: -0.6, fx: FX.rivets(4, 1) }); m('neck', [4.6, 21.6, -10.4], [2.4, 1, 1], { tone: 1 }, 'steel'); M.b('neck', [0, 16.4, -13.4], [1, 2.4, 1], 'steel', { r: [40, 0, 0], tone: 1 });
M.finish({});
module.exports = M;
