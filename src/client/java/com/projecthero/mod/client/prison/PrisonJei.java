package com.projecthero.mod.client.prison;

import com.projecthero.mod.prison.PrisonBlocks;
import com.projecthero.mod.prison.PrisonItems;

import mezz.jei.api.registration.IRecipeRegistration;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** v0.18.7: JEI info pages for the Supervillain Prison's keycards, baton and gates. */
public final class PrisonJei {
	private PrisonJei() {
	}

	public static void info(IRecipeRegistration registration) {
		registration.addItemStackInfo(java.util.List.of(new ItemStack(PrisonItems.SECURITY_KEYCARD), new ItemStack(PrisonItems.WARDEN_KEYCARD)),
				Component.translatable("projecthero.jei.prison.keycards"));
		registration.addItemStackInfo(new ItemStack(PrisonItems.SHOCK_BATON), Component.translatable("projecthero.jei.prison.shock_baton"));
		registration.addItemStackInfo(new ItemStack(PrisonBlocks.GATE_ITEM), Component.translatable("projecthero.jei.prison.gate"));
	}
}
