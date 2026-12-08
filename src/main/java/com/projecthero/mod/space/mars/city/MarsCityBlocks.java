package com.projecthero.mod.space.mars.city;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.village.SleepingMatBlock;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * v0.18.2: what the Martians build with, grow and eat. Textures, models, loot, tags and recipes come from
 * {@code scratchpad/v0182/mars_city_assets.js}. The glowing blocks shine at full brightness but cast little light, so a city can have
 * thousands of them.
 */
public final class MarsCityBlocks {
	public static Block ARES_BRICKS, ARES_BRICK_SLAB, ARES_BRICK_STAIRS, ARES_BRICK_WALL, ARES_PAVING, ARES_PAVING_SLAB, ARES_PAVING_STAIRS, ARES_PILLAR;
	public static Block ARES_GLYPHS, EMBER_WINDOW, MARTIAN_LANTERN, HEART_CRYSTAL;
	public static Block MURAL_CHAMPION, MURAL_BEAST, MURAL_CHAINS, ARES_CLOTH, ARES_BANNER;
	public static Block RED_SOIL, BLOODROOT, SCARLET_FERN, WAR_DRUM, MARTIAN_MAT;
	/** The sealed doors (no item, can't be broken). */
	public static Block MARTIAN_SEAL;
	public static Item BLOODROOT_ITEM, DUST_BREAD, FIRE_SKEWER, BLOODROOT_STEW;

	/** Every block with an item, in order (the Space tab). */
	public static final List<Block> ALL = new ArrayList<>();
	public static final List<Item> ITEMS = new ArrayList<>();

	private MarsCityBlocks() {
	}

	private static BlockBehaviour.Properties stone(MapColor c) {
		return BlockBehaviour.Properties.of().mapColor(c).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(2.0f, 8.0f)
				.sound(SoundType.DEEPSLATE_BRICKS);
	}

	private static BlockBehaviour.Properties glowing(MapColor c, int light, SoundType sound) {
		return BlockBehaviour.Properties.of().mapColor(c).strength(1.2f, 4.0f).sound(sound).lightLevel(s -> light).emissiveRendering((s, l, p) -> true);
	}

	public static void initialize() {
		BlockBehaviour.Properties dark = stone(MapColor.TERRACOTTA_RED), pave = stone(MapColor.TERRACOTTA_BROWN);
		ARES_BRICKS = add("ares_bricks", new Block(dark));
		ARES_BRICK_SLAB = add("ares_brick_slab", new SlabBlock(dark));
		ARES_BRICK_STAIRS = add("ares_brick_stairs", new StairBlock(ARES_BRICKS.defaultBlockState(), dark));
		ARES_BRICK_WALL = add("ares_brick_wall", new WallBlock(dark));
		ARES_PAVING = add("ares_paving", new Block(pave));
		ARES_PAVING_SLAB = add("ares_paving_slab", new SlabBlock(pave));
		ARES_PAVING_STAIRS = add("ares_paving_stairs", new StairBlock(ARES_PAVING.defaultBlockState(), pave));
		ARES_PILLAR = add("ares_pillar", new RotatedPillarBlock(dark));
		ARES_GLYPHS = add("ares_glyphs", new Block(glowing(MapColor.COLOR_ORANGE, 5, SoundType.DEEPSLATE_BRICKS)));
		EMBER_WINDOW = add("ember_window", new Block(glowing(MapColor.COLOR_YELLOW, 3, SoundType.GLASS)));
		MARTIAN_LANTERN = add("martian_lantern", new LanternBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).forceSolidOn().strength(1.5f)
				.sound(SoundType.LANTERN).lightLevel(s -> 15).noOcclusion().pushReaction(PushReaction.DESTROY)));
		HEART_CRYSTAL = add("heart_crystal", new Block(glowing(MapColor.FIRE, 15, SoundType.AMETHYST)));
		MURAL_CHAMPION = add("mural_champion", new Block(dark));
		MURAL_BEAST = add("mural_beast", new Block(dark));
		MURAL_CHAINS = add("mural_chains", new Block(dark));
		BlockBehaviour.Properties cloth = BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.6f).sound(SoundType.WOOL);
		ARES_CLOTH = add("ares_cloth", new Block(cloth));
		ARES_BANNER = add("ares_banner", new AresBannerBlock(cloth.noOcclusion().noCollission().pushReaction(PushReaction.DESTROY)));
		RED_SOIL = add("red_soil", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.CRIMSON_NYLIUM).strength(0.6f).sound(SoundType.GRAVEL)));
		BlockBehaviour.Properties plant = BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).noCollission().noOcclusion().instabreak()
				.sound(SoundType.CROP).pushReaction(PushReaction.DESTROY);
		BLOODROOT = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("bloodroot"), new BloodrootBlock(plant.randomTicks()));
		SCARLET_FERN = add("scarlet_fern", new ScarletFernBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).noCollission().noOcclusion()
				.instabreak().sound(SoundType.NETHER_SPROUTS).pushReaction(PushReaction.DESTROY)));
		WAR_DRUM = add("war_drum", new WarDrumBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(1.5f).sound(SoundType.WOOD)
				.noOcclusion()));
		MARTIAN_MAT = add("martian_mat", new SleepingMatBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).noOcclusion().strength(0.3f)
				.sound(SoundType.WOOL).pushReaction(PushReaction.DESTROY)));
		MARTIAN_SEAL = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("martian_seal"), new MartianSealBlock(BlockBehaviour.Properties.of()
				.mapColor(MapColor.COLOR_BLACK).noLootTable().strength(-1.0f, 3_600_000.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
				.lightLevel(s -> s.getValue(MartianSealBlock.OPEN) ? 0 : 4).pushReaction(PushReaction.BLOCK)));
		Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("martian_seal"), new BlockItem(MARTIAN_SEAL, new Item.Properties()));

		BLOODROOT_ITEM = item("bloodroot", new ItemNameBlockItem(BLOODROOT, new Item.Properties().food(new FoodProperties.Builder().nutrition(3)
				.saturationModifier(0.5f).build())));
		DUST_BREAD = item("dust_bread", new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(7).saturationModifier(0.7f).build())));
		FIRE_SKEWER = item("fire_skewer", new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(9).saturationModifier(0.9f)
				.effect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 900), 1f).build())));
		BLOODROOT_STEW = item("bloodroot_stew", new Item(new Item.Properties().stacksTo(16).food(new FoodProperties.Builder().nutrition(10)
				.saturationModifier(1.0f).usingConvertsTo(net.minecraft.world.item.Items.BOWL)
				.effect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 200), 1f).build())));
	}

	private static Item item(String id, Item i) {
		Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(id), i);
		ITEMS.add(i);
		return i;
	}

	private static Block add(String id, Block b) {
		Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id(id), b);
		Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(id), new BlockItem(b, new Item.Properties()));
		ALL.add(b);
		return b;
	}
}
