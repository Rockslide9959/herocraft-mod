// v0.18.4 Nexus minions: paints the Ultron Grunt and Ultron Enforcer player skins (64x64, classic arms) from scratch,
// plus their _eyes glow textures (the red texels alone) and an upscaled front/back preview sheet.
// Procedural PNGs with Node zlib (no Python). Run from the repo (or worktree) root:
//   node scratchpad/gen_nexus_minion_skins.js [root] [previewDir]
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = process.argv[2] || process.cwd();
const previewDir = process.argv[3] || null;
const T = path.join(root, 'src/main/resources/assets/projecthero/textures/entity/ultron');

// ---------------------------------------------------------------- PNG out
const CRC = new Uint32Array(256).map((_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
const crc32 = b => { let c = 0xffffffff; for (let i = 0; i < b.length; i++) c = CRC[(c ^ b[i]) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (ty, d) => { const l = Buffer.alloc(4); l.writeUInt32BE(d.length, 0); const td = Buffer.concat([Buffer.from(ty, 'ascii'), d]); const cc = Buffer.alloc(4); cc.writeUInt32BE(crc32(td), 0); return Buffer.concat([l, td, cc]); };
function encodePng(w, h, px) {
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) { raw[y * (w * 4 + 1)] = 0; px.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4); }
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  return Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}

class Canvas {
  constructor(w, h) { this.w = w; this.h = h; this.px = Buffer.alloc(w * h * 4); }
  set(x, y, c) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4; this.px[i] = clamp(c[0]); this.px[i + 1] = clamp(c[1]); this.px[i + 2] = clamp(c[2]); this.px[i + 3] = c.length > 3 ? clamp(c[3]) : 255; }
  get(x, y) { const i = (y * this.w + x) * 4; return [this.px[i], this.px[i + 1], this.px[i + 2], this.px[i + 3]]; }
  png() { return encodePng(this.w, this.h, this.px); }
}
const clamp = v => Math.max(0, Math.min(255, Math.round(v)));
const hash = (x, y, s) => { let h = (x * 374761393 + y * 668265263 + s * 2147483647) | 0; h = (h ^ (h >>> 13)) * 1274126177; return ((h ^ (h >>> 16)) >>> 0) / 4294967295; };
const mul = (c, k) => [c[0] * k, c[1] * k, c[2] * k];
const mix = (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t];

// Box UV layout of the player model: faces of a box at (u, v) with size w x h x d.
function faces(u, v, w, h, d) {
  return {
    top: [u + d, v, w, d], bottom: [u + d + w, v, w, d],
    right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + d + w + d, v + d, w, h],
  };
}
const PARTS = {
  head: { base: [0, 0], hat: [32, 0], size: [8, 8, 8] },
  body: { base: [16, 16], hat: [16, 32], size: [8, 12, 4] },
  rarm: { base: [40, 16], hat: [40, 32], size: [4, 12, 4] },
  larm: { base: [32, 48], hat: [48, 48], size: [4, 12, 4] },
  rleg: { base: [0, 16], hat: [0, 32], size: [4, 12, 4] },
  lleg: { base: [16, 48], hat: [0, 48], size: [4, 12, 4] },
};
const SHADE = { top: 1.12, bottom: 0.62, front: 1.0, back: 0.86, right: 0.8, left: 0.8 };

// Paints every face of every part through paint(part, face, x, y, W, H, seed) -> [r,g,b,a] | null.
function paintSkin(paint, overlay) {
  const c = new Canvas(64, 64);
  const eyes = new Canvas(64, 64);
  for (const [name, p] of Object.entries(PARTS)) {
    for (const layer of ['base', 'hat']) {
      const [u, v] = p[layer];
      const fs_ = faces(u, v, ...p.size);
      for (const [face, [fx, fy, W, H]] of Object.entries(fs_)) {
        for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
          const res = (layer === 'base' ? paint : overlay)(name, face, x, y, W, H);
          if (!res) continue;
          c.set(fx + x, fy + y, res.col);
          if (res.glow) eyes.set(fx + x, fy + y, res.col);
        }
      }
    }
  }
  return { c, eyes };
}

