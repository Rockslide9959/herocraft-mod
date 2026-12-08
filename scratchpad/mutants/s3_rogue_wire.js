// node scratchpad/mutants/s3_rogue_wire.js -- Rogue's lines in the shared files, each next to Adam Warlock's. Run once.
require('./edit.js');
const M = 'src/main/java/com/projecthero/mod/', C = 'src/client/java/com/projecthero/mod/client/';
const A = 'com.projecthero.mod.adamwarlock.AdamWarlock', R = 'com.projecthero.mod.rogue.Rogue';
const V = ' // v0.18.2: Rogue';
const add = (f, pairs) => ed(f, pairs.map(([a, b]) => [a, a + b]));
const before = (f, pairs) => ed(f, pairs.map(([a, b]) => [a, b + a]));

before(M + 'ProjectHeroMod.java', [['\t\tcom.projecthero.mod.mutant.MutantMod.initialize();', `\t\t${R}Mod.initialize(); // v0.18.2: Rogue -- her suit, the steal list, damage, flight payload, her place in the Mutant pool\n`]]);
before(M + 'hero/AbilityRouter.java', [
	[`\t\tif (${A}AbilityManager.hasContext(player)) {`, `\t\tif (${R}Mod.hasContext(player)) {${V}\n\t\t\t${R}Mod.handle(player, slot, pressed);\n\t\t\treturn;\n\t\t}\n`],
	['\t\tcom.projecthero.mod.mutant.MutantMod.tick(player);', `\t\t${R}.tick(player); // v0.18.2: Rogue -- the moves, flight, what she stole, her bare skin\n`]]);
before(M + 'hero/HeroTiers.java', [
	[`\t\t\t\t|| ${A}.hasPower(player) // v0.18.2`, `\t\t\t\t|| ${R}.hasPower(player)${V}\n`],
	['\t\t\t"adam_warlock", // v0.18.2', `\t\t\t"rogue",${V}\n`],
	[`\t\t\tcase "adam_warlock" -> ${A}.hasPower`, `\t\t\tcase "rogue" -> ${R}.hasPower(player);${V}\n`],
	['\t\t\tcase "adam_warlock" -> { // v0.18.2', `\t\t\tcase "rogue" -> ${R}.revoke(player);${V}\n`],
	['\t\tif (!excludeHeroKeys.contains("adam_warlock")', `\t\tif (!excludeHeroKeys.contains("rogue") && ${R}.hasPower(player)) {\n\t\t\treturn true;${V}\n\t\t}\n`]]);
before(M + 'hero/PowerGrants.java', [
	['\t\t\t"adam_warlock", // v0.18.2: Adam Warlock', `\t\t\t"rogue",${V}\n`],
	['\t\t\tcase "adam_warlock" -> { // v0.18.2', `\t\t\tcase "rogue" -> {${V}\n\t\t\t\tboolean ok = ${R}.grant(target);\n\t\t\t\treturn new Result(ok, Component.literal(ok ? "Made " + name + " Rogue" : name + " is already Rogue"));\n\t\t\t}\n`],
	[`\t\t\tcase "adam_warlock" -> ${A}.revoke(target);`, `\t\t\tcase "rogue" -> ${R}.revoke(target);${V}\n`]]);
