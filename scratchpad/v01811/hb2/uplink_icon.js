// The Mk XV Uplink's item icon: Veronica, the red and gold satellite with its white core. node scratchpad/v01811/hb2/uplink_icon.js
'use strict';
const fs = require('fs'), P = require('../../lib_png.js');
const PAL = { '.': null, k: '#1a0d10', d: '#5e0f14', r: '#a81c1e', R: '#d8342c', g: '#8a5a14', G: '#d79a2b', Y: '#ffd866', w: '#ffffff', c: '#9fe8ff', C: '#3aa9d8', b: '#174a78', B: '#2470a8', s: '#30343c', S: '#8b93a0' };
const A = [
	'.......kYk......',
	'.......kGk......',
	'........S.......',
	'......kkkkk.....',
	'.....kGYYGgk....',
	'kkkk.kRRRRdk.kkk',
	'kBCksrRwwRrdskBC',
	'kCBkSRwccwRdSkCB',
	'kBCkSRwccwRdSkBC',
	'kbBksrRwwRrdskbB',
	'kkkk.kRRRrdk.kkk',
	'.....kGYGGgk....',
	'......kdrdk.....',
	'......kGkGk.....',
	'.....kYk.kYk....',
	'.....kk...kk....'];
const px = Buffer.alloc(16 * 16 * 4);
A.forEach((row, y) => [...row].forEach((ch, x) => { const h = PAL[ch]; if (!h) return; const i = (y * 16 + x) * 4; px[i] = parseInt(h.slice(1, 3), 16); px[i + 1] = parseInt(h.slice(3, 5), 16); px[i + 2] = parseInt(h.slice(5, 7), 16); px[i + 3] = 255; }));
fs.writeFileSync('src/main/resources/assets/projecthero/textures/item/hulkbuster_2_uplink.png', P.encodePng(16, 16, px));
if (process.argv[2]) { // both Uplinks side by side, enlarged
	const O = P.decodePng(fs.readFileSync('src/main/resources/assets/projecthero/textures/item/hulkbuster_uplink.png')), K = 16, W = 34 * K, H = 18 * K, o = Buffer.alloc(W * H * 4);
	const src = [O.px || O.data || O.rgba, px];
	for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { const i = (y * W + x) * 4, u = Math.floor(x / K) - 1, v = Math.floor(y / K) - 1, n = u >= 16 ? 1 : 0, uu = u - n * 16; o[i] = o[i + 1] = o[i + 2] = 139; o[i + 3] = 255; if (uu >= 0 && uu < 16 && v >= 0 && v < 16) { const j = (v * 16 + uu) * 4; if (src[n][j + 3]) for (let k = 0; k < 3; k++) o[i + k] = src[n][j + k]; } }
	fs.writeFileSync(process.argv[2], P.encodePng(W, H, o));
}
