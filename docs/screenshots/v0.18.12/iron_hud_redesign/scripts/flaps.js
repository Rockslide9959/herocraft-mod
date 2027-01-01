// The flight flaps on the Mark III: node flaps.js still <out.png> <W> <H> <columns> <seconds,...> | node flaps.js film <out.mp4>
// The suit is its own 64 x 64 texture on a player's boxes. A flap is the piece of armour that is already there: shut, nothing shows.
require('os').setPriority(10);
const fs = require('fs'), R = require('./raster.js'), G = require('./tools.js'), { nrm, dot, camera, raster, image, half } = R, { spawn, FF, clamp, smooth } = G;
const asTex = t => ({ W: t.w, H: t.h, px: new Uint8Array(t.d) }), ARM = G.MOD + 'armor/', SUIT = asTex(G.png(ARM + 'mark_iii.png')), GLOW = G.png(ARM + 'mark_iii_glowmask.png');
SUIT.glow = new Uint8Array(GLOW.d);
// the grass is a grey picture the game tints
const grassPic = G.tex('item/iron_ingot') && (() => { const d = new Uint8Array(64 * 64 * 4); let s = 7; for (let i = 0; i < 4096; i++) { s = (s * 1103515245 + 12345) & 0x7fffffff; const v = .8 + .25 * ((s >> 12 & 255) / 255), chk = ((i & 63) >> 4) + (i >> 10) & 1 ? 1 : .96; d.set([92 * v * chk, 142 * v * chk, 62 * v * chk, 255], i * 4); } return { W: 64, H: 64, px: d }; })();
const flat = (r, g, b) => ({ W: 1, H: 1, px: new Uint8Array([r, g, b, 255]) }), CLOUD = flat(250, 252, 255), STEEL = flat(78, 82, 92), DARK = flat(26, 28, 34);
// under a flap: a dark bay with a round repulsor in it (16 x 16), and the flap's ribbed inner side
const bay = (() => { const d = new Uint8Array(1024), g = new Uint8Array(1024); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const r = Math.hypot(x - 7.5, y - 7.5), i = (y * 16 + x) * 4; let c = (x === 0 || y === 0 || x === 15 || y === 15) ? [96, 100, 110] : [24, 27, 34]; if (r < 6.6) c = [70, 84, 98]; if (r < 5.4) { c = [110, 225, 255]; g[i + 3] = 255; } if (r < 3.2) c = [235, 252, 255]; d.set([...c, 255], i); } return { W: 16, H: 16, px: d, glow: g }; })();
const ribs = (() => { const d = new Uint8Array(256); for (let i = 0; i < 64; i++) { const v = (i >> 3) % 3 === 0 ? 104 : 62; d.set([v, v + 3, v + 10, 255], i * 4); } return { W: 8, H: 8, px: d }; })();

