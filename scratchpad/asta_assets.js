// v0.18.7 Asta (Black Clover): paints every Asta texture and writes the GeckoLib / item / block JSON.
// Run from the repo root: node scratchpad/asta_assets.js [path to vanilla enchanting_table_book.png]
// All art is painted here pixel by pixel (no downloaded skins). The Cursed Grimoire recolours the vanilla enchanting-table book
// texture (passed in, extracted from the game jar) so it fits the vanilla BookModel's UV layout.
const fs = require('fs'), path = require('path');
const png = require('./pnglib.js');
const A = 'src/main/resources/assets/projecthero/';
const TEX = A + 'textures/entity/asta/';
fs.mkdirSync(TEX, { recursive: true });

// ------------------------------------------------------------------ canvas helpers
function canvas(W, H) { return { W, H, px: Buffer.alloc(W * H * 4) }; }
function hex(c, a = 255) { return [(c >> 16) & 255, (c >> 8) & 255, c & 255, a]; }
function set(cv, x, y, c) { if (x < 0 || y < 0 || x >= cv.W || y >= cv.H) return; const i = (y * cv.W + x) * 4; cv.px[i] = c[0]; cv.px[i + 1] = c[1]; cv.px[i + 2] = c[2]; cv.px[i + 3] = c[3]; }
function get(cv, x, y) { const i = (y * cv.W + x) * 4; return [cv.px[i], cv.px[i + 1], cv.px[i + 2], cv.px[i + 3]]; }
function rect(cv, x, y, w, h, c) { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) set(cv, x + i, y + j, typeof c === 'function' ? c(i, j) : c); }
function save(cv, f) { fs.mkdirSync(path.dirname(f), { recursive: true }); png.write(f, cv.W, cv.H, cv.px); console.log('wrote', f); }
let seed = 1;
function rnd(x, y, s = 0) { let h = (x * 374761393 + y * 668265263 + s * 2147483647 + seed * 1013904223) >>> 0; h = (h ^ (h >>> 13)) * 1274126177 >>> 0; return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }
function shade(c, f) { return [Math.max(0, Math.min(255, Math.round(c[0] * f))), Math.max(0, Math.min(255, Math.round(c[1] * f))), Math.max(0, Math.min(255, Math.round(c[2] * f))), c[3]]; }
function tex(c, x, y, amt = 0.12, s = 0) { return shade(c, 1 - amt / 2 + rnd(x, y, s) * amt); }

// Box UV faces for a cube at (u,v) of size w,h,d: returns {top,bottom,right,front,left,back} as [x,y,w,h]
function faces(u, v, w, h, d) {
	return { top: [u + d, v, w, d], bottom: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + d + w + d, v + d, w, h] };
}
// paint a box: fn(face, i, j, fw, fh) -> colour or null
function box(cv, u, v, w, h, d, fn) {
	const F = faces(u, v, w, h, d);
	for (const [name, [x, y, fw, fh]] of Object.entries(F)) for (let j = 0; j < fh; j++) for (let i = 0; i < fw; i++) { const c = fn(name, i, j, fw, fh); if (c) set(cv, x + i, y + j, c); }
}

// ------------------------------------------------------------------ the player skins (64x64, classic arms)
const SKIN = hex(0xE3B08E), SKIN_D = hex(0xC48E6E), HAIR = hex(0xD6D6CE), HAIR_D = hex(0x9E9E96), BAND = hex(0x18181C);
const ROBE = hex(0x141418), ROBE_L = hex(0x26262E), SHIRT = hex(0x2C2C34), PANTS = hex(0x3A3A42), BOOT = hex(0x2A1E18), BELT = hex(0x5A3A22), GOLD = hex(0xC8A85A);
const BLACK = hex(0x0E0C12), BLACK_L = hex(0x222028), VEIN = hex(0x5A1620), RED = hex(0xD01E2E), EYE_G = hex(0x3A9A4A), WHITE = hex(0xF2F0E8);

