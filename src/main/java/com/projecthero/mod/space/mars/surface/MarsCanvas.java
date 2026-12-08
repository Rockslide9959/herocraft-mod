package com.projecthero.mod.space.mars.surface;

import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.2 Mars update: what a small surface build draws on while chunks generate. Positions are relative to its middle: (0, 0, 0) is the
 * top ground block there. The whole build is drawn once for every chunk it may touch, and only the blocks of that chunk land, so it must
 * come out the same every time (use the random it is given). The build is turned to a random side.
 */
public final class MarsCanvas {
	/** Puts one block (world coordinates) into the chunk being made; positions outside it are ignored. */
	@FunctionalInterface
	public interface Sink {
		void put(int x, int y, int z, BlockState state, CompoundTag blockEntity);
	}

	public final PlanetTerrain terrain;
	public final int x, y, z;
	private final Rotation turn;
	private final Sink sink;

	public MarsCanvas(PlanetTerrain terrain, int x, int y, int z, Rotation turn, Sink sink) {
		this.terrain = terrain;
		this.x = x;
		this.y = y;
		this.z = z;
		this.turn = turn;
		this.sink = sink;
	}

	private BlockPos at(int dx, int dy, int dz) {
		return new BlockPos(dx, dy, dz).rotate(turn).offset(x, y, z);
	}

	public void set(int dx, int dy, int dz, Block block) {
		set(dx, dy, dz, block.defaultBlockState(), null);
	}

	public void set(int dx, int dy, int dz, BlockState state) {
		set(dx, dy, dz, state, null);
	}

	/** {@code nbt}: the block entity's data without its position; null for an empty one. Its "id" is filled in for the block's own kind. */
	public void set(int dx, int dy, int dz, BlockState state, CompoundTag nbt) {
		BlockPos p = at(dx, dy, dz);
		CompoundTag be = nbt;
		if (nbt != null || state.getBlock() instanceof EntityBlock) {
			be = nbt == null ? new CompoundTag() : nbt.copy();
			if (!be.contains("id")) {
				be.putString("id", "DUMMY");
			}
			be.putInt("x", p.getX());
			be.putInt("y", p.getY());
			be.putInt("z", p.getZ());
		}
		sink.put(p.getX(), p.getY(), p.getZ(), state.rotate(turn), be);
	}

	/** A container ({@code block} must be a vanilla chest or barrel) filled from a loot table. */
	public void loot(int dx, int dy, int dz, BlockState state, String table, long seed) {
		CompoundTag nbt = new CompoundTag();
		nbt.putString("id", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
		nbt.putString("LootTable", table);
		nbt.putLong("LootTableSeed", seed);
		set(dx, dy, dz, state, nbt);
	}

	/** The ground's top block at (dx, dz), as a dy. */
	public int ground(int dx, int dz) {
		BlockPos p = at(dx, 0, dz);
		return terrain.column(p.getX(), p.getZ()).top() - y;
	}
}
