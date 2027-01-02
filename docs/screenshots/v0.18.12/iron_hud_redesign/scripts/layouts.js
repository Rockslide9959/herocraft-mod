// The three suggested layouts (A Corner, B Column, C Ring) and the game's own HUD around them, as busy as asked. All numbers are GUI pixels.
const G = require('./tools.js');
const { fill, text, width, blit, line, ring, alpha, tex, hud, png, clamp, smooth, CYAN, GOLD, TEXT, TEXT_DIM, HALF, TAU } = G;
const AMBERS = 0xFFFFC063, RED = 0xFFFF5548, ORANGE = 0xFFFF9838, YELLOW = 0xFFFFDC50, PLATE = 0xC6050E18;

// ---- the suit as a hologram: the front of the suit's own texture, lit in one colour a part
const skins = {}, skin = id => skins[id] || (skins[id] = png(G.MOD + 'armor/' + id + '.png'));
// head, chest, left arm, right arm, left leg, right leg: place on the figure, the texture's front, the layer over it (it faces you: its left is on the right)
const PART = [[4, 0, 8, 8, 56, 0, -1, 0], [4, 8, 8, 12, 20, 20, 20, 36], [12, 8, 4, 12, 36, 52, 52, 52], [0, 8, 4, 12, 44, 20, 44, 36], [8, 20, 4, 12, 20, 52, 4, 52], [4, 20, 4, 12, 4, 20, 4, 36]];
const mix = (a, b, k) => { k = clamp(k); const f = s => Math.round((a >> s & 255) + ((b >> s & 255) - (a >> s & 255)) * k) << s; return (0xFF000000 | f(16) | f(8) | f(0)) >>> 0; };
const partColour = (v, light) => v < .34 ? RED : v < .6 ? ORANGE : v < .85 ? YELLOW : light;
const figScale = (want = 1.55) => Math.max(1, Math.round(want * G.GS)) / G.GS;
function figure(S, x, y, k, real) {
	const t = skin(S.suit), px = 1 / G.GS, snap = v => Math.round(v * G.GS) / G.GS;
	x = snap(x); y = snap(y);
	fill(x + 4 * k - px, y - px, x + 12 * k + px, y + 8 * k, 0xC0020810); fill(x - px, y + 8 * k - px, x + 16 * k + px, y + 20 * k + px, 0xC0020810); fill(x + 4 * k - px, y + 20 * k, x + 12 * k + px, y + 32 * k + px, 0xC0020810);
	PART.forEach(([ax, ay, w, h, u, v, ou, ov], i) => {
		const worth = S.parts[i], col = partColour(worth, S.whole || S.light), hit = S.flash ? S.flash[i] || 0 : 0;
		for (let j = 0; j < h; j++) for (let n = 0; n < w; n++) {
			let s = ((v + j) * t.w + u + n) * 4; if (ou >= 0) { const o = ((ov + j) * t.w + ou + n) * 4; if (t.d[o + 3] > 128) s = o; }
			const r = t.d[s], g = t.d[s + 1], b = t.d[s + 2], l = (.45 * r + .45 * g + .1 * b) / 255, whole = worth >= .85;
			let c = real && whole ? (0xFF000000 | r << 16 | g << 8 | b) >>> 0 : mix(mix(0xFF04121C, col, .22 + 1.05 * l), 0xFFFFFFFF, l > .86 ? .75 : 0);
			if (hit) c = mix(c, 0xFFFFFFFF, hit);
			fill(x + (ax + n) * k, y + (ay + j) * k, x + (ax + n + 1) * k, y + (ay + j + 1) * k, c);
		}
		const X0 = x + ax * k, Y0 = y + ay * k, X1 = X0 + w * k, Y1 = Y0 + h * k, e = alpha(worth >= .85 ? 0xFF020A12 : col, worth >= .85 ? .55 : .95);
		fill(X0, Y0, X1, Y0 + px, e); fill(X0, Y1 - px, X1, Y1, e); fill(X0, Y0, X0 + px, Y1, e); fill(X1 - px, Y0, X1, Y1, e);
	});
}

