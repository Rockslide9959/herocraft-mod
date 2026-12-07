// node scratchpad/eclipse_toad_v0182_look.js <out.png> <clip> <yaw> <pitch> t t t ...   contact sheet of one clip (offline render)
'use strict';
const { shot, orbit, player, L } = require('./concepts_moon_boss/kit.js'), M = require('./concepts_moon_boss/m3_toad.js'), K = require('./eclipse_toad_v0182_clips.js');
M.world = P => K.world(M, P || {});
const [out, clip, yaw, pitch, ...ts] = process.argv.slice(2), W = 470, H = 330, cols = 4, warm = {}; let last = 0;
const cv = new L.Canvas(W * cols, H * Math.ceil(ts.length / cols), [12, 13, 18]);
ts.forEach((t, i) => { let P; for (let q = last; q <= +t; q++) P = K.poseAt(M, clip, q, warm); last = +t; cv.blit(shot({ W, H, ss: 1, fov: 34, items: [{ model: M, pose: P, pos: [0, 0, 0] }, { model: player, pos: [2, 0, -15] }], ...orbit([0, 6, -1], +yaw, +pitch, 58) }), W, H, i % cols * W, Math.floor(i / cols) * H); cv.text(t, i % cols * W + 8, Math.floor(i / cols) * H + 8, 4, [255, 226, 132]); });
cv.save(out);
