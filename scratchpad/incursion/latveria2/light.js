// Lamps nobody sees behind the yellow windows, so that castle and town shine warm at night. One for every few panes: light is what costs.
'use strict';
const C = require('./core.js'), { get, set, pal, hash, DIR, S } = C;
exports.build = () => {
	const LIGHT = S('light[level=15,waterlogged=false]'), AIR = S('air'), warm = new Set(); let n = 0;
	for (let i = 2; i < pal.length; i++) if (/^(yellow|orange)_stained_glass/.test(pal[i])) warm.add(i);
	const covered = (u, y, v) => { for (let q = y + 1; q < y + 30; q++) if (get(u, q, v) > 1) return true; return false; };
	for (const [u0, v0, u1, v1, y0, y1, share] of [[430, 270, 690, 625, 100, 318, 1], [290, 535, 620, 1000, 80, 160, .72]]) for (let v = v0; v < v1; v++) for (let u = u0; u < u1; u++) for (let y = y0; y < y1; y++) {
		if (!warm.has(get(u, y, v)) || warm.has(get(u, y - 1, v)) && (warm.has(get(u, y - 2, v)) || !warm.has(get(u, y + 1, v)) ? (y & 3) : 1) || hash(u >> 2, y >> 2, v >> 2) > share) continue;
		for (const f of Object.keys(DIR)) { const x = u + DIR[f][0], z = v + DIR[f][1]; if (get(x, y, z) === AIR && covered(x, y, z)) { set(x, y, z, LIGHT); n++; break; } }
	}
	console.log('lamps behind windows', n);
};
