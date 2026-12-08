package com.projecthero.mod.space;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ColorRGBA;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;

/**
 * v0.17.7 space travel: <b>SPACE_BLOCKS</b>, every new block of the Moon, Mars, the icy moon and the asteroid belt (SPACE_DESIGN
 * section 5). The phase 2 (terrain / structures) and phase 3 (mobs / boss) builds read these fields; the ids are listed in
 * docs/SPACE_REFERENCE.md. Registered in {@link #initialize} (block items in {@link SpaceItems}).
 *
 * <pre>
 *   Moon     regolith, moon_rock, polished_moon_rock, moon_rock_bricks (+ slabs, stairs), helium3_ore
 *   Mars     martian_sand (falls), martian_rock, polished_martian_rock, martian_rock_bricks (+ slabs, stairs),
 *            martian_iron_ore, ares_crystal_ore
 *   Icy moon cryo_ice, frozen_methane (slippery; they are also the coolant items)
 *   Belt     asteroid_rock, meteoric_iron_ore, stardust_ore
 * </pre>
 * Tool tiers: stone pickaxe for the rocks, regolith / sand by shovel, iron for Helium-3 and Martian Iron, diamond for Ares
 * Crystal, Meteoric Iron and Stardust (tags under data/projecthero/tags/block/space_*).
 */
public final class SpaceBlocks {
	public static Block REGOLITH, MOON_ROCK, POLISHED_MOON_ROCK, MOON_ROCK_BRICKS;
	public static Block MOON_ROCK_SLAB, MOON_ROCK_STAIRS, POLISHED_MOON_ROCK_SLAB, POLISHED_MOON_ROCK_STAIRS, MOON_ROCK_BRICK_SLAB,
			MOON_ROCK_BRICK_STAIRS;
	public static Block HELIUM3_ORE;

	public static Block MARTIAN_SAND, MARTIAN_ROCK, POLISHED_MARTIAN_ROCK, MARTIAN_ROCK_BRICKS;
	public static Block MARTIAN_ROCK_SLAB, MARTIAN_ROCK_STAIRS, POLISHED_MARTIAN_ROCK_SLAB, POLISHED_MARTIAN_ROCK_STAIRS,
			MARTIAN_ROCK_BRICK_SLAB, MARTIAN_ROCK_BRICK_STAIRS;
	public static Block MARTIAN_IRON_ORE, ARES_CRYSTAL_ORE;

	public static Block CRYO_ICE, FROZEN_METHANE;

	public static Block ASTEROID_ROCK, METEORIC_IRON_ORE, STARDUST_ORE;

	/**
	 * Phase 2 (terrain / structures): the glowing Ares Crystal cluster of the Mars caves, the icy moon's Cryo Geyser vent, and
	 * the two invisible structure markers (no items, not in {@link #ALL}; see {@link com.projecthero.mod.space.block.SpaceMarkerBlock}).
	 */
	public static Block ARES_CRYSTAL_CLUSTER, CRYO_GEYSER;
	public static Block ARES_COLOSSUS_MARKER, PIRATE_SPAWNER_MARKER;

	/**
	 * v0.18.2 Moon update. Silver Dunes: moon powder (a Dust Lurker can drag you into it), moon glass and its shards. Shadow Craters:
	 * shadow rock (+ polished, bricks), lunar frost, blue moon crystal and its clusters. The shadow veil is the invisible layer that
	 * keeps the sun off the Shadow Craters, and the marker stands in the Maw (both without items, not in {@link #ALL}).
	 */
	public static Block MOON_POWDER, MOON_GLASS, MOON_GLASS_SHARDS;
	public static Block SHADOW_ROCK, POLISHED_SHADOW_ROCK, SHADOW_ROCK_BRICKS, SHADOW_ROCK_BRICK_SLAB, SHADOW_ROCK_BRICK_STAIRS, LUNAR_FROST,
			BLUE_MOON_CRYSTAL, BLUE_MOON_CRYSTAL_CLUSTER;
	public static Block SHADOW_VEIL, MOON_MAW_MARKER;

	/**
	 * v0.18.2 Mars update. Crimson Dunes: crimson sand (falls). Olympus: scorched rock. Crystal Canyons: canyon crystal (two strengths of
	 * glow) and its clusters. Crimsonite: ore and block. Clawed rock is a clue to what lives below.
	 */
	public static Block CRIMSON_SAND, SCORCHED_ROCK, CANYON_CRYSTAL, BRIGHT_CANYON_CRYSTAL, CANYON_CRYSTAL_CLUSTER, CRIMSONITE_ORE, CRIMSONITE_BLOCK,
			CLAWED_MARTIAN_ROCK;

