package com.projecthero.mod.space.mars.city;

import java.util.Optional;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * v0.18.2: {@code projecthero:martian_city}, so that {@code /locate structure} can find one. The city itself is terrain ({@link MarsDeep}),
 * also under ground explored before v0.18.2, so nothing is ever placed by this structure.
 */
public final class MartianCityStructure extends Structure {
	public static final MapCodec<MartianCityStructure> CODEC = simpleCodec(MartianCityStructure::new);

	public MartianCityStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
		return Optional.empty();
	}

	@Override
	public StructureType<?> type() {
		return MarsCities.STRUCTURE;
	}

	/** {@code found}, or the nearest city if one is asked for and closer. */
	public static Pair<BlockPos, Holder<Structure>> locate(ServerLevel level, HolderSet<Structure> wanted, BlockPos from, Pair<BlockPos, Holder<Structure>> found) {
		for (Holder<Structure> h : wanted) {
			CityPlan p = h.value() instanceof MartianCityStructure ? MarsCities.nearest(level, from) : null;
			if (p != null) {
				BlockPos at = new BlockPos(p.cx, p.gateY + 1, p.cz);
				if (found == null || from.distSqr(at.atY(from.getY())) < from.distSqr(found.getFirst().atY(from.getY()))) {
					found = Pair.of(at, h);
				}
			}
		}
		return found;
	}
}
