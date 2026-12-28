// Snow on roofs, walls and ledges of everything that is built: on a full block a few layers, on a roof's stairs it fills the step.
'use strict';
const C = require('./core.js'), { N, grid, col, HI, LOW, pal, S, set, noise, hash, T, top } = C;
exports.build = () => {
	const R = [[430, 270, 690, 625], [290, 535, 720, 1000]], OPEN = /lantern|torch|campfire|rod|chain|bars|fence|_wall$|wall\[|snow|water|leaves|glass|banner|slab\[type=top|door|sign|bed|carpet|candle|statue|pane|light|head|flower|bush|crop|farmland|hay|bell|button|lever|^air$|_pane|trapdoor|ladder/;
	for (const [u0, v0, u1, v1] of R) for (let v = v0; v < v1; v++) for (let u = u0; u < u1; u++) { const o = col(u, v) * HI; let y = HI - 1; while (y >= 0 && grid[o + y] < 2) y--; if (y < 0) continue; const h = C.groundAt(u, v) - LOW; if (y <= h || y > HI - 4) continue; const n = pal[grid[o + y]], q = noise(u * .06 + 9, v * .06) * .6 + noise(u * .21, v * .21 + 4) * .4; if (OPEN.test(n)) continue; const Y = y + LOW; if (/copper|cloth/.test(n) && q < .62) continue;
		if (/stairs\[.*half=bottom/.test(n)) { if (q > .5 && C.get(u, Y - 1, v) > 1) set(u, Y, v, `snow[layers=${3 + Math.min(4, (q - .5) * 16 | 0)}]`); } else if (/slab/.test(n)) continue; else if (/stairs/.test(n) || !/\[/.test(n)) { const walk = top[col(u, v)] === T.STREET || /floor|pav/.test(n); if (q > (walk ? .6 : .46) && grid[o + y + 1] === 0) set(u, Y + 1, v, `snow[layers=${1 + Math.min(3, (q - .46) * 12 + hash(u, 1, v) | 0)}]`); } }
};
