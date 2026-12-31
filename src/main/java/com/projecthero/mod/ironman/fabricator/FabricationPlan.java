package com.projecthero.mod.ironman.fabricator;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

import net.minecraft.world.item.Item;

/**
 * v0.18.11: what the Stark Workbench has to do to get from the materials it holds to one or more finished pieces -- which
 * parts to make, how many runs of each, in which order, and which raw materials that takes.
 *
 * <p>Finished parts in {@code stock} are used first and only what is missing is made. Everybody who needs a part is added up
 * before its runs are counted (the parts are worked through from the finished piece downwards), so a run that makes 3 or 6
 * at once is shared between all of them: this is the fewest runs there can be, never more than somebody crafting the same
 * thing by hand and keeping their leftovers. What a last run makes too much is left over for the next piece.
 *
 * <p>Pure: the same answer for the screen (client), the machine (server) and the tests. A recipe loop (only a datapack could
 * make one) is cut by treating the part that closes it as a raw material.
 */
public final class FabricationPlan {
	/**
	 * Make {@code recipe} {@code runs} times, in {@code ticks}; {@code build} = it is one of the finished pieces asked for, not
	 * a part. In {@link #steps()} the ticks are the usual ones, in {@link #line} what the step gets of its suit piece's time.
	 */
	public record Step(FabricationRecipe recipe, int runs, boolean build, int ticks) {
		public Item item() {
			return recipe.result().getItem();
		}

		public int makes() {
			return recipe.result().getCount() * runs;
		}
	}

	private final List<Step> steps = new ArrayList<>();
	private final Map<Item, Integer> raw = new LinkedHashMap<>();
	private final Map<Item, Integer> used = new LinkedHashMap<>();

	private FabricationPlan() {
	}

	/**
	 * How long one step of part-making usually takes (ticks): exactly that for a part on its own, while a suit piece spreads its
	 * {@link SuitBuildTimes} over its steps in these proportions. The recipes' own times would add up to minutes, so they only shade it:
	 * about 0.8 s for a bundle of wiring, 1.4 s for a reactor, a little more for a big batch.
	 */
	public static int partTicks(FabricationRecipe recipe, int runs) {
		int weight = Math.max(20, Math.min(160, recipe.timeTicks()));
		return Math.round(14 + weight * 14f / 160f) + Math.min(6, Math.max(0, runs - 1));
	}

	/** The plan for building all of {@code targets} from {@code stock} (how many of an item there are). */
	public static FabricationPlan of(PartBook book, Collection<FabricationRecipe> targets, ToIntFunction<Item> stock) {
		FabricationPlan plan = new FabricationPlan();
		Map<Item, Integer> need = new LinkedHashMap<>();
		for (FabricationRecipe target : targets) {
			for (FabricationRecipe.Input in : target.inputs()) {
				need.merge(in.item(), in.count(), Integer::sum);
			}
		}
		// every part that can turn up, each after everything it is made of
		List<Item> order = new ArrayList<>();
		Set<Item> cut = new HashSet<>();
		Set<Item> done = new HashSet<>();
		for (Item item : need.keySet()) {
			visit(book, item, order, done, new HashSet<>(), cut);
		}
		// from the finished piece down: by the time a part's turn comes, everybody who wants some has asked
		List<Step> down = new ArrayList<>();
		for (int i = order.size() - 1; i >= 0; i--) {
			Item item = order.get(i);
			int wanted = need.getOrDefault(item, 0);
			int fromStock = Math.min(wanted, Math.max(0, stock.applyAsInt(item)));
			if (fromStock > 0) {
				plan.used.put(item, fromStock);
			}
			int make = wanted - fromStock;
			if (make <= 0) {
				continue;
			}
			FabricationRecipe recipe = book.part(item);
			int runs = (make + recipe.result().getCount() - 1) / recipe.result().getCount();
			down.add(new Step(recipe, runs, false, partTicks(recipe, runs)));
			for (FabricationRecipe.Input in : recipe.inputs()) {
				need.merge(in.item(), in.count() * runs, Integer::sum);
			}
		}
		for (int i = down.size() - 1; i >= 0; i--) {
			plan.steps.add(down.get(i));
		}
		Set<Item> parts = new HashSet<>(order);
		need.forEach((item, n) -> {
			if (!parts.contains(item) && n > 0) {
				plan.raw.put(item, n);
			}
		});
		return plan;
	}

