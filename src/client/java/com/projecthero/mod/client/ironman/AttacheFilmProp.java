package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import com.projecthero.mod.ironman.suit.AttacheFilm;
import com.projecthero.mod.ironman.suit.PortableForm;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: the suitcase "made better according to the video"): what is not armour in the attache's suit-up and suit-down,
 * on the {@link AttacheFilm} timetable -- the case dropping flat and flipping open, the chest unit he pulls up by its two
 * handles, the case's halves riding up behind him to become the shoulders, and the silver inner frame
 * ({@link IronManInnerFrame}). The coloured plates are the armour itself ({@link AttachePlates}).
 *
 * <p>All of it is drawn in the player layer, in player-model space (blocks, y down, -z forward, the floor at {@link #FLOOR}); he
 * is held still throughout, so the floor stays put. First person, suiting up: until the case lands it is drawn in the world pass,
 * thrown from where your own hand holds it.
 */
final class AttacheFilmProp implements IronManPortableClient.PortableProp {
	private static final float FLOOR = 1.5f, PX = 1f / 16f;
	private static final float CS = Mk3AttacheProp.S / 16f;
	/** Where the case lies when it opens: this far in front of him (its middle). */
	private static final float AHEAD = -0.62f;

	private record Capture(Matrix4f matrix, long frame) {
	}

	private static final Map<Integer, Capture> LANDING = new HashMap<>();
	private static long renderFrame;
	private static boolean hooked;

	private final boolean up;

	AttacheFilmProp(boolean up) {
		this.up = up;
		if (!hooked) {
			hooked = true;
			WorldRenderEvents.START.register(context -> {
				renderFrame++;
				if (LANDING.size() > 64) {
					LANDING.clear();
				}
			});
		}
	}

	private static float ramp(float age, float from, float to) {
		return Mk3AttacheProp.smooth((age - from) / (to - from));
	}

	@Override
	public void renderBody(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			PlayerModel<AbstractClientPlayer> model, PortableForm form, float frame) {
		float age = AttachePlates.age(form, frame);
		Mk3AttacheProp.mk5 = Mk3AttacheProp.mk5For(player);
		try {
			IronManInnerFrame.draw(pose, buffers, light, player, model, frameState(age));
			Matrix4f root = new Matrix4f(pose.last().pose());
			boolean inside = IronManPortableClient.viewedFromInside(player);
			if (up) {
				LANDING.put(player.getId(), new Capture(new Matrix4f(root).mul(flat(AHEAD)), renderFrame));
				if (age < AttacheFilm.UP_LAND && inside) {
					return; // the world pass throws it from your own hand
				}
				caseUp(pose, buffers, light, player, model, root, age);
			} else {
				caseDown(pose, buffers, light, player, model, root, age);
			}
		} finally {
			Mk3AttacheProp.mk5 = false;
		}
	}

	private IronManInnerFrame.State frameState(float age) {
		return new IronManInnerFrame.State() {
			@Override
			public float out(int part, int row) {
				return AttacheFilm.frameOut(up, part, row, age);
			}

			@Override
			public float covered(int part, int row) {
				boolean leg = part == IronManPlates.R_LEG || part == IronManPlates.L_LEG;
				if (leg && row == 2) { // the shin's end is inside the boot
					int boot = part == IronManPlates.R_LEG ? IronManPlates.R_BOOT : IronManPlates.L_BOOT;
					return cover(boot, 0);
				}
				return cover(part, row);
			}

			private float cover(int part, int row) {
				// the last of the band's faces to shut / the first to open is its back
				if (up) {
					float a = AttacheFilm.shutAt(part, row, 0f), b = AttacheFilm.shutAt(part, row, 2f) + AttacheFilm.PLATE;
					return Mth.clamp((age - a) / (b - a), 0f, 1f);
				}
				float a = AttacheFilm.openAt(part, row, 2f), b = AttacheFilm.openAt(part, row, 0f) + AttacheFilm.PLATE;
				return 1f - Mth.clamp((age - a) / (b - a), 0f, 1f);
			}

			@Override
			public float reactor() {
				return AttacheFilm.reactor(up, age);
			}
		};
	}

	// ---------------- the case

	private static void caseUp(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			PlayerModel<AbstractClientPlayer> model, Matrix4f root, float age) {
		if (age <= AttacheFilm.UP_TOSS) {
			Mk3AttacheProp.heldItem(pose, buffers, light, player, model);
			return;
		}
		if (age < AttacheFilm.UP_LAND) {
			float t = (age - AttacheFilm.UP_TOSS) / (AttacheFilm.UP_LAND - AttacheFilm.UP_TOSS);
			Matrix4f hand = Mk3AttacheProp.handMatrix(pose, model, player);
			Mk3AttacheProp.drawWhole(pose, buffers, light, Mk3AttacheProp.blend(hand, new Matrix4f(root).mul(flat(AHEAD)), t * t));
			return;
		}
		float open = ramp(age, AttacheFilm.UP_LAND + 1, AttacheFilm.UP_OPEN);
		if (open <= 0f) {
			Mk3AttacheProp.drawWhole(pose, buffers, light, new Matrix4f(root).mul(flat(AHEAD)));
			return;
		}
		// the halves flip open, slide back to either side of his feet, then swing up behind him onto the shoulders
		float z = Mth.lerp(ramp(age, AttacheFilm.UP_OPEN, AttacheFilm.UP_BOOT_L), AHEAD, 0.02f);
		halves(pose, buffers, light, root, model, open, z, ramp(age, AttacheFilm.UP_CLAMP - 3, AttacheFilm.UP_CLAMP + 6),
				ramp(age, AttacheFilm.UP_CLAMP + 6, AttacheFilm.UP_CLAMP + 11));
		// the chest unit
		if (age < AttacheFilm.UP_CLAMP + 8) {
			unit(pose, buffers, light, root, model, ramp(age, AttacheFilm.UP_LIFT, AttacheFilm.UP_CLAMP),
					ramp(age, AttacheFilm.UP_LIFT - 1, AttacheFilm.UP_LIFT + 2), ramp(age, AttacheFilm.UP_CLAMP - 3, AttacheFilm.UP_CLAMP),
					ramp(age, AttacheFilm.UP_CLAMP - 5, AttacheFilm.UP_CLAMP + 1), ramp(age, AttacheFilm.UP_CLAMP + 1, AttacheFilm.UP_CLAMP + 8));
		}
	}

	private static void caseDown(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			PlayerModel<AbstractClientPlayer> model, Matrix4f root, float age) {
		if (age >= AttacheFilm.DOWN_TOTAL - 1.5f) {
			Mk3AttacheProp.heldItem(pose, buffers, light, player, model);
			return;
		}
		if (age >= AttacheFilm.DOWN_SHUT) {
			float t = ramp(age, AttacheFilm.DOWN_PICK, AttacheFilm.DOWN_TOTAL - 2);
			Matrix4f hand = Mk3AttacheProp.handMatrix(pose, model, player);
			Mk3AttacheProp.drawWhole(pose, buffers, light, Mk3AttacheProp.blend(new Matrix4f(root).mul(flat(AHEAD)), hand, t));
			return;
		}
		if (age >= AttacheFilm.DOWN_SHOULDERS) {
			// out of the shoulders, down behind him to the floor, forward, and shut over the chest unit
			float z = Mth.lerp(ramp(age, AttacheFilm.DOWN_STEP + 3, AttacheFilm.DOWN_CLOSE + 1), 0.02f, AHEAD);
			halves(pose, buffers, light, root, model, 1f - ramp(age, AttacheFilm.DOWN_CLOSE, AttacheFilm.DOWN_SHUT), z,
					1f - ramp(age, AttacheFilm.DOWN_PULL - 1, AttacheFilm.DOWN_FLOOR), 1f - ramp(age, AttacheFilm.DOWN_SHOULDERS, AttacheFilm.DOWN_SHOULDERS + 5));
			unit(pose, buffers, light, root, model, 1f - ramp(age, AttacheFilm.DOWN_PULL, AttacheFilm.DOWN_FLOOR),
					1f - ramp(age, AttacheFilm.DOWN_FLOOR - 2, AttacheFilm.DOWN_FLOOR + 0.5f), 1f - ramp(age, AttacheFilm.DOWN_PULL - 1, AttacheFilm.DOWN_PULL + 2),
					1f - ramp(age, AttacheFilm.DOWN_FLOOR - 3, AttacheFilm.DOWN_FLOOR + 3), 1f - ramp(age, AttacheFilm.DOWN_SHOULDERS, AttacheFilm.DOWN_PULL - 2));
		}
	}

	/** The case frame (case pixels, origin at its bottom centre) lying flat on the floor, its handle toward him, its middle at {@code z}. */
	private static Matrix4f flat(float z) {
		Matrix4f m = new Matrix4f().translate(0f, FLOOR - Mk3AttacheProp.HALF_T * CS, z - Mk3AttacheProp.H * 0.5f * CS);
		// case x -> his right, case y (the handle) -> toward him, case -z (the emblem) -> up
		return m.mul(new Matrix4f(new Matrix3f(new Vector3f(-1f, 0f, 0f), new Vector3f(0f, 0f, 1f), new Vector3f(0f, 1f, 0f)))).scale(CS);
	}

	/**
	 * Both halves: flipped open by {@code open} with the case's middle at {@code z}, {@code ride} of the way up behind him to
	 * beside the head, then {@code fold}ed down into the shoulders and gone.
	 */
	private static void halves(PoseStack pose, MultiBufferSource buffers, int light, Matrix4f root, PlayerModel<?> model, float open,
			float z, float ride, float fold) {
		if (fold >= 0.99f) {
			return;
		}
		float hw = Mk3AttacheProp.HALF_W, h = Mk3AttacheProp.H;
		for (int s = -1; s <= 1; s += 2) {
			Matrix4f floor = new Matrix4f(root).mul(flat(z)).translate(s * (hw + 0.9f * open), 0f, 0f)
					.rotateY((float) Math.toRadians(-s * 180f * open)).translate(-s * hw, 0f, 0f);
			if (ride <= 0f) {
				Mk3AttacheProp.drawHalf(pose, buffers, light, floor, s);
				continue;
			}
			// beside the head, on edge, its bottom on the shoulder; hinged there it falls outward onto the arm
			float side = -s;
			pose.pushPose();
			model.body.translateAndRotate(pose);
			Matrix4f body = new Matrix4f(pose.last().pose());
			pose.popPose();
			float size = CS * 0.72f * (1f - 0.55f * fold);
			Matrix4f shoulder = body.translate(side * 5.2f * PX, 0f, 0f).rotateZ((float) Math.toRadians(side * 88f * fold))
					.rotateZ((float) Math.PI).rotateY((float) Math.toRadians(s * 90f)).scale(size, size, size * (1f - 0.8f * fold))
					.translate(-s * hw * 0.5f, 0f, 0f);
			Matrix4f m = ride >= 1f ? shoulder : Mk3AttacheProp.blend(floor, shoulder, ride);
			if (ride < 1f) {
				// round behind his back, not through him
				float round = (float) Math.sin(Math.PI * ride);
				Vector3f off = new Matrix3f(root).transform(new Vector3f(side * 0.22f * round, 0f, 0.34f * round));
				m = new Matrix4f().translate(off).mul(m);
			}
			Mk3AttacheProp.drawHalf(pose, buffers, light, m, s);
		}
	}

	/**
	 * The chest unit: folded flat on the floor between the halves, turned upright by {@code turn} on its way to the chest, in his
	 * hands by {@code held}, on the chest by {@code on}, unfolded to its full width by {@code wide}, and sunk into the inner frame
	 * by {@code sunk}.
	 */
	private static void unit(PoseStack pose, MultiBufferSource buffers, int light, Matrix4f root, PlayerModel<?> model, float turn, float held,
			float on, float wide, float sunk) {
		if (sunk >= 0.99f) {
			return;
		}
		// on the floor its front faces up and its top edge is toward him; on the chest its front faces forward
		Matrix4f floor = new Matrix4f(root).translate(0f, FLOOR - 1.7f * PX, AHEAD)
				.mul(new Matrix4f(new Matrix3f(new Vector3f(1f, 0f, 0f), new Vector3f(0f, 0f, 1f), new Vector3f(0f, -1f, 0f)))).scale(PX);
		pose.pushPose();
		model.body.translateAndRotate(pose);
		Matrix4f chest = new Matrix4f(pose.last().pose()).translate(0f, 4.4f * PX, -(2.9f - 0.8f * sunk) * PX).rotateX((float) Math.PI).scale(PX);
		pose.popPose();
		Matrix4f m = Mk3AttacheProp.blend(floor, chest, turn);
		if (held > 0f && on < 1f) {
			// between his hands
			Vector3f grip = hand(pose, model.rightArm, -1f).add(hand(pose, model.leftArm, 1f)).mul(0.5f);
			Vector3f at = m.getTranslation(new Vector3f());
			Vector3f carried = new Vector3f(at).lerp(grip, held);
			carried.lerp(chest.getTranslation(new Vector3f()), on);
			m.setTranslation(carried);
		} else if (on >= 1f) {
			m = chest;
		}
		pose.pushPose();
		pose.last().pose().set(m);
		pose.last().normal().set(new Matrix3f(m).normal());
		PoseStack.Pose p = pose.last();
		float w = Mth.lerp(wide, 2.3f, 4.1f), h = Mth.lerp(wide, 2.6f, 4.2f), d = Mth.lerp(wide, 1.7f, 0.9f) * (1f - 0.8f * sunk);
		VertexConsumer steel = IronManInnerFrame.steel(buffers);
		IronManInnerFrame.box(p, steel, light, -w, -h, -d, w, h, d * 0.7f, 20, 20, 28, 28);
		VertexConsumer plate = buffers.getBuffer(RenderType.entityCutoutNoCull(Mk3AttacheProp.tex()));
		// the red collar bones and belly plate, folded over the steel
		for (int s = -1; s <= 1; s += 2) {
			float a = s * w, b = s * w * 0.42f;
			Mk3AttacheProp.emit(p, plate, Math.min(a, b), h * 0.35f, d * 0.7f, Math.max(a, b), h, d + 0.35f, Mk3AttacheProp.PLATE_RED, 255, light);
			Mk3AttacheProp.emit(p, plate, Math.min(a, b), -h, d * 0.7f, Math.max(a, b), -h * 0.4f, d + 0.25f, Mk3AttacheProp.PLATE_GOLD, 255, light);
			// the handles he takes it by, folding away once it is on
			float up = 1f - Mth.clamp(sunk * 3f, 0f, 1f);
			if (up > 0.02f) {
				float x = s * w * 0.72f, zt = d + 0.4f + 1.5f * up;
				Mk3AttacheProp.emit(p, plate, x - 0.35f, -1.5f, d, x + 0.35f, -1.0f, zt, Mk3AttacheProp.GOLD_DARK, 255, light);
				Mk3AttacheProp.emit(p, plate, x - 0.35f, 1.0f, d, x + 0.35f, 1.5f, zt, Mk3AttacheProp.GOLD_DARK, 255, light);
				Mk3AttacheProp.emit(p, plate, x - 0.45f, -1.7f, zt, x + 0.45f, 1.7f, zt + 0.7f, Mk3AttacheProp.HANDLE, 255, light);
			}
		}
		Mk3AttacheProp.emit(p, plate, -0.95f, -0.2f, d * 0.7f, 0.95f, 1.7f, d + 0.15f, Mk3AttacheProp.ARC, 255, LightTexture.FULL_BRIGHT);
		pose.popPose();
	}

	/** Where a hand is, in the same space as {@code pose}'s matrix maps to. */
	private static Vector3f hand(PoseStack pose, net.minecraft.client.model.geom.ModelPart arm, float x) {
		pose.pushPose();
		arm.translateAndRotate(pose);
		Vector3f at = pose.last().pose().transformPosition(new Vector3f(x * PX, 10.5f * PX, -0.5f * PX));
		pose.popPose();
		return at;
	}

	// ---------------- the world pass: your own case, thrown from the first-person hand

	@Override
	public void renderWorld(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			PortableForm form, float frame, IronManPortableClient.Anchor anchor) {
		float age = AttachePlates.age(form, frame);
		if (!up || age >= AttacheFilm.UP_LAND || !IronManPortableClient.viewedFromInside(player)) {
			return;
		}
		Matrix4f hand = new Matrix4f(IronManPortableClient.firstPersonHand(anchor)).rotateY((float) Math.toRadians(-20))
				.scale(CS * 0.62f).translate(0f, -Mk3AttacheProp.H * 0.85f, 0f);
		Matrix4f land;
		Capture c = LANDING.get(player.getId());
		if (c != null && c.frame() == renderFrame) {
			// the body pass's own landing spot this frame (the first-person body is drawn a little set back), in the anchor's frame
			Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
			Matrix4f here = new Matrix4f().translate((float) (anchor.pos().x - cam.x), (float) (anchor.pos().y - cam.y),
					(float) (anchor.pos().z - cam.z)).rotateY((float) Math.toRadians(-anchor.yaw()));
			land = here.invert().mul(c.matrix());
		} else {
			land = new Matrix4f().translate(0f, 1.501f, 0f).rotateX((float) Math.PI).mul(flat(AHEAD));
		}
		float t = Mth.clamp((age - AttacheFilm.UP_TOSS) / (AttacheFilm.UP_LAND - AttacheFilm.UP_TOSS), 0f, 1f);
		Mk3AttacheProp.mk5 = Mk3AttacheProp.mk5For(player);
		try {
			Mk3AttacheProp.drawWhole(pose, buffers, light, new Matrix4f(pose.last().pose()).mul(Mk3AttacheProp.blend(hand, land, t * t)));
		} finally {
			Mk3AttacheProp.mk5 = false;
		}
	}
}
