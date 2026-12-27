package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;
import static com.projecthero.mod.gametest.EraThreeTestKit.wear;

import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.StarkPlatformRegistry;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11: H with no suit on, all of it through {@link com.projecthero.mod.ironman.ability.IronManHKey} -- where the real key's edges arrive. (Tests that called the
 * Iron Man side directly passed while the router never let the key through.)
 */
public class IronManSuitKeyGameTests implements FabricGameTest {
	private static void tapH(ServerPlayer p, boolean shift) {
		EraThreeTestKit.tapH(p, shift);
	}

	/** Ghost Rider next to Tony Stark, which play itself never leaves a player with (the second Primary takes the first one's place). */
	private static void both(ServerPlayer p) {
		var stark = p.getAttached(com.projecthero.mod.attachment.ModAttachments.TONY_STARK_STATE).copy();
		GhostRider.grant(p);
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.TONY_STARK_STATE, stark);
	}

	private static IronManSentryEntity away(GameTestHelper h, IronManSentryEntity s, int x, int z) {
		BlockPos at = h.absolutePos(new BlockPos(x, 2, z));
		s.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		return s;
	}

	/** As the user had it: Ghost Rider first, then Tony Stark, a Mk XI parked near, nothing built on record. The suit comes and goes on. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void theKeyBringsAParkedSuitWithAnotherPowerHeld(GameTestHelper h) {
		ServerPlayer p = tony(h);
		TonyStark.revoke(p);
		GhostRider.grant(p);
		TonyStark.grant(p); // (takes Ghost Rider's place: one Primary power)
		wear(p, EraThree.SENTINEL);
		IronManSentryEntity s = away(h, park(h, p), 6, 6);
		tapH(p, false);
		h.assertTrue(s.calledIn() && "coming".equals(EraThreeCall.takeLastSaid(p)), "one tap and it takes off, and says so");
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, EraThree.SENTINEL) && !IronManSuitUpManager.inTransition(p), "worn");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theKeyStartsAFarCall(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		s.moveTo(s.getX(), s.getY() + 40, s.getZ() + EraThree.CALL_NEAR + 12); // (up in the open: another test may be standing there)
		tapH(p, false);
		String said = EraThreeCall.takeLastSaid(p);
		// off at once when the land it stands on is loaded; else that is loaded first (which of the two depends on where the test is put)
		h.assertTrue(s.calledIn() && "coming".equals(said) || EraThreeCall.onItsWay(p) && "coming_far".equals(said), "a far one sets off (called " + s.calledIn() + ", said " + said + ")");
		tapH(p, false);
		h.assertTrue("on_its_way".equals(EraThreeCall.takeLastSaid(p)), "pressing again says it is on its way");
		s.discard();
		leave(h, p);
		h.succeed();
	}

	/** Two parked, for every way a player can hold Tony Stark: the release must arrive even with no suit on record or another power held. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theKeyWithTwoParkedIsATapOrAHold(GameTestHelper h) {
		for (int way = 0; way < 3; way++) {
			ServerPlayer p = suited(h, EraThree.SENTINEL);
			if (way == 1) {
				both(p);
				h.assertTrue(GhostRider.hasPower(p) && TonyStark.hasPower(p), "both powers");
			}
			IronManSentryEntity a = away(h, park(h, p), 6, 6);
			a.tickCount = 500; // parked long before the other
			wear(p, EraThree.WRAITH);
			IronManSentryEntity b = away(h, park(h, p), 1, 6);
			if (way == 2) {
				TonyStark.markBuilt(p, com.projecthero.mod.ironman.suit.IronManSuits.byId(EraThree.WRAITH));
			}
			h.assertTrue(TonyStark.builtSuitIds(p).isEmpty() == (way != 2), way + ": the record");
			long now = p.level().getGameTime();
			com.projecthero.mod.ironman.ability.IronManHKey.press(p, false);
			h.assertTrue(!a.calledIn() && !b.calledIn(), way + ": the press waits");
			com.projecthero.mod.ironman.ability.IronManHKey.tick(p, now + com.projecthero.mod.ironman.ability.IronManHKey.HOLD_TICKS);
			h.assertTrue(com.projecthero.mod.ironman.suit.IronManSuitCall.hOptions(p).size() == 2, way + ": both on the list");
			com.projecthero.mod.ironman.ability.IronManHKey.release(p, false);
			h.assertTrue(!a.calledIn() && !b.calledIn(), way + ": and letting go of it calls nothing");
			tapH(p, false);
			h.assertTrue(b.calledIn() && !a.calledIn(), way + ": a tap calls the one parked last");
			a.discard();
			b.discard();
			leave(h, p);
		}
		h.succeed();
	}

	/** v0.18.11: the HUD's "CALL ARMOUR" is only up while the tap would bring a suit, Micro-Repeaters or not. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theHintIsUpOnlyWhileTheKeyCalls(GameTestHelper h) {
		for (boolean repeaters : new boolean[] { false, true }) {
			String way = repeaters ? "with Micro-Repeaters: " : "without: ";
			ServerPlayer p = tony(h);
			com.projecthero.mod.ironman.gear.StarkGear.setGear(p, repeaters ? new ItemStack(IronManItems.MICRO_REPEATERS) : ItemStack.EMPTY);
			withoutAnybodysRacks(p, () -> h.assertTrue(!hint(p), way + "nothing parked"));
			p.getInventory().add(new ItemStack(IronManItems.armor(EraThree.SENTINEL, net.minecraft.world.item.ArmorItem.Type.HELMET)));
			h.assertTrue(!hint(p), way + "a piece in the pack goes on, it is not called");
			p.getInventory().clearContent();
			wear(p, EraThree.SENTINEL);
			h.assertTrue(!hint(p), way + "in a suit");
			IronManSentryEntity s = away(h, park(h, p), 6, 6);
			h.assertTrue(hint(p), way + "one parked");
			s.setEnergy(IronManEnergy.capacity(EraThree.SENTINEL) * 0.01f);
			h.assertTrue(!hint(p), way + "too little charge to come");
			s.setEnergy(IronManEnergy.capacity(EraThree.SENTINEL));
			h.assertTrue(hint(p), way + "charged again");
			tapH(p, false);
			h.assertTrue(!hint(p), way + "on its way");
			s.discard();
			leave(h, p);
		}
		h.succeed();
	}

	/** With Micro-Repeaters a racked suit counts too, also one on a platform that is nobody's (H opens the list with it); somebody else's doesn't. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theHintCountsARackedSuitWithRepeaters(GameTestHelper h) {
		ServerPlayer p = tony(h);
		com.projecthero.mod.ironman.gear.StarkGear.setGear(p, new ItemStack(IronManItems.MICRO_REPEATERS));
		withoutAnybodysRacks(p, () -> {
			BlockPos rel = new BlockPos(6, 1, 6);
			h.setBlock(rel, com.projecthero.mod.ironman.IronManBlocks.IRON_MAN_SUIT_PLATFORM);
			var rack = (IronManSuitPlatformBlockEntity) h.getBlockEntity(rel);
			h.assertTrue(!hint(p), "an empty platform");
			for (var type : EraThreeTestKit.TYPES) {
				ItemStack piece = new ItemStack(IronManItems.armor("mark_9", type));
				IronManEnergy.stampStack(piece, IronManEnergy.capacity("mark_9"), IronManEnergy.maxIntegrity("mark_9"));
				rack.store(piece);
			}
			h.assertTrue(rack.owner().isEmpty() && hint(p) && com.projecthero.mod.ironman.suit.IronManSuitCall.hOptions(p).size() == 1, "nobody's platform");
			rack.bindTo(java.util.UUID.randomUUID());
			h.assertTrue(!hint(p), "somebody else's platform");
			rack.bindTo(p.getUUID());
			h.assertTrue(hint(p), "their own platform");
			rack.clearContent();
			h.setBlock(rel, net.minecraft.world.level.block.Blocks.STONE);
		});
		leave(h, p);
		h.succeed();
	}

	/**
	 * Other tests in the same world leave suits on platforms that are nobody's, and those are anybody's to call: {@code run} with all of them
	 * somebody else's, and nobody's again after it (within the one tick, so no other test sees it).
	 */
	private static void withoutAnybodysRacks(ServerPlayer p, Runnable run) {
		var level = p.serverLevel();
		var registry = StarkPlatformRegistry.get(level);
		var stranger = java.util.UUID.randomUUID();
		var racks = new java.util.ArrayList<IronManSuitPlatformBlockEntity>();
		int cx = p.getBlockX() >> 4, cz = p.getBlockZ() >> 4;
		for (int x = cx - 7; x <= cx + 7; x++) { // (one just placed is not in the registry yet)
			for (int z = cz - 7; z <= cz + 7; z++) {
				var chunk = level.getChunkSource().getChunkNow(x, z);
				if (chunk != null) {
					for (var e : chunk.getBlockEntities().values()) {
						if (e instanceof IronManSuitPlatformBlockEntity r && r.owner().isEmpty()) {
							racks.add(r);
						}
					}
				}
			}
		}
		racks.forEach(r -> r.bindTo(stranger));
		var records = registry.platformsFor(p.getUUID(), level.dimension());
		records.removeIf(e -> e.owner().isPresent());
		records.forEach(e -> registry.put(level, e.blockPos(), java.util.Optional.of(stranger), e.suitId(), e.pieceMask(), e.suitEnergy(), e.suitIntegrity(), e.partyWorn()));
		try {
			run.run();
		} finally {
			for (var r : racks) {
				registry.remove(level, r.getBlockPos()); // (a record keeps its owner otherwise)
				r.bindTo(null);
			}
			for (var e : records) {
				registry.remove(level, e.blockPos());
				registry.put(level, e.blockPos(), java.util.Optional.empty(), e.suitId(), e.pieceMask(), e.suitEnergy(), e.suitIntegrity(), e.partyWorn());
			}
		}
	}

	private static boolean hint(ServerPlayer p) {
		return com.projecthero.mod.ironman.suit.IronManSuitCall.wouldCall(p);
	}

	/** Whatever stops a call, there is a line for it. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theKeyIsNeverSilent(GameTestHelper h) {
		ServerPlayer p = tony(h);
		tapH(p, false);
		h.assertTrue("none".equals(EraThreeCall.takeLastSaid(p)), "nothing parked, nothing carried");
		tapH(p, true);
		h.assertTrue(EraThreeCall.takeLastSaid(p) == null, "with Shift it is the power selector's (nothing is lent out)");
		wear(p, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		s.setIntegrity(0f);
		tapH(p, false);
		h.assertTrue(!s.calledIn() && "wrecked".equals(EraThreeCall.takeLastSaid(p)), "a wrecked suit");
		s.setIntegrity(500f);
		s.setEnergy(IronManEnergy.capacity(EraThree.SENTINEL) * 0.01f);
		tapH(p, false);
		h.assertTrue(!s.calledIn() && "low_charge".equals(EraThreeCall.takeLastSaid(p)), "too little charge");
		s.setEnergy(IronManEnergy.capacity(EraThree.SENTINEL));
		s.moveTo(s.getX(), s.getY(), s.getZ() + 80);
		tapH(p, true);
		h.assertTrue(EraThreeCall.takeLastSaid(p) == null && !s.calledIn(), "Shift + a tap never calls it");
		s.discard();
		wear(p, EraThree.SENTINEL);
		IronManSentryEntity opening = IronManSentryEntity.deploy(p);
		tapH(p, false);
		h.assertTrue("not_ready".equals(EraThreeCall.takeLastSaid(p)) && !opening.calledIn(), "still stepping out of it");
		opening.discard();
		leave(h, p);
		h.succeed();
	}

	/** The Silver Centurion comes back on H too, and its mode is left alone. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void theKeyCallsTheCenturionBack(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_6");
		IronManSentryEntity s = park(h, p);
		h.assertTrue(s.centurion(), "the Silver Centurion");
		s.moveTo(p.getX(), p.getY(), p.getZ() + 2.5, 0f, 0f); // (behind them is the test's own wall)
		tapH(p, false);
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_6") && !IronManSuitUpManager.inTransition(p), "H: back in it");
			leave(h, p);
		});
	}

	/** Micro-Repeaters keep the key, and a carried suit still goes on. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theKeyStillPutsOnACarriedSuit(GameTestHelper h) {
		ServerPlayer p = tony(h);
		for (var t : EraThreeTestKit.TYPES) {
			p.getInventory().add(new ItemStack(IronManItems.armor("mark_6", t)));
		}
		tapH(p, false);
		h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_6"), "on at once");
		leave(h, p);
		h.succeed();
	}
}
