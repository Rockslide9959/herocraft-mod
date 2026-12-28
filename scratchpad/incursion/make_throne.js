// v0.18.11: Doom's throne, its steps and the glass behind it: the preview's own shapes and pictures (throne.js), written down for the game.
// node scratchpad/incursion/make_throne.js  ->  assets/projecthero/incursion/throne.bin and textures/entity/incursion/throne_*.png
'use strict';
const fs = require('fs'), vm = require('vm'), path = require('path'), P = require('./pnglib.js'), here = f => fs.readFileSync(path.join(__dirname, f), 'utf8'), A = path.join(__dirname, '../../src/main/resources/assets/projecthero/');
const TEX = {}, names = new Map(), quads = [];
// only what the pictures use of a canvas: whole pixels
const document = { createElement: () => { const c = { width: 0, height: 0, getContext: () => ({ set fillStyle(v) { c.f = v.match(/\d+/g).map(Number); }, fillRect(x, y, w, h) { c.px = c.px || Buffer.alloc(c.width * c.height * 4); for (let b = Math.round(y); b < y + h; b++) for (let a = Math.round(x); a < x + w; a++) if (a >= 0 && b >= 0 && a < c.width && b < c.height) c.px.set([...c.f.slice(0, 3), 255], (b * c.width + a) * 4); } }) }; return c; } };
const box = { Math, console, document, Uint8Array, Int32Array, Float32Array, Map, GLOSS: 0, TIME: 0, CAM: { eye: [0, 0, 0] }, ENT: { names }, L3: (n, c) => { names.set(n, names.size); TEX[n] = c; }, SCENES: {}, OLD: {}, ribbon() { }, glow() { }, n1: () => 0, G: 0 };
box.ap = (m, p) => [m[0] * p[0] + m[1] * p[1] + m[2] * p[2] + m[9], m[3] * p[0] + m[4] * p[1] + m[5] * p[2] + m[10], m[6] * p[0] + m[7] * p[1] + m[8] * p[2] + m[11]];
box.mm = (a, b) => { const r = []; for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) r[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j]; const t = box.ap(a, [b[9], b[10], b[11]]); return [...r, ...t]; };
box.euler = (x, y, z, t = [0, 0, 0]) => { const cx = Math.cos(x), sx = Math.sin(x), cy = Math.cos(y), sy = Math.sin(y), cz = Math.cos(z), sz = Math.sin(z); return [cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx, sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx, -sy, cy * sx, cy * cx, ...t]; };
vm.createContext(box); const plain = s => s.replace(/^(const|let) /gm, 'var ').replace(/^'use strict';/m, '');
vm.runInContext(plain(here('latveria/math.js')), box);
let src = here('throne_preview.js'); src = src.slice(0, src.indexOf('// ---- him in it')); vm.runInContext(plain(src), box);
box.throneTex();
const O = box.TH0, d = { C: [1, 1, 1, 1], L: [], light() { }, quad(k, p, uv, n, t, kind, lit) { quads.push({ p: p.map(q => q.map((v, i) => v - O[i])), uv, n, t, lit: lit || 0, c: this.C.slice(0, 3) }); } };
box.throneRoom(d, 1, { norays: true }); const room = quads.length; box.throne3(d);
// a high stepped back with an edge of gold, dark against the glass: from the far end of the hall the throne is the first thing one sees
const slab = (n, x0, y0, z0, x1, y1, z1, c, lit) => { const t = names.get(n), f = (p, nn, w, h) => quads.push({ p, uv: [[0, h], [w, h], [w, 0], [0, 0]], n: nn, t, lit, c }), w = Math.min(1, (x1 - x0) / 4), h = Math.min(1, (y1 - y0) / 4); f([[x0, y0, z1], [x1, y0, z1], [x1, y1, z1], [x0, y1, z1]], [0, 0, 1], w, h); f([[x0, y1, z1], [x1, y1, z1], [x1, y1, z0], [x0, y1, z0]], [0, 1, 0], w, .1); f([[x0, y0, z0], [x0, y0, z1], [x0, y1, z1], [x0, y1, z0]], [-1, 0, 0], .1, h); f([[x1, y0, z1], [x1, y0, z0], [x1, y1, z0], [x1, y1, z1]], [1, 0, 0], .1, h); };
{ const W = [[-.4, 2.6, 3.7], [2.6, 5.4, 3], [5.4, 8.4, 2.3], [8.4, 11.2, 1.6], [11.2, 13.6, .9]], G = [1, .5, .1], e = .13; W.forEach(([a, b, w], i) => { slab('thr_stone', -w, a, -1.55, w, b, -1.2, [.62, .62, .66], 0); const next = i < 4 ? W[i + 1][2] : 0; for (const s of [-1, 1]) { const x = s * w; slab('thr_stone', Math.min(x, x - s * e), a, -1.2, Math.max(x, x - s * e), b, -1.12, G, .95); slab('thr_stone', Math.min(x, s * next), b - e, -1.2, Math.max(x, s * next), b, -1.12, G, .95); } }); }
for (const q of quads.slice(0, room)) if ([...names.keys()][q.t] === 'thr_stone') q.c = q.c.map(v => v * 1.7); // the steps
const order = [...names.keys()], win = t => order[t].startsWith('thr_win'), TOP = 1.75, b = [];
const i32 = v => { const q = Buffer.alloc(4); q.writeInt32BE(v); b.push(q); }, f32 = v => { const q = Buffer.alloc(4); q.writeFloatBE(v); b.push(q); };
i32(order.length); for (const n of order) { const q = Buffer.from(n.replace('thr_', 'throne_')); i32(q.length); b.push(q); }
i32(quads.length); i32(room);
for (const q of quads) { i32(q.t); f32(q.lit); const g = q.lit === .95 ? 1.5 : win(q.t) ? 3.2 : 1 / TOP * (order[q.t] === 'thr_orn' ? TOP : 1); for (const v of q.c) f32(Math.min(1, v * g)); q.n.forEach(f32); for (let i = 0; i < 4; i++) { q.p[i].forEach(f32); q.uv[i].forEach(f32); } }
fs.mkdirSync(A + 'incursion', { recursive: true }); fs.writeFileSync(A + 'incursion/throne.bin', Buffer.concat(b));
for (const n of order) { const c = TEX[n], px = Buffer.from(c.px); if (n === 'thr_stone') for (let i = 0; i < px.length; i++) if (i % 4 < 3) px[i] = Math.min(255, px[i] * TOP); P.write(A + `textures/entity/incursion/${n.replace('thr_', 'throne_')}.png`, 128, 128, px); }
const lo = [9, 9, 9], hi = [-9, -9, -9]; for (const q of quads.slice(room)) for (const p of q.p) p.forEach((v, i) => { lo[i] = Math.min(lo[i], v); hi[i] = Math.max(hi[i], v); }); console.log(quads.length, 'quads,', room, 'of the room; the throne', lo.map(v => v.toFixed(2)).join(), 'to', hi.map(v => v.toFixed(2)).join());
