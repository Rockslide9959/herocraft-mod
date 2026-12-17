package com.projecthero.mod.client.prison;

import com.projecthero.mod.prison.boss.IronjawBoss;
import com.projecthero.mod.prison.boss.LivewireBoss;
import com.projecthero.mod.prison.boss.MesmeraBoss;
import com.projecthero.mod.prison.boss.PrisonBoss;
import com.projecthero.mod.prison.boss.SubjectZeroBoss;

import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.7: the prison's escaped villains on the player model (their size comes from the SCALE attribute), each posed
 * from its synced move: Ironjaw, Livewire, Mesmera and Subject Zero ({@code textures/entity/prison/<name>.png}).
 */
// v0.18.7 borrowed skins (The Skindex, shipped publicly like every other skin; the _glow layers are made from them):
//   textures/entity/prison/ironjaw.png <- https://www.minecraftskins.com/skin/21594339/cell-operative-juggernaut--transparent-visor-/
//   textures/entity/prison/livewire.png <- https://www.minecraftskins.com/skin/20148433/-l--electro-man--l-/
//   textures/entity/prison/mesmera.png <- https://www.minecraftskins.com/skin/16866805/captain-mindseye/
//   textures/entity/prison/subject_zero.png <- https://www.minecraftskins.com/skin/22301993/varkolyn-abomination/
public class PrisonBossRenderer<T extends PrisonBoss> extends HumanoidMobRenderer<T, PrisonBossRenderer.Model<T>> {
	@FunctionalInterface
	public interface Pose<T extends PrisonBoss> {
		void apply(Model<T> m, T e, byte action, float t, float since, float age);
	}

	private final ResourceLocation skin;

	public PrisonBossRenderer(EntityRendererProvider.Context ctx, String skin, float shadow, Pose<T> pose) {
		super(ctx, new Model<>(ctx.bakeLayer(ModelLayers.PLAYER), pose), shadow);
		this.skin = PrisonMobRenderer.skin(skin);
	}

	@Override
	public ResourceLocation getTextureLocation(T entity) {
		return skin;
	}

	public static final class Model<T extends PrisonBoss> extends PlayerModel<T> {
		private final Pose<T> pose;

		Model(ModelPart root, Pose<T> pose) {
			super(root, false);
			this.pose = pose;
		}

		@Override
		public void prepareMobModel(T e, float limbSwing, float limbSwingAmount, float partialTick) {
			rightArmPose = e.getMainHandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
			leftArmPose = HumanoidModel.ArmPose.EMPTY;
			super.prepareMobModel(e, limbSwing, limbSwingAmount, partialTick);
		}

		@Override
		public void setupAnim(T e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
			super.setupAnim(e, limbSwing, limbSwingAmount, age, headYaw, headPitch);
			float since = age - e.actionStartTick;
			float t = Mth.clamp(since / 8f, 0f, 1f);
			pose.apply(this, e, e.action(), t, since, age);
			rightSleeve.copyFrom(rightArm);
			leftSleeve.copyFrom(leftArm);
			hat.copyFrom(head);
			jacket.copyFrom(body);
			rightPants.copyFrom(rightLeg);
			leftPants.copyFrom(leftLeg);
		}
	}

	// ---------------------------------------------------------------- poses

	public static void ironjaw(Model<IronjawBoss> m, IronjawBoss e, byte a, float t, float since, float age) {
		switch (a) {
			case IronjawBoss.ACTION_POUND, IronjawBoss.ACTION_RUBBLE -> { // both fists high, then down on the floor
				float down = Mth.clamp((since - 16) / 4f, 0f, 1f);
				float up = Mth.lerp(t, 0f, -3.0f);
				m.rightArm.xRot = Mth.lerp(down, up, -0.3f);
				m.leftArm.xRot = Mth.lerp(down, up, -0.3f);
				m.rightArm.zRot = 0.2f;
				m.leftArm.zRot = -0.2f;
				m.crouching = down > 0.5f;
			}
			case IronjawBoss.ACTION_CHARGE -> { // head down, shoulder first
				m.body.xRot = 0.5f;
				m.head.xRot = -0.3f;
				m.rightArm.xRot = -0.6f;
				m.leftArm.xRot = 0.4f;
				m.rightArm.zRot = 0.4f;
				m.leftArm.zRot = -0.4f;
			}
			case IronjawBoss.ACTION_WHIRL -> { // arms straight out, spinning
				m.rightArm.zRot = 1.5f;
				m.leftArm.zRot = -1.5f;
				m.body.yRot = (age * 0.9f) % Mth.TWO_PI;
				m.rightArm.yRot = m.body.yRot;
				m.leftArm.yRot = m.body.yRot;
			}
			case IronjawBoss.ACTION_DAZED -> { // reeling
				m.head.xRot = 0.6f + Mth.sin(age * 0.4f) * 0.2f;
				m.head.zRot = Mth.sin(age * 0.3f) * 0.4f;
				m.rightArm.xRot = 0.2f;
				m.leftArm.xRot = 0.2f;
			}
			default -> { // fists up, a boxer's guard
				if (e.isAggressive()) {
					m.rightArm.xRot = -1.0f + m.rightArm.xRot * 0.3f;
					m.leftArm.xRot = -1.1f + m.leftArm.xRot * 0.3f;
					m.rightArm.yRot = -0.35f;
					m.leftArm.yRot = 0.35f;
				}
			}
		}
	}

