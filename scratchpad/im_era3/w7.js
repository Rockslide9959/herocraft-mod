// Mk XV Legion Command: every wire
const B='src/main/java/com/projecthero/mod/ironman/',E=B+'ability/era1/',C='src/client/java/com/projecthero/mod/client/',P='com.projecthero.mod.ironman.ability.era1.';
const S=B+'entity/IronManSentryEntity.java',L=P+'EraThreeLegion',HG='src/main/java/com/projecthero/mod/hero/guide/HeroPackGuide.java',FS='src/main/java/com/projecthero/mod/flight/FlightSpeeds.java',FR=B+'fabricator/FabricatorRecipes.java',AC=B+'ability/EraOneMk34Access.java',MG=C+'ironman/ShoulderMinigunLayer.java';
module.exports=[
[B+'suit/EraThree.java','	public static final String STARBOUND = "mark_14";\n','	public static final String STARBOUND = "mark_14";\n	public static final String LEGION = "mark_15";\n'],
[B+'suit/EraThree.java','				new SentryDef(48.0, 22f, 40, 0f, 0)));\n','				new SentryDef(48.0, 22f, 40, 0f, 0)));\n		put(new Def(LEGION, 15, 5, MK6_LOOK, new int[] { 5, 9, 8, 5 }, 5.0f, 2, 1800f, 2400f, 3.5f, 9f,\n				new SentryDef(24.0, 20f, 30, 0f, 0)));\n'],
[E+'EraThreeCommon.java','		EraThreeStarbound.serverTick(server);\n','		EraThreeStarbound.serverTick(server);\n		EraThreeLegion.serverTick(server);\n'],
[E+'EraThreeCommon.java','	public static boolean sentryActing;\n','	public static boolean sentryActing;\n	/** What a sentry suit\'s shot is worth right now: more while the Legion Command leads it ({@code EraThreeLegion.LINK_DAMAGE}). */\n	public static float linkFactor = 1f;\n'],
[E+'EraThreeCommon.java','		sentryActing = false;\n','		sentryActing = false;\n		linkFactor = 1f;\n'],
[E+'IronManEraOne.java','			EraThreeStarbound.init(); // v0.18.11: the Mk XIV Starbound\n','			EraThreeStarbound.init(); // v0.18.11: the Mk XIV Starbound\n			EraThreeLegion.init(); // v0.18.11: the Mk XV Legion Command\n'],
[E+'ArmourySpec.java','				110f, 9f, 10f, 0f));\n	}',`				110f, 9f, 10f, 0f));
		// MARK 15 LEGION COMMAND: the biggest shield and arsenal of Era III
		put(new Spec("mark_15", "im15",
				20f, 10, 12f,
				13f, s(8), 30f,
				22f, s(3), 24f,
				23f, s(6), 18f,
				UnibeamKind.VENTED, 20f, 0, VENT_RELEASE_COOLDOWN_TICKS, 18f, 12f,
				List.of(W_SHIELD, W_LASERS, W_ROCKETS, W_MINIGUNS, W_PRESSOR, W_TRACTOR, W_POWER_TAP, W_SEARCHLIGHT),
				150f, 10f, 12f, 17f));
	}`],
[B+'ability/IronManComicKit.java','import com.projecthero.mod.ironman.ability.era1.EraThreeLeviathan;\n','import com.projecthero.mod.ironman.ability.era1.EraThreeLegion;\nimport com.projecthero.mod.ironman.ability.era1.EraThreeLeviathan;\n'],
[B+'ability/IronManComicKit.java','				reg(new Move(EraThreeStarbound.C_ID, Input.HOLD, 0, 0f, Items.NETHER_STAR, EraThreeStarbound.C_ID)));\n',`				reg(new Move(EraThreeStarbound.C_ID, Input.HOLD, 0, 0f, Items.NETHER_STAR, EraThreeStarbound.C_ID)));

		// MK XV LEGION COMMAND (mark_15): G Commander's Blow / House Party, X Vanguard Dash / Trade Places, C tap Order / hold Reactor Overload
		en(tap(EraThreeLegion.OVERLOAD_ID, EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraThreeCommon.OVERLOAD_ENERGY);
		kit6("mark_15", armouryR("mark_15"),
				key(en(tap(EraThreeLegion.BLOW_ID, EraThreeLegion.BLOW_COOLDOWN_TICKS, EraThreeLegion.BLOW_DAMAGE, Items.MACE), EraThreeLegion.BLOW_ENERGY),
						en(tap(EraThreeLegion.PARTY_ID, EraThreeLegion.PARTY_COOLDOWN_TICKS, EraThreeLegion.PARTY_DAMAGE, Items.FIREWORK_STAR), EraThreeLegion.PARTY_ENERGY)),
				key(en(tap(EraThreeLegion.DASH_ID, EraThreeLegion.DASH_COOLDOWN_TICKS, EraThreeLegion.DASH_DAMAGE, Items.FEATHER), EraThreeLegion.DASH_ENERGY),
						en(tap(EraThreeLegion.TRADE_ID, EraThreeLegion.TRADE_COOLDOWN_TICKS, 0f, Items.ENDER_PEARL), EraThreeLegion.TRADE_ENERGY)),
				armouryZ("mark_15"), armouryV("mark_15"),
				reg(new Move(EraThreeLegion.C_ID, Input.HOLD, 0, 0f, Items.GOLDEN_HELMET, EraThreeLegion.C_ID)));
`],
[FS,'// Starbound: the fastest of Era III\n','// Starbound: the fastest of Era III\n	IRON_MAN_MK15(20, 52, 75, 0xFFD24A), // Legion Command\n'],
[FS,'			case "mark_14" -> IRON_MAN_MK14;\n','			case "mark_14" -> IRON_MAN_MK14;\n			case "mark_15" -> IRON_MAN_MK15;\n'],
[FR,'// Mk XIV STARBOUND\n','// Mk XIV STARBOUND\n			eraThreeSet("mark_15", 12, IronManItems.AI_CORE); // Mk XV LEGION COMMAND: an AI Core in every piece, a Nether Star in the chest\n'],
[FR,`			ALL.set(i, new FabricationRecipe(r.id(), List.copyOf(inputs),`,`			if (signature == IronManItems.AI_CORE) { // one a piece, and never the same item on two lines
				inputs.removeIf(in -> in.item() == IronManItems.AI_CORE);
				inputs.add(in(IronManItems.AI_CORE, 1));
				if (r.id().endsWith("_chestplate")) {
					inputs.add(in(Items.NETHER_STAR, 1));
				}
			}
			ALL.set(i, new FabricationRecipe(r.id(), List.copyOf(inputs),`],
[FR,'"mark_13", "mark_14"); // v0.18.11: + Era III','"mark_13", "mark_14", "mark_15"); // v0.18.11: + Era III'],
[HG,'"mark_12", "mark_13", "mark_14"}) {','"mark_12", "mark_13", "mark_14", "mark_15"}) {'],
[HG,'"mark_13", "mark_14", "platform"','"mark_13", "mark_14", "mark_15", "platform"'],
// the Command Link: 25% more from every gun
[AC,'		return IronManComicFx.hit(p, e, damage);','		return IronManComicFx.hit(p, e, damage * com.projecthero.mod.ironman.ability.era1.EraThreeCommon.linkFactor);'],
[AC,'		return IronManComicFx.burn(p, e, damage, fireTicks);','		return IronManComicFx.burn(p, e, damage * com.projecthero.mod.ironman.ability.era1.EraThreeCommon.linkFactor, fireTicks);'],
[AC,'		return IronManComicFx.missile(p, from, dir, speed, direct, splash, radius);','		float link = com.projecthero.mod.ironman.ability.era1.EraThreeCommon.linkFactor;\n		return IronManComicFx.missile(p, from, dir, speed, direct * link, splash * link, radius);'],
[S,'launchBolt(owner, origin, look, 1f, t); // homes on its target',`launchBolt(owner, origin, look, ${P}EraThreeCommon.linkFactor, t); // homes on its target`],
[S,'		float damage = 6.0f + (suit == null ? 0f : suit.strengthBonus());\n		if (AbilityHelpers.hurt(owner, t, damage)) {',`		float damage = (6.0f + (suit == null ? 0f : suit.strengthBonus())) * ${P}EraThreeCommon.linkFactor;\n		if (AbilityHelpers.hurt(owner, t, damage)) {`],
[S,'	private Vec3 post;\n',`	private Vec3 post;
	/** v0.18.11: what the Mk XV Legion Command told this suit to do; null = its own mode. Never saved. */
	private ${L}.Command command;
	/** Near enough to its commander for the Command Link. */
	private boolean linked;
	/** Its order is over: on the way back to its post. */
	private boolean returning;
	private int returnTicks;
`],
[S,'		calledIn = true;\n		calledMode = mode();\n		target = null;\n','		calledIn = true;\n		calledMode = mode();\n		command = null;\n		returning = false;\n		target = null;\n'],
[S,'		setMode(mode() + 1);\n		endAuto();','		command = null; // v0.18.11: a mode picked by hand ends the Legion Command\'s order\n		returning = false;\n		setMode(mode() + 1);\n		endAuto();'],
[S,'		if (asleep || mode() == REGULAR && quietTicks >=','		if (asleep || mode() == REGULAR && command == null && quietTicks >='],
[S,'		} else if (owner != null && mode() != REGULAR) {\n			setEnergy(reactor - cap *',`		} else if (owner != null && command != null) { // v0.18.11: led by the Legion Command, at half the cost in its link
			setEnergy(reactor - cap * com.projecthero.mod.ironman.suit.EraThree.FOLLOW_DRAIN * (linked ? ${L}.LINK_ENERGY : 1f));
			if (asleep) {
				ranDry(owner);
			}
		} else if (owner != null && mode() != REGULAR) {
			setEnergy(reactor - cap *`],
[S,'		if (!powered()) {\n			target = null;\n			clearLight();','		if (command != null && (!powered() || owner == null)) {\n			setCommand(null); // v0.18.11\n		}\n		if (!powered()) {\n			target = null;\n			clearLight();'],
[S,'		if (owner != null && mode != REGULAR && !eraThree()) {','		if (owner != null && (mode != REGULAR || command != null) && !eraThree()) {'],
[S,'			float drain = IronManEnergy.capacity(suitId()) * drainPerSecond(mode) / 20f;\n			setEnergy(energy - drain);',`			float drain = IronManEnergy.capacity(suitId()) * drainPerSecond(command != null ? FOLLOW : mode) / 20f
					* (command != null && linked ? ${L}.LINK_ENERGY : 1f);
			setEnergy(energy - drain);`],
[S,'			post = null;\n		} else if (post == null || post.distanceToSqr(position()) > 64 * 64) {','			post = null;\n			returning = false;\n		} else if (post == null || command == null && !returning && post.distanceToSqr(position()) > 64 * 64) {'],
[S,`		boolean retarget = target == null || !target.isAlive() || tickCount % RETARGET_TICKS == 0;
		if (wraith &&`,`		boolean retarget = target == null || !target.isAlive() || tickCount % RETARGET_TICKS == 0;
		if (command != null) {
			runCommand(level, owner, retarget); // v0.18.11: the Legion Command's order comes before its own mode
			return;
		}
		if (returning) {
			target = null;
			if (goTo(post, null)) {
				returning = false;
			} else if (++returnTicks > 300) { // walled off: it is simply back
				moveTo(post.x, post.y, post.z, getYRot(), 0f);
				returning = false;
				flying = false;
			}
			return;
		}
		if (wraith &&`],
[S,`		if (target != null) {
			com.projecthero.mod.ironman.ability.era1.EraThreeCommon.sentryActing = true;
			try {
				engageCenturion(level, owner, target);
			} finally {
				com.projecthero.mod.ironman.ability.era1.EraThreeCommon.sentryActing = false;
			}
		}
	}
`,`		if (${L}.SUIT.equals(suitId())) { // v0.18.11: the field commander sends the parked suits near it at the same target
			float cost = ${L}.sentryCommand(this, owner, target);
			if (cost > 0f) {
				setEnergy(reactor - cost);
				if (asleep) {
					ranDry(owner);
					return;
				}
			}
		}
		if (target != null) {
			fireAt(level, owner, 1f);
		}
	}

	private void fireAt(ServerLevel level, ServerPlayer owner, float link) {
		${P}EraThreeCommon.sentryActing = true;
		${P}EraThreeCommon.linkFactor = link;
		try {
			engageCenturion(level, owner, target);
		} finally {
			${P}EraThreeCommon.sentryActing = false;
			${P}EraThreeCommon.linkFactor = 1f;
		}
	}

	// ------------------------------------------------------------------ v0.18.11: led by the Mk XV Legion Command (EraThreeLegion)

	public ${L}.Command command() {
		return command;
	}

	/** A new order, or null: back to its own mode (and, in Stay, to its post). */
	public void setCommand(${L}.Command c) {
		if (c == null && command != null && mode() == REGULAR && post != null) {
			returning = true;
			returnTicks = 0;
		} else if (c != null) {
			returning = false;
		}
		command = c;
		linked = false;
		target = null;
		stuckTicks = 0;
	}

	/** On its way back to its post after an order. */
	public boolean returning() {
		return returning;
	}

	/** House Party: turn to the spot. */
	public void aimAt(Vec3 at) {
		faceTowards(at);
	}

	/** House Party: this suit's part of it (the commander's fire does the damage). */
	public void partyShot(ServerPlayer owner, Vec3 at) {
		faceTowards(at);
		shotsFired++;
		getEntityData().set(SHOTS, getEntityData().get(SHOTS) + 1);
		firePose = FIRE_POSE_TICKS;
		getEntityData().set(FIRING, true);
		IronManSounds.play(this, IronManSounds.REPULSOR_BLAST, 1.0f, 0.8f);
		if (eraThree()) {
			spend(owner, com.projecthero.mod.ironman.suit.EraThree.SHOT_COST);
		}
	}

	/** Trade Places: it stands here now. */
	public void tradeTo(Vec3 at) {
		moveTo(at.x, at.y, at.z, getYRot(), 0f);
		setDeltaMovement(Vec3.ZERO);
		returning = false;
		if (mode() == REGULAR) {
			post = at;
		}
		if (command != null && command.kind() == ${L}.Kind.HOLD) {
			command = new ${L}.Command(command.kind(), command.by(), null, at, command.slot(), 0L, null);
		}
	}

	private void runCommand(ServerLevel level, ServerPlayer owner, boolean retarget) {
		Entity chief = ${L}.commander(this, owner);
		boolean regroup = command.kind() == ${L}.Kind.REGROUP;
		if (chief == null || !regroup && distanceTo(chief) > ${L}.LOST_RANGE) {
			setCommand(null);
			return;
		}
		linked = distanceTo(chief) <= ${L}.LINK_RANGE;
		switch (command.kind()) {
			case ATTACK -> {
				LivingEntity t = level.getEntity(command.target()) instanceof LivingEntity e && e.isAlive() && HeroTargets.canHarm(owner, e) ? e : null;
				if (t == null || command.until() > 0L && level.getGameTime() > command.until()) {
					// a brief attack hands back what it was doing; an ordered one regroups
					setCommand(command.until() > 0L ? command.before()
							: new ${L}.Command(${L}.Kind.REGROUP, command.by(), null, null, command.slot(), 0L, null));
					return;
				}
				target = t;
				if (distanceTo(t) > 10.0 || !canSee(level, t)) {
					Vec3 off = Vec3.directionFromRotation(0f, command.slot() * 120f).scale(3.0);
					flyTowards(t.position().add(off.x, 2.5, off.z), 1.1);
				} else if (flying) {
					Vec3 ground = com.projecthero.mod.ironman.ability.EraOneMk34Access.groundAt(owner, position().add(0, 0.5, 0));
					if (getY() - ground.y < 6.0 && t.getY() - ground.y < 6.0) {
						settle(ground, t.position());
					} else {
						swim(position(), null); // it fights a flier in the air
					}
				} else {
					walk(Vec3.ZERO);
				}
			}
			case HOLD -> {
				if (retarget || distanceTo(target) > stayRange()) {
					target = pickStayTarget(level, owner);
				}
				goTo(command.at(), null);
			}
			case REGROUP -> {
				if (retarget) {
					target = pickGuardTarget(level, owner);
				}
				if (distanceTo(owner) > TELEPORT_RANGE) {
					teleportNear(level, owner);
					return;
				}
				Vec3 spot = ${L}.formation(owner, command.slot());
				if (!owner.onGround() && !owner.isInWater()) {
					flyTowards(spot, Math.min(2.4, 0.35 + spot.distanceTo(position()) * 0.12));
				} else {
					goTo(com.projecthero.mod.ironman.ability.EraOneMk34Access.groundAt(owner, spot.add(0, 0.8, 0)), target == null ? owner.getEyePosition().add(owner.getLookAngle().scale(20)) : null);
				}
			}
		}
		if (target != null) {
			fireAt(level, owner, linked ? ${L}.LINK_DAMAGE : 1f);
		}
	}

	/** Walk (a short way on the level) or fly to stand at {@code spot}; true once it is there. */
	private boolean goTo(Vec3 spot, Vec3 face) {
		Vec3 d = spot.subtract(position());
		double h = d.horizontalDistance();
		if (!flying) {
			if (h < 1.0 && Math.abs(d.y) < 1.6) {
				walk(Vec3.ZERO);
				stuckTicks = 0;
				if (target == null && face != null) {
					faceTowards(face);
				}
				return true;
			}
			if (h < 8.0 && Math.abs(d.y) < 1.6 && stuckTicks <= STUCK_TICKS) {
				Vec3 was = position();
				walk(d.multiply(1, 0, 1).normalize().scale(WALK_SPEED * 1.3));
				stuckTicks = position().distanceToSqr(was) < 0.0016 ? stuckTicks + 1 : 0;
				if (target == null) {
					faceTowards(spot);
				}
				return false;
			}
		}
		if (h < 1.0) {
			if (settle(spot, face)) {
				stuckTicks = 0;
				return true;
			}
			return false;
		}
		flyTowards(spot.add(0, Math.min(3.0, 0.6 + h * 0.12), 0), Math.min(1.3, 0.4 + d.length() * 0.07));
		return false;
	}
`],
[S,'		setEnergy(reactor - IronManEnergy.capacity(suitId()) * share);\n',`		setEnergy(reactor - IronManEnergy.capacity(suitId()) * share * (command != null && linked ? ${L}.LINK_ENERGY : 1f));\n`],
[S,'		if (post != null) { // v0.18.11\n','		tag.putBoolean("Returning", returning || command != null && mode() == REGULAR); // v0.18.11: an order never outlives the session\n		if (post != null) { // v0.18.11\n'],
[S,'tag.getDouble("PostZ")) : null; // v0.18.11\n','tag.getDouble("PostZ")) : null; // v0.18.11\n		returning = post != null && tag.getBoolean("Returning");\n'],
// the shoulder miniguns show on this suit too
[MG,'		if (player.isInvisible() || !"mark_6".equals(IronManArmor.wornSuitId(player))) {','		String suit = IronManArmor.wornSuitId(player);\n		if (player.isInvisible() || !"mark_6".equals(suit) && !"mark_15".equals(suit)) { // v0.18.11: + the Mk XV'],
[MG,'IronManArmoury.selectedWeapon(state, "mark_6")','IronManArmoury.selectedWeapon(state, suit)'],
[MG,'IronManArmoury.minigunSynced(state, "mark_6")','IronManArmoury.minigunSynced(state, suit)'],
];
