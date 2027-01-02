package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.IronManFaceplate;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.gantry.GantryArms;
import com.projecthero.mod.ironman.gantry.GantryFilm;
import com.projecthero.mod.ironman.gantry.GantryTimeline;
import com.projecthero.mod.ironman.gantry.StarkGantry;
import com.projecthero.mod.ironman.gantry.StarkGantryFloorBlock;
import com.projecthero.mod.ironman.gantry.StarkGantryFloorBlockEntity;
import com.projecthero.mod.ironman.gantry.SuitFilm;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuitFx;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.network.StarkGantryMenuPayload;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.15.4, explicit user request: the Stark Gantry -- a 5x5 piston floor whose robotic arms put a suit racked on a Suit
 * Platform within 20 blocks onto the player, and take it off again (replacing the Suit Platform's own robotic-arm
 * deploy / retrieve). Formation, the 20-block listing, the equip and unequip sequences, and every way a sequence can be
 * interrupted -- each checked for "every piece exists exactly once, every tick". Timings read {@link GantryTimeline}.
 */
public class IronManGantryV0154GameTests implements FabricGameTest {
	private static final String SUIT = "mark_iii";
	/** Rack-slot order (0 HEAD, 1 CHEST, 2 LEGS, 3 FEET), the Suit Platform's layout. */
	private static final ArmorItem.Type[] TYPES = {
			ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	private static final BlockPos CENTRE = new BlockPos(2, 1, 2);
	/** Rack slot -> armour slot. */
	private static final EquipmentSlot[] SLOT_OF = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final BlockPos PLATFORM = new BlockPos(6, 2, 6);

	// ------------------------------------------------------------------ helpers (also used by HeroPackGameTests)

	/** Lay a complete 5x5 gantry floor centred on {@code centre} (relative). */
	public static void floor(GameTestHelper h, BlockPos centre) {
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				h.setBlock(centre.offset(dx, 0, dz), IronManBlocks.STARK_GANTRY_FLOOR);
			}
		}
	}

	/** Stand {@code p} on the middle of the tile at {@code tile} (relative), facing north. */
	public static void standOn(GameTestHelper h, ServerPlayer p, BlockPos tile) {
		Vec3 v = Vec3.atBottomCenterOf(h.absolutePos(tile.above()));
		p.setPos(v.x, v.y, v.z);
		p.setYRot(180f);
		p.setYHeadRot(180f);
	}

	private static ServerPlayer stark(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		return p;
	}

	private static ServerPlayer suited(GameTestHelper h) {
		ServerPlayer p = stark(h);
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(IronManSuitUpManager.slotFor(TYPES[i]), marked(SUIT, TYPES[i]));
		}
		TonyStark.setActiveSuit(p, SUIT);
		return p;
	}

	/** A piece with a unique name, so the test can follow that exact stack around. */
	private static ItemStack marked(String suit, ArmorItem.Type t) {
		ItemStack s = new ItemStack(IronManItems.armor(suit, t));
		s.set(DataComponents.CUSTOM_NAME, Component.literal("gantry-test-" + t.getName()));
		return s;
	}

	private static boolean isMarked(ItemStack s, ArmorItem.Type t) {
		return s.getItem() instanceof IronManArmorItem a && a.getType() == t && s.has(DataComponents.CUSTOM_NAME)
				&& s.get(DataComponents.CUSTOM_NAME).getString().equals("gantry-test-" + t.getName());
	}

	private static IronManSuitPlatformBlockEntity platform(GameTestHelper h, ServerPlayer owner, BlockPos rel, boolean racked) {
		h.setBlock(rel, IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		IronManSuitPlatformBlockEntity be = (IronManSuitPlatformBlockEntity) h.getBlockEntity(rel);
		// bound to this test's player: an unowned rack is visible to every other test's suit calls (cross-test pollution)
		be.bindTo(owner.getUUID());
		if (racked) {
			for (ArmorItem.Type t : TYPES) {
				h.assertTrue(be.store(marked(SUIT, t)), "racked " + t.getName());
			}
		}
		return be;
	}

	private static StarkGantryFloorBlockEntity centre(GameTestHelper h) {
		return (StarkGantryFloorBlockEntity) h.getBlockEntity(CENTRE);
	}

	/** Copies of the marked {@code t} anywhere: worn, carried, racked on any of {@code racks}, in the floor, dropped. */
	private static int copies(GameTestHelper h, ServerPlayer p, ArmorItem.Type t, IronManSuitPlatformBlockEntity... racks) {
		int n = 0;
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			n += isMarked(p.getItemBySlot(slot), t) ? 1 : 0;
		}
		for (ItemStack s : p.getInventory().items) {
			n += isMarked(s, t) ? 1 : 0;
		}
		for (IronManSuitPlatformBlockEntity r : racks) {
			if (!r.isRemoved()) {
				for (int i = 0; i < 4; i++) {
					n += isMarked(r.getItem(i), t) ? 1 : 0;
				}
			}
		}
		if (h.getBlockEntity(CENTRE) instanceof StarkGantryFloorBlockEntity g) {
			for (int i = 0; i < 4; i++) {
				n += isMarked(g.buffered(i), t) ? 1 : 0;
			}
		}
		// only this test's own 8x8x8 space (neighbouring tests' drops must not be counted)
		AABB box = new AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(8, 8, 8).inflate(0.5);
		for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, box)) {
			n += isMarked(e.getItem(), t) ? 1 : 0;
		}
		return n;
	}

	private static void assertEachOnce(GameTestHelper h, ServerPlayer p, String when, IronManSuitPlatformBlockEntity... racks) {
		for (ArmorItem.Type t : TYPES) {
			int c = copies(h, p, t, racks);
			h.assertTrue(c == 1, t.getName() + " must exist exactly once " + when + ", found " + c);
		}
	}

	private static int worn(ServerPlayer p) {
		int n = 0;
		for (ArmorItem.Type t : TYPES) {
			n += p.getItemBySlot(IronManSuitUpManager.slotFor(t)).getItem() instanceof IronManArmorItem ? 1 : 0;
		}
		return n;
	}

	private static int racked(IronManSuitPlatformBlockEntity be) {
		int n = 0;
		for (int i = 0; i < 4; i++) {
			n += be.getItem(i).getItem() instanceof IronManArmorItem ? 1 : 0;
		}
		return n;
	}

	private static boolean anyTileOpen(GameTestHelper h) {
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				var st = h.getBlockState(CENTRE.offset(dx, 0, dz));
				if (st.hasProperty(StarkGantryFloorBlock.OPEN) && st.getValue(StarkGantryFloorBlock.OPEN)) {
					return true;
				}
			}
		}
		return false;
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static void assertReleased(GameTestHelper h, ServerPlayer p) {
		h.assertFalse(centre(h).running(), "the gantry has stopped");
		h.assertFalse(IronManSuitPlatformBlockEntity.isFrozen(p), "the player can move again");
		h.assertFalse(IronManSuitUpManager.inTransition(p), "the suit-up hold is handed back");
		h.assertTrue(centre(h).bufferEmpty(), "nothing is left in the floor");
	}

	// ------------------------------------------------------------------ formation

	@GameTest(template = EMPTY_STRUCTURE)
	public void aGantryIsACompleteFiveByFive(GameTestHelper h) {
		h.assertTrue(StarkGantry.findCentre(h.getLevel(), h.absolutePos(CENTRE)) == null, "no floor, no gantry");
		floor(h, CENTRE);
		BlockPos c = h.absolutePos(CENTRE);
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				BlockPos found = StarkGantry.findCentre(h.getLevel(), c.offset(dx, 0, dz));
				h.assertTrue(c.equals(found), "standing on tile " + dx + "," + dz + " finds the centre, got " + found);
			}
		}
		h.assertTrue(StarkGantry.complete(h.getLevel(), c), "complete");
		// one corner missing: no longer a gantry anywhere on it
		h.setBlock(CENTRE.offset(2, 0, -2), Blocks.STONE);
		h.assertFalse(StarkGantry.complete(h.getLevel(), c), "a missing corner breaks it");
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (dx == 2 && dz == -2) {
					continue;
				}
				h.assertTrue(StarkGantry.findCentre(h.getLevel(), c.offset(dx, 0, dz)) == null, "incomplete: no centre from "
						+ dx + "," + dz);
			}
		}
		// a 4x5 strip is not a gantry either
		h.setBlock(CENTRE.offset(2, 0, -2), IronManBlocks.STARK_GANTRY_FLOOR);
		for (int dz = -2; dz <= 2; dz++) {
			h.setBlock(CENTRE.offset(-2, 0, dz), Blocks.AIR);
		}
		h.assertTrue(StarkGantry.findCentre(h.getLevel(), c) == null, "4 x 5 is not enough");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hOffTheFloorOrIncompleteIsRefusedWithAReason(GameTestHelper h) {
		ServerPlayer p = stark(h);
		platform(h, p, PLATFORM, true);
		floor(h, CENTRE);
		h.setBlock(CENTRE.offset(-2, 0, -2), Blocks.STONE);
		standOn(h, p, CENTRE);
		h.assertTrue(StarkGantry.centreUnder(p) == null, "an incomplete floor is no gantry");
		h.assertFalse(StarkGantry.beginEquip(p, h.absolutePos(PLATFORM)), "refused on an incomplete floor");
		h.assertTrue(racked((IronManSuitPlatformBlockEntity) h.getBlockEntity(PLATFORM)) == 4, "nothing left the rack");
		h.setBlock(CENTRE.offset(-2, 0, -2), IronManBlocks.STARK_GANTRY_FLOOR);
		TonyStark.revoke(p);
		h.assertFalse(StarkGantry.beginEquip(p, h.absolutePos(PLATFORM)), "only Tony Stark can use it");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ the 20-block listing

	@GameTest(template = EMPTY_STRUCTURE, batch = "gantry_range")
	public void onlySuitPlatformsWithinTwentyBlocksAreListed(GameTestHelper h) {
		BlockPos c = h.absolutePos(CENTRE);
		// pure distance: measured from the floor's edge
		h.assertTrue(StarkGantry.inRange(c, c.offset(22, 0, 0)), "20 blocks past the edge is in range");
		h.assertFalse(StarkGantry.inRange(c, c.offset(23, 0, 0)), "21 past the edge is not");
		h.assertTrue(StarkGantry.inRange(c, c.offset(0, 20, 0)) && !StarkGantry.inRange(c, c.offset(0, 21, 0)), "straight up too");

		ServerPlayer p = stark(h);
		floor(h, CENTRE);
		standOn(h, p, CENTRE);
		IronManSuitPlatformBlockEntity near = platform(h, p, PLATFORM, true);
		// two more racks straight above the test (nothing else lives up there): 19 and 23 blocks from the floor
		BlockPos in = c.above(19);
		BlockPos out = c.above(23);
		for (BlockPos at : new BlockPos[] { in, out }) {
			h.getLevel().setBlockAndUpdate(at, IronManBlocks.IRON_MAN_SUIT_PLATFORM.defaultBlockState());
			IronManSuitPlatformBlockEntity be = (IronManSuitPlatformBlockEntity) h.getLevel().getBlockEntity(at);
			be.bindTo(p.getUUID());
			for (ArmorItem.Type t : TYPES) {
				be.store(new ItemStack(IronManItems.armor("mark_vii", t)));
			}
		}
		try {
			StarkGantryMenuPayload menu = StarkGantry.menuFor(h.getLevel(), StarkGantry.centreUnder(p), p);
			List<BlockPos> listed = menu.entries().stream().map(StarkGantryMenuPayload.Entry::platform).toList();
			h.assertTrue(listed.contains(near.getBlockPos()), "the platform beside the floor is listed");
			h.assertTrue(listed.contains(in), "the one 19 blocks away is listed");
			h.assertFalse(listed.contains(out), "the one 23 blocks away is not");
			// v0.15.5: newest Mark first -- the Mark 7 19 blocks up outranks the Mark III beside the floor
			h.assertTrue(listed.get(0).equals(in) && listed.get(1).equals(near.getBlockPos()), "highest Mark first");
			StarkGantryMenuPayload.Entry e = menu.entries().get(1);
			h.assertTrue(e.suitId().equals(SUIT) && e.mask() == 15 && e.distance() <= 4, "with the suit, its pieces and distance");
			h.assertTrue(menu.wornSuit().isEmpty(), "unsuited: the pick list, not Remove armour");
			h.assertFalse(StarkGantry.beginEquip(p, out), "the out-of-range suit can't be picked even if asked for");
		} finally {
			h.getLevel().setBlockAndUpdate(in, Blocks.AIR.defaultBlockState());
			h.getLevel().setBlockAndUpdate(out, Blocks.AIR.defaultBlockState());
			for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(in).inflate(3).expandTowards(0, 5, 0))) {
				e.discard();
			}
		}
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ putting a suit on

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void equipFitsTheSuitPieceByPieceAndEmptiesThePlatform(GameTestHelper h) {
		ServerPlayer p = stark(h);
		floor(h, CENTRE);
		standOn(h, p, CENTRE.east()); // anywhere on the floor: the gantry walks them onto the lift
		p.setYRot(97f);
		IronManSuitPlatformBlockEntity rack = platform(h, p, PLATFORM, true);
		h.assertTrue(StarkGantry.beginEquip(p, h.absolutePos(PLATFORM)), "the gantry starts");
		StarkGantryFloorBlockEntity g = centre(h);
		h.assertTrue(g.running() && g.mode() == StarkGantryFloorBlockEntity.MODE_EQUIP, "the centre tile runs it");
		h.assertTrue(rack.isEmptyPlatform(), "the whole suit left the platform at once");
		h.assertTrue(worn(p) == 0, "nothing is on yet");
		h.assertTrue(p.position().distanceTo(g.standAt()) < 0.05, "moved onto the lift");
		h.assertTrue(Math.abs(Mth.wrapDegrees(p.getYRot() - 90f)) < 0.5f, "facing snapped to the grid (west), got " + p.getYRot());
		h.assertTrue(IronManSuitPlatformBlockEntity.isFrozen(p), "held still");
		h.assertTrue(anyTileOpen(h), "the floor opens");
		h.assertTrue(IronManSuitFx.of(p).poseKind() == IronManSuitFx.POSE_PLATFORM, "in the gantry pose");
		h.assertFalse(StarkGantry.beginEquip(p, h.absolutePos(PLATFORM)), "a second request is refused");
		GantryTimeline.Plan plan = g.plan();
		h.assertTrue(plan.mask() == 15 && plan.total() == GantryTimeline.FULL.total(), "a full suit plays the full plan");
		h.onEachTick(() -> assertEachOnce(h, p, "every tick", rack));
		// v0.18.11: the boots and leggings together from the ground up, then the chest, then the helmet
		int[] order = { 3, 2, 1, 0 };
		for (int i = 0; i < 4; i++) {
			final int k = i;
			final int idx = order[i];
			int at = plan.equipTick(idx);
			h.runAfterDelay(at - 2, () -> {
				h.assertTrue(p.getItemBySlot(SLOT_OF[idx]).isEmpty(), SLOT_OF[idx].getName() + " not on before tick " + at);
				h.assertTrue(worn(p) <= k, "never ahead of its turn, got " + worn(p));
			});
			// try to turn (not at - 2: that is the very tick the piece before is checked, the chest follows the leggings by 4)
			h.runAfterDelay(at - 1, () -> p.setYRot(-30f));
			h.runAfterDelay(at + 2, () -> {
				h.assertTrue(isMarked(p.getItemBySlot(SLOT_OF[idx]), TYPES[idx]), SLOT_OF[idx].getName() + " on by tick " + (at + 2));
				h.assertTrue(Math.abs(Mth.wrapDegrees(p.getYRot() - 90f)) < 0.5f, "the heading is held");
				h.assertFalse(IronManFaceplate.isOpen(p), "the helmet goes on shut (the faceplate is its own part)");
			});
		}
		h.runAfterDelay(plan.total() / 2, () -> {
			h.assertTrue(IronManDamage.suitUpImmune(p), "immune while the suit goes on");
			h.assertFalse(IronManDamage.onAllowDamage(p, p.damageSources().generic(), 5f), "hits are cancelled");
		});
		h.runAfterDelay(plan.total() + 6, () -> {
			assertReleased(h, p);
			h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT), "the full suit is on");
			h.assertTrue(rack.isEmptyPlatform(), "the platform is empty");
			h.assertFalse(anyTileOpen(h), "the floor is shut again");
			h.assertFalse(IronManFaceplate.isOpen(p), "the faceplate closed as it came online");
			h.assertFalse(IronManDamage.suitUpImmune(p), "no longer immune");
			leave(h, p);
			h.succeed();
		});
	}

	// ------------------------------------------------------------------ taking it off

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void unequipTakesTheSuitOffHelmetFirstAndRacksIt(GameTestHelper h) {
		ServerPlayer p = suited(h);
		floor(h, CENTRE);
		standOn(h, p, CENTRE);
		IronManSuitPlatformBlockEntity rack = platform(h, p, PLATFORM, false);
		StarkGantryMenuPayload menu = StarkGantry.menuFor(h.getLevel(), StarkGantry.centreUnder(p), p);
		h.assertTrue(menu.wornSuit().equals(SUIT) && menu.canRemove(), "suited: the menu offers Remove armour");
		h.assertTrue(StarkGantry.beginUnequip(p), "the gantry starts");
		h.assertTrue(centre(h).mode() == StarkGantryFloorBlockEntity.MODE_UNEQUIP, "taking it off");
		h.assertTrue(worn(p) == 4, "still all on");
		h.assertFalse(IronManDamage.suitUpImmune(p), "taking a suit off gives no immunity");
		h.onEachTick(() -> assertEachOnce(h, p, "every tick", rack));
		GantryTimeline.Plan plan = centre(h).plan();
		// v0.18.11: the film backwards -- helmet, chest and arms, leggings, and the boots last
		int[] order = { 0, 1, 2, 3 };
		for (int i = 0; i < 4; i++) {
			final int left = 3 - i;
			final int idx = order[i];
			int at = plan.removeTick(idx);
			h.runAfterDelay(at - 2, () -> h.assertTrue(p.getItemBySlot(SLOT_OF[idx]).getItem() instanceof IronManArmorItem,
					SLOT_OF[idx].getName() + " still on before tick " + at));
			h.runAfterDelay(at + 2, () -> {
				h.assertTrue(p.getItemBySlot(SLOT_OF[idx]).isEmpty(), SLOT_OF[idx].getName() + " off by tick " + (at + 2));
				h.assertTrue(worn(p) == left, "the pieces come off one at a time, got " + worn(p));
			});
		}
		h.runAfterDelay(plan.total() + 6, () -> {
			assertReleased(h, p);
			h.assertFalse(IronManArmor.wearingAnyIronMan(p), "the suit is off");
			h.assertTrue(StarkGantry.centreUnder(p) != null, "still standing on the floor");
			h.assertTrue(rack.isFull() && SUIT.equals(rack.storedSuitId()), "and racked on the platform");
			for (int i = 0; i < 4; i++) {
				h.assertTrue(isMarked(rack.getItem(i), TYPES[i]), "the real " + TYPES[i].getName() + " is racked");
			}
			h.assertFalse(IronManFaceplate.isOpen(p), "no faceplate left open");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.18.11: H skips the rest, on and off; every piece still ends up exactly once where it belongs. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 260)
	public void pressingHSkipsToTheEnd(GameTestHelper h) {
		ServerPlayer p = suited(h);
		floor(h, CENTRE);
		standOn(h, p, CENTRE);
		IronManSuitPlatformBlockEntity rack = platform(h, p, PLATFORM, false);
		h.assertFalse(StarkGantry.skip(p), "nothing to skip yet");
		h.assertTrue(StarkGantry.beginUnequip(p), "the gantry starts");
		h.onEachTick(() -> assertEachOnce(h, p, "every tick", rack));
		GantryTimeline.Plan off = GantryTimeline.FULL_OFF, on = GantryTimeline.FULL;
		h.runAfterDelay(3, () -> h.assertTrue(StarkGantry.skip(p) && worn(p) == 4, "the tap that started it skips nothing"));
		h.runAfterDelay(20, () -> h.assertTrue(StarkGantry.skip(p) && worn(p) == 0, "all of it off at once"));
		int t1 = 20 + off.total() - off.packsUp() + 8;
		h.runAfterDelay(t1, () -> {
			assertReleased(h, p);
			h.assertTrue(rack.isFull(), "racked on the platform");
			h.assertTrue(StarkGantry.beginEquip(p, rack.getBlockPos()), "and on again");
		});
		h.runAfterDelay(t1 + 30, () -> {
			com.projecthero.mod.ironman.ability.IronManHKey.press(p, false);
			com.projecthero.mod.ironman.ability.IronManHKey.release(p, false);
			h.assertTrue(worn(p) == 4, "all of it on at once");
			h.assertFalse(IronManFaceplate.isOpen(p), "and H is not also the helmet key");
		});
		h.runAfterDelay(t1 + 30 + on.total() - on.packsUp() + 8, () -> {
			assertReleased(h, p);
			h.assertTrue(worn(p) == 4, "suited");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void removeArmourNeedsAPlatformWithRoom(GameTestHelper h) {
		ServerPlayer p = suited(h);
		floor(h, CENTRE);
		standOn(h, p, CENTRE);
		IronManSuitPlatformBlockEntity full = platform(h, p, PLATFORM, false);
		full.store(new ItemStack(IronManItems.armor("mark_vii", ArmorItem.Type.HELMET))); // another mark: no room
		h.assertFalse(StarkGantry.menuFor(h.getLevel(), StarkGantry.centreUnder(p), p).canRemove(), "no room anywhere");
		h.assertFalse(StarkGantry.beginUnequip(p), "so Remove armour is refused");
		h.assertTrue(worn(p) == 4, "and the suit stays on");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ interruptions: nothing lost, nothing duplicated

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void loggingOutMidEquipSendsTheRestBackToThePlatform(GameTestHelper h) {
		ServerPlayer p = stark(h);
		floor(h, CENTRE);
		standOn(h, p, CENTRE);
		IronManSuitPlatformBlockEntity rack = platform(h, p, PLATFORM, true);
		h.assertTrue(StarkGantry.beginEquip(p, h.absolutePos(PLATFORM)), "the gantry starts");
		int at = GantryTimeline.FULL.equipTick(GantryTimeline.CHEST) + 3; // boots + leggings + chestplate on
		h.runAfterDelay(at, () -> leave(h, p));
		h.runAfterDelay(at + 4, () -> {
			h.assertFalse(centre(h).running(), "the gantry stops when its wearer leaves");
			h.assertTrue(centre(h).bufferEmpty(), "nothing is left in the floor");
			h.assertTrue(worn(p) == 3, "chestplate + leggings + boots stay on the player, got " + worn(p));
			h.assertTrue(racked(rack) == 1, "the helmet is back on the platform, got " + racked(rack));
			assertEachOnce(h, p, "after the logout", rack);
			h.assertFalse(anyTileOpen(h), "the floor shut");
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void breakingAFloorTileMidEquipLosesNothing(GameTestHelper h) {
		ServerPlayer p = stark(h);
		floor(h, CENTRE);
		standOn(h, p, CENTRE);
		IronManSuitPlatformBlockEntity rack = platform(h, p, PLATFORM, true);
		h.assertTrue(StarkGantry.beginEquip(p, h.absolutePos(PLATFORM)), "the gantry starts");
		h.onEachTick(() -> assertEachOnce(h, p, "every tick", rack));
		int at = GantryTimeline.FULL.equipTick(GantryTimeline.CHEST) + 3; // boots + leggings + chestplate on
		h.runAfterDelay(at, () -> h.setBlock(CENTRE.offset(-2, 0, 2), Blocks.AIR));
		h.runAfterDelay(at + 14, () -> { // the floor is checked every 10 ticks
			assertReleased(h, p);
			h.assertTrue(worn(p) == 3 && racked(rack) == 1, "three pieces on, the helmet racked again");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void sneakingCancelsMidUnequipWithNothingLost(GameTestHelper h) {
		ServerPlayer p = suited(h);
		floor(h, CENTRE);
		standOn(h, p, CENTRE);
		IronManSuitPlatformBlockEntity rack = platform(h, p, PLATFORM, false);
		h.assertTrue(StarkGantry.beginUnequip(p), "the gantry starts");
		h.onEachTick(() -> assertEachOnce(h, p, "every tick", rack));
		int at = GantryTimeline.FULL_OFF.removeTick(GantryTimeline.CHEST) + 3; // helmet + chestplate off
		h.runAfterDelay(at, () -> p.setShiftKeyDown(true));
		h.runAfterDelay(at + 4, () -> {
			p.setShiftKeyDown(false);
			assertReleased(h, p);
			h.assertTrue(worn(p) == 2, "leggings + boots stay on, got " + worn(p));
			h.assertTrue(racked(rack) == 2, "helmet + chestplate are racked, got " + racked(rack));
			h.assertFalse(IronManFaceplate.isOpen(p), "no faceplate left open");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void breakingTheSourcePlatformMidEquipStillFinishes(GameTestHelper h) {
		ServerPlayer p = stark(h);
		floor(h, CENTRE);
		standOn(h, p, CENTRE);
		IronManSuitPlatformBlockEntity rack = platform(h, p, PLATFORM, true);
		h.assertTrue(StarkGantry.beginEquip(p, h.absolutePos(PLATFORM)), "the gantry starts");
		h.runAfterDelay(30, () -> h.setBlock(PLATFORM, Blocks.AIR)); // the suit is in the floor already
		h.runAfterDelay(GantryTimeline.FULL.total() + 6, () -> {
			assertReleased(h, p);
			h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT), "the suit still went on");
			assertEachOnce(h, p, "afterwards");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void breakingTheTargetPlatformMidUnequipHandsThePiecesBack(GameTestHelper h) {
		ServerPlayer p = suited(h);
		floor(h, CENTRE);
		standOn(h, p, CENTRE);
		platform(h, p, PLATFORM, false);
		h.assertTrue(StarkGantry.beginUnequip(p), "the gantry starts");
		h.runAfterDelay(30, () -> h.setBlock(PLATFORM, Blocks.AIR));
		h.runAfterDelay(GantryTimeline.FULL.total() + 6, () -> {
			assertReleased(h, p);
			h.assertFalse(IronManArmor.wearingAnyIronMan(p), "the suit came off");
			int carried = 0;
			for (ItemStack s : p.getInventory().items) {
				carried += s.getItem() instanceof IronManArmorItem ? 1 : 0;
			}
			h.assertTrue(carried == 4, "with no platform left in range the pieces go to the inventory, got " + carried);
			assertEachOnce(h, p, "afterwards");
			leave(h, p);
			h.succeed();
		});
	}

	/**
	 * v0.18.11 round 2 (user: "the arms bend the wrong way inside the player"): no link, elbow or mast of any arm comes into the wearer's
	 * suited body at any tick of any sequence, every arm reaches what it holds, and no elbow flips over.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theArmsNeverBendIntoTheWearer(GameTestHelper h) {
		for (int k = 0; k < 4; k++) {
			boolean dome = (k & 1) != 0, up = (k & 2) != 0;
			for (int mask : dome ? new int[] { 15 } : new int[] { 15, 1, 2, 4, 8, 6 }) {
				GantryTimeline.Plan plan = GantryTimeline.plan(mask, dome, up);
				String name = "plan " + mask + (dome ? " domed" : "") + (up ? " on" : " off");
				for (double round : mask == 15 ? new double[] { GantryTimeline.SIDEWAYS, 0.34 } : new double[] { GantryTimeline.SIDEWAYS }) {
					GantryArms.Arm[] was = null;
					for (int t = 0; t <= plan.total(); t++) {
						float[] pose = GantryTimeline.pose(t, plan, round), key = new float[pose.length - 1];
						for (int i = 0; i < key.length; i++) {
							key[i] = pose[i + 1] * pose[0];
						}
						List<GantryArms.Box> body = GantryArms.body(new Vec3(0, GantryTimeline.lift(t, plan, false), 0), key);
						GantryArms.Arm[] arms = GantryArms.arms(new GantryFilm.Moment(plan, plan.film(t), false, round));
						for (int a = 0; a < arms.length; a++) {
							GantryArms.Arm arm = arms[a];
							double room = GantryArms.clearance(arm, body);
							// his own view, arms held out in front: a jaw may brush past them for a tick or two
							h.assertTrue(room > (round < 1 ? -0.1 : 0.02), name + ": arm " + a + " is " + room + " from the wearer at " + t);
							h.assertTrue(arm.wrist().distanceTo(arm.pose().wrist()) < 0.05, name + ": arm " + a + " can't reach at " + t);
							h.assertTrue(was == null || was[a].elbow().distanceTo(arm.elbow()) < (up ? 0.95 : 1.9), name + ": arm " + a + "'s elbow flips at " + t);
						}
						was = arms;
					}
				}
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void aSecondPlayerCantUseABusyGantry(GameTestHelper h) {
		ServerPlayer p = stark(h);
		ServerPlayer q = stark(h);
		floor(h, CENTRE);
		standOn(h, p, CENTRE);
		standOn(h, q, CENTRE.offset(-2, 0, -2));
		IronManSuitPlatformBlockEntity rack = platform(h, p, PLATFORM, true);
		IronManSuitPlatformBlockEntity other = platform(h, q, PLATFORM.west(5), false);
		other.store(new ItemStack(IronManItems.armor("mark_vii", ArmorItem.Type.HELMET)));
		h.assertTrue(StarkGantry.beginEquip(p, h.absolutePos(PLATFORM)), "the first player's sequence starts");
		h.assertFalse(StarkGantry.beginEquip(q, h.absolutePos(PLATFORM.west(5))), "the second is refused while it runs");
		h.assertTrue(other.getItem(0).getItem() instanceof IronManArmorItem, "and their suit stays racked");
		h.assertTrue(centre(h).playerId().equals(p.getUUID()), "the gantry still works on the first player");
		centre(h).abort(p);
		h.assertTrue(racked(rack) == 4, "an immediate abort puts everything back");
		leave(h, p);
		leave(h, q);
		h.succeed();
	}

	/**
	 * v0.17.7, user request: "When putting on the hydro armour using the gantry instead of putting on the helmet and then the
	 * faceplate make the gantry put on the helmet, then the faceplate and then put the bowl over the helmet after". The Mk IV
	 * Hydro's glass dome is its own carried part, last on (1 s after the faceplate) and first off; no other suit has it; the
	 * real helmet stack still goes on with the helmet; the dome cube is named so the per-texel builds can tell it apart, and
	 * the self-assembly reveal plates it after the faceplate's last tile.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void hydroDomeIsTheLastGantryPart(GameTestHelper h) throws Exception {
		h.assertTrue(GantryTimeline.hasDome("mark_4") && GantryTimeline.DOME_SUIT.equals("mark_4"), "the Hydro has the dome");
		for (String other : new String[] { "mark_1", "mark_iii", "mark_2", "mark_6", "mark_v", "mark_vii", "mark_9", "mark_8", "" }) {
			h.assertFalse(GantryTimeline.hasDome(other), other + " has no dome stage");
			h.assertTrue(!GantryTimeline.plan(new int[] { 3, 2, 1, 0 }, other, true).dome(), other + ": no dome in its plan");
		}
		GantryTimeline.Plan hydro = GantryTimeline.plan(new int[] { 3, 2, 1, 0 }, "mark_4", true);
		GantryTimeline.Plan off = GantryTimeline.plan(new int[] { 3, 2, 1, 0 }, "mark_4", false);
		h.assertTrue(hydro == GantryTimeline.plan(15, true, true) && hydro.dome() && !GantryTimeline.FULL.dome(), "the domed plan is cached on its own");
		h.assertTrue(GantryTimeline.pieceOf(GantryTimeline.DOME) == GantryTimeline.HEAD, "it belongs to the helmet");
		// on: helmet, faceplate, then the dome, over the sealed helmet
		SuitFilm.Piece bowl = GantryFilm.find("dome"), face = GantryFilm.find("face");
		SuitFilm.Place at = new SuitFilm.Place();
		h.assertTrue(hydro.equipTick(GantryTimeline.HEAD) < hydro.faceTick(), "the real helmet stack goes on with the helmet; the faceplate after it");
		moment(hydro, hydro.faceTick()).place(face, at);
		h.assertTrue(at.home, "the faceplate is shut");
		moment(hydro, hydro.faceTick()).place(bowl, at);
		h.assertFalse(at.home, "and the dome still to come");
		moment(hydro, hydro.total()).place(bowl, at);
		h.assertTrue(at.home && hydro.total() > GantryTimeline.FULL.total(), "seated over the sealed helmet at the end");
		// off: the dome is away before the faceplate lifts
		moment(off, off.faceTick()).place(bowl, at);
		h.assertFalse(at.home, "dome off first");
		h.assertTrue(GantryTimeline.faceplateOn(off, off.faceTick() - 1) && !GantryTimeline.faceplateOn(off, off.faceTick() + 1),
				"between the dome and the faceplate coming off the visor is still live");
		// the dome is a named cube of the Hydro's helmet bone (the texel builds key on the name)
		com.google.gson.JsonObject geo;
		try (java.io.InputStream in = IronManGantryV0154GameTests.class.getResourceAsStream("/assets/projecthero/geo/mark_4.geo.json");
				java.io.Reader r = new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)) {
			geo = com.google.gson.JsonParser.parseReader(r).getAsJsonObject();
		}
		boolean found = false;
		for (var b : geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
			var bone = b.getAsJsonObject();
			if (!bone.has("cubes")) {
				continue;
			}
			for (var c : bone.getAsJsonArray("cubes")) {
				var cube = c.getAsJsonObject();
				if (cube.has("name") && com.projecthero.mod.ironman.suit.IronManAssemblyPlan.DOME_CUBE.equals(cube.get("name").getAsString())) {
					h.assertTrue("helmet".equals(bone.get("name").getAsString()) && !found, "one dome cube, on the helmet bone");
					found = true;
				}
			}
		}
		h.assertTrue(found, "the Hydro's dome cube is named " + com.projecthero.mod.ironman.suit.IronManAssemblyPlan.DOME_CUBE);
		// self-assembly / build-on (the other ways on): the dome plates after the faceplate's last tile, crown first
		float faceDone = com.projecthero.mod.ironman.suit.IronManAssemblyPlan.start(0, "faceplate", false)
				+ com.projecthero.mod.ironman.suit.IronManAssemblyPlan.MOTION * com.projecthero.mod.ironman.suit.IronManAssemblyPlan.TILE_END;
		h.assertTrue(com.projecthero.mod.ironman.suit.IronManAssemblyPlan.domeTime(0f) > faceDone
				&& com.projecthero.mod.ironman.suit.IronManAssemblyPlan.domeTime(1f) < 0.999f, "the reveal plates the dome last, inside the window");
		h.assertTrue(com.projecthero.mod.ironman.suit.IronManAssemblyPlan.domeOrder(33f, 0f)
				< com.projecthero.mod.ironman.suit.IronManAssemblyPlan.domeOrder(24f, 0f), "the dome settles on from the crown down");
		h.succeed();
	}

	private static GantryFilm.Moment moment(GantryTimeline.Plan plan, float t) {
		return new GantryFilm.Moment(plan, plan.film(t), false, GantryTimeline.SIDEWAYS);
	}

	/**
	 * v0.18.11 (user: "Use all the new iron man preview suitup animations in game"): the film for every set of pieces, both ways: a
	 * stack is on the body before the first of its parts is, all of the suit is home at the end and none of it at the start, and nothing jumps.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void timetablesAreOrderedAndNothingJumps(GameTestHelper h) {
		GantryTimeline.Plan full = GantryTimeline.FULL, off = GantryTimeline.FULL_OFF;
		h.assertTrue(full.total() >= 295 && full.total() <= 320 && off.total() >= 95 && off.total() <= 120, "about 15.5 s on, 5.5 s off: " + full.total() + ", " + off.total());
		h.assertTrue(full.equipTick(3) < full.equipTick(2) && full.equipTick(2) < full.equipTick(1) && full.equipTick(1) < full.equipTick(0),
				"on from the ground up");
		h.assertTrue(off.removeTick(0) < off.removeTick(1) && off.removeTick(1) < off.removeTick(2) && off.removeTick(2) < off.removeTick(3),
				"off from the head down, the boots last");
		SuitFilm.Place at = new SuitFilm.Place();
		for (int mask = 1; mask < 16; mask++) {
			for (int k = 0; k < 4; k++) {
				boolean dome = (k & 1) != 0, up = (k & 2) != 0;
				GantryTimeline.Plan p = GantryTimeline.plan(mask, dome, up);
				String name = "plan " + mask + (dome ? " domed" : "") + (up ? " on" : " off");
				h.assertTrue(p.total() > 25 && p.total() <= 400, name + " total " + p.total());
				for (int idx = 0; idx < 4; idx++) {
					int stack = up ? p.equipTick(idx) : p.removeTick(idx);
					h.assertTrue(p.has(idx) ? stack > 0 && stack < p.total() : stack < 0, name + ": piece " + idx + " at " + stack);
				}
				for (GantryFilm.Part part : GantryFilm.PARTS) {
					if (!GantryFilm.in(part, p)) {
						continue;
					}
					int stack = up ? p.equipTick(part.slot()) : p.removeTick(part.slot());
					org.joml.Vector3f was = null;
					for (int t = 0; t <= p.total(); t++) {
						moment(p, t).place(part, at);
						h.assertTrue(!at.home || part.frame || (up ? t >= stack : t <= stack), name + ": " + part.name + " is on at " + t + " without its stack on the body");
						if (at.hidden) {
							was = null;
							continue;
						}
						if (at.loose) {
							org.joml.Vector3f now = at.m.transformPosition(new org.joml.Vector3f(part.c).div(16f)).add(at.off);
							h.assertTrue(was == null || was.distance(now) < 0.6f, name + ": " + part.name + " jumps " + (was == null ? 0f : was.distance(now)) + " at " + t);
							was = now;
						} else {
							was = null;
						}
					}
					moment(p, up ? p.total() : 0).place(part, at);
					h.assertTrue(at.home, name + ": " + part.name + " is home on the finished suit");
					moment(p, up ? 0 : p.total()).place(part, at);
					h.assertFalse(at.home, name + ": " + part.name + " is off the bare body");
				}
			}
		}
		h.assertTrue(GantryTimeline.lift(0, full, false) == 0f && GantryTimeline.lift(full.total() / 2f, full, false) == GantryTimeline.LIFT, "the lift raises 0.5");
		h.assertTrue(GantryTimeline.lift(full.total(), full, false) == 0f && GantryTimeline.lift(off.handOver(), off, true) == GantryTimeline.LIFT,
				"down again at the end; a swap hands over with the lift up");
		for (int i = 0; i < GantryTimeline.RING.length; i++) {
			h.assertTrue(GantryFilm.panel(i, full.film(0), full, false) == 0f && GantryFilm.panel(i, full.film(full.total() / 2f), full, false) == 1f
					&& GantryFilm.panel(i, full.film(full.total()), full, false) == 0f, "panel " + i + " opens and shuts");
		}
		for (GantryTimeline.Plan p : new GantryTimeline.Plan[] { full, off }) {
			h.assertTrue(GantryTimeline.pose(0f, p, GantryTimeline.SIDEWAYS)[0] < 0.01f && GantryTimeline.pose(p.total(), p, GantryTimeline.SIDEWAYS)[0] < 0.01f
					&& GantryTimeline.pose(p.total() / 2f, p, GantryTimeline.SIDEWAYS)[0] > 0.99f, "the pose eases in and is gone by the end");
		}
		h.succeed();
	}

	/**
	 * v0.18.11 (user: "some pieces just appear on the player or float onto the player ... the gantry arms need to fully suitup the player"):
	 * whatever the suit, going on or coming off, a piece is on its tray, or in the jaws of the arm that brings it (or hanging on the piece that
	 * is), or on its boot sledge, or locked on the body. Every Mark is cut into the same pieces, so this holds for all of them. The inner frame's
	 * pieces too, and each is home, whole, well before the first plate goes over it (user: "i wanted to still see some underarmour").
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyPieceIsHeldByAnArm(GameTestHelper h) {
		h.assertTrue(GantryFilm.FRAME.size() == 14, "a frame for both legs, his body and both arms: " + GantryFilm.FRAME.size());
		for (GantryFilm.Part part : GantryFilm.FRAME) {
			for (float[] strip : part.strips()) {
				h.assertTrue(strip[2] - part.t1 > 0.8f && strip[3] < 99f, part.name + " is covered " + (strip[2] - part.t1) + " s after it is on");
			}
		}
		SuitFilm.Place at = new SuitFilm.Place();
		for (int mask = 1; mask < 16; mask++) {
			for (int k = 0; k < 4; k++) {
				GantryTimeline.Plan p = GantryTimeline.plan(mask, (k & 1) != 0, (k & 2) != 0);
				String name = "plan " + mask + (p.dome() ? " domed" : "") + (p.up() ? " on" : " off");
				for (int t = 0; t <= p.total(); t++) {
					GantryFilm.Moment m = moment(p, t);
					org.joml.Vector3f[] nearest = new org.joml.Vector3f[GantryTimeline.ARMS];
					for (GantryFilm.Part part : GantryFilm.PARTS) {
						if (!GantryFilm.in(part, p)) {
							continue;
						}
						m.place(part, at);
						if (part.run > 0f) { // comes out from under the plate above it
							h.assertTrue(at.hidden == (m.t <= part.t0 && m.t < part.t1 - 0.001f), name + ": " + part.name + " shows before it runs down, or not while it does, at " + t);
							continue;
						}
						h.assertFalse(at.hidden, name + ": " + part.name + " isn't there at " + t);
						GantryFilm.Part lead = part.lead(p);
						h.assertTrue(part.sledge || lead.arm >= 0, part.name + " has no arm to bring it");
						if (part.sledge || m.t <= lead.taken(p.up()) + 0.001f || at.home && m.tip(lead.arm).hold() != part) { // a locked piece counts while the jaws are still on it: the rest slides out from it
							continue;
						}
						h.assertTrue(m.tip(lead.arm).hold() == lead, name + ": nobody holds " + part.name + " at " + t);
						// the nearest of its corners and middles to the jaws
						org.joml.Matrix3f limb = SuitFilm.limb(part.part, GantryTimeline.key(m.t, p, GantryTimeline.SIDEWAYS));
						for (int i = 0; i < 125; i++) {
							org.joml.Vector3f v = new org.joml.Vector3f(part.lo[0] + (part.hi[0] - part.lo[0]) * (i % 5) / 4, part.lo[1] + (part.hi[1] - part.lo[1]) * (i / 5 % 5) / 4,
									part.lo[2] + (part.hi[2] - part.lo[2]) * (i / 25) / 4);
							at.m.transformPosition(v.div(16f)).mul(16f);
							v = (at.loose ? v : SuitFilm.on(part.part, v, limb)).add(at.off.x * 16f, at.off.y * 16f, at.off.z * 16f).sub(m.tip(lead.arm).at());
							if (nearest[lead.arm] == null || v.length() < nearest[lead.arm].length()) {
								nearest[lead.arm] = v;
							}
						}
					}
					for (int a = 0; a < nearest.length; a++) {
						h.assertTrue(nearest[a] == null || nearest[a].length() < 3f, name + ": arm " + a + "'s jaws are off what it carries at " + t);
					}
				}
			}
		}
		h.succeed();
	}

	/**
	 * v0.18.11 (user: "there should never be a point where the arms are standing still cos then its just an inefficient suitup"): from up to
	 * folding away an arm never waits with empty jaws, and only holds still for the moment it presses a piece home; at least three of
	 * them are up through the whole of the work, and none goes through another.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void noArmStandsStill(GameTestHelper h) {
		for (int k = 0; k < 8; k++) {
			GantryTimeline.Plan plan = GantryTimeline.plan(15, (k & 1) != 0, (k & 2) != 0);
			double round = (k & 4) != 0 ? 0.34 : GantryTimeline.SIDEWAYS;
			int[] still = new int[GantryTimeline.ARMS], idle = new int[GantryTimeline.ARMS];
			GantryArms.Arm[] was = null;
			for (int t = 0; t <= plan.total(); t++) {
				float s = plan.film(t);
				GantryFilm.Moment m = new GantryFilm.Moment(plan, s, false, round);
				GantryArms.Arm[] arms = GantryArms.arms(m);
				int up = 0;
				for (int a = 0; a < arms.length; a++) {
					boolean out = GantryFilm.arm(a, s, plan) > 0.999f;
					up += out ? 1 : 0;
					boolean stands = out && was != null && arms[a].wrist().distanceTo(was[a].wrist()) < 0.01;
					still[a] = stands ? still[a] + 1 : 0;
					idle[a] = stands && m.tip(a).hold() == null ? idle[a] + 1 : 0;
					h.assertTrue(idle[a] <= 3 && still[a] <= 8, "arm " + a + " stands still for " + still[a] + " ticks at " + t + (idle[a] > 0 ? " with nothing in its jaws" : ""));
					for (int b = 0; b < a; b++) {
						if (out && GantryFilm.arm(b, s, plan) > 0.999f) {
							h.assertTrue(between(arms[a], arms[b]) > 0.15, "arms " + a + " and " + b + " touch at " + t);
						}
					}
				}
				h.assertTrue(s < 1.2f || s > 10f || up >= 2, "only " + up + " arms at work at " + t);
				was = arms;
			}
		}
		h.succeed();
	}

	/**
	 * v0.18.12 (user: "i dont like that it flaps onto the player"; picked the sliding plates): no piece of the suit turns on a hinge on its way on
	 * or off. The rows that run down lie against him, go one way only, each out from the edge the one above it has locked at, and end at the next piece.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void thePlatesSlideAndNeverFlap(GameTestHelper h) {
		SuitFilm.Place at = new SuitFilm.Place();
		GantryTimeline.Plan full = GantryTimeline.FULL;
		int rows = 0;
		for (GantryFilm.Part part : GantryFilm.PARTS) {
			if (!GantryFilm.in(part, full)) {
				continue;
			}
			rows += part.run > 0f ? 1 : 0;
			float was = 99f;
			for (int t = 0; t <= full.total(); t++) {
				moment(full, t).place(part, at);
				if (at.hidden || at.loose) {
					continue;
				}
				h.assertTrue(at.m.m00() == 1f && at.m.m11() == 1f && at.m.m22() == 1f, part.name + " is turned at " + t);
				if (part.run > 0f) {
					h.assertTrue(at.off.length() == 0f && at.m.m30() == 0f && at.m.m32() == 0f && at.m.m31() >= 0f && at.m.m31() <= was, part.name + " leaves his body at " + t);
					h.assertTrue(at.home || Math.abs(at.top + at.m.m31() * 16f - part.hi[1]) < 0.01f, part.name + " shows above its edge at " + t);
					was = at.m.m31();
				}
			}
		}
		h.assertTrue(rows == 16 + 6 + 3 + 8, "both legs, the belly, the back, both arms: " + rows);
		// nothing of him is left open: every height of every limb has its plates, in front and behind
		for (int limb : new int[] { SuitFilm.BODY, SuitFilm.R_ARM, SuitFilm.L_ARM, SuitFilm.R_LEG, SuitFilm.L_LEG, SuitFilm.R_BOOT, SuitFilm.L_BOOT }) {
			float low = limb == SuitFilm.BODY || limb == SuitFilm.R_ARM || limb == SuitFilm.L_ARM ? 12 : limb == SuitFilm.R_LEG || limb == SuitFilm.L_LEG ? 4 : 0, high = low == 12 ? 24 : low == 4 ? 12 : 4;
			float mid = switch (limb) {
				case SuitFilm.R_ARM -> 6f;
				case SuitFilm.L_ARM -> -6f;
				case SuitFilm.R_LEG, SuitFilm.R_BOOT -> 2f;
				case SuitFilm.L_LEG, SuitFilm.L_BOOT -> -2f;
				default -> 2f;
			};
			for (float y = low + 0.25f; y < high; y += 0.5f) {
				for (int z = -1; z <= 1; z += 2) {
					int n = 0;
					for (GantryFilm.Part part : GantryFilm.PARTS) {
						n += !part.frame && part.part == limb && part.lo[1] < y && part.hi[1] > y && part.lo[2] < z && part.hi[2] > z && part.lo[0] < mid && part.hi[0] > mid ? 1 : 0;
					}
					h.assertTrue(n == 1, n + " plates over limb " + limb + " at " + y + (z < 0 ? " in front" : " behind"));
				}
			}
		}
		h.succeed();
	}

	/** The least distance between two arms (blocks, middle to middle). */
	private static double between(GantryArms.Arm a, GantryArms.Arm b) {
		Vec3[] p = { a.foot(), a.shoulder(), a.elbow(), a.wrist() }, q = { b.foot(), b.shoulder(), b.elbow(), b.wrist() };
		double least = Double.MAX_VALUE;
		for (int i = 0; i < 36; i++) {
			Vec3 v = GantryArms.lerpV(p[i / 12], p[i / 12 + 1], i % 12 / 11.0);
			for (int j = 0; j < 36; j++) {
				least = Math.min(least, v.distanceTo(GantryArms.lerpV(q[j / 12], q[j / 12 + 1], j % 12 / 11.0)));
			}
		}
		return least;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void menuListsTheNewestMarkFirst(GameTestHelper h) {
		ServerPlayer p = stark(h);
		floor(h, CENTRE);
		standOn(h, p, CENTRE);
		platform(h, p, PLATFORM, true); // Mark III, nearer
		IronManSuitPlatformBlockEntity newer = platform(h, p, PLATFORM.west(6), false);
		newer.store(new ItemStack(IronManItems.armor("mark_vii", ArmorItem.Type.HELMET)));
		IronManSuitPlatformBlockEntity older = platform(h, p, PLATFORM.north(5), false);
		older.store(new ItemStack(IronManItems.armor("mark_1", ArmorItem.Type.HELMET)));
		java.util.List<StarkGantryMenuPayload.Entry> e = StarkGantry.menuFor(h.getLevel(), StarkGantry.centreUnder(p), p).entries();
		h.assertTrue(e.size() == 3, "three racked suits, got " + e.size());
		h.assertTrue(e.get(0).suitId().equals("mark_vii") && e.get(1).suitId().equals(SUIT) && e.get(2).suitId().equals("mark_1"),
				"newest armour on top: " + e.stream().map(StarkGantryMenuPayload.Entry::suitId).toList());
		leave(h, p);
		h.succeed();
	}
}
