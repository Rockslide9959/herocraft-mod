package com.projecthero.mod.client.ironman;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryPlates;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;

/**
 * v0.18.11 (user: "how the suit opens and closes around the player ... according to whats in the video"): a Sentry Mode suit with
 * its front open. Every bone's own boxes are cut into a standing shell (back, sides, soles) and the plates over the front of it,
 * and each plate swings out on a hinge at the side by its own amount ({@link SentryPlates}): the chest in two halves, the belly in
 * two, each arm in two pairs, the thighs, shins and boots in one piece each, hinged outside. The faceplate turns up over the
 * crown and the rest of the helmet tips back behind the neck. Nothing is added to the model -- every plate wears the suit's own
 * texture. Opened from behind ({@link IronManSentryEntity#back}) it is the mirror image: the front stands, the backs of the same
 * parts swing out, the back of the helmet as two doors, and the nape folds down first and up last. Inside, a dark lining and a thin lit frame (spine, ribs, limb rails) so it isn't a hollow shell.
 */
public final class SentryFrontPlates {
	private static final float PX = 1f / 16f;
	/** The plates are the front this deep; the rest of each box is the shell that stays standing. */
	private static final float DEPTH = 1.25f * PX;
	private static final float LINING_INSET = 0.008f;

	private static final float[] OPEN = new float[SentryPlates.COUNT];
	private static boolean active;
	/** It is the back that is open: the shell is the front, the plates the back. */
	private static boolean back;
	private static boolean lit;
	private static boolean hideHead;
	/** The first-person camera is in the suit. */
	private static boolean inside;

	/** One bone's piece of the inner frame, drawn once the armour's own buffer is done with. */
	private record Rail(Matrix4f pose, float x0, float x1, float y0, float y1, float z, float glow) {
	}

