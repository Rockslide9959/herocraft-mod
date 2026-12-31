package com.projecthero.mod.gametest;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.fabricator.FabricationPlan;
import com.projecthero.mod.ironman.fabricator.FabricationRecipe;
import com.projecthero.mod.ironman.fabricator.PartBook;
import com.projecthero.mod.ironman.fabricator.StarkFabricatorBlockEntity;
import com.projecthero.mod.ironman.fabricator.StarkFabricatorMenu;
import com.projecthero.mod.ironman.fabricator.StarkWorkbench;
import com.projecthero.mod.ironman.fabricator.SuitBuildTimes;
import com.projecthero.mod.ironman.fabricator.WorkbenchCredits;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.11 (user: "you just need to put in the cost materials"): the Stark Workbench builds every Iron Man piece straight from
 * raw materials. Every Mark, every piece: exactly the materials a careful player would use by hand go in, the piece comes
 * out, nothing else is used and the leftovers are the ones a player would have. Then the awkward moments: finished parts,
 * leftovers, Cancel, breaking the desk, a reload in the middle, the whole suit, a missing material, a full output, Fill,
 * hoppers and a machine from an older save.
 */
public class StarkWorkbenchRawGameTests implements FabricGameTest {
	private record Bench(GameTestHelper h, StarkFabricatorBlockEntity be, BlockPos abs, ServerPlayer tony, StarkFabricatorMenu menu, PartBook book) {
		void tick(int n) {
			for (int i = 0; i < n; i++) {
				StarkFabricatorBlockEntity.serverTick(h.getLevel(), abs, h.getLevel().getBlockState(abs), be);
			}
		}

		void tray(Map<Item, Integer> items) {
			items.forEach((item, n) -> {
				ItemStack stack = new ItemStack(item);
				for (int left = n; left > 0; left -= stack.getMaxStackSize()) {
					ItemStack s = stack.copyWithCount(Math.min(left, stack.getMaxStackSize()));
					be.insert(s, StarkFabricatorBlockEntity.TRAY);
					h.assertTrue(s.isEmpty(), "the tray has room for " + items);
				}
			});
		}

		void blueprint(String suit) {
			be.setItem(StarkFabricatorBlockEntity.BLUEPRINT_SLOT, new ItemStack(IronManItems.blueprintFor(suit)));
		}

		/** Runs until the job is over or stands still; fails after {@code most} ticks. */
		int work(int most) {
			int n = 0;
			while (be.running() && be.view().waiting().isEmpty()) {
				h.assertTrue(n++ < most, "still working after " + most + " ticks: " + be.view());
				tick(1);
			}
			return n;
		}

		Map<Item, Integer> inside(int[] slots) {
			Map<Item, Integer> out = new HashMap<>();
			for (int s : slots) {
				if (!be.getItem(s).isEmpty()) {
					out.merge(be.getItem(s).getItem(), be.getItem(s).getCount(), Integer::sum);
				}
			}
			return out;
		}
	}

