// v0.17.7 Hulkbuster moveset: an offline box renderer for hulkbuster_body clips (front / side / top views per frame).
// Forward kinematics exactly as GeckoLib 4.9 applies it (BakedModelFactory + BakedAnimationsAdapter + RenderUtil):
//   bone pivot x is negated (the file's right side, -x, becomes +x = the model's right in Java space),
//   rotation keys: X and Y negated, Z as is; applied Rz * Ry * Rx about the pivot; position keys: x negated.
//   The model faces -z. Bones a clip doesn't key stay at rest.
// Usage: node hb_anim_render.js <out.png> <clip>:<t1,t2,...> [<clip>:<ticks> ...]   (ticks are 1/20 s from clip start)
//   one row group per clip arg, one column per tick; each cell = FRONT | SIDE (from the model's right) | TOP (front down).
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '../..');
const GEO = path.join(ROOT, 'src/main/resources/assets/projecthero/geo/ironman/hulkbuster_body.geo.json');
const ANIM = path.join(ROOT, 'src/main/resources/assets/projecthero/animations/ironman/hulkbuster_body.animation.json');

// ------------------------------------------------------------------ math
const D = Math.PI / 180;
const mul = (a, b) => { const r = new Array(16).fill(0); for (let i = 0; i < 4; i++) for (let j = 0; j < 4; j++) for (let k = 0; k < 4; k++) r[i * 4 + j] += a[i * 4 + k] * b[k * 4 + j]; return r; };
const ident = () => [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1];
const trans = (x, y, z) => [1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z, 0, 0, 0, 1];
const rx = a => { const c = Math.cos(a), s = Math.sin(a); return [1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0, 0, 0, 0, 1]; };
const ry = a => { const c = Math.cos(a), s = Math.sin(a); return [c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0, 0, 0, 0, 1]; };
const rz = a => { const c = Math.cos(a), s = Math.sin(a); return [c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]; };
const apply = (m, p) => [m[0] * p[0] + m[1] * p[1] + m[2] * p[2] + m[3], m[4] * p[0] + m[5] * p[1] + m[6] * p[2] + m[7], m[8] * p[0] + m[9] * p[1] + m[10] * p[2] + m[11]];

// ------------------------------------------------------------------ geckolib easing
const sine = t => 1 - Math.cos(t * Math.PI / 2);
const powf = n => t => Math.pow(t, n);
const back = t => t * t * (2.70158 * t - 1.70158);
const eIn = f => f, eOut = f => t => 1 - f(1 - t), eInOut = f => t => t < 0.5 ? f(t * 2) / 2 : 1 - f((1 - t) * 2) / 2;
const EASE = {
  linear: t => t, none: t => t,
  easeinsine: eIn(sine), easeoutsine: eOut(sine), easeinoutsine: eInOut(sine),
  easeinquad: eIn(powf(2)), easeoutquad: eOut(powf(2)), easeinoutquad: eInOut(powf(2)),
  easeincubic: eIn(powf(3)), easeoutcubic: eOut(powf(3)), easeinoutcubic: eInOut(powf(3)),
  easeinquart: eIn(powf(4)), easeoutquart: eOut(powf(4)), easeinoutquart: eInOut(powf(4)),
  easeinback: eIn(back), easeoutback: eOut(back), easeinoutback: eInOut(back),
  step: t => (t >= 1 ? 1 : 0),
};

function sampleChannel(ch, tSec) {
  if (!ch) return null;
  if (Array.isArray(ch)) return ch;
  const keys = Object.keys(ch).map(k => [parseFloat(k), ch[k]]).sort((a, b) => a[0] - b[0]);
  const vec = v => (Array.isArray(v) ? v : v.vector);
  if (tSec <= keys[0][0]) return vec(keys[0][1]);
  for (let i = 1; i < keys.length; i++) {
    if (tSec <= keys[i][0]) {
      const [t0, k0] = keys[i - 1], [t1, k1] = keys[i];
      const e = (!Array.isArray(k1) && k1.easing) ? String(k1.easing).toLowerCase() : 'linear';
      const f = EASE[e] || EASE.linear;
      const u = f((tSec - t0) / (t1 - t0));
      const a = vec(k0), b = vec(k1);
      return [0, 1, 2].map(j => a[j] + (b[j] - a[j]) * u);
    }
  }
  return vec(keys[keys.length - 1][1]);
}

