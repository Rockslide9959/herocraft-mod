package com.projecthero.mod.gametest;

import com.projecthero.mod.space.mars.worm.MarsWorm;
import com.projecthero.mod.space.mars.worm.SandwormEntity;
import com.projecthero.mod.space.mars.worm.SandwormPart;
import com.projecthero.mod.space.mars.worm.SandwormSpine;
import com.projecthero.mod.space.mars.worm.SandwormSpine.Zone;
import com.projecthero.mod.space.mars.worm.WormData;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: what of the Sandworm can be hurt, and that its hit-boxes are where its body is. */
public class SandwormGameTests implements FabricGameTest {
	private static double gap(int i) {
		return (SandwormSpine.ring(i) + SandwormSpine.ring(i + 1)) / 2;
	}

	/** Lying along x, head to the west. */
	private static SandwormSpine line(Vec3 head) {
		SandwormSpine s = new SandwormSpine();
		s.reset(head, new Vec3(1, 0, 0));
		return s;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sandwormGapsAndMouthAreTheSoftSpots(GameTestHelper h) {
		SandwormSpine s = line(Vec3.ZERO);
		for (int i = 0; i < SandwormSpine.RINGS; i++) {
			double at = SandwormSpine.ring(i);
			h.assertTrue(s.ray(new Vec3(at, 0.5, -12), new Vec3(0, 0, 1), 40, true) == Zone.ARMOUR, "ring " + i + " is armour");
			if (i + 1 < SandwormSpine.RINGS) {
				for (double off = -0.5; off <= 0.5; off += 0.5) {
					h.assertTrue(s.ray(new Vec3(gap(i) + off, 12, 0.5), new Vec3(0, -1, 0), 40, true) == Zone.SOFT, "gap " + i + " is soft at " + off);
				}
			}
		}
		h.assertTrue(s.ray(new Vec3(gap(2), 4.2, -12), new Vec3(0, 0, 1), 40, true) == Zone.MISS, "a shot over its back misses");
		h.assertTrue(s.ray(new Vec3(-14, 0, 0), new Vec3(1, 0, 0), 40, true) == Zone.MOUTH, "straight into the open mouth");
		h.assertTrue(s.ray(new Vec3(-14, 0, 0), new Vec3(1, 0, 0), 40, false) == Zone.ARMOUR, "the closed jaws are armour");
		h.assertTrue(s.ray(new Vec3(20, 4.5, 0), new Vec3(-1, 0, 0), 60, true) != Zone.MOUTH, "not into the mouth from behind");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sandwormBoxesHoldTheWholeBody(GameTestHelper h) {
		SandwormSpine s = line(Vec3.ZERO);
		for (int i = 1; i <= 90; i++) { // up, over and down again
			double a = i / 90.0 * Math.PI;
			s.push(new Vec3(-18 + Math.cos(a) * 18, Math.sin(a) * 18, i * 0.1));
		}
		double len = SandwormSpine.LENGTH / 23;
		for (int i = 0; i < 23; i++) {
			AABB box = s.box(i * len, (i + 1) * len);
			for (double at = i * len; at <= (i + 1) * len; at += 0.4) {
				Vec3 up = s.up(at, 0), side = up.cross(s.way(at, 0));
				for (int k = 0; k < 8; k++) {
					Vec3 p = s.at(at).add(up.scale(Math.cos(k * Math.PI / 4) * SandwormSpine.radius(at) * 0.95)).add(side.scale(Math.sin(k * Math.PI / 4) * SandwormSpine.radius(at) * 0.95));
					h.assertTrue(box.inflate(0.35).contains(p), "the skin at " + at + " is inside its box");
				}
			}
			h.assertTrue(box.getXsize() < 10 && box.getYsize() < 10 && box.getZsize() < 10, "box " + i + " is no bigger than the body");
		}
		h.succeed();
	}

	private static void aim(ServerPlayer p, Vec3 from, Vec3 to) {
		Vec3 d = to.subtract(from);
		p.moveTo(from.x, from.y - p.getEyeHeight(), from.z, (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90, (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
		p.setYHeadRot(p.getYRot());
	}

	private static SandwormPart nearest(SandwormEntity w, Vec3 at) {
		return w.parts().stream().min(java.util.Comparator.comparingDouble(q -> q.getBoundingBox().getCenter().distanceToSqr(at))).orElseThrow();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "sandworm_hits")
	public void sandwormTakesDamageOnlyWhereItIsSoft(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 head = h.absoluteVec(new Vec3(4, 30, 4));
		SandwormEntity w = new SandwormEntity(MarsWorm.SANDWORM, h.getLevel());
		w.begin(BlockPos.containing(head), head, true, true);
		w.spine.reset(head, new Vec3(1, 0, 0));
		w.setNoAi(true);
		h.getLevel().addFreshEntity(w);
		w.hold(h.getLevel(), true);
		float full = w.getHealth();
		Vec3 ring = head.add(SandwormSpine.ring(1), 0, 0), soft = head.add(gap(1), 0, 0);
		aim(p, ring.add(0, 0, -5.5), ring);
		h.assertFalse(nearest(w, ring).hurt(p.damageSources().playerAttack(p), 20), "armour takes nothing");
		h.assertTrue(w.getHealth() == full, "not a scratch");
		aim(p, soft.add(0, 0, -5.5), soft);
		h.assertTrue(nearest(w, soft).hurt(p.damageSources().playerAttack(p), 20), "a gap does");
		float one = full - w.getHealth();
		h.assertTrue(one > 1, "it bleeds: " + one);
		// one blast reaching every box in the same tick is one hit
		w.invulnerableTime = 0;
		w.parts().forEach(q -> q.invulnerableTime = 0);
		float before = w.getHealth();
		var boom = p.damageSources().explosion(p, p);
		w.parts().forEach(q -> q.hurt(boom, 20));
		h.assertTrue(before - w.getHealth() > 0 && before - w.getHealth() < one, "one weakened hit, got " + (before - w.getHealth()));
		w.discard();
		h.assertTrue(w.parts().isEmpty(), "its boxes go with it");
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sandwormRewardsAreRemembered(GameTestHelper h) {
		WormData data = WormData.get(h.getLevel().getServer());
		java.util.UUID id = java.util.UUID.randomUUID();
		data.owe(java.util.List.of(id), 0);
		h.assertTrue(data.owed(id) == 1 && data.save(new CompoundTag(), h.getLevel().registryAccess()).getList("owed", 10).size() >= 1, "owed to somebody offline, and saved");
		h.succeed();
	}
}
