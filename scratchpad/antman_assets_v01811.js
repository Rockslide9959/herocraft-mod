// v0.18.11 Ant-Man: paints every Ant-Man texture and writes the GeckoLib ant model / animations and the block, item, recipe,
// loot and worldgen JSON. Run from the repo root: node scratchpad/antman_assets_v01811.js
// All art is painted here pixel by pixel (no downloaded skins).
const fs = require('fs'), path = require('path');
const png = require('./pnglib.js');
const A = 'src/main/resources/assets/projecthero/';
const D = 'src/main/resources/data/projecthero/';

// ------------------------------------------------------------------ canvas helpers
function canvas(W, H) { return { W, H, px: Buffer.alloc(W * H * 4) }; }
function hex(c, a = 255) { return [(c >> 16) & 255, (c >> 8) & 255, c & 255, a]; }
function set(cv, x, y, c) { x = Math.floor(x); y = Math.floor(y); if (!c || x < 0 || y < 0 || x >= cv.W || y >= cv.H) return; const i = (y * cv.W + x) * 4; cv.px[i] = c[0]; cv.px[i + 1] = c[1]; cv.px[i + 2] = c[2]; cv.px[i + 3] = c[3] == null ? 255 : c[3]; }
function rect(cv, x, y, w, h, c) { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) set(cv, x + i, y + j, typeof c === 'function' ? c(i, j) : c); }
function save(cv, f) { fs.mkdirSync(path.dirname(f), { recursive: true }); png.write(f, cv.W, cv.H, cv.px); console.log('wrote', f); }
function json(f, o) { fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, JSON.stringify(o, null, 2) + '\n'); console.log('wrote', f); }
let seed = 1;
function rnd(x, y, s = 0) { let h = (x * 374761393 + y * 668265263 + s * 2147483647 + seed * 1013904223) >>> 0; h = (h ^ (h >>> 13)) * 1274126177 >>> 0; return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }
function shade(c, f) { return [Math.max(0, Math.min(255, Math.round(c[0] * f))), Math.max(0, Math.min(255, Math.round(c[1] * f))), Math.max(0, Math.min(255, Math.round(c[2] * f))), c[3]]; }
function mix(a, b, t) { return [0, 1, 2].map(i => Math.round(a[i] + (b[i] - a[i]) * t)).concat([Math.round(a[3] + (b[3] - a[3]) * t)]); }
function tex(c, x, y, amt = 0.12, s = 0) { return shade(c, 1 - amt / 2 + rnd(x, y, s) * amt); }
function faces(u, v, w, h, d) {
	return { top: [u + d, v, w, d], bottom: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + d + w + d, v + d, w, h] };
}
// paint a skin box: fn(face, i, j, fw, fh) -> colour or null
function box(cv, u, v, w, h, d, fn) {
	const F = faces(u, v, w, h, d);
	for (const [name, [x, y, fw, fh]] of Object.entries(F)) for (let j = 0; j < fh; j++) for (let i = 0; i < fw; i++) { const c = fn(name, i, j, fw, fh); if (c) set(cv, x + i, y + j, c); }
}

// =================================================================== the ant (GeckoLib)
// Model space in pixels, head toward -Z (north), one block long at scale 1. Every face gets its own packed UV rect.
const BONES = [];
function bone(name, parent, pivot, rotation, cubes = []) { BONES.push({ name, parent, pivot, rotation, cubes }); return name; }
function cube(part, origin, size, extra = {}) { return Object.assign({ part, origin, size }, extra); }

bone('root', null, [0, 0, 0], [0, 0, 0]);
bone('body', 'root', [0, 4, 0], [0, 0, 0], [
	cube('thorax', [-1.5, 3.0, -2.6], [3, 2.6, 5.2]),
	cube('thorax_top', [-1.0, 5.6, -2.2], [2, 0.8, 2.6]), // the raised pronotum
]);
bone('head', 'body', [0, 4.8, -2.6], [-6, 0, 0], [
	cube('head', [-2.1, 3.0, -6.6], [4.2, 3.4, 4.0]),
	cube('eye', [1.9, 4.6, -5.8], [0.6, 1.2, 1.6]),
	cube('eye', [-2.5, 4.6, -5.8], [0.6, 1.2, 1.6]),
]);
bone('mandible_l', 'head', [1.0, 3.6, -6.6], [0, -12, 0], [cube('mandible', [0.3, 3.1, -8.8], [1.2, 0.8, 2.3])]);
bone('mandible_r', 'head', [-1.0, 3.6, -6.6], [0, 12, 0], [cube('mandible', [-1.5, 3.1, -8.8], [1.2, 0.8, 2.3])]);
bone('antenna_l', 'head', [1.1, 6.0, -6.0], [38, 0, -14], [cube('antenna', [0.85, 6.0, -6.25], [0.5, 3.4, 0.5])]);
bone('antenna_l_tip', 'antenna_l', [1.1, 9.3, -6.0], [-20, 0, 0], [cube('antenna_tip', [0.9, 9.1, -9.6], [0.42, 0.42, 3.6])]);
bone('antenna_r', 'head', [-1.1, 6.0, -6.0], [38, 0, 14], [cube('antenna', [-1.35, 6.0, -6.25], [0.5, 3.4, 0.5])]);
bone('antenna_r_tip', 'antenna_r', [-1.1, 9.3, -6.0], [-20, 0, 0], [cube('antenna_tip', [-1.32, 9.1, -9.6], [0.42, 0.42, 3.6])]);
bone('carry', 'head', [0, 6.2, -8.2], [0, 0, 0]);
bone('petiole', 'body', [0, 4.2, 2.6], [0, 0, 0], [cube('petiole', [-0.7, 3.5, 2.6], [1.4, 1.6, 1.5])]);
bone('gaster', 'petiole', [0, 4.6, 4.0], [-12, 0, 0], [
	cube('gaster', [-2.3, 2.6, 4.0], [4.6, 4.0, 6.4]),
	cube('gaster_tip', [-1.6, 3.0, 10.4], [3.2, 3.0, 1.2]),
]);
bone('stinger', 'gaster', [0, 3.9, 11.6], [0, 0, 0], [cube('stinger', [-0.25, 3.65, 11.6], [0.5, 0.5, 1.4])]);
bone('wings', 'body', [0, 5.7, -1.2], [0, 0, 0]);
bone('wing_l1', 'wings', [0.6, 5.8, -1.2], [0, -72, 2], [cube('wing', [0.6, 5.8, -2.8], [10.5, 0.1, 3.4])]);
bone('wing_r1', 'wings', [-0.6, 5.8, -1.2], [0, 72, -2], [cube('wing', [-11.1, 5.8, -2.8], [10.5, 0.1, 3.4])]);
bone('wing_l2', 'wings', [0.6, 5.7, 0.2], [0, -82, 1], [cube('wing', [0.6, 5.7, -0.9], [7.0, 0.1, 2.4])]);
bone('wing_r2', 'wings', [-0.6, 5.7, 0.2], [0, 82, -1], [cube('wing', [-7.6, 5.7, -0.9], [7.0, 0.1, 2.4])]);
// six legs: femur (raised), tibia (down), tarsus (to the ground). Left legs on +X; the right side mirrors them.
// v0.18.11 (user: "the ants legs are just pointing up"): GeckoLib mirrors X but keeps a bone's Z rotation, so a raise about Z is
// the negative of what it looks like here: ZS flips every leg Z rotation (rest pose and animations). Feet now meet y = 0.
const ZS = -1;
// front legs reach forward, back legs back (the old signs crossed them under the thorax)
const LEG_Z = { 1: -1.8, 2: 0.0, 3: 1.8 }, LEG_YAW = { 1: 34, 2: 4, 3: -30 };
for (const n of [1, 2, 3]) for (const side of ['l', 'r']) {
	const s = side === 'l' ? 1 : -1, z = LEG_Z[n];
	const x0 = 1.3 * s;
	bone(`leg_${side}${n}`, 'body', [x0, 3.4, z], [0, LEG_YAW[n] * s, ZS * 32 * s], [cube('femur', s > 0 ? [x0, 3.15, z - 0.28] : [x0 - 3.6, 3.15, z - 0.28], [3.6, 0.56, 0.56])]);
	const kx = x0 + 3.6 * s;
	bone(`knee_${side}${n}`, `leg_${side}${n}`, [kx, 3.4, z], [0, 0, ZS * -92 * s], [cube('tibia', s > 0 ? [kx, 3.18, z - 0.24] : [kx - 3.9, 3.18, z - 0.24], [3.9, 0.48, 0.48])]);
	const fx = kx + 3.9 * s;
	bone(`foot_${side}${n}`, `knee_${side}${n}`, [fx, 3.4, z], [0, 0, ZS * -18 * s], [cube('tarsus', s > 0 ? [fx, 3.2, z - 0.2] : [fx - 2.0, 3.2, z - 0.2], [2.0, 0.4, 0.4])]);
}

