package com.projecthero.mod.hellgate.block;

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
 * v0.18.7: the Hell Gate's blocks -- the two traps that tick (Hellfire Vent, Soul Chain Anchor), Brittle Basalt, the Infernal
 * Contract (the puzzle), the Infernal Gate (throne / vault / secret), the Loose Brick and the Sealed Infernal Hoard.
 */
public final class HellGateBlocks {
	public static HellfireVentBlock VENT;
	public static SoulChainAnchorBlock ANCHOR;
	public static BrittleBasaltBlock BRITTLE_BASALT;
	public static InfernalContractBlock CONTRACT;
	public static InfernalGateBlock GATE;
	public static HiddenLatchBlock LATCH;
	public static HellVaultSealBlock VAULT_SEAL;

	public static BlockEntityType<HellfireVentBlockEntity> VENT_BE;
	public static BlockEntityType<SoulChainAnchorBlockEntity> ANCHOR_BE;

	public static BlockItem VENT_ITEM;
	public static BlockItem ANCHOR_ITEM;
	public static BlockItem BRITTLE_BASALT_ITEM;
	public static BlockItem CONTRACT_ITEM;
	public static BlockItem GATE_ITEM;
	public static BlockItem LATCH_ITEM;
	public static BlockItem VAULT_SEAL_ITEM;

	private HellGateBlocks() {
	}

	private static BlockBehaviour.Properties stone(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).sound(SoundType.GILDED_BLACKSTONE);
	}

	private static BlockBehaviour.Properties unbreakable(MapColor colour) {
		return stone(colour).strength(-1.0f, 3600000.0f).pushReaction(PushReaction.BLOCK).noLootTable();
	}

	public static void initialize() {
		VENT = block("hellfire_vent", new HellfireVentBlock(stone(MapColor.NETHER).strength(3.0f, 9.0f).requiresCorrectToolForDrops()
				.noLootTable().lightLevel(s -> 7)));
		ANCHOR = block("soul_chain_anchor", new SoulChainAnchorBlock(stone(MapColor.COLOR_BLACK).strength(3.0f, 9.0f).requiresCorrectToolForDrops()
				.noLootTable().lightLevel(s -> 6)));
		BRITTLE_BASALT = block("brittle_basalt", new BrittleBasaltBlock(unbreakable(MapColor.COLOR_BLACK).sound(SoundType.BASALT)
				.dynamicShape().noOcclusion().lightLevel(s -> s.getValue(BrittleBasaltBlock.STAGE) == 1 ? 9 : 3)));
		CONTRACT = block("infernal_contract", new InfernalContractBlock(unbreakable(MapColor.COLOR_RED).noOcclusion()
				.lightLevel(s -> s.getValue(InfernalContractBlock.STAGE) == InfernalContractBlock.SIGNED ? 8 : 3)));
		GATE = block("infernal_gate", new InfernalGateBlock(unbreakable(MapColor.COLOR_BLACK).lightLevel(s -> s.getValue(InfernalGateBlock.GROUP)
				== InfernalGateBlock.Group.SECRET ? 0 : 5)));
		LATCH = block("hidden_latch", new HiddenLatchBlock(stone(MapColor.COLOR_BLACK).strength(1.5f, 6.0f).requiresCorrectToolForDrops()));
		VAULT_SEAL = block("infernal_vault_seal", new HellVaultSealBlock(unbreakable(MapColor.GOLD).sound(SoundType.VAULT).lightLevel(s -> 8)));

		VENT_BE = be("hellfire_vent", BlockEntityType.Builder.of(HellfireVentBlockEntity::new, VENT).build(null));
		ANCHOR_BE = be("soul_chain_anchor", BlockEntityType.Builder.of(SoulChainAnchorBlockEntity::new, ANCHOR).build(null));

		VENT_ITEM = item("hellfire_vent", VENT);
		ANCHOR_ITEM = item("soul_chain_anchor", ANCHOR);
		BRITTLE_BASALT_ITEM = item("brittle_basalt", BRITTLE_BASALT);
		CONTRACT_ITEM = item("infernal_contract", CONTRACT);
		GATE_ITEM = item("infernal_gate", GATE);
		LATCH_ITEM = item("hidden_latch", LATCH);
		VAULT_SEAL_ITEM = item("infernal_vault_seal", VAULT_SEAL);
	}

	/** The blocks with a JEI info page. */
	public static Item[] infoItems() {
		return new Item[] { VENT_ITEM, ANCHOR_ITEM, BRITTLE_BASALT_ITEM, CONTRACT_ITEM, GATE_ITEM, LATCH_ITEM, VAULT_SEAL_ITEM };
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		for (Item i : new Item[] { VENT_ITEM, ANCHOR_ITEM, CONTRACT_ITEM, LATCH_ITEM }) {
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
