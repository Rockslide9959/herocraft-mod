// v0.17.7 (user: "update the iron man armour textures to make the new suit models please"): the 16 px Iron Man armour item
// icons (helmet / chestplate / leggings / boots of every suit), CUT FROM EACH SUIT'S CURRENT ARMOUR TEXTURE instead of the
// v0.16.7 hand-drawn palettes (scratchpad/icons_v0167.js, which now only writes the two creative-tab icons). Every suit is a
// 64x64 player-skin layout (make_im_suits.js), so each icon is a small FRONT VIEW of its pieces in the old icon style
// (vanilla armour silhouettes, top-left light, a 1 px dark outline tinted by the suit):
//   helmet     -- the head front (base + hat layer) widened 8 -> 12 px, rounded corners (the faceplate and eyes as worn);
//   chestplate -- the torso front 1:1 (reactor, chest plates) + the upper arms as shoulders, a neck notch;
//   leggings   -- the belt (torso bottom rows) + both legs' fronts with the crotch gap;
//   boots      -- the shins' lower fronts + an outward toe.
// The Mk IV Hydro helmet keeps its glass dome; the Hulkbuster's icons (item prefix mark_8) come from the Hulkbuster BODY
// texture (hulkbuster_body.png), which is what the suit looks like worn, in bulkier shapes that fill the whole square.
//
// Repeatable:   node scratchpad/v0177/im_suit_icons.js                 -> writes textures/item/iron_man_<mark>_<piece>.png
//               node scratchpad/v0177/im_suit_icons.js --sheet <oldDir> <out.png>
//                    -> also renders an OLD | NEW comparison sheet (oldDir = a folder holding the previous icon PNGs)
// Re-run it whenever a suit's armour texture changes (make_im_suits.js runs it at the end).
const fs = require('fs');
const path = require('path');
const k = require('../pngkit.js');

const RES = path.join(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'projecthero', 'textures');
const OUT = path.join(RES, 'item');

// item texture prefix (iron_man_<prefix>_<piece>) -> armour texture, label, extras
const SUITS = [
	{ item: 'mark_1', tex: 'mark_1', label: 'MK I' },
	{ item: 'mark_1_v2', tex: 'mark_1_v2', label: 'MK II' },
	{ item: 'mark_3', tex: 'mark_iii', label: 'MK III' },
	{ item: 'mark_4', tex: 'mark_4', label: 'MK IV', dome: true },
	{ item: 'mark_5', tex: 'mark_v', label: 'MK V' },
	{ item: 'mark_2', tex: 'mark_2', label: 'MK VI' },
	{ item: 'mark_6', tex: 'mark_6', label: 'MK VII' },
	{ item: 'mark_7', tex: 'mark_vii', label: 'MK VIII' },
	{ item: 'mark_9', tex: 'mark_9', label: 'MK IX' },
	{ item: 'mark_8', tex: 'hulkbuster_body', label: 'HB', bulky: true },
	{ item: 'mark_11', tex: 'mark_11', label: 'MK XI' }, // v0.18.11 Era III
	{ item: 'mark_12', tex: 'mark_12', label: 'MK XII' },
	{ item: 'mark_14', tex: 'mark_14', label: 'MK XIII' },
	{ item: 'mark_15', tex: 'mark_15', label: 'MK XIV' },
	{ item: 'hulkbuster_2', tex: 'hulkbuster_2', label: 'MK XV' },
	{ item: 'mark_16', tex: 'mark_16', label: 'MK XVI' }, // v0.18.11 Era IV: cut from their own skins (were the Mk VI's icons with a number)
	{ item: 'mark_17', tex: 'mark_17', label: 'MK XVII' },
	{ item: 'mark_18', tex: 'mark_18', label: 'MK XVIII' },
	{ item: 'mark_19', tex: 'mark_19', label: 'MK XIX' },
	{ item: 'mark_20', tex: 'mark_20', label: 'MK XX' },
].filter(s => !process.argv.includes('--only') || process.argv[process.argv.indexOf('--only') + 1].split(',').includes(s.item));
const PIECES = ['helmet', 'chestplate', 'leggings', 'boots'];

// ---------------------------------------------------------------- the skin's front faces (base layer, outer layer over it)
// [u, v] of each part's FRONT face, base and overlay (standard 64x64 skin layout)
const FRONT = {
	head: { base: [8, 8], over: [40, 8], w: 8, h: 8 },
	body: { base: [20, 20], over: [20, 36], w: 8, h: 12 },
	rArm: { base: [44, 20], over: [44, 36], w: 4, h: 12 }, // the wearer's right arm = the viewer's left
	lArm: { base: [36, 52], over: [52, 52], w: 4, h: 12 },
	rLeg: { base: [4, 20], over: [4, 36], w: 4, h: 12 },
	lLeg: { base: [20, 52], over: [4, 52], w: 4, h: 12 },
};

