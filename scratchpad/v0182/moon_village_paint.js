// v0.18.2 Moon villages: every texture (blocks, wall paintings, item icons), painted from code.
// node scratchpad/v0182/moon_village_paint.js      (models, data and lang: moon_village_data.js; skins: moon_village_skins.js)
'use strict';
const fs = require('fs'), path = require('path');
const PNG = require('../pnglib.js');
const A = path.join(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'projecthero');

const hash = (x, y, s = 0) => { let h = (Math.imul(x | 0, 374761393) + Math.imul(y | 0, 668265263) + Math.imul(s | 0, 1442695041)) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };
const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
const cl = v => Math.max(0, Math.min(255, Math.round(v)));
const img = (W = 16, H = W) => ({ W, H, px: Buffer.alloc(W * H * 4) });
const set = (m, x, y, c, a = 255) => { x |= 0; y |= 0; if (c && x >= 0 && y >= 0 && x < m.W && y < m.H) { const i = (y * m.W + x) * 4; m.px[i] = cl(c[0]); m.px[i + 1] = cl(c[1]); m.px[i + 2] = cl(c[2]); m.px[i + 3] = a; } };
const get = (m, x, y) => [...m.px.subarray((y * m.W + x) * 4, (y * m.W + x) * 4 + 4)];
const save = (m, rel, meta) => { const p = path.join(A, 'textures', rel + '.png'); fs.mkdirSync(path.dirname(p), { recursive: true }); PNG.write(p, m.W, m.H, m.px); if (meta) fs.writeFileSync(p + '.mcmeta', JSON.stringify(meta, null, 2) + '\n'); };
const fill = (m, f) => { for (let y = 0; y < m.H; y++) for (let x = 0; x < m.W; x++) { const c = f(x, y); if (c) set(m, x, y, c, c[3] === undefined ? 255 : c[3]); } return m; };
const block = (n, f) => save(fill(img(), f), 'block/' + n);
const pick = (ramp, t) => hex(ramp[Math.max(0, Math.min(ramp.length - 1, Math.floor(t * ramp.length)))]);
// tiling soft noise, 0..1
const soft = (x, y, s, cell = 4) => { const n = 16 / cell, X = Math.floor(x / cell), Y = Math.floor(y / cell), fx = x / cell - X, fy = y / cell - Y, h = (a, b) => hash((a + n) % n, (b + n) % n, s); const q = t => t * t * (3 - 2 * t);
  return (h(X, Y) * (1 - q(fx)) + h(X + 1, Y) * q(fx)) * (1 - q(fy)) + (h(X, Y + 1) * (1 - q(fx)) + h(X + 1, Y + 1) * q(fx)) * q(fy); };

// ================================================================== palettes
const WOOD = ['#8C8577', '#A39B8A', '#B7AF9D', '#C8C0AD', '#D8D1BF'];            // pale grey mushroom wood
const GLOW = ['#1E6F8C', '#2F9DB4', '#55C9D6', '#8CE9EC', '#D2FBF7'];
const MOSS = ['#1D4A52', '#26606A', '#2F7A80', '#3F9A97', '#63BFB2'];
const EMBER = ['#8C3A1E', '#C4602A', '#EA9440', '#FFC873', '#FFF0C4'];
const INDIGO = ['#262C5C', '#323B78', '#424E96', '#5866B0', '#7C89C8'];
const OCHRE = ['#7C4C1E', '#9C6527', '#BC8034', '#D59B4B', '#E8BC77'];
const ROSE = ['#6C2F44', '#8B4058', '#A9566E', '#C27489', '#DA9DAB'];
const CREAM = ['#A89C86', '#C2B79F', '#D8CEB6', '#E9E1CC', '#F6F1E2'];
const CLAY = [['#6E5148', '#8A6758', '#A47E6B', '#BD9782', '#D3B29E'], ['#3B4568', '#4C5980', '#62709A', '#7F8DB3', '#A6B1CE'], ['#8F8574', '#A89E8B', '#BFB5A1', '#D3CAB7', '#E6DFCF']];

