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
import com.projecthero.mod.antman.item.MiniatureSuitItem;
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
 * Particles, Hank Pym's and Scott Lang's suits (four pieces each since round 10, and their miniatures) and a spawn egg per ant. All held back by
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
	/** The chestplates (the pre-round-10 suit ids). */
	public static AntManSuitItem HANK_SUIT;
	public static AntManSuitItem SCOTT_SUIT;
	/** v0.18.11 round 10: every piece, [suit 1 Hank / 2 Scott][0 helmet, 1 chest, 2 leggings, 3 boots]. */
	public static final AntManSuitItem[][] PIECES = new AntManSuitItem[3][4];
	public static MiniatureSuitItem HANK_MINIATURE;
	public static MiniatureSuitItem SCOTT_MINIATURE;
	public static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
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
		// v0.18.11 (user: "make hank pyms suit have Iron level armour please and scotts suit diamond level armour"): Hank's is iron
		// (2 / 6 / 5 / 2, no toughness, iron durability and enchantability), Scott's diamond (3 / 8 / 6 / 3, toughness 2 a piece).
		registerSuit(AntManState.SUIT_HANK, "hank_pym_ant_man");
		registerSuit(AntManState.SUIT_SCOTT, "scott_lang_ant_man");
		HANK_SUIT = PIECES[AntManState.SUIT_HANK][1];
		SCOTT_SUIT = PIECES[AntManState.SUIT_SCOTT][1];
		HANK_MINIATURE = (MiniatureSuitItem) item("hank_pym_ant_man_miniature", new MiniatureSuitItem(AntManState.SUIT_HANK,
				new Item.Properties().rarity(Rarity.EPIC).stacksTo(1).fireResistant()));
		SCOTT_MINIATURE = (MiniatureSuitItem) item("scott_lang_ant_man_miniature", new MiniatureSuitItem(AntManState.SUIT_SCOTT,
				new Item.Properties().rarity(Rarity.EPIC).stacksTo(1).fireResistant()));
		for (AntKind kind : AntKind.values()) {
			SPAWN_EGGS.add(item(kind.id + "_spawn_egg", new SpawnEggItem(AntManEntityTypes.type(kind), kind.eggA, kind.eggB, new Item.Properties())));
		}
	}

	private static BlockBehaviour.Properties mushroom(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).noCollission().instabreak().sound(SoundType.FUNGUS).lightLevel(s -> 5)
				.offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY);
	}

	/** Scott's: diamond's numbers (3 / 8 / 6 / 3, toughness 2, enchantability 10, durability multiplier 33). */
	public static final int[] DEFENSE = { 3, 8, 6, 3 };
	public static final float TOUGHNESS = 2f;
	public static final int DURABILITY = 33;
	/** Hank's: iron's (2 / 6 / 5 / 2, no toughness, enchantability 9, durability multiplier 15). */
	public static final int[] HANK_DEFENSE = { 2, 6, 5, 2 };
	public static final float HANK_TOUGHNESS = 0f;
	public static final int HANK_DURABILITY = 15;

	public static int[] defense(int suit) {
		return suit == AntManState.SUIT_HANK ? HANK_DEFENSE : DEFENSE;
	}

	public static float toughness(int suit) {
		return suit == AntManState.SUIT_HANK ? HANK_TOUGHNESS : TOUGHNESS;
	}

	private static void registerSuit(int suit, String id) {
		int[] DEFENSE = defense(suit);
		float TOUGHNESS = toughness(suit);
		int DURABILITY = suit == AntManState.SUIT_HANK ? HANK_DURABILITY : AntManItems.DURABILITY;
		int ench = suit == AntManState.SUIT_HANK ? 9 : 10;
		Holder<ArmorMaterial> mat = Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL,
				ResourceKey.create(Registries.ARMOR_MATERIAL, ProjectHeroMod.id(id)),
				new ArmorMaterial(Map.of(ArmorItem.Type.HELMET, DEFENSE[0], ArmorItem.Type.CHESTPLATE, DEFENSE[1], ArmorItem.Type.LEGGINGS, DEFENSE[2],
						ArmorItem.Type.BOOTS, DEFENSE[3], ArmorItem.Type.BODY, DEFENSE[1]), ench, SoundEvents.ARMOR_EQUIP_NETHERITE,
						() -> Ingredient.of(Items.LEATHER), List.of(new ArmorMaterial.Layer(ProjectHeroMod.id(id))), TOUGHNESS, 0f));
		String[] names = { id + "_helmet", id + "_suit", id + "_leggings", id + "_boots" };
		for (int i = 0; i < 4; i++) {
			PIECES[suit][i] = (AntManSuitItem) item(names[i], new AntManSuitItem(mat, suit, TYPES[i],
					new Item.Properties().rarity(Rarity.EPIC).stacksTo(1).durability(TYPES[i].getDurability(DURABILITY))));
		}
	}

	/** The {@code type} piece of {@code suit} (SUIT_*). */
	public static AntManSuitItem piece(int suit, ArmorItem.Type type) {
		for (int i = 0; i < 4; i++) {
			if (TYPES[i] == type) {
				return PIECES[suit == AntManState.SUIT_SCOTT ? AntManState.SUIT_SCOTT : AntManState.SUIT_HANK][i];
			}
		}
		return PIECES[suit == AntManState.SUIT_SCOTT ? AntManState.SUIT_SCOTT : AntManState.SUIT_HANK][1];
	}

	/** A fresh set of four (marked as a round-10 set). */
	public static List<ItemStack> freshSet(int suit) {
		List<ItemStack> out = new ArrayList<>();
		for (ArmorItem.Type t : TYPES) {
			out.add(AntManSuitItem.mark(new ItemStack(piece(suit, t))));
		}
		return out;
	}

	public static MiniatureSuitItem miniature(int suit) {
		return suit == AntManState.SUIT_SCOTT ? SCOTT_MINIATURE : HANK_MINIATURE;
	}

	private static Block block(String id, Block b) {
		return Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id(id), b);
	}

	private static Item item(String id, Item i) {
		return Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(id), i);
	}

	/** The suit he is wearing (SUIT_*): all four pieces of one suit (v0.18.11 round 10: "the powers need the full set"). Client-safe. */
	public static int suitWorn(Player player) {
		int suit = AntManState.SUIT_NONE;
		for (EquipmentSlot slot : ARMOUR_SLOTS) {
			if (!(player.getItemBySlot(slot).getItem() instanceof AntManSuitItem s) || (suit != AntManState.SUIT_NONE && s.suit() != suit)) {
				return AntManState.SUIT_NONE;
			}
			suit = s.suit();
		}
		return suit;
	}

	/** Helmet, chest, legs, feet (the order of {@link #TYPES}). */
	public static final EquipmentSlot[] ARMOUR_SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	/** The Ant-Man piece worn in {@code slot}, or null. Client-safe. */
	public static AntManSuitItem pieceIn(Player player, EquipmentSlot slot) {
		return player.getItemBySlot(slot).getItem() instanceof AntManSuitItem s ? s : null;
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		for (int suit : new int[] { AntManState.SUIT_HANK, AntManState.SUIT_SCOTT }) {
			output.accept(new ItemStack(miniature(suit)));
			for (ItemStack piece : freshSet(suit)) {
				output.accept(piece);
			}
		}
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
