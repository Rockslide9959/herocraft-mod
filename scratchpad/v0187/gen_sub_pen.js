// v0.18.7 Sunken Submarine Pen (underwater Tier 3 dungeon): every resource -- 4 player-model skins (drowned sailor,
// salvage merc, salvage gunner, Commander Varga; painted over the shipped Syndicate skins thug_a / thug_c), block textures,
// models + blockstates, the Sonar Compass texture, loot tables, structure + set + biome tag, Locator tier 3 tag, the
// underwater_dungeons tag, mineable + can_breathe_under_water tags. PNG helpers copied from gen_vault_v0175.js.
//   node scratchpad/v0187/gen_sub_pen.js [root]
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = process.argv[2] || process.cwd();
const A = path.join(root, 'src/main/resources/assets/projecthero');
const D = path.join(root, 'src/main/resources/data/projecthero');
const DM = path.join(root, 'src/main/resources/data/minecraft');

// ---------------------------------------------------------------- PNG in / out
const CRC = new Uint32Array(256).map((_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
const crc32 = b => { let c = 0xffffffff; for (let i = 0; i < b.length; i++) c = CRC[(c ^ b[i]) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (ty, d) => { const l = Buffer.alloc(4); l.writeUInt32BE(d.length, 0); const td = Buffer.concat([Buffer.from(ty, 'ascii'), d]); const cc = Buffer.alloc(4); cc.writeUInt32BE(crc32(td), 0); return Buffer.concat([l, td, cc]); };
function encodePng(w, h, px) {
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) { raw[y * (w * 4 + 1)] = 0; px.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4); }
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  return Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}
function decodePng(file) {
  const b = fs.readFileSync(file);
  let o = 8, w, h, depth, type, plte = null, trns = null; const idat = [];
  while (o < b.length) {
    const len = b.readUInt32BE(o); const ty = b.toString('ascii', o + 4, o + 8); const d = b.subarray(o + 8, o + 8 + len);
    if (ty === 'IHDR') { w = d.readUInt32BE(0); h = d.readUInt32BE(4); depth = d[8]; type = d[9]; if (d[12]) throw new Error('interlaced ' + file); }
    else if (ty === 'PLTE') plte = d; else if (ty === 'tRNS') trns = d; else if (ty === 'IDAT') idat.push(d);
    o += 12 + len;
  }
  if (depth !== 8) throw new Error('bit depth ' + depth + ' ' + file);
  const ch = { 6: 4, 2: 3, 3: 1, 0: 1, 4: 2 }[type];
  const raw = zlib.inflateSync(Buffer.concat(idat));
  const stride = w * ch; const out = Buffer.alloc(w * h * 4); const prev = Buffer.alloc(stride); const cur = Buffer.alloc(stride);
  for (let y = 0; y < h; y++) {
    const f = raw[y * (stride + 1)];
    for (let x = 0; x < stride; x++) {
      const v = raw[y * (stride + 1) + 1 + x]; const a = x >= ch ? cur[x - ch] : 0; const up = prev[x]; const c = x >= ch ? prev[x - ch] : 0;
      let r;
      if (f === 0) r = v; else if (f === 1) r = v + a; else if (f === 2) r = v + up; else if (f === 3) r = v + ((a + up) >> 1);
      else { const p = a + up - c; const pa = Math.abs(p - a), pb = Math.abs(p - up), pc = Math.abs(p - c); r = v + (pa <= pb && pa <= pc ? a : pb <= pc ? up : c); }
      cur[x] = r & 255;
    }
    for (let x = 0; x < w; x++) {
      const i = (y * w + x) * 4;
      if (type === 6) { cur.copy(out, i, x * 4, x * 4 + 4); }
      else if (type === 2) { out[i] = cur[x * 3]; out[i + 1] = cur[x * 3 + 1]; out[i + 2] = cur[x * 3 + 2]; out[i + 3] = 255; }
      else if (type === 3) { const p = cur[x]; out[i] = plte[p * 3]; out[i + 1] = plte[p * 3 + 1]; out[i + 2] = plte[p * 3 + 2]; out[i + 3] = trns && p < trns.length ? trns[p] : 255; }
      else if (type === 0) { out[i] = out[i + 1] = out[i + 2] = cur[x]; out[i + 3] = 255; }
      else { out[i] = out[i + 1] = out[i + 2] = cur[x * 2]; out[i + 3] = cur[x * 2 + 1]; }
    }
    cur.copy(prev);
  }
  return { w, h, px: out };
}

let seed = 187;
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const clamp = v => Math.max(0, Math.min(255, Math.round(v)));
const hex = h => [(h >> 16) & 255, (h >> 8) & 255, h & 255];
const shade = (c, f) => c.map(v => clamp(v * f));
const mix = (a, b, t) => a.map((v, i) => clamp(v + (b[i] - v) * t));
const lum = (r, g, b) => 0.299 * r + 0.587 * g + 0.114 * b;
function canvas(w = 16, h = 16, px = null) {
  px = px || Buffer.alloc(w * h * 4);
  const c = {
    w, h, px,
    set(x, y, col, a = 255) { x = Math.round(x); y = Math.round(y); if (x < 0 || y < 0 || x >= w || y >= h) return; const i = (y * w + x) * 4; px[i] = clamp(col[0]); px[i + 1] = clamp(col[1]); px[i + 2] = clamp(col[2]); px[i + 3] = a; },
    get(x, y) { const i = (y * w + x) * 4; return [px[i], px[i + 1], px[i + 2], px[i + 3]]; },
    fill(col, noise = 0) { for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const n = (rnd() - 0.5) * noise; c.set(x, y, col.map(v => v + n)); } },
    rect(x0, y0, x1, y1, col, noise = 0) { for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) { const n = (rnd() - 0.5) * noise; c.set(x, y, col.map(v => v + n)); } },
    line(x0, y0, x1, y1, col) { const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)) * 2 + 1; for (let i = 0; i <= n; i++) c.set(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, col); },
    map(rows, pal) { rows.forEach((r, y) => [...r].forEach((ch, x) => { if (pal[ch]) c.set(x, y, pal[ch]); })); },
    outline(col) {
      const op = (x, y) => x >= 0 && y >= 0 && x < w && y < h && px[(y * w + x) * 4 + 3] > 0;
      const add = [];
      for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) if (!op(x, y) && (op(x - 1, y) || op(x + 1, y) || op(x, y - 1) || op(x, y + 1))) add.push([x, y]);
      add.forEach(([x, y]) => c.set(x, y, col));
    },
    png() { return encodePng(w, h, px); },
  };
  return c;
}
const write = (p, data) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, data); };
const json = (p, o) => write(p, JSON.stringify(o, null, 2) + '\n');
const tex = (rel, c) => write(path.join(A, 'textures', rel + '.png'), c.png());
const T = path.join(A, 'textures/entity');

