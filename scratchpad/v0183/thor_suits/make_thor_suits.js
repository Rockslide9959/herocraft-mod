// v0.18.3 Thor suit choice (N menu): the Infinity War and Thor (2012) looks for Thor's Armour, from two PlanetMinecraft skins.
//
//   node scratchpad/v0183/thor_suits/make_thor_suits.js
//
// User: "for the N menu in thor have him able to pick from 3 suits, the current suit and then these 2:
//   https://www.planetminecraft.com/skin/thor-infinity-war-glowing-eyes/ (remove the cape from the skin and put a cape model on)
//   https://www.planetminecraft.com/skin/thor-2012/ (remove the cape from the skin and put a cape model on)"
//
// Sources (NEVER modified, the files behind each page's download button, both 64x64 wide-arm skins):
//   thor_infinity_war_original.png  "Thor (Infinity War, Charged)"  .../thor-infinity-war-glowing-eyes/download/file/12328198/
//   thor_2012_original.png          "Thor (2012)"                   .../thor-2012/download/file/19308242/
//
// Same rules as the Classic suit (scratchpad/v0177/make_thor_skin.js, the user's v0.17.7 call "remove thors actual skin from the suit"):
// the suit stays, Thor the person (face, hair, beard, bare arms, hands) is cleared so the wearer's own skin shows through, and the
// painted cape is taken off -- the 3D cloth cape (client ThorCapeLayer) replaces it, dyed in the skin's own cape reds.
//
//  Infinity War: the cape is all on the second layer (the jacket back, the trouser backs, the top/bottom faces at the collar and the
//    hem) -> cleared, so the black armour of the first layer shows. Head cleared (no helmet in this skin). The skin's glowing eyes
//    (light-blue texels at face row 12) become a separate 64x64 emissive texture drawn over the wearer's own eyes
//    (client ThorSuitEyesLayer), so the Infinity War suit gives you Thor's charged eyes.
//  Thor (2012): the cape shows only as red strips -- over the shoulders, down both edges of the chest, at the top of the back and down
//    the outer side of each leg (the cape hanging behind, seen from the side). Second-layer strips are cleared; first-layer strips are
//    repainted with the tunic texel beside them. The red trim on the bracers (the arms) is the bracers' own and stays. Thor's long
//    blond hair lies down the back of the tunic: cleared on the second layer, repainted as tunic on the first. The open neck
//    at the front is cleared like the arms. Head cleared.
//
// Writes (assets/projecthero/):
//   textures/armor/thor_infinity_war.png, textures/armor/thor_2012.png    the suits (player-skin UV layout, geo/thor.geo.json)
//   textures/entity/thor_infinity_war_cape.png, textures/entity/thor_2012_cape.png   the 3D capes (FlowingCapeLayer 64x48 layout)
//   textures/entity/thor_infinity_war_eyes.png                           the emissive eyes (player-skin UV layout, head only)
const path = require('path');
const PNG = require('../../pnglib.js');

const ROOT = path.resolve(__dirname, '..', '..', '..');
const ASSETS = path.join(ROOT, 'src/main/resources/assets/projecthero/textures');

// ---- skin geometry: which box / face a texel is on ----
// [u0, v0, w, h, d, layer, part]
const BOXES = [
	[0, 0, 8, 8, 8, 1, 'head'], [32, 0, 8, 8, 8, 2, 'head'],
	[16, 16, 8, 12, 4, 1, 'body'], [16, 32, 8, 12, 4, 2, 'body'],
	[40, 16, 4, 12, 4, 1, 'rarm'], [40, 32, 4, 12, 4, 2, 'rarm'],
	[32, 48, 4, 12, 4, 1, 'larm'], [48, 48, 4, 12, 4, 2, 'larm'],
	[0, 16, 4, 12, 4, 1, 'rleg'], [0, 32, 4, 12, 4, 2, 'rleg'],
	[16, 48, 4, 12, 4, 1, 'lleg'], [0, 48, 4, 12, 4, 2, 'lleg'],
];
/** {part, layer, face, rect:[x0,y0,x1,y1]} for a texel, or null outside every box. */
function where(x, y) {
	for (const [u, v, w, h, d, layer, part] of BOXES) {
		const faces = {
			top: [u + d, v, u + d + w, v + d], bottom: [u + d + w, v, u + d + 2 * w, v + d],
			right: [u, v + d, u + d, v + d + h], front: [u + d, v + d, u + d + w, v + d + h],
			left: [u + d + w, v + d, u + 2 * d + w, v + d + h], back: [u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h],
		};
		for (const face in faces) {
			const r = faces[face];
			if (x >= r[0] && x < r[2] && y >= r[1] && y < r[3]) return { part, layer, face, rect: r };
		}
	}
	return null;
}

