const B='src/main/java/com/projecthero/mod/', I=B+'ironman/', R='src/client/java/com/projecthero/mod/client/', P=I+'ui/IronManSuitPage.java', H=R+'gui/IronManHud.java';
const T='com.projecthero.mod.ironman.suit.EraThree', C='com.projecthero.mod.ironman.ability.era1.EraThreeCommon';
module.exports=[
[R+'ironman/IronManSentryClient.java',`		ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
`,`		EntityRendererRegistry.register(IronManEntityTypes.AEGIS_DOME, AegisDomeRenderer::new); // v0.18.11: the Mk XI Sentinel's dome
		ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
`],
[R+'ironman/IronManSentryClient.java',`		// v0.16.1 comic rework: no suit energy -- a sentry runs for as long as it has integrity, so only that is shown
`,`		if (s.eraThree()) { // v0.18.11 Era III: a parked suit runs on its real reactor
			g.fill(x, y - 1, x + w, y + IronManUiLayout.GAUGE_ROW_H, 0x8C050B12);
			IronManGui.gauge(g, font, x + 2, y, w - 4, Component.translatable("hud.projecthero.ironman.sentry_energy").getString(),
					IronManGui.TEXT_DIM, Math.round(ef * 100f) + "%", IronManGui.TEXT, ef, ef > 0.25f ? IronManGui.CYAN : IronManGui.ORANGE);
			y += IronManUiLayout.GAUGE_ROW_H + 2;
		}
		// v0.16.1 comic rework: no suit energy -- a sentry runs for as long as it has integrity, so only that is shown
`],
[R+'ironman/IronManSentryRenderer.java',`	private static ArmorStand makeStand(`,`	/** v0.18.11 Era III: the five suits share one body for now, so a parked one carries its name. */
	@Override
	protected boolean shouldShowName(IronManSentryEntity sentry) {
		return sentry.eraThree() && !sentry.busy() && entityRenderDispatcher.distanceToSqr(sentry) < 16 * 16 || super.shouldShowName(sentry);
	}

	private static ArmorStand makeStand(`],
[I+'entity/IronManSentryEntity.java',`	/** v0.18.11 Era III: out of charge and dark (it wakes by itself). */`,`	@Override
	protected net.minecraft.network.chat.Component getTypeName() {
		return eraThree() && suit() != null ? com.projecthero.mod.ironman.ui.IronManSuitPage.fullName(suit()) : super.getTypeName();
	}

	/** v0.18.11 Era III: out of charge and dark (it wakes by itself). */`],
[R+'gui/IronManSuitCallScreen.java',`		if (state != null && !repeatersOn()) {`,`		boolean eraThreeList = !repeatersOn() && options.stream().anyMatch(o -> o.source() == IronManSuitListPayload.SOURCE_SENTRY); // v0.18.11: the hold-C list
		if (state != null && !repeatersOn() && !eraThreeList) {`],
[R+'gui/IronManSuitCallScreen.java',`			cards.add(new Card(o.suitId(), o.source(),`,`			if (!repeatersOn() && o.source() == IronManSuitListPayload.SOURCE_SENTRY) { // v0.18.11 Era III: the hold-C list
				callable = o.energyFrac() < 0f || o.integrityFrac() > 0f && o.energyFrac() >= ${T}.callCost(o.distance());
			}
			cards.add(new Card(o.suitId(), o.source(),`],
[R+'gui/IronManSuitCallScreen.java',`					? "-" + Math.round(repeaterCost(c.suitId, c.distance) * 100f) + "%" : null;`,`					? "-" + Math.round(repeaterCost(c.suitId, c.distance) * 100f) + "%"
					: !repeatersOn() && c.source == IronManSuitListPayload.SOURCE_SENTRY && c.energyFrac >= 0f // v0.18.11 Era III
							? "-" + Math.round(${T}.callCost(c.distance) * 100f) + "%" : null;`],
[H,`			if (mk1 || mk2 || mk3 || mk4 || mk5 || mk6 || mk7 || mk8 || mk9 || hbm) {
				String oKey = suitId + "/" + (hbm ?`,`			boolean era3 = ${T}.is(suitId); // v0.18.11: tap = the suit's signature move, hold = Reactor Overload
			if (mk1 || mk2 || mk3 || mk4 || mk5 || mk6 || mk7 || mk8 || mk9 || hbm || era3) {
				String oKey = suitId + "/" + (era3 ? overloadId(suitId) : hbm ?`],
[H,`				int holdTicks = mk1 ?`,`				int holdTicks = era3 ? ${C}.OVERLOAD_HOLD_TICKS : mk1 ?`],
[H,`		Component plain = "mark_1".equals(suitId)
`,`		Component plain = ${T}.is(suitId) // v0.18.11 Era III
				? Component.translatable("hud.projecthero.ironman.era1.mk1_c_move", Component.translatable(tap.nameKey()),
						Component.translatable("hud.projecthero.ironman.comic." + overloadId(suitId)))
				: "mark_1".equals(suitId)
`],
[H,`	/** v0.17.7 (user): a word in small (x0.6`,`	/** v0.18.11 Era III: {@code e3mk11_reactor_overload} for {@code mark_11}. */
	private static String overloadId(String suitId) {
		return ${C}.overloadId(suitId);
	}

	/** v0.17.7 (user): a word in small (x0.6`],
[I+'ability/era1/EraThreeCommon.java',`	static void registerC(CKey key) {`,`	/** The kit id of a suit's Reactor Overload ({@code e3mk11_reactor_overload}). */
	public static String overloadId(String suitId) {
		return "e3" + suitId.replace("mark_", "mk") + "_reactor_overload";
	}

	static void registerC(CKey key) {`],
[P,`		for (IronManSuit s : IronManSuits.all()) {
			if (!out.contains(s)) {`,`		for (IronManSuit s : IronManSuits.all()) {
			if (!out.contains(s) && !${T}.hidden(s.id())) { // v0.18.11: Era III last, unless this install holds it back`],
[P,`P + "era." + (suit.eraOne() ? "era1" : "era2"))`,`P + "era." + era(suit))`],
[P,`P + "keys.intro." + (suit.eraOne() ? "era1" : "era2"))`,`P + "keys.intro." + era(suit))`],
[P,`P + "wear." + (suit.eraOne() ? "era1" : "era2"))`,`P + "wear." + era(suit))`],
[P,`	/** The era line and the short intro. */`,`	private static String era(IronManSuit suit) {
		return suit.eraOne() ? "era1" : ${T}.is(suit.id()) ? "era3" : "era2";
	}

	/** The era line and the short intro. */`],
[P,`				} else if (EraTwoMk9Moves.SUIT.equals(suit.id())) {`,`				} else if (${T}.is(suit.id())) {
					// v0.18.11 Era III: C held 1 s = Reactor Overload; Shift + hold C = Sentry Mode with the suit's own job; then the C call
					String overload = ${C}.overloadId(suit.id());
					line(out, Component.translatable(P + "move.hold", label).getString(), Component.translatable("hud.projecthero.ironman.comic." + overload),
							stats(0f, ${C}.OVERLOAD_COOLDOWN_TICKS, ${C}.OVERLOAD_ENERGY, 0f, false),
							"projecthero.guide.iron_man.comic." + overload);
					line(out, Component.translatable(P + "move.shift_hold_s", label,
							String.format(java.util.Locale.ROOT, "%.1f", com.projecthero.mod.ironman.ability.era1.SentryShiftC.HOLD_TICKS / 20f)).getString(),
							Component.translatable(P + "move.sentry_mode"), Component.translatable(P + "move.free").getString(),
							P + "move." + suit.id() + "_sentry.desc");
					line(out, Component.translatable(P + "move.unsuited", label).getString(), Component.translatable(P + "move.era3_call"),
							Component.translatable(P + "move.era3_call_cost").getString(), P + "move.era3_call.desc");
				} else if (EraTwoMk9Moves.SUIT.equals(suit.id())) {`],
[P,`			case EraOneMk7Moves.SENTRY_ID -> { // v0.17.7 (user): the Mk VII's C tap`,`			case com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.C_ID -> { // v0.18.11: the dome keeps its own cooldown / energy
				cd = com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.DOME_COOLDOWN_TICKS;
				cost = com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.DOME_ENERGY;
			}
			case EraOneMk7Moves.SENTRY_ID -> { // v0.17.7 (user): the Mk VII's C tap`],
[P,`EraTwoMk8Moves.ZERO_G_ID, EraTwoMk8Moves.WEAPON_ID);`,`EraTwoMk8Moves.ZERO_G_ID, EraTwoMk8Moves.WEAPON_ID,
			com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.C_ID); // v0.18.11`],
[P,`im[236789]_(repulsor|wheel)`,`im([236789]|1[1-5])_(repulsor|wheel)`],
[B+'hero/guide/HeroPackGuide.java',`"mark_4", "mark_v", "mark_2", "mark_6", "mark_vii", "mark_9", "mark_8"}) {
`,`"mark_4", "mark_v", "mark_2", "mark_6", "mark_vii", "mark_9", "mark_8", "mark_11"}) {
				if (com.projecthero.mod.ironman.suit.EraThree.hidden(step)) {
					continue; // v0.18.11: Era III is held back from public builds
				}
`],
[B+'hero/guide/HeroPackGuide.java',`"mark_vii", "mark_9", "mark_8", "platform", "gantry", "combat", "jarvis",
					"sentry", "armour_rules", "micro_repeaters"}) {`,`"mark_vii", "mark_9", "mark_8", "era3", "mark_11", "platform", "gantry", "combat", "jarvis",
					"sentry", "armour_rules", "micro_repeaters"}) {
				if (com.projecthero.mod.ironman.suit.EraThree.hidden(section) || "era3".equals(section) && com.projecthero.mod.ironman.suit.EraThree.hidden()) {
					continue; // v0.18.11
				}
				//`],
[R+'compat/jei/ProjectHeroJeiPlugin.java',`		for (com.projecthero.mod.ironman.suit.IronManSuit suit : com.projecthero.mod.ironman.suit.IronManSuits.all()) {
`,`		for (com.projecthero.mod.ironman.suit.IronManSuit suit : com.projecthero.mod.ironman.suit.IronManSuits.all()) {
			if (com.projecthero.mod.ironman.suit.EraThree.hidden(suit.id())) {
				continue; // v0.18.11: Era III held back
			}
`],
[R+'compat/jei/ProjectHeroJeiPlugin.java',`		// v0.17.7 (user-approved): the Hulkbuster's own moveset`,`		// v0.18.11 Era III: one info page per Sentry Age suit (moves, Sentry Mode + the C call), one for the two new parts
		if (!com.projecthero.mod.ironman.suit.EraThree.hidden()) {
			for (String id : com.projecthero.mod.ironman.suit.EraThree.SUITS) {
				java.util.List<ItemStack> pieces = new java.util.ArrayList<>();
				for (net.minecraft.world.item.ArmorItem.Type t : net.minecraft.world.item.ArmorItem.Type.values()) {
					if (t != net.minecraft.world.item.ArmorItem.Type.BODY) {
						pieces.add(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.armor(id, t)));
					}
				}
				registration.addItemStackInfo(pieces, net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_" + id),
						net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_" + id + ".sentry"),
						net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_era3.call"));
			}
			registration.addItemStackInfo(java.util.List.of(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.ARC_REACTOR_MK3),
					new ItemStack(com.projecthero.mod.ironman.item.IronManItems.AI_CORE)),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_era3.parts"));
		}
		// v0.17.7 (user-approved): the Hulkbuster's own moveset`],
];
