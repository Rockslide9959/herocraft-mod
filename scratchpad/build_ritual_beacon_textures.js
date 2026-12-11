// v0.18.5: the Ritual Beacon's block textures (dark stone, gold trim, a red crystal core) and the Blue awakening's crystal shell
// (64x64, the player-skin layout, so it wraps every model part; plus a cracked copy).
// Run: node scratchpad/build_ritual_beacon_textures.js
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'projecthero', 'textures');

const CRC_TABLE = (() => { const t = new Uint32Array(256); for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; t[n] = c >>> 0; } return t; })();
const crc32 = (buf) => { let c = 0xffffffff; for (let i = 0; i < buf.length; i++) c = CRC_TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (type, data) => { const len = Buffer.alloc(4); len.writeUInt32BE(data.length, 0); const td = Buffer.concat([Buffer.from(type, 'ascii'), data]); const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(td), 0); return Buffer.concat([len, td, crc]); };
function encode(w, h, data) {
	const stride = w * 4;
	const raw = Buffer.alloc((stride + 1) * h);
	for (let y = 0; y < h; y++) { raw[y * (stride + 1)] = 0; data.copy(raw, y * (stride + 1) + 1, y * stride, y * stride + stride); }
	const ihdr = Buffer.alloc(13);
	ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
	return Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]), chunk('IHDR', ihdr),
		chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
}
function hash(x, y, s = 0) {
	let h = (x * 374761393 + y * 668265263 + s * 1442695041) >>> 0;
	h = ((h ^ (h >>> 13)) * 1274126177) >>> 0;
	return ((h ^ (h >>> 16)) & 0xffff) / 0xffff;
}
function img(w, h, fn) {
	const d = Buffer.alloc(w * h * 4);
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
		const [r, g, b, a] = fn(x, y);
		const i = (y * w + x) * 4;
		d[i] = Math.max(0, Math.min(255, r)); d[i + 1] = Math.max(0, Math.min(255, g)); d[i + 2] = Math.max(0, Math.min(255, b)); d[i + 3] = a === undefined ? 255 : a;
	}
	return { w, h, d };
}
function save(rel, im) {
	const out = path.join(ROOT, rel);
	fs.mkdirSync(path.dirname(out), { recursive: true });
	fs.writeFileSync(out, encode(im.w, im.h, im.d));
	console.log('wrote', out);
}

// dark stone: near-black with a cool purple cast, blocky noise
const stone = (x, y) => { const n = hash(x >> 1, y >> 1, 3) * 14 + hash(x, y, 4) * 8; return [22 + n, 18 + n, 26 + n]; };
const GOLD = [[255, 214, 92], [236, 176, 44], [176, 118, 20]];
const gold = (k) => GOLD[Math.max(0, Math.min(2, k))];

// the base slab's side (rows 12-15 used): dark with a gold band
save('block/ritual_beacon_base.png', img(16, 16, (x, y) => {
	if (y === 12 || y === 15) return gold(y === 12 ? 0 : 2);
	if (y === 13 || y === 14) return (x % 4 === 1) ? gold(0) : stone(x, y);
	return stone(x, y);
}));
// the pillar's side: gold edges, a gold rune down the middle
save('block/ritual_beacon_pillar.png', img(16, 16, (x, y) => {
	if (x <= 1 || x >= 14) return gold(x === 0 || x === 15 ? 2 : 1);
	const rune = (x === 7 || x === 8) && y >= 6 && y <= 13 || (y === 7 || y === 11) && x >= 5 && x <= 10 || y === 9 && (x === 5 || x === 10);
	if (rune) return [255, 70, 60];
	return stone(x, y);
}));
// the tops: dark stone in a gold frame
save('block/ritual_beacon_top.png', img(16, 16, (x, y) => {
	const e = Math.min(x, y, 15 - x, 15 - y);
	if (e === 0) return gold(2);
	if (e === 1) return gold(0);
	if (e === 3 && (x + y) % 2 === 0) return gold(1);
	return stone(x, y);
}));
// the red crystal core: facets of deep red to hot pink-white
save('block/ritual_beacon_core.png', img(16, 16, (x, y) => {
	const cx = 7.5, cy = 7.5, d = Math.abs(x - cx) + Math.abs(y - cy);
	const facet = ((x + y) >> 2) % 2 === 0 ? 1 : 0.8;
	const hot = Math.max(0, 1 - d / 9);
	return [150 + 105 * hot, 10 + 120 * hot * hot, 24 + 110 * hot * hot].map(v => v * facet);
}));

// the crystal shell: pale blue, faceted (cells), brighter facet edges; see-through
function cells(x, y) {
	// a few seed points per 8x8 tile: distance to the nearest two gives facet edges
	let d1 = 99, d2 = 99, id = 0;
	for (let ty = -1; ty <= 1; ty++) for (let tx = -1; tx <= 1; tx++) {
		const gx = (x >> 3) + tx, gy = (y >> 3) + ty;
		for (let k = 0; k < 2; k++) {
			const px = gx * 8 + hash(gx, gy, 10 + k) * 8, py = gy * 8 + hash(gx, gy, 20 + k) * 8;
			const d = Math.hypot(x + 0.5 - px, y + 0.5 - py);
			if (d < d1) { d2 = d1; d1 = d; id = gx * 31 + gy * 17 + k; } else if (d < d2) d2 = d;
		}
	}
	return { edge: d2 - d1, id };
}
const shell = (x, y) => {
	const { edge, id } = cells(x, y);
	const tone = 0.85 + hash(id, 7, 30) * 0.15;
	if (edge < 0.9) return [235, 250, 255, 230];
	return [190 * tone, 228 * tone, 255 * tone, 150 + hash(id, 3, 40) * 40];
};
save('entity/saiyan/crystal_shell.png', img(64, 64, shell));
// cracked: bright white lines wandering across it
const cracked = img(64, 64, shell);
for (let c = 0; c < 26; c++) {
	let x = hash(c, 1, 50) * 64, y = hash(c, 2, 50) * 64, a = hash(c, 3, 50) * Math.PI * 2;
	for (let s = 0; s < 22; s++) {
		const ix = Math.floor(x), iy = Math.floor(y);
		if (ix >= 0 && iy >= 0 && ix < 64 && iy < 64) {
			const i = (iy * 64 + ix) * 4;
			cracked.d[i] = 255; cracked.d[i + 1] = 255; cracked.d[i + 2] = 255; cracked.d[i + 3] = 255;
		}
		a += (hash(c, s, 60) - 0.5) * 1.2;
		x += Math.cos(a); y += Math.sin(a);
	}
}
save('entity/saiyan/crystal_shell_cracked.png', cracked);
