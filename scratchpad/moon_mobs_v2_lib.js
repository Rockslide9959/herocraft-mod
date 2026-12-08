// v0.18.2 Moon mob redesign: shared by moon_mobs_v2.js. A mob = the player model (64x64 logical UV, painted at 2x) + extra boxes hung on
// its limbs (UV packed into the lower half of the 64x128 logical texture, i.e. a 128x256 png). Paints, emits the Java mesh, previews.
'use strict';
const fs = require('fs'), path = require('path'), PNG = require('./pnglib.js');
const hex = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16));
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * Math.max(0, Math.min(1, t)));
const mul = (c, k) => c.map(v => v * k);
function hash(x, y, s) { let h = (x * 374761393 + y * 668265263 + s * 1442695041) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }
const TW = 128, TH = 256;
const PIV = { head: [0, 0, 0], body: [0, 0, 0], arm_r: [-5, 2, 0], arm_l: [5, 2, 0], leg_r: [-1.9, 12, 0], leg_l: [1.9, 12, 0] };
const JAVA = { head: 'head', body: 'body', arm_r: 'right_arm', arm_l: 'left_arm', leg_r: 'right_leg', leg_l: 'left_leg' };
const SKIN = { // base uv, outer uv, from, size, outer inflate
  head: [[0, 0], [32, 0], [-4, -8, -4], [8, 8, 8], 0.5], body: [[16, 16], [16, 32], [-4, 0, -2], [8, 12, 4], 0.25],
  arm_r: [[40, 16], [40, 32], [-3, -2, -2], [4, 12, 4], 0.25], arm_l: [[32, 48], [48, 48], [-1, -2, -2], [4, 12, 4], 0.25],
  leg_r: [[0, 16], [0, 32], [-2, 0, -2], [4, 12, 4], 0.25], leg_l: [[16, 48], [0, 48], [-2, 0, -2], [4, 12, 4], 0.25],
};
const faces = (u, v, w, h, d) => ({ up: [u + d, v, w, d], down: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + 2 * d + w, v + d, w, h] });
// the point of a face at s,t in 0..1 (texture right / down), in box space
const spot = { front: (s, t, w, h, d) => [s * w, t * h, 0], back: (s, t, w, h, d) => [w - s * w, t * h, d], right: (s, t, w, h, d) => [0, t * h, d - s * d], left: (s, t, w, h, d) => [w, t * h, s * d],
  up: (s, t, w, h, d) => [s * w, 0, d - t * d], down: (s, t, w, h, d) => [s * w, h, d - t * d] };

