package com.projecthero.mod.coraltemple.block;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * v0.18.7: the Coral Temple of the Tide's blocks -- the Tide Engine (floods and drains the tide chamber), its gates, the
 * two Tide Wheels, spike coral, the urchin dart trap, the Tide Shrines that heal the Priestess, her Coral Cage and the
 * sealed Tide Vault.
 */
public final class CoralTempleBlocks {
	public static TideEngineBlock TIDE_ENGINE;
	public static BlockEntityType<TideEngineBlockEntity> TIDE_ENGINE_BE;
	public static Block TIDE_GATE;
	public static TideWheelBlock TIDE_WHEEL;
	public static SpikeCoralBlock SPIKE_CORAL;
	public static UrchinTrapBlock URCHIN_TRAP;
	public static BlockEntityType<UrchinTrapBlock.Entity> URCHIN_TRAP_BE;
	public static TideShrineBlock TIDE_SHRINE;
	public static CoralCageBlock CORAL_CAGE;
	public static TideSealBlock TIDE_SEAL;

	public static BlockItem SPIKE_CORAL_ITEM;
	public static BlockItem TIDE_SHRINE_ITEM;
	public static BlockItem TIDE_WHEEL_ITEM;
	public static BlockItem URCHIN_TRAP_ITEM;
	public static BlockItem TIDE_SEAL_ITEM;

	private CoralTempleBlocks() {
	}

	public static void initialize() {
		TIDE_ENGINE = block("tide_engine", new TideEngineBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WARPED_WART_BLOCK)
				.strength(-1.0f, 3600000.0f).sound(SoundType.STONE).lightLevel(s -> 9).pushReaction(PushReaction.BLOCK).noLootTable()));
		TIDE_ENGINE_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("tide_engine"),
				BlockEntityType.Builder.of(TideEngineBlockEntity::new, TIDE_ENGINE).build(null));
		TIDE_GATE = block("tide_gate", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN)
				.strength(-1.0f, 3600000.0f).sound(SoundType.STONE).lightLevel(s -> 3).pushReaction(PushReaction.BLOCK).noLootTable()));
		TIDE_WHEEL = block("tide_wheel", new TideWheelBlock(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD)
				.strength(-1.0f, 3600000.0f).sound(SoundType.COPPER).lightLevel(s -> s.getValue(TideWheelBlock.TURNED) ? 10 : 4)
				.pushReaction(PushReaction.BLOCK).noLootTable()));
		SPIKE_CORAL = block("spike_coral", new SpikeCoralBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED)
				.strength(1.5f, 3.0f).sound(SoundType.CORAL_BLOCK).noCollission().noOcclusion().lightLevel(s -> 2)));
		URCHIN_TRAP = block("urchin_trap", new UrchinTrapBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
				.strength(3.0f, 6.0f).sound(SoundType.STONE).requiresCorrectToolForDrops()));
		URCHIN_TRAP_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("urchin_trap"),
				BlockEntityType.Builder.of(UrchinTrapBlock.Entity::new, URCHIN_TRAP).build(null));
		TIDE_SHRINE = block("tide_shrine", new TideShrineBlock(BlockBehaviour.Properties.of().mapColor(MapColor.DIAMOND)
				.strength(2.0f, 6.0f).sound(SoundType.GLASS).lightLevel(s -> 15).noLootTable()));
		CORAL_CAGE = block("coral_cage", new CoralCageBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PINK)
				.strength(1.0f, 2.0f).sound(SoundType.CORAL_BLOCK).noLootTable().pushReaction(PushReaction.DESTROY)));
		TIDE_SEAL = block("tide_seal", new TideSealBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN)
				.strength(-1.0f, 3600000.0f).sound(SoundType.VAULT).lightLevel(s -> 6).pushReaction(PushReaction.BLOCK).noLootTable()));

		SPIKE_CORAL_ITEM = item("spike_coral", SPIKE_CORAL);
		TIDE_SHRINE_ITEM = item("tide_shrine", TIDE_SHRINE);
		TIDE_WHEEL_ITEM = item("tide_wheel", TIDE_WHEEL);
		URCHIN_TRAP_ITEM = item("urchin_trap", URCHIN_TRAP);
		TIDE_SEAL_ITEM = item("tide_seal", TIDE_SEAL);
	}

	private static <B extends Block> B block(String path, B block) {
		return Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id(path)), block);
	}

	private static BlockItem item(String path, Block block) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)),
				new BlockItem(block, new Item.Properties()));
	}
}
