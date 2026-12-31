package com.projecthero.mod.client.ironman;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

/**
 * v0.18.11 (user: suit-ups "to match more what happens in the video"): an Iron Man suit opened up into its <b>plates</b>. Every
 * face of the worn armour is cut into panels along whole texels; each panel is a plate with a thickness, hinged along one of its
 * own edges, that swings out to the open position or shut flush with the suit. A {@link Choreo} says where each plate is at the
 * moment; {@code SuperheroArmorRenderer} hands every quad of the suit to {@link #quad}.
 *
 * <p>The plates are the suit's own quads in the bone's rest space, so they ride whatever pose the body is in and wear whatever
 * texture the piece does (battle damage and all); nothing is baked or generated. The player's armour and a suit piece drawn on
 * its own (a gantry arm's cargo: {@link #stand}) both go through here. {@link IronManInnerFrame} draws the silver frame
 * underneath.
 */
public final class IronManPlates {
	private IronManPlates() {
	}

	// body parts
	public static final int HEAD = 0, BODY = 1, R_ARM = 2, L_ARM = 3, R_LEG = 4, L_LEG = 5, R_BOOT = 6, L_BOOT = 7, DOME = 8;
	// faces: front, back, the outer and inner side (the wearer's right / left on the head and torso), top, bottom
	public static final int FRONT = 0, BACK = 1, OUTER = 2, INNER = 3, TOP = 4, BOTTOM = 5;
	/** Which edge of the plate its hinge runs along. TOP_EDGE / BOTTOM_EDGE only on upright faces. */
	public enum Hinge {
		TOP_EDGE, BOTTOM_EDGE, FRONT_EDGE, BACK_EDGE, OUTER_EDGE, INNER_EDGE
	}

	/** One plate's place, filled in by the choreography. Reset to flush before every call. */
	public static final class Plate {
		boolean hidden, flush;
		/** How far the plate has slid out from its hinge edge, 0..1. */
		float grow;
		/** How far open it stands (degrees from flush, outward). */
		float angle;
		Hinge hinge;
		/** Moved off its place: sideways (toward the outer side), up, forward -- model pixels. */
		float dx, dy, dz;
		/** Off the body altogether: to the wearer's right, up, back -- blocks, in the wearer's own frame (not the limb's). */
		float cx, cy, cz;
		/** Stands in the wearer's frame at rest, not following the limb (a boot he has stepped out of). */
		boolean detached;

		private void reset() {
			hidden = false;
			flush = true;
			grow = 1f;
			angle = 0f;
			hinge = Hinge.TOP_EDGE;
			dx = dy = dz = 0f;
			cx = cy = cz = 0f;
			detached = false;
		}

		public void hide() {
			hidden = true;
		}

		/** Carries the plate off the body: {@code right}, {@code up}, {@code back} in blocks, in the wearer's frame. */
		public Plate carry(float right, float up, float back) {
			cx = right;
			cy = up;
			cz = back;
			if (Math.abs(right) + Math.abs(up) + Math.abs(back) > 0.0005f) {
				flush = false;
			}
			return this;
		}

		/** The plate no longer follows the limb it belongs to. */
		public void detach() {
			detached = true;
			flush = false;
		}

		/** Moves the whole plate off its place (pixels). */
		public Plate move(float outward, float up, float forward) {
			dx = outward;
			dy = up;
			dz = forward;
			if (Math.abs(outward) + Math.abs(up) + Math.abs(forward) > 0.01f) {
				flush = false;
			}
			return this;
		}

		/**
		 * The plate at {@code t} of its swing: 0 = not there yet, then it slides out of its hinge already standing {@code open}
		 * degrees off the suit, then snaps shut; 1 = flush.
		 */
		public Plate shut(float t, Hinge edge, float open) {
			if (t <= 0f) {
				hidden = true;
			} else if (t < 1f) {
				flush = false;
				hinge = edge;
				grow = 0.15f + 0.85f * AT(t / 0.4f);
				float k = Mth.clamp((t - 0.3f) / 0.7f, 0f, 1f);
				angle = open * (1f - k * k * (2f - k)); // gathers speed and lands hard
			}
			return this;
		}

