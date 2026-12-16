package com.projecthero.mod.atlantis.block;

import java.util.UUID;

import org.joml.Vector3f;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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

/**
 * v0.18.7: the Sentry Eye's watch. Every {@link #SCAN_TICKS} it looks for the nearest survival player within {@link #RANGE}
 * it can see (a block ray from the eye to their chest). Locked on: {@link #CHARGE_TICKS} of a dotted amber beam that follows
 * them (and the eye glows); if they are still in sight at the end, {@link #DAMAGE} magic damage, then {@link #COOLDOWN_TICKS}
 * of rest. Losing sight for {@link #LOSE_TICKS} in a row breaks the lock. Not saved (a reloaded eye starts fresh).
 */
public class SentryEyeBlockEntity extends BlockEntity {
	public static final double RANGE = 14.0;
	public static final int SCAN_TICKS = 5;
	public static final int CHARGE_TICKS = 40;
	public static final int COOLDOWN_TICKS = 60;
	public static final int LOSE_TICKS = 10;
	public static final float DAMAGE = 6.0f;
	private static final DustParticleOptions AMBER = new DustParticleOptions(new Vector3f(1.0f, 0.72f, 0.2f), 0.7f);
	private static final DustParticleOptions HOT = new DustParticleOptions(new Vector3f(1.0f, 0.95f, 0.6f), 1.1f);

	private UUID target;
	private int charge;
	private int cooldown;
	private int lost;
	private int clock;
	public int shotsFired;

	public SentryEyeBlockEntity(BlockPos pos, BlockState state) {
		super(AtlantisBlocks.SENTRY_EYE_BE, pos, state);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, SentryEyeBlockEntity be) {
		if (level instanceof ServerLevel server) {
			be.tick(server);
		}
	}

	public boolean locked() {
		return target != null;
	}

	public int charge() {
		return charge;
	}

	/** One server tick (test seam too). */
	public void tick(ServerLevel level) {
		clock++;
		if (cooldown > 0) {
			cooldown--;
			return;
		}
		Vec3 eye = Vec3.atCenterOf(worldPosition);
		if (target == null) {
			if (clock % SCAN_TICKS != 0) {
				return;
			}
			ServerPlayer best = null;
			double bestSq = RANGE * RANGE;
			for (ServerPlayer p : level.players()) {
				if (!valid(p)) {
					continue;
				}
				double d = p.position().add(0, p.getBbHeight() * 0.6, 0).distanceToSqr(eye);
				if (d <= bestSq && sees(level, eye, p)) {
					best = p;
					bestSq = d;
				}
			}
			if (best != null) {
				target = best.getUUID();
				charge = 0;
				lost = 0;
				setLit(level, true);
				level.playSound(null, worldPosition, SoundEvents.GUARDIAN_ATTACK, SoundSource.BLOCKS, 1.0f, 1.3f);
			}
			return;
		}
		ServerPlayer p = level.getPlayerByUUID(target) instanceof ServerPlayer sp ? sp : null;
		if (p == null || !valid(p) || p.position().distanceToSqr(eye) > (RANGE + 2) * (RANGE + 2)) {
			reset(level, 20);
			return;
		}
		Vec3 chest = p.position().add(0, p.getBbHeight() * 0.6, 0);
		boolean seen = sees(level, eye, p);
		lost = seen ? 0 : lost + 1;
		if (lost >= LOSE_TICKS) {
			reset(level, 20);
			return;
		}
		charge++;
		if (seen && charge % 2 == 0) {
			Vec3 d = chest.subtract(eye);
			double len = d.length();
			int dots = (int) Math.min(28, len * 2);
			for (int i = 1; i <= dots; i++) {
				Vec3 at = eye.add(d.scale(i / (double) dots));
				level.sendParticles(charge > CHARGE_TICKS - 10 ? HOT : AMBER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			}
		}
		if (charge >= CHARGE_TICKS) {
			if (seen) {
				p.hurt(level.damageSources().magic(), DAMAGE);
				shotsFired++;
				level.sendParticles(ParticleTypes.FLASH, chest.x, chest.y, chest.z, 1, 0, 0, 0, 0);
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GUARDIAN_HURT, SoundSource.BLOCKS, 1.0f, 0.6f);
			}
			reset(level, COOLDOWN_TICKS);
		}
	}

	private void reset(ServerLevel level, int rest) {
		target = null;
		charge = 0;
		lost = 0;
		cooldown = rest;
		setLit(level, false);
	}

	private void setLit(ServerLevel level, boolean lit) {
		BlockState s = level.getBlockState(worldPosition);
		if (s.is(AtlantisBlocks.SENTRY_EYE) && s.getValue(SentryEyeBlock.LIT) != lit) {
			level.setBlock(worldPosition, s.setValue(SentryEyeBlock.LIT, lit), 3);
		}
	}

	static boolean valid(ServerPlayer p) {
		return p.isAlive() && !p.isCreative() && !p.isSpectator();
	}

	/** A clear block ray from just outside the eye to the player's chest (or head). */
	static boolean sees(ServerLevel level, Vec3 eye, ServerPlayer p) {
		for (double h : new double[] { 0.6, 0.9 }) {
			Vec3 to = p.position().add(0, p.getBbHeight() * h, 0);
			Vec3 dir = to.subtract(eye);
			if (dir.lengthSqr() < 1.0e-4) {
				return true;
			}
			Vec3 from = eye.add(dir.normalize().scale(0.75)); // start outside the eye block itself
			HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			if (hit.getType() == HitResult.Type.MISS) {
				return true;
			}
		}
		return false;
	}
}
