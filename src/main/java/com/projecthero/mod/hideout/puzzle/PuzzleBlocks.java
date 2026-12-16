package com.projecthero.mod.hideout.puzzle;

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
 * v0.18.7: the hideout puzzle and trap blocks -- the {@link PuzzleLockBlock} that opens a secret room when its puzzle is
 * solved, the {@link CrusherTrapBlock} that slams down on a rhythm; the pits reuse the Ancient Temple's crumbling floor ({@code TempleBlocks.CRUMBLING_FLOOR}).
 */
public final class PuzzleBlocks {
	public static PuzzleLockBlock PUZZLE_LOCK;
	public static CrusherTrapBlock CRUSHER;
	public static BlockEntityType<PuzzleLockBlock.Entity> PUZZLE_LOCK_ENTITY;
	public static BlockEntityType<CrusherTrapBlock.Entity> CRUSHER_ENTITY;
	public static BlockItem PUZZLE_LOCK_ITEM;
	public static BlockItem CRUSHER_ITEM;

	private PuzzleBlocks() {
	}

	public static void initialize() {
		PUZZLE_LOCK = block("puzzle_lock", new PuzzleLockBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
				.strength(-1.0f, 3600000.0f).sound(SoundType.CHISELED_BOOKSHELF).pushReaction(PushReaction.BLOCK).noLootTable()));
		CRUSHER = block("crusher_trap", new CrusherTrapBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
				.strength(-1.0f, 3600000.0f).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK).noOcclusion().noLootTable()));
		PUZZLE_LOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("puzzle_lock"),
				BlockEntityType.Builder.of(PuzzleLockBlock.Entity::new, PUZZLE_LOCK).build(null));
		CRUSHER_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("crusher_trap"),
				BlockEntityType.Builder.of(CrusherTrapBlock.Entity::new, CRUSHER).build(null));
		PUZZLE_LOCK_ITEM = item("puzzle_lock", PUZZLE_LOCK);
		CRUSHER_ITEM = item("crusher_trap", CRUSHER);
	}

	private static <B extends Block> B block(String path, B block) {
		return Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id(path)), block);
	}

	private static BlockItem item(String path, Block block) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)),
				new BlockItem(block, new Item.Properties()));
	}
}
