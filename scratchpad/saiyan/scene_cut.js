// v0.18.5: cuts the God ritual / Blue awakening cutscene SFX from the user's reference videos (see the cut list) into
// assets/projecthero/sounds/saiyan/scene/*.ogg: trimmed, short fades, loudness-normalised, mono 44.1 kHz Vorbis.
// node scratchpad/saiyan/scene_cut.js   (re-runnable; the user ships these clips publicly, like the v0.17.4 cut_*.ogg)
const { execFileSync } = require('child_process');
const fs = require('fs');
const FF = process.env.FFMPEG || 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const DL = 'C:/Users/ethan/Downloads/';
const V1 = DL + 'Goku-Transforms-Into-SnapYT.App.mp4';          // the God ritual (Battle of Gods)
const V2 = DL + 'Goku-Transforms-into-SnapYT.App (1).mp4';      // Blue (Resurrection F): the shell of crystal shards
const V3 = DL + '4K-Goku-SSJ-SnapYT.App.mp4';                   // Blue (Broly): the green strain
const OUT = 'src/main/resources/assets/projecthero/sounds/saiyan/scene/';
// name, source, from, to (s), fade-out (s), loudness (LUFS)
const CUTS = [
	['god_hum', V1, 2.0, 7.5, 1.2, -18],
	['god_rumble', V1, 57.0, 60.8, 1.0, -16],
	['god_charge', V1, 37.0, 41.4, 0.3, -15],
	['god_flash', V1, 41.4, 44.2, 1.0, -14],
	['god_roar', V1, 48.4, 52.2, 1.0, -15],
	['god_burst', V1, 86.0, 89.8, 1.6, -13],
	['blue_rumble', V2, 11.0, 14.8, 1.0, -16],
	['blue_strain', V3, 16.8, 21.2, 0.8, -14],
	['blue_strain_2', V2, 56.0, 61.5, 1.0, -15],
	['blue_green', V3, 22.3, 25.2, 0.8, -14],
	['blue_boom', V3, 37.3, 40.6, 1.2, -12],
	['blue_crack_1', V2, 68.2, 69.6, 0.4, -15],
	['blue_crack_2', V2, 72.2, 73.7, 0.4, -15],
	['blue_crack_3', V2, 77.1, 78.6, 0.5, -15],
];
fs.mkdirSync(OUT, { recursive: true });
for (const [name, src, from, to, fade, lufs] of CUTS) {
	const len = to - from;
	const af = `afade=t=in:d=0.004,afade=t=out:st=${(len - fade).toFixed(3)}:d=${fade},loudnorm=I=${lufs}:TP=-1.5:LRA=11,aresample=44100`;
	execFileSync(FF, ['-loglevel', 'error', '-y', '-ss', String(from), '-t', String(len), '-i', src, '-vn', '-af', af,
		'-ac', '1', '-ar', '44100', '-c:a', 'libvorbis', '-q:a', '5', OUT + name + '.ogg']);
	console.log(name, len.toFixed(1) + 's');
}
