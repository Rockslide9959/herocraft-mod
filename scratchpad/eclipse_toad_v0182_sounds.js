// v0.18.2 Eclipse Toad: its voice, hits and fight music, all synthesized here (no samples). node scratchpad/eclipse_toad_v0182_sounds.js
// -> assets/projecthero_eclipse_toad/sounds/*.ogg + sounds.json
'use strict';
const fs = require('fs'), path = require('path'), os = require('os'), { execFileSync } = require('child_process');
// an ffmpeg with libvorbis (CapCut's has none)
const MEDAL = path.join(process.env.LOCALAPPDATA, 'Medal'), FF = process.env.FFMPEG || path.join(MEDAL, fs.readdirSync(MEDAL).filter(f => /^recorder-[0-9]/.test(f)).pop(), 'ffmpeg7.exe'), R = 44100;
const OUT = path.join(__dirname, '../src/main/resources/assets/projecthero_eclipse_toad'); fs.mkdirSync(path.join(OUT, 'sounds'), { recursive: true });
let seed = 7; const rnd = () => { seed = (Math.imul(seed, 1103515245) + 12345) & 0x7fffffff; return seed / 0x7fffffff * 2 - 1; };
const buf = s => new Float32Array(Math.ceil(s * R)), TAU = Math.PI * 2, cl = (v, a, b) => Math.max(a, Math.min(b, v));
const env = (t, pts) => { for (let i = 1; i < pts.length; i++) if (t <= pts[i][0]) { const [a, x] = pts[i - 1], [b, y] = pts[i]; return x + (y - x) * (t - a) / (b - a || 1); } return pts[pts.length - 1][1]; };
// two-pole resonator / state-variable filter with a moving cutoff
function svf(x, f, q, mode = 'lp') { let lo = 0, bp = 0; const y = new Float32Array(x.length); for (let i = 0; i < x.length; i++) { const c = 2 * Math.sin(Math.PI * cl(typeof f === 'function' ? f(i / R) : f, 10, 9000) / R); lo += c * bp; const hi = x[i] - lo - bp / q; bp += c * hi; y[i] = mode === 'lp' ? lo : mode === 'bp' ? bp / q : hi; } return y; }
const addTo = (a, b, at = 0, g = 1) => { const o = Math.round(at * R); for (let i = 0; i < b.length && i + o < a.length; i++) if (i + o >= 0) a[i + o] += b[i] * g; return a; };
const map = (s, f) => { const b = buf(s); for (let i = 0; i < b.length; i++) b[i] = f(i / R, i); return b; };
const noise = s => map(s, () => rnd());
const reverb = (x, wet, tail = 1.4, size = 1) => { const y = new Float32Array(x.length + Math.round(tail * R)); y.set(x); const w = new Float32Array(y.length); for (const [d, g] of [[0.0497, 0.78], [0.0611, 0.76], [0.0733, 0.74], [0.0839, 0.72]]) { const n = Math.round(d * size * R), b = new Float32Array(y.length); let lp = 0; for (let i = 0; i < y.length; i++) { const fb = i >= n ? b[i - n] : 0; lp += (fb - lp) * 0.35; b[i] = y[i] + lp * g; w[i] += i >= n ? b[i - n] * 0.25 : 0; } } for (let i = 0; i < y.length; i++) y[i] = y[i] * (1 - wet * 0.4) + w[i] * wet; return y; };
const drive = (x, k) => x.map(v => Math.tanh(v * k));
function save(name, x, peak = 0.92, fade = 0.03, right) {
	let m = 0; for (const v of x) m = Math.max(m, Math.abs(v)); if (right) for (const v of right) m = Math.max(m, Math.abs(v));
	const ch = right ? 2 : 1, n = x.length, b = Buffer.alloc(44 + n * 2 * ch), f = fade * R;
	b.write('RIFF', 0); b.writeUInt32LE(36 + n * 2 * ch, 4); b.write('WAVEfmt ', 8); b.writeUInt32LE(16, 16); b.writeUInt16LE(1, 20); b.writeUInt16LE(ch, 22); b.writeUInt32LE(R, 24); b.writeUInt32LE(R * 2 * ch, 28); b.writeUInt16LE(2 * ch, 32); b.writeUInt16LE(16, 34); b.write('data', 36); b.writeUInt32LE(n * 2 * ch, 40);
	for (let i = 0; i < n; i++) { const k = f ? Math.min(1, (n - i) / f) : 1; [x, right].slice(0, ch).forEach((s, c) => b.writeInt16LE(Math.round(cl(s[i] / m * peak * k, -1, 1) * 32767), 44 + (i * ch + c) * 2)); }
	const w = path.join(os.tmpdir(), 'toad_' + name + '.wav'); fs.writeFileSync(w, b);
	execFileSync(FF, ['-y', '-loglevel', 'error', '-i', w, '-c:a', 'libvorbis', '-q:a', '4', path.join(OUT, 'sounds', name + '.ogg')]); fs.unlinkSync(w); console.log(name, (n / R).toFixed(2) + 's');
}
// a throat: slack folds slapping at `pitch` Hz (each slap a ragged click) into three moving formants
function throat(s, pitch, amp, form, rough = 0.5) {
	let ph = 0, j = 1, click = 0; const src = map(s, t => { ph += pitch(t) * j / R; if (ph >= 1) { ph -= 1; j = 1 + rnd() * 0.14 * rough; click = 1 + rnd() * 0.5 * rough; } const e = click * Math.exp(-ph * 9); return (e * (0.75 + 0.5 * rnd()) - 0.12) * amp(t); });
	const y = buf(s); [[1, 7, 1], [2.35, 8, 0.7], [4.1, 9, 0.34]].forEach(([k, q, g]) => addTo(y, svf(src, t => form(t) * k, q, 'bp'), 0, g * 2.4)); addTo(y, svf(src, 110, 0.8), 0, 0.9); return drive(y, 1.5);
}
const boom = (s, f0, f1, k) => map(s, t => Math.sin(TAU * (f1 * t + (f0 - f1) / k * (1 - Math.exp(-k * t)))) * Math.exp(-t * 3.4 / s));
const rubble = (s, n, lo, hi) => { const y = buf(s); for (let i = 0; i < n; i++) { const at = Math.abs(rnd()) ** 1.6 * (s - 0.12), f = lo + Math.abs(rnd()) * (hi - lo), g = 0.25 + Math.abs(rnd()) * 0.5; addTo(y, svf(noise(0.09).map((v, k) => v * Math.exp(-k / R * 60)), f, 4, 'bp'), at, g * (1 - at / s)); } return y; };
const rumble = (s, f) => { const y = svf(svf(noise(s), 70, 0.9), 60, 1); return y.map((v, i) => v * 22 * f(i / R)); };

