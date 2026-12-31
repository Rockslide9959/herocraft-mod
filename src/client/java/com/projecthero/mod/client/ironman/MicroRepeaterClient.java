package com.projecthero.mod.client.ironman;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.armor.ArmorVisualDefinition;
import com.projecthero.mod.armor.SuperheroArmorVisuals;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Rotations;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user): the <b>client</b> half of the Subdermal Micro-Repeaters call ({@link MicroRepeaterCall}) -- everything drawn
 * from the synced timetable ({@link MicroRepeaterSchedule}), so every viewer sees the same frame:
 * <ol>
 *   <li><b>Step-off</b>: the suit walks forward off its pad as a standing armour stand.</li>
 *   <li><b>Coming apart</b> (v0.18.11, user: "make the armour break off one piece at a time"): what is left of it ({@link #drawLeft}) leans and
 *       flies towards its wearer, an open dark frame inside, while part after part unlatches, kicks off it, tumbles and folds flat.</li>
 *   <li><b>Flight</b> (v0.18.11): the parts really fly; where they are comes from the server ({@link SuitFlightClient}). On its last
 *       stretch a part is eased onto its exact place on the moving, posed body.</li>
 *   <li><b>Latch + unfold</b>: the block hits the edge of its body part with a jolt and then unfolds plate by plate round it,
 *       every plate a 2-pixel tile of the suit's skin texture (base and outer layer) growing out of the edge of the one before.
 *       The gauntlet latches on the outer side of the hand, wraps the hand, then rolls up the forearm; shoulders cap the top
 *       of the arm and run down; chest and back spread out from the reactor / spine; hips wrap from the outside and run down
 *       the thigh; boots close from the heel up; the helmet shell closes from the back to the front; the faceplate (always
 *       last) swings down on its top edge and the eyes light. Drawn in the body part's own posed frame
 *       ({@link Layer}), and on your own first-person arms ({@link #renderFirstPersonArm}).</li>
 * </ol>
 * A slot's parts stop being drawn once its real armour item is worn and showing (the whole piece takes over seamlessly). The
 * skin's outer layer is hidden under any part that has latched ({@link #hideOverlays}). Static maps are client-only render caches
 * keyed by entity id, cleared on disconnect.
 */
public final class MicroRepeaterClient {
	private static final float PX = 1f / 16f;
	/** Edge of the compact flying block (blocks). */
	public static final float BLOCK = 0.15f;
	/** Plates per face: tiles this many pixels wide at most. */
	private static final float TILE = 2f;
	/** Base layer inflation (px), like the skin-tight rigs. */
	private static final float BASE_INFLATE = 0.05f;

	private static final Map<Integer, Vec3[]> MODEL_POINTS = new HashMap<>();
	private static final Map<Integer, Long> MODEL_POINTS_AT = new HashMap<>();
	private static final Map<Long, List<Plate>[]> GEOMETRY = new HashMap<>();
	private static ArmorStand stand;

	private MicroRepeaterClient() {
	}

	public static void initialize() {
		WorldRenderEvents.AFTER_ENTITIES.register(MicroRepeaterClient::renderWorld);
		ClientTickEvents.END_CLIENT_TICK.register(MicroRepeaterClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> clear());
		SuitFlightClient.initialize();
		PlateFlight.initialize();
		// v0.18.11 (user): no words during a call, only the little suit and the arrow
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(SuitFlightHud::render);
		// first person: the real body is drawn during the call, so your own arms / legs are seen building on
		com.projecthero.mod.client.fpbody.FirstPersonBody.register(p -> MicroRepeaterCall.shown(p) != null && MicroRepeaterCall.shown(p).dock() >= 0); // (v0.18.11: from the first part going on, not while waiting for them)
	}

	/** v0.18.11: a suit is on its way to this player, in parts or whole. */
	public static boolean calling(Player player) {
		return MicroRepeaterCall.shown(player) != null || SuitFlightClient.whole(player.getId()) != null;
	}

	public static void clear() {
		MODEL_POINTS.clear();
		MODEL_POINTS_AT.clear();
		MODEL_ROT.clear();
		stand = null;
		SuitFlightClient.clear();
		LentPartsClient.clear();
		PlateFlight.clear();
		MicroRepeaterPose.clear();
	}

	/**
	 * v0.18.7: where part {@code p} of {@code player}'s call is drawn in the world right now (its flying / hovering panel), or null
	 * when it is not out on its own (inside the walking suit, not yet in from far away, or already on the body). The body's
	 * anticipation pose turns to it ({@link MicroRepeaterPose}).
	 */
	static Vec3 flyingPos(Player player, Part p, float partial) {
		Live l = live(player, partial);
		if (l == null) {
			return null;
		}
		Frame fr = partFrame(player, l, p, partial);
		return fr == null ? null : fr.pos();
	}

	// ======================================================================== geometry

	enum Bone {
		HEAD(0, 0, 0), BODY(0, 0, 0), RIGHT_ARM(-5, 2, 0), LEFT_ARM(5, 2, 0), RIGHT_LEG(-1.9f, 12, 0), LEFT_LEG(1.9f, 12, 0);

		final float px, py, pz;

		Bone(float px, float py, float pz) {
			this.px = px;
			this.py = py;
			this.pz = pz;
		}
	}

	/** One of the six faces of a box (model space, y down): N = front (-z), S = back, W = the wearer's right (-x), E, TOP (min y), BOT. */
	enum Face {
		N(0, 0, -1), S(0, 0, 1), W(-1, 0, 0), E(1, 0, 0), TOP(0, -1, 0), BOT(0, 1, 0);

		final float nx, ny, nz;

		Face(float nx, float ny, float nz) {
			this.nx = nx;
			this.ny = ny;
			this.nz = nz;
		}
	}

	/** A skin box: geometry (px, bone frame), its texture offsets (base / outer layer), UV size and the outer layer's inflation. */
	record Box(float x0, float y0, float z0, float w, float h, float d, int u, int v, int ou, int ov, float uw, float uh, float ud,
			float outer) {
		float cx() {
			return x0 + w / 2f;
		}

		float cy() {
			return y0 + h / 2f;
		}

		float cz() {
			return z0 + d / 2f;
		}
	}

	static Box box(Bone bone, boolean slim) {
		return switch (bone) {
			case HEAD -> new Box(-4, -8, -4, 8, 8, 8, 0, 0, 32, 0, 8, 8, 8, 0.5f);
			case BODY -> new Box(-4, 0, -2, 8, 12, 4, 16, 16, 16, 32, 8, 12, 4, 0.25f);
			case RIGHT_ARM -> new Box(slim ? -2 : -3, -2, -2, slim ? 3 : 4, 12, 4, 40, 16, 40, 32, 4, 12, 4, 0.25f);
			case LEFT_ARM -> new Box(-1, -2, -2, slim ? 3 : 4, 12, 4, 32, 48, 48, 48, 4, 12, 4, 0.25f);
			case RIGHT_LEG -> new Box(-2, 0, -2, 4, 12, 4, 0, 16, 0, 32, 4, 12, 4, 0.25f);
			case LEFT_LEG -> new Box(-2, 0, -2, 4, 12, 4, 16, 48, 0, 48, 4, 12, 4, 0.25f);
		};
	}

	static Bone boneOf(Part p) {
		return switch (p) {
			case HELMET, FACEPLATE -> Bone.HEAD;
			case CHEST, BACK -> Bone.BODY;
			case RIGHT_SHOULDER, RIGHT_GAUNTLET -> Bone.RIGHT_ARM;
			case LEFT_SHOULDER, LEFT_GAUNTLET -> Bone.LEFT_ARM;
			case RIGHT_HIP, RIGHT_BOOT -> Bone.RIGHT_LEG;
			case LEFT_HIP, LEFT_BOOT -> Bone.LEFT_LEG;
		};
	}

	/** The part's region of its box: y range, z range (null = whole), and the faces it covers. */
	private record Region(float y0, float y1, float z0, float z1, Face[] faces) {
	}

	private static Region region(Part p, Box b) {
		return switch (p) {
			case HELMET -> new Region(b.y0(), b.y0() + b.h(), b.z0(), b.z0() + b.d(), new Face[] { Face.S, Face.W, Face.E, Face.TOP });
			case FACEPLATE -> new Region(b.y0(), b.y0() + b.h(), b.z0(), b.z0() + b.d(), new Face[] { Face.N });
			case CHEST -> new Region(0, 12, -2, 0, new Face[] { Face.N, Face.W, Face.E, Face.TOP });
			case BACK -> new Region(0, 12, 0, 2, new Face[] { Face.S, Face.W, Face.E, Face.TOP });
			case RIGHT_SHOULDER, LEFT_SHOULDER -> new Region(-2, 3, -2, 2, new Face[] { Face.TOP, Face.W, Face.E, Face.N, Face.S });
			case RIGHT_GAUNTLET, LEFT_GAUNTLET -> new Region(3, 10, -2, 2, new Face[] { Face.W, Face.E, Face.N, Face.S, Face.BOT });
			case RIGHT_HIP, LEFT_HIP -> new Region(0, 8, -2, 2, new Face[] { Face.W, Face.E, Face.N, Face.S });
			case RIGHT_BOOT, LEFT_BOOT -> new Region(8, 12, -2, 2, new Face[] { Face.W, Face.E, Face.N, Face.S, Face.BOT });
		};
	}

	/** Where the block latches on (px, bone frame): the edge of the body part it grips. */
	static Vector3f latch(Part p, Box b) {
		return switch (p) {
			case HELMET -> new Vector3f(0, -4, 4);
			case FACEPLATE -> new Vector3f(0, -8, -4);
			case CHEST -> new Vector3f(0, 3, -2);
			case BACK -> new Vector3f(0, 3, 2);
			case RIGHT_SHOULDER, LEFT_SHOULDER -> new Vector3f(b.cx(), -2, 0);
			case RIGHT_GAUNTLET -> new Vector3f(b.x0(), 9, 0);
			case LEFT_GAUNTLET -> new Vector3f(b.x0() + b.w(), 9, 0);
			case RIGHT_HIP -> new Vector3f(-2, 1, 0);
			case LEFT_HIP -> new Vector3f(2, 1, 0);
			case RIGHT_BOOT, LEFT_BOOT -> new Vector3f(0, 11, 2);
		};
	}

	/** The outward direction at the latch (the block sits on the surface along it). */
	static Vector3f latchNormal(Part p) {
		return switch (p) {
			case HELMET, BACK, RIGHT_BOOT, LEFT_BOOT -> new Vector3f(0, 0, 1);
			case FACEPLATE -> new Vector3f(0, -0.7f, -0.7f);
			case CHEST -> new Vector3f(0, 0, -1);
			case RIGHT_SHOULDER, LEFT_SHOULDER -> new Vector3f(0, -1, 0);
			case RIGHT_GAUNTLET, RIGHT_HIP -> new Vector3f(-1, 0, 0);
			case LEFT_GAUNTLET, LEFT_HIP -> new Vector3f(1, 0, 0);
		};
	}

	/**
	 * The build's direction: plates are timed by a score -- along this axis from {@code origin} (the band order, e.g. the hand
	 * end of the gauntlet then up the forearm), plus a little for the distance round the limb from the latch (the wrap within a
	 * band). Null axis = radial from the latch (chest / back spread out from the centre).
	 */
	private record Sweep(Vector3f origin, Vector3f axis, float length, float ring) {
	}

	private static Sweep sweep(Part p) {
		return switch (p) {
			case HELMET -> new Sweep(new Vector3f(0, 0, 4), new Vector3f(0, 0, -1), 8, 0.35f);
			case CHEST, BACK -> new Sweep(null, null, 9, 0);
			case RIGHT_SHOULDER, LEFT_SHOULDER -> new Sweep(new Vector3f(0, -2, 0), new Vector3f(0, 1, 0), 5, 0.35f);
			case RIGHT_GAUNTLET, LEFT_GAUNTLET -> new Sweep(new Vector3f(0, 10, 0), new Vector3f(0, -1, 0), 7, 0.35f);
			case RIGHT_HIP, LEFT_HIP -> new Sweep(new Vector3f(0, 0, 0), new Vector3f(0, 1, 0), 8, 0.35f);
			case RIGHT_BOOT, LEFT_BOOT -> new Sweep(new Vector3f(0, 12, 0), new Vector3f(0, -1, 0), 4, 0.35f);
			case FACEPLATE -> new Sweep(null, null, 8, 0);
		};
	}

	/** One plate: a tile of one face (4 corners, uninflated px), its UVs on both layers, and when in the unfold it appears. */
	static final class Plate {
		final Face face;
		final Vector3f[] corners = new Vector3f[4];
		final float[][] uv = new float[4][2];
		final float[][] ouv = new float[4][2];
		/** Edge to grow from (corner index a: edge a..a+1), or -1 = from the centre. */
		int anchor = -1;
		/** On the part's main face: part of the folded panel, in place from the landing. */
		boolean main;
		float start;
		float score;
		/**
		 * v0.18.7 MK42 fold (user: "look at how the mk42 armour pieces folding into each other and unfold around or on the player"):
		 * the hinges this plate's face swings on, applied in order (its own, then -- for the face opposite the panel -- the face it
		 * folds onto), and its segment slide: folded, the plate sits {@code slide} px away (collapsed onto the first segment / toward
		 * the centre) and {@code pop} px proud of its face, sliding out over the segment before it from {@code slideStart}.
		 */
		Hinge[] hinges = new Hinge[0];
		Vector3f slide = new Vector3f();
		float pop, slideStart, slideShare = 0.25f;

		Plate(Face face) {
			this.face = face;
		}

		Vector3f centre() {
			return new Vector3f(corners[0]).add(corners[1]).add(corners[2]).add(corners[3]).mul(0.25f);
		}
	}

	/** Each plate's start within the unfold is this share of the unfold times its score (0..1); each takes {@link #PLATE_SHARE}. */
	private static final float SPREAD = 0.72f, PLATE_SHARE = 0.28f;

	@SuppressWarnings("unchecked")
	static List<Plate>[] geometry(boolean slim) {
		long key = slim ? 1 : 0;
		List<Plate>[] g = GEOMETRY.get(key);
		if (g == null) {
			g = new List[MicroRepeaterSchedule.COUNT];
			for (Part p : MicroRepeaterSchedule.PARTS) {
				g[p.ordinal()] = build(p, slim);
			}
			GEOMETRY.put(key, g);
		}
		return g;
	}

	/** The plates of part {@code p}, timed. Package-private for the harness / sanity checks. */
	static List<Plate> build(Part p, boolean slim) {
		Box b = box(boneOf(p), slim);
		Region r = region(p, b);
		List<Plate> out = new ArrayList<>();
		float xa = b.x0(), xb = b.x0() + b.w();
		if (p == Part.CHEST || p == Part.BACK) {
			xa = -4;
			xb = 4;
		}
		for (Face f : r.faces()) {
			float[] ax1, ax2; // the face's two in-plane ranges
			switch (f) {
				case N, S -> {
					ax1 = new float[] { xa, xb };
					ax2 = new float[] { r.y0(), r.y1() };
				}
				case W, E -> {
					ax1 = new float[] { r.z0(), r.z1() };
					ax2 = new float[] { r.y0(), r.y1() };
				}
				default -> {
					ax1 = new float[] { xa, xb };
					ax2 = new float[] { r.z0(), r.z1() };
				}
			}
			int n1 = Math.max(1, (int) Math.ceil((ax1[1] - ax1[0]) / TILE - 1e-3));
			int n2 = Math.max(1, (int) Math.ceil((ax2[1] - ax2[0]) / TILE - 1e-3));
			for (int i = 0; i < n1; i++) {
				for (int j = 0; j < n2; j++) {
					float a0 = ax1[0] + (ax1[1] - ax1[0]) * i / n1, a1 = ax1[0] + (ax1[1] - ax1[0]) * (i + 1) / n1;
					float c0 = ax2[0] + (ax2[1] - ax2[0]) * j / n2, c1 = ax2[0] + (ax2[1] - ax2[0]) * (j + 1) / n2;
					Plate pl = new Plate(f);
					float[][] q = { { a0, c0 }, { a1, c0 }, { a1, c1 }, { a0, c1 } };
					for (int k = 0; k < 4; k++) {
						pl.corners[k] = point(b, f, q[k][0], q[k][1]);
						float[] uvb = uvOf(b, f, pl.corners[k], b.u(), b.v());
						float[] uvo = uvOf(b, f, pl.corners[k], b.ou(), b.ov());
						pl.uv[k] = uvb;
						pl.ouv[k] = uvo;
					}
					out.add(pl);
				}
			}
		}
		// timing: score each plate by the part's sweep, grow it from its edge nearest the latch
		Vector3f l = latch(p, b);
		Sweep s = sweep(p);
		float max = 1e-3f;
		for (Plate pl : out) {
			Vector3f c = pl.centre();
			Vector3f rel = new Vector3f(c).sub(l);
			if (s.axis() == null) {
				pl.score = rel.length() / s.length();
			} else {
				float along = Math.max(0f, new Vector3f(c).sub(s.origin()).dot(s.axis()));
				// only the axis component of origin matters: measure along the axis from the origin plane
				along = Math.max(0f, axisCoord(c, s.axis()) - axisCoord(s.origin(), s.axis()));
				Vector3f perp = new Vector3f(rel).sub(new Vector3f(s.axis()).mul(rel.dot(s.axis())));
				pl.score = along / s.length() + s.ring() * perp.length() / 6f;
			}
			max = Math.max(max, pl.score);
			if (c.distance(l) < 1.3f) {
				pl.anchor = -1;
			} else {
				int best = 0;
				float bd = Float.MAX_VALUE;
				for (int k = 0; k < 4; k++) {
					Vector3f mid = new Vector3f(pl.corners[k]).add(pl.corners[(k + 1) % 4]).mul(0.5f);
					float dd = mid.distance(l);
					if (dd < bd - 1e-4f) {
						bd = dd;
						best = k;
					}
				}
				pl.anchor = best;
			}
		}
		for (Plate pl : out) {
			pl.start = SPREAD * pl.score / max;
		}
		Face mf = mainFace(p);
		for (Plate pl : out) {
			pl.main = pl.face == mf; // the folded panel itself: in place from the landing
		}
		if (p == Part.FACEPLATE) {
			for (Plate pl : out) {
				pl.start = 0f; // the faceplate is all panel
			}
			return out;
		}
		foldPlan(p, b, r, out, l, s, max);
		return out;
	}

	/** One hinge: a line (origin, unit axis) a face swings about, {@code angle} rad when folded, opening over [start, start + share]. */
	record Hinge(Vector3f origin, Vector3f axis, float angle, float start, float share, Vector3f inset) {
	}

	private static Vector3f normal(Face f) {
		return new Vector3f(f.nx, f.ny, f.nz);
	}

	/** The plane coordinate of face {@code f} of the part's region. */
	private static float planeCoord(Face f, float xa, float xb, Region r) {
		return switch (f) {
			case N -> r.z0();
			case S -> r.z1();
			case W -> xa;
			case E -> xb;
			case TOP -> r.y0();
			case BOT -> r.y1();
		};
	}

	/** The hinge where face {@code f} meets face {@code onto}: f folds 90 degrees inward, flat under {@code onto}. */
	private static Hinge hinge(Face f, Face onto, float xa, float xb, Region r, float start, float share, float inset) {
		Vector3f nf = normal(f), no = normal(onto);
		Vector3f o = new Vector3f((xa + xb) / 2f, (r.y0() + r.y1()) / 2f, (r.z0() + r.z1()) / 2f);
		for (Face g : new Face[] { f, onto }) {
			float c = planeCoord(g, xa, xb, r);
			if (g.nx != 0) {
				o.x = c;
			} else if (g.ny != 0) {
				o.y = c;
			} else {
				o.z = c;
			}
		}
		Vector3f axis = new Vector3f(nf).cross(new Vector3f(no).negate()).normalize();
		return new Hinge(o, axis, (float) Math.PI / 2f, start, share, new Vector3f(no).mul(-inset));
	}

	/**
	 * v0.18.7: the MK42 fold for part {@code p}. Folded (flying), every side face is swung flat under the main panel on its shared
	 * edge and the face opposite the panel folds twice (onto a side face, which folds under the panel), so the part is a stack of
	 * plates; the segments along the limb are telescoped onto the first one (gauntlet: onto the hand, boot: onto the sole, shoulder:
	 * onto the cap, hip: onto the belt, helmet: onto the back of the head) and the chest / back plates bunch into the centre. On the
	 * body the side faces swing round the limb first (nearest the latch first), then the segments slide out one over the next.
	 */
	private static void foldPlan(Part p, Box b, Region r, List<Plate> out, Vector3f latch, Sweep s, float maxScore) {
		boolean torso = p == Part.CHEST || p == Part.BACK;
		float xa = torso ? -4 : b.x0(), xb = torso ? 4 : b.x0() + b.w();
		Face main = mainFace(p);
		java.util.Set<Face> faces = java.util.EnumSet.noneOf(Face.class);
		for (Face f : r.faces()) {
			faces.add(f);
		}
		// adjacent faces, nearest the latch first
		List<Face> adj = new ArrayList<>();
		for (Face f : faces) {
			if (f != main && Math.abs(f.nx * main.nx + f.ny * main.ny + f.nz * main.nz) < 0.5f) {
				adj.add(f);
			}
		}
		adj.sort(java.util.Comparator.comparingDouble(f -> faceCentre(f, xa, xb, r).distance(latch)));
		java.util.Map<Face, Hinge> own = new java.util.EnumMap<>(Face.class);
		for (int i = 0; i < adj.size(); i++) {
			own.put(adj.get(i), hinge(adj.get(i), main, xa, xb, r, 0.02f + 0.09f * i, 0.34f, 0.45f));
		}
		Face opposite = null;
		Face carrier = null;
		for (Face f : faces) {
			if (f != main && !own.containsKey(f)) {
				opposite = f;
			}
		}
		if (opposite != null) {
			// the opposite face rides a side face (not the cap / sole) when there is one
			for (Face f : adj) {
				if (carrier == null || (carrier == Face.TOP || carrier == Face.BOT) && f != Face.TOP && f != Face.BOT) {
					carrier = f;
				}
			}
		}
		// the helmet's side plates read as big flat slabs when they swing, so it only telescopes shut
		boolean slideOnly = p == Part.HELMET;
		for (Plate pl : out) {
			Face f = pl.face;
			if (slideOnly) {
				// no hinges
			} else if (own.containsKey(f)) {
				pl.hinges = new Hinge[] { own.get(f) };
			} else if (f == opposite && carrier != null) {
				pl.hinges = new Hinge[] { hinge(f, carrier, xa, xb, r, 0.3f, 0.32f, 0.45f), own.get(carrier) };
			}
			Vector3f c = pl.centre();
			Vector3f n = normal(f);
			if (s.axis() != null) {
				float along = Math.max(0f, axisCoord(c, s.axis()) - axisCoord(s.origin(), s.axis()));
				float bn = Mth.clamp(along / s.length(), 0f, 1f);
				pl.slide = new Vector3f(s.axis()).mul(-along * 0.88f);
				pl.slide.sub(new Vector3f(n).mul(pl.slide.dot(n))); // within the face's own plane
				pl.slideStart = 0.26f + 0.5f * bn;
				pl.slideShare = 0.24f;
				pl.pop = 0.2f + 0.45f * bn;
			} else {
				float sn = Mth.clamp(pl.score / maxScore, 0f, 1f);
				Vector3f to = new Vector3f(latch).sub(c);
				to.sub(new Vector3f(n).mul(to.dot(n)));
				pl.slide = to.mul(0.78f);
				pl.slideStart = 0.16f + 0.52f * sn;
				pl.slideShare = 0.3f;
				pl.pop = 0.15f + 0.4f * sn;
			}
		}
	}

	private static Vector3f faceCentre(Face f, float xa, float xb, Region r) {
		Vector3f o = new Vector3f((xa + xb) / 2f, (r.y0() + r.y1()) / 2f, (r.z0() + r.z1()) / 2f);
		float c = planeCoord(f, xa, xb, r);
		if (f.nx != 0) {
			o.x = c;
		} else if (f.ny != 0) {
			o.y = c;
		} else {
			o.z = c;
		}
		return o;
	}

	/** Plate corner {@code q} (px, bone frame, uninflated) at unfold {@code u}: slid / popped, then swung on its hinges. */
	private static Vector3f folded(Plate pl, Vector3f q, float u) {
		float es = smooth((u - pl.slideStart) / pl.slideShare);
		Vector3f v = new Vector3f(q);
		if (es < 1f) {
			float k = 1f - es;
			v.add(new Vector3f(pl.slide).mul(k)).add(pl.face.nx * pl.pop * k, pl.face.ny * pl.pop * k, pl.face.nz * pl.pop * k);
		}
		for (Hinge h : pl.hinges) {
			if (h == null) {
				continue;
			}
			float eh = smooth((u - h.start()) / h.share());
			if (eh >= 1f) {
				continue;
			}
			float ang = (1f - eh) * h.angle();
			v.sub(h.origin()).rotateAxis(ang, h.axis().x, h.axis().y, h.axis().z).add(h.origin());
			v.add(new Vector3f(h.inset()).mul(1f - eh));
		}
		return v;
	}

	/** How settled plate {@code pl} is at {@code u} (0 folded .. 1 in place), for its shading. */
	private static float settled(Plate pl, float u) {
		float e = smooth((u - pl.slideStart) / pl.slideShare);
		for (Hinge h : pl.hinges) {
			if (h != null) {
				e = Math.min(e, smooth((u - h.start()) / h.share()));
			}
		}
		return e;
	}

	private static float axisCoord(Vector3f v, Vector3f axis) {
		return v.dot(axis);
	}

	/** A point on face {@code f} of box {@code b} at in-plane coordinates (a, c) (see {@link #build}). */
	private static Vector3f point(Box b, Face f, float a, float c) {
		return switch (f) {
			case N -> new Vector3f(a, c, b.z0());
			case S -> new Vector3f(a, c, b.z0() + b.d());
			case W -> new Vector3f(b.x0(), c, a);
			case E -> new Vector3f(b.x0() + b.w(), c, a);
			case TOP -> new Vector3f(a, b.y0(), c);
			case BOT -> new Vector3f(a, b.y0() + b.h(), c);
		};
	}

	/** Vanilla's box UV layout (ModelPart.Cube, unmirrored) for a point on face {@code f}, in texels / 64. */
	static float[] uvOf(Box b, Face f, Vector3f p, int u, int v) {
		float fx = (p.x - b.x0()) / b.w(), fy = (p.y - b.y0()) / b.h(), fz = (p.z - b.z0()) / b.d();
		float uw = b.uw(), uh = b.uh(), ud = b.ud();
		float f5 = u + ud, f6 = u + ud + uw, f9 = u + 2 * ud + 2 * uw, f11 = v + ud;
		float U, V;
		switch (f) {
			case N -> {
				U = f5 + fx * uw;
				V = f11 + fy * uh;
			}
			case S -> {
				U = f9 - fx * uw;
				V = f11 + fy * uh;
			}
			case W -> {
				U = f5 - fz * ud;
				V = f11 + fy * uh;
			}
			case E -> {
				U = f6 + fz * ud;
				V = f11 + fy * uh;
			}
			case TOP -> {
				U = f5 + fx * uw;
				V = f11 - fz * ud;
			}
			default -> {
				U = f6 + fx * uw;
				V = f11 - fz * ud;
			}
		}
		return new float[] { U / 64f, V / 64f };
	}

	/** Inflate an uninflated point of box {@code b} by {@code g} px (the whole box grows, like a CubeDeformation). */
	private static Vector3f inflate(Box b, Vector3f p, float g) {
		return new Vector3f(b.cx() + (p.x - b.cx()) * (b.w() + 2 * g) / b.w(), b.cy() + (p.y - b.cy()) * (b.h() + 2 * g) / b.h(),
				b.cz() + (p.z - b.cz()) * (b.d() + 2 * g) / b.d());
	}

	// ======================================================================== state helpers

	record Live(MicroRepeaterCall.State state, MicroRepeaterSchedule.Timing timing, float age, ResourceLocation tex,
			ResourceLocation glow, IronManSuit suit) {
	}

	/** Just a suit's look, for parts of it that aren't on their way to a player. */
	static Live plain(IronManSuit suit) {
		ResourceLocation tex = texture(suit);
		return tex == null ? null : new Live(null, null, 0f, tex, com.projecthero.mod.ProjectHeroMod.id("textures/armor/" + set(suit) + "_glowmask.png"), suit);
	}

	private static Live live(Entity player, float partial) {
		MicroRepeaterCall.State st = MicroRepeaterCall.shown(player);
		if (st == null || player.level() == null) {
			return null;
		}
		IronManSuit suit = IronManSuits.byId(st.suitId());
		if (suit == null) {
			return null;
		}
		MicroRepeaterSchedule.Timing t = st.timing(); // (v0.18.11: never remembered -- a remembered one went stale when the order changed mid-call)
		float age = player.level().getGameTime() - st.start() + partial;
		ResourceLocation tex = texture(suit);
		ResourceLocation glow = com.projecthero.mod.ProjectHeroMod.id("textures/armor/" + set(suit) + "_glowmask.png");
		return tex == null ? null : new Live(st, t, age, tex, glow, suit);
	}

	private static String set(IronManSuit suit) {
		IronManArmorItem helmet = suit.armor(ArmorItem.Type.HELMET);
		return helmet == null ? suit.id() : helmet.armorSetId();
	}

	private static ResourceLocation texture(IronManSuit suit) {
		ArmorVisualDefinition def = SuperheroArmorVisuals.get(set(suit));
		return def == null ? null : def.texture();
	}

	/** Is part {@code p}'s slot already worn and showing (so the real armour draws it, not us)? */
	private static boolean takenOver(Player player, Live l, Part p, float partial) {
		if (IronManSentryClient.lent(player) != null) {
			return true; // v0.18.11: a lent suit has shut: drawn as worn from here
		}
		boolean there = player.getItemBySlot(p.slot).getItem() instanceof IronManArmorItem;
		long key = ((long) player.getId() << 3) | MicroRepeaterCall.bit(p.slot);
		boolean worn = l.state().worn(p.slot);
		if (worn && there) {
			ARRIVED.put(key, l.state().start());
		}
		Long seen = ARRIVED.get(key);
		return MicroRepeaterSchedule.takenOver(worn, there, seen != null && seen == l.state().start(), l.age() - l.timing().equipAt(p.slot),
				worn && there ? IronManSuitReveal.progress(player, p.slot, partial) : 0f);
	}

	/** Per (player, slot): the start of the call whose piece has reached that slot on this client. */
	private static final java.util.Map<Long, Long> ARRIVED = new java.util.HashMap<>();

	static void forgetArrived() {
		ARRIVED.clear();
	}

	/**
	 * v0.18.7: is the call still drawing a part of the piece worn in {@code slot}? The real piece is then not drawn
	 * ({@code IronManAssemblyClient#apply}), so the hand-off from our parts to the real armour has no overlap.
	 */
	public static boolean stillDrawing(Player player, EquipmentSlot slot, float partial) {
		if (!MicroRepeaterCall.active(player)) {
			return false;
		}
		Live l = live(player, partial);
		if (l == null || !l.state().worn(slot)) {
			return false;
		}
		for (Part p : MicroRepeaterSchedule.PARTS) {
			if (p.slot == slot && l.age() >= l.timing().arrive(p) && !takenOver(player, l, p, partial)) {
				return true;
			}
		}
		return false;
	}

	// ======================================================================== on the body

	/** The player render layer: latched parts unfolding in their body part's posed frame. */
	public static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
		public Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
				float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
			Live l = live(player, partialTick), off = LentPartsClient.leaving(player);
			if (l == null && off == null) {
				return;
			}
			PlayerModel<AbstractClientPlayer> model = getParentModel();
			boolean slim = IronManSkinSuits.slim(player);
			recordModelPoints(player, model, slim);
			boolean plates = l != null && PlateFlight.is(l.suit().id()), platesOff = off != null && PlateFlight.is(off.suit().id());
			if (plates || platesOff) {
				PlateFlight.worn(pose, player, model, slim); // (all its plates are drawn in the world)
				l = plates ? null : l;
				off = platesOff ? null : off;
			}
			if (player.isInvisible() || l == null && off == null) {
				return;
			}
			Minecraft mc = Minecraft.getInstance();
			// your own body in first person (FirstPersonBody): the head parts would close round the camera itself
			boolean ownView = player == mc.player && mc.getCameraEntity() == player && mc.options.getCameraType().isFirstPerson();
			for (Part p : MicroRepeaterSchedule.PARTS) {
				if (ownView && (p == Part.HELMET || p == Part.FACEPLATE)) {
					continue;
				}
				if (off != null && LentPartsClient.held(player, p, partialTick)) {
					pose.pushPose();
					part(model, boneOf(p)).translateAndRotate(pose);
					drawFolded(pose, buffers, light, off, p, slim, 0f);
					pose.popPose();
				}
				if (l == null || l.age() < l.timing().arrive(p) || takenOver(player, l, p, partialTick)) {
					continue;
				}
				ModelPart bone = part(model, boneOf(p));
				pose.pushPose();
				bone.translateAndRotate(pose);
				drawPart(pose, buffers, light, l, p, slim);
				pose.popPose();
			}
		}
	}

	private static ModelPart part(PlayerModel<?> model, Bone b) {
		return switch (b) {
			case HEAD -> model.head;
			case BODY -> model.body;
			case RIGHT_ARM -> model.rightArm;
			case LEFT_ARM -> model.leftArm;
			case RIGHT_LEG -> model.rightLeg;
			case LEFT_LEG -> model.leftLeg;
		};
	}

	/** First person: the parts of this arm (shoulder + gauntlet) building onto your own arm ({@code arm} is vanilla's posed hand). */
	public static void renderFirstPersonArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			ModelPart arm, boolean right) {
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		Live l = live(player, partial), off = LentPartsClient.leaving(player);
		if (l == null && off == null) {
			return;
		}
		l = l != null && PlateFlight.is(l.suit().id()) ? null : l;
		off = off != null && PlateFlight.is(off.suit().id()) ? null : off;
		boolean slim = IronManSkinSuits.slim(player);
		for (Part p : right ? new Part[] { Part.RIGHT_SHOULDER, Part.RIGHT_GAUNTLET } : new Part[] { Part.LEFT_SHOULDER, Part.LEFT_GAUNTLET }) {
			if (off != null && LentPartsClient.held(player, p, partial)) {
				pose.pushPose();
				arm.translateAndRotate(pose);
				drawFolded(pose, buffers, light, off, p, slim, 0f);
				pose.popPose();
			}
			if (l == null || l.age() < l.timing().arrive(p) || takenOver(player, l, p, partial)) {
				continue;
			}
			pose.pushPose();
			arm.translateAndRotate(pose);
			drawPart(pose, buffers, light, l, p, slim);
			pose.popPose();
		}
	}

	/** Hide the skin's outer layer under every part that has latched and is still ours to draw (PlayerModelMixin). */
	public static void hideOverlays(Player player, PlayerModel<?> model) {
		Live l = live(player, 0f);
		Live leaving = LentPartsClient.leaving(player);
		boolean off = leaving != null, plates = off && PlateFlight.is(leaving.suit().id());
		if (l == null && !off) {
			return;
		}
		for (Part p : MicroRepeaterSchedule.PARTS) {
			if (!(off && (plates ? PlateFlight.inPlace(player, p) : LentPartsClient.held(player, p, 0f))) && (l == null || l.age() < l.timing().arrive(p))) {
				continue;
			}
			if (l != null && !off && PlateFlight.is(l.suit().id()) && l.timing().unfold(p, l.age()) < 0.5f) {
				continue; // its plates are still closing
			}
			switch (p) {
				case HELMET, FACEPLATE -> model.hat.visible = false;
				case CHEST, BACK -> model.jacket.visible = false;
				case RIGHT_SHOULDER, RIGHT_GAUNTLET -> model.rightSleeve.visible = false;
				case LEFT_SHOULDER, LEFT_GAUNTLET -> model.leftSleeve.visible = false;
				case RIGHT_HIP, RIGHT_BOOT -> model.rightPants.visible = false;
				case LEFT_HIP, LEFT_BOOT -> model.leftPants.visible = false;
			}
		}
	}

	/** Part {@code p} on its bone (pose = the bone's frame, model units): the folded panel lands on its spot, then the rest folds out. */
	private static void drawPart(PoseStack pose, MultiBufferSource buffers, int light, Live l, Part p, boolean slim) {
		MicroRepeaterSchedule.Timing t = l.timing();
		float sinceLatch = l.age() - t.arrive(p);
		float u = t.unfold(p, l.age());
		Box b = box(boneOf(p), slim);
		if (p == Part.FACEPLATE) {
			List<Plate> plates = geometry(slim)[p.ordinal()];
			drawFaceplate(pose, buffers, buffers.getBuffer(RenderType.entityCutoutNoCull(l.tex())), light, l, b, plates, u);
			float back = 1f - smooth(u / 0.5f);
			if (back > 0.02f) {
				drawBacking(buffers.getBuffer(RenderType.entityCutoutNoCull(l.tex())), pose.last(), light, p, b, back);
			}
			return;
		}
		// the landing: pressed in along its face (a jolt), then the other plates fold out of it
		float jolt = sinceLatch < t.latch(p) ? (float) Math.sin(Math.PI * Math.max(0f, sinceLatch) / t.latch(p)) * 0.7f : 0f;
		Face mf = mainFace(p);
		pose.pushPose();
		pose.translate(-mf.nx * jolt * PX, -mf.ny * jolt * PX, -mf.nz * jolt * PX);
		drawFolded(pose, buffers, light, l, p, slim, 1f - u);
		pose.popPose();
	}

	/** The face each part folds flat onto -- the panel that flies, and the first thing of it to land on the body. */
	static Face mainFace(Part p) {
		return switch (p) {
			case HELMET, BACK, RIGHT_BOOT, LEFT_BOOT -> Face.S;
			case FACEPLATE, CHEST -> Face.N;
			case RIGHT_SHOULDER, LEFT_SHOULDER -> Face.TOP;
			case RIGHT_GAUNTLET, RIGHT_HIP -> Face.W;
			case LEFT_GAUNTLET, LEFT_HIP -> Face.E;
		};
	}

	/** The four corners (uninflated px, bone frame) of the part's main face. */
	private static Vector3f[] mainRect(Part p, Box b) {
		Region r = region(p, b);
		Face f = mainFace(p);
		boolean torso = p == Part.CHEST || p == Part.BACK;
		float xa = torso ? -4 : b.x0(), xb = torso ? 4 : b.x0() + b.w();
		float[] a1, a2;
		switch (f) {
			case N, S -> {
				a1 = new float[] { xa, xb };
				a2 = new float[] { r.y0(), r.y1() };
			}
			case W, E -> {
				a1 = new float[] { r.z0(), r.z1() };
				a2 = new float[] { r.y0(), r.y1() };
			}
			default -> {
				a1 = new float[] { xa, xb };
				a2 = new float[] { r.z0(), r.z1() };
			}
		}
		return new Vector3f[] { point(b, f, a1[0], a2[0]), point(b, f, a1[1], a2[0]), point(b, f, a1[1], a2[1]), point(b, f, a1[0], a2[1]) };
	}

	/** The centre of the part's main face as worn (px, bone frame) -- where its panel lands. */
	static Vector3f faceCentre(Part p, Box b) {
		Vector3f[] r = mainRect(p, b);
		Face f = mainFace(p);
		return new Vector3f(r[0]).add(r[1]).add(r[2]).add(r[3]).mul(0.25f).add(f.nx * BASE_INFLATE, f.ny * BASE_INFLATE, f.nz * BASE_INFLATE);
	}

	/** The folded panel's depth (px): "slight width, just for realism". */
	private static final float THICK = 1.1f;
	/** Ticks a part takes to fold flat once it has left the suit. */
	private static final float FOLD_TICKS = 7f;

	/**
	 * Part {@code p} at fold {@code f} (pose = its bone frame): 0 = built on (every plate in place), 1 = folded flat -- only its main
	 * face's plates, backed by a thin slab so the panel has a little depth. Between, the other plates fold in / out of the panel from
	 * their edge nearest the latch, in the part's sweep order.
	 */
	private static void drawFolded(PoseStack pose, MultiBufferSource buffers, int light, Live l, Part p, boolean slim, float f) {
		Box b = box(boneOf(p), slim);
		List<Plate> plates = geometry(slim)[p.ordinal()];
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(l.tex()));
		PoseStack.Pose ps = pose.last();
		float u = 1f - f;
		// v0.18.7: on a bent arm / leg (JointedLimbs, only while the body itself is drawn) the forearm / shin plates bend with it
		Bone bone = boneOf(p);
		int limb = switch (bone) {
			case RIGHT_ARM -> com.projecthero.mod.client.render.JointedLimbs.RIGHT_ARM;
			case LEFT_ARM -> com.projecthero.mod.client.render.JointedLimbs.LEFT_ARM;
			case RIGHT_LEG -> com.projecthero.mod.client.render.JointedLimbs.RIGHT_LEG;
			case LEFT_LEG -> com.projecthero.mod.client.render.JointedLimbs.LEFT_LEG;
			default -> -1;
		};
		Quaternionf joint = limb < 0 ? null : com.projecthero.mod.client.render.JointedLimbs.joint(limb);
		Bend bend = joint == null ? null
				: new Bend(new Vector3f(b.cx(), com.projecthero.mod.client.render.JointedLimbs.jointY(limb), b.cz()), joint);
		for (Plate pl : plates) {
			float e = settled(pl, u);
			drawPlate(vc, ps, light, b, pl, u, e, false, bend);
			drawPlate(vc, ps, light, b, pl, u, e, true, bend);
		}
	}

	/** v0.18.7: an elbow / knee bend to follow: points below {@code pivot.y} turn by {@code full} (a 1 px blend across the joint). */
	record Bend(Vector3f pivot, Quaternionf full) {
		Vector3f apply(Vector3f q) {
			float k = Mth.clamp((q.y - pivot.y) / 1.0f + 0.5f, 0f, 1f);
			if (k <= 0f) {
				return q;
			}
			Quaternionf r = k >= 1f ? full : new Quaternionf().slerp(full, k);
			return r.transform(new Vector3f(q).sub(pivot)).add(pivot);
		}
	}

	/** The panel's back and its four thin edges, {@code THICK * depth} px behind the main face, in the face's own texels (shaded). */
	private static void drawBacking(VertexConsumer vc, PoseStack.Pose ps, int light, Part p, Box b, float depth) {
		Face mf = mainFace(p);
		Vector3f n = new Vector3f(mf.nx, mf.ny, mf.nz);
		Vector3f[] r = mainRect(p, b);
		float[][] uv = new float[4][];
		Vector3f[] front = new Vector3f[4], back = new Vector3f[4];
		Vector3f centre = new Vector3f();
		for (int k = 0; k < 4; k++) {
			uv[k] = uvOf(b, mf, r[k], b.u(), b.v());
			front[k] = inflate(b, r[k], BASE_INFLATE);
			back[k] = new Vector3f(front[k]).sub(new Vector3f(n).mul(THICK * depth));
			centre.add(new Vector3f(front[k]).mul(0.25f));
		}
		quadPx(vc, ps, light, new Vector3f[] { back[3], back[2], back[1], back[0] }, new float[][] { uv[3], uv[2], uv[1], uv[0] },
				new Vector3f(n).negate(), 140);
		for (int k = 0; k < 4; k++) {
			int k1 = (k + 1) % 4;
			Vector3f out = new Vector3f(front[k]).add(front[k1]).mul(0.5f).sub(centre);
			out.sub(new Vector3f(n).mul(out.dot(n)));
			if (out.lengthSquared() < 1e-6f) {
				continue;
			}
			out.normalize();
			quadPx(vc, ps, light, new Vector3f[] { front[k], front[k1], back[k1], back[k] }, new float[][] { uv[k], uv[k1], uv[k1], uv[k] },
					out, 175);
		}
	}

	private static void quadPx(VertexConsumer vc, PoseStack.Pose ps, int light, Vector3f[] c, float[][] uv, Vector3f n, int shade) {
		for (int k = 0; k < 4; k++) {
			vc.addVertex(ps, c[k].x * PX, c[k].y * PX, c[k].z * PX).setColor(shade, shade, shade, 255).setUv(uv[k][0], uv[k][1])
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(ps, n.x, n.y, n.z);
		}
	}

	/**
	 * One plate at unfold {@code u} on the base or outer layer: inflated in place, then moved by its fold (slide + hinges, as a rigid
	 * offset of the in-place plate so the layers stay together), then bent with the limb. {@code e} = how settled (for the shade).
	 */
	private static void drawPlate(VertexConsumer vc, PoseStack.Pose ps, int light, Box b, Plate pl, float u, float e, boolean outer,
			Bend bend) {
		float g = outer ? b.outer() + 0.01f : BASE_INFLATE;
		float shade = 0.7f + 0.3f * e;
		int col = (int) (255 * shade);
		float[][] uv = outer ? pl.ouv : pl.uv;
		Vector3f nrm = new Vector3f(pl.face.nx, pl.face.ny, pl.face.nz);
		Vector3f n2 = folded(pl, new Vector3f(pl.centre()).add(nrm), u).sub(folded(pl, pl.centre(), u));
		if (bend != null) {
			Vector3f c0 = bend.apply(folded(pl, pl.centre(), u));
			n2 = bend.apply(folded(pl, new Vector3f(pl.centre()).add(nrm), u)).sub(c0);
		}
		if (n2.lengthSquared() > 1e-6f) {
			n2.normalize();
		} else {
			n2.set(nrm);
		}
		for (int k = 0; k < 4; k++) {
			Vector3f in = inflate(b, pl.corners[k], g);
			// the inflation offset rides along with the plate; the fold moves the uninflated corner
			Vector3f off = new Vector3f(in).sub(pl.corners[k]);
			Vector3f moved = folded(pl, pl.corners[k], u);
			Vector3f offMoved = folded(pl, new Vector3f(pl.corners[k]).add(off), u).sub(moved);
			Vector3f q = moved.add(offMoved);
			if (bend != null) {
				q = bend.apply(q);
			}
			vc.addVertex(ps, q.x * PX, q.y * PX, q.z * PX).setColor(col, col, col, 255).setUv(uv[k][0], uv[k][1])
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(ps, n2.x, n2.y, n2.z);
		}
	}

	/** The faceplate's plates: in place (no fold), on the base or outer layer. */
	private static void drawPlateFlat(VertexConsumer vc, PoseStack.Pose ps, int light, Box b, Plate pl, boolean outer) {
		float g = outer ? b.outer() + 0.01f : BASE_INFLATE;
		float[][] uv = outer ? pl.ouv : pl.uv;
		for (int k = 0; k < 4; k++) {
			Vector3f q = inflate(b, pl.corners[k], g);
			vc.addVertex(ps, q.x * PX, q.y * PX, q.z * PX).setColor(255, 255, 255, 255).setUv(uv[k][0], uv[k][1])
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(ps, pl.face.nx, pl.face.ny, pl.face.nz);
		}
	}

	/** The faceplate: swings down on its top edge (visor up -> shut), then the eyes light. */
	private static void drawFaceplate(PoseStack pose, MultiBufferSource buffers, VertexConsumer vc, int light, Live l, Box b,
			List<Plate> plates, float u) {
		float e = smooth(u);
		// it bounces off the seal a touch and is home. Outward: going in, it sank behind the face, which showed through the shut mask
		float ang = -10f * (1f - e) - (u > 0.85f ? 2f * (float) Math.sin(Math.PI * (u - 0.85f) / 0.15f) : 0f);
		float hingeY = b.y0() - b.outer(), hingeZ = b.z0() - b.outer();
		pose.pushPose();
		pose.translate(0, hingeY * PX, hingeZ * PX);
		pose.mulPose(Axis.XP.rotationDegrees(ang));
		pose.translate(0, -hingeY * PX, -hingeZ * PX);
		PoseStack.Pose ps = pose.last();
		float vis = 1f;
		if (vis > 0.001f) {
			for (Plate pl : plates) {
				drawPlateFlat(vc, ps, light, b, pl, false);
				drawPlateFlat(vc, ps, light, b, pl, true);
			}
		}
		// the eyes: the suit's glowmask over the face, brightening once it is shut
		float lit = smooth((u - 0.8f) / 0.2f);
		if (lit > 0.01f) {
			VertexConsumer glow = buffers.getBuffer(RenderType.eyes(l.glow()));
			int c = (int) (255 * lit);
			for (Plate pl : plates) {
				for (int k = 0; k < 4; k++) {
					Vector3f q = inflate(b, pl.corners[k], BASE_INFLATE + 0.02f);
					glow.addVertex(ps, q.x * PX, q.y * PX, q.z * PX).setColor(c, c, c, 255).setUv(pl.uv[k][0], pl.uv[k][1])
							.setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(ps, 0, 0, -1);
				}
			}
		}
		pose.popPose();
		if (u > 0f && u < 1f) {
			// keep the vertex consumer for the body texture current for the caller's block draw
			buffers.getBuffer(RenderType.entityCutoutNoCull(l.tex()));
		}
	}

	/**
	 * The compact block: a cube of edge {@code size} (blocks) centred on the pose origin, every face wearing the part's own
	 * representative texture, with a faint cyan seam while {@code seam} > 0.
	 */
	private static void drawCube(PoseStack pose, MultiBufferSource buffers, int light, Live l, Part p, boolean slim, float size,
			float seam) {
		Box b = box(boneOf(p), slim);
		float[] r = repUv(p, b);
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(l.tex()));
		PoseStack.Pose ps = pose.last();
		float h = size / 2f;
		float[][][] faces = {
				{ { -h, -h, -h }, { h, -h, -h }, { h, h, -h }, { -h, h, -h }, { 0, 0, -1 } },
				{ { h, -h, h }, { -h, -h, h }, { -h, h, h }, { h, h, h }, { 0, 0, 1 } },
				{ { -h, -h, h }, { -h, -h, -h }, { -h, h, -h }, { -h, h, h }, { -1, 0, 0 } },
				{ { h, -h, -h }, { h, -h, h }, { h, h, h }, { h, h, -h }, { 1, 0, 0 } },
				{ { -h, -h, h }, { h, -h, h }, { h, -h, -h }, { -h, -h, -h }, { 0, -1, 0 } },
				{ { -h, h, -h }, { h, h, -h }, { h, h, h }, { -h, h, h }, { 0, 1, 0 } } };
		float[][] uvs = { { r[0], r[1] }, { r[2], r[1] }, { r[2], r[3] }, { r[0], r[3] } };
		for (float[][] f : faces) {
			for (int k = 0; k < 4; k++) {
				vc.addVertex(ps, f[k][0], f[k][1], f[k][2]).setColor(255, 255, 255, 255).setUv(uvs[k][0], uvs[k][1])
						.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(ps, f[4][0], f[4][1], f[4][2]);
			}
		}
		if (seam > 0.02f) {
			VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
			float w = size * 0.035f, a = 0.55f * seam;
			for (float[][] f : faces) {
				float nx = f[4][0], ny = f[4][1], nz = f[4][2];
				// a cross of light on each face, a hair proud
				for (int axis = 0; axis < 2; axis++) {
					Vector3f[] q = seamQuad(h, w, nx, ny, nz, axis);
					for (Vector3f v : q) {
						glow.addVertex(ps, v.x, v.y, v.z).setColor(0.6f, 0.9f, 1f, a);
					}
				}
			}
			buffers.getBuffer(RenderType.entityCutoutNoCull(l.tex()));
		}
	}

	private static Vector3f[] seamQuad(float h, float w, float nx, float ny, float nz, int axis) {
		Vector3f n = new Vector3f(nx, ny, nz);
		Vector3f t1 = Math.abs(ny) > 0.5f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
		Vector3f t2 = new Vector3f(n).cross(t1);
		Vector3f along = axis == 0 ? t1 : t2, across = axis == 0 ? t2 : t1;
		Vector3f c = new Vector3f(n).mul(h * 1.02f);
		return new Vector3f[] {
				new Vector3f(c).add(new Vector3f(along).mul(-h)).add(new Vector3f(across).mul(-w)),
				new Vector3f(c).add(new Vector3f(along).mul(h)).add(new Vector3f(across).mul(-w)),
				new Vector3f(c).add(new Vector3f(along).mul(h)).add(new Vector3f(across).mul(w)),
				new Vector3f(c).add(new Vector3f(along).mul(-h)).add(new Vector3f(across).mul(w)) };
	}

	/** UV rect (u0, v0, u1, v1, of 1) of the part's latch face region -- the block wears it on every side. */
	private static float[] repUv(Part p, Box b) {
		Region r = region(p, b);
		Face f = switch (p) {
			case HELMET, BACK, RIGHT_BOOT, LEFT_BOOT -> Face.S;
			case FACEPLATE, CHEST -> Face.N;
			case RIGHT_SHOULDER, LEFT_SHOULDER -> Face.TOP;
			case RIGHT_GAUNTLET, RIGHT_HIP -> Face.W;
			case LEFT_GAUNTLET, LEFT_HIP -> Face.E;
		};
		float xa = (p == Part.CHEST || p == Part.BACK) ? -4 : b.x0(), xb = (p == Part.CHEST || p == Part.BACK) ? 4 : b.x0() + b.w();
		Vector3f lo, hi;
		switch (f) {
			case N, S -> {
				lo = point(b, f, xa, r.y0());
				hi = point(b, f, xb, r.y1());
			}
			case W, E -> {
				lo = point(b, f, r.z0(), r.y0());
				hi = point(b, f, r.z1(), r.y1());
			}
			default -> {
				lo = point(b, f, xa, r.z0());
				hi = point(b, f, xb, r.z1());
			}
		}
		float[] a = uvOf(b, f, lo, b.u(), b.v()), c = uvOf(b, f, hi, b.u(), b.v());
		return new float[] { Math.min(a[0], c[0]), Math.min(a[1], c[1]), Math.max(a[0], c[0]), Math.max(a[1], c[1]) };
	}

	// ======================================================================== in the world: step-off + flight

	private static final Map<Integer, Quaternionf[]> MODEL_ROT = new HashMap<>();

	/** Record where every part's panel lands on this player's posed body (blocks, model space) and its bone's rotation. */
	private static void recordModelPoints(Player player, PlayerModel<?> model, boolean slim) {
		Vec3[] pts = MODEL_POINTS.computeIfAbsent(player.getId(), k -> new Vec3[MicroRepeaterSchedule.COUNT]);
		Quaternionf[] rots = MODEL_ROT.computeIfAbsent(player.getId(), k -> new Quaternionf[MicroRepeaterSchedule.COUNT]);
		for (Part p : MicroRepeaterSchedule.PARTS) {
			ModelPart bone = part(model, boneOf(p));
			Quaternionf q = new Quaternionf().rotationZYX(bone.zRot, bone.yRot, bone.xRot);
			Box bx = box(boneOf(p), slim);
			Vector3f fcp = faceCentre(p, bx);
			// v0.18.7: a part below a bent elbow / knee lands on the bent forearm / shin (JointedLimbs, set by this frame's pose)
			int limb = switch (boneOf(p)) {
				case RIGHT_ARM -> com.projecthero.mod.client.render.JointedLimbs.RIGHT_ARM;
				case LEFT_ARM -> com.projecthero.mod.client.render.JointedLimbs.LEFT_ARM;
				case RIGHT_LEG -> com.projecthero.mod.client.render.JointedLimbs.RIGHT_LEG;
				case LEFT_LEG -> com.projecthero.mod.client.render.JointedLimbs.LEFT_LEG;
				default -> -1;
			};
			Quaternionf joint = limb < 0 ? null : com.projecthero.mod.client.render.JointedLimbs.joint(limb);
			if (joint != null && fcp.y > com.projecthero.mod.client.render.JointedLimbs.jointY(limb)) {
				Vector3f pivot = new Vector3f(bx.cx(), com.projecthero.mod.client.render.JointedLimbs.jointY(limb), bx.cz());
				fcp = joint.transform(new Vector3f(fcp).sub(pivot)).add(pivot);
				q = new Quaternionf(q).mul(joint);
			}
			Vector3f l = fcp.mul(PX);
			l.rotate(q);
			l.add(bone.x * PX, bone.y * PX, bone.z * PX);
			pts[p.ordinal()] = new Vec3(l.x, l.y, l.z);
			rots[p.ordinal()] = q;
		}
		MODEL_POINTS_AT.put(player.getId(), player.level().getGameTime());
	}

	/** Model space (blocks, y down) of a body standing at {@code feet} facing {@code bodyYaw} -> world. {@code scale} 0.9375 for players. */
	private static Vec3 toWorld(Vec3 feet, float bodyYaw, Vec3 model, float scale) {
		Vector3f v = new Vector3f((float) model.x, (float) model.y - 1.501f, (float) model.z).mul(scale);
		v.mul(-1f, -1f, 1f);
		v.rotateY((float) Math.toRadians(180f - bodyYaw));
		return feet.add(v.x, v.y, v.z);
	}

	/** The rotation a body facing {@code yaw} gives a bone turned by {@code bone}: the entity turn, the model flip, the bone. */
	static Quaternionf frameRot(float yaw, Quaternionf bone) {
		return new Quaternionf().rotationY((float) Math.toRadians(180f - yaw)).rotateZ((float) Math.PI).mul(bone);
	}

	/** Part {@code p}'s panel centre on a rest-pose body (blocks, model space). */
	static Vec3 restPoint(Part p, boolean slim) {
		Bone bone = boneOf(p);
		Vector3f l = faceCentre(p, box(bone, slim));
		return new Vec3((bone.px + l.x) * PX, (bone.py + l.y) * PX, (bone.pz + l.z) * PX);
	}

	/** Where (and how turned) a part's panel is drawn in the world: position, rotation, scale and how folded (1 = flat). */
	record Frame(Vec3 pos, Quaternionf rot, float scale, float fold) {
	}

	/** Part {@code p}'s spot on {@code player} right now: the posed body from the last frame drawn, else the rest pose. */
	static Frame bodyFrame(Entity who, Part p, float partial) {
		if (!(who instanceof Player player)) {
			return LentPartsClient.place(who, p, partial);
		}
		Vec3 feet = player.getPosition(partial);
		float yaw = Mth.rotLerp(partial, ((net.minecraft.world.entity.LivingEntity) player).yBodyRotO,
				((net.minecraft.world.entity.LivingEntity) player).yBodyRot);
		Vec3[] pts = MODEL_POINTS.get(player.getId());
		Quaternionf[] rots = MODEL_ROT.get(player.getId());
		Long at = MODEL_POINTS_AT.get(player.getId());
		boolean fresh = pts != null && rots != null && at != null && player.level().getGameTime() - at <= 3 && pts[p.ordinal()] != null;
		Vec3 m = fresh ? pts[p.ordinal()] : restPoint(p, IronManSkinSuits.slim(player));
		Quaternionf bq = fresh ? new Quaternionf(rots[p.ordinal()]) : new Quaternionf();
		float sc = 0.9375f * player.getScale();
		return new Frame(toWorld(feet, yaw, m, sc), frameRot(yaw, bq), sc, 1f);
	}

	/** The stepped-off suit's feet at {@code age} (walking from the pad to the origin). */
	private static Vec3 standFeet(MicroRepeaterCall.State st, float age) {
		Vec3 o = st.origin();
		if (st.platform().isEmpty()) {
			return o;
		}
		BlockPos pad = st.platform().get();
		Vec3 from = new Vec3(pad.getX() + 0.5, o.y, pad.getZ() + 0.5);
		int walk = st.timing().walk;
		float w = walk <= 0 ? 1f : smooth(age / walk);
		return from.lerp(o, w);
	}

	/**
	 * Part {@code p} in the world right now, or null when it isn't out on its own (still part of the standing suit, or on the body). At the
	 * burst the suit segments: each part, drawn whole where it was on the suit, folds flat into its main face over {@link #FOLD_TICKS} as
	 * it comes away. In the air it lies along its way and tumbles when it has knocked into something. On its last stretch it is eased onto
	 * its exact, moving place on the body.
	 */
	private static boolean slimOf(Entity who) {
		return who instanceof Player p && IronManSkinSuits.slim(p);
	}

	private static Frame partFrame(Entity player, Live l, Part p, float partial) {
		MicroRepeaterCall.State st = l.state();
		float age = l.age(), out = age - l.timing().walk;
		if (st.on(p) || out < 0) {
			return null;
		}
		SuitFlightClient.Flight f = SuitFlightClient.of(player.getId());
		int i = p.ordinal();
		if (f == null || f.held(i, partial)) {
			return null; // still on the suit (drawLeft)
		}
		Frame fly = LentPartsClient.fromGiver(player.getId(), f.since(i, partial), flying(f, p, partial, slimOf(player)));
		if (!f.docking(i) && !f.landed(i)) {
			return fly;
		}
		Frame end = bodyFrame(player, p, partial);
		// it chases a wearer who may have moved on since: what it still had to go stays, from where they are drawn now
		Vec3 left = fly.pos().subtract(f.wearer(partial));
		Vec3 pos = player.getPosition(partial).add(left);
		double d = pos.distanceTo(end.pos());
		float w = 1f - smooth((float) (d - 0.4) / 1.4f), carry = 1f - smooth((float) (d - 2) / 4f);
		pos = fly.pos().lerp(pos, carry).lerp(end.pos(), w);
		float near = 1f - smooth((float) d / 3f);
		return new Frame(pos, new Quaternionf(fly.rot()).slerp(end.rot(), near), Mth.lerp(near, fly.scale(), end.scale()), 1f);
	}

	/** v0.18.11: a part that is home again, on nobody: unfolding on the suit's own standing shape. */
	static void drawStanding(PoseStack pose, MultiBufferSource buffers, ClientLevel level, Vec3 cam, Live l, Part p, Vec3 feet, float yaw) {
		Bone bone = boneOf(p);
		Frame root = onSuit(feet, yaw, new Quaternionf(), Vec3.ZERO, new Vec3(bone.px * PX, bone.py * PX, bone.pz * PX));
		pose.pushPose();
		pose.translate(root.pos().x - cam.x, root.pos().y - cam.y, root.pos().z - cam.z);
		pose.mulPose(root.rot());
		drawPart(pose, buffers, LevelRenderer.getLightColor(level, BlockPos.containing(feet.add(0, 1, 0))), l, p, false);
		pose.popPose();
	}

	/** Model point {@code m} of the suit standing at {@code feet}, tilted about its middle and given way by {@code give}. */
	static Frame onSuit(Vec3 feet, float yaw, Quaternionf tilt, Vec3 give, Vec3 m) {
		Vec3 mid = feet.add(0, 1, 0), d = toWorld(feet, yaw, m, 1f).subtract(mid);
		Vector3f v = tilt.transform(new Vector3f((float) d.x, (float) d.y, (float) d.z));
		return new Frame(mid.add(give).add(v.x, v.y, v.z), new Quaternionf(tilt).mul(frameRot(yaw, new Quaternionf())), 1f, 0f);
	}

	private static final ResourceLocation FRAME = ResourceLocation.withDefaultNamespace("textures/block/netherite_block.png");

	/** The rods inside, by the part that hides them (px, in the part's bone frame): they go when it goes. */
	private static float[][] rods(Part p) {
		return switch (p) {
			case CHEST -> new float[][] { { -0.4f, 1f, -1.4f, 0.4f, 10.5f, -0.8f }, { -3.3f, 1.6f, -1.3f, 3.3f, 2.2f, -0.8f },
					{ -3.3f, 4.4f, -1.3f, 3.3f, 5f, -0.8f }, { -2.8f, 7.2f, -1.3f, 2.8f, 7.8f, -0.8f } };
			case BACK -> new float[][] { { -0.7f, 0.2f, 0.5f, 0.7f, 11.6f, 1.4f }, { -3.3f, 1.6f, 0.7f, 3.3f, 2.2f, 1.2f },
					{ -3.3f, 4.4f, 0.7f, 3.3f, 5f, 1.2f }, { -2.8f, 7.2f, 0.7f, 2.8f, 7.8f, 1.2f }, { -3.2f, 10.8f, -0.4f, 3.2f, 11.6f, 0.4f } };
			case RIGHT_SHOULDER, LEFT_SHOULDER -> new float[][] { { -0.6f, -1.6f, -0.6f, 0.6f, 4f, 0.6f }, { -1.4f, -0.6f, -0.4f, 1.4f, 0.2f, 0.4f } };
			case RIGHT_GAUNTLET, LEFT_GAUNTLET -> new float[][] { { -0.5f, 4f, -0.5f, 0.5f, 9.4f, 0.5f }, { -1.2f, 5.6f, -1.2f, 1.2f, 6.1f, 1.2f } };
			case RIGHT_HIP, LEFT_HIP -> new float[][] { { -0.6f, 0.2f, -0.6f, 0.6f, 6f, 0.6f }, { -1.3f, 2.4f, -1.3f, 1.3f, 2.9f, 1.3f } };
			case RIGHT_BOOT, LEFT_BOOT -> new float[][] { { -0.5f, 6f, -0.5f, 0.5f, 11.4f, 0.5f }, { -1.2f, 10.9f, -1.4f, 1.2f, 11.5f, 1.4f } };
			case HELMET -> new float[][] { { -3.2f, -7.2f, 2.4f, -2.6f, -0.6f, 3f }, { 2.6f, -7.2f, 2.4f, 3.2f, -0.6f, 3f }, { -3.2f, -7.4f, -3f, 3.2f, -6.8f, 3f },
					{ -0.5f, -1f, -0.5f, 0.5f, 0.4f, 0.5f } };
			case FACEPLATE -> new float[][] { { -3f, -1.2f, -3.2f, 3f, -0.7f, -2.7f }, { -3f, -5.9f, -3.2f, 3f, -5.4f, -2.7f } };
		};
	}

	/**
	 * v0.18.11 (user): what is left of the suit -- the parts still on it in their places, and once the first has gone the dark frame that held
	 * them. {@code f} null = nothing has left yet.
	 */
	private static void drawLeft(PoseStack pose, MultiBufferSource buffers, ClientLevel level, Vec3 cam, Live l, boolean slim, SuitFlightClient.Flight f,
			Vec3 feet, float yaw, float partial) {
		boolean open = f != null && f.gone(partial) > 0;
		Quaternionf tilt = f == null ? new Quaternionf() : f.tilt(partial);
		Vec3 give = f == null ? Vec3.ZERO : f.give(partial);
		int light = LevelRenderer.getLightColor(level, BlockPos.containing(feet.add(0, 1, 0)));
		for (Part p : MicroRepeaterSchedule.PARTS) {
			int i = p.ordinal();
			if (f != null && !f.held(i, partial)) {
				continue;
			}
			Frame fr = onSuit(feet, yaw, tilt, give, restPoint(p, slim));
			if (f != null) {
				f.drawnOn(i, fr.pos(), fr.rot(), partial);
			}
			drawFlying(pose, buffers, level, cam, l, p, slim, fr);
			if (!open || fr.pos().distanceToSqr(cam) > 64 * 64) {
				continue;
			}
			Bone bone = boneOf(p);
			Box b = box(bone, slim);
			Frame root = onSuit(feet, yaw, tilt, give, new Vec3(bone.px * PX, bone.py * PX, bone.pz * PX));
			pose.pushPose();
			pose.translate(root.pos().x - cam.x, root.pos().y - cam.y, root.pos().z - cam.z);
			pose.mulPose(root.rot());
			// the plates' dark inside
			VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(l.tex()));
			for (Plate pl : geometry(slim)[i]) {
				Vector3f[] in = new Vector3f[4];
				for (int k = 0; k < 4; k++) {
					in[k] = inflate(b, pl.corners[k], -0.3f);
				}
				quadPx(vc, pose.last(), light, in, pl.uv, new Vector3f(-pl.face.nx, -pl.face.ny, -pl.face.nz), 34);
			}
			vc = buffers.getBuffer(RenderType.entityCutoutNoCull(FRAME));
			float cx = bone == Bone.BODY || bone == Bone.HEAD ? 0f : b.cx();
			for (float[] r : rods(p)) {
				rod(vc, pose.last(), light, r[0] + cx, r[1], r[2], r[3] + cx, r[4], r[5]);
			}
			pose.popPose();
		}
	}

	private static void rod(VertexConsumer vc, PoseStack.Pose ps, int light, float x0, float y0, float z0, float x1, float y1, float z1) {
		for (Face face : Face.values()) {
			Vector3f[] c = new Vector3f[4];
			float[][] uv = new float[4][];
			for (int k = 0; k < 4; k++) {
				boolean a = k == 1 || k == 2, d = k >= 2;
				float x = face.nx != 0 ? face.nx > 0 ? x1 : x0 : a ? x1 : x0;
				float y = face.ny != 0 ? face.ny > 0 ? y1 : y0 : face.nx != 0 ? a ? y1 : y0 : d ? y1 : y0;
				float z = face.nz != 0 ? face.nz > 0 ? z1 : z0 : d ? z1 : z0;
				c[k] = new Vector3f(x, y, z);
				uv[k] = new float[] { ((face.nx != 0 ? z : x) + 8f) / 16f, Mth.clamp(((face.ny != 0 ? z : y) + 8f) / 24f, 0f, 1f) };
			}
			quadPx(vc, ps, light, c, uv, new Vector3f(face.nx, face.ny, face.nz), 150);
		}
	}

	/** Out there, whoever it is for. */
	private static Frame flying(SuitFlightClient.Flight f, Part p, float partial, boolean slim) {
		int i = p.ordinal();
		float t = f.since(i, partial);
		Quaternionf rest = f.turned(i) != null ? new Quaternionf(f.turned(i)) : frameRot(f.newest().yaw(), new Quaternionf());
		Quaternionf lie = SuitFlightClient.lie(f, i, partial, f.newest().yaw());
		float away = smooth(t / 12f);
		return new Frame(f.pos(i, partial), rest.slerp(lie, away), 1f, smooth(t / FOLD_TICKS));
	}

	private static void renderWorld(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null || context.consumers() == null || context.matrixStack() == null) {
			return;
		}
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		Vec3 cam = context.camera().getPosition();
		PoseStack pose = context.matrixStack();
		MultiBufferSource buffers = context.consumers();
		LentPartsClient.prepare(level, partial);
		for (Entity player : level.entitiesForRendering()) {
			Live l = live(player, partial);
			if (l == null) {
				continue;
			}
			MicroRepeaterCall.State st = l.state();
			boolean slim = slimOf(player);
			boolean worn = st.kind() == MicroRepeaterSchedule.KIND_WORN; // (coming off somebody: drawn on them)
			boolean plates = LentPartsClient.plates(l.suit().id(), player, player.getId());
			// 1. the suit walking off its pad
			if (!worn && l.age() < l.timing().walk && level.isLoaded(BlockPos.containing(st.origin()))) {
				drawStand(pose, buffers, cam, l, partial);
			}
			// 2. what is left of the suit while it comes apart
			SuitFlightClient.Flight f = SuitFlightClient.of(player.getId());
			Vec3 hull = f == null ? st.origin() : f.hull(partial);
			if (plates) {
				if (l.age() >= l.timing().walk) {
					boolean stood = !worn && hull != null && (f != null || !SuitFlightClient.heardSince(player.getId(), st.start())) && level.isLoaded(BlockPos.containing(hull));
					Live call = l;
					PlateFlight.draw(pose, buffers, level, cam, player.getId(), player, l, f, worn ? LentPartsClient.giver(player.getId()) : null, stood,
							stood ? hull : null, st.facingYaw(), p -> player instanceof Player who && takenOver(who, call, p, partial), partial);
					if (f != null && !st.allOn()) {
						jets(pose, buffers, cam, f, partial, true);
					}
				}
				continue;
			}
			if (!worn && l.age() >= l.timing().walk && hull != null && (f != null || !SuitFlightClient.heardSince(player.getId(), st.start()))
					&& level.isLoaded(BlockPos.containing(hull))) {
				drawLeft(pose, buffers, level, cam, l, slim, f, hull, st.facingYaw(), partial);
			}
			// 3. the parts: folding flat, flying, coming on
			for (Part p : MicroRepeaterSchedule.PARTS) {
				Frame fr = partFrame(player, l, p, partial);
				if (fr != null) {
					drawFlying(pose, buffers, level, cam, l, p, slim, fr);
				}
			}
			LentPartsClient.landed(pose, buffers, level, cam, l, player, partial);
			if (f != null && !st.allOn()) {
				jets(pose, buffers, cam, f, partial, worn);
			}
		}
		// 4. suits on their way to somebody who isn't here
		for (SuitFlightClient.Flight f : SuitFlightClient.all()) {
			if (level.getEntity(f.player) != null) {
				continue;
			}
			IronManSuit suit = IronManSuits.byId(f.newest().suitId());
			ResourceLocation tex = suit == null ? null : texture(suit);
			if (tex == null) {
				continue;
			}
			Live l = new Live(null, null, 0f, tex, null, suit);
			Vec3 hull = f.hull(partial);
			if (LentPartsClient.plates(suit.id(), null, f.player)) {
				Entity giver = LentPartsClient.giver(f.player);
				PlateFlight.draw(pose, buffers, level, cam, f.player, null, null, f, giver, giver == null && hull != null, giver == null ? hull : null, f.newest().yaw(), p -> false, partial);
				jets(pose, buffers, cam, f, partial, true);
				continue;
			}
			if (hull != null && !LentPartsClient.given(f.player)) {
				drawLeft(pose, buffers, level, cam, l, false, f, hull, f.newest().yaw(), partial);
			}
			for (Part p : MicroRepeaterSchedule.PARTS) {
				if (!f.landed(p.ordinal()) && !f.held(p.ordinal(), partial)) {
					drawFlying(pose, buffers, level, cam, l, p, false,
							LentPartsClient.fromGiver(f.player, f.since(p.ordinal(), partial), flying(f, p, partial, false)));
				}
			}
			jets(pose, buffers, cam, f, partial, LentPartsClient.given(f.player));
		}
		PlateFlight.done();
	}

	static void drawFlying(PoseStack pose, MultiBufferSource buffers, ClientLevel level, Vec3 cam, Live l, Part p, boolean slim,
			Frame fr) {
		double d = fr.pos().distanceToSqr(cam);
		if (d < 0.7 * 0.7 || d > 160 * 160) {
			return; // (in first person a head part would fill the view for its last frame)
		}
		int light = LevelRenderer.getLightColor(level, BlockPos.containing(fr.pos()));
		Vector3f fc = faceCentre(p, box(boneOf(p), slim));
		pose.pushPose();
		pose.translate(fr.pos().x - cam.x, fr.pos().y - cam.y, fr.pos().z - cam.z);
		pose.mulPose(fr.rot());
		pose.scale(fr.scale(), fr.scale(), fr.scale());
		pose.translate(-fc.x * PX, -fc.y * PX, -fc.z * PX);
		drawFolded(pose, buffers, light, l, p, slim, fr.fold());
		pose.popPose();
	}

	/** A small blue flame behind every part that is on the move. */
	private static void jets(PoseStack pose, MultiBufferSource buffers, Vec3 cam, SuitFlightClient.Flight f, float partial, boolean worn) {
		boolean plates = MicroRepeaterSchedule.plates(f.newest().suitId());
		VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
		for (Part p : MicroRepeaterSchedule.PARTS) {
			int i = p.ordinal();
			boolean held = f.held(i, partial);
			float lit = held ? p.slot == EquipmentSlot.FEET && f.heldAt(i) != null ? Math.min(1f, f.gone(partial) / 5f) : 0f : smooth((f.since(i, partial) - 3f) / 4f);
			if (plates) { // (its plates fly by themselves; only far off a small light shows where they are)
				lit *= smooth(((float) f.pos(i, partial).distanceTo(cam) - 26f) / 20f);
			}
			if (f.landed(i) || lit <= 0f || held && worn) {
				continue; // (what is left of the suit stands on its boot jets)
			}
			Vec3 at = (held ? f.heldAt(i).subtract(0, 0.12, 0) : f.pos(i, partial)).subtract(cam), v = held ? Vec3.ZERO : f.velocity(i, partial);
			double speed = v.length();
			if (at.lengthSqr() < 1 || at.lengthSqr() > 160 * 160) {
				continue;
			}
			Vec3 back = speed < 0.05 ? new Vec3(0, -1, 0) : v.scale(-1 / speed);
			float len = lit * (0.16f + (float) Math.min(1.5, speed * 0.75)), a = 0.75f + 0.25f * Mth.sin((f.age(partial) + i * 3) * 2.1f);
			// (far off they would be specks: the flame grows a little with distance so the eye finds them)
			float w = 0.035f + (float) Math.sqrt(at.length()) * 0.006f;
			com.projecthero.mod.client.darkseid.BeamDraw.segment(vc, pose.last(), at.add(back.scale(0.08)), at.add(back.scale(0.08 + len)), Vec3.ZERO,
					w * 1.6f, 0.01f, 0x5AB4FF, 0.5f * a, 0f);
			com.projecthero.mod.client.darkseid.BeamDraw.segment(vc, pose.last(), at.add(back.scale(0.08)), at.add(back.scale(0.08 + len * 0.5)), Vec3.ZERO,
					w * 0.7f, 0.005f, 0xE8F6FF, 0.9f * a, 0f);
		}
	}

	/** The suit stepping forward off the pad: an armour stand wearing fresh copies of its four pieces, legs swinging. */
	private static void drawStand(PoseStack pose, MultiBufferSource buffers, Vec3 cam, Live l, float partial) {
		Minecraft mc = Minecraft.getInstance();
		if (stand == null || stand.level() != mc.level) {
			stand = new ArmorStand(mc.level, 0, 0, 0);
			stand.setInvisible(true);
			stand.setNoBasePlate(true);
			stand.setShowArms(true);
			stand.setNoGravity(true);
		}
		ArmorItem.Type[] types = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
		EquipmentSlot[] slots = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
		for (int i = 0; i < 4; i++) {
			IronManArmorItem item = l.suit().armor(types[i]);
			ItemStack want = item == null ? ItemStack.EMPTY : new ItemStack(item);
			if (stand.getItemBySlot(slots[i]).getItem() != want.getItem()) {
				stand.setItemSlot(slots[i], want);
			}
		}
		float age = l.age();
		float swing = (float) Math.sin(age / MicroRepeaterSchedule.STEP_WALK * Math.PI * 2) * 28f
				* (1f - smooth((age - (MicroRepeaterSchedule.STEP_WALK - 6f)) / 5f));
		stand.setLeftLegPose(new Rotations(swing, 0, 0));
		stand.setRightLegPose(new Rotations(-swing, 0, 0));
		stand.setLeftArmPose(new Rotations(-swing * 0.6f, 0, -4f));
		stand.setRightArmPose(new Rotations(swing * 0.6f, 0, 4f));
		stand.setYRot(l.state().facingYaw());
		stand.yBodyRot = l.state().facingYaw();
		stand.yBodyRotO = l.state().facingYaw();
		stand.yHeadRot = l.state().facingYaw();
		stand.yHeadRotO = l.state().facingYaw();
		Vec3 feet = standFeet(l.state(), age).add(0, 0.04 * Math.abs(Math.sin(age / MicroRepeaterSchedule.STEP_WALK * Math.PI * 2)), 0);
		var dispatcher = mc.getEntityRenderDispatcher();
		int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(feet.add(0, 1, 0)));
		pose.pushPose();
		pose.translate(feet.x - cam.x, feet.y - cam.y, feet.z - cam.z);
		dispatcher.setRenderShadow(false);
		try {
			dispatcher.render(stand, 0, 0, 0, 0f, partial, pose, buffers, light);
		} finally {
			dispatcher.setRenderShadow(true);
		}
		pose.popPose();
	}

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.isPaused()) {
			return;
		}
		SuitFlightClient.tick();
		PlateFlight.tick();
		hover(mc);
		if (mc.player != null) {
			MicroRepeaterPose.tickShake(mc.player); // v0.18.7: a small camera kick when a heavy part lands on you
		}
	}

	// ======================================================================== v0.17.7 (user): early abilities, client side

	/** v0.18.11 (user): flying on the boots alone -- with no palm jets to steady it, the flight drifts and dips a little; each gauntlet calms it. */
	private static void sway(Player p) {
		float loose = MicroRepeaterCall.unsteady(p);
		if (loose <= 0f || p.onGround()) {
			return;
		}
		double t = p.tickCount * 0.21, dip = Math.sin(t * 1.7 + 1);
		if (dip < 0 && !p.level().noCollision(p, p.getBoundingBox().expandTowards(0, -1.5, 0))) {
			dip = 0; // never down on to the ground: that would end the flight
		}
		p.setDeltaMovement(p.getDeltaMovement().add(Math.sin(t) * 0.022 * loose, dip * 0.02 * loose, Math.cos(t * 0.8) * 0.022 * loose));
	}

	/**
	 * Both boots built on mid-call and you are falling, not flying: the boot thrusters soften it, more so near the ground (the server keeps
	 * your fall distance at 0). v0.18.11 (user): a jump or a step down is left alone, and Jump lifts nobody: that was flying by accident.
	 * Your own movement only (the server cannot steer a player smoothly).
	 */
	private static void hover(Minecraft mc) {
		var p = mc.player;
		if (p != null && MicroRepeaterCall.flightOnline(p) && p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.IRON_MAN_FLYING, false)) {
			sway(p);
		}
		if (p == null || p.onGround() || p.isInWater() || p.getAbilities().flying || p.isFallFlying() || p.isPassenger() || p.fallDistance < 1.6f || !MicroRepeaterCall.bootsOnline(p)) {
			return;
		}
		Vec3 v = p.getDeltaMovement();
		double most = p.level().noCollision(p, p.getBoundingBox().expandTowards(0, -4, 0)) ? 0.5 : 0.3; // 10 blocks a second, 6 for the last few
		if (v.y >= -most) {
			return;
		}
		p.setDeltaMovement(v.x * 0.96, Math.min(-most, v.y * 0.7), v.z * 0.96);
		if (p.tickCount % 2 == 0 && !MicroRepeaterSchedule.plates(com.projecthero.mod.ironman.suit.SuitParts.suitId(p))) {
			for (int s = -1; s <= 1; s += 2) {
				double a = Math.toRadians(p.yBodyRot), ox = Math.cos(a) * 0.12 * s, oz = Math.sin(a) * 0.12 * s;
				p.level().addParticle(ParticleTypes.ELECTRIC_SPARK, p.getX() + ox, p.getY() - 0.05, p.getZ() + oz, 0, -0.15, 0);
			}
		}
	}

	// ======================================================================== easing

	private static float smooth(float x) {
		x = Math.max(0f, Math.min(1f, x));
		return x * x * (3f - 2f * x);
	}

}
