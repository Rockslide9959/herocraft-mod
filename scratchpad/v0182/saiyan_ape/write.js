// node write.js : writes geo, textures, glowmasks and animations into the mod. node write.js <dir> also draws clip sheets.
'use strict';
const fs = require('fs'), path = require('path'); const L = require('./lib.js'); const { build } = require('./ape.js'); const { shader } = require('./paint.js'); const { clips } = require('./anims.js');
const AS = path.join(__dirname, '../../../src/main/resources/assets/projecthero');
const M = build(); M.paint(shader('brown')); const C = clips(M); const D = path.join(AS, 'textures/entity/saiyan'); fs.mkdirSync(D, { recursive: true });
fs.writeFileSync(path.join(AS, 'geo/great_ape.geo.json'), JSON.stringify(M.geoJson('geometry.great_ape')) + '\n');
fs.writeFileSync(path.join(AS, 'animations/great_ape.animation.json'), JSON.stringify(C.json) + '\n');
const save = (m, n) => { fs.writeFileSync(path.join(D, n + '.png'), L.encodePng(m.TW, m.TH, m.tex)); fs.writeFileSync(path.join(D, n + '_glowmask.png'), L.encodePng(m.TW, m.TH, m.glow)); };
save(M, 'great_ape'); const N = build(); N.paint(shader('gold')); save(N, 'golden_great_ape');
console.log('rest height px', M.restHeightPx);
const out = process.argv[2];
if (out) { const only = (process.argv[3] || Object.keys(C.frames).join()).split(',');
	for (const n of only) { const fr = C.frames[n]; L.sheet(path.join(out, `clip_${n}.png`), n, '', fr.slice(0, 8).map(f => ({ label: 't' + f.t, cam: { yaw: 48, pitch: 6 }, items: [{ model: M, pose: f.pose, root: f.root, hide: c => /gold_mane|back_fur|shoulder_fur/.test(c.bone) }] })), { panelH: 420, minW: 1200, maxW: 2400, ss: 1, bloom: 0.2, minPanelW: 200 }); } }
