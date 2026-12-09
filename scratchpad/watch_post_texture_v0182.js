// v0.18.2: Village Watch Post board texture (16x16, vanilla-style spruce board with a gold watch badge).
// node scratchpad/watch_post_texture_v0182.js
const path = require('path');
const png = require('./pnglib.js');
const W = 16, H = 16, px = Buffer.alloc(W * H * 4);
const set = (x, y, c) => { const i = (y * W + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = 255; };
const wood = [[114, 84, 48], [104, 76, 43], [122, 90, 52], [96, 70, 40]];
const dark = [70, 50, 28], rim = [58, 41, 22];
let seed = 7; const rnd = () => (seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff;
for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
  let c = wood[Math.floor(rnd() * wood.length)];
  if (y % 4 === 3) c = dark;                       // plank seams
  if ((x + y * 3) % 7 === 0 && y % 4 !== 3) c = wood[3]; // grain flecks
  set(x, y, c);
}
// rim around the board face area (model uv 3..13 x 5..10)
for (let x = 3; x < 13; x++) { set(x, 5, rim); set(x, 9, rim); }
for (let y = 5; y < 10; y++) { set(3, y, rim); set(12, y, rim); }
for (let x = 4; x < 12; x++) for (let y = 6; y < 9; y++) set(x, y, (x + y) % 3 ? [126, 94, 55] : [118, 87, 50]);
// gold badge (a small star) in the middle of the face
const gold = [250, 210, 70], goldD = [196, 150, 30], goldL = [255, 240, 150];
[[7, 6, goldL], [8, 6, gold], [6, 7, gold], [7, 7, gold], [8, 7, gold], [9, 7, goldD], [7, 8, goldD], [8, 8, goldD]].forEach(([x, y, c]) => set(x, y, c));
// iron nails at the board corners
[[4, 6], [11, 6], [4, 8], [11, 8]].forEach(([x, y]) => set(x, y, [160, 160, 165]));
const out = path.join(__dirname, '..', 'src/main/resources/assets/projecthero/textures/block/village_watch_post_board.png');
png.write(out, W, H, px);
console.log('wrote', out);
