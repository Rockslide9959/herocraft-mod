package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ironman.HulkbusterCallSchedule;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.HulkbusterPlateSchedule;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.entity.HulkbusterPodEntity;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtil;

/**
 * v0.17.7: a replacement part of a worn Hulkbuster I building on out of its pod -- an arm or leg docks whole ({@link #renderLimbBone});
 * the chest and helmet are repaired where they are ({@code hulkbuster1/RepairRig}). Everything is a function of the pod's age, so every
 * viewer sees the same frames. v0.18.11: the whole suit-up is {@code client/ironman/hulkbuster1}'s.
 */
public final class HulkbusterBuildClient {
	private HulkbusterBuildClient() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(HulkbusterBuildClient::tick);
		com.projecthero.mod.client.ironman.hulkbuster1.RepairRig.initialize();
	}

	/** Leaving a world / a resource reload. */
	public static void clear() {
		PART_TICK.clear();
		com.projecthero.mod.client.ironman.hulkbuster1.RepairRig.clear();
	}

	// ======================================================================== one frame of the plates

	/** What the renderer needs to draw the plates of one body this frame. */
	static final class Frame {
		final Player player;
		final HulkbusterPodEntity pod;
		final float age, partial;
		final Vec3 feet;
		final Matrix4f origin, invOrigin;
		/** The part being replaced. */
		final int part;
		/** v0.18.11: a replacement limb: its socket, elbow and length (from the feet, world axes), noted as its top bones are drawn. */
		Vector3f socket, elbow, along;
		/** Where its joint end is while it still flies. */
		Matrix4f plug;

		Frame(Player player, HulkbusterPodEntity pod, float partial, Matrix4f origin, int part) {
			this.part = part;
			this.player = player;
			this.pod = pod;
			this.age = pod.age(partial);
			this.partial = partial;
			this.feet = player.getPosition(partial);
			this.origin = new Matrix4f(origin);
			this.invOrigin = new Matrix4f(origin).invert();
		}
	}

	/** v0.17.7: the plate frame of a part replacement on a worn suit, or null. */
	static Frame beginPart(Player p, float partial, Matrix4f origin) {
		HulkbusterPodEntity pod = HulkbusterVeronicaClient.partPod(p);
		// v0.17.7 (user): the old part stays on (damaged) while the pod waits; the plates only take over as the new one launches
		return pod == null || pod.repairsInPlace() || pod.age(partial) < HulkbusterPlateSchedule.PART_LAUNCH - 1 ? null : new Frame(p, pod, partial, origin, pod.part());
	}

	/** How far (0..1) {@code p}'s suit is standing on one leg and its hip jet: from the old leg dropping until the new one is home. */
	static float legGone(Player p, float partial) {
		int legs = 1 << HulkbusterParts.LLEG | 1 << HulkbusterParts.RLEG;
		if ((HulkbusterParts.missingPieces(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)) & legs) == 0) {
			return 0f;
		}
		HulkbusterPodEntity pod = HulkbusterVeronicaClient.partPod(p);
		if (pod == null || (1 << pod.part() & legs) == 0) {
			return 1f;
		}
		float t = pod.age(partial);
		return smooth((t - HulkbusterCallSchedule.EJECT_AT) / 6f)
				* (1f - smooth((t - HulkbusterPlateSchedule.PART_LAUNCH - HulkbusterCallSchedule.LIMB_LOCK) / (HulkbusterCallSchedule.STAMP - HulkbusterCallSchedule.LIMB_LOCK)));
	}

	/** Draw {@code bone} as the replacement limb has it at this frame. */
	static void renderBone(Frame f, PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour) {
		renderLimbBone(f, poseStack, bone, buffer, light, overlay, colour); // v0.18.11
	}

	/** v0.18.11: the chest without its front: the repair pod has that off ({@code hulkbuster1/RepairRig}). */
	static void renderWithoutFront(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour) {
		for (GeoCube cube : bone.getCubes()) {
			poseStack.pushPose();
			RenderUtil.translateToPivotPoint(poseStack, cube);
			RenderUtil.rotateMatrixAroundCube(poseStack, cube);
			RenderUtil.translateAwayFromPivotPoint(poseStack, cube);
			for (GeoQuad quad : cube.quads()) {
				if (quad != null && quad.direction() != Direction.NORTH) {
					quad(poseStack.last().pose(), poseStack.last().normal(), cube, quad, buffer, light, overlay, colour);
				}
			}
			poseStack.popPose();
		}
	}

	/** The cube's bounds in its own space: [min, max]. */
	private static Vector3f[] cubeBox(GeoCube cube) {
		Vector3f mn = new Vector3f(Float.MAX_VALUE), mx = new Vector3f(-Float.MAX_VALUE);
		for (GeoQuad q : cube.quads()) {
			if (q == null) {
				continue;
			}
			for (GeoVertex v : q.vertices()) {
				mn.min(v.position());
				mx.max(v.position());
			}
		}
		return new Vector3f[] { mn, mx };
	}

	/**
	 * v0.18.11 (approved from the film sheet: Veronica's new arm): a replacement arm or leg flies in whole, lines up beside its socket,
	 * twists, rams home; then the forearm comes up and the fist clenches and opens once, or the leg stamps. The clock is
	 * {@link HulkbusterCallSchedule}'s.
	 */
	private static void renderLimbBone(Frame f, PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour) {
		int k = HulkbusterCallSchedule.partOf(bone.getName(), 'N');
		boolean mine = k >= 0 && HulkbusterCallSchedule.PARTS.get(k).part() == f.part;
		float t = f.age - HulkbusterPlateSchedule.PART_LAUNCH;
		if (mine && t < 0f) {
			return;
		}
		boolean arm = HulkbusterCallSchedule.arm(f.part), hand = bone.getName().startsWith("hand"), fore = hand || bone.getName().startsWith("forearm");
		Matrix4f move = null;
		for (GeoCube cube : bone.getCubes()) {
			poseStack.pushPose();
			RenderUtil.translateToPivotPoint(poseStack, cube);
			RenderUtil.rotateMatrixAroundCube(poseStack, cube);
			RenderUtil.translateAwayFromPivotPoint(poseStack, cube);
			Matrix4f c = new Matrix4f(poseStack.last().pose());
			Matrix4f pose = c;
			if (mine) {
				if (move == null) {
					Vector3f[] box = cubeBox(cube);
					Vector3f mid = new Vector3f(box[0]).add(box[1]).mul(0.5f);
					Matrix4f toWorld = new Matrix4f(f.invOrigin).mul(c);
					Vector3f top = toWorld.transformPosition(new Vector3f(mid.x, box[1].y, mid.z));
					if (bone.getName().startsWith("arm") || bone.getName().startsWith("thigh")) {
						f.socket = top;
						f.along = toWorld.transformDirection(new Vector3f(0f, -1f, 0f)).normalize();
					} else if (bone.getName().startsWith("forearm")) {
						f.elbow = top;
					}
					move = f.socket == null ? new Matrix4f() : limbMove(f, t, arm, fore && f.elbow != null);
					if (hand && arm) {
						// the fist: drawn in toward the wrist and curled
						float fist = HulkbusterCallSchedule.fist(t);
						Vector3f side = new Vector3f(f.along).cross(forward(f)).normalize();
						move.translate(top).rotate(0.7f * fist, side).scale(1f - 0.12f * fist, 1f - 0.32f * fist, 1f - 0.12f * fist).translate(-top.x, -top.y, -top.z);
					}
				}
				pose = new Matrix4f(f.origin).mul(move).mul(f.invOrigin).mul(c);
				if (f.plug == null && f.elbow == null && t < HulkbusterCallSchedule.LIMB_LOCK) {
					f.plug = pose;
				}
			}
			Matrix3f n = pose.normal(new Matrix3f());
			for (GeoQuad quad : cube.quads()) {
				if (quad != null) {
					quad(pose, n, cube, quad, buffer, light, overlay, colour);
				}
			}
			poseStack.popPose();
		}
	}

	private static Vector3f forward(Frame f) {
		float yaw = (float) Math.toRadians(Mth.rotLerp(f.partial, f.player.yBodyRotO, f.player.yBodyRot));
		return new Vector3f(-Mth.sin(yaw), 0f, Mth.cos(yaw));
	}

	/** World-axes move of a replacement limb's plates, {@code t} ticks after it left the pod. */
	private static Matrix4f limbMove(Frame f, float t, boolean arm, boolean fore) {
		Vector3f out = new Vector3f(f.socket.x, 0f, f.socket.z);
		if (out.lengthSquared() < 1.0e-4f) {
			out.set(1f, 0f, 0f);
		}
		out.normalize();
		Vector3f fwd = forward(f), side = new Vector3f(f.along).cross(fwd).normalize();
		float away = HulkbusterCallSchedule.limbAway(t);
		Vector3f off = new Vector3f(out).mul(away).add(0f, 0.18f * away, 0f);
		Vector3f mid = new Vector3f(f.socket).add(new Vector3f(f.along).mul(0.5f)); // it turns about the middle of its length
		Matrix4f m = new Matrix4f();
		if (t < HulkbusterCallSchedule.LIMB_FLIGHT) {
			float u = Math.max(0f, t / HulkbusterCallSchedule.LIMB_FLIGHT), e = 1f - (1f - u) * (1f - u) * (1f - u);
			Vec3 hatch = f.pod.podAt(HulkbusterPlateSchedule.PART_LAUNCH, f.partial).add(0, 1.3, 0).subtract(f.feet);
			Vector3f from = new Vector3f((float) hatch.x, (float) hatch.y, (float) hatch.z).sub(mid);
			Vector3f ctrl = new Vector3f(from).add(off).mul(0.5f).add(new Vector3f(out).mul(1.6f)).add(0f, 0.7f, 0f);
			off = from.mul((1f - e) * (1f - e)).add(ctrl.mul(2f * (1f - e) * e)).add(off.mul(e * e));
			m.translate(off).translate(mid).rotate((1f - e) * (1f - e) * 4.2f, side).scale(0.45f + 0.55f * smooth(u / 0.4f));
		} else {
			float since = t - HulkbusterCallSchedule.LIMB_LOCK;
			if (since > 0f && since < 4f) {
				off.add(new Vector3f(out).mul(-0.07f * Mth.sin(since / 4f * Mth.PI))); // the slam
			}
			m.translate(off).translate(mid);
		}
		m.rotate((float) Math.toRadians(HulkbusterCallSchedule.limbTurn(t) * (arm ? 1f : 0.45f)), f.along).translate(-mid.x, -mid.y, -mid.z);
		if (arm && fore) {
			m.translate(f.elbow).rotate(1.25f * HulkbusterCallSchedule.forearmUp(t), side).translate(-f.elbow.x, -f.elbow.y, -f.elbow.z);
		} else if (!arm) {
			m.translate(f.socket).rotate(0.42f * HulkbusterCallSchedule.legUp(t), side).translate(-f.socket.x, -f.socket.y, -f.socket.z);
		}
		return m;
	}

	/** The sounds and sparks of a limb going on, between ticks {@code last} and {@code t}. */
	private static void limbFx(ClientLevel level, Player p, int part, int last, int t) {
		boolean arm = HulkbusterCallSchedule.arm(part);
		Vec3 at = HulkbusterVeronicaClient.partWorld(p, part, 1f);
		var r = level.random;
		java.util.function.IntPredicate now = x -> last < HulkbusterPlateSchedule.PART_LAUNCH + x && HulkbusterPlateSchedule.PART_LAUNCH + x <= t;
		if (now.test(0)) {
			level.playLocalSound(at.x, at.y, at.z, IronManSounds.THRUSTER, SoundSource.PLAYERS, 0.6f, 0.8f, false);
		}
		if (now.test(HulkbusterCallSchedule.LIMB_FLIGHT)) {
			level.playLocalSound(at.x, at.y, at.z, IronManSounds.SERVO, SoundSource.PLAYERS, 0.8f, 0.7f, false);
		}
		if (now.test(HulkbusterCallSchedule.LIMB_LOCK)) {
			level.playLocalSound(at.x, at.y, at.z, IronManSounds.CLAMP, SoundSource.PLAYERS, 1.0f, 0.6f, false);
			level.playLocalSound(at.x, at.y, at.z, IronManSounds.CLAP_CLANG, SoundSource.PLAYERS, 0.45f, 0.8f, false);
			for (int n = 0; n < 14; n++) {
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.3, at.z, r.nextGaussian() * 0.2, 0.05 + r.nextFloat() * 0.15, r.nextGaussian() * 0.2);
			}
			for (int n = 0; n < 4; n++) {
				level.addParticle(ParticleTypes.WHITE_SMOKE, at.x, at.y + 0.3, at.z, r.nextGaussian() * 0.05, 0.04, r.nextGaussian() * 0.05);
			}
		}
		if (arm && (now.test(HulkbusterCallSchedule.FIST_SHUT - 3) || now.test(HulkbusterCallSchedule.FIST_OPEN))) {
			level.playLocalSound(at.x, at.y, at.z, IronManSounds.SERVO, SoundSource.PLAYERS, 0.7f, now.test(HulkbusterCallSchedule.FIST_OPEN) ? 1.2f : 0.95f, false);
		}
		if (!arm && now.test(HulkbusterCallSchedule.STAMP)) {
			level.playLocalSound(at.x, p.getY(), at.z, IronManSounds.MK1_CLUNK, SoundSource.PLAYERS, 0.9f, 0.7f, false);
			if (p.onGround()) {
				for (int n = 0; n < 10; n++) {
					double a = n * Math.PI / 5;
					level.addParticle(ParticleTypes.POOF, at.x, p.getY() + 0.1, at.z, Math.cos(a) * 0.12, 0.01, Math.sin(a) * 0.12);
				}
			}
		}
	}

	private static float smooth(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	/** One quad of {@code cube} with {@code pose} (GeckoLib's own vertex layout). */
	private static void quad(Matrix4f pose, Matrix3f normalMat, GeoCube cube, GeoQuad quad, VertexConsumer buffer, int light, int overlay,
			int colour) {
		Vector3f normal = normalMat.transform(new Vector3f(quad.normal()));
		if (normal.lengthSquared() > 1.0e-8f) {
			normal.normalize();
		}
		RenderUtil.fixInvertedFlatCube(cube, normal);
		for (GeoVertex vertex : quad.vertices()) {
			Vector3f pos = vertex.position();
			Vector4f v = pose.transform(new Vector4f(pos.x(), pos.y(), pos.z(), 1f));
			buffer.addVertex(v.x(), v.y(), v.z(), colour, vertex.texU(), vertex.texV(), overlay, light, normal.x(), normal.y(), normal.z());
		}
	}

	// ======================================================================== per tick: sparks, clanks, power-on

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null) {
			clear();
			return;
		}
		if (mc.isPaused()) {
			return;
		}
		partFx(mc, level);
	}

	/** Per pod id: the last whole tick handled by the part-replacement fx. */
	private static final Map<Integer, Integer> PART_TICK = new HashMap<>();

	/** v0.17.7: a part replacement -- sparks and a clank as each of its plates locks, a power-up whine when it docks. */
	private static void partFx(Minecraft mc, ClientLevel level) {
		for (Player p : level.players()) {
			HulkbusterPodEntity pod = HulkbusterVeronicaClient.partPod(p);
			if (pod == null) {
				continue;
			}
			int t = (int) Math.floor(pod.age(0f));
			Integer was = PART_TICK.put(pod.getId(), t);
			int last = was == null ? t - 1 : was;
			if (t <= last) {
				continue;
			}
			int part = pod.part();
			if (!pod.repairsInPlace()) {
				limbFx(level, p, part, last, t);
			}
			int done = HulkbusterPlateSchedule.partDone(part);
			if (!pod.repairsInPlace() && done > last && done <= t) {
				Vec3 at = HulkbusterVeronicaClient.partWorld(p, HulkbusterParts.partOf(part), 1f);
				level.playLocalSound(at.x, at.y, at.z, IronManSounds.POWER_UP, SoundSource.PLAYERS, 0.7f, 1.1f, false);
			}
		}
		PART_TICK.keySet().removeIf(id -> level.getEntity(id) == null);
	}
}