// ---------------------------------------------------------------- skins
function recolour(src, fn) {
  const img = decodePng(src);
  const c = canvas(img.w, img.h, Buffer.from(img.px));
  for (let y = 0; y < img.h; y++) for (let x = 0; x < img.w; x++) {
    const [r, g, b, a] = c.get(x, y);
    if (a === 0) continue;
    const out = fn(x, y, r, g, b, a);
    if (out) c.set(x, y, out, out[3] === undefined ? a : out[3]);
  }
  return c;
}
const isSkinTone = (r, g, b) => r > 120 && r > g && g > b && r - b > 30 && r - b < 130 && g > 70;
const inHead = (x, y) => y < 16 && x < 32;
const inHat = (x, y) => y < 16 && x >= 32;
const clearRect = (c, x0, y0, x1, y1) => { for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) c.set(x, y, [0, 0, 0], 0); };
// skin regions (64x64): front faces
const BODY_FRONT = [20, 20, 27, 31];
const tone = (base, l, lo = 0.45, hi = 1.25) => shade(base, lo + (hi - lo) * Math.min(1, l / 200));

const TS = path.join(T, 'syndicate/sub_pen');
const inArm = (x, y) => (x >= 40 && x < 56 && y >= 16 && y < 48);
const isRightArm = (x, y) => x >= 40 && x < 56 && y >= 16 && y < 48;
const isLeftArm = (x, y) => (x >= 32 && x < 48 && y >= 48) || (x >= 48 && y >= 48);

