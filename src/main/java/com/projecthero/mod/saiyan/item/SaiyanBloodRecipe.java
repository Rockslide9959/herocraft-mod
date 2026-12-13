package com.projecthero.mod.saiyan.item;

import java.util.List;
import java.util.Map;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.Level;

/**
 * v0.18.7 (user: "make the saiyan blood recipe golden apple in middle and then around it in any order should be blaze powder, 2 gold,
 * 1 diamond, ghast tear and a bottle"): a Golden Apple in the CENTRE of the crafting table, and round it, in any of the other eight
 * slots and any arrangement, exactly 1 Blaze Powder, 2 Gold Ingots, 1 Diamond, 1 Ghast Tear and 1 Glass Bottle (two slots stay empty).
 * Replaces the v0.17.3 shaped grid (I A I / P B P / . D .).
 *
 * <p>No JSON recipe can say "the centre is fixed, the rest in any order", so this is its own recipe type
 * ({@code projecthero:saiyan_blood}). It is a {@link ShapedRecipe} underneath, built from one example layout ({@link #EXAMPLE}):
 * that is what the recipe book shows and fills in, and what JEI's crafting page draws (plus an info note that the ring can be in
 * any order); {@link #matches} is the real rule. With seven items in nine slots no whole row or column is ever empty, so the
 * game's trimmed crafting input is always the full 3x3 and slot 4 is always the centre.
 */
public class SaiyanBloodRecipe extends ShapedRecipe {
	public static RecipeSerializer<SaiyanBloodRecipe> SERIALIZER;

	/** The example layout: gold, blaze powder, gold / ghast tear, apple, bottle / -, diamond, -. */
	public static final List<String> EXAMPLE = List.of("IPI", "TAB", " D ");

	public SaiyanBloodRecipe(CraftingBookCategory category) {
		super("", category, ShapedRecipePattern.of(Map.of('I', Ingredient.of(Items.GOLD_INGOT), 'P', Ingredient.of(Items.BLAZE_POWDER), 'T',
				Ingredient.of(Items.GHAST_TEAR), 'A', Ingredient.of(Items.GOLDEN_APPLE), 'B', Ingredient.of(Items.GLASS_BOTTLE), 'D',
				Ingredient.of(Items.DIAMOND)), EXAMPLE), new ItemStack(SaiyanItems.SAIYAN_BLOOD), true);
	}

	/** Ring ingredient kinds: blaze powder, gold ingot, diamond, ghast tear, glass bottle, and how many of each. */
	private static final int[] NEED = { 1, 2, 1, 1, 1 };

	private static int kind(ItemStack s) {
		if (s.is(Items.BLAZE_POWDER)) {
			return 0;
		}
		if (s.is(Items.GOLD_INGOT)) {
			return 1;
		}
		if (s.is(Items.DIAMOND)) {
			return 2;
		}
		if (s.is(Items.GHAST_TEAR)) {
			return 3;
		}
		return s.is(Items.GLASS_BOTTLE) ? 4 : -1;
	}

	/**
	 * The rule on a full 3x3 grid read row by row ({@code items} of 9, empty stacks for empty slots). Public for the tests. One item a
	 * slot: a stack of two gold in one slot is still one ingot used, so it counts once.
	 */
	public static boolean matchesGrid(List<ItemStack> items) {
		if (items.size() != 9 || !items.get(4).is(Items.GOLDEN_APPLE)) {
			return false;
		}
		int[] got = new int[NEED.length];
		for (int i = 0; i < 9; i++) {
			if (i == 4 || items.get(i).isEmpty()) {
				continue;
			}
			int k = kind(items.get(i));
			if (k < 0) {
				return false;
			}
			got[k]++;
		}
		return java.util.Arrays.equals(got, NEED);
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return input.width() == 3 && input.height() == 3 && matchesGrid(input.items());
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return SERIALIZER;
	}

	/** {@code {"type": "projecthero:saiyan_blood", "category": "misc"}}: everything else is fixed. */
	public static final class Serializer implements RecipeSerializer<SaiyanBloodRecipe> {
		private static final MapCodec<SaiyanBloodRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
				CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(ShapedRecipe::category))
				.apply(i, SaiyanBloodRecipe::new));
		private static final StreamCodec<RegistryFriendlyByteBuf, SaiyanBloodRecipe> STREAM = StreamCodec.of(
				(buf, r) -> buf.writeEnum(r.category()), buf -> new SaiyanBloodRecipe(buf.readEnum(CraftingBookCategory.class)));

		@Override
		public MapCodec<SaiyanBloodRecipe> codec() {
			return CODEC;
		}

		@Override
		public StreamCodec<RegistryFriendlyByteBuf, SaiyanBloodRecipe> streamCodec() {
			return STREAM;
		}
	}

}
