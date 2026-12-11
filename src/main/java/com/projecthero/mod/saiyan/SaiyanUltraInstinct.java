package com.projecthero.mod.saiyan;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.saiyan.data.SaiyanState;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.squad.Squads;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ultra Instinct's own rules (the form itself is one of {@link SaiyanForms}').
 * <ul>
 *   <li><b>The secret trial</b>, once Super Saiyan Blue is unlocked: in a fight with a <i>stronger foe</i> (a boss, or 1.5x the
 *   Saiyan's max health), stay at or below {@link #LOW_HEALTH_SHARE} of max health for {@link #UNLOCK_TICKS} and take at least
 *   {@link #UNLOCK_HITS} hits there without dying. Healing above {@link #RESET_HEALTH_SHARE}, the fight ending or dying starts it
 *   over. The Guidebook only hints at it. A save that found it before v0.18.2 keeps it.</li>
 *   <li><b>The auto-dodge</b>: {@link #DODGE_SIGN} of melee swings and projectiles in -Sign-; {@link #DODGE_MASTERED} of everything a
 *   creature aims at them in Mastered, for {@link #DODGE_KI} Ki each (out of Ki is how Mastered loses) and with a punch back. Hits in the
 *   {@link #DODGE_GAP} ticks after a dodge are part of it. 500 dodges in -Sign- unlock Mastered (v0.18.5; was 100).</li>
 * </ul>
 */
public final class SaiyanUltraInstinct {
	public static final float LOW_HEALTH_SHARE = 0.25f;
	public static final float RESET_HEALTH_SHARE = 0.40f;
	public static final int UNLOCK_TICKS = 400; // v0.18.5 (user): 20 s at or under 25% (was 10 s)
	public static final int UNLOCK_HITS = 5;

	public static final float DODGE_SIGN = 0.85f;
	public static final float DODGE_MASTERED = 1.0f; // v0.18.2 (user): "Make Mui 100% dodge chance please" (was 95%)
	/** Ki a dodge costs in Mastered. */
	public static final float DODGE_KI = 3f;
	/** And how long it stops a Ki charge for. */
	public static final int CHARGE_BREAK = 20;
	/** Everything dodgeable within this long of a dodge misses too, as part of the same one. */
	public static final int DODGE_GAP = 6;
	/** The body really steps aside at most this often; between, it sways. A beam or blast only moves it after a lull this long. */
	public static final int STEP_GAP = 20, BEAM_STEP_GAP = 60;
	public static final double DODGE_STEP = 1.6;
	public static final double COUNTER_RANGE = 5.0;
	/** The afterimage colour. */
	public static final int SILVER = 0xE8F0FF;

	/** The trial: {ticks low in a hard fight, hits taken there}. */
	private static final Map<UUID, int[]> PROGRESS = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_DODGE = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_STEP = new ConcurrentHashMap<>();
	/** Tests: a fixed roll (0..1) instead of the random one; null = random. */
	private static Float forcedRoll;

	private SaiyanUltraInstinct() {
	}

	static void clearSessionState() {
		PROGRESS.clear();
		LAST_DODGE.clear();
		LAST_STEP.clear();
		forcedRoll = null;
	}

	static void forget(UUID id) {
		PROGRESS.remove(id);
		LAST_DODGE.remove(id);
		LAST_STEP.remove(id);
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

	/** What -Sign- can sidestep: a melee swing or a projectile, not its own. */
	public static boolean dodgeable(DamageSource source, Entity victim) {
		if (source.getEntity() == victim || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.IS_EXPLOSION)
				|| source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.THORNS)) {
			return false;
		}
		Entity direct = source.getDirectEntity();
		return direct instanceof Projectile || direct instanceof LivingEntity && direct != victim && direct == source.getEntity();
	}

	/**
	 * What Mastered can: that, and anything else another creature is behind (beams, explosions, magic, thrown fire). A fall, burning,
	 * drowning, hunger, poison and the like have nobody behind them; thorns are the Saiyan's own punch coming back.
	 */
	public static boolean aimed(DamageSource source, Entity victim) {
		return dodgeable(source, victim) || source.getEntity() instanceof LivingEntity e && e != victim && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
				&& !source.is(DamageTypeTags.IS_FALL) && !source.is(DamageTypeTags.IS_DROWNING) && !source.is(DamageTypes.THORNS);
	}

	/**
	 * From {@code SaiyanDamage.allowDamage}: true if the hit is dodged (cancelled). The Saiyan steps {@link #DODGE_STEP} blocks to a
	 * free, safe side of the attack's line, leaving an afterimage, or only sways: in a rooted move, flying fast, riding, with no safe
	 * side, or within {@link #STEP_GAP} of the last step, so a beam or a crowd can't throw them about.
	 */
	public static boolean tryDodge(ServerPlayer p, DamageSource source) {
		float chance = dodgeChance(p);
		if (chance <= 0f || !p.isAlive()) {
			return false;
		}
		boolean mastered = Saiyan.form(p) == SaiyanForm.MASTERED_UI;
		boolean simple = dodgeable(source, p);
		long now = p.level().getGameTime();
		long since = since(LAST_DODGE, p, now);
		if (!simple && !(mastered && aimed(source, p))) {
			// some attacks add a second, nameless bit of magic to their hit: it misses with the rest
			return mastered && since < DODGE_GAP && source.is(DamageTypes.MAGIC) && source.getEntity() == null;
		}
		if (Squads.sparesFromHarm(source.getEntity(), p)) {
			return false; // the squad's own rule stops this one: nothing to dodge
		}
		if (since < DODGE_GAP) {
			spend(source);
			return true;
		}
		if ((forcedRoll != null ? forcedRoll : p.getRandom().nextFloat()) >= chance) {
			return false;
		}
		LAST_DODGE.put(p.getUUID(), now);
		if (mastered && !p.getAbilities().instabuild) {
			Saiyan.setKi(p, Saiyan.ki(p) - DODGE_KI); // at 0 the next tick exhausts them
			SaiyanState n = Saiyan.state(p).copy();
			n.chargeSince = now + CHARGE_BREAK; // or charging (even tapped between hits) would outrun the dodges
			Saiyan.save(p, n);
		}
		Vec3 from = p.position();
		boolean rooted = SaiyanKit.busy(p) || Saiyan.charging(p) || p.isPassenger() || p.getKnownMovement().horizontalDistance() > 0.6;
		Vec3 to = rooted || since(LAST_STEP, p, now) < STEP_GAP || !simple && since < BEAM_STEP_GAP ? null : sidestep(p, source);
		if (to != null) {
			p.teleportTo(to.x, to.y, to.z);
			p.resetFallDistance();
			LAST_STEP.put(p.getUUID(), now);
		}
		boolean right = p.getRandom().nextBoolean();
		SaiyanKit.sway(p, right);
		// swaying, the afterimage splits off to the other side
		SaiyanKit.ghost(p, to != null ? from : from.add(Vec3.directionFromRotation(0f, p.getYRot() + (right ? -90f : 90f)).scale(0.55)), to != null ? to : from, SILVER);
		ServerLevel level = p.serverLevel();
		level.playSound(null, from.x, from.y + 1.0, from.z, SaiyanSounds.UI_DODGE, SoundSource.PLAYERS, 0.5f, 1.0f + p.getRandom().nextFloat() * 0.1f);
		level.sendParticles(ParticleTypes.END_ROD, from.x, from.y + 1.0, from.z, 6, 0.25, 0.5, 0.25, 0.02);
		spend(source);
		if (mastered) {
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
				if (safe(p, at)) {
					return at;
				}
			}
		}
		return null;
	}

	/** Open all the way there (no thin wall between), no lava, fire or the like, and no ledge: the ground there is about as high. */
	private static boolean safe(ServerPlayer p, Vec3 at) {
		AABB box = p.getBoundingBox().deflate(1.0e-3);
		if (!p.level().noCollision(p, box.minmax(box.move(at.subtract(p.position()))))) {
			return false;
		}
		ServerLevel level = p.serverLevel();
		for (int i = 0; i < 4; i++) {
			if (!SaiyanKit.harmless(level, at.add(i < 2 ? 0.3 : -0.3, 0, i % 2 == 0 ? 0.3 : -0.3), true)) {
				return false;
			}
		}
		if (Saiyan.isFlying(p)) {
			return true;
		}
		return SaiyanKit.harmless(level, at, false) && (!p.onGround() || !level.noCollision(p, p.getBoundingBox().move(at.subtract(p.position())).expandTowards(0, -1.1, 0)));
	}

	/** Ticks since {@code map}'s moment for {@code p}. */
	private static long since(Map<UUID, Long> map, ServerPlayer p, long now) {
		Long last = map.get(p.getUUID());
		return last == null || now < last ? Long.MAX_VALUE : now - last;
	}

	/** A dodged arrow is gone (it would bounce off thin air). Tridents, hammers and other thrown things fly on: they are someone's. */
	private static void spend(DamageSource source) {
		if (source.getDirectEntity() instanceof Arrow || source.getDirectEntity() instanceof SpectralArrow) {
			source.getDirectEntity().discard();
		}
	}
}
