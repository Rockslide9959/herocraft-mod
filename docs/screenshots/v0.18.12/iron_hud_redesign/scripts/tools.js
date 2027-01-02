// The drawing tools of the HUD previews: a copy of scratchpad/v01812/iron_hud/preview.js (branch claude/iron-hud-flyin-72a855), for any window size,
// GUI scale and background. today() is the HUD of v0.18.11; the start-up is the approved one of v0.18.12. Not in the mod.
const fs = require('fs'), path = require('path'), { spawn, execFileSync } = require('child_process'), os = require('os');
os.setPriority(os.constants.priority.PRIORITY_BELOW_NORMAL);
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe', MC = process.env.MC_TEX, ROOT = process.env.PH_ROOT;
const SHOTS = ROOT + '/docs/screenshots/v0.18.11/', MOD = ROOT + '/src/main/resources/assets/projecthero/textures/';
let W = 1280, H = 720, GS = 3, sw = 427, sh = 240;

// ---- pictures
function png(f) {
	const b = fs.readFileSync(f), w = b.readUInt32BE(16), h = b.readUInt32BE(20);
	return { w, h, d: execFileSync(FF, ['-v', 'error', '-threads', '1', '-i', f, '-f', 'rawvideo', '-pix_fmt', 'rgba', '-'], { maxBuffer: 1 << 28 }) };
}
const tex = n => png(MC + '/' + n + '.png'), hud = n => tex('gui/sprites/' + n);
const ascii = tex('font/ascii'), hotbar = hud('hud/hotbar'), sel = hud('hud/hotbar_selection'), cross = hud('hud/crosshair');
const bars = {}; for (const c of ['blue', 'yellow']) bars[c] = [hud('boss_bar/' + c + '_background'), hud('boss_bar/' + c + '_progress')];
const heart = [hud('hud/heart/container'), hud('hud/heart/full')], food = [hud('hud/food_empty'), hud('hud/food_full')], armour = hud('hud/armor_full'), xp = hud('hud/experience_bar_background');
const shot = png(SHOTS + 'iron_hud/darker_corners_day.png');
// the figure and two key pictures, cut out of a real screenshot of this HUD (GUI scale 2)
function cut(x, y, w, h, keep) {
	const d = Buffer.alloc(w * h * 4);
	for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
		const s = ((y + j) * shot.w + x + i) * 4, r = shot.d[s], g = shot.d[s + 1], b = shot.d[s + 2];
		if (keep(r, g, b)) { d.set([r, g, b, 255], (j * w + i) * 4); }
	}
	return { w, h, d };
}
const doll = cut(14, 14, 68, 96, (r, g, b) => r > b + 4 || Math.max(r, g, b) < 30 || Math.min(r, g, b) > 245);
const KX = 602, KY = 354; // the strip's corner in that screenshot
const cell = i => cut(KX + (3 + i * 20) * 2, KY + 6, 32, 32, (r, g, b) => !(r > b + 8 && Math.max(r, g, b) < 62 && g > b) && !(r > 235 && g > 235 && b > 235) && !(r > 230 && g > 140 && b < 30));
const icons = [tex('item/glowstone_dust'), cell(1), tex('item/firework_rocket'), tex('item/firework_rocket'), tex('item/iron_chestplate'), tex('item/ink_sac')];

