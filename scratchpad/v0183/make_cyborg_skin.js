// v0.18.3 Cyborg's look: the "Cyborg (DC Comics)" skin from PlanetMinecraft with Victor Stone the person taken out, so the wearer's
// own face and hair show on the human half of the head.
//
//   node scratchpad/v0183/make_cyborg_skin.js
//
// History: the user asked for https://www.planetminecraft.com/skin/cyborg-dc-comics-5363438/ as the new Cyborg skin, machine parts
// from it and the player's own skin on the human parts (the same composite rule as v0.17.7). It replaces the Teen Titans skin
// (scratchpad/v0177/make_cyborg_skin.js).
//
// Source (NEVER modified): scratchpad/v0183/cyborg_dc_skin_original.png -- the 64x64 file behind the page's download button
// (page model: Steve = WIDE 4-pixel arms): planetminecraft.com/skin/cyborg-dc-comics-5363438/download/file/15067119/
// (planetminecraft.com sits behind a Cloudflare check: curl gets a 403, so it was fetched from inside a real browser tab.)
// Borrowed skin: it ships publicly like the others (CLAUDE.md), the source is noted here and in CyborgRender.
//
// Writes (all 64x64, the vanilla player-skin UV layout, both layers):
//   textures/entity/cyborg/cyborg.png        the machine parts, wide arms (transparent = the wearer's skin shows)
//   textures/entity/cyborg/cyborg_slim.png   the same remapped to the slim (3-pixel arm) layout
//   textures/entity/cyborg/cyborg_glow.png   the red lights on the head (emissive pass, head + hat only)
// and the offline previews in docs/screenshots/v0.18.3/cyborg_skin/.
//
// Texel rules (from the source's own palette -- 25 colours, greys / blacks / reds plus a few human ones):
//  * Victor's skin is four browns (74,41,23 / 85,47,27 / 89,49,28 / 18,8,2): the human half of the face (front x 8-11) and the
//    cheek strip on the right side of the head. All on the head; cleared.
//  * His eye white (221,221,221) at (9,12). Cleared.
//  * His hair is pure black (0,0,0) on the human half of the head only: top x 8-11, and rows 8-15 at x 0-11 (right side + human
//    half of the face, eyebrow included) and x 28-31 (the back of the head behind it), and the same spots on the hat layer
//    (the strip of hair over the forehead, hat x 41-43 row 9). Cleared. Black elsewhere (the body's
//    joints and trims, the metal half of the head) is armour and stays.
//  * Everything else is Cyborg -- the grey plating and its shades, the dark joints, the red eye / chest core / leg lights (the
//    148-alpha reds on the second layer are lens covers and stay). Kept as is.
const fs = require('fs');
const path = require('path');
const PNG = require('../pnglib.js');
const preview = require('../v0177/skin_preview.js');

const ROOT = path.resolve(__dirname, '..', '..');
const SRC = path.join(__dirname, 'cyborg_dc_skin_original.png');
const TEX = path.join(ROOT, 'src/main/resources/assets/projecthero/textures/entity/cyborg');
const SHOTS = path.join(ROOT, 'docs/screenshots/v0.18.3/cyborg_skin');

const img = PNG.read(SRC);
const W = img.W, H = img.H;
if (W !== 64 || H !== 64) throw new Error('expected a 64x64 skin, got ' + W + 'x' + H);
const src = Buffer.from(img.px); // untouched copy to read from
const px = Buffer.from(img.px);

const rgb = (b, x, y) => { const i = (y * W + x) * 4; return b[i] + ',' + b[i + 1] + ',' + b[i + 2]; };
const alpha = (b, x, y) => b[(y * W + x) * 4 + 3];
const clear = (b, x, y) => { const i = (y * W + x) * 4; b[i] = b[i + 1] = b[i + 2] = b[i + 3] = 0; };

