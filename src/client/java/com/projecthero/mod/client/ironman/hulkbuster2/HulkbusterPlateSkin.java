package com.projecthero.mod.client.ironman.hulkbuster2;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.ironman.IronManBattleDamage;
import com.projecthero.mod.ironman.HulkbusterHealth;
import com.projecthero.mod.ironman.IronManDamageTiers;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterSwap;
import com.projecthero.mod.ironman.suit.EraThree;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.12 Hulkbuster V2: how battered each of its six parts looks. Five sheets ({@code textures/armor/hulkbuster_2_body*.png}): clean, scratched,
 * cracked, torn -- by what the suit has left -- and wrecked, for a part that is destroyed.
 */
public final class HulkbusterPlateSkin {
	static final int LEVELS = 5, WRECKED = 4;
	private static final ResourceLocation[] PLATES = new ResourceLocation[LEVELS], LIGHTS = new ResourceLocation[LEVELS];

	static {
		for (int i = 0; i < LEVELS; i++) {
			String name = "textures/armor/" + EraThree.HULKBUSTER + "_body" + (i == 0 ? "" : "_d" + i);
			PLATES[i] = ProjectHeroMod.id(name + ".png");
			LIGHTS[i] = ProjectHeroMod.id(name + "_glow.png");
		}
	}

	private HulkbusterPlateSkin() {
	}

	static ResourceLocation plates(int level) {
		return PLATES[level];
	}

	static ResourceLocation lights(int level) {
		return LIGHTS[level];
	}

	/** Of a suit with {@code fraction} of its integrity left: a picture for every three of the nine tiers all suits have. */
	private static int level(float fraction) {
		int tier = IronManDamageTiers.tier(fraction);
		return tier <= 0 ? 0 : Math.min(WRECKED - 1, 1 + (tier - 1) / 3);
	}

	private static int[] levels(HulkbusterHealth.State s) {
		int[] out = new int[HulkbusterPlates.COUNT];
		for (int i = 0; i < out.length; i++) {
			out[i] = s.gone(i) ? WRECKED : level(s.fraction());
		}
		return out;
	}

	/** By part, on {@code wearer} (a player, or a stand with a parked suit at {@code fraction} of its integrity), or of the piece alone. */
	static int[] levels(@Nullable Entity wearer, @Nullable ItemStack piece, float fraction) {
		if (wearer instanceof Player p && HulkbusterPlates.wearing(p)) {
			return levels(HulkbusterPlates.of(p));
		}
		ItemStack chest = wearer instanceof LivingEntity e ? e.getItemBySlot(EquipmentSlot.CHEST) : piece;
		return chest == null ? new int[HulkbusterPlates.COUNT] : levels(HulkbusterPlates.read(chest, fraction * IronManEnergy.maxIntegrity(EraThree.HULKBUSTER)));
	}

	/** Are its lights out this moment (a badly damaged suit flickers)? */
	static boolean out(Entity wearer, float fraction) {
		return IronManBattleDamage.flickerOff(wearer, IronManDamageTiers.tier(fraction));
	}

	/** How worn {@code p}'s suit looks once the new part is on: a spare already looks like that, so nothing jumps when it locks. */
	static int mended(Player p) {
		HulkbusterHealth.State s = HulkbusterPlates.of(p);
		HulkbusterSwap swap = HulkbusterPlates.swap(p);
		boolean coming = swap.active() && s.gone(swap.part()); // (once it is fitted the 10% are in already)
		return level(coming ? HulkbusterHealth.afterPod(s.integrity(), s.max()) / s.max() : s.fraction());
	}
}