// ---- a small GuiGraphics
let fb, plain;
let M = [GS, 0, 0, GS, 0, 0], stack = [], A = 1, sc = [0, 0, W, H];
const push = () => stack.push(M.slice()), pop = () => { M = stack.pop(); };
const mul = (a, b, c, d, e, f) => { const m = M; M = [m[0] * a + m[2] * b, m[1] * a + m[3] * b, m[0] * c + m[2] * d, m[1] * c + m[3] * d, m[0] * e + m[2] * f + m[4], m[1] * e + m[3] * f + m[5]]; };
const translate = (x, y) => mul(1, 0, 0, 1, x, y), scale = s => mul(s, 0, 0, s, 0, 0), rotate = deg => { const r = deg * Math.PI / 180, c = Math.cos(r), s = Math.sin(r); mul(c, s, -s, c, 0, 0); };
const X = (x, y) => M[0] * x + M[2] * y + M[4], Y = (x, y) => M[1] * x + M[3] * y + M[5];
function spans(p, f) { // pixel centres inside a convex shape
	let y0 = 1e9, y1 = -1e9; const n = p.length / 2;
	for (let i = 0; i < n; i++) { y0 = Math.min(y0, p[i * 2 + 1]); y1 = Math.max(y1, p[i * 2 + 1]); }
	for (let y = Math.max(sc[1], Math.ceil(y0 - .5)); y < Math.min(sc[3], Math.ceil(y1 - .5)); y++) {
		let a = 1e9, b = -1e9; const c = y + .5;
		for (let i = 0; i < n; i++) {
			const j = (i + 1) % n, ay = p[i * 2 + 1], by = p[j * 2 + 1];
			if ((ay <= c) !== (by <= c)) { const x = p[i * 2] + (c - ay) / (by - ay) * (p[j * 2] - p[i * 2]); a = Math.min(a, x); b = Math.max(b, x); }
		}
		a = Math.max(sc[0], Math.ceil(a - .5)); b = Math.min(sc[2], Math.ceil(b - .5));
		if (b > a) f(y, a, b);
	}
}
function quad(x0, y0, x1, y1, x2, y2, x3, y3, c) {
	const a = (c >>> 24) / 255 * A, r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
	if (a <= 0) return;
	spans([X(x0, y0), Y(x0, y0), X(x1, y1), Y(x1, y1), X(x2, y2), Y(x2, y2), X(x3, y3), Y(x3, y3)], (y, from, to) => {
		for (let i = (y * W + from) * 3, e = (y * W + to) * 3; i < e; i += 3) { fb[i] += (r - fb[i]) * a; fb[i + 1] += (g - fb[i + 1]) * a; fb[i + 2] += (b - fb[i + 2]) * a; }
	});
}
const fill = (x0, y0, x1, y1, c) => x1 > x0 && y1 > y0 && quad(x0, y0, x1, y0, x1, y1, x0, y1, c);
function blit(t, x, y, w, h, u = 0, v = 0, uw = t.w, vh = t.h, tint = 0xFFFFFFFF, least = 0) {
	const det = M[0] * M[3] - M[1] * M[2], tr = (tint >> 16 & 255) / 255, tg = (tint >> 8 & 255) / 255, tb = (tint & 255) / 255, ta = (tint >>> 24) / 255 * A;
	spans([X(x, y), Y(x, y), X(x + w, y), Y(x + w, y), X(x + w, y + h), Y(x + w, y + h), X(x, y + h), Y(x, y + h)], (py, from, to) => {
		for (let px = from; px < to; px++) {
			const dx = px + .5 - M[4], dy = py + .5 - M[5], gx = (M[3] * dx - M[2] * dy) / det, gy = (M[0] * dy - M[1] * dx) / det;
			const tx = Math.min(u + uw - 1, Math.max(u, Math.floor(u + (gx - x) / w * uw))), ty = Math.min(v + vh - 1, Math.max(v, Math.floor(v + (gy - y) / h * vh)));
			const s = (ty * t.w + tx) * 4, a = t.d[s + 3] / 255 * ta, i = (py * W + px) * 3;
			if (a > least) { fb[i] += (t.d[s] * tr - fb[i]) * a; fb[i + 1] += (t.d[s + 1] * tg - fb[i + 1]) * a; fb[i + 2] += (t.d[s + 2] * tb - fb[i + 2]) * a; }
		}
	});
}
const adv = [];
for (let c = 0; c < 256; c++) { let w = 0; for (let i = 0; i < 8; i++) for (let j = 0; j < 8; j++) if (ascii.d[(((c >> 4) * 8 + j) * 128 + (c & 15) * 8 + i) * 4 + 3]) w = i + 1; adv[c] = w + 1; }
adv[32] = 4;
const code = ch => ch === '°' ? 0xF8 : ch === '½' ? 0xAB : ch.charCodeAt(0), width = s => [...s].reduce((w, c) => w + adv[code(c)], 0);
function text(s, x, y, c) {
	const dark = ((c & 0xFCFCFC) >>> 2 | c & 0xFF000000) >>> 0;
	for (const [o, col] of [[1, dark], [0, c]]) { let at = x + o; for (const ch of s) { const k = code(ch); if (k !== 32) blit(ascii, at, y + o, 8, 8, (k & 15) * 8, (k >> 4) * 8, 8, 8, col, 0.1); at += adv[k]; } }
}
const alpha = (c, a) => (Math.round((c >>> 24) * Math.max(0, Math.min(1, a))) << 24 | c & 0xFFFFFF) >>> 0;
const rgba = (a, c) => ((a & 255) << 24 | c) >>> 0;
const CYAN = 0xFF7FE9FF, CYAN_DIM = 0xFF3F8FA8, AMBER = 0xFFFFB347, GOLD = 0xFFFFC24A, TEXT = 0xFFDCE6F5, TEXT_DIM = 0xFF9AA6C0;

