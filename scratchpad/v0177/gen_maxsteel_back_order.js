// v0.17.7: rewrites the order maps (textures/armor/max_steel_order/*.png) of all 8 Max Steel forms so the suit forms from the
// middle of the back outward, head last. Textures and geo untouched. node scratchpad/v0177/gen_maxsteel_back_order.js
// v0.14.2 Max Steel suit rebuild from the user's own model ("Max - Converted.bbmodel").
//
// The user's model is a plain vanilla player rig (head/body/arms/legs, base + inflated shell cube each) with their
// own 64x64 skin. Every form is built on top of it:
//   * all six suit textures become 128x128 -- the user's skin sits 1:1 in the top-left quadrant (the geo keeps the
//     same UVs and just declares 128x128), the other three quadrants hold each form's extra armour pieces. Same size
//     for every form => the client can composite any two of them pixel by pixel for the mode-swap animation.
//   * base    = the user's skin, untouched pixels.
//   * strength / speed / flight = the user's rig + extra armour pieces, glow lines recoloured to the mode colour.
//   * stealth / cannon = the user's rig, recoloured (the arm cannon is a separate overlay model, see below).
//   * one "order map" per form (textures/armor/max_steel_order/<set>.png): R = when that pixel materialises
//     (0 first .. 255 last), measured as distance from the chest core over the body, shell layer and extra plates
//     lagging behind, plus jitter. The client reveal/swap reads it.
//   * the arm cannon overlay texture + order map (textures/entity/max_steel_arm_cannon*.png), mirrored by
//     client/maxsteel/MaxSteelArmCannonModel.
//
// node scratchpad/gen_maxsteel_v0142.js
const fs = require('fs');
const path = require('path');
const lib = require('../pnglib.js');
const png = { read: (f) => { const r = lib.read(f); return { w: r.W, h: r.H, data: r.px }; }, write: (f, i) => lib.write(f, i.w, i.h, i.data) };

const ROOT = path.join(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'projecthero');
const SKIN = path.join(__dirname, '..', 'max_steel_user_skin_v0142.png');
const BASE_GEO = path.join(ROOT, 'geo', 'max_steel.geo.json');

const TW = 128, TH = 128;

// ---------------------------------------------------------------- colour helpers
const rgb = (hex) => [(hex >> 16) & 255, (hex >> 8) & 255, hex & 255];
const clamp = (v) => Math.max(0, Math.min(255, Math.round(v)));
const mix = (a, b, t) => [0, 1, 2].map((i) => a[i] + (b[i] - a[i]) * t);
function rng(seed) { let s = seed >>> 0; return () => { s = (s * 1664525 + 1013904223) >>> 0; return s / 4294967296; }; }

// glow palettes per mode: [bright, main, dim]
const MODE = {
	base: { glow: [0x7ffff9, 0x2ef0e9, 0x1a8f93], accent: null, plate: 0x4a4d53 },
	// user: "don't change the colours for the modes, it should all still be blue" -- every form keeps the suit's
	// own cyan / violet; the forms differ only in their extra armour.
	strength: { glow: [0x7ffff9, 0x2ef0e9, 0x1a8f93], accent: null, plate: 0x4a4d53 },
	speed: { glow: [0x7ffff9, 0x2ef0e9, 0x1a8f93], accent: null, plate: 0x4a4d53 },
	flight: { glow: [0x7ffff9, 0x2ef0e9, 0x1a8f93], accent: null, plate: 0x4a4d53 },
	stealth: { glow: [0x7ffff9, 0x2ef0e9, 0x1a8f93], accent: null, plate: 0x4a4d53 },
	spike: { glow: [0x7ffff9, 0x2ef0e9, 0x1a8f93], accent: null, plate: 0x4a4d53 },
	scuba: { glow: [0x7ffff9, 0x2ef0e9, 0x1a8f93], accent: null, plate: 0x4a4d53 },
	cannon: { glow: [0x9fdcff, 0x3fa8ff, 0x1f5a99], accent: null, plate: 0x4a4d53 },
};