const HUMAN = new Set(['74,41,23', '85,47,27', '89,49,28', '18,8,2', '221,221,221']);
const hairZone0 = (x, y) => (y < 8 && x >= 8 && x < 12) || (y >= 8 && y < 16 && (x < 12 || (x >= 28 && x < 32)));
// the same zone on the hat layer (32 to the right): the hair's second layer over the forehead
const hairZone = (x, y) => y < 16 && (hairZone0(x, y) || (x >= 32 && hairZone0(x - 32, y)));
const isRed = (b, x, y) => { const i = (y * W + x) * 4; return b[i + 3] > 0 && b[i] > 150 && b[i + 1] < 40 && b[i + 2] < 40; };

let cleared = 0, offHead = 0;
for (let y = 0; y < H; y++) {
	for (let x = 0; x < W; x++) {
		if (!alpha(src, x, y)) continue;
		const k = rgb(src, x, y);
		if (HUMAN.has(k) || (k === '0,0,0' && hairZone(x, y))) {
			if (y >= 16) offHead++;
			clear(px, x, y);
			cleared++;
		}
	}
}
if (offHead) throw new Error(offHead + ' human texels off the head base -- check the rules');
console.log('cleared ' + cleared + ' texels');

// ---- the glow: the red lights on the head (base and hat layer), at their own alpha ----
const glow = Buffer.alloc(W * H * 4);
let lit = 0;
for (let y = 0; y < 16; y++) {
	for (let x = 0; x < 64; x++) {
		if (isRed(src, x, y)) {
			const i = (y * W + x) * 4;
			glow.set([src[i], src[i + 1], src[i + 2], src[i + 3]], i);
			lit++;
		}
	}
}
if (!lit) throw new Error('no red eye found');
console.log('glow: ' + lit + ' texels');

// ---- slim: drop the arm column against the body on the front, back, top and bottom faces (same remap as v0.17.7 and
// CyborgSkinComposite.slimOf) ----
function slimOf(buf) {
	const out = Buffer.from(buf);
	const copy = (fx, fy, tx, ty) => { const f = (fy * W + fx) * 4, t = (ty * W + tx) * 4; out.set(buf.subarray(f, f + 4), t); };
	const arms = [[40, 16, true], [40, 32, true], [32, 48, false], [48, 48, false]];
	for (const [u, v, right] of arms) {
		for (let y = v; y < v + 16; y++) for (let x = u; x < u + 16; x++) clear(out, x, y);
		const keep4 = drop => [0, 1, 2, 3].filter(i => i !== drop);
		const dropFront = right ? 3 : 0, dropBack = right ? 0 : 3, dropTop = right ? 3 : 0;
		for (let y = v; y < v + 4; y++) {
			keep4(dropTop).forEach((c, i) => copy(u + 4 + c, y, u + 4 + i, y)); // top
			keep4(dropTop).forEach((c, i) => copy(u + 8 + c, y, u + 7 + i, y)); // bottom
		}
		for (let y = v + 4; y < v + 16; y++) {
			for (let i = 0; i < 4; i++) copy(u + i, y, u + i, y); // right side
			keep4(dropFront).forEach((c, i) => copy(u + 4 + c, y, u + 4 + i, y)); // front
			for (let i = 0; i < 4; i++) copy(u + 8 + i, y, u + 7 + i, y); // left side
			keep4(dropBack).forEach((c, i) => copy(u + 12 + c, y, u + 11 + i, y)); // back
		}
	}
	return out;
}
const slim = slimOf(px);

PNG.write(path.join(TEX, 'cyborg.png'), W, H, px);
PNG.write(path.join(TEX, 'cyborg_slim.png'), W, H, slim);
PNG.write(path.join(TEX, 'cyborg_glow.png'), W, H, glow);
console.log('wrote cyborg.png, cyborg_slim.png, cyborg_glow.png');

fs.mkdirSync(SHOTS, { recursive: true });
const asImg = buf => ({ W, H, px: buf });
preview.render([asImg(src), asImg(px)], path.join(SHOTS, 'original_vs_processed.png'));
preview.render([asImg(slim)], path.join(SHOTS, 'processed_slim.png'), { slim: true });
console.log('previews in ' + path.relative(ROOT, SHOTS));
