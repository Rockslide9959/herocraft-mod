// The second round: today's HUD (master, v0.18.12) with new pieces. Same frames, bars, visor and keys; a damage figure in place of the paper doll, and the extra
// information in two arrangements: 1 "Corners" (on the visor's lower corners), 2 "Heading" (under the heading and lower left). All numbers are GUI pixels.
const L = require('./layouts.js'), R = require('./raster.js'), { G } = L, { fill, text, width, blit, alpha, CYAN, CYAN_DIM, GOLD, TEXT, TEXT_DIM, clamp, smooth } = G;
const RED = 0xFFFF5548, ORANGE = 0xFFFF9838, YELLOW = 0xFFFFDC50, AMBER = 0xFFFFB347, AMBER_DIM = 0xFFA8743A, BG = 0x48020A12, CHIP = 0x50020A12;
G.P.PILL = [2.45, .3, .06, 'WIPE']; G.P.SPOT = [2.2, .45, .12, 'WIPE'];
const mix = (a, b, k) => { k = clamp(k); const f = s => Math.round((a >> s & 255) + ((b >> s & 255) - (a >> s & 255)) * k) << s; return (0xFF000000 | f(16) | f(8) | f(0)) >>> 0; };
const condition = (v, fine) => v < .34 ? RED : v < .6 ? ORANGE : v < .85 ? YELLOW : fine;
const skins = {}, skin = id => skins[id] || (skins[id] = G.png(G.MOD + 'armor/' + id + '.png'));
const pct = v => Math.round(v * 100) + '%';

