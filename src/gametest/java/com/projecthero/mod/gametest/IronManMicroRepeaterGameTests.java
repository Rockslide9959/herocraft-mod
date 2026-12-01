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
		StarkGear.setGlasses(p, new ItemStack(IronManItems.MICRO_REPEATERS));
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
		StarkGlassesV0151GameTests.wearGlasses(p);
		p.setItemInHand(InteractionHand.MAIN_HAND, rep.copy());
		var result = rep.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
		h.assertTrue(StarkGear.hasRepeaters(p), "right-click wears them in the Stark Gear slot");
		h.assertTrue(result.getObject().getItem() instanceof com.projecthero.mod.ironman.gear.StarkGlassesItem,
				"the glasses that were worn come back into the hand");
		h.assertTrue(StarkGear.canCall(p), "with them on, suits can be called");
		h.assertFalse(StarkGear.phoenixArmed(p), "they do not arm Protocol Phoenix (that is the glasses' job)");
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
		for (String id : new String[] { "mark_2", "mark_6", "mark_vii", "mark_9" }) {
			h.assertTrue(IronManSuits.byId(id) != null, "suit exists: " + id);
			h.assertTrue(StarkGear.canCall(p, id), "the repeaters call " + id);
		}
		for (String id : new String[] { "mark_1", "mark_1_v2", "mark_iii", "mark_4", "mark_v", "mark_8" }) {
			h.assertFalse(StarkGear.canCall(p, id), "the repeaters do not call " + id);
		}
		// the Hulkbuster on a platform stays there, refused
		IronManSuitPlatformBlockEntity be = rack(h, p, "mark_8", 1, 6, -1, 4);
		IronManSuitCall.execute(p, "mark_8", IronManSuitListPayload.SOURCE_PLATFORM);
		h.assertTrue(be.isFull(), "the Hulkbuster stays on its platform");
		h.assertFalse(MicroRepeaterCall.active(p) || IronManSuitUpManager.inTransition(p), "no call starts");
		// plain C with nothing Mk VI+ in reach: refused with a message, and C does nothing else
		h.assertTrue(IronManSuitCall.repeaterCall(p), "C belongs to the repeaters");
		h.assertFalse(MicroRepeaterCall.active(p), "but nothing comes");
		for (String k : new String[] { "message.projecthero.micro_repeaters.mk6_only", "message.projecthero.micro_repeaters.none",
				"message.projecthero.micro_repeaters.incoming", "message.projecthero.micro_repeaters.on" }) {
			h.assertTrue(IronManUiLayout.approxWidth(t(k)) <= 320, "action-bar message fits: " + k);
		}
		for (String k : new String[] { "item.projecthero.micro_repeaters.tooltip", "item.projecthero.micro_repeaters.tooltip2",
				"item.projecthero.micro_repeaters.tooltip3" }) {
			h.assertTrue(IronManUiLayout.approxWidth(t(k)) <= 230, "short tooltip: " + k);
		}
		h.assertTrue(IronManUiLayout.approxWidth(t("screen.projecthero.suit_call.repeaters_mk6_only")) <= 120, "greyed card line fits");
		h.assertTrue(t("projecthero.guide.iron_man.micro_repeaters.body").contains("faceplate always comes last"), "the guide explains it");
		t("projecthero.jei.micro_repeaters");
		for (Part part : MicroRepeaterSchedule.PARTS) {
			t(part.langKey());
		}
		h.succeed();
	}

	// ------------------------------------------------------------------ the timetable

	@GameTest(template = EMPTY_STRUCTURE)
	public void twelvePartsInARandomOrderFaceplateLast(GameTestHelper h) {
		h.assertTrue(MicroRepeaterSchedule.COUNT == 12, "twelve parts");
		Set<String> orders = new HashSet<>();
		Set<Part> firsts = EnumSet.noneOf(Part.class);
		for (long seed = 0; seed < 200; seed++) {
			Part[] order = MicroRepeaterSchedule.order(seed);
			h.assertTrue(order.length == 12 && EnumSet.copyOf(List.of(order)).size() == 12, "each part exactly once");
			h.assertTrue(order[11] == Part.FACEPLATE, "the faceplate is always last");
			orders.add(java.util.Arrays.toString(order));
			firsts.add(order[0]);
			for (boolean step : new boolean[] { false, true }) {
				MicroRepeaterSchedule.Timing t = new MicroRepeaterSchedule.Timing(seed, MicroRepeaterSchedule.flightTicks(seed % 40), step);
				for (int i = 1; i < 12; i++) {
					h.assertTrue(t.arrive(order[i]) > t.arrive(order[i - 1]), "arrivals follow the order");
				}
				h.assertTrue(t.arrive(Part.FACEPLATE) >= t.done(Part.HELMET) + MicroRepeaterSchedule.FACEPLATE_AFTER_SHELL,
						"the faceplate latches only once the helmet shell is built");
				for (Part q : MicroRepeaterSchedule.PARTS) {
					h.assertTrue(t.launch(q) >= (step ? MicroRepeaterSchedule.STEP_OFF_TICKS : 0), "nothing leaves before the suit has stepped off");
					h.assertTrue(t.equipAt(q.slot) >= t.done(q), "an item goes on only once all of its parts have built on");
				}
				h.assertTrue(t.equipAt(EquipmentSlot.HEAD) == t.total(), "the helmet goes on last, with the faceplate");
				h.assertTrue(t.equipAt(EquipmentSlot.CHEST) < t.total() && t.equipAt(EquipmentSlot.LEGS) < t.total()
						&& t.equipAt(EquipmentSlot.FEET) < t.total(), "every other piece is on before the faceplate closes");
			}
		}
		h.assertTrue(orders.size() > 150, "the order really is random (" + orders.size() + " different of 200)");
		h.assertTrue(firsts.size() >= 8, "any part can come first");
		// step sizes: each arrival five ticks apart (not an elapsed total), flight by distance within its bounds
		MicroRepeaterSchedule.Timing t = new MicroRepeaterSchedule.Timing(7L, 20, true);
		Part[] o = t.order();
		h.assertTrue(t.arrive(o[3]) - t.arrive(o[2]) == MicroRepeaterSchedule.ARRIVAL_GAP, "5 ticks between arrivals");
		h.assertTrue(MicroRepeaterSchedule.flightTicks(0) == MicroRepeaterSchedule.MIN_FLIGHT
				&& MicroRepeaterSchedule.flightTicks(1000) == MicroRepeaterSchedule.MAX_FLIGHT, "flight clamps");
		h.succeed();
	}

	// ------------------------------------------------------------------ the whole call

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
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
		h.assertTrue(st.stepOff() && st.platform().isPresent(), "a loaded platform close by: the suit steps off it");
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

	@GameTest(template = EMPTY_STRUCTURE)
	public void aFarPlatformsPartsComeFromItsBearing(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRepeaters(p);
		IronManSuitPlatformBlockEntity be = rack(h, p, "mark_6", 6, 1, -1, 4);
		Vec3 pad = Vec3.atCenterOf(be.getBlockPos());
		MicroRepeaterCall.start(p, IronManSuits.byId("mark_6"), be, false);
		MicroRepeaterCall.State st = MicroRepeaterCall.state(p);
		h.assertFalse(st.stepOff(), "not straight off the pad");
		Vec3 o = st.origin().subtract(p.position());
		Vec3 toPad = pad.subtract(p.position());
		h.assertTrue(new Vec3(o.x, 0, o.z).normalize().dot(new Vec3(toPad.x, 0, toPad.z).normalize()) > 0.99,
				"the parts come in from the platform's direction");
		h.assertTrue(Math.abs(Math.hypot(o.x, o.z) - MicroRepeaterSchedule.FAR_ORIGIN_DISTANCE) < 0.01, "from 28 blocks out");
		h.assertTrue(st.flight() == MicroRepeaterSchedule.flightTicks(st.origin().distanceTo(p.position())), "flight by distance");
		MicroRepeaterCall.finishNow(p);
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

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void deathMidCallDropsWhatWasStillOnItsWay(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		h.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(false, h.getLevel().getServer());
		wearRepeaters(p);
		IronManSuitPlatformBlockEntity be = rack(h, p, MK6, 1, 6, -1, 4);
		IronManSuitCall.execute(p, MK6, IronManSuitListPayload.SOURCE_PLATFORM);
		MicroRepeaterSchedule.Timing t = MicroRepeaterCall.state(p).timing();
		// wait until at least one piece is on but the helmet is not
		h.succeedWhen(() -> {
			boolean some = wearing(p, EquipmentSlot.CHEST, MK6) || wearing(p, EquipmentSlot.LEGS, MK6) || wearing(p, EquipmentSlot.FEET, MK6);
			h.assertTrue(some, "a piece is on");
			h.assertFalse(wearing(p, EquipmentSlot.HEAD, MK6), "the helmet is not yet");
			int flying = (int) MicroRepeaterCall.inFlight(p).stream().filter(s -> !s.isEmpty()).count();
			MicroRepeaterCall.onDeath(p);
			h.assertFalse(MicroRepeaterCall.active(p), "the call is cleared");
			h.assertTrue(MicroRepeaterCall.inFlight(p).stream().allMatch(ItemStack::isEmpty), "nothing left on the player's store");
			int dropped = 0;
			for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, area(h))) {
				dropped += e.getItem().getItem() instanceof IronManArmorItem a && a.suitId().equals(MK6) ? 1 : 0;
			}
			h.assertTrue(dropped == flying && flying > 0, "what was on its way lies where they died (" + dropped + ")");
			h.assertTrue(pieces(h, p, MK6, be) == 4, "four pieces in all");
			h.assertTrue(t.total() > 0, "timing read");
		});
	}

	// ------------------------------------------------------------------ v0.17.7 round 2: distance, sentries, keys

	@GameTest(template = EMPTY_STRUCTURE)
	public void distanceSetsTheCostTheTravelAndTheEta(GameTestHelper h) {
		h.assertTrue(Math.abs(MicroRepeaterSchedule.costFraction(0) - 0.03f) < 1e-4f, "3% at the door");
		h.assertTrue(Math.abs(MicroRepeaterSchedule.costFraction(400) - 0.13f) < 1e-4f, "+1% per 40 blocks");
		h.assertTrue(MicroRepeaterSchedule.costFraction(100000) == MicroRepeaterSchedule.COST_MAX, "capped at 30%");
		h.assertTrue(MicroRepeaterSchedule.travelTicks(20) == 0, "no unseen travel close by");
		h.assertTrue(MicroRepeaterSchedule.travelTicks(1028) == 450, "0.45 ticks a block beyond the far origin");
		h.assertTrue(MicroRepeaterSchedule.travelTicks(100000) == MicroRepeaterSchedule.MAX_TRAVEL, "travel capped (30 s)");
		int near = MicroRepeaterSchedule.etaTicks(false, 6), mid = MicroRepeaterSchedule.etaTicks(false, 300),
				far = MicroRepeaterSchedule.etaTicks(false, 2000);
		h.assertTrue(near < mid && mid < far, "the further the suit, the longer it takes: " + near + " / " + mid + " / " + far);
		h.assertTrue(near >= 90 && near <= 140, "the first version's speed: a suit next to you takes about 5-6 s (" + near + ")");
		h.assertTrue(MicroRepeaterSchedule.ARRIVAL_GAP == 5 && MicroRepeaterSchedule.LATCH_TICKS == 3 && MicroRepeaterSchedule.UNFOLD_TICKS == 15
				&& MicroRepeaterSchedule.STEP_OFF_TICKS == 24 && MicroRepeaterSchedule.flightTicks(0) == 14 && MicroRepeaterSchedule.flightTicks(100) == 30,
				"step sizes back to the first version (gap 5, latch 3, unfold 15, step-off 24, flight 10 + 0.5/block in 14..30)");
		// step sizes, not totals
		h.assertTrue(MicroRepeaterSchedule.etaTicks(false, 1028) - MicroRepeaterSchedule.etaTicks(false, 1008) == 9,
				"20 more blocks far away = 9 more ticks");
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
		h.assertTrue(IronManUiLayout.approxWidth(t("message.projecthero.micro_repeaters.incoming_eta")) <= 320, "incoming line fits");
		h.assertTrue(IronManUiLayout.approxWidth(String.format("%s %sm %ss", t("screen.projecthero.suit_call.repeater_sentry"),
				"1000", "34")) <= IronManUiLayout.CARD_INFO_W - 6, "the card's where / ETA / cost line fits");
		h.assertTrue(IronManUiLayout.approxWidth(t("screen.projecthero.suit_call.repeater_low_power")) <= IronManUiLayout.CARD_INFO_W - 6,
				"the low-power line fits");
		h.succeed();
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

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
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
				// Shift+C: the picker, nothing called
				p.setShiftKeyDown(true);
				h.assertTrue(IronManSuitCall.repeaterKey(p), "Shift+C belongs to the repeaters");
				p.setShiftKeyDown(false);
				h.assertFalse(MicroRepeaterCall.active(p) || sentry.isRemoved(), "Shift+C opens the picker, it calls nothing itself");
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
		StarkGear.setGlasses(p, ItemStack.EMPTY);
		MicroRepeaterCall.finishNow(p);
		h.assertFalse(IronManSuitCall.repeaterKey(p), "without the repeaters C is the usual C");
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
