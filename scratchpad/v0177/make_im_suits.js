// v0.17.7 Iron Man suits from PlanetMinecraft skins: every texture (suit, glowmask), the thin skin-tight geos and the offline
// previews, generated from the six untouched originals in scratchpad/v0177/im_skins/. Repeatable:
//
//   node scratchpad/v0177/make_im_suits.js
//
// The user's request: "Use these skins for the iron man suits ... Mark 4 Hydro armour ... just put the glass helmet over the skin
// please". Borrowed skins: they ship publicly like the others (CLAUDE.md); the sources are noted here and in SuperheroArmorVisuals.
//
// Sources (NEVER modified; all 64x64, page model Steve = WIDE 4-pixel arms). planetminecraft.com sits behind a Cloudflare check
// (curl gets a 403), so each file was fetched from inside a real browser tab: the page's Download button link returns the PNG.
//   mark1_original.png             "Iron Man Model 1"            https://www.planetminecraft.com/skin/iron-man-model-1-6258811/
//                                    file https://www.planetminecraft.com/skin/iron-man-model-1-6258811/download/file/17738731/
//   mark3_original.png             "Iron Man Model 4"            https://www.planetminecraft.com/skin/iron-man-model-4/
//                                    file https://www.planetminecraft.com/skin/iron-man-model-4/download/file/18572462/
//   mark4_hydro_original.png       "Iron Man Model 8 - Hydro Armor"
//                                    https://www.planetminecraft.com/skin/iron-man-model-8-hydro-armor/  (file 19463758)
//   mark6_renaissance_original.png "Iron Man Model 16 - Renaissance/Heroes Return Armor"
//                                    https://www.planetminecraft.com/skin/iron-man-model-16-renaissance-heroes-return-armor/  (file 19463770)
//   mark7_centurion_original.png   "Iron Man Model 7 - Silver Centurion Armor"
//                                    https://www.planetminecraft.com/skin/iron-man-model-7-silver-centurion-armor/  (file 19463754)
//   hulkbuster_original.png        "Iron Man Model 13"           https://www.planetminecraft.com/skin/iron-man-model-13/  (file 18572466)
// v0.17.7 skins round 2:
//   mark_v_stealth_original.png    "Iron Man - Model 6 || Stealth Suit" (page title; the URL says model 10), ALEX = SLIM 3-pixel arms
//                                    https://www.planetminecraft.com/skin/iron-man-model-10-marvel-inspired-skin/
//                                    file https://www.planetminecraft.com/skin/iron-man-model-10-marvel-inspired-skin/download/file/12129079/
//                                    (sha256 aa2d9e99...76af0)
//   mark_2_neoclassic_original.png "Iron Man Model 9 - Neo Classic Armor" (Steve)
//                                    https://www.planetminecraft.com/skin/iron-man-model-9-neo-classic-armor/  (file 19463764)
//   mark6_renaissance_original.png: the Mk VI's skin again since v0.18.11 (user's pick).
// v0.17.7 Mk VI / Mk VII round (user asked for it explicitly):
//   mark_2_pentagon_original.png   "Iron Man Model 25 - Pentagon Armor" (Steve)
//                                    https://www.planetminecraft.com/skin/iron-man-model-25-pentagon-armor/  (file 19463778,
//                                    image https://static.planetminecraft.com/files/resource_media/skin/model-25-19463778.png,
//                                    sha256 2a2cf697...1ce2b8). mark_2_neoclassic_original.png is no longer used; kept for history.
// v0.17.7 Mk VIII Space / Mk IX Inferno skins (user picked them explicitly; both Steve = wide arms, checked: arm column 4 painted):
//   mark_vii_deepspace_original.png "Iron Man Model 45 - Deep Space Armor" (Steve)
//                                    https://www.planetminecraft.com/skin/iron-man-model-45-deep-space-armor/  (file 19463811,
//                                    sha256 20ca0bfc...882790). Cream lights: eyes, reactor, soles, four back thrusters, arm sides.
//   mark_9_model42_original.png    "Iron Man Model 42" (Steve; the file is the page's "model-42-revamp")
//                                    https://www.planetminecraft.com/skin/iron-man-model-42-6824167/  (file 19463781,
//                                    sha256 667c26dd...6e8473). Black + gold; pink-cored red lights on the eyes, reactor, body /
//                                    arm / leg sides -- they glow lava-orange (the Mk IX's lights are orange, IronManSuitGlowLayer).
// v0.18.11 Era III (user: "Use this skins for these armours"). Only these, leaving every older suit alone:
//   node scratchpad/v0177/make_im_suits.js --only mark_11,mark_12,mark_14,mark_15
//   mark_11_giantman_original.png   Mk XI Sentinel: "Giant Man (Armored Avengers)" (SLIM arms, widened)
//                                    https://www.planetminecraft.com/skin/captain-italy-marvel-comics/  (file 17680576)
//   mark_12_stealth_original.png    Mk XII Wraith: "Iron Man - Stealth" (Steve)
//                                    https://www.planetminecraft.com/skin/iron-man-stealth-marvel-comics/  (file 15375583)
//   mark_15_model37_original.png    Mk XIV Legion Command (id mark_15): "Iron Man | Model 37" (Steve)
//                                    https://www.planetminecraft.com/skin/iron-man-model-37-comics/  (file 14465683)
//   mark_14 = Mk XIII Starbound: the Mk VIII's Deep Space skin with its reds turned white / silver, its bronze turned orange and its
//   lights amber (user: "take another suit and just change its colours slightly"), starboundRecolour below. All four share geo/mark_2.
// The Mk II (mark_1_v2) has no PMC skin of its own: it is mark1_original.png recoloured into mark3_original.png's golds.
//
// Mapping (the user's names -> the mod's suits; item / suit ids unchanged):
//   "mark 1"                  -> mark_1    (Mk I Cave-Forged)
//   "mark 3"                  -> mark_iii  (Mk III Classic)
//   "Mark 4 Hydro armour"     -> mark_4    (Mk IV Hydro) + a glass dome over the head
//   "mark 6"                  -> mark_2    (Mk VI Suitcase: the mark_2 id has been the Mk VI since the v0.16.7 Era I renames;
//                                           round 2: the Neo Classic skin)
//   "Stealth Armour"          -> mark_v    (Mk V Stealth; round 2, widened to regular arms)
//   "mark 2"                  -> mark_1_v2 (Mk II Golden Avenger; round 2, the Mk I in the Mk III's golds, Mk I rig)
//   "Mark 7 Silver Centurion" -> mark_6    (Mk VII Silver Centurion: the mark_6 id)
//   Mk VIII Space             -> mark_vii  (Deep Space Armor skin; was the LAYERED Era II concept rig)
//   Mk IX Inferno             -> mark_9    ("nether armour": the Model 42 skin; was the LAYERED Era II concept rig)
//   Hulkbuster                -> the Hulkbuster body (textures/armor/hulkbuster_body.png, the player-shaped GeckoLib body at
//                                Hulkbuster scale; its geo already maps every part onto the 64x64 skin layout, both layers)
//
// Writes (src/main/resources/assets/projecthero/):
//   textures/armor/<set>.png             the skin, vanilla layout, both layers, EXACTLY as the skin has them (v0.17.7 round 2, user:
//                                        "use the head model exactly as how it is on the skin" -- the hat layer's front is NEVER
//                                        merged onto the face or cleared any more). Two free head-box corners carry the lifted
//                                        faceplate's own texels: u 56-63, v 0-7 = the face front with the hat front composited over
//                                        it (the plate's front), u 24-31, v 0-7 = the same darkened (its inside / underside).
//                                        Every other unused skin region is cleared (the PMC files carry a few stray texels there). The
//                                        Hydro adds its glass (u 56-63, v 16-31: dome sides, then dome top), translucent light blue
//                                        with a diagonal reflection streak and a brighter rim.
//   textures/armor/<set>_glowmask.png    emissive map (RenderType.eyes, IronManSuitGlowLayer): the skin's own bright texels
//                                        (white / cream, never the gold or silver plating) on the face front, the chest front
//                                        (arc reactor) and the boot soles, plus a 2x2 palm repulsor on each glove's underside
//                                        (not the Mark 1: no repulsors). Battle damage / the build reveal read it as before.
//   geo/<set>.geo.json                   the skin-tight rig (same bones / pivots as before, so the assembly, gantry, sentry doors,
//                                        bracelet wrap and battle damage keep working): base layer 0.05 px over the body, outer layer
//                                        at vanilla's overlay inflation (hat 0.5, jacket / sleeves / trousers 0.25), legs moved 0.1
//                                        px out (GeckoLib draws leg bones at x +/-2, vanilla legs sit at +/-1.9), thigh = leg rows
//                                        0-7, boot = rows 8-11. The helmet is the skin's head exactly: the base head (8x8x8 +0.05,
//                                        all six faces, cube "skin_head") and the hat layer (+0.5, all six faces, "skin_hat") --
//                                        their FRONT faces are the closed face. The faceplate bone is a thin 8 x 8 x 0.5 plate
//                                        (texels from the corners above) that the renderer only draws while H lifts it; the
//                                        helmet's front faces are dropped for exactly that time (SuperheroArmorRenderer). Mark 4: + the
//                                        glass dome cube on the helmet bone (no pauldrons any more).
//   textures/armor/hulkbuster_body.png   the Hulkbuster skin (the old body's small joint-cap palette strip u 56-59, v 16-19 kept,
//   + _glowmask.png                      the forearm / shin "up" caps sample it)
// and the offline previews in docs/screenshots/v0177/ironman_suits/ (flat front / right / back / left on a plain wide and slim
// wearer; slim = each 4-wide arm face squeezed to 3 px, the way the game draws a slim wearer's arms: SuperheroArmorRenderer narrows
// the arm cubes by one pixel, so ONE wide texture serves both and every derived texture -- build reveal, battle damage, glowmask
// -- stays aligned).
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const PNG = require('../pnglib.js');
const preview = require('./skin_preview.js');

