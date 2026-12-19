package com.projecthero.mod.client.dinocharge;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.hero.visual.MutationMeters;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind;
import com.projecthero.mod.dinocharge.zord.MegazordEntity;
import com.projecthero.mod.dinocharge.zord.ZordEntity;
import com.projecthero.mod.dinocharge.zord.ZordMoves;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.7: the HUD while riding a Zord or the Megazord -- the key boxes become the Zord's moves (same R G Z X C V row, no H / N),
 * a Meter with its health, and the Left-Alt move list.
 */
public final class ZordHud {
	private ZordHud() {
	}

	private static String move(String id) {
		return "projecthero.dinocharge.zord_move." + id;
	}

	/** Fill the key boxes for the Zord / Megazord being ridden. False when not riding (the kit's keys show). */
	public static boolean keys(VanillaHud.Stack stack, Player player, boolean shift) {
		if (player.getVehicle() instanceof ZordEntity z && z.isOwner(player)) {
			Kind k = z.kind();
			// order R G Z X C V
			box(stack, 0, "R", z, ZordMoves.R, false);
			box(stack, 1, "G", z, ZordMoves.G, false);
			box(stack, 2, "Z", z, ZordMoves.FINISHER, true);
			box(stack, 3, "X", z, ZordMoves.X, k == Kind.PARA && z.flying());
			box(stack, 4, "C", z, ZordMoves.C, false);
			stack.slot(5, "V", true, shift, 0f, 0, 0f, false);
			return true;
		}
		if (player.getVehicle() instanceof MegazordEntity mz) {
			boolean pilot = mz.isPilot(player);
			if (pilot) {
				mzBox(stack, 0, "R", mz, ZordMoves.MZ_SWORD, false);
				mzBox(stack, 1, "G", mz, ZordMoves.MZ_BEAM, mz.hasFlag(MegazordEntity.FLAG_BEAM));
				mzBox(stack, 2, "Z", mz, ZordMoves.MZ_FINAL, mz.hasFlag(MegazordEntity.FLAG_FINAL));
				mzBox(stack, 3, "X", mz, ZordMoves.MZ_STOMP, false);
				mzBox(stack, 4, "C", mz, ZordMoves.MZ_GUARD, mz.hasFlag(MegazordEntity.FLAG_GUARD));
			} else {
				stack.slot(0, "R", true, false, 0f, 0, 0f, false);
				for (int i = 1; i < 5; i++) {
					stack.slot(i, VanillaHud.keyLabel(VanillaHud.ORDER[i]), false, false, 0f, 0, 0f, false);
				}
			}
			stack.slot(5, "V", true, shift, 0f, 0, 0f, false);
			return true;
		}
		return false;
	}

	private static void box(VanillaHud.Stack stack, int i, String label, ZordEntity z, int move, boolean active) {
		int cd = z.cooldownLeft(move);
		float frac = Math.min(1f, cd / (float) Math.max(1, ZordMoves.COOLDOWN[move]));
		stack.slot(i, label, z.isActive(), false, frac, VanillaHud.seconds(cd), 0f, active);
	}

	private static void mzBox(VanillaHud.Stack stack, int i, String label, MegazordEntity mz, int move, boolean active) {
		int cd = mz.cooldownLeft(move);
		float frac = Math.min(1f, cd / (float) Math.max(1, ZordMoves.MZ_COOLDOWN[move]));
		stack.slot(i, label, mz.isActive(), false, frac, VanillaHud.seconds(cd), 0f, active);
	}

	/** The vehicle's health (Meter). */
	public static void health(VanillaHud.Stack stack, Player player) {
		float hp, max;
		int colour;
		Component label;
		if (player.getVehicle() instanceof ZordEntity z) {
			hp = z.getHealth();
			max = z.getMaxHealth();
			colour = z.energem().glow() & 0xFFFFFF;
			label = Component.translatable("hud.projecthero.dinocharge.zord_hp");
		} else if (player.getVehicle() instanceof MegazordEntity mz) {
			hp = mz.getHealth();
			max = mz.getMaxHealth();
			colour = 0xFFD040;
			label = Component.translatable("projecthero.dinocharge.formation." + mz.formation().id); // v0.18.8: the formation's name
		} else {
			return;
		}
		float frac = Mth.clamp(hp / Math.max(1f, max), 0f, 1f);
		int c = frac < 0.25f ? 0xFF5050 : colour;
		stack.meter(label, frac, c, String.valueOf(Mth.ceil(hp)), VanillaHud.GOLD, MutationMeters.Style.METER);
		if (player.getVehicle() instanceof MegazordEntity mz) {
			// v0.18.8: each arm's form, for everyone aboard
			var f = mz.formation();
			stack.wrapped(Component.translatable("hud.projecthero.dinocharge.mz_arms",
					Component.translatable(com.projecthero.mod.dinocharge.zord.MegazordActions.armFormKey(f.left, mz.armHand(true))),
					Component.translatable(com.projecthero.mod.dinocharge.zord.MegazordActions.armFormKey(f.right, mz.armHand(false)))), VanillaHud.GOLD);
		}
	}

	/** The Left-Alt list while riding (null when not riding). */
	public static @Nullable List<MoveListOverlay.Row> moveList(Player player) {
		List<MoveListOverlay.Row> rows = new ArrayList<>();
		if (player.getVehicle() instanceof ZordEntity z) {
			for (String id : ZordMoves.guideIds(z.kind())) {
				rows.add(MoveListOverlay.Row.of(ZordMoves.keyLabel(id), Component.translatable(move(id)), null));
			}
			return rows;
		}
		if (player.getVehicle() instanceof MegazordEntity mz) {
			if (mz.isPilot(player)) {
				for (String id : ZordMoves.megazordGuideIds()) {
					if (!id.equals("mz_assist")) {
						rows.add(MoveListOverlay.Row.of(ZordMoves.keyLabel(id), Component.translatable(move(id)), null));
					}
				}
			} else {
				com.projecthero.mod.dinocharge.Energem en = com.projecthero.mod.dinocharge.Rangers.energem(player);
				Kind k = en == null ? null : en.zord;
				String assist = k == null ? "mz_assist" : "mz_assist_" + k.name().toLowerCase(java.util.Locale.ROOT);
				rows.add(MoveListOverlay.Row.of("R", Component.translatable(move(assist)), null));
				rows.add(MoveListOverlay.Row.of(ZordMoves.keyLabel(ZordMoves.ARM_FORM), Component.translatable(move(ZordMoves.ARM_FORM)), null));
				rows.add(MoveListOverlay.Row.of("Shift+V", Component.translatable(move(ZordMoves.DISMOUNT)), null));
			}
			return rows;
		}
		return null;
	}
}
