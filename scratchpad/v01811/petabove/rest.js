// node scratchpad/v01811/petabove/rest.js : writes how each vanilla model stands (petarmor/models.js) into PetFur.java, for PetAboveRig
'use strict';
const fs = require('fs'), F = 'src/client/java/com/projecthero/mod/client/ironman/PetFur.java', { MODELS } = require('../petarmor/models.js'), SIZE = { cat: 0.8, horse: 1.1 };
const mul = (a, b) => [a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1], a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0], a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3], a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]];
const ax = (i, r) => { const q = [0, 0, 0, Math.cos(r / 2)]; q[i] = Math.sin(r / 2); return q; };
const turn = (q, v) => { const p = mul(mul(q, [...v, 0]), [-q[0], -q[1], -q[2], q[3]]); return p.slice(0, 3); };
const bone = (m, n) => { const b = m.bones[n], at = b.at || [0, 0, 0], r = b.rot || [0, 0, 0], q = mul(mul(ax(2, r[2]), ax(1, r[1])), ax(0, r[0])); if (!b.in) return [at, q]; const [p, k] = bone(m, b.in), d = turn(k, at); return [[p[0] + d[0], p[1] + d[1], p[2] + d[2]], mul(k, q)]; };
const f = x => String(+x.toFixed(4)) + (Number.isInteger(+x.toFixed(4)) ? '' : 'f');
let s = '';
for (const [k, m] of Object.entries(MODELS)) {
	const names = [m.map.HEAD, m.map.MANE || m.map.BODY, m.map.BODY, m.map.TAIL, ...m.map.LEG];
	s += `		REST.put(PetBody.${k.toUpperCase()}, new float[][] { { ${f(SIZE[k] || 1)} }, ${names.map(n => { const [p, q] = bone(m, n); return `{ ${[...p, ...q].map(f).join(', ')} }`; }).join(', ')} });\n`;
}
let t = fs.readFileSync(F, 'utf8'); const a = t.indexOf('		// <rest>'), b = t.indexOf('		// </rest>'); fs.writeFileSync(F, t.slice(0, a) + '		// <rest> (written by scratchpad/v01811/petabove/rest.js)\n' + s + t.slice(b));
