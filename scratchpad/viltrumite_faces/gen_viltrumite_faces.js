// v0.18.8 Viltrumite faces: the regular soldiers and the Scout wear real people's faces and hands from skins found online, on the
// v0.18.7 uniform (the PlanetMinecraft skin "Viltrumite BucketBlob" by Hozaai, scratchpad/viltrumite_v0187/bucketblob_src.png).
//
//   node scratchpad/viltrumite_faces/gen_viltrumite_faces.js [previewPng]
//
// From each source skin (saved in src/, all from The Skindex, minecraftskins.com; page URLs below) the whole head is taken, both
// layers, and the hands: the bottom two rows of each arm plus the arm's bottom face. A hand pixel is copied when the source has skin
// there (close to the face's own skin tone), otherwise it is filled with that tone in the uniform's own hand shading, so the hands
// always match the face. Men are on the wide (4 px) arms, women on the slim (3 px) arms; a source with the other arm width is
// widened or narrowed first so its hands line up.
//
// Writes src/main/resources/assets/projecthero/textures/entity/viltrumite/viltrumite_0..19.png (0..10 men, 11..19 women, see
// ViltrumiteEntity.MEN / VARIANTS) and the Scout's own face on scout.png and on the top-left 64x64 (the player-skin part) of
// boss/scout.png, keeping the rest of both Scout textures (his cape patches, his body) as they are.
const fs = require("fs"), path = require("path");
const { read, Canvas } = require("../viltrumite_v0187/png.js");
const { sheet } = require("../viltrumite_v0187/preview.js");

const root = path.resolve(__dirname, "../..");
const OUT = path.join(root, "src/main/resources/assets/projecthero/textures/entity/viltrumite");
const SRC = path.join(__dirname, "src");
const UNIFORM = read(path.join(root, "scratchpad/viltrumite_v0187/bucketblob_src.png")); // slim arms
const skindex = (slug, id) => `https://www.minecraftskins.com/skin/${id}/${slug}/`;

// Every source skin: file in src/, its page, and options (hat: false drops the head's outer layer where it only adds noise).
const MEN = [
	{ file: "blue--yellow--and-burgundy-fellow-23974313", url: skindex("blue--yellow--and-burgundy-fellow", 23974313) },
	{ file: "business-man-with-mustache-20125915", url: skindex("business-man-with-mustache", 20125915) },
	{ file: "cool-guy-mustache-man-with-gold-chain-and-blue-jeans-and-white-sneakers-23337416", url: skindex("cool-guy-mustache-man-with-gold-chain-and-blue-jeans-and-white-sneakers", 23337416) },
	{ file: "daniel-plainview-24448659", url: skindex("daniel-plainview", 24448659), hat: false },
	{ file: "farmer-dad-24454852", url: skindex("farmer-dad", 24454852) },
	{ file: "man-with-a-mustache-in-a-suit-21454413", url: skindex("man-with-a-mustache-in-a-suit", 21454413) },
	{ file: "man-with-shirt-and-vest-20176429", url: skindex("man-with-shirt-and-vest", 20176429) },
	{ file: "regular-male-teacher-24307005", url: skindex("regular-male-teacher", 24307005) },
	{ file: "simple-professional-with-beard-21494874", url: skindex("simple-professional-with-beard", 21494874) },
	{ file: "smail-yurttanseven-23836322", url: skindex("smail-yurttanseven", 23836322) },
	{ file: "old-man-24366435", url: skindex("old-man", 24366435) },
];
const WOMEN = [
	{ file: "blue-sari-skin-22533318", url: skindex("blue-sari-skin", 22533318) },
	{ file: "business-woman-----20466854", url: skindex("business-woman-----", 20466854) },
	{ file: "cynthia-bush-24402587", url: skindex("cynthia-bush", 24402587) },
	{ file: "edited-doctor-scientist-girl-by-rosebud10new-13306208", url: skindex("edited-doctor-scientist-girl-by-rosebud10new", 13306208) },
	{ file: "business-suit-woman-23997079", url: skindex("business-suit-woman", 23997079) },
	{ file: "physiotherapist---a-superhero--only-real-24428636", url: skindex("physiotherapist---a-superhero--only-real", 24428636) },
	{ file: "summer-winston-24126067", url: skindex("summer-winston", 24126067) },
	{ file: "winter-formal-24485359", url: skindex("winter-formal", 24485359) },
	{ file: "aisyah-new-skin-no-hijab-23551791", url: skindex("aisyah-new-skin-no-hijab", 23551791) },
];
const SCOUT = { file: "superfuzz-t--swift--reporter--24024759", url: skindex("superfuzz-t--swift--reporter-", 24024759) };

