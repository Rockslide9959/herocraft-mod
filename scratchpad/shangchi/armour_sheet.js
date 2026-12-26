// Lays stills side by side: node scratchpad/shangchi/armour_sheet.js <out.png> <columns> <crop x y w h> <in.png...>
const PNG = require('../pnglib.js'), [, , out, cols, cx, cy, cw, ch, ...ins] = process.argv, C = +cols, X = +cx, Y = +cy, W = +cw, H = +ch;
const rows = Math.ceil(ins.length / C), o = Buffer.alloc(C * W * rows * H * 4, 255);
ins.forEach((f, i) => { const p = PNG.read(f), dx = (i % C) * W, dy = Math.floor(i / C) * H; for (let y = 0; y < H && Y + y < p.H; y++) p.px.copy(o, ((dy + y) * C * W + dx) * 4, ((Y + y) * p.W + X) * 4, ((Y + y) * p.W + Math.min(p.W, X + W)) * 4); });
PNG.write(out, C * W, rows * H, o);
