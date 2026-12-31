package com.projecthero.mod.gametest;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.entity.IronManSuitPartEntity;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.gear.MicroRepeatersItem;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuitCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;
import com.projecthero.mod.ironman.suit.MicroRepeaterPaths;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;
import com.projecthero.mod.ironman.ui.IronManUiLayout;
import com.projecthero.mod.network.IronManSuitListPayload;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user): the Subdermal Micro-Repeaters -- Stark Gear slot only, Mk VI+ only (not the Hulkbuster), the twelve-part
 * timetable (random order, faceplate always last), the full call off a platform (all four real pieces on at the end with the
 * platform's integrity / energy, helmet last, nothing lost or duplicated) and the safety paths (logout / dimension change
 * finish at once, death drops what was on its way, no second call, a partial rack flies in the old way).
 */
public class IronManMicroRepeaterGameTests implements FabricGameTest {
	private static final String MK6 = "mark_2";
	private static final ArmorItem.Type[] TYPES = {
			ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static JsonObject lang;

	private static String t(String key) {
		if (lang == null) {
			try (InputStream in = IronManMicroRepeaterGameTests.class.getResourceAsStream("/assets/projecthero/lang/en_us.json")) {
				lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			} catch (Exception e) {
				throw new IllegalStateException("cannot read en_us.json", e);
			}
		}
		if (!lang.has(key)) {
			throw new IllegalStateException("missing lang key " + key);
		}
		return lang.get(key).getAsString();
	}

	/** v0.18.11: the parts come on from different sides, now and then one past him and back; no turn takes one far off. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void thePartsComeOnFromDifferentSides(GameTestHelper h) {
		Set<MicroRepeaterPaths.Way> seen = EnumSet.noneOf(MicroRepeaterPaths.Way.class);
		for (long seed = 1; seed <= 60; seed++) {
			Set<MicroRepeaterPaths.Way> call = EnumSet.noneOf(MicroRepeaterPaths.Way.class);
			int past = 0;
			for (Part p : MicroRepeaterSchedule.PARTS) {
				call.add(MicroRepeaterPaths.way(p, seed));
				Vec3 on = new Vec3(Math.cos(seed), 0, Math.sin(seed)), turn = MicroRepeaterPaths.turn(p, seed, on, seed * 40f, 1.0);
				h.assertTrue(turn == null || turn.length() < 2.2, p + " turns " + turn + " from its place, seed " + seed);
				if (MicroRepeaterPaths.overshoots(p, seed)) {
					past++;
					h.assertTrue(turn != null && turn.dot(on) > 1, "an overshooting part goes past him");
				}
			}
			h.assertTrue(call.size() >= 3, "only " + call + " in one call, seed " + seed);
			h.assertTrue(past == 1 || past == 2, past + " parts overshoot, seed " + seed);
			seen.addAll(call);
		}
		h.assertTrue(seen.size() == MicroRepeaterPaths.Way.values().length, "every way is used: " + seen);
		h.succeed();
	}

	private static ServerPlayer tony(GameTestHelper h, int x, int z) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		BlockPos at = h.absolutePos(new BlockPos(x, 1, z));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		p.setYRot(0f);
		p.setOnGround(true);
		return p;
	}

	private static void wearRepeaters(ServerPlayer p) {
		StarkGear.setGear(p, new ItemStack(IronManItems.MICRO_REPEATERS));
	}

	private static IronManSuitPlatformBlockEntity rack(GameTestHelper h, ServerPlayer p, String suitId, int x, int z, float integrity,
			int pieces) {
		BlockPos rel = new BlockPos(x, 1, z);
		h.setBlock(rel, IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		IronManSuitPlatformBlockEntity be = (IronManSuitPlatformBlockEntity) h.getBlockEntity(rel);
		be.bindTo(p.getUUID());
		for (int i = 0; i < pieces; i++) {
			ItemStack s = new ItemStack(IronManItems.armor(suitId, TYPES[i]));
			// a full reactor (the call costs power by distance); integrity < 0 = the suit's max
			IronManEnergy.stampStack(s, IronManEnergy.capacity(suitId), integrity >= 0 ? integrity : IronManEnergy.maxIntegrity(suitId));
			be.store(s);
		}
		return be;
	}

	private static boolean wearing(ServerPlayer p, EquipmentSlot s, String suitId) {
		return p.getItemBySlot(s).getItem() instanceof IronManArmorItem a && a.suitId().equals(suitId);
	}

	private static boolean wearingAll(ServerPlayer p, String suitId) {
		for (EquipmentSlot s : SLOTS) {
			if (!wearing(p, s, suitId)) {
				return false;
			}
		}
		return true;
	}

	private static AABB area(GameTestHelper h) {
		return new AABB(h.absolutePos(BlockPos.ZERO)).inflate(48).expandTowards(0, 60, 0);
	}

	/** Every piece of {@code suitId} that exists for {@code p}: worn, carried, racked, in flight, in a courier or dropped nearby. */
	private static int pieces(GameTestHelper h, ServerPlayer p, String suitId, IronManSuitPlatformBlockEntity be) {
		int n = 0;
		for (EquipmentSlot s : SLOTS) {
			n += wearing(p, s, suitId) ? 1 : 0;
		}
		for (ItemStack s : p.getInventory().items) {
			n += s.getItem() instanceof IronManArmorItem a && a.suitId().equals(suitId) ? s.getCount() : 0;
		}
		if (be != null) {
			for (ItemStack s : be.pieces()) {
				n += s.getItem() instanceof IronManArmorItem a && a.suitId().equals(suitId) ? s.getCount() : 0;
			}
		}
		for (ItemStack s : MicroRepeaterCall.inFlight(p)) {
			n += s.getItem() instanceof IronManArmorItem a && a.suitId().equals(suitId) ? 1 : 0;
		}
		for (IronManSuitPartEntity c : h.getLevel().getEntitiesOfClass(IronManSuitPartEntity.class, area(h), e -> e.ownerEntityId() == p.getId())) {
			n += c.piece().getItem() instanceof IronManArmorItem a && a.suitId().equals(suitId) ? 1 : 0;
		}
		for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, area(h))) {
			n += e.getItem().getItem() instanceof IronManArmorItem a && a.suitId().equals(suitId) ? e.getItem().getCount() : 0;
		}
		return n;
	}

	// ------------------------------------------------------------------ the gear slot only

	@GameTest(template = EMPTY_STRUCTURE)
	public void repeatersGoInTheGearSlotOnly(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		ItemStack rep = new ItemStack(IronManItems.MICRO_REPEATERS);
		h.assertTrue(rep.getItem() instanceof MicroRepeatersItem, "the item exists");
		h.assertTrue(StarkGear.isGear(rep), "it is Stark Gear (the Shift + N slot takes it)");
		h.assertFalse(rep.getItem() instanceof ArmorItem, "it is no armour piece");
		h.assertTrue(p.getEquipmentSlotForItem(rep) == EquipmentSlot.MAINHAND, "it never equips into an armour slot");
		h.assertTrue(rep.getMaxStackSize() == 1 && !rep.isDamageableItem(), "one per stack, never wears out");
		// right-click puts it in the gear slot (and swaps what was there into the hand)
		StarkGearV0177GameTests.wearRepeaters(p);
		p.setItemInHand(InteractionHand.MAIN_HAND, rep.copy());
		var result = rep.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
		h.assertTrue(StarkGear.hasRepeaters(p), "right-click wears them in the Stark Gear slot");
		h.assertTrue(result.getObject().getItem() instanceof MicroRepeatersItem, "the pair that was worn comes back into the hand");
		h.assertTrue(StarkGear.canCall(p), "with them on, suits can be called");
		// a recipe
		h.assertTrue(h.getLevel().getRecipeManager().byKey(com.projecthero.mod.ProjectHeroMod.id("micro_repeaters")).isPresent(),
				"craftable");
		h.succeed();
	}

	// ------------------------------------------------------------------ Mk VI and later only

	@GameTest(template = EMPTY_STRUCTURE)
	public void repeatersCallMarkSixAndLaterOnly(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		for (String id : new String[] { "mark_2", "mark_6", "mark_vii", "mark_9", "mark_11", "mark_12", "mark_14", "mark_15" }) {
			h.assertTrue(IronManSuits.byId(id) != null, "suit exists: " + id);
			h.assertTrue(StarkGear.canCall(p, id), "the repeaters call " + id);
		}
		for (String id : new String[] { "mark_1", "mark_1_v2", "mark_iii", "mark_4", "mark_v", "mark_8" }) {
			h.assertFalse(StarkGear.canCall(p, id), "v0.17.7 (user): the repeaters do not call " + id);
			h.assertFalse(MicroRepeaterCall.callable(id), "not in twelve parts either: " + id);
		}
		// plain C with nothing Mk VI+ in reach: refused with a message, and C does nothing else
		h.assertTrue(IronManSuitCall.repeaterCall(p), "C belongs to the repeaters");
		h.assertFalse(MicroRepeaterCall.active(p), "but nothing comes");
		for (String k : new String[] { "message.projecthero.micro_repeaters.mk6_only", "message.projecthero.micro_repeaters.none",
				"message.projecthero.micro_repeaters.sealed_in", "message.projecthero.micro_repeaters.on" }) {
			h.assertTrue(IronManUiLayout.approxWidth(t(k)) <= 320, "action-bar message fits: " + k);
		}
		for (String k : new String[] { "item.projecthero.micro_repeaters.tooltip", "item.projecthero.micro_repeaters.tooltip2",
				"item.projecthero.micro_repeaters.tooltip3", "item.projecthero.micro_repeaters.tooltip4" }) {
			h.assertTrue(IronManUiLayout.approxWidth(t(k)) <= 230, "short tooltip: " + k);
		}
		h.assertTrue(IronManUiLayout.approxWidth(t("screen.projecthero.suit_call.repeaters_mk6_only")) <= 120, "greyed card line fits");
		h.assertTrue(t("projecthero.guide.iron_man.micro_repeaters.body").contains("faceplate is always last"), "the guide explains it");
		h.assertTrue(IronManUiLayout.approxWidth(t("screen.projecthero.suit_call.repeaters_mk6_only")) > 0, "card line exists");
		t("projecthero.jei.micro_repeaters");
		for (Part part : MicroRepeaterSchedule.PARTS) {
			t(part.langKey());
		}
		h.succeed();
	}

	// ------------------------------------------------------------------ the timetable

	/** v0.18.11: nothing is on a clock -- what has landed, and when, is all there is to a call's timing. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void eachPartBuildsOnFromTheMomentItLanded(GameTestHelper h) {
		h.assertTrue(MicroRepeaterSchedule.COUNT == 12, "twelve parts");
		int[] none = new int[12];
		java.util.Arrays.fill(none, -1);
		MicroRepeaterSchedule.Timing t = new MicroRepeaterSchedule.Timing(MicroRepeaterSchedule.KIND_PLATFORM, false, none, new boolean[12]);
		for (Part q : MicroRepeaterSchedule.PARTS) {
			h.assertFalse(t.landed(q), "nothing has landed");
			h.assertTrue(t.done(q) > 100_000 && t.unfold(q, 5000f) == 0f, "and nothing builds on by itself, however long it takes");
		}
		int[] at = none.clone();
		at[Part.RIGHT_BOOT.ordinal()] = 700;
		at[Part.LEFT_BOOT.ordinal()] = 731;
		boolean[] fast = new boolean[12];
		fast[Part.LEFT_BOOT.ordinal()] = true;
		t = new MicroRepeaterSchedule.Timing(MicroRepeaterSchedule.KIND_PLATFORM, false, at, fast);
		h.assertTrue(t.done(Part.RIGHT_BOOT) == 700 + MicroRepeaterSchedule.LATCH_TICKS + MicroRepeaterSchedule.UNFOLD_TICKS, "18 ticks from its own landing");
		h.assertTrue(t.done(Part.LEFT_BOOT) == 731 + MicroRepeaterSchedule.RESCUE_LATCH + MicroRepeaterSchedule.RESCUE_UNFOLD, "a rescue part in 6");
		h.assertTrue(t.equipAt(EquipmentSlot.FEET) == Math.max(t.done(Part.RIGHT_BOOT), t.done(Part.LEFT_BOOT)), "the boots go on with the second one");
		h.assertTrue(t.equipAt(EquipmentSlot.CHEST) > 100_000 && t.total() > 100_000, "the rest is still out there");
		h.succeed();
	}

	// ------------------------------------------------------------------ the whole call

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void theCallBuildsTheWholeSuitOnHelmetLast(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		IronManSuitPlatformBlockEntity be = rack(h, p, MK6, 1, 6, 600f, 4);
		float energyBefore = be.suitEnergy();
		h.assertTrue(Math.abs(be.suitIntegrity() - 600f) < 0.5f, "the rack holds a damaged Mk VI (600)");
		IronManSuitCall.execute(p, MK6, IronManSuitListPayload.SOURCE_PLATFORM);
		h.assertTrue(MicroRepeaterCall.active(p), "the repeater call starts");
		var suit = IronManSuits.byId(MK6);
		double dist = Vec3.atCenterOf(be.getBlockPos()).distanceTo(p.position());
		float expected = Math.max(0f, energyBefore - MicroRepeaterCall.costFraction(suit, dist) * suit.energyCapacity());
		h.assertTrue(Math.abs(IronManEnergy.energy(p, MK6) - expected) < 1f, "the rack's energy, less the distance cost, becomes the worn suit's");
		h.assertTrue(expected < energyBefore || suit.energyCapacity() <= 0f, "the call cost something");
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, MK6) - 600f) < 1f, "and its integrity");
		h.assertTrue(be.isEmptyPlatform(), "the real pieces leave the platform at once");
		h.assertTrue(pieces(h, p, MK6, be) == 4, "all four are in flight (on the player)");
		h.assertTrue(h.getLevel().getEntitiesOfClass(IronManSuitPartEntity.class, area(h)).isEmpty(), "no old couriers");
		MicroRepeaterCall.State st = MicroRepeaterCall.state(p);
		h.assertTrue(st.kind() == MicroRepeaterSchedule.KIND_PLATFORM && st.platform().isPresent(), "the suit steps off its platform");
		for (EquipmentSlot s : SLOTS) {
			h.assertFalse(wearing(p, s, MK6), "nothing is worn yet");
		}
		h.assertTrue(IronManSuitUpManager.inTransition(p), "the suit-up transition holds abilities / slots");
		long[] wornAt = { -1, -1, -1, -1 };
		h.onEachTick(() -> {
			for (int i = 0; i < 4; i++) {
				if (wornAt[i] < 0 && wearing(p, SLOTS[i], MK6)) {
					wornAt[i] = h.getLevel().getGameTime();
				}
			}
			h.assertTrue(pieces(h, p, MK6, be) == 4, "never a piece lost or duplicated");
			nothingInsideABlock(h, p);
		});
		h.succeedWhen(() -> {
			h.assertTrue(wearingAll(p, MK6), "all four pieces on");
			h.assertFalse(MicroRepeaterCall.active(p), "the call is over");
			h.assertFalse(IronManSuitUpManager.inTransition(p), "the suit-up finished");
			h.assertTrue(wornAt[0] >= wornAt[1] && wornAt[0] >= wornAt[2] && wornAt[0] >= wornAt[3], "the helmet (faceplate) went on last");
			h.assertTrue(Math.abs(IronManEnergy.integrity(p, MK6) - 600f) < 1f, "integrity kept: " + IronManEnergy.integrity(p, MK6));
			h.assertTrue(MicroRepeaterCall.inFlight(p).stream().allMatch(ItemStack::isEmpty), "nothing left in flight");
			h.assertTrue(StarkGear.hasRepeaters(p), "the repeaters are not used up");
		});
	}

	/** Every part in the air is clear of every block, as the game itself sees it. */
	private static void nothingInsideABlock(GameTestHelper h, ServerPlayer p) {
		var f = MicroRepeaterCall.flight(p);
		if (f != null) {
			for (var box : f.boxes()) {
				h.assertTrue(h.getLevel().noBlockCollision(null, box.deflate(1e-4)), "a part is inside a block: " + box);
			}
		}
	}

	/** A wall right across the arena, with a floor under everything (the arena's own ground is a block lower). */
	private static void wall(GameTestHelper h, int z, net.minecraft.world.level.block.Block b) {
		for (int x = 0; x < 8; x++) {
			for (int k = 0; k < 8; k++) {
				h.setBlock(new BlockPos(x, 0, k), b);
			}
		}
		for (int x = 0; x < 8; x++) {
			for (int y = 1; y < 8; y++) {
				h.setBlock(new BlockPos(x, y, z), b);
			}
		}
	}

	/** The player's side of that wall as a closed room. */
	private static void room(GameTestHelper h) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 3; z++) {
				h.setBlock(new BlockPos(x, 5, z), net.minecraft.world.level.block.Blocks.STONE);
				for (int y = 1; y < 5; y++) {
					if (x == 0 || x == 7 || z == 0) {
						h.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.STONE);
					}
				}
			}
		}
	}

	/** v0.18.11: somebody flying about (faster than half a block a tick) is caught up with and locked on to just the same. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void thePartsLockOnToAPlayerFlyingRound(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		IronManSuitPlatformBlockEntity be = rack(h, p, "mark_6", 4, 6, -1, 4);
		IronManSentinelGameTests.openAbove(h.getLevel(), be.getBlockPos());
		IronManSentinelGameTests.openAbove(h.getLevel(), be.getBlockPos().north());
		Vec3 mid = p.position().add(3, 20, 3);
		int[] t = { 0 };
		h.onEachTick(() -> { // round and round at 0.7 a tick, over the arena
			double a = t[0]++ * 0.7 / 6;
			p.setPos(mid.x + Math.cos(a) * 6, mid.y, mid.z + Math.sin(a) * 6);
			p.setOnGround(false);
			p.fallDistance = 0f;
		});
		MicroRepeaterCall.forceSituation(p, MicroRepeaterSchedule.CALM);
		h.assertTrue(MicroRepeaterCall.start(p, IronManSuits.byId("mark_6"), be), "the call starts");
		h.succeedWhen(() -> {
			h.assertTrue(wearingAll(p, "mark_6") && !MicroRepeaterCall.active(p), "all of it is on");
			h.assertTrue(pieces(h, p, "mark_6", be) == 4, "four pieces");
			MicroRepeaterCall.forceSituation(p, null);
		});
	}

	/** v0.18.11: a whole suit (Sentry Mode) in one piece through a window two blocks high: it breaks both panes and touches nothing else. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
	public void aWholeSuitComesThroughATallWindow(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wall(h, 3, net.minecraft.world.level.block.Blocks.STONE);
		room(h);
		for (int y = 1; y < 3; y++) {
			h.setBlock(new BlockPos(5, y, 3), net.minecraft.world.level.block.Blocks.GLASS);
		}
		var level = h.getLevel();
		var flight = com.projecthero.mod.ironman.suit.flight.SuitFlight.whole(p, h.absoluteVec(new Vec3(2.5, 1, 6.5)), 0f);
		h.assertTrue(flight != null, "it sets off");
		boolean[] there = { false };
		h.onEachTick(() -> {
			if (!there[0]) {
				there[0] = flight.tickWhole(p, p.position());
				h.assertTrue(level.noCollision(null, flight.boxes().get(0).deflate(1.0e-3)), "never inside a block");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(there[0], "it is there");
			h.assertBlockPresent(net.minecraft.world.level.block.Blocks.AIR, new BlockPos(5, 1, 3));
			h.assertBlockPresent(net.minecraft.world.level.block.Blocks.AIR, new BlockPos(5, 2, 3));
		});
	}

	/** v0.18.11 (user: "not fly through blocks in order to get to you"): walled off, the parts wait; a gap opens and in they come. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000)
	public void walledOffThePartsWaitAndComeInThroughTheFirstGap(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		IronManSuitPlatformBlockEntity be = rack(h, p, "mark_6", 4, 6, -1, 4);
		MicroRepeaterCall.start(p, IronManSuits.byId("mark_6"), be);
		h.assertTrue(MicroRepeaterCall.active(p), "the call starts");
		wall(h, 3, net.minecraft.world.level.block.Blocks.STONE);
		room(h);
		long t0 = h.getLevel().getGameTime();
		boolean[] open = { false };
		h.onEachTick(() -> {
			nothingInsideABlock(h, p);
			h.assertTrue(pieces(h, p, "mark_6", be) == 4, "four pieces at every moment");
			if (!open[0]) {
				MicroRepeaterCall.State st = MicroRepeaterCall.state(p);
				h.assertTrue(st != null && st.landed().stream().allMatch(v -> v < 0), "nothing gets through a wall");
				if (h.getLevel().getGameTime() - t0 > 200) {
					open[0] = true;
					h.setBlock(new BlockPos(6, 2, 3), net.minecraft.world.level.block.Blocks.AIR); // one block
				}
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(open[0] && wearingAll(p, "mark_6") && !MicroRepeaterCall.active(p), "all of it came in through the gap");
			h.assertTrue(pieces(h, p, "mark_6", be) == 4, "four pieces");
		});
	}

	/** A suit shut in on every side can't set off: refused, and it stays where it is. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aSuitWalledInIsRefused(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		IronManSuitPlatformBlockEntity be = rack(h, p, "mark_6", 4, 6, -1, 4);
		wall(h, 3, net.minecraft.world.level.block.Blocks.STONE);
		for (int x = 0; x < 8; x++) {
			for (int z = 4; z < 8; z++) {
				h.setBlock(new BlockPos(x, 7, z), net.minecraft.world.level.block.Blocks.STONE);
			}
		}
		for (int y = 1; y < 8; y++) {
			for (int k = 0; k < 8; k++) {
				h.setBlock(new BlockPos(k, y, 7), net.minecraft.world.level.block.Blocks.STONE);
				if (k > 3) {
					h.setBlock(new BlockPos(0, y, k), net.minecraft.world.level.block.Blocks.STONE);
					h.setBlock(new BlockPos(7, y, k), net.minecraft.world.level.block.Blocks.STONE);
				}
			}
		}
		h.assertFalse(MicroRepeaterCall.start(p, IronManSuits.byId("mark_6"), be), "no way out: refused");
		h.assertTrue(be.isFull() && !MicroRepeaterCall.active(p), "it stays on its platform");
		h.succeed();
	}

	// ------------------------------------------------------------------ safety

	@GameTest(template = EMPTY_STRUCTURE)
	public void logoutOrDimensionChangeFinishesTheCallAtOnce(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		IronManSuitPlatformBlockEntity be = rack(h, p, "mark_vii", 1, 6, 900f, 4);
		IronManSuitCall.execute(p, "mark_vii", IronManSuitListPayload.SOURCE_PLATFORM);
		h.assertTrue(MicroRepeaterCall.active(p), "the call runs");
		// a second call while it runs takes nothing
		IronManSuitPlatformBlockEntity other = rack(h, p, "mark_9", 6, 1, -1, 4);
		IronManSuitCall.execute(p, "mark_9", IronManSuitListPayload.SOURCE_PLATFORM);
		h.assertTrue(other.isFull(), "no second call while one runs");
		// the DISCONNECT / AFTER_PLAYER_CHANGE_WORLD / JOIN hooks all run this
		MicroRepeaterCall.finishNow(p);
		h.assertTrue(wearingAll(p, "mark_vii"), "everything still on its way goes on");
		h.assertFalse(MicroRepeaterCall.active(p), "the call is cleared");
		h.assertTrue(pieces(h, p, "mark_vii", be) == 4, "exactly four pieces");
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, "mark_vii") - 900f) < 1f, "integrity kept");
		MicroRepeaterCall.finishNow(p);
		h.assertTrue(pieces(h, p, "mark_vii", be) == 4, "a second finish does nothing");
		h.succeed();
	}

	/** Fabric tells of a log-out on the network's thread: nothing may be handed over there (it was how a fifth piece came about). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aLogoutHandsThePiecesOverOnceOnTheServerThread(GameTestHelper h) throws Exception {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		IronManSuitPlatformBlockEntity be = rack(h, p, "mark_vii", 1, 6, 900f, 4);
		IronManSuitCall.execute(p, "mark_vii", IronManSuitListPayload.SOURCE_PLATFORM);
		h.assertTrue(MicroRepeaterCall.active(p), "the call runs");
		Thread net = new Thread(() -> MicroRepeaterCall.loggedOut(h.getLevel().getServer(), p));
		net.start();
		net.join(5000);
		h.assertTrue(MicroRepeaterCall.active(p) && !wearingAll(p, "mark_vii"), "nothing moves off the server thread");
		h.assertTrue(pieces(h, p, "mark_vii", be) == 4, "four pieces, still on their way");
		// saved like this and back again: JOIN puts them on, once
		net.minecraft.nbt.CompoundTag saved = p.saveWithoutId(new net.minecraft.nbt.CompoundTag());
		ServerPlayer back = tony(h, 3, 3);
		back.load(saved);
		h.assertTrue(MicroRepeaterCall.inFlight(back).stream().filter(s -> !s.isEmpty()).count() == 4, "the pieces are saved on the player");
		MicroRepeaterCall.finishNow(back);
		MicroRepeaterCall.finishNow(back);
		h.assertTrue(wearingAll(back, "mark_vii") && pieces(h, back, "mark_vii", be) == 4, "back with exactly four pieces");
		h.assertTrue(back.getInventory().items.stream().noneMatch(s -> s.getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem), "none in the pack");
		MicroRepeaterCall.finishNow(p);
		h.succeed();
	}

	/** The item reaches a client after the call's state, or before it: at no moment do neither the parts nor the armour show. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void thePartsAreDrawnUntilTheWornPieceShows(GameTestHelper h) {
		h.assertFalse(MicroRepeaterSchedule.takenOver(false, true, false, 0, 1f), "item first: the parts go on until the call says worn");
		h.assertFalse(MicroRepeaterSchedule.takenOver(true, false, false, 0, 0f), "state first: the item isn't here yet");
		h.assertFalse(MicroRepeaterSchedule.takenOver(true, false, false, 20, 0f), "...even a second late");
		h.assertFalse(MicroRepeaterSchedule.takenOver(true, true, true, 1, 0f), "here, but not drawn yet");
		h.assertTrue(MicroRepeaterSchedule.takenOver(true, true, true, 4, 1f), "drawn whole: the armour has it");
		h.assertTrue(MicroRepeaterSchedule.takenOver(true, false, true, 10, 0f), "taken off again: no ghost parts");
		h.assertTrue(MicroRepeaterSchedule.takenOver(true, false, false, MicroRepeaterSchedule.ITEM_LATE + 1, 0f), "never came: no ghost parts");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void deathMidCallSendsTheSuitBackToItsPlatform(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		h.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(false, h.getLevel().getServer());
		wearRepeaters(p);
		IronManSuitPlatformBlockEntity be = rack(h, p, MK6, 1, 6, -1, 4);
		IronManSuitCall.execute(p, MK6, IronManSuitListPayload.SOURCE_PLATFORM);
		// wait until at least one piece is on but the helmet is not
		boolean[] died = { false };
		h.succeedWhen(() -> {
			h.assertFalse(died[0], "(the death step runs once)");
			boolean some = wearing(p, EquipmentSlot.CHEST, MK6) || wearing(p, EquipmentSlot.LEGS, MK6) || wearing(p, EquipmentSlot.FEET, MK6);
			h.assertTrue(some, "a piece is on");
			h.assertFalse(wearing(p, EquipmentSlot.HEAD, MK6), "the helmet is not yet");
			int flying = (int) MicroRepeaterCall.inFlight(p).stream().filter(s -> !s.isEmpty()).count();
			died[0] = true;
			MicroRepeaterCall.onDeath(p);
			h.assertFalse(MicroRepeaterCall.active(p), "the call is cleared");
			h.assertTrue(MicroRepeaterCall.inFlight(p).stream().allMatch(ItemStack::isEmpty), "nothing left on the player's store");
			int racked = 0;
			for (ItemStack s : be.pieces()) {
				racked += s.getItem() instanceof IronManArmorItem a && a.suitId().equals(MK6) ? 1 : 0;
			}
			h.assertTrue(racked == flying && flying > 0, "v0.17.7 (user): what was on its way is back on its platform (" + racked + ")");
			h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, area(h),
					e -> e.getItem().getItem() instanceof IronManArmorItem a && a.suitId().equals(MK6)).isEmpty(), "nothing dropped");
			h.assertTrue(pieces(h, p, MK6, be) == 4, "four pieces in all");
		});
	}

	// ------------------------------------------------------------------ v0.17.7 round 2: distance, sentries, keys

	@GameTest(template = EMPTY_STRUCTURE)
	public void distanceSetsTheCostTheTravelAndTheEta(GameTestHelper h) {
		h.assertTrue(Math.abs(MicroRepeaterSchedule.costFraction(0) - 0.03f) < 1e-4f, "3% at the door");
		h.assertTrue(Math.abs(MicroRepeaterSchedule.costFraction(400) - 0.13f) < 1e-4f, "+1% per 40 blocks");
		h.assertTrue(MicroRepeaterSchedule.costFraction(100000) == MicroRepeaterSchedule.COST_MAX, "capped at 30%");
		int near = MicroRepeaterSchedule.etaTicks(false, 6), far = MicroRepeaterSchedule.etaTicks(false, 1000);
		h.assertTrue(near >= 90 && near <= 160, "a suit next to you takes about 5-7 s (" + near + ")");
		h.assertTrue(Math.abs(MicroRepeaterSchedule.etaTicks(false, 1022) - far - 10) <= 1, "22 more blocks = half a second more");
		h.assertTrue(MicroRepeaterSchedule.etaTicks(false, 5000) - far > 1500, "no cap: it really flies all the way");
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		IronManSuitPlatformBlockEntity be = rack(h, p, "mark_6", 1, 6, -1, 0);
		for (ArmorItem.Type t : TYPES) {
			ItemStack s = new ItemStack(IronManItems.armor("mark_6", t));
			IronManEnergy.stampStack(s, IronManEnergy.capacity("mark_6") * 0.02f, IronManEnergy.maxIntegrity("mark_6"));
			be.store(s);
		}
		IronManSuitCall.execute(p, "mark_6", IronManSuitListPayload.SOURCE_PLATFORM);
		h.assertFalse(MicroRepeaterCall.active(p), "2% power cannot pay the 3% trip");
		h.assertTrue(be.isFull(), "and the suit stays on its rack");
		h.assertTrue(IronManUiLayout.approxWidth(t("message.projecthero.micro_repeaters.low_power")) <= 320, "refusal fits");
		h.assertTrue(IronManUiLayout.approxWidth(t("message.projecthero.micro_repeaters.sealed_in")) <= 320, "the shut-in line fits");
		h.assertTrue(IronManUiLayout.approxWidth(String.format("%s %sm %ss", t("screen.projecthero.suit_call.repeater_sentry"),
				"1000", "34")) <= IronManUiLayout.CARD_INFO_W - 6, "the card's where / ETA / cost line fits");
		h.assertTrue(IronManUiLayout.approxWidth(t("screen.projecthero.suit_call.repeater_low_power")) <= IronManUiLayout.CARD_INFO_W - 6,
				"the low-power line fits");
		h.succeed();
	}

	/** v0.18.11 (user: "make the armour break off one piece at a time"): outside in, a covered part never first, about a second and a half. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theSuitComesUndoneFromTheOutsideIn(GameTestHelper h) {
		java.util.Set<String> orders = new java.util.HashSet<>();
		for (long seed = 0; seed < 200; seed++) {
			double a = seed * 0.7;
			var out = MicroRepeaterSchedule.leaving(seed, seed * 33f, Math.cos(a), Math.sin(a), false);
			Part[] o = out.stream().map(MicroRepeaterSchedule.Leaving::part).toArray(Part[]::new);
			orders.add(java.util.Arrays.toString(o));
			h.assertTrue(java.util.Set.of(o).size() == 12, "every part once");
			for (int i = 1; i < 12; i++) {
				int gap = out.get(i).at() - out.get(i - 1).at();
				h.assertTrue(gap >= 1 && gap <= 5, "one after another, seed " + seed + " gap " + gap);
			}
			h.assertTrue(out.get(11).at() <= 32, "all gone in time, seed " + seed + ": " + out.get(11).at());
			h.assertTrue(idx(o, Part.RIGHT_GAUNTLET) < idx(o, Part.RIGHT_SHOULDER) && idx(o, Part.LEFT_GAUNTLET) < idx(o, Part.LEFT_SHOULDER), "gauntlet off before its shoulder");
			h.assertTrue(idx(o, Part.HELMET) < idx(o, Part.FACEPLATE), "the helmet's back before the faceplate");
			h.assertTrue(Math.min(idx(o, Part.CHEST), idx(o, Part.BACK)) > Math.min(idx(o, Part.RIGHT_SHOULDER), idx(o, Part.LEFT_SHOULDER)), "a shoulder before the chest");
			h.assertTrue(idx(o, Part.RIGHT_HIP) < idx(o, Part.RIGHT_BOOT) && idx(o, Part.LEFT_HIP) < idx(o, Part.LEFT_BOOT), "hips before boots");
			var rush = MicroRepeaterSchedule.leaving(seed, 0f, 1, 0, true);
			for (int i = 0; i < 4; i++) {
				h.assertTrue(rush.get(i).at() == 0 && java.util.List.of(MicroRepeaterSchedule.RESCUE_PARTS).contains(rush.get(i).part()), "a fall: boots and gauntlets at once");
			}
			h.assertTrue(rush.size() == 12 && rush.get(11).at() <= 9, "and the rest right behind them");
		}
		h.assertTrue(orders.size() > 20, "never the same show twice: " + orders.size());
		h.succeed();
	}

	/** ...and for real: the suit loses its parts one by one, what is left of it moves on, and nothing stays behind. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void aCalledSentryShedsItsPartsOneByOne(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		var sentry = sentryOut(p, "mark_6");
		int[] last = { 12 }, steps = { 0 };
		boolean[] called = { false };
		h.onEachTick(() -> {
			if (!called[0]) {
				if (MicroRepeaterCall.sentryCallable(p, sentry)) {
					called[0] = MicroRepeaterCall.callSentry(p, sentry);
				}
				return;
			}
			var f = MicroRepeaterCall.flight(p);
			if (f == null) {
				return;
			}
			int on = (int) java.util.Arrays.stream(MicroRepeaterSchedule.PARTS).filter(f::held).count();
			h.assertTrue(on <= last[0] && last[0] - on <= 2, "a part or two at a time, never the whole suit at once: " + last[0] + " -> " + on);
			steps[0] += on < last[0] ? 1 : 0;
			last[0] = on;
			nothingInsideABlock(h, p);
		});
		h.succeedWhen(() -> {
			h.assertTrue(called[0] && last[0] == 0 && steps[0] >= 9, "all parts left, one by one: " + steps[0]);
			h.assertTrue(wearingAll(p, "mark_6") && !MicroRepeaterCall.active(p), "and the suit is on");
			h.assertTrue(pieces(h, p, "mark_6", null) == 4, "exactly four pieces");
		});
	}

	/** Put {@code suitId} on {@code p} whole and step out into Sentry Mode; returns the sentry. */
	private static com.projecthero.mod.ironman.entity.IronManSentryEntity sentryOut(ServerPlayer p, String suitId) {
		for (int i = 0; i < 4; i++) {
			ItemStack s = new ItemStack(IronManItems.armor(suitId, TYPES[i]));
			p.setItemSlot(SLOTS[i], s);
		}
		TonyStark.setActiveSuit(p, suitId);
		IronManEnergy.setEnergy(p, suitId, IronManEnergy.capacity(suitId));
		IronManEnergy.setIntegrity(p, suitId, 1000f);
		return com.projecthero.mod.ironman.entity.IronManSentryEntity.deploy(p);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void cCallsTheSentryYouSteppedOutOfBackInTwelveParts(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		var sentry = sentryOut(p, "mark_6");
		h.assertTrue(sentry != null, "stepped out into Sentry Mode");
		IronManSuitPlatformBlockEntity other = rack(h, p, "mark_9", 6, 1, -1, 4);
		boolean[] called = { false };
		h.onEachTick(() -> {
			if (!called[0] && MicroRepeaterCall.sentryCallable(p, sentry)) {
				called[0] = true;
				h.assertTrue(MicroRepeaterCall.sentries(p).contains(sentry), "listed as callable");
				var opts = IronManSuitCall.repeaterOptions(p);
				h.assertTrue(opts.stream().anyMatch(o -> o.source() == IronManSuitListPayload.SOURCE_SENTRY && o.suitId().equals("mark_6")),
						"the picker lists the sentry");
				h.assertTrue(opts.stream().anyMatch(o -> o.source() == IronManSuitListPayload.SOURCE_PLATFORM && o.suitId().equals("mark_9")),
						"and the racked suit");
				// H held: the picker, nothing called
				IronManSuitCall.openHList(p);
				h.assertFalse(MicroRepeaterCall.active(p) || sentry.isRemoved(), "holding H opens the picker, it calls nothing itself");
				// C: that sentry comes back
				h.assertTrue(IronManSuitCall.repeaterKey(p), "C belongs to the repeaters");
				h.assertTrue(MicroRepeaterCall.active(p), "C calls the sentry back");
				h.assertTrue(sentry.isRemoved(), "the sentry is gone -- its pieces are in flight");
				h.assertTrue(MicroRepeaterCall.state(p).sentry(), "a sentry close by comes apart where it stands");
				h.assertTrue(MicroRepeaterCall.inFlight(p).stream().filter(s -> !s.isEmpty()).count() == 4, "all four in flight");
				h.assertTrue(other.isFull(), "the racked suit stays where it is");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(called[0], "called");
			h.assertTrue(wearingAll(p, "mark_6") && !MicroRepeaterCall.active(p), "the Centurion is back on");
			h.assertTrue(pieces(h, p, "mark_6", null) == 4, "exactly four pieces");
			h.assertTrue(Math.abs(IronManEnergy.integrity(p, "mark_6") - 1000f) < 20f, "the sentry's integrity came with it");
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void cWithEverySuitRackedOpensThePicker(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		IronManSuitPlatformBlockEntity be = rack(h, p, MK6, 1, 6, -1, 4);
		h.assertTrue(IronManSuitCall.repeaterKey(p), "C belongs to the repeaters");
		h.assertFalse(MicroRepeaterCall.active(p), "no sentry out: C opens the picker rather than calling");
		h.assertTrue(be.isFull(), "the suit waits for a pick");
		IronManSuitCall.execute(p, MK6, IronManSuitListPayload.SOURCE_PLATFORM);
		h.assertTrue(MicroRepeaterCall.active(p), "the pick calls it");
		h.assertTrue(IronManSuitCall.repeaterKey(p), "C again mid-call");
		h.assertTrue(pieces(h, p, MK6, be) == 4, "does nothing twice");
		StarkGear.setGear(p, ItemStack.EMPTY);
		MicroRepeaterCall.finishNow(p);
		h.assertFalse(IronManSuitCall.repeaterKey(p), "without the repeaters C is the usual C");
		h.succeed();
	}

	// ------------------------------------------------------------------ v0.17.7 round 4: situational order + early abilities

	private static int idx(Part[] o, Part p) {
		for (int i = 0; i < o.length; i++) {
			if (o[i] == p) {
				return i;
			}
		}
		return -1;
	}

	/**
	 * v0.18.7 (user: animations for which piece flies in next, and the body reacting to each one): the body's anticipation follows
	 * {@code Timing.next} and its impacts {@code impactWeight}. The next part steps through every part once in landing order, changes
	 * only at a landing tick, ends with the faceplate, and the chest / back hit hardest -- in every situation, rushed and rescued too.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theNextPartStepsThroughTheLandingsAndTheChestHitsHardest(GameTestHelper h) {
		for (int sit = 0; sit <= 3; sit++) {
			for (int variant = 0; variant < 3; variant++) {
				Part[] order = MicroRepeaterSchedule.situationalOrder(sit, variant);
				boolean rush = variant == 1;
				int[] at = new int[12];
				for (int i = 0; i < 12; i++) {
					at[order[i].ordinal()] = 30 + i * (rush ? MicroRepeaterSchedule.RUSH_GAP : MicroRepeaterSchedule.ARRIVAL_GAP) + (i == 11 ? 20 : 0);
				}
				MicroRepeaterSchedule.Timing t = new MicroRepeaterSchedule.Timing(MicroRepeaterSchedule.KIND_PLATFORM, rush, at, new boolean[12]);
				List<Part> seen = new java.util.ArrayList<>();
				Part prev = null;
				for (int age = 0; age <= t.total() + 2; age++) {
					Part n = t.next(age);
					if (n != prev) {
						if (prev != null) {
							// a step only happens on the tick the previous one landed (step size: one landing at a time)
							h.assertTrue(t.arrive(prev) == age, "next changes only when " + prev + " lands (" + sit + "/" + variant + ")");
							for (Part q : MicroRepeaterSchedule.PARTS) {
								if (q != prev && t.arrive(q) == age && !seen.contains(q)) {
									seen.add(q); // landed on the same tick as prev (a rescued part can share a tick)
								}
							}
						}
						if (n != null) {
							h.assertFalse(seen.contains(n), n + " comes next only once");
							seen.add(n);
						}
						prev = n;
					}
					if (n != null) {
						h.assertTrue(t.arrive(n) > age && t.sinceLatch(n, age) < 0f, "next has not landed yet");
					}
				}
				h.assertTrue(seen.size() == 12 && EnumSet.copyOf(seen).size() == 12, "every part is next once (" + sit + "/" + variant + ")");
				h.assertTrue(seen.get(11) == Part.FACEPLATE, "the faceplate is the last part waited for");
				h.assertTrue(t.next(t.total()) == null, "nothing comes after the faceplate");
				for (int i = 1; i < 12; i++) {
					h.assertTrue(t.arrive(seen.get(i)) >= t.arrive(seen.get(i - 1)), "landing order");
				}
			}
		}
		for (Part p : MicroRepeaterSchedule.PARTS) {
			float w = MicroRepeaterSchedule.impactWeight(p);
			h.assertTrue(w > 0f && w <= 1f, p + " hits with a weight in (0, 1]");
			h.assertTrue(p == Part.CHEST || w < MicroRepeaterSchedule.impactWeight(Part.CHEST), "the chest hits hardest");
			h.assertTrue(p == Part.CHEST || p == Part.BACK || w < MicroRepeaterSchedule.impactWeight(Part.BACK), "then the back");
		}
		h.assertTrue(MicroRepeaterSchedule.impactWeight(Part.FACEPLATE) < MicroRepeaterSchedule.impactWeight(Part.HELMET),
				"the faceplate is a small seal after the helmet");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void eachSituationHasItsOwnOrderFaceplateLast(GameTestHelper h) {
		for (long seed = 0; seed < 2; seed++) {
			for (int sit = 0; sit <= 3; sit++) {
				Part[] o = MicroRepeaterSchedule.situationalOrder(sit, seed);
				h.assertTrue(o.length == 12 && EnumSet.copyOf(List.of(o)).size() == 12, "each part once (" + sit + ")");
				h.assertTrue(o[11] == Part.FACEPLATE, "faceplate last (" + sit + ")");
			}
			Part[] fall = MicroRepeaterSchedule.situationalOrder(MicroRepeaterSchedule.FALLING, seed);
			h.assertTrue(EnumSet.of(fall[0], fall[2]).equals(EnumSet.of(Part.RIGHT_BOOT, Part.LEFT_BOOT)), "falling: a boot first");
			h.assertTrue(EnumSet.of(fall[1], fall[3]).equals(EnumSet.of(Part.RIGHT_GAUNTLET, Part.LEFT_GAUNTLET)), "then a gauntlet, then the other two");
			Part[] fight = MicroRepeaterSchedule.situationalOrder(MicroRepeaterSchedule.COMBAT, seed);
			h.assertTrue(fight[0] == Part.CHEST && fight[1] == Part.BACK, "combat: chest and back first");
			h.assertTrue(EnumSet.of(fight[2], fight[3]).equals(EnumSet.of(Part.RIGHT_GAUNTLET, Part.LEFT_GAUNTLET)), "then the gauntlets");
			h.assertTrue(idx(fight, Part.RIGHT_SHOULDER) < 6 && idx(fight, Part.LEFT_SHOULDER) < 6, "the whole chestplate is in the first six");
			Part[] wet = MicroRepeaterSchedule.situationalOrder(MicroRepeaterSchedule.UNDERWATER, seed);
			h.assertTrue(wet[0] == Part.HELMET, "underwater: the helmet first");
			Part[] calm = MicroRepeaterSchedule.situationalOrder(MicroRepeaterSchedule.CALM, seed);
			h.assertTrue(EnumSet.of(calm[0], calm[1]).equals(EnumSet.of(Part.RIGHT_BOOT, Part.LEFT_BOOT)) && calm[10] == Part.HELMET,
					"calm: from the boots up to the helmet");
		}
		h.assertTrue(t("projecthero.guide.iron_man.micro_repeaters.body").contains("falling"), "the guide explains the situations");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theSituationIsReadFromWhatYouAreDoing(GameTestHelper h) {
		ServerPlayer p = tony(h, 3, 3);
		h.assertTrue(MicroRepeaterCall.situation(p) == MicroRepeaterSchedule.CALM, "standing about: calm");
		var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(h.getLevel());
		z.moveTo(p.getX() + 3, p.getY(), p.getZ(), 0f, 0f);
		z.setNoAi(true);
		h.getLevel().addFreshEntity(z);
		p.setLastHurtByMob(z);
		h.assertTrue(MicroRepeaterCall.situation(p) == MicroRepeaterSchedule.COMBAT, "just hit by a mob: combat");
		p.setOnGround(false);
		p.fallDistance = 4f;
		h.assertTrue(MicroRepeaterCall.situation(p) == MicroRepeaterSchedule.FALLING, "falling beats combat");
		p.fallDistance = 0f;
		p.setOnGround(true);
		z.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void fallingBringsTheBootsFirstAndTheyHoldYouUp(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		IronManSuitPlatformBlockEntity be = rack(h, p, "mark_6", 1, 6, -1, 4);
		MicroRepeaterCall.forceSituation(p, MicroRepeaterSchedule.FALLING);
		IronManSuitCall.execute(p, "mark_6", IronManSuitListPayload.SOURCE_PLATFORM);
		MicroRepeaterCall.State st = MicroRepeaterCall.state(p);
		h.assertTrue(st != null && st.situation() == MicroRepeaterSchedule.FALLING && st.rush(), "a falling call, rushed");
		p.setOnGround(false);
		boolean[] checked = { false };
		long[] seen = { -1 };
		h.onEachTick(() -> {
			if (seen[0] < 0 && MicroRepeaterCall.bootsOnline(p)) {
				seen[0] = h.getLevel().getGameTime();
			}
			if (!checked[0] && seen[0] >= 0 && h.getLevel().getGameTime() >= seen[0] + 2) {
				checked[0] = true;
				h.assertTrue(wearing(p, EquipmentSlot.FEET, "mark_6"), "the real boots are on with both boot parts");
				h.assertFalse(wearing(p, EquipmentSlot.HEAD, "mark_6") || wearing(p, EquipmentSlot.CHEST, "mark_6"), "long before the rest");
				p.fallDistance = 6f;
			} else if (checked[0] && MicroRepeaterCall.active(p)) {
				h.assertTrue(p.fallDistance == 0f, "the boots hold you up: no fall building up");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(checked[0] && wearingAll(p, "mark_6") && !MicroRepeaterCall.active(p), "the suit is on");
			h.assertTrue(pieces(h, p, "mark_6", be) == 4, "four pieces");
			MicroRepeaterCall.forceSituation(p, null);
		});
	}

	/** v0.18.11 (user: "you start flying accidentally sometimes and then you cadnt stop flying"): only a real fall starts it, once a call. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void onlyARealFallStartsFlightAndOffStaysOff(GameTestHelper h) {
		ServerPlayer p = tony(h, 3, 3);
		wearRepeaters(p);
		rack(h, p, "mark_6", 1, 6, -1, 4);
		double floor = p.getY();
		int[] step = { 0 }, starts = { 0 };
		boolean[] was = { false };
		p.setNoGravity(true);
		IronManSuitCall.execute(p, "mark_6", IronManSuitListPayload.SOURCE_PLATFORM);
		h.assertTrue(MicroRepeaterCall.active(p), "called");
		h.onEachTick(() -> {
			boolean flies = com.projecthero.mod.ironman.IronManFlight.isFlying(p);
			starts[0] += flies && !was[0] ? 1 : 0;
			was[0] = flies;
			if (step[0] > 60 || !MicroRepeaterCall.flightOnline(p)) {
				return;
			}
			int s = step[0]++;
			// a jump, up and down again, in the first dozen ticks with the boots on
			double[] jump = { 0.42, 0.75, 1.0, 1.17, 1.25, 1.24, 1.16, 1.0, 0.77, 0.45, 0.07, 0 };
			if (s < jump.length) {
				p.setOnGround(s == jump.length - 1);
				p.setPos(p.getX(), floor + jump[s], p.getZ());
				h.assertFalse(flies, "a jump never starts it (" + s + ")");
			} else if (s < 20) { // a real fall: 12 blocks up and coming down
				p.setOnGround(false);
				p.setPos(p.getX(), floor + 12 - (s - 12), p.getZ());
			} else if (s == 20) {
				h.assertTrue(flies && starts[0] == 1, "a real fall starts it");
				h.assertTrue(MicroRepeaterCall.active(p), "during the call");
			} else if (s == 30) {
				com.projecthero.mod.ironman.IronManFlight.toggle(p);
				h.assertFalse(com.projecthero.mod.ironman.IronManFlight.isFlying(p), "the double-tap ends it");
			} else if (s > 30 && s <= 36) { // falling on: nothing turns it on again
				p.setPos(p.getX(), floor + 12 - (s - 30), p.getZ());
				h.assertFalse(flies, "off stays off");
			} else if (s == 37) {
				com.projecthero.mod.ironman.IronManFlight.toggle(p);
				h.assertTrue(com.projecthero.mod.ironman.IronManFlight.isFlying(p), "but for their own double-tap");
			} else if (s == 39) {
				p.setPos(p.getX(), floor, p.getZ());
				p.setOnGround(true);
			} else if (s >= 41 && s < 60) {
				h.assertFalse(flies, "the ground ended it, for good");
				p.setOnGround(false);
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(step[0] > 60 && !MicroRepeaterCall.active(p) && wearingAll(p, "mark_6"), "the suit is on");
			h.assertTrue(starts[0] == 2 && !com.projecthero.mod.ironman.IronManFlight.isFlying(p), "started " + starts[0] + " times, and not again as the call ended");
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void combatBringsThePlatingThenRepulsorsFirst(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		IronManSuitPlatformBlockEntity be = rack(h, p, "mark_6", 1, 6, -1, 4);
		h.assertTrue(com.projecthero.mod.ironman.ability.era1.ArmourySpec.of("mark_6") != null, "the Centurion has a Repulsor Blast spec");
		MicroRepeaterCall.forceSituation(p, MicroRepeaterSchedule.COMBAT);
		IronManSuitCall.execute(p, "mark_6", IronManSuitListPayload.SOURCE_PLATFORM);
		boolean[] plating = { false }, fired = { false };
		long[] seen = { -1 };
		h.onEachTick(() -> {
			if (seen[0] < 0 && MicroRepeaterCall.chestOnline(p)) {
				seen[0] = h.getLevel().getGameTime();
			}
			if (!plating[0] && seen[0] >= 0 && h.getLevel().getGameTime() >= seen[0] + 2 && !wearing(p, EquipmentSlot.CHEST, "mark_6")) {
				plating[0] = true;
				var res = p.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE);
				h.assertTrue(res != null && res.getAmplifier() == 0, "chest and back on: their share of protection (Resistance I)");
				h.assertFalse(MicroRepeaterCall.gauntletsOnline(p), "before the gauntlets");
				h.assertFalse(MicroRepeaterCall.repulsorKey(p, true), "no repulsors without the gauntlets");
			}
			if (!fired[0] && MicroRepeaterCall.gauntletsOnline(p) && MicroRepeaterCall.active(p)) {
				fired[0] = true;
				h.assertFalse(wearing(p, EquipmentSlot.HEAD, "mark_6"), "mid-call");
				String id = com.projecthero.mod.ironman.ability.era1.ArmourySpec.of("mark_6").repulsorId();
				h.assertTrue(TonyStark.abilityReady(p, "mark_6", id), "repulsor ready");
				h.assertTrue(MicroRepeaterCall.repulsorKey(p, true), "R is the call's with both gauntlets on");
				h.assertFalse(TonyStark.abilityReady(p, "mark_6", id), "a Repulsor Blast fired (its cooldown runs)");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(plating[0] && fired[0], "plating then repulsors");
			h.assertTrue(wearingAll(p, "mark_6") && !MicroRepeaterCall.active(p), "the suit is on");
			h.assertTrue(pieces(h, p, "mark_6", be) == 4, "four pieces");
			MicroRepeaterCall.forceSituation(p, null);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void underwaterTheHelmetComesFirstForAir(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		rack(h, p, "mark_6", 1, 6, -1, 4);
		MicroRepeaterCall.forceSituation(p, MicroRepeaterSchedule.UNDERWATER);
		IronManSuitCall.execute(p, "mark_6", IronManSuitListPayload.SOURCE_PLATFORM);
		h.succeedWhen(() -> {
			h.assertTrue(MicroRepeaterCall.helmetOnline(p), "the helmet shell is on");
			h.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.WATER_BREATHING), "air from the helmet");
			h.assertFalse(wearing(p, EquipmentSlot.HEAD, "mark_6"), "before the faceplate seals the real helmet on");
			MicroRepeaterCall.forceSituation(p, null);
			MicroRepeaterCall.finishNow(p);
		});
	}

	/** Attacked while the suit is still coming on: the plating jumps the queue. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void attackedMidCallTheRestRePlan(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		rack(h, p, "mark_6", 1, 6, -1, 4);
		MicroRepeaterCall.forceSituation(p, MicroRepeaterSchedule.CALM);
		IronManSuitCall.execute(p, "mark_6", IronManSuitListPayload.SOURCE_PLATFORM);
		h.onEachTick(() -> {
			MicroRepeaterCall.State st = MicroRepeaterCall.state(p);
			if (st != null && st.dock() >= 0 && st.situation() == MicroRepeaterSchedule.CALM) {
				MicroRepeaterCall.forceSituation(p, MicroRepeaterSchedule.COMBAT);
			}
		});
		h.succeedWhen(() -> {
			MicroRepeaterCall.State st = MicroRepeaterCall.state(p);
			h.assertTrue(st != null && st.situation() == MicroRepeaterSchedule.COMBAT, "the call re-planned for combat");
			h.assertTrue(st.on(Part.CHEST), "the chest plate is on");
			long before = java.util.Arrays.stream(MicroRepeaterSchedule.PARTS).filter(st::on).count();
			h.assertTrue(before <= 7, "well before its calm turn would have let the rest wait (" + before + ")");
			h.assertFalse(st.on(Part.FACEPLATE), "faceplate still last");
			MicroRepeaterCall.forceSituation(p, null);
			MicroRepeaterCall.finishNow(p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void hitsLandDuringTheCall(GameTestHelper h) {
		// v0.17.7 (user): "make it so that player can take damage while suiting up"
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		rack(h, p, "mark_6", 1, 6, -1, 4);
		MicroRepeaterCall.forceSituation(p, MicroRepeaterSchedule.CALM);
		IronManSuitCall.execute(p, "mark_6", IronManSuitListPayload.SOURCE_PLATFORM);
		h.assertTrue(MicroRepeaterCall.active(p), "the call is running");
		h.assertFalse(com.projecthero.mod.ironman.IronManDamage.suitUpImmune(p), "no suit-up immunity on a Micro-Repeaters call");
		h.assertTrue(com.projecthero.mod.ironman.IronManDamage.onAllowDamage(p, p.damageSources().generic(), 4f), "a hit is allowed through");
		long t0 = h.getLevel().getGameTime();
		boolean[] hit = { false };
		h.onEachTick(() -> {
			// past the mock player's 3 s spawn protection, still mid-call
			if (!hit[0] && h.getLevel().getGameTime() - t0 >= 65 && MicroRepeaterCall.active(p)) {
				hit[0] = true;
				h.assertFalse(wearingAll(p, "mark_6"), "mid-call");
				float before = p.getHealth();
				p.invulnerableTime = 0;
				p.hurt(p.damageSources().generic(), 4f);
				h.assertTrue(p.getHealth() < before, "the hit hurt (" + before + " -> " + p.getHealth() + ")");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(hit[0], "hit mid-call");
			h.assertTrue(wearingAll(p, "mark_6") && !MicroRepeaterCall.active(p), "and the suit still went on");
			MicroRepeaterCall.forceSituation(p, null);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void thePickerListsOnlySuitsYouCanCall(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		rack(h, p, "mark_6", 1, 6, -1, 4); // callable
		rack(h, p, "mark_4", 3, 6, -1, 4); // a Mk IV: never listed
		IronManSuitPlatformBlockEntity low = rack(h, p, "mark_9", 5, 6, -1, 0);
		for (ArmorItem.Type t : TYPES) { // a Mk IX at 1% power: cannot pay for the trip
			ItemStack s = new ItemStack(IronManItems.armor("mark_9", t));
			IronManEnergy.stampStack(s, IronManEnergy.capacity("mark_9") * 0.01f, IronManEnergy.maxIntegrity("mark_9"));
			low.store(s);
		}
		for (ArmorItem.Type t : TYPES) {
			p.getInventory().add(new ItemStack(IronManItems.armor("mark_iii", t))); // a carried Era I suit: not a call either
		}
		var opts = IronManSuitCall.repeaterOptions(p);
		h.assertTrue(opts.stream().anyMatch(o -> o.suitId().equals("mark_6")), "the callable Mk VII is listed");
		h.assertTrue(opts.stream().allMatch(o -> MicroRepeaterCall.callable(o.suitId())), "only Mk VI-IX: " + opts);
		h.assertTrue(opts.stream().noneMatch(o -> o.suitId().equals("mark_4") || o.suitId().equals("mark_iii")), "no Mk IV, no Mk III");
		h.assertTrue(opts.stream().allMatch(o -> o.source() != IronManSuitListPayload.SOURCE_PLATFORM
				|| o.energyFrac() >= MicroRepeaterCall.costFraction(IronManSuits.byId(o.suitId()), o.distance()) - 1.0e-4f),
				"no suit too low on power for the trip (the 1% Mk IX is hidden)");
		for (String k : new String[] { "message.projecthero.micro_repeaters.none", "message.projecthero.micro_repeaters.all_low_power" }) {
			h.assertTrue(IronManUiLayout.approxWidth(t(k)) <= 320, "the empty-picker line fits: " + k);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aPartialRackFliesInTheOldWay(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		IronManSuitPlatformBlockEntity be = rack(h, p, MK6, 1, 6, -1, 3);
		h.assertFalse(MicroRepeaterCall.applies(p, IronManSuits.byId(MK6), be), "three pieces: not the twelve-part call");
		IronManSuitCall.execute(p, MK6, IronManSuitListPayload.SOURCE_PLATFORM);
		h.assertFalse(MicroRepeaterCall.active(p), "no repeater call");
		h.assertTrue(pieces(h, p, MK6, be) == 3, "the three pieces still exist (couriers)");
		h.succeed();
	}
}
