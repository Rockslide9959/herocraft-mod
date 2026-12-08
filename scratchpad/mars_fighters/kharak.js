// KHARAK THE UNBROKEN: four arms, about 5 blocks tall (12 units = 1 block). Once a prisoner here himself: the shackles are still on his wrists, the
// chains snapped. Bones under `helm`, `cuirass` and `pauld_*` are the armour he rips off; what is underneath is scars and old crystal burns.
'use strict';
const { Beast, FX, GLOW } = require('./mats.js'), W = require('./weapons.js');
const A = FX.all, M = new Beast('kharak'); M.k = 1 / 12; M.TW = 512;
const B = (n, p, v) => M.bone(n, p, v);
B('root', null, [0, 0, 0]); B('hips', 'root', [0, 26, 1]); B('torso', 'hips', [0, 29, 1]); B('chest', 'torso', [0, 37, 1]); B('cuirass', 'chest', [0, 37, 1]); B('gut', 'torso', [0, 30, 1]);
B('head', 'chest', [0, 50, -3]); B('jaw', 'head', [0, 51, -4]); B('helm', 'head', [0, 54, -5]);
B('cloth_f', 'hips', [0, 25, -5]); B('cloth_b', 'hips', [0, 25, 6]); B('mantle', 'chest', [0, 49, 5]);
for (const n of ['r', 'l']) {
	const s = n === 'r' ? -1 : 1;
	B(`arm_${n}`, 'chest', [s * 14.5, 47, 1]); B(`pauld_${n}`, `arm_${n}`, [s * 16, 49, 1]); B(`fore_${n}`, `arm_${n}`, [s * 19.5, 35.5, 1]); B(`hand_${n}`, `fore_${n}`, [s * 21, 23.5, -1]); B(`chain_${n}`, `fore_${n}`, [s * 21.5, 25.5, 1]);
	B(`arm2_${n}`, 'torso', [s * 10.5, 38, -1]); B(`fore2_${n}`, `arm2_${n}`, [s * 14, 28.5, -2]); B(`hand2_${n}`, `fore2_${n}`, [s * 14.5, 19.5, -5]);
	B(`thigh_${n}`, 'hips', [s * 5.5, 25, 1]); B(`shin_${n}`, `thigh_${n}`, [s * 7, 14, -1]); B(`foot_${n}`, `shin_${n}`, [s * 7.5, 3, 1]);
}
B('hammer', 'hand_r', [-21, 20.5, -2]); B('spear', 'hand_l', [21, 20.5, -2]); B('sword', 'hand2_r', [-14.5, 17, -6]); B('shield', 'hand2_l', [14.5, 17, -6]);
const skin = (b, c, s, o) => M.b(b, c, s, 'mskin', o), both = (b, c, s, m, o) => M.m(b, c, s, m, o);
const burn = F => { if (F.w < 10 || F.h < 8) return; const R = F.rnd; let x = F.w * 0.3 + R() * F.w * 0.4, y = 0; while (y < F.h) { if (F.in(Math.round(x), y)) { F.glow[y * F.w + Math.round(x)] = R() < 0.4 ? GLOW.hot : GLOW.red; F.add(x + 1, y, -2); F.add(x - 1, y, -2); } x += (R() - 0.5) * 2.6; y++; if (R() < 0.1) y += 2; } };
const paint = (x, y, F, v = 6) => { if (F.in(Math.round(x), Math.round(y)) && F.rnd() < 0.86) F.set(x, y, v + F.n[1], 'tusk'); };
const stripes = (n, gap, len, sl) => F => { for (let i = 0; i < n; i++) for (let j = 0; j < len * F.w; j++) for (const k of [0, 1]) paint(j + (F.w - len * F.w) / 2, 3 + i * gap + k + j * sl, F); };
// ---------------------------------------------------------------- trunk
skin('hips', [0, 25.5, 1], [15, 7, 10], { tone: -0.6 });
skin('gut', [0, 31, 0.6], [15, 7, 10.5], { fx: FX.on('north', F => { const c = F.w / 2; for (let y = 0; y < F.h; y++) { F.add(c, y, -1.3); F.add(c + 1, y, 0.7); } for (const y of [4, 9]) for (let x = c - 9; x < c + 10; x++) { F.add(x, y + Math.abs(x - c) * 0.15, -1.2); F.add(x, y + 1 + Math.abs(x - c) * 0.15, 0.8); } }) });
skin('gut', [0, 31, 1.4], [17.5, 6, 8.5], { tone: -0.4, fx: FX.muscle(3) });
skin('torso', [0, 36, 1], [19, 8, 11], { tone: -0.1, fx: A(FX.on('north', F => { const c = F.w / 2; for (let y = 0; y < F.h; y++) { F.add(c, y, -1.2); F.add(c + 1, y, 0.6); } for (const y of [5, 11]) for (let x = c - 8; x < c + 9; x++) { F.add(x, y, -1.1); F.add(x, y + 1, 0.7); } }), FX.scars(1)) });
skin('chest', [0, 42.5, 1.4], [25, 12, 12], { fx: A(FX.on('south', A(FX.scars(6, 13), F => { const c = F.w / 2; for (let y = 0; y < F.h; y++) { F.add(c, y, -1.6); F.add(c - 1, y, 0.6); F.add(c + 2, y, 0.6); } })), FX.on('east west', FX.muscle(2))) });
both('chest', [6, 44, -4.4], [11.5, 8, 5], 'mskin', { r: [8, -8, -3], tone: 0.4, fx: A(FX.on('north', A(FX.scars(2, 8), F => { for (let x = 0; x < F.w; x++) F.add(x, F.h - 2, -1.2); })), FX.on('north', F => { if (F.c.from[0] > 0) burn(F); else stripes(3, 4, 0.7, 0.12)(F); })) });   // pecs
both('chest', [7, 50, 1.6], [13, 4.5, 9], 'mskin', { r: [0, 0, 17], tone: 0.2 });                                           // traps
skin('chest', [0, 50.5, 0.4], [10, 6, 9], { tone: -0.2, r: [14, 0, 0] });
skin('chest', [0, 44, 7.4], [17, 12, 4], { tone: -0.3, fx: A(FX.scars(4, 12), FX.on('south', burn)) });
// ---------------------------------------------------------------- head: low between the shoulders, heavy jaw, tusks
skin('head', [0, 54.5, -5.4], [9.5, 9, 10], { tone: 0.1, fx: F => { if (F.f === 'north') for (const x of [4, 5, 13, 14]) for (let y = 4; y < F.h; y++) paint(x, y, F); if (F.f === 'up') for (let y = 0; y < F.h; y++) for (const x of [8, 9, 10]) paint(x, y, F); } });
skin('head', [0, 57.6, -9.2], [10, 2.6, 4], { tone: 0.5, r: [12, 0, 0], fx: FX.on('north', FX.scars(1, 4)) });           // brow
both('head', [2.5, 55.6, -10.5], [2.6, 1, 0.6], 'void', { r: [0, 0, 10], fx: FX.on('north', F => { for (let i = 0; i < F.w * F.h; i++) F.glow[i] = (i % F.w) % 5 === 2 ? GLOW.amberL : GLOW.amber; }) });
skin('head', [0, 54, -10.8], [2.4, 2.6, 1.6], { tone: 0.2, r: [-10, 0, 0], fx: FX.on('north', F => { F.set(1, F.h - 1, 0); F.set(F.w - 2, F.h - 1, 0); }) });
both('head', [3.9, 53.4, -8.8], [2.4, 3.4, 4], 'mskin', { r: [0, -10, 6], tone: 0.3 });                                   // cheekbones
M.b('head', [0, 51.6, -10], [7.4, 1, 1.8], 'void');
both('head', [5.1, 55.6, -3.4], [1, 3.4, 2.6], 'mskin', { r: [0, 16, 8], tone: 0.2 });                                     // ears
both('head', [4.4, 59.2, -4.4], [2.4, 3, 2.4], 'horny', { r: [-10, 0, -16] });                                             // sawn-off horns
both('head', [4.9, 60.8, -4.2], [2, 0.6, 2], 'tusk', { r: [-10, 0, -16], tone: -1 });
skin('jaw', [0, 49.8, -8.2], [9, 3.4, 7], { tone: 0.1, fx: FX.on('north', F => { for (let x = 2; x < F.w - 2; x++) F.add(x, 0, -2); }) });
skin('jaw', [0, 48.8, -10.6], [5.4, 2.6, 2.4], { tone: 0.5 });
for (const x of [-1.8, -0.6, 0.6, 1.8]) M.b('jaw', [x, 51.7, -11.1], [0.8, 1, 0.6], 'tusk', { tone: -0.6 });
both('jaw', [3.5, 53, -11.6], [1.4, 4, 1.4], 'tusk', { r: [-10, 0, 8] }); both('jaw', [3.1, 55.4, -11.9], [0.9, 2, 0.9], 'tusk', { r: [4, 0, -10], tone: 1 });
M.b('jaw', [-3.6, 52.2, -11.6], [1.8, 0.8, 1.8], 'bronze', { r: [-10, 0, -8], tone: 1 });                                   // one ring on the right tusk
// ---------------------------------------------------------------- arms
const arm = (u, f, h, p, e, w, k, t) => { // shoulder, elbow, wrist
	M.mm(u, p, e, [k * 8.4, k * 8], 'mskin', { q: 2, tone: t, fx: A(FX.muscle(1), FX.scars(1, 8)) });
	both(u, [p[0] + 0.8 * k, p[1] - 4.6 * k, p[2] - 2.2 * k], [k * 6.4, k * 7, k * 5], 'mskin', { tone: t + 0.4, r: [4, 0, 14] });
	M.mm(f, [e[0], e[1] + 0.8, e[2]], w, [k * 7.2, k * 7], 'mskin', { q: 2, tone: t + 0.1, fx: FX.muscle(2, 0.8) });
	both(f, [e[0] + 0.7 * k, e[1] - 3 * k, e[2]], [k * 7.4, k * 5, k * 7.6], 'mskin', { tone: t + 0.2 });
};
both('arm_#', [15.6, 46.4, 1], [10, 9, 10.5], 'mskin', { r: [0, 0, -12], tone: 0.3, fx: A(FX.on('east west north', stripes(2, 5, 1, 0)), FX.muscle(2), FX.scars(2, 8)) });    // delts
arm('arm_#', 'fore_#', 'hand_#', [16, 45, 1], [19.5, 35.5, 1], [21, 25, -0.6], 1, 0);
both('arm2_#', [11.6, 37, -1], [7.5, 7, 8], 'mskin', { r: [0, 0, -14], tone: 0 });
arm('arm2_#', 'fore2_#', 'hand2_#', [11.6, 36, -1], [14, 28.5, -2], [14.5, 21, -4.6], 0.8, -0.2);
const fist = (b, c, k) => { both(b, c, [5 * k, 5 * k, 6 * k], 'mskin', { tone: -0.1 }); for (const i of [0, 1, 2, 3]) both(b, [c[0] - 1.6 * k, c[1] - 1.2 * k, c[2] - 2.6 * k + i * 1.6 * k], [3.6 * k, 4.4 * k, 1.4 * k], 'mskin', { tone: 0.5 - i * 0.1, fx: F => { if (F.f !== 'down') for (let x = 0; x < F.w; x++) F.add(x, F.h >> 1, -1); } }); both(b, [c[0] - 2 * k, c[1] + 1 * k, c[2] - 3.4 * k], [3 * k, 2 * k, 2 * k], 'mskin', { tone: 0.4, r: [0, 20, 0] }); };
fist('hand_#', [21, 21, -1.6], 1.1); fist('hand2_#', [14.5, 17.6, -5.6], 0.9);
// shackles, and the chains he snapped
both('fore_#', [21, 27, -0.4], [8.6, 3.4, 8.4], 'steel', { r: [6, 0, 8], tone: -0.6, fx: A(FX.rivets(3, 1), FX.dents(2)) });
both('fore2_#', [14.5, 23, -4], [6.8, 3, 6.6], 'steel', { r: [20, 0, 4], tone: -0.8, fx: FX.rivets(3, 1) });
for (const [i, y] of [0, 1, 2, 3].entries()) both('chain_#', [25.6, 24.8 - i * 2.4, 1], i % 2 ? [1, 3, 2.4] : [2.4, 3, 1], 'steel', { tone: 0.2 - i * 0.1 });
both('chain_#', [25.6, 15.8, 1], [1.2, 1.6, 1.6], 'steel', { r: [20, 0, 24], tone: 0.8 });
both('fore_#', [25, 26.4, 0.8], [2, 2, 2.4], 'steel', { tone: 0.2 });
// ---------------------------------------------------------------- legs: wide stance, bent knees
M.mm('thigh_#', [5.8, 26, 1.6], [7, 14.4, -0.8], [9.6, 10], 'mskin', { q: 2.5, tone: -0.2, fx: FX.muscle(2) });
both('thigh_#', [7.6, 21.6, 0.2], [8, 9, 9.6], 'mskin', { r: [10, 0, 6], tone: 0 });
M.mm('shin_#', [7, 14.6, -0.6], [7.5, 3.6, 1.2], [7, 7.4], 'mskin', { q: 2, tone: -0.1 }); both('shin_#', [7.2, 10.6, 2.6], [6, 7, 5], 'mskin', { r: [-6, 0, 0], tone: -0.3 });
both('shin_#', [7.2, 9.4, -2.8], [7, 10, 3.4], 'bronze', { r: [-10, 0, 0], fx: A(FX.trim(1, 'bronze'), FX.on('north', FX.dents(4)), FX.on('north', F => { const c = F.w / 2; for (let y = 3; y < F.h - 3; y++) { F.add(c, y, 1.6); F.add(c + 1, y, -1.4); } })) });
both('shin_#', [7, 14.8, -4], [6.2, 4.6, 3.4], 'crim', { r: [6, 0, 0], fx: FX.trim(1) }); both('shin_#', [7.2, 5.6, 1], [8.2, 1.6, 8.4], 'leather', { tone: -0.4 }); both('shin_#', [7.2, 11.6, 1], [8, 1.6, 8.6], 'leather', { tone: -0.4 });
both('foot_#', [7.6, 2.2, -0.8], [8, 4.4, 11], 'leather', { tone: -0.2, fx: FX.on('east west', FX.wrap(4)) }); both('foot_#', [7.6, 1.6, -7], [8.6, 3.2, 4], 'bronze', { tone: -0.4, fx: FX.rivets(3, 1) }); both('foot_#', [7.6, 0.5, -0.8], [8.8, 1, 12.6], 'leather', { tone: -2 });
// ---------------------------------------------------------------- belt, cloth, trophies
M.b('hips', [0, 27.4, 1], [17.4, 3.4, 12.4], 'leather', { tone: -0.4, fx: FX.on('north south east west', F => { for (let x = 1; x < F.w; x += 6) { F.add(x, 3, 3); F.add(x + 1, 4, -1.5); } }) });
M.b('hips', [0, 27.2, -5.8], [8, 6.5, 2], 'bronze', { tone: 0.2, fx: FX.on('north', A(FX.trim(1), FX.map(['....kk....', '..kkggkk..', '.kggggggk.', '..kkggkk..', '....kk....'], { k: [1, 'bronze'], g: { g: GLOW.red } }, null, 4))) });
M.b('cloth_f', [0, 17.6, -5.6], [8, 15, 1], 'cloth', { fx: A(FX.weave(), FX.fibres(5, 0.8), FX.bandB(3), FX.on('north south', F => { for (let y = 5; y < F.h - 8; y += 9) for (let i = -3; i <= 3; i++) { F.set(F.w / 2 + i, y + Math.abs(i), 5.6, 'bronze'); } })) });
M.b('cloth_b', [0, 17, 6.8], [12, 16, 1], 'cloth', { tone: -0.5, fx: A(FX.weave(), FX.fibres(5, 0.9), FX.bandB(3)) });
for (const s of [-1, 1]) for (const i of [0, 1]) M.b('hips', [s * (6.4 + i * 2.6), 21.6, -5 + i * 4.6], [4.6, 9, 1.4], 'leather', { r: [-4, s * (-24 - i * 46), s * 5], tone: 0.2, fx: A(FX.bandB(2), F => { if (F.w > 6) for (let y = 3; y < F.h - 3; y += 4) { F.add(F.w / 2, y, 3); F.add(F.w / 2 + 1, y + 1, -2); } }) });
[[-8.6, 24, -3.4, 16], [9.4, 23.4, -1, -10], [8.4, 24, 5, 30]].forEach(([x, y, z, r]) => { M.b('hips', [x, y, z], [3.4, 3.4, 3.4], 'tusk', { r: [0, r, 0], tone: -0.8, fx: FX.on('north', FX.map(['kk.kk', 'kk.kk', '..k..', 'k.k.k'], { k: [0, 'tusk'] }, null, 2)) }); });   // old rivals
// fur mantle over the shoulders
M.b('mantle', [0, 49.4, 6.4], [24, 5, 5], 'fur', { r: [-16, 0, 0], fx: FX.fibres(3, 1.3) }); both('mantle', [10.5, 50.2, 4.4], [8, 4.6, 8], 'fur', { r: [0, 20, -14], fx: FX.fibres(3, 1.3), tone: 0.3 }); M.b('mantle', [0, 46, 9.4], [19, 6, 4], 'fur', { tone: -0.5, fx: FX.fibres(3, 1.4) });
for (const i of [-3, -2, -1, 0, 1, 2, 3]) M.b('mantle', [i * 3, 42 - (i & 1) * 1.6, 11.2], [2.6, 5, 1.6], 'fur', { tone: -0.5 + (i & 1) * 0.4, r: [6, 0, i * 2], fx: FX.fibres(3, 1.2) });
// ---------------------------------------------------------------- the armour
const plate = FX.all(FX.dents(3), FX.trim(2));
both('cuirass', [6.4, 43.4, -6.6], [12.4, 9.5, 3], 'crim', { r: [8, -9, -3], fx: A(FX.on('north', A(FX.trim(2), FX.dents(5)))) });
M.b('cuirass', [0, 43.8, -8.6], [5, 8.5, 2.4], 'bronze', { r: [6, 0, 0], tone: 0.4, fx: FX.on('north', A(FX.trim(1), FX.map(['...kk...', '..kggk..', '.kghhgk.', '.kghhgk.', '..kggk..', '...kk...'], { k: [1, 'bronze'], g: { g: GLOW.red }, h: { g: GLOW.hot } }, null, 5))) });
for (const [i, w] of [[0, 19], [1, 17.4]]) M.b('cuirass', [0, 37.6 - i * 3.4, -4.8 + i * 0.3], [w, 3.8, 2.4], 'crim', { tone: -0.4 - i * 0.3, r: [-6, 0, 0], fx: A(FX.bandB(1), FX.rivets(5, 1)) });
both('cuirass', [12.6, 42.6, 1], [2, 11, 11], 'crim', { tone: -0.5, fx: A(FX.trim(1), FX.dents(3)) }); M.b('cuirass', [0, 42, 9.2], [21, 11, 2], 'crim', { tone: -0.5, fx: A(FX.trim(2), FX.dents(6)) });
both('pauld_#', [17, 50, 1], [12.5, 5, 13], 'crim', { r: [0, 0, -16], tone: 0.2, fx: A(FX.on('north south east west up', FX.trim(2)), FX.dents(3)) }); both('pauld_#', [19.6, 46.4, 1], [9, 4.5, 12], 'crim', { r: [0, 0, -26], tone: -0.3, fx: A(FX.bandB(2), FX.dents(2)) }); both('pauld_#', [21, 43.4, 1], [6.5, 4, 10.5], 'crim', { r: [0, 0, -30], tone: -0.6, fx: FX.bandB(1) });
for (const s of [-1, 1]) { const n = s < 0 ? 'r' : 'l'; M.taper(`pauld_${n}`, [[s * 16, 52, 1], [s * 18.4, 56.4, 1], [s * 18.6, 60.6, 1]], [3.4, 2.2], 'tusk', {}); M.taper(`pauld_${n}`, [[s * 21, 49.6, -2.6], [s * 24.6, 51.8, -3.4], [s * 26, 55, -3.6]], [2.6, 1.6], 'tusk', {}); M.taper(`pauld_${n}`, [[s * 21, 49.6, 4.6], [s * 24.6, 51.8, 5.4], [s * 26, 55, 5.6]], [2.6, 1.6], 'tusk', {}); }
// helm: a cage over the brow, a broken crest, horns swept forward
M.b('helm', [0, 59, -5.4], [11, 5, 11.5], 'crim', { fx: A(FX.on('north south east west', FX.bandB(2)), FX.dents(3)) }); M.b('helm', [0, 61.8, -5], [8.5, 1.6, 9], 'crim', { tone: 0.5 });
M.b('helm', [0, 56.4, -11.4], [2, 7.5, 1.4], 'bronze', { tone: 0.6 }); both('helm', [5.4, 55, -8.4], [1.4, 7.5, 5], 'crim', { tone: -0.3, r: [0, 0, 4], fx: FX.trim(1) }); both('helm', [4.2, 52.2, -11], [1.6, 4.5, 1.6], 'bronze', { r: [0, 0, 14], tone: 0.2 }); M.b('helm', [0, 55.6, 0.8], [10.5, 8.5, 1.6], 'crim', { tone: -0.6, fx: FX.trim(1) });
M.b('helm', [0, 64, -4], [1.6, 4, 9], 'bronze', { tone: 0.2, fx: FX.dents(2) }); M.b('helm', [0, 66, -2.4], [1.4, 3.5, 4], 'bronze', { tone: 0.4, r: [-18, 0, 0] });
for (const s of [-1, 1]) M.taper('helm', [[s * 5, 60, -5], [s * 9.4, 62.4, -5.6], [s * 12, 66.2, -8], [s * 11.6, 69.4, -11.6]], [3.6, 2.8, 1.8], 'horny', {});
both('helm', [5.8, 60.2, -5.2], [2, 4.4, 4.4], 'bronze', { r: [0, 0, -20] });
// ---------------------------------------------------------------- weapons, built upright from each hand (the clips turn the hands)
W.hammer(M, 'hammer', [-21, 20.5, -2], 0.95); W.spear(M, 'spear', [21, 20.5, -2], 1.15); W.sword(M, 'sword', [-14.5, 17, -6], 0.82); W.shield(M, 'shield', [14.5, 17, -9], 0.92);
const off = /^(helm|cuirass|pauld_.|hammer|spear|sword|shield)$/; M.aoSkip = (c, q) => off.test(q.bone) && q.bone !== c.bone; // he loses these: no shadow of them is painted on him
M.finish({});
module.exports = M;
