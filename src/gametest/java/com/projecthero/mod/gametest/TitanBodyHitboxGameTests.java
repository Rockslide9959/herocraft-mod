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
		return titan(helper, 2.0);
	}

	/** {@code y} above the test's floor: 30 puts it clear of the barrier cage, for tests whose rays also trace blocks. */
	private static TitanEntity titan(GameTestHelper helper, double y) {
		TitanEntity titan = TitanEntityTypes.TITAN.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(4.5, y, 4.5));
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

	/**
	 * v0.18.7 follow-up: powers' own hit tests reach the body too, through the Titan's bounding box ({@code TitanBodyBox}). A beam
	 * (Laser Vision's raycast), Vision's custom-clip beam ({@code VisionMoves.along}), the shared AoE helper ({@code AbilityHelpers.living},
	 * behind every power's enemiesAround), and the raw {@code getBoundingBox().inflate(r).clip / intersects} checks the other ~70 call sites
	 * make -- each aimed at a fist or the head, outside the 4.4-block movement box.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void powersHitTheFistAndHeadOutsideTheMovementBox(GameTestHelper helper) {
		TitanEntity titan = titan(helper, 30.0);
		net.minecraft.server.level.ServerPlayer sp = helper.makeMockServerPlayerInLevel();
		try {
			AABB move = new AABB(titan.getX() - TitanEntity.BODY_WIDTH / 2, titan.getY(), titan.getZ() - TitanEntity.BODY_WIDTH / 2,
					titan.getX() + TitanEntity.BODY_WIDTH / 2, titan.getY() + 18.0, titan.getZ() + TitanEntity.BODY_WIDTH / 2);
			TitanBody.Box fist = box(titan, TitanBody.Part.FIST_R);
			TitanBody.Box head = box(titan, TitanBody.Part.HEAD);
			helper.assertFalse(move.inflate(1.0).contains(fist.center()), "the fist sits outside the movement box");
			helper.assertTrue(titan.getBoundingBox() instanceof com.projecthero.mod.titan.TitanBodyBox, "the Titan's box is its body box");
			Vec3 out = fist.center().subtract(titan.position());
			Vec3[] ray = rayAt(fist.center(), out);
			// 1. a beam: Laser Vision's Heat Vision (and most aimed powers) -- AbilityHelpers.raycastEntity
			Vec3 eye = ray[0];
			Vec3 d = fist.center().subtract(eye);
			sp.moveTo(eye.x, eye.y - sp.getEyeHeight(), eye.z, (float) (Math.atan2(d.z, d.x) * 180.0 / Math.PI) - 90.0f,
					(float) -(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI));
			sp.yRotO = sp.getYRot(); // the view-vector ray reads last tick's rotation
			sp.xRotO = sp.getXRot();
			sp.setYHeadRot(sp.getYRot());
			sp.yHeadRotO = sp.getYRot();
			LivingEntity beam = com.projecthero.mod.hero.power.AbilityHelpers.raycastEntity(sp, 20.0);
			helper.assertTrue(beam == titan, "Heat Vision's beam aimed at the fist hits the Titan, got " + beam);
			// 2. a custom-clip beam: Vision's beam, its own getBoundingBox().inflate(r).clip(...) test
			try {
				java.lang.reflect.Method along = com.projecthero.mod.vision.VisionMoves.class.getDeclaredMethod("along",
						net.minecraft.server.level.ServerPlayer.class, Vec3.class, Vec3.class, double.class);
				along.setAccessible(true);
				@SuppressWarnings("unchecked")
				java.util.List<LivingEntity> hit = (java.util.List<LivingEntity>) along.invoke(null, sp, ray[0], ray[1], 0.3);
				helper.assertTrue(hit.contains(titan), "Vision's beam through the fist hits the Titan, got " + hit);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError("VisionMoves.along", e);
			}
			// 3. an area power: the shared AoE helper, centred on the fist
			var around = com.projecthero.mod.hero.power.AbilityHelpers.living(helper.getLevel(), fist.center(), 1.0, e -> e == titan);
			helper.assertTrue(around.contains(titan), "a 1-block blast on the fist catches the Titan");
			// 4. the raw checks melee arcs and projectiles use: a short punch ray into the head, a small box on the fist
			Vec3[] punch = rayAt(head.center(), new Vec3(0, 0, 1));
			Vec3 from = head.center().add(0, 0, head.hz() + 2.0);
			helper.assertTrue(titan.getBoundingBox().inflate(0.6).clip(from, head.center()).isPresent(), "a punch ray at the head meets the body box");
			helper.assertTrue(titan.getBoundingBox().intersects(AABB.ofSize(fist.center(), 0.5, 0.5, 0.5)), "a small box on the fist touches the body");
			helper.assertTrue(titan.getBoundingBox().distanceToSqr(fist.center()) < 1.0e-6, "the reach check measures to the fist");
			helper.assertFalse(titan.getBoundingBox().intersects(AABB.ofSize(punch[0], 0.5, 0.5, 0.5)), "empty air in front of the face isn't the body");
			helper.succeed();
		} finally {
			titan.discard();
			sp.discard();
		}
	}
}
