package com.projecthero.mod.gametest;

import com.projecthero.mod.armor.ArmorRenderContext;
import com.projecthero.mod.armor.SuperheroArmorVisuals;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.item.ModItems;
import com.projecthero.mod.thorarmor.ThorArmorItems;
import com.projecthero.mod.thorarmor.ThorSuit;
import com.projecthero.mod.worthiness.Worthiness;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * v0.18.3: the Suit section of Thor's N screen -- the look of Thor's Armour (Classic / Infinity War / Thor (2012)), saved per
 * player, kept through death, synced to everyone, and only the look: the armour pieces stay the same items.
 */
public class ThorSuitV0183GameTests implements FabricGameTest {
	private static final String BATCH = "thor_suit_v0183";

	/** A worthy survival player holding Mjolnir: who Thor's N screen is for ({@code ThorWeaponSelection.ownsSelector}). */
	private static ServerPlayer thor(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL); // mock players start creative, which would skip every worthiness rule
		Worthiness.setScore(p, Worthiness.TEST_WORTHY_SCORE);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MJOLNIR));
		return p;
	}

	private static String setIdWorn(ServerPlayer p) {
		ArmorRenderContext.set(p);
		try {
			return ThorArmorItems.CHESTPLATE.armorSetId();
		} finally {
			ArmorRenderContext.clear();
		}
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
	public void aPickedSuitIsSavedAndChangesOnlyTheLook(GameTestHelper helper) {
		ServerPlayer p = thor(helper);
		helper.assertTrue(ThorSuit.of(p) == ThorSuit.CLASSIC, "everyone starts in the Classic suit");
		helper.assertTrue("thor".equals(setIdWorn(p)), "the Classic suit is the v0.17.7 look, unchanged");

		ThorSuit.handleRequest(p, ThorSuit.INFINITY_WAR.ordinal());
		helper.assertTrue(ThorSuit.of(p) == ThorSuit.INFINITY_WAR, "Infinity War is picked");
		helper.assertTrue(p.getAttachedOrElse(ModAttachments.THOR_SUIT, -1) == ThorSuit.INFINITY_WAR.ordinal(), "and saved on the player");
		helper.assertTrue("thor_infinity_war".equals(setIdWorn(p)), "the worn armour draws the Infinity War texture");
		helper.assertTrue("thor".equals(ThorArmorItems.CHESTPLATE.armorSetId()), "an armour item on its own (no wearer) stays Classic");

		ThorSuit.handleRequest(p, ThorSuit.THOR_2012.ordinal());
		helper.assertTrue("thor_2012".equals(setIdWorn(p)), "Thor (2012) draws its own texture");

		ThorSuit.handleRequest(p, ThorSuit.CLASSIC.ordinal());
		helper.assertFalse(p.hasAttached(ModAttachments.THOR_SUIT), "back to Classic stores nothing");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
	public void onlyThorCanPickAndBadRequestsChangeNothing(GameTestHelper helper) {
		ServerPlayer mortal = helper.makeMockServerPlayerInLevel();
		mortal.setGameMode(GameType.SURVIVAL);
		ThorSuit.handleRequest(mortal, ThorSuit.THOR_2012.ordinal());
		helper.assertFalse(mortal.hasAttached(ModAttachments.THOR_SUIT), "a player who is not Thor cannot pick a suit");

		ServerPlayer p = thor(helper);
		ThorSuit.handleRequest(p, ThorSuit.values().length);
		ThorSuit.handleRequest(p, -1);
		helper.assertFalse(p.hasAttached(ModAttachments.THOR_SUIT), "an out-of-range suit is refused");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
	public void theChoiceIsKeptThroughDeathAndSyncedAndEverySuitHasALook(GameTestHelper helper) {
		helper.assertTrue(ModAttachments.THOR_SUIT.isPersistent(), "saved with the player (relogging)");
		helper.assertTrue(ModAttachments.THOR_SUIT.copyOnDeath(), "kept through death");
		helper.assertTrue(ModAttachments.THOR_SUIT.isSynced(), "synced, so every player sees each Thor's suit");
		for (ThorSuit suit : ThorSuit.values()) {
			helper.assertTrue(SuperheroArmorVisuals.has(suit.setId()), suit + " has an armour visual");
			helper.assertTrue(ThorSuit.byOrdinal(suit.ordinal()) == suit, suit + " round-trips through its ordinal");
		}
		helper.assertTrue(ThorSuit.byOrdinal(99) == ThorSuit.CLASSIC, "an unknown saved value falls back to Classic");
		helper.assertTrue(ThorSuit.INFINITY_WAR.glowingEyes() && !ThorSuit.CLASSIC.glowingEyes() && !ThorSuit.THOR_2012.glowingEyes(),
				"only Infinity War has the glowing eyes");
		helper.succeed();
	}
}
