package com.projecthero.mod.client.ultron;

import com.projecthero.mod.ultron.entity.UltronDroneEntity;
import com.projecthero.mod.ultron.entity.UltronHeavyEntity;
import com.projecthero.mod.ultron.entity.UltronHijackerEntity;
import com.projecthero.mod.ultron.entity.UltronLancerEntity;
import com.projecthero.mod.ultron.entity.UltronPrimeEntity;
import com.projecthero.mod.ultron.entity.UltronRobot;
import com.projecthero.mod.ultron.entity.UltronSentinelDroneEntity;
import com.projecthero.mod.ultron.entity.UltronSentryEntity;
import com.projecthero.mod.ultron.entity.UltronSniperEntity;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * v0.15.12: the player model, posed from each robot's synced action ({@link UltronRobot#action}): the flyers (drones,
 * Prime) hang with their legs trailing and raise a palm to fire; the Sentinel Drone claws; the Heavy throws both arms up
 * for its barrage and stamps; the Sniper Frame shoulders an invisible rifle; Prime spreads, pulls, punches and dives; the
 * Sentry raises both fists, charges its chest and staggers. Anything EMP-stunned sags with its head lolling. The skin's
 * outer layer is re-copied after posing so it follows.
 */
public class UltronModel extends PlayerModel<UltronRobot> {
	public UltronModel(ModelPart root, boolean slim) {
		super(root, slim);
	}

	@Override
	public void setupAnim(UltronRobot e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
		boolean flyer = e instanceof UltronDroneEntity || e instanceof UltronPrimeEntity
				|| e instanceof com.projecthero.mod.ultron.contagion.entity.UltronOmegaEntity;
		this.crouching = false;
		super.setupAnim(e, flyer ? 0f : limbSwing, flyer ? 0f : limbSwingAmount, age, headYaw, headPitch);
		float hx = head.xRot;
		float hy = head.yRot;
		byte action = e.action();
		if (flyer && !e.isDeadOrDying()) {
			// hanging in the air: legs together and trailing, arms a little out, a slow bob of the limbs
			float bob = Mth.sin(age * 0.12f) * 0.06f;
			rightLeg.xRot = 0.25f + bob;
			leftLeg.xRot = 0.18f - bob;
			rightLeg.yRot = 0;
			leftLeg.yRot = 0;
			rightArm.xRot = 0.15f;
			leftArm.xRot = 0.15f;
			rightArm.zRot = 0.18f + bob;
			leftArm.zRot = -0.18f - bob;
		}
		if (e.isStunned()) {
			head.zRot = Mth.sin(age * 0.6f) * 0.3f;
			head.xRot = 0.5f;
			rightArm.xRot = 0.3f;
			leftArm.xRot = 0.3f;
			rightArm.zRot = 0.05f;
			leftArm.zRot = -0.05f;
		} else if (e instanceof UltronDroneEntity) {
			if (action == UltronRobot.ACTION_AIM) {
				aimRight(hx, hy);
			}
		} else if (e instanceof UltronSentinelDroneEntity) {
			if (action == UltronRobot.ACTION_AIM) {
				float s = Mth.sin(age * 0.9f) * 0.5f;
				rightArm.xRot = -1.4f + s;
				leftArm.xRot = -1.4f - s;
				rightArm.zRot = -0.2f;
				leftArm.zRot = 0.2f;
			}
		} else if (e instanceof UltronHeavyEntity) {
			if (action == UltronHeavyEntity.ACTION_BARRAGE) {
				rightArm.xRot = -2.7f;
				leftArm.xRot = -2.7f;
				rightArm.zRot = 0.35f;
				leftArm.zRot = -0.35f;
			} else if (action == UltronHeavyEntity.ACTION_STOMP) {
				rightLeg.xRot = -0.9f;
				rightArm.xRot = 0.6f;
				leftArm.xRot = 0.6f;
				rightArm.zRot = 0.5f;
				leftArm.zRot = -0.5f;
			}
		} else if (e instanceof UltronSniperEntity) {
			if (action == UltronRobot.ACTION_AIM) {
				aimRight(hx, hy);
				leftArm.xRot = -Mth.HALF_PI + hx;
				leftArm.yRot = hy + 0.5f;
				leftArm.zRot = 0;
			}
		} else if (e instanceof UltronPrimeEntity) {
			posePrime(action, hx, hy, age);
		} else if (e instanceof UltronSentryEntity) {
			poseSentry(action, age);
		} else if (e instanceof UltronLancerEntity) {
			poseLancer(action, age);
		} else if (e instanceof UltronHijackerEntity) {
			poseHijacker(action, age, limbSwingAmount);
		} else if (e instanceof com.projecthero.mod.ultron.contagion.entity.UltronGruntEntity) {
			if (action == UltronRobot.ACTION_AIM && attackTime <= 0f) {
				// v0.18.4: fists up, a boxer's guard, swaying
				float s = Mth.sin(age * 0.35f) * 0.08f;
				rightArm.xRot = -1.1f + s;
				leftArm.xRot = -1.25f - s;
				rightArm.yRot = -0.35f;
				leftArm.yRot = 0.35f;
			}
		} else if (e instanceof com.projecthero.mod.ultron.contagion.entity.UltronEnforcerEntity) {
			poseEnforcer(action, age);
		} else if (e instanceof com.projecthero.mod.ultron.contagion.entity.UltronOmegaEntity) {
			poseOmega(com.projecthero.mod.ultron.contagion.OmegaAnims.clip(action), hx, hy, age);
		}
		// v0.16.1: the Sentry's right forearm is away as a Fist Rocket
		boolean armGone = e instanceof UltronSentryEntity s && s.armOut();
		rightArm.visible = !armGone;
		leftSleeve.copyFrom(leftArm);
		rightSleeve.copyFrom(rightArm);
		leftPants.copyFrom(leftLeg);
		rightPants.copyFrom(rightLeg);
		jacket.copyFrom(body);
		hat.copyFrom(head);
		rightSleeve.visible = rightArm.visible;
	}

