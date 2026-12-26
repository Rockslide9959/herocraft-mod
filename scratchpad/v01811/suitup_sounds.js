// v0.18.11: cuts the Iron Man suit-up sounds out of the user's film reel ("All Iron Man Suit Up Scenes (2008-2019)", in Downloads; the
// video itself is never committed) into assets/projecthero/sounds/ironman/suitup/*.ogg, and writes their events (sounds.json) and
// subtitles (en_us.json). This table is the source for docs/IRONMAN_SUITUP_SOUNDS.md.
//
//   node scratchpad/v01811/suitup_sounds.js "<video or wav>" [only]      (from the repo root)
//
// How one is cut: `perc` splits sharp hits from held notes (median filter over time against median over pitch) and drops the held
// ones, which is how the score goes; `harm` keeps only the held part (a rising reactor tone without the clicks over it); `noise`
// measures the background in a nearby stretch and takes it off; hp / lp are filters; `rate` below 1 plays it lower and slower.
// Every file: mono, 44.1 kHz, Vorbis q4, faded at both ends, loudest 50 ms at -15 dBFS, peak at most -1.5 dBFS.
const { execFileSync } = require('child_process');
const fs = require('fs'), path = require('path'), os = require('os');
const FF = process.env.FFMPEG || 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const RES = path.join(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'projecthero');
const OUT = path.join(RES, 'sounds', 'ironman', 'suitup');
const SR = 44100;