function astaSkin(variant) { // 'base' | 'partial' | 'full' | 'union'
	seed = 11;
	const cv = canvas(64, 64);
	const black = variant !== 'base';
	const dark = variant === 'full' || variant === 'union';
	const hair = (x, y) => dark ? (rnd(x, y, 3) < 0.45 ? tex(HAIR, x, y) : tex(hex(0x3A3A42), x, y)) : (rnd(x, y, 3) < 0.25 ? tex(HAIR_D, x, y) : tex(HAIR, x, y));
	const eyeC = variant === 'base' || variant === 'partial' ? EYE_G : RED;
	// head
	box(cv, 0, 0, 8, 8, 8, (f, i, j) => {
		if (variant === 'union') return tex(BLACK, i, j);
		if (f === 'top' || f === 'back') return hair(i, j + (f === 'back' ? 20 : 0));
		if (f === 'bottom') return tex(SKIN_D, i, j);
		if (f === 'right' || f === 'left') { if (j < 4) return hair(i, j + 30); if (j === 2) return BAND; return j >= 7 ? tex(SKIN_D, i, j) : tex(SKIN, i, j); }
		// front
		if (j <= 1) return hair(i, j + 40);
		if (j === 2) return i === 0 || i === 7 ? hair(i, 2) : tex(BAND, i, j, 0.05);
		if (j === 3) return (i === 1 || i === 2 || i === 5 || i === 6) ? hex(0x6A6A68) : tex(SKIN, i, j, 0.05);
		if (j === 4 || j === 5) {
			if (i === 1 || i === 6) return WHITE;
			if (i === 2 || i === 5) return j === 4 ? eyeC : shade(eyeC, 0.7);
			return tex(SKIN, i, j, 0.05);
		}
		if (j === 6 && (i === 3 || i === 4)) return SKIN_D;
		return tex(SKIN, i, j, 0.05);
	});
	// hat layer: spiky hair tufts
	box(cv, 32, 0, 8, 8, 8, (f, i, j) => {
		if (variant === 'union') return null;
		if (f === 'top') return rnd(i, j, 5) < 0.55 ? hair(i, j + 50) : null;
		if (f === 'front') return j === 0 && i % 2 === 0 ? hair(i, 60) : j === 1 && (i === 0 || i === 3 || i === 7) ? hair(i, 61) : null;
		if (f === 'right' || f === 'left' || f === 'back') return j < 3 && rnd(i, j, f.length) < 0.5 ? hair(i, j + 70) : null;
		return null;
	});
	// body: shirt, robe edges, belt; back: the robe with the Black Bull emblem
	box(cv, 16, 16, 8, 12, 4, (f, i, j) => {
		if (variant === 'union') return tex(BLACK, i, j);
		if (f === 'front') { if (j === 8) return i === 3 || i === 4 ? GOLD : tex(BELT, i, j); if (i === 0 || i === 7) return tex(ROBE, i, j); return j > 8 ? tex(PANTS, i, j) : tex(SHIRT, i, j); }
		if (f === 'back') { if (j === 8) return tex(BELT, i, j); return j > 8 ? tex(PANTS, i, j) : tex(ROBE, i, j); }
		if (f === 'top') return tex(ROBE, i, j);
		if (f === 'bottom') return tex(PANTS, i, j);
		return j === 8 ? tex(BELT, i, j) : j > 8 ? tex(PANTS, i, j) : tex(ROBE, i, j);
	});
	// jacket layer: the short Black Bull robe over the shoulders and back, ragged hem
	const bull = ['.#....#.', '.##..##.', '..####..', '..#..#..', '..####..', '...##...'];
	box(cv, 16, 32, 8, 12, 4, (f, i, j) => {
		if (variant === 'union') return null;
		if (f === 'top') return tex(ROBE_L, i, j);
		if (f === 'back') { if (j >= 1 && j <= 6 && bull[j - 1][i] === '#') return GOLD; if (j < 9 || (j === 9 && i % 2 === 0)) return tex(ROBE_L, i, j); return null; }
		if (f === 'front') { if (i <= 1 || i >= 6) return j < 8 || (j === 8 && i % 2) ? tex(ROBE_L, i, j) : null; if (j === 0) return tex(ROBE_L, i, j); if (i === 6 && j === 2) return GOLD; return null; }
		if (f === 'left' || f === 'right') return j < 9 ? tex(ROBE_L, i, j) : null;
		return null;
	});
	// arms
	const armFn = (blackArm) => (f, i, j) => {
		if (blackArm) {
			const v = (rnd(i, j, 9) < 0.12 || (f === 'front' && (i + j) % 5 === 0 && j > 3)) ? VEIN : null;
			return v || tex(j > 9 ? BLACK_L : BLACK, i, j, 0.2);
		}
		if (f === 'top') return tex(ROBE, i, j);
		if (j < 4) return tex(ROBE, i, j);
		if (j === 9 || j === 10) return tex(hex(0x3A2A22), i, j);
		if (f === 'bottom') return tex(SKIN_D, i, j);
		return tex(SKIN, i, j, 0.06);
	};
	const rightBlack = black, leftBlack = dark;
	box(cv, 40, 16, 4, 12, 4, armFn(rightBlack));
	box(cv, 32, 48, 4, 12, 4, armFn(leftBlack));
	// sleeve layers: black wisps round the cursed arms
	const sleeve = (on) => (f, i, j) => on && f !== 'top' && f !== 'bottom' && rnd(i, j, f.length + 20) < 0.18 && j > 2 ? hex(0x0A080C, 200) : null;
	box(cv, 40, 32, 4, 12, 4, sleeve(rightBlack));
	box(cv, 48, 48, 4, 12, 4, sleeve(leftBlack));
	// legs
	const legFn = (f, i, j) => variant === 'union' ? tex(BLACK, i, j) : f === 'top' ? tex(PANTS, i, j) : j >= 9 ? tex(BOOT, i, j) : (j === 8 && rnd(i, j) < 0.5 ? tex(BOOT, i, j) : tex(PANTS, i, j));
	box(cv, 0, 16, 4, 12, 4, legFn);
	box(cv, 16, 48, 4, 12, 4, legFn);
	return cv;
}
save(astaSkin('base'), TEX + 'asta_base.png');
save(astaSkin('partial'), TEX + 'asta_black_partial.png');
save(astaSkin('full'), TEX + 'asta_black_full.png');
save(astaSkin('union'), TEX + 'asta_union_skin.png');

