// v0.18.7: SaiyanBeamTabsFilmHarness output -> docs/screenshots/v0.18.7/{saiyan_imenu_tabs,saiyan_beam_timing}
//   node scratchpad/saiyan_beam_tabs_film_v0187.js <harness out dir>   (from the checkout root)
const fs = require('fs'), path = require('path'), os = require('os'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd(), src = process.argv[2], shots = path.join(src, 'screenshots');
const docs = path.join(root, 'docs', 'screenshots', 'v0.18.7'), tabs = path.join(docs, 'saiyan_imenu_tabs'), beam = path.join(docs, 'saiyan_beam_timing');
for (const d of [tabs, beam]) fs.mkdirSync(d, { recursive: true });
const sheet = (o, cols, sc, files) => execFileSync('node', [path.join(root, 'scratchpad', 'contact_sheet.js'), o, String(cols), String(sc), ...files]);
// the I menu stills, and one sheet of them
const menus = fs.readdirSync(shots).filter(f => f.startsWith('imenu_')).sort();
for (const f of menus) fs.copyFileSync(path.join(shots, f), path.join(tabs, f));
sheet(path.join(tabs, 'imenu_tabs_sheet.png'), 2, 0.6, ['imenu_moves_top', 'imenu_moves_controls', 'imenu_forms_top', 'imenu_forms_kaioken',
	'imenu_forms_ultra', 'imenu_forms_ape'].map(n => path.join(shots, n + '.png')).filter(fs.existsSync));
// the beam takes: a frame every 2 ticks (0.1 s). Sheet rows: the tap at 0, 0.75, 1.5 (fires), 2.5, 4.5, 5.6 s; the hold at 0, 2.5, 5, 10 (fires), 13.5, 17 s
const frames = n => fs.readdirSync(path.join(src, n, 'screenshots')).filter(f => /^f\d{4}\.png$/.test(f)).sort().map(f => path.join(src, n, 'screenshots', f));
const tap = frames('kame_tap'), full = frames('kame_full');
const pick = (list, secs) => secs.map(t => list[Math.min(list.length - 1, Math.round(t * 10))]);
sheet(path.join(beam, 'kame_tap_vs_full_sheet.png'), 6, 0.4, [...pick(tap, [0, 0.75, 1.6, 2.5, 4.5, 5.6]), ...pick(full, [0, 2.5, 5, 10.1, 13.5, 17.0])]);
// one MP4 at real time (10 fps): the tap, then the full hold
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'beam'));
let n = 0;
for (const f of [...tap, ...full]) fs.copyFileSync(f, path.join(tmp, `g${String(n++).padStart(5, '0')}.png`));
execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(tmp, 'g%05d.png'), '-vf', 'scale=854:-2', '-c:v', 'h264_mf', '-b:v', '5M',
	'-pix_fmt', 'yuv420p', path.join(beam, 'kame_tap_vs_full_10s.mp4')]);
fs.rmSync(tmp, { recursive: true, force: true });
// a few stills from the takes
for (const [list, t, name] of [[tap, 1.0, 'tap_charging_after_letting_go'], [tap, 3.0, 'tap_firing'], [full, 8.0, 'full_charging_8s'], [full, 12.0, 'full_firing']]) {
	fs.copyFileSync(pick(list, [t])[0], path.join(beam, name + '.png'));
}
console.log('done', menus.length, 'menu stills', tap.length, 'tap frames', full.length, 'full frames');