// ------------------------------------------------------------------ model
function loadGeo() {
  const g = JSON.parse(fs.readFileSync(GEO, 'utf8'))['minecraft:geometry'][0];
  const bones = {};
  for (const b of g.bones) {
    bones[b.name] = {
      name: b.name, parent: b.parent || null,
      pivot: [-b.pivot[0], b.pivot[1], b.pivot[2]],
      // only the first (base) cube of each bone; java-space box min/max
      cubes: (b.cubes || []).slice(0, 1).map(c => ({ min: [-(c.origin[0] + c.size[0]), c.origin[1], c.origin[2]], max: [-c.origin[0], c.origin[1] + c.size[1], c.origin[2] + c.size[2]] })),
    };
  }
  return bones;
}

// pose: { bone: { rot:[x,y,z] keyframe deg, pos:[x,y,z] keyframe px } } -> world matrices (java space, px)
function solve(bones, pose) {
  const W = {};
  const get = name => {
    if (W[name]) return W[name];
    const b = bones[name];
    const parent = b.parent ? get(b.parent) : ident();
    const p = pose[name] || {};
    const r = p.rot || [0, 0, 0], q = p.pos || [0, 0, 0];
    let m = mul(parent, trans(-q[0], q[1], q[2]));
    m = mul(m, trans(...b.pivot));
    m = mul(m, rz(r[2] * D));
    m = mul(m, ry(-r[1] * D));
    m = mul(m, rx(-r[0] * D));
    m = mul(m, trans(-b.pivot[0], -b.pivot[1], -b.pivot[2]));
    W[name] = m;
    return m;
  };
  for (const n of Object.keys(bones)) get(n);
  return W;
}

function poseAt(clip, tick) {
  const out = {};
  const t = tick / 20;
  for (const [bn, ch] of Object.entries(clip.bones || {})) {
    out[bn] = { rot: sampleChannel(ch.rotation, t) || [0, 0, 0], pos: sampleChannel(ch.position, t) || [0, 0, 0] };
  }
  return out;
}

