package com.projecthero.mod.kryptonian.item;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/**
 * v0.18.11: a Superman Suit piece and a dye make the same piece of the other suit, with everything on it kept (wear, enchantments,
 * name). JSON type {@code projecthero:superman_suit_dye}, same fields as {@code minecraft:crafting_shapeless}.
 */
public class SupermanSuitDyeRecipe extends ShapelessRecipe {
	public static final RecipeSerializer<SupermanSuitDyeRecipe> SERIALIZER = new Serializer();

	private final ItemStack result;

	public SupermanSuitDyeRecipe(CraftingBookCategory category, ItemStack result, NonNullList<Ingredient> ingredients) {
		super("", category, result, ingredients);
		this.result = result;
	}

	@Override
	public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
		for (ItemStack in : input.items()) {
			if (in.getItem() instanceof SupermanSuitItem) {
				return in.transmuteCopy(result.getItem(), 1);
			}
		}
		return super.assemble(input, registries);
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return SERIALIZER;
	}

	private static final class Serializer implements RecipeSerializer<SupermanSuitDyeRecipe> {
		private static final MapCodec<SupermanSuitDyeRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
				CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(ShapelessRecipe::category),
				ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.result),
				Ingredient.CODEC_NONEMPTY.listOf(1, 9).xmap(l -> NonNullList.of(Ingredient.EMPTY, l.toArray(Ingredient[]::new)), l -> l)
						.fieldOf("ingredients").forGetter(ShapelessRecipe::getIngredients))
				.apply(i, SupermanSuitDyeRecipe::new));

		private static final StreamCodec<RegistryFriendlyByteBuf, SupermanSuitDyeRecipe> STREAM_CODEC = StreamCodec.composite(
				CraftingBookCategory.STREAM_CODEC, ShapelessRecipe::category,
				ItemStack.STREAM_CODEC, r -> r.result,
				Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.collection(NonNullList::createWithCapacity)), ShapelessRecipe::getIngredients,
				SupermanSuitDyeRecipe::new);

		@Override
		public MapCodec<SupermanSuitDyeRecipe> codec() {
			return CODEC;
		}

		@Override
		public StreamCodec<RegistryFriendlyByteBuf, SupermanSuitDyeRecipe> streamCodec() {
			return STREAM_CODEC;
		}
	}
}