// ---- boxes: a dark plate and the thin line that stays
function edge(x, y, w, h, light, n = 5) {
	const o = alpha(light, .5); fill(x, y, x + w, y + 1, o); fill(x, y + h - 1, x + w, y + h, o); fill(x, y + 1, x + 1, y + h - 1, o); fill(x + w - 1, y + 1, x + w, y + h - 1, o);
	if (n) G.brackets(x, y, w, h, n, alpha(light, .9));
}
let boxes = 0;
function box(x, y, w, h, light, n) {
	const i = boxes++;
	if (G.drawing && (G.now - 1.3 - i * .2) / .6 < 1) { G.panel(i, x, y, w, h, light, PLATE); return; } // flying in: the approved start-up, but the line stays when it has landed
	fill(x, y, x + w, y + h, PLATE); edge(x, y, w, h, light, n);
}
const weaker = (x, y) => [5, 3, 1].forEach((d, i) => fill(x + i, y + i, x + i + d, y + i + 1, ORANGE)); // a small arrow down: works, but weaker
const cut = (s, w) => { while (s && width(s) > w) s = s.slice(0, -1); return s; };
const bolt = (x, y, c) => { for (const [a, b, d] of [[3, 0, 2], [2, 1, 2], [1, 2, 2], [0, 3, 5], [2, 4, 2], [1, 5, 2], [0, 6, 2]]) fill(x + a, y + b, x + a + d, y + b + 1, c); };
const shieldIcon = (x, y, c) => { for (const [a, b, d] of [[0, 0, 5], [0, 1, 5], [0, 2, 5], [0, 3, 5], [0, 4, 5], [1, 5, 3], [2, 6, 1]]) fill(x + a, y + b, x + a + d, y + b + 1, c); };
const chargeColour = S => S.charge < .2 ? RED : S.light === CYAN ? GOLD : S.light, armourColour = S => S.armour < .35 ? RED : S.armour < .6 ? ORANGE : S.light;
const pct = v => Math.round(v * 100) + '%';
// the Meter bar: the game's own boss bar picture in any colour
const grey = [0, 1].map(i => { const t = G.bars.blue[i], d = Buffer.from(t.d); for (let p = 0; p < d.length; p += 4) { const m = Math.max(d[p], d[p + 1], d[p + 2]); d[p] = d[p + 1] = d[p + 2] = Math.min(255, m * (i ? 1.08 : 1.1)); } return { w: t.w, h: t.h, d }; });
function meter(x, y, w, frac, c) {
	const part = (t, to, tint) => { for (let i = 0; i < to;) { const end = i >= w - 2, u = end ? 182 - (w - i) : i, n = end ? to - i : Math.min(Math.min(to, w - 2) - i, 180 - u); blit(t, x + i, y, n, 5, u, 0, n, 5, tint); i += n; } };
	part(grey[0], w, c); part(grey[1], Math.round(w * clamp(frac)), c);
}
function slab(x, y, w, frac, c, words) { fill(x, y, x + w, y + 11, 0xFF02080E); fill(x + 1, y + 1, x + w - 1, y + 10, mix(0xFF04121C, c, .2)); fill(x + 1, y + 1, x + 1 + Math.round((w - 2) * clamp(frac)), y + 10, mix(0xFF04121C, c, .62)); text(words, x + 4, y + 2, 0xFFFFFFFF); }

