// Builds everything in this folder: node scratchpad/concepts_moon_boss/build.js
//   <n>_<name>.png        one tall phone-readable picture per concept
//   comparison.png        the three together, same scale, same player
//   model/<name>.*        GeckoLib geo + texture + glowmask + the open / closed poses, ready for the in-game export of the one that is picked
'use strict';
const path = require('path'); const { shot, frame, player, L } = require('./kit.js');
const OUT = __dirname, only = process.argv[2];
const C = [
	{ n: 1, M: require('./m1_gorger.js'), id: 'gorger', yaw: 32, short: 'GORGER', title: 'THE GORGER', sub: 'ITS CHEST IS ITS LOWER JAW', men: [3.5, 0, -15] },
	{ n: 2, M: require('./m2_gulper.js'), id: 'gulper', yaw: 34, short: 'GULPER', title: 'THE GULPER', sub: 'BURSTS UP THROUGH THE FLOOR', men: [3, 0, -14] },
	{ n: 3, M: require('./m3_toad.js'), id: 'toad', yaw: 26, short: 'TOAD', title: 'THE ECLIPSE TOAD', sub: 'LOW, WIDE, NEARLY ALL JAW', men: [0.5, 0, -14.5] },
];
const items = (c, pose, men) => [{ model: c.M, pose, pos: [0, 0, 0] }, ...(c.M.prop ? [{ model: c.M.prop, pos: [0, 0, 0] }] : []), { model: player, pos: men || c.men }];
const INK = [240, 238, 228], DIM = [196, 190, 172];
if (!only || only === 'sheets') for (const c of C) {
	const W = 1440, T = 190, H1 = 1120, H2 = 690, cv = new L.Canvas(W, T + H1 + H2 * 2 + 12, [12, 13, 18]), M = c.M, pic = (it, yaw, pitch, w, h, pad) => shot({ W: w, H: h, fov: 30, items: it, ...frame(it, yaw, pitch, w, h, pad) });
	cv.text(c.n, 40, 30, 18, [255, 226, 132]); cv.text(c.title, 176, 36, 10, INK); cv.text(c.sub, 178, 126, 5, DIM);
	cv.blit(pic(items(c, M.open), c.yaw, 4, W, H1, [0.04, 0.03, 0.04]), W, H1, 0, T);
	const w = 717, cell = (pose, yaw, pitch, x, y, label, men) => { cv.blit(pic(items(c, pose, men), yaw, pitch, w, H2, [0.04, 0.13, 0.04]), w, H2, x, y); cv.text(label, x + 24, y + 20, 5, INK); };
	const y1 = T + H1 + 6, y2 = y1 + H2 + 6;
	cell(M.open, 0, 3, 0, y1, 'FRONT OPEN'); cell(M.closed, 0, 3, w + 6, y1, 'FRONT CLOSED');
	cell(M.open, 90, 4, 0, y2, 'SIDE OPEN', [c.n === 3 ? 8 : 4, 0, -15]); cell(M.closed, -38, 8, w + 6, y2, 'CLOSED');
	cv.save(path.join(OUT, `${c.n}_${c.id}.png`)); console.log(c.id, JSON.stringify(M.report));
}
if (!only || only === 'compare') { // one camera distance for all three, so their sizes compare honestly
	const W = 1200, H = 860, cv = new L.Canvas(W, H * 3 + 12, [12, 13, 18]);
	C.forEach((c, i) => { const y = i * (H + 6), it = items(c, c.M.open), p = i === 2 ? [0.02, 0.2, 0.02] : [0.02, 0.05, 0.04]; cv.blit(shot({ W, H, fov: 30, items: it, ...frame(it, 24, 4, W, H, p, 64) }), W, H, 0, y); cv.text(c.n, 30, y + 28, 18, [255, 226, 132]); cv.text(c.short, 32, y + 172, 7, INK); });
	cv.save(path.join(OUT, 'comparison.png'));
}
if (!only || only === 'model') for (const c of C) { c.M.heightBlocks = +(c.M.bounds(c.M.world(c.M.closed)).hi[1] * c.M.k).toFixed(2); c.M.MODEL_SCALE = c.M.k * 16; c.M.poses = { open: c.M.open, closed: c.M.closed }; c.M.writeAssets(path.join(OUT, 'model'), c.id); const b = c.M.bounds(c.M.world(c.M.open)); console.log(c.id, 'blocks closed h', c.M.heightBlocks, 'open h', (b.hi[1] * c.M.k).toFixed(1), 'w', ((b.hi[0] - b.lo[0]) * c.M.k).toFixed(1), 'l', ((b.hi[2] - b.lo[2]) * c.M.k).toFixed(1)); }
