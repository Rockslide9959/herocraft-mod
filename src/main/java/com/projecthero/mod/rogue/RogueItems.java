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

/**
 * v0.18.2 Rogue's craftable suit: green and yellow, a brown jacket. A costume like Wolverine's: anyone can wear it.
 *
 * <p>v0.18.7 (user: "use this rogue skin for the rogue suit model: https://www.planetminecraft.com/skin/anna-marie-rogue/ remove the normal
 * skin from the skin and the hair so the player can see their skin with the suit"): the suit is that borrowed PlanetMinecraft skin
 * ("Anna Marie - Rogue", download/file/12680623, slim arms; ships publicly), drawn over the wearer's own skin as a costume layer
 * ({@code client.quirk.QuirkCostume}, slim or wide arms by the wearer's model), never by the GeckoLib armour layer. Her face and hair are
 * gone, so the wearer's own head, face and hair show; the head piece draws nothing. With her gloves off (V) the {@code _bare} textures
 * leave the forearms and hands bare. Textures: {@code scratchpad/rogue/make_rogue_suit_v2.js}. Stats unchanged.
 */
public final class RogueItems {
	/** Head piece, jacket, leggings, boots. */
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

		/** v0.18.7: no GeckoLib model -- the suit is a costume skin ({@code QuirkCostume}); the painted v0.18.2 geo with her hair no longer draws. */
		@Override
		public void createGeoRenderer(java.util.function.Consumer<software.bernie.geckolib.animatable.client.GeoRenderProvider> consumer) {
		}
	}

	/** v0.18.7: the costume skin for a wide or slim wearer, gloves on or off. */
	public static net.minecraft.resources.ResourceLocation texture(boolean slim, boolean bare) {
		return ProjectHeroMod.id("textures/entity/rogue/suit_" + (slim ? "slim" : "wide") + (bare ? "_bare" : "") + ".png");
	}

	public static boolean wornIn(net.minecraft.world.entity.LivingEntity e, net.minecraft.world.entity.EquipmentSlot slot) {
		return e.getItemBySlot(slot).getItem() instanceof Piece;
	}

	public static boolean anyWorn(net.minecraft.world.entity.LivingEntity e) {
		for (net.minecraft.world.entity.EquipmentSlot s : new net.minecraft.world.entity.EquipmentSlot[] { net.minecraft.world.entity.EquipmentSlot.HEAD,
				net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET }) {
			if (wornIn(e, s)) {
				return true;
			}
		}
		return false;
	}

	/** All four pieces on. Client-safe. */
	public static boolean fullSet(net.minecraft.world.entity.LivingEntity e) {
		return wornIn(e, net.minecraft.world.entity.EquipmentSlot.HEAD) && wornIn(e, net.minecraft.world.entity.EquipmentSlot.CHEST)
				&& wornIn(e, net.minecraft.world.entity.EquipmentSlot.LEGS) && wornIn(e, net.minecraft.world.entity.EquipmentSlot.FEET);
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		SUIT.forEach(output::accept);
	}
}
