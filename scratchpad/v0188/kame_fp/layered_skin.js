// v0.18.8: a 64x64 test skin with a distinct second layer: tan base arms and dark grey jacket sleeves (black cuffs) on the overlay,
// the overlay stopping above the wrist so the base hand shows. Usage: node layered_skin.js out.png
const fs = require("fs"), zlib = require("zlib");
const W = 64, H = 64, px = Buffer.alloc(W * H * 4);
const set = (x, y, c) => { const i = (y * W + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = c[3]; };
const rect = (x, y, w, h, f) => { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) set(x + i, y + j, f(i, j)); };
const tan = (i, j) => [196 - ((i + j) % 3) * 6, 140 - ((i * 3 + j) % 4) * 5, 104, 255];
const shirt = (i, j) => [70, 90 + (j % 2) * 8, 150, 255];
const legs = () => [40, 40, 70, 255];
const jacket = (i, j) => (j >= 6 ? [16, 16, 18, 255] : [118 - (i % 2) * 10, 118 - (i % 2) * 10, 124, 255]);
// limb box at u,v: width w, depth d, height h; top + bottom faces, then the four sides (only the first `rows` rows of them)
function box(u, v, w, d, h, f, rows) {
	rect(u + d, v, w, d, (i) => f(i, 0));
	rect(u + d + w, v, w, d, (i) => f(i, h - 1));
	rect(u, v + d, 2 * (w + d), rows ?? h, f);
}
box(0, 0, 8, 8, 8, tan); // head
rect(8, 8, 8, 8, (i, j) => (j === 3 && (i === 1 || i === 2 || i === 5 || i === 6) ? [40, 30, 30, 255] : j < 2 ? [40, 30, 24, 255] : tan(i, j)));
rect(8, 0, 8, 8, () => [40, 30, 24, 255]); // hair on top
box(16, 16, 8, 4, 12, shirt); // body
box(40, 16, 4, 4, 12, tan); // right arm base
box(32, 48, 4, 4, 12, tan); // left arm base
box(0, 16, 4, 4, 12, legs); // right leg
box(16, 48, 4, 4, 12, legs); // left leg
// overlay sleeves: shoulder face + the upper 8 rows of the sides; the hand (lower 4 rows) and the hand-end face stay clear
box(40, 32, 4, 4, 12, jacket, 8);
box(48, 48, 4, 4, 12, jacket, 8);
rect(48, 32, 4, 4, () => [0, 0, 0, 0]);
rect(56, 48, 4, 4, () => [0, 0, 0, 0]);
// png
const raw = Buffer.alloc((W * 4 + 1) * H);
for (let y = 0; y < H; y++) px.copy(raw, y * (W * 4 + 1) + 1, y * W * 4, (y + 1) * W * 4);
const crcT = [];
for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; crcT[n] = c >>> 0; }
const crc = (b) => { let c = 0xffffffff; for (const x of b) c = crcT[(c ^ x) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (t, d) => {
	const l = Buffer.alloc(4); l.writeUInt32BE(d.length);
	const td = Buffer.concat([Buffer.from(t), d]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(td));
	return Buffer.concat([l, td, c]);
};
const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(W, 0); ihdr.writeUInt32BE(H, 4); ihdr[8] = 8; ihdr[9] = 6;
fs.writeFileSync(process.argv[2], Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk("IHDR", ihdr),
	chunk("IDAT", zlib.deflateSync(raw)), chunk("IEND", Buffer.alloc(0))]));