// ---- soft darkening towards the edges, instead of the blue bars
function soft(a = 1) {
	const { W, H, fb } = G;
	for (let y = 0; y < H; y++) { const v = (y + .5) / H * 2 - 1, vv = Math.pow(Math.abs(v), 3.2); for (let x = 0; x < W; x++) { const u = (x + .5) / W * 2 - 1, d = Math.pow(Math.abs(u), 3.2) + vv, k = a * .62 * smooth((d - .25) / 1.5); if (k < .004) continue; const i = (y * W + x) * 3; fb[i] += (2 - fb[i]) * k; fb[i + 1] += (8 - fb[i + 1]) * k; fb[i + 2] += (16 - fb[i + 2]) * k; } }
}
function aim(S) { const cx = G.sw / 2, cy = G.sh / 2; for (let k = 0; k < 4; k++) ring(cx, cy, 9.5, 1, Math.PI / 4 + k * HALF - .38, .76, alpha(S.light, .45)); }

// ---- what the game itself has on the right
const effectsBottom = S => !S.effects ? 0 : S.effects.some(e => e[1]) ? 51 : 25;
function boardBox(S) { if (!S.board) return null; const w = Math.max(width(S.board.title), ...S.board.rows.map(r => width(r[0]) + 6 + width(String(r[1])))), n = S.board.rows.length, k = Math.floor(G.sh / 2) + n * 3, l = G.sw - w - 3; return { x: l - 2, y: k - n * 9 - 10, r: G.sw - 1, b: k, w, l, k }; }

