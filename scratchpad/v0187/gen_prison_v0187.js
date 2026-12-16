//   node scratchpad/v0177/gen_new_hideouts_v0177.js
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
    if (ty === 'IHDR') { w = d.readUInt32BE(0); h = d.readUInt32BE(4); depth = d[8]; type = d[9]; }
    else if (ty === 'PLTE') plte = d; else if (ty === 'tRNS') trns = d; else if (ty === 'IDAT') idat.push(d);
    o += 12 + len;
  }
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
      if (type === 6) cur.copy(out, i, x * 4, x * 4 + 4);
      else if (type === 2) { out[i] = cur[x * 3]; out[i + 1] = cur[x * 3 + 1]; out[i + 2] = cur[x * 3 + 2]; out[i + 3] = 255; }
      else if (type === 3) { const p = cur[x]; out[i] = plte[p * 3]; out[i + 1] = plte[p * 3 + 1]; out[i + 2] = plte[p * 3 + 2]; out[i + 3] = trns && p < trns.length ? trns[p] : 255; }
      else if (type === 0) { out[i] = out[i + 1] = out[i + 2] = cur[x]; out[i + 3] = 255; }
      else { out[i] = out[i + 1] = out[i + 2] = cur[x * 2]; out[i + 3] = cur[x * 2 + 1]; }
    }
    cur.copy(prev);
  }
  return { w, h, px: out };
}

let seed = 1777;
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const hash = (x, y, s) => { let h = (x * 374761393 + y * 668265263 + s * 2246822519) >>> 0; h = Math.imul(h ^ (h >>> 13), 1274126177) >>> 0; return ((h ^ (h >>> 16)) >>> 0) / 4294967295; };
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
    clear(x, y) { const i = (y * w + x) * 4; px[i] = px[i + 1] = px[i + 2] = px[i + 3] = 0; },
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
const readJson = p => JSON.parse(fs.readFileSync(p, 'utf8'));
const tex = (rel, c) => write(path.join(A, 'textures', rel + '.png'), c.png());

const FACTIONS = { gravebound: 0x9A6BE0, carnage: 0xD8222C, oathbreaker: 0x4FC9D9 };
const STEEL = [46, 50, 58];
const BOOL = [false, true];

// ---------------------------------------------------------------- skins
// box-UV regions of a 64x64 player skin: [u, v, w, h, d] for the inner and outer (layer 2) boxes
const PARTS = {
  head: [0, 0, 8, 8, 8], hat: [32, 0, 8, 8, 8],
  body: [16, 16, 8, 12, 4], jacket: [16, 32, 8, 12, 4],
  rarm: [40, 16, 4, 12, 4], rsleeve: [40, 32, 4, 12, 4], larm: [32, 48, 4, 12, 4], lsleeve: [48, 48, 4, 12, 4],
  rleg: [0, 16, 4, 12, 4], rpants: [0, 32, 4, 12, 4], lleg: [16, 48, 4, 12, 4], lpants: [0, 48, 4, 12, 4],
};
// faces of a box: name -> [du, dv, width, height] relative to (u, v)
function faces(w, h, d) {
  return { top: [d, 0, w, d], bottom: [d + w, 0, w, d], right: [0, d, d, h], front: [d, d, w, h], left: [d + w, d, d, h], back: [d + w + d, d, w, h] };
}
/** Paints a part: fn(face, x, y, fw, fh) -> colour [r,g,b] / [r,g,b,a] / null (transparent). */
function paint(c, part, fn) {
  const [u, v, w, h, d] = PARTS[part];
  for (const [face, [du, dv, fw, fh]] of Object.entries(faces(w, h, d))) {
    for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) {
      const col = fn(face, x, y, fw, fh);
      if (col == null) c.clear(u + du + x, v + dv + y);
      else c.set(u + du + x, v + dv + y, col, col[3] === undefined ? 255 : col[3]);
    }
  }
}
const n2 = (x, y, s, amt) => (hash(x, y, s) - 0.5) * amt;
const noisy = (col, x, y, s, amt = 14) => col.map(v => v + n2(x, y, s, amt));
const blank = () => canvas(64, 64);
const T = path.join(A, 'textures/entity');

// =====================================================================================================================
// v0.18.7 Supervillain Prison: every resource -- block / item textures + models + blockstates, the 15 player-model
// skins (painted part by part on a 64x64 player skin), loot tables, the structure + set + biome tag, the Locator tier 3
// tag, the mineable tag. Procedural PNGs with Node zlib. Run from the worktree root:
//   node scratchpad/v0187/gen_prison_v0187.js
// (built from _prison_helpers.part = the v0.17.7 PNG / canvas / skin helpers, + _prison_body.part)
// =====================================================================================================================
const BLOCK = 'projecthero:block/';
const model = (name, o) => json(path.join(A, `models/block/${name}.json`), o);
const itemModel = (name, o) => json(path.join(A, `models/item/${name}.json`), o);
const bs = (name, o) => json(path.join(A, `blockstates/${name}.json`), o);
const ROT = { north: 0, east: 90, south: 180, west: 270 };
const DIRS = ['north', 'east', 'south', 'west'];

