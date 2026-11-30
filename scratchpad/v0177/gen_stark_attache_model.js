// v0.17.7 (user) Mk III attache animations: the 3D Stark attache case -- its 64x32 texture and the json item models.
//   textures/item/stark_attache.png         red-and-gold Mk III case: front art (gold frame, chevrons, arc emblem split by
//                                           the seam), back art, side art, top art, and 4x4 colour cells for small parts
//   models/item/stark_attache.json          the whole case (both halves + handle), display transforms for hand / ground /
//                                           frame / GUI (a real 3D item -- the GUI icon is the model itself)
//   models/item/stark_attache_half_neg.json the -x half without the handle (client Mk3AttacheProp splits the case with them)
//   models/item/stark_attache_half_pos.json the +x half
// The case frame ("prop pixels", Mk3AttacheProp): X across, Y up from the bottom, Z through (front face at -Z); 1 unit = 1 px.
// The json models are the same boxes moved by OFFSET. Keep Mk3AttacheProp's constants in step (HALF_W, H, HALF_T, handle).
// Usage: node scratchpad/v0177/gen_stark_attache_model.js <resources/assets/projecthero dir>
'use strict';
const fs = require('fs');
const path = require('path');
const { encodePng } = require(path.join(__dirname, '..', 'lib_png.js'));

const ROOT = process.argv[2];
if (!ROOT) throw new Error('usage: gen_stark_attache_model.js <assets/projecthero>');
const TW = 64, TH = 32;
const px = Buffer.alloc(TW * TH * 4);
const set = (x, y, c) => { if (x < 0 || y < 0 || x >= TW || y >= TH) return; const i = (y * TW + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = c.length > 3 ? c[3] : 255; };
const mix = (a, b, t) => [0, 1, 2].map(i => Math.round(a[i] + (b[i] - a[i]) * t));
const hash = (x, y) => { let h = (x * 374761393 + y * 668265263) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) & 0xffff) / 0xffff; };
const shade = (c, k) => c.map(v => Math.max(0, Math.min(255, Math.round(v * k))));

const RED = [168, 22, 20], RED_HI = [208, 46, 36], RED_LO = [112, 12, 12], RED_DEEP = [84, 8, 9];
const GOLD = [232, 178, 52], GOLD_HI = [255, 224, 122], GOLD_LO = [160, 110, 26];
const SEAM = [26, 14, 12], HANDLE = [52, 42, 38], HANDLE_HI = [96, 82, 72];
const INTERIOR = [54, 56, 62], SILVER = [178, 182, 190];
const ARC = [120, 222, 255], ARC_CORE = [228, 252, 255];

// ---------------- art regions ----------------
function redBase(x0, y0, w, h) {
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
		const t = y / (h - 1);
		let c = t < 0.12 ? mix(RED_HI, RED, t / 0.12) : mix(RED, RED_LO, (t - 0.12) / 0.88);
		c = shade(c, 0.95 + 0.1 * hash(x0 + x, y0 + y));
		set(x0 + x, y0 + y, c);
	}
}
function frame(x0, y0, w, h) {
	for (let x = 0; x < w; x++) { set(x0 + x, y0, GOLD_HI); set(x0 + x, y0 + h - 1, GOLD_LO); }
	for (let y = 0; y < h; y++) { set(x0, y0 + y, GOLD); set(x0 + w - 1, y0 + y, GOLD_LO); }
}