// ---------------------------------------------------------------- colour helpers
const mul = (c, k) => [c[0] * k, c[1] * k, c[2] * k, 255];
const dist = (a, b) => Math.hypot(a[0] - b[0], a[1] - b[1], a[2] - b[2]);
const lum = p => p[0] * 0.3 + p[1] * 0.59 + p[2] * 0.11;
const skinLike = p => p[3] > 200 && p[0] >= p[1] && p[1] >= p[2] - 8 && p[0] - p[2] > 18 && p[0] > 55 && p[0] - p[2] < 150;

/** The face's skin tone: the median (by brightness) of the skin-like pixels on the head's front, outer layer over base. */
function faceTone(s) {
	const px = [];
	for (let y = 9; y < 16; y++) for (let x = 8; x < 16; x++) {
		const h = s.get(x + 32, y), p = h[3] > 200 ? h : s.get(x, y);
		if (skinLike(p)) px.push(p);
	}
	if (!px.length) throw new Error("no skin on the face");
	px.sort((a, b) => lum(a) - lum(b));
	return px[Math.floor(px.length * 0.6)];
}

// ---------------------------------------------------------------- arm widths
// The four arm boxes (base right, overlay right, base left, overlay left): u, v of the 16x16 cell.
const ARMS = [[40, 16], [40, 32], [32, 48], [48, 48]];

/** Slim (3 px) arms to classic (4 px): each face's middle column doubled (same as the v0.18.7 widen). */
function widen(src) {
	const c = src.clone();
	for (const [u, v] of ARMS) {
		const old = new Canvas(16, 16);
		old.blit(src, u, v, 16, 16, 0, 0);
		for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) c.set(u + x, v + y, [0, 0, 0, 0]);
		const col = (sx, sy, dx, dy, w, h) => { for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) c.set(u + dx + x, v + dy + y, old.get(sx + x, sy + y)); };
		const w34 = (sx, sy, dx, dy, h) => { for (let y = 0; y < h; y++) [0, 1, 1, 2].forEach((k, i) => c.set(u + dx + i, v + dy + y, old.get(sx + k, sy + y))); };
		w34(4, 0, 4, 0, 4); w34(7, 0, 8, 0, 4); col(0, 4, 0, 4, 4, 12); w34(4, 4, 4, 4, 12); col(7, 4, 8, 4, 4, 12); w34(11, 4, 12, 4, 12);
	}
	return c;
}

/** Classic (4 px) arms to slim (3 px): each face loses its third column. */
function narrow(src) {
	const c = src.clone();
	for (const [u, v] of ARMS) {
		const old = new Canvas(16, 16);
		old.blit(src, u, v, 16, 16, 0, 0);
		for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) c.set(u + x, v + y, [0, 0, 0, 0]);
		const col = (sx, sy, dx, dy, w, h) => { for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) c.set(u + dx + x, v + dy + y, old.get(sx + x, sy + y)); };
		const w43 = (sx, sy, dx, dy, h) => { for (let y = 0; y < h; y++) [0, 1, 3].forEach((k, i) => c.set(u + dx + i, v + dy + y, old.get(sx + k, sy + y))); };
		w43(4, 0, 4, 0, 4); w43(8, 0, 7, 0, 4); col(0, 4, 0, 4, 4, 12); w43(4, 4, 4, 4, 12); col(8, 4, 7, 4, 4, 12); w43(12, 4, 11, 4, 12);
	}
	return c;
}

/** Is a skin's arm slim? (The classic arm's last back column is empty on slim skins.) */
const isSlim = s => s.get(55, 20)[3] === 0 && s.get(55, 26)[3] === 0 && s.get(50, 17)[3] === 0;