		/** Held open by {@code k} (0 = flush, 1 = {@code open} degrees), full size. */
		public Plate ajar(float k, Hinge edge, float open) {
			if (k > 0.001f) {
				flush = false;
				hinge = edge;
				angle = open * k;
			}
			return this;
		}
	}

	private static float AT(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * (2f - x);
	}

	/** Where every plate is right now. Rows count from the top (from the front on a top / bottom face), columns from the outer side. */
	@FunctionalInterface
	public interface Choreo {
		void plate(int part, int face, int row, int rows, int col, int cols, Plate p);
	}

	/** The plates of {@code player}'s suit right now, or null while it is simply worn. */
	public static Choreo of(Player player, float partialTick) {
		Choreo gantry = IronManGantryPlates.of(player, partialTick);
		if (gantry == null) {
			gantry = IronManWalkOff.plates(player, partialTick);
		}
		return gantry != null ? gantry : AttachePlates.of(player, partialTick);
	}

	/** The armour's frame before any limb turns it (feet at the origin, y up, blocks); render thread only. */
	private static final Matrix4f BASE = new Matrix4f();

	/** At each top-level bone: the frame a carried plate is moved in. */
	public static void base(Matrix4f m) {
		BASE.set(m);
	}

	/** v0.18.11: puts that frame into {@code pose} (the folded helmet sits on the body, not on the head). */
	static void base(com.mojang.blaze3d.vertex.PoseStack pose) {
		pose.last().pose().set(BASE);
	}

	/** Set around drawing one piece on a stand (a gantry arm's cargo); render thread only. */
	public static Choreo stand;

	// ---------------- the bone being drawn

	private static final Plate PLATE = new Plate();
	private static Choreo choreo;
	private static int part = -1;
	/** v0.18.11: the suit-up film this bone is in ({@link SuitFilmPlates}), and whether the steel behind its pieces is drawn yet. */
	private static com.projecthero.mod.ironman.gantry.SuitFilm.Frame film;
	private static boolean backed;
	private static float minX, maxX, minY, maxY, minZ, maxZ;

	/** Is the bone being drawn split into plates? */
	public static boolean active() {
		return choreo != null;
	}

	/** Before a bone's own cubes: which part they are. {@code c} null = drawn whole. */
	public static void begin(GeoBone bone, Choreo c) {
		choreo = null;
		if (c == null || bone.getCubes().isEmpty()) {
			return;
		}
		part = partOf(bone.getName());
		if (part >= 0) {
			choreo = c;
			film = c instanceof SuitFilmPlates.Solid s ? s.frame() : null;
			backed = false;
		}
	}

	public static void end() {
		choreo = null;
		film = null;
		part = -1;
	}

	private static int partOf(String bone) {
		return switch (bone) {
			case "helmet" -> HEAD;
			case "chest" -> BODY;
			case "right_upper_arm" -> R_ARM;
			case "left_upper_arm" -> L_ARM;
			case "right_thigh" -> R_LEG;
			case "left_thigh" -> L_LEG;
			case "right_boot" -> R_BOOT;
			case "left_boot" -> L_BOOT;
			default -> -1;
		};
	}

	/** Before a cube: its box in the bone's rest space (which face of it a quad is). */
	public static void cube(GeoCube cube) {
		minX = minY = minZ = Float.MAX_VALUE;
		maxX = maxY = maxZ = -Float.MAX_VALUE;
		for (GeoQuad q : cube.quads()) {
			if (q == null) {
				continue;
			}
			for (GeoVertex v : q.vertices()) {
				Vector3f p = v.position();
				minX = Math.min(minX, p.x());
				maxX = Math.max(maxX, p.x());
				minY = Math.min(minY, p.y());
				maxY = Math.max(maxY, p.y());
				minZ = Math.min(minZ, p.z());
				maxZ = Math.max(maxZ, p.z());
			}
		}
	}

