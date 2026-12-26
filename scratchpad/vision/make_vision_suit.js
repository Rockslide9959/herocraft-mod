// v0.18.11 Vision: builds the suit layer from the skin the user supplied (docs/reference/vision/vision_classic_user.png, slim arms;
// source in SOURCE.txt; the file itself is never modified), and the cape and collar cloth, which are our own design.
// Run from the repo root:   node scratchpad/vision/make_vision_suit.js
//
//  1. The painted cape goes from BOTH layers. Its golds run parallel to the suit's greens (dark to light), so on the head, arms and
//     shoulders each cape gold becomes the green of the same step and the shading stays. The back is painted in from the front.
//  2. The painted collar goes from the hat layer; the face, eyes and brow stone on it stay.
//  3. Wide arms: each 3-wide arm face gets its middle column twice.
'use strict';
const fs = require('fs'), path = require('path'), PNG = require('../pnglib.js');
const ROOT = path.join(__dirname, '..', '..');
const OUT = path.join(ROOT, 'src/main/resources/assets/projecthero/textures/entity/vision');
const src = PNG.read(path.join(ROOT, 'docs/reference/vision/vision_classic_user.png'));
const hx = h => [0, 2, 4].map(i => parseInt(h.slice(i, i + 2), 16)).concat(255);
class Img {
  constructor(w, h, d) { this.w = w; this.h = h; this.d = d ? Buffer.from(d) : Buffer.alloc(w * h * 4); }
  get(x, y) { const i = (y * this.w + x) * 4; return [...this.d.subarray(i, i + 4)]; }
  set(x, y, c) { const i = (y * this.w + x) * 4; for (let k = 0; k < 4; k++) this.d[i + k] = c[k] === undefined ? 255 : c[k]; }
  key(x, y) { const c = this.get(x, y); return c[3] ? c.slice(0, 3).map(v => v.toString(16).padStart(2, '0')).join('') : ''; }
  save(n) { PNG.write(path.join(OUT, n), this.w, this.h, this.d); }
}
const GREEN = { A: '106801', B: '148201', C: '189b01', G: '1cb401', I: '20cd01', K: '24e601' };
const GOLD = { Y: 'b48e01', Z: 'cda201', a: 'e6b601', l: 'ffca02', b: 'b48201', c: 'cd9301', i: '9b8301', j: 'b49801' };
const P = { ...GREEN, ...GOLD };
/** Cape gold -> the green of the same step. */
const STEP = { '9a840a': 'A', 'b2980c': 'B', 'b2980b': 'B', 'caac0e': 'C', 'caac0c': 'C', 'cbac0c': 'C', 'e2c010': 'G', 'e2c00d': 'G', 'e3c00d': 'G', 'e4c10d': 'G',
  'f0cd1c': 'I', 'f3cf16': 'I', 'f3cf17': 'I', 'f4d42e': 'I', 'f4d42f': 'I', '826f08': 'A' };
const s = new Img(64, 64, src.px);
const cape = (x, y) => STEP[s.key(x, y)] !== undefined;
const each = (x0, y0, w, h, f) => { for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) f(x, y, x - x0, y - y0); };
const clearCape = (...r) => each(...r, (x, y) => { if (cape(x, y)) s.set(x, y, [0, 0, 0, 0]); });
const step = (...r) => each(...r, (x, y) => { if (cape(x, y)) s.set(x, y, hx(P[STEP[s.key(x, y)]])); });
const paint = (x0, y0, rows) => rows.forEach((r, y) => [...r].forEach((c, x) => s.set(x0 + x, y0 + y, hx(P[c]))));

