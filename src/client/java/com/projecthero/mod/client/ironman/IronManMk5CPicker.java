package com.projecthero.mod.client.ironman;

import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.network.IronManActionPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 (user) the <b>Shift + hold C</b> two-option picker -- options either side of the crosshair, the Moon Knight alter picker's
 * controls. Per suit ({@link #optionsFor}):
 * <ul>
 *   <li><b>Mk V Stealth</b>: Suitcase (left) / Cloak (right); while cloaked the same hold DECLOAKS straight away (no picker).</li>
 *   <li><b>Mk VI</b> (v0.17.7 Mk VI round, user): Suitcase (left, the Mk III / Mk V attache fold) / Sentry Mode (right, the Mk VII's
 *       powered Stay / Defense / Follow sentry with the Mk VI's guns).</li>
 * </ul>
 * <ol>
 *   <li>hold Shift+C for {@link EraOneMk5Cloak#PICK_HOLD_TICKS}: the picker opens and the camera holds still;</li>
 *   <li>move the mouse toward an option (the mouse steers a small cursor, {@code mixin.IronManMk5PickerMouseMixin}) -- it lights up;</li>
 *   <li>let go of C, or click, to pick it. Letting go with the cursor still in the middle picks nothing.</li>
 * </ol>
 * Plain C (no Shift) is never this. The choice goes to the server as an {@link IronManActionPayload}, re-checked there
 * ({@code EraOneMk5Cloak.choose} / {@code EraTwoMk6Moves.choose}). Every line of text is wrapped to its box ({@link Font#split}), per
 * the TooltipWrap rule.
 */
public final class IronManMk5CPicker {
	public static final int NONE = -1;
	public static final int LEFT = 0;
	public static final int RIGHT = 1;
	/** Kept for the Mk V callers: its left option is the Suitcase, its right the Cloak. */
	public static final int SUITCASE = LEFT;
	public static final int CLOAK = RIGHT;
	private static final double CURSOR_MAX = 60.0;
	private static final double DEAD_ZONE = 12.0;
	private static final double MOUSE_SCALE = 0.35;
	private static final int OFFSET = 66;
	private static final int BOX_W = 100;
	private static final int PAD = 5;

	/** One suit's two options: the payload each sends and their lang keys. */
	private record Options(IronManActionPayload.Action left, IronManActionPayload.Action right, String leftKey, String rightKey) {
	}

	private static final Options MK5 = new Options(IronManActionPayload.Action.MK5_SUITCASE, IronManActionPayload.Action.MK5_CLOAK,
			"hud.projecthero.ironman.e1mk5.pick_suitcase", "hud.projecthero.ironman.e1mk5.pick_cloak");
	private static final Options MK6 = new Options(IronManActionPayload.Action.MK6_SUITCASE, IronManActionPayload.Action.MK6_SENTRY,
			"hud.projecthero.ironman.e2mk6.pick_suitcase", "hud.projecthero.ironman.e2mk6.pick_sentry");

	private static boolean wasDown;
	private static boolean shiftPress;
	private static int heldTicks;
	private static boolean done;
	private static boolean open;
	private static int openTicks;
	private static double cursorX;
	private static int highlighted = NONE;
	private static Options opened;

	private IronManMk5CPicker() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(IronManMk5CPicker::tick);
		HudRenderCallback.EVENT.register(IronManMk5CPicker::render);
	}

	/** Does this suit's Shift + hold C open the picker (the Mk V, the Mk VI)? Either side. */
	public static boolean hasPicker(String suitId) {
		return optionsFor(suitId) != null;
	}

	private static Options optionsFor(String suitId) {
		if (EraOneMk5Moves.SUIT.equals(suitId)) {
			return MK5;
		}
		if (EraTwoMk6Moves.SUIT.equals(suitId)) {
			return MK6;
		}
		return null;
	}

	public static boolean isOpen() {
		return open;
	}

	/** 0..1 of the Shift+C hold (the HUD's C cell fills with it), or 0 when not holding. */
	public static float holdProgress() {
		return shiftPress && wasDown && !done ? Math.min(1f, heldTicks / (float) EraOneMk5Cloak.PICK_HOLD_TICKS) : open ? 1f : 0f;
	}

	private static String wornPickerSuit(Minecraft mc) {
		Player p = mc.player;
		if (p == null || mc.screen != null || !p.isAlive()) {
			return null;
		}
		String suit = IronManArmor.wornSuitId(p);
		return hasPicker(suit) && IronManArmor.hasChestplate(p, suit) ? suit : null;
	}

	private static void tick(Minecraft mc) {
		String suit = wornPickerSuit(mc);
		if (suit == null) {
			reset();
			wasDown = false;
			return;
		}
		Player player = mc.player;
		boolean down = ModKeyBindings.ABILITY_SLOTS[5].isDown(); // C
		if (down && !wasDown) {
			shiftPress = player.isShiftKeyDown();
			heldTicks = 0;
			done = false;
		}
		if (down && shiftPress && !done) {
			heldTicks++;
			if (!open && heldTicks >= EraOneMk5Cloak.PICK_HOLD_TICKS) {
				if (EraOneMk5Moves.SUIT.equals(suit) && EraOneMk5Cloak.cloaked(player)) {
					// the Mk V cloaked: the hold decloaks, no picker
					ClientPlayNetworking.send(new IronManActionPayload(IronManActionPayload.Action.MK5_DECLOAK));
					done = true;
				} else {
					open = true;
					opened = optionsFor(suit);
					openTicks = 0;
					cursorX = 0.0;
					highlighted = NONE;
					player.playSound(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 0.3f, 1.6f);
				}
			}
			if (open) {
				openTicks++;
			}
		} else if (!down && wasDown && open) {
			confirm(); // let go: pick what the cursor points at
		} else if (!down) {
			reset();
		}
		wasDown = down;
	}

	/** Pick the highlighted option (if any) and close. Also the mouse-click path. */
	public static void confirm() {
		if (open && highlighted != NONE && opened != null) {
			ClientPlayNetworking.send(new IronManActionPayload(highlighted == LEFT ? opened.left() : opened.right()));
		}
		boolean stillDown = wasDown;
		reset();
		done = stillDown; // a click while C is still held: nothing more until C is let go
	}

	private static void reset() {
		open = false;
		heldTicks = 0;
		highlighted = NONE;
		cursorX = 0.0;
		if (!wasDown) {
			shiftPress = false;
			done = false;
		}
	}

	/** Raw mouse movement while open (from the MouseHandler mixin): left / right picks the side; the camera does not turn. */
	public static void onMouseMoved(double dx, double dy) {
		cursorX = Math.max(-CURSOR_MAX, Math.min(CURSOR_MAX, cursorX + dx * MOUSE_SCALE));
		highlighted = Math.abs(cursorX) < DEAD_ZONE ? NONE : cursorX < 0 ? LEFT : RIGHT;
	}

	/** Seconds until the Mk V's cloak can go up again (after it failed to damage), 0 when ready. */
	private static float cloakWait(Player p) {
		TonyStarkState st = p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		if (st == null || p.level() == null) {
			return 0f;
		}
		Long at = st.abilityReadyAt.get(EraOneMk5Moves.SUIT + "/" + EraOneMk5Cloak.CLOAK_ID);
		return at == null ? 0f : Math.max(0f, (at - p.level().getGameTime()) / 20f);
	}

	/** HudRenderCallback: the two option boxes either side of the crosshair, their text wrapped to the box. */
	public static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (!open || opened == null || mc.player == null || mc.options.hideGui) {
			return;
		}
		Font font = mc.font;
		int cx = g.guiWidth() / 2;
		int cy = g.guiHeight() / 2;
		float fade = Math.min(1f, (openTicks + delta.getGameTimeDeltaPartialTick(false)) / 3f);
		int a = Math.max(40, Math.round(fade * 255f)); // never 0: the font treats alpha 0 as opaque
		// the steering cursor on a thin track
		g.fill(cx - (int) CURSOR_MAX / 2, cy + 1, cx + (int) CURSOR_MAX / 2, cy + 2, argb(a / 3, 0x9FE8FF));
		int kx = cx + (int) Math.round(cursorX * 0.5);
		g.fill(kx - 1, cy - 1, kx + 2, cy + 4, argb(a, 0xFFFFFF));
		Component rightDesc;
		boolean rightReady = true;
		if (opened == MK5) {
			float wait = cloakWait(mc.player);
			rightReady = wait <= 0f;
			rightDesc = wait > 0f
					? Component.translatable("hud.projecthero.ironman.e1mk5.pick_cloak.wait", String.format(java.util.Locale.ROOT, "%.0f", Math.ceil(wait)))
					: Component.translatable("hud.projecthero.ironman.e1mk5.pick_cloak.desc", (int) EraOneMk5Cloak.BREAK_DAMAGE);
		} else {
			rightDesc = Component.translatable(opened.rightKey() + ".desc");
		}
		int b1 = option(g, font, cx - OFFSET - BOX_W / 2, cy, a, highlighted == LEFT, Component.translatable(opened.leftKey()),
				Component.translatable(opened.leftKey() + ".desc"), true);
		int b2 = option(g, font, cx + OFFSET - BOX_W / 2, cy, a, highlighted == RIGHT, Component.translatable(opened.rightKey()), rightDesc,
				rightReady);
		List<FormattedCharSequence> hint = font.split(Component.translatable("hud.projecthero.ironman.e1mk5.pick_hint"), OFFSET * 2 + BOX_W);
		int hy = Math.max(b1, b2) + 6; // under the taller box, never over it
		for (FormattedCharSequence line : hint) {
			g.drawString(font, line, cx - font.width(line) / 2, hy, argb(a, 0xA0A0A8), true);
			hy += font.lineHeight + 1;
		}
	}

	/** One option box: a bold title and a wrapped grey line under it, vertically centred on {@code cy}. Returns its bottom edge. */
	private static int option(GuiGraphics g, Font font, int x, int cy, int a, boolean lit, Component title, Component desc, boolean ready) {
		int inner = BOX_W - PAD * 2;
		List<FormattedCharSequence> t = font.split(title, inner);
		List<FormattedCharSequence> d = font.split(desc, inner);
		int h = PAD * 2 + t.size() * (font.lineHeight + 1) + 2 + d.size() * (font.lineHeight + 1);
		int y = cy - h / 2;
		g.fill(x, y, x + BOX_W, y + h, argb(Math.round(a * (lit ? 0.85f : 0.6f)), lit ? 0x1E2A34 : 0x0E1014));
		g.renderOutline(x, y, BOX_W, h, argb(a, lit ? 0x9FE8FF : 0x3A4450));
		int ty = y + PAD;
		for (FormattedCharSequence line : t) {
			g.drawString(font, line, x + BOX_W / 2 - font.width(line) / 2, ty, argb(a, !ready ? 0x808080 : lit ? 0xFFFFFF : 0xD8E6F0), true);
			ty += font.lineHeight + 1;
		}
		ty += 2;
		for (FormattedCharSequence line : d) {
			g.drawString(font, line, x + BOX_W / 2 - font.width(line) / 2, ty, argb(a, lit ? 0xB8D8E8 : 0x8A949C), false);
			ty += font.lineHeight + 1;
		}
		return y + h;
	}

	private static int argb(int alpha, int rgb) {
		return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
	}
}