const ROOT = path.resolve(__dirname, '..', '..');
const SRC = path.join(__dirname, 'im_skins');
const RES = path.join(ROOT, 'src/main/resources/assets/projecthero');
const SHOTS = path.join(ROOT, process.argv.includes('--only') ? 'docs/screenshots/v0.18.11/iron_man_sentry_age/round2/suits' : 'docs/screenshots/v0177/ironman_suits');
fs.mkdirSync(SHOTS, { recursive: true });

class Img {
	constructor(w, h, px) { this.w = w; this.h = h; this.d = px ? Buffer.from(px) : Buffer.alloc(w * h * 4); }
	get(x, y) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return [0, 0, 0, 0]; const i = (y * this.w + x) * 4; return [this.d[i], this.d[i + 1], this.d[i + 2], this.d[i + 3]]; }
	set(x, y, c) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4; this.d[i] = c[0]; this.d[i + 1] = c[1]; this.d[i + 2] = c[2]; this.d[i + 3] = c[3] === undefined ? 255 : c[3]; }
	clear(x, y) { this.set(x, y, [0, 0, 0, 0]); }
	copy() { return new Img(this.w, this.h, this.d); }
	save(file) { PNG.write(file, this.w, this.h, this.d); console.log('wrote', path.relative(ROOT, file)); }
	asPreview() { return { W: this.w, H: this.h, px: this.d }; }
}
const load = f => { const s = PNG.read(f); if (s.W !== 64 || s.H !== 64) throw new Error(f + ': expected 64x64'); return new Img(s.W, s.H, s.px); };
const inRect = (x, y, [x0, y0, w, h]) => x >= x0 && y >= y0 && x < x0 + w && y < y0 + h;

