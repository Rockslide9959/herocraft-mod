package com.projecthero.mod.client.asta;

import java.util.List;

import org.joml.Matrix4f;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaConfig;
import com.projecthero.mod.asta.AstaForm;
import com.projecthero.mod.asta.data.AstaState;
import com.projecthero.mod.asta.network.AstaActionPayload;
import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.client.gui.PowerWheelScreen;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * v0.18.7 Asta's form wheel (hold H, like the Saiyan's): Base, the Black Form (one wing, or two once evolved) and Devil Union round a ring.
 * Point and let go of H (or click). A locked form shows what it needs; Devil Union with enough training says it starts the Inner Devil
 * fight. The server re-checks everything. Doesn't pause.
 */
public final class AstaFormWheelScreen extends Screen {
	private static final int TRACK = 0xD0080606, FILL = 0xF0121014, FILL_ALT = 0xF0181418, CENTRE = 0xF00A0808;
	private static final int GOLD = 0xFFC8A85A, GOLD_DIM = 0xFF6A5A30, TEXT = 0xFFF2F0E8, TEXT_DIM = 0xFFB0A89A, RED = 0xFFFF5A50;
	private static final int DEAD_ZONE = 22;

	private int hovered = -1;
	private int ticksOpen;
	private boolean held, picked;
	/** Set only by the client screenshot harness. */
	public static volatile boolean stayOpen;
	public static volatile int forceHover = -1;

	public AstaFormWheelScreen() {
		super(Component.translatable("screen.projecthero.asta.form_wheel"));
	}

	/**
	 * Three slices: Base, the Black Form and Devil Union. The Black Form slice is the one-wing form until training evolves it, then the
	 * two-wing form (user: the evolved Black Form, not a separate path).
	 */
	static List<AstaForm> forms() {
		LocalPlayer p = Minecraft.getInstance().player;
		AstaForm black = p != null && Asta.unlocked(p, AstaForm.BLACK_FULL) ? AstaForm.BLACK_FULL : AstaForm.BLACK_PARTIAL;
		return List.of(AstaForm.BASE, black, AstaForm.DEVIL_UNION);
	}

	/** The colour of a form's slice. */
	static int colour(AstaForm f) {
		return switch (f) {
			case BASE -> 0xFFC8A85A;
			case BLACK_PARTIAL -> 0xFF7A7088;
			case BLACK_FULL -> 0xFFB8B0C8;
			case DEVIL_UNION -> 0xFFD01E2E;
		};
	}

