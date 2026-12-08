// v0.18.2 the rocket: pad textures, icons, cockpit overlay, block/item models, recipes, loot, tags and sounds. node scratchpad/rocket_v0182_assets.js [sheet.png] [nosound]
'use strict';
const fs = require('fs'), path = require('path'), os = require('os'), { execFileSync } = require('child_process');
const { encodePng, Canvas } = require('./lib_concept_models.js'), { R } = require('./rocket_v0182_model.js');
const RES = path.join(__dirname, '../src/main/resources'), A = RES + '/assets/projecthero/', D = RES + '/data/projecthero/';
const put = (f, d) => { fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, d); }, json = (f, o) => put(f, JSON.stringify(o, null, '  ') + '\n');
const rnd = (x, y, s = 0) => { let h = Math.imul(x + 1, 73856093) ^ Math.imul(y + 1, 19349663) ^ Math.imul(s + 1, 83492791); h = Math.imul(h ^ h >>> 13, 1274126177); return ((h ^ h >>> 16) >>> 0) / 4294967296; };
const img = (w, h) => ({ w, h, px: Buffer.alloc(w * h * 4), set(x, y, c, a = 255) { if (x >= 0 && y >= 0 && x < w && y < h) { const i = (y * w + x) * 4; this.px[i] = c[0]; this.px[i + 1] = c[1]; this.px[i + 2] = c[2]; this.px[i + 3] = a; } }, save(f) { put(f, encodePng(w, h, this.px)); return this; } });
const clampI = (r, i) => r[Math.max(0, Math.min(7, Math.round(i)))];
const sheet = [];

