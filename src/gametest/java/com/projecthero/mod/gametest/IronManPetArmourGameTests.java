package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.later;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.lost;
import static com.projecthero.mod.gametest.EraThreeTestKit.mob;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.PetBody;
import com.projecthero.mod.ironman.entity.PetClimb;
import com.projecthero.mod.ironman.entity.PetClimbs;
import com.projecthero.mod.ironman.entity.PetFlight;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: a suit on every pet, not only the dog ({@link IronManDogArmourGameTests} has the rules they all share): whose it is, and what is special to each. */
public class IronManPetArmourGameTests implements FabricGameTest {
	private static <T extends Mob> T animal(GameTestHelper h, EntityType<T> type, Vec3 at) {
		T e = type.create(h.getLevel());
		Vec3 p = h.absoluteVec(at);
		e.moveTo(p.x, p.y, p.z, 0f, 0f);
		e.setNoAi(true);
		e.setPersistenceRequired();
		h.getLevel().addFreshEntity(e);
		return e;
	}

	private static void feed(ServerPlayer p, Entity on, ItemStack food) {
		p.setItemInHand(InteractionHand.MAIN_HAND, food);
		UseEntityCallback.EVENT.invoker().interact(p, p.level(), InteractionHand.MAIN_HAND, on, new EntityHitResult(on));
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
	}

	/** Until the suit is all on {@code pet}, then {@code then}, once. */
	private static void untilOn(GameTestHelper h, IronManSentryEntity suit, LivingEntity pet, Runnable then) {
		boolean[] done = { false };
		h.onEachTick(() -> {
			EraThreeTestKit.pump(h);
			h.assertTrue(suit.isRemoved() || suit.pieceCount() == 4, "the suit's entity has its four pieces all the while");
			if (!done[0] && suit.stepKind() == IronManSentryEntity.STEP_PET && suit.stepperId() == pet.getId()) {
				done[0] = true;
				then.run();
			}
		});
	}

