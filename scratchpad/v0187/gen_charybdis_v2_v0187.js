// v0.18.7 Charybdis rework: her new GeckoLib body, clips and textures (and the ritual's block art and the chanter skin).
// node scratchpad/v0187/gen_charybdis_v2_v0187.js
//
// The model is authored in model pixels and drawn at CharybdisRenderer.SCALE = 10 (one pixel = 0.625 blocks). Forward is -Z.
// "head" and "seg0".."seg13" are top-level bones: the renderer places and turns them along her spine every frame, so their
// pivots are the rest-pose spine points (CharybdisSpine: head centre, then HEAD_BACK + i * SEGMENT behind it). Everything below them
// is keyframed here. Faces use per-face UVs into a 256 x 256 sheet of hand-drawn regions (scales, plates, teeth, fins...), so a
// huge cube still shows clean, readable scales rather than stretched noise.
const fs = require('fs');
const path = require('path');
const { encode, decode } = require('../pngkit');

const ROOT = path.join(__dirname, '..', '..');
const A = path.join(ROOT, 'src/main/resources/assets/projecthero');
const json = (p, o) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, JSON.stringify(o, null, '\t') + '\n'); };

// ------------------------------------------------------------------ numbers shared with the Java side
const SCALE = 10, PX = 16 / SCALE;            // model pixels per block
const HEAD_BACK = 5.625, SEGMENT = 4.375, SEGMENTS = 14, FAN = 5.0;
const HALF = [4.06, 4.38, 4.5, 4.38, 4.25, 4.0, 3.75, 3.38, 3.0, 2.63, 2.19, 1.75, 1.38, 1.0]; // blocks (CharybdisSpine.HALF)
const CY = 4.0 * PX;                          // head centre height above the entity's feet (box 8 tall) in pixels = 6.4
const TW = 256, TH = 256;

// ------------------------------------------------------------------ texture regions
const R = {
	back: [0, 0, 64, 64], side: [64, 0, 64, 64], belly: [128, 0, 64, 32], ends: [192, 0, 32, 32],
	headTop: [0, 64, 64, 64], headSide: [64, 64, 64, 48], lip: [128, 32, 32, 16], lipOut: [160, 32, 32, 16],
	tooth: [192, 32, 8, 32], spike: [200, 32, 8, 32], eye: [208, 32, 8, 8], tendril: [216, 32, 8, 32], throat: [128, 48, 32, 32],
	fin: [0, 128, 64, 32], fan: [64, 128, 64, 32], gum: [160, 48, 16, 16], plate: [128, 80, 32, 32], jaw: [160, 80, 32, 32],
};

// ------------------------------------------------------------------ geometry helpers
const bones = [];
function bone(name, parent, pivot, rotation) {
	const b = { name, pivot: pivot.map(v => +v.toFixed(3)), cubes: [] };
	if (parent) b.parent = parent;
	if (rotation) b.rotation = rotation.map(v => +v.toFixed(2));
	bones.push(b);
	return b;
}
// faces: one region for all, or {up, down, north, south, east, west}
function cube(b, origin, size, faces, rot, pivot, extra) {
	const f = typeof faces === 'string' ? { up: faces, down: faces, north: faces, south: faces, east: faces, west: faces } : faces;
	const uv = {};
	for (const k of ['north', 'south', 'east', 'west', 'up', 'down']) {
		const r = R[f[k] || f.all || 'ends'];
		uv[k] = { uv: [r[0], r[1]], uv_size: [r[2], r[3]] };
	}
	const c = { origin: origin.map(v => +v.toFixed(3)), size: size.map(v => +Math.max(0.01, v).toFixed(3)), uv };
	if (rot) { c.rotation = rot.map(v => +v.toFixed(2)); c.pivot = (pivot || origin).map(v => +v.toFixed(3)); }
	if (extra) Object.assign(c, extra);
	b.cubes.push(c);
	return c;
}
// a spike from base point (x,y,z) pointing along rotation; length L, width w
function spike(b, x, y, z, L, w, rot) {
	cube(b, [x - w / 2, y, z - w / 2], [w, L, w], 'spike', rot, [x, y, z]);
}

