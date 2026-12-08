package com.projecthero.mod.mutant;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * v0.18.2 the Dormant X-Gene: one drinkable Potion of Regeneration, one of Strength (long and strong versions count), a Fermented
 * Spider Eye, a plain Golden Apple and a Glass Bottle, in any slots. A special recipe because only the {@code potion_contents}
 * component tells potions apart (like {@code SuperSoldierSerumRecipe}).
 */
public class XGeneRecipe extends CustomRecipe {
	public static RecipeSerializer<XGeneRecipe> SERIALIZER;

	private static final List<Holder<Potion>> REGENERATION = List.of(Potions.REGENERATION, Potions.LONG_REGENERATION, Potions.STRONG_REGENERATION);
	private static final List<Holder<Potion>> STRENGTH = List.of(Potions.STRENGTH, Potions.LONG_STRENGTH, Potions.STRONG_STRENGTH);
	private static final int KINDS = 5;

	public XGeneRecipe(CraftingBookCategory category) {
		super(category);
	}

	private static int kind(ItemStack stack) {
		if (stack.is(Items.FERMENTED_SPIDER_EYE)) {
			return 2;
		}
		if (stack.is(Items.GOLDEN_APPLE)) {
			return 3;
		}
		if (stack.is(Items.GLASS_BOTTLE)) {
			return 4;
		}
		PotionContents contents = stack.is(Items.POTION) ? stack.get(DataComponents.POTION_CONTENTS) : null;
		if (contents == null || contents.potion().isEmpty() || !contents.customEffects().isEmpty()) {
			return -1;
		}
		Potion potion = contents.potion().get().value();
		return REGENERATION.stream().anyMatch(h -> h.value() == potion) ? 0 : STRENGTH.stream().anyMatch(h -> h.value() == potion) ? 1 : -1;
	}

	/** Exactly one of each ingredient and nothing else. */
	public static boolean matchesItems(List<ItemStack> items) {
		List<Integer> seen = new ArrayList<>();
		for (ItemStack stack : items) {
			if (stack.isEmpty()) {
				continue;
			}
			int k = kind(stack);
			if (k < 0 || seen.contains(k)) {
				return false;
			}
			seen.add(k);
		}
		return seen.size() == KINDS;
	}

	/** The ingredient slots JEI shows. */
	public static List<List<ItemStack>> displayIngredients() {
		return List.of(potions(REGENERATION), potions(STRENGTH), List.of(new ItemStack(Items.FERMENTED_SPIDER_EYE)),
				List.of(new ItemStack(Items.GOLDEN_APPLE)), List.of(new ItemStack(Items.GLASS_BOTTLE)));
	}

	private static List<ItemStack> potions(List<Holder<Potion>> kinds) {
		return kinds.stream().map(h -> PotionContents.createItemStack(Items.POTION, h)).toList();
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return matchesItems(input.items());
	}

	@Override
	public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
		return new ItemStack(XGene.DORMANT);
	}

	@Override
	public boolean canCraftInDimensions(int width, int height) {
		return width * height >= KINDS;
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return SERIALIZER;
	}
}
