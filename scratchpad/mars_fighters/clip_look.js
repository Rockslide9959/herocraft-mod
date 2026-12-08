// node scratchpad/mars_fighters/clip_look.js <model> <out.png> <clip> <yaw> <pitch> <dist> <cy> <hide|-> t t t ...    contact sheet of one clip, offline
'use strict';
const { shot, orbit, player, L } = require('./mats.js'), K = require('./rig.js'); const [, , m, out, clip, yaw, pitch, dist, cy, hide, ...ts] = process.argv;
const M = require('./' + m + '.js'), R = require('./' + m + '_clips.js'); const W0 = M.world.bind(M); M.world = P => K.world(M, P || {});
const re = hide !== '-' ? new RegExp(hide) : null, sub = b => { for (let q = M.B[b]; q; q = M.B[q.parent]) if (re.test(q.name)) return true; return false; };
const W = 400, H = 400, cols = Math.min(5, ts.length), warm = {}; let last = 0; const cv = new L.Canvas(W * cols, H * Math.ceil(ts.length / cols), [12, 13, 18]);
ts.forEach((t, i) => { let P; for (let q = last; q <= +t; q++) P = K.poseAt(M, R, clip, q, warm); last = +t; cv.blit(shot({ W, H, ss: 1, fov: 32, items: [{ model: M, pose: P, pos: [0, 0, 0], hide: re ? c => sub(c.bone) : null }, { model: player, pos: [2.5, 0, -3] }], ...orbit([0, +cy, 0], +yaw, +pitch, +dist) }), W, H, i % cols * W, Math.floor(i / cols) * H); cv.text(t, i % cols * W + 8, Math.floor(i / cols) * H + 8, 4, [255, 226, 132]); });
cv.save(out); if (M.miss) console.log('miss', M.miss.toFixed(1));