// ---------------------------------------------------------------- shared metal shading
function metal(pal, part, face, x, y, W, H, seed) {
  let col = pal.base;
  // gentle top-to-bottom gradient and a soft highlight down the left third of every face
  const gy = 1.08 - 0.2 * (y / Math.max(1, H - 1));
  const gx = x < W / 3 ? 1.05 : x > (2 * W) / 3 ? 0.95 : 1.0;
  col = mul(col, gy * gx * SHADE[face]);
  // brushed noise
  const n = (hash(x, y, seed) - 0.5) * pal.noise;
  col = [col[0] + n, col[1] + n, col[2] + n * 1.1];
  // bevel: lit top edge, dark bottom edge of every face
  if (face !== 'top' && face !== 'bottom') {
    if (y === 0) col = mul(col, 1.18);
    if (y === H - 1) col = mul(col, 0.7);
  }
  // wear: scuffs (darker, slightly warm) and bright scratches on the cheap models
  if (pal.wear) {
    const w = hash(x + 17, y + 3, seed + 101);
    if (w < pal.wear) col = [col[0] * 0.72 + 8, col[1] * 0.7 + 4, col[2] * 0.68];
    else if (w > 1 - pal.wear * 0.5) col = mul(col, 1.18);
  }
  return col;
}

// ---------------------------------------------------------------- the Grunt
const GRUNT = { base: [118, 122, 130], dark: [52, 55, 62], seam: [70, 73, 80], light: [168, 172, 180], noise: 16, wear: 0.07 };
const RED = [235, 32, 24], RED_HOT = [255, 140, 90], RED_DIM = [150, 18, 16];

function grunt(part, face, x, y, W, H) {
  const P = GRUNT;
  let col = metal(P, part, face, x, y, W, H, 11);
  let glow = false;
  const seam = () => { col = mul(P.seam, SHADE[face]); };
  if (part === 'head') {
    if (face === 'front') {
      // faceplate: brow ridge, one red visor slit, a vented jaw
      if (y === 2) col = mul(P.light, 0.95);
      if (y === 3 || y === 4) { col = P.dark; if (y === 3 && x >= 1 && x <= 6) { col = x === 3 || x === 4 ? RED_HOT : RED; glow = true; } }
      if (y === 4 && x >= 2 && x <= 5) { col = RED_DIM; glow = true; }
      if (y === 6 && x >= 2 && x <= 5) col = x % 2 ? P.dark : P.seam;
      if (y === 7) col = mul(P.base, 0.65);
      if ((x === 0 || x === 7) && y >= 5) col = mul(col, 0.8);
    } else if (face === 'right' || face === 'left') {
      if (y === 3) { col = P.dark; if ((face === 'right' && x === 7) || (face === 'left' && x === 0)) { col = RED_DIM; glow = true; } }
      if (y >= 4 && y <= 5 && x >= 3 && x <= 4) col = P.dark; // ear bolt
      if (y === 4 && x === 3) col = P.light;
    } else if (face === 'top') {
      if (x === 3 || x === 4) col = mul(P.light, 1.0); // crest ridge
      if ((x + y) % 7 === 0) col = mul(col, 0.85);
    } else if (face === 'back') {
      if (y === 5 && x >= 2 && x <= 5) col = P.dark;
      if (x === 3 || x === 4) col = mul(col, 0.9);
    }
  } else if (part === 'body') {
    if (face === 'front') {
      if (x === 3 || x === 4) { if (y > 4) seam(); }
      if (y === 4) seam();
      if (y >= 1 && y <= 3 && (x === 0 || x === 7)) col = mul(col, 1.08);
      if (y === 2 && (x === 3 || x === 4)) { col = RED; glow = true; }
      if (y === 1 && (x === 3 || x === 4)) col = P.dark;
      if (y === 3 && (x === 3 || x === 4)) col = P.dark;
      if (y === 7 || y === 9) seam();
      if (y >= 10) col = mul(P.dark, 1.15); // belt
      if (y === 10 && (x === 3 || x === 4)) col = P.light;
      if ((y === 1 || y === 3) && (x === 1 || x === 6)) col = P.light; // rivets
      if (y === 8 && (x === 1 || x === 6)) col = P.light;
    } else if (face === 'back') {
      if ((x === 3 || x === 4)) col = y % 2 ? P.seam : mul(P.light, 0.9); // spine
      if (y >= 10) col = mul(P.dark, 1.1);
    } else if (face === 'right' || face === 'left') {
      if (y >= 10) col = mul(P.dark, 1.05);
      if (y === 5) seam();
    }
  } else if (part === 'rarm' || part === 'larm') {
    if (y <= 3 && face !== 'bottom' && face !== 'top') col = mul(col, 1.08); // shoulder cap
    if (y === 4) seam();
    if (y === 6 || y === 7) col = mul(P.dark, 1.2 * SHADE[face]); // elbow joint
    if (y >= 10 && face !== 'top') col = mul(P.dark, 1.3 * SHADE[face]); // hand
    if (y === 9 && face === 'front') col = mul(P.light, 0.9);
  } else if (part === 'rleg' || part === 'lleg') {
    if (y === 0 && face !== 'top') col = mul(P.dark, 1.2);
    if (y === 5 || y === 6) { col = mul(P.dark, 1.25 * SHADE[face]); if (face === 'front' && y === 5 && (x === 1 || x === 2)) col = P.light; } // knee
    if (y >= 10 && face !== 'top') col = mul(P.dark, 1.15 * SHADE[face]); // boot
    if (y === 10 && face === 'front') col = mul(P.light, 0.85);
  }
  return { col, glow };
}
const gruntOverlay = (part, face, x, y) => {
  // a little extra bulk: a dented chest plate edge and worn shoulder pads (the basic model)
  if ((part === 'rarm' || part === 'larm') && y <= 1 && face !== 'bottom') {
    const k = face === 'top' ? 1.0 : 0.92 - 0.06 * y;
    return { col: mul([128, 132, 140], k * SHADE[face] * (0.95 + hash(x, y, 7) * 0.1)), glow: false };
  }
  return null;
};

