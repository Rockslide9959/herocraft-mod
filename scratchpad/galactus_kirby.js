// v0.18.11: Galactus rebuilt after the user's comic picture (magenta pink + sky blue + heavy black ink, no letter G).
// Used by gen_galactus_models.js (buildGalactus / its shader); same bones, pivots, arm lengths, hands and measured height
// (126.045 px above the rig's floor line, the prong*/crest* bones left out) as before, so GalactusRig, the hit-boxes and the old clips still fit.
//   head: tall helmet, wider at the top, stepped front with a crescent, a brow bar, cheek guards, a pink mask round the eyes and
//   a bare lower face; two flat horns shaped "< >". Body: ribbed collar, U-shaped blue yoke (shoulder plates on their own
//   bones yoke_r / yoke_l, lifted by DevourerRenderer when an arm goes up), lens - disc - lens on the chest, ribbed torso, belt
//   with round pieces, a skirt with crossing straps (its halves hang on the thighs), muscular limbs, flared cuffs, ringed boots.
//   Extra bones, hidden unless the raid shows them: `cracks` (the helmet at 50 %) and `core_glow` (the open chest core).
// Everything is painted from rest-space positions, so a pattern runs on across neighbouring boxes and coplanar
// overlaps show the same colour.
'use strict';
const L = require('./lib_concept_models.js');
const { mix, mul, fbm, hash3, clamp, vadd, vsub, vsc, vnorm, vlen } = L;

const C = {
	pink: [255, 60, 146], pinkD: [244, 46, 130], pinkL: [255, 128, 188],
	blue: [44, 178, 252], blueD: [26, 124, 200], blueL: [126, 216, 255],
	ink: [16, 11, 24], face: [255, 222, 204], faceD: [214, 160, 146],
};
const EYE = { x: 2.9, y: 110.1 };
const SIDES = [[-1, 'r'], [1, 'l']];
// Measured on the user's picture (neck to belt = 34 units): the soles hang 78.7 below the belt's middle, so they lie at y = -16.
// GalactusRig's floor line stays y = 0: he grew downward, and everything from the hips up is where the raid expects it.
const SOLE = -16;
// the yoke's outline, front and back: one sweep from the squared shoulder plates into the lobes (|x|, y)
const YOKE_F = [[0, 90.2], [6, 90.0], [10.2, 88.9], [13.2, 90.4], [14.4, 93.2], [14.6, 100.5], [22.5, 100.5], [22.3, 93.0], [21.2, 87.2], [19.2, 82.0], [16.2, 79.0], [12.4, 78.0], [8.4, 78.8], [5, 80.2], [0, 80.4]];
const YOKE_B = [[0, 93.6], [9, 94.2], [12.6, 96.6], [13.4, 100.5], [22.5, 100.5], [22.1, 92.6], [20.6, 87.0], [17.6, 82.8], [11, 81.6], [0, 82.6]];
const within = (x, y, P) => { let c = false; for (let i = 0, j = P.length - 1; i < P.length; j = i++) if ((P[i][1] > y) !== (P[j][1] > y) && x < (P[j][0] - P[i][0]) * (y - P[i][1]) / (P[j][1] - P[i][1]) + P[i][0]) c = !c; return c; };

