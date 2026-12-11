// v0.18.5 Saiyan cutscene soundtracks, from REAL sources only (user: "either use the Saiyan SFX I sent before or use the same audio
// from the videos, and try to replicate the music without making it sound AI generated"):
//   - music: voice-free instrumental stretches of the user's three reference videos, edited to the shots with long equal-power crossfades;
//   - aura beds: the shipped cut_*.ogg aura / charge loops (v0.17.4, the user's clips), laid as overlapping random grains so there are no
//     loop points, swelling with the aura;
//   - hits: cut_* flares, booms, whooshes, the energy whine, and the shell's crystal cracks cut from the Resurrection F clip.
// NO VOICES: every source window below was checked with a speech recogniser (System.Speech dictation, calibrated on TTS speech under
// noise) over 2 s windows plus spectrograms; windows with hits (v1 94-96 s, v1 113-117 s, v2 8-36 s / 52-74 s / 80-82 s, most of v3, and the
// cut_sb_*, cut_charge_start, cut_dash_2, cut_flurry_1 clips) are never used.
// One stereo track per scene -> assets/projecthero/sounds/saiyan/scene/{god,blue}_score.ogg (SceneScore plays it from the scene's tick 0).
//   node scratchpad/saiyan/scene_mix.js [--wav DIR]
const fs = require('fs');
const path = require('path');
const { execFileSync, spawnSync } = require('child_process');
const FF = process.env.FFMPEG || 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const SR = 44100;
const DL = 'C:/Users/ethan/Downloads/';
const V1 = DL + 'Goku-Transforms-Into-SnapYT.App.mp4';      // Battle of Gods: the God ritual
const V2 = DL + 'Goku-Transforms-into-SnapYT.App (1).mp4';  // Resurrection F: the crystal shell
const V3 = DL + '4K-Goku-SSJ-SnapYT.App.mp4';               // Broly: the green strain
const CUT = 'src/main/resources/assets/projecthero/sounds/saiyan/dbz/';
const OUT = 'src/main/resources/assets/projecthero/sounds/saiyan/scene/';
const wavDir = process.argv.indexOf('--wav') > 0 ? process.argv[process.argv.indexOf('--wav') + 1] : null;
const tk = ticks => ticks / 20;
const clamp01 = x => Math.max(0, Math.min(1, x));
const ramp = (t, a, b) => clamp01((t - a) / (b - a));
let seed = 1;
const rnd = () => ((seed = (seed * 16807) % 2147483647) / 2147483647);

// ------------------------------------------------------------------ sources (decoded once, stereo float)
const cache = new Map();
function decode(file) {
	if (!cache.has(file)) {
		const r = spawnSync(FF, ['-loglevel', 'error', '-i', file, '-vn', '-f', 'f32le', '-ac', '2', '-ar', String(SR), '-'], { maxBuffer: 1 << 30 });
		const f = new Float32Array(r.stdout.buffer, r.stdout.byteOffset, r.stdout.length / 4);
		const n = f.length / 2, L = new Float32Array(n), R = new Float32Array(n);
		for (let i = 0; i < n; i++) { L[i] = f[2 * i]; R[i] = f[2 * i + 1]; }
		cache.set(file, { L, R, n });
	}
	return cache.get(file);
}
const cut = name => decode(CUT + 'cut_' + name + '.ogg');
// a window of a source, as its own buffer
function slice(src, from, to) {
	const a = Math.round(from * SR), b = Math.min(src.n, Math.round(to * SR));
	return { L: src.L.subarray(a, b), R: src.R.subarray(a, b), n: b - a };
}
// two cascaded biquad low-passes (removes the aura loop's whistling arcs, keeps the roar)
function lowpass(buf, fc) {
	const w = 2 * Math.PI * fc / SR, al = Math.sin(w) / (2 * 0.707), c = Math.cos(w), a0 = 1 + al;
	const b0 = (1 - c) / 2 / a0, b1 = (1 - c) / a0, b2 = b0, a1 = -2 * c / a0, a2 = (1 - al) / a0;
	const run = x => { const y = new Float32Array(x.length); let x1 = 0, x2 = 0, y1 = 0, y2 = 0;
		for (let i = 0; i < x.length; i++) { const v = b0 * x[i] + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2; x2 = x1; x1 = x[i]; y2 = y1; y1 = v; y[i] = v; } return y; };
	return { L: run(run(buf.L)), R: run(run(buf.R)), n: buf.n };
}
function rms(buf) {
	let s = 0;
	for (let i = 0; i < buf.n; i++) s += buf.L[i] * buf.L[i] + buf.R[i] * buf.R[i];
	return Math.sqrt(s / (2 * Math.max(1, buf.n)));
}

