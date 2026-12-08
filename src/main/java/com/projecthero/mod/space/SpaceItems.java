package com.projecthero.mod.space;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.item.Helium3CanisterItem;
import com.projecthero.mod.space.item.OxygenTankItem;
import com.projecthero.mod.space.item.SpaceHelmetItem;
import com.projecthero.mod.space.item.SpaceMaterialItem;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

/**
 * v0.17.7 space travel: the items (SPACE_DESIGN sections 4 and 5), every space block's item, the Oxygen Tank's charge component
 * and the <b>Space</b> creative tab.
 *
 * <pre>
 *   helium3_crystal      Helium-3 Ore drop          -> Helium-3 Canister
 *   helium3_canister     right-click in an Iron Man suit: +25% suit energy; refills an Oxygen Tank
 *   raw_martian_iron     Martian Iron Ore drop      -> martian_iron_ingot (smelt)
 *   ares_crystal         Ares Crystal Ore drop (power gem; phase 3 boss drops the core)
 *   raw_meteoric_iron    Meteoric Iron Ore drop     -> meteoric_iron_ingot (smelt)
 *   stardust             Stardust Ore drop
 *   star_alloy_ingot     2 meteoric iron + 2 stardust + martian iron (space gear, the top suit upgrade later)
 *   space_helmet         sealed glass dome, head slot: with an Oxygen Tank in the inventory you breathe from the tank
 *   oxygen_tank          4 minutes of air; right-click without a helmet for an emergency breath; refilled by crafting with
 *                        Cryo Ice, Frozen Methane or a Helium-3 Canister
 * </pre>
 * Cryo Ice and Frozen Methane are the blocks' own items.
 */
public final class SpaceItems {
	/** The Oxygen Tank's charge in ticks of air. */
	public static final DataComponentType<Integer> OXYGEN = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			ProjectHeroMod.id("space_oxygen"),
			DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

