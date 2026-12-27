// Quick stills of the exported Galactus (geo + textures as the game reads them), lit the way Minecraft lights entities.
//   node scratchpad/galactus_kirby_preview.js <out.png> <view[,view...]> [height px] [pose]
// views: front side back quarter backq face faceq chest skirt boots hand below ...   poses: rest + the raid's rig poses (POSES)
'use strict';
const path = require('path');
const L = require('./lib_concept_models.js');
const A = require('./lib_geckogen_anim.js');
const { vnorm, vdot, vsub, vadd, vsc, vlen } = L;
const RES = process.env.GAL_RES || path.join(__dirname, '../src/main/resources/assets/projecthero');
const id = process.env.GAL_ID || 'galactus';
// the game file has its faces the way GeckoLib draws them (geckoFaces in gen_galactus_models.js): turned back for this renderer
const fs = require('fs'), GEO = path.join(require('os').tmpdir(), `gal_preview_${process.pid}.geo.json`);
{
	const g = JSON.parse(fs.readFileSync(`${RES}/geo/galactus/${id}.geo.json`, 'utf8'));
	if (!process.env.GAL_OLD) for (const b of g['minecraft:geometry'][0].bones) for (const c of b.cubes || []) {
		const { east, west } = c.uv; delete c.uv.east; delete c.uv.west;
		if (east) c.uv.west = east; if (west) c.uv.east = west;
		for (const f of ['up', 'down']) if (c.uv[f]) { const { uv, uv_size: q } = c.uv[f]; c.uv[f] = { uv: [uv[0] + q[0], uv[1] + q[1]], uv_size: [-q[0], -q[1]] }; }
	}
	fs.writeFileSync(GEO, JSON.stringify(g));
	process.on('exit', () => fs.unlinkSync(GEO));
}
const M = A.loadGameModel(GEO, `${RES}/textures/entity/galactus/${id}.png`, `${RES}/textures/entity/galactus/${id}_glowmask.png`, 16 * (id === 'galactus' ? 100 / 126.045 : 0.3), true);
// ---- GalactusRig.solve in this file's (json) space: render space is x mirrored; bone rotations come out as pose angles
const R2D = 180 / Math.PI;
const rot = (x, y, z) => L.mm3(L.Rz(z), L.mm3(L.Ry(y), L.Rx(x))), T = m => [0, 1, 2].map(i => [0, 1, 2].map(j => m[j][i]));
const aim = d => [Math.asin(Math.max(-1, Math.min(1, -d[2]))), Math.atan2(d[0], -d[1])];
function solve({ lean = 0, headX = 0, headY = 0, R = null, Lh = null, wR = 1, wL = 1 }) { // R / Lh: fist targets, render space units
	const W = [0, 62.5, 0], w = rot(-lean, 0, 0), wi = T(w), out = {};
	const about = (p, m) => vadd(L.mv3(m, vsub(p, W)), W);
	const arm = (sh, t, side, wt) => {
		let ux = 0.08, uz = 0.10 * side, fx = 0.12, fz = 0; const U = 21, F = 27;
		if (t) {
			const s = about(sh, w), to = vsub(t, s), dist = vlen(to), u = vsc(to, 1 / dist), r = Math.max(6.5, Math.min(U + F - 0.05, dist));
			const al = Math.acos(Math.max(-1, Math.min(1, (U * U + r * r - F * F) / (2 * U * r))));
			const pole = L.mv3(w, [side * 0.8, -0.5, 0.6]); const perp = vnorm(vsub(pole, vsc(u, vdot(pole, u))));
			const du = vadd(vsc(u, Math.cos(al)), vsc(perp, Math.sin(al))), el = vadd(s, vsc(du, U)), df = vnorm(vsub(vadd(s, vsc(u, r)), el));
			const ua = aim(L.mv3(wi, du)), um = L.mm3(w, rot(ua[0], 0, ua[1])), fa = aim(L.mv3(T(um), df));
			const lp = (a, b) => a + (b - a) * wt; ux = lp(ux, ua[0]); uz = lp(uz, ua[1]); fx = lp(fx, fa[0]); fz = lp(fz, fa[1]);
		}
		return [ux, uz, fx, fz];
	};
	const set = (n, x, y, z) => { const b = M.B[n]; if (b) out[n] = [-x * R2D - b.rot[0], -y * R2D - b.rot[1], z * R2D - b.rot[2]]; };
	set('waist', -lean, 0, 0); set('head', headX, headY, 0);
	const r = arm([22, 90.9, 0], R, 1, wR), l = arm([-22, 90.9, 0], Lh, -1, wL);
	set('arm_r', r[0], 0, r[1]); set('forearm_r', r[2], 0, r[3]); set('arm_l', l[0], 0, l[1]); set('forearm_l', l[2], 0, l[3]);
	for (const [n, a, side] of [['r', r, 1], ['l', l, -1]]) { const k = yokeLift(a[0], a[1]); set(`yoke_${n}`, 0, 0, side * k); }
	return out;
}
/** DevourerRenderer.yokeLift: the shoulder plate rises with the arm. */
function yokeLift(ux, uz) { const d = L.mv3(rot(ux, 0, uz), [0, -1, 0]); const t = Math.max(0, Math.min(1, (d[1] + 0.55) / 1.45)); return t * t * (3 - 2 * t) * 1.15; }
const HAND = { fist: [92, 100, 64, 74, 30, -4], grip: [48, 52, 30, 26, 22, 20], open: [2, 3, 2, -6, -8, 0], relaxed: [10, 14, 8, 0, 0, 6] };
const hand = (n, mode) => { const s = n === 'r' ? -1 : 1, q = HAND[mode], o = { [`fingers_${n}`]: [0, 0, s * q[0]], [`fingertips_${n}`]: [0, 0, s * q[1]], [`thumb_${n}`]: [q[3], 0, s * q[4]], [`thumbtip_${n}`]: [0, 0, s * q[5]] }; for (let i = 0; i < 4; i++) o[`tip${i}_${n}`] = [0, 0, s * q[2]]; return o; };
const both = m => Object.assign(hand('r', m), hand('l', m));
const POSES = {
	rest: () => Object.assign(solve({}), both('fist')),
	smash: () => Object.assign(solve({ lean: 0.9, headX: -0.3, R: [6, 48, -52] }), hand('r', 'fist'), hand('l', 'relaxed')),
	windup: () => Object.assign(solve({ lean: 0.3, R: [24, 128, -20] }), hand('r', 'fist'), hand('l', 'relaxed')),
	reach: () => Object.assign(solve({ lean: 0.6, headX: -0.2, R: [16, 70, -46] }), hand('r', 'open'), hand('l', 'relaxed')),
	devour: () => Object.assign(solve({ lean: 1.2, headX: 0.5 }), both('relaxed')),
	cracker: () => Object.assign(solve({ lean: 0.1, headX: 0.3, R: [10, 122, -30], Lh: [-10, 122, -30] }), both('open')),
	kneel: () => Object.assign(solve({ lean: 0.75, headX: -0.4, R: [18, 40, -40], Lh: [-18, 40, -40] }), both('open')),
	beam: () => Object.assign(solve({ lean: 0.25, headX: -0.5, headY: 0.5 }), both('fist')),
};
const VIEWS = {
	front: [0, 4], side: [90, 4], back: [180, 4], quarter: [35, 6], quarterl: [-35, 6], backq: [145, 8], below: [20, -30], above: [30, 40],
	face: [0, 0, /^(head|helmet|prong|crest|neck|cracks)/], faceq: [38, 4, /^(head|helmet|prong|crest|neck)/], headside: [90, 2, /^(head|helmet|prong|crest|neck)/], headback: [180, 4, /^(head|helmet|prong|crest|neck)/], mask: [0, 0, /^head$/],
	chest: [0, 0, /^(chest|waist|yoke|hips)/], skirt: [0, 0, /^(hips|skirt|thigh)/], boots: [25, 10, /^(shin|foot)/], hand: [60, 8, /^(forearm_r|hand_r|finger|tip\d_r|thumb)/, /_l$/], arm: [0, 0, /^(arm_r|forearm_r|hand_r|finger|tip\d_r|thumb)/, /_l$/],
};
const [out, views, H0, poseName] = process.argv.slice(2);
const PH = +(H0 || 900), show = process.env.GAL_SHOW ? new RegExp(process.env.GAL_SHOW) : null;
const L0 = vnorm([0.2, 1, -0.7]), L1 = vnorm([-0.2, 1, 0.7]);
const panels = views.split(',').map(v => {
	const [name, pn] = v.split(':'), [yaw, pitch, keep, drop] = VIEWS[name];
	const faces = L.gather([{ model: M, pose: (POSES[pn || poseName || 'rest'])(), hide: c => (/^(cracks|core_glow)$/.test(c.bone) && !(show && show.test(c.bone))) || (keep && (!keep.test(c.bone) || (drop && drop.test(c.bone)))) }]);
	for (const f of faces) { if (id === 'galactus') f.n = vnorm(vadd(f.n, [0, 0.35, 0])); /* DevourerRenderer.createVerticesOfQuad */ const b = 0.4 + 0.6 * (Math.max(0, vdot(f.n, L0)) + Math.max(0, vdot(f.n, L1))); const q = Math.min(1, b); f.tint = [q, q, q]; }
	const b = L.projBounds(faces, { yaw, pitch }), ppu = PH * 0.92 / Math.max(b.hi[1] - b.lo[1], (b.hi[0] - b.lo[0]) / 1.4), W = Math.round((b.hi[0] - b.lo[0]) * ppu + PH * 0.08);
	const px = L.renderPanel({ faces, items: [], W, H: PH, cam: { yaw, pitch }, ppu, origin: [W / 2 - (b.lo[0] + b.hi[0]) / 2 * ppu, PH / 2 + (b.lo[1] + b.hi[1]) / 2 * ppu], ss: 2, shadow: false, bloom: 0.05, edgeK: 0.8, aoR: 0.4, edgeThr: 0.5, bg: { top: [226, 226, 232], bottom: [206, 206, 214] }, light: { key: [0, 0, 1], keyCol: [1, 1, 1], keyK: 0, rim: [1, 0, 0], rimCol: [0, 0, 0], rimK: 0, fill: [0, 0, 1], fillK: 0, amb: 1, sky: 0 } });
	return { px, W };
});
const cv = new L.Canvas(panels.reduce((a, p) => a + p.W, 0), PH, [220, 220, 226]);
let x = 0; for (const p of panels) { cv.blit(p.px, p.W, PH, x, 0); x += p.W; }
cv.save(out); console.log(out, cv.w + 'x' + cv.h);
