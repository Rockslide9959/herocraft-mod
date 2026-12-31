package com.projecthero.mod.client.compat.jei;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.fabricator.FabricationPlan;
import com.projecthero.mod.ironman.fabricator.FabricationRecipe;
import com.projecthero.mod.ironman.fabricator.PartBook;
import com.projecthero.mod.ironman.fabricator.SuitBuildTimes;
import com.projecthero.mod.ironman.item.IronManItems;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11: one Iron Man armour piece in JEI as the Stark Workbench builds it: the raw materials you put in, the blueprint
 * beside them, and the finished piece. (The other category lists the parts it is made of.)
 */
final class StarkRawCategory implements IRecipeCategory<StarkRawCategory.Raw> {
	record Raw(String suit, int piece, ItemStack blueprint, List<ItemStack> materials, ItemStack result, int ticks) {
	}

	private static final int COLUMNS = 5;
	private static final int WIDTH = 150;
	private static final int HEIGHT = 92;

	private final IDrawable icon;
	private final IDrawable slot;
	private final IDrawable arrow;

	StarkRawCategory(IGuiHelper gui) {
		this.icon = gui.createDrawableItemStack(new ItemStack(IronManBlocks.STARK_FABRICATOR_ITEM));
		this.slot = gui.getSlotDrawable();
		this.arrow = gui.getRecipeArrow();
	}

	/** Every piece of every suit this install offers, worked out from the world's recipes. */
	static List<Raw> all() {
		List<Raw> out = new ArrayList<>();
		var level = Minecraft.getInstance().level;
		if (level == null) {
			return out;
		}
		PartBook book = PartBook.of(level);
		for (String suit : IronManItems.visibleMarks()) {
			for (int piece = 1; piece <= 4; piece++) {
				FabricationRecipe r = book.piece(suit, piece);
				if (r == null) {
					continue;
				}
				FabricationPlan plan = FabricationPlan.of(book, List.of(r), item -> 0);
				List<ItemStack> materials = new ArrayList<>();
				plan.raw().forEach((item, n) -> materials.add(new ItemStack(item, n)));
				out.add(new Raw(suit, com.projecthero.mod.ironman.fabricator.FabricatorRecipes.oneJob(suit) ? com.projecthero.mod.ironman.fabricator.StarkWorkbench.WHOLE_SUIT : piece, new ItemStack(IronManItems.blueprintFor(suit)), materials, r.result().copy(),
						SuitBuildTimes.shownTicks(r)));
			}
		}
		return out;
	}

	@Override
	public RecipeType<Raw> getRecipeType() {
		return ProjectHeroJeiPlugin.FABRICATOR_RAW;
	}

	@Override
	public Component getTitle() {
		return Component.translatable("jei.projecthero.stark_workbench_raw");
	}

	@Override
	public IDrawable getIcon() {
		return icon;
	}

	@Override
	public int getWidth() {
		return WIDTH;
	}

	@Override
	public int getHeight() {
		return HEIGHT;
	}

	@Override
	public void setRecipe(IRecipeLayoutBuilder builder, Raw recipe, IFocusGroup focuses) {
		for (int i = 0; i < recipe.materials().size(); i++) {
			builder.addSlot(RecipeIngredientRole.INPUT, 1 + (i % COLUMNS) * 18, 1 + (i / COLUMNS) * 18)
					.setBackground(slot, -1, -1).addItemStack(recipe.materials().get(i));
		}
		builder.addSlot(RecipeIngredientRole.CATALYST, 100, 1).setBackground(slot, -1, -1).addItemStack(recipe.blueprint());
		builder.addSlot(RecipeIngredientRole.OUTPUT, 128, 19).setBackground(slot, -1, -1).addItemStack(recipe.result().copy());
	}

	@Override
	public void draw(Raw recipe, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
		arrow.draw(g, 98, 19);
		var font = Minecraft.getInstance().font;
		int y = 60;
		for (var line : font.split(Component.translatable("jei.projecthero.stark_workbench_raw.how", SuitBuildTimes.text(recipe.ticks())), WIDTH)) {
			g.drawString(font, line, 0, y, 0xFF404040, false);
			y += 10;
		}
	}
}