// ------------------------------------------------------------------ raster
class Img {
  constructor(w, h, bg) { this.w = w; this.h = h; this.d = Buffer.alloc(w * h * 3); for (let i = 0; i < w * h; i++) { this.d[i * 3] = bg[0]; this.d[i * 3 + 1] = bg[1]; this.d[i * 3 + 2] = bg[2]; } }
  px(x, y, c) { x |= 0; y |= 0; if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 3; this.d[i] = c[0]; this.d[i + 1] = c[1]; this.d[i + 2] = c[2]; }
  line(x0, y0, x1, y1, c) { const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0), 1); for (let i = 0; i <= n; i++) this.px(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, c); }
  rect(x, y, w, h, c) { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) this.px(x + i, y + j, c); }
  poly(pts, c) { // convex/simple polygon scanline fill
    let y0 = Infinity, y1 = -Infinity; for (const p of pts) { y0 = Math.min(y0, p[1]); y1 = Math.max(y1, p[1]); }
    for (let y = Math.ceil(y0); y <= Math.floor(y1); y++) {
      const xs = [];
      for (let i = 0; i < pts.length; i++) { const a = pts[i], b = pts[(i + 1) % pts.length]; if ((a[1] <= y && b[1] > y) || (b[1] <= y && a[1] > y)) xs.push(a[0] + (y - a[1]) * (b[0] - a[0]) / (b[1] - a[1])); }
      xs.sort((a, b) => a - b);
      for (let k = 0; k + 1 < xs.length; k += 2) for (let x = Math.ceil(xs[k]); x <= Math.floor(xs[k + 1]); x++) this.px(x, y, c);
    }
    for (let i = 0; i < pts.length; i++) { const a = pts[i], b = pts[(i + 1) % pts.length]; this.line(a[0], a[1], b[0], b[1], c.map(v => v * 0.45)); }
  }
  png() {
    const raw = Buffer.alloc((this.w * 3 + 1) * this.h);
    for (let y = 0; y < this.h; y++) { raw[y * (this.w * 3 + 1)] = 0; this.d.copy(raw, y * (this.w * 3 + 1) + 1, y * this.w * 3, (y + 1) * this.w * 3); }
    const crcT = []; for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; crcT[n] = c >>> 0; }
    const crc = b => { let c = 0xffffffff; for (const x of b) c = crcT[(c ^ x) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
    const chunk = (t, data) => { const len = Buffer.alloc(4); len.writeUInt32BE(data.length); const td = Buffer.concat([Buffer.from(t), data]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(td)); return Buffer.concat([len, td, c]); };
    const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(this.w, 0); ihdr.writeUInt32BE(this.h, 4); ihdr[8] = 8; ihdr[9] = 2;
    return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
  }
}
// 3x5 font
const FONT = {
  A: '010101111101101', B: '110101110101110', C: '011100100100011', D: '110101101101110', E: '111100110100111', F: '111100110100100', G: '011100101101011',
  H: '101101111101101', I: '111010010010111', J: '001001001101010', K: '101101110101101', L: '100100100100111', M: '101111111101101', N: '110101101101101',
  O: '010101101101010', P: '110101110100100', Q: '010101101110011', R: '110101110101101', S: '011100010001110', T: '111010010010010', U: '101101101101111',
  V: '101101101101010', W: '101101111111101', X: '101101010101101', Y: '101101010010010', Z: '111001010100111',
  0: '111101101101111', 1: '010110010010111', 2: '110001010100111', 3: '110001010001110', 4: '101101111001001', 5: '111100110001110', 6: '011100111101111',
  7: '111001010010010', 8: '111101111101111', 9: '111101111001110', '_': '000000000000111', '-': '000000111000000', '.': '000000000000010', ':': '000010000010000', ' ': '000000000000000', '/': '001001010100100',
};
function text(img, x, y, s, c, sc = 2) {
  for (const ch of String(s).toUpperCase()) { const g = FONT[ch] || FONT[' ']; for (let i = 0; i < 15; i++) if (g[i] === '1') img.rect(x + (i % 3) * sc, y + Math.floor(i / 3) * sc, sc, sc, c); x += 4 * sc; }
}

const COL = { r: [222, 92, 80], l: [80, 130, 222], c: [170, 170, 165], head: [235, 205, 120] };
const side = n => (n.endsWith('_r') ? 'r' : n.endsWith('_l') ? 'l' : n === 'head' || n === 'neck' ? 'head' : 'c');

