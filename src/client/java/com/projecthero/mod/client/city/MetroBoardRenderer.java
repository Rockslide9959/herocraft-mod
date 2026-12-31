package com.projecthero.mod.client.city;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.CityFacingBlock;
import com.projecthero.mod.city.metro.MetroBlocks;
import com.projecthero.mod.city.metro.MetroContent;
import com.projecthero.mod.city.metro.MetroPayloads;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** The next-train board over a platform (both sides) and the line map on the wall. */
public class MetroBoardRenderer implements BlockEntityRenderer<MetroBlocks.BoardEntity> {
	private static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/city/metro_boards.png");
	private static final int AMBER = 0xFFFFC428;
	private static final int DIM = 0xFF9A7A30;
	private final Font font;

	public MetroBoardRenderer(BlockEntityRendererProvider.Context c) {
		font = c.getFont();
	}

	@Override
	public void render(MetroBlocks.BoardEntity e, float pt, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
		Direction f = e.getBlockState().getValue(CityFacingBlock.FACING);
		boolean map = e.getBlockState().is(MetroContent.MAP);
		MetroPayloads.Stop stop = MetroClient.at(e.getBlockPos());
		ps.pushPose();
		ps.translate(0.5, 0.5, 0.5);
		ps.mulPose(Axis.YP.rotationDegrees(-f.toYRot())); // now +z is where it faces
		var vc = buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN));
		if (map) {
			new Boxes(ps, vc, LightTexture.FULL_BRIGHT, 128).area(-1.6, -1, -0.5, 1.6, 1, -0.42, 0, 34, 64, 40);
			ps.translate(-1.6, 1, -0.415);
			ps.scale(0.02f, -0.02f, 0.02f);
			if (stop != null) {
				MetroMapPicture.draw(new World(ps, buffers, font), MetroClient.lines(), stop.line(), stop.stop());
			}
		} else {
			new Boxes(ps, vc, light, 128).area(-1.5, -0.55, -0.1, 1.5, 0.55, 0.1, 0, 0, 64, 24).box(-1.2, 0.55, -0.03, -1.14, 1.5, 0.03, 0, 26).box(1.14, 0.55, -0.03, 1.2, 1.5, 0.03, 0, 26);
			if (stop != null) {
				for (int side = 0; side < 2; side++) {
					ps.pushPose();
					ps.mulPose(Axis.YP.rotationDegrees(side * 180));
					ps.translate(-1.5, 0.55, 0.105);
					ps.scale(0.02f, -0.02f, 0.02f);
					rows(new World(ps, buffers, font), stop, e.getBlockPos());
					ps.popPose();
				}
			}
		}
		ps.popPose();
	}

	/** 150 x 55: the station's name, the train from this platform, the one from the other. */
	private void rows(World w, MetroPayloads.Stop stop, BlockPos at) {
		String name = MetroClient.lines().get(stop.line()).get(stop.stop());
		w.rect(0, 0, 150, 13, MetroMapPicture.COLOURS[stop.line() & 1]);
		w.fit(Component.literal(name), 6, 3, 1, 138, -1, 0xFFFFFFFF);
		int across = stop.line() == 0 ? at.getZ() - stop.middle().getZ() : at.getX() - stop.middle().getX();
		List<MetroPayloads.Call> own = new ArrayList<>(stop.calls());
		own.sort(java.util.Comparator.comparingInt(c -> c.side() * across > 0 ? 0 : 1));
		float y = 18;
		for (MetroPayloads.Call c : own) {
			boolean here = c.side() * across > 0;
			int s = MetroClient.seconds(c);
			Component when = c.held() && s > 0 ? Component.translatable("city.projecthero.metro.board.held")
					: s <= 0 ? Component.translatable("city.projecthero.metro.board.here") : Component.translatable("city.projecthero.metro.board.seconds", s);
			w.fit(Component.translatable(here ? "city.projecthero.metro.board.to" : "city.projecthero.metro.board.across", MetroClient.lines().get(stop.line()).get(c.end())), 6, y, here ? 1 : 0.8f, here ? 96 : 100, -1, here ? AMBER : DIM);
			w.fit(when, 144, y, here ? 1 : 0.8f, 40, 1, here ? AMBER : DIM);
			y += here ? 15 : 12;
		}
		if (own.isEmpty()) {
			w.fit(Component.translatable("city.projecthero.metro.board.none"), 6, y, 1, 138, -1, DIM);
		}
	}

	@Override
	public boolean shouldRenderOffScreen(MetroBlocks.BoardEntity e) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 48;
	}

	/** Draws flat things in the world, each a hair in front of the one before. */
	private static final class World implements MetroMapPicture.Pen {
		private final PoseStack ps;
		private final MultiBufferSource buffers;
		private final Font font;
		private float z;

		World(PoseStack ps, MultiBufferSource buffers, Font font) {
			this.ps = ps;
			this.buffers = buffers;
			this.font = font;
		}

		@Override
		public void rect(float x, float y, float w, float h, int colour) {
			z += 0.04f;
			var vc = buffers.getBuffer(RenderType.textBackground());
			var m = ps.last().pose();
			vc.addVertex(m, x, y, z).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
			vc.addVertex(m, x, y + h, z).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
			vc.addVertex(m, x + w, y + h, z).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
			vc.addVertex(m, x + w, y, z).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
		}

		void fit(Component c, float x, float y, float scale, float most, int align, int colour) {
			text(c, x, y, Math.min(scale, most / Math.max(1, font.width(c))), align, colour);
		}

		@Override
		public void text(Component c, float x, float y, float scale, int align, int colour) {
			ps.pushPose();
			ps.translate(x - (align + 1) * 0.5f * font.width(c) * scale, y, z + 0.1f);
			ps.scale(scale, scale, scale);
			font.drawInBatch(c, 0, 0, colour, false, ps.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
			ps.popPose();
		}
	}
}
