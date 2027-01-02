// v0.18.11 (user: "make them look like the iron man armour skins if possible") paints a pet's plates out of the suit's OWN skin, pixel for pixel:
// faceplate over the face, helmet over the head, the torso laid along the animal (back up, chest to the front, waist to the rump), arms on the
// front legs, legs on the hind ones. A skin pixel is always one whole texel; plates that are wider than the skin go on round the corner of it.
'use strict';
const fs = require('fs'), PNG = require('../../pnglib.js');
const ARMOR = 'src/main/resources/assets/projecthero/textures/armor/', IDS = ['mark_2', 'mark_6', 'mark_vii', 'mark_9', 'mark_11', 'mark_12', 'mark_14', 'mark_15', 'mark_16'];
const lum = c => c[0] * 0.3 + c[1] * 0.59 + c[2] * 0.11, clamp = (q, a, b) => Math.max(a, Math.min(b, q));
const wrap = (q, n) => { q = ((q % (2 * n)) + 2 * n) % (2 * n); return q < n ? q : 2 * n - 1 - q; }; // past the end: back the way it came

function skin(id) {
	const s = PNG.read(ARMOR + id + '.png'), g = PNG.read(ARMOR + id + '_glowmask.png');
	const raw = (x, y) => { const i = (y * 64 + x) * 4; return s.px[i + 3] > 100 ? { c: [s.px[i], s.px[i + 1], s.px[i + 2]], g: g.px[i + 3] > 20 && lum([g.px[i], g.px[i + 1], g.px[i + 2]]) > 20 ? [g.px[i], g.px[i + 1], g.px[i + 2]] : null, at: [x, y] } : null; };
	const over = (x, y, dx, dy) => { const top = raw(x + dx, y + dy), low = raw(x, y); return top ? { ...top, low } : low || { c: [0, 0, 0], g: null }; };
	const K = {
		id,
		face: (x, y) => raw(56 + clamp(x, 0, 7), clamp(y, 0, 7)) || over(8 + clamp(x, 0, 7), 8 + clamp(y, 0, 7), 32, 0),
		// the helmet: right / left with z from the front, top with z from the front
		headSide: (left, z, y) => over(left ? 16 + z : 7 - z, 8 + y, 32, 0), headBack: (x, y) => over(31 - x, 8 + y, 32, 0), headTop: (x, z) => over(8 + x, 7 - z, 32, 0),
		headFront: (x, y) => over(8 + x, 8 + y, 32, 0),
		// round the torso: 0..3 the right side (from the back), 4..11 the chest, 12..15 the left side, 16..23 the back (from the left)
		torso: (c, row) => over(16 + (((Math.floor(c) % 24) + 24) % 24), 20 + wrap(row, 12), 0, 16),
		// round a limb: 0..3 its right side (from the back), 4..7 front, 8..11 left, 12..15 back
		limb: (arm, left, c, row) => { const [u, v, du, dv] = arm ? left ? [32, 48, 16, 0] : [40, 16, 0, 16] : left ? [16, 48, -16, 0] : [0, 16, 0, 16]; return over(u + (((Math.floor(c) % 16) + 16) % 16), v + 4 + wrap(row, 12), du, dv); },
		limbTop: (arm, left, x, z) => { const [u, v, du, dv] = arm ? left ? [32, 48, 16, 0] : [40, 16, 0, 16] : left ? [16, 48, -16, 0] : [0, 16, 0, 16]; return over(u + 4 + clamp(x, 0, 3), v + 3 - clamp(z, 0, 3), du, dv); },
		limbSole: (arm, left, x, z) => { const [u, v, du, dv] = arm ? left ? [32, 48, 16, 0] : [40, 16, 0, 16] : left ? [16, 48, -16, 0] : [0, 16, 0, 16]; return over(u + 8 + clamp(x, 0, 3), v + 3 - clamp(z, 0, 3), du, dv); },
	};
	// where its eyes and its reactor are
	const eyes = []; for (let y = 1; y < 7; y++) for (let x = 0; x < 4; x++) if (K.face(x, y).g) eyes.push([x, y]);
	if (!eyes.length) { let best = [1, 3]; for (let y = 2; y < 6; y++) for (let x = 1; x < 4; x++) if (lum(K.face(x, y).c) > lum(K.face(...best).c)) best = [x, y]; eyes.push(best); }
	K.eyeRow = Math.min(...eyes.map(e => e[1])); K.eyeCol = Math.min(...eyes.map(e => e[0]));
	K.under = Math.max(...eyes.filter(e => e[1] <= K.eyeRow + 1).map(e => e[1])) + 1;
	const re = []; for (let y = 0; y < 7; y++) for (let x = 2; x < 6; x++) { const q = K.torso(4 + x, y); if (q.g || lum(q.c) > 225) re.push(y); }
	K.reactorRow = re.length ? (Math.min(...re) + Math.max(...re) + 1) / 2 : 2;
	const all = []; for (let c = 0; c < 24; c++) for (let r = 0; r < 12; r++) { const q = K.torso(c, r); if (!q.g) all.push(q.c); }
	all.sort((a, b) => lum(a) - lum(b)); const d = all[Math.floor(all.length * 0.1)]; // for what no skin has: the joints between the plates
	K.dark = [1.15, 0.9, 0.7, 0.45].map(k => d.map(q => q * k));
	let lamp = null; for (let i = 0; i < 64 * 64; i++) if (g.px[i * 4 + 3] > 20) { const c = [g.px[i * 4], g.px[i * 4 + 1], g.px[i * 4 + 2]]; if (!lamp || Math.max(...c) - Math.min(...c) > Math.max(...lamp) - Math.min(...lamp)) lamp = c; }
	K.lamp = lamp || [255, 250, 220];
	return K;
}

