package com.projecthero.mod.abyssalrig.block;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * v0.18.7: the Abyssal Research Rig's blocks.
 * <ul>
 * <li>The pressure-door puzzle: {@link BallastValveBlock}, {@link PressureGaugeBlock}, {@link PressureDoorBlock}.</li>
 * <li>Traps: {@link ShockEmitterBlock} (electrified water), {@link ImplosionCoreBlock} + {@link #BULKHEAD} (the imploding
 * glass tube).</li>
 * <li>{@link SecretHatchBlock} (the way into the secret lab) and {@link RigVaultSealBlock} (the reward).</li>
 * </ul>
 */
public final class RigBlocks {
	public static BallastValveBlock VALVE;
	public static PressureGaugeBlock GAUGE;
	public static PressureDoorBlock DOOR;
	public static ShockEmitterBlock SHOCK_EMITTER;
	public static ImplosionCoreBlock IMPLOSION_CORE;
	public static Block BULKHEAD;
	public static SecretHatchBlock SECRET_HATCH;
	public static RigVaultSealBlock VAULT_SEAL;

	public static BlockEntityType<ShockEmitterBlock.Ticker> SHOCK_EMITTER_BE;
	public static BlockEntityType<ImplosionCoreBlockEntity> IMPLOSION_CORE_BE;

	public static BlockItem VALVE_ITEM;
	public static BlockItem GAUGE_ITEM;
	public static BlockItem DOOR_ITEM;
	public static BlockItem SHOCK_EMITTER_ITEM;
	public static BlockItem IMPLOSION_CORE_ITEM;
	public static BlockItem BULKHEAD_ITEM;
	public static BlockItem SECRET_HATCH_ITEM;
	public static BlockItem VAULT_SEAL_ITEM;

	private RigBlocks() {
	}

	private static BlockBehaviour.Properties metal(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).sound(SoundType.METAL);
	}

	private static BlockBehaviour.Properties unbreakable(MapColor colour) {
		return metal(colour).strength(-1.0f, 3600000.0f).pushReaction(PushReaction.BLOCK).noLootTable();
	}

	public static void initialize() {
		VALVE = block("rig_ballast_valve", new BallastValveBlock(unbreakable(MapColor.COLOR_RED)));
		GAUGE = block("rig_pressure_gauge", new PressureGaugeBlock(unbreakable(MapColor.METAL).lightLevel(s -> 4)));
		DOOR = block("rig_pressure_door", new PressureDoorBlock(unbreakable(MapColor.COLOR_YELLOW)));
		SHOCK_EMITTER = block("rig_shock_emitter", new ShockEmitterBlock(metal(MapColor.COLOR_YELLOW).strength(4.0f, 9.0f)
				.requiresCorrectToolForDrops().noLootTable().lightLevel(s -> s.getValue(ShockEmitterBlock.LIVE_STATE) ? 12 : 5)));
		IMPLOSION_CORE = block("rig_strain_sensor", new ImplosionCoreBlock(unbreakable(MapColor.COLOR_ORANGE).lightLevel(s -> 3)));
		BULKHEAD = block("rig_bulkhead", new Block(unbreakable(MapColor.COLOR_GRAY)));
		SECRET_HATCH = block("rig_secret_hatch", new SecretHatchBlock(unbreakable(MapColor.COLOR_GRAY)));
		VAULT_SEAL = block("rig_vault_seal", new RigVaultSealBlock(unbreakable(MapColor.COLOR_CYAN).sound(SoundType.VAULT).lightLevel(s -> 7)));

		SHOCK_EMITTER_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("rig_shock_emitter"),
				BlockEntityType.Builder.of(ShockEmitterBlock.Ticker::new, SHOCK_EMITTER).build(null));
		IMPLOSION_CORE_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("rig_strain_sensor"),
				BlockEntityType.Builder.of(ImplosionCoreBlockEntity::new, IMPLOSION_CORE).build(null));

		VALVE_ITEM = item("rig_ballast_valve", VALVE);
		GAUGE_ITEM = item("rig_pressure_gauge", GAUGE);
		DOOR_ITEM = item("rig_pressure_door", DOOR);
		SHOCK_EMITTER_ITEM = item("rig_shock_emitter", SHOCK_EMITTER);
		IMPLOSION_CORE_ITEM = item("rig_strain_sensor", IMPLOSION_CORE);
		BULKHEAD_ITEM = item("rig_bulkhead", BULKHEAD);
		SECRET_HATCH_ITEM = item("rig_secret_hatch", SECRET_HATCH);
		VAULT_SEAL_ITEM = item("rig_vault_seal", VAULT_SEAL);
	}

	/** The blocks with a JEI info page. */
	public static Item[] infoItems() {
		return new Item[] { VALVE_ITEM, GAUGE_ITEM, DOOR_ITEM, SHOCK_EMITTER_ITEM, IMPLOSION_CORE_ITEM, SECRET_HATCH_ITEM, VAULT_SEAL_ITEM };
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		for (Item i : new Item[] { VALVE_ITEM, GAUGE_ITEM, SHOCK_EMITTER_ITEM }) {
			output.accept(i);
		}
	}

	private static <B extends Block> B block(String path, B block) {
		return Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id(path)), block);
	}

	private static BlockItem item(String path, Block block) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)),
				new BlockItem(block, new Item.Properties()));
	}
}
