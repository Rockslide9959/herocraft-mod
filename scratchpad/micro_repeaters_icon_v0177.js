// v0.17.7: the Subdermal Micro-Repeaters item icon (16x16) -- ONE implant (user: "look like 1 micro repeater"):
// a small gunmetal capsule lying on the diagonal, an arc-blue glowing core in its middle, a gold contact pin at each end.
//   node scratchpad/micro_repeaters_icon_v0177.js
const PNG = require('./pnglib.js');
const path = require('path');
const W = 16, H = 16, px = Buffer.alloc(W * H * 4);
function set(x, y, c, a = 255) {
	if (x < 0 || y < 0 || x >= W || y >= H) return;
	const i = (y * W + x) * 4;
	px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = a;
}
const OUT = [28, 32, 40], DARK = [62, 68, 80], MID = [104, 112, 126], LIGHT = [158, 166, 180], SHINE = [214, 220, 230];
const GOLD_D = [150, 104, 34], GOLD = [214, 162, 58], GOLD_L = [246, 214, 120];
const CORE_D = [24, 118, 170], CORE = [64, 200, 255], CORE_L = [200, 248, 255];

// the capsule: centre (7.5, 7.5), long axis on the bottom-left -> top-right diagonal
const cx = 7.5, cy = 7.5, half = 4.6, rad = 2.6;
const ux = Math.SQRT1_2, uy = -Math.SQRT1_2; // along (towards the top right)
for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
	const dx = x + 0.5 - cx - 0.5, dy = y + 0.5 - cy - 0.5;
	const a = dx * ux + dy * uy, b = -dx * uy + dy * ux; // along / across
	const ca = Math.max(-half, Math.min(half, a));
	const d = Math.hypot(a - ca, b); // distance to the capsule's spine
	if (d <= rad + 0.75) {
		let c;
		if (d > rad - 0.25) c = OUT;
		else if (b < -1.3) c = LIGHT; // the lit upper-left flank
		else if (b < -0.4) c = MID;
		else if (b > 1.2) c = DARK;
		else c = MID;
		set(x, y, c);
	}
}
// a highlight streak along the top flank
for (const [x, y] of [[5, 7], [6, 6], [7, 5], [8, 4]]) set(x, y, SHINE);
// the core: a glowing arc-reactor ring in the middle
for (const [x, y] of [[7, 7], [8, 7], [7, 8], [8, 8]]) set(x, y, CORE);
for (const [x, y] of [[7, 6], [9, 7], [6, 8], [8, 9]]) set(x, y, CORE_D);
set(7, 7, CORE_L);
set(8, 8, CORE_L);
// faint glow halo just outside the core (on the casing)
for (const [x, y] of [[6, 7], [9, 8], [8, 6], [7, 9]]) set(x, y, [120, 190, 220]);
// gold contact pins at both ends of the capsule
for (const [x, y, c] of [[3, 12, GOLD], [2, 13, GOLD_D], [4, 11, GOLD_L], [12, 3, GOLD], [13, 2, GOLD_D], [11, 4, GOLD_L]]) set(x, y, c);
// thin seam bands just inside each end cap
for (const [x, y] of [[4, 10], [5, 11], [10, 4], [11, 5]]) set(x, y, DARK);

PNG.write(path.join(__dirname, '../src/main/resources/assets/projecthero/textures/item/micro_repeaters.png'), W, H, px);
console.log('ok');
