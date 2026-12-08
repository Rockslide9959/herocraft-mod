// WAR CHARIOT (match 7): an open platform on two bladed wheels and a steering roller, a horned prow, a furnace behind and the sign of Ares on a pole. 12 units = 1 block; front -Z.
'use strict';
const { Beast, FX, GLOW } = require('./mats.js');
const A = FX.all, M = new Beast('war_chariot'); M.k = 1 / 12; M.TW = 512;
M.bone('root', null, [0, 0, 0]); M.bone('hull', 'root', [0, 12, 0]); M.bone('wheel_r', 'root', [-17, 12, 7]); M.bone('wheel_l', 'root', [17, 12, 7]); M.bone('fork', 'root', [0, 14, -21]); M.bone('roller', 'fork', [0, 6, -21]); M.bone('flag', 'hull', [0, 62, 17]);
const b = (c, s, mat, o) => M.b('hull', c, s, mat, o), m = (c, s, mat, o) => M.m('hull', c, s, mat, o), plate = A(FX.dents(4), FX.trim(2, 'bronze'));
b([0, 13, 2], [25, 3, 36], 'steel', { tone: -0.6, fx: FX.on('up', F => { for (let y = 0; y < F.h; y++) for (let x = 0; x < F.w; x++) F.add(x, y, (x + y) % 8 === 0 || (x - y + 800) % 8 === 0 ? 1.4 : 0); }) }); b([0, 10.4, 4], [17, 4, 30], 'steel', { tone: -1.6 });
b([0, 12, 7], [34, 3, 3], 'bronze', { tone: -0.4 });
// prow: three plates folded to a beak, two great horns, a furnace-eyed skull
b([0, 23, -17], [22, 21, 3], 'crim', { r: [-14, 0, 0], fx: plate }); m([11.6, 22, -13], [3, 19, 11], 'crim', { r: [-10, 24, 0], tone: -0.2, fx: plate }); b([0, 34.4, -15], [24, 2.5, 4], 'bronze', { r: [-14, 0, 0], tone: 0.4, fx: FX.rivets(6, 0) });
b([0, 22, -20.4], [10, 10, 4], 'bronze', { r: [-10, 0, 0], fx: FX.rivets(3, 1) }); b([0, 16.4, -20.8], [7, 4, 4], 'tusk', { r: [-6, 0, 0], fx: FX.on('north', F => { for (let x = 0; x < F.w; x += 3) for (let y = 1; y < F.h; y++) F.add(x, y, -3); }) });
m([2.6, 23, -22.6], [2.6, 2.4, 1], 'void', { r: [-10, 0, -14], fx: FX.glowAll(GLOW.amber) });
m([8.4, 21, -24], [4, 4, 10], 'tusk', { r: [-6, -22, 0], tone: -0.4 }); m([10.6, 22.4, -32], [3, 3, 9], 'tusk', { r: [-16, -4, 0], tone: 0.4 }); m([10.2, 25, -38.4], [1.8, 1.8, 6], 'steel', { r: [-30, 10, 0], tone: 1.4 });
// side rails with shields hung on them, spears racked behind
m([12.4, 20, 4], [2, 12, 22], 'crim', { tone: -0.5, fx: plate }); m([12.4, 27, 4], [3, 2, 24], 'bronze', { tone: 0.2 }); m([14.2, 20.4, 0], [1.5, 9, 9], 'bronze', { tone: 0.4, r: [45, 0, 0], fx: A(FX.dents(2), FX.trim(1, 'steel')) }); m([15.2, 20.4, 0], [1.5, 3.4, 3.4], 'crystal', { r: [45, 0, 0], fx: FX.glowAll(GLOW.red) });
m([10, 33, 18], [1.2, 34, 1.2], 'leather', { r: [-8, 0, -4] }); m([8.7, 52.4, 20.9], [1, 8, 3], 'steel', { r: [-8, 0, -4], tone: 1 });
// furnace and pipes
b([0, 20, 20], [17, 13, 8], 'steel', { tone: -0.8, fx: A(FX.rivets(5, 1), FX.on('south', F => { for (let y = 4; y < F.h - 4; y++) for (let x = 5; x < F.w - 5; x++) F.glow[y * F.w + x] = y % 4 < 2 ? (Math.abs(x - F.w / 2) < 6 ? GLOW.hot : GLOW.red) : null; })) }); b([0, 27.4, 20], [19, 2.5, 10], 'bronze', { fx: FX.rivets(5, 0) });
m([6.4, 30, 25], [3.4, 13, 3.4], 'steel', { r: [18, 0, 0], tone: -0.4 }); m([6.4, 36.6, 27.2], [4.4, 3, 4.4], 'bronze', { r: [18, 0, 0] }); m([6.4, 38.2, 27.8], [2.4, 1, 2.4], 'void', { r: [18, 0, 0], fx: FX.glowAll(GLOW.red) });
// the pole, and the sign of Ares
b([0, 42, 17], [2, 44, 2], 'leather', { tone: -0.4, fx: FX.fibres(3, 0.7) }); b([0, 63.4, 17], [17, 2, 2], 'bronze'); b([0, 67, 17], [3, 6, 2], 'steel', { tone: 1 });
M.b('flag', [0, 52, 17.2], [15, 20, 0.6], 'cloth', { tone: 0.2, fx: A(FX.weave(), F => { if (!'north south'.includes(F.f)) return; const cx = F.w / 2 - 2, cy = F.h / 2 + 3; for (let y = 0; y < F.h; y++) for (let x = 0; x < F.w; x++) { const X = x, d = Math.hypot(X + 0.5 - cx, y + 0.5 - cy), u = X - cx, v = cy - y; if (d > 5 && d < 7.6 || Math.abs(u - v) < 1.6 && u > 4.6 && u < 11 || (Math.abs(u - 11) < 1.3 && v > 4 && v < 12) || (Math.abs(v - 11) < 1.3 && u > 4 && u < 12)) F.set(x, y, 7, 'bronze'); if (y > F.h - 5 && (x + y) % 5 < F.h - y - 5 + 4 === false) F.add(x, y, -1.4); } }) });
// the steering wheel-post and grip
b([0, 27, -10], [1.6, 16, 1.6], 'steel', { r: [-12, 0, 0] }); b([0, 35, -8.6], [11, 1.8, 1.8], 'leather', { fx: FX.wrap(2) });
// wheels: sixteen-sided rims, spokes, a scythe on the hub
for (const [n, s] of [['wheel_r', -1], ['wheel_l', 1]]) { for (let i = 0; i < 12; i++) { const a = i * 30 * Math.PI / 180; M.b(n, [s * 17, 12 + 10.6 * Math.cos(a), 7 + 10.6 * Math.sin(a)], [5, 2.8, 6.4], i % 2 ? 'steel' : 'crim', { r: [-i * 30, 0, 0], tone: i % 2 ? -0.4 : -0.2 }); M.b(n, [s * 17, 12 + 12.6 * Math.cos(a + 0.26), 7 + 12.6 * Math.sin(a + 0.26)], [3, 1.8, 1.8], 'steel', { r: [-i * 30 - 15, 0, 0], tone: 0.8 }); }
	for (let i = 0; i < 3; i++) M.b(n, [s * 17, 12, 7], [2, 21, 2.6], 'bronze', { r: [i * 60, 0, 0], tone: -0.2 }); M.b(n, [s * 18.5, 12, 7], [6, 6, 6], 'bronze', { fx: FX.rivets(2, 1) }); M.b(n, [s * 24, 12, 7], [7, 2.4, 2.4], 'steel'); M.b(n, [s * 27, 14.6, 7], [1.4, 8, 3], 'steel', { r: [0, 0, s * -20], tone: 1.2 }); M.b(n, [s * 27, 9.4, 7], [1.4, 8, 3], 'steel', { r: [0, 0, s * 20], tone: 1.2 }); }
M.b('fork', [-5.4, 9.6, -21], [2, 10, 3], 'bronze'); M.b('fork', [5.4, 9.6, -21], [2, 10, 3], 'bronze'); M.b('fork', [0, 14, -20], [13, 2.4, 4], 'bronze');
for (let i = 0; i < 4; i++) M.b('roller', [0, 6, -21], [8.4, 11.6, 4.8], 'steel', { r: [i * 45, 0, 0], tone: -0.5, fx: FX.rivets(2, 1) });
M.finish({}); module.exports = M;