	public static void livewire(Model<LivewireBoss> m, LivewireBoss e, byte a, float t, float since, float age) {
		float jitter = Mth.sin(age * 2.1f) * 0.06f;
		switch (a) {
			case LivewireBoss.ACTION_ARC -> { // right hand thrust out at the target
				m.rightArm.xRot = Mth.lerp(t, m.rightArm.xRot, -1.6f) + jitter;
				m.rightArm.yRot = -0.1f;
				m.leftArm.xRot = 0.3f;
			}
			case LivewireBoss.ACTION_FIELD -> { // arms out wide, crackling
				m.rightArm.zRot = Mth.lerp(t, 0f, 1.2f) + jitter;
				m.leftArm.zRot = Mth.lerp(t, 0f, -1.2f) - jitter;
				m.head.xRot = -0.3f;
			}
			case LivewireBoss.ACTION_DASH -> { // low and forward
				m.body.xRot = 0.4f;
				m.rightArm.xRot = 1.0f;
				m.leftArm.xRot = 1.0f;
			}
			case LivewireBoss.ACTION_SURGE -> { // both hands to the sky
				m.rightArm.xRot = Mth.lerp(t, m.rightArm.xRot, -3.0f) + jitter;
				m.leftArm.xRot = Mth.lerp(t, m.leftArm.xRot, -3.0f) - jitter;
				m.rightArm.zRot = 0.25f;
				m.leftArm.zRot = -0.25f;
				m.head.xRot = -0.7f;
			}
			default -> { // fingers twitching with charge
				m.rightArm.zRot += 0.12f + jitter;
				m.leftArm.zRot -= 0.12f + jitter;
			}
		}
	}

	public static void mesmera(Model<MesmeraBoss> m, MesmeraBoss e, byte a, float t, float since, float age) {
		switch (a) {
			case MesmeraBoss.ACTION_LANCE -> { // two fingers to the temple, then pointed
				float out = Mth.clamp((since - 12) / 4f, 0f, 1f);
				m.rightArm.xRot = Mth.lerp(out, -2.4f, -1.6f);
				m.rightArm.yRot = Mth.lerp(out, -0.6f, 0f);
				m.head.xRot = Mth.lerp(out, 0.3f, 0f);
			}
			case MesmeraBoss.ACTION_PUPPET -> { // hands up, fingers working strings
				m.rightArm.xRot = -2.0f + Mth.sin(age * 0.5f) * 0.25f;
				m.leftArm.xRot = -2.0f + Mth.cos(age * 0.5f) * 0.25f;
				m.rightArm.zRot = 0.3f;
				m.leftArm.zRot = -0.3f;
			}
			case MesmeraBoss.ACTION_MIRROR -> { // arms crossed over the chest, then flung out
				float open = Mth.clamp(since / 10f, 0f, 1f);
				m.rightArm.xRot = -1.2f;
				m.leftArm.xRot = -1.2f;
				m.rightArm.yRot = Mth.lerp(open, 0.8f, -0.6f);
				m.leftArm.yRot = Mth.lerp(open, -0.8f, 0.6f);
			}
			case MesmeraBoss.ACTION_CRUSH -> { // both hands to the temples, head bowed
				m.rightArm.xRot = Mth.lerp(t, m.rightArm.xRot, -2.6f);
				m.leftArm.xRot = Mth.lerp(t, m.leftArm.xRot, -2.6f);
				m.rightArm.zRot = -0.5f;
				m.leftArm.zRot = 0.5f;
				m.head.xRot = 0.5f;
			}
			default -> { // poised
				m.leftArm.xRot = -0.4f;
				m.leftArm.yRot = 0.5f;
			}
		}
	}

	public static void subjectZero(Model<SubjectZeroBoss> m, SubjectZeroBoss e, byte a, float t, float since, float age) {
		switch (a) {
			case SubjectZeroBoss.ACTION_SLAM -> { // arms high on the leap, smashed down on landing
				boolean landing = !e.onGround() && e.getDeltaMovement().y < 0;
				m.rightArm.xRot = landing ? -0.4f : -3.0f;
				m.leftArm.xRot = landing ? -0.4f : -3.0f;
				m.crouching = since < 10;
			}
			case SubjectZeroBoss.ACTION_DRAIN -> { // a claw held out, drawing
				m.rightArm.xRot = -1.5f + Mth.sin(age * 0.8f) * 0.08f;
				m.leftArm.xRot = -0.6f;
				m.head.xRot = 0.2f;
			}
			case SubjectZeroBoss.ACTION_WAVE -> { // fists punched into the floor
				float down = Mth.clamp((since - 10) / 4f, 0f, 1f);
				m.rightArm.xRot = Mth.lerp(down, -2.6f, 0.2f);
				m.leftArm.xRot = Mth.lerp(down, -2.6f, 0.2f);
				m.crouching = down > 0.5f;
			}
			case SubjectZeroBoss.ACTION_OVERLOAD -> { // arms spread, back arched, shaking
				float shake = Mth.sin(age * 2.5f) * 0.1f;
				m.rightArm.zRot = 1.0f + shake;
				m.leftArm.zRot = -1.0f - shake;
				m.rightArm.xRot = -0.5f;
				m.leftArm.xRot = -0.5f;
				m.head.xRot = -0.8f;
				m.body.xRot = -0.15f;
			}
			default -> { // the hunched, heavy walk
				if (e.isAggressive()) {
					AnimationUtils.animateZombieArms(m.leftArm, m.rightArm, true, m.attackTime, age);
				}
				m.head.xRot += 0.15f;
			}
		}
	}
}
