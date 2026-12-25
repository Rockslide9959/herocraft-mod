'use strict';
const path = require('path');
const fs = require('fs');
const hb = null; const L = require('../../lib_concept_models.js');
const pk = require('../../pngkit.js');
const cache = {}; const get = (k, f) => cache[k] || (cache[k] = f());
const ASSETS = path.join(__dirname, '../../../src/main/resources/assets/projecthero/');
const BONES = [['root', null, [0, 12, 0]], ['body', 'root', [0, 12, 0]], ['head', 'body', [0, 24, 0]], ['arm_r', 'body', [-5, 22, 0]], ['arm_l', 'body', [5, 22, 0]], ['leg_r', 'root', [-1.9, 12, 0]], ['leg_l', 'root', [1.9, 12, 0]]];
const BOX = { head: [-4, 24, -4, 4, 32, 4], body: [-4, 12, -2, 4, 24, 2], arm_r: [-8, 12, -2, -4, 24, 2], arm_l: [4, 12, -2, 8, 24, 2], leg_r: [-4, 0, -2, 0, 12, 2], leg_l: [0, 0, -2, 4, 12, 2] };
// a plain person, painted here
const person = () => get('person', () => {
	const M = new L.Model('person', { TW: 128, D: 1 }); for (const [b, p, v] of BONES) M.bone(b, p, v);
	for (const b in BOX) M.box(b, ...BOX[b], b); M.box('head', -4.3, 29.6, -4.3, 4.3, 32.4, 4.3, 'hair');
	const C = { skin: [206, 158, 124], top: [58, 66, 82], leg: [44, 48, 60], foot: [60, 54, 52], hair: [66, 42, 28] };
	M.paint((c, f, s, t, p, n) => {
		const y = Math.floor(t * n.h), x = Math.floor(s * n.w); let k = C.top;
		if (c.mat === 'head') { k = C.skin; if (f === 'north') { if (y === 4 && (x === 1 || x === 2 || x === 5 || x === 6)) k = x === 1 || x === 6 ? [240, 240, 240] : [60, 96, 150]; if (y >= 6 && x > 1 && x < 6) k = L.mul(C.hair, 1.1); if (y === 6 && x > 2 && x < 5) k = L.mul(C.skin, 0.8); } if (f === 'south' || f === 'up' || ((f === 'west' || f === 'east') && y < 5)) k = C.hair; }
		else if (c.mat === 'hair') k = C.hair; else if (c.mat.startsWith('arm')) k = y < 5 ? C.top : C.skin; else if (c.mat.startsWith('leg')) k = y > 9 ? C.foot : C.leg;
		return [L.mul(k, 0.9 + L.hash3(p[0] * 2 | 0, p[1] * 2 | 0, p[2] * 2 | 0) * 0.2), 255, null];
	});
	return M;
});
// any geo.json + texture already in the game
function gameModel(name, geoFile, texFile, glowFile) {
	return get('g' + name, () => {
		const g = JSON.parse(fs.readFileSync(ASSETS + geoFile))['minecraft:geometry'][0], im = pk.decode(ASSETS + texFile), gl = glowFile ? pk.decode(ASSETS + glowFile) : null;
		const M = new L.Model(name, { TW: im.w, D: 1 }); M.TH = im.h; M.tex = im.px; const kx = im.w / g.description.texture_width;
		M.glow = Buffer.alloc(im.w * im.h * 4); if (gl) for (let y = 0; y < im.h; y++) for (let x = 0; x < im.w; x++) { const a = (y * im.w + x) * 4, b = (Math.floor(y * gl.h / im.h) * gl.w + Math.floor(x * gl.w / im.w)) * 4; gl.px.copy(M.glow, a, b, b + 4); }
		for (const b of g.bones) { M.bone(b.name, b.parent || null, b.pivot, b.rotation || [0, 0, 0]); for (const c of b.cubes || []) { const i = c.inflate || 0, o = c.origin, z = c.size; const q = M.box(b.name, o[0] - i, o[1] - i, o[2] - i, o[0] + z[0] + i, o[1] + z[1] + i, o[2] + z[2] + i, 'g', { rot: c.rotation, pivot: c.pivot }); q.uv = {};
			for (const f of L.FACES) { const u = c.uv[f]; q.uv[f] = u ? { u: u.uv[0] * kx, v: u.uv[1] * kx, w: u.uv_size[0] * kx, h: u.uv_size[1] * kx, f } : null; } } }
		M.texel = (r, s, t) => { if (!r) return M.blank; if (r.f === 'up' || r.f === 'down') { } const x = Math.floor(r.u + s * r.w - (r.w < 0 ? 1e-6 : 0)), y = Math.floor(r.v + t * r.h - (r.h < 0 ? 1e-6 : 0)); return (Math.max(0, Math.min(im.h - 1, y)) * im.w + Math.max(0, Math.min(im.w - 1, x))) * 4; };
		M.blank = 0; for (let i = 0; i < im.w * im.h; i++) if (M.tex[i * 4 + 3] < 10) { M.blank = i * 4; break; }
		return M;
	});
}
const hb1 = () => gameModel('hb1', 'geo/ironman/hulkbuster_body.geo.json', 'textures/armor/hulkbuster_body.png', 'textures/armor/hulkbuster_body_glowmask.png');
const it = (model, o = {}) => Object.assign({ model, metal: 1 }, o);
const STAND = { arm_r: [0, 0, 5], arm_l: [0, 0, -5], forearm_r: [6, 0, -3], forearm_l: [6, 0, 3], thigh_r: [0, 0, 2], thigh_l: [0, 0, -2], foot_r: [0, 0, -2], foot_l: [0, 0, 2] };
const PSTAND = { arm_r: [0, 0, 4], arm_l: [0, 0, -4], leg_r: [0, 0, 1.5], leg_l: [0, 0, -1.5] };
const floor = () => get('floor', () => { const M = new L.Model('floor', { TW: 16, D: 1 }); M.bone('w', null, [0, 0, 0]); M.TH = 16; M.tex = Buffer.alloc(1024, 255); for (let i = 0; i < 256; i++) { M.tex[i * 4] = 92; M.tex[i * 4 + 1] = 96; M.tex[i * 4 + 2] = 106; } M.glow = Buffer.alloc(1024); const c = M.box('w', -4000, -16, -4000, 4000, 0, 4000, 'b'); c.uv = {}; for (const f of L.FACES) c.uv[f] = { u: 0, v: 0, w: 16, h: 16 }; return M; });
const studio = (items, cam, o = {}) => Object.assign({ items: [...items, { model: floor(), metal: 0 }], cam, spp: 3, skyTop: [0.5, 0.54, 0.62], skyBot: [0.2, 0.21, 0.25], fog: { c: [0.2, 0.215, 0.25], k: 0.09, near: 24 }, bg: () => [0.2, 0.215, 0.25], sun: [-0.5, 0.75, -0.75], sunCol: [2.0, 1.92, 1.8], rim: [0.8, 0.3, 0.7], rimK: 0.5 }, o);
const orbit = (yaw, pitch, dist, look) => { const a = yaw * L.DEG, b = pitch * L.DEG; return { eye: [look[0] + Math.sin(a) * Math.cos(b) * dist, look[1] + Math.sin(b) * dist, look[2] - Math.cos(a) * Math.cos(b) * dist], look }; };
const SCENES = {
	view: ({ yaw, pose, pitch }) => studio([it(hb(), { pose: pose || STAND })], Object.assign(orbit(yaw, pitch == null ? 7 : pitch, 17, [0, 1.98, 0]), { fov: 15 })),
	size: ({ yaw }) => studio([it(person(), { pos: [-3.6, 0, 0], yaw, metal: 0, pose: PSTAND }), it(hb1(), { pos: [0, 0, 0], yaw, pose: { arm_r: [0, 0, 2.5], arm_l: [0, 0, -2.5] } }), it(hb(), { pos: [4.6, 0, 0], yaw, pose: STAND })], { eye: [1.2, 2.2, -24], look: [1.2, 1.95, 0], fov: 14 }),
	trio: () => studio([it(person(), { pos: [0, 0, 0], metal: 0, pose: PSTAND }), it(hb1(), { pos: [2.7, 0, 0], pose: { arm_r: [0, 0, 2.5], arm_l: [0, 0, -2.5] } }), it(hb(), { pos: [6.7, 0, 0], pose: STAND }), it(hb(), { pos: [11.4, 0, 0], yaw: -90, pose: STAND }), it(hb(), { pos: [15.8, 0, 0], yaw: 180, pose: STAND })], { eye: [7.9, 2.6, -34], look: [7.9, 1.95, 0], fov: 11.2 }, { fog: { c: [0.2, 0.215, 0.25], k: 0.05, near: 40 } }),
	helmet: () => studio([it(hb(), { pose: STAND })], Object.assign(orbit(-24, 4, 8, [0, 3.35, 0]), { fov: 13 })),
	fist: () => studio([it(hb(), { pose: STAND })], Object.assign(orbit(-52, 12, 9, [-1.1, 1.35, 0]), { fov: 15 })),
};
const build = (name, arg) => (SCENES[name])(arg || {});
module.exports = { build, SCENES, hb, hb1, person, it, studio, orbit, floor, STAND, PSTAND, gameModel };
