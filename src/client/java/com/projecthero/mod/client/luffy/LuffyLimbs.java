package com.projecthero.mod.client.luffy;

import com.projecthero.mod.luffy.Luffy;
import com.projecthero.mod.luffy.LuffyGear;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.7 Luffy, client: the Gear bodies. The stretched limbs are not drawn here any more: since the rework every stretch goes
 * through the Elasticity renderer ({@code ElasticityClient.applyLimbs}, fed by {@code LuffyLook} on the server), which aims the limb
 * at the exact point the blow lands. {@link #apply} (from {@code HumanoidModelMixin}, after the move poses and before the Elasticity limbs, so a stretch still ends on its target) reshapes the solid player model for the Gear: Boundman a bulky top-heavy fighter, Snakeman long and lean,
 * Tankman round, Gear 5 a loose cartoon sway; and the big head of the shrunk lockout.
 */
public final class LuffyLimbs {
	private LuffyLimbs() {
	}

	/** Nothing is kept per player any more (the limb state is synced); kept for the disconnect hook. */
	public static void reset() {
	}

	public static void apply(Player p, HumanoidModel<?> m) {
		if (!Luffy.hasPower(p)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		float t = p.tickCount + mc.getTimer().getGameTimeDeltaPartialTick(false);
		boolean fp = com.projecthero.mod.client.ironman.IronManFlightPose.firstPersonHand;
		LuffyGear g = Luffy.gear(p);
		switch (g) {
			case BOUNDMAN -> {
				// a puffed-up top: barrel chest, huge forearms, thick legs (he bounces on the spot)
				float breathe = 1f + 0.04f * Mth.sin(t * 0.5f);
				m.body.xScale *= 1.6f * breathe;
				m.body.zScale *= 1.7f * breathe;
				m.body.yScale *= 1.05f;
				if (!fp) {
					m.rightArm.x -= 2.5f;
					m.leftArm.x += 2.5f;
				}
				for (ModelPart arm : new ModelPart[] { m.rightArm, m.leftArm }) {
					arm.xScale *= 1.8f;
					arm.zScale *= 1.8f;
				}
				for (ModelPart leg : new ModelPart[] { m.rightLeg, m.leftLeg }) {
					leg.xScale *= 1.25f;
					leg.zScale *= 1.25f;
				}
				m.head.y += 0.5f;
			}
			case SNAKEMAN -> {
				// lean and long: a narrow body, thin arms that sway
				m.body.xScale *= 0.85f;
				m.body.zScale *= 0.9f;
				m.body.yScale *= 1.06f;
				for (ModelPart arm : new ModelPart[] { m.rightArm, m.leftArm }) {
					arm.xScale *= 0.9f;
					arm.zScale *= 0.9f;
				}
				if (!fp) {
					m.rightArm.x += 0.4f;
					m.leftArm.x -= 0.4f;
					m.rightArm.zRot += Mth.sin(t * 0.35f) * 0.1f;
					m.leftArm.zRot -= Mth.sin(t * 0.35f) * 0.1f;
				}
			}
			case TANKMAN -> {
				// round as a ball: a huge belly, stubby limbs pushed out to its sides
				float breathe = 1f + 0.05f * Mth.sin(t * 0.4f);
				m.body.xScale *= 2.4f * breathe;
				m.body.zScale *= 2.8f * breathe;
				m.body.yScale *= 1.1f;
				if (!fp) {
					m.rightArm.x -= 5.5f;
					m.leftArm.x += 5.5f;
				}
				for (ModelPart limb : new ModelPart[] { m.rightArm, m.leftArm, m.rightLeg, m.leftLeg }) {
					limb.xScale *= 1.4f * breathe;
					limb.zScale *= 1.4f * breathe;
				}
				m.rightLeg.x -= 1.5f;
				m.leftLeg.x += 1.5f;
			}
			case GEAR5 -> {
				// cartoon rubber: a loose, bouncy sway
				if (!fp) {
					m.rightArm.zRot += Mth.sin(t * 0.3f) * 0.18f;
					m.leftArm.zRot -= Mth.sin(t * 0.3f + 1f) * 0.18f;
				}
				m.head.yScale *= 1f + 0.04f * Mth.sin(t * 0.25f);
				m.body.yRot += Mth.sin(t * 0.2f) * 0.06f;
			}
			default -> {
			}
		}
		if (Luffy.shrunk(p)) {
			m.head.xScale *= 1.25f;
			m.head.yScale *= 1.25f;
			m.head.zScale *= 1.25f;
		}
		if (m instanceof net.minecraft.client.model.PlayerModel<?> pm) {
			pm.jacket.copyFrom(m.body);
			pm.rightSleeve.copyFrom(m.rightArm);
			pm.leftSleeve.copyFrom(m.leftArm);
			pm.rightPants.copyFrom(m.rightLeg);
			pm.leftPants.copyFrom(m.leftLeg);
		}
		m.hat.copyFrom(m.head);
	}
}
