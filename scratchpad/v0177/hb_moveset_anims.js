// v0.17.7 Hulkbuster moveset: adds / replaces the moveset clips in hulkbuster_body.animation.json (re-runnable).
// Usage: node scratchpad/v0177/hb_moveset_anims.js [--drop-obsolete]
//   --drop-obsolete also deletes the old clips (rocket_fist, pile_driver, ...) -- only once no Java references them.
// Does NOT touch jet_hover, jump, superhero_land, touchdown_land, land, sentry_idle, sentry_close, wreck_collapse,
// wrecked, limp_l, limp_r. Never regenerate the file from gen_hulkbuster_body.js (later scripts edited it).
//
// Sign conventions (GeckoLib 4.9: rotation keys X and Y are negated on load, Z is not, the file's -x side is the
// model's right; applied Rz*Ry*Rx about the pivot; position x negated):
//   X: negative = the limb swings FORWARD (arm -90 = straight forward, -180 = straight up); torso + = leans forward;
//      shin + = knee bends (foot goes back); foot + = toes down; neck - = look up.
//   Y: + = turns to the model's RIGHT (right shoulder goes back), - = turns LEFT. On an arm pointing forward, + swings
//      it toward the model's right.  (MC world yaw offset of a bone = + its Y key.)
//   Z: on the right arm + = out to the side; on the left arm - = out; on the torso + tilts the top to the model's LEFT
//      (right shoulder up), - dips the right shoulder.
//   position: x + = toward the model's LEFT, y + = up, z + = backward (px).
const fs = require('fs');
const path = require('path');
const FK = require('./hb_anim_render.js');

const ROOT = path.resolve(__dirname, '../..');
const FILE = path.join(ROOT, 'src/main/resources/assets/projecthero/animations/ironman/hulkbuster_body.animation.json');
const TIMING = path.join(ROOT, 'scratchpad/hulkbuster_anim_timing.json');
const P = 'animation.hulkbuster_body.';
const TRANSITION = 4;

const OBSOLETE = ['rocket_fist', 'pile_driver', 'earthquake_stomp', 'grab', 'punch_combo', 'chest_beam', 'palm_cannon', 'replacement_pod'];
const PROTECTED = ['jet_hover', 'jump', 'superhero_land', 'touchdown_land', 'land', 'sentry_idle', 'sentry_close', 'wreck_collapse', 'wrecked', 'limp_l', 'limp_r'];

// ------------------------------------------------------------------ rest pose (the idle's frame 0)
const REST = {
  root: [0, 0, 0], hips: [0, 0, 0], waist: [0, 0, 0], chest: [0, 0, 0], neck: [0, 0, 0],
  shoulder_r: [0, 0, 0], shoulder_l: [0, 0, 0],
  arm_r: [0, 0, 2.5], arm_l: [0, 0, -2.5], forearm_r: [-4, 0, 0], forearm_l: [-4, 0, 0], hand_r: [0, 0, 0], hand_l: [0, 0, 0],
  thigh_r: [0, 0, 1.2], thigh_l: [0, 0, -1.2], shin_r: [1, 0, 0], shin_l: [1, 0, 0], foot_r: [-1, 0, 0], foot_l: [-1, 0, 0],
};
const CORE = ['root', 'hips', 'waist', 'chest', 'neck', 'arm_r', 'arm_l', 'forearm_r', 'forearm_l', 'hand_r', 'hand_l',
  'thigh_r', 'thigh_l', 'shin_r', 'shin_l', 'foot_r', 'foot_l'];

// ------------------------------------------------------------------ pose helpers
// a pose = { r: { bone: [x,y,z] }, p: { bone: [x,y,z] } } holding only what differs from REST
const pose = (r = {}, p = {}) => ({ r: { ...r }, p: { ...p } });
const rot = (ps, b) => ps.r[b] || REST[b] || [0, 0, 0];
const pos = (ps, b) => ps.p[b] || [0, 0, 0];
// merge poses left to right (later wins per bone)
function S(...parts) {
  const out = pose();
  for (const q of parts) { if (!q) continue; Object.assign(out.r, q.r || {}); Object.assign(out.p, q.p || {}); }
  return out;
}
// add rotation deltas onto a pose
function add(base, dr = {}, dp = {}) {
  const out = S(base);
  for (const [b, v] of Object.entries(dr)) { const c = rot(out, b); out.r[b] = [c[0] + v[0], c[1] + v[1], c[2] + v[2]]; }
  for (const [b, v] of Object.entries(dp)) { const c = pos(out, b); out.p[b] = [c[0] + v[0], c[1] + v[1], c[2] + v[2]]; }
  return out;
}
const swapName = b => (b.endsWith('_r') ? b.slice(0, -2) + '_l' : b.endsWith('_l') ? b.slice(0, -2) + '_r' : b);
function mirror(ps) {
  const out = pose();
  for (const [b, v] of Object.entries(ps.r)) out.r[swapName(b)] = [v[0], -v[1], -v[2]];
  for (const [b, v] of Object.entries(ps.p)) out.p[swapName(b)] = [-v[0], v[1], v[2]];
  return out;
}
const lerpPose = (a, b, u) => {
  const out = pose();
  const bones = new Set([...Object.keys(a.r), ...Object.keys(b.r)]);
  for (const k of bones) { const x = rot(a, k), y = rot(b, k); out.r[k] = x.map((v, i) => v + (y[i] - v) * u); }
  const pb = new Set([...Object.keys(a.p), ...Object.keys(b.p)]);
  for (const k of pb) { const x = pos(a, k), y = pos(b, k); out.p[k] = x.map((v, i) => v + (y[i] - v) * u); }
  return out;
};

// ---- legs: 2-bone IK in the leg's plane (thigh 9 px, shin 6 px, ankle pivot 3 px above the sole)
const D = 180 / Math.PI;
// hipY / hipZ: the hip joint (world px); ankle (ay, az); spread = thigh z (out, deg, + for either side); twist = hips Y
function legIK(side, hipY, hipZ, ay, az, spread = 1.2, twist = 0) {
  const sgn = side === 'r' ? 1 : -1;
  const dy = hipY - ay, dz = az - hipZ;
  const dyE = dy / Math.cos(spread / D);
  const d = Math.min(Math.hypot(dyE, dz), 14.999);
  const a = Math.atan2(-dz, dyE) * D;
  const b = Math.acos(Math.min(1, (81 + d * d - 36) / (18 * d))) * D;
  const bend = 180 - Math.acos(Math.max(-1, Math.min(1, (81 + 36 - d * d) / 108))) * D;
  const tf = a + b;
  return {
    ['thigh_' + side]: [-tf, -twist, spread * sgn],
    ['shin_' + side]: [bend, 0, 0],
    ['foot_' + side]: [tf - bend, 0, -spread * sgn * 0.8],
  };
}
// a planted stance: drop = root down (px, +), rz = root z, r / l = { z: ankle z (- = forward), s: spread deg }
function stance({ drop = 0, rz = 0, rx = 0, twist = 0, r = {}, l = {} } = {}) {
  const hy = 18 - drop;
  const legs = {
    ...legIK('r', hy, rz, 3 + (r.lift || 0), r.z || 0, r.s == null ? 1.2 : r.s, twist),
    ...legIK('l', hy, rz, 3 + (l.lift || 0), l.z || 0, l.s == null ? 1.2 : l.s, twist),
  };
  if (r.toe) legs.foot_r = [legs.foot_r[0] + r.toe, legs.foot_r[1], legs.foot_r[2]];
  if (l.toe) legs.foot_l = [legs.foot_l[0] + l.toe, legs.foot_l[1], legs.foot_l[2]];
  return pose({ ...legs, hips: [0, twist, 0] }, { root: [rx, -drop, rz] });
}

