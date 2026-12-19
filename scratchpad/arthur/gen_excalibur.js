// v0.18.5 Excalibur: the 3D sword after the user's reference art (cream-white blade with an engraved inscription, a navy panel
// with a gold frame and cross at the base of the blade, a wide gold crossguard rising outward with a navy inlay line, a navy
// grip and a gold pommel). Writes:
//   models/item/excalibur.json            3D (hands, ground, frames); overrides to excalibur_air while Invisible Air is up
//   models/item/excalibur_air.json        the same shape on the 5%-alpha colourless atlas (drawn without the alpha cut-off by
//                                         ExcaliburItemRenderMixin, so it really shows at 5%)
//   models/item/excalibur_icon.json       flat icon for the GUI (rendered from the 3D model, 32x32)
//   models/item/excalibur_air_icon.json   the icon, colourless and faded (still findable in the inventory)
//   textures/item/excalibur_3d.png, excalibur_air_3d.png, excalibur.png, excalibur_air.png
// The model is built upright along +Y (grip down, tip up); the display transforms add the -45 degree turn onto the sprite
// diagonal. Usage (repo root): node scratchpad/arthur/gen_excalibur.js
const fs = require('fs');
const path = require('path');
const png = require('../pnglib.js');
const A = path.join(__dirname, '../../src/main/resources/assets/projecthero/');

// ------------------------------------------------------------------ atlas (128x128; 1 uv unit = 8 px)
const TW = 128, TH = 128;
const atlas = Buffer.alloc(TW * TH * 4);
const put = (x, y, c, a = 255) => { const i = (y * TW + x) * 4; atlas[i] = c[0]; atlas[i + 1] = c[1]; atlas[i + 2] = c[2]; atlas[i + 3] = a; };
const lerp = (a, b, t) => a.map((v, k) => Math.round(v + (b[k] - v) * Math.max(0, Math.min(1, t))));
const fill = (x0, y0, x1, y1, f) => { for (let y = y0; y < y1; y++) for (let x = x0; x < x1; x++) put(x, y, f((x - x0 + 0.5) / (x1 - x0), (y - y0 + 0.5) / (y1 - y0), x - x0, y - y0)); };
// a tiny deterministic noise so the flat colours aren't dead
const hash = (x, y) => { let h = (x * 374761393 + y * 668265263) | 0; h = (h ^ (h >>> 13)) * 1274126177; return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };
const grain = (c, x, y, k) => c.map(v => Math.max(0, Math.min(255, Math.round(v + (hash(x, y) - 0.5) * k))));

const R = {
	bladeF: [0, 0, 24, 128], bladeB: [24, 0, 48, 128], edge: [48, 0, 56, 128], ridge: [56, 0, 60, 128],
	panelF: [64, 0, 88, 40], panelB: [88, 0, 112, 40], gold: [64, 40, 96, 56], navy: [96, 40, 112, 56], goldSide: [112, 40, 128, 56],
	guard: [64, 56, 128, 72], tipEdge: [60, 0, 64, 128],
};

// blade: v = 0 at the base (bottom row), 1 at the tip
const CREAM = [244, 241, 230], CREAM_MID = [228, 225, 214], BEVEL = [200, 201, 198], EDGE_HI = [246, 247, 250], RIDGE = [255, 253, 246];
const WARM = [238, 224, 182];
function bladeCol(u, v, x, y) {
	const d = Math.abs(u - 0.5) * 2;
	let c;
	if (d < 0.12) c = RIDGE;
	else if (d < 0.74) c = lerp(CREAM, CREAM_MID, (d - 0.12) / 0.62);
	else if (d < 0.9) c = lerp(CREAM_MID, BEVEL, (d - 0.74) / 0.16);
	else c = EDGE_HI;
	if (v < 0.2) c = lerp(c, WARM, (0.2 - v) / 0.2 * 0.35); // the faint gold sheen near the hilt
	return grain(c, x, y, 5);
}
// the inscription: five glyphs stacked up the blade just above the panel (strokes on a 7x5 grid)
const GLYPHS = [
	['#####', '..#..', '.###.', '#...#', '.....', '##.##', '..#..'],
	['#...#', '#.#.#', '.#.#.', '..#..', '.#.#.', '#...#', '.....'],
	['.###.', '#....', '.##..', '...#.', '####.', '.....', '#.#.#'],
	['..#..', '.#.#.', '#####', '..#..', '..#..', '.###.', '.....'],
	['#..##', '#.#..', '##...', '#.#..', '#..##', '.....', '.###.'],
];
const RUNE = [168, 146, 104];
function paintBlade(reg, mirror) {
	const [x0, y0, x1, y1] = reg;
	fill(x0, y0, x1, y1, (u, v, x, y) => bladeCol(u, 1 - v, x0 + x, y));
	// runes: rows counted up from the base; the panel hides the first ~0.4/22.4 of the blade
	let row = y1 - 1 - 7;
	for (const g of GLYPHS) {
		for (let gy = 0; gy < 7; gy++) for (let gx = 0; gx < 5; gx++) {
			if (g[6 - gy][mirror ? 4 - gx : gx] !== '#') continue;
			put(x0 + 10 + gx, row - gy, grain(RUNE, gx, gy, 10));
		}
		row -= 9;
	}
}
paintBlade(R.bladeF, false);
paintBlade(R.bladeB, true);
fill(...R.edge, (u, v, x, y) => grain(lerp([236, 238, 242], [214, 216, 222], u), x, y, 6));
fill(...R.tipEdge, (u, v, x, y) => grain([240, 241, 244], x, y, 4));
fill(...R.ridge, (u, v, x, y) => grain(RIDGE, x, y, 3));

