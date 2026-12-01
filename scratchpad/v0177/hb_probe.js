// probe: java-space world points (x + = model right, y up, z - = front) of hands / feet at clip ticks
const R = require('./hb_anim_render.js'); const M = require('./hb_moveset_anims.js');
const G = R.loadGeo();
const pt = (W, b, l) => [0, 1, 2].map(i => +(W[b][i * 4] * l[0] + W[b][i * 4 + 1] * l[1] + W[b][i * 4 + 2] * l[2] + W[b][i * 4 + 3]).toFixed(1));
const minY = (W, b) => { const c = G[b].cubes[0]; let m = 1e9; for (let i = 0; i < 8; i++) { const p = [i & 1 ? c.max[0] : c.min[0], i & 2 ? c.max[1] : c.min[1], i & 4 ? c.max[2] : c.min[2]]; m = Math.min(m, pt(W, b, p)[1]); } return m.toFixed(1); };
for (const a of process.argv.slice(2)) {
  const [n, ts] = a.split(':'); const clip = M.CLIPS[n].clip;
  for (const t of ts.split(',').map(Number)) {
    const W = R.solve(G, R.poseAt(clip, t));
    console.log(n, t, 'handR', pt(W, 'hand_r', [9, 17.9, 0]), 'handL', pt(W, 'hand_l', [-9, 17.9, 0]), 'footMin', minY(W, 'foot_r'), minY(W, 'foot_l'), 'handMin', minY(W, 'hand_r'), minY(W, 'hand_l'), 'head', pt(W, 'head', [0, 42, 0]));
  }
}
