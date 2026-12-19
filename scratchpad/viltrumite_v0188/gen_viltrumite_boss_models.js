// v0.18.8 Viltrumite named bosses: GeckoLib models + 128x128 textures.
// Usage: node scratchpad/viltrumite_v0188/gen_viltrumite_boss_models.js
//
// Each boss is a player-shaped rig (bones body/head/right_arm/left_arm/right_leg/left_leg, the player-skin box UVs, so the v0.18.7
// skins in textures/entity/viltrumite/<id>.png carry straight over into the top-left 64x64 of the new texture) plus its own pieces:
// capes, hair, beards, pauldrons, Conquest's armour (in armour_* bones the renderer hides once his armour comes off), Thragg's
// Grand Regent pauldrons and long crimson cape with the gold sigil. Every extra cube gets its own box-UV patch in the free part of
// the 128x128 texture, painted here (metal, cloth, hair). The poses are driven in code (ViltrumiteBossRenderer), so the animation
// file is empty.
const fs = require("fs"), path = require("path");
const { read, Canvas } = require("../viltrumite_v0187/png.js");
const { figure } = require("../viltrumite_v0187/preview.js");

const root = path.join(__dirname, "..", "..", "src", "main", "resources", "assets", "projecthero");
const skins = path.join(root, "textures", "entity", "viltrumite");
const W = 128, H = 128;

// ---------------------------------------------------------------- materials
let seed = 1;
const rnd = () => ((seed = (seed * 16807) % 2147483647) / 2147483647);
const noise = (c, n) => { const k = (rnd() - 0.5) * n; return [c[0] + k, c[1] + k, c[2] + k, 255]; };
const MAT = {
	steel: (x, y, w, h) => noise(y === 0 || x === 0 ? [168, 172, 182] : y === h - 1 || x === w - 1 ? [62, 64, 72] : [112, 116, 126], 16),
	darksteel: (x, y, w, h) => noise(y === 0 ? [96, 98, 108] : y === h - 1 ? [30, 30, 36] : [58, 60, 68], 12),
	rivet: (x, y, w, h) => (x + y) % 4 === 0 ? [190, 192, 196, 255] : noise([76, 78, 86], 10),
	gold: (x, y, w, h) => noise(y === 0 ? [255, 226, 120] : y === h - 1 ? [150, 104, 30] : [222, 176, 60], 18),
	crimson: (x, y, w, h) => noise(x % 3 === 0 ? [118, 10, 18] : [150, 18, 26], 12),
	white: (x, y, w, h) => noise(y % 4 === 0 ? [206, 206, 212] : [232, 232, 238], 8),
	black: (x, y, w, h) => noise([32, 30, 36], 10),
	hairBlack: (x, y, w, h) => noise(x % 2 ? [26, 22, 24] : [40, 34, 36], 10),
	hairBrown: (x, y, w, h) => noise(x % 2 ? [92, 58, 34] : [112, 72, 42], 12),
	hairRed: (x, y, w, h) => noise(x % 2 ? [136, 44, 24] : [160, 60, 30], 12),
	beardGrey: (x, y, w, h) => noise(x % 2 ? [150, 146, 142] : [178, 174, 168], 12),
	leather: (x, y, w, h) => noise([74, 50, 34], 12),
};

// ---------------------------------------------------------------- the rig
const SKIN_UV = {
	head: [[0, 0], [32, 0]], body: [[16, 16], [16, 32]], right_arm: [[40, 16], [40, 32]], left_arm: [[32, 48], [48, 48]],
	right_leg: [[0, 16], [0, 32]], left_leg: [[16, 48], [0, 48]],
};
function rig(slim) {
	const a = slim ? 3 : 4;
	const base = (bone, origin, size) => [{ origin, size, uv: SKIN_UV[bone][0] }, { origin, size, uv: SKIN_UV[bone][1], inflate: 0.25 }];
	return [
		{ name: "root", pivot: [0, 0, 0] },
		{ name: "body", parent: "root", pivot: [0, 24, 0], cubes: base("body", [-4, 12, -2], [8, 12, 4]) },
		{ name: "head", parent: "body", pivot: [0, 24, 0], cubes: [{ origin: [-4, 24, -4], size: [8, 8, 8], uv: [0, 0] },
			{ origin: [-4, 24, -4], size: [8, 8, 8], uv: [32, 0], inflate: 0.5 }] },
		{ name: "right_arm", parent: "body", pivot: [-5, 22, 0], cubes: base("right_arm", [-4 - a, 12, -2], [a, 12, 4]) },
		{ name: "left_arm", parent: "body", pivot: [5, 22, 0], cubes: base("left_arm", [4, 12, -2], [a, 12, 4]) },
		{ name: "right_leg", parent: "root", pivot: [-1.9, 12, 0], cubes: base("right_leg", [-3.9, 0, -2], [4, 12, 4]) },
		{ name: "left_leg", parent: "root", pivot: [1.9, 12, 0], cubes: base("left_leg", [-0.1, 0, -2], [4, 12, 4]) },
	];
}

