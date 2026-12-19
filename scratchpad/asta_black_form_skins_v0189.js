// v0.18.10 Asta Black Form skins from the PlanetMinecraft skin "Asta Devil Contract (Black Clover)"
// https://www.planetminecraft.com/skin/asta-devil-contract-black-clover/ (file 14104252, a slim-arm 64x64 skin with both layers).
//
//   node scratchpad/asta_black_form_skins_v0189.js <pmc skin.png>
//
// writes textures/entity/asta/:
//   asta_black_partial_slim.png  the PMC skin as it is (one wing: the devil's marks, black hair and red-black arm on his right)
//   asta_black_partial.png       the same with 4-px arms for wide-model players
//   asta_black_full_slim.png     evolved (two wings): his right side mirrored onto his left, so both sides match
//   asta_black_full.png          the same, wide
const fs = require('fs'), path = require('path');
const png = require('./pnglib.js');
const src = process.argv[2];
const OUT = path.join(__dirname, '..', 'src/main/resources/assets/projecthero/textures/entity/asta');
const { W, H, px } = png.read(src);
if (W !== 64 || H !== 64) throw new Error('want a 64x64 skin, got ' + W + 'x' + H);

const get = (b, x, y) => [b[(y * 64 + x) * 4], b[(y * 64 + x) * 4 + 1], b[(y * 64 + x) * 4 + 2], b[(y * 64 + x) * 4 + 3]];
const set = (b, x, y, c) => b.set(c, (y * 64 + x) * 4);

// a box's six faces as [u, v, w, h]; "right" is the face toward his right (-x), "left" toward his left
function faces(u, v, w, h, d) {
	return {
		top: [u + d, v, w, d], bottom: [u + d + w, v, w, d],
		right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + 2 * d + w, v + d, w, h],
	};
}
// copy rect a of `from` into rect b of `to`, flipped left-right
function copyFlip(from, to, a, b) {
	for (let y = 0; y < a[3]; y++) for (let x = 0; x < a[2]; x++) set(to, b[0] + (b[2] - 1 - x), b[1] + y, get(from, a[0] + x, a[1] + y));
}
// within one box (head, body): his right half onto his left half
function mirrorBox(b, box) {
	const f = faces(...box);
	const half = (r, rightHalfIsLow) => {
		const hw = r[2] >> 1;
		const lo = [r[0], r[1], hw, r[3]], hi = [r[0] + r[2] - hw, r[1], hw, r[3]];
		return rightHalfIsLow ? [lo, hi] : [hi, lo];
	};
	const copy = Buffer.from(b);
	for (const [k, low] of [['front', true], ['top', true], ['bottom', true], ['back', false]]) {
		const [from, to] = half(f[k], low);
		copyFlip(copy, b, from, to);
	}
	copyFlip(copy, b, f.right, f.left);
}
// a right limb onto the left one
function mirrorLimb(b, r, l) {
	const fr = faces(...r), fl = faces(...l);
	const copy = Buffer.from(b);
	for (const k of ['top', 'bottom', 'front', 'back']) copyFlip(copy, b, fr[k], fl[k]);
	copyFlip(copy, b, fr.right, fl.left);
	copyFlip(copy, b, fr.left, fl.right);
}
// slim (3-px) arms to wide (4-px): the middle column doubled on the 3-wide faces
function widen(slim) {
	const b = Buffer.from(slim);
	for (const [u, v] of [[40, 16], [32, 48], [40, 32], [48, 48]]) {
		for (let y = v; y < v + 16; y++) for (let x = u; x < u + 16; x++) set(b, x, y, [0, 0, 0, 0]);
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

const partialSlim = Buffer.from(px);
const fullSlim = Buffer.from(px);
mirrorBox(fullSlim, [0, 0, 8, 8, 8]);      // head
mirrorBox(fullSlim, [32, 0, 8, 8, 8]);     // hat
mirrorBox(fullSlim, [16, 16, 8, 12, 4]);   // body
mirrorBox(fullSlim, [16, 32, 8, 12, 4]);   // jacket
mirrorLimb(fullSlim, [40, 16, 3, 12, 4], [32, 48, 3, 12, 4]); // arm
mirrorLimb(fullSlim, [40, 32, 3, 12, 4], [48, 48, 3, 12, 4]); // sleeve
mirrorLimb(fullSlim, [0, 16, 4, 12, 4], [16, 48, 4, 12, 4]);  // leg
mirrorLimb(fullSlim, [0, 32, 4, 12, 4], [0, 48, 4, 12, 4]);   // pants

png.write(path.join(OUT, 'asta_black_partial_slim.png'), 64, 64, partialSlim);
png.write(path.join(OUT, 'asta_black_partial.png'), 64, 64, widen(partialSlim));
png.write(path.join(OUT, 'asta_black_full_slim.png'), 64, 64, fullSlim);
png.write(path.join(OUT, 'asta_black_full.png'), 64, 64, widen(fullSlim));
console.log('wrote 4 skins to', OUT);
