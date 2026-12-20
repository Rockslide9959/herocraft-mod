// v0.18.10 Asta wings round 3: reference-vs-mod sheets. Each image is fitted to one row height (aspect kept, nearest sampling), side by side.
//   node scratchpad/asta_ref_compare_v01810.js out.png height crop img1 img2 ...   (crop "x0,y0,x1,y1" fraction box applied to the mod shots, or "-")
const p = require('./pnglib.js');
const [, , out, hS, crop, ...files] = process.argv;
const H = +hS, gap = 6;
const cb = crop === '-' ? null : crop.split(',').map(Number);
const imgs = files.map(f => {
	const im = p.read(f);
	const box = cb && !/asta_refs/.test(f) ? [cb[0] * im.W, cb[1] * im.H, cb[2] * im.W, cb[3] * im.H] : [0, 0, im.W, im.H];
	return { im, box, w: Math.round((box[2] - box[0]) * H / (box[3] - box[1])) };
});
const W = imgs.reduce((a, i) => a + i.w, 0) + gap * (imgs.length - 1);
const o = Buffer.alloc(W * H * 4, 255);
let ox = 0;
for (const { im, box, w } of imgs) {
	const sc = (box[3] - box[1]) / H;
	for (let y = 0; y < H; y++) for (let x = 0; x < w; x++) {
		const sx = Math.min(im.W - 1, Math.floor(box[0] + x * sc)), sy = Math.min(im.H - 1, Math.floor(box[1] + y * sc));
		im.px.copy(o, (y * W + ox + x) * 4, (sy * im.W + sx) * 4, (sy * im.W + sx) * 4 + 4);
	}
	ox += w + gap;
}
p.write(out, W, H, o);
