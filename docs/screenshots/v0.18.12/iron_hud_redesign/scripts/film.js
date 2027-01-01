// node film.js film <out.mp4> | node film.js still <out dir> <seconds...>: layout A in use, over the city flight of v0.18.11 (a game recording; only the HUD is drawn)
const L = require('./layouts.js'), { G, state, weapons, RED } = L, { clamp, smooth, spawn, FF } = G, [, , mode, OUT, ...at] = process.argv;
const FPS = 30, LEAD = .5, LEN = 33, GO = 9, w = 1280, h = 720, BACK = process.env.PH_ROOT + '/docs/screenshots/v0.18.11/city_v2/city_flyover.mp4';
const ramp = (t, a, b, from, to) => from + (to - from) * smooth((t - a) / (b - a));
// the fight: when, which part (head, chest, left arm, right arm, left leg, right leg), what is left of it, what is left of the whole suit
const HITS = [[15, 1, .7, .91], [16.3, 5, .5, .84], [17.6, 2, .5, .76], [18.9, 1, .4, .67], [20.2, 0, .75, .65], [21.5, 2, .2, .6]];
const SWAPS = [[4.8, 'rockets'], [5.9, 'lasers'], [7, 'shield'], [8.1, 'oil']];
function at_(t) {
	const S = state({ biome: 'City', armour: 1, charge: 1, near: ['mark_vii', 'Mk VII', '120 m'] });
	S.flash = [0, 0, 0, 0, 0, 0]; S.red = 0;
	for (const [when, p, left, all] of HITS) if (t >= when) { S.parts[p] = left; S.armour = all + (S.armour - all) * (1 - smooth((t - when) / .4)); S.flash[p] = Math.max(0, 1 - (t - when) / .35); S.red = Math.max(S.red, 1 - (t - when) / .5); }
	for (const [when, n] of SWAPS) if (t >= when) { S.weapon = weapons[n]; S.swap = Math.max(0, 1 - (t - when) / .6); }
	S.height = ramp(t, GO, GO + 5, 96, 184) + ramp(t, 20, 27, 0, -42) + (t > GO + 2 ? Math.sin(t * .9) * 3 : 0); S.speed = ramp(t, GO, GO + 4, 0, 42) + ramp(t, 15, 20, 0, -12) + (t > GO + 3 ? Math.sin(t * 1.7) * 1.5 : 0);
	S.near = ['mark_vii', 'Mk VII', Math.round(120 + ramp(t, GO, 31, 0, 260)) + ' m']; S.facing = t < 13 ? 'N' : t < 20 ? 'NE' : 'E';
	S.charge = t < GO ? 1 : t < 24 ? ramp(t, GO, 24, 1, .46) : ramp(t, 24, 29.5, .46, .12);
	if (t >= 21.5) { S.warn = ['Left arm:\n30% weaker', RED]; }
	if (t >= 17.6) S.weakKeys = [0, 1, 4]; // orange already costs 15%
	if (S.charge < .2) S.warn = ['Low charge', RED];
	S.say = t < 3.3 ? 'Start-up' : t < 4.6 ? 'Ready' : t < GO ? 'Changing weapon' : t < 14.8 ? 'Flying' : t < 21.5 ? 'Taking hits' : t < 25.5 ? 'Left arm 30% weaker' : t < 31 ? 'Charge runs low' : 'End'; if (t >= 31) S.say = 'Layout A';
	return S;
}
let dark; // the soft edges, once
function draw(t, pic) {
	G.background({ w, h, d: pic }, 3); const S = at_(t); G.now = t; G.drawing = t < 3.3; G.tick = Math.floor(t * 20); G.light = S.light;
	if (t >= 0) {
		G.lids(); const a = smooth((t - .95) / .6), fb = G.fb;
		if (!dark) { const keep = fb.slice(); fb.fill(0); L.soft(1); dark = new Float32Array(w * h); for (let i = 0; i < w * h; i++) dark[i] = fb[i * 3 + 2] / 16; fb.set(keep); }
		for (let i = 0; i < w * h; i++) { const k = dark[i] * a; if (k > .004) { const o = i * 3; fb[o] += (2 - fb[o]) * k + S.red * dark[i] * 90; fb[o + 1] += (8 - fb[o + 1]) * k; fb[o + 2] += (16 - fb[o + 2]) * k; } }
		if (G.drawing && t >= .72) { G.rings(); G.scissor(0, 0, G.sw / 2, G.sh, G.scales); G.scissor(G.sw / 2, 0, G.sw, L.planA(S).py - 2, G.scales); } // (the right ruler ends above the suit box)
		G.piece('RETICLE', 0, G.sw / 2 - 20, G.sh / 2 - 20, 40, 40, () => L.aim(S)); L.A(S);
	}
	L.vanilla(S);
	const s = 'Drawing: ' + S.say, x = Math.floor(G.sw / 2 - G.width(s) / 2); G.fill(x - 5, 3, x + G.width(s) + 5, 16, 0xD0000000); G.text(s, x, 6, 0xFFFFFFFF);
	return G.bytes();
}
G.setup(w, h, 3);
const size = w * h * 3, back = (from, n) => spawn(FF, ['-v', 'error', '-threads', '1', '-ss', String(from), '-i', BACK, '-frames:v', String(n), '-vf', `scale=${w}:${h}:flags=bicubic`, '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-'], { stdio: ['ignore', 'pipe', 'inherit'] });
if (mode === 'still') { for (const t of at.map(Number)) { const pic = G.execFileSync(FF, ['-v', 'error', '-threads', '1', '-ss', String(Math.max(0, t - GO)), '-i', BACK, '-frames:v', '1', '-vf', `scale=${w}:${h}:flags=bicubic`, '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-'], { maxBuffer: 1 << 28 }); G.save(`${OUT}/film_${t.toFixed(2)}.png`, draw(t, pic)); } }
else (async () => {
	const enc = spawn(FF, [...G.raw(), '-r', String(FPS), '-i', '-', '-threads', '2', '-c:v', 'h264_mf', '-b:v', '8M', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', OUT], { stdio: ['pipe', 'inherit', 'inherit'] });
	const n = Math.round((LEAD + LEN) * FPS), moving = Math.round((LEN - GO) * FPS), it = back(0, moving + 2).stdout[Symbol.asyncIterator](); let rest = Buffer.alloc(0), pic;
	const next = async () => { const got = [rest]; let have = rest.length; while (have < size) { const r = await it.next(); if (r.done) return false; got.push(r.value); have += r.value.length; } const all = Buffer.concat(got); pic = all.subarray(0, size); rest = all.subarray(size); return true; };
	await next();
	for (let i = 0; i < n; i++) { const t = i / FPS - LEAD; if (t >= GO) await next(); await new Promise(r => enc.stdin.write(draw(t, pic), r)); }
	enc.stdin.end(); enc.on('exit', c => { console.log('film', c); process.exit(c); });
})();
