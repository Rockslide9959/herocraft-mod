package com.projecthero.mod.space.village;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceItems;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * v0.18.2 Moon villages: the Moonfolk's building blocks. Textures, models, loot and tags come from
 * {@code scratchpad/v0182/moon_village_assets.js}. Every block with an item is in {@link #ALL} (and the Space tab); the Air Veil,
 * the murals and the Hearth Crystal belong to the villages and have none.
 */
public final class MoonVillageBlocks {
	public static Block MOONWOOD_STEM, MOONWOOD_PLANKS, MOONWOOD_SLAB, MOONWOOD_STAIRS, MOONWOOD_FENCE;
	public static Block ROPE_RAIL, WOVEN_ROPE;
	public static Block CRYSTAL_LANTERN, EMBER_LANTERN, MOON_CRYSTAL, MOON_CRYSTAL_CLUSTER;
	/** The small pale motes of the air the village makes. */
	public static final net.minecraft.core.particles.DustParticleOptions MOTE = new net.minecraft.core.particles.DustParticleOptions(
			new org.joml.Vector3f(0.72f, 0.95f, 1f), 0.55f);
	public static Block MOONMOSS, MOONMOSS_STRANDS, MOONGLOW_CAP_BLOCK, MOONGLOW_MUSHROOM, AIR_BLOOM;
	public static Block MOON_PLASTER, WEAVE_INDIGO, WEAVE_OCHRE, WEAVE_ROSE, RUG_INDIGO, RUG_OCHRE, RUG_ROSE;
	public static Block SLEEPING_MAT, MOON_JAR, DRYING_MUSHROOMS;
	public static Block AIR_VEIL, VILLAGE_HEART, MURAL_MAW, MURAL_FOLK, MURAL_HORN;

	public static final List<Block> ALL = new ArrayList<>();
	public static BlockEntityType<VillageHeartBlockEntity> HEART_ENTITY;

	private MoonVillageBlocks() {
	}

	private static BlockBehaviour.Properties wood() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(1.8f, 3.0f).sound(SoundType.NETHER_WOOD);
	}

	private static BlockBehaviour.Properties deco(SoundType sound) {
		return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).noOcclusion().strength(0.3f).sound(sound).pushReaction(PushReaction.DESTROY);
	}

	private static BlockBehaviour.Properties plant(SoundType sound) {
		return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).noCollission().noOcclusion().instabreak().sound(sound).pushReaction(PushReaction.DESTROY);
	}

	private static BlockBehaviour.Properties cloth(MapColor c) {
		return BlockBehaviour.Properties.of().mapColor(c).strength(0.6f).sound(SoundType.WOOL);
	}

	private static BlockBehaviour.Properties village() {
		return BlockBehaviour.Properties.of().noOcclusion().noLootTable().strength(-1.0f, 3_600_000.0f).pushReaction(PushReaction.BLOCK)
				.isValidSpawn((s, l, p, e) -> false);
	}

	public static void initialize() {
		MOONWOOD_STEM = add("moonwood_stem", new RotatedPillarBlock(wood()));
		MOONWOOD_PLANKS = add("moonwood_planks", new Block(wood()));
		MOONWOOD_SLAB = add("moonwood_slab", new SlabBlock(wood()));
		MOONWOOD_STAIRS = add("moonwood_stairs", new StairBlock(MOONWOOD_PLANKS.defaultBlockState(), wood()));
		MOONWOOD_FENCE = add("moonwood_fence", new FenceBlock(wood()));
		ROPE_RAIL = add("rope_rail", new FenceBlock(wood().noOcclusion().sound(SoundType.WOOL).strength(0.8f)));
		WOVEN_ROPE = add("woven_rope", new ChainBlock(deco(SoundType.WOOL)));

		CRYSTAL_LANTERN = add("crystal_lantern", new LanternBlock(deco(SoundType.LANTERN).forceSolidOn().lightLevel(s -> 15)));
		EMBER_LANTERN = add("ember_lantern", new LanternBlock(deco(SoundType.LANTERN).forceSolidOn().lightLevel(s -> 14)));
		MOON_CRYSTAL = add("moon_crystal", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.5f)
				.sound(SoundType.AMETHYST).requiresCorrectToolForDrops().lightLevel(s -> 13)));
		MOON_CRYSTAL_CLUSTER = add("moon_crystal_cluster", new AmethystClusterBlock(7.0f, 3.0f, BlockBehaviour.Properties.of()
				.mapColor(MapColor.COLOR_LIGHT_BLUE).forceSolidOn().noOcclusion().strength(1.0f).sound(SoundType.AMETHYST_CLUSTER)
				.lightLevel(s -> 9).pushReaction(PushReaction.DESTROY)));

		MOONMOSS = add("moonmoss", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.WARPED_WART_BLOCK).strength(0.4f).sound(SoundType.MOSS).lightLevel(s -> 10)));
		MOONMOSS_STRANDS = add("moonmoss_strands", new HangingPlantBlock(plant(SoundType.HANGING_ROOTS).lightLevel(s -> 5)));
		MOONGLOW_CAP_BLOCK = add("moonglow_cap_block", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.WARPED_WART_BLOCK)
				.strength(0.4f).sound(SoundType.WART_BLOCK).lightLevel(s -> 14)));
		MOONGLOW_MUSHROOM = add("moonglow_mushroom", new MoonglowMushroomBlock(plant(SoundType.FUNGUS).randomTicks()
				.lightLevel(s -> 3 + 2 * s.getValue(MoonglowMushroomBlock.AGE))));
		AIR_BLOOM = add("air_bloom", new AirBloomBlock(plant(SoundType.SPORE_BLOSSOM).lightLevel(s -> 8)));

		MOON_PLASTER = add("moon_plaster", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(1.0f, 4.0f).sound(SoundType.CALCITE)));
		WEAVE_INDIGO = add("moonweave_indigo", new Block(cloth(MapColor.COLOR_BLUE)));
		WEAVE_OCHRE = add("moonweave_ochre", new Block(cloth(MapColor.COLOR_ORANGE)));
		WEAVE_ROSE = add("moonweave_rose", new Block(cloth(MapColor.COLOR_PINK)));
		RUG_INDIGO = add("moonweave_rug_indigo", new CarpetBlock(cloth(MapColor.COLOR_BLUE).strength(0.1f)));
		RUG_OCHRE = add("moonweave_rug_ochre", new CarpetBlock(cloth(MapColor.COLOR_ORANGE).strength(0.1f)));
		RUG_ROSE = add("moonweave_rug_rose", new CarpetBlock(cloth(MapColor.COLOR_PINK).strength(0.1f)));

		SLEEPING_MAT = add("sleeping_mat", new SleepingMatBlock(deco(SoundType.WOOL)));
		MOON_JAR = add("moon_jar", new MoonJarBlock(deco(SoundType.DECORATED_POT)));
		DRYING_MUSHROOMS = add("drying_mushrooms", new HangingPlantBlock(plant(SoundType.FUNGUS).lightLevel(s -> 4)));

		AIR_VEIL = block("air_veil", new AirVeilBlock(village().lightLevel(s -> 11).replaceable().sound(SoundType.AMETHYST)));
		VILLAGE_HEART = block("village_heart", new VillageHeartBlock(village().lightLevel(s -> 15).sound(SoundType.AMETHYST)));
		MURAL_MAW = block("mural_maw", new MoonMuralBlock(mural()));
		MURAL_FOLK = block("mural_folk", new MoonMuralBlock(mural()));
		MURAL_HORN = block("mural_horn", new MoonMuralBlock(mural()));

		for (Block b : ALL) {
			SpaceItems.ALL.add(Registry.register(BuiltInRegistries.ITEM, BuiltInRegistries.BLOCK.getKey(b), new BlockItem(b, new Item.Properties())));
		}
		HEART_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("village_heart"),
				BlockEntityType.Builder.of(VillageHeartBlockEntity::new, VILLAGE_HEART).build(null));
	}

	private static BlockBehaviour.Properties mural() {
		return BlockBehaviour.Properties.of().noCollission().noOcclusion().noLootTable().strength(1.5f).sound(SoundType.STONE).pushReaction(PushReaction.DESTROY);
	}

	private static Block add(String path, Block b) {
		ALL.add(block(path, b));
		return b;
	}

	private static Block block(String path, Block b) {
		return Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id(path)), b);
	}
}
