package com.projecthero.mod.client.shangchi;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.shangchi.ShangAnim;
import com.projecthero.mod.shangchi.temple.KungFuFoe;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** v0.18.11 Shang-Chi: the martial artist and the Temple Master, player models that move with Shang-Chi's own clips ({@link ShangPose#foe}). */
public class KungFuFoeRenderer<T extends KungFuFoe> extends LivingEntityRenderer<T, KungFuFoeRenderer.Model<T>> {
	private final ResourceLocation skin;

	public KungFuFoeRenderer(EntityRendererProvider.Context c, ResourceLocation skin) {
		super(c, new Model<>(c.bakeLayer(ModelLayers.PLAYER)), 0.5f);
		this.skin = skin;
	}

	@Override
	public ResourceLocation getTextureLocation(T m) {
		return skin;
	}

	@Override
	protected void scale(T m, PoseStack pose, float partial) {
		pose.scale(0.9375f, 0.9375f, 0.9375f);
	}

	@Override
	protected boolean shouldShowName(T m) {
		return m.hasCustomName() && super.shouldShowName(m);
	}

	@Override
	public void render(T m, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		double now = ShangClock.now();
		if (m.animSeen < -1e6 || m.animSeenId != m.animKey()) {
			m.animSeen = m.animSeen < -1e6 ? now - 1000 : now; // (what he did before we saw him is over)
			m.animSeenId = m.animKey();
		}
		JointedLimbs.begin();
		try {
			super.render(m, yaw, partial, pose, buffers, light);
		} finally {
			JointedLimbs.end();
		}
	}

	static final class Model<T extends KungFuFoe> extends PlayerModel<T> {
		Model(ModelPart root) {
			super(root, false);
		}

		@Override
		public void setupAnim(T m, float swing, float amount, float ageTicks, float yaw, float pitch) {
			super.setupAnim(m, swing, amount, ageTicks, yaw, pitch);
			double now = ShangClock.now();
			float t = m.anim() == ShangAnim.NONE ? -1 : (float) (now - m.animSeen);
			if (MasterStage.rig != null) { // his figure in a cutscene
				MasterStage.rig.put(this);
			} else if (m.mode() == KungFuFoe.FIGHTING || t >= 0 && t < Math.min(60, ShangAnim.length(m.anim()))) {
				ShangPose.foe(this, m.anim(), t, false, amount, 1, now);
			} else if (amount < 0.1f) { // hands folded in the sleeves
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
