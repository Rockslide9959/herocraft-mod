// v0.18.11: Heliodor's mask eyes (black at rest), alone and scarlet: the full-bright layer while she casts.
const P = require('./pnglib.js'), T = require('path').join(__dirname, '../../src/main/resources/assets/projecthero/textures/entity/incursion/');
const i = P.read(T + 'heliodor.png'), o = Buffer.alloc(i.W * i.H * 4); let rows = '';
for (let y = 18; y < 32; y++) { for (let x = 14; x < 34; x++) { const k = (y * i.W + x) * 4, l = i.px[k + 3] ? (i.px[k] + i.px[k + 1] + i.px[k + 2]) / 3 : 255, eye = y >= 22 && y <= 26 && x >= 17 && x <= 30 && l < 34; rows += eye ? '#' : l < 34 ? 'o' : l < 90 ? '-' : '.'; if (eye) o.set([255, 38, 46, 255], k); } rows += ' ' + y + '\n'; }
console.log(rows); P.write(T + 'heliodor_glow.png', i.W, i.H, o);
