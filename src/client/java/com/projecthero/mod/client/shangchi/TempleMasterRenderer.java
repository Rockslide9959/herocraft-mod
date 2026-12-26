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
 * hang turning above their pedestal; at half his health they fly to his forearms one after another, and from then on he shoots them.
 */
public final class TempleMasterRenderer extends LivingEntityRenderer<TempleMaster, TempleMasterRenderer.Model> {
	private static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/shangchi/temple_master.png");
	private static final double TO_ARMS = 16, EACH = 1.6;

	public TempleMasterRenderer(EntityRendererProvider.Context c) {
		super(c, new Model(c.bakeLayer(ModelLayers.PLAYER)), 0.5f);
		addLayer(new OnArms(this));
	}

	@Override
	public ResourceLocation getTextureLocation(TempleMaster m) {
		return SKIN;
	}

	@Override
	protected void scale(TempleMaster m, PoseStack pose, float partial) {
		pose.scale(0.9375f, 0.9375f, 0.9375f);
	}

	@Override
	protected boolean shouldShowName(TempleMaster m) {
		return m.hasCustomName() && super.shouldShowName(m);
	}

	/** The rings by their pedestal are his too: drawn even when he himself is out of the picture. */
	@Override
	public boolean shouldRender(TempleMaster m, Frustum f, double x, double y, double z) {
		return m.distanceToSqr(x, y, z) < 64 * 64;
	}

	/** How far ring {@code i} is from the pedestal (0) to his arm (1). */
	private static float gone(TempleMaster m, int i) {
		if (!m.ringed()) {
			return 0;
		}
		return (float) Mth.clamp((ShangClock.now() - m.ringsSeen - i * EACH) / TO_ARMS, 0, 1);
	}

	/** Which ring he is shooting, and how far out it is (0..1, blocks along his aim); {@code -1} = none. */
	private static int shot(TempleMaster m) {
		return m.ringed() && (m.anim() == ShangAnim.SHOOT_R || m.anim() == ShangAnim.SHOOT_L) && age(m) >= 2 && age(m) < 2 + TempleMaster.SHOT_FLY + TempleMaster.SHOT_BACK
				? m.anim() == ShangAnim.SHOOT_R ? 0 : RingsState.PER_ARM : -1;
	}

	private static double age(TempleMaster m) {
		return ShangClock.now() - m.animSeen;
	}

	@Override
	public void render(TempleMaster m, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		double now = ShangClock.now();
		if (m.animSeen < 0 || m.animSeenId != m.animKey()) {
			m.animSeen = m.animSeen < 0 ? now - 1000 : now;
			m.animSeenId = m.animKey();
		}
		if (m.ringed() && m.ringsSeen < 0) {
			m.ringsSeen = now;
		} else if (!m.ringed()) {
			m.ringsSeen = -1;
		}
		JointedLimbs.begin();
		try {
			super.render(m, yaw, partial, pose, buffers, light);
		} finally {
			JointedLimbs.end();
		}
		Vec3 at = m.getPosition(partial);
		if (!m.gave() && !m.pedestal().equals(net.minecraft.core.BlockPos.ZERO)) {
			for (int i = 0; i < RingsState.COUNT; i++) {
				float k = gone(m, i);
				if (k < 1) {
					resting(m, i, k, at, partial, now, pose, buffers, light);
				}
			}
		}
		int s = shot(m);
		if (s >= 0) {
			double t = age(m) - 2, out = t < TempleMaster.SHOT_FLY ? t / TempleMaster.SHOT_FLY : 1 - (t - TempleMaster.SHOT_FLY) / TempleMaster.SHOT_BACK;
			Vec3 aim = m.aim(), side = new Vec3(-aim.z, 0, aim.x).normalize().scale((s == 0 ? 1 : -1) * 0.35 * (1 - out)
					+ (t < TempleMaster.SHOT_FLY ? 0 : 0.9 * Math.sin(Math.PI * out)));
			Vec3 p = aim.scale(out).add(side).add(0, 1.3, 0);
			ring(p, aim, 0.2f + 0.1f * (float) Math.min(1, out * 3), 1, s, now * 1.4, now, pose, buffers, light);
		}
	}

