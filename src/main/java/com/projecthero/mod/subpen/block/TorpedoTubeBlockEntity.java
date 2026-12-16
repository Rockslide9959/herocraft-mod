package com.projecthero.mod.subpen.block;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the torpedo tube's brain. Every {@link #SCAN_TICKS} it looks down its lane (straight out of its face, up to
 * {@link #RANGE}, {@link #LANE} either side of the axis, clear line) for a survival / adventure player; on a find it
 * warns for {@link #WARN_TICKS}, then fires: the torpedo runs {@link #SPEED} blocks a tick and bursts on the first
 * living thing within {@link #HIT_RADIUS} of it or on the first wall -- {@link #DAMAGE} to everything within
 * {@link #BLAST_RADIUS} (less with distance) and a shove; no block damage. Then rests {@link #REST_TICKS}.
 * All transient (nothing saved; no static state).
 */
public class TorpedoTubeBlockEntity extends BlockEntity {
	public static final double RANGE = 18.0;
	public static final double LANE = 1.1;
	public static final int SCAN_TICKS = 5;
	public static final int WARN_TICKS = 20;
	public static final int REST_TICKS = 70;
	public static final double SPEED = 0.9;
	public static final double HIT_RADIUS = 0.9;
	public static final double BLAST_RADIUS = 3.0;
	public static final float DAMAGE = 10f;

	private int cooldown = 20;
	private int warn = -1;
	private Vec3 torpedo;
	private double travelled;
	private int fired;

	public TorpedoTubeBlockEntity(BlockPos pos, BlockState state) {
		super(SubPenBlocks.TUBE_BE, pos, state);
	}

	/** Test seam: torpedoes fired since load. */
	public int fired() {
		return fired;
	}

	public boolean torpedoLive() {
		return torpedo != null;
	}

	private Direction facing() {
		BlockState s = getBlockState();
		return s.hasProperty(HorizontalDirectionalBlock.FACING) ? s.getValue(HorizontalDirectionalBlock.FACING) : Direction.NORTH;
	}

	/** The muzzle: just outside the tube's face, at its centre. */
	public Vec3 muzzle() {
		Direction f = facing();
		return Vec3.atCenterOf(worldPosition).add(f.getStepX() * 0.62, 0, f.getStepZ() * 0.62);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, TorpedoTubeBlockEntity be) {
		if (level instanceof ServerLevel server) {
			be.tick(server);
		}
	}

	void tick(ServerLevel level) {
		if (torpedo != null) {
			fly(level);
			return;
		}
		if (warn >= 0) {
			Vec3 m = muzzle();
			if (warn % 4 == 0) {
				level.sendParticles(level.getFluidState(BlockPos.containing(m)).isEmpty() ? ParticleTypes.SMOKE : ParticleTypes.BUBBLE,
						m.x, m.y, m.z, 4, 0.15, 0.15, 0.15, 0.02);
			}
			if (warn == WARN_TICKS / 2) {
				level.playSound(null, worldPosition, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.0f, 0.5f);
			}
			if (--warn < 0) {
				fire(level);
			}
			return;
		}
		if (cooldown > 0) {
			cooldown--;
			return;
		}
		if (level.getGameTime() % SCAN_TICKS != 0) {
			return;
		}
		if (playerInLane(level) != null) {
			armNow(level);
		}
	}

	/** Starts the warning now (tests / the harness). */
	public void armNow(ServerLevel level) {
		warn = WARN_TICKS;
		level.playSound(null, worldPosition, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.6f, 0.5f);
		level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.2f, 0.6f);
	}

	ServerPlayer playerInLane(ServerLevel level) {
		Direction f = facing();
		Vec3 m = muzzle();
		Vec3 axis = new Vec3(f.getStepX(), 0, f.getStepZ());
		for (ServerPlayer p : level.players()) {
			if (!p.gameMode.isSurvival() || !p.isAlive()) {
				continue;
			}
			Vec3 to = p.position().add(0, p.getBbHeight() * 0.5, 0).subtract(m);
			double along = to.dot(axis);
			if (along < 0 || along > RANGE) {
				continue;
			}
			Vec3 side = to.subtract(axis.scale(along));
			if (Math.abs(side.y) > 1.6 || Math.hypot(side.x, side.z) > LANE) {
				continue;
			}
			Vec3 target = m.add(axis.scale(along));
			if (level.clip(new ClipContext(m, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) {
				return p;
			}
		}
		return null;
	}

	void fire(ServerLevel level) {
		torpedo = muzzle();
		travelled = 0;
		fired++;
		level.playSound(null, worldPosition, SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.HOSTILE, 1.6f, 0.6f);
		level.playSound(null, worldPosition, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.0f, 0.5f);
	}

	private void fly(ServerLevel level) {
		Direction f = facing();
		Vec3 step = new Vec3(f.getStepX(), 0, f.getStepZ()).scale(SPEED);
		Vec3 next = torpedo.add(step);
		boolean wet = !level.getFluidState(BlockPos.containing(torpedo)).isEmpty();
		level.sendParticles(wet ? ParticleTypes.BUBBLE : ParticleTypes.SMOKE, torpedo.x, torpedo.y, torpedo.z, 3, 0.08, 0.08, 0.08, 0.01);
		level.sendParticles(ParticleTypes.FLAME, torpedo.x - step.x, torpedo.y, torpedo.z - step.z, 1, 0.02, 0.02, 0.02, 0.0);
		List<LivingEntity> hit = level.getEntitiesOfClass(LivingEntity.class, new AABB(torpedo, next).inflate(HIT_RADIUS),
				e -> e.isAlive() && !(e instanceof Player p && (p.isCreative() || p.isSpectator())));
		boolean wall = level.clip(new ClipContext(torpedo, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
				net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() == HitResult.Type.BLOCK;
		travelled += SPEED;
		if (!hit.isEmpty() || wall || travelled > RANGE + 2) {
			burst(level, torpedo);
			torpedo = null;
			cooldown = REST_TICKS;
			return;
		}
		torpedo = next;
	}

	/** A torpedo bursts at {@code at}. Returns how many were caught in it. */
	public static int burst(ServerLevel level, Vec3 at) {
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.0f, 0.8f);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.4, 0.4, 0.4, 0.0);
		level.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y, at.z, 30, 1.0, 1.0, 1.0, 0.1);
		int n = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(BLAST_RADIUS),
				e -> e.isAlive() && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			double d = e.position().add(0, e.getBbHeight() * 0.5, 0).distanceTo(at);
			if (d > BLAST_RADIUS) {
				continue;
			}
			float dmg = (float) Math.max(3.0, DAMAGE * (1.0 - d / (BLAST_RADIUS + 1.0)));
			e.hurt(level.damageSources().explosion(null, null), dmg);
			Vec3 push = e.position().subtract(at).multiply(1, 0, 1);
			push = push.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 0) : push.normalize();
			e.push(push.x * 0.9, 0.45, push.z * 0.9);
			e.hurtMarked = true;
			n++;
		}
		return n;
	}
}
