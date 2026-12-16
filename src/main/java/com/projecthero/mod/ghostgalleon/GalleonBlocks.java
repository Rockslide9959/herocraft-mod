package com.projecthero.mod.ghostgalleon;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ghostgalleon.block.BarnacledGateBlock;
import com.projecthero.mod.ghostgalleon.block.CaptainsLockBlock;
import com.projecthero.mod.ghostgalleon.block.LooseCannonBlock;
import com.projecthero.mod.ghostgalleon.block.RottedDeckBlock;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * v0.18.7 Ghost Galleon blocks: the collapsing Rotted Deck, the Loose Cannon (decor + falling trap), the Captain's Lock and the
 * Barnacled Portcullis (the log-page puzzle) and the False Hull (a thin, hollow-sounding plank wall in front of the secret cargo
 * room: it breaks in a moment, the real hull does not).
 */
public final class GalleonBlocks {
	public static RottedDeckBlock ROTTED_DECK;
	public static LooseCannonBlock LOOSE_CANNON;
	public static CaptainsLockBlock CAPTAINS_LOCK;
	public static BarnacledGateBlock BARNACLED_GATE;
	public static Block FALSE_HULL;

	public static BlockItem ROTTED_DECK_ITEM;
	public static BlockItem LOOSE_CANNON_ITEM;
	public static BlockItem CAPTAINS_LOCK_ITEM;
	public static BlockItem BARNACLED_GATE_ITEM;
	public static BlockItem FALSE_HULL_ITEM;

	private GalleonBlocks() {
	}

	public static void initialize() {
		ROTTED_DECK = block("rotted_deck", new RottedDeckBlock(BlockBehaviour.Properties.of()
				.mapColor(MapColor.COLOR_BROWN).strength(0.5f, 1.0f).sound(SoundType.WOOD).noLootTable()));
		LOOSE_CANNON = block("loose_cannon", new LooseCannonBlock(BlockBehaviour.Properties.of()
				.mapColor(MapColor.METAL).strength(4.0f, 8.0f).sound(SoundType.ANVIL).noOcclusion().requiresCorrectToolForDrops()));
		CAPTAINS_LOCK = block("captains_lock", new CaptainsLockBlock(BlockBehaviour.Properties.of()
				.mapColor(MapColor.WOOD).strength(-1.0f, 3600000.0f).sound(SoundType.WOOD).lightLevel(s -> 3 + s.getValue(CaptainsLockBlock.PAGES) * 3)
				.pushReaction(PushReaction.BLOCK).noLootTable()));
		BARNACLED_GATE = block("barnacled_gate", new BarnacledGateBlock(BlockBehaviour.Properties.of()
				.mapColor(MapColor.METAL).strength(-1.0f, 3600000.0f).sound(SoundType.CHAIN).noOcclusion()
				.isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false).pushReaction(PushReaction.BLOCK).noLootTable()));
		FALSE_HULL = block("false_hull", new Block(BlockBehaviour.Properties.of()
				.mapColor(MapColor.COLOR_BROWN).strength(0.4f, 0.5f).sound(SoundType.WOOD).noLootTable()));

		ROTTED_DECK_ITEM = item("rotted_deck", ROTTED_DECK);
		LOOSE_CANNON_ITEM = item("loose_cannon", LOOSE_CANNON);
		CAPTAINS_LOCK_ITEM = item("captains_lock", CAPTAINS_LOCK);
		BARNACLED_GATE_ITEM = item("barnacled_gate", BARNACLED_GATE);
		FALSE_HULL_ITEM = item("false_hull", FALSE_HULL);
	}

	public static Item[] items() {
		return new Item[] { LOOSE_CANNON_ITEM, ROTTED_DECK_ITEM, FALSE_HULL_ITEM, CAPTAINS_LOCK_ITEM, BARNACLED_GATE_ITEM };
	}

	private static <B extends Block> B block(String path, B block) {
		return Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id(path)), block);
	}

	private static BlockItem item(String path, Block block) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), new BlockItem(block, new Item.Properties()));
	}
}