// ---- matrices: column vectors, {R: 3x3, t}
const mul = (a, b) => a.map(r => [0, 1, 2].map(j => r[0] * b[0][j] + r[1] * b[1][j] + r[2] * b[2][j])), ap = (m, v) => m.map(r => dot(r, v));
const rx = d => { const a = d * Math.PI / 180, c = Math.cos(a), s = Math.sin(a); return [[1, 0, 0], [0, c, -s], [0, s, c]]; }, ry = d => { const a = d * Math.PI / 180, c = Math.cos(a), s = Math.sin(a); return [[c, 0, s], [0, 1, 0], [-s, 0, c]]; }, rz = d => { const a = d * Math.PI / 180, c = Math.cos(a), s = Math.sin(a); return [[c, -s, 0], [s, c, 0], [0, 0, 1]]; };
const about = (Rm, p) => ({ R: Rm, t: p.map((v, i) => v - dot(Rm[i], p)) }), then = (P, L) => ({ R: mul(P.R, L.R), t: ap(P.R, L.t).map((v, i) => v + P.t[i]) });
// one flat piece: middle c, half sizes along U (the picture's right) and V (the picture's down)
const face = (T, c, n, U, V, hu, hv, tex, x, y, w, h, glow) => ({ c: ap(T.R, c).map((v, i) => v + T.t[i]), n: ap(T.R, n), U: ap(T.R, U), V: ap(T.R, V), hu, hv, tex, x, y, w, h, glow });
// a player's box: front is -z, his right is +x. uv = the corner of its unfolded picture. skip(name) leaves a side out
function skinBox(T, [x0, y0, z0, x1, y1, z1], u, v, grow, [w, h, d]) {
	const cx = (x0 + x1) / 2, cy = (y0 + y1) / 2, cz = (z0 + z1) / 2, hx = (x1 - x0) / 2 + grow, hy = (y1 - y0) / 2 + grow, hz = (z1 - z0) / 2 + grow, f = (c, n, U, V, hu, hv, a, b, ww, hh) => face(T, c, n, U, V, hu, hv, SUIT, a, b, ww, hh), D = [0, -1, 0];
	return [f([cx, cy, cz - hz], [0, 0, -1], [-1, 0, 0], D, hx, hy, u + d, v + d, w, h), f([cx, cy, cz + hz], [0, 0, 1], [1, 0, 0], D, hx, hy, u + 2 * d + w, v + d, w, h),
		f([cx + hx, cy, cz], [1, 0, 0], [0, 0, -1], D, hz, hy, u, v + d, d, h), f([cx - hx, cy, cz], [-1, 0, 0], [0, 0, 1], D, hz, hy, u + d + w, v + d, d, h),
		f([cx, cy + hy, cz], [0, 1, 0], [-1, 0, 0], [0, 0, -1], hx, hz, u + d, v, w, d), f([cx, cy - hy, cz], [0, -1, 0], [-1, 0, 0], [0, 0, -1], hx, hz, u + d + w, v, w, d)];
}
// a flap on the back of a box (+z side): x0..x1, y0..y1 on it, hinged along its top edge. open 0..1. pics = [u, v] of that piece in the base picture and in the layer over it
function flap(T, x0, x1, y0, y1, z, open, pics, out, jets, angle = 52) {
	const cx = (x0 + x1) / 2, cy = (y0 + y1) / 2, hx = (x1 - x0) / 2, hy = (y1 - y0) / 2, D = [0, -1, 0], e = .32;
	if (open > .01) { // the bay, and its light
		out.push(face(T, [cx, cy, z + .03], [0, 0, 1], [1, 0, 0], D, hx, hy, bay, 0, 0, 16, 16));
		jets.push({ p: ap(T.R, [cx, cy, z + .1]).map((v, i) => v + T.t[i]), d: ap(T.R, nrm([0, -.75, .65])), a: open, r: Math.min(hx, hy) * .9, len: 6.5 });
	}
	const H = then(T, about(rx(-angle * open), [cx, y1, z])), zo = z + e, w = (x1 - x0), h = (y1 - y0); // (turning about x: the lower edge swings out, away from the back)
	for (const [u, v, up] of pics) out.push({ ...face(H, [cx, cy, zo + up], [0, 0, 1], [1, 0, 0], D, hx, hy, SUIT, u, v, w, h), fl: true });
	out.push(face(H, [cx, cy, z + .02], [0, 0, -1], [-1, 0, 0], D, hx - .02, hy - .02, ribs, 0, 0, 8, 8));
	out.push(face(H, [cx, y0, z + e / 2], [0, -1, 0], [1, 0, 0], [0, 0, 1], hx, e / 2, STEEL, 0, 0, 1, 1), face(H, [cx, y1, z + e / 2], [0, 1, 0], [1, 0, 0], [0, 0, 1], hx, e / 2, STEEL, 0, 0, 1, 1));
	for (const s of [x0, x1]) out.push(face(H, [s, cy, z + e / 2], [s === x0 ? -1 : 1, 0, 0], [0, 0, 1], D, e / 2, hy, STEEL, 0, 0, 1, 1));
	if (open > .05) { // the ram that holds it up
		const tip = ap(H.R, [cx, cy - hy * .2, z]).map((v, i) => v + H.t[i]), foot = ap(T.R, [cx, cy + hy * .55, z]).map((v, i) => v + T.t[i]), a = tip.map((v, i) => v - foot[i]), len = Math.hypot(...a), V = a.map(v => v / len), side = ap(T.R, [1, 0, 0]), n = nrm(R.cross(side, V));
		for (const [U, N] of [[side, n], [n, side]]) out.push({ c: tip.map((v, i) => (v + foot[i]) / 2), n: N, U, V, hu: .16, hv: len / 2, tex: STEEL, x: 0, y: 0, w: 1, h: 1 });
	}
}
// the whole suit. p: {at, lean, yaw, arms, spread, legs, head, back, shoulder, leg (flaps 0..1), jet 0..1}
function suit(p) {
	const out = [], jets = [], root = then({ R: ry(p.yaw || 0), t: p.at }, about(rx(p.lean), [0, 14, 0])), body = root;
	out.push(...skinBox(body, [-4, 12, -2, 4, 24, 2], 16, 16, .05, [8, 12, 4]), ...skinBox(body, [-4, 12, -2, 4, 24, 2], 16, 32, .25, [8, 12, 4]));
	const head = then(body, about(rx(p.head), [0, 24, 0]));
	out.push(...skinBox(head, [-4, 24, -4, 4, 32, 4], 0, 0, .05, [8, 8, 8]), ...skinBox(head, [-4, 24, -4, 4, 32, 4], 32, 0, .5, [8, 8, 8]).filter((f, i) => i !== 0 && i !== 1), face(head, [0, 28.1, -4.95], [0, 0, -1], [-1, 0, 0], [0, -1, 0], 4, 4, SUIT, 56, 0, 8, 8));
	// two flaps on the upper back: the picture's back side starts at u 32 (base) and its layer at v 36
	for (const [x0, x1, u] of [[-3.6, -.4, 32.4], [.4, 3.6, 36.4]]) flap(body, x0, x1, 17, 23, 2.27, p.back, [[u, 21, 0], [u, 37, .03]], out, jets);
	for (const s of [1, -1]) {
		const right = s > 0, arm = then(body, about(mul(rz(s * p.spread), rx(p.arms)), [s * 5, 22, 0])), box = right ? [4, 12, -2, 8, 24, 2] : [-8, 12, -2, -4, 24, 2], [u, v, ou, ov] = right ? [40, 16, 40, 32] : [32, 48, 48, 48];
		out.push(...skinBox(arm, box, u, v, .05, [4, 12, 4]), ...skinBox(arm, box, ou, ov, .25, [4, 12, 4]));
		flap(arm, box[0] + .5, box[3] - .5, 19, 23.2, 2.27, p.shoulder, [[u + 12.5, v + 4.8, 0], [ou + 12.5, ov + 4.8, .03]], out, jets, 48);
		if (p.jet > .02) jets.push({ p: ap(arm.R, [s * 6, 11.6, 0]).map((q, i) => q + arm.t[i]), d: ap(arm.R, [0, -1, 0]), a: p.jet * .8, r: 1.1, len: 7 });
		const leg = then(body, about(mul(rz(s * 2), rx(p.legs * (right ? 1 : .6))), [s * 2, 12, 0])), lb = right ? [0, 0, -2, 4, 12, 2] : [-4, 0, -2, 0, 12, 2], [lu, lv, lo, lp] = right ? [0, 16, 0, 32] : [16, 48, 0, 48];
		out.push(...skinBox(leg, lb, lu, lv, .05 - (right ? 0 : .01), [4, 12, 4]), ...skinBox(leg, lb, lo, lp, .25 - (right ? 0 : .01), [4, 12, 4]));
		flap(leg, lb[0] + .5, lb[3] - .5, 3.4, 8.4, 2.27, p.leg, [[lu + 12.5, lv + 7.6, 0], [lo + 12.5, lp + 7.6, .03]], out, jets, 46);
		if (p.jet > .02) jets.push({ p: ap(leg.R, [s * 2, -.4, 0]).map((q, i) => q + leg.t[i]), d: ap(leg.R, [0, -1, 0]), a: p.jet, r: 1.6, len: 13 });
	}
	return { out, jets };
}