// ---- FK probes (for checking contact)
const GEO = FK.loadGeo();
function toFK(ps) {
  const out = {};
  for (const b of new Set([...Object.keys(REST), ...Object.keys(ps.r), ...Object.keys(ps.p)])) out[b] = { rot: rot(ps, b), pos: pos(ps, b) };
  return out;
}
function boneMinY(ps, bone) {
  const W = FK.solve(GEO, toFK(ps));
  const c = GEO[bone].cubes[0];
  let m = Infinity;
  for (let i = 0; i < 8; i++) {
    const p = [i & 1 ? c.max[0] : c.min[0], i & 2 ? c.max[1] : c.min[1], i & 4 ? c.max[2] : c.min[2]];
    const w = W[bone];
    m = Math.min(m, w[4] * p[0] + w[5] * p[1] + w[6] * p[2] + w[7]);
  }
  return m;
}
function bonePoint(ps, bone, local) {
  const W = FK.solve(GEO, toFK(ps));
  const w = W[bone];
  return [0, 1, 2].map(i => w[i * 4] * local[0] + w[i * 4 + 1] * local[1] + w[i * 4 + 2] * local[2] + w[i * 4 + 3]);
}
// java-space palm / fist point (x + = model right, z - = front): the bottom centre of the hand
const handTip = (ps, s) => bonePoint(ps, 'hand_' + s, [s === 'r' ? 9 : -9, 17.9, 0]);
// swing an arm (x) so the bottom of the hand sits at height y (bisection on the arm's pitch)
function reachDown(ps, s, y, lo = -160, hi = 30) {
  const at = m => { const q = S(ps); const c = rot(ps, 'arm_' + s); q.r['arm_' + s] = [m, c[1], c[2]]; return q; };
  // scan from the most forward angle back; take the first crossing below y, then bisect it
  let prev = lo, best = lo, bestH = Infinity, found = null;
  for (let m = lo; m <= hi; m += 2) {
    const h = boneMinY(at(m), 'hand_' + s);
    if (h < bestH) { bestH = h; best = m; }
    if (h <= y) { found = [prev, m]; break; }
    prev = m;
  }
  if (!found) return at(best);
  let [lo2, hi2] = found;
  for (let i = 0; i < 30; i++) { const m = (lo2 + hi2) / 2; if (boneMinY(at(m), 'hand_' + s) <= y) hi2 = m; else lo2 = m; }
  return at(hi2);
}

// ------------------------------------------------------------------ clip builder
const r4 = v => Math.round(v * 1000) / 1000;
const f4 = t => (t / 20).toFixed(4);
// keys: [[tick, pose, easing?]] -- every bone touched anywhere is keyed at every key (self-contained clips)
function clip(name, len, mode, keys, extraBones = []) {
  keys = keys.slice().sort((a, b) => a[0] - b[0]);
  const bones = new Set([...CORE, ...extraBones]);
  const posBones = new Set(['root']);
  for (const [, ps] of keys) { Object.keys(ps.r).forEach(b => bones.add(b)); Object.keys(ps.p).forEach(b => posBones.add(b)); }
  const out = {};
  for (const b of bones) {
    const ch = {};
    keys.forEach(([t, ps, e], i) => {
      const v = rot(ps, b).map(r4);
      ch[f4(t)] = i === 0 ? v : { vector: v, easing: e || 'easeinoutsine' };
    });
    out[b] = { rotation: ch };
  }
  for (const b of posBones) {
    const ch = {};
    keys.forEach(([t, ps, e], i) => {
      const v = pos(ps, b).map(r4);
      ch[f4(t)] = i === 0 ? v : { vector: v, easing: e || 'easeinoutsine' };
    });
    (out[b] = out[b] || {}).position = ch;
  }
  const c = { animation_length: len / 20, bones: out };
  if (mode === 'loop') c.loop = true;
  else if (mode === 'hold') c.loop = 'hold_on_last_frame';
  CLIPS[name] = { clip: c, len, mode };
}
const CLIPS = {};
const TIMES = {}; // name -> { hit: [..], events: {...} }

const REST_POSE = pose();
const IO = 'easeinoutsine', OQ = 'easeoutquad', IQ = 'easeinquad', IC = 'easeincubic', OC = 'easeoutcubic', LIN = 'linear', OB = 'easeoutback';

// =================================================================== 1-2 palm blasts
{
  const load = S(stance({ drop: 0.8, r: { z: 0.5 }, l: { z: -1 } }), pose({
    waist: [0, 4, 0], chest: [-2, 8, 0], neck: [0, -6, 0],
    arm_r: [-55, 8, 10], forearm_r: [-38, 0, 0], hand_r: [-10, 0, 0],
    arm_l: [6, 0, -8], forearm_l: [-14, 0, 0],
  }));
  const fire = S(stance({ drop: 1.4, twist: -5, r: { z: 1.5 }, l: { z: -2 } }), pose({
    hips: [0, -5, 0], waist: [3, -7, 0], chest: [5, -10, 0], neck: [-5, 20, 0],
    arm_r: [-84, 13, 2], forearm_r: [-4, 0, 0], hand_r: [-4, 0, 0],
    arm_l: [14, 0, -10], forearm_l: [-22, 0, 0],
  }));
  const recoil = S(stance({ drop: 1.2, rz: 1.2, twist: -2, r: { z: 2 }, l: { z: -1 } }), pose({
    hips: [0, -2, 0], waist: [-2, -4, 0], chest: [-7, -5, 0], neck: [2, 9, 0],
    arm_r: [-112, 12, 8], forearm_r: [-26, 0, 0], hand_r: [-22, 0, 0],
    arm_l: [10, 0, -9], forearm_l: [-18, 0, 0],
  }));
  const settle = S(stance({ drop: 0.6, rz: 0.6, r: { z: 1 }, l: { z: -0.5 } }), pose({
    waist: [0, -2, 0], chest: [-2, -2, 0],
    arm_r: [-48, 6, 6], forearm_r: [-22, 0, 0], hand_r: [-8, 0, 0],
    arm_l: [4, 0, -5], forearm_l: [-8, 0, 0],
  }));
  const keys = [[0, REST_POSE], [2, load, IO], [3, fire, IC], [5, recoil, OQ], [8, settle, IO], [12, REST_POSE, IO]];
  clip('palm_blast_r', 12, 'once', keys);
  clip('palm_blast_l', 12, 'once', keys.map(([t, p, e]) => [t, mirror(p), e]));
  TIMES.palm_blast_r = { hit: [3] };
  TIMES.palm_blast_l = { hit: [3] };
}

