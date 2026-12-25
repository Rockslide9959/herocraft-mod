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
	/** {@link #SETTLE} for the pilot mixin: the call is whole this long after its last lock. */
	public static final float SETTLE_TICKS = SETTLE;

	/**
	 * v0.17.7 round 9: the pod age from which every piece below the helmet has clamped on and settled -- from here only the pilot's head
	 * is drawn (in the open helmet), so nothing of the body (or a layer drawn on it) shows through the suit's seams.
	 */
	public static float bodyEnclosedAt() {
		int m = 0;
		for (HulkbusterCallSchedule.Part p : HulkbusterCallSchedule.PARTS) {
			if (p.part() != HulkbusterParts.HEAD) {
				m = Math.max(m, p.lock());
			}
		}
		return m + SETTLE;
	}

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

	/**
	 * v0.17.7: how much bigger the pilot is drawn this frame. v0.17.7 round 9 (user: never grow the player model): always 1 -- in the
	 * build and climbing in / out alike; the pilot is placed by {@link #pilotLift} alone. Kept for the callers (renderer / camera mixins).
	 */
	public static float pilotScale(Player p, float partial) {
		return HulkbusterPlateSchedule.PILOT_SCALE;
	}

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
		final float age, partial;
		final Vec3 feet;
		final Matrix4f origin, invOrigin;
		/** Parts whose plates may only be seen in flight (first person: the head / torso would fill the view). */
		int fpHide;
		final Vec3[] centers;
		/** v0.17.7 (user-approved moveset): a part replacement -- only this part's groups build, shifted by {@link #offset}; -1 = the full build. */
		final int part;
		final int offset;
		/** v0.17.7 round 9: this frame's centre (from the feet, world axes) and outward normal of each call part's folded panel. */
		final Vector3f[] flatMain = new Vector3f[HulkbusterCallSchedule.PARTS.size()];
		/** v0.18.11: a replacement limb: its socket, elbow and length (from the feet, world axes), noted as its top bones are drawn. */
		Vector3f socket, elbow, along;
		final Vector3f[] flatNormal = new Vector3f[HulkbusterCallSchedule.PARTS.size()];

		Frame(Player player, HulkbusterPodEntity pod, float partial, Matrix4f origin) {
			this(player, pod, partial, origin, -1);
		}

		Frame(Player player, HulkbusterPodEntity pod, float partial, Matrix4f origin, int part) {
			this.part = part;
			this.offset = part < 0 ? 0 : HulkbusterPlateSchedule.partOffset(part);
			this.player = player;
			this.pod = pod;
			this.age = pod.age(partial);
			this.partial = partial;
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
		// v0.17.7 (user: "make the hulkbuster suitup and suit build animation the same to how the micro repeater suitup works"): the
		// full call and a replacement part both build on Micro-Repeaters style (the plate-by-plate path below is kept for reference)
		if (f.part < 0) {
			// v0.17.7 round 9 (user: "the flat part faces (slightly thicker to show its compacted) fly to the players model and then the
			// suit builds itself"): the full call flies flat folded panels that latch on and unfold plate by plate
			renderFlatCallBone(f, poseStack, bone, buffer, light, overlay, colour);
			return;
		}
		if (HulkbusterCallSchedule.limb(f.part)) {
			renderLimbBone(f, poseStack, bone, buffer, light, overlay, colour); // v0.18.11
			return;
		}
		if (MICRO_REPLACEMENTS) {
			renderCallBone(f, poseStack, bone, buffer, light, overlay, colour);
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

	/** v0.17.7: replacement parts use the Micro-Repeaters build too. */
	static final boolean MICRO_REPLACEMENTS = true;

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
			Vector3f[] box = null;
			for (GeoQuad quad : cube.quads()) {
				if (quad == null) {
					continue;
				}
				char fc = face(quad.direction());
				int k = HulkbusterCallSchedule.partOf(name, fc);
				int launch = k < 0 ? -1 : f.part < 0 ? parts.get(k).launch() : HulkbusterCallSchedule.partLaunch(k, f.part);
				if (launch < 0) {
					// not built in this frame: on already (a replacement's other parts), or uncovered faces after the whole call
					if (f.part >= 0 || f.age >= HulkbusterCallSchedule.lastLock()) {
						quad(c, cn, cube, quad, buffer, light, overlay, colour);
					}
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
				centers[k] = new Vec3(cw.x, cw.y, cw.z);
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
						Matrix4f hm = hinge(HulkbusterPlateSchedule.VISOR, rest[0], rest[1], toWorld, quad, 1f - smooth(v));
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

	// ======================================================================== v0.17.7 round 9: flat folded panels (Micro-Repeaters look)

	/**
	 * Depth of a folded panel in flight (blocks): the Micro-Repeaters' 1.1 px panel scaled to the 1.5x Hulkbuster (1.65 px) and made a
	 * bit thicker still (user: "slightly thicker to show its compacted") -- 2.4 model px.
	 */
	static final float FLAT_THICK = 2.4f / 16f;
	/** Micro-Repeaters timing: a plate starts {@code SPREAD * score} into the unfold and takes {@code PLATE_SHARE} of it to grow. */
	private static final float FLAT_SPREAD = 0.72f, FLAT_PLATE_SHARE = 0.28f;
	/** Micro-Repeaters' 0.9 px pop / 0.7 px latch jolt / 2 px tiles / 6 px ring, scaled x1.5 to the Hulkbuster (blocks). */
	private static final float FLAT_POP = 1.35f / 16f, FLAT_JOLT = 1.05f / 16f, FLAT_TILE = 3f / 16f, FLAT_RING = 9f / 16f;
	/** A plate this close to the latch (blocks) grows out of its own centre instead of an edge. */
	private static final float FLAT_NEAR = 2f / 16f;
	/** The faceplate swings shut from this far open (radians, ~12 degrees, the Micro-Repeaters' 10 scaled up a touch for the big visor). */
	private static final float FLAT_VISOR_OPEN = 0.21f;

	/** One call part's panel geometry, in the body's rest model space (GeckoLib vertex space, blocks). */
	static final class PartGeo {
		/** The face it folds flat onto: N S E W U D. */
		char main;
		Vector3f latch, normal, mainCentre;
		/** null = the unfold spreads out radially from the latch; else it runs along this axis from it. */
		Vector3f axis;
		float length = 1f, maxScore = 1f;
		/** The faceplate's hinge (top edge of the face). */
		Vector3f hinge;

		float score(Vector3f c) {
			Vector3f rel = new Vector3f(c).sub(latch);
			if (axis == null) {
				return rel.length() / length;
			}
			float along = rel.dot(axis);
			Vector3f perp = new Vector3f(rel).sub(new Vector3f(axis).mul(along));
			return Math.max(0f, along) / length + 0.35f * perp.length() / FLAT_RING;
		}

		/** 0..{@code FLAT_SPREAD}: when in the unfold a plate centred at {@code c} starts. */
		float start(Vector3f c) {
			return FLAT_SPREAD * Mth.clamp(score(c) / maxScore, 0f, 1f);
		}
	}

	private static GeoBone geoRoot;
	private static PartGeo[] partGeo;

	/** The panel geometry of every call part of the body {@code any} belongs to (worked out once per baked model). */
	static PartGeo[] partGeo(GeoBone any) {
		GeoBone root = any;
		while (root.getParent() != null) {
			root = root.getParent();
		}
		if (root == geoRoot && partGeo != null) {
			return partGeo;
		}
		List<HulkbusterCallSchedule.Part> parts = HulkbusterCallSchedule.PARTS;
		@SuppressWarnings("unchecked")
		List<GeoQuad>[] quads = new List[parts.size()];
		@SuppressWarnings("unchecked")
		List<Character>[] chars = new List[parts.size()];
		for (int k = 0; k < parts.size(); k++) {
			quads[k] = new java.util.ArrayList<>();
			chars[k] = new java.util.ArrayList<>();
		}
		collect(root, quads, chars);
		PartGeo[] out = new PartGeo[parts.size()];
		for (int k = 0; k < parts.size(); k++) {
			out[k] = buildGeo(parts.get(k).name(), quads[k], chars[k]);
		}
		geoRoot = root;
		partGeo = out;
		return out;
	}

	private static void collect(GeoBone bone, List<GeoQuad>[] quads, List<Character>[] chars) {
		for (GeoCube cube : bone.getCubes()) {
			for (GeoQuad q : cube.quads()) {
				if (q == null) {
					continue;
				}
				char fc = face(q.direction());
				int k = HulkbusterCallSchedule.partOf(bone.getName(), fc);
				if (k >= 0) {
					quads[k].add(q);
					chars[k].add(fc);
				}
			}
		}
		for (GeoBone c : bone.getChildBones()) {
			collect(c, quads, chars);
		}
	}

	private static Vector3f centreOf(GeoQuad q) {
		Vector3f m = new Vector3f();
		for (GeoVertex v : q.vertices()) {
			m.add(v.position());
		}
		return m.div(Math.max(1, q.vertices().length));
	}

	/** Which face part {@code name} folds onto, where it latches, and which way it unfolds -- the Micro-Repeaters table, per part. */
	private static PartGeo buildGeo(String name, List<GeoQuad> quads, List<Character> chars) {
		PartGeo g = new PartGeo();
		boolean outerSide = name.endsWith("gauntlet") || name.endsWith("hip");
		if (outerSide) {
			// the side facing away from the body (the right limb's outer side is one of E / W, the left limb's the other)
			float e = 0f, w = 0f;
			int ne = 0, nw = 0;
			for (int i = 0; i < quads.size(); i++) {
				float ax = Math.abs(centreOf(quads.get(i)).x);
				if (chars.get(i) == 'E') {
					e += ax;
					ne++;
				} else if (chars.get(i) == 'W') {
					w += ax;
					nw++;
				}
			}
			g.main = (ne == 0 ? 0f : e / ne) >= (nw == 0 ? 0f : w / nw) ? 'E' : 'W';
		} else if (name.endsWith("shoulder")) {
			g.main = 'U';
		} else if (name.equals("chest") || name.equals("faceplate")) {
			g.main = 'N';
		} else {
			g.main = 'S'; // back, helmet, boots (the heel)
		}
		Vector3f mn = new Vector3f(Float.MAX_VALUE), mx = new Vector3f(-Float.MAX_VALUE);
		Vector3f n = null;
		for (int i = 0; i < quads.size(); i++) {
			if (chars.get(i) != g.main) {
				continue;
			}
			for (GeoVertex v : quads.get(i).vertices()) {
				mn.min(v.position());
				mx.max(v.position());
			}
			if (n == null) {
				n = new Vector3f(quads.get(i).normal());
			}
		}
		if (n == null || n.lengthSquared() < 1.0e-6f) {
			n = new Vector3f(0, 0, -1);
		}
		n.normalize();
		g.normal = n;
		Vector3f c = new Vector3f(mn).add(mx).mul(0.5f);
		float h = mx.y - mn.y;
		float plane = -Float.MAX_VALUE;
		for (int i = 0; i < quads.size(); i++) {
			if (chars.get(i) == g.main) {
				for (GeoVertex v : quads.get(i).vertices()) {
					plane = Math.max(plane, v.position().dot(n));
				}
			}
		}
		Vector3f l = new Vector3f(c);
		if (name.equals("chest") || name.equals("back")) {
			l.y = mn.y + 0.72f * h; // the reactor / the spine between the shoulder blades
		} else if (name.endsWith("gauntlet")) {
			l.y = mn.y + 0.12f * h; // the outer side of the fist: wraps the hand, then rolls up the forearm
		} else if (name.endsWith("boot")) {
			l.y = mn.y + 0.15f * h; // the heel: the boot closes from the heel up
		} else if (name.endsWith("hip")) {
			l.y = mn.y + 0.88f * h; // the outer hip, running down the thigh
		} else if (name.equals("faceplate")) {
			l.y = mx.y;
		}
		l.add(new Vector3f(n).mul(plane - l.dot(n)));
		g.latch = l;
		g.mainCentre = new Vector3f(c).add(new Vector3f(n).mul(plane - c.dot(n)));
		g.hinge = new Vector3f(c.x, mx.y, c.z); // the faceplate's top front edge
		g.hinge.add(new Vector3f(n).mul(plane - g.hinge.dot(n)));
		if (name.equals("helmet")) {
			g.axis = new Vector3f(n).negate(); // back to front
		} else if (name.endsWith("shoulder") || name.endsWith("hip")) {
			g.axis = new Vector3f(0, -1, 0);
		} else if (name.endsWith("gauntlet") || name.endsWith("boot")) {
			g.axis = new Vector3f(0, 1, 0);
		}
		float len = 1.0e-3f;
		for (GeoQuad q : quads) {
			for (GeoVertex v : q.vertices()) {
				Vector3f rel = new Vector3f(v.position()).sub(l);
				len = Math.max(len, g.axis == null ? rel.length() : rel.dot(g.axis));
			}
		}
		g.length = len;
		float max = 1.0e-3f;
		for (GeoQuad q : quads) {
			max = Math.max(max, g.score(centreOf(q)));
			for (GeoVertex v : q.vertices()) {
				max = Math.max(max, g.score(v.position()));
			}
		}
		g.maxScore = max;
		return g;
	}

	/**
	 * v0.17.7 round 9 (user: "change it to be the same as the micro repeater suitup ... the flat part faces (slightly thicker to show
	 * its compacted) fly to the players model and then the suit builds itself"): each {@link HulkbusterCallSchedule} part is folded flat
	 * onto one of its faces ({@link PartGeo#main}) -- that face at full size, backed by a {@link #FLAT_THICK} slab -- and flies out of the
	 * pod's hatch on its own arc, tumbling into line; it lands on its spot with a jolt ({@code LATCH}), then the rest of the part folds
	 * out of it plate by plate ({@code UNFOLD}): ~3 px tiles, each growing out of its edge nearest the latch in the part's sweep order
	 * (the chest / back spread from the reactor / spine, gauntlets wrap the fist then roll up the forearm, boots close from the heel up,
	 * shoulders and hips run down, the helmet closes back to front) while the slab thins away; the faceplate swings shut on its top edge.
	 */
	static void renderFlatCallBone(Frame f, PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour) {
		List<HulkbusterCallSchedule.Part> parts = HulkbusterCallSchedule.PARTS;
		PartGeo[] geo = partGeo(bone);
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
				float t = f.age - pt.launch();
				if (t < 0f) {
					continue;
				}
				float u = t / pt.flight();
				if ((f.fpHide & (1 << pt.part())) != 0 && u >= 0.7f) {
					continue; // first person: the head / torso pieces are only seen flying in
				}
				float since = t - pt.flight() - pt.unfold();
				if (since >= SETTLE) {
					quad(c, cn, cube, quad, buffer, light, overlay, colour);
					continue;
				}
				PartGeo g = geo[k];
				boolean main = fc == g.main;
				if (toWorld == null) {
					toWorld = new Matrix4f(f.invOrigin).mul(c);
				}
				if (f.flatMain[k] == null) {
					// one centre per part per frame, so the panels of its bones (forearm + hand, shin + foot) fly as one
					f.flatMain[k] = toWorld.transformPosition(new Vector3f(g.mainCentre), new Vector3f());
					Vector3f nw = toWorld.transformDirection(new Vector3f(g.normal), new Vector3f());
					f.flatNormal[k] = nw.lengthSquared() < 1.0e-8f ? new Vector3f(0, 0, 1) : nw.normalize();
					centers[k] = new Vec3(f.flatMain[k].x, f.flatMain[k].y, f.flatMain[k].z);
				}
				if (since >= 0f) {
					// the clamp settling: a push in and a rebound
					float kk = since / SETTLE;
					Vector3f[] rest = restOf(toWorld, quad);
					float push = (k == HulkbusterCallSchedule.BIG_CLAMP ? 0.1f : 0.05f) * Mth.sin(kk * Mth.PI) * (1f - kk);
					Matrix4f m = new Matrix4f().translate(new Vector3f(rest[1]).mul(-push));
					Matrix4f pose = new Matrix4f(f.origin).mul(m).mul(f.invOrigin).mul(c);
					quad(pose, pose.normal(new Matrix3f()), cube, quad, buffer, light, overlay, colour);
					continue;
				}
				if (!main && u < 1f) {
					continue; // folded away inside the panel
				}
				float built = t - pt.flight();
				int latch = HulkbusterCallSchedule.LATCH;
				float v = Mth.clamp((built - latch) / Math.max(1f, pt.unfold() - latch), 0f, 1f);
				if (main) {
					Matrix4f pose;
					float depth;
					if (u < 1f) {
						pose = new Matrix4f(f.origin).mul(flatFlying(f, k, pt, u)).mul(f.invOrigin).mul(c);
						depth = 1f;
					} else if (pt.kind() == HulkbusterCallSchedule.VISOR) {
						// the faceplate: lands at its top edge open a little, swings shut and seals with a small overshoot
						float e = smooth(v);
						float ang = FLAT_VISOR_OPEN * (1f - e) - (v > 0.85f ? 0.035f * Mth.sin((v - 0.85f) / 0.15f * Mth.PI) : 0f);
						pose = new Matrix4f(c).translate(g.hinge).rotate(new Quaternionf().rotationX(ang)).translate(-g.hinge.x, -g.hinge.y,
								-g.hinge.z);
						depth = 1f - smooth(v / 0.5f);
					} else {
						// the latch: pressed in along its face, then back; the slab thins as the rest unfolds out of it
						float jolt = built < latch ? Mth.sin(Mth.PI * Math.max(0f, built) / latch) * FLAT_JOLT : 0f;
						pose = new Matrix4f(c).translate(new Vector3f(g.normal).mul(-jolt));
						depth = 1f - v;
					}
					Matrix3f pn = pose.normal(new Matrix3f());
					quad(pose, pn, cube, quad, buffer, light, overlay, colour);
					if (depth > 0.02f) {
						flatBacking(pose, pn, quad, depth, buffer, light, overlay, colour);
					}
					continue;
				}
				if (built < latch) {
					continue;
				}
				flatUnfold(c, cn, quad, g, v, buffer, light, overlay, colour);
			}
			poseStack.popPose();
		}
	}

	/** A folded panel in flight: out of the hatch on its own arc (in from outside the body), tumbling into line just before it lands. */
	private static Matrix4f flatFlying(Frame f, int k, HulkbusterCallSchedule.Part pt, float u) {
		Vector3f cw = f.flatMain[k], nw = f.flatNormal[k];
		Vec3 hatch = f.pod.podAt(pt.launch()).add(0, 1.3, 0).subtract(f.feet);
		Vector3f s = new Vector3f((float) hatch.x + (hash(k, 21) - 0.5f) * 0.6f, (float) hatch.y + (hash(k, 27) - 0.5f) * 0.3f,
				(float) hatch.z + (hash(k, 22) - 0.5f) * 0.6f);
		Vector3f dir = new Vector3f(cw).sub(s);
		float dist = dir.length();
		Vector3f side = new Vector3f(-dir.z, 0f, dir.x);
		side = side.lengthSquared() < 1.0e-6f ? new Vector3f(1, 0, 0) : side.normalize();
		float sway = (k % 2 == 0 ? 1f : -1f) * (0.12f + 0.05f * (k % 3)) * dist;
		Vector3f ctrl = new Vector3f(s).add(cw).mul(0.5f).add(0f, 0.22f * dist + 0.6f, 0f).add(side.mul(sway))
				.add(new Vector3f(nw.x, 0f, nw.z).mul(1.2f));
		float e = u < 0.5f ? 2f * u * u : 1f - (-2f * u + 2f) * (-2f * u + 2f) / 2f;
		float a = (1f - e) * (1f - e), b = 2f * (1f - e) * e, cc = e * e;
		Vector3f pos = new Vector3f(s).mul(a).add(new Vector3f(ctrl).mul(b)).add(new Vector3f(cw).mul(cc));
		double ax = k * 1.618;
		Vector3f axis = new Vector3f((float) Math.cos(ax), 0.6f, (float) Math.sin(ax)).normalize();
		float tumble = (1f - u) * (1f - u) * 2f * Mth.PI;
		return new Matrix4f().translate(pos).rotate(new Quaternionf().rotationAxis(tumble, axis)).translate(-cw.x, -cw.y, -cw.z);
	}

	/** The panel's back and its four edges, {@code FLAT_THICK * depth} behind the face, in the face's own texels (shaded darker). */
	private static void flatBacking(Matrix4f pose, Matrix3f normalMat, GeoQuad quad, float depth, VertexConsumer buffer, int light,
			int overlay, int colour) {
		GeoVertex[] vs = quad.vertices();
		if (vs.length != 4) {
			return;
		}
		Vector3f n = new Vector3f(quad.normal());
		if (n.lengthSquared() < 1.0e-8f) {
			return;
		}
		n.normalize();
		Vector3f off = new Vector3f(n).mul(-FLAT_THICK * depth);
		Vector3f[] front = new Vector3f[4], back = new Vector3f[4];
		Vector3f centre = new Vector3f();
		for (int i = 0; i < 4; i++) {
			front[i] = new Vector3f(vs[i].position());
			back[i] = new Vector3f(front[i]).add(off);
			centre.add(new Vector3f(front[i]).mul(0.25f));
		}
		int backCol = shade(colour, 0.55f), edgeCol = shade(colour, 0.69f);
		Vector3f bn = normalMat.transform(new Vector3f(n).negate());
		for (int i = 3; i >= 0; i--) {
			vertex(pose, back[i], backCol, vs[i].texU(), vs[i].texV(), overlay, light, bn, buffer);
		}
		for (int i = 0; i < 4; i++) {
			int i1 = (i + 1) % 4;
			Vector3f out = new Vector3f(front[i]).add(front[i1]).mul(0.5f).sub(centre);
			out.sub(new Vector3f(n).mul(out.dot(n)));
			if (out.lengthSquared() < 1.0e-8f) {
				continue;
			}
			Vector3f on = normalMat.transform(out.normalize());
			vertex(pose, front[i], edgeCol, vs[i].texU(), vs[i].texV(), overlay, light, on, buffer);
			vertex(pose, front[i1], edgeCol, vs[i1].texU(), vs[i1].texV(), overlay, light, on, buffer);
			vertex(pose, back[i1], edgeCol, vs[i1].texU(), vs[i1].texV(), overlay, light, on, buffer);
			vertex(pose, back[i], edgeCol, vs[i].texU(), vs[i].texV(), overlay, light, on, buffer);
		}
	}

	/**
	 * One face of a part folding out of its panel (Micro-Repeaters {@code drawPlate}): split into ~3 px tiles, each appearing at its
	 * {@link PartGeo#start} and growing over {@link #FLAT_PLATE_SHARE} of the unfold out of its edge nearest the latch (from its centre
	 * right at the latch), standing a little proud and dark and settling in flush.
	 */
	private static void flatUnfold(Matrix4f pose, Matrix3f normalMat, GeoQuad quad, PartGeo g, float v, VertexConsumer buffer, int light,
			int overlay, int colour) {
		GeoVertex[] vs = quad.vertices();
		if (vs.length != 4) {
			return;
		}
		Vector3f ln = new Vector3f(quad.normal());
		if (ln.lengthSquared() > 1.0e-8f) {
			ln.normalize();
		}
		Vector3f normal = normalMat.transform(new Vector3f(ln));
		if (normal.lengthSquared() > 1.0e-8f) {
			normal.normalize();
		}
		Vector3f p0 = vs[0].position(), p1 = vs[1].position(), p2 = vs[2].position(), p3 = vs[3].position();
		int na = Mth.clamp(Math.round(p0.distance(p1) / FLAT_TILE), 1, 10), nb = Mth.clamp(Math.round(p0.distance(p3) / FLAT_TILE), 1, 10);
		for (int i = 0; i < na; i++) {
			for (int j = 0; j < nb; j++) {
				float a0 = i / (float) na, a1 = (i + 1) / (float) na, b0 = j / (float) nb, b1 = (j + 1) / (float) nb;
				float[][] prm = { { a0, b0 }, { a1, b0 }, { a1, b1 }, { a0, b1 } };
				Vector3f[] cr = new Vector3f[4];
				float[][] uv = new float[4][2];
				for (int q = 0; q < 4; q++) {
					cr[q] = bilerp(p0, p1, p2, p3, prm[q][0], prm[q][1]);
					uv[q][0] = Mth.lerp(prm[q][1], Mth.lerp(prm[q][0], vs[0].texU(), vs[1].texU()), Mth.lerp(prm[q][0], vs[3].texU(), vs[2].texU()));
					uv[q][1] = Mth.lerp(prm[q][1], Mth.lerp(prm[q][0], vs[0].texV(), vs[1].texV()), Mth.lerp(prm[q][0], vs[3].texV(), vs[2].texV()));
				}
				Vector3f cen = new Vector3f(cr[0]).add(cr[1]).add(cr[2]).add(cr[3]).mul(0.25f);
				float e = smooth((v - g.start(cen)) / FLAT_PLATE_SHARE);
				if (e <= 0.001f) {
					continue;
				}
				Vector3f[] at = new Vector3f[4];
				for (int q = 0; q < 4; q++) {
					at[q] = new Vector3f(cr[q]);
				}
				if (e < 1f) {
					if (cen.distance(g.latch) < FLAT_NEAR) {
						for (int q = 0; q < 4; q++) {
							at[q] = new Vector3f(cen).lerp(cr[q], e);
						}
					} else {
						int best = 0;
						float bd = Float.MAX_VALUE;
						for (int q = 0; q < 4; q++) {
							float d = new Vector3f(cr[q]).add(cr[(q + 1) % 4]).mul(0.5f).distance(g.latch);
							if (d < bd - 1.0e-5f) {
								bd = d;
								best = q;
							}
						}
						int q0 = best, q1 = (best + 1) % 4, q2 = (best + 2) % 4, q3 = (best + 3) % 4;
						at[q3] = new Vector3f(cr[q0]).lerp(cr[q3], e);
						at[q2] = new Vector3f(cr[q1]).lerp(cr[q2], e);
					}
				}
				Vector3f pop = new Vector3f(ln).mul((1f - e) * FLAT_POP);
				int col = shade(colour, 0.72f + 0.28f * e);
				for (int q = 0; q < 4; q++) {
					vertex(pose, new Vector3f(at[q]).add(pop), col, uv[q][0], uv[q][1], overlay, light, normal, buffer);
				}
			}
		}
	}

	private static void vertex(Matrix4f pose, Vector3f p, int colour, float u, float v, int overlay, int light, Vector3f n, VertexConsumer buffer) {
		Vector4f w = pose.transform(new Vector4f(p.x, p.y, p.z, 1f));
		buffer.addVertex(w.x(), w.y(), w.z(), colour, u, v, overlay, light, n.x(), n.y(), n.z());
	}

	/** {@code colour} (ARGB) with its RGB scaled by {@code s}. */
	private static int shade(int colour, float s) {
		int a = colour >>> 24, r = (colour >> 16) & 255, g = (colour >> 8) & 255, b = colour & 255;
		return a << 24 | Math.min(255, (int) (r * s)) << 16 | Math.min(255, (int) (g * s)) << 8 | Math.min(255, (int) (b * s));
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