// ---- HudFlyIn: the numbers
//#TIMES
const P = { COMPASS: [1.35, .55, 0, 'SPREAD'], DOLL: [1.9, .5, 0, 'RISE'], ROW: [2.1, .45, .12, 'WIPE'], KEY: [2.2, .4, .08, 'POP'], NOTES: [2.4, .35, 0, 'WIPE'], RETICLE: [2.4, .45, 0, 'TURN'] };
const DARK = .08, OUTLINE_FOR = .26, OPENS = .32, OPEN_FOR = .43, RINGS = .72, FOLD = 2.3, FOLD_FOR = .45, RIM = .95, RIM_FOR = .6, SCALES = 1.05, SCALES_OFF = 2.65, PANELS = 1.3, PANEL_FOR = .6, PANEL_NEXT = .2, END = 3.3, BORDERS = .75;
let light = CYAN; const TAU = Math.PI * 2, HALF = Math.PI / 2;
let now = 0, drawing = false, fillUp = 1, rise = 1, tick = 0;
const clamp = t => Math.max(0, Math.min(1, t)), ease = t => 1 - Math.pow(1 - clamp(t), 3.2), smooth = t => { t = clamp(t); return t * t * (3 - 2 * t); }, back = t => { const u = clamp(t) - 1; return 1 + 2.2 * u * u * u + 1.2 * u * u; };
const count = s => !drawing || fillUp >= 1 ? s : s.replace(/\d+/g, m => String(Math.round(+m * fillUp)));
function line(x0, y0, x1, y1, thick, c) {
	const dx = x1 - x0, dy = y1 - y0, len = Math.hypot(dx, dy);
	if (len > .001 && (c >>> 24) > 2) { const nx = -dy / len * thick / 2, ny = dx / len * thick / 2; quad(x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, x0 - nx, y0 - ny, c); }
}
function ring(cx, cy, r, thick, from, span, c) {
	if (!(span > .001 && (c >>> 24) > 2)) return;
	const r0 = Math.max(0, r - thick / 2), r1 = r + thick / 2, n = Math.max(2, Math.ceil(span / (Math.PI / 72)));
	for (let k = 0; k < n; k++) { const a = from + span * k / n, b = from + span * (k + 1) / n; quad(cx + Math.cos(a) * r1, cy + Math.sin(a) * r1, cx + Math.cos(a) * r0, cy + Math.sin(a) * r0, cx + Math.cos(b) * r0, cy + Math.sin(b) * r0, cx + Math.cos(b) * r1, cy + Math.sin(b) * r1, c); }
}
function show(a, draw) { const o = A; A = a; draw(); A = o; }
function scissor(x0, y0, x1, y1, draw) { const o = sc; x0 = Math.floor(x0); y0 = Math.floor(y0); x1 = Math.max(x0, Math.round(x1)); y1 = Math.max(y0, Math.ceil(y1)); sc = [Math.max(o[0], x0 * GS), Math.max(o[1], y0 * GS), Math.min(o[2], x1 * GS), Math.min(o[3], y1 * GS)]; draw(); sc = o; }
function about(x, y, s, turn) { translate(x, y); rotate(turn); scale(s); translate(-x, -y); }
function piece(kind, i, x, y, w, h, draw) {
	const [start, lasts, next, way] = P[kind];
	if (!drawing) return draw();
	const u = (now - start - Math.min(i, 5) * next) / lasts;
	if (u >= 1) return draw();
	if (u <= 0) return;
	const e = ease(u), hx = x + w / 2, hy = y + h / 2;
	push();
	if (way === 'TURN') { about(hx, hy, 1 + 2.4 * (1 - e), 130 * (1 - e)); show(e, draw); }
	else if (way === 'SPREAD') { translate(0, -7 * (1 - e)); const half = sw / 2 * e; scissor(hx - half, 0, hx + half, y + h + 10, () => show(Math.min(1, u * 3), draw)); }
	else if (way === 'RISE') { rise = e; show(Math.min(1, u * 4), draw); }
	else if (way === 'WIPE') { fillUp = smooth((u - .1) / .9); scissor(x - 4, y - 4, x - 4 + (w + 8) * e, y + h + 3, () => show(Math.min(1, .3 + u * 2), draw)); }
	else if (way === 'POP') {
		const b = back(u);
		ring(hx, hy, 13, 1, -HALF, TAU * Math.max(.02, clamp(u * 1.7)), alpha(light, .9 * (1 - u * u)));
		translate(0, 15 * (1 - b)); about(hx, hy, .25 + .75 * b, 0); show(Math.min(1, u * 3), draw);
	}
	pop(); fillUp = rise = 1;
}
const lobe = s => (.3 + .7 * smooth(s / .5)) * (s < .8 ? 1 : Math.sqrt(Math.max(0, 1 - (s - .8) * (s - .8) / .04)));
function lids() {
	if (!drawing) return;
	const dim = .55 * (1 - smooth((now - 1.5) / .9));
	if (dim > .01) fill(0, 0, sw, sh, rgba(Math.floor(255 * dim), 0x020A18));
	if (now >= OPENS + OPEN_FOR) return;
	const p = clamp((now - OPENS) / OPEN_FOR), grow = p * p, cx = sw / 2, cy = sh / 2, wide = sw * .27 * Math.pow(7, grow), high = sh * .085 * Math.pow(24, grow);
	const drawn = smooth((now - DARK) / OUTLINE_FOR), shown = clamp(now / DARK), black = rgba(Math.floor(255 * shown), 0x030509), inside = rgba(Math.floor(255 * shown * (1 - smooth(p / .35))), 0x030509);
	const ln = alpha(light, .95 * (1 - p * p * p)), glow = alpha(light, .22 * drawn * (1 - p)), thick = Math.max(1, sh / 240) * (1 + 3 * grow), steps = 40;
	const q = (...a) => (a[8] >>> 24) > 2 && quad(...a);
	for (const side of [-1, 1]) {
		let px = cx, pt = cy - lobe(0) * high, pb = cy + lobe(0) * high * .9;
		for (let i = 1; i <= steps; i++) {
			const s = Math.sin(i / steps * HALF), x = cx + side * s * wide, tilt = s * s * high * .45, t = cy - lobe(s) * high - tilt, b = cy + lobe(s) * high * .9 - tilt;
			q(px, -1, x, -1, x, Math.max(-1, t), px, Math.max(-1, pt), black);
			q(px, Math.min(sh + 1, pb), x, Math.min(sh + 1, b), x, sh + 1, px, sh + 1, black);
			if (p < .35) q(px, pt, x, t, x, b, px, pb, inside);
			if (i <= steps * drawn) { q(px, pt, x, t, x, b, px, pb, glow); line(px, pt, x, t, thick, ln); line(px, pb, x, b, thick, ln); }
			px = x; pt = t; pb = b;
		}
		const edge = side < 0 ? 0 : sw;
		if (side < 0 ? px > 0 : px < sw) q(px, -1, edge, -1, edge, sh + 1, px, sh + 1, black);
	}
}
function rings() {
	const fold = smooth((now - FOLD) / FOLD_FOR);
	if (fold >= 1) return;
	const cx = sw / 2, cy = sh / 2, unit = Math.min(sw, sh) / 240 * (1 - .68 * fold), a = 1 - fold * fold, spin = now * .7 + fold * 2;
	for (let q = 2; q >= 0; q--) {
		const ghost = q === 0 ? 1 : .28 / q, bk = q * .035;
		let t = (now - bk - .78) / .65;
		if (t > 0 && (q === 0 || t < 1)) {
			const e = back(t), r = unit * Math.pow(7, 1 - e), c = a * ghost * clamp(t * 5);
			ring(cx, cy, 17 * r, .9 * unit, 0, TAU, alpha(light, .8 * c));
			for (let i = 0; i < 4; i++) ring(cx, cy, 13 * r, 2.4 * unit, i * HALF - .09 + (1 - e) * 2, .18, alpha(0xFFFFFFFF, .9 * c));
		}
		for (let i = 0; i < 6; i++) {
			t = (now - bk - RINGS - i * .05) / .65;
			if (t > 0 && (q === 0 || t < 1)) { const e = back(t), r = unit * Math.pow(8, 1 - e), b = i % 3 === 0, c = a * ghost * clamp(t * 5); if (b && q === 0) ring(cx, cy, 30 * r, 11 * unit * (1 + 2 * (1 - e)), i * TAU / 6 - spin - (1 - e) * 2.6 - .06, .92, alpha(light, .18 * c)); ring(cx, cy, (b ? 30 : 31) * r, (b ? 5 : 2.2) * unit * (1 + 2 * (1 - e)), i * TAU / 6 - spin - (1 - e) * 2.6, .8, alpha(light, (b ? .85 : .6) * c)); }
		}
		t = (now - bk - 1.05) / .8;
		if (t > 0 && (q === 0 || t < 1)) {
			const e = back(t), r = unit * Math.pow(3, 1 - e), at = -.9 - (1 - e) * 4.2 + spin * .6, c = a * ghost * clamp(t * 5);
			if (q === 0) ring(cx, cy, 49 * r, 12 * unit, at - .04, 1.23, alpha(light, .18 * c));
			ring(cx, cy, 49 * r, 5 * unit, at, 1.15, alpha(light, .8 * c));
			ring(cx, cy, 49 * r, unit, at - 3.4 * e * (1 - fold), 3.4 * e * (1 - fold), alpha(light, .6 * c));
		}
	}
	const marks = Math.floor(60 * smooth((now - .95) / .55));
	for (let i = 0; i < marks; i++) { const f = i % 5 === 0; ring(cx, cy, 23.5 * unit, (f ? 4 : 2) * unit, i * TAU / 60 - HALF + spin * .35, .028, alpha(light, (f ? .9 : .5) * a)); }
	const out = ease((now - 1.1) / .35);
	if (out > 0 && a > .15) {
		const lx = cx + 40 * unit, ly = cy + 40 * unit, ex = lx + 10 * unit * out, ey = ly + 10 * unit * out, th = Math.max(.7, unit * .7);
		line(lx, ly, ex, ey, th, alpha(light, .7 * a)); line(ex, ey, ex + 26 * unit * out, ey, th, alpha(light, .7 * a));
		if (out >= 1) text(Math.round(100 * smooth((now - 1.2) / 1.1)) + '%', Math.round(ex + 3), Math.round(ey - 10), alpha(light, a));
	}
}
function scales() {
	if (now < SCALES) return;
	const top = sh * .42, step = sh * .38 / 20, inn = Math.max(14, sw * .045), small = Math.ceil(GS / 2) / GS;
	for (const side of [-1, 1]) {
		const x = side < 0 ? inn : sw - inn;
		for (let i = 0; i <= 20; i++) {
			const off = Math.abs(i - 10), on = now > SCALES + off * .03 ? back((now - SCALES - off * .03) / .22) : 0, away = ease((now - SCALES_OFF - (10 - off) * .02) / .25), five = i % 5 === 0;
			const len = (five ? 9 : 4.5) * on * (1 - away), y = top + i * step;
			if (len >= .3) quad(x, y, x - side * len, y, x - side * len, y + 1, x, y + 1, alpha(five ? 0xFFFFFFFF : light, (five ? .85 : .65) * (1 - away)));
		}
		const there = smooth((now - SCALES - .15) / .9), fade = clamp((now - SCALES) / .2) * (1 - clamp((now - SCALES_OFF) / .25)), y = top + step * (side < 0 ? 20 - 10 * there : 10 * there) + .5, px = x + side * 3;
		quad(px, y, px + side * 5, y - 3, px + side * 5, y + 3, px, y, alpha(light, .9 * fade));
		if (fade > .15) for (let i = 0; i <= 20; i += 5) {
			if (now < SCALES + Math.abs(i - 10) * .03 + .15 || i === 10) continue;
			const s = String(side < 0 ? 87 + (10 - i) * 5 : (10 - i) * 9);
			push(); translate(side < 0 ? x + 12 : x - 12 - width(s) * small, top + i * step - 3.5 * small); scale(small); text(s, 0, 0, alpha(light, .8 * fade)); pop();
		}
	}
}
function panel(i, x, y, w, h, accent, wash) {
	const u = (now - PANELS - i * PANEL_NEXT) / PANEL_FOR;
	if (!drawing) return BORDERS > 0 && frame(x, y, w, h, 0, BORDERS, accent, 0, 0, true);
	if (u <= 0) return;
	const a = 1 + (BORDERS - 1) * smooth((u - 1.6) / .6);
	if (u >= 1 && wash) fill(x, y, x + w, y + h, wash);
	for (let q = u < 1 ? 3 : 0; q >= 0 && a > .01; q--) { const v = u - q * .07; if (v > 0) frame(x, y, w, h, 1 - back(v), (q === 0 ? 1 : .22 / q) * a * clamp(v * 2.5), accent, q === 0 && u < 1 ? wash : 0, clamp((1.35 - u) / .3), q === 0); }
}
function frame(x, y, w, h, k, a, accent, wash, blank, whole) {
	x += .5; y += .5; w -= 1; h -= 1;
	const cx = sw / 2, cy = sh / 2, hx = x + w / 2, hy = y + h / 2, near = Math.pow(3.2, k), out = 1 - (k < 0 ? .3 : .9) * k, yaw = (hx < cx ? -1 : 1) * 1.25 * k, eye = sw * .7;
	const bx = cx + (hx - cx) * out, by = cy + (hy - cy) * out, cos = Math.cos(yaw), sin = Math.sin(yaw);
	const spot = (across, down) => { const dx = across * w / 2, s = near * eye / Math.max(eye * .3, eye - dx * sin * near); return [bx + dx * cos * s, by + down * h / 2 * s]; };
	const c = [spot(-1, -1), spot(1, -1), spot(1, 1), spot(-1, 1)], thick = Math.min(2, .5 + .5 * near);
	if (wash) quad(...c.flat(), alpha(wash, a));
	for (let i = 0; i < 4; i++) {
		const p = c[i], n = c[(i + 1) % 4], dx = n[0] - p[0], dy = n[1] - p[1];
		line(p[0], p[1], n[0], n[1], thick, alpha(accent, .45 * a));
		if (whole) { line(p[0], p[1], p[0] + dx * .16, p[1] + dy * .16, thick * 1.8, alpha(accent, .95 * a)); line(n[0], n[1], n[0] - dx * .16, n[1] - dy * .16, thick * 1.8, alpha(accent, .95 * a)); }
	}
	if (whole && blank > 0) for (let i = 0; i < 4; i++) { const d = -.6 + i * .4, p = spot(-.8, d), n = spot(i % 2 === 0 ? .55 : .1, d); line(p[0], p[1], n[0], n[1], thick, alpha(accent, .3 * a * blank)); }
}

