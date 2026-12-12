// crop: node scratchpad/crop_png_v0185.js in.png out.png x y w h   (pixels of the source)
const p = require('./pnglib.js');
const [, , inp, out, xs, ys, ws, hs] = process.argv;
const im = p.read(inp), X = +xs, Y = +ys, W = +ws, H = +hs;
const o = Buffer.alloc(W * H * 4, 255);
for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
	const sx = Math.min(im.W - 1, X + x), sy = Math.min(im.H - 1, Y + y);
	im.px.copy(o, (y * W + x) * 4, (sy * im.W + sx) * 4, (sy * im.W + sx) * 4 + 4);
}
p.write(out, W, H, o);
