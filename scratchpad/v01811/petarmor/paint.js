// v0.18.11 packs a body's plates on its texture and paints them for one suit: colours as the dog's (make_wolf_armor.js).
'use strict';
const hex = s => [parseInt(s.slice(0, 2), 16), parseInt(s.slice(2, 4), 16), parseInt(s.slice(4, 6), 16)];
// main / trim / face: [light, mid, dark, line]; eyes, glow: the lights. The same table as the dog's.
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

/** Texture places; the box in its bone's own space (turned bones: y forward/back, z up/down). */
function pack(body) {
	const D = body.texels, T = body.tex;
	for (const b of body.plates) {
		b.turned = body.turned.includes(b.bone);
		b.local = b.turned ? [b.x0, b.z0, -b.y1, b.x1, b.z1, -b.y0] : [b.x0, b.y0, b.z0, b.x1, b.y1, b.z1];
		const [x0, y0, z0, x1, y1, z1] = b.local, n = q => Math.max(1, Math.round(q * D));
		b.w = n(x1 - x0); b.h = n(y1 - y0); b.d = n(z1 - z0);
	}
	let x = 0, y = 0, row = 0;
	const seen = {}; // a left plate uses its right one's picture
	for (const b of [...body.plates].sort((a, c) => (c.h + c.d) - (a.h + a.d))) {
		const key = [b.part.replace(/_[RL]$/, ''), b.name.replace(/[01]$/, ''), b.limb < 0 ? '' : b.limb >> 1, b.w, b.h, b.d].join();
		if (seen[key]) { b.u = seen[key].u; b.v = seen[key].v; b.twin = true; continue; }
		const W = 2 * (b.w + b.d), H = b.h + b.d;
		if (x + W > T) { x = 0; y += row; row = 0; }
		if (y + H > T) throw new Error(body.name + ': texture full at ' + b.name);
		b.u = x; b.v = y; x += W; row = Math.max(row, H); seen[key] = b;
	}
	return y + row;
}

/** The faces of a plate the way the animal stands: dir, its width and height in texels, and (i, j) -> texel. i runs left to right (sides: front to back), j down (up / down: front to back). */
function faces(b) {
	const { u, v, w, h, d } = b;
	const raw = { minY: [u + d, v, w, d], maxY: [u + d + w, v, w, d], minX: [u, v + d, d, h], minZ: [u + d, v + d, w, h], maxX: [u + d + w, v + d, d, h], maxZ: [u + 2 * d + w, v + d, w, h] };
	const f = (name, dir, W, H, at) => ({ dir, W, H, at: (i, j) => { const [x, y] = at(i, j); return [raw[name][0] + x, raw[name][1] + y]; } });
	if (!b.turned) return [f('minY', 'up', w, d, (i, j) => [i, d - 1 - j]), f('maxY', 'down', w, d, (i, j) => [i, d - 1 - j]), f('minX', 'side', d, h, (i, j) => [d - 1 - i, j]),
		f('maxX', 'side', d, h, (i, j) => [i, j]), f('minZ', 'front', w, h, (i, j) => [i, j]), f('maxZ', 'back', w, h, (i, j) => [w - 1 - i, j])];
	return [f('maxZ', 'up', w, h, (i, j) => [w - 1 - i, j]), f('minZ', 'down', w, h, (i, j) => [i, j]), f('minX', 'side', h, d, (i, j) => [j, i]),
		f('maxX', 'side', h, d, (i, j) => [d - 1 - j, i]), f('minY', 'front', w, d, (i, j) => [i, j]), f('maxY', 'back', w, d, (i, j) => [i, j])];
}