// ---------------------------------------------------------------- the Enforcer
const ENF = { base: [176, 182, 194], dark: [40, 44, 54], seam: [92, 98, 112], light: [226, 230, 238], noise: 12 };

function enforcer(part, face, x, y, W, H) {
  const P = ENF;
  let col = metal(P, part, face, x, y, W, H, 23);
  let glow = false;
  const seam = () => { col = mul(P.seam, SHADE[face]); };
  if (part === 'head') {
    if (face === 'front') {
      // Ultron's face: a heavy brow, two pointed red eyes in dark sockets, a glowing mouth slot, cheek plates
      if (y === 1) col = mul(P.light, 1.0);
      if (y === 2) col = (x >= 1 && x <= 6) ? mul(P.base, 0.75) : col;
      if (y === 3) {
        if (x === 0 || x === 7) col = mul(P.base, 0.8);
        else if (x === 3 || x === 4) col = mul(P.base, 0.9); // nose bridge
        else { col = P.dark; if (x === 1 || x === 6) { col = RED; glow = true; } if (x === 2 || x === 5) { col = RED_HOT; glow = true; } }
      }
      if (y === 4 && (x === 2 || x === 5)) { col = RED_DIM; glow = true; }
      if (y === 4 && (x === 1 || x === 6)) col = P.dark;
      if (y === 5 && (x === 0 || x === 7)) col = mul(P.light, 0.9);
      if (y === 6) { if (x >= 2 && x <= 5) { col = x === 3 || x === 4 ? RED_HOT : RED; glow = true; } else if (x === 1 || x === 6) col = P.dark; }
      if (y === 7) col = x >= 2 && x <= 5 ? mul(P.base, 0.72) : mul(P.base, 0.6);
    } else if (face === 'right' || face === 'left') {
      if (x >= 2 && x <= 5 && y >= 3 && y <= 5) col = mul(P.seam, 0.9); // ear housing
      if (y === 4 && (x === 3 || x === 4)) { col = RED_DIM; glow = true; }
      if (y === 7) col = mul(P.base, 0.6);
    } else if (face === 'top') {
      if (x === 3 || x === 4) col = P.light;
      if (x === 2 || x === 5) col = mul(P.base, 0.85);
    } else if (face === 'back') {
      if (y >= 2 && y <= 6 && (x === 3 || x === 4)) col = y % 2 ? P.seam : P.light;
      if (y === 7) col = mul(P.base, 0.6);
    }
  } else if (part === 'body') {
    if (face === 'front') {
      // pectoral plates with lit bevels, the red core, ab segments with red seams
      if (y <= 4) {
        if (x === 0 || x === 7) col = mul(P.light, 0.92);
        if (y === 0) col = mul(P.light, 1.0);
        if (y === 4) seam();
      }
      if (y >= 1 && y <= 3 && x >= 2 && x <= 5) {
        col = P.dark;
        if ((y === 2 && (x === 3 || x === 4))) { col = RED_HOT; glow = true; }
        else if ((y === 1 || y === 3) && (x === 3 || x === 4) || y === 2 && (x === 2 || x === 5)) { col = RED; glow = true; }
      }
      if (y >= 5 && y <= 9) {
        if (x === 3 || x === 4) { col = (y === 6 || y === 8) ? RED_DIM : P.seam; glow = y === 6 || y === 8; }
        else if (y === 7 || y === 9) seam();
      }
      if (y >= 10) { col = mul(P.dark, 1.4); if (y === 10 && x >= 3 && x <= 4) { col = RED; glow = true; } }
    } else if (face === 'back') {
      if (y <= 5 && x >= 2 && x <= 5) col = (x + y) % 2 ? mul(P.seam, 1.0) : mul(P.base, 0.95); // power pack vents
      if (y === 2 && (x === 3 || x === 4)) { col = RED_DIM; glow = true; }
      if (x === 3 || x === 4) { if (y > 5 && y < 10) col = y % 2 ? P.seam : P.light; }
      if (y >= 10) col = mul(P.dark, 1.35);
    } else if (face === 'right' || face === 'left') {
      if (y === 4 || y === 8) seam();
      if (y >= 10) col = mul(P.dark, 1.3);
    }
  } else if (part === 'rarm' || part === 'larm') {
    if (y === 4) seam();
    if (y === 6) col = mul(P.dark, 1.3 * SHADE[face]);
    if (y === 7 && face === 'front') { col = RED_DIM; glow = true; }
    if (y >= 8 && y <= 9 && face !== 'top') col = mul(P.light, 0.95 * SHADE[face]); // forearm armour
    if (y >= 10 && face !== 'top') col = mul(P.dark, 1.5 * SHADE[face]); // fists
    if (face === 'bottom') col = mul(P.dark, 1.2);
  } else if (part === 'rleg' || part === 'lleg') {
    if (y === 0 && face !== 'top') col = mul(P.dark, 1.3);
    if (y === 4 || y === 5) { col = mul(P.dark, 1.4 * SHADE[face]); }
    if (face === 'front' && y >= 6 && y <= 9 && (x === 1 || x === 2)) col = mul(P.light, 0.98); // shin ridge
    if (face === 'front' && y === 7 && (x === 1 || x === 2)) { col = RED_DIM; glow = true; }
    if (y >= 10 && face !== 'top') col = mul(P.dark, 1.35 * SHADE[face]);
    if (y === 10 && face === 'front') col = mul(P.seam, 1.1);
  }
  return { col, glow };
}
function enforcerOverlay(part, face, x, y, W, H) {
  const P = ENF;
  // pauldrons: thick plates over the shoulders, a red stripe along their edge
  if ((part === 'rarm' || part === 'larm') && face !== 'bottom') {
    if (face === 'top') return { col: mul(P.light, 1.02 - 0.03 * ((x + y) % 2)), glow: false };
    if (y <= 2) {
      if (y === 2) return { col: RED, glow: true };
      let col = mul(mix(P.base, P.light, 0.4), SHADE[face] * (y === 0 ? 1.1 : 0.95));
      col = mul(col, 0.96 + hash(x, y, 31) * 0.08);
      return { col, glow: false };
    }
  }
  // knee guards
  if ((part === 'rleg' || part === 'lleg') && face === 'front' && (y === 4 || y === 5)) {
    return { col: y === 4 ? mul(P.light, 1.0) : mul(P.base, 0.8), glow: false };
  }
  // a chest plate edge (gives the torso bulk at the collar)
  if (part === 'body' && face === 'front' && y === 0 && (x <= 1 || x >= 6)) return { col: mul(P.light, 1.05), glow: false };
  // head crest
  if (part === 'head' && face === 'top' && (x === 3 || x === 4) && y <= 5) return { col: mul(P.light, 1.05), glow: false };
  if (part === 'head' && face === 'front' && y === 0 && (x === 3 || x === 4)) return { col: mul(P.light, 1.05), glow: false };
  return null;
}

