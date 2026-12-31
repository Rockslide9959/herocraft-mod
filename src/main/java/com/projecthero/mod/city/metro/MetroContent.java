package com.projecthero.mod.city.metro;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.item.ModCreativeTab;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** The metro's blocks, ticket, train and sounds. */
public final class MetroContent {
	public static final Block GATE = block("metro_gate", new MetroBlocks.Gate(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 6).sound(SoundType.GLASS).noOcclusion()));
	public static final Block TICKET_MACHINE = block("metro_ticket_machine", new MetroBlocks.Machine(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(2.5f, 6).sound(SoundType.METAL)
			.noOcclusion().lightLevel(s -> 7)));
	/** Hangs over the platform and shows the next trains. */
	public static final Block BOARD = block("metro_board", new MetroBlocks.Board(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.0f, 6).sound(SoundType.METAL).noOcclusion()
			.noCollission().lightLevel(s -> 7)));
	/** The map of the lines on the wall. */
	public static final Block MAP = block("metro_map", new MetroBlocks.Board(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(2.0f, 6).sound(SoundType.METAL).noOcclusion()
			.noCollission().lightLevel(s -> 7)));
	public static final BlockEntityType<MetroBlocks.BoardEntity> BOARD_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("metro_board"),
			BlockEntityType.Builder.of(MetroBlocks.BoardEntity::new, BOARD, MAP).build(null));

	public static final Item TICKET = Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id("metro_ticket")), new Item(new Item.Properties()) {
		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> tooltip, TooltipFlag flag) {
			tooltip.add(Component.translatable("item.projecthero.metro_ticket.desc").withStyle(ChatFormatting.GRAY));
		}
	});

	public static final EntityType<MetroTrainEntity> TRAIN = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("metro_train"),
			EntityType.Builder.<MetroTrainEntity>of(MetroTrainEntity::new, MobCategory.MISC).sized(2.9f, 2.75f).clientTrackingRange(8).updateInterval(20).noSave().noSummon().fireImmune().build("metro_train"));

	public static final SoundEvent DOORS_OPEN = sound("doors_open");
	public static final SoundEvent DOORS_SHUT = sound("doors_shut");
	public static final SoundEvent ROLLING = sound("rolling");
	public static final SoundEvent CHIME = sound("chime");

	public static final ResourceKey<DamageType> HIT_BY_TRAIN = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectHeroMod.id("metro_train"));
	/** On a player who is in a train: after a crash they'd wake up in the tunnel, and are brought to a platform. */
	public static final AttachmentType<Boolean> RIDING = AttachmentRegistry.create(ProjectHeroMod.id("metro_riding"), b -> b.persistent(Codec.BOOL));

	private MetroContent() {
	}

	private static SoundEvent sound(String name) {
		var id = ProjectHeroMod.id("city.metro." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	private static Block block(String path, Block b) {
		Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id(path), b);
		BlockItem item = new BlockItem(b, new Item.Properties()) {
			@Override
			public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> tooltip, TooltipFlag flag) {
				tooltip.add(Component.translatable("block.projecthero." + path + ".desc").withStyle(ChatFormatting.GRAY));
			}
		};
		Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(path), item);
		item.registerBlocks(Item.BY_BLOCK, item);
		return b;
	}

	static void initialize() {
		ItemGroupEvents.modifyEntriesEvent(ModCreativeTab.SUPERHEROES_KEY).register(e -> {
			e.accept(TICKET);
			e.accept(TICKET_MACHINE);
			e.accept(GATE);
			e.accept(BOARD);
			e.accept(MAP);
		});
	}
}
