package com.projecthero.mod.client.ironman;

import java.util.Map;
import java.util.WeakHashMap;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryFall;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * v0.18.11 (user): how a suit that went down at a House Party is drawn: tumbling, flat on the ground or against a slope, limp in another suit's
 * arms (worked out from that suit's own pose, so the hands really hold it), hanging under the recovery drones, and on to its platform.
 */
public final class FallenSuits {
	/** The middle of a suit, over its feet. */
	static final double MIDDLE = 0.95;
	private static final int BLEND = 14;

	/** Where its middle is in the world, and which way round it is. */
	record Frame(Vec3 middle, Quaternionf turn) {
		Frame to(Frame b, float k) {
			return new Frame(middle.lerp(b.middle, k), new Quaternionf(turn).slerp(b.turn, k));
		}

		/** A point of the body, given from its middle: to its left, up, forward. */
		Vec3 point(double x, double y, double z) {
			Vector3f v = turn.transform(new Vector3f((float) x, (float) y, (float) z));
			return middle.add(v.x, v.y, v.z);
		}
	}

	static final class View {
		private final SentryFall.Tumble tumble = new SentryFall.Tumble();
		int stage, age;
		private float middle = (float) MIDDLE, middleO = (float) MIDDLE;
		private float slope, ground;
		private Frame from;
		/** Which way the drones come in and leave, and from how far. */
		Vec3 way = new Vec3(0, 1, 0);
		double far = 24;
	}

	private static final Map<IronManSentryEntity, View> VIEWS = new WeakHashMap<>();

	private FallenSuits() {
	}

	public static void initialize() {
		ClientTickEvents.END_WORLD_TICK.register(FallenSuits::tick);
	}

	private static void tick(ClientLevel level) {
		VIEWS.keySet().removeIf(s -> s.isRemoved() || s.level() != level);
		for (Entity e : level.entitiesForRendering()) {
			if (e instanceof IronManSentryEntity s && (s.fallen() || VIEWS.containsKey(s))) {
				tick(s);
			}
		}
	}

	/** Is it drawn from here (also while it gets up again)? */
	static boolean showing(IronManSentryEntity s) {
		return s.fallen() || VIEWS.containsKey(s);
	}

	static View view(IronManSentryEntity s) {
		return VIEWS.computeIfAbsent(s, k -> {
			View v = new View();
			v.stage = s.downStage();
			if (v.stage >= SentryFall.REST && v.stage != SentryFall.PLACE) { // it has lain there for a while
				v.tumble.angle = v.tumble.before = v.stage == SentryFall.REST || v.stage == SentryFall.COME ? flat(s.downPose()) : 0f;
				fit(s, v);
				v.tumble.angle -= v.slope;
				v.tumble.before = v.tumble.angle;
				v.middle = v.middleO = middle(s, v);
				v.age = v.stage == SentryFall.COME || v.stage == SentryFall.AWAY ? 0 : 100;
				look(s, v);
			}
			return v;
		});
	}

	private static float flat(int pose) {
		return pose == SentryFall.SEATED ? -12f : pose < SentryFall.FRONT ? -90f : 90f;
	}

	private static void tick(IronManSentryEntity s) {
		View v = view(s);
		int now = s.downStage();
		if (now != v.stage) {
			if (now == SentryFall.HELD || now == SentryFall.PLACE) {
				v.from = frame(s, 1f);
			}
			if (v.stage == SentryFall.HELD) {
				v.tumble.angle = v.tumble.before = -90f;
			}
			v.stage = now;
			v.age = 0;
			if (now == SentryFall.REST || now == SentryFall.COME) {
				fit(s, v);
			}
			if (now == SentryFall.COME || now == SentryFall.AWAY) {
				look(s, v);
			}
		} else {
			v.age++;
		}
		SentryFall.Tumble t = v.tumble;
		int way = SentryFall.way(s.getId());
		switch (now) {
			case SentryFall.SPUTTER -> ease(t, Mth.sin(v.age * 0.9f) * 7f + way * v.age * 0.5f, 0.3f);
			case SentryFall.FALL -> t.step(false, way, SentryFall.spin(s.getId(), s.downKind()));
			case SentryFall.LAND -> t.step(true, way, 0f);
			case SentryFall.REST, SentryFall.COME -> {
				if (v.age % 10 == 5) {
					fit(s, v);
				}
				ease(t, near(t.angle, flat(s.downPose()) - (s.downPose() == SentryFall.SEATED ? 0f : v.slope)), 0.35f);
			}
			default -> {
				double dx = s.getX() - s.xo, dz = s.getZ() - s.zo;
				ease(t, near(t.angle, now == 0 ? 0f : -6f + (float) Math.min(16, Math.sqrt(dx * dx + dz * dz) * 14)), now == 0 ? 0.22f : 0.12f);
				if (now == 0 && Math.abs(Mth.wrapDegrees(t.angle)) < 1.2f && Math.abs(v.middle - MIDDLE) < 0.02) {
					VIEWS.remove(s); // it stands
					return;
				}
			}
		}
		v.middleO = v.middle;
		float want = middle(s, v);
		v.middle = now == SentryFall.FALL || now == SentryFall.LAND || now == SentryFall.SPUTTER ? Mth.lerp(0.6f, v.middle, want) : Mth.lerp(0.35f, v.middle, want);
	}

	private static void ease(SentryFall.Tumble t, float to, float k) {
		t.before = t.angle;
		t.speed = 0f;
		t.angle += (to - t.angle) * k;
	}

	/** {@code to}, as many times round as {@code from} is. */
	private static float near(float from, float to) {
		return from + Mth.wrapDegrees(to - from);
	}

	/** How high its middle is over the entity's own place. */
	private static float middle(IronManSentryEntity s, View v) {
		if ((v.stage == SentryFall.REST || v.stage == SentryFall.COME) && s.downPose() == SentryFall.SEATED) {
			return 0.38f;
		}
		float up = (float) (SentryFall.THICK + SentryFall.HALF * Math.abs(Math.cos(Math.toRadians(v.tumble.angle + (v.stage == SentryFall.REST || v.stage == SentryFall.COME ? v.slope : 0f)))));
		return v.stage == SentryFall.REST || v.stage == SentryFall.COME ? up + v.ground : up;
	}

	/** The ground under its two ends: it lies along it. */
	private static void fit(IronManSentryEntity s, View v) {
		if (v.stage != SentryFall.REST && v.stage != SentryFall.COME || s.downPose() == SentryFall.SEATED) {
			v.slope = v.ground = 0f;
			return;
		}
		Vec3 fwd = Vec3.directionFromRotation(0f, s.getYRot()).scale(0.7);
		double here = height(s, s.position(), 0), a = height(s, s.position().add(fwd), here), b = height(s, s.position().subtract(fwd), here);
		v.slope = (float) Mth.clamp(Math.toDegrees(Math.atan2(a - b, 1.4)), -48, 48);
		v.ground = (float) Math.max((a + b) / 2, here);
	}

	private static double height(IronManSentryEntity s, Vec3 at, double none) {
		HitResult hit = s.level().clip(new ClipContext(at.add(0, 1.05, 0), at.add(0, -1.05, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
		double up = hit.getLocation().y - at.y;
		return hit.getType() == HitResult.Type.MISS || up > 1.04 ? none : up;
	}

	/** The free way out for the drones: straight up if they can, else the longest one there is. */
	private static void look(IronManSentryEntity s, View v) {
		Vec3 eye = s.position().add(0, 1.4, 0);
		v.far = 0;
		for (int i = -1; i < 24 && v.far < 23.9; i++) {
			double a = i * Math.PI / 6;
			Vec3 way = i < 0 ? new Vec3(0.25, 1, 0.15).normalize() : new Vec3(Math.cos(a), i < 12 ? 0.9 : 0.25, Math.sin(a)).normalize();
			HitResult hit = s.level().clip(new ClipContext(eye, eye.add(way.scale(25)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
			double far = hit.getType() == HitResult.Type.MISS ? 24 : Math.max(0.2, hit.getLocation().distanceTo(eye) - 0.8);
			if (far > v.far + (i < 0 ? 0 : 1)) {
				v.far = far;
				v.way = way;
			}
		}
	}

	// ------------------------------------------------------------------ where it is in this frame

	static Frame frame(IronManSentryEntity s, float partialTick) {
		View v = view(s);
		float k = v.from == null ? 1f : Mth.clamp((v.age + partialTick) / BLEND, 0f, 1f);
		k = k * k * (3f - 2f * k);
		if (v.stage == SentryFall.PLACE || v.stage == SentryFall.AWAY) {
			BlockPos rack = s.rackAt().orElse(null);
			if (rack != null) {
				Frame there = racked(s, rack);
				return v.stage == SentryFall.PLACE && v.from != null ? v.from.to(there, k) : there;
			}
		}
		if (s.getVehicle() instanceof IronManSentryEntity by) {
			Frame arms = cradle(by, partialTick);
			return v.stage == SentryFall.HELD && v.from != null ? v.from.to(arms, k) : arms;
		}
		float angle = Mth.lerp(partialTick, v.tumble.before, v.tumble.angle);
		Quaternionf q = new Quaternionf().rotateY((float) Math.toRadians(-s.getViewYRot(partialTick))).rotateX((float) Math.toRadians(angle));
		return new Frame(s.getPosition(partialTick).add(0, Mth.lerp(partialTick, v.middleO, v.middle), 0), q);
	}

	private static Frame racked(IronManSentryEntity s, BlockPos rack) {
		BlockState on = s.level().getBlockState(rack);
		float yaw = on.hasProperty(com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlock.FACING)
				? on.getValue(com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlock.FACING).toYRot() : s.getYRot();
		return new Frame(Vec3.atBottomCenterOf(rack.above()).add(0, MIDDLE, 0), new Quaternionf().rotateY((float) Math.toRadians(-yaw)));
	}

	/** Across {@code by}'s forearms, face up, its head at their right. */
	private static Frame cradle(IronManSentryEntity by, float partialTick) {
		float lean = (float) Math.toRadians(by.pose(IronManSentryEntity.P_LEAN, partialTick));
		Quaternionf yaw = new Quaternionf().rotateY((float) Math.toRadians(-by.getViewYRot(partialTick)));
		Vector3f at = new Vector3f(-0.12f, 0.38f, 0.5f).rotateX(lean).add(0, 1, 0).mul(IronManSentryRenderer.PLAYER_SCALE);
		at.add(0, by.pose(IronManSentryEntity.P_BOB, partialTick), 0);
		yaw.transform(at);
		return new Frame(by.getPosition(partialTick).add(at.x, at.y, at.z),
				new Quaternionf(yaw).rotateX(lean).rotateY((float) (Math.PI / 2)).rotateX((float) (-Math.PI / 2)));
	}

	// ------------------------------------------------------------------ drawn

	static void render(IronManSentryEntity s, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
		Frame f = frame(s, partialTick);
		Vec3 at = f.middle.subtract(s.getPosition(partialTick));
		if (s.pieceCount() > 0) {
			pose.pushPose();
			pose.translate(at.x, at.y, at.z);
			pose.mulPose(f.turn);
			pose.translate(0, -MIDDLE, 0);
			IronManSentryRenderer.drawSuit(s, partialTick, pose, buffers, light, 0f);
			pose.popPose();
		}
		RecoveryDrones.render(s, view(s), f, partialTick, pose, buffers, light);
	}

	/** Its lights: out, but for the last few ticks of an empty one's, which come and go. */
	static boolean dark(IronManSentryEntity s) {
		if (s.downStage() != SentryFall.SPUTTER) {
			return true;
		}
		int age = view(s).age;
		return Mth.frac(Mth.sin((age / 2 + s.getId()) * 12.99f) * 43758.5f) < age / (float) SentryFall.SPUTTER_TICKS;
	}

	/** Battle damage: that point of the body as it lies there ({@code up} from its feet). */
	static Vec3 point(IronManSentryEntity s, double side, double up, double fwd) {
		return frame(s, 1f).point(side, up - MIDDLE, fwd);
	}
}
