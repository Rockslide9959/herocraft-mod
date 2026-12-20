// v0.18.10 Asta wings round 5 (user: "dont make the wing pixelated and blocky, make them smooth please, make them smooth and copy the
// reference image exactly"): the wing and the two Devil Union shoulder wisps are traced straight off the anime model sheet
// (asta_refs/wings_union_anime_sheet.png, front view: his left wing, the small curl over his right shoulder and the tall flame over his
// left) and drawn as smooth hi-res alpha textures for flat quads (AstaLayer), not voxels.
//
// Trace: threshold the sheet's black, flood-fill each part from a seed inside a box that keeps it off the body, then for every texel
// sample a Gaussian-blurred coverage field (bicubic) and cut it with a narrow smoothstep: smooth anti-aliased curves at any zoom,
// no pixel steps. The textures are grey (black body, lighter rim) and tinted per form by vertex colour, so Black Form / evolved
// (purple-black) and Devil Union (dark red rim) share them. A *_glow copy holds only the rim for the full-bright pass.
//
// Also writes AstaWingArt.java: each quad's rectangle in model pixels and the tatter tips / flame tops the particles come off.
// node scratchpad/asta_wing_hd_v01810.js [path to wings_union_anime_sheet.png]
'use strict';
const fs = require('fs');
const path = require('path');
const { decodePng, encodePng } = require('./lib_png.js');

const ROOT = path.join(__dirname, '..');
const REF = process.argv[2] || 'C:/Users/ethan/AppData/Local/Temp/claude/s/435482866229/scratchpad/asta_refs/wings_union_anime_sheet.png';
const OUT_TEX = path.join(ROOT, 'src/main/resources/assets/projecthero/textures/entity/asta/hd');
const OUT_JAVA = path.join(ROOT, 'src/client/java/com/projecthero/mod/client/asta/AstaWingArt.java');

const im = decodePng(fs.readFileSync(REF));
const W = im.w, H = im.h;
const lum = i => 0.3 * im.px[i * 4] + 0.59 * im.px[i * 4 + 1] + 0.11 * im.px[i * 4 + 2];
const dark = new Uint8Array(W * H);
for (let i = 0; i < W * H; i++) dark[i] = lum(i) < 150 ? 1 : 0;

function fill(sx, sy, ok) {
	const m = new Uint8Array(W * H); const st = [[sx, sy]];
	while (st.length) {
		const [x, y] = st.pop();
		if (x < 0 || y < 0 || x >= W || y >= H) continue;
		const i = y * W + x;
		if (m[i] || !dark[i] || !ok(x, y)) continue;
		m[i] = 1; st.push([x + 1, y], [x - 1, y], [x, y + 1], [x, y - 1]);
	}
	return m;
}
const bbox = m => { let x0 = 1e9, y0 = 1e9, x1 = -1, y1 = -1; for (let i = 0; i < W * H; i++) if (m[i]) { const x = i % W, y = (i / W) | 0; x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y); } return { x0, y0, x1, y1 }; };

// the parts (sheet pixels; boxes found by eye on a gridded crop)
const TALL = fill(205, 100, (x, y) => x > 183 && x < 250 && y < 170);
const WING_CUT = 213; // the straight cut where the wing goes in behind his shoulder
const WING = fill(330, 75, (x, y) => x >= WING_CUT && y <= 212 && x < 450 && !TALL[y * W + x]);
const CURL = fill(90, 113, (x, y) => x > 78 && x < 150 && y < 150);

