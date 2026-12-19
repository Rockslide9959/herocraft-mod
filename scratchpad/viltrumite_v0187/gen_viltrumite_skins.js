// v0.18.7 Viltrumite invasion: paints every Viltrumite skin.
//
// The uniform is the user's pick, the PlanetMinecraft skin "Viltrumite BucketBlob" by Hozaai
// (https://www.planetminecraft.com/skin/viltrumite-bucketblob/, PMC file 20368775; credited there to velvet on NameMC,
// https://namemc.com/skin/007677e28a61c6df), saved here as bucketblob_src.png (slim arms). Its blob head is thrown away: every
// Viltrumite gets a face painted below instead (skin tone, hair, eyes, brows, facial hair), and the bare hands of the uniform are
// recoloured to the same skin tone. Men are widened to the classic 4-pixel arms; women keep the slim 3-pixel arms.
//
//   node scratchpad/viltrumite_v0187/gen_viltrumite_skins.js [repoRoot] [previewPng]
//
// Writes src/main/resources/assets/projecthero/textures/entity/viltrumite/{viltrumite_0..15,scout,anissa,lucan,vidor,kregg,thula,
// conquest,thragg}.png. 0..7 are men (wide), 8..15 women (slim).
const path = require("path");
const { read, Canvas } = require("./png.js");
const { sheet } = require("./preview.js");

const root = process.argv[2] || path.resolve(__dirname, "../..");
const OUT = path.join(root, "src/main/resources/assets/projecthero/textures/entity/viltrumite");
const SRC = read(path.join(__dirname, "bucketblob_src.png"));
require("fs").mkdirSync(OUT, { recursive: true });

const hex = h => [(h >> 16) & 255, (h >> 8) & 255, h & 255, 255];
const mul = (c, k) => [c[0] * k, c[1] * k, c[2] * k, 255];
const mix = (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t, 255];
const hash = (x, y, s) => { let n = (x * 374761393 + y * 668265263 + s * 2147483647) | 0; n = (n ^ (n >>> 13)) * 1274126177 | 0; return ((n ^ (n >>> 16)) >>> 0) / 4294967296; };

// ---------------------------------------------------------------- palettes
// Skin tones, light to deep: the base; hi / shade / dark are derived.
const TONES = [0xf3d3bd, 0xe8b996, 0xd9a47c, 0xc68a5e, 0xa8714a, 0x8a5636, 0x6b3f26, 0x4a2a19].map(hex);
const HAIR = { black: 0x1b1716, darkbrown: 0x3b2518, brown: 0x5e3b22, auburn: 0x7a3218, blond: 0xc9a25a, ash: 0x9a8f80, white: 0xd8d4cc, red: 0x8f2a12 };
const IRIS = [0x3b2414, 0x22160e, 0x3a6fb0, 0x4f7f45, 0x6b7a86, 0x5a3a1c].map(hex);

function tone(c) {
	return { hi: mix(c, [255, 240, 225], 0.18), base: c, shade: mul(c, 0.86), dark: mul(c, 0.68), lip: mix(mul(c, 0.8), [170, 60, 60], 0.35) };
}

// ---------------------------------------------------------------- uniform
const HAND = { "4e443c": "base", "3a332a": "shade", "1c1c1d": "dark" };
const key = c => c.slice(0, 3).map(v => v.toString(16).padStart(2, "0")).join("");
const inArm = (x, y) => x >= 40 && x < 56 && y >= 16 && y < 48 || x >= 32 && x < 64 && y >= 48 && y < 64;

/** The uniform with its head cleared and its hands in skin tone {@code t}; {@code recolor} maps uniform cloth colours. */
function uniform(t, recolor) {
	const c = SRC.clone();
	for (let y = 0; y < 16; y++) for (let x = 0; x < 64; x++) c.set(x, y, [0, 0, 0, 0]); // the head (base and hat)
	for (let y = 16; y < 64; y++) for (let x = 0; x < 64; x++) {
		const p = c.get(x, y);
		if (!p[3]) continue;
		const h = HAND[key(p)];
		if (h && inArm(x, y)) c.set(x, y, h === "base" ? t.base : h === "shade" ? t.shade : mul(t.base, 0.55));
		else if (recolor) c.set(x, y, recolor(p, x, y));
	}
	return c;
}