function over(a, b) { // b over a (straight alpha)
	const ab = b[3] / 255;
	if (ab <= 0) return a;
	const aa = a[3] / 255;
	const oa = ab + aa * (1 - ab);
	if (oa <= 0) return [0, 0, 0, 0];
	return [0, 1, 2].map(i => Math.round((b[i] * ab + a[i] * aa * (1 - ab)) / oa)).concat([Math.round(oa * 255)]);
}

function texel(im, u, v) { const i = (v * im.w + u) * 4; return [im.px[i], im.px[i + 1], im.px[i + 2], im.px[i + 3]]; }

/** part -> 2D array [y][x] of RGBA (outer layer composited over the base). */
function front(im, part) {
	const f = FRONT[part];
	const rows = [];
	for (let y = 0; y < f.h; y++) {
		const row = [];
		for (let x = 0; x < f.w; x++) {
			let c = texel(im, f.base[0] + x, f.base[1] + y);
			if (c[3] < 255) c = c[3] === 0 ? [0, 0, 0, 0] : c;
			row.push(over(c, texel(im, f.over[0] + x, f.over[1] + y)));
		}
		rows.push(row);
	}
	return rows;
}

// ---------------------------------------------------------------- canvas
function blank() { return { w: 16, h: 16, px: Buffer.alloc(16 * 16 * 4) }; }
function set(im, x, y, c) { if (x < 0 || y < 0 || x > 15 || y > 15) return; const i = (y * 16 + x) * 4; im.px[i] = c[0]; im.px[i + 1] = c[1]; im.px[i + 2] = c[2]; im.px[i + 3] = c[3]; }
function getc(im, x, y) { if (x < 0 || y < 0 || x > 15 || y > 15) return [0, 0, 0, 0]; const i = (y * 16 + x) * 4; return [im.px[i], im.px[i + 1], im.px[i + 2], im.px[i + 3]]; }
function solid(c) { return c[3] >= 128; }
function mix(a, b, t) { return [0, 1, 2].map(i => Math.round(a[i] * (1 - t) + b[i] * t)).concat([a[3]]); }
function scale(c, f) { return [0, 1, 2].map(i => Math.max(0, Math.min(255, Math.round(c[i] * f)))).concat([c[3]]); }

/** Copies src rows into the canvas at (x0, y0) through optional column / row index maps (nearest, for widening). */
function blit(im, src, x0, y0, colMap, rowMap) {
	const cm = colMap || src[0].map((_, i) => i);
	const rm = rowMap || src.map((_, i) => i);
	rm.forEach((sy, dy) => cm.forEach((sx, dx) => {
		const c = src[sy][sx];
		if (c[3] > 0) set(im, x0 + dx, y0 + dy, [c[0], c[1], c[2], 255]); // icons are opaque inside the silhouette
	}));
}

/** A transparent hole in a piece's texture (skins sometimes leave gaps) gets its nearest solid neighbour's colour. */
function fillHoles(im, mask) {
	for (let pass = 0; pass < 3; pass++) {
		for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
			if (!mask[y][x] || solid(getc(im, x, y))) continue;
			for (const [dx, dy] of [[0, -1], [-1, 0], [1, 0], [0, 1]]) {
				const c = getc(im, x + dx, y + dy);
				if (solid(c)) { set(im, x, y, c); break; }
			}
		}
	}
}

/** Top-left light on the silhouette's inner edge, then the 1 px dark outline tinted by the neighbouring colour. */
function finish(im) {
	const filled = (x, y) => solid(getc(im, x, y));
	const copy = Buffer.from(im.px);
	const at = (x, y) => { const i = (y * 16 + x) * 4; return [copy[i], copy[i + 1], copy[i + 2], copy[i + 3]]; };
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		if (!filled(x, y)) continue;
		let c = at(x, y);
		const lit = !filled(x, y - 1) || !filled(x - 1, y);
		const shade = !filled(x, y + 1) || !filled(x + 1, y);
		if (lit && !shade) c = mix(c, [255, 255, 255], 0.18);
		else if (shade && !lit) c = scale(c, 0.78);
		set(im, x, y, c);
	}
	const base = Buffer.from(im.px);
	const was = (x, y) => { if (x < 0 || y < 0 || x > 15 || y > 15) return null; const i = (y * 16 + x) * 4; return base[i + 3] >= 128 ? [base[i], base[i + 1], base[i + 2], 255] : null; };
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		if (was(x, y)) continue;
		const n = [[0, -1], [-1, 0], [1, 0], [0, 1]].map(([dx, dy]) => was(x + dx, y + dy)).filter(Boolean);
		if (!n.length) continue;
		const avg = [0, 1, 2].map(i => n.reduce((s, c) => s + c[i], 0) / n.length);
		set(im, x, y, [Math.round(avg[0] * 0.22), Math.round(avg[1] * 0.22), Math.round(avg[2] * 0.22), 255]);
	}
}

