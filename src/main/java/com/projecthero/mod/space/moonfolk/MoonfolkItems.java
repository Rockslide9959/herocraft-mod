package com.projecthero.mod.space.moonfolk;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceItems;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

/**
 * v0.18.2: what the Moonfolk make.
 *
 * <pre>
 *   moonglow_cap      food, 2 hunger, 20 s of Moonstep
 *   moon_bun          food, 6 hunger, 90 s
 *   moonglow_stew     food, 9 hunger, 5 min
 *   moonsteel_sword   7 damage, 1.6 speed (a diamond sword's numbers)
 *   moonsteel_spear   6 damage, 1.4 speed, 1 block more reach
 *   crescent_axe      9 damage, 1.0 speed (a diamond axe's numbers)
 *   bone_horn         the Elder's: wakes what sleeps at the bottom of the Maw
 * </pre>
 * Moonsteel sits at diamond (1500 uses), under Star Alloy and Vibranium, and is mended with Helium-3 Crystals.
 */
public final class MoonfolkItems {
	public static final Tier MOONSTEEL = new Tier() {
		@Override
		public int getUses() {
			return 1500;
		}

		@Override
		public float getSpeed() {
			return 8.0f;
		}

		@Override
		public float getAttackDamageBonus() {
			return 3.0f;
		}

		@Override
		public TagKey<Block> getIncorrectBlocksForDrops() {
			return BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
		}

		@Override
		public int getEnchantmentValue() {
			return 14;
		}

		@Override
		public Ingredient getRepairIngredient() {
			return Ingredient.of(SpaceItems.HELIUM3_CRYSTAL);
		}
	};

	public static Holder<MobEffect> MOONSTEP;
	public static Item MOONGLOW_CAP, MOON_BUN, MOONGLOW_STEW, MOONSTEEL_SWORD, MOONSTEEL_SPEAR, CRESCENT_AXE, BONE_HORN, MOONFOLK_EGG;

	private MoonfolkItems() {
	}

	public static void initialize() {
		MOONSTEP = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ProjectHeroMod.id("moonstep"), new MoonstepEffect());
		MOONGLOW_CAP = register("moonglow_cap", new Food(food(2, 0.3f, 20).fast().build(), "moonglow_cap", false));
		MOON_BUN = register("moon_bun", new Food(food(6, 0.6f, 90).build(), "moon_bun", false));
		MOONGLOW_STEW = register("moonglow_stew", new Food(food(9, 0.8f, 300).build(), "moonglow_stew", true));
		Tier t = MOONSTEEL;
		MOONSTEEL_SWORD = register("moonsteel_sword", new SwordItem(t, weapon().attributes(SwordItem.createAttributes(t, 3, -2.4f))));
		MOONSTEEL_SPEAR = register("moonsteel_spear", new SwordItem(t, weapon().attributes(SwordItem.createAttributes(t, 2, -2.6f)
				.withModifierAdded(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(ProjectHeroMod.id("moonsteel_spear_reach"), 1.0,
						AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND))));
		CRESCENT_AXE = register("crescent_axe", new AxeItem(t, weapon().attributes(DiggerItem.createAttributes(t, 5.0f, -3.0f))));
		BONE_HORN = register("bone_horn", new BoneHornItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant()));
		MOONFOLK_EGG = register("moonfolk_spawn_egg", new SpawnEggItem(MoonfolkMod.MOONFOLK, 0xD9DDE8, 0x3B3F7A, new Item.Properties()));
	}

	private static Item.Properties weapon() {
		return new Item.Properties().rarity(Rarity.UNCOMMON);
	}

	private static FoodProperties.Builder food(int hunger, float sat, int seconds) {
		return new FoodProperties.Builder().nutrition(hunger).saturationModifier(sat).alwaysEdible().effect(new MobEffectInstance(MOONSTEP, seconds * 20), 1f);
	}

	private static Item register(String path, Item item) {
		Item i = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(path), item);
		SpaceItems.ALL.add(i);
		return i;
	}

	/** Moon food (its tooltip says what it does). */
	private static final class Food extends Item {
		private final String id;

		Food(FoodProperties food, String id, boolean bowl) {
			super(bowl ? new Properties().food(new FoodProperties(food.nutrition(), food.saturation(), food.canAlwaysEat(), food.eatSeconds(),
					java.util.Optional.of(new ItemStack(Items.BOWL)), food.effects())).stacksTo(16) : new Properties().food(food));
			this.id = id;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
			lines.add(Component.translatable("item.projecthero." + id + ".desc").withStyle(ChatFormatting.GRAY));
		}
	}
}