// ================================================================== blocks
block('moonwood_stem', (x, y) => pick(WOOD, 0.15 + 0.5 * soft(x, y * 0.25, 1, 2) + ((x * 5 + 3) % 16 < 3 ? -0.15 : 0.12) + (hash(x, y, 4) - 0.5) * 0.2));
block('moonwood_stem_top', (x, y) => { const d = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5)), r = Math.hypot(x - 7.5, y - 7.5); return d > 6.6 ? pick(WOOD, 0.2 + hash(x, y, 2) * 0.3) : pick(WOOD, 0.62 + 0.18 * Math.sin(r * 2.1) + (hash(x, y, 3) - 0.5) * 0.2); });
block('moonwood_planks', (x, y) => { const row = y >> 2, j = [5, 12, 2, 9][row]; if ((y & 3) === 3) return pick(WOOD, 0.02); if (x === j) return pick(WOOD, 0.15); const t = 0.5 + (hash(row, x > j ? 1 : 0, 7) - 0.5) * 0.22 + (soft(x * 0.5, y * 4, 9, 2) - 0.5) * 0.35 + ((y & 3) === 0 ? 0.14 : 0); return pick(WOOD, t); });
block('moonmoss', (x, y) => pick(MOSS, 0.1 + soft(x, y, 11, 4) * 0.5 + hash(x, y, 12) * 0.38));
block('moonglow_cap_block', (x, y) => { const s = [[3, 3, 2.2], [11, 5, 2.8], [5, 11, 2.6], [13, 13, 1.8], [9, 0, 1.4], [9, 15, 1.4]].some(([a, b, r]) => Math.hypot(x - a, y - b) < r); return s ? pick(GLOW, 0.75 + hash(x, y, 2) * 0.25) : pick(['#1B4F73', '#216187', '#28749B', '#338BAE'], soft(x, y, 5, 4) * 0.6 + hash(x, y, 6) * 0.4); });
block('moon_crystal', (x, y) => { const f = ((x * 2 + y + 32) % 11) / 11, g = ((x - 2 * y + 64) % 13) / 13; return pick(GLOW, 0.25 + 0.4 * f + 0.25 * g + (hash(x, y, 3) > 0.96 ? 0.4 : 0)); });
block('moon_plaster', (x, y) => pick(['#B9B3A8', '#C6C0B4', '#D1CCC0', '#DAD6CB'], soft(x, y, 21, 8) * 0.55 + soft(x, y, 22, 2) * 0.25 + hash(x, y, 23) * 0.2 + (hash(x, y, 24) > 0.97 ? -0.4 : 0)));

const weave = ramp => (x, y) => {
  // woven threads, a band of diamonds and two cream stripes
  let t = 0.42 + ((x + y) & 1 ? 0.13 : -0.05) + (hash(x, y, 31) - 0.5) * 0.14;
  const b = (y + 8) % 16, dx = Math.abs((x % 8) - 3.5);
  if (b === 1 || b === 14) return pick(CREAM, 0.45 + ((x + y) & 1 ? 0.2 : 0));
  if (b >= 4 && b <= 11) { const d = dx + Math.abs(b - 7.5); if (d < 2) return pick(CREAM, 0.55 + ((x & 1) ? 0.15 : 0)); if (d < 4.1 && d > 3) t -= 0.3; }
  return pick(ramp, t);
};
for (const [n, r] of [['indigo', INDIGO], ['ochre', OCHRE], ['rose', ROSE]]) block('moonweave_' + n, weave(r));
block('moonweave_mat', (x, y) => y === 0 || x === 0 || x === 15 ? pick(INDIGO, 0.3 + (x + y & 1) * 0.2) : (y % 5) === 2 ? pick(ROSE, 0.5 + (x & 1) * 0.2) : pick(CREAM, 0.3 + (((x >> 1) + y) & 1) * 0.28 + hash(x, y, 8) * 0.1));
block('moonweave_pillow', (x, y) => (x + y) % 8 === 0 ? pick(OCHRE, 0.7) : pick(INDIGO, 0.5 + ((x + y) & 1) * 0.15 + (y < 3 ? 0.2 : 0)));
block('woven_rope', (x, y) => { const t = ((x * 2 + y) % 6) / 6; return pick(['#6F5F43', '#8E7C59', '#AB9870', '#C6B58D'], t); });

