package com.projecthero.mod.ironman.entity;

import java.util.Comparator;
import java.util.List;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.ironman.IronManSounds;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): a suit sent into a fight comes down hard in the middle of it: a small shockwave throws the enemies round it back and hurts
 * them a little. Enemies only (never a friend, a pet or a villager), and no block is touched.
 */
final class SentryArrival {
	/** The entity event that makes it kneel on the clients. */
	static final byte EVENT = 71;
	/** Ticks it stays on one knee. */
	static final int KNEEL = 14;
	static final double RADIUS = 4.5;
	static final float DAMAGE = 6f;

	private SentryArrival() {
	}

	/** On the ground beside an enemy near {@code to}, the way there free; or null. */
	static Vec3 spot(IronManSentryEntity s, ServerLevel level, ServerPlayer owner, Vec3 to) {
		List<LivingEntity> near = HeroTargets.hostiles(level, owner, HeroTargets.around(to, 14)).stream()
				.sorted(Comparator.comparingDouble(e -> e.distanceToSqr(to))).toList();
		int turn = s.duty() == null ? 0 : s.duty().slot(); // (ten at once don't come down on one another)
		for (int k = 0; k < Math.min(4, near.size()); k++) {
			LivingEntity e = near.get((k + turn) % near.size());
			Vec3 away = s.position().subtract(e.position()).multiply(1, 0, 1), out = (away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize()).scale(1.6 + e.getBbWidth() * 0.5).yRot(turn / near.size() * 2.1f);
			for (int i = 0; i < 6; i++) { // on its near side if there is room, else round it
				Vec3 on = down(s, level, owner, e.position().add(out.yRot((float) Math.toRadians((i + 1) / 2 * (i % 2 == 0 ? -60 : 60)))));
				if (on != null) {
					return on;
				}
			}
		}
		return null;
	}

	private static Vec3 down(IronManSentryEntity s, ServerLevel level, ServerPlayer owner, Vec3 at) {
		BlockHitResult down = level.clip(new ClipContext(at.add(0, 1.2, 0), at.add(0, -6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, s));
		if (down.getType() == HitResult.Type.MISS || !level.getFluidState(down.getBlockPos()).isEmpty()) {
			return null;
		}
		Vec3 on = down.getLocation(), top = s.getY() < on.y + HIGH ? top(s, on) : null;
		return IronManSentryEntity.roomAt(level, on.add(0, 0.05, 0)) && s.clearTo(top == null ? on.add(0, 0.3, 0) : top) && owner.position().distanceTo(on) > 2.0 ? on : null;
	}

	/** It comes down from at least this high; lower than that, it climbs first, half way there. */
	static final double HIGH = 3.5;

	static Vec3 top(IronManSentryEntity s, Vec3 on) {
		return new Vec3((s.getX() + on.x) / 2, on.y + HIGH + 2, (s.getZ() + on.z) / 2);
	}

	static void land(IronManSentryEntity s, ServerLevel level, ServerPlayer owner) {
		Vec3 c = s.position();
		for (LivingEntity e : HeroTargets.hostiles(level, owner, HeroTargets.around(c, RADIUS))) {
			if (e.position().distanceTo(c) <= RADIUS + e.getBbWidth() * 0.5) {
				AbilityHelpers.hurt(owner, e, DAMAGE);
				AbilityHelpers.knockbackFrom(e, c, 0.9);
			}
		}
		BlockState ground = level.getBlockState(BlockPos.containing(c.x, c.y - 0.2, c.z));
		for (int i = 0; i < 20; i++) {
			double a = i * Math.PI / 10;
			if (!ground.isAir()) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), c.x + Math.cos(a) * 1.2, c.y + 0.1, c.z + Math.sin(a) * 1.2, 3, 0.15, 0.05, 0.15, 0.1);
			}
			level.sendParticles(ParticleTypes.CLOUD, c.x + Math.cos(a), c.y + 0.1, c.z + Math.sin(a), 0, Math.cos(a), 0.05, Math.sin(a), 0.35);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.3, c.z, 1, 0, 0, 0, 0);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 0.6f, 1.35f);
		IronManSounds.play(s, IronManSounds.POD_LAND, 1.0f, 0.8f);
		level.broadcastEntityEvent(s, EVENT);
	}
}
