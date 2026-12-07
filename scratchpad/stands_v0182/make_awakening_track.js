// The awakening's one continuous track, made from the user's own clip: node make_awakening_track.js <ffmpeg> [previewDir]
// The clip's calm music is a 4.73 s phrase. Its music below 400 Hz is free of voices and used as it is; the held notes above that are
// played again from their measured pitches. Four phrases carry the scene to the fingernails, every whisper on its own beat; then the
// clip's loud bars, the fourth whisper (the carving) and "chumimi", joined bar to bar.
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = process.argv[2], PRE = process.argv[3], SR = 44100, OUT = 'src/main/resources/assets/projecthero/sounds/stand/tusk/';
const raw = execFileSync(FF, ['-loglevel', 'error', '-i', path.join(__dirname, 'movere_crus_whole.ogg'), '-ac', '1', '-ar', '' + SR, '-f', 'f32le', '-'], { maxBuffer: 1 << 28 });
const clip = new Float32Array(raw.buffer.slice(raw.byteOffset, raw.byteOffset + raw.length));
function fft(re, im) {
	const n = re.length;
	for (let i = 1, j = 0; i < n; i++) { let b = n >> 1; for (; j & b; b >>= 1) j ^= b; j ^= b; if (i < j) { [re[i], re[j]] = [re[j], re[i]]; [im[i], im[j]] = [im[j], im[i]]; } }
	for (let l = 2; l <= n; l <<= 1) { const C = [], D = []; for (let k = 0; k < l / 2; k++) { C.push(Math.cos(-2 * Math.PI * k / l)); D.push(Math.sin(-2 * Math.PI * k / l)); } for (let i = 0; i < n; i += l) for (let k = 0; k < l / 2; k++) { const p = i + k, q = p + l / 2, r = re[q] * C[k] - im[q] * D[k], t = re[q] * D[k] + im[q] * C[k]; re[q] = re[p] - r; im[q] = im[p] - t; re[p] += r; im[p] += t; } }
}
const sm = (a, b, x) => { x = Math.max(0, Math.min(1, (x - a) / (b - a))); return x * x * (3 - 2 * x); };
/** Zero-phase low pass with a soft edge lo..hi. */
function low(x, lo, hi) { const N = 1 << 20, re = new Float64Array(N), im = new Float64Array(N); re.set(x); fft(re, im); for (let k = 0; k < N; k++) { const g = 1 - sm(lo, hi, Math.min(k, N - k) * SR / N); re[k] *= g; im[k] *= -g; } fft(re, im); return Float32Array.from(re.subarray(0, x.length), v => v / N); }
const P = 4.73, lows = low(clip, 375, 415), db = v => Math.pow(10, v / 20);
// the held notes: [from, to, Hz, dB], clip time
const NOTES = [[-0.1, 1.5, 467.5, -18.5], [-0.1, 1.35, 701, -27], [-0.1, 1.2, 935, -43], [1.3, 3.65, 440, -21.5], [1.6, 3.6, 552, -28.5], [1.6, 3.6, 880, -45], [3.6, 4.3, 528, -31], [3.6, 4.35, 466, -33], [3.65, 4.0, 622, -35],
	[4.2, 6.3, 467.5, -19], [4.25, 6.0, 699, -27.5], [4.3, 6.0, 935, -43], [6.15, 6.5, 528, -33], [6.2, 8.6, 440, -18], [6.4, 8.6, 658.5, -38], [6.6, 8.6, 1097, -44], [8.35, 9.1, 528, -31], [8.35, 9.1, 466, -33], [8.95, 9.6, 467.5, -18.5], [8.95, 9.6, 701, -27]];
