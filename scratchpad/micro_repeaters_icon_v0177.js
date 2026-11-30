// v0.17.7: the Subdermal Micro-Repeaters item icon (16x16): a forearm with three glowing implants under the skin.
const PNG = require('./pnglib.js');
const path = require('path');
const W = 16, H = 16, px = Buffer.alloc(W * H * 4);
function set(x, y, c) { if (x < 0 || y < 0 || x >= W || y >= H) return; const i = (y * W + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = c[3] ?? 255; }
const skinD = [150, 98, 70], skin = [196, 136, 100], skinL = [222, 170, 132], out = [70, 40, 30];
// forearm: a diagonal band from bottom-left to top-right, 5 px thick
for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
  const d = (x - (15 - y)); // 0 on the diagonal
  if (d >= -3 && d <= 2) set(x, y, d === -3 ? skinL : d === 2 ? skinD : skin);
  else if (d === -4 || d === 3) set(x, y, out);
}
// three implants along the arm: a gunmetal chip with a cyan core and a faint glow
const chip = [90, 96, 108], chipL = [150, 158, 170], core = [120, 240, 255], glow = [170, 230, 240];
for (const [cx, cy] of [[4, 11], [7, 8], [10, 5]]) {
  set(cx - 1, cy, chip); set(cx + 1, cy, chip); set(cx, cy - 1, chipL); set(cx, cy + 1, chip);
  set(cx, cy, core);
  set(cx - 1, cy - 1, glow); set(cx + 1, cy + 1, skinD);
}
// a red-gold wrist band at the hand end
for (const [x, y] of [[12, 1], [13, 2], [14, 3], [11, 2], [12, 3], [13, 4]]) set(x, y, [160, 30, 30]);
for (const [x, y] of [[11, 1], [14, 4]]) set(x, y, [220, 170, 60]);
PNG.write(path.join(__dirname, '../src/main/resources/assets/projecthero/textures/item/micro_repeaters.png'), W, H, px);
console.log('ok');