// v0.17.7 skins round 2 (user: "Stealth Armour model: <Model 10 / 'Model 6 || Stealth Suit'> Make it regular arm player model
// please", "make this skin the mark 6 armour please instead: <Model 9 - Neo Classic Armor>"):
//   mark_v  <- mark_v_stealth_original.png (a SLIM / Alex skin, widened to Steve arms by slimToWide; red lenses / reactor / palms /
//              back thruster lights glow red)
//   mark_2  <- mark_2_neoclassic_original.png (replaces mark6_renaissance_original.png, which stays in im_skins for history)
const SUITS = [
	{ src: 'mark1', set: 'mark_1', palms: false },
	{ src: 'mark3', set: 'mark_iii', palms: true },
	{ src: 'mark4_hydro', set: 'mark_4', palms: true, dome: true },
	// v0.18.11 (user: "use this skin for the mark 6 armour please"): the Renaissance skin (Model 16), was mark_2_pentagon
	{ src: 'mark6_renaissance', set: 'mark_2', palms: true },
	{ src: 'mark7_centurion', set: 'mark_6', palms: true },
	{ src: 'mark_v_stealth', set: 'mark_v', palms: true, slim: true, glow: 'red' },
	// v0.17.7 Mk VIII / Mk IX skins: their lights sit all over the suit (back thrusters, arm / leg / body sides), so the light test runs
	// on the whole skin (anywhere: true) -- only the skins' light colours pass it
	{ src: 'mark_vii_deepspace', set: 'mark_vii', palms: true, anywhere: true },
	{ src: 'mark_9_model42', set: 'mark_9', palms: true, anywhere: true, glow: 'pink' }, // v0.17.7 (user): the skin's own pink-red lights, not lava orange
	// v0.18.11 Era III; geo: false = they share the Mk VI's rig (the same skin rig), see SuperheroArmorVisuals
	{ src: 'mark_11_giantman', set: 'mark_11', palms: true, anywhere: true, slim: true, glow: 'cyan', flatten: true, geo: false },
	{ src: 'mark_12_stealth', set: 'mark_12', palms: true, anywhere: true, glow: 'ember', flatten: true, geo: false },
	{ src: 'mark_vii_deepspace', set: 'mark_14', palms: true, recolour: 'starbound', geo: false },
	{ src: 'mark_15_model37', set: 'mark_15', palms: true, anywhere: true, glow: 'cyan', flatten: true, geo: false },
	// Mk XV Hulkbuster V2: 'Hulkbuster' by Duvain Feynorim, https://www.planetminecraft.com/skin/hulkbuster-4269320/ (used as it is)
	// v0.18.11 Era IV; Mk XVI Extremis: "Iron Man Model 29 - Extremis Armor" (Steve), file 16089742,
	// https://www.planetminecraft.com/skin/iron-man-model-29-extremis-armor/
	{ src: 'mark_16_model29', set: 'mark_16', palms: true, geo: false },
	// Mk XVII Bleeding Edge (user's pick): "Iron Man Model 37 - Bleeding Edge Armor", https://www.planetminecraft.com/skin/iron-man-model-37-bleeding-edge-armor/  (file 19157463)
	{ src: 'mark_17_model37', set: 'mark_17', palms: true, anywhere: true, glow: 'cyan', geo: false },
	// Mk XVIII Endo-Sym: "Iron Man Model 50 - Superior Armor", https://www.planetminecraft.com/skin/iron-man-model-50-superior-armor/  (file 19463793)
	{ src: 'mark_18_model50', set: 'mark_18', palms: true, geo: false, lamp: [[23, 22], [24, 22], [23, 23], [24, 23]] } /* its reactor: too blue for bright() */,
	// Mk XIX Model Prime: "Iron Man Model 51 - Model Prime", https://www.planetminecraft.com/skin/iron-man-model-51-model-prime/  (file 16701901)
	{ src: 'mark_19_model51', set: 'mark_19', palms: true, anywhere: true, glow: 'cyan', geo: false },
	// Mk XX Godkiller (user's pick): "Iron Man Model 63", https://www.planetminecraft.com/skin/iron-man-model-63/  (file 14917818)
	{ src: 'mark_20_model63', set: 'mark_20', palms: true, geo: false },
	{ src: 'hulkbuster_2', set: 'hulkbuster_2', palms: true, anywhere: true, glow: 'hulkbuster', geo: false },
];
const onlyArg = process.argv.indexOf('--only');
const ONLY = onlyArg >= 0 ? new Set(process.argv[onlyArg + 1].split(',')) : null;

// ---------------------------------------------------------------- skin layout
// every region a 64x64 skin actually uses (both layers); anything else is cleared
const USED = (() => {
	const r = [];
	const box = (u, v, w, h, d) => { r.push([u + d, v, 2 * w, d]); r.push([u, v + d, 2 * (w + d), h]); };
	box(0, 0, 8, 8, 8); box(32, 0, 8, 8, 8);        // head, hat
	box(16, 16, 8, 12, 4); box(16, 32, 8, 12, 4);   // body, jacket
	box(40, 16, 4, 12, 4); box(40, 32, 4, 12, 4);   // right arm, sleeve
	box(32, 48, 4, 12, 4); box(48, 48, 4, 12, 4);   // left arm, sleeve
	box(0, 16, 4, 12, 4); box(0, 32, 4, 12, 4);     // right leg, trousers
	box(16, 48, 4, 12, 4); box(0, 48, 4, 12, 4);    // left leg, trousers
	return r;
})();
const used = (x, y) => USED.some(r => inRect(x, y, r));

// ---------------------------------------------------------------- the suit texture
const DOME_SIDE = [56, 16, 8, 8], DOME_TOP = [56, 24, 8, 8];

function suitTexture(src, dome) {
	const t = src.copy();
	const counts = { stray: 0, plateHat: 0 };
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) if (!used(x, y) && t.get(x, y)[3]) { t.clear(x, y); counts.stray++; }
	counts.plateHat = paintPlate(t);
	if (dome) paintDome(t);
	return { t, counts };
}

// the lifted faceplate's own texels (the thin plate is only drawn while H lifts it; closed, the helmet's real face shows)
const PLATE_FRONT = [56, 0], PLATE_BACK = [24, 0];
/**
 * The thin lifted plate's texture, in two free corners of the head box: its front = the face front (u 8-15, v 8-15) with the hat
 * front (u 40-47, v 8-15) composited over it, its back = the same at a quarter brightness (the plate's inside). The skin's own face
 * and hat texels are left exactly as they are. Returns how many hat texels went into the composite.
 */
