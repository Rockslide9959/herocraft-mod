package com.projecthero.mod.ironman.ability.era1.sneakc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.IronManComicAccess;
import com.projecthero.mod.ironman.ability.IronManSneakC;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user) the Mk III's Sneak+C, <b>Shock Burst</b>: the suit runs on electricity (rain and lightning charge it), and this lets
 * it out. After a short gather, arcs leap to the {@link #ARCS} nearest enemies he has a clear line to, and each arc jumps on up to
 * {@link #JUMPS} more times, weaker every time ({@link #DAMAGE}). Nothing is struck twice. It picks its own targets, so it only goes
 * for enemies -- never villagers or animals.
 */
public final class Mk3ShockBurst {
	public static final String SUIT = "mark_iii";
	public static final String ID = "e1mk3_shock_burst";
	/** First strike, first jump, second jump. */
	private static final float[] BY_HOP = { 22f, 17f, 12f };
	public static final float DAMAGE = BY_HOP[0];
	public static final int ARCS = 3;
	public static final int JUMPS = 2;
	public static final int COOLDOWN_TICKS = 12 * 20;
	public static final float ENERGY = 25f;
	public static final double RANGE = 8.0;
	public static final double JUMP_RANGE = 5.0;
	public static final int GATHER_TICKS = 7;
	/** Ticks between one jump and the next, so you can watch it travel. */
	public static final int JUMP_TICKS = 3;
	public static final int SLOW_TICKS = 20;
	private static final int POSE_TICKS = GATHER_TICKS + JUMPS * JUMP_TICKS + 10;

	private Mk3ShockBurst() {
	}

	/** Damage of an arc that has already jumped {@code hop} times. */
	public static float damageAt(int hop) {
		return BY_HOP[hop];
	}

	static void register() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(ID, COOLDOWN_TICKS, DAMAGE, Items.LIGHTNING_ROD, ENERGY), (p, pressed) -> {
			if (pressed) {
				go(p);
			}
		});
	}

	private static void go(ServerPlayer p) {
		IronManSneakC.wentOff(p, SUIT);
		EraOneSneakC.start(p, SUIT, new Burst());
		IronManComicAccess.pose(p, EraOneSneakC.POSE_SHOCK_BURST, POSE_TICKS);
		IronManSounds.play(p, IronManSounds.SURGE_CRACKLE, 0.9f, 0.8f);
	}

	private static final class Burst implements EraOneSneakC.Run {
		private final Set<Integer> struck = new HashSet<>();
		private List<LivingEntity> heads = new ArrayList<>();
		private int age;

		@Override
		public boolean tick(ServerPlayer p) {
			age++;
			ServerLevel level = IronManComicAccess.level(p);
			if (age < GATHER_TICKS) {
				Vec3 c = p.position().add(0, 1.0, 0);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 3 + age, 0.5, 0.6, 0.5, 0.05);
				return true;
			}
			int hop = (age - GATHER_TICKS) / JUMP_TICKS;
			if ((age - GATHER_TICKS) % JUMP_TICKS != 0) {
				return true;
			}
			if (hop == 0) {
				burst(p, level);
			} else {
				jump(p, level, hop);
			}
			return hop < JUMPS && !heads.isEmpty();
		}

		private void burst(ServerPlayer p, ServerLevel level) {
			Vec3 chest = IronManComicAccess.chest(p);
			for (LivingEntity e : nearest(p, chest, RANGE, ARCS)) {
				strike(p, level, chest, e, 0);
			}
			// what finds no enemy earths itself in the ground around him
			for (int i = heads.size(); i < ARCS; i++) {
				double a = Math.toRadians(p.getYRot() + 60 + i * 120);
				Vec3 g = EraOneSneakC.groundAt(p, p.position().add(Math.cos(a) * 2.2, 0, Math.sin(a) * 2.2));
				IronManComicAccess.drawBeam(p, chest, g, EraOneSneakC.BEAM_SHOCK);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, g.x, g.y + 0.1, g.z, 8, 0.1, 0.05, 0.1, 0.15);
			}
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, chest.x, chest.y, chest.z, 40, 0.4, 0.5, 0.4, 0.5);
			IronManSounds.play(p, IronManSounds.SURGE_PULSE, 1.1f, 1.2f);
			IronManSounds.play(p, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.5f, 1.7f);
		}

		private void jump(ServerPlayer p, ServerLevel level, int hop) {
			List<LivingEntity> from = heads;
			heads = new ArrayList<>();
			for (LivingEntity h : from) {
				Vec3 at = IronManComicAccess.centre(h);
				for (LivingEntity next : nearest(p, at, JUMP_RANGE, 1)) {
					strike(p, level, at, next, hop);
				}
			}
		}

		private void strike(ServerPlayer p, ServerLevel level, Vec3 from, LivingEntity e, int hop) {
			struck.add(e.getId());
			heads.add(e);
			Vec3 at = IronManComicAccess.centre(e);
			IronManComicAccess.drawBeam(p, from, at, EraOneSneakC.BEAM_SHOCK);
			if (IronManComicAccess.hit(p, e, damageAt(hop))) {
				AbilityHelpers.applyControl(e, MobEffects.MOVEMENT_SLOWDOWN, SLOW_TICKS, 2);
			}
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 16, 0.3, 0.4, 0.3, 0.25);
			IronManComicAccess.soundAt(level, at, IronManSounds.REPULSOR_ZAP, 0.9f, 1.3f + hop * 0.25f);
		}

		/** The nearest {@code n} enemies not struck yet with a clear line from {@code from}. */
		private List<LivingEntity> nearest(ServerPlayer p, Vec3 from, double range, int n) {
			List<LivingEntity> all = new ArrayList<>(com.projecthero.mod.ironman.IronManTargetFilter.around(p, from, range));
			all.removeIf(e -> e == p || struck.contains(e.getId()) || !clear(p, from, IronManComicAccess.centre(e)));
			all.sort(Comparator.comparingDouble(e -> IronManComicAccess.centre(e).distanceToSqr(from)));
			return all.size() > n ? all.subList(0, n) : all;
		}
	}

	private static boolean clear(ServerPlayer p, Vec3 a, Vec3 b) {
		return p.level().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
	}
}
