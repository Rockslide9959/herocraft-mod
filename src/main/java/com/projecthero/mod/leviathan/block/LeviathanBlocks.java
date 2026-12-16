package com.projecthero.mod.leviathan.block;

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
 * v0.18.7: Leviathan's Graveyard's blocks: the Litany puzzle's {@link GlowNodeBlock}s and the {@link BoneSealBlock}s
 * they open, the Neck's {@link RiptideVentBlock}s, and the Reliquary's {@link ReliquarySealBlock}s.
 */
public final class LeviathanBlocks {
	public static GlowNodeBlock GLOW_NODE;
	public static BoneSealBlock BONE_SEAL;
	public static RiptideVentBlock RIPTIDE_VENT;
	public static ReliquarySealBlock RELIQUARY_SEAL;

	public static BlockEntityType<GlowNodeBlockEntity> GLOW_NODE_BE;
	public static BlockEntityType<RiptideVentBlockEntity> RIPTIDE_VENT_BE;

	public static BlockItem GLOW_NODE_ITEM;
	public static BlockItem BONE_SEAL_ITEM;
	public static BlockItem RIPTIDE_VENT_ITEM;
	public static BlockItem RELIQUARY_SEAL_ITEM;

	private LeviathanBlocks() {
	}

	private static BlockBehaviour.Properties unbreakable(MapColor colour, SoundType sound) {
		return BlockBehaviour.Properties.of().mapColor(colour).sound(sound).strength(-1.0f, 3600000.0f).pushReaction(PushReaction.BLOCK).noLootTable();
	}

	public static void initialize() {
		GLOW_NODE = block("glow_node", new GlowNodeBlock(unbreakable(MapColor.COLOR_CYAN, SoundType.FROGLIGHT).noOcclusion()
				.lightLevel(s -> s.getValue(GlowNodeBlock.LIT) ? 14 : 5)));
		BONE_SEAL = block("bone_seal", new BoneSealBlock(unbreakable(MapColor.SAND, SoundType.BONE_BLOCK)));
		RIPTIDE_VENT = block("riptide_vent", new RiptideVentBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SAND).sound(SoundType.BONE_BLOCK)
				.strength(3.0f, 9.0f).requiresCorrectToolForDrops().noLootTable()));
		RELIQUARY_SEAL = block("reliquary_seal", new ReliquarySealBlock(unbreakable(MapColor.COLOR_CYAN, SoundType.VAULT).lightLevel(s -> 7)));

		GLOW_NODE_BE = be("glow_node", BlockEntityType.Builder.of(GlowNodeBlockEntity::new, GLOW_NODE).build(null));
		RIPTIDE_VENT_BE = be("riptide_vent", BlockEntityType.Builder.of(RiptideVentBlockEntity::new, RIPTIDE_VENT).build(null));

		GLOW_NODE_ITEM = item("glow_node", GLOW_NODE);
		BONE_SEAL_ITEM = item("bone_seal", BONE_SEAL);
		RIPTIDE_VENT_ITEM = item("riptide_vent", RIPTIDE_VENT);
		RELIQUARY_SEAL_ITEM = item("reliquary_seal", RELIQUARY_SEAL);
	}

	/** The blocks with a JEI info page. */
	public static Item[] infoItems() {
		return new Item[] { GLOW_NODE_ITEM, BONE_SEAL_ITEM, RIPTIDE_VENT_ITEM, RELIQUARY_SEAL_ITEM };
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(GLOW_NODE_ITEM);
		output.accept(RIPTIDE_VENT_ITEM);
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
