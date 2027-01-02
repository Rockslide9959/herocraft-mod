package com.projecthero.mod.sentry.item;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.sentry.block.SentryBlocks;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/**
 * v0.17.5 Sentry's items: the Sentry Essence (v0.18.12: only from the O.X.E. vat in The Vault, never in other loot), the Sentry Serum crafted with it, and (v0.17.5
 * rework) the craftable Sentry Suit ({@link SentrySuitItem}: top + trousers).
 */
public final class SentryItems {
	public static Item SENTRY_SERUM;
	public static Item SENTRY_ESSENCE;

	private SentryItems() {
	}

	public static void initialize() {
		SENTRY_SERUM = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("sentry_serum"),
				new SentrySerumItem(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)));
		SENTRY_ESSENCE = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("sentry_essence"), new Item(new Item.Properties().rarity(Rarity.RARE)) {
			@Override
			public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltip,
					net.minecraft.world.item.TooltipFlag flag) {
				tooltip.add(net.minecraft.network.chat.Component.translatable("item.projecthero.sentry_essence.desc1").withStyle(net.minecraft.ChatFormatting.GOLD));
				tooltip.add(net.minecraft.network.chat.Component.translatable("item.projecthero.sentry_essence.desc2").withStyle(net.minecraft.ChatFormatting.GRAY));
			}
		});
		SentrySuitItem.register();
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(SENTRY_ESSENCE);
		output.accept(SENTRY_SERUM);
		output.accept(SentryBlocks.SERUM_VAT_ITEM);
		// v0.18.11: the wearable suit is no longer craftable or listed (H makes his suit out of light, SentrySuit); old ones still work
	}
}
