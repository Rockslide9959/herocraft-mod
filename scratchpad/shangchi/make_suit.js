// v0.18.11 Shang-Chi's clothes: a red jacket with a dragon-scale pattern, sleeves to the elbow (the forearms stay the player's own), dark
// trousers, black shoes. No head: the player's own shows. Plain 64x64 skin files, so another skin can simply be dropped in.
//   node scratchpad/shangchi/make_suit.js
const PNG = require('../pnglib.js'), path = require('path');
const OUT = 'src/main/resources/assets/projecthero/textures/entity/shangchi';
const R = [[74, 12, 16], [104, 16, 20], [134, 22, 26], [160, 30, 32], [186, 44, 40]], K = [[18, 18, 22], [26, 26, 31], [35, 35, 41], [46, 46, 53]], G = [[122, 84, 34], [176, 130, 58], [214, 172, 92]];
function make(slim) {
	const d = Buffer.alloc(64 * 64 * 4);
	let seed = 7;
	const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
	const px = (x, y, c, a = 255) => { const i = (y * 64 + x) * 4; d[i] = c[0]; d[i + 1] = c[1]; d[i + 2] = c[2]; d[i + 3] = a; };
	// dragon scales: little arches, every other row moved over; the lit edge below, the shade above
	const scale = (x, y, base) => {
		const k = ['mhhm', 'dmmd', 'hmmh', 'mddm'][y & 3][x & 3];
		const s = base + (k === 'h' ? 0.95 : k === 'd' ? -1.15 : 0) + (rnd() - 0.5) * 0.35;
		return R[Math.max(0, Math.min(4, Math.round(s)))];
	};
	const cloth = b => K[Math.max(0, Math.min(3, Math.round(b + (rnd() - 0.5) * 0.9)))];
	const box = (u, v, w, h, dep, f) => { // f(face, x, y, w, h): face 0 right 1 front 2 left 3 back 4 top 5 bottom
		const faces = [[u, v + dep, dep, h], [u + dep, v + dep, w, h], [u + dep + w, v + dep, dep, h], [u + 2 * dep + w, v + dep, w, h], [u + dep, v, w, dep], [u + dep + w, v, w, dep]];
		faces.forEach(([x0, y0, ww, hh], k) => { for (let y = 0; y < hh; y++) for (let x = 0; x < ww; x++) { const c = f(k, x, y, ww, hh); if (c) px(x0 + x, y0 + y, c); } });
	};
	const shade = (k, y) => (k === 0 || k === 2 ? -0.5 : k === 3 ? -0.3 : 0) + (y > 8 ? -0.4 : 0);
	// ---- jacket body: dark panels down the sides, a gold-edged line of cloth knots closing it off the middle, belt
	box(16, 16, 8, 12, 4, (k, x, y, w) => {
		if (k === 5) return K[1];
		if (k === 4) return R[2];
		if (y >= 10) return y === 10 ? K[0] : cloth(1); // belt and the trousers' top
		if (k === 0 || k === 2) return x === 1 || x === 2 ? cloth(1.4) : scale(x, y, 1.9);
		if (k === 1 && x === 5) return y % 3 === 1 ? G[1] : R[0];
		if (k === 1 && y === 0 && (x === 3 || x === 4)) return K[0];
		return scale(x + (k === 3 ? 1 : 0), y, 2.5 + shade(k, y));
	});
	// the second layer: standing collar, shoulders' piping, the hem and the sash
	box(16, 32, 8, 12, 4, (k, x, y, w) => {
		if (k === 4) return (x === 0 || x === w - 1) ? G[0] : null;
		if (k === 5) return null;
		if (y === 0 && k !== 1) return R[1];
		if (y === 0) return x < 2 || x > 5 ? R[1] : x === 2 || x === 5 ? G[1] : null;
		if (y === 9) return R[0];
		if (y === 10) return k === 1 && (x === 3 || x === 4) ? G[1] : K[1];
		if (k === 1 && y > 10 && x === 2) return R[2];
		return null;
	});
	// ---- sleeves: to the elbow, a dark rolled cuff
	const aw = slim ? 3 : 4;
	const arm = (u, v, right) => box(u, v, aw, 12, 4, (k, x, y) => {
		if (k === 5) return null;
		if (k === 4) return R[2];
		if (y > 5) return null;
		if (y === 5) return K[1];
		if (y === 4) return K[2];
		const outer = right ? k === 0 : k === 2;
		if (outer && (x === 1 || x === 2) && y > 0) return y & 1 ? G[0] : cloth(1.2);
		return scale(x + k, y, 2.4 + shade(k, y));
	});
	arm(40, 16, true); arm(32, 48, false);
	const cuff = (u, v) => box(u, v, aw, 12, 4, (k, x, y) => k > 3 ? null : y === 0 ? (x & 1 ? R[3] : R[2]) : y === 5 ? K[2] : null);
	cuff(40, 32); cuff(48, 48);
	// ---- trousers: dark, a red line down the outside, tucked into black shoes
	const leg = (u, v, right) => box(u, v, 4, 12, 4, (k, x, y) => {
		if (k === 4) return K[1];
		if (k === 5) return K[0];
		if (y >= 10) return y === 11 ? [70, 66, 62] : K[0];
		const outer = right ? k === 0 : k === 2;
		if (outer && x === 1) return R[1];
		return cloth(1.7 - (y > 6 ? 0.5 : 0) + (k === 1 && y === 5 ? 0.8 : 0));
	});
	leg(0, 16, true); leg(16, 48, false);
	const shin = (u, v) => box(u, v, 4, 12, 4, (k, x, y) => k > 3 ? null : y === 8 ? K[2] : y === 9 ? K[0] : null);
	shin(0, 32); shin(0, 48);
	PNG.write(path.join(OUT, slim ? 'suit_slim.png' : 'suit.png'), 64, 64, d);
}
make(false); make(true); console.log('ok');
