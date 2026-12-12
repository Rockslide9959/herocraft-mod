package com.projecthero.mod.saiyan.potara;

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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * v0.18.5 the Potara fusion's suit (user: "take the suit from this skin and make the fusion wear this throughout the fusion, dont delete
 * player armour, fusions cant remove this armour, diamond level armour"). Three pieces -- the gi top with the undershirt, sash and
 * wristbands, the trousers, the boots -- with diamond armour points and toughness each; the head slot keeps the Potara Earring. Never
 * crafted, never in a creative tab: only the fused body ever wears it, put on and taken off by {@link PotaraSuit}.
 *
 * <p>The look is a costume skin ({@link #texture}, 64x64 wide / slim) drawn skin-tight over the fused body by the client's
 * {@code QuirkCostume}, so the fused face and hair stay; {@code QuirkSuitArmourMixin} skips the vanilla armour model. The skin is the
 * novaskin "Vegito Blue" skin, every clothing texel of both layers with the head and bare skin cut out by
 * {@code scratchpad/v0185/potara_suit/make_suit.js}. Source: https://minecraft.novaskin.me/post/2589563027/vegito-blue (wide arms; the
 * original download is {@code scratchpad/v0185/potara_suit/vegito_blue_original.png}).
 */
public class PotaraSuitItem extends ArmorItem {
	public static PotaraSuitItem CHEST, LEGS, FEET;
	static final EquipmentSlot[] SLOTS = { EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	public PotaraSuitItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
		super(material, type, properties);
	}

	static void register() {
		ArmorMaterial diamond = ArmorMaterials.DIAMOND.value();
		Holder<ArmorMaterial> material = Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL,
				ResourceKey.create(Registries.ARMOR_MATERIAL, ProjectHeroMod.id("potara_suit")),
				new ArmorMaterial(Map.copyOf(diamond.defense()), 0, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.EMPTY,
						List.of(new ArmorMaterial.Layer(ProjectHeroMod.id("potara_suit"))), diamond.toughness(), diamond.knockbackResistance()));
		CHEST = item(material, Type.CHESTPLATE);
		LEGS = item(material, Type.LEGGINGS);
		FEET = item(material, Type.BOOTS);
	}

	private static PotaraSuitItem item(Holder<ArmorMaterial> material, Type t) {
		return Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("potara_suit_" + t.getName()),
				new PotaraSuitItem(material, t, new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)));
	}

	/** The piece for an armour slot. */
	static Item forSlot(EquipmentSlot slot) {
		return switch (slot) {
			case LEGS -> LEGS;
			case FEET -> FEET;
			default -> CHEST;
		};
	}

	public static boolean isPiece(ItemStack stack) {
		return stack.getItem() instanceof PotaraSuitItem;
	}

	/** The suit's costume skin for the wearer's arm width. */
	public static ResourceLocation texture(boolean slim) {
		return ProjectHeroMod.id("textures/entity/saiyan/potara_suit" + (slim ? "_slim" : "_wide") + ".png");
	}

	/** A suit piece is worn in this slot (its own slot). */
	public static boolean wornIn(LivingEntity e, EquipmentSlot slot) {
		return e.getItemBySlot(slot).getItem() instanceof PotaraSuitItem a && a.getEquipmentSlot() == slot;
	}

	public static boolean anyWorn(LivingEntity e) {
		for (EquipmentSlot s : SLOTS) {
			if (wornIn(e, s)) {
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean isEnchantable(ItemStack stack) {
		return false;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.potara_suit.desc").withStyle(ChatFormatting.GOLD));
	}
}
