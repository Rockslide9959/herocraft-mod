// v0.18.2: the Moon villages' sounds, synthesised (no samples): soft Moonfolk voices, the Air Veil, the Bone Horn, the Maw's rumble.
// node scratchpad/v0182/moon_village_sounds.js <ffmpeg with libvorbis>
'use strict';
const fs = require('fs'), path = require('path'), os = require('os'), { execFileSync } = require('child_process');
const FF = process.argv[2], SR = 44100, OUT = path.join(__dirname, '..', '..', 'src/main/resources/assets/projecthero/sounds/moon');
fs.mkdirSync(OUT, { recursive: true });
let sd = 7; const rnd = () => (sd = (Math.imul(sd, 1664525) + 1013904223) >>> 0) / 4294967296;
const env = (t, d, a, r) => Math.max(0, Math.min(1, t / a, (d - t) / r));
function out(name, dur, f, peak = 0.8) {
  const n = Math.floor(dur * SR), x = new Float64Array(n); let m = 1e-9;
  for (let i = 0; i < n; i++) x[i] = f(i / SR, i);
  // a small cave echo
  for (const [d, g] of [[0.083, 0.22], [0.137, 0.16], [0.211, 0.1]]) for (let i = Math.floor(d * SR); i < n; i++) x[i] += x[i - Math.floor(d * SR)] * g;
  for (const v of x) m = Math.max(m, Math.abs(v));
  const b = Buffer.alloc(44 + n * 2); b.write('RIFF', 0); b.writeUInt32LE(36 + n * 2, 4); b.write('WAVEfmt ', 8); b.writeUInt32LE(16, 16); b.writeUInt16LE(1, 20); b.writeUInt16LE(1, 22); b.writeUInt32LE(SR, 24); b.writeUInt32LE(SR * 2, 28); b.writeUInt16LE(2, 32); b.writeUInt16LE(16, 34); b.write('data', 36); b.writeUInt32LE(n * 2, 40);
  for (let i = 0; i < n; i++) b.writeInt16LE(Math.round(x[i] / m * peak * Math.min(1, (n - i) / 2000) * 32767), 44 + i * 2);
  const w = path.join(os.tmpdir(), 'moon_' + name + '.wav'); fs.writeFileSync(w, b);
  execFileSync(FF, ['-y', '-loglevel', 'error', '-i', w, '-c:a', 'libvorbis', '-q:a', '4', path.join(OUT, name + '.ogg')]);
}
// a hummed voice: notes [start, length, from Hz, to Hz]; a throat (harmonics under a moving formant) and a little breath
function voice(name, dur, notes, open = 520, peak = 0.7) {
  const ph = notes.map(() => 0); let lp = 0;
  out(name, dur, t => {
    let s = 0; lp += (rnd() * 2 - 1 - lp) * 0.12;
    notes.forEach(([a, d, f0, f1], k) => { const u = (t - a) / d; if (u < 0 || u > 1) return; const f = (f0 + (f1 - f0) * u * u * (3 - 2 * u)) * (1 + 0.012 * Math.sin(t * 34)); ph[k] += f / SR * 2 * Math.PI;
      const F = open * (0.75 + 0.5 * Math.sin(u * Math.PI)), e = Math.sin(u * Math.PI) ** 0.6; let v = 0; for (let h = 1; h < 12; h++) v += Math.sin(ph[k] * h) / h * (0.15 + Math.exp(-(((h * f - F) / 260) ** 2)) + 0.4 * Math.exp(-(((h * f - 1500) / 400) ** 2))); s += e * (v + lp * 0.5); });
    return s; }, peak);
}
voice('hum1', 1.6, [[0, 0.7, 196, 220], [0.65, 0.8, 262, 233]], 460, 0.5);
voice('hum2', 1.5, [[0, 0.5, 233, 208], [0.5, 0.35, 208, 262], [0.8, 0.6, 247, 220]], 500, 0.5);
voice('hum3', 1.2, [[0, 1.1, 185, 247]], 430, 0.5);
voice('yes1', 0.75, [[0, 0.25, 220, 247], [0.22, 0.42, 294, 330]], 640);
voice('yes2', 0.7, [[0, 0.6, 247, 370]], 660);
voice('no1', 0.8, [[0, 0.3, 247, 220], [0.3, 0.42, 196, 156]], 420);
voice('hurt1', 0.45, [[0, 0.38, 392, 262]], 820); voice('hurt2', 0.45, [[0, 0.36, 349, 220]], 780);
voice('death', 1.5, [[0, 0.4, 370, 294], [0.35, 1, 262, 110]], 560);
voice('cheer1', 1.5, [[0, 0.5, 294, 440], [0.12, 0.6, 247, 370], [0.5, 0.8, 392, 494], [0.62, 0.75, 330, 392]], 800);
voice('cheer2', 1.4, [[0, 0.4, 330, 392], [0.35, 0.9, 440, 587], [0.4, 0.85, 294, 440]], 850);
out('veil', 1.1, t => [880, 1318.5, 1760, 2637, 3520].reduce((s, f, k) => s + Math.sin(2 * Math.PI * f * t * (1 + 0.002 * Math.sin(t * 9 + k))) * Math.exp(-t * (2.5 + k)) * Math.min(1, Math.max(0, t - k * 0.04) * 30) / (k + 1.5), 0), 0.5);
{ let p = 0, lp = 0; out('horn', 4.6, t => { // an old bone horn: breathy start, a long low note that lifts, falls away
  const d = 4.2, u = t / d; if (u > 1) return 0; const f = 73.4 * (u < 0.12 ? 0.82 + u * 1.5 : u > 0.82 ? 1 - (u - 0.82) * 0.7 : 1 + 0.5 * Math.max(0, Math.min(1, (u - 0.35) * 14)) - 0.5 * Math.max(0, Math.min(1, (u - 0.72) * 14))) * (1 + 0.006 * Math.sin(t * 28));
  p += f / SR * 2 * Math.PI; lp += (rnd() * 2 - 1 - lp) * 0.2; const e = env(t, d, 0.28, 0.9), br = 0.35 + 0.65 * e; let s = 0; for (let h = 1; h < 26; h++) s += Math.sin(p * h + 0.3 * Math.sin(p)) / h ** (1.5 - 0.55 * br) * (1 + 0.9 * Math.exp(-(((h * f - 420) / 180) ** 2))); return e * (s + lp * 0.5); }, 0.9); }
{ let a = 0, b = 0, p = 0; out('rumble', 7, t => { // stone grinding far down, then something that breathes
  const n = rnd() * 2 - 1; a += (n - a) * 0.008; b += (n - b) * 0.03; p += (31 + 5 * Math.sin(t * 1.1) - t) / SR * 2 * Math.PI; const g = env(t, 7, 1.2, 2.6);
  const growl = Math.sin(p) + 0.6 * Math.sin(2 * p + 0.8 * Math.sin(p * 0.5)) + 0.5 * Math.sin(3 * p) + 0.3 * Math.sin(5 * p); return g * (a * 16 * (0.7 + 0.3 * Math.sin(t * 5.3)) + b * 2.2 * Math.abs(Math.sin(t * 2.1 + Math.sin(t * 3))) + growl * 0.5 * Math.max(0, Math.sin((t - 1.4) * 0.75)) * (0.75 + 0.25 * Math.sin(t * 47))); }, 0.95); }