// draw one view of a solved pose. view: 'front' | 'side' | 'top'
function drawView(img, bones, W, view, ox, oy, sc) {
  const proj = p => {
    if (view === 'front') return [ox - p[0] * sc, oy - p[1] * sc, p[2]];          // viewer at -z: model right (+x) on screen left; depth z (small = near)
    if (view === 'side') return [ox - p[2] * sc, oy - p[1] * sc, -p[0]];          // viewer at +x (model's right): front (-z) on screen right
    return [ox - p[0] * sc, oy - p[2] * sc, -p[1]];                               // top: front (-z) at the bottom of the cell? (screen y = -z -> front down)
  };
  // ground / reference
  if (view !== 'top') img.line(ox - 30 * sc, oy, ox + 30 * sc, oy, [90, 90, 90]);
  else { img.line(ox - 26 * sc, oy, ox + 26 * sc, oy, [70, 70, 70]); img.line(ox, oy - 26 * sc, ox, oy + 26 * sc, [70, 70, 70]); }
  const faces = [];
  for (const b of Object.values(bones)) {
    for (const c of b.cubes) {
      const P = [];
      for (let i = 0; i < 8; i++) P.push(apply(W[b.name], [i & 1 ? c.max[0] : c.min[0], i & 2 ? c.max[1] : c.min[1], i & 4 ? c.max[2] : c.min[2]]));
      const S = P.map(proj);
      const quads = [[0, 1, 3, 2], [4, 5, 7, 6], [0, 1, 5, 4], [2, 3, 7, 6], [0, 2, 6, 4], [1, 3, 7, 5]];
      const fq = [[0, 1, 3, 2], [4, 5, 7, 6]]; // z-min face = the front face (-z): mark it
      quads.forEach((q, qi) => {
        const pts = q.map(i => S[i]);
        const depth = pts.reduce((a, p) => a + p[2], 0) / 4;
        let col = COL[side(b.name)];
        const shade = [0.95, 0.75, 0.6, 1.0, 0.82, 0.7][qi];
        col = col.map(v => Math.min(255, v * shade));
        if (qi === 0) col = col.map(v => Math.min(255, v * 1.15 + 18)); // the front face: brighter
        if (b.name.startsWith('hand') && qi === 2) col = [255, 255, 255];  // the palm (-y local) face: white
        faces.push({ pts, depth, col });
      });
    }
  }
  faces.sort((a, b) => b.depth - a.depth);
  for (const f of faces) f.pts.length && img.poly(f.pts.map(p => [p[0], p[1]]), f.col);
}

function sheet(out, specs, opts = {}) {
  const bones = loadGeo();
  const anim = opts.animations || JSON.parse(fs.readFileSync(opts.anim || ANIM, 'utf8')).animations;
  const sc = opts.scale || 2.2;
  const viewW = Math.round(62 * sc), viewH = Math.round(66 * sc), topH = Math.round(56 * sc);
  const cellW = viewW * 3 + 10, cellH = viewH + 24;
  const cols = Math.max(...specs.map(s => s.ticks.length));
  const img = new Img(cols * cellW + 10, specs.length * (cellH + 22) + 10, [28, 30, 34]);
  specs.forEach((s, row) => {
    const clip = s.clip ? anim['animation.hulkbuster_body.' + s.clip] : null;
    const y0 = 8 + row * (cellH + 22);
    text(img, 8, y0, (s.label || s.clip) + (clip ? '  LEN ' + Math.round(clip.animation_length * 20) + (clip.loop === true ? ' LOOP' : clip.loop ? ' HOLD' : '') : ''), [240, 240, 240], 2);
    s.ticks.forEach((tk, col) => {
      const pose = s.pose ? s.pose(tk) : poseAt(clip, tk);
      const W = solve(bones, pose);
      const x0 = 6 + col * cellW, yy = y0 + 16;
      img.rect(x0, yy, cellW - 6, cellH, [40, 43, 48]);
      text(img, x0 + 4, yy + 4, 'T' + tk + (s.marks && s.marks[tk] ? ' ' + s.marks[tk] : ''), [255, 220, 120], 2);
      drawView(img, bones, W, 'front', x0 + viewW / 2, yy + viewH + 6, sc);
      drawView(img, bones, W, 'side', x0 + viewW * 1.5, yy + viewH + 6, sc);
      drawView(img, bones, W, 'top', x0 + viewW * 2.5, yy + 18 + topH / 2 + 4, sc * 0.9);
    });
  });
  fs.mkdirSync(path.dirname(out), { recursive: true });
  fs.writeFileSync(out, img.png());
}

module.exports = { loadGeo, solve, poseAt, sampleChannel, sheet };

if (require.main === module) {
  const [out, ...args] = process.argv.slice(2);
  const specs = args.map(a => { const [clip, t] = a.split(':'); return { clip, ticks: t.split(',').map(Number) }; });
  sheet(out, specs);
  console.log('wrote', out);
}