// ------------------------------------------------------------------ the tower's mages (64x64, player model)
function mageSkin(robe, trim, dark, eye, extra) {
	seed = robe & 255;
	const cv = canvas(64, 64);
	const R = hex(robe), T = hex(trim), D = hex(dark), E = hex(eye), FACE = hex(0x9AA0A8), FACE_D = hex(0x6A7078);
	box(cv, 0, 0, 8, 8, 8, (f, i, j) => {
		if (f === 'front') {
			if (j < 2 || i === 0 || i === 7) return tex(D, i, j);
			if (j === 3 && (i === 2 || i === 5)) return E;
			if (extra === 'beard' && j >= 5) return tex(hex(0xE8E8E8), i, j, 0.08);
			if (j === 6 && (i === 3 || i === 4)) return FACE_D;
			return tex(j === 2 ? FACE_D : FACE, i, j, 0.08);
		}
		return tex(D, i, j);
	});
	box(cv, 32, 0, 8, 8, 8, (f, i, j) => { // the hood
		if (f === 'front') return j === 0 || i === 0 || i === 7 ? (j === 0 ? tex(T, i, j) : tex(R, i, j)) : null;
		if (f === 'bottom') return null;
		return tex(R, i, j + 3);
	});
	box(cv, 16, 16, 8, 12, 4, (f, i, j) => {
		if (f === 'front') {
			if (i === 3 || i === 4) return tex(T, i, j, 0.06);
			if (j === 6) return tex(hex(0x3A2A1A), i, j);
			if (extra === 'beard' && j < 3 && i > 1 && i < 6) return tex(hex(0xE8E8E8), i, j, 0.08);
			if (extra === 'vines' && rnd(i, j, 4) < 0.22) return rnd(i, j, 5) < 0.2 ? hex(0xB02030) : hex(0x4A8A2E);
			return tex(R, i, j);
		}
		if (f === 'back' && j >= 2 && j <= 5 && i >= 2 && i <= 5) return (i === 2 || i === 5 || j === 2 || j === 5) ? T : tex(D, i, j); // a sigil
		return tex(R, i, j);
	});
	box(cv, 16, 32, 8, 12, 4, (f, i, j) => j >= 10 && (f === 'front' || f === 'back' || f === 'left' || f === 'right') ? (rnd(i, j, 8) < 0.5 ? tex(R, i, j) : null) : (f === 'top' ? null : (j === 11 ? null : null)));
	const arm = (f, i, j) => j >= 10 ? (f === 'top' ? tex(R, i, j) : tex(FACE, i, j, 0.06)) : (j === 9 ? tex(T, i, j) : tex(R, i, j));
	box(cv, 40, 16, 4, 12, 4, arm);
	box(cv, 32, 48, 4, 12, 4, arm);
	box(cv, 40, 32, 4, 12, 4, (f, i, j) => j === 8 && f !== 'top' && f !== 'bottom' ? tex(T, i, j) : null);
	box(cv, 48, 48, 4, 12, 4, (f, i, j) => j === 8 && f !== 'top' && f !== 'bottom' ? tex(T, i, j) : null);
	const leg = (f, i, j) => j >= 9 ? tex(hex(0x1E1A18), i, j) : j === 8 ? tex(T, i, j) : tex(R, i, j);
	box(cv, 0, 16, 4, 12, 4, leg);
	box(cv, 16, 48, 4, 12, 4, leg);
	box(cv, 0, 32, 4, 12, 4, (f, i, j) => j < 8 && f !== 'top' ? tex(R, i, j) : null); // the robe skirt over the legs
	box(cv, 0, 48, 4, 12, 4, (f, i, j) => j < 8 && f !== 'top' ? tex(R, i, j) : null);
	return cv;
}
save(mageSkin(0x8A1E14, 0xE0A030, 0x3A0C08, 0xFF8A20), TEX + 'fallen_mage_fire.png');
save(mageSkin(0x5A8A6A, 0xE8F4E8, 0x24402E, 0xC8FFF0), TEX + 'fallen_mage_wind.png');
save(mageSkin(0x2E5A22, 0x8A6A3A, 0x142A12, 0xA8FF40, 'vines'), TEX + 'fallen_mage_thorn.png');
save(mageSkin(0x55555E, 0xC8A85A, 0x2A2A30, 0xFFD860, 'beard'), TEX + 'archivist.png');

// ------------------------------------------------------------------ Asta's horns and wings (asta_parts.png, 64x64)
{
	seed = 5;
	const cv = canvas(64, 64);
	const HORN = hex(0x2A2630), HORN_L = hex(0x5A5262);
	rect(cv, 0, 0, 8, 4, (i, j) => tex(HORN, i, j));
	rect(cv, 8, 0, 6, 4, (i, j) => tex(HORN, i, j + 5));
	rect(cv, 16, 0, 4, 5, (i, j) => tex(j < 2 ? HORN_L : HORN, i, j + 9));
	// wing 16x20 (front at 0,16; back mirrored at 16,16). x 0 = the edge on his back, y 0 = top.
	const wing = (x, y) => {
		const top = Math.round(7 - x * 0.45);
		const bottom = Math.round(19 - x * 0.35 - (x % 4 === 3 ? 3 : x % 4 === 2 ? 1 : 0));
		if (y < top || y > bottom) return null;
		if (rnd(x, y, 7) < 0.05 && y > top + 2) return null; // holes: tattered
		const bone = (y === top || y === top + 1) || (x % 4 === 0 && y < bottom - 1);
		return bone ? tex(hex(0x34303A), x, y, 0.1) : tex(hex(0x0C0A10), x, y, 0.2);
	};
	for (let y = 0; y < 20; y++) for (let x = 0; x < 16; x++) { const c = wing(x, y); if (c) { set(cv, x, 16 + y, c); set(cv, 16 + (15 - x), 16 + y, c); } }
	save(cv, TEX + 'asta_parts.png');
}

