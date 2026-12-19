// v0.18.7 POWER RANGERS DINO CHARGE ZORDS: GeckoLib game assets (geo + animation + texture + glowmask), painted
// procedurally (original paint, nothing copied). Five Zords and the Dino Charge Megazord:
//   trex_zord (red), para_zord (black, flies), stego_zord (blue), raptor_zord (green), tricera_zord (pink),
//   dino_megazord (20-block mecha knight: T-Rex body, chest T-Rex head, Stego shield, Para/Raptor pads, Tricera knees).
//
// Usage (from the repo root):
//   node scratchpad/gen_dino_zords_v0187.js [--only trex,para,stego,raptor,tricera,mega] [--no-previews] [--out <dir>]
// Writes src/main/resources/assets/projecthero/{geo,animations,textures/entity}/dinocharge/<id>.*; then renders concept
// sheets (front / three-quarter / side / back / action + animation frames + a lineup at true scale) FROM the written
// files into --out (default: the session scratch dir zord_concepts), and prints the locator positions.
//
// Conventions (Bedrock geo / GeckoLib, shared with lib_concept_models.js): +Y up, the model faces -Z, the entity's
// RIGHT side is -X. Rotation X > 0 tips a bone's top forward (a hanging limb's free end swings BACK, a forward-pointing
// jaw opens downward); rotation Z > 0 swings a hanging limb toward -X (the right); rotation Y > 0 turns +Z toward +X.
// Pose rotations are ADDED to a bone's rest rotation. Built at TRUE scale: 16 model px = 1 block, model_scale 1.
// Glow: GeckoLib's AutoGlowingTexture uses the glowmask as a mask (white, alpha 255) and takes the BASE texture's colour,
// so glowing texels are painted bright in the base texture.
'use strict';
const path = require('path');
const fs = require('fs');
const L = require('./lib_concept_models.js');
const A = require('./lib_geckogen_anim.js');
const { Model, mix, mul, fbm, vnoise, hash3, clamp, smooth, vadd, vsub, vsc, vlen, vnorm, mv3, affApply } = L;

const args = process.argv.slice(2);
const REPO = path.join(__dirname, '..');
const oi = args.indexOf('--only');
const ONLY = oi >= 0 ? args[oi + 1].split(',') : null;
const WANT = n => !ONLY || ONLY.includes(n);
const outI = args.indexOf('--out');
const OUT = outI >= 0 ? args[outI + 1] : 'C:/Users/ethan/AppData/Local/Temp/claude/s/341045032793/scratchpad/zord_concepts';
const PREVIEWS = !args.includes('--no-previews');
const RES = path.join(REPO, 'src/main/resources/assets/projecthero');
const DEGR = Math.PI / 180;

// ================================================================ palettes
const PAL = {
	red: { main: [216, 32, 42], glow: [255, 92, 70], gem: [255, 46, 40] },
	black: { main: [58, 58, 66], glow: [200, 208, 224], gem: [214, 224, 240] },
	blue: { main: [42, 98, 216], glow: [96, 176, 255], gem: [60, 140, 255] },
	green: { main: [47, 174, 58], glow: [120, 255, 128], gem: [60, 236, 84] },
	pink: { main: [232, 96, 168], glow: [255, 146, 214], gem: [255, 98, 194] },
};
const MAT = {
	gun: [72, 76, 88], gunD: [38, 40, 48], silver: [196, 202, 214], gold: [230, 182, 60], tooth: [236, 234, 224],
	claw: [178, 184, 196], visor: [20, 22, 30], mouthIn: [64, 16, 20], black: [44, 44, 52], piston: [214, 218, 226],
};
const EYE = [255, 210, 64];
const WHITE = [255, 255, 255];
const EDGE = [214, 236, 255];
const FACE_SEED = { north: 11, south: 23, east: 37, west: 41, up: 53, down: 67 };
const METALS = new Set(['silver', 'gold', 'claw', 'tooth', 'piston']);

// ================================================================ painter
function shader(M) {
	return (c, f, s, t, p, info) => {
		const pal = PAL[c.pal || M.palKey];
		const tx = 1 / info.D, fw = info.fw, fh = info.fh, u = s * fw, v = t * fh, e = info.ePx;
		const side = f !== 'up' && f !== 'down';
		const tg = c.tag ? c.tag.split(' ') : [];
		const T = n => tg.includes(n);
		const sd = (c.seed || 0) * 31 + FACE_SEED[f];
		const glowOut = col => [col.map(x => clamp(x)), 255, WHITE, 255];
		switch (c.mat) {
			case 'glow': {
				const k = clamp(1 - e / Math.max(1, Math.min(fw, fh) * 0.5), 0, 1);
				return glowOut(mix(pal.glow, WHITE, 0.15 + 0.55 * k));
			}
			case 'eye': {
				const d = Math.max(Math.abs(s - 0.5), Math.abs(t - 0.5)) * 2;
				return glowOut(mix([255, 250, 214], EYE, smooth(0.15, 0.95, d)));
			}
			case 'gem': {
				const fa = Math.abs(s - 0.5) + Math.abs(t - 0.5);
				let col = mix(WHITE, pal.gem, 0.3 + 0.7 * clamp(fa * 1.2, 0, 1));
				if (Math.abs(s - t) < 0.07 || Math.abs(s + t - 1) < 0.07) col = mix(col, WHITE, 0.45);
				if (e < tx * 0.9 && fw > 2 && fh > 2) col = mul(pal.gem, 0.75);
				return glowOut(col);
			}
			case 'mouthGlow': {
				const d = Math.max(Math.abs(s - 0.5), Math.abs(t - 0.5)) * 2;
				let col = mix(WHITE, pal.glow, 0.25 + 0.75 * d);
				const q = ((v % 4) + 4) % 4;
				if (q < tx) col = mul(col, 0.7);
				return glowOut(col);
			}
			case 'edge': {
				const k = clamp(1 - e / Math.max(0.6, Math.min(fw, fh) * 0.5), 0, 1);
				return glowOut(mix(EDGE, WHITE, 0.3 + 0.5 * k));
			}
			case 'fin': { // Para's energy fins: dark smoked panels with glowing ribs
				let col = mul(MAT.black, 0.9 + 0.2 * fbm(p[0] * 0.2, p[1] * 0.2, p[2] * 0.2, 2));
				if (f === 'up' || f === 'down') {
					const q = (((p[2] + 1000) % 6) + 6) % 6;
					if (q < tx * 1.0 && e > tx * 1.5) return glowOut(mix(pal.glow, WHITE, 0.3));
					if (q < tx * 2.0 && e > tx * 1.5) col = mul(col, 0.6);
					if (f === 'down') col = mul(col, 0.7);
				}
				if (e < tx) return glowOut(mix(pal.glow, WHITE, 0.2));
				if (e < tx * 2) col = mix(col, MAT.silver, 0.35);
				return [col, 255, null];
			}
		}
		let base;
		if (c.mat === 'arm') base = pal.main;
		else if (c.mat === 'armD') base = mul(pal.main, c.pal === 'black' || (!c.pal && M.palKey === 'black') ? 0.7 : 0.62);
		else if (c.mat === 'armL') base = mix(pal.main, WHITE, 0.2);
		else base = MAT[c.mat] || [255, 0, 255];
		const armour = /^arm/.test(c.mat);
		const metal = METALS.has(c.mat);
		const n = fbm(p[0] * 0.13 + (c.seed || 0) * 7.1, p[1] * 0.13, p[2] * 0.13, 3);
		let col = mul(base, 0.9 + 0.2 * n);
		if (metal) { // brushed streaks + a soft specular band
			col = mul(col, 0.93 + 0.12 * vnoise(u * 0.35 + sd, v * 2.6, sd));
			if (side) col = mix(col, WHITE, 0.22 * Math.max(0, 1 - Math.abs(t - 0.3) * 3.2));
		}
		if (c.mat === 'tooth' || c.mat === 'claw') { const k = c.tipY != null ? 0 : t; col = mix(col, mul(col, 0.62), side ? (c.mat === 'tooth' ? 1 - k : k) * 0.4 : 0); }
		col = f === 'up' ? mul(col, 1.12) : f === 'down' ? mul(col, 0.6) : mul(col, 1.05 - 0.17 * t);
		const big = fw > 6 * tx && fh > 6 * tx;
		// grime toward the bottom of side faces
		if (side && armour) col = mul(col, 1 - 0.14 * smooth(0.55, 1, t) * (0.6 + 0.4 * fbm(p[0] * 0.4, p[1] * 0.4, p[2] * 0.4, 2)));
		if (T('panel') && fw > 10 && fh > 10) {
			if (e >= 3 * tx && e < 4 * tx) col = mul(col, 0.55);
			else if (e >= 4 * tx && e < 5 * tx) col = mix(col, WHITE, 0.12);
			const h = hash3(c.seed || 0, FACE_SEED[f], 5);
			if (fw > 16 && e > 4 * tx) {
				const sp = fh * (0.36 + 0.28 * h);
				if (Math.abs(v - sp) < tx * 0.5) col = mul(col, 0.58);
				else if (Math.abs(v - sp - tx) < tx * 0.5) col = mix(col, WHITE, 0.1);
			}
			if (fh > 16 && fw > 22 && e > 4 * tx) {
				const sp = fw * (0.3 + 0.4 * hash3(c.seed || 0, FACE_SEED[f], 9));
				if (Math.abs(u - sp) < tx * 0.5 && v > fh * 0.5) col = mul(col, 0.58);
			}
		}
		if (T('rivet') && big) {
			const along = (Math.min(v, fh - v) < Math.min(u, fw - u)) ? u : v;
			const per = 5;
			const q = ((along % per) + per) % per;
			if (Math.abs(e - 2 * tx) < tx * 0.55 && q < tx * 1.01 && e < Math.min(fw, fh) / 2 - tx) col = mix(MAT.silver, WHITE, 0.2);
		}
		if (T('rib') && side) {
			const q = (((p[1] + 1000) % 3) + 3) % 3;
			if (q < tx) col = mul(col, 0.5); else if (q < 2 * tx) col = mix(col, WHITE, 0.14);
		}
		if (T('vrib') && side) {
			const q = (((u + 1000) % 3) + 3) % 3;
			if (q < tx) col = mul(col, 0.52); else if (q < 2 * tx) col = mix(col, WHITE, 0.12);
		}
		if (T('stripe') && f === 'up' && fw > 5) {
			const x = Math.abs(u - fw / 2);
			if (x < Math.max(tx, fw * 0.1)) col = mix(MAT.silver, WHITE, 0.15);
			else if (x < Math.max(tx, fw * 0.1) + tx) col = mul(col, 0.55);
		}
		if (T('fuller') && side && fh > 4) {
			if (Math.abs(v - fh / 2) < fh * 0.14) col = mul(col, 0.74);
			else if (Math.abs(v - fh / 2) < fh * 0.14 + tx) col = mix(col, WHITE, 0.3);
		}
		if (T('chev') && side && fw > 8 && fh > 8) {
			const x = Math.abs(u - fw / 2), q = (((v - x * 0.7) % 6) + 6) % 6;
			if (q < tx) col = mul(col, 0.55); else if (q < 2 * tx) col = mix(col, WHITE, 0.14);
		}
		let g = null;
		if (T('seam') && side && fh >= 8 && fw >= 8 && e > 3 * tx) {
			const d = Math.abs(v - fh * 0.5);
			if (d < tx * 0.5) g = mix(pal.glow, WHITE, 0.25);
			else if (d < tx * 1.5) col = mul(col, 0.4);
		}
		if (T('vseam') && side && fh >= 8 && fw >= 6 && e > 3 * tx) {
			const d = Math.abs(u - fw * 0.5);
			if (d < tx * 0.5) g = mix(pal.glow, WHITE, 0.25);
			else if (d < tx * 1.5) col = mul(col, 0.4);
		}
		if (T('vent') && side && fw >= 6 && fh >= 5 && e > 2 * tx) {
			const q = (((u + 1000) % 3) + 3) % 3;
			if (v > fh * 0.25 && v < fh * 0.75) { if (q < tx) g = mix(pal.glow, WHITE, 0.15); else col = mul(col, 0.35); }
		}
		if (g) return glowOut(g);
		// wear: chipped edges + scratches (armour only)
		if (armour) {
			if (e < 2.5 * tx && hash3(Math.floor(u / tx), Math.floor(v / tx), sd) > 0.94) col = [150, 154, 164];
			const cx = Math.floor(u / 6), cy = Math.floor(v / 6);
			if (big && hash3(cx, cy, sd + 3) > 0.84) {
				const q = (((u - v * 0.6) % 6) + 6) % 6;
				if (q < tx * 0.8 && hash3(cx, cy, sd + 4) > 0.3) col = mix(col, WHITE, 0.16);
			}
		}
		// bevel: bright worn rim, then a dark seam
		if (fw > 2.5 * tx && fh > 2.5 * tx) {
			if (e < tx) col = mix(col, WHITE, metal ? 0.3 : 0.24);
			else if (e < 2 * tx && (armour || c.mat === 'gun')) col = mul(col, 0.72);
		}
		return [col, 255, null];
	};
}

// ================================================================ build helpers
function mk(id, palKey, TW, D) { const M = new Model(id, { TW, D }); M.palKey = palKey; M.k = 1 / 16; M.MODEL_SCALE = 1; return M; }
let SEED = 1;
// box with extras: o = { tag, pal, rot, pivot }
function B(M, b, x0, y0, z0, x1, y1, z1, mat, tag, o = {}) {
	const c = M.box(b, x0, y0, z0, x1, y1, z1, mat, { tag: tag || null, rot: o.rot || null, pivot: o.pivot || null, seed: SEED++ });
	if (o.pal) c.pal = o.pal;
	return c;
}
function C(M, b, ctr, size, mat, tag, o = {}) {
	if (o.rot && !o.pivot) o = Object.assign({}, o, { pivot: ctr.slice() });
	return B(M, b, ctr[0] - size[0] / 2, ctr[1] - size[1] / 2, ctr[2] - size[2] / 2, ctr[0] + size[0] / 2, ctr[1] + size[1] / 2, ctr[2] + size[2] / 2, mat, tag, o);
}
// an oriented prism from a to z, cross-section w ([w, d] or number)
function seg(M, b, a, z, w, mat, tag, o = {}) {
	const dir = vsub(z, a), len = vlen(dir);
	const c = M.stick(b, a, dir, len, w, mat, { tag: tag || null, seed: SEED++ });
	if (o.pal) c.pal = o.pal;
	return c;
}
// a tapered chain (horn / claw / spike) through pts with widths
function taper(M, b, pts, ws, mat, tag, o = {}) {
	const out = [];
	for (let i = 0; i < pts.length - 1; i++) {
		const a = pts[i], z = pts[i + 1];
		const d = vnorm(vsub(z, a));
		const st = i > 0 ? vsub(a, vsc(d, 0.4)) : a;
		out.push(seg(M, b, st, z, ws[Math.min(i, ws.length - 1)], mat, tag, o));
	}
	return out;
}
const SIDES = [[1, 'left'], [-1, 'right']];
// an Energem crystal set in a gold bezel, facing the given axis ('up' or 'front' or 'side')
function gem(M, b, ctr, r, facing, pal) {
	const o = pal ? { pal } : {};
	if (facing === 'up') {
		B(M, b, ctr[0] - r - 1, ctr[1] - 1.5, ctr[2] - r - 1, ctr[0] + r + 1, ctr[1], ctr[2] + r + 1, 'gold', '', o);
		C(M, b, [ctr[0], ctr[1] + r * 0.35, ctr[2]], [r * 1.4, r * 1.4, r * 1.4], 'gem', '', Object.assign({ rot: [0, 45, 0] }, o));
	} else if (facing === 'front') {
		B(M, b, ctr[0] - r - 1, ctr[1] - r - 1, ctr[2], ctr[0] + r + 1, ctr[1] + r + 1, ctr[2] + 1.5, 'gold', '', o);
		C(M, b, [ctr[0], ctr[1], ctr[2] - r * 0.3], [r * 1.4, r * 1.4, r * 1.2], 'gem', '', Object.assign({ rot: [0, 0, 45] }, o));
	} else {
		const s = Math.sign(facing);
		B(M, b, ctr[0] - (s > 0 ? 1.5 : 0), ctr[1] - r - 1, ctr[2] - r - 1, ctr[0] + (s > 0 ? 0 : 1.5), ctr[1] + r + 1, ctr[2] + r + 1, 'gold', '', o);
		C(M, b, [ctr[0] + s * r * 0.3, ctr[1], ctr[2]], [r * 1.2, r * 1.4, r * 1.4], 'gem', '', Object.assign({ rot: [45, 0, 0] }, o));
	}
}
// a row of teeth: from z0 to z1 at x, hanging from y downward (dir -1) or rising (dir +1)
function teeth(M, b, x, y, z0, z1, h, dir, w = 1.6, step = 3.2) {
	const n = Math.max(1, Math.round(Math.abs(z1 - z0) / step));
	for (let i = 0; i <= n; i++) {
		const z = z0 + (z1 - z0) * i / n;
		const hh = h * (0.75 + 0.25 * Math.sin(i * 1.7));
		const c = B(M, b, x - w / 2, dir < 0 ? y - hh : y, z - w / 2, x + w / 2, dir < 0 ? y : y + hh, z + w / 2, 'tooth');
		if (dir > 0) c.tipY = 1;
	}
}
function teethX(M, b, x0, x1, y, z, h, dir, w = 1.6, step = 3.2) {
	const n = Math.max(1, Math.round(Math.abs(x1 - x0) / step));
	for (let i = 0; i <= n; i++) {
		const x = x0 + (x1 - x0) * i / n;
		const hh = h * (0.8 + 0.2 * Math.cos(i * 2.1));
		B(M, b, x - w / 2, dir < 0 ? y - hh : y, z - w / 2, x + w / 2, dir < 0 ? y : y + hh, z + w / 2, 'tooth');
	}
}
// move / scale every coordinate of a model: q -> (q - origin) * f
function transformModel(M, origin, f) {
	const T = q => [(q[0] - origin[0]) * f, (q[1] - origin[1]) * f, (q[2] - origin[2]) * f];
	for (const b of M.bones) b.pivot = T(b.pivot);
	for (const c of M.cubes()) { c.from = T(c.from); c.to = T(c.to); if (c.pivot) c.pivot = T(c.pivot); }
}
const isSole = c => !!(c.tag && c.tag.split(' ').includes('sole'));
// finalise: optional uniform scale about the ground centre, put the soles on y = 0
function finalise(M, scale) {
	if (scale && scale !== 1) transformModel(M, [0, 0, 0], scale);
	const W = M.world({});
	const lo = M.bounds(W, isSole).lo[1];
	transformModel(M, [0, lo, 0], 1);
	const bb = M.bounds(M.world({}));
	M.dims = { len: (bb.hi[2] - bb.lo[2]) / 16, wid: (bb.hi[0] - bb.lo[0]) / 16, h: bb.hi[1] / 16, zlo: bb.lo[2] / 16, zhi: bb.hi[2] / 16 };
	M.heightBlocks = M.dims.h;
	return M;
}

