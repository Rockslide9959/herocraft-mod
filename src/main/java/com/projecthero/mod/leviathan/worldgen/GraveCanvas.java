package com.projecthero.mod.leviathan.worldgen;

import java.util.function.Function;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * v0.18.7: the graveyard's own drawing surface (local coordinates rotated into the world, every write clipped to the
 * chunk being generated) -- the same idea as the hideouts' canvas, kept separate so this dungeon never depends on the
 * hideout/alarm code.
 */
public final class GraveCanvas {
	public final ServerLevelAccessor level;
	public final BoundingBox clip;
	public final BlockPos origin;
	public final Rotation rot;
	public final long seed;

	public GraveCanvas(ServerLevelAccessor level, BoundingBox clip, BlockPos origin, Rotation rot, long seed) {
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

	public Direction dir(Direction local) {
		return rot.rotate(local);
	}

	public boolean inClip(BlockPos p) {
		return clip != null && clip.isInside(p);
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

	public BlockState get(int x, int y, int z) {
		BlockPos p = at(x, y, z);
		if (!inClip(p)) {
			return Blocks.AIR.defaultBlockState();
		}
		return level.getBlockState(p);
	}

	/** Sets a block (a local state, rotated into the world) if it falls in this chunk. */
	public void set(int x, int y, int z, BlockState state) {
		BlockPos p = at(x, y, z);
		if (inClip(p)) {
			level.setBlock(p, state.rotate(rot), 2);
		}
	}

	public void set(int x, int y, int z, net.minecraft.world.level.block.Block block) {
		set(x, y, z, block.defaultBlockState());
	}

	public void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
					set(x, y, z, state);
				}
			}
		}
	}

	public void fill(int x0, int y0, int z0, int x1, int y1, int z1, net.minecraft.world.level.block.Block block) {
		fill(x0, y0, z0, x1, y1, z1, block.defaultBlockState());
	}

	/** Fills with a per-block choice (null = leave it). */
	public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Function<int[], BlockState> pick) {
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

	public void air(int x0, int y0, int z0, int x1, int y1, int z1) {
		fill(x0, y0, z0, x1, y1, z1, Blocks.AIR.defaultBlockState());
	}

	public void water(int x0, int y0, int z0, int x1, int y1, int z1) {
		fill(x0, y0, z0, x1, y1, z1, Blocks.WATER.defaultBlockState());
	}

	/** A door (both halves) facing {@code facing} (local). */
	public void door(int x, int y, int z, net.minecraft.world.level.block.Block door, Direction facing) {
		BlockState lower = door.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
		set(x, y, z, lower);
		set(x, y + 1, z, lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
	}

	/** A barrel / chest with a loot table. */
	public void container(int x, int y, int z, BlockState state, ResourceKey<LootTable> table) {
		BlockPos p = at(x, y, z);
		if (!inClip(p)) {
			return;
		}
		level.setBlock(p, state.rotate(rot), 2);
		if (level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c) {
			c.setLootTable(table, seed ^ p.asLong());
		}
	}

	public static ResourceKey<LootTable> table(String path) {
		return ResourceKey.create(Registries.LOOT_TABLE, com.projecthero.mod.ProjectHeroMod.id(path));
	}

	/** World yaw for a mob facing local {@code facing}. */
	public float yaw(Direction localFacing) {
		return dir(localFacing).toYRot();
	}
}
