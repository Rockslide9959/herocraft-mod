// v0.18.8 (user: "some of the blocks in the Megazord model kind of clip into each other"): finds and fixes z-fighting in a
// lib_concept_models Model at its rest pose. Two axis-aligned cubes whose faces lie in the same plane, facing the same way, and
// overlap, flicker (z-fight) wherever both are drawn. Fix: the cube with the smaller face on that plane (the trim, plate or
// stripe, which is the detail meant to show) is pushed OUT by EPS px, so it sits a hair proud of the bigger face and always wins.
// Rotated cubes (sticks, 45-degree gems) are left alone: their faces are never exactly coplanar with the boxes.
//   const D = require('./lib_geo_deconflict.js'); const r = D.deconflict(M); // r = { before, after, moved }
'use strict';
const TOL = 0.05, EPS = 0.12;
const axisAligned = c => !c.rot || c.rot.every(v => Math.abs(v % 90) < 1e-6);
function faces(cubes) {
	const out = [];
	cubes.forEach((c, i) => {
		if (!axisAligned(c) || (c.rot && c.rot.some(v => Math.abs(v) > 1e-6))) return;
		const lo = c.from.map((v, k) => Math.min(v, c.to[k])), hi = c.from.map((v, k) => Math.max(v, c.to[k]));
		for (let a = 0; a < 3; a++) {
			const [u, w] = [0, 1, 2].filter(k => k !== a);
			if (hi[u] - lo[u] < 1e-6 || hi[w] - lo[w] < 1e-6) continue;
			for (const side of [0, 1]) out.push({ i, c, a, side, p: side ? hi[a] : lo[a], u, w, r: [lo[u], hi[u], lo[w], hi[w]], area: (hi[u] - lo[u]) * (hi[w] - lo[w]) });
		}
	});
	return out;
}
function conflicts(cubes) {
	const F = faces(cubes), groups = new Map(), found = [];
	for (const f of F) {
		const key = f.a + ':' + f.side + ':' + Math.round(f.p / TOL);
		for (const k of [key, f.a + ':' + f.side + ':' + (Math.round(f.p / TOL) - 1), f.a + ':' + f.side + ':' + (Math.round(f.p / TOL) + 1)]) {
			for (const g of groups.get(k) || []) {
				if (g.i === f.i || Math.abs(g.p - f.p) > TOL) continue;
				const ou = Math.min(f.r[1], g.r[1]) - Math.max(f.r[0], g.r[0]), ow = Math.min(f.r[3], g.r[3]) - Math.max(f.r[2], g.r[2]);
				if (ou > 0.01 && ow > 0.01) found.push([g, f]);
			}
		}
		if (!groups.has(key)) groups.set(key, []);
		groups.get(key).push(f);
	}
	return found;
}
function deconflict(M, opts = {}) {
	const cubes = M.cubes().filter(c => !opts.skip || !opts.skip(c));
	const before = conflicts(cubes).length;
	let moved = 0;
	for (let pass = 0; pass < 6; pass++) {
		const cs = conflicts(cubes);
		if (!cs.length) break;
		const done = new Set();
		for (const [g, f] of cs) {
			const m = g.area < f.area - 1e-6 ? g : f.area < g.area - 1e-6 ? f : (g.i > f.i ? g : f);
			const key = m.i + ':' + m.a + ':' + m.side;
			if (done.has(key)) continue;
			done.add(key);
			const c = m.c, a = m.a, d = m.side ? EPS : -EPS;
			// move whichever of from/to holds that face
			const k = (m.side ? c.from[a] > c.to[a] : c.from[a] < c.to[a]) ? 'from' : 'to';
			c[k][a] += d;
			moved++;
		}
	}
	const after = conflicts(cubes).length;
	return { before, after, moved };
}
module.exports = { deconflict, conflicts, EPS };
