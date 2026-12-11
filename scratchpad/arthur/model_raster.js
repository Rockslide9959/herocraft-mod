// A small textured, z-buffered rasteriser for Minecraft JSON item models (element rotations, face uvs, display transforms).
// Used by gen_excalibur.js for the 32x32 icon, and as `node model_raster.js <model id> <out.png>` for a preview sheet
// (flat, turned, third-person right hand, first person). pnglib images are {W, H, px}.
const fs = require('fs');
const path = require('path');
const png = require('../pnglib.js');
const A = path.join(__dirname, '../../src/main/resources/assets/projecthero/');

const I = () => [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1];
const mul = (a, b) => { const o = new Array(16).fill(0); for (let r = 0; r < 4; r++) for (let c = 0; c < 4; c++) for (let k = 0; k < 4; k++) o[r * 4 + c] += a[r * 4 + k] * b[k * 4 + c]; return o; };
const T = (x, y, z) => [1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z, 0, 0, 0, 1];
const Sc = (x, y, z) => [x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0, 0, 0, 0, 1];
const Rx = (d) => { const a = d * Math.PI / 180, c = Math.cos(a), s = Math.sin(a); return [1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0, 0, 0, 0, 1]; };
const Ry = (d) => { const a = d * Math.PI / 180, c = Math.cos(a), s = Math.sin(a); return [c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0, 0, 0, 0, 1]; };
const Rz = (d) => { const a = d * Math.PI / 180, c = Math.cos(a), s = Math.sin(a); return [c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]; };
const chain = (...ms) => ms.reduce((a, b) => mul(a, b), I());
const ap = (m, p) => [0, 1, 2].map(r => m[r * 4] * p[0] + m[r * 4 + 1] * p[1] + m[r * 4 + 2] * p[2] + m[r * 4 + 3]);
const display = (d, left) => {
	if (!d) return I();
	const t = d.translation || [0, 0, 0], r = d.rotation || [0, 0, 0], s = d.scale || [1, 1, 1];
	const f = left ? -1 : 1;
	return chain(T(f * t[0] / 16, t[1] / 16, t[2] / 16), Rx(r[0]), Ry(f * r[1]), Rz(f * r[2]), Sc(...s));
};
function faceCorner(dir, f, t, s, v) {
	const [x0, y0, z0] = f, [x1, y1, z1] = t;
	const y = y1 - v * (y1 - y0);
	switch (dir) {
		case 'north': return [x1 - s * (x1 - x0), y, z0];
		case 'south': return [x0 + s * (x1 - x0), y, z1];
		case 'east': return [x1, y, z1 - s * (z1 - z0)];
		case 'west': return [x0, y, z0 + s * (z1 - z0)];
		case 'up': return [x0 + s * (x1 - x0), y1, z0 + v * (z1 - z0)];
		case 'down': return [x0 + s * (x1 - x0), y0, z1 - v * (z1 - z0)];
	}
}
const NORM = { north: [0, 0, -1], south: [0, 0, 1], east: [1, 0, 0], west: [-1, 0, 0], up: [0, 1, 0], down: [0, -1, 0] };

