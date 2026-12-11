// v0.18.4 Nexus Tracker item sprite (16x16): a dark handheld scanner, red radar screen with a blip, antenna.
// node scratchpad/nexus_tracker_texture.js <out.png>
const zlib = require('zlib'), fs = require('fs');
const W = 16, H = 16, px = Buffer.alloc(W * H * 4);
const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16), 255];
function set(x, y, c) { if (x < 0 || y < 0 || x >= W || y >= H) return; const i = (y * W + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = c[3]; }
function rect(x0, y0, x1, y1, c) { for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) set(x, y, c); }
const OUT = hex('#141519'), BODY = hex('#3a3d45'), HI = hex('#5c606b'), LO = hex('#25272d');
const SCR = hex('#3a0505'), SCR2 = hex('#5c0a0a'), RING = hex('#a01010'), BLIP = hex('#ff3a2a'), GRIP = hex('#2b2d33');
// antenna
rect(11, 0, 11, 2, OUT); set(11, 0, BLIP);
// body
rect(3, 2, 12, 14, OUT); rect(4, 3, 11, 13, BODY);
rect(4, 3, 11, 3, HI); rect(4, 3, 4, 13, HI); rect(11, 4, 11, 13, LO); rect(4, 13, 11, 13, LO);
// screen
rect(5, 4, 10, 9, SCR);
for (let y = 4; y <= 9; y++) for (let x = 5; x <= 10; x++) { const dx = x - 7.5, dy = y - 6.5, d = Math.sqrt(dx * dx + dy * dy); if (Math.abs(d - 2.4) < 0.5) set(x, y, SCR2); }
rect(7, 4, 7, 9, SCR2); rect(5, 6, 10, 6, SCR2);
set(9, 5, BLIP); set(8, 5, RING); set(9, 6, RING);
// buttons + grip
set(5, 11, BLIP); set(7, 11, HI); set(9, 11, HI); set(10, 11, HI);
rect(5, 12, 10, 12, GRIP);
// png
const raw = Buffer.alloc((W * 4 + 1) * H);
for (let y = 0; y < H; y++) { raw[y * (W * 4 + 1)] = 0; px.copy(raw, y * (W * 4 + 1) + 1, y * W * 4, (y + 1) * W * 4); }
const crcT = []; for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; crcT[n] = c >>> 0; }
const crc = b => { let c = 0xffffffff; for (const x of b) c = crcT[(c ^ x) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
function chunk(t, d) { const l = Buffer.alloc(4); l.writeUInt32BE(d.length); const td = Buffer.concat([Buffer.from(t), d]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(td)); return Buffer.concat([l, td, c]); }
const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(W, 0); ihdr.writeUInt32BE(H, 4); ihdr[8] = 8; ihdr[9] = 6;
fs.writeFileSync(process.argv[2], Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
