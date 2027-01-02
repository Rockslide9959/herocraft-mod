package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.later;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.IronManMark3;
import com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.PetBody;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.entity.SentrySend;
import com.projecthero.mod.ironman.suit.EraFour;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.phys.Vec3;

/** v0.18.12 (user: "the newer iron man armours dont seem to have models for the pets"): every suit that can be sent has a look on every animal, and the rest say no. */
public class IronManPetLookGameTests implements FabricGameTest {
	private static boolean there(String file) {
		return IronManArmor.class.getResource("/assets/projecthero/textures/entity/" + file) != null;
	}

	/**
	 * Fails with the list of what has to be painted: put the suit in scratchpad/v01811/petarmor/skin.js (IDS and CLEAN), then run
	 * make_pet_armor.js and make_wolf_armor.js. Until then the game gives it plain plates in its own colours (client PetLooks, from plan.png).
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everySuitHasALookOnEveryPet(GameTestHelper h) {
		List<String> missing = new ArrayList<>();
		int suits = 0;
		for (String suit : EraOneMk7Moves.MODE_SENTRY_SUITS) {
			if (!SentrySend.kind(suit)) {
				continue;
			}
			suits++;
			for (PetBody body : PetBody.values()) {
				String folder = folder(body);
				for (String hurt : List.of("", "_hurt1", "_hurt2", "_hurt3")) {
					for (String glow : List.of("", "_glow")) {
						if (!there(folder + suit + hurt + glow + ".png")) {
							missing.add(folder + suit + hurt + glow);
						}
					}
				}
			}
		}
		for (PetBody body : PetBody.values()) {
			if (!there(folder(body) + "plan.png")) {
				missing.add(folder(body) + "plan");
			}
		}
		h.assertTrue(suits >= 9, "the suits that can be sent (" + suits + ")");
		h.assertTrue(missing.isEmpty(), missing.size() + " pet looks not painted: " + missing);
		h.succeed();
	}

	private static String folder(PetBody body) {
		return body == PetBody.WOLF ? "ironman_wolf/" : "ironman_pets/" + body.name().toLowerCase(Locale.ROOT) + "/";
	}

	private static Wolf dog(GameTestHelper h, ServerPlayer owner) {
		Wolf w = EntityType.WOLF.create(h.getLevel());
		Vec3 p = h.absoluteVec(new Vec3(4.5, 2, 5.5));
		w.moveTo(p.x, p.y, p.z, 0f, 0f);
		w.setNoAi(true);
		w.setPersistenceRequired();
		w.tame(owner);
		h.getLevel().addFreshEntity(w);
		return w;
	}

	private static void untilOn(GameTestHelper h, IronManSentryEntity suit, Wolf dog, Runnable then) {
		boolean[] done = { false };
		h.onEachTick(() -> {
			EraThreeTestKit.pump(h);
			h.assertTrue(suit.isRemoved() || suit.pieceCount() == 4, "four pieces all the while");
			if (!done[0] && suit.stepKind() == IronManSentryEntity.STEP_PET && suit.stepperId() == dog.getId()) {
				done[0] = true;
				then.run();
			}
		});
	}

	/** The one that had no look: on, and the dog dies in it. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void theExtremisOutlivesItsDog(GameTestHelper h) {
		ServerPlayer owner = suited(h, EraFour.EXTREMIS);
		IronManSentryEntity suit = park(h, owner);
		Wolf dog = dog(h, owner);
		h.assertTrue(SentryLend.useOnPet(owner, dog), "on its way");
		untilOn(h, suit, dog, () -> {
			dog.kill();
			h.succeedWhen(() -> {
				h.assertTrue(!suit.isRemoved() && suit.phase() == IronManSentryEntity.PHASE_IDLE && suit.pieceCount() == 4, "on guard near there, whole");
				suit.discard();
				leave(h, owner);
			});
		});
	}

	/** Its chunk unloads with it on the dog: the same dog has it again, and it comes off when called back. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void theExtremisOutlivesAReload(GameTestHelper h) {
		ServerPlayer owner = suited(h, EraFour.EXTREMIS);
		IronManSentryEntity suit = park(h, owner);
		Wolf dog = dog(h, owner);
		h.assertTrue(SentryLend.useOnPet(owner, dog), "on its way");
		untilOn(h, suit, dog, () -> {
			CompoundTag saved = new CompoundTag();
			h.assertTrue(suit.saveAsPassenger(saved), "saved on the dog");
			suit.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
			IronManSentryEntity again = IronManEntityTypes.SENTRY.create(h.getLevel());
			again.load(saved);
			h.getLevel().addFreshEntity(again);
			later(h, 5, () -> {
				h.assertTrue(SentryLend.onPet(dog) == again && again.pieceCount() == 4, "on the same dog, whole");
				h.assertTrue(SentryLend.useOnPet(owner, dog), "called back");
				h.succeedWhen(() -> {
					h.assertTrue(again.phase() == IronManSentryEntity.PHASE_IDLE && SentryLend.onPet(dog) == null && again.pieceCount() == 4, "on guard, whole");
					again.discard();
					dog.discard();
					leave(h, owner);
				});
			});
		});
	}

	/** Hulkbusters, the nanotech suits and the early ones: a line says no, and the suit stays on its wearer. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theRestStayOnTheirWearer(GameTestHelper h) {
		for (String suit : List.of(HulkbusterParts.SUIT_ID, EraThree.HULKBUSTER, EraFour.BLEEDING_EDGE, EraFour.ENDO_SYM, EraFour.MODEL_PRIME, EraFour.GODKILLER, "mark_1", IronManMark3.SUIT_ID)) {
			ServerPlayer owner = suited(h, suit);
			Wolf dog = dog(h, owner);
			String worn = IronManArmor.wornSuitId(owner);
			h.assertTrue(worn != null && !SentrySend.kind(worn), suit + " is not for sending");
			h.assertFalse(SentryLend.useOnPet(owner, dog), suit + ": the click is the dog's own");
			h.assertFalse(SentrySend.send(owner, dog), suit + ": nor with the key");
			h.assertTrue(SentryLend.onPet(dog) == null && worn.equals(IronManArmor.wornSuitId(owner)), suit + " is still on its wearer");
			dog.discard();
			leave(h, owner);
		}
		h.succeed();
	}
}