// ---- the HUD itself
function visorArcs() {
	const grown = drawing ? ease((now - RIM) / RIM_FOR) : 1;
	if (grown <= 0) return;
	const cx = sw / 2, cy = sh / 2, rim = CYAN, topE = Math.max(14, Math.floor(sh / 7)), botE = Math.max(12, Math.floor(sh / 8));
	for (let x = 0; x < sw; x += 2) {
		const t = Math.abs((x + 1 - cx) / cx);
		const on = drawing ? clamp((grown * 1.2 - t) / .2) : 1;
		if (on <= 0) continue;
		const k = Math.pow(Math.min(1, t), 2.4), dT = Math.round(2 + (topE - 2) * k), dB = Math.round(1 + (botE - 1) * k), band = rgba(Math.round(255 * (.25 + .5 * k) * on), 0x020A12), ra = (.2 + .5 * k) * on;
		fill(x, 0, x + 2, dT, band); fill(x, sh - dB, x + 2, sh, band);
		fill(x, dT, x + 2, dT + 1, alpha(rim, ra)); fill(x, sh - dB - 1, x + 2, sh - dB, alpha(rim, ra * .8));
	}
	const bow = Math.max(4, Math.floor(sw / 80));
	for (let y = 0; y < sh; y += 2) {
		const t = (y + 1 - cy) / cy;
		const on = drawing ? clamp((grown * 1.2 - Math.abs(t)) / .2) : 1;
		const x = 3 + Math.round(bow * (1 - t * t)), c = alpha(rim, .42 * on * (1 - t * t * t * t)), c2 = alpha(rim, .16 * on * (1 - t * t));
		fill(x, y, x + 1, y + 2, c); fill(sw - 1 - x, y, sw - x, y + 2, c); fill(x + 3, y, x + 4, y + 2, c2); fill(sw - 4 - x, y, sw - 3 - x, y + 2, c2);
	}
}
function reticle() {
	const cx = sw / 2, cy = sh / 2, c = 0x6637C6E8, ix = Math.round(cx), iy = Math.round(cy);
	for (let k = 0; k < 4; k++) ring(cx, cy, 9.5, 1, Math.PI / 4 + k * HALF - .38, .76, c);
	fill(ix - 16, iy, ix - 12, iy + 1, c); fill(ix + 13, iy, ix + 17, iy + 1, c);
}
let hdg = ['HDG ', '0° N'], hdgW = width(hdg.join('')), half = hdgW - Math.floor(hdgW / 2) + 14; // (this screen has no room for the coordinates beside it, as in the game)
function telemetry() {
	const cx = Math.floor(sw / 2), top = 3;
	for (let x = -half; x <= half; x++) { const t = x / half, y = top + 11 + Math.round(7 * t * t), a = 1 - Math.abs(t * t * t); fill(cx + x, y + 1, cx + x + 1, y + 2, alpha(0xFF000000, .25 * a)); fill(cx + x, y, cx + x + 1, y + 1, alpha(CYAN, .8 * a)); }
	for (let k = -4; k <= 4; k++) if (k) { const tx = cx + Math.trunc(k * half / 5), t = (tx - cx) / half, ty = top + 11 + Math.round(7 * t * t); fill(tx, ty + 1, tx + 1, ty + 3, alpha(CYAN, .5 * (1 - Math.abs(t)))); }
	fill(cx, top + 12, cx + 1, top + 16, alpha(GOLD, .9));
	const x = cx - Math.floor(hdgW / 2);
	fill(x - 3, top - 1, x + hdgW + 3, top + 9, 0x50020A12); text(hdg[0], x, top, CYAN); text(hdg[1], x + width(hdg[0]), top, 0xFFFFFFFF);
}
function bar(x, y, w, frac, c) {
	const part = (t, to) => { for (let i = 0; i < to;) { const end = i >= w - 2, u = end ? 182 - (w - i) : i, n = end ? to - i : Math.min(Math.min(to, w - 2) - i, 180 - u); blit(t, x + i, y, n, 5, u, 0, n, 5); i += n; } };
	part(bars[c][0], w); part(bars[c][1], Math.round(w * clamp(frac)));
}
function brackets(x, y, w, h, n, c) { fill(x, y, x + n, y + 1, c); fill(x, y, x + 1, y + n, c); fill(x + w - n, y, x + w, y + 1, c); fill(x + w - 1, y, x + w, y + n, c); fill(x, y + h - 1, x + n, y + h, c); fill(x, y + h - n, x + 1, y + h, c); fill(x + w - n, y + h - 1, x + w, y + h, c); fill(x + w - 1, y + h - n, x + w, y + h, c); }
function topLeft() {
	const x0 = 6, y0 = 6, dw = 36, dh = 54, ix = x0 + dw + 6, right = Math.min(Math.floor(sw / 2) - 12, Math.floor(sw / 2) - half - 6), barW = 72, infoW = right - ix, rowsTop = y0 + 2, blockH = Math.max(dh, 2 + 2 + 42 + 18 + 2), bg = 0x48020A12;
	if (!drawing) fill(ix - 3, rowsTop, ix + infoW + 3, y0 + blockH, bg);
	{ panel(0, x0, y0, dw, dh, CYAN, 0); panel(1, ix - 3, rowsTop, infoW + 6, y0 + blockH - rowsTop, CYAN, bg); }
	piece('DOLL', 0, x0, y0, dw, dh, () => {
		fill(x0, y0, x0 + dw, y0 + dh, alpha(CYAN_DIM, .22));
		for (let y = y0 + 2; y < y0 + dh - 1; y += 3) fill(x0 + 1, y, x0 + dw - 1, y + 1, alpha(CYAN, .06));
		const sweep = y0 + 1 + Math.floor((tick % 60) * (dh - 3) / 60); fill(x0 + 1, sweep, x0 + dw - 1, sweep + 1, alpha(CYAN, .22));
		const fy = y0 + dh - 5; fill(x0 + 6, fy, x0 + dw - 6, fy + 1, alpha(CYAN, .45)); fill(x0 + 10, fy + 1, x0 + dw - 10, fy + 2, alpha(CYAN, .25));
		const o = alpha(CYAN_DIM, .45); fill(x0, y0, x0 + dw, y0 + 1, o); fill(x0, y0 + dh - 1, x0 + dw, y0 + dh, o); fill(x0, y0 + 1, x0 + 1, y0 + dh - 1, o); fill(x0 + dw - 1, y0 + 1, x0 + dw, y0 + dh - 1, o);
		brackets(x0, y0, dw, dh, 5, alpha(CYAN, .9));
		const d = () => A >= .3 && blit(doll, x0 + 1, y0 + 1, 34, 48);
		rise >= 1 ? d() : scissor(x0, y0 + dh * (1 - rise), x0 + dw, y0 + dh, d);
	});
	[['Integrity', '58%', 'blue', CYAN, .58], ['Reactor', '64%', 'yellow', GOLD, .64]].forEach((r, i) => {
		const y = rowsTop + 2 + i * 21;
		piece('ROW', i, ix, y, infoW, 21, () => { bar(ix, y + 1, barW, (drawing ? fillUp : 1) * r[4], r[2]); text(r[0], ix, y + 8, TEXT); text(' (' + count(r[1]) + ')', ix + width(r[0]), y + 8, r[3]); });
	});
	const ny = rowsTop + 2 + 42;
	piece('NOTES', 0, ix, ny, infoW, 18, () => { text('Hull 638/1100', ix, ny, TEXT_DIM); text('Power 768/1200', ix, ny + 9, TEXT_DIM); });
}
function keys() {
	const x = sw - 4 - 122, y = sh - 41 - 22;
	for (let i = 0; i < 6; i++) {
		const cx = x + 3 + i * 20, cy = y + 3;
		piece('KEY', i, cx - 2, y, 20, 22, () => {
			const a = i === 0 ? 0 : 1 + i * 20, b = 1 + (i + 1) * 20;
			blit(hotbar, x + a, y, b - a, 22, a, 0, b - a, 22); if (i === 5) blit(hotbar, x + b, y, 1, 22, 181, 0, 1, 22);
			if (A >= .3) blit(icons[i], cx, cy, 16, 16);
			text('RGZXCV'[i], cx - 1, cy - 1, 0xFFFFFFFF);
			if (i === 5) { const word = icons.word || 'OIL', s = Math.min(.6, 16 / width(word)); push(); translate(cx + 8, cy + 11); scale(s); text(word, -Math.floor(width(word) / 2), 0, 0xFFFFAA00); pop(); }
		});
	}
}
function vanilla() { // the game's own: always there
	const cx = Math.floor(sw / 2), hx = cx - 91;
	blit(hotbar, hx, sh - 22, 182, 22); blit(sel, hx - 1, sh - 23, 24, 23); blit(xp, hx, sh - 29, 182, 5);
	for (let i = 0; i < 10; i++) { blit(armour, hx + i * 8, sh - 49, 9, 9); blit(heart[0], hx + i * 8, sh - 39, 9, 9); blit(heart[1], hx + i * 8, sh - 39, 9, 9); blit(food[0], cx + 91 - i * 8 - 9, sh - 39, 9, 9); blit(food[1], cx + 91 - i * 8 - 9, sh - 39, 9, 9); }
	const x0 = Math.floor((sw - 15) / 2), y0 = Math.floor((sh - 15) / 2);
	for (let y = 0; y < 15; y++) for (let x = 0; x < 15; x++) if (cross.d[(y * 15 + x) * 4 + 3]) for (let j = 0; j < GS; j++) for (let i = 0; i < GS; i++) { const p = (((y0 + y) * GS + j) * W + (x0 + x) * GS + i) * 3; for (let k = 0; k < 3; k++) fb[p + k] = 255 - plain[p + k]; }
}

