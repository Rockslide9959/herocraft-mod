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
import net.minecraft.world.level.Level;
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

	/** A locked dimension refuses a non-op's teleport (they stay where they are) and lets an op through. */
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
			h.assertTrue(DimensionLocks.refusal(p, Level.END) == null, "an op may enter");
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
