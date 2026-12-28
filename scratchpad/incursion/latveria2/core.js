// Latveria, the second one: the grid everything is built in. Coordinates are the land's (u east, y the world's, v south), 0 to N.
'use strict';
const N = 1104, LOW = 56, TOP_Y = 320, HI = TOP_Y - LOW;
const lerp = (a, b, t) => a + (b - a) * t, clamp = (v, a = 0, b = 1) => v < a ? a : v > b ? b : v, smooth = (a, b, x) => { const t = clamp((x - a) / (b - a)); return t * t * (3 - 2 * t); };
function hash(x, y, z) { let h = (Math.imul(x | 0, 374761393) + Math.imul(y | 0, 668265263) + Math.imul(z | 0, 1440662683)) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }
function noise(x, z) { const xi = Math.floor(x), zi = Math.floor(z); let a = x - xi, b = z - zi; a = a * a * (3 - 2 * a); b = b * b * (3 - 2 * b); const p = hash(xi, 7, zi), q = hash(xi, 7, zi + 1); const c = p + (hash(xi + 1, 7, zi) - p) * a, d = q + (hash(xi + 1, 7, zi + 1) - q) * a; return c + (d - c) * b; }
const fbm = (x, z, n = 4) => { let s = 0, a = .5, t = 0; for (let i = 0; i < n; i++) { s += a * noise(x, z); t += a; a *= .5; x = x * 2.03 + 17.3; z = z * 2.03 + 9.1; } return s / t; };
function rng(seed) { let s = seed >>> 0 || 1; return () => { s = (s + 0x6D2B79F5) | 0; let t = Math.imul(s ^ (s >>> 15), 1 | s); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; }; }

// ---- blocks. A name with @ is a mix: which of its blocks stands at a place comes from hash(u, y, v), here and in the game. That keeps runs long and the file small.
const MIX = {
	wall: [['deepslate_bricks', 46], ['deepslate_tiles', 18], ['cracked_deepslate_bricks', 14], ['cobbled_deepslate', 14], ['polished_deepslate', 8]],
	wallold: [['cobbled_deepslate', 34], ['deepslate_bricks', 26], ['cracked_deepslate_bricks', 18], ['tuff_bricks', 10], ['deepslate', 12]],
	wallpale: [['tuff_bricks', 40], ['deepslate_bricks', 22], ['polished_tuff', 14], ['tuff', 14], ['cobbled_deepslate', 10]],
	base: [['cobbled_deepslate', 44], ['deepslate', 24], ['blackstone', 16], ['tuff', 16]],
	trim: [['tuff_bricks', 48], ['polished_tuff', 34], ['chiseled_tuff_bricks', 4], ['polished_andesite', 14]], dark: [['polished_blackstone_bricks', 62], ['cracked_polished_blackstone_bricks', 18], ['polished_blackstone', 20]],
	pillar: [['tuff_bricks', 40], ['deepslate_bricks', 30], ['polished_deepslate', 30]],
	dark2: [['polished_deepslate', 44], ['deepslate_tiles', 30], ['deepslate_bricks', 26]],
	slate: [['deepslate_tiles', 66], ['cracked_deepslate_tiles', 22], ['deepslate_bricks', 12]],
	copper: [['dark_prismarine', 46], ['waxed_weathered_cut_copper', 30], ['waxed_oxidized_cut_copper', 14], ['deepslate_tiles', 10]],
	cliff: [['stone', 26], ['andesite', 34], ['tuff', 28], ['cobblestone', 12]], cleft: [['tuff', 40], ['deepslate', 36], ['cobbled_deepslate', 24]],
	parapet: [['stone_bricks', 58], ['polished_andesite', 24], ['cracked_stone_bricks', 18]],
	floor: [['polished_deepslate', 60], ['deepslate_tiles', 40]],
	paving: [['deepslate_tiles', 30], ['cobbled_deepslate', 26], ['polished_deepslate', 24], ['tuff_bricks', 20]],
	pave2: [['polished_andesite', 45], ['stone_bricks', 35], ['andesite', 20]],
	shine: [['polished_blackstone', 80], ['polished_deepslate', 20]],
	cobble: [['cobblestone', 50], ['stone', 14], ['andesite', 22], ['mossy_cobblestone', 14]],
	footing: [['cobblestone', 40], ['stone_bricks', 24], ['andesite', 16], ['cobbled_deepslate', 20]],
	townwall: [['stone_bricks', 40], ['cobblestone', 22], ['andesite', 16], ['cracked_stone_bricks', 14], ['tuff_bricks', 8]],
	plaster: [['white_terracotta', 92], ['smooth_sandstone', 8]], plaster2: [['calcite', 74], ['mushroom_stem', 26]], plaster3: [['packed_mud', 62], ['mud_bricks', 38]], plaster4: [['smooth_sandstone', 66], ['mushroom_stem', 34]],
	brickwall: [['bricks', 64], ['mud_bricks', 22], ['granite', 14]],
	roofdark: [['dark_oak_planks', 100]], hay: [['hay_block', 100]],
};
const pal = [null, 'air'], pid = new Map([['air', 1]]);
/** Id of a block, or of a mix ('@wall', '@slate_stairs[...]' is written out as a mix of stairs). */
const S = s => { let i = pid.get(s); if (i === undefined) { if (s[0] === '@' && !MIX[s.slice(1)]) throw Error('no mix ' + s); i = pal.length; pal.push(s); pid.set(s, i); } return i; };
/** The blocks of a palette entry with their weights. */
const members = s => s[0] === '@' ? MIX[s.slice(1)] : [[s, 100]];
/** Which block of a mix stands here. */
function pick(list, u, y, v) { if (list.length === 1) return 0; let q = hash(u, y, v) * 100, i = 0; while (i < list.length - 1 && (q -= list[i][1]) >= 0) i++; return i; }

