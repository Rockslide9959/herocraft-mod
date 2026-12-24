// Mk XIII Leviathan: every wire
const B='src/main/java/com/projecthero/mod/ironman/',E=B+'ability/era1/',C='src/client/java/com/projecthero/mod/client/',P='com.projecthero.mod.ironman.ability.era1.';
const S=B+'entity/IronManSentryEntity.java',L=P+'EraThreeLeviathan';
module.exports=[
[B+'suit/EraThree.java','	public static final String WRAITH = "mark_12";\n','	public static final String WRAITH = "mark_12";\n	public static final String LEVIATHAN = "mark_13";\n'],
[B+'suit/EraThree.java','				new SentryDef(20.0, 15f, 30, 0f, 0)));\n','				new SentryDef(20.0, 15f, 30, 0f, 0)));\n		put(new Def(LEVIATHAN, 13, 5, MK6_LOOK, new int[] { 4, 9, 7, 4 }, 4.5f, 1, 1600f, 2000f, 3.0f, 9f,\n				new SentryDef(24.0, 17f, 30, 0f, 0)));\n'],
[E+'EraThreeCommon.java','		EraThreeWraith.serverTick(server);\n','		EraThreeWraith.serverTick(server);\n		EraThreeLeviathan.serverTick(server);\n'],
[E+'EraThreeCommon.java','		EraThreeWraith.clear();\n','		EraThreeWraith.clear();\n		EraThreeLeviathan.clear();\n'],
[E+'EraThreeCommon.java','	static boolean wearing(ServerPlayer p, String suit) {',`	/** A worn Era III suit's reactor regen: the Leviathan dried out (x0.5); 1 for every other suit. */
	public static float regenFactor(ServerPlayer p, String suitId) {
		return EraThreeLeviathan.SUIT.equals(suitId) ? EraThreeLeviathan.regenFactor(p) : 1f;
	}

	static boolean wearing(ServerPlayer p, String suit) {`],
[E+'EraThreeSentinel.java','			EraThreeWraith.forget(handler.getPlayer().getUUID());\n','			EraThreeWraith.forget(handler.getPlayer().getUUID());\n			EraThreeLeviathan.forget(handler.getPlayer().getUUID());\n'],
[E+'IronManEraOne.java','			EraThreeWraith.init(); // v0.18.11: the Mk XII Wraith\n','			EraThreeWraith.init(); // v0.18.11: the Mk XII Wraith\n			EraThreeLeviathan.init(); // v0.18.11: the Mk XIII Leviathan\n'],
[E+'ArmourySpec.java','	/** Every wheel weapon, in a stable order. */','	/** v0.18.11 Mk XIII Leviathan: four homing torpedoes ({@code EraThreeLeviathan.torpedoFan}). */\n	public static final String W_TORPEDOES = "imw_torpedo_fan";\n	/** Every wheel weapon, in a stable order. */'],
[E+'ArmourySpec.java','			W_LASERS, W_ROCKETS, W_PRESSOR, W_BLADES, W_MINIGUNS);','			W_LASERS, W_ROCKETS, W_PRESSOR, W_BLADES, W_MINIGUNS, W_TORPEDOES);'],
[E+'ArmourySpec.java','				90f, 7f, 9f, 0f));\n	}',`				90f, 7f, 9f, 0f));
		// MARK 13 LEVIATHAN: the deep sea; its four rockets are the Torpedo Fan (14 each)
		put(new Spec("mark_13", "im13",
				17f, 10, 12f,
				11f, s(8), 28f,
				20f, s(3), 24f,
				24f, s(6), 18f,
				UnibeamKind.VENTED, 17f, 0, VENT_RELEASE_COOLDOWN_TICKS, 18f, 12f,
				List.of(W_TORPEDOES, W_LASERS, W_PRESSOR, W_TRACTOR, W_POWER_TAP, W_SEARCHLIGHT, W_SHIELD),
				120f, 7f, 14f, 15f));
	}`],
[E+'IronManArmoury.java','			case ArmourySpec.W_PRESSOR -> {\n				if (pressed && ready(p, spec, w)',`			case ArmourySpec.W_TORPEDOES -> { // v0.18.11 Mk XIII
				if (pressed && ready(p, spec, w) && IronManEraOne.canPayAmount(p, suit, EraThreeLeviathan.FAN_ENERGY)) {
					EraThreeLeviathan.torpedoFan(p, spec.rocketletDamage());
					cooldown(p, spec, w, EraThreeLeviathan.FAN_COOLDOWN_TICKS);
					IronManEraOne.payAmount(p, suit, EraThreeLeviathan.FAN_ENERGY);
				}
			}
			case ArmourySpec.W_PRESSOR -> {
				if (pressed && ready(p, spec, w)`],
[B+'IronManDamage.java','		factor *= com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.incomingFactor(player, suit, source);\n','		factor *= com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.incomingFactor(player, suit, source);\n		factor *= com.projecthero.mod.ironman.ability.era1.EraThreeLeviathan.incomingFactor(player, suit, source); // v0.18.11 Mk XIII: lightning x1.5\n'],
[B+'IronManEnergy.java','EraTwoMk8Moves.solarMultiplier(player) : 1f));','EraTwoMk8Moves.solarMultiplier(player) : 1f)\n						* com.projecthero.mod.ironman.ability.era1.EraThreeCommon.regenFactor(player, suit.id())); // v0.18.11'],
[B+'ability/IronManComicKit.java','import com.projecthero.mod.ironman.ability.era1.EraThreeSentinel;\n','import com.projecthero.mod.ironman.ability.era1.EraThreeLeviathan;\nimport com.projecthero.mod.ironman.ability.era1.EraThreeSentinel;\n'],
[B+'ability/IronManComicKit.java','		// v0.17.7 (user): the Mk 7 Shoulder Miniguns (held;','		en(tap(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_TORPEDOES, EraThreeLeviathan.FAN_COOLDOWN_TICKS, 0f, Items.PRISMARINE_SHARD), EraThreeLeviathan.FAN_ENERGY); // v0.18.11\n		// v0.17.7 (user): the Mk 7 Shoulder Miniguns (held;'],
[B+'ability/IronManComicKit.java','				reg(new Move(EraThreeWraith.C_ID, Input.HOLD, 0, 0f, Items.COBWEB, EraThreeWraith.C_ID)));\n',`				reg(new Move(EraThreeWraith.C_ID, Input.HOLD, 0, 0f, Items.COBWEB, EraThreeWraith.C_ID)));

		// MK XIII LEVIATHAN (mark_13): G Hydro Claw / Tidal Wall, X Riptide Surge / Undertow, C tap Deep Sonar / hold Reactor Overload
		en(tap(EraThreeLeviathan.OVERLOAD_ID, EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraThreeCommon.OVERLOAD_ENERGY);
		kit6("mark_13", armouryR("mark_13"),
				key(en(tap(EraThreeLeviathan.CLAW_ID, EraThreeLeviathan.CLAW_COOLDOWN_TICKS, EraThreeLeviathan.CLAW_DAMAGE, Items.NAUTILUS_SHELL), EraThreeLeviathan.CLAW_ENERGY),
						en(tap(EraThreeLeviathan.WALL_ID, EraThreeLeviathan.WALL_COOLDOWN_TICKS, EraThreeLeviathan.WALL_DAMAGE, Items.WATER_BUCKET), EraThreeLeviathan.WALL_ENERGY)),
				key(en(tap(EraThreeLeviathan.SURGE_ID, EraThreeLeviathan.SURGE_COOLDOWN_TICKS, EraThreeLeviathan.SURGE_DAMAGE, Items.TRIDENT), EraThreeLeviathan.SURGE_ENERGY),
						en(tap(EraThreeLeviathan.UNDERTOW_ID, EraThreeLeviathan.UNDERTOW_COOLDOWN_TICKS, EraThreeLeviathan.UNDERTOW_DAMAGE, Items.FISHING_ROD), EraThreeLeviathan.UNDERTOW_ENERGY)),
				armouryZ("mark_13"), armouryV("mark_13"),
				reg(new Move(EraThreeLeviathan.C_ID, Input.HOLD, 0, 0f, Items.HEART_OF_THE_SEA, EraThreeLeviathan.C_ID)));
`],
['src/main/java/com/projecthero/mod/flight/FlightSpeeds.java','0xB59CFF), // Wraith\n','0xB59CFF), // Wraith\n	IRON_MAN_MK13(17, 36, 52, 0x3FE6D2), // Leviathan (under water: EraThreeLeviathan)\n'],
['src/main/java/com/projecthero/mod/flight/FlightSpeeds.java','			case "mark_12" -> IRON_MAN_MK12;\n','			case "mark_12" -> IRON_MAN_MK12;\n			case "mark_13" -> IRON_MAN_MK13;\n'],
['src/main/java/com/projecthero/mod/flight/FlightSpeeds.java','		if ("mark_4".equals(suit.id()) && p.isInWater()) {\n			return null; // the Hydro flight has its own speeds','		if (("mark_4".equals(suit.id()) || "mark_13".equals(suit.id())) && p.isInWater()) {\n			return null; // the Hydro (and Leviathan) flight has its own speeds'],
[C+'flight/DirectionalFlight.java','			// the short bursts (the old supersonic boost','			// v0.18.11 Mk XIII Leviathan: 24 b/s under water, 40 sprinting\n			if (com.projecthero.mod.ironman.ability.era1.EraThreeLeviathan.SUIT.equals(suit.id()) && player.isInWater()) {\n				return com.projecthero.mod.ironman.ability.era1.EraThreeLeviathan.waterFlightTune(suit, sprint && suit.sprintFlight());\n			}\n			// the short bursts (the old supersonic boost'],
[C+'mixin/BeastBoyWaterVisionMixin.java','EraOneMk4Moves.clearWaterVision((LocalPlayer) (Object) this)) {','EraOneMk4Moves.clearWaterVision((LocalPlayer) (Object) this)\n				|| com.projecthero.mod.ironman.ability.era1.EraThreeLeviathan.clearWaterVision((LocalPlayer) (Object) this)) {'],
[C+'mixin/FogRendererMixin.java','				&& com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.clearWaterVision(hydro)) {','				&& (com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.clearWaterVision(hydro)\n						|| com.projecthero.mod.ironman.ability.era1.EraThreeLeviathan.clearWaterVision(hydro))) {'],
[B+'fabricator/FabricatorRecipes.java','// Mk XII WRAITH\n','// Mk XII WRAITH\n			eraThreeSet("mark_13", 9, IronManItems.PRESSURE_HULL); // Mk XIII LEVIATHAN\n'],
[B+'fabricator/FabricatorRecipes.java','"mark_12"); // v0.18.11: + Era III','"mark_12", "mark_13"); // v0.18.11: + Era III'],
['src/main/java/com/projecthero/mod/hero/guide/HeroPackGuide.java','"mark_11", "mark_12"}) {','"mark_11", "mark_12", "mark_13"}) {'],
['src/main/java/com/projecthero/mod/hero/guide/HeroPackGuide.java','"mark_12", "platform"','"mark_12", "mark_13", "platform"'],
[B+'entity/IronManEntityTypes.java','	/** v0.17.7: an ejected Hulkbuster part,',`	/** v0.18.11: the Mk XIII Leviathan's Tidal Wall (drawn only, never saved). */
	public static final EntityType<TidalWallEntity> TIDAL_WALL = register("iron_man_tidal_wall",
			EntityType.Builder.<TidalWallEntity>of(TidalWallEntity::new, MobCategory.MISC)
					.sized(0.5f, 0.5f)
					.fireImmune()
					.clientTrackingRange(8)
					.updateInterval(1)
					.noSave()
					.build("iron_man_tidal_wall"));

	/** v0.17.7: an ejected Hulkbuster part,`],
[C+'ironman/IronManSentryClient.java',"// v0.18.11: the Mk XI Sentinel's dome\n","// v0.18.11: the Mk XI Sentinel's dome\n		EntityRendererRegistry.register(IronManEntityTypes.TIDAL_WALL, TidalWallRenderer::new); // v0.18.11: the Mk XIII Leviathan's wave\n"],
// torpedoes that home
[B+'entity/HydroTorpedoEntity.java','	private LivingEntity struck;\n','	private LivingEntity struck;\n	/** v0.18.11 (Mk XIII): what it turns after; null = a straight run. */\n	private LivingEntity chase;\n'],
[B+'entity/HydroTorpedoEntity.java','	private void face(Vec3 dir) {','	/** v0.18.11 (Mk XIII): turns after {@code t}; it then holds its speed in the air too. */\n	public HydroTorpedoEntity homing(LivingEntity t) {\n		chase = t;\n		return this;\n	}\n\n	private void face(Vec3 dir) {'],
[B+'entity/HydroTorpedoEntity.java','		if (v.lengthSqr() > 1.0e-6) {\n			if (wet) {',`		if (chase != null && chase.isAlive() && v.lengthSqr() > 1.0e-6) {
			Vec3 to = chase.position().add(0, chase.getBbHeight() * 0.5, 0).subtract(position());
			Vec3 dir = to.lengthSqr() < 1.0e-4 ? v.normalize() : v.normalize().lerp(to.normalize(), 0.22).normalize();
			setDeltaMovement(dir.scale(wet ? EraOneMk4Moves.MISSILE_WATER_SPEED : EraOneMk4Moves.MISSILE_AIR_SPEED));
			face(dir);
			hurtMarked = true;
		} else if (v.lengthSqr() > 1.0e-6) {
			if (wet) {`],
// Sentry Mode: the post, and the water patrol
[S,'	private int jobCooldown;\n','	private int jobCooldown;\n	/** v0.18.11: where a suit in Stay was left -- what the Leviathan swims round and the Starbound hovers over. */\n	private Vec3 post;\n'],
[S,'	private void tickCenturion(ServerLevel level, ServerPlayer owner, int mode) {\n',`	private void tickCenturion(ServerLevel level, ServerPlayer owner, int mode) {
		if (mode != REGULAR) {
			post = null;
		} else if (post == null || post.distanceToSqr(position()) > 64 * 64) {
			post = position();
		}
		if (${L}.SUIT.equals(suitId()) && tickCount % 5 == 0) {
			${L}.sentryDrag(this, owner, tickCount % 20 == 0); // v0.18.11: enemies in the water round it are pulled under
		}
`],
[S,'			walk(Vec3.ZERO); // Stay: it holds its spot\n',`			if (!(${L}.SUIT.equals(suitId()) && patrolWater(level, owner))) {
				walk(Vec3.ZERO); // Stay: it holds its spot
			}
`],
[S,'	/** v0.18.11 Mk XII Wraith: whoever hit the owner lately',`	/**
	 * v0.18.11 Mk XIII Leviathan: swims a circle round its post while there is water there (smaller where the water is), and waits for its
	 * owner when they come close. False = no water, it stands on land.
	 */
	private boolean patrolWater(ServerLevel level, ServerPlayer owner) {
		if (distanceTo(owner) < 5.0 && isInWater()) {
			swim(position(), owner.position());
			return true;
		}
		double ang = level.getGameTime() * 0.028;
		for (double r = ${L}.PATROL_RADIUS; r >= 3.0; r -= 3.0) {
			Vec3 at = waterAt(level, post.x + Math.cos(ang) * r, post.z + Math.sin(ang) * r);
			if (at != null) {
				swim(at, null);
				return true;
			}
		}
		if (isInWater()) {
			Vec3 at = waterAt(level, post.x, post.z);
			swim(at == null ? post : at, null);
			return true;
		}
		return false;
	}

	/** A spot to swim at in this column, up to three blocks under the surface; null = no water near the post's height. */
	private Vec3 waterAt(ServerLevel level, double x, double z) {
		BlockPos.MutableBlockPos p = BlockPos.containing(x, post.y + 3, z).mutable();
		for (int i = 0; i < 16; i++, p.move(0, -1, 0)) {
			if (level.isLoaded(p) && level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) {
				double y = p.getY();
				for (int d = 0; d < 3 && level.getFluidState(p.move(0, -1, 0)).is(net.minecraft.tags.FluidTags.WATER); d++) {
					y = p.getY();
				}
				return new Vec3(x, y, z);
			}
		}
		return null;
	}

	private void swim(Vec3 to, Vec3 face) {
		flying = true;
		setNoGravity(true);
		Vec3 d = to.subtract(position());
		Vec3 want = d.lengthSqr() < 0.04 ? Vec3.ZERO : d.normalize().scale(Math.min(0.45, d.length()));
		if (horizontalCollision) {
			want = new Vec3(want.x, Math.max(want.y, 0.3), want.z);
		}
		Vec3 vel = getDeltaMovement().lerp(want, 0.25);
		setDeltaMovement(vel);
		move(MoverType.SELF, vel);
		if (target == null) {
			if (face != null) {
				faceTowards(face);
			} else if (vel.horizontalDistanceSqr() > 0.0025) {
				faceTowards(position().add(vel.x, 0, vel.z));
			}
		}
		if (tickCount % 3 == 0 && isInWater()) {
			((ServerLevel) level()).sendParticles(net.minecraft.core.particles.ParticleTypes.BUBBLE, getX(), getY() + 0.6, getZ(), 3, 0.2, 0.3, 0.2, 0.02);
		}
	}

	/** v0.18.11 Mk XII Wraith: whoever hit the owner lately`],
[S,'			boltCooldown = d.rocketTicks();\n			fireCooldown = MIN_SHOT_COOLDOWN;\n			IronManSounds.play(this, IronManSounds.MISSILE_LAUNCH, 0.9f, 1.3f);\n		} else {',`			boltCooldown = d.rocketTicks();
			fireCooldown = MIN_SHOT_COOLDOWN;
			IronManSounds.play(this, IronManSounds.MISSILE_LAUNCH, 0.9f, 1.3f);
		} else if (${L}.SUIT.equals(suitId()) && (isInWater() || t.isInWater())) {
			${L}.sentryTorpedo(owner, shoulders, t); // v0.18.11 Mk XIII: torpedoes wherever there is water
			fireCooldown = ${L}.SENTRY_TORPEDO_TICKS;
			IronManSounds.play(this, IronManSounds.MISSILE_LAUNCH, 0.8f, 0.8f);
		} else {`],
[S,'		tag.putBoolean("Crated", crated);\n','		tag.putBoolean("Crated", crated);\n		if (post != null) { // v0.18.11\n			tag.putDouble("PostX", post.x);\n			tag.putDouble("PostY", post.y);\n			tag.putDouble("PostZ", post.z);\n		}\n'],
[S,'		crated = tag.getBoolean("Crated");\n','		crated = tag.getBoolean("Crated");\n		post = tag.contains("PostY") ? new Vec3(tag.getDouble("PostX"), tag.getDouble("PostY"), tag.getDouble("PostZ")) : null; // v0.18.11\n'],
];
