// node zoom.js in.png out.png [scale] -- nearest-neighbour upscale with an 8px grid, for looking at skins
const PNG = require('../../pnglib.js');
const [,, inp, out, s = '10'] = process.argv; const S = +s;
const { W, H, px } = PNG.read(inp); const o = Buffer.alloc(W * S * H * S * 4);
for (let y = 0; y < H * S; y++) for (let x = 0; x < W * S; x++) {
  const sx = Math.floor(x / S), sy = Math.floor(y / S), i = (sy * W + sx) * 4, j = (y * W * S + x) * 4;
  const a = px[i + 3] / 255; const chk = ((sx + sy) & 1) ? 200 : 160;
  let c = [0, 1, 2].map(k => Math.round(px[i + k] * a + chk * (1 - a)));
  if (x % (8 * S) === 0 || y % (8 * S) === 0) c = [255, 0, 255];
  o[j] = c[0]; o[j + 1] = c[1]; o[j + 2] = c[2]; o[j + 3] = 255;
}
PNG.write(out, W * S, H * S, o);