const isRed = (r, g, b) => r >= 40 && r > g * 1.5 && r > b * 1.5;
/** Flesh and blond/brown hair: warm, clearly red > green > blue, not grey and not the cape's reds. */
const isWarm = (r, g, b) => r >= 90 && r > g && g > b && r - b >= 35 && !isRed(r, g, b);
const isEye = (r, g, b) => b > 200 && b >= r && g > 180;

function load(file) {
	const img = PNG.read(path.join(__dirname, file));
	if (img.W !== 64 || img.H !== 64) throw new Error(file + ': expected 64x64');
	return img;
}

/** Copies the nearest kept texel of the same face (down the column first, then up, then along the row). */
function fillFromNeighbour(px, src, flagged, x, y, rect, prefer) {
	const ok = (sx, sy) => sx >= rect[0] && sx < rect[2] && sy >= rect[1] && sy < rect[3] && !flagged[sy * 64 + sx]
		&& src[(sy * 64 + sx) * 4 + 3] > 0;
	const order = prefer === 'row'
		? [[1, 0], [-1, 0], [0, 1], [0, -1]]
		: [[0, 1], [0, -1], [1, 0], [-1, 0]];
	for (let dist = 1; dist < 12; dist++) {
		for (const [dx, dy] of order) {
			const sx = x + dx * dist, sy = y + dy * dist;
			if (ok(sx, sy)) {
				const i = (y * 64 + x) * 4, j = (sy * 64 + sx) * 4;
				px[i] = src[j]; px[i + 1] = src[j + 1]; px[i + 2] = src[j + 2]; px[i + 3] = 255;
				return true;
			}
		}
	}
	return false;
}

// ================= Infinity War =================
{
	const { W, px } = load('thor_infinity_war_original.png');
	const src = Buffer.from(px);
	const eyes = Buffer.alloc(64 * 64 * 4);
	const counts = { head: 0, eyes: 0, cape: 0, skin: 0, stray: 0 };
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const i = (y * W + x) * 4;
		if (!src[i + 3]) continue;
		const r = src[i], g = src[i + 1], b = src[i + 2];
		const at = where(x, y);
		const clear = () => { px[i] = px[i + 1] = px[i + 2] = px[i + 3] = 0; };
		if (!at) { clear(); counts.stray++; continue; } // a few marker texels outside every box
		if (at.part === 'head') {
			// the eyes go to the emissive texture, on the first layer's face (the second layer's two bright centres fold into it)
			if (isEye(r, g, b)) {
				const fx = at.layer === 2 ? x - 32 : x;
				const k = (y * 64 + fx) * 4;
				const bright = at.layer === 2 || eyes[k + 3] > 0;
				eyes[k] = bright ? 225 : Math.min(255, r + 20);
				eyes[k + 1] = bright ? 246 : Math.min(255, g + 12);
				eyes[k + 2] = 255;
				eyes[k + 3] = 255;
				counts.eyes++;
			}
			clear(); counts.head++;
			continue;
		}
		if (at.layer === 2 && isRed(r, g, b)) { clear(); counts.cape++; continue; }
		if (isWarm(r, g, b)) { clear(); counts.skin++; continue; } // the hands
	}
	PNG.write(path.join(ASSETS, 'armor/thor_infinity_war.png'), 64, 64, px);
	PNG.write(path.join(ASSETS, 'entity/thor_infinity_war_eyes.png'), 64, 64, eyes);
	console.log('infinity war:', JSON.stringify(counts));
}

