package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import com.projecthero.mod.ironman.gantry.SuitFilm;
import com.projecthero.mod.ironman.suit.AttacheFilm;
import com.projecthero.mod.ironman.suit.PortableForm;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: what is not armour in the suitcase suits' film ({@link AttacheFilm}): the case that drops, is stamped upright and opens
 * round his feet, the works behind the chest while he holds it, the struts to the gauntlets, and the silver inner frame
 * ({@link IronManInnerFrame}). The suit's own pieces are the armour itself ({@link SuitFilmPlates}).
 *
 * <p>All of it is drawn in the player layer, in the wearer's frame ({@link #wearer}); he is held still throughout, so the floor stays
 * put. First person, suiting up: until the case lands it is drawn in the world pass, thrown from where your own hand holds it.
 */
final class AttacheFilmProp implements IronManPortableClient.PortableProp {
	/** Block over case size: the case in the wearer's pixels. */
	private static final float CP = Mk3AttacheProp.S, W = Mk3AttacheProp.HALF_W * CP, H = Mk3AttacheProp.H * CP / 2f, T = Mk3AttacheProp.HALF_T * CP / 2f;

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

	private static float ss(float a, float b, float x) {
		return SuitFilm.ss(a, b, x);
	}

	/** The wearer's frame (pixels, x to his right, y up from the floor, z back) in the space of the player's model. */
	private static Matrix4f wearer(Matrix4f root) {
		return new Matrix4f(root).translate(0f, 1.5f, 0f).rotateZ((float) Math.PI).scale(1f / 16f);
	}

	@Override
	public void renderBody(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			PlayerModel<AbstractClientPlayer> model, PortableForm form, float frame) {
		float age = AttachePlates.age(form, frame);
		boolean inside = IronManPortableClient.viewedFromInside(player);
		AttacheFilm.Moment film = new AttacheFilm.Moment(up, age, AttachePlates.own(player));
		Mk3AttacheProp.mk5 = Mk3AttacheProp.mk5For(player);
		try {
			IronManInnerFrame.draw(pose, buffers, light, player, model, frameState(film.s));
			Matrix4f body = wearer(pose.last().pose());
			if (up && film.s < 0f) {
				LANDING.put(player.getId(), new Capture(new Matrix4f(body).mul(caseAt(0f)), renderFrame));
				if (inside) {
					return; // the world pass throws it from your own hand
				}
				float t = SuitFilm.clamp((film.s - AttacheFilm.START - 0.12f) / (-AttacheFilm.START - 0.12f));
				if (t <= 0f) {
					Mk3AttacheProp.heldItem(pose, buffers, light, player, model);
				} else {
					Mk3AttacheProp.drawWhole(pose, buffers, light,
							Mk3AttacheProp.blend(Mk3AttacheProp.handMatrix(pose, model, player), body.mul(caseAt(0f)), t * t));
				}
				return;
			}
			if (film.pick > 0f) {
				float t = ss(0.4f, 0.95f, film.pick);
				if (t >= 1f) {
					Mk3AttacheProp.heldItem(pose, buffers, light, player, model);
				} else {
					Mk3AttacheProp.drawWhole(pose, buffers, light,
							Mk3AttacheProp.blend(body.mul(caseAt(AttacheFilm.CLOSED)), Mk3AttacheProp.handMatrix(pose, model, player), t));
				}
				return;
			}
			if (film.s < AttacheFilm.OPENS) {
				Mk3AttacheProp.drawWhole(pose, buffers, light, body.mul(caseAt(film.s)));
				return;
			}
			for (int side = -1; side <= 1; side += 2) {
				quarter(pose, buffers, light, body, film, side, true);
				quarter(pose, buffers, light, body, film, side, false);
			}
			handle(pose, buffers, light, body, film.s);
			machinery(pose, buffers, light, body, film);
		} finally {
			Mk3AttacheProp.mk5 = false;
		}
	}

	private static IronManInnerFrame.State frameState(float s) {
		return new IronManInnerFrame.State() {
			@Override
			public float out(int part, int row) {
				return AttacheFilm.frameOut(part, row, s);
			}

			@Override
			public float covered(int part, int row) {
				return AttacheFilm.covered(part, row, false, s);
			}

			@Override
			public float backCovered(int part, int row) {
				return AttacheFilm.covered(part, row, part == IronManPlates.BODY, s);
			}

			@Override
			public float reactor() {
				return 0f; // it lights in the chest plate
			}
		};
	}

	// ---------------- the case