class Canvas {
	constructor(w, h, bg) {
		this.w = w; this.h = h; this.d = Buffer.alloc(w * h * 4); this.z = new Float32Array(w * h).fill(-1e9);
		for (let i = 0; i < w * h; i++) { this.d[i * 4] = bg[0]; this.d[i * 4 + 1] = bg[1]; this.d[i * 4 + 2] = bg[2]; this.d[i * 4 + 3] = bg[3] === undefined ? 255 : bg[3]; }
	}
}
function drawQuad(cv, P, UV, sampler, shade) {
	for (const [a, b, c] of [[0, 1, 2], [0, 2, 3]]) {
		const p0 = P[a], p1 = P[b], p2 = P[c];
		const minx = Math.max(0, Math.floor(Math.min(p0[0], p1[0], p2[0]))), maxx = Math.min(cv.w - 1, Math.ceil(Math.max(p0[0], p1[0], p2[0])));
		const miny = Math.max(0, Math.floor(Math.min(p0[1], p1[1], p2[1]))), maxy = Math.min(cv.h - 1, Math.ceil(Math.max(p0[1], p1[1], p2[1])));
		const den = (p1[1] - p2[1]) * (p0[0] - p2[0]) + (p2[0] - p1[0]) * (p0[1] - p2[1]);
		if (Math.abs(den) < 1e-9) continue;
		for (let y = miny; y <= maxy; y++) for (let x = minx; x <= maxx; x++) {
			const px = x + 0.5, py = y + 0.5;
			const w0 = ((p1[1] - p2[1]) * (px - p2[0]) + (p2[0] - p1[0]) * (py - p2[1])) / den;
			const w1 = ((p2[1] - p0[1]) * (px - p2[0]) + (p0[0] - p2[0]) * (py - p2[1])) / den;
			const w2 = 1 - w0 - w1;
			if (w0 < -1e-6 || w1 < -1e-6 || w2 < -1e-6) continue;
			const z = w0 * p0[2] + w1 * p1[2] + w2 * p2[2];
			const i = y * cv.w + x;
			if (z <= cv.z[i]) continue;
			const u = w0 * UV[a][0] + w1 * UV[b][0] + w2 * UV[c][0], v = w0 * UV[a][1] + w1 * UV[b][1] + w2 * UV[c][1];
			const col = sampler(u, v); if (!col) continue;
			cv.z[i] = z;
			cv.d[i * 4] = Math.min(255, col[0] * shade); cv.d[i * 4 + 1] = Math.min(255, col[1] * shade); cv.d[i * 4 + 2] = Math.min(255, col[2] * shade); cv.d[i * 4 + 3] = 255;
		}
	}
}
// textures: name (without #) -> {W, H, px}
function drawModel(cv, els, textures, M, proj, opts = {}) {
	for (const el of els) {
		let Rm = I();
		if (el.rotation) {
			const o = el.rotation.origin, ang = el.rotation.angle;
			Rm = chain(T(...o), el.rotation.axis === 'x' ? Rx(ang) : el.rotation.axis === 'y' ? Ry(ang) : Rz(ang), T(-o[0], -o[1], -o[2]));
		}
		const MR = mul(M, Rm);
		for (const [dir, face] of Object.entries(el.faces)) {
			const img = textures[face.texture.slice(1)];
			const [u0, v0, u1, v1] = face.uv.map((q, k) => q * (k % 2 === 0 ? img.W : img.H) / 16);
			const corners = [[0, 0], [1, 0], [1, 1], [0, 1]];
			const V = corners.map(([s, t]) => ap(MR, faceCorner(dir, el.from, el.to, s, t)));
			const o0 = ap(MR, [0, 0, 0]);
			const n = ap(MR, NORM[dir]).map((q, k) => q - o0[k]);
			const len = Math.hypot(...n) || 1;
			const c = V[0];
			const toEye = proj.persp ? [-c[0], -c[1], -c[2]] : [0, 0, 1];
			if (n[0] * toEye[0] + n[1] * toEye[1] + n[2] * toEye[2] <= 1e-6) continue;
			const light = opts.flat ? 1 : 0.55 + 0.45 * Math.max(0, (n[2] * 0.6 + n[1] * 0.7 - n[0] * 0.2) / len);
			const UV = corners.map(([s, t]) => [u0 + s * (u1 - u0), v0 + t * (v1 - v0)]);
			drawQuad(cv, V.map(proj), UV, (u, v) => {
				const x = Math.min(img.W - 1, Math.max(0, Math.floor(u))), y = Math.min(img.H - 1, Math.max(0, Math.floor(v)));
				const i = (y * img.W + x) * 4; if (img.px[i + 3] < 8) return null;
				return [img.px[i], img.px[i + 1], img.px[i + 2]];
			}, light);
		}
	}
}
function drawBox(cv, from, to, M, proj, col) {
	for (const dir of Object.keys(NORM)) {
		const corners = [[0, 0], [1, 0], [1, 1], [0, 1]];
		const V = corners.map(([s, t]) => ap(M, faceCorner(dir, from, to, s, t)));
		const o0 = ap(M, [0, 0, 0]);
		const n = ap(M, NORM[dir]).map((q, k) => q - o0[k]);
		const c = V[0]; const toEye = proj.persp ? [-c[0], -c[1], -c[2]] : [0, 0, 1];
		if (n[0] * toEye[0] + n[1] * toEye[1] + n[2] * toEye[2] <= 1e-6) continue;
		const len = Math.hypot(...n);
		drawQuad(cv, V.map(proj), corners, () => col, 0.55 + 0.45 * Math.max(0, (n[2] * 0.6 + n[1] * 0.7 - n[0] * 0.2) / len));
	}
}
const ortho = (cx, cy, px) => (p) => [cx + p[0] * px, cy - p[1] * px, p[2]];
const persp = (w, h, fovDeg) => { const f = (h / 2) / Math.tan(fovDeg / 2 * Math.PI / 180); const p = (q) => [w / 2 + f * q[0] / -q[2], h / 2 - f * q[1] / -q[2], 1 / q[2]]; p.persp = true; return p; };

