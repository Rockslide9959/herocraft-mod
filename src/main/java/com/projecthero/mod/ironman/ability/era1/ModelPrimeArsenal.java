package com.projecthero.mod.ironman.ability.era1;

import java.util.List;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.entity.EraFourWorld;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.nanite.Nanites;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: the Mk XIX's held G and Z and its weapons of plates and hard light. The Hulkbuster form itself is in {@link EraFourModelPrime}. */
public final class ModelPrimeArsenal {
	static final String SUIT = EraFourModelPrime.SUIT;
	public static final String FISTS_ID = "e4mk19_hulkbuster_fists", GUN_ID = "e4mk19_gun_arm";
	static final int LIGHT = 0xFFD98A;

	public static final float FISTS_FIRST = 22f, FISTS_LAST = 36f, FISTS_NANITES = 180f, FISTS_ENERGY = 26f;
	public static final double FISTS_RADIUS = 5.0, FISTS_AHEAD = 3.0;
	public static final int FISTS_COOLDOWN_TICKS = 170;

	public static final int GUN_SHOTS = 8, GUN_EVERY = 4, GUN_COOLDOWN_TICKS = 190;
	public static final float GUN_DAMAGE = 9f, GUN_SPLASH = 4f, GUN_NANITES = 100f, GUN_ENERGY = 24f;
	public static final double GUN_RANGE = 44.0, GUN_RADIUS = 1.8;

	/** 8 up close, 24 at the end of their way. */
	public static final int PULSE_BOLTS = 2, PULSE_COOLDOWN_TICKS = 90;
	public static final float PULSE_DAMAGE = 8f, PULSE_GROW = 3f, PULSE_NANITES = 40f, PULSE_ENERGY = 14f;
	public static final double PULSE_RANGE = 48.0;

	public static final float LANCE_DAMAGE = 40f, LANCE_NANITES = 80f, LANCE_ENERGY = 18f;
	public static final double LANCE_REACH = 7.0;
	public static final int LANCE_COOLDOWN_TICKS = 120;

	public static final float BOW_LEAST = 12f, BOW_MOST = 38f, BOW_NANITES = 40f, BOW_ENERGY = 14f;
	public static final double BOW_RANGE = 64.0;
	public static final int BOW_FULL_TICKS = 20, BOW_COOLDOWN_TICKS = 70;

	/** Three beams; on one enemy together 7.5 four times a second, three seconds at most. */
	public static final float TRI_DAMAGE = 2.5f, TRI_ENERGY_PER_SECOND = 16f, TRI_CLASH = 1.2f;
	public static final double TRI_RANGE = 36.0;
	public static final int TRI_EVERY = 5, TRI_MOST_TICKS = 60, TRI_COOLDOWN_TICKS = 220;

	public static final int FISTS_AT = 9, FISTS_AGAIN_AT = 24;

	private ModelPrimeArsenal() {
	}

	static void init() {
		EraFourHold.weapon(ArmourySpec.W_MP_BOW, new EraFourHold.Held(SUIT, ModelPrimeArsenal::bowStart, ModelPrimeArsenal::bowDraw, ModelPrimeArsenal::bowShoot));
		EraFourHold.weapon(ArmourySpec.W_MP_TRI, new EraFourHold.Held(SUIT, ModelPrimeArsenal::triStart, ModelPrimeArsenal::triTick, ModelPrimeArsenal::triEnd));
	}

	/** Anything here gives a stealthy suit away. */
	private static boolean ready(ServerPlayer p, float nanites) {
		if (!EraFourHold.free(p) || !Nanites.can(p, nanites, false)) {
			return false;
		}
		EraFourModelPrime.reveal(p);
		return true;
	}

	private static Vec3 aim(ServerPlayer p, Vec3 from, double range) {
		LivingEntity t = EraOneMk34Access.target(p, range);
		return (t != null ? EraOneMk34Access.centre(t) : EraOneMk34Access.aimPoint(p, range)).subtract(from).normalize();
	}

	// ================================================================== G and Z held

	static boolean fists(ServerPlayer p) {
		if (!ready(p, FISTS_NANITES)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.BUSTER_FISTS, FISTS_NANITES, 34, Vec3.ZERO);
		EraFourHold.busy(p, 30);
		EraOneMk34Access.sound(p, SoundEvents.PISTON_EXTEND, 1.0f, 0.5f);
		EraFourHold.after(p, SUIT, FISTS_AT, q -> slam(q, FISTS_FIRST, FISTS_RADIUS * 0.75, false));
		EraFourHold.after(p, SUIT, FISTS_AGAIN_AT, q -> slam(q, FISTS_LAST, FISTS_RADIUS, true));
		return true;
	}

