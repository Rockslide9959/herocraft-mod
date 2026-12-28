// Two result files of run.sh (mode phases), old and new -> one table: frame time typical / average / slowest 5% / worst (ms), worker, uploads.
//   node scratchpad/v01811/mk12_nanotech/perf/table.js <old.txt> <new.txt>
const fs = require('fs'), read = f => {
	const m = new Map();
	for (const l of fs.readFileSync(f, 'utf8').split(/\r?\n/)) {
		const q = l.match(/^\[PERF\] (\d .*?)\s+(\d+) frames\s+([\d.]+) s \| ms typical\s+([\d.]+) slowest5%\s+([\d.]+) worst\s+([\d.]+)(?: \| slowest1%\s+[\d.]+)? \| render\s+(\d+) KB\/frame \| worker\s+(\d+)% of a thread\s+(\d+) KB\/s \| uploads\s+(\d+)\/s\s+(\d+) KB\/s/);
		if (q) m.set(q[1].replace('wearing | no clip', 'wearing').trim(), { n: +q[2], avg: q[3] * 1000 / q[2], typ: +q[4], p95: +q[5], max: +q[6], kb: +q[7], work: +q[8], up: +q[11] });
	}
	return m;
};
const [a, b] = process.argv.slice(2).map(read), show = x => x ? [x.typ, x.avg, x.p95, x.max].map(v => v.toFixed(1)).join(' / ') + ` | ${x.work}% | ${x.up}` : '- | - | -';
console.log('| | Old: typical / average / slowest 5% / worst | worker | KB/s up | New | worker | KB/s up |\n|---|---|---|---|---|---|---|');
for (const k of new Set([...a.keys(), ...b.keys()])) if (!/no clip$/.test(k) && !/wearing \| up 5/.test(k)) console.log(`| ${k} | ${show(a.get(k))} | ${show(b.get(k))} |`);