// outer layer: nothing of the cape stays (hat, jacket, both trousers); the sleeves' shoulder caps become green
clearCape(32, 0, 32, 16); clearCape(16, 32, 24, 16); clearCape(0, 32, 16, 16); clearCape(0, 48, 16, 16);
step(40, 32, 16, 16); step(48, 48, 16, 16);
// the face, eyes and stone left on the hat layer go onto the head itself: floating half a pixel off it they showed as loose lines
// from the side
each(32, 0, 32, 16, (x, y) => { const c = s.get(x, y); if (c[3]) { s.set(x - 32, y, c); s.set(x, y, [0, 0, 0, 0]); } });
// base head and arms
step(0, 0, 32, 16); step(40, 16, 16, 16); step(32, 48, 16, 16);
// base body: the suit's own small collar at the front of the shoulders, green behind it; the belt underneath; the back
paint(20, 16, ['BCGIIGCB', 'BCGIIGCB', 'bcGIIGcb', 'bcGIIGcb']);
paint(28, 16, ['YZaaaaZY', 'YZaaaaZY']);
paint(32, 20, ['BCGIIGCB', 'BGIIIIGB', 'BGIIIIGB', 'BGIIIIGB', 'BCGIIGCB', 'ABBCCBBA', 'BCGGGGCB', 'CGIKKIGC', 'BCGGGGCB', 'jGIKKIGj', 'ijllllji', 'YZZaaZZY']);
/** The nearest texel of the face that isn't cape: along the row, else the closest row. */
const nearest = (x0, y0, w, h) => {
  const was = new Img(64, 64, s.d), isCape = (x, y) => STEP[was.key(x, y)] !== undefined;
  each(x0, y0, w, h, (x, y) => {
    if (!isCape(x, y)) return;
    let best = null, bd = 1e9;
    each(x0, y0, w, h, (u, v) => { const d = Math.abs(u - x) + Math.abs(v - y) * 10; if (!isCape(u, v) && was.key(u, v) && d < bd) { bd = d; best = was.get(u, v); } });
    s.set(x, y, best);
  });
};
nearest(16, 20, 4, 12); nearest(28, 20, 4, 12);
for (const [u, v] of [[0, 16], [16, 48]]) {
  each(u + 12, v + 4, 4, 12, (x, y, i) => { if (cape(x, y)) s.set(x, y, s.get(u + 4 + 3 - i, y)); }); // the back of the leg: its front, mirrored
  nearest(u, v + 4, 4, 12); nearest(u + 8, v + 4, 4, 12); nearest(u + 4, v, 4, 4);
}
const left = [];
each(0, 0, 64, 64, (x, y) => { if (cape(x, y)) left.push(x + ',' + y); });
if (left.length) throw new Error('cape left at ' + left.join(' '));
for (const [u, v, w, h, d] of [[0, 0, 8, 8, 8], [16, 16, 8, 12, 4], [40, 16, 3, 12, 4], [32, 48, 3, 12, 4], [0, 16, 4, 12, 4], [16, 48, 4, 12, 4]]) {
  const solid = (x, y) => { if (s.get(x, y)[3] !== 255) throw new Error('hole at ' + x + ',' + y); };
  each(u + d, v, 2 * w, d, solid); each(u, v + d, 2 * (w + d), h, solid);
}

const wide = new Img(64, 64, s.d);
for (const [u, v] of [[40, 16], [40, 32], [32, 48], [48, 48]]) {
  each(u, v, 16, 16, (x, y) => wide.set(x, y, [0, 0, 0, 0]));
  const M = [0, 1, 1, 2];
  each(0, 0, 4, 4, (x, y) => { wide.set(u + 4 + x, v + y, s.get(u + 4 + M[x], v + y)); wide.set(u + 8 + x, v + y, s.get(u + 7 + M[x], v + y)); });
  each(0, 4, 4, 12, (x, y) => {
    wide.set(u + x, v + y, s.get(u + x, v + y)); wide.set(u + 4 + x, v + y, s.get(u + 4 + M[x], v + y));
    wide.set(u + 8 + x, v + y, s.get(u + 7 + x, v + y)); wide.set(u + 12 + x, v + y, s.get(u + 11 + M[x], v + y));
  });
}
const glow = new Img(64, 64);
let lit = 0;
each(8, 8, 8, 8, (x, y) => { // the stone and the eyes: every gold on the face
  const [r, g, b] = s.get(x, y);
  if (r > 200 && g > 140 && b < 90) { glow.set(x, y, y < 11 ? [255, 236, 120] : [r, g, b]); lit++; }
});
if (lit !== 6) throw new Error('stone and eyes: ' + lit + ' texels');