CLAY.forEach((ramp, k) => block('moon_jar_' + k, (x, y) => {
  // side: shaded round left to right, a painted band; the model takes the top from row 0-3
  const round = 0.78 - Math.abs(x - 6) / 13;
  const b = y % 16;
  if (b === 5 || b === 11) return pick(k === 2 ? INDIGO : CREAM, round);
  if (b > 5 && b < 11) { const z = Math.abs((x % 4) - 1.5) + Math.abs(b - 8); if (k === 0 ? z < 1.6 : k === 1 ? (x + b) % 4 === 0 : b === 8 || (x % 4 === 1 && b > 6 && b < 10)) return pick(k === 2 ? ROSE : CREAM, round); }
  return pick(ramp, round + (hash(x, y, 41 + k) - 0.5) * 0.16);
}));
block('moon_jar_inside', (x, y) => pick(['#1A1518', '#231C20', '#2D2429'], hash(x, y, 3)));
block('crystal_lantern', (x, y) => { const c = 1 - Math.abs(x - 7.5) / 9; return pick(GLOW, 0.35 + c * 0.6 + (((x + y) % 5) === 0 ? -0.2 : 0)); });
block('ember_lantern', (x, y) => { const c = 1 - Math.abs(x - 7.5) / 9; return pick(EMBER, 0.3 + c * 0.6 + (((x + y) % 5) === 0 ? -0.2 : 0)); });

// the veil: a thin shimmering film, 16 slow frames
{ const F = 16, m = img(16, 16 * F);
  for (let f = 0; f < F; f++) for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const a = f / F * Math.PI * 2, u = x / 16 * Math.PI * 2, w = y / 16 * Math.PI * 2;
    const t = 0.5 + 0.25 * Math.sin(u + w + a) + 0.25 * Math.sin(2 * w - u + 2 * a + Math.sin(u + a));
    const line = t > 0.44 && t < 0.56;
    set(m, x, y + 16 * f, line ? hex('#DDFDFF') : mix(hex('#3FB7D6'), hex('#8FF2F2'), t), line ? 150 : 48 + t * 46);
  }
  save(m, 'block/air_veil', { animation: { frametime: 3, interpolate: true } }); }

