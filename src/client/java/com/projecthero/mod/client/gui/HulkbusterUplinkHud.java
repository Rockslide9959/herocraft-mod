package com.projecthero.mod.client.gui;

import java.util.List;

import com.projecthero.mod.ironman.HulkbusterInnerSuit;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.crate.HulkbusterOrbit;
import com.projecthero.mod.ironman.item.HulkbusterUplinkItem;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * v0.17.7 (user: "if player is wearing an armour and Hulkbuster uplink is in your inventory show that it is available to use on the
 * players HUD underneath the HUD information on the top right, it should also show its armour integrity and how many pods it has
 * remaining but it should only show this information if the hulkbuster has been called once already since being taken out of the suit
 * platform"): a small panel in the top-right corner, under the status-effect icons. "Hulkbuster: ready to deploy" (or "deployed" while
 * it is down); once it has been called since it left the platform, a second line with its integrity and the Veronica pod charges.
 * Reads the Uplink's own stamps ({@link HulkbusterOrbit#hudView}); hidden inside the Hulkbuster itself.
 */
public final class HulkbusterUplinkHud {
	private HulkbusterUplinkHud() {
	}

	/** The panel's widest (gui px); the text wraps inside it. */
	static final int MAX_W = 132;

	/** v0.18.11: the first live-looking Uplink (bound to a suit) of each Hulkbuster in the pack. */
	static List<ItemStack> uplinks(Player player) {
		java.util.Map<String, ItemStack> out = new java.util.TreeMap<>(java.util.Comparator.reverseOrder()); // mark_8, then hulkbuster_2
		for (ItemStack s : player.getInventory().items) {
			if (HulkbusterUplinkItem.suitOf(s) != null && HulkbusterOrbit.linkOf(s) != null) {
				CustomData d = s.get(DataComponents.CUSTOM_DATA);
				if (d != null && d.copyTag().getInt(HulkbusterOrbit.VIEW_KEY) != HulkbusterOrbit.VIEW_UNLINKED) {
					out.putIfAbsent(HulkbusterUplinkItem.suitOf(s), s);
				}
			}
		}
		return List.copyOf(out.values());
	}

	public static void render(GuiGraphics g, Font font, Player player) {
		if (HulkbusterParts.wearing(player) || HulkbusterInnerSuit.wearingHulkbusterPiece(player)
				|| com.projecthero.mod.ironman.hulkbuster2.HulkbusterUplink.wearsPiece(player)) {
			return;
		}
		int sw = g.guiWidth(), w = Math.min(MAX_W, sw / 3);
		int y = SquadLocatorBarHud.clear(sw, sw - w - 4, effectsBottom(player) + 3, w); // v0.18.11: under the squad locator bar where they would meet
		for (ItemStack key : uplinks(player)) {
			y = panel(g, font, key, y) + 3;
		}
	}

	/** One Uplink's panel at {@code y}; returns its bottom. */
	private static int panel(GuiGraphics g, Font font, ItemStack key, int y) {
		String suit = HulkbusterUplinkItem.suitOf(key);
		CompoundTag tag = key.get(DataComponents.CUSTOM_DATA).copyTag();
		boolean down = tag.getInt(HulkbusterOrbit.VIEW_KEY) == HulkbusterOrbit.VIEW_DOWN;
		boolean called = tag.getBoolean(HulkbusterOrbit.HUD_CALLED_KEY);
		int pct = tag.contains(HulkbusterOrbit.HUD_PCT_KEY) ? tag.getInt(HulkbusterOrbit.HUD_PCT_KEY) : -1;
		int pods = tag.contains(HulkbusterOrbit.HUD_PODS_KEY) ? tag.getInt(HulkbusterOrbit.HUD_PODS_KEY) : -1;

		int sw = g.guiWidth();
		int w = Math.min(MAX_W, sw / 3);
		Component head = Component.translatable(HulkbusterUplinkItem.lang(
				down ? "hud.projecthero.ironman.uplink.deployed" : "hud.projecthero.ironman.uplink.ready", suit));
		List<FormattedCharSequence> lines = font.split(head, w - 6);
		boolean info = called && (pct >= 0 || pods >= 0);
		Component stats = null;
		List<FormattedCharSequence> statLines = List.of();
		int podsW = HulkbusterParts.POD_CHARGES_MAX * 8;
		if (info) {
			stats = Component.translatable("hud.projecthero.ironman.uplink.stats", pct < 0 ? "?" : pct + "%");
			statLines = font.split(stats, w - 6 - podsW - 4);
		}
		int h = 4 + lines.size() * 10 + (info ? Math.max(1, statLines.size()) * 10 : 0);
		int x = sw - w - 4;
		g.fill(x, y, x + w, y + h, 0x90101820);
		g.fill(x, y, x + 1, y + h, IronManGui.CYAN_DIM);
		int ty = y + 3;
		for (FormattedCharSequence l : lines) {
			g.drawString(font, l, x + 4, ty, down ? IronManGui.CYAN : IronManGui.GREEN, true);
			ty += 10;
		}
		if (info) {
			int sy = ty;
			for (FormattedCharSequence l : statLines) {
				g.drawString(font, l, x + 4, ty, pct >= 0 && pct <= 25 ? 0xFFFF6060 : IronManGui.TEXT_DIM, true);
				ty += 10;
			}
			// the pod charges, the HUD's own squares
			int cx = x + w - 4 - podsW;
			for (int i = 0; i < HulkbusterParts.POD_CHARGES_MAX; i++) {
				boolean on = pods >= 0 && i < pods;
				g.fill(cx + i * 8, sy, cx + i * 8 + 7, sy + 7, on ? IronManGui.CYAN : 0x80303030);
				g.fill(cx + i * 8 + 1, sy + 1, cx + i * 8 + 6, sy + 6, on ? 0xFF0B3A48 : 0x80101010);
			}
		}
		return y + h;
	}

	/** Where vanilla's status-effect icons end in the top-right corner (gui px from the top). */
	public static int effectsBottom(Player player) {
		boolean good = false, bad = false;
		for (MobEffectInstance e : player.getActiveEffects()) {
			if (!e.showIcon()) {
				continue;
			}
			if (e.getEffect().value().isBeneficial()) {
				good = true;
			} else {
				bad = true;
			}
		}
		return bad ? 52 : good ? 26 : 0;
	}
}
