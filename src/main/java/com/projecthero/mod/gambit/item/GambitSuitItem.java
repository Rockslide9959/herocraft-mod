package com.projecthero.mod.gambit.item;

import java.util.List;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * v0.18.2 Gambit's suit (the 90s look): head piece, trench coat, trousers and boots. A costume anyone can craft and wear, like Wolverine's,
 * with the same protection; it gives no power. Drawn by {@code client.gambit.GambitSuitLayer}, never by the vanilla armour layer.
 */
public class GambitSuitItem extends ArmorItem {
	public static GambitSuitItem HEAD, COAT, TROUSERS, BOOTS;

	public GambitSuitItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
		super(material, type, properties);
	}

	public static void register() {
		// v0.18.7 (user: "it should be craftable and diamond level"): vanilla diamond's armour, toughness, knockback resistance and
		// enchantability (was Wolverine's suit's); repaired with diamonds. Durability is diamond's already (x33).
		ArmorMaterial like = net.minecraft.world.item.ArmorMaterials.DIAMOND.value();
		Holder<ArmorMaterial> material = Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL,
				ResourceKey.create(Registries.ARMOR_MATERIAL, ProjectHeroMod.id("gambit_suit")),
				new ArmorMaterial(Map.copyOf(like.defense()), like.enchantmentValue(), SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(Items.DIAMOND),
						List.of(new ArmorMaterial.Layer(ProjectHeroMod.id("gambit_suit"))), like.toughness(), like.knockbackResistance()));
		HEAD = piece(material, "gambit_suit_helmet", Type.HELMET);
		COAT = piece(material, "gambit_suit_chestplate", Type.CHESTPLATE);
		TROUSERS = piece(material, "gambit_suit_leggings", Type.LEGGINGS);
		BOOTS = piece(material, "gambit_suit_boots", Type.BOOTS);
	}

	private static GambitSuitItem piece(Holder<ArmorMaterial> material, String path, Type type) {
		return Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(path),
				new GambitSuitItem(material, type, new Properties().rarity(Rarity.RARE).durability(type.getDurability(33))));
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(HEAD);
		output.accept(COAT);
		output.accept(TROUSERS);
		output.accept(BOOTS);
	}

	/**
	 * The flat suit, drawn over the wearer's own skin. v0.18.7: borrowed from PlanetMinecraft (the user's pick, ships publicly),
	 * "Gambit | MCU" by outofspace2, https://www.planetminecraft.com/skin/gambit-mcu/ -- head, face and bare skin removed
	 * ({@code scratchpad/gambit/make_gambit_suit_v2.js}).
	 */
	public static net.minecraft.resources.ResourceLocation texture(boolean slim) {
		return ProjectHeroMod.id("textures/entity/gambit/suit_" + (slim ? "slim" : "wide") + ".png");
	}

	public static boolean anyWorn(LivingEntity e) {
		return wornIn(e, EquipmentSlot.HEAD) || wornIn(e, EquipmentSlot.CHEST) || wornIn(e, EquipmentSlot.LEGS) || wornIn(e, EquipmentSlot.FEET);
	}

	public static boolean wornIn(LivingEntity e, EquipmentSlot slot) {
		return e.getItemBySlot(slot).getItem() instanceof GambitSuitItem;
	}

	/** v0.18.7: all four pieces on (Gambit's Kinetic Charge fills 30% faster). */
	public static boolean fullSet(LivingEntity e) {
		return e != null && wornIn(e, EquipmentSlot.HEAD) && wornIn(e, EquipmentSlot.CHEST) && wornIn(e, EquipmentSlot.LEGS) && wornIn(e, EquipmentSlot.FEET);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		// v0.18.7: wrapped (TooltipWrap guards every tooltip line anyway)
		tooltip.add(Component.translatable("item.projecthero.gambit_suit.tooltip").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.projecthero.gambit_suit.tooltip.set").withStyle(ChatFormatting.LIGHT_PURPLE));
	}
}
