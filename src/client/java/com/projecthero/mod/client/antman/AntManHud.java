package com.projecthero.mod.client.antman;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.antman.AntMan;
import com.projecthero.mod.antman.AntManAbilityManager;
import com.projecthero.mod.antman.AntManConfig;
import com.projecthero.mod.antman.data.AntManState;
import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.visual.MutationMeters;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * v0.18.11: the Ant-Man HUD on the newest powers' look ({@link VanillaHud.Stack}, bottom-right), shown whenever the suit owns the keys:
 * <pre>
 *   TINY  Helmet off                         status tags: the size (TINY / GIANT-MAN 3x / 5x) and the helmet when folded away
 *   ANT-MAN (Hank Pym)
 *   Red  [Meter =========-----]  63          the Red (shrink) tank
 *   Blue [Meter =============-]  88          the Blue (grow) tank
 *   +----+----+----+----+----+----+          R G Z X C V for his current size: cooldown sweep + seconds, the Shift move's as the bar;
 *   | R  | G  | Z  | X  | C  | V  |          greyed when he can't pay for it; yellow while Shift shows the Shift moves
 *   +----+----+----+----+----+----+
 * </pre>
 * Hold Left-Alt for the move names (they change with his size).
 */
public final class AntManHud {
	private static final int NAME = 0xFFE2E2E2;
	private static final int RED = 0xFFE8283C;
	private static final int RED_TEXT = 0xFFFF6070;
	private static final int BLUE = 0xFF3C7CFF;
	private static final int BLUE_TEXT = 0xFF8AB0FF;

	/** Set only by the film harness: the HUD draws as if the player were sneaking. */
	public static volatile boolean forceShift;

	private AntManHud() {
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.options.hideGui || !AntMan.ownsKeys(p)) {
			return;
		}
		AntManState s = AntMan.peek(p);
		if (s == null) {
			return;
		}
		long now = mc.level.getGameTime();
		boolean shift = forceShift || p.isShiftKeyDown();
		VanillaHud.Stack st = VanillaHud.Stack.bottomRightOwned(g, VanillaHud.ORDER.length).keys(VanillaHud.ORDER.length);
		for (int i = 0; i < VanillaHud.ORDER.length; i++) {
			AbilitySlot slot = VanillaHud.ORDER[i];
			String[] ids = AntManAbilityManager.idsOf(slot, s.size);
			if (ids.length == 0) {
				continue;
			}
			String id = ids[shift ? 1 : 0];
			String other = ids[shift ? 0 : 1];
			int cd = id == null ? 0 : AntMan.cooldownRemaining(p, id);
			float frac = cd / (float) Math.max(1, AntManAbilityManager.maxCooldown(id));
			float otherFrac = other == null ? 0f : AntMan.cooldownRemaining(p, other) / (float) Math.max(1, AntManAbilityManager.maxCooldown(other));
			float[] cost = AntManAbilityManager.cost(id);
			boolean usable = id != null && (p.getAbilities().instabuild || (s.red + 1.0e-3f >= cost[0] && s.blue + 1.0e-3f >= cost[1]));
			boolean active = slot == AbilitySlot.SLOT_3 && shift && p.getVehicle() instanceof com.projecthero.mod.antman.entity.AntEntity;
			st.slot(i, VanillaHud.keyLabel(slot), usable || active, shift, Math.min(1f, frac), VanillaHud.seconds(cd), Math.min(1f, otherFrac), active);
		}
		float blue = Mth.clamp(s.blue, 0f, AntManConfig.TANK_MAX);
		float red = Mth.clamp(s.red, 0f, AntManConfig.TANK_MAX);
		boolean burning = s.size == AntManState.SIZE_GIANT;
		int blueColour = burning && (now / 6) % 2 == 0 ? BLUE_TEXT : BLUE;
		st.meter(Component.translatable("hud.projecthero.antman.blue"), blue / AntManConfig.TANK_MAX, blueColour, String.valueOf(Math.round(blue)), BLUE_TEXT,
				MutationMeters.Style.METER);
		st.meter(Component.translatable("hud.projecthero.antman.red"), red / AntManConfig.TANK_MAX, RED, String.valueOf(Math.round(red)), RED_TEXT,
				MutationMeters.Style.METER);
		st.title(Component.translatable(s.suit == AntManState.SUIT_SCOTT ? "hud.projecthero.antman.title_scott" : "hud.projecthero.antman.title_hank"), NAME);

		List<VanillaHud.Tag> tags = new ArrayList<>();
		if (s.size == AntManState.SIZE_TINY) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.antman.tiny").getString(), RED_TEXT));
		} else if (s.size == AntManState.SIZE_GIANT) {
			float base = AntMan.scaleOf(AntManState.SIZE_GIANT, s.suit);
			boolean surge = p.getScale() > base * 1.1f; // v0.18.11: the Size Surge (V)
			float step = Math.min(s.suit == AntManState.SUIT_SCOTT ? AntManConfig.SURGE_SCOTT : AntManConfig.SURGE_HANK,
					(float) (AntManConfig.SCALE_CEILING / base));
			float shown = surge ? base * step : base;
			// v0.18.11: his height in blocks (17 / 25, surging 22 / 29), not the scale
			String sx = String.valueOf(Math.round(shown * 1.8f));
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.antman.giant", sx).getString(), BLUE_TEXT));
			if (surge) {
				tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.antman.surge").getString(), BLUE_TEXT));
			}
		}
		if (!s.helmetOn) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.antman.helmet_off").getString(), 0xFF9A9A9A));
		}
		st.tags(tags);

		if (MoveListOverlay.held()) {
			List<MoveListOverlay.Row> rows = new ArrayList<>();
			rows.add(MoveListOverlay.Row.of("H", Component.translatable("projecthero.antman.ability.shrink"),
					Component.translatable("projecthero.antman.ability.giant_man")));
			rows.add(MoveListOverlay.Row.of("N", Component.translatable("projecthero.antman.ability.helmet"), null));
			for (AbilitySlot slot : VanillaHud.ORDER) {
				String[] ids = AntManAbilityManager.idsOf(slot, s.size);
				if (ids.length > 0) {
					rows.add(MoveListOverlay.Row.of(VanillaHud.keyLabel(slot),
							ids[0] == null ? Component.translatable("projecthero.antman.ability.none") : Component.translatable("projecthero.antman.ability." + ids[0]),
							ids[1] == null ? null : Component.translatable("projecthero.antman.ability." + ids[1])));
				}
			}
			st.moveList(rows);
		}
	}
}
