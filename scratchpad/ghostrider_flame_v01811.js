// v0.18.11 Ghost Rider's own fire (drawn here from noise, nobody's art): hellfire.png / hellfire_blue.png -- 16 looping frames side by side,
// each 16 wide x 24 tall, one tongue with a hot heart, ragged licks and bits breaking off the top; hard edges, so it draws as cutout.
// glow.png: a soft round light, drawn additive (the flash, the halo, the embers' shine).
// node scratchpad/ghostrider_flame_v01811.js   (from the worktree root)
const p = require('./pnglib.js'), path = require('path');
const OUT = path.join(__dirname, '..', 'src/main/resources/assets/projecthero/textures/entity/ghost_rider');
const W = 16, H = 24, N = 16;
const hash = (x, y, s) => { let h = Math.imul(x, 374761393) + Math.imul(y, 668265263) + Math.imul(s, 982451653); h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) & 0xffff) / 65535; };
const sm = t => t * t * (3 - 2 * t), mod = (a, n) => ((a % n) + n) % n;
function noise(x, y, py, s) { // value noise, period py up the flame so the scroll loops
	const x0 = Math.floor(x), y0 = Math.floor(y), fx = sm(x - x0), fy = sm(y - y0);
	const a = hash(x0, mod(y0, py), s), b = hash(x0 + 1, mod(y0, py), s), c = hash(x0, mod(y0 + 1, py), s), d = hash(x0 + 1, mod(y0 + 1, py), s);
	return (a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy;
}
const PAL = { hellfire: [[122, 22, 6], [196, 44, 8], [238, 92, 14], [252, 146, 30], [255, 199, 66], [255, 240, 168]],
	hellfire_blue: [[14, 32, 120], [22, 72, 196], [38, 124, 238], [82, 176, 252], [150, 219, 255], [232, 250, 255]] };
for (const [name, pal] of Object.entries(PAL)) {
	const o = Buffer.alloc(W * N * H * 4);
	for (let f = 0; f < N; f++) for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
		const h = (H - 0.5 - y) / H, t = f / N; // h: 0 at the foot, 1 at the tip
		const sway = Math.sin((t + h * 0.9) * Math.PI * 2) * 0.13 * h + (noise(h * 3, t * 4, 4, 5) - 0.5) * 0.3 * h;
		const cx = ((x + 0.5) / W - 0.5 - sway) * 2;
		const half = 0.93 * Math.pow(1 - h, 0.62) * (h < 0.12 ? 0.82 + 1.5 * h : 1) + 0.05;
		const n = 0.62 * noise(x * 0.33 + 3, y * 0.25 + t * 6, 6, 1) + 0.38 * noise(x * 0.7, y * 0.5 + t * 12, 12, 2);
		const v = (1 - Math.abs(cx) / half) * 0.95 + (n - 0.52) * (0.55 + 1.5 * h);
		if (v <= 0.05) continue;
		const heat = v * 1.05 + (1 - h) * 0.36 - 0.2 + (n - 0.5) * 0.35;
		const k = Math.max(0, Math.min(5, Math.floor(heat * 4.6)));
		const i = (y * W * N + f * W + x) * 4;
		o[i] = pal[k][0]; o[i + 1] = pal[k][1]; o[i + 2] = pal[k][2]; o[i + 3] = 255;
	}
	p.write(path.join(OUT, name + '.png'), W * N, H, o);
}
const G = 32, g = Buffer.alloc(G * G * 4);
for (let y = 0; y < G; y++) for (let x = 0; x < G; x++) {
	const d = Math.min(1, Math.hypot(x - 15.5, y - 15.5) / 15.5), c = Math.round(255 * Math.pow(1 - d, 1.8)), i = (y * G + x) * 4;
	g[i] = g[i + 1] = g[i + 2] = c; g[i + 3] = 255;
}
p.write(path.join(OUT, 'glow.png'), G, G, g);
