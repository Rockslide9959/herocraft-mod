package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.SLOTS;
import static com.projecthero.mod.gametest.EraThreeTestKit.TYPES;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;
import static com.projecthero.mod.gametest.EraThreeTestKit.wear;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.HulkbusterInnerSuit;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFaceplate;
import com.projecthero.mod.ironman.IronManHandEquip;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.crate.HulkbusterCrate;
import com.projecthero.mod.ironman.crate.HulkbusterOrbit;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterCall;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterUplink;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EmergencyExit;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;

/**
 * v0.18.11 (user: "it should work the same as the hb 1 where u can wear another suit underneath the hulkbuster armour"): the Hulkbuster V2
 * over another suit, for every way in and out. The suit under it is never deleted, dropped, doubled or changed.
 */
public class IronManHulkbusterV2InnerSuitGameTests implements FabricGameTest {
	private static final String V2 = EraThree.HULKBUSTER, V1 = HulkbusterCrate.SUIT_ID, OLD = "mark_2";
	private static final float INT = 333f, EN = 44f;

	/** Tony in {@link #OLD}, part worn down, on open ground. */
	private static ServerPlayer pilot(GameTestHelper h, String old) {
		ServerPlayer p = tony(h);
		BlockPos at = h.absolutePos(new BlockPos(3, 2, 4));
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		p.setOnGround(true);
		dress(p, old);
		return p;
	}

	private static void dress(ServerPlayer p, String old) {
		wear(p, old);
		IronManEnergy.setIntegrity(p, old, INT);
		IronManEnergy.setEnergy(p, old, EN);
	}

	private static ItemStack uplink(GameTestHelper h, ServerPlayer p, float integrity) {
		List<ItemStack> four = new ArrayList<>();
		for (var t : TYPES) {
			four.add(new ItemStack(IronManItems.armor(V2, t)));
		}
		return HulkbusterCrate.mintUplink(p, four, integrity, h.getLevel(), p.blockPosition());
	}