// ================================================================ shared biped / quadruped leg + tail builders
// Biped leg: hip -> knee -> ankle, foot on the ground. bones leg_<n> (thigh, child of root), leg_<n>_lower, foot_<n>.
function bipedLeg(M, s, n, J, o = {}) {
	const hip = [s * J.hipX, J.hipY, J.hipZ], knee = [s * J.kneeX, J.kneeY, J.kneeZ], ank = [s * J.ankX, J.ankY, J.ankZ];
	const th = M.bone(`leg_${n}`, 'root', hip);
	const lo = M.bone(`leg_${n}_lower`, `leg_${n}`, knee);
	const ft = M.bone(`foot_${n}`, `leg_${n}_lower`, ank);
	const tw = J.thighW;
	// thigh: a big armoured drumstick around the hip + the strut to the knee
	B(M, th, s * (J.hipX - tw[0] / 2), J.hipY - tw[1] * 0.62, J.hipZ - tw[2] * 0.55, s * (J.hipX + tw[0] / 2), J.hipY + tw[1] * 0.38, J.hipZ + tw[2] * 0.45, 'arm', 'panel seam rivet');
	B(M, th, s * (J.hipX + tw[0] / 2), J.hipY - tw[1] * 0.5, J.hipZ - tw[2] * 0.4, s * (J.hipX + tw[0] / 2 + 1.5), J.hipY + tw[1] * 0.3, J.hipZ + tw[2] * 0.32, 'armL', 'panel');
	C(M, th, [s * (J.hipX + tw[0] / 2 + 1.9), J.hipY - tw[1] * 0.1, J.hipZ], [1, tw[1] * 0.25, tw[1] * 0.25], 'gold', '', { rot: [45, 0, 0] });
	seg(M, th, hip, knee, J.strutW, 'gun', 'rib');
	// knee joint
	C(M, lo, knee, [J.strutW[0] + 2, J.strutW[0] * 0.8, J.strutW[0] * 0.8], 'gunD', 'vrib');
	C(M, lo, [knee[0], knee[1] + 1, knee[2] - J.strutW[0] * 0.4], [J.strutW[0] * 0.9, J.strutW[0] * 0.9, 3], 'armD', '');
	// shin: strut + front armour + piston
	seg(M, lo, knee, ank, J.shinW, 'gun', 'rib');
	const fwd = [0, 0, -J.shinW[1] * 0.45];
	seg(M, lo, vadd(vadd(knee, fwd), [0, -2, 0]), vadd(vadd(ank, fwd), [0, 3, 0]), [J.shinW[0] + 1.5, J.shinW[1] * 0.45], 'arm', 'vseam');
	seg(M, lo, vadd(knee, [s * (J.shinW[0] * 0.5 + 1), -3, J.shinW[1] * 0.4]), vadd(ank, [s * (J.shinW[0] * 0.5 + 1), 3, J.shinW[1] * 0.3]), [1.6, 1.6], 'piston');
	// foot
	const F = J.foot;
	C(M, ft, ank, [J.shinW[0] + 1, J.shinW[0] * 0.9, J.shinW[0] * 0.9], 'gunD', 'vrib');
	B(M, ft, s * (J.ankX - F.w / 2), 0, F.z0, s * (J.ankX + F.w / 2), F.sole, F.z1, 'gunD', 'sole');
	B(M, ft, s * (J.ankX - F.w / 2 + 1), F.sole, F.z0 + 1.5, s * (J.ankX + F.w / 2 - 1), F.sole + F.top, F.z1 - 3, 'arm', 'panel');
	seg(M, ft, ank, [s * J.ankX, F.sole + F.top * 0.6, F.z0 + (F.z1 - F.z0) * 0.3], [J.shinW[0] * 0.85, J.shinW[1] * 0.7], 'arm', '');
	const nT = F.toes || 3, tw2 = F.w / nT;
	for (let i = 0; i < nT; i++) {
		const x = s * (J.ankX - F.w / 2 + tw2 * (i + 0.5));
		const len = F.toeLen * (i === Math.floor(nT / 2) ? 1.15 : 0.9);
		B(M, ft, x - tw2 * 0.4, 0, F.z0 - len, x + tw2 * 0.4, F.sole + F.top * 0.75, F.z0 + 1, 'arm', '');
		B(M, ft, x - tw2 * 0.42, 0, F.z0 - len, x + tw2 * 0.42, F.sole * 0.8, F.z0, 'gunD', 'sole');
		if (F.claw) taper(M, ft, [[x, F.sole + F.top * 0.5, F.z0 - len + 0.5], [x, F.sole * 0.6, F.z0 - len - F.claw * 0.6], [x, 0, F.z0 - len - F.claw]], [tw2 * 0.45, tw2 * 0.3], 'claw', '');
		if (F.hoof) B(M, ft, x - tw2 * 0.44, 0, F.z0 - len - 1.5, x + tw2 * 0.44, F.sole + 1.5, F.z0 - len + 1, 'silver', 'sole');
	}
	if (F.spur) B(M, ft, s * (J.ankX - 2), 0, F.z1, s * (J.ankX + 2), F.sole * 0.8, F.z1 + F.spur, 'gun', 'sole');
	return { th, lo, ft };
}
// tail chain: segs = [[z0, z1, halfW, y0, y1], ...] along +Z; bones tail, tail2, tail3; o.fins adds silver dorsal fins
function tailChain(M, parent, segs, o = {}) {
	const names = ['tail', 'tail2', 'tail3'];
	let par = parent; const bones = [];
	segs.forEach((sg, i) => {
		const [z0, z1, hw, y0, y1] = sg;
		const b = M.bone(names[i], par, [0, (y0 + y1) / 2, z0]);
		B(M, b, -hw, y0, z0 - 0.5, hw, y1, z1, 'arm', i === 0 ? 'panel seam' : 'panel');
		B(M, b, -hw * 0.72, y1, z0, hw * 0.72, y1 + 2, z1 - 1, 'armD', 'stripe');
		B(M, b, -hw * 0.75, y0 - 1.5, z0 + 0.5, hw * 0.75, y0 + 0.5, z1 - 0.5, 'gun', 'rib');
		for (const s of [1, -1]) B(M, b, s * hw, y0 + (y1 - y0) * 0.25, z0 + 1, s * (hw + 1.2), y1 - (y1 - y0) * 0.25, z1 - 1, 'gun', 'vent');
		if (o.fins !== false) C(M, b, [0, y1 + 2.5, (z0 + z1) / 2], [1.4, (z1 - z0) * 0.32, (z1 - z0) * 0.32], 'silver', '', { rot: [45, 0, 0] });
		bones.push(b); par = b.name;
	});
	return bones;
}

// ================================================================ T-REX ZORD (red)
function buildTrex() {
	const M = mk('trex_zord', 'red', 512, 1);
	const root = M.bone('root', null, [0, 0, 0]);
	const body = M.bone('body', 'root', [0, 64, 8]);
	// torso, layered plates
	B(M, body, -15, 50, -6, 15, 78, 24, 'arm', 'panel rivet');
	B(M, body, -17, 52, -34, 17, 84, -4, 'arm', 'panel seam');
	B(M, body, -14, 56, -46, 14, 88, -32, 'arm', 'panel');
	B(M, body, -13, 47, -40, 13, 53, 18, 'gun', 'rib');
	B(M, body, -12, 84, -40, 12, 88, 20, 'armD', 'stripe');
	B(M, body, -10, 78, -4, 10, 82, 22, 'armD', '');
	for (const s of [1, -1]) {
		B(M, body, s * 17, 56, -30, s * 19, 80, -8, 'armL', 'panel rivet');
		B(M, body, s * 15, 54, -2, s * 17, 72, 20, 'gun', 'vent');
		B(M, body, s * 14, 60, -46, s * 15.5, 84, -34, 'silver', 'panel');
		// gold flank trim
		B(M, body, s * 17.5, 80, -32, s * 18.5, 82, -6, 'gold', '');
	}
	// chest silver ribs (the T-Rex's "ribcage" bars)
	for (let i = 0; i < 4; i++) B(M, body, -12, 58 + i * 7, -47.5, 12, 61 + i * 7, -45.5, 'silver', '');
	// dorsal spine fins
	for (let i = 0; i < 7; i++) { const z = -38 + i * 9.5, h = 7 - Math.abs(i - 2.5) * 0.9; C(M, body, [0, 89, z], [1.6, h, h], i % 2 ? 'silver' : 'gold', '', { rot: [45, 0, 0] }); }
	// saddle cockpit on the back behind the neck
	B(M, body, -7, 88, -28, 7, 91, -12, 'gunD', 'vrib');
	B(M, body, -7, 91, -13, 7, 97, -10, 'gun', 'panel');
	for (const s of [1, -1]) B(M, body, s * 7, 88, -28, s * 8.5, 93, -10, 'gold', '');
	M.bone('seat', 'body', [0, 91, -20]);
	// neck
	const neck = M.bone('neck', 'body', [0, 84, -40]);
	B(M, neck, -11, 78, -58, 11, 100, -38, 'arm', 'panel seam');
	B(M, neck, -9, 74, -56, 9, 80, -40, 'gun', 'rib');
	B(M, neck, -8, 100, -56, 8, 103, -40, 'armD', 'stripe');
	for (const s of [1, -1]) B(M, neck, s * 11, 82, -54, s * 12.5, 96, -42, 'gun', 'vent');
	// head
	const head = M.bone('head', 'neck', [0, 96, -54]);
	B(M, head, -13, 92, -82, 13, 112, -52, 'arm', 'panel rivet');
	B(M, head, -11, 91, -94, 11, 105, -80, 'arm', 'panel');
	B(M, head, -8, 105, -92, 8, 108, -64, 'armD', 'stripe');
	B(M, head, -9, 94, -96, 9, 103, -93.5, 'silver', 'panel');
	for (const s of [1, -1]) {
		B(M, head, s * 8, 108, -82, s * 14, 113, -66, 'armD', '');
		B(M, head, s * 12, 99.5, -80, s * 14, 106.5, -69, 'gunD', '');
		B(M, head, s * 13.4, 101, -78.5, s * 14.4, 105, -71, 'eye', '');
		B(M, head, s * 11, 92, -92, s * 12, 100, -80, 'silver', '');
		B(M, head, s * 13, 93, -68, s * 14, 100, -54, 'silver', 'vrib');
		taper(M, head, [[s * 9, 110, -56], [s * 11, 115, -48], [s * 12, 117, -42]], [3.4, 2.2], 'silver', '');
		teeth(M, head, s * 10.4, 91, -91, -60, 4, -1, 1.6, 3.3);
	}
	teethX(M, head, -8, 8, 91, -92.5, 4.2, -1, 1.7, 3.2);
	B(M, head, -10, 90.5, -90, 10, 92, -56, 'mouthIn', '');
	B(M, head, -6, 88, -58, 6, 94, -55, 'glow', '');
	gem(M, head, [0, 112.5, -72], 3, 'up');
	const jaw = M.bone('jaw', 'head', [0, 92, -56]);
	B(M, jaw, -9.6, 82, -91, 9.6, 90, -56, 'arm', 'panel');
	B(M, jaw, -8, 80, -88, 8, 82, -58, 'gun', 'rib');
	B(M, jaw, -7.6, 89, -89, 7.6, 90.2, -58, 'mouthIn', '');
	B(M, jaw, -9.8, 82, -93, 9.8, 89, -91, 'silver', '');
	for (const s of [1, -1]) teeth(M, jaw, s * 7.6, 90, -89, -62, 3.6, 1, 1.5, 3.3);
	M.bone('mouth', 'head', [0, 92, -96]);
	// little arms
	for (const [s, n] of SIDES) {
		const arm = M.bone(`arm_${n}`, 'body', [s * 14, 72, -40]);
		B(M, arm, s * 12, 67, -45, s * 18, 76, -35, 'armD', 'panel');
		seg(M, arm, [s * 16, 70, -40], [s * 18, 62, -46], [5, 5], 'gun', 'rib');
		seg(M, arm, [s * 18, 62.5, -45.5], [s * 17, 59, -56], [4.5, 4.5], 'arm', '');
		for (const dx of [-1.3, 1.3]) taper(M, arm, [[s * 17 + dx, 59.5, -55.5], [s * 17 + dx, 56, -59], [s * 17 + dx, 54, -58]], [1.6, 1.1], 'claw', '');
	}
	// legs
	const J = { hipX: 15, hipY: 64, hipZ: 8, kneeX: 17, kneeY: 38, kneeZ: -6, ankX: 16, ankY: 14, ankZ: 12, thighW: [14, 26, 24], strutW: [11, 13], shinW: [9, 10],
		foot: { w: 15, z0: -14, z1: 18, sole: 5, top: 5, toes: 3, toeLen: 9, claw: 6, spur: 5 } };
	for (const [s, n] of SIDES) bipedLeg(M, s, n, J);
	tailChain(M, 'body', [[22, 36, 12, 62, 84], [36, 50, 9, 63, 80], [50, 62, 6, 65, 77]]);
	B(M, M.B.tail3, -3, 67, 62, 3, 75, 68, 'silver', '');
	return finalise(M, 0.94);
}

// ================================================================ animation helpers
const KEYS = {}; // per-model key sets (used by the previews)
function mkAnim(M, id) {
	const an = new A.AnimSet(M, id, { neverKey: [], feet: isSole, transition: 0, knees: c => /^(leg_\w+_lower|foot_)/.test(c.bone) });
	an.sclip = (name, lenS, loop, keys, opts = {}) => {
		const len = Math.round(lenS * 20);
		const strip = p => { const o = {}; for (const k of Object.keys(p)) if (k.startsWith('$') || M.B[k]) o[k] = p[k]; return o; };
		const fr = keys.map(([s, p, e]) => [Math.round(s * 20 * 100) / 100, strip(p), e || (loop ? 'linear' : 'easeinoutsine')]);
		fr[0][2] = null;
		if (loop && fr[fr.length - 1][0] < len) fr.push([len, fr[0][1], fr.length > 1 ? fr[1][2] : 'linear']);
		return an.clip(name, len, loop ? true : false, fr, opts);
	};
	return an;
}
const P = A.addPose;
const lerpPose = (a, b, k) => { const o = {}; for (const n of new Set([...Object.keys(a), ...Object.keys(b)])) { if (n.startsWith('$')) continue; const va = A.normPose({ x: a[n] || 0 }).x, vb = A.normPose({ x: b[n] || 0 }).x; o[n] = va.map((v, i) => v + (vb[i] - v) * k); } return o; };
// a cyclic clip sampled K times from fn(phase 0..2pi)
function cyc(an, name, lenS, K, fn, opts = {}) {
	const keys = [];
	for (let k = 0; k < K; k++) keys.push([lenS * k / K, fn(2 * Math.PI * k / K), 'linear']);
	return an.sclip(name, lenS, true, keys, opts);
}
// biped gait pose at phase ph (left leg phase ph, right ph + pi)
function bipedGait(R, ph, g) {
	const o = {};
	for (const [n, off] of [['left', 0], ['right', Math.PI]]) {
		const q = ph + off;
		const th = g.amp * Math.sin(q);
		const lift = Math.max(0, -Math.cos(q));
		const thigh = th - lift * g.knee * 0.45 + (g.crouch || 0) * -0.5;
		const shin = lift * g.knee + (g.crouch || 0);
		o[`leg_${n}`] = [thigh, 0, 0];
		o[`leg_${n}_lower`] = [shin, 0, 0];
		o[`foot_${n}`] = [-(thigh + shin) * 0.85 + lift * 10, 0, 0];
		if (R.arms) o[`arm_${n}`] = [(g.armAmp || 8) * Math.sin(q + Math.PI) + (g.armBase || 0), 0, 0];
	}
	o.body = [(g.lean || 0) + 1.5 * Math.sin(2 * ph), 3 * Math.sin(ph) * (g.yaw == null ? 1 : g.yaw), 2 * Math.sin(ph)];
	if (R.neck) o.neck = [(g.neck || 0) - 2.5 * Math.sin(2 * ph + 0.6), 0, 0];
	o.head = [(g.head || 0) - 2.5 * Math.sin(2 * ph + 1.1), -2.5 * Math.sin(ph), 0];
	const tA = g.tail == null ? 6 : g.tail;
	o.tail = [(g.tailX || 0) + 2 * Math.sin(2 * ph), -tA * Math.sin(ph + 0.6), 0];
	o.tail2 = [(g.tailX || 0) * 0.5 + 2 * Math.sin(2 * ph - 0.5), -tA * 1.2 * Math.sin(ph + 0.1), 0];
	o.tail3 = [3 * Math.sin(2 * ph - 1), -tA * 1.5 * Math.sin(ph - 0.5), 0];
	return o;
}
// quadruped trot: FL + BR together
function quadGait(ph, g) {
	const o = {};
	for (const [n, off] of [['front_left', 0], ['back_right', 0], ['front_right', Math.PI], ['back_left', Math.PI]]) {
		const q = ph + off + (n.startsWith('back') ? (g.lag || 0.35) : 0);
		const th = g.amp * Math.sin(q);
		const lift = Math.max(0, -Math.cos(q));
		const upper = th - lift * g.knee * 0.35;
		const lower = lift * g.knee * (n.startsWith('front') ? 1 : -0.8);
		o[`leg_${n}`] = [upper, 0, 0];
		o[`leg_${n}_lower`] = [lower, 0, 0];
	}
	o.body = [(g.lean || 0) + 1.2 * Math.sin(2 * ph), 0, 2.2 * Math.sin(ph)];
	o.neck = [(g.neck || 0) + 2 * Math.sin(2 * ph + 0.8), 0, 0];
	o.head = [(g.head || 0) - 2 * Math.sin(2 * ph + 1.2), -3 * Math.sin(ph), 0];
	const tA = g.tail == null ? 6 : g.tail;
	o.tail = [2 * Math.sin(2 * ph), -tA * Math.sin(ph + 0.6), 0];
	o.tail2 = [2 * Math.sin(2 * ph - 0.5), -tA * 1.3 * Math.sin(ph + 0.1), 0];
	o.tail3 = [3 * Math.sin(2 * ph - 1), -tA * 1.6 * Math.sin(ph - 0.5), 0];
	return o;
}
const crouchB = k => ({ leg_left: [-28 * k, 0, 0], leg_right: [-28 * k, 0, 0], leg_left_lower: [48 * k, 0, 0], leg_right_lower: [48 * k, 0, 0], foot_left: [-20 * k, 0, 0], foot_right: [-20 * k, 0, 0], body: [10 * k, 0, 0] });
const crouchQ = k => ({ leg_front_left: [-20 * k, 0, 0], leg_front_right: [-20 * k, 0, 0], leg_front_left_lower: [34 * k, 0, 0], leg_front_right_lower: [34 * k, 0, 0], leg_back_left: [-24 * k, 0, 0], leg_back_right: [-24 * k, 0, 0], leg_back_left_lower: [36 * k, 0, 0], leg_back_right_lower: [36 * k, 0, 0] });
const tailUp = (x, y = 0) => ({ tail: [x, y, 0], tail2: [x * 0.8, y * 1.2, 0], tail3: [x * 0.6, y * 1.4, 0] });