/** Whole texels for every plate (gw across, gh down, gd along, the way the animal stands), at the size the skin has on this body. */
function grid(body) {
	const helm = body.plates.find(b => b.name === 'helm'), chest = body.plates.find(b => b.name === 'chest'), D = body.dens || 8 / (helm.x1 - helm.x0);
	for (const b of body.plates) {
		const mid = (body.cx || {})[b.bone] || 0, dx = b.x1 - b.x0, dy = b.y1 - b.y0, dz = b.z1 - b.z0, whole = (q, k) => Math.max(1, Math.round(q * k)), even = (q, k) => Math.max(2, 2 * Math.round(q * k / 2));
		b.turned = body.turned.includes(b.bone); b.mid = mid;
		let k = D, across = Math.abs(b.x0 + b.x1 - 2 * mid) < 0.05 && b.bone !== 'LEG' && b.bone !== 'EMITTER' ? even : whole;
		if (b.part === 'HELMET') k = 8 / (helm.x1 - helm.x0);
		if (b.part === 'FACE') { const f = body.plates.find(q => q.name === 'face'); k = 8 / (f.x1 - f.x0); }
		if (b.part === 'CHEST') k = 8 / (chest.x1 - chest.x0);
		b.k = k; b.gw = across(dx, k); b.gh = whole(dy, k); b.gd = whole(dz, k);
		if (b.name === 'helm') b.gd = 8;
		if (b.name === 'face' && body.eyesBeside) b.gd = 2;
		if (b.name === 'reactor') { if (body.reactorDown) { b.gd = Math.max(3, b.gd); } else b.gh = Math.max(3, b.gh); }
		if (b.name === 'flank2' && !body.wings) b.gd = whole(dz, k);
		if (b.bone === 'LEG' && !body.wings && dx > 1.8 && dz > 1.8 || body.wings && b.limb > 1 && b.part !== 'SHOULDER' && dx > 1 && dz > 1) { b.gw = 4; b.gd = 4; b.gh = whole(dy, 8 / (dx + dz)); }
		if (b.bone === 'EMITTER') { b.gw = whole(dx, 2); b.gh = whole(dy, 2); b.gd = whole(dz, 2); }
		b.w = b.gw; b.h = b.turned ? b.gd : b.gh; b.d = b.turned ? b.gh : b.gd;
	}
	return { helm, chest };
}