// ---------------------------------------------------------------- the pieces
// [bone (an existing one or a new child: {name, parent, pivot}), origin, size, material, painter(optional)]
const cape = (len, w, mat, sigil) => ({ bone: { name: "cape", parent: "body", pivot: [0, 24, 2] }, origin: [-w / 2, 24 - len, 2], size: [w, len, 1], mat, sigil });
const hair = (mat, len) => ({ bone: "head", origin: [-4, 32 - len, 4], size: [8, len, 1], mat });
const beard = (mat, len, depth = 1) => ({ bone: "head", origin: [-3, 24 - len + 2, -4 - depth], size: [6, len, depth], mat });
const pauldron = (side, mat, w = 5, h = 4, d = 6, bone) => ({ bone: bone || (side < 0 ? "right_arm" : "left_arm"),
	origin: side < 0 ? [-4 - w + 1, 22 - h + 2, -d / 2] : [3, 22 - h + 2, -d / 2], size: [w, h, d], mat });

const BOSSES = {
	scout: { slim: false, pieces: [cape(12, 8, "black")] },
	anissa: { slim: true, pieces: [hair("hairBlack", 10), cape(14, 8, "white")] },
	lucan: { slim: false, pieces: [beard("hairBrown", 3), pauldron(-1, "steel")] },
	vidor: { slim: false, pieces: [beard("hairBlack", 3), pauldron(1, "steel")] },
	kregg: { slim: false, pieces: [beard("hairBrown", 5, 2), pauldron(-1, "leather", 5, 3, 6), pauldron(1, "leather", 5, 3, 6)] },
	thula: { slim: true, pieces: [hair("hairRed", 9), { bone: "head", origin: [-1, 15, 4], size: [2, 9, 2], mat: "hairRed" }, cape(20, 8, "crimson")] },
	conquest: { slim: false, pieces: [
		// the armour: a chest plate, pauldrons, gauntlets, a spiked collar -- all in armour_* bones (hidden when it comes off)
		{ bone: { name: "armour_body", parent: "body", pivot: [0, 24, 0] }, origin: [-4.5, 14, -3], size: [9, 9, 1], mat: "steel" },
		{ bone: "armour_body", origin: [-4.5, 14, 2], size: [9, 9, 1], mat: "darksteel" },
		{ bone: "armour_body", origin: [-5, 23, -3], size: [10, 2, 6], mat: "rivet" },
		{ bone: "armour_body", origin: [-4, 25, -3], size: [1, 2, 1], mat: "steel" },
		{ bone: "armour_body", origin: [3, 25, -3], size: [1, 2, 1], mat: "steel" },
		{ bone: "armour_body", origin: [-0.5, 25, 1], size: [1, 2, 1], mat: "steel" },
		{ bone: { name: "armour_r", parent: "right_arm", pivot: [-5, 22, 0] }, origin: [-10, 19, -3.5], size: [6, 5, 7], mat: "steel" },
		{ bone: "armour_r", origin: [-8.5, 11.5, -2.5], size: [5, 4, 5], mat: "darksteel" },
		{ bone: { name: "armour_l", parent: "left_arm", pivot: [5, 22, 0] }, origin: [4, 19, -3.5], size: [6, 5, 7], mat: "steel" },
		{ bone: "armour_l", origin: [3.5, 11.5, -2.5], size: [5, 4, 5], mat: "darksteel" },
		{ bone: { name: "armour_legs", parent: "root", pivot: [0, 12, 0] }, origin: [-4.5, 10, -2.5], size: [9, 3, 5], mat: "leather" },
	] },
	thragg: { slim: false, pieces: [
		beard("hairBlack", 4, 2),
		// the Grand Regent's pauldrons (gold trimmed) and the long crimson cape with the Empire's sigil
		pauldron(-1, "crimson", 6, 5, 7), { bone: "right_arm", origin: [-10, 22, -3.5], size: [6, 1, 7], mat: "gold" },
		pauldron(1, "crimson", 6, 5, 7), { bone: "left_arm", origin: [3, 22, -3.5], size: [6, 1, 7], mat: "gold" },
		{ bone: "body", origin: [-4.5, 23, -2.5], size: [9, 2, 5], mat: "gold" },
		cape(24, 12, "crimson", true),
	] },
};

