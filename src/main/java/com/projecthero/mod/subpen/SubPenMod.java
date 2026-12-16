package com.projecthero.mod.subpen;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.loot.HeroRarity;
import com.projecthero.mod.subpen.block.SubPenBlocks;
import com.projecthero.mod.subpen.item.SonarCompassItem;
import com.projecthero.mod.subpen.worldgen.SubPenWorldgen;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;

/**
 * v0.18.7: the <b>Sunken Submarine Pen</b>, an underwater Tier 3 (Rare) dungeon -- an abandoned naval sub base cut into
 * a seabed ridge near the coast. Moon-pool airlock, torpedo bay (live torpedo tubes), flooded barracks, depth-charge
 * passage, control room, a flooded pen with a wrecked submarine you can swim through, a secret armoury, and the
 * air-filled command bunker of <b>Commander Varga</b>. Puzzle: open the valves and run the pumps to drain the barracks
 * and the pen; draining the pen opens the bunker. Varga dead = cleared for good ({@link SubPenState}) and his strongbox
 * opens into a Tier 3 Hero Vault. See {@code docs/SUB_PEN_REFERENCE.md}.
 *
 * <p>No static per-world state: cleared pens live in {@link SubPenState} (world storage); pumps are block states with
 * scheduled ticks; traps and the boss keep their transient state on their block entities / the entity.
 */
public final class SubPenMod {
	public static Item SONAR_COMPASS;

	private SubPenMod() {
	}

	public static void initialize() {
		SubPenBlocks.initialize();
		SONAR_COMPASS = Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id("sonar_compass")),
				new SonarCompassItem(HeroRarity.props(HeroRarity.RARE).stacksTo(1)));
		SubPenEntityTypes.initialize();
		SubPenWorldgen.initialize();
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(SONAR_COMPASS);
		output.accept(SubPenBlocks.TUBE_ITEM);
		output.accept(SubPenBlocks.CHARGE_ITEM);
		output.accept(SubPenBlocks.PUMP_ITEM);
		output.accept(SubPenBlocks.VALVE_ITEM);
		output.accept(SubPenBlocks.INTAKE_ITEM);
		output.accept(SubPenBlocks.BULKHEAD_ITEM);
		output.accept(SubPenBlocks.SEAL_ITEM);
	}
}