function paint(body, s) {
	const T = body.tex, px = Buffer.alloc(T * T * 4), gl = Buffer.alloc(T * T * 4), cl = q => Math.max(0, Math.min(255, Math.round(q)));
	const pal = k => s[k].split(' ').map(hex), dark = ['3a3c42', '2b2d32', '202226', '121316'].map(hex), lightc = hex(s.lit), glow = hex(s.glow);
	const put = (buf, [x, y], c) => { const i = (y * T + x) * 4; buf[i] = cl(c[0]); buf[i + 1] = cl(c[1]); buf[i + 2] = cl(c[2]); buf[i + 3] = 255; };
	const fine = body.texels / 2; // drawn at the dog's size; finer textures get longer lines
	for (const b of body.plates) {
		if (b.twin) continue;
		const accent = b.m === 'trim' || b.m === 'collar' || s.accent.includes(b.m);
		const base = b.m === 'dark' || b.m === 'ribs' ? dark : accent ? pal('trim') : b.m === 'face' || b.m === 'snout' ? pal('face') : pal('main');
		const other = base === dark ? pal('trim') : accent ? pal('main') : pal('trim');
		for (const F of faces(b)) {
			const { dir, W, H } = F, small = W < 4 || H < 3;
			const at = (i, j, c) => { i = Math.floor(i); j = Math.floor(j); if (i >= 0 && j >= 0 && i < W && j < H) put(px, F.at(i, j), c); };
			const lit = (i, j, core) => { i = Math.floor(i); j = Math.floor(j); if (i >= 0 && j >= 0 && i < W && j < H) { const p = F.at(i, j); put(px, p, core ? lightc : glow); put(gl, p, glow.map(q => q * (core ? 0.45 : 0.6))); } };
			const disc = (cx, cy, r) => { for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) { const q = Math.hypot(i - cx, j - cy); if (q <= r) lit(i, j, q < r * 0.6); else if (q <= r + 0.9) at(i, j, base[3]); } };
			for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) {
				const edge = !small && (i === 0 || j === 0 || i === W - 1 || j === H - 1);
				let c = dir === 'down' ? base[2] : dir === 'up' ? (edge ? base[1] : base[0]) : small ? base[1] : j === 0 ? base[0] : j === H - 1 ? base[3] : edge ? base[2] : base[1];
				const n = ((i * 7 + j * 13 + b.u * 3 + b.v * 5) % 11) / 10 - 0.5;
				at(i, j, c.map(q => q * (1 + n * 0.05)));
			}
			const wall = dir === 'side' || dir === 'front' || dir === 'back';
			if (b.m === 'face') {
				const p = pal('face'), red = pal('main'), [from, len, row, rows] = body.eyes;
				if (dir === 'front') {
					for (let i = 0; i < W; i++) { const m = Math.abs(i - (W - 1) / 2); at(i, 0, m < W / 6 ? red[1] : p[0]); if (m < W / 12) at(i, 1, red[2]); }
					for (const side of [0, 1]) {
						const X = q => side ? W - 1 - q : q;
						if (!body.eyesBeside) for (let q = from; q <= from + len; q++) at(X(q), row - 1, p[3]);
						for (let q = 0; q < len; q++) for (let r = 0; r < rows + (s.eyes === 'slit' ? 0 : 1); r++) if (!(s.eyes === 'tall' && q === 0 && len > 2)) lit(X(from + q), row + r, len > 2 ? q === 1 : r === 0);
						at(X(from + len), row, p[3]); at(X(0), H - 1, red[2]);
					}
				}
				if (body.eyesBeside && dir === 'side') { for (let i = 0; i < W; i++) for (let r = 0; r < rows + (s.eyes === 'slit' ? 0 : 1); r++) lit(i, row + r, i > 0 && r === 0); }
			}
			if (b.m === 'snout') {
				const p = pal('face');
				if (dir === 'up') for (let j = 0; j < H; j++) { for (let i = 0; i < W; i++) if (Math.abs(i - (W - 1) / 2) < W / 7) at(i, j, p[0]); at(0, j, p[2]); at(W - 1, j, p[2]); }
				if (dir === 'side') for (let i = 0; i < W; i++) { at(i, H - 2, p[3]); if (H > 6) at(i, 3, p[2]); }
			}
			if (b.m === 'reactor') { for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) at(i, j, dark[1]); if (dir === (body.reactorDown ? 'down' : 'front')) disc((W - 1) / 2, (H - 1) / 2, Math.min(W, H) / 2 - 0.35); }
			if (b.m === 'chest' && dir === 'front') for (let j = 1; j < H - 1; j++) for (const i of [Math.round(W * 0.2), W - 1 - Math.round(W * 0.2)]) at(i, j, base[3]);
			if (b.m === 'lens') { if (dir === 'front') for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) lit(i, j, true); else if (dir === 'side') for (let j = 0; j < H; j++) at(W - 1, j, dark[2]); }
			if (b.m === 'collar' && wall) for (let i = 0; i < W; i++) at(i, H / 2, other[1]);
			if ((b.m === 'saddle' || b.m === 'main' && b.bone === 'BODY' && s.stripes) && dir === 'up') for (const i of b.m === 'saddle' ? [1, 2, W - 3, W - 2] : [1, W - 2]) for (let j = 1; j < H - 1; j++) at(i, j, s.stripes || s.accent.includes('shoulder') ? other[j % 4 ? 1 : 2] : base[2]);
			if ((b.m === 'flank' || b.m === 'flank2') && dir === 'side') { // a panel line along the side and the suit's mark
				const y = Math.round(H * 0.5);
				for (let i = 1; i < W - 1; i++) { at(i, y, other[1]); at(i, y + 1, other[2]); }
				if (H > 7) { for (let i = 2; i < W - 2; i++) at(i, 2, base[3]); if (W > 14) for (let j = 2; j < y; j++) at(W >> 1, j, base[3]); }
				if (s.discs) disc(W * 0.3, y * 0.5 + 0.5, 1.3 * fine); if (s.dots) lit(W * 0.3, y * 0.5 + 1, true); if (s.stripes && H > 7) for (let i = 1; i < W - 1; i++) at(i, y + 3, other[1]);
			}
			if (b.m === 'shoulder' && dir === 'side') { const m = Math.max(2, Math.round(Math.min(W, H) * 0.22)); for (let j = m; j < H - m; j++) for (let i = m; i < W - m; i++) at(i, j, i === m || j === m || i === W - m - 1 || j === H - m - 1 ? base[3] : base[0]); if (s.discs || s.dots) disc((W - 1) / 2, (H - 1) / 2, (s.discs ? 1.5 : 0.8) * Math.max(1, Math.min(W, H) / 10)); }
			if (b.m === 'ribs' && dir !== 'up') for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) { const q = dir === 'side' ? i : j; at(i, j, q % 3 === 0 ? dark[0].map(c => c * 1.25) : q % 3 === 1 ? dark[1] : dark[3]); }
			if (b.m === 'thigh' && wall) for (let i = 1; i < W - 1; i++) { at(i, H - 2, other[1]); if (i > 1 && i < W - 2 && H > 4) at(i, H > 8 ? 3 : 1, base[3]); }
			if (b.m === 'shin' && wall && H > 4) for (let i = 1; i < W - 1; i++) at(i, 1, other[2]);
			if (b.m === 'boot') { if (wall) for (let i = 0; i < W; i++) at(i, H - 1, dark[1]); if (dir === 'down') disc((W - 1) / 2, (H - 1) / 2, Math.min(W, H) * 0.2); }
			if (b.name === 'helm' && dir === 'side') for (let j = 2; j < H - 2; j++) at(Math.round(W * 0.35), j, base[3]);
		}
	}
	return { T, px, gl };
}
module.exports = { SUITS, pack, paint, faces };
