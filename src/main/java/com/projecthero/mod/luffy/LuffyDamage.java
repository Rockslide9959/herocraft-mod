package com.projecthero.mod.luffy;

import com.projecthero.mod.combat.HeroToughness;
import com.projecthero.mod.luffy.LuffyMoves.Kind;
import com.projecthero.mod.luffy.LuffyMoves.Move;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Luffy: the rubber body's hits taken.
 * <ul>
 *   <li>{@link #allowDamage}: no fall damage (he bounces), no lightning, arrows and bullets bounce off, the dodges, Observation
 *   Haki's dodge, Tankman's Absorb, and the Gear 4 near-death that awakens Gear 5.</li>
 *   <li>{@link #takenFactor}: A tier, 60% less damage (Gear 5 70%), registered with {@link HeroToughness} so the hit is cut once and
 *   re-issued; sharp weapons count the same, armour still applies.</li>
 * </ul>
 * Underwater none of it works: the sea takes the fruit's power.
 */
public final class LuffyDamage {
	private LuffyDamage() {
	}

	public static void initialize() {
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(LuffyDamage::allowDamage);
		// v0.18.7 A tier (user): 60% less damage, Gear 5 70% (the "lower S tier"); one combined cut a hit through HeroToughness
		HeroToughness.registerTier(Luffy.KEY, p -> takenFactor(p));
	}

	/**
	 * The share of a hit the rubber body takes now: 0.4 (A tier), 0.3 in Gear 5, times Tankman's 0.7 and the Balloon's 0.5 / Brace's 0.6
	 * stances -- all one factor, one re-issued hit, never below the S tier's 0.2. 1 (no cut) underwater or without the power.
	 */
	public static float takenFactor(Player p) {
		if (!Luffy.hasPower(p) || Luffy.submerged(p)) {
			return 1f;
		}
		LuffyGear g = Luffy.gear(p);
		float k = g == LuffyGear.GEAR5 ? HeroToughness.LOWER_S_FACTOR : HeroToughness.A_TIER_FACTOR;
		if (g == LuffyGear.TANKMAN) {
			k *= 1f - LuffyConfig.TANK_CUT;
		}
		Move guard = Luffy.guard(p);
		if (guard != null) {
			if (guard.kind() == Kind.GUARD) {
				k *= 0.5f;
			} else if (guard.kind() == Kind.BRACE) {
				k *= 0.6f;
			}
		}
		return Math.max(HeroToughness.DAMAGE_TAKEN_FACTOR, k);
	}

	/** The Guidebook / I page number for a Gear: "60" or "70" (% less), before the stances. */
	public static int lessPercent(LuffyGear g) {
		return Math.round((1f - (g == LuffyGear.GEAR5 ? HeroToughness.LOWER_S_FACTOR : HeroToughness.A_TIER_FACTOR)) * 100f);
	}

	/** A move's launch: the fall is a bounce (rubber never takes fall damage anyway; this only clears the count). */
	static void noFallFor(ServerPlayer p, int ticks) {
		p.resetFallDistance();
	}

	/** Swords, axes and tridents cut rubber. */
	public static boolean sharp(DamageSource source) {
		if (source.getDirectEntity() instanceof ThrownTrident) {
			return true;
		}
		if (source.getDirectEntity() instanceof LivingEntity attacker && source.getDirectEntity() == source.getEntity()) {
			ItemStack w = attacker.getMainHandItem();
			return w.is(ItemTags.SWORDS) || w.is(ItemTags.AXES);
		}
		return false;
	}

	/** Blunt: a punch, a bite, a club, an explosion, a falling block -- anything not sharp and not magic, fire or the like. */
	public static boolean blunt(DamageSource source) {
		if (sharp(source)) {
			return false;
		}
		return source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO) || source.is(DamageTypes.PLAYER_ATTACK)
				|| source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALLING_BLOCK) || source.is(DamageTypes.FALLING_ANVIL)
				|| source.is(DamageTypes.FALLING_STALACTITE) || source.is(DamageTypes.FLY_INTO_WALL) || source.is(DamageTypes.CRAMMING)
				|| source.is(DamageTypes.STING);
	}

	public static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (amount <= 0f || !(entity instanceof ServerPlayer p) || !Luffy.hasPower(p)) {
			return true;
		}
		if (HeroToughness.reissuing() || HeroToughness.bypasses(source)) {
			return true; // the cut hit coming back (already checked once), or /kill and the void
		}
		if (LuffyScenes.playing(p)) {
			return false; // the fruit's taste, the drums
		}
		if (Luffy.submerged(p)) {
			return true; // the sea: an ordinary body
		}
		// rubber: falls are bounces
		if (source.is(DamageTypeTags.IS_FALL)) {
			bounce(p);
			return false;
		}
		if (source.is(DamageTypeTags.IS_LIGHTNING)) {
			return false;
		}
		Move guard = Luffy.guard(p);
		if (guard != null && guard.kind() == Kind.DODGE && source.getEntity() != null) {
			dodgeFx(p);
			return false;
		}
		// arrows and bullets bounce off (a trident is sharp: it goes in)
		if (source.getDirectEntity() instanceof Projectile proj && !(proj instanceof ThrownTrident)
				&& (source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypes.ARROW) || source.is(DamageTypes.TRIDENT) || source.is(DamageTypes.MOB_PROJECTILE))) {
			LuffyKit.bounce(proj, p);
			return false;
		}
		LivingEntity attacker = source.getEntity() instanceof LivingEntity l && l != p ? l : null;
		if (attacker != null && Luffy.observation(p) && p.getRandom().nextFloat() < LuffyConfig.OBSERVATION_DODGE) {
			dodgeFx(p);
			return false;
		}
		if (guard != null && guard.kind() == Kind.ABSORB && attacker != null) {
			LuffyStateEdit.absorb(p, amount);
			ServerLevel level = p.serverLevel();
			level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1.2, p.getZ(), 6, 0.6, 0.6, 0.6, 0.02);
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0f, 0.5f);
			return false;
		}
		if (guard != null && guard.kind() == Kind.GUARD && attacker != null && blunt(source)) {
			// the Balloon throws a blow straight back
			com.projecthero.mod.hero.power.AbilityHelpers.knockbackFrom(attacker, p.position(), guard.knock());
		}
		// the awakening: the first near-death in Gear 4
		LuffyGear g = Luffy.gear(p);
		if (g.fourth && !Luffy.state(p).gear5 && p.getHealth() - amount * takenFactor(p) <= p.getMaxHealth() * LuffyConfig.AWAKEN_HEALTH) {
			if (LuffyScenes.awaken(p)) {
				return false;
			}
		}
		return true;
	}

	private static void bounce(ServerPlayer p) {
		float fell = p.fallDistance;
		p.resetFallDistance();
		if (fell > 4f && !p.isShiftKeyDown()) {
			p.setDeltaMovement(p.getDeltaMovement().x, Math.min(1.2, 0.25 + fell * 0.03), p.getDeltaMovement().z);
			p.hurtMarked = true;
			p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 1.0f, 0.7f);
		}
	}

	private static void dodgeFx(ServerPlayer p) {
		Vec3 c = p.position().add(0, 1, 0);
		p.serverLevel().sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 6, 0.3, 0.4, 0.3, 0.02);
		p.serverLevel().playSound(null, c.x, c.y, c.z, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.7f, 1.8f);
	}

	/** Small state edits from the damage path. */
	static final class LuffyStateEdit {
		static void absorb(ServerPlayer p, float amount) {
			Luffy.edit(p, n -> n.absorbed = Math.min(LuffyConfig.ABSORB_MAX, n.absorbed + amount));
			if (Luffy.state(p).absorbed >= LuffyConfig.ABSORB_MAX) {
				Luffy.say(p, "message.projecthero.luffy.absorb_full", ChatFormatting.GOLD);
			}
		}
	}
}