// Generic clips for a biped Zord. S = model-specific poses: { roar, sigWind, sigHit, finWind, finHit, biteWind, biteHit, Hpx }
function bipedClips(an, S) {
	const id = an.id;
	an.sclip('idle', 3.0, true, [
		[0, P(S.stand, { body: [0, 0, 0], neck: [0, 0, 0], head: [0, 0, 0], tail: [0, -3, 0], tail2: [0, -4, 0], tail3: [0, -5, 0] })],
		[0.75, P(S.stand, { body: [-1.6, 0, 0], neck: [-2, 0, 0], head: [-3, 12, 0], tail: [-2, 1, 0], tail2: [-1, 2, 0], tail3: [0, 4, 0], jaw: [3, 0, 0] }), 'easeinoutsine'],
		[1.5, P(S.stand, { body: [0.5, 0, 0], neck: [1, 0, 0], head: [2, 0, 0], tail: [1, 4, 0], tail2: [0, 5, 0], tail3: [0, 7, 0] }), 'easeinoutsine'],
		[2.25, P(S.stand, { body: [-1.4, 0, 0], neck: [-2, 0, 0], head: [-2, -12, 3], tail: [-1, 0, 0], tail2: [-1, -2, 0], tail3: [0, -3, 0], jaw: [2, 0, 0] }), 'easeinoutsine'],
		[3.0, P(S.stand, { body: [0, 0, 0], neck: [0, 0, 0], head: [0, 0, 0], tail: [0, -3, 0], tail2: [0, -4, 0], tail3: [0, -5, 0] }), 'easeinoutsine'],
	]);
	cyc(an, 'walk', 1.2, 12, ph => P(S.stand, bipedGait(S.R, ph, { amp: 22, knee: 34, neck: 2, head: 2, armAmp: 10 })));
	cyc(an, 'run', 0.7, 10, ph => P(S.stand, bipedGait(S.R, ph, { amp: 34, knee: 52, lean: 8, neck: 6, head: 2, tail: 4, tailX: -5, armAmp: 18, armBase: -20 })));
	cyc(an, 'charge', 0.6, 10, ph => P(S.stand, bipedGait(S.R, ph, { amp: 38, knee: 58, lean: 14, neck: 18, head: 22, tail: 3, tailX: -10, armAmp: 6, armBase: 30, crouch: 10 }), { jaw: [12, 0, 0] }));
	an.sclip('bite', 0.75, false, [
		[0, S.stand],
		[0.2, P(S.stand, S.biteWind), 'easeoutquad'],
		[0.35, P(S.stand, S.biteHit), 'easeincubic'],
		[0.5, P(S.stand, S.biteHit, { jaw: [0, 0, 0] }), 'easeoutquad'],
		[0.75, S.stand, 'easeinoutsine'],
	]);
	an.sclip('signature', 1.5, false, S.signature);
	an.sclip('finisher', 3.0, false, S.finisher);
	an.sclip('jump', 1.0, false, [
		[0, S.stand],
		[0.25, P(S.stand, crouchB(1), { tail: [8, 0, 0], head: [-8, 0, 0] }), 'easeoutquad'],
		[0.4, P(S.stand, { leg_left: [24, 0, 0], leg_right: [18, 0, 0], leg_left_lower: [6, 0, 0], leg_right_lower: [10, 0, 0], foot_left: [30, 0, 0], foot_right: [30, 0, 0], body: [-10, 0, 0], ...tailUp(-6), $ground: 'feet', $y: S.Hpx * 0.18 }), 'easeoutquad'],
		[0.6, P(S.stand, { leg_left: [-40, 0, 0], leg_right: [-34, 0, 0], leg_left_lower: [60, 0, 0], leg_right_lower: [56, 0, 0], foot_left: [-10, 0, 0], foot_right: [-10, 0, 0], body: [-4, 0, 0], arm_left: [-30, 0, 0], arm_right: [-30, 0, 0], ...tailUp(-10), $ground: 'feet', $y: S.Hpx * 0.32 }), 'easeoutsine'],
		[0.8, P(S.stand, crouchB(0.9), { head: [10, 0, 0], ...tailUp(10) }), 'easeinquad'],
		[1.0, S.stand, 'easeinoutsine'],
	]);
	const buried = (k, pose) => P(pose, { $root: [0, -S.Hpx * k, 0] });
	an.sclip('arrive', 3.0, false, [
		[0, buried(1.05, P(S.stand, crouchB(1), { head: [-30, 0, 0], neck: [-20, 0, 0], ...tailUp(20) }))],
		[0.6, buried(0.55, P(S.stand, crouchB(1), { head: [-35, 0, 0], neck: [-20, 0, 0], jaw: [10, 0, 0], ...tailUp(20) })), 'easeinquad'],
		[1.0, P(S.stand, { leg_left: [-30, 0, 0], leg_right: [-10, 0, 0], leg_left_lower: [40, 0, 0], leg_right_lower: [30, 0, 0], body: [-14, 0, 0], neck: [-14, 0, 0], head: [-20, 0, 0], jaw: [20, 0, 0], arm_left: [-40, 0, -20], arm_right: [-40, 0, 20], ...tailUp(-10), $y: S.Hpx * 0.2 }), 'easeoutquad'],
		[1.35, P(S.stand, crouchB(1), { head: [10, 0, 0], ...tailUp(12) }), 'easeinquad'],
		[1.7, P(S.stand, { body: [4, 0, 0], head: [8, 0, 0] }), 'easeoutsine'],
		[2.0, P(S.stand, S.roar), 'easeoutback'],
		[2.5, P(S.stand, S.roar, { head: [-4, 6, 0], jaw: [4, 0, 0] }), 'easeinoutsine'],
		[3.0, S.stand, 'easeinoutsine'],
	]);
	an.sclip('dismiss', 1.5, false, [
		[0, S.stand],
		[0.5, P(S.stand, crouchB(0.6), { neck: [18, 0, 0], head: [22, 0, 0], ...tailUp(10) }), 'easeinoutsine'],
		[0.8, P(S.stand, crouchB(1), { neck: [24, 0, 0], head: [26, 0, 0], ...tailUp(16) }), 'easeinoutsine'],
		[1.5, buried(1.1, P(S.stand, crouchB(1), { neck: [24, 0, 0], head: [30, 0, 0], ...tailUp(20) })), 'easeinquad'],
	]);
}
function quadClips(an, S) {
	an.sclip('idle', 3.0, true, [
		[0, P(S.stand, { tail: [0, -4, 0], tail2: [0, -5, 0], tail3: [0, -6, 0] })],
		[0.75, P(S.stand, { body: [-1.2, 0, 0], neck: [-3, 0, 0], head: [-2, 14, 0], tail: [-1, 1, 0], tail2: [0, 3, 0], tail3: [0, 5, 0], jaw: [4, 0, 0] }), 'easeinoutsine'],
		[1.5, P(S.stand, { body: [0.6, 0, 0], neck: [2, 0, 0], head: [3, 0, 0], tail: [1, 4, 0], tail2: [0, 6, 0], tail3: [0, 8, 0] }), 'easeinoutsine'],
		[2.25, P(S.stand, { body: [-1.2, 0, 0], neck: [-3, 0, 0], head: [-2, -14, -3], tail: [0, 0, 0], tail2: [0, -2, 0], tail3: [0, -4, 0], jaw: [2, 0, 0] }), 'easeinoutsine'],
		[3.0, P(S.stand, { tail: [0, -4, 0], tail2: [0, -5, 0], tail3: [0, -6, 0] }), 'easeinoutsine'],
	]);
	cyc(an, 'walk', 1.2, 12, ph => P(S.stand, quadGait(ph, { amp: 18, knee: 30, tail: 6 })));
	cyc(an, 'run', 0.7, 10, ph => P(S.stand, quadGait(ph, { amp: 30, knee: 46, lean: 3, neck: 4, tail: 4, lag: 0.6 })));
	cyc(an, 'charge', 0.6, 10, ph => P(S.stand, quadGait(ph, { amp: 32, knee: 50, lean: 6, neck: 14, head: 16, tail: 3, lag: 0.7 }), S.chargeExtra || {}));
	an.sclip('bite', 0.75, false, [
		[0, S.stand],
		[0.2, P(S.stand, S.biteWind), 'easeoutquad'],
		[0.35, P(S.stand, S.biteHit), 'easeincubic'],
		[0.5, P(S.stand, S.biteHit, { jaw: [0, 0, 0] }), 'easeoutquad'],
		[0.75, S.stand, 'easeinoutsine'],
	]);
	an.sclip('signature', 1.5, false, S.signature, S.sigOpts || {});
	an.sclip('finisher', 3.0, false, S.finisher, S.finOpts || {});
	an.sclip('jump', 1.0, false, [
		[0, S.stand],
		[0.25, P(S.stand, crouchQ(1), { head: [-6, 0, 0] }), 'easeoutquad'],
		[0.4, P(S.stand, { leg_back_left: [30, 0, 0], leg_back_right: [30, 0, 0], leg_front_left: [-30, 0, 0], leg_front_right: [-30, 0, 0], body: [-8, 0, 0], ...tailUp(-6), $y: S.Hpx * 0.2 }), 'easeoutquad'],
		[0.6, P(S.stand, { leg_back_left: [-20, 0, 0], leg_back_right: [-20, 0, 0], leg_back_left_lower: [30, 0, 0], leg_back_right_lower: [30, 0, 0], leg_front_left: [-36, 0, 0], leg_front_right: [-36, 0, 0], leg_front_left_lower: [50, 0, 0], leg_front_right_lower: [50, 0, 0], body: [2, 0, 0], ...tailUp(-8), $y: S.Hpx * 0.34 }), 'easeoutsine'],
		[0.8, P(S.stand, crouchQ(0.9), { head: [8, 0, 0], ...tailUp(8) }), 'easeinquad'],
		[1.0, S.stand, 'easeinoutsine'],
	]);
	const buried = (k, pose) => P(pose, { $root: [0, -S.Hpx * k, 0] });
	an.sclip('arrive', 3.0, false, [
		[0, buried(1.1, P(S.stand, crouchQ(1), { neck: [-20, 0, 0], head: [-20, 0, 0], ...tailUp(14) }))],
		[0.6, buried(0.6, P(S.stand, crouchQ(1), { neck: [-24, 0, 0], head: [-24, 0, 0], jaw: [10, 0, 0], ...tailUp(14) })), 'easeinquad'],
		[1.0, P(S.stand, { leg_front_left: [-30, 0, 0], leg_front_right: [-24, 0, 0], leg_back_left: [20, 0, 0], leg_back_right: [16, 0, 0], body: [-12, 0, 0], neck: [-16, 0, 0], head: [-14, 0, 0], jaw: [16, 0, 0], ...tailUp(-8), $y: S.Hpx * 0.22 }), 'easeoutquad'],
		[1.35, P(S.stand, crouchQ(1), { head: [8, 0, 0], ...tailUp(10) }), 'easeinquad'],
		[1.7, P(S.stand, { head: [6, 0, 0] }), 'easeoutsine'],
		[2.0, P(S.stand, S.roar), 'easeoutback'],
		[2.5, P(S.stand, S.roar, { head: [-3, 8, 0], jaw: [4, 0, 0] }), 'easeinoutsine'],
		[3.0, S.stand, 'easeinoutsine'],
	]);
	an.sclip('dismiss', 1.5, false, [
		[0, S.stand],
		[0.5, P(S.stand, crouchQ(0.6), { neck: [14, 0, 0], head: [20, 0, 0], ...tailUp(8) }), 'easeinoutsine'],
		[0.8, P(S.stand, crouchQ(1), { neck: [18, 0, 0], head: [24, 0, 0], ...tailUp(12) }), 'easeinoutsine'],
		[1.5, buried(1.15, P(S.stand, crouchQ(1), { neck: [18, 0, 0], head: [28, 0, 0], ...tailUp(16) })), 'easeinquad'],
	]);
}

function trexClips(an, M) {
	const stand = { body: [-4, 0, 0], neck: [4, 0, 0], head: [2, 0, 0] };
	const roar = { body: [-12, 0, 0], neck: [-16, 0, 0], head: [-20, 0, 0], jaw: [38, 0, 0], arm_left: [-30, 0, -20], arm_right: [-30, 0, 20], ...tailUp(8) };
	const S = {
		R: { arms: true, neck: true }, Hpx: M.dims.h * 16, stand, roar,
		biteWind: { body: [-8, 0, 0], neck: [-12, 0, 0], head: [-16, 0, 0], jaw: [34, 0, 0], ...tailUp(-4) },
		biteHit: { body: [8, 0, 0], neck: [14, 0, 0], head: [16, 0, 0], jaw: [0, 0, 0], ...tailUp(10), $strike: false },
		signature: [ // ROAR: head thrown up, jaw wide
			[0, stand],
			[0.35, P(stand, { body: [6, 0, 0], neck: [10, 0, 0], head: [12, 0, 0], jaw: [6, 0, 0], ...crouchB(0.4) }), 'easeoutquad'],
			[0.7, P(stand, roar, { neck: [-18, 0, 0], head: [-22, 0, 0], jaw: [44, 0, 0] }), 'easeoutback'],
			[0.95, P(stand, roar, { neck: [-24, 4, 0], head: [-30, 8, 3], jaw: [42, 0, 0] }), 'easeinoutsine'],
			[1.15, P(stand, roar, { neck: [-24, -4, 0], head: [-30, -8, -3], jaw: [40, 0, 0] }), 'easeinoutsine'],
			[1.5, stand, 'easeinoutsine'],
		],
		finisher: [ // rear up, then the super stomp-bite
			[0, stand],
			[0.6, P(stand, crouchB(0.6), { neck: [8, 0, 0], head: [10, 0, 0], ...tailUp(10) }), 'easeinoutsine'],
			[1.2, P(stand, { body: [-34, 0, 0], neck: [-16, 0, 0], head: [-20, 0, 0], jaw: [34, 0, 0], leg_left: [-48, 0, 0], leg_left_lower: [62, 0, 0], foot_left: [-10, 0, 0], leg_right: [8, 0, 0], arm_left: [-50, 0, -20], arm_right: [-50, 0, 20], ...tailUp(18) }), 'easeoutquad'],
			[1.7, P(stand, { body: [-38, 0, 0], neck: [-20, 0, 0], head: [-24, 0, 0], jaw: [44, 0, 0], leg_left: [-56, 0, 0], leg_left_lower: [70, 0, 0], foot_left: [-10, 0, 0], leg_right: [10, 0, 0], arm_left: [-60, 0, -24], arm_right: [-60, 0, 24], ...tailUp(22) }), 'easeinoutsine'],
			[2.0, P(stand, { body: [18, 0, 0], neck: [20, 0, 0], head: [26, 0, 0], jaw: [0, 0, 0], leg_left: [-30, 0, 0], leg_left_lower: [26, 0, 0], foot_left: [4, 0, 0], leg_right: [12, 0, 0], leg_right_lower: [16, 0, 0], arm_left: [-10, 0, 0], arm_right: [-10, 0, 0], ...tailUp(-14) }), 'easeincubic'],
			[2.4, P(stand, { body: [14, 0, 0], neck: [16, 0, 0], head: [20, 0, 0], jaw: [6, 0, 0], leg_left: [-26, 0, 0], leg_left_lower: [24, 0, 0], leg_right: [10, 0, 0], leg_right_lower: [14, 0, 0], ...tailUp(-8) }), 'easeoutquad'],
			[3.0, stand, 'easeinoutsine'],
		],
	};
	bipedClips(an, S);
}

// ================================================================ export + checks
function writeGame(M, id, an) {
	const dirs = { geo: path.join(RES, 'geo/dinocharge'), tex: path.join(RES, 'textures/entity/dinocharge'), anim: path.join(RES, 'animations/dinocharge') };
	for (const d of Object.values(dirs)) fs.mkdirSync(d, { recursive: true });
	const files = { geo: path.join(dirs.geo, `${id}.geo.json`), tex: path.join(dirs.tex, `${id}.png`), glow: path.join(dirs.tex, `${id}_glowmask.png`), anim: path.join(dirs.anim, `${id}.animation.json`) };
	fs.writeFileSync(files.geo, JSON.stringify(M.geoJson(`geometry.${id}`), null, '\t') + '\n');
	fs.writeFileSync(files.tex, L.encodePng(M.TW, M.TH, M.tex));
	fs.writeFileSync(files.glow, L.encodePng(M.TW, M.TH, M.glow));
	fs.writeFileSync(files.anim, JSON.stringify(an.build(), null, '\t') + '\n');
	return files;
}
function verify(id, files) {
	const geo = JSON.parse(fs.readFileSync(files.geo, 'utf8'));
	const g = geo['minecraft:geometry'][0];
	if (g.description.identifier !== `geometry.${id}`) throw new Error(`${id}: identifier ${g.description.identifier}`);
	const bones = new Set(g.bones.map(b => b.name));
	for (const b of g.bones) if (b.parent && !bones.has(b.parent)) throw new Error(`${id}: bone ${b.name} parent ${b.parent} missing`);
	const tex = A.decodePng(fs.readFileSync(files.tex)), glow = A.decodePng(fs.readFileSync(files.glow));
	if (tex.w !== g.description.texture_width || tex.h !== g.description.texture_height) throw new Error(`${id}: texture ${tex.w}x${tex.h} vs geo ${g.description.texture_width}x${g.description.texture_height}`);
	if (glow.w !== tex.w || glow.h !== tex.h) throw new Error(`${id}: glowmask size`);
	for (const b of g.bones) for (const c of b.cubes || []) for (const [f, u] of Object.entries(c.uv)) {
		if (u.uv[0] + u.uv_size[0] > tex.w || u.uv[1] + u.uv_size[1] > tex.h) throw new Error(`${id}: uv out of range on ${b.name}.${f}`);
	}
	const anim = JSON.parse(fs.readFileSync(files.anim, 'utf8'));
	const out = {};
	for (const [k, a] of Object.entries(anim.animations)) {
		if (!k.startsWith(`animation.${id}.`)) throw new Error(`${id}: bad animation name ${k}`);
		for (const bn of Object.keys(a.bones)) if (!bones.has(bn)) throw new Error(`${id}: ${k} keys unknown bone ${bn}`);
		for (const [bn, tr] of Object.entries(a.bones)) for (const ch of Object.values(tr)) for (const t of Object.keys(ch)) if (+t > a.animation_length + 1e-6) throw new Error(`${id}: ${k}.${bn} key past the end`);
		out[k.split('.').pop()] = { length: a.animation_length, loop: !!a.loop };
	}
	return { bones: bones.size, cubes: g.bones.reduce((n, b) => n + (b.cubes || []).length, 0), tex: [tex.w, tex.h], anims: out };
}
function locators(M) {
	const W = M.world({});
	const o = {};
	for (const b of M.bones) if (!b.cubes.length && b.name !== 'root' && !M.bones.some(x => x.parent === b.name)) {
		const q = affApply(W[b.name], b.pivot);
		o[b.name] = q.map(v => Math.round(v / 16 * 100) / 100);
	}
	return o;
}

