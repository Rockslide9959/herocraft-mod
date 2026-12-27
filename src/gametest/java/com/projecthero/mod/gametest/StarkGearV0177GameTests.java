package com.projecthero.mod.gametest;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.gear.RetiredGearItem;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.ironman.gear.StarkGearLayout;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuitCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;
import com.projecthero.mod.ironman.ui.IronManUiLayout;
import com.projecthero.mod.network.IronManSuitListPayload;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * v0.17.7 (user: "for now only have the micro repeater implant please but make the stark gear screen better"): the Stark Glasses and
 * Colantotte Bracelets are gone (old stacks turn into Micro-Repeaters), the Micro-Repeaters are the only call gear and call only the
 * Mk VI to Mk IX (v0.17.7 user; Protocol Phoenix removed), and the redesigned Stark Gear screen fits. Also the shared helper the older call tests
 * use to let a test Tony call ({@link #wearRepeaters}).
 */
public class StarkGearV0177GameTests implements FabricGameTest {
	private static final ArmorItem.Type[] TYPES = {
			ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	private static JsonObject lang;

	private static String t(String key) {
		if (lang == null) {
			try (InputStream in = StarkGearV0177GameTests.class.getResourceAsStream("/assets/projecthero/lang/en_us.json")) {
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

	/**
	 * Shared by the older call / Phoenix tests: a test Tony wears the Micro-Repeaters, so calls are allowed (every mark), tagged
	 * {@link StarkGear#TEST_PLAIN_CALL} so those tests still see the deliveries they test (couriers, pod, travel wait).
	 */
	public static void wearRepeaters(ServerPlayer p) {
		ItemStack s = new ItemStack(IronManItems.MICRO_REPEATERS);
		net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
		tag.putBoolean(StarkGear.TEST_PLAIN_CALL, true);
		s.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
		StarkGear.setGear(p, s);
	}

	/** A real, untagged pair (the twelve-part flight for Mk VI and later). */
	public static void wearRealRepeaters(ServerPlayer p) {
		StarkGear.setGear(p, new ItemStack(IronManItems.MICRO_REPEATERS));
	}

	private static ServerPlayer tony(GameTestHelper h, int x, int z) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		BlockPos at = h.absolutePos(new BlockPos(x, 1, z));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		p.setOnGround(true);
		return p;
	}

	private static IronManSuitPlatformBlockEntity rack(GameTestHelper h, ServerPlayer p, String suitId, int x, int z) {
		BlockPos rel = new BlockPos(x, 1, z);
		h.setBlock(rel, IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		IronManSuitPlatformBlockEntity be = (IronManSuitPlatformBlockEntity) h.getBlockEntity(rel);
		be.bindTo(p.getUUID());
		for (ArmorItem.Type ty : TYPES) {
			be.store(new ItemStack(IronManItems.armor(suitId, ty)));
		}
		return be;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void onlyTheImplantGoesInTheSlotAndOldGearIsRefunded(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		h.assertTrue(StarkGear.isGear(new ItemStack(IronManItems.MICRO_REPEATERS)), "the Micro-Repeaters are Stark Gear");
		h.assertFalse(StarkGear.isGear(new ItemStack(IronManItems.STARK_GLASSES)), "the retired glasses are not");
		h.assertFalse(StarkGear.isGear(new ItemStack(IronManItems.COLANTOTTE_BRACELETS)), "nor the retired bracelets");
		h.assertTrue(IronManItems.STARK_GLASSES instanceof RetiredGearItem && IronManItems.COLANTOTTE_BRACELETS instanceof RetiredGearItem,
				"their ids load as retired items");
		h.assertTrue(h.getLevel().getRecipeManager().byKey(com.projecthero.mod.ProjectHeroMod.id("stark_glasses")).isEmpty(),
				"no glasses recipe any more");
		h.assertTrue(List.of(IronManItems.retiredFormItems()).contains(IronManItems.STARK_GLASSES), "kept out of JEI");
		// an old pair in the pack and an old pair in the offhand: each turns into Micro-Repeaters, nothing vanishes
		p.getInventory().setItem(3, new ItemStack(IronManItems.STARK_GLASSES));
		p.getInventory().offhand.set(0, new ItemStack(IronManItems.COLANTOTTE_BRACELETS));
		h.assertTrue(RetiredGearItem.convertAll(p) == 2, "two old items converted");
		h.assertTrue(p.getInventory().getItem(3).is(IronManItems.MICRO_REPEATERS), "glasses -> Micro-Repeaters, same slot");
		h.assertTrue(p.getInventory().offhand.get(0).is(IronManItems.MICRO_REPEATERS), "bracelets -> Micro-Repeaters, same slot");
		// worn in the gear slot (an old save): swapped on the next tick
		StarkGear.setGear(p, new ItemStack(IronManItems.STARK_GLASSES));
		StarkGear.tick(p);
		h.assertTrue(StarkGear.hasRepeaters(p), "an old pair worn in the slot becomes the implant");
		h.assertTrue(IronManUiLayout.approxWidth(t("message.projecthero.ironman.retired_gear_refunded")) <= 320, "the swap message fits");
		t("item.projecthero.retired_gear.hint");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void withoutTheImplantNothingIsCalledWithItOnlyMkSixToNine(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		IronManSuitPlatformBlockEntity be = rack(h, p, "mark_4", 1, 6);
		h.assertFalse(StarkGear.canCall(p) || StarkGear.canCall(p, "mark_4"), "no implant: no calling");
		IronManSuitCall.execute(p, "mark_4", IronManSuitListPayload.SOURCE_PLATFORM);
		h.assertTrue(be.isFull() && !IronManSuitUpManager.inTransition(p), "the suit stays on its platform");
		h.assertFalse(IronManSuitCall.callBest(p), "the quick call refuses too");
		wearRealRepeaters(p);
		for (String id : new String[] { "mark_2", "mark_6", "mark_vii", "mark_9" }) {
			h.assertTrue(StarkGear.canCall(p, id), "the implant calls " + id);
		}
		for (String id : new String[] { "mark_1", "mark_1_v2", "mark_iii", "mark_4", "mark_v", "mark_8" }) {
			h.assertFalse(StarkGear.canCall(p, id), "v0.17.7 (user): but not " + id);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theImplantRefusesAMarkFour(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		wearRealRepeaters(p);
		IronManSuitPlatformBlockEntity be = rack(h, p, "mark_4", 1, 6);
		IronManSuitCall.execute(p, "mark_4", IronManSuitListPayload.SOURCE_PLATFORM);
		h.assertTrue(be.isFull(), "v0.17.7 (user): the Mk IV stays on its platform");
		h.assertFalse(MicroRepeaterCall.active(p) || IronManSuitUpManager.inTransition(p), "nothing is called");
		h.assertTrue(IronManUiLayout.approxWidth(t("message.projecthero.micro_repeaters.mk6_only")) <= 320, "the refusal fits");
		h.assertTrue(IronManSuitCall.repeaterOptions(p).stream().noneMatch(o -> o.suitId().equals("mark_4")), "and the picker does not list it");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void anEraOneSuitStaysGantryOnly(GameTestHelper h) {
		ServerPlayer p = tony(h, 1, 1);
		IronManSuitPlatformBlockEntity be = rack(h, p, "mark_1", 1, 6);
		IronManSuitCall.execute(p, "mark_1", IronManSuitListPayload.SOURCE_PLATFORM);
		h.assertTrue(be.isFull(), "without the implant the Mk I stays Gantry-only");
		wearRealRepeaters(p);
		IronManSuitCall.execute(p, "mark_1", IronManSuitListPayload.SOURCE_PLATFORM);
		h.assertTrue(be.isFull(), "v0.17.7 (user): with it too -- the Mk I is not a Micro-Repeaters suit");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theNewStarkGearScreenFits(GameTestHelper h) {
		h.assertTrue(StarkGearLayout.W <= 320 && StarkGearLayout.H <= 240, "fits a 320 x 240 GUI");
		h.assertTrue(StarkGearLayout.INFO_X + StarkGearLayout.INFO_W < StarkGearLayout.BODY_X
				&& StarkGearLayout.BODY_X + StarkGearLayout.BODY_W < StarkGearLayout.STATUS_X
				&& StarkGearLayout.STATUS_X + StarkGearLayout.STATUS_W <= StarkGearLayout.W - 4, "three panels side by side, no overlap");
		h.assertTrue(StarkGearLayout.PANEL_Y + StarkGearLayout.PANEL_H < StarkGearLayout.INV_Y, "panels above the inventory");
		h.assertTrue(StarkGearLayout.INV_X >= 4 && StarkGearLayout.INV_X + 9 * 18 <= StarkGearLayout.W - 4, "inventory inside");
		h.assertTrue(StarkGearLayout.HOTBAR_Y + 18 <= StarkGearLayout.H, "hotbar inside");
		for (StarkGearLayout.BodySlot s : StarkGearLayout.BODY_SLOTS) {
			h.assertTrue(s.x() >= StarkGearLayout.BODY_X && s.x() + 16 <= StarkGearLayout.BODY_X + StarkGearLayout.BODY_W
					&& s.y() - 11 >= StarkGearLayout.PANEL_Y && s.y() + 16 <= StarkGearLayout.PANEL_Y + StarkGearLayout.PANEL_H,
					"body slot " + s.id() + " (and its label) sits inside the body panel");
			h.assertTrue(IronManUiLayout.approxWidth(t(s.labelKey())) <= StarkGearLayout.BODY_W - 6, "slot label fits");
		}
		int sw = StarkGearLayout.STATUS_W - 2 * StarkGearLayout.PAD;
		for (String k : StarkGearLayout.allLabelKeys()) {
			h.assertTrue(IronManUiLayout.approxWidth(t(k)) <= sw, "status label fits: " + k);
		}
		for (String k : StarkGearLayout.allValueKeys()) {
			h.assertTrue(IronManUiLayout.approxWidth(String.format(t(k).replace("%s", "99:99"))) + 7 <= sw, "status value fits: " + k);
		}
		List<StarkGearLayout.Row> rows = StarkGearLayout.rows(true, 3, 5, true);
		h.assertTrue(StarkGearLayout.PAD + 10 + rows.size() * 21 <= StarkGearLayout.PANEL_H - 3, "every status row fits the panel's height");
		int iw = StarkGearLayout.INFO_W - 2 * StarkGearLayout.PAD;
		int lines = IronManUiLayout.wrapLines(t("item.projecthero.micro_repeaters"), iw, IronManUiLayout::approxWidth);
		for (String k : StarkGearLayout.infoKeys(true)) {
			lines += IronManUiLayout.wrapLines(t(k), iw, IronManUiLayout::approxWidth);
		}
		h.assertTrue(12 + lines * 9 + 3 * 3 + 2 * StarkGearLayout.PAD <= StarkGearLayout.PANEL_H, "the implant's description fits (" + lines + " lines)");
		h.assertTrue(12 + IronManUiLayout.wrapLines(t(StarkGearLayout.infoKeys(false)[0]), iw, IronManUiLayout::approxWidth) * 9
				<= StarkGearLayout.PANEL_H, "the empty-slot text fits");
		int party = IronManUiLayout.wrapLines(t("item.projecthero.house_party_protocol"), iw, IronManUiLayout::approxWidth);
		for (String k : StarkGearLayout.partyKeys()) {
			party += IronManUiLayout.wrapLines(t(k), iw, IronManUiLayout::approxWidth);
		}
		h.assertTrue(12 + party * 9 + 3 * 3 + 2 * StarkGearLayout.PAD <= StarkGearLayout.PANEL_H, "the House Party Protocol's description fits (" + party + " lines)");
		for (String k : StarkGearLayout.allInfoKeys()) {
			t(k);
		}
		// the rows follow the state
		List<StarkGearLayout.Row> off = StarkGearLayout.rows(false, 0, -1, false);
		h.assertTrue(off.get(0).tone() == StarkGearLayout.Tone.BAD, "no implant: calling OFF");
		h.assertTrue(rows.size() == 4 && rows.stream().noneMatch(r -> r.labelKey().contains("phoenix")), "no Protocol Phoenix line (removed)");
		h.assertTrue(rows.get(3).tone() == StarkGearLayout.Tone.GOOD, "Uplink carried");
		h.succeed();
	}
}
