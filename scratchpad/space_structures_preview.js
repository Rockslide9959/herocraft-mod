// v0.17.7 space phase 2: quick isometric previews of the structure templates (a sanity check before filming in game).
// node scratchpad/space_structures_preview.js <out dir> [cutY]   -> <id>_iso.png (and <id>_cut.png sliced at cutY above ground)
'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const PNG = require('./pnglib.js');

function readNbt(file) {
  const b = zlib.gunzipSync(fs.readFileSync(file));
  let p = 0;
  const u8 = () => b[p++], i16 = () => { const v = b.readInt16BE(p); p += 2; return v; }, i32 = () => { const v = b.readInt32BE(p); p += 4; return v; };
  const str = () => { const n = b.readUInt16BE(p); p += 2; const s = b.toString('utf8', p, p + n); p += n; return s; };
  function val(t) {
    switch (t) {
      case 1: return (u8() << 24) >> 24; case 2: return i16(); case 3: return i32(); case 4: { const v = b.readBigInt64BE(p); p += 8; return v; }
      case 5: { const v = b.readFloatBE(p); p += 4; return v; } case 6: { const v = b.readDoubleBE(p); p += 8; return v; }
      case 8: return str();
      case 9: { const et = u8(), n = i32(); const a = []; for (let i = 0; i < n; i++) a.push(val(et)); return a; }
      case 10: { const o = {}; for (;;) { const tt = u8(); if (tt === 0) break; const k = str(); o[k] = val(tt); } return o; }
      case 11: { const n = i32(); const a = []; for (let i = 0; i < n; i++) a.push(i32()); return a; }
      default: throw new Error('tag ' + t);
    }
  }
  u8(); str();
  return val(10);
}

const COL = [
  [/regolith/, '#b4b3ac'], [/polished_moon_rock/, '#9a9b9f'], [/moon_rock/, '#7a7b80'], [/helium3/, '#5fd2e8'],
  [/martian_sand/, '#cf6d3c'], [/polished_martian_rock/, '#b85d3a'], [/martian_rock/, '#954126'], [/ares_crystal/, '#ff3b3b'],
  [/asteroid_rock/, '#423b36'], [/meteoric/, '#9aa0ab'], [/stardust/, '#ffe680'], [/marker/, '#ff00ff'],
  [/white_concrete/, '#e9ecec'], [/light_gray_concrete/, '#8e8e86'], [/yellow_concrete/, '#f1af15'], [/black_concrete/, '#141519'],
  [/light_blue_concrete/, '#3aafd9'], [/red_concrete/, '#a02722'], [/light_blue_stained/, '#7fc8ff'], [/light_gray_stained/, '#c0c0c0'],
  [/purple_stained/, '#9b4fd6'], [/red_stained/, '#c23030'], [/glass/, '#d8f0ff'], [/sea_lantern|glowstone|shroomlight|end_rod|lantern/, '#fff2c0'],
  [/iron/, '#d8d8d8'], [/copper/, '#c46c4a'], [/quartz/, '#ece6df'], [/deepslate/, '#3c3c40'], [/prismarine_bricks/, '#5fa89a'],
  [/dark_prismarine/, '#335c4f'], [/prismarine/, '#6aa6a0'], [/amethyst/, '#9a5cc6'], [/crying_obsidian|obsidian/, '#200a3a'],
  [/spruce|dark_oak/, '#6b4a2a'], [/blackstone/, '#2c252b'], [/tuff/, '#6c6d66'], [/basalt/, '#4b4b50'], [/gold/, '#f5d340'],
  [/red_terracotta/, '#8f3d2e'], [/orange_terracotta/, '#a1531d'], [/terracotta/, '#985e43'], [/red_sandstone|red_glazed/, '#b8622b'],
  [/snow/, '#f4fbff'], [/smooth_stone/, '#9e9e9e'], [/bed|banner|wool/, '#b02e26'], [/chest|barrel|lectern|table|pot/, '#8f6a3a'],
  [/warped/, '#167e86'], [/smooth_basalt/, '#48484e'], [/andesite/, '#88888a'], [/cobweb/, '#eeeeee'], [/ladder|fence|campfire/, '#7a5a30'],
];
function colour(name) { for (const [re, c] of COL) if (re.test(name)) return [parseInt(c.slice(1, 3), 16), parseInt(c.slice(3, 5), 16), parseInt(c.slice(5, 7), 16)]; return [200, 0, 200]; }

function render(file, out, cutAbove) {
  const tpl = readNbt(file);
  const [SX, SY, SZ] = tpl.size;
  const pal = tpl.palette.map(p => p.Name);
  const cells = [];
  for (const bl of tpl.blocks) {
    const name = pal[bl.state];
    if (name === 'minecraft:air') continue;
    const [x, y, z] = bl.pos;
    if (cutAbove !== undefined && y > cutAbove) continue;
    cells.push([x, y, z, colour(name), /glass/.test(name)]);
  }
  const S = 4; // pixels per block edge
  const W = (SX + SZ) * S * 1 + 8, H = (SX + SZ) * S / 2 + SY * S + 8;
  const px = Buffer.alloc(W * H * 4);
  for (let i = 0; i < W * H; i++) { px[i * 4] = 18; px[i * 4 + 1] = 18; px[i * 4 + 2] = 24; px[i * 4 + 3] = 255; }
  const put = (x, y, c, a = 1) => { if (x < 0 || y < 0 || x >= W || y >= H) return; const i = (y * W + x) * 4; px[i] = px[i] * (1 - a) + c[0] * a; px[i + 1] = px[i + 1] * (1 - a) + c[1] * a; px[i + 2] = px[i + 2] * (1 - a) + c[2] * a; };
  cells.sort((a, b) => (a[0] + a[2] + a[1] * 0.001) - (b[0] + b[2] + b[1] * 0.001) || a[1] - b[1]);
  const ox = SZ * S + 4, oy = SY * S + 4;
  for (const [x, y, z, c, glass] of cells) {
    const sx = ox + (x - z) * S, sy = oy + (x + z) * S / 2 - y * S;
    const a = glass ? 0.45 : 1;
    const top = c, left = c.map(v => v * 0.7), right = c.map(v => v * 0.55);
    for (let i = 0; i < 2 * S; i++) for (let j = 0; j < S; j++) { // top rhombus
      const dx = Math.abs(i - S + 0.5) / S, dy = Math.abs(j - S / 2 + 0.5) / (S / 2);
      if (dx + dy <= 1) put(sx - S + i, sy - S / 2 + j, top, a);
    }
    for (let i = 0; i < S; i++) for (let j = 0; j < S; j++) { put(sx - S + i, sy + j + Math.floor(i / 2), left, a); put(sx + i, sy + j + Math.floor((S - 1 - i) / 2), right, a); }
  }
  PNG.write(out, W, H, px);
}

const outDir = process.argv[2] || '.';
const cut = process.argv[3] !== undefined ? Number(process.argv[3]) : undefined;
fs.mkdirSync(outDir, { recursive: true });
const dir = path.join(__dirname, '..', 'src', 'main', 'resources', 'data', 'projecthero', 'structure', 'space');
const GROUND = { lunar_base: 4, martian_ruins: 16, crashed_ship: 9, pirate_outpost: 21 };
for (const f of fs.readdirSync(dir).filter(f => f.endsWith('.nbt'))) {
  const id = f.replace('.nbt', '');
  render(path.join(dir, f), path.join(outDir, id + '_iso.png'));
  render(path.join(dir, f), path.join(outDir, id + '_cut.png'), GROUND[id] + (cut === undefined ? 2 : cut));
  console.log('rendered', id);
}
