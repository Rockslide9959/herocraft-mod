package com.projecthero.mod.kryptonian.entity;

import java.util.HashSet;
import java.util.UUID;

import com.projecthero.mod.hulk.entity.HulkBoulderEntity;
import com.projecthero.mod.kryptonian.KryptonianCombat;
import com.projecthero.mod.kryptonian.KryptonianConfig;
import com.projecthero.mod.kryptonian.KryptonianFeats;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the chunk of ground a Kryptonian tears up (Shift+V with nobody to grab). The Hulk's chunk in looks and flight (the same
 * renderer draws it); held by {@link KryptonianFeats} and landing with the Kryptonian's own numbers. Never saved, never drops anything.
 */
public class KryptonianChunkEntity extends HulkBoulderEntity {
	private UUID thrower;
	private int flown;

	public KryptonianChunkEntity(EntityType<? extends KryptonianChunkEntity> type, Level level) {
		super(type, level);
	}

	public void setThrower(ServerPlayer p) {
		this.thrower = p.getUUID();
	}

	@Override
	public void tick() {
		baseTick(); // (not the Hulk's own rules)
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (!flying()) {
			if (tickCount > 2 && !KryptonianFeats.isHeld(this)) {
				crumble();
			}
			return;
		}
		ServerPlayer owner = thrower != null && level.getPlayerByUUID(thrower) instanceof ServerPlayer p ? p : null;
		Vec3 v = getDeltaMovement().add(0, -GRAVITY, 0);
		setDeltaMovement(v);
		move(MoverType.SELF, v);
		if (++flown % 2 == 0) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block(flown % 3)), getX(), getY() + 0.5, getZ(), 3, 0.3, 0.3, 0.3, 0.02);
		}
		boolean hit = owner != null && !KryptonianCombat.targets(owner, getBoundingBox().inflate(0.3)).isEmpty();
		if (hit || horizontalCollision || verticalCollision || onGround() || isInWater() || flown > KryptonianConfig.CHUNK_FLIGHT_TICKS) {
			burst(level, owner);
		}
	}

	private void burst(ServerLevel level, ServerPlayer owner) {
		Vec3 at = position().add(0, 0.6, 0);
		if (owner != null) {
			KryptonianCombat.radial(owner, at, KryptonianConfig.CHUNK_RADIUS, KryptonianConfig.CHUNK_DAMAGE, KryptonianConfig.CHUNK_KNOCKBACK, 0.5, new HashSet<>());
			KryptonianCombat.crater(owner, at.add(0, -0.8, 0), 2.0, 14);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 4, 0.8, 0.4, 0.8, 0.0);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block(0)), at.x, at.y, at.z, 50, 1.2, 0.6, 1.2, 0.3);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block(2)), at.x, at.y, at.z, 30, 1.0, 0.6, 1.0, 0.3);
		level.sendParticles(new BlockParticleOption(ParticleTypes.DUST_PILLAR, block(1)), at.x, at.y - 0.4, at.z, 20, 1.2, 0.1, 1.2, 0.4);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.8f, 0.8f);
		level.playSound(null, at.x, at.y, at.z, block(1).getSoundType().getBreakSound(), SoundSource.PLAYERS, 2.0f, 0.6f);
		KryptonianCombat.shake(level, at, 0.5f, 10, 22.0);
		discard();
	}
}
