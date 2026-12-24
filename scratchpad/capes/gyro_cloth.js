// node scratchpad/capes/gyro_cloth.js : lays Gyro's cape art out for the cloth (outside left, lining right, 10 x 18 px each, the gap between the tails cut out)
const fs = require('fs'), P = require('../lib_png.js'), D = 'src/main/resources/assets/projecthero/textures/entity/spin/';
const a = P.decodePng(fs.readFileSync(D + 'gyro_cape.png')), W = 20, H = 18, out = Buffer.alloc(W * H * 4);
// the old boxes: texture corner, size, and where they hung (cape space, x -5..5)
for (const [u, v, w, h, x0, y0] of [[0, 0, 10, 9, -5, 0], [0, 10, 4, 4, -5, 9], [12, 10, 3, 3, -5, 13], [22, 10, 2, 2, -5, 16], [0, 15, 4, 4, 1, 9], [12, 15, 3, 3, 2, 13], [22, 15, 2, 2, 3, 16]])
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
		const col = 4 - (x0 + x), put = (sx, dx) => { const s = ((v + 1 + y) * a.w + sx) * 4; a.px.copy(out, ((y0 + y) * W + dx) * 4, s, s + 4); };
		put(u + 1 + x, col);
		put(u + 2 + w + (w - 1 - x), 10 + col);
	}
fs.writeFileSync(D + 'gyro_cape_cloth.png', P.encodePng(W, H, out));
