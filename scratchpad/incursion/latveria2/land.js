// The country: mountains round a valley, the castle's rock, the round hill, gorge, river, lake, roads.
'use strict';
const C = require('./core.js'), { N, hgt, top, blend, guard, col, T, WATER_Y, lerp, clamp, smooth, noise, fbm, hash } = C, { A } = require('./places.js');
const CU = 552, CV = 552, ROCK_U = 556, ROCK_V = 392, SPUR = [A + .5, 640.5], TOWN = [430, 668], HT = 167;
const ridge = (x, z) => { let s = 0, a = .55, t = 0, w = 1; for (let i = 0; i < 4; i++) { let r = 1 - Math.abs(noise(x, z) * 2 - 1); r *= r; s += a * r * w; t += a; w = clamp(r * 1.6); a *= .48; x = x * 2.1 + 13.7; z = z * 2.1 + 5.3; } return s / t; };
function segDist(p, u, v) { let best = 1e9, w = 0; for (let i = 0; i < p.length - 1; i++) { const [a, b, ra] = p[i], [c, d, rb] = p[i + 1], k = clamp(((u - a) * (c - a) + (v - b) * (d - b)) / ((c - a) ** 2 + (d - b) ** 2)), l = Math.hypot(u - lerp(a, c, k), v - lerp(b, d, k)) - lerp(ra, rb, k); if (l < best) { best = l; w = i + k; } } return [best, w]; }
const VALLEY = [[720, 545, 10], [610, 560, 34], [470, 640, 118], [415, 690, 132], [440, 810, 104], [500, 900, 70], [540, 1010, 58], [545, 1100, 60]];
const RIVER = [[742, 541, 3], [690, 545, 4], [600, 544, 4.5], [540, 541, 5], [470, 538, 5.5], [380, 536, 6], [318, 556, 7], [290, 620, 8], [288, 700, 8], [304, 780, 9], [345, 850, 12], [372, 880, 14]], LAKE = [392, 905];
/** Outside the castle's rock: how far from its edge (less than 0: on it). */
const crag = (u, v) => { const x = (u - ROCK_U) / 106, z = (v - ROCK_V) / 108, l = Math.pow(Math.pow(Math.abs(x), 2.8) + Math.pow(Math.abs(z), 2.8), 1 / 2.8), a = Math.atan2(z, x); return (l - 1) * 107 + (noise(u * .06 + 5, v * .06) - .5) * 9 + (noise(u * .17, v * .17 + 9) - .5) * 5 + 2.5 * Math.sin(a * 7 + 1); };
const spur = (u, v) => Math.hypot(u - SPUR[0], v - SPUR[1]);
const spurH = (s, low) => s < 27 ? HT : s < 88 ? lerp(HT, low, Math.pow((s - 27) / 61, .8)) : 0, spurR = (h, low) => 27 + 61 * Math.pow((HT - h) / (HT - low), 1 / .8);
/** The town's outline: how far inside its wall (greater than 0). The hill's foot bites into it. */
const town = (u, v) => { const x = (u - TOWN[0]) / 126, z = (v - TOWN[1]) / 116, l = Math.pow(Math.pow(Math.abs(x), 2.6) + Math.pow(Math.abs(z), 2.6), 1 / 2.6); return Math.min((1 - l) * 118 + 4 * Math.sin(Math.atan2(z, x) * 5 + .6), spur(u, v) - 101); };
function land() {
	for (let v = 0; v < N; v++) for (let u = 0; u < N; u++) {
		const i = col(u, v), R = Math.hypot(u - CU, v - CV) / 552 + (noise(u * .012 + 31, v * .012) - .5) * .1 + (noise(u * .05, v * .05 + 50) - .5) * .03, far = 1 - smooth(.62, .94, R);
		const wu = u + (noise(u * .02, v * .02 + 40) - .5) * 40, wv = v + (noise(u * .02 + 70, v * .02) - .5) * 40, [dv] = segDist(VALLEY, wu, wv), tn = town(u, v);
		const m = smooth(-10, 95, dv), north = smooth(620, 330, v), rg = ridge(wu * .0085 + 3, wv * .0085 + 11);
		let low = 84 + fbm(u * .02, v * .02) * 9 + smooth(0, 60, dv) * 10; if (tn > -40) low = lerp(low, 84 + 8 * Math.exp(-(((u - 415) / 62) ** 2) - (((v - 655) / 62) ** 2)), smooth(-40, -4, tn));
		const ec = crag(u, v); let h = low + m * lerp(.14, 1.02, smooth(40, 270, ec)) * (.1 + .9 * far) * (26 + (142 + 26 * north) * Math.pow(rg, 1.25) + 26 * fbm(u * .03, v * .03 + 7) + 7 * (noise(u * .16, v * .16) - .5));
		if (h > 205) h = 205 + (h - 205) * .42;
		// the castle's rock: sheer, with ledges and needles beside it
		const e = ec; if (e < 40) { const f = clamp(e / 22), fall = Math.pow(f, .4), jag = (noise(u * .13 + 20, v * .13) - .46) * 30 * smooth(1, 9, e) * (1 - smooth(20, 40, e)) + (noise(u * .3, v * .3) - .5) * 7 * smooth(0, 5, e); const s = e <= 0 ? HT : lerp(HT, low - 2, fall) + jag; h = Math.max(e <= 0 ? HT : h, s); if (e <= 0) h = HT; }
		const sp = spur(u, v); if (sp < 90) h = Math.max(h, spurH(sp + (sp > 30 ? (noise(u * .11, v * .11) - .5) * 5 : 0), low)); if (sp < 27) h = HT;
		// the gorge under the bridge stays open
		if (v > 523 && v < 556 && u > 520 && u < 740) h = Math.min(h, 84 + smooth(700, 740, u) * 40 + Math.max(0, 527 - v) * 5 + Math.max(0, v - 551) * 6);
		const [rd] = segDist(RIVER, u + (noise(u * .05, v * .05) - .5) * 7, v + (noise(u * .05 + 9, v * .05) - .5) * 7), lk = Math.hypot((u - LAKE[0]) / 1.35, v - LAKE[1]) + (noise(u * .05, v * .05) - .5) * 16 - 40, wet = Math.min(rd, lk); let t = T.SNOW;
		if (wet < 14 && u < 742) { h = Math.min(h, wet < 0 ? Math.max(71, WATER_Y - 1 + Math.max(-6, wet * .9)) : lerp(80.4, Math.max(h, 80.4), smooth(0, 14, wet))); if (wet < 0) t = T.WATER; else if (wet < 2.2) t = T.SCREE; }
		h = clamp(h, 70, 300); const hh = Math.round(h * 8); hgt[i] = t === T.WATER ? hh & ~7 : hh; top[i] = t; if (e <= 0 || sp < 27) hgt[i] = HT * 8;
		blend[i] = Math.round(255 * smooth(.84, .985, R)); if (e < 34 && v < 545) guard[i] = 1; if (sp < 30 && v < 660) guard[i] = 0;
		if (lk < 4 && lk > -46 && t === T.WATER && lk < -2) { top[i] = T.ICE; hgt[i] = WATER_Y * 8; }
	}
}
/** Lays a road along points [u, v, height or null]; heights that aren't given follow the land, smoothed. */
function road(P, w, t = T.ROAD, opt = {}) {
	const s = []; for (let i = 0; i < P.length - 1; i++) { const [a, b, h] = P[i], [c, d, k] = P[i + 1], n = Math.ceil(Math.hypot(c - a, d - b)); for (let q = 0; q < n; q++) s.push([lerp(a, c, q / n), lerp(b, d, q / n), h == null || k == null ? null : lerp(h, k, q / n)]); } s.push(P[P.length - 1].slice());
	const hs = s.map(p => p[2] ?? hgt[col(Math.round(p[0]), Math.round(p[1]))] / 8); for (let r = 0; r < 30; r++) for (let i = 1; i < s.length - 1; i++) if (s[i][2] == null) hs[i] = (hs[i - 1] + hs[i] * 2 + hs[i + 1]) / 4; for (let r = 0; r < 4; r++) { for (let i = 1; i < s.length; i++) if (s[i][2] == null) hs[i] = clamp(hs[i], hs[i - 1] - .34, hs[i - 1] + .34); for (let i = s.length - 2; i >= 0; i--) if (s[i][2] == null) hs[i] = clamp(hs[i], hs[i + 1] - .34, hs[i + 1] + .34); }
	const near = new Map(), W = w + (opt.shoulder ?? 5); s.forEach((p, i) => { for (let a = -Math.ceil(W); a <= W; a++) for (let b = -Math.ceil(W); b <= W; b++) { const u = Math.round(p[0] + a), v = Math.round(p[1] + b), l = Math.hypot(u - p[0], v - p[1]); if (l > W || !C.inn(u, v)) continue; const k = col(u, v), o = near.get(k); if (!o || l < o[0]) near.set(k, [l, hs[i]]); } });
	for (const [k, [l, h]] of near) { if (top[k] === T.WATER) continue; if (l <= w) { hgt[k] = Math.round(h) * 8; top[k] = t; } else if (top[k] !== t && top[k] !== T.ROAD && top[k] !== T.STREET) hgt[k] = Math.round(lerp(Math.round(h) * 8, hgt[k], smooth(w, W, l))); } return s.map((p, i) => [p[0], p[1], Math.round(hs[i])]);
}
/** Snow slides off what is steep; the ground in the woods, by the roads. */
function dress() {
	const st = new Uint8Array(N * N); for (let v = 1; v < N - 1; v++) for (let u = 1; u < N - 1; u++) { const h = hgt[col(u, v)]; st[col(u, v)] = Math.min(255, Math.max(Math.abs(h - hgt[col(u - 1, v)]), Math.abs(h - hgt[col(u + 1, v)]), Math.abs(h - hgt[col(u, v - 1)]), Math.abs(h - hgt[col(u, v + 1)]))); }
	for (let i = 0; i < N * N; i++) { if (top[i] !== T.SNOW) continue; const u = i % N, v = i / N | 0, h = hgt[i] >> 3, s = st[i], q = noise(u * .09, v * .09); if (s > 22 + 14 * q) top[i] = T.ROCK; else if (s > 13 + 10 * q && h < 190) top[i] = T.SCREE; else if (h < 118 && s < 7 && noise(u * .035 + 4, v * .035) > .52 && town(u, v) < -6) top[i] = T.FOREST; if (top[i] === T.FOREST && (hgt[i] & 7) === 0) hgt[i] += 1; }
	return st;
}
module.exports = { land, road, dress, crag, spur, spurH, spurR, town, SPUR, TOWN, RIVER, LAKE, HT, segDist };