// ---------------------------------------------------------------- the drowned sailor (own renderer)
{
  const NAVY = [34, 52, 74], PALE = [128, 152, 140];
  const c = recolour(path.join(T, 'syndicate/thug_a.png'), (x, y, r, g, b) => {
    if (inHat(x, y)) return [0, 0, 0, 0];
    if (inHead(x, y) || isSkinTone(r, g, b)) {
      const l = lum(r, g, b);
      if (inHead(x, y) && y >= 11 && y <= 12 && x >= 8 && x <= 15 && l < 80) return [80, 230, 220]; // drowned eyes
      return tone(PALE, l, 0.55, 1.15);
    }
    const legs = (y >= 16 && y < 48 && x < 16) || (y >= 48 && x < 32);
    return tone(legs ? [40, 46, 58] : NAVY, lum(r, g, b), 0.6, 1.25);
  });
  // the white sailor collar and a neckerchief
  c.rect(20, 20, 27, 21, [210, 214, 206]); c.rect(32, 20, 39, 22, [210, 214, 206]);
  c.set(23, 22, [28, 30, 60]); c.set(24, 22, [28, 30, 60]); c.set(23, 23, [28, 30, 60]); c.set(24, 23, [28, 30, 60]);
  // brass buttons, a wide belt
  for (const y of [24, 26, 28]) { c.set(22, y, [196, 160, 70]); c.set(25, y, [196, 160, 70]); }
  c.rect(16, 30, 39, 30, [24, 22, 20]);
  // rot and seaweed: green streaks dripping from the shoulders and the hems, barnacles
  for (let i = 0; i < 90; i++) {
    const x = Math.floor(rnd() * 64), y = 16 + Math.floor(rnd() * 48);
    const [, , , a] = c.get(x, y); if (!a) continue;
    if (rnd() < 0.6) { for (let k = 0; k < 1 + Math.floor(rnd() * 4) && y + k < 64; k++) c.set(x, y + k, rnd() < 0.5 ? [52, 104, 44] : [74, 130, 58]); }
    else c.set(x, y, [176, 172, 150]);
  }
  // the white cap (hat layer): crown, brim, a black band
  const CAP = [222, 224, 218];
  c.rect(40, 0, 47, 7, CAP, 10);
  for (const x0 of [32, 40, 48, 56]) { c.rect(x0, 8, x0 + 7, 9, CAP, 8); c.rect(x0, 10, x0 + 7, 10, [30, 32, 40]); }
  for (let i = 0; i < 8; i++) c.set(32 + Math.floor(rnd() * 32), 8 + Math.floor(rnd() * 3), [96, 140, 80]);
  write(path.join(T, 'sub_pen/drowned_sailor.png'), c.png());
}

// ---------------------------------------------------------------- salvage merc / gunner (dry suit, mask, rebreather)
function merc(dst, harness, maskTint) {
  const SUIT = [26, 26, 30], ORANGE = [232, 108, 24];
  const c = recolour(path.join(T, 'syndicate/thug_c.png'), (x, y, r, g, b) => {
    if (inHead(x, y)) return null;
    if (inHat(x, y)) return [0, 0, 0, 0];
    if (isSkinTone(r, g, b) && !(y >= 16 && y < 20)) return [30, 30, 34]; // gloves
    return tone(SUIT, lum(r, g, b), 0.8, 1.5);
  });
  // orange shoulders + side panels, orange stripes down the legs
  for (const [x0, y0] of [[44, 16], [36, 48]]) c.rect(x0, y0, x0 + 3, y0 + 3, ORANGE);
  for (const [x0, y0] of [[40, 20], [48, 20], [32, 52], [40, 52]]) c.rect(x0, y0, x0 + 3, y0 + 2, ORANGE);
  c.rect(16, 20, 19, 31, ORANGE); c.rect(28, 20, 31, 31, ORANGE);
  for (const [x0, y0] of [[4, 20], [20, 52]]) c.rect(x0 + 1, y0, x0 + 1, y0 + 11, ORANGE);
  // a chest zip + valve, the harness
  for (let y = 20; y <= 30; y++) c.set(24, y, [150, 150, 156]);
  c.rect(21, 22, 22, 23, [190, 190, 196]); c.set(21, 22, [220, 40, 30]);
  if (harness) {
    for (let y = 20; y <= 31; y++) { c.set(21, y, harness); c.set(26, y, harness); c.set(34, y, harness); c.set(37, y, harness); }
    c.rect(20, 27, 27, 28, harness); c.rect(32, 27, 39, 28, harness);
    c.rect(22, 27, 23, 28, [200, 200, 205]);
  }
  // the rebreather tanks on the back
  c.rect(33, 21, 35, 30, [150, 156, 166]); c.rect(36, 21, 38, 30, [150, 156, 166]);
  for (const x of [33, 36]) { c.set(x, 21, [230, 200, 60]); c.set(x + 1, 21, [230, 200, 60]); c.set(x + 2, 21, [230, 200, 60]); }
  // boots and fins-cuffs
  for (const [x0, y0] of [[0, 16], [16, 48]]) c.rect(x0, y0 + 13, x0 + 15, y0 + 15, [16, 16, 18]);
  // the diving mask in the hat layer: a strap all round, a visor over the eyes, a regulator
  clearRect(c, 32, 0, 63, 15);
  for (const x0 of [32, 48, 56]) c.rect(x0, 10, x0 + 7, 11, [20, 20, 22]);
  c.rect(40, 9, 47, 12, [20, 20, 22]);
  c.rect(41, 10, 46, 11, maskTint); c.set(42, 10, mix(maskTint, [255, 255, 255], 0.6)); c.set(43, 10, mix(maskTint, [255, 255, 255], 0.4));
  c.rect(43, 13, 44, 14, [60, 60, 66]); c.set(43, 14, [230, 200, 60]);
  write(path.join(TS, dst + '.png'), c.png());
}
merc('salvage_merc', null, [70, 150, 180]);
merc('salvage_gunner', [104, 106, 112], [40, 80, 200]);

