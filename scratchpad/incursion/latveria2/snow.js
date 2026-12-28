// Snow on roofs, walls and ledges of everything that is built. On a roof it lies thick, in big soft patches: the eaves, the ridge and the ground round a chimney stay bare. On flat stone it is a few layers.
'use strict';
const C = require('./core.js'), { grid, col, HI, LOW, pal, S, set, get, noise, hash, T, top, DIR } = C;
exports.build = () => {
	const R = [[430, 270, 690, 625], [290, 535, 720, 1000]], OPEN = /lantern|torch|campfire|rod|chain|bars|fence|_wall$|wall\[|snow|water|leaves|glass|banner|slab|door|sign|bed|carpet|candle|statue|pane|light|head|flower|bush|crop|farmland|hay|bell|button|lever|^air$|trapdoor|ladder|bricks$|wool/;
	const ROOF = /^@slate|^@copper|^deepslate_tile_stairs|^(dark_oak|spruce)_(planks|stairs)|^polished_blackstone_brick|^mud_brick|^cobbled_deepslate/, SNOW = S('snow_block');
	const patch = (u, y, v) => noise(u * .075 + y * .03 + 3, v * .075 - y * .03) * .66 + noise(u * .2 + 11, v * .2 + y * .08) * .34, side = Object.values(DIR), open = (u, y, v) => { const g = get(u, y, v); return g ? g === 1 : y > C.groundAt(u, v); };
	// the low tower in front stood out with a whole white cap: snow only on the side away from the wind
	const spire = (u, y, v) => { const p = (C.spires || []).find(p => y > p[3] - 2 && Math.hypot(u - p[0], v - p[1]) < p[2] + 2); if (!p) return 0; if (p[4] === undefined) { let n = 0, m = 0; for (let a = -9; a <= 9; a++) for (let b = -9; b <= 9; b++) if (Math.hypot(a, b) < p[2]) { n++; if (patch(p[0] + a, p[3] + 8, p[1] + b) > .55) m++; } p[4] = m > n * .5; } if (!p[4]) return 0; const l = Math.hypot(u - p[0], v - p[1]); return l < 1.2 ? .3 : .16 - .34 * ((u - p[0]) * -.5 + (v - p[1]) * -.86) / l; };
	const put = []; for (const [u0, v0, u1, v1] of R) for (let v = v0; v < v1; v++) for (let u = u0; u < u1; u++) {
		const o = col(u, v) * HI; let y = HI - 1; while (y >= 0 && grid[o + y] < 2) y--; if (y < 0) continue; const h = C.groundAt(u, v) - LOW; if (y <= h || y > HI - 4) continue; const n = pal[grid[o + y]]; if (OPEN.test(n)) continue; const Y = y + LOW;
		if (ROOF.test(n) && !/half=top/.test(n)) {
			const steep = !/stairs/.test(n), least = steep ? .55 : .5, eaves = open(u, Y - 1, v) && open(u, Y - 2, v), warm = [-2, 0, 2].some(a => [-2, 0, 2].some(b => (a || b) && /brick_wall|campfire/.test(C.name(u + a, Y + 3, v + b) || ''))); if (eaves || warm) continue;
			for (let k = 0; k < 7; k++) { const q = Y - k, m = pal[get(u, q, v)]; if (!m || !ROOF.test(m) || k && !side.some(([a, b]) => open(u + a, q, v + b))) break; if (patch(u, q, v) > least + (/copper/.test(m) ? .14 : 0) + spire(u, q, v)) put.push([u, q, v]); }
			continue;
		}
		if (/stairs/.test(n)) continue; if (/copper|cloth/.test(n)) continue; const q = noise(u * .06 + 9, v * .06) * .6 + noise(u * .21, v * .21 + 4) * .4, walk = top[col(u, v)] === T.STREET || /floor|pav/.test(n); if (q > (walk ? .6 : .46) && grid[o + y + 1] === 0) set(u, Y + 1, v, `snow[layers=${1 + Math.min(walk ? 1 : 3, (q - .46) * 12 + hash(u, 1, v) | 0)}]`);
	}
	for (const [u, y, v] of put) set(u, y, v, SNOW);
};
