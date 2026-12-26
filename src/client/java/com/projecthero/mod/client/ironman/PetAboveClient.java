package com.projecthero.mod.client.ironman;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.IronManFlightFxClient;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.ironman.IronManFlightLook;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.PetAbove;
import com.projecthero.mod.ironman.entity.PetBody;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;

/**
 * v0.18.11: draws a suit coming down on an animal from above and folding itself round it ({@link PetAboveRig} has the sums). The animal's
 * layer only hands over where its bones are; everything else is drawn here after the entities: the suit's own armour on the sentry's stand,
 * every quad of it cut into the rig's panels and their strips, so it wears its own texture, damage and lights, and the animal's plates on the back of them.
 */
final class PetAboveClient {
	private static final int DARK = 0xFF50565E;
	private static final float PX = 1f / 16f;

	/** One suit over one animal. */
	private static final class Show implements PetAboveRig.Pose {
		final PetAboveRig rig;
		final Matrix4f[] bones = new Matrix4f[10];
		ResourceLocation[] texture;
		int texSize;
		/** The animal, the last time it was drawn. */
		LivingEntity pet;
		Vec3 at;
		float yaw;
		/** How high over its feet the suit hangs; NaN = not known yet. */
		float hang = Float.NaN;
		float clock = PetAbove.START, turned = PetAbove.ON_TICKS;
		/** Its suit's panels, bone by bone. */
		final Map<GeoBone, List<Bit>> cut = new IdentityHashMap<>();
		/** For each tile: the faces of the animal's plates on it, and the dark inside of them. */
		final List<Skin> skins = new ArrayList<>();

		Show(PetBody kind, boolean ridden) {
			rig = new PetAboveRig(PetFur.animal(kind), ridden);
		}

		@Override
		public Matrix4f bone(WolfArmorPlates.Bone bone, int limb) {
			return bones[slot(bone, limb)];
		}
	}

	private static int slot(WolfArmorPlates.Bone bone, int limb) {
		return switch (bone) {
			case HEAD -> 0;
			case MANE -> 1;
			case BODY -> 2;
			case TAIL -> 3;
			case LEG -> 4 + (limb & 3);
			case EMITTER -> 8 + (limb & 1);
		};
	}

	/** A flat piece with its texture: corners in the space of a panel or a plate (px), which way it faces there. */
	private record Face(float[][] v, Vector3f n) {
	}

	/** A face of the suit on tile {@code tile}. */
	private record Bit(int tile, Face face) {
	}

	private record Skin(List<Face> outside, List<Face> inside) {
	}

	private static final Map<Integer, Show> SHOWS = new HashMap<>();
	/** The one being drawn. */
	private static Show drawing;

	private PetAboveClient() {
	}

	/** Is this suit drawn here just now? (Not before the animal has been: until then it hangs there as it came.) */
	static boolean showing(IronManSentryEntity s) {
		return s.overPet() && SHOWS.containsKey(s.getId());
	}

	static boolean drawing() {
		return drawing != null;
	}

	/** How much of the suit's own shadow is left. */
	static float shadow(IronManSentryEntity s) {
		Show w = SHOWS.get(s.getId());
		return w == null ? 1f : 1f - PetAboveRig.smooth((w.clock - 10f) / 30f);
	}

	static void tick(Minecraft mc) {
		if (mc.level == null) {
			SHOWS.clear();
		} else if (!SHOWS.isEmpty()) {
			SHOWS.keySet().removeIf(id -> !(mc.level.getEntity(id) instanceof IronManSentryEntity s && s.overPet()));
		}
	}

	private static float clock(Show w, IronManSentryEntity s, float partial) {
		if (s.stepKind() == IronManSentryEntity.STEP_PET_ABOVE) {
			w.turned = w.clock = Math.min(PetAbove.ON_TICKS, PetAbove.START + s.stepAge(partial));
		} else {
			w.clock = Math.max(0f, w.turned - s.stepAge(partial) * PetAbove.BACK_SPEED);
		}
		return w.clock;
	}

	/** World less {@code cam} -> the animal's own frame (its feet, y up, -z ahead, x its right), turned round. */
	private static Matrix4f frame(Vec3 at, float yaw, Vec3 cam) {
		return new Matrix4f().translation((float) (at.x - cam.x), (float) (at.y - cam.y), (float) (at.z - cam.z)).rotateY((180f - yaw) * Mth.DEG_TO_RAD);
	}

