// node scratchpad/v01811/cloak_no_giveaway/harness.js install <absolute out dir> | remove     (from the worktree root)
// Reuses the Mk XII cloak film's client (world, camera, stand-in player); only the plan is new.
const fs = require('fs');
const [mode, dir] = process.argv.slice(2);
const C = 'src/client/java/com/projecthero/mod/client/', H = C + 'CloakGiveawayFilm.java';
const S = 'src/main/java/com/projecthero/mod/ironman/SuitCloak.java', FM = 'src/main/resources/fabric.mod.json';
function edit(f, a, b) { const t = fs.readFileSync(f, 'utf8'); const crlf = t.includes('\r\n'); let u = t.replace(/\r\n/g, '\n'); if (u.includes(b) && b.includes(a)) return; if (!u.includes(a)) throw f; u = u.replace(a, () => b); fs.writeFileSync(f, crlf ? u.replace(/\n/g, '\r\n') : u); }
const e = ['"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.CloakGiveawayFilm"'];
// film only: the game before this change, on a switch
const s = ['	public static boolean hides(Player p) {\n', '	public static volatile boolean filmOld;\n	public static boolean hides(Player p) {\n		if (filmOld) return false;\n'];
if (mode === 'install') {
	let t = fs.readFileSync('scratchpad/v01811/mk12_cloak/Mk12CloakFilm.java.txt', 'utf8').replace(/\r\n/g, '\n').replace(/Mk12CloakFilm/g, 'CloakGiveawayFilm').replace(/mk12film/g, 'giveawayfilm');
	const a = t.indexOf('	private static void plan('), b = t.indexOf('	private static void tick(');
	t = t.slice(0, a) + fs.readFileSync('scratchpad/v01811/cloak_no_giveaway/plan.java.txt', 'utf8').replace(/\r\n/g, '\n') + '\n' + t.slice(b);
	t = t.replace('			if (!label.isEmpty()) {', '			if (!label.isEmpty()) {\n				overlay(g);');
	fs.writeFileSync(H, t);
	edit(FM, ...e); edit(S, ...s);
	fs.mkdirSync('run', { recursive: true }); fs.writeFileSync('run/giveawayfilm.flag', dir);
} else {
	fs.rmSync(H, { force: true }); fs.rmSync('run/giveawayfilm.flag', { force: true });
	edit(FM, e[1], e[0]); edit(S, s[1], s[0]);
}
console.log(mode, 'done');