// =================================================================== 3-4 palm cannon
const CANNON = S(stance({ drop: 2.4, rz: 0.4, r: { z: 1.5, s: 8 }, l: { z: -1.5, s: 8 } }), pose({
  waist: [-3, 0, 0], chest: [-3, 0, 0], neck: [6, 0, 0],
  arm_r: [-84, -21, 0], forearm_r: [-4, 0, 0], hand_r: [-2, 0, 0],
  arm_l: [-84, 21, 0], forearm_l: [-4, 0, 0], hand_l: [-2, 0, 0],
}));
{
  const mid = S(stance({ drop: 1.2, rz: 0.2, r: { z: 1, s: 5 }, l: { z: -1, s: 5 } }), pose({
    waist: [-1, 0, 0], chest: [-2, 0, 0], neck: [3, 0, 0],
    arm_r: [-60, -14, 6], forearm_r: [-30, 0, 0], hand_r: [-12, 0, 0],
    arm_l: [-60, 14, -6], forearm_l: [-30, 0, 0], hand_l: [-12, 0, 0],
  }));
  const shake = (dx) => add(CANNON, { arm_r: [dx, 0, 0.4], arm_l: [-dx, 0, -0.4], chest: [dx * 0.4, 0, 0], forearm_r: [-dx * 0.5, 0, 0], forearm_l: [dx * 0.5, 0, 0] });
  clip('palm_cannon_charge', 20, 'hold', [[0, REST_POSE], [7, mid, IO], [13, CANNON, OQ], [15, shake(1.2), IO], [16, shake(-1.2), LIN], [17, shake(1.0), LIN],
    [18, shake(-1.0), LIN], [19, shake(0.6), LIN], [20, CANNON, LIN]]);
  TIMES.palm_cannon_charge = {};

  const brace = add(CANNON, { arm_r: [4, 0, 0], arm_l: [4, 0, 0], forearm_r: [-6, 0, 0], forearm_l: [-6, 0, 0], chest: [2, 0, 0] });
  const kick = S(stance({ drop: 2.0, rz: 3.2, r: { z: 6.5, s: 8 }, l: { z: 0.5, s: 8 } }), pose({
    waist: [-10, 0, 0], chest: [-16, 0, 0], neck: [14, 0, 0],
    arm_r: [-138, -10, 10], forearm_r: [-32, 0, 0], hand_r: [-28, 0, 0],
    arm_l: [-138, 10, -10], forearm_l: [-32, 0, 0], hand_l: [-28, 0, 0],
  }));
  const rock = S(stance({ drop: 2.6, rz: 2.6, r: { z: 6, s: 7 }, l: { z: 0.5, s: 7 } }), pose({
    waist: [-6, 0, 0], chest: [-8, 0, 0], neck: [8, 0, 0],
    arm_r: [-104, -6, 10], forearm_r: [-34, 0, 0], hand_r: [-18, 0, 0],
    arm_l: [-104, 6, -10], forearm_l: [-34, 0, 0], hand_l: [-18, 0, 0],
  }));
  const recover = S(stance({ drop: 1.4, rz: 1.4, r: { z: 3, s: 4 }, l: { z: 0.5, s: 4 } }), pose({
    waist: [1, 0, 0], chest: [2, 0, 0], neck: [-2, 0, 0],
    arm_r: [-40, 0, 8], forearm_r: [-24, 0, 0], hand_r: [-6, 0, 0],
    arm_l: [-40, 0, -8], forearm_l: [-24, 0, 0], hand_l: [-6, 0, 0],
  }));
  clip('palm_cannon_fire', 16, 'once', [[0, CANNON], [1, brace, IO], [2, CANNON, IC], [4, kick, OQ], [7, rock, IO], [11, recover, IO], [16, REST_POSE, IO]]);
  TIMES.palm_cannon_fire = { hit: [2] };
}

// =================================================================== 5-6 jabs
{
  const guardL = { arm_l: [-38, 4, -12], forearm_l: [-88, 0, 0], hand_l: [10, 0, 0] };
  const cock = S(stance({ drop: 1.6, rz: 0.8, twist: 6, r: { z: 2.5 }, l: { z: -2.5 } }), pose({
    hips: [0, 6, 0], waist: [2, 8, 0], chest: [3, 12, 0], neck: [-4, -20, 0],
    arm_r: [24, 4, 14], forearm_r: [-112, 0, 0], hand_r: [14, 0, 0],
    ...guardL,
  }));
  const jab = S(stance({ drop: 2.0, rz: -1.6, twist: -9, r: { z: 2.5, toe: 10 }, l: { z: -4.5 } }), pose({
    hips: [0, -9, 0], waist: [5, -9, 0], chest: [9, -14, 0], neck: [-12, 30, 0],
    arm_r: [-92, 28, 4], forearm_r: [-3, 0, 0], hand_r: [6, 0, 0],
    arm_l: [-30, 10, -12], forearm_l: [-96, 0, 0], hand_l: [10, 0, 0],
  }));
  const pull = S(stance({ drop: 1.6, rz: -0.8, twist: -5, r: { z: 2 }, l: { z: -3.5 } }), pose({
    hips: [0, -5, 0], waist: [4, -5, 0], chest: [6, -8, 0], neck: [-8, 18, 0],
    arm_r: [-70, 18, 10], forearm_r: [-44, 0, 0], hand_r: [8, 0, 0],
    ...guardL,
  }));
  const keys = [[0, REST_POSE], [4, cock, IO], [6, jab, IC], [8, pull, OQ], [14, REST_POSE, IO]];
  clip('combo_jab_r', 14, 'once', keys);
  clip('combo_jab_l', 14, 'once', keys.map(([t, p, e]) => [t, mirror(p), e]));
  TIMES.combo_jab_r = { hit: [6] };
  TIMES.combo_jab_l = { hit: [6] };
}

// =================================================================== 7 hammer fist
{
  const lift = S(stance({ drop: -0.6, r: { z: 0.5, s: 4, toe: 6 }, l: { z: -0.5, s: 4, toe: 6 } }), pose({
    waist: [-4, 0, 0], chest: [-6, 0, 0], neck: [4, 0, 0],
    arm_r: [-150, 0, -4], forearm_r: [-40, 0, 0], hand_r: [10, 0, 0],
    arm_l: [-150, 0, 4], forearm_l: [-40, 0, 0], hand_l: [10, 0, 0],
  }));
  const peak = S(stance({ drop: -1.4, r: { z: 0.5, s: 5, toe: 14 }, l: { z: -0.5, s: 5, toe: 14 } }), pose({
    waist: [-8, 0, 0], chest: [-14, 0, 0], neck: [10, 0, 0],
    arm_r: [-200, 0, -14], forearm_r: [-30, 0, 0], hand_r: [20, 0, 0],
    arm_l: [-200, 0, 14], forearm_l: [-30, 0, 0], hand_l: [20, 0, 0],
  }));
  let smash = S(stance({ drop: 7.0, rz: -1.0, r: { z: 2.0, s: 9 }, l: { z: -3.5, s: 9 } }), pose({
    waist: [28, 0, 0], chest: [32, 0, 0], neck: [-44, 0, 0],
    arm_r: [-80, 0, -16], forearm_r: [-12, 0, 0], hand_r: [16, 0, 0],
    arm_l: [-80, 0, 16], forearm_l: [-12, 0, 0], hand_l: [16, 0, 0],
  }));
  smash = reachDown(reachDown(smash, 'r', 3), 'l', 3);
  const press = add(smash, { waist: [2, 0, 0], chest: [2, 0, 0], neck: [-2, 0, 0] }, { root: [0, -0.4, 0] });
  const rise = S(stance({ drop: 2.0, rz: -0.4, r: { z: 1, s: 5 }, l: { z: -1.5, s: 5 } }), pose({
    waist: [8, 0, 0], chest: [6, 0, 0], neck: [-10, 0, 0],
    arm_r: [-34, 0, 2], forearm_r: [-30, 0, 0], hand_r: [6, 0, 0],
    arm_l: [-34, 0, -2], forearm_l: [-30, 0, 0], hand_l: [6, 0, 0],
  }));
  clip('combo_hammer', 24, 'once', [[0, REST_POSE], [5, lift, IO], [9, peak, OQ], [12, smash, IC], [13, press, OQ], [15, smash, IO], [19, rise, IO], [24, REST_POSE, IO]]);
  TIMES.combo_hammer = { hit: [12] };
}

