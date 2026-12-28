// v0.18.11: the Black Superman Suit's textures, icons, item models and recipes, and BOTH Superman capes.
//   node scratchpad/gen_superman_capes.js        (from the repo root, re-runnable; PREVIEW=<dir> also writes upscaled previews)
//
// The black suit is the user's pick from PlanetMinecraft, "DCEU Superman Black Suit Henry Cavill" by JosephTheOne:
//   https://www.planetminecraft.com/skin/dceu-superman-black-suit/   (docs/reference/kryptonian/, never modified)
// It has no head art and no painted cape, so it is used pixel for pixel.
//
// The S on each cape is read off that suit's own chest (textures/armor/<suit>.png, second layer over the first), so it always is the
// S he wears: whole-number scaling, no smoothing. The cape's u runs from the wearer's RIGHT edge to his left, so it is stamped
// mirrored and reads the right way round from behind.
const fs = require('fs');
const path = require('path');
const { decode, encode, upscale } = require('./pngkit');
const RES = path.join(__dirname, '..', 'src/main/resources');
const A = path.join(RES, 'assets/projecthero');
const SCALE = Number(process.env.SCALE || 2), TOP = Number(process.env.TOP || 5), RIM = process.env.RIM !== '0';
const mix = (a, b, t) => a.map((v, i) => Math.round(v + (b[i] - v) * t));
const json = (p, obj) => fs.writeFileSync(path.join(RES, p), JSON.stringify(obj, null, 2) + '\n');

const red = decode(path.join(A, 'textures/armor/superman.png'));
const black = decode(path.join(__dirname, '..', 'docs/reference/kryptonian/dceu_superman_black_suit.png'));
fs.writeFileSync(path.join(A, 'textures/armor/superman_black.png'), encode(64, 64, black.px));

/** The chest S of a suit: 8 wide, rows y0..y0+h-1 of the chest's front, null where {@code isS} says it is suit. */
function chestS(skin, y0, h, isS) {
	const at = (x, y) => { const i = (y * 64 + x) * 4; return skin.px[i + 3] ? [...skin.px.subarray(i, i + 3)] : null; };
	return Array.from({ length: h }, (_, r) => Array.from({ length: 8 }, (_, c) => {
		const p = at(20 + c, 36 + y0 + r) || at(20 + c, 20 + y0 + r);
		return p && isS(p) ? p : null;
	}));
}
const RED_S = chestS(red, 2, 5, p => p[0] > 150);
const BLACK_S = chestS(black, 1, 5, p => p[0] >= 0x3c); // the silver of it; the dark between stays cape