// ---------------------------------------------------------------- the uniform's hands
const HAND = { "4e443c": "base", "3a332a": "shade", "1c1c1d": "dark" };
const key = c => c.slice(0, 3).map(v => v.toString(16).padStart(2, "0")).join("");
const inBase = (x, y) => x >= 40 && x < 56 && y >= 16 && y < 32 || x >= 32 && x < 48 && y >= 48 && y < 64;
const inOverlay = (x, y) => x >= 40 && x < 56 && y >= 32 && y < 48 || x >= 48 && x < 64 && y >= 48 && y < 64;
/** Where the uniform's bare hands are, per arm width: base-layer pixel -> shading, and the overlay pixels over them. */
function handMask(wide) {
	const u = wide ? widen(UNIFORM) : UNIFORM;
	const base = [], over = [];
	for (let y = 16; y < 64; y++) for (let x = 32; x < 64; x++) {
		const h = HAND[key(u.get(x, y))];
		if (!h || !u.get(x, y)[3]) continue;
		if (inBase(x, y)) base.push([x, y, h]); else if (inOverlay(x, y)) over.push([x, y]);
	}
	return { uniform: u, base, over };
}
const MASK = { wide: handMask(true), slim: handMask(false) };

// ---------------------------------------------------------------- compositing
function clearHead(c) { for (let y = 0; y < 16; y++) for (let x = 0; x < 64; x++) c.set(x, y, [0, 0, 0, 0]); }

/** {@code body} (a uniform-shaped skin) with the head and the hands of source {@code d}. */
function compose(body, d, wide) {
	let s = read(path.join(SRC, d.file + ".png"));
	if (s.w !== 64 || s.h !== 64) throw new Error(d.file + ": not a 64x64 skin");
	if (isSlim(s) && wide) s = widen(s); else if (!isSlim(s) && !wide) s = narrow(s);
	const c = body.clone();
	clearHead(c);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 64; x++) {
		if (x >= 32 && d.hat === false) continue;
		const p = s.get(x, y);
		if (p[3] > 0) c.set(x, y, x < 32 ? [p[0], p[1], p[2], 255] : p);
	}
	const t = faceTone(s), shade = { base: t, shade: mul(t, 0.86), dark: mul(t, 0.6) };
	const m = MASK[wide ? "wide" : "slim"];
	for (const [x, y, h] of m.base) {
		const p = s.get(x, y);
		c.set(x, y, skinLike(p) && dist(p, t) < 40 ? [p[0], p[1], p[2], 255] : shade[h]);
	}
	for (const [x, y] of m.over) {
		const p = s.get(x, y);
		c.set(x, y, p[3] > 200 && skinLike(p) && dist(p, t) < 40 ? p : [0, 0, 0, 0]);
	}
	return c;
}

fs.mkdirSync(OUT, { recursive: true });
const made = [];
MEN.forEach((d, i) => { const c = compose(MASK.wide.uniform, d, true); c.write(path.join(OUT, "viltrumite_" + i + ".png")); made.push([c, false]); });
WOMEN.forEach((d, i) => { const c = compose(MASK.slim.uniform, d, false); c.write(path.join(OUT, "viltrumite_" + (MEN.length + i) + ".png")); made.push([c, true]); });
// old pool files past the new count (the v0.18.7 pool had 16)
for (let i = MEN.length + WOMEN.length; i < 64; i++) { const f = path.join(OUT, "viltrumite_" + i + ".png"); if (fs.existsSync(f)) fs.unlinkSync(f); }

// The Scout: his own skin (wide) and the boss texture keep their bodies; only the head and hands change. The boss texture's top-left
// 64x64 is the player skin (scratchpad/viltrumite_v0188/gen_viltrumite_boss_models.js), so the same pixels go there.
const scoutFile = path.join(OUT, "scout.png"), bossFile = path.join(OUT, "boss/scout.png");
const scout = compose(read(scoutFile), SCOUT, true);
scout.write(scoutFile);
made.push([scout, false]);
const boss = read(bossFile);
const m = MASK.wide;
const copy = (x, y) => boss.set(x, y, scout.get(x, y));
for (let y = 0; y < 16; y++) for (let x = 0; x < 64; x++) copy(x, y);
for (const [x, y] of m.base) copy(x, y);
for (const [x, y] of m.over) copy(x, y);
boss.write(bossFile);

console.log(`wrote ${MEN.length} men, ${WOMEN.length} women and the Scout`);
if (process.argv[2]) sheet(made, 6, 7).write(process.argv[2]);