	/** The Space Helmet's and Space Suit's armour material: iron-level protection. Drawn by {@code SpaceSuitRenderer}. */
	public static final Holder<ArmorMaterial> SPACE_SUIT = Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL,
			ProjectHeroMod.id("space_suit"), new ArmorMaterial(enumDefense(), 12, SoundEvents.ARMOR_EQUIP_IRON,
					() -> Ingredient.of(Items.GLASS, Items.IRON_INGOT), List.of(new ArmorMaterial.Layer(ProjectHeroMod.id("space_helmet"))), 0f, 0f));

	public static Item HELIUM3_CRYSTAL, HELIUM3_CANISTER, RAW_MARTIAN_IRON, MARTIAN_IRON_INGOT, ARES_CRYSTAL, RAW_METEORIC_IRON,
			METEORIC_IRON_INGOT, STARDUST, STAR_ALLOY_INGOT;
	public static Item SPACE_HELMET, OXYGEN_TANK;
	/** v0.18.2 Moon update: the crystal shard, and the three mobs' trophies the Moonfolk Elder asks for. */
	public static Item BLUE_MOON_SHARD, LURKER_CLAW, ASTRONAUT_LOG, HOLLOW_MASK;
	/** v0.18.2 Mars update: the gladiators' metal. */
	public static Item RAW_CRIMSONITE, CRIMSONITE_INGOT;

	/** Every space item in tab order (blocks first). */
	public static final List<Item> ALL = new ArrayList<>();

	public static final ResourceKey<CreativeModeTab> TAB_KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB, ProjectHeroMod.id("space"));

	private SpaceItems() {
	}

	private static java.util.Map<ArmorItem.Type, Integer> enumDefense() {
		EnumMap<ArmorItem.Type, Integer> m = new EnumMap<>(ArmorItem.Type.class);
		m.put(ArmorItem.Type.BOOTS, 2);
		m.put(ArmorItem.Type.LEGGINGS, 5);
		m.put(ArmorItem.Type.CHESTPLATE, 6);
		m.put(ArmorItem.Type.HELMET, 2);
		m.put(ArmorItem.Type.BODY, 4);
		return m;
	}

	public static void initialize() {
		for (Block b : SpaceBlocks.ALL) {
			ALL.add(Registry.register(BuiltInRegistries.ITEM, BuiltInRegistries.BLOCK.getKey(b), new BlockItem(b, new Item.Properties())));
		}
		HELIUM3_CRYSTAL = register("helium3_crystal", new SpaceMaterialItem(new Item.Properties(), "helium3_crystal"));
		HELIUM3_CANISTER = register("helium3_canister", new Helium3CanisterItem(new Item.Properties().stacksTo(16)));
		RAW_MARTIAN_IRON = register("raw_martian_iron", new SpaceMaterialItem(new Item.Properties(), "raw_martian_iron"));
		MARTIAN_IRON_INGOT = register("martian_iron_ingot", new SpaceMaterialItem(new Item.Properties(), "martian_iron_ingot"));
		ARES_CRYSTAL = register("ares_crystal", new SpaceMaterialItem(new Item.Properties().rarity(Rarity.UNCOMMON), "ares_crystal"));
		RAW_METEORIC_IRON = register("raw_meteoric_iron", new SpaceMaterialItem(new Item.Properties(), "raw_meteoric_iron"));
		METEORIC_IRON_INGOT = register("meteoric_iron_ingot", new SpaceMaterialItem(new Item.Properties(), "meteoric_iron_ingot"));
		STARDUST = register("stardust", new SpaceMaterialItem(new Item.Properties().rarity(Rarity.UNCOMMON), "stardust"));
		STAR_ALLOY_INGOT = register("star_alloy_ingot", new SpaceMaterialItem(new Item.Properties().rarity(Rarity.RARE)
				.fireResistant(), "star_alloy_ingot"));
		BLUE_MOON_SHARD = register("blue_moon_shard", new SpaceMaterialItem(new Item.Properties(), "blue_moon_shard"));
		LURKER_CLAW = register("lurker_claw", new SpaceMaterialItem(new Item.Properties().rarity(Rarity.UNCOMMON), "lurker_claw"));
		ASTRONAUT_LOG = register("astronaut_log", new SpaceMaterialItem(new Item.Properties().rarity(Rarity.UNCOMMON), "astronaut_log"));
		HOLLOW_MASK = register("hollow_mask", new SpaceMaterialItem(new Item.Properties().rarity(Rarity.UNCOMMON), "hollow_mask"));
		RAW_CRIMSONITE = register("raw_crimsonite", new SpaceMaterialItem(new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant(), "raw_crimsonite"));
		CRIMSONITE_INGOT = register("crimsonite_ingot", new SpaceMaterialItem(new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant(), "crimsonite_ingot"));
		SPACE_HELMET = register("space_helmet", new SpaceHelmetItem(SPACE_SUIT, new Item.Properties().stacksTo(1)
				.durability(ArmorItem.Type.HELMET.getDurability(18))));
		OXYGEN_TANK = register("oxygen_tank", new OxygenTankItem(new Item.Properties().stacksTo(1)
				.component(OXYGEN, OxygenTankItem.CAPACITY)));

		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB_KEY, FabricItemGroup.builder()
				.title(Component.translatable("itemGroup.projecthero.space"))
				.icon(() -> new ItemStack(SPACE_HELMET))
				.displayItems((params, output) -> {
					// the gear first, then the materials, then the blocks by place
					List<Item> gear = List.of(SPACE_HELMET, com.projecthero.mod.space.suit.SpaceSuit.CHESTPLATE, com.projecthero.mod.space.suit.SpaceSuit.LEGGINGS,
							com.projecthero.mod.space.suit.SpaceSuit.BOOTS, OXYGEN_TANK, com.projecthero.mod.space.filler.OxygenFiller.ITEM);
					gear.forEach(output::accept);
					for (Item i : ALL) {
						if (!gear.contains(i) && !(i instanceof BlockItem)) {
							output.accept(i);
						}
					}
					for (Item i : ALL) {
						if (!gear.contains(i) && i instanceof BlockItem) {
							output.accept(i);
						}
					}
				})
				.build());
	}

	private static <T extends Item> T register(String path, T item) {
		T i = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(path), item);
		ALL.add(i);
		return i;
	}
}
