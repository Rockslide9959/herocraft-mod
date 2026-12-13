package com.projecthero.mod.saiyan.item;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.saiyan.beacon.KiBeaconBlock;
import com.projecthero.mod.saiyan.beacon.KiBeacons;
import com.projecthero.mod.saiyan.beacon.RitualBeaconBlock;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** v0.17.3: the Saiyan's items, all crafted -- Saiyan Blood, the Ki Beacon (v0.18.2) and the Ritual Beacon (v0.18.5; the Divine Ki Core was removed). */
public final class SaiyanItems {
	public static Item SAIYAN_BLOOD;
	public static Block KI_BEACON;
	public static Item KI_BEACON_ITEM;
	public static Block RITUAL_BEACON;
	public static Item RITUAL_BEACON_ITEM;

	private SaiyanItems() {
	}

	public static void initialize() {
		SAIYAN_BLOOD = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("saiyan_blood"),
				new SaiyanBloodItem(new Item.Properties().rarity(Rarity.EPIC)));
		// v0.18.7: the Golden Apple in the centre, the ring in any order (SaiyanBloodRecipe)
		SaiyanBloodRecipe.SERIALIZER = Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, ProjectHeroMod.id("saiyan_blood"),
				new SaiyanBloodRecipe.Serializer());
		KI_BEACON = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("ki_beacon"), new KiBeaconBlock(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD)
				.strength(50f, 3600000f).sound(SoundType.LODESTONE).lightLevel(s -> 12).noOcclusion().pushReaction(PushReaction.BLOCK)));
		BlockItem beacon = new BlockItem(KI_BEACON, new Item.Properties().rarity(Rarity.RARE)) {
			@Override
			public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
				tooltip.add(Component.translatable("block.projecthero.ki_beacon.desc").withStyle(ChatFormatting.GRAY));
				tooltip.add(Component.translatable("block.projecthero.ki_beacon.desc2", KiBeacons.MAX_EACH).withStyle(ChatFormatting.DARK_GRAY));
			}
		};
		KI_BEACON_ITEM = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("ki_beacon"), beacon);
		beacon.registerBlocks(Item.BY_BLOCK, beacon);
		// v0.18.5: the Ritual Beacon (the Super Saiyan God ritual). Never used up; breaks like obsidian, so a ritual site stays put.
		RITUAL_BEACON = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("ritual_beacon"),
				new RitualBeaconBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().strength(25f, 1200f)
						.sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 10).noOcclusion().pushReaction(PushReaction.BLOCK)));
		BlockItem ritual = new BlockItem(RITUAL_BEACON, new Item.Properties().rarity(Rarity.EPIC)) {
			@Override
			public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
				tooltip.add(Component.translatable("block.projecthero.ritual_beacon.desc").withStyle(ChatFormatting.GOLD));
				tooltip.add(Component.translatable("block.projecthero.ritual_beacon.desc2").withStyle(ChatFormatting.GRAY));
			}
		};
		RITUAL_BEACON_ITEM = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("ritual_beacon"), ritual);
		ritual.registerBlocks(Item.BY_BLOCK, ritual);
		SaiyanOutfitItem.register(); // v0.18.2: Goku and Vegeta outfits
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(SAIYAN_BLOOD);
		output.accept(KI_BEACON_ITEM);
		output.accept(RITUAL_BEACON_ITEM);
		SaiyanOutfitItem.addToCreativeTab(output);
		output.accept(com.projecthero.mod.saiyan.potara.PotaraEarringItem.EARRING);
	}
}
