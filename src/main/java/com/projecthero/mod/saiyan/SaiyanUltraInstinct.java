package com.projecthero.mod.saiyan;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.saiyan.data.SaiyanState;
import com.projecthero.mod.saiyan.kit.SaiyanKit;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ultra Instinct's own rules (the form itself is one of {@link SaiyanForms}').
 * <ul>
 *   <li><b>The secret trial</b>, once Super Saiyan Blue is unlocked: in a fight with a <i>stronger foe</i> (a boss, or 1.5x the
 *   Saiyan's max health), stay at or below {@link #LOW_HEALTH_SHARE} of max health for {@link #UNLOCK_TICKS} and take at least
 *   {@link #UNLOCK_HITS} hits there without dying. Healing above {@link #RESET_HEALTH_SHARE}, the fight ending or dying starts it
 *   over. The Guidebook only hints at it. A save that found it before v0.18.2 keeps it.</li>
 *   <li><b>The auto-dodge</b>: {@link #DODGE_SIGN} of melee swings and projectiles in -Sign-, {@link #DODGE_MASTERED} in Mastered,
 *   at most one every {@link #DODGE_GAP} ticks, leaving an afterimage. Mastered answers each with a punch. 100 dodges in -Sign-
 *   unlock Mastered.</li>
 * </ul>
 */
public final class SaiyanUltraInstinct {
	public static final float LOW_HEALTH_SHARE = 0.25f;
	public static final float RESET_HEALTH_SHARE = 0.40f;
	public static final int UNLOCK_TICKS = 200;
	public static final int UNLOCK_HITS = 5;

	public static final float DODGE_SIGN = 0.40f;
	public static final float DODGE_MASTERED = 0.70f;
	public static final int DODGE_GAP = 6;
	public static final double DODGE_STEP = 1.6;
	public static final double COUNTER_RANGE = 5.0;
	/** The afterimage colour. */
	public static final int SILVER = 0xE8F0FF;

	/** The trial: {ticks low in a hard fight, hits taken there}. */
	private static final Map<UUID, int[]> PROGRESS = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_DODGE = new ConcurrentHashMap<>();
	/** Tests: a fixed roll (0..1) instead of the random one; null = random. */
	private static Float forcedRoll;

	private SaiyanUltraInstinct() {
	}

	static void clearSessionState() {
		PROGRESS.clear();
		LAST_DODGE.clear();
		forcedRoll = null;
	}

	static void forget(UUID id) {
		PROGRESS.remove(id);
		LAST_DODGE.remove(id);
	}

	/** Test hook: every dodge roll returns {@code roll} (null for random again). */
	public static void forceRoll(Float roll) {
		forcedRoll = roll;
	}

	/** The trial so far, for the tests: {ticks, hits}. */
	public static int[] progress(Player p) {
		int[] v = PROGRESS.get(p.getUUID());
		return v == null ? new int[2] : v.clone();
	}

	/** The chance to sidestep a hit in the current form. */
	public static float dodgeChance(Player p) {
		return switch (Saiyan.form(p)) {
			case UI_SIGN -> DODGE_SIGN;
			case MASTERED_UI -> DODGE_MASTERED;
			default -> 0f;
		};
	}

	// ---------------------------------------------------------------- the trial

	/** It only runs once Blue is unlocked and until it is passed. */
	private static boolean trialOpen(Player p) {
		return SaiyanForms.has(p, SaiyanForms.SSB) && !SaiyanForms.has(p, SaiyanForms.UI);
	}

	static void tick(ServerPlayer p) {
		float share = p.getHealth() / p.getMaxHealth();
		if (!trialOpen(p) || !Saiyan.strongFoe(p) || share > RESET_HEALTH_SHARE) {
			PROGRESS.remove(p.getUUID());
			return;
		}
		if (share <= LOW_HEALTH_SHARE) {
			int[] pr = PROGRESS.computeIfAbsent(p.getUUID(), k -> new int[2]);
			if (++pr[0] >= UNLOCK_TICKS && pr[1] >= UNLOCK_HITS) {
				PROGRESS.remove(p.getUUID());
				SaiyanForms.unlock(p, SaiyanForms.UI, SaiyanForm.UI_SIGN);
			}
		}
	}

	/** Took a hit and lived. */
	static void onHurt(ServerPlayer p) {
		if (trialOpen(p) && Saiyan.strongFoe(p) && p.getHealth() <= p.getMaxHealth() * LOW_HEALTH_SHARE) {
			PROGRESS.computeIfAbsent(p.getUUID(), k -> new int[2])[1]++;
		}
	}

	// ---------------------------------------------------------------- the auto-dodge

	/** A melee swing or a projectile -- what the body can sidestep. Explosions, fire, falls, magic and the like can't be. */
	public static boolean dodgeable(DamageSource source, Entity victim) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.IS_FIRE)
				|| source.is(DamageTypeTags.IS_FALL)) {
			return false;
		}
		Entity direct = source.getDirectEntity();
		if (direct instanceof Projectile) {
			return true;
		}
		return direct instanceof LivingEntity && direct != victim && direct == source.getEntity();
	}

	/**
	 * From {@code SaiyanDamage.allowDamage}: true if the hit is sidestepped (cancelled). The Saiyan steps {@link #DODGE_STEP}
	 * blocks to a free side of the attack's line, leaving an afterimage; in the middle of a rooted move the body only sways.
	 */
	public static boolean tryDodge(ServerPlayer p, DamageSource source) {
		float chance = dodgeChance(p);
		if (chance <= 0f || !p.isAlive() || !dodgeable(source, p)) {
			return false;
		}
		long now = p.level().getGameTime();
		Long last = LAST_DODGE.get(p.getUUID());
		if (last != null && now - last < DODGE_GAP && now >= last || (forcedRoll != null ? forcedRoll : p.getRandom().nextFloat()) >= chance) {
			return false;
		}
		LAST_DODGE.put(p.getUUID(), now);
		Vec3 from = p.position();
		Vec3 to = SaiyanKit.busy(p) || Saiyan.charging(p) ? null : sidestep(p, source);
		if (to != null) {
			p.teleportTo(to.x, to.y, to.z);
			p.resetFallDistance();
		}
		SaiyanKit.ghost(p, from, to != null ? to : from, SILVER);
		ServerLevel level = p.serverLevel();
		level.playSound(null, from.x, from.y + 1.0, from.z, SaiyanSounds.UI_DODGE, SoundSource.PLAYERS, 0.5f, 1.0f + p.getRandom().nextFloat() * 0.1f);
		level.sendParticles(ParticleTypes.END_ROD, from.x, from.y + 1.0, from.z, 6, 0.25, 0.5, 0.25, 0.02);
		if (source.getDirectEntity() instanceof Projectile proj) {
			proj.discard();
		}
		if (Saiyan.form(p) == SaiyanForm.MASTERED_UI) {
			if (source.getEntity() instanceof LivingEntity foe && foe.distanceTo(p) <= COUNTER_RANGE + foe.getBbWidth() * 0.5) {
				SaiyanKit.counter(p, foe);
			}
		} else {
			SaiyanState s = Saiyan.state(p);
			if (!s.has(SaiyanForms.MUI) && s.progress.merge(SaiyanForms.DODGES, 1L, Long::sum) >= SaiyanConfig.MASTERED_DODGES) {
				SaiyanForms.unlock(p, SaiyanForms.MUI, SaiyanForm.MASTERED_UI);
			}
		}
		return true;
	}

	/** Where the sidestep lands: perpendicular to the attack's line, the free side (left or right at random first), or null. */
	static Vec3 sidestep(ServerPlayer p, DamageSource source) {
		Vec3 line;
		Entity direct = source.getDirectEntity();
		if (direct instanceof Projectile proj && proj.getDeltaMovement().lengthSqr() > 1.0e-4) {
			line = proj.getDeltaMovement();
		} else if (direct != null) {
			line = p.position().subtract(direct.position());
		} else {
			line = p.getLookAngle();
		}
		line = new Vec3(line.x, 0, line.z);
		if (line.lengthSqr() < 1.0e-6) {
			line = new Vec3(0, 0, 1);
		}
		line = line.normalize();
		Vec3 side = new Vec3(-line.z, 0, line.x);
		int first = p.getRandom().nextBoolean() ? 1 : -1;
		for (double step : new double[] { DODGE_STEP, DODGE_STEP * 0.6 }) {
			for (int k : new int[] { first, -first }) {
				Vec3 at = p.position().add(side.scale(step * k));
				AABB box = p.getBoundingBox().move(at.subtract(p.position()));
				if (p.level().noCollision(p, box) && !p.level().getBlockState(net.minecraft.core.BlockPos.containing(at).below()).isAir()
						|| p.level().noCollision(p, box) && !p.onGround()) {
					return at;
				}
			}
		}
		return null;
	}
}