	private static Bench bench(GameTestHelper h, int id) {
		BlockPos rel = new BlockPos(2, 1, 2);
		h.setBlock(rel, IronManBlocks.STARK_FABRICATOR.defaultBlockState());
		BlockPos abs = h.absolutePos(rel);
		ServerPlayer tony = h.makeMockServerPlayerInLevel();
		tony.setGameMode(GameType.SURVIVAL);
		tony.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() - 1.5);
		TonyStark.grant(tony);
		tony.getInventory().clearContent();
		var be = (StarkFabricatorBlockEntity) h.getBlockEntity(rel);
		StarkFabricatorMenu menu = (StarkFabricatorMenu) be.createMenu(id, tony.getInventory(), tony);
		tony.containerMenu = menu;
		return new Bench(h, be, abs, tony, menu, PartBook.of(h.getLevel()));
	}

	/** A player at a crafting table who only makes the next thing when it is needed and keeps the leftovers. */
	private static void byHand(PartBook book, Item item, int count, Map<Item, Integer> bag, Map<Item, Integer> raw) {
		FabricationRecipe r = book.part(item);
		if (r == null) {
			raw.merge(item, count, Integer::sum);
			return;
		}
		while (bag.getOrDefault(item, 0) < count) {
			for (FabricationRecipe.Input in : r.inputs()) {
				byHand(book, in.item(), in.count(), bag, raw);
			}
			bag.merge(item, r.result().getCount(), Integer::sum);
		}
		bag.merge(item, -count, Integer::sum);
	}

	private static Map<Item, Integer> handCost(PartBook book, FabricationRecipe piece, Map<Item, Integer> bag) {
		Map<Item, Integer> raw = new LinkedHashMap<>();
		for (FabricationRecipe.Input in : piece.inputs()) {
			byHand(book, in.item(), in.count(), bag, raw);
		}
		bag.values().removeIf(n -> n == 0);
		return raw;
	}

	private static void everyPiece(GameTestHelper h, int menuId, List<String> suits) {
		Bench b = bench(h, menuId);
		for (String suit : suits) {
			if (com.projecthero.mod.ironman.fabricator.FabricatorRecipes.oneJob(suit)) {
				continue; // the living Mk XVIII: IronManEndoSymGameTests
			}
			b.blueprint(suit);
			for (int piece = 1; piece <= 4; piece++) {
				String what = suit + " piece " + piece;
				FabricationRecipe r = b.book().piece(suit, piece);
				h.assertTrue(r != null, what + " can be built at the Workbench");
				Map<Item, Integer> left = new HashMap<>();
				Map<Item, Integer> cost = handCost(b.book(), r, left);
				for (Item raw : cost.keySet()) {
					h.assertTrue(b.book().part(raw) == null, what + ": " + raw + " is a raw material");
				}
				FabricationPlan plan = FabricationPlan.of(b.book(), List.of(r), i -> 0);
				h.assertTrue(plan.raw().equals(cost), what + ": the shopping list " + plan.raw() + " is what it costs by hand " + cost);
				int time = SuitBuildTimes.pieceTicks(suit, piece);
				b.tray(cost); // (asserts that it fits)
				b.be().setSelectedPiece(piece);
				Component why = b.be().tryStart(b.tony());
				h.assertTrue(why == null, what + " starts from raw materials: " + (why == null ? "" : why.getString()));
				int took = b.work(time + 5);
				h.assertTrue(!b.be().running() && took == time, what + " is finished in its time, " + time + ", took " + took);
				ArmorItem.Type type = StarkWorkbench.pieceType(piece);
				h.assertTrue(b.inside(StarkFabricatorBlockEntity.OUTPUTS).equals(Map.of(IronManItems.armor(suit, type), 1)), what + " comes out, once");
				h.assertTrue(b.inside(StarkFabricatorBlockEntity.TRAY).isEmpty(), what + " used exactly what was put in, left "
						+ b.inside(StarkFabricatorBlockEntity.TRAY));
				h.assertTrue(b.inside(StarkFabricatorBlockEntity.SHELF).equals(left), what + " leaves " + left + ", got "
						+ b.inside(StarkFabricatorBlockEntity.SHELF));
				h.assertTrue(StarkWorkbench.pieceBuilt(StarkWorkbench.state(b.tony()), suit, piece), what + " counts as built");
				for (int s = 0; s < StarkFabricatorBlockEntity.SIZE; s++) {
					if (s != StarkFabricatorBlockEntity.BLUEPRINT_SLOT) {
						b.be().setItem(s, ItemStack.EMPTY);
					}
				}
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void everyEraOnePieceFromRawMaterials(GameTestHelper h) {
		everyPiece(h, 41, IronManItems.MARK_ORDER.subList(0, 5));
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void everyEraTwoPieceFromRawMaterials(GameTestHelper h) {
		everyPiece(h, 42, IronManItems.MARK_ORDER.subList(5, 10));
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void everyEraThreePieceFromRawMaterials(GameTestHelper h) {
		everyPiece(h, 43, IronManItems.MARK_ORDER.subList(10, 15));
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void everyEraFourPieceFromRawMaterials(GameTestHelper h) {
		h.assertTrue(IronManItems.MARK_ORDER.size() == 20, "twenty Marks, all checked by these four tests");
		everyPiece(h, 50, IronManItems.MARK_ORDER.subList(15, 20));
	}

	/** The user's times: minutes for a whole suit by the Mark number players see, and a piece's share of them. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyMarkHasItsBuildTime(GameTestHelper h) {
		int[] minutes = { 2, 2, 2, 2, 2, 3, 3, 3, 3, 10, 5, 5, 5, 5, 15, 6, 6, 6, 6, 20 };
		String[] numbers = { "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII", "XIII", "XIV", "XV", "XVI", "XVII", "XVIII", "XIX", "XX" };
		PartBook book = PartBook.of(h.getLevel());
		h.assertTrue(IronManItems.MARK_ORDER.size() == 20, "twenty Marks");
		for (int i = 0; i < 20; i++) {
			String suit = IronManItems.MARK_ORDER.get(i);
			String shown = Component.translatable("projecthero.ironman.suit." + suit + ".name").getString();
			h.assertTrue(shown.equals(i == 9 ? "HB I" : "Mk " + numbers[i]), suit + " is shown as Mk " + numbers[i] + ", not " + shown);
			int whole = minutes[i] * 60 * 20;
			h.assertTrue(SuitBuildTimes.suitTicks(suit) == whole && whole <= Short.MAX_VALUE, shown + " takes " + minutes[i] + " minutes (and fits the menu's shorts)");
			int sum = 0;
			for (int piece = 1; piece <= (com.projecthero.mod.ironman.fabricator.FabricatorRecipes.oneJob(suit) ? 0 : 4); piece++) {
				FabricationRecipe r = book.piece(suit, piece);
				int time = SuitBuildTimes.pieceTicks(suit, piece);
				h.assertTrue(time == whole * new int[] { 20, 35, 25, 20 }[piece - 1] / 100 && time == SuitBuildTimes.pieceTicks(r), shown + " piece " + piece + ": its share, " + time);
				sum += time;
				// from nothing, with some parts there, with every part there: always the same, and every step gets a turn
				for (int have : new int[] { 0, 1, 999 }) {
					List<FabricationPlan.Step> line = FabricationPlan.line(book, List.of(r), item -> book.isPart(item) ? have : 0);
					h.assertTrue(line.stream().mapToInt(FabricationPlan.Step::ticks).sum() == time, shown + " piece " + piece + " with " + have + " of each part takes as long");
					h.assertTrue(line.stream().allMatch(s -> s.ticks() >= 10), shown + " piece " + piece + ": no step is over in a blink");
				}
			}
			h.assertTrue(sum == whole || com.projecthero.mod.ironman.fabricator.FabricatorRecipes.oneJob(suit), shown + ": the four pieces add up to the suit");
			h.assertTrue(FabricationPlan.ticks(book, book.choice(suit, StarkWorkbench.WHOLE_SUIT), item -> 0) == whole, shown + ": and so does the whole suit's line");
		}
		h.succeed();
	}

	/** A whole suit takes its two minutes to the tick, the time left counts down evenly, and parts in stock don't shorten it. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theMachineKeepsTheTimeWithAndWithoutStock(GameTestHelper h) {
		Bench b = bench(h, 57);
		List<FabricationRecipe> all = b.book().choice("mark_iii", StarkWorkbench.WHOLE_SUIT);
		int whole = SuitBuildTimes.suitTicks("mark_iii");
		b.tray(FabricationPlan.of(b.book(), all, i -> 0).raw());
		b.blueprint("mark_iii");
		b.be().setSelectedPiece(StarkWorkbench.WHOLE_SUIT);
		h.assertTrue(b.be().tryStart(b.tony()) == null, "starts");
		for (int t = 0; t < whole; t++) {
			h.assertTrue(b.be().running() && b.menu().ticksLeft() == whole - t, "after " + t + " ticks " + (whole - t) + " are left, not " + b.menu().ticksLeft());
			b.tick(1);
		}
		h.assertTrue(!b.be().running() && b.inside(StarkFabricatorBlockEntity.OUTPUTS).size() == 4, "done to the tick");
		// a piece whose parts all lie ready: only the armour is left to do, and it takes the piece's whole time
		b.be().clearContent();
		FabricationRecipe helmet = b.book().piece("mark_iii", 1);
		Map<Item, Integer> parts = new HashMap<>();
		helmet.inputs().forEach(in -> parts.merge(in.item(), in.count(), Integer::sum));
		b.tray(parts);
		b.blueprint("mark_iii");
		b.be().setSelectedPiece(1);
		h.assertTrue(b.be().tryStart(b.tony(), true) == null && b.be().view().building(), "straight to the armour");
		h.assertTrue(b.be().maxProgress() == SuitBuildTimes.pieceTicks("mark_iii", 1) && b.menu().ticksLeft() == b.be().maxProgress(), "for the whole piece's time");
		h.succeed();
	}

	/** A world saved in the middle of a job with the old, quick times: the running step ends as it was and nothing is lost. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aJobSavedWithTheOldTimesIsFinished(GameTestHelper h) {
		Bench b = bench(h, 58);
		FabricationRecipe helmet = b.book().piece("mark_iii", 1);
		Map<Item, Integer> left = new HashMap<>();
		b.tray(handCost(b.book(), helmet, left));
		b.blueprint("mark_iii");
		b.be().setSelectedPiece(1);
		h.assertTrue(b.be().tryStart(b.tony()) == null, "starts");
		b.tick(40);
		var registries = h.getLevel().registryAccess();
		CompoundTag saved = b.be().saveWithoutMetadata(registries);
		saved.putInt("Progress", 10);
		saved.putInt("MaxProgress", 22);
		saved.getCompound("Job").remove("PieceDone");
		saved.getCompound("Job").putInt("Total", 300);
		b.be().clearContent();
		b.be().loadWithComponents(saved, registries);
		int most = b.menu().ticksLeft();
		h.assertTrue(most == SuitBuildTimes.pieceTicks("mark_iii", 1) - 10, "what is left is the new time, " + most);
		h.assertTrue(b.work(most + 5) == most && !b.be().running(), "and it is finished in it");
		h.assertTrue(b.inside(StarkFabricatorBlockEntity.OUTPUTS).equals(Map.of(IronManItems.armor("mark_iii", ArmorItem.Type.HELMET), 1))
				&& b.inside(StarkFabricatorBlockEntity.TRAY).isEmpty() && b.inside(StarkFabricatorBlockEntity.SHELF).equals(left), "one helmet, nothing lost");
		h.succeed();
	}

	/** A bench with everything for the Mk III helmet, started by its Tony Stark. */
	private static Bench helmetStarted(GameTestHelper h, int id) {
		Bench b = bench(h, id);
		b.tray(FabricationPlan.of(b.book(), List.of(b.book().piece("mark_iii", 1)), i -> 0).raw());
		b.blueprint("mark_iii");
		b.be().setSelectedPiece(1);
		h.assertTrue(b.be().tryStart(b.tony()) == null, "starts");
		b.tick(30);
		return b;
	}

	private static void reload(Bench b, java.util.function.Consumer<CompoundTag> change) {
		var registries = b.h().getLevel().registryAccess();
		CompoundTag saved = b.be().saveWithoutMetadata(registries);
		change.accept(saved);
		b.be().clearContent();
		b.be().loadWithComponents(saved, registries);
	}

	/** Nobody near, saved and loaded in the middle: it takes as long as ever, and whoever started it has built the piece, not who stands there. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void itGoesOnWithNobodyNearAndCreditsTheStarter(GameTestHelper h) {
		Bench b = helmetStarted(h, 59);
		b.tony().moveTo(b.abs().getX() + 0.5, b.abs().getY(), b.abs().getZ() - 40);
		ServerPlayer pepper = h.makeMockServerPlayerInLevel();
		pepper.moveTo(b.abs().getX() + 0.5, b.abs().getY(), b.abs().getZ() - 1.5);
		TonyStark.grant(pepper);
		b.tick(100);
		reload(b, tag -> { });
		int time = SuitBuildTimes.pieceTicks("mark_iii", 1);
		h.assertTrue(b.menu().ticksLeft() == time - 130, "130 ticks are done, before and after the reload");
		h.assertTrue(b.work(time) == time - 130 && !b.be().running(), "and it ends on time");
		h.assertTrue(StarkWorkbench.pieceBuilt(StarkWorkbench.state(b.tony()), "mark_iii", 1), "the starter has built it, from afar");
		h.assertFalse(StarkWorkbench.pieceBuilt(StarkWorkbench.state(pepper), "mark_iii", 1), "the one standing there has not");
		h.succeed();
	}

	/** The starter is offline: the piece is kept for them, survives a save, and counts (blueprint included) once they join. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void anOfflineStarterGetsTheCreditOnJoining(GameTestHelper h) {
		Bench b = helmetStarted(h, 60);
		java.util.UUID away = java.util.UUID.randomUUID();
		reload(b, tag -> tag.putUUID("Starter", away));
		b.work(2000);
		var server = h.getLevel().getServer();
		h.assertTrue(!b.be().running() && WorkbenchCredits.get(server).owed(away).equals(List.of("mark_iii/helmet")), "kept for them: " + WorkbenchCredits.get(server).owed(away));
		h.assertFalse(StarkWorkbench.pieceBuilt(StarkWorkbench.state(b.tony()), "mark_iii", 1), "nobody else gets it");
		CompoundTag saved = WorkbenchCredits.get(server).save(new CompoundTag(), h.getLevel().registryAccess());
		h.assertTrue(saved.toString().contains("mark_iii/helmet"), "it is saved with the world");
		ServerPlayer back = h.makeMockServerPlayerInLevel();
		TonyStark.grant(back);
		for (int piece = 2; piece <= 4; piece++) {
			TonyStark.recordSuitPiece(back, "mark_iii", StarkWorkbench.pieceType(piece));
		}
		h.assertFalse(StarkWorkbench.unlocked(StarkWorkbench.state(back), "mark_4"), "one piece short of the next suit");
		java.util.UUID own = back.getUUID();
		back.setUUID(away);
		WorkbenchCredits.deliver(back);
		back.setUUID(own);
		h.assertTrue(StarkWorkbench.owned(StarkWorkbench.state(back), "mark_iii") && StarkWorkbench.unlocked(StarkWorkbench.state(back), "mark_4"),
				"the helmet makes the suit whole and unlocks the next one");
		h.assertTrue(WorkbenchCredits.get(server).owed(away).isEmpty(), "handed over once");
		h.succeed();
	}

	/** A job without a name and nobody near: whoever takes the piece out has built it. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aPieceWithoutABuilderIsForWhoeverTakesIt(GameTestHelper h) {
		Bench b = helmetStarted(h, 61);
		reload(b, tag -> tag.remove("Starter"));
		b.tony().moveTo(b.abs().getX() + 0.5, b.abs().getY(), b.abs().getZ() - 40);
		b.work(2000);
		h.assertFalse(StarkWorkbench.pieceBuilt(StarkWorkbench.state(b.tony()), "mark_iii", 1), "nobody yet");
		reload(b, tag -> { });
		b.menu().quickMoveStack(b.tony(), StarkFabricatorMenu.OUTPUT);
		h.assertTrue(StarkWorkbench.pieceBuilt(StarkWorkbench.state(b.tony()), "mark_iii", 1), "taken out, and built");
		h.succeed();
	}

	/** Four pieces in a row cost no more than a player making all four and keeping the leftovers; it fits the tray in one go. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aWholeSuitSharesItsLeftoversAndFitsTheTray(GameTestHelper h) {
		Bench b = bench(h, 44);
		for (String suit : IronManItems.MARK_ORDER) {
			Map<Item, Integer> bag = new HashMap<>();
			Map<Item, Integer> cost = new HashMap<>();
			List<FabricationRecipe> all = b.book().choice(suit, StarkWorkbench.WHOLE_SUIT);
			h.assertTrue(all.size() == (com.projecthero.mod.ironman.fabricator.FabricatorRecipes.oneJob(suit) ? 1 : 4), suit + ": four pieces, or one job");
			for (FabricationRecipe r : all) {
				handCost(b.book(), r, bag).forEach((i, n) -> cost.merge(i, n, Integer::sum));
			}
			Map<Item, Integer> plan = FabricationPlan.of(b.book(), all, i -> 0).raw();
			h.assertTrue(plan.equals(cost), suit + ": the list " + plan + " is what it costs by hand " + cost);
			int slots = plan.entrySet().stream().mapToInt(e -> {
				int max = new ItemStack(e.getKey()).getMaxStackSize();
				return (e.getValue() + max - 1) / max;
			}).sum();
			h.assertTrue(slots <= StarkFabricatorBlockEntity.TRAY.length, suit + " needs " + slots + " tray slots");
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void finishedPartsAreUsedFirst(GameTestHelper h) {
		Bench b = bench(h, 45);
		FabricationRecipe boots = b.book().piece("mark_iii", 4);
		Map<Item, Integer> scratch = FabricationPlan.of(b.book(), List.of(boots), i -> 0).raw();
		b.tray(Map.of(IronManItems.TITANIUM_GOLD_PLATE, 4, IronManItems.REPULSOR, 1, IronManItems.STARK_CIRCUIT, 1));
		Map<Item, Integer> less = FabricationPlan.of(b.book(), List.of(boots), b.be()::stock).raw();
		h.assertTrue(!less.containsKey(Items.DIAMOND) && scratch.containsKey(Items.DIAMOND), "the repulsor is there, so no diamond is needed");
		h.assertTrue(less.get(Items.IRON_INGOT) < scratch.get(Items.IRON_INGOT), "and less iron");
		b.tray(less);
		b.blueprint("mark_iii");
		b.be().setSelectedPiece(4);
		h.assertTrue(b.be().tryStart(b.tony()) == null, "starts");
		h.assertTrue(b.be().view().steps() < FabricationPlan.of(b.book(), List.of(boots), i -> 0).steps().size(), "fewer parts to make");
		b.work(2000);
		h.assertTrue(b.inside(StarkFabricatorBlockEntity.OUTPUTS).size() == 1 && b.inside(StarkFabricatorBlockEntity.TRAY).isEmpty(),
				"built, with the finished parts used up");
		h.assertTrue(b.be().stock(IronManItems.TITANIUM_GOLD_PLATE) == 0 && b.be().stock(IronManItems.REPULSOR) == 0, "none of them is left");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void leftoversStayAndMakeTheNextPieceCheaper(GameTestHelper h) {
		Bench b = bench(h, 46);
		FabricationRecipe helmet = b.book().piece("mark_iii", 1);
		b.tray(FabricationPlan.of(b.book(), List.of(helmet), i -> 0).raw());
		b.blueprint("mark_iii");
		b.be().setSelectedPiece(1);
		h.assertTrue(b.be().tryStart(b.tony()) == null, "starts");
		b.work(2000);
		Map<Item, Integer> shelf = b.inside(StarkFabricatorBlockEntity.SHELF);
		h.assertTrue(!shelf.isEmpty(), "a run that makes too much leaves parts on the shelf");
		FabricationRecipe legs = b.book().piece("mark_iii", 3);
		int cheap = FabricationPlan.of(b.book(), List.of(legs), b.be()::stock).raw().values().stream().mapToInt(i -> i).sum();
		int full = FabricationPlan.of(b.book(), List.of(legs), i -> 0).raw().values().stream().mapToInt(i -> i).sum();
		h.assertTrue(cheap < full, "the leggings now need " + cheap + " instead of " + full);
		// and they can be taken out by hand (a shelf slot gives, and never takes)
		int menuSlot = StarkFabricatorBlockEntity.SHELF[0];
		h.assertFalse(b.menu().getSlot(menuSlot).mayPlace(new ItemStack(Items.IRON_INGOT)), "nothing is put on the shelf by hand");
		b.menu().quickMoveStack(b.tony(), menuSlot);
		h.assertTrue(b.be().getItem(menuSlot).isEmpty() && !b.tony().getInventory().isEmpty(), "shift-click takes a leftover out");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void cancelKeepsMadePartsAndGivesBackTheOneInProgress(GameTestHelper h) {
		Bench b = bench(h, 47);
		FabricationRecipe helmet = b.book().piece("mark_iii", 1);
		b.tray(FabricationPlan.of(b.book(), List.of(helmet), i -> 0).raw());
		b.blueprint("mark_iii");
		b.be().setSelectedPiece(1);
		h.assertTrue(b.be().tryStart(b.tony()) == null, "starts");
		while (b.be().view().step() < 4) {
			b.tick(1);
		}
		// Cancel in the middle of step 4, then plan again: exactly the first three steps are done, and nothing is short
		b.tick(5);
		Item inHand = b.be().view().product();
		h.assertTrue(b.menu().clickMenuButton(b.tony(), StarkWorkbench.CANCEL_BUTTON) && !b.be().running(), "Cancel stops it");
		h.assertTrue(b.be().stock(inHand) == 0, "the one in progress was not made");
		FabricationPlan rest = FabricationPlan.of(b.book(), List.of(helmet), b.be()::stock);
		h.assertTrue(rest.missing(b.be()::stock).isEmpty(), "its materials are back: nothing is missing, " + rest.missing(b.be()::stock));
		h.assertTrue(rest.steps().size() == FabricationPlan.of(b.book(), List.of(helmet), i -> 0).steps().size() - 3, "and the three made parts are kept");
		h.assertTrue(b.be().tryStart(b.tony()) == null, "it can go on from there");
		b.work(2000);
		h.assertTrue(b.inside(StarkFabricatorBlockEntity.OUTPUTS).size() == 1 && b.inside(StarkFabricatorBlockEntity.TRAY).isEmpty(),
				"and the helmet still costs the same in all");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void breakingItInTheMiddleDropsEverythingOnce(GameTestHelper h) {
		for (int x = 0; x < 6; x++) {
			for (int z = 0; z < 6; z++) {
				h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
			}
		}
		Bench b = bench(h, 48);
		FabricationRecipe helmet = b.book().piece("mark_iii", 1);
		Map<Item, Integer> all = FabricationPlan.of(b.book(), List.of(helmet), i -> 0).raw();
		b.tray(all);
		b.blueprint("mark_iii");
		b.be().setSelectedPiece(1);
		h.assertTrue(b.be().tryStart(b.tony()) == null, "starts");
		b.tick(5); // in the middle of the first step: its materials are in the machine's hands
		h.assertTrue(b.be().view().step() == 1 && !b.inside(StarkFabricatorBlockEntity.TRAY).equals(all), "the first part has taken its materials");
		h.getLevel().destroyBlock(b.abs(), false);
		Map<Item, Integer> dropped = new HashMap<>();
		for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(b.abs()).inflate(3))) {
			dropped.merge(e.getItem().getItem(), e.getItem().getCount(), Integer::sum);
		}
		Map<Item, Integer> want = new HashMap<>(all);
		want.put(IronManItems.blueprintFor("mark_iii"), 1);
		h.assertTrue(dropped.equals(want), "every material and the blueprint drop, once: " + dropped + " instead of " + want);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aReloadInTheMiddleCarriesOnExactly(GameTestHelper h) {
		Bench b = bench(h, 49);
		FabricationRecipe chest = b.book().piece("mark_iii", 2);
		Map<Item, Integer> left = new HashMap<>();
		b.tray(handCost(b.book(), chest, left));
		b.blueprint("mark_iii");
		b.be().setSelectedPiece(2);
		h.assertTrue(b.be().tryStart(b.tony()) == null, "starts");
		var registries = h.getLevel().registryAccess();
		for (int stop : new int[] { 7, 60, 200, 1 }) { // unloaded and loaded again and again, in the middle of steps
			b.tick(stop);
			CompoundTag saved = b.be().saveWithoutMetadata(registries);
			var before = b.be().view();
			b.be().clearContent();
			h.assertTrue(b.be().isEmpty() && !b.be().running(), "gone");
			b.be().loadWithComponents(saved, registries);
			h.assertTrue(b.be().running() && b.be().view().step() == before.step() && b.be().view().product() == before.product(), "the same step goes on");
		}
		b.work(3000);
		h.assertTrue(b.inside(StarkFabricatorBlockEntity.OUTPUTS).equals(Map.of(IronManItems.armor("mark_iii", ArmorItem.Type.CHESTPLATE), 1))
				&& b.inside(StarkFabricatorBlockEntity.TRAY).isEmpty() && b.inside(StarkFabricatorBlockEntity.SHELF).equals(left),
				"one chestplate, nothing lost, nothing doubled");
		h.assertFalse(b.be().getUpdateTag(registries).contains("Items"), "clients are never sent the contents");
		h.succeed();
	}

	/** Started with the helmet's materials only: it waits, says for what, takes more by hand or Fill, and makes all four. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theWholeSuitWaitsForWhatIsMissingAndFinishes(GameTestHelper h) {
		Bench b = bench(h, 50);
		TonyStark.markBuilt(b.tony(), IronManSuits.byId("mark_1_v2"));
		b.tray(FabricationPlan.of(b.book(), List.of(b.book().piece("mark_iii", 1)), i -> 0).raw());
		b.tony().getInventory().add(new ItemStack(IronManItems.BLANK_BLUEPRINT));
		int index = IronManItems.MARK_ORDER.indexOf("mark_iii");
		b.menu().clickMenuButton(b.tony(), StarkWorkbench.buildButtonId(index, StarkWorkbench.WHOLE_SUIT));
		h.assertTrue(b.be().running() && b.be().view().whole(), "the whole suit starts with the materials of its first piece");
		b.work(3000);
		var v = b.be().view();
		h.assertTrue(b.be().running() && v.piece() == 2 && "material".equals(v.waiting()) && v.waitItem() != null && v.waitCount() > 0,
				"the helmet is done and it waits for the chestplate's materials, by name: " + v);
		h.assertTrue(b.menu().running() && !b.be().advancing(), "the screen still sees a job, standing still");
		// the rest of the suit goes into the pack, and Fill brings it over
		FabricationPlan rest = FabricationPlan.of(b.book(), b.be().remaining(b.book()), b.be()::stock);
		rest.missing(b.be()::stock).forEach((item, n) -> b.tony().getInventory().add(new ItemStack(item, n)));
		b.menu().clickMenuButton(b.tony(), StarkWorkbench.fillButtonId(index, StarkWorkbench.WHOLE_SUIT));
		h.assertTrue(b.tony().getInventory().isEmpty(), "Fill takes all of it");
		b.tick(6);
		h.assertTrue(b.be().advancing(), "and it carries on by itself");
		b.work(6000);
		h.assertTrue(!b.be().running() && b.inside(StarkFabricatorBlockEntity.OUTPUTS).size() == 4, "all four pieces lie in the four output slots");
		h.assertTrue(b.inside(StarkFabricatorBlockEntity.TRAY).isEmpty() && StarkWorkbench.owned(StarkWorkbench.state(b.tony()), "mark_iii"),
				"with nothing left over in the tray, and the suit is built");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void oneMissingMaterialRefusesTheStart(GameTestHelper h) {
		Bench b = bench(h, 51);
		Map<Item, Integer> cost = new HashMap<>(FabricationPlan.of(b.book(), List.of(b.book().piece("mark_iii", 1)), i -> 0).raw());
		cost.merge(Items.REDSTONE, -1, Integer::sum);
		b.tray(cost);
		b.blueprint("mark_iii");
		b.be().setSelectedPiece(1);
		h.assertTrue("missing".equals(StarkWorkbench.blocker(b.be(), 0, 1, false)), "one redstone short: 'missing'");
		h.assertTrue(b.be().tryStart(b.tony()) != null && b.inside(StarkFabricatorBlockEntity.TRAY).equals(cost), "refused, and nothing is touched");
		b.tray(Map.of(Items.REDSTONE, 1));
		h.assertTrue(b.be().tryStart(b.tony()) == null, "with it, it starts");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aFullOutputWaitsAndLosesNothing(GameTestHelper h) {
		Bench b = bench(h, 52);
		Map<Item, Integer> left = new HashMap<>();
		b.tray(handCost(b.book(), b.book().piece("mark_1", 4), left));
		b.blueprint("mark_1");
		b.be().setSelectedPiece(4);
		h.assertTrue(b.be().tryStart(b.tony()) == null, "the Mk I boots start from iron alone");
		for (int slot : StarkFabricatorBlockEntity.OUTPUTS) {
			b.be().setItem(slot, new ItemStack(Items.DIRT));
		}
		b.work(1000);
		h.assertTrue(b.be().running() && "output".equals(b.be().view().waiting()), "no room for the boots: it waits and says so");
		b.tick(40);
		b.be().setItem(StarkFabricatorBlockEntity.OUTPUTS[2], ItemStack.EMPTY);
		b.tick(6);
		b.work(1000);
		h.assertTrue(!b.be().running() && b.be().getItem(StarkFabricatorBlockEntity.OUTPUTS[2]).is(IronManItems.armor("mark_1", ArmorItem.Type.BOOTS)),
				"with room again they are built");
		h.succeed();
	}

	/** Fill: never more than needed, plain finished parts too, and never somebody's enchanted helmet. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void fillTakesWhatIsNeededAndNoMore(GameTestHelper h) {
		Bench b = bench(h, 53);
		Map<Item, Integer> cost = FabricationPlan.of(b.book(), List.of(b.book().piece("mark_1", 1)), i -> 0).raw();
		var inv = b.tony().getInventory();
		cost.forEach((item, n) -> inv.add(new ItemStack(item, 64)));
		ItemStack mine = new ItemStack(Items.IRON_HELMET);
		mine.set(DataComponents.CUSTOM_NAME, Component.literal("My helmet"));
		inv.add(mine);
		b.menu().clickMenuButton(b.tony(), StarkWorkbench.fillButtonId(0, 1));
		h.assertTrue(b.inside(StarkFabricatorBlockEntity.TRAY).equals(cost), "exactly the list is in the tray: " + b.inside(StarkFabricatorBlockEntity.TRAY));
		cost.forEach((item, n) -> h.assertTrue(StarkWorkbench.countInInventory(inv, item) == 64 - n, "the rest stays in the pack: " + item));
		h.assertTrue(StarkWorkbench.countInInventory(inv, Items.IRON_HELMET) == 1, "the named helmet is not taken as a part");
		b.menu().clickMenuButton(b.tony(), StarkWorkbench.fillButtonId(0, 1));
		h.assertTrue(b.inside(StarkFabricatorBlockEntity.TRAY).equals(cost), "a second press adds nothing");
		// a plain iron helmet is a finished part: it is used, and the list gets shorter
		b.be().clearContent();
		inv.clearContent();
		inv.add(new ItemStack(Items.IRON_HELMET));
		cost.forEach((item, n) -> inv.add(new ItemStack(item, 64)));
		b.menu().clickMenuButton(b.tony(), StarkWorkbench.fillButtonId(0, 1));
		h.assertTrue(b.be().stock(Items.IRON_HELMET) == 1 && b.be().stock(Items.IRON_INGOT) == cost.get(Items.IRON_INGOT) - 5, "a plain one is, and saves 5 iron");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hoppersAndASecondPlayer(GameTestHelper h) {
		Bench b = bench(h, 54);
		for (int s = 0; s < StarkFabricatorBlockEntity.SIZE; s++) {
			int slot = s;
			boolean out = java.util.Arrays.stream(StarkFabricatorBlockEntity.OUTPUTS).anyMatch(i -> i == slot);
			boolean tray = java.util.Arrays.stream(StarkFabricatorBlockEntity.TRAY).anyMatch(i -> i == slot);
			h.assertTrue(b.be().canTakeItem(b.be(), s, new ItemStack(Items.DIRT)) == out, "a hopper pulls from the outputs only, slot " + s);
			h.assertTrue(b.be().canPlaceItem(s, new ItemStack(Items.IRON_INGOT)) == tray, "and fills the tray only, slot " + s);
		}
		b.tray(FabricationPlan.of(b.book(), List.of(b.book().piece("mark_1", 4)), i -> 0).raw());
		b.blueprint("mark_1");
		b.be().setSelectedPiece(4);
		h.assertTrue(b.be().tryStart(b.tony()) == null, "started");
		ServerPlayer pepper = h.makeMockServerPlayerInLevel();
		pepper.setGameMode(GameType.SURVIVAL);
		pepper.moveTo(b.abs().getX() + 0.5, b.abs().getY(), b.abs().getZ() - 1.5);
		TonyStark.grant(pepper);
		pepper.getInventory().clearContent();
		pepper.getInventory().add(new ItemStack(Items.IRON_INGOT, 64));
		pepper.getInventory().add(new ItemStack(IronManItems.MARK_1_BLUEPRINT));
		StarkFabricatorMenu menu = (StarkFabricatorMenu) b.be().createMenu(55, pepper.getInventory(), pepper);
		pepper.containerMenu = menu;
		var before = b.be().view();
		menu.clickMenuButton(pepper, StarkWorkbench.buildButtonId(0, 1));
		h.assertTrue(b.be().view().equals(before) && StarkWorkbench.countInInventory(pepper.getInventory(), Items.IRON_INGOT) == 64,
				"somebody else's Fabricate changes nothing while a job is on");
		b.be().setItem(StarkFabricatorBlockEntity.BLUEPRINT_SLOT, ItemStack.EMPTY);
		b.tick(1);
		h.assertTrue(!b.be().running() && b.be().stock(Items.IRON_INGOT) > 0, "taking the blueprint out stops it and gives the materials back");
		h.succeed();
	}

	/** An older save: eleven slots, a job that had taken nothing yet. Everything is where it was. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aMachineFromAnOlderSaveKeepsItsContents(GameTestHelper h) {
		Bench b = bench(h, 56);
		var registries = h.getLevel().registryAccess();
		var old = net.minecraft.core.NonNullList.withSize(11, ItemStack.EMPTY);
		for (int i = 0; i < 9; i++) {
			old.set(i, new ItemStack(i == 0 ? IronManItems.TITANIUM_GOLD_PLATE : i == 1 ? Items.GOLD_INGOT : Items.IRON_INGOT, 10 + i));
		}
		old.set(9, new ItemStack(IronManItems.REPULSOR, 2));
		old.set(10, new ItemStack(IronManItems.blueprintFor("mark_iii")));
		CompoundTag tag = new CompoundTag();
		net.minecraft.world.ContainerHelper.saveAllItems(tag, old, registries);
		tag.putInt("Progress", 50);
		tag.putInt("MaxProgress", 120);
		tag.putString("ActiveRecipe", "iron_man_mark_iii_helmet");
		tag.putInt("SelectedPiece", 1);
		b.be().loadWithComponents(tag, registries);
		for (int i = 0; i < 11; i++) {
			h.assertTrue(ItemStack.matches(old.get(i), b.be().getItem(i)), "slot " + i + " kept its " + old.get(i));
		}
		h.assertTrue(!b.be().running() && b.be().maxProgress() == 0, "the old job is simply off (it had taken nothing)");
		b.tick(3);
		h.assertTrue(b.be().getItem(9).getCount() == 2 && b.be().selectedPiece() == 1, "and it keeps working");
		h.succeed();
	}
}
