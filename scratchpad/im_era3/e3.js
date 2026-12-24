const B='src/main/java/com/projecthero/mod/', I=B+'ironman/', E=I+'ability/era1/', S=I+'entity/IronManSentryEntity.java';
const T='com.projecthero.mod.ironman.suit.EraThree', D='	/** v0.16.7 (user) Era II: standing in a Hulkbuster drop crate';
module.exports=[
[S,D,`	/** v0.18.11 Era III: called with C -- it lands with its back to its owner, opens and they walk in; its mode is kept for later. */
	private boolean calledIn;
	private int calledMode;
	/** v0.18.11 Era III: it ran dry -- dark until its reactor is back to {@code EraThree.WAKE_AT}. */
	private boolean asleep;
	private int quietTicks;
	/** v0.18.11 Era III: ticks until its own job (the Sentinel's dome) is ready again. */
	private int jobCooldown;
`+D],
[S,`		energy = IronManEnergy.FULL; // v0.16.1: no suit energy -- always full (old saves' values ignored)
`,`		if (eraThree()) { // v0.18.11 Era III: a parked suit runs on its real reactor, and goes dark when it is empty
			float cap = IronManEnergy.capacity(suitId());
			reactor = Math.max(0f, Math.min(cap, v));
			asleep = reactor <= 0f || asleep && reactor < cap * ${T}.WAKE_AT;
			energy = asleep ? 0f : reactor;
			getEntityData().set(ENERGY, energy);
			return;
		}
		energy = IronManEnergy.FULL; // v0.16.1: no suit energy -- always full (old saves' values ignored)
`],
[S,`	/** Energy and integrity both above zero: it can move, light up and fight. */`,`	/** v0.18.11: an Era III (Sentry Age) suit -- real charge, its own guns and job, the C call. */
	public boolean eraThree() {
		return ${T}.is(suitId());
	}

	/** v0.18.11 Era III: out of charge and dark (it wakes by itself). */
	public boolean asleep() {
		return asleep;
	}

	/** v0.18.11 Era III: flying in on a C call, about to open for its owner. */
	public boolean calledIn() {
		return calledIn;
	}

	/** v0.18.11 Era III: fly over to {@code owner} and open for them (the C call within reach). */
	public void callTo(ServerPlayer owner, float cost) {
		setEnergy(reactor - IronManEnergy.capacity(suitId()) * cost);
		calledIn = true;
		calledMode = mode();
		target = null;
		clearLight();
		setOpen(false);
		flying = true;
		setNoGravity(true);
		arriveBest = null;
		arriveStuck = 0;
		setPhase(PHASE_ARRIVE);
		IronManSounds.play(this, IronManSounds.THRUSTER, 1.0f, 1.0f);
	}

	/** v0.18.11 Era III: the far C call's last leg -- the same four stacks leave {@code from} and drop in round {@code owner} at once. */
	public static IronManSentryEntity dropIn(ServerPlayer owner, IronManSentryEntity from, float cost) {
		String suitId = from.suitId();
		int mode = from.mode();
		float charge = from.reactorCharge() - IronManEnergy.capacity(suitId) * cost;
		float integrity = from.integrity();
		((ServerLevel) from.level()).sendParticles(ParticleTypes.CLOUD, from.getX(), from.getY() + 0.3, from.getZ(), 20, 0.4, 0.2, 0.4, 0.08);
		IronManSounds.play(from, IronManSounds.FLIGHT_BURST, 1.0f, 1.0f);
		List<ItemStack> pieces = new java.util.ArrayList<>(List.of(from.takeAll()));
		from.discard();
		IronManSentryEntity s = flyIn(owner, suitId, pieces, null, charge, integrity);
		s.calledIn = true;
		s.calledMode = mode;
		return s;
	}

	/** v0.18.11 Era III, once a second: Follow / Defense run the reactor down, a quiet suit in Stay (or a dark one) fills back up. */
	private void tickReactor(ServerPlayer owner) {
		quietTicks = target == null ? quietTicks + 1 : 0;
		if (jobCooldown > 0) {
			jobCooldown--;
		}
		if (tickCount % 20 != 0 || integrity() <= 0f) {
			return;
		}
		float cap = IronManEnergy.capacity(suitId());
		if (asleep || mode() == REGULAR && quietTicks >= ${T}.QUIET_TICKS) {
			boolean was = asleep;
			if (reactor < cap) {
				setEnergy(reactor + cap * ${T}.QUIET_REGEN);
			}
			if (was && !asleep) {
				IronManSounds.play(this, IronManSounds.POWER_UP, 0.8f, 1.0f);
			}
		} else if (owner != null && mode() != REGULAR) {
			setEnergy(reactor - cap * (mode() == FOLLOW ? ${T}.FOLLOW_DRAIN : ${T}.DEFENSE_DRAIN));
			if (asleep) {
				ranDry(owner);
			}
		}
	}

	private void ranDry(ServerPlayer owner) {
		setMode(REGULAR);
		target = null;
		clearLight();
		flying = false;
		setNoGravity(false);
		IronManSounds.play(this, IronManSounds.POWER_FAIL, 0.9f, 1.0f);
		owner.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.drained").withStyle(ChatFormatting.RED), true);
	}

	/** Energy and integrity both above zero: it can move, light up and fight. */`],
[S,`		if (!powered()) {
			target = null;
			clearLight();
			flying = false;
			walk(Vec3.ZERO);
			if (energy <= 0f && mode`,`		if (eraThree()) {
			tickReactor(owner); // v0.18.11
		}
		if (!powered()) {
			target = null;
			clearLight();
			flying = false;
			walk(Vec3.ZERO);
			if (energy <= 0f && mode`],
[S,`		if (owner != null && mode != REGULAR) {
			// v0.15.15: Follow`,`		if (owner != null && mode != REGULAR && !eraThree()) {
			// v0.15.15: Follow`],
[S,`			Vec3 off = null;`.slice(0,0)+`		Vec3 spot = landingSpot(level, owner);
		double hd`,`		if (calledIn && !canWrap(owner)) {
			calledIn = false; // v0.18.11: they put another suit on -- it lands and stands as a sentry
		}
		Vec3 spot = landingSpot(level, owner);
		double hd`],
[S,`		if (settle(spot, owner.position())) {
			land(owner);`,`		// v0.18.11 Era III: a called suit turns its back to its owner, ready to open
		if (settle(spot, calledIn ? spot.add(Vec3.directionFromRotation(0f, owner.getYRot()).scale(4.0)) : owner.position())) {
			land(owner);`],
[S,`		if (owner != null) {
			double dx = owner.getX() - getX();`,`		if (calledIn) { // v0.18.11 Era III: open up and let them walk in
			calledIn = false;
			setMode(calledMode);
			arriveBest = null;
			arriveStuck = 0;
			setPhase(PHASE_IDLE);
			IronManSounds.play(this, IronManSounds.POD_LAND, 0.5f, 1.3f);
			if (owner != null && canWrap(owner)) {
				setYRot(owner.getYRot());
				setYHeadRot(owner.getYRot());
				beginStepIn(owner);
			}
			return;
		}
		if (owner != null) {
			double dx = owner.getX() - getX();`],
[S,`			if (retarget || distanceTo(target) > com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SENTRY_STAY_RANGE) {`,`			if (retarget || distanceTo(target) > stayRange()) {`],
[S,`		if (target != null) {
			engageCenturion(level, owner, target);
		}
	}
`,`		if (com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.SUIT.equals(suitId()) && jobCooldown <= 0 && tickCount % 10 == 0
				&& com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.sentryDome(this, owner)) { // v0.18.11: the Sentinel's job
			jobCooldown = com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.SENTRY_DOME_COOLDOWN_TICKS;
			spend(owner, com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.SENTRY_DOME_COST);
		}
		if (target != null) {
			engageCenturion(level, owner, target);
		}
	}

	/** v0.18.11 Era III: pay a share of the full charge; the last of it sends the suit dark. */
	private void spend(ServerPlayer owner, float share) {
		setEnergy(reactor - IronManEnergy.capacity(suitId()) * share);
		if (asleep) {
			ranDry(owner);
		}
	}

	/** Stay's reach from where the suit stands. */
	private double stayRange() {
		${T}.Def d = ${T}.def(suitId());
		return d == null ? com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SENTRY_STAY_RANGE : d.sentry().stayRange();
	}

	/** v0.18.11 Era III: shoulder rockets at a target past the Mk VI's rocket range, else a Repulsor Blast (numbers: {@code EraThree}). */
	private void engageEraThree(ServerLevel level, ServerPlayer owner, LivingEntity t, Vec3 origin, Vec3 end, Vec3 shoulders, Vec3 right) {
		${T}.SentryDef d = ${T}.def(suitId()).sentry();
		if (boltCooldown <= 0 && distanceTo(t) > com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SENTRY_ROCKET_MIN_RANGE) {
			com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.sentryRockets(owner, shoulders, right, t, d.rocket());
			boltCooldown = d.rocketTicks();
			fireCooldown = MIN_SHOT_COOLDOWN;
			IronManSounds.play(this, IronManSounds.MISSILE_LAUNCH, 0.9f, 1.3f);
		} else {
			IronManBeamPayload beam = new IronManBeamPayload(origin, end, 0);
			for (ServerPlayer viewer : level.players()) {
				if (viewer.distanceToSqr(this) < 128 * 128 && ServerPlayNetworking.canSend(viewer, IronManBeamPayload.TYPE)) {
					ServerPlayNetworking.send(viewer, beam);
				}
			}
			com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.sentryRepulsor(owner, origin, t, d.repulsor());
			fireCooldown = d.repulsorTicks();
			IronManSounds.play(this, IronManSounds.REPULSOR_BLAST, 0.9f, 0.9f);
		}
		shotsFired++;
		getEntityData().set(SHOTS, getEntityData().get(SHOTS) + 1);
		firePose = FIRE_POSE_TICKS;
		getEntityData().set(FIRING, true);
		spend(owner, ${T}.SHOT_COST);
	}
`],
[S,`		double r = com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SENTRY_STAY_RANGE;`,`		double r = stayRange();`],
[S,`		// v0.17.7 (user): the Mk VIII Space fires Repulsor Blasts`,`		if (eraThree()) { // v0.18.11
			engageEraThree(level, owner, t, origin, end, eye.add(look.scale(0.3)).add(0, -0.2, 0), right);
			return;
		}
		// v0.17.7 (user): the Mk VIII Space fires Repulsor Blasts`],
[S,`		reactor = tag.contains("Reactor") ? tag.getFloat("Reactor") : -1f; // v0.16.7 (user)
`,`		reactor = tag.contains("Reactor") ? tag.getFloat("Reactor") : -1f; // v0.16.7 (user)
		if (eraThree()) { // v0.18.11: the real charge, and whether it was dark
			asleep = tag.getBoolean("Asleep");
			setEnergy(reactorCharge());
		}
`],
[S,`		tag.putFloat("Energy", energy);
`,`		tag.putFloat("Energy", energy);
		if (asleep) {
			tag.putBoolean("Asleep", true); // v0.18.11 Era III
		}
`],
[E+'EraTwoMk6Moves.java',`	public static void sentryRepulsor(ServerPlayer owner, Vec3 origin, LivingEntity t) {
		Vec3 end = EraOneMk34Access.centre(t);
		if (EraOneMk34Access.hit(owner, t, REPULSOR_DAMAGE)) {`,`	public static void sentryRepulsor(ServerPlayer owner, Vec3 origin, LivingEntity t) {
		sentryRepulsor(owner, origin, t, REPULSOR_DAMAGE);
	}

	/** v0.18.11: the same shot with another suit's damage (the Era III sentries). */
	public static void sentryRepulsor(ServerPlayer owner, Vec3 origin, LivingEntity t, float damage) {
		Vec3 end = EraOneMk34Access.centre(t);
		if (EraOneMk34Access.hit(owner, t, damage)) {`],
[E+'EraTwoMk6Moves.java',`	public static int sentryRockets(ServerPlayer owner, Vec3 origin, Vec3 right, LivingEntity t) {
`,`	public static int sentryRockets(ServerPlayer owner, Vec3 origin, Vec3 right, LivingEntity t) {
		return sentryRockets(owner, origin, right, t, ROCKET_DAMAGE);
	}

	/** v0.18.11: the same volley with another suit's damage a rocket (the Era III sentries). */
	public static int sentryRockets(ServerPlayer owner, Vec3 origin, Vec3 right, LivingEntity t, float damage) {
`],
[E+'EraTwoMk6Moves.java',`EraOneMk34Access.missile(owner, from, dir, ROCKET_SPEED, ROCKET_DAMAGE, 0f, 0f).withExactBlast()
					.withoutTerrain().ignoringIframes();
			m.setPos(from.x, from.y, from.z);
			m.setDeltaMovement(dir.scale(ROCKET_SPEED));
			m.withTarget(t);
			EraOneMk34Access.spawn(owner, m);
			level.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 4, 0.05, 0.05, 0.05, 0.02);
		}
		return ROCKET_COUNT;`,`EraOneMk34Access.missile(owner, from, dir, ROCKET_SPEED, damage, 0f, 0f).withExactBlast()
					.withoutTerrain().ignoringIframes();
			m.setPos(from.x, from.y, from.z);
			m.setDeltaMovement(dir.scale(ROCKET_SPEED));
			m.withTarget(t);
			EraOneMk34Access.spawn(owner, m);
			level.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 4, 0.05, 0.05, 0.05, 0.02);
		}
		return ROCKET_COUNT;`],
[I+'IronManDamage.java',`		factor *= com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.incomingFactor(player, suit, source);
`,`		factor *= com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.incomingFactor(player, suit, source);
		// v0.18.11 Mk XI Sentinel: Guard Plating (front x0.8, behind x1.2) and Guardian's Challenge (x0.7)
		factor *= com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.incomingFactor(player, suit, source);
`],
[I+'ability/IronManComicMoves.java',`				|| com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.C_ID.equals(m.id());`,`				|| com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.C_ID.equals(m.id())
				// v0.18.11: the Mk XI's C (tap Aegis Dome, hold Reactor Overload) checks and pays its own
				|| com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.C_ID.equals(m.id());`],
[I+'ability/IronManComicKit.java',`		// HULKBUSTER I (mark_8): v0.17.7 (user-approved) its own moveset`,`		// MK XI SENTINEL (mark_11): v0.18.11 Era III, the Sentry Age (EraThreeSentinel). G Bulwark Bash / Guardian's Challenge, X Shield
		// Charge / Guardian Leap, C tap Aegis Dome / hold Reactor Overload (both pay their own), Shift + hold C Sentry Mode
		en(tap(EraThreeSentinel.OVERLOAD_ID, EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraThreeCommon.OVERLOAD_ENERGY);
		kit6("mark_11", armouryR("mark_11"),
				key(en(tap(EraThreeSentinel.BASH_ID, EraThreeSentinel.BASH_COOLDOWN_TICKS, EraThreeSentinel.BASH_DAMAGE, Items.SHIELD), EraThreeSentinel.BASH_ENERGY),
						en(tap(EraThreeSentinel.CHALLENGE_ID, EraThreeSentinel.CHALLENGE_COOLDOWN_TICKS, EraThreeSentinel.CHALLENGE_DAMAGE, Items.BELL), EraThreeSentinel.CHALLENGE_ENERGY)),
				key(en(tap(EraThreeSentinel.CHARGE_ID, EraThreeSentinel.CHARGE_COOLDOWN_TICKS, EraThreeSentinel.CHARGE_DAMAGE, Items.IRON_BLOCK), EraThreeSentinel.CHARGE_ENERGY),
						en(tap(EraThreeSentinel.LEAP_ID, EraThreeSentinel.LEAP_COOLDOWN_TICKS, EraThreeSentinel.LEAP_DAMAGE, Items.GOLDEN_APPLE), EraThreeSentinel.LEAP_ENERGY)),
				armouryZ("mark_11"), armouryV("mark_11"),
				reg(new Move(EraThreeSentinel.C_ID, Input.HOLD, 0, 0f, Items.BEACON, EraThreeSentinel.C_ID)));

		// HULKBUSTER I (mark_8): v0.17.7 (user-approved) its own moveset`],
[I+'ability/IronManComicKit.java',`import com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves;
`,`import com.projecthero.mod.ironman.ability.era1.EraThreeCommon;
import com.projecthero.mod.ironman.ability.era1.EraThreeSentinel;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves;
`],
[I+'ability/IronManAbilityManager.java',`		if (!pressed) {
			return;
		}
		if (slot == AbilitySlot.SLOT_6 && com.projecthero.mod.ironman.suit.IronManSuitCall.repeaterKey(player)) {
			return; // v0.17.7 (user): Micro-Repeaters worn -- C calls your sentry back / opens the picker, Shift+C always the picker
		}
`,`		if (!pressed) {
			if (slot == AbilitySlot.SLOT_6) {
				com.projecthero.mod.ironman.suit.EraThreeCall.key(player, false); // v0.18.11: a tap calls the last suit, a hold opened the list
			}
			return;
		}
		if (slot == AbilitySlot.SLOT_6 && com.projecthero.mod.ironman.suit.IronManSuitCall.repeaterKey(player)) {
			return; // v0.17.7 (user): Micro-Repeaters worn -- C calls your sentry back / opens the picker, Shift+C always the picker
		}
		if (slot == AbilitySlot.SLOT_6 && com.projecthero.mod.ironman.suit.EraThreeCall.key(player, true)) {
			return; // v0.18.11 Era III (user): a parked Sentry Age suit comes to you with no Stark Gear at all
		}
`],
[I+'suit/IronManSuitCall.java',`			// v0.17.7 (user): a Micro-Repeaters pick -- that suit's youngest sentry comes back as twelve parts
`,`			if (EraThree.is(suitId) && !com.projecthero.mod.ironman.gear.StarkGear.hasRepeaters(player)) {
				EraThreeCall.callSuit(player, suitId); // v0.18.11: picked off the hold-C list
				return;
			}
			// v0.17.7 (user): a Micro-Repeaters pick -- that suit's youngest sentry comes back as twelve parts
`],
[B+'diagnostics/ServerStateReset.java',`		com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.clearSessionState();`,`		com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.clearSessionState(); // v0.18.11 Era III: charge, leap, challenge, the C hold (ids only)
		com.projecthero.mod.ironman.suit.EraThreeCall.clearSessionState(); // v0.18.11 Era III: C calls under way (ids only)
		com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.clearSessionState();`],
];
