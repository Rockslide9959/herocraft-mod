// 2026-12-25 public-view harness: node scratchpad/v01811/gate_harness.js install|remove  (from the worktree root)
const fs = require('fs'), path = require('path');
const root = process.cwd(), mode = process.argv[2];
const H = path.join(root, 'src/client/java/com/projecthero/mod/client/ReleaseGateHarness.java');
const FM = path.join(root, 'src/main/resources/fabric.mod.json');
function edit(f, fn) { let t = fs.readFileSync(f, 'utf8'); const crlf = t.includes('\r\n'); t = t.replace(/\r\n/g, '\n'); t = fn(t); if (crlf) t = t.replace(/\n/g, '\r\n'); fs.writeFileSync(f, t); }
if (mode === 'install') {
	const src = fs.readFileSync(path.join(root, 'scratchpad/ReleaseGateHarness.v01811.java.txt'), 'utf8');
	fs.writeFileSync(H, src.slice(src.indexOf('package ')));
	edit(FM, t => t.includes('ReleaseGateHarness') ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.ReleaseGateHarness"'));
} else {
	fs.rmSync(H, { force: true });
	edit(FM, t => t.replace(',\n\t\t\t"com.projecthero.mod.client.ReleaseGateHarness"', ''));
}
console.log(mode, 'done');
