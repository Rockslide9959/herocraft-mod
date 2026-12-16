package com.projecthero.mod.leviathan.item;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.leviathan.block.LeviathanBlocks;
import com.projecthero.mod.loot.HeroRarity;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;

/** v0.18.7: Leviathan's Graveyard's items -- its relic, the Leviathan's Heart. */
public final class LeviathanItems {
	public static Item LEVIATHAN_HEART;

	private LeviathanItems() {
	}

	public static void initialize() {
		LEVIATHAN_HEART = item("leviathan_heart", new LeviathanHeartItem(HeroRarity.props(HeroRarity.LEGENDARY).stacksTo(1).fireResistant()));
	}

	/** The relic's carried blessing, once a second. */
	public static void registerEvents() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 7) {
				return;
			}
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				LeviathanHeartItem.blessCarrier(p);
			}
		});
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(LEVIATHAN_HEART);
		LeviathanBlocks.addToCreativeTab(output);
	}

	private static Item item(String path, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), item);
	}
}
