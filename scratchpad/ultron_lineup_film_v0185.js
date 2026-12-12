// v0.18.5 Ultron lineup: UltronLineupFilmHarness output -> docs/screenshots/v0.18.5/ultron_lineup:
// one captioned clip per attack joined into ultron_lineup.mp4, one frame sheet + one still per mob, labelled lineup stills.
//   node scratchpad/ultron_lineup_film_v0185.js <film root (holds units/ bosses/ contagion/ and their .log files)>
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const FONT = "fontfile='C\\:/Windows/Fonts/arial.ttf'";
const FONTB = "fontfile='C\\:/Windows/Fonts/arialbd.ttf'";
const root = process.argv[2];
const repo = process.cwd();
const out = path.join(repo, 'docs', 'screenshots', 'v0.18.5', 'ultron_lineup');
const tmp = path.join(root, 'post');
fs.mkdirSync(out, { recursive: true });
fs.mkdirSync(tmp, { recursive: true });

// clip -> [mob, attack]; order = order in the combined film
const CLIPS = [
	['units', 'drone', 'Ultron Drone', 'Red laser bolts while it circles'],
	['units', 'sentinel_drone', 'Sentinel Drone', 'Claw attacks, then its death blast'],
	['units', 'heavy', 'Heavy', 'Missile barrage, then stomp and punches up close'],
	['units', 'sniper_frame', 'Sniper Frame', 'Laser paint, the shot, hop to the other pylon'],
	['units', 'lancer', 'Lancer', 'Front shield blocks arrows, then the lunge'],
	['units', 'hijacker', 'Hijacker', 'Cloaked approach, latches onto your back'],
	['units', 'relay_pylon', 'Relay Pylon', 'Shielded by 3 guards, repairs the Heavy, EMP when destroyed'],
	['bosses', 'prime_barrage', 'Ultron Prime', 'Repulsor barrage'],
	['bosses', 'prime_encephalo_beam', 'Ultron Prime', 'Encephalo-beam sweep'],
	['bosses', 'prime_drone_swarm', 'Ultron Prime', 'Drone swarm'],
	['bosses', 'prime_magnetic_pull', 'Ultron Prime', 'Magnetic pull (you are wearing iron)'],
	['bosses', 'prime_dive_bomb', 'Ultron Prime', 'Dive bomb'],
	['bosses', 'prime_overclock', 'Ultron Prime', 'Overclock, then the 8-beam barrage'],
	['bosses', 'prime_network_override', 'Ultron Prime', 'Network Override reticle'],
	['bosses', 'prime_body_jump', 'Ultron Prime', 'At 0 health: body jump to a relay pylon'],
	['contagion', 'prime_echo', 'Prime Echo', 'Sent by a Nexus at 80% capture'],
	['bosses', 'sentry_arm_slam', 'Ultron Sentry', 'Arm slam'],
	['bosses', 'sentry_chest_cannon', 'Ultron Sentry', 'Chest cannon'],
	['bosses', 'sentry_missile_rain', 'Ultron Sentry', 'Missile rain'],
	['bosses', 'sentry_fist_rocket', 'Ultron Sentry', 'Fist Rocket'],
	['bosses', 'sentry_reconstruct', 'Ultron Sentry', 'Reconstruct: drones fly in and heal it'],
	['bosses', 'sentry_drone_shield', 'Ultron Sentry', 'Drone shield (arrows bounce off)'],
	['contagion', 'nexus_shield', 'Nexus', 'The red shield; it builds its Grunts'],
	['contagion', 'grunt', 'Grunt', 'Melee robots from the Nexus'],
	['contagion', 'enforcer_slam', 'Enforcer', 'Ground slam and its ring'],
	['contagion', 'nexus_capture_wave', 'Nexus', 'Override capture: waves, then a Heavy at 50%'],
	['contagion', 'omega_vibranium_strike', 'Ultron Omega', 'Vibranium Strike'],
	['contagion', 'omega_concussive_blast', 'Ultron Omega', 'Concussive Blast'],
	['contagion', 'omega_encephalo_lattice', 'Ultron Omega', 'Encephalo Lattice'],
	['contagion', 'omega_legion_decoys', 'Ultron Omega', 'Legion decoys (they collapse when he takes 10%)'],
	['contagion', 'omega_hijacked_marks', 'Hijacked Marks', 'Iron Legion suits: repulsors and unibeam'],
	['contagion', 'omega_uplink_antennae', 'Uplink Antennae', 'The upload: 3 antennae, Omega shielded'],
	['contagion', 'omega_kneel', 'Ultron Omega', 'The kneel'],
];

function frames(dir) {
	return fs.existsSync(dir) ? fs.readdirSync(dir).filter(f => /^f\d{4}\.png$/.test(f)).sort() : [];
}
const slug = s => s.toLowerCase().replace(/[^a-z0-9]+/g, '_').replace(/^_|_$/g, '');
const txt = (name, s) => {
	const f = path.join(tmp, name + '.txt');
	fs.writeFileSync(f, s);
	return f.replace(/\\/g, '/').replace(':', '\\:');
};

