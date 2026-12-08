// The Crystal Crawler's clips: see rig.js.
'use strict';
const { wob, hump } = require('./rig.js');
const Z = [0, 0, 0], d = (...v) => v, F = d(0, 0, 0, 0, 0, 0), limbs = {};
for (const s of ['r', 'l']) for (const i of [1, 2, 3]) limbs[`toe${i}_${s}`] = { up: `hip${i}_${s}`, lo: `leg${i}_${s}`, end: `toe${i}_${s}`, elbow: [-60, 60], start: [0, 0, 0, 0, 0], rest: F };
const R = { limbs, always: /^(head|body)$/, zero: ['body', 'body.p', 'shell', 'head', 'claw_r', 'claw_l', 'pinch_r', 'pinch_l', 'mand_r', 'mand_l'], clips: {} }, C = R.clips;
R.every = (P, t) => { P.mand_r[1] += 9 * wob(t, 10); P.mand_l[1] -= 9 * wob(t, 10); P.pinch_r[1] += 8 + 8 * wob(t, 40); P.pinch_l[1] -= 8 + 8 * wob(t, 40, 0.4); };
C.idle = { n: 80, loop: 1, tr: {}, x(P, t) { P['body.p'] = [0, 0.5 * wob(t, 40), 0]; P.shell[0] += 1 * wob(t, 40); P.claw_r[0] += 4 * wob(t, 40, 0.2); P.claw_l[0] += 4 * wob(t, 40, 0.5); } };
C.walk = { n: 10, loop: 1, tr: {}, x(P, t, L) { for (const s of ['r', 'l']) for (const i of [1, 2, 3]) { let u = ((t / 10 + ((i + (s === 'r' ? 0 : 1)) % 2) * 0.5) % 1 + 1) % 1, y = 0, z; if (u < 0.55) z = 3.4 * (u / 0.55 * 2 - 1); else { const v = (u - 0.55) / 0.45; y = 4 * Math.sin(v * Math.PI); z = 3.4 * (1 - 2 * v); } L[`toe${i}_${s}`] = [0, y, z, 0, 0, 0]; } P['body.p'] = [0, 0.5 * wob(t, 5), 0]; P.body[2] += 2 * wob(t, 10); P.claw_r[1] += 4 * wob(t, 10); P.claw_l[1] += 4 * wob(t, 10); } };
// both claws shut on what's in front (8)
C.snap = { n: 18, tr: { 'body.p': [[0, Z], [5, d(0, 1, 4)], [8, d(0, 0, -6), 'i'], [18, Z]], claw_r: [[0, Z], [5, d(-10, -34, 0)], [8, d(0, 16, 0), 'i'], [18, Z]], claw_l: [[0, Z], [5, d(-10, 34, 0)], [8, d(0, -16, 0), 'i'], [18, Z]], pinch_r: [[0, Z], [5, d(0, -34, 0)], [8, d(0, 6, 0), 'i'], [18, Z]], pinch_l: [[0, Z], [5, d(0, 34, 0)], [8, d(0, -6, 0), 'i'], [18, Z]] } };
// rears up with the belly showing (24), slams down: spikes run out along the floor (28)
C.slam = { n: 46, tr: { 'body.p': [[0, Z], [5, d(0, -2, 2)], [18, d(0, 9, 5), 'o'], [24, d(0, 10, 5)], [28, d(0, -3, -2), 'i'], [34, d(0, -2, -1)], [46, Z]], body: [[0, Z], [5, d(4, 0, 0)], [18, d(-44, 0, 0), 'o'], [24, d(-47, 0, 0)], [28, d(6, 0, 0), 'i'], [34, d(3, 0, 0)], [46, Z]], claw_r: [[0, Z], [18, d(-30, -24, 0)], [24, d(-36, -30, 0)], [28, d(10, 10, 0), 'i'], [46, Z]], claw_l: [[0, Z], [18, d(-30, 24, 0)], [24, d(-36, 30, 0)], [28, d(10, -10, 0), 'i'], [46, Z]], toe1_r: [[0, F], [5, F], [18, d(4, 22, -6, 40, 0, 0)], [24, d(4, 23, -6, 40, 0, 0)], [28, F, 'i']], toe1_l: [[0, F], [5, F], [18, d(-4, 22, -6, 40, 0, 0)], [24, d(-4, 23, -6, 40, 0, 0)], [28, F, 'i']] }, x(P, t) { P.body[2] += 2 * hump(t, 14, 26) * Math.sin(t * 2); } };
// legs folded, shell down: nothing gets through
C.curl = { n: 40, loop: 1, tr: { 'body.p': [[0, d(0, -5, 0)]], claw_r: [[0, d(14, 30, 0)]], claw_l: [[0, d(14, -30, 0)]], head: [[0, d(20, 0, 0)]] } };
// on its back after its own spike or a hard hit
C.flip = { n: 20, loop: 1, tr: { 'body.p': [[0, d(0, 14, 0)]], body: [[0, d(0, 0, 180)]] }, x(P, t, L) { for (const s of ['r', 'l']) for (const i of [1, 2, 3]) L[`toe${i}_${s}`] = [(s === 'r' ? 1 : -1) * 6 - (s === 'r' ? -42 : 42) * 0.9, 24 + 4 * wob(t, 10, i * 0.3 + (s === 'r' ? 0 : 0.5)), 3 * wob(t, 10, i * 0.2), 0, 180, 0]; P.body[2] += 5 * wob(t, 20); } };
module.exports = R;
