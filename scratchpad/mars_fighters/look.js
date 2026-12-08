// node scratchpad/mars_fighters/look.js <model> <out.png> [dist] [cy] ["hide regex"] [poseJson]      the resting model from six sides beside a player, offline
'use strict';
const { shot, orbit, player, L } = require('./mats.js'); const M = require('./' + process.argv[2] + '.js');
const [, , , out, dist = 13, cy = 2.6, hide, pose] = process.argv; console.log(M.name, JSON.stringify(M.report), M.TW + 'x' + M.TH);
const re = hide && hide !== '-' ? new RegExp(hide) : null, P = pose ? JSON.parse(pose) : {}, sub = b => { for (let q = M.B[b]; q; q = M.B[q.parent]) if (re.test(q.name)) return true; return false; };
const w = 640, h = 640, cv = new L.Canvas(w * 3, h * 2);
[[0, 4], [35, 8], [90, 5], [-35, 8], [180, 6], [145, 20]].forEach(([y, e], i) => cv.blit(shot({ W: w, H: h, ss: 2, fov: 30, items: [{ model: M, pose: P, pos: [0, 0, 0], hide: re ? c => sub(c.bone) : null }, { model: player, pos: [3.2, 0, -0.6] }], ...orbit([0, +cy, 0], y, e, +dist) }), w, h, (i % 3) * w, (i > 2 ? 1 : 0) * h));
cv.save(out);
