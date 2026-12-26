package com.projecthero.mod.shangchi.dojo;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * v0.18.11 Shang-Chi: the martial artist's dojo. {@code village: false}: by itself out in the world. {@code village: true}: beside a village.
 * Its structure set has the villages' own placement (and a frequency), so it is asked at the very chunks where villages start; it works out the
 * village that starts there (the same one the game makes) and takes the flattest free place next to its houses.
 */
public class DojoStructure extends Structure {
	public static final MapCodec<DojoStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(settingsCodec(i), Codec.BOOL.optionalFieldOf("village", false).forGetter(s -> s.village))
			.apply(i, DojoStructure::new));
	private static final int HALF = 13;
	/** Where the dojo of a village goes: the game asks twice (is there one? then make it), and both must be quick. */
	private static final java.util.Map<Key, Optional<Place>> PLACES = new java.util.concurrent.ConcurrentHashMap<>();
	private final boolean village;

	private record Key(long seed, long chunk, int generator) {
	}

	private record Place(BlockPos at, Rotation rot) {
	}

	public static void reset() {
		PLACES.clear();
	}

	public DojoStructure(StructureSettings settings, boolean village) {
		super(settings);
		this.village = village;
	}

	@Override
	public Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
		ChunkPos chunk = c.chunkPos();
		if (village) {
			// quick first: a Locator asks this at many chunks, on the server's own thread, and working out a village takes long
			if (!c.validBiome().test(c.biomeSource().getNoiseBiome(chunk.getMiddleBlockX() >> 2, 20, chunk.getMiddleBlockZ() >> 2, c.randomState().sampler()))) {
				return Optional.empty();
			}
			Key key = new Key(c.seed(), chunk.toLong(), System.identityHashCode(c.chunkGenerator()));
			Optional<Place> place = PLACES.get(key);
			if (place == null) {
				place = byVillage(c);
				if (PLACES.size() > 200) {
					PLACES.clear();
				}
				PLACES.put(key, place);
			}
			return place.flatMap(p -> stub(p.at, p.rot));
		}
		BlockPos at = ground(c, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), 7);
		return at == null ? Optional.empty() : stub(at, Rotation.getRandom(c.random()));
	}

	private static Optional<GenerationStub> stub(BlockPos at, Rotation rot) {
		return Optional.of(new GenerationStub(at, b -> b.addPiece(new DojoPiece(at, rot))));
	}

	/** The floor of a dojo round (x, z), or null where it is too steep or wet. */
	private static BlockPos ground(GenerationContext c, int x, int z, int steep) {
		int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, sum = 0, sea = c.chunkGenerator().getSeaLevel();
		int[][] at = { { 0, 0 }, { -11, -11 }, { 11, -11 }, { -11, 11 }, { 11, 11 } };
		for (int[] a : at) {
			int h = c.chunkGenerator().getFirstOccupiedHeight(x + a[0], z + a[1], Heightmap.Types.OCEAN_FLOOR_WG, c.heightAccessor(), c.randomState());
			low = Math.min(low, h);
			high = Math.max(high, h);
			sum += h;
			if (low < sea - 1 || high - low > steep) {
				return null;
			}
		}
		return new BlockPos(x, Math.max(sea, Math.round(sum / 5f)), z);
	}

	private static Optional<Place> byVillage(GenerationContext c) {
		StructureStart start = village(c);
		if (start == null) {
			return Optional.empty();
		}
		List<BoundingBox> houses = new ArrayList<>();
		for (StructurePiece p : start.getPieces()) {
			houses.add(p.getBoundingBox());
		}
		BoundingBox all = start.getBoundingBox();
		int cx = (all.minX() + all.maxX()) / 2, cz = (all.minZ() + all.maxZ()) / 2, tries = 0;
		// round the village's middle, further and further out: the first place that is free and flat
		for (int r = 24; r <= 96 && tries < 16; r += 8) {
			int n = Math.max(8, r / 5);
			double from = c.random().nextDouble() * Mth.TWO_PI;
			for (int k = 0; k < n; k++) {
				double a = from + k * Mth.TWO_PI / n;
				int x = cx + (int) Math.round(Math.cos(a) * r), z = cz + (int) Math.round(Math.sin(a) * r);
				if (Math.abs(x - c.chunkPos().getMiddleBlockX()) > 100 || Math.abs(z - c.chunkPos().getMiddleBlockZ()) > 100) { // (a structure reaches eight chunks)
					continue;
				}
				BoundingBox mine = new BoundingBox(x - HALF - 2, -512, z - HALF - 2, x + HALF + 2, 1024, z + HALF + 2);
				if (houses.stream().anyMatch(mine::intersects)) {
					continue;
				}
				tries++;
				BlockPos at = ground(c, x, z, 4);
				if (at != null) { // its gate looks at the village
					int dx = cx - x, dz = cz - z;
					return Optional.of(new Place(at, Math.abs(dz) >= Math.abs(dx) ? dz < 0 ? Rotation.NONE : Rotation.CLOCKWISE_180 : dx > 0 ? Rotation.CLOCKWISE_90 : Rotation.COUNTERCLOCKWISE_90));
				}
			}
		}
		return Optional.empty();
	}

	/** The village the game starts in this chunk (as {@code ChunkGenerator.createStructures} picks it), or null. */
	private static StructureStart village(GenerationContext c) {
		var set = c.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(BuiltinStructureSets.VILLAGES);
		if (set == null) {
			return null;
		}
		List<StructureSet.StructureSelectionEntry> left = new ArrayList<>(set.structures());
		WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
		random.setLargeFeatureSeed(c.seed(), c.chunkPos().x, c.chunkPos().z);
		int weight = left.stream().mapToInt(StructureSet.StructureSelectionEntry::weight).sum();
		while (!left.isEmpty()) {
			int at = 0;
			if (left.size() > 1) {
				int w = random.nextInt(weight);
				for (StructureSet.StructureSelectionEntry e : left) {
					w -= e.weight();
					if (w < 0) {
						break;
					}
					at++;
				}
			}
			StructureSet.StructureSelectionEntry e = left.get(at);
			Structure s = e.structure().value();
			StructureStart start = s.generate(c.registryAccess(), c.chunkGenerator(), c.biomeSource(), c.randomState(), c.structureTemplateManager(), c.seed(), c.chunkPos(), 0,
					c.heightAccessor(), s.biomes()::contains);
			if (start.isValid()) {
				return start;
			}
			left.remove(at);
			weight -= e.weight();
		}
		return null;
	}

	@Override
	public StructureType<?> type() {
		return Dojo.TYPE;
	}
}
