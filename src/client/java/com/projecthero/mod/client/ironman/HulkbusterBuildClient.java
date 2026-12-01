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
 * v0.17.7 (user: "make each face of the armour come and build itself onto the armour 1 by one similar to how it looks in the
 * avengers age of ultron movie"; "I dont want the black underarmour thing so be there for the transformation, make it look good
 * with the player"): the Veronica mid-air build, plate by plate.
 *
 * <ul>
 *   <li><b>No under-suit.</b> The pilot is drawn as they are (own skin / suit, normal size) and the pod lifts them up into
 *       the suit's torso ({@link HulkbusterPlateSchedule#PILOT_LIFT}, render only): their head where the Hulkbuster's head
 *       goes, their body in its chest cavity, their legs in its hips, so the 3-block suit's legs and arms fill in round and
 *       below a normal-sized player instead of a small player standing in its boots.</li>
 *   <li><b>Plates.</b> Every face of every bone of the Hulkbuster body ({@link HulkbusterPlateSchedule}) is drawn on its own:
 *       hidden until it leaves the pod, then flying from the pod's hatch on an arc that comes in along its own face normal,
 *       tumbling into line (clamshell halves swinging shut on their side edge, the faceplate swinging down on its top
 *       edge), then snapping on with a little push-in and rebound, a spark and a clank. Drawn per quad in
 *       {@link IronManHulkbusterRenderer#renderCubesOfBone}; the body itself stands at rest round the pilot.</li>
 *   <li><b>Lights</b> stay dark until the faceplate closes, then flicker on ({@link HulkbusterPlateSchedule#lightsOn}).</li>
 * </ul>
 * Everything is a function of the pod's age, so every viewer sees the same frames.
 */
public final class HulkbusterBuildClient {
	private HulkbusterBuildClient() {
	}

	/** Ticks a plate's clamp shake lasts. */
	static final float SETTLE = 5f;

	/** Per player id: the last whole build tick handled by the fx; the last drawn centre of each group (from the feet, world axes). */
	private static final Map<Integer, Integer> LAST_TICK = new HashMap<>();
	private static final Map<Integer, Vec3[]> CENTERS = new HashMap<>();

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(HulkbusterBuildClient::tick);
	}

	/** Leaving a world / a resource reload. */
	public static void clear() {
		LAST_TICK.clear();
		CENTERS.clear();
		CALL_CENTERS.clear();
	}

	// ======================================================================== the pilot

	/** How far (blocks) {@code p} is drawn lifted up into the suit this frame (0 with no build). */
	public static float pilotLift(Player p, float partial) {
		if (p == null || IronManHulkbusterAnimatable.active(p)) {
			return 0f;
		}
		HulkbusterPodEntity pod = HulkbusterVeronicaClient.buildPod(p);
		if (pod == null) {
			return 0f;
		}
		float k = Mth.clamp((pod.age(partial) - HulkbusterPlateSchedule.LIFT_START) / HulkbusterPlateSchedule.LIFT_TICKS, 0f, 1f);
		return HulkbusterPlateSchedule.PILOT_LIFT * k * k * (3f - 2f * k);
	}

	// ======================================================================== one frame of the plates

	/** What the renderer needs to draw the plates of one body this frame. */
	static final class Frame {
		final Player player;
		final HulkbusterPodEntity pod;
		final float age;
		final Vec3 feet;
		final Matrix4f origin, invOrigin;
		/** Parts whose plates may only be seen in flight (first person: the head / torso would fill the view). */
		int fpHide;
		final Vec3[] centers;
		/** v0.17.7 (user-approved moveset): a part replacement -- only this part's groups build, shifted by {@link #offset}; -1 = the full build. */
		final int part;
		final int offset;

		Frame(Player player, HulkbusterPodEntity pod, float partial, Matrix4f origin) {
			this(player, pod, partial, origin, -1);
		}

		Frame(Player player, HulkbusterPodEntity pod, float partial, Matrix4f origin, int part) {
			this.part = part;
			this.offset = part < 0 ? 0 : HulkbusterPlateSchedule.partOffset(part);
			this.player = player;
			this.pod = pod;
			this.age = pod.age(partial);
			this.feet = player.getPosition(partial);
			this.origin = new Matrix4f(origin);
			this.invOrigin = new Matrix4f(origin).invert();
			this.centers = CENTERS.computeIfAbsent(player.getId(), k -> new Vec3[HulkbusterPlateSchedule.GROUPS.size()]);
		}
	}

	/** The group's launch / lock in this frame's clock. */
	static int launch(Frame f, HulkbusterPlateSchedule.Group gr) {
		return gr.launch() + f.offset;
	}

	/** v0.17.7: the plate frame of a part replacement on a worn suit, or null. */
	static Frame beginPart(Player p, float partial, Matrix4f origin) {
		HulkbusterPodEntity pod = HulkbusterVeronicaClient.partPod(p);
		// v0.17.7 (user): the old part stays on (damaged) while the pod waits; the plates only take over as the new one launches
		return pod == null || pod.age(partial) < HulkbusterPlateSchedule.PART_LAUNCH - 1 ? null : new Frame(p, pod, partial, origin, pod.part());
	}

	/** Lights in this frame: a part replacement keeps them on; the full build powers on at the end. */
	static boolean lights(Frame f) {
		return f.part >= 0 || HulkbusterCallSchedule.lightsOn(f.age);
	}

	/** The plate frame for {@code p}, or null when no build runs. */
	static Frame begin(Player p, float partial, Matrix4f origin) {
		if (p == null || IronManHulkbusterAnimatable.active(p)) {
			return null;
		}
		HulkbusterPodEntity pod = HulkbusterVeronicaClient.buildPod(p);
		return pod == null ? null : new Frame(p, pod, partial, origin);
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
		if (f.part < 0) {
			renderCallBone(f, poseStack, bone, buffer, light, overlay, colour); // v0.17.7 (user): the call is 12 parts now
			return;
		}
		List<HulkbusterPlateSchedule.Group> groups = HulkbusterPlateSchedule.GROUPS;
		String name = bone.getName();
		for (GeoCube cube : bone.getCubes()) {
			poseStack.pushPose();
			RenderUtil.translateToPivotPoint(poseStack, cube);
			RenderUtil.rotateMatrixAroundCube(poseStack, cube);
			RenderUtil.translateAwayFromPivotPoint(poseStack, cube);
			Matrix4f c = new Matrix4f(poseStack.last().pose());
			Matrix3f cn = new Matrix3f(poseStack.last().normal());
			Matrix4f toWorld = null;
			for (GeoQuad quad : cube.quads()) {
				if (quad == null) {
					continue;
				}
				char fc = face(quad.direction());
				int g = HulkbusterPlateSchedule.groupOf(name, fc);
				if (g < 0 || f.part >= 0 && groups.get(g).part() != f.part) {
					if (f.part >= 0 || f.age >= HulkbusterPlateSchedule.lastLock()) {
						quad(c, cn, cube, quad, buffer, light, overlay, colour);
					}
					continue;
				}
				HulkbusterPlateSchedule.Group gr = groups.get(g);
				if (f.age < launch(f, gr)) {
					continue;
				}
				float u = (f.age - launch(f, gr)) / gr.flight();
				// first person: the head / torso plates are seen flying in, gone before they reach the camera; so are the legs' top caps
				// (with the torso left out they would lie across the bottom of the view like a floor)
				boolean flyBy = (f.fpHide & (1 << gr.part())) != 0
						|| f.fpHide != 0 && fc == 'U' && (gr.part() == HulkbusterParts.LLEG || gr.part() == HulkbusterParts.RLEG);
				if (flyBy && u >= 0.7f) {
					continue;
				}
				float since = f.age - (gr.lock() + f.offset);
				if (since >= SETTLE) {
					quad(c, cn, cube, quad, buffer, light, overlay, colour);
					continue;
				}
				if (toWorld == null) {
					toWorld = new Matrix4f(f.invOrigin).mul(c);
				}
				Matrix4f m = u < 1f ? flying(f, g, gr, u, toWorld, quad) : settling(f, g, since, toWorld, quad);
				Matrix4f pose = new Matrix4f(f.origin).mul(m).mul(f.invOrigin).mul(c);
				quad(pose, pose.normal(new Matrix3f()), cube, quad, buffer, light, overlay, colour);
			}
			poseStack.popPose();
		}
	}

	// ======================================================================== v0.17.7: the 12-part call

	/** Per player id: the last drawn rest centre of each call part (from the feet, world axes), for the fx. */
	private static final Map<Integer, Vec3[]> CALL_CENTERS = new HashMap<>();

	/**
	 * v0.17.7 (user: "the suit splits into 12 parts ... called from the chest outwards and end with the faceplate", like the Micro-
	 * Repeaters): each {@link HulkbusterCallSchedule} part leaves the pod's hatch compacted ({@link HulkbusterCallSchedule#COMPACT}),
	 * arcs to its place on the body tumbling into line, then unfolds -- growing to full size while its side plates swing shut onto
	 * the limb (the faceplate swings down on its top edge) -- and clamps on. Each cube of a part compacts round its own centre.
	 */
	static void renderCallBone(Frame f, PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour) {
		List<HulkbusterCallSchedule.Part> parts = HulkbusterCallSchedule.PARTS;
		Vec3[] centers = CALL_CENTERS.computeIfAbsent(f.player.getId(), k -> new Vec3[parts.size()]);
		String name = bone.getName();
		for (GeoCube cube : bone.getCubes()) {
			poseStack.pushPose();
			RenderUtil.translateToPivotPoint(poseStack, cube);
			RenderUtil.rotateMatrixAroundCube(poseStack, cube);
			RenderUtil.translateAwayFromPivotPoint(poseStack, cube);
			Matrix4f c = new Matrix4f(poseStack.last().pose());
			Matrix3f cn = new Matrix3f(poseStack.last().normal());
			Matrix4f toWorld = null;
			Vector3f cubeMid = null;
			for (GeoQuad quad : cube.quads()) {
				if (quad == null) {
					continue;
				}
				char fc = face(quad.direction());
				int k = HulkbusterCallSchedule.partOf(name, fc);
				if (k < 0) {
					if (f.age >= HulkbusterCallSchedule.lastLock()) {
						quad(c, cn, cube, quad, buffer, light, overlay, colour);
					}
					continue;
				}
				HulkbusterCallSchedule.Part pt = parts.get(k);
				if (f.age < pt.launch()) {
					continue;
				}
				float u = (f.age - pt.launch()) / pt.flight();
				// first person: the head / torso parts are only seen flying in (they would fill the view)
				if ((f.fpHide & (1 << pt.part())) != 0 && u >= 0.7f) {
					continue;
				}
				float since = f.age - pt.lock();
				if (since >= SETTLE) {
					quad(c, cn, cube, quad, buffer, light, overlay, colour);
					continue;
				}
				if (toWorld == null) {
					toWorld = new Matrix4f(f.invOrigin).mul(c);
					cubeMid = cubeCentre(cube);
				}
				Vector3f cw = toWorld.transformPosition(cubeMid, new Vector3f());
				centers[k] = new Vec3(cw.x, cw.y, cw.z);
				Matrix4f m;
				if (u < 1f) {
					m = callFlying(f, k, pt, u, cw);
				} else if (f.age < pt.lock()) {
					float e = smooth((f.age - pt.land()) / pt.unfold());
					// a spring: it overshoots a touch past full size and settles (heavy plates thumping home)
					float spring = e + 0.08f * Mth.sin(e * Mth.PI) * (1f - e * 0.5f);
					float sc = HulkbusterCallSchedule.COMPACT + (1f - HulkbusterCallSchedule.COMPACT) * spring;
					m = new Matrix4f().translate(cw).scale(sc).translate(-cw.x, -cw.y, -cw.z);
					Vector3f[] rest = restOf(toWorld, quad);
					if (pt.kind() == HulkbusterCallSchedule.VISOR) {
						m.mul(hinge(HulkbusterPlateSchedule.VISOR, rest[0], rest[1], toWorld, quad, 1f - e));
					} else if (Math.abs(rest[1].y) < 0.7f) {
						m.mul(hinge(HulkbusterPlateSchedule.CLAMSHELL, rest[0], rest[1], toWorld, quad, 0.6f * (1f - e)));
					}
				} else {
					float kk = since / SETTLE;
					Vector3f[] rest = restOf(toWorld, quad);
					float push = (k == HulkbusterCallSchedule.BIG_CLAMP ? 0.12f : 0.07f) * Mth.sin(kk * Mth.PI) * (1f - kk);
					m = new Matrix4f().translate(new Vector3f(rest[1]).mul(-push));
				}
				Matrix4f pose = new Matrix4f(f.origin).mul(m).mul(f.invOrigin).mul(c);
				quad(pose, pose.normal(new Matrix3f()), cube, quad, buffer, light, overlay, colour);
			}
			poseStack.popPose();
		}
	}

	/** The middle of a cube (its own space): the mean of every vertex of its faces. */
	private static Vector3f cubeCentre(GeoCube cube) {
		Vector3f m = new Vector3f();
		int n = 0;
		for (GeoQuad q : cube.quads()) {
			if (q == null) {
				continue;
			}
			for (GeoVertex v : q.vertices()) {
				m.add(v.position());
				n++;
			}
		}
		return n == 0 ? m : m.div(n);
	}

	/** A call part in flight: compacted, out of the hatch on an arc that comes in from outside the body, tumbling into line. */
	private static Matrix4f callFlying(Frame f, int k, HulkbusterCallSchedule.Part pt, float u, Vector3f cw) {
		Vec3 hatch = f.pod.podAt(pt.launch()).add(0, 1.3, 0).subtract(f.feet);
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

	/** The world-space move of a plate in flight: rest -> where it is now. */
	private static Matrix4f flying(Frame f, int g, HulkbusterPlateSchedule.Group gr, float u, Matrix4f toWorld, GeoQuad quad) {
		Vector3f[] rest = restOf(toWorld, quad);
		Vector3f cw = rest[0], n = rest[1];
		f.centers[g] = new Vec3(cw.x, cw.y, cw.z);
		// it leaves the pod's open hatch (where the pod was at its launch tick), a little apart from its neighbours
		Vec3 hatch = f.pod.podAt(launch(f, gr)).add(0, 1.3, 0).subtract(f.feet);
		Vector3f s = new Vector3f((float) hatch.x + (hash(g, 1) - 0.5f) * 0.7f, (float) hatch.y + (hash(g, 2) - 0.5f) * 0.4f,
				(float) hatch.z + (hash(g, 3) - 0.5f) * 0.7f);
		// an arc over the top that comes in along the plate's own face, so it presses on from outside
		Vector3f k = new Vector3f(s).add(cw).mul(0.5f).add(0f, 0.7f, 0f).add(new Vector3f(n).mul(1.0f));
		float e = u * u * (3f - 2f * u);
		float a = (1f - e) * (1f - e), b = 2f * (1f - e) * e, cc = e * e;
		Vector3f p = new Vector3f(s).mul(a).add(new Vector3f(k).mul(b)).add(new Vector3f(cw).mul(cc));
		// a tumble that dies away into line
		Vector3f axis = new Vector3f(hash(g, 4) - 0.5f, hash(g, 5) - 0.5f, hash(g, 6) - 0.5f);
		if (axis.lengthSquared() < 1.0e-4f) {
			axis.set(0, 1, 0);
		}
		axis.normalize();
		float spin = (1f - e) * (1f - e) * (gr.kind() == HulkbusterPlateSchedule.PLAIN ? 2.6f : 1.1f) * (hash(g, 7) < 0.5f ? -1f : 1f);
		Matrix4f m = new Matrix4f().translate(p).rotate(new Quaternionf().rotationAxis(spin, axis)).translate(-cw.x, -cw.y, -cw.z);
		// clamshell halves / the faceplate: swung open on an edge, closing over the last part of the flight
		if (gr.kind() != HulkbusterPlateSchedule.PLAIN && Math.abs(n.y) < 0.7f) {
			float open = u < 0.55f ? 1f : 1f - smooth((u - 0.55f) / 0.45f);
			if (open > 0f) {
				m.mul(hinge(gr.kind(), cw, n, toWorld, quad, open));
			}
		}
		return m;
	}

	/** The plate swung open {@code open} (0..1) about its side edge (clamshell) or its top edge (visor). */
	private static Matrix4f hinge(int kind, Vector3f cw, Vector3f n, Matrix4f toWorld, GeoQuad quad, float open) {
		Vector3f up = new Vector3f(0, 1, 0);
		Vector3f side = new Vector3f(up).cross(n);
		if (side.lengthSquared() < 1.0e-6f) {
			return new Matrix4f();
		}
		side.normalize();
		float halfW = 0f, halfH = 0f;
		for (GeoVertex v : quad.vertices()) {
			Vector3f w = toWorld.transformPosition(new Vector3f(v.position()), new Vector3f()).sub(cw);
			halfW = Math.max(halfW, Math.abs(w.dot(side)));
			halfH = Math.max(halfH, Math.abs(w.dot(up)));
		}
		Vector3f pivot, axis;
		float angle;
		if (kind == HulkbusterPlateSchedule.VISOR) {
			pivot = new Vector3f(cw).add(0f, halfH, 0f);
			axis = side;
			angle = 1.5f;
		} else {
			// hinged on the edge away from the body's centre line (outer side of a limb); the chest on its left
			float lateral = cw.x * side.x + cw.z * side.z;
			float sgn = Math.abs(lateral) < 0.05f ? 1f : Math.signum(lateral);
			pivot = new Vector3f(cw).add(new Vector3f(side).mul(sgn * halfW));
			axis = up;
			angle = 1.6f;
		}
		// swing so the plate opens OUTWARD (its centre moves along its normal)
		Vector3f arm = new Vector3f(cw).sub(pivot);
		Vector3f swung = new Quaternionf().rotationAxis(0.5f, axis).transform(new Vector3f(arm));
		if (swung.sub(arm).dot(n) < 0f) {
			angle = -angle;
		}
		return new Matrix4f().translate(pivot).rotate(new Quaternionf().rotationAxis(angle * open, axis)).translate(-pivot.x, -pivot.y,
				-pivot.z);
	}

	/** The clamp: a push in and a rebound, a small shake, over {@link #SETTLE} ticks. */
	private static Matrix4f settling(Frame f, int g, float since, Matrix4f toWorld, GeoQuad quad) {
		Vector3f[] rest = restOf(toWorld, quad);
		Vector3f cw = rest[0], n = rest[1];
		f.centers[g] = new Vec3(cw.x, cw.y, cw.z);
		float k = since / SETTLE;
		float push = 0.06f * Mth.sin(k * Mth.PI) * (1f - k);
		float jitter = 0.07f * (1f - k) * Mth.sin(since * 2.7f + g);
		Vector3f axis = new Vector3f(hash(g, 8) - 0.5f, hash(g, 9) - 0.5f, hash(g, 10) - 0.5f);
		if (axis.lengthSquared() < 1.0e-4f) {
			axis.set(1, 0, 0);
		}
		axis.normalize();
		return new Matrix4f().translate(new Vector3f(n).mul(-push)).translate(cw).rotate(new Quaternionf().rotationAxis(jitter, axis))
				.translate(-cw.x, -cw.y, -cw.z);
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
		List<HulkbusterPlateSchedule.Group> groups = HulkbusterPlateSchedule.GROUPS;
		for (Player p : level.players()) {
			int id = p.getId();
			HulkbusterPodEntity pod = HulkbusterVeronicaClient.buildPod(p);
			if (pod == null || IronManHulkbusterAnimatable.active(p)) {
				LAST_TICK.remove(id);
				CENTERS.remove(id);
				continue;
			}
			int t = (int) Math.floor(pod.age(0f));
			Integer was = LAST_TICK.put(id, t);
			int last = was == null ? t - 1 : was;
			if (t <= last) {
				continue;
			}
			boolean self = p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
			var r = level.random;
			Vec3[] callCenters = CALL_CENTERS.get(id);
			List<HulkbusterCallSchedule.Part> parts = HulkbusterCallSchedule.PARTS;
			for (int k = 0; k < parts.size(); k++) {
				HulkbusterCallSchedule.Part pt = parts.get(k);
				if (pt.launch() > last && pt.launch() <= t) {
					Vec3 h = pod.podAt(t).add(0, 1.3, 0);
					level.playLocalSound(h.x, h.y, h.z, net.minecraft.sounds.SoundEvents.DISPENSER_LAUNCH, SoundSource.PLAYERS, 0.5f, 0.8f + 0.3f * hash(k, 31), false);
				}
				if (pt.land() > last && pt.land() <= t) {
					Vec3 at = callCenters != null && callCenters[k] != null ? p.position().add(callCenters[k])
							: HulkbusterVeronicaClient.partWorld(p, pt.part(), 1f);
					boolean nearCam = self && (pt.part() == HulkbusterParts.HEAD || pt.part() == HulkbusterParts.TORSO);
					if (!nearCam) {
						for (int n = 0; n < 6; n++) {
							level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, r.nextGaussian() * 0.14, 0.04 + r.nextFloat() * 0.12,
									r.nextGaussian() * 0.14);
						}
					}
					level.playLocalSound(at.x, at.y, at.z, IronManSounds.SERVO, SoundSource.PLAYERS, 0.35f, 1.1f, false);
				}
				if (pt.land() + 2 > last && pt.land() + 2 <= t) {
					level.playLocalSound(p.getX(), p.getY() + 1.5, p.getZ(), IronManSounds.SERVO, SoundSource.PLAYERS, 0.4f, 0.75f + 0.2f * hash(k, 33), false);
				}
				if (pt.lock() > last && pt.lock() <= t) {
					// locked: the clamp, a jet of steam out of the seams, sparks; the chest is the big one (heavier clank + a camera nudge)
					Vec3 at = callCenters != null && callCenters[k] != null ? p.position().add(callCenters[k])
							: HulkbusterVeronicaClient.partWorld(p, pt.part(), 1f);
					boolean big = k == HulkbusterCallSchedule.BIG_CLAMP;
					level.playLocalSound(at.x, at.y, at.z, IronManSounds.CLAMP, SoundSource.PLAYERS, big ? 1.0f : 0.7f, big ? 0.6f : 0.85f + 0.3f * hash(k, 32), false);
					level.playLocalSound(at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.25f, 1.6f, false);
					if (big) {
						level.playLocalSound(at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1.0f, 0.6f, false);
						if (p == mc.player) {
							com.projecthero.mod.client.quirk.QuirkCameraFx.shake(1.2f, 6);
						}
					}
					boolean nearCam2 = self && (pt.part() == HulkbusterParts.HEAD || pt.part() == HulkbusterParts.TORSO);
					if (!nearCam2) {
						for (int n = 0; n < (big ? 10 : 5); n++) {
							level.addParticle(ParticleTypes.WHITE_SMOKE, at.x, at.y, at.z, r.nextGaussian() * 0.06, 0.05 + r.nextFloat() * 0.06,
									r.nextGaussian() * 0.06);
						}
						for (int n = 0; n < (big ? 10 : 4); n++) {
							level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, r.nextGaussian() * 0.16, 0.06 + r.nextFloat() * 0.12,
									r.nextGaussian() * 0.16);
						}
					}
				}
				if (pt.kind() == HulkbusterCallSchedule.VISOR && pt.lock() > last && pt.lock() <= t) {
					Vec3 at = HulkbusterVeronicaClient.partWorld(p, HulkbusterParts.HEAD, 1f);
					level.playLocalSound(at.x, at.y, at.z, IronManSounds.FACEPLATE_SEAL, SoundSource.PLAYERS, 1.0f, 0.8f, false);
				}
			}
			if (HulkbusterCallSchedule.POWER_ON > last && HulkbusterCallSchedule.POWER_ON <= t) {
				Vec3 chest = HulkbusterVeronicaClient.partWorld(p, HulkbusterParts.TORSO, 1f);
				level.playLocalSound(chest.x, chest.y, chest.z, IronManSounds.POWER_UP, SoundSource.PLAYERS, 1.0f, 0.75f, false);
				if (!self) {
					for (int n = 0; n < 10; n++) {
						level.addParticle(ParticleTypes.END_ROD, chest.x, chest.y, chest.z, r.nextGaussian() * 0.08, r.nextGaussian() * 0.08,
								r.nextGaussian() * 0.08);
					}
				}
			}
		}
		partFx(mc, level);
		LAST_TICK.keySet().removeIf(id -> level.getEntity(id) == null);
		CENTERS.keySet().removeIf(id -> level.getEntity(id) == null);
		CALL_CENTERS.keySet().removeIf(id -> level.getEntity(id) == null);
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
			int off = HulkbusterPlateSchedule.partOffset(part);
			var r = level.random;
			for (HulkbusterPlateSchedule.Group gr : HulkbusterPlateSchedule.GROUPS) {
				if (gr.part() != part) {
					continue;
				}
				int lock = gr.lock() + off;
				if (lock > last && lock <= t) {
					Vec3 at = HulkbusterVeronicaClient.partWorld(p, part, 1f);
					for (int n = 0; n < 5; n++) {
						level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, r.nextGaussian() * 0.14, 0.04 + r.nextFloat() * 0.12,
								r.nextGaussian() * 0.14);
					}
					level.playLocalSound(at.x, at.y, at.z, IronManSounds.CLAMP, SoundSource.PLAYERS, 0.5f, 0.85f + 0.3f * r.nextFloat(), false);
				}
			}
			int done = HulkbusterPlateSchedule.partDone(part);
			if (done > last && done <= t) {
				Vec3 at = HulkbusterVeronicaClient.partWorld(p, part, 1f);
				level.playLocalSound(at.x, at.y, at.z, IronManSounds.POWER_UP, SoundSource.PLAYERS, 0.7f, 1.1f, false);
			}
		}
		PART_TICK.keySet().removeIf(id -> level.getEntity(id) == null);
	}
}
