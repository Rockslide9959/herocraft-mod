// v0.18.7: draws the Gum-Gum Fruit item (16x16): a round purple fruit with darker spiral swirls and a curly green stem.
// usage: node scratchpad/luffy/make_fruit.js <out.png>
const fs = require('fs'), zlib = require('zlib');
const W = 16, H = 16, px = new Uint8Array(W * H * 4);
function set(x, y, r, g, b, a = 255) { if (x < 0 || y < 0 || x >= W || y >= H) return; const i = (y * W + x) * 4; px[i] = r; px[i + 1] = g; px[i + 2] = b; px[i + 3] = a; }
const cx = 7.5, cy = 9.0, R = 6.2;
for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
  const dx = x + 0.5 - cx - 0.5, dy = y + 0.5 - cy - 0.5, d = Math.hypot(dx, dy * 1.05);
  if (d > R) continue;
  // swirl: bands along a spiral of angle + radius
  const a = Math.atan2(dy, dx);
  const s = Math.sin(a * 1 + d * 1.35);
  const shade = 1 - Math.max(0, (dx + dy) / (R * 2.2)); // light from the top left
  let base = s > 0.35 ? [92, 34, 140] : [150, 70, 205];
  if (d > R - 0.9) base = [70, 24, 104]; // outline
  const k = Math.max(0.55, Math.min(1.15, shade));
  set(x, y, Math.min(255, base[0] * k), Math.min(255, base[1] * k), Math.min(255, base[2] * k));
}
// highlight
set(5, 6, 220, 180, 245); set(6, 6, 200, 150, 235); set(5, 7, 200, 150, 235);
// stem with a curl
for (const [x, y] of [[8, 3], [8, 2], [9, 1], [10, 1], [11, 2], [11, 3], [10, 3]]) set(x, y, 70, 150, 50);
set(7, 3, 50, 110, 36); set(10, 2, 40, 100, 30);
// png
function crc(buf) { let c, t = []; for (let n = 0; n < 256; n++) { c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; t[n] = c >>> 0; } let r = 0xffffffff; for (const b of buf) r = t[(r ^ b) & 255] ^ (r >>> 8); return (r ^ 0xffffffff) >>> 0; }
function chunk(type, data) { const l = Buffer.alloc(4); l.writeUInt32BE(data.length); const td = Buffer.concat([Buffer.from(type), data]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(td)); return Buffer.concat([l, td, c]); }
const raw = Buffer.alloc((W * 4 + 1) * H); for (let y = 0; y < H; y++) { raw[y * (W * 4 + 1)] = 0; Buffer.from(px.buffer, y * W * 4, W * 4).copy(raw, y * (W * 4 + 1) + 1); }
const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(W, 0); ihdr.writeUInt32BE(H, 4); ihdr[8] = 8; ihdr[9] = 6;
fs.writeFileSync(process.argv[2], Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