function paintPlate(t) {
	let n = 0;
	for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) {
		const o = t.get(40 + x, 8 + y), b = t.get(8 + x, 8 + y);
		let c = b;
		if (o[3]) {
			const a = o[3] / 255;
			c = [0, 1, 2].map(i => Math.round(o[i] * a + b[i] * (1 - a))).concat([Math.max(b[3], o[3])]);
			n++;
		}
		t.set(PLATE_FRONT[0] + x, PLATE_FRONT[1] + y, c);
		t.set(PLATE_BACK[0] + x, PLATE_BACK[1] + y, c[3] ? [c[0] * 0.25, c[1] * 0.25, c[2] * 0.3, 255].map(Math.round) : [0, 0, 0, 0]);
	}
	return n;
}

/** The Hydro's glass: light-blue tint, a diagonal reflection streak, a brighter rim; the top a soft highlight. */
function paintDome(t) {
	const [sx, sy] = DOME_SIDE, [tx, ty] = DOME_TOP;
	for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) {
		let c = [150, 205, 245, 64];
		const d = x - y;
		if (d === 2 || d === 3) c = [225, 245, 255, 132];       // reflection streak
		else if (d === 4 && y > 0) c = [200, 232, 255, 96];
		if (y === 0) c = [205, 236, 255, 120];                 // rim
		if (y === 7) c = [120, 175, 215, 104];                 // collar seam
		t.set(sx + x, sy + y, c);
		// top: highlight off-centre toward the front-left
		const r = Math.hypot(x - 2.5, y - 2.5);
		const top = r < 1.6 ? [235, 250, 255, 140] : r < 3 ? [190, 228, 255, 92] : [150, 205, 245, 64];
		t.set(tx + x, ty + y, (x === 0 || y === 0 || x === 7 || y === 7) ? [205, 236, 255, 116] : top);
	}
}

// ---------------------------------------------------------------- glowmask
// where lights may be: the face front on both layers (base u 8-15 and hat u 40-47: a light sits on whichever layer the skin paints
// it), chest front (reactor) on both layers, boot soles, glove undersides (palms) on both layers
// (face: the eye rows v 10-13 only -- the Renaissance skin paints its brow trim and mouth slit white too, which read as teeth lit up)
const GLOW_AREAS = [[8, 10, 8, 4], [40, 10, 8, 4], [20, 20, 8, 12], [20, 36, 8, 12], [8, 16, 4, 4], [24, 48, 4, 4], [8, 32, 4, 4], [8, 48, 4, 4],
	[48, 16, 4, 4], [48, 32, 4, 4], [40, 48, 4, 4], [56, 48, 4, 4]];
const PALMS = [[48, 16], [40, 48]]; // right / left glove underside (base layer), 4x4
const bright = ([r, g, b, a]) => a > 0 && r > 230 && g > 220 && b > 170; // white / cream lenses + reactor, never gold / silver plate

// the Stealth's lights are red (lenses, reactor, soles, palms and two thruster lights on the back): pure-ish red texels, plus the
// body's back face (base + jacket) as an extra light area for it only
const redLight = ([r, g, b, a]) => a > 0 && r >= 150 && g < 60 && b < 60;
const RED_AREAS = [[32, 20, 8, 12], [32, 36, 8, 12]];
const PALM_WHITE = [205, 240, 255, 255], PALM_RED = [235, 40, 30, 255];

/**
 * @param only if given, the texels that may glow (x,y keys) -- the Mk II's lights are exactly the Mk I's, so its gold highlights
 *        (which pass bright()) never light up
 */
// the Mk IX Inferno skin's lights: red rings (255,50,39) round pink cores (255,159,154); they glow LAVA orange (the user's Mk IX rule:
// its lights are orange) -- the ring as molten orange, the core as a hot yellow-orange
const lavaLight = ([r, g, b, a]) => a > 0 && r > 230 && g < 170 && b < 170;
const lavaColour = c => c[1] > 100 ? [255, 196, 110] : [255, 92, 18];
const PALM_LAVA = [255, 150, 50, 255];
const PALM_PINK = [255, 120, 150, 255]; // v0.17.7 (user): Mk IX palms in the skin's pink-red

// v0.18.11 Era III lights: the Sentinel's and Legion Command's cyan-white ones, the Wraith's red ones (its half-clear eye glaze included)
const cyanLight = ([r, g, b, a]) => a > 0 && b >= 235 && g >= 200 && b > r;
const hulkbusterLight = ([r, g, b, a]) => a > 0 && r > 120 && g > 195 && b > 200 && g - r > 12; // eyes, reactor, knees, back lights
const emberLight = ([r, g, b, a]) => a > 0 && r >= 200 && g < 150 && b < 160;
const PALM_AMBER = [255, 160, 64, 255];

/** Half-clear outer texels (eye glaze) blended onto the base below them and made solid: the suit shader has no half-clear pixels. */
function flatten(t) {
	for (const [bu, bv, ou, ov, w, h] of [[0, 0, 32, 0, 32, 16], [16, 16, 16, 32, 24, 16], [40, 16, 40, 32, 16, 16], [32, 48, 48, 48, 16, 16], [0, 16, 0, 32, 16, 16], [16, 48, 0, 48, 16, 16]]) {
		for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
			const o = t.get(ou + x, ov + y), b = t.get(bu + x, bv + y);
			if (o[3] > 0 && o[3] < 255) { const a = o[3] / 255; t.set(ou + x, ov + y, [0, 1, 2].map(i => Math.round(o[i] * a + b[i] * (1 - a))).concat([255])); }
		}
	}
	return t;
}

