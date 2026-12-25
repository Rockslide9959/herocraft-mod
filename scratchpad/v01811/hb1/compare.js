// node compare.js dir out.png : dir holds old0..5.png, new.png (6 tiles of 420 in a row), two0..5.png
'use strict';
const L = require('../../lib_concept_models.js'), pk = require('../../pngkit.js'), [dir, out] = process.argv.slice(2), S = 420, cv = new L.Canvas(S * 6, (S + 44) * 3, [20, 22, 28]);
const rows = [['HULKBUSTER 1 NOW: THIN PLATES, 5.6 S', i => pk.decode(dir + '/old' + i + '.png')], ['HULKBUSTER 1 NEW IDEA: THE POD BUILDS IT ONTO YOU, 7.5 S', null], ['HULKBUSTER 2: BIG PARTS FLY IN BY THEMSELVES, 10 S', i => pk.decode(dir + '/two' + i + '.png')]];
rows.forEach(([n, f], r) => { const y = r * (S + 44); cv.text(n, 12, y + 13, 3, [245, 240, 225]); if (f) for (let i = 0; i < 6; i++) cv.blit(f(i).px, S, S, i * S, y + 44); else { const q = pk.decode(dir + '/new.png'); cv.blit(q.px, q.w, q.h, 0, y + 44); } }); cv.save(out); console.log(out);
