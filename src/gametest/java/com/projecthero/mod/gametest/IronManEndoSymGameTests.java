package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.EndoSymMoves;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.endosym.EndoSymItem;
import com.projecthero.mod.ironman.endosym.EndoSymState;
import com.projecthero.mod.ironman.endosym.EndoSymSuit;
import com.projecthero.mod.ironman.fabricator.FabricationRecipe;
import com.projecthero.mod.ironman.fabricator.FabricatorRecipes;
import com.projecthero.mod.ironman.fabricator.PartBook;
import com.projecthero.mod.ironman.fabricator.StarkFabricatorBlockEntity;
import com.projecthero.mod.ironman.fabricator.StarkFabricatorMenu;
import com.projecthero.mod.ironman.fabricator.StarkWorkbench;
import com.projecthero.mod.ironman.fabricator.SuitBuildTimes;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.symbiote.item.SymbioteHostItems;
import com.projecthero.mod.ultron.contagion.item.ContagionItems;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** v0.18.11 the Mk XVIII Endo-Sym as a living suit: made in one job, standing by, coming when called, its new moves and the Hulkbuster Form. */
public class IronManEndoSymGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final String SUIT = EndoSymSuit.SUIT;
	private static final int R = 1, G = 2, C = 6, Z = 4, V = 5;
	private static final float HP = 400f;

	private static ServerPlayer tony(GameTestHelper h) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		BlockPos at = h.absolutePos(new BlockPos(3, 2, 1));
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		p.setOnGround(true);
		BlackPantherGameTests.noSpawnProtection(p);
		return p;
	}

	private static List<ItemStack> pieces() {
		List<ItemStack> out = new ArrayList<>();
		for (int i = 1; i <= 4; i++) {
			out.add(new ItemStack(IronManItems.armor(SUIT, StarkWorkbench.pieceType(i))));
		}
		return out;
	}

	private static ServerPlayer suited(GameTestHelper h) {
		ServerPlayer p = tony(h);
		List<ItemStack> pieces = pieces();
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], pieces.get(i));
		}
		TonyStark.setActiveSuit(p, SUIT);
		IronManEnergy.setIntegrity(p, SUIT, IronManEnergy.maxIntegrity(SUIT));
		IronManEnergy.setEnergy(p, SUIT, IronManEnergy.capacity(SUIT));
		return p;
	}

	private static Mob mob(GameTestHelper h, ServerPlayer p, double z) {
		Mob m = EntityType.HUSK.create(h.getLevel());
		m.moveTo(p.getX(), p.getY(), p.getZ() + z, 180f, 0f);
		m.setNoAi(true);
		m.setBaby(false);
		m.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		m.setHealth(HP);
		h.getLevel().addFreshEntity(m);
		return m;
	}

	private static float lost(Mob m) {
		return HP - m.getHealth();
	}

	private static void tap(ServerPlayer p, int slot, boolean shift) {
		p.setShiftKeyDown(shift);
		AbilityRouter.handleInput(p, slot, true);
		AbilityRouter.handleInput(p, slot, false);
		p.setShiftKeyDown(false);
	}

	private static void done(GameTestHelper h, ServerPlayer p) {
		h.getLevel().getServer().getPlayerList().remove(p);
		h.succeed();
	}

	// ------------------------------------------------------------------ made at the Workbench

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void oneJobMakesALivingSuit(GameTestHelper h) {
		ServerPlayer p = tony(h);
		BlockPos rel = new BlockPos(2, 2, 3);
		h.setBlock(rel, IronManBlocks.STARK_FABRICATOR.defaultBlockState());
		StarkFabricatorBlockEntity be = (StarkFabricatorBlockEntity) h.getBlockEntity(rel);
		PartBook book = PartBook.of(h.getLevel());
		List<FabricationRecipe> all = book.choice(SUIT, StarkWorkbench.WHOLE_SUIT);
		h.assertTrue(all.size() == 1 && book.choice(SUIT, 3).equals(all) && book.piece(SUIT, 2) == null, "one recipe, whichever piece is picked");
		h.assertTrue(book.part(IronManItems.ENDO_SYM_SUIT) == null, "and it is no part");
		h.assertTrue(SuitBuildTimes.shownTicks(all) == 6 * 60 * 20, "six minutes");
		be.setItem(StarkFabricatorBlockEntity.BLUEPRINT_SLOT, new ItemStack(IronManItems.blueprintFor(SUIT)));
		for (ItemStack s : new ItemStack[] { new ItemStack(SymbioteHostItems.SYMBIOTE_VIAL_FILLED), new ItemStack(IronManItems.AI_CORE), new ItemStack(ContagionItems.NANITE_SAMPLE, 8) }) {
			be.insert(s, StarkFabricatorBlockEntity.TRAY);
		}
		be.setSelectedPiece(StarkWorkbench.WHOLE_SUIT);
		var why = be.tryStart(p);
		h.assertTrue(why == null, "starts: " + (why == null ? "" : why.getString()));
		for (int t = 0; t < 6 * 60 * 20 && be.running(); t++) {
			StarkFabricatorBlockEntity.serverTick(h.getLevel(), be.getBlockPos(), h.getLevel().getBlockState(be.getBlockPos()), be);
		}
		h.assertTrue(!be.running() && be.stock(SymbioteHostItems.SYMBIOTE_VIAL) == 1 && be.stock(ContagionItems.NANITE_SAMPLE) == 0, "done, with the empty vial back");
		h.assertTrue(StarkWorkbench.owned(TonyStark.state(p), SUIT), "all of it counts as built, so the Mk XIX can follow");
		StarkFabricatorMenu menu = (StarkFabricatorMenu) be.createMenu(71, p.getInventory(), p);
		p.containerMenu = menu;
		int slot = -1;
		for (int i = 0; i < menu.slots.size(); i++) {
			slot = menu.slots.get(i).getItem().is(IronManItems.ENDO_SYM_SUIT) ? i : slot;
		}
		h.assertTrue(slot >= 0, "it lies in an output slot");
		menu.clicked(slot, 0, net.minecraft.world.inventory.ClickType.PICKUP, p);
		h.assertTrue(menu.getCarried().isEmpty() && EndoSymSuit.home(p) != null, "taken out, it is alive and not an item any more");
		h.assertTrue(EndoSymSuit.body(p) != null, "it stands beside them");
		be.insert(new ItemStack(ContagionItems.NANITE_SAMPLE, 2), StarkFabricatorBlockEntity.TRAY);
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aLostOneGrowsAgainForLittle(GameTestHelper h) {
		FabricationRecipe r = FabricatorRecipes.byId(FabricatorRecipes.REGROW_ID), first = FabricatorRecipes.byId(FabricatorRecipes.LIVING_ID);
		h.assertTrue(r.result().is(first.result().getItem()) && r.inputs().stream().noneMatch(i -> i.item() == SymbioteHostItems.SYMBIOTE_VIAL_FILLED), "no second Symbiote");
		ServerPlayer p = tony(h);
		h.assertTrue(StarkWorkbench.techLevel(TonyStark.state(p)) < r.requiredTechLevel(), "not before the first one");
		h.assertTrue("not_yours".equals(EndoSymItem.refusal(p)), "somebody else's stays an item");
		for (int i = 1; i <= 4; i++) {
			TonyStark.recordSuitPiece(p, SUIT, StarkWorkbench.pieceType(i));
		}
		h.assertTrue(StarkWorkbench.techLevel(TonyStark.state(p)) >= r.requiredTechLevel(), "after it, yes");
		h.assertTrue(EndoSymItem.release(p) && !EndoSymItem.release(p) && "have_one".equals(EndoSymItem.refusal(p)), "one living suit each");
		done(h, p);
	}

	// ------------------------------------------------------------------ alive

	/** Four old pieces stay what they were, and off it is the living suit; called, it flies over and is worn again, whole. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400, batch = "endo_sym_call")
	public void offItStandsByAndComesWhenCalled(GameTestHelper h) {
		ServerPlayer p = suited(h);
		IronManEnergy.setIntegrity(p, SUIT, 900f);
		h.assertTrue(EndoSymSuit.flowOff(p), "it flows off");
		boolean[] called = { false };
		h.onEachTick(() -> {
			if (!p.isRemoved()) {
				p.setOnGround(true);
				if (!called[0] && EndoSymSuit.home(p) != null && !EndoSymSuit.running(p) && !IronManArmor.wearingAnyIronMan(p)) {
					h.assertTrue(EndoSymSuit.body(p) != null, "it stands there");
					h.assertTrue(EndoSymSuit.row(p) != null && EndoSymSuit.cantCall(p, EndoSymSuit.row(p)) == null, "and the menu can call it, without Micro-Repeaters");
					called[0] = EndoSymSuit.call(p, true);
				}
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(called[0], "not off yet");
			h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT) && !EndoSymSuit.running(p), "not back on yet");
			h.assertTrue(EndoSymSuit.home(p) == null && EndoSymSuit.body(p) == null, "and only on them");
			h.assertTrue(IronManEnergy.integrity(p, SUIT) >= 895f, "nothing lost on the way: " + IronManEnergy.integrity(p, SUIT));
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}

	/** Whoever dies in it leaves it standing there, a quarter worse; it is theirs, and in one place only. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aDeadWearerLeavesItStanding(GameTestHelper h) {
		ServerPlayer p = suited(h);
		com.projecthero.mod.ironman.suit.SuitAfterDeath.died(p);
		h.assertTrue(EndoSymSuit.home(p) != null && !IronManArmor.wearingAnyIronMan(p), "it let go of them");
		float left = IronManEnergy.stackIntegrity(EndoSymSuit.home(p).pieces().get(0), SUIT), max = IronManEnergy.maxIntegrity(SUIT);
		h.assertTrue(Math.abs(left - 0.75f * max) < 1f, "a quarter gone: " + left);
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void nothingShocksItButTheReactor(GameTestHelper h) {
		ServerPlayer p = suited(h);
		h.assertTrue(EndoSymMoves.immune(p) && !EndoSymMoves.shorted(p), "EMPs run off it");
		h.assertTrue(EndoSymMoves.mends(p) > 0f, "and it mends itself in a fight");
		done(h, p);
	}

	// ------------------------------------------------------------------ the moves

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80, batch = "endo_sym_elbow")
	public void theRocketElbowGoesThroughArmour(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = mob(h, p, 2.5);
		m.getAttribute(Attributes.ARMOR).setBaseValue(20.0);
		tap(p, G, false);
		h.runAfterDelay(30, () -> {
			h.assertTrue(Math.abs(lost(m) - EndoSymMoves.ELBOW_DAMAGE) < 1f, "all of it through 20 armour: " + lost(m));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 140, batch = "endo_sym_threads")
	public void theThreadsHoldAndHurt(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = mob(h, p, 4);
		tap(p, R, true);
		h.runAfterDelay(100, () -> {
			h.assertTrue(lost(m) >= EndoSymMoves.THREADS_DAMAGE - 1f, "hurt: " + lost(m));
			h.assertFalse(TonyStark.abilityReady(p, SUIT, EndoSymMoves.THREADS_ID), "and it cools down");
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120, batch = "endo_sym_rockets")
	public void theShoulderRocketsHit(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = mob(h, p, 5);
		tap(p, Z, false);
		h.runAfterDelay(80, () -> {
			h.assertTrue(lost(m) >= EndoSymMoves.ROCKET_DAMAGE * 3, "most of six: " + lost(m));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "endo_sym_inside")
	public void insideOutBurstsFromWithin(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = mob(h, p, 3);
		tap(p, G, true);
		h.runAfterDelay(EndoSymMoves.INSIDE_TICKS + 25, () -> {
			h.assertTrue(lost(m) >= EndoSymMoves.INSIDE_DAMAGE - 1f, "from the inside: " + lost(m));
			done(h, p);
		});
	}

	/** Hit by fire, then C: the next fire does a third, and what was stopped is metal. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void tuneInSoaksOneKind(GameTestHelper h) {
		ServerPlayer p = suited(h);
		var lava = p.damageSources().lightningBolt();
		p.hurt(lava, 6f);
		tap(p, C, false);
		float metal = EndoSymMoves.metal(p), left = EndoSymMoves.soak(p, lava, 20f);
		h.assertTrue(Math.abs(left - 6f) < 0.1f, "seventy in a hundred stopped: " + left);
		h.assertTrue(EndoSymMoves.metal(p) > metal, "and eaten");
		h.assertTrue(EndoSymMoves.soak(p, p.damageSources().freeze(), 20f) == 20f, "only that kind");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 220, batch = "endo_sym_buster")
	public void theHulkbusterFormGrowsAndRunsOut(GameTestHelper h) {
		ServerPlayer p = suited(h);
		EndoSymMoves.metal(p, -100f);
		h.assertTrue(IronManArmoury.selectWeapon(p, ArmourySpec.W_ES_BUSTER), "on the wheel");
		tap(p, V, false);
		h.assertFalse(EndoSymMoves.big(p), "no metal, no Hulkbuster");
		EndoSymMoves.metal(p, 40f);
		tap(p, V, false);
		h.assertTrue(EndoSymMoves.big(p), "with it, yes");
		h.runAfterDelay(EndoSymState.GROW + 6, () -> {
			h.assertTrue(EndoSymMoves.grown(p) && Math.abs(p.getScale() - EndoSymMoves.BUSTER_SCALE) < 0.05, "grown: " + p.getScale());
			EndoSymMoves.metal(p, -100f);
		});
		h.runAfterDelay(EndoSymState.GROW + EndoSymState.SHRINK + 30, () -> {
			h.assertTrue(!EndoSymMoves.big(p) && Math.abs(p.getScale() - 1f) < 0.01, "empty: back to a man's size: " + p.getScale());
			h.assertFalse(TonyStark.abilityReady(p, SUIT, ArmourySpec.W_ES_BUSTER), "and it cools down");
			done(h, p);
		});
	}
}
