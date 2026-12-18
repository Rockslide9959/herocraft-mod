package com.projecthero.mod.atlantis.block;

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
 * v0.18.7: the Sunken City's blocks.
 * <ul>
 * <li>The flooded-gate lock: {@link TideValveBlock} x3 in the Hall of Tides, {@link TideCarvingBlock} x3 at the watchtowers'
 * feet, and the {@link AtlanteanGateBlock} floodgates (tides / vault / secret).</li>
 * <li>Traps: {@link FloodSluiceBlock} + {@link FloodTriggerBlock} (flooding chambers), {@link SentryEyeBlock} (beam eyes).</li>
 * <li>Air: {@link BreathCoralBlock} in every air pocket.</li>
 * <li>The secret: {@link ConchSwitchBlock}. The treasury: {@link AtlanteanVaultSealBlock}.</li>
 * </ul>
 */
public final class AtlantisBlocks {
	public static AtlanteanGateBlock FLOODGATE;
	public static TideValveBlock TIDE_VALVE;
	public static TideCarvingBlock TIDE_CARVING;
	public static FloodSluiceBlock FLOOD_SLUICE;
	public static FloodTriggerBlock FLOOD_TRIGGER;
	public static SentryEyeBlock SENTRY_EYE;
	public static BreathCoralBlock BREATH_CORAL;
	public static ConchSwitchBlock CONCH_SWITCH;
	public static AtlanteanVaultSealBlock VAULT_SEAL;
	public static TideAltarBlock TIDE_ALTAR;
	public static MaelstromHeartBlock MAELSTROM_HEART;

	public static BlockEntityType<FloodSluiceBlockEntity> FLOOD_SLUICE_BE;
	public static BlockEntityType<SentryEyeBlockEntity> SENTRY_EYE_BE;
	public static BlockEntityType<MaelstromHeartBlockEntity> MAELSTROM_HEART_BE;

	public static BlockItem FLOODGATE_ITEM;
	public static BlockItem TIDE_VALVE_ITEM;
	public static BlockItem TIDE_CARVING_ITEM;
	public static BlockItem FLOOD_SLUICE_ITEM;
	public static BlockItem FLOOD_TRIGGER_ITEM;
	public static BlockItem SENTRY_EYE_ITEM;
	public static BlockItem BREATH_CORAL_ITEM;
	public static BlockItem CONCH_SWITCH_ITEM;
	public static BlockItem VAULT_SEAL_ITEM;
	public static BlockItem TIDE_ALTAR_ITEM;
	public static BlockItem MAELSTROM_HEART_ITEM;

	private AtlantisBlocks() {
	}

