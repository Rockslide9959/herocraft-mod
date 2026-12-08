package com.projecthero.mod.rogue;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.armor.ArmorVisualDefinition;
import com.projecthero.mod.armor.SuperheroArmorItem;
import com.projecthero.mod.armor.SuperheroArmorVisuals;
import com.projecthero.mod.item.ModArmorMaterials;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** v0.18.2 Rogue's craftable suit: green and yellow, a brown jacket, the white streak. A costume like Wolverine's: anyone can wear it. */
public final class RogueItems {
	/** Hair, jacket, leggings, boots. */
	public static List<SuperheroArmorItem> SUIT = List.of();

	private RogueItems() {
	}

	static void initialize() {
		SUIT = List.of(piece("rogue_suit_helmet", ArmorItem.Type.HELMET), piece("rogue_suit_chestplate", ArmorItem.Type.CHESTPLATE),
				piece("rogue_suit_leggings", ArmorItem.Type.LEGGINGS), piece("rogue_suit_boots", ArmorItem.Type.BOOTS));
		SuperheroArmorVisuals.register("rogue", new ArmorVisualDefinition(ProjectHeroMod.id("geo/rogue.geo.json"),
				ProjectHeroMod.id("textures/armor/rogue.png"), SuperheroArmorVisuals.SHARED_ANIMATION));
	}

	private static SuperheroArmorItem piece(String id, ArmorItem.Type type) {
		return Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(id),
				new Piece(type, new Item.Properties().rarity(Rarity.RARE).durability(type.getDurability(33))));
	}

	private static final class Piece extends SuperheroArmorItem {
		Piece(ArmorItem.Type type, Properties properties) {
			super(ModArmorMaterials.WOLVERINE, type, properties);
		}

		@Override
		public String armorSetId() {
			return "rogue";
		}
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		SUIT.forEach(output::accept);
	}
}
