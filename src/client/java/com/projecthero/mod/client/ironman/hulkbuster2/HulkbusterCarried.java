package com.projecthero.mod.client.ironman.hulkbuster2;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ironman.extremis.SuitCarrierEntity;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterBuild;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterClip;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterMesh;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;

import org.joml.Matrix4f;

/**
 * v0.18.11 Extremis: the Hulkbuster V2 with nobody in it coming apart where it stands, and joining up again on its platform
 * ({@link SuitCarrierEntity}): the approved suit-down and suit-up, without the pilot.
 */
public final class HulkbusterCarried {
	private static final Map<Integer, HulkbusterBuildView.Watch> WATCHES = new HashMap<>();

	private HulkbusterCarried() {
	}

	private static HulkbusterBuildView.Watch watch(SuitCarrierEntity e) {
		HulkbusterBuild b = e.clip();
		if (b == null) {
			return null;
		}
		HulkbusterBuildView.Watch w = WATCHES.get(e.getId());
		if (w == null || w.build.start() != b.start() || w.build.kind() != b.kind()) {
			w = new HulkbusterBuildView.Watch(b, e.level().getGameTime(), e.position());
			WATCHES.put(e.getId(), w);
		}
		w.build = b;
		w.at = e.position();
		return w;
	}

	/** Every client tick: their clocks, and what is heard. */
	static void tick(ClientLevel level) {
		WATCHES.keySet().removeIf(id -> !(level.getEntity(id) instanceof SuitCarrierEntity e) || e.clip() == null);
		for (Entity x : level.entitiesForRendering()) {
			HulkbusterBuildView.Watch w = x instanceof SuitCarrierEntity e ? watch(e) : null;
			if (w == null) {
				continue;
			}
			w.clock += 1.0;
			double off = level.getGameTime() - w.clock;
			w.clock += Math.abs(off) > 20 ? off : off * 0.1;
			boolean up = w.build.up();
			float t = w.time(0f), was = w.heard;
			w.heard = t;
			for (HulkbusterClip.Cue cue : w.build.clip().cues) {
				float at = HulkbusterSounds.start(cue, up);
				if (up ? at > was && at <= t : at < was && at >= t) {
					HulkbusterSounds.play(level, w.at, w, cue, up);
				}
			}
		}
	}

	static void clear() {
		WATCHES.clear();
	}

	/** {@code pose} is at its feet. */
	public static void draw(SuitCarrierEntity e, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		HulkbusterBuildView.Watch w = watch(e);
		if (w == null || Minecraft.getInstance().level == null) {
			return;
		}
		HulkbusterClip c = w.build.clip();
		float t = w.time(partial);
		HulkbusterClip.Frame f = c.play(t);
		HulkbusterBuildRenderer.underCeiling(c, f, w.build.headroom());
		HulkbusterBuildFx fx = new HulkbusterBuildFx(c, w, w.looseTime(partial), f);
		fx.gather();
		pose.pushPose();
		Matrix4f base = HulkbusterBuildRenderer.place(pose, w);
		HulkbusterBody.draw(base, f.pieces, c.mesh.which(HulkbusterMesh::plate), new int[HulkbusterPlates.COUNT], HulkbusterBuildRenderer.lamps(c, t), buffers, light, OverlayTexture.NO_OVERLAY);
		fx.draw(base, buffers.getBuffer(RenderType.debugQuads()), HulkbusterBuildRenderer.daylight(e.level(), e.position()));
		pose.popPose();
	}
}
