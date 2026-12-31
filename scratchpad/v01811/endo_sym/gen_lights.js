// The Mk XVIII's light mask, by the approved preview's own rule for what is a lamp (endo_sym/endo3.js, lamp()): eyes, ears, back, chest sides,
// elbows, knees and boots too, not only the reactor and the palms. node gen_lights.js <ffmpeg>
const { execFileSync } = require('child_process'), path = require('path'), dir = path.join(__dirname, '../../../src/main/resources/assets/projecthero/textures/armor/');
const read = f => execFileSync(process.argv[2], ['-v', 'error', '-i', f, '-f', 'rawvideo', '-pix_fmt', 'rgba', '-']);
const a = read(dir + 'mark_18.png'), old = read(dir + 'mark_18_glowmask.png'), out = Buffer.alloc(a.length); let n = 0;
for (let i = 0; i < a.length; i += 4) {
  const [r, g, b, al] = a.subarray(i, i + 4);
  if (al >= 100 && b > 235 && b - r > 18 && g > 225) { out.set([r, g, b, 255], i); n++; }
  else if (old[i + 3] >= 100) out.set(old.subarray(i, i + 4), i);
}
execFileSync(process.argv[2], ['-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgba', '-s', '64x64', '-i', '-', '-frames:v', '1', dir + 'mark_18_glowmask.png'], { input: out });
console.log(n + ' lamps');
