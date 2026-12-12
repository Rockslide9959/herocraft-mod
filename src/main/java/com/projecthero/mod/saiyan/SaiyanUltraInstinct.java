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
 *   creature aims at them in Mastered, free (v0.18.5; its drain running the bar out is how Mastered ends). Hits in the
 *   {@link #DODGE_GAP} ticks after a dodge are part of it. 500 dodges in -Sign- unlock Mastered (v0.18.5; was 100).</li>
 *   <li>v0.18.5: <b>the counter is automatic</b> in both: a dodged blow is answered by itself
 *   ({@code SaiyanKitSignature.autoCounter}). And twelve dodge poses, picked by where the blow comes from and how high
 *   ({@link #pickDodge}), never the same twice running; the side steps and the back glide really move the body.</li>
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
	public static final float DODGE_KI = 0f; // v0.18.5 (user: "Drain only, moves free too"): dodges are free. Before: 1.5f; v0.18.5: halved with the Ki bar (was 3 of 200)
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
	/** v0.18.5: the last dodge pose, so the next is a different one. */
	private static final Map<UUID, Integer> LAST_POSE = new ConcurrentHashMap<>();
	/** v0.18.5 (user): players who took an Energy Cell in this stretch of Ultra Instinct (-Sign- into Mastered counts as one). */
	private static final Map<UUID, Boolean> CELL_TAKEN = new ConcurrentHashMap<>();
	/** Tests: a fixed roll (0..1) instead of the random one; null = random. */
	private static Float forcedRoll;

	private SaiyanUltraInstinct() {
	}

	static void clearSessionState() {
		PROGRESS.clear();
		LAST_DODGE.clear();
		LAST_STEP.clear();
		LAST_POSE.clear();
		CELL_TAKEN.clear();
		forcedRoll = null;
		forcedPose = null;
	}

	static void forget(UUID id) {
		PROGRESS.remove(id);
		LAST_DODGE.remove(id);
		LAST_STEP.remove(id);
		LAST_POSE.remove(id);
		CELL_TAKEN.remove(id);
	}

	// ---------------------------------------------------------------- Energy Cells

	/** Why an Energy Cell is refused right now (a second one in the same Ultra Instinct), or null. */
	public static net.minecraft.network.chat.Component cellRefusal(Player p) {
		return Saiyan.form(p).ultra() && CELL_TAKEN.containsKey(p.getUUID())
				? net.minecraft.network.chat.Component.translatable("message.projecthero.saiyan.ultra.one_cell")
						.withStyle(net.minecraft.ChatFormatting.RED)
				: null;
	}

	/** The form is changing to {@code to}: leaving Ultra Instinct starts the cell count again (-Sign- into Mastered keeps it). */
	static void formChanged(Player p, SaiyanForm to) {
		if (!to.ultra()) {
			CELL_TAKEN.remove(p.getUUID());
		}
	}

	/** An Energy Cell refilled this player's Ki: in Ultra Instinct that uses up this transformation's cell. */
	public static void cellTaken(Player p) {
		if (Saiyan.form(p).ultra()) {
			CELL_TAKEN.put(p.getUUID(), Boolean.TRUE);
		}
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
		if (!Saiyan.form(p).ultra()) {
			CELL_TAKEN.remove(p.getUUID()); // out of Ultra Instinct (however it ended): the next one may take a cell again
		}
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
			Saiyan.setKi(p, Saiyan.ki(p) - DODGE_KI); // v0.18.5: DODGE_KI is 0 (dodges are free); the drain ends Mastered
			SaiyanState n = Saiyan.state(p).copy();
			n.chargeSince = now + CHARGE_BREAK; // or charging (even tapped between hits) would outrun the dodges
			Saiyan.save(p, n);
		}
		Vec3 from = p.position();
		int pose = pickDodge(p, source, simple);
		boolean rooted = SaiyanKit.busy(p) || Saiyan.charging(p) || p.isPassenger() || p.getKnownMovement().horizontalDistance() > 0.6;
		Vec3 to = rooted || since(LAST_STEP, p, now) < STEP_GAP || !simple && since < BEAM_STEP_GAP ? null : stepFor(p, pose);
		if (to != null) {
			p.teleportTo(to.x, to.y, to.z);
			p.resetFallDistance();
			LAST_STEP.put(p.getUUID(), now);
		}
		SaiyanKit.dodgePose(p, pose);
		// the silver afterimage stays where he stood
		if (to != null) {
			SaiyanKit.ghost(p, from, to, SILVER);
		}
		ServerLevel level = p.serverLevel();
		level.playSound(null, from.x, from.y + 1.0, from.z, SaiyanSounds.UI_DODGE, SoundSource.PLAYERS, 0.5f, 1.0f + p.getRandom().nextFloat() * 0.1f);
		level.sendParticles(ParticleTypes.END_ROD, from.x, from.y + 1.0, from.z, 6, 0.25, 0.5, 0.25, 0.02);
		spend(source);
		if (source.getEntity() instanceof LivingEntity foe) {
			com.projecthero.mod.saiyan.kit.SaiyanKitSignature.autoCounter(p, foe); // v0.18.5: no key, both Ultra Instincts
		}
		if (!mastered) {
			SaiyanState s = Saiyan.state(p);
			if (!s.has(SaiyanForms.MUI) && s.progress.merge(SaiyanForms.DODGES, 1L, Long::sum) >= SaiyanConfig.MASTERED_DODGES) {
				SaiyanForms.unlock(p, SaiyanForms.MUI, SaiyanForm.MASTERED_UI);
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- v0.18.5 the twelve dodges

	/** Where the blow comes from, flat, in the Saiyan's frame: 0 = in front, 1 = from his left, 2 = from his right, 3 = from behind. */
	static int sideOf(ServerPlayer p, DamageSource source) {
		Entity direct = source.getDirectEntity();
		Vec3 in; // the way the blow travels
		if (direct instanceof Projectile proj && proj.getDeltaMovement().lengthSqr() > 1.0e-4) {
			in = proj.getDeltaMovement().scale(-1);
		} else if (direct != null && direct != p) {
			in = direct.position().subtract(p.position());
		} else if (source.getEntity() != null) {
			in = source.getEntity().position().subtract(p.position());
		} else {
			return 0;
		}
		in = new Vec3(in.x, 0, in.z);
		if (in.lengthSqr() < 1.0e-6) {
			return 0;
		}
		Vec3 fwd = Vec3.directionFromRotation(0f, p.getYRot());
		Vec3 left = Vec3.directionFromRotation(0f, p.getYRot() - 90f);
		in = in.normalize();
		double f = in.dot(fwd), l = in.dot(left);
		if (f >= 0.7) {
			return 0;
		}
		if (f <= -0.7) {
			return 3;
		}
		return l > 0 ? 1 : 2;
	}

	/** How high the blow comes: 0 low (legs), 1 the body, 2 high (the head). */
	static int heightOf(ServerPlayer p, DamageSource source) {
		Entity direct = source.getDirectEntity();
		Entity from = direct != null && direct != p ? direct : source.getEntity();
		if (from == null) {
			return 1;
		}
		double y = from instanceof Projectile ? from.getY() + from.getBbHeight() * 0.5 : from.getY() + from.getBbHeight() * 0.7;
		double rel = (y - p.getY()) / Math.max(0.5, p.getBbHeight());
		return rel < 0.38 ? 0 : rel > 0.72 ? 2 : 1;
	}

	/** The dodges that suit a blow from {@code side} at {@code height}; beams and blasts ({@code !simple}) are side-stepped. */
	public static int[] dodgesFor(int side, int height, boolean simple) {
		if (!simple) {
			return new int[] { SaiyanKit.ANIM_DODGE_STEP_L, SaiyanKit.ANIM_DODGE_STEP_R, SaiyanKit.ANIM_DODGE_SLIDE_L, SaiyanKit.ANIM_DODGE_SLIDE_R, SaiyanKit.ANIM_DODGE_PIVOT };
		}
		if (height == 0) {
			return switch (side) {
				case 1 -> new int[] { SaiyanKit.ANIM_DODGE_RISE, SaiyanKit.ANIM_DODGE_STEP_R };
				case 2 -> new int[] { SaiyanKit.ANIM_DODGE_RISE, SaiyanKit.ANIM_DODGE_STEP_L };
				default -> new int[] { SaiyanKit.ANIM_DODGE_RISE, SaiyanKit.ANIM_DODGE_GLIDE_BACK, SaiyanKit.ANIM_DODGE_STEP_L, SaiyanKit.ANIM_DODGE_STEP_R };
			};
		}
		if (height == 2) {
			return switch (side) {
				case 0 -> new int[] { SaiyanKit.ANIM_DODGE_SLIP_L, SaiyanKit.ANIM_DODGE_SLIP_R, SaiyanKit.ANIM_DODGE_DUCK, SaiyanKit.ANIM_DODGE_LEAN_BACK,
						SaiyanKit.ANIM_DODGE_SHOULDER, SaiyanKit.ANIM_DODGE_SLIDE_L, SaiyanKit.ANIM_DODGE_SLIDE_R };
				case 1 -> new int[] { SaiyanKit.ANIM_DODGE_SLIP_R, SaiyanKit.ANIM_DODGE_DUCK, SaiyanKit.ANIM_DODGE_PIVOT, SaiyanKit.ANIM_DODGE_SLIDE_R };
				case 2 -> new int[] { SaiyanKit.ANIM_DODGE_SLIP_L, SaiyanKit.ANIM_DODGE_DUCK, SaiyanKit.ANIM_DODGE_PIVOT, SaiyanKit.ANIM_DODGE_SLIDE_L };
				default -> new int[] { SaiyanKit.ANIM_DODGE_DUCK, SaiyanKit.ANIM_DODGE_PIVOT, SaiyanKit.ANIM_DODGE_STEP_L, SaiyanKit.ANIM_DODGE_STEP_R };
			};
		}
		return switch (side) {
			case 0 -> new int[] { SaiyanKit.ANIM_DODGE_LEAN_BACK, SaiyanKit.ANIM_DODGE_SHOULDER, SaiyanKit.ANIM_DODGE_PIVOT, SaiyanKit.ANIM_DODGE_GLIDE_BACK,
					SaiyanKit.ANIM_DODGE_STEP_L, SaiyanKit.ANIM_DODGE_STEP_R };
			case 1 -> new int[] { SaiyanKit.ANIM_DODGE_STEP_R, SaiyanKit.ANIM_DODGE_SLIDE_R, SaiyanKit.ANIM_DODGE_PIVOT, SaiyanKit.ANIM_DODGE_SHOULDER };
			case 2 -> new int[] { SaiyanKit.ANIM_DODGE_STEP_L, SaiyanKit.ANIM_DODGE_SLIDE_L, SaiyanKit.ANIM_DODGE_PIVOT, SaiyanKit.ANIM_DODGE_SHOULDER };
			default -> new int[] { SaiyanKit.ANIM_DODGE_PIVOT, SaiyanKit.ANIM_DODGE_STEP_L, SaiyanKit.ANIM_DODGE_STEP_R, SaiyanKit.ANIM_DODGE_SLIDE_L,
					SaiyanKit.ANIM_DODGE_SLIDE_R };
		};
	}

	/** One dodge for this blow, never the one before. */
	static int pickDodge(ServerPlayer p, DamageSource source, boolean simple) {
		if (forcedPose != null) {
			LAST_POSE.put(p.getUUID(), forcedPose);
			return forcedPose;
		}
		int[] pool = dodgesFor(sideOf(p, source), heightOf(p, source), simple);
		Integer last = LAST_POSE.get(p.getUUID());
		int pick = pool[p.getRandom().nextInt(pool.length)];
		if (last != null && pick == last) {
			pick = pool.length > 1 ? pool[(java.util.Arrays.stream(pool).boxed().toList().indexOf(pick) + 1 + p.getRandom().nextInt(pool.length - 1)) % pool.length]
					: pick == SaiyanKit.ANIM_DODGE_PIVOT ? SaiyanKit.ANIM_DODGE_SHOULDER : SaiyanKit.ANIM_DODGE_PIVOT;
		}
		LAST_POSE.put(p.getUUID(), pick);
		return pick;
	}

	private static volatile Integer forcedPose;

	/** Tests: the next dodges take this pose (null: picked as usual). */
	public static void forcePose(Integer pose) {
		forcedPose = pose;
	}

	/** The last dodge pose (tests). */
	public static int lastDodge(Player p) {
		return LAST_POSE.getOrDefault(p.getUUID(), 0);
	}

	/** Where the dodge carries the body: the steps and slides to that side, the glide straight back, the rest in place (null). */
	static Vec3 stepFor(ServerPlayer p, int pose) {
		float yaw = p.getYRot();
		Vec3 dir;
		double dist;
		switch (pose) {
			case SaiyanKit.ANIM_DODGE_STEP_L -> { dir = Vec3.directionFromRotation(0f, yaw - 90f); dist = DODGE_STEP; }
			case SaiyanKit.ANIM_DODGE_STEP_R -> { dir = Vec3.directionFromRotation(0f, yaw + 90f); dist = DODGE_STEP; }
			case SaiyanKit.ANIM_DODGE_SLIDE_L -> { dir = Vec3.directionFromRotation(0f, yaw - 90f); dist = DODGE_STEP * 0.8; }
			case SaiyanKit.ANIM_DODGE_SLIDE_R -> { dir = Vec3.directionFromRotation(0f, yaw + 90f); dist = DODGE_STEP * 0.8; }
			case SaiyanKit.ANIM_DODGE_GLIDE_BACK -> { dir = Vec3.directionFromRotation(0f, yaw + 180f); dist = DODGE_STEP * 0.9; }
			default -> {
				return null;
			}
		}
		for (double step : new double[] { dist, dist * 0.6 }) {
			Vec3 at = p.position().add(dir.scale(step));
			if (safe(p, at)) {
				return at;
			}
		}
		return null;
	}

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
