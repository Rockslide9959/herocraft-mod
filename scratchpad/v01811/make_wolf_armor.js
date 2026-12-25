// v0.18.11 the dog's Iron Man armour: one table of plates -> the client's WolfArmorPlates.java and, for every suit that can be sent,
// textures/entity/ironman_wolf/<suit>.png + <suit>_glow.png. Run from the worktree root: node scratchpad/v01811/make_wolf_armor.js
'use strict';
const fs = require('fs'), PNG = require('../pnglib.js');
const RES = 'src/main/resources/assets/projecthero/textures/entity/ironman_wolf', JAVA = 'src/client/java/com/projecthero/mod/client/ironman/WolfArmorPlates.java';
const T = 128, D = 2; // texture size, texels a pixel

// Boxes in the vanilla wolf's own bone space (model pixels). HEAD: x middle 1, front -z. MANE / BODY are turned 90 degrees: front = -y,
// back of the dog = +z. LEG: x 0..2, down = +y. m = material; part = the group that flies and clamps on as one.
const B = [];
const box = (bone, part, name, x0, y0, z0, x1, y1, z1, m) => B.push({ bone, part, name, x0, y0, z0, x1, y1, z1, m });
const both = (bone, part, name, mid, x0, y0, z0, x1, y1, z1, m) => { // and its mirror image across x = mid
	box(bone, part + '_R', name + '_r', x0, y0, z0, x1, y1, z1, m); box(bone, part + '_L', name + '_l', 2 * mid - x1, y0, z0, 2 * mid - x0, y1, z1, m);
};
// head
box('HEAD', 'HELMET', 'helm', -2.4, -3.45, -2.3, 4.4, 3.1, 2.35, 'main');
box('HEAD', 'HELMET', 'crest', 0.3, -4.05, -2.55, 1.7, -3.3, 2.0, 'trim');
box('HEAD', 'HELMET', 'jaw', -0.85, 2.0, -4.3, 2.85, 3.35, -2.2, 'main');
for (const s of [0, 1]) {
	const f = (a, b) => s ? [2 - b, 2 - a] : [a, b];
	let [a, b] = f(-2.95, -2.3); box('HEAD', 'HELMET', 'cheek' + s, a, -0.9, -1.5, b, 2.3, 1.3, 'trim');
	[a, b] = f(-2.25, 0.2); box('HEAD', 'HELMET', 'ear' + s, a, -3.75, -0.3, b, -3.0, 1.3, 'main');
}
box('HEAD', 'FACE', 'face', -2.05, -3.15, -2.95, 4.05, 0.75, -2.25, 'face');
box('HEAD', 'FACE', 'snout', -0.9, -0.45, -4.75, 2.9, 1.9, -2.6, 'snout');
// mane: collar, chest, shoulders
box('MANE', 'COLLAR', 'collar', -3.4, -3.4, -3.35, 5.4, -1.7, 4.35, 'collar');
box('MANE', 'CHEST', 'chest', -1.9, -4.15, -5.7, 3.9, -3.0, 0.4, 'chest');
box('MANE', 'CHEST', 'reactor', -0.1, -4.5, -4.9, 2.1, -4.0, -2.7, 'reactor');
box('MANE', 'BACK_1', 'saddle', -2.7, -1.5, 3.7, 4.7, 3.3, 4.75, 'saddle');
box('MANE', 'BACK_1', 'spine0', 0.2, -1.2, 4.6, 1.8, 3.1, 5.3, 'trim');
box('MANE', 'BACK_1', 'strap0', -3.2, -0.6, -3.5, 5.2, 0.9, -2.9, 'dark');
box('MANE', 'BACK_1', 'mane_belly', -2.9, 0.8, -3.45, 4.9, 3.05, -2.95, 'ribs');
both('MANE', 'SHOULDER', 'shoulder', 1, -4.0, -2.0, -0.6, -2.9, 2.9, 4.3, 'shoulder');
both('MANE', 'SHOULDER', 'shoulder_low', 1, -3.7, -1.5, -2.9, -2.9, 2.5, -0.8, 'dark');
// body: two back segments, two flank plates a side, straps, rump
box('BODY', 'BACK_2', 'back2', -2.6, -1.3, 2.8, 2.6, 2.6, 3.75, 'main');
box('BODY', 'BACK_2', 'spine2', -0.7, 0.4, 3.6, 0.7, 2.4, 4.25, 'trim');
box('BODY', 'BACK_2', 'strap2', -3.55, 1.2, -3.8, 3.55, 2.3, -2.9, 'trim');
box('BODY', 'BACK_2', 'belly1', -2.9, -1.9, -3.55, 2.9, 2.0, -2.95, 'ribs');
box('BODY', 'BACK_3', 'belly2', -2.9, 2.15, -3.5, 2.9, 6.9, -2.95, 'ribs');
box('BODY', 'BACK_3', 'rump_low', -2.6, 6.6, -3.3, 2.6, 7.3, -0.5, 'dark');
box('BODY', 'BACK_3', 'back3', -2.6, 2.85, 2.8, 2.6, 6.8, 3.75, 'main');
box('BODY', 'BACK_3', 'spine3', -0.7, 3.1, 3.6, 0.7, 6.6, 4.25, 'trim');
box('BODY', 'BACK_3', 'rump', -2.7, 6.7, -0.6, 2.7, 7.45, 3.4, 'main');
both('BODY', 'FLANK', 'flank1', 0, -3.65, -1.2, -1.9, -2.8, 2.6, 2.75, 'flank');
both('BODY', 'FLANK', 'flank2', 0, -3.75, 2.85, -1.5, -2.8, 7.0, 2.75, 'flank2');
// what bends: ribbed segments from under the shoulder plate back, and along the lower side
both('BODY', 'FLANK', 'rib0', 0, -3.4, -2.7, -3.2, -2.75, -0.9, 2.95, 'ribs');
both('BODY', 'FLANK', 'rib_low', 0, -3.45, -1.0, -3.3, -2.9, 6.95, -1.7, 'ribs');
// legs (drawn at each leg's own bone)
box('LEG', 'GUARD', 'thigh', -0.42, 0.3, -1.5, 2.42, 3.7, 1.5, 'thigh');
box('LEG', 'GUARD', 'knee', -0.25, 3.5, -1.25, 2.25, 4.6, 1.25, 'dark');
box('LEG', 'GUARD', 'kneecap', 0.3, 3.2, -1.95, 1.7, 4.9, -1.2, 'trim');
box('LEG', 'BOOT', 'shin', -0.38, 4.5, -1.4, 2.38, 6.7, 1.4, 'shin');
box('LEG', 'BOOT', 'boot', -0.46, 6.55, -1.95, 2.46, 7.97, 1.5, 'boot');
// tail: three bands over its upper side
box('TAIL', 'TAIL', 'tail1', -0.35, 0.8, 0.0, 2.35, 2.7, 1.45, 'main');
box('TAIL', 'TAIL', 'tail2', -0.3, 3.0, 0.1, 2.3, 4.8, 1.4, 'trim');
box('TAIL', 'TAIL', 'tail3', -0.25, 5.1, 0.2, 2.25, 6.6, 1.35, 'main');
// the shoulder emitters: around their own swivel (0,0,0), front = -z, up = -y
box('EMITTER', 'EMITTER', 'mount', -0.55, 0.0, -0.55, 0.55, 0.9, 0.55, 'dark');
box('EMITTER', 'EMITTER', 'pod', -0.7, -1.15, -1.35, 0.7, 0.15, 0.95, 'main');
box('EMITTER', 'EMITTER', 'lens', -0.45, -0.95, -1.65, 0.45, -0.05, -1.25, 'lens');