	/** The shut case (case pixels) in the wearer's frame: flat on the floor, stamped on its edge, upright. */
	private static Matrix4f caseAt(float s) {
		return stood(s).translate(0f, -H, 0f).scale(CP);
	}

	/** The middle of the case and how far it has been tipped up. */
	private static Matrix4f stood(float s) {
		float up = ss(1f, AttacheFilm.CLOSED, s), dip = 0.25f * ss(0.72f, 0.8f, s) * (1f - ss(0.85f, 1f, s));
		return new Matrix4f().translate(0f, SuitFilm.mix(2f * T - dip, H, up), SuitFilm.mix(-9.6f, -6.8f, up)).rotateX((float) Math.toRadians(90f * (1f - up)));
	}

	/**
	 * A quarter of the opening case. The two front ones swing out, then ride up on the chest and are gone behind it; the two back
	 * ones open round his heels and fold away under the boots.
	 */
	private static void quarter(PoseStack pose, MultiBufferSource buffers, int light, Matrix4f body, AttacheFilm.Moment film, int side, boolean front) {
		float s = film.s, fb = front ? -1f : 1f, open = ss(AttacheFilm.OPENS, 2.15f, s);
		if (s > (front ? 5f : 2.75f)) {
			return;
		}
		Matrix3f turn = new Matrix3f().rotateZ((float) Math.toRadians(side * -18f * open)).rotateY((float) Math.toRadians(side * -fb * 55f * open))
				.rotateX((float) Math.toRadians((front ? 70f : -20f) * open));
		Vector3f hinge = new Vector3f(side * 0.6f, -H, fb * T);
		Vector3f at = turn.transform(new Vector3f(side * W / 2f, 0f, fb * T).sub(hinge)).add(hinge);
		stood(s).transformPosition(at);
		at.add(front ? new Vector3f(side * 1.8f * open, -1.1f * open, -2.6f * open) : new Vector3f(side * 3.4f * open, -2.2f * open, 5.4f * open));
		float size = 1f, thick = 1f;
		if (front) {
			float u = ss(3.15f, 3.6f, s);
			if (u > 0f) {
				at.lerp(film.turn.transform(new Vector3f(side * 2.2f, -2.6f, 1.9f)).add(film.core), u);
				turn = new Quaternionf().setFromNormalized(turn).slerp(new Quaternionf().setFromNormalized(film.turn), u).get(new Matrix3f());
				size = SuitFilm.mix(1f, 0.42f, u) * (1f - ss(4.7f, 5f, s));
				thick = SuitFilm.mix(1f, 0.6f, u);
			}
		} else {
			size = 1f - ss(2.35f, 2.75f, s);
			at.lerp(new Vector3f(side * 2f, 1.5f, 0f), 1f - size);
		}
		if (size < 0.03f) {
			return;
		}
		Matrix4f m = new Matrix4f(body).translate(at).mul(new Matrix4f(turn)).scale(size, size, size * thick);
		Mk3AttacheProp.drawHalf(pose, buffers, light, new Matrix4f(m).scale(CP, CP, CP / 2f).translate(-side * Mk3AttacheProp.HALF_W / 2f, -Mk3AttacheProp.H / 2f, 0f),
				side);
		// what is inside it
		boxes(pose, buffers, m, (p, vc) -> {
			float in = -fb * T;
			IronManInnerFrame.box(p, vc, light, -W / 2f + 0.4f, -H + 0.4f, Math.min(in, in - fb * 0.25f), W / 2f - 0.4f, H - 0.4f, Math.max(in, in - fb * 0.25f), 20, 20,
					28, 32);
		});
	}

