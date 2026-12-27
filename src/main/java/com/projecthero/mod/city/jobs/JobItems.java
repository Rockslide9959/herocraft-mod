package com.projecthero.mod.city.jobs;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/** v0.18.11 City v2 part 5: the work tools, the gear every rank unlocks, and what a good shift pays on top. */
public final class JobItems {
	public static final Item FIRE_EXTINGUISHER = tool(JobToolItem.Kind.FIRE_EXTINGUISHER);
	public static final Item BUILDERS_TROWEL = tool(JobToolItem.Kind.BUILDERS_TROWEL);
	public static final Item FIRST_AID_KIT = tool(JobToolItem.Kind.FIRST_AID_KIT);
	public static final Item MAGNIFYING_GLASS = tool(JobToolItem.Kind.MAGNIFYING_GLASS);
	public static final Item PARCEL = tool(JobToolItem.Kind.PARCEL);

	/** Something the board sells to those of a rank. The first one is a present on the day they get there. */
	public record Gear(CityJob job, int rank, int cost, ItemStack stack) {
	}

	private JobItems() {
	}

	static void initialize() {
	}

	private static Item tool(JobToolItem.Kind kind) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(kind.id())), new JobToolItem(kind, new Item.Properties().stacksTo(1)));
	}

	/** What somebody in this job works with, or null. */
	public static Item toolOf(CityJob job) {
		return switch (job) {
			case FIREFIGHTER -> FIRE_EXTINGUISHER;
			case BUILDER -> BUILDERS_TROWEL;
			case PARAMEDIC -> FIRST_AID_KIT;
			case DETECTIVE -> MAGNIFYING_GLASS;
			default -> null;
		};
	}

	private static Item ours(String id) {
		return BuiltInRegistries.ITEM.get(ProjectHeroMod.id(id));
	}

	private static ItemStack named(ItemStack s, String key) {
		s.set(DataComponents.ITEM_NAME, Component.translatable("item.projecthero.job_gear." + key));
		return s;
	}

	private static ItemStack dyed(Item item, int colour, String key) {
		ItemStack s = named(new ItemStack(item), key);
		s.set(DataComponents.DYED_COLOR, new DyedItemColor(colour, false));
		return s;
	}

	private static ItemStack brew(Item item, int count, Holder<Potion> potion) {
		ItemStack s = PotionContents.createItemStack(item, potion);
		s.setCount(count);
		return s;
	}

	@SafeVarargs
	private static ItemStack enchanted(HolderLookup.Provider reg, ItemStack s, Object... keysAndLevels) {
		var all = reg.lookupOrThrow(Registries.ENCHANTMENT);
		for (int i = 0; i < keysAndLevels.length; i += 2) {
			@SuppressWarnings("unchecked")
			ResourceKey<Enchantment> k = (ResourceKey<Enchantment>) keysAndLevels[i];
			s.enchant(all.getOrThrow(k), (Integer) keysAndLevels[i + 1]);
		}
		return s;
	}

	private static ItemStack plus(ItemStack s, Holder<Attribute> attribute, double by, AttributeModifier.Operation how, EquipmentSlotGroup slot) {
		var now = s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY);
		if (now.modifiers().isEmpty()) {
			now = s.getItem().getDefaultAttributeModifiers();
		}
		ResourceLocation id = ProjectHeroMod.id("job_gear/" + BuiltInRegistries.ATTRIBUTE.getKey(attribute.value()).getPath() + "/" + slot.getSerializedName());
		s.set(DataComponents.ATTRIBUTE_MODIFIERS, now.withModifierAdded(attribute, new AttributeModifier(id, by, how), slot));
		return s;
	}

	private static final AttributeModifier.Operation MORE = AttributeModifier.Operation.ADD_MULTIPLIED_BASE, ADD = AttributeModifier.Operation.ADD_VALUE;

	/** The gear of ranks 2 to 5 of a job. */
	public static List<Gear> gear(HolderLookup.Provider reg, CityJob job) {
		return switch (job) {
			case POLICE -> List.of(
					new Gear(job, 1, 6, new ItemStack(ours("power_cuffs"), 2)),
					new Gear(job, 2, 12, enchanted(reg, named(new ItemStack(Items.SHIELD), "riot_shield"), Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1)),
					new Gear(job, 3, 16, new ItemStack(ours("police_scanner"))),
					new Gear(job, 4, 40, enchanted(reg, plus(named(new ItemStack(Items.DIAMOND_CHESTPLATE), "captains_vest"), Attributes.KNOCKBACK_RESISTANCE, 0.2, ADD, EquipmentSlotGroup.CHEST),
							Enchantments.PROJECTILE_PROTECTION, 4, Enchantments.UNBREAKING, 3)));
			case FIREFIGHTER -> List.of(
					new Gear(job, 1, 10, enchanted(reg, plus(dyed(Items.LEATHER_CHESTPLATE, 0xD9A520, "fire_coat"), Attributes.ARMOR, 3, ADD, EquipmentSlotGroup.CHEST), Enchantments.FIRE_PROTECTION, 4,
							Enchantments.UNBREAKING, 3)),
					new Gear(job, 2, 14, enchanted(reg, named(new ItemStack(Items.IRON_AXE), "fire_axe"), Enchantments.EFFICIENCY, 4, Enchantments.UNBREAKING, 3)),
					new Gear(job, 3, 12, brew(Items.POTION, 1, Potions.LONG_FIRE_RESISTANCE)),
					new Gear(job, 4, 40, enchanted(reg, named(new ItemStack(Items.DIAMOND_HELMET), "chiefs_helmet"), Enchantments.FIRE_PROTECTION, 4, Enchantments.RESPIRATION, 3, Enchantments.UNBREAKING, 3)));
			case BUILDER -> List.of(
					new Gear(job, 1, 6, enchanted(reg, plus(dyed(Items.LEATHER_HELMET, 0xF2C81E, "hard_hat"), Attributes.ARMOR, 2, ADD, EquipmentSlotGroup.HEAD), Enchantments.PROTECTION, 2,
							Enchantments.UNBREAKING, 3)),
					new Gear(job, 2, 24, enchanted(reg, named(new ItemStack(Items.DIAMOND_PICKAXE), "foremans_pickaxe"), Enchantments.EFFICIENCY, 4, Enchantments.UNBREAKING, 3)),
					new Gear(job, 3, 24, enchanted(reg, plus(dyed(Items.LEATHER_BOOTS, 0xB8782A, "site_boots"), Attributes.BLOCK_INTERACTION_RANGE, 2, ADD, EquipmentSlotGroup.FEET),
							Enchantments.FEATHER_FALLING, 4, Enchantments.UNBREAKING, 3)),
					new Gear(job, 4, 56, enchanted(reg, named(new ItemStack(Items.NETHERITE_PICKAXE), "master_pickaxe"), Enchantments.EFFICIENCY, 5, Enchantments.SILK_TOUCH, 1, Enchantments.UNBREAKING, 3)));
			case COURIER -> List.of(
					new Gear(job, 1, 10, enchanted(reg, plus(dyed(Items.LEATHER_BOOTS, 0xC23B2E, "courier_shoes"), Attributes.MOVEMENT_SPEED, 0.1, MORE, EquipmentSlotGroup.FEET), Enchantments.UNBREAKING, 3)),
					new Gear(job, 2, 16, new ItemStack(ours("grapple_line"))),
					new Gear(job, 3, 12, new ItemStack(Items.ENDER_PEARL, 8)),
					new Gear(job, 4, 48, enchanted(reg, plus(plus(dyed(Items.LEATHER_BOOTS, 0xE8C33A, "postmasters_shoes"), Attributes.MOVEMENT_SPEED, 0.25, MORE, EquipmentSlotGroup.FEET), Attributes.STEP_HEIGHT,
							0.5, ADD, EquipmentSlotGroup.FEET), Enchantments.FEATHER_FALLING, 4, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1)));
			case PARAMEDIC -> List.of(
					new Gear(job, 1, 8, new ItemStack(ours("med_kit"), 2)),
					new Gear(job, 2, 10, brew(Items.SPLASH_POTION, 1, Potions.STRONG_HEALING)),
					new Gear(job, 3, 16, new ItemStack(Items.GOLDEN_APPLE, 2)),
					new Gear(job, 4, 48, new ItemStack(Items.TOTEM_OF_UNDYING)));
			case DETECTIVE -> List.of(
					new Gear(job, 1, 8, named(new ItemStack(Items.SPYGLASS), "detectives_spyglass")),
					new Gear(job, 2, 10, brew(Items.POTION, 1, Potions.LONG_NIGHT_VISION)),
					new Gear(job, 3, 16, brew(Items.POTION, 1, Potions.LONG_INVISIBILITY)),
					new Gear(job, 4, 40, enchanted(reg, plus(plus(dyed(Items.LEATHER_CHESTPLATE, 0x8A6A44, "detectives_coat"), Attributes.ARMOR, 5, ADD, EquipmentSlotGroup.CHEST), Attributes.SNEAKING_SPEED, 0.4, ADD,
							EquipmentSlotGroup.CHEST), Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3)));
			case BOUNTY_HUNTER -> List.of(
					new Gear(job, 1, 10, new ItemStack(ours("cooldown_stim"), 2)),
					new Gear(job, 2, 20, enchanted(reg, named(new ItemStack(Items.CROSSBOW), "hunters_crossbow"), Enchantments.QUICK_CHARGE, 3, Enchantments.MULTISHOT, 1, Enchantments.UNBREAKING, 3)),
					new Gear(job, 3, 24, new ItemStack(ours("vibranium_shard"), 2)),
					new Gear(job, 4, 64, new ItemStack(Items.NETHERITE_INGOT)));
		};
	}

	/** On top of the pay at the end of a shift, for every three tasks. */
	static List<ItemStack> crate(CityJob job) {
		return switch (job) {
			case POLICE -> List.of(new ItemStack(Items.IRON_INGOT, 5), new ItemStack(Items.ARROW, 12));
			case FIREFIGHTER -> List.of(new ItemStack(Items.COAL, 12), new ItemStack(Items.COPPER_INGOT, 10));
			case BUILDER -> List.of(new ItemStack(Items.BRICKS, 32), new ItemStack(Items.STONE_BRICKS, 32), new ItemStack(Items.IRON_INGOT, 3));
			case COURIER -> List.of(new ItemStack(Items.LEATHER, 4), new ItemStack(Items.PAPER, 8), new ItemStack(Items.GOLD_INGOT, 3));
			case PARAMEDIC -> List.of(new ItemStack(Items.GLISTERING_MELON_SLICE, 3), new ItemStack(Items.HONEY_BOTTLE, 2), new ItemStack(Items.GOLDEN_CARROT, 4));
			case DETECTIVE -> List.of(new ItemStack(Items.BOOK, 3), new ItemStack(Items.LAPIS_LAZULI, 10), new ItemStack(Items.EXPERIENCE_BOTTLE, 4));
			case BOUNTY_HUNTER -> List.of(new ItemStack(Items.DIAMOND, 1), new ItemStack(Items.GOLD_INGOT, 6));
		};
	}
}
