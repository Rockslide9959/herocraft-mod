package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;

import java.util.UUID;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11, suiting up a squad mate: only a real mate, only a suit that stands ready; it takes their hits off its own integrity, lets
 * them out and goes home; its pieces never leave it and their own armour never moves, whoever dies, leaves or changes their mind.
 */
public class IronManLendGameTests implements FabricGameTest {
	record Pair(ServerPlayer owner, ServerPlayer friend, IronManSentryEntity suit, Squad squad, GameTestHelper h) {
		void end() {
			SquadManager.get(h.getLevel().getServer()).disband(squad);
			if (!suit.isRemoved()) {
				suit.discard();
			}
			leave(h, friend);
			leave(h, owner);
		}
	}

	static Pair pair(GameTestHelper h, String suitId) {
		ServerPlayer owner = suited(h, suitId);
		IronManSentryEntity s = park(h, owner);
		ServerPlayer friend = h.makeMockServerPlayerInLevel();
		friend.setGameMode(GameType.SURVIVAL);
		friend.getInventory().clearContent();
		Vec3 at = h.absoluteVec(new Vec3(4.5, 2, 5.5));
		friend.moveTo(at.x, at.y, at.z, 0f, 0f);
		friend.setOnGround(true);
		friend.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
		BlackPantherGameTests.noSpawnProtection(friend);
		SquadManager m = SquadManager.get(h.getLevel().getServer());
		Squad squad = m.create("lend" + owner.getUUID().toString().substring(0, 8), owner.getUUID());
		m.addMember(squad, friend.getUUID());
		return new Pair(owner, friend, s, squad, h);
	}

	static void whole(GameTestHelper h, Pair t) {
		h.assertTrue(t.suit.pieceCount() == 4 && !t.suit.isRemoved(), "all four pieces stay in the suit");
		h.assertTrue(t.friend.getItemBySlot(EquipmentSlot.CHEST).is(Items.LEATHER_CHESTPLATE) && !IronManArmor.wearingAnyIronMan(t.friend),
				"their own armour stays where it was");
	}

