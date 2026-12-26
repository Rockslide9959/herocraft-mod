package com.projecthero.mod.doomarmour;

import com.projecthero.mod.combat.AntiMagic;
import com.projecthero.mod.combat.HeroNaturalArmour;
import com.projecthero.mod.combat.HeroToughness;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doomarmour.data.DoomArmourState;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: what gets through Doom's Armour. Full diamond armour ({@link HeroNaturalArmour}) and a cut with a soft side in each mode: Tech
 * stops 80% of plain hits but only 50% of magic, Sorcery 80% of magic but only 60% of plain hits. The Force Field takes what is left of a
 * hit after that cut until its {@link DoomArmourConfig#FIELD_SOAK} is gone; anti-magic shatters it. The cut runs in
 * {@link HeroToughness#CUT_PHASE}, through its cancel-and-reissue, so it never stacks with another power's.
 */
public final class DoomArmourDamage {
	private DoomArmourDamage() {
	}

	static void initialize() {
		HeroNaturalArmour.register(DoomArmour.KEY, DoomArmour::worn);
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(HeroToughness.CUT_PHASE, DoomArmourDamage::allow);
	}

	/** The share of {@code source}'s hit he still takes with the armour on. */
	public static float factor(Player player, DamageSource source) {
		boolean magic = AntiMagic.isMagic(source);
		return DoomArmour.sorcery(player) ? magic ? DoomArmourConfig.SORCERY_MAGIC : DoomArmourConfig.SORCERY_NORMAL
				: magic ? DoomArmourConfig.TECH_MAGIC : DoomArmourConfig.TECH_NORMAL;
	}

	private static boolean allow(LivingEntity entity, DamageSource source, float amount) {
		if (HeroToughness.reissuing() || amount <= 0f || !(entity instanceof ServerPlayer p) || !DoomArmour.worn(p) || HeroToughness.bypasses(source)) {
			return true;
		}
		if (source.is(DamageTypeTags.IS_FALL)) {
			p.resetFallDistance();
			return false;
		}
		float f = Math.min(factor(p, source), HeroToughness.takenFactor(p));
		if (DoomArmour.fieldUp(p)) {
			if (AntiMagic.pierces(source)) {
				DoomArmourMoves.dropField(p, true);
			} else {
				soak(p, amount * f);
				return false;
			}
		}
		return HeroToughness.cut(p, source, amount, f);
	}

	private static void soak(ServerPlayer p, float amount) {
		if (p.invulnerableTime > 10) {
			return;
		}
		p.invulnerableTime = 20; // the field has the same half second between hits as a body
		DoomArmourState n = DoomArmour.state(p).copy();
		n.field -= amount;
		if (n.field <= 0f) {
			DoomArmourMoves.dropField(p, true);
			return;
		}
		DoomArmour.save(p, n);
		DoomArmour.sound(p, SoundEvents.SHIELD_BLOCK, 0.6f, 1.5f);
		if (p.level() instanceof ServerLevel level) {
			DoomFx.forced(level, DoomFx.GREEN, p.getX(), p.getY() + 1, p.getZ(), 12, 0.8, 0.8, 0.8, 0.05);
		}
	}
}
