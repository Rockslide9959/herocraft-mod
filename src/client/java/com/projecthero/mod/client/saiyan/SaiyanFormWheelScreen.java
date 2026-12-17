package com.projecthero.mod.client.saiyan;

import java.util.List;

import org.joml.Matrix4f;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.client.gui.PowerWheelScreen;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.network.SaiyanActionPayload;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * v0.18.2: the form wheel (hold H). Every unlocked form round a ring, each slice a flame in the form's own colour and its short name.
 * Point at one and let go of H (or click): the middle shows its Power %, price and drain, the text below what it does, or in red why it
 * can't be entered now. The centre keeps the current form; Base powers down. The server re-checks everything. Doesn't pause.
 */
public final class SaiyanFormWheelScreen extends Screen {
	private static final int DIM_TOP = 0x88000000, DIM_BOTTOM = 0xC0000000;
	private static final int FILL = 0xF0100E0C, FILL_ALT = 0xF0161310, TRACK = 0xD0080604, CENTRE = 0xF00A0806;
	private static final int GOLD = 0xFFFFD84A, GOLD_DIM = 0xFF7A6220, TEXT_DIM = 0xFFB8AC90;
	private static final int DEAD_ZONE = 22;
	private static final float OPEN_TICKS = 3f;

	/** 9 x 9: '#' the flame, '+' its white heart. */
	private static final String[] FLAME = { "....#....", "...##..#.", "#..###.#.", "##.######", "##.##+###", ".###++##.", ".##+++##.", "..#+++#..", "...###..." };

	private int hovered = -1;
	private float[] hoverAnim = new float[0];
	private long lastFrameNanos;
	private int ticksOpen;
	private boolean held, picked;
	/** Set only by the client screenshot harness: the wheel ignores the H key (stays open until closed). */
	public static volatile boolean stayOpen;
	/** Set only by the client screenshot harness: hover this slice (-1 = the mouse decides). */
	public static volatile int forceHover = -1;

	public SaiyanFormWheelScreen() {
		super(Component.translatable("screen.projecthero.saiyan.form_wheel"));
	}

	@Override
	public void tick() {
		ticksOpen++;
		Minecraft mc = Minecraft.getInstance();
		InputConstants.Key key = KeyBindingHelper.getBoundKeyOf(ModKeyBindings.POWER_SELECT);
		if (!stayOpen && key.getType() == InputConstants.Type.KEYSYM) {
			if (InputConstants.isKeyDown(mc.getWindow().getWindow(), key.getValue())) {
				held = true;
			} else if (held || ticksOpen > 2) {
				pickAndClose();
			}
		}
		if (mc.player == null || !Saiyan.hasPower(mc.player) || !mc.player.isAlive() || Saiyan.form(mc.player).ape()) {
			onClose();
		}
	}

	@Override
	public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
		if (!stayOpen && ModKeyBindings.POWER_SELECT.matches(keyCode, scanCode)) {
			pickAndClose();
			return true;
		}
		return super.keyReleased(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		pickAndClose();
		return true;
	}

