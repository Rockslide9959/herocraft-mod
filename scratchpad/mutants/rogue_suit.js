// node scratchpad/mutants/rogue_suit.js -- Rogue's suit: geo, the worn texture (gloves on and off), the first-person arm textures, the
// four icons. Two texture pixels per model pixel. Everything is painted here.
'use strict';
const fs = require('fs'), P = require('../pnglib.js');
const A = 'src/main/resources/assets/projecthero/';
const U = 128, K = 2, W = U * K;

// ---------------------------------------------------------------- paint
const hash = (x, y, s) => { let h = (x * 374761393 + y * 668265263 + s * 982451653) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };
function noise(x, y, s) { const xi = Math.floor(x), yi = Math.floor(y), f = t => t * t * (3 - 2 * t), a = f(x - xi), b = f(y - yi);
	return (hash(xi, yi, s) * (1 - a) + hash(xi + 1, yi, s) * a) * (1 - b) + (hash(xi, yi + 1, s) * (1 - a) + hash(xi + 1, yi + 1, s) * a) * b; }
const ramp = (cs, t) => { t = Math.max(0, Math.min(1, t)); return cs[Math.min(cs.length - 1, Math.floor(t * cs.length))]; };
const hex = s => s.split(' ').map(h => [parseInt(h.slice(0, 2), 16), parseInt(h.slice(2, 4), 16), parseInt(h.slice(4, 6), 16), 255]);
const NONE = [0, 0, 0, 0];
const GREEN = hex('0f3d22 15502c 1b6638 227c43 2c934f 43ab64'), YELLOW = hex('8f5a0c b87a12 d99a1c efb72a f9cf47 ffe37c');
const LEATHER = hex('2c1a10 3b2416 4b2f1d 5c3b25 6f492e 875c3b'), LINING = hex('6b5236 846846 9d8058 b5976c'), HAIR = hex('2b1710 3d2115 512c1b 673a22 7f4a2b 9a5f38');
const WHITE = hex('a9a4a6 c4c0c2 dcd9db eeecee fbfafb'), METAL = hex('5a5448 8d8470 c2b88f ece3bd'), SKIN = hex('b98362 cf9a78 dfae8c ebc0a0');
/** Light for a face: sides darker, underside darkest, a little roundness, soft folds. */
function lit(c, s, base = 0.58) {
	const { f, x, y, w, h } = c, edge = Math.abs((x + 0.5) / w - 0.5) * 2;
	let t = base + { up: 0.16, down: -0.3, front: 0.06, back: -0.02, left: -0.06, right: -0.06 }[f];
	t -= edge * edge * 0.14; t -= (y / h) * 0.12; t += (noise(x * 0.45, y * 0.3, s) - 0.5) * 0.28 + (hash(x, y, s) - 0.5) * 0.09;
	return t;
}
const cloth = (cs, s, base) => c => ramp(cs, lit(c, s, base));
function leather(c, s = 5, base = 0.5) { let t = lit(c, s, base) + (noise(c.x * 0.8 + c.y * 0.5, c.y * 0.8 - c.x * 0.3, s + 9) - 0.5) * 0.3; return ramp(LEATHER, t); }
function hair(cs, c, s, base = 0.5) { // strands running down (or front to back on top)
	const wob = Math.sin(c.y * 0.35 + s) * 1.2, t = base + (noise((c.x + wob) * 0.95, c.y * 0.12, s) - 0.5) * 0.75 + (hash(Math.round(c.x + wob), 3, s) - 0.5) * 0.25;
	return ramp(cs, t + { up: 0.12, down: -0.3, front: 0.05, back: 0, left: -0.04, right: -0.04 }[c.f] - (c.y / c.h) * 0.18 + (c.f !== 'up' && Math.abs(c.y - c.h * 0.22) < 1.6 ? 0.14 : 0));
}