// pack every face into a 64x64 texture (shelf packing), remember where each landed for the painter
const TW = 64, TH = 64;
let shelfX = 0, shelfY = 0, shelfH = 0;
function alloc(w, h) {
	w = Math.max(1, Math.ceil(w - 1e-6)); h = Math.max(1, Math.ceil(h - 1e-6));
	if (shelfX + w > TW) { shelfX = 0; shelfY += shelfH; shelfH = 0; }
	const r = [shelfX, shelfY, w, h];
	shelfX += w; shelfH = Math.max(shelfH, h);
	if (shelfY + h > TH) throw new Error('ant texture full');
	return r;
}
const FACE_LIST = [];
for (const b of BONES) for (const c of b.cubes) {
	const [w, h, d] = c.size;
	c.uv = {};
	const dims = { north: [w, h], south: [w, h], east: [d, h], west: [d, h], up: [w, d], down: [w, d] };
	for (const f of Object.keys(dims)) {
		const [fw, fh] = dims[f];
		const r = alloc(fw, fh);
		c.uv[f] = { uv: [r[0], r[1]], uv_size: [r[2], r[3]] };
		FACE_LIST.push({ part: c.part, face: f, r, bone: b.name });
	}
}
json(A + 'geo/ant.geo.json', {
	format_version: '1.12.0',
	'minecraft:geometry': [{
		description: { identifier: 'geometry.ant', texture_width: TW, texture_height: TH, visible_bounds_width: 3, visible_bounds_height: 2, visible_bounds_offset: [0, 0.5, 0] },
		bones: BONES.map(b => {
			const o = { name: b.name, pivot: b.pivot.map(v => +v.toFixed(3)) };
			if (b.parent) o.parent = b.parent;
			if (b.rotation.some(v => v)) o.rotation = b.rotation;
			if (b.cubes.length) o.cubes = b.cubes.map(c => ({ origin: c.origin.map(v => +v.toFixed(3)), size: c.size, uv: c.uv }));
			return o;
		}),
	}],
});