	/** v0.16.1: the Lancer -- shield arm (left) held across the front, lance arm (right) low and forward; wind-up and thrust. */
	private void poseLancer(byte action, float age) {
		leftArm.xRot = -1.05f;
		leftArm.yRot = 0.45f;
		leftArm.zRot = 0.1f;
		switch (action) {
			case UltronLancerEntity.ACTION_WINDUP -> {
				rightArm.xRot = 0.55f;
				rightArm.yRot = -0.2f;
				rightArm.zRot = 0.25f;
				body.yRot = -0.25f;
			}
			case UltronLancerEntity.ACTION_LUNGE -> {
				rightArm.xRot = -Mth.HALF_PI - 0.05f;
				rightArm.yRot = 0.05f;
				rightArm.zRot = 0f;
				body.yRot = 0.15f;
				leftArm.xRot = -0.7f;
			}
			default -> {
				rightArm.xRot = -0.55f + Mth.sin(age * 0.1f) * 0.03f;
				rightArm.yRot = -0.1f;
				rightArm.zRot = 0.05f;
			}
		}
	}

	/** v0.18.4: the Enforcer -- both fists high over its head for the slam (shaking harder as it charges), then driven into the ground. */
	private void poseEnforcer(byte action, float age) {
		if (action == com.projecthero.mod.ultron.contagion.entity.UltronEnforcerEntity.ACTION_WINDUP) {
			float shake = Mth.sin(age * 2.1f) * 0.05f;
			rightArm.xRot = -2.9f + shake;
			leftArm.xRot = -2.9f - shake;
			rightArm.yRot = 0f;
			leftArm.yRot = 0f;
			rightArm.zRot = -0.12f;
			leftArm.zRot = 0.12f;
			body.xRot = -0.08f;
			head.xRot = -0.2f;
			rightLeg.xRot = 0.12f;
			leftLeg.xRot = -0.12f;
		} else if (action == com.projecthero.mod.ultron.contagion.entity.UltronEnforcerEntity.ACTION_SLAM) {
			rightArm.xRot = -0.55f;
			leftArm.xRot = -0.55f;
			rightArm.yRot = 0.25f;
			leftArm.yRot = -0.25f;
			rightArm.zRot = 0.1f;
			leftArm.zRot = -0.1f;
			body.xRot = 0.2f;
			head.xRot = 0.35f;
			rightLeg.xRot = -0.35f;
			leftLeg.xRot = 0.3f;
		}
	}

	/** v0.16.1: the Hijacker -- a low, arms-back sprint; latched, it hugs its victim. */
	private void poseHijacker(byte action, float age, float moving) {
		if (action == UltronHijackerEntity.ACTION_LATCH) {
			float s = Mth.sin(age * 0.9f) * 0.08f;
			rightArm.xRot = -2.0f + s;
			leftArm.xRot = -2.0f - s;
			rightArm.zRot = 0.45f;
			leftArm.zRot = -0.45f;
			rightLeg.xRot = -0.9f;
			leftLeg.xRot = -0.6f;
			head.xRot = 0.3f;
			return;
		}
		if (moving > 0.2f) {
			rightArm.xRot = 0.9f;
			leftArm.xRot = 0.9f;
			rightArm.zRot = 0.15f;
			leftArm.zRot = -0.15f;
		}
	}