// =================================================================== 8-12 grab chain
const GRAB_REACH = S(stance({ drop: 1.6, rz: -0.8, twist: -6, r: { z: 2 }, l: { z: -3 } }), pose({
  hips: [0, -6, 0], waist: [4, -6, 0], chest: [8, -10, 0], neck: [-10, 16, 0],
  arm_r: [-86, 18, 4], forearm_r: [-4, 0, 0], hand_r: [-16, 0, 0],
  arm_l: [-10, 0, -14], forearm_l: [-30, 0, 0],
}));
const GRAB_CLOSE = add(GRAB_REACH, { hand_r: [62, 0, 0], forearm_r: [-10, 0, 0], arm_r: [2, 0, 0] });
// holding the mob up beside the right shoulder, out to the side
const HOLD = S(stance({ drop: 1.0, r: { z: 0.5, s: 4 }, l: { z: -0.5, s: 3 } }), pose({
  waist: [0, 4, -1], chest: [-2, 6, 3], neck: [2, -10, 0],
  arm_r: [-22, 0, 78], forearm_r: [-104, 0, 0], hand_r: [46, 0, 0],
  arm_l: [-6, 0, -10], forearm_l: [-16, 0, 0],
}));
{
  clip('grab_seize', 10, 'hold', [[0, REST_POSE], [5, GRAB_REACH, OQ], [6, GRAB_CLOSE, IQ], [10, HOLD, IO]]);
  TIMES.grab_seize = { hit: [6], events: { close: 6 } };

  const b1 = add(HOLD, { chest: [-1.4, 1, 0], arm_r: [2, 0, -1.5], forearm_r: [-3, 0, 0], neck: [1.2, 0, 0] }, { root: [0, 0.25, 0] });
  const servo = add(HOLD, { arm_r: [-3, 0, 3], forearm_r: [4, 0, 0], hand_r: [-6, 0, 0], chest: [0.5, -1, 0] });
  const b2 = add(HOLD, { chest: [-1.0, -0.8, 0], arm_r: [1.5, 0, -1], forearm_r: [-2, 0, 0], neck: [0.8, 0, 0] }, { root: [0, 0.2, 0] });
  clip('grab_hold', 40, 'loop', [[0, HOLD], [10, b1, IO], [20, HOLD, IO], [27, b2, IO], [29, servo, OQ], [31, add(servo, { arm_r: [1, 0, -1] }), IO], [34, HOLD, IO], [40, HOLD, IO]]);
  TIMES.grab_hold = {};

  const raise = S(stance({ drop: 0.4, r: { z: 0.5, s: 4 }, l: { z: -0.5, s: 3 } }), pose({
    waist: [-3, 8, -1], chest: [-6, 10, 4], neck: [4, -16, 0],
    arm_r: [-80, 0, 70], forearm_r: [-110, 0, 0], hand_r: [40, 0, 0],
    arm_l: [-16, 0, -18], forearm_l: [-24, 0, 0],
  }));
  let pound = S(stance({ drop: 7.0, rz: -1.2, twist: -10, r: { z: -3.5, s: 6 }, l: { z: 3.0, s: 6 } }), pose({
    hips: [0, -10, 0], waist: [22, -10, 0], chest: [30, -12, -10], neck: [-26, 22, 0],
    arm_r: [-70, 14, 12], forearm_r: [-4, 0, 0], hand_r: [30, 0, 0],
    arm_l: [10, 0, -26], forearm_l: [-30, 0, 0],
  }), pose({}, { shoulder_r: [0, -2.5, -1.5] }));
  pound = reachDown(pound, 'r', 2.5);
  const rebound = add(pound, { chest: [-4, 2, 3], waist: [-2, 0, 0], arm_r: [-8, 0, 0], forearm_r: [-20, 0, 0] }, { root: [0, 1.2, 0] });
  clip('grab_pound', 16, 'once', [[0, HOLD], [5, raise, OQ], [9, pound, IC], [11, pound, LIN], [13, rebound, OQ], [16, HOLD, IO]]);
  TIMES.grab_pound = { hit: [9] };

  const WINDUP = S(stance({ drop: 2.4, rz: 0.6, twist: 10, r: { z: 3.5, s: 5 }, l: { z: -5.5, s: 4 } }), pose({
    hips: [0, 10, 0], waist: [-4, 14, 0], chest: [-8, 20, 6], neck: [6, -40, 0],
    arm_r: [44, 0, 118], forearm_r: [-84, 0, 0], hand_r: [40, 0, 0],
    arm_l: [-80, -28, -6], forearm_l: [-12, 0, 0], hand_l: [-6, 0, 0],
  }));
  clip('throw_windup', 12, 'hold', [[0, HOLD], [8, add(WINDUP, { arm_r: [-6, 0, 4], chest: [0, 2, 0] }), IO], [12, WINDUP, IO]]);
  TIMES.throw_windup = {};

  const release = S(stance({ drop: 3.0, rz: -2.0, twist: -12, r: { z: 4.5, s: 4, toe: 8 }, l: { z: -6.5, s: 5 } }), pose({
    hips: [0, -12, 0], waist: [8, -16, 0], chest: [16, -22, 0], neck: [-20, 46, 0],
    arm_r: [-150, 18, 10], forearm_r: [-18, 0, 0], hand_r: [-10, 0, 0],
    arm_l: [16, 0, -20], forearm_l: [-40, 0, 0],
  }));
  const follow = S(stance({ drop: 3.2, rz: -2.6, twist: -14, r: { z: 3.5, s: 4, toe: 10 }, l: { z: -6.5, s: 5 } }), pose({
    hips: [0, -14, 0], waist: [14, -20, 0], chest: [22, -26, -4], neck: [-28, 50, 0],
    arm_r: [-64, -34, -10], forearm_r: [-30, 0, 0], hand_r: [6, 0, 0],
    arm_l: [24, 0, -22], forearm_l: [-46, 0, 0],
  }));
  const back = S(stance({ drop: 1.4, rz: -1.2, twist: -5, r: { z: 1.5 }, l: { z: -3.5 } }), pose({
    hips: [0, -5, 0], waist: [5, -6, 0], chest: [6, -8, 0], neck: [-8, 16, 0],
    arm_r: [-24, -6, 4], forearm_r: [-24, 0, 0],
    arm_l: [6, 0, -8], forearm_l: [-16, 0, 0],
  }));
  clip('grab_throw', 14, 'once', [[0, WINDUP], [2, add(WINDUP, { chest: [2, -8, 0], waist: [0, -4, 0], arm_r: [-10, 0, 0] }), IQ], [4, release, IC], [7, follow, OQ], [10, back, IO], [14, REST_POSE, IO]]);
  TIMES.grab_throw = { hit: [4], events: { release: 4 } };
}

