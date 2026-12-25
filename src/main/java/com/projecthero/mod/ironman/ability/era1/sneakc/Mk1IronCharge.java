package com.projecthero.mod.ironman.ability.era1.sneakc;

import java.util.HashSet;
import java.util.Set;

import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.IronManComicAccess;
import com.projecthero.mod.ironman.ability.IronManSneakC;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user) the Mk I's Sneak+C, <b>Iron Charge</b>: the boiler builds for a moment, then the suit puts its head down and barges
 * {@link #BLOCKS} blocks straight ahead, stamping, sparking and venting steam. Everything on the line takes {@link #DAMAGE} once and
 * is knocked aside. It stops dead at a wall. Slow and heavy on purpose -- the Mk II's Skate Charge is the fast one.
 */
public final class Mk1IronCharge {
	public static final String SUIT = "mark_1";
	public static final String ID = "e1mk1_iron_charge";
	public static final float DAMAGE = 18f;
	public static final int COOLDOWN_TICKS = 9 * 20;
	public static final float ENERGY = 20f;
	public static final double BLOCKS = 8.0;
	/** The lean-in before he moves, then this many blocks a tick. */
	public static final int WINDUP_TICKS = 6;
	public static final double SPEED = 0.6;
	/** How far either side of the line it reaches. */
	public static final double WIDTH = 1.2;
	public static final double KNOCK = 1.5;
	public static final double LIFT = 0.4;
	/** A footfall every this many ticks. */
	private static final int STRIDE_TICKS = 4;
	/** How long the run itself takes. */
	public static final int BLOCKS_TICKS = (int) Math.ceil(BLOCKS / SPEED);
	/** The body lags its server clock a little: up to this many ticks more to finish the distance. */
	private static final int CATCH_UP_TICKS = 4;
	private static final int POSE_TICKS = WINDUP_TICKS + BLOCKS_TICKS + CATCH_UP_TICKS + 3;

	private Mk1IronCharge() {
	}

	static void register() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(ID, COOLDOWN_TICKS, DAMAGE, Items.RAW_IRON_BLOCK, ENERGY), (p, pressed) -> {
			if (pressed) {
				go(p);
			}
		});
	}

	private static void go(ServerPlayer p) {
		IronManSneakC.wentOff(p, SUIT);
		EraOneSneakC.start(p, SUIT, new Charge());
		IronManComicAccess.pose(p, EraOneSneakC.POSE_IRON_CHARGE, POSE_TICKS);
		IronManSounds.move(p, IronManSounds.SERVO, 1.0f, 0.5f);
		IronManSounds.play(p, SoundEvents.FIRE_EXTINGUISH, 0.7f, 0.5f);
		steam(p, EraOneSneakC.flatLook(p), 8);
	}

	private static final class Charge implements EraOneSneakC.Run {
		private final Set<Integer> hit = new HashSet<>();
		private int age;
		private Vec3 from;
		private Vec3 dir;
		private double len;
		private boolean wall;

		@Override
		public boolean tick(ServerPlayer p) {
			age++;
			if (age < WINDUP_TICKS) {
				return true;
			}
			if (age == WINDUP_TICKS) {
				dir = EraOneSneakC.flatLook(p);
				from = p.position();
				double knee = IronManComicAccess.wallDistance(p, from.add(0, 0.7, 0), dir, BLOCKS + 0.5);
				double chest = IronManComicAccess.wallDistance(p, from.add(0, 1.4, 0), dir, BLOCKS + 0.5);
				double free = Math.min(knee, chest) - 0.4;
				wall = free < BLOCKS;
				len = Math.max(0.0, Math.min(BLOCKS, free));
				IronManSounds.move(p, IronManSounds.THRUSTER, 0.9f, 0.6f);
				IronManSounds.play(p, SoundEvents.RAVAGER_ROAR, 0.35f, 0.6f);
			}
			int step = age - WINDUP_TICKS + 1;
			double a = Math.min(len, (step - 1) * SPEED);
			double b = Math.min(len, step * SPEED);
			ServerLevel level = IronManComicAccess.level(p);
			// the line is timed by the charge's own clock, so ping never changes what it hits; the height is wherever he really is
			Vec3 pa = at(p, a);
			Vec3 pb = at(p, b).add(dir.scale(0.6));
			for (LivingEntity e : IronManComicAccess.along(p, pa, pb, WIDTH)) {
				if (hit.add(e.getId())) {
					strike(p, level, e);
				}
			}
			p.resetFallDistance();
			steam(p, dir, 2);
			if (step % STRIDE_TICKS == 1) {
				footfall(p, level);
			}
			double fall = Math.min(p.getDeltaMovement().y, 0.0);
			if (b >= len - 1.0e-3) {
				double left = len - p.position().subtract(from).dot(dir);
				if (left > 0.3 && step < Math.ceil(len / SPEED) + CATCH_UP_TICKS) {
					double v = Math.min(SPEED, left);
					IronManComicAccess.launch(p, new Vec3(dir.x * v, fall, dir.z * v));
					return true;
				}
				IronManComicAccess.launch(p, new Vec3(dir.x * 0.08, fall, dir.z * 0.08));
				stop(p, level);
				return false;
			}
			IronManComicAccess.launch(p, new Vec3(dir.x * SPEED, fall, dir.z * SPEED));
			return true;
		}

		private Vec3 at(ServerPlayer p, double along) {
			return new Vec3(from.x + dir.x * along, p.getY() + 0.9, from.z + dir.z * along);
		}

		/** Knocked off the line to whichever side it stands on. */
		private void strike(ServerPlayer p, ServerLevel level, LivingEntity e) {
			if (!IronManComicAccess.hit(p, e, DAMAGE)) {
				return;
			}
			Vec3 side = new Vec3(-dir.z, 0, dir.x);
			double s = e.position().subtract(from).dot(side) < 0 ? -1 : 1;
			double keep = 1.0 - Math.min(0.9, e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			e.setDeltaMovement(side.scale(s * KNOCK).add(dir.scale(0.5)).scale(keep).add(0, LIFT * keep, 0));
			e.hurtMarked = true;
			e.hasImpulse = true;
			Vec3 c = IronManComicAccess.centre(e);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 14, 0.25, 0.3, 0.25, 0.35);
			level.sendParticles(ParticleTypes.LAVA, c.x, c.y, c.z, 3, 0.2, 0.2, 0.2, 0);
			level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 12, 0.3, 0.3, 0.3, 0.3);
			IronManComicAccess.soundAt(level, c, SoundEvents.ANVIL_LAND, 0.6f, 0.55f);
			IronManComicAccess.soundAt(level, c, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.1f, 0.6f);
		}

		private void stop(ServerPlayer p, ServerLevel level) {
			footfall(p, level);
			steam(p, dir, 12);
			IronManSounds.play(p, SoundEvents.FIRE_EXTINGUISH, 0.8f, 0.6f);
			if (wall) {
				Vec3 at = p.position().add(dir.scale(0.6)).add(0, 1.3, 0);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 20, 0.2, 0.3, 0.2, 0.3);
				IronManComicAccess.soundAt(level, at, SoundEvents.ANVIL_LAND, 0.9f, 0.45f);
			}
		}
	}

	/** One iron boot coming down: the ground jumps, sparks scrape off the sole. */
	private static void footfall(ServerPlayer p, ServerLevel level) {
		BlockState ground = level.getBlockState(BlockPos.containing(p.getX(), p.getY() - 0.3, p.getZ()));
		if (!ground.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), p.getX(), p.getY() + 0.05, p.getZ(), 14, 0.35, 0.05, 0.35, 0.12);
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 0.1, p.getZ(), 8, 0.3, 0.02, 0.3, 0.18);
		IronManSounds.play(p, IronManSounds.MK1_CLUNK, 1.0f, 0.75f);
		IronManSounds.play(p, SoundEvents.IRON_GOLEM_STEP, 1.2f, 0.5f);
	}

	/** Steam out of the back plates, never into the wearer's own view. */
	private static void steam(ServerPlayer p, Vec3 dir, int n) {
		Vec3 back = p.position().add(dir.scale(-0.55)).add(0, 1.35, 0);
		ServerLevel level = IronManComicAccess.level(p);
		level.sendParticles(ParticleTypes.CLOUD, back.x, back.y, back.z, n, 0.18, 0.15, 0.18, 0.04);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, back.x, back.y + 0.2, back.z, Math.max(1, n / 4), 0.12, 0.05, 0.12, 0.01);
	}
}
