package com.projecthero.mod.space.block;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** v0.17.7 space travel, phase 2: the block entity types of the Cryo Geyser and the structure markers. */
public final class SpaceBlockEntities {
	public static BlockEntityType<CryoGeyserBlockEntity> CRYO_GEYSER;
	public static BlockEntityType<SpaceMarkerBlockEntity> MARKER;

	private SpaceBlockEntities() {
	}

	public static void initialize() {
		CRYO_GEYSER = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("cryo_geyser"),
				BlockEntityType.Builder.of(CryoGeyserBlockEntity::new, SpaceBlocks.CRYO_GEYSER).build(null));
		MARKER = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("space_marker"),
				BlockEntityType.Builder.of(SpaceMarkerBlockEntity::new, SpaceBlocks.ARES_COLOSSUS_MARKER, SpaceBlocks.PIRATE_SPAWNER_MARKER,
						SpaceBlocks.MOON_MAW_MARKER).build(null));
	}
}
