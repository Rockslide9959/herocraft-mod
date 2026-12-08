package com.projecthero.mod.client.mutant;

import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.mutant.MutantAwakening;
import com.projecthero.mod.mutant.Mutants;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 the awakening scene on the client: the pose, the glowing eyes and, for the player waking up, a camera in front of them. A
 * Mutant that draws its own burst registers it here; anything made of sounds and particles belongs in the server-side
 * {@code Mutants.Burst} instead.
 */
public final class MutantAwakeningClient {
	/** Drawn on the player (the player model's space, as a render layer) from the burst on; {@code age} in ticks since it. */
	@FunctionalInterface
	public interface Burst {
		void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidModel<?> model, float age);
	}

	private static final Map<String, Burst> BURSTS = new HashMap<>();
	private static final Map<String, MutantClip> AFTER = new HashMap<>();
	private static CameraType savedCamera;

	/** Hands to the face, then folding over the stomach, shaking harder and harder. */
	private static final MutantClip BUILD = new MutantClip()
			.at(0).elbows(0.2f, 0.2f)
			.at(8).ra(-1.9f, -0.55f, 0.1f).la(-1.9f, 0.55f, -0.1f).elbows(1.0f, 1.0f).body(0.1f, 0).head(0.35f, 0)
			.at(14).body(0.2f, 0).head(0.45f, 0).squat(0.6f)
			.at(20).ra(-0.55f, -0.75f, 0).la(-0.75f, 0.75f, 0).elbows(1.2f, 1.1f).body(0.85f, 0.08f).head(0.55f, 0).squat(2.6f).rl(0.05f, 0, 0.1f)
			.ll(-0.1f, 0, -0.1f)
			.at(44).body(0.75f, -0.06f).head(0.35f, 0.1f).squat(2.2f)
			.at(60).ra(-0.45f, -0.85f, 0).la(-0.6f, 0.85f, 0).body(1.0f, 0.05f).head(0.7f, -0.05f).squat(3.4f)
			.at(MutantAwakening.BURST_AT).body(1.1f, 0).head(0.8f, 0).squat(4.2f).fade(5f, 0.01f).hold();
	/** Thrown open, head back, then settling. */
	private static final MutantClip RELEASE = new MutantClip()
			.at(0).ra(-0.45f, -0.85f, 0).la(-0.6f, 0.85f, 0).elbows(1.2f, 1.1f).body(1.1f, 0).head(0.8f, 0).squat(4.2f)
			.at(4).ra(0.35f, 0, 1.15f).la(0.35f, 0, -1.15f).elbows(0.25f, 0.25f).body(-0.3f, 0).head(-0.75f, 0).squat(0.8f).rl(-0.1f, 0, 0.18f)
			.ll(0.1f, 0, -0.18f)
			.at(20).ra(0.3f, 0, 1.0f).la(0.3f, 0, -1.0f).body(-0.25f, 0).head(-0.6f, 0)
			.at(30).ra(0, 0, 0.3f).la(0, 0, -0.3f).body(0.1f, 0).head(0.15f, 0).squat(0.6f)
			.at(MutantAwakening.TOTAL - MutantAwakening.BURST_AT).ra(0, 0, 0.08f).la(0, 0, -0.08f).body(0, 0).head(0, 0).squat(0).rl(0, 0, 0).ll(0, 0, 0)
			.elbows(0, 0).fade(0.01f, 8f);

	private MutantAwakeningClient() {
	}

	public static void register(String key, Burst burst) {
		BURSTS.put(key, burst);
	}

	/** Replaces the pose after the burst; null leaves it to the power's own (Wolverine's claws coming out). */
	public static void registerPose(String key, MutantClip clip) {
		AFTER.put(key, clip);
	}

	public static void initialize() {
		registerPose("wolverine", null);
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new Layer(playerRenderer));
			}
		});
		ClientTickEvents.START_CLIENT_TICK.register(mc -> {
			boolean on = mc.player != null && MutantAwakening.active(mc.player);
			if (on) {
				if (savedCamera == null) {
					savedCamera = mc.options.getCameraType();
				}
				mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			} else if (savedCamera != null) {
				mc.options.setCameraType(savedCamera);
				savedCamera = null;
			}
		});
	}

	private static float age(Player player, MutantAwakening.Scene s) {
		return player.level().getGameTime() - s.start() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
	}

	/** From {@code MutantPoseMixin}. */
	public static void pose(Player player, HumanoidModel<?> m) {
		MutantAwakening.Scene s = player.getAttachedOrElse(MutantAwakening.SCENE, null);
		if (s == null) {
			return;
		}
		float age = age(player, s);
		if (!s.burst()) {
			float shake = Mth.clamp((age - MutantAwakening.FOLD_AT) / 50f, 0f, 1f);
			m.head.xRot = 0f;
			m.head.yRot = 0f;
			BUILD.apply(m, age, 1f);
			m.rightArm.zRot += Mth.sin(age * 2.7f) * 0.05f * shake;
			m.leftArm.zRot += Mth.sin(age * 3.1f) * 0.05f * shake;
			m.head.zRot += Mth.sin(age * 2.3f) * 0.06f * shake;
			m.hat.copyFrom(m.head);
			return;
		}
		MutantClip clip = AFTER.getOrDefault(s.key(), RELEASE);
		if (clip != null) {
			clip.apply(m, age - MutantAwakening.BURST_AT, 1f);
		}
	}

	private static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
		Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
				float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
			MutantAwakening.Scene s = player.getAttachedOrElse(MutantAwakening.SCENE, null);
			Mutants.Mutant mutant = s == null ? null : Mutants.byKey(s.key());
			if (mutant == null || player.isInvisible()) {
				return;
			}
			float age = age(player, s);
			float after = age - MutantAwakening.BURST_AT;
			float glow = s.burst() ? 1f - Mth.clamp((after - 14f) / 20f, 0f, 1f)
					: Mth.clamp(age / 10f, 0f, 1f) * (0.75f + 0.25f * Mth.sin(age * (0.4f + age * 0.008f)));
			eyes(pose, buffers, getParentModel(), mutant.colour(), glow);
			Burst burst = s.burst() ? BURSTS.get(s.key()) : null;
			if (burst != null) {
				burst.render(pose, buffers, light, player, getParentModel(), after);
			}
		}
	}

	/** Two burning eyes with a soft halo, just off the front of the head. */
	public static void eyes(PoseStack pose, MultiBufferSource buffers, HumanoidModel<?> model, int rgb, float glow) {
		if (glow <= 0.01f) {
			return;
		}
		pose.pushPose();
		model.head.translateAndRotate(pose);
		VertexConsumer out = buffers.getBuffer(RenderType.lightning());
		Matrix4f mat = pose.last().pose();
		for (int side = -1; side <= 1; side += 2) {
			float x = side * 2f;
			for (int i = 3; i >= 1; i--) { // the halo, widest first
				quad(out, mat, x, -3.5f, 1f + i * 0.5f, 0.5f + i * 0.45f, -4.75f - i * 0.02f, rgb, glow * 0.16f);
			}
			quad(out, mat, x, -3.5f, 1f, 0.5f, -4.85f, rgb, glow);
			quad(out, mat, x, -3.5f, 0.7f, 0.28f, -4.87f, 0xFFFFFF, glow * 0.8f);
		}
		pose.popPose();
	}

	private static void quad(VertexConsumer out, Matrix4f mat, float x, float y, float hw, float hh, float z, int rgb, float alpha) {
		int c = (Math.round(255 * Mth.clamp(alpha, 0f, 1f)) << 24) | rgb;
		float k = 1f / 16f;
		float[][] v = { { x - hw, y - hh }, { x - hw, y + hh }, { x + hw, y + hh }, { x + hw, y - hh } };
		for (int i = 0; i < 4; i++) {
			out.addVertex(mat, v[i][0] * k, v[i][1] * k, z * k).setColor(c);
		}
		for (int i = 3; i >= 0; i--) {
			out.addVertex(mat, v[i][0] * k, v[i][1] * k, z * k).setColor(c);
		}
	}
}
