package com.projecthero.mod.client.cosmetic;

import com.projecthero.mod.cosmetic.ArmourLook;
import com.projecthero.mod.cosmetic.CosmeticsMod;

import net.minecraft.client.Minecraft;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.8 (user): what the armour layers ask -- how opaque a player's armour piece is drawn. Reads the synced
 * {@link CosmeticsMod#ARMOUR_LOOK} of whoever is being drawn, so every client sees the same; while the comma menu is open the local
 * player's unsent draft is used instead ({@link #preview}) so the model in the menu and in the world follow the sliders at once.
 */
public final class ArmourLookClient {
	/** Below this the enchantment glint is left off: the glint is additive and can't fade, so it would float over see-through armour. */
	public static final float GLINT_MIN = 0.5f;

	/** The menu's draft for the local player (null = none). A value, not a world or entity reference. */
	private static ArmourLook preview;

	private ArmourLookClient() {
	}

	public static void preview(ArmourLook look) {
		preview = look;
	}

	public static ArmourLook look(LivingEntity e) {
		if (!(e instanceof Player p)) {
			return ArmourLook.DEFAULT;
		}
		if (preview != null && p == Minecraft.getInstance().player) {
			return preview;
		}
		return CosmeticsMod.look(p);
	}

	public static float alpha(LivingEntity e, EquipmentSlot slot) {
		return look(e).alpha(slot);
	}

	/**
	 * Hero suits with their own models (GeckoLib armour items) are the power's look and are left alone; the setting covers armour
	 * drawn by the armour layers (vanilla armour, mod armour, elytra).
	 */
	public static boolean covers(ItemStack stack) {
		return !stack.isEmpty() && !(stack.getItem() instanceof software.bernie.geckolib.animatable.GeoItem);
	}

	/** {@code colour} with its alpha scaled. */
	public static int fade(int colour, float alpha) {
		int a = Math.round(FastColor.ARGB32.alpha(colour) * alpha);
		return (a << 24) | (colour & 0xFFFFFF);
	}
}