/** The Mk VIII's skin as the Starbound: reds by brightness onto a slate -> silver -> white ramp, bronze -> orange, gold kept. */
function starboundRecolour(src) {
	const out = src.copy(), lights = new Set();
	const ramp = [[78, 86, 102], [142, 152, 168], [202, 209, 219], [240, 243, 247]];
	const reds = [];
	const isRed = c => { const h = hueOf(c); return h >= 0 && (h < 20 || h > 340) && Math.max(c[0], c[1], c[2]) - Math.min(c[0], c[1], c[2]) > 25; };
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) { const c = src.get(x, y); if (c[3] && used(x, y) && isRed(c)) reds.push(lumOf(c)); }
	const lo = Math.min(...reds), hi = Math.max(...reds);
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const c = src.get(x, y);
		if (!c[3] || !used(x, y)) continue;
		if (bright(c)) {
			lights.add(x + ',' + y);
			const eyes = y >= 8 && y < 16 && x < 64;
			out.set(x, y, eyes ? c : [255, 146, 44, 255]);
		} else if (isRed(c)) {
			const f = (lumOf(c) - lo) / Math.max(1, hi - lo) * 3, i = Math.min(2, Math.floor(f)), k = f - i;
			out.set(x, y, [0, 1, 2].map(j => Math.round(ramp[i][j] + (ramp[i + 1][j] - ramp[i][j]) * k)).concat([c[3]]));
		} else if (hueOf(c) >= 20 && hueOf(c) <= 60 && lumOf(c) < 165) {
			out.set(x, y, [230, 116, 34, c[3]]);
		}
	}
	return { t: out, lights };
}

function glowmask(t, palms, kind, only, anywhere) {
	const g = new Img(64, 64);
	let n = 0;
	const red = kind === 'red', lava = kind === 'lava', pink = kind === 'pink';
	const ember = kind === 'ember', cyan = kind === 'cyan', amber = kind === 'amber';
	const areas = red ? GLOW_AREAS.concat(RED_AREAS) : GLOW_AREAS;
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const c = t.get(x, y);
		const inArea = anywhere ? used(x, y) : areas.some(r => inRect(x, y, r));
		const lit = only ? only.has(x + ',' + y) : inArea && (red ? redLight(c) : ember ? emberLight(c) : cyan ? cyanLight(c) : kind === 'hulkbuster' ? hulkbusterLight(c) : (lava || pink) ? lavaLight(c) : bright(c));
		if (lit) { g.set(x, y, lava ? lavaColour(c).concat([255]) : ember ? [255, 52, 58, 255] : [c[0], c[1], c[2], 255]); n++; }
	}
	if (palms) for (const [u, v] of PALMS) for (let y = 1; y < 3; y++) for (let x = 1; x < 3; x++) { g.set(u + x, v + y, red || ember ? PALM_RED : amber ? PALM_AMBER : lava ? PALM_LAVA : pink ? PALM_PINK : PALM_WHITE); n++; }
	return { g, n };
}

// ---------------------------------------------------------------- slim (Alex) skin -> wide (Steve) arms
// "Make it regular arm player model": every 3-wide arm face (front, back, top, bottom; both layers) becomes 4 wide by duplicating
// its middle column (the edge columns carry the outlines), the 4-deep side faces move to their wide positions unchanged. The suit is
// then an ordinary wide-arm suit: one wide texture, squeezed back to 3 px only on a slim wearer like every other skin suit.
function slimToWide(slim) {
	const wide = slim.copy();
	for (const [u, v] of ARMS) {
		const S = armFaces(u, v, 3), W = armFaces(u, v, 4);
		const cols = {};
		for (const f of Object.keys(S)) cols[f] = readCols(slim, S[f]);
		for (let y = v; y < v + 16; y++) for (let x = u; x < u + 16; x++) wide.clear(x, y);
		for (const f of Object.keys(W)) {
			const [wx, wy] = W[f];
			const c = cols[f];
			const out = (f === 'right' || f === 'left') ? c : [c[0], c[1], c[1], c[2]];
			out.forEach((col, x) => col.forEach((px, y) => wide.set(wx + x, wy + y, px)));
		}
	}
	return wide;
}

// ---------------------------------------------------------------- the Mk II: the Mk I recoloured in the Mk III's golds
// User: "make the mark 2 armour have the same armour model as the mark 1 armour but have it made of the same golds as the mark 3
// armour please". Same rig and texel layout as the Mk I (mark_1_v2 shares geo/mark_1); its texture is the Mk I skin with every
// grey / scrap texel moved onto the Mk III skin's gold ramp by RANK of luminance (the Mk I's darkest greys -> the Mk III's deepest
// gold / bronze, its mid greys -> gold, its highlights -> the brightest gold), so the rivets, seams and scrap detail keep exactly
// their light / dark pattern. Kept as they are: the black eye slits (eye rows of both face layers, luminance < 40) and the Mk I's
// lights (its glowmask texels: the reactor), which stay the Mk II's only lights.
const hueOf = ([r, g, b]) => { const mx = Math.max(r, g, b), mn = Math.min(r, g, b), d = mx - mn; if (!d) return -1; let h = mx === r ? 60 * (((g - b) / d) % 6) : mx === g ? 60 * ((b - r) / d + 2) : 60 * ((r - g) / d + 4); return h < 0 ? h + 360 : h; };
const lumOf = c => 0.3 * c[0] + 0.59 * c[1] + 0.11 * c[2];
function goldRecolour(mk1, mk3, mk1Lights) {
	// the Mk III's golds: saturated texels of hue 28-55 degrees on the used skin, sorted dark -> bright
	const golds = [];
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const c = mk3.get(x, y);
		if (!c[3] || !used(x, y)) continue;
		const h = hueOf(c), mx = Math.max(c[0], c[1], c[2]), mn = Math.min(c[0], c[1], c[2]);
		if (h >= 28 && h <= 55 && mx - mn >= 30) golds.push(c);
	}
	golds.sort((a, b) => lumOf(a) - lumOf(b));
	// smoothed ramp: 24 steps, each the mean of its slice of the sorted golds
	const STEPS = 24, ramp = [];
	for (let i = 0; i < STEPS; i++) {
		const a = Math.floor(i * golds.length / STEPS), b = Math.max(a + 1, Math.floor((i + 1) * golds.length / STEPS));
		const s = [0, 0, 0];
		for (let k = a; k < b; k++) for (let j = 0; j < 3; j++) s[j] += golds[k][j];
		ramp.push(s.map(v => v / (b - a)));
	}
	const eye = (x, y) => (inRect(x, y, [8, 10, 8, 4]) || inRect(x, y, [40, 10, 8, 4]));
	const keep = (x, y, c) => mk1Lights.has(x + ',' + y) || (eye(x, y) && lumOf(c) < 40);
	// ranks of the Mk I's luminances (ties share their mid rank)
	const lums = [];
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) { const c = mk1.get(x, y); if (c[3] && used(x, y) && !keep(x, y, c)) lums.push(lumOf(c)); }
	lums.sort((a, b) => a - b);
	const rank = L => { let lo = 0, hi = lums.length; while (lo < hi) { const m = (lo + hi) >> 1; if (lums[m] < L) lo = m + 1; else hi = m; } let e = lo; while (e < lums.length && lums[e] === L) e++; return ((lo + e - 1) / 2) / Math.max(1, lums.length - 1); };
	const at = q => { const f = q * (STEPS - 1), i = Math.min(STEPS - 2, Math.floor(f)), t = f - i; return ramp[i].map((v, j) => v + (ramp[i + 1][j] - v) * t); };
	const out = mk1.copy();
	let n = 0;
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const c = mk1.get(x, y);
		if (!c[3] || !used(x, y) || keep(x, y, c)) continue;
		const g = at(rank(lumOf(c)));
		out.set(x, y, [Math.round(g[0]), Math.round(g[1]), Math.round(g[2]), c[3]]);
		n++;
	}
	return { t: out, recoloured: n, golds: golds.length };
}

