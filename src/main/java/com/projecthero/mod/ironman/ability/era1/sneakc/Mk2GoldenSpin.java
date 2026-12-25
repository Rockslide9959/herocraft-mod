package com.projecthero.mod.ironman.ability.era1.sneakc;

import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.IronManComicAccess;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.11 (user) the Mk II's Sneak+C, <b>Golden Spin</b>: up on the jet skates and round, {@link #HITS} full turns with both arms out
 * and gold light trailing off the gauntlets. Each turn strikes everything within {@link #RADIUS} for {@link #DAMAGE}; the last one
 * throws it all back. He can still steer while he turns.
 */
public final class Mk2GoldenSpin {
	public static final String SUIT = "mark_1_v2";
	public static final String ID = "e1mk2_golden_spin";
	/** Per turn: {@value #HITS} turns = 20 to something that stays in it. */
	public static final float DAMAGE = 5f;
	public static final int HITS = 4;
	public static final int TURN_TICKS = 6;
	public static final int LEAD_TICKS = 3;
	public static final int COOLDOWN_TICKS = 9 * 20;
	public static final float ENERGY = 20f;
	public static final double RADIUS = 3.5;
	public static final double LAST_KNOCK = 1.3;
	public static final double LAST_LIFT = 0.4;
	/** How long the spin lasts, and how long the client plays it (the brake at the end included). */
	public static final int SPIN_TICKS = LEAD_TICKS + HITS * TURN_TICKS;
	public static final int POSE_TICKS = SPIN_TICKS + 5;
	private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1f, 0.8f, 0.25f), 1.1f);

	private Mk2GoldenSpin() {
	}

	/** The body's turn (degrees) {@code t} ticks in: winds up a little the other way, then one turn per hit, easing to a stop. */
	public static float turn(float t) {
		if (t <= LEAD_TICKS) {
			return -25f * Math.max(0f, t) / LEAD_TICKS;
		}
		float k = Math.min(1f, (t - LEAD_TICKS) / (HITS * TURN_TICKS));
		// steady, with only the last sixth slowing down
		float eased = k < 0.8f ? k * 1.1f : 0.88f + 0.12f * (1f - (1f - (k - 0.8f) / 0.2f) * (1f - (k - 0.8f) / 0.2f));
		return -25f + (360f * HITS + 25f) * eased;
	}

	static void register() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(ID, COOLDOWN_TICKS, DAMAGE, Items.GOLD_INGOT, ENERGY), (p, pressed) -> {
			if (pressed) {
				go(p);
			}
		});
	}

	private static void go(ServerPlayer p) {
		IronManSneakC.wentOff(p, SUIT);
		EraOneSneakC.start(p, SUIT, new Spin());
		IronManComicAccess.pose(p, EraOneSneakC.POSE_GOLDEN_SPIN, POSE_TICKS);
		IronManSounds.play(p, IronManSounds.THRUSTER, 0.8f, 1.6f);
		IronManSounds.play(p, SoundEvents.CHAIN_PLACE, 0.8f, 1.5f);
	}

	private static final class Spin implements EraOneSneakC.Run {
		private int age;

		@Override
		public boolean tick(ServerPlayer p) {
			age++;
			int spun = age - LEAD_TICKS;
			ServerLevel level = IronManComicAccess.level(p);
			if (spun > 0) {
				// sparks off the skates, running round with the turn
				double a = Math.toRadians(p.getYRot() + turn(age));
				for (int i = 0; i < 2; i++) {
					double x = p.getX() + Math.cos(a + i * Math.PI) * 0.7, z = p.getZ() + Math.sin(a + i * Math.PI) * 0.7;
					level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, p.getY() + 0.08, z, 3, 0.08, 0.02, 0.08, 0.12);
					level.sendParticles(GOLD, x, p.getY() + 0.25, z, 2, 0.15, 0.1, 0.15, 0);
				}
			}
			if (spun > 0 && spun % TURN_TICKS == 0) {
				strike(p, level, spun / TURN_TICKS);
			}
			return age < SPIN_TICKS;
		}

		private void strike(ServerPlayer p, ServerLevel level, int turn) {
			boolean last = turn == HITS;
			Vec3 c = p.position().add(0, p.getBbHeight() * 0.5, 0);
			for (LivingEntity e : IronManComicAccess.around(p, c, RADIUS)) {
				Vec3 before = e.getDeltaMovement();
				if (e instanceof IronManHoloDecoyEntity || !IronManComicAccess.hit(p, e, DAMAGE)) {
					continue;
				}
				if (last) {
					IronManComicAccess.shove(e, p.position(), LAST_KNOCK, LAST_LIFT);
				} else {
					// the hit's ordinary knockback would throw them out of reach of the next turn
					e.setDeltaMovement(before);
					e.hurtMarked = true;
				}
				Vec3 at = IronManComicAccess.centre(e);
				level.sendParticles(GOLD, at.x, at.y, at.z, 8, 0.3, 0.35, 0.3, 0);
				level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.25, 0.3, 0.25, 0.25);
				IronManComicAccess.soundAt(level, at, SoundEvents.PLAYER_ATTACK_STRONG, 0.7f, 1.3f);
			}
			IronManSounds.play(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 0.9f + turn * 0.15f);
			IronManSounds.play(p, IronManSounds.BLADE_RING, 0.35f, 1.1f + turn * 0.12f);
			if (last) {
				IronManSounds.play(p, SoundEvents.CHAIN_BREAK, 0.8f, 1.2f);
				IronManComicAccess.ring(level, p.position().add(0, 0.15, 0), RADIUS * 0.8, GOLD, 26);
			}
		}
	}
}
