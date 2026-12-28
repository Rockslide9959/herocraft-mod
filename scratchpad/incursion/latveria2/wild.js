// The woods, the waterfall, rocks.
'use strict';
const C = require('./core.js'), L = require('./land.js'), Tr = require('./trees.js'), { N, T, col, hgt, top, blend, noise, rng, clamp, smooth } = C;
exports.build = () => {
	const R = rng(77), busy = new Uint8Array(N * N); for (let i = 0; i < N * N; i++) if (top[i] === T.ROAD || top[i] === T.STREET || top[i] === T.YARD || top[i] === T.WATER || top[i] === T.ICE || top[i] === T.FIELD) busy[i] = 1;
	const near = (u, v, r, f) => { for (let a = -r; a <= r; a++) for (let b = -r; b <= r; b++) if (C.inn(u + a, v + b) && f(u + a, v + b)) return true; return false; }, taken = new Uint8Array(N * N);
	for (let i = 0; i < 110000; i++) {
		const u = 10 + R() * (N - 20) | 0, v = 10 + R() * (N - 20) | 0, h = hgt[col(u, v)] >> 3, wood = noise(u * .018 + 7, v * .018) * .7 + noise(u * .06, v * .06 + 3) * .3; if (h > 146 || blend[col(u, v)] > 0 || busy[col(u, v)] || taken[col(u, v)]) continue; const chance = clamp((wood - .3) * 4) * (1 - smooth(116, 146, h)); if (R() > chance) continue;
		if (L.town(u, v) > -9 || L.crag(u, v) < 34 + 26 * noise(u * .05, v * .05) || L.spur(u, v) < 30 || near(u, v, 3, (a, b) => busy[col(a, b)]) || near(u, v, 1, (a, b) => Math.abs((hgt[col(a, b)] >> 3) - h) > 3) || near(u, v, 2, (a, b) => C.get(a, h + 2, b) > 1)) continue;
		const big = R(); Tr.plant(u, v, big < .34 ? 14 + R() * 9 | 0 : 7 + R() * 6 | 0); for (let a = -2; a <= 2; a++) for (let b = -2; b <= 2; b++) taken[col(u + a, v + b)] = 1;
	}
};