// ---------------------------------------------------------------- the pad: one 80 x 80 painting cut into 25 plates
const pad = img(80, 80);
for (let y = 0; y < 80; y++) for (let x = 0; x < 80; x++) {
	const dx = x - 39.5, dy = y - 39.5, d = Math.hypot(dx, dy), e = Math.min(x, y, 79 - x, 79 - y), an = Math.atan2(dy, dx);
	let ramp = R.iron, v = 3.4 + rnd(x >> 1, y >> 1) * 0.9 + (rnd(x, y, 3) - 0.5) * 0.6;
	if (d > 24 && d < 28) { ramp = R.gold; v = 4.4 - (d > 27 ? 1.4 : 0) + (d < 25 ? 0.8 : 0); } // the ring
	if (d > 30 && d < 33.5 && Math.abs(((an / (Math.PI / 4)) % 1 + 1) % 1 - 0.5) < 0.3) { ramp = R.cream; v = 4.6; } // dashes
	if (Math.abs(dx) < 3 && Math.abs(dy) > 28 && e > 6) { ramp = R.red; v = 4; } if (Math.abs(dy) < 3 && Math.abs(dx) > 28 && e > 6) { ramp = R.red; v = 4; } // the four ways in
	if (e < 5) { const s = ((x + y) % 10 + 10) % 10 < 5; ramp = s ? R.gold : R.rubber; v = s ? 4.6 : 2.4; if (e === 0) v += 1.4; if (e === 4) { ramp = R.iron; v = 1.6; } } // hazard edge
	if (d < 22) { const g = (Math.floor(d) % 5 === 4); ramp = R.iron; v = g ? 1 : 2.7; } // the blast plate, scorched in the middle
	if (d < 20) v -= (1 - d / 20) * 2.2 + (rnd(x >> 1, y >> 1, 7) - 0.5) * 1.1; if (d < 22) v -= Math.max(0, Math.sin(an * 11 + rnd(Math.round(an * 9), 1) * 4)) * 0.7;
	if (d < 5 && d > 3.4) v = 0.2;
	if (e >= 5) { const gx = x % 16, gy = y % 16; if (gx === 0 || gy === 0) v -= 1; else if (gx === 1 || gy === 1) v += 0.5; if (d > 28 && (gx === 3 || gx === 12) && (gy === 3 || gy === 12)) { ramp = R.iron; v = 5.6; } }
	const cx = Math.min(x, 79 - x), cy = Math.min(y, 79 - y); // corner lamps
	if (cx >= 2 && cx < 9 && cy >= 2 && cy < 9) { const b = cx === 2 || cy === 2 || cx === 8 || cy === 8, q = Math.hypot(cx - 5, cy - 5); ramp = b ? R.iron : R.amber; v = b ? 1.2 : 7 - q * 1.2; }
	pad.set(x, y, clampI(ramp, v));
}
for (let i = 0; i < 25; i++) { const t = img(16, 16); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const s = ((i / 5 | 0) * 16 + y) * 80 + (i % 5) * 16 + x; t.set(x, y, [...pad.px.subarray(s * 4, s * 4 + 3)]); } t.save(`${A}textures/block/rocket_pad_${i + 1}.png`); }
const loose = img(16, 16), side = img(16, 16), under = img(16, 16);
for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
	const e = Math.min(x, y, 15 - x, 15 - y); let ramp = R.iron, v = 3.5 + rnd(x >> 1, y >> 1, 5) * 0.8;
	if (e === 0) v = x === 0 || y === 0 ? 5.2 : 1.8; else if (e === 2) v -= 1.2; else if (e > 3 && (x + y) % 4 === 0) v += 1; if (e === 1 && (x < 3 || x > 12) && (y < 3 || y > 12)) v = 6;
	if (e < 2 && e > 0 && (x < 5 || x > 10) && (y < 5 || y > 10) && e === 1) { ramp = R.gold; v = 4.6; }
	loose.set(x, y, clampI(ramp, v)); side.set(x, y, clampI(R.iron, y < 1 || y === 13 ? 5 : y === 15 ? 1 : 2.6 + (x % 8 === 3 ? 1.6 : 0) + rnd(x, y, 9) * 0.5)); under.set(x, y, clampI(R.iron, 1.6 + rnd(x >> 1, y >> 1, 4)));
}
loose.save(A + 'textures/block/rocket_pad.png'); side.save(A + 'textures/block/rocket_pad_side.png'); under.save(A + 'textures/block/rocket_pad_bottom.png');
const face = (t, uv, c) => ({ texture: '#' + t, uv, ...(c ? { cullface: c } : {}) }), plate = { parent: 'minecraft:block/thin_block', textures: { particle: '#top', top: 'projecthero:block/rocket_pad', side: 'projecthero:block/rocket_pad_side', bottom: 'projecthero:block/rocket_pad_bottom' }, elements: [{ from: [0, 0, 0], to: [16, 3, 16], faces: { up: face('top', [0, 0, 16, 16]), down: face('bottom', [0, 0, 16, 16], 'down'), ...Object.fromEntries(['north', 'south', 'east', 'west'].map(f => [f, face('side', [0, 13, 16, 16], f)])) } }] };
json(A + 'models/block/rocket_pad.json', plate); json(A + 'models/item/rocket_pad.json', { parent: 'projecthero:block/rocket_pad' });
const variants = { 'part=0': { model: 'projecthero:block/rocket_pad' } };
for (let i = 1; i <= 25; i++) { json(`${A}models/block/rocket_pad_${i}.json`, { parent: 'projecthero:block/rocket_pad', textures: { top: 'projecthero:block/rocket_pad_' + i } }); variants['part=' + i] = { model: 'projecthero:block/rocket_pad_' + i }; }
json(A + 'blockstates/rocket_pad.json', { variants }); json(A + 'animations/rocket.animation.json', { format_version: '1.8.0', animations: {} });

