const ed = require('./ed.js'); const fs = require('fs'); const W = 'src/main/java/com/projecthero/mod/wolverine/';
ed(W + 'Wolverine.java', [
[` * The single server-side API for the Wolverine Hero-Tier power (v0.12.1) -- an <b>ascension of Super
 * Regeneration</b>, the way Spider-Man ascends Spider Adhesion. Nothing else pokes`, ` * The single server-side API for the Wolverine Hero-Tier power (v0.12.1). v0.18.2: it starts with the <b>Bone Claw Serum</b> (bone
 * claws, {@link #grant}) and the Adamantium Chamber turns the bones to metal ({@link #bondAdamantium}). Nothing else pokes`],
[/ \* <h2>Inheriting Super Regeneration<\/h2>[\s\S]*?(?= \*\/\npublic final class)/, ''],
['	/** The experimental power Wolverine ascends. */\n	public static final String SUPER_REGENERATION_KEY = "power_12_super_regeneration";\n\n', '	public static final String KEY = "wolverine";\n\n'],
[/	\/\*\* Whether the player owns the Super Regeneration mutation[\s\S]*?(?=		HeroTiers\.claimPrimary)/, `	/** v0.18.2: adamantium claws (false for the bone tier, and for anyone without the power). */
	public static boolean adamantium(Player player) {
		WolverineState s = player.getAttachedOrElse(ModAttachments.WOLVERINE_STATE, null);
		return s != null && s.hasPower && s.adamantium();
	}

	/** v0.18.2: holding N, mending fast. */
	public static boolean focusing(Player player) {
		WolverineState s = player.getAttachedOrElse(ModAttachments.WOLVERINE_STATE, null);
		return s != null && s.hasPower && s.revamp.focusing();
	}

	/** v0.18.2: shut inside the Adamantium Chamber (its keys, healing and refill wait; nothing outside can hurt him). */
	public static boolean inChamber(Player player) {
		WolverineState s = player.getAttachedOrElse(ModAttachments.WOLVERINE_STATE, null);
		return s != null && s.hasPower && s.revamp.chamber().active();
	}

	// ---------------- becoming him ----------------

	/**
	 * Make the player Wolverine with bone or adamantium claws. Returns false -- changing nothing -- when he already is, or unique powers
	 * stop it. Like every Primary power it replaces the one he had ({@link HeroTiers#claimPrimary}, mutations included).
	 */
	public static boolean grant(ServerPlayer player, boolean adamantium) {
		if (hasPower(player)) {
			return false;
		}
		// v0.16.1: projectheroUniquePowers -- refused (nothing granted) while someone else holds it
		if (com.projecthero.mod.hero.UniquePowers.refuse(player, KEY)) {
			return false;
		}
`],
['claimPrimary(player, "wolverine")', 'claimPrimary(player, KEY)'],
['		s.abilityReadyAt.clear();\n		save(player, s);\n		WolverinePassives.reconcile(player);\n		transformationFx(player);\n		return true;\n	}\n', `		s.revamp = WolverineState.Revamp.DEFAULT.tier(adamantium);
		s.abilityReadyAt.clear();
		save(player, s);
		WolverinePassives.reconcile(player);
		transformationFx(player, adamantium);
		return true;
	}

	/** Bone claws become adamantium (or back, for the command). Returns false if nothing changed. */
	public static boolean setTier(ServerPlayer player, boolean adamantium) {
		WolverineState s = state(player);
		if (!s.hasPower || s.adamantium() == adamantium) {
			return false;
		}
		WolverineState c = s.copy();
		c.revamp = c.revamp.tier(adamantium);
		c.chargeStartedAt = 0L; // the Execution is adamantium only
		save(player, c);
		WolverinePassives.reconcile(player);
		return true;
	}

	static void revamp(ServerPlayer player, java.util.function.UnaryOperator<WolverineState.Revamp> change) {
		WolverineState c = state(player).copy();
		c.revamp = change.apply(c.revamp);
		save(player, c);
	}
`],
['		s.chargeStartedAt = 0L;\n		s.abilityReadyAt.clear();\n		save(player, s);\n		WolverinePassives.reconcile(player);\n	}\n', `		s.chargeStartedAt = 0L;
		s.revamp = WolverineState.Revamp.DEFAULT;
		s.abilityReadyAt.clear();
		save(player, s);
		WolverinePassives.reconcile(player);
	}
`],
['transformationFx(ServerPlayer player) {', 'transformationFx(ServerPlayer player, boolean adamantium) {'],
['SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6f, 1.6f', 'adamantium ? SoundEvents.ANVIL_LAND : SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, adamantium ? 0.6f : 1.0f, adamantium ? 1.6f : 0.7f'],
['"message.projecthero.wolverine.evolved")', 'adamantium ? "message.projecthero.wolverine.evolved"\n				: "message.projecthero.wolverine.evolved_bone")'],
['	static void clawSound(ServerPlayer player) {\n', `	static void clawSound(ServerPlayer player) {
		if (!adamantium(player)) { // bone through skin: no metal in it
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, 0.9f, 1.3f);
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.TURTLE_EGG_CRACK, SoundSource.PLAYERS, 0.7f, 0.7f);
			return;
		}
`],
['		if (s.rageUntil != 0L || s.emergencyHealUntil != 0L || s.dashUntil != 0L || s.chargeStartedAt != 0L) {\n			WolverineState c = s.copy();\n', `		WolverineFocus.forget(player);
		WolverineTrack.stop(player);
		if (s.rageUntil != 0L || s.emergencyHealUntil != 0L || s.dashUntil != 0L || s.chargeStartedAt != 0L || s.revamp.focusing()) {
			WolverineState c = s.copy();
			c.revamp = c.revamp.focus(false);
`],
['				|| state(player).skinRecovery < 1.0f) {', '				|| state(player).skinRecovery < 1.0f || state(player).revamp.surgeChain() != 0 || state(player).revamp.woundTicks() != 0) {'],
['c.skinRecovery = 1.0f; // ...and a whole skin', 'c.skinRecovery = 1.0f; // ...and a whole skin\n			c.revamp = c.revamp.chain(0).wound(0, 0);'],
]);
let s = fs.readFileSync(W + 'Wolverine.java', 'utf8');
s = s.replace(/		ExperimentalPowers\.setActive\(player, null\);[\s\S]*?PowerPassives\.reconcileActive\(player\);\r?\n/, '').replace(/import com\.projecthero\.mod\.hero\.(ExperimentalPowers|Power|PowerPassives);\r?\n/g, '');
fs.writeFileSync(W + 'Wolverine.java', s);

