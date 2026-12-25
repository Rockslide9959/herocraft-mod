package com.projecthero.mod.ironman.ability.era1.sneakc;

import java.util.HashSet;
import java.util.Set;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves;
import com.projecthero.mod.network.EraTwoSneakCPayload;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user) Mk VI Suitcase, Sneak + tap C: <b>Flare Burst</b>. The wearer hunches, then a fan of burning flares pops out of the
 * back and hips: everything within {@link #RADIUS} is burnt, and for {@link #DECOY_TICKS} the flares hang behind you and throw off what
 * is shot at you -- arrows and fireballs veer away, homing shots chase a flare and blow up on it.
 */
public final class Mk6FlareBurst {
	public static final String ID = "e2mk6_flare_burst";
	public static final float DAMAGE = 22f;
	public static final double RADIUS = 6.0;
	public static final int BURN_TICKS = 5 * 20;
	public static final double KNOCK = 0.7;
	public static final int COOLDOWN_TICKS = 9 * 20;
	public static final float ENERGY = 20f;
	/** The hunch before they pop. */
	public static final int POP_TICK = 5;
	/** How long the flares throw shots off. */
	public static final int DECOY_TICKS = 3 * 20;
	/** A shot is noticed this far out. */
	public static final double DECOY_RANGE = 14.0;
	/** A shot that would pass this close to you counts as aimed at you. */
	public static final double AIMED_WITHIN = 2.5;
	public static final int POSE_TICKS = 18;
	/** Eight out of the back, six off the hips. */
	public static final int FLARES = 14;
	private static final int BACK = 8;

	private Mk6FlareBurst() {
	}

	public static void registerSneakC() {
		IronManSneakC.register(EraTwoMk6Moves.SUIT, IronManSneakC.tap(ID, COOLDOWN_TICKS, DAMAGE, Items.FIREWORK_STAR, ENERGY), (p, pressed) -> {
			if (pressed) {
				fire(p);
				IronManSneakC.wentOff(p, EraTwoMk6Moves.SUIT);
			}
		});
	}

	static void fire(ServerPlayer p) {
		IronManAbilityFx.play(p, EraTwoSneakC.POSE_FLARES, POSE_TICKS);
		IronManSounds.move(p, IronManSounds.MISSILE_POD, 0.9f, 1.3f);
		EraTwoSneakC.start(p, new Burst(p));
	}

	/** Where flare {@code i} is, {@code t} ticks after the pop, from {@code from} with the wearer facing {@code yaw}. Both sides. */
	public static Vec3 flare(int i, double t, Vec3 from, float yaw) {
		Vec3 back = Vec3.directionFromRotation(0f, yaw).scale(-1), right = back.cross(new Vec3(0, 1, 0));
		double side, up, out;
		if (i < BACK) {
			double a = Math.toRadians(-72 + 144.0 * i / (BACK - 1));
			side = Math.sin(a) * 0.62;
			up = 0.34 + Math.cos(a) * 0.42;
			out = 0.30 + 0.05 * (i % 2);
		} else {
			int k = i - BACK;
			side = (k % 2 == 0 ? 1 : -1) * (0.44 + 0.11 * (k / 2)); // the first pair forward, where the wearer sees them
			up = 0.10 + 0.07 * (k / 2);
			out = -0.62 + 0.38 * (k / 2);
		}
		double glide = (1 - Math.pow(0.88, t)) / 0.12;
		return from.add(back.scale(0.25 + out * glide)).add(right.scale(side * glide)).add(0, up * glide - 0.055 * t, 0);
	}

	private static final class Burst extends EraTwoSneakC.Run {
		private Vec3 from = Vec3.ZERO;
		private float yaw;
		private final Set<Integer> turned = new HashSet<>();

		Burst(ServerPlayer p) {
			super(p, EraTwoMk6Moves.SUIT);
		}

		@Override
		boolean tick(ServerPlayer p, ServerLevel level) {
			if (age < POP_TICK) {
				return true;
			}
			if (age == POP_TICK) {
				from = p.position().add(0, p.getBbHeight() * 0.6, 0);
				yaw = p.getYRot();
				pop(p, level, from);
				EraTwoSneakC.fx(p, EraTwoSneakCPayload.FLARES, from, new Vec3(yaw, EraOneMk34Access.groundAt(p, p.position()).y, 0), 0);
			}
			int t = age - POP_TICK;
			if (t % 12 == 6) {
				IronManSounds.move(p, IronManSounds.FLARE_CRACKLE, 0.5f, 1.2f);
			}
			throwOff(p, level, t);
			return t < DECOY_TICKS;
		}

		/** Everything flying at the wearer that isn't theirs or a squad mate's. */
		private void throwOff(ServerPlayer p, ServerLevel level, int t) {
			Vec3 me = p.position().add(0, p.getBbHeight() * 0.5, 0);
			for (Entity e : level.getEntities(p, p.getBoundingBox().inflate(DECOY_RANGE), e -> e.isAlive() && (e instanceof Projectile || EraTwoMk8Moves.homing(e)))) {
				Entity shooter = e instanceof Projectile pr ? pr.getOwner() : null;
				if (shooter == p || shooter != null && !(shooter instanceof Mob) && !HeroTargets.canHarm(p, shooter)) {
					continue;
				}
				boolean homing = EraTwoMk8Moves.homing(e);
				Vec3 v = e.getDeltaMovement();
				double speed = v.length();
				if (!homing) {
					Vec3 to = me.subtract(e.position());
					if (turned.contains(e.getId()) || speed < 0.1 || v.dot(to) <= 0 || to.cross(v.scale(1 / speed)).length() > AIMED_WITHIN) {
						continue;
					}
					turned.add(e.getId());
					go(e, veer(e, v.scale(1 / speed), me).scale(speed));
					shown(p, level, e);
					continue;
				}
				if (turned.add(e.getId())) {
					shown(p, level, e);
				}
				Vec3 bait = bait(e.position(), me, t);
				if (bait == null) {
					go(e, veer(e, me.subtract(e.position()).normalize(), me).scale(Math.max(0.8, speed)));
					continue;
				}
				Vec3 to = bait.subtract(e.position());
				double d = to.length();
				if (d < 1.2) {
					Vec3 at = e.position();
					e.discard();
					level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
					level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 14, 0.2, 0.2, 0.2, 0.08);
					EraOneMk34Access.soundAt(level, at, IronManSounds.FLARE_HIT, 0.9f, 1.1f);
					continue;
				}
				Vec3 step = to.scale(Math.min(d, Math.max(1.0, speed)) / d);
				e.setPos(e.getX() + step.x, e.getY() + step.y, e.getZ() + step.z);
				go(e, step);
			}
		}

		/** The flare nearest {@code at} that can be reached without crossing the wearer. */
		private Vec3 bait(Vec3 at, Vec3 me, int t) {
			Vec3 best = null;
			for (int i = 0; i < FLARES; i++) {
				Vec3 f = flare(i, t, from, yaw), way = f.subtract(at);
				double len = way.length(), k = len < 1.0e-4 ? 0 : Math.max(0, Math.min(1, me.subtract(at).dot(way) / (len * len)));
				if (me.distanceTo(at.add(way.scale(k))) > 1.4 && (best == null || at.distanceToSqr(f) < at.distanceToSqr(best))) {
					best = f;
				}
			}
			return best;
		}
	}

	private static void shown(ServerPlayer p, ServerLevel level, Entity e) {
		EraTwoSneakC.fx(p, EraTwoSneakCPayload.DECOYED, e.position(), e.getDeltaMovement(), 0);
		EraOneMk34Access.soundAt(level, e.position(), SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.6f, 1.6f);
	}

	private static void go(Entity e, Vec3 v) {
		e.setDeltaMovement(v);
		e.setYRot((float) Math.toDegrees(Math.atan2(v.x, v.z)));
		e.setXRot((float) Math.toDegrees(Math.atan2(v.y, v.horizontalDistance())));
		e.hurtMarked = true;
		e.hasImpulse = true;
	}

	/** {@code way} bent hard to the side it already leans to, and up. */
	private static Vec3 veer(Entity e, Vec3 way, Vec3 me) {
		Vec3 side = way.cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : side.normalize();
		double lean = e.position().subtract(me).dot(side);
		if (Math.abs(lean) < 0.05) {
			lean = e.getId() % 2 == 0 ? 1 : -1;
		}
		return way.scale(0.35).add(side.scale(Math.signum(lean))).add(0, 0.35, 0).normalize();
	}

	/** The pop: burns everything round the wearer. Returns how many were hit. */
	private static int pop(ServerPlayer p, ServerLevel level, Vec3 c) {
		int n = 0;
		for (LivingEntity e : EraOneMk34Access.around(p, c, RADIUS)) {
			if (EraOneMk34Access.burn(p, e, DAMAGE, BURN_TICKS)) {
				EraOneMk34Access.shove(e, p.position(), KNOCK, 0.2);
				Vec3 at = EraOneMk34Access.centre(e);
				level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 10, 0.25, 0.4, 0.25, 0.04);
				n++;
			}
		}
		Vec3 back = c.subtract(EraTwoSneakC.flat(p).scale(1.6)); // not in the wearer's own face
		level.sendParticles(ParticleTypes.LARGE_SMOKE, back.x, back.y, back.z, 10, 0.4, 0.3, 0.4, 0.02);
		IronManSounds.move(p, IronManSounds.FLARE_LAUNCH, 1.2f, 0.85f);
		IronManSounds.move(p, IronManSounds.FLARE_CRACKLE, 1.0f, 1.0f);
		EraOneMk34Access.sound(p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.9f, 0.8f);
		return n;
	}
}