// ---------------------------------------------------------------- blocks
const LOCKS = { security: 0x4FA3FF, warden: 0xE8B04A, containment: 0xFF5A3C, vault: 0xB35CFF };
function gateTex(colour) {
  const g = hex(colour);
  const c = canvas();
  c.fill([58, 62, 70], 10);
  for (let i = 0; i < 16; i++) { c.set(i, 0, [30, 32, 38]); c.set(i, 15, [26, 28, 34]); c.set(0, i, [34, 36, 42]); c.set(15, i, [28, 30, 36]); }
  for (let y = 1; y < 15; y++) for (const x of [3, 7, 8, 12]) c.set(x, y, shade([58, 62, 70], x === 7 ? 0.55 : 1.3)); // panel seams
  for (let x = 1; x < 15; x++) { c.set(x, 2, shade(g, 0.55)); c.set(x, 13, shade(g, 0.55)); }
  // hazard chevrons at the foot
  for (let x = 1; x < 15; x++) c.set(x, 14, (x >> 1) % 2 ? [230, 190, 40] : [24, 24, 26]);
  // the card reader / lock light in the middle
  c.rect(5, 6, 10, 9, [24, 26, 30]);
  c.rect(6, 7, 9, 8, g);
  c.set(6, 7, mix(g, [255, 255, 255], 0.6));
  for (const [x, y] of [[2, 4], [13, 4], [2, 11], [13, 11]]) c.set(x, y, [150, 156, 166]);
  return c;
}
for (const [lock, col] of Object.entries(LOCKS)) {
  tex(`block/security_gate_${lock}`, gateTex(col));
  model(`security_gate_${lock}`, { parent: 'minecraft:block/cube_all', textures: { all: `${BLOCK}security_gate_${lock}` } });
}
bs('security_gate', { variants: Object.fromEntries(Object.keys(LOCKS).map(l => [`lock=${l}`, { model: `${BLOCK}security_gate_${l}` }])) });
itemModel('security_gate', { parent: `${BLOCK}security_gate_security` });

// panel side (shared by breaker + relay)
function panelSide() {
  const c = canvas(); c.fill([70, 74, 80], 8);
  for (let i = 0; i < 16; i++) { c.set(i, 0, [40, 42, 48]); c.set(i, 15, [36, 38, 44]); c.set(0, i, [44, 46, 52]); c.set(15, i, [40, 42, 48]); }
  for (let y = 3; y < 13; y += 2) for (let x = 3; x < 13; x++) c.set(x, y, [48, 50, 56]); // vents
  return c;
}
tex('block/prison_panel_side', panelSide());
function breakerFront(on) {
  const c = panelSide();
  c.rect(3, 2, 12, 13, [36, 38, 44]);
  c.rect(4, 3, 11, 12, [56, 58, 64]);
  // the big lever slot + handle (up = on)
  c.rect(7, 4, 8, 11, [20, 20, 22]);
  const hy = on ? 4 : 9;
  c.rect(6, hy, 9, hy + 2, on ? [70, 210, 90] : [200, 50, 40]);
  c.rect(7, hy + 1, 8, hy + 1, on ? [170, 255, 180] : [255, 140, 120]);
  // the status lamp + hazard label
  c.rect(4, 13, 11, 13, (on ? [80, 230, 110] : [120, 30, 26]));
  for (let x = 4; x <= 11; x++) c.set(x, 2, (x >> 1) % 2 ? [230, 190, 40] : [24, 24, 26]);
  return c;
}
for (const on of [false, true]) {
  tex(`block/power_breaker_${on ? 'on' : 'off'}`, breakerFront(on));
  model(`power_breaker_${on ? 'on' : 'off'}`, { parent: 'minecraft:block/orientable', textures: { front: `${BLOCK}power_breaker_${on ? 'on' : 'off'}`, side: `${BLOCK}prison_panel_side`, top: `${BLOCK}prison_panel_side` } });
}
{
  const v = {};
  for (const d of DIRS) for (const on of [false, true]) v[`facing=${d},on=${on}`] = { model: `${BLOCK}power_breaker_${on ? 'on' : 'off'}`, y: ROT[d] };
  bs('power_breaker', { variants: v });
  itemModel('power_breaker', { parent: `${BLOCK}power_breaker_off` });
}
function relayFront(power) {
  const c = panelSide();
  c.rect(2, 2, 13, 13, [30, 32, 38]);
  // three power bars, lit as breakers come on
  for (let i = 0; i < 3; i++) {
    const x0 = 3 + i * 4;
    c.rect(x0, 6, x0 + 1, 12, i < power ? [255, 150, 60] : [64, 30, 26]);
    if (i < power) c.rect(x0, 6, x0 + 1, 6, [255, 220, 160]);
  }
  // the containment sigil: a ring that lights when all three are on
  const ring = power >= 3 ? [255, 90, 60] : [90, 40, 36];
  for (let x = 4; x <= 11; x++) { c.set(x, 3, ring); }
  c.set(3, 4, ring); c.set(12, 4, ring);
  return c;
}
for (let p = 0; p <= 3; p++) {
  tex(`block/containment_relay_${p}`, relayFront(p));
  model(`containment_relay_${p}`, { parent: 'minecraft:block/orientable', textures: { front: `${BLOCK}containment_relay_${p}`, side: `${BLOCK}prison_panel_side`, top: `${BLOCK}prison_panel_side` } });
}
{
  const v = {};
  for (const d of DIRS) for (let p = 0; p <= 3; p++) v[`facing=${d},power=${p}`] = { model: `${BLOCK}containment_relay_${p}`, y: ROT[d] };
  bs('containment_relay', { variants: v });
  itemModel('containment_relay', { parent: `${BLOCK}containment_relay_0` });
}
{ // shock floor: a steel plate with copper grid lines and a yellow warning border
  const c = canvas(); c.fill([84, 88, 94], 10);
  for (let i = 0; i < 16; i++) { c.set(i, 0, [230, 190, 40]); c.set(i, 15, [230, 190, 40]); c.set(0, i, [230, 190, 40]); c.set(15, i, [230, 190, 40]); }
  for (let i = 1; i < 15; i++) for (const k of [4, 8, 11]) { c.set(k, i, [196, 110, 60]); c.set(i, k, [196, 110, 60]); }
  for (const [x, y] of [[4, 4], [8, 8], [11, 11], [4, 11], [11, 4]]) c.set(x, y, [120, 230, 255]);
  tex('block/shock_floor', c);
  model('shock_floor', { parent: 'minecraft:block/cube_all', textures: { all: `${BLOCK}shock_floor` } });
  bs('shock_floor', { variants: { '': { model: `${BLOCK}shock_floor` } } });
  itemModel('shock_floor', { parent: `${BLOCK}shock_floor` });
}
{ // rusted grate: an open grid of rusted bars (cutout)
  const c = canvas();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const bar = x % 4 === 0 || y % 4 === 0 || x === 15 || y === 15;
    if (!bar) continue;
    const rust = hash(x, y, 901);
    c.set(x, y, rust < 0.45 ? noisy([140, 74, 40], x, y, 902, 30) : rust < 0.8 ? noisy([96, 60, 44], x, y, 903, 20) : [70, 72, 76]);
  }
  tex('block/rusted_grate', c);
  model('rusted_grate', { parent: 'minecraft:block/cube_all', render_type: 'minecraft:cutout', textures: { all: `${BLOCK}rusted_grate` } });
  bs('rusted_grate', { variants: { 'cracking=false': { model: `${BLOCK}rusted_grate` }, 'cracking=true': { model: `${BLOCK}rusted_grate` } } });
  itemModel('rusted_grate', { parent: `${BLOCK}rusted_grate` });
}