	static void untilWorn(GameTestHelper h, Pair t, Runnable then) {
		boolean[] done = { false };
		h.onEachTick(() -> {
			EraThreeTestKit.pump(h);
			if (!done[0] && !t.friend.isRemoved()) {
				whole(h, t);
				if (SentryLend.wornBy(t.friend) == t.suit) {
					done[0] = true;
					then.run();
				}
			}
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void itTakesTheirHitsLetsThemOutAndGoesHome(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		t.owner.setShiftKeyDown(true);
		t.owner.getInventory().setItem(t.owner.getInventory().selected, ItemStack.EMPTY);
		var click = net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker(); // one real click: with the point it hit, then without
		var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
		click.interact(t.owner, h.getLevel(), hand, t.friend, new net.minecraft.world.phys.EntityHitResult(t.friend));
		click.interact(t.owner, h.getLevel(), hand, t.friend, null);
		t.owner.setShiftKeyDown(false);
		h.assertTrue(SentryLend.sentTo(t.friend) == t.suit, "sent, and not called straight back");
		untilWorn(h, t, () -> {
			float before = t.suit.integrity(), hp = t.friend.getHealth();
			var hit = h.getLevel().damageSources().mobAttack(EraThreeTestKit.mob(h, h.absoluteVec(new Vec3(6.5, 2, 6.5))));
			t.friend.invulnerableTime = 0;
			t.friend.hurt(hit, 12f);
			float took = hp - t.friend.getHealth(); // v0.18.11 (user): through its armour, like its owner
			h.assertTrue(took > 0f && took < 8f, "its armour takes the most of it (" + took + " of 12)");
			float lost = 12f; // v0.18.11 (user): the suit takes the full hit
			h.assertTrue(Math.abs(before - lost - t.suit.integrity()) < 0.01f, "and its integrity loses all of it");
			t.friend.hurt(hit, 12f);
			h.assertTrue(Math.abs(before - lost - t.suit.integrity()) < 0.01f, "the same hit again at once costs nothing more");
			h.assertTrue(IronManDamage.onAllowDamage(t.friend, h.getLevel().damageSources().drown(), 2f), "it is no diving suit");
			h.assertTrue(SentryLend.use(t.owner, t.friend), "called back");
			h.assertTrue(t.suit.isOpen() && SentryLend.wornBy(t.friend) == null, "it opens");
			h.succeedWhen(() -> {
				h.assertTrue(t.suit.phase() == IronManSentryEntity.PHASE_IDLE && t.suit.position().distanceTo(t.friend.position()) < 4.0 && !t.suit.isNoGravity(), "on guard near them: " + t.suit.position().subtract(t.friend.position()));
				h.assertTrue(SentryLend.sentTo(t.friend) == null && !IronManSentryEntity.steppingIn(t.friend), "nothing left on them");
				h.assertTrue(t.suit.canLend(), "and can go again at once");
				whole(h, t);
				t.end();
			});
		});
	}

	/** v0.18.12 (user): the owner's HUD lists a suit that a squad mate wears, with that player's name. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void theOwnersHudListsIt(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		SentryLend.use(t.owner, t.friend);
		untilWorn(h, t, () -> {
			var rows = com.projecthero.mod.ironman.suit.HudSuits.find(t.owner).rows();
			h.assertTrue(rows.size() == 1 && rows.get(0).suitId().equals(EraThree.SENTINEL)
					&& rows.get(0).wearer().equals(t.friend.getGameProfile().getName()), "on the list, with who wears it: " + rows);
			t.end();
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void aHitThatBreaksItLetsThemOut(GameTestHelper h) {
		Pair t = pair(h, "mark_vii");
		SentryLend.use(t.owner, t.friend);
		untilWorn(h, t, () -> {
			t.suit.setIntegrity(1f);
			t.friend.invulnerableTime = 0;
			float hp = t.friend.getHealth();
			t.friend.hurt(h.getLevel().damageSources().generic(), 9f);
			h.assertTrue(t.suit.integrity() == 0f, "its integrity is used up");
			h.assertTrue(t.friend.getHealth() < hp, "and the hit lands");
			h.succeedWhen(() -> {
				h.assertTrue(SentryLend.sentTo(t.friend) == null && t.suit.phase() == IronManSentryEntity.PHASE_IDLE, "it has let them out and stays there");
				whole(h, t);
				t.end();
			});
		});
	}

	/** v0.18.11 (user): the same hit on a squad mate in a sent suit and on its owner in the same Mark costs both the same. */
	private static void sameHit(GameTestHelper h, String suitId) {
		Pair t = pair(h, suitId);
		SentryLend.use(t.owner, t.friend);
		untilWorn(h, t, () -> {
			ServerPlayer other = suited(h, suitId);
			BlackPantherGameTests.noSpawnProtection(other);
			other.setGameMode(GameType.SURVIVAL);
			for (var slot : com.projecthero.mod.ironman.entity.IronManSentryEntity.SLOTS) { // (nobody ticks a mock player: its armour never counts by itself)
				other.getItemBySlot(slot).forEachModifier(slot, (what, by) -> other.getAttribute(what).addOrUpdateTransientModifier(by));
			}
			EraThreeTestKit.later(h, 5, () -> {
				var src = h.getLevel().damageSources();
				var from = EraThreeTestKit.mob(h, h.absoluteVec(new Vec3(6.5, 2, 6.5)));
				Vec3 at = t.friend.position();
				other.moveTo(at.x, at.y, at.z, t.friend.getYRot(), t.friend.getXRot());
				for (var hit : java.util.List.of(src.mobAttack(from), src.explosion(from, from), src.inFire(), src.magic(), src.freeze(), src.fall(), src.drown())) {
					for (float size : new float[] { 6f, 15f }) {
						float[] health = new float[2], whole = new float[2];
						for (int i = 0; i < 2; i++) {
							ServerPlayer p = i == 0 ? other : t.friend;
							p.setHealth(p.getMaxHealth());
							p.setAbsorptionAmount(0f);
							p.invulnerableTime = 0;
							float full = i == 0 ? com.projecthero.mod.ironman.IronManEnergy.integrity(p, suitId) : t.suit.integrity();
							p.hurt(hit, size);
							health[i] = p.getMaxHealth() - p.getHealth();
							whole[i] = full - (i == 0 ? com.projecthero.mod.ironman.IronManEnergy.integrity(p, suitId) : t.suit.integrity());
						}
						String what = suitId + " " + hit.getMsgId() + " " + size + ": owner -" + health[0] + "/-" + whole[0] + ", squad mate -" + health[1] + "/-" + whole[1];
						h.assertTrue(Math.abs(health[0] - health[1]) < 0.02f && Math.abs(whole[0] - whole[1]) < 0.02f, what);
					}
				}
				whole(h, t);
				t.end();
				leave(h, other);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void theSameHitCostsAFriendWhatItCostsTheOwnerSentinel(GameTestHelper h) {
		sameHit(h, EraThree.SENTINEL);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void theSameHitCostsAFriendWhatItCostsTheOwnerCenturion(GameTestHelper h) {
		sameHit(h, "mark_6");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void theSameHitCostsAFriendWhatItCostsTheOwnerSpace(GameTestHelper h) {
		sameHit(h, "mark_vii");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void theSameHitCostsAFriendWhatItCostsTheOwnerInferno(GameTestHelper h) {
		sameHit(h, "mark_9");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void holdingSneakLeavesEarly(GameTestHelper h) {
		Pair t = pair(h, EraThree.STARBOUND);
		SentryLend.use(t.owner, t.friend);
		untilWorn(h, t, () -> {
			t.friend.setShiftKeyDown(true);
			h.succeedWhen(() -> {
				h.assertTrue(SentryLend.sentTo(t.friend) == null, "out");
				whole(h, t);
				t.end();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void aFriendWhoLeavesTheGameLeavesTheSuitWhole(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		UUID id = t.friend.getUUID();
		SentryLend.use(t.owner, t.friend);
		untilWorn(h, t, () -> {
			leave(h, t.friend);
			h.succeedWhen(() -> {
				h.assertTrue(!t.suit.lending() && t.suit.pieceCount() == 4 && !t.suit.isRemoved(), "the suit has everything");
				h.assertTrue(h.getLevel().getPlayerByUUID(id) == null && t.suit.stepperId() == -1, "and holds nobody");
				t.end();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void anOwnerWhoLeavesTheGameLetsTheFriendOut(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		SentryLend.use(t.owner, t.friend);
		untilWorn(h, t, () -> {
			leave(h, t.owner);
			h.succeedWhen(() -> {
				h.assertTrue(SentryLend.sentTo(t.friend) == null && !IronManSentryEntity.steppingIn(t.friend), "they are out");
				whole(h, t);
				t.end();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void onlyASquadMateAndOnlyAReadySuit(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		SquadManager m = SquadManager.get(h.getLevel().getServer());
		m.disband(t.squad);
		h.assertFalse(SentryLend.use(t.owner, t.friend), "a stranger");
		Squad again = m.create("lenb" + t.owner.getUUID().toString().substring(0, 8), t.owner.getUUID());
		m.addMember(again, t.friend.getUUID());
		t.suit.setIntegrity(0f);
		h.assertFalse(SentryLend.use(t.owner, t.friend), "a broken suit");
		t.suit.setIntegrity(500f);
		EraThreeTestKit.wear(t.friend, "mark_6");
		h.assertTrue(SentryLend.use(t.owner, t.friend) && SentryLend.sentTo(t.friend) == null, "somebody in a suit already: refused, with a word");
		m.disband(again);
		t.suit.discard();
		leave(h, t.friend);
		leave(h, t.owner);
		h.succeed();
	}
}