// ------------------------------------------------------------------ the Devil and the Devil Union body (GeckoLib)
// One rig for both (the Devil is drawn 1.5x). Bones: root > body > head (horns), arms (claws), wings, loincloth; legs.
function rig() {
	const bones = [];
	let u = 0, v = 0, rowH = 0;
	const W = 128;
	const cube = (origin, size, part) => {
		const [w, h, d] = size.map(Math.ceil);
		const bw = 2 * d + 2 * w, bh = d + h;
		if (u + bw > W) { u = 0; v += rowH; rowH = 0; }
		const c = { origin, size, uv: [u, v], part, dims: [w, h, d] };
		u += bw; rowH = Math.max(rowH, bh);
		return c;
	};
	const bone = (name, parent, pivot, cubes, rotation) => { const b = { name, pivot, cubes }; if (parent) b.parent = parent; if (rotation) b.rotation = rotation; bones.push(b); };
	bone('root', null, [0, 0, 0], []);
	bone('body', 'root', [0, 12, 0], [cube([-4, 12, -2], [8, 12, 4], 'body')]);
	bone('cloth', 'body', [0, 12, -2.1], [cube([-3, 6, -2.1], [6, 6, 0], 'cloth')]);
	bone('head', 'body', [0, 24, 0], [cube([-4, 24, -4], [8, 8, 8], 'head')]);
	for (const s of [-1, 1]) {
		const n = s < 0 ? 'right' : 'left';
		bone(n + '_horn', 'head', [s * 3.2, 31, -1], [cube([s * 3.2 - 1, 31, -2], [2, 3, 2], 'horn')], [-10, 0, s * 28]); // v0.18.7 rework: outward (they crossed into an X)
		bone(n + '_horn_tip', n + '_horn', [s * 3.2, 34, -1], [cube([s * 3.2 - 0.5, 34, -1.5], [1, 4, 1], 'horn_tip')], [-25, 0, -s * 12]);
		bone(n + '_arm', 'body', [s * 5, 22, 0], [cube([s < 0 ? -8 : 4, 12, -2], [4, 12, 4], 'arm'),
			cube([s < 0 ? -8 : 4, 10, -2], [1, 2, 1], 'claw'), cube([s < 0 ? -6.5 : 5.5, 10, -2], [1, 2, 1], 'claw'), cube([s < 0 ? -5 : 7, 10, -2], [1, 2, 1], 'claw')]);
		{ // v0.18.7 rework: solid -- a bar along the top and five 1-px-thick feathers hanging from it, longest towards the tip
			const cubes = [cube([s < 0 ? -17.5 : 1.5, 21, 2], [16, 2, 2], 'wing_bar')];
			const L = [9, 12, 14, 15, 13];
			for (let k = 0; k < 5; k++) { const x0 = s < 0 ? -1.5 - (k + 1) * 3.2 : 1.5 + k * 3.2; cubes.push(cube([x0, 21 - L[k], 2.5], [3.2, L[k], 1], 'wing_' + k)); }
			bone(n + '_wing', 'body', [s * 1.5, 21, 2], cubes, [0, s * 30, 0]);
		}
		bone(n + '_leg', 'root', [s * 2, 12, 0], [cube([s < 0 ? -4 : 0, 0, -2], [4, 12, 4], 'leg')]);
	}
	return { bones, H: v + rowH };
}
function geoJson(id, R, W, H) {
	return {
		format_version: '1.12.0', 'minecraft:geometry': [{
			description: { identifier: 'geometry.' + id, texture_width: W, texture_height: H, visible_bounds_width: 4, visible_bounds_height: 4, visible_bounds_offset: [0, 1.5, 0] },
			bones: R.bones.map(b => { const o = { name: b.name, pivot: b.pivot }; if (b.parent) o.parent = b.parent; if (b.rotation) o.rotation = b.rotation; if (b.cubes.length) o.cubes = b.cubes.map(c => ({ origin: c.origin, size: c.size, uv: c.uv })); return o; })
		}]
	};
}
function paintRig(R, W, H, union) {
	seed = union ? 77 : 66;
	const cv = canvas(W, H), glow = canvas(W, H);
	const B = hex(0x0E0C10), B2 = hex(0x1C1820), HORN = hex(0x3A343E), VEINC = hex(0xB0101E), EYE = hex(0xFF2A2A), HAIRU = hex(0xBEBEB6);
	for (const b of R.bones) for (const c of b.cubes) {
		const [w, h, d] = c.dims;
		box(cv, c.uv[0], c.uv[1], w, h, d, (f, i, j, fw, fh) => {
			const x = c.uv[0] + i, y = c.uv[1] + j;
			const g = (col) => { set(glow, x, y, col); return col; };
			switch (c.part) {
				case 'head':
					if (f === 'front') {
						if ((j === 4) && (i === 1 || i === 2 || i === 5 || i === 6)) return g(EYE);
						if (j === 6 && i >= 2 && i <= 5) return g(i % 2 ? hex(0xE0E0D8) : hex(0x5A0A10)); // teeth
						if (union && j <= 1) return tex(HAIRU, i, j);
						return tex(B2, i, j, 0.25);
					}
					if (union && (f === 'top' || f === 'back' || (j < 3 && (f === 'left' || f === 'right')))) return rnd(i, j, 4) < 0.4 ? tex(hex(0x5A5A60), i, j) : tex(HAIRU, i, j);
					return tex(B, i, j, 0.25);
				case 'horn': case 'horn_tip': return tex(c.part === 'horn_tip' && j < 2 ? hex(0x6A6072) : HORN, i, j, 0.2);
				case 'claw': return tex(hex(0x8A8090), i, j);
				case 'wing_bar': return tex(j === 0 ? hex(0x3A3440) : hex(0x1E1A24), x, y, 0.2);
				case 'wing_0': case 'wing_1': case 'wing_2': case 'wing_3': case 'wing_4': {
					// a dark feather: a lighter quill down the middle, ragged lighter tip
					if (f === 'top' || f === 'bottom') return tex(hex(0x18141C), x, y, 0.2);
					if (j >= fh - 2) return tex((i + j) % 2 ? hex(0x2E2834) : hex(0x46404E), x, y, 0.15);
					if ((f === 'front' || f === 'back') && i === Math.floor(fw / 2)) return tex(hex(0x332D3A), x, y, 0.1);
					if (union && (f === 'front' || f === 'back') && i === 0 && j % 5 === 2) return g(hex(0x8A1420));
					return tex(hex(0x141018), x, y, 0.3);
				}
				case 'wing': {
					const xx = f === 'back' ? fw - 1 - i : i; // the same silhouette from both sides
					const s = c.origin[0] < 0 ? fw - 1 - xx : xx; // x from the body outward
					const top = Math.round(6 - s * 0.4), bottom = Math.round(15 - s * 0.3 - (s % 4 === 3 ? 3 : s % 4 === 2 ? 1 : 0));
					if (j < top || j > bottom || (rnd(s, j, 7) < 0.06 && j > top + 2)) return null;
					if (s % 4 === 0 && rnd(s, j, 8) < 0.5) return g(hex(0x70101A));
					return tex(j <= top + 1 ? hex(0x2E2A34) : B, s, j, 0.2);
				}
				case 'cloth': return j > 4 && i % 2 ? null : tex(union ? hex(0x1A1A1E) : hex(0x2A0A10), i, j, 0.2);
				default: {
					// body, arms, legs: black with a red vein net (glows)
					// v0.18.7 rework: thin glowing cracks that run down the limbs and across the chest (random specks read as noise)
					const run = c.part === 'body' ? (j > 1 && j < 9 && (i === Math.floor(fw / 2) - 1 + ((j >> 1) % 2) || (j === 3 && i > 0 && i < fw - 1 && i % 3 !== 0))) : (i === Math.floor(fw / 2) && j > 1 && j % 4 !== 0);
					const vein = union ? run && (f === 'front' || f === 'back') : run || rnd(x, y, 3) < 0.03;
					if (vein && (f === 'front' || f === 'left' || f === 'right' || f === 'back')) return g(shade(VEINC, union ? 0.9 : 1));
					if (c.part === 'body' && f === 'front' && union && j === 0) return tex(hex(0x3A3A40), i, j);
					return tex(c.part === 'leg' && j > 8 ? B2 : B, x, y, 0.3);
				}
			}
		});
	}
	return { cv, glow };
}
const R = rig();
const GW = 128, GH = 64;
if (R.H > GH) throw new Error('rig texture too tall: ' + R.H);
fs.mkdirSync(A + 'geo', { recursive: true });
fs.mkdirSync(A + 'animations', { recursive: true });
fs.writeFileSync(A + 'geo/grimoire_devil.geo.json', JSON.stringify(geoJson('grimoire_devil', R, GW, GH), null, 1));
fs.writeFileSync(A + 'geo/asta_devil_union.geo.json', JSON.stringify(geoJson('asta_devil_union', R, GW, GH), null, 1));
for (const union of [false, true]) {
	const { cv, glow } = paintRig(R, GW, GH, union);
	const name = union ? 'asta_devil_union' : 'grimoire_devil';
	save(cv, TEX + name + '.png');
	save(glow, TEX + name + '_glowmask.png');
}