	private static int count(ServerPlayer p, String suit) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			n += p.getInventory().getItem(i).getItem() instanceof IronManArmorItem a && a.suitId().equals(suit) ? 1 : 0;
		}
		for (int i = 0; i < 4; i++) {
			n += HulkbusterInnerSuit.stashed(p, i).getItem() instanceof IronManArmorItem a && a.suitId().equals(suit) ? 1 : 0;
		}
		return n;
	}

	private static int dropped(GameTestHelper h, ServerPlayer p, String suit) {
		return h.getLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(10),
				e -> e.getItem().getItem() instanceof IronManArmorItem a && a.suitId().equals(suit)).size();
	}

	private static void under(GameTestHelper h, ServerPlayer p, String old, String how) {
		h.assertTrue(IronManArmor.wearingFullSuit(p, V2), how + ": the V2 is on");
		h.assertTrue(HulkbusterInnerSuit.has(p) && old.equals(HulkbusterInnerSuit.stashedSuit(p)), how + ": the suit is under it");
		h.assertTrue(count(p, old) == 4 && dropped(h, p, old) == 0, how + ": all four, " + count(p, old));
		for (int i = 0; i < p.getInventory().items.size(); i++) {
			h.assertFalse(p.getInventory().items.get(i).getItem() instanceof IronManArmorItem a && old.equals(a.suitId()), how + ": none in the pack");
		}
		HulkbusterInnerSuit.tick(p);
		h.assertTrue(HulkbusterInnerSuit.has(p), how + ": it stays there");
		h.assertFalse(IronManFaceplate.isOpen(p), how + ": the V2's helmet is shut");
	}

	private static void back(GameTestHelper h, ServerPlayer p, String old, String how) {
		HulkbusterInnerSuit.tick(p);
		h.assertTrue(IronManArmor.wearingFullSuit(p, old) && !HulkbusterInnerSuit.has(p), how + ": back in the suit");
		h.assertTrue(count(p, old) == 4 && dropped(h, p, old) == 0, how + ": four pieces");
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, old) - INT) < 1f, how + ": its integrity, " + IronManEnergy.integrity(p, old));
		h.assertTrue(Math.abs(IronManEnergy.energy(p, old) - EN) < 1f, how + ": its energy, " + IronManEnergy.energy(p, old));
		h.assertTrue(old.equals(TonyStark.state(p).activeSuit), how + ": it is the active suit");
	}

	/** In the V2 (called with its Uplink, already shut) over {@code old}. */
	private static ServerPlayer inside(GameTestHelper h, String old) {
		ServerPlayer p = pilot(h, old);
		h.assertTrue(HulkbusterUplink.use(p, uplink(h, p, 1700f)), "called");
		shut(p);
		return p;
	}

	private static void shut(ServerPlayer p) {
		HulkbusterAssembly.forgetForTests(p);
		p.removeAttached(ModAttachments.HULKBUSTER_2_BUILD);
	}

	private static void done(GameTestHelper h, ServerPlayer p) {
		h.getLevel().getEntitiesOfClass(IronManSentryEntity.class, p.getBoundingBox().inflate(16), s -> p.getUUID().equals(s.ownerId())).forEach(IronManSentryEntity::discard);
		leave(h, p);
	}

	// ------------------------------------------------------------------ in and out by the Uplink

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
	public void theUplinkOverASuitAndBack(GameTestHelper h) {
		ServerPlayer p = pilot(h, OLD);
		ItemStack key = uplink(h, p, 1700f);
		HulkbusterOrbit.Slot slot = HulkbusterOrbit.get(h.getLevel().getServer()).slotOfKey(key);
		for (int i = 0; i < 36; i++) {
			if (p.getInventory().items.get(i).isEmpty()) {
				p.getInventory().items.set(i, new ItemStack(Items.DIRT)); // a full pack changes nothing
			}
		}
		IronManFaceplate.toggle(p);
		h.assertTrue(HulkbusterUplink.use(p, key), "called over the Mk VI");
		under(h, p, OLD, "uplink");
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, V2) - 1700f) < 1f, "the V2 has its own integrity");
		h.onEachTick(() -> {
			if (!p.isRemoved()) {
				HulkbusterAssembly.tickForTests(p);
				h.assertTrue(count(p, OLD) == 4, "four pieces of the suit at every moment");
				h.assertTrue(count(p, V2) + slot.pieces().size() == 4, "and of the V2");
			}
		});
		boolean[] up = { false };
		h.succeedWhen(() -> {
			h.assertFalse(HulkbusterAssembly.running(p), "still busy");
			if (!up[0]) {
				p.setOnGround(true);
				h.assertTrue(HulkbusterUplink.use(p, key), "back up");
				up[0] = true;
				h.fail("coming off");
			}
			h.assertTrue(slot.inOrbit && Math.abs(slot.integrity - 1700f) < 1f, "in orbit as it was");
			back(h, p, OLD, "to orbit");
			done(h, p);
		});
	}

	/** An Era I suit (it only comes off in a Gantry), a cloaked one, one with its helmet folded back, a big Sentry Age one. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyKindOfSuitGoesUnderIt(GameTestHelper h) {
		for (String old : new String[] { "mark_1", "mark_v", "mark_9", "mark_12", "mark_14" }) {
			ServerPlayer p = pilot(h, old);
			if (com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.has(old)) {
				com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.choose(p, com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.CLOAK);
			} else {
				IronManFaceplate.toggle(p);
			}
			h.assertTrue(HulkbusterUplink.use(p, uplink(h, p, 1700f)), "called over " + old);
			under(h, p, old, old);
			com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.tickForTests(p);
			h.assertFalse(com.projecthero.mod.ironman.SuitCloak.hides(p), old + ": the V2 is not cloaked");
			shut(p);
			h.assertTrue(IronManSentryEntity.deploy(p) != null, "out of it");
			back(h, p, old, old);
			done(h, p);
		}
		h.succeed();
	}

	/** Ordinary armour too, and no free slot is needed. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void otherArmourGoesUnderItToo(GameTestHelper h) {
		ServerPlayer p = pilot(h, OLD);
		for (EquipmentSlot s : SLOTS) {
			p.setItemSlot(s, ItemStack.EMPTY);
		}
		ItemStack chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
		chest.setDamageValue(17);
		p.setItemSlot(EquipmentSlot.CHEST, chest.copy());
		h.assertTrue(HulkbusterUplink.use(p, uplink(h, p, 1700f)), "called");
		h.assertTrue(ItemStack.matches(HulkbusterInnerSuit.stashed(p, 1), chest), "kept as it is");
		shut(p);
		IronManSentryEntity.deploy(p);
		HulkbusterInnerSuit.tick(p);
		h.assertTrue(ItemStack.matches(p.getItemBySlot(EquipmentSlot.CHEST), chest) && !HulkbusterInnerSuit.has(p), "and back on");
		done(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ the other ways in

	@GameTest(template = EMPTY_STRUCTURE)
	public void intoTheParkedSuitAndOutAgain(GameTestHelper h) {
		ServerPlayer p = inside(h, OLD);
		IronManSentryEntity s = park(h, p);
		back(h, p, OLD, "Sentry Mode");
		h.assertTrue(s.canWrap(p), "the parked V2 lets somebody in a suit in");
		p.moveTo(s.getX(), s.getY(), s.getZ() + 2);
		h.assertTrue(s.use(p, false), "a right-click starts the step in");
		s.equipOnto(p);
		under(h, p, OLD, "stepped in");
		shut(p);
		// H, for one that is parked further off
		IronManSentryEntity again = park(h, p);
		HulkbusterInnerSuit.tick(p);
		HulkbusterCall.arrive(p, again, 0f);
		under(h, p, OLD, "called with H");
		done(h, p);
		h.succeed();
	}

	/** Its four pieces in the pack, something else on. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void fromThePackOverOtherArmour(GameTestHelper h) {
		ServerPlayer p = pilot(h, OLD);
		for (EquipmentSlot s : SLOTS) {
			p.setItemSlot(s, ItemStack.EMPTY);
		}
		p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
		for (var t : TYPES) {
			p.getInventory().add(new ItemStack(IronManItems.armor(V2, t)));
		}
		h.assertTrue(IronManSuitUpManager.quickEquip(p, V2) && IronManArmor.wearingFullSuit(p, V2), "on");
		h.assertTrue(HulkbusterInnerSuit.stashed(p, 2).is(Items.IRON_LEGGINGS), "the leggings under it");
		done(h, p);
		h.succeed();
	}

	/** Swapped on piece by piece in the armour slots, over a suit whose helmet is folded back: the V2's helmet is there, and shut. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void byHandOverAnOpenHelmet(GameTestHelper h) {
		ServerPlayer p = pilot(h, "mark_14");
		IronManHandEquip.tick(p);
		IronManFaceplate.toggle(p);
		h.assertTrue(IronManFaceplate.isOpen(p), "folded back");
		for (int i = 0; i < 4; i++) {
			ItemStack old = p.getItemBySlot(SLOTS[i]).copy();
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(V2, TYPES[i])));
			p.getInventory().add(old);
			IronManHandEquip.tick(p);
		}
		h.assertTrue(IronManArmor.wearingFullSuit(p, V2) && count(p, "mark_14") == 4, "all swapped");
		h.assertFalse(IronManFaceplate.isOpen(p), "its helmet is shut");
		done(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ the other ways out

	@GameTest(template = EMPTY_STRUCTURE)
	public void wreckedPulledOffOrRevoked(GameTestHelper h) {
		ServerPlayer p = inside(h, OLD);
		IronManEnergy.setIntegrity(p, V2, 0f);
		EmergencyExit.exit(p, IronManSuits.byId(V2));
		h.assertFalse(HulkbusterInnerSuit.wearingOuter(p), "thrown out");
		back(h, p, OLD, "wrecked");
		done(h, p);
		// a hand takes the pieces, one after another
		ServerPlayer q = inside(h, OLD);
		for (EquipmentSlot s : SLOTS) {
			HulkbusterInnerSuit.tick(q);
			h.assertTrue(HulkbusterInnerSuit.has(q), "not before the last piece is off");
			q.setItemSlot(s, ItemStack.EMPTY);
		}
		back(h, q, OLD, "by hand");
		done(h, q);
		ServerPlayer r = inside(h, OLD);
		TonyStark.revoke(r);
		IronManArmor.enforce(r);
		HulkbusterInnerSuit.tick(r);
		h.assertTrue(!IronManArmor.wearingAnyIronMan(r) && count(r, OLD) == 4 && count(r, V2) == 4, "revoked: both in the pack");
		done(h, r);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void deathAndLoggingOut(GameTestHelper h) {
		ServerPlayer p = inside(h, OLD);
		CompoundTag tag = new CompoundTag();
		p.saveWithoutId(tag);
		p.removeAttached(ModAttachments.HULKBUSTER_INNER_SUIT);
		p.load(tag);
		under(h, p, OLD, "logged out and in");
		GameRules.BooleanValue rule = h.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
		boolean was = rule.get();
		try {
			rule.set(true, h.getLevel().getServer());
			HulkbusterInnerSuit.onDeath(p);
			h.assertTrue(count(p, OLD) == 4, "keepInventory keeps it");
			rule.set(false, h.getLevel().getServer());
			HulkbusterInnerSuit.onDeath(p);
			h.assertTrue(!HulkbusterInnerSuit.has(p) && p.getAttachedOrElse(ModAttachments.KEPT_ON_DEATH, java.util.List.of()).size() == 4, "else it comes back after the respawn");
		} finally {
			rule.set(was, h.getLevel().getServer());
		}
		h.getLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(10)).forEach(ItemEntity::discard);
		done(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ never one Hulkbuster in the other, never a lost stack

	@GameTest(template = EMPTY_STRUCTURE)
	public void neverOneHulkbusterInTheOther(GameTestHelper h) {
		ServerPlayer p = pilot(h, V1);
		ItemStack key = uplink(h, p, 1700f);
		h.assertFalse(HulkbusterUplink.use(p, key), "not over the Hulkbuster I");
		h.assertTrue(IronManArmor.wearingFullSuit(p, V1) && count(p, V2) == 0 && !HulkbusterInnerSuit.has(p), "nothing moved");
		dress(p, V2);
		IronManSentryEntity v2 = park(h, p);
		dress(p, V1);
		h.assertFalse(v2.canWrap(p), "nor by stepping in");
		done(h, p);
		h.succeed();
	}

	/** Vanilla's Inventory.add says yes in Creative with a full pack, and the stack is gone. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aFullCreativePackDeletesNothing(GameTestHelper h) {
		ServerPlayer p = pilot(h, OLD);
		p.setGameMode(GameType.CREATIVE);
		for (int i = 0; i < 36; i++) {
			p.getInventory().items.set(i, new ItemStack(Items.DIRT, 64));
		}
		IronManSuitUpManager.giveBack(p, p.getItemBySlot(EquipmentSlot.CHEST).copyAndClear());
		h.assertTrue(dropped(h, p, OLD) == 1, "at their feet instead");
		h.getLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(10)).forEach(ItemEntity::discard);
		done(h, p);
		h.succeed();
	}
}