// ---------------------------------------------------------------- model. Bedrock space: y up, the face looks to -z, her right is -x
const bones = {}, cubes = [];
const bone = (n, pivot) => { bones[n] = { name: n, pivot, cubes: [] }; };
bone('armorHead', [0, 24, 0]); bone('armorBody', [0, 24, 0]); bone('armorRightArm', [-5, 22, 0]); bone('armorLeftArm', [5, 22, 0]);
bone('armorRightLeg', [-2, 12, 0]); bone('armorLeftLeg', [2, 12, 0]); bone('armorRightBoot', [-2, 12, 0]); bone('armorLeftBoot', [2, 12, 0]);
/** paint({f face, x, y, w, h in texture pixels, left to right as seen from outside}) -> rgba */
function cube(b, origin, size, inflate, paint, rot) { cubes.push({ b, origin, size, inflate, paint, rot }); }

// --- head: the hair. The face stays the player's own.
cube('armorHead', [-4, 24, -4], [8, 8, 8], 0.5, c => {
	const X = c.x / K, Y = c.y / K;
	if (c.f === 'down') return NONE;
	if (c.f === 'front') { // a parted fringe
		const d = Math.abs(X - 4), edge = 1.1 + d * 0.42 + (d > 3 ? (d - 3) * 5 : 0);
		if (Y > edge) return NONE;
		return hair(d < 1.6 ? WHITE : HAIR, c, 11);
	}
	if (c.f === 'left' || c.f === 'right') { // the front edge is next to the face
		const fromFace = c.f === 'right' ? 8 - X : X; // (right face: the face is on its right edge)
		if (Y > 2.4 && fromFace < 1.4) return NONE;
		return hair(fromFace < 2.4 && Y > 1.2 ? WHITE : HAIR, c, 12, 0.48);
	}
	if (c.f === 'up') return hair(Math.abs(X - 4) < 1.6 - (8 - Y) * 0.1 ? WHITE : HAIR, c, 13);
	return hair(HAIR, c, 14);
});
const brown = (s, base) => c => hair(HAIR, c, s, base), white = s => c => hair(WHITE, c, s, 0.62);
// the big 90s volume
cube('armorHead', [-4, 32, -4], [8, 1, 8], 0.35, c => hair(c.f === 'up' && Math.abs(c.x / K - 4) < 1.3 ? WHITE : HAIR, c, 21));
cube('armorHead', [-2, 31, -5], [2, 2, 5], 0.2, white(22), [[-1, 32, -1], [-6, 0, -9]]);
cube('armorHead', [0, 31, -5], [2, 2, 5], 0.2, white(23), [[1, 32, -1], [-6, 0, 9]]);
cube('armorHead', [-5, 31, -5], [3, 1, 4], 0.35, brown(24, 0.56), [[-2, 32, -4], [0, 0, -15]]);
cube('armorHead', [2, 31, -5], [3, 1, 4], 0.35, brown(25, 0.56), [[2, 32, -4], [0, 0, 15]]);
for (const s of [-1, 1]) {
	const x = (a, w) => s < 0 ? -a - w : a;
	cube('armorHead', [x(4, 1), 22, -2], [1, 10, 6], 0.25, brown(30 + s, 0.46), [[s * 4, 32, 0], [0, 0, s * -5]]); // beside the face, flaring out
	cube('armorHead', [x(4, 1), 21, -4], [1, 9, 2], 0.12, white(33 + s), [[s * 4, 30, -3], [0, 0, s * -7]]); // the white locks framing it
	cube('armorHead', [x(3, 2), 17, 4], [2, 9, 2], 0.2, brown(36 + s, 0.44), [[s * 4, 26, 5], [0, 0, s * -8]]);
}
cube('armorHead', [-4, 20, 4], [8, 12, 2], 0.3, brown(40));
cube('armorHead', [-3, 15, 4], [6, 5, 2], 0.2, c => c.f === 'down' || c.y > c.h - 1 - 5 * noise(c.x * 0.6, 1, 4) && c.f !== 'up' ? NONE : hair(HAIR, c, 41, 0.42), [[0, 20, 5], [-7, 0, 0]]);
// the headband, over the hair
cube('armorHead', [-4, 29, -4], [8, 1, 8], 0.72, c => c.f === 'up' || c.f === 'down' ? NONE : c.y === 0 ? GREEN[4] : ramp(GREEN, lit(c, 51, 0.55)));