// animations: rotation keyframes in degrees
function clip(len, loop, bones) {
	const o = { animation_length: len, bones: {} };
	if (loop === true) o.loop = true; else if (loop === 'hold') o.loop = 'hold_on_last_frame';
	for (const [b, ch] of Object.entries(bones)) {
		o.bones[b] = {};
		for (const [k, frames] of Object.entries(ch)) {
			o.bones[b][k] = {};
			for (const [t, val] of frames) o.bones[b][k][t.toFixed(2)] = { vector: val };
		}
	}
	return o;
}
const wave = (len, amp, phase = 0, axis = 0, n = 4) => { const f = []; for (let i = 0; i <= n; i++) { const t = len * i / n; const a = Math.sin((i / n) * Math.PI * 2 + phase) * amp; const v = [0, 0, 0]; v[axis] = +a.toFixed(2); f.push([t, v]); } return f; };
const wingIdle = (len) => ({ right_wing: { rotation: wave(len, 6, 0, 1) }, left_wing: { rotation: wave(len, -6, 0, 1) } });
const wingFlap = (len) => ({ right_wing: { rotation: wave(len, 28, 0, 1) }, left_wing: { rotation: wave(len, -28, 0, 1) } });
const walk = (len, amp) => ({ right_leg: { rotation: wave(len, amp, 0, 0) }, left_leg: { rotation: wave(len, -amp, 0, 0) }, right_arm: { rotation: wave(len, -amp * 0.8, 0, 0) }, left_arm: { rotation: wave(len, amp * 0.8, 0, 0) } });
const swing = (side, len) => ({ [side + '_arm']: { rotation: [[0, [0, 0, 0]], [len * 0.35, [-150, side === 'right' ? 15 : -15, 0]], [len * 0.6, [30, 0, 0]], [len, [0, 0, 0]]] }, body: { rotation: [[0, [0, 0, 0]], [len * 0.35, [0, side === 'right' ? -20 : 20, 0]], [len * 0.6, [8, side === 'right' ? 25 : -25, 0]], [len, [0, 0, 0]]] } });
const devil = {
	'animation.grimoire_devil.idle': clip(2.4, true, { body: { rotation: wave(2.4, 2, 0, 0) }, head: { rotation: wave(2.4, -2, 0, 0) }, ...wingIdle(2.4), right_arm: { rotation: wave(2.4, 3, 0, 2) }, left_arm: { rotation: wave(2.4, -3, 0, 2) } }),
	'animation.grimoire_devil.walk': clip(1.0, true, { ...walk(1.0, 32), ...wingIdle(1.0) }),
	'animation.grimoire_devil.claw': clip(0.9, false, swing('right', 0.9)),
	'animation.grimoire_devil.wave': clip(1.2, false, { right_arm: { rotation: [[0, [0, 0, 0]], [0.5, [-170, 0, 0]], [0.65, [-20, 0, 0]], [1.2, [0, 0, 0]]] }, left_arm: { rotation: [[0, [0, 0, 0]], [0.5, [-170, 0, 0]], [0.65, [-20, 0, 0]], [1.2, [0, 0, 0]]] }, body: { rotation: [[0, [0, 0, 0]], [0.5, [-12, 0, 0]], [0.65, [25, 0, 0]], [1.2, [0, 0, 0]]] } }),
	'animation.grimoire_devil.slam': clip(1.6, false, { body: { rotation: [[0, [0, 0, 0]], [0.3, [20, 0, 0]], [0.6, [-10, 0, 0]], [1.0, [30, 0, 0]], [1.6, [0, 0, 0]]] }, right_arm: { rotation: [[0, [0, 0, 0]], [0.6, [-175, 0, 0]], [1.0, [-30, 0, 0]], [1.6, [0, 0, 0]]] }, left_arm: { rotation: [[0, [0, 0, 0]], [0.6, [-175, 0, 0]], [1.0, [-30, 0, 0]], [1.6, [0, 0, 0]]] }, ...wingFlap(1.6) }),
	'animation.grimoire_devil.roar': clip(1.5, false, { head: { rotation: [[0, [0, 0, 0]], [0.4, [-35, 0, 0]], [1.1, [-35, 0, 0]], [1.5, [0, 0, 0]]] }, right_arm: { rotation: [[0, [0, 0, 0]], [0.4, [-20, 0, 60]], [1.1, [-20, 0, 60]], [1.5, [0, 0, 0]]] }, left_arm: { rotation: [[0, [0, 0, 0]], [0.4, [-20, 0, -60]], [1.1, [-20, 0, -60]], [1.5, [0, 0, 0]]] }, right_wing: { rotation: [[0, [0, 0, 0]], [0.4, [0, -40, 0]], [1.1, [0, -40, 0]], [1.5, [0, 0, 0]]] }, left_wing: { rotation: [[0, [0, 0, 0]], [0.4, [0, 40, 0]], [1.1, [0, 40, 0]], [1.5, [0, 0, 0]]] } }),
	'animation.grimoire_devil.ring': clip(1.5, false, { body: { rotation: [[0, [0, 0, 0]], [0.75, [0, 180, 0]], [1.5, [0, 360, 0]]] }, right_arm: { rotation: [[0, [0, 0, 0]], [0.3, [0, 0, 80]], [1.2, [0, 0, 80]], [1.5, [0, 0, 0]]] }, left_arm: { rotation: [[0, [0, 0, 0]], [0.3, [0, 0, -80]], [1.2, [0, 0, -80]], [1.5, [0, 0, 0]]] } }),
	'animation.grimoire_devil.death': clip(2.0, 'hold', { body: { rotation: [[0, [0, 0, 0]], [0.6, [-15, 0, 0]], [2.0, [-80, 0, 0]]] }, head: { rotation: [[0, [0, 0, 0]], [2.0, [-30, 0, 0]]] }, right_wing: { rotation: [[0, [0, 0, 0]], [2.0, [0, 30, 40]]] }, left_wing: { rotation: [[0, [0, 0, 0]], [2.0, [0, -30, -40]]] } })
};
const union = {
	'animation.devil_union.idle': clip(2.4, true, { body: { rotation: wave(2.4, 1.5, 0, 0) }, ...wingIdle(2.4), right_arm: { rotation: [[0, [-28, 0, 8]], [1.2, [-31, 0, 9]], [2.4, [-28, 0, 8]]] }, left_arm: { rotation: wave(2.4, -3, 0, 2) } }), // round 5: the sword held out ready
	'animation.devil_union.walk': clip(0.8, true, { ...walk(0.8, 36), ...wingIdle(0.8) }),
	'animation.devil_union.fly': clip(0.6, true, { right_leg: { rotation: [[0, [25, 0, 0]], [0.6, [25, 0, 0]]] }, left_leg: { rotation: [[0, [35, 0, 0]], [0.6, [35, 0, 0]]] }, body: { rotation: [[0, [15, 0, 0]], [0.6, [15, 0, 0]]] }, right_arm: { rotation: [[0, [20, 0, 10]], [0.6, [20, 0, 10]]] }, left_arm: { rotation: [[0, [20, 0, -10]], [0.6, [20, 0, -10]]] }, ...wingFlap(0.6) }),
	'animation.devil_union.attack': clip(0.5, true, swing('right', 0.5)),
	// v0.18.7 rework: an overhead two-handed chop, the sword raised, the arms out for the spin
	'animation.devil_union.chop': clip(0.6, true, { right_arm: { rotation: [[0, [0, 0, 0]], [0.25, [-175, 0, 0]], [0.38, [-40, 0, 0]], [0.6, [-30, 0, 0]]] }, left_arm: { rotation: [[0, [0, 0, 0]], [0.25, [-175, 0, 0]], [0.38, [-40, 0, 0]], [0.6, [-30, 0, 0]]] }, body: { rotation: [[0, [0, 0, 0]], [0.25, [-12, 0, 0]], [0.38, [22, 0, 0]], [0.6, [18, 0, 0]]] }, ...wingFlap(0.6) }),
	'animation.devil_union.raise': clip(0.8, true, { right_arm: { rotation: [[0, [-170, 0, 0]], [0.8, [-170, 0, 0]]] }, left_arm: { rotation: [[0, [-20, 0, -30]], [0.8, [-20, 0, -30]]] }, ...wingFlap(0.8) }),
	'animation.devil_union.spin': clip(0.6, true, { right_arm: { rotation: [[0, [0, 0, 85]], [0.6, [0, 0, 85]]] }, left_arm: { rotation: [[0, [0, 0, -85]], [0.6, [0, 0, -85]]] }, ...wingFlap(0.6) })
};
fs.writeFileSync(A + 'animations/grimoire_devil.animation.json', JSON.stringify({ format_version: '1.8.0', animations: devil }, null, 1));
fs.writeFileSync(A + 'animations/asta_devil_union.animation.json', JSON.stringify({ format_version: '1.8.0', animations: union }, null, 1));