// ---------------------------------------------------------------- the skin-tight geo
const BASE = 0.05, OUTER = 0.25, HAT = 0.5, LEG_OUT = 0.1;
const faces = (u, v, w, h, d, which) => {
	const all = { east: [u, v + d, d, h], north: [u + d, v + d, w, h], west: [u + d + w, v + d, d, h], south: [u + d + w + d, v + d, w, h], up: [u + d, v, w, d], down: [u + d + w, v, w, d] };
	const o = {};
	for (const f of which) o[f] = { uv: [all[f][0], all[f][1]], uv_size: [all[f][2], all[f][3]] };
	return o;
};
const r4 = n => Math.round(n * 10000) / 10000;

function legCubes(right, base) {
	// leg box (vanilla) x -4..0 (right) / 0..4 (left), moved LEG_OUT outward; thigh = rows 0-7 (y 4..12), boot = rows 8-11 (y 0..4)
	const g = base ? BASE : OUTER;
	const x0 = right ? -4 - LEG_OUT : LEG_OUT;
	const [u, v] = right ? (base ? [0, 16] : [0, 32]) : (base ? [16, 48] : [0, 48]);
	const side = (row0, rows) => {
		const d = 4, w = 4;
		return {
			east: { uv: [u, v + d + row0], uv_size: [d, rows] }, north: { uv: [u + d, v + d + row0], uv_size: [w, rows] },
			west: { uv: [u + d + w, v + d + row0], uv_size: [d, rows] }, south: { uv: [u + d + w + d, v + d + row0], uv_size: [w, rows] },
		};
	};
	const thigh = { origin: [r4(x0 - g), 4, r4(-2 - g)], size: [r4(4 + 2 * g), r4(8 + g), r4(4 + 2 * g)], uv: { ...side(0, 8), up: { uv: [u + 4, v], uv_size: [4, 4] } } };
	const boot = { origin: [r4(x0 - g), r4(-g), r4(-2 - g)], size: [r4(4 + 2 * g), r4(4 + g), r4(4 + 2 * g)], uv: { ...side(8, 4), down: { uv: [u + 8, v], uv_size: [4, 4] } } };
	return { thigh, boot };
}

