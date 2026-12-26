// v0.18.11 Vision: suit_diamond.png, the faceted shell of Diamond Density (both arm widths share it: facets need no seams).
// Run from the repo root:   node scratchpad/vision/make_diamond.js
'use strict';
const path = require('path'), PNG = require('../pnglib.js');
const W = 128, d = Buffer.alloc(W * W * 4);
let seed = 7; const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
const C = 14, pts = [];
for (let j = -1; j <= W / C + 1; j++) for (let i = -1; i <= W / C + 1; i++) pts.push([(i + 0.2 + 0.6 * rnd()) * C, (j + 0.2 + 0.6 * rnd()) * C, rnd()]);
const lerp = (a, b, t) => a.map((v, k) => Math.round(v + (b[k] - v) * t));
for (let y = 0; y < W; y++) for (let x = 0; x < W; x++) {
  let a = 1e9, b = 1e9, tone = 0, p0 = null;
  for (const p of pts) { const q = Math.hypot(p[0] - x, p[1] - y); if (q < a) { b = a; a = q; tone = p[2]; p0 = p; } else if (q < b) b = q; }
  const edge = b - a < 0.8, face = x >= 16 && x < 32 && y >= 16 && y < 32 ? 0.4 : 1, // his face stays readable
    lean = ((x - p0[0]) - (y - p0[1])) / C; // each facet is lit from the top right
  const c = edge ? [240, 253, 255] : lerp([96, 170, 205], [214, 244, 255], Math.min(1, Math.max(0, tone * 0.75 + 0.15 + lean * 0.25)));
  const i = (y * W + x) * 4; d[i] = c[0]; d[i + 1] = c[1]; d[i + 2] = c[2]; d[i + 3] = Math.round(face * (edge ? 190 : 85 + 60 * tone));
}
PNG.write(path.join(__dirname, '../../src/main/resources/assets/projecthero/textures/entity/vision/suit_diamond.png'), W, W, d);