// ======================================================================== the figure: 0 head, 1 chest, 2 left arm, 3 right arm, 4 left leg, 5 right leg (it faces you: its left is on the right)
// ---- "Hologram": the worn suit itself, turned as the paper doll is, made of light
const solids = {};
function boxes(id) {
	if (solids[id]) return solids[id];
	const t = skin(id), tex = { W: t.w, H: t.h, px: t.d }, out = [], turn = -28 * Math.PI / 180, c = Math.cos(turn), s = Math.sin(turn), rot = v => [v[0] * c + v[2] * s, v[1], -v[0] * s + v[2] * c];
	const add = (part, [x0, y0, z0, x1, y1, z1], u, v, grow, w, h, d) => {
		const m = [(x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2], X = (x1 - x0) / 2 + grow, Y = (y1 - y0) / 2 + grow, Z = (z1 - z0) / 2 + grow, D = [0, -1, 0];
		const f = (o, n, U, V, hu, hv, x, y, ww, hh) => out.push({ c: rot(m.map((q, i) => q + o[i])), n: rot(n), U: rot(U), V: rot(V), hu, hv, tex, x, y, w: ww, h: hh, part });
		f([0, 0, -Z], [0, 0, -1], [-1, 0, 0], D, X, Y, u + d, v + d, w, h); f([X, 0, 0], [1, 0, 0], [0, 0, -1], D, Z, Y, u, v + d, d, h); f([-X, 0, 0], [-1, 0, 0], [0, 0, 1], D, Z, Y, u + d + w, v + d, d, h);
		f([0, Y, 0], [0, 1, 0], [-1, 0, 0], [0, 0, -1], X, Z, u + d, v, w, d);
	};
	for (const [g, hu, bv, rv, lu, lv, lu2] of [[.02, 0, 16, 16, 32, 48, 16], [.3, 32, 32, 32, 48, 48, 0]]) {
		add(0, [-4, 24, -4, 4, 32, 4], hu, 0, g, 8, 8, 8); add(1, [-4, 12, -2, 4, 24, 2], 16, bv, g, 8, 12, 4);
		add(3, [4, 12, -2, 8, 24, 2], 40, rv, g, 4, 12, 4); add(2, [-8, 12, -2, -4, 24, 2], lu, lv, g, 4, 12, 4);
		add(5, [0, 0, -2, 4, 12, 2], 0, rv, g, 4, 12, 4); add(4, [-4, 0, -2, 0, 12, 2], lu2, 48, g, 4, 12, 4);
	}
	const t2 = skin(id); if (t2.w === 64 && t2.d[(8 * 64 + 40) * 4 + 3] < 128) out.push({ c: rot([0, 28, -4.4]), n: rot([0, 0, -1]), U: rot([-1, 0, 0]), V: [0, -1, 0], hu: 4.3, hv: 4.3, tex, x: 56, y: 0, w: 8, h: 8, part: 0 }); // the faceplate lies apart in these sheets
	return solids[id] = out;
}
const shots = {};
function hologram(S, x, y, w, h, fine) {
	const gs = G.GS, pw = Math.round(w * gs), ph = Math.round(h * gs), key = S.suit + pw + 'x' + ph, faces = boxes(S.suit);
	const im = shots[key] || (shots[key] = (() => { const im = R.image(pw, ph, () => [0, 0, 0]); im.ids = new Int32Array(pw * ph); R.raster(im, R.camera({ yaw: 0, pitch: 7, at: [0, 15.6, 0], scale: ph / 35.5 }), faces); return im; })());
	const at = (i, j) => i < 0 || j < 0 || i >= pw || j >= ph ? 0 : im.ids[j * pw + i], part = k => k ? faces[k - 1].part : -1, px = 1 / gs;
	x = Math.round(x * gs) / gs; y = Math.round(y * gs) / gs;
	for (let j = -1; j <= ph; j++) for (let i = -1; i <= pw; i++) {
		const p = part(at(i, j)), X = x + i * px, Y = y + j * px;
		if (p < 0) { const n = [at(i - 1, j), at(i + 1, j), at(i, j - 1), at(i, j + 1)].find(k => k); if (n) fill(X, Y, X + px, Y + px, alpha(condition(S.parts[part(n)], fine), .55)); continue; }
		const o = (j * pw + i) * 3, l = (.4 * im.px[o] + .45 * im.px[o + 1] + .15 * im.px[o + 2]) / 255, col = condition(S.parts[p], fine), hurt = S.parts[p] < .85;
		let c = mix(mix(0xFF06202E, col, (hurt ? .42 : .26) + 1.0 * l), 0xFFFFFFFF, l > .8 ? .7 : 0);
		if (part(at(i, j + 1)) !== p && part(at(i, j + 1)) >= 0 || part(at(i + 1, j)) !== p && part(at(i + 1, j)) >= 0) c = mix(c, 0xFF020A12, .65);
		if (Math.floor(Y * 1) % 2) c = mix(c, 0xFF020A12, .09);
		if (S.flash && S.flash[p]) c = mix(c, 0xFFFFFFFF, S.flash[p]);
		fill(X, Y, X + px, Y + px, c);
	}
}
// ---- the house figure of the Hulkbuster's HUD (BodyFigure.java), bigger
const SHADE = ['....hhhhhhhl....', '....hl.....s....', '....hl.....s....', '....dddddddd....', '....dooddood....', '....hl.....s....', '....l.dddd.s....', '....l......s....', 'hhhlhlllll.shhhl', 'hl.shldood.shl.s', 'hl.sl.owwo.shl.s', 'l..sl.owwo.sl..s', 'sssshldood.sssss', 'hlldsssssssshlld', 'l..dhl.ss..sl..d', 'l..dl..ss..sl..d', 'l..dl..ss..sl..d', 'l..dssssssssl..d', 'ddddhlllll.sdddd', 'loodddddddddlood', '....hl.dhl.s....', '....hl.dhl.s....', '....l..dl..s....', '....l..dl..s....', '....dddddddd....', '....hhldhhls....', '....l..dl..s....', '....dddddddd....', '....hl.dhl.s....', '....l..dl..s....', '....l..dl..s....', '....sssdssss....'];
const partAt = (x, y) => x < 0 || x > 15 || y < 0 || y > 31 ? -1 : y < 8 ? x < 4 || x > 11 ? -1 : 0 : y < 20 ? x < 4 ? 3 : x > 11 ? 2 : 1 : x < 4 || x > 11 ? -1 : x < 8 ? 5 : 4;
const cellSize = () => Math.max(1, Math.round(1.4 * G.GS)) / G.GS, BOXES = [[4, 0, 8, 8], [4, 8, 8, 12], [12, 8, 4, 12], [0, 8, 4, 12], [8, 20, 4, 12], [4, 20, 4, 12]];
function plates(S, x, y, k, fine) {
	for (let j = -1; j <= 32; j++) for (let i = -1; i <= 16; i++) {
		const p = partAt(i, j); let c;
		if (p < 0) { if ([partAt(i - 1, j), partAt(i + 1, j), partAt(i, j - 1), partAt(i, j + 1)].every(q => q < 0)) continue; c = 0xE0061220; } else {
			const gone = S.broken && S.broken.includes(p), b = gone ? 0xFF6A1616 : condition(S.parts[p], fine), s = SHADE[j][i], D = 0xFF000810;
			c = s === 'h' ? mix(b, 0xFFFFFFFF, .46) : s === 'l' ? mix(b, 0xFFFFFFFF, .18) : s === 's' ? mix(b, D, .26) : s === 'd' ? mix(b, D, .58) : s === 'o' ? gone ? mix(b, D, .7) : 0xFFDFFAFF : s === 'w' ? gone ? mix(b, D, .7) : 0xFFFFFFFF : b;
			if (j & 1) c = mix(c, D, .07); if (S.flash && S.flash[p]) c = mix(c, 0xFFFFFFFF, S.flash[p]);
		}
		fill(x + i * k, y + j * k, x + (i + 1) * k, y + (j + 1) * k, c);
	}
	for (const p of S.broken || []) { const [bx, by, w, h] = BOXES[p], n = w === 4 ? 4 : 6, cx = bx + (w - n) / 2, cy = by + (p === 1 ? 1 : (h - n) / 2); for (let q = 0; q < n; q++) for (const u of [q, n - 1 - q]) fill(x + (cx + u) * k, y + (cy + q) * k, x + (cx + u + 1) * k, y + (cy + q + 1) * k, 0xFFFF5555); }
}
// ---- "Blueprint": only lines, and each part is as full as it is whole
function blueprint(S, x, y, k, fine) {
	BOXES.forEach(([bx, by, w, h], p) => {
		const c = condition(S.parts[p], fine), v = S.parts[p], X = x + bx * k, Y = y + by * k, W = w * k, H = h * k, px = Math.max(1, Math.round(G.GS / 2)) / G.GS, g = px;
		fill(X + g, Y + g, X + W - g, Y + H - g, 0x90020A12); fill(X + g, Y + g + (H - 2 * g) * (1 - v), X + W - g, Y + H - g, alpha(c, .42));
		if (v < .99) fill(X + g, Y + g + (H - 2 * g) * (1 - v), X + W - g, Y + g + (H - 2 * g) * (1 - v) + px, alpha(c, .95));
		for (const [a, b, d, e] of [[0, 0, W - g, px], [0, H - g - px, W - g, H - g], [0, 0, px, H - g], [W - g - px, 0, W - g, H - g]]) fill(X + a + g / 2, Y + b + g / 2, X + d + g / 2, Y + e + g / 2, c);
		const seam = (a, b, d, e) => fill(X + a * k, Y + b * k, X + d * k, Y + e * k, alpha(c, .6)), t = px / k;
		if (p === 0) { fill(X + 1.5 * k, Y + 4 * k, X + 3.2 * k, Y + 5 * k, 0xFFEFFFFF); fill(X + 4.8 * k, Y + 4 * k, X + 6.5 * k, Y + 5 * k, 0xFFEFFFFF); seam(2, 6.4, 6, 6.4 + t); }
		else if (p === 1) { G.ring(X + 4 * k, Y + 3.6 * k, 1.5 * k, px, 0, G.TAU, 0xFFEFFFFF); seam(1, 7, 7, 7 + t); seam(2, 9, 6, 9 + t); } else if (p < 4) seam(.6, 5, 3.4, 5 + t); else seam(.6, 5, 3.4, 5 + t);
		if (S.flash && S.flash[p]) fill(X, Y, X + W, Y + H, alpha(0xFFFFFFFF, S.flash[p] * .8));
	});
}
const FIGURES = { Hologram: 0, Plates: 1, Blueprint: 2 };
function figure(S, x0, y0, which) { // in the 36 x 54 frame of today
	const fine = S.retro ? 0xFFD6D2C6 : CYAN, k = cellSize(), solid = S.retro ? fine : 0xFF3FA9FF;
	if (which === 'Hologram') hologram(S, x0 + 1, y0 + 2, 34, 48, fine); else (which === 'Plates' ? plates : blueprint)(S, x0 + 18 - 8 * k, y0 + 50 - 32 * k, k, which === 'Plates' ? solid : fine);
}

// ======================================================================== today's pieces

let S0;
function plan(S, spd) { return fit(S, spd, 92) || (spd ? null : fit(S, spd, 48)); } // new: if there's no room beside one-line bars, the bars stack and the heading stays
function fit(S, spd, lead) { // IronManUiLayout.visorStripPlan; spd: is the speed in the strip (today)
	const sw = G.sw, xyz = ['X ' + S.x + '  Y ' + Math.round(S.height) + '  Z ' + S.z, 'X' + S.x + ' Y' + Math.round(S.height) + ' Z' + S.z], hdg = 'HDG ' + S.heading, sp = 'SPD ' + Math.round(S.speed), textW = wideW(S, spd), hw = spd ? width(hdg) : width('HDG 359° NW'), keep = lead + textW + 6, maxW = Math.min(Math.max(120, Math.min(320, sw - 2 * 108)), sw - 2 * keep - 28), g = 14;
	if (hw > maxW) return null;
	for (const t of spd ? [[0, 1, 1], [0, 1, 0], [1, 1, 0], [1, 0, 0], [-1, 0, 0]] : [[0, 0, 1], [0, 0, 0], [1, 0, 0], [-1, 0, 0]]) {
		const l = t[0] < 0 ? 0 : width(xyz[t[0]]) + g, r = (t[1] ? g + width(sp) : 0) + (t[2] ? g + width(S.clock) : 0), h = hw, side = Math.max(l, r), segs = [...(t[0] < 0 ? [] : [xyz[t[0]]]), hdg, ...(t[1] ? [sp] : []), ...(t[2] ? [S.clock] : [])];
		if (h + 2 * side <= maxW) return { segs, start: -Math.floor(width(hdg) / 2) - l, half: h - Math.floor(h / 2) + side + 14 };
		if (l + h + r <= maxW) return { segs, start: -Math.floor((l + h + r) / 2), half: l + h + r - Math.floor((l + h + r) / 2) + 14 };
	}
	return null;
}
const rowsOf = (S, old) => [[S.nano ? 'Nanites' : 'Integrity', S.armour, S.armour < .3 ? RED : S.retro || S.armour < .6 ? AMBER : CYAN], [old ? 'Reactor' : 'Power', S.power, S.power < .2 ? RED : GOLD], ...(S.extra || [])];
const wideW = (S, old) => Math.max(...rowsOf(S, old).map(r => width(r[0] + ' (' + (old ? pct(r[1]) : '100%') + ')'))); // new: always room for 100%, so the box never changes its width
const arcTop = S => S.bosses && S.bosses.length ? Math.min(19 * S.bosses.length + 2, Math.floor(G.sh / 3)) : 3;
function words(s, x, y) { // a label in cyan, its numbers bright, on the strip's soft backing
	fill(x - 3, y - 1, x + width(s) + 3, y + 9, CHIP); let at = x; for (const w of s.match(/[A-Z]{1,3}(?=[ -]?[\d-])|[^A-Z]+|[A-Z]/g) || [s]) { text(w, at, y, /^(HDG|SPD|X|Y|Z)$/.test(w) ? CYAN : 0xFFFFFFFF); at += width(w); }
}
function strip(S, p) {
	const cx = Math.floor(G.sw / 2), top = arcTop(S), half = p.half;
	G.piece('COMPASS', 0, G.sw / 2 - 60, top, 120, 18, () => {
		for (let x = -half; x <= half; x++) { const t = x / half, y = top + 11 + Math.round(7 * t * t), a = 1 - Math.abs(t * t * t); fill(cx + x, y + 1, cx + x + 1, y + 2, alpha(0xFF000000, .25 * a)); fill(cx + x, y, cx + x + 1, y + 1, alpha(CYAN, .8 * a)); }
		for (let k = -4; k <= 4; k++) if (k) { const tx = cx + Math.trunc(k * half / 5), t = (tx - cx) / half, ty = top + 11 + Math.round(7 * t * t); fill(tx, ty + 1, tx + 1, ty + 3, alpha(CYAN, .5 * (1 - Math.abs(t)))); }
		fill(cx, top + 12, cx + 1, top + 16, alpha(GOLD, .9));
		let x = cx + p.start; for (const s of p.segs) { const w = width(s), t = (x + w / 2 - cx) / half; words(s, x, top + Math.round(6 * t * t)); x += w + 14; }
	});
}
const greys = [0, 1].map(i => { const t = G.bars.blue[i], d = Buffer.from(t.d); for (let p = 0; p < d.length; p += 4) { const m = Math.max(d[p], d[p + 1], d[p + 2]); d[p] = d[p + 1] = d[p + 2] = Math.min(255, m * 1.1); } return { w: t.w, h: t.h, d }; });
function meter(x, y, w, frac, c) { const part = (t, to, tint) => { for (let i = 0; i < to;) { const end = i >= w - 2, u = end ? 182 - (w - i) : i, n = end ? to - i : Math.min(Math.min(to, w - 2) - i, 180 - u); blit(t, x + i, y, n, 5, u, 0, n, 5, tint); i += n; } }; part(greys[0], w, c); part(greys[1], Math.round(w * clamp(frac)), c); }
const BAR = c => c === CYAN ? 0xFF22A8E8 : c === GOLD ? 0xFFE8DC28 : c;
function layout(S, old) { // where the top-left block goes: IronManVisorHud.topLeft
	const sw = G.sw, n = S.bosses ? S.bosses.length : 0, textW = wideW(S, old), moved = n > 0 && Math.floor(sw / 2) - 95 - 48 < 44 + textW, p = S.retro || moved ? null : plan(S, old), half = p ? p.half : 0, mid = Math.floor(sw / 2), y0 = moved ? 19 * n + 4 : 6;
	const rr = n && !moved ? Math.min(mid - 95, mid - half - 6) : half ? Math.min(mid - 12, mid - half - 6) : mid - 12, room = rr - 48; let bar = Math.min(72, room - textW - 4); const stacked = bar < 40; if (stacked) bar = Math.max(40, Math.min(72, room));
	const infoW = stacked ? old ? Math.max(bar, room) : Math.max(bar, textW) : bar + 4 + textW, rowH = stacked ? 21 : 12, rows = rowsOf(S, old), notes = old ? (S.notes || []) : [], lines = old && notes.length ? (width(notes.join('  ')) <= infoW ? [notes.join('  ')] : notes) : [];
	const podsH = S.pods ? 12 : 0, infoH = 2 + 2 + rows.length * rowH + lines.length * 9 + podsH + 2, tall = old ? Math.max(54, infoH) : infoH > 42 ? Math.max(54, infoH) : infoH;
	return { p, y0, stacked, bar, infoW, rowH, rows, lines, infoH: tall, bottom: y0 + Math.max(54, tall), right: 48 + infoW + 3, moved, half, textW };
}
function frame36(S, y0, draw) {
	const x0 = 6, w = 36, h = 54, a = S.retro ? AMBER : CYAN, d = S.retro ? AMBER_DIM : CYAN_DIM;
	if (G.drawing) G.panel(0, x0, y0, w, h, a, 0);
	G.piece('DOLL', 0, x0, y0, w, h, () => {
		fill(x0, y0, x0 + w, y0 + h, alpha(d, .22)); for (let y = y0 + 2; y < y0 + h - 1; y += 3) fill(x0 + 1, y, x0 + w - 1, y + 1, alpha(a, .06));
		const sweep = y0 + 1 + Math.floor((G.tick % 60) * (h - 3) / 60); fill(x0 + 1, sweep, x0 + w - 1, sweep + 1, alpha(a, .22));
		fill(x0 + 6, y0 + h - 5, x0 + w - 6, y0 + h - 4, alpha(a, .45)); fill(x0 + 10, y0 + h - 4, x0 + w - 10, y0 + h - 3, alpha(a, .25));
		const o = alpha(d, .45); fill(x0, y0, x0 + w, y0 + 1, o); fill(x0, y0 + h - 1, x0 + w, y0 + h, o); fill(x0, y0 + 1, x0 + 1, y0 + h - 1, o); fill(x0 + w - 1, y0 + 1, x0 + w, y0 + h - 1, o); G.brackets(x0, y0, w, h, 5, alpha(a, .9));
		const go = () => G.A >= .3 && draw(x0, y0); G.rise >= 1 ? go() : G.scissor(x0, y0 + h * (1 - G.rise), x0 + w, y0 + h, go);
	});
	if (!G.drawing) G.panel(0, x0, y0, w, h, a, 0);
}
function block(S, old, which) {
	const q = layout(S, old), a = S.retro ? AMBER : CYAN, ix = 48, { y0 } = q, top = y0 + 2, h = q.infoH - 2, label = S.retro ? AMBER : TEXT;
	if (!G.drawing) fill(ix - 3, top, ix + q.infoW + 3, top + h, S.retro ? 0x48140A02 : BG);
	G.panel(1, ix - 3, top, q.infoW + 6, h, a, S.retro ? 0x48140A02 : BG);
	frame36(S, y0, old ? (x, y) => S.dollPic ? S.dollPic(x, y) : blit(doll(), x + 1, y + 1, 34, 48) : (x, y) => figure(S, x, y, which));
	const used = q.rows.length * q.rowH + q.lines.length * 9 + (S.pods ? 12 : 0); let y = top + (old ? 2 : Math.floor((h - used) / 2) + (q.stacked ? 1 : 1));
	q.rows.forEach(([name, v, c], i) => { const at = y; G.piece('ROW', i, ix, at, q.infoW, q.rowH, () => { const f = G.drawing ? G.fillUp : 1, val = ' (' + pct(v * f) + ')', vc = S.retro && v >= .3 ? AMBER : c; if (q.stacked) { meter(ix, at + 1, q.bar, v * f, BAR(c)); text(name, ix, at + 8, label); text(val, ix + width(name), at + 8, vc); } else { meter(ix, at + 2, q.bar, v * f, BAR(c)); text(name, ix + q.bar + 4, at + 1, label); text(val, ix + q.bar + 4 + width(name), at + 1, vc); } }); y += q.rowH; });
	if (S.pods !== undefined) { text('Pods', ix, y + 2, TEXT); for (let i = 0; i < 3; i++) { const on = i < S.pods, x = ix + width('Pods') + 5 + i * 10; fill(x, y + 2, x + 7, y + 9, on ? CYAN : 0x80303030); fill(x + 1, y + 3, x + 6, y + 8, on ? 0xFF0B3A48 : 0x80101010); } }
	q.lines.forEach((s, i) => G.piece('NOTES', 0, ix, y, q.infoW, 18, () => text(s, ix, y + i * 9, TEXT_DIM)));
	const list = S.pills || [], gap = y0 + 54 - (top + h), beside = []; // under the short box, beside the figure, there is room for two lines of small labels
	if (!old && gap >= 24) { let n = 0, room = q.infoW + 6, yy = top + h + 2; for (let r = 0; r < 2 && n < list.length; r++, yy += 12) { let x = 45; while (n < list.length && x + pillW(list[n][0]) <= 45 + room) { beside.push(pill(list[n], n, x, yy)); x += pillW(list[n][0]) + 3; n++; } } list.splice(0, n); }
	q.pills = [...beside, ...pills(list, 6, q.bottom + (q.stacked && !old ? 2 : 4), Math.max(42 + q.infoW, 80))]; return q;
}
const doll = () => G.doll;
const pillW = s => width(s) + 8;
function pill([s, c], i, x, y) { const w = pillW(s); G.piece('PILL', i, x, y, w, 11, () => { fill(x, y, x + w, y + 11, 0x9A020A12); fill(x, y, x + 1, y + 11, alpha(c, .95)); fill(x + 1, y + 10, x + w, y + 11, alpha(c, .25)); text(s, x + 5, y + 2, c); }); return [x, y, x + w, y + 11]; }
function pills(list, x, y, max) { let cx = x, cy = y; return list.map((p, i) => { const w = pillW(p[0]); if (cx > x && cx + w > x + max) { cx = x; cy += 14; } const r = pill(p, i, cx, cy); cx += w + 3; return r; }); }

// ======================================================================== the extra information
function pair(label, value, x, y, i, right) { // label dim cyan, value bright, on the heading's backing
	const w = width(label) + (label ? 5 : 0) + width(value), at = right ? x - w : x; G.piece('SPOT', i, at, y, w, 9, () => { fill(at - 3, y - 1, at + w + 3, y + 9, CHIP); if (label) text(label, at, y, CYAN); text(value, at + w - width(value), y, 0xFFFFFFFF); }); return [at - 3, y - 1, at + w + 3, y + 9];
}
function nearest(S, x, y, i, right) {
	const [id, name, far] = S.near, w = 10 + width(name) + 5 + width(far), at = right ? x - w : x; G.piece('SPOT', i, at, y, w, 9, () => { fill(at - 3, y - 1, at + w + 3, y + 9, CHIP); blit(skin(id), at, y, 8, 8, 56, 0, 8, 8); text(name, at + 11, y, CYAN); text(far, at + w - width(far), y, 0xFFFFFFFF); }); return [at - 3, y - 1, at + w + 3, y + 9];
}
function wrap(s, max) { const out = ['']; for (const w of s.split(' ')) { const n = out[out.length - 1]; if (n && width(n + ' ' + w) > max) out.push(w); else out[out.length - 1] = n ? n + ' ' + w : w; } return out; }
function corners(S) { // 1: height and speed in the lower left corner, the biome and the nearest suit in the lower right one, under the keys
	const { sw, sh } = G, cx = Math.floor(sw / 2), room = cx - 91 - 29 - 12, tiny = room < 62, out = [], lx = 11, rx = sw - 11, hp = [['Height', String(Math.round(S.height))], ['Speed', Math.round(S.speed) + ' b/s']];
	if (tiny) { out.push(pair('', 'Y ' + hp[0][1], lx, sh - 36, 2)); /* (the second hand's slot is under it) */ if (S.near) { out.push(pair('', S.near[1], rx, sh - 27, 4, true), pair('', S.near[2], rx, sh - 15, 5, true)); } return out; }
	out.push(pair(...hp[0], lx, sh - 27, 2), pair(...hp[1], lx, sh - 15, 3));
	const lines = wrap(S.biome, Math.min(110, cx - 91 - 24 - 11)), near = S.near ? 1 : 0, all = lines.length + near, y = sh - 15 - (all - 1) * (all > 2 ? 11 : 12); lines.forEach((s, i) => out.push(pair('', s, rx, y + i * (all > 2 ? 11 : 12), 4, true))); if (near) out.push(nearest(S, rx, sh - 15, 5, true));
	return out;
}
function heading(S, q) { // 2: the biome, height and speed right under the heading, the nearest suit lower left
	const cx = Math.floor(G.sw / 2), out = [], mid = (s, y, i) => pair('', s, cx - Math.floor(width(s) / 2), y, i), h = String(Math.round(S.height)), v = Math.round(S.speed) + ' b/s', a = width('Height') + 5 + width(h), b = width('Speed') + 5 + width(v), x = cx - Math.floor((a + b + 12) / 2); let top = arcTop(S) + (q.p ? 21 : 2); if (x - 3 < q.right && top + 11 < q.y0 + q.infoH) top = Math.max(top, q.y0 + q.infoH + (q.p ? -8 : 3));
	out.push(mid(S.biome, top, 2), pair('Height', h, x, top + 12, 3), pair('Speed', v, x + a + 12, top + 12, 4)); if (S.near) out.push(cx - 120 < 11 + 80 ? pair('', S.near[2], 11, G.sh - 36, 5) : nearest(S, 11, G.sh - 15, 5)); return out;
}
// ======================================================================== the whole HUD
function hud(S, { old = false, extras = 1, which = 'Hologram' } = {}) {
	S0 = S; if (!S.retro) G.visorArcs(); G.reticle(); const q = layout(S, old); if (q.p) strip(S, q.p);
	const small = G.sw < 470, all = S.warn || [], warn = layout(S, false).stacked && S.bosses && !old ? all.slice(0, 1) : all, own = { ...S, pills: [...(extras === 2 && !old && !small ? [] : old ? warn.filter(w => w[0] === 'LOW POWER') : warn), ...(S.pills || [])] }, b = block(own, old, which);
	G.keys(); const kx = G.sw - 126, ky = G.sh - 63; G.panel(2, kx - 1, ky - 1, 124, 24, S.retro ? AMBER : CYAN, 0);
	const news = [[6, b.y0, 42, b.y0 + 54, 'figure'], [45, b.y0 + 2, b.right, b.y0 + b.infoH, 'bars']]; (b.pills || []).forEach(r => news.push([...r, 'small label']));
	if (!old && extras) { (extras === 1 ? corners(S) : heading(S, b)).forEach(r => news.push([...r, 'extra'])); if (extras === 2 && !small) warn.forEach((w, i) => news.push([...pill(w, i, kx + 122 - pillW(w[0]), ky - 14 - i * 13), 'warning'])); }
	return { news, block: b, keys: [kx - 1, ky - 1, kx + 123, ky + 23, 'keys'] };
}
const state = o => ({ suit: 'mark_iii', armour: 1, power: 1, parts: [1, 1, 1, 1, 1, 1], x: 1204, z: -880, height: 142, speed: 24, heading: '0° N', clock: '14:05', biome: 'Snowy Slopes', near: ['mark_vii', 'Mk VII', '120 m'], notes: ['Hull 660/1100', 'Power 768/1200'], ...o });
module.exports = { L, G, hud, state, figure, frame36, block, layout, pills, FIGURES, RED, ORANGE, YELLOW, AMBER, CYAN, GOLD, TEXT_DIM, skin };
