package com.projecthero.mod.antman.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** v0.18.11: a vial of Red (shrink) or Blue (grow) Pym Particles. An Ant-Man suit draws on vials in the inventory by itself. */
public class PymParticlesItem extends Item {
	private final boolean red;

	public PymParticlesItem(boolean red, Properties properties) {
		super(properties);
		this.red = red;
	}

	public boolean red() {
		return red;
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable(red ? "item.projecthero.red_pym_particles.tooltip" : "item.projecthero.blue_pym_particles.tooltip")
				.withStyle(red ? ChatFormatting.RED : ChatFormatting.BLUE));
		tooltip.add(Component.translatable("item.projecthero.pym_particles.refill").withStyle(ChatFormatting.GRAY));
	}
}
