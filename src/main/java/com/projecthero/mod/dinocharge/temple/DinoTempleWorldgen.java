package com.projecthero.mod.dinocharge.temple;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.dinocharge.Energem;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.material.MapColor;

/**
 * v0.18.2: the Dino Charge Temple's registrations -- its structure type and piece type (the JSON half is
 * {@code worldgen/structure[_set]/dino_temple.json}), and the Energem Altar block, block entity and item.
 */
public final class DinoTempleWorldgen {
	public static StructureType<DinoTempleStructure> TEMPLE;
	public static StructurePieceType TEMPLE_PIECE;
	public static Block ALTAR;
	public static BlockEntityType<EnergemAltarBlockEntity> ALTAR_BE;
	public static Item ALTAR_ITEM;

	private static final Energem[] ORDER = { Energem.RED_ENERGEM, Energem.BLACK_ENERGEM, Energem.BLUE_ENERGEM, Energem.GREEN_ENERGEM, Energem.PINK_ENERGEM };

	private DinoTempleWorldgen() {
	}

	public static void initialize() {
		TEMPLE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
				ResourceKey.create(Registries.STRUCTURE_TYPE, ProjectHeroMod.id("dino_temple")), () -> DinoTempleStructure.CODEC);
		TEMPLE_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
				ResourceKey.create(Registries.STRUCTURE_PIECE, ProjectHeroMod.id("dino_temple")), DinoTemplePiece::new);
		ALTAR = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("energem_altar"),
				new EnergemAltarBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(-1f, 3600000f).noLootTable()
						.sound(SoundType.STONE).lightLevel(s -> s.getValue(EnergemAltarBlock.PHASE) == EnergemAltarBlock.READY ? 12 : 3)
						.noOcclusion()));
		ALTAR_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("energem_altar"),
				FabricBlockEntityTypeBuilder.create(EnergemAltarBlockEntity::new, ALTAR).build());
		ALTAR_ITEM = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("energem_altar"),
				new BlockItem(ALTAR, new Item.Properties().rarity(Rarity.EPIC)));
	}

	/** The Ranger an altar state holds. */
	public static Energem rangerOf(BlockState altar) {
		return ORDER[altar.getValue(EnergemAltarBlock.COLOR)];
	}

	public static int indexOf(Energem ranger) {
		for (int i = 0; i < ORDER.length; i++) {
			if (ORDER[i] == ranger) {
				return i;
			}
		}
		return 0;
	}

	public static Energem[] order() {
		return ORDER.clone();
	}

	/** The altar's Energem colour (0xRRGGBB). */
	public static int colorOf(BlockState altar) {
		return rangerOf(altar).color & 0xFFFFFF;
	}
}