// ================================================================ geometry
function build(M, A, hand) {
	const box = (bone, x0, x1, y0, y1, z0, z1, mat, k = {}) => {
		const c = M.box(bone, x0, y0, z0, x1, y1, z1, mat, { paint: k.p || mat, seed: k.seed || Math.round(Math.abs(x0) * 7 + y0 * 3 + Math.abs(z0) * 5), rot: k.rot, pivot: k.pivot });
		c.k = k; if (k.den) c.den = k.den;
		return c;
	};
	// both sides: x measured outward from the middle
	const S = (s, bone, x0, x1, ...r) => s > 0 ? box(bone, x0, x1, ...r) : box(bone, -x1, -x0, ...r);
	// an upright eight-sided block (three crossed boxes), centred on cx
	const round = (bone, cx, hx, y0, y1, z0, z1, ch, mat, k = {}) => {
		const q = Object.assign({ ol: 'tb' }, k);
		box(bone, cx - hx + ch, cx + hx - ch, y0, y1, z0, z1, mat, q);
		box(bone, cx - hx, cx + hx, y0 + 0.07, y1 - 0.07, z0 + ch, z1 - ch, mat, q);
		box(bone, cx - hx + ch * 0.45, cx + hx - ch * 0.45, y0 + 0.14, y1 - 0.14, z0 + ch * 0.45, z1 - ch * 0.45, mat, q);
	};
	// a rounded muscle: crossed boxes whose corners lie on one ellipsoid (a little squared off)
	const blob = (bone, cx, cy, cz, rx, ry, rz, mat, k = {}) => {
		const q = Object.assign({ ol: 'none' }, k);
		for (const [a, b, c] of [[1, 0.56, 0.56], [0.56, 1, 0.54], [0.54, 0.56, 1], [0.86, 0.84, 0.5], [0.85, 0.52, 0.85], [0.52, 0.84, 0.86]])
			box(bone, cx - rx * a, cx + rx * a, cy - ry * b, cy + ry * b, cz - rz * c, cz + rz * c, mat, q);
	};
	// a disc facing front (dir -1) or back (+1): three crossed boxes
	const disc = (bone, cx, cy, rx, ry, z0, z1, mat, k = {}) => {
		const q = Object.assign({ ol: 'none', disc: [cx, cy, rx, ry] }, k);
		box(bone, cx - rx, cx + rx, cy - ry * (rx > 3.8 ? 0.32 : 0.45), cy + ry * (rx > 3.8 ? 0.32 : 0.45), z0, z1, mat, q);
		box(bone, cx - rx * 0.76, cx + rx * 0.76, cy - ry * 0.76, cy + ry * 0.76, z0 + 0.07, z1 - 0.07, mat, q);
		if (rx > 3.8) for (const [u, v, d] of [[0.9, 0.62, 0.21], [0.62, 0.9, 0.28]]) box(bone, cx - rx * u, cx + rx * u, cy - ry * v, cy + ry * v, z0 + d, z1 - d, mat, q);
		box(bone, cx - rx * (rx > 3.8 ? 0.32 : 0.45), cx + rx * (rx > 3.8 ? 0.32 : 0.45), cy - ry, cy + ry, z0 + 0.14, z1 - 0.14, mat, q);
	};

	// ---------------------------------------------------------------- head
	box('head', -6.2, 6.2, 100.8, 113, -8, 6, 'k_face', { p: 'face', den: 7, ol: 'none' });
	box('head', -0.95, 0.95, 106.5, 109.7, -8.95, -7.9, 'k_face', { p: 'nose', den: 7, ol: 'none' });
	const H = 'helmet', P = 'k_pink';
	M.bone(H, 'head', [0, EYE.y, 0]);
	round(H, 0, 8.7, 112.6, 119.2, -8.5, 9, 1.4, P, { p: 'dome', ol: 'none' });
	round(H, 0, 9.4, 118.6, 124.4, -8.6, 9.3, 1.8, P, { p: 'dome' });
	round(H, 0, 7.9, 124.2, 126.045, -7.6, 7.9, 1.6, P, { p: 'dome' });
	box(H, -5.9, 5.9, 112.4, 125.98, -9.5, -7, P, { p: 'front', ol: 'lr', den: 6 });
	box(H, -5.6, 5.6, 112.7, 120.4, -10.3, -9, P, { p: 'plate', ol: 'none', den: 6 });
	box(H, -3.9, 3.9, 120.2, 121.9, -10.24, -9, P, { p: 'plate', ol: 'none', den: 6 });
	box(H, -2.2, 2.2, 121.8, 122.9, -10.18, -9, P, { p: 'plate', ol: 'none', den: 6 });
	box(H, -5.8, 5.8, 114.4, 116.3, -12.2, -9.8, P, { p: 'bar', den: 6 });
	box(H, -5.2, 5.2, 112.0, 113.0, -9.1, -7.6, P, { p: 'lip', den: 6 });
	for (const [s] of SIDES) {
		S(s, H, 5.9, 8.0, 101.6, 113, -7.2, 8.6, P, { p: 'shell' });
		S(s, H, 5.7, 7.5, 104.8, 125.4, -9.0, -6.4, P, { p: 'pillar', ol: 'lr' });
		S(s, H, 4.9, 7.8, 104.8, 112.5, -9.9, -6.2, P, { p: 'cheek', den: 6 });
		S(s, H, 4.5, 6.8, 101.2, 105.0, -9.84, -6.0, P, { p: 'cheek', den: 6 });
		// the ears the horns grow from
		S(s, H, 8.1, 10.7, 104.4, 111.6, -3.6, 4.0, P, { p: 'ear' });
		S(s, H, 10.5, 12.0, 105.2, 110.2, -2.6, 3.0, P, { p: 'ear' });
		// the horn: out and up, then back in and up to a point (a mitred elbow and a stepped tip)
		const pr = `prong_${s > 0 ? 'l' : 'r'}`;
		M.bone(pr, H, [s * 10.9, 108, 0.2]);
		const E = [s * 20.3, 118.6, 0.2], lo = vnorm([s * -9.8, -11.2, 0]), up = vnorm([s * -9.9, 12.9, 0]), w = 4.5, ext = 1.85;
		const strip = (dir, len, d, u0, u1, from, k) => { // u0..u1 across the strip, from the inner to the outer edge
			const r = L.aimRot(dir), st = vsub(E, vsc(dir, from));
			const a = dir === up ? s : -s;
			const x0 = Math.min(a * u0, a * u1), x1 = Math.max(a * u0, a * u1);
			const c = M.box(pr, st[0] + x0, st[1], st[2] - d / 2, st[0] + x1, st[1] + len, st[2] + d / 2, P, { rot: r, pivot: st.slice(), paint: 'horn', seed: 31 });
			c.k = Object.assign({ p: 'horn', ol: 'all', horn: [st, len, u0, u1, a] }, k);
		};
		strip(lo, 15.6 + ext, 3.0, -w / 2, w / 2, ext, { low: 1, ol: 'lr' });
		const L0 = 14.2;
		strip(up, L0 + ext, 3.2, -w / 2, w / 2, ext, { ol: 'lr' });
		const N = 9, q = w / N; // slices, each a little longer toward the outer edge: an upright cut
		for (let i = 0; i < N; i++) strip(up, (i + 0.6) * q * 1.3 + 0.4, 3.2, -w / 2 + i * q, -w / 2 + (i + 1) * q, -(L0 - 0.4), { ol: 'none', tip: 1 });
			S(s, pr, 9.5, 10.15, 128.45, 135.9, -1.45, 1.85, P, { p: 'tipcap', ol: 'none' }); // the clean upright edge of the cut
	}
	box(H, -5.2, 5.2, 100.2, 102.3, -10.0, -5, P, { p: 'chin', den: 6 });
	box(H, -1.2, 1.2, 101.3, 103.2, -10.5, -8.6, P, { p: 'boss', den: 6 });
	box(H, -6.4, 6.4, 100.0, 104, -5.2, 8, P, { p: 'shell' });
	round(H, 0, 7.4, 100.0, 124.0, 7, 10.6, 1.4, P, { p: 'helmback' });
	round(H, 0, 8.6, 99.0, 103.6, 5.6, 11.8, 1.6, P, { p: 'nape' });
	// the crown rises in the crest bone, which the 60-block fit leaves out
	M.bone('crest', H, [0, 126, 0]);
	round('crest', 0, 5.7, 125.9, 128.5, -7.8, 6.2, 1.0, P, { p: 'dome' });
	round('crest', 0, 2.4, 128.3, 130.9, -8.3, 4.4, 0.7, P, { p: 'crown' });
	for (const [s] of SIDES) S(s, 'crest', 2.7, 5.3, 128.3, 129.6, -8.0, 2.6, P, { p: 'crown' });
	// the cracked helmet (raid stage 3, below half health): jagged splits of Power Cosmic over the front
	M.bone('cracks', 'crest', [0, 118, -10]); // under crest*: left out of the 60-block fit (it reads the boxes unrotated)
	const crack = (pts, z, w) => { for (let i = 0; i < pts.length - 1; i++) { const a = [pts[i][0], pts[i][1], z], b = [pts[i + 1][0], pts[i + 1][1], z]; const c = M.stick('cracks', a, vsub(b, a), vlen(vsub(b, a)) + 0.15, [w * (1 - 0.12 * i), 0.5], 'k_crack'); c.k = { ol: 'none' }; } };
	crack([[1.2, 126.0], [2.3, 123.6], [1.0, 121.6], [2.6, 119.4], [1.7, 116.4]], -10.4, 0.62);
	crack([[1.7, 116.4], [3.2, 114.9], [2.5, 113.9]], -12.25, 0.5);
	crack([[1.0, 121.6], [-1.6, 120.3], [-2.2, 118.4], [-4.4, 117.4]], -10.45, 0.42);
	crack([[2.6, 119.4], [4.6, 120.4], [6.4, 119.6], [7.2, 121.6]], -10.35, 0.4);
	crack([[-6.6, 111.6], [-5.8, 109.0], [-6.9, 107.2], [-6.2, 105.2]], -9.95, 0.4);

	// ---------------------------------------------------------------- neck + torso
	round('neck', 0, 5.4, 96.8, 102.6, -5.4, 5.4, 1.4, 'k_pinkD', { p: 'neck' });
	const B = 'k_blue', R = 'k_pinkD';
	round('chest', 0, 7.6, 96.4, 100.3, -7.8, 7.2, 1.8, P, { p: 'collar' });
	round('chest', 0, 15.4, 78.0, 95.6, -9.4, 9.2, 2.4, R, { p: 'torso', ol: 'none' });
	round('chest', 0, 12.9, 95.2, 97.8, -7.2, 7.4, 1.6, R, { p: 'torso', ol: 'none' });
	box('chest', -12.6, 12.6, 80, 94.6, -10.6, -9, R, { p: 'torso', ol: 'none' });
	round('chest', 0, 14.2, 70.9, 78.4, -9.0, 9.0, 2.2, R, { p: 'torso', ol: 'none' });
	round('chest', 0, 14.6, 75.2, 77.5, -10.0, 9.7, 2.2, B, { p: 'band' });
	// the yoke: one blue piece in rows, cut to its outline; the part over the arm hangs on the shoulder plate's bone (yoke_n),
	// which DevourerRenderer lifts and tips out of a raised arm's way
	for (const [s, n] of SIDES) {
		M.bone(`yoke_${n}`, `shoulder_${n}`, [s * 13.2, 98.4, 0]);
		const y = `yoke_${n}`, f = { p: 'yoke', ol: 'none' }, CUT = 16.8;
		for (const [P, z0, z1] of [[YOKE_F, -12.7, -9.2], [YOKE_B, 8.8, 11.9]]) {
			const STEP = 0.92;
			for (let y0 = 77.8; y0 < 100.4; y0 += STEP) {
				const ym = y0 + STEP / 2; let a = null, b = null;
				for (let x = 0; x < 24; x += 0.1) if (within(x + 0.001, ym, P)) { if (a == null) a = x; b = x + 0.1; }
				if (a == null) continue;
				if (ym < 98.6 && a < CUT) S(s, 'chest', a < 0.2 ? 0 : a, Math.min(b, CUT), y0, y0 + STEP, z0, z1, B, f);
				if (b > CUT) S(s, y, CUT, b, y0, y0 + STEP, z0, z1, B, f);
			}
		}
		// the squared shoulder plate stands up and out from it
		const tilt = { rot: [0, 0, s * 3], pivot: [s * 13.2, 98.4, 0] };
		S(s, y, 13.0, 22.6, 98.2, 101.4, -13.3, 12.5, B, Object.assign({ p: 'plate_top' }, tilt));
		S(s, y, 12.6, 23.2, 99.0, 100.7, -13.7, 12.9, B, Object.assign({ p: 'plate_top', ol: 'none' }, tilt));
		S(s, y, 20.6, 22.7, 95.0, 98.6, -12.2, 11.4, B, Object.assign({ p: 'plate_lip', ol: 'none' }, tilt));
		// the row of discs: each a little smaller and further back than the one before
		disc('chest', s * 13.6, 84.2, 3.4, 4.7, -13.7, -10, B, { p: 'lens' });
		disc('chest', s * 9.0, 84.2, 3.9, 5.9, -14.4, -10, B, { p: 'lens' });
	}
	disc('chest', 0, 84.2, 7.0, 7.0, -15.1, -10, B, { p: 'ring' });
	disc('chest', 0, 84.2, 6.1, 6.1, -15.5, -14, B, { p: 'disc' });
	disc('chest', 0, 88.4, 5.6, 5.6, 11, 13.2, B, { p: 'disc' });
	M.bone('core_glow', 'chest', [0, 84, -15]);
	disc('core_glow', 0, 84.2, 4.4, 4.4, -16.1, -15, 'k_glow', { p: 'glow' });
	// midriff: ribbed pink panels between blue uprights that widen into the belt
	for (const [s] of SIDES) {
		S(s, 'chest', 5.4, 10.0, 70.9, 75.6, -9.9, -8.6, B, { p: 'upright', ol: 'lr' });
		S(s, 'chest', 5.4, 10.0, 70.9, 75.6, 8.6, 9.6, B, { p: 'upright', ol: 'lr' });
		S(s, 'waist', 5.0, 10.4, 63.0, 71.4, -9.84, -8.4, B, { p: 'upright', ol: 'lr' });
		S(s, 'waist', 5.0, 10.4, 63.0, 71.4, 8.4, 9.54, B, { p: 'upright', ol: 'lr' });
	}
	round('waist', 0, 13.6, 62.0, 72.2, -9.0, 9.0, 2.0, R, { p: 'torso', ol: 'none' });
	// a drum round the waist joint: he bends far forward over the deck and no gap may open behind the belt
	for (let i = 0; i < 6; i++) box('hips', -12.9, 12.9, 62.5 - 8.5, 62.5 + 8.5, -2.3, 2.3, R, { p: 'drum', ol: 'none', rot: [i * 30, 0, 0], pivot: [0, 62.5, 0] });
	// ---------------------------------------------------------------- belt, buckle, skirt
	round('hips', 0, 14.6, 59.8, 65.4, -10.4, 10.2, 2.2, B, { p: 'belt' });
	disc('hips', 0, 63.0, 3.0, 4.0, -12.2, -9.5, B, { p: 'stud' });
	disc('hips', 0, 63.0, 3.0, 4.0, 9.5, 11.8, B, { p: 'stud' });
	for (const [s] of SIDES) { disc('hips', s * 11.6, 62.7, 2.5, 3.6, -11.6, -8, B, { p: 'stud' }); disc('hips', s * 11.6, 62.7, 2.5, 3.6, 8, 11.2, B, { p: 'stud' }); }
	round('hips', 0, 13.0, 34, 60.6, -8.2, 8.2, 2, 'k_ink', { p: 'ink', ol: 'none' });
	for (const z of [-1, 1]) {
		const zz = (a, b) => z < 0 ? [-a, -b] : [b, a];
		box('hips', -6.9, 6.9, 53.2, 56.2, ...zz(13.0, 9), B, { p: 'buckle' });
		box('hips', -5.4, 5.4, 50.8, 53.5, ...zz(13.5, 9), B, { p: 'buckle' });
		box('hips', -3.2, 3.2, 54.4, 57.0, ...zz(13.7, 9), B, { p: 'buckle' });
		// the pointed middle panel hangs lower than the hem
		const PT = [[31.5, 10.4], [28.4, 9.6], [26.4, 8.8], [24.6, 7.9], [22.8, 7.0], [20.6, 6.1]];
		for (let i = 1; i < PT.length; i++) box('hips', -PT[i][1], PT[i][1], PT[i][0], PT[i - 1][0] + 0.02, ...zz(12.9, 9), B, { p: 'skirt', ol: 'none' });
	}
	for (const [s, n] of SIDES) { // each half hangs on its thigh, so a raised leg takes its half with it
		// on a bone of its own that takes back the thigh's outward lean, so the skirt keeps its cut
		const t = `skirt_${n}`, th = M.B[`thigh_${n}`];
		M.bone(t, th.name, th.pivot.slice(), th.rot.map(v => -v));
		M.B[`foot_${n}`].rot = th.rot.map(v => -v); // the soles stand flat
		const HW = [[60.2, 14.8], [57.4, 15.8], [54.4, 16.9], [51.2, 18.1], [47.6, 19.3], [43.6, 20.3], [39.2, 21.0], [34.4, 21.5], [27.4, 21.8]];
		for (let i = 1; i < HW.length; i++) S(s, t, 0, HW[i][1], HW[i][0], HW[i - 1][0] + 0.02, -9.6 - i * 0.3, 9.4 + i * 0.3, B, { p: 'skirt', ol: 'none' });
	}

	// ---------------------------------------------------------------- arms
	for (const [s, n] of SIDES) {
		const cx = A.shX, sx = s * cx, a = `arm_${n}`, f = `forearm_${n}`;
		const lim = p => ({ p, limb: [sx, 0, s] });
		const at = o => s * (cx + o), Z = lim('muscle'), RB = lim('armribs');
		blob(a, at(-0.2), 90.0, 0, 7.6, 8.6, 8.0, R, RB);                                          // the ribbed pink shoulder
		blob(a, at(3.3), 82.4, 1.2, 4.9, 12.0, 6.2, B, Z);                                        // the blue outer muscle over it
		blob(a, at(-1.0), 82.4, -4.0, 5.4, 5.6, 4.6, R, RB);                                      // the pink bulge in front
		blob(a, at(0.2), 80.4, 3.2, 6.2, 8.6, 5.4, B, Z);                                         // triceps
		blob(a, at(-0.4), 75.6, -2.8, 6.0, 6.0, 5.8, B, lim('bicep'));
		round(a, sx, 5.4, 64.8, 88.0, -5.6, 5.6, 2.0, B, Object.assign(lim('muscle'), { ol: 'none' }));
		blob(f, at(0.4), 68.6, 0, 6.5, 6.4, 6.4, B, Z);                                           // forearm
		round(f, sx, 5.5, 60.0, 73.0, -5.6, 5.6, 2.1, B, Object.assign(lim('muscle'), { ol: 'none' }));
		round(f, sx, 7.4, 58.0, 64.6, -7.5, 7.5, 2.4, P, lim('cuff'));                              // the flared cuff
		round(f, sx, 8.2, 63.8, 67.8, -8.2, 8.2, 2.6, P, lim('cuff'));
		S(s, f, cx + 6.8, cx + 9.4, 59.0, 69.0, -4.4, 4.8, P, lim('cuffwing'));
		round(f, sx, 6.0, 51.2, 58.4, -6.8, 6.8, 1.9, P, lim('wrist'));
		hand(s, n);
		{ // the hands are a fifth bigger, grown about the middle of the fist: the rig's fist point stays where it is
			const k = 1.2, o = [sx, A.elbowY - 27, 0], big = p => p.map((v, i) => o[i] + (v - o[i]) * k);
			for (const b of M.bones) if (new RegExp('^(hand|fingers|fingertips|tip\\d|thumb|thumbtip)_' + n + '$').test(b.name)) {
				if (b.name !== `hand_${n}`) b.pivot = big(b.pivot);
				for (const c of b.cubes) { c.from = big(c.from); c.to = big(c.to); if (c.pivot) c.pivot = big(c.pivot); }
			}
		}
		// ---------------------------------------------------------------- legs
		const lx = A.legX, X = s * lx, t = `thigh_${n}`, sh = `shin_${n}`, ft = `foot_${n}`;
		const leg = p => ({ p, limb: [X, 0, s] });
		const ax = o => s * (lx + o), TH = leg('thigh'), CF = leg('calf');
		round(t, X, 6.4, 19.0, 50, -6.6, 6.6, 2.4, B, Object.assign(leg('thigh'), { ol: 'none' }));
		blob(t, ax(0), 36.0, -0.4, 6.6, 14.0, 8.0, B, TH);                                        // the long thigh
		blob(t, ax(-3.0), 27.6, -3.6, 4.2, 6.8, 4.6, B, leg('quad'));                              // teardrop muscles over the knee
		blob(t, ax(2.5), 28.8, -3.4, 4.0, 7.0, 4.6, B, leg('quad'));
		blob(t, ax(-0.2), 28.4, 3.4, 5.6, 9.0, 4.6, B, TH);
		blob(sh, ax(0.2), 20.6, -4.2, 4.0, 4.2, 4.2, B, leg('kneecap'));
		round(sh, X, 5.7, 8.0, 21.6, -6.0, 6.0, 2.0, B, Object.assign(leg('calf'), { ol: 'none' }));
		blob(sh, ax(2.6), 14.6, 0.8, 4.6, 5.6, 5.8, B, CF);
		blob(sh, ax(-2.4), 14.8, 1.0, 4.3, 5.4, 5.8, B, CF);
		blob(sh, ax(0.2), 14.8, 3.0, 5.6, 5.6, 5.0, B, CF);
		const G = SOLE;
		round(sh, X, 7.0, G + 4.6, 11.2, -7.2, 7.2, 2.0, P, leg('shaft'));
		for (const y of [7.6, 2.0, -3.6, -9.2]) {
			round(sh, X, 9.3, y, y + 3.9, -9.5, 9.5, 2.7, P, leg('bootring'));
			S(s, sh, lx - 2.7, lx + 2.7, y - 0.6, y + 4.4, -11.6, -7.5, P, leg('clasp'));
			S(s, sh, lx - 2.7, lx + 2.7, y - 0.6, y + 4.4, 7.5, 11.0, P, leg('clasp'));
		}
		round(ft, X, 7.8, G + 0.02, G + 7.2, -12, 9.0, 2.0, P, leg('boot'));
		round(ft, X, 7.2, G + 0.04, G + 5.2, -17.6, -8, 1.8, P, leg('boot'));
		S(s, ft, lx - 8.1, lx + 8.1, G, G + 1.4, -16.2, 9.5, 'k_ink', leg('ink'));
		S(s, ft, lx - 6.4, lx + 6.4, G + 4.8, G + 6.1, -15.2, -8, P, leg('toecap'));
	}
}

