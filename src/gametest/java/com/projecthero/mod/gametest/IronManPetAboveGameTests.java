package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;

import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.PetClimbs;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 (user): a whole suit sent to a pet hovers over it, comes down and folds itself round it. */
public class IronManPetAboveGameTests implements FabricGameTest {
	private static final int ABOVE = IronManSentryEntity.STEP_PET_ABOVE, OFF = IronManSentryEntity.STEP_PET_ABOVE_OFF, BESIDE = IronManSentryEntity.STEP_PET_ON, ON = IronManSentryEntity.STEP_PET;

	private static final class Trial {
		final GameTestHelper h;
		final ServerPlayer owner;
		final IronManSentryEntity suit;
		final Mob pet;
		final Vec3 home;
		/** How long it has been in each step. */
		final int[] steps = new int[32];

		Trial(GameTestHelper h, EntityType<? extends Mob> type) {
			this.h = h;
			owner = suited(h, EraThree.SENTINEL);
			suit = park(h, owner);
			home = suit.position();
			pet = type.create(h.getLevel());
			Vec3 at = h.absoluteVec(new Vec3(4.5, 2, 5.5));
			pet.moveTo(at.x, at.y, at.z, 0f, 0f);
			pet.setNoAi(true);
			pet.setPersistenceRequired();
			h.getLevel().addFreshEntity(pet);
			if (pet instanceof Wolf w) {
				w.tame(owner);
			} else if (pet instanceof AbstractHorse a) {
				a.tameWithName(owner);
				a.equipSaddle(new ItemStack(Items.SADDLE), null);
			}
			h.onEachTick(() -> {
				EraThreeTestKit.pump(h);
				h.assertTrue(suit.isRemoved() || suit.pieceCount() == 4, "the suit's entity has its four pieces all the while");
				steps[suit.stepKind()]++;
				if (suit.stepKind() == ABOVE) {
					Vec3 off = suit.position().subtract(pet.position());
					h.assertTrue(off.horizontalDistance() < 0.2 && off.y > 0.5, "it hangs over the animal: " + off);
					h.assertTrue(h.getLevel().noCollision(suit), "in open air");
				}
			});
		}

		void send() {
			h.assertTrue(SentryLend.useOnPet(owner, pet) && SentryLend.onPet(pet) == suit, "on its way");
		}

		/** For a failure's message: how far it got. */
		String state() {
			return "ticks " + h.getTick() + ", steps above " + steps[ABOVE] + " off " + steps[OFF] + " beside " + steps[BESIDE] + " on " + steps[ON] + ", phase " + suit.phase() + " stage " + suit.lendStage() + ", suit "
					+ suit.position().subtract(home) + " from home, pet " + pet.position().subtract(home) + (pet.isRemoved() ? " gone" : "") + ", " + suit.tripForTests();
		}

		void end() {
			suit.discard();
			pet.discard();
			leave(h, owner);
		}

		/** On guard near the animal, whole, and the only one. */
		void home(LivingEntity pet) {
			h.assertTrue(suit.phase() == IronManSentryEntity.PHASE_IDLE && suit.position().distanceTo(pet.position()) < 5.0 && SentryLend.onPet(pet) == null, "near it: " + state());
			h.assertTrue(!suit.isNoGravity() && !suit.noPhysics && suit.stepKind() == IronManSentryEntity.STEP_NONE, "standing on its own feet");
			h.assertTrue(h.getLevel().getEntitiesOfClass(IronManSentryEntity.class, h.getBounds()).size() == 1, "one suit, not two");
		}
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void itComesDownOnADog(GameTestHelper h) {
		Trial t = new Trial(h, EntityType.WOLF);
		t.send();
		h.succeedWhen(() -> {
			h.assertTrue(t.suit.stepKind() == ON && t.suit.stepperId() == t.pet.getId(), "on");
			h.assertTrue(t.steps[ABOVE] > 20 && t.steps[BESIDE] == 0, "from above (" + t.steps[ABOVE] + " ticks), not from beside it");
			t.end();
		});
	}

	/** Two blocks high: no room over a dog. It lands beside it as before, and gets on. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void underALowRoofItComesFromTheSide(GameTestHelper h) {
		Trial t = new Trial(h, EntityType.WOLF);
		for (int x = 0; x < 8; x++) {
			for (int z = 3; z < 8; z++) {
				h.setBlock(new BlockPos(x, 4, z), Blocks.GLASS);
			}
		}
		t.send();
		h.succeedWhen(() -> {
			h.assertTrue(t.suit.stepKind() == ON && t.suit.stepperId() == t.pet.getId(), "on");
			h.assertTrue(t.steps[ABOVE] == 0 && t.steps[BESIDE] > 20, "from beside it, never through the roof");
			t.end();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void itClosesRoundARidersHorse(GameTestHelper h) {
		Trial t = new Trial(h, EntityType.HORSE);
		h.assertTrue(t.owner.startRiding(t.pet, true), "in the saddle");
		Vec3 at = t.pet.position();
		t.send();
		h.onEachTick(() -> {
			if (t.suit.stepKind() == ABOVE) {
				h.assertTrue(t.suit.getY() >= t.owner.getY() + t.owner.getBbHeight(), "over the rider's head");
				h.assertTrue(PetClimbs.holds(t.pet) && t.pet.position().distanceTo(at) < 0.05, "the horse holds still");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(t.suit.stepKind() == ON, "on");
			h.assertTrue(t.steps[ABOVE] > 20 && t.owner.getVehicle() == t.pet && !PetClimbs.holds(t.pet), "from above, the rider still in the saddle, and it may go again");
			t.owner.stopRiding();
			t.end();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void calledBackHalfWay(GameTestHelper h) {
		Trial t = new Trial(h, EntityType.WOLF);
		t.send();
		boolean[] called = { false };
		h.onEachTick(() -> {
			if (!called[0] && t.steps[ABOVE] >= 50) { // (not ==: the counter may run before this one tick and after it the next)
				called[0] = true;
				h.assertTrue(SentryLend.useOnPet(t.owner, t.pet), "called back");
				h.assertTrue(t.suit.stepKind() == OFF, "the same way back");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(called[0] && t.steps[OFF] > 5 && t.steps[ON] == 0, "it never got on: " + t.state());
			t.home(t.pet);
			t.end();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void theDogIsGoneHalfWay(GameTestHelper h) {
		Trial t = new Trial(h, EntityType.WOLF);
		t.send();
		h.onEachTick(() -> {
			if (t.steps[ABOVE] >= 50 && !t.pet.isRemoved()) {
				t.pet.discard();
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(t.pet.isRemoved() && t.steps[OFF] > 5 && t.steps[ON] == 0, "it opened again by itself: " + t.state());
			t.home(t.pet);
			t.end();
		});
	}
}