// ================= Thor (2012) =================
{
	const { W, px } = load('thor_2012_original.png');
	const src = Buffer.from(px);
	const counts = { head: 0, capeOver: 0, capeRepaint: 0, skin: 0, hairOver: 0, hairRepaint: 0, stray: 0, unfilled: 0 };
	const flagged = new Uint8Array(64 * 64);
	const repaint = [];
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const i = (y * W + x) * 4;
		if (!src[i + 3]) continue;
		const r = src[i], g = src[i + 1], b = src[i + 2];
		const at = where(x, y);
		const clear = () => { px[i] = px[i + 1] = px[i + 2] = px[i + 3] = 0; };
		if (!at) { clear(); counts.stray++; continue; }
		if (at.part === 'head') { clear(); counts.head++; continue; }
		const arm = at.part === 'rarm' || at.part === 'larm';
		if (isRed(r, g, b)) {
			if (arm) continue; // the bracers' red trim
			if (at.layer === 2) { clear(); counts.capeOver++; continue; }
			flagged[y * 64 + x] = 1; repaint.push([x, y, at, 'cape']);
			continue;
		}
		if (isWarm(r, g, b)) {
			// the bare arms, the second layer's hair and the open neck at the front: cleared, so the wearer's own skin shows
			if (arm || at.layer === 2 || at.face === 'front') { clear(); counts[arm || at.face === 'front' ? 'skin' : 'hairOver']++; continue; }
			flagged[y * 64 + x] = 1; repaint.push([x, y, at, 'hair']); // hair down the back / over the shoulders of the tunic
		}
	}
	for (const [x, y, at, what] of repaint) {
		// side strips run down the leg: fill along the row from the face's other edge; the rest from the tunic below
		const prefer = at.face === 'right' || at.face === 'left' || at.face === 'front' ? 'row' : 'col';
		if (fillFromNeighbour(px, src, flagged, x, y, at.rect, prefer)) counts[what === 'cape' ? 'capeRepaint' : 'hairRepaint']++;
		else { const i = (y * 64 + x) * 4; px[i] = 24; px[i + 1] = 30; px[i + 2] = 48; px[i + 3] = 255; counts.unfilled++; }
	}
	PNG.write(path.join(ASSETS, 'armor/thor_2012.png'), 64, 64, px);
	console.log('2012:', JSON.stringify(counts));
}

// ================= the capes (FlowingCapeLayer layout, 64x48: u 0..31 the outside, u 32..63 the lining) =================
// The classic generator (v0177/make_thor_skin.js) with each skin's own cape reds: soft vertical folds, a darker band under the collar
// and a darker hem; the lining in the shadowed reds.
function cape(file, pal, seed0) {
	const CW = 64, CH = 48;
	const out = Buffer.alloc(CW * CH * 4);
	const lerp = (a, b, t) => a + (b - a) * t;
	const mix = (a, b, t) => [lerp(a[0], b[0], t), lerp(a[1], b[1], t), lerp(a[2], b[2], t)];
	const { J, K, L, M, V, D } = pal;
	let seed = seed0;
	const rnd = () => ((seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff);
	for (let y = 0; y < CH; y++) for (let x = 0; x < CW; x++) {
		const lining = x >= 32;
		const u = (x % 32) / 32;
		const fold = 0.5 + 0.5 * Math.sin(u * Math.PI * 6 + 0.6) * (0.55 + 0.45 * (y / CH));
		let c = lining ? mix(V, M, fold * 0.7) : mix(L, mix(K, J, 0.45), fold);
		if (y <= 1) c = mix(c, lining ? D : L, 0.6);
		if (y >= CH - 2) c = mix(c, lining ? D : M, y === CH - 1 ? 0.75 : 0.45);
		const n = (rnd() - 0.5) * 6;
		const i = (y * CW + x) * 4;
		out[i] = Math.max(0, Math.min(255, Math.round(c[0] + n)));
		out[i + 1] = Math.max(0, Math.min(255, Math.round(c[1] + n * 0.3)));
		out[i + 2] = Math.max(0, Math.min(255, Math.round(c[2] + n * 0.3)));
		out[i + 3] = 255;
	}
	PNG.write(path.join(ASSETS, 'entity/' + file), CW, CH, out);
	console.log('cape:', file);
}
// Infinity War: the deep maroon of its painted cape (texels 47..114 red, ~3.3x the green)
cape('thor_infinity_war_cape.png', {
	J: [114, 34, 34], K: [101, 29, 29], L: [88, 25, 25], M: [72, 20, 20], V: [58, 16, 16], D: [44, 11, 11] }, 11);
// Thor (2012): its strips' brighter brick red (98..123 red, ~2.8x the green)
cape('thor_2012_cape.png', {
	J: [128, 44, 44], K: [118, 40, 40], L: [107, 36, 36], M: [96, 32, 32], V: [82, 27, 27], D: [62, 20, 20] }, 23);
