package com.projecthero.mod.coraltemple.worldgen;

import com.projecthero.mod.coraltemple.entity.CoralTempleEntityTypes;
import com.projecthero.mod.coraltemple.entity.TideCultist;
import com.projecthero.mod.coraltemple.entity.TidePriestess;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * v0.18.7: what {@link CoralTempleBuilder} draws on -- the same discipline as the hideouts' canvas, kept in this package so
 * the temple doesn't depend on the hideout code: local coordinates ({@code y = 0} = the temple floor, entrance to local
 * north), every write rotated by {@link #rot} and clipped to the chunk being generated, mobs spawned only by the chunk
 * holding their feet. Works on a {@code WorldGenLevel} and on a live {@code ServerLevel} (gametests, film harness).
 */
public final class TempleCanvas {
	public final ServerLevelAccessor level;
	public final BoundingBox clip;
	public final BlockPos origin;
	public final Rotation rot;
	public final long seed;

	public TempleCanvas(ServerLevelAccessor level, BoundingBox clip, BlockPos origin, Rotation rot, long seed) {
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

	public float yaw(Direction localFacing) {
		return rot.rotate(localFacing).toYRot();
	}

	public boolean inClip(BlockPos p) {
		return clip.isInside(p);
	}

	/** A stable 0..1 value per (x, y, z, salt), the same in every chunk. */
	public double noise(int x, int y, int z, int salt) {
		long h = seed ^ ((x * 31L + y * 7919L) * 73856093L) ^ (z * 19349663L) ^ (salt * 83492791L);
		h = (h ^ (h >>> 33)) * 0xff51afd7ed558ccdL;
		h = (h ^ (h >>> 33)) * 0xc4ceb9fe1a85ec53L;
		return ((h ^ (h >>> 33)) >>> 11) / (double) (1L << 53);
	}

	/** The block now at local (x, y, z); air outside this chunk (never read a far chunk during worldgen). */
	public BlockState get(int x, int y, int z) {
		BlockPos p = at(x, y, z);
		if (!clip.isInside(p)) {
			return Blocks.AIR.defaultBlockState();
		}
		return level.getBlockState(p);
	}

	/** True when local (x, y, z) is in this chunk and holds water right now (the open sea round the temple). */
	public boolean isSea(int x, int y, int z) {
		BlockPos p = at(x, y, z);
		return clip.isInside(p) && level.getBlockState(p).is(Blocks.WATER);
	}

	public void set(int x, int y, int z, BlockState state) {
		BlockPos p = at(x, y, z);
		if (clip.isInside(p)) {
			level.setBlock(p, state.rotate(rot), 2);
		}
	}

	public void set(int x, int y, int z, Block block) {
		set(x, y, z, block.defaultBlockState());
	}

	public interface Pick {
		BlockState at(int x, int y, int z);
	}

	public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Pick pick) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
					BlockState s = pick.at(x, y, z);
					if (s != null) {
						set(x, y, z, s);
					}
				}
			}
		}
	}

	public void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
		fill(x0, y0, z0, x1, y1, z1, (x, y, z) -> state);
	}

	public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
		fill(x0, y0, z0, x1, y1, z1, block.defaultBlockState());
	}

	public void air(int x0, int y0, int z0, int x1, int y1, int z1) {
		fill(x0, y0, z0, x1, y1, z1, Blocks.AIR);
	}

	public void water(int x0, int y0, int z0, int x1, int y1, int z1) {
		fill(x0, y0, z0, x1, y1, z1, Blocks.WATER);
	}

	/** Solid footing under local column (x, z) from y down through water / air / plants to the first solid block. */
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

	public void container(int x, int y, int z, BlockState state, ResourceKey<LootTable> table) {
		BlockPos p = at(x, y, z);
		if (!clip.isInside(p)) {
			return;
		}
		level.setBlock(p, state.rotate(rot), 2);
		if (level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c) {
			c.setLootTable(table, seed ^ p.asLong());
		}
	}

	public static ResourceKey<LootTable> table(String id) {
		return ResourceKey.create(Registries.LOOT_TABLE, net.minecraft.resources.ResourceLocation.parse(id));
	}

	// ---------------------------------------------------------------- mobs

	public void cultist(TideCultist.Kind kind, int x, int y, int z, Direction facing, int leash) {
		BlockPos p = at(x, y, z);
		if (clip.isInside(p)) {
			CoralTempleEntityTypes.spawnCultist(level, kind, p, yaw(facing), p, leash);
		}
	}

	public void guardian(int x, int y, int z, int leash) {
		BlockPos p = at(x, y, z);
		if (clip.isInside(p)) {
			CoralTempleEntityTypes.spawnGuardian(level, p, yaw(Direction.NORTH), p, leash);
		}
	}

	public void priestess(int x, int y, int z, Direction facing) {
		BlockPos p = at(x, y, z);
		if (!clip.isInside(p)) {
			return;
		}
		TidePriestess boss = CoralTempleEntityTypes.TIDE_PRIESTESS.create(level.getLevel());
		if (boss == null) {
			return;
		}
		float yaw = yaw(facing);
		boss.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0f);
		boss.setYHeadRot(yaw);
		boss.setYBodyRot(yaw);
		boss.setHome(p);
		boss.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
		boss.setPersistenceRequired();
		boss.restrictTo(p, 18);
		level.addFreshEntityWithPassengers(boss);
	}
}