function skinRig(oldGeo, set, dome) {
	const geo = JSON.parse(JSON.stringify(oldGeo));
	const m = geo['minecraft:geometry'][0];
	m.description.identifier = 'geometry.' + set;
	const cubes = {
		// v0.17.7 round 2 (user: "use the head model exactly as how it is on the skin"): the skin's head, all six faces of both
		// layers -- the FRONT faces are the closed face, the hat layer's raised detail included. Named "skin_*": the build reveal
		// (IronManAssemblyReveal.collect) times their front texels with the faceplate, so the face still goes on last.
		helmet: [
			{ name: 'skin_head', origin: [-4, 24, -4], size: [8, 8, 8], inflate: BASE, uv: faces(0, 0, 8, 8, 8, ['north', 'east', 'west', 'south', 'up', 'down']) },
			{ name: 'skin_hat', origin: [-4, 24, -4], size: [8, 8, 8], inflate: HAT, uv: faces(32, 0, 8, 8, 8, ['north', 'east', 'west', 'south', 'up', 'down']) },
		],
		// the LIFTED faceplate only (the renderer draws it only while H lifts it, and drops the helmet's front faces for exactly
		// that time): one thin solid 8 x 8 x 0.5 plate -- head-sized, never bigger -- whose top-front edge is the shared hinge
		// (IronManFaceplateLook.HINGE: y 32.1, z -4.92), front = face + hat front composited, back = its dark inside; east (the
		// wearer's right, like the head's east face u 0-7) = the face's left texel column, west = its right one
		faceplate: [{ origin: [-4, 24.1, -4.92], size: [8, 8, 0.5], uv: {
			north: { uv: PLATE_FRONT, uv_size: [8, 8] }, south: { uv: PLATE_BACK, uv_size: [8, 8] },
			east: { uv: PLATE_FRONT, uv_size: [1, 8] }, west: { uv: [PLATE_FRONT[0] + 7, PLATE_FRONT[1]], uv_size: [1, 8] },
			up: { uv: PLATE_FRONT, uv_size: [8, 1] }, down: { uv: [PLATE_FRONT[0], PLATE_FRONT[1] + 7], uv_size: [8, 1] } } }],
		chest: [{ origin: [-4, 12, -2], size: [8, 12, 4], inflate: BASE, uv: [16, 16] }, { origin: [-4, 12, -2], size: [8, 12, 4], inflate: OUTER, uv: [16, 32] }],
		right_upper_arm: [{ origin: [-8, 12, -2], size: [4, 12, 4], inflate: BASE, uv: [40, 16] }, { origin: [-8, 12, -2], size: [4, 12, 4], inflate: OUTER, uv: [40, 32] }],
		left_upper_arm: [{ origin: [4, 12, -2], size: [4, 12, 4], inflate: BASE, uv: [32, 48] }, { origin: [4, 12, -2], size: [4, 12, 4], inflate: OUTER, uv: [48, 48] }],
	};
	for (const right of [true, false]) {
		const b = legCubes(right, true), o = legCubes(right, false);
		cubes[(right ? 'right' : 'left') + '_thigh'] = [b.thigh, o.thigh];
		cubes[(right ? 'right' : 'left') + '_boot'] = [b.boot, o.boot];
	}
	if (dome) {
		// the Hydro's glass helmet: a translucent box a half pixel clear of the hat layer, open at the neck (no down face). On the
		// helmet bone (its front goes with the faceplate's front when H lifts it); named glass_dome so every build puts it on LAST
		// (the Stark Gantry lowers it on as its own part after the faceplate -- GantryTimeline.DOME).
		const side = { uv: [DOME_SIDE[0], DOME_SIDE[1]], uv_size: [8, 8] };
		cubes.helmet.push({ name: 'glass_dome', origin: [-5, 23.4, -5], size: [10, 9.6, 10], uv: { north: side, east: side, west: side, south: side,
			up: { uv: [DOME_TOP[0], DOME_TOP[1]], uv_size: [8, 8] } } });
	}
	for (const b of m.bones) {
		if (cubes[b.name]) b.cubes = cubes[b.name];
		else delete b.cubes; // nothing but the skin model (the old Hydro pauldrons go)
		if (b.name === 'faceplate') b.pivot = [0, 32.1, -4.92];
	}
	return geo;
}

// ---------------------------------------------------------------- previews
const rgbDiff = (a, b) => { if (!a[3] && !b[3]) return 0; if (!a[3] || !b[3]) return 400; return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]); };
const ARMS = [[40, 16], [40, 32], [32, 48], [48, 48]];
function armFaces(u, v, w) { const d = 4, h = 12; return { top: [u + d, v, w, d], bottom: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + d + w + d, v + d, w, h] }; }
function readCols(img, [fx, fy, fw, fh]) { const cols = []; for (let x = 0; x < fw; x++) { const col = []; for (let y = 0; y < fh; y++) col.push(img.get(fx + x, fy + y)); cols.push(col); } return cols; }
/** Preview only: a wide skin as a slim one (each 4-wide arm face loses its most-alike middle column). */
function wideToSlim(wide) {
	const slim = wide.copy();
	for (const [u, v] of ARMS) {
		const W = armFaces(u, v, 4), S = armFaces(u, v, 3);
		const cols = {};
		for (const f of Object.keys(W)) cols[f] = readCols(wide, W[f]);
		let drop = 1, best = Infinity;
		for (const c of [1, 2]) {
			let cost = 0;
			for (let y = 0; y < 12; y++) cost += Math.min(rgbDiff(cols.front[c][y], cols.front[c - 1][y]), rgbDiff(cols.front[c][y], cols.front[c + 1][y]));
			if (cost < best) { best = cost; drop = c; }
		}
		for (let y = v; y < v + 16; y++) for (let x = u; x < u + 16; x++) slim.clear(x, y);
		for (const f of Object.keys(S)) {
			const [sx, sy] = S[f];
			const keep = (f === 'right' || f === 'left') ? cols[f] : cols[f].filter((_, i) => i !== drop);
			keep.forEach((col, x) => col.forEach((c, y) => slim.set(sx + x, sy + y, c)));
		}
	}
	return slim;
}
function testSkin() {
	const img = new Img(64, 64);
	const fc = (u, v, w, h, d) => ({ top: [u + d, v, w, d], bottom: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + d + w + d, v + d, w, h] });
	const P = { head: fc(0, 0, 8, 8, 8), body: fc(16, 16, 8, 12, 4), rightArm: fc(40, 16, 4, 12, 4), leftArm: fc(32, 48, 4, 12, 4), rightLeg: fc(0, 16, 4, 12, 4), leftLeg: fc(16, 48, 4, 12, 4) };
	const SKIN = [0xd6, 0xa6, 0x82], SHIRT = [0x7a, 0x7a, 0x7a], HAIR = [0x5a, 0x3c, 0x22], PANTS = [0x3a, 0x4a, 0x6a];
	for (const [name, part] of Object.entries(P)) for (const [f, [u, v, w, h]] of Object.entries(part)) for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
		const c = name === 'head' ? (y < 2 || f === 'back' || f === 'top' ? HAIR : SKIN) : name.includes('Leg') ? PANTS : name.includes('Arm') && y >= 8 ? SKIN : SHIRT;
		img.set(u + x, v + y, c);
	}
	return img;
}
/** The glowmask lit on a darkened copy of the suit (what the eyes / reactor / palms look like at night). */
function nightView(t, g) {
	const o = t.copy();
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const c = o.get(x, y), l = g.get(x, y);
		if (!c[3]) continue;
		o.set(x, y, l[3] ? [l[0], l[1], l[2], 255] : [c[0] * 0.25, c[1] * 0.25, c[2] * 0.3, c[3]].map(Math.round));
	}
	return o;
}

