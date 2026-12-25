package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;

import org.joml.Vector3f;

import com.projecthero.mod.ironman.IronManSounds;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.17.7 (user) Mk II Golden Avenger: the Jet Skates on the boots -- while they are out (the skates' speed modifier, synced on
 * the speed attribute, so every viewer sees them) each boot gets a thin gold sole plate with three dark wheels under it, a gold
 * blade rail down its middle between them and a small heel jet nozzle with a warm glow. Drawn in each leg's own space so it
 * follows every stride and pose; it folds out of the sole (the wheels drop and the rail slides out over
 * {@link EraOneMk2Moves#SKATES_FOLD_TICKS}) and folds back the same way when the skates go away. The wheels spin with the speed.
 *
 * <p>v0.17.7 round 2 (user) "make the skating animations better": the fold-out is staged and eased -- the sole plate first, then
 * the wheels drop with a small overshoot and settle, then the rail slides out and the heel jet lights -- and every viewer's
 * client throws the push-off sparks, a heel-jet flame and a metallic scrape from the pushing foot at the end of each push of
 * the stride ({@link IronManMk2Pose#stridePhase} / {@link IronManMk2Pose#pushOf}), so the effects land on the animation.
 */
public class IronManMk2SkatesLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/mutation/white.png");
	private static final float PX = 1f / 16f;
	private static final int GOLD = 0xE8B640, GOLD_DARK = 0xA07320, WHEEL = 0x2A2A30, HUB = 0xC9CFD8, RAIL = 0xF4D27A, JET = 0xFFB050;
	/** Per player: the fold 0..1 last frame and the game time it was sampled (so it folds out and back smoothly). */
	private static final Map<Integer, float[]> FOLD = new HashMap<>();

	public IronManMk2SkatesLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new IronManMk2SkatesLayer(playerRenderer));
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(IronManMk2SkatesLayer::clientTick);
	}

	/** Per player: the last stride push counted (so each push-off throws its sparks once). */
	private static final Map<Integer, Integer> LAST_PUSH = new HashMap<>();
	private static final DustParticleOptions GOLD_DUST = new DustParticleOptions(new Vector3f(1f, 0.8f, 0.25f), 0.9f);

	/**
	 * v0.17.7 round 2 (user): the stride's push-offs, on every viewer's client -- each time a push reaches its full extension
	 * ({@code pushOf} peaks at 45% of its half of the cycle) a spray of sparks, a gold mote and a little heel-jet flame come off
	 * the pushing foot (out to its side and back), with a metallic scrape and a soft jet puff.
	 */
	private static void clientTick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.isPaused()) {
			if (level == null) {
				LAST_PUSH.clear();
			}
			return;
		}
		for (AbstractClientPlayer pl : level.players()) {
			if (!EraOneMk2Moves.SUIT.equals(IronManArmor.wornSuitId(pl)) || !EraOneMk2Moves.skatesOn(pl) || !pl.onGround()
					|| pl.isInvisible() || pl.walkAnimation.speed() < 0.15f) {
				LAST_PUSH.remove(pl.getId());
				continue;
			}
			float ph = IronManMk2Pose.stridePhase(pl, 1f);
			int q = Mth.floor(ph / Mth.PI - 0.45f);
			Integer last = LAST_PUSH.put(pl.getId(), q);
			if (last == null || last == q) {
				continue;
			}
			boolean right = (q & 1) == 0;
			double yaw = Math.toRadians(pl.yBodyRot);
			double fx = -Math.sin(yaw), fz = Math.cos(yaw); // forward
			double rx = -Math.cos(yaw), rz = -Math.sin(yaw); // the right-hand side
			double side = right ? 0.45 : -0.45;
			double x = pl.getX() + rx * side - fx * 0.35, y = pl.getY() + 0.05, z = pl.getZ() + rz * side - fz * 0.35;
			var rnd = level.getRandom();
			for (int i = 0; i < 6; i++) {
				double sp = 0.08 + rnd.nextDouble() * 0.12;
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, (rx * side * 0.6 - fx * 0.8) * sp + (rnd.nextDouble() - 0.5) * 0.06,
						0.04 + rnd.nextDouble() * 0.08, (rz * side * 0.6 - fz * 0.8) * sp + (rnd.nextDouble() - 0.5) * 0.06);
			}
			level.addParticle(GOLD_DUST, x, y + 0.1, z, 0, 0.01, 0);
			level.addParticle(ParticleTypes.SMALL_FLAME, x - fx * 0.1, y + 0.25, z - fz * 0.1, -fx * 0.03, 0.005, -fz * 0.03);
			level.playLocalSound(x, y, z, SoundEvents.CHAIN_STEP, SoundSource.PLAYERS, 0.35f, 1.5f + rnd.nextFloat() * 0.2f, false);
			level.playLocalSound(x, y, z, IronManSounds.THRUSTER, SoundSource.PLAYERS, 0.08f, 1.9f, false);
		}
		if (LAST_PUSH.size() > 64) {
			LAST_PUSH.clear();
		}
	}

	/** How far out the skates are for {@code player} this frame (0 = folded away). */
	static float fold(AbstractClientPlayer player, float ageInTicks) {
		boolean out = !player.isInvisible() && EraOneMk2Moves.SUIT.equals(IronManArmor.wornSuitId(player))
				&& (EraOneMk2Moves.skatesOn(player) || SneakCEraOnePose.spinning(player)); // v0.18.11: the Golden Spin rides on them
		float[] st = FOLD.computeIfAbsent(player.getId(), k -> new float[] { 0f, ageInTicks });
		float dt = Mth.clamp(ageInTicks - st[1], 0f, 5f);
		st[1] = ageInTicks;
		float step = dt / EraOneMk2Moves.SKATES_FOLD_TICKS;
		st[0] = Mth.clamp(st[0] + (out ? step : -step), 0f, 1f);
		if (st[0] <= 0f && !out && FOLD.size() > 64) {
			FOLD.remove(player.getId());
		}
		return st[0];
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
			float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		float k = fold(player, ageInTicks);
		if (k <= 0.01f) {
			return;
		}
		// staged: the plate first, then the wheels drop (a small overshoot, settling), then the rail and the jet
		float plate = ease(k / 0.45f);
		float wheels = backOut((k - 0.25f) / 0.6f);
		float rail = ease((k - 0.55f) / 0.45f);
		PlayerModel<AbstractClientPlayer> model = getParentModel();
		float spin = limbSwing * 2.6f;
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		drawSkate(pose, vc, light, model.rightLeg, plate, wheels, rail, spin);
		drawSkate(pose, vc, light, model.leftLeg, plate, wheels, rail, spin + 0.7f);
		VertexConsumer glow = buffers.getBuffer(RenderType.eyes(WHITE));
		drawJet(pose, glow, model.rightLeg, rail, ageInTicks);
		drawJet(pose, glow, model.leftLeg, rail, ageInTicks + 3f);
	}

	private static float ease(float k) {
		k = Mth.clamp(k, 0f, 1f);
		return k * k * (3f - 2f * k);
	}

	/** 0..1 with a small overshoot past 1 before settling (the wheels snapping down). */
	private static float backOut(float k) {
		k = Mth.clamp(k, 0f, 1f);
		float c = 1.6f, m = k - 1f;
		return 1f + (c + 1f) * m * m * m + c * m * m;
	}

	/** One skate in the leg's own space (the leg box: x -2..2, y 0..12 down from the hip, z -2..2; the sole at y 12). */
	private static void drawSkate(PoseStack pose, VertexConsumer vc, int light, ModelPart leg, float plate, float wheels, float rail,
			float spin) {
		if (!leg.visible || plate <= 0.01f) {
			return;
		}
		pose.pushPose();
		leg.translateAndRotate(pose);
		float sole = 12f;
		// the sole plate (a hair wider than the boot, sliding out from the heel) and its gold trim
		float pz = -2.6f * plate + 2.6f * (1f - plate);
		box(pose, vc, -2.25f, sole - 0.1f, pz, 2.25f, sole + 0.55f, 2.6f, GOLD, light);
		box(pose, vc, -2.3f, sole - 0.3f, 2.2f, 2.3f, sole + 0.2f, 2.7f, GOLD_DARK, light);
		if (wheels <= 0.01f) {
			pose.popPose();
			return;
		}
		float e = rail;
		// the wheels drop out of the sole, three in a row, the rail between them
		float drop = 1.6f * wheels;
		float r = 0.8f * Math.min(1f, wheels);
		for (int i = -1; i <= 1; i++) {
			float z = i * 1.75f;
			float wob = Mth.sin(spin + i) * 0.08f * e; // a wheel turning (the tread catching the light)
			box(pose, vc, -0.65f, sole + 0.55f + drop - 2f * r, z - r - wob, 0.65f, sole + 0.55f + drop, z + r + wob, WHEEL, light);
			box(pose, vc, -0.7f, sole + 0.55f + drop - r - 0.3f, z - 0.3f, 0.7f, sole + 0.55f + drop - r + 0.3f, z + 0.3f, HUB, light);
		}
		box(pose, vc, -0.2f, sole + 0.55f, -2.4f * e, 0.2f, sole + 0.55f + drop * 0.55f, 2.4f * e, RAIL, light);
		// the heel jet housing
		box(pose, vc, -0.9f, sole - 1.6f, 2.0f, 0.9f, sole - 0.2f, 2.0f + 0.9f * e, GOLD_DARK, light);
		pose.popPose();
	}

	/** The heel jet's glow: a small flickering fullbright square at the mouth of the nozzle. */
	private static void drawJet(PoseStack pose, VertexConsumer vc, ModelPart leg, float e, float age) {
		if (!leg.visible || e < 0.5f) {
			return;
		}
		pose.pushPose();
		leg.translateAndRotate(pose);
		float flick = 0.75f + 0.25f * Mth.sin(age * 1.7f);
		float s = 0.55f * flick;
		box(pose, vc, -s, 12f - 0.9f - s, 2.95f, s, 12f - 0.9f + s, 3.05f, JET, LightTexture.FULL_BRIGHT);
		pose.popPose();
	}

	private static void box(PoseStack pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int light) {
		PoseStack.Pose p = pose.last();
		float ax = x0 * PX, bx = x1 * PX, ay = y0 * PX, by = y1 * PX, az = z0 * PX, bz = z1 * PX;
		int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
		quad(vc, p, ax, ay, az, bx, ay, az, bx, by, az, ax, by, az, r, g, b, light, 0, 0, -1, 0.85f);
		quad(vc, p, ax, ay, bz, ax, by, bz, bx, by, bz, bx, ay, bz, r, g, b, light, 0, 0, 1, 0.85f);
		quad(vc, p, ax, ay, az, ax, by, az, ax, by, bz, ax, ay, bz, r, g, b, light, -1, 0, 0, 0.95f);
		quad(vc, p, bx, ay, az, bx, ay, bz, bx, by, bz, bx, by, az, r, g, b, light, 1, 0, 0, 0.95f);
		quad(vc, p, ax, ay, az, ax, ay, bz, bx, ay, bz, bx, ay, az, r, g, b, light, 0, -1, 0, 0.6f);
		quad(vc, p, ax, by, az, bx, by, az, bx, by, bz, ax, by, bz, r, g, b, light, 0, 1, 0, 1.0f);
	}

	private static void quad(VertexConsumer vc, PoseStack.Pose p, float x1, float y1, float z1, float x2, float y2, float z2,
			float x3, float y3, float z3, float x4, float y4, float z4, int r, int g, int b, int light, float nx, float ny, float nz,
			float shade) {
		int sr = Math.round(r * shade), sg = Math.round(g * shade), sb = Math.round(b * shade);
		vc.addVertex(p, x1, y1, z1).setColor(sr, sg, sb, 255).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
		vc.addVertex(p, x2, y2, z2).setColor(sr, sg, sb, 255).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
		vc.addVertex(p, x3, y3, z3).setColor(sr, sg, sb, 255).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
		vc.addVertex(p, x4, y4, z4).setColor(sr, sg, sb, 255).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
	}
}
