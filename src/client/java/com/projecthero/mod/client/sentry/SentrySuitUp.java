package com.projecthero.mod.client.sentry;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.fpbody.FirstPersonBody;
import com.projecthero.mod.client.saiyan.aura.SaiyanAuraRenderType;
import com.projecthero.mod.sentry.Sentry;
import com.projecthero.mod.sentry.SentryConfig;
import com.projecthero.mod.sentry.SentrySuit;
import com.projecthero.mod.sentry.data.SentryState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.18.11 (user: "for his suitup his body should glow slightly and then energy around him should glow as glowing particles appear around him
 * and fly on him building the suit on the player piece by piece, make this look really good"): the Sentry's suit-up and suit-down.
 *
 * <p>The show, {@link SentryConfig#SUIT_UP_TICKS} ticks: his skin starts to glow from the heart outwards and he lifts off the ground; a
 * soft aura and slow ribbons of light gather; motes of light appear round him and circle; one by one they stream onto the body, each landing
 * on the very spot of the suit that forms there and then (boots, legs, belt, chest, arms, collar: {@link SentrySuitTextures#formOrder}), the new
 * edge white-hot; the cape unrolls in light; a short flash, and he settles. Taking it off is the same light coming apart and drifting away.
 * Merged with the Void: red light and black shadow.
 *
 * <p>Nothing here is a particle or a packet: every mote's path is worked out from its number and the tick the change began, so all viewers see
 * the same show and a far one costs next to nothing ({@link #motes}). Drawn in camera space, so the motes circle in the world while he
 * turns; the body's own frame (part by part) gives each landing spot. In first person the wearer sees his real body
 * ({@code FirstPersonBodySequences}), the arms held up in view ({@link #pose}).
 */
public final class SentrySuitUp extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	/** {x, y, z, w, h, d} of each part in model pixels (body frame): body, right arm, left arm, right leg, left leg. */
	static final float[][] BOXES = { { -4, 0, -2, 8, 12, 4 }, { -8, 0, -2, 4, 12, 4 }, { 4, 0, -2, 4, 12, 4 }, { -4, 12, -2, 4, 12, 4 }, { 0, 12, -2, 4, 12, 4 },
			{ -4, -8, -4, 8, 8, 8 } };
	/** Each part's pivot in the same frame. */
	private static final float[][] PIVOT = { { 0, 0, 0 }, { -5, 2, 0 }, { 5, 2, 0 }, { -1.9f, 12, 0 }, { 1.9f, 12, 0 }, { 0, 0, 0 } };
	/** How many motes in the full show. */
	private static final int MOTES = 190;
	private static final float[][] SEEDS = new float[MOTES][];

	public SentrySuitUp(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	// ---------------------------------------------------------------- the timeline

	static float smooth(float a, float b, float x) {
		float t = Mth.clamp((x - a) / (b - a), 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	/** How much of the suit is on, 0..1 (1: all of it, nothing moving). */
	static float formed(Player player, float partial) {
		float age = SentrySuit.age(player, partial);
		if (age < 0f) {
			return 1f;
		}
		return SentrySuit.suitingUp(player) ? Mth.clamp((age - SentryConfig.SUIT_FORM_START) / SentryConfig.SUIT_FORM_TICKS, 0f, 1f)
				: Mth.clamp(1f - age / (SentryConfig.SUIT_DOWN_TICKS - 10f), 0f, 1f);
	}

	/** How far the cape is unrolled, 0..1. */
	static float cape(Player player, float partial) {
		float age = SentrySuit.age(player, partial);
		if (age < 0f) {
			return 1f;
		}
		return SentrySuit.suitingUp(player) ? smooth(56f, 72f, age) : 1f - smooth(0f, 12f, age);
	}

	/** How bright the cape still burns from being made, 0..1. */
	static float capeHeat(Player player, float partial) {
		float age = SentrySuit.age(player, partial);
		if (age < 0f) {
			return 0f;
		}
		return SentrySuit.suitingUp(player) ? 1f - smooth(64f, 80f, age) : smooth(0f, 8f, age);
	}

	/** How strongly the pose holds him, 0..1 (eased in and out). */
	private static float hold(Player player, float partial) {
		float age = SentrySuit.age(player, partial);
		return age < 0f || !SentrySuit.suitingUp(player) ? 0f : smooth(2f, 22f, age) * (1f - smooth(68f, 80f, age));
	}

	/** Blocks he floats up while it forms (0 in the air, walking or riding). The body only: the wearer keeps walking. */
	public static float lift(Player player, float partial) {
		float w = hold(player, partial);
		if (w <= 0f || !player.onGround() || player.isPassenger()) {
			return 0f;
		}
		float still = 1f - Math.min(1f, player.walkAnimation.speed(partial) * 2.5f);
		float age = SentrySuit.age(player, partial);
		return still * w * (0.32f + 0.03f * Mth.sin(age * 0.14f));
	}

	/** The body while it forms: arms drifting out, palms open, chest and face to the light, legs hanging. First person: the hands up in view. */
	static void pose(Player player, HumanoidModel<?> m, float partial) {
		float w = hold(player, partial);
		if (w <= 0f || player.swinging || player.isVisuallySwimming()) {
			return;
		}
		float age = SentrySuit.age(player, partial);
		float breath = 0.04f * Mth.sin(age * 0.13f);
		float open = smooth(8f, 40f, age);
		boolean own = player == Minecraft.getInstance().player && FirstPersonBody.active();
		if (own) {
			// both arms held out before him, a little further than they reach (so he sees the sleeves close over them), turning over
			float turn = 0.22f * Mth.sin(age * 0.06f);
			m.rightArm.xRot = Mth.lerp(w, m.rightArm.xRot, -1.42f + breath);
			m.leftArm.xRot = Mth.lerp(w, m.leftArm.xRot, -1.42f - breath);
			m.rightArm.z -= 11f * w; // forearms in the lower corners: any nearer and they wall the view in
			m.leftArm.z -= 11f * w;
			m.rightArm.y += 4.2f * w;
			m.leftArm.y += 4.2f * w;
			m.rightArm.yRot = Mth.lerp(w, m.rightArm.yRot, -0.12f);
			m.leftArm.yRot = Mth.lerp(w, m.leftArm.yRot, 0.12f);
			m.rightArm.zRot = Mth.lerp(w, m.rightArm.zRot, turn);
			m.leftArm.zRot = Mth.lerp(w, m.leftArm.zRot, -turn);
		} else {
			m.rightArm.xRot = Mth.lerp(w, m.rightArm.xRot, -0.18f + breath);
			m.leftArm.xRot = Mth.lerp(w, m.leftArm.xRot, -0.18f - breath);
			m.rightArm.yRot = Mth.lerp(w, m.rightArm.yRot, 0.15f);
			m.leftArm.yRot = Mth.lerp(w, m.leftArm.yRot, -0.15f);
			m.rightArm.zRot = Mth.lerp(w, m.rightArm.zRot, 0.3f + 0.38f * open + breath);
			m.leftArm.zRot = Mth.lerp(w, m.leftArm.zRot, -0.3f - 0.38f * open - breath);
			m.head.xRot = Mth.lerp(w * 0.75f, m.head.xRot, -0.32f);
		}
		float still = w * (1f - Math.min(1f, player.walkAnimation.speed(partial) * 2.5f));
		m.rightLeg.xRot = Mth.lerp(still, m.rightLeg.xRot, 0.16f + breath);
		m.leftLeg.xRot = Mth.lerp(still, m.leftLeg.xRot, 0.04f - breath);
		m.rightLeg.zRot = Mth.lerp(still, m.rightLeg.zRot, 0.03f);
		m.leftLeg.zRot = Mth.lerp(still, m.leftLeg.zRot, -0.03f);
		m.hat.copyFrom(m.head);
	}

	/** Every client tick: he turns square to where he looks while it forms (so in first person both his arms are before him). */
	static void tick(Minecraft mc) {
		if (mc.level == null || mc.isPaused()) {
			return;
		}
		for (Player p : mc.level.players()) {
			if ((SentrySuit.suitingUp(p) || com.projecthero.mod.sentry.SentryReform.reforming(p)) && !p.isPassenger()) {
				p.yBodyRot = p.yBodyRotO + Mth.wrapDegrees(p.getYHeadRot() - p.yBodyRotO) * 0.4f;
			}
		}
	}

	// ---------------------------------------------------------------- the motes

	/** {part, face point x y z (model px), order it forms at, orbit angle, radius, height, speed, size, delay} for mote {@code i}; fixed for ever. */
	private static float[] seed(int i) {
		float[] s = SEEDS[i];
		if (s != null) {
			return s;
		}
		java.util.Random r = new java.util.Random(i * 7919L + 31L);
		// spread over the pieces by hand (so the small ones get their share): boots, legs, belt, chest, arms, collar
		float pick = r.nextFloat();
		int part = pick < 0.34f ? 3 + r.nextInt(2) : pick < 0.64f ? 0 : 1 + r.nextInt(2);
		float[] b = BOXES[part];
		float x = b[0] + r.nextFloat() * b[3], y = b[1] + r.nextFloat() * b[4], z = b[2] + r.nextFloat() * b[5];
		switch (r.nextInt(4)) { // on the surface
			case 0 -> z = b[2];
			case 1 -> z = b[2] + b[5];
			case 2 -> x = b[0];
			default -> x = b[0] + b[3];
		}
		s = new float[] { part, x, y, z, SentrySuitTextures.formAt(part, x, y, z), r.nextFloat() * Mth.TWO_PI, 0.75f + r.nextFloat() * 1.05f,
				-0.1f + r.nextFloat() * 2.3f, 0.05f + r.nextFloat() * 0.07f, 0.65f + r.nextFloat() * 0.9f, r.nextFloat() };
		SEEDS[i] = s;
		return s;
	}

	/** How many motes this viewer gets: all of them close up, few from afar. */
	private static int motes(float distance) {
		return distance < 14f ? MOTES : distance < 32f ? MOTES / 2 : distance < 64f ? MOTES / 5 : 0;
	}

	/** Where mote {@code s} circles at {@code age} (camera space), into {@code out}. */
	private static void orbit(float[] s, Vector3f foot, float age, float closing, Vector3f out) {
		float a = s[5] + age * s[8] * (1f + 0.9f * closing);
		float r = s[6] * (1f - 0.55f * closing) + 0.06f * Mth.sin(age * 0.11f + s[10] * 6f);
		out.set(foot.x + Mth.cos(a) * r, foot.y + s[7] + 0.1f * Mth.sin(age * 0.09f + s[10] * 9f), foot.z + Mth.sin(a) * r);
	}

	// ---------------------------------------------------------------- drawing

	private final Matrix4f model = new Matrix4f();
	private static final Matrix4f[] parts = { new Matrix4f(), new Matrix4f(), new Matrix4f(), new Matrix4f(), new Matrix4f(), new Matrix4f() };
	private static final Vector3f camLeft = new Vector3f(), camUp = new Vector3f();

	/** Takes the camera's axes for {@link #sprite}; call before drawing (render thread). */
	static void aim() {
		SentryFxRenderType.ready();
		var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
		camLeft.set(cam.getLeftVector());
		camUp.set(cam.getUpVector());
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partial, float ageInTicks, float netHeadYaw, float headPitch) {
		float age = SentrySuit.age(player, partial);
		if (age < 0f || player.isInvisible()) {
			return;
		}
		model.set(pose.last().pose());
		if (model.getScale(new Vector3f()).x > 2f) {
			return; // the inventory's little figure: no show
		}
		aim();
		boolean up = SentrySuit.suitingUp(player);
		SentryState s = Sentry.peek(player);
		boolean dark = s != null && s.voidForm;
		boolean own = FirstPersonBody.renderingSelf(player);
		PlayerModel<AbstractClientPlayer> m = getParentModel();
		place(pose, m);
		Vector3f foot = model.transformPosition(0f, 1.5f, 0f, new Vector3f());
		Vector3f chest = parts[0].transformPosition(0f, 4f / 16f, 0f, new Vector3f());
		float distance = chest.length();
		boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;

		// twice over: first the colour, laid over what is behind (adding gold to a bright sky only makes white), then the light in it
		VertexConsumer veil = buffers.getBuffer(SentryFxRenderType.DARK);
		if (dark) {
			shadows(veil, age, up, foot, chest, distance, own);
		}
		if (!own) {
			halo(veil, age, up, dark);
		}
		int n = motes(distance);
		draw(veil, true, n, age, up, dark, foot, chest, distance, own);
		draw(buffers.getBuffer(SentryFxRenderType.LIGHT), false, n, age, up, dark, foot, chest, distance, own);
		skinGlow(buffers.getBuffer(SaiyanAuraRenderType.GLOW), age, up, dark, slim, own);
	}

	/** Where each part of the body is right now ({@link #parts}). */
	static void place(PoseStack pose, PlayerModel<?> m) {
		ModelPart[] mp = { m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg, m.head };
		for (int i = 0; i < mp.length; i++) {
			pose.pushPose();
			mp[i].translateAndRotate(pose);
			pose.translate(-PIVOT[i][0] / 16f, -PIVOT[i][1] / 16f, -PIVOT[i][2] / 16f);
			parts[i].set(pose.last().pose());
			pose.popPose();
		}
	}

	/** A spot of part {@code i} (model pixels) where it is right now, after {@link #place}. */
	static void at(int i, float x, float y, float z, Vector3f out) {
		parts[i].transformPosition(x / 16f, y / 16f, z / 16f, out);
	}

	/** The light sinking into him once he has rebuilt out of it (Reform), {@code age} ticks since the body showed. */
	static void afterglow(PoseStack pose, PlayerModel<?> m, MultiBufferSource buffers, AbstractClientPlayer player, float age) {
		aim();
		place(pose, m);
		boolean own = FirstPersonBody.renderingSelf(player);
		if (!own) {
			hug(buffers.getBuffer(SentryFxRenderType.DARK), 0xFFB638, 0.6f * (1f - smooth(2f, 20f, age)));
		}
		skinGlow(buffers.getBuffer(SaiyanAuraRenderType.GLOW), age, false, false, player.getSkin().model() == PlayerSkin.Model.SLIM, own);
	}

	/** A soft edge of light round the body (the Void in the dark, a rebuilding Sentry). */
	static void shine(PoseStack pose, PlayerModel<?> m, VertexConsumer vc, int rgb, float k) {
		aim();
		place(pose, m);
		hug(vc, rgb, k);
	}

	private static void draw(VertexConsumer vc, boolean veil, int motes, float age, boolean up, boolean dark, Vector3f foot, Vector3f chest, float distance, boolean own) {
		SentrySuitUp.veil = veil;
		aura(vc, age, up, dark, foot, chest, distance, own);
		for (int i = 0; i < motes; i++) {
			if (up) {
				gather(vc, seed(i), age, dark, foot);
			} else {
				scatter(vc, seed(i), age, dark, foot);
			}
		}
	}

	/** Which of the two passes is being drawn: the colour laid over, or the light added. */
	private static boolean veil;

	/** Soft light hugging the limbs, so the glow on his skin has no hard edge. */
	private static void halo(VertexConsumer vc, float age, boolean up, boolean dark) {
		float k = up ? smooth(4f, 24f, age) * (1f - smooth(64f, 80f, age)) : 0.7f * (1f - smooth(4f, 22f, age));
		k += up ? 0.8f * spike(age, SentryConfig.SUIT_FLASH_TICK, 3f, 9f) : 0f;
		hug(vc, dark ? 0xC81420 : 0xFFB638, 0.4f * k);
	}

	static void hug(VertexConsumer vc, int rgb, float alpha) {
		Vector3f p = new Vector3f(), away = new Vector3f();
		for (int i = 0; i < BOXES.length; i++) {
			float[] b = BOXES[i];
			int steps = i == 5 ? 1 : 4;
			for (int j = 0; j < steps; j++) {
				parts[i].transformPosition((b[0] + b[3] / 2f) / 16f, (b[1] + b[4] * (j + 0.5f) / steps) / 16f, 0f, p);
				p.add(away.set(p).normalize(0.3f)); // behind the limb: it shows only round its edge
				sprite(vc, p.x, p.y, p.z, i == 5 ? 0.52f : i == 0 ? 0.46f : 0.33f, rgb, alpha);
			}
		}
	}

	/** The light under his skin: spreading from the heart, fading piece by piece once the suit covers it. */
	private static void skinGlow(VertexConsumer vc, float age, boolean up, boolean dark, boolean slim, boolean own) {
		float strength = up ? smooth(0f, 16f, age) * (1f - smooth(62f, 80f, age)) : 0.8f * (1f - smooth(4f, 24f, age));
		float flash = up ? spike(age, SentryConfig.SUIT_FLASH_TICK, 3f, 9f) : spike(age, 2f, 2f, 8f) * 0.6f;
		float reach = up ? 0.15f + 1.9f * smooth(0f, 24f, age) : 3f;
		float formT = up ? (age - SentryConfig.SUIT_FORM_START) / SentryConfig.SUIT_FORM_TICKS : 1f;
		float pulse = 0.88f + 0.12f * Mth.sin(age * 0.45f);
		Vector3f p = new Vector3f();
		if (own) {
			strength *= 0.55f;
			flash *= 0.12f;
		}
		Vector3f normal = new Vector3f();
		for (int i = 0; i < (own ? 3 : BOXES.length); i++) {
			float[] b = BOXES[i];
			float grow = i == 5 ? 0.51f : 0.27f;
			float x0 = b[0] - grow, y0 = b[1] - grow, z0 = b[2] - grow, x1 = b[0] + b[3] + grow, y1 = b[1] + b[4] + grow, z1 = b[2] + b[5] + grow;
			if (slim && i == 1) {
				x0 += 1f;
			} else if (slim && i == 2) {
				x1 -= 1f;
			}
			for (int f = 0; f < 6; f++) {
				// only the sides turned to the camera: the far ones would show past his outline as a hard bright line
				parts[i].transformPosition((f == 2 ? x0 : f == 3 ? x1 : (x0 + x1) / 2f) / 16f, (f == 4 ? y0 : f == 5 ? y1 : (y0 + y1) / 2f) / 16f,
						(f == 0 ? z0 : f == 1 ? z1 : (z0 + z1) / 2f) / 16f, p);
				parts[i].transformDirection(f == 2 ? -1f : f == 3 ? 1f : 0f, f == 4 ? -1f : f == 5 ? 1f : 0f, f == 0 ? -1f : f == 1 ? 1f : 0f, normal);
				if (normal.dot(p) >= 0f) {
					continue;
				}
				float[] us = ACROSS, vs = f < 4 ? ALONG : ACROSS;
				for (int u = 0; u < us.length - 1; u++) {
					for (int v = 0; v < vs.length - 1; v++) {
						for (int c = 0; c < 4; c++) {
							float fu = us[u + (c == 1 || c == 2 ? 1 : 0)], fv = vs[v + (c >= 2 ? 1 : 0)];
							// thin at the very edges, so it never stands round him as a hard line
							float soft = fu == 0f || fu == 1f || fv == 0f || fv == 1f ? 0.12f : 1f;
							float x, y, z;
							switch (f) {
								case 0 -> { x = Mth.lerp(fu, x0, x1); y = Mth.lerp(fv, y0, y1); z = z0; }
								case 1 -> { x = Mth.lerp(fu, x0, x1); y = Mth.lerp(fv, y0, y1); z = z1; }
								case 2 -> { x = x0; y = Mth.lerp(fv, y0, y1); z = Mth.lerp(fu, z0, z1); }
								case 3 -> { x = x1; y = Mth.lerp(fv, y0, y1); z = Mth.lerp(fu, z0, z1); }
								case 4 -> { x = Mth.lerp(fu, x0, x1); y = y0; z = Mth.lerp(fv, z0, z1); }
								default -> { x = Mth.lerp(fu, x0, x1); y = y1; z = Mth.lerp(fv, z0, z1); }
							}
							float dx = x - 0.5f, dy = y - 4f, dz = z;
							float d = Mth.sqrt(dx * dx + dy * dy + dz * dz) / 16f;
							float a = strength * pulse * (1f - smooth(reach * 0.45f, reach, d)) * (0.34f + 0.22f * (1f - smooth(0f, 0.6f, d)));
							if (up && i < 5) {
								// the front running over him: brightest right where the piece is forming
								float at = SentrySuitTextures.formAt(i, x, y, z) - formT;
								a += 0.75f * Math.max(0f, 1f - Math.abs(at) * 14f) * (formT > -0.05f && formT < 1.05f ? 1f : 0f);
								a *= at < 0f ? Math.max(0.35f, 1f + at * 3f) : 1f;
							}
							a += flash * 0.7f;
							parts[i].transformPosition(x / 16f, y / 16f, z / 16f, p);
							float w = Math.min(1f, a) * soft;
							vc.addVertex(p.x, p.y, p.z).setColor(1f, dark ? 0.12f + 0.25f * w : 0.72f + 0.2f * w, dark ? 0.08f + 0.2f * w : 0.26f + 0.45f * w, w * 0.8f);
						}
					}
				}
			}
		}
	}

	/** Where the glow's faces are cut: a narrow band along each edge. */
	private static final float[] ACROSS = { 0f, 0.14f, 0.5f, 0.86f, 1f }, ALONG = { 0f, 0.06f, 0.2f, 0.4f, 0.6f, 0.8f, 0.94f, 1f };

	private static float spike(float age, float at, float rise, float fall) {
		return age < at ? smooth(at - rise, at, age) : 1f - smooth(at, at + fall, age);
	}

	/** The glow in the air behind and round him, the ribbons winding up, and the last flash. */
	private static void aura(VertexConsumer vc, float age, boolean up, boolean dark, Vector3f foot, Vector3f chest, float distance, boolean own) {
		int hot = dark ? 0xFF6048 : 0xFFF0C0;
		int deep = dark ? 0xD01018 : 0xFFA62A;
		float k = up ? smooth(6f, 30f, age) * (1f - smooth(66f, 80f, age)) : 0.55f * (1f - smooth(0f, 22f, age));
		Vector3f behind = new Vector3f(chest).add(new Vector3f(chest).normalize(0.45f)); // pushed away from the camera: a halo, never a veil over him
		if (!own) {
			float breathe = 1f + 0.05f * Mth.sin(age * 0.25f);
			sprite(vc, behind.x, behind.y - 0.2f, behind.z, 1.9f * breathe, deep, (veil ? 0.42f : 0.2f) * k);
			sprite(vc, behind.x, behind.y - 0.1f, behind.z, 1.15f * breathe, veil ? deep : hot, 0.16f * k);
			sprite(vc, behind.x, behind.y - 0.95f, behind.z, 0.9f, deep, 0.2f * k);
		}
		if (up && distance < 40f) {
			// ribbons of light winding up round him, each a soft strip that fades at both ends
			float show = smooth(10f, 26f, age) * (1f - smooth(56f, 72f, age));
			int strands = distance < 16f ? 7 : 4;
			Vector3f a = new Vector3f(), b = new Vector3f();
			for (int i = 0; i < strands && show > 0.01f; i++) {
				float base = i * Mth.TWO_PI / strands + age * (0.1f + 0.012f * (i % 3));
				float rise = ((age * 0.014f + i * 0.37f) % 1f);
				float r = (own ? 0.95f : 0.62f) + 0.2f * (i % 3);
				for (int j = 0; j < 14; j++) {
					ribbonAt(a, foot, base, rise, r, j / 14f);
					ribbonAt(b, foot, base, rise, r, (j + 1) / 14f);
					float m0 = Mth.sin(j / 14f * Mth.PI), m1 = Mth.sin((j + 1) / 14f * Mth.PI);
					float life = Mth.sin(rise * Mth.PI);
					strip(vc, a, b, 0.055f * m0 + 0.004f, 0.055f * m1 + 0.004f, veil || i % 2 == 1 ? deep : hot, (veil ? 0.7f : 0.3f) * show * life * m0, (veil ? 0.7f : 0.3f) * show * life * m1);
				}
			}
		}
		float flash = up ? spike(age, SentryConfig.SUIT_FLASH_TICK, 3f, 8f) : 0f;
		if (flash > 0.01f) {
			float grow = smooth(SentryConfig.SUIT_FLASH_TICK - 3f, SentryConfig.SUIT_FLASH_TICK + 8f, age);
			if (own) {
				sprite(vc, behind.x, behind.y - 0.4f, behind.z, 1.6f + grow, deep, 0.4f * flash);
			} else {
				sprite(vc, behind.x, behind.y, behind.z, 1.4f + 2.4f * grow, deep, (veil ? 0.75f : 0.4f) * flash);
				if (!veil) {
					sprite(vc, behind.x, behind.y, behind.z, 0.7f + 0.9f * grow, 0xFFF0C8, 0.6f * flash);
				}
			}
			// a ring of light running out over the ground
			ring(vc, foot.x, foot.y, foot.z, 0.4f + 2.6f * grow, 0.24f, veil ? deep : hot, 0.55f * flash);
		}
	}

	private static void ribbonAt(Vector3f out, Vector3f foot, float base, float rise, float r, float k) {
		float h = -0.25f + 2.3f * rise + (k - 0.5f) * 0.75f;
		float a = base + k * 2.1f;
		float rr = r * (1f - 0.18f * Mth.sin(h * 1.4f));
		out.set(foot.x + Mth.cos(a) * rr, foot.y + h, foot.z + Mth.sin(a) * rr);
	}

	/** A soft flat ring on the ground. */
	static void ring(VertexConsumer vc, float x, float y, float z, float r, float w, int rgb, float alpha) {
		int n = 28;
		for (int i = 0; i < n; i++) {
			float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
			for (int c4 = 0; c4 < 4; c4++) {
				float a = c4 == 0 || c4 == 3 ? a0 : a1;
				float rr = c4 < 2 ? r - w : r + w;
				put(vc, x + Mth.cos(a) * rr, y + 0.06f, z + Mth.sin(a) * rr, 0.5f, c4 < 2 ? 0f : 1f, rgb, alpha);
			}
		}
	}

	private static final Vector3f at = new Vector3f(), to = new Vector3f(), prev = new Vector3f(), next = new Vector3f();

	/** One mote of the suit-up: appears, circles, streams onto its spot and is gone in a spark as that spot forms. */
	private static void gather(VertexConsumer vc, float[] s, float age, boolean dark, Vector3f foot) {
		float land = SentryConfig.SUIT_FORM_START + s[4] * SentryConfig.SUIT_FORM_TICKS;
		float born = Math.min(land - 15f, 5f + s[10] * 26f);
		if (age < born || age > land + 5f) {
			return;
		}
		parts[(int) s[0]].transformPosition(s[1] / 16f, s[2] / 16f, s[3] / 16f, to);
		int hot = dark ? 0xFF8068 : 0xFFF4D0;
		int halo = dark ? 0xE01820 : 0xFFAE30;
		float size = 0.034f * s[9];
		if (age > land) {
			float k = 1f - (age - land) / 5f;
			sprite(vc, to.x, to.y, to.z, size * 4.2f * (1.5f - 0.5f * k), halo, (veil ? 0.6f : 0.4f) * k);
			if (!veil) {
				sprite(vc, to.x, to.y, to.z, size * 1.8f, 0xFFFFFF, k);
			}
			return;
		}
		path(s, foot, age, land, at);
		float in = smooth(born, born + 7f, age);
		float twinkle = 0.78f + 0.22f * Mth.sin(age * 0.7f + s[10] * 40f);
		float rush = smooth(land - 11f, land, age);
		float a = in * Mth.lerp(rush, twinkle, 1f);
		// the tail behind it: short while it circles, long as it streams in
		prev.set(at);
		int segs = 6;
		float back = 1.1f + 1.4f * rush;
		for (int j = 1; j <= segs; j++) {
			path(s, foot, Math.max(born, age - back * j / segs * 2.2f), land, next);
			float k0 = 1f - (j - 1) / (float) segs, k1 = 1f - j / (float) segs;
			float glow = veil ? 0.85f : 0.4f, wide = veil ? 1.5f : 0.8f;
			strip(vc, prev, next, size * wide * k0 + 0.002f, size * wide * k1 + 0.002f, halo, glow * a * k0, glow * a * k1);
			prev.set(next);
		}
		if (veil) {
			sprite(vc, at.x, at.y, at.z, size * 4.6f, halo, 0.55f * a);
			sprite(vc, at.x, at.y, at.z, size * 2.4f, halo, 0.8f * a);
		} else {
			sprite(vc, at.x, at.y, at.z, size * 3.4f, halo, 0.3f * a);
			sprite(vc, at.x, at.y, at.z, size * 1.5f, hot, a);
		}
	}

	private static final Vector3f swing = new Vector3f();

	/** The mote's place at {@code age}: its circle, pulled ever harder onto {@link #to}. */
	private static void path(float[] s, Vector3f foot, float age, float land, Vector3f out) {
		float k = Mth.clamp((age - (land - 13f)) / 13f, 0f, 1f);
		float pull = k * k * (0.35f + 0.65f * k);
		orbit(s, foot, age, k, swing);
		out.set(swing).lerp(to, pull);
	}

	/** One mote of the suit coming off: lifts from its spot as it goes, drifts out and up, and fades. */
	private static void scatter(VertexConsumer vc, float[] s, float age, boolean dark, Vector3f foot) {
		float leave = (1f - s[4]) * (SentryConfig.SUIT_DOWN_TICKS - 12f);
		float k = (age - leave) / 13f;
		if (k < 0f || k > 1f) {
			return;
		}
		parts[(int) s[0]].transformPosition(s[1] / 16f, s[2] / 16f, s[3] / 16f, to);
		float a = s[5] + k * 1.2f;
		float far = (0.35f + 0.6f * s[10]) * (1f - (1f - k) * (1f - k));
		float x = to.x + (to.x - foot.x) * far * 0.9f + Mth.cos(a) * far * 0.4f, z = to.z + (to.z - foot.z) * far * 0.9f + Mth.sin(a) * far * 0.4f;
		float y = to.y + k * k * (0.25f + 0.55f * s[6]);
		float fade = (1f - k) * (1f - k * 0.3f);
		float size = 0.034f * s[9];
		int halo = dark ? 0xE01820 : 0xFFAE30;
		if (veil) {
			sprite(vc, x, y, z, size * 4.6f, halo, 0.5f * fade);
			sprite(vc, x, y, z, size * 2.4f, halo, 0.7f * fade);
		} else {
			sprite(vc, x, y, z, size * 3.2f, halo, 0.25f * fade);
			sprite(vc, x, y, z, size * 1.6f, dark ? 0xFF8068 : 0xFFF4D0, fade);
		}
	}

	/** Merged: wisps of black shadow boiling up round him, under the red light. */
	private static void shadows(VertexConsumer vc, float age, boolean up, Vector3f foot, Vector3f chest, float distance, boolean own) {
		if (distance > 64f) {
			return;
		}
		float k = up ? smooth(2f, 22f, age) * (1f - smooth(64f, 80f, age)) : 1f - smooth(8f, 28f, age);
		int n = distance < 24f ? 46 : 16;
		for (int i = 0; i < n; i++) {
			float h0 = ((i * 0.618034f) % 1f), h1 = ((i * 0.754877f + 0.3f) % 1f);
			float life = ((age * (0.018f + 0.012f * h1) + h0) % 1f);
			float a = h1 * Mth.TWO_PI + age * 0.045f + life * 1.6f;
			float r = (own ? 0.9f : 0.42f) + 0.5f * h0 + 0.18f * life;
			float size = 0.16f + 0.3f * life;
			sprite(vc, foot.x + Mth.cos(a) * r, foot.y - 0.15f + 2.2f * life, foot.z + Mth.sin(a) * r, size, 0x08040A, 0.62f * k * Mth.sin(life * Mth.PI));
		}
	}

	// ---------------------------------------------------------------- quads (camera space)

	static void put(VertexConsumer vc, float x, float y, float z, float u, float v, int rgb, float alpha) {
		vc.addVertex(x, y, z).setColor((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, (int) (255 * Mth.clamp(alpha, 0f, 1f))).setUv(u, v)
				.setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
	}

	/** A soft round dot facing the camera, {@code r} its half size. */
	static void sprite(VertexConsumer vc, float x, float y, float z, float r, int rgb, float alpha) {
		if (alpha < 0.004f) {
			return;
		}
		float lx = camLeft.x * r, ly = camLeft.y * r, lz = camLeft.z * r, ux = camUp.x * r, uy = camUp.y * r, uz = camUp.z * r;
		put(vc, x - lx - ux, y - ly - uy, z - lz - uz, 0f, 0f, rgb, alpha);
		put(vc, x + lx - ux, y + ly - uy, z + lz - uz, 1f, 0f, rgb, alpha);
		put(vc, x + lx + ux, y + ly + uy, z + lz + uz, 1f, 1f, rgb, alpha);
		put(vc, x - lx + ux, y - ly + uy, z - lz + uz, 0f, 1f, rgb, alpha);
	}

	/** A soft-edged strip from {@code a} to {@code b}, turned to the camera. */
	static void strip(VertexConsumer vc, Vector3f a, Vector3f b, float wa, float wb, int rgb, float alphaA, float alphaB) {
		float dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
		// side = direction x view (the camera is the origin)
		float sx = dy * a.z - dz * a.y, sy = dz * a.x - dx * a.z, sz = dx * a.y - dy * a.x;
		float len = Mth.sqrt(sx * sx + sy * sy + sz * sz);
		if (len < 1.0e-6f || (alphaA < 0.004f && alphaB < 0.004f)) {
			return;
		}
		sx /= len;
		sy /= len;
		sz /= len;
		put(vc, a.x - sx * wa, a.y - sy * wa, a.z - sz * wa, 0f, 0.5f, rgb, alphaA);
		put(vc, a.x + sx * wa, a.y + sy * wa, a.z + sz * wa, 1f, 0.5f, rgb, alphaA);
		put(vc, b.x + sx * wb, b.y + sy * wb, b.z + sz * wb, 1f, 0.5f, rgb, alphaB);
		put(vc, b.x - sx * wb, b.y - sy * wb, b.z - sz * wb, 0f, 0.5f, rgb, alphaB);
	}
}
