// v0.18.5: the Avatar of Order's textures, made from the player's own Doctor Fate suit so the giant wears exactly that armour.
//   node scratchpad/doctorfate/build_avatar_texture_v0185.js
// Writes (textures/entity/doctor_fate/):
//   avatar.png / avatar_slim.png   suit.png / suit_slim.png turned to a spectral gold: every texel's brightness mapped onto a
//                                  gold ramp (the navy suit becomes deep bronze, the gold trim bright gold, the eye slits near
//                                  white), and every empty texel of the BASE layer (the helmet's side openings, where the
//                                  wearer's own skin shows on a player) filled with dim amber, so the projection has no holes.
//                                  Empty texels are written as transparent BLACK (rgb 0): the avatar's additive glow pass adds
//                                  texture rgb, so nothing invisible may carry colour.
//   avatar_eyes.png                only the helmet's eye-slit texels (white on the head's front face), for the eye glow.
'use strict';
const P = require('../pnglib.js');
const DIR = 'src/main/resources/assets/projecthero/textures/entity/doctor_fate/';

const RAMP = [[0.0, 0x6e400c], [0.2, 0xb07420], [0.5, 0xe2a836], [0.75, 0xffd050], [1.0, 0xfff8e0]];
const FILL = [0xa0, 0x6a, 0x1c];

function ramp(l) {
	for (let i = 1; i < RAMP.length; i++) {
		if (l <= RAMP[i][0]) {
			const [a, ca] = RAMP[i - 1], [b, cb] = RAMP[i], t = (l - a) / (b - a);
			return [16, 8, 0].map(s => Math.round(((ca >> s) & 255) * (1 - t) + ((cb >> s) & 255) * t));
		}
	}
	return [0xff, 0xf8, 0xe0];
}

/** The base-layer faces of a box at (u, v), w x h x d texels. */
function faces(u, v, w, h, d) {
	return [[u + d, v, w, d], [u + d + w, v, w, d], [u, v + d, 2 * d + 2 * w, h]];
}

function baseRects(slim) {
	const a = slim ? 3 : 4;
	return [
		...faces(0, 0, 8, 8, 8), // head
		...faces(16, 16, 8, 12, 4), // body
		...faces(40, 16, a, 12, 4), // right arm
		...faces(32, 48, a, 12, 4), // left arm
		...faces(0, 16, 4, 12, 4), // right leg
		...faces(16, 48, 4, 12, 4), // left leg
	];
}

function build(src, out, slim) {
	const r = P.read(DIR + src);
	const o = Buffer.alloc(r.W * r.H * 4);
	const base = new Uint8Array(r.W * r.H);
	for (const [x0, y0, w, h] of baseRects(slim)) {
		for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) base[y * r.W + x] = 1;
	}
	for (let i = 0; i < r.W * r.H; i++) {
		const a = r.px[i * 4 + 3];
		if (a < 8) {
			if (base[i]) {
				o.set([...FILL, 255], i * 4);
			}
			continue;
		}
		const l = (0.299 * r.px[i * 4] + 0.587 * r.px[i * 4 + 1] + 0.114 * r.px[i * 4 + 2]) / 255;
		o.set([...ramp(Math.min(1, l * 1.05)), base[i] ? 255 : a], i * 4);
	}
	P.write(DIR + out, r.W, r.H, o);
	console.log('wrote', out);
}

build('suit.png', 'avatar.png', false);
build('suit_slim.png', 'avatar_slim.png', true);

// the eye slits: near-white texels on the head's front face (8..16, 8..16)
const s = P.read(DIR + 'suit.png');
const e = Buffer.alloc(64 * 64 * 4);
let n = 0;
for (let y = 8; y < 16; y++) for (let x = 8; x < 16; x++) {
	const i = (y * 64 + x) * 4;
	if (s.px[i + 3] > 200 && s.px[i] > 220 && s.px[i + 1] > 220 && s.px[i + 2] > 220) {
		e.set([255, 250, 225, 255], i);
		n++;
	}
}
P.write(DIR + 'avatar_eyes.png', 64, 64, e);
console.log('wrote avatar_eyes.png with', n, 'eye texels');