// ---------------------------------------------------------------- icons. Letter = ramp, digit = shade; two characters a pixel
const P = { c: R.cream, n: R.navy, r: R.red, g: R.gold, k: R.copper, i: R.iron, b: R.glass, a: R.amber };
function icon(name, rows) {
	const t = img(16, 16); rows.forEach((row, y) => { const p = row.split(' '); if (p.length !== 16) throw name + ' row ' + y + ' = ' + p.length; p.forEach((q, x) => { if (q !== '..') t.set(x, y, P[q[0]][+q[1]]); }); });
	t.save(`${A}textures/item/${name}.png`); json(`${A}models/item/${name}.json`, { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/' + name } }); sheet.push(t);
}
const O = '..', rep = (s, n) => Array(n).fill(s), row = (...q) => { const l = q.flat(); const n = 16 - l.length; return [...rep(O, n >> 1), ...l, ...rep(O, n - (n >> 1))].join(' '); }, blank = rep(O, 16).join(' ');
icon('rocket_engine', [blank, row('i1', rep('i2', 6), 'i1'), row('i1', 'c6', 'c5', 'c5', 'c4', 'c4', 'c3', 'c2', 'i1'), row('i1', 'g6', 'g5', 'g5', 'g4', 'g4', 'g3', 'g2', 'i1'), row('i1', 'c6', 'c5', 'c4', 'c4', 'c3', 'c2', 'i1'), row('i0', 'k5', 'k4', 'k3', 'k2', 'i0'), row('i0', 'k6', 'k4', 'k3', 'k2', 'i0'), row('i0', 'k6', 'k5', 'k4', 'k3', 'k2', 'k1', 'i0'), row('i0', 'i6', 'i5', 'i4', 'i3', 'i2', 'i1', 'i0'), row('i0', 'k6', 'k5', 'k4', 'k4', 'k3', 'k2', 'k1', 'i0'), row('i0', 'k6', 'k5', 'k5', 'k4', 'k4', 'k3', 'k2', 'k1', 'i0'), row('i0', 'i7', 'i6', 'i5', 'i5', 'i4', 'i4', 'i3', 'i2', 'i1', 'i0'), row('i0', 'a7', 'a6', 'a5', 'a5', 'a4', 'a3', 'a2', 'i0'), row('a3', 'a6', 'a7', 'a7', 'a5', 'a3'), row('a3', 'a6', 'a4', 'a2'), blank]);
icon('rocket_fins', [blank, '.. .. .. .. .. r1 r1 .. .. r1 r1 .. .. .. .. ..', '.. .. .. .. r1 r6 r2 .. .. r5 r3 r1 .. .. .. ..', '.. .. .. r1 r6 r5 r2 .. .. r5 r4 r3 r1 .. .. ..', '.. .. .. r1 r6 r4 r2 .. .. r5 r4 r3 r1 .. .. ..', '.. .. r1 r6 r5 r4 r2 .. .. r5 r4 r4 r3 r1 .. ..', '.. .. r1 r6 r4 r4 r2 .. .. r5 r4 r4 r3 r1 .. ..', '.. r1 r6 r5 r4 r3 r2 .. .. r5 r4 r4 r3 r2 r1 ..', '.. r1 g7 g6 g5 g4 g3 .. .. g6 g5 g4 g3 g2 r1 ..', '.. r1 r6 r4 r4 r2 .. .. .. .. r5 r4 r3 r2 r1 ..', '.. r1 r6 r4 r2 .. .. .. .. .. .. r5 r3 r2 r1 ..', '.. r1 r5 r3 .. .. .. .. .. .. .. .. r4 r2 r1 ..', '.. i1 i6 i2 .. .. .. .. .. .. .. .. i5 i2 i1 ..', '.. i1 i5 i2 .. .. .. .. .. .. .. .. i4 i2 i1 ..', 'i1 i6 i5 i4 i1 .. .. .. .. .. .. i1 i5 i4 i3 i1', 'i0 i0 i0 i0 i0 .. .. .. .. .. .. i0 i0 i0 i0 i0']);
const body = (a, z) => row('i0', a + '6', a + '6', a + '5', a + '5', a + '4', a + '4', a + '3', a + '2', 'i0'), port = k => row('i0', 'c6', 'c6', k === 1 ? ['k5', 'b6', 'b4', 'k2'] : ['c5', 'k4', 'k3', 'c4'], 'c3', 'c2', 'i0');
icon('rocket_hull', [row(rep('i0', 8)), body('c'), port(0), port(1), port(1), port(0), body('c'), row('i0', 'c6', 'r4', 'r4', 'r4', 'r4', 'r4', 'c3', 'c2', 'i0'), row('i0', 'c6', 'c6', 'r4', 'g5', 'r4', 'c4', 'c3', 'c2', 'i0'), row('i0', 'c6', 'c6', 'c5', 'r4', 'c4', 'c4', 'c3', 'c2', 'i0'), body('c'), row('i0', 'g7', 'g6', 'g5', 'g5', 'g4', 'g3', 'g2', 'g1', 'i0'), body('n'), body('n'), row('i0', 'n5', 'n5', 'n4', 'n4', 'n3', 'n3', 'n2', 'i0'), row(rep('i0', 6))]);
icon('rocket_cockpit', [row('r5', 'r3'), row('k5', 'k3'), row('i0', 'r6', 'r3', 'i0'), row('i0', 'r6', 'r4', 'r3', 'r2', 'i0'), row('i0', 'r6', 'r5', 'r4', 'r4', 'r3', 'r2', 'i0'), row('i0', 'c6', 'c6', 'c5', 'c4', 'c3', 'c2', 'i0'), row('i0', 'c6', 'c6', 'c5', 'c5', 'c4', 'c4', 'c3', 'c2', 'i0'), row('i0', 'n5', 'n4', 'n4', 'n3', 'n3', 'n3', 'n2', 'n1', 'i0'), row('i0', 'n5', 'b7', 'n3', 'n3', 'n3', 'n2', 'b6', 'n1', 'i0'), row('i0', 'n5', 'b7', 'b6', 'n3', 'n3', 'b6', 'b5', 'n1', 'i0'), row('i0', 'n5', 'n4', 'b5', 'b4', 'b5', 'b4', 'n2', 'n1', 'i0').replace('b4 b5', 'n3 n3'), row('i0', 'n5', 'n4', 'n4', 'n3', 'n3', 'n3', 'n2', 'n1', 'i0'), row('i0', 'g7', 'g6', 'g5', 'g5', 'g4', 'g4', 'g3', 'g2', 'g1', 'i0'), row('i0', 'r5', 'r4', 'r4', 'r3', 'r3', 'r3', 'r2', 'r1', 'r1', 'i0'), row(rep('i0', 10)), blank]);
icon('rocket_fuel', [blank, '.. .. .. .. .. .. .. .. .. i1 i1 i1 .. .. .. ..', '.. .. .. i1 i1 i1 i1 i1 .. i1 g6 i1 .. .. .. ..', '.. .. .. i1 r6 r5 r4 i1 i1 i1 g4 i1 .. .. .. ..', '.. .. i1 i1 i1 i1 i1 i1 i1 i1 i1 i1 i1 .. .. ..', '.. .. i1 r7 r6 r6 r5 r5 r5 r4 r4 r3 i1 .. .. ..', '.. .. i1 r6 r5 r4 r4 a5 r4 r4 r3 r2 i1 .. .. ..', '.. .. i1 r6 r4 r4 a5 a6 r4 r4 r3 r2 i1 .. .. ..', '.. .. i1 r6 r4 a4 a6 a7 a5 r4 r3 r2 i1 .. .. ..', '.. .. i1 r6 r4 a4 a7 a7 a6 a4 r3 r2 i1 .. .. ..', '.. .. i1 r6 r4 a3 a6 a7 a6 a4 r3 r2 i1 .. .. ..', '.. .. i1 r6 r4 r4 a3 a5 a4 r4 r3 r2 i1 .. .. ..', '.. .. i1 r5 r4 r4 r4 r3 r3 r3 r2 r2 i1 .. .. ..', '.. .. i1 c6 c5 c5 c4 c4 c4 c3 c3 c2 i1 .. .. ..', '.. .. i1 i1 i1 i1 i1 i1 i1 i1 i1 i1 i1 .. .. ..', blank]);
icon('rocket', [row('g6', 'r4'), row('i0', 'r6', 'r3', 'i0'), row('i0', 'r6', 'r5', 'r3', 'r2', 'i0'), row('i0', 'c6', 'c5', 'c4', 'c2', 'i0'), row('i0', 'n4', 'b7', 'b6', 'n2', 'i0').replace('b7 b6', 'b7 b5'), row('i0', 'g6', 'g5', 'g4', 'g2', 'i0'), row('r4', 'i0', 'c6', 'c5', 'c4', 'c2', 'i0', O), row('r5', 'r3', 'i0', 'c6', 'r4', 'r4', 'c2', 'i0', O, O), row('r5', 'r3', 'i0', 'c6', 'c5', 'c4', 'c2', 'i0', O, O), row('r2', 'i0', 'i0', 'g6', 'g5', 'g4', 'g2', 'i0', 'i0', O), row('i0', 'r5', 'i0', 'n5', 'n4', 'n3', 'n2', 'i0', 'r4', 'i0'), row('i0', 'r6', 'r4', 'i0', 'n4', 'n3', 'n2', 'n1', 'i0', 'r4', 'r2', 'i0'), row('i0', 'r6', 'r4', 'i0', 'k5', 'k4', 'k3', 'k1', 'i0', 'r4', 'r2', 'i0'), row('i0', 'r5', 'i0', O, 'a5', 'a7', 'a7', 'a4', O, 'i0', 'r3', 'i0'), row('i5', 'i3', 'i1', O, O, 'a6', 'a5', O, O, 'i5', 'i3', 'i1'), row('a4', 'a3')]);
icon('distress_signal', ['.. .. .. .. .. .. .. .. .. .. .. r5 .. .. .. ..', '.. .. .. .. .. .. .. .. .. .. r6 r7 r5 .. .. ..', '.. .. .. .. .. .. .. .. .. .. .. r5 .. .. .. ..', '.. .. .. .. .. .. .. .. .. .. .. i5 .. .. .. ..', '.. .. .. i1 i1 i1 i1 i1 i1 i1 i1 i4 i1 .. .. ..', '.. .. i1 g7 g6 g6 g5 g5 g5 g4 g4 i3 g2 i1 .. ..', '.. .. i1 g6 i1 i1 i1 i1 i1 i1 i1 i1 g2 i1 .. ..', '.. .. i1 g6 i1 b3 b6 b3 b3 b6 b2 i1 g2 i1 .. ..', '.. .. i1 g5 i1 b6 b3 b6 b6 b3 b6 i1 g2 i1 .. ..', '.. .. i1 g5 i1 b2 b2 b2 b2 b2 b2 i1 g2 i1 .. ..', '.. .. i1 g5 i1 i1 i1 i1 i1 i1 i1 i1 g2 i1 .. ..', '.. .. i1 g5 g4 r6 r4 g4 g4 c6 c3 g3 g2 i1 .. ..', '.. .. i1 g4 g4 r4 r2 g4 g3 c4 c2 g3 g1 i1 .. ..', '.. .. i1 g3 g3 g3 g2 g2 g2 g2 g2 g1 g1 i1 .. ..', '.. .. .. i1 i1 i1 i1 i1 i1 i1 i1 i1 i1 .. .. ..', blank]);

// ---------------------------------------------------------------- the cockpit, seen from the pilot's seat (320 x 180, stretched): the mask's two eyes are the windows
const ck = img(320, 180);
const inEye = (x, y) => { const u = Math.abs(x - 159.5) - 9, top = 34 - u * 0.17 + Math.max(0, u - 112) ** 2 * 0.09, bot = 104 + u * 0.1 - Math.max(0, u - 84) ** 2 * 0.026; return u > 0 && y > top && y < bot ? Math.min(u, y - top, bot - y) : 0; };
for (let y = 0; y < 180; y++) for (let x = 0; x < 320; x++) {
	const q = inEye(x, y); if (q > 5) continue;
	if (q > 0) { ck.set(x, y, clampI(R.copper, q > 4 ? 1 : q > 3 ? 3 : 5 - (y > 70 ? 1.5 : 0) + (Math.round((x + y) / 9) % 3 === 0 && q < 3 && q > 1 ? 1.5 : 0))); continue; }
	let ramp = R.navy, v = 2.1 - Math.abs(x - 160) / 170 - Math.max(0, 34 - y) / 34 + rnd(x >> 2, y >> 2, 2) * 0.3; if (x % 40 === 0 || y === 18) v -= 0.8; if (x % 40 === 1) v += 0.5; if (x % 40 === 6 && y % 14 === 6) v += 2.2;
	const dash = 128 + Math.abs(x - 160) * 0.045; if (y >= dash) { ramp = R.red; v = y < dash + 2 ? 5.5 : 3.2 - (y - dash) / 40 + rnd(x >> 2, y >> 2, 6) * 0.3; if (y < dash + 5 && y >= dash + 2) { ramp = R.gold; v = 4; } }
	ck.set(x, y, clampI(ramp, v));
}
const disc = (cx, cy, r, f) => { for (let y = -r - 2; y <= r + 2; y++) for (let x = -r - 2; x <= r + 2; x++) { const d = Math.hypot(x, y); if (d <= r + 1.6) ck.set(cx + x, cy + y, d > r - 0.5 ? clampI(R.gold, x + y < 0 ? 5 : 2.5) : f(x, y, d)); } };
for (const [cx, r, an] of [[92, 13, -0.6], [124, 10, 0.8], [196, 10, -1.2], [228, 13, 0.4]]) disc(cx, 154, r, (x, y, d) => { const a = Math.atan2(x, -y); return d > r - 4 && Math.abs(a) < 2.2 && Math.round(a * 6) % 3 === 0 ? clampI(R.cream, 6) : d < r - 3 && Math.abs(x * Math.cos(an) + y * Math.sin(an)) < 0.8 && x * Math.sin(an) - y * Math.cos(an) > -1 ? clampI(R.red, 5) : clampI(R.navy, 1.4 + d / r); });
for (let y = 142; y < 168; y++) for (let x = 142; x < 178; x++) { const e = Math.min(x - 142, 177 - x, y - 142, 167 - y); ck.set(x, y, e < 2 ? clampI(R.gold, e ? 3 : 5) : clampI(R.glass, (y % 3 ? 2 : 1.4) + (Math.hypot(x - 152, y - 155) < 5 ? 2.5 : 0) + (Math.abs(y - 155 + (x - 152) * 0.35) < 0.7 && x > 157 ? 3 : 0))); }
for (let k = 0; k < 9; k++) for (const s of [-1, 1]) { const cx = 160 + s * (92 + k % 3 * 11), cy = 146 + (k / 3 | 0) * 10, on = rnd(k, s + 2, 5) > 0.45, rp = [R.amber, R.red, R.glass][k % 3]; for (let y = 0; y < 5; y++) for (let x = 0; x < 6; x++) ck.set(cx + x, cy + y, x === 0 || y === 0 || x === 5 || y === 4 ? R.rubber[1] : clampI(rp, on ? 6 - y * 0.7 : 2)); }
ck.save(A + 'textures/gui/rocket_cockpit.png');

// ---------------------------------------------------------------- smoke: four white 16 x 16 billows (tinted in game: steam, or the ground's own dust)
for (let s = 0; s < 4; s++) {
	const pf = img(16, 16), lobes = Array.from({ length: 6 }, (_, i) => { const a = i / 6 * Math.PI * 2 + rnd(i, s, 40); return [7.5 + Math.cos(a) * 3.2, 7.5 + Math.sin(a) * 3.2, 2.7 + rnd(i, s, 41) * 1.5]; }).concat([[7.5, 7.5, 4]]);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		let d = -9, l = null; for (const q of lobes) { const e = q[2] - Math.hypot(x - q[0], y - q[1]); if (e > d) { d = e; l = q; } } if (d < 0) continue;
		const lit = Math.round(Math.max(0, Math.min(3, 2 - ((x - l[0]) * 0.35 + (y - l[1])) / l[2] * 1.3))), g = [196, 218, 238, 255][lit]; pf.set(x, y, [g, g, g], d < 0.6 ? 150 : 255);
	}
	pf.save(RES + '/assets/projecthero_rocket/textures/particle/puff_' + s + '.png');
}

// ---------------------------------------------------------------- data
const it = s => s[0] === '#' ? { tag: s.slice(1) } : { item: s.includes(':') ? s : 'minecraft:' + s };
const shaped = (id, pattern, key, n = 1, as = id) => json(`${D}recipe/${as}.json`, { type: 'minecraft:crafting_shaped', category: 'misc', pattern, key: Object.fromEntries(Object.entries(key).map(([k, v]) => [k, it(v)])), result: { id: 'projecthero:' + id, count: n } });
const loosely = (id, list, n, as) => json(`${D}recipe/${as}.json`, { type: 'minecraft:crafting_shapeless', category: 'misc', ingredients: list.map(it), result: { id: 'projecthero:' + id, count: n } });
shaped('rocket_pad', ['ICI', 'SRS'], { I: 'iron_ingot', C: 'copper_ingot', S: 'smooth_stone', R: 'redstone' }, 5);
shaped('rocket_engine', ['IKI', 'BFB', 'C C'], { I: 'iron_ingot', K: 'iron_block', B: 'blaze_powder', F: 'blast_furnace', C: 'copper_block' });
shaped('rocket_fins', ['I I', 'IDI', 'K K'], { I: 'iron_ingot', D: 'red_dye', K: 'iron_block' });
shaped('rocket_hull', ['KCK', 'IBI', 'KRK'], { K: 'iron_block', C: 'copper_block', I: 'iron_ingot', B: 'bucket', R: 'redstone_block' });
shaped('rocket_cockpit', ['GLG', 'GPG', 'KWK'], { G: 'glass', L: 'lightning_rod', P: 'compass', K: 'iron_block', W: 'red_wool' });
loosely('rocket_fuel', ['blaze_powder', '#minecraft:coals', '#minecraft:coals', 'redstone'], 2, 'rocket_fuel'); loosely('rocket_fuel', ['lava_bucket', '#minecraft:coals', '#minecraft:coals', 'redstone'], 1, 'rocket_fuel_from_lava');
shaped('distress_signal', [' R ', 'GTG', ' I '], { R: 'redstone', G: 'glass', T: 'redstone_torch', I: 'iron_ingot' }); shaped('distress_signal', ['OO', 'OO'], { O: '#projecthero:space_rubble' }, 1, 'distress_signal_from_rubble');
json(D + 'tags/item/space_rubble.json', { values: ['regolith', 'moon_powder', 'lunar_frost', 'martian_sand', 'cryo_ice'].map(s => 'projecthero:' + s) });
json(D + 'loot_table/blocks/rocket_pad.json', { type: 'minecraft:block', pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: 'projecthero:rocket_pad' }], conditions: [{ condition: 'minecraft:survives_explosion' }] }], random_sequence: 'projecthero:blocks/rocket_pad' });
{ const f = RES + '/data/minecraft/tags/block/mineable/pickaxe.json', s = fs.readFileSync(f, 'utf8'); if (!s.includes('rocket_pad')) fs.writeFileSync(f, s.replace('"projecthero:moon_plaster"', '"projecthero:rocket_pad",' + (s.includes('\r\n') ? '\r\n' : '\n') + '    "projecthero:moon_plaster"')); }

