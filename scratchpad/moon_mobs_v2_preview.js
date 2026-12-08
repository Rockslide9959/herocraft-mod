// Posed previews and a clipping check for moon_mobs_v2.js, without the game: node scratchpad/moon_mobs_v2_preview.js <out dir> [mob]
'use strict';
const path = require('path'), { PIV, render, boxes, xf, PNG } = require('./moon_mobs_v2_lib.js'), { MOBS } = require('./moon_mobs_v2.js');
const { sin, cos, PI, max, min } = Math, lerp = (k, a, b) => a + (b - a) * k;
// port of MoonMobModel + HumanoidModel. s: {limb, amount, age, swing (attackTime), action, hunting, hy, hp}
function pose(name, s) {
  const p = {}; for (const k of Object.keys(PIV)) p[k] = { at: [...PIV[k]], r: [0, 0, 0] }; p.bones = {};
  const { head, body, arm_r: ra, arm_l: la, leg_r: rl, leg_l: ll } = p, L = s.limb || 0, A = s.amount || 0, age = s.age || 0, at = s.swing || 0, sw = at > 0 ? sin(at * PI) : 0;
  head.r = [s.hp || 0, s.hy || 0, 0];
  ra.r = [cos(L * 0.6662 + PI) * A, 0, 0.05]; la.r = [cos(L * 0.6662) * A, 0, -0.05]; rl.r[0] = cos(L * 0.6662) * 1.4 * A; ll.r[0] = cos(L * 0.6662 + PI) * 1.4 * A;
  const turn = (q, k, ...r) => { q.r = q.r.map((v, i) => lerp(k, v, r[i])); };
  const lean = a => {
    body.r[0] += a; const S = sin(a) * 12, c = (1 - cos(a)) * 12; body.at[2] -= S; body.at[1] += c; head.at[2] -= S; head.at[1] += c;
    for (const q of [ra, la]) { q.at[2] -= sin(a) * 10; q.at[1] += (1 - cos(a)) * 10; }
  };
  if (name === 'lost_astronaut') {
    head.r[2] += 0.22; ra.r = [(s.hunting ? -1.35 : -0.45) - sw * 1.1 + 0.25 * cos(L * 0.66) * A, 0, 0.08]; la.r = [(s.hunting ? -1.05 : -0.1) - sw * 0.7, 0, -0.16]; rl.r[0] *= 0.7; ll.r[0] *= 0.45;
    if (s.action === 'ruptured') {
      const a = age * 0.9; turn(ra, 1, -2.3 + 0.8 * sin(a), 0, 0.9 + 0.6 * cos(a * 1.3)); turn(la, 1, -2.1 + 0.8 * cos(a * 1.1), 0, -0.9 - 0.6 * sin(a * 0.8));
      turn(head, 1, -0.35 + 0.3 * sin(a * 1.2), 0.5 * sin(a * 0.7), 0.4 * cos(a)); lean(0.28 + 0.2 * sin(a * 0.6));
    }
  } else if (name === 'dust_lurker') {
    let jaw = 0.05 + sw * 0.35;
    switch (s.action) {
      case 'buried': turn(ra, 1, 0, 0, 0.1); turn(la, 1, 0, 0, -0.1); jaw = 0; break;
      case 'burst': turn(ra, 1, -2.9, 0, -0.35); turn(la, 1, -2.9, 0, 0.35); head.r[0] = -0.5; jaw = 0.5; break;
      case 'grab': turn(ra, 1, -1, -0.35, 0); turn(la, 1, -1, 0.35, 0); lean(0.35); jaw = 0.3; break;
      case 'stun': turn(head, 1, 0.35, 0.5 * sin(age * 0.35), 0.35 * cos(age * 0.35)); turn(ra, 1, 0.1, 0, 0.15); turn(la, 1, -2.5, -0.2, 0.15); lean(0.3); break;
      case 'dig': turn(ra, 1, -1.2 + 0.9 * sin(age * 1.1), 0.05, 0); turn(la, 1, -1.2 - 0.9 * sin(age * 1.1), -0.05, 0); lean(0.75); break;
      default: turn(ra, 0.75, -0.75 - sw * 1.5, 0.12, 0.12); turn(la, 0.75, -0.75 - sw * 1.2, -0.12, -0.12); lean(0.42);
    }
    p.bones.jaw = [jaw, 0, 0];
  } else if (name === 'hollow') {
    let jaw = 0;
    switch (s.action) {
      case 'listen': { const q = s.side || 1; turn(head, 1, 0.1, q * 0.7, q * 0.45); turn(ra, 1, -2.35, 0.55, -0.2); turn(la, 1, 0.15, 0, -0.3); lean(0.28); break; }
      case 'screech': turn(head, 1, -0.75, 0, 0); turn(ra, 1, 0.7, 0, 1); turn(la, 1, 0.7, 0, -1); lean(-0.25); jaw = 0.55; break;
      case 'hunt': {
        const run = min(1, A * 1.6); turn(ra, run, 0.95 + 0.15 * sin(L * 0.66), 0, 0.3); turn(la, run, 0.95 - 0.15 * sin(L * 0.66), 0, -0.3);
        if (at > 0) { const b = sin(min(1, max(0, at * 1.4 - 0.4)) * PI); turn(ra, sw, -2 + at * 1.6, -0.5, 0); turn(la, b, -2 + at * 1.6, 0.5, 0); jaw = 0.3; }
        lean(0.18 + 0.35 * run); break;
      }
      default: ra.r[0] = ra.r[0] * 0.4 - 0.2; la.r[0] = la.r[0] * 0.4 - 0.2; lean(0.2);
    }
    p.bones.jaw = [jaw, 0, 0];
  } else if (s.action === 'aim') { ra.r = [-PI / 2 + head.r[0], -0.1 + head.r[1], 0]; la.r = [-PI / 2 + head.r[0], 0.5 + head.r[1], 0]; }
  return p;
}
const POSES = {
  lost_astronaut: [['walk', { limb: 2, amount: 0.7 }], ['hunt', { hunting: 1, limb: 7, amount: 0.7 }], ['attack', { hunting: 1, swing: 0.5 }], ['ruptured', { action: 'ruptured', age: 4 }], ['ruptured2', { action: 'ruptured', age: 7 }]],
  dust_lurker: [['idle', {}], ['attack', { swing: 0.5 }], ['buried', { action: 'buried' }], ['burst', { action: 'burst' }], ['grab', { action: 'grab' }], ['stun', { action: 'stun', age: 2 }], ['stun2', { action: 'stun', age: 11 }], ['dig', { action: 'dig', age: 1.4 }]],
  hollow: [['idle', {}], ['listen', { action: 'listen' }], ['listen2', { action: 'listen', side: -1 }], ['screech', { action: 'screech' }], ['run', { action: 'hunt', limb: 2, amount: 1 }], ['rake', { action: 'hunt', swing: 0.5, amount: 0.2 }], ['rake2', { action: 'hunt', swing: 0.8, amount: 0.2 }]],
  lunar_sentinel: [['idle', {}], ['drift', { limb: 2, amount: 0.7 }], ['aim', { action: 'aim' }], ['aim down', { action: 'aim', hp: 0.7, hy: 0.4 }], ['look', { hy: 1.2, hp: 0.5 }]],
};
// how deep an extra part sits inside another limb (sampled points, px)
function clip(mob, pz) {
  const B = boxes(mob, pz), worst = {}, N = 5;
  for (const e of B.filter(b => b.extra)) for (const o of B.filter(b => b.limb !== e.limb && !b.outer)) {
    let deep = 0; const m = o.m;
    for (let i = 0; i < N ** 3; i++) {
      const q = xf(e.m, [i % N, Math.floor(i / N) % N, Math.floor(i / N / N)].map((v, k) => e.from[k] + e.size[k] * v / (N - 1))).map((v, k) => v - m[k * 4 + 3]);
      const l = [0, 1, 2].map(k => m[k] * q[0] + m[4 + k] * q[1] + m[8 + k] * q[2]);
      deep = max(deep, min(...l.map((v, k) => min(v - o.from[k], o.from[k] + o.size[k] - v))));
    }
    if (deep > 0.2) { const k = e.bone + ' in ' + (o.extra ? o.bone : o.limb); worst[k] = max(worst[k] || 0, deep); }
  }
  return Object.entries(worst).map(([k, v]) => k + ' ' + v.toFixed(1)).join(', ');
}
const out = process.argv[2], W = 300, H = 400, bg = [52, 54, 60];
for (const mob of MOBS.filter(m => !process.argv[3] || m.name === process.argv[3])) {
  const views = [0, 0.6, PI / 2, PI - 0.6, PI], img = { W: W * views.length, px: Buffer.alloc(W * views.length * H * 4) };
  views.forEach((y, i) => render(mob, mob.tex, pose(mob.name, {}), y, -0.12, W, H, 9.5, img, i * W, 0, bg));
  PNG.write(path.join(out, mob.name + '_views.png'), img.W, H, img.px);
  const L = POSES[mob.name], w = 230, h = 300, im = { W: w * L.length, px: Buffer.alloc(w * L.length * h * 2 * 4) };
  L.forEach(([n, s], i) => {
    const p = pose(mob.name, s);
    render(mob, mob.tex, p, 0.6, -0.12, w, h, 6, im, i * w, 0, bg); render(mob, mob.tex, p, PI - 0.9, -0.12, w, h, 6, im, i * w, h, bg);
    console.log(mob.name, n + ':', clip(mob, p) || 'clean');
  });
  PNG.write(path.join(out, mob.name + '_poses.png'), im.W, h * 2, im.px);
}