// ---- the ants' colours: {base, dark, sheen, eye, leg}
const KINDS = {
	fire_ant: { head: 0xB8401E, thorax: 0xC4521F, gaster: 0x5A1C10, leg: 0xA8461F, eye: 0x140808, band: 0x3A0E08, sheen: 1.35 },
	crazy_ant: { head: 0x3E352E, thorax: 0x4A4038, gaster: 0x2A231F, leg: 0x5A4D42, eye: 0x080606, band: 0x1A1512, sheen: 1.5 },
	bullet_ant: { head: 0x5E2A14, thorax: 0x6B3018, gaster: 0x2E160C, leg: 0x6A361C, eye: 0x0A0505, band: 0x1C0C06, sheen: 1.4 },
	carpenter_ant: { head: 0x1C1C20, thorax: 0x222228, gaster: 0x18181C, leg: 0x2A2A30, eye: 0x050506, band: 0x0C0C0E, sheen: 1.9 },
};
for (const [id, K] of Object.entries(KINDS)) {
	seed = id.length * 7;
	const cv = canvas(TW, TH);
	const C = k => hex(K[k]);
	for (const f of FACE_LIST) {
		const [x0, y0, w, h] = f.r;
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const x = x0 + i, y = y0 + j;
			let c;
			const top = f.face === 'up', bottom = f.face === 'down';
			const lit = top ? K.sheen : bottom ? 0.6 : 1.0;
			switch (f.part) {
				case 'head': {
					c = tex(C('head'), x, y, 0.16);
					if (f.face === 'north' && j >= h - 1) c = shade(C('head'), 0.7); // the clypeus edge over the mandibles
					if (top && (i === Math.floor(w / 2))) c = shade(C('head'), 0.75); // the frontal groove
					c = shade(c, lit);
					if (top && j < 2 && i > 0 && i < w - 1) c = shade(c, 1.12);
					break;
				}
				case 'eye': c = (i + j) % 3 === 0 ? hex(0x5A5A64) : hex(K.eye); break; // a glint in the compound eye
				case 'mandible': c = shade(tex(C('head'), x, y, 0.1), 0.75 * lit); if (f.face === 'north') c = hex(0x1A0E08); break;
				case 'antenna': case 'antenna_tip': c = shade(tex(C('leg'), x, y, 0.1), 0.85 * lit); if (f.part === 'antenna_tip' && f.face === 'north') c = shade(C('leg'), 0.6); break;
				case 'thorax': case 'thorax_top': c = shade(tex(C('thorax'), x, y, 0.14), lit); if (top && i === 0) c = shade(c, 1.15); break;
				case 'petiole': c = shade(tex(C('thorax'), x, y, 0.1), 0.85 * lit); break;
				case 'gaster': case 'gaster_tip': {
					// glossy segments: dark bands across the abdomen, a sheen stripe down the top
					c = tex(C('gaster'), x, y, 0.12);
					const along = (f.face === 'east' || f.face === 'west' || top || bottom) ? (f.face === 'east' || f.face === 'west' ? i : j) : -1;
					if (along >= 0 && along % 2 === 1) c = mix(c, C('band'), 0.55);
					c = shade(c, lit);
					if (top && Math.abs(i - (w - 1) / 2) < 1.1) c = shade(c, 1.35);
					if (id === 'fire_ant' && f.part === 'gaster' && (f.face === 'east' || f.face === 'west') && j < 1) c = shade(c, 1.4);
					break;
				}
				case 'stinger': c = hex(id === 'bullet_ant' ? 0xD8C8A0 : 0x3A1A10); break;
				case 'femur': c = shade(tex(C('leg'), x, y, 0.12), lit); if (i === w - 1 && (f.face === 'north' || f.face === 'south' || top)) c = shade(c, 0.7); break;
				case 'tibia': c = shade(tex(C('leg'), x, y, 0.12), 0.9 * lit); break;
				case 'tarsus': c = shade(tex(C('leg'), x, y, 0.12), 0.7 * lit); break;
				case 'wing': {
					// smoky, see-through membrane with a few dark veins
					const vein = j === 0 || (i % 4 === 1 && j < h - 1) || (j === Math.floor(h / 2) && i < w - 2);
					c = vein ? hex(0x2A2A30, 210) : hex(0xC8D4DC, 92);
					if (i >= w - 2 && j < 2) c = hex(0x3A3A44, 200); // the stigma
					break;
				}
				default: c = hex(0xFF00FF);
			}
			set(cv, x, y, c);
		}
	}
	save(cv, A + `textures/entity/ant/${id}.png`);
}

