package com.projecthero.mod.adamwarlock;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.adamwarlock.data.AdamWarlockAttachments;
import com.projecthero.mod.adamwarlock.data.AdamWarlockState;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.power.PowerToggles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.2 Adam Warlock: the single server-side API of the power. Nothing else changes {@link AdamWarlockState}. The numbers are in
 * {@link AdamWarlockConfig}; the moves are {@link AdamWarlockMoves}' (routed by {@link AdamWarlockAbilityManager}), the flight
 * {@link AdamWarlockFlight}'s, the hits {@link AdamWarlockDamage}'s. See {@code docs/ADAM_WARLOCK_DESIGN.md}.
 *
 * <ul>
 *   <li><b>Passives</b>: 40 health, 60% off every hit, diamond-level armour (20 / 8), +12 melee, +20% speed, knockback resistance, regeneration; no hunger, no
 *   falls; immune to poison and wither (biological immortality) and to Nausea, Blindness and Darkness (psychic resistance).</li>
 *   <li><b>Cosmic Energy</b> (0..100) pays for the moves; refills on its own and from the hits he takes.</li>
 *   <li><b>Soul Strain</b> (0..100): the Soul Gem's toll. Strained at 50, the Magus stirs at 85, Soul Overload at 100.</li>
 *   <li><b>The cocoon</b>: Shift+V, the death save and the Birthing Pod all seal him in it (untouchable, unmoving).</li>
 * </ul>
 */
public final class AdamWarlock {
	public static final String KEY = "adam_warlock";

	private static final ResourceLocation HEALTH_ID = PowerToggles.id("adam_warlock_health");
	private static final ResourceLocation ATTACK_ID = com.projecthero.mod.combat.MeleeBonus.register(PowerToggles.id("adam_warlock_attack"));
	private static final ResourceLocation SPEED_ID = PowerToggles.id("adam_warlock_speed");
	private static final ResourceLocation KNOCKBACK_ID = PowerToggles.id("adam_warlock_knockback");
	/** v0.18.7: diamond-level armour from the power itself (nothing worn). */
	private static final ResourceLocation ARMOR_ID = PowerToggles.id("adam_warlock_armor");
	private static final ResourceLocation TOUGHNESS_ID = PowerToggles.id("adam_warlock_toughness");
	private static final ResourceLocation COCOON_SPEED_ID = PowerToggles.id("adam_warlock_cocoon_speed");
	private static final ResourceLocation COCOON_JUMP_ID = PowerToggles.id("adam_warlock_cocoon_jump");

	/** Cosmic gold (the blasts, the HUD meter, the cocoon). */
	public static final int GOLD = 0xFFC93A;
	public static final int GOLD_PALE = 0xFFE9A0;
	/** The Soul Gem's green. */
	public static final int SOUL = 0x3CE36A;
	/** The suit's crimson. */
	public static final int CRIMSON = 0xB01E2E;
	/** The Magus' purple (high strain). */
	public static final int MAGUS = 0x8A3CD8;
	/** Telepathy's pink. */
	public static final int PSYCHIC = 0xE070E0;

	private static final Map<UUID, Long> LAST_MESSAGE = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_TICK = new ConcurrentHashMap<>();

	private AdamWarlock() {
	}

	public static void clearSessionState() {
		LAST_MESSAGE.clear();
		LAST_TICK.clear();
		AdamWarlockAbilityManager.clearSessionState();
		AdamWarlockMoves.clearSessionState();
		AdamWarlockFlight.clearSessionState();
	}

	static void forget(UUID id) {
		LAST_MESSAGE.remove(id);
		LAST_TICK.remove(id);
		AdamWarlockAbilityManager.forget(id);
		AdamWarlockMoves.forget(id);
		AdamWarlockFlight.forget(id);
	}

	// ---------------------------------------------------------------- state (client and server)

	public static AdamWarlockState state(ServerPlayer player) {
		return player.getAttachedOrCreate(AdamWarlockAttachments.STATE);
	}

	static void save(ServerPlayer player, AdamWarlockState state) {
		player.setAttached(AdamWarlockAttachments.STATE, state);
	}

