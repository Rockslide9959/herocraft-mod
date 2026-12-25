package com.projecthero.mod.ironman.ability.era3.sneakc;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManBlockBreak;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;
import com.projecthero.mod.ironman.suit.EraThree;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Mk XV Hulkbuster V2, Sneak + C: <b>Grab and Hurl</b>. One hand takes the enemy in front, holds them up over the helmet and throws
 * them where the wearer looks by then, flat and fast. They bowl over whoever is in the way and are hurt by what stops them, more by a wall
 * (which cracks if terrain damage and mobGriefing are on). A boss, or anything too big for the hand, is squeezed three times instead.
 * Unlike Wrecking Ball nothing is slammed: it is a straight, aimed throw. Between Wrecking Ball (60) and Piledriver (74).
 */
public final class Mk15HulkbusterHurl {
	public static final String SUIT = EraThree.HULKBUSTER, ID = "e3hb2_grab_and_hurl";
	public static final double REACH = 6.0;
	/** The grip, what stops them, more if that is a wall, and whoever they hit. */
	public static final float GRAB_DAMAGE = 12f, DAMAGE = 40f, WALL_DAMAGE = 14f, BOWL_DAMAGE = 26f;
	public static final float SQUEEZE_DAMAGE = 22f;
	public static final int SQUEEZES = 3, SQUEEZE_FIRST = 8, SQUEEZE_EVERY = 7;
	public static final float ENERGY = 55f;
	public static final int COOLDOWN_TICKS = 12 * 20;
	/** The hand closes, they are overhead, they are thrown. */
	public static final int GRAB_TICK = 5, UP_TICK = 13, THROW_TICK = 24;
	/** Blocks a tick, how long they fly at most, and how far around the landing hurts. */
	public static final double SPEED = 2.2, RADIUS = 2.8;
	public static final int FLY_TICKS = 24;
	/** Wider or taller than this doesn't fit the hand. */
	public static final double MAX_WIDTH = 2.6, MAX_HEIGHT = 4.2;

	private Mk15HulkbusterHurl() {
	}