	/** From the animal's layer, once a frame, instead of its own drawing: notes where every bone is. {@code tex}: its armour's texture and lights. */
	static void onPet(PoseStack pose, LivingEntity pet, IronManSentryEntity s, PetBody kind, ResourceLocation[] tex, int texSize, float partial, DogClimbClient.Bones bones) {
		Show w = SHOWS.computeIfAbsent(s.getId(), k -> new Show(kind, pet.isVehicle()));
		w.pet = pet;
		w.texture = tex;
		w.texSize = texSize;
		w.at = pet.getPosition(partial);
		w.yaw = Mth.rotLerp(partial, pet.yBodyRotO, pet.yBodyRot);
		Matrix4f back = frame(w.at, w.yaw, Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()).invert();
		boolean dog = kind == PetBody.WOLF;
		for (WolfArmorPlates.Bone b : WolfArmorPlates.Bone.values()) {
			for (int l = 0; l < (b == WolfArmorPlates.Bone.LEG ? 4 : b == WolfArmorPlates.Bone.EMITTER ? 2 : 1); l++) {
				pose.pushPose();
				bones.bone(pose, new WolfArmorPlates.Plate(b == WolfArmorPlates.Bone.MANE && !dog ? WolfArmorPlates.Bone.BODY : b, "", null), l);
				w.bones[slot(b, l)] = new Matrix4f(back).mul(pose.last().pose());
				pose.popPose();
			}
		}
		if (w.skins.isEmpty()) {
			for (PetAboveRig.Tile q : w.rig.tiles) {
				w.skins.add(q.under ? new Skin(List.of(), List.of()) : skin(q.dog, texSize, q.face && kind != PetBody.PARROT && kind != PetBody.ALLAY && kind != PetBody.AXOLOTL));
			}
		}
	}

