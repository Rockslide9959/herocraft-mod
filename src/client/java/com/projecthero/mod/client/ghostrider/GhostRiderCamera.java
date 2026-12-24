package com.projecthero.mod.client.ghostrider;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.ghostrider.data.GhostRiderState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the Penance Stare's camera, for the Rider himself only: from the side as he lifts it, closing in on its eyes as they burn.
 * Worked out from his synced state every frame and never written into any option, so the view is his own again the frame the stare
 * ends, however it ends.
 */
public final class GhostRiderCamera {
	/** The stare ({@code stareAt}) that was seen to lift its victim: the camera keeps its place when he throws it off. */
	private static long liftedAt = Long.MIN_VALUE;

	private GhostRiderCamera() {
	}

	/** Has the stare got the local player's camera? */
	public static boolean active() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p != null && p.isAlive() && GhostRiderVictims.stared(p) != null;
	}

	/** Is this the local player seen through his own eyes (no camera of ours running)? */
	static boolean firstPerson(Player p) {
		Minecraft mc = Minecraft.getInstance();
		return p == mc.player && mc.options.getCameraType().isFirstPerson() && !active();
	}

	/** Position, yaw, pitch; or null when the view is his own. */
	public static double @Nullable [] view(Player p, float partial) {
		if (p != Minecraft.getInstance().player || !p.isAlive()) {
			return null;
		}
		LivingEntity t = GhostRiderVictims.stared(p);
		GhostRiderState s = GhostRiderMotion.state(p);
		if (t == null || s == null) {
			return null;
		}
		float age = p.level().getGameTime() - s.stareAt + partial;
		Vec3 feet = p.getPosition(partial), eye = p.getEyePosition(partial);
		Vec3 f = Vec3.directionFromRotation(0f, p.getViewYRot(partial));
		// the side away from the arm that holds it
		Vec3 r = new Vec3(-f.z, 0, f.x).scale(p.getMainArm() == HumanoidArm.RIGHT ? -1 : 1);
		float k = GhostRiderMotion.smooth((age - 5f) / 20f);
		Vec3 pos, look;
		if (s.stareLift) {
			liftedAt = s.stareAt;
		}
		if (s.stareLift || liftedAt == s.stareAt) {
			Vec3 eyes = com.projecthero.mod.ghostrider.GhostRiderJudgement.gripSpot(p, t).subtract(p.position()).add(feet).add(0, t.getEyeHeight(), 0);
			Vec3 a = feet.add(r.scale(2.5)).add(f.scale(0.1)).add(0, 1.55, 0), b = feet.add(r.scale(1.3)).add(f.scale(-0.2)).add(0, 1.95, 0);
			pos = a.lerp(b, k);
			look = eye.lerp(eyes, 0.55 + 0.4 * k);
		} else {
			Vec3 eyes = t.getEyePosition(partial);
			Vec3 a = feet.add(r.scale(1.5)).add(f.scale(-2.4)).add(0, 2.1, 0), b = feet.add(r.scale(0.9)).add(f.scale(-1.1)).add(0, 1.95, 0);
			pos = a.lerp(b, k);
			look = eyes;
		}
		// never through a wall
		HitResult hit = p.level().clip(new ClipContext(eye, pos, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
		if (hit.getType() != HitResult.Type.MISS) {
			Vec3 d = hit.getLocation().subtract(eye);
			pos = eye.add(d.scale(Math.max(0.0, 1.0 - 0.2 / Math.max(0.2, d.length()))));
		}
		Vec3 d = look.subtract(pos);
		double yaw = Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG - 90.0, pitch = -Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG;
		return new double[] { pos.x, pos.y, pos.z, yaw, pitch };
	}
}
