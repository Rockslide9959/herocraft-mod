package com.projecthero.mod.client.space.village;

import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.space.moonfolk.MoonfolkMod;
import com.projecthero.mod.space.moonfolk.MoonfolkNet;
import com.projecthero.mod.space.moonfolk.MoonfolkQuest;
import com.projecthero.mod.space.village.MoonVillageBlocks;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * v0.18.2 Moon villages, client side: the Moonfolk, the see-through blocks, the Elder's screen, and the tracker shown top left while
 * you are in a village (its name, then your trust, the Elder's list or what to do next; never wider than {@link #MAX_W}).
 */
public final class MoonVillageClient {
	private static final int MAX_W = 130;
	private static MoonfolkNet.Info info = MoonfolkNet.Info.NONE;

	private MoonVillageClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(MoonfolkMod.MOONFOLK, MoonfolkRenderer::new);
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), MoonVillageBlocks.ROPE_RAIL, MoonVillageBlocks.MOON_CRYSTAL_CLUSTER,
				MoonVillageBlocks.MOONMOSS_STRANDS, MoonVillageBlocks.MOONGLOW_MUSHROOM, MoonVillageBlocks.AIR_BLOOM, MoonVillageBlocks.DRYING_MUSHROOMS,
				MoonVillageBlocks.MURAL_MAW, MoonVillageBlocks.MURAL_FOLK, MoonVillageBlocks.MURAL_HORN);
		BlockRenderLayerMap.INSTANCE.putBlock(MoonVillageBlocks.AIR_VEIL, RenderType.translucent());
		ClientPlayNetworking.registerGlobalReceiver(MoonfolkNet.Info.TYPE, (i, ctx) -> receive(ctx.client(), i));
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> info = MoonfolkNet.Info.NONE);
		HudRenderCallback.EVENT.register(MoonVillageClient::hud);
	}

	private static void receive(Minecraft mc, MoonfolkNet.Info i) {
		info = i;
		if (mc.screen instanceof ElderScreen s) {
			s.refresh(i);
		} else if (i.elder() != 0 && mc.screen == null) {
			mc.setScreen(new ElderScreen(i));
		}
	}

	/** The name of a quest item. */
	static Component item(int i) {
		return Component.translatable("item.projecthero." + MoonfolkQuest.ITEMS.get(i));
	}

	private static void hud(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (!info.inside() || mc.player == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) {
			return;
		}
		g.drawString(mc.font, Component.translatable("hud.projecthero.moon_village"), 4, 4, 0xFF8CE9EC, true);
		int y = 16;
		if (info.is(MoonfolkNet.Info.BEATEN)) {
			line(g, mc, Component.translatable("hud.projecthero.moon_village.beaten").withStyle(ChatFormatting.GOLD), y);
		} else if (info.is(MoonfolkNet.Info.HORN)) {
			line(g, mc, Component.translatable("hud.projecthero.moon_village.horn"), y);
		} else if (info.trust() < MoonfolkQuest.TRUST_NEEDED) {
			Component t = Component.translatable("hud.projecthero.moon_village.trust", info.trust(), MoonfolkQuest.TRUST_NEEDED);
			VanillaHud.meter(g, 4, y + 2, 110, t, info.trust() / (float) MoonfolkQuest.TRUST_NEEDED, 0x55FFFF, "", VanillaHud.WHITE);
		} else {
			for (int i = 0; i < MoonfolkQuest.ITEMS.size(); i++) {
				boolean given = (info.given() >> i & 1) != 0, have = (info.have() >> i & 1) != 0;
				y = line(g, mc, Component.literal(given ? "✔ " : have ? "• " : "- ").append(item(i)).withStyle(given ? ChatFormatting.GREEN : have ? ChatFormatting.YELLOW
						: ChatFormatting.WHITE), y);
			}
			if ((info.have() & ~info.given()) != 0 || info.given() == 0) {
				line(g, mc, Component.translatable("hud.projecthero.moon_village.see_elder").withStyle(ChatFormatting.AQUA), y);
			}
		}
	}

	private static int line(GuiGraphics g, Minecraft mc, Component text, int y) {
		for (FormattedCharSequence s : mc.font.split(text, MAX_W)) {
			g.drawString(mc.font, s, 4, y, 0xFFFFFFFF, true);
			y += 10;
		}
		return y;
	}
}
