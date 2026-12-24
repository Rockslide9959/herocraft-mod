const B='src/main/java/com/projecthero/mod/ironman/',E=B+'ability/era1/',C='src/client/java/com/projecthero/mod/client/',P='com.projecthero.mod.ironman.ability.era1.';
module.exports=[
// EraThree
[B+'suit/EraThree.java','	public static final String SENTINEL = "mark_11";\n','	public static final String SENTINEL = "mark_11";\n	public static final String WRAITH = "mark_12";\n'],
[B+'suit/EraThree.java','	/** How a suit behaves in Sentry Mode. Ranges in blocks, times in ticks. */','	/** How a suit behaves in Sentry Mode. Ranges in blocks, times in ticks. {@code rocketTicks} 0 = it has no rockets. */'],
[B+'suit/EraThree.java','				new SentryDef(24.0, 18f, 30, 10f, 100)));\n','				new SentryDef(24.0, 18f, 30, 10f, 100)));\n		put(new Def(WRAITH, 12, 5, MK6_LOOK, new int[] { 4, 9, 7, 4 }, 4.0f, 1, 1300f, 1900f, 3.0f, 9f,\n				new SentryDef(20.0, 15f, 30, 0f, 0)));\n'],
// common
[E+'EraThreeCommon.java','	private static final Map<String, CKey> C_KEYS = new HashMap<>();\n',`	private static final Map<String, CKey> C_KEYS = new HashMap<>();
	private static final Map<String, CKey> BY_MOVE = new HashMap<>();
	/** True while a parked suit fires: its shots carry the owner's name but are not the owner's own attack. */
	public static boolean sentryActing;
`],
[E+'EraThreeCommon.java','		C_KEYS.put(key.suit(), key);\n','		C_KEYS.put(key.suit(), key);\n		BY_MOVE.put(key.cId(), key);\n'],
[E+'EraThreeCommon.java','	static boolean wearing(ServerPlayer p, String suit) {',`	/** Is this kit move an Era III C key (its tap and its hold check and pay their own)? */
	public static boolean isC(String moveId) {
		return cMove(moveId) != null;
	}

	/** Cooldown (ticks) and energy of an Era III C key's tap move; null for any other move. */
	public static float[] cMove(String moveId) {
		IronManEraOne.has(moveId); // the moves are registered
		CKey k = BY_MOVE.get(moveId);
		return k == null ? null : new float[] { k.tapCooldown(), k.tapEnergy() };
	}

	/**
	 * A synced note for the HUD's key cell {@code cell} (1 = R .. 6 = C): {@code Long.MAX_VALUE} = lit until cleared, a small number = that
	 * count, null = nothing. Its word is {@code hud.projecthero.ironman.e3.<suit>.<cell>}.
	 */
	static void flag(ServerPlayer p, String suit, int cell, Long value) {
		String k = suit + "/e3_lit_" + cell;
		TonyStarkState st = TonyStark.state(p);
		if (java.util.Objects.equals(st.abilityReadyAt.get(k), value)) {
			return;
		}
		TonyStarkState c = st.copy();
		if (value == null) {
			c.abilityReadyAt.remove(k);
		} else {
			c.abilityReadyAt.put(k, value);
		}
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.TONY_STARK_STATE, c);
	}

	/** Either side: the note on that key cell ({@link #flag}); 0 = none. */
	public static long lit(TonyStarkState state, String suit, int cell) {
		return state == null ? 0L : state.abilityReadyAt.getOrDefault(suit + "/e3_lit_" + cell, 0L);
	}

	static boolean wearing(ServerPlayer p, String suit) {`],
[E+'EraThreeCommon.java','import com.projecthero.mod.ironman.ability.IronManComicKit;\n','import com.projecthero.mod.ironman.ability.IronManComicKit;\nimport com.projecthero.mod.ironman.data.TonyStarkState;\n'],
[E+'EraThreeCommon.java','	static void serverTick(MinecraftServer server) {\n','	static void serverTick(MinecraftServer server) {\n		EraThreeDash.serverTick(server);\n		EraThreeWraith.serverTick(server);\n'],
[E+'EraThreeCommon.java','		HELD.clear();\n','		HELD.clear();\n		sentryActing = false;\n		EraThreeDash.clear();\n		EraThreeMarks.clear();\n		EraThreeWraith.clear();\n'],
[E+'EraThreeSentinel.java','register((handler, server) -> PLAYERS.remove(handler.getPlayer().getUUID()));','register((handler, server) -> {\n			PLAYERS.remove(handler.getPlayer().getUUID());\n			EraThreeMarks.forget(handler.getPlayer().getUUID());\n			EraThreeWraith.forget(handler.getPlayer().getUUID());\n		});'],
[E+'IronManEraOne.java','			EraThreeSentinel.init(); // v0.18.11: the Mk XI Sentinel\n','			EraThreeSentinel.init(); // v0.18.11: the Mk XI Sentinel\n			EraThreeWraith.init(); // v0.18.11: the Mk XII Wraith\n'],
[E+'EraOneMk5Stealth.java','		if (!JAMMERS.isEmpty() && !EraOneMk5Moves.boss(self) && self instanceof Enemy) {','		// v0.18.11 Mk XII Wraith: its Full Cloak\n		if (EraThreeWraith.hides(self, target)) {\n			return true;\n		}\n		if (!JAMMERS.isEmpty() && !EraOneMk5Moves.boss(self) && self instanceof Enemy) {'],
// armoury
[E+'ArmourySpec.java','				180f, 8f, 10f, 16f));\n	}',`				180f, 8f, 10f, 16f));
		// MARK 12 WRAITH: the lightest hitter of Era III
		put(new Spec("mark_12", "im12",
				16f, 10, 12f,
				10f, s(8), 28f,
				19f, s(3), 24f,
				19f, s(6), 18f,
				UnibeamKind.VENTED, 16f, 0, VENT_RELEASE_COOLDOWN_TICKS, 18f, 12f,
				List.of(W_LASERS, W_ROCKETS, W_TRACTOR, W_POWER_TAP, W_SEARCHLIGHT, W_SHIELD),
				90f, 7f, 9f, 0f));
	}`],
// damage
[B+'IronManDamage.java','			scaled = amount * outgoingMultiplier(attacker, entity);\n		}\n','			scaled = amount * outgoingMultiplier(attacker, entity)\n					* com.projecthero.mod.ironman.ability.era1.EraThreeWraith.outgoing(attacker, entity, source); // v0.18.11: the first hit out of the cloak\n		}\n		if (source.getEntity() instanceof ServerPlayer attacker && attacker != entity) {\n			scaled *= com.projecthero.mod.ironman.ability.era1.EraThreeMarks.factor(attacker, entity); // v0.18.11: Ghost Net / Star Mark, the squad\'s hits too\n		}\n'],
[B+'IronManEnergy.java','		if (!real(suitId)) {\n			return false;\n		}\n		TonyStarkState s = player','		if (!real(suitId)) {\n			return false;\n		}\n		if (com.projecthero.mod.ironman.ability.era1.EraThreeWraith.jammed(player)) {\n			return true; // v0.18.11: hit by a Wraith\'s Blackout\n		}\n		TonyStarkState s = player'],
[B+'IronManEnergy.java','	/** v0.16.7: the suit just browned out --','	/** v0.18.11: a Wraith\'s Blackout -- the same stop as a brownout, without touching the charge (it works again by itself). */\n	public static void jammed(ServerPlayer player, String suitId) {\n		IronManSuitTicker.shutDownAllSystems(player, TonyStark.state(player), IronManSuits.byId(suitId));\n		com.projecthero.mod.ironman.IronManFlight.setFlying(player, false);\n		player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.ironman.e3mk12.jammed")\n				.withStyle(net.minecraft.ChatFormatting.RED), true);\n		IronManSounds.play(player, IronManSounds.POWER_FAIL, 0.8f, 0.9f);\n	}\n\n	/** v0.16.7: the suit just browned out --'],
// kit
[B+'ability/IronManComicKit.java','import com.projecthero.mod.ironman.ability.era1.EraThreeSentinel;\n','import com.projecthero.mod.ironman.ability.era1.EraThreeSentinel;\nimport com.projecthero.mod.ironman.ability.era1.EraThreeWraith;\n'],
[B+'ability/IronManComicKit.java','				reg(new Move(EraThreeSentinel.C_ID, Input.HOLD, 0, 0f, Items.BEACON, EraThreeSentinel.C_ID)));\n',`				reg(new Move(EraThreeSentinel.C_ID, Input.HOLD, 0, 0f, Items.BEACON, EraThreeSentinel.C_ID)));

		// MK XII WRAITH (mark_12): G Backstab Blink / Blackout, X Ghost Step / Full Cloak, C tap Ghost Net / hold Reactor Overload
		en(tap(EraThreeWraith.OVERLOAD_ID, EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraThreeCommon.OVERLOAD_ENERGY);
		kit6("mark_12", armouryR("mark_12"),
				key(en(tap(EraThreeWraith.BLINK_ID, EraThreeWraith.BLINK_COOLDOWN_TICKS, EraThreeWraith.BLINK_DAMAGE, Items.ENDER_PEARL), EraThreeWraith.BLINK_ENERGY),
						en(tap(EraThreeWraith.BLACKOUT_ID, EraThreeWraith.BLACKOUT_COOLDOWN_TICKS, EraThreeWraith.BLACKOUT_DAMAGE, Items.SCULK_SHRIEKER), EraThreeWraith.BLACKOUT_ENERGY)),
				key(en(tap(EraThreeWraith.STEP_ID, EraThreeWraith.STEP_COOLDOWN_TICKS, 0f, Items.PHANTOM_MEMBRANE), EraThreeWraith.STEP_ENERGY),
						enPerSecond(tap(EraThreeWraith.CLOAK_ID, EraThreeWraith.CLOAK_COOLDOWN_TICKS, 0f, Items.TINTED_GLASS), EraThreeWraith.CLOAK_ENERGY_PER_SECOND)),
				armouryZ("mark_12"), armouryV("mark_12"),
				reg(new Move(EraThreeWraith.C_ID, Input.HOLD, 0, 0f, Items.COBWEB, EraThreeWraith.C_ID)));
`],
[B+'ability/IronManComicMoves.java','				// v0.18.11: the Mk XI\'s C (tap Aegis Dome, hold Reactor Overload) checks and pays its own\n				|| com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.C_ID.equals(m.id());','				// v0.18.11: every Era III C (tap the suit\'s move, hold Reactor Overload) checks and pays its own\n				|| com.projecthero.mod.ironman.ability.era1.EraThreeCommon.isC(m.id());'],
[B+'ability/IronManComicMoves.java','			return com.projecthero.mod.ironman.ability.era1.IronManEraOne.fire(p, suit, m, pressed);','			boolean ok = com.projecthero.mod.ironman.ability.era1.IronManEraOne.fire(p, suit, m, pressed);\n			com.projecthero.mod.ironman.ability.era1.EraThreeWraith.moved(p, m, pressed, ok); // v0.18.11: an attack shows a cloaked Wraith\n			return ok;'],
// page
[B+'ui/IronManSuitPage.java','			EraTwoMk8Moves.ZERO_G_ID, EraTwoMk8Moves.WEAPON_ID,\n			com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.C_ID); // v0.18.11 // v0.17.7','			EraTwoMk8Moves.ZERO_G_ID, EraTwoMk8Moves.WEAPON_ID); // v0.17.7'],
[B+'ui/IronManSuitPage.java','		switch (m.id()) {\n			case EraTwoMk6Moves.RAM_ID -> { // v0.17.7 (user): the Mk VI\'s C tap keeps','		float[] era3 = com.projecthero.mod.ironman.ability.era1.EraThreeCommon.cMove(m.id());\n		if (era3 != null) { // v0.18.11: an Era III C tap keeps its own cooldown / energy\n			cd = (int) era3[0];\n			cost = era3[1];\n		}\n		switch (m.id()) {\n			case EraTwoMk6Moves.RAM_ID -> { // v0.17.7 (user): the Mk VI\'s C tap keeps'],
[B+'ui/IronManSuitPage.java',`			case com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.C_ID -> { // v0.18.11: the dome keeps its own cooldown / energy
				cd = com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.DOME_COOLDOWN_TICKS;
				cost = com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.DOME_ENERGY;
			}
`,''],
// flight
['src/main/java/com/projecthero/mod/flight/FlightSpeeds.java','the slowest of Era III\n','the slowest of Era III\n	IRON_MAN_MK12(20, 52, 75, 0xB59CFF), // Wraith\n'],
['src/main/java/com/projecthero/mod/flight/FlightSpeeds.java','			case "mark_11" -> IRON_MAN_MK11; // v0.18.11 Era III\n','			case "mark_11" -> IRON_MAN_MK11; // v0.18.11 Era III\n			case "mark_12" -> IRON_MAN_MK12;\n'],
// recipes
[B+'fabricator/FabricatorRecipes.java','// v0.18.11: Mk XI SENTINEL\n','// v0.18.11: Mk XI SENTINEL\n			eraThreeSet("mark_12", 9, IronManItems.STEALTH_COATING); // Mk XII WRAITH\n'],
[B+'fabricator/FabricatorRecipes.java','"mark_8", "mark_11"); // v0.18.11: + Era III','"mark_8", "mark_11", "mark_12"); // v0.18.11: + Era III'],
// guide
['src/main/java/com/projecthero/mod/hero/guide/HeroPackGuide.java','"mark_9", "mark_8", "mark_11"}) {','"mark_9", "mark_8", "mark_11", "mark_12"}) {'],
['src/main/java/com/projecthero/mod/hero/guide/HeroPackGuide.java','"era3", "mark_11", "platform"','"era3", "mark_11", "mark_12", "platform"'],
// decoy
[B+'entity/IronManHoloDecoyEntity.java','	public static final int STYLE_MK2 = 3;\n','	public static final int STYLE_MK2 = 3;\n	/** v0.18.11 the Mk XII Wraith\'s Ghost Step image: the suit itself (its {@code EraThree} look), standing still. */\n	public static final int STYLE_ERA3 = 4;\n'],
[C+'ironman/IronManHoloDecoyRenderer.java','		if (entity.style() == IronManHoloDecoyEntity.STYLE_MK2) {\n			// v0.17.7','		if (entity.style() == IronManHoloDecoyEntity.STYLE_MK2 || entity.style() == IronManHoloDecoyEntity.STYLE_ERA3) {\n			// v0.17.7'],
[C+'ironman/IronManHoloDecoyRenderer.java','			return MK7_SUIT;\n		}\n','			return MK7_SUIT;\n		}\n		if (entity.style() == IronManHoloDecoyEntity.STYLE_ERA3) {\n			return ResourceLocation.fromNamespaceAndPath("projecthero", "textures/armor/"\n					+ com.projecthero.mod.ironman.suit.EraThree.look(com.projecthero.mod.ironman.suit.EraThree.WRAITH) + ".png"); // v0.18.11\n		}\n'],
// HUD
[C+'gui/IronManHud.java','		boolean mk9 = com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.SUIT.equals(suitId);\n		boolean mk9WhiteHot',`		// v0.18.11 Era III: a cell lit by its suit (the Wraith's cloak), or showing a count
		long e3Lit = com.projecthero.mod.ironman.suit.EraThree.is(suitId) ? com.projecthero.mod.ironman.ability.era1.EraThreeCommon.lit(state, suitId, o + 1) : 0L;
		boolean mk9 = com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.SUIT.equals(suitId);
		boolean mk9WhiteHot`],
[C+'gui/IronManHud.java','		if (mk5Camo && !offline) {',`		if (e3Lit > 0L && !offline) {
			if (e3Lit == Long.MAX_VALUE) {
				VanillaHudExtras.tint(s, i, 0x3060D0FF);
			}
			cellTag(s, font, i, Component.translatable("hud.projecthero.ironman.e3." + suitId + "." + (o + 1), e3Lit).getString());
		}
		if (mk5Camo && !offline) {`],
[C+'gui/IronManHud.java','						|| aLit) && !offline);','						|| aLit || e3Lit == Long.MAX_VALUE) && !offline);'],
];