// ---- the clip (seconds). Shots: 1 from behind: take-off and the flaps one after another; 2 close on the back; 3 from the side at speed; 4 the landing
const LEN = 14, GROUND = { R: R.I3, t: [0, 0, 0] }, r = (t, a, b, x = 0, y = 1) => x + (y - x) * smooth((t - a) / (b - a)), snapOpen = t => t <= 0 ? 0 : t >= .45 ? 1 : 1 + 2.2 * Math.pow(t / .45 - 1, 3) + 1.2 * Math.pow(t / .45 - 1, 2);
const UP = { back: 2.9, shoulder: 3.3, leg: 3.7 }, SHUT = 12.3;
function pose(t) {
	const fly = r(t, 2, 3.4) * (1 - r(t, 10.2, 11.6)), high = r(t, 1, 3, 0, 60) - r(t, 10, 12, 0, 60), bob = Math.sin(t * 2.1) * .6 * r(t, 1.5, 2.5) * (1 - r(t, 11, 12)), land = r(t, 11.95, 12.1) * (1 - r(t, 12.1, 12.8)), o = k => Math.max(0, snapOpen(t - UP[k]) * (1 - smooth((t - SHUT - (k === 'leg' ? 0 : k === 'shoulder' ? .2 : .4)) / .35)));
	return { at: [0, high + bob - land * 1.2, 0], yaw: 0, lean: -66 * fly, head: 52 * fly + 14 * land, arms: -10 * fly + 4, spread: 4 + 9 * fly + 12 * land, legs: -4 * fly, back: o('back'), shoulder: o('shoulder'), leg: o('leg'), jet: r(t, .7, 1.1) * (1 - r(t, 11.8, 12.1)), fly, high };
}
function view(t, p) {
	const c = [0, p.high + 15, 0], zo = (a, b, f, g) => r(t, a, b, f, g);
	if (t < 4.7) return { yaw: 180 + zo(0, 4.7, 38, 24), pitch: zo(1, 3.5, 8, 24), at: c, scale: zo(1.5, 4.7, 15, 17), dist: 150 };
	if (t < 7.2) return { yaw: 180 - zo(4.7, 7.2, 30, 12), pitch: 30, at: [0, c[1] + 2.5, -4], scale: zo(4.7, 7.2, 23, 26), dist: 130 };
	if (t < 10) return { yaw: zo(7.2, 10, 128, 96), pitch: 9, at: c, scale: 17, dist: 150 };
	return { yaw: 180 - zo(10, 14, 42, 30), pitch: zo(10, 12, 16, 9), at: c, scale: zo(10, 12, 15, 17), dist: 150 };
}
const clouds = Array.from({ length: 44 }, (_, i) => { const q = k => { const v = Math.sin(i * 127.1 + k * 311.7) * 43758.5; return v - Math.floor(v); }; return { x: (q(1) - .5) * 1900, y: -130 - q(2) * 110 + (i % 4 === 0 ? 330 : 0), z: q(3) * 2000, w: 50 + q(4) * 90, d: 40 + q(5) * 90 }; });
function world(t, p) {
	const out = [], far = t < 2 ? r(t, 1.4, 2) * .3 * (t - 1.4) : 0, dist = t < 1.6 ? 0 : 130 * (Math.min(t, 11) - 1.6) + far; // what has gone by
	for (const c of clouds) { const z = ((c.z + dist) % 2000) - 1000, b = [[0, 1, 0, c.w, c.d, [1, 0, 0], [0, 0, 1], 6], [0, -1, 0, c.w, c.d, [1, 0, 0], [0, 0, 1], 6], [1, 0, 0, c.d, 6, [0, 0, 1], [0, -1, 0], c.w], [-1, 0, 0, c.d, 6, [0, 0, 1], [0, -1, 0], c.w], [0, 0, 1, c.w, 6, [1, 0, 0], [0, -1, 0], c.d], [0, 0, -1, c.w, 6, [1, 0, 0], [0, -1, 0], c.d]]; for (const [a, e, f, hu, hv, U, V, off] of b) out.push({ c: [c.x + a * off, c.y + e * off, z + f * off], n: [a, e, f], U, V, hu, hv, tex: CLOUD, x: 0, y: 0, w: 1, h: 1 }); }
	return out;
}
const pad = []; for (let x = -3; x < 3; x++) for (let z = -3; z < 3; z++) pad.push(face(GROUND, [x * 64 + 32, 0, z * 64 + 32], [0, 1, 0], [1, 0, 0], [0, 0, 1], 32, 32, grassPic, 0, 0, 64, 64));
const sky = k => [118 + 78 * k, 166 + 54 * k, 226 + 22 * k];
function glow(im, cam, jets, t) { // light drawn over the picture, hidden by what is in front of it
	const { f, r: rt, u, at, scale, dist } = cam, W = im.w, H = im.h;
	jets.forEach((j, n) => { const flick = .93 + .07 * Math.sin(t * 41 + n * 2.3); for (let k = 0; k <= 16; k++) {
		const q = k / 16, p = j.p.map((v, i) => v + j.d[i] * j.len * q * (.5 + .5 * j.a) - at[i]), dd = dist / (dist + dot(p, f)), sc = scale * dd, x = W / 2 + dot(p, rt) * sc, y = H / 2 - dot(p, u) * sc, depth = dot(p, f), rad = j.r * (1.5 - q) * sc * 1.25, a = j.a * flick * .36 * Math.pow(1 - q, 1.3), R0 = Math.ceil(rad);
		for (let b = -R0; b <= R0; b++) for (let c = -R0; c <= R0; c++) { const X = Math.round(x + c), Y = Math.round(y + b); if (X < 0 || Y < 0 || X >= W || Y >= H) continue; const d = Math.hypot(b, c) / rad; if (d >= 1) continue; const o = Y * W + X; if (im.z[o] < depth - .9) continue; const q2 = (1 - d) * (1 - d), s = Math.min(1, a * q2 * 2.1), hot = d < .4 ? .8 : .35; im.px[o * 3] += (70 + 185 * hot - im.px[o * 3]) * s; im.px[o * 3 + 1] += (236 - im.px[o * 3 + 1]) * s; im.px[o * 3 + 2] += (255 - im.px[o * 3 + 2]) * s; }
	} });
}
const SAY = t => t < 1 ? 'Flaps shut' : t < 2.9 ? 'Take-off' : t < 4.7 ? 'Flaps open' : t < 10 ? 'Repulsors lit' : t < 12.2 ? 'Landing' : 'Flaps shut';
function draw(t, w, h) {
	const p = pose(t), v = view(t, p), im = image(w * 2, h * 2, sky), cam = camera({ ...v, scale: v.scale * 2 * h / 720 }), s = suit(p), near = t < 2.4 || t > 10.6;
	raster(im, cam, [...world(t, p), ...(near ? pad : [])]);
	if (near) { // his shadow
		const q = 1 - clamp(p.high / 60); for (let y = 0; y < im.h; y++) for (let x = 0; x < im.w; x++) { const o = y * im.w + x, z = im.z[o]; if (z > 1e8) continue; const a = (x - im.w / 2) / cam.scale * (1 + z / cam.dist), b = (im.h / 2 - y) / cam.scale * (1 + z / cam.dist), P = [0, 1, 2].map(i => cam.at[i] + cam.r[i] * a + cam.u[i] * b + cam.f[i] * z); if (Math.abs(P[1]) > .3) continue; const d = Math.hypot(P[0], P[2]) / 9; if (d < 1) for (let c = 0; c < 3; c++) im.px[o * 3 + c] *= 1 - .5 * q * (1 - d * d); }
	}
	raster(im, cam, s.out); glow(im, cam, s.jets, t);
	const o = half(im); G.setup(w, h, 3); for (let i = 0; i < o.px.length; i++) G.fb[i] = o.px[i];
	const words = 'Drawing: ' + SAY(t), x = Math.floor(G.sw / 2 - G.width(words) / 2); G.fill(x - 5, 3, x + G.width(words) + 5, 16, 0xD0000000); G.text(words, x, 6, 0xFFFFFFFF);
	return G.bytes();
}
const [, , mode, OUT, ...rest] = process.argv;
if (mode === 'still') { const [w, h, cols] = rest.map(Number), ts = rest[3].split(',').map(Number), rows = Math.ceil(ts.length / cols), all = Buffer.alloc(w * cols * h * rows * 3); ts.forEach((t, i) => { const b = draw(t, w, h); for (let y = 0; y < h; y++) b.copy(all, ((Math.floor(i / cols) * h + y) * w * cols + (i % cols) * w) * 3, y * w * 3, (y + 1) * w * 3); }); G.save(OUT, all, w * cols, h * rows); }
if (mode === 'film') (async () => { G.setup(1280, 720, 3); const enc = spawn(FF, [...G.raw(), '-r', '30', '-i', '-', '-threads', '2', '-c:v', 'h264_mf', '-b:v', '8M', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', OUT], { stdio: ['pipe', 'inherit', 'inherit'] }); for (let i = 0; i < LEN * 30; i++) { const b = draw(i / 30, 1280, 720); await new Promise(q => enc.stdin.write(b, q)); } enc.stdin.end(); enc.on('exit', c => console.log('flaps film', c)); })();
