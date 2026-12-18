package com.projecthero.mod.atlantis.worldgen;

import java.util.function.Function;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * v0.18.7: the Sunken City's drawing surface -- local coordinates (entrance local north, {@code y = 0} the city floor)
 * rotated into the world and clipped to the chunk being generated, like the hideouts' canvas but standalone (the city
 * shares no code with the alarm-era hideouts). Mobs are spawned only by the chunk that holds their feet.
 */
public final class AtlantisCanvas {
	public static final BlockState WATER = Blocks.WATER.defaultBlockState();
	public static final BlockState AIR = Blocks.AIR.defaultBlockState();

	public final ServerLevelAccessor level;
	public final BoundingBox clip;
	public final BlockPos origin;
	public final Rotation rot;
	public final long seed;

	public AtlantisCanvas(ServerLevelAccessor level, BoundingBox clip, BlockPos origin, Rotation rot, long seed) {
		this.level = level;
		this.clip = clip;
		this.origin = origin;
		this.rot = rot;
		this.seed = seed;
	}

	/** Local -> world. */
	public BlockPos at(int x, int y, int z) {
		int wx;
		int wz;
		switch (rot) {
			case CLOCKWISE_90 -> {
				wx = -z;
				wz = x;
			}
			case CLOCKWISE_180 -> {
				wx = -x;
				wz = -z;
			}
			case COUNTERCLOCKWISE_90 -> {
				wx = z;
				wz = -x;
			}
			default -> {
				wx = x;
				wz = z;
			}
		}
		return origin.offset(wx, y, wz);
	}

	/** World -> local (x, z) for a world column. */
	public int[] local(int wx, int wz) {
		int dx = wx - origin.getX(), dz = wz - origin.getZ();
		return switch (rot) {
			case CLOCKWISE_90 -> new int[] { dz, -dx };
			case CLOCKWISE_180 -> new int[] { -dx, -dz };
			case COUNTERCLOCKWISE_90 -> new int[] { -dz, dx };
			default -> new int[] { dx, dz };
		};
	}

	/** v0.18.7 Charybdis rework: the local x/z rectangle this chunk's clip covers ({x0, z0, x1, z1}), for column-by-column builds. */
	public int[] localRect() {
		int[] a = local(clip.minX(), clip.minZ()), b = local(clip.maxX(), clip.maxZ());
		return new int[] { Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.max(a[0], b[0]), Math.max(a[1], b[1]) };
	}

	public BlockPos at(BlockPos local) {
		return at(local.getX(), local.getY(), local.getZ());
	}

	/** A local horizontal direction -> world. */
	public Direction dir(Direction local) {
		return rot.rotate(local);
	}

	public float yaw(Direction localFacing) {
		return dir(localFacing).toYRot();
	}

	/** A stable 0..1 value per (x, z, salt), the same in every chunk. */
	public double noise(int x, int z, int salt) {
		long h = seed ^ (x * 73856093L) ^ (z * 19349663L) ^ (salt * 83492791L);
		h = (h ^ (h >>> 33)) * 0xff51afd7ed558ccdL;
		h = (h ^ (h >>> 33)) * 0xc4ceb9fe1a85ec53L;
		return ((h ^ (h >>> 33)) >>> 11) / (double) (1L << 53);
	}

	public double noise(int x, int y, int z, int salt) {
		return noise(x * 31 + y * 7919, z, salt);
	}

	/** Does the local box touch this chunk at all? (Lets big fills skip the chunks they miss.) */
	public boolean touches(int x0, int y0, int z0, int x1, int y1, int z1) {
		BlockPos a = at(x0, y0, z0);
		BlockPos b = at(x1, y1, z1);
		BoundingBox box = BoundingBox.fromCorners(a, b);
		return clip.intersects(box);
	}

	public BlockState get(int x, int y, int z) {
		BlockPos p = at(x, y, z);
		if (!clip.isInside(p)) {
			return AIR;
		}
		return level.getBlockState(p);
	}

