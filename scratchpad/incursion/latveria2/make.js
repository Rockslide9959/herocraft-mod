// Makes Latveria. node make.js [--shots <names|all>] [--out <dir>] [--write] [--no castle,town,rooms]     pictures need MC=<folder with the game's assets>
'use strict';
const path = require('path'), arg = k => { const i = process.argv.indexOf('--' + k); return i < 0 ? null : process.argv[i + 1] || ''; }, skip = (arg('no') || '').split(',');
const C = require('./core.js'), L = require('./land.js'), Tr = require('./trees.js'), { A, P } = require('./places.js'), t0 = Date.now(), log = s => console.log(((Date.now() - t0) / 1000).toFixed(1) + ' s', s);
L.land(); log('land');
const G = {}, ygr = p => typeof p[1] === 'number' ? p : [p[0], C.groundAt(p[0] | 0, p[2] | 0) + 1 + +p[1], p[2]]; const opt = f => { try { return require(f); } catch (e) { if (e.code === 'MODULE_NOT_FOUND' && e.message.includes(f.slice(2))) return null; throw e; } };
for (const m of ['roads', 'castle', 'rooms', 'town', 'outer', 'detail', 'snow', 'light', 'wild', 'join']) { const f = skip.includes(m) ? null : opt('./' + m + '.js'); if (f) { f.build(G); log(m); } }
if (!skip.includes('detail')) require('./detail.js').scatter();
if (process.argv.includes('--check')) { require('./check.js').run(G); log('checked'); }
if (process.argv.includes('--write')) { require('./write.js').write(G); log('written'); }
Tr.stamp(); log('trees ' + Tr.list.length);
const want = arg('shots'); if (want) { const S = require('./shots.js'), l = Object.entries(S).filter(([k]) => want === 'all' || want.split(',').some(w => k.startsWith(w))).map(([k, o]) => ({ ...o, eye: ygr(o.eye), look: ygr(o.look), out: path.join(arg('out') || '.', k + '.png') })); require('./render.js').shots(process.env.MC, path.join(__dirname, '../../../src/main/resources'), l, +(process.env.THREADS || 8)).then(() => log('pictures')); }
void A; void P;
