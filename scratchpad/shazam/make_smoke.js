// v0.18.2 Shazam: the transformation smoke's puffs -- four 32x32 cauliflower puffs side by side (128x32), lit from above, hard pixel
// edges with one softer rim. Run from the repo root: node scratchpad/shazam/make_smoke.js
'use strict';
const path = require('path');
const PNG = require('../pnglib.js');
const N = 32, F = 4, W = N * F, d = Buffer.alloc(W * N * 4);
let seed = 7;
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
for (let f = 0; f < F; f++) {
	const balls = [[16, 17, 9.5, -7]]; // (the filling behind the lobes)
	const k = 9 + f % 2;
	for (let i = 0; i < k; i++) { const a = (i + rnd() * 0.5) / k * Math.PI * 2, r = 6.5 + rnd() * 2; balls.push([16 + Math.cos(a) * r, 16.5 + Math.sin(a) * r, 4.2 + rnd() * 2.2]); }
	for (let i = 0; i < 16; i++) balls.push([16 + (rnd() - 0.5) * 15, 16 + (rnd() - 0.5) * 14, 2.6 + rnd() * 2.6]);
	for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
		let shade = -1, depth = -1, best = -99;
		for (const [cx, cy, r, back = 0] of balls) {
			const dx = x + 0.5 - cx, dy = y + 0.5 - cy, q = r * r - dx * dx - dy * dy;
			if (q <= 0) continue;
			const z = Math.sqrt(q), h = back + z + r * 0.35 - Math.hypot(cx - 16, cy - 16) * 0.12; // the ball nearest the viewer wins
			depth = Math.max(depth, z);
			if (h > best) { best = h; shade = 0.5 * (z / r) - 0.62 * (dy / r) - 0.22 * (dx / r); }
		}
		if (depth < 0) continue;
		let v = 0.77 + shade * 0.17 - (y - 16) / 16 * 0.1;
		v = Math.round(Math.max(0.42, Math.min(1, v)) * 11) / 11; // a few flat tones
		const i = (y * W + f * N + x) * 4, g = Math.round(255 * v);
		d[i] = g; d[i + 1] = g; d[i + 2] = g;
		d[i + 3] = depth < 1.5 ? 60 : depth < 2.5 ? 120 : depth < 3.6 ? 185 : 238;
	}
}
PNG.write(path.join(__dirname, '..', '..', 'src/main/resources/assets/projecthero/textures/entity/shazam/smoke.png'), W, N, d);
