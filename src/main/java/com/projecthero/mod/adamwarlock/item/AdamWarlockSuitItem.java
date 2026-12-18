package com.projecthero.mod.adamwarlock.item;

import java.util.EnumMap;
import java.util.List;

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
 * v0.18.7 (user: "The armour should be craftable and make him regen cosmic energy 30% faster and not give any added armour bonuses"): Adam
 * Warlock's suit as four wearable pieces -- the Soul Gem Circlet (the gold-tinted head and the gem), the Sovereign Tunic (the black and red
 * suit, gloves and the cape), the Leggings and the Boots. A <b>look only</b>: 0 armour, 0 toughness, 0 knockback resistance, no
 * durability, nothing to enchant. Anyone can craft and wear it; on Adam Warlock the <b>full set</b> makes every Cosmic Energy refill 30%
 * bigger ({@code AdamWarlock.energyMult}). His protection is the power's own (70% shrug, diamond-level armour). Drawn by
 * {@code client.adamwarlock.AdamWarlockSuitLayer}, never by the vanilla armour layer ({@code QuirkSuitArmourMixin}).
 */
public class AdamWarlockSuitItem extends ArmorItem {
	public static AdamWarlockSuitItem CIRCLET, TUNIC, LEGGINGS, BOOTS;

	public AdamWarlockSuitItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
		super(material, type, properties);
	}

	public static void register() {
		if (CIRCLET != null) {
			return;
		}
		EnumMap<Type, Integer> none = new EnumMap<>(Type.class);
		for (Type t : Type.values()) {
			none.put(t, 0);
		}
		Holder<ArmorMaterial> material = Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL,
				ResourceKey.create(Registries.ARMOR_MATERIAL, ProjectHeroMod.id("adam_warlock_suit")),
				new ArmorMaterial(none, 0, SoundEvents.ARMOR_EQUIP_GOLD, () -> Ingredient.of(Items.GOLD_INGOT),
						List.of(new ArmorMaterial.Layer(ProjectHeroMod.id("adam_warlock_suit"))), 0f, 0f));
		CIRCLET = piece(material, "adam_warlock_suit_helmet", Type.HELMET);
		TUNIC = piece(material, "adam_warlock_suit_chestplate", Type.CHESTPLATE);
		LEGGINGS = piece(material, "adam_warlock_suit_leggings", Type.LEGGINGS);
		BOOTS = piece(material, "adam_warlock_suit_boots", Type.BOOTS);
	}

	private static AdamWarlockSuitItem piece(Holder<ArmorMaterial> material, String path, Type type) {
		// no durability: a look never wears out (and nothing to repair or enchant)
		return Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(path),
				new AdamWarlockSuitItem(material, type, new Properties().stacksTo(1).rarity(Rarity.EPIC)));
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(CIRCLET);
		output.accept(TUNIC);
		output.accept(LEGGINGS);
		output.accept(BOOTS);
	}

	public static boolean wornIn(LivingEntity e, EquipmentSlot slot) {
		return e != null && e.getItemBySlot(slot).getItem() instanceof AdamWarlockSuitItem;
	}

	/** Any of the body pieces (tunic, leggings, boots): the wearer's own skin overlay is hidden. */
	public static boolean bodyWorn(LivingEntity e) {
		return wornIn(e, EquipmentSlot.CHEST) || wornIn(e, EquipmentSlot.LEGS) || wornIn(e, EquipmentSlot.FEET);
	}

	/** All four pieces on: Adam Warlock's Cosmic Energy refills 30% faster. */
	public static boolean fullSet(LivingEntity e) {
		return wornIn(e, EquipmentSlot.HEAD) && wornIn(e, EquipmentSlot.CHEST) && wornIn(e, EquipmentSlot.LEGS) && wornIn(e, EquipmentSlot.FEET);
	}

	@Override
	public boolean isEnchantable(ItemStack stack) {
		return false;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		// TooltipWrap wraps every line
		tooltip.add(Component.translatable("item.projecthero.adam_warlock_suit.tooltip").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.projecthero.adam_warlock_suit.tooltip.set").withStyle(ChatFormatting.GOLD));
	}
}