/** Slim (3 px) arms to classic (4 px): each arm's front, back, top and bottom faces gain a copy of their middle column. */
function widen(src) {
	const c = src.clone();
	for (const [u, v] of [[40, 16], [40, 32], [32, 48], [48, 48]]) {
		const old = new Canvas(16, 16);
		old.blit(src, u, v, 16, 16, 0, 0);
		for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) c.set(u + x, v + y, [0, 0, 0, 0]);
		const col = (sx, sy, dx, dy, w, h) => { for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) c.set(u + dx + x, v + dy + y, old.get(sx + x, sy + y)); };
		const wide3to4 = (sx, sy, dx, dy, h) => { for (let y = 0; y < h; y++) { const r = [0, 1, 1, 2].map(i => old.get(sx + i, sy + y)); r.forEach((p, i) => c.set(u + dx + i, v + dy + y, p)); } };
		wide3to4(4, 0, 4, 0, 4); // top
		wide3to4(7, 0, 8, 0, 4); // bottom
		col(0, 4, 0, 4, 4, 12); // right side
		wide3to4(4, 4, 4, 4, 12); // front
		col(7, 4, 8, 4, 4, 12); // left side
		wide3to4(11, 4, 12, 4, 12); // back
	}
	return c;
}

// ---------------------------------------------------------------- faces
// Head faces (base layer; the hat layer is +32 in u): top 8..16 x 0..8, right 0..8 x 8..16 (its x=7 meets the front), front 8..16,
// left 16..24 (x=0 meets the front), back 24..32.
const F = { top: [8, 0], bottom: [16, 0], right: [0, 8], front: [8, 8], left: [16, 8], back: [24, 8] };

