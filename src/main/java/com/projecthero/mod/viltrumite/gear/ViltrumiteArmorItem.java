package com.projecthero.mod.viltrumite.gear;

import java.util.List;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.gear.GearTooltip;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** v0.18.11: a piece of Viltrumite Battle Armour, or the Regent's Cuirass (which counts as the set's chestplate and adds two hearts). */
public class ViltrumiteArmorItem extends ArmorItem {
	private final boolean regent;
	private final Supplier<ItemAttributeModifiers> modifiers;

	public ViltrumiteArmorItem(Holder<ArmorMaterial> material, Type type, boolean regent, Properties properties) {
		super(material, type, properties);
		this.regent = regent;
		this.modifiers = Suppliers.memoize(() -> regent ? super.getDefaultAttributeModifiers().withModifierAdded(Attributes.MAX_HEALTH,
				new AttributeModifier(ProjectHeroMod.id("regent_cuirass_health"), ViltrumGear.REGENT_HEALTH, AttributeModifier.Operation.ADD_VALUE),
				EquipmentSlotGroup.CHEST) : super.getDefaultAttributeModifiers());
	}

	public boolean regent() {
		return regent;
	}

	@Override
	public ItemAttributeModifiers getDefaultAttributeModifiers() {
		return modifiers.get();
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		GearTooltip.add(tooltip, 4, regent ? "item.projecthero.regent_cuirass.hint" : "projecthero.gear.set.viltrumite.hint");
		tooltip.add(Component.translatable("projecthero.gear.set.viltrumite.bonus").withStyle(ChatFormatting.GOLD));
	}
}