// ---- the ant animations (degrees, added to the rest rotation)
function keys(n, len, fn) { const o = {}; for (let k = 0; k <= n; k++) { const t = len * k / n; o[t.toFixed(4).replace(/0+$/, '').replace(/\.$/, '.0')] = fn(k / n).map(v => +v.toFixed(2)); } return o; }
const SIDE = { l: 1, r: -1 };
const GROUP_A = new Set(['l1', 'r2', 'l3']);
function legTrack(leg, phaseOff, swing, lift, len, n = 8) {
	const s = SIDE[leg[0]];
	return {
		rotation: keys(n, len, p => {
			let q = (p + phaseOff) % 1;
			const stance = q < 0.5;
			const yaw = stance ? swing - 4 * swing * q : -swing + 4 * swing * (q - 0.5);
			const up = stance ? 0 : Math.sin(Math.PI * (q - 0.5) * 2) * lift;
			return [0, yaw * s, ZS * up * s];
		}),
	};
}
function walkAnim(len, swing, lift) {
	const bones = {};
	for (const leg of ['l1', 'l2', 'l3', 'r1', 'r2', 'r3']) {
		bones['leg_' + leg] = legTrack(leg, GROUP_A.has(leg) ? 0 : 0.5, swing, lift, len);
		bones['knee_' + leg] = { rotation: keys(8, len, p => { const q = (p + (GROUP_A.has(leg) ? 0 : 0.5)) % 1; return [0, 0, ZS * (q < 0.5 ? 0 : -Math.sin(Math.PI * (q - 0.5) * 2) * 14) * SIDE[leg[0]]]; }) };
	}
	bones.body = { position: keys(8, len, p => [0, Math.abs(Math.sin(p * Math.PI * 2)) * 0.15, 0]), rotation: keys(8, len, p => [0, Math.sin(p * Math.PI * 2) * 3, 0]) };
	bones.gaster = { rotation: keys(8, len, p => [Math.sin(p * Math.PI * 4) * 2, Math.sin(p * Math.PI * 2) * -4, 0]) };
	bones.antenna_l = { rotation: keys(8, len, p => [Math.sin(p * Math.PI * 2) * 8, 0, 0]) };
	bones.antenna_r = { rotation: keys(8, len, p => [Math.sin(p * Math.PI * 2 + 1.5) * 8, 0, 0]) };
	return bones;
}
const ANIMS = {
	'animation.ant.idle': { loop: true, animation_length: 2.0, bones: {
		antenna_l: { rotation: { '0.0': [0, 0, 0], '0.4': [-12, 6, 0], '0.6': [6, -4, 0], '1.0': [0, 0, 0], '1.5': [10, 0, 4], '2.0': [0, 0, 0] } },
		antenna_r: { rotation: { '0.0': [0, 0, 0], '0.5': [8, -4, 0], '0.9': [-14, 2, 0], '1.3': [0, 0, 0], '1.7': [6, 0, -4], '2.0': [0, 0, 0] } },
		antenna_l_tip: { rotation: { '0.0': [0, 0, 0], '0.4': [10, 0, 0], '1.0': [0, 0, 0], '1.5': [-8, 0, 0], '2.0': [0, 0, 0] } },
		antenna_r_tip: { rotation: { '0.0': [0, 0, 0], '0.6': [-10, 0, 0], '1.2': [0, 0, 0], '1.8': [8, 0, 0], '2.0': [0, 0, 0] } },
		mandible_l: { rotation: { '0.0': [0, 0, 0], '1.0': [0, -10, 0], '1.2': [0, 0, 0], '2.0': [0, 0, 0] } },
		mandible_r: { rotation: { '0.0': [0, 0, 0], '1.0': [0, 10, 0], '1.2': [0, 0, 0], '2.0': [0, 0, 0] } },
		gaster: { rotation: { '0.0': [0, 0, 0], '1.0': [4, 0, 0], '2.0': [0, 0, 0] } },
		body: { position: { '0.0': [0, 0, 0], '1.0': [0, 0.08, 0], '2.0': [0, 0, 0] } },
	} },
	'animation.ant.walk': { loop: true, animation_length: 0.5, bones: walkAnim(0.5, 18, 16) },
	'animation.ant.carry': { loop: true, animation_length: 1.0, bones: {
		head: { rotation: { '0.0': [-16, 0, 0], '1.0': [-16, 0, 0] } },
		mandible_l: { rotation: { '0.0': [0, 16, 0], '1.0': [0, 16, 0] } },
		mandible_r: { rotation: { '0.0': [0, -16, 0], '1.0': [0, -16, 0] } },
		antenna_l: { rotation: { '0.0': [14, 0, -6], '0.5': [8, 0, -6], '1.0': [14, 0, -6] } },
		antenna_r: { rotation: { '0.0': [14, 0, 6], '0.5': [20, 0, 6], '1.0': [14, 0, 6] } },
	} },
	// v0.18.11: the bite (played once when an ant lands a hit): rear back, lunge, mandibles snap shut
	'animation.ant.bite': { loop: false, animation_length: 0.4, bones: {
		head: { rotation: { '0.0': [0, 0, 0], '0.1': [-14, 0, 0], '0.2': [18, 0, 0], '0.4': [0, 0, 0] }, position: { '0.0': [0, 0, 0], '0.1': [0, 0.3, 0.5], '0.2': [0, -0.3, -1.2], '0.4': [0, 0, 0] } },
		mandible_l: { rotation: { '0.0': [0, 0, 0], '0.1': [0, -34, 0], '0.2': [0, 22, 0], '0.4': [0, 0, 0] } },
		mandible_r: { rotation: { '0.0': [0, 0, 0], '0.1': [0, 34, 0], '0.2': [0, -22, 0], '0.4': [0, 0, 0] } },
		body: { position: { '0.0': [0, 0, 0], '0.1': [0, 0, 0.4], '0.2': [0, 0, -0.8], '0.4': [0, 0, 0] } },
		gaster: { rotation: { '0.0': [0, 0, 0], '0.1': [8, 0, 0], '0.2': [-10, 0, 0], '0.4': [0, 0, 0] } },
	} },
	'animation.ant.fly': { loop: true, animation_length: 0.2, bones: (() => {
		const b = {};
		const flap = (sgn, amp, off) => ({ rotation: keys(4, 0.2, p => [0, 56 * sgn, Math.sin(p * Math.PI * 2 + off) * amp * sgn]) });
		b.wing_l1 = flap(1, 38, 0); b.wing_r1 = flap(-1, 38, 0); b.wing_l2 = flap(1, 30, 0.6); b.wing_r2 = flap(-1, 30, 0.6);
		for (const leg of ['l1', 'l2', 'l3', 'r1', 'r2', 'r3']) { const s = SIDE[leg[0]]; b['leg_' + leg] = { rotation: { '0.0': [0, 0, ZS * -18 * s], '0.2': [0, 0, ZS * -18 * s] } }; b['knee_' + leg] = { rotation: { '0.0': [0, 0, ZS * 30 * s], '0.2': [0, 0, ZS * 30 * s] } }; }
		b.gaster = { rotation: { '0.0': [-8, 0, 0], '0.1': [-6, 0, 0], '0.2': [-8, 0, 0] } };
		b.body = { position: { '0.0': [0, 0, 0], '0.1': [0, 0.15, 0], '0.2': [0, 0, 0] } };
		return b;
	})() },
};
json(A + 'animations/ant.animation.json', { format_version: '1.8.0', animations: ANIMS });