function isCyan(r, g, b) { return g > 140 && b > 140 && r < 130 && (g + b) / 2 - r > 60; }
function isPurple(r, g, b) { return r > 100 && b > 150 && g < 90; }

function recolour(px, mode) {
	const [r, g, b, a] = px;
	if (a === 0) return px;
	const m = MODE[mode];
	if (mode === 'base' || !MODE[mode].accent) return px; // v0.14.2: the suit's own colours in every mode
	if (isCyan(r, g, b)) {
		// brightness relative to the skin's main cyan (0x2ef0e9 ~ 0.72 luma)
		const l = (0.3 * r + 0.59 * g + 0.11 * b) / 255;
		const [br, mn, dm] = m.glow.map(rgb);
		const c = l > 0.72 ? mix(mn, br, Math.min(1, (l - 0.72) / 0.2)) : mix(dm, mn, Math.max(0, (l - 0.45) / 0.27));
		return [clamp(c[0]), clamp(c[1]), clamp(c[2]), a];
	}
	if (isPurple(r, g, b)) {
		if (mode === 'stealth') return px;
		const ac = rgb(m.accent);
		const k = (r + b) / (0x85 + 0xb0);
		return [clamp(ac[0] * k), clamp(ac[1] * k), clamp(ac[2] * k), a];
	}
	if (m.dark) {
		// stealth: every grey / white plate knocked down to near-black gunmetal
		return [clamp(r * 0.45), clamp(g * 0.42), clamp(b * 0.5), a];
	}
	return px;
}

// ---------------------------------------------------------------- the rig
const baseGeo = JSON.parse(fs.readFileSync(BASE_GEO, 'utf8'));
const BASE_BONES = baseGeo['minecraft:geometry'][0].bones.map((b) => ({ ...b }));

