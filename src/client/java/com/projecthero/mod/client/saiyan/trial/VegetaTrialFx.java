package com.projecthero.mod.client.saiyan.trial;

import static com.projecthero.mod.saiyan.trial.VegetaScenes.F_FLASH;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.F_LINE;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.F_LINE_END;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.I_BLITZ;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.I_END;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.I_FLASH;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.I_LINE1;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.I_LINE1_END;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.I_LINE2;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.I_LINE2_END;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.I_LINE3;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.I_SNATCH;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.STAND_FORWARD;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.W_CATCH;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.W_DRINK;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.W_DRINK_END;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.W_FLASH;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.W_LINE;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.W_LINE_END;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.W_LINE2;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.W_LINE2_END;
import static com.projecthero.mod.saiyan.trial.VegetaScenes.W_TOSS;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.cinematic.CinematicScript;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.cinematic.CinematicFx;
import com.projecthero.mod.saiyan.item.SaiyanItems;
import com.projecthero.mod.saiyan.trial.VegetaScenes;
import com.projecthero.mod.saiyan.trial.VegetaTrial;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the client half of Vegeta's Saiyan Blood trial cutscenes ({@link VegetaScenes}), on the shared cinematic camera: the spoken
 * lines as subtitles in the lower letterbox bar (speaker in colour, wrapped to the screen), the white flashes when he appears and
 * leaves, the player's arm poses (the bottle raised to the lips, the wrist held, the catch and the drink), and the bottle he tosses
 * back, drawn in the world. Also registers his renderer. No new voice audio: the server plays the mod's own Saiyan sounds.
 */
