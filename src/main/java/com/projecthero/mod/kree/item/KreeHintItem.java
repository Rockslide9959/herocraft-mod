package com.projecthero.mod.kree.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** v0.18.7: a plain Kree item with a one-line hint ({@code item.projecthero.<name>.hint}). */
public class KreeHintItem extends Item {
	private final String name;

	public KreeHintItem(Item.Properties props, String name) {
		super(props);
		this.name = name;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero." + name + ".hint").withStyle(ChatFormatting.GRAY));
	}
}
