package com.projecthero.mod.prison;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.prison.block.ContainmentRelayBlock;
import com.projecthero.mod.prison.block.PowerBreakerBlock;
import com.projecthero.mod.prison.block.RustedGrateBlock;
import com.projecthero.mod.prison.block.SecurityGateBlock;
import com.projecthero.mod.prison.block.ShockFloorBlock;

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

/** v0.18.7 Supervillain Prison: its blocks -- gates, breakers, the relay, electrified floors and rusted catwalk grates. */
public final class PrisonBlocks {
	public static SecurityGateBlock GATE;
	public static PowerBreakerBlock BREAKER;
	public static ContainmentRelayBlock RELAY;
	public static ShockFloorBlock SHOCK_FLOOR;
	public static RustedGrateBlock RUSTED_GRATE;
	public static BlockEntityType<PowerBreakerBlock.Entity> BREAKER_ENTITY;
	public static BlockEntityType<ContainmentRelayBlock.Entity> RELAY_ENTITY;

	public static BlockItem GATE_ITEM;
	public static BlockItem BREAKER_ITEM;
	public static BlockItem RELAY_ITEM;
	public static BlockItem SHOCK_FLOOR_ITEM;
	public static BlockItem RUSTED_GRATE_ITEM;

	private PrisonBlocks() {
	}

	public static void initialize() {
		GATE = block("security_gate", new SecurityGateBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
				.strength(-1.0f, 3600000.0f).sound(SoundType.NETHERITE_BLOCK).pushReaction(PushReaction.BLOCK).noLootTable()));
		BREAKER = block("power_breaker", new PowerBreakerBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
				.strength(-1.0f, 3600000.0f).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK).noLootTable()
				.lightLevel(s -> s.getValue(PowerBreakerBlock.ON) ? 7 : 2)));
		RELAY = block("containment_relay", new ContainmentRelayBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
				.strength(-1.0f, 3600000.0f).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK).noLootTable()
				.lightLevel(s -> 3 + s.getValue(ContainmentRelayBlock.POWER) * 4)));
		SHOCK_FLOOR = block("shock_floor", new ShockFloorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY)
				.strength(5.0f, 12.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().lightLevel(s -> 4)));
		RUSTED_GRATE = block("rusted_grate", new RustedGrateBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE)
				.strength(1.5f, 3.0f).sound(SoundType.CHAIN).noOcclusion().isViewBlocking((s, l, p) -> false)
				.isSuffocating((s, l, p) -> false)));

		BREAKER_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("power_breaker"),
				BlockEntityType.Builder.of(PowerBreakerBlock.Entity::new, BREAKER).build(null));
		RELAY_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("containment_relay"),
				BlockEntityType.Builder.of(ContainmentRelayBlock.Entity::new, RELAY).build(null));

		GATE_ITEM = item("security_gate", GATE);
		BREAKER_ITEM = item("power_breaker", BREAKER);
		RELAY_ITEM = item("containment_relay", RELAY);
		SHOCK_FLOOR_ITEM = item("shock_floor", SHOCK_FLOOR);
		RUSTED_GRATE_ITEM = item("rusted_grate", RUSTED_GRATE);
	}

	private static <B extends Block> B block(String path, B block) {
		return Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id(path)), block);
	}

	private static BlockItem item(String path, Block block) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)),
				new BlockItem(block, new Item.Properties()));
	}
}
