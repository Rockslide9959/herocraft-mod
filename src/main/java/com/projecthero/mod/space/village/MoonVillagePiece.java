package com.projecthero.mod.space.village;

import java.lang.ref.SoftReference;
import java.util.LinkedHashMap;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * v0.18.2: a whole Moon village as one structure piece. It stores only the seed and the depths; {@link VillageBuilder} makes the same
 * village from them for every chunk (the last few are kept, as plain blocks: no worlds or entities).
 */
public final class MoonVillagePiece extends StructurePiece {
	public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id("chests/space/moon_village"));

	private record Key(long seed, int x0, int z0, int base, int topY) {
	}

	private static final Map<Key, SoftReference<VillageBuilder>> RECENT = new LinkedHashMap<>(8, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Key, SoftReference<VillageBuilder>> e) {
			return size() > 3;
		}
	};

	private final long seed;
	private final int x0, z0, base, veil, topY;
	private final double entry;

	public MoonVillagePiece(long seed, int x0, int z0, int base, int veil, double entry, int topY) {
		super(MoonVillages.PIECE, 0, new BoundingBox(x0, base - 12, z0, x0 + VillageVolume.SIZE - 1, topY + 10, z0 + VillageVolume.SIZE - 1));
		this.seed = seed;
		this.x0 = x0;
		this.z0 = z0;
		this.base = base;
		this.veil = veil;
		this.entry = entry;
		this.topY = topY;
	}

	public MoonVillagePiece(StructurePieceSerializationContext ctx, CompoundTag t) {
		super(MoonVillages.PIECE, t);
		this.seed = t.getLong("Seed");
		this.x0 = t.getInt("X0");
		this.z0 = t.getInt("Z0");
		this.base = t.getInt("Base");
		this.veil = t.getInt("Veil");
		this.topY = t.getInt("TopY");
		this.entry = t.getDouble("Entry");
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag t) {
		t.putLong("Seed", seed);
		t.putInt("X0", x0);
		t.putInt("Z0", z0);
		t.putInt("Base", base);
		t.putInt("Veil", veil);
		t.putInt("TopY", topY);
		t.putDouble("Entry", entry);
	}

	/** Is this spot under the Air Veil, in the village's air? */
	public boolean air(double x, double y, double z) {
		return y < veil + 0.5 && y > base - 12 && x >= x0 && z >= z0 && x < x0 + VillageVolume.SIZE && z < z0 + VillageVolume.SIZE;
	}

	public int veilY() {
		return veil;
	}

	public VillageBuilder builder(ChunkGenerator gen, WorldGenLevel level) {
		Key key = new Key(seed, x0, z0, base, topY);
		synchronized (RECENT) {
			SoftReference<VillageBuilder> ref = RECENT.get(key);
			VillageBuilder b = ref == null ? null : ref.get();
			if (b == null) {
				RandomState rs = level.getLevel().getChunkSource().randomState();
				int[] h = new int[VillageVolume.SIZE * VillageVolume.SIZE];
				for (int i = 0; i < h.length; i++) {
					h[i] = Math.min(topY + 4, gen.getBaseHeight(x0 + i % VillageVolume.SIZE, z0 + i / VillageVolume.SIZE, Heightmap.Types.WORLD_SURFACE_WG, level, rs) - 1);
				}
				b = new VillageBuilder(seed, base, veil, entry, topY, (x, z) -> h[z * VillageVolume.SIZE + x]);
				RECENT.put(key, new SoftReference<>(b));
			}
			return b;
		}
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator gen, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pos) {
		VillageBuilder b = builder(gen, level);
		VillageVolume v = b.v;
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int x = Math.max(x0, box.minX()); x <= Math.min(x0 + VillageVolume.SIZE - 1, box.maxX()); x++) {
			for (int z = Math.max(z0, box.minZ()); z <= Math.min(z0 + VillageVolume.SIZE - 1, box.maxZ()); z++) {
				for (int y = v.y0; y <= v.maxY(); y++) {
					BlockState s = v.get(x - x0, y, z - z0);
					if (s != null) {
						at.set(x, y, z);
						if (level.getBlockState(at) != s) {
							level.setBlock(at, s, Block.UPDATE_CLIENTS);
						}
					}
				}
			}
		}
		for (BlockPos c : b.chests) {
			BlockPos p = c.offset(x0, 0, z0);
			if (box.isInside(p)) {
				RandomizableContainer.setBlockEntityLootTable(level, random, p, LOOT);
			}
		}
		BlockPos heart = b.heart.offset(x0, 0, z0);
		if (box.isInside(heart) && level.getBlockEntity(heart) instanceof VillageHeartBlockEntity h) {
			h.settle(b.plan.moved(x0, z0));
		}
	}
}