	/** Why {@code f} can't be picked now (null = it can), as a player-facing line. Client mirror of {@code Asta.pickForm}. */
	static Component refusal(LocalPlayer p, AstaForm f) {
		AstaState s = Asta.peek(p);
		if (s == null || f == AstaForm.BASE) {
			return null;
		}
		long now = p.level().getGameTime();
		// v0.18.8: a locked form shows its unlock's progress (Saiyan-style)
		if (f == AstaForm.DEVIL_UNION && !s.devilUnion) {
			if (!com.projecthero.mod.asta.AstaUnlocks.heartOpen(s)) {
				return com.projecthero.mod.asta.AstaUnlocks.progress(s, com.projecthero.mod.asta.AstaUnlocks.Unlock.UNION, now);
			}
			return s.heartReadyAt > now ? Component.translatable("screen.projecthero.asta.form_wheel.heart_wait", (s.heartReadyAt - now + 19) / 20) : null;
		}
		if (!Asta.unlocked(p, f)) {
			return com.projecthero.mod.asta.AstaUnlocks.progress(s, f == AstaForm.BLACK_PARTIAL ? com.projecthero.mod.asta.AstaUnlocks.Unlock.BLACK
					: com.projecthero.mod.asta.AstaUnlocks.Unlock.EVOLVED, now);
		}
		if (f == AstaForm.DEVIL_UNION && s.unionReadyAt > now) {
			return Component.translatable("screen.projecthero.asta.form_wheel.union_wait", (s.unionReadyAt - now + 19) / 20);
		}
		if (s.stamina < AstaConfig.FORM_MIN_STAMINA && !p.getAbilities().instabuild) {
			return Component.translatable("message.projecthero.asta.no_stamina");
		}
		return null;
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
		if (mc.player == null || !Asta.hasPower(mc.player) || !mc.player.isAlive()) {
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
		if (mc.player != null && hovered >= 0 && hovered < forms().size() && forms().get(hovered) != Asta.form(mc.player)) {
			AstaClient.send(AstaActionPayload.Action.PICK_FORM, forms().get(hovered).ordinal());
		}
		onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		g.fillGradient(0, 0, this.width, this.height, 0x88000000, 0xC0000000);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null) {
			return;
		}
		List<AstaForm> forms = forms();
		AstaForm cur = Asta.form(p);
		int n = forms.size();
		float outer = Math.max(60f, Math.min(118f, Math.min(this.width * 0.36f, (this.height - 56) / 2f)));
		float inner = outer * 0.54f;
		float cx = this.width / 2f;
		float cy = outer + Math.max(6f, (this.height - 50f - outer * 2f) / 2f);
		double seg = Math.PI * 2 / n;
		hovered = -1;
		if (Math.hypot(mouseX - cx, mouseY - cy) > DEAD_ZONE) {
			double norm = (Math.atan2(mouseY - cy, mouseX - cx) + Math.PI / 2 + Math.PI / n + Math.PI * 2) % (Math.PI * 2);
			hovered = (int) (norm / (Math.PI * 2) * n) % n;
		}
		if (forceHover >= 0 && forceHover < n) {
			hovered = forceHover;
		}
		float disc = inner - 5f;
		VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
		Matrix4f m = g.pose().last().pose();
		PowerWheelScreen.sector(vc, m, cx, cy, disc - 1f, outer + 3f, 0, Math.PI * 2, TRACK);
		PowerWheelScreen.sector(vc, m, cx, cy, outer + 2f, outer + 3f, 0, Math.PI * 2, GOLD_DIM);
		for (int j = 0; j < n; j++) {
			AstaForm f = forms.get(j);
			boolean no = f != cur && refusal(p, f) != null;
			double mid = -Math.PI / 2 + j * seg, e0 = mid - seg / 2, e1 = mid + seg / 2;
			boolean hv = j == hovered;
			float r1 = outer + (hv ? 5f : 0f);
			int fill = no ? 0xF8301A1A : hv ? (colour(f) & 0x00FFFFFF) | 0x70000000 : (j % 2 == 0 ? FILL : FILL_ALT);
			int edge = f == cur ? GOLD : hv ? 0xFFFFFFFF : no ? 0xFF4A3030 : (colour(f) & 0x00FFFFFF) | 0xA0000000;
			PowerWheelScreen.band(vc, m, cx, cy, inner, r1, e0, e1, 1.6f, fill);
			PowerWheelScreen.band(vc, m, cx, cy, r1 - (f == cur ? 3f : 1f), r1, e0, e1, 1.6f, edge);
			PowerWheelScreen.band(vc, m, cx, cy, inner, inner + 1f, e0, e1, 1.6f, edge);
		}
		PowerWheelScreen.sector(vc, m, cx, cy, 0f, disc, 0, Math.PI * 2, CENTRE);
		PowerWheelScreen.sector(vc, m, cx, cy, disc - 2f, disc, 0, Math.PI * 2, GOLD_DIM);
		g.flush();
		for (int j = 0; j < n; j++) {
			AstaForm f = forms.get(j);
			boolean no = f != cur && refusal(p, f) != null;
			double mid = -Math.PI / 2 + j * seg;
			float r = (inner + outer) / 2f;
			float fx = cx + (float) Math.cos(mid) * r, fy = cy + (float) Math.sin(mid) * r;
			text(g, Component.translatable(f.nameKey() + ".short"), fx, fy - 3, outer - inner - 4, 0.85f, no ? 0xFF8A7A70 : f == cur ? GOLD : TEXT);
		}
		AstaForm shown = hovered >= 0 ? forms.get(hovered) : cur;
		Component why = hovered < 0 || shown == cur ? null : refusal(p, shown);
		text(g, Component.translatable(shown.nameKey()), cx, cy - 12, disc * 1.7f, 0.9f, colour(shown));
		float[] moves = com.projecthero.mod.asta.AstaDamageTable.range(shown, com.projecthero.mod.asta.AstaDamageTable.Band.REGULAR);
		float[] supers = com.projecthero.mod.asta.AstaDamageTable.range(shown, com.projecthero.mod.asta.AstaDamageTable.Band.ULTIMATE);
		text(g, Component.translatable("screen.projecthero.asta.form_wheel.power", Math.round(moves[0]), Math.round(moves[1]), Math.round(supers[1])), cx, cy,
				disc * 1.7f, 0.8f, TEXT);
		Component sub = hovered < 0 || shown == cur ? Component.translatable("screen.projecthero.asta.form_wheel.keep")
				: shown == AstaForm.DEVIL_UNION && !Asta.peek(p).devilUnion && why == null ? Component.translatable("screen.projecthero.asta.form_wheel.inner")
						: why != null ? Component.translatable("screen.projecthero.asta.form_wheel.locked") : Component.translatable("screen.projecthero.asta.form_wheel.go");
		text(g, sub, cx, cy + 11, disc * 1.7f, 0.75f, why != null ? RED : TEXT_DIM);
		int y = Math.round(cy + outer + 9);
		g.fill(0, y - 3, this.width, this.height, 0xE0080606);
		Component desc = why != null ? why : Component.translatable("screen.projecthero.asta.form_wheel.desc." + shown.name().toLowerCase(java.util.Locale.ROOT));
		for (FormattedCharSequence row : this.font.split(desc, Math.min(320, this.width - 24))) {
			if (y > this.height - 20) {
				break;
			}
			g.drawString(this.font, row, Math.round(cx - this.font.width(row) / 2f), y, why != null ? RED : TEXT, false);
			y += 10;
		}
		String h = this.font.plainSubstrByWidth(Component.translatable("screen.projecthero.asta.form_wheel.hint").getString(), this.width - 16);
		g.drawString(this.font, h, Math.round(cx - this.font.width(h) / 2f), Math.min(this.height - 12, y + 2), TEXT_DIM, false);
	}

	private void text(GuiGraphics g, Component c, float x, float y, float room, float scale, int colour) {
		float fit = Math.min(scale, room / Math.max(1, this.font.width(c)));
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(fit, fit, 1f);
		g.drawString(this.font, c, Math.round(-this.font.width(c) / 2f), 0, colour, true);
		g.pose().popPose();
	}

	@SuppressWarnings("unused")
	private static float clamp(float v) {
		return Mth.clamp(v, 0f, 1f);
	}
}