// ---------------------------------------------------------------- items
function keycard(colour, stripe) {
  const g = hex(colour);
  const c = canvas();
  for (let y = 4; y <= 11; y++) for (let x = 2; x <= 13; x++) c.set(x, y, noisy(y < 6 ? shade(g, 1.15) : g, x, y, 910, 8));
  for (let x = 2; x <= 13; x++) { c.set(x, 4, shade(g, 1.35)); c.set(x, 11, shade(g, 0.6)); }
  for (let y = 4; y <= 11; y++) { c.set(2, y, shade(g, 1.1)); c.set(13, y, shade(g, 0.7)); }
  c.rect(4, 6, 6, 8, [214, 180, 80]); // chip
  c.set(5, 7, [160, 120, 40]);
  c.rect(8, 6, 12, 6, [240, 240, 240]); c.rect(8, 8, 11, 8, [220, 220, 228]);
  for (let x = 2; x <= 13; x++) c.set(x, 10, stripe);
  c.outline([20, 22, 28]);
  return c;
}
tex('item/security_keycard', keycard(LOCKS.security, [30, 40, 70]));
tex('item/warden_keycard', keycard(LOCKS.warden, [90, 50, 20]));
{ // the shock baton: black grip, steel shaft, a blue-white tip
  const c = canvas();
  for (let i = 0; i < 12; i++) {
    const x = 2 + i, y = 13 - i;
    const col = i < 4 ? [30, 30, 34] : i < 10 ? [130, 136, 146] : [120, 220, 255];
    c.set(x, y, col); c.set(x + 1, y, shade(col, 0.7));
  }
  c.set(5, 10, [220, 190, 40]); c.set(6, 9, [220, 190, 40]); // the guard band
  c.set(14, 1, [230, 250, 255]); c.set(13, 0, [160, 230, 255]); c.set(15, 2, [160, 230, 255]);
  c.outline([16, 16, 20]);
  tex('item/shock_baton', c);
}
itemModel('security_keycard', { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/security_keycard' } });
itemModel('warden_keycard', { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/warden_keycard' } });
itemModel('shock_baton', { parent: 'minecraft:item/handheld', textures: { layer0: 'projecthero:item/shock_baton' } });
for (const egg of ['escaped_convict', 'rogue_guard', 'ironjaw', 'livewire', 'mesmera', 'subject_zero']) {
  itemModel(`${egg}_spawn_egg`, { parent: 'minecraft:item/template_spawn_egg' });
}

// ---------------------------------------------------------------- skins (player model, 64x64)
const DIGITS = { 0: ['###', '#.#', '#.#', '#.#', '###'], 1: ['.#.', '##.', '.#.', '.#.', '###'], 2: ['###', '..#', '###', '#..', '###'], 3: ['###', '..#', '.##', '..#', '###'], 4: ['#.#', '#.#', '###', '..#', '..#'], 5: ['###', '#..', '###', '..#', '###'], 6: ['###', '#..', '###', '#.#', '###'], 7: ['###', '..#', '.#.', '.#.', '.#.'], 8: ['###', '#.#', '###', '#.#', '###'], 9: ['###', '#.#', '###', '..#', '###'] };
const ORANGE = [226, 112, 36], ORANGE2 = [176, 80, 26];
const TONES = { pale: [222, 184, 156], tan: [196, 150, 118], brown: [150, 102, 70], dark: [98, 66, 46] };
/**
 * A person, part by part. o: skin, hair, hairStyle (short | buzz | bald | long | spiky | slick | grey), beard, eyes,
 * shirt, shirt2 (lower / trim), sleeves (long | short | none), pants, shoes, belt, number (chest stencil), extra(c).
 */
function person(o) {
  const c = blank();
  const SK = o.skin, HAIR = o.hair, EYE = o.eyes || [60, 44, 34];
  const sleeves = o.sleeves || 'long';
  paint(c, 'head', (f, x, y, fw, fh) => {
    let col = noisy(SK, x, y, o.seed || 1, 8);
    const hairTop = o.hairStyle === 'bald' ? -1 : o.hairStyle === 'buzz' ? 0 : 1;
    if (HAIR && f !== 'bottom') {
      if (f === 'top') col = noisy(HAIR, x, y, 2, 16);
      else if (f === 'front' && y <= hairTop) col = noisy(HAIR, x, y, 3, 14);
      else if ((f === 'left' || f === 'right') && (y <= hairTop + 1 + (o.hairStyle === 'long' ? 6 : 0))) col = noisy(HAIR, x, y, 4, 14);
      else if (f === 'back' && y <= (o.hairStyle === 'long' ? 7 : hairTop + 3)) col = noisy(HAIR, x, y, 5, 14);
    }
    if (f === 'front') {
      if (y === 3 && (x === 1 || x === 6)) col = [236, 236, 236];
      if (y === 3 && (x === 2 || x === 5)) col = EYE;
      if (y === 2 && x >= 1 && x <= 6 && x !== 3 && x !== 4) col = HAIR ? shade(HAIR, 0.8) : shade(SK, 0.75); // brows
      if (y === 4 && (x === 3 || x === 4)) col = shade(SK, 0.82); // nose
      if (y === 5 && x >= 3 && x <= 4) col = shade(SK, 0.6); // mouth
      if (o.beard && y >= 5) col = (y === 5 && (x === 3 || x === 4)) ? shade(o.beard, 0.6) : noisy(o.beard, x, y, 6, 18);
      if (o.stubble && y >= 5 && hash(x, y, 7) < 0.5) col = shade(SK, 0.78);
      if (o.scar && x === 5 && y >= 1 && y <= 4) col = shade(SK, 0.7);
    }
    return col;
  });
  paint(c, 'hat', (f, x, y, fw, fh) => (o.hat ? o.hat(f, x, y, fw, fh) : null));
  paint(c, 'body', (f, x, y, fw, fh) => {
    let col = noisy(y >= 9 && o.shirt2 ? o.shirt2 : o.shirt, x, y, 10, 12);
    if (x % 4 === 0 && f !== 'top' && f !== 'bottom') col = shade(col, 0.9);
    if (sleeves === 'none' && f === 'front' && y === 0 && (x <= 1 || x >= 6)) col = noisy(SK, x, y, 11, 8);
    if (o.collar && f === 'front' && y === 0 && x >= 2 && x <= 5) col = (x === 3 || x === 4) ? noisy(SK, x, y, 12, 8) : shade(o.shirt, 1.2);
    if (o.belt && y === 8 && f !== 'top' && f !== 'bottom') col = (f === 'front' && (x === 3 || x === 4)) ? [190, 170, 90] : o.belt;
    if (o.number && f === 'back' && y >= 2 && y <= 6) { const d = String(o.number % 100).padStart(2, '0'); const gx = x >= 1 && x <= 3 ? 0 : x >= 5 && x <= 7 ? 1 : -1; if (gx >= 0 && DIGITS[d[gx]][y - 2][x - (gx ? 5 : 1)] === '#') col = [26, 26, 28]; }
    if (o.number && f === 'front' && y === 2 && x >= 5 && x <= 6) col = [240, 240, 236]; // the name patch
    return col;
  });
  paint(c, 'jacket', (f, x, y, fw, fh) => (o.jacket ? o.jacket(f, x, y, fw, fh) : null));
  for (const [arm, sleeve, s] of [['rarm', 'rsleeve', 20], ['larm', 'lsleeve', 21]]) {
    paint(c, arm, (f, x, y, fw, fh) => {
      const covered = sleeves === 'long' ? 10 : sleeves === 'short' ? 4 : 0;
      let col = y < covered ? noisy(o.shirt, x, y, s, 12) : noisy(SK, x, y, s + 1, 8);
      if (o.gloves && y >= 10) col = noisy(o.gloves, x, y, s + 2, 8);
      if (o.tattoo && y >= covered && y < 10 && f === 'front' && hash(x, y, s + 3) < 0.35) col = o.tattoo;
      if (o.cuffs && y === 10 && f !== 'top' && f !== 'bottom') col = [150, 156, 166];
      return col;
    });
    paint(c, sleeve, (f, x, y, fw, fh) => (o.sleeve ? o.sleeve(f, x, y, fw, fh, arm) : null));
  }
  for (const [leg, pants, s] of [['rleg', 'rpants', 30], ['lleg', 'lpants', 31]]) {
    paint(c, leg, (f, x, y, fw, fh) => {
      let col = noisy(o.pants, x, y, s, 12);
      if (y >= 10) col = noisy(o.shoes || [30, 28, 26], x, y, s + 1, 6);
      if (o.stripe && f === (leg === 'rleg' ? 'right' : 'left') && y < 10) col = o.stripe;
      return col;
    });
    paint(c, pants, (f, x, y, fw, fh) => (o.pantsOver ? o.pantsOver(f, x, y, fw, fh) : null));
  }
  if (o.extra) o.extra(c);
  return c;
}
/** A cap on the hat layer: band at y 1, brim forward. */
const cap = (colour, band) => (f, x, y) => {
  if (f === 'top') return noisy(colour, x, y, 40, 10);
  if (f === 'bottom') return null;
  if (y === 0) return noisy(colour, x, y, 41, 10);
  if (y === 1) return band || shade(colour, 0.7);
  if (f === 'front' && y === 2) return shade(colour, 0.55); // the brim's shadow line
  return null;
};
const skins = {};
// ---- convicts: orange jumpsuits, three faces
skins.convict_0 = person({ skin: TONES.tan, hair: [52, 36, 24], hairStyle: 'short', shirt: ORANGE, shirt2: ORANGE2, sleeves: 'short', pants: ORANGE, shoes: [230, 230, 226], number: 101, stubble: true, seed: 1 });
skins.convict_1 = person({ skin: TONES.brown, hair: [20, 16, 14], hairStyle: 'buzz', shirt: ORANGE, shirt2: ORANGE2, sleeves: 'long', pants: ORANGE, shoes: [230, 230, 226], number: 102, seed: 2,
  tattoo: [40, 50, 80] });
skins.convict_2 = person({ skin: TONES.pale, hair: [196, 150, 80], hairStyle: 'slick', shirt: ORANGE, shirt2: ORANGE2, sleeves: 'short', pants: ORANGE, shoes: [230, 230, 226], number: 103, seed: 3,
  scar: true, eyes: [70, 110, 150] });
// ---- the brawler: jumpsuit tied at the waist, a white vest, tattooed arms, shaved head
skins.brawler = person({ skin: TONES.tan, hair: null, hairStyle: 'bald', beard: [40, 30, 24], shirt: [232, 230, 222], shirt2: ORANGE, sleeves: 'none', pants: ORANGE, shoes: [40, 38, 36],
  tattoo: [36, 50, 90], number: 104, seed: 4, cuffs: true,
  jacket: (f, x, y) => (y >= 8 && y <= 9 && f !== 'top' && f !== 'bottom') ? noisy(ORANGE2, x, y, 42, 14) : null });
// ---- the lifer: faded grey jumpsuit, white beard, an old axe-man
skins.lifer = person({ skin: TONES.pale, hair: [200, 198, 192], hairStyle: 'short', beard: [216, 214, 208], shirt: [120, 124, 120], shirt2: [96, 100, 96], sleeves: 'long', pants: [104, 108, 104],
  shoes: [50, 40, 32], number: 7, seed: 5, eyes: [90, 110, 120], tattoo: [30, 40, 70] });
// ---- the guards
const NAVY = [36, 52, 92], NAVY2 = [26, 36, 64];
const badge = (c, gold) => { const [u, v, w, h, d] = PARTS.body; c.set(u + d + 5, v + d + 2, gold); c.set(u + d + 6, v + d + 2, shade(gold, 0.7)); };
skins.guard = person({ skin: TONES.tan, hair: [40, 30, 24], hairStyle: 'short', shirt: [70, 96, 150], shirt2: [70, 96, 150], sleeves: 'short', pants: [28, 30, 36], shoes: [18, 18, 20],
  belt: [24, 22, 20], collar: true, seed: 6, hat: cap(NAVY), extra: c => badge(c, [212, 190, 90]) });
skins.riot = person({ skin: TONES.brown, hair: [20, 16, 14], hairStyle: 'buzz', shirt: [38, 40, 46], shirt2: [30, 32, 36], sleeves: 'long', pants: [34, 36, 40], shoes: [16, 16, 18],
  belt: [20, 20, 22], gloves: [24, 24, 26], seed: 7,
  hat: (f, x, y) => { // a riot helmet with a smoked visor
    if (f === 'bottom') return null;
    if (f === 'front') return y >= 2 && y <= 5 ? [60, 80, 100, 170] : y < 2 ? noisy([30, 32, 36], x, y, 43, 8) : null;
    return y <= 4 ? noisy([30, 32, 36], x, y, 44, 8) : null;
  },
  jacket: (f, x, y) => (f !== 'bottom' && y <= 8) ? (f === 'front' && y === 2 && x >= 2 && x <= 5 ? [220, 220, 220] : noisy([44, 46, 52], x, y, 45, 10)) : null, // the vest, "RIOT" bar
  sleeve: (f, x, y) => (y <= 3 && f !== 'bottom') ? noisy([44, 46, 52], x, y, 46, 10) : null, // shoulder pads
  pantsOver: (f, x, y) => (f === 'front' && y >= 4 && y <= 6) ? noisy([44, 46, 52], x, y, 47, 10) : null }); // knee pads
skins.marksman = person({ skin: TONES.pale, hair: [90, 60, 36], hairStyle: 'short', shirt: [64, 70, 64], shirt2: [56, 60, 56], sleeves: 'long', pants: [58, 62, 58], shoes: [30, 26, 22],
  belt: [40, 34, 26], gloves: [36, 34, 30], seed: 8, eyes: [80, 120, 90], hat: (f, x, y, fw, fh) => {
    const g = cap([40, 44, 40])(f, x, y, fw, fh);
    if (f === 'front' && y === 3 && x >= 1 && x <= 6) return x === 2 || x === 5 ? [200, 230, 120] : [30, 30, 30]; // shooting glasses
    return g;
  }, jacket: (f, x, y) => (f === 'front' && x === 7 - Math.floor(y * 0.6) && y < 11) ? [70, 50, 30] : null });
skins.captain = person({ skin: TONES.dark, hair: [26, 22, 20], hairStyle: 'buzz', beard: [30, 26, 24], shirt: NAVY, shirt2: NAVY2, sleeves: 'long', pants: [24, 26, 32], shoes: [14, 14, 16],
  belt: [20, 20, 22], collar: true, seed: 9, hat: cap(NAVY2, [212, 176, 70]),
  sleeve: (f, x, y) => (y === 1 && f !== 'top' && f !== 'bottom') ? [212, 176, 70] : null, // gold epaulette bars
  extra: c => { badge(c, [230, 200, 90]); const [u, v, w, h, d] = PARTS.body; for (let x = 1; x <= 2; x++) c.set(u + d + x, v + d + 2, [190, 40, 40]); } });
skins.warden = person({ skin: TONES.pale, hair: [150, 146, 140], hairStyle: 'slick', shirt: [92, 66, 46], shirt2: [80, 56, 38], sleeves: 'long', pants: [76, 54, 38], shoes: [30, 20, 14],
  seed: 10, eyes: [70, 80, 90],
  jacket: (f, x, y) => { // the suit jacket over a white shirt and a red tie
    if (f === 'front' && x >= 3 && x <= 4 && y <= 7) return y <= 1 ? [236, 236, 232] : [150, 30, 36];
    if (f === 'front' && (x === 2 || x === 5) && y <= 4) return [236, 236, 232];
    return null;
  },
  hat: (f, x, y) => (f === 'front' && y === 3 && x >= 1 && x <= 6) ? (x === 3 || x === 4 ? [30, 30, 30] : (x === 2 || x === 5) ? [180, 200, 220, 140] : [30, 30, 30]) : null }); // glasses
// ---- Ironjaw: a giant in a torn jumpsuit, a steel jaw, broken shackles
skins.ironjaw = person({ skin: [176, 128, 98], hair: [30, 24, 20], hairStyle: 'buzz', shirt: ORANGE, shirt2: ORANGE2, sleeves: 'none', pants: ORANGE2, shoes: [36, 32, 30],
  tattoo: [50, 30, 30], number: 1, seed: 11, cuffs: true, scar: true, eyes: [40, 30, 26],
  hat: (f, x, y) => { // the steel jaw, bolted at the cheeks
    if (f === 'front' && y >= 5) return y === 6 && x >= 2 && x <= 5 ? (x % 2 ? [220, 220, 220] : [60, 64, 70]) : noisy([150, 156, 166], x, y, 48, 18);
    if ((f === 'left' || f === 'right') && y >= 5 && x >= 4) return noisy([130, 136, 146], x, y, 49, 18);
    if ((f === 'left' || f === 'right') && y === 5 && x === 3) return [210, 214, 220];
    return null;
  },
  sleeve: (f, x, y) => (y >= 9 && y <= 10 && f !== 'top' && f !== 'bottom') ? noisy([110, 114, 122], x, y, 50, 20) : null, // shackles
  jacket: (f, x, y) => (f === 'front' && y >= 1 && hash(x, y, 51) < 0.12) ? [120, 54, 20] : null });
// ---- Livewire: a black rubber suit with yellow lightning stripes, white hair standing up, crackling cyan eyes
skins.livewire = person({ skin: TONES.pale, hair: [236, 240, 250], hairStyle: 'long', shirt: [26, 26, 30], shirt2: [22, 22, 26], sleeves: 'long', pants: [24, 24, 28], shoes: [230, 196, 40],
  gloves: [236, 200, 40], seed: 12, eyes: [120, 240, 255],
  hat: (f, x, y) => (f === 'top' || ((f === 'front' || f === 'left' || f === 'right' || f === 'back') && y === 0 && x % 2 === 0)) ? noisy([240, 244, 255], x, y, 52, 10) : null, // spiked hair
  jacket: (f, x, y) => { // the lightning stripe zig-zagging down the suit
    if ((f === 'front' || f === 'back') && x === [2, 3, 4, 5, 4, 3, 4, 5, 6, 5, 4, 3][y]) return [250, 220, 40];
    if (f === 'front' && y === 4 && x >= 2 && x <= 5) return [120, 240, 255]; // the battery pack light
    return null;
  },
  pantsOver: (f, x, y) => ((f === 'right' || f === 'left') && x === 1 && y < 10) ? [250, 220, 40] : null });
// ---- Mesmera: a white straitjacket she slipped, long violet-black hair, glowing eyes, a gem on her brow
skins.mesmera = person({ skin: [214, 186, 196], hair: [46, 20, 66], hairStyle: 'long', shirt: [232, 228, 236], shirt2: [212, 206, 220], sleeves: 'long', pants: [52, 30, 70], shoes: [30, 20, 40],
  seed: 13, eyes: [210, 120, 255], belt: [120, 100, 90],
  hat: (f, x, y) => {
    if (f === 'front' && y === 1 && (x === 3 || x === 4)) return [190, 80, 255]; // the third eye
    if ((f === 'left' || f === 'right' || f === 'back') && y >= 2) return noisy([46, 20, 66], x, y, 53, 14); // hair down past the shoulders
    return null;
  },
  jacket: (f, x, y) => (f !== 'top' && f !== 'bottom' && (y === 3 || y === 6) ) ? [120, 100, 90] : null, // the jacket's straps
  sleeve: (f, x, y) => (y >= 10 && f !== 'top' && f !== 'bottom') ? [232, 228, 236] : null, // the long sleeves, loose
  extra: c => { const [u, v, w, h, d] = PARTS.head; for (const x of [2, 5]) c.set(u + d + x, v + d + 4, [160, 80, 220]); } }); // violet glow under the eyes
// ---- Subject Zero: grey-blue skin, a containment harness and collar, tubes, red eyes, a barcode
skins.subject_zero = person({ skin: [150, 160, 172], hair: null, hairStyle: 'bald', shirt: [150, 160, 172], sleeves: 'none', pants: [40, 42, 48], shoes: [150, 160, 172],
  seed: 14, eyes: [255, 40, 30], cuffs: true,
  hat: (f, x, y) => {
    if (f === 'back' && y >= 3 && y <= 5 && x >= 1 && x <= 6) return x % 2 ? [20, 20, 24] : [230, 230, 230]; // the barcode
    if (f === 'front' && y === 3 && (x === 2 || x === 5)) return [255, 90, 60, 220];
    if ((f === 'top') && (x === 3 || x === 4)) return [80, 90, 100]; // a surgical seam
    return null;
  },
  jacket: (f, x, y) => { // the harness: an X of straps, a glowing core, the collar
    if (y === 0 && f !== 'bottom') return [70, 74, 82];
    if ((f === 'front' || f === 'back') && (x === Math.round(y * 0.6) || x === 7 - Math.round(y * 0.6)) && y <= 10) return [56, 60, 68];
    if (f === 'front' && y >= 4 && y <= 5 && x >= 3 && x <= 4) return [255, 70, 40];
    return null;
  },
  sleeve: (f, x, y) => (f === 'front' && x === 1 && y >= 2 && y <= 9) ? [180, 40, 40] : null, // tubes into the arms
  extra: c => { // veins on the arms
    for (const part of ['rarm', 'larm', 'body']) { const [u, v, w, h, d] = PARTS[part]; for (let i = 0; i < 3; i++) { let x = u + d + Math.floor(hash(i, u, 60) * w), y = v + d + 1; for (let k = 0; k < 6; k++) { c.set(x, y, [110, 120, 150]); y++; x += Math.round(hash(k, i, u) * 2 - 1); x = Math.max(u + d, Math.min(u + d + w - 1, x)); } } }
  } });
for (const [k, c] of Object.entries(skins)) write(path.join(T, `prison/${k}.png`), c.png());

// ---------------------------------------------------------------- loot
const lootDir = path.join(D, 'loot_table');
const item = (name, weight, min, max) => ({ type: 'minecraft:item', name, weight, ...(min ? { functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } }] } : {}) });
const pool = (min, max, entries) => ({ rolls: { type: 'minecraft:uniform', min, max }, entries });
const counted = (name, min, max) => ({ rolls: 1, entries: [item(name, 1, min, max)] });
const chance = (p, entries) => ({ rolls: 1, conditions: [{ condition: 'minecraft:random_chance', chance: p }], entries });
const chestT = pools => ({ type: 'minecraft:chest', pools });
json(path.join(lootDir, 'chests/prison_mess.json'), chestT([pool(3, 6, [
  item('minecraft:bread', 10, 2, 6), item('minecraft:baked_potato', 8, 2, 6), item('minecraft:cooked_beef', 6, 1, 4), item('minecraft:apple', 6, 1, 3),
  item('minecraft:mushroom_stew', 4), item('minecraft:sugar', 4, 1, 4), item('minecraft:bowl', 4, 1, 3), item('minecraft:iron_nugget', 3, 2, 6)])]));
json(path.join(lootDir, 'chests/prison_contraband.json'), chestT([pool(2, 5, [
  item('minecraft:emerald', 8, 1, 4), item('minecraft:gold_nugget', 8, 3, 9), item('minecraft:iron_nugget', 8, 3, 9), item('minecraft:paper', 6, 1, 4),
  item('minecraft:string', 6, 2, 5), item('minecraft:flint', 5, 1, 3), item('minecraft:iron_sword', 3), item('minecraft:tnt', 2, 1, 2),
  item('minecraft:diamond', 1), item('projecthero:security_keycard', 1), { type: 'minecraft:empty', weight: 6 }])]));
json(path.join(lootDir, 'chests/prison_armoury.json'), chestT([
  pool(3, 5, [item('minecraft:iron_ingot', 10, 2, 6), item('minecraft:arrow', 10, 6, 16), item('minecraft:crossbow', 4), item('minecraft:shield', 5),
    item('minecraft:iron_helmet', 3), item('minecraft:iron_chestplate', 2), item('minecraft:iron_leggings', 2), item('minecraft:iron_boots', 3),
    item('projecthero:vibranium_flashbang', 3, 1, 2), item('projecthero:vibranium_smoke_bomb', 3, 1, 2)]),
  chance(0.3, [item('projecthero:shock_baton', 1)])]));
json(path.join(lootDir, 'chests/prison_warden.json'), chestT([
  pool(3, 5, [item('minecraft:gold_ingot', 8, 2, 6), item('minecraft:emerald', 8, 3, 8), item('minecraft:diamond', 4, 1, 3), item('minecraft:book', 6, 1, 3),
    item('minecraft:writable_book', 3), item('minecraft:clock', 3), item('minecraft:experience_bottle', 5, 2, 6), item('projecthero:vibranium_shard', 4, 1, 3)]),
  chance(0.5, [item('projecthero:shock_baton', 1)])]));
json(path.join(lootDir, 'chests/prison_stash.json'), chestT([
  pool(4, 7, [item('minecraft:diamond', 6, 1, 3), item('minecraft:emerald', 8, 4, 10), item('minecraft:gold_ingot', 8, 3, 8), item('minecraft:ender_pearl', 5, 1, 3),
    item('minecraft:golden_apple', 4, 1, 2), item('minecraft:tnt', 4, 2, 4), item('minecraft:iron_pickaxe', 3), item('minecraft:map', 2),
    item('projecthero:vibranium_shard', 5, 2, 4), item('projecthero:vibranium_grapple', 2)]),
  chance(0.35, [item('minecraft:enchanted_golden_apple', 1)])]));
json(path.join(lootDir, 'chests/prison_evidence.json'), chestT([
  pool(4, 6, [item('projecthero:vibranium_shard', 8, 3, 6), item('minecraft:diamond', 8, 2, 5), item('minecraft:netherite_scrap', 3, 1, 2),
    item('minecraft:emerald', 8, 6, 14), item('minecraft:experience_bottle', 8, 4, 10), item('minecraft:totem_of_undying', 1),
    item('projecthero:vibranium_blade', 2), item('projecthero:hero_alloy_helmet', 2), item('projecthero:hero_alloy_chestplate', 1)]),
  pool(1, 1, [item('projecthero:shock_baton', 3), item('projecthero:warden_keycard', 1), item('minecraft:enchanted_golden_apple', 1)])]));
const locator = (tier, rarity, p) => chance(p, [{ type: 'minecraft:item', name: 'projecthero:locator', functions: [{ function: 'minecraft:set_components',
  components: { 'projecthero:locator_target': { tier }, 'projecthero:hero_rarity': rarity } }] }]);
const bossLoot = extra => ({ type: 'minecraft:entity', pools: [counted('projecthero:vibranium_shard', 3, 5), locator(4, 'epic', 0.25), counted('minecraft:experience_bottle', 4, 8), ...extra] });
json(path.join(lootDir, 'entities/ironjaw.json'), bossLoot([counted('minecraft:iron_ingot', 8, 14), counted('minecraft:iron_block', 1, 2)]));
json(path.join(lootDir, 'entities/livewire.json'), bossLoot([counted('minecraft:copper_ingot', 10, 18), counted('minecraft:redstone', 8, 16), chance(0.5, [item('projecthero:shock_baton', 1)])]));
json(path.join(lootDir, 'entities/mesmera.json'), bossLoot([counted('minecraft:amethyst_shard', 6, 12), counted('minecraft:ender_pearl', 2, 4)]));
json(path.join(lootDir, 'entities/subject_zero.json'), { type: 'minecraft:entity', pools: [counted('projecthero:vibranium_shard', 6, 10), locator(4, 'epic', 0.6),
  counted('minecraft:experience_bottle', 8, 14), counted('minecraft:diamond', 3, 6), chance(0.4, [item('minecraft:netherite_ingot', 1)])] });
json(path.join(lootDir, 'entities/escaped_convict.json'), { type: 'minecraft:entity', pools: [
  { rolls: 1, entries: [item('minecraft:iron_nugget', 1, 0, 3)] }, chance(0.08, [item('minecraft:emerald', 1)]), chance(0.05, [item('minecraft:bread', 1)])] });
json(path.join(lootDir, 'entities/rogue_guard.json'), { type: 'minecraft:entity', pools: [
  { rolls: 1, entries: [item('minecraft:iron_nugget', 1, 1, 4)] }, chance(0.25, [item('minecraft:arrow', 1, 2, 6)]), chance(0.06, [item('minecraft:emerald', 1)])] });

// ---------------------------------------------------------------- worldgen
json(path.join(D, 'tags/worldgen/biome/prison/supervillain_prison.json'), { replace: false, values: [
  'minecraft:ocean', 'minecraft:deep_ocean', 'minecraft:cold_ocean', 'minecraft:deep_cold_ocean', 'minecraft:lukewarm_ocean', 'minecraft:deep_lukewarm_ocean',
  'minecraft:stony_shore', 'minecraft:windswept_hills', 'minecraft:windswept_gravelly_hills', 'minecraft:windswept_forest'] });
json(path.join(D, 'worldgen/structure/supervillain_prison.json'), { type: 'projecthero:supervillain_prison', biomes: '#projecthero:prison/supervillain_prison',
  step: 'surface_structures', terrain_adaptation: 'none', spawn_overrides: {} });
json(path.join(D, 'worldgen/structure_set/supervillain_prison.json'), { structures: [{ structure: 'projecthero:supervillain_prison', weight: 1 }],
  placement: { type: 'minecraft:random_spread', salt: 1807871, spacing: 160, separation: 64, frequency: 0.9,
    exclusion_zone: { other_set: 'minecraft:ocean_monuments', chunk_count: 4 } } });
function tagAdd(file, ids) {
  const t = fs.existsSync(file) ? readJson(file) : { replace: false, values: [] };
  for (const id of ids) if (!t.values.includes(id)) t.values.push(id);
  json(file, t);
}
tagAdd(path.join(D, 'tags/worldgen/structure/locator/tier3.json'), ['projecthero:supervillain_prison']);
tagAdd(path.join(DM, 'tags/block/mineable/pickaxe.json'), ['projecthero:shock_floor', 'projecthero:rusted_grate']);
console.log('prison assets written:', Object.keys(skins).length, 'skins');
