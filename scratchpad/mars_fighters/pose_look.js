// node scratchpad/mars_fighters/pose_look.js <model> <out.png> <dist> <cy> <clip:tick[:hide]> ...     front, three-quarter, side and back of each
'use strict';
const { shot, orbit, player, L } = require('./mats.js'), K = require('./rig.js'); const [, , m, out, dist, cy, ...ps] = process.argv;
const M = require('./' + m + '.js'), R = require('./' + m + '_clips.js'); M.world = P => K.world(M, P || {});
const W = 460, H = 460, V = [[0, 4], [35, 8], [90, 5], [155, 14]], cv = new L.Canvas(W * V.length, H * ps.length);
ps.forEach((p, j) => { const [c, t, hide] = p.split(':'), warm = {}; let P; for (let q = 0; q <= +t; q++) P = K.poseAt(M, R, c, q, warm); const re = hide ? new RegExp(hide) : null, sub = b => { for (let q = M.B[b]; q; q = M.B[q.parent]) if (re.test(q.name)) return true; return false; };
	V.forEach(([y, e], i) => cv.blit(shot({ W, H, ss: 2, fov: 30, items: [{ model: M, pose: P, pos: [0, 0, 0], hide: re ? q => sub(q.bone) : null }, { model: player, pos: [3.4, 0, -1] }], ...orbit([0, +cy, 0], y, e, +dist) }), W, H, i * W, j * H)); });
cv.save(out); if (M.miss) console.log('miss', M.miss.toFixed(1));