// ---------------------------------------------------------------- Commander Varga (cyborg diver)
{
  const SUIT = [20, 22, 26], TEAL = [40, 190, 200], STEEL = [124, 130, 140], BRASS = [182, 140, 62];
  const c = recolour(path.join(T, 'syndicate/thug_a.png'), (x, y, r, g, b) => {
    if (inHat(x, y)) return [0, 0, 0, 0];
    if (inHead(x, y)) return null;
    const l = lum(r, g, b);
    if (isRightArm(x, y)) return tone(STEEL, l, 0.75, 1.3); // the cyborg arm
    if (isSkinTone(r, g, b)) return [26, 26, 30];
    return tone(SUIT, l, 0.85, 1.6);
  });
  // teal seams down the suit, a chest rig with a glowing core
  for (let y = 20; y <= 31; y++) { c.set(20, y, TEAL); c.set(27, y, TEAL); }
  c.rect(21, 21, 26, 25, [40, 42, 48]); c.rect(23, 22, 24, 23, [120, 240, 255]); c.set(22, 22, BRASS); c.set(25, 22, BRASS);
  c.rect(16, 29, 39, 30, [56, 48, 36]); c.set(23, 29, BRASS); c.set(24, 29, BRASS);
  for (const [x0, y0] of [[4, 20], [20, 52]]) for (let y = y0; y <= y0 + 11; y++) c.set(x0, y, TEAL);
  // the steel arm: plates, rivets, a blue glow line, a clamp hand
  for (let y = 20; y <= 31; y += 4) for (let x = 40; x < 56; x++) c.set(x, y, shade(STEEL, 0.6));
  for (const [x, y] of [[44, 21], [47, 21], [44, 25], [47, 25], [44, 29], [47, 29]]) c.set(x, y, [210, 214, 220]);
  for (let y = 21; y <= 28; y++) c.set(45, y, [80, 200, 255]);
  c.rect(44, 30, 47, 31, [70, 74, 82]);
  // the brass diving helmet (hat layer): a cage of brass, a big round red visor, bolts
  clearRect(c, 32, 0, 63, 15);
  c.rect(40, 0, 47, 7, BRASS, 18); c.rect(48, 0, 55, 7, BRASS, 18);
  for (const x0 of [32, 40, 48, 56]) c.rect(x0, 8, x0 + 7, 15, BRASS, 18);
  for (let x = 40; x <= 47; x++) for (let y = 8; y <= 15; y++) {
    const d = Math.hypot(x - 43.5, y - 11.5);
    if (d < 2.9) c.set(x, y, d < 1.2 ? [255, 120, 100] : mix([230, 40, 30], [90, 0, 0], (d - 1.2) / 1.7));
    else if (d < 3.6) c.set(x, y, [60, 50, 36]);
  }
  for (const [x, y] of [[40, 8], [47, 8], [40, 15], [47, 15], [35, 11], [52, 11], [59, 11]]) c.set(x, y, [240, 210, 120]);
  for (const x0 of [32, 48]) { c.rect(x0 + 2, 10, x0 + 5, 13, [60, 50, 36]); c.rect(x0 + 3, 11, x0 + 4, 12, [180, 220, 230]); } // side ports
  c.rect(56, 12, 63, 15, [90, 92, 98]); // the air hose collar at the back
  write(path.join(TS, 'commander_varga.png'), c.png());
}