// ------------------------------------------------------------------ the head
const head = bone('head', null, [0, CY, 0]);
const skull = bone('skull', 'head', [0, CY, 0]);
// the armoured skull: back block, narrower front collar, plates on top, cheeks and the underjaw
cube(skull, [-7, CY - 5.6, -2], [14, 11.4, 11], { up: 'headTop', down: 'jaw', north: 'headSide', south: 'ends', east: 'headSide', west: 'headSide' });
cube(skull, [-6.4, CY - 5.0, -7], [12.8, 10.4, 5.2], { up: 'headTop', down: 'jaw', north: 'ends', south: 'ends', east: 'headSide', west: 'headSide' });
cube(skull, [-5.8, CY + 5.6, -6.5], [11.6, 1.4, 14.5], { up: 'headTop', down: 'plate', north: 'plate', south: 'plate', east: 'plate', west: 'plate' });
cube(skull, [-3.6, CY + 6.9, -4.5], [7.2, 1.2, 11], { up: 'headTop', down: 'plate', north: 'plate', south: 'plate', east: 'plate', west: 'plate' });
cube(skull, [-6, CY - 6.6, -6], [12, 1.2, 13.5], { up: 'jaw', down: 'jaw', north: 'jaw', south: 'jaw', east: 'jaw', west: 'jaw' });
for (const s of [-1, 1]) {
	// cheek plates (the eyes sit in them) and a flared gill crest behind
	cube(skull, [s > 0 ? 7 : -7.9, CY - 3.4, -5.5], [0.9, 8.6, 12.5], { east: 'headSide', west: 'headSide', up: 'plate', down: 'plate', north: 'plate', south: 'plate' });
	cube(skull, [s > 0 ? 6.6 : -8.6, CY - 3, 7.6], [2, 8.5, 1.2], 'plate', [0, s * -28, 0], [s * 7, CY, 8]);
	// three glowing violet eyes a side, rising toward the back (ref 3)
	for (let k = 0; k < 3; k++) {
		const ez = -4.2 + k * 3.2, ey = CY + 1.6 + k * 0.7;
		cube(skull, [s > 0 ? 7.85 : -8.45, ey - 1, ez - 1], [0.6, 2, 2], 'eye');
	}
	// the side spines over the cheeks
	for (let k = 0; k < 3; k++) spike(skull, s * 6.5, CY + 4.5 - k * 2.6, 5 - k * 1.5, 4.2 - k * 0.7, 1.1, [-20, 0, s * -62]);
}
// a crest of spines down the skull's midline
for (let k = 0; k < 5; k++) spike(skull, 0, CY + 7.8, -3 + k * 2.6, 3.4 + (k % 2) * 1.4, 1.2, [-38, 0, 0]);
for (const s of [-1, 1]) for (let k = 0; k < 4; k++) spike(skull, s * 3.4, CY + 6.6, -2 + k * 3, 2.6, 1.0, [-35, 0, s * -18]);

// the maw: eight toothed petals round a dark throat, hinged on the ring so they open like a flower (ref 1)
const MAW_R = 5.4, MZ = -7;
const maw = bone('maw', 'skull', [0, CY, MZ]);
cube(maw, [-4.6, CY - 4.6, MZ + 0.6], [9.2, 9.2, 0.6], { north: 'throat', south: 'gum', up: 'gum', down: 'gum', east: 'gum', west: 'gum' });
// an inner ring of short teeth deep in the throat
for (let k = 0; k < 10; k++) {
	const a = k / 10 * Math.PI * 2;
	const x = Math.sin(a) * 3.3, y = CY + Math.cos(a) * 3.3;
	cube(maw, [x - 0.3, y - 0.3, MZ - 0.2], [0.6, 0.6, 2.4], 'tooth', [0, 0, 0], [x, y, MZ]);
}
for (let k = 0; k < 8; k++) {
	const petal = bone('petal' + k, 'maw', [0, CY, MZ], [0, 0, k * 45]);
	const hinge = bone('lip' + k, 'petal' + k, [0, CY + MAW_R, MZ + 0.5]);
	// the lip: a fleshy rim plate, armoured on its outside
	cube(hinge, [-2.35, CY + MAW_R - 1.4, MZ - 2.4], [4.7, 2.6, 3.2], { down: 'lip', north: 'lip', up: 'lipOut', south: 'lipOut', east: 'lipOut', west: 'lipOut' });
	// needle teeth, long ones on the rim, pointing in toward the throat and a little forward
	for (const [tx, len] of [[-1.5, 3.6], [0, 4.4], [1.5, 3.6]]) {
		cube(hinge, [tx - 0.3, CY + MAW_R - 1.4 - len, MZ - 2.2], [0.6, len, 0.6], 'tooth', [-24, 0, tx * -6], [tx, CY + MAW_R - 1.4, MZ - 1.9]);
	}
	cube(hinge, [0.7 - 0.25, CY + MAW_R - 1.4 - 2.4, MZ - 0.6], [0.5, 2.4, 0.5], 'tooth', [-10, 0, 0], [0.7, CY + MAW_R - 1.4, MZ - 0.4]);
	cube(hinge, [-0.7 - 0.25, CY + MAW_R - 1.4 - 2.4, MZ - 0.6], [0.5, 2.4, 0.5], 'tooth', [-10, 0, 0], [-0.7, CY + MAW_R - 1.4, MZ - 0.4]);
	// the crown: two spines a petal, swept back off the rim
	spike(hinge, -1.2, CY + MAW_R + 1.0, MZ - 0.4, 4.8 + (k % 2) * 1.5, 1.1, [62, 0, 12]);
	spike(hinge, 1.2, CY + MAW_R + 1.0, MZ + 0.2, 3.6, 1.0, [70, 0, -12]);
}
// whisker tendrils under the maw (ref 1), three links each
const TENDRILS = [[-3.6, -1], [-1.4, -1], [1.4, 1], [3.6, 1]];
TENDRILS.forEach(([tx, s], i) => {
	let parent = 'skull', y = CY - 6.2, z = MZ + 1;
	for (let l = 0; l < 3; l++) {
		const len = [6.5, 5.5, 4.5][l], w = [0.9, 0.75, 0.6][l];
		const name = `tendril${i}_${l}`;
		bone(name, parent, [tx, y, z], l === 0 ? [-62, s * 10, s * 6] : [-18, 0, 0]);
		cube(bones[bones.length - 1], [tx - w / 2, y - len, z - w / 2], [w, len, w], 'tendril');
		parent = name; y -= len;
	}
});

