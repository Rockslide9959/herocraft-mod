package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.later;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;

import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: with Micro-Repeaters on, a suit goes to a squad mate or a dog in twelve parts, and back. In every tick of every test the owner's
 * four pieces exist exactly once, whatever becomes of anybody while parts are in the air.
 */
public class IronManLentPartsGameTests implements FabricGameTest {
	/** The friend is always there (the squad needs two); {@code dog} is null when it goes to them. */
	private record Case(IronManLendGameTests.Pair t, Wolf dog, Vec3 home, GameTestHelper h, boolean[] over) {
		ServerPlayer owner() {
			return t.owner();
		}

		ServerPlayer friend() {
			return t.friend();
		}

		IronManSentryEntity suit() {
			return t.suit();
		}

		boolean send() {
			return dog == null ? SentryLend.use(owner(), friend()) : SentryLend.useOnPet(owner(), dog);
		}

		boolean on() {
			return dog == null ? SentryLend.wornBy(friend()) == suit()
					: suit().stepKind() == IronManSentryEntity.STEP_PET && suit().stepperId() == dog.getId();
		}

		/** Where whoever gets it stands. */
		Vec3 wearerAt() {
			return h.absoluteVec(dog == null ? new Vec3(4.5, 2, 5.5) : new Vec3(4.5, 2, 6.5));
		}

		boolean idle() {
			return !suit().isRemoved() && suit().phase() == IronManSentryEntity.PHASE_IDLE && suit().stepKind() == IronManSentryEntity.STEP_NONE;
		}

		/** One last count, then clear up (a tick's checks run in no set order, so the count may still come after this). */
		void end() {
			four(this);
			over[0] = true;
			if (dog != null) {
				dog.discard();
			}
			t.end();
		}
	}