// gold: top highlight to a deep shadow
const G_HI = [253, 238, 166], G_MID = [228, 197, 102], G_LO = [168, 132, 52], NAVY = [34, 44, 116], NAVY_HI = [66, 82, 168], NAVY_LO = [22, 28, 80];
const goldAt = (t) => t < 0.35 ? lerp(G_HI, G_MID, t / 0.35) : lerp(G_MID, G_LO, (t - 0.35) / 0.65);
fill(...R.gold, (u, v, x, y) => grain(goldAt(v), x, y, 8));
fill(...R.goldSide, (u, v, x, y) => grain(lerp(G_MID, G_LO, 0.5 + 0.4 * v), x, y, 8));
// guard arms: gold with the navy inlay line along the middle, a highlight above it
fill(...R.guard, (u, v, x, y) => {
	if (y === 7 || y === 8) return grain(u > 0.08 && u < 0.92 ? NAVY_LO : G_LO, x, y, 6);
	if (y === 6) return grain(G_LO, x, y, 6);
	return grain(goldAt(v), x, y, 8);
});
// grip: navy wrapped in diagonal bands, lit from the left
fill(...R.navy, (u, v, x, y) => {
	let c = lerp(NAVY_HI, NAVY, u * 1.6);
	if ((x + y) % 5 === 0) c = NAVY_LO;
	return grain(c, x, y, 6);
});
// the panel at the base of the blade: navy field under a pointed gold arch, gold frame, the gold cross-sword emblem
function paintPanel(reg) {
	const [x0, y0, x1, y1] = reg;
	const w = x1 - x0, h = y1 - y0, cx = (w - 1) / 2;
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
		const dx = Math.abs(x - cx);
		const arch = 3 + dx * 0.55; // the navy field's top: a pointed arch
		const inField = x >= 2 && x < w - 2 && y < h - 2 && y >= arch;
		let c;
		if (!inField) {
			c = goldAt(Math.min(1, 0.2 + 0.6 * (y / h)));
			if (x >= 2 && x < w - 2 && y < h - 2 && y >= arch - 1) c = G_LO; // the frame's inner line
		} else {
			c = lerp(NAVY_HI, NAVY, Math.min(1, (y - arch) / 14 + dx / w));
		}
		// emblem: spike pointing up, a flared crossbar, a diamond below
		const spikeTop = 7, barTop = 19;
		if (y >= spikeTop && y < spikeTop + 7 && dx <= (y - spikeTop) * 0.35 + 0.2) c = G_HI;
		if (y >= spikeTop + 7 && y < 31 && dx <= 1) c = y < 21 ? G_HI : G_MID;
		if (y >= barTop && y < barTop + 3 && dx <= 7) c = G_MID;
		if ((y === barTop - 1 || y === barTop + 3) && dx >= 6 && dx <= 7) c = G_MID; // flared ends
		if (Math.abs(x - cx) + Math.abs(y - 33) <= 3) c = G_HI;
		put(x0 + x, y0 + y, grain(c, x, y, 6));
	}
}
paintPanel(R.panelF);
paintPanel(R.panelB);