// ---------------------------------------------------------------- build
function build(id, spec) {
	const skin = read(path.join(skins, id + ".png"));
	const tex = new Canvas(W, H);
	tex.blit(skin, 0, 0, 64, 64, 0, 0, 1);
	if (id === "thragg") {
		// the scar over his left eye (head front 8..15 x 8..15): a pale seam from the brow down the cheek
		for (const [x, y] of [[10, 9], [10, 10], [11, 11], [11, 12], [11, 13], [12, 14]]) tex.set(x, y, [214, 150, 140, 255]);
		for (const [x, y] of [[9, 9], [10, 11], [10, 12], [11, 14]]) tex.set(x, y, [120, 40, 36, 255]);
	}
	const bones = rig(spec.slim);
	const byName = Object.fromEntries(bones.map(b => [b.name, b]));
	// a shelf packer over the free part of the texture: x >= 64 for the top 64 rows, all of it below
	const regions = [[64, 0, 128, 64], [0, 64, 128, 128]];
	let region = 0, cx = 64, cy = 0, rowH = 0;
	const place = (w, h) => {
		for (;;) {
			const [x0, , x1, y1] = regions[region];
			if (cx + w > x1) { cx = x0; cy += rowH; rowH = 0; }
			if (cy + h > y1) {
				if (++region >= regions.length) throw new Error(id + ": texture full");
				[cx, cy] = regions[region]; rowH = 0; continue;
			}
			const at = [cx, cy];
			cx += w; rowH = Math.max(rowH, h);
			return at;
		}
	};
	seed = id.split("").reduce((a, c) => a * 31 + c.charCodeAt(0), 7) % 2147483647 || 1;
	for (const p of spec.pieces) {
		let bone = p.bone;
		if (typeof bone === "object") {
			if (!byName[bone.name]) { const b = { name: bone.name, parent: bone.parent, pivot: bone.pivot, cubes: [] }; bones.push(b); byName[b.name] = b; }
			bone = bone.name;
		}
		const b = byName[bone];
		b.cubes = b.cubes || [];
		const [w, h, d] = p.size.map(Math.ceil);
		const [u, v] = place(2 * (w + d), d + h);
		const paint = MAT[p.mat];
		for (let y = 0; y < d + h; y++) for (let x = 0; x < 2 * (w + d); x++) {
			const lx = x < d ? x : x < d + w ? x - d : x < 2 * d + w ? x - d - w : x - 2 * d - w;
			const fw = x < d ? d : x < d + w ? w : x < 2 * d + w ? d : w;
			const ly = y < d ? y : y - d, fh = y < d ? d : h;
			if (y < d && (x < d || x >= d + 2 * w)) continue; // unused corners of a box UV
			tex.set(u + x, v + y, paint(lx, ly, fw, fh));
		}
		if (p.sigil) {
			// the Empire's sigil on the back of the cape (the south face): a gold chevron over a bar
			const bx = u + 2 * d + w, by = v + d + 3;
			const cxm = Math.floor(w / 2);
			for (let i = 0; i < 5; i++) { tex.set(bx + cxm - 1 - i, by + i, [232, 186, 70, 255]); tex.set(bx + cxm + i, by + i, [232, 186, 70, 255]); }
			for (let x = cxm - 4; x <= cxm + 3; x++) tex.set(bx + x, by + 7, [232, 186, 70, 255]);
			for (let y = 0; y < h; y++) { tex.set(bx, v + d + y, [92, 8, 14, 255]); tex.set(bx + w - 1, v + d + y, [92, 8, 14, 255]); }
		}
		b.cubes.push({ origin: p.origin, size: [w, h, d], uv: [u, v] });
	}
	const geo = {
		format_version: "1.12.0",
		"minecraft:geometry": [{
			description: { identifier: "geometry.viltrumite_" + id, texture_width: W, texture_height: H, visible_bounds_width: 3, visible_bounds_height: 3.5,
				visible_bounds_offset: [0, 1.25, 0] },
			bones,
		}],
	};
	fs.mkdirSync(path.join(root, "geo", "viltrumite"), { recursive: true });
	fs.writeFileSync(path.join(root, "geo", "viltrumite", id + ".geo.json"), JSON.stringify(geo, null, 1) + "\n");
	fs.mkdirSync(path.join(skins, "boss"), { recursive: true });
	tex.write(path.join(skins, "boss", id + ".png"));
	return tex;
}

const out = {};
// v0.18.8: only the Scout and Thula still use these rigs (the other six are on the player model with PlanetMinecraft skins)
for (const [id, spec] of Object.entries(BOSSES)) if (id === "scout" || id === "thula") out[id] = build(id, spec);
fs.mkdirSync(path.join(root, "animations"), { recursive: true });
fs.writeFileSync(path.join(root, "animations", "viltrumite_boss.animation.json"),
	JSON.stringify({ format_version: "1.8.0", animations: { "animation.viltrumite_boss.idle": { loop: true, animation_length: 1, bones: {} } } }, null, 1) + "\n");
// a quick look at the textures
const sheet = new Canvas(W * 4 + 30, H * 2 + 10);
sheet.fill(0, 0, sheet.w, sheet.h, [70, 74, 86, 255]);
Object.values(out).forEach((t, i) => sheet.blit(t, 0, 0, W, H, (i % 4) * (W + 10), Math.floor(i / 4) * (H + 10), 1));
sheet.write(path.join(__dirname, "boss_textures.png"));
console.log("wrote", Object.keys(out).join(", "));
