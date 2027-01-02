// v0.18.11 the dog's Iron Man armour: one table of plates -> the client's WolfArmorPlates.java and, for every suit that can be sent,
// textures/entity/ironman_wolf/<suit>.png + <suit>_glow.png. Run from the worktree root: node scratchpad/v01811/make_wolf_armor.js
'use strict';
const fs = require('fs'), PNG = require('../pnglib.js');
const RES = 'src/main/resources/assets/projecthero/textures/entity/ironman_wolf', JAVA = 'src/client/java/com/projecthero/mod/client/ironman/WolfArmorPlates.java';
const T = 128; // texture size

// Boxes in the vanilla wolf's own bone space (model pixels). HEAD: x middle 1, front -z. MANE / BODY are turned 90 degrees: front = -y,
// back of the dog = +z. LEG: x 0..2, down = +y. m = material; part = the group that flies and clamps on as one.
const B = [];
const box = (bone, part, name, x0, y0, z0, x1, y1, z1, m) => B.push({ bone, part, name, x0, y0, z0, x1, y1, z1, m });
const both = (bone, part, name, mid, x0, y0, z0, x1, y1, z1, m) => { // and its mirror image across x = mid
	box(bone, part + '_R', name + '_r', x0, y0, z0, x1, y1, z1, m); box(bone, part + '_L', name + '_l', 2 * mid - x1, y0, z0, 2 * mid - x0, y1, z1, m);
};
// head
box('HEAD', 'HELMET', 'helm', -2.4, -3.45, -2.3, 4.4, 3.1, 2.35, 'main');
box('HEAD', 'HELMET', 'crest', 0.3, -4.05, -2.55, 1.7, -3.3, 2.0, 'trim');
box('HEAD', 'HELMET', 'jaw', -0.85, 2.0, -4.3, 2.85, 3.35, -2.2, 'main');
for (const s of [0, 1]) {
	const f = (a, b) => s ? [2 - b, 2 - a] : [a, b];
	let [a, b] = f(-2.95, -2.3); box('HEAD', 'HELMET', 'cheek' + s, a, -0.9, -1.5, b, 2.3, 1.3, 'trim');
	[a, b] = f(-2.25, 0.2); box('HEAD', 'HELMET', 'ear' + s, a, -3.75, -0.3, b, -3.0, 1.3, 'main');
}
box('HEAD', 'FACE', 'face', -2.05, -3.15, -2.95, 4.05, 0.75, -2.25, 'face');
box('HEAD', 'FACE', 'snout', -0.9, -0.45, -4.75, 2.9, 1.9, -2.6, 'snout');
// mane: collar, chest, shoulders
box('MANE', 'COLLAR', 'collar', -3.4, -3.4, -3.35, 5.4, -1.7, 4.35, 'collar');
box('MANE', 'CHEST', 'chest', -1.9, -4.15, -5.7, 3.9, -3.0, 0.4, 'chest');
box('MANE', 'CHEST', 'reactor', -0.1, -4.5, -4.9, 2.1, -4.0, -2.7, 'reactor');
box('MANE', 'BACK_1', 'saddle', -2.7, -1.5, 3.7, 4.7, 3.3, 4.75, 'saddle');
box('MANE', 'BACK_1', 'spine0', 0.2, -1.2, 4.6, 1.8, 3.1, 5.3, 'trim');
box('MANE', 'BACK_1', 'strap0', -3.2, -0.6, -3.5, 5.2, 0.9, -2.9, 'dark');
box('MANE', 'BACK_1', 'mane_belly', -2.9, 0.8, -3.45, 4.9, 3.05, -2.95, 'ribs');
both('MANE', 'SHOULDER', 'shoulder', 1, -4.0, -2.0, -0.6, -2.9, 2.9, 4.3, 'shoulder');
both('MANE', 'SHOULDER', 'shoulder_low', 1, -3.7, -1.5, -2.9, -2.9, 2.5, -0.8, 'dark');
// body: two back segments, two flank plates a side, straps, rump
box('BODY', 'BACK_2', 'back2', -2.6, -1.3, 2.8, 2.6, 2.6, 3.75, 'main');
box('BODY', 'BACK_2', 'spine2', -0.7, 0.4, 3.6, 0.7, 2.4, 4.25, 'trim');
box('BODY', 'BACK_2', 'strap2', -3.55, 1.2, -3.8, 3.55, 2.3, -2.9, 'trim');
box('BODY', 'BACK_2', 'belly1', -2.9, -1.9, -3.55, 2.9, 2.0, -2.95, 'ribs');
box('BODY', 'BACK_3', 'belly2', -2.9, 2.15, -3.5, 2.9, 6.9, -2.95, 'ribs');
box('BODY', 'BACK_3', 'rump_low', -2.6, 6.6, -3.3, 2.6, 7.3, -0.5, 'dark');
box('BODY', 'BACK_3', 'back3', -2.6, 2.85, 2.8, 2.6, 6.8, 3.75, 'main');
box('BODY', 'BACK_3', 'spine3', -0.7, 3.1, 3.6, 0.7, 6.6, 4.25, 'trim');
box('BODY', 'BACK_3', 'rump', -2.7, 6.7, -0.6, 2.7, 7.45, 3.4, 'main');
both('BODY', 'FLANK', 'flank1', 0, -3.65, -1.2, -1.9, -2.8, 2.6, 2.75, 'flank');
both('BODY', 'FLANK', 'flank2', 0, -3.75, 2.85, -1.5, -2.8, 7.0, 2.75, 'flank2');
// what bends: ribbed segments from under the shoulder plate back, and along the lower side
both('BODY', 'FLANK', 'rib0', 0, -3.4, -2.7, -3.2, -2.75, -0.9, 2.95, 'ribs');
both('BODY', 'FLANK', 'rib_low', 0, -3.45, -1.0, -3.3, -2.9, 6.95, -1.7, 'ribs');
// legs (drawn at each leg's own bone)
box('LEG', 'GUARD', 'thigh', -0.42, 0.3, -1.5, 2.42, 3.7, 1.5, 'thigh');
box('LEG', 'GUARD', 'knee', -0.25, 3.5, -1.25, 2.25, 4.6, 1.25, 'dark');
box('LEG', 'GUARD', 'kneecap', 0.3, 3.2, -1.95, 1.7, 4.9, -1.2, 'trim');
box('LEG', 'BOOT', 'shin', -0.38, 4.5, -1.4, 2.38, 6.7, 1.4, 'shin');
box('LEG', 'BOOT', 'boot', -0.46, 6.55, -1.95, 2.46, 7.97, 1.5, 'boot');
// tail: three bands over its upper side
box('TAIL', 'TAIL', 'tail1', -0.35, 0.8, 0.0, 2.35, 2.7, 1.45, 'main');
box('TAIL', 'TAIL', 'tail2', -0.3, 3.0, 0.1, 2.3, 4.8, 1.4, 'trim');
box('TAIL', 'TAIL', 'tail3', -0.25, 5.1, 0.2, 2.25, 6.6, 1.35, 'main');
// the shoulder emitters: around their own swivel (0,0,0), front = -z, up = -y
box('EMITTER', 'EMITTER', 'mount', -0.55, 0.0, -0.55, 0.55, 0.9, 0.55, 'dark');
box('EMITTER', 'EMITTER', 'pod', -0.7, -1.15, -1.35, 0.7, 0.15, 0.95, 'main');
box('EMITTER', 'EMITTER', 'lens', -0.45, -0.95, -1.65, 0.45, -0.05, -1.25, 'lens');