	private static void end(GameTestHelper h, ServerPlayer owner, IronManSentryEntity suit, Entity... rest) {
		suit.discard();
		for (Entity e : rest) {
			e.discard();
		}
		leave(h, owner);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void whoseEachOneIs(GameTestHelper h) {
		ServerPlayer me = EraThreeTestKit.tony(h), other = h.makeMockServerPlayerInLevel();
		List<Entity> all = new ArrayList<>();
		Vec3 at = new Vec3(4.5, 2, 4.5);
		for (EntityType<? extends TamableAnimal> type : List.of(EntityType.WOLF, EntityType.CAT, EntityType.PARROT)) {
			TamableAnimal t = animal(h, type, at);
			all.add(t);
			h.assertFalse(PetBody.mine(me, t), "a wild " + t.getName().getString());
			t.tame(me);
			h.assertTrue(PetBody.mine(me, t) && !PetBody.mine(other, t), "mine and nobody else's: " + t.getName().getString());
		}
		for (EntityType<? extends AbstractHorse> type : List.of(EntityType.HORSE, EntityType.DONKEY, EntityType.MULE, EntityType.LLAMA, EntityType.TRADER_LLAMA)) {
			AbstractHorse t = animal(h, type, at);
			all.add(t);
			h.assertFalse(PetBody.mine(me, t), "a wild " + t.getName().getString());
			t.tameWithName(me);
			h.assertTrue(PetBody.mine(me, t) && !PetBody.mine(other, t), "mine and nobody else's: " + t.getName().getString());
		}
		Allay allay = animal(h, EntityType.ALLAY, at);
		all.add(allay);
		h.assertFalse(PetBody.mine(me, allay), "an allay that carries for nobody");
		allay.getBrain().setMemory(MemoryModuleType.LIKED_PLAYER, me.getUUID());
		h.assertTrue(PetBody.mine(me, allay) && !PetBody.mine(other, allay), "one that carries for me");
		Camel camel = animal(h, EntityType.CAMEL, at);
		all.add(camel);
		h.assertFalse(PetBody.mine(me, camel), "a camel nobody has ridden");
		PetBody.ridden(me, camel);
		h.assertTrue(PetBody.mine(me, camel) && !PetBody.mine(other, camel), "the one I rode last");
		PetBody.ridden(other, camel);
		h.assertFalse(PetBody.mine(me, camel), "until somebody else does");
		Mob axolotl = animal(h, EntityType.AXOLOTL, at);
		all.add(axolotl);
		h.assertFalse(PetBody.mine(me, axolotl), "an axolotl nobody has fed");
		feed(me, axolotl, new ItemStack(Items.TROPICAL_FISH_BUCKET));
		h.assertTrue(PetBody.mine(me, axolotl) && !PetBody.mine(other, axolotl), "the one I feed");
		Mob ocelot = animal(h, EntityType.OCELOT, at);
		all.add(ocelot);
		feed(me, ocelot, new ItemStack(Items.COD));
		h.assertFalse(PetBody.mine(me, ocelot), "fed, but it doesn't trust anybody yet");
		for (EntityType<? extends Mob> type : List.of(EntityType.PIG, EntityType.COW, EntityType.STRIDER, EntityType.IRON_GOLEM, EntityType.VILLAGER)) {
			Mob m = animal(h, type, at);
			all.add(m);
			h.assertTrue(PetBody.of(m) == null && !PetBody.mine(me, m), "nobody's pet: " + m.getName().getString());
		}
		all.forEach(Entity::discard);
		leave(h, other);
		leave(h, me);
		h.succeed();
	}

	/** On, a hit stops at the suit, called back, it climbs off by itself, home again: for {@code pet}, made {@code owner}'s by the caller. */
	private static void there(GameTestHelper h, ServerPlayer owner, IronManSentryEntity suit, LivingEntity pet) {
		boolean[] rose = { false };
		h.onEachTick(() -> rose[0] |= suit.stepKind() == IronManSentryEntity.STEP_PET_RISE || suit.stepKind() == IronManSentryEntity.STEP_PET_RISE_QUICK);
		h.assertTrue(SentryLend.useOnPet(owner, pet) && SentryLend.onPet(pet) == suit, "on its way");
		untilOn(h, suit, pet, () -> {
			float before = suit.integrity(), hp = pet.getHealth();
			h.assertFalse(IronManDamage.onAllowDamage(pet, h.getLevel().damageSources().generic(), 5f), "the hit stops at the suit");
			h.assertTrue(pet.getHealth() == hp && suit.integrity() < before, "and comes off its integrity");
			later(h, 5, () -> {
				h.assertTrue(SentryLend.useOnPet(owner, pet), "called back");
				h.succeedWhen(() -> {
					h.assertTrue(suit.phase() == IronManSentryEntity.PHASE_IDLE && suit.position().distanceTo(pet.position()) < 5.0 && SentryLend.onPet(pet) == null, "on guard near it");
					h.assertTrue(rose[0], "it got up off it by itself");
					end(h, owner, suit, pet);
				});
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aCatWearsOne(GameTestHelper h) {
		ServerPlayer owner = suited(h, "mark_vii");
		IronManSentryEntity suit = park(h, owner);
		TamableAnimal cat = animal(h, EntityType.CAT, new Vec3(4.5, 2, 5.5));
		cat.tame(owner);
		there(h, owner, suit, cat);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aHorseWearsOne(GameTestHelper h) {
		ServerPlayer owner = suited(h, EraThree.SENTINEL);
		IronManSentryEntity suit = park(h, owner);
		AbstractHorse horse = animal(h, EntityType.HORSE, new Vec3(4.5, 2, 5.5));
		horse.tameWithName(owner);
		there(h, owner, suit, horse);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void anAllayWearsOne(GameTestHelper h) {
		ServerPlayer owner = suited(h, EraThree.SENTINEL);
		IronManSentryEntity suit = park(h, owner);
		Allay allay = animal(h, EntityType.ALLAY, new Vec3(4.5, 2, 5.5));
		allay.getBrain().setMemory(MemoryModuleType.LIKED_PLAYER, owner.getUUID());
		there(h, owner, suit, allay);
	}

	/** v0.18.11: with its owner in the saddle too, who stays there: it stands still for it, whatever they press. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void itClimbsOffUnderARider(GameTestHelper h) {
		ServerPlayer owner = suited(h, EraThree.SENTINEL);
		IronManSentryEntity suit = park(h, owner);
		AbstractHorse horse = animal(h, EntityType.HORSE, new Vec3(4.5, 2, 5.5));
		horse.tameWithName(owner);
		horse.equipSaddle(new ItemStack(Items.SADDLE), null);
		h.assertTrue(SentryLend.useOnPet(owner, horse), "on its way");
		int[] rising = { 0 };
		float[] yaw = { 0f };
		Vec3[] at = { null };
		h.onEachTick(() -> {
			if (suit.stepKind() != IronManSentryEntity.STEP_PET_RISE && suit.stepKind() != IronManSentryEntity.STEP_PET_RISE_QUICK) {
				return;
			}
			if (rising[0]++ == 0) {
				at[0] = horse.position();
				yaw[0] = horse.getYRot();
			}
			owner.setYRot(owner.getYRot() + 9f); // looks round
			horse.setYHeadRot(yaw[0] + 60f); // and so would the horse: its body goes after its head
			h.assertTrue(net.minecraft.util.Mth.degreesDifferenceAbs(horse.yBodyRot, yaw[0]) < 1f, "it doesn't turn under them: " + horse.yBodyRot + " from " + yaw[0]);
			h.assertTrue(owner.getVehicle() == horse, "the rider stays in the saddle");
			h.assertTrue(PetClimbs.holds(horse) && !horse.canJump() && horse.position().distanceTo(at[0]) < 0.05, "and the horse where it is");
			h.assertTrue(suit.position().subtract(horse.position()).horizontalDistance() > 1.0, "the suit gets up beside them");
		});
		untilOn(h, suit, horse, () -> {
			h.assertTrue(owner.startRiding(horse, true), "in the saddle");
			owner.zza = 1f;
			later(h, 5, () -> {
				h.assertTrue(SentryLend.useOnPet(owner, horse), "called back");
				h.succeedWhen(() -> {
					h.assertTrue(rising[0] > PetClimb.QUICK_TICKS / 2 && SentryLend.onPet(horse) == null && !PetClimbs.holds(horse), "it climbed off by itself (" + rising[0] + " ticks)");
					h.assertTrue(owner.getVehicle() == horse, "still riding");
					owner.stopRiding();
					end(h, owner, suit, horse);
				});
			});
		});
	}

	/** v0.18.11: a lying camel's back is lower, and what gets up on it knows; standing again it is as before. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void theClimbFollowsACamelDown(GameTestHelper h) {
		Camel camel = animal(h, EntityType.CAMEL, new Vec3(4.5, 2, 4.5));
		float back = PetClimbs.of(camel).back();
		h.startSequence().thenIdle(60).thenExecute(() -> { // in a world this young the game still counts it as getting up
			h.assertTrue(PetBody.low(camel, 0f) == 0f, "standing, its back is where it was");
			camel.sitDown();
		}).thenIdle(45).thenExecute(() -> {
			float low = PetBody.low(camel, 0f);
			h.assertTrue(low > 1.2f && low < 1.3f, "down by as much as vanilla draws it: " + low);
			h.assertTrue(Math.abs(PetClimbs.of(camel).lowered(low).back() - (back - low)) < 1.0e-4f, "and so is the hand's place");
			camel.standUp();
		}).thenIdle(60).thenExecute(() -> {
			h.assertTrue(PetBody.low(camel, 0f) == 0f, "up again");
			camel.discard();
		}).thenSucceed();
	}

	/** v0.18.11 (user's film): next to every animal, not in it, and its first arm as big as that animal can carry. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aSuitStandsClearOfEveryAnimal(GameTestHelper h) {
		for (EntityType<? extends Mob> type : List.of(EntityType.CAT, EntityType.OCELOT, EntityType.FOX, EntityType.PARROT, EntityType.ALLAY, EntityType.AXOLOTL, EntityType.HORSE,
				EntityType.DONKEY, EntityType.LLAMA, EntityType.CAMEL)) {
			Mob pet = animal(h, type, new Vec3(4.5, 2, 4.5));
			PetBody b = PetBody.of(pet);
			PetClimb.Points on = PetClimbs.of(pet);
			String who = pet.getName().getString();
			h.assertTrue(on.beside() - b.side() * PetBody.size(pet) - 0.47 > 0.1, "room between its arm and the " + who); // (0.47: half a suit with its arms)
			h.assertTrue(b.onBack() == on.onBack() && on.arm() >= 0.5f && on.arm() <= 1f && (b.onBack() || on.root() > 0f && on.handSide() - on.root() <= 0.35f),
					"the arm reaches the ground from the side of the " + who);
			pet.discard();
		}
		h.succeed();
	}

	/** v0.18.12: young ones too. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aFoalWearsOne(GameTestHelper h) {
		ServerPlayer owner = suited(h, "mark_vii");
		IronManSentryEntity suit = park(h, owner);
		AbstractHorse foal = animal(h, EntityType.HORSE, new Vec3(4.5, 2, 5.5));
		foal.tameWithName(owner);
		foal.setBaby(true);
		there(h, owner, suit, foal);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aKittenWearsOne(GameTestHelper h) {
		ServerPlayer owner = suited(h, EraThree.SENTINEL);
		IronManSentryEntity suit = park(h, owner);
		TamableAnimal kitten = animal(h, EntityType.CAT, new Vec3(4.5, 2, 5.5));
		kitten.tame(owner);
		kitten.setBaby(true);
		there(h, owner, suit, kitten);
	}

	/** It grows up in the suit: still the same suit, all of it. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aPupGrowsUpInIt(GameTestHelper h) {
		ServerPlayer owner = suited(h, "mark_vii");
		IronManSentryEntity suit = park(h, owner);
		TamableAnimal pup = animal(h, EntityType.WOLF, new Vec3(4.5, 2, 5.5));
		pup.tame(owner);
		pup.setBaby(true);
		h.assertTrue(SentryLend.useOnPet(owner, pup), "on its way");
		untilOn(h, suit, pup, () -> {
			pup.setBaby(false);
			later(h, 10, () -> {
				h.assertTrue(SentryLend.onPet(pup) == suit && suit.stepKind() == IronManSentryEntity.STEP_PET, "still in it");
				end(h, owner, suit, pup);
				h.succeed();
			});
		});
	}

	/** The one way an animal stops being an entity without dying that only it has. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aBucketedAxolotlLeavesTheSuit(GameTestHelper h) {
		ServerPlayer owner = suited(h, "mark_vii");
		IronManSentryEntity suit = park(h, owner);
		Mob axolotl = animal(h, EntityType.AXOLOTL, new Vec3(4.5, 2, 5.5));
		Vec3 where = axolotl.position();
		feed(owner, axolotl, new ItemStack(Items.TROPICAL_FISH_BUCKET));
		h.assertTrue(SentryLend.useOnPet(owner, axolotl), "on its way");
		untilOn(h, suit, axolotl, () -> {
			axolotl.discard(); // what the bucket does
			h.succeedWhen(() -> {
				h.assertTrue(!suit.isRemoved() && suit.phase() == IronManSentryEntity.PHASE_IDLE && suit.position().distanceTo(where) < 5.0, "the suit stands guard there, whole");
				end(h, owner, suit);
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aParrotInArmourStaysOffTheShoulder(GameTestHelper h) {
		ServerPlayer owner = suited(h, EraThree.SENTINEL);
		IronManSentryEntity suit = park(h, owner);
		Parrot parrot = animal(h, EntityType.PARROT, new Vec3(4.5, 2, 5.5));
		parrot.tame(owner);
		h.assertTrue(SentryLend.useOnPet(owner, parrot), "on its way");
		untilOn(h, suit, parrot, () -> {
			h.assertFalse(parrot.canSitOnShoulder() || parrot.setEntityOnShoulder(owner), "not in a suit");
			h.assertTrue(!parrot.isRemoved() && owner.getShoulderEntityLeft().isEmpty(), "it is still here");
			end(h, owner, suit, parrot);
			h.succeed();
		});
	}

	private static AbstractHorse saddled(GameTestHelper h, ServerPlayer owner) {
		AbstractHorse horse = animal(h, EntityType.HORSE, new Vec3(4.5, 2, 4.5));
		horse.tameWithName(owner);
		horse.equipSaddle(new ItemStack(Items.SADDLE), null);
		horse.setNoAi(false); // (without it nothing moves it, not even down)
		return horse;
	}

	/** Up in the air, the owner in the saddle, flying. */
	private static void takeOff(GameTestHelper h, ServerPlayer owner, AbstractHorse horse) {
		horse.setPos(horse.getX(), horse.getY() + 4, horse.getZ());
		horse.setOnGround(false);
		h.assertTrue(owner.startRiding(horse, true), "in the saddle");
		IronManFlight.toggle(owner);
		h.assertTrue(PetFlight.state(horse) == PetFlight.FLYING && horse.isNoGravity() && !horse.canJump(), "double-tap jump: it flies");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void whenAMountFlies(GameTestHelper h) {
		ServerPlayer owner = suited(h, EraThree.SENTINEL);
		IronManSentryEntity suit = park(h, owner);
		AbstractHorse horse = saddled(h, owner);
		owner.startRiding(horse, true);
		h.assertTrue(!PetFlight.toggle(owner) && !PetFlight.airborne(horse), "no suit, no flight");
		owner.stopRiding();
		SentryLend.useOnPet(owner, horse);
		untilOn(h, suit, horse, () -> {
			takeOff(h, owner, horse);
			float energy = suit.reactorCharge();
			later(h, 10, () -> {
				h.assertTrue(suit.reactorCharge() < energy, "on the suit's energy");
				h.assertFalse(PetFlight.dismounts(owner, true), "Shift doesn't get anybody off up there");
				h.assertTrue(PetFlight.state(horse) == PetFlight.SINKING && owner.getVehicle() == horse, "it sets them down instead");
				IronManFlight.toggle(owner);
				h.assertTrue(PetFlight.state(horse) == PetFlight.FLYING, "and double-tap jump takes it up again");
				suit.emptyForTests();
				later(h, 3, () -> {
					h.assertTrue(PetFlight.state(horse) == PetFlight.SINKING, "out of energy: down, not a fall");
					end(h, owner, suit, horse);
					h.succeed();
				});
			});
		});
	}

	/** Its rider gone in the air: down by itself, unhurt; called back then, the suit waits for the ground. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void itSinksGentlyAndThenTheSuitComesOff(GameTestHelper h) {
		ServerPlayer owner = suited(h, "mark_vii");
		IronManSentryEntity suit = park(h, owner);
		AbstractHorse horse = saddled(h, owner);
		SentryLend.useOnPet(owner, horse);
		double[] was = { Double.NaN };
		h.onEachTick(() -> { // (up here: from inside another check it would upset the list the test framework is going through)
			if (!Double.isNaN(was[0])) {
				h.assertTrue(was[0] - horse.getY() < 0.5, "never a fall (" + (was[0] - horse.getY()) + ")");
				h.assertTrue(!PetFlight.airborne(horse) || suit.stepKind() == IronManSentryEntity.STEP_PET, "the suit stays on until it stands");
				was[0] = horse.getY();
			}
		});
		untilOn(h, suit, horse, () -> {
			takeOff(h, owner, horse);
			owner.stopRiding();
			SentryLend.useOnPet(owner, horse);
			h.assertTrue(PetFlight.state(horse) == PetFlight.SINKING && suit.stepKind() == IronManSentryEntity.STEP_PET, "still in it on the way down");
			was[0] = horse.getY();
			float hp = horse.getHealth();
			h.succeedWhen(() -> {
				h.assertTrue(!PetFlight.airborne(horse) && !horse.isNoGravity() && horse.getHealth() == hp, "down, unhurt");
				h.assertTrue(suit.phase() == IronManSentryEntity.PHASE_IDLE && SentryLend.onPet(horse) == null, "and the suit is home");
				end(h, owner, suit, horse);
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void howFastItGoes(GameTestHelper h) {
		for (float pitch : new float[] { -90f, -45f, 0f, 10f, 45f, 90f }) {
			for (boolean climb : new boolean[] { false, true }) {
				Vec3 v = Vec3.ZERO;
				for (int i = 0; i < 200; i++) {
					v = PetFlight.steer(v, 30f, pitch, 1f, 1f, climb, 0.0, 100);
				}
				h.assertTrue(v.length() <= PetFlight.CRUISE + 0.001, "a cruise, no more (" + v.length() + ")");
			}
		}
		Vec3 level = Vec3.ZERO, still = new Vec3(1, 0.4, 0);
		for (int i = 0; i < 200; i++) {
			level = PetFlight.steer(level, 0f, 10f, 0.98f, 0f, false, 0.0, 100);
			still = PetFlight.steer(still, 0f, 40f, 0f, 0f, false, 0.0, 100);
		}
		h.assertTrue(level.horizontalDistance() > 0.9 && Math.abs(level.y) < 0.01, "looking a little down is still level flight");
		h.assertTrue(still.length() < 0.01, "no key: it hovers");
		h.succeed();
	}

	/** Ridden: the emitters shoot what is behind it too, and the horse stays the rider's to turn. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aRiddenHorseShootsWithoutTurning(GameTestHelper h) {
		ServerPlayer owner = suited(h, EraThree.SENTINEL);
		IronManSentryEntity suit = park(h, owner);
		AbstractHorse horse = animal(h, EntityType.HORSE, new Vec3(4.5, 2, 4.5));
		horse.tameWithName(owner);
		horse.equipSaddle(new ItemStack(Items.SADDLE), null);
		h.assertTrue(SentryLend.useOnPet(owner, horse), "on its way");
		untilOn(h, suit, horse, () -> {
			owner.setYRot(horse.getYRot());
			h.assertTrue(owner.startRiding(horse, true) && horse.getControllingPassenger() == owner, "in the saddle");
			float yaw = horse.getYRot();
			Mob husk = mob(h, horse.position().subtract(Vec3.directionFromRotation(0f, yaw).scale(2.5)));
			later(h, 80, () -> {
				h.assertTrue(suit.shotCounter() >= 1 && lost(husk) > 0f, "it shoots");
				h.assertTrue(net.minecraft.util.Mth.degreesDifferenceAbs(horse.getYRot(), yaw) < 5f, "and is not turned round under its rider");
				h.assertTrue(owner.getHealth() == owner.getMaxHealth(), "nor hits them");
				owner.stopRiding();
				end(h, owner, suit, horse, husk);
				h.succeed();
			});
		});
	}
}
