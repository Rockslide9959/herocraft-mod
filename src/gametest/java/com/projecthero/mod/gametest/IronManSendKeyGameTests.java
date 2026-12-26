package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.later;
import static com.projecthero.mod.gametest.EraThreeTestKit.tapH;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.IronManHKey;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.entity.SentrySend;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "you shift and hold H to send a suit to a friend or dog", "yes, make it fly straight to them please"): who gets a suit,
 * which one goes, and the worn one straight off its owner. Real presses on the key's own clock; never lost, never doubled.
 */
public class IronManSendKeyGameTests implements FabricGameTest {
	/** Held for {@code ticks}, then let go. */
	private static void hold(ServerPlayer p, int ticks) {
		long now = p.level().getGameTime();
		IronManHKey.press(p, true);
		for (int i = 1; i <= ticks; i++) {
			IronManHKey.tick(p, now + i);
		}
		IronManHKey.release(p, true, now + ticks);
	}

	private static void send(ServerPlayer p) {
		hold(p, IronManHKey.SEND_TICKS);
	}

	private static void lookAt(ServerPlayer p, Entity e) {
		p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, e.getBoundingBox().getCenter());
	}

	private static void lookAway(ServerPlayer p, Entity e) {
		lookAt(p, e);
		p.setYRot(p.getYRot() + 180f);
		p.setYHeadRot(p.getYRot());
	}

	/** A pair whose owner wears {@code suit}; nothing of theirs is parked. */
	private static IronManLendGameTests.Pair wearing(GameTestHelper h, String suit) {
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		t.suit().discard();
		EraThreeTestKit.wear(t.owner(), suit);
		t.owner().setOnGround(true);
		h.onEachTick(() -> EraThreeTestKit.pump(h));
		return t;
	}

	private static Wolf dog(GameTestHelper h, IronManLendGameTests.Pair t, Vec3 at) {
		Wolf w = EntityType.WOLF.create(h.getLevel());
		Vec3 p = h.absoluteVec(at);
		w.moveTo(p.x, p.y, p.z, 0f, 0f);
		w.setNoAi(true);
		w.setPersistenceRequired();
		w.tame(t.owner());
		h.getLevel().addFreshEntity(w);
		return w;
	}

	private static java.util.List<IronManSentryEntity> suits(GameTestHelper h, ServerPlayer owner) {
		java.util.List<IronManSentryEntity> out = new java.util.ArrayList<>();
		for (Entity e : h.getLevel().getAllEntities()) {
			if (e instanceof IronManSentryEntity s && !s.isRemoved() && owner.getUUID().equals(s.ownerId())) {
				out.add(s);
			}
		}
		return out;
	}

	/** Exactly one suit, all of it in one place. */
	private static IronManSentryEntity only(GameTestHelper h, ServerPlayer owner) {
		var all = suits(h, owner);
		h.assertTrue(all.size() == 1 && all.get(0).pieceCount() == 4, "one suit, whole: " + all.size());
		h.assertTrue(carried(owner) == 0 && !IronManArmor.wearingAnyIronMan(owner), "and none of it with its owner");
		return all.get(0);
	}

	private static int carried(ServerPlayer p) {
		int n = 0;
		for (int i = 0; i < p.getInventory().items.size(); i++) {
			n += p.getInventory().items.get(i).getItem() instanceof IronManArmorItem ? 1 : 0;
		}
		return n;
	}

	private static void end(GameTestHelper h, IronManLendGameTests.Pair t) {
		suits(h, t.owner()).forEach(Entity::discard);
		h.getLevel().getEntitiesOfClass(Wolf.class, t.owner().getBoundingBox().inflate(20), w -> t.owner().getUUID().equals(w.getOwnerUUID())).forEach(Entity::discard);
		t.end();
		h.succeed();
	}

	/** Of two parked suits the one nearer its owner goes, though the other stands next to the friend; and only at the end of the hold. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void theClosestToYouGoes(GameTestHelper h) {
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		IronManSentryEntity near = t.suit();
		EraThreeTestKit.wear(t.owner(), EraThree.WRAITH);
		IronManSentryEntity other = EraThreeTestKit.park(h, t.owner());
		Vec3 far = h.absoluteVec(new Vec3(6.5, 2, 6.5));
		later(h, 60, () -> {
			other.moveTo(far.x, far.y, far.z, 0f, 0f);
			h.assertTrue(near.distanceTo(t.owner()) < other.distanceTo(t.owner()), "set up");
			hold(t.owner(), IronManHKey.SEND_TICKS - 1);
			h.assertTrue(SentryLend.sentTo(t.friend()) == null, "let go early: nothing goes");
			h.assertTrue(!t.owner().hasAttached(ModAttachments.IRON_MAN_SEND_TO), "and the marker is gone");
			send(t.owner());
			h.assertTrue(SentryLend.sentTo(t.friend()) == near, "the one closest to its owner");
			end(h, t);
		});
		h.onEachTick(() -> EraThreeTestKit.pump(h));
	}

	/** Pointed at beats close by; pointing at nobody, the closest; beyond 100 blocks, nobody. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void whoGetsIt(GameTestHelper h) {
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		ServerPlayer p = t.owner();
		Wolf w = dog(h, t, new Vec3(1.5, 2, 3.5));
		Vec3 o = p.position();
		t.friend().moveTo(o.x, o.y, o.z + 95, 0f, 0f);
		lookAt(p, t.friend());
		h.assertTrue(SentrySend.pick(p, true) == t.friend() && SentrySend.pick(p, false) == t.friend(), "the friend 95 blocks off, at the crosshair");
		lookAt(p, w);
		h.assertTrue(SentrySend.pick(p, true) == w, "the dog, pointed at");
		p.setXRot(-90f);
		h.assertTrue(SentrySend.pick(p, false) == null, "pointing at nobody");
		LivingEntity near = SentrySend.pick(p, true);
		h.assertTrue(near == w, "then the closest");
		w.discard();
		t.friend().moveTo(o.x, o.y, o.z + 103, 0f, 0f);
		h.assertTrue(SentrySend.pick(p, true) == null, "beyond 100 blocks");
		send(p);
		h.assertTrue(t.suit().phase() == IronManSentryEntity.PHASE_IDLE, "nothing goes");
		Wolf stray = EntityType.WOLF.create(h.getLevel());
		Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 3.5));
		stray.moveTo(at.x, at.y, at.z, 0f, 0f);
		h.getLevel().addFreshEntity(stray);
		h.assertTrue(SentrySend.pick(p, true) == null, "never a wild one");
		stray.discard();
		end(h, t);
	}

	private static void straightOver(GameTestHelper h, boolean pet, boolean repeaters) {
		IronManLendGameTests.Pair t = wearing(h, EraThree.SENTINEL);
		ServerPlayer p = t.owner();
		if (repeaters) {
			StarkGear.setGear(p, new ItemStack(IronManItems.MICRO_REPEATERS));
		}
		Wolf w = pet ? dog(h, t, new Vec3(4.5, 2, 6.5)) : null;
		if (pet) {
			t.friend().moveTo(p.getX(), p.getY(), p.getZ() - 3);
		}
		Vec3 stood = p.position();
		boolean[] on = { false }, back = { false };
		later(h, 5, () -> {
			lookAt(p, pet ? w : t.friend());
			send(p);
			h.assertTrue(!IronManArmor.wearingAnyIronMan(p), "off its owner");
			only(h, p);
			h.assertTrue(p.position().distanceTo(stood) < 0.6, "who stays where they are");
			h.succeedWhen(() -> {
				IronManSentryEntity s = only(h, p);
				if (!on[0]) {
					h.assertTrue(pet ? s.stepKind() == IronManSentryEntity.STEP_PET : SentryLend.wornBy(t.friend()) == s, "on them");
					on[0] = true;
				}
				if (!back[0]) {
					back[0] = true;
					tapH(p, true);
				}
				h.assertTrue(s.phase() == IronManSentryEntity.PHASE_IDLE && !s.busy(), "back in Sentry Mode");
				h.assertTrue(s.position().distanceTo(p.position()) < 4.0, "next to its owner: " + s.position().distanceTo(p.position()));
				end(h, t);
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void theWornOneToAFriend(GameTestHelper h) {
		straightOver(h, false, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void theWornOneToAFriendInParts(GameTestHelper h) {
		straightOver(h, false, true);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void theWornOneToADog(GameTestHelper h) {
		straightOver(h, true, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void theWornOneToADogInParts(GameTestHelper h) {
		straightOver(h, true, true);
	}

	/** H on the way: onto its owner again. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void theWornOneCalledStraightBack(GameTestHelper h) {
		IronManLendGameTests.Pair t = wearing(h, EraThree.SENTINEL);
		later(h, 5, () -> {
			lookAt(t.owner(), t.friend());
			send(t.owner());
			later(h, 4, () -> {
				tapH(t.owner(), false);
				h.succeedWhen(() -> {
					h.assertTrue(EraThree.SENTINEL.equals(IronManArmor.wornSuitId(t.owner())), "on its owner");
					h.assertTrue(suits(h, t.owner()).isEmpty() && carried(t.owner()) == 0, "once");
					end(h, t);
				});
			});
		});
	}

	/** Pointing at nobody, the hold takes the suit off, as ever; in the air nothing comes off; a suit that can't be sent stays on. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void whenTheWornOneStays(GameTestHelper h) {
		IronManLendGameTests.Pair t = wearing(h, EraThree.SENTINEL);
		ServerPlayer p = t.owner();
		lookAt(p, t.friend());
		p.setOnGround(false);
		send(p);
		h.assertTrue(EraThree.SENTINEL.equals(IronManArmor.wornSuitId(p)) && suits(h, p).isEmpty(), "in the air: it stays on");
		p.setOnGround(true);
		hold(p, IronManHKey.HOLD_TICKS + 1);
		h.assertTrue(EraThree.SENTINEL.equals(IronManArmor.wornSuitId(p)), "let go early: called off, and not taken off either");
		lookAway(p, t.friend());
		send(p);
		h.assertTrue(!IronManArmor.wearingAnyIronMan(p) && carried(p) == 4 && suits(h, p).isEmpty(), "at nobody: into the pack");
		p.getInventory().clearContent();
		EraThreeTestKit.wear(p, EraThree.HULKBUSTER);
		lookAt(p, t.friend());
		send(p);
		h.assertTrue(EraThree.HULKBUSTER.equals(IronManArmor.wornSuitId(p)) && SentryLend.sentTo(t.friend()) == null, "one that can't be sent stays on");
		end(h, t);
	}

	private static void brokenOff(GameTestHelper h, boolean repeaters, java.util.function.Consumer<IronManLendGameTests.Pair> what, boolean ownerStays) {
		IronManLendGameTests.Pair t = wearing(h, EraThree.SENTINEL);
		ServerPlayer p = t.owner();
		if (repeaters) {
			StarkGear.setGear(p, new ItemStack(IronManItems.MICRO_REPEATERS));
		}
		later(h, 5, () -> {
			lookAt(p, t.friend());
			send(p);
			later(h, 6, () -> {
				what.accept(t);
				later(h, 200, () -> {
					IronManSentryEntity s = only(h, p);
					h.assertTrue(s.phase() == IronManSentryEntity.PHASE_IDLE && !s.busy(), "in Sentry Mode: " + s.phase() + " " + s.busy() + " "
							+ s.position().subtract(p.position()) + " friend " + t.friend().position().subtract(p.position()) + " " + s.tripForTests());
					h.assertTrue(h.getLevel().noCollision(s, s.getBoundingBox().deflate(0.05)), "in open air");
					h.assertTrue(!ownerStays || s.position().distanceTo(p.position()) < 4, "by its owner");
					end(h, t);
				});
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void theFriendLeavesHalfway(GameTestHelper h) {
		brokenOff(h, false, t -> EraThreeTestKit.leave(h, t.friend()), true);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void theFriendLeavesHalfwayInParts(GameTestHelper h) {
		brokenOff(h, true, t -> EraThreeTestKit.leave(h, t.friend()), true);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void youLeaveHalfway(GameTestHelper h) {
		brokenOff(h, false, t -> EraThreeTestKit.leave(h, t.owner()), false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void youLeaveHalfwayInParts(GameTestHelper h) {
		brokenOff(h, true, t -> EraThreeTestKit.leave(h, t.owner()), false);
	}

	/** Parked where nothing ticks (past the simulation distance, or not loaded at all) it wakes up and comes all the same. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void theOneFarAwayComes(GameTestHelper h) {
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		ServerPlayer p = t.owner();
		h.onEachTick(() -> EraThreeTestKit.pump(h));
		var level = h.getLevel();
		java.util.UUID id = t.suit().getUUID();
		Vec3 far = p.position().add(0, 0, -300);
		int cx = net.minecraft.util.Mth.floor(far.x) >> 4, cz = net.minecraft.util.Mth.floor(far.z) >> 4;
		level.setChunkForced(cx, cz, true);
		later(h, 40, () -> {
			t.suit().moveTo(far.x, far.y, far.z, 0f, 0f);
			later(h, 60, () -> { // (it writes down where it stands)
				level.setChunkForced(cx, cz, false);
				later(h, 100, () -> {
					lookAt(p, t.friend());
					send(p);
					boolean[] done = { false };
					h.onEachTick(() -> {
						if (!done[0] && level.getEntity(id) instanceof IronManSentryEntity s && s.lending() && s.distanceTo(p) < 200) {
							done[0] = true;
							end(h, t);
						}
					});
				});
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void theyGetInAnotherSuitHalfway(GameTestHelper h) {
		brokenOff(h, false, t -> {
			com.projecthero.mod.ironman.TonyStark.grant(t.friend()); // without the power the armour would come straight off again
			EraThreeTestKit.wear(t.friend(), EraThree.WRAITH);
		}, true);
	}
}