// ---------------- plants (cutout)
const art = (n, rows, pal) => { const m = img(16, rows.length); rows.forEach((r, y) => [...r].forEach((c, x) => c !== '.' && c !== ' ' && set(m, x, y, hex(pal[c])))); save(m, n); return m; };
const SH = { a: GLOW[1], b: GLOW[2], c: GLOW[3], d: GLOW[4], o: '#164C66', s: WOOD[1], t: WOOD[3], u: WOOD[4], l: MOSS[2], m: MOSS[3], k: MOSS[1] };
const E = '................';
art('block/moonglow_mushroom_0', [E, E, E, E, E, E, E, E, E, E, E, E, '.......bb.......', '......acca......', '.......ts.......', '.......ts.......'], SH);
art('block/moonglow_mushroom_1', [E, E, E, E, E, E, E, E, E, '......abb.......', '.....abccb......', '.....oacbo......', '......ts........', '......ts...bb...', '......ts..accb..', '......ts...ts...'], SH);
art('block/moonglow_mushroom_2', [E, E, E, E, E, '.....abbb.......', '....abcccb......', '...abcddccb.....', '...oabccbao.....', '.....otso.......', '......ts...bb...', '......ts..accb..', '......ts..oacbo.', '..bb..ts...ts...', '.accb.ts...ts...', '..ts..ts...ts...'], SH);
art('block/moonglow_mushroom_3', [E, '......abbb......', '....abbcccb.....', '...abccddccb....', '..abcddccddcb...', '..oabccddccbo...', '...ooacccboo....', '......otso.bb...', '......ts.abccb..', '..bb..ts.acddcb.', '.accb.ts.oabcbo.', '.cddc.ts...ts...', '.oabo.tss..ts...', '..ts..tts..ts...', '..ts..tts.tts...', '..tss.tts.ts....'], SH);
art('block/moonmoss_strands', ['..l...m..k..l...', '..l.k.m..l..l.k.', '..m.l.l..l..m.l.', '..l.l.l.km..l.l.', '.cl.m.l..l..l.m.', '..l.l.mb.l..lcl.', '..m.l.l..m..m.l.', '..l.lcl..l..l...', '..l.m.l..l..l...', '....l.m.cl..m...', '....l.l..m..lb..', '...bl.l..l......', '....m.lb.l......', '......m..l......', '......l.........', '......d.........'], SH);
art('block/moonmoss_strands_body', ['..l...m..k..l...', '..l.k.m..l..l.k.', '..m.l.l..l..m.l.', '..l.l.l.km..l.l.', '.cl.m.l..l..l.m.', '..l.l.mb.l..lcl.', '..m.l.l..m..m.l.', '..l.lcl..l..l.l.', '..l.m.l..l..l.m.', '..m.l.m.cl..m.l.', '..l.l.l..m..lbl.', '..lbl.l..l..l.l.', '..l.m.lb.l..m.k.', '..m.k.m..l..l.l.', '..l.l.l..m..l.m.', '..l.l.l..l..l.l.'], SH);
art('block/air_bloom', [E, '.....d....d.....', '....dcd..dcd....', '..d..cbddbc..d..', '.dcc.bcddcb.ccd.', '..bccbdccdbccb..', '...abbccccbba...', '.dccbbcddcbbccd.', '..dcbabccbabcd..', '....a.abba.a....', '...m...mk...m...', '..lml..mk..lml..', '...klm.mk.mlk...', '.....klmkml.....', '.......mk.......', '......kmkk......'], SH);
art('block/drying_mushrooms', ['.......r........', '......abb.......', '.....abccb......', '......ots.......', '.......r........', '......bba.......', '.....bccba......', '.......sto......', '.......r........', '......abb.......', '.....acdcb......', '......ots.......', '.......r........', '.......bb.......', '......accb......', '.......ts.......'], { ...SH, r: '#8E7C59' });
{ // a crystal cluster: five shards fanned out
  const m = img(); for (const [bx, tx, ty, w] of [[7.5, 7.5, 1, 2.1], [5, 2.5, 5, 1.6], [10, 13, 4, 1.7], [3.5, 1, 10, 1.2], [12, 15, 10, 1.1]]) for (let y = ty; y < 16; y++) { const t = (y - ty) / (16 - ty), cx = tx + (bx - tx) * t, r = Math.min(w, 0.4 + (y - ty) * 0.7); for (let x = Math.ceil(cx - r); x <= cx + r; x++) set(m, x, y, pick(GLOW, x < cx - 0.3 ? 0.85 - t * 0.2 : x > cx + r - 1 ? 0.1 + t * 0.1 : 0.5 + (y % 4 === 0 ? 0.2 : 0))); }
  save(m, 'block/moon_crystal_cluster'); }
{ const m = img(); for (let x = 0; x < 16; x++) for (const b of [4, 10]) { const y = b + Math.round(1.6 * Math.sin(x / 15 * Math.PI)); for (let k = 0; k < 2; k++) set(m, x, y + k, hex((x + k) % 3 ? (k ? '#8E7C59' : '#C6B58D') : '#6F5F43')); } save(m, 'block/rope_rail'); }

