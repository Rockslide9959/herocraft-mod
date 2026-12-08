// v0.18.2 Trials of Ares: colours and paint strokes of the gladiator models, on top of the Moon boss kit (concepts_moon_boss/kit.js).
'use strict';
const kit = require('../concepts_moon_boss/kit.js'), { RAMP, L } = kit;
const hex = a => a.map(h => [0, 2, 4].map(i => parseInt(h.slice(i, i + 2), 16)));
const ramp = (n, base, soft, list) => { RAMP[n] = hex(list); RAMP[n].base = base; RAMP[n].soft = soft; };
ramp('mskin', 4.8, true, ['1c0509', '33090d', '4f1111', '701c16', '8f2b1c', 'aa3f26', 'c05734', 'd37349', 'e59a6c']); // martian skin
ramp('mscar', 5.6, true, ['3a0d10', '5c1a18', '7d2c24', '9b4434', 'b5604a', 'c97d64', 'd99a80', 'e6b69d', 'f0d0bb']);
ramp('bronze', 4.6, false, ['1d0f09', '341c0c', '523010', '754816', '9a6520', 'bd852f', 'dba747', 'f0c86c', 'fde7a2']);
ramp('crim', 4.4, false, ['160309', '2a0510', '450916', '660e1b', '8a1620', 'b02228', 'd23a35', 'ec6650', 'ffa583']); // crimsonite
ramp('steel', 4.6, false, ['0e0f14', '1a1b22', '2b2c35', '40414b', '5a5a63', '77767c', '98959a', 'bab6b6', 'ded9d4']);
ramp('leather', 4.4, true, ['120907', '1f110c', '301b12', '442818', '5b3820', '744a2b', '8f623b', 'aa7d51', 'c49b70']);
ramp('cloth', 4.6, true, ['17050b', '280812', '3f0c19', '5a1120', '761a27', '92282f', 'ab3d3c', 'c25b51', 'd5806f']);
ramp('fur', 4.2, true, ['0f0a09', '1b1311', '2b1f1a', '3f2e25', '574132', '705743', '8b7058', 'a88c71', 'c4ab8e']);
ramp('tusk', 5.6, false, ['2b1d17', '483423', '6b5233', '8f7449', 'b19865', 'cdb888', 'e2d4ab', 'f1e8cd', 'fbf7e8']);
ramp('void', 1, true, ['060306', '0b0509', '12080d', '1a0c12', '241118', '30181f', '3d2028', '4a2a31', '58353b']);
ramp('sand', 4.8, true, ['2a1009', '451b0e', '632a15', '833c1e', 'a2522b', 'bd6c3d', 'd28a57', 'e4aa79', 'f2cba0']);
ramp('horny', 4.4, false, ['170c0a', '27150f', '3c2217', '553423', '704a33', '8c6448', 'aa8364', 'c8a688', 'e6cdb2']);
ramp('crystal', 5, false, ['3a0214', '63061f', '930c29', 'c21a30', 'e83a3a', 'ff6650', 'ff9675', 'ffc5a4', 'fff0dc']);
const GLOW = { amber: [255, 190, 64], amberL: [255, 236, 150], amberD: [214, 110, 28], red: [255, 74, 48], redD: [176, 24, 30], hot: [255, 214, 160], blue: [110, 200, 255], blueD: [40, 110, 200], green: [150, 255, 140] };
// ---------------------------------------------------------------- strokes
const FX = {
	rivets: (n = 4, e = 2) => F => { if (F.w < 8 || F.h < 6) return; for (let i = 0; i < n; i++) for (const y of [e, F.h - 1 - e]) { const x = e + Math.round(i * (F.w - 1 - 2 * e) / (n - 1)); F.add(x, y, 2); F.add(x + 1, y + 1, -2); F.add(x, y + 1, -1); } },
	trim: (t = 2, mat = 'bronze') => F => { for (let y = 0; y < F.h; y++) for (let x = 0; x < F.w; x++) { const e = Math.min(x, y, F.w - 1 - x, F.h - 1 - y); if (e < t) { F.set(x, y, 4.2 + (y < t || x < t ? 2 : 0) - (e === t - 1 ? 1 : 0) + F.n[1], mat); } else if (e === t) F.add(x, y, -1.6); } },
	bandB: (t = 2, mat = 'bronze') => F => { if (F.f === 'up' || F.f === 'down') return; for (let y = F.h - t; y < F.h; y++) for (let x = 0; x < F.w; x++) F.set(x, y, y === F.h - t ? 6.4 : 4.4, mat); for (let x = 0; x < F.w; x++) F.add(x, F.h - t - 1, -1.6); },
	bandT: (t = 2, mat = 'bronze') => F => { if (F.f === 'up' || F.f === 'down') return; for (let y = 0; y < t; y++) for (let x = 0; x < F.w; x++) F.set(x, y, y === 0 ? 6.6 : 4.4, mat); for (let x = 0; x < F.w; x++) F.add(x, t, -1.8); },
	dents: (n = 3) => F => { const R = F.rnd; if (F.w * F.h < 60) return; for (let i = 0; i < n; i++) { let x = R() * F.w, y = R() * F.h; const d = R() < 0.5 ? 1 : -1, l = 2 + R() * 7; for (let j = 0; j < l; j++) { F.add(x, y, -1.5); F.add(x, y + 1, 1.2); x += d; y += 0.6; } } },
	fibres: (step = 3, k = 1) => F => { for (let x = 0; x < F.w; x++) for (let y = 0; y < F.h; y++) { const q = (x + Math.round(Math.sin(y * 0.3 + F.c.seed) * 0.6)) % step; F.add(x, y, q === 0 ? -1.1 * k : q === 1 ? 0.7 * k : 0); } },
	weave: () => F => { for (let y = 0; y < F.h; y++) for (let x = 0; x < F.w; x++) F.add(x, y, ((x + y) & 1) ? 0.35 : -0.35); },
	wrap: (s = 3) => F => { if (F.f === 'up' || F.f === 'down') return; for (let y = 0; y < F.h; y++) for (let x = 0; x < F.w; x++) { const q = (y + Math.floor(x * 0.35)) % s; F.add(x, y, q === 0 ? -1.5 : q === 1 ? 0.9 : 0); } },
	muscle: (n = 2, k = 1) => F => { if (F.f === 'up' || F.f === 'down' || F.h < 8) return; for (let i = 1; i <= n; i++) { const x0 = F.w * i / (n + 1); for (let y = 1; y < F.h - 1; y++) { const x = x0 + Math.sin(y / F.h * Math.PI) * (i % 2 ? 1.2 : -1.2); F.add(x, y, -0.9 * k); F.add(x + 1, y, 0.5 * k); } } },
	scars: (n = 2, len = 9) => F => { const R = F.rnd; if (F.w < 8 || F.h < 8) return; for (let i = 0; i < n; i++) { let x = 2 + R() * (F.w - 5), y = 1 + R() * (F.h * 0.6); const dx = (R() - 0.5) * 1.2, dy = 0.7; const l = len * (0.5 + R() * 0.7); for (let j = 0; j < l; j++) { const e = Math.min(j, l - j); F.set(x, y, e < 1.5 ? 4 : 6, 'mscar'); F.add(x + 1, y, -1.4); x += dx; y += dy; } } },
	all: (...f) => F => f.forEach(q => q && q(F)),
	on: (faces, f) => F => { if (faces.split(' ').includes(F.f)) f(F); },
	map: (rows, pal, ox = null, oy = 0) => F => { const w = rows[0].length, x0 = ox == null ? Math.floor((F.w - w) / 2) : ox; rows.forEach((r, y) => [...r].forEach((ch, x) => { const p = pal[ch]; if (!p || !F.in(x0 + x, oy + y)) return; if (p.g) F.glow[(oy + y) * F.w + x0 + x] = p.g; else F.set(x0 + x, oy + y, p[0], p[1]); })); },
	glowAll: g => F => { for (let i = 0; i < F.w * F.h; i++) F.glow[i] = typeof g === 'function' ? g(i % F.w, Math.floor(i / F.w), F) : g; },
	facets: () => F => { const R = F.rnd, k = R() * 3; for (let y = 0; y < F.h; y++) for (let x = 0; x < F.w; x++) { const d = x / F.w - 0.45 + (y / F.h - 0.5) * 0.35; F.add(x, y, d < 0 ? 1 : -1); if (Math.abs(d) < 0.6 / F.w) F.add(x, y, 2); if (((x + y * 2 + Math.floor(k * 5)) % 17) === 0) F.add(x, y, 1.2); } },
};
module.exports = { ...kit, FX, GLOW, V: L };