/** Coverage of one part: the sheet's darkness inside the part's mask grown by a pixel (keeps the drawing's own soft edge). */
function coverage(mask) {
	const c = new Float32Array(W * H);
	for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
		let near = 0;
		for (let dy = -1; dy <= 1 && !near; dy++) for (let dx = -1; dx <= 1; dx++) { const xx = x + dx, yy = y + dy; if (xx >= 0 && yy >= 0 && xx < W && yy < H && mask[yy * W + xx]) { near = 1; break; } }
		if (!near) continue;
		const i = y * W + x;
		c[i] = mask[i] ? 1 : Math.max(0, Math.min(1, (235 - lum(i)) / 175));
	}
	return blur(c, 1.05);
}
function blur(c, sigma) {
	const r = Math.ceil(sigma * 3), k = []; let s = 0;
	for (let i = -r; i <= r; i++) { const v = Math.exp(-i * i / (2 * sigma * sigma)); k.push(v); s += v; }
	for (let i = 0; i < k.length; i++) k[i] /= s;
	const t = new Float32Array(W * H), o = new Float32Array(W * H);
	for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { let a = 0; for (let j = -r; j <= r; j++) { const xx = Math.min(W - 1, Math.max(0, x + j)); a += c[y * W + xx] * k[j + r]; } t[y * W + x] = a; }
	for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { let a = 0; for (let j = -r; j <= r; j++) { const yy = Math.min(H - 1, Math.max(0, y + j)); a += t[yy * W + x] * k[j + r]; } o[y * W + x] = a; }
	return o;
}
const cr = (p0, p1, p2, p3, t) => 0.5 * (2 * p1 + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (-p0 + 3 * p1 - 3 * p2 + p3) * t * t * t);
function bicubic(c, x, y) {
	const xi = Math.floor(x), yi = Math.floor(y), fx = x - xi, fy = y - yi; const at = (a, b) => c[Math.min(H - 1, Math.max(0, b)) * W + Math.min(W - 1, Math.max(0, a))];
	const rows = []; for (let j = -1; j <= 2; j++) rows.push(cr(at(xi - 1, yi + j), at(xi, yi + j), at(xi + 1, yi + j), at(xi + 2, yi + j), fx));
	return cr(rows[0], rows[1], rows[2], rows[3], fy);
}
const smooth = (a, b, v) => { const t = Math.max(0, Math.min(1, (v - a) / (b - a))); return t * t * (3 - 2 * t); };

/**
 * Rasterise one part into a tw x th texture: sheet box (sx0, sy0) .. scale f texels per sheet pixel. clipX: nothing left of it (the
 * wing's shoulder cut stays a clean edge). Returns { a: alpha 0..1, rim: 0..1 } per texel.
 */
function raster(cov, sx0, sy0, f, tw, th, clipX, rimSheetPx) {
	const a = new Float32Array(tw * th);
	for (let ty = 0; ty < th; ty++) for (let tx = 0; tx < tw; tx++) {
		let s = 0; // 2x2 supersampled
		for (const [ox, oy] of [[0.25, 0.25], [0.75, 0.25], [0.25, 0.75], [0.75, 0.75]]) {
			const x = sx0 + (tx + ox) / f - 0.5, y = sy0 + (ty + oy) / f - 0.5;
			if (clipX !== undefined && x + 0.5 < clipX) continue;
			s += smooth(0.34, 0.48, bicubic(cov, x, y));
		}
		a[ty * tw + tx] = s / 4;
	}
	// rim: chamfer distance (texels) to the outside
	const d = new Float32Array(tw * th);
	for (let i = 0; i < tw * th; i++) d[i] = a[i] > 0.5 ? 1e6 : 0;
	const pass = (x, y, dx, dy, w) => { const xx = x + dx, yy = y + dy; if (xx < 0 || yy < 0 || xx >= tw || yy >= th) return; const v = d[yy * tw + xx] + w; if (v < d[y * tw + x]) d[y * tw + x] = v; };
	for (let y = 0; y < th; y++) for (let x = 0; x < tw; x++) { pass(x, y, -1, 0, 1); pass(x, y, 0, -1, 1); pass(x, y, -1, -1, 1.414); pass(x, y, 1, -1, 1.414); }
	for (let y = th - 1; y >= 0; y--) for (let x = tw - 1; x >= 0; x--) { pass(x, y, 1, 0, 1); pass(x, y, 0, 1, 1); pass(x, y, 1, 1, 1.414); pass(x, y, -1, 1, 1.414); }
	const R = rimSheetPx * f, rim = new Float32Array(tw * th);
	for (let i = 0; i < tw * th; i++) rim[i] = a[i] > 0 ? Math.pow(Math.max(0, 1 - d[i] / R), 1.6) : 0;
	return { a, rim };
}
function write(name, tw, th, r, body, rimTop, glow) {
	const px = Buffer.alloc(tw * th * 4), gx = Buffer.alloc(tw * th * 4);
	for (let i = 0; i < tw * th; i++) {
		const al = r.a[i]; if (al <= 0.002) continue;
		const g = Math.round(body + (rimTop - body) * r.rim[i]);
		px[i * 4] = px[i * 4 + 1] = px[i * 4 + 2] = g; px[i * 4 + 3] = Math.round(al * 255);
		const gl = Math.round(glow * r.rim[i] * al);
		if (gl > 0) { gx[i * 4] = gx[i * 4 + 1] = gx[i * 4 + 2] = gl; gx[i * 4 + 3] = 255; }
	}
	fs.mkdirSync(OUT_TEX, { recursive: true });
	fs.writeFileSync(path.join(OUT_TEX, name + '.png'), encodePng(tw, th, px));
	if (glow > 0) fs.writeFileSync(path.join(OUT_TEX, name + '_glow.png'), encodePng(tw, th, gx));
}