function paintHead(c, d) {
	const t = tone(TONES[d.tone]);
	const hair = hex(HAIR[d.hair]), hairHi = mix(hair, [255, 255, 255], 0.18), hairLo = mul(hair, 0.7);
	const put = (face, x, y, col, hat = false) => c.set(F[face][0] + x + (hat ? 32 : 0), F[face][1] + y, col);
	const hairPx = (x, y, s) => hash(x, y, s) < 0.25 ? hairHi : hash(x + 9, y, s) < 0.2 ? hairLo : hair;
	// skin everywhere first (faint shading toward the bottom and the back)
	for (const f of ["top", "bottom", "right", "front", "left", "back"]) for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) {
		put(f, x, y, f === "bottom" ? t.dark : y >= 6 ? t.shade : f === "back" ? t.shade : t.base);
	}
	// cheek light and nose
	put("front", 1, 4, t.hi); put("front", 6, 4, t.hi);
	put("front", 3, 4, t.shade); put("front", 4, 4, t.shade); put("front", 3, 5, t.dark); put("front", 4, 5, t.shade);
	// eyes: white + iris, toward the nose
	const iris = IRIS[d.iris];
	const white = [240, 238, 232, 255];
	put("front", 1, 3, white); put("front", 2, 3, iris); put("front", 5, 3, iris); put("front", 6, 3, white);
	if (d.fem) { put("front", 1, 3, mix(white, hair, 0.15)); put("front", 0, 3, t.shade); put("front", 7, 3, t.shade); }
	// brows
	const brow = d.hair === "white" || d.hair === "ash" ? mul(hair, 0.85) : hair;
	if (d.brow === 2) { [1, 2].forEach(x => put("front", x, 2, brow)); [5, 6].forEach(x => put("front", x, 2, brow)); put("front", 3, 2, mul(brow, 1)); put("front", 4, 2, mul(brow, 1)); }
	else if (d.brow === 1) { put("front", 1, 2, t.base); put("front", 2, 2, brow); put("front", 5, 2, brow); put("front", 6, 2, t.base); put("front", 0, 2, brow); put("front", 7, 2, brow); }
	else { [1, 2].forEach(x => put("front", x, 2, brow)); [5, 6].forEach(x => put("front", x, 2, brow)); }
	// mouth
	const lip = d.fem ? t.lip : t.dark;
	put("front", 3, 6, lip); put("front", 4, 6, lip);
	if (d.fem) { put("front", 2, 6, mix(t.shade, lip, 0.4)); put("front", 5, 6, mix(t.shade, lip, 0.4)); }
	// ears
	put("right", 4, 4, t.shade); put("right", 4, 3, t.base); put("left", 3, 4, t.shade); put("left", 3, 3, t.base);
	// facial hair
	const fh = d.facial;
	if (fh === "stubble" || fh === "beard" || fh === "full") {
		const s = fh === "stubble" ? mix(t.shade, hair, 0.45) : hair;
		for (let x = 0; x < 8; x++) { put("front", x, 7, fh === "stubble" ? s : hairPx(x, 7, d.seed)); }
		[0, 1, 6, 7].forEach(x => put("front", x, 6, fh === "stubble" ? s : hairPx(x, 6, d.seed)));
		if (fh !== "stubble") { [0, 7].forEach(x => put("front", x, 5, hairPx(x, 5, d.seed))); put("front", 2, 7, hair); put("front", 5, 7, hair); }
		for (const side of ["right", "left"]) for (let y = 4; y < 8; y++) for (let k = 0; k < 3; k++) {
			const x = side === "right" ? 7 - k : k;
			if (y >= 6 || k < 1 || fh === "full") put(side, x, y, fh === "stubble" ? s : hairPx(x, y, d.seed + 3));
		}
		for (let x = 0; x < 8; x++) put("bottom", x, 7 - 0, fh === "stubble" ? s : hair);
	}
	if (fh === "moustache" || fh === "full" || fh === "beard") {
		// the Viltrumite moustache: wide, thick, ends drooping
		[2, 3, 4, 5].forEach(x => put("front", x, 5, hairPx(x, 5, d.seed + 1)));
		put("front", 1, 6, hairPx(1, 6, d.seed)); put("front", 6, 6, hairPx(6, 6, d.seed));
		if (fh === "moustache") { put("front", 1, 5, hair); put("front", 6, 5, hair); put("front", 1, 7, hairLo); put("front", 6, 7, hairLo); }
	}
	// scalp hair
	const st = d.style;
	const topRows = { bald: 0, buzz: 1, crop: 2, slick: 2, long: 2, bob: 2, pony: 2, fringe: 3, mohawk: 0 }[st];
	for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) {
		if (st === "bald") continue;
		if (st === "mohawk" && (x < 3 || x > 4)) continue;
		put("top", x, y, st === "buzz" ? mix(t.shade, hair, 0.6) : hairPx(x, y, d.seed + 5));
	}
	for (let y = 0; y < topRows; y++) for (let x = 0; x < 8; x++) {
		let v = st === "buzz" ? mix(t.shade, hair, 0.6) : hairPx(x, y, d.seed + 7);
		if (st === "slick" && y === 1 && (x === 0 || x === 7)) v = t.base; // the receding temples
		if (st === "fringe" && y === 2 && (x % 3 === 1)) v = t.base;
		put("front", x, y, v);
	}
	if (st === "mohawk") { put("front", 3, 0, hair); put("front", 4, 0, hair); }
	const sideRows = { bald: 0, buzz: 2, crop: 4, slick: 3, long: 8, bob: 6, pony: 4, fringe: 4, mohawk: 0 }[st];
	for (const side of ["right", "left", "back"]) for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) {
		const nearFront = side === "right" ? x >= 6 : side === "left" ? x <= 1 : false;
		let rows = sideRows;
		if (side === "back") rows = st === "pony" || st === "long" ? 8 : st === "bob" ? 7 : Math.min(8, sideRows + 2);
		if (st === "mohawk") { if (side === "back" && (x === 3 || x === 4) && y < 6) put(side, x, y, hairPx(x, y, d.seed)); continue; }
		if (st === "bald") { if (d.fringeSides && y >= 2 && y < 5 && !nearFront) put(side, x, y, hairLo); continue; }
		if (y < rows && !(nearFront && y >= 2 && st !== "long" && st !== "bob")) {
			if ((side === "right" && x === 4 || side === "left" && x === 3) && y >= 3 && y <= 4 && st !== "long" && st !== "bob") continue; // the ear shows
			put(side, x, y, st === "buzz" ? mix(t.shade, hair, 0.6) : hairPx(x + side.length, y, d.seed + 11));
		}
	}
	if (st === "long" || st === "bob") { [0, 7].forEach(x => { put("front", x, 2, hair); put("front", x, 3, st === "long" ? hair : t.base); }); }
	// hat layer: volume on top, the fringe lip, the ponytail / long hair ends
	if (st !== "bald" && st !== "buzz") {
		for (let x = 0; x < 8; x++) if (hash(x, 0, d.seed) < 0.6 || st === "mohawk" && (x === 3 || x === 4)) put("front", x, 0, hairPx(x, 0, d.seed + 13), true);
		if (st === "mohawk") for (let y = 0; y < 8; y++) { put("top", 3, y, hairHi, true); put("top", 4, y, hair, true); }
	}
	if (st === "pony") for (let y = 3; y < 8; y++) { put("back", 3, y, hairPx(3, y, 2), true); put("back", 4, y, hairPx(4, y, 3), true); }
	if (st === "long") for (const side of ["right", "left", "back"]) for (let y = 4; y < 8; y++) for (let x = 0; x < 8; x++) {
		const nearFront = side === "right" ? x >= 7 : side === "left" ? x <= 0 : false;
		if (!nearFront) put(side, x, y, hairPx(x, y, d.seed + 17), true);
	}
	// long hair and the ponytail down the back of the uniform (body overlay back face 32..40 x 36..48)
	if (st === "long" || st === "pony") {
		const rows = st === "long" ? 5 : 6;
		for (let y = 0; y < rows; y++) for (let x = 0; x < 8; x++) {
			if (st === "pony" && (x < 3 || x > 4)) continue;
			if (st === "long" && y === rows - 1 && hash(x, y, d.seed) < 0.5) continue;
			c.set(32 + x, 36 + y, hairPx(x, y, d.seed + 19));
		}
	}
	// scars and marks
	for (const [face, x, y, col] of d.marks || []) put(face, x, y, col);
}