	private void pickAndClose() {
		if (picked) {
			return;
		}
		picked = true;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			List<SaiyanForm> forms = SaiyanForms.wheel(mc.player);
			if (hovered >= 0 && hovered < forms.size() && forms.get(hovered) == com.projecthero.mod.saiyan.SaiyanForm.GREAT_APE) {
				onClose();
				com.projecthero.mod.client.saiyan.ape.PowerBallScreen.open(); // v0.18.5: the Power Ball minigame, then the cutscene
				return;
			}
			if (hovered >= 0 && hovered < forms.size() && forms.get(hovered) != Saiyan.form(mc.player)) {
				SaiyanClient.send(SaiyanActionPayload.Action.PICK_FORM, forms.get(hovered).ordinal());
			}
		}
		onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		float open = openEase(partialTick);
		g.fillGradient(0, 0, this.width, this.height, fade(DIM_TOP, open), fade(DIM_BOTTOM, open));
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return;
		}
		List<SaiyanForm> forms = SaiyanForms.wheel(mc.player);
		SaiyanForm cur = Saiyan.form(mc.player);
		int n = forms.size();
		if (hoverAnim.length != n) {
			hoverAnim = new float[n];
		}
		float open = openEase(partialTick);
		// room under the wheel for two wrapped rows and the hint (a strip of their own, over the hotbar)
		float outer = Math.max(64f, Math.min(128f, Math.min(this.width * 0.38f, (this.height - 52) / 2f)));
		float inner = outer * 0.54f;
		float lift = Math.max(4f, outer * 0.05f);
		float cx = this.width / 2f;
		float cy = outer + Math.max(6f, (this.height - 46f - outer * 2f) / 2f);
		double seg = Math.PI * 2 / n;

		hovered = -1;
		if (Math.hypot(mouseX - cx, mouseY - cy) > DEAD_ZONE) {
			double norm = (Math.atan2(mouseY - cy, mouseX - cx) + Math.PI / 2 + Math.PI / n + Math.PI * 2) % (Math.PI * 2);
			hovered = (int) (norm / (Math.PI * 2) * n) % n;
		}
		if (forceHover >= 0 && forceHover < n) {
			hovered = forceHover;
		}
		long now = System.nanoTime();
		float dt = lastFrameNanos == 0L ? 0f : Math.min(0.1f, (now - lastFrameNanos) / 1.0e9f);
		lastFrameNanos = now;
		float k = 1f - (float) Math.exp(-dt * 18f);
		for (int i = 0; i < n; i++) {
			hoverAnim[i] += ((i == hovered ? 1f : 0f) - hoverAnim[i]) * k;
		}

		g.pose().pushPose();
		g.pose().translate(cx, cy, 0);
		float s = 0.82f + 0.18f * open;
		g.pose().scale(s, s, 1f);
		g.pose().translate(-cx, -cy, 0);
		float gap = 1.6f;
		float disc = inner - 5f;
		VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
		Matrix4f m = g.pose().last().pose();
		PowerWheelScreen.sector(vc, m, cx, cy, disc - 1f, outer + 3f, 0, Math.PI * 2, fade(TRACK, open));
		PowerWheelScreen.sector(vc, m, cx, cy, outer + 2f, outer + 3f, 0, Math.PI * 2, fade(GOLD_DIM, open));
		for (int j = 0; j < n; j++) {
			SaiyanForm f = forms.get(j);
			float he = smooth(hoverAnim[j]);
			boolean no = f != cur && f != SaiyanForm.BASE && SaiyanForms.refusal(mc.player, f) != null;
			double mid = -Math.PI / 2 + j * seg, e0 = mid - seg / 2, e1 = mid + seg / 2;
			float r0 = inner + lift * he * 0.6f, r1 = outer + lift * he * 1.4f;
			int aura = SaiyanHud.colour(f);
			int fill = lerp(j % 2 == 0 ? FILL : FILL_ALT, no ? 0xF8402020 : lerp(0xF8201A14, aura, 0.28f) | 0xF8000000, he);
			int edge = lerp(f == cur ? GOLD : lerp(0xFF2A241C, aura, no ? 0.15f : 0.45f), 0xFFFFFFFF, he);
			PowerWheelScreen.band(vc, m, cx, cy, r0, r1, e0, e1, gap, fade(fill, open));
			PowerWheelScreen.band(vc, m, cx, cy, r1 - 1f, r1, e0, e1, gap, fade(edge, open));
			PowerWheelScreen.band(vc, m, cx, cy, r0, r0 + 1f, e0, e1, gap, fade(edge, open));
			PowerWheelScreen.side(vc, m, cx, cy, r0, r1, e0, gap, 1f, fade(edge, open));
			PowerWheelScreen.side(vc, m, cx, cy, r0, r1, e1, gap, -1f, fade(edge, open));
			if (f == cur) {
				PowerWheelScreen.band(vc, m, cx, cy, r1 - 3f, r1, e0, e1, gap, fade(GOLD, open));
			}
		}
		PowerWheelScreen.sector(vc, m, cx, cy, 0f, disc, 0, Math.PI * 2, fade(hovered < 0 ? 0xF0281E10 : CENTRE, open));
		PowerWheelScreen.sector(vc, m, cx, cy, disc - 2f, disc, 0, Math.PI * 2, fade(GOLD_DIM, open));
		g.flush();

		for (int j = 0; j < n; j++) {
			SaiyanForm f = forms.get(j);
			float he = smooth(hoverAnim[j]);
			boolean no = f != cur && f != SaiyanForm.BASE && SaiyanForms.refusal(mc.player, f) != null;
			double mid = -Math.PI / 2 + j * seg;
			float r = (inner + outer) / 2f + lift * he;
			float fx = cx + (float) Math.cos(mid) * r, fy = cy + (float) Math.sin(mid) * r;
			float px = Math.max(1f, Math.min(2f, (outer - inner) / 36f)) * (1f + 0.15f * he);
			int aura = SaiyanHud.colour(f);
			flame(g, fx, fy - 4.5f * px + 0.5f, px, fade(no ? lerp(0xFF4A423A, aura, 0.2f) : aura, open), fade(no ? 0xFF6A6058 : 0xFFFFFFFF, open));
			float room = Math.max(22f, Math.min(outer - inner - 4f, (float) (r * seg) - 4f));
			int col = no ? 0xFF9A7A6A : f == cur ? GOLD : lerp(0xFFE8E0D0, 0xFFFFFFFF, he);
			text(g, Component.translatable(f.shortKey()), fx, fy + 2.5f, room, 0.8f, fade(col, open));
			int back = f == cur ? 0 : SaiyanForms.recoveryTicks(mc.player, f); // v0.18.7: the staged recovery, each slice's own time
			if (back > 0) {
				text(g, Component.literal(SaiyanForms.clock(back)), fx, fy + 10.5f, room, 0.7f, fade(0xFFE0A040, open));
			}
		}
		// the middle: the hovered form (else the current one) and its price
		SaiyanForm shown = hovered >= 0 ? forms.get(hovered) : cur;
		Component why = hovered < 0 || shown == cur || shown == SaiyanForm.BASE ? null : SaiyanForms.refusal(mc.player, shown);
		List<FormattedCharSequence> name = this.font.split(Component.translatable(shown.nameKey()), Math.max(40, (int) (disc * 1.65f)));
		int ty = -11 - name.size() * 5;
		for (FormattedCharSequence line : name) {
			float w = this.font.width(line);
			float fit = Math.min(1f, disc * 1.75f / Math.max(1f, w));
			g.pose().pushPose();
			g.pose().translate(cx, cy + ty, 0);
			g.pose().scale(fit, fit, 1f);
			g.drawString(this.font, line, Math.round(-w / 2f), 0, fade(SaiyanHud.colour(shown), open), true);
			g.pose().popPose();
			ty += 10;
		}
		text(g, Component.translatable("screen.projecthero.saiyan.form_wheel.power", Math.round(shown.power * 100f)), cx, cy + ty + 1, disc * 1.7f, 0.85f, fade(0xFFF4ECD8, open));
		ty += 9;
		text(g, Component.translatable("screen.projecthero.saiyan.form_wheel.tough",
				shown == SaiyanForm.ULTRA_EGO ? com.projecthero.mod.saiyan.SaiyanUltraEgo.toughRange() : String.valueOf(Math.round(shown.tough * 100f))), cx, cy + ty + 1, disc * 1.75f, 0.75f, fade(0xFFB8D8B0, open));
		ty += 8;
		int price = Math.round(SaiyanForms.cost(mc.player, shown));
		Component sub = hovered < 0 || shown == cur ? Component.translatable("screen.projecthero.saiyan.form_wheel.keep")
				: shown == SaiyanForm.BASE ? Component.translatable("screen.projecthero.saiyan.form_wheel.base")
						: price == 0 ? Component.translatable("screen.projecthero.saiyan.form_wheel.free") : Component.translatable("screen.projecthero.saiyan.form_wheel.cost", price);
		text(g, sub, cx, cy + ty + 2, disc * 1.7f, 0.85f, fade(why != null ? 0xFFFF7A6A : TEXT_DIM, open));
		if (shown.drain > 0f) {
			text(g, Component.translatable(shown.burn > 0f ? "screen.projecthero.saiyan.form_wheel.drain_hp" : "screen.projecthero.saiyan.form_wheel.drain", SaiyanHud.num(shown.drain),
					SaiyanHud.num(shown.burn)), cx, cy + ty + 12, disc * 1.6f, 0.75f, fade(TEXT_DIM, open));
		}
		g.pose().popPose();
		progress(g, mc.player, cx - outer - lift - 10f, open);

		int y = Math.round(cy + outer + lift + 4);
		g.fill(0, y - 3, this.width, this.height, fade(0xE0080604, open));
		int lockout = SaiyanForms.lockoutTicks(mc.player); // v0.18.3: out of Ki in a form, no transforming for 30 s (v0.18.7: the top forms recover in stages)
		int recovery = SaiyanForms.recoveryTicks(mc.player);
		if (lockout <= 0 && recovery > 0) {
			int stage = SaiyanForms.recoveryStage(mc.player);
			Component rec = Component.translatable("screen.projecthero.saiyan.form_wheel.recovery", SaiyanHud.stageName(mc.player, stage, false),
					SaiyanHud.stageName(mc.player, stage + 1, true), SaiyanForms.clock(SaiyanForms.nextStageTicks(mc.player)));
			for (FormattedCharSequence row : this.font.split(rec, Math.min(340, this.width - 24))) {
				g.drawString(this.font, row, Math.round(cx - this.font.width(row) / 2f), y, fade(0xFFE0A040, open), false);
				y += 10;
			}
		}
		if (lockout > 0) {
			Component lock = Component.translatable("message.projecthero.saiyan.lockout", SaiyanForms.clock(lockout));
			for (FormattedCharSequence row : this.font.split(lock, Math.min(340, this.width - 24))) {
				g.drawString(this.font, row, Math.round(cx - this.font.width(row) / 2f), y, fade(0xFFFF7A6A, open), false);
				y += 10;
			}
			if (why != null && why.getString().equals(lock.getString())) {
				why = null; // said once, above: the form's own description below
			}
		}
		Component desc = why != null ? why.copy().withStyle(ChatFormatting.RED) : Component.translatable("screen.projecthero.saiyan.form_wheel.desc." + shown.key).append(shown.ape() ? Component.empty() : Component.literal(" "))
				.append(shown.ape() ? Component.empty() : Component.translatable("screen.projecthero.saiyan.form_wheel.fly", SaiyanHud.num((float) com.projecthero.mod.flight.FlightSpeeds.saiyan(shown).sprint),
						SaiyanHud.num((float) com.projecthero.mod.flight.FlightSpeeds.saiyan(shown).boost)));
		for (FormattedCharSequence row : this.font.split(desc, Math.min(340, this.width - 24))) { // wide enough that every note fits in two rows
			if (y > this.height - 20) {
				break;
			}
			g.drawString(this.font, row, Math.round(cx - this.font.width(row) / 2f), y, fade(0xFFF4ECD8, open), false);
			y += 10;
		}
		String h = this.font.plainSubstrByWidth(Component.translatable("screen.projecthero.saiyan.form_wheel.hint").getString(), this.width - 16);
		g.drawString(this.font, h, Math.round(cx - this.font.width(h) / 2f), Math.min(this.height - 12, y + 2), fade(TEXT_DIM, open), false);
	}

	/**
	 * v0.18.5: the panel left of the wheel -- the next forms to unlock, each with what it still needs and the progress so far, and the
	 * flicker of the current form. Wrapped to the room there (never past {@code TooltipWrap.MAX_WIDTH}), shrunk on small windows.
	 */
	private void progress(GuiGraphics g, net.minecraft.client.player.LocalPlayer p, float right, float open) {
		List<SaiyanForm> next = SaiyanForms.nextLocked(p);
		Component flicker = SaiyanForms.flickerLine(p);
		if (next.isEmpty() && flicker == null) {
			return;
		}
		float scale = 0.75f;
		int room = (int) Math.min(com.projecthero.mod.client.gui.TooltipWrap.MAX_WIDTH, (right - 8f) / scale);
		if (room < 70) {
			return; // no room beside the wheel in a tiny window
		}
		g.pose().pushPose();
		g.pose().translate(8f, 10f, 0);
		g.pose().scale(scale, scale, 1f);
		int y = 0;
		int maxY = (int) ((this.height - 60) / scale);
		g.drawString(this.font, Component.translatable("screen.projecthero.saiyan.req.title"), 0, y, fade(GOLD, open), true);
		y += 12;
		for (SaiyanForm f : next) {
			if (y > maxY) {
				break;
			}
			g.drawString(this.font, Component.translatable(f.nameKey()), 0, y, fade(SaiyanHud.colour(f), open), true);
			y += 10;
			for (FormattedCharSequence row : this.font.split(SaiyanForms.requirement(p, f), room)) {
				g.drawString(this.font, row, 0, y, fade(0xFFE8E0D0, open), false);
				y += 9;
			}
			y += 4;
		}
		if (flicker != null && y <= maxY) {
			for (FormattedCharSequence row : this.font.split(flicker, room)) {
				g.drawString(this.font, row, 0, y, fade(0xFFFFD84A, open), false);
				y += 9;
			}
		}
		g.pose().popPose();
	}

	/** Centred on {@code x}, shrunk to fit {@code room}. */
	private void text(GuiGraphics g, Component c, float x, float y, float room, float scale, int colour) {
		float fit = Math.min(scale, room / Math.max(1, this.font.width(c)));
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(fit, fit, 1f);
		g.drawString(this.font, c, Math.round(-this.font.width(c) / 2f), 0, colour, true);
		g.pose().popPose();
	}

	private static void flame(GuiGraphics g, float x, float y, float px, int colour, int heart) {
		g.pose().pushPose();
		g.pose().translate(x - 4.5f * px, y - 4.5f * px, 0);
		g.pose().scale(px, px, 1f);
		for (int r = 0; r < FLAME.length; r++) {
			for (int c = 0; c < 9; c++) {
				char ch = FLAME[r].charAt(c);
				if (ch != '.') {
					g.fill(c, r, c + 1, r + 1, ch == '+' ? heart : colour);
				}
			}
		}
		g.pose().popPose();
	}

	private float openEase(float partial) {
		float t = Mth.clamp((ticksOpen + partial) / OPEN_TICKS, 0f, 1f);
		return 1f - (1f - t) * (1f - t);
	}

	private static float smooth(float h) {
		h = Mth.clamp(h, 0f, 1f);
		return h * h * (3f - 2f * h);
	}

	private static int fade(int argb, float a) {
		return (Math.round((argb >>> 24) * Mth.clamp(a, 0f, 1f)) << 24) | (argb & 0xFFFFFF);
	}

	private static int lerp(int c0, int c1, float t) {
		int out = 0;
		for (int shift = 24; shift >= 0; shift -= 8) {
			out |= Math.round(Mth.lerp(t, (c0 >>> shift) & 0xFF, (c1 >>> shift) & 0xFF)) << shift;
		}
		return out;
	}
}