// extra armour per form: [bone, parent-of-that-bone | null, pivot, rotation | null, cubes[{name, origin, size, inflate, style}]]
// Geo space: right = -x, front = -z, y up (feet at 0). Base arm cubes: right x -8..-4, left 4..8 (y 12..24);
// legs: right x -3.9..0.1, left -0.1..3.9 (y 0..12); body x -4..4, z -2..2, y 12..24; head 24..32.
const FORMS = {
	strength: [
		// massive pauldrons, gauntlets, chest plate, power pack, knee guards and heavy boots
		['str_right_pauldron', 'armorRightArm', [-5, 22, 0], null, [{ origin: [-9, 20, -3], size: [6, 5, 6], inflate: 0.45, style: 'plate' }]],
		['str_left_pauldron', 'armorLeftArm', [5, 22, 0], null, [{ origin: [3, 20, -3], size: [6, 5, 6], inflate: 0.45, style: 'plate' }]],
		['str_right_gauntlet', 'armorRightArm', [-5, 22, 0], null, [{ origin: [-8.5, 12, -2.5], size: [5, 6, 5], inflate: 0.55, style: 'gauntlet' }]],
		['str_left_gauntlet', 'armorLeftArm', [5, 22, 0], null, [{ origin: [3.5, 12, -2.5], size: [5, 6, 5], inflate: 0.55, style: 'gauntlet' }]],
		['str_chest_plate', 'armorBody', [0, 24, 0], null, [{ origin: [-4.5, 16, -3.2], size: [9, 7, 1], inflate: 0.3, style: 'chest' }]],
		['str_power_pack', 'armorBody', [0, 24, 0], null, [{ origin: [-3, 14, 2.2], size: [6, 8, 2], inflate: 0.2, style: 'pack' }]],
		['str_right_knee', 'armorRightLeg', [-1.9, 12, 0], null, [{ origin: [-4.1, 5, -3], size: [4, 3, 1], inflate: 0.3, style: 'plate' }]],
		['str_left_knee', 'armorLeftLeg', [1.9, 12, 0], null, [{ origin: [0.1, 5, -3], size: [4, 3, 1], inflate: 0.3, style: 'plate' }]],
		['str_right_boot', 'armorRightLeg', [-1.9, 12, 0], null, [{ origin: [-4.4, 0, -2.6], size: [5, 3, 5], inflate: 0.5, style: 'boot' }]],
		['str_left_boot', 'armorLeftLeg', [1.9, 12, 0], null, [{ origin: [-0.6, 0, -2.6], size: [5, 3, 5], inflate: 0.5, style: 'boot' }]],
	],
	speed: [
		// sleek: swept helmet crest, forearm blades, calf fins, back spoiler, heel spurs
		['spd_crest', 'armorHead', [0, 24, 0], null, [{ origin: [-0.5, 30, -3], size: [1, 3, 8], inflate: 0.2, style: 'fin' }]],
		['spd_right_ear', 'armorHead', [0, 24, 0], null, [{ origin: [-5.2, 27, -1], size: [1, 2, 4], inflate: 0.1, style: 'fin' }]],
		['spd_left_ear', 'armorHead', [0, 24, 0], null, [{ origin: [4.2, 27, -1], size: [1, 2, 4], inflate: 0.1, style: 'fin' }]],
		['spd_right_blade', 'armorRightArm', [-5, 22, 0], null, [{ origin: [-9.2, 13, -1], size: [1, 7, 4], inflate: 0.1, style: 'fin' }]],
		['spd_left_blade', 'armorLeftArm', [5, 22, 0], null, [{ origin: [8.2, 13, -1], size: [1, 7, 4], inflate: 0.1, style: 'fin' }]],
		['spd_spoiler', 'armorBody', [0, 24, 0], null, [{ origin: [-4, 20, 2.2], size: [8, 2, 2], inflate: 0.15, style: 'fin' }]],
		['spd_right_calf', 'armorRightLeg', [-1.9, 12, 0], null, [{ origin: [-5.1, 1, -1], size: [1, 7, 4], inflate: 0.1, style: 'fin' }]],
		['spd_left_calf', 'armorLeftLeg', [1.9, 12, 0], null, [{ origin: [4.1, 1, -1], size: [1, 7, 4], inflate: 0.1, style: 'fin' }]],
		['spd_right_heel', 'armorRightLeg', [-1.9, 12, 0], null, [{ origin: [-3, 0, 2.2], size: [2, 2, 2], inflate: 0.1, style: 'plate' }]],
		['spd_left_heel', 'armorLeftLeg', [1.9, 12, 0], null, [{ origin: [1, 0, 2.2], size: [2, 2, 2], inflate: 0.1, style: 'plate' }]],
	],
	flight: [
		// swept-back wings off a thruster pack, helmet fins, ankle thrusters
		['flt_pack', 'armorBody', [0, 24, 0], null, [{ origin: [-3, 14, 2.2], size: [6, 8, 3], inflate: 0.2, style: 'pack' }]],
		['flt_right_wing', 'flt_pack', [-2.5, 21, 4], [0, 25, 15], [
			{ origin: [-16.5, 16, 3.5], size: [14, 5, 1], inflate: 0.05, style: 'wing' },
			{ origin: [-11.5, 12, 3.5], size: [9, 4, 1], inflate: 0.0, style: 'wing' }]],
		['flt_left_wing', 'flt_pack', [2.5, 21, 4], [0, -25, -15], [
			{ origin: [2.5, 16, 3.5], size: [14, 5, 1], inflate: 0.05, style: 'wing' },
			{ origin: [2.5, 12, 3.5], size: [9, 4, 1], inflate: 0.0, style: 'wing' }]],
		['flt_right_fin', 'armorHead', [0, 24, 0], null, [{ origin: [-5.3, 26, -2], size: [1, 4, 5], inflate: 0.1, style: 'fin' }]],
		['flt_left_fin', 'armorHead', [0, 24, 0], null, [{ origin: [4.3, 26, -2], size: [1, 4, 5], inflate: 0.1, style: 'fin' }]],
		['flt_right_thruster', 'armorRightLeg', [-1.9, 12, 0], null, [{ origin: [-3.4, 0, 2.2], size: [3, 3, 2], inflate: 0.2, style: 'thruster' }]],
		['flt_left_thruster', 'armorLeftLeg', [1.9, 12, 0], null, [{ origin: [0.4, 0, 2.2], size: [3, 3, 2], inflate: 0.2, style: 'thruster' }]],
		['flt_right_arm_jet', 'armorRightArm', [-5, 22, 0], null, [{ origin: [-8.6, 15, 1.4], size: [3, 5, 2], inflate: 0.15, style: 'thruster' }]],
		['flt_left_arm_jet', 'armorLeftArm', [5, 22, 0], null, [{ origin: [5.6, 15, 1.4], size: [3, 5, 2], inflate: 0.15, style: 'thruster' }]],
	],
	stealth: [],
	cannon: [],
	// v0.17.7 revamp: Turbo Spike -- forearm whip coils, back spine ridge, shoulder spikes, knee spikes
	spike: [
		['spk_right_coil', 'armorRightArm', [-5, 22, 0], null, [{ origin: [-8.6, 12.5, -2.6], size: [5, 5, 5], inflate: 0.45, style: 'gauntlet' }]],
		['spk_left_coil', 'armorLeftArm', [5, 22, 0], null, [{ origin: [3.6, 12.5, -2.6], size: [5, 5, 5], inflate: 0.45, style: 'gauntlet' }]],
		['spk_right_shoulder', 'armorRightArm', [-5, 22, 0], null, [{ origin: [-7.5, 24, -0.5], size: [1, 3, 1], inflate: 0.1, style: 'fin' }, { origin: [-9.2, 22, -0.5], size: [1, 2, 1], inflate: 0.1, style: 'fin' }]],
		['spk_left_shoulder', 'armorLeftArm', [5, 22, 0], null, [{ origin: [6.5, 24, -0.5], size: [1, 3, 1], inflate: 0.1, style: 'fin' }, { origin: [8.2, 22, -0.5], size: [1, 2, 1], inflate: 0.1, style: 'fin' }]],
		['spk_spine', 'armorBody', [0, 24, 0], null, [{ origin: [-0.5, 21, 2.2], size: [1, 2, 2], inflate: 0.1, style: 'fin' }, { origin: [-0.5, 17.5, 2.2], size: [1, 2, 2], inflate: 0.1, style: 'fin' }, { origin: [-0.5, 14, 2.2], size: [1, 2, 2], inflate: 0.1, style: 'fin' }]],
		['spk_right_knee', 'armorRightLeg', [-1.9, 12, 0], null, [{ origin: [-2.4, 5, -3.4], size: [1, 2, 2], inflate: 0.1, style: 'fin' }]],
		['spk_left_knee', 'armorLeftLeg', [1.9, 12, 0], null, [{ origin: [1.4, 5, -3.4], size: [1, 2, 2], inflate: 0.1, style: 'fin' }]],
	],
	// v0.17.7 revamp: Turbo Scuba -- rebreather pack, sealed visor ridge, forearm fins, swim-fin boots
	scuba: [
		['scb_pack', 'armorBody', [0, 24, 0], null, [{ origin: [-3.5, 14, 2.2], size: [3, 8, 2], inflate: 0.2, style: 'thruster' }, { origin: [0.5, 14, 2.2], size: [3, 8, 2], inflate: 0.2, style: 'thruster' }]],
		['scb_visor', 'armorHead', [0, 24, 0], null, [{ origin: [-4.5, 27, -4.6], size: [9, 2, 1], inflate: 0.15, style: 'chest' }]],
		['scb_crest', 'armorHead', [0, 24, 0], null, [{ origin: [-0.5, 31, -2], size: [1, 2, 7], inflate: 0.15, style: 'fin' }]],
		['scb_right_fin', 'armorRightArm', [-5, 22, 0], null, [{ origin: [-9.2, 13, 0], size: [1, 6, 4], inflate: 0.1, style: 'fin' }]],
		['scb_left_fin', 'armorLeftArm', [5, 22, 0], null, [{ origin: [8.2, 13, 0], size: [1, 6, 4], inflate: 0.1, style: 'fin' }]],
		['scb_right_flipper', 'armorRightLeg', [-1.9, 12, 0], null, [{ origin: [-4.4, 0, -6.5], size: [5, 1, 5], inflate: 0.1, style: 'boot' }]],
		['scb_left_flipper', 'armorLeftLeg', [1.9, 12, 0], null, [{ origin: [-0.6, 0, -6.5], size: [5, 1, 5], inflate: 0.1, style: 'boot' }]],
	],
};

