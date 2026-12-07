// Tusk's arm stars: two 512x512 skin-layout overlays (wide and slim right arm + its sleeve layer), nothing but stars.
const fs = require('fs'), zlib = require('zlib');
const K = 8, N = 64 * K, SS = 3;
const crcT = [...Array(256)].map((_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xedb88320 ^ (n >>> 1) : n >>> 1; return n >>> 0; });
const crc = b => { let c = -1; for (const x of b) c = crcT[(c ^ x) & 255] ^ (c >>> 8); return (c ^ -1) >>> 0; };
const chunk = (t, d) => { const b = Buffer.concat([Buffer.from(t), d]), l = Buffer.alloc(4), c = Buffer.alloc(4); l.writeUInt32BE(d.length); c.writeUInt32BE(crc(b)); return Buffer.concat([l, b, c]); };
// face (0 outer, 1 front, 2 back), down the 12 px arm, off centre, radius, turn
const STARS = [[0, 2.7, 0, 1.6, 0.1], [0, 6.9, 0.45, 1.0, -0.3], [0, 9.6, -0.5, 0.85, 0.35], [1, 4.2, 0.1, 1.1, 0.3], [1, 8.2, -0.1, 1.1, -0.15], [2, 4.2, 0, 1.1, -0.2], [2, 8.2, 0.1, 1.1, 0.25]];
const inStar = (x, y, r, turn) => { // five points, inner radius 0.45
	const d = Math.hypot(x, y); if (d > r) return false;
	let a = (Math.atan2(y, x) + Math.PI / 2 - turn) % (Math.PI * 2 / 5); if (a < 0) a += Math.PI * 2 / 5; if (a > Math.PI / 5) a = Math.PI * 2 / 5 - a;
	const px = Math.cos(a) * d, py = Math.sin(a) * d, ix = Math.cos(Math.PI / 5) * r * 0.45, iy = Math.sin(Math.PI / 5) * r * 0.45;
	return (px - r) * iy - py * (ix - r) <= 0 === ((0 - r) * iy - 0 <= 0);
};
for (const slim of [false, true]) {
	const img = Buffer.alloc(N * N * 4), w = slim ? 3 : 4;
	for (const v0 of [20, 36]) for (const [face, v, off, rad, turn] of STARS) {
		const u0 = face === 0 ? 40 : face === 1 ? 44 : 44 + w + 4, fw = face === 0 ? 4 : w, r = rad * (face && slim ? 0.85 : 1), cx = u0 + fw / 2 + off, cy = v0 + v;
		for (let y = Math.floor((cy - 3) * K); y < (cy + 3) * K; y++) for (let x = u0 * K; x < (u0 + fw) * K; x++) {
			if (y < v0 * K || y >= (v0 + 12) * K) continue;
			let n = 0, c = [0, 0, 0];
			for (let i = 0; i < SS * SS; i++) {
				const px = (x + (i % SS + 0.5) / SS) / K - cx, py = (y + (Math.floor(i / SS) + 0.5) / SS) / K - cy;
				const col = inStar(px, py, r * 0.45, turn) ? [255, 240, 168] : inStar(px, py, r, turn) ? [255, 210, 60] : inStar(px, py, r * 1.35, turn) ? [42, 22, 4] : null;
				if (col) { n++; col.forEach((q, k) => c[k] += q); }
			}
			if (n) { const o = (y * N + x) * 4; c.forEach((q, k) => img[o + k] = q / n); img[o + 3] = 255 * n / (SS * SS); }
		}
	}
	const raw = Buffer.alloc((N * 4 + 1) * N); for (let y = 0; y < N; y++) img.copy(raw, y * (N * 4 + 1) + 1, y * N * 4, (y + 1) * N * 4);
	const h = Buffer.alloc(13); h.writeUInt32BE(N, 0); h.writeUInt32BE(N, 4); h[8] = 8; h[9] = 6;
	fs.writeFileSync(`src/main/resources/assets/projecthero/textures/entity/stand/tusk_stars_${slim ? 'slim' : 'wide'}.png`, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', h), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]));
}
