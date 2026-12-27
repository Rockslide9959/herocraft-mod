package com.projecthero.mod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * City v2 part 6: an explosion that only breaks what belongs to the City. Whatever a player built or put there stays, and so do
 * chests and the like; the City's builders repair the rest. (Nothing drops: it is the City's.)
 */
public final class CityBlast {
	private CityBlast() {
	}

	/** Blocks broken. {@code damage}: to whoever stands in the middle of it; villagers are only thrown about. */
	public static int at(ServerLevel level, Vec3 at, double radius, float damage, Entity by) {
		level.sendParticles(radius > 3 ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.5, at.z, (int) (radius * 12), radius * 0.4, radius * 0.4, radius * 0.4, 0.05);
		level.playSound(null, BlockPos.containing(at), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3, 0.8f + level.random.nextFloat() * 0.2f);
		double reach = radius * 1.8;
		DamageSource source = level.damageSources().explosion(null, by);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, reach * 2, reach * 2, reach * 2), e -> e != by && e.isAlive())) {
			double far = e.position().distanceTo(at) / reach;
			if (far >= 1) {
				continue;
			}
			Vec3 push = e.position().add(0, 0.6, 0).subtract(at);
			push = push.lengthSqr() < 0.01 ? new Vec3(0, 1, 0) : push.normalize();
			if (!(e instanceof Villager)) {
				e.hurt(source, (float) (damage * (1 - far)));
			}
			e.setDeltaMovement(e.getDeltaMovement().add(push.scale(0.9 * (1 - far))));
			e.hurtMarked = true;
		}
		return level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) ? breakBlocks(level, at, radius) : 0;
	}

	public static int breakBlocks(ServerLevel level, Vec3 at, double radius) {
		int n = 0;
		int r = (int) Math.ceil(radius);
		BlockPos c = BlockPos.containing(at);
		for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
			double d = Math.sqrt(p.distToCenterSqr(at));
			if (d <= radius * (0.75 + level.random.nextDouble() * 0.3) && ours(level, p)) {
				BlockState s = level.getBlockState(p);
				if (level.random.nextInt(4) == 0) {
					level.levelEvent(2001, p, Block.getId(s));
				}
				level.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), 3);
				n++;
			}
		}
		return n;
	}

	/** Is the block here now the very one the City has here? */
	public static boolean ours(ServerLevel level, BlockPos p) {
		BlockState s = level.getBlockState(p);
		if (s.isAir() || s.hasBlockEntity() || s.getDestroySpeed(level, p) < 0 || !s.getFluidState().isEmpty()) {
			return false;
		}
		CityArea city = CityLocator.cityAt(level, p);
		if (city == null || CitySavedData.get(level).isByHand(city.id(), p) || CitySavedData.get(level).isOptedOut(city.id(), p)) {
			return false;
		}
		CityLayout.Part part = city.layout().at(level, p);
		return part != null && s.is(part.state().getBlock());
	}

}