// =================================================================== 13 ground pound
{
  const up = S(stance({ drop: -0.8, r: { z: 0.5, s: 5, toe: 6 }, l: { z: -0.5, s: 5, toe: 6 } }), pose({
    waist: [-6, 0, 0], chest: [-12, 0, 0], neck: [10, 0, 0],
    arm_r: [-188, 0, -10], forearm_r: [-26, 0, 0], hand_r: [18, 0, 0],
    arm_l: [-188, 0, 10], forearm_l: [-26, 0, 0], hand_l: [18, 0, 0],
  }));
  let hit = S(stance({ drop: 8.5, rz: 0.4, r: { z: -1.0, s: 10 }, l: { z: -1.0, s: 10 } }), pose({
    waist: [34, 0, 0], chest: [40, 0, 0], neck: [-56, 0, 0],
    arm_r: [-70, 0, -6], forearm_r: [0, 0, 0], hand_r: [8, 0, 0],
    arm_l: [-70, 0, 6], forearm_l: [0, 0, 0], hand_l: [8, 0, 0],
  }), pose({}, { shoulder_r: [0, -2.5, -1.2], shoulder_l: [0, -2.5, -1.2] }));
  hit = reachDown(reachDown(hit, 'r', 1), 'l', 1);
  const sink = add(hit, { waist: [2, 0, 0], chest: [1, 0, 0] }, { root: [0, -0.5, 0] });
  const push = add(S(stance({ drop: 8.0, rz: 0.4, r: { z: -1.0, s: 10 }, l: { z: -1.0, s: 10 } }), pose({
    waist: [24, 0, 0], chest: [22, 0, 0], neck: [-34, 0, 0],
    arm_r: [-40, 0, -2], forearm_r: [-30, 0, 0], hand_r: [8, 0, 0],
    arm_l: [-40, 0, 2], forearm_l: [-30, 0, 0], hand_l: [8, 0, 0],
  })), {});
  const half = S(stance({ drop: 2.6, rz: 0.2, r: { z: -0.5, s: 6 }, l: { z: -0.5, s: 6 } }), pose({
    waist: [10, 0, 0], chest: [6, 0, 0], neck: [-12, 0, 0], shoulder_r: [0, 0, -3], shoulder_l: [0, 0, 3],
    arm_r: [-14, 0, 6], forearm_r: [-22, 0, 0], arm_l: [-14, 0, -6], forearm_l: [-22, 0, 0],
  }));
  const top = S(stance({ drop: -0.3, r: { s: 2 }, l: { s: 2 } }), pose({
    waist: [-1, 0, 0], chest: [-2, 0, 0], neck: [2, 0, 0], shoulder_r: [0, 0, 1.5], shoulder_l: [0, 0, -1.5],
    arm_r: [2, 0, 4], forearm_r: [-8, 0, 0], arm_l: [2, 0, -4], forearm_l: [-8, 0, 0],
  }));
  clip('ground_pound', 30, 'once', [[0, REST_POSE], [8, up, IO], [12, hit, IC], [14, sink, OQ], [17, hit, IO], [20, push, IO], [25, half, OQ], [28, top, IO], [30, REST_POSE, IO]], ['shoulder_r', 'shoulder_l']);
  TIMES.ground_pound = { hit: [12] };
}

// =================================================================== 14-16 thrusters (airborne -- no foot contact)
{
  const charge = pose({
    waist: [8, -6, 0], chest: [10, -16, -12], neck: [-38, 14, 0],
    arm_r: [36, 6, 12], forearm_r: [-58, 0, 0], hand_r: [10, 0, 0],
    arm_l: [42, 0, -14], forearm_l: [-70, 0, 0], hand_l: [10, 0, 0],
    thigh_r: [22, 0, 3], shin_r: [34, 0, 0], foot_r: [18, 0, 0],
    thigh_l: [-14, 0, -3], shin_l: [52, 0, 0], foot_l: [10, 0, 0],
  }, { root: [0, 2, 0] });
  charge.r.root = [26, 0, 0];
  clip('thruster_charge', 12, 'hold', [[0, REST_POSE], [6, add(charge, { root: [-6, 0, 0], chest: [-4, 6, 4] }), IO], [12, charge, OQ]]);
  TIMES.thruster_charge = {};

  const rise = pose({
    waist: [-2, 0, 0], chest: [-4, 0, 0], neck: [-14, 0, 0],
    arm_r: [14, 0, 7], forearm_r: [-6, 0, 0], hand_r: [-12, 0, 0],
    arm_l: [14, 0, -7], forearm_l: [-6, 0, 0], hand_l: [-12, 0, 0],
    thigh_r: [2, 0, 0.5], shin_r: [3, 0, 0], foot_r: [24, 0, 0],
    thigh_l: [2, 0, -0.5], shin_l: [3, 0, 0], foot_l: [24, 0, 0],
  });
  clip('thruster_rise', 10, 'hold', [[0, REST_POSE], [5, add(rise, { thigh_r: [-8, 0, 0], shin_r: [14, 0, 0], thigh_l: [-6, 0, 0], shin_l: [10, 0, 0], arm_r: [-4, 0, 3], arm_l: [-4, 0, -3] }), IO], [10, rise, OQ]]);
  TIMES.thruster_rise = {};

  const dive = pose({
    waist: [-4, 0, 0], chest: [-8, 0, 0], neck: [10, 0, 0],
    arm_r: [-168, 0, -6], forearm_r: [-34, 0, 0], hand_r: [16, 0, 0],
    arm_l: [-168, 0, 6], forearm_l: [-34, 0, 0], hand_l: [16, 0, 0],
    thigh_r: [-62, 0, 6], shin_r: [84, 0, 0], foot_r: [-12, 0, 0],
    thigh_l: [-50, 0, -6], shin_l: [72, 0, 0], foot_l: [-12, 0, 0],
  });
  clip('thruster_dive', 8, 'hold', [[0, REST_POSE], [4, add(dive, { arm_r: [26, 0, 4], arm_l: [26, 0, -4], thigh_r: [20, 0, 0], thigh_l: [16, 0, 0] }), IO], [8, dive, OQ]]);
  TIMES.thruster_dive = {};
  TIMES.__dive = dive;
}

