// prints every face of a 64x64 skin as letters, one letter per colour
const PNG = require('../pnglib.js');
const s = PNG.read(process.argv[2]); const pal = new Map(); const L = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789';
const g = (x, y) => { const i = (y * 64 + x) * 4; if (!s.px[i + 3]) return '.'; const h = [0, 1, 2, 3].map(k => s.px[i + k].toString(16).padStart(2, '0')).join(''); if (!pal.has(h)) pal.set(h, L[pal.size] || '?'); return pal.get(h); };
const cubes = { head: [0, 0, 8, 8, 8], hat: [32, 0, 8, 8, 8], body: [16, 16, 8, 12, 4], jacket: [16, 32, 8, 12, 4], rarm: [40, 16, 4, 12, 4], rsleeve: [40, 32, 4, 12, 4], larm: [32, 48, 4, 12, 4], lsleeve: [48, 48, 4, 12, 4], rleg: [0, 16, 4, 12, 4], rpants: [0, 32, 4, 12, 4], lleg: [16, 48, 4, 12, 4], lpants: [0, 48, 4, 12, 4] };
for (const [n, [u, v, w, h, d]] of Object.entries(cubes)) {
  const row = (x, y, l) => { let r = ''; for (let i = 0; i < l; i++) r += g(x + i, y); return r; };
  console.log('== ' + n + '  top | bottom'); for (let y = 0; y < d; y++) console.log(row(u + d, v + y, w) + ' | ' + row(u + d + w, v + y, w));
  console.log('   right | front | left | back'); for (let y = 0; y < h; y++) { const Y = v + d + y; console.log(String(Y).padStart(2) + ' ' + row(u, Y, d) + ' | ' + row(u + d, Y, w) + ' | ' + row(u + d + w, Y, d) + ' | ' + row(u + 2 * d + w, Y, w)); }
}
console.log([...pal].map(([h, l]) => l + '=' + h).join(' '));
