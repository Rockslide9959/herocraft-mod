// Tusk's arm stars: two 1536x1536 skin-layout overlays (wide and slim right arm + its sleeve layer). Many small orange-outlined stars, thick on the
// hand, fewer up the arm, the last at mid-bicep. Laid out round the arm as one strip, so a star runs over an edge instead of being cut off.
// node scratchpad/stands_v0182/make_stars.js [preview.png]
const pnglib = require('../pnglib.js');
const K = 24, N = 64 * K, SS = 3, mix = (a, b, t) => a.map((q, i) => q + (b[i] - q) * t), sm = (a, b, x) => { x = Math.max(0, Math.min(1, (x - a) / (b - a))); return x * x * (3 - 2 * x); };
/** Distance to a rounded five-point star's edge, < 0 inside. */
const star = (x, y, R, turn) => {
	const a = Math.PI / 5, r = R * 0.5, l = Math.hypot(x, y); let th = Math.atan2(x, -y) + turn; th = Math.abs(((th % (2 * a)) + 3 * a) % (2 * a) - a);
	const px = l * Math.sin(th), py = l * Math.cos(th), ex = r * Math.sin(a), ey = r * Math.cos(a) - R;
	return (px * -ey + (py - R) * ex) / Math.hypot(ex, ey);
};
/** [r g b a] for a star of radius R at distance (x, y) from its middle. */
const paint = (x, y, R, turn) => {
	const d = star(x, y, R, turn), w = R * 0.15, l = Math.hypot(x, y) / R;
	if (l > 1.8) return null;
	if (d < -w) return [...mix([255, 238, 160], [255, 196, 84], sm(0, 0.55, l)), 0.8]; // the warm middle
	if (d < w) return [...mix([238, 122, 18], [214, 92, 10], sm(-w, w, d)), 0.95]; // the orange line
	return [244, 142, 52, 0.26 * (1 - sm(0, R * 0.6, d))]; // flushed skin round it
};
for (const slim of [false, true]) {
	let s = slim ? 77 : 4242; const rnd = () => (s = s * 16807 % 2147483647) / 2147483647;
	const w = slim ? 3 : 4, round = 8 + 2 * w, img = Buffer.alloc(N * N * 4), stars = [], cap = [];
	// how far apart they keep: close on the hand, wide at the bicep
	const gap = v => 0.94 + 0.2 * sm(9, 7.4, v) + 1.25 * sm(8.2, 3.2, v);
	for (let i = 0; i < 14000; i++) {
		const v = 3 + rnd() * 8.45, u = rnd() * round, R = (0.34 - 0.06 * sm(9, 4, v)) * (0.82 + rnd() * 0.36);
		if (stars.every(q => { const du = Math.abs(q.u - u); return Math.hypot(Math.min(du, round - du), q.v - v) > (gap(v) + gap(q.v)) / 2; })) stars.push({ u, v, R, t: rnd() * 6.28 });
	}
	for (let i = 0; i < 900; i++) { const u = 0.65 + rnd() * (w - 1.3), v = 0.65 + rnd() * 2.7; if (cap.every(q => Math.hypot(q.u - u, q.v - v) > 1.0)) cap.push({ u, v, R: 0.3 + rnd() * 0.08, t: rnd() * 6.28 }); }
	const plot = (x, y, f) => { let a = 0, c = [0, 0, 0]; for (let i = 0; i < SS * SS; i++) { const q = f((x + (i % SS + 0.5) / SS) / K, (y + (Math.floor(i / SS) + 0.5) / SS) / K); if (q) { a += q[3]; for (let k = 0; k < 3; k++) c[k] += q[k] * q[3]; } } const o = (y * N + x) * 4; if (a > 0) { for (let k = 0; k < 3; k++) img[o + k] = c[k] / a; img[o + 3] = 255 * a / SS / SS; } else { img[o] = 244; img[o + 1] = 142; img[o + 2] = 52; } };
	const best = (list, du, v) => { let b = null; for (const q of list) { const c = paint(du(q.u), v - q.v, q.R, q.t); if (c && (!b || c[3] > b[3])) b = c; } return b; };
	for (const v0 of [20, 36]) {
		for (let y = v0 * K; y < (v0 + 12) * K; y++) for (let x = 40 * K; x < (40 + round) * K; x++) plot(x, y, (X, Y) => best(stars, u => { const d = X - 40 - u; return d - round * Math.round(d / round); }, Y - v0));
		for (let y = (v0 - 4) * K; y < v0 * K; y++) for (let x = (44 + w) * K; x < (44 + 2 * w) * K; x++) plot(x, y, (X, Y) => best(cap, u => X - 44 - w - u, Y - v0 + 4)); // the hand's end
	}
	pnglib.write(`src/main/resources/assets/projecthero/textures/entity/stand/tusk_stars_${slim ? 'slim' : 'wide'}.png`, N, N, img);
	console.log(slim ? 'slim' : 'wide', stars.length, '+', cap.length, 'stars');
	if (process.argv[2] && !slim) { // the strip on light and dark skin
		const W = round * 32, H = 12 * 32, o = Buffer.alloc(W * 2 * H * 4); for (let y = 0; y < H; y++) for (let x = 0; x < W * 2; x++) { const i = ((20 * K + (y >> 1)) * N + 40 * K + ((x % W) >> 1)) * 4, a = img[i + 3] / 255, b = x < W ? [235, 200, 170] : [110, 70, 48], q = (y * W * 2 + x) * 4; for (let k = 0; k < 3; k++) o[q + k] = b[k] + (img[i + k] - b[k]) * a; o[q + 3] = 255; } pnglib.write(process.argv[2], W * 2, H, o);
	}
}