// =================================================================== 17 slam landing
{
  const dive = TIMES.__dive; delete TIMES.__dive;
  // left foot planted forward, right knee down on the ground behind, both fists on the ground
  const legsL = legIK('l', 11, 0, 3, -6.5, 8);
  let crouch = pose({
    ...legsL,
    thigh_r: [-36, 0, 9], shin_r: [126, 0, 0], foot_r: [-90, 0, 0],
    waist: [34, 0, 0], chest: [38, -4, 0], neck: [-54, 4, 0],
    arm_r: [-62, 0, -4], forearm_r: [0, 0, 0], hand_r: [8, 0, 0],
    arm_l: [-62, 0, 4], forearm_l: [0, 0, 0], hand_l: [8, 0, 0],
  }, { root: [0, -7, 0], shoulder_r: [0, -2.5, -1.2], shoulder_l: [0, -2.5, -1.2] });
  crouch = reachDown(reachDown(crouch, 'r', 1), 'l', 1);
  const settle = add(crouch, { waist: [2, 0, 0], chest: [2, 0, 0] }, { root: [0, -0.5, 0] });
  const legsL2 = legIK('l', 13.5, 0, 3, -5.5, 7);
  const push = pose({
    ...legsL2,
    thigh_r: [-4, 0, 6], shin_r: [70, 0, 0], foot_r: [-30, 0, 0],
    waist: [16, 0, 0], chest: [10, -2, 6], neck: [-18, 0, 0], shoulder_r: [0, 0, 4], shoulder_l: [0, 0, 2],
    arm_r: [-24, 0, 4], forearm_r: [-30, 0, 0], arm_l: [-20, 0, -6], forearm_l: [-26, 0, 0],
  }, { root: [0, -4.5, 0] });
  const stand = S(stance({ drop: 1.4, r: { z: 1.5, s: 4 }, l: { z: -2.5, s: 4 } }), pose({
    waist: [5, 0, 0], chest: [2, 2, -5], neck: [-5, 0, 0], shoulder_r: [0, 0, -2], shoulder_l: [0, 0, -3],
    arm_r: [-6, 0, 6], forearm_r: [-16, 0, 0], arm_l: [-6, 0, -5], forearm_l: [-16, 0, 0],
  }));
  const tall = S(stance({ drop: -0.3, r: { s: 2 }, l: { s: 2 } }), pose({ chest: [-1.5, 0, 1.5], shoulder_r: [0, 0, 1], shoulder_l: [0, 0, -1], arm_r: [1, 0, 4], arm_l: [1, 0, -4], forearm_r: [-7, 0, 0], forearm_l: [-7, 0, 0] }));
  clip('slam_land', 28, 'once', [[0, dive], [2, crouch, IC], [4, settle, OQ], [10, crouch, IO], [17, push, IO], [23, stand, IO], [26, tall, IO], [28, REST_POSE, IO]], ['shoulder_r', 'shoulder_l']);
  TIMES.slam_land = { hit: [2] };
}

// =================================================================== 18 part eject
{
  const jolt = S(stance({ drop: 1.4, rz: 2.2, twist: 6, r: { z: 3.0, s: 3 }, l: { z: 1.0, s: 3 } }), pose({
    hips: [0, 6, 0], waist: [-8, 10, 3], chest: [-14, 14, 6], neck: [12, -18, 0],
    arm_r: [26, 0, 30], forearm_r: [-24, 0, 0], hand_r: [-20, 0, 0],
    arm_l: [-24, 0, -26], forearm_l: [-34, 0, 0], hand_l: [-14, 0, 0],
  }));
  const step = S(stance({ drop: 1.2, rz: 3.2, twist: 4, r: { z: 6.5, s: 4, lift: 2.5 }, l: { z: 1.0, s: 3 } }), pose({
    hips: [0, 4, 0], waist: [-4, 6, 2], chest: [-8, 8, 4], neck: [6, -10, 0],
    arm_r: [10, 0, 26], forearm_r: [-20, 0, 0],
    arm_l: [-16, 0, -20], forearm_l: [-28, 0, 0],
  }));
  const plant = S(stance({ drop: 2.0, rz: 3.6, twist: 2, r: { z: 7.0, s: 4 }, l: { z: 1.0, s: 3 } }), pose({
    hips: [0, 2, 0], waist: [2, 3, 0], chest: [2, 4, 1], neck: [-2, -6, 0],
    arm_r: [-6, 0, 14], forearm_r: [-22, 0, 0],
    arm_l: [-6, 0, -12], forearm_l: [-22, 0, 0],
  }));
  const back = S(stance({ drop: 0.6, rz: 1.6, r: { z: 3.0, s: 2 }, l: { z: 0.5, s: 2 } }), pose({
    waist: [1, 1, 0], chest: [1, 1, 0], arm_r: [-2, 0, 6], forearm_r: [-10, 0, 0], arm_l: [-2, 0, -6], forearm_l: [-10, 0, 0],
  }));
  clip('part_eject', 16, 'once', [[0, REST_POSE], [2, jolt, OC], [5, step, IO], [8, plant, IQ], [12, back, IO], [16, REST_POSE, IO]]);
  TIMES.part_eject = { hit: [2] };
}

// =================================================================== 19 part dock
{
  const ready = S(stance({ drop: 1.4, r: { z: 0.5, s: 6 }, l: { z: -0.5, s: 6 } }), pose({
    waist: [-2, 0, 0], chest: [-6, 0, 0], neck: [-28, 0, 0],
    arm_r: [-4, 0, 18], forearm_r: [-10, 0, 0], hand_r: [-6, 0, 0],
    arm_l: [-4, 0, -18], forearm_l: [-10, 0, 0], hand_l: [-6, 0, 0],
  }));
  const still = add(ready, { chest: [-0.6, 0, 0], neck: [-1, 0, 0], arm_r: [0, 0, 0.6], arm_l: [0, 0, -0.6] });
  const lock = add(ready, { chest: [-3, 0, 0], neck: [6, 0, 0], arm_r: [0, 0, 4], arm_l: [0, 0, -4], forearm_r: [-6, 0, 0], forearm_l: [-6, 0, 0] },
    { shoulder_r: [0, 1.4, 0], shoulder_l: [0, 1.4, 0], root: [0, 0.4, 0] });
  const drop = add(ready, { chest: [1.5, 0, 0], neck: [10, 0, 0] }, { shoulder_r: [0, -0.4, 0], shoulder_l: [0, -0.4, 0], root: [0, -0.5, 0] });
  const keys = [[0, REST_POSE], [6, ready, IO], [15, still, IO], [24, ready, IO], [25, lock, OQ], [27, drop, IO], [30, REST_POSE, IO]];
  // shoulders: rest position 0 at the ends
  clip('part_dock', 30, 'once', keys, ['shoulder_r', 'shoulder_l']);
  TIMES.part_dock = { events: { lock: 24 } };
}

// =================================================================== 20 hydraulic brace (crossed arms)
{
  const brace = S(stance({ drop: 3.4, rz: 0.6, r: { z: 1.5, s: 11 }, l: { z: -1.5, s: 11 } }), pose({
    waist: [6, 0, 0], chest: [10, 0, 0], neck: [-14, 0, 0],
    arm_r: [-74, -40, 0], forearm_r: [-104, 0, 0], hand_r: [-6, 0, 0],
    arm_l: [-82, 40, 0], forearm_l: [-104, 0, 0], hand_l: [-6, 0, 0],
  }));
  brace.r.forearm_r = [-86, -50, 0];
  brace.r.forearm_l = [-86, 50, 0];
  clip('hydraulic_brace', 12, 'hold', [[0, REST_POSE], [7, add(brace, { arm_r: [10, 0, 6], arm_l: [10, 0, -6] }, { root: [0, 0.8, 0] }), IO], [12, brace, OB]]);
  TIMES.hydraulic_brace = {};
}