// =================================================================== the suits (64x64 player skins, wide and slim arms)
const SUITS = {
	hank: {
		helm: 0x9AA0A8, helmD: 0x60666E, helmL: 0xD2D8DE, lens: 0xD8202C, lensL: 0xFF8A8A, lensD: 0x7A0A12, grille: 0x2A2C30,
		red: 0xA81E22, redD: 0x6E1216, redL: 0xD03A36, black: 0x1E1E22, blackL: 0x3A3A40, metal: 0xB8BEC6, metalD: 0x707680,
	},
	scott: {
		helm: 0xA8AEB6, helmD: 0x585E66, helmL: 0xE6ECF2, lens: 0xE8202E, lensL: 0xFFA0A0, lensD: 0x80080E, grille: 0x1A1C20,
		red: 0x8C1418, redD: 0x560A0E, redL: 0xC02A2A, black: 0x1A1A1E, blackL: 0x34343A, metal: 0xC4CAD2, metalD: 0x6C727C,
	},
};
function paintSuit(key, slimArms) {
	const S = Object.fromEntries(Object.entries(SUITS[key]).map(([k, v]) => [k, hex(v)]));
	const scott = key === 'scott';
	seed = scott ? 41 : 17;
	const cv = canvas(64, 64);
	const aw = slimArms ? 3 : 4;
	const metal = (c, x, y) => tex(c, x, y, 0.1, 3);
	const cloth = (c, x, y) => tex(c, x, y, 0.14, 5);

	// ---- the helmet: head layer (the shell) and hat layer (the raised parts)
	const helmet = (layer) => (face, i, j, w, h) => {
		const x = i, y = j;
		if (layer === 'hat') {
			// raised parts only: the lenses' rims, antennae nubs (Hank), the mouth grille, the crest
			if (face === 'front') {
				const lensY = scott ? [2, 4] : [2, 4];
				for (const cx of [1.5, 5.5]) {
					const dx = i - cx, dy = j - 3;
					const r = Math.sqrt(dx * dx + dy * dy);
					if (!scott && r <= 1.9) return r > 1.35 ? metal(S.metalD, i, j) : (dx < -0.4 && dy < -0.4 ? S.lensL : (r > 1.0 ? S.lensD : S.lens));
					if (scott && j >= lensY[0] && j <= lensY[1] + 0.5 && Math.abs(dx) <= (j === 4 ? 1.0 : 1.5)) return (dx < 0 && j === 2) ? S.lensL : (j === 4 ? S.lensD : S.lens);
				}
				if (j >= 5 && i >= 2 && i <= 5) return (i + j) % 2 === 0 ? S.grille : metal(S.metalD, i, j); // the mouth grille
				if (scott && j === 1 && i >= 1 && i <= 6) return metal(S.helmD, i, j); // the brow ridge
				return null;
			}
			if (face === 'top') {
				if (!scott && (i === 1 || i === 6) && j >= 3 && j <= 4) return metal(S.metal, i, j); // the antennae bases
				if (scott && i >= 3 && i <= 4) return metal(S.helmL, i, j); // the centre crest
				return null;
			}
			if (face === 'right' || face === 'left') {
				if (j >= 2 && j <= 5 && i >= 3 && i <= 5) return (j === 2 || j === 5 || i === 3 || i === 5) ? metal(S.metalD, i, j) : (scott ? S.lens : metal(S.helm, i, j)); // the ear pods
				if (!scott && j <= 1 && i >= 2 && i <= 3) return metal(S.metal, i, j); // the antennae, swept back
				return null;
			}
			if (face === 'back' && scott && j >= 4 && i >= 2 && i <= 5) return metal(S.helmD, i, j);
			return null;
		}
		// the shell: metallic, lit from the top, dark seams
		let c = metal(S.helm, x, y);
		if (face === 'top') c = metal(S.helmL, x, y);
		if (face === 'bottom') c = metal(S.helmD, x, y);
		if (face === 'front') {
			if (j <= 1) c = metal(S.helmL, x, y);
			if (j >= 5) c = metal(scott ? S.black : S.helmD, x, y);
			for (const cx of [1.5, 5.5]) { const dx = i - cx, dy = j - 3; if (Math.sqrt(dx * dx + dy * dy) <= 1.4) c = S.lens; }
		}
		if (face === 'right' || face === 'left') { if (j === h - 1) c = metal(S.helmD, x, y); if (i === 1 && j < 6) c = shade(c, 0.86); }
		if (face === 'back' && j === h - 1) c = metal(S.helmD, x, y);
		return c;
	};
	box(cv, 0, 0, 8, 8, 8, helmet('head'));
	box(cv, 32, 0, 8, 8, 8, helmet('hat'));

	// ---- the body
	box(cv, 16, 16, 8, 12, 4, (face, i, j, w, h) => {
		let c = cloth(S.red, 16 + i, 16 + j);
		if (face === 'top' || face === 'bottom') return cloth(S.redD, i, j);
		if (face === 'front') {
			if (j >= 8 && j <= 9) return metal(S.black, i, j); // the belt
			if (j > 9) c = cloth(scott ? S.black : S.redD, i, j);
			if (scott) {
				if (j < 8 && (i === 0 || i === 7)) c = cloth(S.black, i, j); // black side panels
				if (j < 8 && (i === 3 || i === 4) && j > 0) c = cloth(S.redD, i, j); // the centre seam
				if (j === 0) c = cloth(S.blackL, i, j); // the collar
			} else {
				if (j === 0) c = cloth(S.black, i, j);
			}
			return c;
		}
		if (face === 'back') {
			if (j >= 8 && j <= 9) return metal(S.black, i, j);
			if (j > 9) return cloth(scott ? S.black : S.redD, i, j);
			if (j <= 6 && j >= 1 && i >= 2 && i <= 5) return scott ? metal(S.metalD, i, j) : cloth(S.redD, i, j); // the back pack plate
			return c;
		}
		if (j >= 8 && j <= 9) return metal(S.black, i, j);
		return cloth(j > 9 ? (scott ? S.black : S.redD) : (scott ? S.black : S.red), i, j);
	});
	// body overlay: the straps (Hank), the armour panels and piping (Scott), the belt regulator
	box(cv, 16, 32, 8, 12, 4, (face, i, j, w, h) => {
		if (face === 'front') {
			if (j >= 8 && j <= 9 && i >= 3 && i <= 4) return j === 8 ? metal(S.metal, i, j) : S.lens; // the regulator buckle
			if (j === 8 || j === 9) return (i === 0 || i === 7) ? metal(S.metalD, i, j) : null;
			if (!scott) {
				// two black straps from the shoulders to the belt, crossing at the sternum
				const a = Math.round(j * 0.55), b = 7 - Math.round(j * 0.55);
				if (j < 8 && (i === 1 + a || i === b - 1)) return cloth(S.black, i, j);
				return null;
			}
			if (j >= 1 && j <= 7 && (i === 1 || i === 6)) return metal(S.metalD, i, j); // the silver piping
			if (j >= 2 && j <= 5 && i >= 2 && i <= 5 && (j === 2 || j === 5)) return cloth(S.redL, i, j);
			return null;
		}
		if (face === 'back') {
			if (!scott && j < 8 && (i === 1 + Math.round(j * 0.55) || i === 6 - Math.round(j * 0.55))) return cloth(S.black, i, j);
			if (scott && j >= 1 && j <= 6 && i >= 2 && i <= 5 && (i === 2 || i === 5 || j === 1 || j === 6)) return metal(S.metal, i, j);
			if (j === 8 || j === 9) return (i === 0 || i === 7) ? metal(S.metalD, i, j) : null;
			return null;
		}
		if ((face === 'right' || face === 'left') && (j === 8 || j === 9)) return metal(S.black, i, j);
		return null;
	});

	// ---- the arms: red sleeves, black gloves (Scott: black forearm armour with silver buttons)
	const arm = (outer) => (face, i, j, w, h) => {
		if (outer) {
			if (scott && face === 'right' && j >= 7 && j <= 8 && i >= 1 && i <= 2) return metal(S.metal, i, j); // the gauntlet buttons
			if (scott && j === 0 && face !== 'bottom') return metal(S.blackL, i, j); // the shoulder armour
			if (scott && j >= 1 && j <= 2 && face !== 'top' && face !== 'bottom') return metal(S.blackL, i, j);
			if (!scott && j === 7 && face !== 'top' && face !== 'bottom') return metal(S.black, i, j); // the glove cuff
			return null;
		}
		if (face === 'top') return cloth(scott ? S.black : S.red, i, j);
		if (face === 'bottom') return cloth(S.black, i, j);
		if (j >= (scott ? 6 : 8)) return cloth(j >= 10 ? S.black : (scott ? S.blackL : S.black), i, j);
		let c = cloth(S.red, i, j);
		if (scott && face === 'front' && i === 0) c = cloth(S.redD, i, j);
		return c;
	};
	box(cv, 40, 16, aw, 12, 4, arm(false));
	box(cv, 32, 48, aw, 12, 4, arm(false));
	box(cv, 40, 32, aw, 12, 4, arm(true));
	box(cv, 48, 48, aw, 12, 4, arm(true));

	// ---- the legs: red (Hank) / black armour with a red stripe (Scott), black boots
	const leg = (outer, left) => (face, i, j, w, h) => {
		if (outer) {
			if (scott && face === (left ? 'left' : 'right') && j >= 1 && j <= 7 && i >= 1 && i <= 2) return cloth(S.red, i, j); // the side stripe
			if (scott && face === 'front' && (j === 4 || j === 5) && i >= 1 && i <= 2) return metal(S.metalD, i, j); // the knee guard
			if (j === 8 && face !== 'top' && face !== 'bottom') return metal(scott ? S.metalD : S.black, i, j); // the boot cuff
			return null;
		}
		if (face === 'top') return cloth(scott ? S.black : S.red, i, j);
		if (face === 'bottom') return metal(S.black, i, j);
		if (j >= 9) return cloth(j === 11 ? S.blackL : S.black, i, j);
		return cloth(scott ? (j < 1 ? S.black : S.blackL) : (j < 1 ? S.redD : S.red), i, j);
	};
	box(cv, 0, 16, 4, 12, 4, leg(false, false));
	box(cv, 16, 48, 4, 12, 4, leg(false, true));
	box(cv, 0, 32, 4, 12, 4, leg(true, false));
	box(cv, 0, 48, 4, 12, 4, leg(true, true));
	return cv;
}
for (const key of ['hank', 'scott']) {
	// v0.18.11: the suit skins are now the user's PlanetMinecraft skins (scratchpad/antman_pmc_skins_v01811.js); paintSuit is kept for the armour layer
	// the worn armour's own layer (shown only off a player, e.g. on an armour stand): the skin's top half is the armour layout
	const full = paintSuit(key, false), half = canvas(64, 32);
	full.px.copy(half.px, 0, 0, 64 * 32 * 4);
	save(half, A + `textures/models/armor/${key === 'hank' ? 'hank_pym_ant_man' : 'scott_lang_ant_man'}_layer_1.png`);
}