// ================================================================ previews (rendered from the written files)
function sheet(file, title, subtitle, panels, opts = {}) {
	const PH = opts.panelH || 900, TITLE = opts.titleH == null ? 84 : opts.titleH, PAD = opts.pad || 0.07;
	const minW = opts.minW || 1800;
	const fits = panels.map(pn => {
		pn.faces = L.gather(pn.items);
		const extra = (pn.noOrigin ? [] : pn.items.map(it => it.pos || [0, 0, 0])).concat(pn.extraPts || []);
		return L.projBounds(pn.faces, pn.cam, extra);
	});
	let ppu = Infinity;
	fits.forEach((b, i) => { if (!panels[i].ownScale) ppu = Math.min(ppu, PH * (1 - 2 * PAD) / (b.hi[1] - b.lo[1])); });
	if (!isFinite(ppu)) ppu = PH * (1 - 2 * PAD) / Math.max(...fits.map(b => b.hi[1] - b.lo[1]));
	const widths = fits.map((b, i) => {
		const pn = panels[i];
		const k = pn.ownScale ? PH * (1 - 2 * PAD) / (b.hi[1] - b.lo[1]) : ppu;
		pn.ppu = k;
		return Math.max(opts.minPanelW || 360, Math.round((b.hi[0] - b.lo[0]) * k + PH * 2 * PAD * 0.9));
	});
	let total = widths.reduce((a, b) => a + b, 0);
	if (total < minW) { const extra = (minW - total) / widths.length; for (let i = 0; i < widths.length; i++) widths[i] = Math.round(widths[i] + extra); total = widths.reduce((a, b) => a + b, 0); }
	const maxW = opts.maxW || 3400;
	if (total > maxW) { const f = maxW / total; for (let i = 0; i < widths.length; i++) { widths[i] = Math.round(widths[i] * f); panels[i].ppu *= f; } total = widths.reduce((a, b) => a + b, 0); }
	const cv = new L.Canvas(total, PH + TITLE, [34, 36, 42]);
	let x = 0;
	panels.forEach((pn, i) => {
		const b = fits[i], k = pn.ppu, w = widths[i];
		const cxw = (b.lo[0] + b.hi[0]) / 2, cyw = (b.lo[1] + b.hi[1]) / 2;
		const origin = [w / 2 - cxw * k, PH / 2 + cyw * k + 14];
		const floors = pn.floor || pn.items.filter(it => !it.noFloor).map(it => ({ x: (it.pos || [0, 0, 0])[0], z: (it.pos || [0, 0, 0])[2], r: (it.floorR || it.model.heightBlocks * 0.6 + 0.8) }));
		const img = L.renderPanel({ ss: opts.ss || 2, aoR: opts.aoR || 0.2, edgeThr: opts.edgeThr || 0.08, shadowSoft: opts.shadowSoft || 0.25, contactH: opts.contactH || 0.6, bg: pn.bg || opts.bg || { top: [118, 132, 150], bottom: [70, 76, 88] }, items: pn.items, faces: pn.faces, W: w, H: PH, cam: pn.cam, ppu: k, origin, floor: floors, post: pn.post });
		cv.blit(img, w, PH, x, TITLE);
		if (i > 0) cv.rect(x, TITLE, 2, PH, [30, 32, 38]);
		cv.text(pn.label, x + w / 2, TITLE + 18, 3, [236, 240, 246], { align: 'center' });
		if (pn.note) pn.note.forEach((ln, q) => cv.text(ln, x + w / 2, TITLE + PH - 40 - (pn.note.length - 1 - q) * 24, 2, [200, 214, 236], { align: 'center' }));
		x += w;
	});
	if (TITLE > 0) {
		cv.rect(0, 0, total, TITLE, [26, 28, 34]);
		cv.text(title, 28, 18, 5, [240, 244, 250]);
		if (subtitle) cv.text(subtitle, 28, 60, 2, [160, 190, 220]);
	}
	if (opts.returnCanvas) return cv;
	cv.save(file);
	console.log(`wrote ${file} (${total}x${PH + TITLE})`);
}
function loadBack(id, files, h) {
	const G = A.loadGameModel(files.geo, files.tex, files.glow, 1, true);
	G.heightBlocks = h;
	G.anims = A.loadAnimations(files.anim);
	return G;
}
function poseItem(G, id, clip, tick, extra = {}) {
	const pose = A.poseAt(G.anims, `animation.${id}.${clip}`, tick);
	const hidden = new Set(pose.$hidden || []);
	for (const b of G.bones) if (b.parent && hidden.has(b.parent)) hidden.add(b.name);
	return Object.assign({ model: G, pose, root: pose.$root, hide: c => hidden.has(c.bone) }, extra);
}
function buildPlayer() { // a 1.8-block player silhouette
	const M = new Model('player', { TW: 256, D: 1 });
	const r = M.bone('root', null, [0, 0, 0]);
	M.box(r, -4, 0, -2, 0, 12, 2, 'sil'); M.box(r, 0, 0, -2, 4, 12, 2, 'sil');
	M.box(r, -4, 12, -2, 4, 24, 2, 'sil'); M.box(r, -8, 12, -2, -4, 24, 2, 'sil'); M.box(r, 4, 12, -2, 8, 24, 2, 'sil');
	M.box(r, -4, 24, -4, 4, 32, 4, 'sil');
	M.k = 1.8 / 32; M.MODEL_SCALE = 1; M.heightBlocks = 1.8;
	M.layout(); M.paint(() => [[60, 64, 76], 255, null]);
	return M;
}
function conceptSheets(id, G, an, actions, rig) {
	const rest = (extra = {}) => poseItem(G, id, 'idle', 0, extra);
	const name = id.toUpperCase().replace(/_/g, ' ');
	const PL = buildPlayer();
	const pl = { model: PL, pose: {}, root: [0, 0, 0], pos: [G.dims.wid / 2 + 1.6, 0, 0], noFloor: true };
	const sub = `${G.dims.len.toFixed(1)} LONG X ${G.dims.h.toFixed(1)} TALL BLOCKS - ${G.bones.length} BONES ${G.cubes().length} CUBES - TEXTURE ${G.TW}X${G.TH}`;
	const panels = [
		{ label: 'FRONT', items: [rest()], cam: { yaw: 0, pitch: 6 } },
		{ label: 'THREE-QUARTER', items: [rest(), pl], cam: { yaw: 35, pitch: 10 } },
		{ label: 'SIDE', items: [rest()], cam: { yaw: 90, pitch: 4 } },
		{ label: 'BACK', items: [rest()], cam: { yaw: 200, pitch: 12 } },
	];
	for (const [label, clip, sec, cam] of actions.slice(0, 1)) panels.push({ label, items: [poseItem(G, id, clip, sec * 20)], cam: cam || { yaw: 40, pitch: 8 } });
	sheet(path.join(OUT, `${id}_1_views.png`), name, sub, panels, { minW: 2400, maxW: 3400, panelH: 820 });
	// animation frames
	const fr = actions.slice(1);
	for (let i = 0; i * 6 < fr.length; i++) {
		const chunk = fr.slice(i * 6, i * 6 + 6);
		sheet(path.join(OUT, `${id}_${i + 2}_anim.png`), `${name} - ANIMATION FRAMES`, 'READ BACK FROM THE WRITTEN GEO + ANIMATION JSON', chunk.map(([label, clip, sec, cam]) => ({ label, items: [poseItem(G, id, clip, sec * 20)], cam: cam || { yaw: 50, pitch: 8 } })), { minW: 2400, maxW: 3400, panelH: 640 });
	}
}

// ================================================================ main
const RESULTS = {};
function unit(id, buildFn, clipsFn, actions) {
	SEED = 1;
	const M = buildFn();
	M.layout();
	M.paint(shader(M));
	const an = mkAnim(M, id);
	clipsFn(an, M);
	const files = writeGame(M, id, an);
	const v = verify(id, files);
	const loc = locators(M);
	RESULTS[id] = { dims: M.dims, loc, verify: v, files };
	console.log(`${id}: ${v.bones} bones, ${v.cubes} cubes, tex ${v.tex.join('x')}, dims L${M.dims.len.toFixed(2)} W${M.dims.wid.toFixed(2)} H${M.dims.h.toFixed(2)} (z ${M.dims.zlo.toFixed(2)}..${M.dims.zhi.toFixed(2)})`);
	console.log('  locators', JSON.stringify(loc));
	console.log('  anims', Object.entries(v.anims).map(([k, a]) => `${k} ${a.length}s${a.loop ? ' loop' : ''}`).join(', '));
	if (PREVIEWS) {
		fs.mkdirSync(OUT, { recursive: true });
		const G = loadBack(id, files, M.dims.h);
		G.dims = M.dims;
		conceptSheets(id, G, an, actions);
	}
	return M;
}
const ZORD_ACTIONS = (sigLabel, finLabel) => [
	[`ACTION: ${sigLabel}`, 'signature', 0.7],
	['IDLE 0.75', 'idle', 0.75], ['WALK 0.3', 'walk', 0.3], ['WALK 0.9', 'walk', 0.9], ['RUN 0.2', 'run', 0.2], ['CHARGE 0.15', 'charge', 0.15], ['BITE 0.2', 'bite', 0.2],
	['BITE HIT 0.35', 'bite', 0.35], [`SIGNATURE 0.35`, 'signature', 0.35], [`SIGNATURE HIT 0.7`, 'signature', 0.7], [`FINISHER 1.2`, 'finisher', 1.2], [`FINISHER 1.7`, 'finisher', 1.7], [`${finLabel} HIT 2.0`, 'finisher', 2.0],
	['JUMP 0.25', 'jump', 0.25], ['JUMP 0.6', 'jump', 0.6], ['ARRIVE 0.6', 'arrive', 0.6], ['ARRIVE 1.0', 'arrive', 1.0], ['ARRIVE ROAR 2.0', 'arrive', 2.0], ['DISMISS 0.8', 'dismiss', 0.8],
];
if (WANT('trex')) unit('trex_zord', buildTrex, trexClips, ZORD_ACTIONS('ROAR', 'STOMP-BITE'));

// ================================================================ RAPTOR ZORD (green)
function buildRaptor() {
	const M = mk('raptor_zord', 'green', 512, 1);
	M.bone('root', null, [0, 0, 0]);
	const body = M.bone('body', 'root', [0, 42, 10]);
	B(M, body, -9, 32, 0, 9, 48, 18, 'arm', 'panel rivet');
	B(M, body, -10, 34, -22, 10, 50, 1, 'arm', 'panel seam');
	B(M, body, -8, 36, -30, 8, 50, -21, 'arm', 'panel');
	B(M, body, -8, 30.5, -26, 8, 34, 15, 'gun', 'rib');
	B(M, body, -7, 50, -26, 7, 53, 16, 'armD', 'stripe');
	for (const s of [1, -1]) {
		B(M, body, s * 10, 37, -18, s * 11.5, 48, -2, 'armL', 'panel rivet');
		B(M, body, s * 9, 35, 2, s * 10.5, 45, 16, 'gun', 'vent');
		B(M, body, s * 8, 38, -31, s * 9, 49, -24, 'silver', '');
		B(M, body, s * 10.5, 48, -20, s * 11.2, 49.5, 0, 'gold', '');
		// blade fins along the back (Raptor's swept spines)
		for (let i = 0; i < 4; i++) seg(M, body, [s * 4, 52, -16 + i * 8], [s * 6, 57, -10 + i * 8], [1.2, 3.5], i % 2 ? 'silver' : 'armL', '');
	}
	B(M, body, -5, 53, -16, 5, 55, -4, 'gunD', 'vrib');
	B(M, body, -5, 55, -6, 5, 59, -4, 'gun', '');
	M.bone('seat', 'body', [0, 55, -11]);
	const neck = M.bone('neck', 'body', [0, 46, -26]);
	B(M, neck, -6, 43, -35, 6, 57, -24, 'arm', 'panel');
	B(M, neck, -5, 50, -39, 5, 62, -30, 'arm', 'seam');
	B(M, neck, -4, 41, -36, 4, 44, -26, 'gun', 'rib');
	const head = M.bone('head', 'neck', [0, 58, -36]);
	B(M, head, -7, 56, -49, 7, 66, -34, 'arm', 'panel rivet');
	B(M, head, -5.5, 55, -60, 5.5, 63, -48, 'arm', 'panel');
	B(M, head, -4, 63, -59, 4, 65, -44, 'armD', 'stripe');
	B(M, head, -4.5, 56, -61.5, 4.5, 62, -59.5, 'silver', '');
	for (const s of [1, -1]) {
		B(M, head, s * 4, 64, -50, s * 7.5, 67, -40, 'armD', '');
		B(M, head, s * 6.5, 59.5, -48, s * 7.8, 62.5, -42, 'eye', '');
		taper(M, head, [[s * 4, 65, -38], [s * 5.5, 68, -30], [s * 6, 68.5, -24]], [2.4, 1.4], 'silver', '');
		teeth(M, head, s * 5, 55, -59, -44, 2.6, -1, 1.1, 2.4);
		B(M, head, s * 7, 56, -46, s * 7.8, 60, -36, 'silver', 'vrib');
	}
	teethX(M, head, -3.5, 3.5, 55, -60.2, 2.6, -1, 1.1, 2.3);
	B(M, head, -4.6, 54.6, -58, 4.6, 56, -38, 'mouthIn', '');
	B(M, head, -3, 53, -40, 3, 57, -37.5, 'glow', '');
	gem(M, head, [0, 66, -44], 2, 'up');
	const jaw = M.bone('jaw', 'head', [0, 56, -38]);
	B(M, jaw, -4.2, 51, -59, 4.2, 55, -38, 'arm', 'panel');
	B(M, jaw, -3.5, 50, -57, 3.5, 51, -40, 'gun', 'rib');
	B(M, jaw, -3.4, 54.6, -57.5, 3.4, 55.2, -40, 'mouthIn', '');
	for (const s of [1, -1]) teeth(M, jaw, s * 3.2, 55, -58, -45, 2.2, 1, 1, 2.4);
	M.bone('mouth', 'head', [0, 56, -62]);
	for (const [s, n] of SIDES) {
		const arm = M.bone(`arm_${n}`, 'body', [s * 8, 44, -26]);
		B(M, arm, s * 7, 41, -30, s * 11, 47, -22, 'armD', '');
		seg(M, arm, [s * 9.5, 44, -26], [s * 10.5, 38, -31], [3.6, 3.6], 'gun', 'rib');
		seg(M, arm, [s * 10.5, 38.4, -30.6], [s * 10, 37, -39], [3.4, 3.8], 'arm', '');
		for (const dx of [-1.1, 0, 1.1]) taper(M, arm, [[s * 10 + dx, 37.2, -38.5], [s * 10 + dx, 34, -41.5], [s * 10 + dx, 31.5, -40.5]], [1.1, 0.8], 'claw', '');
	}
	const J = { hipX: 9, hipY: 40, hipZ: 10, kneeX: 10, kneeY: 27, kneeZ: 0, ankX: 10, ankY: 10, ankZ: 9, thighW: [9, 18, 16], strutW: [7, 8], shinW: [6, 7],
		foot: { w: 9, z0: -8, z1: 12, sole: 3, top: 3, toes: 2, toeLen: 6, claw: 4, spur: 3 } };
	for (const [s, n] of SIDES) {
		const { ft } = bipedLeg(M, s, n, J);
		// the sickle claw, raised on the inner toe
		const x = s * 7.4;
		B(M, ft, x - 1.6, 3, -6, x + 1.6, 7, 0, 'arm', '');
		taper(M, ft, [[x, 6.5, -3], [x, 11, -6], [x, 11.5, -10.5], [x, 8.5, -14], [x, 5, -15]], [2.4, 2.0, 1.6, 1.1], 'claw', '');
	}
	tailChain(M, 'body', [[18, 29, 7, 36, 50], [29, 40, 5, 38, 48], [40, 52, 3.2, 39.5, 46]]);
	seg(M, M.B.tail3, [0, 43, 51], [0, 43, 58], [1.2, 3], 'silver', '');
	return finalise(M, 0.98);
}
function raptorClips(an, M) {
	const stand = { body: [-4, 0, 0], neck: [6, 0, 0], head: [2, 0, 0], arm_left: [-10, 0, 0], arm_right: [-10, 0, 0] };
	const roar = { body: [-10, 0, 0], neck: [-18, 0, 0], head: [-18, 0, 0], jaw: [36, 0, 0], arm_left: [-40, 0, -24], arm_right: [-40, 0, 24], ...tailUp(6) };
	const S = {
		R: { arms: true, neck: true }, Hpx: M.dims.h * 16, stand, roar,
		biteWind: { body: [-6, 0, 0], neck: [-14, 0, 0], head: [-12, 0, 0], jaw: [36, 0, 0], arm_left: [-30, 0, 0], arm_right: [-30, 0, 0] },
		biteHit: { body: [10, 0, 0], neck: [16, 0, 0], head: [14, 0, 0], jaw: [0, 0, 0], arm_left: [-70, 0, 0], arm_right: [-70, 0, 0], ...tailUp(10) },
		signature: [ // POUNCE: crouch, spring forward, sickle claws first
			[0, stand],
			[0.35, P(stand, crouchB(1.1), { neck: [-6, 0, 0], head: [-6, 0, 0], arm_left: [-30, 0, 0], arm_right: [-30, 0, 0], ...tailUp(10) }), 'easeoutquad'],
			[0.55, P(stand, { body: [-14, 0, 0], leg_left: [-70, 0, 0], leg_right: [-60, 0, 0], leg_left_lower: [40, 0, 0], leg_right_lower: [50, 0, 0], foot_left: [-40, 0, 0], foot_right: [-36, 0, 0], arm_left: [-90, 0, -20], arm_right: [-90, 0, 20], jaw: [30, 0, 0], ...tailUp(-10), $y: 26 }), 'easeoutquad'],
			[0.7, P(stand, { body: [10, 0, 0], leg_left: [-80, 0, 0], leg_right: [-74, 0, 0], leg_left_lower: [20, 0, 0], leg_right_lower: [24, 0, 0], foot_left: [-20, 0, 0], foot_right: [-20, 0, 0], arm_left: [-60, 0, -10], arm_right: [-60, 0, 10], neck: [10, 0, 0], head: [16, 0, 0], jaw: [10, 0, 0], ...tailUp(-14), $y: 14 }), 'easeinquad'],
			[1.0, P(stand, crouchB(0.9), { head: [10, 0, 0], arm_left: [-40, 0, 0], arm_right: [-40, 0, 0], ...tailUp(10) }), 'easeinquad'],
			[1.5, stand, 'easeinoutsine'],
		],
		finisher: [ // LEAP SPIN SLASH
			[0, stand],
			[0.8, P(stand, crouchB(1.2), { neck: [-10, 0, 0], head: [-8, 0, 0], arm_left: [-20, 0, -30], arm_right: [-20, 0, 30], ...tailUp(14, 20) }), 'easeinoutsine'],
			[1.2, P(stand, crouchB(1.25), { body: [14, -20, 0], neck: [-10, 0, 0], arm_left: [-10, 0, -50], arm_right: [-10, 0, 50], ...tailUp(16, 30) }), 'easeinoutsine'],
			[1.5, P(stand, { body: [-10, 120, 0], leg_left: [-50, 0, 0], leg_right: [-40, 0, 0], leg_left_lower: [70, 0, 0], leg_right_lower: [60, 0, 0], arm_left: [-60, 0, -60], arm_right: [-60, 0, 60], ...tailUp(-10, -30), $y: 40 }), 'easeoutquad'],
			[1.8, P(stand, { body: [-4, 260, 0], leg_left: [-90, 0, 0], leg_right: [-80, 0, 0], leg_left_lower: [40, 0, 0], leg_right_lower: [40, 0, 0], foot_left: [-30, 0, 0], foot_right: [-30, 0, 0], arm_left: [-80, 0, -40], arm_right: [-80, 0, 40], ...tailUp(-14, -40), $y: 44 }), 'linear'],
			[2.0, P(stand, { body: [16, 360, 0], leg_left: [-84, 0, 0], leg_right: [-70, 0, 0], leg_left_lower: [24, 0, 0], leg_right_lower: [30, 0, 0], foot_left: [-20, 0, 0], foot_right: [-20, 0, 0], neck: [10, 0, 0], head: [14, 0, 0], jaw: [24, 0, 0], arm_left: [-90, 0, -10], arm_right: [-90, 0, 10], ...tailUp(-10, 0), $y: 18 }), 'easeinquad'],
			[2.3, P(stand, crouchB(1), { body: [10, 360, 0], head: [10, 0, 0], ...tailUp(12) }), 'easeinquad'],
			[3.0, P(stand, { body: [0, 360, 0] }), 'easeinoutsine'],
		],
	};
	bipedClips(an, S);
}

