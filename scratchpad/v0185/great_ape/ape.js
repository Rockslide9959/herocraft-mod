// v0.18.5 Great Ape (Oozaru) remodel (user: "make the great ape look more like a great ape and less like a rat", with four reference
// pictures): a gorilla build. Barrel chest and a round gut, huge rounded shoulders with the head sunk low and forward between them, long
// thick arms with big hands, short bowed legs on big hand-like feet, a flat broad ape face (short wide muzzle, heavy brow, big ears out to
// the sides), a thick tail. Same bones and rest angles as v0.18.2, so every animation and the Java bone lookups still fit.
// 96 px = 6 blocks at full size; faces -Z, the entity's right is -X; rotation X > 0 tips a bone's top forward.
'use strict';
const L = require('./lib.js');

const UP = 2; // body parts are drawn from the v0.18.2 layout; the legs are shorter now, so the body sits 7 px lower than it did
function build() {
	const M = new L.Model('great_ape', { D: 1, TW: 512 });
	let up = 0;
	const B = (n, p, piv, r) => M.bone(n, p, [piv[0], piv[1] + up, piv[2]], r);
	const X = (b, x, y, z, w, h, d, mat, o) => { if (o && o.pivot) o = Object.assign({}, o, { pivot: [o.pivot[0], o.pivot[1] + up, o.pivot[2]] }); return M.box(b, x, y + up, z, x + w, y + up + h, z + d, mat, o); };
	const shag = (b, x, y, z, w, h, d, o = {}) => X(b, x, y, z, w, h, d, 'shag', o);
	const lock = (b, at, dir, len, w, o = {}) => {
		let d = L.vnorm(dir), q = [at[0], at[1] + up, at[2]]; const mat = o.mat || 'lock', n = len > 10 ? 4 : 3;
		for (let i = 0; i < n; i++) {
			const sp = mat === 'spike', ww = Math.max(sp ? 2 : 1, Math.round(w * (sp ? [1, 0.8, 0.58, 0.36][i] : 1 - i / n))), ll = sp ? len * [0.32, 0.28, 0.23, 0.17][i] : len / n;
			M.stick(b, q, d, ll + 1.2, [ww, Math.max(1, ww - 1)], i < n / 2 ? mat : mat + '_tip', Object.assign({}, o, { seed: (o.seed || 0) + i }));
			q = L.vadd(q, L.vsc(d, ll)); d = L.vnorm(L.vadd(d, o.bend || [0, -0.18, 0]));
		}
	};

	B('root', null, [0, 0, 0]);
	B('hips', 'root', [0, 34, 2], [3, 0, 0]);
	// ---------------------------------------------------------------- pelvis: wide
	X('hips', -14, 26, -8, 28, 14, 18, 'fur');
	shag('hips', -15, 23, -9, 30, 9, 20);
	X('hips', -10, 25, 8, 20, 10, 5, 'fur');

	// ---------------------------------------------------------------- the gut: big and round, lighter brown in front
	B('torso', 'hips', [0, 38, 3], [9, 0, 0]);
	X('torso', -16, 33, -12, 32, 19, 22, 'belly');
	X('torso', -13, 35, -15, 26, 15, 3, 'belly');
	X('torso', -9, 37, -17, 18, 10, 2, 'belly');
	shag('torso', -17, 40, -9, 34, 9, 18);
	// ---------------------------------------------------------------- the barrel chest
	B('chest', 'torso', [0, 49, 3], [14, 0, 0]);
	X('chest', -20, 48, -11, 40, 19, 24, 'fur', { tag: 'chest' });
	X('chest', -16, 50, -13, 32, 15, 2, 'belly');
	X('chest', -17, 64, -9, 34, 8, 21, 'fur');
	shag('chest', -21, 45, -10, 42, 11, 24);
	// the back: a high round hump under the shaggy rows
	X('chest', -16, 55, 12, 32, 13, 4, 'fur');
	X('chest', -13, 67, 2, 26, 6, 13, 'fur');
	shag('chest', -18, 59, 0, 36, 10, 18);
	shag('chest', -15, 50, 0, 30, 10, 17);
	B('back_fur', 'chest', [0, 60, 12]);
	for (const [y, z, row] of [[71, 13, [-9, 0, 9]], [67, 16, [-14, -5, 5, 14]], [62, 17, [-15, -8, 0, 8, 15]], [56, 17, [-13, -4, 4, 13]], [50, 16, [-9, 0, 9]]])
		for (const x of row) { const j = k => L.hash3(x + 50, y, k) - 0.5; lock('back_fur', [x + j(1) * 4, y + j(2) * 5, z - 2], [x * 0.02 + j(3) * 0.5, -0.9, 0.42 + j(4) * 0.2], 10 + j(5) * 6, 5 + Math.round(j(6) * 3 + 1), { seed: x + 40 + y, bend: [j(7) * 0.2, -0.12, -0.02] }); }

	// ---------------------------------------------------------------- head: low between the shoulders, almost no neck
	B('neck', 'chest', [0, 64, -4], [-4, 0, 0]);
	X('neck', -11, 58, -12, 22, 10, 14, 'fur');
	shag('neck', -13, 56, -13, 26, 10, 16);
	B('head', 'neck', [0, 66, -9], [-20, 0, 0]);
	// a round, broad skull; the face is a flat tan plate with the brow over it
	X('head', -12, 61, -25, 24, 20, 20, 'skull');
	X('head', -10, 81, -22, 20, 3, 15, 'fur');
	X('head', -13, 64, -21, 26, 14, 14, 'fur');
	X('head', -11, 68, -26, 22, 8, 1, 'eyes');
	X('head', -12, 76, -28.5, 24, 5, 5, 'brow');
	for (const s of [-1, 1]) X('head', s > 0 ? 1 : -13, 78, -29, 12, 3, 4, 'brow', { rot: [4, 0, s * -10], pivot: [0, 79, -26] }); // the angry V
	// the muzzle: short, wide and protruding, flat nostrils on top, the upper lip over a row of teeth and fangs
	X('head', -9, 63, -33, 18, 7, 8, 'muzzle');
	X('head', -7, 68, -31.5, 14, 3, 6, 'muzzle');
	X('head', -4, 70.5, -31, 8, 1.5, 3, 'nose');
	X('head', -8, 62, -32.5, 16, 1, 7, 'gum');
	X('head', -7, 61.2, -33.4, 14, 2, 1, 'teeth');
	for (const s of [-1, 1]) {
		X('head', s > 0 ? 5.4 : -7.4, 58.5, -33.6, 2, 4, 2, 'fang');
		X('head', s > 0 ? 7.6 : -8.6, 61.2, -32, 1, 2, 6, 'teeth');
		X('head', s > 0 ? 8 : -14, 63, -27, 6, 9, 7, 'cheekbone', { rot: [0, s * 12, 0], pivot: [s * 10, 67, -22] });
		// shaggy cheeks and sideburns, swept back and out
		for (const [y, z, l, w, dy] of [[76, -17, 11, 6, 0.25], [71, -19, 13, 7, -0.1], [66, -20, 13, 7, -0.5], [62, -19, 11, 6, -0.9]]) lock('head', [s * 11.5, y, z], [s * 0.85, dy, 0.6], l, w, { seed: y * 3 + s });
		// big pointed ears out to the sides
		const e = s < 0 ? 'right_ear' : 'left_ear';
		B(e, 'head', [s * 12, 75, -14], [0, s * -20, s * 14]);
		X(e, s > 0 ? 11 : -21, 70, -15, 10, 11, 2, 'ear');
		X(e, s > 0 ? 16 : -22, 80, -15, 6, 6, 2, 'ear_tip');
		X(e, s > 0 ? 19 : -23, 85, -15, 4, 3, 2, 'ear_tip');
	}
	for (const [x, y, z, dx, dy, dz, l, w] of [[0, 83, -21, 0, 0.6, 1, 10, 7], [-6, 83, -18, -0.3, 0.55, 1, 10, 6], [6, 83, -18, 0.3, 0.55, 1, 10, 6], [0, 83, -12, 0, 0.35, 1, 11, 8], [-8, 81, -10, -0.45, 0.2, 1, 10, 6], [8, 81, -10, 0.45, 0.2, 1, 10, 6]])
		lock('head', [x, y, z], [dx, dy, dz], l, w, { seed: x + 3 - z });
	B('jaw', 'head', [0, 63, -20], [13, 0, 0]);
	X('jaw', -8, 56, -32, 16, 5, 13, 'jaw');
	X('jaw', -10, 55, -22, 20, 7, 9, 'jawfur');
	X('jaw', -6, 59.6, -30, 12, 1, 10, 'tongue');
	X('jaw', -6.5, 60, -32.4, 13, 1.6, 1, 'teeth');
	for (const s of [-1, 1]) {
		X('jaw', s > 0 ? 4.6 : -6.6, 59, -32.6, 2, 4, 2, 'fang_low');
		X('jaw', s > 0 ? 6.6 : -7.6, 60, -30, 1, 1.5, 7, 'teeth');
	}
	for (const x of [-6, 0, 6]) lock('jaw', [x, 57, -23 + Math.abs(x) * 0.6], [x * 0.05, -1, 0.35], 10, 6, { seed: 8 + x, bend: [0, 0, 0.1] });
	// Golden Great Ape only: the Super Saiyan mane, hard spikes swept up and back
	B('gold_mane', 'head', [0, 78, -14]);
	for (const [x, y, z, dx, dy, dz, l, w] of [[0, 81, -24, 0, 1, 0.35, 15, 9], [-7, 80, -22, -0.45, 1, 0.45, 14, 8], [7, 80, -22, 0.45, 1, 0.45, 14, 8], [-4, 80, -15, -0.15, 1, 0.8, 18, 10], [5, 80, -14, 0.25, 0.95, 0.8, 17, 9], [-10, 78, -16, -0.95, 0.8, 0.6, 14, 8], [10, 78, -16, 0.95, 0.8, 0.6, 14, 8], [-5, 78, -9, -0.35, 0.5, 1, 17, 9], [5, 78, -9, 0.35, 0.5, 1, 17, 9], [0, 74, -8, 0, 0.1, 1, 16, 9]])
		lock('gold_mane', [x, y, z], [dx, dy, dz], l, w, { seed: 60 + x + z, bend: [0, 0.1, 0.05], mat: 'spike' });

	for (const b of M.bones) if (b.name !== 'root') { b.pivot[1] += UP; for (const c of b.cubes) { c.from[1] += UP; c.to[1] += UP; if (c.pivot) c.pivot[1] += UP; } }

	// ---------------------------------------------------------------- arms: long and thick, huge rounded shoulders, big hands
	up = UP;
	for (const s of [-1, 1]) {
		const S = s < 0 ? 'right' : 'left';
		const at = (x, w) => s > 0 ? x : -x - w;
		const bx = (b, x, y, z, w, h, d, m, o) => X(b, at(x, w), y, z, w, h, d, m, o);
		const arm = `${S}_arm`, fore = `${S}_forearm`, hand = `${S}_hand`;
		B(arm, 'chest', [s * 21, 66, 0], [-20, 0, s * -12]);
		bx(arm, 14, 56, -9, 18, 17, 18, 'fur', { tag: 'shoulder' });
		bx(arm, 16, 72, -7, 14, 4, 14, 'fur');
		bx(arm, 17, 36, -6, 12, 22, 12, 'fur');
		bx(arm, 13, 51, -10, 20, 11, 20, 'shag');
		bx(arm, 16, 40, -7, 14, 12, 14, 'shag');
		B(`${S}_shoulder_fur`, arm, [s * 21, 66, 0]);
		lock(`${S}_shoulder_fur`, [s * 30, 68, 2], [s * 0.8, -0.35, 0.5], 10, 7, { seed: 20 });
		lock(`${S}_shoulder_fur`, [s * 29, 61, 6], [s * 0.5, -0.8, 0.8], 10, 6, { seed: 21 });
		lock(`${S}_shoulder_fur`, [s * 24, 73, 6], [s * 0.3, -0.5, 1], 9, 6, { seed: 25 });
		B(fore, arm, [s * 23, 38, 0], [-24, 0, s * 8]);
		bx(fore, 16.5, 13, -6.5, 13, 26, 13, 'fur');
		bx(fore, 15.5, 27, -7.5, 15, 12, 15, 'shag');
		bx(fore, 15.5, 15, -7.5, 15, 12, 15, 'shag');
		lock(fore, [s * 24, 37, 6], [s * 0.15, -0.5, 1], 10, 6, { seed: 22 });
		lock(fore, [s * 28, 30, 5], [s * 0.6, -0.9, 0.6], 10, 6, { seed: 23 });
		lock(fore, [s * 22, 24, 6], [0, -0.9, 0.7], 9, 5, { seed: 24 });
		B(hand, fore, [s * 23, 14, 0], [16, 0, 0]);
		bx(hand, 16.5, 3, -7, 13, 12, 14, 'hand');
		B(`${S}_fingers`, hand, [s * 22, 4, -1], [14, 0, 0]);
		for (let k = 0; k < 4; k++) {
			const z = -7 + k * 3.4, ln = [7, 8, 8, 7][k];
			bx(`${S}_fingers`, 20.5, 4 - ln, z, 5, ln, 3.2, 'finger');
			bx(`${S}_fingers`, 17, 4 - ln - 1, z, 6, 3, 3.2, 'fingertip');
		}
		B(`${S}_thumb`, hand, [s * 18, 9, -7], [-24, 0, s * 18]);
		bx(`${S}_thumb`, 15.5, 1, -9, 4, 9, 4, 'finger');
	}

	// ---------------------------------------------------------------- legs: short, thick and bowed; big hand-like feet
	up = 0;
	for (const s of [-1, 1]) {
		const S = s < 0 ? 'right' : 'left';
		const at = (x, w) => s > 0 ? x : -x - w;
		const bx = (b, x, y, z, w, h, d, m, o) => X(b, at(x, w), y, z, w, h, d, m, o);
		const leg = `${S}_leg`, shin = `${S}_shin`, foot = `${S}_foot`;
		B(leg, 'root', [s * 9, 36, 3], [-30, s * -16, s * -9]);
		bx(leg, 0, 17, -8, 18, 22, 18, 'fur');
		bx(leg, -1, 27, -9, 20, 12, 20, 'shag');
		bx(leg, -1, 16, -9, 20, 12, 20, 'shag');
		lock(leg, [s * 16, 30, 7], [s * 0.6, -0.8, 0.6], 10, 7, { seed: 30 });
		B(shin, leg, [s * 9, 19, 1], [46, 0, 0]);
		bx(shin, 1.5, 4, -7, 15, 17, 15, 'fur');
		bx(shin, 0.5, 10, -8, 17, 11, 17, 'shag');
		lock(shin, [s * 9, 14, 8], [0, -0.7, 0.8], 9, 6, { seed: 31 });
		B(foot, shin, [s * 9, 5, 2], [-16, 0, 0]);
		bx(foot, 1, 0, -12, 16, 6, 20, 'foot');
		for (let k = 0; k < 4; k++) bx(foot, 3 + k * 3.4, 0, -21 + [0.6, 0, 0.4, 1.4][k], 3, 4, 10, 'toe');
		bx(foot, -3, 0, -12, 5, 5, 10, 'toe', { rot: [0, s * 26, 0], pivot: [s * 2, 2, -4] }); // the big toe, out to the inside like a thumb
	}

	// ---------------------------------------------------------------- tail: long and thick, curling up behind
	up = UP;
	let par = 'hips', p = [0, 33, 12];
	const TL = [9, 9, 9, 9, 9, 8], TW = [9, 9, 8, 8, 7, 6], TR = [-38, 6, 16, 26, 24, 22];
	for (let i = 0; i < 6; i++) {
		B(`tail${i + 1}`, par, p.slice(), [TR[i], 0, 0]);
		const w = TW[i];
		X(`tail${i + 1}`, -w / 2, p[1] - w / 2, p[2] - 1, w, w, TL[i] + 1, 'tail', { seed: i });
		if (i === 5) lock('tail6', [0, p[1], p[2] + 6], [0, 0.1, 1], 9, 6, { seed: 50 });
		par = `tail${i + 1}`; p = [0, p[1], p[2] + TL[i]];
	}

	M.ground(c => /foot/.test(c.bone));
	M.setHeight(6, c => c.bone !== 'gold_mane');
	M.k = 1 / 16;
	return M;
}
module.exports = { build };