	private static void slam(ServerPlayer p, float damage, double radius, boolean last) {
		Vec3 at = EraOneMk34Access.groundAt(p, p.position().add(EraOneMk1Moves.flatLook(p).scale(FISTS_AHEAD)));
		for (LivingEntity e : EraOneMk34Access.around(p, at.add(0, 0.8, 0), radius)) {
			if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, damage)) {
				EraOneMk34Access.shove(e, last ? p.position() : at, last ? 1.3 : 0.05, last ? 0.55 : 0.25);
			}
		}
		EraOneMk34Access.groundRing(p.serverLevel(), at, radius, 44);
		p.serverLevel().sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.4, at.z, last ? 3 : 1, 0.8, 0.2, 0.8, 0);
		EraFourWorld.pop(p, at.add(0, 0.3, 0), radius * 0.7, LIGHT);
		EraOneMk34Access.sound(p, IronManSounds.CLAP_CLANG, 1.2f, last ? 0.5f : 0.7f);
		EraOneMk34Access.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, last ? 0.8f : 1.2f);
	}

	static boolean gun(ServerPlayer p) {
		if (!ready(p, GUN_NANITES)) {
			return false;
		}
		int all = 6 + GUN_SHOTS * GUN_EVERY;
		EraFourCommon.form(p, NaniteForm.GUN_ARM, GUN_NANITES, all + 4, Vec3.ZERO);
		EraFourHold.busy(p, all);
		for (int i = 0; i < GUN_SHOTS; i++) {
			int n = i;
			EraFourHold.after(p, SUIT, 6 + i * GUN_EVERY, q -> {
				Vec3 from = EraOneMk34Access.palm(q), dir = aim(q, from, GUN_RANGE);
				EraFourWorld.bolt(q, from.add(dir.scale(1.2)), dir, 2.6, GUN_RANGE, GUN_DAMAGE, GUN_SPLASH, GUN_RADIUS, 0.26f, LIGHT);
				EraOneMk34Access.sound(q, IronManSounds.REPULSOR_CHARGED_BLAST, 0.7f, 1.3f + 0.04f * n);
			});
		}
		return true;
	}

	// ================================================================== the wheel

	static boolean pulse(ServerPlayer p) {
		if (!ready(p, PULSE_NANITES)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.PULSE_HANDS, PULSE_NANITES, 14, Vec3.ZERO);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_MINI_ROCKETS, 12);
		for (int i = 0; i < PULSE_BOLTS; i++) {
			int n = i;
			EraFourHold.after(p, SUIT, 2 + i * 4, q -> {
				Vec3 from = n % 2 == 0 ? EraOneMk34Access.palm(q) : EraOneMk34Access.leftPalm(q);
				EraFourWorld.pulse(q, from, aim(q, from, PULSE_RANGE), PULSE_RANGE, PULSE_DAMAGE, PULSE_GROW, LIGHT);
				EraOneMk34Access.sound(q, IronManSounds.REPULSOR_CHARGED_BLAST, 0.8f, 1.7f);
			});
		}
		return true;
	}

	static boolean lance(ServerPlayer p) {
		if (!ready(p, LANCE_NANITES)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.LIGHT_LANCE, LANCE_NANITES, 18, Vec3.ZERO);
		EraFourHold.busy(p, 9);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_SERVO_PUNCH, 14);
		EraOneMk34Access.sound(p, IronManSounds.LASER_START, 0.8f, 1.3f);
		EraFourHold.after(p, SUIT, 4, q -> {
			Vec3 eye = q.getEyePosition(), look = q.getLookAngle();
			if (q.onGround()) {
				EraOneMk34Access.launch(q, new Vec3(look.x, 0, look.z).normalize().scale(0.8).add(0, 0.1, 0)); // a step into it
			}
			for (LivingEntity e : EraOneMk34Access.along(q, eye, eye.add(look.scale(EraOneMk34Access.wallDistance(q, eye, look, LANCE_REACH))), 0.7)) {
				EraFourBleedingEdge.breakGuard(e);
				if (EraOneMk34Access.hit(q, e, LANCE_DAMAGE)) {
					EraOneMk34Access.shove(e, q.position(), 1.2, 0.2);
					Vec3 c = EraOneMk34Access.centre(e);
					q.serverLevel().sendParticles(EraFourModelPrime.LIGHT, c.x, c.y, c.z, 16, 0.2, 0.3, 0.2, 0);
				}
			}
			EraOneMk34Access.sound(q, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.7f, 1.5f);
		});
		return true;
	}

	private static boolean bowStart(ServerPlayer p) {
		if (!ready(p, BOW_NANITES)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.BOW, BOW_NANITES, 0, Vec3.ZERO);
		EraOneMk34Access.sound(p, SoundEvents.CROSSBOW_LOADING_START.value(), 0.9f, 1.4f);
		return true;
	}

	private static boolean bowDraw(ServerPlayer p, int age) {
		if (age == BOW_FULL_TICKS) {
			EraOneMk34Access.sound(p, IronManSounds.REPULSOR_READY, 0.7f, 1.6f);
		}
		return age < BOW_FULL_TICKS * 8;
	}

	private static boolean bowShoot(ServerPlayer p, int age) {
		float k = Math.min(1f, age / (float) BOW_FULL_TICKS);
		Vec3 from = EraOneMk34Access.palm(p), dir = aim(p, from, BOW_RANGE);
		EraFourWorld.arrow(p, from.add(dir.scale(0.6)), dir, 2.0 + 2.0 * k, BOW_RANGE, BOW_LEAST + (BOW_MOST - BOW_LEAST) * k, k >= 1f, 0.6f + 0.6f * k, LIGHT);
		EraFourCommon.form(p, NaniteForm.BOW, BOW_NANITES, 8, new Vec3(1, 0, 0)); // at x 1: let go, the string is straight
		EraOneMk34Access.sound(p, SoundEvents.ARROW_SHOOT, 1.0f, 0.8f + 0.5f * k);
		EraOneMk34Access.sound(p, IronManSounds.LASER_START, 0.5f, 1.8f);
		return true;
	}

	private static boolean triStart(ServerPlayer p) {
		if (!ready(p, 0f)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.TRI_BEAM, 0f, 0, Vec3.ZERO);
		EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_CHARGE, 0.8f, 1.6f);
		return true;
	}

	/** One beam from the chest and one from each palm, to one point; or each to its own enemy if there are more. */
	private static boolean triTick(ServerPlayer p, int age) {
		if (age >= TRI_MOST_TICKS + 5 || !EraFourHold.draw(p, SUIT, ArmourySpec.W_MP_TRI)) {
			return false;
		}
		if (age < 5) {
			return true;
		}
		LivingEntity main = EraOneMk34Access.target(p, TRI_RANGE);
		List<LivingEntity> on = EraOneMk34Access.frontTargets(p, TRI_RANGE, 6).stream().filter(e -> e != main && p.hasLineOfSight(e)).limit(2).toList();
		Vec3 chest = EraOneMk34Access.chest(p), middle = aim(p, chest, TRI_RANGE);
		com.projecthero.mod.beamclash.BeamClash.report(p, chest, middle, TRI_RANGE, TRI_CLASH, LIGHT);
		if (com.projecthero.mod.beamclash.BeamClash.locked(p)) {
			return true;
		}
		for (int i = 0; i < 3; i++) {
			Vec3 from = i == 0 ? chest : i == 1 ? EraOneMk34Access.palm(p) : EraOneMk34Access.leftPalm(p);
			Vec3 dir = i > 0 && on.size() >= i ? EraOneMk34Access.centre(on.get(i - 1)).subtract(from).normalize() : aim(p, from, TRI_RANGE);
			if (age % TRI_EVERY == 0) {
				EraOneMk34Access.beam(com.projecthero.mod.ironman.PartDamage.from(p, from), from, dir, TRI_RANGE, 0.3, false, EraTwoMk8Moves.BEAM_LANCE, TRI_DAMAGE, 0.02);
			} else if (age % 2 == 0) {
				EraOneMk34Access.broadcastBeam(p, from, from.add(dir.scale(reach(p, from, dir))), EraTwoMk8Moves.BEAM_LANCE);
			}
		}
		if (age % 10 == 5) {
			EraOneMk34Access.sound(p, IronManSounds.BEAM_CRACKLE, 0.7f, 1.4f);
		}
		return true;
	}

	/** How far a beam gets: to the first enemy, or the wall. */
	static double reach(ServerPlayer p, Vec3 from, Vec3 dir) {
		double far = EraOneMk34Access.wallDistance(p, from, dir, TRI_RANGE);
		List<LivingEntity> on = EraOneMk34Access.along(p, from, from.add(dir.scale(far)), 0.3);
		return on.isEmpty() ? far : Math.min(far, on.get(0).position().distanceTo(from));
	}

	private static boolean triEnd(ServerPlayer p, int age) {
		EraFourCommon.form(p, NaniteForm.TRI_BEAM, 0f, 5, Vec3.ZERO);
		return age >= 5;
	}
}
