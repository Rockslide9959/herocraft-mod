// v0.17.7 Iron Man Mk V Stealth films: builds the harness from the round 3 harness copy + im_mk5_plan.java.txt and installs /
// removes it for one run.
//   node scratchpad/v0177/im_mk5_harness.js install | remove
//   write run/imk5.flag = "screenshots"   (frames land in run/screenshots/screenshots/k5_*)
//   node scratchpad/low_graphics_options.js run/options.txt ; ./gradlew runClient
//   node scratchpad/v0177/im_mk5_harness.js remove ; node scratchpad/v0177/im_mk5_films.js
const fs = require('fs');
const javaPath = 'src/client/java/com/projecthero/mod/client/IronManMk5Harness.java';
const camPath = 'src/client/java/com/projecthero/mod/client/mixin/IronManMk5HarnessCameraMixin.java';
const modJson = 'src/main/resources/fabric.mod.json';
const mixJson = 'src/client/resources/projecthero.client.mixins.json';
const ENTRY = '"com.projecthero.mod.client.IronManMk5Harness"';
const MIX = '"IronManMk5HarnessCameraMixin"';
function editJson(file, fn) {
	let t = fs.readFileSync(file, 'utf8');
	const nl = t.includes('\r\n') ? '\r\n' : '\n';
	t = fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl);
	fs.writeFileSync(file, t);
}
if (process.argv[2] === 'remove') {
	for (const f of [javaPath, camPath]) if (fs.existsSync(f)) fs.unlinkSync(f);
	editJson(modJson, t => t.replace(',\n\t\t\t' + ENTRY, ''));
	editJson(mixJson, t => t.replace('"client": [' + MIX + ']', '"client": []'));
	console.log('removed');
	process.exit(0);
}
let src = fs.readFileSync('scratchpad/IronManRound3Harness.v0177.java.txt', 'utf8').replace(/\r\n/g, '\n');
const plan = fs.readFileSync('scratchpad/v0177/im_mk5_plan.java.txt', 'utf8').replace(/\r\n/g, '\n');
src = src.split('IronManRound3Harness').join('IronManMk5Harness').split('imr3').join('imk5').split('IMR3_').join('IMK5_')
	.split('"r3_%s_%03d"').join('"k5_%s_%03d"');
src = src.replace(/private static final String\[\] KEYS = \{[^}]*\};/, 'private static final String[] KEYS = { "e1mk5_air_repulsor", '
	+ '"e1mk5_repulsor_blast", "e1mk5_silent_takedown", "e1mk5_silenced_darts", "e1mk5_decoy", "e1mk5_phantom_strike", '
	+ '"e1mk5_shadow_dash", "e1mk5_active_camo", "e1mk5_surveillance_scan", "e1mk5_signal_jammer" };');
src = src.replace('\t\tcom.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.clearOilForTests(p);\n',
	'\t\tcom.projecthero.mod.ironman.ability.era1.EraOneMk5Stealth.shutDownForTests(p);\n'
	+ '\t\tp.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);\n');
src = src.replace('private static String suit = "mark_1_v2";', 'private static String suit = "mark_v";');
// husk(p, x, z, ai): returns the husk; live husks get their AI (husks do not burn in daylight)
const h0 = src.indexOf('\tprivate static void husk(');
const h1 = src.indexOf('\n\t}\n', h0) + 4;
src = src.slice(0, h0) + `	private static Husk husk(ServerPlayer p, double x, double z, boolean ai) {
		ServerLevel level = p.serverLevel();
		Husk h = EntityType.HUSK.create(level);
		h.setNoAi(!ai);
		h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
		h.setHealth(400);
		h.setPersistenceRequired();
		h.moveTo(base.getX() + 0.5 + x, base.getY(), base.getZ() + 0.5 + z, 180f, 0f);
		h.setYHeadRot(180f);
		h.setYBodyRot(180f);
		level.addFreshEntity(h);
		return h;
	}
` + src.slice(h1);
const p0 = src.indexOf('\tprivate static void plan() {');
const p1 = src.indexOf('\tprivate static void tick(Minecraft mc) {');
src = src.slice(0, p0) + plan + '\n' + src.slice(p1);
const parts = src.split(/\/\/ ===== .* =====\n/);
fs.writeFileSync(javaPath, parts[1].replace(/\n/g, '\r\n'));
fs.writeFileSync(camPath, parts[2].replace(/\n/g, '\r\n'));
editJson(modJson, t => t.includes(ENTRY) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"',
	'"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t' + ENTRY));
editJson(mixJson, t => {
	if (t.includes(MIX)) return t;
	if (!t.includes('"client": []')) throw new Error('client mixin list not empty -- add the mixin by hand');
	return t.replace('"client": []', '"client": [' + MIX + ']');
});
console.log('installed');