// ================================================================ PARA ZORD (black, flies)
function buildPara() {
	const M = mk('para_zord', 'black', 512, 1);
	M.bone('root', null, [0, 0, 0]);
	const body = M.bone('body', 'root', [0, 48, 10]);
	B(M, body, -14, 36, -2, 14, 62, 22, 'arm', 'panel rivet');
	B(M, body, -16, 38, -30, 16, 66, 0, 'arm', 'panel seam');
	B(M, body, -13, 42, -40, 13, 64, -29, 'arm', 'panel');
	B(M, body, -13, 34, -36, 13, 39, 18, 'gun', 'rib');
	B(M, body, -12, 66, -30, 12, 69, 4, 'armD', 'stripe');
	for (const s of [1, -1]) {
		B(M, body, s * 16, 42, -26, s * 18, 62, -4, 'silver', 'panel rivet');
		B(M, body, s * 14, 40, 2, s * 15.5, 56, 20, 'gun', 'vent');
		B(M, body, s * 13, 46, -41, s * 14, 62, -32, 'silver', '');
		B(M, body, s * 16.5, 62, -28, s * 17.5, 64, -2, 'gold', '');
		// back thrusters
		B(M, body, s * 5, 58, 2, s * 14, 68, 22, 'gun', 'rib');
		B(M, body, s * 5.5, 58.5, 22, s * 13.5, 67.5, 25, 'silver', '');
		B(M, body, s * 6.5, 59.5, 25, s * 12.5, 66.5, 26.2, 'glow', '');
		B(M, body, s * 5, 60, 4, s * 5.6, 66, 20, 'gold', '');
	}
	for (let i = 0; i < 4; i++) B(M, body, -11, 45 + i * 5, -41.5, 11, 47 + i * 5, -40, 'silver', '');
	gem(M, body, [0, 50, -41.5], 3, 'front');
	B(M, body, -6, 66, -30, 6, 70, -18, 'gunD', 'vrib');
	B(M, body, -6, 70, -19, 6, 75, -16, 'gun', 'panel');
	M.bone('seat', 'body', [0, 70, -24]);
	// folded energy fins (wings) lying on the back, pointing back
	for (const [s, n] of SIDES) {
		const w = M.bone(`wing_${n}`, 'body', [s * 6, 70, -12]);
		seg(M, w, [s * 15, 70.5, -12], [s * 15, 70.5, 40], [3, 3], 'gun', 'rib');
		B(M, w, s * 4, 69.2, -10, s * 15, 70.6, 30, 'fin', '');
		B(M, w, s * 6, 69.4, 30, s * 15, 70.4, 44, 'fin', '');
		B(M, w, s * 14, 69, -14, s * 17, 72, -6, 'silver', 'panel');
		B(M, w, s * 15.6, 70, 38, s * 16.6, 71, 46, 'glow', '');
	}
	const neck = M.bone('neck', 'body', [0, 60, -36]);
	B(M, neck, -8, 54, -46, 8, 70, -34, 'arm', 'panel');
	B(M, neck, -7, 62, -52, 7, 76, -42, 'arm', 'seam');
	B(M, neck, -6, 52, -48, 6, 55, -36, 'gun', 'rib');
	const head = M.bone('head', 'neck', [0, 72, -48]);
	B(M, head, -9, 70, -62, 9, 84, -46, 'arm', 'panel rivet');
	B(M, head, -10, 70, -76, 10, 75, -61, 'silver', 'panel');
	B(M, head, -8, 75, -72, 8, 78, -60, 'armD', '');
	B(M, head, -10.5, 70, -78, 10.5, 74, -75.5, 'gold', '');
	for (const s of [1, -1]) {
		B(M, head, s * 8.5, 76, -60, s * 9.8, 80, -52, 'eye', '');
		B(M, head, s * 6, 82, -62, s * 10, 85, -50, 'armD', '');
		B(M, head, s * 9, 71, -58, s * 10, 75, -48, 'gun', 'vent');
	}
	B(M, head, -8.5, 69.6, -74, 8.5, 70.4, -50, 'mouthIn', '');
	B(M, head, -5, 67, -52, 5, 72, -49, 'glow', '');
	gem(M, head, [0, 84.5, -56], 2.5, 'up');
	// the sonic crest: a long horn sweeping back and up
	const crest = M.bone('crest', 'head', [0, 82, -50]);
	seg(M, crest, [0, 80, -52], [0, 92, 0], [8, 7], 'arm', 'seam');
	seg(M, crest, [0, 84, -50], [0, 95, -2], [5, 4], 'armD', 'stripe');
	seg(M, crest, [0, 79, -48], [0, 89.5, -2], [3, 6], 'gold', '');
	for (let i = 0; i < 4; i++) { const k = 0.2 + i * 0.18; for (const s of [1, -1]) C(M, crest, [s * 4.1, 80 + 12 * k, -52 + 52 * k], [0.6, 2.4, 3.2], 'glow', ''); }
	seg(M, crest, [0, 91.5, -1], [0, 93, 6], [9, 8], 'silver', 'vrib');
	C(M, crest, [0, 93.5, 7], [6, 6, 1.2], 'glow', '');
	const jaw = M.bone('jaw', 'head', [0, 70, -52]);
	B(M, jaw, -9, 65, -75, 9, 70, -52, 'silver', 'panel');
	B(M, jaw, -7.5, 63.5, -72, 7.5, 65, -54, 'gun', 'rib');
	B(M, jaw, -8, 69.5, -74, 8, 70.2, -54, 'mouthIn', '');
	M.bone('mouth', 'head', [0, 70, -79]);
	for (const [s, n] of SIDES) {
		const arm = M.bone(`arm_${n}`, 'body', [s * 12, 54, -34]);
		B(M, arm, s * 10, 50, -39, s * 16, 58, -30, 'armD', 'panel');
		seg(M, arm, [s * 13.5, 54, -35], [s * 14, 44, -40], [4.5, 4.5], 'gun', 'rib');
		seg(M, arm, [s * 14, 44.5, -39.5], [s * 13.5, 38, -44], [4.2, 4.6], 'arm', '');
		B(M, arm, s * 11.5, 35, -46.5, s * 15.5, 38.5, -42, 'silver', '');
	}
	const J = { hipX: 13, hipY: 46, hipZ: 10, kneeX: 14, kneeY: 30, kneeZ: -2, ankX: 13, ankY: 11, ankZ: 10, thighW: [13, 24, 22], strutW: [10, 11], shinW: [8, 9],
		foot: { w: 13, z0: -10, z1: 14, sole: 4, top: 4, toes: 3, toeLen: 6, hoof: true, spur: 3 } };
	for (const [s, n] of SIDES) bipedLeg(M, s, n, J);
	tailChain(M, 'body', [[22, 36, 11, 46, 64], [36, 50, 8, 48, 60], [50, 63, 5, 50, 58]]);
	B(M, M.B.tail3, -2.5, 51.5, 63, 2.5, 56.5, 68, 'silver', '');
	return finalise(M, 0.94);
}
function paraClips(an, M) {
	const stand = { body: [-6, 0, 0], neck: [2, 0, 0], head: [6, 0, 0] };
	const roar = { body: [-10, 0, 0], neck: [-14, 0, 0], head: [-20, 0, 0], jaw: [34, 0, 0], ...tailUp(6) };
	const wingsOut = (k, flap = 0) => ({ wing_left: [0, 92 * k, -14 * k - flap], wing_right: [0, -92 * k, 14 * k + flap] });
	const aim = { body: [14, 0, 0], neck: [26, 0, 0], head: [52, 0, 0], jaw: [26, 0, 0], ...crouchB(0.45), ...tailUp(-8) };
	const S = {
		R: { arms: true, neck: true }, Hpx: M.dims.h * 16, stand, roar,
		// bite = the crest honk: head lifts, bill opens, the crest shudders
		biteWind: { neck: [-10, 0, 0], head: [-20, 0, 0], jaw: [10, 0, 0], ...tailUp(-4) },
		biteHit: { body: [4, 0, 0], neck: [6, 0, 0], head: [6, 0, 0], jaw: [38, 0, 0], ...tailUp(6) },
		signature: [ // SONIC BLAST: crest levelled forward, bill wide
			[0, stand],
			[0.4, P(stand, { body: [-8, 0, 0], neck: [-12, 0, 0], head: [-18, 0, 0], jaw: [6, 0, 0], ...wingsOut(0.35), ...tailUp(6) }), 'easeoutquad'],
			[0.7, P(stand, aim, wingsOut(0.5)), 'easeincubic'],
			[0.85, P(stand, aim, { head: [48, 0, 0], body: [10, 0, 0] }, wingsOut(0.5)), 'easeoutquad'],
			[1.05, P(stand, aim, { head: [54, 0, 0] }, wingsOut(0.5)), 'easeinoutsine'],
			[1.5, stand, 'easeinoutsine'],
		],
		finisher: [ // rise on spread fins, then the sonic down-blast
			[0, stand],
			[0.5, P(stand, crouchB(0.7), wingsOut(0.6), tailUp(8)), 'easeinoutsine'],
			[1.0, P(stand, { body: [-6, 0, 0], neck: [-10, 0, 0], head: [-16, 0, 0], leg_left: [30, 0, 0], leg_right: [30, 0, 0], leg_left_lower: [50, 0, 0], leg_right_lower: [50, 0, 0], foot_left: [40, 0, 0], foot_right: [40, 0, 0], ...wingsOut(1, 10), ...tailUp(-6), $y: 48 }), 'easeoutquad'],
			[1.6, P(stand, { body: [-10, 0, 0], neck: [-14, 0, 0], head: [-24, 0, 0], jaw: [10, 0, 0], leg_left: [34, 0, 0], leg_right: [34, 0, 0], leg_left_lower: [56, 0, 0], leg_right_lower: [56, 0, 0], foot_left: [40, 0, 0], foot_right: [40, 0, 0], ...wingsOut(1, -10), ...tailUp(-8), $y: 72 }), 'easeinoutsine'],
			[2.0, P(stand, { body: [28, 0, 0], neck: [30, 0, 0], head: [50, 0, 0], jaw: [40, 0, 0], leg_left: [10, 0, 0], leg_right: [10, 0, 0], leg_left_lower: [30, 0, 0], leg_right_lower: [30, 0, 0], ...wingsOut(1, 20), ...tailUp(-16), $y: 64 }), 'easeincubic'],
			[2.3, P(stand, { body: [24, 0, 0], neck: [26, 0, 0], head: [46, 0, 0], jaw: [40, 0, 0], leg_left: [10, 0, 0], leg_right: [10, 0, 0], leg_left_lower: [30, 0, 0], leg_right_lower: [30, 0, 0], ...wingsOut(1, 0), ...tailUp(-14), $y: 60 }), 'easeoutquad'],
			[2.7, P(stand, crouchB(0.8), wingsOut(0.4), tailUp(10)), 'easeinquad'],
			[3.0, stand, 'easeinoutsine'],
		],
	};
	bipedClips(an, S);
	// FLY: fins spread and beating, legs tucked back, body level, tail streaming
	const tuck = { leg_left: [55, 0, 0], leg_right: [55, 0, 0], leg_left_lower: [70, 0, 0], leg_right_lower: [70, 0, 0], foot_left: [50, 0, 0], foot_right: [50, 0, 0], arm_left: [40, 0, 0], arm_right: [40, 0, 0], body: [4, 0, 0], neck: [-6, 0, 0], head: [8, 0, 0] };
	cyc(an, 'fly', 1.0, 10, ph => P(tuck, wingsOut(1, 14 * Math.sin(ph)), {
		body: [2 * Math.sin(ph + 1), 0, 2 * Math.sin(ph * 0.5 * 2)], head: [-2 * Math.sin(ph + 1.5), 0, 0],
		tail: [-4 + 2 * Math.sin(ph), 4 * Math.sin(ph), 0], tail2: [-2 + 2 * Math.sin(ph - 0.5), 5 * Math.sin(ph - 0.4), 0], tail3: [2 * Math.sin(ph - 1), 6 * Math.sin(ph - 0.8), 0],
		$ground: false, $root: [0, 2 * Math.sin(ph + 0.5), 0],
	}));
}
if (WANT('raptor')) unit('raptor_zord', buildRaptor, raptorClips, ZORD_ACTIONS('POUNCE', 'SPIN SLASH'));
if (WANT('para')) unit('para_zord', buildPara, paraClips, [['ACTION: SONIC BLAST', 'signature', 0.85], ['FLY 0 (FROM ABOVE)', 'fly', 0, { yaw: 25, pitch: 50 }], ['FLY 0.5', 'fly', 0.5, { yaw: 150, pitch: 30 }], ['FINISHER RISE 1.6', 'finisher', 1.6, { yaw: 20, pitch: 20 }]].concat(ZORD_ACTIONS('X', 'DOWNBLAST').slice(1)));

// ================================================================ quadruped leg
// leg_<n> (upper, pivot at the shoulder/hip, child of body) -> leg_<n>_lower (pivot at the knee/elbow) with the foot.
function quadLeg(M, s, n, Q) {
	const up = M.bone(`leg_${n}`, 'body', [s * Q.x, Q.top, Q.z]);
	const lo = M.bone(`leg_${n}_lower`, `leg_${n}`, [s * Q.x, Q.knee, Q.z]);
	const hw = Q.w / 2, hd = Q.d / 2;
	B(M, up, s * (Q.x - hw), Q.knee - 2, Q.z - hd, s * (Q.x + hw), Q.top + 4, Q.z + hd, 'arm', 'panel seam rivet');
	B(M, up, s * (Q.x + hw), Q.knee + 3, Q.z - hd + 2, s * (Q.x + hw + 1.5), Q.top, Q.z + hd - 2, 'armL', 'panel');
	C(M, up, [s * (Q.x + hw + 1.9), (Q.knee + Q.top) / 2 + 2, Q.z], [1, 4, 4], 'gold', '', { rot: [45, 0, 0] });
	C(M, lo, [s * Q.x, Q.knee, Q.z], [Q.w + 1.5, 6, Q.d * 0.8], 'gunD', 'vrib');
	B(M, lo, s * (Q.x - hw + 1), Q.foot, Q.z - hd + 1, s * (Q.x + hw - 1), Q.knee, Q.z + hd - 1, 'gun', 'rib');
	B(M, lo, s * (Q.x - hw + 0.5), Q.foot + 2, Q.z - hd - 0.5, s * (Q.x + hw - 0.5), Q.knee - 2, Q.z - hd + 2, 'arm', 'vseam');
	B(M, lo, s * (Q.x + hw - 1), Q.foot + 3, Q.z + hd - 3, s * (Q.x + hw), Q.knee - 3, Q.z + hd - 1, 'piston', '');
	B(M, lo, s * (Q.x - hw - 1.5), 0, Q.z - hd - 2, s * (Q.x + hw + 1.5), Q.foot, Q.z + hd + 1, 'gunD', 'sole');
	B(M, lo, s * (Q.x - hw - 1), Q.foot, Q.z - hd - 1.5, s * (Q.x + hw + 1), Q.foot + 3, Q.z + hd, 'arm', '');
	for (let i = 0; i < 3; i++) { const x = s * (Q.x - hw + (i + 0.5) * Q.w / 3); B(M, lo, x - Q.w / 8, 0, Q.z - hd - 5, x + Q.w / 8, Q.foot - 0.5, Q.z - hd - 1.5, 'silver', 'sole'); }
	return { up, lo };
}

