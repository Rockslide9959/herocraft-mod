package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.data.TonyStarkState;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;

import net.minecraft.client.model.PlayerModel;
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
 * v0.17.7 (user: "Mark 7: add shoulder miniguns to the weapon wheel please"): while the Mk 7 Silver Centurion has the Shoulder Miniguns
 * picked on its wheel, every viewer sees a gun on top of each shoulder -- a silver housing with a six-barrel cluster pointing along the
 * body. The barrels spin up while V is held (the synced {@code ua_minigun} start tick) and the muzzles flash while they fire. Drawn in
 * the body's own space so it follows every pose.
 */
public class ShoulderMinigunLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/mutation/white.png");
	private static final float PX = 1f / 16f;
	private static final int HOUSING = 0xB8BEC6, HOUSING_DARK = 0x6E747C, BARREL = 0x3A3D42, RED = 0xA8201C, FLASH = 0xFFD070;

	public ShoulderMinigunLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new ShoulderMinigunLayer(playerRenderer));
			}
		});
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
			float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		String suit = IronManArmor.wornSuitId(player);
		if (player.isInvisible() || !"mark_6".equals(suit) && !"mark_11".equals(suit) && !"mark_14".equals(suit) && !"mark_15".equals(suit) && !"hulkbuster_2".equals(suit)) { // v0.18.11: + the Mk XI, XIII and XIV
			return;
		}
		TonyStarkState state = player.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		if (!ArmourySpec.W_MINIGUNS.equals(IronManArmoury.selectedWeapon(state, suit))) {
			return;
		}
		long since = IronManArmoury.minigunSynced(state, suit);
		float spin = 0f;
		boolean firing = false;
		if (since > 0L && player.level() != null) {
			float t = player.level().getGameTime() - since + partialTick;
			float up = Mth.clamp(t / ArmourySpec.MINIGUN_SPINUP_TICKS, 0f, 1f);
			spin = t * 0.9f * up; // eases into full speed over the spin-up
			firing = t >= ArmourySpec.MINIGUN_SPINUP_TICKS;
		}
		PlayerModel<AbstractClientPlayer> model = getParentModel();
		boolean big = "hulkbuster_2".equals(suit); // (its wearer is never drawn)
		if (!model.body.visible && !big) {
			return;
		}
		// one buffer at a time: asking the buffer source for a second render type ends the first one's batch
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		pose.pushPose();
		model.body.translateAndRotate(pose);
		if (big) { // v0.18.12: on top of the new body's shoulder towers
			pose.translate(0f, -5.3f * PX, 0f);
		}
		float out = big ? 4.85f : 5.9f;
		for (int side = -1; side <= 1; side += 2) {
			drawGun(pose, vc, light, side * out, spin);
		}
		if (firing) {
			VertexConsumer glow = buffers.getBuffer(RenderType.eyes(WHITE));
			for (int side = -1; side <= 1; side += 2) {
				if (((int) (ageInTicks * 0.5f) + (side > 0 ? 1 : 0)) % 2 == 0) {
					float cx = side * out, ay = -1.75f;
					box(pose, glow, cx - 0.9f, ay - 0.9f, -8.3f, cx + 0.9f, ay + 0.9f, -7.7f, FLASH, LightTexture.FULL_BRIGHT);
				}
			}
		}
		pose.popPose();
	}

	/** One gun over a shoulder ({@code cx}: minus = the player's right, plus = left in body space). */
	private static void drawGun(PoseStack pose, VertexConsumer vc, int light, float cx, float spin) {
		// the mount on the shoulder and the housing above it
		box(pose, vc, cx - 1.2f, -0.6f, -0.8f, cx + 1.2f, 0.2f, 2.2f, HOUSING_DARK, light);
		box(pose, vc, cx - 1.3f, -2.9f, -1.6f, cx + 1.3f, -0.6f, 2.0f, HOUSING, light);
		box(pose, vc, cx - 1.35f, -2.2f, 0.4f, cx + 1.35f, -1.6f, 1.2f, RED, light);
		// the six-barrel cluster, turning about its own axis
		float ay = -1.75f;
		pose.pushPose();
		pose.translate(cx * PX, ay * PX, 0f);
		pose.mulPose(com.mojang.math.Axis.ZP.rotation(spin));
		for (int i = 0; i < 6; i++) {
			double a = Math.PI * 2 * i / 6;
			float bx = (float) Math.cos(a) * 0.62f, by = (float) Math.sin(a) * 0.62f;
			box(pose, vc, bx - 0.2f, by - 0.2f, -7.6f, bx + 0.2f, by + 0.2f, -1.6f, BARREL, light);
		}
		box(pose, vc, -0.95f, -0.95f, -5.2f, 0.95f, 0.95f, -4.7f, HOUSING_DARK, light);
		box(pose, vc, -0.95f, -0.95f, -7.4f, 0.95f, 0.95f, -7.0f, HOUSING_DARK, light);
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
