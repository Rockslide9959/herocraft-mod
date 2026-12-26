package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.lost;
import static com.projecthero.mod.gametest.EraThreeTestKit.mob;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;

import java.util.HashSet;
import java.util.Set;

import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: a suit on a dog. The four pieces are in one place whatever happens to the dog, its owner or the server; the dog keeps what
 * was its own; and the emitters shoot enemies and nobody else.
 */
public class IronManDogArmourGameTests implements FabricGameTest {
	private record Trio(ServerPlayer owner, Wolf dog, IronManSentryEntity suit, Vec3 home, GameTestHelper h) {
		void end() {
			for (ServerLevel level : h.getLevel().getServer().getAllLevels()) {
				for (Entity e : com.google.common.collect.Lists.newArrayList(level.getAllEntities())) {
					if (e instanceof IronManSentryEntity s && owner.getUUID().equals(s.ownerId())) {
						s.discard();
					}
				}
			}
			dog.discard();
			leave(h, owner);
		}
	}

	private static Wolf dog(GameTestHelper h, ServerPlayer owner, Vec3 at) {
		Wolf w = EntityType.WOLF.create(h.getLevel());
		Vec3 p = h.absoluteVec(at);
		w.moveTo(p.x, p.y, p.z, 0f, 0f);
		w.setNoAi(true);
		w.setPersistenceRequired();
		if (owner != null) {
			w.tame(owner);
		}
		h.getLevel().addFreshEntity(w);
		return w;
	}

	private static Trio trio(GameTestHelper h, String suit) {
		ServerPlayer owner = suited(h, suit);
		IronManSentryEntity s = park(h, owner);
		return new Trio(owner, dog(h, owner, new Vec3(4.5, 2, 5.5)), s, s.position(), h);
	}

	/** One real sneak + right-click with an empty hand: it arrives twice. */
	private static boolean click(Trio t, Entity on) {
		t.owner.setShiftKeyDown(true);
		t.owner.getInventory().setItem(t.owner.getInventory().selected, ItemStack.EMPTY);
		var event = UseEntityCallback.EVENT.invoker();
		event.interact(t.owner, t.h.getLevel(), InteractionHand.MAIN_HAND, on, new EntityHitResult(on));
		boolean ours = event.interact(t.owner, t.h.getLevel(), InteractionHand.MAIN_HAND, on, null) == InteractionResult.SUCCESS;
		t.owner.setShiftKeyDown(false);
		return ours;
	}

	private static boolean on(Trio t) {
		return t.suit.stepKind() == IronManSentryEntity.STEP_PET && t.suit.stepperId() == t.dog.getId();
	}