// =================================================================== 21 mega beam
{
  const SW = 35; // waist yaw of the sweep: +SW = turned to the model's RIGHT
  const open = S(stance({ drop: 1.2, rz: 0.4, r: { z: 1, s: 6 }, l: { z: -1, s: 6 } }), pose({
    waist: [-4, 0, 0], chest: [-14, 0, 0], neck: [8, 0, 0],
    arm_r: [18, 0, 34], forearm_r: [-12, 0, 0], hand_r: [-10, 0, 0],
    arm_l: [18, 0, -34], forearm_l: [-12, 0, 0], hand_l: [-10, 0, 0],
  }), pose({}, { shoulder_r: [0, 0, 1.2], shoulder_l: [0, 0, 1.2] }));
  const fireBase = S(stance({ drop: 2.6, rz: 0.8, r: { z: 2, s: 9 }, l: { z: -2.5, s: 9 } }), pose({
    waist: [4, 0, 0], chest: [-6, 0, 0], neck: [2, 0, 0],
    arm_r: [22, 0, 38], forearm_r: [-16, 0, 0], hand_r: [-14, 0, 0],
    arm_l: [22, 0, -38], forearm_l: [-16, 0, 0], hand_l: [-14, 0, 0],
  }), pose({}, { shoulder_r: [0, 0, 1.2], shoulder_l: [0, 0, 1.2] }));
  const at = (yaw, jit = 0) => add(fireBase, { waist: [0, yaw, 0], chest: [jit, yaw * 0.12, 0], neck: [0, -yaw * 0.3, 0], arm_r: [jit * 2, 0, 0], arm_l: [jit * 2, 0, 0] });
  const close = S(stance({ drop: 1.0, rz: 0.2, r: { z: 0.5, s: 4 }, l: { z: -0.5, s: 4 } }), pose({
    waist: [3, 0, 0], chest: [2, 0, 0], neck: [-3, 0, 0],
    arm_r: [4, 0, 14], forearm_r: [-12, 0, 0], arm_l: [4, 0, -14], forearm_l: [-12, 0, 0],
  }));
  clip('mega_beam', 90, 'once', [
    [0, REST_POSE], [8, open, IO], [14, at(SW, -2), IO], [16, at(SW), OQ],
    [31, at(0, 0.6), IO], [46, at(-SW), IO], [61, at(0, 0.6), IO], [76, at(0), IO],
    [82, close, IO], [90, REST_POSE, IO],
  ], ['shoulder_r', 'shoulder_l']);
  TIMES.mega_beam = { hit: [16], events: { open: 0, beam_start: 16, beam_end: 76 }, sweep_waist_yaw: { 14: SW, 16: SW, 46: -SW, 76: 0, note: '+ = turned to the model right (MC yaw offset +)' } };
}

// =================================================================== 22 overload charge
{
  const OL = S(stance({ drop: 2.6, rz: 0.2, r: { z: 1, s: 8 }, l: { z: -1, s: 8 } }), pose({
    waist: [8, 0, 0], chest: [10, 0, 0], neck: [-16, 0, 0], shoulder_r: [0, 0, -4], shoulder_l: [0, 0, 4],
    arm_r: [6, 0, 20], forearm_r: [-26, 0, 0], hand_r: [34, 0, 0],
    arm_l: [6, 0, -20], forearm_l: [-26, 0, 0], hand_l: [34, 0, 0],
  }));
  const shake = d => add(OL, { chest: [d * 0.6, d * 0.4, 0], arm_r: [0, 0, d], arm_l: [0, 0, -d], forearm_r: [-d, 0, 0], forearm_l: [-d, 0, 0] });
  clip('overload_charge', 20, 'hold', [[0, REST_POSE], [6, add(OL, { chest: [-8, 0, 0], waist: [-3, 0, 0], neck: [6, 0, 0], arm_r: [0, 0, 8], arm_l: [0, 0, -8] }), IO],
    [12, OL, OQ], [14, shake(1.4), IO], [15, shake(-1.4), LIN], [16, shake(1.2), LIN], [17, shake(-1.2), LIN], [18, shake(0.8), LIN], [19, shake(-0.5), LIN], [20, OL, LIN]],
  ['shoulder_r', 'shoulder_l']);
  TIMES.overload_charge = {};
}

// =================================================================== 24 idle
{
  const sh = (s) => { // weight shift: hips move s px toward the model's right (feet stay put)
    const a = Math.asin(s / 15) * D;
    return { hipsP: [-s, 0, 0], thigh_r: [0, 0, 1.2 + a], thigh_l: [0, 0, -1.2 + a], foot_r: [-1, 0, -a], foot_l: [-1, 0, -a] };
  };
  const mk = (s, ex = {}, exP = {}) => {
    const w = sh(s);
    return pose({ thigh_r: w.thigh_r, thigh_l: w.thigh_l, foot_r: w.foot_r, foot_l: w.foot_l, waist: [0, 0, s * 1.6], ...ex }, { hips: w.hipsP, ...exP });
  };
  const k0 = pose({}, { hips: [0, 0, 0] });
  const k15 = mk(0.5, { chest: [-1.2, 1.2, -0.8], neck: [0.8, 0, 0], arm_r: [-0.8, 0, 3.2], arm_l: [-0.8, 0, -3.2], forearm_r: [-5, 0, 0], forearm_l: [-5, 0, 0], shoulder_r: [0, 0, -0.6], shoulder_l: [0, 0, 0.6] }, { root: [0, -0.15, 0] });
  const k30 = mk(0, { chest: [0, 0, 0] });
  const k32 = mk(-0.1, { arm_r: [-3, -4, 5.5], forearm_r: [-12, 0, 0], hand_r: [-6, 0, 0], chest: [0.3, -1.2, 0] });
  const k33 = mk(-0.15, { arm_r: [-2, -3, 4.5], forearm_r: [-9, 0, 0], hand_r: [-3, 0, 0], chest: [0.2, -1, 0] });
  const k36 = mk(-0.2, { arm_r: [0, 0, 2.5], forearm_r: [-4, 0, 0], chest: [0, -0.5, 0] });
  const k45 = mk(-0.5, { chest: [-1.2, -1.2, 0.8], neck: [0.8, 0, 0], arm_r: [-0.8, 0, 3.2], arm_l: [-0.8, 0, -3.2], forearm_r: [-5, 0, 0], forearm_l: [-5, 0, 0], shoulder_r: [0, 0, -0.6], shoulder_l: [0, 0, 0.6] }, { root: [0, -0.15, 0] });
  clip('idle', 60, 'loop', [[0, k0], [15, k15, IO], [30, k30, IO], [32, k32, OQ], [33, k33, LIN], [36, k36, IO], [45, k45, IO], [60, k0, IO]], ['shoulder_r', 'shoulder_l']);
  TIMES.idle = {};
}