	private static final List<Rail> RAILS = new ArrayList<>();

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
		RAILS.clear();
		drawing = true;
		active = false;
		for (int i = 0; i < OPEN.length; i++) {
			OPEN[i] = sentry.plate(i, partialTick);
			active |= OPEN[i] > 0.001f;
		}
		back = sentry.back();
		lit = sentry.powered() && !sentry.isInvisible();
		// in first person the suit is round the camera: dark inside for as long as it is shut, and the helmet out of the way the
		// moment its HUD is on
		Minecraft mc = Minecraft.getInstance();
		inside = mc.player != null && mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() == mc.player
				&& (sentry.flyOn() != null ? sentry.stepperId() == mc.player.getId() && SentryFlyOnClient.on(sentry, partialTick) > 0.6f : sentry.catching() ? sentry.stepKind() == IronManSentryEntity.STEP_CATCH && sentry.stepperId() == mc.player.getId()
						: mc.player.distanceToSqr(sentry) < 0.09);
		hideHead = inside && (sentry.flyOn() != null || mc.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD)
				.getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem && sentry.stepKind() != IronManSentryEntity.STEP_WRAP); // (v0.18.11: they are on the move: no helmet in front of their eyes, not for a moment)
		active |= inside;
		leaving = sentry.stepKind() == IronManSentryEntity.STEP_PET_ON || sentry.stepKind() == IronManSentryEntity.STEP_PET_OFF ? sentry : null;
		leavingAge = sentry.stepAge(partialTick);
		active |= leaving != null || DogClimbClient.drawing() || PetAboveClient.drawing();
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
		if (RAILS.isEmpty()) {
			return;
		}
		VertexConsumer light = buffers.getBuffer(RenderType.lightning());
		for (Rail r : RAILS) {
			float a = Math.min(1f, r.glow * 1.4f);
			quad(light, r.pose, r.x0 - 0.35f * PX, r.x1 + 0.35f * PX, r.y0 - 0.2f * PX, r.y1 + 0.2f * PX, r.z, 0.18f * a);
			quad(light, r.pose, r.x0, r.x1, r.y0, r.y1, r.z + (back ? 0.02f : -0.02f) * PX, 0.75f * a);
		}
		RAILS.clear();
	}

	private static void quad(VertexConsumer vc, Matrix4f m, float x0, float x1, float y0, float y1, float z, float alpha) {
		vc.addVertex(m, x0, y0, z).setColor(0.35f, 0.75f, 1f, alpha);
		vc.addVertex(m, x0, y1, z).setColor(0.35f, 0.75f, 1f, alpha);
		vc.addVertex(m, x1, y1, z).setColor(0.35f, 0.75f, 1f, alpha);
		vc.addVertex(m, x1, y0, z).setColor(0.35f, 0.75f, 1f, alpha);
		vc.addVertex(m, x1, y0, z).setColor(0.35f, 0.75f, 1f, alpha);
		vc.addVertex(m, x1, y1, z).setColor(0.35f, 0.75f, 1f, alpha);
		vc.addVertex(m, x0, y1, z).setColor(0.35f, 0.75f, 1f, alpha);
		vc.addVertex(m, x0, y0, z).setColor(0.35f, 0.75f, 1f, alpha);
	}

	/** Is a sentry with a plate off its seat being drawn right now? (render thread) */
	public static boolean active() {
		return active;
	}

	/** Draw one bone: its shell and its plates. {@code frame} = also leave its piece of the lit inner frame (not the glow pass). */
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
		float[] xz = IronManBraceletClient.bounds(bone);
		float x0 = xz[0], x1 = xz[1], z0 = xz[2], z1 = xz[3];
		float cut = back ? z1 - DEPTH : z0 + DEPTH;
		// the shell keeps this much of the depth, the plates have the rest
		float s0 = back ? -9f : cut, s1 = back ? cut : 9f, q0 = back ? cut : -9f, q1 = back ? 9f : cut;
		float railZ = back ? z0 + 0.5f * PX : z1 - 0.5f * PX;
		float mid = (x0 + x1) * 0.5f;
		Pass p = new Pass(pose, bone, buffer, light, overlay, colour, lining);
		if (leaving != null) {
			drawLeaving(p, name, z0);
			return;
		}
		if (name.equals("helmet")) {
			if (hideHead) {
				return;
			}
			float tip = OPEN[SentryPlates.HELMET], face = OPEN[SentryPlates.FACE];
			if (back) {
				helmetBack(p, x0, x1, z0, z1, tip, face, frame);
				return;
			}
			float y0 = 24f * PX, yMid = 28f * PX, zMid = (z0 + z1) * 0.5f;
			// tips back behind the neck, as far as it takes to clear the wearer's head
			Matrix4f shell = new Matrix4f().translate(0f, -1.2f * PX * tip, 1.2f * PX * tip).translate(0f, y0, z1)
					.rotateX((float) Math.toRadians(38f * tip)).translate(0f, -y0, -z1);
			cut = z0 + 1.6f * PX;
			p.part(shell, -9f, 9f, -9f, 9f, cut, 9f, tip > 0.01f || face > 0.01f);
			// the faceplate turns up over the crown, lifted clear of it
			Matrix4f plate = new Matrix4f(shell).translate(0f, 0.9f * PX * face, 0f).translate(0f, yMid, zMid)
					.rotateX((float) Math.toRadians(84f * face)).translate(0f, -yMid, -zMid);
			p.part(plate, -9f, 9f, -9f, 9f, -9f, cut, face > 0.01f || tip > 0.01f);
			if (frame) {
				p.rail(shell, mid - 2.6f * PX, mid - 2.2f * PX, y0 + 1f * PX, y0 + 6f * PX, z1 - 0.8f * PX, tip);
				p.rail(shell, mid + 2.2f * PX, mid + 2.6f * PX, y0 + 1f * PX, y0 + 6f * PX, z1 - 0.8f * PX, tip);
			}
			return;
		}
		boolean right = name.startsWith("right_");
		boolean arm = name.endsWith("_upper_arm"), leg = name.endsWith("_thigh"), boot = name.endsWith("_boot");
		if (name.equals("chest") || arm) {
			int top = arm ? right ? SentryPlates.R_UPPER_ARM : SentryPlates.L_UPPER_ARM : SentryPlates.CHEST;
			int low = arm ? right ? SentryPlates.R_FOREARM : SentryPlates.L_FOREARM : SentryPlates.BELLY;
			float split = (arm ? 18f : 17f) * PX;
			float a = OPEN[top], b = OPEN[low];
			boolean open = a > 0.001f || b > 0.001f;
			p.part(null, -9f, 9f, -9f, 9f, s0, s1, open);
			float swing = arm ? 100f : 112f;
			p.part(door(x0, cut, -1, swing * a, a), -9f, mid, split, 9f, q0, q1, open);
			p.part(door(x1, cut, 1, swing * a, a), mid, 9f, split, 9f, q0, q1, open);
			p.part(door(x0, cut, -1, (swing - 8f) * b, b), -9f, mid, -9f, split, q0, q1, open);
			p.part(door(x1, cut, 1, (swing - 8f) * b, b), mid, 9f, -9f, split, q0, q1, open);
			if (frame && open) {
				float z = railZ;
				if (arm) {
					p.rail(null, mid - 0.2f * PX, mid + 0.2f * PX, 12.8f * PX, 23f * PX, z, Math.max(a, b));
					p.rail(null, mid - 1.4f * PX, mid + 1.4f * PX, 17.8f * PX, 18.2f * PX, z, b);
				} else {
					p.rail(null, mid - 0.25f * PX, mid + 0.25f * PX, 12.6f * PX, 23.4f * PX, z, Math.max(a, b)); // spine
					p.rail(null, mid - 3.2f * PX, mid + 3.2f * PX, 21.4f * PX, 21.8f * PX, z, a);
					p.rail(null, mid - 2.8f * PX, mid + 2.8f * PX, 18.8f * PX, 19.2f * PX, z, a);
					p.rail(null, mid - 2.2f * PX, mid + 2.2f * PX, 14.8f * PX, 15.2f * PX, z, b);
				}
			}
			return;
		}
		if (leg || boot) {
			int side = mid > 0f ? 1 : -1; // hinged on the outside of the leg
			float hinge = side > 0 ? x1 : x0;
			int hi = leg ? right ? SentryPlates.R_THIGH : SentryPlates.L_THIGH : right ? SentryPlates.R_BOOT : SentryPlates.L_BOOT;
			int lo = leg ? right ? SentryPlates.R_SHIN : SentryPlates.L_SHIN : hi;
			float a = OPEN[hi], b = OPEN[lo];
			boolean open = a > 0.001f || b > 0.001f;
			p.part(null, -9f, 9f, -9f, 9f, s0, s1, open);
			float split = leg ? 8f * PX : -9f;
			p.part(door(hinge, cut, side, 104f * a, a), -9f, 9f, split, 9f, q0, q1, open);
			if (leg) {
				p.part(door(hinge, cut, side, 92f * b, b), -9f, 9f, -9f, split, q0, q1, open);
			}
			if (frame && open) {
				float z = railZ;
				p.rail(null, mid - 0.2f * PX, mid + 0.2f * PX, (leg ? 4f : 0.8f) * PX, (leg ? 11.4f : 4f) * PX, z, Math.max(a, b));
				if (leg) {
					p.rail(null, mid - 1.3f * PX, mid + 1.3f * PX, 7.8f * PX, 8.2f * PX, z, b);
				}
			}
			return;
		}
		p.part(null, -9f, 9f, -9f, 9f, -9f, 9f, true); // anything else a suit's model carries stays with the shell
	}

	/** The helmet opened from behind: its back in two doors down to the nape, and the nape a plate of its own that folds down (last one home). */
	private static void helmetBack(Pass p, float x0, float x1, float z0, float z1, float doors, float nape, boolean frame) {
		float cut = z1 - 1.6f * PX, mid = (x0 + x1) * 0.5f, y0 = 24f * PX, split = y0 + 2.6f * PX;
		boolean open = doors > 0.001f || nape > 0.001f;
		p.part(null, -9f, 9f, -9f, 9f, -9f, cut, open);
		// hinged on the wall you see, not on the mostly clear layer round it, and back on its seat once it is round: no gap beside the head
		float wall = wallHalfWidth(p.bone(), mid), off = doors * (1f - doors);
		p.part(door(mid - wall, cut, -1, 106f * doors, off), -9f, mid, split, 9f, cut, 9f, open);
		p.part(door(mid + wall, cut, 1, 106f * doors, off), mid, 9f, split, 9f, cut, 9f, open);
		Matrix4f fold = new Matrix4f().translate(0f, y0, cut + 0.35f * PX * Math.min(1f, nape * 4f)).rotateX((float) Math.toRadians(96f * nape))
				.translate(0f, -y0, -cut);
		p.part(fold, -9f, 9f, -9f, split, cut, 9f, open);
		if (frame) {
			p.rail(null, mid - 2.6f * PX, mid - 2.2f * PX, y0 + 1f * PX, y0 + 6f * PX, z0 + 0.8f * PX, doors);
			p.rail(null, mid + 2.2f * PX, mid + 2.6f * PX, y0 + 1f * PX, y0 + 6f * PX, z0 + 0.8f * PX, doors);
		}
	}

	/** Half the width of the helmet's innermost box: its solid wall (the layer round it only carries the raised parts). */
	private static float wallHalfWidth(GeoBone bone, float mid) {
		float least = Float.MAX_VALUE;
		for (GeoCube cube : bone.getCubes()) {
			float half = 0f;
			for (GeoQuad quad : cube.quads()) {
				if (quad != null) {
					for (var v : quad.vertices()) {
						half = Math.max(half, Math.abs(v.position().x() - mid));
					}
				}
			}
			if (half > 3f * PX) { // a horn or a fin is no wall
				least = Math.min(least, half);
			}
		}
		return least == Float.MAX_VALUE ? 4f * PX : least;
	}

	/** A plate hinged at ({@code hingeX}, {@code hingeZ}): it pops a little off its seat, then swings out to that side. */
	private static Matrix4f door(float hingeX, float hingeZ, int side, float deg, float open) {
		float pop = Math.min(1f, open * 4f) * 0.35f * PX;
		return new Matrix4f().translate(hingeX, 0f, back ? hingeZ + pop : hingeZ - pop)
				.rotateY((float) Math.toRadians(side > 0 != back ? -deg : deg))
				.translate(-hingeX, 0f, -hingeZ);
	}

	private record Pass(PoseStack pose, GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour, int lining) {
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
					// the dark inner metal, a hair inside every face: seen from inside, hidden from outside
					for (IronManBraceletClient.Vert w : c) {
						m.transformPosition(w.x() - q.x() * LINING_INSET, w.y() - q.y() * LINING_INSET, w.z() - q.z() * LINING_INSET, v);
						buffer.addVertex(v.x(), v.y(), v.z(), lining, w.u(), w.v(), overlay, light, -normal.x(), -normal.y(), -normal.z());
					}
				}
			}
		}

		void rail(Matrix4f move, float x0, float x1, float y0, float y1, float z, float glow) {
			if (!lit || glow < 0.05f) {
				return;
			}
			Matrix4f m = new Matrix4f(pose.last().pose());
			if (move != null) {
				m.mul(move);
			}
			RAILS.add(new Rail(m, x0, x1, y0, y1, z, glow));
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