ed(W + 'WolverinePassives.java', [
['		healingFactor(player);\n', '		WolverineFocus.tick(player);\n		healingFactor(player);\n'],
[/	\/\*\*\n	 \* v0\.12\.40: 1\.5 HP every 5 ticks[\s\S]*?(?=	\/\/ ---------------- emergency heal)/, `	/**
	 * 1.5 HP every 5 ticks (6 HP/s), every HP paid from the Healing Factor pool; with the pool at 0 there is no healing. The pool refills
	 * once he has gone 5 s without taking damage. v0.18.2: an open wound doubles the price until it has closed, under a quarter of the pool
	 * he heals at half speed, and {@link WolverineFocus Focus} heals three times as fast at twice the price.
	 */
	private static void healingFactor(ServerPlayer player) {
		if (player.getAbilities().instabuild || Wolverine.inChamber(player)) {
			return;
		}
		WolverineState s = Wolverine.state(player);
		long now = player.level().getGameTime();
		float pool = s.healPool;
		int wound = s.revamp.woundTicks();
		if (player.tickCount % WolverineConfig.REGEN_INTERVAL_TICKS == 0 && pool > 0.0f) {
			float price = healPrice(s);
			if (player.getHealth() < player.getMaxHealth()) {
				float before = player.getHealth();
				player.heal(Math.min(healStep(s), pool / price));
				float healed = Math.max(0.0f, player.getHealth() - before);
				pool = Math.max(0.0f, pool - healed * price);
				WolverineHealSounds.onHealed(player, healed); // v0.17.3: throttled knitting crackle / burn sizzle
			}
			if (wound > 0) {
				wound = Math.max(0, wound - WolverineConfig.REGEN_INTERVAL_TICKS * (s.revamp.focusing() ? WolverineConfig.FOCUS_SPEED : 1));
			}
		}
		if (player.tickCount % 10 == 0 && pool < WolverineConfig.HEAL_POOL_MAX
				&& now - s.lastHurtAt >= WolverineConfig.HEAL_POOL_REGEN_DELAY_TICKS) {
			pool = Math.min(WolverineConfig.HEAL_POOL_MAX, pool + WolverineConfig.HEAL_POOL_REGEN_PER_SECOND * 10 / 20.0f);
		}
		if (pool != s.healPool || wound != s.revamp.woundTicks()) {
			WolverineState c = s.copy();
			c.healPool = pool;
			c.revamp = c.revamp.wound(wound, s.revamp.woundSpot());
			Wolverine.save(player, c);
		}
	}

	/** Under a quarter of the pool: he heals at half speed. */
	public static boolean lowPool(WolverineState s) {
		return s.healPool < WolverineConfig.HEAL_POOL_MAX * WolverineConfig.LOW_POOL_FRACTION;
	}

	/** HP restored every {@code REGEN_INTERVAL_TICKS} right now. */
	public static float healStep(WolverineState s) {
		return WolverineConfig.REGEN_HP * (lowPool(s) ? WolverineConfig.LOW_POOL_HEAL_FACTOR : 1.0f)
				* (s.revamp.focusing() ? WolverineConfig.FOCUS_SPEED : 1);
	}

	/** Healing Factor paid for each HP right now. */
	public static float healPrice(WolverineState s) {
		return (s.revamp.woundTicks() > 0 ? WolverineConfig.WOUND_COST_FACTOR : 1.0f) * (s.revamp.focusing() ? WolverineConfig.FOCUS_COST_FACTOR : 1.0f);
	}

	/** One hit took a quarter of his health or more: a wound opens (a bigger one over an old one starts its closing again). */
	public static void openWound(ServerPlayer player) {
		Wolverine.revamp(player, r -> r.wound(WolverineConfig.WOUND_TICKS, player.getRandom().nextInt(4)));
		if (player.level() instanceof ServerLevel level) {
			bloodBurst(level, player, 24, 10);
		}
	}

`],
['	/** v0.15.18: whether a Death Surge could fire right now -- he needs {@code SURGE_HEAL_POOL_COST} Healing Factor. */', `	/** v0.18.2: what the next Death Surge costs: 80, plus 40 for each one since his skin was last whole. */
	public static float surgeCost(WolverineState s) {
		return WolverineConfig.SURGE_HEAL_POOL_COST + WolverineConfig.SURGE_COST_STEP * (s.skinRecovery < 1.0f ? s.revamp.surgeChain() : 0);
	}

	/** v0.15.18: whether a Death Surge could fire right now -- he needs {@link #surgeCost} Healing Factor. */`],
['s.healPool >= WolverineConfig.SURGE_HEAL_POOL_COST;', 's.healPool >= surgeCost(s);'],
['every lethal hit, but each one drains {@code SURGE_HEAL_POOL_COST} Healing Factor', 'every lethal hit, but each one drains {@link #surgeCost} Healing Factor'],
['s.healPool - WolverineConfig.SURGE_HEAL_POOL_COST);', 's.healPool - surgeCost(s));\n		c.revamp = c.revamp.chain((s.skinRecovery < 1.0f ? s.revamp.surgeChain() : 0) + 1).wound(0, 0).focus(false);'],
['		if (player.getHealth() >= player.getMaxHealth()) {\n', `		// v0.18.2: growing skin costs 2 Healing Factor a second (free in creative); with the pool empty it waits for the refill, which runs alongside
		boolean free = player.getAbilities().instabuild;
		boolean focus = s.revamp.focusing();
		int step = SKIN_STEP_TICKS * (focus ? WolverineConfig.FOCUS_SPEED : 1);
		float price = free ? 0.0f : WolverineConfig.SKIN_POOL_PER_SECOND * step / 20.0f * (focus ? WolverineConfig.FOCUS_COST_FACTOR : 1.0f);
		float pool = s.healPool;
		if (player.getHealth() >= player.getMaxHealth() && pool >= price && !Wolverine.inChamber(player)) {
			pool -= price;
`],
['SKIN_RECOVERY_TICKS) + SKIN_STEP_TICKS;', 'SKIN_RECOVERY_TICKS) + step;'],
['			c.skinRecovery = progress;\n', '			c.skinRecovery = progress;\n			c.healPool = pool;\n			if (progress >= 1.0f) {\n				c.revamp = c.revamp.chain(0); // whole again: the next surge is back to its first price\n			}\n'],
['CLAW_ATTACK, WolverineConfig.CLAW_MELEE_BONUS,', 'CLAW_ATTACK, Wolverine.adamantium(player) ? WolverineConfig.CLAW_MELEE_BONUS : WolverineConfig.BONE_CLAW_MELEE_BONUS,'],
]);
ed(W + 'WolverineDamage.java', [
['incoming-damage rules: 35% less physical damage', 'incoming-damage rules: 35% less physical damage (20% at the bone tier)'],
['				Wolverine.addRage(p, WolverineConfig.RAGE_PER_HIT);\n', `				Wolverine.addRage(p, WolverineConfig.RAGE_PER_HIT);
				WolverineFocus.stop(p); // v0.18.2: being hit breaks Focus
				// v0.18.2: one hit of a quarter of his health tears a wound open (not the hit a Death Surge just answered: that is all raw flesh)
				if (dealtAmount >= p.getMaxHealth() * WolverineConfig.WOUND_FRACTION && p.isAlive()
						&& Wolverine.state(p).fleshStartedAt != p.level().getGameTime()) {
					WolverinePassives.openWound(p);
				}
`],
['				Wolverine.markCombat(attacker);\n', '				Wolverine.markCombat(attacker);\n				WolverineFocus.stop(attacker);\n'],
['every lethal hit, no cooldown -- but each surge costs\n	 * {@code SURGE_HEAL_POOL_COST} Healing Factor', 'every lethal hit, no cooldown -- but each surge costs\n	 * Healing Factor ({@link WolverinePassives#surgeCost})'],
['source.is(DamageTypes.FELL_OUT_OF_WORLD)) {\n			return true; // /kill', 'source.is(DamageTypes.FELL_OUT_OF_WORLD)\n				|| source.is(com.projecthero.mod.wolverine.chamber.AdamantiumChamber.ADAMANTIUM_POISONING)) {\n			return true; // /kill'],
['	 * Needs some pool left -- with the healing factor spent, a lethal fall still kills.', '	 * v0.18.2: the pool must cover it -- otherwise it is a lethal hit like any other (a Death Surge, if he can pay for one).'],
['|| s.healPool <= 0.0f) {', '|| s.healPool < Math.min(damage, WolverineConfig.FALL_SURVIVE_MAX_ABSORB)) {'],
['		if (Wolverine.invulnerable(player)) {', '		if (Wolverine.inChamber(player)) {\n			return false; // v0.18.2: sealed in the Adamantium Chamber, only the chamber itself can kill him\n		}\n		if (Wolverine.invulnerable(player)) {'],
['1.0f - WolverineConfig.DAMAGE_REDUCTION;', '1.0f - (Wolverine.adamantium(player) ? WolverineConfig.DAMAGE_REDUCTION : WolverineConfig.BONE_DAMAGE_REDUCTION);'],
]);
ed(W + 'WolverineScheduler.java', [
['(Cross Slash\'s second cut, Frenzy\'s five', '(Claw Rush\'s slashes, Frenzy\'s five'],
['Task(long at, Runnable run)', 'Task(long at, Runnable run, boolean background)'],
['	/** Run {@code task}', `	/** v0.18.2: like {@link #schedule}, for something that goes on without him (a bleed): it never counts as a move in progress. */
	public static void background(ServerPlayer player, int delayTicks, Runnable task) {
		add(player, delayTicks, task, true);
	}

	/** Run {@code task}`],
['Runnable task) {\n		TASKS.', 'Runnable task) {\n		add(player, delayTicks, task, false);\n	}\n\n	private static void add(ServerPlayer player, int delayTicks, Runnable task, boolean background) {\n		TASKS.'],
['Math.max(0, delayTicks), task));', 'Math.max(0, delayTicks), task, background));'],
['return list != null && !list.isEmpty();', 'return list != null && list.stream().anyMatch(t -> !t.background());'],
]);
// abilities
ed(W + 'WolverineAbilities.java', [
['	public static final String SLASH = "claw_slash";\n	public static final String CROSS = "cross_slash";\n', '	public static final String RUSH = "claw_rush";\n	public static final String IMPALE = "impale";\n	public static final String BARRAGE = "berserker_barrage";\n'],
['		DASH_GRAB.clear();\n', '		DASH_GRAB.clear();\n		LOCKED_UNTIL.clear();\n'],
['	private WolverineAbilities() {', `	/** v0.18.2: the new combos own his arms until they are done: player -> game time another claw move may start. */
	private static final Map<UUID, Long> LOCKED_UNTIL = new ConcurrentHashMap<>();

	private WolverineAbilities() {`],
['		if (!Wolverine.hasPower(player)) {\n			return false;\n		}\n		if (!Wolverine.abilityReady(player, id)) {', `		if (!Wolverine.hasPower(player)) {
			return false;
		}
		if (needsClaws && locked(player)) {
			return false; // mid-combo: the press is simply dropped, nothing is spent
		}
		if (!Wolverine.abilityReady(player, id)) {`],
['	/** Berserker Rage adds 50% to every claw hit. */\n	static float scaled(ServerPlayer player, float base) {\n', `	static boolean locked(ServerPlayer player) {
		return player.level().getGameTime() < LOCKED_UNTIL.getOrDefault(player.getUUID(), 0L);
	}

	static void lock(ServerPlayer player, int ticks) {
		LOCKED_UNTIL.put(player.getUUID(), player.level().getGameTime() + ticks);
	}

	static void unlock(UUID player) {
		LOCKED_UNTIL.remove(player);
	}

	/** Berserker Rage adds 50% to every claw hit; v0.18.2: bone claws deal 80%. */
	static float scaled(ServerPlayer player, float base) {
		if (!Wolverine.adamantium(player)) {
			base *= WolverineConfig.BONE_DAMAGE_FACTOR;
		}
`],
['			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 4, 0.2, 0.25, 0.2, 0.2);\n', `			if (Wolverine.adamantium(player)) {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 4, 0.2, 0.25, 0.2, 0.2);
			}
`],
['		AbilityHelpers.sound(player, SoundEvents.CHAIN_HIT, 0.5f, pitch + 0.4f);', '		AbilityHelpers.sound(player, Wolverine.adamantium(player) ? SoundEvents.CHAIN_HIT : SoundEvents.BONE_BLOCK_HIT, 0.5f, pitch + 0.4f);'],
[/	\/\/ ---------------- 1: Claw Slash \(R\)[\s\S]*?(?=	\/\/ ---------------- 3: Claw Dash)/, ''],
['	// ---------------- 5: Frenzy (C)', '	// ---------------- 5: Frenzy (V)'],
['	// ---------------- 4: Adamantium Execution (Z)', '	// ---------------- Shift+Z: Adamantium Execution (adamantium tier only)'],
['		WolverineState s = Wolverine.state(player);\n		if (s.chargeStartedAt != 0L || ', `		WolverineState s = Wolverine.state(player);
		if (!s.adamantium()) {
			player.displayClientMessage(Component.translatable("message.projecthero.wolverine.needs_adamantium",
					Component.translatable("projecthero.wolverine.ability.adamantium_execution")).withStyle(ChatFormatting.GRAY), true);
			return;
		}
		if (s.chargeStartedAt != 0L || `],
['if (!s.hasPower || s.chargeStartedAt == 0L) {', 'if (!s.hasPower || s.chargeStartedAt == 0L || !s.adamantium()) {'],
]);
ed(W + 'WolverineShiftAbilities.java', [
[' *   Shift+Z  Berserker Plunge    Shift+V  Bleed Flurry        Shift+C  Feral Roar\n', ' *   Shift+V  Bleed Flurry        Shift+C  Feral Roar          (Shift+Z is the Adamantium Execution)\n'],
['	public static final String PLUNGE = "berserker_plunge";\n', ''],
['	public static final int ACT_PLUNGE = 14;\n', ''], ['	public static final int ACT_SLAM = 18;\n', ''],
[/	\/\/ ---------------- Shift\+Z: Berserker Plunge[\s\S]*?(?=	\/\*\* A shockwave ring)/, ''],
['	private static void lacerate(', '	static void lacerate('],
['			WolverineScheduler.schedule(player, s * 20, () -> {\n				if (!t.isAlive()) {', '			WolverineScheduler.background(player, s * 20, () -> {\n				if (!t.isAlive()) {'],
['playerAttack(player), WolverineConfig.LACERATE_DAMAGE)', 'playerAttack(player), WolverineConfig.LACERATE_DAMAGE * (Wolverine.adamantium(player) ? 1.0f : WolverineConfig.BONE_DAMAGE_FACTOR))'],
]);
ed(W + 'WolverineAbilityManager.java', [
[/ \*   R \(1\)  Claw Slash[\s\S]*?Adamantium Execution moved to Shift\+Z\.\n/, ` *   R (1)  Claw Rush           Shift+R  Rising Uppercut
 *   G (2)  Impale              Shift+G  Whirlwind
 *   X (3)  Claw Dash           Shift+X  Pounce
 *   Z (4)  Berserker Barrage   Shift+Z  Adamantium Execution (hold 5 s, release; adamantium tier only)
 *   V (5)  Frenzy              Shift+V  Bleed Flurry
 *   C (6)  Berserker Rage      Shift+C  Feral Roar
 *   N      Sniff (tap) / Focus (hold)   Shift+N  Scent Track
 * </pre>
 * Shift = sneaking when the key goes down (as for the Punisher); every Shift move has its own cooldown. v0.18.2: Claw Rush, Impale and
 * Berserker Barrage replaced Claw Slash, Cross Slash and Berserker Plunge, and N gained Focus and Scent Track.
`],
['		WolverineAbilities.clearSessionState();\n', '		WolverineAbilities.clearSessionState();\n		WolverineFocus.clearSessionState();\n		WolverineTrack.clearSessionState();\n		com.projecthero.mod.wolverine.chamber.AdamantiumChamber.clearSessionState();\n'],
['		boolean shift = player.isShiftKeyDown();\n', '		if (Wolverine.inChamber(player)) {\n			return; // v0.18.2: strapped down\n		}\n		if (pressed) {\n			WolverineFocus.stop(player);\n		}\n		boolean shift = player.isShiftKeyDown();\n'],
['plain Z: Berserker Plunge', 'plain Z: Berserker Barrage'],
['WolverineShiftAbilities.berserkerPlunge(player)', 'WolverineCombos.barrage(player)'],
['WolverineAbilities.clawSlash(player)', 'WolverineCombos.clawRush(player)'],
['WolverineAbilities.crossSlash(player)', 'WolverineCombos.impale(player)'],
['		WolverineSense.tick(player);\n', '		com.projecthero.mod.wolverine.chamber.AdamantiumChamber.tickPlayer(player);\n		WolverineSense.tick(player);\n		WolverineTrack.tick(player);\n'],
['WolverineAbilities.SLASH;', 'WolverineAbilities.RUSH;'], ['WolverineAbilities.CROSS;', 'WolverineAbilities.IMPALE;'], ['WolverineShiftAbilities.PLUNGE;', 'WolverineAbilities.BARRAGE;'],
['WolverineConfig.SLASH_COOLDOWN', 'WolverineConfig.RUSH_COOLDOWN'], ['WolverineConfig.CROSS_COOLDOWN', 'WolverineConfig.IMPALE_COOLDOWN'], ['WolverineConfig.PLUNGE_COOLDOWN', 'WolverineConfig.BARRAGE_COOLDOWN'],
]);
ed(W + 'WolverineSense.java', [
['		for (LivingEntity e : found) {\n', '		WolverineTrack.remember(player, found);\n		for (LivingEntity e : found) {\n'],
]);