	public static AdamWarlockState peek(Player player) {
		return player.getAttachedOrElse(AdamWarlockAttachments.STATE, null);
	}

	public static boolean hasPower(Player player) {
		AdamWarlockState s = peek(player);
		return s != null && s.hasPower;
	}

	static long now(Player player) {
		return player.level().getGameTime();
	}

	public static boolean isFlying(Player player) {
		AdamWarlockState s = peek(player);
		return s != null && s.hasPower && s.flying;
	}

	public static float energy(Player player) {
		AdamWarlockState s = peek(player);
		return s == null ? 0f : s.energy;
	}

	public static float strain(Player player) {
		AdamWarlockState s = peek(player);
		return s == null ? 0f : s.strain;
	}

	/** Shift+R held: the Soul Gem Beam. Client-safe. */
	public static boolean beaming(Player player) {
		AdamWarlockState s = peek(player);
		return s != null && s.hasPower && s.beam;
	}

	/** Shift+Z: Soul Gem Judgement channelling. Client-safe. */
	public static boolean judging(Player player) {
		AdamWarlockState s = peek(player);
		return s != null && s.hasPower && s.judgeStart > 0L;
	}

	public static int judgeAge(Player player) {
		AdamWarlockState s = peek(player);
		return s == null || !s.hasPower || s.judgeStart <= 0L ? -1 : (int) Math.max(0L, now(player) - s.judgeStart);
	}

	/** Sealed in the golden cocoon right now. Client-safe. */
	public static boolean cocooned(Player player) {
		AdamWarlockState s = peek(player);
		return s != null && s.cocoonKind != AdamWarlockState.COCOON_NONE && s.cocoonUntil > now(player);
	}

	/** 0..1 through the cocoon (0 = just closed), or -1 when there is none. Client-safe. */
	public static float cocoonProgress(Player player, float partial) {
		AdamWarlockState s = peek(player);
		if (s == null || s.cocoonKind == AdamWarlockState.COCOON_NONE || s.cocoonUntil <= now(player)) {
			return -1f;
		}
		float len = Math.max(1f, s.cocoonUntil - s.cocoonStart);
		return Math.max(0f, Math.min(1f, (now(player) - s.cocoonStart + partial) / len));
	}

	/** The death save is ready. Client-safe. */
	public static int rebirthRemaining(Player player) {
		AdamWarlockState s = peek(player);
		return s == null ? 0 : (int) Math.max(0L, s.rebirthReadyAt - now(player));
	}

	public static boolean aware(Player player) {
		AdamWarlockState s = peek(player);
		return s != null && s.hasPower && s.awareUntil > now(player);
	}

	public static boolean soulLocked(Player player) {
		AdamWarlockState s = peek(player);
		return s != null && s.soulLockUntil > now(player);
	}

	public static boolean strained(Player player) {
		return hasPower(player) && strain(player) >= AdamWarlockConfig.STRAINED_AT;
	}

	/** The Magus stirs (85+ Soul Strain). Client-safe. */
	public static boolean magus(Player player) {
		return hasPower(player) && strain(player) >= AdamWarlockConfig.MAGUS_AT;
	}

	public static boolean portalOpen(Player player) {
		AdamWarlockState s = peek(player);
		return s != null && s.portal.size() == 7 && s.portalUntil > now(player);
	}

	public static int cooldownRemaining(Player player, String id) {
		AdamWarlockState s = peek(player);
		if (s == null) {
			return 0;
		}
		Long ready = s.abilityReadyAt.get(id);
		return ready == null ? 0 : (int) Math.max(0L, ready - now(player));
	}

	public static void startCooldown(ServerPlayer player, String id, int ticks) {
		AdamWarlockState n = state(player).copy();
		n.abilityReadyAt.put(id, now(player) + ticks);
		save(player, n);
	}

	public static void clearCooldowns(ServerPlayer player) {
		AdamWarlockState n = state(player).copy();
		n.abilityReadyAt.clear();
		n.rebirthReadyAt = 0L;
		n.soulLockUntil = 0L;
		save(player, n);
	}