/** The colour of plate b's texel (X from its right, Y from the top, Z from the front) on side `dir`; null = one of the joints. */
function pick(K, body, H, b, dir, sideLeft, X, Y, Z) {
	const { gw, gh, gd, m, name, part } = b, mid = (n, i) => i - (n - 1) / 2, left = /_L$/.test(part) || b.limb >= 0 && b.limb % 2 === 1;
	const frontC = 7.5 + mid(gw, X) + 0.01, backC = 19.5 - mid(gw, X) + 0.01;
	if (m === 'dark' || m === 'ribs') return null;
	if (part === 'EMITTER') return name === 'lens' ? { c: K.lamp.map(q => q * 0.5 + 127), g: K.lamp } : dir === 'up' ? K.limbTop(true, false, X + 1, Z) : K.limb(true, false, 1 + (dir === 'side' ? Z : X), Y);
	if (part === 'HELMET') { // each plate shows the skin where it lies on the helmet
		const h = H.helm, px = (h.x1 - h.x0) / 8, x = clamp(Math.floor((b.x0 + (X + 0.5) / gw * (b.x1 - b.x0) - h.x0) / px), 0, 7), y = clamp(Math.floor((b.y0 + (Y + 0.5) / gh * (b.y1 - b.y0) - h.y0) / px) + (h.gh < 7 ? 1 : 0), 0, 7), z = clamp(Math.floor((b.z0 + (Z + 0.5) / gd * (b.z1 - b.z0) - h.z0) / (h.z1 - h.z0) * 8), 0, 7);
		if (/^(ear|eartip|slot)/.test(name)) return K.headTop(x, z);
		return dir === 'up' ? K.headTop(x, z) : dir === 'side' ? K.headSide(sideLeft, z, y) : dir === 'back' ? K.headBack(x, y) : dir === 'front' ? name === 'crest' ? K.headTop(x, 0) : name === 'jaw' ? K.face(x, 7) : K.headFront(x, y) : K.headSide(sideLeft, z, 7);
	}
	if (part === 'FACE') {
		const r0 = clamp(K.eyeRow - (body.eyesBeside ? 1 : Math.max(1, Math.round(H.face.gh * 0.42) - 1)), 0, Math.max(0, 8 - H.face.gh)), x = Math.floor(3.5 + mid(gw, X) + 0.51);
		if (name === 'face') {
			if (dir === 'side') { const e = body.eyesBeside ? K.eyeCol + (gd - 1 - Z) : 0; return K.face(sideLeft ? 7 - e : e, r0 + Y); }
			return K.face(x, dir === 'up' ? r0 : dir === 'down' ? r0 + gh - 1 : r0 + Y);
		}
		const rs = Math.min(K.under, 6), edge = Math.floor(3.5 + mid(gw, 0) + 0.51);
		if (dir === 'up') return K.face(x, Math.min(7, rs + gd - 1 - Z));
		if (dir === 'side') { if (!body.eyesBeside) return K.face(sideLeft ? 7 - edge : edge, Math.min(7, rs + Y)); const e = wrap(edge - Y - 1 < 0 ? Y - edge : edge - Y, 3); return K.face(sideLeft ? 7 - e : e, Math.min(7, rs + gd - 1 - Z)); }
		return K.face(x, Math.min(7, rs + Math.min(gd, 2) + Y));
	}
	if (part === 'CHEST') { // the plate and the reactor on it are one picture, the skin's reactor in the middle of the raised part
		const c = H.chest, r = H.reactor, down = body.reactorDown, at = down ? (r.z0 + r.z1) / 2 - c.z0 : (r.y0 + r.y1) / 2 - c.y0, r0 = Math.max(0, Math.round(K.reactorRow - at * c.k)), rr = Math.round(K.reactorRow - (down ? gd : gh) / 2);
		const row = name === 'reactor' ? rr + (down ? Z : Y) : r0 + (down ? Z : Y);
		return K.torso(frontC, clamp(row, 0, 11));
	}
	if (part.startsWith('SHOULDER') || b.bone === 'LEG') {
		const arm = part.startsWith('SHOULDER') || b.limb < 0 ? part.startsWith('SHOULDER') : b.limb < 2;
		const row = part.startsWith('SHOULDER') ? Y : name === 'thigh' ? (arm ? 3 : 0) + Y : name === 'kneecap' ? 5 + Y : name === 'shin' ? Math.max(arm ? 6 : 5, 10 - gh) + Y : 12 - gh + Y;
		const thin = body.wings && b.limb < 2, side = l => l ? 9.51 + mid(gd, Z) : 1.51 - mid(gd, Z);
		if (dir === 'up') return part.startsWith('SHOULDER') ? K.limbTop(arm, left, Math.floor(1.51 + mid(gw, X) + 0.5), Math.floor(1.51 + mid(gd, Z) + 0.5)) : K.limb(arm, left, side(left), row);
		if (dir === 'down') return K.limbSole(arm, left, X, Z);
		if (dir === 'side' || thin) return K.limb(arm, left, side(left), row);
		return K.limb(arm, left, dir === 'front' ? 5.51 + mid(gw, X) : 13.51 - mid(gw, X), row);
	}
	if (part === 'TAIL') { const n = (+name.slice(-1) - 1) * 3, long = b.turned || body.name === 'axolotl'; return K.limb(false, false, 13.51 - (dir === 'side' ? mid(long ? gh : gd, long ? Y : Z) : mid(gw, X)), n + (long ? Z : Y)); }
	if (part === 'COLLAR') {
		const n = /^neck/.test(name) ? +name.slice(-1) : 0, up = body.turned.includes(b.bone) || body.name === 'axolotl', row = up ? Z : n + Y;
		return dir === 'front' ? K.torso(frontC, up ? 0 : row + 5) : dir === 'back' || dir === 'up' ? K.torso(backC, row) : dir === 'down' ? K.torso(frontC, row) : K.torso(sideLeft ? 13.51 - mid(up ? gh : gd, up ? Y : Z) * (up ? 1 : -1) : 1.51 + mid(up ? gh : gd, up ? Y : Z) * (up ? 1 : -1), row);
	}
	// the torso, lying down (a bird's, an allay's: standing)
	const stand = body.wings, along = stand ? Y : Z, len = stand ? gh : gd, piece = /BACK_1/.test(part) ? 0 : name === 'flank1' || /BACK_2/.test(part) ? 1 : 2;
	if (name === 'flank2') { const l = left, q = mid(stand ? gd : gd, Z); return K.limb(false, l, l ? 9.51 + q : 1.51 - q, Y); } // the haunch: the top of the leg, as the shoulder is the top of the arm
	const r0 = piece === 0 ? 0 : piece === 1 ? Math.floor((12 - len) / 2) : 12 - len, row = Math.max(0, r0) + along;
	if (name === 'rump' || name === 'rump_low') return K.torso(backC, 8 + (stand ? Z : Y));
	if (name === 'front') return K.torso(frontC, Y);
	if (name === 'strap2') return dir === 'up' || dir === 'back' ? K.torso(backC, 9 + along) : dir === 'side' ? K.torso(sideLeft ? 13.51 : 1.51, 9 + along) : K.torso(frontC, 9 + along);
	if (part.startsWith('FLANK')) { const q = wrap(stand ? gd - 1 - Z : Y, 4); return K.torso(left ? 11 - q : 4 + q, Math.max(5, r0) + along); } // the ribs' side of the chest, below the reactor
	return K.torso(backC, row);
}