// ------------------------------------------------------------------ the body
const segFront = i => (HEAD_BACK + i * SEGMENT) * PX;   // rest pivot z of segment i
const SEG_LEN = SEGMENT * PX;                              // 7 px
for (let i = 0; i < SEGMENTS; i++) {
	const h = HALF[i] / 0.625, W = 2 * h, z0 = segFront(i) - 0.8, L = SEG_LEN + 1.6;
	const b = bone('seg' + i, null, [0, CY, segFront(i)]);
	// an octagon-ish section: the core, a back plate and a belly plate
	cube(b, [-h, CY - 0.32 * W, z0], [W, 0.64 * W, L], { up: 'back', down: 'belly', east: 'side', west: 'side', north: 'ends', south: 'ends' });
	cube(b, [-0.74 * h, CY + 0.32 * W, z0 + 0.3], [1.48 * h, 0.1 * W, L - 0.6], { up: 'back', down: 'back', east: 'side', west: 'side', north: 'side', south: 'side' });
	cube(b, [-0.74 * h, CY - 0.42 * W, z0 + 0.3], [1.48 * h, 0.1 * W, L - 0.6], { up: 'belly', down: 'belly', east: 'side', west: 'side', north: 'belly', south: 'belly' });
	const top = CY + 0.42 * W;
	// the spiked back ridge: two spines a segment, shrinking toward the tail
	if (i < SEGMENTS - 1) {
		const sl = Math.max(1.6, 6.2 - i * 0.42), sw = Math.max(0.6, 1.5 - i * 0.07);
		spike(b, 0, top - 0.2, segFront(i) + 1.6, sl, sw, [-40, 0, 0]);
		spike(b, 0, top - 0.2, segFront(i) + 5.0, sl * 0.72, sw * 0.85, [-46, 0, 0]);
	}
	// side rows of spines on the front of the body (ref 1)
	if (i < 7) {
		for (const s of [-1, 1]) {
			spike(b, s * 0.62 * h, CY + 0.36 * W, segFront(i) + 3.2, Math.max(1.4, 3.6 - i * 0.3), 0.8, [-35, 0, s * -40]);
			spike(b, s * (h - 0.2), CY + 0.05 * W, segFront(i) + 4.6, Math.max(1.2, 2.6 - i * 0.2), 0.7, [-10, 0, s * -82]);
		}
	}
	// the spiny dorsal sail over the shoulders (ref 2)
	if (i >= 1 && i <= 4) {
		const fb = bone('sail' + i, 'seg' + i, [0, top, segFront(i)]);
		cube(fb, [-0.2, top - 0.3, segFront(i) - 0.5], [0.4, 5.5 - (i - 1) * 0.8, SEG_LEN + 1], { east: 'fin', west: 'fin', up: 'spike', down: 'spike', north: 'spike', south: 'spike' }, [-14, 0, 0], [0, top, segFront(i)]);
	}
	// pectoral flippers on seg 1 (big, swept back) and pelvic fins on seg 7
	if (i === 1 || i === 7) {
		const big = i === 1;
		for (const s of [-1, 1]) {
			const fn = bone((big ? 'flipper_' : 'pelvic_') + (s > 0 ? 'l' : 'r'), 'seg' + i, [s * (h - 0.5), CY - 0.15 * W, segFront(i) + 2]);
			const len = big ? 19 : 11, wid = big ? 9 : 6;
			cube(fn, [s > 0 ? h - 0.5 : -(h - 0.5) - len, CY - 0.15 * W - 0.25, segFront(i) + 0.5], [len, 0.5, wid], { up: 'fin', down: 'fin', north: 'spike', south: 'spike', east: 'spike', west: 'spike' },
				[0, s * -38, s * -22], [s * (h - 0.5), CY - 0.15 * W, segFront(i) + 2]);
			// the flipper's leading ray
			cube(fn, [s > 0 ? h - 0.5 : -(h - 0.5) - len, CY - 0.15 * W - 0.45, segFront(i) + 0.3], [len, 0.9, 0.9], 'spike',
				[0, s * -38, s * -22], [s * (h - 0.5), CY - 0.15 * W, segFront(i) + 2]);
		}
	}
	if (i === SEGMENTS - 1) {
		// the fan tail: a broad fluke and a tall upper lobe, ribbed
		const fan = bone('fan', 'seg' + i, [0, CY, segFront(i) + SEG_LEN]);
		const fl = FAN * PX + 2;
		cube(fan, [-8, CY - 0.25, segFront(i) + SEG_LEN - 1], [16, 0.5, fl], { up: 'fan', down: 'fan', north: 'spike', south: 'spike', east: 'spike', west: 'spike' }, [0, 0, 0], [0, CY, segFront(i) + SEG_LEN]);
		cube(fan, [-0.25, CY, segFront(i) + SEG_LEN - 1], [0.5, 7, fl - 1], { east: 'fan', west: 'fan', up: 'spike', down: 'spike', north: 'spike', south: 'spike' }, [28, 0, 0], [0, CY, segFront(i) + SEG_LEN]);
		cube(fan, [-0.25, CY - 4, segFront(i) + SEG_LEN - 1], [0.5, 4, fl - 3], { east: 'fan', west: 'fan', up: 'spike', down: 'spike', north: 'spike', south: 'spike' }, [-30, 0, 0], [0, CY, segFront(i) + SEG_LEN]);
	}
}