function mask16(fn) { const m = []; for (let y = 0; y < 16; y++) { m.push([]); for (let x = 0; x < 16; x++) m[y].push(!!fn(x, y)); } return m; }

// ---------------------------------------------------------------- pieces (all leave a 1 px border for the outline)
// head 8 -> 12: the edge and centre columns doubled (eyes stay one texel each); forehead and chin rows doubled
const HEAD_COLS = [0, 0, 1, 2, 3, 3, 4, 4, 5, 6, 7, 7];
const HEAD_ROWS = [0, 0, 1, 1, 2, 3, 4, 5, 6, 6, 7, 7];

// the Mk IV's helmet sits inside its glass dome, so it is drawn smaller (8 -> 10)
const DOME_COLS = [0, 1, 2, 3, 3, 4, 4, 5, 6, 7];
const DOME_ROWS = [0, 1, 1, 2, 3, 4, 5, 6, 7, 7];

/** Rounds a w x h block at (x0, y0): 2 px off the top corners, a tapered chin. */
function helmetCorners(x0, y0, w, h) {
	const x1 = x0 + w - 1, y1 = y0 + h - 1;
	return [[x0, y0], [x0 + 1, y0], [x1, y0], [x1 - 1, y0], [x0, y0 + 1], [x1, y0 + 1], [x0, y1], [x0 + 1, y1], [x1, y1], [x1 - 1, y1], [x0, y1 - 1], [x1, y1 - 1]];
}

function helmet(t, small) {
	const im = blank();
	const x0 = small ? 3 : 2, y0 = small ? 3 : 2, n = small ? 10 : 12;
	blit(im, front(t, 'head'), x0, y0, small ? DOME_COLS : HEAD_COLS, small ? DOME_ROWS : HEAD_ROWS);
	const cut = helmetCorners(x0, y0, n, n);
	for (const [x, y] of cut) set(im, x, y, [0, 0, 0, 0]);
	const cutSet = new Set(cut.map(([x, y]) => x + ',' + y));
	fillHoles(im, mask16((x, y) => x >= x0 && x < x0 + n && y >= y0 && y < y0 + n && !cutSet.has(x + ',' + y)));
	finish(im);
	return im;
}

function chestplate(t) {
	const im = blank();
	const body = front(t, 'body');
	blit(im, body, 4, 2);
	// shoulders / upper arms: the three columns nearest the body, shoulder to elbow
	const rows7 = [0, 1, 2, 3, 4, 5, 6];
	blit(im, front(t, 'rArm'), 1, 2, [1, 2, 3], rows7);
	blit(im, front(t, 'lArm'), 12, 2, [0, 1, 2], rows7);
	fillHoles(im, mask16((x, y) => (x >= 4 && x <= 11 && y >= 2 && y <= 13) || ((x <= 3 || x >= 12) && x >= 1 && x <= 14 && y >= 2 && y <= 8)));
	// the neck opening
	for (const x of [6, 7, 8, 9]) set(im, x, 2, [0, 0, 0, 0]);
	for (const x of [7, 8]) set(im, x, 3, [0, 0, 0, 0]);
	finish(im);
	return im;
}

function leggings(t) {
	const im = blank();
	const body = front(t, 'body');
	// the belt: the torso's two bottom rows, widened 8 -> 10
	blit(im, body, 3, 2, [0, 0, 1, 2, 3, 4, 5, 6, 7, 7], [10, 11]);
	const r = front(t, 'rLeg');
	const l = front(t, 'lLeg');
	const rows = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9];
	blit(im, r, 3, 4, null, rows);
	blit(im, l, 9, 4, null, rows);
	// the crotch: the inner columns' top row bridges the gap
	set(im, 7, 4, [r[0][3][0], r[0][3][1], r[0][3][2], r[0][3][3] ? 255 : 0]);
	set(im, 8, 4, [l[0][0][0], l[0][0][1], l[0][0][2], l[0][0][3] ? 255 : 0]);
	fillHoles(im, mask16((x, y) => (y >= 2 && y <= 4 && x >= 3 && x <= 12) || (y >= 5 && y <= 13 && ((x >= 3 && x <= 6) || (x >= 9 && x <= 12)))));
	finish(im);
	return im;
}