	static void say(ServerPlayer player, String key, ChatFormatting colour, Object... args) {
		long now = now(player);
		Long last = LAST_MESSAGE.get(player.getUUID());
		if (last != null && now - last < 10 && now >= last) {
			return;
		}
		LAST_MESSAGE.put(player.getUUID(), now);
		player.displayClientMessage(Component.translatable(key, args).withStyle(colour), true);
	}

	static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
	}

	/** v0.18.7: the four golds a portal pair can take (both ends always the same, picked by the caster). */
	private static final int[] PORTAL_COLOURS = { 0xFFC93A, 0xFF9E2C, 0xFFB08A, 0xFFE27A };

	public static int portalColour(java.util.UUID owner) {
		return PORTAL_COLOURS[Math.floorMod(owner.hashCode(), PORTAL_COLOURS.length)];
	}

	/** v0.18.7: tell every player watching {@code p} (and {@code p}) to draw an effect ({@code AdamWarlockFxPayload}). */
	public static void fx(ServerPlayer p, int kind, Vec3 from, Vec3 to, int colour) {
		var payload = new com.projecthero.mod.adamwarlock.network.AdamWarlockFxPayload(kind, from, to, colour);
		java.util.Set<ServerPlayer> to2 = new java.util.HashSet<>(net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(p));
		to2.add(p);
		for (ServerPlayer sp : to2) {
			if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(sp, com.projecthero.mod.adamwarlock.network.AdamWarlockFxPayload.TYPE)) {
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(sp, payload);
			}
		}
	}

	public static DustParticleOptions dust(int rgb, float size) {
		return new DustParticleOptions(new Vector3f(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f), size);
	}

	/** The Soul Gem on his brow, a little in front of the face. */
	public static Vec3 gemPos(Player player) {
		return player.getEyePosition().add(0, 0.2, 0).add(player.getViewVector(1f).scale(0.3));
	}

	/** His right hand, reaching out (the blasts leave it). */
	public static Vec3 handPos(Player player) {
		Vec3 look = player.getViewVector(1f);
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : right.normalize();
		return player.getEyePosition().add(0, -0.35, 0).add(right.scale(0.35)).add(look.scale(0.6));
	}

	// ---------------------------------------------------------------- Cosmic Energy

	/** Spends energy if there is enough ("Not enough Cosmic Energy" otherwise). Creative never pays. */
	public static boolean spend(ServerPlayer player, float amount) {
		AdamWarlockState s = state(player);
		if (!s.hasPower) {
			return false;
		}
		if (player.getAbilities().instabuild || amount <= 0f) {
			return true;
		}
		if (s.energy + 1.0e-3f < amount) {
			say(player, "message.projecthero.adam_warlock.no_energy", ChatFormatting.GRAY);
			return false;
		}
		AdamWarlockState n = s.copy();
		n.energy = Math.max(0f, s.energy - amount);
		save(player, n);
		return true;
	}

	public static boolean hasEnergy(ServerPlayer player, float amount) {
		return player.getAbilities().instabuild || state(player).energy + 1.0e-3f >= amount;
	}

	/** Drains {@code perSecond / 20} in place. False when it ran dry. Creative never pays. */
	static boolean drain(ServerPlayer player, float perSecond) {
		if (player.getAbilities().instabuild) {
			return true;
		}
		AdamWarlockState s = state(player);
		s.energy = Math.max(0f, s.energy - perSecond / 20f);
		return s.energy > 0f;
	}

	/** Cosmic energy absorbed (in place, re-sent with the bar). */
	public static void absorb(ServerPlayer player, float amount) {
		AdamWarlockState s = state(player);
		if (s.hasPower && amount > 0f) {
			s.energy = Math.min(AdamWarlockConfig.ENERGY_MAX, s.energy + amount * energyMult(player));
		}
	}

	/** v0.18.7: every Cosmic Energy refill (the passive refill, hits taken, Soul Siphon, soul kills) x1.3 in the full armour set. */
	public static float energyMult(Player player) {
		return com.projecthero.mod.adamwarlock.item.AdamWarlockSuitItem.fullSet(player) ? AdamWarlockConfig.SUIT_ENERGY_MULT : 1f;
	}

	public static void setEnergy(ServerPlayer player, float value) {
		AdamWarlockState n = state(player).copy();
		n.energy = Math.max(0f, Math.min(AdamWarlockConfig.ENERGY_MAX, value));
		save(player, n);
	}

	// ---------------------------------------------------------------- Soul Strain

	/**
	 * The Soul Gem takes its toll: {@code amount} more strain (saved). Reaching 100 is a Soul Overload: 8 health lost (never below 1),
	 * the Soul Gem moves locked for 15 s, strain back to 60. Creative never strains. True if it overloaded.
	 */
	public static boolean addStrain(ServerPlayer player, float amount) {
		AdamWarlockState s = state(player);
		if (!s.hasPower || player.getAbilities().instabuild) {
			return false;
		}
		AdamWarlockState n = s.copy();
		n.lastSoulAt = now(player);
		n.strain = Math.min(AdamWarlockConfig.STRAIN_MAX, s.strain + Math.max(0f, amount));
		boolean overload = n.strain >= AdamWarlockConfig.STRAIN_MAX - 1.0e-3f;
		if (overload) {
			n.strain = AdamWarlockConfig.OVERLOAD_RESET;
			n.soulLockUntil = now(player) + AdamWarlockConfig.OVERLOAD_LOCK;
			n.beam = false;
		}
		save(player, n);
		if (overload) {
			lose(player, AdamWarlockConfig.OVERLOAD_DAMAGE);
			ServerLevel level = (ServerLevel) player.level();
			Vec3 c = gemPos(player);
			level.sendParticles(dust(MAGUS, 1.6f), c.x, c.y, c.z, 40, 0.5, 0.5, 0.5, 0.0);
			level.sendParticles(dust(SOUL, 1.2f), c.x, c.y, c.z, 20, 0.4, 0.4, 0.4, 0.0);
			sound(level, c, SoundEvents.WITHER_HURT, 0.5f, 0.6f);
			player.displayClientMessage(Component.translatable("message.projecthero.adam_warlock.overload").withStyle(ChatFormatting.DARK_PURPLE), true);
		}
		return overload;
	}

	public static void setStrain(ServerPlayer player, float value) {
		AdamWarlockState n = state(player).copy();
		n.strain = Math.max(0f, Math.min(AdamWarlockConfig.STRAIN_MAX, value));
		save(player, n);
	}

	/** Health taken straight off (the Soul Gem's toll), never below 1. */
	static void lose(ServerPlayer player, float amount) {
		if (player.getAbilities().instabuild) {
			return;
		}
		player.setHealth(Math.max(1f, player.getHealth() - amount));
	}

	// ---------------------------------------------------------------- hits

	/** One of his moves hits {@code target} (his own damage: squad rules and boss threat see him). Capped at 60. */
	public static boolean hit(ServerPlayer player, LivingEntity target, float amount) {
		return hit(player, target, amount, player.damageSources().playerAttack(player));
	}

	public static boolean hit(ServerPlayer player, LivingEntity target, float amount, DamageSource source) {
		if (target == null || target == player || !target.isAlive() || !HeroTargets.canHarm(player, target)) {
			return false;
		}
		float before = target.getHealth();
		boolean landed = com.projecthero.mod.hero.power.AbilityHelpers.hurtBurst(player, target, source,
				Math.min(AdamWarlockConfig.MAX_HIT, amount));
		return landed || target.getHealth() < before;
	}

	/** A Soul Gem hit: armour-ignoring (magic), and a kill feeds the bar. Returns the health it took. */
	public static float soulHit(ServerPlayer player, LivingEntity target, float amount) {
		float before = target.getHealth();
		if (!hit(player, target, amount, player.damageSources().indirectMagic(player, player))) {
			return 0f;
		}
		float dealt = Math.max(0f, before - Math.max(0f, target.getHealth()));
		if (!target.isAlive() || target.getHealth() <= 0f) {
			absorb(player, AdamWarlockConfig.SOUL_KILL_ENERGY);
			ServerLevel level = (ServerLevel) player.level();
			Vec3 c = target.position().add(0, target.getBbHeight() * 0.5, 0);
			level.sendParticles(dust(SOUL, 1.4f), c.x, c.y, c.z, 16, 0.3, 0.5, 0.3, 0.0);
			level.sendParticles(ParticleTypes.SOUL, c.x, c.y, c.z, 6, 0.2, 0.4, 0.2, 0.03);
		}
		return dealt;
	}

	static boolean isBoss(LivingEntity e) {
		return e.getMaxHealth() >= 150f || com.projecthero.mod.titanshifter.TitanCombat.isBoss(e);
	}

	// ---------------------------------------------------------------- the power

	/** The Birthing Pod, the command. False if he already is Adam Warlock (or someone else is, unique powers). */
	public static boolean grant(ServerPlayer player) {
		AdamWarlockState old = state(player);
		if (old.hasPower || com.projecthero.mod.hero.ReleaseGate.hidesHero(KEY)) { // v0.18.2: ReleaseGate
			return false;
		}
		if (com.projecthero.mod.hero.UniquePowers.refuse(player, KEY)) {
			return false;
		}
		HeroTiers.claimPrimary(player, KEY);
		AdamWarlockState s = new AdamWarlockState();
		s.hasPower = true;
		s.energy = AdamWarlockConfig.ENERGY_MAX;
		save(player, s);
		reconcile(player);
		player.setHealth(player.getMaxHealth());
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.0, 0);
		sound(level, c, SoundEvents.BEACON_ACTIVATE, 0.5f, 1.0f);
		sound(level, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 0.7f);
		level.sendParticles(dust(GOLD, 1.5f), c.x, c.y, c.z, 50, 0.5, 0.9, 0.5, 0.0);
		level.sendParticles(dust(SOUL, 1.2f), c.x, c.y + 0.7, c.z, 16, 0.2, 0.2, 0.2, 0.0);
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
				Component.translatable("message.projecthero.adam_warlock.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
				Component.translatable("message.projecthero.adam_warlock.subtitle").withStyle(ChatFormatting.YELLOW)));
		player.displayClientMessage(Component.translatable("message.projecthero.adam_warlock.acquired").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
		player.displayClientMessage(Component.translatable("message.projecthero.adam_warlock.acquired_hint").withStyle(ChatFormatting.GRAY), false);
		return true;
	}

	public static void revoke(ServerPlayer player) {
		clearTransient(player);
		save(player, new AdamWarlockState());
		reconcile(player);
		forget(player.getUUID());
	}

	/** Death, a new world, leaving: the flight, the beam, the Judgement, the portals and the cocoon end. */
	public static void clearTransient(ServerPlayer player) {
		AdamWarlockState s = peek(player);
		if (s == null || !s.hasPower) {
			return;
		}
		AdamWarlockMoves.endAll(player);
		AdamWarlockFlight.stop(player);
		AdamWarlockState n = state(player).copy();
		n.flying = false;
		n.beam = false;
		n.judgeStart = 0L;
		n.portal = new java.util.ArrayList<>();
		n.portalUntil = 0L;
		n.cocoonKind = AdamWarlockState.COCOON_NONE;
		n.cocoonStart = 0L;
		n.cocoonUntil = 0L;
		save(player, n);
		AdamWarlockMoves.forget(player.getUUID());
		reconcile(player);
	}

	public static void onPlayerJoin(ServerPlayer player) {
		if (hasPower(player)) {
			clearTransient(player);
		}
	}

	/** A real death (the cocoon was on cooldown): the bar comes back full and the strain is gone. Cooldowns stay. */
	public static void onPlayerRespawn(ServerPlayer player) {
		if (!hasPower(player)) {
			return;
		}
		clearTransient(player);
		AdamWarlockState n = state(player).copy();
		n.energy = AdamWarlockConfig.ENERGY_MAX;
		n.strain = 0f;
		save(player, n);
		reconcile(player);
	}

	// ---------------------------------------------------------------- the cocoon

	/**
	 * Seals him in the golden cocoon for {@code ticks} ({@code kind}: {@link AdamWarlockState#COCOON_MANUAL} / REBIRTH / BIRTH).
	 * The flight, the beam and the Judgement end; he can't move or act and nothing hurts him until it opens.
	 */
	public static void startCocoon(ServerPlayer player, int kind, int ticks) {
		AdamWarlockMoves.endForCocoon(player);
		AdamWarlockFlight.stop(player);
		AdamWarlockState n = state(player).copy();
		n.cocoonKind = kind;
		n.cocoonStart = now(player);
		n.cocoonUntil = now(player) + ticks;
		n.beam = false;
		n.judgeStart = 0L;
		n.flying = false;
		if (kind == AdamWarlockState.COCOON_REBIRTH) {
			n.strain = 0f;
			n.rebirthReadyAt = now(player) + AdamWarlockConfig.REBIRTH_COOLDOWN;
		} else if (kind == AdamWarlockState.COCOON_MANUAL) {
			n.strain = Math.max(0f, n.strain - AdamWarlockConfig.COCOON_STRAIN_CLEAR);
		}
		save(player, n);
		cleanse(player);
		reconcile(player);
		player.setDeltaMovement(0, Math.min(0, player.getDeltaMovement().y), 0);
		player.hurtMarked = true;
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.0, 0);
		level.sendParticles(dust(GOLD, 1.8f), c.x, c.y, c.z, 60, 0.6, 1.0, 0.6, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 16, 0.4, 0.8, 0.4, 0.04);
		sound(level, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.9f, 0.6f);
		sound(level, c, SoundEvents.BEACON_POWER_SELECT, 0.5f, 0.6f);
	}

	/** Every harmful effect comes off. */
	static void cleanse(ServerPlayer player) {
		for (var effect : new java.util.ArrayList<>(player.getActiveEffects())) {
			if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
				player.removeEffect(effect.getEffect());
			}
		}
		player.clearFire();
	}

	/** Each cocoon tick: healing, the glow, and opening when the time is up. Public for the tests. */
	public static void tickCocoon(ServerPlayer player) {
		AdamWarlockState s = state(player);
		if (s.cocoonKind == AdamWarlockState.COCOON_NONE) {
			return;
		}
		long now = now(player);
		long len = Math.max(1L, s.cocoonUntil - s.cocoonStart);
		if (s.cocoonKind == AdamWarlockState.COCOON_REBIRTH) {
			player.heal(player.getMaxHealth() / len);
		} else if (s.cocoonKind == AdamWarlockState.COCOON_MANUAL) {
			player.heal(player.getMaxHealth() * AdamWarlockConfig.COCOON_HEAL_SHARE / len);
		}
		player.resetFallDistance();
		Vec3 m = player.getDeltaMovement();
		player.setDeltaMovement(0, Math.min(0, m.y), 0);
		ServerLevel level = (ServerLevel) player.level();
		if (player.tickCount % 4 == 0) {
			Vec3 c = player.position().add(0, 1.0, 0);
			level.sendParticles(dust(GOLD, 0.9f), c.x, c.y, c.z, 3, 0.55, 0.9, 0.55, 0.0);
		}
		if (player.tickCount % 30 == 0) {
			sound(level, player.position(), SoundEvents.BEACON_AMBIENT, 0.35f, 0.7f);
		}
		if (now >= s.cocoonUntil) {
			openCocoon(player);
		}
	}

	/** The cocoon bursts open (the death save: 12 to everything within 5). */
	public static void openCocoon(ServerPlayer player) {
		AdamWarlockState s = state(player);
		int kind = s.cocoonKind;
		if (kind == AdamWarlockState.COCOON_NONE) {
			return;
		}
		AdamWarlockState n = s.copy();
		n.cocoonKind = AdamWarlockState.COCOON_NONE;
		n.cocoonStart = 0L;
		n.cocoonUntil = 0L;
		save(player, n);
		reconcile(player);
		if (kind == AdamWarlockState.COCOON_REBIRTH) {
			player.setHealth(player.getMaxHealth());
		}
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.0, 0);
		level.sendParticles(dust(GOLD, 2.0f), c.x, c.y, c.z, 80, 0.8, 1.0, 0.8, 0.0);
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 30, 0.3, 0.6, 0.3, 0.15);
		sound(level, c, SoundEvents.AMETHYST_BLOCK_BREAK, 1.0f, 0.6f);
		sound(level, c, SoundEvents.BEACON_ACTIVATE, 0.6f, 1.4f);
		if (kind == AdamWarlockState.COCOON_REBIRTH) {
			for (LivingEntity e : com.projecthero.mod.hero.power.AbilityHelpers.enemiesAround(player, c, AdamWarlockConfig.REBIRTH_BURST_RADIUS)) {
				if (hit(player, e, AdamWarlockConfig.REBIRTH_BURST_DAMAGE)) {
					Vec3 away = e.position().subtract(player.position()).multiply(1, 0, 1);
					away = away.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : away.normalize();
					e.push(away.x * 1.0, 0.4, away.z * 1.0);
					e.hurtMarked = true;
				}
			}
			player.displayClientMessage(Component.translatable("message.projecthero.adam_warlock.reborn").withStyle(ChatFormatting.GOLD), true);
		}
	}

	/** The death save: a lethal hit seals him in the cocoon instead (if it's ready). True if it saved him. */
	public static boolean cheatDeath(ServerPlayer player, DamageSource source) {
		if (!hasPower(player) || cocooned(player)) {
			return cocooned(player);
		}
		if (rebirthRemaining(player) > 0) {
			return false;
		}
		player.setHealth(1f);
		startCocoon(player, AdamWarlockState.COCOON_REBIRTH, AdamWarlockConfig.REBIRTH_TICKS);
		player.displayClientMessage(Component.translatable("message.projecthero.adam_warlock.cocoon_saved").withStyle(ChatFormatting.GOLD), true);
		return true;
	}

	// ---------------------------------------------------------------- stats

	public static void reconcile(ServerPlayer player) {
		AdamWarlockState s = peek(player);
		if (s == null || !s.hasPower) {
			PowerToggles.clearModifier(player, Attributes.MAX_HEALTH, HEALTH_ID);
			PowerToggles.clearModifier(player, Attributes.ATTACK_DAMAGE, ATTACK_ID);
			PowerToggles.clearModifier(player, Attributes.MOVEMENT_SPEED, SPEED_ID);
			PowerToggles.clearModifier(player, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_ID);
			PowerToggles.clearModifier(player, Attributes.ARMOR, ARMOR_ID);
			PowerToggles.clearModifier(player, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_ID);
			PowerToggles.clearModifier(player, Attributes.MOVEMENT_SPEED, COCOON_SPEED_ID);
			PowerToggles.clearModifier(player, Attributes.JUMP_STRENGTH, COCOON_JUMP_ID);
			if (player.getHealth() > player.getMaxHealth()) {
				player.setHealth(player.getMaxHealth());
			}
			return;
		}
		PowerToggles.modifier(player, Attributes.MAX_HEALTH, HEALTH_ID, AdamWarlockConfig.HEALTH_BONUS, AttributeModifier.Operation.ADD_VALUE);
		PowerToggles.modifier(player, Attributes.ATTACK_DAMAGE, ATTACK_ID, AdamWarlockConfig.MELEE_BONUS, AttributeModifier.Operation.ADD_VALUE);
		PowerToggles.modifier(player, Attributes.MOVEMENT_SPEED, SPEED_ID, AdamWarlockConfig.SPEED_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		PowerToggles.modifier(player, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_ID, AdamWarlockConfig.KNOCKBACK_RESIST,
				AttributeModifier.Operation.ADD_VALUE);
		PowerToggles.modifier(player, Attributes.ARMOR, ARMOR_ID, AdamWarlockConfig.ARMOR_BONUS, AttributeModifier.Operation.ADD_VALUE);
		PowerToggles.modifier(player, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_ID, AdamWarlockConfig.TOUGHNESS_BONUS, AttributeModifier.Operation.ADD_VALUE);
		boolean sealed = s.cocoonKind != AdamWarlockState.COCOON_NONE && s.cocoonUntil > now(player);
		if (sealed) {
			PowerToggles.modifier(player, Attributes.MOVEMENT_SPEED, COCOON_SPEED_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			PowerToggles.modifier(player, Attributes.JUMP_STRENGTH, COCOON_JUMP_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		} else {
			PowerToggles.clearModifier(player, Attributes.MOVEMENT_SPEED, COCOON_SPEED_ID);
			PowerToggles.clearModifier(player, Attributes.JUMP_STRENGTH, COCOON_JUMP_ID);
		}
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	// ---------------------------------------------------------------- tick

	public static void tick(ServerPlayer player) {
		AdamWarlockState s = player.getAttachedOrElse(AdamWarlockAttachments.STATE, null);
		if (s == null || !s.hasPower) {
			return;
		}
		long now = now(player);
		Long prev = LAST_TICK.put(player.getUUID(), now);
		if (prev != null && prev == now) {
			return;
		}
		tickBars(player, s, now);
		tickBody(player);
		tickStrain(player, now);
		tickCocoon(player);
		if (player.tickCount % 20 == 0) {
			reconcile(player);
		}
		AdamWarlockFlight.tick(player);
		AdamWarlockMoves.tick(player);
		if (now % AdamWarlockConfig.SYNC_INTERVAL == 0) {
			save(player, state(player).copy());
		}
	}

	/** Cosmic Energy refills (half while Strained, none while the beam drains it); Soul Strain falls once the gem has rested. */
	public static void tickBars(ServerPlayer player, AdamWarlockState s, long now) {
		if (!s.beam) {
			float regen = AdamWarlockConfig.ENERGY_REGEN * (s.strain >= AdamWarlockConfig.STRAINED_AT ? 0.5f : 1f) * energyMult(player);
			s.energy = Math.min(AdamWarlockConfig.ENERGY_MAX, s.energy + regen / 20f);
		}
		if (s.strain > 0f && now - s.lastSoulAt >= AdamWarlockConfig.STRAIN_DECAY_DELAY && !s.beam && s.judgeStart <= 0L) {
			s.strain = Math.max(0f, s.strain - AdamWarlockConfig.STRAIN_DECAY / 20f);
		}
	}

	/** The perfect body: no hunger, no falls, regeneration, immune to poison / wither and to the mind-clouding effects. */
	public static void tickBody(ServerPlayer player) {
		player.getFoodData().setExhaustion(0f);
		player.resetFallDistance();
		if (player.tickCount % AdamWarlockConfig.REGEN_INTERVAL == 0 && player.isAlive() && player.getHealth() < player.getMaxHealth()
				&& !magus(player)) {
			player.heal(1f);
		}
		for (var effect : new net.minecraft.core.Holder[] { MobEffects.POISON, MobEffects.WITHER, MobEffects.CONFUSION, MobEffects.BLINDNESS,
				MobEffects.DARKNESS }) {
			@SuppressWarnings("unchecked")
			net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> h = effect;
			if (player.hasEffect(h)) {
				player.removeEffect(h);
			}
		}
	}

	/** The Magus stirs at 85+: 1 health a second (never below 1) and Weakness. */
	public static void tickStrain(ServerPlayer player, long now) {
		if (!magus(player) || player.getAbilities().instabuild) {
			return;
		}
		if (now % 20 == 0) {
			lose(player, AdamWarlockConfig.MAGUS_DRAIN);
			player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, false, false, true));
			ServerLevel level = (ServerLevel) player.level();
			Vec3 c = player.position().add(0, 1.2, 0);
			for (ServerPlayer viewer : level.players()) { // others only: up close they would block his own first-person view
				if (viewer != player) {
					level.sendParticles(viewer, dust(MAGUS, 1.0f), false, c.x, c.y, c.z, 6, 0.35, 0.6, 0.35, 0.0);
				}
			}
		}
	}
}
