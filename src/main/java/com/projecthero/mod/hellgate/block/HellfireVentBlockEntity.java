package com.projecthero.mod.hellgate.block;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.7 Hell Gate: the {@link HellfireVentBlock}'s clock. One cycle is {@link #CYCLE} ticks: quiet, then {@link #WARN_AT}
 * smoke and sparks (the tell), then {@link #JET_AT} the column roars for the rest of the cycle -- {@link #DAMAGE} magic damage
 * every {@link #HIT_EVERY} ticks plus {@link #BURN_SECONDS} s of fire to anything living in the 1x3 column above it (hellfire:
 * fire resistance does not stop the magic part). The phase is {@link #offset} of the position, so neighbours fire in waves. No
 * saved state (it reads the game time).
 */
public class HellfireVentBlockEntity extends BlockEntity {
	public static final int CYCLE = 80;
	public static final int WARN_AT = 40;
	public static final int JET_AT = 56;
	public static final int HEIGHT = 3;
	public static final float DAMAGE = 4f;
	public static final int HIT_EVERY = 10;
	public static final int BURN_SECONDS = 4;
	public static final double WAKE_RANGE = 24.0;

	private boolean awake;

	public HellfireVentBlockEntity(BlockPos pos, BlockState state) {
		super(HellGateBlocks.VENT_BE, pos, state);
	}

	/** This vent's phase shift: diagonal waves across a field of vents. */
	public static int offset(BlockPos pos) {
		return Math.floorMod((pos.getX() + pos.getZ()) * 10, CYCLE);
	}

	/** Where this vent is in its cycle at {@code gameTime}. */
	public static int phase(BlockPos pos, long gameTime) {
		return (int) Math.floorMod(gameTime + offset(pos), (long) CYCLE);
	}

	public static boolean jetting(BlockPos pos, long gameTime) {
		return phase(pos, gameTime) >= JET_AT;
	}

	/** The column a jet burns. */
	public static AABB column(BlockPos pos) {
		return new AABB(pos.getX() + 0.1, pos.getY() + 1, pos.getZ() + 0.1, pos.getX() + 0.9, pos.getY() + 1 + HEIGHT, pos.getZ() + 0.9);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, HellfireVentBlockEntity be) {
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		long now = server.getGameTime();
		if (now % 20 == 0 || now % 20 == Math.floorMod(pos.asLong(), 20)) {
			be.awake = server.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, WAKE_RANGE, false) != null;
		}
		if (!be.awake) {
			return;
		}
		int t = phase(pos, now);
		double x = pos.getX() + 0.5, y = pos.getY() + 1.0, z = pos.getZ() + 0.5;
		if (t >= WARN_AT && t < JET_AT) {
			if (t == WARN_AT) {
				server.playSound(null, pos, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 1.0f, 0.6f);
			}
			if (t % 3 == 0) {
				server.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.1, z, 2, 0.2, 0.05, 0.2, 0.01);
				server.sendParticles(ParticleTypes.SMALL_FLAME, x, y + 0.1, z, 3, 0.25, 0.05, 0.25, 0.02);
			}
			return;
		}
		if (t < JET_AT) {
			return;
		}
		if (t == JET_AT) {
			server.playSound(null, pos, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 1.2f, 0.5f);
		}
		if (t % 6 == 0) {
			server.playSound(null, pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 1.0f, 0.7f);
		}
		for (int i = 0; i < HEIGHT; i++) {
			server.sendParticles(ParticleTypes.FLAME, x, y + i + 0.4, z, 4, 0.18, 0.4, 0.18, 0.03);
		}
		if (t % 4 == 0) {
			server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y + HEIGHT, z, 2, 0.15, 0.2, 0.15, 0.02);
			server.sendParticles(ParticleTypes.LAVA, x, y + 0.5, z, 1, 0.1, 0.1, 0.1, 0.0);
		}
		if ((t - JET_AT) % HIT_EVERY == 0) {
			burn(server, pos);
		}
	}

	/** One burst of the jet: hurts and ignites everything living in the column. Returns how many it hit (tests). */
	public static int burn(ServerLevel level, BlockPos pos) {
		List<LivingEntity> in = level.getEntitiesOfClass(LivingEntity.class, column(pos),
				e -> e.isAlive() && !(e instanceof Player p && (p.isCreative() || p.isSpectator())));
		int n = 0;
		for (LivingEntity e : in) {
			if (e instanceof com.projecthero.mod.hellgate.entity.HellMob || e instanceof com.projecthero.mod.hellgate.entity.MephistoBoss) {
				continue; // the Gate's own do not burn in its fire
			}
			if (e.hurt(level.damageSources().magic(), DAMAGE)) {
				n++;
			}
			if (!e.fireImmune()) {
				e.igniteForSeconds(BURN_SECONDS);
			}
		}
		return n;
	}
}