// ---------------------------------------------------------------- the sixteen regular Viltrumites
// Men: Viltrumites are mostly dark-haired with the moustache; a few beards, shaved heads and greys for variety.
const MEN = [
	{ tone: 1, hair: "black", style: "slick", facial: "moustache", iris: 0, brow: 0 },
	{ tone: 4, hair: "black", style: "crop", facial: "beard", iris: 1, brow: 2 },
	{ tone: 0, hair: "brown", style: "fringe", facial: "none", iris: 2, brow: 0 },
	{ tone: 6, hair: "black", style: "buzz", facial: "moustache", iris: 1, brow: 0 },
	{ tone: 2, hair: "ash", style: "slick", facial: "full", iris: 4, brow: 2 },
	{ tone: 3, hair: "darkbrown", style: "mohawk", facial: "stubble", iris: 5, brow: 1 },
	{ tone: 7, hair: "black", style: "bald", facial: "full", iris: 1, brow: 0, fringeSides: true },
	{ tone: 1, hair: "auburn", style: "crop", facial: "moustache", iris: 3, brow: 0 },
];
const WOMEN = [
	{ tone: 0, hair: "black", style: "long", facial: "none", iris: 2, brow: 1 },
	{ tone: 3, hair: "darkbrown", style: "pony", facial: "none", iris: 0, brow: 1 },
	{ tone: 5, hair: "black", style: "bob", facial: "none", iris: 1, brow: 1 },
	{ tone: 1, hair: "blond", style: "long", facial: "none", iris: 3, brow: 1 },
	{ tone: 7, hair: "black", style: "pony", facial: "none", iris: 1, brow: 1 },
	{ tone: 2, hair: "auburn", style: "bob", facial: "none", iris: 4, brow: 1 },
	{ tone: 4, hair: "brown", style: "crop", facial: "none", iris: 5, brow: 1 },
	{ tone: 0, hair: "red", style: "pony", facial: "none", iris: 3, brow: 1 },
];

const made = [];
function make(name, d, recolor) {
	const t = tone(TONES[d.tone]);
	let c = uniform(t, recolor);
	if (!d.fem) c = widen(c);
	paintHead(c, d);
	if (d.after) d.after(c, t);
	// v0.18.8: the six named bosses now wear PlanetMinecraft skins (scratchpad/viltrumite_v0188/pmc/): never overwrite those
	if (!["anissa", "lucan", "vidor", "kregg", "thula", "conquest", "thragg"].includes(name)) c.write(path.join(OUT, name + ".png"));
	made.push([c, !!d.fem]);
}
MEN.forEach((d, i) => make("viltrumite_" + i, { ...d, seed: 100 + i }));
WOMEN.forEach((d, i) => make("viltrumite_" + (8 + i), { ...d, fem: true, seed: 200 + i }));

// ---------------------------------------------------------------- the named ones (original takes)
const lum = p => (p[0] * 0.3 + p[1] * 0.59 + p[2] * 0.11) / 255;
/** White cloth to {@code a}, grey cloth to {@code b}, keeping the shading. */
const cloth = (a, b) => p => { const l = lum(p); return l > 0.78 ? mul(a, 0.8 + 0.2 * (l - 0.78) / 0.22) : mul(b, 0.75 + 0.45 * (l - 0.35)); };
const RED = [160, 22, 30, 255], BLACK = [34, 32, 38, 255], DARK = [58, 60, 70, 255], WHITE = [236, 234, 240, 255], GOLD = [196, 150, 60, 255];
const scar = (pts, col) => pts.map(([f, x, y]) => [f, x, y, col]);

