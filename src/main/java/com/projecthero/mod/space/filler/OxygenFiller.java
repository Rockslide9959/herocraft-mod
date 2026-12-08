package com.projecthero.mod.space.filler;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.suit.SpaceSuit;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** v0.18.2: the Oxygen Filler's registrations. */
public final class OxygenFiller {
	public static Block BLOCK;
	public static Item ITEM;
	public static BlockEntityType<OxygenFillerBlockEntity> BLOCK_ENTITY;
	public static MenuType<OxygenFillerMenu> MENU;
	public static SoundEvent PUMP_SOUND, HISS;

	private OxygenFiller() {
	}

	public static void initialize() {
		var id = ProjectHeroMod.id("oxygen_filler");
		BLOCK = Registry.register(BuiltInRegistries.BLOCK, id, new OxygenFillerBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3f, 6f)
				.requiresCorrectToolForDrops().sound(SoundType.COPPER).noOcclusion().lightLevel(s -> s.getValue(OxygenFillerBlock.LIT) ? 7 : 0)));
		ITEM = Registry.register(BuiltInRegistries.ITEM, id, new BlockItem(BLOCK, new Item.Properties()) {
			@Override
			public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
				lines.add(Component.translatable("block.projecthero.oxygen_filler.desc").withStyle(ChatFormatting.GRAY));
			}
		});
		SpaceItems.ALL.add(ITEM);
		BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, BlockEntityType.Builder.of(OxygenFillerBlockEntity::new, BLOCK).build(null));
		MENU = Registry.register(BuiltInRegistries.MENU, id, new MenuType<>(OxygenFillerMenu::new, FeatureFlags.VANILLA_SET));
		PUMP_SOUND = SpaceSuit.sound("oxygen_filler_pump");
		HISS = SpaceSuit.sound("oxygen_filler_hiss");
	}
}