// ---------------------------------------------------------------- sounds, all synthesized
if (!process.argv.includes('nosound')) {
	const MEDAL = path.join(process.env.LOCALAPPDATA, 'Medal'), FF = process.env.FFMPEG || path.join(MEDAL, fs.readdirSync(MEDAL).filter(f => /^recorder-[0-9]/.test(f)).pop(), 'ffmpeg7.exe'), S = 44100, TAU = Math.PI * 2, OUT = RES + '/assets/projecthero_rocket/'; fs.mkdirSync(OUT + 'sounds', { recursive: true });
	let seed = 11; const n1 = () => { seed = (Math.imul(seed, 1103515245) + 12345) & 0x7fffffff; return seed / 0x7fffffff * 2 - 1; };
	const map = (s, f) => Float32Array.from({ length: Math.ceil(s * S) }, (_, i) => f(i / S)), noise = s => map(s, n1), add = (a, b, at = 0, g = 1) => { const o = Math.round(at * S); for (let i = 0; i < b.length && i + o < a.length; i++) a[i + o] += b[i] * g; return a; };
	const svf = (x, f, q, m = 'lp') => { let lo = 0, bp = 0; return x.map((v, i) => { const c = 2 * Math.sin(Math.PI * Math.min(9000, typeof f === 'function' ? f(i / S) : f) / S); lo += c * bp; bp += c * (v - lo - bp / q); return m === 'lp' ? lo : bp / q; }); };
	const env = (t, p) => { for (let i = 1; i < p.length; i++) if (t <= p[i][0]) { const [a, x] = p[i - 1], [b, y] = p[i]; return x + (y - x) * (t - a) / (b - a || 1); } return p[p.length - 1][1]; };
	const save = (name, x, peak = 0.9, fade = 0.03) => { const m = x.reduce((a, v) => Math.max(a, Math.abs(v)), 0), n = x.length, b = Buffer.alloc(44 + n * 2), f = fade * S; b.write('RIFF', 0); b.writeUInt32LE(36 + n * 2, 4); b.write('WAVEfmt ', 8); b.writeUInt32LE(16, 16); b.writeUInt16LE(1, 20); b.writeUInt16LE(1, 22); b.writeUInt32LE(S, 24); b.writeUInt32LE(S * 2, 28); b.writeUInt16LE(2, 32); b.writeUInt16LE(16, 34); b.write('data', 36); b.writeUInt32LE(n * 2, 40); for (let i = 0; i < n; i++) b.writeInt16LE(Math.round(x[i] / m * peak * (f ? Math.min(1, (n - i) / f) : 1) * 32767), 44 + i * 2); const w = path.join(os.tmpdir(), 'rocket_' + name + '.wav'); fs.writeFileSync(w, b); execFileSync(FF, ['-y', '-loglevel', 'error', '-i', w, '-c:a', 'libvorbis', '-q:a', '4', OUT + 'sounds/' + name + '.ogg']); fs.unlinkSync(w); };
	// a burning engine: deep rumble, a torn mid band and crackle
	const burn = s => { const y = svf(svf(noise(s), 95, 0.9), 80, 1).map(v => v * 26); add(y, svf(noise(s), 420, 0.8, 'bp'), 0, 1.5); const cr = map(s, () => Math.random() < 0.0011 ? n1() * 9 : 0); add(y, svf(cr, 1500, 1.4, 'bp'), 0, 2.4); add(y, svf(noise(s), 2600, 0.7, 'bp'), 0, 0.28); return y.map(v => Math.tanh(v * 0.8)); };
	const ring = (s, fs, k, g = 1) => map(s, t => fs.reduce((a, f, i) => a + Math.sin(TAU * f * t) * Math.exp(-t * k * (1 + i * 0.3)), 0) * g), thud = (s, a, b, k) => map(s, t => Math.sin(TAU * (b * t + (a - b) / k * (1 - Math.exp(-k * t)))) * Math.exp(-t * 4 / s));
	save('beep', map(0.28, t => Math.tanh(1.6 * Math.sin(TAU * 880 * t)) * env(t, [[0, 0], [0.005, 1], [0.12, 0.85], [0.26, 0]]) + 0.25 * Math.sin(TAU * 1760 * t) * Math.exp(-t * 14)), 0.6);
	{ const x = burn(4.6), o = Math.round(0.6 * S), n = x.length - o, y = x.slice(0, n); for (let i = 0; i < o; i++) { const k = i / o; y[i] = x[i] * Math.sqrt(k) + x[n + i] * Math.sqrt(1 - k); } save('engine', y, 0.85, 0); } // seamless
	{ const y = burn(3.4).map((v, i) => v * env(i / S, [[0, 0], [0.5, 0], [0.62, 1], [1.3, 0.8], [3.3, 0]])); add(y, svf(noise(0.6), t => 900 + 5000 * t, 2, 'bp').map((v, i) => v * env(i / S, [[0, 0], [0.5, 1], [0.6, 0]])), 0, 0.9); for (let i = 0; i < 4; i++) add(y, ring(0.03, [3100], 90), 0.1 + i * 0.1, 0.5); add(y, thud(1.4, 140, 28, 12), 0.55, 1.4); save('ignite', y, 0.95, 0.3); }
	{ const y = map(1.8, () => 0); add(y, thud(0.8, 110, 34, 16), 0, 1.4); add(y, ring(0.7, [196, 311, 523], 9), 0.02, 0.2); add(y, ring(0.5, [233, 390], 12), 0.16, 0.14); add(y, svf(noise(1.5), t => 5200 - 2600 * t, 1, 'bp').map((v, i) => v * Math.exp(-i / S * 3)), 0.22, 0.8); save('land', y, 0.95, 0.2); }
	{ const y = map(0.9, () => 0); add(y, ring(0.5, [420, 1130, 1870], 22), 0, 0.5); add(y, thud(0.35, 150, 55, 20), 0, 1); for (let i = 0; i < 6; i++) add(y, ring(0.04, [1700 + i * 60, 2600], 70), 0.22 + i * 0.055, 0.4); add(y, ring(0.3, [330, 910], 20), 0.56, 0.5); save('clamp', y, 0.85); }
	{ const y = map(0.85, () => 0); add(y, svf(noise(0.5), t => 3800 - 3000 * t, 1.4, 'bp').map((v, i) => v * env(i / S, [[0, 0], [0.03, 1], [0.45, 0]])), 0, 1); add(y, thud(0.3, 130, 60, 18), 0.46, 1.2); add(y, ring(0.3, [260, 540], 18), 0.46, 0.4); save('hatch', y, 0.8); }
	json(OUT + 'sounds.json', Object.fromEntries([['beep', 24], ['ignite', 96], ['engine', 96], ['land', 48], ['clamp', 24], ['hatch', 16]].map(([k, d]) => [k, { subtitle: 'subtitles.projecthero.rocket.' + k, sounds: [{ name: 'projecthero_rocket:' + k, attenuation_distance: d }] }])));
}
// ---------------------------------------------------------------- a look at it all
if (process.argv[2] && process.argv[2] !== 'nosound') { const cv = new Canvas(1280, 900), big = (t, k, x0, y0) => { for (let y = 0; y < t.h * k; y++) for (let x = 0; x < t.w * k; x++) { const s = ((y / k | 0) * t.w + (x / k | 0)) * 4, d = ((y0 + y) * 1280 + x0 + x) * 4; if (t.px[s + 3]) t.px.copy(cv.px, d, s, s + 3); } }; big(pad, 5, 0, 0); big(loose, 8, 410, 0); big(side, 8, 550, 0); sheet.forEach((t, i) => big(t, 8, 410 + i % 6 * 140, 140 + (i / 6 | 0) * 135)); big(ck, 2, 420, 480); cv.save(process.argv[2]); }