	private static void resting(TempleMaster m, int i, float k, Vec3 at, float partial, double now, PoseStack pose, MultiBufferSource buffers, int light) {
		net.minecraft.core.BlockPos b = m.pedestal();
		// two stacks of five turning round each other, breathing a little
		double a = now * 0.035 + (i % 2) * Math.PI, up = 1.25 + (i / 2) * 0.19 + 0.04 * Math.sin(now * 0.06 + i);
		Vec3 p = new Vec3(b.getX() + 0.5 + Math.cos(a) * 0.33, b.getY() + up, b.getZ() + 0.5 + Math.sin(a) * 0.33).subtract(at);
		Vec3 axis = new Vec3(0.2 * Math.sin(now * 0.05 + i), 1, 0.2 * Math.cos(now * 0.04 + i));
		if (k > 0) {
			float e = k * k * (3 - 2 * k);
			Vec3 to = new Vec3((i < 5 ? 0.35 : -0.35), 1.1, 0).yRot(-m.getPreciseBodyRotation(partial) * Mth.DEG_TO_RAD);
			p = p.lerp(to, e).add(0, Math.sin(Math.PI * e) * (1.6 + 0.25 * i), 0);
			axis = to.subtract(p);
		}
		int lit = net.minecraft.client.renderer.LevelRenderer.getLightColor(m.level(), b.above());
		ring(p, axis, 0.17f + 0.008f * (i / 2) + 0.05f * Mth.sin(k * Mth.PI), 0.25f + 0.75f * Math.min(1, k * 4), i, now * 0.4, now, pose, buffers, k > 0 ? light : lit);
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
	private static final class OnArms extends RenderLayer<TempleMaster, Model> {
		OnArms(RenderLayerParent<TempleMaster, Model> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, TempleMaster m, float swing, float amount, float partial, float ageTicks, float yaw,
				float pitch) {
			if (!m.ringed()) {
				return;
			}
			double now = ShangClock.now();
			int out = shot(m);
			for (int a = 0; a < 2; a++) {
				boolean right = a == 0;
				pose.pushPose();
				RingLayer.limb(pose, right ? getParentModel().rightArm : getParentModel().leftArm, right ? JointedLimbs.RIGHT_ARM : JointedLimbs.LEFT_ARM);
				for (int k = 0; k < RingsState.PER_ARM; k++) {
					int i = right ? k : k + RingsState.PER_ARM;
					if (gone(m, i) < 1 || i == out) {
						continue;
					}
					float size = (2.62f + 0.055f * k) / 16f, landed = (float) (now - m.ringsSeen - i * EACH - TO_ARMS);
					pose.pushPose();
					pose.translate((right ? -1 : 1) / 16f, RingFlight.SLOT[k] / 16f, 0);
					RingMesh.draw(pose.last(), buffers, light, ink(), size, size, 0.30f / 16f, 0.41f / 16f, 1, Math.max(0.3f, 1 - landed / 20f), i, (float) now, 0, false);
					pose.popPose();
				}
				RingLayer.arcs(pose, buffers, ink(), right, false, m.mode() == TempleMaster.FIGHTING && gone(m, 9) >= 1 ? 0.8f : 0, (float) now);
				pose.popPose();
			}
		}
	}

	static final class Model extends PlayerModel<TempleMaster> {
		Model(ModelPart root) {
			super(root, false);
		}

		@Override
		public void setupAnim(TempleMaster m, float swing, float amount, float ageTicks, float yaw, float pitch) {
			super.setupAnim(m, swing, amount, ageTicks, yaw, pitch);
			double now = ShangClock.now();
			if (m.mode() == TempleMaster.FIGHTING) {
				ShangPose.foe(this, m.anim(), m.anim() == ShangAnim.NONE ? -1 : (float) (now - m.animSeen), false, amount, 1, now);
			} else if (amount < 0.1f) { // hands folded in his sleeves
				rightArm.xRot = leftArm.xRot = -0.62f + 0.02f * Mth.sin((float) now * 0.06f);
				rightArm.yRot = -0.55f;
				leftArm.yRot = 0.55f;
				rightArm.zRot = leftArm.zRot = 0;
			}
			hat.copyFrom(head);
			jacket.copyFrom(body);
			rightSleeve.copyFrom(rightArm);
			leftSleeve.copyFrom(leftArm);
			rightPants.copyFrom(rightLeg);
			leftPants.copyFrom(leftLeg);
		}
	}
}
