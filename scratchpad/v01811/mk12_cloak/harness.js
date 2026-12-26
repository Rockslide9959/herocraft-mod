// node scratchpad/v01811/mk12_cloak/harness.js install <absolute out dir> | remove     (from the worktree root)
const fs = require('fs');
const [mode, dir] = process.argv.slice(2);
const C = 'src/client/java/com/projecthero/mod/client/', H = C + 'Mk12CloakFilm.java', M = C + 'mixin/Mk12CloakCamMixin.java';
const S = 'src/main/java/com/projecthero/mod/ironman/ability/era1/EraOneMk5Cloak.java';
function edit(f, a, b) { const t = fs.readFileSync(f, 'utf8'); const crlf = t.includes('\r\n'); let u = t.replace(/\r\n/g, '\n'); if (u.includes(b) && b.includes(a)) return; u = u.replace(a, b); fs.writeFileSync(f, crlf ? u.replace(/\n/g, '\r\n') : u); }
const MJ = 'src/client/resources/projecthero.client.mixins.json', FM = 'src/main/resources/fabric.mod.json';
const m = ['"mixins": [\n', '"mixins": [\n\t\t"Mk12CloakCamMixin",\n'], e = ['"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.Mk12CloakFilm"'];
// film only: the rule before v0.18.11 on a switch, for the before pictures
const s = ['public static boolean ownReactorShows(Player p) {\n', 'public static volatile boolean filmOld;\n\tpublic static boolean ownReactorShows(Player p) {\n\t\tif (filmOld && p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem) return false;\n'];
if (mode === 'install') {
	fs.copyFileSync('scratchpad/v01811/mk12_cloak/Mk12CloakFilm.java.txt', H);
	fs.writeFileSync(M, fs.readFileSync('scratchpad/EraThreeFilmCamMixin.v01811.java.txt', 'utf8').replace(/EraThreeFilmHarness/g, 'Mk12CloakFilm').replace(/EraThreeFilmCamMixin/g, 'Mk12CloakCamMixin')
		.replace(/\t\tvar fol =[\s\S]*?\n\t\t}\r?\n(?=\t\tif \(pos == null)/, ''));
	edit(MJ, ...m); edit(FM, ...e); edit(S, ...s);
	fs.mkdirSync('run', { recursive: true }); fs.writeFileSync('run/mk12film.flag', dir);
} else {
	fs.rmSync(H, { force: true }); fs.rmSync(M, { force: true }); fs.rmSync('run/mk12film.flag', { force: true });
	edit(MJ, m[1], m[0]); edit(FM, e[1], e[0]); edit(S, s[1], s[0]);
}
console.log(mode, 'done');
