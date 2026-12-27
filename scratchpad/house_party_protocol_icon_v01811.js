// v0.18.11: the House Party Protocol item icon (16x16): a dark wrist disc with a gold rim, a glowing reactor in the middle and a ring of small
// lights round it, one for every suit that comes.   node scratchpad/house_party_protocol_icon_v01811.js
const PNG = require('./pnglib.js');
const path = require('path');
const W = 16, H = 16, px = Buffer.alloc(W * H * 4);
function set(x, y, c) { const i = (y * W + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = 255; }
for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
	const dx = x - 7.5, dy = y - 7.5, d = Math.hypot(dx, dy), lit = -dx - dy;
	if (d <= 7.2) {
		set(x, y, d > 6.4 ? [40, 26, 18] : d > 5.3 ? (lit > 3 ? [246, 214, 120] : lit > -3 ? [214, 162, 58] : [150, 104, 34])
			: d > 2.6 ? (lit > 2 ? [78, 86, 100] : [50, 56, 68]) : d > 1.6 ? [24, 118, 170] : d > 0.8 ? [64, 200, 255] : [214, 250, 255]);
	}
}
for (let i = 0; i < 8; i++) {
	const a = i * Math.PI / 4 + Math.PI / 8;
	set(Math.round(7.5 + Math.cos(a) * 4.0), Math.round(7.5 + Math.sin(a) * 4.0), i % 2 ? [255, 92, 72] : [255, 214, 110]);
}
PNG.write(path.join(__dirname, '../src/main/resources/assets/projecthero/textures/item/house_party_protocol.png'), W, H, px);
console.log('ok');
