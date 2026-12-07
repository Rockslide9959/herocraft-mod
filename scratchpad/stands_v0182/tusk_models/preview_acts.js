// node scratchpad/stands_v0182/tusk_models/preview_acts.js : blocky Acts 2 and 3 from four sides, and Acts 1-3 at their sizes in the world, into preview_blocky/. Writes nothing to the game.
const L = require('./lib.js'), out = __dirname + '/preview_blocky/', A = [1, 2, 3].map(n => require('./act' + n + '_blocky.js')());
const four = (f, m, s, y) => L.preview(out + f, 1800, 1500, [[0, 0], [35, 8], [90, 0], [180, 0]].map(([yaw, pitch], i) => ({ m, yaw, pitch, x: 450 + (i & 1) * 900, y: y + (i >> 1) * 750, s })));
four('act2.png', A[1], 15.5, 640); four('act3.png', A[2], 12.5, 720);
const k = [0.375 / 45.44, 0.5625 / 44.09, 0.75 / 55.83].map(v => v * 1250); // the same pixels to the block
L.preview(out + 'acts.png', 2000, 1050, [{ m: A[0], yaw: 20, pitch: 5, x: 300, y: 940, s: k[0] }, { m: A[1], yaw: 20, pitch: 5, x: 880, y: 940, s: k[1] }, { m: A[2], yaw: 20, pitch: 5, x: 1560, y: 1000, s: k[2] }]);
console.log(A.map(m => m.count() + ' quads, atlas ' + m.used + '/' + m.tex).join('; '));
// all four, drawn about the same height to compare the style (not their sizes in the world)
const G = require('./act4.js')(); L.preview(out + 'four_acts.png', 2400, 800, [[A[0], 14.5, 300, 655], [A[1], 14.5, 900, 675], [A[2], 12.2, 1500, 745], [G, 25, 2100, 735]].map(([m, s, x, y]) => ({ m, s, x, y, yaw: 20, pitch: 5 })));
