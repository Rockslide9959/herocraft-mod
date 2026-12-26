package com.projecthero.mod.doomarmour.item;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Blocks;

/** v0.18.11: the two Masks of Doom, and the lava cauldron that turns the cold one into the burning one. */
public final class DoomArmourItems {
	public static final Item MASK = register("mask_of_doom", new DoomMaskItem(false, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
	public static final Item MASK_BURNING = register("mask_of_doom_burning",
			new DoomMaskItem(true, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

	private DoomArmourItems() {
	}

	public static void initialize() {
		CauldronInteraction.LAVA.map().put(MASK, (state, level, pos, player, hand, stack) -> {
			if (!level.isClientSide) {
				player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(MASK_BURNING)));
				level.setBlockAndUpdate(pos, Blocks.CAULDRON.defaultBlockState());
				DoomMaskItem.heat(level, pos);
			}
			return ItemInteractionResult.sidedSuccess(level.isClientSide);
		});
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(MASK);
		output.accept(MASK_BURNING);
	}

	private static Item register(String path, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), item);
	}
}
