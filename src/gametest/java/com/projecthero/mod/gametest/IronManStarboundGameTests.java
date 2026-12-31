package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.lost;
import static com.projecthero.mod.gametest.EraThreeTestKit.mob;
import static com.projecthero.mod.gametest.EraThreeTestKit.near;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tap;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.EraThreeCommon;
import com.projecthero.mod.ironman.ability.era1.EraThreeMarks;
import com.projecthero.mod.ironman.ability.era1.EraThreeStarbound;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.OrbitalLanceEntity;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Era III: the Mk XIII Starbound -- the sweep, the beam from the sky, the blinks, the snap-back, the mark and the high watch. */
public class IronManStarboundGameTests implements FabricGameTest {
	private static final String SUIT = EraThree.STARBOUND;

	private static void roof(GameTestHelper h, boolean on) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 6, z), on ? Blocks.STONE : Blocks.AIR);
			}
		}
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void starCutterSweepsTheWholeFront(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		h.assertTrue(IronManSuits.byId(SUIT).altitudeCeiling() == 0.0 && IronManSuits.byId(SUIT).hazardImmune(), "no ceiling, no hazards");
		Mob left = mob(h, p.position().add(3, 0, 4)), mid = mob(h, p.position().add(0, 0, 5)), right = mob(h, p.position().add(-3, 0, 4));
		tap(p, AbilitySlot.SLOT_2, false);
		h.runAfterDelay(15, () -> {
			h.assertTrue(near(lost(left), 24) && near(lost(mid), 24) && near(lost(right), 24), "24 once each: " + lost(left) + " " + lost(mid) + " " + lost(right));
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void orbitalLanceBurnsUnderOpenSkyOnly(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		Mob m = mob(h, p.position().add(0, 0, 5));
		roof(h, true);
		float e = IronManEnergy.energy(p, SUIT);
		tap(p, AbilitySlot.SLOT_2, true);
		h.assertTrue(h.getLevel().getEntitiesOfClass(OrbitalLanceEntity.class, p.getBoundingBox().inflate(12)).isEmpty() && IronManEnergy.energy(p, SUIT) == e,
				"no lance under a roof, and nothing spent");
		roof(h, false);
		tap(p, AbilitySlot.SLOT_2, true);
		var lances = h.getLevel().getEntitiesOfClass(OrbitalLanceEntity.class, p.getBoundingBox().inflate(12));
		h.assertTrue(lances.size() == 1 && lances.get(0).position().distanceTo(m.position()) < 1.5, "on what he aims at");
		h.assertTrue(near(e - IronManEnergy.energy(p, SUIT), 70), "70 energy");
		h.runAfterDelay(25, () -> h.assertTrue(near(lost(m), 24), "12 every half second: " + lost(m)));
		h.runAfterDelay(EraThreeStarbound.LANCE_TICKS + 10, () -> {
			h.assertTrue(near(lost(m), 144), "6 s of it: " + lost(m));
			h.assertTrue(lances.get(0).isRemoved() && p.getHealth() == p.getMaxHealth(), "gone, and he is unhurt");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void blinkHasTwoCharges(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		Vec3 from = p.position();
		h.assertTrue(EraThreeStarbound.charges(p) == 2, "two to start with");
		tap(p, AbilitySlot.SLOT_3, false);
		h.assertTrue(p.position().z - from.z > 2 && EraThreeStarbound.charges(p) == 1, "forward, one left: " + p.position().subtract(from));
		h.assertTrue(EraThreeCommon.lit(TonyStark.state(p), SUIT, 3) == 1L, "and its key shows it");
		p.teleportTo(from.x, from.y, from.z);
		tap(p, AbilitySlot.SLOT_3, false);
		h.assertTrue(EraThreeStarbound.charges(p) == 0 && !TonyStark.abilityReady(p, SUIT, EraThreeStarbound.BLINK_ID), "both spent");
		p.teleportTo(from.x, from.y, from.z);
		tap(p, AbilitySlot.SLOT_3, false);
		h.assertTrue(p.position().distanceTo(from) < 0.1, "no third one");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void slingshotSnapsBackOnce(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		Vec3 from = p.position();
		float e = IronManEnergy.energy(p, SUIT);
		tap(p, AbilitySlot.SLOT_3, true);
		h.assertTrue(EraThreeStarbound.pointOut(p) && near(e - IronManEnergy.energy(p, SUIT), 20), "left, for 20");
		p.teleportTo(from.x + 2, from.y, from.z + 4);
		IronManEnergy.setEnergy(p, SUIT, 5f);
		tap(p, AbilitySlot.SLOT_3, true);
		h.assertTrue(p.position().distanceTo(from) < 0.6 && !EraThreeStarbound.pointOut(p), "back, even on an empty reactor");
		h.assertFalse(TonyStark.abilityReady(p, SUIT, EraThreeStarbound.POINT_ID), "now it recharges");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void starMarkIsHisAloneAndNoRoofSlowsTheReactor(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT), other = suited(h, SUIT);
		Mob m = mob(h, p.position().add(0, 0, 4));
		other.moveTo(p.getX() + 3, p.getY(), p.getZ());
		h.assertTrue(EraThreeCommon.cKeyForTests(p, 2), "C tapped");
		h.assertTrue(EraThreeMarks.factor(p, m) == 1.15f && EraThreeMarks.factor(other, m) == 1f, "15% more, from him only");
		roof(h, true);
		h.runAfterDelay(10, () -> { // the light under it settles first
			h.assertTrue(EraThreeCommon.regenFactor(p, SUIT) == 1f, "as fast as any suit under a roof: " + EraThreeCommon.regenFactor(p, SUIT));
			roof(h, false);
			leave(h, p);
			leave(h, other);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 260)
	public void parkedItHoversAndShootsTheMarkFirst(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		Mob near = mob(h, p.position().add(-2, 0, 4)), marked = mob(h, p.position().add(2, 0, 5));
		p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, marked.getEyePosition());
		h.assertTrue(EraThreeCommon.cKeyForTests(p, 2) && EraThreeMarks.live(p).contains(marked), "marked");
		IronManSentryEntity s = park(h, p);
		s.setMode(IronManSentryEntity.REGULAR);
		double floor = s.getY();
		h.runAfterDelay(10, () -> {
			h.assertTrue(s.getY() - floor < 1.0, "it waits while he stands there");
			p.teleportTo(p.getX() + 20, p.getY() + 5, p.getZ());
			p.setNoGravity(true);
		});
		h.runAfterDelay(120, () -> {
			h.assertTrue(s.getY() - floor > 2.0, "up on watch: " + (s.getY() - floor));
			h.assertTrue(lost(marked) > 20f && lost(near) == 0f, "the mark first: " + lost(marked) + " / " + lost(near));
			s.discard();
			leave(h, p);
			h.succeed();
		});
	}
}
