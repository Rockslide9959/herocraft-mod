// node people_look.js <out.png> <mob,mob..|all> [clip:tick,...]   three views of each in its stance, then the clips
'use strict';
const { PIV, render, PNG } = require('../moon_mobs_v2_lib.js'), { MOBS } = require('./people.js'), { C, HOLD, TR, sample } = require('./people_clips.js');
function pose(name, clip, t) {
	const p = { bones: {} }; for (const k of Object.keys(PIV)) p[k] = { at: [...PIV[k]], r: [0, 0, 0] }; p.arm_r.r[2] = 0.05; p.arm_l.r[2] = -0.05;
	let lean = 0, twist = 0, drop = 0; const set = (k, v) => { if (k === 'lean') lean = v[0]; else if (k === 'twist') twist = v[1]; else if (k === 'drop') drop = v[0]; else if (p[k] && k !== 'bones') p[k].r = [...v]; else p.bones[k] = v; };
	for (const [k, v] of Object.entries(HOLD[name] || {})) set(k, v); if (clip) for (const k of Object.keys(C[clip]).filter(TR)) set(k, sample(C[clip][k], t));
	p.body.r[1] += twist; for (const [q, k] of [[p.arm_r, -1], [p.arm_l, 1]]) { q.at[0] = k * 5 * Math.cos(twist); q.at[2] = -k * 5 * Math.sin(twist); q.r[1] += twist; }
	const S = Math.sin(lean), K = 1 - Math.cos(lean); p.body.r[0] += lean; p.body.at[2] -= S * 12; p.body.at[1] += K * 12; p.head.at[2] -= S * 12; p.head.at[1] += K * 12; for (const q of [p.arm_r, p.arm_l]) { q.at[2] -= S * 10; q.at[1] += K * 10; }
	for (const k of Object.keys(PIV)) if (!k.startsWith('leg')) p[k].at[1] += drop; if (drop) for (const k of ['leg_r', 'leg_l']) p[k].at[1] += drop; return p;
}
const [, , out, who, list] = process.argv, mobs = MOBS.filter(m => who === 'all' || who.split(',').includes(m.name)), W = 250, H = 330, cl = list ? list.split(',').map(s => s.split(':')) : [], cols = 3 + cl.length, per = who === 'all' ? 2 : 1, rows = Math.ceil(mobs.length / per);
const img = { W: W * cols * per, px: Buffer.alloc(W * cols * per * H * rows * 4) };
mobs.forEach((m, i) => { const ox = i % per * cols * W, oy = Math.floor(i / per) * H; [0.15, 0.7, Math.PI - 0.6].forEach((y, k) => render(m, m.tex, pose(m.name), y, -0.12, W, H, 7.2, img, ox + k * W, oy, [52, 54, 60])); cl.forEach(([c, t], k) => render(m, m.tex, pose(m.name, c, +t), 0.8, -0.12, W, H, 6, img, ox + (3 + k) * W, oy, [44, 46, 52])); });
PNG.write(out, img.W, H * rows, img.px);