// ================================================================ STEGO ZORD (blue)
function buildStego() {
	const M = mk('stego_zord', 'blue', 512, 1);
	M.bone('root', null, [0, 0, 0]);
	const body = M.bone('body', 'root', [0, 44, 0]);
	B(M, body, -20, 30, -32, 20, 58, 28, 'arm', 'panel seam');
	B(M, body, -17, 58, -24, 17, 63, 24, 'armD', 'stripe');
	B(M, body, -17, 26, -30, 17, 30, 24, 'gun', 'rib');
	B(M, body, -18, 32, -42, 18, 54, -31, 'arm', 'panel rivet');
	for (const s of [1, -1]) {
		B(M, body, s * 20, 34, -26, s * 22, 54, -4, 'armL', 'panel rivet');
		B(M, body, s * 20, 34, 2, s * 22, 54, 22, 'armL', 'panel rivet');
		B(M, body, s * 20, 40, -4, s * 21.5, 50, 2, 'gun', 'vent');
		B(M, body, s * 20.5, 54, -28, s * 21.5, 56, 26, 'gold', '');
		B(M, body, s * 15, 34, -43, s * 18.5, 50, -36, 'silver', 'vrib');
	}
	gem(M, body, [0, 44, -42], 3.5, 'front');
	B(M, body, -7, 54, -44, 7, 58, -32, 'gunD', 'vrib');
	B(M, body, -7, 58, -33, 7, 63, -30, 'gun', 'panel');
	for (const s of [1, -1]) B(M, body, s * 7, 54, -44, s * 8.5, 59, -30, 'gold', '');
	M.bone('seat', 'body', [0, 58, -38]);
	// the plates: two staggered rows of big diamond fins with glowing cores
	const plates = M.bone('plates', 'body', [0, 62, 0]);
	const Z = [-24, -12, 0, 12, 24], Hs = [14, 19, 23, 20, 15];
	for (const [s] of SIDES) Z.forEach((z0, i) => {
		const z = z0 + (s > 0 ? 0 : 6), h = Hs[i] * (s > 0 ? 1 : 0.92), cy = 61 + h * 0.3;
		C(M, plates, [s * 5, cy, z], [3.6, h * 0.8, h * 0.8], 'arm', 'panel', { rot: [45, 0, s * 10], pivot: [s * 5, 60, z] });
		C(M, plates, [s * 5, cy, z], [3, h, h], 'silver', '', { rot: [45, 0, s * 10], pivot: [s * 5, 60, z] });
		C(M, plates, [s * 5, cy, z], [4.2, h * 0.3, h * 0.3], 'glow', '', { rot: [45, 0, s * 10], pivot: [s * 5, 60, z] });
	});
	const neck = M.bone('neck', 'body', [0, 42, -42]);
	B(M, neck, -10, 30, -56, 10, 48, -41, 'arm', 'panel seam');
	B(M, neck, -8, 27, -54, 8, 31, -42, 'gun', 'rib');
	const head = M.bone('head', 'neck', [0, 38, -56]);
	B(M, head, -9, 26, -74, 9, 42, -55, 'arm', 'panel rivet');
	B(M, head, -7, 25, -84, 7, 36, -73, 'arm', 'panel');
	B(M, head, -6, 24, -87, 6, 33, -84, 'silver', '');
	B(M, head, -6, 36, -84, 6, 39, -62, 'armD', 'stripe');
	for (const s of [1, -1]) {
		B(M, head, s * 8, 34, -72, s * 9.6, 38, -65, 'eye', '');
		B(M, head, s * 5, 40, -74, s * 10, 44, -62, 'armD', '');
		B(M, head, s * 9, 28, -64, s * 10, 33, -56, 'gun', 'vent');
		teeth(M, head, s * 6, 25, -83, -66, 2.4, -1, 1.3, 2.8);
	}
	B(M, head, -6.5, 24.6, -82, 6.5, 26, -60, 'mouthIn', '');
	B(M, head, -4, 22, -62, 4, 27, -59, 'glow', '');
	gem(M, head, [0, 44, -68], 2.5, 'up');
	const jaw = M.bone('jaw', 'head', [0, 26, -60]);
	B(M, jaw, -6.5, 19, -85, 6.5, 25, -60, 'arm', 'panel');
	B(M, jaw, -5, 18, -82, 5, 19, -62, 'gun', 'rib');
	B(M, jaw, -6, 24.6, -84, 6, 25.3, -62, 'mouthIn', '');
	B(M, jaw, -6, 19, -87, 6, 25, -85, 'silver', '');
	M.bone('mouth', 'head', [0, 26, -88]);
	quadLeg(M, 1, 'front_left', { x: 15, top: 40, knee: 20, foot: 4, z: -26, w: 11, d: 12 });
	quadLeg(M, -1, 'front_right', { x: 15, top: 40, knee: 20, foot: 4, z: -26, w: 11, d: 12 });
	quadLeg(M, 1, 'back_left', { x: 15, top: 46, knee: 22, foot: 4, z: 16, w: 13, d: 15 });
	quadLeg(M, -1, 'back_right', { x: 15, top: 46, knee: 22, foot: 4, z: 16, w: 13, d: 15 });
	tailChain(M, 'body', [[28, 40, 12, 38, 56], [40, 52, 8, 40, 52], [52, 63, 5, 42, 50]], { fins: false });
	const t3 = M.B.tail3;
	B(M, t3, -3, 43, 63, 3, 49, 67, 'silver', '');
	for (const s of [1, -1]) for (const [z, dz] of [[56, 6], [62, 10]]) taper(M, t3, [[s * 4, 47, z], [s * 10, 53, z + dz * 0.5], [s * 15, 57, z + dz]], [3, 2], 'claw', '');
	return finalise(M, 0.98);
}
function stegoClips(an, M) {
	const stand = {};
	const roar = { body: [-6, 0, 0], neck: [-18, 0, 0], head: [-16, 0, 0], jaw: [34, 0, 0], ...tailUp(-6) };
	const S = {
		Hpx: M.dims.h * 16, stand, roar,
		biteWind: { neck: [-10, 0, 0], head: [-10, 0, 0], jaw: [30, 0, 0] },
		biteHit: { body: [4, 0, 0], neck: [12, 0, 0], head: [10, 0, 0], ...tailUp(6) },
		signature: [ // TAIL-PLATE SWIPE SPIN: wind the tail, whip the whole body round
			[0, stand],
			[0.4, P(crouchQ(0.4), { body: [0, -25, 0], neck: [6, 20, 0], head: [4, 14, 0], tail: [-4, 30, 0], tail2: [-2, 30, 0], tail3: [0, 30, 0] }), 'easeoutquad'],
			[0.7, P(crouchQ(0.3), { body: [0, 150, 0], neck: [4, -10, 0], head: [0, -10, 0], tail: [-8, -40, 0], tail2: [-6, -40, 0], tail3: [-4, -40, 0] }), 'easeincubic'],
			[0.95, P({ body: [0, 300, 0], tail: [-4, -20, 0], tail2: [-4, -10, 0], tail3: [0, 0, 0] }), 'easeoutquad'],
			[1.2, P({ body: [0, 360, 0], tail: [0, 10, 0], tail2: [0, 14, 0], tail3: [0, 18, 0] }), 'easeinoutsine'],
			[1.5, { body: [0, 360, 0] }, 'easeinoutsine'],
		],
		finisher: [ // plates glow-raise, rear, slam
			[0, stand],
			[0.6, P(crouchQ(0.5), { plates: [0, 0, 0], neck: [10, 0, 0], head: [10, 0, 0], ...tailUp(8) }), 'easeinoutsine'],
			[1.4, P({ body: [-26, 0, 0], leg_back_left: [26, 0, 0], leg_back_right: [26, 0, 0], leg_front_left: [-20, 0, 0], leg_front_right: [-20, 0, 0], leg_front_left_lower: [40, 0, 0], leg_front_right_lower: [40, 0, 0], neck: [-14, 0, 0], head: [-16, 0, 0], jaw: [30, 0, 0], ...tailUp(14) }), 'easeoutquad'],
			[1.75, P({ body: [-30, 0, 0], leg_back_left: [28, 0, 0], leg_back_right: [28, 0, 0], leg_front_left: [-26, 0, 0], leg_front_right: [-26, 0, 0], leg_front_left_lower: [46, 0, 0], leg_front_right_lower: [46, 0, 0], neck: [-18, 0, 0], head: [-20, 0, 0], jaw: [36, 0, 0], ...tailUp(16) }), 'easeinoutsine'],
			[2.0, P(crouchQ(0.8), { body: [8, 0, 0], neck: [16, 0, 0], head: [12, 0, 0], jaw: [0, 0, 0], ...tailUp(-10) }), 'easeincubic'],
			[2.3, P(crouchQ(0.6), { body: [4, 0, 0], neck: [10, 0, 0], head: [8, 0, 0], ...tailUp(-4) }), 'easeoutquad'],
			[3.0, stand, 'easeinoutsine'],
		],
		finOpts: { scaleKeys: { plates: [[0, 1], [12, 1], [28, 1.3, 'easeoutback'], [40, 1.3], [46, 1, 'easeinoutsine'], [60, 1]] } },
	};
	quadClips(an, S);
}

// ================================================================ TRICERA ZORD (pink)
function buildTricera() {
	const M = mk('tricera_zord', 'pink', 512, 1);
	M.bone('root', null, [0, 0, 0]);
	const body = M.bone('body', 'root', [0, 40, 4]);
	B(M, body, -20, 26, -28, 20, 56, 30, 'arm', 'panel seam');
	B(M, body, -16, 56, -20, 16, 60, 24, 'armD', 'stripe');
	B(M, body, -17, 22, -26, 17, 26, 26, 'gun', 'rib');
	for (const s of [1, -1]) {
		B(M, body, s * 20, 30, -24, s * 22, 52, -2, 'armL', 'panel rivet');
		B(M, body, s * 20, 30, 4, s * 22, 52, 26, 'armL', 'panel rivet');
		B(M, body, s * 20, 36, -2, s * 21.5, 46, 4, 'gun', 'vent');
		B(M, body, s * 20.5, 52, -26, s * 21.5, 54, 28, 'gold', '');
		for (let i = 0; i < 3; i++) C(M, body, [s * 8, 61, -8 + i * 12], [1.4, 5, 5], 'silver', '', { rot: [45, 0, 0] });
	}
	B(M, body, -7, 60, -6, 7, 63, 8, 'gunD', 'vrib');
	B(M, body, -7, 63, 6, 7, 68, 9, 'gun', 'panel');
	for (const s of [1, -1]) B(M, body, s * 7, 60, -6, s * 8.5, 65, 9, 'gold', '');
	M.bone('seat', 'body', [0, 63, 1]);
	const neck = M.bone('neck', 'body', [0, 42, -28]);
	B(M, neck, -14, 28, -38, 14, 52, -26, 'arm', 'panel');
	B(M, neck, -12, 25, -36, 12, 29, -27, 'gun', 'rib');
	const head = M.bone('head', 'neck', [0, 42, -36]);
	B(M, head, -14, 28, -62, 14, 50, -36, 'arm', 'panel rivet');
	B(M, head, -8, 24, -76, 8, 42, -61, 'arm', 'panel');
	B(M, head, -6, 18, -80, 6, 30, -74, 'silver', '');
	B(M, head, -6, 42, -74, 6, 45, -58, 'armD', 'stripe');
	for (const s of [1, -1]) {
		B(M, head, s * 13, 40, -58, s * 14.6, 44, -50, 'eye', '');
		B(M, head, s * 9, 44, -60, s * 14.5, 47, -48, 'armD', '');
		B(M, head, s * 14, 30, -50, s * 15, 38, -38, 'gun', 'vent');
		B(M, head, s * 8, 24, -74, s * 9, 34, -62, 'silver', 'vrib');
		// brow horns
		B(M, head, s * 5, 46, -60, s * 12, 52, -52, 'arm', '');
		taper(M, head, [[s * 8.5, 50, -56], [s * 9.5, 54, -66], [s * 10.5, 57.5, -76], [s * 11, 59.5, -86]], [5, 3.6, 2.2], 'silver', '');
	}
	gem(M, head, [0, 50, -58], 3, 'up');
	// the frill: layered plates tilted back, gold studs around the rim, a glowing seam
	const frill = M.bone('frill', 'head', [0, 44, -39]);
	const fr = { rot: [-28, 0, 0], pivot: [0, 44, -39] };
	B(M, frill, -30, 40, -38, 30, 74, -35, 'armD', '', fr);
	B(M, frill, -27, 42, -41, 27, 71, -38, 'arm', 'panel seam', fr);
	B(M, frill, -10, 50, -42, 10, 66, -40.5, 'silver', 'panel', fr);
	for (let i = 0; i < 7; i++) { const a = (i / 6 - 0.5) * Math.PI * 0.9; C(M, frill, [Math.sin(a) * 27, 58 + Math.cos(a) * 14, -36.5], [4, 4, 4], 'gold', '', { rot: [-28, 0, 45], pivot: [0, 44, -39] }); }
	
	// the nose drill: mount tilted up, drill spins on its own Z axis
	const mount = M.bone('horn_mount', 'head', [0, 37, -76], [-18, 0, 0]);
	B(M, mount, -5, 32, -79, 5, 42, -75, 'gold', 'vrib');
	const drill = M.bone('drill', 'horn_mount', [0, 37, -77]);
	const layers = 6;
	for (let i = 0; i < layers; i++) {
		const r = 8.5 * (1 - i / layers) + 1.2, z0 = -79 - i * 3.6, z1 = z0 - 3.8;
		C(M, drill, [0, 37, (z0 + z1) / 2], [r, r, 3.8], i % 2 ? 'arm' : 'silver', '', { rot: [0, 0, (i * 22.5) % 90], pivot: [0, 37, (z0 + z1) / 2] });
	}
	C(M, drill, [0, 37, -79 - layers * 3.6 - 1.5], [1.6, 1.6, 3], 'glow', '');
	const jaw = M.bone('jaw', 'head', [0, 28, -60]);
	B(M, jaw, -7, 18, -74, 7, 24, -60, 'arm', 'panel');
	B(M, jaw, -6, 17, -72, 6, 18, -62, 'gun', 'rib');
	B(M, jaw, -5, 18, -76, 5, 23, -74, 'silver', '');
	B(M, head, -6, 23.6, -74, 6, 24.6, -62, 'mouthIn', '');
	B(M, head, -4, 21, -63, 4, 26, -60, 'glow', '');
	M.bone('mouth', 'head', [0, 32, -84]);
	quadLeg(M, 1, 'front_left', { x: 15, top: 36, knee: 18, foot: 4, z: -18, w: 12, d: 12 });
	quadLeg(M, -1, 'front_right', { x: 15, top: 36, knee: 18, foot: 4, z: -18, w: 12, d: 12 });
	quadLeg(M, 1, 'back_left', { x: 15, top: 40, knee: 20, foot: 4, z: 18, w: 13, d: 14 });
	quadLeg(M, -1, 'back_right', { x: 15, top: 40, knee: 20, foot: 4, z: 18, w: 13, d: 14 });
	tailChain(M, 'body', [[30, 40, 9, 36, 52], [40, 49, 6.5, 38, 50], [49, 57, 4, 40, 47]]);
	return finalise(M, 0.92);
}
function triceraClips(an, M) {
	const stand = {};
	const roar = { body: [-6, 0, 0], neck: [-16, 0, 0], head: [-18, 0, 0], jaw: [32, 0, 0], ...tailUp(-6) };
	const spin = (a, b, t0, t1) => ({ drill: [0, 0, a] }); // helper for readability
	const ram = { body: [4, 0, 0], neck: [6, 0, 0], head: [4, 0, 0] };
	const S = {
		Hpx: M.dims.h * 16, stand, roar,
		biteWind: { neck: [-12, 0, 0], head: [-12, 0, 0], jaw: [30, 0, 0] },
		biteHit: { body: [4, 0, 0], neck: [14, 0, 0], head: [14, 0, 0], ...tailUp(6) },
		chargeExtra: { drill: [0, 0, 0] },
		signature: [ // DRILL RAM: head down, spinning drill driven forward
			[0, stand],
			[0.35, P(crouchQ(0.6), { body: [-4, 0, 0], neck: [-8, 0, 0], head: [-10, 0, 0], drill: [0, 0, 360], ...tailUp(10) }), 'easeoutquad'],
			[0.7, P(ram, { leg_front_left: [-30, 0, 0], leg_front_right: [-30, 0, 0], leg_back_left: [30, 0, 0], leg_back_right: [30, 0, 0], drill: [0, 0, 1260], ...tailUp(-8) }), 'easeincubic'],
			[0.9, P(ram, { leg_front_left: [-24, 0, 0], leg_front_right: [-24, 0, 0], leg_back_left: [24, 0, 0], leg_back_right: [24, 0, 0], drill: [0, 0, 1800], ...tailUp(-6) }), 'linear'],
			[1.5, { drill: [0, 0, 2520] }, 'easeoutquad'],
		],
		finisher: [ // DRILL CHARGE SPIN: paw the ground, the drill screams up, then a corkscrew charge
			[0, stand],
			[0.4, P(crouchQ(0.5), { body: [-6, 0, 0], leg_front_right: [-40, 0, 0], leg_front_right_lower: [60, 0, 0], neck: [6, 0, 0], head: [10, 0, 0], drill: [0, 0, 360] }), 'easeinoutsine'],
			[0.8, P(crouchQ(0.5), { leg_front_right: [10, 0, 0], neck: [10, 0, 0], head: [14, 0, 0], drill: [0, 0, 1080] }), 'easeinquad'],
			[1.2, P(crouchQ(0.5), { body: [-6, 0, 0], leg_front_left: [-40, 0, 0], leg_front_left_lower: [60, 0, 0], neck: [6, 0, 0], head: [10, 0, 0], drill: [0, 0, 2160] }), 'linear'],
			[1.6, P(crouchQ(0.9), ram, { drill: [0, 0, 3600], ...tailUp(12) }), 'linear'],
			[2.0, P(ram, { body: [6, 0, 24], leg_front_left: [-36, 0, 0], leg_front_right: [-36, 0, 0], leg_back_left: [36, 0, 0], leg_back_right: [36, 0, 0], drill: [0, 0, 5400], ...tailUp(-10), $y: 10 }), 'linear'],
			[2.3, P(ram, { body: [4, 0, -12], drill: [0, 0, 6840] }), 'linear'],
			[3.0, { drill: [0, 0, 7920] }, 'easeoutquad'],
		],
	};
	quadClips(an, S);
	// the charge loop keeps the drill spinning
	const ch = an.clips.charge;
	ch.frames.forEach(f => { f.pose.drill = [0, 0, 1440 * f.t / ch.len]; });
}
if (WANT('stego')) unit('stego_zord', buildStego, stegoClips, ZORD_ACTIONS('TAIL SWIPE', 'PLATE SLAM'));
if (WANT('tricera')) unit('tricera_zord', buildTricera, triceraClips, ZORD_ACTIONS('DRILL RAM', 'DRILL CHARGE'));