// ---------------------------------------------------------------- UV packing (the three free quadrants)
function packer() {
	const regions = [[64, 0, 128, 64], [0, 64, 64, 128], [64, 64, 128, 128]];
	let ri = 0, x = regions[0][0], y = regions[0][1], rowH = 0;
	return (w, h) => {
		for (;;) {
			const [x0, , x1, y1] = regions[ri];
			if (x + w > x1) { x = x0; y += rowH + 1; rowH = 0; }
			if (y + h > y1) { ri++; if (ri >= regions.length) throw new Error('out of UV space'); x = regions[ri][0]; y = regions[ri][1]; rowH = 0; continue; }
			const at = [x, y];
			x += w + 1; rowH = Math.max(rowH, h);
			return at;
		}
	};
}

// box-UV faces of a cube: returns [{face, u, v, w, h}]
function boxFaces(uv, size) {
	const [u, v] = uv; const [w, h, d] = size.map((s) => Math.max(1, Math.round(s)));
	return [
		{ face: 'up', u: u + d, v, w, h: d },
		{ face: 'down', u: u + d + w, v, w, h: d },
		{ face: 'east', u, v: v + d, w: d, h }, // Bedrock box UV: first side strip
		{ face: 'north', u: u + d, v: v + d, w, h },
		{ face: 'west', u: u + d + w, v: v + d, w: d, h },
		{ face: 'south', u: u + 2 * d + w, v: v + d, w, h },
	];
}

