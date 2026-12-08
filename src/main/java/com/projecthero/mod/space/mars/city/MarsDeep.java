package com.projecthero.mod.space.mars.city;

import java.util.HashSet;
import java.util.Set;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.worldgen.PlanetChunkGenerator;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * v0.18.2: the deep of Mars, everything below Y {@link #TOP} (docs/MARS_CITY_REFERENCE.md). The planet's own terrain and caves stop at
 * {@link #TOP}; below it there is solid rock down to the world's bottom at {@link #BOTTOM}, with the Martian cities inside it. One call
 * from {@link PlanetChunkGenerator} fills it.
 *
 * <p>Mars ended at Y -64 before v0.18.2. A chunk saved then is given its deep the first time it is loaded ({@link #upgrade}), so the
 * cities also lie under ground people have already explored. Nothing above Y {@link #TOP} changes in such a chunk but its old bedrock.
 */
public final class MarsDeep {
	public static final int BOTTOM = -256, TOP = -64;

	private MarsDeep() {
	}

	/** The end of a Mars chunk's noise step: the deep, the cities, and their shafts and tunnels above it. */
	public static void fill(ChunkAccess chunk, PlanetTerrain terrain) {
		fill(chunk, terrain, true);
	}

	private static void fill(ChunkAccess chunk, PlanetTerrain terrain, boolean above) {
		if (chunk.getMinBuildHeight() > BOTTOM) {
			return; // a world whose Mars was not deepened (a datapack)
		}
		ChunkPos cp = chunk.getPos();
		BlockState rock = SpaceBlocks.MARTIAN_ROCK.defaultBlockState(), bedrock = Blocks.BEDROCK.defaultBlockState();
		LevelChunkSection[] sections = chunk.getSections();
		int low = chunk.getSectionIndex(BOTTOM), high = chunk.getSectionIndex(TOP);
		PalettedContainerRO<Holder<Biome>> biomes = sections[high].getBiomes();
		for (int i = low; i < high; i++) {
			sections[i] = new LevelChunkSection(new PalettedContainer<>(Block.BLOCK_STATE_REGISTRY, rock, PalettedContainer.Strategy.SECTION_STATES),
					biomes instanceof PalettedContainer<Holder<Biome>> p ? p.copy() : sections[i].getBiomes());
		}
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				for (int y = 0; y < PlanetTerrain.BEDROCK_LAYERS; y++) {
					if (sections[high].getBlockState(x, y, z).is(Blocks.BEDROCK)) {
						sections[high].setBlockState(x, y, z, rock, false);
					}
					if (y == 0 || terrain.hash3(cp.getMinBlockX() + x, BOTTOM + y, cp.getMinBlockZ() + z, 99) < 0.5) {
						sections[low].setBlockState(x, y, z, bedrock, false);
					}
				}
			}
		}
		if (above) {
			for (com.projecthero.mod.space.mars.surface.MarsMap.Shaft s : MarsCities.hatches(terrain, cp.getMiddleBlockX(), cp.getMiddleBlockZ(), 32)) {
				Canvas c = new Canvas(cp.x, cp.z);
				CityWays.hatch(MarsCities.plan(terrain, Math.floorDiv(s.x(), MarsCities.CELL), Math.floorDiv(s.z(), MarsCities.CELL)), c, s);
				write(chunk, c, true);
			}
		}
		for (CityPlan p : MarsCities.near(terrain, cp.getMiddleBlockX(), cp.getMiddleBlockZ(), 8)) {
			Canvas c = CityPainter.paint(p, cp.x, cp.z);
			if (c != null) {
				write(chunk, c, above);
			}
		}
	}

	private static void write(ChunkAccess chunk, Canvas c, boolean above) {
		Heightmap ocean = above ? chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG) : null;
		Heightmap surface = above ? chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG) : null;
		Set<BlockPos> tagged = new HashSet<>();
		int top = above ? c.top : TOP - 1;
		for (int y = BOTTOM; y <= top; y++) {
			LevelChunkSection sec = chunk.getSection(chunk.getSectionIndex(y));
			for (int i = 0; i < 256; i++) {
				BlockState s = c.b[(y - BOTTOM) << 8 | i];
				if (s == null) {
					continue;
				}
				int x = i & 15, z = i >> 4;
				sec.setBlockState(x, y & 15, z, s, false);
				if (y >= TOP) {
					ocean.update(x, y, z, s);
					surface.update(x, y, z, s);
				}
				if (s.hasBlockEntity()) {
					tagged.add(new BlockPos(c.x0 + x, y, c.z0 + z));
				}
			}
		}
		for (CompoundTag t : c.entities) {
			if (tagged.remove(new BlockPos(t.getInt("x"), t.getInt("y"), t.getInt("z")))) {
				chunk.setBlockEntityNbt(t);
			}
		}
		for (BlockPos p : tagged) {
			CompoundTag t = new CompoundTag();
			t.putString("id", "DUMMY");
			t.putInt("x", p.getX());
			t.putInt("y", p.getY());
			t.putInt("z", p.getZ());
			chunk.setBlockEntityNbt(t);
		}
	}

	/** A chunk just read from disk, before it is lit: one from before v0.18.2 gets its deep. */
	public static void upgrade(ServerLevel level, ChunkAccess read, CompoundTag tag) {
		if (level.dimension() != SpaceDimensions.MARS || tag.getInt("yPos") <= level.getMinSection() || level.getMinBuildHeight() > BOTTOM
				|| !read.getPersistedStatus().isOrAfter(ChunkStatus.NOISE) || !(level.getChunkSource().getGenerator() instanceof PlanetChunkGenerator g)) {
			return;
		}
		ChunkAccess chunk = read instanceof ImposterProtoChunk i ? i.getWrapped() : read;
		fill(chunk, g.terrain(level.getChunkSource().randomState()), false);
		chunk.setLightCorrect(false); // the light step that follows lights it again
		chunk.setUnsaved(true);
	}
}
