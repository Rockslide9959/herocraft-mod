// v0.18.2 Great Ape (Oozaru): rig + cubes. 96 px = 6 blocks at full size (the renderer scales by 1/3, the player is SCALE 3), so one
// texel is one normal Minecraft pixel. Faces -Z, the entity's right is -X; rotation X > 0 tips a bone's top forward.
'use strict';
const L = require('./lib.js');

const UP = 9;
function build() {
	const M = new L.Model('great_ape', { D: 1, TW: 512 });
	let up = 0; // running height offset for parts drawn after the shift
	const B = (n, p, piv, r) => M.bone(n, p, [piv[0], piv[1] + up, piv[2]], r);
	const X = (b, x, y, z, w, h, d, mat, o) => { if (o && o.pivot) o = Object.assign({}, o, { pivot: [o.pivot[0], o.pivot[1] + up, o.pivot[2]] }); return M.box(b, x, y + up, z, x + w, y + up + h, z + d, mat, o); }; // corner + size
	// an open fur skirt round a box: opaque at the top, ragged teeth at the bottom
	const shag = (b, x, y, z, w, h, d, o = {}) => X(b, x, y, z, w, h, d, 'shag', o);
	// a single lock of fur: a tapering two-step wedge from a point along a direction
	const lock = (b, at, dir, len, w, o = {}) => {
		let d = L.vnorm(dir), q = [at[0], at[1] + up, at[2]]; const mat = o.mat || 'lock', n = len > 10 ? 4 : 3;
		for (let i = 0; i < n; i++) { // n steps, each thinner and bending a little further (down, or o.bend)
			const sp = mat === 'spike', ww = Math.max(sp ? 2 : 1, Math.round(w * (sp ? [1, 0.8, 0.58, 0.36][i] : 1 - i / n))), ll = sp ? len * [0.32, 0.28, 0.23, 0.17][i] : len / n;
			M.stick(b, q, d, ll + 1.2, [ww, Math.max(1, ww - 1)], i < n / 2 ? mat : mat + '_tip', Object.assign({}, o, { seed: (o.seed || 0) + i }));
			q = L.vadd(q, L.vsc(d, ll)); d = L.vnorm(L.vadd(d, o.bend || [0, -0.18, 0]));
		}
	};

	B('root', null, [0, 0, 0]);
	B('hips', 'root', [0, 34, 2], [3, 0, 0]);
	// ---------------------------------------------------------------- pelvis
	X('hips', -11, 28, -5, 22, 13, 15, 'fur');
	shag('hips', -12, 25, -6, 24, 9, 17);
	X('hips', -8, 26, 7, 16, 9, 5, 'fur');

	// ---------------------------------------------------------------- belly + chest
	B('torso', 'hips', [0, 38, 3], [9, 0, 0]);
	X('torso', -12, 37, -6, 24, 13, 16, 'belly');
	X('torso', -13, 41, -3, 26, 9, 13, 'fur');
	shag('torso', -14, 38, -2, 28, 9, 14);
	B('chest', 'torso', [0, 49, 3], [14, 0, 0]);
	X('chest', -17, 48, -9, 34, 17, 20, 'fur', { tag: 'chest' });
	X('chest', -14, 64, -7, 28, 7, 18, 'fur');
	X('chest', -15, 51, -12, 14, 12, 4, 'pec', { rot: [-4, 4, 0], pivot: [-8, 57, -9] });
	X('chest', 1, 51, -12, 14, 12, 4, 'pec', { rot: [-4, -4, 0], pivot: [8, 57, -9] });
	shag('chest', -18, 44, -8, 36, 12, 20);
	// the back: hump + overlapping shaggy rows
	X('chest', -13, 55, 10, 26, 14, 5, 'fur');
	X('chest', -10, 66, 4, 20, 7, 10, 'fur');
	shag('chest', -15, 58, 1, 30, 10, 16);
	shag('chest', -12, 49, 1, 24, 10, 16);
	// the shaggy back (hidden under the armour): rows of locks lying down along it
	B('back_fur', 'chest', [0, 60, 12]);
	for (const [y, z, row] of [[71, 13, [-8, 0, 8]], [67, 15, [-12, -4, 4, 12]], [62, 16, [-13, -7, 0, 7, 13]], [56, 16, [-11, -4, 4, 11]], [50, 15, [-8, 0, 8]]])
		for (const x of row) { const j = k => L.hash3(x + 50, y, k) - 0.5; lock('back_fur', [x + j(1) * 4, y + j(2) * 5, z - 2], [x * 0.02 + j(3) * 0.5, -0.9, 0.42 + j(4) * 0.2], 10 + j(5) * 6, 5 + Math.round(j(6) * 3 + 1), { seed: x + 40 + y, bend: [j(7) * 0.2, -0.12, -0.02] }); }

	// ---------------------------------------------------------------- head
	B('neck', 'chest', [0, 68, -2], [-4, 0, 0]);
	X('neck', -9, 61, -12, 18, 14, 14, 'fur');
	shag('neck', -11, 58, -13, 22, 12, 16);
	B('head', 'neck', [0, 71, -10], [-20, 0, 0]);
	X('head', -10, 69, -25, 20, 15, 18, 'skull');
	X('head', -8, 83, -23, 16, 3, 14, 'fur');
	X('head', -10, 73, -26, 20, 7, 2, 'eyes');
	for (const s of [-1, 1]) X('head', s > 0 ? 0 : -12, 79, -29, 12, 4, 7, 'brow', { rot: [6, 0, s * -9], pivot: [0, 80, -25] }); // angry V
	X('head', -3, 72, -36, 6, 7, 12, 'snout', { rot: [14, 0, 0], pivot: [0, 79, -26] });
	X('head', -7, 67, -39, 14, 6, 15, 'muzzle');
	X('head', -5, 72, -38, 10, 2, 13, 'snout');
	X('head', -4, 71, -41, 8, 4, 4, 'nose');
	X('head', -6, 66, -38, 12, 1, 13, 'gum');
	for (const s of [-1, 1]) {
		X('head', s > 0 ? 4.6 : -6.6, 62, -38.6, 2, 5, 2, 'fang');
		X('head', s > 0 ? 5.6 : -6.6, 65, -35, 1, 2, 9, 'teeth');
		X('head', s > 0 ? 6 : -11, 69, -28, 5, 5, 8, 'cheekbone', { rot: [0, s * 10, 0], pivot: [s * 9, 72, -22] });
		for (const [y, z, l, w, dy] of [[81, -15, 10, 5, 0.3], [76, -17, 12, 6, 0], [71, -18, 12, 6, -0.45], [67, -18, 10, 5, -0.9]]) lock('head', [s * 8.5, y, z], [s * 0.7, dy, 0.8], l, w, { seed: y * 3 + s });
		const e = s < 0 ? 'right_ear' : 'left_ear';
		B(e, 'head', [s * 10, 80, -14], [0, s * -20, s * 14]);
		X(e, s > 0 ? 9 : -16, 76, -15, 7, 8, 2, 'ear');
		X(e, s > 0 ? 13 : -17, 82, -15, 4, 5, 2, 'ear_tip');
	}
	X('head', -4, 65.2, -38.8, 8, 2, 1, 'teeth');
	for (const [x, y, z, dx, dy, dz, l, w] of [[0, 84, -23, 0, 0.6, 1, 10, 6], [-5, 84, -20, -0.25, 0.55, 1, 10, 5], [5, 84, -20, 0.25, 0.55, 1, 10, 5], [0, 84, -14, 0, 0.4, 1, 11, 7], [-7, 82, -12, -0.4, 0.2, 1, 10, 5], [7, 82, -12, 0.4, 0.2, 1, 10, 5]])
		lock('head', [x, y, z], [dx, dy, dz], l, w, { seed: x + 3 - z });
	B('jaw', 'head', [0, 68, -22], [13, 0, 0]);
	X('jaw', -6, 61, -37, 12, 4, 16, 'jaw');
	X('jaw', -8, 61, -26, 16, 7, 9, 'jawfur');
	X('jaw', -4, 64.6, -35, 8, 1, 12, 'tongue');
	X('jaw', -4, 65, -37, 8, 1.6, 1, 'teeth');
	for (const s of [-1, 1]) {
		X('jaw', s > 0 ? 4.2 : -6.2, 64, -37.4, 2, 4, 2, 'fang_low');
		X('jaw', s > 0 ? 5 : -6, 65, -34, 1, 1.5, 8, 'teeth');
	}
	for (const x of [-5, 0, 5]) lock('jaw', [x, 63, -27 + Math.abs(x) * 0.8], [x * 0.05, -1, 0.35], 10, 6, { seed: 8 + x, bend: [0, 0, 0.1] });
	// Golden Great Ape only: the Super Saiyan mane, hard spikes swept up and back
	B('gold_mane', 'head', [0, 80, -14]);
	for (const [x, y, z, dx, dy, dz, l, w] of [[0, 81, -25, 0, 1, 0.35, 15, 9], [-6, 80, -23, -0.45, 1, 0.45, 14, 8], [6, 80, -23, 0.45, 1, 0.45, 14, 8], [-4, 80, -16, -0.15, 1, 0.8, 18, 10], [5, 80, -15, 0.25, 0.95, 0.8, 17, 9], [-9, 78, -17, -0.95, 0.8, 0.6, 14, 8], [9, 78, -17, 0.95, 0.8, 0.6, 14, 8], [-5, 78, -10, -0.35, 0.5, 1, 17, 9], [5, 78, -10, 0.35, 0.5, 1, 17, 9], [0, 74, -9, 0, 0.1, 1, 16, 9]])
		lock('gold_mane', [x, y, z], [dx, dy, dz], l, w, { seed: 60 + x + z, bend: [0, 0.1, 0.05], mat: 'spike' });

	// the legs are longer than this layout was drawn for: everything above them moves up
	for (const b of M.bones) if (b.name !== 'root') { b.pivot[1] += UP; for (const c of b.cubes) { c.from[1] += UP; c.to[1] += UP; if (c.pivot) c.pivot[1] += UP; } }

	// ---------------------------------------------------------------- arms, hands
	up = UP;
	for (const s of [-1, 1]) {
		const S = s < 0 ? 'right' : 'left';
		const at = (x, w) => s > 0 ? x : -x - w; // mirror a span given for the +X side
		const bx = (b, x, y, z, w, h, d, m, o) => X(b, at(x, w), y, z, w, h, d, m, o);
		B(`${S}_arm`, 'chest', [s * 18, 65, 0], [-20, 0, s * -12]);
		const arm = `${S}_arm`, fore = `${S}_forearm`, hand = `${S}_hand`;
		bx(arm, 15, 57, -7, 13, 13, 14, 'fur', { tag: 'shoulder' });
		bx(arm, 16, 40, -5, 10, 20, 11, 'fur');
		bx(arm, 14, 52, -8, 15, 10, 16, 'shag');
		bx(arm, 15, 43, -6, 12, 11, 13, 'shag');
		B(`${S}_shoulder_fur`, arm, [s * 18, 65, 0]); // hidden under the armour's wings
		lock(`${S}_shoulder_fur`, [s * 26, 66, 2], [s * 0.8, -0.35, 0.5], 9, 6, { seed: 20 });
		lock(`${S}_shoulder_fur`, [s * 25, 60, 5], [s * 0.5, -0.8, 0.8], 9, 5, { seed: 21 });
		B(fore, arm, [s * 21, 42, 1], [-24, 0, s * 8]);
		bx(fore, 15, 24, -5, 12, 19, 12, 'fur');
		bx(fore, 14, 32, -6, 14, 11, 14, 'shag');
		bx(fore, 14, 22, -6, 14, 12, 14, 'shag');
		lock(fore, [s * 22, 41, 6], [s * 0.15, -0.5, 1], 9, 6, { seed: 22 });
		lock(fore, [s * 25, 33, 6], [s * 0.5, -0.9, 0.7], 9, 5, { seed: 23 });
		lock(fore, [s * 20, 28, 6], [0, -0.9, 0.7], 8, 5, { seed: 24 });
		B(hand, fore, [s * 21, 23, 1], [16, 0, 0]);
		bx(hand, 16, 14, -5, 9, 10, 11, 'hand');
		B(`${S}_fingers`, hand, [s * 20, 15, 0], [14, 0, 0]);
		for (let k = 0; k < 4; k++) {
			const z = -5 + k * 2.75, ln = [6, 7, 7, 6][k];
			bx(`${S}_fingers`, 19, 15 - ln, z, 4, ln, 2.5, 'finger');
			bx(`${S}_fingers`, 16, 15 - ln - 1, z, 5, 3, 2.5, 'fingertip');
		}
		B(`${S}_thumb`, hand, [s * 17, 19, -5], [-24, 0, s * 18]);
		bx(`${S}_thumb`, 15, 12, -8, 3, 8, 3, 'finger');
	}

	// ---------------------------------------------------------------- legs, feet
	up = 0;
	for (const s of [-1, 1]) {
		const S = s < 0 ? 'right' : 'left';
		const at = (x, w) => s > 0 ? x : -x - w;
		const bx = (b, x, y, z, w, h, d, m, o) => X(b, at(x, w), y, z, w, h, d, m, o);
		const leg = `${S}_leg`, shin = `${S}_shin`, foot = `${S}_foot`;
		B(leg, 'root', [s * 8, 42, 3], [-30, s * -16, s * -7]);
		bx(leg, 2, 22, -6, 14, 23, 16, 'fur');
		bx(leg, 1, 30, -7, 16, 12, 18, 'shag');
		bx(leg, 1, 19, -7, 16, 13, 18, 'shag');
		lock(leg, [s * 14, 33, 7], [s * 0.6, -0.8, 0.6], 10, 6, { seed: 30 });
		B(shin, leg, [s * 8, 23, 1], [46, 0, 0]);
		bx(shin, 3, 5, -5, 11, 19, 12, 'fur');
		bx(shin, 2, 12, -6, 13, 12, 14, 'shag');
		bx(shin, 2, 3, -6, 13, 12, 14, 'shag');
		lock(shin, [s * 8, 16, 7], [0, -0.7, 0.8], 9, 6, { seed: 31 });
		B(foot, shin, [s * 8, 6, 2], [-16, 0, 0]);
		bx(foot, 3, 0, -10, 11, 6, 17, 'foot');
		for (let k = 0; k < 4; k++) bx(foot, 5.5 + k * 2.2, 0, -16 + [0, 0.5, 1.2, 2.2][k], 2, 4, 7, 'toe');
		bx(foot, -1, 0, -10, 4, 5, 9, 'toe', { rot: [0, s * 24, 0], pivot: [s * 3, 2, -3] });
	}

	// ---------------------------------------------------------------- tail
	up = UP;
	let par = 'hips', p = [0, 33, 10];
	const TL = [9, 9, 9, 9, 8, 8], TW = [7, 7, 6, 6, 6, 5], TR = [-38, 6, 16, 26, 24, 22];
	for (let i = 0; i < 6; i++) { // each joint's rest rotation curls the next link up
		B(`tail${i + 1}`, par, p.slice(), [TR[i], 0, 0]);
		const w = TW[i];
		X(`tail${i + 1}`, -w / 2, p[1] - w / 2, p[2] - 1, w, w, TL[i] + 1, 'tail', { seed: i });
		if (i === 5) lock('tail6', [0, p[1], p[2] + 6], [0, 0.1, 1], 8, 5, { seed: 50 });
		par = `tail${i + 1}`; p = [0, p[1], p[2] + TL[i]];
	}

	// ---------------------------------------------------------------- Saiyan battle armour (own bones: hidden as one)
	B('armor_chest', 'chest', [0, 57, 0]);
	const A = 'armor_chest';
	X(A, -18, 52, -14, 36, 13, 8, 'plate', { tag: 'front' });
	X(A, -14, 64, -11, 28, 3, 6, 'plate', { tag: 'front' });
	X(A, -14, 47, -13, 28, 6, 6, 'rib', { tag: 'front' });
	X(A, -19, 50, -7, 3, 13, 18, 'plate');
	X(A, 16, 50, -7, 3, 13, 18, 'plate');
	X(A, -18, 49, 11, 36, 18, 7.5, 'plate', { tag: 'back' });
	for (const s of [-1, 1]) { // the strap and the swept shoulder wing
		X(A, s > 0 ? 9 : -16, 65, -11, 7, 8, 28, 'strap');
		const pad = s < 0 ? 'armor_pad_right' : 'armor_pad_left';
		B(pad, A, [s * 13, 72, 0]);
		let px = 12, py = 72;
		for (const [len, dep, ang] of [[12, 22, 2], [11, 20, 14], [9, 16, 32]]) {
			X(pad, s > 0 ? px : -px - len, py, -dep / 2 + 1, len, 4, dep, 'pad', { rot: [0, 0, s * ang], pivot: [s * px, py + 2, 0] });
			px += (len - 1.5) * Math.cos(ang * L.DEG); py -= (len - 1.5) * Math.sin(ang * L.DEG);
		}
	}
	B('armor_belly', 'torso', [0, 43, 0]);
	X('armor_belly', -13, 38, -8, 26, 11, 4, 'rib', { tag: 'front' });
	B('armor_hips', 'hips', [0, 37, 0]);
	X('armor_hips', -13, 36, -7, 26, 4, 18, 'belt');
	B('flap_front', 'armor_hips', [0, 37, -7], [-16, 0, 0]);
	X('flap_front', -6, 22, -9, 12, 15, 2, 'flap', { tag: 'front' });
	for (const s of [-1, 1]) {
		const n = s < 0 ? 'flap_right' : 'flap_left';
		B(n, 'armor_hips', [s * 13, 38, 1], [0, 0, s * -24]);
		X(n, s > 0 ? 13 : -15, 24, -7, 2, 14, 16, 'flap');
	}
	M.ground(c => /foot/.test(c.bone));
	M.setHeight(6, c => c.bone !== 'gold_mane' && !/^armor/.test(c.bone));
	M.k = 1 / 16;
	return M;
}
const ARMOR = /^(armor_|flap_)/;
module.exports = { build, ARMOR };
