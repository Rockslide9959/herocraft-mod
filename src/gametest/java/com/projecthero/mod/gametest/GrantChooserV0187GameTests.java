package com.projecthero.mod.gametest;

import com.projecthero.mod.hero.GrantChoices;
import com.projecthero.mod.titanshifter.TitanShifter;
import com.projecthero.mod.titanshifter.TitanType;
import com.projecthero.mod.titanshifter.item.TitanShifterItems;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 (user: "if i use projecthero power grant to give myself saiyan or titan shifting then the menu to choose which
 * saiyan or titan should pop up"): the operator's {@code /projecthero power grant titan_shifter} opens the grant chooser and
 * leaves the choice pending until it is made; {@code <player> <titan>} names the Titan instead.
 */
public class GrantChooserV0187GameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
		p.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		return p;
	}

	private static void run(GameTestHelper helper, ServerPlayer p, String command) {
		var server = helper.getLevel().getServer();
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withEntity(p).withSuppressedOutput(), command);
	}

	/** The explicit-variant argument grants that Titan with nothing left to pick (every Titan, and the aliases). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theCommandCanNameTheTitan(GameTestHelper helper) {
		String[][] cases = { { "attack", "generic_titan" }, { "armored", "armored_titan" }, { "armoured", "armored_titan" },
				{ "female", "female_titan" }, { "beast", "beast_titan" } };
		for (String[] c : cases) {
			ServerPlayer p = mock(helper);
			run(helper, p, "projecthero power grant titan_shifter @s " + c[0]);
			helper.assertTrue(TitanShifter.isShifter(p), c[0] + ": granted Titan Shifting");
			helper.assertTrue(TitanShifter.selectedType(p) == TitanType.byId(c[1]), c[0] + ": the named Titan (got "
					+ TitanShifter.selectedType(p).id + ")");
			helper.assertFalse(GrantChoices.pending(p, TitanShifter.KEY), c[0] + ": no choice left pending");
		}
		helper.succeed();
	}

	/** An unknown Titan name is refused before anything is wiped. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void anUnknownTitanNameChangesNothing(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		helper.assertTrue(com.projecthero.mod.hulk.Hulk.grant(p), "Hulk first");
		run(helper, p, "projecthero power grant titan_shifter @s colossal");
		helper.assertTrue(com.projecthero.mod.hulk.Hulk.hasPower(p), "still Hulk");
		helper.assertFalse(TitanShifter.isShifter(p), "not a shifter");
		helper.assertFalse(GrantChoices.pending(p, TitanShifter.KEY), "nothing pending");
		helper.succeed();
	}

	/**
	 * The bare grant holds the Attack Titan and leaves the choice pending; a bad pick keeps it pending, a good one makes
	 * it once (a second pick is ignored).
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theBareGrantLeavesTheChoicePendingUntilPicked(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		run(helper, p, "projecthero power grant titan_shifter @s");
		helper.assertTrue(TitanShifter.isShifter(p), "the power is held straight away");
		helper.assertTrue(TitanShifter.selectedType(p) == TitanType.GENERIC_TITAN, "the Attack Titan until they pick");
		helper.assertTrue(GrantChoices.pending(p, TitanShifter.KEY), "the choice is pending");
		helper.assertTrue(GrantChoices.openAny(p), "and the menu can be reopened");
		helper.assertFalse(GrantChoices.choose(p, TitanShifter.KEY, "colossal"), "an unknown pick is refused");
		helper.assertTrue(GrantChoices.pending(p, TitanShifter.KEY), "still pending after a bad pick");
		helper.assertTrue(GrantChoices.choose(p, TitanShifter.KEY, "beast"), "picked the Beast Titan");
		helper.assertTrue(TitanShifter.selectedType(p) == TitanType.BEAST_TITAN, "now the Beast Titan");
		helper.assertTrue(TitanShifter.charges(p) == com.projecthero.mod.titanshifter.TitanCharges.max(TitanType.BEAST_TITAN),
				"with a full set of the Beast Titan's charges");
		helper.assertFalse(GrantChoices.pending(p, TitanShifter.KEY), "no longer pending");
		helper.assertFalse(GrantChoices.choose(p, TitanShifter.KEY, "female"), "a second pick does nothing");
		helper.assertTrue(TitanShifter.selectedType(p) == TitanType.BEAST_TITAN, "still the Beast Titan");
		helper.assertFalse(GrantChoices.openAny(p), "nothing to reopen");
		helper.succeed();
	}

	/** Losing the power drops the pending choice; a Titan Serum pick answers it too. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void thePendingChoiceEndsWithThePowerOrASerumPick(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		run(helper, p, "projecthero power grant titan_shifter @s");
		helper.assertTrue(GrantChoices.pending(p, TitanShifter.KEY), "pending after the grant");
		TitanShifter.revoke(p);
		helper.assertFalse(GrantChoices.pending(p, TitanShifter.KEY), "revoking clears it");

		ServerPlayer q = mock(helper);
		run(helper, q, "projecthero power grant titan_shifter @s");
		q.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TitanShifterItems.TITAN_SERUM));
		helper.assertTrue(TitanShifter.offerPick(q), "the serum's picker opens");
		helper.assertTrue(TitanShifter.choose(q, TitanType.FEMALE_TITAN), "re-forged with the serum");
		helper.assertTrue(TitanShifter.selectedType(q) == TitanType.FEMALE_TITAN, "the Female Titan");
		helper.assertFalse(GrantChoices.pending(q, TitanShifter.KEY), "the grant choice is answered too");
		helper.succeed();
	}

	/** Only powers with a registered choice take a variant: Titan Shifting and (v0.18.7) the Saiyan's path. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void onlyTitanShiftingHasAGrantChoiceToday(GameTestHelper helper) {
		helper.assertTrue(GrantChoices.has(TitanShifter.KEY), "Titan Shifting has one");
		helper.assertTrue(GrantChoices.has("saiyan") && GrantChoices.commandNames("saiyan").containsAll(java.util.List.of("goku", "vegeta")),
				"v0.18.7: the Saiyan has one too (Kakarot's path or the Prince's)");
		helper.assertTrue(GrantChoices.commandNames(TitanShifter.KEY).containsAll(java.util.List.of("attack", "armored", "female", "beast")),
				"the four Titans are named");
		helper.succeed();
	}
}
