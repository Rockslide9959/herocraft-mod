// quick contact sheet while modelling: node look.js <file> <out.png> [cx cy cz dist]
const { shot, orbit, player, encodePng, L } = require('./kit.js'); const fs = require('fs');
const M = require('./' + process.argv[2]); console.log(M.name, JSON.stringify(M.report), M.TW + 'x' + M.TH);
const b = M.bounds(M.world(M.open)); console.log('open bounds blocks', b.lo.map(v => (v / 4).toFixed(1)), b.hi.map(v => (v / 4).toFixed(1)));
const at = M.lookAt || [0, 12, 0], d = M.lookDist || 62, w = 700, h = 620, cv = new L.Canvas(w * 3, h * 2);
[[M.open, 0, 4], [M.open, 38, 8], [M.open, 90, 6], [M.closed, 0, 4], [M.closed, -38, 8], [M.closed, 150, 22]].forEach(([p, y, e], i) => cv.blit(shot({ W: w, H: h, ss: 2, fov: 30, items: [{ model: M, pose: p, pos: [0, 0, 0] }, ...(M.prop ? [{ model: M.prop, pos: [0, 0, 0] }] : []), { model: player, pos: M.manAt || [8, 0, -12] }], ...orbit(at, y, e, d) }), w, h, (i % 3) * w, (i > 2 ? 1 : 0) * h));
cv.save(process.argv[3]);
