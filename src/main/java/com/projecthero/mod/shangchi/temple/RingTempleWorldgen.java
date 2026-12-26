package com.projecthero.mod.shangchi.temple;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** v0.18.11 Shang-Chi: the temple's structure and piece, and its {@link TempleMaster}. */
public final class RingTempleWorldgen {
	public static final EntityType<TempleMaster> MASTER = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id("temple_master")),
			EntityType.Builder.of(TempleMaster::new, MobCategory.MISC).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).updateInterval(1).build("temple_master"));
	public static final StructureType<RingTempleStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
			ResourceKey.create(Registries.STRUCTURE_TYPE, ProjectHeroMod.id("ten_rings_temple")), () -> RingTempleStructure.CODEC);
	public static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
			ResourceKey.create(Registries.STRUCTURE_PIECE, ProjectHeroMod.id("ten_rings_temple")), RingTemplePiece::new);

	private RingTempleWorldgen() {
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(MASTER, TempleMaster.createAttributes());
		CourtBlock.initialize();
		MasterTrial.initialize();
	}
}
