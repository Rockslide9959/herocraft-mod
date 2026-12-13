package com.projecthero.mod.gametest;

import com.projecthero.mod.titan.TitanBody;
import com.projecthero.mod.titan.entity.TitanEntity;
import com.projecthero.mod.titan.entity.TitanEntityTypes;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the Titan boss's body hit-boxes. Rays (vanilla's crosshair search and its projectile search, which every
 * arrow and most powers use) must meet the posed head and fists -- which stuck out of the old single box and could
 * not be hit -- and must miss the empty corner of the old box beside its waist. Geometry only: the Titan is posed and
 * discarded in the same tick (it never ticks inside the 8x8 cage).
 */
public class TitanBodyHitboxGameTests implements FabricGameTest {
	/** The old box's half-width: vanilla zombie 0.6 x SCALE. */
	private static final double OLD_HALF = TitanEntity.REACH_WIDTH / 2.0;

	private static TitanEntity titan(GameTestHelper helper) {
		TitanEntity titan = TitanEntityTypes.TITAN.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(4.5, 2.0, 4.5));
		titan.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		titan.yBodyRot = 0.0f;
		titan.yHeadRot = 0.0f;
		titan.setNoAi(true);
		helper.getLevel().addFreshEntity(titan);
		return titan;
	}

	private static TitanBody.Box box(TitanEntity titan, TitanBody.Part part) {
		TitanBody.Box[] boxes = titan.bodyBoxes();
		return boxes == null ? null : boxes[part.ordinal()];
	}

	/** Vanilla's projectile search (arrows, tridents, thrown items, projectile powers). */
	private static EntityHitResult projectileRay(TitanEntity titan, Vec3 from, Vec3 to) {
		return ProjectileUtil.getEntityHitResult(titan.level(), null, from, to, new AABB(from, to).inflate(1.0),
				e -> e instanceof LivingEntity, 0.3f);
	}

	/** Vanilla's crosshair search (melee aim and look-vector powers). */
	private static EntityHitResult crosshairRay(Entity shooter, Vec3 from, Vec3 to) {
		return ProjectileUtil.getEntityHitResult(shooter, from, to, new AABB(from, to).inflate(1.0),
				e -> e instanceof LivingEntity && e != shooter, from.distanceToSqr(to) + 1.0);
	}

	/** A ray at {@code target} from 7 blocks away, coming in level from {@code dir}. */
	private static Vec3[] rayAt(Vec3 target, Vec3 dir) {
		Vec3 d = new Vec3(dir.x, 0, dir.z).normalize();
		return new Vec3[] {target.add(d.scale(7.0)), target.subtract(d.scale(0.5))};
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void headAndFistsTakeHitsTheOldBoxCouldNot(GameTestHelper helper) {
		TitanEntity titan = titan(helper);
		try {
			helper.assertTrue(TitanBody.available(), "the Titan's model/animations must load for its body boxes");
			helper.assertTrue(Math.abs(titan.getBbWidth() - TitanEntity.BODY_WIDTH) < 1.0e-3,
					"the vanilla box is fitted to the hips and legs, got " + titan.getBbWidth());
			helper.assertTrue(Math.abs(titan.getBbHeight() - 18.0f) < 0.05f, "still 18 tall, got " + titan.getBbHeight());
			Player shooter = helper.makeMockPlayer(GameType.SURVIVAL);
			AABB oldBox = new AABB(titan.getX() - OLD_HALF, titan.getY(), titan.getZ() - OLD_HALF,
					titan.getX() + OLD_HALF, titan.getY() + 18.0, titan.getZ() + OLD_HALF);
			for (TitanBody.Part part : new TitanBody.Part[] {TitanBody.Part.FIST_R, TitanBody.Part.FIST_L, TitanBody.Part.HEAD}) {
				TitanBody.Box b = box(titan, part);
				// come in from the side the part sticks out on (fists) or from the front (head)
				Vec3 out = b.center().subtract(titan.position());
				Vec3 dir = part == TitanBody.Part.HEAD ? new Vec3(0, 0, 1) : out;
				if (part != TitanBody.Part.HEAD) {
					helper.assertFalse(oldBox.contains(b.center()), part + " sits outside the old box, which is why it was unhittable");
				}
				Vec3[] ray = rayAt(b.center(), dir);
				EntityHitResult p = projectileRay(titan, ray[0], ray[1]);
				helper.assertTrue(p != null && p.getEntity() == titan, "an arrow at the " + part + " hits the Titan");
				shooter.setPos(ray[0].x, ray[0].y - shooter.getEyeHeight(), ray[0].z);
				EntityHitResult c = crosshairRay(shooter, ray[0], ray[1]);
				helper.assertTrue(c != null && c.getEntity() == titan, "aiming at the " + part + " picks the Titan");
				helper.assertTrue(titan.reachBounds().inflate(0.01).contains(b.center()),
						"the server's reach check covers the " + part);
			}
			helper.succeed();
		} finally {
			titan.discard();
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theOldBoxsEmptyCornerMisses(GameTestHelper helper) {
		TitanEntity titan = titan(helper);
		try {
			AABB oldBox = new AABB(titan.getX() - OLD_HALF, titan.getY(), titan.getZ() - OLD_HALF,
					titan.getX() + OLD_HALF, titan.getY() + 18.0, titan.getZ() + OLD_HALF);
			int empty = 0;
			int checked = 0;
			for (int sx = -1; sx <= 1; sx += 2) {
				for (int sz = -1; sz <= 1; sz += 2) {
					for (int y = 1; y <= 17; y++) {
						Vec3 corner = titan.position().add(sx * (OLD_HALF - 0.25), y, sz * (OLD_HALF - 0.25));
						Vec3 from = corner.add(sx * 1.5, 0, sz * 1.5);
						if (!oldBox.inflate(0.3).clip(from, corner).isPresent()) {
							continue;
						}
						checked++;
						if (titan.clipBody(from, corner, 0.3, false) != null) {
							continue; // a body part really is there (a thigh, the hump...)
						}
						empty++;
						EntityHitResult hit = projectileRay(titan, from, corner);
						helper.assertTrue(hit == null, "a shot into the empty corner at " + corner.subtract(titan.position())
								+ " must miss (the old box took it), got " + (hit == null ? null : hit.getEntity()));
					}
				}
			}
			helper.assertTrue(empty >= 8, "the old box's corners were mostly air: expected empty spots, found " + empty + " of " + checked);
			helper.succeed();
		} finally {
			titan.discard();
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theBoxesFollowThePunch(GameTestHelper helper) {
		TitanEntity titan = titan(helper);
		try {
			Vec3 facing = new Vec3(0, 0, 1); // body yaw 0 faces +z
			double restFwd = box(titan, TitanBody.Part.FIST_R).center().subtract(titan.position()).dot(facing);
			// the damage tick: 40 ticks after the move starts
			titan.debugPose(TitanEntity.Anim.PUNCH, 40);
			TitanBody.Box fist = box(titan, TitanBody.Part.FIST_R);
			double strikeFwd = fist.center().subtract(titan.position()).dot(facing);
			helper.assertTrue(strikeFwd > restFwd + 3.0,
					"the right fist is thrown forward on the strike (rest " + restFwd + ", strike " + strikeFwd + ")");
			Vec3[] ray = rayAt(fist.center(), new Vec3(0, 0, 1));
			EntityHitResult hit = projectileRay(titan, ray[0], ray[1]);
			helper.assertTrue(hit != null && hit.getEntity() == titan, "the thrown fist can be hit where it is drawn");
			// the cocked wind-up (clip tick 32): the same fist is drawn back, behind its strike position
			titan.debugPose(TitanEntity.Anim.PUNCH, 36);
			double windFwd = box(titan, TitanBody.Part.FIST_R).center().subtract(titan.position()).dot(facing);
			helper.assertTrue(windFwd < strikeFwd - 3.0, "the fist is cocked back in the wind-up (" + windFwd + " vs " + strikeFwd + ")");
			helper.succeed();
		} finally {
			titan.discard();
		}
	}
}