// Which look: 'plates', or 'skin' (the skin on every plate). The other one for both generators: STYLE=skin node scratchpad/v01811/make_pet_armor.js,
// and the same with make_wolf_armor.js.
const STYLE = process.env.STYLE || 'plates';

// ---- the clean plates (style 'plates'): the skin stays on face, helmet, chest and lower legs; back, flanks, neck, haunches and upper legs are whole
// panels in the skin's own shades, the same left and right. main / trim: its two colours (snapped to the skin's); trim2: a third. shoulder, haunch,
// thigh: the colour of the panel in the middle of it ('' = none, 'band' = a stripe low on it); back: 'pair' = two stripes along the body, 'spine' = one down the middle.
const CLEAN = {
	mark_2: { main: 'a81c14', trim: 'cfa552', back: 'spine', shoulder: '', haunch: 'trim', thigh: 'trim' },
	mark_6: { main: 'ad1f16', trim: 'c3cbcf', back: 'spine', shoulder: 'trim', haunch: 'trim', thigh: 'trim' },
	mark_vii: { main: 'b22118', trim: 'f5a623', back: 'pair', shoulder: 'band', haunch: 'trim', thigh: '' },
	mark_9: { main: '211c27', trim: 'b89850', back: 'spine', shoulder: 'trim', haunch: 'trim', thigh: 'trim' },
	mark_11: { main: '2580bd', trim: 'c2cccd', back: 'spine', shoulder: 'trim', haunch: 'trim', thigh: 'trim' },
	mark_12: { main: '1a1e2a', trim: '384666', back: 'spine', shoulder: 'trim', haunch: 'trim', thigh: '' },
	mark_14: { main: 'd3d9e3', trim: 'f59f1f', back: 'pair', shoulder: 'trim', haunch: 'trim', thigh: '' },
	mark_15: { main: 'b82322', trim: 'd2b066', back: 'pair', shoulder: 'trim', haunch: 'trim', thigh: 'trim' },
	mark_16: { main: '780c0a', trim: 'cfa552', back: '', shoulder: 'trim', haunch: '', thigh: '' }, // v0.18.12: the dark one, gold on its face and shoulders only, as on the suit
};
/** [light, mid, dark, line] of both colours, each the closest shade the skin really has. */
function shades(K, s) {
	const all = []; for (let c = 0; c < 24; c++) for (let r = 0; r < 12; r++) all.push(K.torso(c, r)); for (const arm of [true, false]) for (let c = 0; c < 16; c++) for (let r = 0; r < 12; r++) all.push(K.limb(arm, false, c, r));
	const own = all.filter(q => !q.g).map(q => q.c), hex = h => [0, 2, 4].map(i => parseInt(h.slice(i, i + 2), 16)), dist = (a, b) => a.reduce((n, q, i) => n + (q - b[i]) ** 2, 0);
	const near = c => own.reduce((a, b) => dist(b, c) < dist(a, c) ? b : a);
	const ramp = h => { const m = near(hex(h)), n = k => { const want = m.map(q => q * k), got = near(want); return dist(got, want) < 900 ? got : want; }; return [n(1.13), m, n(0.8), n(0.58)]; };
	return { main: ramp(s.main), trim: ramp(s.trim) };
}
/** The colour of a clean plate's texel; null = this plate keeps the skin. */
function plate(pal, s, b, dir, X, Y, Z, wings) {
	const { name, part, gw, gh, gd } = b, M = pal.main, R = pal.trim, along = wings ? Y : Z, len = wings ? gh : gd;
	const lit = (p, j, n) => p[n < 3 ? 1 : j === 0 ? 0 : j === n - 1 ? 2 : 1], under = dir === 'down';
	if (part === 'EMITTER' && name !== 'lens' && name !== 'mount') return M[dir === 'up' ? 0 : 1];
	if (/^BACK/.test(part) || name === 'rump' || name === 'rump_low') {
		if (name === 'strap2') return R[under ? 2 : 1];
		if (name.startsWith('spine')) return (s.back === 'spine' ? R : M)[dir === 'up' || dir === 'back' && wings ? 0 : 2];
		const edge = Math.min(X, gw - 1 - X); // from either side
		if (name === 'rump' || name === 'rump_low' || name === 'front') return s.back === 'pair' && edge === 1 && gw > 5 ? R[1] : lit(M, Y, gh);
		if (dir === (wings ? 'back' : 'up')) return s.back === 'pair' && edge === 1 && gw > 5 ? R[1] : along === len - 1 && len > 2 ? M[2] : edge === 0 ? M[1] : M[0];
		return M[2];
	}
	if (part.startsWith('FLANK') || part.startsWith('SHOULDER')) {
		const w = wings ? gd : gd, i = Math.min(Z, gd - 1 - Z), j = Math.min(Y, gh - 1 - Y);
		if (dir !== 'side') return M[dir === 'up' ? 0 : under ? 3 : 2];
		if (name === 'flank1') return gh > 2 && Y === (gh >> 1) ? R[1] : gh > 4 && Y === (gh >> 1) + 1 ? R[2] : lit(M, Y, gh); // one stripe along the body
		const want = name === 'shoulder' ? s.shoulder : s.haunch;
		if (want === 'band') return Y >= gh - 2 && Y < gh - 1 || gh < 4 && Y === gh - 1 ? R[1] : lit(M, Y, gh);
		if (want && i > 0 && j > 0 && w > 3 && gh > 2) return lit(R, Y - 1, gh - 2);
		return lit(M, Y, gh);
	}
	if (part === 'COLLAR') return name === 'collar' && (gd > gh || wings ? Y === gh - 1 : Z === gd - 1) ? R[1] : dir === 'up' ? M[0] : lit(M, Y, gh);
	if (part === 'TAIL') return (name === 'tail2' ? R : M)[under ? 2 : dir === 'up' ? 0 : 1];
	if (name === 'kneecap') return R[Y === 0 ? 0 : 1];
	if (name === 'thigh') {
		if (dir === 'up') return M[1];
		const i = dir === 'side' ? Math.min(Z, gd - 1 - Z) : Math.min(X, gw - 1 - X), band = Y === gh - 1 && gh > 2;
		if (s.thigh) return Y === 0 && gh > 2 ? M[1] : lit(R, Y - 1, gh - 1);
		return band ? R[1] : lit(M, Y, gh - 1);
	}
	return null;
}

