package com.projecthero.mod.wolverine;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.wolverine.data.WolverineState;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The single server-side API for the Wolverine Hero-Tier power (v0.12.1). v0.18.2: it starts with the <b>Bone Claw Serum</b> (bone
 * claws, {@link #grant}) and the Adamantium Chamber turns the bones to metal ({@link WolverineRuns#bond}). Nothing else pokes
 * {@link WolverineState} directly; every mutator re-saves via {@link ServerPlayer#setAttached}.
 *
 */
public final class Wolverine {
	public static final String KEY = "wolverine";

	private Wolverine() {
	}

	// ---------------- state ----------------

	public static WolverineState state(ServerPlayer player) {
		return player.getAttachedOrCreate(ModAttachments.WOLVERINE_STATE);
	}

	static void save(ServerPlayer player, WolverineState state) {
		player.setAttached(ModAttachments.WOLVERINE_STATE, state);
	}

	/** Safe on the client too (the attachment is synced); the server never trusts a client's copy. */
	public static boolean hasPower(Player player) {
		WolverineState s = player.getAttachedOrElse(ModAttachments.WOLVERINE_STATE, null);
		return s != null && s.hasPower;
	}

	public static boolean clawsOut(Player player) {
		WolverineState s = player.getAttachedOrElse(ModAttachments.WOLVERINE_STATE, null);
		return s != null && s.hasPower && s.clawsOut;
	}

	/** Inside the Death Surge's damage-proof opening seconds. */
	public static boolean invulnerable(Player player) {
		WolverineState s = player.getAttachedOrElse(ModAttachments.WOLVERINE_STATE, null);
		long now = player.level().getGameTime();
		return s != null && s.hasPower && s.skinRecovery < 1.0f && s.fleshStartedAt > 0L
				&& now >= s.fleshStartedAt && now < s.fleshStartedAt + WolverineConfig.EMERGENCY_INVULN_TICKS;
	}

	/** v0.15.18: the skin has not fully grown back since the last Death Surge (it only heals at full HP). */
	public static boolean surgeRecovering(Player player) {
		WolverineState s = player.getAttachedOrElse(ModAttachments.WOLVERINE_STATE, null);
		return s != null && s.hasPower && s.skinRecovery < 1.0f;
	}

	/**
	 * The debuffed part of a Death Surge (Slowness III, Blindness, Weakness I, red screen border, shredded suit). v0.15.18: no
	 * longer a fixed 20 s -- it lasts until the skin is {@code SURGE_DEBUFF_UNTIL} (50%) recovered.
	 */
	public static boolean resurrecting(Player player) {
		WolverineState s = player.getAttachedOrElse(ModAttachments.WOLVERINE_STATE, null);
		return s != null && s.hasPower && s.skinRecovery < WolverineConfig.SURGE_DEBUFF_UNTIL;
	}

	public static boolean raging(Player player) {
		WolverineState s = player.getAttachedOrElse(ModAttachments.WOLVERINE_STATE, null);
		return s != null && s.hasPower && s.rageUntil > player.level().getGameTime();
	}

	public static boolean dashing(Player player) {
		WolverineState s = player.getAttachedOrElse(ModAttachments.WOLVERINE_STATE, null);
		return s != null && s.hasPower && s.dashUntil > player.level().getGameTime();
	}

	/** v0.18.2: adamantium claws (false for the bone tier, and for anyone without the power). */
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
		HeroTiers.claimPrimary(player, KEY);

		long now = player.level().getGameTime();
		WolverineState s = state(player).copy();
		s.hasPower = true;
		s.clawsOut = false;
		s.clawsChangedAt = now;
		s.rageUntil = 0L;
		s.emergencyHealUntil = 0L;
		s.emergencyReadyAt = 0L;
		s.dashUntil = 0L;
		s.rageMeter = 0.0f;
		s.healPool = WolverineConfig.HEAL_POOL_MAX;
		s.lastHurtAt = 0L;
		s.skinRecovery = 1.0f;
		s.chargeStartedAt = 0L;
		s.revamp = WolverineState.Revamp.DEFAULT.tier(adamantium);
		s.abilityReadyAt.clear();
		save(player, s);
		WolverinePassives.reconcile(player);
		transformationFx(player, adamantium);
		if (!adamantium) {
			com.projecthero.mod.grave.GraveboundCurse.award(player, "wolverine/bone_claws");
		}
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

	/** Testing/admin/Power Suppressor -- see {@link com.projecthero.mod.command.WolverineCommand}. */
	public static void revoke(ServerPlayer player) {
		WolverineScheduler.clear(player.getUUID());
		WolverineFocus.forget(player);
		WolverineTrack.stop(player);
		com.projecthero.mod.wolverine.chamber.AdamantiumChamber.release(player);
		WolverineState s = state(player).copy();
		s.hasPower = false;
		s.clawsOut = false;
		s.rageUntil = 0L;
		s.emergencyHealUntil = 0L;
		s.dashUntil = 0L;
		s.rageMeter = 0.0f;
		s.chargeStartedAt = 0L;
		s.revamp = WolverineState.Revamp.DEFAULT;
		s.abilityReadyAt.clear();
		save(player, s);
		WolverinePassives.reconcile(player);
	}

	private static void transformationFx(ServerPlayer player, boolean adamantium) {
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.0, 0);
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.WOLF_GROWL, SoundSource.PLAYERS, 1.0f, 0.7f);
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				adamantium ? SoundEvents.ANVIL_LAND : SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, adamantium ? 0.6f : 1.0f, adamantium ? 1.6f : 0.7f);
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 0.7f);
		level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 60, 0.45, 0.9, 0.45, 0.14);
		level.sendParticles(ParticleTypes.HEART, c.x, c.y, c.z, 10, 0.4, 0.8, 0.4, 0.0);
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		// v0.16.1: no swirl particles (the purple Resistance swirls hung around him in every shot after ascending)
		player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 1, false, false, true));
		player.displayClientMessage(Component.translatable(adamantium ? "message.projecthero.wolverine.evolved"
				: "message.projecthero.wolverine.evolved_bone")
				.withStyle(ChatFormatting.GOLD), false);
		player.displayClientMessage(Component.translatable("message.projecthero.wolverine.acquired")
				.withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD), false);
	}

	// ---------------- claws ----------------

	private static final ThreadLocal<Boolean> DEPLOYING = ThreadLocal.withInitial(() -> false);

	/** True only while the claw-deployment self-damage is being applied (v0.12.20). */
	public static boolean deployingClaws() {
		return DEPLOYING.get();
	}

	/** Deploy or retract the claws (not by H: an ability, a command). Server-validated; returns the new state. */
	public static boolean setClaws(ServerPlayer player, boolean out) {
		return setClaws(player, out, false);
	}

	/**
	 * Deploy or retract the claws. {@code manual} = the H key: v0.16.1 only then does the client play the arm-throw deploy
	 * animation, so the snikt waits {@link #CLAW_POP_TICKS} for the blades to pop out; otherwise it is immediate.
	 */
	public static boolean setClaws(ServerPlayer player, boolean out, boolean manual) {
		WolverineState s = state(player);
		if (!s.hasPower || s.clawsOut == out) {
			return s.clawsOut;
		}
		WolverineState c = s.copy();
		c.clawsOut = out;
		c.clawsChangedAt = player.level().getGameTime();
		save(player, c);
		WolverinePassives.reconcile(player);
		if (out && manual) {
			long at = c.clawsChangedAt;
			WolverineScheduler.schedule(player, CLAW_POP_TICKS, () -> {
				if (state(player).clawsOut && state(player).clawsChangedAt == at) {
					clawSound(player);
				}
			});
		} else {
			clawSound(player);
		}
		player.displayClientMessage(Component.translatable(
				out ? "message.projecthero.wolverine.claws_deployed" : "message.projecthero.wolverine.claws_retracted")
				.withStyle(out ? ChatFormatting.GOLD : ChatFormatting.GRAY), true);
		if (out && !player.isCreative() && !player.isSpectator()) {
			// the blades tear out through his knuckles: 4 damage, but never enough to kill him. v0.12.20: it is
			// not combat -- it never fills the Rage bar (see WolverineDamage) and the client suit ignores it.
			// v0.16.1: taken straight off his health, not through hurt(), so there is no red hurt flash, hurt sound or
			// camera shake (user request); it also never reaches the damage events, so it still isn't combat.
			float dmg = Math.min(WolverineConfig.CLAW_DEPLOY_DAMAGE, player.getHealth() - 1.0f);
			if (dmg > 0.0f) {
				DEPLOYING.set(true);
				try {
					player.setHealth(player.getHealth() - dmg);
				} finally {
					DEPLOYING.set(false);
				}
			}
		}
		return out;
	}

	/** Ticks after a deploy at which the blades pop out of the fists (the client's arm throw reaches full extension). */
	public static final int CLAW_POP_TICKS = 9;

	/** The claws' metal sound (deploy and retract sound alike). */
	static void clawSound(ServerPlayer player) {
		if (!adamantium(player)) { // bone through skin: no metal in it
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, 0.9f, 1.3f);
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.TURTLE_EGG_CRACK, SoundSource.PLAYERS, 0.7f, 0.7f);
			return;
		}
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.9f, 1.2f);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.35f, 1.4f);
	}

	/** H key: toggle, with a tiny anti-spam guard. */
	public static void toggleClaws(ServerPlayer player) {
		WolverineState s = state(player);
		if (!s.hasPower || inChamber(player)) {
			return;
		}
		long now = player.level().getGameTime();
		if (now - s.clawsChangedAt < WolverineConfig.TOGGLE_COOLDOWN) {
			return;
		}
		setClaws(player, !s.clawsOut, true);
	}

	/** Record the last combat action so every client can flash the claws / play the swing. */
	public static void markAction(ServerPlayer player, int slot) {
		WolverineState c = state(player).copy();
		c.lastAction = slot;
		c.lastActionTick = player.level().getGameTime();
		save(player, c);
	}

	// ---------------- rage bar ----------------

	/** Note that this Wolverine just dealt or took damage (pauses the Rage bar's drain). */
	public static void markCombat(ServerPlayer player) {
		WolverineState s = state(player);
		if (!s.hasPower) {
			return;
		}
		WolverineState c = s.copy();
		c.lastCombatAt = player.level().getGameTime();
		save(player, c);
	}

	/** v0.12.40: he just TOOK damage -- restarts the 5 s wait before the Healing Factor pool refills. */
	public static void markHurt(ServerPlayer player) {
		WolverineState s = state(player);
		if (!s.hasPower) {
			return;
		}
		WolverineState c = s.copy();
		c.lastHurtAt = player.level().getGameTime();
		save(player, c);
	}

	/** Fill the Berserker Rage bar (taking or dealing damage). Does nothing while a rage is burning. */
	public static void addRage(ServerPlayer player, float amount) {
		WolverineState s = state(player);
		if (!s.hasPower || amount <= 0.0f || raging(player) || s.rageMeter >= WolverineConfig.RAGE_BAR_MAX) {
			return;
		}
		WolverineState c = s.copy();
		c.rageMeter = Math.min(WolverineConfig.RAGE_BAR_MAX, s.rageMeter + amount);
		save(player, c);
		if (c.rageMeter >= WolverineConfig.RAGE_BAR_MAX) {
			player.displayClientMessage(Component.translatable("message.projecthero.wolverine.rage_ready")
					.withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.WOLF_GROWL, SoundSource.PLAYERS, 0.8f, 0.8f);
		}
	}

	// ---------------- cooldowns (absolute ready-at game time) ----------------

	public static boolean abilityReady(ServerPlayer player, String abilityId) {
		Long readyAt = state(player).abilityReadyAt.get(abilityId);
		return readyAt == null || player.level().getGameTime() >= readyAt;
	}

	public static int cooldownRemaining(Player player, String abilityId) {
		WolverineState s = player.getAttachedOrElse(ModAttachments.WOLVERINE_STATE, null);
		if (s == null) {
			return 0;
		}
		Long readyAt = s.abilityReadyAt.get(abilityId);
		return readyAt == null ? 0 : (int) Math.max(0L, readyAt - player.level().getGameTime());
	}

	public static void triggerCooldown(ServerPlayer player, String abilityId, int ticks) {
		if (ticks <= 0) {
			return;
		}
		WolverineState c = state(player).copy();
		c.abilityReadyAt.put(abilityId, player.level().getGameTime() + ticks);
		save(player, c);
	}

	// ---------------- lifecycle ----------------

	/** Drop every transient buff/task -- death, respawn, logout, dimension change. The power itself is kept. */
	public static void clearTransient(ServerPlayer player) {
		WolverineScheduler.clear(player.getUUID());
		WolverineState s = state(player);
		WolverineAbilities.unlock(player.getUUID());
		WolverineFocus.forget(player);
		WolverineTrack.stop(player);
		if (s.rageUntil != 0L || s.emergencyHealUntil != 0L || s.dashUntil != 0L || s.chargeStartedAt != 0L || s.revamp.focusing()) {
			WolverineState c = s.copy();
			c.revamp = c.revamp.focus(false);
			c.chargeStartedAt = 0L;
			c.rageUntil = 0L;
			c.emergencyHealUntil = 0L;
			c.dashUntil = 0L;
			save(player, c);
		}
		WolverinePassives.reconcile(player);
	}

	public static void onPlayerJoin(ServerPlayer player) {
		clearTransient(player);
	}

	public static void onPlayerRespawn(ServerPlayer player) {
		clearTransient(player);
		com.projecthero.mod.wolverine.chamber.AdamantiumChamber.release(player);
		if (state(player).revamp.chamber().active()) {
			revamp(player, r -> r.run(WolverineState.ChamberRun.NONE)); // dead is dead, however it happened
		}
		if (state(player).rageMeter != 0.0f || state(player).healPool < WolverineConfig.HEAL_POOL_MAX
				|| state(player).skinRecovery < 1.0f || state(player).revamp.surgeChain() != 0 || state(player).revamp.woundTicks() != 0) {
			WolverineState c = state(player).copy();
			c.rageMeter = 0.0f;
			c.healPool = WolverineConfig.HEAL_POOL_MAX; // a respawn brings the healing factor back
			c.skinRecovery = 1.0f; // ...and a whole skin
			c.revamp = c.revamp.chain(0).wound(0, 0);
			save(player, c);
		}
	}

	public static void initialize() {
		WolverineDamage.initialize();
		WolverineSuitMend.initialize(); // v0.16.1: the suit mends 1/s after 30 s out of combat
		WolverineSounds.initialize(); // v0.16.1: the Sniff
		WolverineHealSounds.initialize(); // v0.17.3: healing-factor crackle / sizzle / surge
	}
}
