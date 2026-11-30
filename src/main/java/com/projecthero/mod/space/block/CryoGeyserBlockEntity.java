package com.projecthero.mod.space.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space travel, phase 2: the Cryo Geyser's ticker. Server: launches whatever is in the plume while it erupts and hisses
 * when an eruption starts. Client: the plume and the warning bubbles (only within 64 blocks of the camera).
 */
public final class CryoGeyserBlockEntity extends BlockEntity {
	public CryoGeyserBlockEntity(BlockPos pos, BlockState state) {
		super(SpaceBlockEntities.CRYO_GEYSER, pos, state);
	}

	/** The plume column above a vent. */
	public static AABB plume(BlockPos pos) {
		return new AABB(pos.getX() - 0.2, pos.getY() + 1, pos.getZ() - 0.2, pos.getX() + 1.2, pos.getY() + 1 + CryoGeyserBlock.PLUME_HEIGHT,
				pos.getZ() + 1.2);
	}

	/** Throws an entity upward (players included; spectators and creative fliers are left alone). */
	public static void launch(Entity e) {
		if (e.isSpectator() || e instanceof Player p && p.getAbilities().flying) {
			return;
		}
		Vec3 v = e.getDeltaMovement();
		if (v.y >= CryoGeyserBlock.LAUNCH_SPEED * 0.9) {
			return;
		}
		e.setDeltaMovement(v.x * 0.5, CryoGeyserBlock.LAUNCH_SPEED, v.z * 0.5);
		e.resetFallDistance();
		e.hurtMarked = true;
		if (e instanceof ServerPlayer sp) {
			sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(sp));
		}
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, CryoGeyserBlockEntity be) {
		long t = level.getGameTime();
		int phase = CryoGeyserBlock.phase(t, pos);
		if (phase == 0) {
			level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.4f, 0.55f);
		}
		if (phase < CryoGeyserBlock.ERUPT_TICKS && (t & 1) == 0) {
			for (Entity e : level.getEntities((Entity) null, plume(pos), Entity::isAlive)) {
				launch(e);
			}
		}
	}

	public static void clientTick(Level level, BlockPos pos, BlockState state, CryoGeyserBlockEntity be) {
		if (level.getNearestPlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 64, false) == null) {
			return;
		}
		long t = level.getGameTime();
		RandomSource r = level.random;
		double x = pos.getX() + 0.5, y = pos.getY() + 1.05, z = pos.getZ() + 0.5;
		int phase = CryoGeyserBlock.phase(t, pos);
		if (phase < CryoGeyserBlock.ERUPT_TICKS) {
			float k = phase < 8 ? phase / 8f : phase > CryoGeyserBlock.ERUPT_TICKS - 12 ? (CryoGeyserBlock.ERUPT_TICKS - phase) / 12f : 1f;
			for (int i = 0; i < 5; i++) {
				level.addParticle(ParticleTypes.CLOUD, x + (r.nextDouble() - 0.5) * 0.5, y, z + (r.nextDouble() - 0.5) * 0.5,
						(r.nextDouble() - 0.5) * 0.08, (0.55 + r.nextDouble() * 0.45) * k, (r.nextDouble() - 0.5) * 0.08);
			}
			if (r.nextInt(2) == 0) {
				level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x + (r.nextDouble() - 0.5) * 0.4, y + 0.3, z + (r.nextDouble() - 0.5) * 0.4,
						(r.nextDouble() - 0.5) * 0.02, 0.18 * k, (r.nextDouble() - 0.5) * 0.02);
			}
			for (int i = 0; i < 3; i++) {
				level.addParticle(ParticleTypes.SNOWFLAKE, x + (r.nextDouble() - 0.5) * 0.6, y + r.nextDouble() * 3 * k, z + (r.nextDouble() - 0.5) * 0.6,
						(r.nextDouble() - 0.5) * 0.25, (0.3 + r.nextDouble() * 0.5) * k, (r.nextDouble() - 0.5) * 0.25);
			}
		} else if (CryoGeyserBlock.warning(t, pos)) {
			if (r.nextInt(2) == 0) {
				level.addParticle(ParticleTypes.CLOUD, x + (r.nextDouble() - 0.5) * 0.6, y, z + (r.nextDouble() - 0.5) * 0.6, 0, 0.06 + r.nextDouble() * 0.06, 0);
			}
		} else if (r.nextInt(14) == 0) {
			level.addParticle(ParticleTypes.WHITE_SMOKE, x + (r.nextDouble() - 0.5) * 0.4, y, z + (r.nextDouble() - 0.5) * 0.4, 0, 0.03, 0);
		}
	}
}
