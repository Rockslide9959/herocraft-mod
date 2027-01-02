package com.projecthero.mod.client.ironman;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryCuts;
import com.projecthero.mod.ironman.entity.SentryPlates;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;

/**
 * v0.18.11 (user: the approved step-in and step-out films): a suit that opens round somebody. Every bone's own boxes are cut into a standing
 * shell (back, sides, soles, the helmet's top) and the plates over the side that opens; where, and on which hinge each one swings, is in
 * {@link SentryCuts}, by how much in {@link SentryPlates}. Nothing is added to the model: every plate wears the suit's own texture, with a dark
 * inner side and an edge, and hangs on by its hinge edge at every angle (user: "small gaps between the flaps so please fix that too"). Open
 * plates drag and flutter with how fast the suit moves. Opened from behind ({@link IronManSentryEntity#back}) the faceplate stays on.
 */
public final class SentryFrontPlates {
	private static final float PX = 1f / 16f;
	private static final float LINING_INSET = 0.008f;
	/** How thick a plate is. */
	private static final float THICK = 0.5f * PX;

	private static final float[] OPEN = new float[SentryPlates.COUNT];
	private static boolean active;
	/** It is the back that is open: the shell is the front, the plates the back. */
	private static boolean back;
	/** How far moving air pushes open plates round (degrees), and the clock of their flutter (seconds). */
	private static float drag, clock;
	/** The light of a raised palm. */
	private static float palm;
	private static Matrix4f palmAt;
	private static boolean hideHead;
	/** The first-person camera is in the suit. */
	private static boolean inside;

	private SentryFrontPlates() {
	}

	private static boolean drawing;
	/** Head joints moved for this draw, and where they were. */
	private static final java.util.Map<net.minecraft.client.model.geom.ModelPart, Float> HEADS = new java.util.IdentityHashMap<>();

	/** An armour stand's head joint is 1 px lower than a player's: for a sentry's own draw it goes where the wearer's is, or the helmet hops up as it closes. */
	public static void playerHead(net.minecraft.client.model.HumanoidModel<?> model) {
		if (drawing) { // every piece: the layer copies the stand's own joints in again before each one
			HEADS.putIfAbsent(model.head, model.head.y);
			model.head.y = 0f;
			SentryFlyOnClient.joints(model); // v0.18.11: on somebody who is moving: their limbs
		}
	}