// ------------------------------------------------------------------ the Cursed Grimoire (recoloured vanilla book texture)
{
	const src = process.argv[2];
	if (src && fs.existsSync(src)) {
		const b = png.read(src);
		const cv = { W: b.W, H: b.H, px: Buffer.from(b.px) };
		for (let y = 0; y < cv.H; y++) for (let x = 0; x < cv.W; x++) {
			const [r, g, bl, a] = get(cv, x, y);
			if (!a) continue;
			const lum = (r * 0.3 + g * 0.59 + bl * 0.11) / 255;
			const isPage = r > 180 && g > 170;
			let c = isPage ? [Math.round(170 * lum + 30), Math.round(150 * lum + 20), Math.round(110 * lum + 10), a] // burnt yellowed pages
				: [Math.round(40 * lum + 10), Math.round(26 * lum + 8), Math.round(30 * lum + 10), a]; // charred black leather
			if (!isPage && rnd(x, y, 3) < 0.04) c = [150, 20, 30, a]; // ember cracks
			if (isPage && rnd(x, y, 4) < 0.08) c = shade(c, 0.5); // scorch
			set(cv, x, y, c);
		}
		save(cv, TEX + 'cursed_grimoire.png');
	} else console.log('skipped cursed_grimoire.png (no vanilla book texture given)');
}

