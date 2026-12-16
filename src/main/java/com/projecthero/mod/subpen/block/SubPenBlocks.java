package com.projecthero.mod.subpen.block;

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
 * v0.18.7: the Sunken Submarine Pen's blocks -- the pump puzzle (pump, valve, intake, bulkhead), the traps (live
 * torpedo tube, depth-charge rack) and the Commander's Strongbox (a sealed Tier 3 Hero Vault).
 */
public final class SubPenBlocks {
	public static PumpBlock PUMP;
	public static ValveBlock VALVE;
	public static IntakeBlock INTAKE;
	public static BulkheadBlock BULKHEAD;
	public static SubPenSealBlock SEAL;
	public static TorpedoTubeBlock TUBE;
	public static DepthChargeBlock CHARGE;

	public static BlockEntityType<TorpedoTubeBlockEntity> TUBE_BE;
	public static BlockEntityType<DepthChargeBlockEntity> CHARGE_BE;

	public static BlockItem PUMP_ITEM;
	public static BlockItem VALVE_ITEM;
	public static BlockItem INTAKE_ITEM;
	public static BlockItem BULKHEAD_ITEM;
	public static BlockItem SEAL_ITEM;
	public static BlockItem TUBE_ITEM;
	public static BlockItem CHARGE_ITEM;

	private SubPenBlocks() {
	}

	private static BlockBehaviour.Properties unbreakable(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).strength(-1.0f, 3600000.0f).sound(SoundType.METAL)
				.pushReaction(PushReaction.BLOCK).noLootTable();
	}

	public static void initialize() {
		PUMP = block("sub_pen_pump", new PumpBlock(unbreakable(MapColor.COLOR_YELLOW).lightLevel(s -> s.getValue(PumpBlock.PHASE) == 1 ? 11 : 4)));
		VALVE = block("sub_pen_valve", new ValveBlock(unbreakable(MapColor.COLOR_RED)));
		INTAKE = block("sub_pen_intake", new IntakeBlock(unbreakable(MapColor.METAL)));
		BULKHEAD = block("sub_pen_bulkhead", new BulkheadBlock(unbreakable(MapColor.COLOR_GRAY).lightLevel(s -> 3)));
		SEAL = block("sub_pen_seal", new SubPenSealBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WARPED_WART_BLOCK)
				.strength(-1.0f, 3600000.0f).sound(SoundType.VAULT).lightLevel(s -> 6).pushReaction(PushReaction.BLOCK).noLootTable()));
		TUBE = block("torpedo_tube", new TorpedoTubeBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
				.strength(4.0f, 12.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noLootTable()));
		CHARGE = block("depth_charge_rack", new DepthChargeBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
				.strength(3.0f, 9.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().lightLevel(s -> 3).noLootTable()));

		TUBE_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("torpedo_tube"),
				BlockEntityType.Builder.of(TorpedoTubeBlockEntity::new, TUBE).build(null));
		CHARGE_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("depth_charge_rack"),
				BlockEntityType.Builder.of(DepthChargeBlockEntity::new, CHARGE).build(null));

		PUMP_ITEM = item("sub_pen_pump", PUMP);
		VALVE_ITEM = item("sub_pen_valve", VALVE);
		INTAKE_ITEM = item("sub_pen_intake", INTAKE);
		BULKHEAD_ITEM = item("sub_pen_bulkhead", BULKHEAD);
		SEAL_ITEM = item("sub_pen_seal", SEAL);
		TUBE_ITEM = item("torpedo_tube", TUBE);
		CHARGE_ITEM = item("depth_charge_rack", CHARGE);
	}

	private static <B extends Block> B block(String path, B block) {
		return Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id(path)), block);
	}

	private static BlockItem item(String path, Block block) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)),
				new BlockItem(block, new Item.Properties()));
	}
}
