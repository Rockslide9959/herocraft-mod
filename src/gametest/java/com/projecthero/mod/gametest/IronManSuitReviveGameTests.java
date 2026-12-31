package com.projecthero.mod.gametest;

import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryDuty;
import com.projecthero.mod.ironman.entity.SentryRevive;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.HouseParty;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadKnockdown;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** v0.18.11 (user): suits standing guard get their owner up, suits at a House Party their owner and squadmates. */
public class IronManSuitReviveGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	private static final String SUIT = EraThree.SENTINEL, SEVEN = com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SUIT;

	private static ServerPlayer player(GameTestHelper h, int x, int z) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.getInventory().clearContent();
		put(h, p, x, z);
		BlackPantherGameTests.noSpawnProtection(p);
		return p;
	}

	private static void put(GameTestHelper h, ServerPlayer p, int x, int z) {
		BlockPos at = h.absolutePos(new BlockPos(x, 2, z));
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		p.setOnGround(true);
	}

	private static ServerPlayer stark(GameTestHelper h) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		ServerPlayer p = player(h, 3, 1);
		TonyStark.grant(p);
		return p;
	}

	private static IronManSentryEntity guard(GameTestHelper h, ServerPlayer p, String suit) {
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, suit);
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
		IronManEnergy.setEnergy(p, suit, IronManEnergy.capacity(suit));
		IronManSentryEntity s = IronManSentryEntity.deploy(p);
		h.assertTrue(s != null, "stepped out");
		s.finishEjectForTests();
		return s;
	}

	private static void fatal(ServerPlayer p) {
		p.hurt(p.damageSources().generic(), 1000f);
	}

	private static float charge(IronManSentryEntity s) {
		return s.reactorCharge() / IronManEnergy.capacity(s.suitId());
	}

	private static void done(GameTestHelper h, ServerPlayer... players) {
		for (ServerPlayer p : players) {
			SquadKnockdown.clear(p);
			h.getLevel().getServer().getPlayerList().remove(p);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void aloneWithASuitInStayYouGetUpAgain(GameTestHelper h) {
		ServerPlayer p = stark(h);
		IronManSentryEntity s = guard(h, p, SUIT);
		put(h, p, 6, 6);
		h.assertTrue(SentryRevive.wouldHelp(p), "it could");
		fatal(p);
		h.assertTrue(SquadKnockdown.isKnocked(p) && p.isAlive(), "down, not dead");
		float before = charge(s);
		boolean[] knelt = { false };
		int[] last = { 0 };
		h.onEachTick(() -> {
			int now = SquadKnockdown.reviveProgress(p);
			if (now > 0 && last[0] > 0) {
				h.assertTrue(now - last[0] == SquadKnockdown.reviveStep(1), "as fast as one squadmate: " + (now - last[0]));
			}
			last[0] = now;
			knelt[0] |= s.kneeling() && s.distanceTo(p) < 3.5;
		});
		h.succeedWhen(() -> {
			h.assertTrue(!SquadKnockdown.isKnocked(p) && p.isAlive() && p.getHealth() > 6f, "up again; suit at " + s.distanceTo(p) + " " + s.tripForTests());
			h.assertTrue(knelt[0] && !s.kneeling(), "it knelt by them and got up");
			h.assertTrue(charge(s) < before - SentryRevive.COST + 0.1f, "it paid: " + before + " -> " + charge(s));
			h.assertTrue(s.mode() == IronManSentryEntity.REGULAR && !SentryRevive.able(s, p), "on guard as before, and not again for a while");
			s.discard();
			SquadKnockdown.clear(p);
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aSuitThatCantHelpIsNoHelp(GameTestHelper h) {
		ServerPlayer p = stark(h);
		IronManSentryEntity s = guard(h, p, SUIT);
		h.assertTrue(SentryRevive.able(s, p), "it can");
		ServerPlayer stranger = player(h, 5, 5);
		h.assertFalse(SentryRevive.able(s, stranger), "not for a stranger");
		s.switchOff(p, true);
		h.assertFalse(SentryRevive.able(s, p), "not powered down");
		s.switchOff(p, false);
		s.reviveAgainAt(p.level().getGameTime() + 50);
		h.assertFalse(SentryRevive.able(s, p), "not so soon again");
		s.reviveAgainAt(0);
		h.assertTrue(SentryRevive.able(s, p), "now it can");
		s.hurt(h.getLevel().damageSources().generic(), 1.0e6f);
		h.assertTrue(s.integrity() <= 0f && !SentryRevive.able(s, p), "not broken");
		fatal(p);
		h.assertTrue(!SquadKnockdown.isKnocked(p) && p.isDeadOrDying(), "then it is a death as ever");
		s.discard();
		done(h, p, stranger);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void whenItBreaksAnotherOneTakesOver(GameTestHelper h) {
		ServerPlayer p = stark(h);
		IronManSentryEntity a = guard(h, p, SUIT);
		put(h, p, 6, 2);
		IronManSentryEntity b = guard(h, p, SEVEN);
		put(h, p, 4, 6);
		fatal(p);
		h.assertTrue(SquadKnockdown.isKnocked(p), "down");
		IronManSentryEntity[] first = { null };
		h.onEachTick(() -> {
			if (first[0] == null) {
				first[0] = a.kneeling() ? a : b.kneeling() ? b : null;
				if (first[0] != null) {
					h.assertFalse(a.kneeling() && b.kneeling(), "one for each who is down");
					first[0].hurt(h.getLevel().damageSources().generic(), 1.0e6f);
				}
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(first[0] != null && !SquadKnockdown.isKnocked(p) && p.isAlive() && p.getHealth() > 6f, "the other one got them up");
			h.assertTrue(first[0].integrity() <= 0f && !first[0].kneeling(), "the broken one is out of it");
			a.discard();
			b.discard();
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void aPartySuitGetsASquadmateUpAndGoesOn(GameTestHelper h) {
		ServerPlayer p = stark(h);
		IronManSentryEntity s = guard(h, p, SUIT);
		ServerPlayer mate = player(h, 6, 6);
		SquadManager squads = SquadManager.get(h.getLevel().getServer());
		Squad squad = squads.create("rv" + p.getUUID().toString().substring(0, 8), p.getUUID());
		squads.addMember(squad, mate.getUUID());
		h.assertFalse(SentryRevive.able(s, mate), "on guard it is there for its owner only");
		StarkGear.setGear(p, new ItemStack(IronManItems.HOUSE_PARTY_PROTOCOL));
		h.assertTrue(HouseParty.start(p) == 1, "it comes to the party");
		h.assertTrue(SentryRevive.able(s, mate), "and there it is for squadmates too");
		fatal(mate);
		h.assertTrue(SquadKnockdown.isKnocked(mate), "down");
		boolean[] knelt = { false };
		h.onEachTick(() -> knelt[0] |= s.kneeling());
		h.succeedWhen(() -> {
			h.assertTrue(knelt[0] && !SquadKnockdown.isKnocked(mate) && mate.isAlive(), "up again");
			h.assertTrue(HouseParty.running(p) && s.duty() != null && s.duty().job() == SentryDuty.Job.PARTY, "the party goes on, with it");
			s.discard();
			squads.disband(squad);
			for (ServerPlayer x : new ServerPlayer[] { p, mate }) {
				HouseParty.leaving(x);
				h.getLevel().getServer().getPlayerList().remove(x);
			}
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void twoWhoAreDownGetASuitEach(GameTestHelper h) {
		ServerPlayer p = stark(h);
		IronManSentryEntity a = guard(h, p, SUIT);
		put(h, p, 6, 2);
		IronManSentryEntity b = guard(h, p, SEVEN);
		put(h, p, 2, 6);
		ServerPlayer mate = player(h, 6, 6);
		SquadManager squads = SquadManager.get(h.getLevel().getServer());
		Squad squad = squads.create("rx" + p.getUUID().toString().substring(0, 8), p.getUUID());
		squads.addMember(squad, mate.getUUID());
		StarkGear.setGear(p, new ItemStack(IronManItems.HOUSE_PARTY_PROTOCOL));
		h.assertTrue(HouseParty.start(p) == 2, "both come to the party");
		fatal(mate);
		fatal(p);
		h.assertTrue(SquadKnockdown.isKnocked(p) && SquadKnockdown.isKnocked(mate), "both down");
		boolean[] both = { false };
		h.onEachTick(() -> both[0] |= a.kneeling() && b.kneeling());
		h.succeedWhen(() -> {
			h.assertTrue(both[0], "one kneels by each of them");
			h.assertTrue(p.isAlive() && mate.isAlive() && !SquadKnockdown.isKnocked(p) && !SquadKnockdown.isKnocked(mate), "both up again");
			a.discard();
			b.discard();
			squads.disband(squad);
			for (ServerPlayer x : new ServerPlayer[] { p, mate }) {
				HouseParty.leaving(x);
				h.getLevel().getServer().getPlayerList().remove(x);
			}
		});
	}
}
