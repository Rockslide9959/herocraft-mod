// v0.18.10 Asta's form overlays: drawn over the player's OWN skin, so it is their face and body with Asta's devil parts on top.
//
// Black Form (user: "take the black anti magic parts of the skin and put it on the players skin when transformed"): from the
// PlanetMinecraft skin "Mada Mada! (Black Clover)" https://www.planetminecraft.com/skin/mada-mada-black-clover/ (file 14428565) only the
// anti-magic: the black hair half, the red eye and the marks on his right side of the head, the black patch over the right of the chest
// and the whole black-and-red right arm. The rest (his white hair, skin, trousers, the belt) is dropped. The evolved form mirrors it
// onto his left side as well.
//
// Devil Union (user: "make it look like this but remove the regular skin parts so that the players skin can show"): the PlanetMinecraft
// skin "Asta Devil Union (Black Clover)" https://www.planetminecraft.com/skin/asta-devil-union-black-clover/ (file 13999319) without his
// head (hair and face) except the red band round the forehead, and without any bare skin: the black armour, red markings and claws.
//
// Both PMC skins are slim-armed; each overlay is written as is (slim players) and with 4-px arms (wide players).
//
//   node scratchpad/asta_overlays_v0189.js
const path = require('path');
const png = require('./pnglib.js');
const SRC = path.join(__dirname, 'asta_v0189');
const OUT = path.join(__dirname, '..', 'src/main/resources/assets/projecthero/textures/entity/asta');

const get = (b, x, y) => [b[(y * 64 + x) * 4], b[(y * 64 + x) * 4 + 1], b[(y * 64 + x) * 4 + 2], b[(y * 64 + x) * 4 + 3]];
const set = (b, x, y, c) => b.set(c, (y * 64 + x) * 4);
const CLEAR = [0, 0, 0, 0];

function faces(u, v, w, h, d) {
	return {
		top: [u + d, v, w, d], bottom: [u + d + w, v, w, d],
		right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + 2 * d + w, v + d, w, h],
	};
}
const inRect = (r, x, y) => x >= r[0] && y >= r[1] && x < r[0] + r[2] && y < r[1] + r[3];
function copyFlip(from, to, a, b) {
	for (let y = 0; y < a[3]; y++) for (let x = 0; x < a[2]; x++) set(to, b[0] + (b[2] - 1 - x), b[1] + y, get(from, a[0] + x, a[1] + y));
}
// is (x, y) on his right half of a box (front/top/bottom: the low-x half; back: the high-x half; the whole right face)
function rightHalf(box, x, y) {
	const f = faces(...box);
	if (inRect(f.right, x, y)) return true;
	for (const [k, low] of [['front', true], ['top', true], ['bottom', true], ['back', false]]) {
		const r = f[k];
		if (!inRect(r, x, y)) continue;
		const hw = r[2] >> 1;
		return low ? x < r[0] + hw : x >= r[0] + r[2] - hw;
	}
	return false;
}
// his right half of a box onto his left half (merged: the left keeps what it has where the right is clear)
function mirrorBox(b, box) {
	const f = faces(...box);
	const copy = Buffer.from(b);
	const flipMerge = (a, t) => {
		for (let y = 0; y < a[3]; y++) for (let x = 0; x < a[2]; x++) {
			const c = get(copy, a[0] + x, a[1] + y);
			if (c[3] > 0) set(b, t[0] + (t[2] - 1 - x), t[1] + y, c);
		}
	};
	for (const [k, low] of [['front', true], ['top', true], ['bottom', true], ['back', false]]) {
		const r = f[k], hw = r[2] >> 1;
		const lo = [r[0], r[1], hw, r[3]], hi = [r[0] + r[2] - hw, r[1], hw, r[3]];
		low ? flipMerge(lo, hi) : flipMerge(hi, lo);
	}
	flipMerge(f.right, f.left);
}
function mirrorLimb(b, r, l) {
	const fr = faces(...r), fl = faces(...l);
	const copy = Buffer.from(b);
	for (const k of ['top', 'bottom', 'front', 'back']) copyFlip(copy, b, fr[k], fl[k]);
	copyFlip(copy, b, fr.right, fl.left);
	copyFlip(copy, b, fr.left, fl.right);
}
function widen(slim) {
	const b = Buffer.from(slim);
	for (const [u, v] of [[40, 16], [32, 48], [40, 32], [48, 48]]) {
		for (let y = v; y < v + 16; y++) for (let x = u; x < u + 16; x++) set(b, x, y, CLEAR);
		const s = faces(u, v, 3, 12, 4), w = faces(u, v, 4, 12, 4);
		for (const k of Object.keys(s)) {
			const a = s[k], t = w[k];
			for (let y = 0; y < a[3]; y++) for (let x = 0; x < t[2]; x++) {
				const sx = a[2] === t[2] ? x : (x <= 1 ? x : x - 1); // 0,1,1,2
				set(b, t[0] + x, t[1] + y, get(slim, a[0] + sx, a[1] + y));
			}
		}
	}
	return b;
}
const lum = c => (c[0] + c[1] + c[2]) / 3;
const RA = [40, 16, 3, 12, 4], RS = [40, 32, 3, 12, 4], LA = [32, 48, 3, 12, 4], LS = [48, 48, 3, 12, 4];
const inBox = (box, x, y) => x >= box[0] && y >= box[1] && x < box[0] + 2 * (box[2] + box[4]) && y < box[1] + box[3] + box[4];