// approximate 3D position of the texel (fx, fy) (0..w-1, 0..h-1) of a cube face, in geo space
function texelPos(cube, f, fx, fy) {
	const [ox, oy, oz] = cube.origin; const [w, h, d] = cube.size;
	const tx = (fx + 0.5) / f.w, ty = (fy + 0.5) / f.h;
	switch (f.face) {
		case 'north': return [ox + w - tx * w, oy + h - ty * h, oz];
		case 'south': return [ox + tx * w, oy + h - ty * h, oz + d];
		case 'east': return [ox, oy + h - ty * h, oz + tx * d];
		case 'west': return [ox + w, oy + h - ty * h, oz + d - tx * d];
		case 'up': return [ox + w - tx * w, oy + h, oz + ty * d];
		default: return [ox + w - tx * w, oy, oz + ty * d];
	}
}

// ---------------------------------------------------------------- painting the extra armour
function paintFace(img, f, style, mode, rand) {
	const m = MODE[mode];
	const plate = rgb(m.plate);
	const [br, mn] = m.glow.map(rgb);
	const light = mix(plate, [200, 204, 210], 0.35);
	const dark = mix(plate, [0, 0, 0], 0.55);
	for (let y = 0; y < f.h; y++) {
		for (let x = 0; x < f.w; x++) {
			let c = plate;
			if (f.face === 'up') c = light;
			if (f.face === 'down') c = dark;
			const edge = x === 0 || y === 0 || x === f.w - 1 || y === f.h - 1;
			if (edge && f.w > 2 && f.h > 2) c = mix(c, [0, 0, 0], 0.35);
			const n = (rand() - 0.5) * 14;
			c = [c[0] + n, c[1] + n, c[2] + n];
			// glow detail per style, on the big faces
			const big = f.face !== 'up' && f.face !== 'down';
			const cx = Math.floor(f.w / 2), cy = Math.floor(f.h / 2);
			if (big && style === 'plate' && f.w >= 3 && y === cy && x > 0 && x < f.w - 1) c = mn;
			if (big && style === 'gauntlet' && (y === 1 || y === f.h - 2) && x > 0 && x < f.w - 1) c = mn;
			if (big && style === 'chest' && f.face === 'north') {
				const dx = Math.abs(x - (f.w - 1) / 2), dy = Math.abs(y - (f.h - 1) / 2);
				if (dx <= 0.5 && dy <= 0.5) c = [255, 255, 255]; // the core: a white-hot centre ...
				else if (dx <= 1.5 && dy <= 1.5) c = mn; // ... in a ring of the mode colour
				else if ((x + y) % 4 === 0 && !edge) c = mix(plate, mn, 0.5);
			}
			if (big && style === 'pack' && f.face === 'south' && (x === 1 || x === f.w - 2) && y > 0 && y < f.h - 1) c = mn;
			if (big && style === 'fin' && y === f.h - 1 - Math.floor(x * (f.h - 1) / Math.max(1, f.w - 1))) c = mn;
			if (style === 'wing') {
				if (f.face === 'north' || f.face === 'south') {
					if (y === 0) c = light;
					else if (y === f.h - 1 || x === 0 || x === f.w - 1) c = mn;
					else if (x % 3 === 0) c = mix(plate, dark, 0.5);
				}
			}
			if (style === 'thruster' && (f.face === 'down' || f.face === 'south')) {
				c = (x > 0 && x < f.w - 1 && y > 0 && y < f.h - 1) || f.w <= 2 || f.h <= 2 ? br : dark;
			}
			if (style === 'boot' && big && y === f.h - 1) c = dark;
			const o = ((f.v + y) * img.w + (f.u + x)) * 4;
			img.data[o] = clamp(c[0]); img.data[o + 1] = clamp(c[1]); img.data[o + 2] = clamp(c[2]); img.data[o + 3] = 255;
		}
	}
}

