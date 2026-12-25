package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ironman.HulkbusterCallSchedule;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.HulkbusterPlateSchedule;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.entity.HulkbusterPodEntity;
import com.projecthero.mod.ironman.suit.IronManAssemblyPlan;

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
 * v0.17.7: a replacement part of a worn Hulkbuster I building on out of its pod -- an arm or leg docks whole ({@link #renderLimbBone}), the
 * torso and helmet arrive as compacted pieces that unfold ({@link #renderCallBone}). Everything is a function of the pod's age, so every
 * viewer sees the same frames. v0.18.11: the whole suit-up is {@code client/ironman/hulkbuster1}'s.
 */
public final class HulkbusterBuildClient {
	private HulkbusterBuildClient() {
	}

	/** Ticks a plate's clamp shake lasts. */
	static final float SETTLE = 5f;

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(HulkbusterBuildClient::tick);
	}

	/** Leaving a world / a resource reload. */
	public static void clear() {
		PART_TICK.clear();
	}

	// ======================================================================== one frame of the plates

	/** What the renderer needs to draw the plates of one body this frame. */
	static final class Frame {
		final Player player;
		final HulkbusterPodEntity pod;
		final float age, partial;
		final Vec3 feet;
		final Matrix4f origin, invOrigin;
		/** Parts whose plates may only be seen in flight (first person: the head / torso would fill the view). */
		int fpHide;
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
		return pod == null || pod.age(partial) < HulkbusterPlateSchedule.PART_LAUNCH - 1 ? null : new Frame(p, pod, partial, origin, pod.part());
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

	private static char face(Direction d) {
		return switch (d) {
			case NORTH -> 'N';
			case SOUTH -> 'S';
			case EAST -> 'E';
			case WEST -> 'W';
			case UP -> 'U';
			default -> 'D';
		};
	}

	private static float hash(int g, int salt) {
		return IronManAssemblyPlan.hash("hb_plate", g * 31 + salt);
	}

	/** Draw {@code bone}'s cubes face by face as the build has them at this frame. */
	static void renderBone(Frame f, PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour) {
		if (HulkbusterCallSchedule.limb(f.part)) {
			renderLimbBone(f, poseStack, bone, buffer, light, overlay, colour); // v0.18.11
		} else {
			renderCallBone(f, poseStack, bone, buffer, light, overlay, colour);
		}
	}

	// ======================================================================== v0.17.7: the 12-part call

	/**
	 * v0.17.7 (user: "the suit splits into 12 parts ... called from the chest outwards and end with the faceplate", like the Micro-
	 * Repeaters): each {@link HulkbusterCallSchedule} part leaves the pod's hatch compacted ({@link HulkbusterCallSchedule#COMPACT}),
	 * arcs to its place on the body tumbling into line, then unfolds -- growing to full size while its side plates swing shut onto
	 * the limb (the faceplate swings down on its top edge) -- and clamps on. Each cube of a part compacts round its own centre.
	 */
	static void renderCallBone(Frame f, PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour) {
		List<HulkbusterCallSchedule.Part> parts = HulkbusterCallSchedule.PARTS;
		String name = bone.getName();
		for (GeoCube cube : bone.getCubes()) {
			poseStack.pushPose();
			RenderUtil.translateToPivotPoint(poseStack, cube);
			RenderUtil.rotateMatrixAroundCube(poseStack, cube);
			RenderUtil.translateAwayFromPivotPoint(poseStack, cube);
			Matrix4f c = new Matrix4f(poseStack.last().pose());
			Matrix3f cn = new Matrix3f(poseStack.last().normal());
			Matrix4f toWorld = null;
			Vector3f[] box = null;
			for (GeoQuad quad : cube.quads()) {
				if (quad == null) {
					continue;
				}
				char fc = face(quad.direction());
				int k = HulkbusterCallSchedule.partOf(name, fc);
				int launch = k < 0 ? -1 : HulkbusterCallSchedule.partLaunch(k, f.part);
				if (launch < 0) {
					quad(c, cn, cube, quad, buffer, light, overlay, colour); // another part: on already
					continue;
				}
				HulkbusterCallSchedule.Part pt = parts.get(k);
				float t = f.age - launch;
				if (t < 0f) {
					continue;
				}
				float u = t / HulkbusterCallSchedule.FLIGHT;
				if ((f.fpHide & (1 << pt.part())) != 0 && u >= 0.7f) {
					continue; // first person: the head / torso pieces are only seen flying in
				}
				float since = t - HulkbusterCallSchedule.FLIGHT - HulkbusterCallSchedule.BUILD;
				if (since >= SETTLE) {
					quad(c, cn, cube, quad, buffer, light, overlay, colour);
					continue;
				}
				if (toWorld == null) {
					toWorld = new Matrix4f(f.invOrigin).mul(c);
					box = cubeBox(cube);
				}
				Vector3f mid = new Vector3f(box[0]).add(box[1]).mul(0.5f);
				Vector3f cw = toWorld.transformPosition(mid, new Vector3f());
				if (u < 1f) {
					// the compact block in flight
					Matrix4f m = callFlying(f, k, pt, launch, u, cw);
					Matrix4f pose = new Matrix4f(f.origin).mul(m).mul(f.invOrigin).mul(c);
					quad(pose, pose.normal(new Matrix3f()), cube, quad, buffer, light, overlay, colour);
					continue;
				}
				float built = t - HulkbusterCallSchedule.FLIGHT;
				if (built < HulkbusterCallSchedule.LATCH) {
					// the latch: the block slams onto its place (a jolt in toward the body and back), still compact
					float jl = built / HulkbusterCallSchedule.LATCH;
					Vector3f in = new Vector3f(-cw.x, 0f, -cw.z);
					if (in.lengthSquared() > 1.0e-4f) {
						in.normalize().mul(0.06f * Mth.sin(jl * Mth.PI));
					}
					Matrix4f m = new Matrix4f().translate(in).translate(cw).scale(HulkbusterCallSchedule.COMPACT).translate(-cw.x, -cw.y, -cw.z);
					Matrix4f pose = new Matrix4f(f.origin).mul(m).mul(f.invOrigin).mul(c);
					quad(pose, pose.normal(new Matrix3f()), cube, quad, buffer, light, overlay, colour);
					continue;
				}
				if (built < HulkbusterCallSchedule.BUILD) {
					// the unfold: the block shrinks away into the first plates while the face grows out tile by tile from its latch edge
					float v = (built - HulkbusterCallSchedule.LATCH) / HulkbusterCallSchedule.UNFOLD;
					float core = HulkbusterCallSchedule.COMPACT * (1f - v);
					if (core > 0.02f) {
						Matrix4f m = new Matrix4f().translate(cw).scale(core).translate(-cw.x, -cw.y, -cw.z);
						Matrix4f pose = new Matrix4f(f.origin).mul(m).mul(f.invOrigin).mul(c);
						quad(pose, pose.normal(new Matrix3f()), cube, quad, buffer, light, overlay, colour);
					}
					Matrix4f pose = c;
					if (pt.kind() == HulkbusterCallSchedule.VISOR) {
						Vector3f[] rest = restOf(toWorld, quad);
						Matrix4f hm = hinge(rest[0], rest[1], toWorld, quad, 1f - smooth(v));
						pose = new Matrix4f(f.origin).mul(hm).mul(f.invOrigin).mul(c);
					}
					unfoldTiles(pose, cn, cube, quad, box, sweepMode(pt.name()), v, buffer, light, overlay, colour);
					continue;
				}
				// the clamp settling: a push in and a rebound
				float kk = since / SETTLE;
				Vector3f[] rest = restOf(toWorld, quad);
				float push = (k == HulkbusterCallSchedule.BIG_CLAMP ? 0.1f : 0.05f) * Mth.sin(kk * Mth.PI) * (1f - kk);
				Matrix4f m = new Matrix4f().translate(new Vector3f(rest[1]).mul(-push));
				Matrix4f pose = new Matrix4f(f.origin).mul(m).mul(f.invOrigin).mul(c);
				quad(pose, pose.normal(new Matrix3f()), cube, quad, buffer, light, overlay, colour);
			}
			poseStack.popPose();
		}
	}

	/** How a piece's faces unfold: 0 out from the middle (chest, back, helmet), 1 from the top down (shoulders, hips, faceplate), 2 from the bottom up (gauntlets, boots). */
	private static int sweepMode(String piece) {
		if (piece.endsWith("gauntlet") || piece.endsWith("boot")) {
			return 2;
		}
		if (piece.endsWith("shoulder") || piece.endsWith("hip") || piece.equals("faceplate")) {
			return 1;
		}
		return 0;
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

	/** Tiles of about 2 model pixels across a face. */
	private static final float TILE = 2f / 16f;
	/** How far behind the sweep a tile takes to grow out (0..1 of the unfold). */
	private static final float SWEEP_WIDTH = 0.35f;

	/**
	 * The Micro-Repeaters unfold on one face: split into ~2 px tiles (positions and UVs interpolated over the quad), each growing out of
	 * its own centre once the sweep reaches it ({@link #sweepMode}: from the middle, from the top or from the bottom of the cube).
	 */
	private static void unfoldTiles(Matrix4f pose, Matrix3f normalMat, GeoCube cube, GeoQuad quad, Vector3f[] box, int mode, float v,
			VertexConsumer buffer, int light, int overlay, int colour) {
		GeoVertex[] vs = quad.vertices();
		if (vs.length != 4) {
			quad(pose, normalMat, cube, quad, buffer, light, overlay, colour);
			return;
		}
		Vector3f normal = normalMat.transform(new Vector3f(quad.normal()));
		if (normal.lengthSquared() > 1.0e-8f) {
			normal.normalize();
		}
		RenderUtil.fixInvertedFlatCube(cube, normal);
		Vector3f p0 = vs[0].position(), p1 = vs[1].position(), p2 = vs[2].position(), p3 = vs[3].position();
		int na = Mth.clamp(Math.round(p0.distance(p1) / TILE), 1, 8), nb = Mth.clamp(Math.round(p0.distance(p3) / TILE), 1, 8);
		Vector3f mid = new Vector3f(box[0]).add(box[1]).mul(0.5f);
		float half = Math.max(1.0e-4f, new Vector3f(box[1]).sub(box[0]).length() * 0.5f);
		float h = Math.max(1.0e-4f, box[1].y - box[0].y);
		for (int i = 0; i < na; i++) {
			for (int j = 0; j < nb; j++) {
				float a0 = i / (float) na, a1 = (i + 1) / (float) na, b0 = j / (float) nb, b1 = (j + 1) / (float) nb;
				Vector3f cen = bilerp(p0, p1, p2, p3, (a0 + a1) * 0.5f, (b0 + b1) * 0.5f);
				float score = switch (mode) {
					case 1 -> (box[1].y - cen.y) / h;
					case 2 -> (cen.y - box[0].y) / h;
					default -> cen.distance(mid) / half;
				};
				float g = smooth((v * (1f + SWEEP_WIDTH) - Mth.clamp(score, 0f, 1f)) / SWEEP_WIDTH);
				if (g <= 0.01f) {
					continue;
				}
				float[][] corners = { { a0, b0 }, { a1, b0 }, { a1, b1 }, { a0, b1 } };
				for (float[] cr : corners) {
					float ca = (a0 + a1) * 0.5f + (cr[0] - (a0 + a1) * 0.5f) * g;
					float cb = (b0 + b1) * 0.5f + (cr[1] - (b0 + b1) * 0.5f) * g;
					Vector3f pos = bilerp(p0, p1, p2, p3, ca, cb);
					float tu = Mth.lerp(cb, Mth.lerp(ca, vs[0].texU(), vs[1].texU()), Mth.lerp(ca, vs[3].texU(), vs[2].texU()));
					float tv = Mth.lerp(cb, Mth.lerp(ca, vs[0].texV(), vs[1].texV()), Mth.lerp(ca, vs[3].texV(), vs[2].texV()));
					Vector4f w = pose.transform(new Vector4f(pos.x, pos.y, pos.z, 1f));
					buffer.addVertex(w.x(), w.y(), w.z(), colour, tu, tv, overlay, light, normal.x(), normal.y(), normal.z());
				}
			}
		}
	}

	private static Vector3f bilerp(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, float a, float b) {
		Vector3f top = new Vector3f(p0).lerp(p1, a);
		Vector3f bot = new Vector3f(p3).lerp(p2, a);
		return top.lerp(bot, b);
	}

	/** A call part in flight: compacted, out of the hatch on an arc that comes in from outside the body, tumbling into line. */
	private static Matrix4f callFlying(Frame f, int k, HulkbusterCallSchedule.Part pt, int launch, float u, Vector3f cw) {
		Vec3 hatch = f.pod.podAt(launch).add(0, 1.3, 0).subtract(f.feet);
		Vector3f s = new Vector3f((float) hatch.x + (hash(k, 21) - 0.5f) * 0.5f, (float) hatch.y, (float) hatch.z + (hash(k, 22) - 0.5f) * 0.5f);
		Vector3f out = new Vector3f(cw.x, 0f, cw.z);
		if (out.lengthSquared() < 1.0e-4f) {
			out.set(0f, 0f, 1f);
		}
		out.normalize().mul(1.4f);
		Vector3f ctrl = new Vector3f(s).add(cw).mul(0.5f).add(0f, 1.0f, 0f).add(out);
		// fast out of the hatch, braking hard into place (ease-out cubic): the parts decelerate onto the body
		float e = 1f - (1f - u) * (1f - u) * (1f - u);
		float a = (1f - e) * (1f - e), b = 2f * (1f - e) * e, cc = e * e;
		Vector3f pos = new Vector3f(s).mul(a).add(new Vector3f(ctrl).mul(b)).add(new Vector3f(cw).mul(cc));
		Vector3f axis = new Vector3f(hash(k, 23) - 0.5f, hash(k, 24) - 0.5f, hash(k, 25) - 0.5f);
		if (axis.lengthSquared() < 1.0e-4f) {
			axis.set(0, 1, 0);
		}
		axis.normalize();
		float spin = (1f - e) * (1f - e) * 5.0f * (hash(k, 26) < 0.5f ? -1f : 1f);
		return new Matrix4f().translate(pos).rotate(new Quaternionf().rotationAxis(spin, axis)).scale(HulkbusterCallSchedule.COMPACT)
				.translate(-cw.x, -cw.y, -cw.z);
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
			Vec3 hatch = f.pod.podAt(HulkbusterPlateSchedule.PART_LAUNCH).add(0, 1.3, 0).subtract(f.feet);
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

	/** The quad's rest centre and outward normal (world axes, from the feet). */
	private static Vector3f[] restOf(Matrix4f toWorld, GeoQuad quad) {
		Vector3f mid = new Vector3f();
		for (GeoVertex v : quad.vertices()) {
			mid.add(v.position());
		}
		mid.div(quad.vertices().length);
		Vector3f cw = toWorld.transformPosition(mid, new Vector3f());
		Vector3f n = toWorld.transformDirection(new Vector3f(quad.normal()), new Vector3f());
		if (n.lengthSquared() < 1.0e-8f) {
			n.set(0, 0, 1);
		}
		n.normalize();
		return new Vector3f[] { cw, n };
	}

	/** The faceplate swung open {@code open} (0..1) about its top edge. */
	private static Matrix4f hinge(Vector3f cw, Vector3f n, Matrix4f toWorld, GeoQuad quad, float open) {
		Vector3f up = new Vector3f(0, 1, 0);
		Vector3f axis = new Vector3f(up).cross(n);
		if (axis.lengthSquared() < 1.0e-6f) {
			return new Matrix4f();
		}
		axis.normalize();
		float halfH = 0f;
		for (GeoVertex v : quad.vertices()) {
			halfH = Math.max(halfH, Math.abs(toWorld.transformPosition(new Vector3f(v.position()), new Vector3f()).sub(cw).dot(up)));
		}
		Vector3f pivot = new Vector3f(cw).add(0f, halfH, 0f);
		float angle = 1.5f;
		// swing so the plate opens OUTWARD (its centre moves along its normal)
		Vector3f arm = new Vector3f(cw).sub(pivot);
		Vector3f swung = new Quaternionf().rotationAxis(0.5f, axis).transform(new Vector3f(arm));
		if (swung.sub(arm).dot(n) < 0f) {
			angle = -angle;
		}
		return new Matrix4f().translate(pivot).rotate(new Quaternionf().rotationAxis(angle * open, axis)).translate(-pivot.x, -pivot.y,
				-pivot.z);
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
			var r = level.random;
			if (HulkbusterCallSchedule.limb(part)) {
				limbFx(level, p, part, last, t);
			}
			// v0.17.7: each replacement piece clanks on as it latches (Micro-Repeaters style)
			for (int k = 0; !HulkbusterCallSchedule.limb(part) && k < HulkbusterCallSchedule.PARTS.size(); k++) { // v0.17.7: the call pieces of the one part a pod brings
				int launch = HulkbusterCallSchedule.partLaunch(k, part);
				if (launch < 0) {
					continue;
				}
				int lock = launch + HulkbusterCallSchedule.FLIGHT;
				if (lock > last && lock <= t) {
					Vec3 at = HulkbusterVeronicaClient.partWorld(p, HulkbusterParts.partOf(part), 1f);
					for (int n = 0; n < 5; n++) {
						level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, r.nextGaussian() * 0.14, 0.04 + r.nextFloat() * 0.12,
								r.nextGaussian() * 0.14);
					}
					level.addParticle(ParticleTypes.WHITE_SMOKE, at.x, at.y, at.z, 0, 0.04, 0);
					level.playLocalSound(at.x, at.y, at.z, IronManSounds.CLAMP, SoundSource.PLAYERS, 0.6f, 0.85f + 0.3f * r.nextFloat(), false);
				}
			}
			int done = HulkbusterPlateSchedule.partDone(part);
			if (done > last && done <= t) {
				Vec3 at = HulkbusterVeronicaClient.partWorld(p, HulkbusterParts.partOf(part), 1f);
				level.playLocalSound(at.x, at.y, at.z, IronManSounds.POWER_UP, SoundSource.PLAYERS, 0.7f, 1.1f, false);
			}
		}
		PART_TICK.keySet().removeIf(id -> level.getEntity(id) == null);
	}
}
