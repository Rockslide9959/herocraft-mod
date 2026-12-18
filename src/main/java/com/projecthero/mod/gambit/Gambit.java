package com.projecthero.mod.gambit;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Vector3f;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.gambit.data.GambitAttachments;
import com.projecthero.mod.gambit.data.GambitState;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.hero.power.PowerToggles;
import com.projecthero.mod.supersoldier.SuperSoldierConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Gambit (Remy LeBeau, a Mutant): the power's API; nothing else changes {@link GambitState}. Numbers in {@link GambitConfig}, moves
 * in {@link GambitMoves} (keys: {@link GambitAbilityManager}), the hits he takes in {@link GambitDamage}, the rule with Rogue in
 * {@link GambitDuo}. v0.18.7: Super Soldier's body ({@link #reconcile}), every move open from the start. See {@code docs/GAMBIT_REFERENCE.md}.
 */
public final class Gambit {
	public static final String KEY = "gambit";
	/** Kinetic energy: pink-magenta, its hot core, its dark edge. */
	public static final int PINK = 0xFF3CC8;
	public static final int PINK_PALE = 0xFFC8F4;
	public static final int PINK_DEEP = 0xB4108C;

	private static final ResourceLocation SPEED_ID = PowerToggles.id("gambit_speed");
	private static final ResourceLocation JUMP_ID = PowerToggles.id("gambit_jump");
	private static final ResourceLocation ATTACK_ID = com.projecthero.mod.combat.MeleeBonus.register(PowerToggles.id("gambit_attack"));
	// v0.18.7: the rest of Super Soldier's body
	private static final ResourceLocation HEALTH_ID = PowerToggles.id("gambit_health");
	private static final ResourceLocation SAFE_FALL_ID = PowerToggles.id("gambit_safe_fall");
	private static final ResourceLocation KNOCKBACK_ID = PowerToggles.id("gambit_knockback");
	private static final ResourceLocation ATTACK_SPEED_ID = PowerToggles.id("gambit_attack_speed");

	private static final Map<UUID, Long> LAST_MESSAGE = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_TICK = new ConcurrentHashMap<>();
	/** v0.18.7: when he last hit or was hit (Super Soldier's out-of-combat healing waits for 5 s of quiet). */
	private static final Map<UUID, Long> LAST_COMBAT = new ConcurrentHashMap<>();

	private Gambit() {
	}

	public static void clearSessionState() {
		LAST_MESSAGE.clear();
		LAST_TICK.clear();
		LAST_COMBAT.clear();
		GambitAbilityManager.clearSessionState();
		GambitMoves.clearSessionState();
	}

	static void forget(UUID id) {
		LAST_MESSAGE.remove(id);
		LAST_TICK.remove(id);
		LAST_COMBAT.remove(id);
		GambitAbilityManager.forget(id);
		GambitMoves.forget(id);
	}

	// ---------------------------------------------------------------- state (client and server)

	public static GambitState state(ServerPlayer p) {
		return p.getAttachedOrCreate(GambitAttachments.STATE);
	}

	static void save(ServerPlayer p, GambitState s) {
		p.setAttached(GambitAttachments.STATE, s);
	}

	public static GambitState peek(Player p) {
		return p.getAttachedOrElse(GambitAttachments.STATE, null);
	}

	public static boolean hasPower(Player p) {
		GambitState s = p == null ? null : peek(p);
		return s != null && s.hasPower;
	}

	static long now(Player p) {
		return p.level().getGameTime();
	}

	public static int cooldownRemaining(Player p, String id) {
		GambitState s = peek(p);
		Long ready = s == null ? null : s.abilityReadyAt.get(id);
		return ready == null ? 0 : (int) Math.max(0L, ready - now(p));
	}

	static void startCooldown(ServerPlayer p, String id, int ticks) {
		GambitState n = state(p).copy();
		n.abilityReadyAt.put(id, now(p) + ticks);
		save(p, n);
	}

	public static void clearCooldowns(ServerPlayer p) {
		GambitState n = state(p).copy();
		n.abilityReadyAt.clear();
		save(p, n);
	}

