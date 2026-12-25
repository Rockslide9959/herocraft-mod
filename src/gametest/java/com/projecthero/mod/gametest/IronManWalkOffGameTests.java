package com.projecthero.mod.gametest;

import java.util.function.Consumer;

import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.gantry.StarkGantry;
import com.projecthero.mod.ironman.gantry.StarkGantryFloorBlock;
import com.projecthero.mod.ironman.gantry.StarkGantryFloorBlockEntity;
import com.projecthero.mod.ironman.gantry.WalkOff;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the Stark Gantry's walk-off ({@link WalkOff}) -- the suit comes off a tile at a time along a strip of four more floor
 * tiles. Started through the menu's own entry ({@link StarkGantry#beginUnequip}); every way it can end is checked for "every piece
 * exists exactly once, every tick". The strip runs north down the test's own 8 blocks.
 */
public class IronManWalkOffGameTests implements FabricGameTest {
	private static final String SUIT = "mark_iii";
	private static final ArmorItem.Type[] TYPES = {
			ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	private static final BlockPos CENTRE = new BlockPos(3, 1, 6);
	private static final BlockPos RACK = new BlockPos(6, 2, 1);

	private static final class Walk {
		final GameTestHelper h;
		final ServerPlayer p;
		final IronManSuitPlatformBlockEntity rack;
		double along, side;

		Walk(GameTestHelper h, int tiles) {
			this.h = h;
			p = h.makeMockServerPlayerInLevel();
			p.setGameMode(GameType.SURVIVAL);
			TonyStark.grant(p);
			for (ArmorItem.Type t : TYPES) {
				p.setItemSlot(IronManSuitUpManager.slotFor(t), new ItemStack(IronManItems.armor(SUIT, t)));
			}
			TonyStark.setActiveSuit(p, SUIT);
			IronManGantryV0154GameTests.floor(h, CENTRE);
			for (int i = 3; i < 3 + tiles; i++) {
				h.setBlock(CENTRE.north(i), IronManBlocks.STARK_GANTRY_FLOOR);
			}
			IronManGantryV0154GameTests.standOn(h, p, CENTRE);
			h.setBlock(RACK, IronManBlocks.IRON_MAN_SUIT_PLATFORM);
			rack = (IronManSuitPlatformBlockEntity) h.getBlockEntity(RACK);
			rack.bindTo(p.getUUID());
		}

		StarkGantryFloorBlockEntity be() {
			return (StarkGantryFloorBlockEntity) h.getBlockEntity(CENTRE);
		}

		void put() {
			Vec3 v = Vec3.atBottomCenterOf(h.absolutePos(CENTRE.above()));
			p.setPos(v.x + side, v.y, v.z - along);
		}

		boolean worn(int slot) {
			return p.getItemBySlot(IronManSuitUpManager.slotFor(TYPES[slot])).getItem() instanceof IronManArmorItem;
		}

		boolean racked(int slot) {
			return rack.getItem(slot).getItem() instanceof IronManArmorItem;
		}

		/** Worn + carried + racked + in the floor + dropped here: exactly one of each. */
		void once(String when) {
			AABB box = new AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(8, 8, 8).inflate(0.5);
			for (int i = 0; i < 4; i++) {
				final ArmorItem.Type t = TYPES[i];
				int n = (worn(i) ? 1 : 0) + (racked(i) ? 1 : 0)
						+ (h.getBlockEntity(CENTRE) instanceof StarkGantryFloorBlockEntity g && !g.buffered(i).isEmpty() ? 1 : 0);
				for (ItemStack s : p.getInventory().items) {
					n += is(s, t) ? 1 : 0;
				}
				for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, box)) {
					n += is(e.getItem(), t) ? 1 : 0;
				}
				h.assertTrue(n == 1, t.getName() + " exactly once " + when + ", found " + n);
			}
		}

		private static boolean is(ItemStack s, ArmorItem.Type t) {
			return s.getItem() instanceof IronManArmorItem a && a.getType() == t;
		}

