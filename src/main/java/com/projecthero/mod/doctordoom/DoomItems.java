package com.projecthero.mod.doctordoom;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.doctordoom.entity.DoomEntityTypes;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.TooltipFlag;

/**
 * v0.18.7: Doctor Doom's items. The real reward is still being decided (user: "decide later"), so beating him gives the
 * {@link #SHARD} -- a trophy that says so.
 */
public final class DoomItems {
	public static Item SHARD;
	public static Item DOOM_EGG;
	public static Item DOOMBOT_EGG;

	private DoomItems() {
	}

	public static void initialize() {
		SHARD = register("shard_of_dooms_mask", new Item(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant()) {
			@Override
			public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
				tooltip.add(Component.translatable("item.projecthero.shard_of_dooms_mask.hint").withStyle(ChatFormatting.DARK_GREEN));
				tooltip.add(Component.translatable("item.projecthero.shard_of_dooms_mask.hint2").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
			}

			@Override
			public boolean isFoil(ItemStack stack) {
				return true;
			}
		});
		DOOM_EGG = register("doctor_doom_spawn_egg", new SpawnEggItem(DoomEntityTypes.DOCTOR_DOOM, 0x3E5A3A, 0x9AA3A8, new Item.Properties()));
		DOOMBOT_EGG = register("doombot_spawn_egg", new SpawnEggItem(DoomEntityTypes.DOOMBOT, 0x6D737A, 0x2E8B3A, new Item.Properties()));
	}

	public static void addToCreativeTab(net.minecraft.world.item.CreativeModeTab.Output output) {
		output.accept(SHARD);
		output.accept(DOOM_EGG);
		output.accept(DOOMBOT_EGG);
	}

	private static Item register(String path, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), item);
	}
}