const grid = new Uint16Array(new SharedArrayBuffer(N * N * HI * 2)), hgt = new Int16Array(new SharedArrayBuffer(N * N * 2)), top = new Uint8Array(new SharedArrayBuffer(N * N)), blend = new Uint8Array(N * N), guard = new Uint8Array(N * N);
const inn = (u, v) => u >= 0 && v >= 0 && u < N && v < N, at = (u, y, v) => (v * N + u) * HI + y - LOW, col = (u, v) => v * N + u;
const set = (u, y, v, s) => { if (u >= 0 && v >= 0 && u < N && v < N && y >= LOW && y < TOP_Y) grid[at(u, y, v)] = typeof s === 'number' ? s : S(s); };
const get = (u, y, v) => u >= 0 && v >= 0 && u < N && v < N && y >= LOW && y < TOP_Y ? grid[at(u, y, v)] : 0;
/** Is there anything here: built, or the ground? */
const solid = (u, y, v) => { const g = get(u, y, v); return g ? g !== 1 : inn(u, v) && y <= hgt[col(u, v)] >> 3; };
const name = (u, y, v) => pal[get(u, y, v)] || null, groundAt = (u, v) => hgt[col(u, v)] >> 3;

// ---- what the ground is made of; the same table is in LatveriaPlan.java
const T = { ROCK: 0, SNOW: 1, ROAD: 2, YARD: 3, ICE: 4, WATER: 5, STREET: 6, FOREST: 7, SCREE: 8, FIELD: 9 }, WATER_Y = 79;
const rock = (u, y, v) => { const k = noise(u * .045 + y * .03, v * .045 - y * .075) * .75 + noise(u * .16 - y * .11, v * .16 + y * .19) * .25 + (hash(u, y, v) - .5) * .16; return k < .3 ? 'deepslate' : k < .44 ? 'cobbled_deepslate' : k < .6 ? 'tuff' : k < .78 ? 'andesite' : 'stone'; };
function ground(u, y, v, h, t) {
	const d = h - y, q = hash(u, 3, v);
	if (t === T.SNOW && d < 2) return 'snow_block';
	if (d === 0) switch (t) {
		case T.ROAD: return q < .4 ? 'gravel' : q < .65 ? 'cobblestone' : q < .85 ? 'packed_mud' : 'coarse_dirt';
		case T.YARD: return q < .45 ? 'stone_bricks' : q < .75 ? 'cobblestone' : q < .9 ? 'andesite' : 'cracked_stone_bricks';
		case T.ICE: return q < .7 ? 'packed_ice' : 'ice';
		case T.WATER: return q < .6 ? 'gravel' : 'stone';
		case T.STREET: return q < .46 ? 'cobblestone' : q < .62 ? 'andesite' : q < .76 ? 'stone' : q < .88 ? 'mossy_cobblestone' : 'gravel';
		case T.FOREST: return noise(u * .2, v * .2) < .34 ? 'coarse_dirt' : 'podzol';
		case T.SCREE: return q < .4 ? 'gravel' : q < .7 ? 'cobbled_deepslate' : 'tuff';
		case T.FIELD: return (u + (v >> 5)) % 4 === 0 ? 'packed_mud' : q < .7 ? 'coarse_dirt' : 'rooted_dirt';
	}
	if (d < 4 && (t === T.FOREST || t === T.FIELD)) return 'dirt';
	return rock(u, y, v);
}
/** Snow lying on the ground: how many layers at h + 1. */
const layers = (u, v) => { const t = top[col(u, v)], n = hgt[col(u, v)] & 7; return t === T.SNOW || t === T.SCREE || t === T.FOREST || t === T.FIELD ? n : 0; };