// ------------------------------------------------------------------ items (swords 32x32, the grimoire 16x16)
const ITEM = A + 'textures/item/';
function line(cv, x0, y0, x1, y1, w, fn) { // a thick diagonal stroke; fn(t, across) -> colour
	const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)) * 2;
	for (let k = 0; k <= n; k++) {
		const t = k / n, cx = x0 + (x1 - x0) * t, cy = y0 + (y1 - y0) * t;
		for (let a = -w / 2; a <= w / 2; a += 0.5) {
			const px = Math.round(cx + a * 0.7071), py = Math.round(cy + a * 0.7071);
			const c = fn(t, a / (w / 2 || 1)); if (c) set(cv, px, py, c);
		}
	}
}
function sword(name, opts) {
	seed = name.length * 7;
	const cv = canvas(32, 32);
	const { blade, edge, width, guard, handle, tipBreak, cracks } = opts;
	// handle bottom-left -> tip top-right
	line(cv, 3, 28, 9, 22, 2, (t) => tex(hex(handle), Math.round(t * 20), 0, 0.3));
	set(cv, 2, 29, hex(0x5A5050)); set(cv, 3, 29, hex(0x5A5050)); set(cv, 2, 28, hex(0x5A5050));
	line(cv, 6, 19, 12, 25, guard.w, () => hex(guard.c));
	const end = tipBreak ? 25 : 29;
	line(cv, 10, 21, end, 32 - end, width, (t, a) => {
		if (tipBreak && t > 0.92 && Math.abs(a) > 0.3 && rnd(Math.round(t * 50), Math.round(a * 4)) < 0.6) return null;
		if (a > 0.7) return hex(edge);
		if (cracks && rnd(Math.round(t * 60), Math.round(a * 6), 2) < 0.08) return hex(cracks);
		return tex(hex(blade), Math.round(t * 60), Math.round(a * 10), 0.25);
	});
	// a dark outline
	const out = canvas(32, 32);
	for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) { const c = get(cv, x, y); if (c[3]) { set(out, x, y, c); continue; } for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const xx = x + dx, yy = y + dy; if (xx >= 0 && yy >= 0 && xx < 32 && yy < 32 && get(cv, xx, yy)[3]) { set(out, x, y, hex(0x050406)); break; } } }
	save(out, ITEM + name + '.png');
}
sword('demon_slayer', { blade: 0x2A2830, edge: 0x8A8698, width: 7, guard: { c: 0x1A1820, w: 4 }, handle: 0x4A3A30 });
sword('demon_dweller', { blade: 0x1E1C24, edge: 0xC8C4D8, width: 3, guard: { c: 0x3A3442, w: 5 }, handle: 0x3A3036 });
sword('demon_destroyer', { blade: 0x24202A, edge: 0x6A6078, width: 5, guard: { c: 0x2A2430, w: 4 }, handle: 0x4A2A22, tipBreak: true, cracks: 0xC0401E });
sword('demon_slayer_katana', { blade: 0x2E2C34, edge: 0xE8E8F0, width: 2, guard: { c: 0xC8A85A, w: 3 }, handle: 0x2A2A40 });
{
	seed = 99;
	const cv = canvas(16, 16);
	rect(cv, 2, 1, 12, 14, (i, j) => tex(hex(0x18161C), i, j, 0.25));
	rect(cv, 2, 1, 12, 1, hex(0xC8A85A)); rect(cv, 2, 14, 12, 1, hex(0xC8A85A)); rect(cv, 2, 1, 1, 14, hex(0xC8A85A)); rect(cv, 13, 1, 1, 14, hex(0xC8A85A));
	rect(cv, 14, 2, 1, 12, hex(0xD8CCA0)); // pages
	const clover = ['..#.#..', '.##.##.', '#.###.#', '.#####.', '..###..', '.#.#.#.', '...#...'];
	for (let j = 0; j < 7; j++) for (let i = 0; i < 7; i++) if (clover[j][i] === '#') set(cv, 4 + i, 4 + j, j === 6 ? hex(0x8A7040) : hex(0xC8A85A));
	save(cv, ITEM + 'five_leaf_grimoire.png');
	const blockTex = A + 'textures/block/grimoire_book.png';
	save(cv, blockTex);
}
const MODELS = A + 'models/item/';
fs.mkdirSync(MODELS, { recursive: true });
const handheld = (id, s) => ({ parent: 'minecraft:item/handheld', textures: { layer0: 'projecthero:item/' + id }, display: {
	// v0.18.7 rework: AstaPose draws the sword at his hand along each cut, in both views; the game's own third-person sword is hidden
	thirdperson_righthand: { rotation: [0, -90, 55], translation: [0, 4 + s, 0.5], scale: [0, 0, 0] },
	thirdperson_lefthand: { rotation: [0, 90, -55], translation: [0, 4 + s, 0.5], scale: [0, 0, 0] }
	// first person: no override -- vanilla handheld's own pose and size (bigger looked oversized in the v0.18.7 film)
	} });