	/** Sets a block (local state, rotated into the world) if it falls in this chunk. */
	public void set(int x, int y, int z, BlockState state) {
		BlockPos p = at(x, y, z);
		if (clip.isInside(p)) {
			level.setBlock(p, state.rotate(rot), 2);
		}
	}

	public void set(int x, int y, int z, Block block) {
		set(x, y, z, block.defaultBlockState());
	}

	/** As {@link #set}, but a waterloggable state goes in waterlogged (everything in the city stands in the sea). */
	public void wet(int x, int y, int z, BlockState state) {
		if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
			state = state.setValue(BlockStateProperties.WATERLOGGED, true);
		}
		set(x, y, z, state);
	}

	public void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
		if (!touches(x0, y0, z0, x1, y1, z1)) {
			return;
		}
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
					set(x, y, z, state);
				}
			}
		}
	}

	public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
		fill(x0, y0, z0, x1, y1, z1, block.defaultBlockState());
	}

	/** Fills with a per-block choice ({@code null} = leave it). */
	public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Function<int[], BlockState> pick) {
		if (!touches(x0, y0, z0, x1, y1, z1)) {
			return;
		}
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
					BlockState s = pick.apply(new int[] { x, y, z });
					if (s != null) {
						set(x, y, z, s);
					}
				}
			}
		}
	}

	public void water(int x0, int y0, int z0, int x1, int y1, int z1) {
		fill(x0, y0, z0, x1, y1, z1, WATER);
	}

	public void air(int x0, int y0, int z0, int x1, int y1, int z1) {
		fill(x0, y0, z0, x1, y1, z1, AIR);
	}

	public void walls(int x0, int y0, int z0, int x1, int y1, int z1, Function<int[], BlockState> pick) {
		fill(x0, y0, z0, x1, y1, z0, pick);
		fill(x0, y0, z1, x1, y1, z1, pick);
		fill(x0, y0, z0, x0, y1, z1, pick);
		fill(x1, y0, z0, x1, y1, z1, pick);
	}

	/** Solid footing under local {@code (x, z)} from {@code y} down until something solid (at most {@code depth}). */
	public void footing(int x, int y, int z, int depth, BlockState state) {
		for (int d = 0; d < depth; d++) {
			BlockPos p = at(x, y - d, z);
			if (!clip.isInside(p)) {
				return;
			}
			BlockState here = level.getBlockState(p);
			if (!here.isAir() && level.getFluidState(p).isEmpty() && !here.canBeReplaced()) {
				return;
			}
			level.setBlock(p, state, 2);
		}
	}

	/** A container with a loot table (waterlogged when it can be). */
	public void container(int x, int y, int z, BlockState state, ResourceKey<LootTable> table, boolean wet) {
		BlockPos p = at(x, y, z);
		if (!clip.isInside(p)) {
			return;
		}
		if (wet && state.hasProperty(BlockStateProperties.WATERLOGGED)) {
			state = state.setValue(BlockStateProperties.WATERLOGGED, true);
		}
		level.setBlock(p, state.rotate(rot), 2);
		if (level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c) {
			c.setLootTable(table, (long) p.hashCode() ^ seed);
		}
	}

	/** A mob standing at local {@code (x, y, z)}, spawned only by the chunk that holds its feet; null elsewhere. */
	public <T extends Mob> T mob(EntityType<T> type, int x, int y, int z, Direction facing) {
		BlockPos p = at(x, y, z);
		if (!clip.isInside(p)) {
			return null;
		}
		T mob = type.create(level.getLevel());
		if (mob == null) {
			return null;
		}
		float yaw = yaw(facing);
		mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0f);
		mob.setYHeadRot(yaw);
		mob.setYBodyRot(yaw);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
		mob.setPersistenceRequired();
		level.addFreshEntityWithPassengers(mob);
		return mob;
	}
}