/** event -> { sub: subtitle, far: attenuation blocks, cuts: [{ a, b (s in the reel), at: what is on screen, ...filters }] } */
const T = {
	arm_servo: { sub: 'Robot arm whirs', far: 20, cuts: [
		{ a: 99.45, b: 100.02, hp: 380, noise: [99.26, 99.42], at: "helmet's motors, Iron Man 2" },
		{ a: 149.2, b: 149.7, hp: 900, noise: [149.05, 149.2], at: 'tower arms take the chest off' },
		{ a: 406.62, b: 406.96, hp: 900, noise: [406.96, 407.3], in: .03, at: 'standing suit lifts its arm' },
		{ a: 3.0, b: 3.4, hp: 900, noise: [4, 4.3], in: .04, at: 'forearm motors on the bench, 2008' },
		{ a: 403.4, b: 404.05, hp: 700, noise: [404.1, 404.4], at: 'standing suit shuts, motors' } ] },
	bolt: { sub: 'Bolt driven in', far: 16, cuts: [
		{ a: 411.89, b: 411.99, hp: 160, perc: 1, at: 'glove locks on the wrist' },
		{ a: 412.165, b: 412.28, hp: 160, perc: 1, at: 'glove locks on the wrist' },
		{ a: 412.39, b: 412.51, hp: 160, perc: 1, at: 'glove locks on the wrist' },
		{ a: 413.02, b: 413.13, hp: 160, perc: 1, at: 'glove locks on the wrist' },
		{ a: 148.775, b: 148.86, hp: 200, perc: 1, at: 'chest unlatched at the tower' } ] },
	ratchet: { sub: 'Bolts ratchet tight', far: 16, cuts: [
		{ a: 89.8, b: 90.46, hp: 400, perc: 1, at: 'Mark V forearm plates, one tick each' },
		{ a: 92.64, b: 92.92, hp: 350, perc: 1, at: 'Mark V shin plates' } ] },
	lock: { sub: 'Armor plate locks', far: 20, cuts: [
		{ a: 93.73, b: 93.86, hp: 300, perc: 1, at: 'Mark V leg plate' },
		{ a: 93.95, b: 94.08, hp: 300, perc: 1, at: 'Mark V leg plate' },
		{ a: 93.525, b: 93.66, hp: 300, perc: 1, at: 'Mark V leg plate' },
		{ a: 34.745, b: 34.86, hp: 220, perc: 1, at: 'Mark III jaw piece' },
		{ a: 48.46, b: 48.6, hp: 250, perc: 1, at: 'arm on a Mark III plate' },
		{ a: 96.07, b: 96.2, hp: 250, perc: 1, at: 'Mark V collar' } ] },
	unlock: { sub: 'Armor plate unlatches', far: 20, cuts: [
		{ a: 47.04, b: 47.26, hp: 300, perc: 1, at: 'arms pull a Mark III plate off' },
		{ a: 48.275, b: 48.42, hp: 300, perc: 1, at: 'arms pull a Mark III plate off' },
		{ a: 50.075, b: 50.2, hp: 300, perc: 1, at: 'arms pull a Mark III plate off' },
		{ a: 51.12, b: 51.25, hp: 300, perc: 1, at: 'arms pull a Mark III plate off' },
		{ a: 150.71, b: 150.95, hp: 200, perc: 1, at: 'boot comes off at the tower' } ] },
	lock_heavy: { sub: 'Armor clunks home', far: 24, cuts: [
		{ a: 475.985, b: 476.13, hp: 45, at: 'armor lands, Civil War' },
		{ a: 476.135, b: 476.36, hp: 45, at: 'armor lands, Civil War' },
		{ a: 209.01, b: 209.14, hp: 60, perc: .9, at: 'mask dropped, Avengers' } ] },
	slide: { sub: 'Armor plates slide', far: 18, cuts: [
		{ a: 18.27, b: 18.46, hp: 300, perc: 1, at: 'Mark III leg plate, 2008' },
		{ a: 28.29, b: 28.55, hp: 300, perc: 1, at: 'Mark III arm plate, 2008' },
		{ a: 34.05, b: 34.3, hp: 300, perc: 1, at: 'Mark III jaw closes, 2008' },
		{ a: 23.18, b: 23.42, hp: 200, perc: 1, at: 'Mark III back plate, 2008' } ] },
	helmet_close: { sub: 'Helmet closes', far: 24, cuts: [ { a: 464.38, b: 465.02, hp: 120, perc: .9, at: 'helmet folds shut, Civil War' } ] },
	faceplate_shut: { sub: 'Faceplate shuts', far: 24, cuts: [
		{ a: 36.45, b: 36.8, hp: 150, perc: 1, at: 'Mark III faceplate, 2008' },
		{ a: 204.505, b: 204.8, hp: 180, perc: 1, at: 'Mark VII faceplate, Avengers' } ] },
	faceplate_open: { sub: 'Faceplate lifts', far: 24, cuts: [
		{ a: 468.715, b: 469.1, hp: 200, perc: 1, at: 'helmet opens, Civil War' },
		{ a: 469.2, b: 469.75, hp: 200, perc: 1, at: 'helmet opens, Civil War' } ] },
	reactor_on: { sub: 'Arc reactor powers up', far: 24, cuts: [
		{ a: 88.72, b: 89.62, hp: 1150, steep: 1, harm: 1, in: .06, out: .2, at: 'Mark V reactor lights' },
		{ a: 91.3, b: 91.98, hp: 1150, steep: 1, harm: 1, in: .05, out: .15, at: 'Mark V palm lights' } ] },
	reactor_hum: { sub: 'Arc reactor hums', far: 20, recreated: true, cuts: [ { synth: 'hum' } ] },
	thruster: { sub: 'Armor piece flies in', far: 32, cuts: [
		{ a: 215.55, b: 216.42, hp: 60, perc: .4, in: .02, out: .25, at: 'glove launches, Iron Man 3' },
		{ a: 319.24, b: 319.6, hp: 80, perc: .5, in: .01, out: .08, at: 'glove arrives, Iron Man 3' },
		{ a: 231.6, b: 232.25, hp: 60, perc: .7, in: .02, out: .2, at: 'pieces fly in, Iron Man 3' } ] },
	piece_hit: { sub: 'Armor piece slams on', far: 24, cuts: [
		{ a: 219.69, b: 219.92, hp: 60, perc: .7, at: 'piece hits, Iron Man 3' },
		{ a: 224.185, b: 224.5, hp: 60, perc: .8, at: 'piece hits, Iron Man 3' },
		{ a: 226.085, b: 226.35, hp: 60, perc: .8, at: 'piece hits, Iron Man 3' },
		{ a: 207.985, b: 208.15, hp: 60, perc: .9, at: 'mask torn off, Avengers' } ] },
	floor_open: { sub: 'Floor panels slide open', far: 20, cuts: [ { a: 149.7, b: 150.42, hp: 150, perc: .95, at: 'tower floor opens' } ] },
	floor_shut: { sub: 'Floor panels close', far: 20, cuts: [
		{ a: 208.715, b: 208.95, hp: 50, perc: .95, at: 'mask lands on concrete, Avengers' },
		{ a: 476.6, b: 476.8, hp: 45, at: 'armor settles, Civil War' } ] },
	case_open: { sub: 'Suitcase armor unfolds', far: 24, cuts: [ { a: 85.62, b: 86.35, hp: 300, perc: 1, at: 'Mark V shoulders unfold' } ] },
	case_plates: { sub: 'Armor plates fan out', far: 20, cuts: [
		{ a: 87.1, b: 87.6, hp: 400, perc: 1, at: 'Mark V arm plates' },
		{ a: 88.18, b: 88.36, hp: 400, perc: 1, at: 'Mark V chest plates' },
		{ a: 98.29, b: 98.48, hp: 250, perc: 1, at: 'Mark V helmet plates' } ] },
	suit_open: { sub: 'Armor opens up', far: 24, cuts: [ { a: 402.25, b: 403.78, hp: 150, perc: .8, out: .12, at: 'standing suit opens, Age of Ultron' } ] },
	suit_close: { sub: 'Armor closes up', far: 24, cuts: [
		{ a: 477.15, b: 477.92, hp: 80, out: .08, at: 'armor folds, Civil War' },
		{ a: 448.18, b: 449.2, hp: 200, perc: 1, out: .1, at: 'watch glove closes, Civil War' } ] },
	hb_servo: { sub: 'Hulkbuster motors grind', far: 32, cuts: [
		{ a: 99.45, b: 100.02, hp: 380, noise: [99.26, 99.42], rate: .6, at: "helmet's motors, Iron Man 2, lowered" },
		{ a: 403.4, b: 404.05, hp: 500, noise: [404.1, 404.4], rate: .6, at: 'standing suit motors, lowered' } ] },
	hb_arm_in: { sub: 'Hulkbuster arm locks on', far: 40, cuts: [ { a: 427.74, b: 428.74, hp: 50, perc: 1, at: 'new Hulkbuster fist flies on and locks' } ] },
	hb_ratchet: { sub: 'Hulkbuster bolts drive in', far: 32, cuts: [ { a: 428.37, b: 428.74, hp: 100, perc: 1, at: "Hulkbuster fist's bolts" } ] },
	hb_lock: { sub: 'Hulkbuster plate locks', far: 40, cuts: [
		{ a: 420.475, b: 420.82, hp: 45, perc: 1, at: 'Hulkbuster arm hit' },
		{ a: 420.92, b: 421.25, hp: 45, perc: 1, at: 'Hulkbuster arm comes away' },
		{ a: 421.47, b: 421.85, hp: 45, perc: 1, at: 'Hulkbuster shoulder' },
		{ a: 428.1, b: 428.36, hp: 45, perc: 1, at: 'Hulkbuster fist seats' } ] },
	hb_slam: { sub: 'Hulkbuster slams down', far: 48, cuts: [
		{ a: 433.385, b: 433.75, hp: 40, perc: .9, out: .1, at: 'Hulkbuster punch' },
		{ a: 381.58, b: 382.3, hp: 40, perc: .7, out: .3, at: 'armor crash, Iron Man 3' } ] },
	hb_step: { sub: 'Hulkbuster steps', far: 40, cuts: [
		{ a: 475.985, b: 476.13, hp: 35, rate: .68, at: 'armor lands, Civil War, lowered' },
		{ a: 476.135, b: 476.36, hp: 35, rate: .68, at: 'armor lands, Civil War, lowered' } ] },
	hb_fly: { sub: 'Hulkbuster part flies in', far: 48, cuts: [
		{ a: 423.1, b: 424.1, hp: 60, perc: .95, in: .08, out: .15, at: 'Hulkbuster parts fly from the pod' },
		{ a: 206.65, b: 207.05, hp: 45, perc: .6, rate: .8, in: .01, out: .12, at: 'boot jets, Avengers, lowered' } ] },
	hb_helmet: { sub: 'Hulkbuster helmet shuts', far: 32, cuts: [ { a: 464.38, b: 465.02, hp: 100, perc: .9, rate: .75, at: 'helmet folds shut, Civil War, lowered' } ] },
	hb_charge: { sub: 'Hulkbuster powers up', far: 40, cuts: [ { a: 426.63, b: 427.4, hp: 250, perc: .85, lp: 9000, in: .03, out: .15, at: 'Hulkbuster repulsor charges' } ] },
};

