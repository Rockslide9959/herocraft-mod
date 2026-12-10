// v0.18.3: generates textures/entity/backpack/bedroll.png -- a light quilted canvas (tinted per part by BedrollLayer:
// mat = the bed's colour darkened, blanket = the bed's colour, pillow = untinted white). Original art.
// usage: node scratchpad/gen_bedroll_texture.js
const fs = require('fs'), zlib = require('zlib'), path = require('path');
const W = 64, H = 64;
const px = Buffer.alloc(W * H * 4);
function set(x, y, v, a = 255) { const i = (y * W + x) * 4; px[i] = v; px[i + 1] = v; px[i + 2] = v; px[i + 3] = a; }
let seed = 7; function rnd() { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; }
for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
  let v = 236 + Math.floor(rnd() * 14);          // soft cloth noise
  if (x % 8 === 0 || y % 8 === 0) v -= 34;        // quilting stitch lines
  if ((x % 8 === 4) && (y % 8 === 4)) v -= 18;    // tufts
  set(x, y, Math.max(0, Math.min(255, v)));
}
// crc + png writer
const crcT = new Uint32Array(256); for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; crcT[n] = c >>> 0; }
function crc(b) { let c = 0xffffffff; for (const x of b) c = crcT[(c ^ x) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; }
function chunk(t, d) { const l = Buffer.alloc(4); l.writeUInt32BE(d.length); const td = Buffer.concat([Buffer.from(t), d]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(td)); return Buffer.concat([l, td, c]); }
const raw = Buffer.alloc((W * 4 + 1) * H); for (let y = 0; y < H; y++) { raw[y * (W * 4 + 1)] = 0; px.copy(raw, y * (W * 4 + 1) + 1, y * W * 4, (y + 1) * W * 4); }
const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(W, 0); ihdr.writeUInt32BE(H, 4); ihdr[8] = 8; ihdr[9] = 6;
const png = Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
const out = path.join(__dirname, '..', 'src/main/resources/assets/projecthero/textures/entity/backpack/bedroll.png');
fs.writeFileSync(out, png); console.log('wrote', out);
