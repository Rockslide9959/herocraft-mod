// Offline pictures of the grid with the game's textures, its light and a soft sun shadow. Rays through the blocks, on several threads.
'use strict';
const { Worker, isMainThread, parentPort, workerData } = require('worker_threads'), os = require('os');
if (isMainThread) {
	const C = require('./core.js'), P = require('../pnglib.js'), { N, HI, LOW, grid, hgt, top, pal, members } = C;
	const EMIT = n => /froglight|shroomlight|lantern$|lantern\[|glowstone|jack_o|campfire|lava/.test(n) ? (/soul/.test(n) ? 10 : 15) : /soul_(wall_)?torch/.test(n) ? 10 : /torch|end_rod/.test(n) ? 14 : /redstone_lamp\[lit=true|copper_bulb\[lit=true/.test(n) ? 15 : /candle/.test(n) && /lit=true/.test(n) ? 12 : /light\[level=(\d+)/.test(n) ? +n.match(/level=(\d+)/)[1] : /furnace\[.*lit=true|smoker\[.*lit=true/.test(n) ? 13 : /amethyst_cluster/.test(n) ? 5 : 0;
	let light = null, lbox = null, flat = null;
	/** Ids of the grid -> ids of single blocks, and their light. */
	function table() { const names = [null, 'air'], ids = new Map([['air', 1]]), id = s => { if (!ids.has(s)) { ids.set(s, names.length); names.push(s); } return ids.get(s); }; const G = ['snow_block', 'gravel', 'cobblestone', 'packed_mud', 'coarse_dirt', 'stone_bricks', 'andesite', 'cracked_stone_bricks', 'packed_ice', 'ice', 'stone', 'mossy_cobblestone', 'podzol', 'cobbled_deepslate', 'tuff', 'rooted_dirt', 'dirt', 'deepslate', 'water']; const gid = Object.fromEntries(G.map(g => [g, id(g)])), lay = [0]; for (let i = 1; i < 8; i++) lay.push(id(`snow[layers=${i}]`)); const mix = pal.map(s => s === null ? null : members(s).map(([m, w]) => [id(m), w])); return { names, gid, lay, mix, emit: names.map(n => n ? EMIT(n) : 0) }; }
	/** The game's light in a box: sky from above, lamps all round, both one less per block. */
	function lights(b, tab, opaque) {
		const [u0, y0, v0, u1, y1, v1] = b, W = u1 - u0 + 1, H = y1 - y0 + 1, D = v1 - v0 + 1, L = new Uint8Array(new SharedArrayBuffer(W * H * D)), q = [], cell = (u, y, v) => { const g = grid[C.at(u, y, v)]; if (g) return g === 1 ? 0 : tab.mix[g][0][0]; const h = hgt[v * N + u] >> 3; return y <= h ? -1 : top[v * N + u] === C.T.WATER && y <= C.WATER_Y ? -2 : 0; };
		const dim = new Uint8Array(W * H * D); let i = 0; for (let v = v0; v <= v1; v++) for (let u = u0; u <= u1; u++) for (let y = y0; y <= y1; y++, i++) { const c = cell(u, y, v); dim[i] = c === -1 ? 15 : c === -2 ? 1 : c === 0 ? 0 : opaque[c]; const e = c > 0 ? tab.emit[c] : 0; if (e) { L[i] = e; q.push(i); } }
		for (let v = 0; v < D; v++) for (let u = 0; u < W; u++) { let s = 15; for (let y = H - 1; y >= 0; y--) { const j = (v * W + u) * H + y; if (dim[j] >= 15) break; s -= dim[j]; if (s <= 0) break; L[j] |= s << 4; } }
		const step = [1, -1, H, -H, W * H, -W * H], okay = (j, k) => { const y = j % H, r = j / H | 0, u = r % W, v = r / W | 0; return k === 0 ? y < H - 1 : k === 1 ? y > 0 : k === 2 ? u < W - 1 : k === 3 ? u > 0 : k === 4 ? v < D - 1 : v > 0; };
		const spread = (list, sh) => { for (let h = 0; h < list.length; h++) { const j = list[h], l = L[j] >> sh & 15; if (l < 2) continue; for (let k = 0; k < 6; k++) { if (!okay(j, k)) continue; const m = j + step[k], n = l - Math.max(1, dim[m]); if (n > 0 && (L[m] >> sh & 15) < n) { L[m] = L[m] & (15 << 4 - sh) | n << sh; list.push(m); } } } };
		spread(q, 0); const s = []; for (let j = 0; j < L.length; j++) if (L[j] >> 4 === 15 || L[j] >> 4 > 1) { for (let k = 0; k < 6; k++) if (okay(j, k)) { const m = j + step[k]; if (dim[m] < 15 && (L[m] >> 4) < (L[j] >> 4) - 1) { s.push(j); break; } } } spread(s, 4); return L;
	}
	/** o: eye, look, fov, w, h, night, far (blocks one sees), region [u0,y0,v0,u1,y1,v1] for the light, out. */
	async function shots(MC, MOD, list, threads = 7) {
		const tab = table(), M = require('./models.js')(MC, MOD), defs = tab.names.map(n => n === null ? null : M.build(n)), opaque = defs.map(d => !d ? 0 : d.opaque ? 15 : /leaves/.test(d.name) || d.water ? 1 : 0);
		const ws = Array.from({ length: Math.min(threads, os.cpus().length) }, () => new Worker(__filename, { workerData: { tab, defs, texs: M.texs, grid, hgt, top, N, HI, LOW } })), mat = [];
		for (const o of list) {
			const t0 = Date.now(), key = JSON.stringify(o.region || null); if (key !== lbox) { lbox = key; light = o.region ? lights(o.region, tab, opaque) : null; } const w = o.w || 1280, h = o.h || 720, buf = new Float32Array(new SharedArrayBuffer(w * h * 3 * 4)), next = new Int32Array(new SharedArrayBuffer(4));
			await Promise.all(ws.map(k => new Promise((ok, no) => { k.removeAllListeners(); k.once('message', ok); k.once('error', no); k.postMessage({ o: { ...o, w, h }, buf, next, light, region: o.region }); })));
			const px = Buffer.alloc(w * h * 4); for (let i = 0; i < w * h; i++) { for (let c = 0; c < 3; c++) px[i * 4 + c] = Math.max(0, Math.min(255, buf[i * 3 + c])); px[i * 4 + 3] = 255; } P.write(o.out, w, h, px); console.log(o.out.split(/[\\/]/).pop(), Date.now() - t0, 'ms');
		}
		void mat; ws.forEach(k => k.terminate());
	}
	module.exports = { shots, table };
} else {
	const { tab, defs, texs, grid, hgt, top, N, HI, LOW } = workerData, C = { T: { SNOW: 1, WATER: 5, FOREST: 7, SCREE: 8, FIELD: 9 }, WATER_Y: 79 };
	const { mix, gid, lay } = tab, hash = (x, y, z) => { let h = (Math.imul(x | 0, 374761393) + Math.imul(y | 0, 668265263) + Math.imul(z | 0, 1440662683)) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }, noise = (x, z) => { const xi = Math.floor(x), zi = Math.floor(z); let a = x - xi, b = z - zi; a = a * a * (3 - 2 * a); b = b * b * (3 - 2 * b); const p = hash(xi, 7, zi), q = hash(xi, 7, zi + 1), c = p + (hash(xi + 1, 7, zi) - p) * a, d = q + (hash(xi + 1, 7, zi + 1) - q) * a; return c + (d - c) * b; };
	const src = require('fs').readFileSync(require('path').join(__dirname, 'core.js'), 'utf8'), gr = new Function('noise', 'hash', 'T', src.match(/const rock = [^\n]*\n/)[0] + src.match(/function ground\([\s\S]*?\n}\n/)[0] + 'return ground;')(noise, hash, { ROCK: 0, SNOW: 1, ROAD: 2, YARD: 3, ICE: 4, WATER: 5, STREET: 6, FOREST: 7, SCREE: 8, FIELD: 9 });
	const cell = (u, y, v) => { if (u < 0 || v < 0 || u >= N || v >= N || y >= LOW + HI) return 0; const i = v * N + u; if (y < LOW) return gid.stone; const g = grid[i * HI + y - LOW]; if (g) { if (g === 1) return 0; const l = mix[g]; if (l.length === 1) return l[0][0]; let q = hash(u, y, v) * 100, k = 0; while (k < l.length - 1 && (q -= l[k][1]) >= 0) k++; return l[k][0]; } const h = hgt[i] >> 3, t = top[i]; if (y <= h) return gid[gr(u, y, v, h, t)] || gid.stone; if (t === 5) return y <= 79 ? gid.water : 0; if (y === h + 1 && (t === 1 || t >= 7)) return lay[hgt[i] & 7]; return 0; };
	const F = [[0, -1, 0], [0, 1, 0], [0, 0, -1], [0, 0, 1], [-1, 0, 0], [1, 0, 0]], SHADE = [.5, 1, .8, .8, .6, .6];
	const unY = (p, a) => { for (let i = 0; i < a; i += 90) p = [p[2], p[1], -p[0]]; return p; }, unX = (p, a) => { for (let i = 0; i < a; i += 90) p = [p[0], -p[2], p[1]]; return p; };
	/** The nearest box of a block along the ray, or null. p: entry in the block's own 0..16. */
	const TX = [0, 0, 0, 0];
	function sample(e, k, p, dist, def) { // p in 0..16 within the block
		const f = e.f[k]; if (!f) return false; const t = texs[f.t]; let q = p, kk = f.k ?? k, a = e.a, b = e.b;
		if (e.x || e.y) { q = unX(unY(p.map(z => z - 8), e.y), e.x).map(z => z + 8); a = e.o.from; b = e.o.to; } else if (e.o) { a = e.o.from; b = e.o.to; }
		let s, r; if (kk === 0) { s = q[0]; r = 16 - q[2]; } else if (kk === 1) { s = q[0]; r = q[2]; } else if (kk === 2) { s = 16 - q[0]; r = 16 - q[1]; } else if (kk === 3) { s = q[0]; r = 16 - q[1]; } else if (kk === 4) { s = q[2]; r = 16 - q[1]; } else { s = 16 - q[2]; r = 16 - q[1]; }
		if (f.uv) { let s0, s1, r0, r1; if (kk < 2) { [s0, s1] = [a[0], b[0]];[r0, r1] = kk ? [a[2], b[2]] : [16 - b[2], 16 - a[2]]; } else if (kk < 4) { [s0, s1] = kk === 2 ? [16 - b[0], 16 - a[0]] : [a[0], b[0]];[r0, r1] = [16 - b[1], 16 - a[1]]; } else { [s0, s1] = kk === 5 ? [16 - b[2], 16 - a[2]] : [a[2], b[2]];[r0, r1] = [16 - b[1], 16 - a[1]]; } s = f.uv[0] + (s - s0) / ((s1 - s0) || 1) * (f.uv[2] - f.uv[0]); r = f.uv[1] + (r - r0) / ((r1 - r0) || 1) * (f.uv[3] - f.uv[1]); }
		const w = t.w, x = Math.max(0, Math.min(w - 1, s / 16 * w | 0)), y = Math.max(0, Math.min(w - 1, r / 16 * w | 0)), i = (y * w + x) * 4; TX[0] = t.px[i]; TX[1] = t.px[i + 1]; TX[2] = t.px[i + 2]; TX[3] = t.px[i + 3]; if (TX[3] < 20) return false;
		if (dist > 40) { const m = Math.min(1, (dist - 40) / 120); for (let c = 0; c < 3; c++) TX[c] += (t.avg[c] - TX[c]) * m; } if (def.tint && (f.tint || def.water || /leaves/.test(def.name))) for (let c = 0; c < 3; c++) TX[c] *= def.tint[c] / 255; return true;
	}
	function inBox(def, o, d, dist, cb) { // o relative to the block in 0..1
		const hits = []; for (const e of def.els) { let t0 = -1e9, t1 = 1e9, k = 0, ok = true; for (let i = 0; i < 3 && ok; i++) { const a = e.a[i] / 16, b = e.b[i] / 16 + (e.a[i] === e.b[i] ? .001 : 0); if (Math.abs(d[i]) < 1e-9) { if (o[i] < a || o[i] > b) ok = false; continue; } let p = (a - o[i]) / d[i], q = (b - o[i]) / d[i], f = [4, 0, 2][i]; if (p > q) { [p, q] = [q, p]; f = [5, 1, 3][i]; } if (p > t0) { t0 = p; k = f; } if (q < t1) t1 = q; } if (ok && t0 <= t1 && t0 > -1e-4) hits.push([t0, k, e]); } if (hits.length > 1) hits.sort((a, b) => a[0] - b[0]); for (const [t, k, e] of hits) { const p = [(o[0] + d[0] * t) * 16, (o[1] + d[1] * t) * 16, (o[2] + d[2] * t) * 16]; if (sample(e, k, p, dist, def) && cb(t, k)) return true; } return false;
	}
	/** Is there something between here and the sun? */
	function shade(x, y, z, s, far) { let u = Math.floor(x), w = Math.floor(y), v = Math.floor(z); const su = Math.sign(s[0]) || 1, sy = Math.sign(s[1]) || 1, sv = Math.sign(s[2]) || 1, du = Math.abs(1 / s[0]), dy = Math.abs(1 / s[1]), dv = Math.abs(1 / s[2]); let tu = (su > 0 ? u + 1 - x : x - u) * du, ty = (sy > 0 ? w + 1 - y : y - w) * dy, tv = (sv > 0 ? v + 1 - z : z - v) * dv, t = 0; while (t < far && w < LOW + HI) { if (tu < ty && tu < tv) { u += su; t = tu; tu += du; } else if (ty < tv) { w += sy; t = ty; ty += dy; } else { v += sv; t = tv; tv += dv; } if (u < 0 || v < 0 || u >= N || v >= N) return 0; const i = v * N + u; if (w >= LOW) { const g = grid[i * HI + w - LOW]; if (g ? g !== 1 && defs[mix[g][0][0]].opaque : w <= hgt[i] >> 3) return 1; } } return 0; }
	parentPort.on('message', ({ o, buf, next, light, region }) => {
		const { w, h, eye, look, fov = 70, night = 0, far = 100000 } = o, sub = (a, b) => a.map((q, i) => q - b[i]), nm = a => { const l = Math.hypot(...a); return a.map(q => q / l); }, cr = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]], f = nm(sub(look, eye)), r = nm(cr(f, [0, 1, 0])), up = cr(r, f), k = Math.tan(fov * Math.PI / 360);
		const sun = nm(o.sun || [-.55, .75, .5]), day = 1 - night, SKY0 = night ? [10, 14, 26] : o.sky0 || [120, 160, 215], SKY1 = night ? [22, 32, 52] : o.sky1 || [184, 198, 212], inR = (u, y, v) => light && u >= region[0] && y >= region[1] && v >= region[2] && u <= region[3] && y <= region[4] && v <= region[5], RW = region ? region[3] - region[0] + 1 : 0, RH = region ? region[4] - region[1] + 1 : 0;
		const lum = l => { const q = l / 15; return q / (4 - 3 * q); }, lat = (u, y, v) => inR(u, y, v) ? light[((v - region[2]) * RW + u - region[0]) * RH + y - region[1]] : 240, op = (u, y, v) => { const c = cell(u, y, v); return c && defs[c].opaque ? 1 : 0; };
		const out = [0, 0, 0];
		function trace(d) {
			let [x, y, z] = eye, u = Math.floor(x), q = Math.floor(y), v = Math.floor(z); const su = d[0] > 0 ? 1 : -1, sy = d[1] > 0 ? 1 : -1, sv = d[2] > 0 ? 1 : -1, du = Math.abs(1 / d[0]), dy = Math.abs(1 / d[1]), dv = Math.abs(1 / d[2]); let tu = (su > 0 ? u + 1 - x : x - u) * du, ty = (sy > 0 ? q + 1 - y : y - q) * dy, tv = (sv > 0 ? v + 1 - z : z - v) * dv, t = 0, hit = -1, pass = [1, 1, 1], add = [0, 0, 0], last = 0;
			for (let n = 0; n < 4000; n++) {
				const c = cell(u, q, v);
				if (c && c !== last) {
					const def = defs[c], o2 = [x + d[0] * t - u, y + d[1] * t - q, z + d[2] * t - v];
					if (inBox(def, o2, d, t, (t2, face) => {
						const T = t + t2, X = x + d[0] * T, Y = y + d[1] * T, Z = z + d[2] * T, A = F[face], e = tab.emit[c]; let R = TX[0], G = TX[1], B = TX[2], al = TX[3] / 255; if (def.water) al = .78; else if (/^(ice)$/.test(def.name)) al = .7; else if (/glass/.test(def.name)) al = Math.max(.35, al * .75);
						// light in front of the face, smoothed over the four cells that touch the point
						const px = X + A[0] * .5, py = Y + A[1] * .5, pz = Z + A[2] * .5, a0 = A[0] ? 1 : 0, a1 = A[1] ? 1 : A[0] ? 2 : 1; const ax = A[0] ? [1, 2] : A[1] ? [0, 2] : [0, 1], P = [px, py, pz], b0 = Math.floor(P[ax[0]] - .5), b1 = Math.floor(P[ax[1]] - .5), f0 = P[ax[0]] - .5 - b0, f1 = P[ax[1]] - .5 - b1, fl = [Math.floor(px), Math.floor(py), Math.floor(pz)]; void a0; void a1; const near = T < 260; let sk = 0, bl = 0, ao = 0, sum = 0; const own = lat(...fl);
						if (near || light) for (let i = 0; i < 2; i++) for (let j = 0; j < 2; j++) { const g = [...fl]; g[ax[0]] = b0 + i; g[ax[1]] = b1 + j; const wt = (i ? f0 : 1 - f0) * (j ? f1 : 1 - f1); let l = lat(...g); if (near && op(...g)) { ao += wt; l = own; } sk += (l >> 4) * wt; bl += (l & 15) * wt; sum += wt; } else { sk = 15; }
						let s = SHADE[face]; const lit = sk > 11 && !night ? (shade(X + A[0] * .02, Y + A[1] * .02, Z + A[2] * .02, sun, 260) ? 0 : Math.max(0, A[0] * sun[0] + A[1] * sun[1] + A[2] * sun[2])) : 0; const S = lum(sk) * (night ? .2 : .62) + lit * .55 * (o.sunny ?? 1), L = Math.max(lum(bl) * 1.06, 0), am = night ? .035 : .06, aoo = 1 - ao * .38; const cool = night ? [.62, .78, 1.15] : [.97, 1, 1.05];
						let m = [0, 1, 2].map(i => (S * cool[i] * s + L * [1.12, .86, .58][i] * (.65 + .35 * s) + am) * aoo); if (e > 7) m = [1, .97, .9]; const fog = Math.min(1, Math.max(0, (T - far * .55) / (far * .45))) , mi = (o.mist || 0) * (1 - Math.exp(-T / 500)) * Math.max(.15, Math.min(1, (150 - Y) / 70)), fg = Math.max(fog, mi); const col = [R * m[0], G * m[1], B * m[2]].map((q, i) => q + (SKY1[i] - q) * fg);
						for (let i = 0; i < 3; i++) add[i] += pass[i] * col[i] * al; if (al < 1) { for (let i = 0; i < 3; i++) pass[i] *= 1 - al; return false; } hit = 1; return true;
					})) break;
				}
				last = c && defs[c].glass && defs[c].full || c && defs[c].water ? c : 0;
				if (tu < ty && tu < tv) { u += su; t = tu; tu += du; } else if (ty < tv) { q += sy; t = ty; ty += dy; } else { v += sv; t = tv; tv += dv; }
				if (t > far || u < -300 || v < -300 || u > N + 300 || v > N + 300 || q > LOW + HI && sy > 0 || q < LOW - 10) break;
			}
			if (hit < 0) { const g = Math.max(0, Math.min(1, d[1] * 1.6 + .1)); let c = [0, 1, 2].map(i => SKY1[i] + (SKY0[i] - SKY1[i]) * g); if (o.moon) { const mo = nm(o.moon), a = d[0] * mo[0] + d[1] * mo[1] + d[2] * mo[2]; if (a > .985) c = [225, 235, 245]; else c = c.map((q, i) => q + [70, 95, 125][i] * Math.pow(Math.max(0, a), 30)); } for (let i = 0; i < 3; i++) add[i] += pass[i] * c[i]; }
			out[0] = add[0]; out[1] = add[1]; out[2] = add[2];
		}
		const aa = o.aa || 1; for (let j; (j = Atomics.add(next, 0, 1)) < h;) for (let i = 0; i < w; i++) { let a = 0, b = 0, c = 0; for (let s = 0; s < aa; s++) { const X = ((i + (s + .5) / aa) / w * 2 - 1) * k * w / h, Y = (1 - (j + (s * .618 % 1 + .5 / aa)) / h * 2) * k; trace(nm([f[0] + r[0] * X + up[0] * Y, f[1] + r[1] * X + up[1] * Y, f[2] + r[2] * X + up[2] * Y])); a += out[0]; b += out[1]; c += out[2]; } const n = (j * w + i) * 3; buf[n] = a / aa; buf[n + 1] = b / aa; buf[n + 2] = c / aa; }
		parentPort.postMessage(1);
	});
}