// ---------------------------------------------------------------- block textures
const STEEL = [62, 66, 74], RUST = [140, 78, 40], YELLOW = [214, 176, 40], TEALC = [63, 184, 200];
function plate(base = STEEL, noise = 8) {
  const c = canvas(); c.fill(base, noise);
  for (let i = 0; i < 16; i++) { c.set(i, 0, shade(base, 0.6)); c.set(i, 15, shade(base, 0.5)); c.set(0, i, shade(base, 0.6)); c.set(15, i, shade(base, 0.5)); }
  for (let i = 1; i < 15; i++) { c.set(i, 1, shade(base, 1.3)); c.set(1, i, shade(base, 1.18)); }
  for (const [x, y] of [[2, 2], [13, 2], [2, 13], [13, 13]]) c.set(x, y, shade(base, 1.6));
  return c;
}
function rusty(c, n = 14) { for (let i = 0; i < n; i++) { const x = Math.floor(rnd() * 16), y = Math.floor(rnd() * 16); c.set(x, y, mix(RUST, [90, 50, 30], rnd())); if (y < 15 && rnd() < 0.5) c.set(x, y + 1, shade(RUST, 0.8)); } return c; }
function gauge(c, cx, cy, r, needle) {
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const d = Math.hypot(x - cx, y - cy); if (d < r) c.set(x, y, d > r - 1 ? [190, 160, 70] : [236, 232, 214]); }
  c.line(cx, cy, cx + Math.cos(needle) * (r - 1.5), cy + Math.sin(needle) * (r - 1.5), [180, 20, 20]);
}
// pump: yellow motor casing, a gauge, and a status light (red idle / green pumping / blue done)
for (const [phase, light, needle] of [[0, [220, 40, 30], 2.6], [1, [60, 240, 80], -0.6], [2, [60, 160, 255], 0.4]]) {
  const f = rusty(plate([170, 140, 40], 10), 8);
  gauge(f, 6, 6, 4.5, needle);
  f.rect(10, 3, 13, 5, [30, 30, 32]); f.rect(11, 4, 12, 4, light);
  for (let x = 2; x < 14; x++) { f.set(x, 11, [40, 40, 44]); f.set(x, 13, [40, 40, 44]); }
  tex(`block/sub_pen_pump_front_${phase}`, f);
}
{
  const side = rusty(plate([170, 140, 40], 10), 10);
  for (let y = 3; y < 13; y += 2) for (let x = 2; x < 14; x++) side.set(x, y, [120, 96, 26]);
  tex('block/sub_pen_pump_side', side);
  const top = plate([90, 94, 100]); for (let i = 4; i < 12; i++) { top.set(i, 7, RUST); top.set(i, 8, RUST); }
  tex('block/sub_pen_pump_top', top);
}
// valve: copper pipe junction, a hand-wheel (red shut / green open)
for (const [state, wheel] of [['closed', [200, 30, 26]], ['open', [50, 200, 70]]]) {
  const f = plate([96, 120, 108], 10);
  f.rect(6, 0, 9, 15, [150, 98, 60]); f.rect(0, 6, 15, 9, [150, 98, 60]);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const d = Math.hypot(x - 7.5, y - 7.5); if (d > 4.3 && d < 6.1) f.set(x, y, wheel); }
  for (const a of [0, Math.PI / 2, Math.PI, Math.PI * 1.5]) f.line(7.5, 7.5, 7.5 + Math.cos(a) * 5, 7.5 + Math.sin(a) * 5, shade(wheel, 0.8));
  f.rect(6, 6, 9, 9, [60, 62, 66]);
  tex(`block/sub_pen_valve_front_${state}`, f);
}
{
  const side = plate([96, 120, 108], 10); side.rect(5, 0, 10, 15, [150, 98, 60]); for (let y = 0; y < 16; y += 4) side.rect(5, y, 10, y, [110, 70, 40]);
  tex('block/sub_pen_valve_side', side);
}
// intake grate
{
  const c = canvas(); c.fill([24, 26, 30], 6);
  for (let y = 1; y < 15; y++) for (let x = 1; x < 15; x++) if (x % 3 !== 0) c.set(x, y, [70, 74, 80]);
  for (let i = 0; i < 16; i++) { c.set(i, 0, [110, 114, 120]); c.set(i, 15, [50, 52, 56]); c.set(0, i, [110, 114, 120]); c.set(15, i, [50, 52, 56]); }
  tex('block/sub_pen_intake', rusty(c, 6));
}
// bulkhead: heavy steel, hazard bands, a round handwheel hatch
{
  const c = rusty(plate([70, 74, 82], 8), 10);
  for (let x = 0; x < 16; x++) for (const y of [0, 1, 14, 15]) c.set(x, y, ((x + y) >> 1) % 2 ? [20, 20, 20] : YELLOW);
  for (let y = 2; y < 14; y++) for (let x = 2; x < 14; x++) { const d = Math.hypot(x - 7.5, y - 7.5); if (d < 4.8 && d > 3.6) c.set(x, y, [40, 42, 46]); }
  c.line(4.5, 7.5, 10.5, 7.5, [200, 40, 30]); c.line(7.5, 4.5, 7.5, 10.5, [200, 40, 30]);
  tex('block/sub_pen_bulkhead', c);
}
// the Commander's Strongbox: dark teal steel, brass trim, an anchor on the lock
{
  const front = plate([30, 50, 56]);
  for (let i = 2; i < 14; i++) { front.set(i, 2, BRASS_C()); front.set(i, 13, shade(BRASS_C(), 0.7)); }
  for (let y = 4; y < 12; y++) for (let x = 4; x < 12; x++) { const d = Math.hypot(x - 7.5, y - 7.5); if (d < 3.7) front.set(x, y, [20, 30, 34]); }
  for (let y = 4; y <= 10; y++) front.set(7, y, TEALC); front.set(8, 5, TEALC); front.set(6, 5, TEALC);
  front.set(5, 9, TEALC); front.set(9, 9, TEALC); front.set(6, 10, TEALC); front.set(8, 10, TEALC);
  tex('block/sub_pen_seal_front', front);
  const side = plate([30, 50, 56]); for (let i = 2; i < 14; i++) { side.set(i, 7, shade(TEALC, 0.6)); side.set(i, 8, BRASS_C()); }
  tex('block/sub_pen_seal_side', side);
  const top = plate([30, 50, 56]); for (let i = 3; i < 13; i++) { top.set(i, i, shade(TEALC, 0.5)); top.set(15 - i, i, shade(TEALC, 0.5)); }
  tex('block/sub_pen_seal_top', top);
}
function BRASS_C() { return [190, 150, 64]; }
// torpedo tube: a dark bore with a brass rim, steel sides
{
  const f = rusty(plate([66, 70, 76]), 8);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const d = Math.hypot(x - 7.5, y - 7.5); if (d < 6) f.set(x, y, d > 4.9 ? BRASS_C() : d > 4.2 ? [40, 34, 24] : mix([8, 10, 12], [40, 44, 50], d / 4.2)); }
  f.set(6, 6, [255, 120, 60]); f.set(9, 9, [255, 80, 40]);
  tex('block/torpedo_tube_front', f);
  const s = rusty(plate([66, 70, 76]), 10); for (let x = 1; x < 15; x++) { s.set(x, 5, [44, 46, 50]); s.set(x, 10, [44, 46, 50]); }
  tex('block/torpedo_tube_side', s);
}
// depth-charge rack: black drums with white bands, a red light underneath
{
  const side = canvas(); side.fill([28, 28, 30], 8);
  for (let x = 0; x < 16; x++) { side.set(x, 3, [210, 210, 214]); side.set(x, 12, [210, 210, 214]); side.set(x, 0, [80, 82, 88]); side.set(x, 15, [80, 82, 88]); }
  for (let y = 4; y < 12; y++) { side.set(7, y, [50, 50, 54]); side.set(8, y, [18, 18, 20]); }
  tex('block/depth_charge_rack_side', side);
  const bottom = canvas(); bottom.fill([24, 24, 26], 6);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const d = Math.hypot(x - 7.5, y - 7.5); if (d < 7) bottom.set(x, y, d > 6 ? [200, 200, 204] : d < 1.6 ? [255, 50, 30] : [34, 34, 36]); }
  tex('block/depth_charge_rack_bottom', bottom);
  tex('block/depth_charge_rack_top', plate([60, 62, 68]));
}
// the Sonar Compass: brass bezel, a green scope with a sweep and two blips
{
  const c = canvas();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const d = Math.hypot(x - 7.5, y - 7.5);
    if (d < 7.2 && d >= 5.8) c.set(x, y, d > 6.6 ? [120, 84, 30] : [214, 172, 70]);
    else if (d < 5.8) c.set(x, y, d < 1 ? [140, 255, 160] : mix([20, 70, 40], [6, 30, 16], d / 5.8));
  }
  for (let r = 1; r < 5.6; r += 0.5) c.set(7.5 + Math.cos(-0.8) * r, 7.5 + Math.sin(-0.8) * r, [120, 255, 140]);
  for (let r = 1; r < 5.0; r += 0.5) c.set(7.5 + Math.cos(-1.1) * r, 7.5 + Math.sin(-1.1) * r, [60, 170, 90]);
  c.set(5, 10, [255, 80, 60]); c.set(10, 5, [255, 240, 120]);
  c.set(7, 0, [214, 172, 70]); c.set(8, 0, [214, 172, 70]); // a strap lug
  c.outline([40, 28, 12]);
  tex('item/sonar_compass', c);
}

