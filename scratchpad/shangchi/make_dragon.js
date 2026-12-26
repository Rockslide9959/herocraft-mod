// v0.18.11 Shang-Chi: the Great Protector's textures. dragon_scales (64 x 64, tiles along the body: u goes round it, belly at 0/1, back at 0.5)
// and dragon_parts (64 x 64: hide 0-31,0-31 | face 32-63,0-15 | mouth 32-63,16-31 | mane 0-31,32-63 | horn 32-47,32-63 | claw 48-63,32-47 | white 48-63,48-63).
const fs = require('fs'), path = require('path'), PNG = require('../pnglib.js');
const OUT = 'src/main/resources/assets/projecthero/textures/entity/shangchi';
let seed = 11; const rnd = () => ((seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff);
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * Math.max(0, Math.min(1, t)));
// pearl and silver: his ring colour is laid over it when it is drawn
const DEEP = [62, 68, 82], SEA = [142, 152, 168], PEARL = [226, 236, 242], WHITE = [252, 254, 255], RED = [150, 152, 164], GOLD = [226, 216, 194], BLACK = [16, 18, 24];
function scale(x, y, w, h) { // rows of round scales, each lying over the next
	const row = Math.floor(y / h), ox = row % 2 ? w / 2 : 0, cx = (((x + ox) % w) + w) % w - w / 2 + 0.5, cy = (y % h) + 0.5;
	const r = Math.hypot(cx / (w / 2), (cy - h * 0.2) / (h * 0.95));
	return r > 0.98 ? -1 : r;
}
function img(w, h, f) {
	const d = Buffer.alloc(w * h * 4);
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const c = f(x, y), i = (y * w + x) * 4; for (let k = 0; k < 4; k++) d[i + k] = Math.max(0, Math.min(255, Math.round(c[k] === undefined ? 255 : c[k]))); }
	return d;
}
const hide = (x, y, up) => { const s = scale(x, y, 8, 8), n = rnd() * 0.12; if (s < 0) return mix(DEEP, BLACK, 0.35); const c = mix(mix(DEEP, SEA, up), PEARL, (1 - s) * 0.25 + (s > 0.72 ? 0.62 : 0) + n); return c; };
const scales = img(64, 64, (x, y) => {
	const u = Math.abs(x + 0.5 - 32) / 32; // 0 the back .. 1 the belly
	if (u > 0.76) { const k = y % 8; return [...mix(PEARL, k === 0 ? DEEP : k === 1 ? WHITE : [196, 206, 216], k === 0 ? 0.75 : 0.5 + rnd() * 0.2), 235]; } // belly plates
	if (u > 0.70) return [...mix(GOLD, WHITE, 0.25 + rnd() * 0.2), 240];
	const c = hide(x, y, u * 1.1);
	return [...(u < 0.10 ? mix(c, RED, 0.62) : c), 222];
});
const parts = img(64, 64, (x, y) => {
	if (x < 32 && y < 32) return [...hide(x, y, 0.5), 240];
	if (x >= 32 && y < 16) { // the side of the head: eye at 41..46
		const c = hide(x, y, 0.4), dx = (x - 43.5) / 4, dy = (y - 5.5) / 2.4, r = Math.hypot(dx, dy);
		if (r < 1) return [...(Math.abs(x - 43.5) < 1 ? BLACK : mix([214, 220, 232], [255, 255, 255], 1 - r)), 255];
		if (r < 1.5) return [...BLACK, 255];
		return [...(y < 3 ? mix(c, RED, 0.6) : y > 13 ? mix(c, PEARL, 0.7) : c), 245];
	}
	if (x >= 32 && y < 32) { const t = (x % 5), tooth = y - 16 < 7 - Math.abs(t - 2) * 2.6 && y - 16 >= 0; return [...(tooth ? mix(WHITE, PEARL, rnd() * 0.4) : mix([120, 14, 26], [66, 6, 16], rnd() * 0.6)), 255]; }
	if (x < 32) { // mane: strands from the root (y 32) to ragged tips
		const k = (y - 32) / 31, strand = Math.sin(x * 1.9) * 0.5 + 0.5, len = 0.55 + 0.45 * (Math.sin(x * 0.83 + 1) * 0.5 + 0.5) * (0.6 + 0.4 * strand);
		if (k > len) return [255, 255, 255, 0];
		return [...mix(mix(WHITE, [196, 204, 216], strand * 0.7), RED, k * k * 1.2), 250 - k * 60];
	}
	if (x < 48) { const k = (y - 32) / 31; return [...mix(mix([96, 92, 88], GOLD, k * 1.3), WHITE, (y % 5 === 0 ? 0 : 0.18) + (x % 4 === 0 ? 0.2 : 0)), 255]; }
	if (y < 48) return [...mix(BLACK, PEARL, 0.35 + (y - 32) / 24), 255];
	return [255, 255, 255, 255];
});
PNG.write(path.join(OUT, 'dragon_scales.png'), 64, 64, scales);
PNG.write(path.join(OUT, 'dragon_parts.png'), 64, 64, parts);
