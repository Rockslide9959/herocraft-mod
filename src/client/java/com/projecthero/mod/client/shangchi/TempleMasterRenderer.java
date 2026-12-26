package com.projecthero.mod.client.shangchi;

import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.shangchi.ShangAnim;
import com.projecthero.mod.shangchi.rings.RingsState;
import com.projecthero.mod.shangchi.temple.TempleMaster;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: the Temple Master, a player model that moves with Shang-Chi's own clips ({@link ShangPose#foe}). The Ten Rings
 * hang turning above their pedestal; in the fight {@link MasterCourt} has them.
 */
public final class TempleMasterRenderer extends KungFuFoeRenderer<TempleMaster> {
	private static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/shangchi/temple_master.png");

	public TempleMasterRenderer(EntityRendererProvider.Context c) {
		super(c, SKIN);
		addLayer(new OnArms(this));
	}

	/** The rings by their pedestal are his too: drawn even when he himself is out of the picture. */
	@Override
	public boolean shouldRender(TempleMaster m, Frustum f, double x, double y, double z) {
		return m.distanceToSqr(x, y, z) < 64 * 64;
	}

	@Override
	public void render(TempleMaster m, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		if (MasterStage.rig != null) { // his figure in a cutscene; the rings there are its own
			super.render(m, yaw, partial, pose, buffers, light);
			return;
		}
		double now = ShangClock.now();
		if (!m.ringed()) {
			m.rings = null; // (the next fight begins at the pedestal again)
		}
		if (!m.hidden()) {
			super.render(m, yaw, partial, pose, buffers, light);
		}
		Vec3 at = m.getPosition(partial);
		if (!m.gave() && !m.ringed() && m.mode() != TempleMaster.AWAY && !m.pedestal().equals(net.minecraft.core.BlockPos.ZERO)) {
			for (int i = 0; i < RingsState.COUNT; i++) {
				resting(m, i, at, now, pose, buffers, light);
			}
		}
	}

	private static void resting(TempleMaster m, int i, Vec3 at, double now, PoseStack pose, MultiBufferSource buffers, int light) {
		net.minecraft.core.BlockPos b = m.pedestal();
		// two stacks of five turning round each other, breathing a little
		double a = now * 0.035 + (i % 2) * Math.PI, up = 1.25 + (i / 2) * 0.19 + 0.04 * Math.sin(now * 0.06 + i);
		Vec3 p = new Vec3(b.getX() + 0.5 + Math.cos(a) * 0.33, b.getY() + up, b.getZ() + 0.5 + Math.sin(a) * 0.33).subtract(at);
		Vec3 axis = new Vec3(0.2 * Math.sin(now * 0.05 + i), 1, 0.2 * Math.cos(now * 0.04 + i));
		int lit = net.minecraft.client.renderer.LevelRenderer.getLightColor(m.level(), b.above());
		ring(p, axis, 0.17f + 0.008f * (i / 2), 0.25f, i, now * 0.4, now, pose, buffers, lit);
	}

	/** His rings burn blue, as his did in the film. */
	private static RingInk ink() {
		return RingInk.of(com.projecthero.mod.shangchi.RingColour.BLUE);
	}

	/** One ring in the air at {@code p} from his feet, its hole along {@code axis}. */
	private static void ring(Vec3 p, Vec3 axis, float r, float heat, int seed, double turn, double now, PoseStack pose, MultiBufferSource buffers, int light) {
		pose.pushPose();
		pose.translate(p.x, p.y, p.z);
		pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) axis.x, (float) axis.y, (float) axis.z));
		pose.mulPose(Axis.YP.rotation((float) turn * 0.3f));
		RingMesh.draw(pose.last(), buffers, heat > 0.9f ? LightTexture.FULL_BRIGHT : light, ink(), r, r, 0.022f, 0.045f, 0, heat, seed, (float) now, 0, false);
		pose.popPose();
	}

	/** The rings on his forearms: like {@link RingLayer}, for somebody who has no ring state of his own. */
	private static PlayerModel<TempleMaster> figure;

	/** His arm in a cutscene, for the rings on it. */
	static RingFit.Arm arm(boolean right) {
		if (figure == null) {
			figure = new PlayerModel<>(net.minecraft.client.Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
		}
		return RingFit.bare(SKIN, figure, right);
	}

	private static final class OnArms extends RenderLayer<TempleMaster, Model<TempleMaster>> {
		OnArms(RenderLayerParent<TempleMaster, Model<TempleMaster>> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, TempleMaster m, float swing, float amount, float partial, float ageTicks, float yaw,
				float pitch) {
			if (!m.ringed() || MasterStage.rig != null) {
				return;
			}
			double now = ShangClock.now();
			for (int a = 0; a < 2; a++) {
				boolean right = a == 0;
				pose.pushPose();
				RingLayer.limb(pose, right ? getParentModel().rightArm : getParentModel().leftArm, right ? JointedLimbs.RIGHT_ARM : JointedLimbs.LEFT_ARM);
				if (RingLayer.inWorld) {
					MasterCourt.arm(m, right, pose.last().pose(), RingLayer.camera);
				}
				RingFit.Arm arm = RingFit.bare(SKIN, getParentModel(), right);
				boolean any = false;
				for (int i = 0; i < RingsState.COUNT; i++) {
					int k = i % RingsState.PER_ARM;
					if (!MasterCourt.onArm(m, i, right)) {
						continue;
					}
					any = true;
					float y = MasterCourt.down(m, i), landed = (float) MasterCourt.landed(m, i);
					RingFit.Box b = arm.at(y, RingLayer.BAND);
					pose.pushPose();
					pose.translate(b.x() / 16f, y / 16f, b.z() / 16f);
					RingMesh.draw(pose.last(), buffers, light, ink(), RingLayer.snug(b.hx()) / 16f, RingLayer.snug(b.hz()) / 16f, 0.30f / 16f, 0.41f / 16f, 1, Math.max(0.3f, 1 - landed / 20f), i, (float) now, 0, false);
					pose.popPose();
				}
				RingLayer.arcs(pose, buffers, ink(), right, arm, m.mode() == TempleMaster.FIGHTING && any ? 0.8f : 0, (float) now);
				pose.popPose();
			}
		}
	}
}