// ---- the wing: root = the top of the shoulder cut (the arm), tip = the hooked point; 34 model px out from root to tip
const wb = bbox(WING);
let rootY = 0; for (let y = 0; y < H; y++) if (WING[y * W + WING_CUT]) { rootY = y + 3; break; }
let tipX = wb.x1, tipY = 0; for (let y = 0; y < H; y++) if (WING[y * W + tipX]) { tipY = y; break; }
const MPX = 34 / (tipX - WING_CUT); // model px per sheet px
const WF = 4.5, WTW = 1024, WTH = 800; // texels per sheet px; texture size
const wsx0 = WING_CUT - 1, wsy0 = wb.y0 - 4;
const wingR = raster(coverage(WING), wsx0, wsy0, WF, WTW, WTH, WING_CUT, 2.6);
write('wing', WTW, WTH, wingR, 7, 120, 210);
const wm = (sx, sy) => [((sx - WING_CUT) * MPX), ((sy - rootY) * MPX)];
const [WX0, WY0] = wm(wsx0, wsy0), [WX1, WY1] = wm(wsx0 + WTW / WF, wsy0 + WTH / WF);
// tatter tips: the lowest points of the trailing edge, column by column, that hang well below their neighbours
const low = []; for (let x = WING_CUT; x <= wb.x1; x++) { let yb = -1; for (let y = H - 1; y >= 0; y--) if (WING[y * W + x]) { yb = y; break; } low.push(yb); }
const tips = [];
for (let i = 3; i < low.length - 3; i++) {
	let best = true, nb = 0; for (let j = -6; j <= 6; j++) { const v = low[i + j]; if (v === undefined) continue; if (v > low[i]) best = false; }
	for (let j = -14; j <= 14; j++) { const v = low[i + j]; if (v !== undefined) nb = Math.max(nb, low[i] - v); }
	if (best && nb >= 4 && !tips.some(t => Math.abs(t[0] - (WING_CUT + i)) < 6)) tips.push([WING_CUT + i, low[i]]);
}
tips.push([tipX, tipY]);
const WING_TIPS = tips.map(([x, y]) => wm(x, y));
const HINGE = 13;

