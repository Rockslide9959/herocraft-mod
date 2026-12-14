// node scratchpad/doctor_doom/skin_views.js <skin.png> <out.png> [slim]: front + back flat views (base + overlay), x8
'use strict';
const P = require('../pnglib.js');
const s = P.read(process.argv[2]); const slim = process.argv[4] === 'slim';
const aw = slim ? 3 : 4;
const get = (x, y) => { const i = (y * s.W + x) * 4; return [s.px[i], s.px[i + 1], s.px[i + 2], s.px[i + 3]]; };
const OW = 40, OH = 34, Z = 8; const out = Buffer.alloc(OW * Z * OH * Z * 4);
for (let i = 0; i < out.length; i += 4) { out[i] = 90; out[i + 1] = 110; out[i + 2] = 140; out[i + 3] = 255; }
function blit(sx, sy, w, h, dx, dy, flip) { for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const c = get(sx + (flip ? w - 1 - x : x), sy + y); if (c[3] < 10) continue; for (let yy = 0; yy < Z; yy++) for (let xx = 0; xx < Z; xx++) { const j = (((dy + y) * Z + yy) * OW * Z + (dx + x) * Z + xx) * 4; out[j] = c[0]; out[j + 1] = c[1]; out[j + 2] = c[2]; } } }
function view(ox, back) {
  // head
  const hb = back ? [24, 8] : [8, 8], ho = back ? [56, 8] : [40, 8];
  blit(...hb, 8, 8, ox + 4, 1); blit(...ho, 8, 8, ox + 4, 1);
  const bb = back ? [32, 20] : [20, 20], bo = back ? [32, 36] : [20, 36];
  blit(...bb, 8, 12, ox + 4, 9); blit(...bo, 8, 12, ox + 4, 9);
  // right arm (viewer's left on front)
  const ra = back ? [52 + (slim ? -1 : 0), 20] : [44, 20], rao = back ? [52 + (slim ? -1 : 0), 36] : [44, 36];
  const la = back ? [44 + (slim ? -1 : 0), 52] : [36, 52], lao = back ? [60 + (slim ? -1 : 0), 52] : [52, 52];
  const rx = back ? ox + 12 : ox + 4 - aw, lx = back ? ox + 4 - aw : ox + 12;
  blit(...ra, aw, 12, rx, 9); blit(...rao, aw, 12, rx, 9);
  blit(...la, aw, 12, lx, 9); blit(...lao, aw, 12, lx, 9);
  const rl = back ? [12, 20] : [4, 20], rlo = back ? [12, 36] : [4, 36];
  const ll = back ? [28, 52] : [20, 52], llo = back ? [12, 52] : [4, 52];
  blit(...rl, 4, 12, back ? ox + 8 : ox + 4, 21); blit(...rlo, 4, 12, back ? ox + 8 : ox + 4, 21);
  blit(...ll, 4, 12, back ? ox + 4 : ox + 8, 21); blit(...llo, 4, 12, back ? ox + 4 : ox + 8, 21);
}
view(2, false); view(22, true);
P.write(process.argv[3], OW * Z, OH * Z, out);
