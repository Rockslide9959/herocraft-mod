package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.entity.BigHitboxes;
import com.projecthero.mod.space.eclipsetoad.EclipseToadEntity;
import com.projecthero.mod.space.eclipsetoad.EclipseToadPart;
import com.projecthero.mod.space.eclipsetoad.EclipseToads;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the Eclipse Toad. Every toad here has no AI (it would go for the mock players of the tests next door): the tests call what
 * it does by hand.
 */
public class EclipseToadGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = h.absoluteVec(new Vec3(4, 2, 4));
		p.moveTo(at.x, at.y, at.z, 0, 0);
		return p;
	}

	private static EclipseToadEntity toad(GameTestHelper h) {
		EclipseToadEntity e = EclipseToads.raise(h.getLevel(), h.absolutePos(new BlockPos(4, 2, 4)), 0);
		e.setNoAi(true);
		e.skipWake();
		return e;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyPhaseIsPlayedAndOneBlastIsOneHit(GameTestHelper h) {
		h.assertTrue(EclipseToadEntity.phaseFor(0.9f) == 1 && EclipseToadEntity.phaseFor(0.66f) == 2 && EclipseToadEntity.phaseFor(0.33f) == 3, "phases at 66% and 33%");
		EclipseToadEntity e = toad(h);
		ServerPlayer p = mock(h);
		h.assertTrue(e.hurt(e.damageSources().playerAttack(p), 90000), "hit");
		float share = e.getHealth() / e.getMaxHealth();
		h.assertTrue(e.isAlive() && Math.abs(share - 0.66f) < 0.01f, "a huge hit stops at phase 2, not " + share);
		h.assertTrue(e.fighters().contains(p.getUUID()), "the attacker counts as a fighter");
		e.discard();
		p.discard();
		h.succeed();
	}

	/** A swing from two and a half blocks off lands wherever it meets the body: all round and from above, in every clip. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void whatYouSeeIsWhatYouHit(GameTestHelper h) {
		EclipseToadEntity e = toad(h);
		int clip = 0;
		for (String name : EclipseToadEntity.clips()) {
			for (int k = 0; k < 2; k++) {
				float yaw = (clip * 2 + k) * 37f % 360;
				e.setYRot(yaw);
				e.hold(h.getLevel(), name, k == 0 ? 0.3f : 0.7f);
				List<AABB> boxes = e.parts().stream().map(Entity::getBoundingBox).toList();
				List<Vec3> all = e.skin().values().stream().flatMap(List::stream).toList();
				for (var bone : e.skin().entrySet()) {
					for (int i = clip % 5; i < bone.getValue().size(); i += 5) {
						Vec3 p = bone.getValue().get(i), in = e.position().subtract(p).multiply(1, 0, 1).normalize();
						for (Vec3 dir : new Vec3[] { in, new Vec3(0, -1, 0) }) {
							Vec3 eye = p.subtract(dir.scale(2.5)), reach = p.add(dir.scale(0.5));
							h.assertTrue(boxes.stream().anyMatch(b -> b.contains(eye) || b.clip(eye, reach).isPresent()), "a gap at the " + bone.getKey() + " in " + name + " at yaw " + yaw);
						}
					}
				}
				for (AABB b : boxes) {
					for (Direction d : Direction.values()) {
						Vec3 side = b.getCenter().add(d.getStepX() * b.getXsize() / 2, d.getStepY() * b.getYsize() / 2, d.getStepZ() * b.getZsize() / 2);
						double air = Math.sqrt(all.stream().mapToDouble(side::distanceToSqr).min().orElse(0));
						h.assertTrue(air < 4, "a box sticks " + air + " blocks out of it in " + name + " at yaw " + yaw);
					}
				}
			}
			clip++;
		}
		e.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyHitCountsAndEveryBlastOnce(GameTestHelper h) {
		EclipseToadEntity e = toad(h);
		e.hold(h.getLevel(), "idle", 0);
		ServerPlayer a = mock(h), b = mock(h), c = mock(h), d = mock(h);
		List<EclipseToadPart> parts = e.parts();
		float full = e.getHealth();
		e.hurt(e.damageSources().playerAttack(a), 40);
		float one = full - e.getHealth();
		h.assertTrue(one > 1, "a hit hurts: " + one);
		// an area attack that clears the hurt time of everything it reaches, strongest in the middle of its list
		float before = e.getHealth();
		for (int i = 0; i < parts.size(); i++) {
			parts.get(i).invulnerableTime = 0;
			parts.get(i).hurt(e.damageSources().playerAttack(b), i == 20 ? 40 : 20);
		}
		h.assertTrue(Math.abs(before - e.getHealth() - one) < one * 0.15f, "one blast is one hit, its strongest: " + (before - e.getHealth()) + ", not " + one);
		h.assertTrue(e.invulnerableTime == 20 && parts.stream().allMatch(p -> p.invulnerableTime == 20), "and leaves its hurt time running");
		// a rapid attack clears the hurt time of the box it hit; the next hit lands on another box
		parts.get(3).invulnerableTime = 0;
		before = e.getHealth();
		parts.get(30).hurt(e.damageSources().playerAttack(c), 40);
		h.assertTrue(Math.abs(before - e.getHealth() - one) < 0.1f, "the next hit counts in full, not " + (before - e.getHealth()));
		// six pellets in one tick
		before = e.getHealth();
		for (int i = 0; i < 6; i++) {
			Entity body = BigHitboxes.body(parts.get(i * 5));
			body.invulnerableTime = 0;
			body.hurt(e.damageSources().playerAttack(d), 40);
		}
		h.assertTrue(Math.abs(before - e.getHealth() - one * 6) < 0.5f, "six pellets are six hits, not " + (before - e.getHealth()) / one);
		// a lost box comes back
		parts.get(7).discard();
		e.hold(h.getLevel(), "idle", 0);
		h.assertTrue(e.parts().size() == parts.size() && e.parts().stream().allMatch(Entity::isAlive), "every box is there");
		e.discard();
		h.assertTrue(parts.stream().allMatch(Entity::isRemoved), "they go with it");
		for (ServerPlayer p : new ServerPlayer[] { a, b, c, d }) {
			p.discard();
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theRingCanBeJumped(GameTestHelper h) {
		Vec3 c = new Vec3(0, 64, 0);
		h.assertTrue(EclipseToadEntity.waveHits(c, 12, new Vec3(12, 64, 0), 64), "on the floor it hits");
		h.assertFalse(EclipseToadEntity.waveHits(c, 12, new Vec3(12, 65.4, 0), 64), "jumped");
		h.assertFalse(EclipseToadEntity.waveHits(c, 12, new Vec3(16, 64, 0), 64), "not there yet");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void swallowedPlayersAlwaysComeOut(GameTestHelper h) {
		EclipseToadEntity e = toad(h);
		ServerPlayer p = mock(h);
		ServerLevel level = h.getLevel();
		e.stomach().swallow(level, p);
		h.assertTrue(e.stomach().holds(p) && p.hasAttached(EclipseToads.SWALLOWED), "inside, with a way back");
		BlockPos floor = p.blockPosition().below();
		h.assertTrue(e.stomach().heart() != null, "there is a heart");
		// they land at a random angle around the heart: plain flesh or the foot of a rib, never bile, never in a wall
		Vec3 mid = e.stomach().heart().position();
		double out = p.position().subtract(mid).horizontalDistance();
		for (int deg = 0; deg < 360; deg++) {
			double a = Math.toRadians(deg);
			BlockPos feet = BlockPos.containing(mid.x + Math.cos(a) * out, p.getY(), mid.z + Math.sin(a) * out);
			BlockState under = level.getBlockState(feet.below());
			h.assertTrue(under.is(EclipseToads.FLESH) || under.is(EclipseToads.FLESH_FOLD), "standing on flesh at " + deg + ", not " + under);
			h.assertTrue(level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir(), "room to stand at " + deg);
		}
		e.sink(level);
		h.assertFalse(e.stomach().holds(p) || p.hasAttached(EclipseToads.SWALLOWED), "the fight ending lets everyone out");
		h.assertTrue(p.distanceToSqr(e) < 40 * 40, "next to the toad, not " + p.position());
		h.assertTrue(level.getBlockState(floor).isAir(), "the room is gone");
		e.discard();
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void burstingTheHeartHurtsIt(GameTestHelper h) {
		EclipseToadEntity e = toad(h);
		ServerPlayer p = mock(h);
		e.stomach().swallow(h.getLevel(), p);
		float before = e.getHealth();
		e.stomach().heart().hurt(e.damageSources().playerAttack(p), 5000);
		h.assertTrue(before - e.getHealth() > e.getMaxHealth() * 0.09f, "it lost " + (before - e.getHealth()));
		h.assertTrue(e.act() == EclipseToadEntity.Act.SPIT, "and throws up");
		e.discard();
		h.assertFalse(p.hasAttached(EclipseToads.SWALLOWED), "removing it lets everyone out");
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void everyFighterIsPaid(GameTestHelper h) {
		EclipseToadEntity e = toad(h);
		ServerPlayer a = mock(h), b = mock(h);
		e.fighters().add(a.getUUID());
		e.fighters().add(b.getUUID());
		e.kill();
		h.assertTrue(e.act() == EclipseToadEntity.Act.DEATH, "dying");
		h.succeedWhen(() -> {
			for (ServerPlayer p : new ServerPlayer[] { a, b }) {
				h.assertTrue(p.getInventory().contains(new ItemStack(EclipseToads.TOOTH)), "a tooth each");
			}
			e.discard();
			a.discard();
			b.discard();
		});
	}
}