json(path.join(A, 'geo/charybdis.geo.json'), {
	format_version: '1.12.0',
	'minecraft:geometry': [{
		description: { identifier: 'geometry.charybdis', texture_width: TW, texture_height: TH, visible_bounds_width: 24, visible_bounds_height: 16, visible_bounds_offset: [0, 4, 0] },
		bones,
	}],
});
console.log(`charybdis geo: ${bones.length} bones, ${bones.reduce((n, b) => n + b.cubes.length, 0)} cubes, ${(HEAD_BACK + SEGMENT * SEGMENTS + FAN + HEAD_BACK).toFixed(1)} blocks long`);

// ------------------------------------------------------------------ animations
// rotations in degrees, bedrock convention. OPEN < 0 flares a lip outward (checked in game).
const OPEN = -1;
const anims = {};
function clip(name, length, loop, tracks) {
	const out = {};
	for (const [b, ch] of Object.entries(tracks)) {
		out[b] = {};
		for (const [k, frames] of Object.entries(ch)) {
			out[b][k] = {};
			for (const [t, v] of frames) out[b][k][(+t).toFixed(3)] = { vector: v.map(x => +x.toFixed(2)), easing: 'easeInOutSine' };
		}
	}
	anims['animation.charybdis.' + name] = Object.assign({ animation_length: length, bones: out }, loop ? { loop: true } : { loop: 'hold_on_last_frame' });
}
const lips = (frames) => { const t = {}; for (let k = 0; k < 8; k++) t['lip' + k] = { rotation: frames.map(([time, a]) => [time, [OPEN * a, 0, 0]]) }; return t; };
const merge = (...ts) => { const o = {}; for (const t of ts) for (const [b, ch] of Object.entries(t)) o[b] = Object.assign(o[b] || {}, ch); return o; };
const tendrils = (amp, period, phase = 0) => {
	const t = {};
	TENDRILS.forEach((_, i) => {
		for (let l = 0; l < 3; l++) {
			const f = [];
			for (let k = 0; k <= 4; k++) f.push([period * k / 4, [Math.sin(k / 4 * Math.PI * 2 + i * 0.9 + l * 0.7 + phase) * amp * (1 + l * 0.4), Math.cos(k / 4 * Math.PI * 2 + i) * amp * 0.4, 0]]);
			t[`tendril${i}_${l}`] = { rotation: f };
		}
	});
	return t;
};
const fins = (amp, period) => {
	const t = {};
	for (const [n, s] of [['flipper_l', 1], ['flipper_r', -1], ['pelvic_l', 1], ['pelvic_r', -1]]) {
		const a = n.startsWith('pelvic') ? amp * 0.6 : amp;
		t[n] = { rotation: [[0, [0, 0, 0]], [period / 2, [0, s * a * 0.3, s * -a]], [period, [0, 0, 0]]] };
	}
	for (let i = 1; i <= 4; i++) t['sail' + i] = { rotation: [[0, [0, 0, 0]], [period / 2, [-amp * 0.25, 0, 0]], [period, [0, 0, 0]]] };
	t.fan = { rotation: [[0, [amp * 0.6, 0, 0]], [period / 2, [-amp * 0.6, 0, 0]], [period, [amp * 0.6, 0, 0]]] };
	return t;
};
clip('swim', 2.0, true, merge(fins(18, 2.0), tendrils(14, 2.0)));
clip('idle', 3.0, true, merge(fins(7, 3.0), tendrils(8, 3.0)));
clip('maw_idle', 2.5, true, lips([[0, 2], [1.25, 10], [2.5, 2]]));
// the rise: lips sealed, then they open as she clears the pit (her roar is its own clip)
clip('rise', 4.4, false, merge(lips([[0, -6], [3.6, -6], [4.4, 25]]), { skull: { rotation: [[0, [0, 0, 0]], [4.4, [-8, 0, 0]]] } }, tendrils(20, 1.1)));
clip('roar', 2.0, false, merge(lips([[0, 10], [0.35, 72], [1.6, 70], [2.0, 12]]),
	{ skull: { rotation: [[0, [0, 0, 0]], [0.35, [-22, 0, 0]], [0.8, [-18, 4, 0]], [1.2, [-22, -4, 0]], [1.6, [-20, 0, 0]], [2.0, [0, 0, 0]]] } }, tendrils(30, 0.5)));