class Mix {
	constructor(len) { this.n = Math.ceil(len * SR); this.L = new Float32Array(this.n); this.R = new Float32Array(this.n); }
	// place buf at time `at`: rate < 1 lower and longer, gain a number or fn(scene time), equal-power fades, pan -1..1
	put(buf, at, { gain = 1, rate = 1, fadeIn = 0.01, fadeOut = 0.05, pan = 0, len = Infinity } = {}) {
		const outLen = Math.min(len, (buf.n / rate) / SR);
		const n = Math.floor(outLen * SR), a0 = Math.round(at * SR);
		const pl = Math.cos((pan + 1) * Math.PI / 4) * Math.SQRT2, pr = Math.sin((pan + 1) * Math.PI / 4) * Math.SQRT2;
		for (let i = 0; i < n; i++) {
			const o = a0 + i;
			if (o < 0 || o >= this.n) continue;
			const p = i * rate, k = Math.floor(p), fr = p - k;
			if (k + 1 >= buf.n) break;
			const u = i / SR;
			let e = 1;
			if (u < fadeIn) e *= Math.sin(Math.PI / 2 * u / fadeIn);
			if (u > outLen - fadeOut) e *= Math.sin(Math.PI / 2 * clamp01((outLen - u) / fadeOut));
			const g = (typeof gain === 'function' ? gain(o / SR) : gain) * e;
			this.L[o] += (buf.L[k] + (buf.L[k + 1] - buf.L[k]) * fr) * g * pl;
			this.R[o] += (buf.R[k] + (buf.R[k + 1] - buf.R[k]) * fr) * g * pr;
		}
	}
	// a source window as a music segment: starts at `at`, crossfades `xIn` / `xOut` seconds
	music(src, from, to, at, xIn, xOut, gain) {
		this.put(slice(src, from, to), at, { gain, fadeIn: xIn, fadeOut: xOut });
	}
	// a continuous bed from a loop clip: overlapping grains from random offsets (no loop point, no audible repeat), level normalised
	bed(buf, t0, t1, gain, { grain = 1.4, overlap = 0.55, rate = 1, spread = 0.35, lp = 0 } = {}) {
		if (lp) buf = lowpass(buf, lp);
		const norm = 0.085 / Math.max(1e-4, rms(buf));
		const g = grain * rate;
		for (let t = t0 - overlap; t < t1; t += (grain - overlap) * (0.75 + rnd() * 0.5)) {
			const off = rnd() * Math.max(0, buf.n / SR - g - 0.02);
			const r = rate * (1 + (rnd() - 0.5) * 0.04);
			this.put(slice(buf, off, off + g + 0.02), t, {
				rate: r, fadeIn: overlap, fadeOut: overlap, pan: (rnd() - 0.5) * spread,
				gain: s => norm * (s < t0 || s > t1 ? 0 : 1) * (typeof gain === 'function' ? gain(s) : gain),
			});
		}
	}
	render(fadeFrom) {
		const n = this.n;
		let peak = 0;
		for (let i = 0; i < n; i++) {
			const f = 1 - ramp(i / SR, fadeFrom, n / SR);
			this.L[i] *= f; this.R[i] *= f;
			peak = Math.max(peak, Math.abs(this.L[i]), Math.abs(this.R[i]));
		}
		const g = 0.9 / peak;
		for (let i = 0; i < n; i++) {
			this.L[i] = Math.tanh(this.L[i] * g * 1.4) / Math.tanh(1.4) * 0.95;
			this.R[i] = Math.tanh(this.R[i] * g * 1.4) / Math.tanh(1.4) * 0.95;
		}
	}
	wav(file) {
		const n = this.n, buf = Buffer.alloc(44 + n * 8);
		buf.write('RIFF', 0); buf.writeUInt32LE(36 + n * 8, 4); buf.write('WAVE', 8); buf.write('fmt ', 12);
		buf.writeUInt32LE(16, 16); buf.writeUInt16LE(3, 20); buf.writeUInt16LE(2, 22); buf.writeUInt32LE(SR, 24);
		buf.writeUInt32LE(SR * 8, 28); buf.writeUInt16LE(8, 32); buf.writeUInt16LE(32, 34); buf.write('data', 36); buf.writeUInt32LE(n * 8, 40);
		for (let i = 0; i < n; i++) { buf.writeFloatLE(this.L[i], 44 + i * 8); buf.writeFloatLE(this.R[i], 48 + i * 8); }
		fs.writeFileSync(file, buf);
	}
}