// ======================================================================== A: Corner. Beside the hotbar, growing upwards: effects and scoreboard keep their places
const CELL = 18;
function planA(S) {
	const room = G.sw - Math.ceil(G.sw / 2 + 91) - 8, six = room >= 6 * CELL + 1, per = six ? 6 : 3, kw = per * CELL + 1, kh = (6 / per) * CELL + 1, right = G.sw - 4, pw = six ? kw : Math.min(room, 61), x = right - pw;
	const ky = G.sh - 3 - kh, name = six ? 11 : 0, free = boardBox(S) ? boardBox(S).b + 1 : effectsBottom(S) + 2, tall = ky - name - (six ? 0 : 1) - 56 >= free, ph = tall ? 56 : 13;
	return { six, per, kw, kh, pw, x, kx: right - kw, ky, name, tall, ph, py: ky - name - (six ? 0 : 1) - ph, chatW: Math.min(320, x - 16) };
}
function keyCells(S, x, y, per) {
	for (let i = 0; i < 6; i++) {
		const cx = x + (i % per) * CELL, cy = y + Math.floor(i / per) * CELL, w = S.weapon;
		G.piece('KEY', i, cx, cy, CELL + 1, CELL + 1, () => {
			fill(cx, cy, cx + CELL + 1, cy + CELL + 1, PLATE); fill(cx + 1, cy + 1, cx + CELL, cy + CELL, 0x50203040); edge(cx, cy, CELL + 1, CELL + 1, S.light, 0);
			if (i === 5 && S.swap > 0) fill(cx + 1, cy + 1, cx + CELL, cy + CELL, alpha(S.light, .7 * S.swap));
			const weak = S.weakKeys && S.weakKeys.includes(i), it = i === 5 ? w : S.keys[i];
			if (G.A >= .3) blit(it.icon, cx + 1.5, cy + 1.5, 16, 16, 0, 0, it.icon.w, it.icon.h, 0xFFFFFFFF);
			if (weak) { fill(cx, cy + CELL, cx + CELL + 1, cy + CELL + 1, ORANGE); fill(cx + 10, cy + 12, cx + CELL, cy + CELL, 0xE0100808); weaker(cx + 11.5, cy + 13.5); }
			text('RGZXCV'[i], cx + 2, cy + 1, 0xFFFFFFFF);
		});
	}
}
function A(S) {
	boxes = 0;
	const p = planA(S), { x, py, pw, ph } = p, n = navBox(S);
	box(n.x, n.y, n.w, n.h, S.light); nav(S, n);
	box(x, py, pw, ph, S.light);
	if (p.tall) {
		const k = figScale(), fw = 16 * k, fx = x + 4, fy = py + (ph - 32 * k) / 2;
		G.piece('DOLL', 0, x, py, fw + 8, ph, () => { const d = () => G.A >= .3 && figure(S, fx, fy, k); G.rise >= 1 ? d() : G.scissor(x, py + ph * (1 - G.rise), x + fw + 8, py + ph, d); });
		const tx = Math.ceil(fx + fw + 5), tw = x + pw - 4 - tx, cc = chargeColour(S), ac = armourColour(S);
		const two = S.warn && p.six && S.warn[0].includes('\n'), r0 = two ? 23 : 17, rs = two ? 16 : 19;
			G.piece('NOTES', 0, tx, py + 3, tw, 11, () => {
				if (S.warn) { const c = S.warn[1], b = py + (two ? 21 : 14); fill(tx - 1, py + 2, x + pw - 3, b, mix(0xFF100808, c, .35)); fill(tx - 1, py + 2, tx, b, c); if (p.six) S.warn[0].split('\n').forEach((s, i) => text(cut(s, tw), tx + 2, py + (two ? 3 : 5) + i * 9, 0xFFFFFFFF)); else text(' !', tx + 2, py + 5, 0xFFFFFFFF); }
			else text(p.six ? S.title : cut(S.short, tw), tx, py + 5, S.light);
		});
		[['Charge ', S.charge, cc], ['Armour ', S.armour, ac]].forEach((r, i) => {
			const y = py + r0 + i * rs;
			G.piece('ROW', i, tx, y, tw, 16, () => {
				meter(tx, y, tw, r[1] * G.fillUp, r[2]); const v = pct(r[1] * G.fillUp);
				if (p.six) { text(r[0], tx, y + 7, TEXT); text(v, tx + width(r[0]), y + 7, r[2]); } else text(v, tx, y + 7, r[2]);
			});
		});
	} else { // a long scoreboard in a small window: only the numbers, the figure makes room
		const cc = chargeColour(S), ac = armourColour(S); bolt(x + 4, py + 3, cc); text(pct(S.charge), x + 11, py + 3, cc);
		if (p.six) { shieldIcon(x + 38, py + 3, ac); text(pct(S.armour), x + 46, py + 3, ac); if (S.warn) { fill(x + pw - 34, py + 2, x + pw - 2, py + 11, mix(0xFF100808, S.warn[1], .35)); text(cut(S.warn[2] || 'Arm', 28), x + pw - 31, py + 3, 0xFFFFFFFF); } }
		else text(pct(S.armour), x + pw - 3 - width(pct(S.armour)), py + 3, ac);
	}
	if (p.six) G.piece('NOTES', 0, x, p.ky - p.name, pw, p.name, () => { const e = alpha(S.light, .5), y = p.ky - p.name; fill(x, y, x + pw, p.ky, PLATE); fill(x, y, x + 1, p.ky, e); fill(x + pw - 1, y, x + pw, p.ky, e); weaponWord(S, x, y + 2, pw); });
	keyCells(S, p.kx, p.ky, p.per);
}
function weaponWord(S, x, y, w) { const s = S.weapon.name; text(s, x + w - 4 - width(s), y, S.swap > 0 ? 0xFFFFFFFF : TEXT); text('V', x + w - 8 - width(s) - width('V'), y, S.light); }
function navBox(S) {
	const h = 47 + (S.extra ? 12 : 0) - (S.near ? 0 : 10), w = 109, bossLeft = Math.floor(G.sw / 2) - 91, n = S.bosses ? S.bosses.length : 0;
	return { x: 4, y: n && 4 + w > bossLeft - 2 ? 2 + 19 * n : 4, w, h };
}
function nav(S, { x, y, w }) {
	G.piece('ROW', 0, x + 4, y + 4, w - 8, 40, () => {
		text(cut(S.biome, w - 24), x + 5, y + 5, S.light); text(S.facing, x + w - 5 - width(S.facing), y + 5, 0xFFFFFFFF);
		const row = (i, a, b) => { const yy = y + 16 + i * 10; text(a, x + 5, yy, TEXT_DIM); text(b, x + w - 5 - width(b), yy, 0xFFFFFFFF); };
		row(0, 'Height', String(Math.round(S.height))); row(1, 'Speed', Math.round(S.speed) + ' b/s');
		if (S.near) { blit(skin(S.near[0]), x + 5, y + 35, 8, 8, 56, 0, 8, 8); text(S.near[1], x + 16, y + 36, TEXT_DIM); text(S.near[2], x + w - 5 - width(S.near[2]), y + 36, 0xFFFFFFFF); }
		if (S.extra) { const [a, v, c] = S.extra, yy = y + (S.near ? 47 : 37); text(a, x + 5, yy, TEXT_DIM); meter(x + 34, yy + 1, w - 39, v, c); }
	});
}