function boots(t) {
	const im = blank();
	const r = front(t, 'rLeg');
	const l = front(t, 'lLeg');
	const rows = [4, 5, 6, 7, 8, 9, 10, 11];
	blit(im, r, 3, 5, null, rows);
	blit(im, l, 9, 5, null, rows);
	// the toes point outward (vanilla boots): the outer column's colour, a touch darker (the boot's side)
	for (let i = 0; i < 3; i++) {
		const y = 10 + i, sy = 9 + i;
		const rc = r[sy][0], lc = l[sy][3];
		for (const x of [1, 2]) if (rc[3]) set(im, x, y, scale([rc[0], rc[1], rc[2], 255], x === 1 ? 0.82 : 0.92));
		for (const x of [13, 14]) if (lc[3]) set(im, x, y, scale([lc[0], lc[1], lc[2], 255], x === 14 ? 0.82 : 0.92));
	}
	fillHoles(im, mask16((x, y) => (y >= 5 && y <= 12 && ((x >= 3 && x <= 6) || (x >= 9 && x <= 12))) || (y >= 10 && y <= 12 && (x <= 2 || x >= 13) && x >= 1 && x <= 14)));
	finish(im);
	return im;
}

// ---------------------------------------------------------------- the Hulkbuster: bulky versions (user: "make the hulkbuster
// icons look bulkier") -- every piece fills nearly the whole 16 px square: a 14-wide helmet with a heavy collar, a broad chest
// with long armoured arms and raised shoulder pads, thick legs, big boots with heavy soles.
function helmetBulky(t) {
	const im = blank();
	// head 8 -> 14 wide, 8 -> 11 tall
	blit(im, front(t, 'head'), 1, 1, [0, 0, 1, 1, 2, 3, 3, 4, 4, 5, 6, 6, 7, 7], [0, 0, 1, 2, 3, 4, 5, 5, 6, 7, 7]);
	const cut = [[1, 1], [2, 1], [14, 1], [13, 1], [1, 2], [14, 2]];
	for (const [x, y] of cut) set(im, x, y, [0, 0, 0, 0]);
	// the heavy collar / neck ring under the jaw: the torso's top row, widened, a little darker
	const body = front(t, 'body');
	[0, 0, 1, 2, 3, 4, 5, 6, 7, 7, 7, 7].forEach((sx, i) => { const c = body[0][Math.min(7, sx)]; if (c[3]) set(im, 2 + i, 12, scale([c[0], c[1], c[2], 255], 0.85)); });
	[0, 1, 2, 3, 4, 5, 6, 7, 7, 7, 7, 7].forEach((sx, i) => { const c = body[1][Math.min(7, sx)]; if (c[3]) set(im, 2 + i, 13, scale([c[0], c[1], c[2], 255], 0.7)); });
	const cutSet = new Set(cut.map(([x, y]) => x + ',' + y));
	fillHoles(im, mask16((x, y) => ((x >= 1 && x <= 14 && y >= 1 && y <= 11) && !cutSet.has(x + ',' + y)) || (x >= 2 && x <= 13 && (y === 12 || y === 13))));
	finish(im);
	return im;
}

function chestplateBulky(t) {
	const im = blank();
	// the torso 8 -> 10 wide, 12 -> 13 tall
	blit(im, front(t, 'body'), 3, 1, [0, 0, 1, 2, 3, 4, 5, 6, 7, 7], [0, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11]);
	// long armoured arms down to the hips (two outer columns each), shoulder pads one row higher
	const rows = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10];
	blit(im, front(t, 'rArm'), 1, 1, [1, 2], rows);
	blit(im, front(t, 'lArm'), 13, 1, [1, 2], rows);
	const ra = front(t, 'rArm'), la = front(t, 'lArm');
	for (const [x, c] of [[1, ra[0][0]], [2, ra[0][1]], [3, ra[0][3]], [12, la[0][0]], [13, la[0][2]], [14, la[0][3]]]) if (c[3]) set(im, x, 0, [c[0], c[1], c[2], 255]);
	fillHoles(im, mask16((x, y) => (x >= 3 && x <= 12 && y >= 1 && y <= 13) || ((x <= 2 || x >= 13) && x >= 1 && x <= 14 && y >= 0 && y <= 11) || (y === 0 && (x === 3 || x === 12))));
	// a shallow neck notch
	for (const x of [7, 8]) set(im, x, 1, [0, 0, 0, 0]);
	finish(im);
	return im;
}