	private static Case start(GameTestHelper h, String suitId, boolean dog) {
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, suitId);
		StarkGear.setGear(t.owner(), new ItemStack(IronManItems.MICRO_REPEATERS));
		Wolf w = null;
		if (dog) {
			w = EntityType.WOLF.create(h.getLevel());
			Vec3 p = h.absoluteVec(new Vec3(4.5, 2, 6.5));
			w.moveTo(p.x, p.y, p.z, 0f, 0f);
			w.setNoAi(true);
			w.setPersistenceRequired();
			w.tame(t.owner());
			h.getLevel().addFreshEntity(w);
		}
		Case c = new Case(t, w, t.suit().position(), h, new boolean[1]);
		h.onEachTick(() -> {
			EraThreeTestKit.pump(h);
			four(c);
		});
		h.assertTrue(c.send(), "sent");
		h.assertTrue(c.suit().partsForTests() == 0 && c.suit().stepKind() == IronManSentryEntity.STEP_PARTS, "in parts, none of them there yet");
		return c;
	}

	private static int armour(ServerPlayer p) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			n += p.getInventory().getItem(i).getItem() instanceof IronManArmorItem ? 1 : 0;
		}
		List<ItemStack> called = p.getAttached(ModAttachments.MICRO_REPEATER_STACKS);
		if (called != null) {
			for (ItemStack s : called) {
				n += s.isEmpty() ? 0 : 1;
			}
		}
		return n;
	}

	private static void four(Case c) {
		if (c.over[0]) {
			return;
		}
		int n = armour(c.owner()) + armour(c.friend());
		for (Entity e : com.google.common.collect.Lists.newArrayList(c.h.getLevel().getAllEntities())) {
			if (e instanceof IronManSentryEntity s && c.owner().getUUID().equals(s.ownerId())) {
				n += s.pieceCount();
			} else if (e instanceof ItemEntity i && i.distanceToSqr(c.home) < 400 && i.getItem().getItem() instanceof IronManArmorItem) {
				n += i.getItem().getCount();
			}
		}
		c.h.assertTrue(n == 4 || c.owner().hasDisconnected() && n >= 4, "exactly the four pieces, not " + n);
	}

	/** Once {@code when} holds, {@code then} once. */
	private static void once(GameTestHelper h, java.util.function.BooleanSupplier when, Runnable then) {
		boolean[] done = { false };
		h.onEachTick(() -> {
			if (!done[0] && when.getAsBoolean()) {
				done[0] = true;
				then.run();
			}
		});
	}

	/** Nothing of a flight is left on anybody. */
	private static void clean(Case c) {
		c.h.assertTrue(!c.friend().hasAttached(ModAttachments.LENT_PARTS) && !c.friend().hasAttached(ModAttachments.LENT_LEAVING)
				&& !c.suit().hasAttached(ModAttachments.LENT_PARTS), "no parts left on anybody");
		c.h.assertTrue(c.suit().partsForTests() == -1, "and none in the air");
	}

	/** On, one part after another, and home again: the same way off a friend, climbing off by itself off a dog. */
	private static void thereAndBack(GameTestHelper h, String suit, boolean dog) {
		Case c = start(h, suit, dog);
		int[] last = { 0, 0 };
		h.onEachTick(() -> {
			int n = c.suit().partsForTests();
			if (n >= 0) { // they set off for the body in turn; two whose ways differ in length may touch it in the same tick
				h.assertTrue(n == 0 || n >= last[0] && n <= last[0] + 2, "one after another (" + last[0] + " -> " + n + ")");
				last[1] = n == 0 ? 0 : last[1] + (n > last[0] ? 1 : 0);
				last[0] = n;
			}
		});
		once(h, c::on, () -> {
			h.assertTrue(last[0] == 12, "all twelve went on (" + last[0] + ")");
			h.assertTrue(last[1] >= 10, "one after another, not at once (" + last[1] + " landings)");
			later(h, 12, () -> {
				h.assertTrue(c.on() && c.send(), "called back");
				h.assertTrue(c.suit().stepKind() == (dog ? IronManSentryEntity.STEP_PET_RISE : IronManSentryEntity.STEP_PARTS_BACK) && !c.on(),
						dog ? "it climbs off the dog" : "it leaves them in parts");
				h.assertTrue(dog || SentryLend.sentTo(c.friend()) == null && c.friend().getAttached(ModAttachments.LENT_SUIT) == null, "they are out of it");
				h.succeedWhen(() -> {
					EraThreeTestKit.rested(h, c.suit(), c.wearerAt(), "whole again, on guard near them");
					h.assertTrue(c.idle() && c.suit().canLend(), "ready for the next one");
					clean(c);
					c.end();
				});
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void toAFriendAndBackInParts(GameTestHelper h) {
		thereAndBack(h, EraThree.SENTINEL, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void toADogInPartsAndClimbingBack(GameTestHelper h) {
		thereAndBack(h, EraThree.WRAITH, true);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void theOlderMarksTooInParts(GameTestHelper h) {
		thereAndBack(h, "mark_2", false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void withoutMicroRepeatersItGoesWhole(GameTestHelper h) {
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		h.assertTrue(SentryLend.use(t.owner(), t.friend()), "sent");
		h.assertTrue(t.suit().partsForTests() == -1 && !t.friend().hasAttached(ModAttachments.LENT_PARTS), "in one piece");
		t.end();
		h.succeed();
	}

	/** Called to its owner off a friend: the ordinary Micro-Repeater call, off them. */
	private static void toItsOwner(GameTestHelper h, boolean dog) {
		Case c = start(h, EraThree.STARBOUND, dog);
		once(h, c::on, () -> later(h, 12, () -> {
			SentryLend.fetch(c.owner(), c.suit());
			h.assertTrue(MicroRepeaterCall.active(c.owner()) && c.suit().isRemoved(), "its parts are on their way to its owner");
			h.assertTrue(dog ? SentryLend.onPet(c.dog) == null : SentryLend.sentTo(c.friend()) == null, "and nobody else's any more");
			h.succeedWhen(() -> {
				h.assertTrue(!MicroRepeaterCall.active(c.owner()) && IronManArmor.wearingAnyIronMan(c.owner()), "its owner wears it");
				h.assertTrue(!c.friend().hasAttached(ModAttachments.LENT_LEAVING) && (c.dog == null || !c.dog.hasAttached(ModAttachments.LENT_LEAVING)), "nothing left on them");
				c.end();
			});
		}));
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void calledOffAFriendOntoItsOwner(GameTestHelper h) {
		toItsOwner(h, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void calledOffADogOntoItsOwner(GameTestHelper h) {
		toItsOwner(h, true);
	}

	/** Four parts are on when {@code what} happens; the suit has to end up whole, on guard near them, and free. */
	private static void cutShort(GameTestHelper h, boolean dog, java.util.function.Consumer<Case> what) {
		Case c = start(h, EraThree.SENTINEL, dog);
		once(h, () -> c.suit().partsForTests() >= 4, () -> {
			what.accept(c);
			h.succeedWhen(() -> {
				EraThreeTestKit.rested(h, c.suit(), c.wearerAt(), "whole, on guard near there");
				h.assertTrue(c.idle(), "and free");
				h.assertTrue(c.suit().partsForTests() == -1, "nothing in the air");
				c.end();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void theFriendDiesHalfWay(GameTestHelper h) {
		cutShort(h, false, c -> c.friend().kill());
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void theFriendLogsOutHalfWay(GameTestHelper h) {
		cutShort(h, false, c -> leave(h, c.friend()));
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void theFriendChangesDimensionHalfWay(GameTestHelper h) {
		cutShort(h, false, c -> {
			ServerLevel nether = h.getLevel().getServer().getLevel(Level.NETHER);
			c.friend().teleportTo(nether, 0.5, 90, 0.5, 0f, 0f);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void theOwnerLogsOutHalfWay(GameTestHelper h) {
		cutShort(h, false, c -> leave(h, c.owner()));
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void theDogDiesHalfWay(GameTestHelper h) {
		cutShort(h, true, c -> c.dog.kill());
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void calledBackHalfWay(GameTestHelper h) {
		cutShort(h, false, c -> h.assertTrue(c.send(), "the same again: back"));
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void theFriendWalksOffAndTheyFollow(GameTestHelper h) {
		Case c = start(h, EraThree.LEGION, false);
		h.onEachTick(() -> {
			if (!c.on() && !c.friend().isRemoved()) {
				double t = h.getTick() * 0.08;
				Vec3 at = h.absoluteVec(new Vec3(4 + Math.cos(t) * 2, 2, 4 + Math.sin(t) * 2));
				c.friend().moveTo(at.x, at.y, at.z, 0f, 0f);
			}
		});
		once(h, c::on, () -> {
			c.end();
			h.succeed();
		});
	}
}