// ---------------------------------------------------------------- run
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'im_suits_'));
const wearerWide = testSkin(), wearerSlim = wideToSlim(testSkin());
wearerWide.save(path.join(tmp, 'wearer_wide.png'));
wearerSlim.save(path.join(tmp, 'wearer_slim.png'));
const report = {};
const sheetWide = [], sheetSlim = [], sheetNight = [];
let mk1Lights = new Set();
const litTexels = g => { const o = {}; for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) if (g.get(x, y)[3]) o[x + ',' + y] = 1; return o; };
for (const s of SUITS) {
	if (ONLY && !ONLY.has(s.set)) continue;
	const original = load(path.join(SRC, s.src + '_original.png'));
	let src = s.slim ? slimToWide(original) : original, lights = null;
	if (s.flatten) src = flatten(src.copy());
	if (s.recolour) ({ t: src, lights } = starboundRecolour(src));
	const { t, counts } = suitTexture(src, !!s.dome);
	const { g, n } = glowmask(t, s.palms, s.recolour ? 'amber' : s.glow, lights, !!s.anywhere);
	if (s.set === 'mark_1') mk1Lights = new Set(Object.keys(litTexels(g)));
	t.save(path.join(RES, 'textures/armor', s.set + '.png'));
	for (const [x, y] of s.lamp || []) g.set(x, y, t.get(x, y));
	g.save(path.join(RES, 'textures/armor', s.set + '_glowmask.png'));
	if (s.geo !== false) {
	const geoFile = path.join(RES, 'geo', s.set + '.geo.json');
	const geo = skinRig(JSON.parse(fs.readFileSync(geoFile, 'utf8')), s.set, !!s.dome);
	fs.writeFileSync(geoFile, (JSON.stringify(geo, null, '\t') + '\n').replace(/\r?\n/g, '\r\n')); // the geos are CRLF
	console.log('wrote', path.relative(ROOT, geoFile));
	}
	report[s.set] = { ...counts, glow: n };
	sheetWide.push(t.asPreview());
	sheetSlim.push(wideToSlim(t).asPreview());
	sheetNight.push(nightView(t, g).asPreview());
	if (s.slim) preview.render([original.asPreview()], path.join(SHOTS, s.set + '_original_slim.png'), { slim: true });
	preview.render([src.asPreview(), t.asPreview()], path.join(SHOTS, s.set + '_original_vs_suit.png'));
}
// the Mk II Golden Avenger (mark_1_v2) wears the Mk I rig (geo/mark_1, same texel layout); its texture = the Mk I skin recoloured
// into the Mk III skin's golds (goldRecolour), its lights = the Mk I's lights + the palm repulsors (it fires them)
if (!ONLY) {
	const mk1 = load(path.join(SRC, 'mark1_original.png')), mk3 = load(path.join(SRC, 'mark3_original.png'));
	const { t: gold, recoloured, golds } = goldRecolour(mk1, mk3, mk1Lights);
	const { t, counts } = suitTexture(gold, false);
	const { g, n } = glowmask(t, true, null, mk1Lights);
	t.save(path.join(RES, 'textures/armor/mark_1_v2.png'));
	g.save(path.join(RES, 'textures/armor/mark_1_v2_glowmask.png'));
	report.mark_1_v2 = { ...counts, recoloured, golds, glow: n };
	sheetWide.push(t.asPreview());
	sheetSlim.push(wideToSlim(t).asPreview());
	sheetNight.push(nightView(t, g).asPreview());
	preview.render([mk1.asPreview(), t.asPreview(), mk3.asPreview()], path.join(SHOTS, 'mark_1_v2_mk1_gold_mk3.png'));
}
preview.render(sheetWide, path.join(SHOTS, (ONLY ? 'era3_' : '') + 'suits_on_wide_wearer.png'), { underlay: path.join(tmp, 'wearer_wide.png') });
preview.render(sheetSlim, path.join(SHOTS, (ONLY ? 'era3_' : '') + 'suits_on_slim_wearer.png'), { slim: true, underlay: path.join(tmp, 'wearer_slim.png') });
preview.render(sheetNight, path.join(SHOTS, (ONLY ? 'era3_' : '') + 'suits_glow_at_night.png'));

// ---------------------------------------------------------------- the Hulkbuster body
if (!ONLY) {
	const src = load(path.join(SRC, 'hulkbuster_original.png'));
	const bodyFile = path.join(RES, 'textures/armor/hulkbuster_body.png');
	const old = load(bodyFile);
	const t = src.copy();
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) if (!used(x, y)) t.clear(x, y);
	// the joint-cap palette strip the body's forearm / shin "up" faces sample (u 56-59, v 16-19)
	for (let y = 16; y < 20; y++) for (let x = 56; x < 60; x++) t.set(x, y, old.get(x, y));
	// the body draws BOTH layers (base cubes + an outer shell per segment), so the hat front stays where it is; its face front
	// lights come from either layer
	const g = new Img(64, 64);
	let n = 0;
	const areas = GLOW_AREAS;
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const c = t.get(x, y);
		if (areas.some(r => inRect(x, y, r)) && bright(c)) { g.set(x, y, [c[0], c[1], c[2], 255]); n++; }
	}
	for (const [u, v] of PALMS) for (let y = 1; y < 3; y++) for (let x = 1; x < 3; x++) { g.set(u + x, v + y, [205, 240, 255, 255]); n++; }
	t.save(bodyFile);
	g.save(path.join(RES, 'textures/armor/hulkbuster_body_glowmask.png'));
	report.hulkbuster_body = { glow: n };
	preview.render([src.asPreview(), t.asPreview(), nightView(t, g).asPreview()], path.join(SHOTS, 'hulkbuster_original_suit_night.png'));
}
fs.rmSync(tmp, { recursive: true, force: true });
console.log(JSON.stringify(report));
// v0.18.11: no helmet crown hanging loose over the head
require('child_process').execFileSync(process.execPath, [path.join(__dirname, '..', 'v01811', 'lay_crown.js')], { stdio: 'inherit' });
// v0.17.7: the item icons follow the textures (cut from them, im_suit_icons.js)
require('child_process').execFileSync(process.execPath, [path.join(__dirname, 'im_suit_icons.js'), ...(ONLY ? ['--only', [...ONLY].join(',')] : [])], { stdio: 'inherit' });
