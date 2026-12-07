package com.projecthero.mod.client.stand;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.miraculous.viperion.ViperionRender;
import com.projecthero.mod.client.mutation.MutationRender;
import com.projecthero.mod.client.omnitrix.OmnitrixFxRenderType;
import com.projecthero.mod.stand.Tusk;
import com.projecthero.mod.stand.TuskMoves;
import com.projecthero.mod.stand.data.TuskLook;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Tusk round 3 (user: "give the player an animation for putting up their hand and actually shooting the nails", "have stars be
 * on the players arm whenever tusk is active"): the shooting hand. The right arm comes up and points where he looks (crawling, riding,
 * gliding or standing), four fingers and a thumb open with a nail spinning on each tip, and every nail that leaves kicks the hand back.
 * Where each fingertip really is on screen is kept ({@link #tip}), so nails and effects start exactly there. Also the stars.
 */
public final class TuskHand extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	/** Across the hand, how far out, and length (px): index to little finger, then the thumb. */
	private static final float[][] FINGERS = { { 1.35f, 0f, 2.3f }, { 0.45f, 0f, 2.6f }, { -0.45f, 0f, 2.4f }, { -1.35f, 0f, 1.9f }, { 2.0f, -1.6f, 1.6f } };

	/** One player's hand: how far up it is (eased frame by frame), and the fingertips last drawn (world). */
	private static final class Hand {
		float up, glide, at = Float.NaN;
		final Vec3[] tips = new Vec3[5];
		float tipsAt = -100f;
	}

	private static final Map<Integer, Hand> HANDS = new ConcurrentHashMap<>();
	private static ModelPart finger;

	public TuskHand(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	static void reset() {
		HANDS.clear();
	}

	// ================================================================ the timeline

	static boolean firstPerson(Player p) {
		Minecraft mc = Minecraft.getInstance();
		return p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
	}

	private static float clock(Player p, float partial) {
		return p.level().getGameTime() % 1_000_000L + partial;
	}

	/** Ticks since the hand started what it is doing (-1: nothing). */
	static float age(Player p, float partial) {
		TuskLook l = Tusk.look(p);
		float a = l.shot() == TuskLook.SHOT_NONE ? -1f : p.level().getGameTime() - l.shotAt() + partial;
		return a >= 0f && a < 60f ? a : -1f;
	}

	/** When nail {@code i} of this shot leaves, in ticks from the press. */
	static float firesAt(TuskLook l, int i) {
		return l.shot() == TuskLook.SHOT_FOCUS || l.shot() == TuskLook.SHOT_SPIN ? TuskMoves.FOCUS_CHARGE : TuskMoves.RAISE + i * TuskMoves.FINGER_GAP;
	}

	private static float ends(TuskLook l) {
		return l.shot() == TuskLook.SHOT_SLASH ? 9f : firesAt(l, Math.max(0, l.shots() - 1)) + (l.shots() > 1 ? 6f : 9f);
	}

	private static Hand hand(Player p, float partial) {
		Hand h = HANDS.computeIfAbsent(p.getId(), k -> new Hand());
		float now = clock(p, partial), dt = Float.isNaN(h.at) ? 0f : now - h.at;
		if (dt < 0f || dt > 20f) {
			h.up = 0f;
			dt = 0f;
		}
		h.at = now;
		float age = age(p, partial);
		TuskLook l = Tusk.look(p);
		boolean raised = age >= 0f && age < ends(l) && l.sunkAt() == 0L;
		h.up = raised ? Math.min(1f, h.up + dt / 2f) : Math.max(0f, h.up - dt / 5f);
		h.glide = l.gliding() ? Math.min(1f, h.glide + dt / 4f) : Math.max(0f, h.glide - dt / 5f);
		return h;
	}

	/** 0-1: the hand is up and aiming. */
	static float up(Player p, float partial) {
		if (Tusk.look(p).act() <= 0) {
			return 0f;
		}
		float x = hand(p, partial).up;
		return x * x * (3f - 2f * x);
	}

	static float gliding(Player p, float partial) {
		if (Tusk.look(p).act() <= 0) {
			return 0f;
		}
		float x = hand(p, partial).glide;
		return x * x * (3f - 2f * x);
	}

	/** The kick of the nails that have just left. */
	static float recoil(Player p, float partial) {
		float age = age(p, partial), k = 0f;
		TuskLook l = Tusk.look(p);
		if (age < 0f || l.shot() == TuskLook.SHOT_SLASH) {
			return 0f;
		}
		for (int i = 0; i < Math.max(1, l.shots()); i++) {
			float a = age - firesAt(l, i);
			if (a >= 0f && a < 5f) {
				k = Math.max(k, Math.min(1f, a * 2f) * (1f - a / 5f) * (firesAt(l, i) == TuskMoves.FOCUS_CHARGE && l.shots() <= 1 && l.shot() != TuskLook.SHOT_NAIL ? 1.8f : 1f));
			}
		}
		return k;
	}

	/** Nail Slash: -1 before, then 0-1 across. */
	static float slash(Player p, float partial) {
		return Tusk.look(p).shot() == TuskLook.SHOT_SLASH ? Mth.clamp(age(p, partial) / 5f, 0f, 1f) : -1f;
	}

	/** Fingertip {@code i} where it was last drawn (world); without a drawn hand, a guess beside the eye. */
	public static Vec3 tip(Player p, int i, float partial) {
		Hand h = HANDS.get(p.getId());
		i = Mth.clamp(i, 0, 4);
		if (h != null && h.tips[i] != null && Math.abs(clock(p, partial) - h.tipsAt) < 1.5f) {
			return h.tips[i];
		}
		Vec3 look = p.getViewVector(partial);
		float r = p.getViewYRot(partial) * Mth.DEG_TO_RAD;
		return p.getEyePosition(partial).add(look.scale(0.7)).add(-Mth.cos(r) * 0.3, -0.15, -Mth.sin(r) * 0.3);
	}

	private static ModelPart finger() {
		if (finger == null) {
			// the skin's own hand: the last rows of the right arm's front
			finger = MutationRender.bake(CubeListBuilder.create().texOffs(44, 28).addBox(-0.42f, 0f, -0.42f, 0.84f, 2f, 0.84f), 64, 64);
		}
		return finger;
	}

	/** A finger's frame on the right arm, in model px: how far across for this arm's width. */
	private static Vector3f knuckle(int i, boolean slim) {
		float[] f = FINGERS[i];
		return new Vector3f(f[0] * (slim ? 0.74f : 1f), 5.9f + f[1], -0.7f);
	}

	private static float spread(int i) {
		return i == 4 ? 0.5f : (1.5f - i) * 0.07f;
	}

	/** Draws the five fingers with {@code pose} in the forearm's frame (px, y to the fingertips); the tips in that frame go to {@code out}. */
	private static void fingers(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float open, boolean slim, Vector3f[] out) {
		VertexConsumer vc = p.isInvisible() ? null : buffers.getBuffer(RenderType.entityCutoutNoCull(p.getSkin().texture()));
		for (int i = 0; i < 5; i++) {
			Vector3f k = knuckle(i, slim);
			float len = FINGERS[i][2] * open, turn = -spread(i);
			out[i] = new Vector3f(k.x - Mth.sin(turn) * len, k.y + Mth.cos(turn) * len, k.z);
			if (vc != null && open > 0.05f) {
				pose.pushPose();
				pose.translate(k.x, k.y, k.z);
				pose.mulPose(com.mojang.math.Axis.ZP.rotation(turn));
				pose.scale(16f, 16f * len / 2f, 16f); // ModelPart draws in blocks
				finger().render(pose, vc, light, OverlayTexture.NO_OVERLAY);
				pose.popPose();
			}
		}
	}

	// ================================================================ third person

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount,
			float partial, float ageInTicks, float netHeadYaw, float headPitch) {
		TuskLook l = Tusk.look(p);
		if (l.act() <= 0) {
			return;
		}
		ModelPart arm = getParentModel().rightArm;
		boolean slim = ViperionRender.slim(p);
		pose.pushPose();
		pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
		if (l.out() && !p.isInvisible()) {
			stars(pose, buffers, light, arm, slim, armour(p.getItemBySlot(EquipmentSlot.CHEST)), true);
		}
		TuskAwakening.arm(pose, buffers, p, getParentModel().leftArm, slim, partial);
		float up = up(p, partial);
		if (up > 0.02f) {
			pose.pushPose();
			pose.last().pose().mul(TuskCrawlPose.forearm(arm));
			pose.last().normal().mul(new Matrix3f(TuskCrawlPose.forearm(arm)));
			Vector3f[] out = new Vector3f[5];
			fingers(pose, buffers, light, p, up, slim, out);
			Hand h = hand(p, partial);
			Vec3 cam = Minecraft.getInstance().getEntityRenderDispatcher().camera.getPosition();
			for (int i = 0; i < 5; i++) {
				Vector3f t = pose.last().pose().transformPosition(out[i], new Vector3f());
				Vec3 w = cam.add(t.x, t.y, t.z);
				if (w.distanceToSqr(p.getPosition(partial)) < 9.0) { // (not the inventory's little figure)
					h.tips[i] = w;
					h.tipsAt = clock(p, partial);
				}
			}
			pose.popPose();
		}
		pose.popPose();
	}

	// ================================================================ the stars

	/** Where they sit: face (0 outer, 1 front, 2 back), along the arm, across, radius, turn. */
	private static final float[][] STARS = { { 0, 0.9f, 0f, 1.75f, 0.1f }, { 0, 5.0f, 0.5f, 1.05f, -0.3f }, { 0, 7.6f, -0.5f, 0.85f, 0.35f }, { 1, 2.2f, 0.1f, 1.15f, 0.3f },
			{ 1, 6.2f, -0.1f, 1.15f, -0.15f }, { 2, 2.2f, 0f, 1.15f, -0.2f }, { 2, 6.2f, 0.1f, 1.15f, 0.25f } };

	/** How far the stars sit off the arm: on the skin layer, or on the armour over it. */
	private static float armour(net.minecraft.world.item.ItemStack chest) {
		return chest.isEmpty() ? 0.32f : 1.14f;
	}

	/** Gold stars with a dark edge round the right arm ({@code pose} in model px), {@code off} px clear of it. */
	static void stars(PoseStack pose, MultiBufferSource buffers, int light, ModelPart arm, boolean slim, float off, boolean jointed) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entitySolid(MutationRender.WHITE));
		Matrix4f upper = TuskCrawlPose.upperArm(arm), fore = jointed ? TuskCrawlPose.forearm(arm) : new Matrix4f(upper).translate(0f, 4f, 0f);
		float half = slim ? 1.5f : 2f;
		for (float[] s : STARS) {
			boolean low = s[1] > 4f;
			Vector3f c, u, n;
			if (s[0] == 0) {
				// armour arms are always the wide ones: a pixel further out on a slim arm
				c = new Vector3f(-half - off - (slim && off > 1f && !low ? 1f : 0f), s[1] - (low ? 4f : 0f), s[2]);
				u = new Vector3f(0, 0, 1);
				n = new Vector3f(-1, 0, 0);
			} else {
				float z = s[0] == 1 ? -1f : 1f;
				c = new Vector3f(s[2], s[1] - (low ? 4f : 0f), z * (2f + off));
				u = new Vector3f(1, 0, 0);
				n = new Vector3f(0, 0, z);
			}
			float r = s[3] * (s[0] == 0 ? 1f : slim ? 0.85f : 1f);
			pose.pushPose();
			pose.last().pose().mul(low ? fore : upper);
			pose.last().normal().mul(new Matrix3f(low ? fore : upper));
			star(vc, pose, c, u, n, r * 1.32f, s[4], light, 0xFF2A1604, 0f);
			star(vc, pose, c, u, n, r, s[4], light, 0xFFFFD23C, 0.05f);
			star(vc, pose, c, u, n, r * 0.45f, s[4], light, 0xFFFFF0A8, 0.1f);
			pose.popPose();
		}
	}

	private static void star(VertexConsumer vc, PoseStack pose, Vector3f c, Vector3f u, Vector3f n, float r, float turn, int light, int argb, float lift) {
		Vector3f w = new Vector3f(0, 1, 0), o = new Vector3f(n).mul(lift).add(c);
		for (int i = 0; i < 5; i++) {
			Vector3f tip = point(o, u, w, r, turn - Mth.HALF_PI + i * Mth.TWO_PI / 5f);
			Vector3f a = point(o, u, w, r * 0.45f, turn - Mth.HALF_PI + (i - 0.5f) * Mth.TWO_PI / 5f), b = point(o, u, w, r * 0.45f, turn - Mth.HALF_PI + (i + 0.5f) * Mth.TWO_PI / 5f);
			for (Vector3f[] q : new Vector3f[][] { { o, a, tip, b }, { o, b, tip, a } }) { // both windings: never culled away
				for (Vector3f v : q) {
					vc.addVertex(pose.last(), v.x, v.y, v.z).setColor(argb).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
							.setNormal(pose.last(), n.x, n.y, n.z);
				}
			}
		}
	}

	private static Vector3f point(Vector3f c, Vector3f u, Vector3f w, float r, float a) {
		return new Vector3f(u).mul(Mth.cos(a) * r).add(new Vector3f(w).mul(Mth.sin(a) * r)).add(c);
	}

	/** The first-person arm ({@code PlayerRenderer.renderHand}): the stars, over the sleeve. */
	public static void firstPersonStars(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, ModelPart arm) {
		if (!Tusk.look(p).out()) {
			return;
		}
		pose.pushPose();
		pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
		stars(pose, buffers, light, arm, ViperionRender.slim(p), 0.32f, false);
		pose.popPose();
	}

	// ================================================================ first person

	/** The right hand is up (the held item is put away meanwhile). */
	public static boolean shooting(Player p, float partial) {
		return up(p, partial) > 0.01f && Tusk.teaAge(p, partial) < 0f;
	}

	/** The arm stretched out from the lower right, pointing at the crosshair, a nail spinning on every fingertip still loaded. */
	public static void firstPersonArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float partial) {
		Minecraft mc = Minecraft.getInstance();
		float up = up(p, partial), kick = recoil(p, partial), slash = slash(p, partial);
		Vector3f hand = new Vector3f(0.27f, -0.235f, -0.80f).add(0f, kick * 0.028f, kick * 0.085f);
		Vector3f elbow = new Vector3f(0.50f, -0.50f, -0.10f);
		if (slash >= 0f) {
			float x = slash * slash * (3f - 2f * slash);
			hand.set(Mth.lerp(x, 0.62f, -0.42f), -0.20f + Mth.sin(x * Mth.PI) * 0.06f, -0.62f - Mth.sin(x * Mth.PI) * 0.22f);
			elbow.set(Mth.lerp(x, 0.62f, 0.25f), -0.62f, -0.05f);
		}
		hand.y -= (1f - up) * 0.7f;
		elbow.y -= (1f - up) * 0.9f;
		Vector3f y = new Vector3f(hand).sub(elbow).normalize();
		Vector3f z = new Vector3f(0f, -1f, 0f).add(0f, kick * 0.1f, 0f);
		z.sub(new Vector3f(y).mul(z.dot(y))).normalize();
		Vector3f x = new Vector3f(y).cross(z).normalize();
		boolean slim = ViperionRender.slim(p);
		PlayerRenderer renderer = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer(p);
		ModelPart arm = renderer.getModel().rightArm;
		float size = 0.60f;
		pose.pushPose();
		pose.translate(hand.x, hand.y, hand.z);
		pose.mulPose(new Matrix4f(new Matrix3f(x, y, z)));
		pose.scale(size, size, size);
		pose.pushPose();
		pose.translate((5f + (slim ? 0.5f : 1f)) / 16f, -(arm.getInitialPose().y + 10f) / 16f, 0f);
		renderer.renderRightHand(pose, buffers, light, p);
		pose.popPose();
		pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
		pose.translate(0f, -6f, 0f); // the forearm's frame: its end (6 px down) at the hand
		Vector3f[] out = new Vector3f[5];
		fingers(pose, buffers, light, p, Math.max(0.4f, up), slim, out);

		TuskLook l = Tusk.look(p);
		float age = age(p, partial), time = clock(p, partial) % 24000f;
		Matrix4f m = new Matrix4f(pose.last().pose());
		Vector3f eyeAt = m.invert(new Matrix4f()).transformPosition(new Vector3f());
		Vec3 eye = new Vec3(eyeAt.x, eyeAt.y, eyeAt.z);
		VertexConsumer vc = buffers.getBuffer(OmnitrixFxRenderType.FLAT);
		boolean heavy = l.shot() == TuskLook.SHOT_FOCUS || l.shot() == TuskLook.SHOT_SPIN;
		for (int i = 0; i < 5 && up > 0.4f; i++) {
			boolean loaded = age >= 0f && i < Math.max(1, l.shots()) && age < firesAt(l, i) || slash >= 0f && i < 4;
			if (loaded) {
				TuskFx.spinningNail(vc, m, new Vec3(out[i].x, out[i].y + 0.1, out[i].z), new Vec3(0, 1, 0), eye, heavy ? 1.0f + age * 0.09f : 0.9f, time, l.act(), 1f);
			}
		}
		// where the tips are on screen, as points in the world (the hand has its own field of view)
		Camera cam = mc.gameRenderer.getMainCamera();
		Vec3 f = new Vec3(cam.getLookVector()), u = new Vec3(cam.getUpVector()), left = new Vec3(cam.getLeftVector());
		double k = TuskFx.tanFov / Math.tan(35.0 * Mth.DEG_TO_RAD);
		Hand h = hand(p, partial);
		for (int i = 0; i < 5; i++) {
			Vector3f t = m.transformPosition(out[i], new Vector3f());
			Vec3 o = new Vec3(t.x, t.y, t.z);
			h.tips[i] = cam.getPosition().add(f.scale(o.dot(f))).add(u.scale(o.dot(u) * k)).add(left.scale(o.dot(left) * k));
		}
		h.tipsAt = clock(p, partial);
		pose.popPose();
	}
}
