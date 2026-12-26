package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryFlyOn;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: a suit flying on to somebody who goes on as they were ({@link SentryFlyOn}), as it is seen. While it draws level it is drawn by
 * its own renderer, from its wearer's place in this very frame. From the moment it glides on it is drawn with the wearer, straight after
 * their body: it eases into their own turn, lean and limbs, and once it is on, every plate sits on the limb it closes over, running,
 * crouching, swimming or gliding. In their own first-person view nobody is drawn, so there the limbs are worked out here.
 */
public final class SentryFlyOnClient {
	/** Wearer's entity id -> the suit, rebuilt every client tick. */
	private static final Map<Integer, IronManSentryEntity> SUITS = new HashMap<>();
	/** Where the wearer being drawn stands, before any turn of theirs. */
	private static final Matrix4f BASE = new Matrix4f();
	private static final Matrix3f BASE_NORMAL = new Matrix3f();
	private static int baseOf = -1;

	private static final int JOINTS = 6;
	/** The wearer's joints (x, y, z, then turns) for the suit being drawn, and how much of them it takes. */
	private static final float[][] LIMBS = new float[JOINTS][6];
	private static float limbs;

	private SentryFlyOnClient() {
	}

	static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerRenderer player) {
				helper.register(new Layer(player));
			}
		});
	}

	static void clear() {
		SUITS.clear();
	}

	static void note(IronManSentryEntity s) {
		if (s.flyOn() != null) {
			SUITS.put(s.stepperId(), s);
		}
	}

	/** The suit flying on to, closing round or slipping off {@code player} right now, or null. */
	public static IronManSentryEntity suit(Player player) {
		IronManSentryEntity s = SUITS.isEmpty() ? null : SUITS.get(player.getId());
		return s != null && !s.isRemoved() && s.stepperId() == player.getId() && s.flyOn() != null ? s : null;
	}

	/** The suit that was closing round {@code e} at the last client tick, whatever it is doing by now. */
	static IronManSentryEntity closed(Entity e) {
		return SUITS.isEmpty() ? null : SUITS.get(e.getId());
	}

	/** 0 = not on them yet .. 1 = round them. */
	static float on(IronManSentryEntity s, float partialTick) {
		SentryFlyOn f = s.flyOn();
		return f == null ? 0f : f.on(partialTick);
	}

	private static boolean ownEyes(Entity who) {
		Minecraft mc = Minecraft.getInstance();
		return who == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
	}

	/** Is it drawn with its wearer in this frame, not by itself? */
	static boolean withWearer(IronManSentryEntity s, float partialTick) {
		return on(s, partialTick) > 0f && s.level().getEntity(s.stepperId()) instanceof Player who && !who.isInvisible() && !ownEyes(who);
	}

	/** Before the wearer's own turns are put on ({@code IronManFlyOnMixin}). */
	public static void base(AbstractClientPlayer player, PoseStack pose) {
		if (suit(player) != null) {
			BASE.set(pose.last().pose());
			BASE_NORMAL.set(pose.last().normal());
			baseOf = player.getId();
		}
	}

	/** By itself: from its own place to where it is, seen from its wearer now. False when it isn't on its way on to anybody. */
	static boolean place(IronManSentryEntity s, float partialTick, PoseStack pose) {
		SentryFlyOn f = s.flyOn();
		if (f == null || !(s.level().getEntity(s.stepperId()) instanceof Player who)) {
			return false;
		}
		Vec3 to = who.getPosition(partialTick).subtract(s.getPosition(partialTick)).add(f.offset(partialTick));
		pose.translate(to.x, to.y, to.z);
		float g = f.on(partialTick);
		float look = ownEyes(who) ? who.getViewYRot(partialTick) : Mth.rotLerp(partialTick, who.yBodyRotO, who.yBodyRot);
		pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(g, f.yaw(partialTick), look)));
		guess(who, partialTick);
		limbs = g;
		return true;
	}

	static void placed() {
		limbs = 0f;
	}

	/** {@code SentryFrontPlates}: the stand's joints for the piece about to be drawn, eased into the wearer's. */
	static void joints(HumanoidModel<?> model) {
		if (limbs <= 0f) {
			return;
		}
		ModelPart[] parts = parts(model);
		for (int i = 0; i < JOINTS; i++) {
			ModelPart p = parts[i];
			float[] to = LIMBS[i];
			p.x = Mth.lerp(limbs, p.x, to[0]);
			p.y = Mth.lerp(limbs, p.y, to[1]);
			p.z = Mth.lerp(limbs, p.z, to[2]);
			p.xRot = Mth.lerp(limbs, p.xRot, to[3]);
			p.yRot = Mth.lerp(limbs, p.yRot, to[4]);
			p.zRot = Mth.lerp(limbs, p.zRot, to[5]);
		}
		model.hat.copyFrom(model.head);
	}

	private static ModelPart[] parts(HumanoidModel<?> m) {
		return new ModelPart[] { m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg };
	}

	private static void limb(int i, float x, float y, float z, float xRot, float yRot, float zRot) {
		float[] l = LIMBS[i];
		l[0] = x;
		l[1] = y;
		l[2] = z;
		l[3] = xRot;
		l[4] = yRot;
		l[5] = zRot;
	}

	/** The wearer's limbs when nobody draws them: the walk and the crouch, as the game does them. */
	private static void guess(Player who, float partialTick) {
		float at = who.walkAnimation.position(partialTick), much = who.isPassenger() ? 0f : Math.min(1f, who.walkAnimation.speed(partialTick));
		boolean low = who.isCrouching();
		float swing = Mth.cos(at * 0.6662f) * much, lean = low ? 0.4f : 0f, y = low ? 5.2f : 2f;
		limb(0, 0f, low ? 4.2f : 0f, 0f, who.getViewXRot(partialTick) * Mth.DEG_TO_RAD, 0f, 0f);
		limb(1, 0f, low ? 3.2f : 0f, 0f, low ? 0.5f : 0f, 0f, 0f);
		limb(2, -5f, y, 0f, -swing + lean, 0f, 0.05f);
		limb(3, 5f, y, 0f, swing + lean, 0f, -0.05f);
		float z = low ? 4f : 0f, legs = low ? 12.2f : 12f;
		limb(4, -1.9f, legs, z, who.isPassenger() ? -1.41f : swing * 1.4f, who.isPassenger() ? 0.31f : 0f, 0f);
		limb(5, 1.9f, legs, z, who.isPassenger() ? -1.41f : -swing * 1.4f, who.isPassenger() ? -0.31f : 0f, 0f);
	}

	/** Straight after the wearer's body, in their own frame. */
	private static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
		private Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float swing, float swingAmount,
				float partialTick, float age, float yaw, float pitch) {
			IronManSentryEntity s = suit(player);
			if (s == null || baseOf != player.getId() || !withWearer(s, partialTick) || IronManSentryClient.wornAlready(s)) {
				return;
			}
			SentryFlyOn f = s.flyOn();
			float g = f.on(partialTick);
			ModelPart[] parts = parts(getParentModel());
			for (int i = 0; i < JOINTS; i++) {
				ModelPart p = parts[i];
				limb(i, p.x, p.y, p.z, p.xRot, p.yRot, p.zRot);
			}
			// the wearer's own frame, undone as far as blocks with their feet at 0, seen from where they stand
			Matrix4f theirs = new Matrix4f(BASE).invert().mul(pose.last().pose())
					.translate(0f, 1.501f, 0f).scale(-1f, -1f, 1f).rotateY((float) Math.PI).scale(1f / IronManSentryRenderer.PLAYER_SCALE)
					.translate(0f, (float) f.lift(partialTick), (float) f.ahead(partialTick));
			if (g < 1f) {
				Vec3 off = f.offset(partialTick);
				Vector3f at = new Vector3f((float) off.x, (float) off.y, (float) off.z).lerp(theirs.getTranslation(new Vector3f()), g);
				Quaternionf turn = new Quaternionf().rotationY(-f.yaw(partialTick) * Mth.DEG_TO_RAD)
						.slerp(theirs.getNormalizedRotation(new Quaternionf()), g);
				float size = Mth.lerp(g, 1f, theirs.getScale(new Vector3f()).x);
				theirs.translationRotateScale(at, turn, size);
			}
			pose.pushPose();
			pose.last().pose().set(BASE).mul(theirs);
			pose.last().normal().set(BASE_NORMAL).rotate(theirs.getNormalizedRotation(new Quaternionf()));
			limbs = g;
			try {
				IronManSentryRenderer.drawSuit(s, partialTick, pose, buffers, light, 1f - g);
			} finally {
				limbs = 0f;
				pose.popPose();
			}
		}
	}
}