	private static void visit(PartBook book, Item item, List<Item> order, Set<Item> done, Set<Item> path, Set<Item> cut) {
		FabricationRecipe recipe = book.part(item);
		if (recipe == null || cut.contains(item) || done.contains(item)) {
			return;
		}
		for (FabricationRecipe.Input in : recipe.inputs()) {
			if (in.item() == item || path.contains(in.item())) {
				cut.add(item); // making it would need itself: it has to be put in
				return;
			}
		}
		path.add(item);
		for (FabricationRecipe.Input in : recipe.inputs()) {
			visit(book, in.item(), order, done, path, cut);
		}
		path.remove(item);
		done.add(item);
		order.add(item);
	}

	/** The parts to make, in an order that always works. */
	public List<Step> steps() {
		return steps;
	}

	/** Raw material -> how many the whole plan takes. */
	public Map<Item, Integer> raw() {
		return raw;
	}

	/** Finished part -> how many of the ones already there the plan uses up. */
	public Map<Item, Integer> used() {
		return used;
	}

	/** Raw material -> how many more are needed than {@code stock} holds (empty = it can all be made). */
	public Map<Item, Integer> missing(ToIntFunction<Item> stock) {
		Map<Item, Integer> out = new LinkedHashMap<>();
		raw.forEach((item, n) -> {
			int short0 = n - stock.applyAsInt(item);
			if (short0 > 0) {
				out.put(item, short0);
			}
		});
		return out;
	}

	/** How long it takes to build {@code targets} one after another starting with the parts in {@code stock} (ticks). */
	public static int ticks(PartBook book, List<FabricationRecipe> targets, ToIntFunction<Item> stock) {
		return line(book, targets, stock).stream().mapToInt(Step::ticks).sum();
	}

	/**
	 * Everything the machine does to build {@code targets} one after another, in order: the parts of the first piece, that
	 * piece, the parts of the second... each piece handing its leftovers to the next. A suit piece's steps add up to its
	 * {@link SuitBuildTimes}, whatever was in stock.
	 */
	public static List<Step> line(PartBook book, List<FabricationRecipe> targets, ToIntFunction<Item> stock) {
		List<Step> out = new ArrayList<>();
		Map<Item, Integer> shelf = new HashMap<>();
		ToIntFunction<Item> view = item -> shelf.computeIfAbsent(item, stock::applyAsInt);
		for (FabricationRecipe target : targets) {
			List<Step> parts = of(book, List.of(target), view).steps();
			int left = SuitBuildTimes.pieceTicks(target);
			boolean timed = left > 0;
			int rest = target.timeTicks() + parts.stream().mapToInt(Step::ticks).sum();
			for (Step step : parts) {
				rest -= step.ticks();
				int ticks = timed ? SuitBuildTimes.next(left, step.ticks(), rest) : step.ticks();
				left -= ticks;
				out.add(new Step(step.recipe(), step.runs(), false, ticks));
				for (FabricationRecipe.Input in : step.recipe().inputs()) {
					shelf.put(in.item(), view.applyAsInt(in.item()) - in.count() * step.runs());
				}
				shelf.put(step.item(), view.applyAsInt(step.item()) + step.makes());
			}
			for (FabricationRecipe.Input in : target.inputs()) {
				shelf.put(in.item(), view.applyAsInt(in.item()) - in.count());
			}
			out.add(new Step(target, 1, true, timed ? Math.max(1, left) : target.timeTicks()));
		}
		return out;
	}
}