// =================================================================== blocks
function blockTex(id, fn, W = 16, H = 16) { const cv = canvas(W, H); for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) set(cv, x, y, fn(x, y)); save(cv, A + `textures/block/${id}.png`); return cv; }
// the mushrooms: stem on the left (x 0-3), cap side (y 0-5, x 4-15), cap top (y 6-15, x 4-15), gills under (x 0-3, y 8-15)
for (const [id, capC, spotC, gillC] of [['red_shrink_mushroom', 0xD0202C, 0xFFD0D4, 0x8A2A30], ['blue_grow_mushroom', 0x2050D8, 0xC8E4FF, 0x2A3A8A]]) {
	seed = id.length;
	const cap = hex(capC), spot = hex(spotC), gill = hex(gillC), stem = hex(0xE8E0D0);
	blockTex(id, (x, y) => {
		if (x < 4 && y < 8) return tex(x === 0 || x === 3 ? shade(stem, 0.85) : stem, x, y, 0.1);
		if (x < 4) return tex((x + y) % 2 ? gill : shade(gill, 0.8), x, y, 0.1);
		const s = rnd(x, y, 9) > 0.8 && ((x + y) % 3 === 0);
		if (y < 6) return s && y > 0 ? spot : tex(y === 5 ? shade(cap, 0.7) : cap, x, y, 0.12);
		return s ? spot : tex(shade(cap, 1.08), x, y, 0.12);
	});
	// the item icon: a little mushroom
	const ic = canvas(16, 16);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const dx = x - 7.5;
		if (y >= 3 && y <= 8 && Math.abs(dx) <= 6.5 - Math.max(0, 5 - y) * 0.9) {
			const s = ((x * 7 + y * 3) % 5 === 0) && y < 8;
			set(ic, x, y, s ? spot : shade(cap, y === 8 ? 0.65 : 1 - (Math.abs(dx) / 14)));
		} else if (y > 8 && y <= 14 && Math.abs(dx) <= 1.5) set(ic, x, y, shade(stem, Math.abs(dx) > 1 ? 0.8 : 1));
	}
	save(ic, A + `textures/item/${id}.png`);
	json(A + `models/block/${id}.json`, {
		parent: 'minecraft:block/block', ambientocclusion: false,
		textures: { particle: `projecthero:block/${id}`, t: `projecthero:block/${id}` },
		elements: [
			{ from: [7, 0, 7], to: [9, 6, 9], shade: false, faces: Object.fromEntries(['north', 'south', 'east', 'west'].map(f => [f, { uv: [0, 0, 2, 6], texture: '#t' }])) },
			{ from: [4, 6, 4], to: [12, 9, 12], faces: {
				north: { uv: [4, 0, 12, 3], texture: '#t' }, south: { uv: [4, 0, 12, 3], texture: '#t' }, east: { uv: [4, 0, 12, 3], texture: '#t' }, west: { uv: [4, 0, 12, 3], texture: '#t' },
				up: { uv: [4, 6, 12, 14], texture: '#t' }, down: { uv: [0, 8, 4, 12], texture: '#t' } } },
			{ from: [5, 9, 5], to: [11, 10, 11], faces: { up: { uv: [6, 8, 12, 14], texture: '#t' }, north: { uv: [4, 1, 10, 2], texture: '#t' }, south: { uv: [4, 1, 10, 2], texture: '#t' }, east: { uv: [4, 1, 10, 2], texture: '#t' }, west: { uv: [4, 1, 10, 2], texture: '#t' } } },
		],
	});
	json(A + `blockstates/${id}.json`, { variants: { '': { model: `projecthero:block/${id}` } } });
	json(A + `models/item/${id}.json`, { parent: 'minecraft:item/generated', textures: { layer0: `projecthero:item/${id}` } });
}
// the anthill: packed earth with crumbs and a dark entrance on top
seed = 77;
const SOIL = hex(0x6E4E32), SOIL_D = hex(0x4A321E), SOIL_L = hex(0x8E6A46);
blockTex('anthill_side', (x, y) => { const r = rnd(x, y, 1); return r > 0.85 ? SOIL_L : r < 0.18 ? SOIL_D : tex(SOIL, x, y, 0.2); });
blockTex('anthill_top', (x, y) => {
	const d = Math.hypot(x - 7.5, y - 7.5);
	if (d < 1.6) return hex(0x140C06);
	if (d < 2.6) return shade(SOIL_D, 0.8);
	const r = rnd(x, y, 2); return r > 0.85 ? SOIL_L : r < 0.2 ? SOIL_D : tex(SOIL, x, y, 0.2);
});
const sideFaces = (u) => Object.fromEntries(['north', 'south', 'east', 'west'].map(f => [f, { uv: u, texture: '#side' }]));
json(A + 'models/block/anthill.json', {
	parent: 'minecraft:block/block',
	textures: { particle: 'projecthero:block/anthill_side', side: 'projecthero:block/anthill_side', top: 'projecthero:block/anthill_top' },
	elements: [
		{ from: [1, 0, 1], to: [15, 4, 15], faces: Object.assign(sideFaces([1, 12, 15, 16]), { up: { uv: [1, 1, 15, 15], texture: '#side' }, down: { uv: [1, 1, 15, 15], texture: '#side', cullface: 'down' } }) },
		{ from: [3, 4, 3], to: [13, 8, 13], faces: Object.assign(sideFaces([3, 8, 13, 12]), { up: { uv: [3, 3, 13, 13], texture: '#side' } }) },
		{ from: [5, 8, 5], to: [11, 11, 11], faces: Object.assign(sideFaces([5, 5, 11, 8]), { up: { uv: [5, 5, 11, 11], texture: '#top' } }) },
	],
});
json(A + 'blockstates/anthill.json', { variants: { '': { model: 'projecthero:block/anthill' } } });
json(A + 'models/item/anthill.json', { parent: 'projecthero:block/anthill' });
// the Pym Workbench: a steel lab table with a gridded top, a red and a blue vial in a rack and a magnifier lamp
seed = 5;
blockTex('pym_workbench_top', (x, y) => {
	if (x === 0 || y === 0 || x === 15 || y === 15) return hex(0x3A3E44);
	if (x % 4 === 0 || y % 4 === 0) return hex(0x5A6068);
	return tex(hex(0x8A9098), x, y, 0.08);
});
blockTex('pym_workbench_side', (x, y) => {
	if (y < 3) return y === 0 ? hex(0x9AA0A8) : tex(hex(0x6A7078), x, y, 0.08);
	if (x < 2 || x > 13) return tex(hex(0x2E3236), x, y, 0.1);
	if (y === 6 && x > 3 && x < 12) return hex(0xC8202A); // a red Pym stripe
	return y > 11 ? hex(0x00000000) : tex(hex(0x40444A), x, y, 0.08);
});
blockTex('pym_workbench_parts', (x, y) => {
	if (x < 4) return y < 8 ? tex(hex(0xE02030), x, y, 0.15) : tex(hex(0x2060E8), x, y, 0.15); // the vials
	if (x < 8) return tex(hex(0xC8CED6), x, y, 0.1); // glass / chrome
	if (x < 12) return tex(hex(0x22262A), x, y, 0.1); // dark metal
	return tex(hex(0xFFE8A0), x, y, 0.05); // the lamp
});
const allFaces = (tx, uv) => Object.fromEntries(['north', 'south', 'east', 'west', 'up', 'down'].map(f => [f, { uv, texture: tx }]));
json(A + 'models/block/pym_workbench.json', {
	parent: 'minecraft:block/block',
	textures: { particle: 'projecthero:block/pym_workbench_top', top: 'projecthero:block/pym_workbench_top', side: 'projecthero:block/pym_workbench_side', parts: 'projecthero:block/pym_workbench_parts' },
	elements: [
		{ from: [0, 12, 0], to: [16, 15, 16], faces: Object.assign(Object.fromEntries(['north', 'south', 'east', 'west'].map(f => [f, { uv: [0, 0, 16, 3], texture: '#side' }])), { up: { uv: [0, 0, 16, 16], texture: '#top' }, down: { uv: [0, 0, 16, 16], texture: '#top' } }) },
		...[[1, 1], [13, 1], [1, 13], [13, 13]].map(([x, z]) => ({ from: [x, 0, z], to: [x + 2, 12, z + 2], faces: allFaces('#parts', [8, 0, 10, 12]) })),
		{ from: [2, 5, 2], to: [14, 6, 14], faces: allFaces('#parts', [8, 0, 12, 4]) }, // the lower shelf
		{ from: [2, 15, 10], to: [6, 16, 13], faces: allFaces('#parts', [8, 0, 12, 3]) }, // the vial rack
		{ from: [2.5, 16, 11], to: [3.5, 19, 12], faces: allFaces('#parts', [0, 0, 1, 3]) }, // the red vial
		{ from: [4.5, 16, 11], to: [5.5, 19, 12], faces: allFaces('#parts', [0, 9, 1, 12]) }, // the blue vial
		{ from: [11, 15, 3], to: [13, 16, 5], faces: allFaces('#parts', [8, 0, 10, 2]) }, // the lamp foot
		{ from: [11.5, 16, 3.5], to: [12.5, 22, 4.5], faces: allFaces('#parts', [4, 0, 5, 6]) }, // the lamp arm
		{ from: [8, 21, 3], to: [12.5, 22, 7], faces: allFaces('#parts', [12, 0, 16, 4]) }, // the lamp / magnifier
		{ from: [7, 15, 8], to: [10, 15.5, 12], faces: allFaces('#parts', [4, 4, 7, 8]) }, // a schematic sheet
	],
});
json(A + 'blockstates/pym_workbench.json', { variants: Object.fromEntries([['north', 0], ['east', 90], ['south', 180], ['west', 270]].map(([f, y]) => [`facing=${f}`, y ? { model: 'projecthero:block/pym_workbench', y } : { model: 'projecthero:block/pym_workbench' }])) });
json(A + 'models/item/pym_workbench.json', { parent: 'projecthero:block/pym_workbench' });