// ---------------------------------------------------------------- models + blockstates
const bm = (n, o) => json(path.join(A, `models/block/${n}.json`), o);
const im = (n, parent) => json(path.join(A, `models/item/${n}.json`), { parent });
const FACE = [['north', 0], ['east', 90], ['south', 180], ['west', 270]];
const orient = (n, front, side, top) => bm(n, { parent: 'minecraft:block/orientable', textures: { front: `projecthero:block/${front}`, side: `projecthero:block/${side}`, top: `projecthero:block/${top}` } });
for (const ph of [0, 1, 2]) orient(`sub_pen_pump_${ph}`, `sub_pen_pump_front_${ph}`, 'sub_pen_pump_side', 'sub_pen_pump_top');
{
  const v = {};
  for (const [f, y] of FACE) for (const line of ['barracks', 'pen']) for (const ph of [0, 1, 2]) v[`facing=${f},line=${line},phase=${ph}`] = y ? { model: `projecthero:block/sub_pen_pump_${ph}`, y } : { model: `projecthero:block/sub_pen_pump_${ph}` };
  json(path.join(A, 'blockstates/sub_pen_pump.json'), { variants: v });
}
for (const st of ['closed', 'open']) orient(`sub_pen_valve_${st}`, `sub_pen_valve_front_${st}`, 'sub_pen_valve_side', 'sub_pen_valve_side');
{
  const v = {};
  for (const [f, y] of FACE) for (const line of ['barracks', 'pen']) for (const open of ['false', 'true']) {
    const model = `projecthero:block/sub_pen_valve_${open === 'true' ? 'open' : 'closed'}`;
    v[`facing=${f},line=${line},open=${open}`] = y ? { model, y } : { model };
  }
  json(path.join(A, 'blockstates/sub_pen_valve.json'), { variants: v });
}
bm('sub_pen_intake', { parent: 'minecraft:block/cube_all', textures: { all: 'projecthero:block/sub_pen_intake' } });
json(path.join(A, 'blockstates/sub_pen_intake.json'), { variants: { 'line=barracks': { model: 'projecthero:block/sub_pen_intake' }, 'line=pen': { model: 'projecthero:block/sub_pen_intake' } } });
bm('sub_pen_bulkhead', { parent: 'minecraft:block/cube_all', textures: { all: 'projecthero:block/sub_pen_bulkhead' } });
json(path.join(A, 'blockstates/sub_pen_bulkhead.json'), { variants: { '': { model: 'projecthero:block/sub_pen_bulkhead' } } });
orient('sub_pen_seal', 'sub_pen_seal_front', 'sub_pen_seal_side', 'sub_pen_seal_top');
orient('torpedo_tube', 'torpedo_tube_front', 'torpedo_tube_side', 'torpedo_tube_side');
for (const n of ['sub_pen_seal', 'torpedo_tube']) {
  const v = {}; for (const [f, y] of FACE) v[`facing=${f}`] = y ? { model: `projecthero:block/${n}`, y } : { model: `projecthero:block/${n}` };
  json(path.join(A, `blockstates/${n}.json`), { variants: v });
}
bm('depth_charge_rack', { parent: 'minecraft:block/cube_bottom_top', textures: { top: 'projecthero:block/depth_charge_rack_top', bottom: 'projecthero:block/depth_charge_rack_bottom', side: 'projecthero:block/depth_charge_rack_side' } });
json(path.join(A, 'blockstates/depth_charge_rack.json'), { variants: { '': { model: 'projecthero:block/depth_charge_rack' } } });
im('sub_pen_pump', 'projecthero:block/sub_pen_pump_0');
im('sub_pen_valve', 'projecthero:block/sub_pen_valve_closed');
for (const n of ['sub_pen_intake', 'sub_pen_bulkhead', 'sub_pen_seal', 'torpedo_tube', 'depth_charge_rack']) im(n, `projecthero:block/${n}`);
json(path.join(A, 'models/item/sonar_compass.json'), { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/sonar_compass' } });

// ---------------------------------------------------------------- loot tables
const lootDir = path.join(D, 'loot_table');
const pool = (item, min, max, chance) => {
  const p = { rolls: 1, entries: [{ type: 'minecraft:item', name: item, functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } }] }] };
  if (chance !== undefined) p.conditions = [{ condition: 'minecraft:random_chance', chance }];
  return p;
};
json(path.join(lootDir, 'entities/sub_commander.json'), { type: 'minecraft:entity', pools: [
  { rolls: 1, entries: [{ type: 'minecraft:item', name: 'projecthero:sonar_compass' }] },
  pool('projecthero:vibranium_shard', 3, 5),
  { rolls: 1, conditions: [{ condition: 'minecraft:random_chance', chance: 0.25 }], entries: [{ type: 'minecraft:item', name: 'projecthero:locator',
    functions: [{ function: 'minecraft:set_components', components: { 'projecthero:locator_target': { tier: 4 }, 'projecthero:hero_rarity': 'epic' } }] }] },
  pool('minecraft:experience_bottle', 5, 9),
  pool('minecraft:nautilus_shell', 2, 4),
  pool('minecraft:heart_of_the_sea', 1, 1, 0.35),
  pool('minecraft:prismarine_crystals', 3, 7),
] });
json(path.join(lootDir, 'entities/drowned_sailor.json'), { type: 'minecraft:entity', pools: [pool('minecraft:rotten_flesh', 0, 2), pool('minecraft:prismarine_shard', 1, 2, 0.3), pool('minecraft:gold_nugget', 1, 3, 0.35), pool('minecraft:nautilus_shell', 1, 1, 0.05)] });
json(path.join(lootDir, 'entities/salvage_merc.json'), { type: 'minecraft:entity', pools: [pool('projecthero:salvaged_tech', 1, 3, 0.4), pool('projecthero:hero_alloy_scrap', 1, 2, 0.15), pool('minecraft:copper_ingot', 1, 3, 0.4)] });
json(path.join(lootDir, 'entities/salvage_gunner.json'), { type: 'minecraft:entity', pools: [pool('projecthero:salvaged_tech', 1, 3, 0.4), pool('projecthero:hero_alloy_scrap', 1, 2, 0.15), pool('minecraft:copper_ingot', 1, 3, 0.4)] });