// ======================================================================== B: Column. Everything down the right edge, the suit in its own colours, moves by name
function B(S) {
	boxes = 0;
	const w = 118, x = G.sw - 4 - w, y = Math.max(4, effectsBottom(S) + 3), k = figScale(2), fw = 16 * k, h = 32 * k + 8, tx = x + fw + 11, tw = w - fw - 15;
	box(x, y, w, h, S.light); fill(x + 2, y + 2, x + fw + 7, y + h - 2, alpha(S.light, .1)); figure(S, x + 4, y + 4, k, true);
	if (S.warn) { const s = S.warn[0].split('\n'); fill(tx - 2, y + 3, x + w - 3, y + 5 + s.length * 9, mix(0xFF100808, S.warn[1], .35)); s.forEach((s, i) => text(cut(s, tw), tx, y + 4 + i * 9, 0xFFFFFFFF)); } else text(S.title, tx, y + 6, S.light);
	text('Charge', tx, y + 24, TEXT); slab(tx, y + 33, tw, S.charge, chargeColour(S), pct(S.charge));
	text('Armour', tx, y + 46, TEXT); slab(tx, y + 55, tw, S.armour, armourColour(S), pct(S.armour));
	const ly = y + h + 3, rh = 13; box(x, ly, w, 6 * rh + 5, S.light);
	for (let i = 0; i < 6; i++) { const ry = ly + 3 + i * rh, it = i === 5 ? S.weapon : S.keys[i], weak = S.weakKeys && S.weakKeys.includes(i); if (i === 5) fill(x + 2, ry, x + w - 2, ry + rh - 1, alpha(S.light, .16)); text('RGZXCV'[i], x + 5, ry + 2, S.light); blit(it.icon, x + 14, ry + .5, 11, 11); text(cut(it.name, w - 32), x + 29, ry + 2, weak ? ORANGE : TEXT); if (weak) weaker(x + w - 10, ry + 4); }
	box(4, 4, 124, 59, S.light);
	text(S.biome, 9, 9, S.light); [['Height', Math.round(S.height)], ['Speed', Math.round(S.speed) + ' b/s'], ['Facing', S.facing], [S.near[1], S.near[2]]].forEach((r, i) => { text(r[0], 9, 20 + i * 10, TEXT_DIM); text(String(r[1]), 123 - width(String(r[1])), 20 + i * 10, 0xFFFFFFFF); });
}