// --- body: green down the middle, yellow flanks
function torso(c) {
	const X = c.x / K, Y = c.y / K, d = Math.abs(X - 4);
	if (c.f === 'front' || c.f === 'back') {
		const half = Y < 4 ? 2.2 + (4 - Y) * 0.35 : Y < 8 ? 2.2 - (Y - 4) * 0.18 : 1.5 + (Y - 8) * 0.3;
		if (Math.abs(d - half) < 0.26) return GREEN[0];
		let t = lit(c, 61, 0.56);
		if (c.f === 'front') { // soft shape
			t += Y > 2.5 && Y < 5 && d > 0.6 ? 0.1 : 0; t -= Y > 5 && Y < 5.6 ? 0.16 : 0; t -= d < 0.25 && Y > 5.6 ? 0.1 : 0;
		}
		return ramp(d < half ? GREEN : YELLOW, t);
	}
	return ramp(YELLOW, lit(c, 62, 0.5));
}
cube('armorBody', [-4, 12, -2], [8, 12, 4], 0.28, torso);
// the belt sits low and crooked, with the X buckle
cube('armorBody', [-4, 12, -2], [8, 1, 4], 0.5, c => c.f === 'up' || c.f === 'down' ? LEATHER[1] : c.y === 0 ? LEATHER[4] : c.x % 5 === 2 ? METAL[2] : leather(c, 63, 0.35), [[0, 12.5, 0], [0, 0, 4]]);
cube('armorBody', [-1.5, 11.2, -3.3], [3, 3, 1], 0, c => {
	if (c.f !== 'front') return METAL[0];
	const x = c.x - 2.5, y = c.y - 2.5, r = Math.hypot(x, y);
	return r > 3.4 ? NONE : r > 2.3 ? METAL[y < 0 ? 3 : 1] : Math.abs(Math.abs(x) - Math.abs(y)) < 0.4 ? [40, 20, 16, 255] : [196, 40, 34, 255];
}, [[0, 12.5, -3], [0, 0, 4]]);
// the jacket: a cropped shell, open at the front, with real flaps, lapels, collar and waistband
const seam = (c, col, on) => on ? col : leather(c);
cube('armorBody', [-4, 15, -2], [8, 9, 4], 0.7, c => {
	const X = c.x / K, Y = c.y / K;
	if (c.f === 'front') return Math.abs(X - 4) < 2.1 ? NONE : leather(c, 71);
	if (c.f === 'up') return Math.hypot((X - 4) / 2.6, (Y - 2) / 1.7) < 1 ? NONE : leather(c, 72, 0.6);
	if (c.f === 'down') return Math.abs(X - 4) < 4 ? LEATHER[0] : LEATHER[1];
	if (c.f === 'back') return seam(c, LEATHER[c.y % 2 ? 0 : 4], c.y === 5 || Math.abs(X - 1.25) < 0.26 && Y > 2.5 || Math.abs(X - 6.75) < 0.26 && Y > 2.5);
	return leather(c, 73, 0.42);
});
for (const s of [-1, 1]) {
	const x = (a, w) => s < 0 ? -a - w : a, inner = c => s < 0 ? c.w - 1 - c.x : c.x; // pixels from the opening (front face; her right is the viewer's left)
	cube('armorBody', [x(2, 3), 15, -4], [3, 9, 1], 0.05, c => {
		if (c.f === 'front') { if (inner(c) === 0) return METAL[c.y % 2 ? 0 : 2]; // the zip
			return seam(c, LEATHER[0], inner(c) === 2 && c.y > 8 || c.y === 11 && inner(c) > 2); }
		return c.f === 'back' ? LINING[1] : leather(c, 74, 0.4);
	}, [[s * 5, 19, -3], [0, s * -9, 0]]);
	cube('armorBody', [x(1.4, 2), 19, -4.6], [2, 5, 1], -0.08, c => c.f === 'front' ? (c.y >= c.h - 1 - inner(c) * 0.0 && inner(c) > 1 ? NONE : inner(c) === 0 || c.y === c.h - 1 ? LEATHER[5] : leather(c, 75, 0.62)) : leather(c, 75, 0.35), [[s * 3.4, 24, -4], [0, s * -9, s * 14]]);
	cube('armorBody', [x(3.6, 1), 23, -3], [1, 3, 5], 0.02, c => c.f === 'up' ? LEATHER[5] : (s < 0 ? c.f === 'left' : c.f === 'right') ? ramp(LINING, lit(c, 76)) : leather(c, 76, 0.6), [[s * 4, 23, 0], [0, 0, s * -10]]);
}
cube('armorBody', [-4, 23, 2], [8, 3, 1], 0.05, c => c.f === 'up' ? LEATHER[5] : c.f === 'front' ? ramp(LINING, lit(c, 77)) : leather(c, 77, 0.6), [[0, 23, 2.5], [-12, 0, 0]]);
cube('armorBody', [-4, 15, -2], [8, 1, 4], 0.95, c => c.f === 'up' || c.f === 'down' ? LEATHER[0] : c.f === 'front' && Math.abs(c.x / K - 4) < 2.2 ? NONE : c.x % 3 === 0 ? LEATHER[0] : LEATHER[c.y ? 2 : 3]);