/** The model seen flat on (south face), turned -45 degrees onto the diagonal, fitted into size x size; ss x supersampled. */
function renderIcon(els, textures, size, ss) {
	const S = size * ss;
	const cv = new Canvas(S, S, [0, 0, 0, 0]);
	// fit: the sword's ends along the diagonal sit 1 px in from the corners
	let lo = 1e9, hi = -1e9;
	for (const e of els) { lo = Math.min(lo, e.from[1]); hi = Math.max(hi, e.to[1]); }
	const len = hi - lo, mid = (hi + lo) / 2;
	const k = (S - 2 * ss) * Math.SQRT2 / len * 0.97;
	const M = chain(Rz(-45), T(-8, -mid, -8));
	drawModel(cv, els, textures, M, ortho(S / 2, S / 2, k), { flat: true });
	const out = Buffer.alloc(size * size * 4);
	for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
		let r = 0, g = 0, b = 0, n = 0;
		for (let sy = 0; sy < ss; sy++) for (let sx = 0; sx < ss; sx++) {
			const i = ((y * ss + sy) * S + x * ss + sx) * 4;
			if (cv.d[i + 3] === 0) continue;
			r += cv.d[i]; g += cv.d[i + 1]; b += cv.d[i + 2]; n++;
		}
		if (n < ss * ss * 0.34) continue;
		const o = (y * size + x) * 4;
		out[o] = r / n; out[o + 1] = g / n; out[o + 2] = b / n; out[o + 3] = 255;
	}
	// a dark outline round the shape, like the vanilla swords
	const filled = (x, y) => x >= 0 && y >= 0 && x < size && y < size && out[(y * size + x) * 4 + 3] === 255;
	const edge = [];
	for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
		if (filled(x, y)) continue;
		if (filled(x + 1, y) || filled(x - 1, y) || filled(x, y + 1) || filled(x, y - 1)) edge.push([x, y]);
	}
	for (const [x, y] of edge) { const o = (y * size + x) * 4; out[o] = 38; out[o + 1] = 32; out[o + 2] = 44; out[o + 3] = 255; }
	return out;
}