// =================================================================== items
function itemTex(id, fn) { const cv = canvas(16, 16); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) set(cv, x, y, fn(x, y)); save(cv, A + `textures/item/${id}.png`); }
// the Pym Particle vials: a stoppered glass vial with a glowing liquid
for (const [id, liq, liqL] of [['red_pym_particles', 0xE01828, 0xFF8A90], ['blue_pym_particles', 0x1C5CF0, 0x9AC4FF]]) {
	itemTex(id, (x, y) => {
		const L = hex(liq), LL = hex(liqL), glass = hex(0xD8E8F0, 150), rim = hex(0x8A98A4), cork = hex(0x2A2C30);
		if (y <= 2 && x >= 6 && x <= 9) return y === 0 ? shade(cork, 1.3) : cork;
		if (y === 3 && x >= 5 && x <= 10) return rim;
		if (y >= 4 && y <= 14 && x >= 5 && x <= 10) {
			if (x === 5 || x === 10 || y === 14) return glass;
			if (y <= 5) return hex(0xE8F4FA, 110);
			if (x === 6 && y < 12) return LL;
			return ((x + y) % 4 === 0) ? LL : shade(L, 1 - (y - 6) * 0.03);
		}
		return null;
	});
	json(A + `models/item/${id}.json`, { parent: 'minecraft:item/generated', textures: { layer0: `projecthero:item/${id}` } });
}
// the suit icons: the helmet
for (const [id, key] of [['hank_pym_ant_man_suit', 'hank'], ['scott_lang_ant_man_suit', 'scott']]) {
	const S = Object.fromEntries(Object.entries(SUITS[key]).map(([k, v]) => [k, hex(v)]));
	itemTex(id, (x, y) => {
		const dx = x - 7.5, dy = y - 7.5;
		const inHelm = (dx * dx) / 42 + (dy * dy) / 46 <= 1 && y >= 1;
		if (key === 'hank' && (x === 3 || x === 12) && y <= 3 && y >= 0) return S.metal; // the antennae
		if (!inHelm) return y >= 13 && y <= 15 && x >= 3 && x <= 12 ? (y === 13 ? S.black : S.red) : null; // the collar
		for (const cx of [5, 10]) { const ex = x - cx, ey = y - 7; const r = Math.hypot(ex, ey); if (r <= 2.2) return r > 1.6 ? S.lensD : (ex < 0 && ey < 0 ? S.lensL : S.lens); }
		if (y >= 10 && x >= 5 && x <= 10) return (x + y) % 2 ? S.grille : S.helmD;
		const lit = 1.15 - (y / 16) * 0.5 - (dx > 0 ? 0.1 : 0);
		return shade(dy < -4 ? S.helmL : S.helm, lit);
	});
	json(A + `models/item/${id}.json`, { parent: 'minecraft:item/generated', textures: { layer0: `projecthero:item/${id}` } });
}
for (const k of Object.keys(KINDS)) json(A + `models/item/${k}_spawn_egg.json`, { parent: 'minecraft:item/template_spawn_egg' });

