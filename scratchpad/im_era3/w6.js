// Mk XIV Starbound: every wire
const B='src/main/java/com/projecthero/mod/ironman/',E=B+'ability/era1/',C='src/client/java/com/projecthero/mod/client/',P='com.projecthero.mod.ironman.ability.era1.';
const S=B+'entity/IronManSentryEntity.java',L=P+'EraThreeStarbound',HG='src/main/java/com/projecthero/mod/hero/guide/HeroPackGuide.java',FS='src/main/java/com/projecthero/mod/flight/FlightSpeeds.java';
module.exports=[
[B+'suit/EraThree.java','	public static final String LEVIATHAN = "mark_13";\n','	public static final String LEVIATHAN = "mark_13";\n	public static final String STARBOUND = "mark_14";\n'],
[B+'suit/EraThree.java','				new SentryDef(24.0, 17f, 30, 0f, 0)));\n','				new SentryDef(24.0, 17f, 30, 0f, 0)));\n		put(new Def(STARBOUND, 14, 5, MK6_LOOK, new int[] { 4, 9, 7, 4 }, 4.5f, 1, 1600f, 2100f, 3.0f, 9f,\n				new SentryDef(48.0, 22f, 40, 0f, 0)));\n'],
[B+'suit/IronManSuits.java','				own.stealth(); // silent steps, jets and landings; sculk hears nothing\n			}\n','				own.stealth(); // silent steps, jets and landings; sculk hears nothing\n			} else if (EraThree.STARBOUND.equals(id)) {\n				own.hazardImmune(); // vacuum cold and re-entry heat\n			}\n'],
[B+'suit/IronManSuits.java','					.fullBodyShield()\n					.altitudeCeiling(320.0)\n','					.fullBodyShield()\n					.altitudeCeiling(EraThree.STARBOUND.equals(id) ? 0.0 : 320.0) // the Starbound has no height limit\n'],
[E+'EraThreeCommon.java','		EraThreeLeviathan.serverTick(server);\n','		EraThreeLeviathan.serverTick(server);\n		EraThreeStarbound.serverTick(server);\n'],
[E+'EraThreeCommon.java','		EraThreeLeviathan.clear();\n','		EraThreeLeviathan.clear();\n		EraThreeStarbound.clear();\n'],
[E+'EraThreeCommon.java','	/** A worn Era III suit\'s reactor regen: the Leviathan dried out (x0.5); 1 for every other suit. */','	/** A worn Era III suit\'s reactor regen: the Leviathan dried out (x0.5), the Starbound in the sun (x2) or under a roof (x0.5). */'],
[E+'EraThreeCommon.java','EraThreeLeviathan.regenFactor(p) : 1f;','EraThreeLeviathan.regenFactor(p)\n				: EraThreeStarbound.SUIT.equals(suitId) ? EraThreeStarbound.regenFactor(p) : 1f;'],
[E+'EraThreeSentinel.java','			EraThreeLeviathan.forget(handler.getPlayer().getUUID());\n','			EraThreeLeviathan.forget(handler.getPlayer().getUUID());\n			EraThreeStarbound.forget(handler.getPlayer().getUUID());\n'],
[E+'IronManEraOne.java','			EraThreeLeviathan.init(); // v0.18.11: the Mk XIII Leviathan\n','			EraThreeLeviathan.init(); // v0.18.11: the Mk XIII Leviathan\n			EraThreeStarbound.init(); // v0.18.11: the Mk XIV Starbound\n'],
[E+'ArmourySpec.java','				120f, 7f, 14f, 15f));\n	}',`				120f, 7f, 14f, 15f));
		// MARK 14 STARBOUND: the strongest Unibeam of Era III
		put(new Spec("mark_14", "im14",
				18f, 10, 12f,
				12f, s(8), 28f,
				21f, s(3), 24f,
				21f, s(6), 18f,
				UnibeamKind.VENTED, 20f, 0, VENT_RELEASE_COOLDOWN_TICKS, 18f, 12f,
				List.of(W_SHIELD, W_LASERS, W_ROCKETS, W_TRACTOR, W_POWER_TAP, W_SEARCHLIGHT),
				110f, 9f, 10f, 0f));
	}`],
[B+'ability/IronManComicMoves.java','				|| com.projecthero.mod.ironman.ability.era1.EraThreeCommon.isC(m.id());','				|| com.projecthero.mod.ironman.ability.era1.EraThreeCommon.isC(m.id())\n				// v0.18.11 Mk XIV: the Slingshot Point pays when it is left, so the press that snaps back always gets through\n				|| com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.POINT_ID.equals(m.id());'],
[B+'ability/IronManComicKit.java','import com.projecthero.mod.ironman.ability.era1.EraThreeWraith;\n','import com.projecthero.mod.ironman.ability.era1.EraThreeStarbound;\nimport com.projecthero.mod.ironman.ability.era1.EraThreeWraith;\n'],
[B+'ability/IronManComicKit.java','				reg(new Move(EraThreeLeviathan.C_ID, Input.HOLD, 0, 0f, Items.HEART_OF_THE_SEA, EraThreeLeviathan.C_ID)));\n',`				reg(new Move(EraThreeLeviathan.C_ID, Input.HOLD, 0, 0f, Items.HEART_OF_THE_SEA, EraThreeLeviathan.C_ID)));

		// MK XIV STARBOUND (mark_14): G Star Cutter / Orbital Lance, X Blink (two charges, EraThreeStarbound times them) / Slingshot Point,
		// C tap Star Mark / hold Reactor Overload
		en(tap(EraThreeStarbound.OVERLOAD_ID, EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraThreeCommon.OVERLOAD_ENERGY);
		kit6("mark_14", armouryR("mark_14"),
				key(en(tap(EraThreeStarbound.CUTTER_ID, EraThreeStarbound.CUTTER_COOLDOWN_TICKS, EraThreeStarbound.CUTTER_DAMAGE, Items.AMETHYST_SHARD), EraThreeStarbound.CUTTER_ENERGY),
						en(tap(EraThreeStarbound.LANCE_ID, EraThreeStarbound.LANCE_COOLDOWN_TICKS, EraThreeStarbound.LANCE_DAMAGE, Items.END_CRYSTAL), EraThreeStarbound.LANCE_ENERGY)),
				key(en(tap(EraThreeStarbound.BLINK_ID, 0, 0f, Items.ENDER_EYE), EraThreeStarbound.BLINK_ENERGY),
						en(tap(EraThreeStarbound.POINT_ID, EraThreeStarbound.POINT_COOLDOWN_TICKS, 0f, Items.LODESTONE), EraThreeStarbound.POINT_ENERGY)),
				armouryZ("mark_14"), armouryV("mark_14"),
				reg(new Move(EraThreeStarbound.C_ID, Input.HOLD, 0, 0f, Items.NETHER_STAR, EraThreeStarbound.C_ID)));
`],
[B+'ui/IronManSuitPage.java','		switch (m.id()) {\n			case EraTwoMk6Moves.RAM_ID -> { // v0.17.7 (user): the Mk VI\'s C tap keeps','		switch (m.id()) {\n			case com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.BLINK_ID -> cd = com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.BLINK_CHARGE_TICKS; // v0.18.11: a charge\n			case EraTwoMk6Moves.RAM_ID -> { // v0.17.7 (user): the Mk VI\'s C tap keeps'],
[FS,'(under water: EraThreeLeviathan)\n','(under water: EraThreeLeviathan)\n	IRON_MAN_MK14(20, 58, 90, 0x9FC4FF), // Starbound: the fastest of Era III\n'],
[FS,'			case "mark_13" -> IRON_MAN_MK13;\n','			case "mark_13" -> IRON_MAN_MK13;\n			case "mark_14" -> IRON_MAN_MK14;\n'],
[B+'fabricator/FabricatorRecipes.java','// Mk XIII LEVIATHAN\n','// Mk XIII LEVIATHAN\n			eraThreeSet("mark_14", 10, IronManItems.THERMAL_SHIELDING); // Mk XIV STARBOUND\n'],
[B+'fabricator/FabricatorRecipes.java','"mark_13"); // v0.18.11: + Era III','"mark_13", "mark_14"); // v0.18.11: + Era III'],
[HG,'"mark_12", "mark_13"}) {','"mark_12", "mark_13", "mark_14"}) {'],
[HG,'"mark_13", "platform"','"mark_13", "mark_14", "platform"'],
[B+'entity/IronManEntityTypes.java','	/** v0.17.7: an ejected Hulkbuster part,',`	/** v0.18.11: the Mk XIV Starbound's Orbital Lance (never saved). */
	public static final EntityType<OrbitalLanceEntity> ORBITAL_LANCE = register("iron_man_orbital_lance",
			EntityType.Builder.<OrbitalLanceEntity>of(OrbitalLanceEntity::new, MobCategory.MISC)
					.sized(0.5f, 0.5f)
					.fireImmune()
					.clientTrackingRange(10)
					.updateInterval(1)
					.noSave()
					.build("iron_man_orbital_lance"));

	/** v0.17.7: an ejected Hulkbuster part,`],
[C+'ironman/IronManSentryClient.java',"// v0.18.11: the Mk XIII Leviathan's wave\n","// v0.18.11: the Mk XIII Leviathan's wave\n		EntityRendererRegistry.register(IronManEntityTypes.ORBITAL_LANCE, OrbitalLanceRenderer::new); // v0.18.11: the Mk XIV Starbound's beam from the sky\n"],
[C+'ironman/IronManAbilityVisuals.java','			case 39, 40 -> 3;','			case 41 -> 5; // v0.18.11 Mk XIV star laser (Star Cutter, its sentry)\n			case 39, 40 -> 3;'],
[C+'ironman/IronManAbilityVisuals.java','			case com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.BEAM_RED_REPULSOR ->','			case com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.BEAM_STAR -> { // v0.18.11 Mk XIV: a thin blue-white star laser\n				width = 0.13f;\n				colour = com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.BEAM_STAR_COLOUR;\n			}\n			case com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.BEAM_RED_REPULSOR ->'],
// Sentry Mode: the high watch
[S,`		if (mode == REGULAR) {
			if (holdFire) {`,`		boolean star = ${L}.SUIT.equals(suitId());
		if (mode == REGULAR) {
			if (star) {
				if (retarget || distanceTo(target) > stayRange() || tickCount % 5 == 0) {
					target = watchTarget(level, owner);
				}
			} else if (holdFire) {`],
[S,`			if (!(com.projecthero.mod.ironman.ability.era1.EraThreeLeviathan.SUIT.equals(suitId()) && patrolWater(level, owner))) {`,`			if (star) {
				highWatch(level, owner);
			} else if (!(com.projecthero.mod.ironman.ability.era1.EraThreeLeviathan.SUIT.equals(suitId()) && patrolWater(level, owner))) {`],
[S,`			} else if (retarget) {
				target = pickGuardTarget(level, owner);
			}`,`			} else if (retarget) {
				LivingEntity marked = star ? ${L}.sentryMark(this, owner, e -> canSee(level, e)) : null;
				target = marked != null ? marked : pickGuardTarget(level, owner);
			}`],
[S,'	/** A spot to swim at in this column',`	/** v0.18.11 Mk XIV Starbound in Stay: its owner's Star Mark first, then whoever hit them, then the enemy nearest its post. */
	private LivingEntity watchTarget(ServerLevel level, ServerPlayer owner) {
		LivingEntity marked = ${L}.sentryMark(this, owner, e -> canSee(level, e));
		if (marked != null) {
			return marked;
		}
		LivingEntity by = owner.getLastHurtByMob();
		if (by != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < HeroTargets.RECENT_ATTACK_TICKS && by.isAlive() && by.level() == level
				&& HeroTargets.isHostile(owner, by) && distanceTo(by) <= stayRange() && canSee(level, by)) {
			return by;
		}
		LivingEntity best = null;
		for (LivingEntity e : HeroTargets.hostiles(level, owner, HeroTargets.around(post, ${L}.POST_RANGE))) {
			if (e.position().distanceTo(post) <= ${L}.POST_RANGE && canSee(level, e)
					&& (best == null || e.distanceToSqr(post) < best.distanceToSqr(post))) {
				best = e;
			}
		}
		return best;
	}

	/** v0.18.11 Mk XIV Starbound: hovers over its post (lower under a roof) and comes down while its owner stands by the post. */
	private void highWatch(ServerLevel level, ServerPlayer owner) {
		Vec3 to = owner.position().subtract(post);
		if (to.horizontalDistance() < ${L}.COME_DOWN && Math.abs(to.y) < 6) {
			if (position().distanceTo(post) < 0.6 || onGround() && !flying) {
				walk(Vec3.ZERO);
				if (target == null) {
					faceTowards(owner.position());
				}
			} else {
				settle(post, target == null ? owner.position() : null);
			}
			return;
		}
		Vec3 top = post.add(0, ${L}.WATCH_HEIGHT, 0);
		HitResult roof = level.clip(new ClipContext(post.add(0, 1.9, 0), top.add(0, 2.2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (roof.getType() != HitResult.Type.MISS) {
			top = new Vec3(post.x, Math.max(post.y, roof.getLocation().y - 2.4), post.z);
		}
		swim(top.add(0, Math.sin(tickCount * 0.06) * 0.15, 0), null);
	}

	/** A spot to swim at in this column`],
[S,'		} else {\n			IronManBeamPayload beam = new IronManBeamPayload(origin, end, 0);\n			for (ServerPlayer viewer : level.players()) {\n				if (viewer.distanceToSqr(this) < 128 * 128 && ServerPlayNetworking.canSend(viewer, IronManBeamPayload.TYPE)) {\n					ServerPlayNetworking.send(viewer, beam);\n				}\n			}\n			com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.sentryRepulsor(owner, origin, t, d.repulsor());',`		} else {
			IronManBeamPayload beam = new IronManBeamPayload(origin, end, ${L}.SUIT.equals(suitId()) ? ${L}.BEAM_STAR : 0);
			for (ServerPlayer viewer : level.players()) {
				if (viewer.distanceToSqr(this) < 128 * 128 && ServerPlayNetworking.canSend(viewer, IronManBeamPayload.TYPE)) {
					ServerPlayNetworking.send(viewer, beam);
				}
			}
			com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.sentryRepulsor(owner, origin, t, d.repulsor());`],
];
