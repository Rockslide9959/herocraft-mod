// v0.18.11: the Stark recovery drone's texture (swatches of plating, 128x64). node scratchpad/suit_calls/recovery_drone_texture.js
const zlib = require('zlib'), fs = require('fs');
const W = 128, H = 64, px = Buffer.alloc(W * H * 4);
let seed = 7; const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
function swatch(x0, y0, w, h, c, panel) {
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    let k = 0.93 + rnd() * 0.12;
    if (panel) { if (x % 9 === 0 || y % 7 === 0) k *= 0.72; else if (x % 9 === 1 || y % 7 === 1) k *= 1.16; }
    const i = ((y0 + y) * W + x0 + x) * 4;
    for (let j = 0; j < 3; j++) px[i + j] = Math.max(0, Math.min(255, Math.round(c[j] * k)));
    px[i + 3] = 255;
  }
}
swatch(0, 0, 48, 20, [150, 22, 26], true); swatch(48, 0, 48, 20, [214, 166, 62], true);
swatch(0, 20, 48, 20, [128, 134, 142], true); swatch(48, 20, 48, 20, [44, 47, 54], true);
swatch(0, 40, 48, 20, [150, 232, 255], false); swatch(48, 40, 48, 20, [70, 74, 82], false);
const crcT = [...Array(256)].map((_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xedb88320 ^ (n >>> 1) : n >>> 1; return n >>> 0; });
const crc = b => { let c = ~0; for (const v of b) c = crcT[(c ^ v) & 255] ^ (c >>> 8); return ~c >>> 0; };
const chunk = (t, d) => { const b = Buffer.concat([Buffer.from(t), d]), o = Buffer.alloc(b.length + 8); o.writeUInt32BE(d.length, 0); b.copy(o, 4); o.writeUInt32BE(crc(b), b.length + 4); return o; };
const raw = Buffer.alloc((W * 4 + 1) * H); for (let y = 0; y < H; y++) px.copy(raw, y * (W * 4 + 1) + 1, y * W * 4, (y + 1) * W * 4);
const head = Buffer.alloc(13); head.writeUInt32BE(W, 0); head.writeUInt32BE(H, 4); head[8] = 8; head[9] = 6;
fs.writeFileSync('src/main/resources/assets/projecthero/textures/entity/recovery_drone.png', Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