/** bones: {name, parent, at:[x,y,z], rot:[x,y,z], boxes:[{id, from, size, grow?}]} ; a bone may hang on another bone. */
function pack(bones) {
  const all = []; bones.forEach(b => b.boxes.forEach(q => all.push(q)));
  // same id = same texture
  const ids = new Map(); all.forEach(q => { if (!ids.has(q.id)) ids.set(q.id, q); });
  const list = [...ids.values()].sort((a, b) => (b.size[1] + b.size[2]) - (a.size[1] + a.size[2]));
  let x = 0, y = 64, row = 0;
  for (const q of list) {
    const [w, h, d] = q.size, W = Math.ceil(2 * (w + d)), H = Math.ceil(h + d);
    if (x + W > 64) { x = 0; y += row; row = 0; }
    q.uv = [x, y]; x += W; row = Math.max(row, H);
    if (y + H > 128) throw new Error('texture full at ' + q.id);
  }
  all.forEach(q => { q.uv = ids.get(q.id).uv; if (q.size.join() !== ids.get(q.id).size.join()) throw new Error('size of ' + q.id); });
  return list;
}
function paint(mob) {
  const tex = Buffer.alloc(TW * TH * 4), glow = Buffer.alloc(TW * TH * 4);
  const put = (b, x, y, c) => { const i = (y * TW + x) * 4; for (let k = 0; k < 3; k++) b[i + k] = Math.max(0, Math.min(255, Math.round(c[k]))); b[i + 3] = 255; };
  const list = pack(mob.bones);
  const box = (base, fs2, size, from, round, fn) => {
    const [w, h, d] = size;
    for (const [f, [fu, fv, fw, fh]] of Object.entries(fs2)) {
      const X = Math.round(fw * 2), Y = Math.round(fh * 2), side = f !== 'up' && f !== 'down';
      for (let y = 0; y < Y; y++) for (let x = 0; x < X; x++) {
        const l = spot[f]((x + 0.5) / X, (y + 0.5) / Y, w, h, d);
        const gx = Math.round(fu * 2) + x, gy = Math.round(fv * 2) + y;
        const c = { ...base, f, x, y, w: X, h: Y, gx, gy, side, p: l.map((v, i) => v + from[i]) };
        const r = fn(c); if (!r) continue;
        const [col, g, flat] = r;
        if (col) {
          const ex = Math.abs((x + 0.5) / X - 0.5) * 2;
          let k = f === 'up' ? 1.08 : f === 'down' ? 0.6 : (f === 'front' ? 1.04 : f === 'back' ? 0.97 : 0.94);
          if (round && side) k *= (1.04 - 0.2 * ex * ex) * (1.06 - 0.18 * (y / Y));
          if (!round) { if (side && y === 0) k *= 1.12; if (side && Y > 2 && y === Y - 1) k *= 0.78; if (X > 3 && x === X - 1) k *= 0.9; }
          if (flat) k = 1;
          const lit = mul(col, k);
          put(tex, gx, gy, k < 1 && !flat ? mix(lit, [lit[0] * 0.9, lit[1] * 0.95, lit[2] * 1.08], (1 - k) * 2) : lit);
        }
        if (g) put(glow, gx, gy, g);
      }
    }
  };
  for (const [part, [b, o, from, size]] of Object.entries(SKIN)) for (const layer of ['base', 'outer']) {
    const [u, v] = layer === 'base' ? b : o, L = part.endsWith('_l'), R = part.endsWith('_r');
    box({ part, layer, limb: part.slice(0, 3) }, faces(u, v, ...size), size, from.map((q, i) => q + PIV[part][i]), true, c => {
      c.m = L ? c.w - 1 - c.x : c.x; // 0 at the outer side on the front face of either limb
      c.out = (R && c.f === 'right') || (L && c.f === 'left'); c.in = (R && c.f === 'left') || (L && c.f === 'right');
      return mob.skin(c);
    });
  }
  for (const q of list) box({ id: q.id }, faces(...q.uv, ...q.size), q.size, [0, 0, 0], false, mob.extra);
  return { tex, glow };
}
const n = v => (Number.isInteger(v) ? v + '' : +v.toFixed(3) + '') + 'f';
function java(mob) {
  let s = `\t/** ${mob.doc} */\n\tprivate static void ${mob.fn}(PartDefinition root) {\n`;
  for (const p of ['head', 'body', 'arm_r', 'arm_l', 'leg_r', 'leg_l']) if (mob.bones.some(b => b.parent === p)) s += `\t\tPartDefinition ${p.replace(/_(.)/, (a, c) => c.toUpperCase())} = root.getChild("${JAVA[p]}");\n`;
  const v = x => x.replace(/_(.)/g, (a, c) => c.toUpperCase());
  for (const b of mob.bones) {
    const kids = mob.bones.some(q => q.parent === b.name);
    s += `\t\t${kids ? `PartDefinition ${v(b.name)} = ` : ''}${v(b.parent)}.addOrReplaceChild("${b.name}", CubeListBuilder.create()`;
    for (const q of b.boxes) s += `\n\t\t\t\t.texOffs(${q.uv.join(', ')}).addBox(${q.from.map(n).join(', ')}, ${q.size.map(n).join(', ')}${q.grow ? `, new CubeDeformation(${n(q.grow)})` : ''})`;
    const r = b.rot || [0, 0, 0];
    s += `,\n\t\t\t\t${r.some(x => x) ? `PartPose.offsetAndRotation(${[...b.at, ...r].map(n).join(', ')})` : `PartPose.offset(${b.at.map(n).join(', ')})`});\n`;
  }
  return s + '\t}\n';
}
// ---------------------------------------------------------------- pose + preview
const mm = (a, b) => { const r = []; for (let i = 0; i < 3; i++) for (let j = 0; j < 4; j++) r.push(a[i * 4] * b[j] + a[i * 4 + 1] * b[4 + j] + a[i * 4 + 2] * b[8 + j] + (j === 3 ? a[i * 4 + 3] : 0)); return r; };
const xf = (m, p) => [0, 1, 2].map(i => m[i * 4] * p[0] + m[i * 4 + 1] * p[1] + m[i * 4 + 2] * p[2] + m[i * 4 + 3]);
function part(at, r = [0, 0, 0]) { // translate, then Rz * Ry * Rx (ModelPart.translateAndRotate)
  const [cx, sx, cy, sy, cz, sz] = [Math.cos(r[0]), Math.sin(r[0]), Math.cos(r[1]), Math.sin(r[1]), Math.cos(r[2]), Math.sin(r[2])];
  return [cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx, at[0], sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx, at[1], -sy, cy * sx, cy * cx, at[2]];
}
/** Every box of the posed mob: {m, from, size, uv, grow, limb, id}. pose: part -> {at, r}; bone -> added rotation */
function boxes(mob, pose) {
  const M = {}, out = [];
  for (const k of Object.keys(PIV)) { M[k] = part(pose[k].at, pose[k].r); const [b, o, from, size, g] = SKIN[k]; out.push({ m: M[k], from, size, uv: b, grow: 0, limb: k, id: k }); out.push({ m: M[k], from, size, uv: o, grow: g, limb: k, id: k + '+', outer: true }); }
  const limb = {}; Object.keys(PIV).forEach(k => limb[k] = k);
  for (const b of mob.bones) {
    const add = (pose.bones || {})[b.name] || [0, 0, 0];
    M[b.name] = mm(M[b.parent], part(b.at, (b.rot || [0, 0, 0]).map((v, i) => v + add[i]))); limb[b.name] = limb[b.parent];
    for (const q of b.boxes) out.push({ m: M[b.name], from: q.from, size: q.size, uv: q.uv, grow: q.grow || 0, limb: limb[b.name], id: q.id, bone: b.name, extra: true });
  }
  return out;
}
function render(mob, t, pose, yaw, pitch, W, H, sc, img, ox, oy, bg) {
  const SS = 2, w = W * SS, h = H * SS, z = new Float32Array(w * h).fill(1e9), px = new Float32Array(w * h * 3);
  for (let i = 0; i < w * h; i++) px.set(bg, i * 3);
  const cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch);
  const view = p => { const x = p[0] * cy + p[2] * sy, z1 = -p[0] * sy + p[2] * cy, y = p[1] - 8; return [x, y * cp - z1 * sp, y * sp + z1 * cp]; };
  for (const b of boxes(mob, pose)) {
    const g = b.grow, F = b.from.map(v => v - g), S = b.size.map(v => v + 2 * g), uv = faces(...b.uv, ...b.size);
    for (const f of Object.keys(uv)) {
      const P = [[0, 0], [1, 0], [0, 1]].map(([s, q]) => view(xf(b.m, spot[f](s, q, ...S).map((v, i) => v + F[i])))).map(p => [(p[0] * sc + W / 2) * SS, (p[1] * sc + H / 2) * SS, p[2]]);
      const e1 = [0, 1, 2].map(i => P[1][i] - P[0][i]), e2 = [0, 1, 2].map(i => P[2][i] - P[0][i]), det = e1[0] * e2[1] - e1[1] * e2[0];
      if (Math.abs(det) < 1e-6) continue;
      const nn = [e1[1] * e2[2] * 1 - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2], det];
      const wn = { up: [0, -1, 0], down: [0, 1, 0], front: [0, 0, -1], back: [0, 0, 1], left: [1, 0, 0], right: [-1, 0, 0] }[f]; const o0 = xf(b.m, [0, 0, 0]); const N = xf(b.m, wn).map((v, i) => v - o0[i]);
      const dot = (a, c) => a[0] * c[0] + a[1] * c[1] + a[2] * c[2], L1 = [0.16, -0.81, -0.57], L2 = [-0.16, -0.81, 0.57];
      const lit = Math.min(1, 0.4 + 0.6 * (Math.max(0, dot(N, L1)) + Math.max(0, dot(N, L2))));
      const xs = [P[0][0], P[1][0], P[2][0], P[1][0] + e2[0]], ys = [P[0][1], P[1][1], P[2][1], P[1][1] + e2[1]];
      const [fu, fv, fw, fh] = uv[f];
      for (let y = Math.max(0, Math.floor(Math.min(...ys))); y <= Math.min(h - 1, Math.max(...ys)); y++) for (let x = Math.max(0, Math.floor(Math.min(...xs))); x <= Math.min(w - 1, Math.max(...xs)); x++) {
        const dx = x + 0.5 - P[0][0], dy = y + 0.5 - P[0][1], s = (dx * e2[1] - dy * e2[0]) / det, q = (e1[0] * dy - e1[1] * dx) / det;
        if (s < 0 || q < 0 || s >= 1 || q >= 1) continue;
        const d = P[0][2] + s * e1[2] + q * e2[2], i = y * w + x; if (d >= z[i]) continue;
        const k = (Math.floor((fv + q * fh) * 2) * TW + Math.floor((fu + s * fw) * 2)) * 4;
        if (!t.tex[k + 3]) continue;
        z[i] = d; for (let a = 0; a < 3; a++) px[i * 3 + a] = Math.min(255, t.tex[k + a] * lit + (t.glow[k + 3] ? t.glow[k + a] : 0));
      }
    }
  }
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { const o = ((oy + y) * img.W + ox + x) * 4; for (let a = 0; a < 3; a++) { let v = 0; for (let j = 0; j < SS; j++) for (let i = 0; i < SS; i++) v += px[((y * SS + j) * w + x * SS + i) * 3 + a]; img.px[o + a] = v / SS / SS; } img.px[o + 3] = 255; }
}
module.exports = { hex, mix, mul, hash, PIV, SKIN, TW, TH, paint, java, boxes, render, xf, PNG };
