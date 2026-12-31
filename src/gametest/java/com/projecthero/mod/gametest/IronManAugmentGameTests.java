package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.later;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.lost;
import static com.projecthero.mod.gametest.EraThreeTestKit.mob;
import static com.projecthero.mod.gametest.EraThreeTestKit.near;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;

import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.PetBody;
import com.projecthero.mod.ironman.entity.PetBoost;
import com.projecthero.mod.ironman.entity.PetFlight;
import com.projecthero.mod.ironman.entity.PetGuard;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.entity.SentrySend;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManChunkTickets;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 (user: "When sending suits to pets it should augment them"): what a sent suit does for whoever wears it, and from how far it comes. */
public class IronManAugmentGameTests implements FabricGameTest {
	private static <T extends Mob> T animal(GameTestHelper h, EntityType<T> type, ServerPlayer owner) {
		T e = type.create(h.getLevel());
		Vec3 p = h.absoluteVec(new Vec3(4.5, 2, 5.5));
		e.moveTo(p.x, p.y, p.z, 0f, 0f);
		e.setNoAi(true);
		e.setPersistenceRequired();
		if (e instanceof Wolf w) {
			w.tame(owner);
		} else if (e instanceof AbstractHorse a) {
			a.tameWithName(owner);
		}
		h.getLevel().addFreshEntity(e);
		return e;
	}

