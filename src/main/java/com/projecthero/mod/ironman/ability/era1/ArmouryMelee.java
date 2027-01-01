package com.projecthero.mod.ironman.ability.era1;

import java.util.List;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user: "G - close combat move, Shift+G - close combat aoe move ... do this kind of thing for the mark 8 and 9 aswell") -- the
 * new close-combat moves of the unified kit (my designs, on the tiers Mk 8 &lt; Mk 6 &lt; Mk 9 &lt; Mk 7). The Mk 6 keeps its Laser Slice
 * on Shift+G, the Mk 8 its Solar Flare, the Mk 9 its Magma Fist on G and the Hellfire Nova on Shift+G (both retuned in their own classes);
 * the rest live here.
 */
public final class ArmouryMelee {
	// MK 6 G: Repulsor Haymaker -- a thruster-assisted lunge onto the nearest enemy ahead, one heavy punch
	public static final String HAYMAKER_ID = "im6_haymaker";
	public static final float HAYMAKER_DAMAGE = 18f;
	public static final double HAYMAKER_REACH = 5.0;
	public static final double HAYMAKER_KNOCK = 1.5;
	public static final int HAYMAKER_COOLDOWN_TICKS = 2 * 20;
	public static final float HAYMAKER_ENERGY = 10f;

	// MK 7 G: Pulse Fist -- the Centurion's punch with a pulse charge in the knuckles: the target and a small burst behind it
	public static final String PULSE_FIST_ID = "im7_pulse_fist";
	public static final float PULSE_FIST_DAMAGE = 24f;
	public static final float PULSE_FIST_SPLASH = 8f;
	public static final double PULSE_FIST_REACH = 5.0;
	public static final double PULSE_FIST_SPLASH_RADIUS = 3.0;
	public static final double PULSE_FIST_KNOCK = 1.8;
	public static final int PULSE_FIST_COOLDOWN_TICKS = 2 * 20;
	public static final float PULSE_FIST_ENERGY = 14f;

	// MK 7 Shift+G: Centurion Shockwave -- both fists into the ground: everything round you thrown up and out
	public static final String SHOCKWAVE_ID = "im7_shockwave";
	public static final float SHOCKWAVE_DAMAGE = 26f;
	public static final double SHOCKWAVE_RADIUS = 6.0;
	public static final double SHOCKWAVE_KNOCK = 1.6;
	public static final double SHOCKWAVE_LIFT = 0.8;
	public static final int SHOCKWAVE_COOLDOWN_TICKS = 7 * 20;
	public static final float SHOCKWAVE_ENERGY = 20f;

	// MK 8 G: Graviton Punch -- space flavour: the punch knocks the target weightless (it floats up helpless, then drifts down)
	public static final String GRAVITON_ID = "im8_graviton_punch";
	public static final float GRAVITON_DAMAGE = 16f;
	public static final double GRAVITON_REACH = 5.0;
	public static final int GRAVITON_FLOAT_TICKS = 30;
	public static final int GRAVITON_COOLDOWN_TICKS = 2 * 20;
	public static final float GRAVITON_ENERGY = 10f;

	private ArmouryMelee() {
	}

	static void init() {
		EraOneMk3Moves.tap(HAYMAKER_ID, (p, suit, m) -> haymaker(p) != null || true);
		EraOneMk3Moves.tap(PULSE_FIST_ID, (p, suit, m) -> pulseFist(p) != null || true);
		EraOneMk3Moves.tap(SHOCKWAVE_ID, (p, suit, m) -> shockwave(p) >= 0);
		EraOneMk3Moves.tap(GRAVITON_ID, (p, suit, m) -> gravitonPunch(p) != null || true);
	}

	/** The enemy nearest the crosshair within {@code reach}: the aimed one, else the first in a 50-degree cone. */
	static LivingEntity front(ServerPlayer p, double reach) {
		LivingEntity t = EraOneMk34Access.target(p, reach);
		if (t == null) {
			List<LivingEntity> close = EraOneMk34Access.cone(p, p.getEyePosition(), p.getLookAngle(), reach, 50.0);
			t = close.isEmpty() ? null : close.get(0);
		}
		return t;
	}

	/** Thrusters carry you to just short of {@code t}. */
	private static void lungeTo(ServerPlayer p, LivingEntity t) {
		Vec3 to = t.position().subtract(p.position());
		Vec3 flat = new Vec3(to.x, 0, to.z);
		double d = flat.length();
		if (d > 1.6) {
			Vec3 step = flat.scale((d - 1.3) / d);
			p.teleportTo(p.getX() + step.x, p.getY(), p.getZ() + step.z);
		}
		p.resetFallDistance();
	}

