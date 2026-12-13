// A sheet of differently sized PNGs, each fitted (aspect kept, white margins) into equal cells.
//   node scratchpad/fit_sheet.js out.png cols cellW cellH img1 img2 ...
const p = require('./pnglib.js');
const [, , out, colsS, cwS, chS, ...files] = process.argv;
const cols = +colsS, cw = +cwS, ch = +chS;
const rows = Math.ceil(files.length / cols), W = cols * cw + (cols - 1) * 6, H = rows * ch + (rows - 1) * 6;
const o = Buffer.alloc(W * H * 4, 255);
files.forEach((f, i) => {
	const im = p.read(f);
	const sc = Math.min(cw / im.W, ch / im.H), w = Math.round(im.W * sc), h = Math.round(im.H * sc);
	const ox = (i % cols) * (cw + 6) + Math.floor((cw - w) / 2), oy = Math.floor(i / cols) * (ch + 6) + Math.floor((ch - h) / 2);
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
		const sx = Math.min(im.W - 1, Math.floor(x / sc)), sy = Math.min(im.H - 1, Math.floor(y / sc));
		im.px.copy(o, ((oy + y) * W + ox + x) * 4, (sy * im.W + sx) * 4, (sy * im.W + sx) * 4 + 4);
	}
});
p.write(out, W, H, o);
