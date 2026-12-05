package com.projecthero.mod.client.arthur;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.arthur.ArthurConfig;
import com.projecthero.mod.arthur.ArthurMoves;
import com.projecthero.mod.arthur.data.ArthurState;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.client.darkseid.BeamDraw;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Arthur Pendragon's light, drawn from the synced state so every player sees everyone's:
 * <ul>
 *   <li><b>Excalibur</b> (Shift+Z): charging, a column of gold light rising from the raised sword; firing, a huge gold-white beam from
 *   the sword hand with a soft gold glow, swelling in over a few ticks (wider at the Full Release).</li>
 *   <li><b>Rhongomyniad</b> (Z): charging, a white-blue flare at the hand; firing, a narrower white-blue lance with a spiral of light.</li>
 * </ul>
 * Each client ray-casts the far end along the shooter's interpolated look. Hidden while locked in a beam clash
 * ({@link BeamClashClient#hides}).
 */
public final class ArthurBeamRenderer {
	private record Ribbon(Vec3 a, Vec3 b, float widthA, float widthB, int rgb, float alphaA, float alphaB, boolean glow) {
	}

	private ArthurBeamRenderer() {
	}

	static void render(WorldRenderContext context) {
		Minecraft client = Minecraft.getInstance();
		ClientLevel level = client.level;
		PoseStack poseStack = context.matrixStack();
		MultiBufferSource consumers = context.consumers();
		if (level == null || poseStack == null || consumers == null) {
			return;
		}
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		List<Ribbon> ribbons = new ArrayList<>();
		long now = level.getGameTime();
		for (Player player : level.players()) {
			ArthurState s = Arthur.peek(player);
			if (s == null || !s.hasPower) {
				continue;
			}
			boolean hidden = BeamClashClient.hides(player);
			boolean firstPerson = player == client.getCameraEntity() && client.options.getCameraType().isFirstPerson();
			Vec3 dir = player.getViewVector(partial);
			Vec3 from = hand(player, partial, firstPerson);
			float time = now + partial;
			if (s.excaliburStart > 0L) {
				float t = Mth.clamp((now - s.excaliburStart + partial) / ArthurConfig.EXCALIBUR_CHARGE, 0f, 1f);
				Vec3 base = player.getPosition(partial).add(0, player.getBbHeight() + 0.3, 0);
				Vec3 top = base.add(0, 2 + 14 * t, 0);
				ribbons.add(new Ribbon(base, top, 0.6f + 0.9f * t, 0.2f, 0xFFC840, 0.45f, 0.0f, true));
				ribbons.add(new Ribbon(base, top, 0.18f + 0.25f * t, 0.05f, 0xFFF6D8, 0.9f, 0.1f, false));
			}
			if (s.excaliburFireStart > 0L && !hidden) {
				float swell = Mth.clamp((now - s.excaliburFireStart + partial) / 6f, 0f, 1f);
				int seals = s.excaliburSeals;
				Vec3 end = ray(level, player, from, dir, ArthurMoves.excaliburRange(seals));
				float w = (float) ArthurMoves.excaliburWidth(seals) * swell;
				float flicker = 0.9f + 0.1f * Mth.sin(time * 1.7f);
				ribbons.add(new Ribbon(from, end, w * 1.5f, w * 1.9f, 0xFFB830, 0.35f * flicker, 0.25f, true));
				ribbons.add(new Ribbon(from, end, w * 0.9f, w * 1.1f, 0xFFD45A, 0.55f, 0.45f, true));
				ribbons.add(new Ribbon(from, end, w * 0.4f, w * 0.5f, 0xFFF6D8, 0.95f, 0.85f, false));
			}
			if (s.lanceStart > 0L && !firstPerson) {
				float t = Mth.clamp((now - s.lanceStart + partial) / ArthurConfig.LANCE_CHARGE, 0f, 1f);
				float size = 0.1f + 0.25f * t;
				Vec3 up = new Vec3(0, 1, 0);
				ribbons.add(new Ribbon(from.subtract(up.scale(size)), from.add(up.scale(size)), size, size, 0xBFE4FF, 0.5f, 0.5f, true));
			}
			if (s.lanceFireStart > 0L && !hidden) {
				Vec3 end = ray(level, player, from, dir, ArthurMoves.lanceRange(player));
				float w = (float) ArthurConfig.LANCE_WIDTH;
				ribbons.add(new Ribbon(from, end, w * 0.9f, w * 0.7f, 0x8CC8FF, 0.4f, 0.3f, true));
				ribbons.add(new Ribbon(from, end, w * 0.3f, w * 0.25f, 0xF4FAFF, 0.95f, 0.9f, false));
				// a spiral of light round the lance
				Vec3 right = dir.cross(new Vec3(0, 1, 0));
				right = right.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : right.normalize();
				Vec3 up = right.cross(dir).normalize();
				double len = from.distanceTo(end);
				Vec3 prev = null;
				for (double d = 0; d < len; d += 0.6) {
					double a = d * 1.3 - time * 0.6;
					Vec3 at = from.add(dir.scale(d)).add(right.scale(Math.cos(a) * w * 0.55)).add(up.scale(Math.sin(a) * w * 0.55));
					if (prev != null) {
						ribbons.add(new Ribbon(prev, at, 0.07f, 0.07f, 0xDDF0FF, 0.8f, 0.8f, false));
					}
					prev = at;
				}
			}
		}
		if (ribbons.isEmpty()) {
			return;
		}
		Camera camera = context.camera();
		Vec3 cam = camera.getPosition();
		poseStack.pushPose();
		poseStack.translate(-cam.x, -cam.y, -cam.z);
		PoseStack.Pose pose = poseStack.last();
		VertexConsumer glow = consumers.getBuffer(RenderType.debugQuads());
		for (Ribbon r : ribbons) {
			if (r.glow()) {
				BeamDraw.segment(glow, pose, r.a(), r.b(), cam, r.widthA(), r.widthB(), r.rgb(), r.alphaA(), r.alphaB());
			}
		}
		VertexConsumer core = consumers.getBuffer(RenderType.lightning());
		for (Ribbon r : ribbons) {
			if (!r.glow()) {
				BeamDraw.segment(core, pose, r.a(), r.b(), cam, r.widthA(), r.widthB(), r.rgb(), r.alphaA(), r.alphaB());
			}
		}
		poseStack.popPose();
	}

	/** The sword hand (in first person a little lower and further out, so the beam doesn't fill the screen). */
	private static Vec3 hand(Player player, float partial, boolean firstPerson) {
		Vec3 eye = player.getEyePosition(partial);
		Vec3 dir = player.getViewVector(partial);
		Vec3 right = dir.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : right.normalize();
		return firstPerson ? eye.add(0, -0.5, 0).add(right.scale(0.35)).add(dir.scale(1.2))
				: eye.add(0, -0.35, 0).add(right.scale(0.3)).add(dir.scale(0.6));
	}

	private static Vec3 ray(ClientLevel level, Player player, Vec3 from, Vec3 dir, double range) {
		Vec3 to = from.add(dir.scale(range));
		BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
	}
}