		void over() {
			h.assertFalse(be().running(), "the walk is over");
			// after a logout this object is thrown away: what counts is what was saved for his next login
			h.assertFalse(p.isRemoved() ? p.getAttributes().save().toString().contains("walk_off") : WalkOff.paced(p),
					"his pace is his own again");
			for (int i = -2; i <= WalkOff.LAST; i++) {
				var st = h.getBlockState(CENTRE.north(i));
				h.assertFalse(st.hasProperty(StarkGantryFloorBlock.OPEN) && st.getValue(StarkGantryFloorBlock.OPEN), "tile " + i + " is shut");
			}
			h.assertTrue(be().bufferEmpty(), "nothing left in the floor");
			once("at the end");
		}

		void leave() {
			h.getLevel().getServer().getPlayerList().remove(p);
			h.succeed();
		}
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void walkingTheStripTakesTheSuitOffPartByPart(GameTestHelper h) {
		Walk w = new Walk(h, WalkOff.STRIP);
		h.assertTrue(StarkGantry.beginUnequip(w.p), "it starts");
		h.assertTrue(w.be().mode() == StarkGantryFloorBlockEntity.MODE_WALK, "as a walk-off");
		h.assertTrue(IronManSuitUpManager.inTransition(w.p), "nothing else can start over it");
		int[] offAt = { -1, -1, -1, -1 };
		int[] tick = { 0 };
		h.onEachTick(() -> {
			w.once("every tick");
			if (!w.be().running()) {
				return;
			}
			tick[0]++;
			for (int i = 0; i < 4; i++) {
				if (offAt[i] < 0 && !w.worn(i)) {
					offAt[i] = tick[0];
				}
			}
			int boots = w.be().walk().at()[WalkOff.BOOTS];
			boolean clamped = boots >= 0 && w.be().age() - boots < WalkOff.BOOTS_LOOSE + 1;
			w.along += clamped ? 0 : 0.085;
			w.put();
		});
		h.runAfterDelay(150, () -> {
			w.over();
			for (int i = 0; i < 4; i++) {
				h.assertTrue(w.racked(i), TYPES[i].getName() + " is racked");
				h.assertTrue(i == 0 || offAt[i] > offAt[i - 1], "helmet, chest, legs, boots in that order");
			}
			w.leave();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void standingStillWaitsAndTurningBackEndsIt(GameTestHelper h) {
		Walk w = new Walk(h, WalkOff.STRIP);
		h.assertTrue(StarkGantry.beginUnequip(w.p), "it starts");
		h.onEachTick(() -> {
			w.once("every tick");
			w.put();
		});
		h.runAfterDelay(30, () -> {
			h.assertTrue(w.be().running() && w.worn(0), "nothing comes off until he walks");
			w.along = 1;
		});
		h.runAfterDelay(90, () -> {
			h.assertTrue(w.be().running(), "standing still only pauses it");
			h.assertFalse(w.worn(0), "the helmet is off");
			h.assertTrue(w.worn(1) && w.be().walk().next() == WalkOff.ARMS, "and nothing more until the next tile");
			w.along = 0;
		});
		h.runAfterDelay(110, () -> {
			h.assertTrue(w.be().running(), "a tile back still waits");
			w.along = -1.6;
		});
		h.runAfterDelay(120, () -> {
			w.over();
			h.assertTrue(w.racked(0) && w.worn(1) && w.worn(2) && w.worn(3), "helmet racked, the rest still on him");
			w.leave();
		});
	}

	private void interrupted(GameTestHelper h, Consumer<Walk> how, boolean gone) {
		Walk w = new Walk(h, WalkOff.STRIP);
		h.assertTrue(StarkGantry.beginUnequip(w.p), "it starts");
		boolean[] cut = { false };
		h.onEachTick(() -> {
			if (gone && cut[0]) {
				return;
			}
			w.once("every tick");
			if (!cut[0] && w.be().running()) {
				w.along += 0.085;
				w.put();
				int legs = w.be().walk().at()[WalkOff.LEGS];
				if (legs >= 0 && w.be().age() - legs >= WalkOff.FREE + 1) {
					cut[0] = true; // the leg shells are in the arms right now
					how.accept(w);
				}
			}
		});
		h.runAfterDelay(110, () -> {
			h.assertTrue(cut[0], "it got as far as the legs");
			w.over();
			h.assertTrue(w.racked(0) && w.racked(1), "helmet and chest racked");
			h.assertTrue(w.worn(3), "the boots stay on him");
			if (gone) {
				h.succeed();
			} else {
				w.leave();
			}
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void steppingOffTheStripIsSafe(GameTestHelper h) {
		interrupted(h, w -> {
			w.side = 1.4;
			w.put();
		}, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void sneakingIsSafe(GameTestHelper h) {
		interrupted(h, w -> w.p.setShiftKeyDown(true), false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void beingHitIsSafe(GameTestHelper h) {
		interrupted(h, w -> {
			w.p.hurtDuration = 10;
			w.p.hurtTime = 10;
		}, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void breakingTheStripIsSafe(GameTestHelper h) {
		interrupted(h, w -> w.h.setBlock(CENTRE.north(WalkOff.LAST), Blocks.STONE), false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void loggingOutIsSafe(GameTestHelper h) {
		interrupted(h, w -> w.h.getLevel().getServer().getPlayerList().remove(w.p), true);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void dyingIsSafe(GameTestHelper h) {
		interrupted(h, w -> w.p.setHealth(0f), false);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aShortStripOrLookingAwayIsDoneOnTheSpot(GameTestHelper h) {
		Walk w = new Walk(h, WalkOff.STRIP - 1);
		h.assertFalse(StarkGantry.walksOff(w.p, h.absolutePos(CENTRE)), "three tiles are not enough");
		h.setBlock(CENTRE.north(WalkOff.LAST), IronManBlocks.STARK_GANTRY_FLOOR);
		h.assertTrue(StarkGantry.walksOff(w.p, h.absolutePos(CENTRE)), "four are");
		h.setBlock(CENTRE.north(5).above(), Blocks.STONE);
		h.assertFalse(StarkGantry.walksOff(w.p, h.absolutePos(CENTRE)), "not with something in the way");
		h.setBlock(CENTRE.north(5).above(), Blocks.AIR);
		w.p.setYRot(Direction.EAST.toYRot());
		h.assertTrue(StarkGantry.beginUnequip(w.p), "it starts");
		h.assertTrue(w.be().mode() == StarkGantryFloorBlockEntity.MODE_UNEQUIP, "facing away from the strip: on the spot");
		w.be().abort(w.p);
		w.leave();
	}

	/** Nothing jumps: a part starts on the body, moves in small steps while he walks, and ends below the floor over its own tile. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void partsNeverJump(GameTestHelper h) {
		for (int s = WalkOff.HELM; s < WalkOff.BOOTS; s++) {
			for (int side = -1; side <= 1; side += 2) {
				for (double pace : new double[] { 0, 0.09 }) {
					float[] last = WalkOff.carry(s, 0f, WalkOff.due(s), 0.1, side);
					for (float a = 0f; a < WalkOff.DOWN; a += 0.25f) {
						float[] c = WalkOff.carry(s, a, WalkOff.due(s) + a * pace, 0.1, side);
						h.assertTrue(c != null, "there until it is down");
						for (int k = 0; k < 3; k++) {
							h.assertTrue(Math.abs(c[k] - last[k]) < 0.16f, "stage " + s + " jumps at " + a + " by " + (c[k] - last[k]));
						}
						last = c;
					}
					h.assertTrue(last[1] < -0.9f, "stage " + s + " ends under the floor");
					h.assertTrue(Math.abs(last[2] - (WalkOff.due(s) + WalkOff.DOWN * pace - s)) < 0.05, "over the tile he left");
				}
			}
			h.assertTrue(WalkOff.carry(s, WalkOff.DOWN, 3, 0, 1) == null, "then gone");
		}
		h.assertTrue(WalkOff.hatch(WalkOff.END) == 0f && WalkOff.pad(WalkOff.BOOTS_END) == 0f, "every tile ends shut");
		h.succeed();
	}
}
