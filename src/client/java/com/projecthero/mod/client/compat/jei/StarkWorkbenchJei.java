package com.projecthero.mod.client.compat.jei;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.projecthero.mod.client.gui.StarkWorkbenchScreen;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.fabricator.FabricationPlan;
import com.projecthero.mod.ironman.fabricator.PartBook;
import com.projecthero.mod.ironman.fabricator.StarkFabricatorMenu;
import com.projecthero.mod.ironman.fabricator.StarkWorkbench;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.ui.IronManUiLayout;
import com.projecthero.mod.ironman.ui.IronManUiLayout.Rect;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusFactory;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IRecipesGui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/** v0.18.11: JEI inside the Stark Workbench screen. */
final class StarkWorkbenchJei {
	private StarkWorkbenchJei() {
	}

	/** The "+" on a raw-material page: shows that piece in the Workbench and presses its Fill (a part of the materials is fine). */
	static final class Transfer implements IRecipeTransferHandler<StarkFabricatorMenu, StarkRawCategory.Raw> {
		private final IRecipeTransferHandlerHelper helper;

		Transfer(IRecipeTransferHandlerHelper helper) {
			this.helper = helper;
		}

		@Override
		public Class<? extends StarkFabricatorMenu> getContainerClass() {
			return StarkFabricatorMenu.class;
		}

		@Override
		public Optional<MenuType<StarkFabricatorMenu>> getMenuType() {
			return Optional.of(IronManBlocks.STARK_FABRICATOR_MENU);
		}

		@Override
		public RecipeType<StarkRawCategory.Raw> getRecipeType() {
			return ProjectHeroJeiPlugin.FABRICATOR_RAW;
		}

		@Override
		public IRecipeTransferError transferRecipe(StarkFabricatorMenu menu, StarkRawCategory.Raw recipe, IRecipeSlotsView slots, Player player,
				boolean maxTransfer, boolean doTransfer) {
			if (StarkWorkbench.status(StarkWorkbench.state(player), recipe.suit()) == StarkWorkbench.Status.LOCKED) {
				return helper.createUserErrorWithTooltip(Component.translatable("screen.projecthero.stark_workbench.main.locked"));
			}
			var machine = menu.machine();
			if (machine == null) {
				return helper.createInternalError();
			}
			PartBook book = PartBook.of(player.level());
			FabricationPlan plan = StarkWorkbench.plan(book, machine, player.getInventory(), recipe.suit(), recipe.piece());
			var supply = StarkWorkbench.supply(book, machine, player.getInventory());
			if (plan.used().isEmpty() && plan.raw().keySet().stream().allMatch(item -> supply.applyAsInt(item) == 0)) {
				return helper.createUserErrorWithTooltip(Component.translatable("jei.projecthero.stark_workbench_raw.nothing"));
			}
			var mode = Minecraft.getInstance().gameMode;
			if (doTransfer && mode != null) {
				menu.want(recipe.suit(), recipe.piece());
				mode.handleInventoryButtonClick(menu.containerId, StarkWorkbench.fillButtonId(IronManItems.MARK_ORDER.indexOf(recipe.suit()), recipe.piece()));
			}
			return null;
		}
	}

	static final class Areas implements IGuiContainerHandler<StarkWorkbenchScreen> {
		@Override
		public Collection<IGuiClickableArea> getGuiClickableAreas(StarkWorkbenchScreen screen, double mouseX, double mouseY) {
			ItemStack goal = screen.goalStack();
			if (goal.isEmpty() || screen.covered()) {
				return List.of();
			}
			Rect r = IronManUiLayout.fabGoal();
			Rect2i area = new Rect2i(r.x(), r.y(), r.w(), r.h());
			return List.of(new IGuiClickableArea() {
				@Override
				public Rect2i getArea() {
					return area;
				}

				@Override
				public boolean isTooltipEnabled() {
					return false; // the screen shows its own
				}

				@Override
				public void onClick(IFocusFactory focuses, IRecipesGui recipes) {
					recipes.show(focuses.createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, goal));
				}
			});
		}

		@Override
		public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(IClickableIngredientFactory builder, StarkWorkbenchScreen screen,
				double mouseX, double mouseY) {
			Map.Entry<ItemStack, Rect> at = screen.ingredientAt(mouseX, mouseY);
			return at == null ? Optional.empty()
					: builder.createBuilder(at.getKey()).buildWithArea(at.getValue().x(), at.getValue().y(), at.getValue().w(), at.getValue().h());
		}
	}
}
