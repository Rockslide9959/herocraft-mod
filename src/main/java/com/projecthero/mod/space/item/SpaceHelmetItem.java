package com.projecthero.mod.space.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * v0.17.7 space travel: the Space Helmet, a sealed glass dome in the head slot. With an Oxygen Tank anywhere in the inventory the
 * wearer breathes from the tank ({@code SpaceOxygen}) and the cold stays out while the tank lasts.
 */
public class SpaceHelmetItem extends ArmorItem {
	public SpaceHelmetItem(Holder<ArmorMaterial> material, Properties properties) {
		super(material, Type.HELMET, properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero.space_helmet.desc").withStyle(ChatFormatting.GRAY));
	}
}