	/** Mk 6 G. Public for the tests (returns what it struck, or null on a whiff). */
	public static LivingEntity haymaker(ServerPlayer p) {
		LivingEntity t = front(p, HAYMAKER_REACH);
		ServerLevel level = EraOneMk34Access.level(p);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_SERVO_PUNCH, IronManAbilityFx.MK3_PUNCH_TICKS);
		Vec3 back = p.position().add(0, 0.9, 0).subtract(p.getLookAngle().scale(0.6));
		level.sendParticles(ParticleTypes.FLAME, back.x, back.y, back.z, 6, 0.1, 0.1, 0.1, 0.03);
		if (t == null) {
			EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.2f);
			return null;
		}
		lungeTo(p, t);
		if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), t, HAYMAKER_DAMAGE)) {
			EraOneMk34Access.shove(t, p.position(), HAYMAKER_KNOCK, 0.35);
		}
		Vec3 c = EraOneMk34Access.centre(t);
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 10, 0.3, 0.3, 0.3, 0.1);
		EraOneMk34Access.sound(p, IronManSounds.PUNCH, 1.1f, 0.85f);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 0.6f, 1.4f);
		return t;
	}

	/** Mk 7 G. Public for the tests. */
	public static LivingEntity pulseFist(ServerPlayer p) {
		LivingEntity t = front(p, PULSE_FIST_REACH);
		ServerLevel level = EraOneMk34Access.level(p);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_SERVO_PUNCH, IronManAbilityFx.MK3_PUNCH_TICKS);
		if (t == null) {
			EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.0f);
			return null;
		}
		lungeTo(p, t);
		Vec3 c = EraOneMk34Access.centre(t);
		if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), t, PULSE_FIST_DAMAGE)) {
			EraOneMk34Access.shove(t, p.position(), PULSE_FIST_KNOCK, 0.4);
		}
		for (LivingEntity e : EraOneMk34Access.around(p, c, PULSE_FIST_SPLASH_RADIUS)) {
			if (e != t && EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, PULSE_FIST_SPLASH)) {
				EraOneMk34Access.shove(e, c, 0.8, 0.25);
			}
		}
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.ring(level, c, PULSE_FIST_SPLASH_RADIUS * 0.7, ParticleTypes.END_ROD, 18);
		EraOneMk34Access.sound(p, IronManSounds.PUNCH, 1.2f, 0.7f);
		EraOneMk34Access.sound(p, IronManSounds.ENERGY_IMPACT, 0.9f, 1.2f);
		return t;
	}

	/** Mk 7 Shift+G. Public for the tests: returns how many it hit. */
	public static int shockwave(ServerPlayer p) {
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = p.position();
		int n = 0;
		for (LivingEntity e : EraOneMk34Access.around(p, c.add(0, 0.5, 0), SHOCKWAVE_RADIUS)) {
			if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, SHOCKWAVE_DAMAGE)) {
				EraOneMk34Access.shove(e, c, SHOCKWAVE_KNOCK, SHOCKWAVE_LIFT);
				n++;
			}
		}
		for (int i = 1; i <= 4; i++) {
			EraOneMk34Access.groundRing(level, c, SHOCKWAVE_RADIUS * i / 4.0, 14 + i * 8);
		}
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.2, c.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK2_POUND_SLAM, IronManAbilityFx.MK2_SLAM_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.8f);
		EraOneMk34Access.sound(p, SoundEvents.ANVIL_LAND, 0.7f, 0.6f);
		return n;
	}

	/** Mk 8 G. Public for the tests. */
	public static LivingEntity gravitonPunch(ServerPlayer p) {
		LivingEntity t = front(p, GRAVITON_REACH);
		ServerLevel level = EraOneMk34Access.level(p);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_SERVO_PUNCH, IronManAbilityFx.MK3_PUNCH_TICKS);
		if (t == null) {
			EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.3f);
			return null;
		}
		lungeTo(p, t);
		EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), t, GRAVITON_DAMAGE);
		if (!EraOneMk5Moves.boss(t)) {
			t.addEffect(new MobEffectInstance(MobEffects.LEVITATION, GRAVITON_FLOAT_TICKS, 1), p);
			t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, GRAVITON_FLOAT_TICKS + 40, 0), p);
		}
		EraOneMk34Access.shove(t, p.position(), 0.6, 0.3);
		Vec3 c = EraOneMk34Access.centre(t);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y, c.z, 30, 0.4, 0.6, 0.4, 0.05);
		EraOneMk34Access.ring(level, c, 1.0, ParticleTypes.END_ROD, 16);
		EraOneMk34Access.sound(p, IronManSounds.PUNCH, 1.0f, 1.0f);
		EraOneMk34Access.sound(p, SoundEvents.BEACON_DEACTIVATE, 0.8f, 1.8f);
		return t;
	}
}