	/** Before a sentry's armour stand is drawn. */
	static void begin(IronManSentryEntity sentry, float partialTick) {
		palmAt = null;
		drawing = true;
		active = false;
		for (int i = 0; i < OPEN.length; i++) {
			OPEN[i] = sentry.plate(i, partialTick);
			active |= OPEN[i] > 0.001f;
		}
		back = sentry.back();
		drag = sentry.drag(partialTick);
		clock = (sentry.tickCount + partialTick) / 20f;
		palm = sentry.isInvisible() ? 0f : sentry.palmLight(partialTick);
		active |= palm > 0.02f;
		// in first person the suit is round the camera: dark inside for as long as it is shut, and the helmet out of the way the
		// moment its HUD is on
		Minecraft mc = Minecraft.getInstance();
		inside = mc.player != null && mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() == mc.player
				&& (sentry.flyOn() != null ? sentry.stepperId() == mc.player.getId() && SentryFlyOnClient.on(sentry, partialTick) > 0.6f : sentry.catching() ? sentry.stepKind() == IronManSentryEntity.STEP_CATCH && sentry.stepperId() == mc.player.getId()
						: mc.player.distanceToSqr(sentry) < 0.09);
		hideHead = inside && (sentry.flyOn() != null && (moving(mc) || OPEN[SentryPlates.FACE] < 0.1f) || mc.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD)
				.getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem && sentry.stepKind() != IronManSentryEntity.STEP_WRAP); // (v0.18.11: they are on the move: no helmet in front of their eyes, not for a moment; standing still they see the mask come down)
		active |= inside;
		leaving = sentry.stepKind() == IronManSentryEntity.STEP_PET_ON || sentry.stepKind() == IronManSentryEntity.STEP_PET_OFF ? sentry : null;
		leavingAge = sentry.stepAge(partialTick);
		active |= leaving != null || DogClimbClient.drawing() || PetAboveClient.drawing();
	}

	private static boolean moving(Minecraft mc) {
		return !mc.player.onGround() || mc.player.getDeltaMovement().horizontalDistanceSqr() > 0.0004;
	}

	/** v0.18.11: this one is going to a dog (or coming back) plate by plate ({@code WolfArmorLayer} draws what has left): what is still here. */
	private static IronManSentryEntity leaving;
	private static float leavingAge;

	private static boolean gone(String part, int limb) {
		for (com.projecthero.mod.ironman.entity.PetPlates.Part p : com.projecthero.mod.ironman.entity.PetPlates.PARTS) {
			if (p.name().equals(part) && p.limb() == limb) {
				return com.projecthero.mod.ironman.entity.PetPlates.on(p, leavingAge, leaving.stepKind() == IronManSentryEntity.STEP_PET_OFF) > 0f;
			}
		}
		return false;
	}

	/** One bone of a suit that is leaving: the halves of it that haven't gone yet. */
	private static void drawLeaving(Pass p, String name, float z0) {
		int side = name.startsWith("right_") ? 0 : 1;
		boolean top, low;
		float split = -9f;
		if (name.equals("helmet")) {
			float cut = z0 + 1.6f * PX;
			if (!gone("HELMET", 0)) {
				p.part(null, -9f, 9f, -9f, 9f, cut, 9f, true);
			}
			if (!gone("FACE", 0)) {
				p.part(null, -9f, 9f, -9f, 9f, -9f, cut, true);
			}
			return;
		}
		if (name.endsWith("_boot")) {
			top = low = !gone("BOOT", side);
		} else if (name.endsWith("_thigh")) {
			top = low = !gone("GUARD", side);
		} else if (name.endsWith("_upper_arm")) {
			split = 18f * PX;
			top = !gone("EMITTER", side);
			low = !gone(side == 0 ? "SHOULDER_R" : "SHOULDER_L", 0);
		} else {
			split = 17f * PX;
			top = !gone("BACK_1", 0);
			low = !gone("FLANK_R", 0);
		}
		if (top) {
			p.part(null, -9f, 9f, split, 9f, -9f, 9f, true);
		}
		if (low && split > -9f) {
			p.part(null, -9f, 9f, -9f, split, -9f, 9f, true);
		}
	}

	/** After it: the inner frame's light. */
	static void end(MultiBufferSource buffers) {
		active = false;
		leaving = null;
		drawing = false;
		HEADS.forEach((joint, y) -> joint.y = y);
		HEADS.clear();
		hideHead = false;
		inside = false;
		if (palmAt == null || palm < 0.02f) {
			return;
		}
		VertexConsumer light = buffers.getBuffer(RenderType.lightning()); // soft, nothing thrown: a few fading squares in the hand
		for (int i = 0; i < 4; i++) {
			float half = (0.7f + i * 0.75f) * PX;
			glow(light, palmAt, half, (0.1f + i * 0.02f) * PX, 0.34f * palm / (1f + i * 0.9f));
		}
		palmAt = null;
	}

	/** A square of light in the palm, seen from both sides. */
	private static void glow(VertexConsumer vc, Matrix4f m, float half, float down, float alpha) {
		float[][] c = { { -half, -half }, { -half, half }, { half, half }, { half, -half } };
		for (int side = 0; side < 2; side++) {
			for (int i = 0; i < 4; i++) {
				float[] p = c[side == 0 ? i : 3 - i];
				vc.addVertex(m, p[0], -down, p[1]).setColor(0.67f, 0.88f, 1f, alpha);
			}
		}
	}

	/** Is a sentry with a plate off its seat being drawn right now? (render thread) */
	public static boolean active() {
		return active;
	}

	/** v0.18.12, for the Hulkbuster V2's own body: how far open {@code plate} of the suit being drawn is, which side opens, and is its helmet in front of the lens? */
	public static float openness(int plate) {
		return OPEN[plate];
	}

	public static boolean fromBehind() {
		return back;
	}

	public static boolean headHidden() {
		return hideHead;
	}

	/** Draw one bone: its shell and its plates. {@code frame} = the armour itself, not its glow pass. */
	public static void draw(PoseStack pose, GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour, int lining,
			boolean frame) {
		if (DogClimbClient.drawing()) { // v0.18.11: climbing off a dog
			DogClimbClient.bone(bone, buffer, light, overlay, colour, lining, !frame);
			return;
		}
		if (PetAboveClient.drawing()) { // v0.18.11: coming down on a pet
			PetAboveClient.bone(bone, buffer, light, overlay, colour, lining, !frame);
			return;
		}
		String name = bone.getName();
		Pass p = new Pass(pose, bone, buffer, light, overlay, colour, lining);
		float[] b = bounds(bone);
		if (leaving != null) {
			drawLeaving(p, name, b[4]);
			return;
		}
		if (name.equals("helmet") && hideHead) {
			return;
		}
		List<SentryCuts.Piece> pieces = (back ? BACK : FRONT).computeIfAbsent(bone, k -> SentryCuts.of(k.getName(), bounds(k), back));
		boolean open = false;
		for (SentryCuts.Piece piece : pieces) {
			open |= piece.hinge() == null ? pieces.size() == 1 : open(piece.plate());
		}
		for (SentryCuts.Piece piece : pieces) {
			SentryCuts.Box x = piece.box();
			Matrix4f base = piece.on() == null ? null : move(piece.on()), own = move(piece);
			Matrix4f at = own == null ? base : base == null ? own : new Matrix4f(base).mul(own);
			p.part(at, x.x0(), x.x1(), x.y0(), x.y1(), x.z0(), x.z1(), open);
			if (own != null) {
				p.join(base, at, piece);
			}
		}
		if (frame && palm > 0.02f && name.equals("right_upper_arm")) {
			palmAt = new Matrix4f(pose.last().pose()).translate((b[0] + b[1]) * 0.5f, 11.75f * PX, 0f);
		}
	}

	private static final Map<GeoBone, List<SentryCuts.Piece>> FRONT = new IdentityHashMap<>(), BACK = new IdentityHashMap<>();

	/** The bone's outermost x0, x1, y0, y1, z0, z1, and the top of its innermost skin. */
	private static float[] bounds(GeoBone bone) {
		float[] xz = IronManBraceletClient.bounds(bone), b = { xz[0], xz[1], Float.MAX_VALUE, -Float.MAX_VALUE, xz[2], xz[3], Float.MAX_VALUE };
		for (GeoCube cube : bone.getCubes()) {
			float top = -Float.MAX_VALUE;
			for (GeoQuad quad : cube.quads()) {
				if (quad != null) {
					for (var v : quad.vertices()) {
						top = Math.max(top, v.position().y());
						b[2] = Math.min(b[2], v.position().y());
						b[3] = Math.max(b[3], v.position().y());
					}
				}
			}
			b[6] = Math.min(b[6], top);
		}
		return b;
	}

	/** How {@code piece} has turned on its own hinge right now, null = shut. */
	private static Matrix4f move(SentryCuts.Piece piece) {
		SentryCuts.Hinge h = piece.hinge();
		if (h == null || !open(piece.plate())) {
			return null;
		}
		return h.turn(h.wave() < 0f ? h.most() * OPEN[piece.plate()] : turn(piece.plate(), h.most(), h.wave()));
	}

	private static boolean open(int plate) {
		return OPEN[plate] > 0.001f;
	}

	/** How far {@code plate} has turned (degrees) of {@code most}, with the wind on it; {@code y} (pixels) so that they don't flutter as one. */
	private static float turn(int plate, float most, float y) {
		float o = OPEN[plate], wind = o > 0.3f ? drag * (0.4f + 0.35f * (float) Math.sin(clock * 17f + y * 0.5f)) * Math.min(1f, (o - 0.3f) * 3f) : 0f;
		return most * o + Math.signum(most) * wind;
	}

	private record Pass(PoseStack pose, GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour, int lining) {
		/**
		 * A suit has two skins, one a hair inside the other, and a hinge can lie on only one of them: this closes the sliver between the edge
		 * the plate was cut from ({@code base}, null = the shell) and the plate's own edge ({@code at}), so there is never sky at a hinge.
		 */
		void join(Matrix4f base, Matrix4f at, SentryCuts.Piece piece) {
			SentryCuts.Hinge h = piece.hinge();
			SentryCuts.Box x = piece.box();
			Matrix4f m0 = new Matrix4f(pose.last().pose()), m1 = new Matrix4f(m0).mul(at);
			if (base != null) {
				m0.mul(base);
			}
			Vector3f v = new Vector3f();
			for (GeoCube cube : bone.getCubes()) {
				for (GeoQuad quad : cube.quads()) {
					IronManBraceletClient.Vert[] c = quad == null ? null : cut(quad, x.x0(), x.x1(), x.y0(), x.y1(), x.z0(), x.z1());
					for (int i = 0; c != null && i < c.length; i++) {
						IronManBraceletClient.Vert a = c[i], b = c[(i + 1) % c.length];
						if (!atHinge(h, a) || !atHinge(h, b) || Math.abs(along(h.axis(), a) - along(h.axis(), b)) < 1.0e-4f) {
							continue;
						}
						Vector3f q = pose.last().normal().transform(new Vector3f(quad.normal().x(), quad.normal().y(), quad.normal().z()));
						for (int side = 0; side < 2; side++) {
							for (int k = 0; k < 4; k++) {
								int j = side == 0 ? k : 3 - k;
								IronManBraceletClient.Vert w = j == 0 || j == 3 ? a : b;
								(j < 2 ? m0 : m1).transformPosition(w.x(), w.y(), w.z(), v);
								buffer.addVertex(v.x(), v.y(), v.z(), lining, w.u(), w.v(), overlay, light, side == 0 ? q.x() : -q.x(), side == 0 ? q.y() : -q.y(),
										side == 0 ? q.z() : -q.z());
							}
						}
					}
				}
			}
		}

		private static boolean onCut(IronManBraceletClient.Vert a, IronManBraceletClient.Vert b, float[] planes) {
			for (int i = 0; i < 6; i++) {
				if (Math.abs(along(i / 2, a) - planes[i]) < 1.0e-4f && Math.abs(along(i / 2, b) - planes[i]) < 1.0e-4f) {
					return true;
				}
			}
			return false;
		}

		private static float along(int axis, IronManBraceletClient.Vert v) {
			return axis == 0 ? v.x() : axis == 1 ? v.y() : v.z();
		}

		/** On the cut, and near the hinge but not on it (there the two edges are one). */
		private static boolean atHinge(SentryCuts.Hinge h, IronManBraceletClient.Vert v) {
			if (Math.abs(along(h.cutAxis(), v) - h.cut()) > 1.0e-4f) {
				return false;
			}
			float dx = h.axis() == 0 ? 0f : v.x() - h.x(), dy = h.axis() == 1 ? 0f : v.y() - h.y(), dz = h.axis() == 2 ? 0f : v.z() - h.z();
			float d = dx * dx + dy * dy + dz * dz;
			return d > 1.0e-8f && d < PX * PX;
		}

		/** The bone's boxes inside this block of its own space, moved by {@code move} (null = left standing). */
		void part(Matrix4f move, float x0, float x1, float y0, float y1, float z0, float z1, boolean lined) {
			Matrix4f m = new Matrix4f(pose.last().pose());
			Matrix3f n = new Matrix3f(pose.last().normal());
			if (move != null) {
				m.mul(move);
				n.mul(new Matrix3f(move));
			}
			Vector3f v = new Vector3f();
			for (GeoCube cube : bone.getCubes()) {
				for (GeoQuad quad : cube.quads()) {
					if (quad == null) {
						continue;
					}
					IronManBraceletClient.Vert[] c = cut(quad, x0, x1, y0, y1, z0, z1);
					if (c == null) {
						continue;
					}
					Vector3f q = quad.normal();
					Vector3f normal = n.transform(new Vector3f(q.x(), q.y(), q.z()));
					for (IronManBraceletClient.Vert w : c) {
						m.transformPosition(w.x(), w.y(), w.z(), v);
						buffer.addVertex(v.x(), v.y(), v.z(), colour, w.u(), w.v(), overlay, light, normal.x(), normal.y(), normal.z());
					}
					if (!lined && !inside) {
						continue;
					}
					if (move != null && !inside) {
						thick(m, n, c, q, normal, v, new float[] { x0, x1, y0, y1, z0, z1 });
						continue;
					}
					// the dark inner metal, a hair inside every face: seen from inside, hidden from outside
					for (IronManBraceletClient.Vert w : c) {
						m.transformPosition(w.x() - q.x() * LINING_INSET, w.y() - q.y() * LINING_INSET, w.z() - q.z() * LINING_INSET, v);
						buffer.addVertex(v.x(), v.y(), v.z(), lining, w.u(), w.v(), overlay, light, -normal.x(), -normal.y(), -normal.z());
					}
				}
			}
		}

		/** A plate off its seat: its dark inner side {@link #THICK} in, and an edge wherever it was cut (elsewhere its own next side is there, in the same place). */
		private void thick(Matrix4f m, Matrix3f n, IronManBraceletClient.Vert[] c, Vector3f q, Vector3f normal, Vector3f v, float[] planes) {
			for (int i = c.length - 1; i >= 0; i--) {
				IronManBraceletClient.Vert w = c[i];
				m.transformPosition(w.x() - q.x() * THICK, w.y() - q.y() * THICK, w.z() - q.z() * THICK, v);
				buffer.addVertex(v.x(), v.y(), v.z(), lining, w.u(), w.v(), overlay, light, -normal.x(), -normal.y(), -normal.z());
			}
			for (int i = 0; i < c.length; i++) {
				IronManBraceletClient.Vert a = c[i], b = c[(i + 1) % c.length];
				if (!onCut(a, b, planes)) {
					continue;
				}
				Vector3f out = n.transform(new Vector3f(b.x() - a.x(), b.y() - a.y(), b.z() - a.z()).cross(q.x(), q.y(), q.z()));
				if (out.lengthSquared() < 1.0e-12f) {
					continue;
				}
				out.normalize();
				for (int k = 0; k < 4; k++) {
					IronManBraceletClient.Vert w = k == 0 || k == 3 ? a : b;
					float in = k < 2 ? 0f : THICK;
					m.transformPosition(w.x() - q.x() * in, w.y() - q.y() * in, w.z() - q.z() * in, v);
					buffer.addVertex(v.x(), v.y(), v.z(), lining, w.u(), w.v(), overlay, light, out.x(), out.y(), out.z());
				}
			}
		}
	}

	static IronManBraceletClient.Vert[] cut(GeoQuad quad, float x0, float x1, float y0, float y1, float z0, float z1) {
		var vs = quad.vertices();
		IronManBraceletClient.Vert[] v = new IronManBraceletClient.Vert[vs.length];
		for (int i = 0; i < vs.length; i++) {
			v[i] = new IronManBraceletClient.Vert(vs[i].position().x(), vs[i].position().y(), vs[i].position().z(), vs[i].texU(), vs[i].texV());
		}
		float[][] planes = { { x0, x1 }, { y0, y1 }, { z0, z1 } };
		for (int axis = 0; axis < 3; axis++) {
			if (planes[axis][0] > -9f) {
				v = IronManSentryClient.clip(v, axis, planes[axis][0], true);
			}
			if (v != null && planes[axis][1] < 9f) {
				v = IronManSentryClient.clip(v, axis, planes[axis][1], false);
			}
			if (v == null) {
				return null;
			}
		}
		return v;
	}
}
