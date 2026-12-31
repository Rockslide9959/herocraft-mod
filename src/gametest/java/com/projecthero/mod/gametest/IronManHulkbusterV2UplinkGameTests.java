package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.TYPES;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.crate.HulkbusterCrate;
import com.projecthero.mod.ironman.crate.HulkbusterOrbit;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformMenu;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterUplink;
import com.projecthero.mod.ironman.item.HulkbusterUplinkItem;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** v0.18.11 (user): the Hulkbuster V2's Uplink: down from orbit, back up, home to a platform -- the suit always in exactly one place. */
public class IronManHulkbusterV2UplinkGameTests implements FabricGameTest {
	private static final String V2 = EraThree.HULKBUSTER, V1 = HulkbusterCrate.SUIT_ID;

	private static ServerPlayer pilot(GameTestHelper h) {
		ServerPlayer p = tony(h);
		BlockPos at = h.absolutePos(new BlockPos(3, 2, 4));
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		p.setOnGround(true);
		return p;
	}

	private static List<ItemStack> four(String suit) {
		List<ItemStack> out = new ArrayList<>();
		for (var t : TYPES) {
			out.add(new ItemStack(IronManItems.armor(suit, t)));
		}
		return out;
	}

	private static HulkbusterOrbit orbit(GameTestHelper h) {
		return HulkbusterOrbit.get(h.getLevel().getServer());
	}

	/** A suit already up in orbit, its Uplink in the pack. */
	private static ItemStack uplink(GameTestHelper h, ServerPlayer p, String suit, float integrity) {
		return HulkbusterCrate.mintUplink(p, four(suit), integrity, h.getLevel(), p.blockPosition());
	}

