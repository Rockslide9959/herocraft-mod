package com.projecthero.mod.coraltemple;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.coraltemple.block.CoralTempleBlocks;
import com.projecthero.mod.coraltemple.entity.CoralTempleEntityTypes;
import com.projecthero.mod.coraltemple.item.TideCharmItem;
import com.projecthero.mod.coraltemple.worldgen.CoralTempleWorldgen;
import com.projecthero.mod.loot.HeroRarity;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;

/**
 * v0.18.7: the <b>Coral Temple of the Tide</b> -- an underwater Tier 3 (Rare) dungeon in warm oceans: a stepped, coral-grown
 * temple (flooded, Tide Cultists and Coral Guardians, two Tide Wheels, a secret shrine), a tide chamber that floods and
 * drains on a cycle (spike coral, urchin traps), the Tide Priestess's dry sanctum (Tide Shrines that heal her) and the
 * sealed Tide Vault (Tier 3, opens when she dies; she drops the Tide Charm). In {@code #projecthero:underwater_dungeons}
 * (the better underwater vault loot) and {@code #projecthero:locator/tier3}. See {@code docs/CORAL_TEMPLE_REFERENCE.md}.
 *
 * <p>No static per-world state: the cycle lives in the Tide Engine's block entity, everything else in entities / blocks.
 */
public final class CoralTempleMod {
	/** The temple's sea-teal (guide headings, messages). */
	public static final int COLOUR = 0x2FD6C8;

	public static Item TIDE_CHARM;

	private CoralTempleMod() {
	}

	public static ResourceLocation id(String path) {
		return ProjectHeroMod.id(path);
	}

	public static void initialize() {
		CoralTempleBlocks.initialize();
		CoralTempleEntityTypes.initialize();
		CoralTempleWorldgen.initialize();
		TIDE_CHARM = Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, id("tide_charm")),
				new TideCharmItem(HeroRarity.props(HeroRarity.EPIC).stacksTo(1)));
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(TIDE_CHARM);
		output.accept(CoralTempleBlocks.TIDE_SHRINE_ITEM);
		output.accept(CoralTempleBlocks.SPIKE_CORAL_ITEM);
		output.accept(CoralTempleBlocks.URCHIN_TRAP_ITEM);
	}
}