// FRONT (0,0) 24x18: gold frame, dark inner pinline, chevron panel lines toward the emblem, the latch plates' shadows,
// the arc emblem on the seam
{
	const X = 0, Y = 0, W = 24, Hh = 18;
	redBase(X, Y, W, Hh);
	frame(X, Y, W, Hh);
	for (let x = 1; x < W - 1; x++) { set(X + x, Y + 1, RED_DEEP); set(X + x, Y + Hh - 2, RED_DEEP); }
	for (let y = 1; y < Hh - 1; y++) { set(X + 1, Y + y, RED_DEEP); set(X + W - 2, Y + y, RED_DEEP); }
	// a gold pinstripe 3 texels in, broken at the emblem
	for (let x = 3; x < W - 3; x++) if (Math.abs(x + 0.5 - 12) > 5) { set(X + x, Y + 3, GOLD_LO); set(X + x, Y + Hh - 4, GOLD_LO); }
	// chevrons from the corners in to the emblem
	for (let i = 0; i < 6; i++) {
		set(X + 4 + i, Y + 5 + Math.floor(i * 0.6), RED_LO);
		set(X + W - 5 - i, Y + 5 + Math.floor(i * 0.6), RED_LO);
		set(X + 4 + i, Y + Hh - 6 - Math.floor(i * 0.6), RED_LO);
		set(X + W - 5 - i, Y + Hh - 6 - Math.floor(i * 0.6), RED_LO);
	}
	// the emblem: gold ring, blue core, white centre, centred on the seam
	const cx = 12, cy = 9.5;
	for (let y = 0; y < Hh; y++) for (let x = 0; x < W; x++) {
		const d = Math.hypot(x + 0.5 - cx, y + 0.5 - cy);
		if (d < 1.4) set(X + x, Y + y, ARC_CORE);
		else if (d < 2.6) set(X + x, Y + y, ARC);
		else if (d < 3.3) set(X + x, Y + y, y < cy ? GOLD_HI : GOLD);
		else if (d < 3.9) set(X + x, Y + y, GOLD_LO);
	}
	// the seam down the middle (the halves part here)
	for (let y = 1; y < Hh - 1; y++) {
		const d = Math.abs(y + 0.5 - cy);
		if (d > 3.9) { set(X + 11, Y + y, SEAM); set(X + 12, Y + y, shade(SEAM, 1.6)); }
	}
}
// BACK (24,0) 24x18: a recessed darker panel, gold rivets, the seam
{
	const X = 24, Y = 0, W = 24, Hh = 18;
	redBase(X, Y, W, Hh);
	frame(X, Y, W, Hh);
	for (let y = 3; y < Hh - 3; y++) for (let x = 3; x < W - 3; x++) set(X + x, Y + y, shade(RED_LO, 0.95 + 0.1 * hash(x, y + 40)));
	for (let x = 3; x < W - 3; x++) set(X + x, Y + 3, RED_DEEP);
	for (const [rx, ry] of [[2, 2], [W - 3, 2], [2, Hh - 3], [W - 3, Hh - 3]]) set(X + rx, Y + ry, GOLD_HI);
	for (let y = 1; y < Hh - 1; y++) { set(X + 11, Y + y, SEAM); set(X + 12, Y + y, shade(SEAM, 1.6)); }
}
// SIDE (48,0) 8x18: red, a gold stripe down the middle with rivets
{
	const X = 48, Y = 0, W = 8, Hh = 18;
	redBase(X, Y, W, Hh);
	frame(X, Y, W, Hh);
	for (let y = 2; y < Hh - 2; y++) { set(X + 3, Y + y, GOLD); set(X + 4, Y + y, GOLD_LO); }
	for (const ry of [3, Hh - 4]) { set(X + 3, Y + ry, GOLD_HI); set(X + 4, Y + ry, GOLD_HI); }
}
// TOP (0,18) 24x8: red, darker under the handle, the seam
{
	const X = 0, Y = 18, W = 24, Hh = 8;
	for (let y = 0; y < Hh; y++) for (let x = 0; x < W; x++) set(X + x, Y + y, shade(RED_HI, 0.9 + 0.1 * hash(x, y + 80)));
	frame(X, Y, W, Hh);
	for (let y = 2; y < Hh - 2; y++) for (let x = 5; x < W - 5; x++) set(X + x, Y + y, RED);
	for (let y = 1; y < Hh - 1; y++) { set(X + 11, Y + y, SEAM); set(X + 12, Y + y, shade(SEAM, 1.6)); }
}
// BOTTOM (24,18) 24x8: dark red with gold edge
{
	const X = 24, Y = 18, W = 24, Hh = 8;
	for (let y = 0; y < Hh; y++) for (let x = 0; x < W; x++) set(X + x, Y + y, shade(RED_DEEP, 0.9 + 0.2 * hash(x, y + 120)));
	frame(X, Y, W, Hh);
}
// ---------------- 4x4 cells: (56|60, 0..28) and (48|52, 20..28) ----------------
const CELLS = {};
function cell(name, cx, cy, fn) {
	CELLS[name] = [cx, cy];
	for (let y = 0; y < 4; y++) for (let x = 0; x < 4; x++) set(cx + x, cy + y, fn(x, y));
}
const flat = c => (x, y) => shade(c, 0.94 + 0.12 * hash(x * 7 + c[0], y * 3 + c[1]));
const bevel = (c) => (x, y) => x === 0 || y === 0 ? shade(c, 1.25) : x === 3 || y === 3 ? shade(c, 0.7) : c;
cell('red', 56, 0, flat(RED));
cell('red_dark', 60, 0, flat(RED_LO));
cell('gold', 56, 4, flat(GOLD));
cell('gold_dark', 60, 4, flat(GOLD_LO));
cell('handle', 56, 8, (x, y) => y === 0 ? HANDLE_HI : HANDLE);
cell('interior', 60, 8, (x, y) => (x + y) % 3 === 0 ? shade(INTERIOR, 1.25) : INTERIOR);
cell('arc', 56, 12, flat(ARC));
cell('silver', 60, 12, bevel(SILVER));
cell('red_light', 56, 16, flat(RED_HI));
cell('seam', 60, 16, flat(SEAM));
cell('plate_red', 56, 20, bevel(RED));
cell('plate_gold', 60, 20, bevel(GOLD));
cell('arc_core', 56, 24, flat(ARC_CORE));
cell('grip', 60, 24, (x, y) => y % 2 === 0 ? [40, 36, 34] : [64, 58, 54]);
cell('bottom', 48, 20, flat(RED_DEEP));
cell('stud', 52, 20, bevel([70, 60, 56]));
cell('latch', 48, 24, (x, y) => y === 0 ? GOLD_HI : y === 3 ? GOLD_LO : x === 1 || x === 2 ? SILVER : GOLD);
cell('gold_hi', 52, 24, bevel(GOLD_HI));
cell('plate_silver', 56, 28, bevel(SILVER));
cell('gunmetal', 60, 28, bevel([70, 74, 82]));