// bite: 14 ticks wind-up (rear back, maw wide), snap at 0.7 s, recover by 1.7 s (CharybdisBoss LUNGE_WINDUP / LUNGE_TICKS)
clip('bite', 1.7, false, merge(lips([[0, 5], [0.6, 62], [0.7, 66], [0.82, -8], [1.1, -4], [1.7, 4]]),
	{ skull: { rotation: [[0, [0, 0, 0]], [0.6, [-16, 0, 0]], [0.75, [8, 0, 0]], [1.0, [4, 0, 0]], [1.7, [0, 0, 0]]], position: [[0, [0, 0, 0]], [0.6, [0, 0, 2.5]], [0.75, [0, 0, -1.5]], [1.7, [0, 0, 0]]] } }));
// gulp: 1.5 s wind-up, then held wide, trembling, for the 5 s run (GULP_WINDUP / GULP_RUN); the spit is its own clip
const gulpLips = [[0, 4], [1.5, 82]]; for (let t = 1.7; t < 8.4; t += 0.2) gulpLips.push([t, 78 + ((Math.round(t * 5)) % 2) * 6]); gulpLips.push([8.5, 80]);
clip('gulp', 8.5, false, merge(lips(gulpLips), { skull: { rotation: [[0, [0, 0, 0]], [1.5, [-10, 0, 0]], [8.5, [-10, 0, 0]]] } }, tendrils(26, 0.6)));
clip('spit', 0.6, false, merge(lips([[0, 80], [0.12, 52], [0.3, 70], [0.6, 8]]), { skull: { rotation: [[0, [-10, 0, 0]], [0.12, [10, 0, 0]], [0.6, [0, 0, 0]]], position: [[0, [0, 0, 0]], [0.12, [0, 0, -2]], [0.6, [0, 0, 0]]] } }));
// jet: maw half open while the aim locks (0.6 s), widens, fires at 0.9 s (JET_WINDUP 18)
clip('jet', 1.5, false, merge(lips([[0, 4], [0.6, 34], [0.85, 46], [0.95, 28], [1.5, 6]]), { skull: { rotation: [[0, [0, 0, 0]], [0.85, [-4, 0, 0]], [0.95, [6, 0, 0]], [1.5, [0, 0, 0]]] } }));
clip('tail_slam', 2.0, false, { fan: { rotation: [[0, [0, 0, 0]], [0.9, [-35, 0, 0]], [1.1, [40, 0, 0]], [1.4, [-10, 0, 0]], [2.0, [0, 0, 0]]] } });
clip('summon', 2.0, false, merge(lips([[0, 4], [0.6, 55], [1.5, 55], [2.0, 6]]), tendrils(34, 0.7)));
clip('hurt', 0.4, false, { head: { rotation: [[0, [0, 0, 0]], [0.08, [-5, 3, 5]], [0.2, [2, -3, -4]], [0.4, [0, 0, 0]]] } });
clip('death', 5.0, false, merge(lips([[0, 20], [0.5, 70], [2.0, 32], [5.0, 26]]),
	{ skull: { rotation: [[0, [0, 0, 0]], [0.5, [-20, 0, 0]], [2.5, [16, 0, 10]], [5.0, [20, 0, 14]]] } },
	{ flipper_l: { rotation: [[0, [0, 0, 0]], [3, [0, 20, 30]]] }, flipper_r: { rotation: [[0, [0, 0, 0]], [3, [0, -20, -30]]] } }));