	private static BlockBehaviour.Properties stone(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).sound(SoundType.STONE);
	}

	private static BlockBehaviour.Properties unbreakable(MapColor colour) {
		return stone(colour).strength(-1.0f, 3600000.0f).pushReaction(PushReaction.BLOCK).noLootTable();
	}

	public static void initialize() {
		FLOODGATE = block("atlantean_floodgate", new AtlanteanGateBlock(unbreakable(MapColor.WARPED_STEM).sound(SoundType.METAL)));
		TIDE_VALVE = block("tide_valve", new TideValveBlock(unbreakable(MapColor.DIAMOND).sound(SoundType.COPPER).lightLevel(s -> 6)));
		TIDE_CARVING = block("tide_carving", new TideCarvingBlock(unbreakable(MapColor.DIAMOND).lightLevel(s -> 4)));
		FLOOD_SLUICE = block("flood_sluice", new FloodSluiceBlock(unbreakable(MapColor.DIAMOND).sound(SoundType.COPPER)));
		FLOOD_TRIGGER = block("flood_trigger", new FloodTriggerBlock(unbreakable(MapColor.DIAMOND)));
		SENTRY_EYE = block("sentry_eye", new SentryEyeBlock(stone(MapColor.DIAMOND).strength(4.0f, 9.0f).requiresCorrectToolForDrops().noLootTable()
				.lightLevel(s -> s.getValue(SentryEyeBlock.LIT) ? 12 : 4)));
		BREATH_CORAL = block("breath_coral", new BreathCoralBlock(unbreakable(MapColor.COLOR_LIGHT_BLUE).sound(SoundType.CORAL_BLOCK).lightLevel(s -> 11)));
		CONCH_SWITCH = block("conch_switch", new ConchSwitchBlock(unbreakable(MapColor.COLOR_PINK).sound(SoundType.CORAL_BLOCK)));
		VAULT_SEAL = block("atlantean_vault_seal", new AtlanteanVaultSealBlock(unbreakable(MapColor.GOLD).sound(SoundType.VAULT).lightLevel(s -> 6)));
		TIDE_ALTAR = block("tide_altar", new TideAltarBlock(stone(MapColor.COLOR_PURPLE).strength(8.0f, 1200.0f).requiresCorrectToolForDrops().noLootTable()
				.pushReaction(PushReaction.BLOCK).lightLevel(s -> s.getValue(TideAltarBlock.LIT) ? 13 : 2)));
		MAELSTROM_HEART = block("maelstrom_heart", new MaelstromHeartBlock(unbreakable(MapColor.COLOR_PURPLE).lightLevel(s -> 15)));

		FLOOD_SLUICE_BE = be("flood_sluice", BlockEntityType.Builder.of(FloodSluiceBlockEntity::new, FLOOD_SLUICE).build(null));
		SENTRY_EYE_BE = be("sentry_eye", BlockEntityType.Builder.of(SentryEyeBlockEntity::new, SENTRY_EYE).build(null));
		MAELSTROM_HEART_BE = be("maelstrom_heart", BlockEntityType.Builder.of(MaelstromHeartBlockEntity::new, MAELSTROM_HEART).build(null));

		FLOODGATE_ITEM = item("atlantean_floodgate", FLOODGATE);
		TIDE_VALVE_ITEM = item("tide_valve", TIDE_VALVE);
		TIDE_CARVING_ITEM = item("tide_carving", TIDE_CARVING);
		FLOOD_SLUICE_ITEM = item("flood_sluice", FLOOD_SLUICE);
		FLOOD_TRIGGER_ITEM = item("flood_trigger", FLOOD_TRIGGER);
		SENTRY_EYE_ITEM = item("sentry_eye", SENTRY_EYE);
		BREATH_CORAL_ITEM = item("breath_coral", BREATH_CORAL);
		CONCH_SWITCH_ITEM = item("conch_switch", CONCH_SWITCH);
		VAULT_SEAL_ITEM = item("atlantean_vault_seal", VAULT_SEAL);
		TIDE_ALTAR_ITEM = item("tide_altar", TIDE_ALTAR);
		MAELSTROM_HEART_ITEM = item("maelstrom_heart", MAELSTROM_HEART);
	}

	/** The blocks with a JEI info page (the ones a player meets and has to understand). */
	public static Item[] infoItems() {
		return new Item[] { FLOODGATE_ITEM, TIDE_VALVE_ITEM, TIDE_CARVING_ITEM, FLOOD_SLUICE_ITEM, FLOOD_TRIGGER_ITEM, SENTRY_EYE_ITEM,
				BREATH_CORAL_ITEM, CONCH_SWITCH_ITEM, VAULT_SEAL_ITEM, TIDE_ALTAR_ITEM, MAELSTROM_HEART_ITEM };
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		for (Item i : new Item[] { TIDE_VALVE_ITEM, TIDE_CARVING_ITEM, SENTRY_EYE_ITEM, BREATH_CORAL_ITEM }) {
			output.accept(i);
		}
	}

	private static <B extends Block> B block(String path, B block) {
		return Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id(path)), block);
	}

	private static <T extends net.minecraft.world.level.block.entity.BlockEntity> BlockEntityType<T> be(String path, BlockEntityType<T> type) {
		return Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id(path), type);
	}

	private static BlockItem item(String path, Block block) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)),
				new BlockItem(block, new Item.Properties()));
	}
}
