// v0.18.5 Saiyan cutscene polish: films (one frame a tick, so the game's own audio can't be recorded in sync) get their soundtrack
// rebuilt from the scene cues -- the same clips at the same ticks GodRitual.cue / BlueAwakening.cue play them (scene clips only; the
// vanilla stand-in layers are left out). Keep the lists in step with those cues.
//   node scratchpad/saiyan/scene_film_audio.js <harness out dir> <docs out dir>
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const root = process.cwd();
const [src, out] = process.argv.slice(2);
const S = path.join(root, 'src/main/resources/assets/projecthero/sounds/saiyan/scene');
fs.mkdirSync(out, { recursive: true });
// [tick, clip, pitch]; G_* / B_* from SaiyanScenes
const G = { SKY: 80, SUN: 180, RISE: 260, SSJ: 380, GROW: 440, ORB: 560, CHANGE: 620, GOD: 720 };
const B = { STIR: 80, CHARGE: 160, COLOURS: 260, STRAIN: 380, BREAK: 500, BOOM: 580, CRACK: 720, BLUE: 840, SWEEP: 110 };
const CUES = {
	god: [[G.SKY, 'god_rumble'], [G.SUN, 'god_hum'], [G.SSJ - 88, 'god_charge'], [G.SSJ - 2, 'god_flash'], [G.GROW, 'god_roar'],
		[G.GROW + 70, 'god_rumble', 0.9], [G.ORB, 'god_flash', 0.9], [G.ORB + 40, 'god_hum', 0.85], [G.CHANGE + 30, 'god_roar', 0.9],
		[G.GOD, 'god_burst'], [G.GOD + 40, 'god_hum']],
	blue: [[B.STIR, 'blue_rumble', 0.9], [B.CHARGE, 'blue_rumble'], [B.COLOURS, 'god_hum', 1.1], [B.STRAIN, 'blue_strain'], [B.STRAIN, 'blue_green'],
		[B.STRAIN + 84, 'blue_strain_2'], [B.BREAK, 'blue_rumble', 0.85], [B.BOOM, 'blue_boom'], [B.BLUE, 'god_roar', 1.15]],
};
for (let t = B.CRACK, n = 0; t < B.CRACK + B.SWEEP; t += 14, n++) {
	CUES.blue.push([t, 'blue_crack_' + (n % 3 + 1), 0.95 + (t - B.CRACK) / B.SWEEP * 0.3]);
}
for (const name of ['god', 'blue']) {
	const dir = path.join(src, name, 'screenshots');
	const frames = fs.readdirSync(dir).filter(f => /^f\d{4}\.png$/.test(f)).sort();
	const cues = CUES[name];
	const args = ['-y', '-loglevel', 'error', '-framerate', '20', '-i', path.join(dir, 'f%04d.png')];
	cues.forEach(c => args.push('-i', path.join(S, c[1] + '.ogg')));
	const parts = cues.map((c, i) => {
		const p = c[2] || 1;
		const ms = Math.round(c[0] * 50);
		return `[${i + 1}:a]asetrate=${Math.round(44100 * p)},aresample=44100,adelay=${ms}:all=1[a${i}]`;
	});
	const mix = cues.map((c, i) => `[a${i}]`).join('') + `amix=inputs=${cues.length}:normalize=0,alimiter=limit=0.9,apad[aout]`;
	args.push('-filter_complex', parts.join(';') + ';' + mix, '-map', '0:v', '-map', '[aout]', '-vf', 'scale=854:-2', '-c:v', 'libx264', '-crf', '23',
		'-preset', 'medium', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '160k', '-shortest', path.join(out, name + '_cutscene.mp4'));
	execFileSync(FF, args);
	console.log(name, frames.length, 'frames,', cues.length, 'sounds');
}
