// node crop_sheet.js out.png cols x,y,w,h scale frames...   : a contact sheet of one region of each frame
const p = require('./pnglib.js');
const [, , out, colsS, box, scaleS, ...files] = process.argv;
const [bx, by, bw, bh] = box.split(',').map(Number), cols = +colsS, sc = +scaleS;
const w = Math.round(bw * sc), h = Math.round(bh * sc), rows = Math.ceil(files.length / cols), W = cols * (w + 4) - 4, H = rows * (h + 4) - 4;
const o = Buffer.alloc(W * H * 4, 255);
files.forEach((f, i) => {
	const im = p.read(f), ox = (i % cols) * (w + 4), oy = Math.floor(i / cols) * (h + 4);
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
		// the box is in 854x480 terms: same height share, centred across, whatever size the window was
		const k = im.H / 480, sx = Math.max(0, Math.min(im.W - 1, Math.floor(im.W / 2 + (bx + x / sc - 427) * k))), sy = Math.min(im.H - 1, Math.floor((by + y / sc) * k));
		im.px.copy(o, ((oy + y) * W + ox + x) * 4, (sy * im.W + sx) * 4, (sy * im.W + sx) * 4 + 4);
	}
});
p.write(out, W, H, o);
