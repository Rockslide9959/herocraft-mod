package com.projecthero.mod.gametest;

import com.projecthero.mod.flight.FlightLanding;
import com.projecthero.mod.flight.FlightTouchdown;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.kryptonian.Kryptonian;
import com.projecthero.mod.kryptonian.KryptonianFlight;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user: "when player flies into the ground they should stop flying"): the touchdown backstop
 * ({@link FlightTouchdown}) on top of every flight's own landing rule. Flying down into the ground ends the flight; hovering
 * just above it, rising off it and the take-off grace never do; creative flight is never touched.
 */
public class FlightTouchdownGameTests implements FabricGameTest {
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	private static ServerPlayer player(GameTestHelper h, BlockPos rel) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		BlockPos at = h.absolutePos(rel);
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		p.setNoGravity(true);
		return p;
	}

	private static ServerPlayer kryptonian(GameTestHelper h, BlockPos rel) {
		ServerPlayer p = player(h, rel);
		Kryptonian.grant(p);
		return p;
	}

	private static ServerPlayer tony(GameTestHelper h, BlockPos rel, String suit) {
		ServerPlayer p = player(h, rel);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, suit);
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
		return p;
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	/** Runs the backstop {@code n} times back to back (no flight's own tick in between). */
	private static void backstop(ServerPlayer p, int n) {
		for (int i = 0; i < n; i++) {
			FlightTouchdown.tick(p);
		}
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void flyingDownIntoTheGroundEndsTheFlight(GameTestHelper h) {
		ServerPlayer p = kryptonian(h, new BlockPos(2, 3, 2));
		p.setOnGround(false);
		KryptonianFlight.start(p);
		h.assertTrue(Kryptonian.isFlying(p), "flying");
		h.runAfterDelay(FlightLanding.LIFTOFF_GRACE_TICKS + 2, () -> {
			h.assertTrue(Kryptonian.isFlying(p), "airborne the whole time: still flying");
			// flew down into the floor: on the ground, the last move went down
			p.setOnGround(true);
			p.setKnownMovement(new Vec3(0.3, -0.6, 0.0));
			backstop(p, FlightTouchdown.STUCK_TICKS - 1);
			h.assertTrue(Kryptonian.isFlying(p), "the flight's own landing gets the first " + (FlightTouchdown.STUCK_TICKS - 1) + " ticks");
			backstop(p, 1);
			h.assertFalse(Kryptonian.isFlying(p), "still flying after touching down: the backstop lands it");
			h.assertFalse(p.getAbilities().flying, "and the player walks (vanilla flight off)");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void hoveringJustAboveTheGroundKeepsFlying(GameTestHelper h) {
		ServerPlayer p = kryptonian(h, new BlockPos(2, 2, 2));
		p.setOnGround(false);
		KryptonianFlight.start(p);
		h.runAfterDelay(FlightLanding.LIFTOFF_GRACE_TICKS + 2, () -> {
			// a hover a hair above the floor, or skimming over it sideways: never on the ground
			p.setOnGround(false);
			p.setKnownMovement(new Vec3(0.5, 0.0, 0.0));
			backstop(p, FlightTouchdown.STUCK_TICKS * 4);
			h.assertTrue(Kryptonian.isFlying(p), "hovering / skimming without touching: still flying");
			// on the ground but rising (taking off again)
			p.setOnGround(true);
			p.setKnownMovement(new Vec3(0.0, 0.4, 0.0));
			backstop(p, FlightTouchdown.STUCK_TICKS * 4);
			h.assertTrue(Kryptonian.isFlying(p), "rising off the ground: still flying");
			KryptonianFlight.stop(p, false);
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void takingOffFromTheGroundIsInsideTheGrace(GameTestHelper h) {
		ServerPlayer p = kryptonian(h, new BlockPos(2, 1, 2));
		p.setOnGround(true);
		p.setKnownMovement(Vec3.ZERO);
		KryptonianFlight.start(p);
		backstop(p, FlightTouchdown.STUCK_TICKS * 2);
		h.assertTrue(Kryptonian.isFlying(p), "standing on the block he jumped off, right after take-off: still flying");
		KryptonianFlight.stop(p, false);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void ironManSuitsLandOnTouchdownTheHulkbusterToo(GameTestHelper h) {
		ServerPlayer mk3 = tony(h, new BlockPos(1, 3, 1), "mark_iii");
		mk3.setOnGround(false);
		IronManFlight.setFlying(mk3, true);
		h.assertTrue(IronManFlight.isFlying(mk3), "Mk III flying");
		h.runAfterDelay(FlightLanding.LIFTOFF_GRACE_TICKS + 2, () -> {
			mk3.setOnGround(true);
			mk3.setKnownMovement(new Vec3(0.0, -0.5, 0.0));
			backstop(mk3, FlightTouchdown.STUCK_TICKS);
			h.assertFalse(IronManFlight.isFlying(mk3), "Mk III: touched down, the thrusters cut");
			h.assertFalse(mk3.getAbilities().flying || mk3.getAbilities().mayfly, "as switching it off by hand");
			// IronManFlight.land is the same landing for the Hulkbuster (its heavy landing comes off the slam)
			mk3.getInventory().clearContent();
			for (EquipmentSlot s : SLOTS) {
				mk3.setItemSlot(s, ItemStack.EMPTY);
			}
			leave(h, mk3);
			ServerPlayer hb = tony(h, new BlockPos(5, 3, 5), "mark_8");
			hb.setOnGround(false);
			IronManFlight.setFlying(hb, true);
			h.assertTrue(IronManFlight.isFlying(hb), "Hulkbuster flying");
			hb.setOnGround(true);
			hb.setKnownMovement(new Vec3(0.2, -0.8, 0.0));
			IronManFlight.land(hb);
			h.assertFalse(IronManFlight.isFlying(hb), "Hulkbuster: lands through the same path");
			leave(h, hb);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void creativeFlightIsNeverTouched(GameTestHelper h) {
		ServerPlayer p = player(h, new BlockPos(2, 1, 2));
		p.setGameMode(GameType.CREATIVE);
		p.getAbilities().flying = true;
		p.onUpdateAbilities();
		p.setOnGround(true);
		p.setKnownMovement(new Vec3(0.0, -0.5, 0.0));
		backstop(p, FlightTouchdown.STUCK_TICKS * 3);
		h.assertTrue(p.getAbilities().flying, "creative flight is the game's own: left alone");
		leave(h, p);
		h.succeed();
	}
}
