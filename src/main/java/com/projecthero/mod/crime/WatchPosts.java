package com.projecthero.mod.crime;

import java.util.List;
import java.util.Optional;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.item.ModCreativeTab;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.world.poi.PointOfInterestHelper;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * v0.18.2: the Village Watch Post. A village whose bell has a Watch Post within {@link #RADIUS} blocks gets no natural
 * street crime ({@link CrimeScheduler#tryStartNear} skips it). Raids, hordes, world events and
 * {@code /projecthero crime start} are untouched, and a crime already running finishes normally.
 *
 * <p>The post is its own POI type, so the check is a section-indexed {@link PoiManager} lookup: no block scan, no chunk
 * loading, and nothing cached here (so nothing for {@code ServerStateReset} to clear).
 */
public final class WatchPosts {
	/** Blocks from a village bell within which a Watch Post protects it. */
	public static final int RADIUS = 64;

	public static final Block WATCH_POST = Registry.register(BuiltInRegistries.BLOCK,
			ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id("village_watch_post")),
			new WatchPostBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f, 6.0f).sound(SoundType.LANTERN)
					.lightLevel(s -> 12).noOcclusion()));

	public static final Item WATCH_POST_ITEM = registerItem();

	public static final ResourceKey<PoiType> WATCH_POST_POI = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE,
			ProjectHeroMod.id("village_watch_post"));

	static {
		// 0 tickets: nothing ever claims it, the crime check only asks whether one is there
		PointOfInterestHelper.register(WATCH_POST_POI.location(), 0, 1, WATCH_POST);
	}

	private WatchPosts() {
	}

	static void initialize() {
		ItemGroupEvents.modifyEntriesEvent(ModCreativeTab.SUPERHEROES_KEY).register(entries -> entries.accept(WATCH_POST_ITEM));
	}

	private static Item registerItem() {
		BlockItem item = new BlockItem(WATCH_POST, new Item.Properties().rarity(Rarity.UNCOMMON)) {
			@Override
			public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
				tooltip.add(Component.translatable("block.projecthero.village_watch_post.desc", RADIUS).withStyle(ChatFormatting.GRAY));
			}
		};
		Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id("village_watch_post")), item);
		item.registerBlocks(Item.BY_BLOCK, item);
		return item;
	}

	/** Whether the village with its bell at {@code bell} has a Watch Post within {@link #RADIUS} blocks. */
	public static boolean watched(ServerLevel level, BlockPos bell) {
		return watched(level, bell, null);
	}

	/** As {@link #watched(ServerLevel, BlockPos)}, not counting a post at {@code ignore} (one being broken). */
	public static boolean watched(ServerLevel level, BlockPos bell, BlockPos ignore) {
		return level.getPoiManager().getInRange(h -> h.is(WATCH_POST_POI), bell, RADIUS, PoiManager.Occupancy.ANY)
				.map(PoiRecord::getPos).anyMatch(p -> ignore == null || !p.equals(ignore));
	}

	/** The nearest village bell a post at {@code post} would cover, or empty. */
	public static Optional<BlockPos> bellFor(ServerLevel level, BlockPos post) {
		return CrimeVillages.findBell(level, post, RADIUS);
	}
}