// ---- packed and painted like every other pet's (petarmor/skin.js: out of the suit's own skin)
const { pack, paint, plan, SUITS, STAGES } = require('./petarmor/paint.js');
const DOG = { name: 'wolf', tex: T, turned: ['MANE', 'BODY'], cx: { HEAD: 1, MANE: 1, LEG: 1, TAIL: 1 }, emitter: { bone: 'MANE', at: [-3.2, -4.9, 0.4], size: 1 }, plates: B.map(b => {
	const t = b.bone === 'MANE' || b.bone === 'BODY'; // the way it stands: y down, z back
	return { bone: b.bone, part: b.part, name: b.name.replace(/_[rl]$/, ''), m: b.m, limb: -1, x0: b.x0, x1: b.x1, y0: t ? -b.z1 : b.y0, y1: t ? -b.z0 : b.y1, z0: t ? b.y0 : b.z0, z1: t ? b.y1 : b.z1 };
}) };
module.exports = { DOG };
if (require.main !== module) return;
console.log('packed to row', pack(DOG), 'of', T);
DOG.plates.forEach((q, i) => Object.assign(B[i], { u: q.u, v: q.v, w: q.w, h: q.h, d: q.d }));
fs.mkdirSync(RES, { recursive: true });
for (const id of Object.keys(SUITS)) [0, ...STAGES].forEach((tier, n) => { const { T: size, px, gl } = paint(DOG, id, tier), at = `${RES}/${id}${n ? '_hurt' + n : ''}`; PNG.write(`${at}.png`, size, size, px); PNG.write(`${at}_glow.png`, size, size, gl); });
{ const { T: size, px } = plan(DOG); PNG.write(`${RES}/plan.png`, size, size, px); } // v0.18.12: for a suit without a look

// ---- the client's table
const f = n => (Math.round(n * 100) / 100) + 'f';
const parts = []; for (const b of B) { const k = b.bone + ':' + b.part; if (!parts.includes(k)) parts.push(k); }
fs.writeFileSync(JAVA, (`package com.projecthero.mod.client.ironman;

import java.util.List;

/** v0.18.11 the plates of the dog's Iron Man armour. WRITTEN BY scratchpad/v01811/make_wolf_armor.js (as are its textures): change them there. */
final class WolfArmorPlates {
	static final int TEX = ${T};

	/** The wolf model's bone a plate hangs on; LEG and EMITTER plates are drawn once for each leg / shoulder. */
	enum Bone {
		HEAD, MANE, BODY, LEG, TAIL, EMITTER
	}

	record Plate(Bone bone, String part, IronManBoxes.Box box) {
	}

	private static Plate p(Bone bone, String part, float x0, float y0, float z0, float x1, float y1, float z1, int u, int v, int w, int h, int d) {
		return new Plate(bone, part, IronManBoxes.Box.uv(x0, y0, z0, x1, y1, z1, 0f, u, v, w, h, d));
	}

	static final List<Plate> ALL = List.of(
${B.map(b => `\t\t\tp(Bone.${b.bone}, "${b.part}", ${[b.x0, b.y0, b.z0, b.x1, b.y1, b.z1].map(f).join(', ')}, ${b.u}, ${b.v}, ${b.w}, ${b.h}, ${b.d})`).join(',\n')});

	private WolfArmorPlates() {
	}
}
`).replace(/\n/g, '\r\n'));
console.log(B.length, 'plates, parts:', parts.join(' '));
