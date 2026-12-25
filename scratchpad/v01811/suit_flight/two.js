// v0.18.11: two real clients for the suit-flight films: A hosts and calls, B ("Cam") joins it over LAN and films the parts. From the checkout root, after install.js + compileClientJava:
//   node scratchpad/v01811/suit_flight/two.js capture        (while ./gradlew runClient is up, once)
//   node scratchpad/v01811/suit_flight/two.js A|AB SEED scene,scene,...
const fs = require('fs'), path = require('path'), cp = require('child_process');
if (process.argv[2] === 'capture') {
	const q = `Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object { $_.CommandLine -match 'ironman-suit-flight-2aa2e1' -and $_.CommandLine -match 'KnotClient|dli.env=client' } | Select-Object -First 1 ProcessId, CommandLine | ConvertTo-Json`;
	const o = cp.execFileSync('powershell', ['-NoProfile', '-Command', q]).toString().trim(); if (!o) { console.log('none'); process.exit(2); }
	fs.mkdirSync('build/sf', { recursive: true }); fs.writeFileSync('build/sf/client.json', o); console.log(o.slice(0, 1200)); process.exit(0);
}
const args = JSON.parse(fs.readFileSync('build/sf/client.json', 'utf8')).CommandLine.match(/(?:[^\s"]|"[^"]*")+/g).map(a => a.replace(/"/g, '')); const exe = args.shift();
const [, , who, seed, scenes] = process.argv;
fs.rmSync(`run/saves/SFT_film_${seed}`, { recursive: true, force: true });
const go = (dir, env, extra) => { fs.mkdirSync(dir, { recursive: true }); if (!fs.existsSync(dir + '/options.txt') && fs.existsSync('run/options.txt')) fs.copyFileSync('run/options.txt', dir + '/options.txt'); cp.execFileSync('node', ['scratchpad/low_graphics_options.js', dir + '/options.txt']);
	fs.writeFileSync(dir + '/sflight.flag', `films ${seed} ${scenes}`); fs.rmSync(dir + '/screenshots/sf', { recursive: true, force: true }); const out = fs.openSync(dir + '/film.log', 'w');
	const p = cp.spawn(exe, [...args, ...extra], { cwd: path.resolve(dir), env: { ...process.env, ...env }, stdio: ['ignore', out, out] }); p.on('exit', c => { fs.rmSync(dir + '/sflight.flag', { force: true }); console.log(dir, 'exit', c); }); return p; };
const a = go('run', { SF_ROLE: 'A' }, []); let b;
if (who === 'AB') { b = go('run/b', { SF_ROLE: 'B' }, ['--username', 'Cam']); a.on('exit', () => setTimeout(() => b.exitCode === null && b.kill(), 8000)); }
