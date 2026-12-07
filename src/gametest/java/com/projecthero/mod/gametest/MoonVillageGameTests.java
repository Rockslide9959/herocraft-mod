package com.projecthero.mod.gametest;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.moonfolk.MoonfolkEntity;
import com.projecthero.mod.space.moonfolk.MoonfolkItems;
import com.projecthero.mod.space.moonfolk.MoonfolkJob;
import com.projecthero.mod.space.moonfolk.MoonfolkQuest;
import com.projecthero.mod.space.moonfolk.MoonfolkTrades;
import com.projecthero.mod.space.village.VillageBuilder;
import com.projecthero.mod.space.village.VillagePlan;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.trading.MerchantOffers;

/** v0.18.2: the Moon villages: can you walk everywhere, the trades, the Elder's trust and quest. */
public class MoonVillageGameTests implements FabricGameTest {
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void moonVillageIsWalkableAndWhole(GameTestHelper h) {
		for (int seed = 0; seed < 6; seed++) {
			int s = seed;
			VillageBuilder b = new VillageBuilder(seed * 7919L, 14, 58, seed * 0.7, 74, (x, z) -> 66 + (int) (4 * Math.sin((x + s) * 0.05) + 3 * Math.cos(z * 0.07)));
			// steps of one block at most: an ordinary jump, so nobody needs to fly in or out
			boolean[] seen = b.v.reach(b.start(), 2);
			h.assertTrue(b.v.reached(seen, b.mouth), "the crack in the ground is joined to the village, seed " + seed);
			h.assertTrue(b.v.reached(seen, b.lookout), "so is the look-out, seed " + seed);
			for (VillagePlan.Use u : VillagePlan.Use.values()) {
				h.assertFalse(b.plan.of(u).isEmpty(), "a place for " + u + ", seed " + seed);
			}
			for (VillagePlan.Spot p : b.plan.spots) {
				h.assertTrue(b.v.reached(seen, p.pos()), "everyone can get to " + p + ", seed " + seed);
			}
			for (MoonfolkJob j : MoonfolkJob.values()) {
				h.assertTrue(b.plan.people.stream().anyMatch(p -> p.job() == j), "there is a " + j + ", seed " + seed);
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void moonfolkTradesAndDiscount(GameTestHelper h) {
		for (MoonfolkJob j : new MoonfolkJob[] { MoonfolkJob.MINER, MoonfolkJob.AIR_KEEPER, MoonfolkJob.FARMER, MoonfolkJob.SMITH }) {
			MerchantOffers full = MoonfolkTrades.offers(j), hero = MoonfolkTrades.offers(j, null, true);
			h.assertTrue(full.size() >= 5, j + " has a list");
			int less = 0;
			for (int i = 0; i < full.size(); i++) {
				int a = full.get(i).getCostA().getCount(), c = hero.get(i).getCostA().getCount();
				h.assertTrue(c >= 1 && c <= a, j + " " + i + ": " + a + " -> " + c);
				less += a - c;
			}
			h.assertTrue(less > 0, j + " is cheaper for someone who beat the boss");
			int[] used = new int[full.size()];
			used[1] = full.get(1).getMaxUses();
			MerchantOffers sold = MoonfolkTrades.offers(j, used, false);
			h.assertTrue(sold.get(1).isOutOfStock() && !sold.get(2).isOutOfStock(), j + " can run out of one thing");
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void moonElderTrustAndQuest(GameTestHelper h) {
		MoonfolkQuest.State s = MoonfolkQuest.State.NEW;
		for (int i = 0; i < MoonfolkQuest.TRUST_NEEDED; i++) {
			h.assertFalse(s.welcome(), "not yet after " + i + " trades");
			s = s.trusted(1);
		}
		h.assertTrue(s.welcome(), "trusted after " + MoonfolkQuest.TRUST_NEEDED);
		h.assertFalse(s.trusted(-MoonfolkQuest.HIT_COST).welcome(), "hitting one of them costs trust");
		h.assertTrue(MoonfolkQuest.State.NEW.trusted(-5).trust() == 0, "never below nothing");
		s = s.handed(1).handed(4);
		h.assertFalse(s.horn(), "two of three is not enough");
		s = s.handed(2);
		h.assertTrue(s.horn(), "the third earns the horn");
		h.assertTrue(s.trusted(-MoonfolkQuest.KILL_COST).trusted(-MoonfolkQuest.KILL_COST).welcome(), "with the horn earned nobody is locked out");
		for (String id : MoonfolkQuest.ITEMS) {
			h.assertTrue(BuiltInRegistries.ITEM.containsKey(ProjectHeroMod.id(id)), id + " exists");
		}
		h.assertTrue(MoonfolkQuest.isMawCompass(MoonfolkQuest.mawCompass(BlockPos.ZERO)), "the compass knows itself");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void moonfolkStaysAndHornIsKept(GameTestHelper h) {
		@SuppressWarnings("unchecked")
		EntityType<MoonfolkEntity> type = (EntityType<MoonfolkEntity>) BuiltInRegistries.ENTITY_TYPE.get(ProjectHeroMod.id("moonfolk"));
		MoonfolkEntity e = h.spawn(type, new BlockPos(3, 2, 3));
		h.assertFalse(e.removeWhenFarAway(1e6), "they never despawn");
		h.assertTrue(MoonfolkItems.BONE_HORN.getDefaultInstance().getMaxStackSize() == 1 && !MoonfolkItems.BONE_HORN.getDefaultInstance().isDamageableItem(),
				"one horn, and it never wears out");
		e.discard();
		h.succeed();
	}
}