// ================================================================== wall paintings: mineral paint on rock, worn by time
const INK = { coal: hex('#26222B'), rust: hex('#9C4527'), ochre: hex('#D08F3C'), chalk: hex('#EFE8D6'), blue: hex('#37508F'), teal: hex('#49B7BE'), red: hex('#6E1E22'), eye: hex('#F6E27A') };
class Wall {
  constructor(w, h, seed) { this.m = img(w, h); this.s = seed; }
  dot(x, y, c, wear = 0.05) { if (hash(x, y, this.s) >= wear) set(this.m, x, y, c.map(v => v + (hash(x, y, this.s + 1) - 0.5) * 22)); }
  area(f, c, wear) { for (let y = 0; y < this.m.H; y++) for (let x = 0; x < this.m.W; x++) if (f(x, y)) this.dot(x, y, typeof c === 'function' ? c(x, y) : c, wear); }
  ell(cx, cy, rx, ry, c, wear) { this.area((x, y) => ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1, c, wear); }
  line(x0, y0, x1, y1, c, w = 1, wear) { const n = Math.ceil(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0))) || 1; for (let i = 0; i <= n; i++) for (let a = 0; a < w; a++) for (let b = 0; b < w; b++) this.dot(Math.round(x0 + (x1 - x0) * i / n) + a, Math.round(y0 + (y1 - y0) * i / n) + b, c, wear); }
  // a long-limbed moon person, feet at (x, y)
  man(x, y, c, pose = 0, h = 9) {
    this.ell(x, y - h, 1.6, 2, c, 0);
    this.line(x, y - h + 2, x, y - 3, c, 1, 0); this.line(x - 1, y - 4, x - 1, y - 3, c, 1, 0); this.line(x + 1, y - 4, x + 1, y - 3, c, 1, 0);
    this.line(x - 1, y - 2, x - 1, y, c, 1, 0); this.line(x + 1, y - 2, x + 1 + (pose === 2 ? 1 : 0), y, c, 1, 0);
    if (pose === 1) { this.line(x, y - h + 3, x - 3, y - h - 1, c, 1, 0); this.line(x, y - h + 3, x + 3, y - h - 1, c, 1, 0); }
    else if (pose === 2) { this.line(x, y - h + 3, x + 4, y - h + 1, c, 1, 0); this.line(x, y - h + 3, x - 3, y - h + 5, c, 1, 0); }
    else { this.line(x, y - h + 3, x - 2, y - h + 6, c, 1, 0); this.line(x, y - h + 3, x + 2, y - h + 6, c, 1, 0); }
  }
  hand(x, y, c) { this.ell(x, y, 2, 2, c, 0.1); for (const [a, b] of [[-3, -2], [-2, -4], [0, -5], [2, -4]]) this.line(x, y, x + a, y + b, c, 1, 0.05); }
  save(name) { for (let t = 0; t < this.m.W / 16 * this.m.H / 16; t++) { const w = this.m.W / 16, ox = t % w * 16, oy = (t / w | 0) * 16; save(fill(img(), (x, y) => { const c = get(this.m, ox + x, oy + y); return c[3] ? c : null; }), `block/mural/${name}_${t}`); } PNG.write(path.join(process.env.PREVIEW || require('os').tmpdir(), name + '.png'), this.m.W, this.m.H, this.m.px); }
}
{ // the thing below: the whole wall is its face
  const W = 112, H = 64, w = new Wall(W, H, 3), cx = 55.5;
  // the moon's ground over it, craters, the folk fleeing along the top
  const ground = x => 13 + 2 * Math.sin(x * 0.11) + 1.2 * Math.sin(x * 0.31);
  // its head: a dark mound of scratched strokes
  w.area((x, y) => { const d = ((x - cx) / 53) ** 2 + ((y - 45) / 30) ** 2; return y > ground(x) + 3 && d < 1 && (d < 0.86 || hash(x >> 1, y, 5) > 0.45); }, (x, y) => mix(INK.coal, INK.blue, 0.1 + 0.25 * hash((x + y) >> 1, y >> 3, 6)), 0.06);
  for (let x = 0; x < W; x++) { const g = Math.round(ground(x)); w.dot(x, g, INK.chalk, 0.12); w.dot(x, g + 1, INK.ochre, 0.1); if (hash(x, 1, 8) > 0.7) w.dot(x, g + 2, INK.ochre, 0); }
  // eyes: long and thin, one big pair and a smaller one
  for (const s of [-1, 1]) {
    w.area((x, y) => { const u = (x - cx) * s; return u > 9 && u < 40 && Math.abs(y - (30 - (u - 9) * 0.2)) < 2.6 * Math.sin((u - 9) / 31 * Math.PI) ** 0.7; }, INK.eye, 0.02);
    w.area((x, y) => { const u = (x - cx) * s; return u > 21 && u < 25 && Math.abs(y - (30 - (u - 9) * 0.2)) < 2.3; }, INK.red, 0);
    w.area((x, y) => { const u = (x - cx) * s; return u > 5 && u < 19 && Math.abs(y - (23.5 - (u - 5) * 0.16)) < 1.2 * Math.sin((u - 5) / 14 * Math.PI); }, INK.eye, 0.04);
  }
  // the mouth: wall to wall, red inside, black throat, two rows of long teeth
  const top = x => 37 + 7 * (1 - ((x - cx) / 49) ** 2) * -0.35 + ((x - cx) / 49) ** 2 * -3, bot = x => 39 + 22 * Math.sqrt(Math.max(0, 1 - ((x - cx) / 49) ** 2));
  w.area((x, y) => Math.abs(x - cx) < 49 && y >= top(x) && y <= bot(x), INK.red, 0.02);
  w.ell(cx, 51, 27, 8, INK.coal, 0.02); w.ell(cx, 52, 14, 4, [8, 6, 12], 0);
  for (let i = -8; i <= 8; i++) { const x = cx + i * 5.6, l = 12 - Math.abs(i) * 0.75 + (i & 1 ? 2.5 : 0); w.area((a, b) => { const t = (b - top(a) + 0.5) / l; return t >= 0 && t < 1 && Math.abs(a - x) < 2.5 * (1 - t); }, (a, b) => a < x ? INK.chalk : mix(INK.chalk, INK.ochre, 0.45), 0.02); }
  for (let i = -7; i <= 7; i++) { const x = cx + i * 5.8 + 2.4, l = 9 - Math.abs(i) * 0.6; w.area((a, b) => { const t = (bot(a) - b + 0.5) / l; return t >= 0 && t < 1 && Math.abs(a - x) < 2.2 * (1 - t) && Math.abs(a - cx) < 47; }, (a) => a < x ? INK.chalk : mix(INK.chalk, INK.ochre, 0.45), 0.02); }
  for (let x = 0; x < W; x++) if (Math.abs(x - cx) < 49) { w.dot(x, Math.round(top(x)) - 1, INK.rust, 0.05); w.dot(x, Math.round(bot(x)) + 1, INK.rust, 0.05); }
  // cracks running up from it, the folk above
  for (const x of [20, 43, 71, 94]) w.line(x, 22, x + (x < 56 ? -4 : 4), ground(x), INK.rust, 1, 0.15);
  for (const [x, p] of [[8, 2], [17, 1], [29, 2], [80, 1], [91, 2], [103, 0]]) w.man(x, Math.round(ground(x)) - 1, x % 2 ? INK.rust : INK.chalk, p, 8);
  w.ell(56, 5, 4, 4, INK.blue, 0.05); w.ell(57.5, 4, 2, 1.5, INK.teal, 0.05); // the Earth
  w.save('maw'); }
{ // how they came to live below: the Hearth, the homes, hands
  const w = new Wall(80, 48, 13);
  w.area((x, y) => { const d = ((x - 40) / 37) ** 2 + ((y - 43) / 37) ** 2; return y < 44 && d < 1 && d > 0.87; }, INK.ochre, 0.1);
  w.area((x, y) => { const d = ((x - 40) / 34) ** 2 + ((y - 43) / 34) ** 2; return y < 44 && d < 0.97 && d > 0.92; }, INK.rust, 0.25);
  w.area((x, y) => Math.abs(x - 40) < 5.5 * Math.min(1, (y - 15) / 8) * Math.min(1, (40 - y) / 5) && y > 14 && y < 40, x => x < 40 ? INK.teal : mix(INK.teal, INK.blue, 0.5), 0.02);
  for (let i = 0; i < 11; i++) { const a = Math.PI + i / 10 * Math.PI; w.line(40 + Math.cos(a) * 9, 25 + Math.sin(a) * 11, 40 + Math.cos(a) * 13, 25 + Math.sin(a) * 15, INK.chalk, 1, 0.1); }
  for (const x of [13, 21, 29, 51, 59, 67]) w.man(x, 42, x % 4 === 1 ? INK.chalk : INK.rust, x === 29 || x === 51 ? 1 : 0, 10);
  for (const [x, y] of [[17, 24], [26, 17], [54, 17], [63, 24]]) { w.area((a, b) => Math.abs(a - x) < 3.6 && b <= y + 3 && b > y - 4 + (Math.abs(a - x) > 2 ? 1 : 0), INK.ochre, 0.08); w.area((a, b) => a > x - 2 && a < x + 1 && b <= y + 3 && b > y - 1, INK.coal, 0.04); w.dot(x + 2, y, INK.chalk, 0); }
  w.area((x, y) => y === 44 || (y === 46 && x % 4 < 2), INK.ochre, 0.1);
  w.hand(6, 10, INK.rust); w.hand(73, 9, INK.chalk); w.hand(71, 20, INK.ochre); w.hand(5, 22, INK.blue);
  w.save('folk'); }
{ // what wakes it: a horn blown at the bottom of the pit; a claw, a book, a mask
  const w = new Wall(80, 48, 23);
  const half = y => 27 - (y - 5) * 0.66;
  w.area((x, y) => y > 4 && y < 33 && Math.abs(x - 40) > half(y) && Math.abs(x - 40) < half(y) + (y % 5 < 2 ? 5 : 3), (x, y) => y % 5 < 2 ? INK.ochre : INK.rust, 0.08);
  w.line(0, 5, 13, 5, INK.chalk, 1, 0.1); w.line(67, 5, 79, 5, INK.chalk, 1, 0.1);
  w.area((x, y) => y >= 33 && y < 35 && Math.abs(x - 40) < 12, INK.ochre, 0.08);
  w.man(36, 32, INK.chalk, 0, 12);
  w.area((x, y) => x >= 38 && x < 50 && Math.abs(y - (23 - (x - 38) * 0.45)) < 0.6 + (x - 38) * 0.26, INK.eye, 0.02);
  for (const r of [4, 7, 10]) w.area((x, y) => { const d = Math.hypot(x - 49, y - 18); return Math.abs(d - r) < 0.6 && x > 50 && Math.abs(y - 17) < r * 0.75 && Math.abs(x - 40) < half(y) - 1; }, INK.teal, 0.05);
  for (const s of [-1, 1]) w.area((x, y) => { const u = (x - 40) * s; return u > 3 && u < 17 && Math.abs(y - (41 - (u - 3) * 0.14)) < 1.5 * Math.sin((u - 3) / 14 * Math.PI); }, INK.eye, 0);
  w.area((x, y) => y > 43 && y < 47 && Math.abs(x - 40) < 15 && (x + y * 2) % 5 < 3, INK.chalk, 0.05);
  w.area((x, y) => { const d = Math.hypot(x - 4, y - 19); return d < 9 && d > 5.4 && x > 5 && y < 24; }, INK.coal, 0.03);           // the claw
  w.area((x, y) => x > 64 && x < 76 && y > 12 && y < 22, (x, y) => x === 70 ? INK.coal : y % 3 === 0 && x !== 65 && x !== 75 ? INK.blue : INK.chalk, 0.03); // the log
  w.ell(70, 33, 5, 6.5, INK.chalk, 0.03); w.ell(68, 32, 1.4, 2.2, INK.coal, 0); w.ell(72, 32, 1.4, 2.2, INK.coal, 0); w.line(68, 37, 72, 37, INK.coal, 1, 0); // the mask
  w.hand(8, 36, INK.rust);
  w.save('horn'); }