// ================================================================ DINO CHARGE MEGAZORD (20 blocks)
function buildMega() {
	const M = mk('dino_megazord', 'red', 1024, 1.25);
	M.bone('root', null, [0, 0, 0]);
	// ---- legs (root children: hip -> knee -> ankle)
	for (const [s, n] of SIDES) {
		const th = M.bone(`leg_${n}`, 'root', [s * 24, 158, 0]);
		const lo = M.bone(`leg_${n}_lower`, `leg_${n}`, [s * 25, 102, 0]);
		const ft = M.bone(`foot_${n}`, `leg_${n}_lower`, [s * 25, 20, 0]);
		C(M, th, [s * 24, 156, 0], [30, 22, 28], 'gunD', 'vrib');
		B(M, th, s * 12, 106, -15, s * 38, 160, 15, 'arm', 'panel seam rivet');
		B(M, th, s * 14, 100, -12, s * 36, 110, 12, 'gun', 'rib');
		B(M, th, s * 38, 114, -12, s * 41, 156, 12, 'armL', 'panel rivet');
		B(M, th, s * 14, 120, -17, s * 36, 150, -15, 'armL', 'panel');
		B(M, th, s * 10, 140, -12, s * 12, 154, 12, 'gold', '');
		// knee: silver guard + the pink Tricera horns
		B(M, lo, s * 12, 90, -23, s * 38, 114, -12, 'silver', 'panel');
		C(M, lo, [s * 25, 102, 0], [28, 18, 24], 'gunD', 'vrib');
		B(M, lo, s * 17, 96, -26, s * 33, 110, -22, 'arm', 'panel', { pal: 'pink' });
		for (const dx of [-5, 5]) taper(M, lo, [[s * 25 + dx, 106, -24], [s * 25 + dx * 1.3, 113, -33], [s * 25 + dx * 1.5, 118, -42]], [6, 4, 2.4], dx * s > 0 ? 'arm' : 'arm', '', { pal: 'pink' });
		for (const dx of [-5, 5]) seg(M, lo, [s * 25 + dx * 1.5, 117.5, -41], [s * 25 + dx * 1.55, 119.5, -46], [1.8, 1.8], 'silver', '');
		C(M, lo, [s * 25, 103, -26.5], [5, 5, 1.6], 'gem', '', { pal: 'pink', rot: [0, 0, 45] });
		// shin
		B(M, lo, s * 13, 22, -16, s * 37, 92, 16, 'arm', 'panel seam');
		B(M, lo, s * 15, 30, -19, s * 35, 88, -16, 'armL', 'panel rivet');
		B(M, lo, s * 14, 30, 16, s * 36, 86, 19, 'gun', 'vent');
		B(M, lo, s * 37, 36, -10, s * 40, 84, 10, 'gun', 'rib');
		seg(M, lo, [s * 39, 40, 8], [s * 39, 84, 8], [2.4, 2.4], 'piston', '');
		B(M, lo, s * 12, 22, -17, s * 38, 28, 17, 'gold', '');
		// boot
		C(M, ft, [s * 25, 20, 0], [24, 12, 24], 'gunD', 'vrib');
		B(M, ft, s * 10, 0, -34, s * 40, 9, 24, 'gunD', 'sole');
		B(M, ft, s * 11, 9, -30, s * 39, 22, 18, 'arm', 'panel');
		B(M, ft, s * 12, 0, -42, s * 38, 13, -33, 'silver', 'panel');
		B(M, ft, s * 13, 13, -36, s * 37, 18, -28, 'armD', '');
		for (const dx of [-8, 0, 8]) taper(M, ft, [[s * 25 + dx, 8, -42], [s * 25 + dx, 4, -48], [s * 25 + dx, 0, -50]], [5, 3], 'claw', '');
		B(M, ft, s * 14, 0, 24, s * 36, 10, 30, 'gun', 'sole');
	}
	// ---- pelvis / waist
	const body = M.bone('body', 'root', [0, 158, 0]);
	B(M, body, -30, 144, -17, 30, 170, 17, 'arm', 'panel');
	B(M, body, -12, 128, -19, 12, 160, -14, 'silver', 'panel');
	B(M, body, -10, 132, 12, 10, 160, 19, 'gunD', 'rib');
	B(M, body, -34, 168, -20, 34, 180, 20, 'gun', 'rivet');
	B(M, body, -11, 163, -24, 11, 185, -20, 'gold', 'panel');
	C(M, body, [0, 174, -24.6], [8, 8, 1.8], 'gem', '', { rot: [0, 0, 45] });
	for (const s of [1, -1]) {
		B(M, body, s * 30, 132, -15, s * 37, 170, 15, 'armD', 'panel');
		B(M, body, s * 37, 138, -10, s * 38.5, 166, 10, 'gold', '');
	}
	// ---- torso
	const torso = M.bone('torso', 'body', [0, 178, 0]);
	B(M, torso, -24, 176, -15, 24, 208, 15, 'gunD', 'rib');
	for (let i = 0; i < 3; i++) for (const s of [1, -1]) B(M, torso, s * 2, 180 + i * 9, -17, s * 16, 187 + i * 9, -15, 'silver', '');
	B(M, torso, -44, 204, -22, 44, 262, 22, 'arm', 'panel seam');
	B(M, torso, -40, 206, 22, 40, 256, 28, 'arm', 'panel rivet');
	B(M, torso, -36, 258, -18, 36, 268, 18, 'armD', 'panel');
	B(M, torso, -38, 256, 18, 38, 262, 34, 'gun', 'vrib');
	for (const s of [1, -1]) {
		B(M, torso, s * 44, 210, -18, s * 47, 250, 18, 'silver', 'panel rivet');
		B(M, torso, s * 26, 206, 28, s * 38, 252, 32, 'gun', 'vent');
		B(M, torso, s * 26, 252, 28, s * 38, 256, 34, 'glow', '');
		B(M, torso, s * 30, 204, -24, s * 44, 212, -22, 'gold', '');
		B(M, torso, s * 36, 220, -23, s * 44, 256, -22, 'silver', 'vrib');
	}
	// back: the T-Rex tail hangs down the back as armour
	const bt = M.bone('back_tail', 'torso', [0, 236, 32]);
	B(M, bt, -14, 206, 28, 14, 240, 38, 'arm', 'panel seam');
	B(M, bt, -10, 178, 30, 10, 210, 40, 'arm', 'panel');
	B(M, bt, -6, 156, 32, 6, 182, 42, 'arm', '');
	for (let i = 0; i < 5; i++) C(M, bt, [0, 232 - i * 18, 40 + i * 0.8], [3, 9, 9], i % 2 ? 'gold' : 'silver', '', { rot: [45, 0, 0] });
	// ---- the T-Rex head as the chest plate, hinged jaw, the beam in its mouth
	const ch = M.bone('chest_head', 'torso', [0, 256, -24]);
	B(M, ch, -30, 222, -46, 30, 258, -22, 'arm', 'panel rivet');
	B(M, ch, -24, 218, -62, 24, 244, -45, 'arm', 'panel');
	B(M, ch, -20, 244, -58, 20, 249, -32, 'armD', 'stripe');
	B(M, ch, -19, 222, -64.5, 19, 240, -62, 'silver', 'panel');
	for (const s of [1, -1]) {
		B(M, ch, s * 22, 250, -46, s * 31, 258, -30, 'armD', '');
		B(M, ch, s * 28, 238, -44, s * 31.6, 249, -30, 'gunD', '');
		B(M, ch, s * 30.4, 240, -42, s * 32, 247, -32, 'eye', '');
		B(M, ch, s * 23, 222, -58, s * 25, 238, -46, 'silver', 'vrib');
		teeth(M, ch, s * 21, 218, -60, -34, 6, -1, 2.6, 4.4);
		taper(M, ch, [[s * 20, 256, -28], [s * 26, 266, -22], [s * 30, 270, -16]], [5, 3.4], 'silver', '');
	}
	teethX(M, ch, -16, 16, 218, -60.5, 6, -1, 2.8, 4.2);
	gem(M, ch, [0, 258, -40], 4.5, 'up');
	B(M, ch, -21, 200, -34, 21, 222, -30, 'mouthGlow', '');
	B(M, ch, -21, 217, -60, 21, 219, -32, 'mouthIn', '');
	M.bone('beam_origin', 'chest_head', [0, 212, -44]);
	const cj = M.bone('chest_jaw', 'chest_head', [0, 220, -30]);
	B(M, cj, -22, 200, -60, 22, 216, -30, 'arm', 'panel');
	B(M, cj, -18, 197, -56, 18, 200, -34, 'gun', 'rib');
	B(M, cj, -18, 215.4, -58, 18, 216.4, -34, 'mouthIn', '');
	B(M, cj, -20, 200, -63, 20, 214, -60, 'silver', '');
	for (const s of [1, -1]) teeth(M, cj, s * 16.5, 216, -58, -36, 5, 1, 2.4, 4.4);
	M.bone('seat_pilot', 'torso', [0, 226, -8]);
	// ---- shoulder pads: Para (black, right) and Raptor (green, left)
	B(M, torso, -76, 246, -24, -40, 272, 24, 'arm', 'panel seam', { pal: 'black' });
	B(M, torso, -79, 240, -20, -73, 266, 20, 'armD', 'panel', { pal: 'black' });
	B(M, torso, -72, 272, -18, -44, 275, 18, 'gun', 'vrib');
	seg(M, torso, [-60, 270, 4], [-62, 290, 32], [8, 7], 'arm', 'seam', { pal: 'black' });
	seg(M, torso, [-62, 289, 30], [-62, 291, 37], [10, 9], 'silver', 'vrib');
	C(M, torso, [-62, 291.5, 38], [7, 7, 1.2], 'glow', '', { pal: 'black' });
	C(M, torso, [-79.5, 254, 0], [1.4, 7, 7], 'gem', '', { pal: 'black', rot: [45, 0, 0] });
	B(M, torso, 40, 246, -24, 76, 272, 24, 'arm', 'panel seam', { pal: 'green' });
	B(M, torso, 73, 240, -20, 79, 266, 20, 'armD', 'panel', { pal: 'green' });
	B(M, torso, 44, 272, -18, 72, 275, 18, 'gun', 'vrib');
	for (const z of [-12, 0, 12]) taper(M, torso, [[72, 268, z], [80, 278, z + 2], [84, 284, z + 5]], [5, 3], 'claw', '');
	C(M, torso, [79.5, 254, 0], [1.4, 7, 7], 'gem', '', { pal: 'green', rot: [45, 0, 0] });
	M.bone('seat_1', 'torso', [-58, 275, -8]);
	M.bone('seat_2', 'torso', [56, 275, -6]);
	M.bone('seat_3', 'torso', [-22, 262, 28]);
	M.bone('seat_4', 'torso', [22, 262, 28]);
	// ---- head: helmet, visor, gold crest
	const head = M.bone('head', 'torso', [0, 266, 0]);
	C(M, head, [0, 270, 0], [22, 12, 22], 'gunD', 'rib');
	B(M, head, -17, 274, -18, 17, 302, 16, 'arm', 'panel');
	B(M, head, -15, 280, -21, 15, 291, -18, 'visor', '');
	for (const s of [1, -1]) B(M, head, s * 3, 283, -21.6, s * 12, 287, -20.8, 'eye', '');
	B(M, head, -12, 273, -20, 12, 280, -17, 'silver', 'vrib');
	B(M, head, -16, 291, -22, 16, 295, -17, 'gold', '');
	for (const s of [1, -1]) {
		C(M, head, [s * 18, 286, -2], [4, 14, 14], 'silver', 'panel');
		C(M, head, [s * 20.2, 286, -2], [1, 6, 6], 'glow', '');
		taper(M, head, [[s * 18, 292, -6], [s * 22, 300, 0], [s * 24, 306, 8]], [4, 2.5], 'gold', '');
	}
	B(M, head, -3, 294, -23, 3, 306, -16, 'gold', '');
	seg(M, head, [0, 300, -20], [0, 314, -6], [6, 5], 'gold', '');
	seg(M, head, [0, 313, -8], [0, 320, 8], [5, 4], 'gold', '');
	gem(M, head, [0, 302, -18], 2.5, 'front');
	// ---- arms
	for (const [s, n] of SIDES) {
		const up = M.bone(`arm_${n}`, 'torso', [s * 58, 248, 0]);
		C(M, up, [s * 58, 246, 0], [26, 26, 26], 'gunD', 'vrib');
		B(M, up, s * 48, 196, -13, s * 68, 240, 13, 'arm', 'panel seam');
		B(M, up, s * 50, 200, -15, s * 66, 230, -13, 'armL', '');
		const lo = M.bone(`arm_${n}_lower`, `arm_${n}`, [s * 58, 194, 0]);
		C(M, lo, [s * 58, 194, 0], [22, 16, 22], 'gunD', 'vrib');
		B(M, lo, s * 46, 146, -15, s * 70, 190, 15, 'arm', 'panel seam');
		B(M, lo, s * 45, 140, -16, s * 71, 149, 16, 'silver', 'rivet');
		B(M, lo, s * 45, 186, -16, s * 71, 190, 16, 'gold', '');
		const hd = M.bone(`hand_${n}`, `arm_${n}_lower`, [s * 58, 138, 0]);
		B(M, hd, s * 49, 116, -12, s * 67, 140, 12, 'gunD', 'vrib');
		B(M, hd, s * 48, 120, -14, s * 68, 136, -11, 'silver', '');
		B(M, hd, s * 47, 122, -10, s * 49, 134, 6, 'gun', '');
	}
	// the Dino Charge Megazord sword (right hand, blade forward)
	const sw = M.bone('sword', 'hand_right', [-58, 127, 0]);
	B(M, sw, -61.5, 122, -16, -54.5, 132, 22, 'arm', 'vrib');
	B(M, sw, -63, 120, 22, -53, 134, 28, 'gold', 'panel');
	C(M, sw, [-58, 127, 29.5], [6, 6, 3], 'gem', '', { rot: [0, 0, 45] });
	B(M, sw, -64, 110, -22, -52, 144, -15, 'gold', 'panel');
	B(M, sw, -63, 116, -24, -53, 138, -21, 'arm', '');
	taper(M, sw, [[-58, 144, -19], [-58, 152, -26], [-58, 155, -34]], [5, 3], 'gold', '');
	taper(M, sw, [[-58, 110, -19], [-58, 102, -26], [-58, 99, -34]], [5, 3], 'gold', '');
	C(M, sw, [-58, 127, -24.6], [5, 5, 1.4], 'gem', '', { rot: [0, 0, 45] });
	B(M, sw, -59.6, 118, -120, -56.4, 136, -24, 'silver', 'fuller');
	B(M, sw, -58.8, 136, -118, -57.2, 137.4, -24, 'edge', '');
	B(M, sw, -58.8, 116.6, -118, -57.2, 118, -24, 'edge', '');
	B(M, sw, -60, 126.4, -110, -56, 127.6, -32, 'gun', '');
	C(M, sw, [-58, 127, -120], [3.2, 13.4, 13.4], 'silver', '', { rot: [45, 0, 0] });
	C(M, sw, [-58, 127, -120.6], [1.6, 14.4, 14.4], 'edge', '', { rot: [45, 0, 0] });
	M.bone('sword_tip', 'sword', [-58, 127, -130]);
	// the Stego shield on the left forearm
	const sh = M.bone('shield', 'arm_left_lower', [72, 166, 0]);
	B(M, sh, 71, 122, -34, 74, 210, 34, 'silver', 'panel');
	B(M, sh, 74, 126, -30, 79, 206, 30, 'arm', 'panel seam rivet', { pal: 'blue' });
	B(M, sh, 79, 140, -18, 81, 192, 18, 'armD', 'chev', { pal: 'blue' });
	for (const [y, h] of [[196, 16], [176, 20], [154, 16]]) {
		C(M, sh, [82, y, 0], [4, h, h], 'arm', 'panel', { pal: 'blue', rot: [45, 0, 0] });
		C(M, sh, [82, y, 0], [5.2, h * 0.35, h * 0.35], 'glow', '', { pal: 'blue', rot: [45, 0, 0] });
	}
	for (const z of [-22, 22]) taper(M, sh, [[76, 124, z], [78, 114, z * 1.1], [79, 106, z * 1.25]], [4, 2.5], 'claw', '');
	gem(M, sh, [81, 166, -24], 3, 1, 'blue');
	gem(M, sh, [81, 166, 24], 3, 1, 'blue');
	const dc = require('./lib_geo_deconflict.js').deconflict(M); // v0.18.8: no z-fighting faces
	console.log('  deconflict', JSON.stringify(dc));
	return finalise(M, 1);
}
function megaClips(an, M) {
	const IDLE = { arm_right: [-14, 0, 4], arm_right_lower: [-30, 0, 0], sword: [84, 0, 0], arm_left: [-8, 0, -6], arm_left_lower: [-40, 0, 0], leg_left: [0, 0, -3], leg_right: [0, 0, 3], foot_left: [0, 0, 3], foot_right: [0, 0, -3] };
	const noArmR = Object.assign({}, IDLE); delete noArmR.arm_right; delete noArmR.arm_right_lower; delete noArmR.sword;
	const crouch = k => ({ leg_left: [-18 * k, 0, -3], leg_right: [-18 * k, 0, 3], leg_left_lower: [34 * k, 0, 0], leg_right_lower: [34 * k, 0, 0], foot_left: [-16 * k, 0, 3], foot_right: [-16 * k, 0, -3], body: [6 * k, 0, 0] });
	an.sclip('idle', 4.0, true, [
		[0, IDLE],
		[1.0, P(IDLE, { torso: [-1.5, 0, 0], head: [-2, 8, 0], arm_left_lower: [-3, 0, 0], arm_right: [-2, 0, 0] }), 'easeinoutsine'],
		[2.0, P(IDLE, { torso: [0.5, 0, 0], head: [1, 0, 0] }), 'easeinoutsine'],
		[3.0, P(IDLE, { torso: [-1.5, 0, 0], head: [-2, -8, 0], arm_left_lower: [-3, 0, 0], arm_right: [-2, 0, 0] }), 'easeinoutsine'],
		[4.0, IDLE, 'easeinoutsine'],
	]);
	cyc(an, 'walk', 2.0, 12, ph => {
		const g = bipedGait({ arms: false }, ph, { amp: 20, knee: 34, yaw: 0 });
		return P(IDLE, g, { body: [2, 0, 3 * Math.sin(ph)], torso: [0, -5 * Math.sin(ph), -2 * Math.sin(ph)], arm_left: [8 * Math.sin(ph + Math.PI), 0, 0], arm_right: [8 * Math.sin(ph), 0, 0], head: [-1.5 * Math.sin(2 * ph), 4 * Math.sin(ph), 0] });
	});
	const twist = y => ({ torso: [0, y, 0] });
	an.sclip('sword_combo', 1.6, false, [
		[0, IDLE],
		[0.18, P(noArmR, crouch(0.3), twist(30), { arm_right: [-160, 0, -10], arm_right_lower: [-20, 0, 0], sword: [70, 0, 0], arm_left: [-30, 0, -10] }), 'easeoutquad'],
		[0.35, P(noArmR, crouch(0.6), twist(-24), { torso: [14, -24, 0], arm_right: [-50, 0, 34], arm_right_lower: [-10, 0, 0], sword: [80, 0, 0], arm_left: [10, 0, -20] }), 'easeincubic'],
		[0.6, P(noArmR, crouch(0.5), twist(-40), { arm_right: [-90, -40, 0], arm_right_lower: [0, 0, 0], sword: [90, 0, 0] }), 'easeinoutsine'],
		[0.8, P(noArmR, crouch(0.6), twist(36), { arm_right: [-90, 70, 0], arm_right_lower: [0, 0, 0], sword: [90, 0, 0], arm_left: [-20, 0, -30] }), 'easeincubic'],
		[1.1, P(noArmR, crouch(0.3), twist(0), { torso: [-10, 0, 0], arm_right: [-172, 0, 0], arm_right_lower: [-20, 0, 0], sword: [80, 0, 0], arm_left: [-150, 0, -10], arm_left_lower: [-30, 0, 0] }), 'easeinoutsine'],
		[1.3, P(noArmR, crouch(0.9), { torso: [24, 0, 0], arm_right: [-60, 0, 0], arm_right_lower: [0, 0, 0], sword: [90, 0, 0], arm_left: [-60, 0, -10], arm_left_lower: [-10, 0, 0] }), 'easeincubic'],
		[1.6, IDLE, 'easeinoutsine'],
	]);
	const BRACE = { leg_left: [-10, 0, -10], leg_right: [10, 0, 10], leg_left_lower: [24, 0, 0], leg_right_lower: [14, 0, 0], foot_left: [-12, 0, 10], foot_right: [-22, 0, -10], torso: [-10, 0, 0], body: [2, 0, 0], head: [-8, 0, 0], arm_left: [14, 0, -34], arm_left_lower: [-50, 0, 0], arm_right: [14, 0, 34], arm_right_lower: [-40, 0, 0], sword: [84, 0, 0] };
	an.sclip('roar_beam', 3.0, false, [
		[0, IDLE],
		[0.5, P(BRACE, { chest_jaw: [42, 0, 0], chest_head: [-4, 0, 0] }), 'easeoutback'],
		[1.0, P(BRACE, { chest_jaw: [44, 0, 0], chest_head: [-5, 0, 0], torso: [-1.5, 0, 0.8] }), 'easeinoutsine'],
		[1.5, P(BRACE, { chest_jaw: [42, 0, 0], chest_head: [-4, 0, 0], torso: [1.2, 0, -0.8] }), 'easeinoutsine'],
		[2.0, P(BRACE, { chest_jaw: [44, 0, 0], chest_head: [-5, 0, 0], torso: [-1.5, 0, 0.8] }), 'easeinoutsine'],
		[2.6, P(BRACE, { chest_jaw: [42, 0, 0], chest_head: [-4, 0, 0] }), 'easeinoutsine'],
		[3.0, IDLE, 'easeinoutsine'],
	]);
	an.sclip('stomp', 1.25, false, [
		[0, IDLE],
		[0.45, P(IDLE, { leg_right: [-62, 0, 6], leg_right_lower: [74, 0, 0], foot_right: [-8, 0, 0], leg_left_lower: [10, 0, 0], leg_left: [-6, 0, 0], torso: [-6, 0, 4], arm_left: [-10, 0, -30], arm_right: [-10, 0, 30] }), 'easeoutquad'],
		[0.7, P(IDLE, crouch(0.7), { leg_right: [-10, 0, 6], leg_right_lower: [16, 0, 0], foot_right: [-6, 0, 0], torso: [12, 0, 0], arm_left: [0, 0, -18], arm_right: [0, 0, 18] }), 'easeincubic'],
		[0.9, P(IDLE, crouch(0.6), { leg_right: [-10, 0, 6], leg_right_lower: [16, 0, 0], torso: [9, 0, 0] }), 'easeoutquad'],
		[1.25, IDLE, 'easeinoutsine'],
	]);
	const GUARD = P(crouch(1), { torso: [8, 0, 0], arm_left: [-72, 22, 0], arm_left_lower: [-14, 0, 0], shield: [0, 0, 90], arm_right: [-10, 0, 14], arm_right_lower: [-50, 0, 0], sword: [60, 0, 0], head: [6, 0, 0], leg_left: [-14, 0, -4], leg_right: [6, 0, 6] });
	an.sclip('guard', 1.0, true, [
		[0, GUARD],
		[0.5, P(GUARD, { torso: [1.2, 0, 0], arm_left: [-1.5, 0, 0], head: [1, 0, 0] }), 'easeinoutsine'],
	]);
	const UP = P(noArmR, { torso: [-12, 0, 0], head: [-14, 0, 0], arm_right: [-174, 0, 6], arm_right_lower: [-12, 0, 0], sword: [90, 0, 0], arm_left: [-164, 0, -16], arm_left_lower: [-14, 0, 0], leg_left: [-8, 0, -8], leg_right: [8, 0, 8], leg_left_lower: [10, 0, 0], leg_right_lower: [10, 0, 0] });
	const DOWN = P(noArmR, { body: [10, 0, 0], torso: [26, 0, 0], head: [-6, 0, 0], arm_right: [-46, 0, 0], arm_right_lower: [0, 0, 0], sword: [90, 0, 0], arm_left: [-40, 0, -12], arm_left_lower: [-10, 0, 0], leg_right: [-42, 0, 4], leg_right_lower: [56, 0, 0], foot_right: [-14, 0, 0], leg_left: [26, 0, -4], leg_left_lower: [26, 0, 0], foot_left: [-30, 0, 0] });
	an.sclip('final_strike', 4.0, false, [
		[0, IDLE],
		[1.2, UP, 'easeinoutsine'],
		[1.6, P(UP, { sword: [88, 0, 0], torso: [-13, 0, 0.6] }), 'easeinoutsine'],
		[2.0, P(UP, { sword: [92, 0, 0], torso: [-12, 0, -0.6] }), 'easeinoutsine'],
		[2.4, P(UP, { sword: [88, 0, 0], torso: [-14, 0, 0.6] }), 'easeinoutsine'],
		[2.75, P(UP, { torso: [-18, 0, 0], arm_right: [-8, 0, 0], arm_left: [-8, 0, 0] }), 'easeinoutsine'],
		[3.0, DOWN, 'easeincubic'],
		[3.4, P(DOWN, { torso: [-2, 0, 0] }), 'easeoutquad'],
		[4.0, IDLE, 'easeinoutsine'],
	]);
	const FOLD = { leg_left: [-72, 0, -4], leg_right: [-72, 0, 4], leg_left_lower: [128, 0, 0], leg_right_lower: [128, 0, 0], foot_left: [-56, 0, 0], foot_right: [-56, 0, 0], body: [34, 0, 0], torso: [30, 0, 0], chest_head: [12, 0, 0], arm_left: [-30, 0, 10], arm_right: [-30, 0, -10], arm_left_lower: [-120, 0, 0], arm_right_lower: [-120, 0, 0], sword: [84, 0, 0] };
	const HALF = P(lerpPose(FOLD, IDLE, 0.55));
	an.sclip('form', 6.0, false, [
		[0, FOLD],
		[0.8, P(FOLD, { torso: [32, 0, 1] }), 'easeinoutsine'],
		[2.2, P(HALF, { arm_left_lower: [-110, 0, 0], arm_right_lower: [-110, 0, 0], arm_left: [-20, 0, 6], arm_right: [-20, 0, -6] }), 'easeinoutsine'],
		[3.0, P(lerpPose(FOLD, IDLE, 0.92), { arm_left: [-10, 0, -30], arm_right: [-10, 0, 30], arm_left_lower: [-70, 0, 0], arm_right_lower: [-70, 0, 0] }), 'easeoutquad'],
		[3.6, P(IDLE, { arm_left: [0, 0, -40], arm_right: [0, 0, 40], arm_left_lower: [-20, 0, 0], arm_right_lower: [-20, 0, 0], chest_jaw: [30, 0, 0] }), 'easeinoutsine'],
		[4.1, P(IDLE, { arm_left: [0, 0, -36], arm_right: [0, 0, 36], arm_left_lower: [-20, 0, 0], arm_right_lower: [-20, 0, 0], chest_jaw: [0, 0, 0] }), 'easeincubic'],
		[4.5, P(IDLE, { arm_left: [0, 0, -36], arm_right: [0, 0, 36], arm_left_lower: [-20, 0, 0], arm_right_lower: [-20, 0, 0], head: [0, 0, 0] }), 'easeoutback'],
		[5.0, P(noArmR, { arm_right: [-60, 0, 50], arm_right_lower: [-20, 0, 0], sword: [90, 0, 0], torso: [0, 10, 0] }), 'easeoutquad'],
		[5.5, IDLE, 'easeinoutsine'],
		[6.0, IDLE, 'linear'],
	], { scaleKeys: {
		head: [[0, 0], [78, 0], [90, 1, 'easeoutback'], [120, 1]],
		sword: [[0, 0], [92, 0], [100, 1, 'easeoutback'], [120, 1]],
		arm_left: [[0, 0.55], [44, 0.75, 'easeinoutsine'], [68, 1, 'easeoutback'], [120, 1]],
		arm_right: [[0, 0.55], [44, 0.75, 'easeinoutsine'], [68, 1, 'easeoutback'], [120, 1]],
		chest_head: [[0, 0.7], [56, 0.7], [76, 1, 'easeoutback'], [120, 1]],
	} });
	const KNEEL = P(noArmR, { $ground: 'knees', leg_left: [-74, 0, -6], leg_left_lower: [116, 0, 0], foot_left: [-42, 0, 0], leg_right: [2, 0, 4], leg_right_lower: [92, 0, 0], foot_right: [-10, 0, 0], body: [8, 0, 0], torso: [14, 0, 0], head: [18, 0, 0], arm_right: [-40, 0, 6], arm_right_lower: [-40, 0, 0], sword: [140, 0, 0] });
	an.sclip('split', 2.0, false, [
		[0, IDLE],
		[0.6, KNEEL, 'easeinoutsine'],
		[1.0, P(KNEEL, { head: [6, 0, 0] }), 'easeinoutsine'],
		[1.6, P(lerpPose(KNEEL, FOLD, 0.7)), 'easeinoutsine'],
		[2.0, FOLD, 'easeinoutsine'],
	], { scaleKeys: {
		head: [[0, 1], [26, 1], [34, 0, 'easeinback'], [40, 0]],
		sword: [[0, 1], [20, 1], [26, 0, 'easeinback'], [40, 0]],
		arm_left: [[0, 1], [24, 1], [40, 0.55, 'easeinoutsine']],
		arm_right: [[0, 1], [24, 1], [40, 0.55, 'easeinoutsine']],
		chest_head: [[0, 1], [26, 1], [40, 0.7, 'easeinoutsine']],
	} });
	an.sclip('assist', 1.0, false, [
		[0, IDLE],
		[0.3, P(IDLE, { arm_left: [-82, 0, -4], arm_left_lower: [30, 0, 0], torso: [0, -14, 0], head: [-4, -10, 0] }), 'easeoutquad'],
		[0.7, P(IDLE, { arm_left: [-86, 0, -4], arm_left_lower: [32, 0, 0], torso: [0, -12, 0], head: [-4, -8, 0] }), 'easeinoutsine'],
		[1.0, IDLE, 'easeinoutsine'],
	]);
}
const MEGA_ACTIONS = [
	['ACTION: FINAL STRIKE 3.0', 'final_strike', 3.0, { yaw: 50, pitch: 6 }],
	['IDLE', 'idle', 1.0, { yaw: 30, pitch: 6 }], ['WALK 0.5', 'walk', 0.5, { yaw: 70, pitch: 6 }], ['WALK 1.5', 'walk', 1.5, { yaw: 70, pitch: 6 }],
	['COMBO 0.35', 'sword_combo', 0.35], ['COMBO 0.8', 'sword_combo', 0.8], ['COMBO 1.3', 'sword_combo', 1.3],
	['ROAR BEAM 1.0', 'roar_beam', 1.0, { yaw: 25, pitch: 6 }], ['STOMP 0.45', 'stomp', 0.45], ['STOMP 0.7', 'stomp', 0.7], ['GUARD', 'guard', 0, { yaw: 20, pitch: 6 }],
	['FINAL STRIKE 1.6', 'final_strike', 1.6], ['ASSIST 0.5', 'assist', 0.5, { yaw: 20, pitch: 6 }],
	['FORM 0', 'form', 0], ['FORM 2.2', 'form', 2.2], ['FORM 3.6', 'form', 3.6], ['FORM 5.0', 'form', 5.0], ['SPLIT 0.6', 'split', 0.6], ['SPLIT 1.6', 'split', 1.6],
];
if (WANT('mega')) unit('dino_megazord', buildMega, megaClips, MEGA_ACTIONS);

