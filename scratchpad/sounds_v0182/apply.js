// v0.18.2: writes the recipes (recipes.js) into sounds.json / sound_layers.json, key by key.
//   node scratchpad/sounds_v0182/apply.js <group|all>      apply (loudness matched to the old .ogg, read from git at OLD)
//   node scratchpad/sounds_v0182/apply.js --check          every sound named anywhere exists, no .ogg is orphaned
//   node scratchpad/sounds_v0182/apply.js --files          rewrites the gametest's list of vanilla sound files
// Needs Loom's downloaded assets and an ffmpeg (FFMPEG=...). Nothing of Mojang's is copied into the mod: sounds.json only names the files.
'use strict';
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
process.chdir(path.join(__dirname, '..', '..'));
const R = require('./recipes.js'), RES = 'src/main/resources/assets/', OLD = process.env.OLD || 'd690b5f6a', SR = 22050;
const A = process.env.USERPROFILE.replace(/\\/g, '/') + '/.gradle/caches/fabric-loom/assets/', idx = JSON.parse(fs.readFileSync(A + 'indexes/1.21.1-17.json')).objects;
const obj = k => A + 'objects/' + idx[k].hash.slice(0, 2) + '/' + idx[k].hash, V = JSON.parse(fs.readFileSync(obj('minecraft/sounds.json')));
const NS = ['projecthero', 'projecthero_eclipse_toad', 'projecthero_rocket'], split = id => id.includes(':') ? id.split(':') : ['projecthero', id];
const read = f => fs.existsSync(f) ? JSON.parse(fs.readFileSync(f, 'utf8')) : {}, r3 = v => Math.round(v * 1000) / 1000;
const list = e => e.sounds.map(s => typeof s === 'string' ? { name: s } : s);
function files(ev, o = {}) { // a vanilla event's files with their own volume / pitch
	if (!V[ev]) throw new Error('no vanilla event ' + ev);
	return list(V[ev]).flatMap(s => s.type === 'event' ? files(s.name.replace('minecraft:', '')) : [{ name: s.name.replace('minecraft:', ''), v: o.n ? 1 : s.volume ?? 1, p: s.pitch ?? 1 }]).filter((s, i, a) => a.findIndex(t => t.name === s.name) === i).slice(0, o.one ? 1 : 8);
}
if (process.argv[2] === '--files') { fs.writeFileSync('src/gametest/resources/vanilla_sound_files.txt', Object.keys(idx).filter(k => /^minecraft\/sounds\/.*\.ogg$/.test(k)).map(k => k.slice(17, -4)).sort().join('\n') + '\n'); process.exit(); }
if (process.argv[2] === '--check') {
	const used = new Set(), bad = [], all = {};
	for (const ns of NS) all[ns] = read(RES + ns + '/sounds.json');
	const see = (j, at) => { for (const k in j) for (const s of list(j[k])) { const [n, f] = s.name.includes(':') ? s.name.split(':') : ['minecraft', s.name]; if (s.type === 'event') { if (!(n === 'minecraft' ? V[f] : all[n]?.[f])) bad.push(at + k + ' -> event ' + s.name); } else if (n === 'minecraft') { if (!idx['minecraft/sounds/' + f + '.ogg']) bad.push(at + k + ' -> ' + s.name); } else { used.add(n + ':' + f); if (!fs.existsSync(RES + n + '/sounds/' + f + '.ogg')) bad.push(at + k + ' -> ' + s.name); } } };
	for (const ns of NS) { see(all[ns], ns + ':'); const L = read(RES + ns + '/sound_layers.json'); for (const k in L) { if (!all[ns][k]) bad.push('layers of unknown ' + k); for (const l in L[k]) if (!all[ns][l]) bad.push(k + ' -> layer ' + l); } }
	see(read('src/main/resources/resourcepacks/saiyan_dbz/assets/projecthero/sounds.json'), 'dbz:');
	const walk = d => fs.existsSync(d) ? fs.readdirSync(d, { withFileTypes: true }).flatMap(e => e.isDirectory() ? walk(d + '/' + e.name) : [d + '/' + e.name]) : [], own = NS.flatMap(ns => walk(RES + ns + '/sounds').filter(f => f.endsWith('.ogg')).map(f => ns + ':' + f.slice((RES + ns + '/sounds/').length, -4)));
	console.log(own.length + ' .ogg files shipped; unused:', own.filter(o => !used.has(o)).join(' ') || 'none'); console.log(bad.length ? 'MISSING\n' + bad.join('\n') : 'nothing missing'); process.exit(bad.length ? 1 : 0);
}
const MEDAL = path.join(process.env.LOCALAPPDATA, 'Medal'), FF = process.env.FFMPEG || path.join(MEDAL, fs.readdirSync(MEDAL).filter(f => /^recorder-[0-9]/.test(f)).pop(), 'ffmpeg7.exe'), cache = {};
const decode = (key, input) => cache[key] ??= (b => new Float32Array(b.buffer.slice(b.byteOffset, b.byteOffset + (b.length >> 2) * 4)))(execFileSync(FF, ['-loglevel', 'error', '-i', input ? '-' : key, '-ac', '1', '-ar', '' + SR, '-f', 'f32le', '-'], { input, maxBuffer: 1 << 28 }));
/** Loudest 200 ms (weighted: the ear hardly hears below 150 Hz), and how long it stays within 35 dB of that. */
function measure(x) { const y = new Float32Array(x.length), a = Math.exp(-2 * Math.PI * 150 / SR); let l = 0, px = 0; for (let i = 0; i < x.length; i++) { l = a * (l + x[i] - px); px = x[i]; y[i] = l; } const w = SR / 100 | 0, e = []; for (let i = 0; i < y.length; i += w) { let s = 0; for (let k = i; k < Math.min(y.length, i + w); k++) s += y[k] * y[k]; e.push(s); } let m = 1e-12, last = 0; for (let i = 0; i < e.length; i++) { let s = 0; for (let k = i; k < i + 20; k++) s += e[k] || 0; m = Math.max(m, s / (w * 20)); } e.forEach((s, i) => { if (s / w > m * 10 ** -3.5) last = i; }); return { db: 10 * Math.log10(m), len: last / 100 }; }
function mix(parts) { const len = Math.max(...parts.map(q => q.at + q.x.length / q.p / SR)), out = new Float32Array(Math.ceil(len * SR) + 1); for (const { x, v, p, at } of parts) { const o = Math.round(at * SR); for (let i = 0; i < x.length / p - 1; i++) { const t = i * p, k = t | 0; out[o + i] += (x[k] + ((x[k + 1] || 0) - x[k]) * (t - k)) * v; } } return out; }
module.exports = { files, decode, mix, measure, obj, SR, FF, R };
if (require.main !== module) return;
const gone = new Set();
for (const g of process.argv[2] === 'all' ? Object.keys(R) : process.argv.slice(2)) for (const id in R[g]) {
	const rec = Array.isArray(R[g][id]) ? { l: R[g][id] } : R[g][id], [ns, ev] = split(id), sf = RES + ns + '/sounds.json', lf = RES + ns + '/sound_layers.json', S = read(sf), L = read(lf), def = S[ev];
	const was = JSON.parse(execFileSync('git', ['show', OLD + ':' + sf], { maxBuffer: 1 << 26 }))[ev], o0 = list(was).find(s => !s.name.startsWith('minecraft')) || list(was)[0], [on, of] = split(o0.name), att = o0.attenuation_distance ?? 16;
	const old = on === 'minecraft' ? null : measure(mix([{ x: decode(OLD + of, execFileSync('git', ['show', `${OLD}:${RES}${on}/sounds/${of}.ogg`], { maxBuffer: 1 << 26 })), v: o0.volume ?? 1, p: o0.pitch ?? 1, at: 0 }]));
	const lay = rec.l.map(([e, v, p, d = 0, o]) => ({ f: files(e, o), v, p, d })); let k = 1, now;
	if (!rec.music && !rec.keep) { // the average of a few takes
		const ms = [0, 1, 2].map(n => measure(mix(lay.map(q => { const f = q.f[n % q.f.length]; return { x: decode(obj('minecraft/sounds/' + f.name + '.ogg')), v: q.v * f.v, p: q.p * f.p, at: q.d / 20 }; })))); now = { db: ms.reduce((a, m) => a + m.db, 0) / 3, len: Math.max(...ms.map(m => m.len)) };
		k = Math.min(1 / Math.max(...lay.map(q => q.v * Math.max(...q.f.map(f => f.v)))), 10 ** (((old?.db ?? now.db) - 1 + (rec.gain || 0) - now.db) / 20));
	}
	const entry = (q, a) => q.f.map(f => { const v = r3(Math.min(1, q.v * f.v * k)), p = r3(Math.max(0.5, Math.min(2, q.p * f.p))), e = { name: 'minecraft:' + f.name }; if (v !== 1) e.volume = v; if (p !== 1) e.pitch = p; if (a !== 16) e.attenuation_distance = a; if (rec.music) e.stream = true; return e; });
	for (const n of Object.keys(S)) if (n.startsWith(ev + '.layer')) delete S[n]; delete L[ev];
	if (!rec.keep) { for (const s of list(def)) if (!s.name.startsWith('minecraft')) gone.add(s.name); def.sounds = entry(lay[0], rec.music ? 16 : att); }
	(rec.keep ? lay : lay.slice(1)).forEach((q, i) => { S[`${ev}.layer${i + 1}`] = { sounds: entry(q, att) }; (L[ev] ??= {})[`${ev}.layer${i + 1}`] = q.d; });
	const eol = fs.readFileSync(sf, 'utf8').includes('\r\n') ? '\r\n' : '\n', tab = ns === 'projecthero' ? 2 : '\t', out = (f, j) => fs.writeFileSync(f, (JSON.stringify(j, null, tab) + '\n').replace(/\n/g, eol));
	out(sf, S); if (Object.keys(L).length) out(lf, L);
	console.log(id.padEnd(38), 'x' + k.toFixed(2), old ? `old ${old.db.toFixed(1)} dB ${old.len.toFixed(2)}s` : '', now ? `new ${(now.db + 20 * Math.log10(k)).toFixed(1)} dB ${now.len.toFixed(2)}s` : 'kept');
}
// files nothing names any more
const named = new Set([...NS.map(n => RES + n + '/sounds.json'), 'src/main/resources/resourcepacks/saiyan_dbz/assets/projecthero/sounds.json'].flatMap(f => Object.values(read(f)).flatMap(e => list(e).map(s => s.name))));
for (const n of gone) if (!named.has(n)) { const [a, b] = split(n); fs.rmSync(RES + a + '/sounds/' + b + '.ogg', { force: true }); }
