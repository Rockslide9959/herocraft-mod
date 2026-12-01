// v0.17.7 Hulkbuster moveset: BEFORE / AFTER frame sheets (offline renderer) of the reworked walk, idle and missile_swarm clips.
// BEFORE = hulkbuster_body.animation.json from the commit before the moveset (be0183d29^), AFTER = the file on disk.
// Usage (checkout root): node scratchpad/v0177/hb_moveset_before_after.js [outDir]
const path = require('path');
const fs = require('fs');
const { execFileSync } = require('child_process');
const R = require('./hb_anim_render.js');
const ROOT = path.resolve(__dirname, '../..');
const REL = 'src/main/resources/assets/projecthero/animations/ironman/hulkbuster_body.animation.json';
const out = process.argv[2] || path.join(ROOT, 'docs/screenshots/v0177/hulkbuster_moveset/before_after');
const before = JSON.parse(execFileSync('git', ['show', 'be0183d29^:' + REL], { cwd: ROOT, maxBuffer: 64 << 20 }).toString()).animations;
const after = JSON.parse(fs.readFileSync(path.join(ROOT, REL), 'utf8')).animations;
const CLIPS = {
  walk: [0, 4, 8, 12, 16, 20, 24, 28],
  idle: [0, 10, 20, 30, 40, 50],
  missile_swarm: [0, 4, 8, 14, 18, 24, 30, 36, 40],
};
// one sheet per clip: BEFORE row then AFTER row (the renderer takes one animation set, so a pose function samples the old one)
for (const [clip, ticks] of Object.entries(CLIPS)) {
  const old = before['animation.hulkbuster_body.' + clip];
  R.sheet(path.join(out, clip + '_before_after.png'), [
    { label: 'BEFORE ' + clip + ' (be0183d29^)', ticks, pose: tk => R.poseAt(old, tk) },
    { label: 'AFTER ' + clip, clip, ticks },
  ], { animations: after });
  console.log(clip);
}
