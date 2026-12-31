package com.projecthero.mod.client.city;

import com.projecthero.mod.city.metro.Metro;
import com.projecthero.mod.city.metro.MetroContent;
import com.projecthero.mod.city.metro.MetroPayloads;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** The metro's ticket machine: the line map, and buttons for one ticket or five. */
public class MetroTicketScreen extends Screen {
	private static final int W = 252;
	private static final int H = 204;
	private final BlockPos machine;
	private Button one;
	private Button five;

	public MetroTicketScreen(BlockPos machine) {
		super(Component.translatable("city.projecthero.metro.machine"));
		this.machine = machine;
	}

	private int left() {
		return (width - W) / 2;
	}

	private int top() {
		return Math.max(2, (height - H) / 2);
	}

	@Override
	protected void init() {
		int y = top() + H - 26;
		one = addRenderableWidget(Button.builder(Component.translatable("city.projecthero.metro.machine.buy1"), b -> buy(1)).bounds(left() + 6, y, 118, 20).build());
		five = addRenderableWidget(Button.builder(Component.translatable("city.projecthero.metro.machine.buy5"), b -> buy(5)).bounds(left() + 128, y, 118, 20).build());
	}

	private void buy(int n) {
		ClientPlayNetworking.send(new MetroPayloads.Buy(machine, n));
	}

	private int count(Item i) {
		return minecraft.player == null ? 0 : minecraft.player.getInventory().countItem(i);
	}

	@Override
	public void tick() {
		boolean free = minecraft.player != null && minecraft.player.isCreative();
		one.active = free || count(Items.EMERALD) >= Metro.price(1);
		five.active = free || count(Items.EMERALD) >= Metro.price(5);
		if (minecraft.player == null || machine.distSqr(minecraft.player.blockPosition()) > 64) {
			onClose();
		}
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
		super.renderBackground(g, mx, my, pt);
		int x = left();
		int y = top();
		g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF0C1420);
		g.fill(x, y, x + W, y + H, 0xFF1D3558);
		g.fill(x, y, x + W, y + 16, 0xFF2262BE);
		int m = x + (W - MetroMapPicture.WIDE) / 2;
		g.fill(m, y + 20, m + MetroMapPicture.WIDE, y + 20 + MetroMapPicture.HIGH, 0xFFF2F4F6);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		int x = left();
		int y = top();
		g.drawCenteredString(font, title, x + W / 2, y + 4, 0xFFFFFFFF);
		MetroPayloads.Stop s = MetroClient.at(machine);
		g.pose().pushPose();
		g.pose().translate(x + (W - MetroMapPicture.WIDE) / 2, y + 20, 0);
		MetroMapPicture.draw(new MetroMapPicture.Pen() {
			@Override
			public void rect(float a, float b, float w, float h, int colour) {
				g.pose().pushPose();
				g.pose().translate(a, b, 0);
				g.pose().scale(w / 100, h / 100, 1);
				g.fill(0, 0, 100, 100, colour);
				g.pose().popPose();
			}

			@Override
			public void text(Component c, float a, float b, float scale, int align, int colour) {
				g.pose().pushPose();
				g.pose().translate(a - (align + 1) * 0.5f * font.width(c) * scale, b, 0);
				g.pose().scale(scale, scale, 1);
				g.drawString(font, c, 0, 0, colour, false);
				g.pose().popPose();
			}
		}, MetroClient.lines(), s == null ? -1 : s.line(), s == null ? -1 : s.stop());
		g.pose().popPose();
		int t = y + 124;
		if (s != null) {
			Component here = Component.translatable("city.projecthero.metro.machine.you", MetroClient.lines().get(s.line()).get(s.stop()));
			for (var line : font.split(here, W - 12)) {
				g.drawString(font, line, x + 6, t, 0xFFFFD866, false);
				t += 10;
			}
		}
		for (var line : font.split(Component.translatable("city.projecthero.metro.machine.how"), W - 12)) {
			g.drawString(font, line, x + 6, t, 0xFFDDE6F2, false);
			t += 10;
		}
		g.drawString(font, Component.translatable("city.projecthero.metro.machine.have", count(Items.EMERALD), count(MetroContent.TICKET)), x + 6, Math.min(t, y + H - 36), 0xFF8EE0A0, false);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
