// v0.18.11: Doom's last stage: his mask is cracked open. doom.png -> doom_unmasked.png and the cracks alone, full-bright (doom_unmasked_glow.png).
const P = require('./pnglib.js'), T = require('path').join(__dirname, '../../src/main/resources/assets/projecthero/textures/entity/incursion/');
const i = P.read(T + 'doom.png'), g = Buffer.alloc(i.W * i.H * 4), at = (x, y) => (y * i.W + x) * 4, set = (x, y, c) => i.px.set([...c, 255], at(x, y)), clear = (x, y) => i.px.set([0, 0, 0, 0], at(x, y));
// a plate has broken off over his left eye and cheek: scarred skin under it
for (const [x, y, c] of [[12, 11, [74, 34, 30]], [13, 11, [126, 60, 50]], [14, 11, [104, 46, 40]], [12, 12, [58, 26, 24]], [13, 12, [150, 255, 130]], [14, 12, [214, 226, 214]], [12, 13, [92, 42, 36]], [13, 13, [140, 72, 58]], [14, 13, [118, 56, 46]], [13, 14, [96, 44, 38]]]) { set(x, y, c); clear(x + 32, y); }
// the cracks
for (const [x, y, l] of [[43, 10, 1], [44, 10, 0], [43, 11, 1], [42, 11, 1], [43, 13, 1], [42, 13, 0], [42, 14, 1], [41, 13, 1], [44, 15, 1], [43, 15, 0]]) { const c = l ? [70, 255, 90] : [18, 20, 20]; set(x, y, c); if (l) g.set([70, 255, 90, 255], at(x, y)); }
g.set([120, 255, 120, 255], at(13, 12)); g.set([90, 255, 100, 255], at(10, 12));
P.write(T + 'doom_unmasked.png', i.W, i.H, i.px); P.write(T + 'doom_unmasked_glow.png', i.W, i.H, g);