// ---- the mason
const DIR = { north: [0, -1], south: [0, 1], west: [-1, 0], east: [1, 0] }, OPP = { north: 'south', south: 'north', west: 'east', east: 'west' }, LEFT = { north: 'west', west: 'south', south: 'east', east: 'north' };
function box(u0, y0, v0, u1, y1, v1, s) { if (u0 > u1) [u0, u1] = [u1, u0]; if (v0 > v1) [v0, v1] = [v1, v0]; const f = typeof s === 'function', id = f ? 0 : S(s); for (let v = v0; v <= v1; v++) for (let u = u0; u <= u1; u++) for (let y = y0; y <= y1; y++) { const q = f ? s(u, y, v) : id; if (q) set(u, y, v, q); } }
/** Everything within r of a middle (which may lie between blocks), as long as test(distance, angle, u, y, v) gives a block. */
function round(cu, cv, r, y0, y1, s, rin = -1) { const R = Math.ceil(r) + 1, f = typeof s === 'function', id = f ? 0 : S(s); for (let v = Math.floor(cv - R); v <= cv + R; v++) for (let u = Math.floor(cu - R); u <= cu + R; u++) { const l = Math.hypot(u - cu, v - cv); if (l > r + .35 || l <= rin + .35 && rin >= 0) continue; for (let y = y0; y <= y1; y++) { const q = f ? s(u, y, v, l) : id; if (q) set(u, y, v, q); } } }
const stairs = (m, facing, half = 'bottom') => `${m}[facing=${facing},half=${half},shape=straight]`, slab = (m, t = 'bottom') => `${m}[type=${t}]`;
/** Only where nothing is yet. */
const put = (u, y, v, s) => { if (!solid(u, y, v)) set(u, y, v, s); };
module.exports = { N, LOW, TOP_Y, HI, WATER_Y, T, MIX, pal, S, members, pick, grid, hgt, top, blend, guard, inn, at, col, set, get, put, solid, name, groundAt, ground, layers, box, round, stairs, slab, DIR, OPP, LEFT, lerp, clamp, smooth, hash, noise, fbm, rng };
