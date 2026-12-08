// CRYSTAL CRAWLER (match 3): a low six-legged thing under a shell that Ares crystal has grown through (20 units = 1 block, about 2 wide). The shell turns blows; the belly
// and the face don't.
'use strict';
const { Beast, FX, GLOW } = require('./mats.js');
const A = FX.all, M = new Beast('crystal_crawler'); M.k = 1 / 20; M.TW = 512;
const B = (n, p, v) => M.bone(n, p, v);
B('root', null, [0, 0, 0]); B('body', 'root', [0, 10, 2]); B('shell', 'body', [0, 13, 4]); B('head', 'body', [0, 10, -8]);
for (const n of ['r', 'l']) { const s = n === 'r' ? -1 : 1; B(`claw_${n}`, 'head', [s * 5, 9, -10]); B(`pinch_${n}`, `claw_${n}`, [s * 9, 8, -17]); B(`mand_${n}`, 'head', [s * 2, 7.5, -13]); for (const i of [1, 2, 3]) { const z = [-5, 3, 11][i - 1]; B(`hip${i}_${n}`, 'body', [s * 8, 10, z]); B(`leg${i}_${n}`, `hip${i}_${n}`, [s * 16, 15, z + (i - 2) * 2]); B(`toe${i}_${n}`, `leg${i}_${n}`, [s * 21, 1, z + (i - 2) * 5]); } }
const k = (b, c, z, o, mat = 'horny') => M.b(b, c, z, mat, o), m = (b, c, z, o, mat = 'horny') => M.m(b, c, z, mat, o);
k('body', [0, 9.5, 3], [16, 7, 22], { tone: -0.8 }); k('body', [0, 6, 2], [12, 3, 18], { tone: 0.6, pleat: 5 }, 'belly');
const plate = A(FX.dents(4), F => { if (F.f !== 'up' && F.f !== 'down') for (let x = 0; x < F.w; x++) F.add(x, F.h - 2, 1.4); });
k('shell', [0, 14.4, -3.4], [19, 6, 9], { r: [-12, 0, 0], tone: 0.3, fx: plate }, 'crim'); k('shell', [0, 16, 4], [22, 7, 10], { tone: 0, fx: plate }, 'crim'); k('shell', [0, 14.6, 11.6], [19, 7, 9], { r: [16, 0, 0], tone: -0.3, fx: plate }, 'crim'); k('shell', [0, 11.6, 17.4], [13, 6, 6], { r: [34, 0, 0], tone: -0.5, fx: plate }, 'crim');
m('shell', [10.6, 12.4, 3], [6, 5, 20], { r: [0, 0, -34], tone: -0.6, fx: plate }, 'crim');
// crystals
const cr = (x, y, z, w, l, rx, rz) => M.b('shell', [x, y, z], [w, l, w], 'crystal', { r: [rx, 25, rz], fx: A(FX.facets(), F => { if (F.f !== 'down') for (let i = 0; i < F.w * F.h; i++) if (F.v[i] > 5.6) F.glow[i] = F.v[i] > 7 ? GLOW.hot : GLOW.red; }) });
for (const q of [[0, 24, 3, 5, 14, -8, 4], [-5, 22, -1, 4, 11, 14, 22], [5.6, 22, 0, 3.5, 10, 10, -26], [4, 21.6, 8, 4, 10, -26, -14], [-4.6, 21, 9, 3.5, 9, -30, 18], [0, 19, 14, 3, 8, -46, 4], [-9.6, 18, 4, 3, 8, 0, 48], [9.8, 18, 5, 3, 7, -4, -50], [0, 19.4, -5.4, 3, 6, 34, -6]]) cr(...q);
// head: low, four eyes, mandibles
k('head', [0, 9.6, -11], [10, 6, 7], { tone: -0.2 }); k('head', [0, 12.6, -10.6], [11, 2.6, 8], { r: [10, 0, 0], tone: 0.3, fx: plate }, 'crim');
for (const [x, y, w] of [[1.4, 10.4, 1.5], [3.8, 9.8, 1]]) m('head', [x, y, -14.7], [w, w, 0.8], { fx: FX.glowAll(GLOW.amber) }, 'void');
m('mand_#', [2, 6.6, -15.6], [1.6, 1.6, 5], { r: [10, -14, 0], tone: 1 }, 'tusk'); m('mand_#', [0.9, 6.2, -18], [1, 1, 2.6], { r: [10, 30, 0], tone: 1.4 }, 'tusk');
m('claw_#', [7.4, 8.6, -13.6], [3.4, 3.4, 9], { r: [4, -30, 0], tone: -0.2 }); m('claw_#', [9.6, 8, -20], [5, 5, 7.5], { r: [6, 10, 0], fx: plate }, 'crim'); m('claw_#', [7.6, 8, -26], [2, 3.4, 7], { r: [6, 14, 0], tone: 1 }, 'tusk'); m('pinch_#', [11.8, 8, -25.4], [1.6, 2.8, 7.5], { r: [6, -2, 0], tone: 1 }, 'tusk');
// legs
for (const i of [1, 2, 3]) { const z = [-5, 3, 11][i - 1], zk = z + (i - 2) * 2, zt = z + (i - 2) * 5; M.mm(`hip${i}_#`, [8, 10, z], [16, 15, zk], [3.6, 3.6], 'horny', { q: 1, tone: -0.2 }); M.mm(`leg${i}_#`, [16, 16, zk], [20.6, 3.4, zt], [2.8, 3], 'horny', { q: 0.8, tone: 0.2 }); M.mm(`toe${i}_#`, [20.4, 4, zt], [21.4, 0, zt], [1.5, 1.5], 'tusk', { q: 0.4, tone: 0 }); m(`hip${i}_#`, [15.6, 16.2, zk], [3, 2, 4], { r: [0, 0, -14], tone: 0.2 }, 'crim'); }
M.finish({});
module.exports = M;