// ---- pack the box UVs
for (const b of B) { b.w = Math.max(1, Math.round((b.x1 - b.x0) * D)); b.h = Math.max(1, Math.round((b.y1 - b.y0) * D)); b.d = Math.max(1, Math.round((b.z1 - b.z0) * D)); }
{
	let x = 0, y = 0, row = 0;
	for (const b of [...B].sort((a, c) => (c.h + c.d) - (a.h + a.d))) {
		const W = 2 * (b.w + b.d), H = b.h + b.d;
		if (x + W > T) { x = 0; y += row; row = 0; }
		if (y + H > T) throw new Error('texture full at ' + b.name);
		b.u = x; b.v = y; x += W; row = Math.max(row, H);
	}
	console.log('packed to row', y + row, 'of', T);
}

// ---- paint
const hex = s => [parseInt(s.slice(0, 2), 16), parseInt(s.slice(2, 4), 16), parseInt(s.slice(4, 6), 16)];
// main / trim / face: [light, mid, dark, line]; eye, glow: the lights
const SUITS = {
	mark_2: { main: 'c92a1c a81c14 7d0f0e 4c0708', trim: 'd8b25a b98c3c 8c6428 5c3d16', face: 'e6c572 cfa552 a87a38 6d4a20', glow: 'fffbd2', lit: 'fff3b0', eyes: 'slit', accent: ['shin', 'thighband'] },
	mark_6: { main: 'cc2f1e ad1f16 82110f 4f0809', trim: 'dfe5e8 c3cbcf 98a2a8 636c73', face: 'e6ebee ccd4d8 a3adb3 6a747b', glow: 'fffce0', lit: 'fff8cc', eyes: 'slit', accent: ['shoulder', 'thigh', 'shin'] },
	mark_vii: { main: 'cf3022 b22118 86140f 520a0a', trim: 'ffc84a f5a623 c97b18 85500f', face: 'ffd35c f7ac2c cf8420 8a5512', glow: 'fffbe0', lit: 'fff4c4', eyes: 'slit', accent: ['chest', 'shin'], stripes: true },
	mark_9: { main: '2f2834 211c27 17131c 0b090e', trim: 'd9bd74 b89850 8a6d35 57421f', face: 'd9bd74 bd9c55 91733a 5b4522', glow: 'ff3226', lit: 'ffa09a', eyes: 'slit', accent: [], discs: true },
	mark_11: { main: '3aa0dc 2580bd 1a5f91 0f3c5e', trim: 'e4e9e8 c2cccd 95a1a4 5d696e', face: 'eef2f0 d0d9d8 a3afb0 667376', glow: '00f2ff', lit: 'b8fdff', eyes: 'slit', accent: ['shoulder', 'thigh', 'boot'] },
	mark_12: { main: '262b3a 1a1e2a 12151e 07090d', trim: '4a5a80 384666 28334c 171e2e', face: '46567c 354362 26314a 151c2c', glow: 'ff2a30', lit: 'ff7074', eyes: 'tall', accent: ['shoulder'] },
	mark_14: { main: 'f0f3f8 d3d9e3 a5adbd 6b7488', trim: 'ffbf3c f59f1f c97716 84500f', face: 'ffcb52 f7a829 d08220 8b5614', glow: 'ff922a', lit: 'ffdba0', eyes: 'slit', accent: ['shin'], stripes: true },
	mark_15: { main: 'd8322c b82322 8a1418 560a0f', trim: 'ecd08c d2b066 a78547 6d5328', face: 'f0d695 dab96e b08e4d 73592c', glow: '9feeff', lit: 'e2fbff', eyes: 'round', accent: ['chest', 'shin'], dots: true },
};
const cl = v => Math.max(0, Math.min(255, Math.round(v)));
function paint(id, s) {
	const px = Buffer.alloc(T * T * 4), gl = Buffer.alloc(T * T * 4);
	const pal = k => s[k].split(' ').map(hex), dark = ['3a3c42', '2b2d32', '202226', '121316'].map(hex);
	const put = (buf, x, y, c) => { if (x < 0 || y < 0 || x >= T || y >= T) return; const i = (y * T + x) * 4; buf[i] = cl(c[0]); buf[i + 1] = cl(c[1]); buf[i + 2] = cl(c[2]); buf[i + 3] = 255; };
	const lightc = hex(s.lit), glow = hex(s.glow);
	const lit = (x, y, core) => { put(px, x, y, core ? lightc : glow); put(gl, x, y, glow.map(q => q * (core ? 0.45 : 0.6))); };
	for (const b of B) {
		const { u, v, w, h, d } = b;
		const F = { minY: [u + d, v, w, d], maxY: [u + d + w, v, w, d], minX: [u, v + d, d, h], minZ: [u + d, v + d, w, h], maxX: [u + d + w, v + d, d, h], maxZ: [u + 2 * d + w, v + d, w, h] };
		const base = b.m === 'dark' || b.m === 'ribs' ? dark : b.m === 'trim' || b.m === 'collar' || s.accent.includes(b.m) ? pal('trim') : b.m === 'face' || b.m === 'snout' ? pal('face') : pal('main');
		const other = base === dark ? pal('trim') : b.m === 'trim' || b.m === 'collar' || s.accent.includes(b.m) ? pal('main') : pal('trim');
		const turned = b.bone === 'MANE' || b.bone === 'BODY';
		const outer = turned ? 'maxZ' : b.bone === 'EMITTER' ? 'minY' : null; // the side that faces the sky
		const under = turned ? 'minZ' : 'maxY';
		for (const [f, [fx, fy, fw, fh]] of Object.entries(F)) {
			for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) {
				const small = fw < 4 || fh < 3, edge = !small && (x === 0 || y === 0 || x === fw - 1 || y === fh - 1);
				let c = f === under ? base[2] : base[1];
				// bevelled plate: a light rim on the sky side, a dark line on the other, a soft worn middle
				if (edge) c = base[2];
				if (f === outer) c = edge ? base[1] : base[0];
				// on a side of the turned bones the sky is at high z: for minX / maxX that is one end of u
				if (turned && (f === 'minX' || f === 'maxX')) { const up = f === 'minX' ? x / Math.max(1, fw - 1) : 1 - x / Math.max(1, fw - 1); if (!small) c = up > 0.8 ? base[0] : up < 0.15 ? base[3] : edge ? base[2] : base[1]; }
				if (!turned && f !== 'minY' && f !== 'maxY' && !small) c = y === 0 ? base[0] : y === fh - 1 ? base[3] : edge ? base[2] : base[1];
				if (!turned && f === 'minY') c = edge ? base[1] : base[0];
				const n = ((x * 7 + y * 13 + fx * 3 + fy * 5) % 11) / 10 - 0.5;
				put(px, fx + x, fy + y, c.map(q => q * (1 + n * 0.05)));
			}
		}
		const at = (f, x, y, c) => { const r = F[f]; if (x >= 0 && y >= 0 && x < r[2] && y < r[3]) put(px, r[0] + x, r[1] + y, c); };
		const glowAt = (f, x, y, core) => { const r = F[f]; if (x >= 0 && y >= 0 && x < r[2] && y < r[3]) lit(r[0] + x, r[1] + y, core); };
		const disc = (f, cx, cy, r) => { for (let y = 0; y < F[f][3]; y++) for (let x = 0; x < F[f][2]; x++) { const q = Math.hypot(x - cx, y - cy); if (q <= r) glowAt(f, x, y, q < r * 0.6); else if (q <= r + 0.9) at(f, x, y, base[3]); } };
		if (b.m === 'face') {
			const f = 'minZ', p = pal('face'), red = pal('main');
			for (let x = 0; x < w; x++) { // the brow comes down to a point in the suit's own colour, like the helmet's
				const m = Math.abs(x - (w - 1) / 2);
				at(f, x, 0, m < 2 ? red[1] : p[0]); if (m < 1) at(f, x, 1, red[2]);
			}
			const row = 3;
			for (const side of [0, 1]) {
				const X = q => side ? w - 1 - q : q;
				if (s.eyes === 'tall') { for (const q of [2, 3]) for (const y of [2, 3, 4]) glowAt(f, X(q), y, q === 3 && y === 3); at(f, X(1), 3, p[3]); at(f, X(4), 3, p[3]); }
				else if (s.eyes === 'round') { for (const q of [1, 2, 3, 4]) at(f, X(q), row - 1, p[3]); for (const q of [2, 3]) { glowAt(f, X(q), row, true); glowAt(f, X(q), row + 1, false); } glowAt(f, X(1), row, false); }
				else { for (const q of [1, 2, 3, 4]) at(f, X(q), row - 1, p[3]); for (const q of [1, 2, 3]) glowAt(f, X(q), row, q === 2); at(f, X(4), row, p[3]); for (const q of [2, 3]) at(f, X(q), row + 1, p[3]); }
				at(f, X(1), h - 2, p[2]); at(f, X(0), h - 1, red[2]); at(f, X(0), h - 2, p[2]);
			}
		}
		if (b.m === 'snout') { // nostril ridge and a seam down each side
			const p = pal('face'); for (let y = 0; y < d; y++) { const mid = (w - 1) / 2; for (let x = 0; x < w; x++) if (Math.abs(x - mid) < 1.1) at('minY', x, y, p[0]); at('minY', 0, y, p[2]); at('minY', w - 1, y, p[2]); }
			for (let x = 0; x < d; x++) for (const f of ['minX', 'maxX']) at(f, x, h - 2, p[3]);
			for (let x = 0; x < w; x++) for (let y = 0; y < h; y++) at('minZ', x, y, y > h - 3 ? p[3] : p[1]);
		}
		if (b.m === 'reactor') { for (const [x0, y0, W, H] of Object.values(F)) for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) put(px, x0 + x, y0 + y, dark[1]); disc('minY', (w - 1) / 2, (d - 1) / 2, 1.8); }
		if (b.m === 'lens') { const [x0, y0, W, H] = F.minZ; for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) lit(x0 + x, y0 + y, true); for (const f of ['minX', 'maxX']) for (let y = 0; y < h; y++) at(f, 0, y, dark[2]); }
		if (b.m === 'collar') { // studded: a line of the suit's colour round the middle
			for (const f of ['minX', 'maxX']) for (let x = 0; x < F[f][2]; x++) at(f, x, 1, other[1]);
			for (const f of ['minZ', 'maxZ']) for (let x = 0; x < F[f][2]; x++) at(f, x, 1, other[1]);
		}
		if (b.m === 'saddle') for (const x of [1, 2, w - 3, w - 2]) for (let y = 1; y < h - 1; y++) at('maxZ', x, y, s.stripes || s.accent.includes('shoulder') ? other[y % 4 ? 1 : 2] : base[2]);
		if (b.m === 'main' && b.bone === 'BODY' && s.stripes) for (const x of [1, w - 2]) for (let y = 0; y < h; y++) at('maxZ', x, y, other[1]);
		if (b.m === 'flank' || b.m === 'flank2') for (const f of ['minX', 'maxX']) { // a slanted panel line and the suit's mark
			const W = F[f][2], up = x => f === 'minX' ? x : W - 1 - x;
			for (let y = 1; y < h - 1; y++) for (const q of [3, 4]) at(f, up(q), y, q === 3 ? other[2] : other[1]);
			if (s.discs) disc(f, up(b.m === 'flank' ? 6 : 5), 2.5, 1.3);
			if (s.dots) glowAt(f, up(6), 2, true);
			if (s.stripes) for (let y = 1; y < h - 1; y++) at(f, up(6), y, other[1]);
		}
		if (b.m === 'shoulder') for (const f of ['minX', 'maxX']) { const W = F[f][2], up = x => f === 'minX' ? x : W - 1 - x; for (let y = 2; y < h - 2; y++) for (let q = 3; q < W - 3; q++) at(f, up(q), y, (y === 2 || y === h - 3 || q === 3 || q === W - 4) ? base[3] : base[0]); if (s.discs || s.dots) disc(f, up((W - 1) / 2), (h - 1) / 2, s.discs ? 1.5 : 0.8); }
		if (b.m === 'ribs') for (const f of ['minX', 'maxX', 'minZ']) for (let y = 0; y < h; y++) for (let x = 0; x < F[f][2]; x++) at(f, x, y, y % 3 === 0 ? dark[0].map(q => q * 1.25) : y % 3 === 1 ? dark[1] : dark[3]);
		if (b.m === 'thigh') for (const f of ['minX', 'maxX']) for (let x = 1; x < F[f][2] - 1; x++) { at(f, x, h - 2, other[1]); if (x > 1 && x < F[f][2] - 2) at(f, x, 2, base[3]); }
		if (b.m === 'boot') for (const f of ['minX', 'maxX', 'minZ', 'maxZ']) for (let x = 0; x < F[f][2]; x++) at(f, x, h - 1, dark[1]);
		if (b.m === 'boot') disc('maxY', (w - 1) / 2, d / 2, 1.1);
		if (b.name === 'helm') { const p = pal('main'); for (const f of ['minX', 'maxX']) for (let y = 2; y < h - 2; y++) at(f, f === 'minX' ? d - 3 : 2, y, p[3]); }
	}
	fs.mkdirSync(RES, { recursive: true }); PNG.write(`${RES}/${id}.png`, T, T, px); PNG.write(`${RES}/${id}_glow.png`, T, T, gl);
}
for (const [id, s] of Object.entries(SUITS)) paint(id, s);

