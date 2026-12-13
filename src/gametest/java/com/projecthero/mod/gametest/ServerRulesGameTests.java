package com.projecthero.mod.gametest;

import com.projecthero.mod.server.DimensionLocks;
import com.projecthero.mod.server.HeroBorders;
import com.projecthero.mod.server.ServerRulesData;
import com.projecthero.mod.server.ServerRulesText;
import com.projecthero.mod.space.SpaceDimensions;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 (user) server rules: per-dimension world borders and dimension locks. GameTestServer has no datapack dimensions, so
 * the Nether and the End stand in for the planets, and space is checked by its key. No test touches the Overworld's border
 * (every other test runs there).
 */
public class ServerRulesGameTests implements FabricGameTest {
	/** A border in the Nether is the Nether's own (vanilla collision and the wall use it), the Overworld keeps its own, and space can't have one. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void serverBorderPerDimensionNotSpace(GameTestHelper h) {
		MinecraftServer server = h.getLevel().getServer();
		ServerLevel nether = server.getLevel(Level.NETHER);
		h.assertTrue(nether != null, "the test server has a Nether");
		double owSize = server.overworld().getWorldBorder().getSize();
		try {
			h.assertTrue(HeroBorders.set(nether, new ServerRulesData.Border(1000, -2000, 100)), "the Nether takes a border");
			WorldBorder wb = nether.getWorldBorder();
			h.assertTrue(Math.abs(wb.getCenterX() - 1000) < 1e-6 && Math.abs(wb.getCenterZ() + 2000) < 1e-6, "centred where asked in Nether coordinates (the scale is undone): "
					+ wb.getCenterX() + ", " + wb.getCenterZ());
			h.assertTrue(Math.abs(wb.getSize() - 100) < 1e-6, "100 wide");
			h.assertTrue(wb.isWithinBounds(new BlockPos(1000, 64, -2000)) && wb.isWithinBounds(new BlockPos(1040, 64, -2000)), "inside is inside");
			h.assertFalse(wb.isWithinBounds(new BlockPos(1060, 64, -2000)) || wb.isWithinBounds(new BlockPos(1000, 64, -2060)), "past the edge is outside (vanilla collision stops you)");
			h.assertTrue(HeroBorders.active(nether) && HeroBorders.overrides(nether), "the Nether is kept inside and draws its own wall");
			h.assertTrue(Math.abs(server.overworld().getWorldBorder().getSize() - owSize) < 1e-6, "the Overworld's border didn't change");

			// pulled back in: from just outside (same height) and from far away (a teleport)
			Vec3 near = HeroBorders.pullInside(nether, wb, new Vec3(1052, 200, -2000), new AABB(-0.3, 0, -0.3, 0.3, 1.8, 0.3).move(1052, 200, -2000));
			h.assertTrue(wb.isWithinBounds(near.x, near.z) && near.x <= 1050 - 1.4 && Math.abs(near.z + 2000) < 1e-6, "just outside -> just inside: " + near);
			Vec3 far = HeroBorders.pullInside(nether, wb, new Vec3(5000, 200, 3000), new AABB(-0.3, 0, -0.3, 0.3, 1.8, 0.3).move(5000, 200, 3000));
			h.assertTrue(wb.isWithinBounds(far.x, far.z), "far outside -> inside: " + far);

			// arrivals from other dimensions are clamped inside
			var t = new net.minecraft.world.level.portal.DimensionTransition(nether, new Vec3(9000, 100, 9000), Vec3.ZERO, 0, 0,
					net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING);
			h.assertTrue(wb.isWithinBounds(HeroBorders.clampArrival(t).pos().x, HeroBorders.clampArrival(t).pos().z), "an arrival lands inside");
			h.assertTrue(HeroBorders.clampInside(nether, new BlockPos(9000, 70, 9000), 6).getX() <= 1050 - 7, "rocket spots are pulled inside with a margin");

			// space: never
			h.assertFalse(HeroBorders.allowed(SpaceDimensions.SPACE), "space can't have a border");
			h.assertTrue(HeroBorders.allowed(SpaceDimensions.MARS) && HeroBorders.allowed(SpaceDimensions.MOON) && HeroBorders.allowed(SpaceDimensions.ICY_MOON)
					&& HeroBorders.allowed(Level.END), "the planets and the End can");
		} finally {
			HeroBorders.set(nether, null);
		}
		h.assertFalse(HeroBorders.active(nether), "off again");
		h.assertTrue(Math.abs(nether.getWorldBorder().getSize() - server.overworld().getWorldBorder().getSize()) < 1e-6, "back to following the Overworld");
		h.succeed();
	}

	/**
	 * v0.18.7 bug: on a server with a vanilla /worldborder smaller than 40,000 the Galactus orbit copied it, its arena (x = 20,000
	 * and up) was outside, and every raider teleported there died of border damage at once. The orbit and the other instance
	 * dimensions never take the Overworld's border; the planets still do. Plain WorldBorders stand in for the levels.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void serverBorderNeverCoversInstanceArenas(GameTestHelper h) {
		WorldBorder ow = new WorldBorder();
		ow.setCenter(0, 0);
		ow.setSize(10000); // a typical SMP border
		for (int slot = 0; slot < 4; slot++) {
			WorldBorder orbit = new WorldBorder();
			HeroBorders.applyTo(com.projecthero.mod.galactus.orbit.GalactusOrbit.DIMENSION, 1.0, null, orbit, ow);
			BlockPos o = com.projecthero.mod.galactus.orbit.GalactusOrbit.origin(slot);
			int r = com.projecthero.mod.galactus.orbit.GalactusOrbit.HALF;
			h.assertTrue(orbit.isWithinBounds(o) && orbit.isWithinBounds(o.offset(r, 0, r)) && orbit.isWithinBounds(o.offset(-r, 0, -r)),
					"orbit slot " + slot + " arena is inside the orbit's border (size " + orbit.getSize() + ")");
			h.assertTrue(orbit.getDistanceToBorder(o.getX(), o.getZ()) > 0, "no border damage at the arena centre");
		}
		h.assertFalse(HeroBorders.allowed(com.projecthero.mod.galactus.orbit.GalactusOrbit.DIMENSION), "/heroborder refuses the orbit");
		h.assertTrue(HeroBorders.borderless(com.projecthero.mod.space.mars.trials.place.TrialsPlan.TRIALS)
				&& HeroBorders.borderless(com.projecthero.mod.hulk.HulkMind.DIMENSION)
				&& HeroBorders.borderless(com.projecthero.mod.speedforce.SpeedForceRealm.DIMENSION)
				&& HeroBorders.borderless(com.projecthero.mod.blackpanther.plane.PlaneRealm.DIMENSION)
				&& HeroBorders.borderless(com.projecthero.mod.shazam.journey.EternityRealm.DIMENSION)
				&& HeroBorders.borderless(com.projecthero.mod.omnitrix.alien.alienx.AlienXCouncil.DIMENSION), "every instance dimension is borderless");
		WorldBorder moon = new WorldBorder();
		HeroBorders.applyTo(SpaceDimensions.MOON, 1.0, null, moon, ow);
		h.assertTrue(Math.abs(moon.getSize() - 10000) < 1e-6, "the Moon still follows the Overworld");
		h.assertTrue(HeroBorders.allowed(SpaceDimensions.MOON) && !HeroBorders.borderless(Level.NETHER), "planets and the Nether keep borders");
		h.succeed();
	}

	/** A locked dimension refuses everyone's teleport (they stay where they are), ops too, and lets an op with /herolock bypass through. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void serverLockRefusesNonOps(GameTestHelper h) {
		MinecraftServer server = h.getLevel().getServer();
		ServerLevel end = server.getLevel(Level.END);
		h.assertTrue(end != null, "the test server has an End");
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		ServerLevel home = p.serverLevel();
		try {
			DimensionLocks.lock(server, Level.END, DimensionLocks.clock.getAsLong() + 3_600_000L);
			DimensionLocks.OP_OVERRIDE.put(p.getUUID(), false);
			h.assertTrue(DimensionLocks.refusal(p, Level.END) != null, "a non-op is refused");
			p.teleportTo(end, 0.5, 80, 0.5, 0, 0);
			h.assertTrue(p.level() == home, "...and stays where they were");
			h.assertTrue(DimensionLocks.refusal(p, Level.NETHER) == null, "other dimensions stay open");

			DimensionLocks.OP_OVERRIDE.put(p.getUUID(), true);
			h.assertTrue(DimensionLocks.refusal(p, Level.END) != null, "an op is refused too (v0.18.2 fix)");
			h.assertTrue(DimensionLocks.toggleBypass(p) && DimensionLocks.refusal(p, Level.END) == null, "an op with /herolock bypass may enter");
			h.assertFalse(DimensionLocks.toggleBypass(p), "the bypass toggles off");
			h.assertTrue(DimensionLocks.refusal(p, Level.END) != null, "...and the op is refused again");
			DimensionLocks.toggleBypass(p);
			DimensionLocks.OP_OVERRIDE.put(p.getUUID(), false);
			h.assertTrue(DimensionLocks.refusal(p, Level.END) != null, "the bypass only works for ops");
			DimensionLocks.BYPASS.clear();
			DimensionLocks.bypassing(() -> {
			}); // nothing leaks out of a bypass
			DimensionLocks.OP_OVERRIDE.put(p.getUUID(), false);
			h.assertTrue(DimensionLocks.refusal(p, Level.END) != null, "the bypass ended");
			h.assertFalse(DimensionLocks.lockable(Level.OVERWORLD), "the Overworld can't be locked");
		} finally {
			DimensionLocks.unlock(server, Level.END);
			DimensionLocks.OP_OVERRIDE.remove(p.getUUID());
		}
		h.assertTrue(DimensionLocks.refusal(p, Level.END) == null, "unlocked: open to everyone");
		h.succeed();
	}

	/** v0.18.2 (user): fire in an obsidian frame makes no portal while the Nether is locked, and does again once it opens. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void serverLockedNetherCantBeLit(GameTestHelper h) {
		MinecraftServer server = h.getLevel().getServer();
		for (int x = 0; x <= 3; x++) {
			h.setBlock(new BlockPos(x, 1, 1), Blocks.OBSIDIAN);
			h.setBlock(new BlockPos(x, 5, 1), Blocks.OBSIDIAN);
		}
		for (int y = 2; y <= 4; y++) {
			h.setBlock(new BlockPos(0, y, 1), Blocks.OBSIDIAN);
			h.setBlock(new BlockPos(3, y, 1), Blocks.OBSIDIAN);
		}
		BlockPos fire = new BlockPos(1, 2, 1);
		try {
			DimensionLocks.lock(server, Level.NETHER, ServerRulesData.FOREVER);
			h.setBlock(fire, Blocks.FIRE);
			for (int x = 1; x <= 2; x++) {
				for (int y = 2; y <= 4; y++) {
					h.assertFalse(h.getBlockState(new BlockPos(x, y, 1)).is(Blocks.NETHER_PORTAL), "locked: no portal at " + x + "," + y);
				}
			}
		} finally {
			DimensionLocks.unlock(server, Level.NETHER);
		}
		h.setBlock(fire, Blocks.AIR);
		h.setBlock(fire, Blocks.FIRE);
		h.assertTrue(h.getBlockState(new BlockPos(2, 4, 1)).is(Blocks.NETHER_PORTAL), "open again: the same frame lights (it's a real frame)");
		for (int x = 1; x <= 2; x++) {
			for (int y = 2; y <= 4; y++) {
				h.setBlock(new BlockPos(x, y, 1), Blocks.AIR);
			}
		}
		h.succeed();
	}

	/** v0.18.2 (user): an Eye of Ender does nothing on a frame while the End is locked and isn't used up; once open it goes in. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void serverLockedEndTakesNoEye(GameTestHelper h) {
		MinecraftServer server = h.getLevel().getServer();
		BlockPos rel = new BlockPos(2, 2, 2);
		h.setBlock(rel, Blocks.END_PORTAL_FRAME);
		BlockPos abs = h.absolutePos(rel);
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ENDER_EYE, 3));
		var hit = new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false);
		try {
			DimensionLocks.lock(server, Level.END, ServerRulesData.FOREVER);
			Items.ENDER_EYE.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit));
			h.assertFalse(h.getBlockState(rel).getValue(EndPortalFrameBlock.HAS_EYE), "locked: the frame stays empty");
			h.assertTrue(p.getMainHandItem().getCount() == 3, "locked: the eye isn't used up");
		} finally {
			DimensionLocks.unlock(server, Level.END);
		}
		Items.ENDER_EYE.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit));
		h.assertTrue(h.getBlockState(rel).getValue(EndPortalFrameBlock.HAS_EYE), "open: the eye goes in");
		h.assertTrue(p.getMainHandItem().getCount() == 2, "open: one eye used");
		h.succeed();
	}

	/** v0.18.2 (user): a locked space caps the height just under the way up (Overworld 3000, planets 1000) and lifts when it opens. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void serverLockedSpaceCapsHeight(GameTestHelper h) {
		MinecraftServer server = h.getLevel().getServer();
		double cap = DimensionLocks.spaceCap(Level.OVERWORLD);
		h.assertTrue(cap < 3000 && cap > 2980, "Overworld cap just under Y 3000: " + cap);
		h.assertTrue(DimensionLocks.spaceCap(SpaceDimensions.MARS) < SpaceDimensions.PLANET_CEILING, "planets cap under their way up");
		h.assertTrue(Double.isNaN(DimensionLocks.spaceCap(Level.NETHER)), "no cap where there's no way up");
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		try {
			DimensionLocks.lock(server, SpaceDimensions.SPACE, ServerRulesData.FOREVER);
			p.teleportTo(p.getX(), 3010, p.getZ());
			p.setDeltaMovement(0, 1.5, 0);
			p.fallDistance = 40;
			h.assertTrue(DimensionLocks.capHeight(p), "the cap acts");
			h.assertTrue(p.getY() <= cap + 1e-6, "pushed down to the cap: " + p.getY());
			h.assertTrue(p.getDeltaMovement().y <= 0, "no more climbing");
			h.assertTrue(p.fallDistance == 0, "no fall damage from it");
			p.teleportTo(p.getX(), 100, p.getZ());
			h.assertFalse(DimensionLocks.capHeight(p), "low down: nothing happens");
		} finally {
			DimensionLocks.unlock(server, SpaceDimensions.SPACE);
		}
		p.teleportTo(p.getX(), 3010 - 20, p.getZ());
		p.setDeltaMovement(0, 1.5, 0);
		h.assertFalse(DimensionLocks.capHeight(p), "open: the cap is gone");
		h.succeed();
	}

	/** A timed lock opens on time: a fake clock steps past the opening and the next lock tick opens it. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void serverTimedLockOpensOnTime(GameTestHelper h) {
		MinecraftServer server = h.getLevel().getServer();
		long[] now = { 1_000_000L };
		var real = DimensionLocks.clock;
		DimensionLocks.clock = () -> now[0];
		try {
			DimensionLocks.lock(server, Level.END, now[0] + ServerRulesText.parseDuration("2h"));
			h.assertTrue(DimensionLocks.locked(server, Level.END), "locked for 2 h");
			now[0] += 3_600_000L; // one hour on
			DimensionLocks.tick(server);
			h.assertTrue(DimensionLocks.locked(server, Level.END) && ServerRulesData.get(server).lockedUntil(Level.END.location()) != null, "still locked after 1 h");
			now[0] += 3_600_000L; // the second hour: due now
			DimensionLocks.tick(server);
			h.assertFalse(DimensionLocks.locked(server, Level.END), "open at 2 h");
			h.assertTrue(ServerRulesData.get(server).lockedUntil(Level.END.location()) == null, "the lock is gone from the save");
		} finally {
			DimensionLocks.clock = real;
			DimensionLocks.unlock(server, Level.END);
		}
		// the duration words
		h.assertTrue(ServerRulesText.parseDuration("2d") == 2 * 86_400_000L && ServerRulesText.parseDuration("6h") == 6 * 3_600_000L
				&& ServerRulesText.parseDuration("1d12h") == 36 * 3_600_000L && ServerRulesText.parseDuration("30m") == 1_800_000L, "2d / 6h / 1d12h / 30m");
		h.assertTrue(ServerRulesText.parseDuration("abc") < 0 && ServerRulesText.parseDuration("5") < 0 && ServerRulesText.parseDuration("") < 0, "nonsense is refused");
		h.succeed();
	}
}