// ---- the wisps: same scale as each other, the tall one 26 model px tall; base = the middle of the bottom row
function wisp(mask, name, tw, th, f) {
	const b = bbox(mask); const s = 26 / (bbox(TALL).y1 - bbox(TALL).y0);
	const sx0 = b.x0 - 3, sy0 = b.y0 - 3;
	const r = raster(coverage(mask), sx0, sy0, f, tw, th, undefined, 2.2);
	write(name, tw, th, r, 6, 70, 0);
	let bx = 0, n = 0; for (let x = b.x0; x <= b.x1; x++) if (mask[b.y1 * W + x]) { bx += x; n++; }
	bx /= n;
	const m = (x, y) => [(x - bx) * s, (y - b.y1) * s];
	// tops: the highest point of each upward lick
	const top = []; for (let x = b.x0; x <= b.x1; x++) { let yt = 1e9; for (let y = 0; y < H; y++) if (mask[y * W + x]) { yt = y; break; } top.push(yt); }
	const tops = [];
	for (let i = 0; i < top.length; i++) { let best = true; for (let j = -5; j <= 5; j++) { const v = top[i + j]; if (v !== undefined && v < top[i]) best = false; } if (best && top[i] < b.y0 + (b.y1 - b.y0) * 0.5 && !tops.some(t => Math.abs(t[0] - (b.x0 + i)) < 5)) tops.push([b.x0 + i, top[i]]); }
	const [x0, y0] = m(sx0, sy0), [x1, y1] = m(sx0 + tw / f, sy0 + th / f);
	return { x0, y0, x1, y1, tops: tops.map(([x, y]) => m(x, y)) };
}
const tall = wisp(TALL, 'wisp_tall', 256, 576, 4);
const curl = wisp(CURL, 'wisp_curl', 256, 352, 4);

const f2 = v => (Math.round(v * 100) / 100) + 'f';
const arr = a => '{ ' + a.map(p => '{ ' + f2(p[0]) + ', ' + f2(p[1]) + ' }').join(', ') + ' }';
const java = `package com.projecthero.mod.client.asta;

/**
 * GENERATED by scratchpad/asta_wing_hd_v01810.js -- do not edit by hand. v0.18.10 wings round 5 (user: "dont make the wing pixelated and
 * blocky, make them smooth please, make them smooth and copy the reference image exactly"): the smooth hi-res wing and wisp textures
 * traced off the anime model sheet, as flat quads. Rectangles are in model pixels: the wing from its root on the shoulder blade (x out,
 * y down), Devil Union size (Black Form draws it at 0.75); the wisps from the middle of their base.
 */
public final class AstaWingArt {
	private AstaWingArt() {
	}

	/** The wing quad: x0, y0, x1, y1. */
	public static final float WING_X0 = ${f2(WX0)}, WING_Y0 = ${f2(WY0)}, WING_X1 = ${f2(WX1)}, WING_Y1 = ${f2(WY1)};
	/** Where the wing bends (model px out from the root): the outer part flexes through the beat and folds back at rest. */
	public static final float WING_HINGE = ${f2(HINGE)};
	/** The tatter points along the trailing edge, then the hooked tip. */
	public static final float[][] WING_TIPS = ${arr(WING_TIPS)};

	public static final float TALL_X0 = ${f2(tall.x0)}, TALL_Y0 = ${f2(tall.y0)}, TALL_X1 = ${f2(tall.x1)}, TALL_Y1 = ${f2(tall.y1)};
	public static final float[][] TALL_TOPS = ${arr(tall.tops)};
	public static final float CURL_X0 = ${f2(curl.x0)}, CURL_Y0 = ${f2(curl.y0)}, CURL_X1 = ${f2(curl.x1)}, CURL_Y1 = ${f2(curl.y1)};
	public static final float[][] CURL_TOPS = ${arr(curl.tops)};
}
`;
fs.writeFileSync(OUT_JAVA, java.replace(/\n/g, '\r\n'));
console.log({ MPX, rootY, tipX, tipY, wing: [WX0, WY0, WX1, WY1], tips: WING_TIPS.length, tall, curl });