	/** Every Iron Man armour stack of this owner's there is, anywhere: standing suits, slots, pack and floor. */
	private static int stacks(Trio t) {
		int n = 0;
		Set<Entity> seen = new HashSet<>();
		for (ServerLevel level : t.h.getLevel().getServer().getAllLevels()) {
			for (Entity e : com.google.common.collect.Lists.newArrayList(level.getAllEntities())) {
				if (!seen.add(e)) {
					continue;
				}
				if (e instanceof IronManSentryEntity s && t.owner.getUUID().equals(s.ownerId())) {
					n += s.pieceCount();
				} else if (e instanceof ItemEntity i && i.distanceToSqr(t.home) < 400 && i.getItem().getItem() instanceof IronManArmorItem) {
					n += i.getItem().getCount();
				}
			}
		}
		for (int i = 0; i < t.owner.getInventory().getContainerSize(); i++) {
			n += t.owner.getInventory().getItem(i).getItem() instanceof IronManArmorItem ? 1 : 0;
		}
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			n += t.dog.getItemBySlot(slot).getItem() instanceof IronManArmorItem ? 1 : 0;
		}
		return n;
	}

	private static void four(Trio t) {
		int n = stacks(t);
		t.h.assertTrue(n == 4, "exactly the four pieces, not " + n);
	}

	private static void untilOn(Trio t, Runnable then) {
		boolean[] done = { false };
		t.h.onEachTick(() -> {
			EraThreeTestKit.pump(t.h);
			if (!done[0]) {
				four(t);
				if (on(t)) {
					done[0] = true;
					then.run();
				}
			}
		});
	}

	private static void home(Trio t, String what) {
		t.h.assertTrue(t.suit.phase() == IronManSentryEntity.PHASE_IDLE && !t.suit.isRemoved() && t.suit.position().distanceTo(t.home) < 1.0, what);
		four(t);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void onTheDogTakesItsHitsAndComesHome(GameTestHelper h) {
		Trio t = trio(h, "mark_2");
		ItemStack own = new ItemStack(Items.WOLF_ARMOR);
		t.dog.setBodyArmorItem(own.copy());
		t.dog.setOrderedToSit(true);
		h.assertTrue(click(t, t.dog), "the click is ours");
		h.assertTrue(t.dog.isOrderedToSit() && SentryLend.onPet(t.dog) == t.suit, "it still sits, and the suit is on its way");
		untilOn(t, () -> {
			t.suit.ageForTests(3 * 72000);
			float before = t.suit.integrity(), hp = t.dog.getHealth();
			h.assertFalse(IronManDamage.onAllowDamage(t.dog, h.getLevel().damageSources().mobAttack(t.dog), 9f), "the hit stops at the suit");
			h.assertTrue(Math.abs(before - 9f - t.suit.integrity()) < 0.01f && t.dog.getHealth() == hp, "and comes off its integrity");
			h.assertTrue(ItemStack.isSameItem(t.dog.getBodyArmorItem(), own), "its own wolf armour is still on underneath");
			EraThreeTestKit.later(h, 5, () -> {
				h.assertTrue(on(t), "three hours on, still worn");
				h.assertTrue(click(t, t.dog), "called back");
				h.succeedWhen(() -> {
					home(t, "back where it stood");
					h.assertTrue(SentryLend.onPet(t.dog) == null && t.dog.isOrderedToSit() && ItemStack.isSameItem(t.dog.getBodyArmorItem(), own), "the dog as it was");
					t.end();
				});
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void whoItDoesntGoTo(GameTestHelper h) {
		Trio t = trio(h, EraThree.SENTINEL);
		ServerPlayer other = h.makeMockServerPlayerInLevel();
		Wolf theirs = dog(h, other, new Vec3(6.5, 2, 5.5)), wild = dog(h, null, new Vec3(6.5, 2, 6.5));
		h.assertFalse(click(t, theirs) || click(t, wild), "somebody else's dog, a wild one: not our click");
		t.dog.setBaby(true);
		h.assertTrue(click(t, t.dog) && SentryLend.onPet(t.dog) == null, "a pup: refused, with a word");
		t.dog.setBaby(false);
		t.suit.setIntegrity(0f);
		h.assertFalse(click(t, t.dog), "no suit standing ready: the dog just sits or stands");
		theirs.discard();
		wild.discard();
		leave(h, other);
		t.end();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aDeadDogLeavesTheSuitWhole(GameTestHelper h) {
		Trio t = trio(h, EraThree.LEGION);
		click(t, t.dog);
		untilOn(t, () -> {
			t.dog.kill();
			h.succeedWhen(() -> {
				home(t, "home again");
				t.end();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void brokenItComesOff(GameTestHelper h) {
		Trio t = trio(h, "mark_vii");
		click(t, t.dog);
		untilOn(t, () -> {
			t.suit.setIntegrity(5f);
			float hp = t.dog.getHealth();
			IronManDamage.onAllowDamage(t.dog, h.getLevel().damageSources().generic(), 8f);
			h.assertTrue(t.suit.integrity() == 0f && t.dog.getHealth() == hp, "and the rest of the hit goes nowhere");
			h.succeedWhen(() -> {
				h.assertTrue(SentryLend.onPet(t.dog) == null && t.suit.phase() == IronManSentryEntity.PHASE_IDLE, "and it is off the dog");
				four(t);
				t.end();
			});
		});
	}

	/** Its chunk unloads, or the server stops half-way: what is saved comes back on the same dog, once. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aReloadFindsItOnTheSameDog(GameTestHelper h) {
		Trio t = trio(h, EraThree.WRAITH);
		click(t, t.dog);
		untilOn(t, () -> {
			CompoundTag saved = new CompoundTag();
			h.assertTrue(t.suit.saveAsPassenger(saved), "it is saved while it is on the dog");
			t.suit.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
			h.assertTrue(SentryLend.onPet(t.dog) == null, "gone with its chunk");
			IronManSentryEntity again = IronManEntityTypes.SENTRY.create(h.getLevel());
			again.load(saved);
			h.getLevel().addFreshEntity(again);
			Trio u = new Trio(t.owner, t.dog, again, t.home, h);
			EraThreeTestKit.later(h, 5, () -> {
				h.assertTrue(on(u) && SentryLend.onPet(t.dog) == again, "on the same dog");
				four(u);
				click(u, t.dog);
				h.succeedWhen(() -> {
					home(u, "and it still knows where it stood");
					u.end();
				});
			});
		});
	}

	/** Through a portal, and then the owner leaves the game: the sequence that once gave a fifth piece. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aPortalAndALogOutNeverMakeAFifthPiece(GameTestHelper h) {
		Trio t = trio(h, EraThree.SENTINEL);
		click(t, t.dog);
		untilOn(t, () -> {
			ServerLevel nether = h.getLevel().getServer().getLevel(Level.NETHER);
			Entity there = t.dog.changeDimension(new DimensionTransition(nether, new Vec3(0.5, 90, 0.5), Vec3.ZERO, 0f, 0f, DimensionTransition.DO_NOTHING));
			t.owner.teleportTo(nether, 2.5, 90, 0.5, 0f, 0f);
			EraThreeTestKit.later(h, 2, () -> {
				four(t);
				leave(h, t.owner);
				h.succeedWhen(() -> {
					home(t, "the suit stayed here and went home");
					if (there != null) {
						there.discard();
					}
					t.end();
				});
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void itGoesWhereTheDogTeleports(GameTestHelper h) {
		Trio t = trio(h, EraThree.STARBOUND);
		click(t, t.dog);
		untilOn(t, () -> {
			t.dog.teleportTo(t.dog.getX(), t.dog.getY() + 40, t.dog.getZ());
			t.dog.setNoGravity(true);
			EraThreeTestKit.later(h, 2, () -> {
				h.assertTrue(on(t) && t.suit.distanceTo(t.dog) < 0.5, "with the dog");
				four(t);
				t.end();
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void theOwnersCFetchesItFromTheDog(GameTestHelper h) {
		Trio t = trio(h, EraThree.SENTINEL);
		click(t, t.dog);
		boolean[] called = { false };
		untilOn(t, () -> {
			h.assertTrue(EraThreeCall.key(t.owner, true), "C is ours");
			h.succeedWhen(() -> {
				called[0] |= t.suit.calledIn();
				h.assertTrue(called[0] && SentryLend.onPet(t.dog) == null, "off the dog first, then to its owner");
				four(t);
				t.end();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void theEmittersShootEnemiesAndNobodyElse(GameTestHelper h) {
		Trio t = trio(h, EraThree.SENTINEL);
		t.dog.setOrderedToSit(true);
		click(t, t.dog);
		untilOn(t, () -> {
			LivingEntity villager = still(h, EntityType.VILLAGER.create(h.getLevel()), new Vec3(6.5, 2, 5.5));
			LivingEntity pig = still(h, EntityType.PIG.create(h.getLevel()), new Vec3(6.5, 2, 6.5));
			Wolf second = dog(h, t.owner, new Vec3(2.5, 2, 6.5));
			float energy = t.suit.reactorCharge();
			EraThreeTestKit.later(h, 40, () -> {
				h.assertTrue(t.suit.shotCounter() == 0 && t.suit.targetId() < 0, "nobody to shoot at");
				Mob husk = mob(h, h.absoluteVec(new Vec3(5.5, 2, 2.5)));
				EraThreeTestKit.later(h, 100, () -> {
					int shots = t.suit.shotCounter();
					float each = shots == 0 ? 0f : lost(husk) / shots;
					h.assertTrue(shots >= 3 && shots <= 4, "a shot every second and a half, sitting too (" + shots + " in five)");
					h.assertTrue(Math.abs(each - com.projecthero.mod.ironman.entity.PetBoost.shot(t.suit.suitId())) < 1f, "half its Mark's Repulsor Blast each (" + each + ")");
					h.assertTrue(husk.getLastHurtByMob() == t.owner, "the owner's hit");
					h.assertTrue(t.suit.reactorCharge() < energy, "for some of its energy");
					h.assertTrue(villager.getHealth() == villager.getMaxHealth() && pig.getHealth() == pig.getMaxHealth()
							&& second.getHealth() == second.getMaxHealth() && t.owner.getHealth() == t.owner.getMaxHealth(), "nobody else was hit");
					husk.discard();
					t.owner.setLastHurtMob(pig);
					EraThreeTestKit.later(h, 40, () -> {
						h.assertTrue(pig.getHealth() < pig.getMaxHealth() || !pig.isAlive(), "what its owner attacks, it shoots");
						int now = t.suit.shotCounter();
						leave(h, t.owner);
						Mob more = mob(h, h.absoluteVec(new Vec3(5.5, 2, 2.5)));
						EraThreeTestKit.later(h, 50, () -> {
							h.assertTrue(on(t) && t.suit.shotCounter() == now && lost(more) == 0f, "its owner away: still in armour, holding its fire");
							more.discard();
							villager.discard();
							pig.discard();
							second.discard();
							t.end();
							h.succeed();
						});
					});
				});
			});
		});
	}

	/** Whatever it looked at before, sitting: at every shot its head and the front of its body are towards what it hits. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void itTurnsToWhatItShoots(GameTestHelper h) {
		Trio t = trio(h, EraThree.SENTINEL);
		t.dog.setNoAi(false);
		t.dog.setOrderedToSit(true);
		Mob[] husk = { null };
		int[] seen = { 0, 0 };
		// (watched from the start of the next tick: the head as it was sent to the screens when the shot went off)
		float[] was = { 0f, 0f };
		// (asked for up here: from inside another check it would upset the list the test framework is going through)
		h.onEachTick(() -> {
			if (husk[0] != null && husk[0].isAlive() && t.suit.shotCounter() > seen[0]) {
				seen[0] = t.suit.shotCounter();
				seen[1]++;
				Vec3 to = husk[0].position().subtract(t.dog.position());
				float yaw = (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90f;
				float head = net.minecraft.util.Mth.degreesDifferenceAbs(was[0], yaw), body = net.minecraft.util.Mth.degreesDifferenceAbs(was[1], yaw);
				h.assertTrue(head < 25f, "its head is on them (" + head + " off)");
				h.assertTrue(body < 50f, "and they are in front of it (" + body + " off)");
			}
			was[0] = t.dog.getYHeadRot();
			was[1] = t.dog.yBodyRot;
		});
		click(t, t.dog);
		untilOn(t, () -> {
			Vec3 back = t.dog.position().subtract(Vec3.directionFromRotation(0f, t.dog.yBodyRot).scale(2.5));
			husk[0] = mob(h, back);
			EraThreeTestKit.later(h, 110, () -> {
				h.assertTrue(seen[1] >= 2, "it shot (" + seen[1] + ")");
				h.assertTrue(t.dog.isInSittingPose(), "still sitting");
				husk[0].discard();
				husk[0] = mob(h, t.dog.position().subtract(Vec3.directionFromRotation(0f, t.dog.yBodyRot).scale(2.5)));
				int now = seen[1];
				EraThreeTestKit.later(h, 80, () -> {
					h.assertTrue(seen[1] > now, "and at one behind it again");
					husk[0].discard();
					t.end();
					h.succeed();
				});
			});
		});
	}

	private static LivingEntity still(GameTestHelper h, Mob m, Vec3 at) {
		Vec3 p = h.absoluteVec(at);
		m.moveTo(p.x, p.y, p.z, 0f, 0f);
		m.setNoAi(true);
		h.getLevel().addFreshEntity(m);
		return m;
	}
}
