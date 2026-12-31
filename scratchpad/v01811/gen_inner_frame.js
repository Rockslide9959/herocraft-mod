// v0.18.11: the silver inner frame under the Iron Man plates (player-skin layout, 64x64) and its reactor glow (16x16).
// node scratchpad/v01811/gen_inner_frame.js
const fs = require('fs'), zlib = require('zlib');
const out = 'src/main/resources/assets/projecthero/textures/entity/';
function png(file, w, h, px) {
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const p = px[y * w + x] || [0, 0, 0, 0];
    for (let k = 0; k < 4; k++) raw[y * (w * 4 + 1) + 1 + x * 4 + k] = p[k];
  }
  const crcT = Array.from({ length: 256 }, (_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xedb88320 ^ (n >>> 1) : n >>> 1; return n >>> 0; });
  const crc = b => { let c = 0xffffffff; for (const v of b) c = crcT[(c ^ v) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
  const chunk = (t, d) => { const b = Buffer.concat([Buffer.from(t), d]), l = Buffer.alloc(4), c = Buffer.alloc(4); l.writeUInt32BE(d.length); c.writeUInt32BE(crc(b)); return Buffer.concat([l, b, c]); };
  const ih = Buffer.alloc(13); ih.writeUInt32BE(w, 0); ih.writeUInt32BE(h, 4); ih[8] = 8; ih[9] = 6;
  fs.writeFileSync(file, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ih), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
}
const C = { K: [34, 37, 44], D: [62, 67, 77], M: [104, 110, 122], S: [151, 158, 170], L: [196, 202, 212], W: [232, 236, 242], G: [176, 132, 52], B: [84, 200, 232] };
const px = new Array(64 * 64);
const set = (x, y, c) => { px[y * 64 + x] = [...C[c], 255]; };
const block = (x, y, rows) => rows.forEach((r, j) => [...r].forEach((c, i) => set(x + i, y + j, c)));
// torso: ribs round the body with dark gaps between them (no checks: they read as a missing texture at a distance)
block(20, 20, ['MSLKKLSM', 'KKDKKDKK', 'SLLBBLLS', 'KKDBBDKK', 'MSLKKLSM', 'KKKMMKKK', 'MSLMMLSM', 'KKKMMKKK', 'DMSMMSMD', 'KKKGGKKK', 'DMSMMSMD', 'DDDDDDDD']);
// torso back (32,20) 8x12: the spine
block(32, 20, ['MSLWWLSM', 'KKKMMKKK', 'SLLWWLLS', 'KKKMMKKK', 'MSLWWLSM', 'KKKMMKKK', 'MSLWWLSM', 'KKKMMKKK', 'DMSWWSMD', 'KKKGGKKK', 'DMSMMSMD', 'DDDDDDDD']);
for (const x of [16, 28]) block(x, 20, ['MSSM', 'KKKK', 'SLLS', 'KKKK', 'MSSM', 'KKKK', 'MSSM', 'KKKK', 'DMMD', 'KKKK', 'DMMD', 'DDDD']);
block(20, 16, ['MSSDDSSM', 'DMKKKKMD', 'DMKKKKMD', 'MSSDDSSM']); block(28, 16, ['MSSDDSSM', 'DMMMMMMD', 'DMMMMMMD', 'MSSDDSSM']);
// a limb: a piston down each face between clamp rings
const limb = [
  ['LSSL', 'MKKM', 'DSLD', 'SDMS', 'DSLD', 'MGGM', 'LSSL', 'DKKD', 'DSLD', 'DSLD', 'MKKM', 'LSSL'],
  ['SLLS', 'DMMD', 'KSWK', 'KSWK', 'DMMD', 'MGGM', 'SLLS', 'DMMD', 'KSWK', 'KSWK', 'DMMD', 'SLLS']];
for (const u of [40, 0]) { for (let f = 0; f < 4; f++) block(u + f * 4, 20, limb[f % 2 ? 1 : 0]); for (const k of [4, 8]) block(u + k, 16, ['MSSM', 'SKKS', 'SKKS', 'MSSM']); }
// plain brushed steel for cut edges and the suitcase's struts (a corner no body part uses)
block(56, 16, ['LLLLLLLL', 'SSSSSSSS', 'SSSSSSSS', 'MMMMMMMM', 'SSSS', 'SMMS', 'SMMS', 'SSSS']);
png(out + 'iron_man_inner_frame.png', 64, 64, px);
const g = new Array(256);
for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
  const r = Math.hypot(x - 7.5, y - 7.5) / 8, k = r >= 1 ? 0 : r < 0.42 ? 1 : (1 - (r - 0.42) / 0.58) ** 1.6;
  g[y * 16 + x] = [Math.round(k * (r < 0.42 ? 225 : 110)), Math.round(k * 240), Math.round(k * 255), 255];
}
png(out + 'iron_man_inner_frame_glow.png', 16, 16, g);