	private static void untilOn(GameTestHelper h, IronManSentryEntity suit, LivingEntity pet, Runnable then) {
		boolean[] done = { false };
		h.onEachTick(() -> {
			EraThreeTestKit.pump(h);
			if (!done[0] && suit.stepKind() == IronManSentryEntity.STEP_PET && suit.stepperId() == pet.getId()) {
				done[0] = true;
				later(h, 2, then);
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

	// ------------------------------------------------------------------ no damage

	private static void everyHit(GameTestHelper h, EntityType<? extends Mob> type) {
		ServerPlayer owner = suited(h, EraThree.SENTINEL);
		IronManSentryEntity suit = park(h, owner);
		Mob pet = animal(h, type, owner);
		SentryLend.useOnPet(owner, pet);
		untilOn(h, suit, pet, () -> {
			DamageSources d = h.getLevel().damageSources();
			Mob foe = mob(h, h.absoluteVec(new Vec3(6.5, 2, 6.5)));
			ServerPlayer other = h.makeMockServerPlayerInLevel();
			var arrow = EntityType.ARROW.create(h.getLevel());
			DamageSource[] all = { d.mobAttack(foe), d.playerAttack(other), d.arrow(arrow, foe), d.explosion(foe, foe), d.fall(), d.flyIntoWall(), d.inFire(), d.onFire(),
					d.lava(), d.hotFloor(), d.freeze(), d.drown(), d.inWall(), d.cactus(), d.magic(), d.indirectMagic(foe, foe), d.wither(), d.lightningBolt(), d.starve(),
					d.cramming(), d.sonicBoom(foe), d.dragonBreath(), d.generic(), d.outOfBorder(), d.thorns(foe) };
			float hp = pet.getHealth();
			float[] hurt = { 3f };
			for (DamageSource s : all) {
				float before = suit.integrity();
				pet.invulnerableTime = 0;
				pet.hurt(s, hurt[0]++); // (each a little harder: the same hit again within half a second costs nothing)
				h.assertTrue(pet.getHealth() == hp, "unhurt by " + s.getMsgId() + " (" + pet.getHealth() + " of " + hp + ")");
				h.assertTrue(suit.integrity() < before, "the suit takes it: " + s.getMsgId());
			}
			h.assertTrue(pet.getLastHurtByMob() == foe, "and it knows whom to bite");
			pet.invulnerableTime = 0;
			pet.hurt(d.genericKill(), 1.0e6f);
			h.assertTrue(pet.isDeadOrDying(), "/kill still works");
			foe.discard();
			leave(h, other);
			end(h, owner, suit, pet);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void nothingHurtsADogInASuit(GameTestHelper h) {
		everyHit(h, EntityType.WOLF);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void norAHorse(GameTestHelper h) {
		everyHit(h, EntityType.HORSE);
	}

	/** A long fall with somebody in the saddle: the suit's alone. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aFallIsTheSuits(GameTestHelper h) {
		ServerPlayer owner = suited(h, "mark_9");
		IronManSentryEntity suit = park(h, owner);
		AbstractHorse horse = animal(h, EntityType.HORSE, owner);
		SentryLend.useOnPet(owner, horse);
		untilOn(h, suit, horse, () -> {
			owner.startRiding(horse, true);
			float hp = horse.getHealth(), mine = owner.getHealth(), before = suit.integrity();
			horse.causeFallDamage(40f, 1f, h.getLevel().damageSources().fall());
			h.assertTrue(horse.getHealth() == hp && owner.getHealth() == mine, "neither is hurt");
			h.assertTrue(near(before - suit.integrity(), 17), "17 off the suit (" + (before - suit.integrity()) + ")");
			owner.stopRiding();
			end(h, owner, suit, horse);
			h.succeed();
		});
	}

	/** Far more than the suit has left, then lava every tick: nothing till the suit is off and a moment longer. Then it is an animal like any other. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
	public void theHitThatBreaksItStopsThere(GameTestHelper h) {
		ServerPlayer owner = suited(h, "mark_vii");
		IronManSentryEntity suit = park(h, owner);
		Wolf dog = animal(h, EntityType.WOLF, owner);
		SentryLend.useOnPet(owner, dog);
		untilOn(h, suit, dog, () -> {
			suit.setIntegrity(5f);
			float hp = dog.getHealth();
			dog.hurt(h.getLevel().damageSources().generic(), 500f);
			h.assertTrue(suit.integrity() == 0f && dog.getHealth() == hp, "the suit breaks, the dog has nothing");
			long[] off = { -1 };
			boolean[] done = { false };
			h.onEachTick(() -> {
				if (done[0]) {
					return;
				}
				long now = h.getLevel().getGameTime();
				if (off[0] < 0 && SentryLend.onPet(dog) == null) {
					off[0] = now;
				}
				dog.invulnerableTime = 0;
				dog.hurt(h.getLevel().damageSources().lava(), 4f);
				if (off[0] < 0 || now - off[0] < PetGuard.GRACE_TICKS - 3) {
					h.assertTrue(dog.getHealth() == hp, "still unhurt, " + (off[0] < 0 ? "in it" : "just out of it"));
				} else if (now - off[0] > PetGuard.GRACE_TICKS + 3) {
					h.assertTrue(dog.getHealth() < hp, "and then the lava is hot again");
					done[0] = true;
					later(h, 1, () -> {
						end(h, owner, suit, dog);
						h.succeed();
					});
				}
			});
		});
	}

	// ------------------------------------------------------------------ faster and stronger

	private static double of(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a) {
		return e.getAttributeValue(a);
	}

	private static void faster(GameTestHelper h, EntityType<? extends Mob> type, double times) {
		ServerPlayer owner = suited(h, EraThree.LEGION);
		IronManSentryEntity suit = park(h, owner);
		Mob pet = animal(h, type, owner);
		double run = of(pet, Attributes.MOVEMENT_SPEED);
		double bite = pet.getAttribute(Attributes.ATTACK_DAMAGE) == null ? -1 : of(pet, Attributes.ATTACK_DAMAGE);
		SentryLend.useOnPet(owner, pet);
		untilOn(h, suit, pet, () -> {
			h.assertTrue(Math.abs(of(pet, Attributes.MOVEMENT_SPEED) / run - times) < 0.01, times + " times its own speed");
			h.assertTrue(bite < 0 || near(of(pet, Attributes.ATTACK_DAMAGE), bite + PetBoost.bite(EraThree.LEGION)) && PetBoost.bite(EraThree.LEGION) > PetBoost.bite("mark_vii"),
					"and a harder bite, by the Mark");
			CompoundTag saved = new CompoundTag();
			pet.saveWithoutId(saved);
			h.assertFalse(saved.toString().contains("pet_suit"), "none of it is saved with the animal");
			LivingEntity again = (LivingEntity) type.create(h.getLevel());
			again.load(saved);
			h.assertTrue(Math.abs(of(again, Attributes.MOVEMENT_SPEED) - run) < 1.0e-6, "so after a restart it is as it was");
			SentryLend.useOnPet(owner, pet);
			h.succeedWhen(() -> {
				h.assertTrue(SentryLend.onPet(pet) == null, "off");
				h.assertTrue(Math.abs(of(pet, Attributes.MOVEMENT_SPEED) - run) < 1.0e-6 && (bite < 0 || of(pet, Attributes.ATTACK_DAMAGE) == bite), "its own again");
				end(h, owner, suit, pet);
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aHorseRunsMoreThanTwiceAsFast(GameTestHelper h) {
		faster(h, EntityType.HORSE, 1 + PetBoost.MOUNT_RUN);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aDogRunsFasterAndBitesHarder(GameTestHelper h) {
		faster(h, EntityType.WOLF, 1 + PetBoost.SMALL_RUN);
	}

	/** Its chunk went while it was in the suit: nothing is left behind on the entity that comes back. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void anUnloadedPetKeepsNothing(GameTestHelper h) {
		ServerPlayer owner = suited(h, EraThree.WRAITH);
		IronManSentryEntity suit = park(h, owner);
		AbstractHorse horse = animal(h, EntityType.HORSE, owner);
		double run = of(horse, Attributes.MOVEMENT_SPEED);
		SentryLend.useOnPet(owner, horse);
		untilOn(h, suit, horse, () -> {
			CompoundTag saved = new CompoundTag();
			horse.saveWithoutId(saved);
			horse.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
			AbstractHorse back = EntityType.HORSE.create(h.getLevel());
			back.load(saved);
			h.getLevel().addFreshEntity(back);
			h.assertTrue(back.getUUID().equals(horse.getUUID()) && Math.abs(of(back, Attributes.MOVEMENT_SPEED) - run) < 1.0e-6, "back at its own speed");
			later(h, 5, () -> {
				h.assertTrue(SentryLend.onPet(back) == suit && of(back, Attributes.MOVEMENT_SPEED) > run * 2, "and fast again: the suit is still on it");
				end(h, owner, suit, back);
				h.succeed();
			});
		});
	}

	/** Flat out at a wall in the open: over it, without touching it, and never past the speed asked for. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void itGoesOverAHill(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos base = h.absolutePos(new BlockPos(3, 60, 3));
		for (int x = -3; x <= 3; x++) {
			for (int y = -6; y <= 14; y++) {
				level.setBlock(base.offset(x, y, 45), Blocks.STONE.defaultBlockState(), 2);
			}
		}
		AbstractHorse horse = EntityType.HORSE.create(level);
		horse.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0f, 0f);
		Vec3 v = new Vec3(0, 0, PetFlight.SPRINT);
		boolean knocked = false;
		int ticks = 0;
		for (int cx = -1; cx <= 1; cx++) {
			for (int cz = 0; cz <= 9; cz++) {
				level.getChunk((base.getX() >> 4) + cx, (base.getZ() >> 4) + cz);
			}
		}
		while (horse.getZ() < base.getZ() + 52 && ticks++ < 200) {
			v = PetFlight.mind(horse, PetFlight.steer(v, 0f, 0f, 1f, 0f, false, 0.0, 100, PetFlight.SPRINT), 0f);
			horse.move(MoverType.SELF, v);
			knocked |= horse.horizontalCollision;
			h.assertTrue(v.horizontalDistance() <= PetFlight.SPRINT + 0.001, "no faster for it");
		}
		h.assertTrue(horse.getZ() >= base.getZ() + 52 && horse.getY() > base.getY() + 14, "over it (" + horse.position().subtract(Vec3.atLowerCornerOf(base)) + ")");
		h.assertFalse(knocked, "without touching it");
		h.assertTrue(ticks < 90, "and without stopping (" + ticks + ")");
		for (int x = -3; x <= 3; x++) {
			for (int y = -6; y <= 14; y++) {
				level.setBlock(base.offset(x, y, 45), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		h.succeed();
	}

	// ------------------------------------------------------------------ a friend's Repulsor Blast

	private static void press(ServerPlayer p) {
		AbilityRouter.handleInput(p, 1, true);
		AbilityRouter.handleInput(p, 1, false);
	}

	private static void aim(ServerPlayer p, Entity e) {
		p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, e.getBoundingBox().getCenter());
	}

	private static void friendsBlast(GameTestHelper h, boolean kryptonian) {
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		ServerPlayer friend = t.friend();
		if (kryptonian) {
			h.assertTrue(com.projecthero.mod.kryptonian.Kryptonian.grant(friend), "a power of their own");
		}
		SentryLend.use(t.owner(), friend);
		IronManLendGameTests.untilWorn(h, t, () -> {
			Mob foe = mob(h, friend.position().add(-2, 0, 1)); // (clear of the walls: in one it would be hurt by that too)
			foe.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
			aim(friend, foe);
			float before = t.suit().reactorCharge();
			press(friend);
			h.assertTrue(near(lost(foe), 18), "the Mk XI's own 18 (" + lost(foe) + ")");
			h.assertTrue(foe.getLastHurtByMob() == friend, "their hit, so their kill");
			h.assertTrue(near(before - t.suit().reactorCharge(), 12), "12 of the suit's energy");
			press(friend);
			h.assertTrue(near(lost(foe), 18), "nothing while it cools down");
			later(h, 11, () -> {
				aim(friend, foe);
				press(friend);
				h.assertTrue(near(lost(foe), 36), "half a second later the next one (" + lost(foe) + ")");
				foe.discard();
				later(h, 11, () -> {
					Vec3 at = friend.position().add(-2, 0, 1);
					t.owner().moveTo(at.x, at.y, at.z);
					float hp = t.owner().getHealth();
					aim(friend, t.owner());
					press(friend);
					h.assertTrue(t.owner().getHealth() == hp, "never one of the squad");
					t.suit().emptyForTests();
					h.assertTrue(com.projecthero.mod.ironman.entity.LentRepulsor.key(friend, true), "empty, R is still the suit's");
					h.assertTrue(com.projecthero.mod.ironman.entity.LentRepulsor.key(friend, false), "and so is letting it go");
					t.suit().discard();
					h.assertFalse(com.projecthero.mod.ironman.entity.LentRepulsor.key(friend, true), "out of it, R is their own again");
					t.end();
					h.succeed();
				});
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aFriendWithoutPowersFiresIt(GameTestHelper h) {
		friendsBlast(h, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aFriendWithTheirOwnPowerFiresIt(GameTestHelper h) {
		friendsBlast(h, true);
	}

	/** Every Mark that can be sent has one, at its own strength. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everySuitThatCanGoHasOne(GameTestHelper h) {
		for (String suit : com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.MODE_SENTRY_SUITS) {
			var spec = com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(suit);
			h.assertTrue(!SentrySend.kind(suit) || spec != null && spec.repulsor() > 0f && PetBoost.shot(suit) > 6f, suit);
		}
		h.assertTrue(PetBoost.run(PetBody.CAMEL) == PetBoost.MOUNT_RUN && PetBoost.run(PetBody.LLAMA) == PetBoost.MOUNT_RUN && PetBoost.run(PetBody.CAT) == PetBoost.SMALL_RUN, "mounts run fastest");
		h.succeed();
	}

	// ------------------------------------------------------------------ from anywhere

	/** The suit {@code far} blocks off in land that unloads, the pet or friend close by: it comes, and stands guard near them afterwards. */
	private static void fromAfar(GameTestHelper h, String suitId, int far, boolean home) {
		ServerPlayer p = suited(h, suitId);
		ServerLevel level = h.getLevel();
		IronManSentryEntity s = park(h, p);
		Wolf dog = animal(h, EntityType.WOLF, p);
		IronManSentinelGameTests.openAbove(level, p.blockPosition());
		IronManSentinelGameTests.openAbove(level, dog.blockPosition());
		BlockPos at = p.blockPosition().offset(0, 0, far);
		IronManChunkTickets.hold(level, at);
		level.getChunk(at);
		level.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
		s.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		s.recordPosition(level);
		ChunkPos cp = new ChunkPos(at);
		java.util.UUID id = s.getUUID();
		h.startSequence()
				.thenWaitUntil(() -> h.assertTrue(level.getChunkSource().getChunkNow(cp.x, cp.z) == null && s.isRemoved(), "its land unloads"))
				.thenExecute(() -> h.assertTrue(SentrySend.send(p, dog), "sent"))
				.thenWaitUntil(() -> h.assertTrue(level.getEntity(id) instanceof IronManSentryEntity n && n.stepKind() == IronManSentryEntity.STEP_PET
						&& SentryLend.onPet(dog) == n, "on the dog"))
				.thenExecute(() -> {
					if (home) {
						SentryLend.sendHome(p);
					}
				})
				.thenWaitUntil(() -> h.assertTrue(!home || level.getEntity(id) instanceof IronManSentryEntity n && n.phase() == IronManSentryEntity.PHASE_IDLE
						&& !n.isNoGravity() && n.position().distanceTo(dog.position()) < 6, "off the dog, on guard near it"))
				.thenExecute(() -> {
					if (level.getEntity(id) instanceof IronManSentryEntity n) {
						n.discard();
					}
					dog.discard();
					leave(h, p);
				})
				.thenSucceed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000)
	public void aSentryAgeSuitFromElevenHundredBlocksAndOff(GameTestHelper h) {
		fromAfar(h, EraThree.SENTINEL, 1100, true);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 3000)
	public void theMark6FromTwelveHundredBlocks(GameTestHelper h) {
		fromAfar(h, com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SUIT, 1200, false);
	}

	/** Only how far the sender is from whoever gets it counts: 101 blocks is too far with the suit right there. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aHundredBlocksFromTheSender(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		Wolf dog = animal(h, EntityType.WOLF, p);
		dog.setPos(p.getX(), p.getY() + 101, p.getZ());
		h.assertTrue(!SentrySend.send(p, dog) && s.phase() == IronManSentryEntity.PHASE_IDLE, "101 blocks: no");
		dog.setPos(p.getX(), p.getY() + 99, p.getZ());
		h.assertTrue(SentrySend.send(p, dog) && SentryLend.onPet(dog) == s, "99 blocks: yes");
		end(h, p, s, dog);
		h.succeed();
	}

	/** The closest one is walled in where it stands: the next one goes. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void theNextOneWhenTheClosestIsShutIn(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		ServerLevel level = h.getLevel();
		IronManSentryEntity shut = park(h, p);
		EraThreeTestKit.wear(p, EraThree.WRAITH);
		IronManSentryEntity free = park(h, p);
		Wolf dog = animal(h, EntityType.WOLF, p);
		BlockPos cell = h.absolutePos(new BlockPos(3, 30, 3));
		IronManSentinelGameTests.openAbove(level, dog.blockPosition());
		IronManSentinelGameTests.openAbove(level, p.blockPosition());
		for (BlockPos b : BlockPos.betweenClosed(cell.offset(-2, -1, -2), cell.offset(2, 3, 2))) {
			boolean in = Math.abs(b.getX() - cell.getX()) < 2 && Math.abs(b.getZ() - cell.getZ()) < 2 && b.getY() >= cell.getY() && b.getY() < cell.getY() + 3;
			level.setBlock(b, in ? Blocks.AIR.defaultBlockState() : Blocks.BEDROCK.defaultBlockState(), 2);
		}
		shut.moveTo(cell.getX() + 0.5, cell.getY(), cell.getZ() + 0.5);
		free.moveTo(cell.getX() + 0.5, cell.getY() + 40, cell.getZ() + 0.5);
		h.assertTrue(SentrySend.send(p, dog) && SentryLend.onPet(dog) == shut, "the closest one is asked first");
		h.succeedWhen(() -> {
			h.assertTrue(SentryLend.onPet(dog) == free && free.stepKind() == IronManSentryEntity.STEP_PET, "the other one is on the dog (" + (SentryLend.onPet(dog) == shut)
					+ ", " + free.phase() + " " + free.position().subtract(dog.position()) + " " + free.tripForTests() + "; " + shut.phase() + " " + shut.tripForTests() + ")");
			for (BlockPos b : BlockPos.betweenClosed(cell.offset(-2, -1, -2), cell.offset(2, 3, 2))) {
				level.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
			}
			shut.discard();
			end(h, p, free, dog);
		});
	}
}