// --- arms: yellow gloves, the jacket's sleeves rolled up to the elbow
let BARE = false;
const armPaint = s => c => {
	const Y = c.y / K;
	if (c.f === 'up') return YELLOW[3];
	if (BARE && (c.f === 'down' || Y >= 5.5)) return NONE; // her own arms, up to the jacket's cuffs
	if (c.f === 'down') return YELLOW[1];
	if (Math.abs(Y - 8.25) < 0.3 && c.f !== 'up') return YELLOW[0];
	let t = lit(c, 80 + s, 0.6);
	if (Y > 10.4 && (c.f === 'front' || c.f === (s < 0 ? 'right' : 'left')) && c.x % 2 === 1) t -= 0.24; // fingers
	return ramp(YELLOW, t);
};
for (const s of [-1, 1]) {
	const b = s < 0 ? 'armorRightArm' : 'armorLeftArm', x = s < 0 ? -8 : 4;
	cube(b, [x, 12, -2], [4, 12, 4], 0.28, armPaint(s));
	cube(b, [x, 18, -2], [4, 6, 4], 0.6, c => {
		if (c.f === 'down') return LEATHER[0];
		if (c.f === (s < 0 ? 'right' : 'left')) { // the X patch on the outside
			const px = c.x - 3.5, py = c.y - 5.5, r = Math.hypot(px, py);
			if (r < 2.6) return Math.abs(Math.abs(px) - Math.abs(py)) < 0.1 ? [28, 18, 16, 255] : [222, 52, 42, 255];
			if (r < 3.7) return YELLOW[3];
		}
		return c.y === 2 ? LEATHER[1] : leather(c, 85 + s);
	});
	cube(b, [x, 17, -2], [4, 1, 4], 0.85, c => c.f === 'up' ? LEATHER[2] : c.f === 'down' ? LEATHER[0] : c.y === 0 ? LINING[3] : ramp(LINING, lit(c, 88, 0.45)));
	cube(b, [x, 15, -2], [4, 1, 4], 0.5, c => BARE ? NONE : c.f === 'up' ? YELLOW[4] : c.f === 'down' ? YELLOW[0] : c.y === 0 ? YELLOW[5] : YELLOW[3]);
}