	static void register() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(ID, COOLDOWN_TICKS, DAMAGE, Items.PISTON, ENERGY), EraThreeSneakC.onPress(Mk15HulkbusterHurl::press));
	}

	public static boolean tooBig(LivingEntity e) {
		return EraOneMk5Moves.boss(e) || e.getBbWidth() > MAX_WIDTH || e.getBbHeight() > MAX_HEIGHT;
	}

	private static void press(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, REACH);
		if (t == null) { // the suit's eyes are over a zombie's head
			List<LivingEntity> in = EraOneMk34Access.cone(p, p.position().add(0, 1.4, 0), EraThreeSneakC.facing(p), REACH, 40.0);
			t = in.isEmpty() ? null : in.get(0);
		}
		if (t == null) {
			EraThreeSneakC.say(p, "no_grab");
			return;
		}
		boolean big = tooBig(t);
		EraOneMk34Access.pose(p, big ? EraThreeSneakC.POSE_SQUEEZE : EraThreeSneakC.POSE_HURL,
				big ? SQUEEZE_FIRST + (SQUEEZES - 1) * SQUEEZE_EVERY + 9 : THROW_TICK + 10);
		IronManSounds.play(p, IronManSounds.SERVO, 1.2f, 0.7f);
		EraThreeSneakC.start(p, SUIT, big ? new Squeeze(t.getId()) : new Hurl(t.getId()));
	}

	private static LivingEntity victim(ServerPlayer p, int id, double reach) {
		return p.level().getEntity(id) instanceof LivingEntity e && e.isAlive() && e.distanceTo(p) <= reach && HeroTargets.canHarm(p, e) ? e : null;
	}

	private static final class Squeeze implements EraThreeSneakC.Run {
		private final int id;
		private int tick;

		Squeeze(int id) {
			this.id = id;
		}

		@Override
		public boolean tick(ServerPlayer p) {
			LivingEntity t = victim(p, id, REACH + 8);
			if (t == null) {
				return false;
			}
			int n = ++tick - SQUEEZE_FIRST;
			if (n < 0 || n % SQUEEZE_EVERY != 0) {
				return true;
			}
			int crush = n / SQUEEZE_EVERY;
			EraOneMk34Access.hit(p, t, SQUEEZE_DAMAGE);
			t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SQUEEZE_EVERY + 3, 2, false, false), p);
			// where the hands are: on the side of it that faces the suit
			Vec3 c = EraOneMk34Access.centre(t), to = EraThreeSneakC.flat(p.position().subtract(t.position()));
			Vec3 at = new Vec3(c.x, Math.min(c.y, p.getY() + 2.4), c.z).add(to.scale(t.getBbWidth() / 2));
			ServerLevel level = p.serverLevel();
			level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 24, 0.5, 0.5, 0.5, 0.5);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 16, 0.5, 0.5, 0.5, 0.2);
			EraOneMk34Access.soundAt(level, at, IronManSounds.CLAMP, 1.4f, 0.75f - crush * 0.1f);
			EraOneMk34Access.soundAt(level, at, SoundEvents.ANVIL_PLACE, 0.8f, 0.6f - crush * 0.05f);
			return crush < SQUEEZES - 1;
		}
	}

	private static final class Hurl implements EraThreeSneakC.Run {
		private final int id;
		private final Set<Integer> hit = new HashSet<>();
		private int tick;
		private Vec3 from = Vec3.ZERO;
		private Vec3 flying;

		Hurl(int id) {
			this.id = id;
			hit.add(id);
		}

		@Override
		public boolean tick(ServerPlayer p) {
			tick++;
			if (flying != null) {
				return fly(p);
			}
			LivingEntity t = victim(p, id, 14);
			if (t == null) {
				return false;
			}
			if (tick < GRAB_TICK) {
				return true;
			}
			ServerLevel level = p.serverLevel();
			if (tick == GRAB_TICK) {
				t.stopRiding();
				from = t.position();
				EraOneMk34Access.hit(p, t, GRAB_DAMAGE);
				EraOneMk34Access.soundAt(level, t.position(), IronManSounds.CLAMP, 1.4f, 0.6f);
				if (!t.isAlive()) {
					return false;
				}
			}
			float k = Math.min(1f, (tick - GRAB_TICK) / (float) (UP_TICK - GRAB_TICK));
			k = k * k * (3f - 2f * k);
			carry(t, spot(p, t, k));
			if (tick < THROW_TICK) {
				return true;
			}
			LivingEntity aimed = EraOneMk34Access.target(p, 48.0);
			Vec3 at = aimed != null && aimed != t ? EraOneMk34Access.centre(aimed) : p.getEyePosition().add(p.getLookAngle().scale(
					Math.max(3.0, EraOneMk34Access.wallDistance(p, p.getEyePosition(), p.getLookAngle(), 48.0))));
			flying = at.subtract(EraOneMk34Access.centre(t)).normalize().scale(SPEED);
			tick = 0;
			EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.5f, 0.5f);
			EraOneMk34Access.sound(p, IronManSounds.FLIGHT_BURST, 0.9f, 0.8f);
			return true;
		}

		/** From where they stood ({@code k} = 0) to over the helmet; with no room up there, in front of the chest. */
		private Vec3 spot(ServerPlayer p, LivingEntity t, float k) {
			Vec3 f = EraThreeSneakC.facing(p), right = new Vec3(-f.z, 0, f.x);
			Vec3 up = p.position().add(f.scale(0.5)).add(right.scale(0.8)).add(0, p.getBbHeight() + 0.15, 0);
			if (!free(t, up)) {
				up = p.position().add(f.scale(1.6 + t.getBbWidth() / 2)).add(0, 1.2, 0);
			}
			// up in front of the suit, not through it
			Vec3 mid = p.position().add(f.scale(2.0 + t.getBbWidth() / 2)).add(right.scale(0.8)).add(0, 1.6, 0);
			Vec3 at = from.lerp(mid, k).lerp(mid.lerp(up, k), k);
			return free(t, at) ? at : t.position();
		}

		private static boolean free(LivingEntity t, Vec3 at) {
			return t.level().noCollision(t, t.getBoundingBox().move(at.subtract(t.position())).deflate(0.05));
		}

		private static void carry(LivingEntity t, Vec3 at) {
			if (t instanceof ServerPlayer sp) {
				sp.connection.teleport(at.x, at.y, at.z, sp.getYRot(), sp.getXRot());
			} else {
				t.teleportTo(at.x, at.y, at.z);
			}
			t.setDeltaMovement(Vec3.ZERO);
			t.resetFallDistance();
			if (t instanceof Mob m) {
				m.getNavigation().stop();
			}
		}

		private boolean fly(ServerPlayer p) {
			LivingEntity t = victim(p, id, 90);
			if (t == null) {
				return false;
			}
			Vec3 a = EraOneMk34Access.centre(t);
			if (tick > 5) {
				flying = flying.add(0, -0.07, 0);
			}
			boolean wall, stopped;
			if (t instanceof ServerPlayer) { // a player's own game moves them
				t.setDeltaMovement(flying);
				t.hurtMarked = true;
				wall = tick > 2 && t.horizontalCollision;
			} else {
				t.setDeltaMovement(Vec3.ZERO);
				t.move(MoverType.SELF, flying);
				wall = t.horizontalCollision;
			}
			stopped = wall || tick > 1 && (t.verticalCollision || t.onGround()) || tick >= FLY_TICKS;
			t.resetFallDistance();
			Vec3 b = EraOneMk34Access.centre(t);
			ServerLevel level = p.serverLevel();
			level.sendParticles(ParticleTypes.CLOUD, b.x, b.y, b.z, 4, 0.2, 0.3, 0.2, 0.02);
			level.sendParticles(ParticleTypes.CRIT, b.x, b.y, b.z, 5, 0.3, 0.4, 0.3, 0.1);
			for (LivingEntity e : b.distanceToSqr(a) < 0.01 ? EraOneMk34Access.around(p, b, 1.2) : EraOneMk34Access.along(p, a, b, 1.2)) {
				bowl(p, e, a);
			}
			if (!stopped) {
				return true;
			}
			for (LivingEntity e : EraOneMk34Access.around(p, b, RADIUS)) {
				bowl(p, e, b);
			}
			EraOneMk34Access.hit(p, t, wall ? DAMAGE + WALL_DAMAGE : DAMAGE);
			t.setDeltaMovement(flying.scale(wall ? -0.12 : 0.15).add(0, 0.25, 0));
			t.hurtMarked = true;
			EraOneMk34Access.groundRing(level, t.position(), RADIUS * 0.6, 16);
			level.sendParticles(ParticleTypes.EXPLOSION, b.x, b.y, b.z, 2, 0.4, 0.3, 0.4, 0);
			EraOneMk34Access.soundAt(level, b, SoundEvents.GENERIC_EXPLODE, 1.0f, 0.9f);
			EraOneMk34Access.soundAt(level, b, SoundEvents.ANVIL_LAND, 1.0f, 0.6f);
			if (wall && AbilityHelpers.canGrief() && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
				IronManBlockBreak.breakCluster(level, p, BlockPos.containing(b.add(flying.normalize().scale(t.getBbWidth() / 2 + 0.6))), 1);
			}
			return false;
		}

		private void bowl(ServerPlayer p, LivingEntity e, Vec3 from) {
			if (hit.add(e.getId()) && EraOneMk34Access.hit(p, e, BOWL_DAMAGE)) {
				EraOneMk34Access.shove(e, from, 1.1, 0.45);
				EraOneMk34Access.soundAt(p.serverLevel(), e.position(), IronManSounds.PUNCH, 1.1f, 0.7f);
			}
		}
	}
}
