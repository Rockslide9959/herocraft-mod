package com.projecthero.mod.kree.block;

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
 * v0.18.7: the Kree Warship's blocks.
 * <ul>
 * <li>The ship: {@link #HULL} (outer plating and the solid frame between decks), {@link #PANEL} (inner bulkheads with a
 * glowing seam), {@link #DECK} (floor grating) -- all unbreakable -- and {@link #LOOSE_PANEL}, a bulkhead knocked loose in
 * the crash (breakable: the brig's secret).</li>
 * <li>The doors: {@link EnergyShieldBlock}, {@link ShieldGeneratorBlock}, {@link PowerConsoleBlock}.</li>
 * <li>The traps: {@link PlasmaTurretBlock}, {@link ReactorVentBlock}, {@link GravityEmitterBlock}.</li>
 * <li>The nose: {@link KreeVaultSealBlock}.</li>
 * </ul>
 */
public final class KreeBlocks {
	public static Block HULL;
	public static Block PANEL;
	public static Block DECK;
	public static Block LOOSE_PANEL;
	public static EnergyShieldBlock ENERGY_SHIELD;
	public static ShieldGeneratorBlock GENERATOR;
	public static PowerConsoleBlock CONSOLE;
	public static PlasmaTurretBlock TURRET;
	public static ReactorVentBlock VENT;
	public static GravityEmitterBlock GRAVITY;
	public static KreeVaultSealBlock VAULT_SEAL;

	public static BlockEntityType<PlasmaTurretBlockEntity> TURRET_BE;
	public static BlockEntityType<ReactorVentBlockEntity> VENT_BE;
	public static BlockEntityType<GravityEmitterBlockEntity> GRAVITY_BE;

	public static BlockItem HULL_ITEM;
	public static BlockItem PANEL_ITEM;
	public static BlockItem DECK_ITEM;
	public static BlockItem LOOSE_PANEL_ITEM;
	public static BlockItem ENERGY_SHIELD_ITEM;
	public static BlockItem GENERATOR_ITEM;
	public static BlockItem CONSOLE_ITEM;
	public static BlockItem TURRET_ITEM;
	public static BlockItem VENT_ITEM;
	public static BlockItem GRAVITY_ITEM;
	public static BlockItem VAULT_SEAL_ITEM;

	private KreeBlocks() {
	}

	private static BlockBehaviour.Properties metal(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).sound(SoundType.NETHERITE_BLOCK);
	}

	private static BlockBehaviour.Properties unbreakable(MapColor colour) {
		return metal(colour).strength(-1.0f, 3600000.0f).pushReaction(PushReaction.BLOCK).noLootTable();
	}

	public static void initialize() {
		HULL = block("kree_hull", new Block(unbreakable(MapColor.COLOR_GRAY)));
		PANEL = block("kree_panel", new Block(unbreakable(MapColor.COLOR_CYAN).lightLevel(s -> 4)));
		DECK = block("kree_deck", new Block(unbreakable(MapColor.COLOR_BLACK)));
		LOOSE_PANEL = block("kree_loose_panel", new Block(metal(MapColor.COLOR_CYAN).strength(2.0f, 6.0f).noLootTable().lightLevel(s -> 4)));
		ENERGY_SHIELD = block("kree_energy_shield", new EnergyShieldBlock(unbreakable(MapColor.COLOR_LIGHT_GREEN).sound(SoundType.AMETHYST)
				.noOcclusion().lightLevel(s -> 10).isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> false)
				.isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)));
		GENERATOR = block("kree_shield_generator", new ShieldGeneratorBlock(metal(MapColor.COLOR_LIGHT_GREEN).strength(4.0f, 6.0f).noLootTable()
				.lightLevel(s -> 12)));
		CONSOLE = block("kree_power_console", new PowerConsoleBlock(unbreakable(MapColor.COLOR_CYAN)
				.lightLevel(s -> s.getValue(PowerConsoleBlock.POWERED) ? 12 : 3)));
		TURRET = block("kree_plasma_turret", new PlasmaTurretBlock(metal(MapColor.COLOR_GRAY).strength(5.0f, 8.0f).noLootTable().lightLevel(s -> 6)));
		VENT = block("kree_reactor_vent", new ReactorVentBlock(unbreakable(MapColor.COLOR_ORANGE)
				.lightLevel(s -> s.getValue(ReactorVentBlock.STAGE) == ReactorVentBlock.Stage.VENT ? 13 : s.getValue(ReactorVentBlock.STAGE) == ReactorVentBlock.Stage.WARN ? 7 : 2)));
		GRAVITY = block("kree_gravity_emitter", new GravityEmitterBlock(unbreakable(MapColor.COLOR_PURPLE).lightLevel(s -> 9)));
		VAULT_SEAL = block("kree_vault_seal", new KreeVaultSealBlock(unbreakable(MapColor.COLOR_LIGHT_GREEN).sound(SoundType.VAULT).lightLevel(s -> 6)));

		TURRET_BE = be("kree_plasma_turret", BlockEntityType.Builder.of(PlasmaTurretBlockEntity::new, TURRET).build(null));
		VENT_BE = be("kree_reactor_vent", BlockEntityType.Builder.of(ReactorVentBlockEntity::new, VENT).build(null));
		GRAVITY_BE = be("kree_gravity_emitter", BlockEntityType.Builder.of(GravityEmitterBlockEntity::new, GRAVITY).build(null));

		HULL_ITEM = item("kree_hull", HULL);
		PANEL_ITEM = item("kree_panel", PANEL);
		DECK_ITEM = item("kree_deck", DECK);
		LOOSE_PANEL_ITEM = item("kree_loose_panel", LOOSE_PANEL);
		ENERGY_SHIELD_ITEM = item("kree_energy_shield", ENERGY_SHIELD);
		GENERATOR_ITEM = item("kree_shield_generator", GENERATOR);
		CONSOLE_ITEM = item("kree_power_console", CONSOLE);
		TURRET_ITEM = item("kree_plasma_turret", TURRET);
		VENT_ITEM = item("kree_reactor_vent", VENT);
		GRAVITY_ITEM = item("kree_gravity_emitter", GRAVITY);
		VAULT_SEAL_ITEM = item("kree_vault_seal", VAULT_SEAL);
	}

	/** The blocks with a JEI info page (the ones a player meets and has to understand). */
	public static Item[] infoItems() {
		return new Item[] { ENERGY_SHIELD_ITEM, GENERATOR_ITEM, CONSOLE_ITEM, TURRET_ITEM, VENT_ITEM, GRAVITY_ITEM, LOOSE_PANEL_ITEM, VAULT_SEAL_ITEM };
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		for (Item i : new Item[] { HULL_ITEM, PANEL_ITEM, DECK_ITEM, GENERATOR_ITEM, TURRET_ITEM, GRAVITY_ITEM }) {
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