function previewSheet(modelId, outPath) {
	const model = JSON.parse(fs.readFileSync(A + `models/item/${modelId}.json`, 'utf8'));
	let base = model;
	while (!base.elements && base.parent) base = JSON.parse(fs.readFileSync(A + `models/item/${base.parent.split('/').pop()}.json`, 'utf8'));
	const texNames = Object.assign({}, base.textures, model.textures);
	const textures = {};
	for (const [k, ref] of Object.entries(texNames)) textures[k] = png.read(A + `textures/${ref.split(':')[1]}.png`);
	const els = base.elements, disp = base.display;
	const SZ = 320, views = [];
	const bgSky = [96, 120, 150];
	for (const [yaw, pitch] of [[0, 0], [35, 15], [90, 0], [-60, -15]]) {
		const cv = new Canvas(SZ, SZ, [139, 139, 139]);
		const M = chain(Rx(pitch), Ry(yaw), Rz(-45), T(-0.5, -0.5, -0.5), Sc(1 / 16, 1 / 16, 1 / 16), T(0, -11, 0));
		drawModel(cv, els, textures, M, ortho(SZ / 2, SZ / 2, SZ * 0.42));
		views.push(cv);
	}
	function thirdPerson(camYaw) {
		const cv = new Canvas(SZ, SZ, bgSky);
		const world = chain(T(0, 1.5, 0), Ry(180), Sc(-1 / 16, -1 / 16, 1 / 16));
		const view = chain(Rx(10), Ry(camYaw), T(0, -1.0, 0));
		const VW = mul(view, world);
		const proj = ortho(SZ / 2, SZ * 0.5, SZ / 3.2);
		const armX = -18;
		const arm = chain(T(-5, 2, 0), Rx(armX));
		drawBox(cv, [-4, 0, -2], [4, 12, 2], VW, proj, [150, 155, 170]);
		drawBox(cv, [-4, -8, -4], [4, 0, 4], VW, proj, [220, 190, 120]);
		drawBox(cv, [-3, -2, -2], [1, 10, 2], mul(VW, arm), proj, [170, 175, 190]);
		drawBox(cv, [-1, -2, -2], [3, 10, 2], mul(VW, T(5, 2, 0)), proj, [150, 155, 170]);
		drawBox(cv, [-4, 12, -2], [0, 24, 2], VW, proj, [40, 50, 110]);
		drawBox(cv, [0, 12, -2], [4, 24, 2], VW, proj, [40, 50, 110]);
		const hand = chain(VW, Sc(16, 16, 16), T(-5 / 16, 2 / 16, 0), Rx(armX), Rx(-90), Ry(180), T(1 / 16, 0.125, -0.625),
			display(disp.thirdperson_righthand, false), T(-0.5, -0.5, -0.5), Sc(1 / 16, 1 / 16, 1 / 16));
		drawModel(cv, els, textures, hand, proj);
		return cv;
	}
	views.push(thirdPerson(150), thirdPerson(90), thirdPerson(210));
	(function () {
		const W = Math.round(SZ * 16 / 9), H = SZ;
		const full = new Canvas(W, H, bgSky);
		const M = chain(T(0.56, -0.52, -0.72), display(disp.firstperson_righthand, false), T(-0.5, -0.5, -0.5), Sc(1 / 16, 1 / 16, 1 / 16));
		drawModel(full, els, textures, M, persp(W, H, 70));
		const cv = new Canvas(SZ, SZ, [0, 0, 0]);
		for (let y = 0; y < SZ; y++) full.d.copy(cv.d, y * SZ * 4, (y * W + W - SZ) * 4, (y * W + W) * 4);
		views.push(cv);
	})();
	const COLS = 4, W = SZ * COLS, H = SZ * Math.ceil(views.length / COLS);
	const data = Buffer.alloc(W * H * 4, 30);
	views.forEach((cv, k) => {
		const ox = (k % COLS) * SZ, oy = Math.floor(k / COLS) * SZ;
		for (let y = 0; y < SZ; y++) cv.d.copy(data, ((oy + y) * W + ox) * 4, y * SZ * 4, (y + 1) * SZ * 4);
	});
	for (let i = 3; i < data.length; i += 4) data[i] = 255;
	png.write(outPath, W, H, data);
}

module.exports = { renderIcon, previewSheet, drawModel, Canvas, chain, Rx, Ry, Rz, T, Sc, ortho };
if (require.main === module) previewSheet(process.argv[2], process.argv[3]);