// ---- the client's table
const f = n => (Math.round(n * 100) / 100) + 'f';
const parts = []; for (const b of B) { const k = b.bone + ':' + b.part; if (!parts.includes(k)) parts.push(k); }
fs.writeFileSync(JAVA, (`package com.projecthero.mod.client.ironman;

import java.util.List;

/** v0.18.11 the plates of the dog's Iron Man armour. WRITTEN BY scratchpad/v01811/make_wolf_armor.js (as are its textures): change them there. */
final class WolfArmorPlates {
	static final int TEX = ${T};

	/** The wolf model's bone a plate hangs on; LEG and EMITTER plates are drawn once for each leg / shoulder. */
	enum Bone {
		HEAD, MANE, BODY, LEG, TAIL, EMITTER
	}

	record Plate(Bone bone, String part, IronManBoxes.Box box) {
	}

	private static Plate p(Bone bone, String part, float x0, float y0, float z0, float x1, float y1, float z1, int u, int v, int w, int h, int d) {
		return new Plate(bone, part, IronManBoxes.Box.uv(x0, y0, z0, x1, y1, z1, 0f, u, v, w, h, d));
	}

	static final List<Plate> ALL = List.of(
${B.map(b => `\t\t\tp(Bone.${b.bone}, "${b.part}", ${[b.x0, b.y0, b.z0, b.x1, b.y1, b.z1].map(f).join(', ')}, ${b.u}, ${b.v}, ${b.w}, ${b.h}, ${b.d})`).join(',\n')});

	private WolfArmorPlates() {
	}
}
`).replace(/\n/g, '\r\n'));
console.log(B.length, 'plates, parts:', parts.join(' '));
