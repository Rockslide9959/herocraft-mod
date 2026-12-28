package com.projecthero.mod.client.incursion;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.BufferedInputStream;
import java.nio.charset.StandardCharsets;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.incursion.latveria.ThroneBlock;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.11: Doom's throne, the eight steps up to it and the green and gold glass behind it, as in the approved picture. The shapes come from
 * {@code assets/projecthero/incursion/throne.bin}, written by {@code scratchpad/incursion/make_throne.js}; their origin is the floor in front
 * of the throne's back, 0.5 / 0.4 / 0.7 into the {@link ThroneBlock}.
 */
final class ThroneRenderer implements BlockEntityRenderer<ThroneBlock.Entity> {
	/** Per quad: four times x, y, z, u, v; then the normal, the colour and how much it shines by itself. */
	private record Quads(ResourceLocation[] texture, int[] of, float[][] at) {
	}

	private static Quads quads;

	ThroneRenderer(BlockEntityRendererProvider.Context context) {
	}

	private static Quads read() {
		if (quads != null) {
			return quads;
		}
		try (var raw = Minecraft.getInstance().getResourceManager().open(ProjectHeroMod.id("incursion/throne.bin")); var in = new DataInputStream(new BufferedInputStream(raw))) {
			ResourceLocation[] t = new ResourceLocation[in.readInt()];
			for (int i = 0; i < t.length; i++) {
				t[i] = ProjectHeroMod.id("textures/entity/incursion/" + new String(in.readNBytes(in.readInt()), StandardCharsets.UTF_8) + ".png");
			}
			int n = in.readInt();
			in.readInt();
			int[] of = new int[n];
			float[][] at = new float[n][27];
			for (int i = 0; i < n; i++) {
				of[i] = in.readInt();
				at[i][26] = in.readFloat();
				for (int k = 23; k < 26; k++) {
					at[i][k] = in.readFloat();
				}
				for (int k = 20; k < 23; k++) {
					at[i][k] = in.readFloat();
				}
				for (int k = 0; k < 20; k++) {
					at[i][k] = in.readFloat();
				}
			}
			return quads = new Quads(t, of, at);
		} catch (IOException e) {
			ProjectHeroMod.LOGGER.error("[ProjectHero] Doom's throne can't be read", e);
			return quads = new Quads(new ResourceLocation[0], new int[0], new float[0][]);
		}
	}

	@Override
	public void render(ThroneBlock.Entity throne, float partial, PoseStack stack, MultiBufferSource buffers, int packed, int overlay) {
		if (throne.getLevel() == null) {
			return;
		}
		LatveriaAir.throne(throne.getBlockPos(), throne.getLevel().getGameTime());
		Quads q = read();
		BlockPos pos = throne.getBlockPos();
		stack.pushPose();
		stack.translate(0.5, 0.4, 0.7);
		var pose = stack.last();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int t = 0; t < q.texture.length; t++) {
			VertexConsumer c = buffers.getBuffer(RenderType.entityCutout(q.texture[t]));
			for (int i = 0; i < q.of.length; i++) {
				if (q.of[i] != t) {
					continue;
				}
				float[] a = q.at[i];
				boolean glass = a[26] > 0.9f;
				float mx = (a[0] + a[10]) / 2, my = (a[1] + a[11]) / 2, mz = (a[2] + a[12]) / 2;
				int light = LightTexture.FULL_BRIGHT;
				if (!glass) { // the light in front of it: what it stands in is dark
					p.set(pos.getX() + Math.floor(0.5 + mx + a[20] * 0.6), pos.getY() + Math.floor(0.4 + my + a[21] * 0.6 + 0.05), pos.getZ() + Math.floor(0.7 + mz + a[22] * 0.6));
					int l = LevelRenderer.getLightColor(throne.getLevel(), p);
					light = LightTexture.pack(Math.max(LightTexture.block(l), 11), LightTexture.sky(l));
				}
				for (int k = 0; k < 4; k++) {
					c.addVertex(pose, a[k * 5], a[k * 5 + 1], a[k * 5 + 2]).setColor(a[23], a[24], a[25], 1).setUv(a[k * 5 + 3], a[k * 5 + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
							.setNormal(pose, glass ? 0 : a[20], glass ? 1 : a[21], glass ? 0 : a[22]);
				}
			}
		}
		stack.popPose();
	}

	@Override
	public boolean shouldRenderOffScreen(ThroneBlock.Entity throne) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 96;
	}

	static void reload() {
		quads = null;
	}
}