	private static int rows(int pt, int face) {
		if (face >= TOP) {
			return pt == HEAD && face == TOP ? 2 : 1;
		}
		return switch (pt) {
			case HEAD -> face == FRONT ? 1 : 2;
			case BODY -> 3;
			case R_ARM, L_ARM -> 4;
			case R_LEG, L_LEG -> 2;
			default -> 1;
		};
	}

	private static int cols(int pt, int face) {
		return switch (pt) {
			case HEAD -> face == FRONT || face == BOTTOM ? 1 : 2;
			case BODY -> face == OUTER || face == INNER ? 1 : 2;
			default -> 1;
		};
	}

	private static final int DARK = 0x4A4E57, RIM = 0x9BA1AD;

	/** Draws one quad of the suit as its plates. False: every plate of it is flush, draw it the ordinary way. */
	public static boolean quad(GeoQuad quad, Matrix4f pose, VertexConsumer buffer, int light, int overlay, int colour, boolean glow) {
		GeoVertex[] v = quad.vertices();
		Vector3f a = v[0].position(), b = v[1].position(), c = v[2].position(), d = v[3].position();
		float eps = 1.0e-4f;
		// in the bone's rest space +x is the wearer's right, so a right limb's outer side is +x (the head and torso count the same way)
		float outX = part == L_ARM || part == L_LEG || part == L_BOOT ? -1f : 1f;
		int face;
		float nx = 0f, ny = 0f, nz = 0f;
		if (Math.abs(a.x() - b.x()) < eps && Math.abs(a.x() - c.x()) < eps) {
			boolean pos = a.x() > (minX + maxX) * 0.5f;
			nx = pos ? 1f : -1f;
			face = nx == outX ? OUTER : INNER;
		} else if (Math.abs(a.y() - b.y()) < eps && Math.abs(a.y() - c.y()) < eps) {
			ny = a.y() > (minY + maxY) * 0.5f ? 1f : -1f;
			face = ny > 0f ? TOP : BOTTOM;
		} else {
			nz = a.z() > (minZ + maxZ) * 0.5f ? 1f : -1f;
			face = nz < 0f ? FRONT : BACK;
		}
		boolean dome = part == HEAD && maxX - minX > 9.5f / 16f;
		int pt = dome ? DOME : part;
		if (film != null) {
			if (!backed && !glow && !dome) {
				backed = true;
				SuitFilmPlates.backs(film, part, quad, BASE, pose, buffer, light, overlay, colour);
				if (part == HEAD) {
					SuitFilmPlates.backs(film, com.projecthero.mod.ironman.gantry.SuitFilm.FACE, quad, BASE, pose, buffer, light, overlay, colour);
				}
			}
			// a closed helmet's front is its faceplate
			int of = pt == HEAD && face == FRONT ? com.projecthero.mod.ironman.gantry.SuitFilm.FACE : pt;
			if (film.pieces(of) != null) {
				return SuitFilmPlates.quad(film, of, quad, nx, ny, nz, BASE, pose, buffer, light, overlay, colour);
			}
		}
		int rows = dome ? 1 : rows(pt, face), cols = dome ? 1 : cols(pt, face);
		boolean any = false;
		for (int pass = 0; pass < 2; pass++) {
			for (int r = 0; r < rows; r++) {
				for (int col = 0; col < cols; col++) {
					PLATE.reset();
					choreo.plate(pt, face, r, rows, col, cols, PLATE);
					if (pass == 0) {
						any |= PLATE.hidden || !PLATE.flush;
					} else if (!PLATE.hidden) {
						draw(v, face, r, rows, col, cols, outX, nx, ny, nz, pose, buffer, light, overlay, colour, glow, dome);
					}
				}
			}
			if (!any) {
				return false;
			}
		}
		return true;
	}

	private static final Vector3f[] P = { new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f() };
	private static final Vector3f[] IN = { new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f() };
	private static final float[] U = new float[4], V = new float[4];

