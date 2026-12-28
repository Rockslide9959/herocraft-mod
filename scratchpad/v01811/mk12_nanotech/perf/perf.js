// node scratchpad/v01811/mk12_nanotech/perf/perf.js install | remove     (from the worktree root)
const fs = require('fs'), D = 'scratchpad/v01811/mk12_nanotech/perf/', C = 'src/client/java/com/projecthero/mod/client/';
const files = [['NanoPerf', C], ['NanoBugs', C], ['NanoPhases', C], ['NanoPerfGrowMixin', C + 'mixin/'], ['NanoPerfUploadMixin', C + 'mixin/']];
function edit(f, a, b) { const t = fs.readFileSync(f, 'utf8'), crlf = t.includes('\r\n'); let u = t.replace(/\r\n/g, '\n'); if (u.includes(b) && b.includes(a)) return; u = u.replace(a, b); fs.writeFileSync(f, crlf ? u.replace(/\n/g, '\r\n') : u); }
const MJ = 'src/client/resources/projecthero.client.mixins.json', FM = 'src/main/resources/fabric.mod.json';
const m = ['"mixins": [\n', '"mixins": [\n\t\t"NanoPerfGrowMixin",\n\t\t"NanoPerfUploadMixin",\n'], e = ['"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.NanoPerf"'];
if (process.argv[2] === 'install') { for (const [n, to] of files) fs.copyFileSync(D + n + '.java.txt', to + n + '.java'); edit(MJ, ...m); edit(FM, ...e); }
else { for (const [n, to] of files) fs.rmSync(to + n + '.java', { force: true }); edit(MJ, m[1], m[0]); edit(FM, e[1], e[0]); }
console.log('perf harness', process.argv[2]);
