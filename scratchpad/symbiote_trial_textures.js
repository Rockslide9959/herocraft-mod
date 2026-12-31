// v0.18.11: the living goo the Symbiote's mind trial is built of (original art, drawn from periodic noise). node scratchpad/symbiote_trial_textures.js
const fs = require('fs'), zlib = require('zlib'), path = require('path');
const T = path.join(__dirname, '..', 'src/main/resources/assets/projecthero/textures');
const crcT = new Uint32Array(256); for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; crcT[n] = c >>> 0; }
const crc = b => { let c = 0xffffffff; for (const x of b) c = crcT[(c ^ x) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (t, d) => { const l = Buffer.alloc(4); l.writeUInt32BE(d.length); const td = Buffer.concat([Buffer.from(t), d]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(td)); return Buffer.concat([l, td, c]); };
function png(file, W, H, f) {
  const raw = Buffer.alloc((W * 4 + 1) * H);
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { const c = f(x, y); for (let k = 0; k < 4; k++) raw[y * (W * 4 + 1) + 1 + x * 4 + k] = Math.max(0, Math.min(255, Math.round(c[k]))); }
  const h = Buffer.alloc(13); h.writeUInt32BE(W, 0); h.writeUInt32BE(H, 4); h[8] = 8; h[9] = 6;
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', h), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]));
  console.log('wrote', path.relative(T, file));
}
const S = 32, F = 12, P = Math.PI * 2;
// tileable in x, y and time
const flow = (x, y, t) => {
  const u = x / S * P, v = y / S * P, w = t / F * P;
  const a = Math.sin(u + 1.3 * Math.sin(v + w) + 0.6 * Math.cos(2 * v - w)), b = Math.cos(v + 1.2 * Math.sin(u * 2 - w) + 0.4 * Math.sin(3 * u + w));
  return (Math.sin(2 * a + b * 1.7 + w) + Math.cos(u * 2 + 2 * b)) / 2;
};
const goo = (x, y, t) => {
  const h = flow(x, y, t), dx = flow(x + 1, y, t) - flow(x - 1, y, t), dy = flow(x, y + 1, t) - flow(x, y - 1, t);
  const lit = Math.max(0, -dx * 1.1 - dy * 1.6), shine = Math.pow(Math.min(1, lit * 1.5), 3);
  return [16 + h * 5 + lit * 22 + shine * 58, 13 + h * 4 + lit * 19 + shine * 54, 24 + h * 7 + lit * 34 + shine * 78, 255];
};
png(T + '/block/living_symbiote.png', S, S * F, (x, y) => goo(x, y % S, Math.floor(y / S)));
png(T + '/block/living_symbiote_vein.png', S, S * F, (x, y) => {
  const t = Math.floor(y / S); y %= S;
  const c = goo(x, y, t), u = x / S * P, v = y / S * P;
  const l1 = Math.abs(Math.sin(v / 1 + 0.9 * Math.sin(u) + 0.35 * Math.sin(3 * u))), l2 = Math.abs(Math.sin(u + 0.8 * Math.sin(v * 2) + 0.3 * Math.cos(3 * v + 1)));
  const d = Math.min(l1, l2 * 1.25), beat = 0.78 + 0.22 * Math.sin(t / F * P + u);
  const core = Math.max(0, 1 - d / 0.11) * beat, halo = Math.max(0, 1 - d / 0.42) * beat;
  return [c[0] + halo * 58 + core * 150, c[1] + halo * 18 + core * 70, c[2] + halo * 96 + core * 190, 255];
});
// goo that creeps over a player skin (transparent where it has not reached), six stages: the body left behind, and the dark copy
for (let k = 0; k < 6; k++) png(T + '/entity/symbiote_trial_creep_' + k + '.png', 128, 128, (X, Y) => {
  const x = X / 2, y = Y / 2;
  const n = Math.sin(x * 0.9 + 2 * Math.sin(y * 0.55)) + Math.sin(y * 1.1 + 1.7 * Math.sin(x * 0.7 + 1)) + 0.7 * Math.sin((x + y) * 0.63);
  const edge = 1.75 - k * 0.42, c = goo(X % S, Y % S, 0), rim = n - edge < 0.22 ? 1.5 : 1;
  return [c[0] * rim, c[1] * rim, c[2] * rim, n > edge ? 255 : 0];
});
// the dark copy's eyes, on the face of a 64 x 64 skin (drawn at 256): long, torn, slanting up
png(T + '/entity/symbiote_trial_eyes.png', 256, 256, (X, Y) => {
  const x = X / 4 - 12, y = Y / 4 - 11.6, m = Math.abs(x); // from the middle of the face
  if (X < 32 || X >= 64 || Y < 32 || Y >= 64) return [0, 0, 0, 255];
  const u = (m - 0.5) / 3.2; // 0 at the nose, 1 at the temple
  if (u < 0 || u > 1) return [0, 0, 0, 255];
  const mid = 0.75 - u * 1.55, half = 0.95 * Math.pow(Math.sin(Math.PI * Math.min(1, 0.14 + u * 0.8)), 0.8) + 0.16 * Math.sin(u * 23);
  return Math.abs(y - mid) < half ? [238, 236, 255, 255] : [0, 0, 0, 255];
});