// --- legs: green, a yellow stripe outside; tall yellow boots with a folded top
for (const s of [-1, 1]) {
	const R = s < 0, x = R ? -4 : 0, out = R ? 'right' : 'left';
	cube(R ? 'armorRightLeg' : 'armorLeftLeg', [x, 0, -2], [4, 12, 4], R ? 0.27 : 0.28, c => {
		if (c.f === 'up' || c.f === 'down') return GREEN[1];
		const X = c.x / K, side = c.f === 'front' ? (R ? X : 4 - X) : c.f === 'back' ? (R ? 4 - X : X) : 9;
		const stripe = c.f === out || side < 0.9 - c.y * 0.01;
		let t = lit(c, 90 + s, 0.56); if (c.f === 'front' && c.y > 9 && c.y < 13) t += 0.1;
		return !stripe && side < 1.4 ? GREEN[0] : ramp(stripe ? YELLOW : GREEN, t);
	});
	const boot = R ? 'armorRightBoot' : 'armorLeftBoot';
	cube(boot, [x, 0, -2], [4, 6, 4], R ? 0.42 : 0.43, c => c.f === 'down' ? LEATHER[0] : c.f === 'up' ? YELLOW[1] : c.y >= c.h - 1 ? LEATHER[1]
		: c.f === 'front' && c.y > 7 && c.y < 9 ? YELLOW[1] : ramp(YELLOW, lit(c, 95 + s, 0.52)));
	cube(boot, [x, 5, -2], [4, 1, 4], R ? 0.68 : 0.69, c => c.f === 'down' ? YELLOW[0] : c.f === 'up' ? YELLOW[2] : c.y === 0 ? YELLOW[5] : YELLOW[c.x % 4 ? 3 : 2]);
}

// ---------------------------------------------------------------- pack and write
const order = cubes.map((c, i) => i).sort((a, b) => (cubes[b].size[2] + cubes[b].size[1]) - (cubes[a].size[2] + cubes[a].size[1]));
let sx = 0, sy = 0, row = 0;
for (const i of order) { const [w, h, d] = cubes[i].size, bw = 2 * (w + d), bh = d + h; if (sx + bw > U) { sx = 0; sy += row; row = 0; } cubes[i].uv = [sx, sy]; sx += bw; row = Math.max(row, bh); }
if (sy + row > U) throw new Error('texture full ' + (sy + row));
function faces([w, h, d], [u, v]) { return { up: [u + d, v, w, d], down: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + 2 * d + w, v + d, w, h] }; }
function stamp(px, width, c, uv, rows) {
	for (const [f, [fu, fv, fw, fh]] of Object.entries(faces(c.size, uv))) for (let y = 0; y < fh * K; y++) for (let x = 0; x < fw * K; x++) {
		const p = c.paint({ f, x, y, w: fw * K, h: fh * K }); px.set(p, ((fv * K + y) * width + fu * K + x) * 4);
	}
}
for (const c of cubes) bones[c.b].cubes.push({ origin: c.origin, size: c.size, uv: c.uv, inflate: c.inflate, ...(c.rot ? { pivot: c.rot[0], rotation: c.rot[1] } : {}) });
fs.writeFileSync(A + 'geo/rogue.geo.json', JSON.stringify({ format_version: '1.12.0', 'minecraft:geometry': [{ description: { identifier: 'geometry.rogue', texture_width: U, texture_height: U,
	visible_bounds_width: 3, visible_bounds_height: 4, visible_bounds_offset: [0, 16, 0] }, bones: Object.values(bones) }] }, null, 1));
