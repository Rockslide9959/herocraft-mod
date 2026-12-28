package com.projecthero.mod.client.ironman.nanite;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.nanite.EraFourUnit;
import com.projecthero.mod.ironman.nanite.Nanites;
import com.projecthero.mod.ironman.suit.EraFour;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11 Era IV: how much of a nanotech suit is there to be seen. Under 30% nanites the arms and legs are bare, an empty one is its
 * chest unit and one hand, and while it grows out of the unit (or flows back) the parts come and go in order. Whole parts, nothing drawn
 * twice: it costs nothing.
 */
public final class NaniteView {
	public static final int HEAD = 0, BODY = 1, RIGHT_ARM = 2, LEFT_ARM = 3, LEGS = 4, BOOTS = 5;
	/** How far the suit has to have grown for each part to be there. */
	private static final float[] FROM = { 0.92f, 0.12f, 0.35f, 0.42f, 0.6f, 0.78f };

	private NaniteView() {
	}

	private static float partial() {
		return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
	}

	/** {@link Nanites#stage} of the suit as drawn on {@code wearer} (a stand: what its pieces are stamped with). */
	public static int stage(@Nullable Entity wearer, @Nullable ItemStack stack, String suitId) {
		if (!EraFour.is(suitId)) {
			return Nanites.WHOLE;
		}
		if (wearer instanceof Player p) {
			return Nanites.stage(p.getAttached(ModAttachments.TONY_STARK_STATE), suitId);
		}
		if (stack == null || stack.isEmpty()) {
			return Nanites.WHOLE;
		}
		float share = IronManEnergy.stackIntegrity(stack, suitId) / Math.max(1f, IronManEnergy.maxIntegrity(suitId));
		return Nanites.stage(share, share);
	}

	/** Is this part of the suit there? */
	public static boolean shows(@Nullable Entity wearer, @Nullable ItemStack stack, String suitId, int part) {
		int stage = stage(wearer, stack, suitId);
		if (stage == Nanites.EMPTY && part != RIGHT_ARM || stage == Nanites.STRIPPED && part != HEAD && part != BODY && part != RIGHT_ARM) {
			return false;
		}
		if (wearer instanceof Player p && p.level() != null) {
			EraFourUnit.Clip c = EraFourUnit.clip(p);
			return !c.running() || c.grown(p.level().getGameTime() + partial()) >= FROM[part];
		}
		return true;
	}

	/** Is {@code part} of a worn nanotech suit missing, so the skin's own outer layer shows there? */
	public static boolean bare(Player p, int part) {
		String suit = IronManArmor.wornSuitId(p);
		return EraFour.is(suit) && !shows(p, null, suit, part);
	}

	/** Without a helmet there is no visor. */
	public static boolean visorOff(Player p) {
		return bare(p, HEAD);
	}

	/** Is the chest unit to be drawn: a suit is folded into it, growing out of it, or down to it? */
	public static boolean unit(Player p) {
		EraFourUnit.Clip c = EraFourUnit.clip(p);
		return !c.suit().isEmpty() || bare(p, BODY);
	}

	/** The integrity share the battle damage is painted for: a nanotech suit closes its own holes while it has nanites to spare. */
	public static float damageShare(String suitId, float share) {
		return !EraFour.is(suitId) || share >= Nanites.LOW ? (EraFour.is(suitId) ? 1f : share) : share >= 0.45f ? 0.44f : 0.38f;
	}
}
