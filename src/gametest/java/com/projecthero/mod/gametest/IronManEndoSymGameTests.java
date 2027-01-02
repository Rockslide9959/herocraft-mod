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
import com.projecthero.mod.ironman.endosym.EndoSymClip;
import com.projecthero.mod.ironman.endosym.EndoSymItem;
import com.projecthero.mod.ironman.endosym.EndoSymState;
import com.projecthero.mod.ironman.endosym.EndoSymSuit;
import com.projecthero.mod.ironman.extremis.Extremis;
import com.projecthero.mod.ironman.extremis.Undersheath;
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
import net.minecraft.world.item.Items;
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
		net.minecraft.world.phys.Vec3 here = p.position();
		p.moveTo(here.x, here.y + 40, here.z); // (out of reach meanwhile, or it may come out in the very tick it is done)
		for (int t = 0; t < 6 * 60 * 20 && be.running(); t++) {
			StarkFabricatorBlockEntity.serverTick(h.getLevel(), be.getBlockPos(), h.getLevel().getBlockState(be.getBlockPos()), be);
		}
		p.moveTo(here.x, here.y, here.z);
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

	// ------------------------------------------------------------------ v0.18.12 (user): platforms and squad mates

	private static com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity platform(GameTestHelper h, ServerPlayer p, boolean full) {
		BlockPos at = new BlockPos(6, 2, 6);
		h.setBlock(at, IronManBlocks.IRON_MAN_SUIT_PLATFORM.defaultBlockState());
		var rack = (com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
		rack.bindTo(p.getUUID());
		if (full) {
			for (ItemStack s : pieces()) {
				IronManEnergy.stampStack(s, IronManEnergy.capacity(SUIT), IronManEnergy.maxIntegrity(SUIT));
				h.assertTrue(rack.store(s), "racked");
			}
		}
		return rack;
	}

	private static com.projecthero.mod.network.SuitStatusPayload.Row card(ServerPlayer p) {
		return com.projecthero.mod.ironman.suit.SuitStatus.row(p, SUIT);
	}

	private static boolean order(ServerPlayer p, boolean comes) {
		return com.projecthero.mod.ironman.suit.SuitMenuOrders.one(p, SUIT, comes);
	}

	/** Worn or standing, the menu sends it home: really racked, once, with what it had. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600, batch = "endo_sym_home")
	public void theMenuSendsItHome(GameTestHelper h) {
		ServerPlayer p = suited(h);
		IronManEnergy.setIntegrity(p, SUIT, 900f);
		var rack = platform(h, p, false);
		h.assertTrue("".equals(card(p).home()) && order(p, false), "home from the menu: " + card(p));
		h.onEachTick(() -> p.setOnGround(true));
		h.succeedWhen(() -> {
			h.assertTrue(rack.isFull() && SUIT.equals(rack.storedSuitId()), "on its platform");
			h.assertTrue(EndoSymSuit.home(p) == null && EndoSymSuit.body(p) == null && !IronManArmor.wearingAnyIronMan(p), "and only there");
			h.assertTrue(rack.suitIntegrity() >= 895f, "with what it had: " + rack.suitIntegrity());
			h.assertTrue(EndoSymItem.hasOne(p), "still theirs: no second one");
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}

	private static void land(GameTestHelper h, boolean on) {
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				h.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER).setChunkForced(x, z, on);
			}
		}
	}

	private static void offItsPlatform(GameTestHelper h, boolean away) {
		ServerPlayer p = tony(h);
		var rack = platform(h, p, true);
		if (away) {
			land(h, true); // (a stand-in player keeps no land running round them, a real one does)
			p.teleportTo(h.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER), 0.5, 120, 0.5, 0f, 0f);
			p.getAbilities().flying = true;
		}
		boolean[] called = { false };
		h.succeedWhen(() -> {
			if (!called[0]) {
				h.assertTrue(h.getTick() > 25, "the platform has told where it is");
				h.assertTrue(card(p).why().isEmpty(), "no gear, and it can come: " + card(p));
				h.assertTrue(order(p, true) && rack.isEmptyPlatform(), "off it goes");
				called[0] = true;
			}
			h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT), "on them: home " + EndoSymSuit.home(p) + ", body " + EndoSymSuit.body(p));
			h.assertTrue(EndoSymSuit.home(p) == null && rack.isEmptyPlatform(), "and only on them");
			if (away) {
				land(h, false);
			}
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600, batch = "endo_sym_rack")
	public void itComesOffItsPlatformWithNoGear(GameTestHelper h) {
		offItsPlatform(h, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900, batch = "endo_sym_far")
	public void itComesFromAnotherDimension(GameTestHelper h) {
		offItsPlatform(h, true);
	}

	/** H, with a suit parked that has no charge to come and one on a platform that needs gear: the Endo-Sym comes, and its platform is empty. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600, batch = "endo_sym_h")
	public void aTapBringsItWhenNoOtherSuitCanCome(GameTestHelper h) {
		ServerPlayer p = EraThreeTestKit.suited(h, com.projecthero.mod.ironman.suit.EraThree.SENTINEL);
		var flat = EraThreeTestKit.park(h, p);
		var rack = platform(h, p, true);
		BlockPos other = new BlockPos(1, 2, 6);
		h.setBlock(other, IronManBlocks.IRON_MAN_SUIT_PLATFORM.defaultBlockState());
		var geared = (com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(other));
		geared.bindTo(p.getUUID());
		for (int i = 1; i <= 4; i++) {
			ItemStack s = new ItemStack(IronManItems.armor("mark_6", StarkWorkbench.pieceType(i)));
			IronManEnergy.stampStack(s, IronManEnergy.capacity("mark_6"), IronManEnergy.maxIntegrity("mark_6"));
			geared.store(s);
		}
		boolean[] called = { false };
		h.succeedWhen(() -> {
			if (!called[0]) {
				h.assertTrue(h.getTick() > 25, "the platforms have told where they are");
				h.assertFalse(EndoSymSuit.answers(p), "the parked one can come: that one first");
				flat.setIntegrity(0f);
				h.assertTrue(EndoSymSuit.answers(p), "none of the others can come");
				EraThreeTestKit.tapH(p, false);
				h.assertTrue(rack.isEmptyPlatform() && EndoSymSuit.home(p) != null, "it is the Endo-Sym that comes, and its platform is empty");
				called[0] = true;
			}
			h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT), "on them");
			h.assertTrue(EndoSymSuit.home(p) == null && rack.isEmptyPlatform() && geared.isFull() && flat.pieceCount() == 4, "one of it, and the others where they were");
			flat.discard();
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}

	/** The platform's land is asleep, hundreds of blocks away: H loads it, and the platform is left empty. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900, batch = "endo_sym_unloaded")
	public void itComesOffAPlatformInUnloadedLand(GameTestHelper h) {
		ServerPlayer p = tony(h);
		var level = h.getLevel();
		BlockPos at = h.absolutePos(new BlockPos(3, 2, 3)).offset(3000, 0, 0);
		level.getChunkAt(at);
		level.setBlockAndUpdate(at, IronManBlocks.IRON_MAN_SUIT_PLATFORM.defaultBlockState());
		var rack = (com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity) level.getBlockEntity(at);
		rack.bindTo(p.getUUID());
		for (ItemStack s : pieces()) {
			IronManEnergy.stampStack(s, IronManEnergy.capacity(SUIT), IronManEnergy.maxIntegrity(SUIT));
			rack.store(s);
		}
		boolean[] called = { false };
		h.succeedWhen(() -> {
			if (!called[0]) {
				h.assertFalse(level.isLoaded(at), "its land goes to sleep");
				h.assertTrue(EndoSymSuit.answers(p), "H finds it: " + card(p));
				EraThreeTestKit.tapH(p, false);
				called[0] = true;
			}
			h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT), "on them: card " + card(p) + ", home " + EndoSymSuit.home(p) + ", body " + EndoSymSuit.body(p) + ", they " + p.position());
			level.getChunkAt(at);
			h.assertTrue(EndoSymSuit.home(p) == null && level.getBlockEntity(at) instanceof com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity r && r.isEmptyPlatform(), "and the platform is empty");
			level.removeBlock(at, false);
			level.getServer().getPlayerList().remove(p);
		});
	}

	/** To a squad mate, but never to one with Extremis; round them it is a lent suit; then home straight off them. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200, batch = "endo_sym_mate")
	public void itGoesToASquadMateAndHomeOffThem(GameTestHelper h) {
		ServerPlayer p = suited(h);
		IronManEnergy.setIntegrity(p, SUIT, 900f);
		ServerPlayer mate = h.makeMockServerPlayerInLevel();
		mate.setGameMode(GameType.SURVIVAL);
		mate.getInventory().clearContent();
		net.minecraft.world.phys.Vec3 at = h.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 2, 5.5));
		mate.moveTo(at.x, at.y, at.z, 0f, 0f);
		mate.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
		BlackPantherGameTests.noSpawnProtection(mate);
		var squads = com.projecthero.mod.squad.SquadManager.get(h.getLevel().getServer());
		var squad = squads.create("endo" + p.getUUID().toString().substring(0, 8), p.getUUID());
		squads.addMember(squad, mate.getUUID());
		TonyStark.grant(mate);
		Extremis.give(mate);
		h.assertTrue("extremis".equals(com.projecthero.mod.ironman.suit.SuitSendTo.mates(p, card(p)).stream().filter(m -> m.id().equals(mate.getUUID())).findFirst().orElseThrow().why()), "the list says so");
		h.assertFalse(com.projecthero.mod.ironman.suit.SuitSendTo.send(p, SUIT, mate.getUUID()), "not to somebody with Extremis");
		h.assertTrue(Extremis.has(mate) && IronManArmor.wearingFullSuit(p, SUIT), "who keeps it");
		Extremis.remove(mate);
		h.assertTrue(com.projecthero.mod.ironman.suit.SuitSendTo.send(p, SUIT, mate.getUUID()), "off it goes");
		var rack = platform(h, p, false);
		int[] step = { 0 };
		h.onEachTick(() -> {
			p.setOnGround(true);
			mate.setOnGround(true);
		});
		h.succeedWhen(() -> {
			h.assertTrue(mate.getItemBySlot(EquipmentSlot.CHEST).is(Items.LEATHER_CHESTPLATE), "their own armour stays");
			if (step[0] == 0) {
				var s = com.projecthero.mod.ironman.entity.SentryLend.wornBy(mate);
				h.assertTrue(s != null && SUIT.equals(s.suitId()) && s.pieceCount() == 4, "round them");
				h.assertTrue(s.integrity() >= 895f && EndoSymSuit.home(p) == null && !IronManArmor.wearingAnyIronMan(p), "one suit, with what it had: " + s.integrity());
				h.assertTrue(card(p).state() == com.projecthero.mod.ironman.suit.SuitStatus.State.LENT.ordinal(), "the card says who: " + card(p));
				h.assertTrue("".equals(card(p).home()) && order(p, false), "and home it goes: " + card(p));
				step[0] = 1;
			}
			h.assertTrue(com.projecthero.mod.ironman.entity.SentryLend.sentTo(mate) == null, "off them");
			h.assertTrue(rack.isFull() && SUIT.equals(rack.storedSuitId()) && rack.suitIntegrity() >= 895f, "on its platform");
			h.assertTrue(EndoSymSuit.home(p) == null && com.projecthero.mod.ironman.suit.SuitSendTo.lent(p, SUIT) == null, "and only there");
			squads.disband(squad);
			h.getLevel().getServer().getPlayerList().remove(mate);
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}

	/** It takes hold of the side it comes from. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void itTakesHoldOfTheSideItComesFrom(GameTestHelper h) {
		ServerPlayer p = tony(h);
		for (float yaw : new float[] { 0f, 135f }) {
			p.setYRot(yaw);
			p.yBodyRot = yaw;
			net.minecraft.world.phys.Vec3 mid = EndoSymClip.middle(p), ahead = net.minecraft.world.phys.Vec3.directionFromRotation(0f, yaw), right = net.minecraft.world.phys.Vec3.directionFromRotation(0f, yaw + 90f);
			for (double far : new double[] { 1.5, 6, 30 }) {
				side(h, p, mid.add(ahead.scale(far)), EndoSymClip.BODY, EndoSymClip.F, "in front: the chest");
				side(h, p, mid.subtract(ahead.scale(far)), EndoSymClip.BODY, EndoSymClip.B, "behind: the back");
				side(h, p, mid.add(right.scale(far)), EndoSymClip.RARM, EndoSymClip.R, "right: that arm");
				side(h, p, mid.subtract(right.scale(far)), EndoSymClip.LARM, EndoSymClip.L, "left: that arm");
				side(h, p, mid.add(0, far, 0), EndoSymClip.HEAD, EndoSymClip.T, "above: the head");
				EndoSymClip.Touch under = EndoSymClip.facing(p, mid.add(0, -far, 0));
				h.assertTrue(under.part() >= EndoSymClip.RLEG && under.face() == EndoSymClip.D, "below: a boot, not " + under);
			}
		}
		done(h, p);
	}

	private static void side(GameTestHelper h, ServerPlayer p, net.minecraft.world.phys.Vec3 from, int part, int face, String what) {
		EndoSymClip.Touch t = EndoSymClip.facing(p, from);
		h.assertTrue(t.part() == part && t.face() == face, what + ", not " + t);
	}

	private static ItemStack marked(net.minecraft.world.item.Item item) {
		ItemStack s = new ItemStack(item);
		s.setDamageValue(7);
		s.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("mine"));
		return s;
	}

	private void newborn(GameTestHelper h, boolean full) {
		ServerPlayer p = tony(h);
		BlockPos bench = new BlockPos(3, 2, 5);
		h.setBlock(bench, IronManBlocks.STARK_FABRICATOR.defaultBlockState());
		ItemStack[] wore = { marked(net.minecraft.world.item.Items.DIAMOND_HELMET), marked(net.minecraft.world.item.Items.IRON_CHESTPLATE), marked(net.minecraft.world.item.Items.GOLDEN_LEGGINGS), marked(net.minecraft.world.item.Items.LEATHER_BOOTS) };
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], wore[i].copy());
		}
		if (full) {
			for (int i = 0; i < 36; i++) {
				p.getInventory().items.set(i, new ItemStack(Blocks.STONE, 64));
			}
		}
		h.assertTrue(EndoSymSuit.hatch(p, pieces(), h.absolutePos(bench)), "out it comes");
		h.assertTrue(EndoSymSuit.home(p) != null && !EndoSymSuit.hatch(p, pieces(), h.absolutePos(bench)), "theirs from now on, and only once");
		h.succeedWhen(() -> {
			p.setOnGround(true);
			h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT) && EndoSymSuit.home(p) == null, "not on yet");
			for (ItemStack w : wore) {
				int kept = (int) p.getInventory().items.stream().filter(s -> ItemStack.matches(s, w)).count();
				int dropped = (int) h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(4), e -> ItemStack.matches(e.getItem(), w)).size();
				h.assertTrue(kept == (full ? 0 : 1) && dropped == (full ? 1 : 0), w + " in the pack " + kept + ", at the feet " + dropped);
			}
			h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(4)).forEach(e -> e.discard());
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}

	/** Just made, it goes on over what they wear; that is all in the pack after it, as it was. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400, batch = "endo_sym_born")
	public void theNewOneTakesThePlaceOfOtherArmour(GameTestHelper h) {
		newborn(h, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400, batch = "endo_sym_born_full")
	public void withAFullPackTheOldArmourLiesAtTheirFeet(GameTestHelper h) {
		newborn(h, true);
	}

	/** Nobody there when it is done: it waits in the Workbench, also through a save, and comes out when they are back. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = "endo_sym_wait")
	public void itWaitsInTheWorkbenchForItsMaker(GameTestHelper h) {
		ServerPlayer p = tony(h);
		BlockPos rel = new BlockPos(3, 2, 5);
		StarkFabricatorBlockEntity be = made(h, p, rel);
		net.minecraft.world.phys.Vec3 here = p.position();
		p.moveTo(here.x, here.y + 40, here.z);
		p.setNoGravity(true);
		h.runAfterDelay(35, () -> {
			h.assertTrue(EndoSymSuit.home(p) == null && lies(be), "nobody near: it stays in its slot");
			var registries = h.getLevel().registryAccess();
			be.loadWithComponents(be.saveWithoutMetadata(registries), registries);
			h.assertTrue(lies(be), "and is saved there");
			p.moveTo(here.x, here.y, here.z);
			h.succeedWhen(() -> {
				h.assertTrue(EndoSymSuit.home(p) != null && !lies(be), "it comes out by itself");
				h.getLevel().getServer().getPlayerList().remove(p);
			});
		});
	}

	private static boolean lies(StarkFabricatorBlockEntity be) {
		for (int o : StarkFabricatorBlockEntity.OUTPUTS) {
			if (be.getItem(o).is(IronManItems.ENDO_SYM_SUIT)) {
				return true;
			}
		}
		return false;
	}

	private static StarkFabricatorBlockEntity made(GameTestHelper h, ServerPlayer p, BlockPos rel) {
		h.setBlock(rel, IronManBlocks.STARK_FABRICATOR.defaultBlockState());
		StarkFabricatorBlockEntity be = (StarkFabricatorBlockEntity) h.getBlockEntity(rel);
		be.setItem(StarkFabricatorBlockEntity.BLUEPRINT_SLOT, new ItemStack(IronManItems.blueprintFor(SUIT)));
		for (ItemStack s : new ItemStack[] { new ItemStack(SymbioteHostItems.SYMBIOTE_VIAL_FILLED), new ItemStack(IronManItems.AI_CORE), new ItemStack(ContagionItems.NANITE_SAMPLE, 8) }) {
			be.insert(s, StarkFabricatorBlockEntity.TRAY);
		}
		be.setSelectedPiece(StarkWorkbench.WHOLE_SUIT);
		var why = be.tryStart(p);
		h.assertTrue(why == null, "starts: " + (why == null ? "" : why.getString()));
		net.minecraft.world.phys.Vec3 here = p.position();
		p.moveTo(here.x, here.y + 40, here.z); // (out of reach meanwhile, or it may come out in the very tick it is done)
		for (int t = 0; t < 6 * 60 * 20 && be.running(); t++) {
			StarkFabricatorBlockEntity.serverTick(h.getLevel(), be.getBlockPos(), h.getLevel().getBlockState(be.getBlockPos()), be);
		}
		p.moveTo(here.x, here.y, here.z);
		return be;
	}

	/** Every time it is worn the Extremis goes, with all it gave; off again it doesn't come back, and a serum is refused and kept while it is on. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void wearingItDrivesOutTheExtremisEveryTime(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Extremis.give(p);
		Undersheath.set(p, true);
		Undersheath.paint(p, 0x3355FF);
		worn(p);
		h.assertTrue(!Extremis.has(p) && !Undersheath.out(p) && Undersheath.colour(p) == Undersheath.GOLD, "all of it is gone");
		h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT) && StarkWorkbench.techLevel(TonyStark.state(p)) >= 0, "the suit stays on");
		ItemStack dose = new ItemStack(IronManItems.EXTREMIS_SERUM);
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, dose);
		p.setOnGround(true);
		dose.use(h.getLevel(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
		h.assertTrue("endo_sym".equals(com.projecthero.mod.ironman.extremis.ExtremisSerumItem.refusal(p)) && !Extremis.has(p) && dose.getCount() == 1, "refused in it, the dose is still there");
		ItemStack[] on = new ItemStack[4];
		for (int i = 0; i < 4; i++) {
			on[i] = p.getItemBySlot(SLOTS[i]);
			p.setItemSlot(SLOTS[i], ItemStack.EMPTY);
		}
		worn(p);
		h.assertTrue(!Extremis.has(p), "taking it off doesn't bring it back");
		Extremis.give(p);
		worn(p);
		h.assertTrue(Extremis.has(p), "taken again it stays while the suit is off");
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], on[i]);
		}
		worn(p);
		h.assertTrue(!Extremis.has(p), "and goes again with the next wear");
		done(h, p);
	}

	/** In a fall H picks it before all others, but not with the virus in them. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aFallDoesNotCostTheExtremis(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.ENDO_SYM_HOME, new EndoSymSuit.Home(pieces(), p.level().dimension(), p.position().add(500, 0, 0), 0f));
		p.getInventory().add(new ItemStack(IronManItems.armor("mark_2", StarkWorkbench.pieceType(1)))); // something else of theirs
		p.moveTo(p.getX(), p.getY() + 60, p.getZ());
		p.setOnGround(false);
		p.setDeltaMovement(0, -1.5, 0);
		p.fallDistance = 20f;
		h.assertTrue(com.projecthero.mod.ironman.entity.SentryCatch.falling(p), "falling");
		h.assertTrue(EndoSymSuit.answers(p), "without the virus it comes");
		Extremis.give(p);
		h.assertTrue(!EndoSymSuit.answers(p), "with it the other suits are asked");
		done(h, p);
	}

	private static void worn(ServerPlayer p) {
		for (int i = 0; i < 10; i++) {
			p.tickCount++;
			EndoSymSuit.tick(p);
		}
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
		float before = EndoSymMoves.metal(p);
		p.invulnerableTime = 0;
		p.hurt(lava, 20f); // (a real hit, all the way through the game's own damage)
		h.assertTrue(Math.abs(EndoSymMoves.metal(p) - before - 8.4f) < 0.1f, "a real hit feeds it too: " + before + " to " + EndoSymMoves.metal(p));
		h.assertTrue(EndoSymMoves.soak(p, p.damageSources().freeze(), 20f) == 20f, "only that kind");
		done(h, p);
	}

	/** v0.18.12: everything that gives spare metal changes the number the HUD shows. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60, batch = "endo_sym_metal")
	public void ironHitsAndKillsGiveSpareMetal(GameTestHelper h) {
		ServerPlayer p = suited(h);
		p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		h.assertTrue(EndoSymMoves.metal(p) == 40f, "it starts at 40: " + EndoSymMoves.metal(p));
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 20));
		p.gameMode.useItem(p, p.level(), p.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
		h.assertTrue(EndoSymMoves.metal(p) == 48f && p.getMainHandItem().getCount() == 19, "an ingot is 8: " + EndoSymMoves.metal(p));
		Mob m = mob(h, p, 3);
		m.hurt(p.damageSources().playerAttack(p), 20f);
		float hit = EndoSymMoves.metal(p);
		h.assertTrue(Math.abs(hit - 49f) < 0.05f, "a hit of 20 is 1: " + hit);
		m.setHealth(1f);
		m.invulnerableTime = 0;
		m.hurt(p.damageSources().thrown(EntityType.SNOWBALL.create(p.level()), p), 20f);
		float kill = EndoSymMoves.metal(p);
		h.assertTrue(kill >= hit + EndoSymMoves.METAL_PER_KILL - 0.05f, "a kill from afar is 6: " + kill);
		h.runAfterDelay(25, () -> {
			h.assertTrue(com.projecthero.mod.ironman.endosym.EndoSymState.of(p).metal() == Math.round(EndoSymMoves.metal(p)), "and everyone is told");
			p.setShiftKeyDown(true);
			p.gameMode.useItem(p, p.level(), p.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
			h.assertTrue(EndoSymMoves.metal(p) == 100f, "sneaking: to the top: " + EndoSymMoves.metal(p));
			p.setShiftKeyDown(false);
			done(h, p);
		});
	}

	/** v0.18.12 Living Jaws: bites, drags, tears a piece out through any armour, and the suit eats it; a snap at the air costs nothing. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 140, batch = "endo_sym_jaws")
	public void theLivingJawsDragAndFeed(GameTestHelper h) {
		ServerPlayer p = suited(h);
		float energy = IronManEnergy.energy(p, SUIT);
		Mob[] bitten = { null };
		float[] near = { 99f }; // (the closest it came: tearing the piece out throws it back again)
		h.onEachTick(() -> { // (not many runAfterDelay inside a runAfterDelay: that can run the outer one twice)
			if (bitten[0] != null) {
				near[0] = Math.min(near[0], bitten[0].distanceTo(p));
			}
		});
		com.projecthero.mod.ironman.ability.era1.EraFourHold.holdForTests(p, G, 10);
		h.runAfterDelay(50, () -> {
			h.assertTrue(TonyStark.abilityReady(p, SUIT, com.projecthero.mod.ironman.ability.era1.EndoSymArsenal.JAWS_ID), "air: soon ready again");
			h.assertTrue(IronManEnergy.energy(p, SUIT) >= energy - 1f && EndoSymMoves.metal(p) == 40f, "and nothing paid or eaten");
			Mob m = mob(h, p, 5);
			m.setNoAi(false);
			m.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
			m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(90.0); // (400 counts as a boss, and those are not dragged)
			m.setHealth(90f);
			m.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
			com.projecthero.mod.ironman.ability.era1.EraFourHold.holdForTests(p, G, 10);
			bitten[0] = m;
			h.runAfterDelay(60, () -> {
				float jaws = com.projecthero.mod.ironman.ability.era1.EndoSymArsenal.JAWS_RIP_DAMAGE;
				h.assertTrue(near[0] < 3f, "dragged close: " + near[0]);
				h.assertTrue(90f - m.getHealth() > jaws + 10f, "bitten and torn: " + (90f - m.getHealth()));
				h.assertTrue(EndoSymMoves.metal(p) >= 40f + com.projecthero.mod.ironman.ability.era1.EndoSymArsenal.JAWS_METAL_RICH, "armour is a good meal: " + EndoSymMoves.metal(p));
				done(h, p);
			});
		});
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
