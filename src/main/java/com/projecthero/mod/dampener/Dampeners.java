package com.projecthero.mod.dampener;

import java.util.List;
import java.util.Set;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.item.ModCreativeTab;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** v0.18.11: the Power Dampener's and the Power Cuffs' registrations, and where a dampener may stand. */
public final class Dampeners {
	/** Realms made for one fight or one story, and open space: a dampener could end or break what runs there. */
	private static final Set<String> CLOSED = Set.of("asta_heart", "ancestral_plane", "doom_throne", "galactus_orbit", "hulk_mind", "celestial_council",
			"rock_of_eternity", "space", "battleworld", "other_earth", "trials", "speed_force", "ring_realm", "symbiote_mind");

	public static Block SMALL, LARGE;
	public static Item SMALL_ITEM, LARGE_ITEM, CUFFS, KEY;
	public static BlockEntityType<DampenerBlockEntity> BLOCK_ENTITY;
	public static MenuType<DampenerMenu> MENU;
	public static SoundEvent HUM;

	private Dampeners() {
	}

	static void initialize() {
		SMALL = block("power_dampener", false);
		LARGE = block("power_dampener_large", true);
		SMALL_ITEM = item("power_dampener", SMALL, Rarity.UNCOMMON);
		LARGE_ITEM = item("power_dampener_large", LARGE, Rarity.RARE);
		CUFFS = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("power_cuffs"), new CuffsItem(new Item.Properties().stacksTo(16)));
		KEY = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("cuff_key"), new Item(new Item.Properties().stacksTo(1)) {
			@Override
			public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
				lines.add(Component.translatable("item.projecthero.cuff_key.desc").withStyle(ChatFormatting.GRAY));
			}
		});
		BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("power_dampener"),
				BlockEntityType.Builder.of(DampenerBlockEntity::new, SMALL, LARGE).build(null));
		MENU = Registry.register(BuiltInRegistries.MENU, ProjectHeroMod.id("power_dampener"), new MenuType<>(DampenerMenu::new, FeatureFlags.VANILLA_SET));
		var hum = ProjectHeroMod.id("power_dampener_hum");
		HUM = Registry.register(BuiltInRegistries.SOUND_EVENT, hum, SoundEvent.createVariableRangeEvent(hum));
		ItemGroupEvents.modifyEntriesEvent(ModCreativeTab.SUPERHEROES_KEY).register(e -> {
			e.accept(SMALL_ITEM);
			e.accept(LARGE_ITEM);
			e.accept(CUFFS);
			e.accept(KEY);
		});
	}

	private static Block block(String id, boolean large) {
		// -1: nothing mines it; its own health decides
		return Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id(id), new DampenerBlock(large, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE)
				.strength(-1f, 6f).sound(SoundType.NETHERITE_BLOCK).noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK)
				.lightLevel(s -> s.getValue(DampenerBlock.LIT) ? large ? 12 : 9 : 0)));
	}

	private static Item item(String id, Block block, Rarity rarity) {
		BlockItem item = new BlockItem(block, new Item.Properties().rarity(rarity).stacksTo(1).fireResistant()) {
			@Override
			public InteractionResult place(BlockPlaceContext context) {
				if (context.getPlayer() instanceof ServerPlayer p) {
					String no = refusal(p, context.getLevel());
					if (no != null) {
						p.displayClientMessage(Component.translatable(no).withStyle(ChatFormatting.RED), true);
						p.inventoryMenu.sendAllDataToRemote();
						return InteractionResult.FAIL;
					}
				}
				return super.place(context);
			}

			@Override
			public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
				int size = block instanceof DampenerBlock b ? b.radius() * 2 : 50;
				lines.add(Component.translatable("block.projecthero.power_dampener.desc", size, size, size).withStyle(ChatFormatting.GRAY));
				lines.add(Component.translatable("block.projecthero.power_dampener.desc_fuel").withStyle(ChatFormatting.DARK_GRAY));
			}
		};
		Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(id), item);
		item.registerBlocks(Item.BY_BLOCK, item);
		return item;
	}

	/** Why {@code p} can't put one down here (a message key), or null. */
	public static String refusal(ServerPlayer p, Level level) {
		DampenerMod.Placing who = DampenerMod.placing(p.serverLevel());
		if (who == DampenerMod.Placing.NOBODY || who == DampenerMod.Placing.OPS && !p.hasPermissions(2)) {
			return "projecthero.dampener.not_allowed";
		}
		return closed(level) ? "projecthero.dampener.not_here" : null;
	}

	/** A place no dampener works in. */
	public static boolean closed(Level level) {
		return closed(level.dimension().location());
	}

	public static boolean closed(net.minecraft.resources.ResourceLocation d) {
		return ProjectHeroMod.MOD_ID.equals(d.getNamespace()) && CLOSED.contains(d.getPath());
	}

	/** What is left of a broken one. */
	static void scrap(ServerLevel level, BlockPos pos, boolean large) {
		Block.popResource(level, pos, new ItemStack(Items.IRON_INGOT, (large ? 4 : 2) + level.random.nextInt(3)));
		Block.popResource(level, pos, new ItemStack(Items.AMETHYST_SHARD, (large ? 3 : 1) + level.random.nextInt(3)));
		if (large) {
			Block.popResource(level, pos, new ItemStack(Items.NETHERITE_SCRAP));
		}
	}
}
