package com.projecthero.mod.client.doctordoom;

import java.util.List;

import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.cinematic.CinematicFx;
import com.projecthero.mod.doctordoom.DoomTuning;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * v0.18.8: the client side of Doom's six cutscenes ({@code DoomCinematics}): a title card naming the phase he has become, his line
 * in the lower letterbox bar, the sky tinted to his look (green tech, green sorcery, violet multiverse, red fury, gold God Emperor,
 * grey fall), and the flashes (the mask cracking, the ascension, the fall).
 */
public final class DoomSceneFx implements CinematicFx {
	private final String id;
	private final int length;
	private final int rgb;
	private final int flashAt, flashRgb;
	private final ChatFormatting colour;

	private DoomSceneFx(String id, int length, int rgb, ChatFormatting colour, int flashAt, int flashRgb) {
		this.id = id;
		this.length = length;
		this.rgb = rgb;
		this.colour = colour;
		this.flashAt = flashAt;
		this.flashRgb = flashRgb;
	}

	public static void register() {
		for (DoomSceneFx fx : List.of(new DoomSceneFx("arrive", 80, 0x40FF70, ChatFormatting.GREEN, -1, 0),
				new DoomSceneFx("phase2", DoomTuning.TRANSITION_TICKS, 0x30E060, ChatFormatting.GREEN, -1, 0),
				new DoomSceneFx("phase3", DoomTuning.TRANSITION_TICKS, 0xA060FF, ChatFormatting.LIGHT_PURPLE, 15, 0xC090FF),
				new DoomSceneFx("phase4", DoomTuning.TRANSITION_TICKS, 0xFF3020, ChatFormatting.RED, 30, 0xFF6040),
				new DoomSceneFx("phase5", DoomTuning.ASCEND_TICKS, 0xFFD040, ChatFormatting.GOLD, 70, 0xFFF6D8),
				new DoomSceneFx("fall", DoomTuning.FALL_TICKS, 0xB8B8C0, ChatFormatting.GRAY, 50, 0xFFFFFF))) {
			CinematicClient.register("doom_" + fx.id, fx);
		}
	}

	@Override
	public float[] sky(CinematicClient.Playing s, float t) {
		float k = Mth.clamp(t / 15f, 0f, 1f) * Mth.clamp((length - t) / 15f, 0f, 1f);
		return new float[] { (rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 0.55f * k };
	}

	@Override
	public void hud(GuiGraphics g, CinematicClient.Playing s, float t) {
		Minecraft mc = Minecraft.getInstance();
		int w = g.guiWidth(), h = g.guiHeight();
		// the title card: from a third of the way in to near the end
		float from = length * 0.3f, to = length - 8f;
		if (t >= from && t <= to) {
			float a = Mth.clamp((t - from) / 6f, 0f, 1f) * Mth.clamp((to - t) / 6f, 0f, 1f);
			int alpha = Math.max(5, Math.round(a * 255));
			Component title = Component.translatable("title.projecthero.doom.scene." + id).withStyle(colour, ChatFormatting.BOLD);
			Component sub = Component.translatable("title.projecthero.doom.scene." + id + ".sub").withStyle(ChatFormatting.WHITE);
			float big = Math.min(2.4f, (w * 0.8f) / Math.max(1, mc.font.width(title)));
			g.pose().pushPose();
			g.pose().translate(w / 2f, h * 0.30f, 0);
			g.pose().scale(big, big, 1f);
			g.drawString(mc.font, title, -mc.font.width(title) / 2, 0, alpha << 24 | 0xFFFFFF, true);
			g.pose().popPose();
			List<FormattedCharSequence> rows = mc.font.split(sub, Math.max(120, (int) (w * 0.6f)));
			int y = Math.round(h * 0.30f + 10 * big + 6);
			for (FormattedCharSequence row : rows) {
				g.drawString(mc.font, row, (w - mc.font.width(row)) / 2, y, alpha << 24 | 0xFFFFFF, true);
				y += 11;
			}
		}
		// his line, in the lower bar, from the start to just past the title
		float lineFrom = 4f, lineTo = length - 4f;
		if (t >= lineFrom && t <= lineTo) {
			float a = Mth.clamp((t - lineFrom) / 5f, 0f, 1f) * Mth.clamp((lineTo - t) / 5f, 0f, 1f);
			int alpha = Math.max(5, Math.round(a * 255));
			Component who = Component.translatable("entity.projecthero.doctor_doom").withStyle(colour, ChatFormatting.BOLD);
			Component said = Component.translatable("subtitle.projecthero.doom.scene." + id).withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC);
			List<FormattedCharSequence> rows = mc.font.split(Component.empty().append(who).append(" ").append(said), Math.max(120, (int) (w * 0.72f)));
			int bar = Math.round(h * 0.12f);
			int y0 = h - bar + Math.max(2, (bar - rows.size() * 11) / 2);
			y0 = Math.min(y0, h - rows.size() * 11 - 2);
			for (int i = 0; i < rows.size(); i++) {
				FormattedCharSequence row = rows.get(i);
				g.drawString(mc.font, row, (w - mc.font.width(row)) / 2, y0 + i * 11, alpha << 24 | 0xFFFFFF, true);
			}
		}
		if (flashAt >= 0 && t >= flashAt && t < flashAt + 10) {
			int a = Math.round(230 * (1f - (t - flashAt) / 10f));
			g.fill(0, 0, w, h, a << 24 | flashRgb);
		}
	}
}
