package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.later;
import static com.projecthero.mod.gametest.EraThreeTestKit.tapH;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.ability.IronManHKey;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuitCall;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): a suit somebody has -- H brings it off them and onto its owner, Shift + H sends it back to Sentry Mode. Real key
 * presses, friend and dog, old and new Marks, with and without Micro-Repeaters.
 */
public class IronManLentKeyGameTests implements FabricGameTest {
	private record Case(IronManLendGameTests.Pair t, Wolf dog, Vec3 home, GameTestHelper h) {
		boolean on() {
			return dog == null ? SentryLend.wornBy(t.friend()) == t.suit()
					: t.suit().stepKind() == IronManSentryEntity.STEP_PET && t.suit().stepperId() == dog.getId();
		}

		boolean free() {
			return dog == null ? SentryLend.sentTo(t.friend()) == null : SentryLend.onPet(dog) == null;
		}

		boolean ownerWears(String suit) {
			return suit.equals(IronManArmor.wornSuitId(t.owner()));
		}

		void end() {
			if (dog != null) {
				dog.discard();
			}
			for (Entity e : com.google.common.collect.Lists.newArrayList(h.getLevel().getAllEntities())) {
				if (e instanceof IronManSentryEntity s && t.owner().getUUID().equals(s.ownerId())) {
					s.discard();
				}
			}
			t.end();
		}
	}

	private static int pieces(Case c, String suit) {
		int n = 0;
		for (int i = 0; i < c.t.owner().getInventory().getContainerSize(); i++) {
			n += c.t.owner().getInventory().getItem(i).getItem() instanceof IronManArmorItem a && a.suitId().equals(suit) ? 1 : 0;
		}
		for (Entity e : com.google.common.collect.Lists.newArrayList(c.h.getLevel().getAllEntities())) {
			n += e instanceof IronManSentryEntity s && c.t.owner().getUUID().equals(s.ownerId()) && s.suitId().equals(suit) ? s.pieceCount() : 0;
		}
		return n;
	}