before(M + 'command/HeroCommand.java', [[`\t\t\tcase "adam_warlock" -> ${A}.revoke(target);`, `\t\t\tcase "rogue" -> ${R}.revoke(target);${V}\n`]]);
before(M + 'command/ProjectHeroCommand.java', [[`\t\t\t\t.then(${A}Mod.command())`, `\t\t\t\t.then(${R}Mod.command())${V}\n`]]);
before(M + 'diagnostics/ServerStateReset.java', [[`\t\t${A}Mod.clearSessionState();`, `\t\t${R}Mod.clearSessionState(); // v0.18.2: Rogue -- who she holds, who hits weaker, running stolen moves, flight\n`]]);
before(M + 'item/ModCreativeTab.java', [['\t\t\t\tcom.projecthero.mod.mutant.XGene.addToCreativeTab(output);', `\t\t\t\t${R}Items.addToCreativeTab(output);${V}\n`]]);
before(M + 'squad/HeroIdentity.java', [[`\t\tif (${A}.hasPower(player)) {`, `\t\tif (${R}.hasPower(player)) {\n\t\t\treturn "projecthero.squad.identity.rogue";${V}\n\t\t}\n`]]);
before(M + 'flight/FlightTouchdown.java', [['\t\tregister("adam_warlock"', `\t\tregister("rogue", ${R}::isFlying, ${R}Flight::stop);${V}\n`]]);
ed(M + 'space/mars/trials/TrialsFit.java', [['Raven::clearCooldowns, ', `Raven::clearCooldowns, ${R}::clearCooldowns, `]]);
add(M + 'loot/SupplyTargetDefaults.java', [['\t\tC("wolverine", ModAttachments.WOLVERINE_STATE, com.projecthero.mod.wolverine.data.WolverineState::copy, s -> s.abilityReadyAt);\n', `\t\tC("rogue", ${R}State.STATE, ${R}State::copy, s -> s.readyAt);${V}\n`]]);
ed(M + 'flight/FlightSpeeds.java', [
	['\tBLUE_BEETLE(17, 45, 65, 0x3FA0FF),\n', '\tBLUE_BEETLE(17, 45, 65, 0x3FA0FF),\n\tROGUE(17, 45, 65, 0xF2C230),\n'],
	[`\t\tif (${A}.isFlying(p)) {`, `\t\tif (${R}.isFlying(p)) {\n\t\t\treturn ${R}Moves.carriesHerself(p) ? null : ROGUE; // her Meteor Slam and Power Dive steer themselves\n\t\t}\n\t\tif (${A}.isFlying(p)) {`]]);
before(C + 'flight/DirectionalFlight.java', [[`\t\tif (${A}.isFlying(player)) {`, `\t\tif (${R}.isFlying(player)) {\n\t\t\treturn ${R}Moves.carriesHerself(player) ? null : DirectionalFlightModel.kryptonian(FlightSpeeds.ROGUE.bps(sprint, boost));\n\t\t}\n`]]);
before(C + 'flight/FlightFeel.java', [[`\t\tif (${A}.isFlying(player)) {`, `\t\tif (${R}.isFlying(player)) {\n\t\t\treturn KRYPTONIAN;${V}\n\t\t}\n`]]);
before(C + 'FlightPoseHelper.java', [[`\t\t\t\t|| ${A}.isFlying(player)\n`, `\t\t\t\t|| ${R}.isFlying(player)${V}\n`]]);
before(C + 'gui/PowerInfoScreen.java', [[`\t\tif (${A}.hasPower(mc.player)) {`, `\t\tif (${R}.hasPower(mc.player)) {\n\t\t\treturn com.projecthero.mod.hero.guide.HeroPackGuide.rogueChapter();${V}\n\t\t}\n`]]);
before(C + 'gui/SquadScreen.java', [['\t\t\t\tcase "adam_warlock": return', '\t\t\t\tcase "rogue": return 0xFF6FD050; // v0.18.2: her green\n']]);
ed(C + 'ProjectHeroModClient.java', [
	['\t\tcom.projecthero.mod.client.adamwarlock.AdamWarlockClient.initialize();', '\t\tcom.projecthero.mod.client.rogue.RogueClient.initialize(); // v0.18.2: Rogue -- HUD, poses\n\t\tcom.projecthero.mod.client.adamwarlock.AdamWarlockClient.initialize();'],
	['\t\t// v0.18.2: Adam Warlock -- double-tap Space', '\t\t// v0.18.2: Rogue, once she is Awakened\n\t\tif (com.projecthero.mod.client.rogue.RogueClient.wantsFlightToggle(player)) {\n\t\t\tticksSinceJumpPress = Integer.MAX_VALUE;\n\t\t\tcom.projecthero.mod.client.rogue.RogueClient.toggleFlight();\n\t\t\treturn;\n\t\t}\n\t\t// v0.18.2: Adam Warlock -- double-tap Space']]);
