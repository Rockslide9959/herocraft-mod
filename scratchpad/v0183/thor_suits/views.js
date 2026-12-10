// node views.js in.png out.png [scale] [slim] -- flat front | back | right side views of a 64x64 skin (overlay on top), for checking edits
const PNG = require('../../pnglib.js');
const [,, inp, out, s = '8', slimArg] = process.argv; const S = +s; const slim = slimArg === 'slim';
const { W, px } = PNG.read(inp);
const A = slim ? 3 : 4;
// part boxes: [u,v of box origin, w,h,d], overlay origin
const P = {
  head: { b: [0, 0], o: [32, 0], w: 8, h: 8, d: 8 },
  body: { b: [16, 16], o: [16, 32], w: 8, h: 12, d: 4 },
  rarm: { b: [40, 16], o: [40, 32], w: A, h: 12, d: 4 },
  larm: { b: [32, 48], o: [48, 48], w: A, h: 12, d: 4 },
  rleg: { b: [0, 16], o: [0, 32], w: 4, h: 12, d: 4 },
  lleg: { b: [16, 48], o: [0, 48], w: 4, h: 12, d: 4 },
};
// face rect within a box: front (d, d, w, h), back (2d+w, d, w, h), right side (0,d,d,h), left side (d+w,d,d,h)
const face = (p, which) => {
  const { w, h, d } = p;
  return { front: [d, d, w, h], back: [2 * d + w, d, w, h], right: [0, d, d, h], left: [d + w, d, d, h] }[which];
};
const OW = 3 * 20 + 8, OH = 34; const img = Buffer.alloc(OW * OH * 4);
for (let i = 0; i < OW * OH; i++) { img[i * 4] = 70; img[i * 4 + 1] = 90; img[i * 4 + 2] = 110; img[i * 4 + 3] = 255; }
const blit = (p, which, dx, dy, flip) => {
  for (const layer of ['b', 'o']) {
    const [fu, fv, fw, fh] = face(p, which); const [ou, ov] = p[layer];
    for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) {
      const sx = ou + fu + x, sy = ov + fv + y, i = (sy * W + sx) * 4; if (px[i + 3] < 10) continue;
      const tx = dx + (flip ? fw - 1 - x : x), ty = dy + y, j = (ty * OW + tx) * 4; img[j] = px[i]; img[j + 1] = px[i + 1]; img[j + 2] = px[i + 2];
    }
  }
};
// front view at x=2: viewer sees right arm on the left
let X = 2; const Y = 1;
blit(P.head, 'front', X + A, Y); blit(P.body, 'front', X + A, Y + 8); blit(P.rarm, 'front', X, Y + 8); blit(P.larm, 'front', X + A + 8, Y + 8);
blit(P.rleg, 'front', X + A, Y + 20); blit(P.lleg, 'front', X + A + 4, Y + 20);
// back view: left arm on the left
X = 24; blit(P.head, 'back', X + A, Y); blit(P.body, 'back', X + A, Y + 8); blit(P.larm, 'back', X, Y + 8); blit(P.rarm, 'back', X + A + 8, Y + 8);
blit(P.lleg, 'back', X + A, Y + 20); blit(P.rleg, 'back', X + A + 4, Y + 20);
// right side view
X = 48; blit(P.head, 'right', X, Y); blit(P.body, 'right', X + 2, Y + 8); blit(P.rarm, 'right', X + 2, Y + 8); blit(P.rleg, 'right', X + 2, Y + 20);
// left side view
X = 58; blit(P.head, 'left', X, Y); blit(P.larm, 'left', X + 2, Y + 8); blit(P.lleg, 'left', X + 2, Y + 20);
const o = Buffer.alloc(OW * S * OH * S * 4);
for (let y = 0; y < OH * S; y++) for (let x = 0; x < OW * S; x++) { const i = (Math.floor(y / S) * OW + Math.floor(x / S)) * 4, j = (y * OW * S + x) * 4; img.copy(o, j, i, i + 4); }
PNG.write(out, OW * S, OH * S, o);