json(path.join(A, 'animations/charybdis.animation.json'), { format_version: '1.8.0', animations: anims });
// the Java side's timings
const javaClips = ['rise', 'bite', 'tail_slam', 'gulp', 'spit', 'jet', 'summon', 'roar', 'death', 'swim', 'idle', 'maw_idle', 'hurt'];
for (const c of javaClips) if (!anims['animation.charybdis.' + c]) throw new Error('missing clip ' + c);
console.log(`charybdis animations: ${Object.keys(anims).length} clips`);

// ------------------------------------------------------------------ textures (hand-drawn regions)
function sheet() { return { w: TW, h: TH, px: Buffer.alloc(TW * TH * 4) }; }
const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16), 255];
const mix = (a, b, k) => a.map((v, i) => Math.round(v + (b[i] - v) * k));
function put(img, x, y, c) { if (x < 0 || y < 0 || x >= img.w || y >= img.h) return; const i = (y * img.w + x) * 4; img.px[i] = c[0]; img.px[i + 1] = c[1]; img.px[i + 2] = c[2]; img.px[i + 3] = c[3] === undefined ? 255 : c[3]; }
function region(img, name, fn) { const [rx, ry, rw, rh] = R[name]; for (let y = 0; y < rh; y++) for (let x = 0; x < rw; x++) { const c = fn(x, y, rw, rh); if (c) put(img, rx + x, ry + y, c); } }