	public static void setCharge(ServerPlayer p, float value) {
		GambitState n = state(p).copy();
		n.charge = Math.max(0f, Math.min(GambitConfig.CHARGE_MAX, value));
		save(p, n);
	}

	/** In place; sent with the next sync. v0.18.7: the full suit on Gambit makes every source give 30% more. */
	static void addCharge(ServerPlayer p, float amount) {
		GambitState s = state(p);
		s.charge = Math.min(GambitConfig.CHARGE_MAX, s.charge + amount * chargeMultiplier(p));
	}

	/** v0.18.7: x1.3 in the full Gambit suit, x1 otherwise. Client-safe (the HUD shows it). */
	public static float chargeMultiplier(Player p) {
		return com.projecthero.mod.gambit.item.GambitSuitItem.fullSet(p) ? GambitConfig.SUIT_CHARGE_MULT : 1f;
	}

	/** v0.18.7: he hit something or was hit (out-of-combat healing waits). */
	static void markCombat(ServerPlayer p) {
		LAST_COMBAT.put(p.getUUID(), now(p));
	}

	static boolean hasCharge(ServerPlayer p, float amount) {
		return p.getAbilities().instabuild || state(p).charge + 1.0e-3f >= amount;
	}

	/** Pays if he can ("Not enough Kinetic Charge" if not). Creative never pays. */
	static boolean spend(ServerPlayer p, float amount) {
		if (!hasCharge(p, amount)) {
			say(p, "message.projecthero.gambit.no_charge", ChatFormatting.GRAY);
			return false;
		}
		if (!p.getAbilities().instabuild) {
			setCharge(p, state(p).charge - amount);
		}
		return true;
	}

	/** Starts the animation every viewer plays. */
	static void play(ServerPlayer p, int move, int arg) {
		GambitState n = state(p).copy();
		n.move = move;
		n.moveStart = now(p);
		n.moveArg = arg;
		if (move >= GambitState.STAFF_1 && move <= GambitState.STAFF_3 || move == GambitState.VAULT || move == GambitState.SWEEP) {
			n.staffUntil = now(p) + GambitConfig.STAFF_LINGER;
		} else if (move != GambitState.DODGE) {
			n.staffUntil = 0L; // cards out, staff away
		}
		save(p, n);
	}

	/** Lucky Draw: counts one thrown card; true for every tenth. Public for the tests. */
	public static boolean drawCard(ServerPlayer p) {
		GambitState s = state(p);
		s.cards = (s.cards + 1) % GambitConfig.ACE_EVERY;
		return s.cards == 0;
	}

	// ---------------------------------------------------------------- helpers

	static void say(ServerPlayer p, String key, ChatFormatting colour, Object... args) {
		long now = now(p);
		Long last = LAST_MESSAGE.get(p.getUUID());
		if (last == null || now - last >= 10 || now < last) {
			LAST_MESSAGE.put(p.getUUID(), now);
			p.displayClientMessage(Component.translatable(key, args).withStyle(colour), true);
		}
	}

	static void sound(ServerPlayer p, SoundEvent sound, float volume, float pitch) {
		sound((ServerLevel) p.level(), p.position().add(0, 1, 0), sound, volume, pitch);
	}

