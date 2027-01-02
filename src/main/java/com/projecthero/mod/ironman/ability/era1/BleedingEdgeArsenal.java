package com.projecthero.mod.ironman.ability.era1;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.entity.ArsenalEntity;
import com.projecthero.mod.ironman.entity.EraFourWorld;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.nanite.Nanites;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "they need more attacking moves and also more weapons in the weapon wheel ... according to what their suits do in the
 * comics"): the Mk XVII's held G and Z and seven more wheel weapons, a workshop of guns, blades and saws grown out of its arms.
 */
public final class BleedingEdgeArsenal {
	static final String SUIT = EraFourBleedingEdge.SUIT;
	public static final String GLOVES_ID = "e4mk17_giant_gloves", RACK_ID = "e4mk17_missile_rack";
	/** What its weapons shine in. */
	static final int LIGHT = 0x89CFFF;

	/** Left, right, and an uppercut that throws. */
	public static final float GLOVE_DAMAGE = 14f, GLOVE_LAST = 30f, GLOVES_NANITES = 180f, GLOVES_ENERGY = 24f;
	public static final double GLOVES_REACH = 5.2, GLOVES_HALF_ANGLE = 45.0;
	public static final int GLOVE_FIRST = 5, GLOVES_EVERY = 7, GLOVES_TICKS = 30, GLOVES_COOLDOWN_TICKS = 140;

	public static final int RACK_MISSILES = 10, RACK_COOLDOWN_TICKS = 200;
	public static final float RACK_DAMAGE = 7f, RACK_SPLASH = 3f, RACK_NANITES = 120f, RACK_ENERGY = 26f;
	public static final double RACK_RANGE = 40.0;

	public static final float CANNON_LEAST = 14f, CANNON_MOST = 44f, CANNON_NANITES = 100f, CANNON_ENERGY = 20f;
	public static final double CANNON_RADIUS = 3.0, CANNON_RANGE = 56.0;
	public static final int CANNON_FULL_TICKS = 30, CANNON_COOLDOWN_TICKS = 100;

	/** Ten rounds a second, five seconds at most. */
	public static final float GATLING_DAMAGE = 3f, GATLING_NANITES = 80f, GATLING_ENERGY_PER_SECOND = 7f;
	public static final double GATLING_RANGE = 36.0;
	public static final int GATLING_EVERY = 2, GATLING_SPIN_TICKS = 6, GATLING_MOST_TICKS = 100, GATLING_COOLDOWN_TICKS = 80;

	public static final float SWORD_DAMAGE = 26f, SWORD_WAVE = 14f, SWORD_NANITES = 60f, SWORD_ENERGY = 14f;
	public static final double SWORD_REACH = 5.0, SWORD_HALF_ANGLE = 60.0, SWORD_WAVE_RANGE = 14.0;
	public static final int SWORD_COOLDOWN_TICKS = 70;

	public static final float TASER_DAMAGE = 12f, TASER_JUMP = 7f, TASER_NANITES = 40f, TASER_ENERGY = 16f;
	public static final double TASER_RANGE = 20.0, TASER_JUMP_RANGE = 6.0;
	public static final int TASER_JUMPS = 3, TASER_STUN_TICKS = 40, TASER_COOLDOWN_TICKS = 160;

	public static final float SAW_DAMAGE = 9f, SAWS_NANITES = 60f, SAWS_ENERGY = 14f;
	public static final double SAWS_RANGE = 14.0;
	public static final int SAWS_COOLDOWN_TICKS = 110;

	public static final float RAIL_DAMAGE = 42f, RAIL_NANITES = 150f, RAIL_ENERGY = 30f;
	public static final double RAIL_RANGE = 48.0;
	public static final int RAIL_AIM_TICKS = 10, RAIL_COOLDOWN_TICKS = 200;

	public static final float SONIC_DAMAGE = 18f, SONIC_NANITES = 80f, SONIC_ENERGY = 18f;
	public static final double SONIC_RANGE = 12.0, SONIC_HALF_ANGLE = 30.0;
	public static final int SONIC_COOLDOWN_TICKS = 140;