function paint(enraged) {
	const P = {
		deep: hex('#152d33'), dark: hex('#1d3d43'), mid: hex('#2b5a5d'), light: hex('#3f7975'), rim: hex('#5e9c90'),
		bellyA: hex('#b4c2ad'), bellyB: hex('#97a993'), bellyLine: hex('#5f7468'),
		ivory: hex('#ddd5b5'), bone: hex('#b9ad86'), tipDark: hex('#3a3a2e'), tooth: hex('#efe7c6'), toothBase: hex('#a8955f'),
		lip: hex('#5b2c33'), lipLight: hex('#7d4048'), throat: hex('#2a0c12'), throatDeep: hex('#0f0306'),
		plateA: hex('#2f4f52'), plateB: hex('#38605f'), seam: hex('#10232a'),
		eye: enraged ? hex('#ff3a3a') : hex('#b46cff'), eyeCore: enraged ? hex('#ffd2c4') : hex('#f2dcff'), pupil: hex('#22061c'),
		dot: enraged ? hex('#ff7a6a') : hex('#9fe8ff'), finA: hex('#244b50'), finB: hex('#386b6a'), ray: hex('#a7a383'),
	};
	const img = sheet();
	// scales: overlapping rounded scales, 8 x 6, rows offset by half; light rim on top, dark under-edge
	const scale = (x, y, base, lightC, darkC) => {
		const row = Math.floor(y / 6), off = (row % 2) * 4, sx = (x + off) % 8, sy = y % 6;
		if (sy === 5 || (sy === 4 && (sx === 0 || sx === 7))) return darkC;
		if (sy === 0 && sx > 1 && sx < 6) return lightC;
		if (sx === 0 && sy < 4) return mix(base, darkC, 0.5);
		return base;
	};
	region(img, 'back', (x, y, w) => {
		const ridge = Math.abs(x - w / 2 + 0.5);
		if (ridge < 3) return ridge < 1.2 ? P.deep : scale(x, y, P.dark, P.mid, P.deep);
		return scale(x, y, ridge < 12 ? P.dark : P.mid, P.light, P.deep);
	});
	region(img, 'side', (x, y, w, h) => {
		const k = y / h;
		if (Math.abs(y - 25) < 1 && x % 6 === 2) return P.dot; // the lateral line
		const base = k < 0.35 ? P.mid : k < 0.7 ? P.light : mix(P.light, P.bellyB, (k - 0.7) / 0.3);
		return scale(x, y, base, k < 0.7 ? P.rim : P.bellyA, k < 0.35 ? P.deep : P.dark);
	});
	region(img, 'belly', (x, y, w) => {
		if (y % 6 === 5) return P.bellyLine;
		if (y % 6 === 0) return P.bellyA;
		return Math.abs(x - w / 2) > w / 2 - 3 ? P.bellyLine : (y % 6 < 3 ? P.bellyA : P.bellyB);
	});
	region(img, 'ends', (x, y, w, h) => { const d = Math.hypot(x - w / 2, y - h / 2); return d % 5 < 1 ? P.deep : P.dark; });
	// head plates: big hexagonal plates with dark seams and a keel
	const hexPlate = (x, y, s) => {
		const row = Math.floor(y / s), off = (row % 2) * s / 2, px = (x + off) % s, py = y % s;
		const edge = px === 0 || py === 0 || (py === 1 && (px < 2 || px > s - 3));
		return edge ? P.seam : (py < 3 ? P.plateB : (py > s - 3 ? P.dark : P.plateA));
	};
	region(img, 'headTop', (x, y, w) => Math.abs(x - w / 2 + 0.5) < 1.5 ? (y % 4 === 0 ? P.seam : P.deep) : hexPlate(x, y, 10));
	region(img, 'headSide', (x, y, w, h) => { const c = hexPlate(x, y, 9); return y > h - 6 ? mix(c, P.bellyB, 0.5) : c; });
	region(img, 'plate', (x, y) => hexPlate(x, y, 8));
	region(img, 'jaw', (x, y) => (y % 5 === 4 ? P.bellyLine : (y % 5 < 2 ? P.bellyB : mix(P.bellyB, P.dark, 0.35))));
	region(img, 'lip', (x, y, w, h) => (x % 4 === 0 ? P.lip : (y < h / 2 ? P.lipLight : P.lip)));
	region(img, 'lipOut', (x, y) => scale(x, y, P.dark, P.mid, P.deep));
	region(img, 'gum', (x, y) => ((x + y) % 5 === 0 ? P.lipLight : P.lip));
	region(img, 'throat', (x, y, w, h) => {
		const d = Math.hypot(x - w / 2 + 0.5, y - h / 2 + 0.5) / (w / 2);
		if (d > 0.95) return P.lip;
		if (d < 0.28) return P.throatDeep;
		return Math.floor(d * 9) % 2 ? P.throat : mix(P.throat, P.lip, 0.4);
	});
	region(img, 'tooth', (x, y, w, h) => {
		const k = y / h; // the root at the top (v 0), the point at the bottom
		const c = k < 0.25 ? P.toothBase : mix(P.tooth, P.ivory, k);
		return x < 2 ? mix(c, P.toothBase, 0.35) : c;
	});
	region(img, 'spike', (x, y, w, h) => {
		const k = y / h;
		const c = k < 0.2 ? P.dark : k < 0.75 ? mix(P.bone, P.ivory, (k - 0.2) / 0.55) : mix(P.ivory, P.tipDark, (k - 0.75) / 0.25);
		return x < 2 ? mix(c, P.deep, 0.3) : c;
	});
	region(img, 'eye', (x, y) => {
		const d = Math.hypot(x - 3.5, y - 3.5);
		if (Math.abs(x - 3.5) < 0.8 && d < 3) return P.pupil;
		return d < 1.8 ? P.eyeCore : d < 3.6 ? P.eye : mix(P.eye, P.deep, 0.6);
	});
	region(img, 'tendril', (x, y, w, h) => { const k = y / h; const c = y % 5 === 0 ? P.deep : mix(P.dark, P.rim, k * 0.8); return x < 2 ? mix(c, P.deep, 0.4) : c; });
	// fins: dark membrane, pale rays fanning from the root (left edge), a ragged trailing edge cut out
	const fin = (x, y, w, h, base) => {
		const ray = (y + Math.floor(x * 0.25)) % 7 === 0;
		const edge = x > w - 4 - ((y * 7) % 5) && !ray;
		if (edge) return null;
		if (ray) return x < 2 ? P.bone : P.ray;
		return x > w - 8 ? mix(base, P.rim, 0.4) : base;
	};
	region(img, 'fin', (x, y, w, h) => fin(x, y, w, h, y % 14 < 7 ? P.finA : P.finB));
	region(img, 'fan', (x, y, w, h) => fin(y * 2, Math.floor(x / 2), h * 2, w / 2, P.finA) || null);
	return img;
}
function glow(enraged) {
	const img = sheet();
	const eye = enraged ? hex('#ff4a3a') : hex('#c48aff'), dot = enraged ? hex('#ff7a6a') : hex('#8fe6ff');
	region(img, 'eye', (x, y) => Math.hypot(x - 3.5, y - 3.5) < 3.6 && !(Math.abs(x - 3.5) < 0.8 && Math.hypot(x - 3.5, y - 3.5) < 3) ? eye : null);
	region(img, 'side', (x, y) => Math.abs(y - 25) < 1 && x % 6 === 2 ? dot : null);
	region(img, 'throat', (x, y, w, h) => { const d = Math.hypot(x - w / 2 + 0.5, y - h / 2 + 0.5) / (w / 2); return d < 0.28 ? (enraged ? hex('#8a1010') : hex('#3a1060')) : null; });
	return img;
}
const T = path.join(A, 'textures/entity');
fs.writeFileSync(path.join(T, 'charybdis.png'), encode(TW, TH, paint(false).px));
fs.writeFileSync(path.join(T, 'charybdis_enraged.png'), encode(TW, TH, paint(true).px));
fs.writeFileSync(path.join(T, 'charybdis_glowmask.png'), encode(TW, TH, glow(false).px));
fs.writeFileSync(path.join(T, 'charybdis_enraged_glowmask.png'), encode(TW, TH, glow(true).px));
console.log('charybdis textures: base, enraged, two glow masks');

