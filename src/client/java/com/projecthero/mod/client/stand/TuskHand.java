package com.projecthero.mod.client.stand;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.miraculous.viperion.ViperionRender;
import com.projecthero.mod.client.omnitrix.OmnitrixFxRenderType;
import com.projecthero.mod.stand.Tusk;
import com.projecthero.mod.stand.TuskClips;
import com.projecthero.mod.stand.TuskMoves;
import com.projecthero.mod.stand.data.TuskLook;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Tusk round 3 (user: "give the player an animation for putting up their hand and actually shooting the nails", "have stars be
 * on the players arm whenever tusk is active"): the shooting hand. The right arm comes up and points where he looks (crawling, riding,
 * gliding or standing), straight, a plain player arm (user: "Remove the fingers"), with the loaded nails spinning at the end of the hand;
 * every nail that leaves kicks the whole arm back. Where each nail really is on screen is kept ({@link #tip}), so shots and effects
 * start exactly there. The stars are {@link TuskStars}.
 */
public final class TuskHand extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	/** Where the five nails spin, across the end of the hand (px): the first in the middle. */
	private static final float[] NAILS = { 0f, 0.85f, -0.85f, 1.7f, -1.7f };

	/** One player's hand: how far up it is (eased frame by frame), and the fingertips last drawn (world). */
	private static final class Hand {
		float up, glide, at = Float.NaN;
		final Vec3[] tips = new Vec3[5];
		float tipsAt = -100f;
	}

	private static final Map<Integer, Hand> HANDS = new ConcurrentHashMap<>();

	public TuskHand(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	static void reset() {
		HANDS.clear();
	}

	// ================================================================ the timeline

	static boolean firstPerson(Player p) {
		Minecraft mc = Minecraft.getInstance();
		return p == mc.getCameraEntity() && !TuskWormhole.active() && !TuskFinaleClient.localLocked() && mc.options.getCameraType().isFirstPerson();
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
		if (l.shot() == TuskLook.SHOT_GROUND || l.shot() == TuskLook.SHOT_SELF) {
			return l.shot() == TuskLook.SHOT_SELF ? com.projecthero.mod.stand.TuskTravel.SHOT : TuskMoves.GROUND_CHARGE;
		}
		if (l.shot() == TuskLook.SHOT_STORM) {
			return TuskClips.STORM_UP + i * TuskClips.STORM_GAP;
		}
		if (l.shot() == TuskLook.SHOT_CHARGE) {
			return 1000f; // v0.18.3 Infinite Rotation: it glows until the key comes up
		}
		return l.shot() == TuskLook.SHOT_FOCUS || l.shot() == TuskLook.SHOT_SPIN ? TuskMoves.FOCUS_CHARGE : TuskMoves.RAISE + i * TuskMoves.FINGER_GAP;
	}

	private static float ends(TuskLook l) {
		return l.shot() == TuskLook.SHOT_SLASH ? 9f : firesAt(l, Math.max(0, l.shots() - 1)) + (l.shot() == TuskLook.SHOT_SELF ? 4f : l.shots() > 1 ? 6f : 9f);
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
		boolean raised = age >= (l.shot() == TuskLook.SHOT_STORM ? TuskClips.STORM_UP - 3f : 0f) && age < ends(l) && l.sunkAt() == 0L;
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
		if (age < 0f || l.shot() == TuskLook.SHOT_SLASH || l.shot() == TuskLook.SHOT_GROUND) {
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

	/** The nails in the forearm's frame (px, y to the end of the hand, which is 6 px down). */
	static Vector3f[] nails(boolean slim) {
		Vector3f[] out = new Vector3f[5];
		for (int i = 0; i < 5; i++) {
			out[i] = new Vector3f(NAILS[i] * (slim ? 0.74f : 1f), 6.5f, 0f);
		}
		return out;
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
		TuskStars.draw(pose, buffers, light, p, arm, getParentModel().rightSleeve, slim);
		pose.pushPose();
		pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
		TuskAwakening.arm(pose, buffers, p, arm, getParentModel().leftArm, slim, partial);
		float up = up(p, partial);
		if (up > 0.02f) {
			pose.pushPose();
			pose.last().pose().mul(TuskCrawlPose.forearm(arm));
			pose.last().normal().mul(new Matrix3f(TuskCrawlPose.forearm(arm)));
			Vector3f[] out = nails(slim);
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

	/** The first-person arm ({@code PlayerRenderer.renderHand}): the stars on it. */
	public static void firstPersonStars(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, ModelPart arm, ModelPart sleeve) {
		TuskStars.draw(pose, buffers, light, p, arm, sleeve, ViperionRender.slim(p));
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
		boolean ground = Tusk.look(p).shot() == TuskLook.SHOT_GROUND;
		if (ground) { // pressed to the ground in front of him
			hand.set(0.21f, -0.31f, -0.80f);
			elbow.set(0.56f, -0.20f, -0.20f);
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
		Vector3f[] out = nails(slim);

		TuskLook l = Tusk.look(p);
		float age = age(p, partial), time = clock(p, partial) % 24000f;
		Matrix4f m = new Matrix4f(pose.last().pose());
		Vector3f eyeAt = m.invert(new Matrix4f()).transformPosition(new Vector3f());
		Vec3 eye = new Vec3(eyeAt.x, eyeAt.y, eyeAt.z);
		VertexConsumer vc = buffers.getBuffer(OmnitrixFxRenderType.FLAT);
		boolean heavy = l.shot() == TuskLook.SHOT_FOCUS || l.shot() == TuskLook.SHOT_SPIN || l.shot() == TuskLook.SHOT_CHARGE;
		for (int i = 0; i < 5 && up > 0.4f; i++) {
			boolean loaded = age >= 0f && l.shot() != TuskLook.SHOT_STORM && i < Math.max(1, l.shots()) && age < firesAt(l, i) || slash >= 0f && i < 4;
			if (loaded) {
				TuskFx.spinningNail(vc, m, new Vec3(out[i].x, out[i].y + 0.1, out[i].z), new Vec3(0, 1, 0), eye, heavy ? 1.0f + Math.min(age, 20f) * 0.09f : 0.9f, time, l.act(), 1f);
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