// ------------------------------------------------------------------ geometry (sword coordinates: guard centre at y 0)
const Y0 = -0.5; // where the guard sits in the model (puts the grip where the sprite's grip was)
const C = 8; // x / z centre
const els = [];
const uvOf = (reg, sub) => {
	// sub: [s0, t0, s1, t1] fractions of the region (default the whole region)
	const [x0, y0, x1, y1] = reg;
	const [s0, t0, s1, t1] = sub || [0, 0, 1, 1];
	return [x0 + (x1 - x0) * s0, y0 + (y1 - y0) * t0, x0 + (x1 - x0) * s1, y0 + (y1 - y0) * t1].map(q => +(q / 8).toFixed(4));
};
const fx = (n) => +n.toFixed(4);
function box(x0, y0, x1, y1, z0, z1, faces, rot) {
	const e = { from: [fx(x0), fx(y0 + Y0), fx(z0)], to: [fx(x1), fx(y1 + Y0), fx(z1)], faces: {} };
	for (const [dir, f] of Object.entries(faces)) {
		e.faces[dir] = { uv: uvOf(f[0], f[1]), texture: '#sword' };
	}
	if (rot) e.rotation = { origin: [fx(rot.o[0]), fx(rot.o[1] + Y0), fx(rot.o[2])], axis: rot.axis || 'z', angle: rot.angle, rescale: false };
	els.push(e);
}
const all = (reg, sub) => ({ north: [reg, sub], south: [reg, sub], east: [reg, sub], west: [reg, sub], up: [reg, sub], down: [reg, sub] });

// pommel, grip
box(C - 0.4, -6.15, C + 0.4, -5.9, C - 0.4, C + 0.4, all(R.goldSide));
box(C - 0.68, -5.9, C + 0.68, -5.3, C - 0.68, C + 0.68, all(R.gold));
box(C - 0.8, -5.3, C + 0.8, -5.0, C - 0.8, C + 0.8, all(R.gold, [0, 0.2, 1, 0.5]));
box(C - 0.7, -5.0, C + 0.7, -3.0, C - 0.7, C + 0.7, all(R.navy));
box(C - 0.58, -3.0, C + 0.58, -0.7, C - 0.58, C + 0.58, all(R.navy));
box(C - 0.75, -0.95, C + 0.75, -0.5, C - 0.75, C + 0.75, all(R.gold, [0, 0, 1, 0.4]));
// crossguard: a centre block and two arms rising outward 22.5 degrees, ends cut square
box(C - 2.0, -0.5, C + 2.0, 0.5, C - 0.8, C + 0.8, { north: [R.gold], south: [R.gold], up: [R.gold, [0, 0, 1, 0.3]], down: [R.goldSide] });
box(C + 1.9, -0.45, C + 5.3, 0.45, C - 0.7, C + 0.7, { north: [R.guard], south: [R.guard], up: [R.gold, [0, 0, 1, 0.3]], down: [R.goldSide], east: [R.goldSide] },
	{ o: [C + 1.9, 0, C], angle: 22.5 });
box(C - 5.3, -0.45, C - 1.9, 0.45, C - 0.7, C + 0.7, { north: [R.guard, [1, 0, 0, 1]], south: [R.guard, [1, 0, 0, 1]], up: [R.gold, [0, 0, 1, 0.3]], down: [R.goldSide], west: [R.goldSide] },
	{ o: [C - 1.9, 0, C], angle: -22.5 });
// the panel: gold lip, the navy/gold plate, a pointed crown and two horns leaning out at the top
box(C - 1.8, 0.5, C + 1.8, 0.95, C - 0.55, C + 0.55, all(R.gold, [0, 0.1, 1, 0.5]));
box(C - 1.6, 0.95, C + 1.6, 6.35, C - 0.45, C + 0.45, {
	south: [R.panelF], north: [R.panelB], east: [R.goldSide], west: [R.goldSide], up: [R.gold, [0, 0, 1, 0.3]],
});
box(C - 0.42, 5.93, C + 0.42, 6.77, C - 0.4, C + 0.4, all(R.gold, [0, 0, 1, 0.4]), { o: [C, 6.35, C], angle: 45 });
box(C + 1.0, 5.2, C + 1.6, 6.9, C - 0.42, C + 0.42, all(R.gold, [0, 0, 1, 0.5]), { o: [C + 1.6, 5.2, C], angle: -22.5 });
box(C - 1.6, 5.2, C - 1.0, 6.9, C - 0.42, C + 0.42, all(R.gold, [0, 0, 1, 0.5]), { o: [C - 1.6, 5.2, C], angle: 22.5 });

// blade: tapering sections, then the point in steps; every face maps the full blade width so the edges keep their shading
const BLADE_Y0 = 5.5, BLADE_Y1 = 27.9, T = 0.25;
const vOf = (y) => 1 - (y - BLADE_Y0) / (BLADE_Y1 - BLADE_Y0); // region t (0 = top row = tip)
const sections = [[5.5, 10.0, 1.3], [10.0, 14.5, 1.27], [14.5, 18.5, 1.23], [18.5, 22.0, 1.17]];
// the point: a long taper in 0.25-block steps (the notches vanish at hand scale)
for (let y = 22.0; y < BLADE_Y1 - 1e-6; y += 0.25) {
	const t = Math.min(1, (y + 0.25 - 22.0) / (BLADE_Y1 - 22.0));
	sections.push([y, Math.min(BLADE_Y1, y + 0.25), Math.max(0.06, 1.12 * Math.pow(1 - t, 0.85))]);
}
for (const [y0, y1, hw] of sections) {
	const sub = [0, vOf(y1), 1, vOf(y0)];
	const tip = hw < 1.0;
	box(C - hw, y0, C + hw, y1, C - T, C + T, {
		south: [R.bladeF, sub], north: [R.bladeB, sub],
		east: [tip ? R.tipEdge : R.edge, sub], west: [tip ? R.tipEdge : R.edge, sub],
		up: [R.tipEdge, [0, 0, 1, 0.05]],
	});
}