const want = process.argv[2], S = {
	croak() { save('croak', reverb(throat(1.25, t => env(t, [[0, 26], [0.5, 34], [1.25, 22]]), t => env(t, [[0, 0], [0.05, 1], [0.8, 0.8], [1.2, 0]]), t => env(t, [[0, 190], [0.45, 330], [1.25, 170]])), 0.3)); },
	croak2() { save('croak2', reverb(throat(0.9, t => env(t, [[0, 38], [0.9, 24]]), t => env(t, [[0, 0], [0.04, 1], [0.5, 0.7], [0.85, 0]]), t => env(t, [[0, 260], [0.9, 150]])), 0.3)); },
	roar() {
		const s = 2.7, y = throat(s, t => env(t, [[0, 30], [0.25, 62], [1.6, 52], [2.7, 24]]), t => env(t, [[0, 0], [0.12, 1], [1.8, 0.95], [2.6, 0]]), t => env(t, [[0, 170], [0.3, 470], [1.6, 400], [2.7, 160]]), 1);
		addTo(y, throat(s, t => env(t, [[0, 21], [0.3, 43], [2.7, 18]]), t => env(t, [[0, 0], [0.2, 1], [2, 0.8], [2.6, 0]]), t => env(t, [[0, 120], [0.4, 260], [2.7, 100]]), 1), 0.03, 0.9);
		addTo(y, svf(noise(s), t => env(t, [[0, 300], [0.3, 1500], [1.8, 1100], [2.7, 200]]), 1.4, 'bp').map((v, i) => v * env(i / R, [[0, 0], [0.2, 0.55], [1.9, 0.4], [2.6, 0]])));
		save('roar', reverb(drive(y, 1.3), 0.42, 1.8, 1.4), 0.97);
	},
	wake() {
		const s = 7, y = rumble(s, t => env(t, [[0, 0], [1.5, 0.5], [3.2, 1], [4.2, 0.5], [7, 0.1]]) * (0.75 + 0.25 * Math.sin(t * 9)));
		addTo(y, rubble(s, 120, 250, 1600), 0, 0.5); addTo(y, map(s, t => Math.sin(TAU * 31 * t + 2.5 * Math.sin(TAU * 0.6 * t)) * env(t, [[0, 0], [2, 0.5], [4, 0.6], [7, 0]])));
		save('wake', y, 0.95, 0.6);
	},
	slam() { const y = buf(1.9); addTo(y, boom(1.5, 120, 26, 14), 0, 1.5); addTo(y, svf(noise(0.5), t => 900 * Math.exp(-t * 9) + 80, 0.9).map((v, i) => v * Math.exp(-i / R * 9) * 3)); addTo(y, rubble(1.7, 60, 300, 2200), 0.05, 0.8); save('slam', reverb(drive(y, 1.5), 0.3), 0.97); },
	bite() { const y = buf(0.8); for (const [a, g] of [[0, 1], [0.018, 0.8], [0.05, 0.45]]) for (const f of [310, 720, 1460, 2350]) addTo(y, map(0.16, t => Math.sin(TAU * f * (1 + a) * t) * Math.exp(-t * 46)), a, g * 0.5); addTo(y, boom(0.5, 150, 42, 20), 0, 1); addTo(y, svf(noise(0.2), 2400, 1, 'bp').map((v, i) => v * Math.exp(-i / R * 40)), 0, 1.4); save('bite', reverb(drive(y, 1.6), 0.26)); },
	step() { const y = buf(0.8); addTo(y, boom(0.6, 85, 30, 16), 0, 1.2); addTo(y, rubble(0.6, 16, 250, 1300), 0.02, 0.5); save('step', reverb(y, 0.2, 0.6)); },
	inhale() { const s = 4.6, n = noise(s), y = svf(n, t => env(t, [[0, 180], [1, 620], [3.8, 950], [4.6, 400]]) * (1 + 0.12 * Math.sin(t * 13)), 3.5, 'bp'); addTo(y, svf(n, t => env(t, [[0, 90], [4, 210]]), 4, 'bp'), 0, 1.6); for (let i = 0; i < y.length; i++) y[i] *= env(i / R, [[0, 0], [0.8, 0.7], [3.8, 1], [4.5, 0]]); addTo(y, throat(s, () => 17, t => env(t, [[0, 0], [1, 0.3], [4, 0.35], [4.6, 0]]), () => 130, 1), 0, 0.5); save('inhale', y); },
	gulp() { const y = buf(1.1); for (const [a, f0, f1, g] of [[0, 260, 80, 1], [0.34, 190, 60, 0.8]]) addTo(y, map(0.32, t => { const f = f1 + (f0 - f1) * Math.exp(-t * 14); return Math.sin(TAU * f * t) * Math.sin(Math.min(1, t / 0.03) * Math.PI / 2) * Math.exp(-t * 9); }), a, g * 1.3); addTo(y, svf(noise(1), t => 300 + 200 * Math.sin(t * 20), 5, 'bp').map((v, i) => v * Math.exp(-i / R * 4) * 0.5)); save('gulp', reverb(y, 0.2, 0.5)); },
	tongue() { const y = buf(0.6); addTo(y, svf(noise(0.35), t => 700 + 5200 * t, 2.2, 'bp').map((v, i) => v * Math.exp(-i / R * 10) * 1.6)); addTo(y, map(0.2, t => Math.sin(TAU * (420 * t + 1400 * t * t)) * Math.exp(-t * 18)), 0, 0.6); addTo(y, svf(noise(0.08), 1200, 1).map((v, i) => v * Math.exp(-i / R * 50)), 0, 1.2); save('tongue', y); },
	spit() { const y = throat(1.2, t => env(t, [[0, 20], [0.3, 70], [1.2, 30]]), t => env(t, [[0, 0], [0.28, 0.4], [0.36, 1], [0.8, 0.4], [1.15, 0]]), t => env(t, [[0, 140], [0.35, 560], [1.2, 180]]), 1); addTo(y, svf(noise(0.7), t => 1800 - 1500 * t, 1.2, 'bp').map((v, i) => v * Math.exp(-i / R * 5)), 0.32, 1); save('spit', reverb(y, 0.25, 0.8)); },
	heart() { const y = buf(0.7); for (const [a, g] of [[0, 1], [0.22, 0.7]]) addTo(y, boom(0.3, 95, 38, 22), a, g); save('heart', svf(y, 260, 0.8)); },
	death() { const s = 5.2, y = throat(s, t => env(t, [[0, 55], [0.5, 30], [2, 34], [3.6, 46], [5.2, 12]]), t => env(t, [[0, 0], [0.06, 1], [0.7, 0.5], [1.6, 0.2], [2.6, 0.9], [3.7, 0.9], [5.1, 0]]), t => env(t, [[0, 420], [0.7, 170], [2.4, 240], [3.4, 360], [5.2, 90]]), 1); save('death', reverb(y, 0.5, 2.2, 1.6), 0.97); },
	music() {
		// 24 bars of 4/4 at 80 bpm = 72 s. Low D with a flat second; the drums limp (3 + 3 + 2); the toad itself is the bass.
		const beat = 60 / 80, bars = 24, s = bars * 4 * beat, l = buf(s), r = buf(s), both = (b, at, g, p = 0) => { const n = Math.min(b.length, l.length * 2); for (let i = 0; i < n; i++) { const k = (Math.round(at * R) + i) % l.length; l[k] += b[i] * g * (1 - Math.max(0, p)); r[k] += b[i] * g * (1 + Math.min(0, p)); } };
		const hz = n => 440 * 2 ** ((n - 69) / 12), D1 = 26;
		const drum = reverb(drive(addTo(boom(0.9, 130, 44, 18), svf(noise(0.12), 900, 0.8).map((v, i) => v * Math.exp(-i / R * 40)), 0, 1.4), 1.4), 0.3, 1), low = reverb(drive(boom(1.4, 78, 29, 10), 1.5), 0.35, 1.2), bone = reverb(addTo(map(0.2, t => (Math.sin(TAU * 1180 * t) + Math.sin(TAU * 1710 * t)) * Math.exp(-t * 60)), svf(noise(0.05), 3000, 1, 'bp'), 0, 0.6), 0.35, 0.5);
		const pad = (notes, len) => { const y = buf(len + 1.5); for (const n of notes) for (const d of [-0.09, 0.08]) { const f = hz(n + d); let p = rnd(); for (let i = 0; i < y.length; i++) { p += f / R; p -= Math.floor(p); const t = i / R; y[i] += (p * 2 - 1) * env(t, [[0, 0], [len * 0.35, 1], [len * 0.8, 0.8], [len + 1.4, 0]]); } } return svf(y, t => 260 + 340 * Math.sin(Math.min(1, t / len) * Math.PI), 1.1); };
		const bow = (n, len) => svf(map(len + 0.6, t => { const f = hz(n) * (1 + 0.004 * Math.sin(t * 31)); return (Math.sin(TAU * f * t) + 0.4 * Math.sin(TAU * f * 2.76 * t) + 0.2 * Math.sin(TAU * f * 5.4 * t)) * env(t, [[0, 0], [len * 0.4, 1], [len, 0.5], [len + 0.55, 0]]); }), 1700, 0.8);
		const chords = [[D1 + 12, D1 + 19, D1 + 24], [D1 + 13, D1 + 20, D1 + 25], [D1 + 12, D1 + 19, D1 + 27], [D1 + 10, D1 + 17, D1 + 25]], tune = [[62, 63, 62, 58], [65, 63, 62, 57], [62, 63, 66, 65], [63, 62, 58, 57]];
		for (let b = 0; b < bars; b++) {
			const at = b * 4 * beat, part = Math.floor(b / 8), full = part !== 1 || b % 8 >= 4, root = [D1 + 12, D1 + 13, D1 + 12, D1 + 10][Math.floor(b / 2) % 4];
			if (b % 2 === 0) { both(pad(chords[Math.floor(b / 2) % 4], 8 * beat), at, 0.1, -0.25); both(pad(chords[Math.floor(b / 2) % 4].map(n => n + 0.06), 8 * beat), at + 0.02, 0.1, 0.25); }
			for (const [q, g] of [[0, 1], [1.5, 0.75], [3, 0.85]]) { if (full) both(drum, at + q * beat, g * 0.62, 0.12); both(throat(beat * 0.9, () => hz(root), t => env(t, [[0, 0], [0.03, 1], [beat * 0.5, 0.6], [beat * 0.85, 0]]), t => 190 + 160 * Math.sin(t * 5), 0.25), at + q * beat, 0.5 * g); }
			both(low, at, full ? 0.85 : 0.5); if (b % 4 === 3) for (let i = 0; i < 6; i++) both(drum, at + (2.5 + i * 0.25) * beat, 0.25 + i * 0.07, i % 2 ? 0.4 : -0.4);
			if (part > 0 || b >= 4) for (let i = 0; i < 8; i++) if ([1, 0, 0, 1, 0, 0, 1, 1][i] && (full || i % 3 === 0)) both(bone, at + i * 0.5 * beat, 0.1 + (i % 3 ? 0 : 0.07), i % 2 ? 0.5 : -0.5);
			if (b >= 4 && b % 2 === 0 && part !== 1) tune[Math.floor(b / 2) % 4].forEach((n, i) => both(reverb(bow(n - (part === 2 && i % 2 ? 0 : 12), 1.8 * beat), 0.5, 1.5), at + i * 2 * beat, 0.16, i % 2 ? 0.3 : -0.3));
			if (part === 1 && b % 4 === 0) both(reverb(throat(1.2, t => 30 - 6 * t, t => env(t, [[0, 0], [0.05, 1], [0.8, 0.6], [1.15, 0]]), t => 300 - 120 * t, 0.8), 0.6, 2.5, 1.5), at + 2 * beat, 0.5, 0.3);
		}
		const g = x => x.map(v => Math.tanh(v * 0.95)); save('music', g(l), 0.85, 0, g(r));
	},
};
for (const k of Object.keys(S)) if (!want || want === k) S[k]();
const E = { croak: ['croak', 'croak2'], roar: ['roar'], wake: ['wake'], slam: ['slam'], bite: ['bite'], step: ['step'], inhale: ['inhale'], gulp: ['gulp'], tongue: ['tongue'], spit: ['spit'], heart: ['heart'], death: ['death'], music: ['music'] };
const J = {}; for (const [k, v] of Object.entries(E)) J[k] = { subtitle: 'subtitles.projecthero.eclipse_toad.' + k, sounds: v.map(n => ({ name: 'projecthero_eclipse_toad:' + n, ...(k === 'music' ? { stream: true } : {}), ...(/roar|wake|slam|death|inhale/.test(k) ? { attenuation_distance: 80 } : {}) })) };
J.hurt = { subtitle: 'subtitles.projecthero.eclipse_toad.hurt', sounds: ['hit1', 'hit2', 'hit3', 'hit4'].map(n => ({ name: 'minecraft:mob/hoglin/' + (n.startsWith('hit') ? 'hurt' + n[3] : n), pitch: 0.45, volume: 1 })) };
fs.writeFileSync(path.join(OUT, 'sounds.json'), JSON.stringify(J, null, '\t') + '\n');