/** The suit's own battle damage (textures/armor/damage: its skin twice as fine, tiers 1-9 under each other). */
const atlases = {};
function damage(id, tier) {
	const [base, glow, hot] = ['', '_glow', '_hot'].map(n => atlases[id + n] || (atlases[id + n] = PNG.read(`${ARMOR}damage/${id}${n}.png`)));
	const read = (im, x, y) => { const i = (((tier - 1) * 128 + y) * im.W + x) * 4; return im.px[i + 3] > 40 ? [im.px[i], im.px[i + 1], im.px[i + 2]] : null; };
	return (q, x, y) => { for (let l = q; l && l.at; l = l.low) { const X = l.at[0] * 2 + x, Y = l.at[1] * 2 + y, c = read(base, X, Y); if (c) return { c, g: read(glow, X, Y), hot: read(hot, X, Y) }; } return null; };
}

/** The side of a plate that shows the picture. */
const MAIN = (body, b) => b.part === 'EMITTER' || b.part === 'HELMET' || b.bone === 'LEG' || b.part === 'COLLAR' || b.part === 'TAIL' ? null : b.part === 'FACE' ? b.name === 'face' ? 'front' : null : b.part === 'CHEST' ? body.reactorDown ? 'down' : 'front'
		: b.part.startsWith('SHOULDER') || b.part.startsWith('FLANK') ? 'side' : b.name === 'rump' || b.name === 'rump_low' ? 'back' : b.name === 'front' ? 'front' : b.name === 'strap2' ? null : body.wings ? 'back' : 'up';