// ================================================================ lineup at true scale + rig notes
if (PREVIEWS && Object.keys(RESULTS).length > 1) {
	const order = ['raptor_zord', 'stego_zord', 'tricera_zord', 'para_zord', 'trex_zord', 'dino_megazord'].filter(id => RESULTS[id]);
	const items = []; let x = 0;
	for (const id of order) {
		const r = RESULTS[id];
		const G = loadBack(id, r.files, r.dims.h);
		const w = id === 'dino_megazord' ? r.dims.wid : r.dims.wid + 1;
		x += w / 2 + 1.5;
		items.push(poseItem(G, id, 'idle', 0, { pos: [x, 0, 0], yaw: id === 'dino_megazord' ? 0 : 90, noFloor: true }));
		x += w / 2 + (id === 'dino_megazord' ? 0 : 1.5);
	}
	const PL = buildPlayer();
	items.unshift({ model: PL, pose: {}, root: [0, 0, 0], pos: [0, 0, 0], noFloor: true });
	sheet(path.join(OUT, '00_lineup.png'), 'DINO CHARGE ZORDS - LINEUP AT TRUE SCALE', '1.8-BLOCK PLAYER, RAPTOR, STEGO, TRICERA, PARA, T-REX, DINO CHARGE MEGAZORD (20 BLOCKS)', [
		{ label: 'SIDE (ZORDS) / FRONT (MEGAZORD)', items, cam: { yaw: 0, pitch: 4 }, floor: [{ x: x / 2, z: 0, r: x * 0.6 }] },
	], { minW: 3000, maxW: 3400, panelH: 1100 });
}
if (Object.keys(RESULTS).length) {
	const NOTES = 'C:/Users/ethan/AppData/Local/Claude-Data/claude_pzs8sxrjxfjjc/side-session-notes/local_76c4863e-a24e-4510-86bd-4b9de9b73f20/dino-zords-rig.md';
	let md = '# Dino Charge Zords: rig notes (generated by scratchpad/gen_dino_zords_v0187.js)\n\n';
	md += 'Positions in BLOCKS relative to the entity origin (ground centre), model facing -Z, entity RIGHT side = -X, rest pose (no animation).\n';
	md += 'Model scale 1 (16 px = 1 block). Files: geo/dinocharge/<id>.geo.json, animations/dinocharge/<id>.animation.json, textures/entity/dinocharge/<id>.png + <id>_glowmask.png.\n\n';
	for (const [id, r] of Object.entries(RESULTS)) {
		const d = r.dims;
		const hbW = id === 'dino_megazord' ? 5.5 : Math.round(Math.min(d.len * 0.62, Math.max(d.wid + 0.6, d.len * 0.45)) * 4) / 4;
		const hbH = id === 'dino_megazord' ? 19.5 : Math.round(d.h * 0.85 * 4) / 4;
		md += `## ${id}\n- model size: ${d.len.toFixed(2)} long (z ${d.zlo.toFixed(2)}..${d.zhi.toFixed(2)}), ${d.wid.toFixed(2)} wide, ${d.h.toFixed(2)} tall\n- suggested hitbox: width ${hbW}, height ${hbH}\n`;
		md += `- texture ${r.verify.tex.join('x')}, ${r.verify.bones} bones, ${r.verify.cubes} cubes\n- locators: ${Object.entries(r.loc).map(([k, v]) => `\`${k}\` (${v.join(', ')})`).join('; ')}\n`;
		md += `- animations: ${Object.entries(r.verify.anims).map(([k, a]) => `${k} ${a.length}s${a.loop ? ' (loop)' : ''}`).join(', ')}\n\n`;
		r.hitbox = [hbW, hbH];
	}
	if (!ONLY) { fs.mkdirSync(path.dirname(NOTES), { recursive: true }); fs.writeFileSync(NOTES, md); console.log('wrote ' + NOTES); }
}