	private BleedingEdgeArsenal() {
	}

	static void init() {
		EraFourHold.weapon(ArmourySpec.W_BE_CANNON, new EraFourHold.Held(SUIT, BleedingEdgeArsenal::cannonStart, BleedingEdgeArsenal::cannonCharge, BleedingEdgeArsenal::cannonFire));
		EraFourHold.weapon(ArmourySpec.W_BE_GATLING, new EraFourHold.Held(SUIT, BleedingEdgeArsenal::gatlingStart, BleedingEdgeArsenal::gatlingTick, BleedingEdgeArsenal::gatlingEnd));
	}

	private static boolean ready(ServerPlayer p, float nanites, boolean big) {
		return EraFourBleedingEdge.free(p) && Nanites.can(p, nanites, big);
	}

	private static Vec3 aim(ServerPlayer p, Vec3 from, double range) {
		LivingEntity t = EraOneMk34Access.target(p, range);
		return (t != null ? EraOneMk34Access.centre(t) : EraOneMk34Access.aimPoint(p, range)).subtract(from).normalize();
	}

	// ================================================================== G and Z held

	static boolean gloves(ServerPlayer p) {
		if (!ready(p, GLOVES_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.GLOVES, GLOVES_NANITES, GLOVES_TICKS, Vec3.ZERO);
		EraFourHold.busy(p, GLOVES_TICKS - 4);
		for (int i = 0; i < 3; i++) {
			int n = i;
			EraFourHold.after(p, SUIT, GLOVE_FIRST + i * GLOVES_EVERY, q -> punch(q, n));
		}
		EraOneMk34Access.sound(p, SoundEvents.PISTON_EXTEND, 1.0f, 0.7f);
		return true;
	}

	private static void punch(ServerPlayer p, int n) {
		Vec3 look = p.getLookAngle();
		for (LivingEntity e : EraOneMk34Access.cone(p, p.getEyePosition(), look, GLOVES_REACH, GLOVES_HALF_ANGLE)) {
			if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, n == 2 ? GLOVE_LAST : GLOVE_DAMAGE) && !EraFourCommon.immovable(e)) {
				if (n == 2) {
					EraOneMk34Access.shove(e, p.position(), 0.7, 1.05);
				} else {
					EraOneMk34Access.shove(e, p.position(), 0.15, 0.05); // stays in reach
				}
			}
		}
		Vec3 at = p.getEyePosition().add(look.scale(3.0));
		p.serverLevel().sendParticles(n == 2 ? ParticleTypes.EXPLOSION : ParticleTypes.CRIT, at.x, at.y - 0.3, at.z, n == 2 ? 2 : 14, 0.4, 0.4, 0.4, 0.2);
		EraOneMk34Access.sound(p, n == 2 ? IronManSounds.COMBO_FINISHER : IronManSounds.PUNCH, 1.0f, 0.75f);
	}

	static boolean rack(ServerPlayer p) {
		if (!ready(p, RACK_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.RACKS, RACK_NANITES, 10 + RACK_MISSILES * 2 + NaniteForm.GROW_TICKS, Vec3.ZERO);
		EraFourHold.busy(p, 8 + RACK_MISSILES * 2);
		for (int i = 0; i < RACK_MISSILES; i++) {
			int n = i;
			EraFourHold.after(p, SUIT, 6 + i * 2, q -> missile(q, n));
		}
		EraOneMk34Access.sound(p, SoundEvents.PISTON_EXTEND, 0.9f, 1.1f);
		return true;
	}

	private static void missile(ServerPlayer p, int n) {
		List<LivingEntity> targets = EraOneMk34Access.frontTargets(p, RACK_RANGE, 16).stream().filter(p::hasLineOfSight).limit(RACK_MISSILES).toList();
		LivingEntity t = targets.isEmpty() ? null : targets.get(n % targets.size());
		Vec3 look = p.getLookAngle(), right = EraOneMk34Access.rightOf(p, look);
		int side = n % 2 == 0 ? 1 : -1;
		Vec3 from = p.getEyePosition().add(right.scale(side * (0.6 + 0.12 * (n / 2 % 3)))).add(0, 0.35, 0);
		// they fan out first and then turn in
		Vec3 dir = aim(p, from, RACK_RANGE).add(right.scale(side * (0.18 + 0.05 * (n % 3)))).add(0, 0.22 + 0.05 * (n % 4), 0).normalize();
		var m = EraOneMk34Access.missile(p, from, dir, 1.5, RACK_DAMAGE, RACK_SPLASH, 1.8f).withExactBlast().withoutTerrain().withSmallFlash().ignoringIframes();
		EraOneMk34Access.spawn(p, t == null ? m : m.withTarget(t).withFilter());
		p.serverLevel().sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 3, 0.05, 0.05, 0.05, 0.02);
		EraOneMk34Access.sound(p, IronManSounds.MISSILE_POD, 0.6f, 1.1f + 0.05f * n);
	}

	// ================================================================== the wheel

	private static boolean cannonStart(ServerPlayer p) {
		if (!ready(p, CANNON_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.ARM_CANNON, CANNON_NANITES, 0, Vec3.ZERO);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGE, 1.0f, 0.7f);
		return true;
	}

	private static boolean cannonCharge(ServerPlayer p, int age) {
		if (age == CANNON_FULL_TICKS) {
			EraOneMk34Access.sound(p, IronManSounds.REPULSOR_READY, 0.9f, 0.9f);
		}
		return age < CANNON_FULL_TICKS * 4; // it won't be held for ever
	}

	private static boolean cannonFire(ServerPlayer p, int age) {
		float k = Math.min(1f, age / (float) CANNON_FULL_TICKS), damage = CANNON_LEAST + (CANNON_MOST - CANNON_LEAST) * k;
		Vec3 from = EraOneMk34Access.palm(p), dir = aim(p, from, CANNON_RANGE);
		EraFourWorld.bolt(p, from.add(dir.scale(0.8)), dir, 2.4, CANNON_RANGE, damage, damage * 0.4f, CANNON_RADIUS * (0.5 + 0.5 * k), 0.22f + 0.4f * k, LIGHT);
		EraFourCommon.form(p, NaniteForm.ARM_CANNON, CANNON_NANITES, 10, Vec3.ZERO);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_CANNON_BLAST, IronManAbilityFx.MK4_BLAST_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGED_BLAST, 1.0f, 1.2f - 0.5f * k);
		return true;
	}

	private static boolean gatlingStart(ServerPlayer p) {
		if (!ready(p, GATLING_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.GATLING, GATLING_NANITES, 0, Vec3.ZERO);
		EraOneMk34Access.sound(p, IronManSounds.MINIGUN_SPIN, 0.9f, 1.2f);
		return true;
	}

	private static boolean gatlingTick(ServerPlayer p, int age) {
		if (age % 6 == 1) {
			EraOneMk34Access.pose(p, IronManAbilityFx.MK6_MINI_ROCKETS, 10); // both arms out
		}
		if (age >= GATLING_MOST_TICKS || !EraFourHold.draw(p, SUIT, ArmourySpec.W_BE_GATLING)) {
			return false;
		}
		if (age < GATLING_SPIN_TICKS || age % GATLING_EVERY != 0) {
			return true;
		}
		boolean left = age / GATLING_EVERY % 2 == 0;
		Vec3 from = left ? EraOneMk34Access.leftPalm(p) : EraOneMk34Access.palm(p), dir = aim(p, from, GATLING_RANGE);
		dir = dir.add((p.getRandom().nextDouble() - 0.5) * 0.03, (p.getRandom().nextDouble() - 0.5) * 0.03, (p.getRandom().nextDouble() - 0.5) * 0.03).normalize();
		double far = EraOneMk34Access.wallDistance(p, from, dir, GATLING_RANGE);
		List<LivingEntity> on = EraOneMk34Access.along(p, from, from.add(dir.scale(far)), 0.25);
		if (!on.isEmpty()) {
			far = Math.min(far, on.get(0).distanceTo(p));
			EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.from(p, from), on.get(0), GATLING_DAMAGE);
		}
		Vec3 end = from.add(dir.scale(far));
		EraFourWorld.rail(p, from.add(dir.scale(1.0)), dir, Math.max(0.5, far - 1.0), 2, 0xFFD890);
		p.serverLevel().sendParticles(ParticleTypes.CRIT, end.x, end.y, end.z, 2, 0.05, 0.05, 0.05, 0.1);
		EraOneMk34Access.sound(p, IronManSounds.MINIGUN_FIRE, 0.5f, 1.2f);
		return true;
	}

	private static boolean gatlingEnd(ServerPlayer p, int age) {
		EraFourCommon.form(p, NaniteForm.GATLING, GATLING_NANITES, 6, Vec3.ZERO);
		EraOneMk34Access.sound(p, IronManSounds.MINIGUN_STOP, 0.8f, 1.2f);
		return age >= GATLING_SPIN_TICKS;
	}

	static boolean sword(ServerPlayer p) {
		if (!ready(p, SWORD_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.SWORD, SWORD_NANITES, 16, Vec3.ZERO);
		EraFourHold.busy(p, 8);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_LASER_SLICE, IronManAbilityFx.MK6_SLICE_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.BLADE_EXTEND, 1.0f, 0.8f);
		EraFourHold.after(p, SUIT, 4, q -> {
			Vec3 look = q.getLookAngle();
			Set<LivingEntity> cut = new HashSet<>(EraOneMk34Access.cone(q, q.getEyePosition(), look, SWORD_REACH, SWORD_HALF_ANGLE));
			cut.forEach(e -> EraOneMk34Access.hit(q, e, SWORD_DAMAGE));
			EraFourWorld.crescent(q, q.getEyePosition().add(look.scale(1.5)).add(0, -0.35, 0), look, SWORD_WAVE_RANGE, SWORD_WAVE, LIGHT);
			EraOneMk34Access.sound(q, IronManSounds.BLADE_RING, 1.0f, 0.9f);
			EraOneMk34Access.sound(q, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.8f);
		});
		return true;
	}

	static boolean taser(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, TASER_RANGE);
		if (t == null) {
			Nanites.say(p, "no_target");
			return false;
		}
		if (!ready(p, TASER_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.TASER, TASER_NANITES, 24, Vec3.ZERO);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK5_DARTS, 20);
		Set<LivingEntity> done = new HashSet<>();
		LivingEntity from = p;
		for (int i = 0; i <= TASER_JUMPS && t != null; i++) {
			done.add(t);
			EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), t, i == 0 ? TASER_DAMAGE : TASER_JUMP);
			EraFourExtremis.stun(p, t, TASER_STUN_TICKS, TASER_STUN_TICKS / 2);
			EraFourWorld.arc(p, from, t, 20, i == 0);
			Vec3 c = EraOneMk34Access.centre(t);
			p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 14, 0.3, 0.5, 0.3, 0.2);
			from = t;
			t = next(p, c, TASER_JUMP_RANGE, done);
		}
		EraOneMk34Access.sound(p, SoundEvents.CROSSBOW_SHOOT, 0.8f, 1.4f);
		EraOneMk34Access.sound(p, IronManSounds.SURGE_CRACKLE, 0.9f, 1.5f);
		return true;
	}

	/** The nearest enemy round {@code at} that lightning has not been in yet. */
	static LivingEntity next(ServerPlayer p, Vec3 at, double range, Set<LivingEntity> done) {
		LivingEntity best = null;
		for (LivingEntity e : EraOneMk34Access.around(p, at, range)) {
			if (!done.contains(e) && com.projecthero.mod.ironman.IronManTargetFilter.picks(p, e) && (best == null || e.distanceToSqr(at) < best.distanceToSqr(at))) {
				best = e;
			}
		}
		return best;
	}

	static boolean saws(ServerPlayer p) {
		if (!ready(p, SAWS_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.SAWS, SAWS_NANITES, 26, Vec3.ZERO);
		Vec3 eye = p.getEyePosition().add(0, -0.4, 0), dir = aim(p, eye, SAWS_RANGE);
		for (int s = -1; s <= 1; s += 2) {
			EraFourWorld.saw(p, s > 0 ? EraOneMk34Access.palm(p) : EraOneMk34Access.leftPalm(p), dir, SAWS_RANGE, SAW_DAMAGE, s, LIGHT);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_THROW, 10);
		EraOneMk34Access.sound(p, IronManSounds.BLADE_RING, 1.0f, 1.4f);
		return true;
	}

	static boolean rail(ServerPlayer p) {
		if (!ready(p, RAIL_NANITES, true)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.RAIL, RAIL_NANITES, RAIL_AIM_TICKS + 12, Vec3.ZERO);
		EraFourHold.busy(p, RAIL_AIM_TICKS + 4);
		EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_CHARGE, 0.9f, 1.7f);
		EraFourHold.after(p, SUIT, RAIL_AIM_TICKS, q -> {
			Vec3 from = EraOneMk34Access.palm(q), dir = aim(q, from, RAIL_RANGE);
			double far = EraOneMk34Access.wallDistance(q, from, dir, RAIL_RANGE);
			for (LivingEntity e : EraOneMk34Access.along(q, from, from.add(dir.scale(far)), 0.5)) {
				EraFourBleedingEdge.breakGuard(e);
				if (EraOneMk34Access.hit(q, e, RAIL_DAMAGE)) {
					EraOneMk34Access.shove(e, q.position(), 1.0, 0.15);
				}
			}
			EraFourWorld.rail(q, from.add(dir.scale(2.2)), dir, Math.max(0.5, far - 2.2), 12, LIGHT);
			EraFourWorld.pop(q, from.add(dir.scale(far)), 1.2, LIGHT);
			EraOneMk34Access.pose(q, IronManAbilityFx.MK4_CANNON_BLAST, IronManAbilityFx.MK4_BLAST_TICKS);
			if (q.onGround()) {
				EraOneMk34Access.launch(q, new Vec3(-dir.x * 0.35, 0.05, -dir.z * 0.35));
			}
			EraOneMk34Access.sound(q, SoundEvents.TRIDENT_THUNDER.value(), 0.5f, 1.8f);
			EraOneMk34Access.sound(q, IronManSounds.REPULSOR_CHARGED_BLAST, 1.0f, 1.5f);
		});
		return true;
	}

	static boolean sonic(ServerPlayer p) {
		if (!ready(p, SONIC_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.SONIC_ARM, SONIC_NANITES, 20, Vec3.ZERO);
		EraFourHold.busy(p, 8);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_CANNON_BLAST, IronManAbilityFx.MK4_BLAST_TICKS);
		EraFourHold.after(p, SUIT, 4, q -> {
			Vec3 from = EraOneMk34Access.palm(q), look = q.getLookAngle();
			for (LivingEntity e : EraOneMk34Access.cone(q, q.getEyePosition(), look, SONIC_RANGE, SONIC_HALF_ANGLE)) {
				if (!q.hasLineOfSight(e) || !EraOneMk34Access.hit(q, e, SONIC_DAMAGE)) {
					continue;
				}
				e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 80, 0, false, false, true), q);
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, true, true), q);
				if (!EraFourCommon.immovable(e)) {
					EraOneMk34Access.shove(e, q.position(), 1.7, 0.35);
				}
			}
			ArsenalEntity.show(q, ArsenalEntity.SONIC, from, look, 18, (float) (SONIC_RANGE / 12.0));
			EraOneMk34Access.sound(q, IronManSounds.SONIC_CLAP, 1.0f, 0.9f);
		});
		return true;
	}
}