// ================================================================ ink
const tooth = (v, seed) => { const i = Math.floor(v), q = v - i; return (1 - Math.abs(q * 2 - 1)) * (0.3 + 0.7 * hash3(i, seed, 3)); };
/** Solid ink from the dark edge to w, then irregular pen spikes up to amp further. */
const feather = (d, v, w, amp, per, seed = 1) => d < w + amp * tooth(v / per, seed);
const line = (v, per, w) => { const q = ((v % per) + per) % per; return q < w; };
function seg(px, py, pts) { let d = 1e9; for (let i = 0; i < pts.length - 1; i++) { const [ax, ay] = pts[i], [bx, by] = pts[i + 1]; const dx = bx - ax, dy = by - ay, t = clamp(((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy || 1), 0, 1); d = Math.min(d, Math.hypot(px - ax - dx * t, py - ay - dy * t)); } return d; }
/** The comic's slanted black shine: one feathered stroke across a plate. cx, cy = its middle, len, half width. */
function shine(x, y, cx, cy, len, hw, ang, seed) {
	const c = Math.cos(ang), s = Math.sin(ang), u = (x - cx) * c + (y - cy) * s, v = -(x - cx) * s + (y - cy) * c;
	const end = len * (0.62 + 0.38 * tooth(v / 0.62 + 40, seed));
	return Math.abs(u) < end && Math.abs(v) < hw * (1 - 0.45 * Math.pow(Math.abs(u) / len, 2));
}
// the skirt's crossing straps, as they lie on its front (|x|, y)
const STRAP_A = [[5.0, 52.0], [13.0, 34.8], [15.4, 31.2], [23, 29.2]], STRAP_V1 = [[18.6, 51.6], [14.6, 48.8], [9.4, 44.0], [2.8, 35.4], [0, 35.4]], STRAP_V2 = [[21.6, 43.0], [18, 41.2], [13.7, 37.4], [10.4, 32.6], [4.2, 22.4], [0, 22.4]], STRAP_B = [[11.2, 62], [10.4, 57.2], [6.6, 54.8]];

function shade(M) {
	return (c, f, s, t, p, info) => {
		const k = c.k || {}, P = c.paint, ax = Math.abs(p[0]), y = p[1], z = p[2];
		const side = f !== 'up' && f !== 'down', ns = f === 'north' || f === 'south', h = ns ? p[0] : z; // h: along the face
		const ink = C.ink;
		if (c.mat === 'k_crack' || c.mat === 'k_glow') { const g = mix([255, 255, 255], [170, 120, 255], info.ePx < 0.2 ? 0.7 : 0.15); return [g, 255, [255, 255, 255]]; }
		if (c.mat === 'k_ink') return [side && info.ePx < 0.25 ? [40, 30, 56] : ink, 255, null];
		if (c.mat === 'k_face') return face(c, f, s, t, p, info);
		const pinkish = c.mat !== 'k_blue';
		let base = c.mat === 'k_blue' ? C.blue : c.mat === 'k_pinkD' ? C.pinkD : C.pink;
		const strip = (d, w, v, seed) => Math.abs(d) < w + 0.35 * (d < 0 ? tooth(v / 2.6, seed) : tooth(v / 3.4 + 9, seed + 5)); // a long brush stroke
		const dark = pinkish ? mul(base, 0.8) : C.blueD, light = pinkish ? mix(base, C.pinkL, 0.55) : mix(base, C.blueL, 0.6);
		let col = base, black = false;
		if (side && !ns) base = mul(base, 0.92); // DevourerRenderer lights every upright face nearly the same: the shading is painted
		col = base;
		if (f === 'up') col = light; else if (f === 'down') return [mix(ink, base, info.ePx < 0.3 ? 0 : 0.16), 255, null];
		const tone = (d, w) => { if (d < w) col = dark; };
		// limbs: ink wraps the inner and back side
		if (k.limb) {
			const lx = (p[0] - k.limb[0]) * k.limb[2]; // + = away from the body
			const inner = (f === 'east') === (k.limb[2] < 0) && !ns && side;
			const hx = /thigh|quad|calf|kneecap|muscle|bicep|armribs/.test(P) ? (/muscle|bicep|armribs/.test(P) ? (y > 74 ? 8.4 : 7) : y > 30 ? 8.4 : 7.2) : Math.max(Math.abs(c.to[0] - k.limb[0]), Math.abs(c.from[0] - k.limb[0]));
			if (ns) { const d = lx + hx; tone(d, 3.2); if (feather(d, y, 0.7, 2.6, 0.85, c.seed)) black = true; }
			else if (inner) { col = dark; if (feather(z + 7, y, 9, 4, 0.9, c.seed)) black = z > -5.5; }
			else if (side) { const d = 8 - z; tone(d, 5.5); if (feather(d, y, 1.0, 4.0, 0.85, c.seed)) black = true; }
		}
		switch (P) {
			case 'dome': case 'crown': {
				if (side) {
					const d = ns ? info.fw / 2 - Math.abs(p[0] - (c.from[0] + c.to[0]) / 2) : 99;
					if (f === 'north' && ax > 5.8 && strip(ax - 7.7, 0.3, y, 5)) black = true;            // long black folds beside the front
					if (!ns) { if (strip(z + 4.0, 0.5, y, 9) || strip(z - 5.0, 1.35, y, 19)) black = true; else if (Math.abs(z - 2.6) < 0.14 || Math.abs(z - 1.9) < 0.1 || Math.abs(z + 2.6) < 0.12 || Math.abs(z - 7.6) < 0.13) black = true; }
					if (f === 'south') black = black || line(p[0], 2.2, 0.28);
					tone(d, 1.2);
				}
				if (P === 'crown' && f === 'north' && Math.abs(p[0] - 0.3) < 0.55 && ax < 2.4) black = true;
				break;
			}
			case 'front':
				if (f === 'north') { if (Math.abs(ax - 4.9) < 0.13) black = true; if (strip(ax - 4.0, 0.42, y, 3) && y > 119.6) black = true; tone(125.98 - y, 0.7);
					const r = Math.hypot(p[0], y - 125.0); // the crescent on top of the plate
					if (y < 125.3 && r < 2.35 && r > 1.05) { black = r > 2.12 || r < 1.28 || y > 125.08; col = light; } }
				break;
			case 'plate': {
				if (f !== 'north') break;
				const top = 120.9 - ax * ax * 0.07, bot = 118.2 + (ax < 1.1 ? 0.8 : 0);                                   // the arched black visor
				if (y < top && y > bot) black = !(ax < 3.4 && y < top - 0.75 && y > bot && ax < 2.2 && y < 119.4);
				const arch = ax < 2.2 ? 122.9 : ax < 3.9 ? 121.9 : 120.4;
				if (arch - y < 0.2 || (5.6 - ax < 0.2)) black = true;
				if (ax > 3.7 && ax < 4.2 && feather(118.2 - y, ax, 1.9, 0.4, 0.2, 7) && y > 116) black = true;
				if (y < 114.4 && y > 113.0 - ax * 0.02 && ax < 5.2) black = true;                                         // the shadow under the brow bar
				break;
			}
			case 'bar': if (f === 'north') { if (info.ePx < 0.18) black = true; else if (Math.abs(p[0] - (y - 115.3) * 1.1 - 1.4) < 0.1 || Math.abs(p[0] - (y - 115.3) * 1.1 - 0.7) < 0.07) black = true; else if (y > 115.8) col = light; } else if (f === 'down') black = true; break;
			case 'cheek': if (f === 'north') { if (Math.abs(info.ePx - 0.55) < 0.09) black = true; tone(1.0 - (ax - 4.5), 0.5); } break;
			case 'chin': if (f === 'north' && y < 100.75) black = true; if (f === 'north' && Math.abs(y - 101.75) < 0.1) black = true; break;
			case 'boss': if (f === 'north' && Math.hypot(p[0], (y - 102.0) * 1.2) < 0.75) col = dark; break;
			case 'shell':
				if (!ns && side) { if (feather(y - 100, z * 0.8, 1.2, 2.2, 0.8, 4)) black = true; if (Math.abs(z + 4.6) < 0.16 || Math.abs(y - 112.4) < 0.2) black = true; tone(z - 3, 0); }
				break;
			case 'pillar': if (f === 'north') { if (strip(ax - 6.0, 0.15, y, 8) && y > 113) black = true; } break;
			case 'ear': if (side) { const d = Math.hypot(ns ? (ax - 9.6) * 1.2 : z * 0.9, (y - 106.8) * 1.3); if (d < 1.7) black = true; else if (Math.abs(d - 2.3) < 0.16) black = true; } break;
			case 'horn': {
				const [st, , , , a] = k.horn, u = (p[0] - st[0]) * a, along = y - st[1]; // unrotated box space
				if (k.tip && !ns) { col = u > 2.2 ? light : dark; break; }
				if (!ns) { col = f === 'east' || f === 'west' ? (u > 0 ? light : dark) : col; if (u <= 0 && side) black = feather(z + 1.6, along, 0.8, 1.6, 0.8, 6); break; }
				if (k.low) { // near the ear a big black wedge, then pen strokes
					if (along > 9.4 && feather(u + 2.25, along * 0.7, (along - 9.4) * 0.62, 1.1, 0.5, 11)) black = true;
					if (along > 6.4 && along < 9.6 && (Math.abs(u - (along - 8) * 0.5) < 0.12 || Math.abs(u - (along - 8) * 0.5 - 0.6) < 0.09)) black = true;
				} else {
					for (const q of [6.2, 6.8, 7.5, 11.4]) if (Math.abs(along + u * 0.9 - q) < (q === 7.5 ? 0.3 : 0.12)) black = u > -1.9;
				}
				if (Math.abs(Math.abs(u) - 2.25) < 0.24) black = true;
				
				break;
			}
			case 'tipcap': if (ns) black = true; else col = light; break;
				case 'helmback': {
				if (side) { if (line(h + 0.15, 2.4, 0.3)) black = true; if (ns ? strip(ax - 6.1, 0.7, y, 14) || strip(p[0], 0.45, y, 2) : strip(z - 9.6, 0.8, y, 15)) black = true; if (Math.abs(y - 112.4) < 0.25) black = true; }
				break;
			}
			case 'nape': if (side) { if (line(y, 1.5, 0.26)) black = true; if (feather(y - 99, h, 0.6, 1.4, 0.8, 5)) black = true; } break;
			case 'neck': if (side) { black = line(y, 1.3, 0.35) || y > 99.4; } break;
			case 'collar':
				if (side) { if (Math.abs(y - 99.5) < 0.12 || Math.abs(y - 97.2) < 0.12) black = true; if (line(h + 0.1, 2.3, 0.22)) black = true; if (f === 'north' && shine(p[0], y, 1.2, 98.4, 2.8, 0.75, 0.9, 5)) black = true; if (!ns && feather(8 - z, y, 2, 3, 0.7, 3)) black = true; }
				else col = ink;
				break;
			case 'torso': {
				if (!side) { black = Math.abs(p[0] % 1.55) < 0.2; break; }
				if (line(h + 0.1, 1.55, 0.21)) black = true;                                                             // fine upright ribs
				if (y > 78 && y < 98) { // the deep shadow under the yoke
					if (feather(y - 77.4, p[0], 1.9 + 0.8 * Math.cos(p[0] * 0.75), 0.9, 0.7, 6)) black = true;
					if (ns && y > 88) { const d = 13 - ax; if (feather(d, y, 1.0 + Math.max(0, y - 94) * 0.5, 2.2, 0.8, 7)) black = true; }
					if (f === 'north' && y > 93.6 && feather(98 - y, p[0], 1.2, 1.6, 0.5, 3)) black = true;
				}
				if (y < 75.4) { const d = ns ? 14 - ax : 9 - Math.abs(z); if (feather(d, y, ns ? 0.8 : 1.6, 2.4, 0.8, 9)) black = true; if (feather(75.4 - y, h, 0.7, 1.2, 0.5, 4)) black = true; }
				if (f === 'south' && ax < 1.3) black = feather(1.3 - ax, y, 0.5, 0.9, 0.9, 2) || black;
				if (!ns) { col = dark; if (feather(8 - z, y, 2.6, 4, 0.9, 8)) black = true; }
				break;
			}
			case 'drum': black = line(z + y, 1.55, 0.3); break;
			case 'band': if (side && f === 'north' && shine(ax, y, 11.6, 76.2, 2.6, 0.55, 0.5, 9)) black = true; break;
			case 'yoke': case 'plate_top': case 'plate_lip': {
				if (P === 'yoke' && ns) {
					const Q = f === 'south' ? YOKE_B : YOKE_F, w = 0.36;
					if (!within(ax - w, y, Q) && ax > w || !within(ax + w, y, Q) || !within(ax, y - w, Q) || !within(ax, y + w, Q) && y < 98) black = true;
					if (f === 'north') { if (shine(ax, y, 17.6, 82.6, 3.4, 1.0, 0.75, 21) || shine(ax, y, 18.6, 93.2, 3.8, 1.15, 0.5, 23) || shine(ax, y, 18.2, 96.4, 3.0, 0.4, 0.5, 25)) black = true; }
					else if (shine(ax, y, 14.6, 89.0, 5.0, 1.3, 0.45, 27)) black = true;
					if (y < 81) tone(81 - y, 9);
				} else if (P === 'yoke') { col = dark; if (feather(y - 79, z, 1.5, 2, 0.7, 2)) black = true; }
				else {
					if (f === 'up') { if (shine(ax, z, 19, -3.6, 5.0, 1.2, 0.5, 31) || shine(ax, z, 18, 4.4, 4.4, 0.7, 0.5, 33)) black = true; if (Math.abs(info.ePx - 1.1) < 0.14) black = true; }
					else if (P === 'plate_lip') { if (feather(y - 95.0, h, 0.3, 0.9, 0.6, 12)) black = true; if (ns && shine(ax, y, 19.5, 97.4, 2.6, 0.5, 0.35, 5)) black = true; }
				}
				break;
			}
			case 'lens': case 'ring': case 'disc': case 'stud': {
				const [cx, cy, rx, ry] = k.disc, dx = p[0] - cx, dy = y - cy, r = Math.hypot(dx / rx, dy / ry);
				if (!ns) { col = dark; break; }
				if (P === 'lens') { if (r > 0.86) black = true; else if (shine(dx * Math.sign(cx || 1), dy, 0.4, 0.4, 2.6, 1.1, 0.95, 3)) black = true; }
				if (P === 'ring') { if (r > 0.93) black = true; else if (dy < 0) col = dark; else col = light; }
				if (P === 'disc') { if (r > 0.9) black = true; else if (shine(dx, dy, 0, 0.6, 4.9, 1.5, 0.55, 8)) black = true; else if (dx + dy > 4.2) col = light; else if (dx - dy > 4.2) col = dark; }
				if (P === 'stud') { if (r > 0.87) black = true; else { const q = Math.hypot(dx / (rx * 0.52), (dy + ry * 0.38) / (ry * 0.36)); if (q < 1) black = true; else if (Math.abs(Math.hypot(dx / (rx * 0.66), (dy + ry * 0.06) / (ry * 0.74)) - 1) < 0.09) black = true; } }
				break;
			}
			case 'upright': if (ns && f === 'north') { if (shine(ax, y, 6.8, 71.2, 3.4, 0.7, 0.75, 17)) black = true; } break;
			case 'belt': if (side) { if (Math.abs(y - 64.4) < 0.13 || Math.abs(y - 60.8) < 0.13) black = true; if (!ns && feather(10 - z, y, 1.4, 3, 0.8, 5)) black = true; if (ns && ax > 4 && ax < 8.6 && shine(ax, y, 6.4, 62.4, 1.9, 0.45, 0.5, 6)) black = true; } break;
			case 'buckle': if (ns) { if (y < 54.4 && Math.abs(y - 53.2) < 0.12) black = true; if (y > 54.4 && y < 57 && ax > 3.4 && Math.abs(ax - 5.4) < 0.12) black = true; } break;
			case 'skirt': {
				if (!side) { black = true; break; }
				const front = ns, u = front ? ax : 19;
				const wA = 1.8, wV = 1.75;
				const band = (d, w) => d < w ? 1 : d < w + 0.36 ? -1 : 0;
				let b = 0;
				if (front) { b = band(seg(u, y, STRAP_A), wA); if (!b) b = band(seg(u, y, STRAP_V1), wV); if (!b) b = band(seg(u, y, STRAP_V2), wV); if (!b) b = band(seg(u, y, STRAP_B), 0.9); }
				else for (const yy of [29.2, 41.8, 50.8]) if (!b) b = band(Math.abs(y - yy + Math.sin((z + 11) / 22 * Math.PI) * 0.8), 1.4);
				if (b === 1) { col = C.blue; if (front && u < 5 && y < 25) col = mix(C.blue, C.blueL, 0.25); }
				else if (b === -1) black = true;
				else {
					const pink = C.pinkD;
					if (front) { // a pink middle stripe and pink outer sides, black between
						const c1 = 2.5 - u, c2 = u - (15.2 + (56 - y) * 0.09);
						if (c1 > 0) { col = pink; if (feather(c1, y, 0.1, 0.9, 0.5, 5)) black = true; } else if (c2 > 0) { col = pink; if (feather(c2, y, 0.05, 1.6, 0.6, 9)) black = true; } else black = true;
					} else { col = pink; if (line(z, 2.6, 0.24)) black = true; if (feather(11 - z, y, 1.4, 3.4, 0.8, 7)) black = true; }
				}
				
				break;
			}
			case 'armribs': {
				if (!side) { black = line(z, 1.5, 0.25); break; }
				if (line(y, 1.5, 0.24)) black = true;
				if (f === 'north' && Math.abs(info.ePx - 0.9) < 0.14 && info.fh > 6 && info.fh < 9) black = true;            // the oval panel's edge
				break;
			}
			case 'muscle': {
				if (!side || !k.limb) break;
				const lx = (p[0] - k.limb[0]) * k.limb[2];
				if (ns && y < 73 && y > 66 && Math.abs(lx - 1.5 - Math.sin(y * 0.9)) < 0.16) black = true;
				if (!ns && Math.abs(z - 1.2 - (y - 82) * 0.18) < 0.16) black = true;                                        // the line between two muscles
				if (!ns && feather(Math.abs(z - 1.2 - (y - 82) * 0.18), y, 0.1, 1.2, 0.6, 4) && y < 84) black = true;
				break;
			}
			case 'bicep': if (f === 'north') { const lx = (p[0] - k.limb[0]) * k.limb[2]; if (shine(lx, y, -1.6, 75.4, 2.8, 0.9, 0.7, 2)) black = true; const e = Math.hypot(lx / 4.6, (y - 75.4) / 3.2); if (e > 1.12) col = dark; else if (lx > 1 && y > 76.4) col = light; } break;
			case 'cuff': {
				if (!side) { col = f === 'up' ? ink : col; if (f === 'up' && info.ePx < 0.8) col = C.pink; break; }
				const lx = (p[0] - k.limb[0]) * k.limb[2];
				if (f === 'north' && y > 65.2 && Math.abs(lx - 0.8) < 2.6) { col = C.blue; black = Math.abs(Math.abs(lx - 0.8) - 2.45) < 0.22 || y < 65.5; break; } // the notch: the arm shows through
				if (ns && Math.abs(lx - 4.4) < 0.7) black = feather(0.7 - Math.abs(lx - 4.4), y, 0, 0.8, 0.5, 6) ? black : true;
				if (Math.abs(y - 63.7) < 0.2) black = true;
				if (y > 58 && y < 59) tone(0, 1);
				break;
			}
			case 'cuffwing': if (side && !ns) { if (Math.abs(info.ePx - 0.8) < 0.14) black = true; if (shine(z, y, 0, 64.4, 3.4, 0.9, 0.8, 4)) black = true; } break;
			case 'wrist': if (side) { if (line(y + 0.2, 1.35, 0.26)) black = true; } break;
			case 'thigh': case 'quad': case 'calf': case 'kneecap': {
				if (!side) break;
				const lx = (p[0] - k.limb[0]) * k.limb[2];
				if (P === 'quad' && f === 'north' && y < 31) { const q = Math.abs(lx - 0.2); if (q < 0.18 + 0.1 * Math.max(0, 27 - y)) black = true; else if (feather(y - 22.6, lx, 0.1, 1.9, 0.6, 5)) black = true; }
				if (P === 'thigh' && f === 'north' && y < 36 && y > 26 && (Math.abs(lx - 5.0 + (y - 30) * 0.12) < 0.17 || Math.abs(lx + 4.4 - (y - 30) * 0.14) < 0.17)) black = true;
				if (P === 'kneecap' && f === 'north') { const e = Math.hypot(lx / 3.4, (y - 20.8) / 3.1); if (e > 0.9 && y < 21.4) black = true; if (shine(lx, y, -1.0, 19.8, 1.6, 0.5, 1.0, 5)) black = true; }
				if (P === 'calf' && f === 'north' && y < 17) { if (Math.abs(lx - 3.4 - Math.sin(y * 0.6) * 0.5) < 0.17 || Math.abs(lx + 3.0 + Math.sin(y * 0.6) * 0.4) < 0.17) black = true; }
				if (P === 'calf' && f === 'south' && Math.abs(lx) < 0.2 + 0.1 * Math.max(0, 12 - y)) black = true;
				if (P === 'thigh' && !ns && Math.abs(z + 1.8 - (y - 30) * 0.12) < 0.2) black = true;
				break;
			}
			case 'shaft': if (side && line(y, 1.6, 0.26)) black = true; if (side && y < SOLE + 9) break; if (side) tone(0, 1); break;
			case 'bootring': if (side) { const m = (c.from[1] + c.to[1]) / 2; if (feather(y - c.from[1], h, 0.5, 0.9, 0.7, 4)) black = true; else if (y > m + 0.7) col = light; if (Math.abs(y - m - 0.2) < 0.12 && Math.sin(h * 0.8 + m) > 0.2) black = true; } break;
			case 'clasp': if (ns) { const m = (c.from[1] + c.to[1]) / 2; if (y < m - 0.2) black = !(info.ePx > 0.3 && info.ePx < 0.5); else col = light; } break;
			case 'boot': if (side) { if (y < SOLE + 1.6) black = true; if (!ns && (Math.abs(z + 8.4) < 0.18 || Math.abs(y - SOLE - 5.6 - (z + 8) * 0.12) < 0.16 && z > -8)) black = true; if (f === 'north' && y > SOLE + 4) col = light; } else { if (Math.abs(z + 10) < 0.2) black = true; } break;
			case 'glove': case 'palm': case 'fingers': case 'guard': glove(); break;
			default:
		}
		function glove() {
			if (P === 'palm') { // the palm emitter stays (the rig's grab and beams use it)
				const inner = (p[0] < 0 && f === 'east') || (p[0] > 0 && f === 'west');
				const d = Math.hypot(s - 0.5, (t - 0.62) * info.fh / info.fw);
				if (inner && d < 0.2) { k.g = 1; return; }
				if (inner && d < 0.27) black = true;
				if (inner && Math.abs(y - (c.from[1] + 1.5) - z * 0.06) < 0.13) black = true;
			}
			if (P === 'fingers' && side && Math.abs(info.ePx - 0) < 0) black = true;
			if (P === 'guard' && side) { if (line(z + 1.55, 3.05, 0.26)) black = true; if (y < c.from[1] + 0.5) black = true; }
			if (P === 'glove' && !ns && side && info.fw > 8 && info.fh > 4) { if (shine(z, y, 1.6, (c.from[1] + c.to[1]) / 2, 3.0, 0.8, 0.9, 8)) black = true; }
		}
		if (P === 'palm' && k.g) { k.g = 0; const d = Math.hypot(s - 0.5, (t - 0.62) * info.fh / info.fw) / 0.2; return [mix([236, 246, 255], [140, 196, 255], d), 255, mix([236, 246, 255], [140, 196, 255], d)]; }
		// outlines
		const ol = k.ol || 'all', lw = Math.min(0.32, Math.min(info.fw, info.fh) * 0.14);
		const eU = Math.min(s, 1 - s) * info.fw, eV = Math.min(t, 1 - t) * info.fh;
		if (ol === 'all' && Math.min(eU, eV) < lw) black = true;
		if (ol === 'tb' && side && eV < lw) black = true;
		if (ol === 'lr' && side && eU < lw) black = true;
		return [black ? ink : col, 255, null];
	};
}

// The face: a pink mask over the brow and round the eyes, the lower half bare and stern.
function face(c, f, s, t, p, info) {
	const x = p[0], ax = Math.abs(x), y = p[1];
	if (f !== 'north') { if (c.paint === 'nose') return [f === 'down' ? C.ink : mul(C.faceD, 0.95), 255, null]; return [mul(C.pinkD, 0.8), 255, null]; }
	const edge = 107.9 + Math.min(1.7, Math.max(0, 1.9 - Math.abs(ax - 0.2) * 0.75)) - Math.max(0, ax - 3) * 0.18; // the mask's lower edge, up at the nose
	if (c.paint === 'nose') {
		if (y < 106.95) return [C.ink, 255, null];
		if (ax > 0.7 && y < 108.4) return [C.faceD, 255, null];
		return [y > 109.2 ? (ax > 0.6 ? C.ink : C.pinkD) : mix(C.face, [255, 236, 222], 0.4), 255, null];
	}
	const ex = ax - EYE.x, ey = y - EYE.y - ex * 0.2; // slanted: the outer corners sit higher
	const eye = Math.abs(ex) < 1.12 && Math.abs(ey) < 0.36 * Math.sqrt(Math.max(0, 1 - Math.pow(ex / 1.2, 2))) + 0.06;
	if (eye) return [[255, 255, 255], 255, [255, 255, 255]];
	if (Math.pow(ex / 1.85, 2) + Math.pow(ey / 0.86, 2) < 1) return [C.ink, 255, null];
	const brow = 111.25 + (ax - 1) * 0.28; // heavy frowning brows
	if (ax > 0.7 && ax < 4.9 && Math.abs(y - brow) < 0.3 + 0.12 * ax / 4) return [C.ink, 255, null];
	if (y > edge) {
		if (y < edge + 0.24) return [C.ink, 255, null];
		if (ax < 0.45 && y > 110.3 && Math.abs(ax - 0.3) < 0.12) return [C.ink, 255, null]; // frown lines
		if (ax > 4.5) return [mul(C.pink, 0.72), 255, null];
		return [y > 111.9 ? mul(C.pink, 0.72) : C.pink, 255, null];
	}
	let col = C.face;
	const my = 105.35 - Math.max(0, ax - 1.6) * 0.3; // a hard, turned-down mouth
	if (ax < 2.7 && Math.abs(y - my) < 0.17) return [C.ink, 255, null];
	if (ax < 1.5 && y > 103.75 && y < 104.3 - ax * 0.12) return [C.ink, 255, null];          // under the lip
	if (seg(ax, y, [[1.35, 107.0], [3.0, 105.2]]) < 0.12) col = C.faceD;                       // folds beside the nose
	if (ax > 3.9 && feather(4.95 - ax, y, 0.15, 0.95, 0.55, 4)) return [C.ink, 255, null];     // hollow cheeks
	if (y < 103.4 && feather(y - 102.2, x, 0.2, 0.7, 0.5, 6)) return [C.ink, 255, null];
	if (y < my - 0.17 && y > my - 0.75 && ax < 2.0) col = mix(C.face, [255, 236, 222], 0.5);
	if (ax > 3.2) col = mix(col, C.faceD, 0.45);
	return [col, 255, null];
}

/** Drops every face that lies buried inside another upright box of the same bone (nothing to draw, no texture used). */
function cull(M) {
	let n = 0;
	for (const b of M.bones) {
		if (b.name === 'cracks') continue;
		const cs = b.cubes.filter(c => !c.rot && c.mat !== 'halo');
		for (const c of cs) for (const f of L.FACES) {
			const a = f === 'east' || f === 'west' ? 0 : f === 'up' || f === 'down' ? 1 : 2, plus = f === 'east' || f === 'up' || f === 'south';
			const pl = plus ? c.to[a] : c.from[a];
			if (cs.some(o => o !== c && [0, 1, 2].every(i => i === a ? (plus ? o.from[i] <= pl && o.to[i] > pl + 0.01 : o.to[i] >= pl && o.from[i] < pl - 0.01) : o.from[i] <= c.from[i] + 1e-6 && o.to[i] >= c.to[i] - 1e-6))) { (c.skip = c.skip || new Set()).add(f); n++; }
		}
	}
	return n;
}

/** Visible faces of two boxes that share a plane and overlap while showing different paint would flicker: list them (nudge: draw the second one in by a hair). */
function flicker(M, nudge) {
	const group = b => ({ shoulder_r: 'chest', shoulder_l: 'chest', waist: 'chest', hips: 'chest', skirt_r: 'chest', skirt_l: 'chest', thigh_r: 'chest', thigh_l: 'chest', shin_r: 'chest', shin_l: 'chest', foot_r: 'chest', foot_l: 'chest', neck: 'chest', helmet: 'chest', head: 'chest', crest: 'chest', hand_r: 'forearm_r', hand_l: 'forearm_l' }[b] || b);
	const out = [], cs = M.cubes().filter(c => !c.rot && c.mat !== 'halo' && c.k);
	for (let i = 0; i < cs.length; i++) for (let j = i + 1; j < cs.length; j++) {
		const a = cs[i], b = cs[j]; if (group(a.bone) !== group(b.bone)) continue;
		for (const f of L.FACES) {
			if ((a.skip && a.skip.has(f)) || (b.skip && b.skip.has(f))) continue;
			const ax = f === 'east' || f === 'west' ? 0 : f === 'up' || f === 'down' ? 1 : 2, plus = f === 'east' || f === 'up' || f === 'south';
			if (Math.abs((plus ? a.to : a.from)[ax] - (plus ? b.to : b.from)[ax]) > 0.03) continue;
			const o = [0, 1, 2].filter(q => q !== ax), lo = o.map(q => Math.max(a.from[q], b.from[q])), hi = o.map(q => Math.min(a.to[q], b.to[q]));
			if (hi[0] - lo[0] < 0.05 || hi[1] - lo[1] < 0.05) continue;
			if (cs.some(c => c !== a && c !== b && c.bone === a.bone && (plus ? c.to[ax] > a.to[ax] + 0.01 && c.from[ax] <= a.to[ax] : c.from[ax] < a.from[ax] - 0.01 && c.to[ax] >= a.from[ax]) && o.every((q, n) => c.from[q] <= lo[n] && c.to[q] >= hi[n]))) continue;
			if (nudge) { if (plus) b.to[ax] -= 0.06; else b.from[ax] += 0.06; }
			out.push(`${a.bone}/${a.paint} x ${b.bone}/${b.paint} ${f} at ${(plus ? a.to : a.from)[ax].toFixed(2)}, ${(hi[0] - lo[0]).toFixed(1)} x ${(hi[1] - lo[1]).toFixed(1)}`);
		}
	}
	return out;
}

module.exports = { build, shade, cull, flicker, C, EYE };
