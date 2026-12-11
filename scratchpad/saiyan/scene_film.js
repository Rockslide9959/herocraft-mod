// v0.18.5 Saiyan cutscene films: SaiyanCutsceneFilmHarness frames (one a tick) + the scene's own score (the exact .ogg the game plays,
// from the scene's first tick, as SceneScore starts it) -> MP4 with audio, plus a frame sheet per scene.
//   node scratchpad/saiyan/scene_film.js <harness out dir> <docs out dir>
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const root = process.cwd();
const [src, out] = process.argv.slice(2);
fs.mkdirSync(out, { recursive: true });
const SHEETS = {
	god: [40, 120, 200, 300, 390, 470, 540, 580, 640, 700, 730, 760, 820, 870, 900],
	blue: [60, 170, 270, 330, 360, 420, 500, 570, 600, 680, 740, 780, 810, 850, 920],
};
for (const name of ['god', 'blue']) {
	const dir = path.join(src, name, 'screenshots');
	const frames = fs.readdirSync(dir).filter(f => /^f\d{4}\.png$/.test(f)).sort();
	const score = path.join(root, 'src/main/resources/assets/projecthero/sounds/saiyan/scene', name + '_score.ogg');
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '20', '-i', path.join(dir, 'f%04d.png'), '-i', score, '-filter_complex', '[1:a]apad[a]',
		'-map', '0:v', '-map', '[a]', '-vf', 'scale=854:-2,tpad=stop_mode=clone:stop_duration=3.5', '-c:v', 'libx264', '-crf', '23', '-preset', 'medium', '-pix_fmt', 'yuv420p', '-c:a', 'aac',
		'-b:a', '192k', '-shortest', path.join(out, name + '_cutscene.mp4')]);
	const pick = SHEETS[name].map(t => path.join(dir, frames[Math.min(frames.length - 1, t)]));
	execFileSync('node', [path.join(root, 'scratchpad', 'contact_sheet.js'), path.join(out, name + '_sheet.png'), '5', '0.5', ...pick]);
	console.log(name, frames.length, 'frames');
}