	/** After the entities: every suit that is closing round an animal. */
	static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (SHOWS.isEmpty() || mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		Vec3 cam = ctx.camera().getPosition();
		for (Map.Entry<Integer, Show> en : SHOWS.entrySet()) {
			if (!(mc.level.getEntity(en.getKey()) instanceof IronManSentryEntity s) || !s.overPet()) {
				continue;
			}
			Show w = en.getValue();
			float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(!mc.level.tickRateManager().isEntityFrozen(s));
			if (w.pet.isAlive() && !w.pet.isRemoved()) {
				w.at = w.pet.getPosition(partial);
				w.yaw = Mth.rotLerp(partial, w.pet.yBodyRotO, w.pet.yBodyRot);
			}
			if (Float.isNaN(w.hang)) {
				arrive(w, s, partial);
			}
			float t = clock(w, s, partial);
			w.rig.solve(w, t, w.hang);
			Matrix4f frame = frame(w.at, w.yaw, cam);
			int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(w.at.add(0, 0.8, 0)));
			PoseStack pose = ctx.matrixStack();
			pose.pushPose();
			pose.translate(w.at.x - cam.x, w.at.y - cam.y, w.at.z - cam.z);
			drawing = w;
			try {
				mc.getEntityRenderDispatcher().getRenderer(s).render(s, w.yaw, partial, pose, ctx.consumers(), light);
			} finally {
				drawing = null;
				pose.popPose();
			}
			plates(w, frame, ctx.consumers(), s, light);
			jets(w, frame, ctx, s, partial);
		}
	}

	/** How it hung in the air when it began: it starts from there. */
	private static void arrive(Show w, IronManSentryEntity s, float partial) {
		Vec3 to = new Vec3(s.lerpTargetX(), s.lerpTargetY(), s.lerpTargetZ());
		w.hang = (float) (to.y - w.pet.getY());
		if (s.stepKind() != IronManSentryEntity.STEP_PET_ABOVE) {
			return;
		}
		Vec3 off = s.getPosition(partial).subtract(w.at).subtract(0, w.hang, 0);
		Vector3f from = frame(Vec3.ZERO, w.yaw, Vec3.ZERO).invert().transformPosition(new Vector3f((float) off.x, (float) off.y, (float) off.z));
		if (from.length() < 1.5f) {
			w.rig.cameFrom.set(from);
		}
		w.rig.cameTurned = Mth.wrapDegrees(w.yaw - s.getViewYRot(partial));
		int[] channel = { IronManSentryEntity.P_RARM_X, IronManSentryEntity.P_RARM_Z, IronManSentryEntity.P_LARM_X, IronManSentryEntity.P_LARM_Z, IronManSentryEntity.P_RLEG_X,
				IronManSentryEntity.P_LLEG_X, IronManSentryEntity.P_HEAD_X, IronManSentryEntity.P_HEAD_Y };
		for (int i = 0; i < channel.length; i++) {
			w.rig.came[i] = s.pose(channel[i], partial);
		}
	}

	// ------------------------------------------------------------------ cutting

	/** What is left of a polygon on one side of {@code at} along {@code axis}. */
	private static List<float[]> clip(List<float[]> in, int axis, float at, boolean above) {
		List<float[]> out = new ArrayList<>(in.size() + 1);
		for (int i = 0; i < in.size(); i++) {
			float[] a = in.get(i), b = in.get((i + 1) % in.size());
			boolean ka = above ? a[axis] >= at - 1.0e-5f : a[axis] <= at + 1.0e-5f, kb = above ? b[axis] >= at - 1.0e-5f : b[axis] <= at + 1.0e-5f;
			if (ka) {
				out.add(a);
			}
			if (ka != kb) {
				float k = (at - a[axis]) / (b[axis] - a[axis]);
				float[] c = new float[5];
				for (int q = 0; q < 5; q++) {
					c[q] = a[q] + (b[q] - a[q]) * k;
				}
				out.add(c);
			}
		}
		return out;
	}

	/** {@code box}: x0 y0 z0 x1 y1 z1. Null = nothing left. */
	private static List<float[]> clip(List<float[]> p, float[] box) {
		for (int a = 0; a < 3; a++) {
			if (box[a] > -90f) {
				p = clip(p, a, box[a], true);
			}
			if (p.size() > 2 && box[a + 3] < 90f) {
				p = clip(p, a, box[a + 3], false);
			}
			if (p.size() < 3) {
				return null;
			}
		}
		return p;
	}

	private static List<PetAboveRig.Seg> segs(String bone) {
		return switch (bone) {
			case "helmet", "faceplate" -> List.of(PetAboveRig.Seg.HEAD);
			case "chest" -> List.of(PetAboveRig.Seg.TORSO);
			case "right_upper_arm" -> List.of(PetAboveRig.Seg.UPPER_R, PetAboveRig.Seg.FORE_R);
			case "left_upper_arm" -> List.of(PetAboveRig.Seg.UPPER_L, PetAboveRig.Seg.FORE_L);
			case "right_thigh", "right_boot" -> List.of(PetAboveRig.Seg.THIGH_R, PetAboveRig.Seg.SHIN_R);
			case "left_thigh", "left_boot" -> List.of(PetAboveRig.Seg.THIGH_L, PetAboveRig.Seg.SHIN_L);
			default -> List.of();
		};
	}

	/** Deals a bone's faces out over the panels of its blocks: a wall of the body goes with the panel it lies on, a raised part whole with the nearest one. */
	private static List<Bit> cut(Show w, GeoBone bone) {
		List<Bit> out = new ArrayList<>();
		for (PetAboveRig.Seg s : segs(bone.getName())) {
			float[] h = PetAboveRig.hull(s), reach = { -99f, -99f, -99f, 99f, 99f, 99f };
			switch (s) { // the two blocks of a limb meet at the elbow and the knee
				case UPPER_R, UPPER_L, THIGH_R, THIGH_L -> reach[1] = h[1];
				case FORE_R, FORE_L, SHIN_R, SHIN_L -> reach[4] = h[4];
				default -> {
				}
			}
			for (GeoCube cube : bone.getCubes()) {
				List<List<float[]>> faces = new ArrayList<>();
				List<Vector3f> normals = new ArrayList<>();
				float[] b = { 99f, 99f, 99f, -99f, -99f, -99f };
				for (GeoQuad quad : cube.quads()) {
					if (quad == null) {
						continue;
					}
					List<float[]> p = new ArrayList<>(4);
					for (var v : quad.vertices()) {
						p.add(new float[] { v.position().x() * 16f, v.position().y() * 16f, v.position().z() * 16f, v.texU(), v.texV() });
					}
					p = clip(p, reach);
					if (p == null) {
						continue;
					}
					for (float[] v : p) {
						for (int a = 0; a < 3; a++) {
							b[a] = Math.min(b[a], v[a]);
							b[a + 3] = Math.max(b[a + 3], v[a]);
						}
					}
					faces.add(p);
					normals.add(new Vector3f(quad.normal()));
				}
				if (faces.isEmpty()) {
					continue;
				}
				boolean[] wide = new boolean[3];
				float best = -9f;
				int side = -1;
				for (int a = 0; a < 3; a++) {
					float half = (h[a + 3] - h[a]) / 2, off = ((b[a] + b[a + 3]) - (h[a] + h[a + 3])) / 2 / half;
					wide[a] = b[a + 3] - b[a] > half * 1.3f;
					if (Math.abs(off) > best && panel(w, s, off < 0f ? a : a + 3)) {
						best = Math.abs(off);
						side = off < 0f ? a : a + 3;
					}
				}
				// round the whole block, or (a band round a limb) round it one way
				boolean wall = wide[0] && wide[2] && (wide[1] || b[4] - b[1] > 1.2f || !panel(w, s, b[1] + b[4] < h[1] + h[4] ? 1 : 4));
				for (int i = 0; i < faces.size(); i++) {
					Vector3f n = normals.get(i);
					int f = side;
					if (wall) {
						int a = Math.abs(n.x) > 0.7f ? 0 : Math.abs(n.y) > 0.7f ? 1 : 2;
						f = n.get(a) < 0f ? a : a + 3;
					}
					if (f < 0) {
						continue;
					}
					deal(w, s, h, f, faces.get(i), n, out);
				}
			}
		}
		return out;
	}

	/** Is there a panel on that side of the block? */
	private static boolean panel(Show w, PetAboveRig.Seg s, int side) {
		for (PetAboveRig.Tile q : w.rig.tiles) {
			if (q.seg == s && (side < 3 ? q.n.get(side) < -0.5f : q.n.get(side - 3) > 0.5f)) {
				return true;
			}
		}
		return false;
	}

	/** One face onto the panels on side {@code f} (0..2 low x y z, 3..5 high) of block {@code s}. */
	private static void deal(Show w, PetAboveRig.Seg s, float[] h, int f, List<float[]> face, Vector3f n, List<Bit> out) {
		int axis = f % 3;
		for (int i = 0; i < w.rig.tiles.size(); i++) {
			PetAboveRig.Tile q = w.rig.tiles.get(i);
			if (q.seg != s || (f < 3 ? q.n.get(axis) > -0.5f : q.n.get(axis) < 0.5f)) {
				continue;
			}
			float[] r = new float[6];
			for (int a = 0; a < 3; a++) { // to the edge of the block and whatever sticks out over it
				r[a] = a == axis || q.r[a] <= h[a] + 0.01f ? -99f : q.r[a];
				r[a + 3] = a == axis || q.r[a + 3] >= h[a + 3] - 0.01f ? 99f : q.r[a + 3];
			}
			List<float[]> p = clip(face, r);
			if (p == null) {
				continue;
			}
			Matrix3f in = new Matrix3f(new Vector3f(q.v).cross(q.n), q.v, q.n).transpose();
			Vector3f mid = new Vector3f((q.r[0] + q.r[3]) / 2, (q.r[1] + q.r[4]) / 2, (q.r[2] + q.r[5]) / 2);
			out.add(new Bit(i, new Face(flat(p, mid, in), in.transform(new Vector3f(n)))));
		}
	}

	private static float[][] flat(List<float[]> p, Vector3f mid, Matrix3f in) {
		float[][] v = new float[p.size()][];
		for (int k = 0; k < v.length; k++) {
			float[] a = p.get(k);
			Vector3f x = in.transform(new Vector3f(a[0], a[1], a[2]).sub(mid));
			v[k] = new float[] { x.x, x.y, x.z, a[3], a[4] };
		}
		return v;
	}

	private static final int[][] CORNERS = { { 5, 4, 0, 1 }, { 2, 3, 7, 6 }, { 0, 4, 7, 3 }, { 1, 0, 3, 2 }, { 5, 1, 2, 6 }, { 4, 5, 6, 7 } };
	private static final float[][] NORMALS = { { 0, -1, 0 }, { 0, 1, 0 }, { -1, 0, 0 }, { 0, 0, -1 }, { 1, 0, 0 }, { 0, 0, 1 } };

	/** A plate's box, its texture laid out as {@link IronManBoxes} does. */
	private static List<Face> faces(float[] b, IronManBoxes.Box t, int tex) {
		float[][] c = { { b[0], b[1], b[2] }, { b[3], b[1], b[2] }, { b[3], b[4], b[2] }, { b[0], b[4], b[2] }, { b[0], b[1], b[5] }, { b[3], b[1], b[5] }, { b[3], b[4], b[5] },
				{ b[0], b[4], b[5] } };
		float u = t.u(), v = t.v(), w = t.uw(), h = t.uh(), d = t.ud();
		float[][] rect = { { u + d, v, u + d + w, v + d }, { u + d + w, v + d, u + d + w + w, v }, { u, v + d, u + d, v + d + h }, { u + d, v + d, u + d + w, v + d + h },
				{ u + d + w, v + d, u + d + w + d, v + d + h }, { u + d + w + d, v + d, u + d + w + d + w, v + d + h } };
		List<Face> out = new ArrayList<>(6);
		for (int f = 0; f < 6; f++) {
			float[] r = rect[f];
			float[][] uv = { { r[2], r[1] }, { r[0], r[1] }, { r[0], r[3] }, { r[2], r[3] } }, p = new float[4][];
			for (int i = 0; i < 4; i++) {
				float[] a = c[CORNERS[f][i]];
				p[i] = new float[] { a[0], a[1], a[2], uv[i][0] / tex, uv[i][1] / tex };
			}
			out.add(new Face(p, new Vector3f(NORMALS[f][0], NORMALS[f][1], NORMALS[f][2])));
		}
		return out;
	}

	/** {@code snout}: the part of a visor furthest forward is a sleeve the snout comes out of, open in front (worn, its front is inside the fur). */
	private static Skin skin(PetAboveRig.Group g, int tex, boolean snout) {
		List<Face> outside = new ArrayList<>(), inside = new ArrayList<>();
		float front = 99f;
		for (PetAboveRig.Piece piece : g.pieces) {
			front = Math.min(front, piece.plate().box().z0());
		}
		for (PetAboveRig.Piece piece : g.pieces) {
			IronManBoxes.Box b = piece.plate().box();
			float[] c = piece.box(), in = { c[0] + 0.03f, c[1] + 0.03f, c[2] + 0.03f, c[3] - 0.03f, c[4] - 0.03f, c[5] - 0.03f };
			boolean open = snout && b.z0() == front;
			for (Face f : faces(new float[] { b.x0(), b.y0(), b.z0(), b.x1(), b.y1(), b.z1() }, b, tex)) {
				List<float[]> p = clip(List.of(f.v()), c);
				if (p != null && !(open && Math.abs(f.n().z) > 0.5f)) {
					outside.add(new Face(p.toArray(new float[0][]), f.n()));
				}
			}
			for (Face f : faces(in, b, tex)) {
				if (!(open && Math.abs(f.n().z) > 0.5f)) {
					inside.add(f);
				}
			}
		}
		return new Skin(outside, inside);
	}

	// ------------------------------------------------------------------ drawing

	private static void emit(VertexConsumer vc, Matrix4f m, Matrix3f nm, List<float[]> p, Vector3f normal, float inset, int colour, int light, int overlay) {
		Vector3f n = nm.transform(new Vector3f(normal)).normalize(inset > 0f ? -1f : 1f), x = new Vector3f();
		for (int i = 1; i + 1 < p.size(); i += 2) { // quads; a triangle has its last corner twice
			for (int k = 0; k < 4; k++) {
				float[] v = p.get(k == 0 ? 0 : Math.min(i + k - 1, p.size() - 1));
				m.transformPosition(x.set(v[0] - normal.x * inset, v[1] - normal.y * inset, v[2] - normal.z * inset));
				vc.addVertex(x.x, x.y, x.z, colour, v[3], v[4], overlay, light, n.x, n.y, n.z);
			}
		}
	}

	private static int dim(int colour, float by) {
		return colour & 0xFF000000 | (int) ((colour >> 16 & 255) * by) << 16 | (int) ((colour >> 8 & 255) * by) << 8 | (int) ((colour & 255) * by);
	}

	/** One bone of the suit, panel by panel ({@link SentryFrontPlates#draw} hands it over). */
	static void bone(GeoBone bone, VertexConsumer vc, int light, int overlay, int colour, int lining, boolean glow) {
		Show w = drawing;
		PoseStack at = new PoseStack();
		IronManPlates.base(at);
		Matrix4f base = new Matrix4f(at.last().pose()).scale(1f / DogClimbRig.SIZE);
		int last = -1;
		Matrix4f[][] m = null;
		Matrix3f nm = null;
		PetAboveRig.Strip[] across = null, along = null;
		for (Bit bit : w.cut.computeIfAbsent(bone, b -> cut(w, b))) {
			PetAboveRig.Tile q = w.rig.tiles.get(bit.tile());
			PetAboveRig.Now o = w.rig.now[bit.tile()];
			if (o.gone) {
				continue; // home: under the animal's plates
			}
			float bright = q.face ? PetAbove.suitEyes(w.clock) : 1f;
			if (glow && bright <= 0.02f) {
				continue;
			}
			if (last != bit.tile()) {
				last = bit.tile();
				across = PetAboveRig.across(o);
				along = PetAboveRig.along(o);
				m = new Matrix4f[across.length][along.length];
				for (int i = 0; i < across.length; i++) {
					for (int k = 0; k < along.length; k++) {
						m[i][k] = new Matrix4f(base).mul(o.suit).translate(across[i].off(), along[k].off(), -(across[i].deep() + along[k].deep()) * 0.03f * PX * o.press)
								.scale(PetAboveRig.S, PetAboveRig.S, PetAboveRig.S * o.press);
					}
				}
				nm = new Matrix3f(new Matrix4f(base).mul(o.suit));
			}
			List<float[]> all = List.of(bit.face().v());
			for (int i = 0; i < across.length; i++) {
				List<float[]> p = strip(all, 0, across[i]);
				for (int k = 0; p != null && k < along.length; k++) {
					List<float[]> r = strip(p, 1, along[k]);
					if (r == null) {
						continue;
					}
					emit(vc, m[i][k], nm, r, bit.face().n(), 0f, glow ? dim(colour, bright) : colour, light, overlay);
					if (!glow) { // the dark inner metal
						emit(vc, m[i][k], nm, r, bit.face().n(), 0.12f, lining, light, overlay);
					}
				}
			}
		}
	}

	/** What strip {@code s} shows of a face of the suit (px): the outer ones also have what sticks out past the panel. */
	private static List<float[]> strip(List<float[]> p, int axis, PetAboveRig.Strip s) {
		if (!s.first()) {
			p = clip(p, axis, s.lo() / PetAboveRig.S, true);
		}
		if (p.size() > 2 && !s.last()) {
			p = clip(p, axis, s.hi() / PetAboveRig.S, false);
		}
		return p.size() < 3 ? null : p;
	}

	/** The animal's side of the panels. */
	private static void plates(Show w, Matrix4f frame, MultiBufferSource buffers, IronManSentryEntity s, int light) {
		if (w.pet.isInvisible() && w.pet.isAlive()) {
			return;
		}
		for (int pass = 0; pass < (s.powered() ? 3 : 2); pass++) {
			VertexConsumer vc = buffers.getBuffer(pass == 2 ? RenderType.eyes(w.texture[1]) : RenderType.entityCutoutNoCull(w.texture[0]));
			for (int i = 0; i < w.rig.now.length; i++) {
				PetAboveRig.Tile q = w.rig.tiles.get(i);
				PetAboveRig.Now o = w.rig.now[i];
				float bright = q.face || q.name.startsWith("HELMET") ? PetAbove.eyes(w.clock) : PetAboveRig.smooth((o.way - 0.6f) / 0.4f);
				if (q.under || pass == 1 && o.way >= 1f || pass == 2 && bright <= 0.02f) {
					continue;
				}
				Matrix3f in = new Matrix3f(o.din).transpose(), nm = new Matrix3f(new Matrix4f(frame).mul(o.dog)).mul(in);
				List<Face> faces = pass == 1 ? w.skins.get(i).inside() : w.skins.get(i).outside();
				PetAboveRig.Strip[] across = PetAboveRig.plateAcross(o), along = PetAboveRig.plateAlong(o);
				boolean whole = across.length == 1 && along.length == 1;
				for (PetAboveRig.Strip a : across) {
					for (PetAboveRig.Strip b : along) {
						Matrix4f m = new Matrix4f(frame).mul(o.dog).translate(a.off(), b.off(), -(a.deep() + b.deep()) * 0.03f * PX * o.apart).scale(o.scale, o.scale, o.scale * o.thin)
								.mul(new Matrix4f(in)).translate(-o.dmid.x, -o.dmid.y, -o.dmid.z);
						for (Face f : faces) {
							if (q.face && o.gone && o.way < 1f && f.n().z > 0.5f) {
								continue; // no back behind the holes for the eyes
							}
							List<float[]> p = whole ? List.of(f.v()) : strip(f, o, in, a, b);
							if (p != null) {
								emit(vc, m, nm, p, f.n(), 0f, pass == 1 ? DARK : pass == 2 ? dim(0xFFFFFFFF, bright) : 0xFFFFFFFF, pass == 2 ? LightTexture.FULL_BRIGHT : light,
										OverlayTexture.NO_OVERLAY);
							}
						}
					}
				}
			}
		}
	}

	/** What of a plate's face is on this strip; still in the plate's own space. */
	private static List<float[]> strip(Face f, PetAboveRig.Now o, Matrix3f in, PetAboveRig.Strip a, PetAboveRig.Strip b) {
		float[] box = new float[6];
		Vector3f u = o.din.getColumn(0, new Vector3f()), v = o.din.getColumn(1, new Vector3f());
		for (int k = 0; k < 3; k++) {
			box[k] = -99f;
			box[k + 3] = 99f;
			PetAboveRig.Strip s = Math.abs(u.get(k)) > 0.5f ? a : Math.abs(v.get(k)) > 0.5f ? b : null;
			if (s != null) {
				float g = Math.abs(u.get(k)) > 0.5f ? u.get(k) : v.get(k), lo = s.first() ? -99f : s.lo() / o.scale, hi = s.last() ? 99f : s.hi() / o.scale;
				box[k] = o.dmid.get(k) + (g > 0f ? lo : -hi);
				box[k + 3] = o.dmid.get(k) + (g > 0f ? hi : -lo);
			}
		}
		return clip(List.of(f.v()), box);
	}

	/** Its palms and boots burn until it lies on the animal, in the light of its Mark. */
	private static void jets(Show w, Matrix4f frame, WorldRenderContext ctx, IronManSentryEntity s, float partial) {
		float burn = PetAbove.jets(w.clock);
		if (burn < 0.02f || !s.powered()) {
			return;
		}
		PoseStack.Pose pose = ctx.matrixStack().last();
		VertexConsumer vc = ctx.consumers().getBuffer(RenderType.lightning());
		int tint = IronManFlightLook.thrustColour(s.suitId());
		float time = s.level().getGameTime() + partial;
		Vector3f at = new Vector3f(), way = new Vector3f();
		for (int i = 0; i < 4; i++) {
			w.rig.jet(i, at, way);
			frame.transformPosition(at);
			frame.transformDirection(way);
			float f = IronManFlightLook.flicker(time, i), z = i > 1 ? 0.8f : 0.5f, len = (i > 1 ? 0.7f : 0.36f) * burn * f;
			Vec3 a = new Vec3(at.x, at.y, at.z), d = new Vec3(way.x, way.y, way.z);
			Vec3 mid = a.add(d.scale(len * 0.38));
			BeamDraw.segment(vc, pose, a, mid, Vec3.ZERO, 0.1f * z * f, 0.18f * z * f, tint, 0.32f, 0.22f);
			BeamDraw.segment(vc, pose, mid, a.add(d.scale(len)), Vec3.ZERO, 0.18f * z * f, 0.02f * z, tint, 0.22f, 0f);
			BeamDraw.segment(vc, pose, a, mid, Vec3.ZERO, 0.06f * z * f, 0.1f * z * f, tint, 0.7f, 0.5f);
			BeamDraw.segment(vc, pose, mid, a.add(d.scale(len * 0.8)), Vec3.ZERO, 0.1f * z * f, 0.014f * z, tint, 0.5f, 0f);
			BeamDraw.segment(vc, pose, a, a.add(d.scale(len * 0.5)), Vec3.ZERO, 0.045f * z * f, 0.01f * z, 0xFFFFFF, 1f, 0f);
			IronManFlightFxClient.glow(vc, pose, a, ctx.camera().getLeftVector(), ctx.camera().getUpVector(), 0.3f * z * f * burn, tint, 0.5f);
		}
	}
}