// ---------------------------------------------------------------- build one form
// v0.17.7 (user: "the suitup needs to start from his back and spread outwards"): the build starts in the middle of the back
// (geo front = -z, so the back is +z), runs out over the torso, then arms / legs, hands / feet, and the head last.
const CORE = [0, 18, 2.2];
const HEAD_LAG = 0.3;
const skin = png.read(SKIN);
if (skin.w !== 64 || skin.h !== 64) throw new Error('expected the 64x64 user skin');

function buildForm(set, mode, extras) {
	const img = { w: TW, h: TH, data: Buffer.alloc(TW * TH * 4) };
	for (let y = 0; y < 64; y++) {
		for (let x = 0; x < 64; x++) {
			const s = (y * 64 + x) * 4;
			const px = recolour([skin.data[s], skin.data[s + 1], skin.data[s + 2], skin.data[s + 3]], mode);
			const o = (y * TW + x) * 4;
			for (let k = 0; k < 4; k++) img.data[o + k] = px[k];
		}
	}
	const bones = BASE_BONES.map((b) => JSON.parse(JSON.stringify(b)));
	const alloc = packer();
	const rand = rng(set.length * 7919 + 17);
	for (const [name, parent, pivot, rotation, cubes] of extras) {
		const bone = { name, parent, pivot };
		if (rotation) bone.rotation = rotation;
		bone.cubes = cubes.map((c) => {
			const [w, h, d] = c.size.map((s) => Math.max(1, Math.round(s)));
			const uv = alloc(2 * d + 2 * w, d + h);
			for (const f of boxFaces(uv, c.size)) paintFace(img, f, c.style, mode, rand);
			return { name: name + '_' + c.style, origin: c.origin, size: c.size, uv, inflate: c.inflate };
		});
		bones.push(bone);
	}
	const geo = JSON.parse(JSON.stringify(baseGeo));
	const g0 = geo['minecraft:geometry'][0];
	g0.description.identifier = 'geometry.' + set;
	g0.description.texture_width = TW;
	g0.description.texture_height = TH;
	g0.description.visible_bounds_width = mode === 'flight' ? 5 : 3;
	g0.bones = bones;

	// the order map: when each texel materialises
	const order = new Float64Array(TW * TH).fill(-1);
	const jitter = rng(0xC0FFEE + set.length);
	const byName = Object.fromEntries(bones.map((b) => [b.name, b]));
	const isExtra = (b) => !BASE_BONES.some((bb) => bb.name === b.name);
	const isHead = (b) => { for (let x = b, n = 0; x && n < 8; x = byName[x.parent], n++) if (/head/i.test(x.name)) return true; return false; };
	let maxD = 0;
	const samples = [];
	for (const b of bones) {
		for (const c of b.cubes || []) {
			const layer = isExtra(b) ? 2 : (b.parent ? 1 : 0); // undersuit, shell, plates
			for (const f of boxFaces(c.uv, c.size)) {
				for (let fy = 0; fy < f.h; fy++) {
					for (let fx = 0; fx < f.w; fx++) {
						let p = texelPos(c, f, fx, fy);
						// wings: measure from where they attach, not where the rotated plate would float
						if (b.rotation) p = [p[0] * 0.55, p[1], p[2]];
						const dist = Math.hypot(p[0] - CORE[0], (p[1] - CORE[1]) * 1.05, (p[2] - CORE[2]) * 0.8);
						maxD = Math.max(maxD, dist);
						samples.push([f.u + fx, f.v + fy, dist, layer, isHead(b)]);
					}
				}
			}
		}
	}
	for (const [x, y, dist, layer, head] of samples) {
		if (x < 0 || y < 0 || x >= TW || y >= TH) continue;
		const t = (dist / maxD) * 0.75 + layer * 0.05 + (head ? HEAD_LAG : 0) + (jitter() - 0.5) * 0.06;
		const i = y * TW + x;
		order[i] = order[i] < 0 ? t : Math.min(order[i], t);
	}
	let lo = Infinity, hi = -Infinity;
	for (const v of order) if (v >= 0) { lo = Math.min(lo, v); hi = Math.max(hi, v); }
	const ord = { w: TW, h: TH, data: Buffer.alloc(TW * TH * 4) };
	for (let i = 0; i < TW * TH; i++) {
		if (order[i] < 0) continue;
		const v = clamp(((order[i] - lo) / (hi - lo)) * 255);
		ord.data[i * 4] = v; ord.data[i * 4 + 1] = v; ord.data[i * 4 + 2] = v; ord.data[i * 4 + 3] = 255;
	}
	return { img, geo, ord };
}

const out = [];
fs.mkdirSync(path.join(ROOT, 'textures', 'armor', 'max_steel_order'), { recursive: true });
for (const [set, mode] of [['max_steel', 'base'], ['max_steel_strength', 'strength'], ['max_steel_speed', 'speed'], ['max_steel_flight', 'flight'],
	['max_steel_stealth', 'stealth'], ['max_steel_cannon', 'cannon'], ['max_steel_spike', 'spike'], ['max_steel_scuba', 'scuba']]) {
	const { img, geo, ord } = buildForm(set, mode, FORMS[mode] || []);
	const shipped = JSON.parse(fs.readFileSync(path.join(ROOT, 'geo', set + '.geo.json'), 'utf8'));
	if (JSON.stringify(shipped['minecraft:geometry'][0].bones) !== JSON.stringify(geo['minecraft:geometry'][0].bones)) {
		out.push(set + ' SKIPPED (geo differs)');
		continue;
	}
	png.write(path.join(ROOT, 'textures', 'armor', 'max_steel_order', set + '.png'), ord);
	out.push(set + ' bones=' + geo['minecraft:geometry'][0].bones.length);
}

console.log(out.join(' | '));