// ------------------------------------------------------------------ display (upright model: every z rotation gets -45)
// v0.18.8 (players: "the hand is around the cross guard"): both hand translations 2 px higher up the blade (scaled), so the fist
// closes on the grip and the guard sits in front of it.
const display = {
	thirdperson_righthand: { rotation: [0, -90, 10], translation: [0, 7.0, 0.5], scale: [0.66, 0.66, 0.66] },
	firstperson_righthand: { rotation: [0, -90, -20], translation: [1.13, 5.0, 1.13], scale: [0.5, 0.5, 0.5] },
	ground: { rotation: [0, 0, -45], translation: [0, 2, 0], scale: [0.36, 0.36, 0.36] },
	fixed: { rotation: [0, 180, -45], scale: [0.48, 0.48, 0.48] },
	gui: { rotation: [0, 0, -45], scale: [0.45, 0.45, 0.45] },
	head: { rotation: [0, 180, -45], translation: [0, 13, 7], scale: [0.6, 0.6, 0.6] },
};
const credit = 'Excalibur 3D model (v0.18.5) after the user\'s reference art, generated by scratchpad/arthur/gen_excalibur.js. Upright along +Y; the display transforms add the -45 degree sprite diagonal. The GUI swaps in item/excalibur_icon (ExcaliburItemRenderMixin).';
const write = (f, o) => fs.writeFileSync(A + f, JSON.stringify(o, null, 2) + '\n');
write('models/item/excalibur.json', {
	credit, gui_light: 'front', textures: { sword: 'projecthero:item/excalibur_3d', particle: 'projecthero:item/excalibur_3d' },
	elements: els, display,
	overrides: [{ predicate: { 'projecthero:invisible_air': 1 }, model: 'projecthero:item/excalibur_air' }],
});
write('models/item/excalibur_air.json', {
	credit: 'Excalibur under Invisible Air: the same shape on a colourless 5% atlas (v0.18.5).',
	parent: 'projecthero:item/excalibur', textures: { sword: 'projecthero:item/excalibur_air_3d', particle: 'projecthero:item/excalibur_air_3d' }, overrides: [],
});
write('models/item/excalibur_icon.json', { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/excalibur' } });
write('models/item/excalibur_air_icon.json', { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/excalibur_air' } });
png.write(A + 'textures/item/excalibur_3d.png', TW, TH, atlas);
// Invisible Air: the same atlas, no colour, 5% alpha
const air = Buffer.from(atlas);
for (let i = 0; i < air.length; i += 4) {
	if (air[i + 3] === 0) continue;
	const l = Math.round(0.3 * air[i] + 0.59 * air[i + 1] + 0.11 * air[i + 2]);
	const g = Math.min(255, 150 + l * 0.42); // a pale grey, so what little shows reads as a ripple of air
	air[i] = air[i + 1] = air[i + 2] = Math.round(g);
	air[i + 3] = 13; // 5%
}
png.write(A + 'textures/item/excalibur_air_3d.png', TW, TH, air);
fs.rmSync(A + 'textures/item/excalibur_air.png.mcmeta', { force: true });
module.exports = { els, display, atlas, TW, TH };

// ------------------------------------------------------------------ the 32x32 icon: the model rendered flat on the diagonal
const raster = require('./model_raster.js');
const icon = raster.renderIcon(els, { sword: { W: TW, H: TH, px: atlas } }, 32, 8);
png.write(A + 'textures/item/excalibur.png', 32, 32, icon);
const airIcon = Buffer.from(icon);
for (let i = 0; i < airIcon.length; i += 4) {
	if (airIcon[i + 3] === 0) continue;
	const l = Math.round(0.3 * airIcon[i] + 0.59 * airIcon[i + 1] + 0.11 * airIcon[i + 2]);
	airIcon[i] = airIcon[i + 1] = airIcon[i + 2] = Math.min(255, 120 + l * 0.5);
	airIcon[i + 3] = Math.round(airIcon[i + 3] * 0.45);
}
png.write(A + 'textures/item/excalibur_air.png', 32, 32, airIcon);
console.log('elements', els.length);
