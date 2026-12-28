package com.projecthero.mod.ironman.item;

import java.util.List;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.suit.SuitDefence;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * One {@link ArmorMaterial} per Iron Man mark, with the protection {@link SuitDefence} says; these are the "physical protection the armor still provides even at zero suit
 * energy" (spec section 28). Repulsors, flight, Unibeam, HUD etc. are all gated separately behind the
 * Tony Stark power + suit energy and are NOT part of the material.
 *
 * <p>Each material references an armor-layer texture at
 * {@code assets/projecthero/textures/models/armor/<name>_layer_1.png} (+ {@code _layer_2} for leggings).
 * Placeholder textures ship now; drop real ones in at those paths with no code change.
 */
public final class IronManArmorMaterials {
	// v0.18.11 (user): armour, toughness and knockback of every suit come from SuitDefence, the one table
	public static final Holder<ArmorMaterial> MARK_1 = register("mark_1", 8, SoundEvents.ARMOR_EQUIP_IRON, Items.IRON_INGOT);
	public static final Holder<ArmorMaterial> MARK_1_V2 = register("mark_1_v2", 10, SoundEvents.ARMOR_EQUIP_GOLD, Items.GOLD_INGOT);
	public static final Holder<ArmorMaterial> MARK_2 = register("mark_2", 10, SoundEvents.ARMOR_EQUIP_IRON, Items.IRON_INGOT);
	public static final Holder<ArmorMaterial> MARK_III = register("mark_iii", 12, SoundEvents.ARMOR_EQUIP_IRON, Items.NETHERITE_INGOT);
	public static final Holder<ArmorMaterial> MARK_4 = register("mark_4", 14, SoundEvents.ARMOR_EQUIP_IRON, Items.IRON_INGOT);
	public static final Holder<ArmorMaterial> MARK_V = register("mark_v", 12, SoundEvents.ARMOR_EQUIP_LEATHER, Items.NETHERITE_INGOT);
	public static final Holder<ArmorMaterial> MARK_6 = register("mark_6", 15, SoundEvents.ARMOR_EQUIP_IRON, Items.IRON_INGOT);
	public static final Holder<ArmorMaterial> MARK_VII = register("mark_vii", 15, SoundEvents.ARMOR_EQUIP_NETHERITE, Items.NETHERITE_INGOT);
	// v0.16.7 (user) Era II stage 1: the Mk IX Inferno (the Nether suit) -- between the Mk VIII Space and the Hulkbuster
	public static final Holder<ArmorMaterial> MARK_9 = register("mark_9", 15, SoundEvents.ARMOR_EQUIP_NETHERITE, Items.NETHERITE_INGOT);
	public static final Holder<ArmorMaterial> MARK_8 = register("mark_8", 15, SoundEvents.ARMOR_EQUIP_NETHERITE, Items.NETHERITE_INGOT);

	/** v0.18.11 Era III: one material per suit, the vanilla layer is the look's. */
	private static final Map<String, Holder<ArmorMaterial>> ERA_THREE = new java.util.LinkedHashMap<>();
	static {
		for (String id : com.projecthero.mod.ironman.suit.EraThree.SUITS) {
			var d = com.projecthero.mod.ironman.suit.EraThree.def(id);
			ERA_THREE.put(id, register(id, 15, SoundEvents.ARMOR_EQUIP_NETHERITE, Items.NETHERITE_INGOT,
					List.of(new ArmorMaterial.Layer(ProjectHeroMod.id(d.look())))));
		}
	}

	public static Holder<ArmorMaterial> eraThree(String suitId) {
		return ERA_THREE.get(suitId);
	}

	/** v0.18.11 Era IV: the nanotech suits. */
	private static final Map<String, Holder<ArmorMaterial>> ERA_FOUR = new java.util.LinkedHashMap<>();
	static {
		for (String id : com.projecthero.mod.ironman.suit.EraFour.SUITS) {
			ERA_FOUR.put(id, register(id, 15, SoundEvents.ARMOR_EQUIP_NETHERITE, Items.NETHERITE_INGOT,
					List.of(new ArmorMaterial.Layer(ProjectHeroMod.id(com.projecthero.mod.ironman.suit.EraFour.look(id))))));
		}
	}

	public static Holder<ArmorMaterial> eraFour(String suitId) {
		return ERA_FOUR.get(suitId);
	}

	/** v0.16.1: defence per piece in the order the user writes it -- helmet / chestplate / leggings / boots. */
	private static Map<ArmorItem.Type, Integer> hclb(int helmet, int chest, int legs, int boots) {
		return Map.of(ArmorItem.Type.HELMET, helmet, ArmorItem.Type.CHESTPLATE, chest, ArmorItem.Type.LEGGINGS, legs,
				ArmorItem.Type.BOOTS, boots);
	}
	// "changes 17": Mark XLII / Mark L materials removed with those suits.

	/**
	 * "changes 22": the bare {@link RepulsorItem} worn in the boots slot. It is a pair of thruster
	 * discs strapped to your feet, not armour -- 1 point of protection and nothing else -- and it
	 * registers with an <b>empty layer list</b>, so no armour texture is drawn over the player. Its
	 * whole value is the flight and the hand blast, both of which live in the item / its flight
	 * handler rather than in this material.
	 */
	public static final Holder<ArmorMaterial> REPULSOR_BOOTS = registerNoLayers("repulsor_boots",
			Map.of(ArmorItem.Type.BOOTS, 1), 8, SoundEvents.ARMOR_EQUIP_IRON, 0.0f, 0.0f, Items.IRON_INGOT);

	private IronManArmorMaterials() {
	}

	public static void initialize() {
	}

	/** A suit: its protection is {@link SuitDefence}'s. */
	private static Holder<ArmorMaterial> register(String suit, int enchantmentValue, Holder<SoundEvent> equipSound, net.minecraft.world.item.Item repairItem) {
		return register(suit, enchantmentValue, equipSound, repairItem, List.of(new ArmorMaterial.Layer(ProjectHeroMod.id(suit))));
	}

	private static Holder<ArmorMaterial> register(String suit, int enchantmentValue, Holder<SoundEvent> equipSound, net.minecraft.world.item.Item repairItem,
			List<ArmorMaterial.Layer> layers) {
		SuitDefence.Row row = SuitDefence.of(suit);
		int[] a = row.armour();
		return register(suit, hclb(a[0], a[1], a[2], a[3]), enchantmentValue, equipSound, row.toughness(), row.knockback(), repairItem, layers);
	}

	/** A material that draws no armour layer on the player at all (see {@link #REPULSOR_BOOTS}). */
	private static Holder<ArmorMaterial> registerNoLayers(String name, Map<ArmorItem.Type, Integer> defense,
			int enchantmentValue, Holder<SoundEvent> equipSound, float toughness, float knockbackResistance,
			net.minecraft.world.item.Item repairItem) {
		return register(name, defense, enchantmentValue, equipSound, toughness, knockbackResistance, repairItem,
				List.of());
	}

	private static Holder<ArmorMaterial> register(String name, Map<ArmorItem.Type, Integer> defense, int enchantmentValue,
			Holder<SoundEvent> equipSound, float toughness, float knockbackResistance,
			net.minecraft.world.item.Item repairItem, List<ArmorMaterial.Layer> layers) {
		ArmorMaterial material = new ArmorMaterial(defense, enchantmentValue, equipSound,
				() -> Ingredient.of(repairItem), layers, toughness, knockbackResistance);
		ResourceKey<ArmorMaterial> key = ResourceKey.create(Registries.ARMOR_MATERIAL, ProjectHeroMod.id(name));
		return Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL, key, material);
	}
}