// ---- a new picture
function setup(w, h, gs) { W = w; H = h; GS = gs; sw = Math.ceil(w / gs); sh = Math.ceil(h / gs); fb = new Float32Array(w * h * 3); plain = new Float32Array(w * h * 3); M = [gs, 0, 0, gs, 0, 0]; stack = []; A = 1; sc = [0, 0, w, h]; now = 99; drawing = false; fillUp = rise = 1; }
function background(t, ch = 4) { for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { const s = (Math.floor(y * t.h / H) * t.w + Math.floor(x * t.w / W)) * ch, i = (y * W + x) * 3; plain[i] = t.d[s]; plain[i + 1] = t.d[s + 1]; plain[i + 2] = t.d[s + 2]; } fb.set(plain); }
function bytes() { const b = Buffer.alloc(W * H * 3); for (let i = 0; i < b.length; i++) b[i] = Math.max(0, Math.min(255, fb[i] + .5)); return b; }
function save(f, b = bytes(), w = W, h = H) { // a PNG written here (no ffmpeg: it cut the last rows off a big piped picture)
	const z = require('zlib'), rows = Buffer.alloc((w * 3 + 1) * h); for (let y = 0; y < h; y++) b.copy(rows, y * (w * 3 + 1) + 1, y * w * 3, (y + 1) * w * 3);
	const part = (n, d) => { const t = Buffer.concat([Buffer.from(n), d]), l = Buffer.alloc(4), c = Buffer.alloc(4); l.writeUInt32BE(d.length); c.writeUInt32BE(z.crc32(t)); return Buffer.concat([l, t, c]); }, hd = Buffer.alloc(13);
	hd.writeUInt32BE(w, 0); hd.writeUInt32BE(h, 4); hd[8] = 8; hd[9] = 2; fs.writeFileSync(f, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), part('IHDR', hd), part('IDAT', z.deflateSync(rows, { level: 6 })), part('IEND', Buffer.alloc(0))]));
}
const raw = () => ['-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', W + 'x' + H];
function today() { visorArcs(); reticle(); telemetry(); topLeft(); keys(); }
const G = { fs, path, spawn, execFileSync, FF, MC, MOD, SHOTS, png, tex, hud, bars, cross, hotbar, sel, heart, food, armour, xp, icons, doll, setup, background, bytes, save, raw, today, visorArcs, keys, push, pop, translate, scale, rotate, about, quad, fill, blit, text, width, alpha, rgba, line, ring, show, scissor, piece, lids, rings, scales, panel, frame, bar, brackets, reticle, clamp, ease, smooth, back, count, CYAN, CYAN_DIM, AMBER, GOLD, TEXT, TEXT_DIM, TAU, HALF, P };
for (const [k, get, set] of [['W', () => W], ['H', () => H], ['GS', () => GS], ['sw', () => sw], ['sh', () => sh], ['fb', () => fb], ['plain', () => plain], ['A', () => A], ['fillUp', () => fillUp], ['rise', () => rise], ['now', () => now, v => now = v], ['drawing', () => drawing, v => drawing = v], ['light', () => light, v => light = v], ['tick', () => tick, v => tick = v]]) Object.defineProperty(G, k, { get, set });
module.exports = G;
