package com.projecthero.mod.space.suit;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** v0.18.2: a Space Suit piece (the head piece is the {@code SpaceHelmetItem}). What the suit does is in {@link SpaceSuit}. */
public class SpaceSuitItem extends ArmorItem {
	private final String path;

	public SpaceSuitItem(Holder<ArmorMaterial> material, Type type, Properties properties, String path) {
		super(material, type, properties);
		this.path = path;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero." + path + ".desc").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("item.projecthero.space_suit.set").withStyle(ChatFormatting.AQUA));
	}
}
