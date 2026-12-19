// v0.18.10 Asta's transformation orb textures: asta_orb_swirl.png (the opaque black sphere, slow violet-black swirl arms) and
// asta_orb_crackle.png (anti-magic crackle drawn full-bright over it: jagged violet bolts on transparent).
//   node scratchpad/asta_orb_textures_v0189.js
const path = require('path');
const png = require('./pnglib.js');
const TEX = path.join(__dirname, '..', 'src/main/resources/assets/projecthero/textures/entity/asta');
const W = 64, H = 32;
let seed = 11;
const rnd = () => ((seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff);

// the swirl: three spiral arms (u wraps round the sphere, v runs pole to pole), near-black with violet-grey arms
const swirl = Buffer.alloc(W * H * 4);
for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
	const u = x / W, v = y / H;
	const arm = Math.sin((u * 3 + v * 2.2) * Math.PI * 2 + Math.sin(v * Math.PI * 3) * 0.8);
	const k = Math.max(0, arm) ** 3;
	const n = (rnd() - 0.5) * 6;
	const r = 7 + k * 30 + n, g = 5 + k * 14 + n, b = 10 + k * 46 + n;
	swirl.set([r, g, b, 255].map(c => Math.max(0, Math.min(255, Math.round(c)))), (y * W + x) * 4);
}
png.write(path.join(TEX, 'asta_orb_swirl.png'), W, H, swirl);

// the crackle: random jagged bolts, a bright core with a dim halo
const crackle = Buffer.alloc(W * H * 4);
const plot = (x, y, c) => {
	x = ((Math.round(x) % W) + W) % W; y = Math.round(y);
	if (y < 0 || y >= H) return;
	const i = (y * W + x) * 4;
	if (crackle[i + 3] < c[3]) crackle.set(c, i);
};
for (let b = 0; b < 9; b++) {
	let x = rnd() * W, y = 2 + rnd() * (H - 4), dx = (rnd() < 0.5 ? -1 : 1), len = 8 + Math.floor(rnd() * 12);
	for (let k = 0; k < len; k++) {
		plot(x, y, [190, 130, 255, 255]);
		plot(x, y - 1, [90, 40, 160, 160]); plot(x, y + 1, [90, 40, 160, 160]);
		x += dx; y += Math.round((rnd() - 0.5) * 2.4);
		if (rnd() < 0.15) { // a fork
			let fx = x, fy = y;
			for (let j = 0; j < 4; j++) { fx += dx; fy += rnd() < 0.5 ? 1 : -1; plot(fx, fy, [140, 80, 220, 220]); }
		}
	}
}
png.write(path.join(TEX, 'asta_orb_crackle.png'), W, H, crackle);
console.log('wrote asta_orb_swirl.png, asta_orb_crackle.png');