function leggingsBulky(t) {
	const im = blank();
	const body = front(t, 'body');
	blit(im, body, 2, 1, [0, 0, 1, 2, 3, 3, 4, 4, 5, 6, 7, 7], [10, 11]);
	const r = front(t, 'rLeg'), l = front(t, 'lLeg');
	const rows = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11];
	blit(im, r, 2, 3, [0, 1, 1, 2, 3], rows);
	blit(im, l, 9, 3, [0, 1, 2, 2, 3], rows);
	for (const x of [7, 8]) { const c = x === 7 ? r[0][3] : l[0][0]; if (c[3]) { set(im, x, 3, [c[0], c[1], c[2], 255]); set(im, x, 4, scale([c[0], c[1], c[2], 255], 0.85)); } }
	fillHoles(im, mask16((x, y) => (y >= 1 && y <= 4 && x >= 2 && x <= 13) || (y >= 5 && y <= 14 && ((x >= 2 && x <= 6) || (x >= 9 && x <= 13)))));
	finish(im);
	return im;
}

function bootsBulky(t) {
	const im = blank();
	const r = front(t, 'rLeg'), l = front(t, 'lLeg');
	// thick shins (leg rows 3-11 over 10 rows), a broad two-texel outward toe on the bottom five rows, a heavy dark sole
	const rows = [3, 4, 5, 6, 7, 7, 8, 9, 10, 11];
	blit(im, r, 3, 4, null, rows);
	blit(im, l, 9, 4, null, rows);
	for (let i = 0; i < 5; i++) {
		const y = 9 + i, sy = Math.min(11, 7 + i);
		const rc = r[sy][0], lc = l[sy][3];
		for (const x of [1, 2]) if (rc[3]) set(im, x, y, scale([rc[0], rc[1], rc[2], 255], x === 1 ? 0.8 : 0.9));
		for (const x of [13, 14]) if (lc[3]) set(im, x, y, scale([lc[0], lc[1], lc[2], 255], x === 14 ? 0.8 : 0.9));
	}
	fillHoles(im, mask16((x, y) => (y >= 4 && y <= 13 && ((x >= 3 && x <= 6) || (x >= 9 && x <= 12))) || (y >= 9 && y <= 13 && (x <= 2 || x >= 13) && x >= 1 && x <= 14)));
	for (let x = 1; x <= 14; x++) { const c = getc(im, x, 13); if (c[3]) set(im, x, 13, scale(c, 0.55)); }
	finish(im);
	return im;
}

function domeOverlay(im) {
	// Mk IV Hydro: the clear glass dome over the helmet (as worn) -- pale rim outside the helmet, faint fill, glints, gold collar
	const cx = 7.5, cy = 7.5, R = 7.3;
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const d = Math.hypot(x - cx, y - cy);
		if (getc(im, x, y)[3] === 0 && d <= R + 0.5) {
			if (d > R - 0.75) set(im, x, y, [168, 228, 248, 235]);
			else set(im, x, y, [200, 240, 255, 70]);
		}
	}
	for (const [x, y] of [[3, 4], [4, 3], [2, 6], [5, 2]]) { const c = getc(im, x, y); set(im, x, y, c[3] ? mix(c, [255, 255, 255], 0.6) : [255, 255, 255, 230]); }
	for (const x of [5, 6, 7, 8, 9, 10]) set(im, x, 15, x < 8 ? [233, 180, 50, 255] : [176, 122, 26, 255]);
	set(im, 4, 15, [74, 46, 8, 255]); set(im, 11, 15, [74, 46, 8, 255]);
}

// ---------------------------------------------------------------- build
const MAKE = { helmet, chestplate, leggings, boots };
const BULKY = { helmet: helmetBulky, chestplate: chestplateBulky, leggings: leggingsBulky, boots: bootsBulky };
const icons = [];
for (const s of SUITS) {
	const t = k.decode(path.join(RES, 'armor', s.tex + '.png'));
	if (t.w !== 64 || t.h !== 64) throw new Error(s.tex + ' is not a 64x64 skin layout');
	for (const p of PIECES) {
		const im = s.bulky ? BULKY[p](t) : p === 'helmet' ? helmet(t, !!s.dome) : MAKE[p](t);
		if (p === 'helmet' && s.dome) domeOverlay(im);
		icons.push({ suit: s, piece: p, name: 'iron_man_' + s.item + '_' + p, im });
	}
}

