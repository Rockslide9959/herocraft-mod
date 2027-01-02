// v0.18.11 packs a body's plates on its texture; skin.js paints them.
'use strict';
const SKIN = require('./skin.js');

/** Texture places; the box in its bone's own space (turned bones: y forward/back, z up/down). */
function pack(body) {
	const T = body.tex;
	SKIN.grid(body);
	for (const b of body.plates) {
		b.local = b.turned ? [b.x0, b.z0, -b.y1, b.x1, b.z1, -b.y0] : [b.x0, b.y0, b.z0, b.x1, b.y1, b.z1];
			}
	let x = 0, y = 0, row = 0;
	for (const b of [...body.plates].sort((a, c) => (c.h + c.d) - (a.h + a.d))) {
		const W = 2 * (b.w + b.d), H = b.h + b.d;
		if (x + W > T) { x = 0; y += row; row = 0; }
		if (y + H > T) throw new Error(body.name + ': texture full at ' + b.name);
		b.u = x; b.v = y; x += W; row = Math.max(row, H);
	}
	return y + row;
}

/** The faces of a plate the way the animal stands: dir, its width and height in texels, and (i, j) -> texel. i runs left to right (sides: front to back), j down (up / down: front to back). */
function faces(b) {
	const { u, v, w, h, d } = b;
	const raw = { minY: [u + d, v, w, d], maxY: [u + d + w, v, w, d], minX: [u, v + d, d, h], minZ: [u + d, v + d, w, h], maxX: [u + d + w, v + d, d, h], maxZ: [u + 2 * d + w, v + d, w, h] };
	const f = (name, dir, W, H, at) => ({ dir, W, H, left: name === 'maxX', at: (i, j) => { const [x, y] = at(i, j); return [raw[name][0] + x, raw[name][1] + y]; } });
	if (!b.turned) return [f('minY', 'up', w, d, (i, j) => [i, d - 1 - j]), f('maxY', 'down', w, d, (i, j) => [i, d - 1 - j]), f('minX', 'side', d, h, (i, j) => [d - 1 - i, j]),
		f('maxX', 'side', d, h, (i, j) => [i, j]), f('minZ', 'front', w, h, (i, j) => [i, j]), f('maxZ', 'back', w, h, (i, j) => [w - 1 - i, j])];
	return [f('maxZ', 'up', w, h, (i, j) => [w - 1 - i, j]), f('minZ', 'down', w, h, (i, j) => [i, j]), f('minX', 'side', h, d, (i, j) => [j, i]),
		f('maxX', 'side', h, d, (i, j) => [d - 1 - j, i]), f('minY', 'front', w, d, (i, j) => [i, j]), f('maxY', 'back', w, d, (i, j) => [i, j])];
}

module.exports = { SUITS: Object.fromEntries(SKIN.IDS.map(i => [i, i])), pack, paint: SKIN.paint, plan: SKIN.plan, STAGES: [3, 6, 9], faces };
