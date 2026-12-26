package com.projecthero.mod.city.big;

import java.util.Optional;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Vec3i;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * The spread of v0.16.2's 240-block City. With big Cities on it starts no new ones, but the ones already in a world are
 * still found by {@code /locate} and City Maps: the search reads those from the saved chunk before it asks here.
 */
public final class OldCityPlacement extends RandomSpreadStructurePlacement {
	public static final MapCodec<OldCityPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			ExtraCodecs.POSITIVE_INT.fieldOf("spacing").forGetter(RandomSpreadStructurePlacement::spacing),
			ExtraCodecs.NON_NEGATIVE_INT.fieldOf("separation").forGetter(RandomSpreadStructurePlacement::separation),
			ExtraCodecs.NON_NEGATIVE_INT.fieldOf("salt").forGetter(p -> p.salt()),
			ExclusionZone.CODEC.optionalFieldOf("exclusion_zone").forGetter(p -> p.exclusionZone()))
			.apply(i, OldCityPlacement::new));

	public OldCityPlacement(int spacing, int separation, int salt, Optional<ExclusionZone> zone) {
		super(Vec3i.ZERO, FrequencyReductionMethod.DEFAULT, 1, salt, zone, spacing, separation, RandomSpreadType.LINEAR);
	}

	@Override
	public boolean applyAdditionalChunkRestrictions(int chunkX, int chunkZ, long seed) {
		return !BigCities.enabled();
	}

	@Override
	public StructurePlacementType<?> type() {
		return BigCities.OLD_PLACEMENT;
	}
}
