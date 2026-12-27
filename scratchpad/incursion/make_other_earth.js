// v0.18.11: the other Earth as it hangs in the sky: a pixel globe seen from one side. node scratchpad/incursion/make_other_earth.js
const P = require('./pnglib.js'), path = require('path'), W = 96, px = Buffer.alloc(W * W * 4);
const h = (x, y, z) => { let v = (Math.imul(x, 374761393) + Math.imul(y, 668265263) + Math.imul(z, 1440662683)) | 0; v = Math.imul(v ^ (v >>> 13), 1274126177); return ((v ^ (v >>> 16)) >>> 0) / 4294967296; };
const L = (a, b, t) => a + (b - a) * t, s = t => t * t * (3 - 2 * t);
const n3 = (x, y, z) => { const X = Math.floor(x), Y = Math.floor(y), Z = Math.floor(z), a = s(x - X), b = s(y - Y), c = s(z - Z), q = (i, j, k) => h(X + i, Y + j, Z + k); return L(L(L(q(0, 0, 0), q(1, 0, 0), a), L(q(0, 1, 0), q(1, 1, 0), a), b), L(L(q(0, 0, 1), q(1, 0, 1), a), L(q(0, 1, 1), q(1, 1, 1), a), b), c); };
const f = (x, y, z, o) => { let v = 0, k = .5; for (let i = 0; i < o; i++) { v += n3(x, y, z) * k; x *= 2.03; y *= 2.03; z *= 2.03; k /= 2; } return v; };
for (let j = 0; j < W; j++) for (let i = 0; i < W; i++) {
	const x = (i + .5 - W / 2) / (W / 2 - 1), y = (W / 2 - j - .5) / (W / 2 - 1), r = x * x + y * y, k = (j * W + i) * 4; if (r > 1) continue;
	const z = Math.sqrt(1 - r), land = f(x * 1.7 + 5, y * 1.7 + 2, z * 1.7 + 9, 5) - .5, ice = Math.abs(y) + (n3(x * 6, y * 6, z * 6) - .5) * .12 > .86, cl = f(x * 2.6 + 20, y * 5.2, z * 2.6 + 3, 4);
	let c = land > 0 ? (land > .13 ? [150, 138, 104] : land > .06 ? [96, 124, 62] : land < .012 ? [196, 182, 128] : [58, 112, 52]) : land > -.05 ? [34, 104, 166] : [16, 62, 132];
	if (ice) c = [226, 236, 242]; if (cl > .56) c = c.map(v => L(v, 244, Math.min(.9, (cl - .56) * 7)));
	const sun = Math.max(0, x * -.42 + y * .5 + z * .76), rim = Math.pow(1 - z, 3), d = .2 + .95 * sun, step = Math.round(d * 9) / 9; // light in steps, like the rest of the game's sky
	c = c.map((v, q) => Math.min(255, v * step + rim * [30, 190, 80][q])); px.set([...c.map(Math.round), 255], k);
}
P.write(path.join(__dirname, '../../src/main/resources/assets/projecthero/textures/environment/other_earth.png'), W, W, px);