for (const bare of [false, true]) {
	BARE = bare;
	const px = Buffer.alloc(W * W * 4);
	for (const c of cubes) stamp(px, W, c, c.uv);
	P.write(A + `textures/armor/rogue${bare ? '_bare' : ''}.png`, W, W, px);
	// the shared first-person arm mesh: 64 x 64 units, the arm at (40,16) / (32,48), a shoulder pad at (40,32) / (48,48)
	const arm = Buffer.alloc(128 * 128 * 4), L = cubes.filter(c => c.b === 'armorLeftArm'), R = cubes.filter(c => c.b === 'armorRightArm');
	for (const [set, uv, pad] of [[R, [40, 16], [40, 32]], [L, [32, 48], [48, 48]]]) {
		stamp(arm, 128, set[0], uv);
		stamp(arm, 128, { size: [4, 4, 4], paint: c => c.f === 'down' ? LINING[1] : c.f !== 'up' && c.y >= 6 ? LINING[c.y === 6 ? 3 : 2] : set[1].paint({ ...c, h: 12 }) }, pad);
	}
	P.write(A + `textures/armor/rogue_arm${bare ? '_bare' : ''}.png`, 128, 128, arm);
}

// ---------------------------------------------------------------- icons
const PAL = { '.': NONE, o: [34, 20, 14, 255], h: HAIR[2], H: HAIR[4], w: WHITE[4], W: WHITE[2], g: GREEN[2], G: GREEN[4], y: YELLOW[2], Y: YELLOW[4], l: LEATHER[2], L: LEATHER[4], n: LINING[2], r: [214, 48, 40, 255], m: METAL[3], d: YELLOW[0], k: GREEN[0] };
const ICONS = {
	helmet: ['................', '.....oooooo.....', '...oohHwwHhoo...', '..ohHHwWWwHHho..', '.ohHHhwWWwhHHho.', '.oHHhwwoowwhHHo.', '.ogGGGGGGGGGGgo.', '.okggggggggggko.', '.oHhwo....owhHo.', '.oHhwo....owhHo.', '.ohhwo....owhho.', '.oHhWo....oWhHo.', '.ohhWo....oWhho.', '..ohho....ohho..', '...oo......oo...', '................'],
	chestplate: ['................', '...ooo....ooo...', '..oLLno..onLLo..', '.oLLLlnoonlLLLo.', 'oLLLLlLggLlLLLLo', 'oLrrlLlgGlLlLLLo', 'olrrllLgGLlllLlo', 'onnnolLgGLlonnno', 'oYyo.olgGlo.oyYo', 'oYyo.olgGlo.oyYo', 'oYyo.ollllo.oyYo', '.oo..oYgGYo..oo.', '.....oYgGYo.....', '.....olmmlo.....', '......oooo......', '................'],
	leggings: ['................', '...oooooooooo...', '...olllmmlllo...', '...oYgGrrGgYo...', '...oYgGggGgYo...', '...oYgGkkGgYo...', '...oYgGooGgYo...', '...oYgGooGgYo...', '...oYgGo.oGgYo..', '..oYgGo..oGgYo..', '..oYgGo..oGgYo..', '..oYgGo..oGgYo..', '..oygGo..oGgyo..', '..oygko..okgyo..', '...ooo....ooo...', '................'],
	boots: ['................', '................', '..oooo....oooo..', '.oYYYYo..oYYYYo.', '.odddyo..oydddo.', '..oYYyo..oyYYo..', '..oYyyo..oyyYo..', '..oYyyo..oyyYo..', '..oYyyo..oyyYo..', '..oYyyo..oyyYo..', '.ooYyyo..oyyYoo.', 'oYYYyyo..oyyYYYo', 'oyyyydo..odyyyyo', 'ollllo....ollllo', '.oooo......oooo.', '................'] };
for (const [n, rows] of Object.entries(ICONS)) {
	const px = Buffer.alloc(16 * 16 * 4);
	rows.forEach((r, y) => [...r.slice(0, 16)].forEach((c, x) => { if (!PAL[c]) throw new Error(n + ' ' + c); px.set(PAL[c], (y * 16 + x) * 4); }));
	P.write(A + `textures/item/rogue_suit_${n}.png`, 16, 16, px);
	fs.writeFileSync(A + `models/item/rogue_suit_${n}.json`, JSON.stringify({ parent: 'minecraft:item/generated', textures: { layer0: `projecthero:item/rogue_suit_${n}` } }, null, 2) + '\n');
}
console.log('cubes', cubes.length, 'texture rows used', sy + row);