// ======================================================================== C: Ring. An arc reactor dial with the suit inside, two rulers on the left, hardly any boxes
function C(S) {
	const r = 35, kw = 6 * CELL + 1, kx = G.sw - 4 - kw, ky = G.sh - 3 - CELL - 1, cx = G.sw - 4 - r - 4, cy = ky - r - 8, from = Math.PI * .75, span = Math.PI * 1.5, k = figScale(1.35), cc = chargeColour(S), ac = armourColour(S);
	ring(cx, cy, r / 2 - 1, r - 2, 0, TAU, 0x8C050E18); ring(cx, cy, r + 2, 1, 0, TAU, alpha(S.light, .55));
	ring(cx, cy, r - 2, 4, from, span, mix(0xFF04121C, cc, .28)); ring(cx, cy, r - 2, 4, from, span * S.charge, cc);
	ring(cx, cy, r - 7, 2.4, from, span, mix(0xFF04121C, ac, .28)); ring(cx, cy, r - 7, 2.4, from, span * S.armour, ac);
	figure(S, cx - 8 * k, cy - 16 * k - 1, k);
	fill(cx - r - 51, cy - 20, cx - r - 4, cy + 27, PLATE); edge(cx - r - 51, cy - 20, 47, 47, S.light);
	const lx = cx - r - 8, put = (s, y, c) => text(s, lx - width(s), y, c);
	put(pct(S.charge), cy - 17, cc); put('Charge', cy - 7, TEXT); put(pct(S.armour), cy + 6, ac); put('Armour', cy + 16, TEXT);
	if (S.warn) { const s = S.warn[0].replace('\n', ' '), w = width(s) + 8; fill(lx - w, cy - 34, lx + 1, cy - 22, mix(0xFF100808, S.warn[1], .35)); fill(lx, cy - 34, lx + 1, cy - 22, S.warn[1]); text(s, lx - w + 4, cy - 32, 0xFFFFFFFF); }
	keyCells(S, kx, ky, 6);
	text(S.biome, 6, 6, S.light); fill(6, 16, 6 + Math.max(70, width(S.biome)), 17, alpha(S.light, .6)); text(S.near[1] + '  ' + S.near[2], 6, 20, TEXT);
	const top = G.sh * .15, hh = G.sh * .2; // above the chat
	[[8, S.height, 5, 'Height'], [58, S.speed, 2, 'Speed']].forEach(([x, v, step, name]) => {
		const y0 = top, mid = Math.round(y0 + hh / 2); fill(x, y0, x + 1, y0 + hh, alpha(S.light, .6));
		G.scissor(x, y0, x + 12, y0 + hh, () => { for (let i = -8; i <= 8; i++) { const n = Math.round(v / step) + i, yy = mid - (n * step - v) / step * 5; fill(x, yy, x + (n % 5 === 0 ? 7 : 4), yy + 1, alpha(S.light, n % 5 === 0 ? .9 : .5)); } });
		const s = String(Math.round(v)); fill(x + 9, mid - 5, x + 15 + width(s), mid + 6, PLATE); edge(x + 9, mid - 5, 6 + width(s), 11, S.light, 0); text(s, x + 12, mid - 3, 0xFFFFFFFF); text(name, x, y0 + hh + 3, TEXT);
	});
}

