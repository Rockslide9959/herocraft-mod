package com.projecthero.mod.city.big;

import java.util.Optional;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** {@code projecthero:big_city}: every chunk of a big City is one start of this, holding one {@link BigCityPiece}. */
public final class BigCityStructure extends Structure {
	public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, ProjectHeroMod.id("big_city"));
	public static final MapCodec<BigCityStructure> CODEC = simpleCodec(BigCityStructure::new);

	public BigCityStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
		CitySites sites = CitySites.of(ctx.randomState());
		CityPlan p = sites == null ? null : sites.cityNear(ctx.chunkPos().x, ctx.chunkPos().z, 0);
		if (p == null) {
			return Optional.empty();
		}
		// the game checks the biome here: every chunk of a City stands or falls with its centre
		return Optional.of(new GenerationStub(new BlockPos(p.cx, 64, p.cz), b -> b.addPiece(new BigCityPiece(p, ctx.chunkPos()))));
	}

	@Override
	public StructureType<?> type() {
		return BigCities.STRUCTURE;
	}
}