// ---- our own cape and collar, yellow all over (user, 2026-12-26): the skin's golds in soft pleats, the lining a shade darker
const lerp = (a, b, t) => a.map((v, k) => Math.round(v + (b[k] - v) * t));
const DEEP = [0xca, 0xac, 0x0e], LIGHT = [0xf4, 0xd4, 0x2e], LINING = [0xb2, 0x98, 0x0c], LINING2 = [0xd8, 0xb8, 0x10];
const cloth = new Img(64, 48);
each(0, 0, 64, 48, (x, y) => {
  const lx = x % 32, pleat = 0.5 + 0.5 * Math.cos(lx * Math.PI * 2 / 6.2);
  cloth.set(x, y, x >= 32 ? lerp(LINING, LINING2, 0.2 + 0.6 * pleat) : lerp(DEEP, LIGHT, 0.15 + 0.6 * pleat + 0.25 * y / 47));
});
const collar = new Img(64, 32);
each(0, 0, 64, 32, (x, y) => {
  const rib = 0.5 + 0.5 * Math.cos(x * Math.PI * 2 / 8), out = y < 12, inn = y < 24;
  collar.set(x, y, out ? lerp(DEEP, LIGHT, 0.75 - y * 0.03 + 0.2 * rib) : inn ? lerp(LINING, LINING2, 0.3 + 0.6 * rib) : y < 28 ? LIGHT : lerp(DEEP, LIGHT, 0.5));
});
s.save('suit_slim.png'); wide.save('suit.png'); glow.save('suit_glow.png'); glow.save('suit_glow_slim.png'); cloth.save('cape.png'); collar.save('collar.png');

// ---- preview: both suits seen flat from the front, right, back and left, outer layer over base
const SC = 10, W = 8 * 24, H = 40, prev = Buffer.alloc(W * SC * H * SC * 4, 90);
const put = (X, Y, c) => { if (!c[3]) return; for (let b = 0; b < SC; b++) for (let a = 0; a < SC; a++) { const i = ((Y * SC + b) * W * SC + X * SC + a) * 4; prev[i] = c[0]; prev[i + 1] = c[1]; prev[i + 2] = c[2]; prev[i + 3] = 255; } };
const face = (im, u, v, w, h, X, Y) => each(0, 0, w, h, (x, y) => put(X + x, Y + y, im.get(u + x, v + y)));
[wide, s].forEach((im, k) => {
  const aw = k ? 3 : 4;
  for (let f = 0; f < 4; f++) {
    const X = k * 96 + f * 24 + 4, back = f === 2;
    for (const o of [0, 1]) {
      const hu = o ? 32 : 0, jv = o ? 32 : 16, lv = o ? 32 : 16, ll = o ? [0, 48] : [16, 48], la = o ? [48, 48] : [32, 48];
      if (f % 2 === 0) {
        face(im, hu + (back ? 24 : 8), 8, 8, 8, X + 4, 4); face(im, back ? 32 : 20, jv + 4, 8, 12, X + 4, 12);
        const legs = [[0, lv], ll], arms = [[40, jv], la]; if (back) { legs.reverse(); arms.reverse(); }
        legs.forEach(([u, v], i) => face(im, u + (back ? 12 : 4), v + 4, 4, 12, X + 4 + i * 4, 24));
        arms.forEach(([u, v], i) => face(im, u + (back ? 8 + aw : 4), v + 4, aw, 12, i ? X + 12 : X + 4 - aw, 12));
      } else {
        const L = f === 3;
        face(im, hu + (L ? 16 : 0), 8, 8, 8, X + 4, 4);
        const [au, av] = L ? la : [40, jv], [gu, gv] = L ? ll : [0, lv];
        face(im, au + (L ? 4 + aw : 0), av + 4, 4, 12, X + 6, 12); face(im, gu + (L ? 8 : 0), gv + 4, 4, 12, X + 6, 24);
        face(im, L ? 28 : 16, jv + 4, 4, 12, X + 12, 12);
      }
    }
  }
});
PNG.write(path.join(__dirname, 'preview_suit_x8.png'), W * SC, H * SC, prev);
console.log('ok');