	/** Sent over; {@code then} runs a little after it is on them. */
	private static Case sent(GameTestHelper h, String suit, boolean dog, boolean repeaters, java.util.function.Consumer<Case> then) {
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, suit);
		t.suit().setMode(IronManSentryEntity.DEFENSIVE);
		if (repeaters) {
			StarkGear.setGear(t.owner(), new ItemStack(IronManItems.MICRO_REPEATERS));
		}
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
		Case c = new Case(t, w, t.suit().position(), h);
		boolean[] done = { false };
		h.onEachTick(() -> {
			EraThreeTestKit.pump(h);
			if (!done[0] && c.on()) {
				done[0] = true;
				later(h, 12, () -> then.accept(c));
			}
		});
		h.assertTrue(dog ? SentryLend.useOnPet(t.owner(), w) : SentryLend.use(t.owner(), t.friend()), "sent");
		return c;
	}

	private static void ontoYou(GameTestHelper h, String suit, boolean dog, boolean repeaters) {
		sent(h, suit, dog, repeaters, c -> {
			h.assertTrue(IronManSuitCall.hasSomethingForH(c.t.owner()), "H is Iron Man's");
			tapH(c.t.owner(), false);
			h.succeedWhen(() -> {
				h.assertTrue(c.ownerWears(suit), "its owner wears it");
				h.assertTrue(c.free(), "and nobody else");
				h.assertTrue(pieces(c, suit) == 4, "all four pieces, once (" + pieces(c, suit) + ")");
				c.end();
			});
		});
	}

	private static void backToSentry(GameTestHelper h, String suit, boolean dog, boolean repeaters, String wearing) {
		sent(h, suit, dog, repeaters, c -> {
			if (wearing != null) {
				EraThreeTestKit.wear(c.t.owner(), wearing);
			}
			tapH(c.t.owner(), true);
			h.succeedWhen(() -> {
				h.assertTrue(c.free() && c.t.suit().phase() == IronManSentryEntity.PHASE_IDLE, "off them");
				EraThreeTestKit.rested(h, c.t.suit(), dog ? c.dog.position() : c.t.friend().position(), "on guard near them");
				h.assertTrue(c.t.suit().mode() == IronManSentryEntity.DEFENSIVE && c.t.suit().canLend(), "with the order it had");
				h.assertTrue(pieces(c, suit) == 4 && (wearing == null ? !IronManArmor.wearingAnyIronMan(c.t.owner()) : c.ownerWears(wearing)), "nothing else changed");
				c.end();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void hOffAFriendWhole(GameTestHelper h) {
		ontoYou(h, EraThree.SENTINEL, false, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void hOffAFriendInParts(GameTestHelper h) {
		ontoYou(h, EraThree.WRAITH, false, true);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void hOffAFriendAnOlderMarkWhole(GameTestHelper h) {
		ontoYou(h, "mark_9", false, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void hOffAFriendAnOlderMarkInParts(GameTestHelper h) {
		ontoYou(h, "mark_9", false, true);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void hOffTheDogWhole(GameTestHelper h) {
		ontoYou(h, "mark_9", true, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void hOffTheDogInParts(GameTestHelper h) {
		ontoYou(h, EraThree.STARBOUND, true, true);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void shiftHOffAFriend(GameTestHelper h) {
		backToSentry(h, EraThree.SENTINEL, false, false, null);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void shiftHOffAFriendInParts(GameTestHelper h) {
		backToSentry(h, "mark_9", false, true, null);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void shiftHOffTheDog(GameTestHelper h) {
		backToSentry(h, "mark_9", true, false, null);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void shiftHWhileWearingAnother(GameTestHelper h) {
		backToSentry(h, EraThree.SENTINEL, true, true, EraThree.WRAITH);
	}

	/** One parked much nearer: the friend's still comes first, and the parked one never moves. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void beforeAParkedOne(GameTestHelper h) {
		sent(h, EraThree.SENTINEL, false, false, c -> {
			EraThreeTestKit.wear(c.t.owner(), EraThree.WRAITH);
			IronManSentryEntity other = EraThreeTestKit.park(h, c.t.owner());
			Vec3 stands = other.position();
			later(h, 5, () -> {
				tapH(c.t.owner(), false);
				h.succeedWhen(() -> {
					h.assertTrue(c.ownerWears(EraThree.SENTINEL), "the friend's suit");
					h.assertTrue(!other.isRemoved() && other.position().distanceTo(stands) < 0.5 && other.pieceCount() == 4, "not the parked one");
					c.end();
				});
			});
		});
	}

	/** No charge: H says so and leaves it on them; Shift + H still gets it off, and nothing is lost. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void withoutCharge(GameTestHelper h) {
		sent(h, EraThree.SENTINEL, false, false, c -> {
			c.t.suit().emptyForTests();
			tapH(c.t.owner(), false);
			h.assertTrue(c.on(), "it stays on them");
			tapH(c.t.owner(), true);
			h.succeedWhen(() -> {
				h.assertTrue(c.free() && c.t.suit().phase() == IronManSentryEntity.PHASE_IDLE && c.t.suit().pieceCount() == 4, "off them, whole");
				c.end();
			});
		});
	}

	/** In the air they are set down before it opens. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void outOfTheAir(GameTestHelper h) {
		sent(h, EraThree.SENTINEL, false, false, c -> {
			var friend = c.t.friend();
			Vec3 ground = friend.position();
			friend.moveTo(ground.x, ground.y + 5, ground.z, 0f, 0f);
			friend.setOnGround(false);
			IronManFlight.setFlying(friend, true);
			tapH(c.t.owner(), false);
			later(h, 10, () -> {
				h.assertTrue(c.on() && !c.t.suit().isOpen(), "shut while they are in the air");
				friend.moveTo(ground.x, ground.y, ground.z, 0f, 0f);
				friend.setOnGround(true);
				h.succeedWhen(() -> {
					h.assertTrue(c.ownerWears(EraThree.SENTINEL) && c.free(), "down, off them and onto its owner");
					c.end();
				});
			});
		});
	}

	/** Held, Shift + H is the power selector (or sends the worn suit): theirs stays on them. H and then Shift + H: the last one counts. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void aHoldLeavesItAlone(GameTestHelper h) {
		sent(h, EraThree.SENTINEL, false, false, c -> {
			long now = h.getLevel().getGameTime();
			IronManHKey.press(c.t.owner(), true);
			IronManHKey.tick(c.t.owner(), now + IronManHKey.HOLD_TICKS + 1);
			IronManHKey.release(c.t.owner(), false, now + IronManHKey.HOLD_TICKS + 2);
			h.assertTrue(c.on(), "a hold does nothing to it");
			tapH(c.t.owner(), false);
			later(h, 3, () -> {
				h.assertTrue(!c.on(), "H: coming off");
				h.succeedWhen(() -> {
					h.assertTrue(c.ownerWears(EraThree.SENTINEL) && pieces(c, EraThree.SENTINEL) == 4, "and on its owner");
					c.end();
				});
			});
		});
	}
}