// =================================================================== 25 walk (same leg phase: tick 0 = right heel strike, 16 = left)
{
  const L = 32, N = 8;
  const thigh = [-24, -16, -4, 8, 18, 2, -14, -22];
  const shin = [4, 10, 6, 6, 14, 38, 48, 16];
  const foot = [8, 2, -2, -6, -14, -22, -20, 4];
  const arm = [18, 12, 2, -10, -18, -12, -2, 10];       // + = back (right arm back on the right heel strike)
  const fore = [-8, -10, -13, -18, -24, -18, -13, -10];
  const target = [-1.1, 9, 9, 9, -1.1, 9, 9, 9]; // 9 = no extra dip (grounded height) // wanted root height (px): down on each heel strike
  const sway = [-1.2, -1.8, -1.6, -0.6, 1.2, 1.8, 1.6, 0.6]; // root z: - = top tilts to the right (over the right leg)
  const twist = [-5, -3, 0, 3, 5, 3, 0, -3];
  const lean = [3.5, 3, 1.5, 1.5, 3.5, 3, 1.5, 1.5];
  const shift = (a, k) => a.map((_, i) => a[(i + k) % a.length]);
  const thL = shift(thigh, 4), shL = shift(shin, 4), ftL = shift(foot, 4), arL = shift(arm, 4), foL = shift(fore, 4);
  const keys = [];
  for (let i = 0; i < N; i++) {
    let ps = pose({
      thigh_r: [thigh[i], 0, 1.2], shin_r: [shin[i], 0, 0], foot_r: [foot[i], 0, 0],
      thigh_l: [thL[i], 0, -1.2], shin_l: [shL[i], 0, 0], foot_l: [ftL[i], 0, 0],
      arm_r: [arm[i], 0, 3.5], forearm_r: [fore[i], 0, 0], arm_l: [arL[i], 0, -3.5], forearm_l: [foL[i], 0, 0],
      hips: [0, twist[i], 0], waist: [lean[i] * 0.4, 0, sway[i] * 0.9], chest: [lean[i], -twist[i] * 1.2, -sway[i] * 0.3], neck: [-lean[i] * 0.8, twist[i] * 0.4, 0],
    });
    ps.r.root = [0, 0, sway[i]];
    // ground the lower foot at the natural (unbobbed) pose, then sink the hips by the dip with the stance knee bending (IK)
    ps.p.root = [0, 0, 0];
    const fr = boneMinY(ps, 'foot_r'), fl = boneMinY(ps, 'foot_l');
    const st = fr <= fl ? 'r' : 'l';
    const base = -Math.min(fr, fl); // root offset that puts the stance foot on the ground
    const y = Math.min(target[i], base);
    // stance ankle (side-plane, relative to the hip joint) at the unbobbed pose
    const th = rot(ps, 'thigh_' + st)[0], sn = rot(ps, 'shin_' + st)[0], ft = rot(ps, 'foot_' + st)[0];
    if (y < base) {
      const az = 9 * Math.sin(th / D) + 6 * Math.sin((th + sn) / D);
      const ay = -(9 * Math.cos(th / D) + 6 * Math.cos((th + sn) / D));
      const k = legIK(st, 18 + y, 0, 18 + base + ay, az, 1.2, twist[i]);
      const newT = k['thigh_' + st][0], newS = k['shin_' + st][0];
      ps.r['thigh_' + st] = [newT, 0, st === 'r' ? 1.2 : -1.2];
      ps.r['shin_' + st] = [newS, 0, 0];
      ps.r['foot_' + st] = [ft + (th + sn) - (newT + newS), 0, 0];
    }
    ps.p.root = [0, y, 0];
    // the other (trailing / swing) foot must not dip through the floor: bend its knee and roll it onto the toe first
    const sw = st === 'r' ? 'l' : 'r';
    for (let n = 0; n < 20 && boneMinY(ps, 'foot_' + sw) < -0.05; n++) {
      const t = rot(ps, 'thigh_' + sw), s = rot(ps, 'shin_' + sw), f = rot(ps, 'foot_' + sw);
      ps.r['thigh_' + sw] = [t[0] - 0.6, t[1], t[2]];
      ps.r['shin_' + sw] = [s[0] + 2, s[1], s[2]];
      ps.r['foot_' + sw] = [f[0] - 0.6, f[1], f[2]];
    }
    const m = Math.min(boneMinY(ps, 'foot_r'), boneMinY(ps, 'foot_l'));
    if (m < -0.05) ps.p.root = [0, y - m, 0];
    keys.push([i * L / N, ps, IO]);
  }
  keys.push([L, keys[0][1], IO]);
  keys[0] = [0, keys[0][1]];
  clip('walk', L, 'loop', keys);
  TIMES.walk = { events: { contact_r: 0, contact_l: 16 } };
}

// ------------------------------------------------------------------ missile_swarm: start / end on the current rest pose
function fixMissileSwarm(A) {
  const c = A[P + 'missile_swarm'];
  if (!c) return;
  for (const [b, ch] of Object.entries(c.bones)) {
    if (!ch.rotation || !REST[b]) continue;
    const keys = Object.keys(ch.rotation).sort((x, y) => parseFloat(x) - parseFloat(y));
    const first = keys[0], last = keys[keys.length - 1];
    const set = (k, v) => { if (Array.isArray(ch.rotation[k])) ch.rotation[k] = v.slice(); else ch.rotation[k].vector = v.slice(); };
    set(first, REST[b]);
    set(last, REST[b]);
    // a key just before the end that equals the old end pose is the "back to rest" key: rest too
    if (keys.length > 2) {
      const pen = keys[keys.length - 2];
      if (parseFloat(last) - parseFloat(pen) <= 0.31) set(pen, REST[b]);
    }
  }
}

// ------------------------------------------------------------------ write
function main() {
  const drop = process.argv.includes('--drop-obsolete');
  const raw = fs.readFileSync(FILE, 'utf8');
  const crlf = raw.includes('\r\n');
  const json = JSON.parse(raw);
  const A = json.animations;
  for (const n of Object.keys(CLIPS)) {
    if (PROTECTED.includes(n)) throw new Error('refusing to touch protected clip ' + n);
    A[P + n] = CLIPS[n].clip;
  }
  fixMissileSwarm(A);
  const removed = [];
  if (drop) for (const n of OBSOLETE) if (A[P + n]) { delete A[P + n]; removed.push(n); }
  let out = JSON.stringify(json, null, '\t');
  if (crlf) out = out.replace(/\n/g, '\r\n');
  fs.writeFileSync(FILE, out);

  // timing table
  const tj = JSON.parse(fs.readFileSync(TIMING, 'utf8'));
  if (drop) for (const n of OBSOLETE) delete tj.clips[n];
  for (const [n, c] of Object.entries(CLIPS)) {
    const t = TIMES[n] || {};
    const e = { kind: c.mode, length: c.mode === 'loop' ? c.len : c.len + TRANSITION, clip_length: c.len };
    if (t.hit) { e.hit = t.hit.map(h => h + TRANSITION); e.strike_keyframes = t.hit.slice(); }
    if (t.events) e.events = t.events;
    if (t.sweep_waist_yaw) e.sweep_waist_yaw = t.sweep_waist_yaw;
    if (n === 'walk') e.move_speed = (tj.clips.walk && tj.clips.walk.move_speed) || 0.09;
    tj.clips[n] = e;
  }
  tj.hit_note = 'hit = strike_keyframes + transition (ticks after the move starts, counting the 4-tick blend); strike_keyframes = ticks from the clip start';
  let tout = JSON.stringify(tj, null, '\t');
  const traw = fs.readFileSync(TIMING, 'utf8');
  if (traw.includes('\r\n')) tout = tout.replace(/\n/g, '\r\n');
  fs.writeFileSync(TIMING, tout);
  console.log('clips written:', Object.keys(CLIPS).join(', '));
  console.log(drop ? 'removed: ' + (removed.join(', ') || 'none') : 'obsolete clips kept (pass --drop-obsolete to remove)');
}

module.exports = { CLIPS, REST, boneMinY, pose, S, add, legIK, stance, reachDown, handTip };
if (require.main === module) main();
