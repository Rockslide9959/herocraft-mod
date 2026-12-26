package com.projecthero.mod.client.shangchi;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * v0.18.11 Shang-Chi's headband: the red cloth round the head of the set's skin, texel for texel, over his own hair; knotted at the back, the two
 * ends blowing behind him when he moves.
 */
public final class ShangHeadband {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/shangchi/headband.png");
	/** Just outside the hair layer (0.5). */
	private static final float OUT = 0.56f;
	private static final ModelPart[] BAND = new ModelPart[2];

	private ShangHeadband() {
	}

	/**
	 * Two pieces of cloth, the back one a row lower: solid down to the head, so it sits on it like a thing tied on; on an armour stand
	 * ({@code open}), whose head is only a peg, just the strip.
	 */
	private static ModelPart band(boolean open) {
		int i = open ? 1 : 0;
		if (BAND[i] == null) {
			Set<Direction> front = open ? EnumSet.of(Direction.NORTH, Direction.EAST, Direction.WEST) : EnumSet.allOf(Direction.class);
			Set<Direction> back = open ? EnumSet.of(Direction.SOUTH, Direction.EAST, Direction.WEST) : EnumSet.allOf(Direction.class);
			float half = OUT / 2; // (outwards only: the two meet at z -2)
			Map<String, ModelPart> ends = new HashMap<>();
			for (int e = 0; e < 2; e++) {
				ends.put("end" + e, new ModelPart(List.of(cube(8 + e * 6, 16, -1, 0, 0, 2, 5, 0.01f, 0, 0, 0, EnumSet.allOf(Direction.class))), Map.of()));
			}
			BAND[i] = new ModelPart(List.of(cube(0, 0, -4, -7, -4 - half, 8, 2, 2, OUT, 0.05f, half, front),
					cube(0, 8, -4, -6, -2 + half, 8, 2, 6, OUT, 0.05f, half, back),
					cube(0, 16, -1, -6.1f, 4.4f, 2, 2, 1, 0, 0, 0, EnumSet.allOf(Direction.class))), ends);
		}
		return BAND[i];
	}

	private static ModelPart.Cube cube(int u, int v, float x, float y, float z, float w, float h, float d, float gx, float gy, float gz, Set<Direction> faces) {
		return new ModelPart.Cube(u, v, x, y, z, w, h, d, gx, gy, gz, false, 64, 32, faces);
	}

	public static void render(PoseStack pose, MultiBufferSource buffers, int light, int overlay, LivingEntity e, ModelPart head) {
		if (!head.visible) {
			return;
		}
		ModelPart band = band(e instanceof net.minecraft.world.entity.decoration.ArmorStand);
		band.copyFrom(head);
		float t = (float) ShangClock.now() + e.getId() * 7, go = (float) Mth.clamp(Math.hypot(e.getX() - e.xo, e.getZ() - e.zo) * 5, 0, 1);
		for (int i = 0; i < 2; i++) {
			ModelPart end = band.getChild("end" + i);
			end.setPos(i == 0 ? -0.5f : 0.5f, -4.8f, 5.1f);
			end.xRot = 0.16f + 1.05f * go + Mth.sin(t * (0.09f + 0.35f * go) + i * 1.7f) * (0.05f + 0.13f * go) - Math.min(0, head.xRot) * 0.6f;
			end.zRot = (i == 0 ? 0.26f : -0.26f) + Mth.sin(t * 0.13f + i * 2.1f) * (0.04f + 0.08f * go);
		}
		band.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, overlay);
	}
}
