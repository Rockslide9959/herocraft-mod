package com.projecthero.mod.space.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** v0.17.7 space travel: a crafting material with a one-line grey description ({@code item.projecthero.<id>.desc}). */
public class SpaceMaterialItem extends Item {
	private final String id;

	public SpaceMaterialItem(Properties properties, String id) {
		super(properties);
		this.id = id;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero." + id + ".desc").withStyle(ChatFormatting.GRAY));
	}
}