	/** The plate's own corner on the quad: fraction {@code fr} down its rows and {@code fc} across its columns. */
	private static void corner(GeoVertex[] v, int face, float outX, float fr, float fc, int k) {
		// the box coordinates this corner stands at, then the quad's own s / t for them
		float x, y, z;
		float outer = outX > 0f ? maxX : minX, inner = outX > 0f ? minX : maxX;
		switch (face) {
			case FRONT, BACK -> {
				x = Mth.lerp(fc, outer, inner);
				y = Mth.lerp(fr, maxY, minY);
				z = v[0].position().z();
			}
			case OUTER, INNER -> {
				x = v[0].position().x();
				y = Mth.lerp(fr, maxY, minY);
				z = Mth.lerp(fc, minZ, maxZ);
			}
			default -> {
				x = Mth.lerp(fc, outer, inner);
				y = v[0].position().y();
				z = Mth.lerp(fr, minZ, maxZ);
			}
		}
		Vector3f o = v[0].position(), e1 = v[1].position(), e2 = v[3].position();
		float s = along(o, e1, x, y, z), t = along(o, e2, x, y, z);
		P[k].set(x, y, z);
		U[k] = v[0].texU() + (v[1].texU() - v[0].texU()) * s + (v[3].texU() - v[0].texU()) * t;
		V[k] = v[0].texV() + (v[1].texV() - v[0].texV()) * s + (v[3].texV() - v[0].texV()) * t;
	}

	private static float along(Vector3f o, Vector3f e, float x, float y, float z) {
		float ex = e.x() - o.x(), ey = e.y() - o.y(), ez = e.z() - o.z();
		float l = ex * ex + ey * ey + ez * ez;
		return l < 1.0e-9f ? 0f : ((x - o.x()) * ex + (y - o.y()) * ey + (z - o.z()) * ez) / l;
	}

	private static final Vector3f H = new Vector3f(), E = new Vector3f(), N = new Vector3f(), E2 = new Vector3f(), N2 = new Vector3f(), T = new Vector3f();
	private static final Vector4f OUT = new Vector4f();

