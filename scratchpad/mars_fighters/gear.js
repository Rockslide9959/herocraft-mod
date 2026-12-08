// The champions' gear and what the gladiators throw, as free quads for SpaceGearMesh.   node scratchpad/mars_fighters/gear.js [preview.png]
'use strict';
const fs = require('fs'), path = require('path'), { Beast, encodePng, V, shot, orbit, player, L } = require('./mats.js'), W = require('./weapons.js');
const A = path.join(__dirname, '../../src/main/resources/assets/projecthero'), put = (f, d) => { fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, d); };
const ap = (a, p) => [0, 1, 2].map(i => a.m[i][0] * p[0] + a.m[i][1] * p[1] + a.m[i][2] * p[2] + a.t[i]);
// scale: kit units to player pixels; y turned down, every bone about its own pivot
function quads(M, scale, only) {
	const out = {}, world = M.world({}), r = n => Math.round(n * 1000) / 1000;
	for (const c of M.cubes()) {
		if (only && !only(c.bone)) continue;
		const a = M.cubeWorld(c, world), piv = M.B[c.bone].pivot;
		for (const f of V.FACES) {
			if (c.cull[f]) continue;
			const u = c.uv[f], q = [[0, 0], [1, 0], [1, 1], [0, 1]].flatMap(([s, t]) => { const p = V.affApply ? V.affApply(a, V.facePoint(c, f, s, t)) : ap(a, V.facePoint(c, f, s, t)); return [r((p[0] - piv[0]) * scale), r(-(p[1] - piv[1]) * scale), r((p[2] - piv[2]) * scale), r((u.u + s * u.w) / M.TW * 1e2) / 1e2, r((u.v + t * u.h) / M.TH * 1e2) / 1e2].map((v, i) => i > 2 ? +((i === 3 ? (u.u + s * u.w) / M.TW : (u.v + t * u.h) / M.TH).toFixed(5)) : v); });
			(out[c.bone + '/solid'] = out[c.bone + '/solid'] || []).push(...q);
			let lit = false; for (let y = 0; y < u.h && !lit; y++) for (let x = 0; x < u.w; x++) if (M.glow[((u.v + y) * M.TW + u.u + x) * 4 + 3]) { lit = true; break; }
			if (lit) (out[c.bone + '/glow'] = out[c.bone + '/glow'] || []).push(...q);
		}
	}
	return out;
}
const save = (id, M, mesh) => { put(`${A}/space_gear/${id}.json`, JSON.stringify(mesh)); put(`${A}/textures/entity/mars/${id}.png`, encodePng(M.TW, M.TH, M.tex)); put(`${A}/textures/entity/mars/${id}_glow.png`, encodePng(M.TW, M.TH, M.glow)); console.log(id, M.TW + 'x' + M.TH, JSON.stringify(M.report)); };
const G = require('./gladiator.js'); save('gladiator_armor', G, quads(G, 0.5));
const N = new Beast('kharak_arms'); N.TW = 512; N.bone('root', null, [0, 0, 0]);
['sword', 'spear', 'hammer', 'shield'].forEach((k, i) => { N.bone(k, 'root', [i * 60, 40, 0]); W[k](N, k, [i * 60, 40, 0], 1); });
N.finish({}); save('kharak_arms', N, quads(N, 1));
if (process.argv[2]) {
	const w = 560, h = 640, cv = new L.Canvas(w * 3, h * 2);
	[[0, 4], [35, 8], [90, 5], [-35, 8], [180, 6], [145, 20]].forEach(([y, e], i) => cv.blit(shot({ W: w, H: h, ss: 2, fov: 30, items: [{ model: G, pose: {}, pos: [0, 0, 0] }, { model: player, pos: [process.argv[3] ? 9 : 0, 0, 0] }], ...orbit([0, 1.1, 0], y, e, 5) }), w, h, (i % 3) * w, (i > 2 ? 1 : 0) * h));
	cv.save(process.argv[2]);
}