const argSheet = process.argv.indexOf('--sheet');
const oldDir = argSheet >= 0 ? process.argv[argSheet + 1] : null;
const sheetOut = argSheet >= 0 ? process.argv[argSheet + 2] : null;
// read the old icons BEFORE writing (the old dir may be the item folder itself)
const oldIcons = {};
if (oldDir) for (const ic of icons) {
	const f = path.join(oldDir, ic.name + '.png');
	if (fs.existsSync(f)) oldIcons[ic.name] = k.decode(f);
}
for (const ic of icons) fs.writeFileSync(path.join(OUT, ic.name + '.png'), k.encode(16, 16, ic.im.px));
console.log('wrote', icons.length, 'icons to', OUT);

// ---------------------------------------------------------------- OLD | NEW sheet
const FONT = {
	'A': '010101111101101', 'B': '110101110101110', 'C': '011100100100011', 'D': '110101101101110', 'E': '111100110100111',
	'F': '111100110100100', 'G': '011100101101011', 'H': '101101111101101', 'I': '111010010010111', 'K': '101101110101101',
	'L': '100100100100111', 'M': '101111111101101', 'N': '110101101101101', 'O': '010101101101010', 'P': '110101110100100',
	'R': '110101110101101', 'S': '011100010001110', 'T': '111010010010010', 'U': '101101101101111', 'V': '101101101101010',
	'X': '101101010101101', 'Y': '101101010010010', 'W': '101101111111101', ' ': '000000000000000', '-': '000000111000000',
	'|': '010010010010010', '>': '100010001010100',
};
if (sheetOut) {
	const S = 6, cell = 16 * S, gap = 6, labelW = 90, headH = 34, pairGap = 26;
	const pairW = 2 * cell + gap;
	const W = labelW + PIECES.length * (pairW + pairGap) + 10;
	const H = headH + SUITS.length * (cell + gap) + 10;
	const px = Buffer.alloc(W * H * 4);
	const fill = (x0, y0, w, h, c) => { for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) if (x >= 0 && y >= 0 && x < W && y < H) { const i = (y * W + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = 255; } };
	const text = (str, x0, y0, sc, c) => { let x = x0; for (const ch of str.toUpperCase()) { const g = FONT[ch] || FONT[' ']; for (let i = 0; i < 15; i++) if (g[i] === '1') fill(x + (i % 3) * sc, y0 + Math.floor(i / 3) * sc, sc, sc, c); x += 4 * sc; } };
	const draw = (im, x0, y0) => {
		for (let y = 0; y < cell; y++) for (let x = 0; x < cell; x++) {
			const checker = (((x >> 3) + (y >> 3)) & 1) ? 62 : 52;
			let c = [checker, checker, checker + 4];
			if (im) {
				const i = (Math.floor(y / S) * 16 + Math.floor(x / S)) * 4;
				const a = im.px[i + 3] / 255;
				c = [0, 1, 2].map(j => Math.round(im.px[i + j] * a + c[j] * (1 - a)));
			}
			fill(x0 + x, y0 + y, 1, 1, c);
		}
	};
	fill(0, 0, W, H, [34, 34, 38]);
	PIECES.forEach((p, j) => {
		const x0 = labelW + j * (pairW + pairGap);
		text(p, x0, 6, 2, [230, 230, 230]);
		text('old', x0, 20, 2, [150, 150, 150]);
		text('new', x0 + cell + gap, 20, 2, [120, 220, 140]);
	});
	SUITS.forEach((s, r) => {
		const y0 = headH + r * (cell + gap);
		text(s.label, 8, y0 + cell / 2 - 5, 2, [240, 220, 160]);
		PIECES.forEach((p, j) => {
			const name = 'iron_man_' + s.item + '_' + p;
			const x0 = labelW + j * (pairW + pairGap);
			draw(oldIcons[name] || null, x0, y0);
			draw(icons.find(ic => ic.name === name).im, x0 + cell + gap, y0);
		});
	});
	fs.mkdirSync(path.dirname(sheetOut), { recursive: true });
	fs.writeFileSync(sheetOut, k.encode(W, H, px));
	console.log('sheet', sheetOut);
}
