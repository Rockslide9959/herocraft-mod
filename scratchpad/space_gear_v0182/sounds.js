// v0.18.2 Space Suit + Oxygen Filler sounds, all synthesized. node scratchpad/space_gear_v0182/sounds.js
'use strict';
const fs = require('fs'), path = require('path'), os = require('os'), { execFileSync } = require('child_process');
const MEDAL = path.join(process.env.LOCALAPPDATA, 'Medal'), FF = process.env.FFMPEG || path.join(MEDAL, fs.readdirSync(MEDAL).filter(f => /^recorder-[0-9]/.test(f)).pop(), 'ffmpeg7.exe'), R = 44100;
const OUT = path.join(__dirname, '../../src/main/resources/assets/projecthero/sounds/space'); fs.mkdirSync(OUT, { recursive: true });
let seed = 11; const rnd = () => { seed = (Math.imul(seed, 1103515245) + 12345) & 0x7fffffff; return seed / 0x7fffffff * 2 - 1; }, TAU = Math.PI * 2, cl = (v, a, b) => Math.max(a, Math.min(b, v));
const map = (s, f) => { const b = new Float32Array(Math.round(s * R)); for (let i = 0; i < b.length; i++) b[i] = f(i / R); return b; };
const env = (t, p) => { for (let i = 1; i < p.length; i++) if (t <= p[i][0]) { const [a, x] = p[i - 1], [b, y] = p[i]; return x + (y - x) * (t - a) / (b - a || 1); } return p[p.length - 1][1]; };
function svf(x, f, q, mode) { let lo = 0, bp = 0; return x.map((v, i) => { const c = 2 * Math.sin(Math.PI * cl(typeof f === 'function' ? f(i / R) : f, 10, 7000) / R); lo += c * bp; const hi = v - lo - bp / q; bp += c * hi; return mode === 'bp' ? bp / q : mode === 'hp' ? hi : lo; }); }
const mix = (...l) => l[0][0].map((_, i) => l.reduce((s, [b, g]) => s + (b[i] || 0) * g, 0));
// the end folded over the start, so it loops without a seam
const loop = (x, s) => { const n = Math.round(s * R), L = x.length - n, y = x.slice(0, L); for (let i = 0; i < n; i++) { const k = i / n; y[i] = x[i] * Math.sqrt(k) + x[L + i] * Math.sqrt(1 - k); } return y; };
function save(name, x, peak, fade = 0.02) {
	let m = 0; for (const v of x) m = Math.max(m, Math.abs(v)); const n = x.length, b = Buffer.alloc(44 + n * 2); b.write('RIFF', 0); b.writeUInt32LE(36 + n * 2, 4); b.write('WAVEfmt ', 8); b.writeUInt32LE(16, 16); b.writeUInt16LE(1, 20); b.writeUInt16LE(1, 22); b.writeUInt32LE(R, 24); b.writeUInt32LE(R * 2, 28); b.writeUInt16LE(2, 32); b.writeUInt16LE(16, 34); b.write('data', 36); b.writeUInt32LE(n * 2, 40);
	for (let i = 0; i < n; i++) b.writeInt16LE(Math.round(x[i] / m * peak * (fade ? Math.min(1, (n - i) / (fade * R)) : 1) * 32767), 44 + i * 2);
	const w = path.join(os.tmpdir(), 'spacegear_' + name + '.wav'); fs.writeFileSync(w, b); execFileSync(FF, ['-y', '-loglevel', 'error', '-i', w, '-c:a', 'libvorbis', '-q:a', '4', path.join(OUT, name + '.ogg')]); fs.unlinkSync(w); console.log(name, (n / R).toFixed(2));
}
const noise = s => map(s, rnd);
// cold gas: a soft airy rush with a little flutter
{ const s = 2.3, n = noise(s); save('suit_jet', loop(mix([svf(svf(n, 1500, 0.7, 'lp'), 260, 0.7, 'hp').map((v, i) => v * (1 + 0.14 * Math.sin(TAU * 11 * i / R) + 0.08 * Math.sin(TAU * 17 * i / R))), 1], [svf(noise(s), 210, 1.4, 'bp'), 1.1]), 0.3), 0.7, 0); }
// in through the regulator, a click of the valve, out
for (const [k, p] of [[1, 1], [2, 0.92]]) { const s = 2.5; save('suit_breath' + k, mix([svf(noise(s), t => p * env(t, [[0, 700], [0.9, 1250], [1.1, 800], [2.4, 420]]), 1.6, 'bp').map((v, i) => v * env(i / R, [[0, 0], [0.35, 0.8], [0.8, 0.6], [1.0, 0], [1.22, 0], [1.4, 1], [1.8, 0.5], [2.4, 0]])), 1], [svf(noise(s), 2300, 5, 'bp').map((v, i) => v * Math.exp(-Math.abs(i / R - 1.2) * 160)), 0.5]), 0.6); }
// a magnet grabbing rock: a thunk, a ring, a hum dying off
save('suit_clamp', map(0.5, t => Math.sin(TAU * (70 * t + 2.2 * (1 - Math.exp(-t * 40)))) * Math.exp(-t * 16) + (0.22 * Math.sin(TAU * 1130 * t) + 0.14 * Math.sin(TAU * 1870 * t)) * Math.exp(-t * 26) + rnd() * 0.5 * Math.exp(-t * 130) + 0.1 * Math.sin(TAU * 100 * t) * Math.exp(-t * 7)), 0.8);
// the filler: two strokes of a piston over a small fan, 2 s, matches the 40 tick repeat
{ const s = 2, st = t => (t % 1), n1 = svf(noise(s), t => 350 + 500 * Math.max(0, Math.sin(TAU * st(t))), 1.5, 'bp'); save('filler_pump', mix([n1.map((v, i) => { const t = st(i / R); return v * (0.2 + (t < 0.5 ? Math.sin(Math.PI * t / 0.5) : 0.55 * Math.sin(Math.PI * (t - 0.5) / 0.5))); }), 1], [map(s, t => { const q = st(t); return Math.sin(TAU * 62 * q) * Math.exp(-q * 14) + (q > 0.5 ? 0.5 * Math.sin(TAU * 88 * (q - 0.5)) * Math.exp(-(q - 0.5) * 20) : 0); }), 0.5], [map(s, t => Math.sin(TAU * 120 * t) + 0.4 * Math.sin(TAU * 240 * t)), 0.045]), 0.6, 0.01); }
save('filler_hiss', svf(noise(0.9), t => env(t, [[0, 5200], [0.9, 2400]]), 0.9, 'bp').map((v, i) => v * env(i / R, [[0, 0], [0.02, 1], [0.3, 0.5], [0.85, 0]])), 0.6);