const W = 64, H = 48;
function cape(cloth, shade, hem, lining, s, tone, rim) {
	const px = Buffer.alloc(W * H * 4);
	const put = (x, y, c) => { const i = (y * W + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = 255; };
	const get = (x, y) => [...px.subarray((y * W + x) * 4, (y * W + x) * 4 + 3)];
	for (let half = 0; half < 2; half++) for (let y = 0; y < H; y++) for (let x = 0; x < 32; x++) {
		const fold = 0.5 + 0.5 * Math.sin(x * 0.8 + y * 0.06);
		let c = mix(cloth, shade, 0.5 * (1 - fold) + (y < 2 ? 0.2 : 0));
		if (y >= H - 2 || x === 0 || x === 31) c = mix(c, hem, 0.7);
		if (half === 1) c = mix(c, lining, 0.3);
		put(half * 32 + x, y, c);
	}
	const left = 16 - 4 * SCALE, on = (x, y) => {
		const r = Math.floor((y - TOP) / SCALE), c = Math.floor((x - left) / SCALE);
		return s[r] && s[r][7 - c] || null;
	};
	for (let y = 0; y < H; y++) for (let x = 0; x < 32; x++) {
		const c = on(x, y);
		if (c) put(x, y, tone(c));
		// one texel of darker cloth round it, so a red edge does not melt into the red cape
		else if (rim && [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([dx, dy]) => on(x + dx, y + dy))) put(x, y, mix(get(x, y), hem, 0.6));
	}
	return { w: W, h: H, px };
}
const CAPE_RED = [168, 17, 53];
const capes = {
	superman_cape: cape(CAPE_RED, mix(CAPE_RED, [60, 0, 10], 0.35), mix(CAPE_RED, [40, 0, 5], 0.5), [70, 0, 12], RED_S, c => c, RIM),
	superman_black_cape: cape([27, 27, 29], [15, 15, 17], [8, 8, 9], [8, 8, 9], BLACK_S, c => mix(c, [20, 20, 22], 0.15), false),
};
for (const [n, img] of Object.entries(capes)) fs.writeFileSync(path.join(A, `textures/entity/${n}.png`), encode(W, H, img.px));

// ---- the two icons, cut from the skin like the normal suit's
function icon(parts) {
	const px = Buffer.alloc(16 * 16 * 4);
	for (const [u, v, x0, y0] of parts) for (let y = 0; y < 12; y++) for (let x = 0; x < (u === 20 && v < 48 ? 8 : 4); x++) {
		const s = ((v + y) * 64 + u + x) * 4;
		if (black.px[s + 3]) black.px.copy(px, ((y0 + y) * 16 + x0 + x) * 4, s, s + 4);
	}
	return px;
}
const icons = {
	chestplate: icon([[20, 20, 4, 2], [20, 36, 4, 2], [44, 20, 0, 2], [44, 36, 0, 2], [36, 52, 12, 2], [52, 52, 12, 2]]),
	leggings: icon([[4, 20, 4, 2], [4, 36, 4, 2], [20, 52, 8, 2], [4, 52, 8, 2]]),
};
for (const [piece, px] of Object.entries(icons)) {
	fs.writeFileSync(path.join(A, `textures/item/black_superman_suit_${piece}.png`), encode(16, 16, px));
	json(`assets/projecthero/models/item/black_superman_suit_${piece}.json`, { parent: 'minecraft:item/generated', textures: { layer0: `projecthero:item/black_superman_suit_${piece}` } });
	const dye = (from, dyes, to) => json(`data/projecthero/recipe/${to}_from_dye.json`, {
		type: 'projecthero:superman_suit_dye', category: 'equipment',
		ingredients: [{ item: `projecthero:${from}` }, dyes.length === 1 ? { item: dyes[0] } : dyes.map(item => ({ item }))],
		result: { id: `projecthero:${to}`, count: 1 },
	});
	dye(`superman_suit_${piece}`, ['minecraft:black_dye'], `black_superman_suit_${piece}`);
	dye(`black_superman_suit_${piece}`, ['minecraft:red_dye', 'minecraft:blue_dye'], `superman_suit_${piece}`);
}

if (process.env.PREVIEW) {
	// chest beside cape (as seen from behind), at the sizes they have in the game: a chest pixel = 1/16 block, a cape texel = 0.86/32
	const w = 1500, h = 1000, px = Buffer.alloc(w * h * 4, 255);
	const K = 640; // pixels per block
	const draw = (x0, y0, x1, y1, f) => { for (let y = 0; y < (y1 - y0); y++) for (let x = 0; x < (x1 - x0); x++) { const c = f(x / K, y / K); if (c) { const i = ((y0 + y) * w + x0 + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; } } };
	const which = process.env.WHICH === 'black' ? [black, capes.superman_black_cape] : [red, capes.superman_cape];
	draw(40, 40, 40 + K / 2, 40 + K * 0.75, (x, y) => { for (const v of [36, 20]) { const i = ((v + Math.floor(y * 16)) * 64 + 20 + Math.floor(x * 16)) * 4; if (which[0].px[i + 3]) return which[0].px.subarray(i, i + 3); } });
	const cw = 0.86 * K, chh = 1.25 * K;
	draw(520, 40, Math.floor(520 + cw), Math.floor(40 + chh), (x, y) => { const u = 31 - Math.floor(x / 0.86 * 32), v = Math.floor(y / 1.25 * 48), i = (v * 64 + u) * 4; return which[1].px.subarray(i, i + 3); });
	const ic = upscale({ w: 16, h: 16, px: icons.chestplate }, 16, true), il = upscale({ w: 16, h: 16, px: icons.leggings }, 16, true);
	[ic, il].forEach((u, n) => draw(1130, 40 + n * 300, 1130 + 256, 40 + n * 300 + 256, (x, y) => { const i = (Math.round(y * K) * 256 + Math.round(x * K)) * 4; return u.px.subarray(i, i + 3); }));
	fs.writeFileSync(path.join(process.env.PREVIEW, `p_${process.env.WHICH || 'red'}_${SCALE}.png`), encode(w, h, px));
}
console.log('superman capes: scale ' + SCALE + ', S ' + RED_S.map(r => r.map(c => c ? (c[1] > 100 ? 'Y' : 'R') : '.').join('')).join('/') + ' and ' + BLACK_S.map(r => r.map(c => c ? '#' : '.').join('')).join('/'));
