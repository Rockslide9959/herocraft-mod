package com.projecthero.mod.kree.block;

import com.projecthero.mod.kree.KreeShip;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.7: the plasma turret's brain. Looks every {@link #SCAN_TICKS} for the nearest survival player in sight within
 * {@link #RANGE}; locks on for {@link #CHARGE_TICKS} (a rising hum, sparks at the muzzle), fires one bolt
 * ({@link #DAMAGE}) at where they stand, then rests {@link #COOLDOWN_TICKS}. Breaking line of sight during the lock-on
 * cancels the shot. Nothing is saved (a reloaded turret just starts looking again).
 */
public class PlasmaTurretBlockEntity extends BlockEntity {
	public static final double RANGE = 14.0;
	public static final int SCAN_TICKS = 5;
	public static final int CHARGE_TICKS = 14;
	public static final int COOLDOWN_TICKS = 30;
	public static final float DAMAGE = 5.0f;
	public static final float SPEED = 1.3f;
	private static final DustParticleOptions SPARK = new DustParticleOptions(new Vector3f(0.55f, 1.0f, 0.45f), 0.9f);

	private int charge;
	private int cooldown;
	private ServerPlayer locked;
	public int shotsFired;

	public PlasmaTurretBlockEntity(BlockPos pos, BlockState state) {
		super(KreeBlocks.TURRET_BE, pos, state);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, PlasmaTurretBlockEntity be) {
		if (level instanceof ServerLevel server) {
			be.tick(server, pos);
		}
	}

	public boolean locked() {
		return locked != null;
	}

	void tick(ServerLevel level, BlockPos pos) {
		if (cooldown > 0) {
			cooldown--;
			return;
		}
		Vec3 muzzle = Vec3.atCenterOf(pos);
		if (locked != null) {
			if (!valid(level, muzzle, locked)) {
				locked = null;
				charge = 0;
				return;
			}
			charge++;
			if (charge % 4 == 1) {
				level.sendParticles(SPARK, muzzle.x, muzzle.y, muzzle.z, 3, 0.3, 0.3, 0.3, 0.0);
			}
			if (charge >= CHARGE_TICKS) {
				Vec3 at = locked.position().add(0, locked.getBbHeight() * 0.55, 0);
				Vec3 from = muzzle.add(at.subtract(muzzle).normalize().scale(0.75));
				KreeShip.fireBolt(level, null, from, at, SPEED, 1.5f, DAMAGE);
				level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.HOSTILE, 1.0f, 1.6f);
				shotsFired++;
				locked = null;
				charge = 0;
				cooldown = COOLDOWN_TICKS;
			}
			return;
		}
		if (level.getGameTime() % SCAN_TICKS != Math.floorMod(pos.asLong(), SCAN_TICKS)) {
			return;
		}
		ServerPlayer best = null;
		double bestD = RANGE * RANGE;
		for (ServerPlayer p : level.players()) {
			double d = p.distanceToSqr(muzzle);
			if (d < bestD && valid(level, muzzle, p)) {
				best = p;
				bestD = d;
			}
		}
		if (best != null) {
			locked = best;
			charge = 0;
			level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 0.8f, 1.8f);
		}
	}

	/** A live survival player within range and in sight of the muzzle. */
	static boolean valid(ServerLevel level, Vec3 muzzle, ServerPlayer p) {
		if (!p.isAlive() || p.isRemoved() || p.isCreative() || p.isSpectator() || p.level() != level) {
			return false;
		}
		Vec3 eye = p.getEyePosition();
		if (eye.distanceToSqr(muzzle) > RANGE * RANGE) {
			return false;
		}
		Vec3 dir = eye.subtract(muzzle).normalize();
		Vec3 start = muzzle.add(dir.scale(0.75)); // out of the turret's own block
		return level.clip(new ClipContext(start, eye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
	}
}