// a hit, level-matched: `level` is its loudness against the music (1 = about as loud)
function hit(m, buf, at, level, o = {}) {
	m.put(buf, at, { ...o, gain: level * 0.16 / Math.max(1e-4, rms(buf)) * (o.gain || 1) });
}

// ------------------------------------------------------------------ the God ritual (SaiyanSceneFx G_*)
function god() {
	seed = 1717;
	const G = { CLICK: 0, SKY: tk(80), SUN: tk(180), RISE: tk(260), SSJ: tk(380), GROW: tk(440), ORB: tk(560), CHANGE: tk(620), GOD: tk(720), BACK: tk(800), END: tk(900) };
	const m = new Mix(G.END + 3.5);
	const v1 = decode(V1);
	// music: Battle of Gods' own ritual cue, slipped so its flash (41.4 s) lands on the God reveal, then its closing bars from 82 s
	const slip = 41.4 - G.GOD;
	const duck = s => 0.85 - 0.25 * ramp(s, G.CHANGE - 0.5, G.CHANGE) * (1 - ramp(s, G.GOD + 1, G.GOD + 3));
	m.music(v1, slip, 47.4, 0, 1.2, 2.2, duck);
	m.music(v1, 82.0, 88.6, 47.4 - slip - 2.2, 2.2, 2.5, 0.85);
	// aura beds: a low charge hum under the sky and sun, the aura from SSJ swelling to the God reveal, fading out after
	const charge = cut('charge_loop'), aura = cut('aura_loop'), beam = cut('beam_loop');
	m.bed(charge, G.SKY - 1, G.SSJ + 1, s => 0.35 * ramp(s, G.SKY - 1, G.SUN) + 0.25 * ramp(s, G.RISE, G.SSJ), { rate: 0.8, grain: 2.2, overlap: 0.9 });
	m.bed(aura, G.SSJ - 0.3, G.END + 2, s => (0.45 + 0.35 * ramp(s, G.SSJ, G.GROW + 2) + 0.35 * ramp(s, G.ORB, G.GOD)) * (1 - 0.7 * ramp(s, G.BACK, G.END + 2)), { grain: 2.0, overlap: 0.8, lp: 2000 });
	m.bed(charge, G.GROW, G.GOD + 2, s => 0.35 * ramp(s, G.GROW, G.ORB) * (1 - ramp(s, G.GOD, G.GOD + 2)), { rate: 1.05 });
	// crackles under the orb's lightning
	m.bed(beam, G.ORB, G.CHANGE + 0.5, s => 0.28 * ramp(s, G.ORB, G.ORB + 0.8), { grain: 0.9, overlap: 0.35, spread: 0.8 });
	// whooshes on the camera moves
	hit(m, cut('vanish_away'), G.SKY - 0.25, 0.6, { pan: -0.3 });
	hit(m, cut('wave'), G.SUN - 0.6, 0.5, { rate: 0.8, fadeOut: 0.8 });
	hit(m, cut('take_off'), G.RISE - 0.1, 0.7, { rate: 0.85 });
	hit(m, cut('vanish_away'), G.GROW - 0.25, 0.55, { pan: 0.3, rate: 0.9 });
	hit(m, cut('vanish_away'), G.BACK - 0.25, 0.5, { pan: -0.2, rate: 0.95 });
	// flare-ups on every growth
	hit(m, cut('transform_1'), G.SSJ - 0.1, 1.1);
	hit(m, cut('power_down'), G.GROW - 0.05, 0.6, { rate: 0.7, fadeOut: 0.5 });
	hit(m, cut('transform_1'), G.ORB - 0.05, 0.8, { rate: 0.9 });
	// the energy whine rising into the change, the change's burst, the God reveal's boom
	hit(m, cut('kame_charge'), G.CHANGE - 5.2, 0.55, { fadeIn: 1.5, fadeOut: 0.25 });
	hit(m, cut('transform_2'), G.CHANGE - 0.05, 1.15);
	hit(m, cut('boom_2'), G.GOD - 0.05, 0.9, { rate: 0.85, fadeOut: 1.2 });
	hit(m, cut('transform_1'), G.GOD + 0.1, 0.7, { rate: 0.8 });
	m.render(G.END + 1.2);
	return m;
}

