package com.projecthero.mod.viltrumite;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * v0.18.7: <b>Viltrumite Blood</b>, Thragg's reward (every fighter who hurt him gets one, on Earth or on Viltrum). Its power comes in a
 * later update; for now it is a trophy whose tooltip says so (long lines are wrapped by the client's {@code TooltipWrap}).
 */
public class ViltrumiteBloodItem extends Item {
	public ViltrumiteBloodItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero.viltrumite_blood.desc").withStyle(ChatFormatting.DARK_RED));
		lines.add(Component.translatable("item.projecthero.viltrumite_blood.later").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}
}
