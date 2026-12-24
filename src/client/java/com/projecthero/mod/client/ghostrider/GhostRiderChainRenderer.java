package com.projecthero.mod.client.ghostrider;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.quirk.QuirkFirstPersonPose;
import com.projecthero.mod.ghostrider.GhostRiderConfig;
import com.projecthero.mod.ghostrider.data.GhostRiderState;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.11: Ghost Rider's burning chain for everyone who can see him, straight from the synced {@link GhostRiderState}: which curve it
 * hangs in for each move, starting in his hand. In third person that is where his arm really ends this frame (caught as the player is
 * drawn, {@link #captureHand}); in first person where the drawn arm ends ({@link #captureFirstPersonHand}). The links are
 * {@link ChainMesh}.
 */
public final class GhostRiderChainRenderer {
	private static final int POINTS = 26;

	/** A hand position relative to the camera, and the game time it was seen. */
	private record Hand(Vec3 at, long tick) {
	}

	private static final Map<Integer, Hand> HANDS = new HashMap<>();
	/** The local player's own fist in view space (x right, y up, z back). */
	private static Hand firstPersonHand;

	private GhostRiderChainRenderer() {
	}

	static void reset() {
		HANDS.clear();
		firstPersonHand = null;
	}

	/** From the player layer: where his main fist ends in this frame's pose. */
	static void captureHand(PoseStack pose, Player player, HumanoidModel<?> model) {
		if (GhostRiderMotion.state(player) == null) {
			return;
		}
		boolean right = player.getMainArm() == HumanoidArm.RIGHT;
		pose.pushPose();
		(right ? model.rightArm : model.leftArm).translateAndRotate(pose);
		Vector3f v = pose.last().pose().transformPosition(new Vector3f(right ? -0.0625f : 0.0625f, 0.62f, 0f));
		pose.popPose();
		HANDS.put(player.getId(), new Hand(new Vec3(v.x, v.y, v.z), player.level().getGameTime()));
	}

	/** From the first-person arm: its fist, kept in view space for the next frame's chain. */
	static void captureFirstPersonHand(PoseStack pose, Player player, ModelPart arm, boolean right) {
		if (right != (player.getMainArm() == HumanoidArm.RIGHT)) {
			return;
		}
		pose.pushPose();
		arm.translateAndRotate(pose);
		Vector3f v = pose.last().pose().transformPosition(new Vector3f(right ? -0.0625f : 0.0625f, 0.62f, 0f));
		pose.popPose();
		// (the hand pass's stack is camera-relative with the world's axes, as the world's is)
		Minecraft.getInstance().gameRenderer.getMainCamera().rotation().conjugate(new org.joml.Quaternionf()).transform(v);
		// kept without this frame's arm pose: the next frame's chain puts its own on, so it never trails the fist
		armPose(player, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)).invert().transformPosition(v);
		firstPersonHand = new Hand(new Vec3(v.x, v.y, v.z), player.level().getGameTime());
	}

	/** What the first-person pose does to the main arm this frame, in view space. */
	private static org.joml.Matrix4f armPose(Player player, float partial) {
		QuirkFirstPersonPose.Sample s = QuirkFirstPersonPose.current(player, partial);
		PoseStack stack = new PoseStack();
		if (s != null) {
			QuirkFirstPersonPose.apply(stack, s, true, player.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f);
		}
		return new org.joml.Matrix4f(stack.last().pose());
	}

	private static Vec3 hand(Player p, float partial, boolean firstPerson, Camera cam) {
		long now = p.level().getGameTime();
		if (firstPerson) {
			Vector3f v = firstPersonHand != null && now - firstPersonHand.tick() <= 2 ? firstPersonHand.at().toVector3f()
					: new Vector3f(p.getMainArm() == HumanoidArm.RIGHT ? 0.42f : -0.42f, -0.34f, -0.7f);
			armPose(p, partial).transformPosition(v);
			cam.rotation().transform(v);
			return cam.getPosition().add(v.x, v.y, v.z);
		}
		Hand h = HANDS.get(p.getId());
		if (h != null && now - h.tick() <= 1) {
			return cam.getPosition().add(h.at());
		}
		return p.getPosition(partial).add(0, p.getBbHeight() * 0.75, 0).add(p.getLookAngle().scale(0.5));
	}

	/** {@code yaw} (right-positive) and {@code pitch} (up-positive), radians, off the way he faces. */
	private static Vec3 heading(float viewYaw, float yaw, float pitch) {
		return Vec3.directionFromRotation(-pitch * Mth.RAD_TO_DEG, viewYaw + yaw * Mth.RAD_TO_DEG);
	}

	/** The chain's curve this frame in the world, or null when it is not out. */
	static List<Vec3> curve(Minecraft mc, Player p, GhostRiderState s, float partial, boolean firstPerson, Camera cam) {
		long now = p.level().getGameTime();
		float yaw = p.getViewYRot(partial);
		float up = -p.getViewXRot(partial) * Mth.DEG_TO_RAD;
		float side = p.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
		Vec3 hand = hand(p, partial, firstPerson, cam);
		Vec3 feet = p.getPosition(partial);
		List<Vec3> pts = new ArrayList<>();
		if (s.spinUntil > now) {
			// overhead and out: each link trails the one before it
			float a = GhostRiderMotion.spin(p, partial);
			float open = GhostRiderMotion.smooth((GhostRiderConfig.CYCLONE_TICKS - (s.spinUntil - now) + partial) / 6f);
			Vec3 mid = feet.add(0, 1.0, 0);
			for (int i = 0; i <= POINTS; i++) {
				float k = i / (float) POINTS;
				float r = k * 5.2f * open;
				float ang = a - k * 2.6f;
				Vec3 ring = mid.add(Mth.cos(ang) * r, 0.25 * Mth.sin(a * 0.7f + k * 3f), Mth.sin(ang) * r);
				pts.add(hand.lerp(ring, GhostRiderMotion.smooth(k * 2.2f)));
			}
			return pts;
		}
		if (s.hookTarget != -1) {
			Entity t = mc.level.getEntity(s.hookTarget);
			if (t == null) {
				return null;
			}
			Vec3 c = t.getPosition(partial).add(0, t.getBbHeight() * 0.55, 0);
			float age = now - s.hookAt + partial;
			float out = s.hookMode == GhostRiderState.HOOK_HELD ? GhostRiderMotion.smooth(age / 3f) : 1f;
			line(pts, hand, hand.lerp(c, out), s.hookMode == GhostRiderState.HOOK_HELD ? 0.12 : 0.02);
			if (out > 0.95f) {
				// two turns round the body
				double r = Math.min(1.4, t.getBbWidth() * 0.62);
				Vec3 in = hand.subtract(c);
				double a0 = Math.atan2(in.z, in.x);
				pts.remove(pts.size() - 1);
				for (int i = 0; i <= 28; i++) {
					double a = a0 + i / 28.0 * Math.PI * 4;
					pts.add(c.add(Math.cos(a) * r, 0.18 - i / 28.0 * 0.36, Math.sin(a) * r));
				}
			}
			return pts;
		}
		if (s.chainUntil > now && s.chainTarget.size() >= 3) {
			Vec3 tip = new Vec3(s.chainTarget.get(0), s.chainTarget.get(1), s.chainTarget.get(2));
			float age = now - (s.chainUntil - 8) + partial;
			float out = GhostRiderMotion.smooth(age / 3f) * (1f - GhostRiderMotion.smooth((age - 4f) / 4f));
			line(pts, hand, hand.lerp(tip, out), 0.1);
			return pts;
		}
		float age = GhostRiderMotion.age(p, s, partial);
		if (age < 0f || age >= GhostRiderMotion.length(s.animId)) {
			return null;
		}
		if (GhostRiderMotion.lash(s.animId)) {
			float reach = GhostRiderMotion.reach(s.animId, age);
			double range = switch (s.animId) {
				case GhostRiderState.ANIM_LASH_3 -> GhostRiderConfig.LASH_LINE_RANGE;
				case GhostRiderState.ANIM_LASH_4 -> GhostRiderConfig.LASH_SLAM_AHEAD + 1.2;
				default -> GhostRiderConfig.LASH_ARC_RANGE;
			};
			double step = range * reach / POINTS;
			Vec3 at = hand;
			pts.add(at);
			for (int i = 1; i <= POINTS; i++) {
				float k = i / (float) POINTS;
				float then = Math.max(0f, age - k * 1.5f); // the tip follows the hand
				Vec3 dir;
				if (s.animId == GhostRiderState.ANIM_LASH_3) {
					float wave = (1f - reach * 0.75f) * 0.9f;
					dir = heading(yaw, wave * Mth.sin(k * 7f - age * 1.6f), up + wave * 0.5f * Mth.cos(k * 7f - age * 1.6f));
				} else if (s.animId == GhostRiderState.ANIM_LASH_4) {
					dir = heading(yaw, 0f, GhostRiderMotion.slamPitch(then));
				} else {
					float y = GhostRiderMotion.lashYaw(s.animId, then) * side;
					dir = heading(yaw, y, up * Mth.cos(y) + 0.05f);
				}
				at = at.add(dir.scale(step));
				if (s.animId == GhostRiderState.ANIM_LASH_4 && age > 4f && at.y < feet.y + 0.08) {
					at = new Vec3(at.x, feet.y + 0.08, at.z); // it lies along the ground it hit
				}
				pts.add(at);
			}
			return pts;
		}
		if (s.animId == GhostRiderState.ANIM_HOOK_THROW || s.animId == GhostRiderState.ANIM_HOOK_SLAM || s.animId == GhostRiderState.ANIM_HOOK_ZIP) {
			float out = 1f - GhostRiderMotion.smooth(age / 7f);
			boolean slam = s.animId == GhostRiderState.ANIM_HOOK_SLAM;
			line(pts, hand, hand.add(heading(yaw, 0f, slam ? -0.4f : up).scale(3.6 * out)), 0.12);
			return pts;
		}
		return null;
	}

	/** A slightly slack line of chain. */
	private static void line(List<Vec3> pts, Vec3 from, Vec3 to, double slack) {
		double len = from.distanceTo(to);
		for (int i = 0; i <= POINTS; i++) {
			double k = i / (double) POINTS;
			pts.add(from.lerp(to, k).add(0, -slack * len * 0.5 * Math.sin(Math.PI * k), 0));
		}
	}

	static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || context.consumers() == null || context.matrixStack() == null) {
			return;
		}
		Camera camera = context.camera();
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		TextureAtlas atlas = mc.getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS);
		for (Player player : mc.level.players()) {
			GhostRiderState s = GhostRiderMotion.state(player);
			if (s == null || player.isInvisible()) {
				continue;
			}
			boolean fp = player == mc.player && mc.options.getCameraType().isFirstPerson();
			float time = (mc.level.getGameTime() % 100000L) + partial;
			PoseStack pose = context.matrixStack();
			pose.pushPose();
			pose.translate(-camera.getPosition().x, -camera.getPosition().y, -camera.getPosition().z);
			// (drawn round the hand's own spot: large world coordinates would shake in floats)
			Vec3 base = player.getPosition(partial);
			pose.translate(base.x, base.y, base.z);
			float flames = s.transformed ? 1f : 0f; // a human's chain is cold iron
			if (s.guardUntil > mc.level.getGameTime()) {
				guard(pose, context, atlas, player, s, partial, fp, camera, base, time, flames);
			} else {
				List<Vec3> pts = curve(mc, player, s, partial, fp, camera);
				if (pts != null && pts.size() > 1) {
					pts.replaceAll(v -> v.subtract(base));
					ChainMesh.draw(pose, context.consumers(), atlas, pts, time, flames, fp ? camera.getPosition().subtract(base) : null);
				}
			}
			pose.popPose();
		}
	}

	/** The guard: three lengths of chain whirling in front of the fist, fast enough to read as a disc. */
	private static void guard(PoseStack pose, WorldRenderContext context, TextureAtlas atlas, Player p, GhostRiderState s, float partial, boolean fp,
			Camera cam, Vec3 base, float time, float flames) {
		Vec3 look = p.getViewVector(partial);
		Vec3 c = hand(p, partial, fp, cam).add(look.scale(fp ? 0.45 : 0.15));
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 up = right.cross(look).normalize();
		float open = GhostRiderMotion.smooth((p.level().getGameTime() - s.guardAt + partial) / 3f);
		double r = (fp ? 0.95 : 1.25) * open;
		float a = GhostRiderMotion.spin(p, partial) * 1.8f;
		for (int arm = 0; arm < 3; arm++) {
			List<Vec3> pts = new ArrayList<>();
			for (int i = 0; i <= 10; i++) {
				double k = i / 10.0;
				double ang = a + arm * Math.PI * 2 / 3 - k * 0.9;
				pts.add(c.add(right.scale(Math.cos(ang) * r * k)).add(up.scale(Math.sin(ang) * r * k)).subtract(base));
			}
			ChainMesh.draw(pose, context.consumers(), atlas, pts, time, flames, fp ? cam.getPosition().subtract(base) : null);
		}
	}
}