fs.writeFileSync(path.join(ROOT, 'textures/item/stark_attache.png'), encodePng(TW, TH, px));

// ---------------- geometry (prop pixels) ----------------
const HALF_W = 6, H = 9, HALF_T = 2, GAP = 0.05;
const OFFSET = [8, 2.5, 8];
const U = c => c * 16 / TW, V = r => r * 16 / TH; // texel -> json uv
const cellUv = name => { const [cx, cy] = CELLS[name]; return [U(cx + 0.5), V(cy + 0.5), U(cx + 3.5), V(cy + 3.5)]; };
const all6 = name => { const uv = cellUv(name); return { north: uv, south: uv, east: uv, west: uv, up: uv, down: uv }; };

const elements = []; // {half: -1|1|0, handle: bool, from, to, faces}
function box(half, handle, from, to, faces) { elements.push({ half, handle, from, to, faces }); }

for (const s of [-1, 1]) {
	const xi = s * GAP, xo = s * HALF_W; // inner (seam) / outer x
	const x0 = Math.min(xi, xo), x1 = Math.max(xi, xo);
	// art columns of this half (2 texels per px); see the face orientation notes in Mk3AttacheProp
	// north (front, -z): seen from the front, +x is on the left -> u runs from x=+6 to x=-6
	const fN = s > 0 ? [U(0), V(0), U(12), V(18)] : [U(12), V(0), U(24), V(18)];
	// south (back, +z): seen from behind, -x is on the left -> u runs from x=-6 to x=+6
	const fS = s < 0 ? [U(24), V(0), U(36), V(18)] : [U(36), V(0), U(48), V(18)];
	// up: u along +x, v along +z
	const fU = s < 0 ? [U(0), V(18), U(12), V(26)] : [U(12), V(18), U(24), V(26)];
	const fD = s < 0 ? [U(24), V(18), U(36), V(26)] : [U(36), V(18), U(48), V(26)];
	const side = [U(48), V(0), U(56), V(18)];
	const faces = { north: fN, south: fS, up: fU, down: fD };
	if (s > 0) { faces.east = side; faces.west = cellUv('interior'); } else { faces.west = side; faces.east = cellUv('interior'); }
	box(s, false, [x0, 0, -HALF_T], [x1, H, HALF_T], faces);
	// gold corner guards on the outer edges, top and bottom
	const g0 = s > 0 ? HALF_W - 1.1 : -HALF_W - 0.3, g1 = s > 0 ? HALF_W + 0.3 : -HALF_W + 1.1;
	box(s, false, [g0, H - 1.1, -HALF_T - 0.3], [g1, H + 0.3, HALF_T + 0.3], all6('gold'));
	box(s, false, [g0, -0.3, -HALF_T - 0.3], [g1, 1.1, HALF_T + 0.3], all6('gold_dark'));
	// the latch on the front, near the top
	const l0 = s > 0 ? 3.0 : -4.4, l1 = s > 0 ? 4.4 : -3.0;
	box(s, false, [l0, 6.6, -HALF_T - 0.45], [l1, 8.2, -HALF_T], all6('latch'));
	// a foot stud underneath
	const f0 = s > 0 ? 3.2 : -4.8, f1 = s > 0 ? 4.8 : -3.2;
	box(s, false, [f0, -0.5, -1.4], [f1, 0, 1.4], all6('stud'));
	// the handle half: a post and half the grip
	const p0 = s > 0 ? 2.2 : -3.2, p1 = s > 0 ? 3.2 : -2.2;
	box(s, true, [p0, H, -0.6], [p1, H + 1.5, 0.6], all6('gold_dark'));
	const h0 = s > 0 ? GAP : -3.4, h1 = s > 0 ? 3.4 : -GAP;
	box(s, true, [h0, H + 1.5, -0.7], [h1, H + 2.6, 0.7], all6('handle'));
}