public final class VegetaTrialFx {
	private VegetaTrialFx() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(VegetaTrial.VEGETA, VegetaRenderer::new);
		CinematicClient.register(VegetaScenes.INTRO.id, new Intro());
		CinematicClient.register(VegetaScenes.WIN.id, new Win());
		CinematicClient.register(VegetaScenes.FAIL.id, new Fail());
		CinematicClient.actor(e -> e instanceof com.projecthero.mod.saiyan.trial.VegetaEntity); // his close-ups put the lens right by him
	}

	/** One spoken line: from..to ticks, the speaker (true = Vegeta) and its lang key. */
	private record Line(int from, int to, boolean vegeta, String key) {
	}

	private static final List<Line> INTRO_LINES = List.of(new Line(I_LINE1, I_LINE1_END, true, "subtitle.projecthero.vegeta.not_worthy"),
			new Line(I_LINE2, I_LINE2_END, false, "subtitle.projecthero.vegeta.i_am_worthy"),
			new Line(I_LINE3, I_END - 4, true, "subtitle.projecthero.vegeta.prove_it"));
	private static final List<Line> WIN_LINES = List.of(new Line(W_LINE, W_LINE_END, true, "subtitle.projecthero.vegeta.not_bad"),
			new Line(W_LINE2, W_LINE2_END, true, "subtitle.projecthero.vegeta.new_vegeta"));
	private static final List<Line> FAIL_LINES = List.of(new Line(F_LINE, F_LINE_END, true, "subtitle.projecthero.vegeta.pathetic"));

	/** The lines and the flash for the owner's screen. */
	private static void hud(GuiGraphics g, float t, List<Line> lines, int flashAt, float flashStrength) {
		Minecraft mc = Minecraft.getInstance();
		int w = g.guiWidth(), h = g.guiHeight();
		int bar = Math.round(h * 0.12f);
		for (Line l : lines) {
			if (t < l.from || t > l.to) {
				continue;
			}
			float a = Mth.clamp((t - l.from) / 5f, 0f, 1f) * Mth.clamp((l.to - t) / 5f, 0f, 1f);
			int alpha = Math.max(5, Math.round(a * 255));
			Component who = Component.translatable(l.vegeta ? "subtitle.projecthero.vegeta.speaker" : "subtitle.projecthero.vegeta.you")
					.withStyle(l.vegeta ? ChatFormatting.GOLD : ChatFormatting.AQUA, ChatFormatting.BOLD);
			Component said = Component.translatable(l.key).withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC);
			List<FormattedCharSequence> rows = mc.font.split(Component.empty().append(who).append(" ").append(said), Math.max(120, (int) (w * 0.72f)));
			int lineH = 11;
			int y0 = h - bar + Math.max(2, (bar - rows.size() * lineH) / 2);
			y0 = Math.min(y0, h - rows.size() * lineH - 2);
			for (int i = 0; i < rows.size(); i++) {
				FormattedCharSequence row = rows.get(i);
				g.drawString(mc.font, row, (w - mc.font.width(row)) / 2, y0 + i * lineH, alpha << 24 | 0xFFFFFF, true);
			}
		}
		if (flashAt >= 0 && t >= flashAt && t < flashAt + 8) {
			int a = Math.round(flashStrength * 255 * (1f - (t - flashAt) / 8f));
			g.fill(0, 0, w, h, a << 24 | 0xF2F6FF);
		}
	}

	private static final class Intro implements CinematicFx {
		@Override
		public void hud(GuiGraphics g, CinematicClient.Playing s, float t) {
			VegetaTrialFx.hud(g, t, INTRO_LINES, I_FLASH, 0.7f);
			if (t >= I_BLITZ && t < I_BLITZ + 5) {
				g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.round(90 * (1f - (t - I_BLITZ) / 5f)) << 24 | 0xFFFFFF);
			}
		}

		@Override
		public float headPitch(CinematicClient.Playing s, float t) {
			return t < I_SNATCH ? -10f : 0f; // tipped back to drink, then level
		}
	}

	private static final class Win implements CinematicFx {
		@Override
		public void hud(GuiGraphics g, CinematicClient.Playing s, float t) {
			VegetaTrialFx.hud(g, t, WIN_LINES, W_FLASH, 0.35f);
		}

		@Override
		public float headPitch(CinematicClient.Playing s, float t) {
			return -28f * CinematicScript.window(t, W_DRINK + 2, W_DRINK_END - 4, 6f);
		}

		@Override
		public void world(WorldRenderContext ctx, CinematicClient.Playing s, float t) {
			if (t < W_TOSS || t > W_DRINK_END || ctx.consumers() == null) {
				return;
			}
			Player p = owner(s);
			int side = p == null || p.getMainArm() == HumanoidArm.RIGHT ? -1 : 1; // caught and drunk with the free (off) hand
			Vec3 from = s.anchor.add(VegetaScenes.at(s.yaw, STAND_FORWARD - 0.35, 0.3)).add(0, 1.35, 0);
			Vec3 catchAt = s.anchor.add(VegetaScenes.at(s.yaw, 0.55, side * 0.38)).add(0, 1.2, 0);
			Vec3 mouth = s.anchor.add(VegetaScenes.at(s.yaw, 0.3, side * 0.1)).add(0, 1.58, 0);
			Vec3 at;
			float spin, tilt;
			if (t < W_CATCH) {
				float k = (t - W_TOSS) / (W_CATCH - W_TOSS);
				at = from.lerp(catchAt, k).add(0, 1.3 * 4 * k * (1 - k), 0); // a lob
				spin = k * 720f;
				tilt = 0f;
			} else {
				float k = CinematicScript.ramp(t, W_DRINK - 4, W_DRINK + 4);
				at = catchAt.lerp(mouth, k);
				spin = 0f;
				tilt = 110f * k;
			}
			bottle(ctx, at, s.yaw, spin, tilt);
		}
	}

	private static final class Fail implements CinematicFx {
		@Override
		public void hud(GuiGraphics g, CinematicClient.Playing s, float t) {
			VegetaTrialFx.hud(g, t, FAIL_LINES, F_FLASH, 0.35f);
		}
	}

	private static final ItemStack BOTTLE = new ItemStack(SaiyanItems.SAIYAN_BLOOD);

	private static void bottle(WorldRenderContext ctx, Vec3 at, float yaw, float spin, float tilt) {
		Minecraft mc = Minecraft.getInstance();
		Vec3 cam = ctx.camera().getPosition();
		PoseStack pose = ctx.matrixStack();
		pose.pushPose();
		pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
		pose.mulPose(Axis.YP.rotationDegrees(-yaw + spin));
		pose.mulPose(Axis.XP.rotationDegrees(-tilt));
		pose.scale(0.42f, 0.42f, 0.42f);
		int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(at));
		MultiBufferSource buffers = ctx.consumers();
		mc.getItemRenderer().renderStatic(BOTTLE, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, mc.level, 0);
		if (buffers instanceof MultiBufferSource.BufferSource b) {
			b.endBatch();
		}
		pose.popPose();
	}

	private static Player owner(CinematicClient.Playing s) {
		Minecraft mc = Minecraft.getInstance();
		Entity e = mc.level == null ? null : mc.level.getEntity(s.owner);
		return e instanceof Player p ? p : null;
	}

	// ---------------------------------------------------------------- the player's poses (from SaiyanKitPoseMixin, every viewer)

	/** The trial scenes' arm poses on {@code player}'s model, over whatever the game posed. */
	public static void pose(Player player, HumanoidModel<?> model) {
		CinematicClient.Playing s = CinematicClient.of(player.getId());
		if (s == null) {
			return;
		}
		float t = s.time(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
		boolean rightHanded = player.getMainArm() == HumanoidArm.RIGHT;
		if (s.script == VegetaScenes.INTRO) {
			boolean left = s.extra > 0.5f; // the arm holding the bottle
			ModelPart arm = left ? model.leftArm : model.rightArm;
			float in = left ? 1f : -1f; // the yaw that brings this arm in front of the face
			float w = 1f - CinematicScript.ramp(t, I_SNATCH, I_SNATCH + 8);
			float held = CinematicScript.ramp(t, I_FLASH, I_FLASH + 4); // his grip pulls the wrist a little out from the mouth
			set(arm, w, Mth.lerp(held, -1.95f, -1.7f), in * Mth.lerp(held, 0.5f, 0.12f), 0f);
			// "I am worthy!": the free hand clenched at the chest
			float worthy = CinematicScript.window(t, I_LINE2 + 2, I_LINE2_END - 2, 5f);
			set(left ? model.rightArm : model.leftArm, worthy, -1.1f, -in * 0.6f, 0f);
		} else if (s.script == VegetaScenes.WIN) {
			boolean left = rightHanded; // the off hand catches and drinks
			ModelPart arm = left ? model.leftArm : model.rightArm;
			float in = left ? 1f : -1f;
			float reach = CinematicScript.window(t, W_CATCH - 6, W_DRINK, 4f);
			float drink = CinematicScript.window(t, W_DRINK, W_DRINK_END - 2, 5f);
			if (drink > 0.01f) {
				set(arm, drink, -2.05f, in * 0.55f, 0f);
			} else {
				set(arm, reach, -1.3f, in * 0.25f, 0f);
			}
		}
		if (model instanceof net.minecraft.client.model.PlayerModel<?> pm) {
			pm.leftSleeve.copyFrom(pm.leftArm);
			pm.rightSleeve.copyFrom(pm.rightArm);
		}
	}

	private static void set(ModelPart arm, float w, float x, float y, float z) {
		if (w <= 0.001f) {
			return;
		}
		arm.xRot = Mth.lerp(w, arm.xRot, x);
		arm.yRot = Mth.lerp(w, arm.yRot, y);
		arm.zRot = Mth.lerp(w, arm.zRot, z);
	}
}
