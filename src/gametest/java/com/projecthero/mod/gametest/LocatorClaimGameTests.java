package com.projecthero.mod.gametest;

import java.util.List;
import java.util.Optional;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.loot.LocatorClaims;
import com.projecthero.mod.loot.LocatorItem;
import com.projecthero.mod.loot.LocatorSearch;
import com.projecthero.mod.loot.LocatorTarget;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.8 (user): "each dungeon gets 1 locator". Two Locators lock onto two different places; a third finds nothing
 * (and stays unbound and kept); a bound Locator keeps its place; re-aiming frees the old place for others. The gametest
 * world is flat, so the search is a stand-in that honours the skip filter the way the real one does (nearest first).
 */
public class LocatorClaimGameTests implements FabricGameTest {
	private static final ResourceLocation VAULT = ProjectHeroMod.id("the_vault");

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void twoLocatorsFindTwoDifferentDungeons(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 here = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
		p.moveTo(here.x, here.y, here.z, 0f, 0f);
		BlockPos origin = p.blockPosition();
		// two dungeons, chunk-aligned so each has its own start chunk; A is nearer
		BlockPos a = new BlockPos(((origin.getX() >> 4) + 300) << 4, 64, (origin.getZ() >> 4) << 4);
		BlockPos b = new BlockPos(((origin.getX() >> 4) + 600) << 4, 64, (origin.getZ() >> 4) << 4);
		GlobalPos ga = GlobalPos.of(helper.getLevel().dimension(), a);
		GlobalPos gb = GlobalPos.of(helper.getLevel().dimension(), b);
		LocatorClaims claims = LocatorClaims.get(helper.getLevel().getServer());
		claims.release(ga);
		claims.release(gb);
		int before = claims.count();

		LocatorSearch.finder = (level, from, tier, skip) -> {
			for (BlockPos c : List.of(a, b)) {
				if (!skip.test(c)) {
					return Optional.of(new LocatorSearch.Found(c, VAULT));
				}
			}
			return Optional.empty();
		};
		try {
			ItemStack first = LocatorItem.forTier(4);
			ItemStack second = LocatorItem.forTier(4);
			helper.assertTrue(LocatorItem.locate(p, first) == LocatorItem.LocateResult.BOUND, "the first Locator binds");
			helper.assertTrue(LocatorItem.target(first).pos().orElseThrow().equals(ga), "to the nearest dungeon");
			helper.assertTrue(claims.isClaimed(ga), "which is now claimed");
			helper.assertTrue(LocatorItem.locate(p, second) == LocatorItem.LocateResult.BOUND, "the second Locator binds");
			helper.assertTrue(LocatorItem.target(second).pos().orElseThrow().equals(gb),
					"to a DIFFERENT dungeon (the next nearest), got " + LocatorItem.target(second).pos());
			helper.assertTrue(claims.count() == before + 2, "two claims");

			// a third finds nothing unclaimed: not bound, not used up
			ItemStack third = LocatorItem.forTier(4);
			helper.assertTrue(LocatorItem.locate(p, third) == LocatorItem.LocateResult.NOT_FOUND, "the third finds nothing unclaimed");
			helper.assertTrue(!LocatorItem.target(third).isBound() && third.getCount() == 1, "and stays unbound and kept");

			// a bound Locator used again keeps tracking its own dungeon (no re-search, no jump)
			p.setItemInHand(InteractionHand.MAIN_HAND, first);
			first.use(helper.getLevel(), p, InteractionHand.MAIN_HAND);
			helper.assertTrue(LocatorItem.target(first).pos().orElseThrow().equals(ga), "re-using the first keeps its dungeon");
			helper.assertTrue(claims.isClaimed(ga), "and its claim");

			// re-aiming with nothing else free keeps what it had
			helper.assertTrue(LocatorItem.locate(p, first) == LocatorItem.LocateResult.NOT_FOUND, "re-aim with nothing free fails");
			helper.assertTrue(LocatorItem.target(first).pos().orElseThrow().equals(ga) && claims.isClaimed(ga), "and keeps A");

			// the second's dungeon frees up: the first re-aims to it, and its old one becomes findable again
			claims.release(gb);
			helper.assertTrue(LocatorItem.locate(p, first) == LocatorItem.LocateResult.BOUND, "re-aim binds");
			LocatorTarget t = LocatorItem.target(first);
			helper.assertTrue(t.pos().orElseThrow().equals(gb), "to the free dungeon, not its own");
			helper.assertTrue(!claims.isClaimed(ga) && claims.isClaimed(gb), "the old dungeon is freed, the new one claimed");
			helper.assertTrue(LocatorItem.locate(p, third) == LocatorItem.LocateResult.BOUND
					&& LocatorItem.target(third).pos().orElseThrow().equals(ga), "so the third can now find it");
			helper.assertTrue(claims.claimAt(ga).orElseThrow().equals(VAULT), "claims remember the structure");
		} finally {
			LocatorSearch.finder = LocatorSearch.DEFAULT_FINDER;
			claims.release(ga);
			claims.release(gb);
		}
		helper.succeed();
	}
}