// =================================================================== data: loot, recipes, worldgen
for (const id of ['red_shrink_mushroom', 'blue_grow_mushroom', 'anthill', 'pym_workbench']) {
	json(D + `loot_table/blocks/${id}.json`, { type: 'minecraft:block', pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: `projecthero:${id}` }], conditions: [{ condition: 'minecraft:survives_explosion' }] }] });
}
const COND = [{ condition: 'projecthero:preview_enabled' }];
json(D + 'recipe/red_pym_particles.json', { 'fabric:load_conditions': COND, type: 'minecraft:crafting_shapeless', category: 'misc',
	ingredients: [{ item: 'projecthero:red_shrink_mushroom' }, { item: 'projecthero:red_shrink_mushroom' }, { item: 'projecthero:red_shrink_mushroom' }, { item: 'minecraft:glass_bottle' }, { item: 'minecraft:redstone' }],
	result: { id: 'projecthero:red_pym_particles', count: 2 } });
json(D + 'recipe/blue_pym_particles.json', { 'fabric:load_conditions': COND, type: 'minecraft:crafting_shapeless', category: 'misc',
	ingredients: [{ item: 'projecthero:blue_grow_mushroom' }, { item: 'projecthero:blue_grow_mushroom' }, { item: 'projecthero:blue_grow_mushroom' }, { item: 'minecraft:glass_bottle' }, { item: 'minecraft:lapis_lazuli' }],
	result: { id: 'projecthero:blue_pym_particles', count: 2 } });
json(D + 'recipe/pym_workbench.json', { 'fabric:load_conditions': COND, type: 'minecraft:crafting_shaped', category: 'misc',
	pattern: ['GRG', 'ICI', 'IBI'], key: { G: { item: 'minecraft:glass_pane' }, R: { item: 'projecthero:red_pym_particles' }, B: { item: 'projecthero:blue_pym_particles' }, I: { item: 'minecraft:iron_ingot' }, C: { item: 'minecraft:crafting_table' } },
	result: { id: 'projecthero:pym_workbench', count: 1 } });
json(D + 'worldgen/configured_feature/anthill.json', { type: 'projecthero:anthill', config: {} });
json(D + 'worldgen/placed_feature/anthill.json', { feature: 'projecthero:anthill', placement: [
	{ type: 'minecraft:rarity_filter', chance: 24 },
	{ type: 'minecraft:in_square' },
	{ type: 'minecraft:heightmap', heightmap: 'WORLD_SURFACE_WG' },
	{ type: 'minecraft:block_predicate_filter', predicate: { type: 'minecraft:all_of', predicates: [
		{ type: 'minecraft:matching_blocks', blocks: 'minecraft:air' },
		{ type: 'minecraft:matching_blocks', offset: [0, -1, 0], blocks: ['minecraft:grass_block', 'minecraft:dirt', 'minecraft:podzol', 'minecraft:coarse_dirt'] },
	] } },
	{ type: 'minecraft:biome' },
] });
console.log('done');