// ================================================================== item icons
const STEEL = { o: '#2B3554', a: '#5B6E9C', b: '#8FA6CC', c: '#C3D6EC', d: '#F2FAFF', g: GLOW[2], G: GLOW[4], w: WOOD[0], W: WOOD[3], k: '#4A4338', r: ROSE[1], R: ROSE[3], i: INDIGO[2] };
art('item/moonsteel_sword', [
  '.............ooo', '............oddo', '...........odcbo', '..........odGbo.', '.........odcbo..', '........odGbo...', '.......odcbo....', '..o...odGbo.....',
  '.oco.odcbo......', '.obcodGbo.......', '..obcabo........', '...obco.........', '..kWobco........', '.kwRkoabo.......', 'okWk..ooo.......', 'oo..............'], STEEL);
art('item/moonsteel_spear', [
  '...........ooooo', '.........ooddcbo', '........obdGcbo.', '........obGdbbo.', '.........ocbao..', '........kRoao...', '.......kWrro....', '......kWwk.R....',
  '.....kWwk.......', '....kWwk........', '...kWwk.........', '..kWwk..........', '.kWwk...........', 'kWwk............', 'kwk.............', '.k..............'], STEEL);
art('item/crescent_axe', [
  '.....ooooo......', '...oodddcco.....', '..odcccbbaooko..', '.odcbaaooobokWk.', '.odbaoo..oGkWwk.', 'odcbo...okGwwk..', 'odbao..okWwkbo..', 'odbo..okWrk.oao.',
  'ocbo..kWRk..oao.', 'ocao.kWwk..oabo.', '.oo.kWwk..oobo..', '...kWwk...ooo...', '..kWwk..........', '.kWwk...........', '.kwk............', '..k.............'], STEEL);
