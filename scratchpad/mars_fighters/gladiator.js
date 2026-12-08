// GLADIATOR ARMOUR (worn): 2 units = 1 player pixel, standing on y 0, front -Z, right hand -X. One bone per limb at the vanilla pivot (gear.js cuts it up).
'use strict';
const { Beast, FX, GLOW } = require('./mats.js');
const A = FX.all, M = new Beast('gladiator'); M.k = 0.9375 / 32; M.TW = 512; M.D = 1.5;
M.bone('root', null, [0, 0, 0]);
for (const [n, p] of [['head', [0, 48, 0]], ['body', [0, 48, 0]], ['right_arm', [-10, 44, 0]], ['left_arm', [10, 44, 0]], ['right_leg', [-3.8, 24, 0]], ['left_leg', [3.8, 24, 0]], ['right_boot', [-3.8, 24, 0]], ['left_boot', [3.8, 24, 0]]]) M.bone(n, 'root', p);
const both = (n, c, s, mat, o = {}) => { for (const [k, d] of [['right', -1], ['left', 1]]) M.b(k + '_' + n, [c[0] * d, c[1], c[2]], s, mat, o.r ? { ...o, r: [o.r[0], o.r[1] * d, o.r[2] * d] } : o); };
const rim = A(FX.dents(2), FX.trim(1.5, 'bronze'));
// ---- helmet: a dome with a wide brim, a barred faceplate with burning eyes, a horsehair crest
const h = (c, s, mat, o) => M.b('head', c, s, mat, o);
h([0, 56.4, 0], [18, 17.5, 18], 'crim', { fx: A(FX.dents(3), FX.bandB(2)) });
h([0, 65.6, 0], [13, 2, 14], 'crim', { tone: 0.3 });
h([0, 59.6, 0], [22.5, 2, 23.5], 'bronze', { fx: FX.rivets(6, 1) }); h([0, 59.4, -11.4], [17, 1.6, 4.5], 'bronze', { r: [16, 0, 0], tone: 0.4 });
h([0, 53, -9.4], [13, 11.5, 2], 'bronze', { tone: -0.3, fx: FX.on('north', F => { const c = (F.w - 1) / 2; for (let y = 0; y < F.h; y++) for (let x = 0; x < F.w; x++) { const d = Math.abs(x - c); if (y > 1 && y < 6 && d > 1.4 && d < 8) { F.set(x, y, 0.6, 'void'); if (y > 2 && y < 5 && d > 2.4 && d < 7) F.glow[y * F.w + x] = d > 3.4 && d < 6 ? GLOW.amberL : GLOW.amber; } else if (y > 7 && y < F.h - 2 && d < 7) F.set(x, y, Math.round(d) % 3 === 0 ? 0.6 : 5.6, Math.round(d) % 3 === 0 ? 'void' : 'bronze'); } }) });
h([0, 54, -10.6], [2, 10, 1.5], 'bronze', { tone: 1 }); for (const d of [-1, 1]) { h([d * 7.6, 51.4, -8.4], [4, 9, 4], 'crim', { r: [0, d * -18, d * 6], tone: 0.2, fx: FX.trim(1) }); h([d * 9.8, 62.4, -2], [2, 5, 5], 'bronze', { r: [0, 0, d * -12], fx: FX.rivets(2, 1) }); }
h([0, 67, 1], [2.5, 3, 19], 'bronze', { tone: -0.3 });
h([0, 72, 0], [2, 8, 22], 'cloth', { tone: 0.8, fx: FX.on('east west', F => { for (let y = 0; y < F.h; y++) for (let x = 0; x < F.w; x++) F.add(x, y, (x % 3 === 0 ? -1.2 : x % 3 === 1 ? 0.8 : 0) + (y < 2 ? 1.2 : 0)); }) });
h([0, 69.6, -12], [2, 7, 5], 'cloth', { r: [28, 0, 0], tone: 1.2, fx: FX.fibres(3, 1) }); h([0, 65.4, 11.6], [2, 12, 6], 'cloth', { r: [16, 0, 0], tone: 0.4, fx: FX.fibres(3, 1) }); h([0, 57, 13], [1.8, 11, 4], 'cloth', { r: [6, 0, 0], fx: FX.fibres(3, 1) });
// ---- cuirass: hammered muscles, a crystal in the chest, a gorget, straps, a belt with Ares's sign
const c = (p, s, mat, o) => M.b('body', p, s, mat, o);
c([0, 37.6, 0], [17.5, 22.5, 10.5], 'crim', { fx: A(FX.dents(3), FX.on('south', FX.muscle(1, 1.4)), FX.bandB(2)) });
for (const d of [-1, 1]) { c([d * 4.2, 42.6, -5.2], [7.6, 7, 2.5], 'crim', { tone: 0.7, r: [-6, d * 8, 0], fx: FX.trim(1) }); for (const y of [36.4, 32.6, 29]) c([d * 2.7, y, -5.2], [4.8, 3, 1.6], 'crim', { tone: 0.5 - (36 - y) * 0.05 }); c([d * 7.4, 33, -4.6], [2.4, 10, 2], 'bronze', { tone: -0.4, r: [0, 0, d * -10] }); c([d * 4.6, 42, 5.2], [7, 9, 2], 'crim', { tone: 0.3, r: [0, 0, d * 8] }); }
c([0, 42.4, -6.8], [3.2, 3.2, 1.5], 'crystal', { r: [0, 0, 45], fx: FX.glowAll((x, y, F) => x === 0 || y === 0 || x === F.w - 1 || y === F.h - 1 ? GLOW.red : GLOW.hot) }); c([0, 42.4, -6.2], [5, 5, 1.2], 'bronze', { r: [0, 0, 45], tone: 0.5 });
c([0, 47.6, 0], [13, 3, 12], 'bronze', { fx: FX.rivets(5, 1) });
c([0, 25.4, 0], [18.5, 3.5, 11.5], 'leather', { fx: A(FX.rivets(7, 1), FX.bandT(1)) }); c([0, 25.4, -6.2], [6, 5.5, 1.5], 'bronze', { tone: 0.6, fx: FX.on('north', FX.map(['.kkk..', 'k...k.', 'k...k.', '.kkk..', '..k...'].map(r => r), { k: [1, 'bronze'] }, null, 1)) });
c([0, 36, 5.9], [2.4, 15, 1.4], 'bronze', { tone: -0.2, fx: FX.rivets(2, 1) });
// ---- arms: a banded sleeve on the right, a great layered pauldron with crystals on the left
const r = (p, s, mat, o) => M.b('right_arm', p, s, mat, o), l = (p, s, mat, o) => M.b('left_arm', p, s, mat, o);
r([-12, 46.2, 0], [11, 5, 11], 'crim', { tone: 0.2, r: [0, 0, 8], fx: rim }); for (let i = 0; i < 5; i++) r([-12, 42 - i * 3, 0], [10, 2.6, 10], i % 2 ? 'bronze' : 'crim', { tone: i % 2 ? -0.4 : -0.2, fx: FX.rivets(3, 0) });
r([-12, 36.6, 0], [8.8, 14, 8.8], 'leather', { tone: -0.8 }); r([-12, 27.4, 0], [9.6, 4.5, 9.6], 'bronze', { fx: FX.rivets(3, 1) });
l([13, 47.6, 0], [13.5, 5.5, 14], 'crim', { r: [0, 0, -14], tone: 0.4, fx: rim }); l([14.2, 43.6, 0], [11.5, 4.5, 12.5], 'crim', { r: [0, 0, -9], fx: rim }); l([13.8, 39.8, 0], [10.5, 4, 11], 'crim', { r: [0, 0, -5], tone: -0.3, fx: rim });
l([10.6, 52, 0], [1.6, 8, 12], 'bronze', { r: [0, 0, -14], fx: FX.rivets(3, 1) }); // a blade guard by the neck
for (const [z, y, s] of [[-3, 52, 5], [1, 53.4, 7], [4.4, 51.6, 4]]) l([15.4, y, z], [2, s, 2], 'crystal', { r: [z * 4, 0, -26], fx: A(FX.facets(), F => { if (F.f === 'up') FX.glowAll(GLOW.hot)(F); else for (let x = 0; x < F.w; x++) F.glow[x] = GLOW.red; }) });
l([12, 34, 0], [8.8, 9, 8.8], 'leather', { tone: -0.6, fx: FX.wrap(3) }); l([12, 28.4, 0], [9.8, 7.5, 9.8], 'crim', { fx: A(FX.trim(1), FX.rivets(2, 2)) });
// ---- legs: leather strips with bronze tips over a plated thigh
both('leg', [3.95, 18.4, 0], [8.9, 12, 9.3], 'leather', { tone: -0.7, fx: FX.weave() }); both('leg', [4.6, 16.2, -0.4], [8.6, 5, 9.8], 'crim', { tone: -0.2, fx: FX.trim(1) });
for (let i = 0; i < 2; i++) for (const z of [-1, 1]) { both('leg', [2.4 + i * 3.9, 20, z * 5.2], [3.4, 8.4, 1], 'leather', { tone: 0.5, r: [z * -7, 0, 0], fx: FX.rivets(2, 1) }); both('leg', [2.4 + i * 3.9, 15.4, z * 5.85], [3.4, 2, 1.2], 'bronze', { r: [z * -7, 0, 0], tone: 0.4 }); }
for (const z of [-3, 0.6, 4]) { both('leg', [8.8, 20, z], [1, 8.4, 3.2], 'leather', { tone: 0.4, r: [0, 0, 7] }); both('leg', [9.35, 15.4, z], [1.2, 2, 3.2], 'bronze', { tone: 0.4, r: [0, 0, 7] }); }
// ---- greaves
both('boot', [3.95, 5.4, 0], [9.3, 10.8, 9.5], 'leather', { tone: -0.3, fx: A(FX.wrap(4), FX.bandB(1, 'void')) }); both('boot', [3.95, 7, -4.2], [8, 11, 2.4], 'crim', { r: [-4, 0, 0], tone: 0.3, fx: A(FX.trim(1), FX.muscle(1, 1)) });
both('boot', [3.95, 12.8, -4.6], [6.5, 5, 3.5], 'bronze', { tone: 0.3, fx: FX.rivets(2, 1) }); both('boot', [3.95, 13, -6.8], [2, 2, 1.4], 'crystal', { r: [0, 0, 45], fx: FX.glowAll(GLOW.red) }); both('boot', [3.95, 1.6, -5], [8.4, 3, 3.5], 'bronze', { tone: -0.2, fx: FX.rivets(3, 0) });
M.finish({}); module.exports = M;
