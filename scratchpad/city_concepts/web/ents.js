// Villagers (the game's own model and textures), player-shaped people, particles, loose blocks and held items.
'use strict';
const ENT = { names: new Map(), images: [] };
class Draw {
	constructor(world) { this.w = world; this.f = [new Float32Array(19 * 4 * 20000), new Float32Array(19 * 4 * 20000)]; this.n = [0, 0]; this.L = [1, 0, 1, 0]; this.C = [1, 1, 1, 1]; }
	begin() { this.n = [0, 0]; }
	light(p) { const w = this.w, x = Math.floor(p[0]), y = Math.floor(p[1]), z = Math.floor(p[2]); let v = 240; if (w.in(x, y, z)) { v = w.l[w.i(x, y, z)]; if (ST.opaque[w.get(x, y, z)]) v = w.l[w.i(x, Math.min(w.sy - 1, y + 1), z)]; } this.L = [(v >> 4) / 15, (v & 15) / 15, 1, 0]; }
	quad(i, p, uv, n, layer, kind, lit = 0, tint = 0) { const need = (this.n[i] + 1) * 76; if (need > this.f[i].length) { const o = this.f[i]; this.f[i] = new Float32Array(o.length * 2); this.f[i].set(o); } const f = this.f[i]; let k = this.n[i]++ * 76; for (let v = 0; v < 4; v++) { f[k] = p[v][0]; f[k + 1] = p[v][1]; f[k + 2] = p[v][2]; f[k + 3] = layer; f[k + 4] = uv[v][0]; f[k + 5] = uv[v][1]; f[k + 6] = kind; f[k + 7] = lit; f[k + 8] = n[0]; f[k + 9] = n[1]; f[k + 10] = n[2]; f[k + 11] = this.L[0]; f[k + 12] = this.L[1]; f[k + 13] = this.L[2]; f[k + 14] = tint; f[k + 15] = this.C[0]; f[k + 16] = this.C[1]; f[k + 17] = this.C[2]; f[k + 18] = this.C[3]; k += 19; } }
	/** A loose block: state drawn with its centre at p, scaled, turned. */
	block(state, p, scale = 1, rx = 0, ry = 0, rz = 0, m = null) { const s = typeof state === 'string' ? S(state) : state; if (!m) this.light(p); const X = q => { let r = [q[0] - .5, q[1] - .5, q[2] - .5]; r = rot(rot(rot(r, 0, rx, [0, 0, 0]), 2, rz, [0, 0, 0]), 1, ry, [0, 0, 0]); r = V.mul(r, scale); return m ? ap(m, V.add(r, p)) : V.add(r, p); }; for (const q of ST.quads[s][0]) { const P = q.p.map(X), n = V.norm(V.cross(V.sub(P[1], P[0]), V.sub(P[2], P[0]))); this.quad(ST.layer[s] ? 1 : 0, P, q.uv, n, q.t, 1, q.lit / 255, q.tint); } }
	/** Flat-coloured box, for things that have no block (beams, ropes, ui markers in the world). */
	cube(a, b, col, lit = 0, m = null) { this.C = [...col, 1].slice(0, 4); const i = col[3] !== undefined && col[3] < 1 ? 1 : 0; if (!m) this.light(V.mix(a, b, .5)); for (const d of DN) { let P = corners[d](a, b), n = DIRS[d]; if (m) { P = P.map(q => ap(m, q)); n = V.norm(V.cross(V.sub(P[1], P[0]), V.sub(P[2], P[0]))); } this.quad(i, P, [[0, 0], [0, 1], [1, 1], [1, 0]], n, 0, 2, lit); } this.C = [1, 1, 1, 1]; }
	beam(a, b, r, col, lit = 1) { const d = V.norm(V.sub(b, a)), u = V.norm(V.cross(d, Math.abs(d[1]) > .9 ? [1, 0, 0] : [0, 1, 0])), v = V.cross(d, u), m = [u, v, d]; const c = (p, i, j) => [0, 1, 2].map(k => p[k] + u[k] * i * r + v[k] * j * r); this.C = [...col, 1].slice(0, 4); this.L = [1, 1, 1, 0]; const i = col[3] !== undefined ? 1 : 0; for (const [x, y, X, Y] of [[-1, -1, 1, -1], [1, -1, 1, 1], [1, 1, -1, 1], [-1, 1, -1, -1]]) this.quad(i, [c(a, x, y), c(b, x, y), c(b, X, Y), c(a, X, Y)], [[0, 0], [0, 1], [1, 1], [1, 0]], V.norm(V.add(V.mul(u, x + X), V.mul(v, y + Y))), 0, 2, lit); this.C = [1, 1, 1, 1]; }
	puff(p, s, col, a, cam, lit = 0, seed = 0, kind = 3) { const r = cam.right, u = cam.upv; this.light(p); this.C = [col[0], col[1], col[2], a]; const c = (i, j) => [p[0] + (r[0] * i + u[0] * j) * s, p[1] + (r[1] * i + u[1] * j) * s, p[2] + (r[2] * i + u[2] * j) * s]; this.quad(1, [c(-1, 1), c(-1, -1), c(1, -1), c(1, 1)], [[0, 0], [0, 1], [1, 1], [1, 0]], [0, 1, 0], seed, kind, lit); this.C = [1, 1, 1, 1]; }
}
// ---- model parts. m = [r00..r22, tx,ty,tz] row-major 3x3 + translation
const ap = (m, p) => [m[0] * p[0] + m[1] * p[1] + m[2] * p[2] + m[9], m[3] * p[0] + m[4] * p[1] + m[5] * p[2] + m[10], m[6] * p[0] + m[7] * p[1] + m[8] * p[2] + m[11]];
const mm = (a, b) => { const r = []; for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) r[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j]; const t = ap(a, [b[9], b[10], b[11]]); return [...r, ...t]; };
const euler = (x, y, z, t = [0, 0, 0]) => { const cx = Math.cos(x), sx = Math.sin(x), cy = Math.cos(y), sy = Math.sin(y), cz = Math.cos(z), sz = Math.sin(z); return [cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx, sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx, -sy, cy * sx, cy * cx, ...t]; };
const scaleM = (k, t = [0, 0, 0]) => [k, 0, 0, 0, k, 0, 0, 0, k, ...t];
function cubeUV(d, m, layer, u, v, x, y, z, w, h, dp, inf = 0, mir = false, tw = 64, th = 64, lit = 0) {
	const x0 = x - inf, y0 = y - inf, z0 = z - inf, x1 = x + w + inf, y1 = y + h + inf, z1 = z + dp + inf, U = a => a / tw, W = a => a / th;
	const F = (p, u0, v0, u1, v1) => { const P = p.map(q => ap(m, q)); if (mir) [u0, u1] = [u1, u0]; const n = V.norm(V.cross(V.sub(P[2], P[0]), V.sub(P[1], P[0]))); const e = .02; const su = u1 > u0 ? e : -e, sv = v1 > v0 ? e : -e; d.quad(0, P, [[U(u0 + su), W(v0 + sv)], [U(u0 + su), W(v1 - sv)], [U(u1 - su), W(v1 - sv)], [U(u1 - su), W(v0 + sv)]], [-n[0], -n[1], -n[2]].map(a => a), layer, 0, lit); };
	F([[x0, y0, z0], [x0, y1, z0], [x1, y1, z0], [x1, y0, z0]], u + dp, v + dp, u + dp + w, v + dp + h);                       // front
	F([[x1, y0, z1], [x1, y1, z1], [x0, y1, z1], [x0, y0, z1]], u + dp + w + dp, v + dp, u + 2 * dp + 2 * w, v + dp + h);        // back
	const L = [[x0, y0, z1], [x0, y1, z1], [x0, y1, z0], [x0, y0, z0]], R = [[x1, y0, z0], [x1, y1, z0], [x1, y1, z1], [x1, y0, z1]];
	F(mir ? [[x1, y0, z0], [x1, y1, z0], [x1, y1, z1], [x1, y0, z1]] : L, u, v + dp, u + dp, v + dp + h); F(mir ? [[x0, y0, z1], [x0, y1, z1], [x0, y1, z0], [x0, y0, z0]] : R, u + dp + w, v + dp, u + 2 * dp + w, v + dp + h);
	F([[x0, y0, z1], [x0, y0, z0], [x1, y0, z0], [x1, y0, z1]], u + dp, v, u + dp + w, v + dp);                                  // top (y is down)
	F([[x0, y1, z0], [x0, y1, z1], [x1, y1, z1], [x1, y1, z0]], u + dp + w, v, u + dp + 2 * w, v + dp);                          // bottom
}
const facing = (dx, dz) => Math.atan2(-dx, -dz);
const base = (p, yaw, scale = 1, tilt = 0) => { const k = .9375 / 16 * scale, c = Math.cos(yaw), s = Math.sin(yaw), a = [c, 0, s, 0, 1, 0, -s, 0, c, p[0], p[1], p[2]]; return mm(mm(a, euler(tilt, 0, 0)), [-k, 0, 0, 0, -k, 0, 0, 0, k, 0, 24.016 * k, 0]); };
/** o: {skin, walk (distance walked), speed 0..1, look:[yaw,pitch], arms:'fold'|'work'|'up'|'carry', swing 0..1, item, block, sit, scale, tilt} */
function villager(d, p, yaw, o = {}) {
	d.light([p[0], p[1] + 1, p[2]]); if (o.dark) d.L[2] = o.dark; const T = ENT.names.get(o.skin || 'villager:none'), M = base(p, yaw, o.scale || 1, o.tilt || 0), part = (px, py, pz, x = 0, y = 0, z = 0, m = M) => mm(m, euler(x, y, z, [px, py, pz]));
	const lk = o.look || [0, 0], nod = o.nod || 0, H = part(0, 0, 0, lk[1] + nod, lk[0]);
	cubeUV(d, H, T, 0, 0, -4, -10, -4, 8, 10, 8); cubeUV(d, H, T, 32, 0, -4, -10, -4, 8, 10, 8, .51); cubeUV(d, mm(H, euler(-Math.PI / 2, 0, 0)), T, 30, 47, -8, -8, -6, 16, 16, 1); cubeUV(d, part(0, -2, 0, 0, 0, 0, H), T, 24, 0, -1, -1, -6, 2, 4, 2);
	const Bd = part(0, 0, 0); cubeUV(d, Bd, T, 16, 20, -4, 0, -3, 8, 12, 6); cubeUV(d, Bd, T, 0, 38, -4, 0, -3, 8, 20, 6, .5);
	const w = (o.walk || 0) * 2.1, a = (o.speed === undefined ? (o.walk ? 1 : 0) : o.speed) * .62; const leg = o.sit ? [-1.45, -1.45] : [Math.cos(w) * a, Math.cos(w + Math.PI) * a];
	cubeUV(d, part(-2, 12, 0, leg[0], o.sit ? .15 : 0), T, 0, 22, -2, 0, -2, 4, 12, 4); cubeUV(d, part(2, 12, 0, leg[1], o.sit ? -.15 : 0), T, 0, 22, -2, 0, -2, 4, 12, 4, 0, true);
	let hand = null;
	if (!o.arms || o.arms === 'fold') { const A = part(0, 3, -1, -.75); cubeUV(d, A, T, 44, 22, -8, -2, -2, 4, 8, 4); cubeUV(d, A, T, 44, 22, 4, -2, -2, 4, 8, 4, 0, true); cubeUV(d, A, T, 40, 38, -4, 2, -2, 8, 4, 4); hand = mm(M, euler(0, 0, 0, [0, 8, -7])); }
	else {
		const s = o.swing || 0, sw = Math.sin(s * Math.PI); let r = [0, 0, 0], l = [0, 0, 0];
		if (o.arms === 'work') { r = [-1.75 + sw * 1.15, -.12, 0]; l = [Math.cos(w) * a * .8, 0, 0]; } else if (o.arms === 'up') { r = [-2.7 + Math.sin(s * 6.28) * .2, 0, -.2]; l = [-2.7 - Math.sin(s * 6.28) * .2, 0, .2]; } else if (o.arms === 'carry') { r = [-1.15, -.1, 0]; l = [-1.15, .1, 0]; } else if (o.arms === 'walk') { r = [Math.cos(w + Math.PI) * a * .9, 0, 0]; l = [Math.cos(w) * a * .9, 0, 0]; } else if (o.arms === 'point') { r = [-1.5, 0, 0]; }
		const RA = part(-6, 2, 0, ...r), LA = part(6, 2, 0, ...l); for (const [A, mi] of [[RA, false], [LA, true]]) { cubeUV(d, A, T, 44, 22, -2, -2, -2, 4, 8, 4, 0, mi); cubeUV(d, A, T, 40, 38, -2, 6, -2, 4, 4, 4, -.01, mi); }
		hand = o.arms === 'carry' ? mm(M, euler(0, 0, 0, [0, 6, -11])) : mm(RA, euler(0, 0, 0, [0, 9.5, 0]));
	}
	if (o.block) d.block(o.block, [0, 0, 0], o.arms === 'carry' ? 9 : 6, Math.PI, 0, 0, hand); if (o.item) heldItem(d, hand, o.item, o.arms && o.arms !== 'fold');
	return M;
}
function person(d, p, yaw, o = {}) {
	d.light([p[0], p[1] + 1, p[2]]); const T = ENT.names.get(o.skin), G = o.glow ? ENT.names.get(o.glow) : undefined, M = base(p, yaw, o.scale || 1, o.tilt || 0), part = (px, py, pz, x = 0, y = 0, z = 0, m = M) => mm(m, euler(x, y, z, [px, py, pz]));
	const w = (o.walk || 0) * 2.1, a = (o.speed === undefined ? (o.walk ? 1 : 0) : o.speed) * .75, sw = Math.sin((o.swing || 0) * Math.PI), P = o.pose || {}, lk = o.look || [0, 0];
	const q = (m, u, v, bx, u2, v2, inf) => { cubeUV(d, m, T, u, v, ...bx); if (G === undefined) cubeUV(d, m, T, u2, v2, ...bx, inf); else { cubeUV(d, m, T, u2, v2, ...bx, inf); cubeUV(d, m, G, u, v, ...bx, .02, false, 64, 64, 1); cubeUV(d, m, G, u2, v2, ...bx, inf + .02, false, 64, 64, 1); } };
	q(part(0, 0, 0, ...(P.head || [lk[1], lk[0], 0])), 0, 0, [-4, -8, -4, 8, 8, 8], 32, 0, .5); q(part(0, 0, 0, ...(P.body || [0, 0, 0])), 16, 16, [-4, 0, -2, 8, 12, 4], 16, 32, .25);
	const ra = P.ra || [Math.cos(w + Math.PI) * a - sw * 1.6, 0, 0], la = P.la || [Math.cos(w) * a, 0, 0], RA = part(-5, 2, 0, ...ra), LA = part(5, 2, 0, ...la);
	q(RA, 40, 16, [-3, -2, -2, 4, 12, 4], 40, 32, .25); q(LA, 32, 48, [-1, -2, -2, 4, 12, 4], 48, 48, .25);
	q(part(-1.9, 12, 0, ...(P.rl || [Math.cos(w) * a, 0, 0])), 0, 16, [-2, 0, -2, 4, 12, 4], 0, 32, .24); q(part(1.9, 12, 0, ...(P.ll || [Math.cos(w + Math.PI) * a, 0, 0])), 16, 48, [-2, 0, -2, 4, 12, 4], 0, 48, .24);
	if (o.item) heldItem(d, mm(RA, euler(0, 0, 0, [-1, 9.5, 0])), o.item, true); return { M, RA, LA };
}
function heldItem(d, m, name, inHand) { const T = ENT.names.get('item:' + name); if (T === undefined) return; const h = mm(m, inHand ? euler(0, 0, 0, [0, 0, -3]) : euler(-.3, Math.PI / 2, 0)); const s = inHand ? 6.5 : 4; for (const x of [-.45, -.15, .15, .45]) { const P = inHand ? [[x, s, s], [x, -s, s], [x, -s, -s], [x, s, -s]] : [[x, -s, -s], [x, s, -s], [x, s, s], [x, -s, s]]; const Q = P.map(q => ap(h, inHand ? [q[0], q[1] - 1, q[2] - 2] : q)); d.quad(0, Q, inHand ? [[1, 1], [1, 0], [0, 0], [0, 1]].map(a => a) : [[0, 0], [0, 1], [1, 1], [1, 0]], V.norm(V.cross(V.sub(Q[1], Q[0]), V.sub(Q[2], Q[0]))), T, 0); } }
const IMG = src => new Promise((ok, no) => { const i = new Image(); i.onload = () => ok(i); i.onerror = () => no(new Error('image ' + src)); i.src = src; });
async function loadEntities() {
	const add = (n, i) => { ENT.names.set(n, ENT.images.length); ENT.images.push(i); }, mc = p => IMG('/mc/' + p + '.png'), md = p => IMG('/mod/' + p + '.png');
	const stack = ims => { const c = document.createElement('canvas'); c.width = c.height = 128; const x = c.getContext('2d'); x.imageSmoothingEnabled = false; for (const i of ims) x.drawImage(i, 0, 0, i.width, i.height, 0, 0, 128, 128 * i.height / i.width); return c; };
	const V0 = await mc('entity/villager/villager'), types = {}; for (const t of ['plains', 'savanna', 'taiga', 'desert', 'snow', 'jungle', 'swamp']) types[t] = await mc('entity/villager/type/' + t);
	const prof = { none: null }; for (const p of ['armorer', 'butcher', 'cartographer', 'cleric', 'farmer', 'fisherman', 'fletcher', 'leatherworker', 'librarian', 'mason', 'shepherd', 'toolsmith', 'weaponsmith', 'nitwit']) prof[p] = await mc('entity/villager/profession/' + p); prof.cop = await md('entity/villager/profession/city_cop'); prof.builder = await md('entity/villager/profession/repair_worker');
	for (const t in types) for (const p in prof) { if (t !== 'plains' && !['none', 'nitwit', 'farmer', 'librarian', 'butcher', 'shepherd', 'cleric', 'cartographer'].includes(p)) continue; add(`villager:${p}${t === 'plains' ? '' : ':' + t}`, stack([V0, types[t], ...(prof[p] ? [prof[p]] : [])])); }
	const vil = 'entity/syndicate/'; for (const n of ['gunman', 'hideout_enforcer', 'hood', 'kingpin', 'masked', 'site_agent', 'site_soldier', 'thug_a', 'thug_c']) add('p:' + n, await md(vil + n));
	for (const n of ['commander_varga', 'salvage_gunner', 'salvage_merc']) add('p:' + n, await md(vil + 'sub_pen/' + n)); add('p:crypt_lord', await md('entity/hideout/crypt_lord')); add('p:hero', await md('entity/green_lantern/suits/classic')); add('p:scientist', await md(vil + 'site_cultist'));
	for (const n of ['steve', 'alex', 'ari', 'kai', 'makena', 'zuri']) add('p:' + n, await mc('entity/player/wide/' + n));
	for (const n of ['iron_pickaxe', 'iron_axe', 'iron_shovel', 'brick', 'bread', 'apple', 'paper', 'stick', 'emerald', 'iron_hoe', 'book', 'crossbow_standby', 'cooked_beef', 'map', 'bucket', 'potato']) add('item:' + n, await mc('item/' + n));
}
