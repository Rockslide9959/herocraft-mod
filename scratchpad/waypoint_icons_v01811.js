// v0.18.11: src/main/resources/assets/projecthero/textures/gui/waypoint_icons.png, 16 icons of 9 x 9 in the order of SoftMark.Icon.
// '#' white (tinted in game), '+' light grey, 'o' a dark hole; a dark outline is added round everything.
const fs = require('fs'), zlib = require('zlib');
const I = {
OWN:['...#...','..###..','.##o##.','##ooo##','.##o##.','..###..','...#...'],
SPAWN:['...#...','..###..','.#####.','#######','.##o##.','.##o##.','.##o##.'],
DEATH:['.#####.','#######','#oo#oo#','#oo#oo#','###o###','.#####.','.#o#o#.'],
PLACE:['..###..','.#####.','.##o##.','.#####.','..###..','..###..','...#...'],
BOMB:['....##.','...#...','..###..','.#####.','.#+###.','.#####.','..###..'],
CAPTIVE:['.##.##.','.##.##.','..o.o..','#######','#o#o#o#','#######','.......'],
VILLAIN:['#.....#','##.#.##','#######','#o###o#','#oo#oo#','.#####.','..#.#..'],
CROOK:['..###..','.#####.','#######','ooooooo','.#o#o#.','.#####.','..###..'],
INJURED:['..###..','..###..','#######','#######','#######','..###..','..###..'],
FIRE:['...#...','..##...','..###..','.####.#','#######','##o+###','.#ooo#.'],
CAR:['.......','..####.','.#oo#o#','#######','#######','.#o.#o.','.......'],
BASE:['#######','#ooooo#','#o###o#','#o#o#o#','#o###o#','#ooooo#','#######'],
PARCEL:['.......','###o###','###o###','ooooooo','###o###','###o###','.......'],
CLUE:['.###...','#ooo#..','#ooo#..','#ooo#..','.####..','....##.','.....##'],
DEFEND:['#######','#######','###o###','#ooooo#','.##o##.','.#####.','...#...'],
TRAIN:['.#####.','#ooooo#','#ooooo#','#######','#o###o#','#######','.#...#.'],
};
const names = Object.keys(I), W = 9 * names.length, H = 9, px = Buffer.alloc(W * H * 4);
names.forEach((n, k) => {
  const at = (x, y) => (I[n][y - 1] || '')[x - 1] || '.';
  for (let y = 0; y < 9; y++) for (let x = 0; x < 9; x++) {
    let c = at(x, y), v = null;
    if (c === '#') v = [255, 255, 255, 255]; else if (c === '+') v = [150, 150, 150, 255]; else if (c === 'o') v = [16, 18, 22, 235];
    else for (const [a, b] of [[1,0],[-1,0],[0,1],[0,-1]]) if (at(x + a, y + b) !== '.' && x + a >= 1 && y + b >= 1) v = [16, 18, 22, 200];
    if (v) px.set(v, (y * W + k * 9 + x) * 4);
  }
});
const crcT = [...Array(256)].map((_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xEDB88320 ^ n >>> 1 : n >>> 1; return n >>> 0; });
const crc = b => { let c = ~0; for (const v of b) c = crcT[(c ^ v) & 255] ^ c >>> 8; return ~c >>> 0; };
const chunk = (t, d) => { const l = Buffer.alloc(4), e = Buffer.alloc(4), b = Buffer.concat([Buffer.from(t), d]); l.writeUInt32BE(d.length); e.writeUInt32BE(crc(b)); return Buffer.concat([l, b, e]); };
function png(w, h, p) { const hd = Buffer.alloc(13); hd.writeUInt32BE(w, 0); hd.writeUInt32BE(h, 4); hd[8] = 8; hd[9] = 6;
  const raw = Buffer.alloc((w * 4 + 1) * h); for (let y = 0; y < h; y++) p.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4);
  return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]), chunk('IHDR', hd), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]); }
fs.writeFileSync('src/main/resources/assets/projecthero/textures/gui/waypoint_icons.png', png(W, H, px));
if (process.argv[2]) { const s = 8, q = Buffer.alloc(W * H * s * s * 4); for (let y = 0; y < H * s; y++) for (let x = 0; x < W * s; x++) { const o = ((y / s | 0) * W + (x / s | 0)) * 4, a = px[o + 3] / 255, t = (y * W * s + x) * 4; for (let c = 0; c < 3; c++) q[t + c] = px[o + c] * a + 110 * (1 - a); q[t + 3] = 255; } fs.writeFileSync(process.argv[2], png(W * s, H * s, q)); }