// ------------------------------------------------------------------ the Abyssal Chanter skin: soldier_b re-dyed into violet robes
{
	const src = path.join(T, 'atlantis/soldier_b.png');
	const img = decode(src);
	const out = Buffer.from(img.px);
	for (let i = 0; i < out.length; i += 4) {
		const r = out[i], g = out[i + 1], b = out[i + 2], a = out[i + 3];
		if (a === 0) continue;
		const max = Math.max(r, g, b), min = Math.min(r, g, b), l = (max + min) / 2;
		const skin = r > g && g > b && r - b > 40 && r > 120; // keep warm skin / bronze
		if (skin) continue;
		// teals and greys become abyss violet, keeping their light
		out[i] = Math.min(255, Math.round(l * 0.75 + 20)); out[i + 1] = Math.round(l * 0.42); out[i + 2] = Math.min(255, Math.round(l * 1.05 + 30));
	}
	fs.writeFileSync(path.join(T, 'atlantis/abyssal_chanter.png'), encode(img.w, img.h, out));
	console.log('abyssal_chanter skin from soldier_b');
}

// ------------------------------------------------------------------ the ritual's blocks
{
	const B = path.join(A, 'textures/block/atlantis');
	const tile = (fn) => { const px = Buffer.alloc(16 * 16 * 4); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const c = fn(x, y); const i = (y * 16 + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = 255; } return encode(16, 16, px); };
	const dp = hex('#2c4a45'), dpd = hex('#1b302d'), vi = hex('#9a5cff'), vil = hex('#e6ccff'), ob = hex('#140c1f'), obl = hex('#2a1840'), gold = hex('#c9a640');
	const altarSide = (lit) => tile((x, y) => {
		if (y < 2 || y > 13) return (x + y) % 4 === 0 ? dpd : dp;
		if (x < 2 || x > 13) return gold;
		const d = Math.hypot(x - 7.5, y - 7.5);
		if (d < 2.2) return lit ? vil : obl;
		if (d < 4.2 && (Math.round(Math.atan2(y - 7.5, x - 7.5) * 4) % 2 === 0)) return lit ? vi : ob;
		return (x + y) % 3 === 0 ? dpd : dp;
	});
	const altarTop = (lit) => tile((x, y) => {
		const d = Math.hypot(x - 7.5, y - 7.5);
		if (d < 2.5) return lit ? vil : obl;
		if (d < 5.5) { const a = Math.atan2(y - 7.5, x - 7.5) + d * 0.7; return Math.round(a * 2) % 2 === 0 ? (lit ? vi : obl) : ob; }
		return x === 0 || y === 0 || x === 15 || y === 15 ? gold : dp;
	});
	fs.writeFileSync(path.join(B, 'tide_altar_side.png'), altarSide(true));
	fs.writeFileSync(path.join(B, 'tide_altar_side_dark.png'), altarSide(false));
	fs.writeFileSync(path.join(B, 'tide_altar_top.png'), altarTop(true));
	fs.writeFileSync(path.join(B, 'tide_altar_top_dark.png'), altarTop(false));
	fs.writeFileSync(path.join(B, 'maelstrom_heart.png'), tile((x, y) => {
		const d = Math.hypot(x - 7.5, y - 7.5), a = Math.atan2(y - 7.5, x - 7.5) + d * 0.55;
		if (d < 2) return vil;
		return Math.round(a * 3 / Math.PI) % 2 === 0 ? (d < 6 ? vi : obl) : ob;
	}));
	const M = path.join(A, 'models/block/atlantis');
	for (const lit of [true, false]) {
		const s = lit ? '' : '_dark';
		json(path.join(M, 'tide_altar' + s + '.json'), { parent: 'minecraft:block/cube_bottom_top', textures: { top: 'projecthero:block/atlantis/tide_altar_top' + s, bottom: 'projecthero:block/atlantis/tide_altar_side' + s, side: 'projecthero:block/atlantis/tide_altar_side' + s } });
	}
	json(path.join(M, 'maelstrom_heart.json'), { parent: 'minecraft:block/cube_all', textures: { all: 'projecthero:block/atlantis/maelstrom_heart' } });
	json(path.join(A, 'blockstates/tide_altar.json'), { variants: { 'lit=true': { model: 'projecthero:block/atlantis/tide_altar' }, 'lit=false': { model: 'projecthero:block/atlantis/tide_altar_dark' } } });
	json(path.join(A, 'blockstates/maelstrom_heart.json'), { variants: { '': { model: 'projecthero:block/atlantis/maelstrom_heart' } } });
	json(path.join(A, 'models/item/tide_altar.json'), { parent: 'projecthero:block/atlantis/tide_altar' });
	json(path.join(A, 'models/item/maelstrom_heart.json'), { parent: 'projecthero:block/atlantis/maelstrom_heart' });
	console.log('tide altar + maelstrom heart block art');
}
