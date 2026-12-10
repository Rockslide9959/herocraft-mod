package com.projecthero.mod.gametest;

import com.projecthero.mod.omnitrix.Omnitrix;
import com.projecthero.mod.omnitrix.OmnitrixFeature;
import com.projecthero.mod.omnitrix.alien.Aliens;
import com.projecthero.mod.omnitrix.data.OmnitrixState;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.3 (user: "let players with recalibrated omnitrix transform into os aliens by adding the os aliens to the recalibrated omnitrix
 * please, but only when master control is unlocked with recal"): the prototype's ("OS") aliens on the Recalibrated Omnitrix only under
 * Master Control ({@link Aliens#osOnRecal}) -- refused without it (dial, wheel and a forced request alike), offered with it (hidden ones
 * too, after the Recal aliens, each once), a held-back alien still hidden, and losing Master Control as one turns the wearer back.
 */
public final class OmnitrixRecalOsGameTests implements FabricGameTest {
	private static ServerPlayer recal(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(3.5, 2, 3.5));
		p.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		helper.assertTrue(Omnitrix.grant(p, true), "the Recalibrated Omnitrix goes on");
		helper.assertTrue(Omnitrix.recalibrated(p), "recalibrated");
		return p;
	}

	private static boolean onDial(ServerPlayer p, String id) {
		return Aliens.playable(p).stream().anyMatch(a -> a.id().equals(id));
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void recalWithoutMasterControlRefusesOsAliens(GameTestHelper helper) {
		ServerPlayer p = recal(helper);
		helper.assertFalse(Omnitrix.masterControl(p), "no Master Control");
		helper.assertFalse(Aliens.osOnRecal(p), "no OS aliens");
		for (Aliens.Alien a : Aliens.dial(false)) {
			helper.assertFalse(onDial(p, a.id()), a.id() + ": not on the Recal dial / wheel without Master Control");
			helper.assertFalse(Aliens.available(p, a.id()), a.id() + ": not available");
			helper.assertFalse(Omnitrix.select(p, a.id()), a.id() + ": the dial payload is refused");
			helper.assertFalse(Omnitrix.masterSwitch(p, a.id()), a.id() + ": the wheel pick is refused");
		}
		// a forced request: the state says Heatblast (a hacked client / an old save) -- the server still will not transform into it
		OmnitrixState n = Omnitrix.state(p).copy();
		n.selected = Aliens.HEATBLAST.id();
		Omnitrix.save(p, n);
		Omnitrix.transform(p);
		helper.assertFalse(Aliens.HEATBLAST.id().equals(Omnitrix.active(p)), "no Heatblast on the Recal without Master Control");
		helper.assertTrue(Aliens.playable(p).size() == Aliens.dial(true).size(), "only the Recal roster: " + Aliens.playable(p).size());
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void recalWithMasterControlOffersEveryOsAlien(GameTestHelper helper) {
		ServerPlayer p = recal(helper);
		Omnitrix.setMasterControl(p, true);
		helper.assertTrue(Aliens.osOnRecal(p), "Master Control on the Recal: OS aliens");
		java.util.List<Aliens.Alien> dial = Aliens.playable(p);
		// the Recal aliens first, then every OS alien (hidden / unlockable ones too: Master Control is full access), each once
		int own = Aliens.dial(true).size();
		for (int i = 0; i < own; i++) {
			helper.assertTrue(dial.get(i).recalibrated(), "Recal aliens come first: " + dial.get(i).id());
		}
		for (Aliens.Alien a : Aliens.dial(false)) {
			helper.assertTrue(onDial(p, a.id()), a.id() + ": on the Recal dial under Master Control");
			helper.assertTrue(Aliens.available(p, a.id()), a.id() + ": available");
		}
		helper.assertTrue(dial.size() == own + Aliens.dial(false).size(), "every alien once: " + dial.size());
		helper.assertTrue(dial.stream().map(Aliens.Alien::id).distinct().count() == dial.size(), "no duplicates");
		helper.assertTrue(Aliens.hidden(Aliens.CANNONBOLT.id()) && !Aliens.found(p, Aliens.CANNONBOLT.id()) && onDial(p, Aliens.CANNONBOLT.id()),
				"Cannonbolt (hidden, not found) is offered too");
		// pick one and become it: the prototype's own kit
		helper.assertTrue(Omnitrix.select(p, Aliens.FOUR_ARMS.id()), "Four Arms selected on the Recal");
		helper.assertTrue(Omnitrix.transform(p), "transformed");
		helper.assertTrue(Aliens.FOUR_ARMS.id().equals(Omnitrix.active(p)), "he is Four Arms");
		// alien to alien on the wheel, into another OS alien
		helper.assertTrue(Omnitrix.masterSwitch(p, Aliens.XLR8.id()), "the wheel switches to XLR8");
		helper.assertTrue(Aliens.XLR8.id().equals(Omnitrix.active(p)), "he is XLR8");
		Omnitrix.revert(p, Omnitrix.Reason.SHIFT_V);
		Omnitrix.setMasterControl(p, false);
		Omnitrix.tick(p);
		helper.assertFalse(Aliens.osOnRecalWatch(p, Omnitrix.state(p).selected), "Master Control off: the dial moves off the OS alien");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void heldBackOsAlienStaysHiddenOnRecal(GameTestHelper helper) {
		ServerPlayer p = recal(helper);
		Omnitrix.setMasterControl(p, true);
		OmnitrixFeature.forcePrototypeAliensForTests(false);
		try {
			for (String id : OmnitrixFeature.HELD_ALIENS_0173) {
				helper.assertFalse(onDial(p, id), id + ": held back, not on the Recal dial even with Master Control");
				helper.assertFalse(Aliens.available(p, id), id + ": not available");
				helper.assertFalse(Omnitrix.select(p, id), id + ": refused");
			}
			helper.assertTrue(onDial(p, Aliens.HEATBLAST.id()), "an OS alien that is not held back is still offered");
		} finally {
			OmnitrixFeature.forcePrototypeAliensForTests(null);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void losingMasterControlAsAnOsAlienRevertsSafely(GameTestHelper helper) {
		ServerPlayer p = recal(helper);
		Omnitrix.setMasterControl(p, true);
		helper.assertTrue(Omnitrix.select(p, Aliens.HEATBLAST.id()), "Heatblast selected");
		helper.assertTrue(Omnitrix.transform(p), "transformed");
		helper.assertTrue(Aliens.HEATBLAST.id().equals(Omnitrix.active(p)), "he is Heatblast");
		Omnitrix.setMasterControl(p, false);
		Omnitrix.tick(p);
		helper.assertFalse(Omnitrix.state(p).transformed(), "Master Control gone: turned back to human");
		helper.assertTrue(Omnitrix.hasPower(p), "still wearing the watch");
		helper.assertTrue(Omnitrix.rechargeLeft(p) == 0, "the Recal's at-will turn-back: no recharge");
		helper.assertFalse(Aliens.osOnRecalWatch(p, Omnitrix.state(p).selected), "the dial is back on a Recal alien");
		helper.assertTrue(Aliens.available(p, Omnitrix.state(p).selected), "and it is one he can be");
		// a Recal alien is untouched by losing Master Control
		helper.assertTrue(Omnitrix.select(p, Aliens.SWAMPFIRE.id()), "Swampfire selected");
		helper.assertTrue(Omnitrix.transform(p), "transformed into Swampfire");
		Omnitrix.tick(p);
		helper.assertTrue(Aliens.SWAMPFIRE.id().equals(Omnitrix.active(p)), "a Recal alien stays");
		Omnitrix.revert(p, Omnitrix.Reason.SHIFT_V);
		helper.succeed();
	}
}
