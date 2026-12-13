// Front/back flat preview of a 64x64 player skin (base + outer layer), slim or wide arms.
const { Canvas } = require("./png.js");

// [u, v] of the front face of each part, base and overlay, and size [w, h]; back face = u + w + d*... (computed)
function parts(slim) {
	const a = slim ? 3 : 4;
	return [
		// name, base u,v (box origin), overlay u,v, w,h,d, place x,y on a 16x32 figure
		["head", 0, 0, 32, 0, 8, 8, 8, 4, 0],
		["body", 16, 16, 16, 32, 8, 12, 4, 4, 8],
		["rarm", 40, 16, 40, 32, a, 12, 4, 4 - a, 8],
		["larm", 32, 48, 48, 48, a, 12, 4, 12, 8],
		["rleg", 0, 16, 0, 32, 4, 12, 4, 4, 20],
		["lleg", 16, 48, 0, 48, 4, 12, 4, 8, 20],
	];
}

function figure(skin, slim, back) {
	const c = new Canvas(16, 32);
	for (const [name, bu, bv, ou, ov, w, h, d, px, py] of parts(slim)) {
		for (const [u, v] of [[bu, bv], [ou, ov]]) {
			const fx = back ? u + d + w + d : u + d, fy = v + d;
			for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
				const col = skin.get(fx + (back ? w - 1 - x : x), fy + y);
				if (col[3] > 0) c.set(back ? 15 - (px + x) : px + x, py + y, col);
			}
		}
	}
	return c;
}

/** A sheet of skins: each as front + back, scaled. */
function sheet(skins, scale = 8, cols = 8) {
	const fw = 16 * scale, fh = 32 * scale, gap = scale * 2;
	const rows = Math.ceil(skins.length / cols);
	const out = new Canvas(cols * (fw * 2 + gap * 2), rows * (fh + gap));
	out.fill(0, 0, out.w, out.h, [70, 74, 86, 255]);
	skins.forEach(([skin, slim], i) => {
		const x = (i % cols) * (fw * 2 + gap * 2), y = Math.floor(i / cols) * (fh + gap);
		out.blit(figure(skin, slim, false), 0, 0, 16, 32, x, y, scale);
		out.blit(figure(skin, slim, true), 0, 0, 16, 32, x + fw + gap / 2, y, scale);
	});
	return out;
}

module.exports = { figure, sheet };