ed(M + 'hero/guide/Rebalance.java', [['\t\t\t"projecthero.guide.wolverine",\n', '\t\t\t"projecthero.guide.wolverine",\n\t\t\t"projecthero.guide.rogue",\n']]);
// her chapter, after the X-Gene's
ed(M + 'hero/guide/HeroPackGuide.java', [
	['\tprivate static Chapter xGeneChapter() {', `	/** v0.18.2 Rogue: right after the X-Gene. */
	public static int rogueChapterIndex() {
		return xGeneChapterIndex() + 1;
	}

	public static Chapter rogueChapter() {
		return chapters().get(rogueChapterIndex());
	}

	/** Her keys and what they do ({@code projecthero.rogue.ability.<id>} and {@code .desc}). */
	public static final String[][] ROGUE_CONTROLS = { { "R", "haymaker" }, { "G", "draining_grab" }, { "Z", "meteor_slam" }, { "X", "power_dive" },
			{ "V", "gloves" }, { "C", "stolen_power" }, { "2x Space", "flight" } };

	private static Chapter buildRogueChapter() {
		return chapter("projecthero.guide.rogue", lines -> {
			lines.add(Component.translatable("projecthero.guide.rogue.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.rogue.body");
			blank(lines);
			for (String section : new String[] { "getting", "awaken", "stealing", "players", "mobs", "bosses", "gloves", "suit" }) {
				head(lines, "projecthero.guide.rogue." + section + "_head");
				para(lines, "projecthero.guide.rogue." + section + "_text");
				blank(lines);
			}
			head(lines, "projecthero.guide.rogue.controls");
			for (String[] row : ROGUE_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.rogue.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.rogue.ability." + row[1] + ".desc");
			}
		});
	}

	private static Chapter xGeneChapter() {`],
	['\t\tout.add(xGeneChapter());\n', '\t\tout.add(xGeneChapter());\n\t\tout.add(buildRogueChapter()); // rogueChapterIndex\n'],
	['\t\tif (chapterIndex == xGeneChapterIndex()) {', '\t\tif (chapterIndex == rogueChapterIndex()) {\n\t\t\treturn "projecthero:rogue_suit_chestplate";\n\t\t}\n\t\tif (chapterIndex == xGeneChapterIndex()) {'],
	['\t\tlink(mutants, "projecthero.guide.x_gene", xGeneChapterIndex());\n', '\t\tlink(mutants, "projecthero.guide.x_gene", xGeneChapterIndex());\n\t\tlink(mutants, "projecthero.guide.rogue", rogueChapterIndex());\n'],
	['\t\t\t\t\t\t|| ch == xGeneChapterIndex()', '\t\t\t\t\t\t|| ch == xGeneChapterIndex() || ch == rogueChapterIndex()']]);
// what a Rogue gives another Rogue; Gambit's is ready for him
ed(M + 'rogue/RogueStolenList.java', [['\t\thero("hulk", 0x4CAF50,', `\t\thero("rogue", Rogue.YELLOW, 5, blow(18, 2, clap(0xFFE9A0, 1.2f), NOTHING));
		hero("gambit", 0xFF4FC3, 5, at(32, 2.5, 18, 0.8, (p, at) -> {
			light(p, hand(p), at.add(0, 1, 0), 0xFF4FC3, 0.25f);
			boom(p, at.add(0, 1, 0), 2);
			puff(p, at.add(0, 1, 0), dust(0xFF4FC3), 30, 0.8);
			sound(p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.3f);
		}, NOTHING));
		hero("hulk", 0x4CAF50,`]]);
console.log('wired');