// 1) one captioned MP4 per clip
const made = [];
const missing = [];
for (const [sec, clip, mob, attack] of CLIPS) {
	const dir = path.join(root, sec, 'film', clip, 'screenshots');
	const fr = frames(dir);
	if (fr.length < 5) {
		missing.push(clip);
		continue;
	}
	const mp4 = path.join(tmp, clip + '.mp4');
	const t1 = txt(clip + '_a', mob), t2 = txt(clip + '_b', attack);
	const vf = `scale=960:540:force_original_aspect_ratio=decrease,pad=960:540:(ow-iw)/2:(oh-ih)/2,`
		+ `drawtext=${FONTB}:expansion=none:textfile='${t1}':fontsize=34:fontcolor=white:borderw=3:bordercolor=black:x=24:y=20,`
		+ `drawtext=${FONT}:expansion=none:textfile='${t2}':fontsize=22:fontcolor=white:borderw=2:bordercolor=black:x=26:y=62`;
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '20', '-i', path.join(dir, 'f%04d.png'), '-vf', vf, '-c:v', 'libx264',
		'-preset', 'medium', '-crf', '29', '-pix_fmt', 'yuv420p', '-r', '20', mp4]);
	made.push({ clip, mob, attack, mp4, dir, fr });
}

// 2) the combined film
const list = path.join(tmp, 'list.txt');
fs.writeFileSync(list, made.map(m => `file '${m.mp4.replace(/\\/g, '/')}'`).join('\n'));
execFileSync(FF, ['-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', list, '-c', 'copy', path.join(out, 'ultron_lineup.mp4')]);

// 3) one frame sheet (16 frames across all its clips) and one still per mob
const byMob = new Map();
for (const m of made) {
	if (!byMob.has(m.mob)) byMob.set(m.mob, []);
	byMob.get(m.mob).push(m);
}
for (const [mob, ms] of byMob) {
	const pool = [];
	for (const m of ms) {
		const per = Math.max(2, Math.round(16 / ms.length));
		for (let i = 0; i < per; i++) pool.push(path.join(m.dir, m.fr[Math.min(m.fr.length - 1, Math.round((i + 0.5) * m.fr.length / per))]));
	}
	const pick = [];
	for (let i = 0; i < 16; i++) pick.push(pool[Math.min(pool.length - 1, Math.floor(i * pool.length / 16))]);
	execFileSync('node', [path.join(repo, 'scratchpad', 'contact_sheet.js'), path.join(out, slug(mob) + '_sheet.png'), '4', '0.5', ...pick]);
	const first = ms[0];
	fs.copyFileSync(path.join(first.dir, first.fr[Math.round(first.fr.length * 0.35)]), path.join(out, slug(mob) + '.png'));
}

// 4) labelled lineups: project the logged positions through the logged camera (vertical FOV 70)
function pngSize(f) {
	const b = fs.readFileSync(f);
	return [b.readUInt32BE(16), b.readUInt32BE(20)];
}
for (const [sec, tag, raw] of [['units', 'units', 'lineup_units_raw'], ['contagion', 'bosses', 'lineup_bosses_raw']]) {
	const log = path.join(root, sec + '.log');
	const img = path.join(root, sec, 'screenshots', raw + '.png');
	if (!fs.existsSync(log) || !fs.existsSync(img)) {
		missing.push('lineup ' + tag);
		continue;
	}
	const lines = fs.readFileSync(log, 'utf8').split(/\r?\n/);
	const camL = lines.find(l => l.includes('[LINEUPCAM] ' + tag + '|'));
	const mobs = lines.filter(l => l.includes('[LINEUP] ' + tag + '|') && !l.includes('|total|')).map(l => l.slice(l.indexOf('[LINEUP]') + 9).split('|').slice(1));
	const c = camL.slice(camL.indexOf('[LINEUPCAM]') + 12).split('|').slice(1).map(Number);
	const eye = c.slice(0, 3), lk = c.slice(3, 6);
	const fwd = [lk[0] - eye[0], lk[1] - eye[1], lk[2] - eye[2]];
	const fl = Math.hypot(...fwd);
	const f = fwd.map(v => v / fl);
	let right = [-f[2], 0, f[0]];
	const rl = Math.hypot(...right);
	right = right.map(v => v / rl); // screen-right
	const up = [right[1] * f[2] - right[2] * f[1], right[2] * f[0] - right[0] * f[2], right[0] * f[1] - right[1] * f[0]];
	const [W, H] = pngSize(img);
	const k = (H / 2) / Math.tan(35 * Math.PI / 180);
	const proj = p => {
		const d = [p[0] - eye[0], p[1] - eye[1], p[2] - eye[2]];
		const z = d[0] * f[0] + d[1] * f[1] + d[2] * f[2];
		return [W / 2 + (d[0] * right[0] + d[1] * right[1] + d[2] * right[2]) / z * k, H / 2 - (d[0] * up[0] + d[1] * up[1] + d[2] * up[2]) / z * k];
	};
	const fs1 = Math.round(H / 34);
	const draws = mobs.map(([name, x, y, z], i) => {
		const [sx, sy] = proj([+x, +y - 0.15, +z]);
		const t = txt(`lineup_${tag}_${i}`, name);
		const yy = Math.round(sy + (i % 2 ? fs1 * 1.6 : 4));
		return `drawtext=${FONTB}:textfile='${t}':fontsize=${fs1}:fontcolor=white:box=1:boxcolor=black@0.55:boxborderw=4:x=${Math.round(sx)}-tw/2:y=${yy}`;
	});
	const title = txt('lineup_title_' + tag, tag === 'units' ? 'Ultron Uprising units' : 'Bosses and the Contagion');
	if (tag === 'bosses') draws.push('crop=iw:205:0:150', 'scale=iw*1.5:ih*1.5:flags=neighbor');
	draws.push(`drawtext=${FONTB}:textfile='${title}':fontsize=${Math.round(H / 22)}:fontcolor=white:borderw=3:bordercolor=black:x=(w-tw)/2:y=16`);
	execFileSync(FF, ['-y', '-loglevel', 'error', '-i', img, '-vf', draws.join(','), path.join(out, 'lineup_' + tag + '.png')]);
}
console.log('clips', made.length, 'missing', missing.join(', ') || 'none');
console.log(fs.readdirSync(out).join('\n'));
