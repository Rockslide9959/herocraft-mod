// v0.17.7 (user): "make the mark 1 and mark 2 armour cover the players vision slightly ... like a pumpkin".
// Two full-screen helmet overlays (drawn stretched over the screen like vanilla's pumpkinblur, under the HUD):
//   textures/misc/mk1_visor.png -- grey scrap iron, a narrow rough-cut eye slit, welded seams + rivets
//   textures/misc/mk2_visor.png -- polished gold, a wider smooth eye slit with a bright bevel
// Both leave the centre (crosshair) open and cut a soft gap at the bottom centre where the hotbar / hearts sit.
// Hand-rolled PNG (no image lib), same encoder as the other gen_*.js scripts. Run from the repo root:
//   node scratchpad/gen_ironman_era1_visor_v0177.js
const fs = require('fs'), zlib = require('zlib');
const DIR = 'src/main/resources/assets/projecthero/textures/misc/';
const CRC = (() => { const t = new Uint32Array(256);
  for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; t[n] = c >>> 0; } return t; })();
const crc32 = b => { let c = 0xffffffff; for (let i = 0; i < b.length; i++) c = CRC[(c ^ b[i]) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (ty, d) => { const l = Buffer.alloc(4); l.writeUInt32BE(d.length, 0);
  const td = Buffer.concat([Buffer.from(ty, 'ascii'), d]); const c = Buffer.alloc(4); c.writeUInt32BE(crc32(td), 0); return Buffer.concat([l, td, c]); };
function encode(w, h, data) {
  const st = w * 4; const raw = Buffer.alloc((st + 1) * h);
  for (let y = 0; y < h; y++) { raw[y * (st + 1)] = 0; data.copy(raw, y * (st + 1) + 1, y * st, y * st + st); }
  const sig = Buffer.from([0x89,0x50,0x4e,0x47,0x0d,0x0a,0x1a,0x0a]);
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w,0); ihdr.writeUInt32BE(h,4); ihdr[8]=8; ihdr[9]=6;
  return Buffer.concat([sig, chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw,{level:9})), chunk('IEND', Buffer.alloc(0))]);
}
// deterministic noise
let seed = 1;
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const hash = (x, y) => { let h = (x * 374761393 + y * 668265263) | 0; h = (h ^ (h >>> 13)) * 1274126177 | 0; return ((h ^ (h >>> 16)) >>> 0) / 4294967295; };
const vnoise = (x, y) => { const xi = Math.floor(x), yi = Math.floor(y), xf = x - xi, yf = y - yi;
  const s = t => t * t * (3 - 2 * t); const a = hash(xi, yi), b = hash(xi + 1, yi), c = hash(xi, yi + 1), d = hash(xi + 1, yi + 1);
  return a + (b - a) * s(xf) + (c - a) * s(yf) + (a - b - c + d) * s(xf) * s(yf); };
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const smooth = (e0, e1, x) => { const t = clamp((x - e0) / (e1 - e0), 0, 1); return t * t * (3 - 2 * t); };

const W = 512, H = 256;

/**
 * spec: { slitA, slitB, slitC (superellipse half-width / half-height / centre v), rough (edge jaggedness), base [r,g,b],
 * shadow [r,g,b], bevel [r,g,b], lip [r,g,b], seams, rivets, alpha }
 */
