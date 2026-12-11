// v0.18.5: contact sheet of the space replay stills (half size, 3 across).
//   node scratchpad/space_replay_sheet_v0185.js <frames dir> <out.png>
const fs = require('fs');
const path = require('path');
const png = require('./pnglib.js');
const dir = process.argv[2], out = process.argv[3];
const files = fs.readdirSync(dir).filter(f => f.endsWith('.png')).sort();
const imgs = files.map(f => png.read(path.join(dir, f)));
const cw = Math.floor(imgs[0].W / 2), ch = Math.floor(imgs[0].H / 2), cols = 3, rows = Math.ceil(imgs.length / cols), pad = 4;
const W = cols * (cw + pad) + pad, H = rows * (ch + pad) + pad;
const px = Buffer.alloc(W * H * 4, 0);
for (let i = 3; i < px.length; i += 4) px[i] = 255;
imgs.forEach((im, n) => {
	const ox = pad + (n % cols) * (cw + pad), oy = pad + Math.floor(n / cols) * (ch + pad);
	for (let y = 0; y < ch; y++) {
		for (let x = 0; x < cw; x++) {
			const s = ((y * 2) * im.W + x * 2) * 4, d = ((oy + y) * W + ox + x) * 4;
			im.px.copy(px, d, s, s + 4);
			px[d + 3] = 255;
		}
	}
});
png.write(out, W, H, px);
console.log('sheet ' + files.length + ' frames -> ' + out);