// ------------------------------------------------------------------ Black Form: the anti-magic only
{
	const { px } = png.read(path.join(SRC, 'pmc_mada_mada_black_clover.png'));
	const out = Buffer.alloc(64 * 64 * 4);
	// the black of the devil (and his red eye and veins); his brown/blonde hair, skin, white clothes and trousers are not
	const red = c => c[0] > 90 && c[1] < 60 && c[2] < 70;
	const anti = c => c[3] >= 128 && (lum(c) < 75 || (c[0] > 90 && c[1] < 60 && c[2] < 70));
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const c = get(px, x, y);
		if (!anti(c)) continue;
		let keep = false;
		if (y < 8) keep = false;                                                                // no hair on top: their own shows
		else if (y < 16 && x < 32) keep = red(c) && rightHalf([0, 0, 8, 8, 8], x, y);      // the face: the red eye and veins only
		else if (y < 16) keep = y >= 9 && y <= 13 && rightHalf([32, 0, 8, 8, 8], x, y);     // the hat layer: the devil mark round the eye
		else if (inBox(RA, x, y) || inBox(RS, x, y)) keep = true;                              // the whole devil's arm
		else if (x >= 16 && x < 40 && y >= 16 && y < 29) keep = rightHalf([16, 16, 8, 12, 4], x, y); // chest, not the belt
		else if (x >= 16 && x < 40 && y >= 32 && y < 44) keep = rightHalf([16, 32, 8, 12, 4], x, y); // the jacket layer, not its belt
		if (keep) set(out, x, y, c);
	}
	const full = Buffer.from(out);
	mirrorBox(full, [0, 0, 8, 8, 8]);
	mirrorBox(full, [32, 0, 8, 8, 8]);
	mirrorBox(full, [16, 16, 8, 12, 4]);
	mirrorBox(full, [16, 32, 8, 12, 4]);
	mirrorLimb(full, RA, LA);
	mirrorLimb(full, RS, LS);
	png.write(path.join(OUT, 'asta_black_marks_slim.png'), 64, 64, out);
	png.write(path.join(OUT, 'asta_black_marks.png'), 64, 64, widen(out));
	png.write(path.join(OUT, 'asta_black_marks_full_slim.png'), 64, 64, full);
	png.write(path.join(OUT, 'asta_black_marks_full.png'), 64, 64, widen(full));
}

// ------------------------------------------------------------------ Devil Union: the armour without his head and skin
{
	const { px } = png.read(path.join(SRC, 'pmc_asta_devil_union.png'));
	const out = Buffer.alloc(64 * 64 * 4);
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const c = get(px, x, y);
		if (c[3] < 128 || lum(c) > 150) continue;   // clear, or bare skin / white
		if (y < 16 && !(y >= 10 && y <= 11)) continue; // the head (both layers): only the band round the forehead, above the eyes
		set(out, x, y, c);
	}
	png.write(path.join(OUT, 'asta_union_armour_slim.png'), 64, 64, out);
	png.write(path.join(OUT, 'asta_union_armour.png'), 64, 64, widen(out));
}
console.log('wrote 6 overlays to', OUT);
