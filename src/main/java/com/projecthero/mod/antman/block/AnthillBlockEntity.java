package com.projecthero.mod.antman.block;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.antman.AntManConfig;
import com.projecthero.mod.antman.AntManItems;
import com.projecthero.mod.antman.entity.AntEntity;
import com.projecthero.mod.antman.entity.AntKind;
import com.projecthero.mod.hero.ReleaseGate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.11: an anthill's colony. Every {@link AntManConfig#ANTHILL_SPAWN_INTERVAL} ticks, with a player within 48 blocks and fewer
 * than {@link AntManConfig#ANTHILL_WILD_ANTS} of its ants about, one more ant comes out. Food an ant carries in ({@link #deliver})
 * becomes a Red Shrink or Blue Grow Mushroom on free ground within {@link AntManConfig#ANTHILL_MUSHROOM_RADIUS} blocks about six
 * seconds later; past {@link AntManConfig#ANTHILL_MAX_MUSHROOMS} mushrooms around it the food waits until one is picked.
 */
public class AnthillBlockEntity extends BlockEntity {
	/** Food carried in and not sprouted yet: {red, due game time}. */
	private final List<long[]> pending = new ArrayList<>();
	private long nextSpawn;

	public AnthillBlockEntity(BlockPos pos, BlockState state) {
		super(AntManItems.ANTHILL_BE, pos, state);
	}

	/** An ant brought food in: a red (shrink) or blue (grow) mushroom will sprout. */
	public void deliver(boolean red) {
		if (level == null) {
			return;
		}
		pending.add(new long[] { red ? 1L : 0L, level.getGameTime() + AntManConfig.ANTHILL_SPROUT_DELAY });
		setChanged();
		level.playSound(null, worldPosition, SoundEvents.ROOTED_DIRT_PLACE, SoundSource.BLOCKS, 0.6f, 1.4f);
	}

	public int pendingCount() {
		return pending.size();
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, AnthillBlockEntity be) {
		if (!(level instanceof ServerLevel sl) || ReleaseGate.hidesFeature(ReleaseGate.ANT_MAN)) {
			return;
		}
		long now = level.getGameTime();
		if ((now + pos.asLong()) % 20 != 0) {
			return;
		}
		if (now >= be.nextSpawn) {
			be.nextSpawn = now + AntManConfig.ANTHILL_SPAWN_INTERVAL;
			if (sl.getNearestPlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 48, false) != null
					&& colony(sl, pos).size() < AntManConfig.ANTHILL_WILD_ANTS) {
				RandomSource r = sl.random;
				AntKind kind = r.nextInt(8) == 0 ? AntKind.BULLET : r.nextInt(4) == 0 ? AntKind.CRAZY : AntKind.FIRE;
				AntEntity.spawnWild(sl, kind, pos);
			}
		}
		if (!be.pending.isEmpty()) {
			long[] next = be.pending.get(0);
			if (now >= next[1]) {
				if (sprout(sl, pos, next[0] == 1L)) {
					be.pending.remove(0);
				} else {
					next[1] = now + 100; // no room: try again in five seconds
				}
				be.setChanged();
			}
		}
	}

	/** The wild ants that live here. */
	public static List<AntEntity> colony(ServerLevel level, BlockPos pos) {
		return level.getEntitiesOfClass(AntEntity.class, new AABB(pos).inflate(AntManConfig.WILD_ANT_LEASH + 8),
				a -> a.isAlive() && pos.equals(a.home()));
	}

	private static boolean sprout(ServerLevel level, BlockPos pos, boolean red) {
		int r = AntManConfig.ANTHILL_MUSHROOM_RADIUS;
		int around = 0;
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-r, -2, -r), pos.offset(r, 2, r))) {
			if (level.getBlockState(p).getBlock() instanceof PymMushroomBlock) {
				around++;
			}
		}
		if (around >= AntManConfig.ANTHILL_MAX_MUSHROOMS) {
			return false;
		}
		Block block = red ? AntManItems.RED_MUSHROOM_BLOCK : AntManItems.BLUE_MUSHROOM_BLOCK;
		RandomSource rnd = level.random;
		for (int tries = 0; tries < 24; tries++) {
			BlockPos p = pos.offset(rnd.nextInt(2 * r + 1) - r, rnd.nextInt(5) - 2, rnd.nextInt(2 * r + 1) - r);
			if (p.closerThan(pos, 1.5) || !level.getBlockState(p).isAir() || !PymMushroomBlock.grows(level.getBlockState(p.below()))) {
				continue;
			}
			level.setBlockAndUpdate(p, block.defaultBlockState());
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.4, p.getZ() + 0.5, 8, 0.25, 0.2, 0.25, 0);
			level.playSound(null, p, SoundEvents.MOSS_PLACE, SoundSource.BLOCKS, 0.8f, 1.2f);
			return true;
		}
		return false;
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		ListTag list = new ListTag();
		for (long[] p : pending) {
			CompoundTag t = new CompoundTag();
			t.putBoolean("red", p[0] == 1L);
			t.putLong("due", p[1]);
			list.add(t);
		}
		tag.put("pending", list);
		tag.putLong("next_spawn", nextSpawn);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		pending.clear();
		for (Tag t : tag.getList("pending", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) t;
			pending.add(new long[] { c.getBoolean("red") ? 1L : 0L, c.getLong("due") });
		}
		nextSpawn = tag.getLong("next_spawn");
	}
}
