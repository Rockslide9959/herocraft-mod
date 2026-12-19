package com.projecthero.mod.client.asta;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaForm;
import com.projecthero.mod.asta.AstaItems;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.7 Asta's extras on the player model: the five-leaf grimoire floating at his left hip (every form but Devil Union, which has its
 * own body); in Black Form (one wing) one horn and one tattered black wing on his right; in the full form two horns and two wings that
 * spread and beat while he flies.
 *
 * <p>v0.18.10 (user: "upgrade his wing model to look like the wings in the reference images ... change the position of his horn ... For
 * asta 2 wing form just put whats on the one side of his body on the other side of his body like mirrored"): the wing and horn are
 * {@link AstaWingModel} -- a big ragged devil wing rising from his right shoulder blade, taller than his head, violet along its torn
 * edges (a full-bright glow pass) and trailing wisps of smoke; the horn comes up out of his hair above the right temple and curves back.
 * The evolved form is the exact mirror on the left as well.
 */
public class AstaLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation WING = ProjectHeroMod.id("textures/entity/asta/asta_wing.png");
	private static final ResourceLocation WING_GLOW = ProjectHeroMod.id("textures/entity/asta/asta_wing_glow.png");
	private static final org.joml.Vector3f WISP = new org.joml.Vector3f(0.35f, 0.16f, 0.62f);

	public AstaLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial,
			float age, float netYaw, float pitch) {
		if (p.isInvisible()) {
			return;
		}
		if (AstaPose.holds(p)) {
			AstaPose.renderThirdPerson(p, getParentModel(), pose, buffers, light); // v0.18.7 rework: the sword along each cut
		}
		if (!Asta.hasPower(p)) {
			return;
		}
		AstaForm f = Asta.form(p);
		if (f == AstaForm.DEVIL_UNION) {
			return;
		}
		PlayerModel<AbstractClientPlayer> model = getParentModel();
		// the grimoire at his left hip, bobbing
		pose.pushPose();
		model.body.translateAndRotate(pose);
		pose.translate(0.33, 0.62 + Mth.sin(age * 0.08f) * 0.02, 0.02);
		pose.mulPose(Axis.YP.rotationDegrees(90f));
		pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * 0.05f) * 4f));
		pose.scale(0.32f, 0.32f, 0.32f);
		Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(AstaItems.FIVE_LEAF_GRIMOIRE), ItemDisplayContext.FIXED, light,
				OverlayTexture.NO_OVERLAY, pose, buffers, p.level(), p.getId());
		pose.popPose();
		if (!f.black()) {
			return;
		}
		// every buffer is fetched right before it is drawn into: asking for another render type ends the last one in an immediate
		// buffer source (the first-person body draw), and drawing into an ended one crashes
		boolean both = f == AstaForm.BLACK_FULL;
		ModelPart horn = AstaWingModel.horn(), wing = AstaWingModel.wing();
		// his right (model -x) first; the evolved form mirrors everything onto his left
		for (int side = 0; side < (both ? 2 : 1); side++) {
			pose.pushPose();
			model.head.translateAndRotate(pose);
			if (side == 1) {
				pose.scale(-1f, 1f, 1f);
			}
			// out of the hair above the right temple, leaning out a little, then curving up and back
			pose.translate(-2.9f / 16f, -7.4f / 16f, -1.4f / 16f);
			pose.mulPose(Axis.ZP.rotation(-0.42f));
			pose.mulPose(Axis.XP.rotation(0.32f));
			horn.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(WING)), light, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
		// the wing spreads and beats in flight (the one-wing form through the dash and the hover too) and settles behind him at rest
		boolean flying = Asta.isFlying(p) || (f == AstaForm.BLACK_PARTIAL && !p.onGround());
		float beat = flying ? Mth.sin(age * 0.45f) : Mth.sin(age * 0.06f) * 0.25f;
		float moving = Mth.clamp(limbAmount, 0f, 1f);
		boolean wisp = !Minecraft.getInstance().isPaused() && p.level().random.nextFloat() < 0.22f;
		for (int side = 0; side < (both ? 2 : 1); side++) {
			pose.pushPose();
			model.body.translateAndRotate(pose);
			if (side == 1) {
				pose.scale(-1f, 1f, 1f);
			}
			pose.translate(-2.4f / 16f, 2.2f / 16f, 2.3f / 16f);
			// spread: how far it swings out from his back (0 = flat out to the side); folds back a little as he runs
			float spread = (flying ? 0.3f : 0.62f + moving * 0.22f) + beat * (flying ? 0.5f : 0.06f);
			pose.mulPose(Axis.YP.rotation(Mth.PI + spread));
			pose.mulPose(Axis.XP.rotation(flying ? -0.05f : -0.18f)); // the top leans back over his shoulder
			pose.mulPose(Axis.ZP.rotation(flying ? -0.08f + beat * 0.15f : 0.04f)); // standing up behind his shoulder, a little out from him
			wing.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(WING)), light, OverlayTexture.NO_OVERLAY);
			wing.render(pose, buffers.getBuffer(RenderType.eyes(WING_GLOW)), 0xF000F0, OverlayTexture.NO_OVERLAY);
			if (wisp && p.level().random.nextInt(both ? 2 : 1) == 0) {
				wisp(pose, p);
			}
			pose.popPose();
		}
	}

	/** A wisp of smoke (and now and then a violet mote) off one of the wing's torn tips, where it is in the world. */
	private static void wisp(PoseStack pose, AbstractClientPlayer p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.gameRenderer == null) {
			return;
		}
		float[] tip = AstaWingModel.TIPS[p.level().random.nextInt(AstaWingModel.TIPS.length)];
		org.joml.Vector4f v = new org.joml.Vector4f(tip[0] / 16f, tip[1] / 16f, 0f, 1f).mul(pose.last().pose());
		net.minecraft.world.phys.Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
		double x = cam.x + v.x(), y = cam.y + v.y(), z = cam.z + v.z();
		if (p.distanceToSqr(x, y, z) > 16.0) {
			return; // not a world draw (the inventory figure, a GUI preview)
		}
		if (p.level().random.nextInt(3) == 0) {
			mc.level.addParticle(new net.minecraft.core.particles.DustParticleOptions(WISP, 0.7f), x, y, z, 0, 0.01, 0);
		} else {
			mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, x, y, z, 0, 0.015, 0);
		}
	}
}