	private static void draw(GeoVertex[] v, int face, int row, int rows, int col, int cols, float outX, float nx, float ny, float nz,
			Matrix4f pose, VertexConsumer buffer, int light, int overlay, int colour, boolean glow, boolean dome) {
		float r0 = row / (float) rows, r1 = (row + 1) / (float) rows, c0 = col / (float) cols, c1 = (col + 1) / (float) cols;
		if (PLATE.detached) {
			pose = BASE;
		}
		BASE.transformDirection(CARRY.set(PLATE.cx, PLATE.cy, PLATE.cz));
		corner(v, face, outX, r0, c0, 0);
		corner(v, face, outX, r0, c1, 1);
		corner(v, face, outX, r1, c1, 2);
		corner(v, face, outX, r1, c0, 3);
		N.set(nx, ny, nz);
		Plate p = PLATE;
		if (!p.flush) {
			// the hinge line (its middle) and the direction the plate runs away from it
			int h0, h1;
			boolean upright = face < TOP, side = face == OUTER || face == INNER;
			switch (p.hinge) {
				case BOTTOM_EDGE -> {
					h0 = 2;
					h1 = 3;
				}
				case FRONT_EDGE -> {
					h0 = 0;
					h1 = side ? 3 : 1;
				}
				case BACK_EDGE -> {
					h0 = 2;
					h1 = side ? 1 : 3;
				}
				case OUTER_EDGE -> {
					h0 = 0;
					h1 = 3;
				}
				case INNER_EDGE -> {
					h0 = 1;
					h1 = 2;
				}
				default -> {
					h0 = 0;
					h1 = upright ? 1 : 3;
				}
			}
			H.set(P[h0]).add(P[h1]).mul(0.5f);
			E.set(P[0]).add(P[1]).add(P[2]).add(P[3]).mul(0.25f).sub(H);
			if (E.lengthSquared() > 1.0e-9f) {
				E.normalize();
			}
			float rad = p.angle * Mth.DEG_TO_RAD, cos = Mth.cos(rad), sin = Mth.sin(rad);
			E2.set(E).mul(cos).add(T.set(N).mul(sin));
			N2.set(N).mul(cos).sub(T.set(E).mul(sin));
			for (int i = 0; i < 4; i++) {
				T.set(P[i]).sub(H);
				float e = T.dot(E), n = T.dot(N);
				// what is left runs along the hinge
				float wx = T.x() - E.x() * e - N.x() * n, wy = T.y() - E.y() * e - N.y() * n, wz = T.z() - E.z() * e - N.z() * n;
				e *= p.grow;
				P[i].set(H.x() + wx + E2.x() * e + N2.x() * n + p.dx * outX / 16f, H.y() + wy + E2.y() * e + N2.y() * n + p.dy / 16f,
						H.z() + wz + E2.z() * e + N2.z() * n - p.dz / 16f);
			}
			N.set(N2);
		}
		face(P, false, N, pose, buffer, light, overlay, colour);
		if (p.flush || glow || dome) {
			return;
		}
		// the plate's thickness: a dark inner side and a steel rim
		float depth = 0.55f / 16f;
		for (int i = 0; i < 4; i++) {
			IN[i].set(P[i]).sub(T.set(N).mul(depth));
		}
		face(IN, true, T.set(N).negate(), pose, buffer, light, overlay, tint(colour, DARK));
		int rim = tint(colour, RIM);
		for (int i = 0; i < 4; i++) {
			int j = (i + 1) & 3;
			E.set(P[j]).sub(P[i]).cross(N).normalize();
			// the rim wears the texels just inside its edge
			float cu = (U[0] + U[1] + U[2] + U[3]) * 0.25f, cv = (V[0] + V[1] + V[2] + V[3]) * 0.25f;
			float ui = Mth.lerp(0.12f, U[i], cu), vi = Mth.lerp(0.12f, V[i], cv), uj = Mth.lerp(0.12f, U[j], cu), vj = Mth.lerp(0.12f, V[j], cv);
			vertex(P[i], ui, vi, E, pose, buffer, light, overlay, rim);
			vertex(P[j], uj, vj, E, pose, buffer, light, overlay, rim);
			vertex(IN[j], uj, vj, E, pose, buffer, light, overlay, rim);
			vertex(IN[i], ui, vi, E, pose, buffer, light, overlay, rim);
		}
	}

	private static void face(Vector3f[] q, boolean back, Vector3f n, Matrix4f pose, VertexConsumer buffer, int light, int overlay, int colour) {
		Vector3f nn = new Vector3f(n);
		for (int i = 0; i < 4; i++) {
			int k = back ? 3 - i : i;
			vertex(q[k], U[k], V[k], nn, pose, buffer, light, overlay, colour);
		}
	}

	private static final Vector3f NT = new Vector3f(), CARRY = new Vector3f();

	private static void vertex(Vector3f p, float u, float v, Vector3f n, Matrix4f pose, VertexConsumer buffer, int light, int overlay, int colour) {
		pose.transform(OUT.set(p.x(), p.y(), p.z(), 1f));
		pose.transformDirection(NT.set(n)).normalize();
		buffer.addVertex(OUT.x() + CARRY.x(), OUT.y() + CARRY.y(), OUT.z() + CARRY.z(), colour, u, v, overlay, light, NT.x(), NT.y(), NT.z());
	}

	/** {@code colour} times {@code rgb}, alpha kept (cut-out texels stay cut out). */
	static int tint(int colour, int rgb) {
		int r = ((colour >> 16) & 0xFF) * ((rgb >> 16) & 0xFF) / 255, g = ((colour >> 8) & 0xFF) * ((rgb >> 8) & 0xFF) / 255;
		int b = (colour & 0xFF) * (rgb & 0xFF) / 255;
		return colour & 0xFF000000 | r << 16 | g << 8 | b;
	}
}
