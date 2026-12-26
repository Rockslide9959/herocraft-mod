// Slim-arm (3 px) version of a 64x64 wide-arm skin: every arm face loses its third column. Used by the concepts and the shipped textures.
'use strict';
exports.slim = function (s) {
	const out = Buffer.from(s.px), W = 64;
	const cp = (sx, sy, dx, dy) => { for (let k = 0; k < 4; k++) out[(dy * W + dx) * 4 + k] = s.px[(sy * W + sx) * 4 + k]; };
	const clear = (x0, y0, w, h) => { for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) out[(y * W + x) * 4 + 3] = 0; };
	const keep = [0, 1, 3];
	for (const [u, v] of [[40, 16], [40, 32], [32, 48], [48, 48]]) {
		clear(u, v, 16, 16);
		for (let y = 0; y < 4; y++) for (let x = 0; x < 3; x++) { cp(u + 4 + keep[x], v + y, u + 4 + x, v + y); cp(u + 8 + keep[x], v + y, u + 7 + x, v + y); }
		for (let y = 4; y < 16; y++) {
			for (let x = 0; x < 4; x++) { cp(u + x, v + y, u + x, v + y); cp(u + 8 + x, v + y, u + 7 + x, v + y); }
			for (let x = 0; x < 3; x++) { cp(u + 4 + keep[x], v + y, u + 4 + x, v + y); cp(u + 12 + keep[x], v + y, u + 11 + x, v + y); }
		}
	}
	return { W: 64, H: 64, px: out };
};