// ---- signal code ----
function readWav(f) { const b = fs.readFileSync(f); let p = 12, ch; while (b.toString('ascii', p, p + 4) !== 'data') { if (b.toString('ascii', p, p + 4) === 'fmt ') ch = b.readUInt16LE(p + 10); p += 8 + b.readUInt32LE(p + 4); } p += 8; const n = Math.floor((b.length - p) / 2 / ch), x = new Float32Array(n); for (let i = 0; i < n; i++) { let s = 0; for (let c = 0; c < ch; c++) s += b.readInt16LE(p + (i * ch + c) * 2); x[i] = s / ch / 32768; } return x; }
function writeWav(f, x) { const b = Buffer.alloc(44 + x.length * 2); b.write('RIFF', 0); b.writeUInt32LE(36 + x.length * 2, 4); b.write('WAVEfmt ', 8); b.writeUInt32LE(16, 16); b.writeUInt16LE(1, 20); b.writeUInt16LE(1, 22); b.writeUInt32LE(SR, 24); b.writeUInt32LE(SR * 2, 28); b.writeUInt16LE(2, 32); b.writeUInt16LE(16, 34); b.write('data', 36); b.writeUInt32LE(x.length * 2, 40); for (let i = 0; i < x.length; i++) b.writeInt16LE(Math.max(-32767, Math.min(32767, Math.round(x[i] * 32767))), 44 + i * 2); fs.writeFileSync(f, b); }
const N = 2048, H = 256, K = N / 2 + 1, win = Float64Array.from({ length: N }, (_, i) => Math.sqrt(.5 - .5 * Math.cos(2 * Math.PI * i / N)));
const CO = Float64Array.from({ length: N / 2 }, (_, i) => Math.cos(2 * Math.PI * i / N)), SI = Float64Array.from({ length: N / 2 }, (_, i) => -Math.sin(2 * Math.PI * i / N));
function fft(re, im) { for (let i = 1, j = 0; i < N; i++) { let k = N >> 1; for (; j & k; k >>= 1) j ^= k; j ^= k; if (i < j) { [re[i], re[j]] = [re[j], re[i]]; [im[i], im[j]] = [im[j], im[i]]; } } for (let l = 2; l <= N; l <<= 1) { const h = l / 2, s = N / l; for (let i = 0; i < N; i += l) for (let k = 0; k < h; k++) { const c = CO[k * s], d = SI[k * s], u = i + k, v = u + h, r = re[v] * c - im[v] * d, m = re[v] * d + im[v] * c; re[v] = re[u] - r; im[v] = im[u] - m; re[u] += r; im[u] += m; } } }
const med = a => Float64Array.from(a).sort()[a.length >> 1];
function clean(x, o) {
	const F = []; for (let q = -N + H; q < x.length; q += H) { const re = new Float64Array(N), im = new Float64Array(N); for (let i = 0; i < N; i++) if (q + i >= 0 && q + i < x.length) re[i] = x[q + i] * win[i]; fft(re, im); F.push({ re, im }); }
	const L = F.length, M = F.map(f => Float64Array.from({ length: K }, (_, k) => Math.hypot(f.re[k], f.im[k]))), G = M.map(() => new Float64Array(K).fill(1));
	const split = o.perc || o.harm;
	if (split) {
		for (let k = 0; k < K; k++) { const row = M.map(m => m[k]); for (let t = 0; t < L; t++) G[t][k] = med(row.slice(Math.max(0, t - 40), t + 41)); }
		for (let t = 0; t < L; t++) for (let k = 0; k < K; k++) { const p = med(M[t].subarray(Math.max(0, k - 14), k + 15)), h = G[t][k], g = p * p / (p * p + h * h + 1e-18); G[t][k] = o.harm ? 1 - o.harm * g : 1 - o.perc * (1 - g); }
	}
	if (o.noise) {
		const a = Math.floor((o.noise[0] * SR + N / 2) / H), b = Math.floor((o.noise[1] * SR + N / 2) / H);
		for (let k = 0; k < K; k++) { const s = []; for (let t = a; t < b; t++) s.push(M[t][k] * G[t][k]); s.sort((p, q) => p - q); const nz = (s[Math.floor(s.length * .7)] || 0) * 1.5; for (let t = 0; t < L; t++) G[t][k] *= Math.max(.05, 1 - nz / (M[t][k] * G[t][k] + 1e-12)); }
		const Q = G.map(g => g.slice()); // smoothed, so no watery chirps are left
		for (let t = 0; t < L; t++) for (let k = 0; k < K; k++) { let s = 0, c = 0; for (let i = -1; i <= 1; i++) for (let j = -2; j <= 2; j++) if (Q[t + i] && k + j >= 0 && k + j < K) { s += Q[t + i][k + j]; c++; } G[t][k] = s / c; }
	}
	const y = new Float32Array(x.length);
	F.forEach((f, t) => { const q = -N + H + t * H, { re, im } = f; for (let k = 0; k < K; k++) { re[k] *= G[t][k]; im[k] *= -G[t][k]; } for (let k = 1; k < N / 2; k++) { re[N - k] = re[k]; im[N - k] = -im[k]; } fft(re, im); for (let i = 0; i < N; i++) if (q + i >= 0 && q + i < y.length) y[q + i] += re[i] / N * win[i] * 2 * H / N; });
	return y;
}
function filt(x, hp, f) { const w = 2 * Math.PI * f / SR, c = Math.cos(w), al = Math.sin(w) / 2 / .707, b0 = hp ? (1 + c) / 2 : (1 - c) / 2, b1 = hp ? -(1 + c) : 1 - c, a0 = 1 + al, y = new Float32Array(x.length); let x1 = 0, x2 = 0, y1 = 0, y2 = 0; for (let i = 0; i < x.length; i++) { const v = (b0 * x[i] + b1 * x1 + b0 * x2 + 2 * c * y1 - (1 - al) * y2) / a0; x2 = x1; x1 = x[i]; y2 = y1; y1 = v; y[i] = v; } return y; }
/** RECREATED (not from the film): a transformer-like hum that swells and settles; under the reactor tone, whose own low end is all score. */
const SYNTH = { hum() { const y = new Float32Array(Math.round(1.6 * SR)); for (let i = 0; i < y.length; i++) { const t = i / SR, env = Math.min(1, t / .5) * Math.min(1, (1.6 - t) / .8); let v = 0; for (const [f, a] of [[120, 1], [240.6, .55], [359, .3], [481, .2], [1310, .05]]) v += a * Math.sin(2 * Math.PI * f * (t + .02 * t * t)); y[i] = v * env * (1 + .12 * Math.sin(2 * Math.PI * 9 * t)) * .3; } return y; } };
let src;
function make(o) {
	let s;
	if (o.synth) s = SYNTH[o.synth](); else {
		const s0 = Math.max(0, Math.min(o.a - .45, o.noise ? o.noise[0] - .05 : 1e9)), s1 = Math.max(o.b + .45, o.noise ? o.noise[1] + .05 : 0);
		s = clean(Float32Array.from(src.subarray(Math.round(s0 * SR), Math.round(s1 * SR))), { ...o, noise: o.noise && [o.noise[0] - s0, o.noise[1] - s0] });
		s = filt(filt(s, true, o.hp), true, o.hp); if (o.steep) s = filt(filt(s, true, o.hp), true, o.hp); if (o.lp) s = filt(filt(s, false, o.lp), false, o.lp);
		s = s.slice(Math.round((o.a - s0) * SR), Math.round((o.b - s0) * SR));
	}
	if (o.rate) s = Float32Array.from({ length: Math.floor(s.length / o.rate) - 1 }, (_, i) => { const p = i * o.rate, k = Math.floor(p); return s[k] + ((s[k + 1] || 0) - s[k]) * (p - k); });
	let loud = 0; const w = Math.min(s.length, Math.round(.05 * SR)); for (let i = 0; i + w <= s.length; i += 220) { let e = 0; for (let j = 0; j < w; j++) e += s[i + j] ** 2; loud = Math.max(loud, Math.sqrt(e / w)); }
	const g = 10 ** (-15 / 20) / loud, top = 10 ** (-1.5 / 20); // soft knee above 70 % so sharp clicks keep their snap without clipping
	for (let i = 0; i < s.length; i++) { const v = s[i] * g, a = Math.abs(v), kn = top * .7; s[i] = a <= kn ? v : Math.sign(v) * (kn + (top - kn) * Math.tanh((a - kn) / (top - kn))); }
	const fi = Math.round((o.in ?? .002) * SR), fo = Math.min(s.length >> 1, Math.round((o.out ?? .04) * SR)); for (let i = 0; i < fi; i++) s[i] *= i / fi; for (let i = 0; i < fo; i++) { const q = i / fo; s[s.length - 1 - i] *= q * q * (3 - 2 * q); }
	return s;
}
module.exports = { T, readWav, writeWav, SR, OUT, FF, cut: (reel, o) => { src = reel; return make(o); } };
if (require.main === module) {
	let wav = process.argv[2]; const only = process.argv[3], tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'suitup'));
	if (!/\.wav$/.test(wav)) { execFileSync(FF, ['-v', 'error', '-y', '-i', wav, '-vn', '-ar', SR, tmp + '/a.wav']); wav = tmp + '/a.wav'; }
	src = readWav(wav); fs.mkdirSync(OUT, { recursive: true }); let bytes = 0, n = 0;
	for (const [name, e] of Object.entries(T)) e.cuts.forEach((o, i) => { const f = `${name}_${i + 1}`, ogg = path.join(OUT, f + '.ogg'); if (!only || f.startsWith(only)) { writeWav(tmp + '/c.wav', make(o)); execFileSync(FF, ['-v', 'error', '-y', '-i', tmp + '/c.wav', '-map_metadata', '-1', '-c:a', 'libvorbis', '-q:a', '4', ogg]); } bytes += fs.statSync(ogg).size; n++; });
	fs.rmSync(tmp, { recursive: true });
	console.log(n, 'files', (bytes / 1024).toFixed(0), 'KB');
	for (const [f, add] of [[path.join(RES, 'sounds.json'), Object.entries(T).map(([k, e]) => ['ironman_suitup_' + k, { subtitle: 'message.projecthero.subtitle.ironman_suitup_' + k, sounds: e.cuts.map((_, i) => ({ name: `projecthero:ironman/suitup/${k}_${i + 1}`, attenuation_distance: e.far })) }])],
		[path.join(RES, 'lang', 'en_us.json'), Object.entries(T).map(([k, e]) => ['message.projecthero.subtitle.ironman_suitup_' + k, e.sub])]]) {
		let s = fs.readFileSync(f, 'utf8'); const nl = s.includes('\r\n') ? '\r\n' : '\n', ind = /\n([ \t]+)"/.exec(s)[1], j = JSON.parse(s); // key by key: the rest of the file is left byte for byte
		for (const [k, v] of add) { const val = JSON.stringify(v, null, ind).replace(/\n/g, nl + ind); if (k in j) { if (JSON.stringify(j[k]) !== JSON.stringify(v)) { const at = s.indexOf(`"${k}":`), old = JSON.stringify(j[k], null, ind).replace(/\n/g, nl + ind); const p = s.indexOf(old, at); if (p < 0) throw Error(k); s = s.slice(0, p) + val + s.slice(p + old.length); } } else { const e = s.lastIndexOf('}'); s = s.slice(0, e).replace(/\s*$/, '') + ',' + nl + ind + `"${k}": ` + val + nl + s.slice(e); } }
		JSON.parse(s); fs.writeFileSync(f, s);
	}
}