// ---------------------------------------------------------------- preview: front and back, assembled, upscaled
function preview(skin, scale) {
  const W = 16 * 2 + 6, H = 32;
  const out = new Canvas(W * scale, H * scale);
  for (let i = 0; i < out.px.length; i += 4) { out.px[i] = 40; out.px[i + 1] = 44; out.px[i + 2] = 52; out.px[i + 3] = 255; }
  const blit = (sx, sy, w, h, dx, dy, flip, over) => {
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
      const c = skin.get(sx + (flip ? w - 1 - x : x), sy + y);
      if (c[3] === 0) continue;
      for (let yy = 0; yy < scale; yy++) for (let xx = 0; xx < scale; xx++) out.set((dx + x) * scale + xx, (dy + y) * scale + yy, c);
    }
  };
  // front view at x 0
  const front = (ox, layer) => {
    const o = layer === 'hat';
    blit(o ? 40 : 8, 8, 8, 8, ox + 4, 0);
    blit(o ? 20 : 20, o ? 36 : 20, 8, 12, ox + 4, 8);
    blit(o ? 44 : 44, o ? 36 : 20, 4, 12, ox + 0, 8);
    blit(o ? 52 : 36, o ? 52 : 52, 4, 12, ox + 12, 8);
    blit(o ? 4 : 4, o ? 36 : 20, 4, 12, ox + 4, 20);
    blit(o ? 4 : 20, o ? 52 : 52, 4, 12, ox + 8, 20);
  };
  const back = (ox, layer) => {
    const o = layer === 'hat';
    blit(o ? 56 : 24, 8, 8, 8, ox + 4, 0);
    blit(o ? 32 : 32, o ? 36 : 20, 8, 12, ox + 4, 8);
    blit(o ? 60 : 44, o ? 52 : 52, 4, 12, ox + 0, 8);
    blit(o ? 52 : 52, o ? 36 : 20, 4, 12, ox + 12, 8);
    blit(o ? 12 : 28, o ? 52 : 52, 4, 12, ox + 4, 20);
    blit(o ? 12 : 12, o ? 36 : 20, 4, 12, ox + 8, 20);
  };
  front(0, 'base'); front(0, 'hat');
  back(22, 'base'); back(22, 'hat');
  return out;
}

const write = (f, buf) => { fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, buf); console.log('wrote', path.relative(root, f)); };
for (const [name, paint, over] of [['grunt', grunt, gruntOverlay], ['enforcer', enforcer, enforcerOverlay]]) {
  const { c, eyes } = paintSkin((p, f, x, y, W, H) => paint(p, f, x, y, W, H), over);
  write(path.join(T, name + '.png'), c.png());
  write(path.join(T, name + '_eyes.png'), eyes.png());
  if (previewDir) write(path.join(previewDir, name + '_preview.png'), preview(c, 12).png());
}