fs.writeFileSync(MODELS + 'demon_slayer.json', JSON.stringify(handheld('demon_slayer', 2.0), null, 1));
fs.writeFileSync(MODELS + 'demon_dweller.json', JSON.stringify(handheld('demon_dweller', 1.35), null, 1));
fs.writeFileSync(MODELS + 'demon_destroyer.json', JSON.stringify(handheld('demon_destroyer', 1.5), null, 1));
fs.writeFileSync(MODELS + 'demon_slayer_katana.json', JSON.stringify(handheld('demon_slayer_katana', 1.4), null, 1));
fs.writeFileSync(MODELS + 'five_leaf_grimoire.json', JSON.stringify({ parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/five_leaf_grimoire' } }, null, 1));
fs.writeFileSync(MODELS + 'grimoire_altar.json', JSON.stringify({ parent: 'projecthero:block/grimoire_altar_full' }, null, 1));

// ------------------------------------------------------------------ the altar and the drifting pages (block models)
const BM = A + 'models/block/', BS = A + 'blockstates/';
fs.mkdirSync(BM, { recursive: true }); fs.mkdirSync(BS, { recursive: true });
const el = (from, to, t) => ({ from, to, faces: Object.fromEntries(['north', 'south', 'east', 'west', 'up', 'down'].map(f => [f, { texture: t }])) });
const altar = (full) => ({
	parent: 'minecraft:block/block', textures: { particle: 'minecraft:block/polished_blackstone', base: 'minecraft:block/polished_blackstone', col: 'minecraft:block/chiseled_polished_blackstone', book: 'projecthero:block/grimoire_book', pages: 'minecraft:block/white_terracotta' },
	elements: [el([1, 0, 1], [15, 2, 15], '#base'), el([3, 2, 3], [13, 10, 13], '#col'), el([2, 10, 2], [14, 12, 14], '#base')].concat(full ? [
		{ from: [4, 12, 5], to: [12, 13.5, 11], rotation: { origin: [8, 12, 8], axis: 'y', angle: 22.5 }, faces: { up: { texture: '#book' }, down: { texture: '#book' }, north: { texture: '#pages', uv: [0, 0, 16, 2] }, south: { texture: '#pages', uv: [0, 0, 16, 2] }, east: { texture: '#book', uv: [0, 0, 16, 2] }, west: { texture: '#pages', uv: [0, 0, 16, 2] } } }] : [])
});
fs.writeFileSync(BM + 'grimoire_altar.json', JSON.stringify(altar(false), null, 1));
fs.writeFileSync(BM + 'grimoire_altar_full.json', JSON.stringify(altar(true), null, 1));
fs.writeFileSync(BS + 'grimoire_altar.json', JSON.stringify({ variants: { 'has_grimoire=false': { model: 'projecthero:block/grimoire_altar' }, 'has_grimoire=true': { model: 'projecthero:block/grimoire_altar_full' } } }, null, 1));
fs.writeFileSync(BM + 'grimoire_ash.json', JSON.stringify({ textures: { particle: 'minecraft:block/white_concrete_powder' } }, null, 1));
fs.writeFileSync(BS + 'grimoire_ash.json', JSON.stringify({ variants: { '': { model: 'projecthero:block/grimoire_ash' } } }, null, 1));
// ------------------------------------------------------------------ v0.18.7 rework: the slash (plain white, tinted by the renderer) and the
// Black Form wing on the player (AstaLayer's boxes: a bar at (0,0) and five feathers at (k*8, 8)), fully opaque so it never reads see-through
{
	const s = canvas(16, 16);
	rect(s, 0, 0, 16, 16, hex(0xFFFFFF));
	save(s, TEX + 'slash.png');
	seed = 41;
	const w = canvas(64, 32);
	rect(w, 0, 0, 64, 32, (i, j) => tex(hex(0x141018), i, j, 0.3));
	rect(w, 0, 0, 36, 4, (i, j) => tex(j === 0 || j === 2 ? hex(0x3A3440) : hex(0x1E1A24), i, j, 0.2));
	for (let k = 0; k < 5; k++) {
		const u = k * 8;
		for (let j = 8; j < 24; j++) {
			set(w, u + 2, j, tex(hex(0x342E3C), u, j, 0.1)); // the quill, front
			set(w, u + 6, j, tex(hex(0x342E3C), u, j, 0.1)); // and back
		}
		for (let i = 0; i < 8; i++) for (let j = 21; j < 24; j++) if ((i + j) % 2 === 0 || j === 23) set(w, u + i, j, tex(hex(0x4A4452), u + i, j, 0.15));
	}
	save(w, TEX + 'asta_wing.png');
}
console.log('done');
