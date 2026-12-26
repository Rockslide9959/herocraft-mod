package com.projecthero.mod.client.omnitrix.alien.eyeguy;

import com.projecthero.mod.client.eyebeam.EyeBeamFx;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.mutation.pyro.PyroDraw;
import com.projecthero.mod.client.omnitrix.OmnitrixRenderers;
import com.projecthero.mod.client.omnitrix.alien.brainstorm.BrainstormFx;
import com.projecthero.mod.omnitrix.alien.eyeguy.EyeGuyKit;
import com.projecthero.mod.omnitrix.entity.AlienProjectileEntity;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.3 Eye Guy's beams, drawn since v0.18.11 by the shared eye-beam look ({@link EyeBeamFx}, the solid beam of Heat Vision) in each
 * one's own colour: from the eye that fired it to where it struck. The plain beams leave his eyes; each Laser Volley beam leaves one of
 * six eyes round his body (shoulders, chest, forearms); Thermal Shock one frosty and one burning beam from the two eyes on his chest; the
 * Chest Eye Beam the great eye in his chest, and while it charges a ball of light swells there. That one is drawn from his synced pose
 * (its 36-block reach would put a carrier entity outside low entity render distances).
 */
public final class EyeGuyFx {
	private EyeGuyFx() {
	}

	private static boolean registered;

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		OmnitrixRenderers.projectileLook("eye_guy_beam", (e, partial, pose, buffers) -> beam(e, partial, pose, buffers, -1));
		for (int i = 0; i < EyeGuyKit.VOLLEY_EYES; i++) {
			int eye = i;
			OmnitrixRenderers.projectileLook("eye_guy_volley_" + i, (e, partial, pose, buffers) -> beam(e, partial, pose, buffers, eye));
		}
		// v0.17.4: the held beams (Sweeping Laser; Thermal Shock's ice and fire) -- steady while their carriers live, hidden in a beam clash
		OmnitrixRenderers.projectileLook("eye_guy_sweep", (e, partial, pose, buffers) -> held(e, partial, pose, buffers, -1));
		OmnitrixRenderers.projectileLook("eye_guy_sweep_ice", (e, partial, pose, buffers) -> held(e, partial, pose, buffers, 0));
		OmnitrixRenderers.projectileLook("eye_guy_sweep_fire", (e, partial, pose, buffers) -> held(e, partial, pose, buffers, 1));
		WorldRenderEvents.AFTER_ENTITIES.register(EyeGuyFx::world);
	}

	/** A held beam (Sweeping Laser; Thermal Shock's ice and fire): steady along his look while its carrier lives. */
	private static void held(AlienProjectileEntity e, float partial, PoseStack pose, MultiBufferSource buffers, int eye) {
		if (!(e.getOwner() instanceof Player owner) || com.projecthero.mod.client.beamclash.BeamClashClient.hides(owner)) {
			return;
		}
		Vec3 at = owner.getEyePosition(partial), dir = owner.getViewVector(partial);
		EyeBeamFx.Hit hit = EyeBeamFx.ray(owner.level(), owner, at, dir, eye < 0 ? EyeGuyKit.SWEEP_RANGE : EyeGuyKit.BEAM_RANGE, true);
		EyeBeamFx.from(e, 0, owner, look(e.colour()), new Vec3[] { origin(owner, partial, eye) }, screen(eye), hit, e.size() * 10f, 1f);
	}

	/** A beam's look by its colour: the ice one frosts, the fire one burns, the rest are light of their own colour. */
	private static EyeBeamFx.Style look(int rgb) {
		return switch (rgb & 0xFFFFFF) {
			case EyeGuyKit.ICE -> EyeBeamFx.ICE;
			case EyeGuyKit.FIRE -> EyeBeamFx.SOLAR_HOT;
			default -> EyeBeamFx.coloured(rgb);
		};
	}

	/** Where a beam comes in from in his own first-person view: over his brow, or from the side its eye is on. */
	private static double[][] screen(int eye) {
		if (eye < 0) {
			return EyeBeamFx.SCREEN_TOP;
		}
		return eye == 99 ? EyeBeamFx.SCREEN_BOTTOM : BODY_EYES[Math.min(5, eye)];
	}

	private static final double[][][] BODY_EYES = { { { 0.7, -1.3 } }, { { -0.7, -1.3 } }, { { 1.3, -0.1 } }, { { -1.3, -0.1 } }, { { 1.3, -0.75 } }, { { -1.3, -0.75 } } };

	private static boolean ownView(Player p) {
		Minecraft mc = Minecraft.getInstance();
		return p == mc.player && mc.options.getCameraType().isFirstPerson();
	}

	/** {@code p}'s body frame: forward and right on the ground plane (body yaw). */
	private static Vec3[] frame(Player p, float partial) {
		float yaw = Mth.lerp(partial, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
		return new Vec3[] { new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw)) };
	}

	/** Where a beam leaves him: his eyes (-1), body eye 0..5, or the chest eye (99). */
	public static Vec3 origin(Player p, float partial, int eye) {
		if (eye == 99 && ownView(p)) {
			// in his own view, from just under the screen's centre (the eyes are behind the camera)
			Vec3 look = p.getViewVector(partial);
			return p.getEyePosition(partial).add(look.scale(0.9)).subtract(0, 0.45, 0);
		}
		float s = p.getScale();
		Vec3 base = p.getPosition(partial);
		Vec3[] fr = frame(p, partial);
		Vec3 fwd = fr[0], right = fr[1];
		if (eye < 0) {
			return p.getEyePosition(partial).add(p.getViewVector(partial).scale(0.3 * s));
		}
		if (eye == 99) {
			return base.add(0, 1.1 * s, 0).add(fwd.scale(0.2 * s));
		}
		// the body eyes: left / right chest, the shoulders, the forearms (+x is his right)
		double[][] at = { { 0.14, 1.28, 0.17 }, { -0.14, 1.28, 0.17 }, { 0.36, 1.42, 0.05 }, { -0.36, 1.42, 0.05 }, { 0.38, 0.92, 0.1 }, { -0.38, 0.92, 0.1 } };
		double[] q = at[Math.max(0, Math.min(5, eye))];
		return base.add(right.scale(q[0] * s)).add(0, q[1] * s, 0).add(fwd.scale(q[2] * s));
	}

	private static void beam(AlienProjectileEntity e, float partial, PoseStack pose, MultiBufferSource buffers, int eye) {
		if (!(e.getOwner() instanceof Player owner)) {
			return;
		}
		Vec3 from = origin(owner, partial, eye);
		Vec3 to = e.getPosition(partial);
		// there at once, holds, and fades
		float life = 8f, k = Mth.clamp(1f - (e.tickCount + partial - life * 0.6f) / (life * 0.4f), 0f, 1f);
		if (k > 0f && to.distanceToSqr(from) > 1.0e-4) {
			EyeBeamFx.from(e, 0, owner, look(e.colour()).timed(1f, 3f), new Vec3[] { from }, screen(eye), EyeBeamFx.faceAt(to, to.subtract(from).normalize()),
					e.size() * 10f, k);
		}
	}

	/** The chest eye's charge: a ball of light swelling in his chest, motes drawn in to it. */
	private static void world(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || context.consumers() == null || context.matrixStack() == null) {
			return;
		}
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		for (var pl : mc.level.players()) {
			if (!(pl instanceof AbstractClientPlayer p) || !EyeGuyKit.isEyeGuy(p) || p.isInvisible()) {
				continue;
			}
			megaBeam(p, partial);
			float k = EyeGuyKit.megaCharge(p, partial);
			if (k <= 0f) {
				continue;
			}
			PoseStack pose = context.matrixStack();
			Vec3 at = origin(p, partial, 99);
			Vec3 cam = BrainstormFx.cam();
			float age = p.tickCount + partial;
			float r = (ownView(p) ? 0.05f + 0.1f * k : 0.08f + 0.17f * k) * (1f + Mth.sin(age * 1.6f) * 0.08f);
			pose.pushPose();
			pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
			PyroDraw.sphere(pose, PyroDraw.additive(context.consumers()), r, 0xFFFFFFF0, PyroDraw.dim(EyeGuyKit.MEGA, 0.9f), 0.12f, age, PyroDraw.FULL);
			pose.popPose();
			// rays converging on it
			java.util.Random rnd = new java.util.Random(p.getId() * 31L + p.level().getGameTime() / 2);
			for (int i = 0; i < 2 + (int) (k * 4); i++) {
				Vec3 out = new Vec3(rnd.nextDouble() - 0.5, rnd.nextDouble() - 0.5, rnd.nextDouble() - 0.5).normalize().scale(ownView(p) ? 0.5 : 1.0 + rnd.nextDouble());
				List<Vec3> pts = List.of(at.add(out).subtract(cam), at.subtract(cam));
				PyroDraw.ribbon(pose, PyroDraw.additive(context.consumers()), pts, s -> 0.03 + 0.03 * s, s -> PyroDraw.dim(EyeGuyKit.MEGA, (float) (0.2 + 0.6 * s) * k));
			}
		}
	}

	/** The Chest Eye Beam (14 ticks from the ANIM_MEGA pose): from the chest eye along his look, out to the first block (36 blocks). */
	private static void megaBeam(AbstractClientPlayer p, float partial) {
		var st = com.projecthero.mod.omnitrix.Omnitrix.state(p);
		if (st.animId != EyeGuyKit.ANIM_MEGA) {
			return;
		}
		float age = p.level().getGameTime() + partial - st.animStart;
		float life = 14f;
		if (age < 0f || age > life) {
			return;
		}
		float k = Mth.clamp(1f - (age - life * 0.5f) / (life * 0.5f), 0f, 1f);
		if (k <= 0f || com.projecthero.mod.client.beamclash.BeamClashClient.hides(p)) {
			return;
		}
		EyeBeamFx.Hit hit = EyeBeamFx.ray(p.level(), p, p.getEyePosition(partial), p.getViewVector(partial), EyeGuyKit.MEGA_RANGE, false);
		EyeBeamFx.from(p, 9, p, EyeBeamFx.coloured(EyeGuyKit.MEGA).timed(2f, 3f), new Vec3[] { origin(p, partial, 99) }, EyeBeamFx.SCREEN_BOTTOM, hit, 4.2f, k);
	}
}