// ---------------------------------------------------------------- structure + tags
json(path.join(D, 'tags/worldgen/biome/sub_pen_biomes.json'), { replace: false, values: ['minecraft:ocean', 'minecraft:cold_ocean', 'minecraft:lukewarm_ocean', 'minecraft:deep_ocean', 'minecraft:deep_cold_ocean', 'minecraft:deep_lukewarm_ocean'] });
json(path.join(D, 'worldgen/structure/sunken_sub_pen.json'), {
  type: 'projecthero:sub_pen', biomes: '#projecthero:sub_pen_biomes', step: 'surface_structures', terrain_adaptation: 'none', spawn_overrides: {},
});
json(path.join(D, 'worldgen/structure_set/sunken_sub_pen.json'), {
  structures: [{ structure: 'projecthero:sunken_sub_pen', weight: 1 }],
  placement: { type: 'minecraft:random_spread', salt: 1807431, spacing: 72, separation: 28 },
});
function tagAdd(file, ids) {
  const t = fs.existsSync(file) ? JSON.parse(fs.readFileSync(file, 'utf8')) : { replace: false, values: [] };
  for (const id of ids) if (!t.values.includes(id)) t.values.push(id);
  json(file, t);
}
tagAdd(path.join(D, 'tags/worldgen/structure/locator/tier3.json'), ['projecthero:sunken_sub_pen']);
tagAdd(path.join(D, 'tags/worldgen/structure/underwater_dungeons.json'), ['projecthero:sunken_sub_pen']);
tagAdd(path.join(DM, 'tags/block/mineable/pickaxe.json'), ['projecthero:torpedo_tube', 'projecthero:depth_charge_rack']);
tagAdd(path.join(DM, 'tags/entity_type/can_breathe_under_water.json'), ['projecthero:salvage_merc', 'projecthero:salvage_gunner', 'projecthero:sub_commander']);
console.log('sub pen assets written');