function make(name, spec) {
  seed = spec.seed;
  const d = Buffer.alloc(W * H * 4);
  // rough-cut slit edge: a per-column v offset in blocky plate segments (Mk I), 0 for the smooth gold one
  const segW = 18, segs = [];
  for (let i = 0; i <= W / segW + 1; i++) segs.push((rnd() - 0.5) * 2);
  const edgeJag = x => { const s = Math.floor(x / segW) % segs.length; return spec.rough * (segs[s] * 0.8 + (vnoise(x / 6, 3.7) - 0.5) * 0.6); };
  // signed "inside the opening" field: < 0 inside the slit, > 0 on the metal (in v units)
  const slit = (x, y) => {
    const u = (x + 0.5) / W, v = (y + 0.5) / H;
    const du = Math.abs(u - 0.5) / spec.slitA;
    // eye-shaped: the slit is taller at the middle and tapers to the sides (superellipse in u)
    const half = spec.slitB * Math.pow(Math.max(0, 1 - Math.pow(du, spec.power)), 0.5);
    const top = spec.slitC - half + edgeJag(x) * 0.5, bottom = spec.slitC + half * spec.lowerScale + edgeJag(x + 777) * 0.5;
    if (du >= 1) return 1;
    return Math.max(top - v, v - bottom);
  };
  // the chin gap over the hotbar / hearts: a soft rounded notch at the bottom centre
  const chin = (x, y) => {
    const u = (x + 0.5) / W, v = (y + 0.5) / H;
    const du = Math.abs(u - 0.5) - 0.24, dv = 0.83 - v;
    const r = 0.035;
    const qx = Math.max(du + r, 0), qy = Math.max(dv + r, 0);
    return Math.sqrt(qx * qx + qy * qy) + Math.min(Math.max(du, dv), 0) - r + (spec.rough ? (vnoise(x / 5, y / 5) - 0.5) * 0.012 : 0);
  };
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const u = (x + 0.5) / W, v = (y + 0.5) / H;
    const s = slit(x, y), c = chin(x, y);
    const metal = Math.min(s, c); // distance-ish to the nearest opening (> 0 = metal)
    const i = (y * W + x) * 4;
    if (metal <= 0) { d[i + 3] = 0; continue; }
    // base plate colour with grain
    const grain = (vnoise(x / 3, y / 9) - 0.5) * spec.grain + (vnoise(x / 23, y / 17) - 0.5) * spec.grain * 1.6;
    // inside a helmet: the plate near the opening catches light, the far edges fall into shadow
    const light = 1 - smooth(0.0, 0.22, metal) * 0.55;
    const edgeShade = smooth(0.25, 0.5, Math.max(Math.abs(u - 0.5), Math.abs(v - 0.5) * 0.9)) * 0.35;
    let k = clamp(light - edgeShade + grain, 0.15, 1.25);
    let col = [spec.base[0] * k, spec.base[1] * k, spec.base[2] * k];
    // the cut edge: a bright bevel right at the opening, then a dark lip just behind it
    const px = metal * H; // ~pixels from the edge (v units * height)
    if (px < spec.bevelPx) col = spec.bevel.map((b, j) => b * (0.85 + grain) + col[j] * 0.15);
    else if (px < spec.bevelPx + spec.lipPx) col = spec.lip.slice();
    // welded seams (Mk I) / panel lines (Mk II)
    for (const sx of spec.seams) {
      const dx = Math.abs(u - sx) * W;
      if (dx < 1.2 && s > 0) col = col.map(cc => cc * 0.55);
      else if (dx < 2.6 && s > 0 && spec.weld) col = col.map(cc => cc * (0.85 + vnoise(y / 2, sx * 50) * 0.3));
    }
    for (const sy of spec.hseams) {
      const dy = Math.abs(v - sy) * H;
      if (dy < 1.0 && s > 0) col = col.map(cc => cc * 0.6);
    }
    // scratches / scorch (Mk I)
    if (spec.scorch && vnoise(x / 40 + 9, y / 30) > 0.72) col = col.map(cc => cc * 0.7);
    const a = spec.alpha * smooth(0, 1.6, px); // soft 1-2 px edge
    d[i] = clamp(Math.round(col[0]), 0, 255); d[i + 1] = clamp(Math.round(col[1]), 0, 255); d[i + 2] = clamp(Math.round(col[2]), 0, 255);
    d[i + 3] = clamp(Math.round(a), 0, 255);
  }
  // rivets along the slit (Mk I): a light dot with a dark shadow underneath
  for (const [ru, rv] of spec.rivets) {
    const cx = ru * W, cy = rv * H;
    for (let y = Math.floor(cy - 4); y <= cy + 4; y++) for (let x = Math.floor(cx - 4); x <= cx + 4; x++) {
      if (x < 0 || y < 0 || x >= W || y >= H) continue;
      const i = (y * W + x) * 4; if (d[i + 3] === 0) continue;
      const r = Math.hypot(x - cx, y - cy), rs = Math.hypot(x - cx - 1, y - cy - 1.5);
      if (r < 2.6) { const k = 1.15 - r * 0.12; d[i] = clamp(spec.base[0] * k * 1.25, 0, 255); d[i + 1] = clamp(spec.base[1] * k * 1.25, 0, 255); d[i + 2] = clamp(spec.base[2] * k * 1.25, 0, 255); }
      else if (rs < 3.2) { d[i] *= 0.55; d[i + 1] *= 0.55; d[i + 2] *= 0.55; }
    }
  }
  fs.writeFileSync(DIR + name, encode(W, H, d));
  console.log('wrote', DIR + name);
}

// Mk I: grey scrap iron, a narrow rough-cut slit, welded seams and rivets
const mk1Rivets = [];
for (let k = 0; k < 9; k++) { const u = 0.12 + k * 0.095; mk1Rivets.push([u, 0.17 + (k % 2) * 0.01]); mk1Rivets.push([u + 0.03, 0.765 + (k % 2) * 0.01]); }
for (const v of [0.12, 0.3, 0.5, 0.7]) { mk1Rivets.push([0.035, v]); mk1Rivets.push([0.965, v]); }
make('mk1_visor.png', {
  seed: 11, slitA: 0.47, slitB: 0.22, slitC: 0.47, power: 6, lowerScale: 1.0, rough: 0.035,
  base: [92, 92, 96], bevel: [150, 148, 146], lip: [22, 22, 24], bevelPx: 1.5, lipPx: 3,
  grain: 0.22, seams: [0.25, 0.5, 0.75], hseams: [0.09], weld: true, scorch: true, rivets: mk1Rivets, alpha: 246,
});
// Mk II: polished gold, a wider smooth eye-shaped slit with a bright bevel and clean panel lines
make('mk2_visor.png', {
  seed: 23, slitA: 0.47, slitB: 0.29, slitC: 0.47, power: 4, lowerScale: 0.95, rough: 0,
  base: [196, 150, 52], bevel: [255, 226, 140], lip: [58, 38, 10], bevelPx: 2, lipPx: 2.5,
  grain: 0.08, seams: [0.5], hseams: [0.07], weld: false, scorch: false, rivets: [], alpha: 240,
});