	private static IronManSuitPlatformBlockEntity platform(GameTestHelper h, ServerPlayer owner, BlockPos rel, String suit, float integrity) {
		h.setBlock(rel, IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		IronManSuitPlatformBlockEntity be = (IronManSuitPlatformBlockEntity) h.getBlockEntity(rel);
		be.bindTo(owner.getUUID());
		for (ItemStack piece : suit == null ? List.<ItemStack>of() : four(suit)) {
			IronManEnergy.stampStack(piece, IronManEnergy.FULL, integrity);
			h.assertTrue(be.store(piece), "racked");
		}
		return be;
	}

	private static int carried(ServerPlayer p, String suit) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			n += p.getInventory().getItem(i).getItem() instanceof IronManArmorItem a && a.suitId().equals(suit) ? 1 : 0;
		}
		return n;
	}

	private static void each(GameTestHelper h, ServerPlayer p, Runnable then) {
		h.onEachTick(() -> {
			if (!p.isRemoved()) {
				HulkbusterAssembly.tickForTests(p);
				then.run();
			}
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void thePlatformHandsItOverAndRacksItAgain(GameTestHelper h) {
		ServerPlayer p = pilot(h);
		IronManSuitPlatformBlockEntity be = platform(h, p, new BlockPos(6, 2, 6), V2, 1500f);
		IronManSuitPlatformMenu menu = (IronManSuitPlatformMenu) be.createMenu(1, p.getInventory(), p);
		h.assertTrue(menu.offersUplink() && !menu.offersRelink(), "the Uplink button is there");
		h.assertTrue(menu.clickMenuButton(p, IronManSuitPlatformMenu.UPLINK_BUTTON) && be.isEmptyPlatform(), "the suit is off the rack");
		ItemStack key = p.getMainHandItem();
		h.assertTrue(key.is(IronManItems.HULKBUSTER_2_UPLINK), "a Mk XV Uplink, not the first one's");
		HulkbusterOrbit.Slot slot = orbit(h).slotOfKey(key);
		h.assertTrue(slot != null && slot.inOrbit && slot.suit.equals(V2) && slot.pieces().size() == 4 && Math.abs(slot.integrity - 1500f) < 1f, "in orbit, as it was");
		// lost: Re-link names it and kills the old key
		p.getInventory().clearContent();
		h.assertTrue(menu.offersRelink() && menu.relinkSuit().equals(V2), "Re-link, for the V2");
		h.assertTrue(menu.clickMenuButton(p, IronManSuitPlatformMenu.RELINK_BUTTON), "re-linked");
		ItemStack again = p.getMainHandItem();
		h.assertTrue(again.is(IronManItems.HULKBUSTER_2_UPLINK) && orbit(h).slotOfKey(again) == slot && orbit(h).slotOfKey(key) == null, "one live key");
		h.assertTrue(be.storeUplink(p, again) && again.isEmpty() && be.isFull() && V2.equals(be.storedSuitId()), "home and racked");
		h.assertTrue(Math.abs(be.suitIntegrity() - 1500f) < 1f && orbit(h).slot(slot.id) == null, "as it was, and nowhere else");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void comesDownAndGoesBackUp(GameTestHelper h) {
		ServerPlayer p = pilot(h);
		ItemStack key = uplink(h, p, V2, 1300f);
		HulkbusterOrbit.Slot slot = orbit(h).slotOfKey(key);
		h.assertTrue(HulkbusterUplink.use(p, key), "called");
		h.assertTrue(HulkbusterAssembly.running(p) && IronManArmor.wearingFullSuit(p, V2) && !slot.inOrbit && slot.pieces().isEmpty(), "all four worn at once, its own suit-up");
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, V2) - 1300f) < 1f && !key.isEmpty(), "integrity kept, the Uplink too");
		h.assertFalse(HulkbusterUplink.use(p, key), "not in the middle of it");
		each(h, p, () -> h.assertTrue(carried(p, V2) + slot.pieces().size() == 4, "four pieces at every moment"));
		boolean[] up = { false };
		h.succeedWhen(() -> {
			h.assertFalse(HulkbusterAssembly.running(p), "still busy");
			if (!up[0]) {
				p.setOnGround(true);
				h.assertTrue(HulkbusterUplink.use(p, key), "back up");
				up[0] = true;
				h.fail("coming off");
			}
			h.assertTrue(slot.inOrbit && !IronManArmor.wearingAnyIronMan(p) && carried(p, V2) == 0, "in orbit, nothing left here");
			h.assertTrue(Math.abs(slot.integrity - 1300f) < 1f, "nothing was mended: " + slot.integrity);
			h.assertTrue(orbit(h).slotOfKey(key) == slot, "the same Uplink still calls it");
			leave(h, p);
		});
	}

	/** Carried off while it is coming off: it stays worn, the slot stays empty, and the Uplink can be used again. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void cutShortItStaysWorn(GameTestHelper h) {
		ServerPlayer p = pilot(h);
		ItemStack key = uplink(h, p, V2, 2600f);
		HulkbusterOrbit.Slot slot = orbit(h).slotOfKey(key);
		HulkbusterUplink.use(p, key);
		each(h, p, () -> h.assertTrue(carried(p, V2) + slot.pieces().size() == 4, "four pieces at every moment"));
		int[] step = { 0, 0 };
		h.succeedWhen(() -> {
			if (step[0] == 0) {
				h.assertFalse(HulkbusterAssembly.running(p), "going on");
				p.setOnGround(true);
				h.assertTrue(HulkbusterUplink.use(p, key), "coming off");
				step[0] = 1;
			}
			if (step[0] == 1 && ++step[1] == 20) {
				p.moveTo(p.getX() + 30, p.getY(), p.getZ());
				step[0] = 2;
			}
			h.assertTrue(step[0] == 2 && !HulkbusterAssembly.running(p), "under way");
			h.assertTrue(IronManArmor.wearingFullSuit(p, V2) && !slot.inOrbit, "worn, not in orbit");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void staysUpThereWhenItCannotCome(GameTestHelper h) {
		ServerPlayer p = pilot(h);
		ItemStack key = uplink(h, p, V2, 2600f);
		HulkbusterOrbit.Slot slot = orbit(h).slotOfKey(key);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 5, z), Blocks.STONE);
			}
		}
		h.assertFalse(HulkbusterUplink.use(p, key), "three blocks of room");
		h.assertTrue(slot.inOrbit && carried(p, V2) == 0, "it stays up there");
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 5, z), Blocks.AIR);
			}
		}
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		for (int i = 0; i < 36; i++) {
			if (p.getInventory().items.get(i).isEmpty()) {
				p.getInventory().items.set(i, new ItemStack(Items.DIRT));
			}
		}
		h.assertTrue(HulkbusterUplink.use(p, key), "a full pack does not matter");
		h.assertTrue(com.projecthero.mod.ironman.HulkbusterInnerSuit.stashed(p, 1).is(Items.DIAMOND_CHESTPLATE) && IronManArmor.wearingFullSuit(p, V2), "the chestplate stays on under it");
		leave(h, p);
		h.succeed();
	}

	/** Somebody owns both Hulkbusters: each Uplink opens its own slot only. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void eachUplinkOnlyTouchesItsOwnSuit(GameTestHelper h) {
		ServerPlayer p = pilot(h);
		ItemStack one = uplink(h, p, V1, 900f), two = uplink(h, p, V2, 2000f), other = uplink(h, p, V2, 1000f);
		HulkbusterOrbit.Slot a = orbit(h).slotOfKey(one), b = orbit(h).slotOfKey(two), c = orbit(h).slotOfKey(other);
		h.assertTrue(a.suit.equals(V1) && b.suit.equals(V2) && b != c && one.is(IronManItems.HULKBUSTER_UPLINK), "three suits, three slots");
		h.assertTrue(HulkbusterUplinkItem.suitOf(one).equals(V1) && HulkbusterUplinkItem.suitOf(two).equals(V2), "each says whose it is");
		// a key can't be made to open the other kind's slot
		ItemStack forged = new ItemStack(IronManItems.HULKBUSTER_2_UPLINK);
		HulkbusterOrbit.bindKey(forged, a);
		h.assertTrue(orbit(h).slotOfKey(forged) == null, "a V2 Uplink never opens the first one's slot");
		h.assertTrue(HulkbusterUplink.use(p, two) && !b.inOrbit && a.inOrbit && c.inOrbit, "only its own came");
		HulkbusterAssembly.forgetForTests(p); // shut
		h.assertFalse(HulkbusterUplink.use(p, other), "not that one's suit");
		h.assertFalse(HulkbusterCrate.use(p, one, false), "nor the first one round it");
		h.assertTrue(a.inOrbit && c.inOrbit && IronManArmor.wearingFullSuit(p, V2), "nothing moved");
		// Re-link: the one whose key is gone
		p.getInventory().items.replaceAll(s -> s == two || s.is(IronManItems.HULKBUSTER_UPLINK) ? ItemStack.EMPTY : s);
		h.assertTrue(HulkbusterCrate.relink(p).is(IronManItems.HULKBUSTER_UPLINK), "the first one's");
		h.assertTrue(HulkbusterCrate.relink(p).is(IronManItems.HULKBUSTER_2_UPLINK) && HulkbusterCrate.relink(p) == null, "then the V2's, then nothing");
		leave(h, p);
		h.succeed();
	}

	/** Two players with a copied key: the suit goes to the first, the second is told who has it. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aCopiedKeyIsNotASecondSuit(GameTestHelper h) {
		ServerPlayer p = pilot(h), q = pilot(h);
		q.moveTo(q.getX() + 2, q.getY(), q.getZ());
		ItemStack key = uplink(h, p, V2, 2600f), copy = key.copy();
		q.getInventory().items.set(0, copy);
		h.assertTrue(HulkbusterUplink.use(p, key), "the first call");
		h.assertFalse(HulkbusterUplink.use(q, copy), "it is taken");
		h.assertTrue(carried(p, V2) == 4 && carried(q, V2) == 0, "one suit");
		leave(h, p);
		leave(h, q);
		h.succeed();
	}

	/** Parked in Sentry Mode, or taken off into the pack: its Uplink sends it back up. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void sendsAParkedOrCarriedSuitBackUp(GameTestHelper h) {
		ServerPlayer p = pilot(h);
		ItemStack key = uplink(h, p, V2, 1700f);
		HulkbusterOrbit.Slot slot = orbit(h).slotOfKey(key);
		HulkbusterUplink.use(p, key);
		HulkbusterAssembly.forgetForTests(p);
		IronManSentryEntity s = IronManSentryEntity.deploy(p);
		h.assertTrue(s != null && !IronManArmor.wearingAnyIronMan(p), "parked");
		h.runAfterDelay(80, () -> {
			h.assertTrue(HulkbusterUplink.use(p, key), "recalled");
			h.assertTrue(s.isRemoved() && slot.inOrbit && slot.pieces().size() == 4 && carried(p, V2) == 0, "up there, not here");
			h.assertTrue(Math.abs(slot.integrity - 1700f) < 1f, "as it was");
			for (ItemStack piece : orbit(h).takeDown(slot)) {
				p.getInventory().add(piece);
			}
			ItemStack lent = p.getInventory().items.stream().filter(i -> i.getItem() instanceof IronManArmorItem).findFirst().orElseThrow();
			ItemStack away = lent.split(1);
			h.assertFalse(HulkbusterUplink.use(p, key), "three pieces are not a suit");
			h.assertTrue(carried(p, V2) == 3 && !slot.inOrbit, "nothing moved");
			p.getInventory().add(away);
			h.assertTrue(HulkbusterUplink.use(p, key) && slot.inOrbit && carried(p, V2) == 0, "all four: back up");
			leave(h, p);
			h.succeed();
		});
	}

	/** Dying while it goes on: the pieces end up in one place, and orbit has none of them. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void dyingHalfWayDoublesNothing(GameTestHelper h) {
		ServerPlayer p = pilot(h);
		ItemStack key = uplink(h, p, V2, 2600f);
		HulkbusterOrbit.Slot slot = orbit(h).slotOfKey(key);
		HulkbusterUplink.use(p, key);
		AABB round = p.getBoundingBox().inflate(16);
		each(h, p, () -> {
		});
		h.runAfterDelay(30, () -> p.die(h.getLevel().damageSources().genericKill()));
		h.runAfterDelay(40, () -> {
			int dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, round, e -> e.getItem().getItem() instanceof IronManArmorItem a && a.suitId().equals(V2)).size();
			h.assertFalse(HulkbusterAssembly.running(p), "over");
			int stands = h.getLevel().getEntitiesOfClass(com.projecthero.mod.ironman.entity.IronManSentryEntity.class, round, e -> e.suitId().equals(V2)).size(); // (v0.18.11: it stays where they died)
			int lies = h.getLevel().getEntitiesOfClass(com.projecthero.mod.ironman.entity.LeftSuitEntity.class, round).stream().mapToInt(e -> (int) e.holds().stream()
					.filter(s -> s.getItem() instanceof IronManArmorItem a && a.suitId().equals(V2)).count()).sum();
			h.assertTrue(dropped + carried(p, V2) + stands * 4 + lies == 4 && !slot.inOrbit, "four pieces: " + dropped + " dropped, " + carried(p, V2) + " kept, " + stands + " standing, " + lies + " lying");
			leave(h, p);
			h.succeed();
		});
	}

	/** Saved and loaded: both kinds come back as they were, and a slot from before this version is a Hulkbuster I. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void savedSlotsKeepTheirSuit(GameTestHelper h) {
		ServerPlayer p = pilot(h);
		var reg = h.getLevel().registryAccess();
		HulkbusterOrbit o = new HulkbusterOrbit();
		HulkbusterOrbit.Slot a = o.create(p.getUUID(), four(V1), 900f), b = o.create(p.getUUID(), four(V2), 2100f);
		CompoundTag tag = o.save(new CompoundTag(), reg);
		HulkbusterOrbit back = HulkbusterOrbit.load(tag, reg);
		h.assertTrue(back.slot(b.id).suit.equals(V2) && Math.abs(back.slot(b.id).integrity - 2100f) < 1f && back.slot(b.id).pieces().size() == 4, "the V2");
		tag.getList("Slots", Tag.TAG_COMPOUND).forEach(t -> ((CompoundTag) t).remove("Suit"));
		HulkbusterOrbit.Slot old = HulkbusterOrbit.load(tag, reg).slot(a.id);
		h.assertTrue(old.suit.equals(V1) && old.inOrbit && Math.abs(old.integrity - 900f) < 1f, "an old slot is the first Hulkbuster's");
		leave(h, p);
		h.succeed();
	}
}
