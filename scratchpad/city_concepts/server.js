// City v2 concept films: serves the page, opens ONE headless browser that renders on the GPU, and pipes its frames to ffmpeg.
//   node server.js <scene> [--shots=0,3.5] [--out=dir] [--w=1920 --h=1080] [--ss=2]
// With --shots only stills are written (PNG); without it the scene's whole video is made (MP4).
'use strict';
const http = require('http'), fs = require('fs'), path = require('path'), { spawn } = require('child_process');
const { template } = require('./nbt.js');
const A = Object.fromEntries(process.argv.slice(3).map(a => { const m = /^--([^=]+)=?(.*)$/.exec(a); return [m[1], m[2] || '1']; }));
const scene = process.argv[2], ROOT = path.resolve(__dirname, '../..');
const TMP = process.env.CONCEPT_TMP || path.join(require('os').tmpdir(), 'city_concepts');
const MC = process.env.MC_ASSETS;                     // an unpacked minecraft client jar's assets/minecraft
const MOD = path.join(ROOT, 'src/main/resources/assets/projecthero');
const FFMPEG = process.env.FFMPEG || 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const BROWSER = process.env.BROWSER || 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe';
const OUT = path.resolve(A.out || path.join(TMP, 'out')); fs.mkdirSync(OUT, { recursive: true });

function bundle() {
	const b = { blockstates: {}, models: {}, tex: {}, templates: {} };
	const json = (dir, pre, into) => { if (!fs.existsSync(dir)) return; for (const f of fs.readdirSync(dir)) if (f.endsWith('.json')) { try { into[pre + f.slice(0, -5)] = JSON.parse(fs.readFileSync(path.join(dir, f), 'utf8')); } catch (e) { } } };
	json(path.join(MC, 'blockstates'), '', b.blockstates); json(path.join(MC, 'models/block'), 'block/', b.models);
	const pick = /^(precinct_desk|repair_bench|safe_deposit|food_bank|alarm_|laser_|vault_laser|suit_crate|parachute_crate|hideout_alarm|blast_door|security_camera)/;
	for (const f of fs.readdirSync(path.join(MOD, 'blockstates'))) if (pick.test(f)) b.blockstates['projecthero:' + f.slice(0, -5)] = JSON.parse(fs.readFileSync(path.join(MOD, 'blockstates', f), 'utf8'));
	for (const f of fs.readdirSync(path.join(MOD, 'models/block'))) if (pick.test(f)) b.models['projecthero:block/' + f.slice(0, -5)] = JSON.parse(fs.readFileSync(path.join(MOD, 'models/block', f), 'utf8'));
	for (const f of fs.readdirSync(path.join(MC, 'textures/block'))) if (f.endsWith('.png')) b.tex['block/' + f.slice(0, -4)] = fs.readFileSync(path.join(MC, 'textures/block', f)).toString('base64');
	for (const f of fs.readdirSync(path.join(MOD, 'textures/block'))) if (f.endsWith('.png') && pick.test(f)) b.tex['projecthero:block/' + f.slice(0, -4)] = fs.readFileSync(path.join(MOD, 'textures/block', f)).toString('base64');
	const d = path.join(ROOT, 'src/main/resources/data/projecthero/structure/city');
	for (const k of ['building', 'street', 'block']) for (const f of fs.readdirSync(path.join(d, k))) b.templates[f.slice(0, -4)] = template(path.join(d, k, f));
	return JSON.stringify(b);
}
let ff = null, browser = null, frames = 0, t0 = Date.now(), queue = Promise.resolve();
const TYPES = { '.html': 'text/html', '.js': 'text/javascript', '.png': 'image/png', '.json': 'application/json' };
const srv = http.createServer((q, r) => {
	const u = new URL(q.url, 'http://x');
	if (q.method === 'POST') {
		const c = []; q.on('data', d => c.push(d)); q.on('end', () => {
			const b = Buffer.concat(c);
			if (u.pathname === '/log') { console.log(b.toString()); r.end(); return; }
			if (u.pathname === '/still') { const f = path.join(OUT, u.searchParams.get('name')); fs.writeFileSync(f, b); console.log('wrote', f, (b.length / 1024 | 0) + ' KB', ((Date.now() - t0) / 1000).toFixed(1) + 's'); r.end(); return; }
			if (u.pathname === '/frame') {
				if (!ff) {
					const f = path.join(OUT, u.searchParams.get('name') + '.mp4');
					ff = spawn(FFMPEG, ['-nostdin', '-y', '-loglevel', 'error', '-f', 'image2pipe', '-c:v', 'mjpeg', '-r', u.searchParams.get('fps'), '-i', 'pipe:0', '-c:v', 'libx264', '-threads', '4', '-preset', 'medium', '-crf', A.crf || '21', '-maxrate', A.rate || '5M', '-bufsize', '10M', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', f], { stdio: ['pipe', 'inherit', 'inherit'] });
					ff.file = f;
				}
				if (++frames % 100 === 0) console.log('frame', frames, ((Date.now() - t0) / 1000).toFixed(0) + 's');
				ff.stdin.write(b, () => r.end()); return;
			}
			if (u.pathname === '/done') { r.end(); const end = () => { try { browser.kill(); } catch (e) { } console.log('done', ((Date.now() - t0) / 1000).toFixed(1) + 's'); process.exit(b.length ? 1 : 0); }; if (b.length) console.log('ERROR', b.toString()); if (ff) { ff.on('close', () => { console.log('wrote', ff.file, (fs.statSync(ff.file).size / 1048576).toFixed(1) + ' MB'); end(); }); ff.stdin.end(); } else end(); }
		}); return;
	}
	if (u.pathname === '/bundle') { r.setHeader('content-type', 'application/json'); r.end(bundle()); return; }
	const p = decodeURIComponent(u.pathname);
	const f = p.startsWith('/mod/') ? path.join(MOD, 'textures', p.slice(5)) : p.startsWith('/mc/') ? path.join(MC, 'textures', p.slice(4)) : path.join(__dirname, 'web', p === '/' ? 'index.html' : p);
	fs.readFile(f, (e, d) => { if (e) { r.statusCode = 404; r.end(); return; } r.setHeader('content-type', TYPES[path.extname(f)] || 'application/octet-stream'); r.setHeader('cache-control', 'no-store'); r.end(d); });
});
srv.listen(0, '127.0.0.1', () => {
	const port = srv.address().port, q = new URLSearchParams({ scene, ...A });
	const args = ['--headless=new', '--no-first-run', '--no-default-browser-check', '--disable-extensions', '--mute-audio', '--force_high_performance_gpu', '--ignore-gpu-blocklist', '--use-angle=d3d11', '--disable-background-timer-throttling', '--js-flags=--max-old-space-size=4096', '--user-data-dir=' + path.join(TMP, process.env.CONCEPT_PROFILE || 'profile'), `http://127.0.0.1:${port}/?${q}`];
	browser = spawn(BROWSER, args, { stdio: 'ignore' });
	const limit = (+A.limit || 900) * 1000; setTimeout(() => { console.log('TIMEOUT'); browser.kill(); if (ff) ff.stdin.end(); process.exit(2); }, limit);
});
