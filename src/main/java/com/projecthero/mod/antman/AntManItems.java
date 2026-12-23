package com.projecthero.mod.antman;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.antman.block.AnthillBlock;
import com.projecthero.mod.antman.block.AnthillBlockEntity;
import com.projecthero.mod.antman.block.PymMushroomBlock;
import com.projecthero.mod.antman.block.PymWorkbenchBlock;
import com.projecthero.mod.antman.data.AntManState;
import com.projecthero.mod.antman.entity.AntKind;
import com.projecthero.mod.antman.entity.AntManEntityTypes;
import com.projecthero.mod.antman.item.AntManSuitItem;
import com.projecthero.mod.antman.item.PymParticlesItem;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * v0.18.11 Ant-Man's blocks and items: the Red Shrink and Blue Grow Mushrooms, the Anthill, the Pym Workbench, Red and Blue Pym
 * Particles, Hank Pym's and Scott Lang's suits (worn in the chestplate slot) and a spawn egg per ant. All held back by
 * {@code ReleaseGate.ANT_MAN} (creative tab, JEI, recipes, worldgen).
 */
public final class AntManItems {
	public static Block RED_MUSHROOM_BLOCK;
	public static Block BLUE_MUSHROOM_BLOCK;
	public static Block ANTHILL;
	public static Block PYM_WORKBENCH;
	public static BlockEntityType<AnthillBlockEntity> ANTHILL_BE;

	public static Item RED_MUSHROOM;
	public static Item BLUE_MUSHROOM;
	public static Item ANTHILL_ITEM;
	public static Item PYM_WORKBENCH_ITEM;
	public static Item RED_PYM_PARTICLES;
	public static Item BLUE_PYM_PARTICLES;
	public static AntManSuitItem HANK_SUIT;
	public static AntManSuitItem SCOTT_SUIT;
	public static final List<Item> SPAWN_EGGS = new ArrayList<>();

	private AntManItems() {
	}

	public static void initialize() {
		RED_MUSHROOM_BLOCK = block("red_shrink_mushroom", new PymMushroomBlock(true, mushroom(MapColor.COLOR_RED)));
		BLUE_MUSHROOM_BLOCK = block("blue_grow_mushroom", new PymMushroomBlock(false, mushroom(MapColor.COLOR_BLUE)));
		ANTHILL = block("anthill", new AnthillBlock(BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.6f).sound(SoundType.ROOTED_DIRT)));
		PYM_WORKBENCH = block("pym_workbench", new PymWorkbenchBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5f)
				.sound(SoundType.METAL).noOcclusion()));
		ANTHILL_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("anthill"),
				BlockEntityType.Builder.of(AnthillBlockEntity::new, ANTHILL).build(null));

		RED_MUSHROOM = item("red_shrink_mushroom", new BlockItem(RED_MUSHROOM_BLOCK, new Item.Properties().rarity(Rarity.UNCOMMON)));
		BLUE_MUSHROOM = item("blue_grow_mushroom", new BlockItem(BLUE_MUSHROOM_BLOCK, new Item.Properties().rarity(Rarity.UNCOMMON)));
		ANTHILL_ITEM = item("anthill", new BlockItem(ANTHILL, new Item.Properties()));
		PYM_WORKBENCH_ITEM = item("pym_workbench", new BlockItem(PYM_WORKBENCH, new Item.Properties().rarity(Rarity.RARE)));
		RED_PYM_PARTICLES = item("red_pym_particles", new PymParticlesItem(true, new Item.Properties().rarity(Rarity.RARE).stacksTo(16)));
		BLUE_PYM_PARTICLES = item("blue_pym_particles", new PymParticlesItem(false, new Item.Properties().rarity(Rarity.RARE).stacksTo(16)));
		HANK_SUIT = (AntManSuitItem) item("hank_pym_ant_man_suit", new AntManSuitItem(material("hank_pym_ant_man", 6, 1f), AntManState.SUIT_HANK,
				new Item.Properties().rarity(Rarity.EPIC).stacksTo(1).durability(ArmorItem.Type.CHESTPLATE.getDurability(25))));
		SCOTT_SUIT = (AntManSuitItem) item("scott_lang_ant_man_suit", new AntManSuitItem(material("scott_lang_ant_man", 8, 2f), AntManState.SUIT_SCOTT,
				new Item.Properties().rarity(Rarity.EPIC).stacksTo(1).durability(ArmorItem.Type.CHESTPLATE.getDurability(37))));
		for (AntKind kind : AntKind.values()) {
			SPAWN_EGGS.add(item(kind.id + "_spawn_egg", new SpawnEggItem(AntManEntityTypes.type(kind), kind.eggA, kind.eggB, new Item.Properties())));
		}
	}

	private static BlockBehaviour.Properties mushroom(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).noCollission().instabreak().sound(SoundType.FUNGUS).lightLevel(s -> 5)
				.offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY);
	}

	private static Holder<ArmorMaterial> material(String id, int chest, float toughness) {
		return Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL, ResourceKey.create(Registries.ARMOR_MATERIAL, ProjectHeroMod.id(id)),
				new ArmorMaterial(Map.of(ArmorItem.Type.BOOTS, 2, ArmorItem.Type.LEGGINGS, 5, ArmorItem.Type.CHESTPLATE, chest, ArmorItem.Type.HELMET, 2,
						ArmorItem.Type.BODY, chest), 15, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(Items.LEATHER),
						List.of(new ArmorMaterial.Layer(ProjectHeroMod.id(id))), toughness, 0f));
	}

	private static Block block(String id, Block b) {
		return Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id(id), b);
	}

	private static Item item(String id, Item i) {
		return Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(id), i);
	}

	/** The suit he is wearing (SUIT_*), from the chest slot. Client-safe. */
	public static int suitWorn(Player player) {
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		return chest.getItem() instanceof AntManSuitItem s ? s.suit() : AntManState.SUIT_NONE;
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(HANK_SUIT);
		output.accept(SCOTT_SUIT);
		output.accept(PYM_WORKBENCH_ITEM);
		output.accept(RED_PYM_PARTICLES);
		output.accept(BLUE_PYM_PARTICLES);
		output.accept(RED_MUSHROOM);
		output.accept(BLUE_MUSHROOM);
		output.accept(ANTHILL_ITEM);
		for (Item egg : SPAWN_EGGS) {
			output.accept(egg);
		}
	}
}