	/**
	 * v0.18.5: Ultron Omega on the player model (was GeckoLib): one pose per move clip ({@code OmegaAnims}). Strike: a
	 * three-punch flurry; Blast: both palms thrust forward; Lattice: arms out level, head back; Siphon / Upload: arms raised,
	 * channelling; Split: arms flung wide; Override: pointing; Hurt: a flinch; Kneel / Disintegrate: slumped, legs folded;
	 * Self-destruct: curled up, shaking.
	 */
	private void poseOmega(String clip, float hx, float hy, float age) {
		if (clip == null) {
			return;
		}
		switch (clip) {
			case com.projecthero.mod.ultron.contagion.OmegaAnims.STRIKE -> {
				boolean right = ((int) (age / 5f)) % 2 == 0;
				rightArm.xRot = right ? -Mth.HALF_PI - 0.1f : 0.5f;
				leftArm.xRot = right ? 0.5f : -Mth.HALF_PI - 0.1f;
				rightArm.zRot = 0f;
				leftArm.zRot = 0f;
				body.yRot = right ? 0.3f : -0.3f;
			}
			case com.projecthero.mod.ultron.contagion.OmegaAnims.BLAST -> {
				rightArm.xRot = -Mth.HALF_PI + hx;
				leftArm.xRot = -Mth.HALF_PI + hx;
				rightArm.yRot = -0.15f;
				leftArm.yRot = 0.15f;
				rightArm.zRot = 0f;
				leftArm.zRot = 0f;
			}
			case com.projecthero.mod.ultron.contagion.OmegaAnims.LATTICE -> {
				rightArm.xRot = 0f;
				leftArm.xRot = 0f;
				rightArm.zRot = Mth.HALF_PI;
				leftArm.zRot = -Mth.HALF_PI;
				head.xRot = -0.35f;
			}
			case com.projecthero.mod.ultron.contagion.OmegaAnims.SIPHON, com.projecthero.mod.ultron.contagion.OmegaAnims.UPLOAD -> {
				float s = Mth.sin(age * 0.5f) * 0.08f;
				rightArm.xRot = -2.6f + s;
				leftArm.xRot = -2.6f - s;
				rightArm.zRot = 0.3f;
				leftArm.zRot = -0.3f;
				head.xRot = -0.4f;
			}
			case com.projecthero.mod.ultron.contagion.OmegaAnims.SPLIT -> {
				rightArm.xRot = -0.3f;
				leftArm.xRot = -0.3f;
				rightArm.zRot = 2.2f;
				leftArm.zRot = -2.2f;
			}
			case com.projecthero.mod.ultron.contagion.OmegaAnims.OVERRIDE -> aimRight(hx, hy);
			case com.projecthero.mod.ultron.contagion.OmegaAnims.HURT -> {
				head.xRot = 0.35f;
				body.xRot = 0.15f;
				rightArm.xRot = 0.4f;
				leftArm.xRot = 0.4f;
			}
			case com.projecthero.mod.ultron.contagion.OmegaAnims.KNEEL, com.projecthero.mod.ultron.contagion.OmegaAnims.DISINTEGRATE -> {
				head.xRot = 0.6f;
				rightArm.xRot = 0.2f;
				leftArm.xRot = 0.2f;
				rightArm.zRot = 0.1f;
				leftArm.zRot = -0.1f;
				rightLeg.xRot = -1.4f;
				leftLeg.xRot = 0.3f;
			}
			case com.projecthero.mod.ultron.contagion.OmegaAnims.SELF_DESTRUCT -> {
				float s = Mth.sin(age * 2.4f) * 0.06f;
				head.xRot = 0.7f + s;
				rightArm.xRot = -0.9f + s;
				leftArm.xRot = -0.9f - s;
				rightArm.yRot = 0.5f;
				leftArm.yRot = -0.5f;
				rightLeg.xRot = -0.6f;
				leftLeg.xRot = -0.6f;
			}
			default -> {
			}
		}
	}

	private void aimRight(float hx, float hy) {
		rightArm.xRot = -Mth.HALF_PI + hx;
		rightArm.yRot = hy - 0.1f;
		rightArm.zRot = 0;
	}