	/** The handle draws back into the case as it opens. */
	private static void handle(PoseStack pose, MultiBufferSource buffers, int light, Matrix4f body, float s) {
		float k = 1f - ss(1.45f, 1.75f, s);
		if (k <= 0.02f) {
			return;
		}
		Matrix4f m = new Matrix4f(body).mul(caseAt(s));
		pose.pushPose();
		pose.last().pose().set(m);
		pose.last().normal().set(new Matrix3f(m).normal());
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(Mk3AttacheProp.tex()));
		float top = Mk3AttacheProp.H, y = top - 1.2f + 2.7f * k;
		Mk3AttacheProp.emit(pose.last(), vc, -3.2f, top - 1.2f, -0.6f, -2.2f, y, 0.6f, Mk3AttacheProp.GOLD_DARK, 255, light);
		Mk3AttacheProp.emit(pose.last(), vc, 2.2f, top - 1.2f, -0.6f, 3.2f, y, 0.6f, Mk3AttacheProp.GOLD_DARK, 255, light);
		Mk3AttacheProp.emit(pose.last(), vc, -3.4f, y, -0.7f, 3.4f, y + 1.1f, 0.7f, Mk3AttacheProp.HANDLE, 255, light);
		pose.popPose();
	}

	/** The works behind the chest, and the struts that hold the gauntlets to it. */
	private static void machinery(PoseStack pose, MultiBufferSource buffers, int light, Matrix4f body, AttacheFilm.Moment film) {
		float s = film.s, k = 1f - ss(4.55f, 4.9f, s);
		if (k <= 0.02f) {
			return;
		}
		Matrix4f core = new Matrix4f(body).translate(film.core).mul(new Matrix4f(film.turn));
		boxes(pose, buffers, core, (p, vc) -> IronManInnerFrame.box(p, vc, light, -3.4f * k, -0.4f - 2.7f * k, 1.7f - 0.9f * k, 3.4f * k, -0.4f + 2.7f * k, 1.7f + 0.9f * k, 20,
				20, 28, 28));
		if (s < 2f) {
			return;
		}
		for (int side = -1; side <= 1; side += 2) {
			Vector3f hand = AttacheFilm.gauntlet(side, s, film.own);
			Vector3f a = film.turn.transform(new Vector3f(side * 3f, -1f, 0.8f)).add(film.core), b = film.turn.transform(new Vector3f(side * 2.5f, 2f, 1f)).add(film.core);
			strut(pose, buffers, light, body, a, new Vector3f(hand).lerp(a, 0.12f), 0.45f);
			strut(pose, buffers, light, body, b, new Vector3f(hand).lerp(a, 0.2f), 0.25f);
		}
	}

	private static void strut(PoseStack pose, MultiBufferSource buffers, int light, Matrix4f body, Vector3f a, Vector3f b, float half) {
		Vector3f d = new Vector3f(b).sub(a);
		float l = d.length();
		if (l < 0.2f) {
			return;
		}
		Matrix4f m = new Matrix4f(body).translate(a).rotate(new Quaternionf().rotationTo(new Vector3f(0f, 1f, 0f), d.div(l)));
		boxes(pose, buffers, m, (p, vc) -> IronManInnerFrame.box(p, vc, light, -half, 0f, -half, half, l, half, 44, 20, 46, 32));
	}

	private static void boxes(PoseStack pose, MultiBufferSource buffers, Matrix4f m, java.util.function.BiConsumer<PoseStack.Pose, VertexConsumer> draw) {
		pose.pushPose();
		pose.last().pose().set(m);
		pose.last().normal().set(new Matrix3f(m).normal());
		draw.accept(pose.last(), IronManInnerFrame.steel(buffers));
		pose.popPose();
	}

	// ---------------- the world pass: your own case, thrown from the first-person hand

	@Override
	public void renderWorld(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			PortableForm form, float frame, IronManPortableClient.Anchor anchor) {
		float s = AttacheFilm.film(up, AttachePlates.age(form, frame));
		if (!up || s >= 0f || !IronManPortableClient.viewedFromInside(player)) {
			return;
		}
		Matrix4f hand = new Matrix4f(IronManPortableClient.firstPersonHand(anchor)).rotateY((float) Math.toRadians(-20))
				.scale(CP / 16f * 0.62f).translate(0f, -Mk3AttacheProp.H * 0.85f, 0f);
		Matrix4f land;
		Capture c = LANDING.get(player.getId());
		if (c != null && c.frame() == renderFrame) {
			// the body pass's own landing spot this frame (the first-person body is drawn a little set back), in the anchor's frame
			Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
			Matrix4f here = new Matrix4f().translate((float) (anchor.pos().x - cam.x), (float) (anchor.pos().y - cam.y),
					(float) (anchor.pos().z - cam.z)).rotateY((float) Math.toRadians(-anchor.yaw()));
			land = here.invert().mul(c.matrix());
		} else {
			land = wearer(new Matrix4f().translate(0f, 1.501f, 0f).rotateX((float) Math.PI)).mul(caseAt(0f));
		}
		float t = SuitFilm.clamp((s - AttacheFilm.START - 0.12f) / (-AttacheFilm.START - 0.12f));
		Mk3AttacheProp.mk5 = Mk3AttacheProp.mk5For(player);
		try {
			Mk3AttacheProp.drawWhole(pose, buffers, light, new Matrix4f(pose.last().pose()).mul(Mk3AttacheProp.blend(hand, land, t * t)));
		} finally {
			Mk3AttacheProp.mk5 = false;
		}
	}
}