	public static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
	}

	public static DustParticleOptions dust(int rgb, float size) {
		return new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), size);
	}

	/** His throwing hand. */
	static Vec3 handPos(Player p) {
		Vec3 look = p.getLookAngle();
		Vec3 right = Vec3.directionFromRotation(0f, p.getYRot() + 90f);
		return p.getEyePosition().add(0, -0.3, 0).add(right.scale(0.35)).add(look.scale(0.5));
	}

	/** One of his hits; his damage, so the squad rules and boss threat see him. */
	static boolean hit(ServerPlayer p, LivingEntity target, float amount) {
		if (target == null || target == p || !target.isAlive() || !HeroTargets.canHarm(p, target)) {
			return false;
		}
		float before = target.getHealth();
		return AbilityHelpers.hurtBurst(p, target, p.damageSources().playerAttack(p), amount) || target.getHealth() < before;
	}

	static boolean isBoss(LivingEntity e) {
		return e.getMaxHealth() >= 150f || com.projecthero.mod.titanshifter.TitanCombat.isBoss(e);
	}

	// ---------------------------------------------------------------- the power

	/** The X-Gene, the command. False if he already is Gambit (or someone else is, unique powers). */
	public static boolean grant(ServerPlayer p) {
		if (state(p).hasPower || com.projecthero.mod.hero.ReleaseGate.hidesHero(KEY) || com.projecthero.mod.hero.UniquePowers.refuse(p, KEY)) { // v0.18.2: ReleaseGate
			return false;
		}
		HeroTiers.claimPrimary(p, KEY);
		GambitState s = new GambitState();
		s.hasPower = true;
		s.charge = GambitConfig.CHARGE_START;
		save(p, s);
		reconcile(p);
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
				Component.translatable("message.projecthero.gambit.title").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)));
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
				Component.translatable("message.projecthero.gambit.subtitle").withStyle(ChatFormatting.GRAY)));
		p.displayClientMessage(Component.translatable("message.projecthero.gambit.acquired").withStyle(ChatFormatting.LIGHT_PURPLE), false);
		// v0.18.7 (user: "Dont lock any moves for master mold"): every move is his from the start
		p.displayClientMessage(Component.translatable("message.projecthero.gambit.hint").withStyle(ChatFormatting.GRAY), false);
		if (!com.projecthero.mod.mutant.MutantAwakening.active(p)) {
			awaken(p); // the X-Gene's own scene calls the burst itself
		}
		return true;
	}

	/** A grant without the X-Gene's scene: he flings his arms open and the cards flare. */
	static void awaken(ServerPlayer p) {
		play(p, GambitState.AWAKEN, 0);
		GambitMoves.after(p, 8, () -> awakeningBurst(p.serverLevel(), p));
	}

	/** His awakening burst: the cards flare out of him. Cosmetic. */
	public static void awakeningBurst(ServerLevel level, ServerPlayer p) {
		if (com.projecthero.mod.mutant.MutantAwakening.active(p)) {
			play(p, GambitState.AWAKEN, 1);
		}
		GambitMoves.flare(p, 52, false);
		GambitMoves.burstFx(level, p.position().add(0, 1.1, 0), 2.6f, true);
		sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0f, 0.8f);
		sound(p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.7f, 0.7f);
		sound(p, SoundEvents.BOOK_PAGE_TURN, 1.0f, 0.7f);
	}

	public static void revoke(ServerPlayer p) {
		save(p, new GambitState());
		reconcile(p);
		forget(p.getUUID());
	}

	/** Death, a new world, leaving: whatever he was doing ends. */
	static void clearTransient(ServerPlayer p) {
		if (!hasPower(p)) {
			return;
		}
		GambitState n = state(p).copy();
		n.move = GambitState.NONE;
		n.holdStart = 0L;
		n.staffUntil = 0L;
		save(p, n);
		GambitAbilityManager.forget(p.getUUID());
		GambitMoves.forget(p.getUUID());
		reconcile(p);
	}

	static void onRespawn(ServerPlayer p) {
		if (hasPower(p)) {
			clearTransient(p);
			setCharge(p, Math.max(state(p).charge, GambitConfig.CHARGE_START));
		}
	}

	/**
	 * v0.18.7 (user: "Gambits abilities when hes not using his kinetic charged objects powers should be the same as super soldier"): Super
	 * Soldier's body, every number read from {@code SuperSoldierConfig}; his punch a little harder ({@link GambitConfig#MELEE}).
	 */
	static void reconcile(ServerPlayer p) {
		if (hasPower(p)) {
			PowerToggles.modifier(p, Attributes.MOVEMENT_SPEED, SPEED_ID, SuperSoldierConfig.SPEED_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
			PowerToggles.modifier(p, Attributes.MAX_HEALTH, HEALTH_ID, SuperSoldierConfig.HEALTH_BONUS, AttributeModifier.Operation.ADD_VALUE);
			com.projecthero.mod.combat.MeleeBonus.fist(p, ATTACK_ID, GambitConfig.MELEE);
			PowerToggles.modifier(p, Attributes.JUMP_STRENGTH, JUMP_ID, com.projecthero.mod.supersoldier.SuperSoldier.jumpModifier(SuperSoldierConfig.JUMP_BLOCKS),
					AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			PowerToggles.modifier(p, Attributes.SAFE_FALL_DISTANCE, SAFE_FALL_ID, SuperSoldierConfig.SAFE_FALL_BONUS, AttributeModifier.Operation.ADD_VALUE);
			PowerToggles.modifier(p, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_ID, SuperSoldierConfig.KNOCKBACK_RESISTANCE, AttributeModifier.Operation.ADD_VALUE);
			PowerToggles.modifier(p, Attributes.ATTACK_SPEED, ATTACK_SPEED_ID, SuperSoldierConfig.ATTACK_SPEED_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		} else {
			PowerToggles.clearModifier(p, Attributes.MOVEMENT_SPEED, SPEED_ID);
			PowerToggles.clearModifier(p, Attributes.MAX_HEALTH, HEALTH_ID);
			com.projecthero.mod.combat.MeleeBonus.clear(p, ATTACK_ID);
			PowerToggles.clearModifier(p, Attributes.JUMP_STRENGTH, JUMP_ID);
			PowerToggles.clearModifier(p, Attributes.SAFE_FALL_DISTANCE, SAFE_FALL_ID);
			PowerToggles.clearModifier(p, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_ID);
			PowerToggles.clearModifier(p, Attributes.ATTACK_SPEED, ATTACK_SPEED_ID);
			if (!com.projecthero.mod.supersoldier.SuperSoldier.hasPower(p)) {
				com.projecthero.mod.supersoldier.SuperSoldier.clearPassiveResistance(p);
				com.projecthero.mod.supersoldier.SuperSoldier.clearPassive(p, MobEffects.REGENERATION, SuperSoldierConfig.PASSIVE_REGEN_AMPLIFIER);
				com.projecthero.mod.supersoldier.SuperSoldier.clearPassive(p, MobEffects.MOVEMENT_SPEED, SuperSoldierConfig.PASSIVE_SPEED_AMPLIFIER);
			}
			if (p.getHealth() > p.getMaxHealth()) {
				p.setHealth(p.getMaxHealth());
			}
		}
	}

	/** v0.18.7: Super Soldier's effects and upkeep (Resistance I, Regeneration I, Speed I, out-of-combat healing, no Poison or Nausea). */
	private static void passives(ServerPlayer p) {
		long now = now(p);
		Long last = LAST_COMBAT.get(p.getUUID());
		if (now % SuperSoldierConfig.REGEN_INTERVAL == 0L && (last == null || now - last >= SuperSoldierConfig.REGEN_DELAY || now < last) && p.isAlive()
				&& p.getHealth() < p.getMaxHealth() && p.getFoodData().getFoodLevel() > 6) {
			p.heal(1.0f);
		}
		if (now % 10L == 0L) {
			p.removeEffect(MobEffects.POISON);
			p.removeEffect(MobEffects.CONFUSION);
		}
		com.projecthero.mod.supersoldier.SuperSoldier.passiveResistance(p);
		com.projecthero.mod.supersoldier.SuperSoldier.passiveEffect(p, MobEffects.REGENERATION, SuperSoldierConfig.PASSIVE_REGEN_AMPLIFIER);
		com.projecthero.mod.supersoldier.SuperSoldier.passiveEffect(p, MobEffects.MOVEMENT_SPEED, SuperSoldierConfig.PASSIVE_SPEED_AMPLIFIER);
	}

	/** Once a server tick for every player ({@code AbilityRouter}). */
	public static void tick(ServerPlayer p) {
		GambitDuo.tick(p);
		GambitState s = peek(p);
		if (s == null || !s.hasPower) {
			return;
		}
		Long prev = LAST_TICK.put(p.getUUID(), now(p));
		if (prev != null && prev == now(p)) {
			return;
		}
		reconcile(p); // v0.18.7: every tick, as Super Soldier's (the melee top-up follows the main hand); idempotent
		passives(p);
		GambitMoves.tick(p);
		if (now(p) % GambitConfig.SYNC_INTERVAL == 0) {
			save(p, state(p).copy());
		}
	}
}