function json(elems, withDisplay) {
	const out = {
		credit: 'Project Hero v0.17.7 (user) Mk III attache -- scratchpad/v0177/gen_stark_attache_model.js (same boxes as Mk3AttacheProp, moved by [8, 2.5, 8])',
		texture_size: [TW, TH],
		textures: { case: 'projecthero:item/stark_attache', particle: 'projecthero:item/stark_attache' },
		elements: elems.map(e => {
			const faces = {};
			for (const [k, uv] of Object.entries(e.faces)) faces[k] = { uv: uv.map(v => +v.toFixed(4)), texture: '#case' };
			return { from: e.from.map((v, i) => +(v + OFFSET[i]).toFixed(4)), to: e.to.map((v, i) => +(v + OFFSET[i]).toFixed(4)), faces };
		}),
	};
	if (withDisplay) {
		out.gui_light = 'front';
		out.display = {
			// v0.17.7 (user) round 2: carried like a briefcase -- the handle in the fist, the case hanging straight down along
			// the leg (long side vertical, broad face out to the side), a pixel out from the body. Item frame in third person:
			// +y forward along the arm's pitch, +z up toward the shoulder, +x outward. rx 72 (not 90) undoes the 18 degree
			// forward tilt of the vanilla holding-an-item arm pose so it hangs plumb.
			thirdperson_righthand: { rotation: [72, 90, 0], translation: [1, -3.3, -3.4], scale: [0.75, 0.75, 0.75] },
			thirdperson_lefthand: { rotation: [72, 90, 0], translation: [1, -3.3, -3.4], scale: [0.75, 0.75, 0.75] },
			firstperson_righthand: { rotation: [0, 60, 0], translation: [0, 1, 0], scale: [0.45, 0.45, 0.45] },
			firstperson_lefthand: { rotation: [0, 120, 0], translation: [0, 1, 0], scale: [0.45, 0.45, 0.45] },
			ground: { rotation: [0, 0, 0], translation: [0, 1, 0], scale: [0.5, 0.5, 0.5] },
			gui: { rotation: [20, 205, 0], translation: [0, -0.5, 0], scale: [0.95, 0.95, 0.95] },
			fixed: { rotation: [0, 0, 0], translation: [0, -0.5, 0], scale: [1.0, 1.0, 1.0] },
			head: { rotation: [0, 180, 0], translation: [0, 8, 0], scale: [0.8, 0.8, 0.8] },
		};
	}
	return JSON.stringify(out, null, 2).replace(/\n/g, '\r\n') + '\r\n';
}
const M = path.join(ROOT, 'models/item');
fs.writeFileSync(path.join(M, 'stark_attache.json'), json(elements, true));
fs.writeFileSync(path.join(M, 'stark_attache_half_neg.json'), json(elements.filter(e => e.half < 0 && !e.handle), false));
fs.writeFileSync(path.join(M, 'stark_attache_half_pos.json'), json(elements.filter(e => e.half > 0 && !e.handle), false));
console.log('wrote texture + 3 models; cells:', JSON.stringify(CELLS));