	/** Every block above in registration order (the creative tab, the gametests). */
	public static final List<Block> ALL = new ArrayList<>();

	private SpaceBlocks() {
	}

	public static void initialize() {
		BlockBehaviour.Properties rock = BlockBehaviour.Properties.of().mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM)
				.requiresCorrectToolForDrops().strength(1.5f, 6.0f).sound(SoundType.STONE);
		BlockBehaviour.Properties marsRock = BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE)
				.instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(1.5f, 6.0f).sound(SoundType.STONE);

		REGOLITH = register("regolith", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.6f)
				.sound(SoundType.SAND)));
		MOON_ROCK = register("moon_rock", new Block(rock));
		POLISHED_MOON_ROCK = register("polished_moon_rock", new Block(rock));
		MOON_ROCK_BRICKS = register("moon_rock_bricks", new Block(rock));
		MOON_ROCK_SLAB = register("moon_rock_slab", new SlabBlock(rock));
		MOON_ROCK_STAIRS = register("moon_rock_stairs", new StairBlock(MOON_ROCK.defaultBlockState(), rock));
		POLISHED_MOON_ROCK_SLAB = register("polished_moon_rock_slab", new SlabBlock(rock));
		POLISHED_MOON_ROCK_STAIRS = register("polished_moon_rock_stairs", new StairBlock(POLISHED_MOON_ROCK.defaultBlockState(), rock));
		MOON_ROCK_BRICK_SLAB = register("moon_rock_brick_slab", new SlabBlock(rock));
		MOON_ROCK_BRICK_STAIRS = register("moon_rock_brick_stairs", new StairBlock(MOON_ROCK_BRICKS.defaultBlockState(), rock));
		HELIUM3_ORE = register("helium3_ore", new DropExperienceBlock(UniformInt.of(1, 4), BlockBehaviour.Properties.of()
				.mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(3.0f, 3.0f).sound(SoundType.STONE)
				.lightLevel(s -> 4)));

		MARTIAN_SAND = register("martian_sand", new ColoredFallingBlock(new ColorRGBA(0xB5532C), BlockBehaviour.Properties.of()
				.mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.5f).sound(SoundType.SAND)));
		MARTIAN_ROCK = register("martian_rock", new Block(marsRock));
		POLISHED_MARTIAN_ROCK = register("polished_martian_rock", new Block(marsRock));
		MARTIAN_ROCK_BRICKS = register("martian_rock_bricks", new Block(marsRock));
		MARTIAN_ROCK_SLAB = register("martian_rock_slab", new SlabBlock(marsRock));
		MARTIAN_ROCK_STAIRS = register("martian_rock_stairs", new StairBlock(MARTIAN_ROCK.defaultBlockState(), marsRock));
		POLISHED_MARTIAN_ROCK_SLAB = register("polished_martian_rock_slab", new SlabBlock(marsRock));
		POLISHED_MARTIAN_ROCK_STAIRS = register("polished_martian_rock_stairs",
				new StairBlock(POLISHED_MARTIAN_ROCK.defaultBlockState(), marsRock));
		MARTIAN_ROCK_BRICK_SLAB = register("martian_rock_brick_slab", new SlabBlock(marsRock));
		MARTIAN_ROCK_BRICK_STAIRS = register("martian_rock_brick_stairs", new StairBlock(MARTIAN_ROCK_BRICKS.defaultBlockState(), marsRock));
		MARTIAN_IRON_ORE = register("martian_iron_ore", new DropExperienceBlock(UniformInt.of(0, 2), BlockBehaviour.Properties.of()
				.mapColor(MapColor.TERRACOTTA_ORANGE).requiresCorrectToolForDrops().strength(3.0f, 3.0f).sound(SoundType.STONE)));
		ARES_CRYSTAL_ORE = register("ares_crystal_ore", new DropExperienceBlock(UniformInt.of(3, 7), BlockBehaviour.Properties.of()
				.mapColor(MapColor.TERRACOTTA_ORANGE).requiresCorrectToolForDrops().strength(4.0f, 4.0f).sound(SoundType.AMETHYST)
				.lightLevel(s -> 7)));

		CRYO_ICE = register("cryo_ice", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.ICE).strength(1.2f)
				.friction(0.98f).sound(SoundType.GLASS).requiresCorrectToolForDrops()));
		FROZEN_METHANE = register("frozen_methane", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE)
				.strength(1.0f).friction(0.98f).sound(SoundType.GLASS).requiresCorrectToolForDrops().lightLevel(s -> 2)));

		ASTEROID_ROCK = register("asteroid_rock", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE)
				.instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(2.0f, 6.0f).sound(SoundType.TUFF)));
		METEORIC_IRON_ORE = register("meteoric_iron_ore", new DropExperienceBlock(UniformInt.of(1, 3), BlockBehaviour.Properties.of()
				.mapColor(MapColor.DEEPSLATE).requiresCorrectToolForDrops().strength(4.5f, 6.0f).sound(SoundType.TUFF)));
		STARDUST_ORE = register("stardust_ore", new DropExperienceBlock(UniformInt.of(3, 6), BlockBehaviour.Properties.of()
				.mapColor(MapColor.DEEPSLATE).requiresCorrectToolForDrops().strength(4.5f, 6.0f).sound(SoundType.TUFF)
				.lightLevel(s -> 9)));

		ARES_CRYSTAL_CLUSTER = register("ares_crystal_cluster", new net.minecraft.world.level.block.AmethystClusterBlock(7.0f, 3.0f,
				BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).forceSolidOn().noOcclusion().strength(1.5f)
						.sound(SoundType.AMETHYST_CLUSTER).lightLevel(s -> 10).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
		CRYO_GEYSER = register("cryo_geyser", new com.projecthero.mod.space.block.CryoGeyserBlock(BlockBehaviour.Properties.of()
				.mapColor(MapColor.ICE).strength(2.0f, 6.0f).sound(SoundType.GLASS).requiresCorrectToolForDrops().lightLevel(s -> 3)));
		BlockBehaviour.Properties marker = BlockBehaviour.Properties.of().noCollission().noOcclusion().noLootTable().strength(-1.0f, 3_600_000.0f)
				.isValidSpawn((s, l, p, e) -> false).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK);
		ARES_COLOSSUS_MARKER = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("ares_colossus_marker"),
				new com.projecthero.mod.space.block.SpaceMarkerBlock(com.projecthero.mod.space.block.SpaceMarkerBlock.Kind.ARES_COLOSSUS, marker));
		PIRATE_SPAWNER_MARKER = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("pirate_spawner_marker"),
				new com.projecthero.mod.space.block.SpaceMarkerBlock(com.projecthero.mod.space.block.SpaceMarkerBlock.Kind.PIRATE_SPAWNER, marker));
		moon(marker);
		mars(marsRock);
	}

	/** v0.18.2 Mars update (called at the end of {@link #initialize}). */
	private static void mars(BlockBehaviour.Properties marsRock) {
		CRIMSON_SAND = register("crimson_sand", new ColoredFallingBlock(new ColorRGBA(0xA63A24), BlockBehaviour.Properties.of()
				.mapColor(MapColor.COLOR_RED).strength(0.5f).sound(SoundType.SAND)));
		SCORCHED_ROCK = register("scorched_rock", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BLACK)
				.instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(1.8f, 6.0f).sound(SoundType.BASALT)));
		CANYON_CRYSTAL = register("canyon_crystal", new net.minecraft.world.level.block.AmethystBlock(BlockBehaviour.Properties.of()
				.mapColor(MapColor.COLOR_RED).strength(1.5f).sound(SoundType.AMETHYST).requiresCorrectToolForDrops().lightLevel(s -> 9)));
		BRIGHT_CANYON_CRYSTAL = register("bright_canyon_crystal", new net.minecraft.world.level.block.AmethystBlock(BlockBehaviour.Properties.of()
				.mapColor(MapColor.COLOR_PINK).strength(1.5f).sound(SoundType.AMETHYST).requiresCorrectToolForDrops().lightLevel(s -> 15)));
		CANYON_CRYSTAL_CLUSTER = register("canyon_crystal_cluster", new net.minecraft.world.level.block.AmethystClusterBlock(7.0f, 3.0f,
				BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).forceSolidOn().noOcclusion().strength(1.0f).sound(SoundType.AMETHYST_CLUSTER)
						.lightLevel(s -> 8).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
		CRIMSONITE_ORE = register("crimsonite_ore", new DropExperienceBlock(UniformInt.of(4, 8), BlockBehaviour.Properties.of()
				.mapColor(MapColor.TERRACOTTA_BLACK).requiresCorrectToolForDrops().strength(5.0f, 6.0f).sound(SoundType.BASALT).lightLevel(s -> 3)));
		CRIMSONITE_BLOCK = register("crimsonite_block", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED)
				.requiresCorrectToolForDrops().strength(6.0f, 9.0f).sound(SoundType.NETHERITE_BLOCK)));
		CLAWED_MARTIAN_ROCK = register("clawed_martian_rock", new Block(marsRock));
	}

	/** v0.18.2 Moon update (called at the end of {@link #initialize}). */
	private static void moon(BlockBehaviour.Properties marker) {
		MOON_POWDER = register("moon_powder", new com.projecthero.mod.space.block.MoonPowderBlock(BlockBehaviour.Properties.of()
				.mapColor(MapColor.SNOW).forceSolidOn().strength(0.4f).sound(SoundType.POWDER_SNOW).speedFactor(0.92f).dynamicShape()
				.isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)));
		MOON_GLASS = register("moon_glass", new net.minecraft.world.level.block.TransparentBlock(BlockBehaviour.Properties.of()
				.mapColor(MapColor.TERRACOTTA_LIGHT_GREEN).instrument(NoteBlockInstrument.HAT).strength(0.5f).sound(SoundType.GLASS).noOcclusion()
				.isValidSpawn((s, l, p, e) -> false).isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false)
				.isViewBlocking((s, l, p) -> false)));
		BlockBehaviour.Properties growth = BlockBehaviour.Properties.of().forceSolidOn().noOcclusion()
				.pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY);
		MOON_GLASS_SHARDS = register("moon_glass_shards", new net.minecraft.world.level.block.AmethystClusterBlock(6.0f, 3.0f,
				growth.mapColor(MapColor.TERRACOTTA_LIGHT_GREEN).strength(0.3f).sound(SoundType.GLASS).noCollission()));
		BlockBehaviour.Properties shadow = BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)
				.requiresCorrectToolForDrops().strength(2.0f, 6.0f).sound(SoundType.DEEPSLATE);
		SHADOW_ROCK = register("shadow_rock", new Block(shadow));
		POLISHED_SHADOW_ROCK = register("polished_shadow_rock", new Block(shadow));
		SHADOW_ROCK_BRICKS = register("shadow_rock_bricks", new Block(shadow));
		SHADOW_ROCK_BRICK_SLAB = register("shadow_rock_brick_slab", new SlabBlock(shadow));
		SHADOW_ROCK_BRICK_STAIRS = register("shadow_rock_brick_stairs", new StairBlock(SHADOW_ROCK_BRICKS.defaultBlockState(), shadow));
		LUNAR_FROST = register("lunar_frost", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.ICE).strength(0.6f).sound(SoundType.SNOW)));
		BLUE_MOON_CRYSTAL = register("blue_moon_crystal", new net.minecraft.world.level.block.AmethystBlock(BlockBehaviour.Properties.of()
				.mapColor(MapColor.COLOR_BLUE).strength(1.5f).sound(SoundType.AMETHYST).requiresCorrectToolForDrops().lightLevel(s -> 12)));
		BLUE_MOON_CRYSTAL_CLUSTER = register("blue_moon_crystal_cluster", new net.minecraft.world.level.block.AmethystClusterBlock(7.0f, 3.0f,
				BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).forceSolidOn().noOcclusion().strength(1.0f).sound(SoundType.AMETHYST_CLUSTER)
						.lightLevel(s -> 7).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
		SHADOW_VEIL = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("shadow_veil"), new com.projecthero.mod.space.block.ShadowVeilBlock(
				BlockBehaviour.Properties.of().noCollission().noOcclusion().noLootTable().replaceable().strength(-1.0f, 3_600_000.0f)
						.isValidSpawn((s, l, p, e) -> false).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
		MOON_MAW_MARKER = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("moon_maw_marker"),
				new com.projecthero.mod.space.block.SpaceMarkerBlock(com.projecthero.mod.space.block.SpaceMarkerBlock.Kind.MOON_MAW, marker));
	}

	private static <T extends Block> T register(String path, T block) {
		T b = Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id(path)), block);
		ALL.add(b);
		return b;
	}

	/** The registry path of a space block (for data and docs). */
	public static String id(Block b) {
		return BuiltInRegistries.BLOCK.getKey(b).getPath();
	}
}