/** Clip seconds 0..2P without the voices. After 8.35 s the clip's loud part begins: there the first phrase answers instead. */
const calm = new Float32Array(Math.ceil((2 * P + 0.2) * SR));
for (let i = 0; i < calm.length; i++) {
	const t = i / SR, k = sm(8.2, 8.36, t), j = i - Math.round(P * SR); let v = (k < 1 ? lows[i] * Math.cos(k * Math.PI / 2) : 0) + (k > 0 ? lows[j] * Math.sin(k * Math.PI / 2) : 0);
	for (const [a, b, f, d] of NOTES) if (t > a && t < b) v += Math.sin(2 * Math.PI * f * t + 0.35 * Math.sin(2 * Math.PI * 4.6 * t + f)) * db(d + (d < -30 && d > -36 ? 4.5 : 1.5)) * sm(a, a + 0.14, t) * (1 - sm(b - 0.22, b, t)) * (1 + 0.07 * Math.sin(2 * Math.PI * 5.3 * t + f));
	calm[i] = v;
}
const LEN = 29.1, T1 = 4 * P;
const whisper = [[2.62, 5.14], [2 * P + 0.0, 2 * P + 2.5], [2 * P + 5.22, 2 * P + 7.6]]; // output seconds where the clip itself plays
const out = new Float32Array(Math.ceil(LEN * SR)), at = (x, i) => i >= 0 && i < x.length ? x[i] : 0;
for (let i = 0; i < T1 * SR + 4410; i++) { // the calm part
	const t = i / SR; let w = 0; whisper.forEach(([a, b]) => { w = Math.max(w, sm(a, a + 0.12, t) * (1 - sm(b - 0.12, b, t))); });
	const c = i % Math.round(2 * P * SR), wrap = c < 2205 && i > 4410 ? sm(0, 0.05, c / SR) : 1; // round the double phrase once
	const bed = calm[c] * Math.sin(wrap * Math.PI / 2) + (wrap < 1 ? calm[c + Math.round(2 * P * SR)] * Math.cos(wrap * Math.PI / 2) : 0);
	out[i] = (at(clip, c) * w + bed * (1 - w)) * sm(0, 0.12, t) * Math.cos(sm(T1 - 0.02, T1 + 0.06, t) * Math.PI / 2);
}
const put = (src, from, to, o, fi, fo) => { for (let i = Math.round((from - fi) * SR); i < (to + fo) * SR; i++) { const t = i / SR, g = Math.sin(sm(from - fi, from + fi, t) * Math.PI / 2) * Math.cos(sm(to - fo, to + fo, t) * Math.PI / 2), q = Math.round((t - from + o) * SR); if (q >= 0 && q < out.length) out[q] += at(src, i) * g; } };
put(clip, 11.6, 14.1, T1, 0.04, 0.12); // the fingernails
put(calm, 7.03, 7.6, T1 + 2.5, 0.12, 0.05); // the carving (the third whisper ends in here: without it)
put(clip, 7.6, 11.65, T1 + 3.07, 0.05, 0.04);
put(clip, 14.15, 16.9, T1 + 2.5 + 4.62, 0.04, 0.02); // "chumimi"
// a little room after the last note
const tail = [0.043, 0.071, 0.097, 0.131, 0.173]; for (let i = Math.round(28 * SR); i < out.length; i++) for (const d of tail) out[i] += out[i - Math.round(d * SR)] * 0.085;
let peak = 0; for (let i = 0; i < out.length; i++) { out[i] *= 1 - sm(LEN - 0.35, LEN - 0.01, i / SR); peak = Math.max(peak, Math.abs(out[i])); }
console.log('peak', peak.toFixed(3), 'joins at', T1.toFixed(2), (T1 + 2.5).toFixed(2), (T1 + 7.12).toFixed(2));
const ogg = (x, file, q = '5') => execFileSync(FF, ['-y', '-loglevel', 'error', '-f', 'f32le', '-ar', '' + SR, '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', q, '-map_metadata', '-1', file], { input: Buffer.from(x.buffer, x.byteOffset, x.byteLength) });
// the clip's own "chumimi" is over full scale: 1 dB off everything, and a soft knee for what is left over 0.7
for (let i = 0; i < out.length; i++) { const a = Math.abs(out[i] * 0.89); out[i] = Math.sign(out[i]) * (a < 0.7 ? a : 0.7 + 0.27 * Math.tanh((a - 0.7) / 0.27)); }
ogg(out, OUT + 'awakening.ogg');
// its bounces: a soft round tap with a small bend, on notes of the same chord
const tap = (f, bend, len, n) => { const x = new Float32Array(Math.round(len * SR)); let ph = 0, lp = 0, s = n * 7919; for (let i = 0; i < x.length; i++) { const t = i / SR, u = t / len; ph += 2 * Math.PI * f * (1 + bend * Math.exp(-t * 22)) / SR; s = (s * 16807) % 2147483647; lp += ((s / 1073741823 - 1) - lp) * 0.06; x[i] = (Math.sin(ph) * 0.42 + Math.sin(ph * 2) * 0.05 * Math.exp(-t * 60) + lp * 0.5 * Math.exp(-t * 130)) * sm(0, 0.006, t) * Math.exp(-u * 5) * (1 - sm(0.8, 1, u)); } return x; };
[[440, 0.28, 0.2], [554, 0.22, 0.18], [659, 0.2, 0.16]].forEach(([f, b, l], i) => ogg(tap(f, b, l, i + 1), OUT + `bounce_${i + 1}.ogg`));
[[440, -0.3, 0.14], [554, -0.26, 0.13]].forEach(([f, b, l], i) => ogg(tap(f, b, l, i + 5), OUT + `hop_${i + 1}.ogg`));
if (PRE) fs.writeFileSync(PRE + '/track.f32', Buffer.from(out.buffer));