// ======================================================================== the game's own, in front or behind as in the game
const efB = hud('hud/effect_background'), ef = {}, bossPics = {}; for (const c of ['purple', 'red', 'green']) bossPics[c] = [hud('boss_bar/' + c + '_background'), hud('boss_bar/' + c + '_progress')];
const items = ['diamond_sword', 'iron_pickaxe', 'cooked_beef', 'golden_apple', 'ender_pearl'].map(n => tex('item/' + n)), air = hud('hud/air');
function vanilla(S) {
	const { sw, sh, GS, W, fb, plain } = G, cx = Math.floor(sw / 2), hx = cx - 91;
	blit(G.hotbar, hx, sh - 22, 182, 22); blit(G.sel, hx - 1, sh - 23, 24, 23); blit(G.xp, hx, sh - 29, 182, 5);
	items.forEach((t, i) => blit(t, hx + 3 + i * 20, sh - 19, 16, 16));
	for (let i = 0; i < 10; i++) { blit(G.armour, hx + i * 8, sh - 49, 9, 9); blit(G.heart[0], hx + i * 8, sh - 39, 9, 9); if (i < (S.hearts || 10)) blit(G.heart[1], hx + i * 8, sh - 39, 9, 9); blit(G.food[0], cx + 91 - i * 8 - 9, sh - 39, 9, 9); blit(G.food[1], cx + 91 - i * 8 - 9, sh - 39, 9, 9); if (S.air) blit(air, cx + 91 - i * 8 - 9, sh - 49, 9, 9); }
	(S.bosses || []).forEach(([name, v, c], i) => { const y = 12 + i * 19; blit(bossPics[c][0], cx - 91, y, 182, 5); blit(bossPics[c][1], cx - 91, y, Math.round(182 * v), 5, 0, 0, Math.round(182 * v), 5); text(name, cx - Math.floor(width(name) / 2), y - 9, 0xFFFFFFFF); });
	const at = [0, 0]; (S.effects || []).forEach(([name, bad]) => { const x = sw - 25 * ++at[bad ? 1 : 0], y = bad ? 27 : 1; blit(efB, x, y, 24, 24); blit(ef[name] || (ef[name] = tex('mob_effect/' + name)), x + 3, y + 3, 18, 18); });
	const b = boardBox(S); if (b) { const n = S.board.rows.length, top = b.k - n * 9; fill(b.x, top - 10, b.r, top - 1, 0x66000000); fill(b.x, top - 1, b.r, b.k, 0x4D000000); text(S.board.title, Math.round(b.l + b.w / 2 - width(S.board.title) / 2), top - 9, 0xFFFFD24A); S.board.rows.forEach((r, i) => { const y = top + i * 9; text(r[0], b.l, y, 0xFFFFFFFF); text(String(r[1]), b.r - width(String(r[1])), y, 0xFFFF5555); }); }
	if (S.chat) { const w = S.newHud ? planA(S).chatW : 320, bottom = sh - 40; S.chat.forEach((s, i) => { const y = bottom - (S.chat.length - i) * 9; fill(0, y, w + 12, y + 9, 0x80000000); text(cut(s, w), 4, y + 1, 0xFFFFFFFF); }); }
	const x0 = Math.floor((sw - 15) / 2), y0 = Math.floor((sh - 15) / 2);
	for (let y = 0; y < 15; y++) for (let x = 0; x < 15; x++) if (G.cross.d[(y * 15 + x) * 4 + 3]) for (let j = 0; j < GS; j++) for (let i = 0; i < GS; i++) { const p = (((y0 + y) * GS + j) * W + (x0 + x) * GS + i) * 3; for (let q = 0; q < 3; q++) fb[p + q] = 255 - plain[p + q]; }
}
const named = (name, i) => ({ name, icon: tex('item/' + i) });
const weapons = { oil: named('Oil Slick', 'ink_sac'), rockets: named('Shoulder Rockets', 'firework_rocket'), lasers: named('Wrist Lasers', 'redstone'), shield: named('Energy Shield', 'heart_of_the_sea') };
const mk3 = [['Repulsor', 'glowstone_dust'], ['Pulse Bolts', 'amethyst_shard'], ['Micro-Missiles', 'firework_rocket'], ['Dash', 'feather'], ['Sonic Clap', 'echo_shard']].map(a => named(...a));
const mk1 = [['Iron Fist', 'iron_ingot'], ['Flamethrower', 'blaze_powder'], ['Scrap Shotgun', 'iron_nugget'], ['Rocket Jump', 'firework_rocket'], ['Smoke Screen', 'gunpowder']].map(a => named(...a));
const state = o => ({ suit: 'mark_iii', title: 'Mark III', short: 'III', light: CYAN, charge: .64, armour: .82, parts: [1, 1, 1, 1, 1, 1], keys: mk3, weapon: weapons.oil, biome: 'Snowy Slopes', facing: 'N', height: 142, speed: 0, near: ['mark_vii', 'Mk VII', '120 m'], swap: 0, newHud: true, ...o });
const mark1 = o => state({ suit: 'mark_1', title: 'Mark I', short: 'I', light: AMBERS, whole: 0xFFD6D2C6, keys: mk1, weapon: named('Iron Shell', 'turtle_scute'), near: null, extra: ['Heat', .4, ORANGE], ...o });
module.exports = { G, A, B, C, planA, navBox, boardBox, effectsBottom, soft, aim, vanilla, state, mark1, weapons, figure, RED, ORANGE, YELLOW, edge, PLATE };