// ------------------------------------------------------------------ the Blue awakening (SaiyanSceneFx B_*)
function blue() {
	seed = 2525;
	const B = { FALL: 0, LAND: tk(18), STIR: tk(80), CHARGE: tk(160), COLOURS: tk(260), STRAIN: tk(380), BREAK: tk(500), BOOM: tk(580), SHELL: tk(640), CRACK: tk(720), BLUE: tk(840), END: tk(1000) };
	const m = new Mix(B.END + 3.5);
	const v1 = decode(V1), v2 = decode(V2), v3 = decode(V3);
	// music: the God ritual's building middle under the strain (rising into the boom), Broly's quiet bars under the shell, Resurrection F's
	// reveal theme from the last crack
	m.music(v1, 52.0, 52.0 + B.BOOM + 0.6, 0, 1.5, 0.5, s => 0.7 + 0.25 * ramp(s, B.STRAIN, B.BOOM));
	m.music(v3, 42.0, 42.0 + (B.BLUE - B.SHELL) + 2.5, B.SHELL - 1.5, 2.5, 2.5, 0.8);
	m.music(v2, 84.0, 84.0 + (B.END - B.BLUE) + 4, B.BLUE - 1.5, 2.5, 3, 0.9);
	// aura beds: a low stir from the landing, the God-red aura from the charge growing through the strain to the boom; the Blue aura after
	const charge = cut('charge_loop'), aura = cut('aura_loop'), beam = cut('beam_loop');
	m.bed(charge, B.LAND, B.CHARGE + 1, s => 0.3 * ramp(s, B.LAND, B.STIR + 1), { rate: 0.8, grain: 2.2, overlap: 0.9 });
	m.bed(aura, B.CHARGE - 0.3, B.BOOM, s => 0.45 + 0.25 * ramp(s, B.CHARGE, B.COLOURS) + 0.45 * ramp(s, B.STRAIN, B.BOOM), { grain: 2.0, overlap: 0.8, lp: 2000 });
	m.bed(charge, B.STRAIN - 1, B.BOOM, s => 0.45 * ramp(s, B.STRAIN - 1, B.BOOM), { rate: 1.1, grain: 1.6 });
	// the strain's crackling lightning, thickening to the break
	m.bed(beam, B.STRAIN, B.BOOM, s => 0.12 + 0.3 * ramp(s, B.STRAIN, B.BREAK), { grain: 0.8, overlap: 0.3, spread: 0.9 });
	// a soft hum under the shell, the Blue aura from the reveal
	m.bed(charge, B.SHELL, B.BLUE, s => 0.18 * ramp(s, B.SHELL, B.SHELL + 1.5), { rate: 0.75, grain: 2.4, overlap: 1 });
	m.bed(aura, B.BLUE - 0.3, B.END + 2.5, s => 0.55 * (1 - 0.6 * ramp(s, B.END - 1, B.END + 2.5)), { rate: 1.06, grain: 2.0, overlap: 0.8, lp: 2000 });
	// the landing, whooshes on the camera moves
	hit(m, cut('land_heavy_1'), B.LAND - 0.03, 1.0);
	hit(m, cut('take_off'), B.CHARGE - 0.15, 0.6, { rate: 0.9 });
	hit(m, cut('vanish_away'), B.COLOURS - 0.25, 0.55, { pan: 0.3 });
	hit(m, cut('vanish_away'), B.STRAIN - 0.25, 0.55, { pan: -0.3, rate: 0.9 });
	hit(m, cut('wave'), B.BREAK - 0.5, 0.55, { rate: 0.85, fadeOut: 0.6 });
	hit(m, cut('vanish_away'), B.CRACK + tk(110) - 0.25, 0.4, { rate: 1.05 });
	// flare-ups: the charge, the colours, the strain
	hit(m, cut('transform_1'), B.CHARGE, 0.9);
	hit(m, cut('transform_1'), B.COLOURS + tk(30), 0.7, { rate: 0.92 });
	hit(m, cut('transform_2'), B.STRAIN, 0.9, { rate: 0.95 });
	// the whine rising into the explosion, the explosion: Broly's boom (v3 37.3 s) on the shipped booms
	hit(m, cut('kame_charge'), B.BOOM - 5.4, 0.6, { fadeIn: 2, fadeOut: 0.15 });
	hit(m, slice(v3, 37.3, 40.6), B.BOOM - 0.02, 1.3, { fadeOut: 1.2 });
	hit(m, cut('boom_1'), B.BOOM, 1.0, { rate: 0.85, fadeOut: 1.5 });
	hit(m, cut('sb_explode'), B.BOOM + 0.05, 0.75, { fadeOut: 2 });
	// the shell cracking off: Resurrection F's crystal cracks, one per chunk, pitch and level varied
	const cracks = [slice(v2, 68.2, 69.6), slice(v2, 77.1, 78.6)];
	for (let i = 0, t = B.CRACK - 0.2; t < B.CRACK + tk(110); i++, t += 0.45 + rnd() * 0.5) {
		hit(m, cracks[i % 2], t, 0.45 + rnd() * 0.3, { rate: 0.9 + rnd() * 0.4, pan: (rnd() - 0.5) * 0.8, fadeOut: 0.3 });
	}
	// the reveal flare
	hit(m, cut('transform_2'), B.BLUE - 0.05, 1.0, { rate: 1.05 });
	m.render(B.END + 0.8);
	return m;
}

