// node scratchpad/v01811/hb1/perf.js install|remove  (from the worktree root)
const fs = require('fs'), H = 'src/client/java/com/projecthero/mod/client/Hb1Perf.java', FM = 'src/main/resources/fabric.mod.json';
let t = fs.readFileSync(FM, 'utf8').replace(/,\r?\n\t\t\t"com\.projecthero\.mod\.client\.Hb1Perf"/, '');
if (process.argv[2] === 'install') {
	const s = fs.readFileSync('scratchpad/Hb1Perf.v01811.java.txt', 'utf8');
	fs.writeFileSync(H, s.slice(s.indexOf('package ')));
	t = t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.Hb1Perf"');
} else fs.rmSync(H, { force: true });
fs.writeFileSync(FM, t);
