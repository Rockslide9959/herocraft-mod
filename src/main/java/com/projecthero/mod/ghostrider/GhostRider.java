package com.projecthero.mod.ghostrider;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ghostrider.data.GhostRiderState;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.power.PowerToggles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * The single server-side API for Ghost Rider, the v0.16.5 Hero-Tier power. Nothing else touches
 * {@link GhostRiderState}; every change re-saves through {@link ServerPlayer#setAttached}. The moves live in
 * {@link GhostRiderAbilities}, the damage rules and guilt in {@link GhostRiderDamage}, the numbers in
 * {@link GhostRiderConfig}.
 *
 * <h2>How it works</h2>
 * Mephisto's Contract (rare Nether fortress / bastion loot) is signed in blood: the Spirit of Vengeance bonds with the
 * signer, who pays 5 hearts of max health until the first transformation. <b>H</b> sets the head ablaze any time: the
 * flames climb the body and the head burns down to a flaming skull. Transformed: immune to fire and lava, +6 max
 * health, never drowns, undead fear him, and the six keys work. Human: fire can't hurt him, nothing else.
 *
 * <h2>Hellfire and Vengeance</h2>
 * Hellfire (0..100) pays for the moves and refills at Superman's sun rate, always. Every creature that hurts him, a
 * villager or a player is <i>guilty</i>; hitting the guilty fills Vengeance (0..100), which the Penance Stare burns.
 *
 * <h2>v0.16.5 rework (the user's list)</h2>
 * Transformed: +11 melee, Regeneration III that costs 2 Hellfire a second (it stops when the Hellfire is gone), food
 * goes twice as fast. H only turns him back out of combat (nothing dealt or taken for
 * {@link GhostRiderConfig#OUT_OF_COMBAT_TICKS}) with no hostile monster within 20 blocks. Later in the batch: a diamond
 * set's armour built in (+20 armour, +8 toughness) but no armour worn (the slots are kept empty, the elytra too), and
 * the living fear him ({@link GhostRiderFear}).
 *
 * <h2>v0.18.7 day and night (user: "at night hes immortal but during the day he can still die")</h2>
 * <ul>
 *   <li><b>Night, the full Spirit</b>: the burning skeleton, every move at 100%, the S-tier 80% cut. A killing blow can't kill
 *       him: he becomes a pillar of hellfire for {@link GhostRiderConfig#PILLAR_TICKS} (can't act, can't be hit, monsters and
 *       bosses lose him) and reforms on half his max health ({@link #hellfirePillar}). Only {@code /kill} and the void kill.</li>
 *   <li><b>Day, the Half Spirit</b> ({@link GhostRiderState#half}): flaming skull and burning hands over the human body and
 *       clothes; moves at {@link GhostRiderConfig#HALF_POWER}, no top-speed boost on the Hell Cycle, the A-tier 60% cut
 *       ({@code HeroToughness.registerTier}); he dies like anyone (squad knockdown applies).</li>
 *   <li><b>H</b>: human -> the Half Spirit by day, the full Spirit by night; Half -> full at night; either Spirit -> human
 *       (out of combat). Sunrise drops the full Spirit to the Half Spirit. The human is as before (mortal, 60% moves).</li>
 * </ul>
 */
public final class GhostRider {
	public static final String KEY = "ghost_rider";

	private static final ResourceLocation BLOOD_PRICE_ID = PowerToggles.id("ghost_rider_blood_price");
	private static final ResourceLocation HEALTH_ID = PowerToggles.id("ghost_rider_health");
	private static final ResourceLocation ATTACK_ID = com.projecthero.mod.combat.MeleeBonus.register(PowerToggles.id("ghost_rider_attack"));
	private static final ResourceLocation ARMOR_ID = PowerToggles.id("ghost_rider_armor");
	private static final ResourceLocation TOUGHNESS_ID = PowerToggles.id("ghost_rider_toughness");
	private static final ResourceLocation PILLAR_SPEED_ID = PowerToggles.id("ghost_rider_pillar_speed");
	private static final ResourceLocation ROOT_SPEED_ID = PowerToggles.id("ghost_rider_judging_speed");
	private static final ResourceLocation ROOT_JUMP_ID = PowerToggles.id("ghost_rider_judging_jump");
	private static final ResourceLocation PILLAR_JUMP_ID = PowerToggles.id("ghost_rider_pillar_jump");

	/** Hellfire orange and an ember red. */
	public static final DustParticleOptions HELLFIRE = new DustParticleOptions(new Vector3f(1.0f, 0.45f, 0.05f), 1.4f);
	public static final DustParticleOptions HELLFIRE_BIG = new DustParticleOptions(new Vector3f(1.0f, 0.55f, 0.1f), 2.4f);
	public static final DustParticleOptions EMBER = new DustParticleOptions(new Vector3f(0.75f, 0.08f, 0.02f), 1.1f);

	private static final Map<UUID, Long> LAST_MESSAGE = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_TICK = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_TOGGLE = new ConcurrentHashMap<>();
	/** Game time a guilty creature was last hit by each Ghost Rider (Vengeance only decays after 10 s without). */
	private static final Map<UUID, Long> LAST_GUILTY_HIT = new ConcurrentHashMap<>();
	/** Game time each Ghost Rider last dealt or took combat damage (H won't turn him back for a while after). */
	private static final Map<UUID, Long> LAST_COMBAT = new ConcurrentHashMap<>();
	/** Food exhaustion at the last tick (transformed, every rise is doubled). */
	private static final Map<UUID, Float> LAST_EXHAUSTION = new ConcurrentHashMap<>();

	private GhostRider() {
	}

	public static void clearSessionState() {
		LAST_MESSAGE.clear();
		LAST_TICK.clear();
		LAST_TOGGLE.clear();
		LAST_GUILTY_HIT.clear();
		LAST_COMBAT.clear();
		LAST_EXHAUSTION.clear();
		GhostRiderAbilities.clearSessionState();
		GhostRiderAbilityManager.clearSessionState();
		GhostRiderDamage.clearSessionState();
	}

	// ---------------------------------------------------------------- state

	public static GhostRiderState state(ServerPlayer player) {
		return player.getAttachedOrCreate(ModAttachments.GHOST_RIDER_STATE);
	}

	static void save(ServerPlayer player, GhostRiderState state) {
		GhostRiderChainWear.onSave(state, player.level().getGameTime());
		player.setAttached(ModAttachments.GHOST_RIDER_STATE, state);
	}

	private static GhostRiderState peek(Player player) {
		return player.getAttachedOrElse(ModAttachments.GHOST_RIDER_STATE, null);
	}

	/** Client-safe (the attachment is synced). */
	public static boolean hasPower(Player player) {
		GhostRiderState s = peek(player);
		return s != null && s.hasPower;
	}

	/** Has the power and the Spirit is out. Client-safe. */
	public static boolean transformed(Player player) {
		GhostRiderState s = peek(player);
		return s != null && s.hasPower && s.transformed;
	}

	public static float hellfire(Player player) {
		GhostRiderState s = peek(player);
		return s == null ? 0f : s.hellfire;
	}

	public static float vengeance(Player player) {
		GhostRiderState s = peek(player);
		return s == null ? 0f : s.vengeance;
	}

	public static boolean guardUp(Player player) {
		GhostRiderState s = peek(player);
		return s != null && s.hasPower && s.guardUntil > player.level().getGameTime();
	}

	public static int cooldownRemaining(Player player, String abilityId) {
		GhostRiderState s = peek(player);
		if (s == null) {
			return 0;
		}
		Long ready = s.abilityReadyAt.get(abilityId);
		return ready == null ? 0 : (int) Math.max(0L, ready - player.level().getGameTime());
	}

	/** Hellfire per second before the Regeneration's cost: Superman's sun rate, always (v0.16.5 rework). Client-safe. */
	public static float regenPerSecond(Player player) {
		GhostRiderState s = peek(player);
		return s == null || !s.hasPower ? 0f : GhostRiderConfig.HELLFIRE_REGEN;
	}

	/** Hellfire per second after the Regeneration III's cost (what the HUD shows). Client-safe. */
	public static float netRegenPerSecond(Player player) {
		GhostRiderState s = peek(player);
		if (s == null || !s.hasPower) {
			return 0f;
		}
		return GhostRiderConfig.HELLFIRE_REGEN - (s.transformed ? GhostRiderConfig.REGEN_HELLFIRE_PER_SECOND : 0f);
	}

	/** v0.18.7: the Half Spirit is out (by day). Client-safe. */
	public static boolean halfSpirit(Player player) {
		GhostRiderState s = peek(player);
		return s != null && s.hasPower && s.transformed && s.half;
	}

	/** v0.18.7: the full Spirit of Vengeance is out (by night). Client-safe. */
	public static boolean fullSpirit(Player player) {
		GhostRiderState s = peek(player);
		return s != null && s.hasPower && s.transformed && !s.half;
	}

	/** v0.18.7: he is a pillar of hellfire, reforming after a killing blow at night. Client-safe. */
	public static boolean inPillar(Player player) {
		GhostRiderState s = peek(player);
		return s != null && s.hasPower && s.pillarUntil > 0L;
	}

	/** Ticks of the pillar left (0 = none). Client-safe. */
	public static int pillarTicksLeft(Player player) {
		GhostRiderState s = peek(player);
		return s == null || s.pillarUntil <= 0L ? 0 : (int) Math.max(0L, s.pillarUntil - player.level().getGameTime());
	}

	/** Night for this player: the server's (test-fixable) overworld clock, the synced level clock on a client. */
	public static boolean night(Player player) {
		long t = player instanceof ServerPlayer sp ? dayTime(sp) : player.level().getDayTime();
		return !isDaytime(t);
	}

	/** v0.18.7: can a killing blow kill him right now? Only the full Spirit at night can't die (bar /kill and the void). Client-safe. */
	public static boolean immortalNow(Player player) {
		return fullSpirit(player) && night(player);
	}

	/** The share of a move's damage he deals in his current form: 100% full Spirit, 70% Half Spirit, 60% human. Client-safe. */
	public static float powerFactor(Player player) {
		return fullSpirit(player) ? 1f : halfSpirit(player) ? GhostRiderConfig.HALF_POWER : GhostRiderConfig.HUMAN_POWER;
	}

	/** v0.18.11: the Vengeance bar was filled and his hellfire burns blue. Client-safe. */
	public static boolean blue(Player player) {
		GhostRiderState s = peek(player);
		return s != null && s.hasPower && s.blueUntil > player.level().getGameTime();
	}

	/** v0.18.11: how much harder his moves hit for his Vengeance: up to 15% as the bar fills, 30% while it burns blue. Client-safe. */
	public static float vengeanceFactor(Player player) {
		return 1f + (blue(player) ? GhostRiderConfig.BLUE_POWER
				: GhostRiderConfig.VENGEANCE_POWER * Math.min(1f, vengeance(player) / GhostRiderConfig.VENGEANCE_MAX));
	}

	/** The particle his fire is made of right now. */
	public static net.minecraft.core.particles.SimpleParticleType flame(Player player) {
		return blue(player) ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME;
	}

	static void say(ServerPlayer player, String key, ChatFormatting colour, Object... args) {
		long now = player.level().getGameTime();
		Long last = LAST_MESSAGE.get(player.getUUID());
		if (last != null && now - last < 10 && now >= last) {
			return;
		}
		LAST_MESSAGE.put(player.getUUID(), now);
		player.displayClientMessage(Component.translatable(key, args).withStyle(colour), true);
	}

	// ---------------------------------------------------------------- resources

	public static boolean spendHellfire(ServerPlayer player, float cost) {
		if (cost <= 0f) {
			return true;
		}
		GhostRiderState s = state(player);
		if (s.hellfire + 1.0e-3f < cost) {
			return false;
		}
		GhostRiderState n = s.copy();
		n.hellfire = Math.max(0f, Math.min(GhostRiderConfig.HELLFIRE_MAX, s.hellfire) - cost);
		save(player, n);
		return true;
	}

	public static void setHellfire(ServerPlayer player, float value) {
		GhostRiderState n = state(player).copy();
		n.hellfire = Math.max(0f, Math.min(GhostRiderConfig.HELLFIRE_MAX, value));
		save(player, n);
	}

	public static void setVengeance(ServerPlayer player, float value) {
		GhostRiderState n = state(player).copy();
		n.vengeance = Math.max(0f, Math.min(GhostRiderConfig.VENGEANCE_MAX, value));
		n.blueUntil = 0L;
		save(player, n);
		burnBlue(player);
	}

	/** A hit on a guilty creature: Vengeance grows with the damage. */
	static void feedVengeance(ServerPlayer player, float damage) {
		LAST_GUILTY_HIT.put(player.getUUID(), player.level().getGameTime());
		if (blue(player)) {
			return; // the bar is burning down, not filling
		}
		GhostRiderState s = state(player);
		float next = Math.min(GhostRiderConfig.VENGEANCE_MAX, s.vengeance + damage * GhostRiderConfig.VENGEANCE_PER_DAMAGE);
		if (next != s.vengeance) {
			GhostRiderState n = s.copy();
			n.vengeance = next;
			save(player, n);
		}
		burnBlue(player);
	}

	/** v0.18.11: a full bar turns his hellfire blue for {@link GhostRiderConfig#BLUE_TICKS}. */
	private static void burnBlue(ServerPlayer player) {
		GhostRiderState s = state(player);
		long now = player.level().getGameTime();
		if (s.vengeance < GhostRiderConfig.VENGEANCE_MAX || s.blueUntil > now) {
			return;
		}
		GhostRiderState n = s.copy();
		n.blueUntil = now + GhostRiderConfig.BLUE_TICKS;
		save(player, n);
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.2, 0);
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y, c.z, 60, 0.35, 0.8, 0.35, 0.09);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.4f, 0.4f);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 2.0f, 0.6f);
		GhostRiderCombat.shake(level, player.position(), 0.5f, 8, 10.0);
		say(player, "message.projecthero.ghost_rider.blue", ChatFormatting.AQUA, GhostRiderConfig.BLUE_TICKS / 20);
	}

	// ---------------------------------------------------------------- grant / revoke

	/** Mephisto's Contract / the command. False if the player already carries the Spirit. */
	public static boolean grant(ServerPlayer player) {
		if (state(player).hasPower) {
			return false;
		}
		if (com.projecthero.mod.hero.UniquePowers.refuse(player, KEY)) {
			return false;
		}
		HeroTiers.claimPrimary(player, KEY);
		GhostRiderState s = new GhostRiderState();
		s.hasPower = true;
		s.hellfire = GhostRiderConfig.HELLFIRE_MAX;
		save(player, s);
		reconcile(player);
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.0, 0);
		level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 80, 0.5, 1.0, 0.5, 0.05);
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y, c.z, 30, 0.4, 0.8, 0.4, 0.03);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 30, 0.5, 1.0, 0.5, 0.02);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.6f, 1.4f);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.2f, 0.6f);
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
				Component.translatable("message.projecthero.ghost_rider.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
				Component.translatable("message.projecthero.ghost_rider.subtitle").withStyle(ChatFormatting.RED)));
		player.displayClientMessage(Component.translatable("message.projecthero.ghost_rider.acquired")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
		player.displayClientMessage(Component.translatable("message.projecthero.ghost_rider.acquired_hint")
				.withStyle(ChatFormatting.YELLOW), false);
		return true;
	}

	public static void revoke(ServerPlayer player) {
		GhostRiderAbilities.clear(player);
		GhostRiderAbilities.dismissCycle(player);
		save(player, new GhostRiderState());
		reconcile(player);
		forget(player.getUUID());
	}

	private static void forget(UUID id) {
		LAST_MESSAGE.remove(id);
		LAST_TICK.remove(id);
		LAST_TOGGLE.remove(id);
		LAST_GUILTY_HIT.remove(id);
		LAST_COMBAT.remove(id);
		LAST_EXHAUSTION.remove(id);
		GhostRiderAbilityManager.forget(id);
	}

	// ---------------------------------------------------------------- the change (H)

	/** H: the Spirit of Vengeance out or back (debounced). */
	public static void toggleForm(ServerPlayer player) {
		GhostRiderState s = state(player);
		if (!s.hasPower || !player.isAlive() || player.isSpectator()) {
			return;
		}
		long now = player.level().getGameTime();
		Long last = LAST_TOGGLE.get(player.getUUID());
		if (last != null && now - last < GhostRiderConfig.TOGGLE_COOLDOWN && now >= last) {
			return;
		}
		LAST_TOGGLE.put(player.getUUID(), now);
		if (s.pillarUntil > 0L) {
			return; // reforming: nothing to change
		}
		if (changing(s, now)) {
			return; // v0.18.11: once it has hold of him the change runs its course
		}
		boolean night = !isDaytime(dayTime(player));
		if (s.transformed && s.half && night) {
			rise(player); // v0.18.7: nightfall -- the Half Spirit can burn up into the full Spirit
			return;
		}
		if (s.transformed) {
			String refusal = revertRefusal(player);
			if (refusal != null) {
				long left = GhostRiderConfig.OUT_OF_COMBAT_TICKS - (now - LAST_COMBAT.getOrDefault(player.getUUID(), Long.MIN_VALUE / 2));
				say(player, refusal, ChatFormatting.RED, Math.max(1, (int) Math.ceil(left / 20.0)));
				return;
			}
			revert(player);
		} else {
			// v0.18.7 (user): by day only the Half Spirit rises; at night the full Spirit
			transform(player);
			if (!night) {
				say(player, "message.projecthero.ghost_rider.half_rises", ChatFormatting.GOLD);
			}
		}
	}

	// ---------------------------------------------------------------- the rules for turning back (v0.16.5 rework)

	/** He just dealt or took combat damage. */
	static void markCombat(ServerPlayer player) {
		LAST_COMBAT.put(player.getUUID(), player.level().getGameTime());
	}

	/** Has he dealt or taken combat damage in the last {@link GhostRiderConfig#OUT_OF_COMBAT_TICKS}? */
	public static boolean inCombat(ServerPlayer player) {
		Long last = LAST_COMBAT.get(player.getUUID());
		long now = player.level().getGameTime();
		return last != null && now >= last && now - last < GhostRiderConfig.OUT_OF_COMBAT_TICKS;
	}

	/** A hostile monster ({@link Enemy}) within {@link GhostRiderConfig#REVERT_HOSTILE_RANGE} blocks. */
	public static boolean hostileNear(ServerPlayer player) {
		double r = GhostRiderConfig.REVERT_HOSTILE_RANGE;
		return !player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(r),
				m -> m instanceof Enemy && m.isAlive() && m.distanceToSqr(player) <= r * r).isEmpty();
	}

	/** Why H may not turn him back right now (a lang key), or null if it may. */
	public static String revertRefusal(ServerPlayer player) {
		if (inCombat(player)) {
			return "message.projecthero.ghost_rider.revert_combat";
		}
		if (hostileNear(player)) {
			return "message.projecthero.ghost_rider.revert_hostile";
		}
		return null;
	}

	/**
	 * Gametests only: a fixed day time for the Spirit's day/night rules (the test world sits at morning, and moving the
	 * shared clock would disturb every other test running at the same time). Null in play.
	 */
	public static Long testDayTime;

	/** Overworld day time (the day/night every dimension shares). */
	public static long dayTime(ServerPlayer player) {
		return testDayTime != null ? testDayTime : player.server.overworld().getDayTime();
	}

	/** Is {@code dayTime} in the day window (sunrise to sunset)? */
	public static boolean isDaytime(long dayTime) {
		return Math.floorMod(dayTime, 24000L) < 12000L;
	}

	/**
	 * v0.18.7 (user: "at night he can fully transform ... and not die"): a lethal hit (Fabric's {@code ALLOW_DEATH}) on the full
	 * Spirit at night. He doesn't die: he collapses into a pillar of hellfire for {@link GhostRiderConfig#PILLAR_TICKS} -- can't act,
	 * can't be hit, every monster and boss drops him -- then reforms on half his max health ({@link #tickPillar}). No limit a night.
	 * True if the death was stopped. The Half Spirit, the human, {@code /kill}, the void and anything that bypasses invulnerability
	 * still die (the squad knockdown, later in {@code ALLOW_DEATH}, then gets its say).
	 */
	public static boolean hellfirePillar(ServerPlayer player, DamageSource source) {
		GhostRiderState s = state(player);
		if (!s.hasPower || !s.transformed || s.half || player.isSpectator() || com.projecthero.mod.combat.HeroToughness.bypasses(source)
				|| isDaytime(dayTime(player))) {
			return false;
		}
		long now = player.level().getGameTime();
		GhostRiderState n = s.copy();
		n.pillarUntil = now + GhostRiderConfig.PILLAR_TICKS;
		n.clearMoves();
		n.animId = GhostRiderState.ANIM_NONE;
		n.clearChain();
		save(player, n);
		GhostRiderAbilities.clear(player);
		player.stopRiding();
		player.setHealth(1f); // held up by the hellfire until he reforms
		player.clearFire();
		player.setDeltaMovement(Vec3.ZERO);
		player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, GhostRiderConfig.PILLAR_TICKS + 5, 0, true, false, false));
		reconcile(player);
		dropTargets(player);
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position();
		level.sendParticles(ParticleTypes.FLAME, c.x, c.y + 1.0, c.z, 120, 0.4, 1.2, 0.4, 0.12);
		level.sendParticles(ParticleTypes.LAVA, c.x, c.y + 0.5, c.z, 20, 0.4, 0.3, 0.4, 0.0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 1.5, c.z, 40, 0.4, 1.0, 0.4, 0.03);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.4f, 0.5f);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.5f, 1.6f);
		player.displayClientMessage(Component.translatable("message.projecthero.ghost_rider.pillar")
				.withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
		return true;
	}

	/** Every monster (and pet) aimed at him lets go; bosses already skip him through {@code BossTargets}. */
	private static void dropTargets(ServerPlayer player) {
		for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(64.0), m -> m.getTarget() == player)) {
			mob.setTarget(null);
			mob.setLastHurtByMob(null);
			mob.setLastHurtByPlayer(null);
		}
	}

	/** The pillar burning: he stays put, nothing sees him, and at the end he reforms on half health. Public for the tests. */
	public static void tickPillar(ServerPlayer player, long now) {
		GhostRiderState s = state(player);
		if (s.pillarUntil <= 0L) {
			return;
		}
		if (now >= s.pillarUntil || now < s.pillarUntil - GhostRiderConfig.PILLAR_TICKS - 20L) {
			reform(player);
			return;
		}
		player.setDeltaMovement(0.0, Math.min(0.0, player.getDeltaMovement().y), 0.0);
		player.hurtMarked = true;
		player.clearFire();
		dropTargets(player);
		if (now % 2 == 0) {
			ServerLevel level = (ServerLevel) player.level();
			Vec3 c = player.position();
			level.sendParticles(ParticleTypes.FLAME, c.x, c.y + 1.4, c.z, 18, 0.28, 1.3, 0.28, 0.04);
			level.sendParticles(HELLFIRE_BIG, c.x, c.y + 1.2, c.z, 8, 0.3, 1.1, 0.3, 0.0);
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y + 0.3, c.z, 4, 0.35, 0.1, 0.35, 0.02);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 3.2, c.z, 2, 0.2, 0.3, 0.2, 0.02);
		}
		if (now % 10 == 0) {
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_AMBIENT, SoundSource.PLAYERS, 1.6f, 0.6f);
		}
	}

	/** Out of the pillar: back on half his max health, the full Spirit (or the Half Spirit, if the sun came up meanwhile). */
	public static void reform(ServerPlayer player) {
		GhostRiderState s = state(player);
		if (s.pillarUntil <= 0L) {
			return;
		}
		GhostRiderState n = s.copy();
		n.pillarUntil = 0L;
		n.animId = GhostRiderState.ANIM_NONE;
		save(player, n);
		MobEffectInstance inv = player.getEffect(MobEffects.INVISIBILITY);
		if (inv != null && inv.isAmbient() && !inv.isVisible() && inv.getDuration() <= GhostRiderConfig.PILLAR_TICKS + 5) {
			player.removeEffect(MobEffects.INVISIBILITY);
		}
		reconcile(player);
		player.setHealth(Math.max(1f, player.getMaxHealth() * GhostRiderConfig.REFORM_HEALTH_FRACTION));
		player.clearFire();
		markCombat(player);
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.0, 0);
		level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 90, 0.5, 1.0, 0.5, 0.15);
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y, c.z, 30, 0.4, 0.9, 0.4, 0.05);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.6f, 1.3f);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.2f, 0.6f);
		player.displayClientMessage(Component.translatable("message.projecthero.ghost_rider.reformed").withStyle(ChatFormatting.GOLD), true);
	}

	/** H from human: the full Spirit at night, the Half Spirit by day (v0.18.7). */
	public static void transform(ServerPlayer player) {
		transform(player, isDaytime(dayTime(player)));
	}

	/** v0.18.11: the Spirit is still coming out (human to either Spirit, or the Half Spirit to the full one). */
	public static boolean changing(GhostRiderState s, long now) {
		if (!s.transformed || s.formChangeAt <= 0L || now < s.formChangeAt) {
			return false;
		}
		long since = now - s.formChangeAt;
		return s.halfShift ? !s.half && since < GhostRiderConfig.RISE_TICKS : GhostRiderConfig.changeAge(s.half, since) < GhostRiderConfig.TRANSFORM_TICKS;
	}

	/** H from human into the given form ({@code half}: the Half Spirit). */
	public static void transform(ServerPlayer player, boolean half) {
		GhostRiderState s = state(player);
		if (!s.hasPower || s.transformed) {
			return;
		}
		long now = player.level().getGameTime();
		GhostRiderState n = s.copy();
		n.transformed = true;
		n.half = half;
		n.halfShift = false;
		n.formChangeAt = now;
		n.bonded = true; // the blood price is paid with the first change
		n.animId = GhostRiderState.ANIM_TRANSFORM;
		n.animStart = now;
		GhostRiderChainWear.change(n, s, now);
		save(player, n);
		reconcile(player);
		player.clearFire();
		stripArmour(player, false);
		GhostRiderAbilities.beginTransformFx(player);
	}

	/** v0.18.7: the Half Spirit burns up into the full Spirit (H at night): the body folds on, the skull stays lit. */
	public static void rise(ServerPlayer player) {
		GhostRiderState s = state(player);
		if (!s.hasPower || !s.transformed || !s.half) {
			return;
		}
		long now = player.level().getGameTime();
		GhostRiderState n = s.copy();
		n.half = false;
		n.halfShift = true;
		n.formChangeAt = now;
		n.animId = GhostRiderState.ANIM_TRANSFORM;
		n.animStart = now;
		save(player, n);
		reconcile(player);
		GhostRiderAbilities.beginRiseFx(player);
		say(player, "message.projecthero.ghost_rider.full_rises", ChatFormatting.DARK_RED);
	}

	/** v0.18.7: sunrise drops the full Spirit to the Half Spirit (from now on he can die). */
	public static void sink(ServerPlayer player) {
		GhostRiderState s = state(player);
		if (!s.hasPower || !s.transformed || s.half) {
			return;
		}
		long now = player.level().getGameTime();
		GhostRiderState n = s.copy();
		n.half = true;
		n.halfShift = true;
		n.formChangeAt = now;
		n.animId = GhostRiderState.ANIM_REVERT;
		n.animStart = now;
		save(player, n);
		reconcile(player);
		GhostRiderAbilities.backFx(player, true);
		say(player, "message.projecthero.ghost_rider.sunrise", ChatFormatting.GOLD);
	}

	public static void revert(ServerPlayer player) {
		GhostRiderState s = state(player);
		if (!s.transformed) {
			return;
		}
		GhostRiderAbilities.clear(player);
		// v0.16.5: the bike stays (a human can ride it too -- it just stops burning)
		long now = player.level().getGameTime();
		GhostRiderState n = state(player).copy();
		n.transformed = false;
		n.halfShift = false; // (half stays: the flames going out are that form's)
		n.pillarUntil = 0L;
		n.formChangeAt = now;
		n.clearMoves();
		GhostRiderChainWear.change(n, s, now);
		n.animId = GhostRiderState.ANIM_REVERT;
		n.animStart = now;
		save(player, n);
		reconcile(player);
		GhostRiderFear.calm(player);
		GhostRiderAbilities.backFx(player, !s.half);
	}

	// ---------------------------------------------------------------- stats

	/** Max-health modifiers: the blood price until bonded, +6 while transformed; +11 melee while transformed. */
	public static void reconcile(ServerPlayer player) {
		com.projecthero.mod.combat.HeroNaturalArmour.reconcile(player); // v0.18.7 S tier: natural diamond armour, at once
		GhostRiderState s = peek(player);
		boolean owes = s != null && s.hasPower && !s.bonded;
		boolean out = s != null && s.hasPower && s.transformed;
		if (owes) {
			PowerToggles.modifier(player, Attributes.MAX_HEALTH, BLOOD_PRICE_ID, -GhostRiderConfig.BLOOD_PRICE, AttributeModifier.Operation.ADD_VALUE);
		} else {
			PowerToggles.clearModifier(player, Attributes.MAX_HEALTH, BLOOD_PRICE_ID);
		}
		if (out) {
			PowerToggles.modifier(player, Attributes.MAX_HEALTH, HEALTH_ID, GhostRiderConfig.MAX_HEALTH_BONUS, AttributeModifier.Operation.ADD_VALUE);
			// v0.18.7: the Half Spirit's fists at 70% too
			PowerToggles.modifier(player, Attributes.ATTACK_DAMAGE, ATTACK_ID,
					GhostRiderConfig.MELEE_BONUS * (s.half ? GhostRiderConfig.HALF_POWER : 1f), AttributeModifier.Operation.ADD_VALUE);
		} else {
			PowerToggles.clearModifier(player, Attributes.MAX_HEALTH, HEALTH_ID);
			PowerToggles.clearModifier(player, Attributes.ATTACK_DAMAGE, ATTACK_ID);
			clearRegen(player);
		}
		// v0.18.7: the built-in 20 armour / 8 toughness moved to the shared combat/HeroNaturalArmour (full and Half Spirit);
		// the old modifiers come off anyone who still has them
		PowerToggles.clearModifier(player, Attributes.ARMOR, ARMOR_ID);
		PowerToggles.clearModifier(player, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_ID);
		// v0.18.7: in the hellfire pillar he can't move or jump
		if (s != null && s.hasPower && s.pillarUntil > 0L) {
			PowerToggles.modifier(player, Attributes.MOVEMENT_SPEED, PILLAR_SPEED_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			PowerToggles.modifier(player, Attributes.JUMP_STRENGTH, PILLAR_JUMP_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		} else {
			PowerToggles.clearModifier(player, Attributes.MOVEMENT_SPEED, PILLAR_SPEED_ID);
			PowerToggles.clearModifier(player, Attributes.JUMP_STRENGTH, PILLAR_JUMP_ID);
		}
		// v0.18.11: he stands still while he holds someone's throat, and as he calls the chains up
		if (s != null && s.hasPower && GhostRiderJudgement.busy(player)) {
			PowerToggles.modifier(player, Attributes.MOVEMENT_SPEED, ROOT_SPEED_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			PowerToggles.modifier(player, Attributes.JUMP_STRENGTH, ROOT_JUMP_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		} else {
			PowerToggles.clearModifier(player, Attributes.MOVEMENT_SPEED, ROOT_SPEED_ID);
			PowerToggles.clearModifier(player, Attributes.JUMP_STRENGTH, ROOT_JUMP_ID);
		}
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	/** Whether he may use a move right now; says why not. */
	static boolean canAct(ServerPlayer player) {
		GhostRiderState s = state(player);
		if (!s.hasPower || !player.isAlive() || player.isSpectator()) {
			return false;
		}
		if (s.pillarUntil > 0L) {
			return false; // v0.18.7: reforming in the hellfire pillar
		}
		if (!s.transformed) {
			return true; // v0.16.5: a human can use the moves, at 60% (GhostRiderCombat#strike), all but the chain's (GhostRiderChainWear#ready)
		}
		if (!s.halfShift && GhostRiderConfig.changeAge(s.half, player.level().getGameTime() - s.formChangeAt) < GhostRiderConfig.ACT_TICK) {
			return false; // still burning in
		}
		return true;
	}

	// ---------------------------------------------------------------- tick

	public static void tick(ServerPlayer player) {
		GhostRiderState s = player.getAttachedOrElse(ModAttachments.GHOST_RIDER_STATE, null);
		if (s == null || !s.hasPower) {
			return;
		}
		long now = player.level().getGameTime();
		Long prev = LAST_TICK.put(player.getUUID(), now);
		if (prev != null && prev == now) {
			return;
		}
		if (player.tickCount % 20 == 0) {
			reconcile(player);
		}
		if (now % 5 == 0) {
			tickResources(player, s, now);
		}
		if (player.isOnFire()) {
			player.clearFire(); // hellfire can't burn its own host
		}
		tickHunger(player, s.transformed);
		if (s.pillarUntil > 0L) {
			tickPillar(player, now);
			s = state(player);
		}
		// v0.18.7 (user): sunrise drops the full Spirit to the Half Spirit -- from then on he can die
		if (s.transformed && !s.half && s.pillarUntil <= 0L && isDaytime(dayTime(player))
				&& !changing(s, now)) {
			sink(player);
			s = state(player);
		}
		if (s.transformed) {
			if (player.getAirSupply() < player.getMaxAirSupply()) {
				player.setAirSupply(player.getMaxAirSupply());
			}
			if (now % 20 == 0) {
				tickUndeadFear(player);
			}
			stripArmour(player, true);
			GhostRiderFear.tick(player, now);
			if (now % 4 == 0 && player.isAlive()
					&& (s.halfShift || GhostRiderConfig.changeAge(s.half, now - s.formChangeAt) > GhostRiderConfig.CALM_TICK)) { // (not before he is alight)
				// embers rising off the skull for everyone else (the owner sees the client-side flames)
				ServerLevel level = (ServerLevel) player.level();
				level.sendParticles(ParticleTypes.SMALL_FLAME, player.getX(), player.getEyeY() + 0.45, player.getZ(), 1, 0.12, 0.1, 0.12, 0.01);
			}
		}
		GhostRiderAbilities.tick(player);
		if (GhostRiderChainWear.due(state(player), now)) {
			GhostRiderState n = state(player).copy();
			GhostRiderChainWear.advance(n, now);
			save(player, n);
		}
	}

	private static void tickResources(ServerPlayer player, GhostRiderState s, long now) {
		float hf = Float.isNaN(s.hellfire) ? 0f : s.hellfire;
		float nextHf = Math.min(GhostRiderConfig.HELLFIRE_MAX, hf + regenPerSecond(player) / 4f);
		// transformed: Regeneration III, paid for in Hellfire; it stops when there's none left to pay
		float regenCost = GhostRiderConfig.REGEN_HELLFIRE_PER_SECOND / 4f;
		if (s.transformed && player.isAlive() && nextHf + 1.0e-4f >= regenCost) {
			nextHf -= regenCost;
			applyRegen(player);
		} else {
			clearRegen(player);
		}
		float v = Float.isNaN(s.vengeance) ? 0f : s.vengeance;
		Long lastHit = LAST_GUILTY_HIT.get(player.getUUID());
		float nextV = v;
		if (s.blueUntil > 0L) {
			// v0.18.11: the bar is the blue fire's clock
			nextV = GhostRiderConfig.VENGEANCE_MAX * Math.max(0f, Math.min(1f, (s.blueUntil - now) / (float) GhostRiderConfig.BLUE_TICKS));
		} else if (v > 0f && (lastHit == null || now - lastHit > 200L || now < lastHit)) {
			nextV = Math.max(0f, v - GhostRiderConfig.VENGEANCE_DECAY / 4f);
		}
		boolean out = s.blueUntil > 0L && (s.blueUntil <= now || s.blueUntil > now + GhostRiderConfig.BLUE_TICKS); // (or the clock went back)
		if (out) {
			nextV = 0f;
		}
		if (nextHf != s.hellfire || nextV != s.vengeance || out) {
			GhostRiderState n = s.copy();
			n.hellfire = nextHf;
			n.vengeance = nextV;
			n.blueUntil = out ? 0L : n.blueUntil;
			save(player, n);
		}
	}

	/** Our Regeneration III: hidden, topped up while it runs (never weakens a stronger one). */
	private static void applyRegen(ServerPlayer player) {
		MobEffectInstance cur = player.getEffect(MobEffects.REGENERATION);
		if (cur == null || cur.getAmplifier() < GhostRiderConfig.REGEN_AMPLIFIER
				|| (cur.getAmplifier() == GhostRiderConfig.REGEN_AMPLIFIER && !cur.isInfiniteDuration() && cur.getDuration() < 40)) {
			player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, GhostRiderConfig.REGEN_AMPLIFIER, true, false, true));
		}
	}

	/** Removes our Regeneration III (out of Hellfire, turned back). */
	private static void clearRegen(ServerPlayer player) {
		MobEffectInstance cur = player.getEffect(MobEffects.REGENERATION);
		if (cur != null && cur.getAmplifier() == GhostRiderConfig.REGEN_AMPLIFIER && !cur.isInfiniteDuration() && cur.getDuration() <= 100
				&& cur.isAmbient()) {
			player.removeEffect(MobEffects.REGENERATION);
		}
	}

	private static final net.minecraft.world.entity.EquipmentSlot[] ARMOUR_SLOTS = { net.minecraft.world.entity.EquipmentSlot.HEAD,
			net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS,
			net.minecraft.world.entity.EquipmentSlot.FEET };

	/**
	 * Transformed he wears nothing (the Spirit's own hide is diamond-hard): every worn armour piece (the elytra too) goes
	 * back into the inventory, or drops at his feet if it's full. {@code complain}: say so (armour put on mid-change).
	 */
	public static void stripArmour(ServerPlayer player, boolean complain) {
		boolean moved = false;
		for (net.minecraft.world.entity.EquipmentSlot slot : ARMOUR_SLOTS) {
			net.minecraft.world.item.ItemStack worn = player.getItemBySlot(slot);
			if (worn.isEmpty() || com.projecthero.mod.space.suit.SpaceSuit.isPiece(worn)) { // v0.18.11: the Space Suit stays on
				continue;
			}
			player.setItemSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
			com.projecthero.mod.armor.TransformArmourLock.stowInto(player, slot, worn); // v0.18.2: marked, so it goes back on when he changes back
			moved = true;
		}
		if (moved) {
			player.inventoryMenu.broadcastChanges();
			if (complain) {
				say(player, "message.projecthero.ghost_rider.no_armour", ChatFormatting.GOLD);
			}
		}
	}

	/** Transformed, every rise in food exhaustion is doubled (the Cyborg's halving, the other way). */
	private static void tickHunger(ServerPlayer player, boolean transformed) {
		float e = player.getFoodData().getExhaustionLevel();
		Float last = LAST_EXHAUSTION.put(player.getUUID(), e);
		if (transformed && last != null && e > last) {
			float doubled = Math.min(40f, last + (e - last) * GhostRiderConfig.HUNGER_FACTOR);
			player.getFoodData().setExhaustion(doubled);
			LAST_EXHAUSTION.put(player.getUUID(), doubled);
		}
	}

	/** Undead that came for him lose their nerve: their target drops and they back away (wither skeletons flee). */
	private static void tickUndeadFear(ServerPlayer player) {
		double r = GhostRiderConfig.UNDEAD_FEAR_RANGE;
		AABB box = player.getBoundingBox().inflate(r);
		for (Mob mob : player.level().getEntitiesOfClass(Mob.class, box,
				m -> m.getType().is(EntityTypeTags.UNDEAD) && m.isAlive() && !GhostRiderCombat.isBoss(m))) {
			boolean flee = mob instanceof WitherSkeleton || mob.getTarget() == player;
			if (mob.getTarget() == player) {
				mob.setTarget(null);
			}
			if (flee) {
				Vec3 away = mob.position().subtract(player.position());
				away = away.horizontalDistanceSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : new Vec3(away.x, 0, away.z).normalize();
				Vec3 to = mob.position().add(away.scale(10.0));
				mob.getNavigation().moveTo(to.x, to.y, to.z, 1.4);
			}
		}
	}

	// ---------------------------------------------------------------- lifecycle

	public static void onPlayerJoin(ServerPlayer player) {
		GhostRiderState s = state(player);
		if (!s.hasPower) {
			return;
		}
		long now = player.level().getGameTime();
		GhostRiderState n = s.copy();
		n.clearMoves();
		n.clearChain();
		n.animId = GhostRiderState.ANIM_NONE;
		n.formChangeAt = 0L;
		n.hellfire = Float.isNaN(n.hellfire) ? 0f : Math.max(0f, Math.min(GhostRiderConfig.HELLFIRE_MAX, n.hellfire));
		n.vengeance = Float.isNaN(n.vengeance) ? 0f : Math.max(0f, Math.min(GhostRiderConfig.VENGEANCE_MAX, n.vengeance));
		n.abilityReadyAt.entrySet().removeIf(e -> e.getValue() > now + GhostRiderConfig.LONGEST_COOLDOWN + 20L);
		n.halfShift = false;
		save(player, n);
		reconcile(player);
		if (n.pillarUntil > 0L) {
			reform(player); // logged out mid-pillar: he comes back reformed
		}
	}

	public static void onPlayerRespawn(ServerPlayer player) {
		GhostRiderState s = state(player);
		if (!s.hasPower) {
			return;
		}
		GhostRiderState n = s.copy();
		n.transformed = false;
		n.formChangeAt = 0L;
		n.clearMoves();
		n.clearChain();
		n.animId = GhostRiderState.ANIM_NONE;
		n.hellfire = Math.max(n.hellfire, GhostRiderConfig.HELLFIRE_MAX * 0.5f);
		n.vengeance = 0f;
		n.blueUntil = 0L;
		n.half = false;
		n.halfShift = false;
		n.pillarUntil = 0L;
		n.abilityReadyAt.clear();
		save(player, n);
		reconcile(player);
	}

	/** Death / logout / dimension change: drop everything transient (the power and the form stay). */
	public static void clearTransient(ServerPlayer player) {
		GhostRiderAbilities.clear(player);
		GhostRiderAbilities.dismissCycle(player);
		forget(player.getUUID());
		GhostRiderState s = player.getAttachedOrElse(ModAttachments.GHOST_RIDER_STATE, null);
		boolean midChange = s != null && s.formChangeAt > 0L && player.level().getGameTime() - s.formChangeAt < GhostRiderConfig.TRANSFORM_TICKS;
		if (s != null && s.hasPower && (s.anyMove() || midChange || s.chainHold != 0L)) {
			GhostRiderState n = s.copy();
			n.clearMoves();
			n.clearChain();
			if (GhostRiderChainWear.moveTicks(n.animId) > 0) {
				n.animId = GhostRiderState.ANIM_NONE;
			}
			if (midChange) { // v0.18.11: never left half changed -- he comes out of it in the form he was changing into
				n.formChangeAt = 0L;
				n.animId = GhostRiderState.ANIM_NONE;
			}
			save(player, n);
			reconcile(player);
		}
	}

	static void setAnim(ServerPlayer player, int animId) {
		GhostRiderState n = state(player).copy();
		n.animId = animId;
		n.animStart = player.level().getGameTime();
		save(player, n);
	}
}