// The scout: the uniform gone dark (the "shadowy individual" behind the rocket), slicked black hair, the moustache.
make("scout", { tone: 2, hair: "black", style: "slick", facial: "moustache", iris: 1, brow: 2, seed: 301 }, cloth(DARK, BLACK));
// Anissa: black long hair, pale, the standard white with black lower half; a red belt line.
make("anissa", { tone: 0, hair: "black", style: "long", facial: "none", iris: 1, brow: 1, fem: true, seed: 302 }, (p, x, y) => {
	const l = lum(p);
	if (l > 0.78) return mul(WHITE, 0.82 + 0.18 * (l - 0.78) / 0.22);
	return mul(BLACK, 0.8 + 0.5 * (l - 0.35));
});
// Lucan and Vidor: the duo. Lucan brown hair and beard with a gold trim; Vidor black hair, darker skin, the moustache and red trim.
const trim = (base, col) => (p, x, y) => { const q = base(p, x, y); return y === 31 && x >= 20 && x < 28 || y === 47 && x >= 20 && x < 28 ? col : q; };
make("lucan", { tone: 2, hair: "brown", style: "crop", facial: "beard", iris: 0, brow: 2, seed: 303 }, trim(cloth(WHITE, DARK), GOLD));
make("vidor", { tone: 5, hair: "black", style: "slick", facial: "moustache", iris: 1, brow: 0, seed: 304 }, trim(cloth(WHITE, DARK), RED));
// Kregg: the brute of a fortified outpost. Shaved head, heavy black beard, a scar down the left eye, a black uniform.
make("kregg", { tone: 3, hair: "black", style: "bald", facial: "full", iris: 1, brow: 2, seed: 305, fringeSides: true,
	marks: scar([["front", 6, 1], ["front", 6, 2], ["front", 5, 4], ["front", 5, 5]], [150, 70, 60, 255]) }, cloth([70, 70, 78, 255], BLACK));
// Thula: airborne, short auburn hair (a crop), olive skin, the white uniform with red.
make("thula", { tone: 3, hair: "auburn", style: "bob", facial: "none", iris: 3, brow: 1, fem: true, seed: 306 }, cloth(WHITE, RED));
// Conquest: old and scarred. White mohawk and beard, one red cybernetic eye, a black uniform with grey plate on the shoulders.
make("conquest", { tone: 1, hair: "white", style: "mohawk", facial: "full", iris: 4, brow: 2, seed: 307,
	marks: [["front", 5, 3, [255, 40, 40, 255]], ["front", 6, 3, [90, 90, 96, 255]], ["front", 5, 2, [90, 90, 96, 255]], ["front", 6, 2, [90, 90, 96, 255]],
		["front", 1, 1, [170, 110, 100, 255]], ["front", 2, 4, [170, 110, 100, 255]], ["front", 1, 5, [170, 110, 100, 255]], ["right", 6, 2, [170, 110, 100, 255]]],
	after: c => { // shoulder plates on the arm overlay tops
		for (const [u, v] of [[44, 32], [36, 48 + 0], [52, 48]]) for (let x = 0; x < 4; x++) for (let y = 0; y < 4; y++) c.set(u + x, v + y, mix([110, 112, 120, 255], [70, 72, 80, 255], hash(x, y, u) * 0.8));
		for (const [u, v] of [[40, 36], [48, 52]]) for (let x = 0; x < 16; x++) for (let y = 0; y < 2; y++) c.set(u + x, v + y, mix([120, 122, 130, 255], [70, 72, 80, 255], y * 0.6));
	} }, cloth([60, 60, 66, 255], BLACK));
// Thragg: the Grand Regent. Black slicked hair, short black beard, the X scar on the brow; black uniform with red.
make("thragg", { tone: 1, hair: "black", style: "slick", facial: "beard", iris: 0, brow: 2, seed: 308,
	marks: scar([["front", 2, 1], ["front", 3, 2], ["front", 4, 2], ["front", 5, 1], ["front", 3, 1], ["front", 4, 1]], [165, 70, 66, 255]) }, cloth(BLACK, RED));

const preview = process.argv[3];
if (preview) sheet(made, 6, 8).write(preview);
console.log("wrote " + made.length + " skins to " + OUT);