const BONE = { o: '#4B4036', a: '#9C8C74', b: '#C9BB9E', c: '#E9E0C8', d: '#FBF7EA', t: GLOW[2], g: GLOW[4], r: '#8B4058', k: '#2A211C' };
art('item/bone_horn', [
  E, '..........oooo..', '........ookkkko.', '.......okkkkkdo.', '......obkkkkcdo.', '.....obcckkcddo.', '....obccccdddco.', '...oabtbccdcco..',
  '..oabcgtcccbo...', '..oabccbbbao....', '.oacrrbaaoo.....', '.oabrrrooo......', '.oacbao.........', 'oacoo...........', 'ocoo............', 'oo..............'], BONE);
art('item/moonglow_cap', [E, E, '.....oooooo.....', '...ooabbcbaoo...', '..oabccddccbao..', '.oabcddcccddcbo.', '.oabccccddcccbo.', '.ooabbccccbbaoo.', '..oooaaaaaaooo..', '....okutsko.....', '.....outso......', '.....outso......', '....outtso......', '....outtso......', '.....oooo.......', E], { ...SH, o: '#123B52', k: WOOD[0] });
art('item/moon_bun', [E, E, E, '.....oooooo.....', '...oobcddcboo...', '..obcddtddccbo..', '.obcdtgdddtdcbo.', '.obcddddtgddcbo.', 'oabcdtddddddcbao', 'oabbccgddtccbbao', 'oaabbbccccbbbaao', '.oaaabbbbbbaaao.', '..ookkkkkkkkoo..', '....oooooooo....', E, E], { o: '#5A3A22', a: '#A06A3A', b: '#C98E54', c: '#E4B57C', d: '#F4D6A6', t: GLOW[1], g: GLOW[3], k: '#7C4C2A' });
art('item/moonglow_stew', [E, E, E, '......oooo......', '...ooogggtooo...', '..otggGGggttto..', '.oWgtGggwwgtgWo.', '.obWWgtgwGtWWbo.', '.obbWWWWWWWWbbo.', '.oabbbbbbbbbbao.', '..oaabbbbbbaao..', '...oaaabbaaao...', '....ooaaaaoo....', '......oooo......', E, E], { o: '#3A332B', W: WOOD[4], a: WOOD[0], b: WOOD[2], g: GLOW[2], G: GLOW[4], t: GLOW[1], w: CREAM[4] });
{ // the Moonstep icon, 18 px
  const m = img(18); for (let y = 0; y < 18; y++) for (let x = 0; x < 18; x++) { const d = Math.hypot(x - 8, y - 7), e = Math.hypot(x - 11.4, y - 5); if (d < 6.6 && e > 5.2) set(m, x, y, pick(CREAM, 0.95 - (x + y) / 30)); }
  for (const [x, y] of [[12, 6], [10, 9], [14, 9]]) { set(m, x, y, hex(GLOW[4])); } for (let i = 0; i < 4; i++) { set(m, 10 + i, 13 - i, hex(GLOW[3])); set(m, 10 - i + 0, 13 + (i ? 1 : 0), hex(i ? GLOW[1] : GLOW[3])); set(m, 10 + i, 14 + (i > 1 ? 1 : 0), hex(GLOW[2])); }
  save(m, 'mob_effect/moonstep'); }
module.exports = { hash, hex, mix, cl, img, set, get, save, pick, WOOD, GLOW, MOSS, EMBER, INDIGO, OCHRE, ROSE, CREAM };