	private void posePrime(byte action, float hx, float hy, float age) {
		switch (action) {
			case UltronPrimeEntity.ACTION_BARRAGE -> {
				boolean right = ((int) (age / 3f)) % 2 == 0;
				if (right) {
					aimRight(hx, hy);
				} else {
					leftArm.xRot = -Mth.HALF_PI + hx;
					leftArm.yRot = hy + 0.1f;
					leftArm.zRot = 0;
				}
			}
			case UltronPrimeEntity.ACTION_TELEGRAPH, UltronPrimeEntity.ACTION_BEAM -> {
				rightArm.xRot = 0.4f;
				leftArm.xRot = 0.4f;
				rightArm.zRot = 0.7f;
				leftArm.zRot = -0.7f;
			}
			case UltronPrimeEntity.ACTION_SWARM -> {
				rightArm.xRot = -0.2f;
				leftArm.xRot = -0.2f;
				rightArm.zRot = 2.3f;
				leftArm.zRot = -2.3f;
			}
			case UltronPrimeEntity.ACTION_PULL -> {
				float s = Mth.sin(age * 1.2f) * 0.1f;
				rightArm.xRot = -Mth.HALF_PI + s;
				leftArm.xRot = -Mth.HALF_PI - s;
				rightArm.yRot = -0.3f;
				leftArm.yRot = 0.3f;
				rightArm.zRot = 0;
				leftArm.zRot = 0;
			}
			case UltronPrimeEntity.ACTION_PUNCH -> {
				rightArm.xRot = -Mth.HALF_PI - 0.1f;
				rightArm.yRot = 0.1f;
				rightArm.zRot = 0;
				leftArm.xRot = 0.6f;
			}
			case UltronPrimeEntity.ACTION_DIVE_UP -> {
				rightArm.xRot = -3.0f;
				leftArm.xRot = -3.0f;
				rightArm.zRot = 0.1f;
				leftArm.zRot = -0.1f;
				rightLeg.xRot = 0.05f;
				leftLeg.xRot = 0.05f;
			}
			case UltronPrimeEntity.ACTION_DIVE_DOWN -> {
				rightArm.xRot = -2.6f;
				leftArm.xRot = -2.6f;
				rightArm.zRot = -0.15f;
				leftArm.zRot = 0.15f;
				rightLeg.xRot = 0.5f;
				leftLeg.xRot = 0.5f;
			}
			case UltronPrimeEntity.ACTION_OVERCLOCK -> {
				// v0.16.1: fists clenched at his sides, head bowed, shaking with power
				float s = Mth.sin(age * 2.2f) * 0.05f;
				rightArm.xRot = 0.25f + s;
				leftArm.xRot = 0.25f - s;
				rightArm.zRot = 0.55f;
				leftArm.zRot = -0.55f;
				head.xRot = 0.45f;
			}
			case UltronPrimeEntity.ACTION_OVERRIDE -> aimRight(hx, hy); // v0.16.1: pointing at his mark
			default -> {
			}
		}
	}

	private void poseSentry(byte action, float age) {
		switch (action) {
			case UltronSentryEntity.ACTION_SLAM_UP -> {
				rightArm.xRot = -2.9f;
				leftArm.xRot = -2.9f;
				rightArm.zRot = 0.15f;
				leftArm.zRot = -0.15f;
			}
			case UltronSentryEntity.ACTION_SLAM -> {
				rightArm.xRot = -0.9f;
				leftArm.xRot = -0.9f;
				rightArm.zRot = -0.25f;
				leftArm.zRot = 0.25f;
			}
			case UltronSentryEntity.ACTION_CHARGE -> {
				float s = Mth.sin(age * 0.8f) * 0.06f;
				rightArm.xRot = 0.5f + s;
				leftArm.xRot = 0.5f - s;
				rightArm.zRot = 0.9f;
				leftArm.zRot = -0.9f;
				head.xRot = -0.25f;
			}
			case UltronSentryEntity.ACTION_CANNON -> {
				rightArm.xRot = 0.7f;
				leftArm.xRot = 0.7f;
				rightArm.zRot = 1.2f;
				leftArm.zRot = -1.2f;
				head.xRot = -0.35f;
			}
			case UltronSentryEntity.ACTION_RAIN -> {
				rightArm.xRot = -3.0f;
				rightArm.zRot = 0.2f;
			}
			case UltronSentryEntity.ACTION_STAGGER -> {
				head.zRot = Mth.sin(age * 0.5f) * 0.25f;
				head.xRot = 0.45f;
				rightArm.xRot = 0.35f;
				leftArm.xRot = 0.35f;
			}
			case UltronSentryEntity.ACTION_FIST -> {
				// v0.16.1: the right arm cocked back, then aimed out (it leaves at the end of the wind-up)
				rightArm.xRot = -Mth.HALF_PI;
				rightArm.yRot = -0.1f;
				rightArm.zRot = 0f;
				leftArm.xRot = 0.3f;
			}
			case UltronSentryEntity.ACTION_RECONSTRUCT -> {
				// v0.16.1: arms flung wide and up, head back -- calling the drones home
				float s = Mth.sin(age * 0.3f) * 0.08f;
				rightArm.zRot = 1.9f + s;
				leftArm.zRot = -1.9f - s;
				rightArm.xRot = -0.2f;
				leftArm.xRot = -0.2f;
				head.xRot = -0.4f;
			}
			default -> {
			}
		}
	}
}
