// The voxel world: blocks, templates, light, and the mesher (smooth light and ambient occlusion like the game's).
'use strict';
class World {
	constructor(sx, sy, sz) { this.sx = sx; this.sy = sy; this.sz = sz; this.b = new Uint16Array(sx * sy * sz); this.l = new Uint8Array(sx * sy * sz); this.top = new Uint8Array(sx * sz); this.dirty = new Set(); this.cx = Math.ceil(sx / 16); this.cz = Math.ceil(sz / 16); }
	i(x, y, z) { return (y * this.sz + z) * this.sx + x; }
	in(x, y, z) { return x >= 0 && y >= 0 && z >= 0 && x < this.sx && y < this.sy && z < this.sz; }
	get(x, y, z) { return this.in(x, y, z) ? this.b[this.i(x, y, z)] : 0; }
	name(x, y, z) { return ST.base[this.get(x, y, z)]; }
	set(x, y, z, s) { if (!this.in(x, y, z)) return; if (typeof s === 'string') s = S(s); this.b[this.i(x, y, z)] = s; const c = z * this.sx + x; if (s && y > this.top[c]) this.top[c] = y; if (this.track) { this.dirty.add((x >> 4) + (z >> 4) * this.cx); const e = this.track; e[0] = Math.min(e[0], x); e[1] = Math.min(e[1], y); e[2] = Math.min(e[2], z); e[3] = Math.max(e[3], x); e[4] = Math.max(e[4], y); e[5] = Math.max(e[5], z); } }
	fill(x0, y0, z0, x1, y1, z1, s) { if (typeof s === 'string') s = S(s); if (x0 > x1) [x0, x1] = [x1, x0]; if (y0 > y1) [y0, y1] = [y1, y0]; if (z0 > z1) [z0, z1] = [z1, z0]; for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) for (let x = x0; x <= x1; x++) this.set(x, y, z, s); }
	/** hollow box: walls only */
	walls(x0, y0, z0, x1, y1, z1, s) { this.fill(x0, y0, z0, x1, y1, z0, s); this.fill(x0, y0, z1, x1, y1, z1, s); this.fill(x0, y0, z0, x0, y1, z1, s); this.fill(x1, y0, z0, x1, y1, z1, s); }
	// ---- templates
	static turnState(s, r) {
		if (!r) return s; const m = /^([^\[]+)\[(.*)\]$/.exec(s); if (!m) return s; const o = ['north', 'east', 'south', 'west'], p = {}; for (const kv of m[2].split(',')) { const [k, v] = kv.split('='); p[k] = v; }
		const q = { ...p }; if (p.facing && o.includes(p.facing)) q.facing = o[(o.indexOf(p.facing) + r) % 4]; if (p.axis && p.axis !== 'y' && r % 2) q.axis = p.axis === 'x' ? 'z' : 'x'; if (p.rotation) q.rotation = String((+p.rotation + 4 * r) % 16);
		if ('north' in p && 'east' in p) o.forEach((d, i) => q[o[(i + r) % 4]] = p[d]);
		if (p.shape && /north|east|south|west/.test(p.shape)) { const w = p.shape.split('_').map(d => o.includes(d) ? o[(o.indexOf(d) + r) % 4] : d); let t = w.join('_'); const fix = { south_north: 'north_south', west_east: 'east_west', east_south: 'south_east', west_south: 'south_west', east_north: 'north_east', west_north: 'north_west' }; q.shape = fix[t] || t; }
		return m[1] + '[' + Object.keys(q).map(k => k + '=' + q[k]).join(',') + ']';
	}
	/** Places a template with its min corner at x,y,z after turning it r quarter turns clockwise (street side: 0 south, 1 west, 2 north, 3 east). */
	place(name, x, y, z, r = 0, opt = {}) {
		const t = B.templates[name], [w, h, d] = t.size, pal = t.palette.map(s => S(World.turnState(s, r))), b = t.blocks;
		for (let i = 0; i < b.length; i += 4) { let bx = b[i], by = b[i + 1], bz = b[i + 2], s = pal[b[i + 3]]; if (opt.skipAir && !s) continue; if (opt.filter && !opt.filter(bx, by, bz, s)) continue; const q = r === 0 ? [bx, bz] : r === 1 ? [d - 1 - bz, bx] : r === 2 ? [w - 1 - bx, d - 1 - bz] : [bz, w - 1 - bx]; this.set(x + q[0], y + by, z + q[1], s); }
	}
	static size(name, r = 0) { const [w, h, d] = B.templates[name].size; return r % 2 ? [d, h, w] : [w, h, d]; }
	/** Joins fences, panes, bars and walls that were placed without their connections. */
	connect(x0 = 0, y0 = 0, z0 = 0, x1 = this.sx - 1, y1 = this.sy - 1, z1 = this.sz - 1) {
		const kind = s => { const n = ST.base[s]; return /_fence$/.test(n) ? 1 : /_pane$|iron_bars/.test(n) ? 2 : /_wall$/.test(n) && !/torch|sign/.test(n) ? 3 : 0; }, K = [], todo = [];
		const bare = []; for (let i = 0; i < ST.str.length; i++) { K[i] = kind(i); bare[i] = K[i] && !ST.str[i].includes('['); }
		if (!bare.some(Boolean)) return;
		for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) { let i = this.i(x0, y, z); for (let x = x0; x <= x1; x++, i++) if (bare[this.b[i]]) todo.push(x, y, z, this.b[i]); }
		for (let j = 0; j < todo.length; j += 4) {
			const [x, y, z, s] = [todo[j], todo[j + 1], todo[j + 2], todo[j + 3]], k = K[s], P = {}; for (const d of ['north', 'south', 'west', 'east']) { const v = DIRS[d], n = this.get(x + v[0], y, z + v[2]), nk = kind(n); P[d] = ST.solid[n] && !ST.leaf[n] || nk === k || (k > 1 && nk > 1) || (k !== 2 && /fence_gate/.test(ST.base[n])); }
			if (k === 3) { const up = this.get(x, y + 1, z), tall = up && (ST.solid[up] || kind(up)); const straight = (P.north && P.south && !P.east && !P.west) || (P.east && P.west && !P.north && !P.south); for (const d in P) P[d] = P[d] ? (tall ? 'tall' : 'low') : 'none'; P.up = !straight || (up && !tall); }
			this.b[this.i(x, y, z)] = S(ST.base[s] + '[' + Object.keys(P).map(d => d + '=' + P[d]).join(',') + ']');
		}
	}
	// ---- light: high nibble sky, low nibble block
	light(x0 = 0, y0 = 0, z0 = 0, x1 = this.sx - 1, y1 = this.sy - 1, z1 = this.sz - 1) {
		const all = x0 === 0 && z0 === 0 && x1 === this.sx - 1 && z1 === this.sz - 1, { b, l, sx, sz, sy } = this, op = ST.opaque, em = ST.emit, lf = ST.leaf, st = [sx * sz, -sx * sz, 1, -1, sx, -sx];
		if (!all) { x0 = Math.max(0, x0 - 15); y0 = 0; z0 = Math.max(0, z0 - 15); x1 = Math.min(sx - 1, x1 + 15); y1 = sy - 1; z1 = Math.min(sz - 1, z1 + 15); }
		const cap = all ? 1 << 24 : 1 << 21, mask = cap - 1, Q = new Int32Array(cap); let h = 0, t = 0;
		for (const sky of [true, false]) {
			h = t = 0; const sh = sky ? 4 : 0, keep = sky ? 15 : 240;
			if (sky) for (let z = z0; z <= z1; z++) for (let x = x0; x <= x1; x++) { let v = 15; for (let y = y1; y >= y0; y--) { const i = this.i(x, y, z), s = b[i]; if (s) { if (op[s]) v = 0; else if (lf[s]) v = Math.max(0, v - 1); } l[i] = (l[i] & 15) | (v << 4); if (!v) { for (let yy = y - 1; yy >= y0; yy--) { const j = this.i(x, yy, z); l[j] &= 15; } break; } } }
			else for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) { let i = this.i(x0, y, z); for (let x = x0; x <= x1; x++, i++) { const e = em[b[i]]; l[i] = (l[i] & 240) | e; if (e) { Q[t++ & mask] = i; } } }
			const seedEdge = (x, y, z) => { const i = this.i(x, y, z); if ((l[i] >> sh) & 15) Q[t++ & mask] = i; };
			if (sky) for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) { let i = this.i(x0, y, z); for (let x = x0; x <= x1; x++, i++) { const v = l[i] >> 4; if (v < 2) continue; if ((x > x0 && (l[i - 1] >> 4) < v - 1 && !op[b[i - 1]]) || (x < x1 && (l[i + 1] >> 4) < v - 1 && !op[b[i + 1]]) || (z > z0 && (l[i - sx] >> 4) < v - 1 && !op[b[i - sx]]) || (z < z1 && (l[i + sx] >> 4) < v - 1 && !op[b[i + sx]])) Q[t++ & mask] = i; } }
			if (!all) for (let y = y0; y <= y1; y++) { if (x0 > 0) for (let z = z0; z <= z1; z++) seedEdge(x0 - 1, y, z); if (x1 < sx - 1) for (let z = z0; z <= z1; z++) seedEdge(x1 + 1, y, z); if (z0 > 0) for (let x = x0; x <= x1; x++) seedEdge(x, y, z0 - 1); if (z1 < sz - 1) for (let x = x0; x <= x1; x++) seedEdge(x, y, z1 + 1); }
			while (h < t) {
				const i = Q[h++ & mask], v = (l[i] >> sh) & 15; if (v < 2) continue; const x = i % sx, z = ((i / sx) | 0) % sz, y = (i / (sx * sz)) | 0;
				for (let d = 0; d < 6; d++) {
					if (d === 0 && y === sy - 1 || d === 1 && y === 0 || d === 2 && x === sx - 1 || d === 3 && x === 0 || d === 4 && z === sz - 1 || d === 5 && z === 0) continue;
					const nx = x + (d === 2) - (d === 3), nz = z + (d === 4) - (d === 5); if (nx < x0 || nx > x1 || nz < z0 || nz > z1) continue;
					const j = i + st[d], s = b[j]; if (op[s]) continue; const nv = v - 1 - (lf[s] ? 1 : 0); if (((l[j] >> sh) & 15) < nv) { l[j] = (l[j] & keep) | (nv << sh); Q[t++ & mask] = j; }
				}
			}
		}
	}
	// ---- mesh one 16x16 column; returns {solid, clear} vertex data (20 bytes a vertex)
	mesh(cx, cz, clip) {
		const out = [new Buf(), new Buf()], { b, l, sx, sy, sz } = this, x0 = cx * 16, z0 = cz * 16, X1 = Math.min(sx, x0 + 16), Z1 = Math.min(sz, z0 + 16); let yMax = 0;
		for (let z = z0; z < Z1; z++) for (let x = x0; x < X1; x++) yMax = Math.max(yMax, this.top[z * sx + x]);
		const op = ST.opaque, gl = ST.glass, st = [-sx * sz, sx * sz, -sx, sx, -1, 1];
		for (let y = 0; y <= yMax; y++) for (let z = z0; z < Z1; z++) for (let x = x0; x < X1; x++) {
			const i = this.i(x, y, z), s = b[i]; if (!s || (clip && clip(x, y, z))) continue;
			const nb = d => { const X = x + (d === 5) - (d === 4), Y = y + (d === 1) - (d === 0), Z = z + (d === 3) - (d === 2); if (!this.in(X, Y, Z)) return Y < 0 ? -2 : -1; if (clip && clip(X, Y, Z)) return -1; return b[i + st[d]]; };
			if (op[s]) { let hid = true; for (let d = 0; d < 6 && hid; d++) { const n = nb(d); if (n !== -2 && (n < 0 || !op[n])) hid = false; } if (hid) continue; }
			const sets = ST.quads[s], quads = sets.length > 1 ? sets[(hash(x, y, z) * sets.length) | 0] : sets[0], buf = out[ST.layer[s]];
			for (const q of quads) {
				if (q.cull >= 0) { const n = nb(q.cull); if (n === -2) continue; if (n >= 0 && (op[n] || (n === s && (gl[s] || ST.layer[s])) || (ST.base[n] === 'water' && ST.base[s] === 'water'))) continue; }
				const nv = DIRS[DN[q.n]], ax = q.n >> 1, off = q.cull >= 0 ? 0.5 : 0.04, axis = ax === 0 ? 1 : ax === 1 ? 2 : 0;   // axis of the normal: 0 down/up=y, 1 north/south=z, 2 west/east=x
				const a1 = (axis + 1) % 3, a2 = (axis + 2) % 3; buf.need(80); const start = buf.n; const aos = [];
				for (let k = 0; k < 4; k++) {
					const p = q.p[k], c = [x + p[0] + nv[0] * off, y + p[1] + nv[1] * off, z + p[2] + nv[2] * off]; let sk = 0, bl = 0, n = 0, occ = 0;
					for (let m = 0; m < 4; m++) { const g = c.slice(); g[a1] += (m & 1 ? .5 : -.5) * .98; g[a2] += (m & 2 ? .5 : -.5) * .98; const X = Math.floor(g[0]), Y = Math.floor(g[1]), Z = Math.floor(g[2]); if (!this.in(X, Y, Z)) { sk += 15; n++; continue; } if (clip && clip(X, Y, Z)) { sk += 15; n++; continue; } const j = this.i(X, Y, Z); if (op[b[j]]) { occ++; continue; } sk += l[j] >> 4; bl += l[j] & 15; n++; }
					if (!n) { n = 1; } const ao = [255, 205, 160, 118, 118][occ]; aos.push(ao);
					buf.vert((x + p[0]) * 32, (y + p[1]) * 32, (z + p[2]) * 32, q.t, q.uv[k][0], q.uv[k][1], q.n | (q.noshade ? 8 : 0) | (q.win ? 16 : 0), q.tint, sk / n * 17, bl / n * 17, ao, q.lit);
				}
				if (aos[0] + aos[2] < aos[1] + aos[3]) buf.flip(start);      // split the quad along the brighter diagonal
			}
		}
		return out;
	}
}
class Buf {
	constructor() { this.a = new ArrayBuffer(4096); this.dv(); this.n = 0; }
	dv() { this.i16 = new Int16Array(this.a); this.u8 = new Uint8Array(this.a); }
	need(k) { if (this.n + k > this.a.byteLength) { const o = this.u8; this.a = new ArrayBuffer(this.a.byteLength * 2); this.dv(); this.u8.set(o); } }
	vert(x, y, z, t, u, v, n, tint, sk, bl, ao, lit) { const p = this.n, i = p >> 1, s = this.i16, c = this.u8; s[i] = Math.round(x); s[i + 1] = Math.round(y); s[i + 2] = Math.round(z); s[i + 3] = t; c[p + 8] = clamp(Math.round(u * 128), 0, 255); c[p + 9] = clamp(Math.round(v * 128), 0, 255); c[p + 10] = n; c[p + 11] = tint; c[p + 12] = sk; c[p + 13] = bl; c[p + 14] = ao; c[p + 15] = lit; this.n += 16; }
	flip(s) { const c = this.u8, f = c.slice(s, s + 16); c.copyWithin(s, s + 16, s + 64); c.set(f, s + 48); }
	bytes() { return new Uint8Array(this.a, 0, this.n); }
}