// ------------------------------------------------------------------ out
const tmp = wavDir || fs.mkdtempSync(path.join(require('os').tmpdir(), 'score-'));
fs.mkdirSync(tmp, { recursive: true });
for (const [name, make] of [['god', god], ['blue', blue]]) {
	const t0 = Date.now();
	const m = make();
	const wav = path.join(tmp, name + '_score.wav');
	m.wav(wav);
	const err = spawnSync(FF, ['-hide_banner', '-nostats', '-i', wav, '-af', 'loudnorm=I=-15:TP=-1.5:LRA=14:print_format=json', '-f', 'null', '-'], { encoding: 'utf8' }).stderr;
	const js = JSON.parse(err.slice(err.lastIndexOf('{'), err.lastIndexOf('}') + 1));
	const af = `loudnorm=I=-15:TP=-1.5:LRA=14:measured_I=${js.input_i}:measured_TP=${js.input_tp}:measured_LRA=${js.input_lra}:measured_thresh=${js.input_thresh}:offset=${js.target_offset}:linear=true`;
	execFileSync(FF, ['-y', '-loglevel', 'error', '-i', wav, '-af', af + ',aresample=44100', '-ac', '2', '-c:a', 'libvorbis', '-q:a', '6', path.join(OUT, name + '_score.ogg')]);
	console.log(name, (m.n / SR).toFixed(1) + ' s', 'in', js.input_i, 'LUFS', ((Date.now() - t0) / 1000).toFixed(1) + ' s');
}