/** tier 0: the clean suit; else twice as fine, with that tier's damage. */
function paint(body, id, tier = 0, style = STYLE) {
	const K = skin(id), n = tier ? 2 : 1, T = body.tex * n, hurt = tier ? damage(id, tier) : null, px = Buffer.alloc(T * T * 4), gl = Buffer.alloc(T * T * 4), { faces } = require('./paint.js');
	const H = Object.fromEntries(['helm', 'face', 'chest', 'reactor'].map(n => [n, body.plates.find(b => b.name === n)]));
	const put = (buf, [x, y], c) => { const i = (y * T + x) * 4; for (let e = 0; e < 3; e++) buf[i + e] = clamp(Math.round(c[e]), 0, 255); buf[i + 3] = 255; };
	const clean = style === 'plates' ? CLEAN[id] : null, pal = clean && shades(K, clean), dirty = (a, b) => { // is damaged pixel a only skin pixel b, darker and greyer (a = k * b + grey)? null = no, real damage
		const ma = (a[0] + a[1] + a[2]) / 3, mb = (b[0] + b[1] + b[2]) / 3, vv = b.reduce((n, q) => n + (q - mb) ** 2, 0);
		const k = vv < 900 ? ma / (mb + 1) : a.reduce((n, q, i) => n + (q - ma) * (b[i] - mb), 0) / vv, grey = ma - k * mb;
		return k > 0.45 && k < 1.15 && grey < 60 && a.reduce((n, q, i) => n + Math.abs(q - k * b[i] - grey), 0) < 40 ? c => c.map(e => e * k + grey) : null;
	};
	for (const b of body.plates) {
		const main = MAIN(body, b), { gw, gh, gd } = b;
		for (const F of faces(b)) for (let j = 0; j < F.H; j++) for (let i = 0; i < F.W; i++) {
			const { dir } = F, X = dir === 'side' ? F.left ? gw - 1 : 0 : i, Y = dir === 'up' ? 0 : dir === 'down' ? gh - 1 : j, Z = dir === 'up' || dir === 'down' ? j : dir === 'side' ? i : dir === 'front' ? 0 : gd - 1;
			// the thickness of a plate: the pixels of its edge, a little darker
			const shown = !main || dir === main || body.eyesBeside && b.name === 'face' && dir === 'side' || dir === 'up' && b.name === 'shoulder';
			let q = pick(K, body, H, b, shown ? dir : main, F.left, X, Y, Z), c;
			if (q && q.g && b.part === 'COLLAR') for (let n = 1; q.g && n < 8; n++) q = pick(K, body, H, b, shown ? dir : main, F.left, X, Y + n, Z + n); // no second reactor on the neck
			if (q && q.g && b.part === 'COLLAR') q = null;
			if (!q) { const n = b.m === 'ribs' ? dir === 'side' && !body.wings ? Z : Y : -1; c = n < 0 ? K.dark[1] : K.dark[n % 2 ? 3 : 0]; q = { c }; }
			const drawn = clean && q.at !== undefined && plate(pal, clean, b, dir, X, Y, Z, body.wings);
			if (drawn) q = { ...q, c: drawn, skin: q.c, g: null };
			const shade = drawn ? 1 : !shown ? 0.78 : /^(spine|crest)/.test(b.name) ? 1.08 : 1, [tx, ty] = F.at(i, j);
			for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) {
				const h = hurt ? hurt(q, x, y) || { c: hurt && q.at ? K.dark[3] : q.c.map(e => e * (1 - tier * 0.03)) } : q, to = [tx * n + x, ty * n + y];
				put(px, to, (drawn && hurt && dirty(h.c, q.skin) ? dirty(h.c, q.skin)(drawn) : h.c).map(e => e * shade));
				const g = h.hot || (shown && !drawn ? h.g : null); if (g) put(gl, to, g.map(e => e * (h.hot ? 0.8 : 0.55)));
			}
		}
	}
	return { T, px, gl };
}

