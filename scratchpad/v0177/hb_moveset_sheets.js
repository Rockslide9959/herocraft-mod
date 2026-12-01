// v0.17.7 Hulkbuster moveset: frame sheets of every new / reworked clip (key frames, front | side | top).
// Usage: node scratchpad/v0177/hb_moveset_sheets.js [outDir] [--live]   (--live = read the clips from the JSON on disk)
const path = require('path');
const fs = require('fs');
const R = require('./hb_anim_render.js');
const ROOT = path.resolve(__dirname, '../..');
const out = process.argv[2] && !process.argv[2].startsWith('--') ? process.argv[2] : path.join(ROOT, 'docs/screenshots/v0177/hulkbuster_moveset/anim_sheets');
let animations;
if (process.argv.includes('--live')) {
  animations = JSON.parse(fs.readFileSync(path.join(ROOT, 'src/main/resources/assets/projecthero/animations/ironman/hulkbuster_body.animation.json'), 'utf8')).animations;
} else {
  const M = require('./hb_moveset_anims.js');
  animations = {};
  for (const [n, c] of Object.entries(M.CLIPS)) animations['animation.hulkbuster_body.' + n] = c.clip;
  const disk = JSON.parse(fs.readFileSync(path.join(ROOT, 'src/main/resources/assets/projecthero/animations/ironman/hulkbuster_body.animation.json'), 'utf8')).animations;
  for (const [k, v] of Object.entries(disk)) if (!animations[k]) animations[k] = v;
}
const S = (clip, ticks, marks) => ({ clip, ticks, marks });
const SHEETS = {
  '01_palm_blasts': [S('palm_blast_r', [0, 2, 3, 5, 8, 12], { 3: 'FIRE' }), S('palm_blast_l', [2, 3, 5, 8], { 3: 'FIRE' })],
  '02_palm_cannon': [S('palm_cannon_charge', [0, 7, 13, 16, 20]), S('palm_cannon_fire', [0, 2, 4, 7, 11, 16], { 2: 'FIRE' })],
  '03_jabs': [S('combo_jab_r', [0, 4, 6, 8, 11, 14], { 6: 'HIT' }), S('combo_jab_l', [4, 6, 8, 14], { 6: 'HIT' })],
  '04_hammer': [S('combo_hammer', [0, 5, 9, 11, 12, 15, 19, 24], { 12: 'HIT' })],
  '05_grab_seize_hold': [S('grab_seize', [0, 3, 5, 6, 8, 10], { 6: 'CLOSE' }), S('grab_hold', [0, 10, 20, 29, 34])],
  '06_grab_pound': [S('grab_pound', [0, 3, 5, 7, 9, 13, 16], { 9: 'HIT' })],
  '07_throw': [S('throw_windup', [0, 6, 12]), S('grab_throw', [0, 2, 4, 7, 10, 14], { 4: 'RELEASE' })],
  '08_ground_pound': [S('ground_pound', [0, 4, 8, 11, 12, 17, 20, 25, 30], { 12: 'HIT' })],
  '09_thrusters': [S('thruster_charge', [0, 6, 12]), S('thruster_rise', [0, 5, 10]), S('thruster_dive', [0, 4, 8])],
  '10_slam_land': [S('slam_land', [0, 2, 6, 10, 17, 23, 28], { 2: 'IMPACT' })],
  '11_parts': [S('part_eject', [0, 2, 5, 8, 12, 16], { 2: 'JOLT' }), S('part_dock', [0, 6, 15, 24, 25, 27, 30], { 25: 'LOCK' })],
  '12_brace_overload': [S('hydraulic_brace', [0, 7, 12]), S('overload_charge', [0, 6, 12, 15, 20])],
  '13_mega_beam': [S('mega_beam', [0, 8, 16, 31, 46, 61, 76, 82, 90])],
  '14_idle': [S('idle', [0, 15, 30, 32, 34, 36, 45, 60])],
  '15_walk': [S('walk', [0, 4, 8, 12, 16, 20, 24, 28], { 0: 'R CONTACT', 16: 'L CONTACT' })],
  '16_run_missiles': [S('run', [0, 5, 10, 15]), S('missile_swarm', [0, 8, 12, 16, 24, 34, 40])],
};
const only = process.argv.find(a => a.startsWith('--only='));
for (const [name, specs] of Object.entries(SHEETS)) {
  if (only && !name.includes(only.slice(7))) continue;
  R.sheet(path.join(out, name + '.png'), specs, { animations, scale: 2.6 });
  console.log('wrote', path.join(out, name + '.png'));
}
