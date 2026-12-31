package com.projecthero.mod.ironman.fabricator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;

/**
 * v0.18.11 (user: "you just need to put in the cost materials"): every part the Stark Workbench can make by itself while it
 * builds an armour, and how. An item is a <b>raw material</b> exactly when this book has no recipe for it.
 *
 * <p>Nothing here is a copied cost list. A part's ingredients are read from the world's own crafting recipe for it (so a
 * datapack, or a later change to the JSON, is followed on both sides -- the client has the same synced recipes), and from
 * {@link FabricatorRecipes} for the few parts that have no crafting-table recipe. On top of the Stark parts the book knows
 * a handful of plain vanilla ones, so nobody has to press redstone into blocks for the machine: {@link #VANILLA}.
 *
 * <p>Built on demand from the level and never kept in a static field (it would hold the recipe manager of a closed world).
 */
public final class PartBook {
	/** The Stark parts that are made at a crafting table only. */
	public static final List<String> BASIC = List.of("copper_wiring", "metal_plating", "basic_circuit", "mechanical_parts");
	/** Vanilla in-between items the machine makes too: the block forms, and the iron armour inside each Mk I piece. */
	public static final List<String> VANILLA = List.of("redstone_block", "iron_block", "glowstone", "iron_helmet", "iron_chestplate",
			"iron_leggings", "iron_boots");
	/** Build time of a part that has no Workbench recipe of its own (ticks, by the {@link FabricationRecipe} scale). */
	private static final int BASIC_TICKS = 20;
	/** The Mk I's armour step per piece, weighed against its parts (how long it really takes: {@link SuitBuildTimes}). */
	private static final int[] MARK_1_TICKS = { 128, 192, 160, 160 };

	private final Map<Item, FabricationRecipe> parts = new LinkedHashMap<>();
	private final Map<String, FabricationRecipe> markOne = new HashMap<>();

	private PartBook() {
	}

	public static PartBook of(Level level) {
		return of(level.getRecipeManager(), level.registryAccess());
	}

	public static PartBook of(RecipeManager recipes, HolderLookup.Provider registries) {
		PartBook book = new PartBook();
		for (String id : BASIC) {
			book.addPart(fromTable(recipes, registries, ProjectHeroMod.id(id), id, BASIC_TICKS));
		}
		for (FabricationRecipe own : FabricatorRecipes.all()) {
			if (FabricatorRecipes.makesSuit(own) || own.id().equals(FabricatorRecipes.REGROW_ID)) {
				continue;
			}
			FabricationRecipe table = fromTable(recipes, registries, ProjectHeroMod.id(own.id()), own.id(), own.timeTicks());
			book.addPart(table != null && table.result().is(own.result().getItem()) ? table : own);
		}
		for (String id : VANILLA) {
			book.addPart(fromTable(recipes, registries, ResourceLocation.withDefaultNamespace(id), id, BASIC_TICKS));
		}
		for (int piece = 1; piece <= 4; piece++) {
			String id = "iron_man_mark_1_" + StarkWorkbench.pieceType(piece).getName();
			FabricationRecipe r = fromTable(recipes, registries, ProjectHeroMod.id(id), id, MARK_1_TICKS[piece - 1]);
			if (r != null) {
				book.markOne.put(id, r);
			}
		}
		return book;
	}

	private void addPart(FabricationRecipe recipe) {
		if (recipe != null) {
			parts.putIfAbsent(recipe.result().getItem(), recipe);
		}
	}

	/** A crafting-table recipe as a Workbench one (its ingredients added up), or null when there is none / it is a special one. */
	private static FabricationRecipe fromTable(RecipeManager recipes, HolderLookup.Provider registries, ResourceLocation key, String id,
			int ticks) {
		Recipe<?> recipe = recipes.byKey(key).<Recipe<?>>map(RecipeHolder::value).orElse(null);
		if (!(recipe instanceof CraftingRecipe) || recipe.isSpecial()) {
			return null;
		}
		ItemStack result = recipe.getResultItem(registries);
		Map<Item, Integer> counts = new LinkedHashMap<>();
		for (Ingredient ingredient : recipe.getIngredients()) {
			ItemStack[] options = ingredient.getItems();
			if (options.length > 0) {
				counts.merge(options[0].getItem(), 1, Integer::sum);
			}
		}
		if (result.isEmpty() || counts.isEmpty()) {
			return null;
		}
		List<FabricationRecipe.Input> inputs = new ArrayList<>();
		counts.forEach((item, n) -> inputs.add(new FabricationRecipe.Input(item, n)));
		return new FabricationRecipe(id, List.copyOf(inputs), ticks, result.copy(), 0, null);
	}

	/** How the machine makes {@code item}, or null when it is a raw material. */
	public FabricationRecipe part(Item item) {
		return parts.get(item);
	}

	public boolean isPart(Item item) {
		return parts.containsKey(item);
	}

	/** Every part in the book. */
	public Iterable<FabricationRecipe> parts() {
		return parts.values();
	}

	/** The recipe of one armour piece (1 helmet .. 4 boots) of any suit, the Mk I's crafting-table ones included; or null. */
	public FabricationRecipe piece(String suitId, int piece) {
		ArmorItem.Type type = StarkWorkbench.pieceType(piece);
		return suitId == null || type == null ? null : FabricatorRecipes.oneJob(suitId) ? FabricatorRecipes.suitPiece(suitId, piece) : byId("iron_man_" + suitId + "_" + type.getName());
	}

	/** The pieces a choice stands for: 1..4 = that piece, {@link StarkWorkbench#WHOLE_SUIT} = all four in order. */
	public List<FabricationRecipe> choice(String suitId, int choice) {
		List<FabricationRecipe> out = new ArrayList<>(4);
		for (int p = 1; p <= 4; p++) {
			if (choice == p || choice == StarkWorkbench.WHOLE_SUIT || choice > 0 && FabricatorRecipes.oneJob(suitId)) {
				FabricationRecipe r = piece(suitId, p);
				if (r != null) {
					out.add(r);
				}
			}
		}
		return out;
	}

	/** A job's target by its saved id: an armour piece or a part. */
	public FabricationRecipe byId(String id) {
		FabricationRecipe r = markOne.get(id);
		return r != null ? r : FabricatorRecipes.byId(id);
	}
}