/**
 * v0.18.12 the plan of a body's clean plates for a suit that nobody has painted a look for: not colours but where each comes from. The client's
 * PetPlainPlates reads it and the suit's own skin. Alpha 255 always; blue = what it is: 200 a skin pixel, 210 one of the faceplate's (red, green = x, y on the
 * head, body and limbs, not their outer layer), 100 main colour, 110 trim (red = which shade, 0..3), 50 a joint (red = which), 30 a lamp; plus 1 / 2 = a little darker / lighter.
 */
function plan(body) {
	const like = 'mark_16', K = skin(like), T = body.tex, px = Buffer.alloc(T * T * 4), { faces } = require('./paint.js');
	const H = Object.fromEntries(['helm', 'face', 'chest', 'reactor'].map(n => [n, body.plates.find(b => b.name === n)])), look = { back: 'pair', shoulder: 'trim', haunch: 'trim', thigh: 'trim' };
	const tags = { main: [0, 1, 2, 3].map(i => [i, 0, 100]), trim: [0, 1, 2, 3].map(i => [i, 0, 110]) };
	const inner = ([x, y]) => y < 8 && x >= 56 ? [x - 48, y + 8, 210] : y < 16 && x >= 32 ? [x - 32, y, 200] : y >= 32 && y < 48 ? [x, y - 16, 200] : y >= 48 && x < 16 ? [x + 16, y, 200] : y >= 48 && x >= 48 ? [x - 16, y, 200] : [x, y, 200];
	for (const b of body.plates) for (const F of faces(b)) for (let j = 0; j < F.H; j++) for (let i = 0; i < F.W; i++) {
		const { dir } = F, X = dir === 'side' ? F.left ? b.gw - 1 : 0 : i, Y = dir === 'up' ? 0 : dir === 'down' ? b.gh - 1 : j, Z = dir === 'up' || dir === 'down' ? j : dir === 'side' ? i : dir === 'front' ? 0 : b.gd - 1;
		const main = MAIN(body, b), shown = !main || dir === main || body.eyesBeside && b.name === 'face' && dir === 'side' || dir === 'up' && b.name === 'shoulder';
		let q = pick(K, body, H, b, shown ? dir : main, F.left, X, Y, Z), c;
		if (q && q.g && b.part === 'COLLAR') q = null;
		const drawn = q && q.at !== undefined && plate(tags, look, b, dir, X, Y, Z, body.wings);
		if (drawn) c = drawn;
		else if (!q) { const n = b.m === 'ribs' ? dir === 'side' && !body.wings ? Z : Y : -1; c = [n < 0 ? 1 : n % 2 ? 3 : 0, 0, 50]; }
		else if (!q.at) c = [0, 0, 30];
		else { c = inner(q.at); if (b.part === 'FACE' && q.at[1] < 16 && c[0] >= 8 && c[0] < 16 && c[1] >= 8) c[2] = 210; }
		const [tx, ty] = F.at(i, j), o = (ty * T + tx) * 4, more = drawn ? 0 : !shown ? 1 : /^(spine|crest)/.test(b.name) ? 2 : 0;
		px[o] = c[0]; px[o + 1] = c[1]; px[o + 2] = c[2] + more; px[o + 3] = 255;
	}
	return { T, px };
}
module.exports = { IDS, skin, grid, paint, plan };
