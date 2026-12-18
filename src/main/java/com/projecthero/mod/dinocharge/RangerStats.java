package com.projecthero.mod.dinocharge;

import com.projecthero.mod.hero.power.PowerToggles;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * v0.18.7 balance (user: "Power Rangers should have resistance 1 and diamond level Armour when transformed"): natural diamond
 * armour (the shared {@link com.projecthero.mod.combat.HeroNaturalArmour}: +20 armour, +8 toughness, registered in DinoCharge) and Resistance I (topped up, no particles) while morphed. The rest is the
 * City tier the Rangers had on the Miraculous core: +12 max
 * health, +11 melee, +25% speed, +35% jump, Regeneration I), on their own modifier ids now. The Regeneration is topped up only
 * when it runs low (so its heal timer is never reset) and removed on power-down only if it is ours.
 */
public final class RangerStats {
	/** The morph's armour / toughness: the shared natural diamond armour (the ranger_armor ids are only cleared now, for old saves). */
	public static final double ARMOR = com.projecthero.mod.combat.HeroNaturalArmour.ARMOUR;
	public static final double TOUGHNESS = 8.0;
	public static final double HEALTH = 12.0;
	public static final double MELEE = 11.0;
	public static final double SPEED = 0.25;
	public static final double JUMP = 0.35;

	private static final ResourceLocation ARMOR_ID = PowerToggles.id("ranger_armor");
	private static final ResourceLocation TOUGHNESS_ID = PowerToggles.id("ranger_toughness");
	private static final ResourceLocation HEALTH_ID = PowerToggles.id("ranger_health");
	private static final ResourceLocation ATTACK_ID = com.projecthero.mod.combat.MeleeBonus.register(PowerToggles.id("ranger_attack"));
	private static final ResourceLocation SPEED_ID = PowerToggles.id("ranger_speed");
	private static final ResourceLocation JUMP_ID = PowerToggles.id("ranger_jump");

	private static final int REGEN_TICKS = 200;
	/** Resistance I, topped up while morphed (ambient, no particles); removed on power-down only if it is ours. */
	public static final int RESIST_TICKS = 60;
	private static final int RESIST_TOP_UP_BELOW = 30;
	private static final int REGEN_TOP_UP_BELOW = 60;

	private RangerStats() {
	}

	public static void reconcile(ServerPlayer player) {
		if (Rangers.transformed(player)) {
			PowerToggles.clearModifier(player, Attributes.ARMOR, ARMOR_ID);
			PowerToggles.clearModifier(player, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_ID);
			PowerToggles.modifier(player, Attributes.MAX_HEALTH, HEALTH_ID, HEALTH, AttributeModifier.Operation.ADD_VALUE);
			PowerToggles.modifier(player, Attributes.ATTACK_DAMAGE, ATTACK_ID, MELEE, AttributeModifier.Operation.ADD_VALUE);
			PowerToggles.modifier(player, Attributes.MOVEMENT_SPEED, SPEED_ID, SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			PowerToggles.modifier(player, Attributes.JUMP_STRENGTH, JUMP_ID, JUMP, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			MobEffectInstance regen = player.getEffect(MobEffects.REGENERATION);
			if (regen == null || (regen.getAmplifier() == 0 && regen.getDuration() < REGEN_TOP_UP_BELOW)) {
				player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, REGEN_TICKS, 0, true, false, true));
			}
			MobEffectInstance res = player.getEffect(MobEffects.DAMAGE_RESISTANCE);
			if (res == null || (res.getAmplifier() == 0 && res.isAmbient() && res.getDuration() < RESIST_TOP_UP_BELOW)) {
				player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, RESIST_TICKS, 0, true, false, true));
			}
		} else {
			MobEffectInstance res = player.getEffect(MobEffects.DAMAGE_RESISTANCE);
			if (res != null && res.getAmplifier() == 0 && res.isAmbient() && res.getDuration() <= RESIST_TICKS) {
				player.removeEffect(MobEffects.DAMAGE_RESISTANCE);
			}
			MobEffectInstance regen = player.getEffect(MobEffects.REGENERATION);
			if (regen != null && regen.getAmplifier() == 0 && regen.isAmbient() && regen.getDuration() <= REGEN_TICKS) {
				player.removeEffect(MobEffects.REGENERATION);
			}
			PowerToggles.clearModifier(player, Attributes.ARMOR, ARMOR_ID);
			PowerToggles.clearModifier(player, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_ID);
			PowerToggles.clearModifier(player, Attributes.MAX_HEALTH, HEALTH_ID);
			PowerToggles.clearModifier(player, Attributes.ATTACK_DAMAGE, ATTACK_ID);
			PowerToggles.clearModifier(player, Attributes.MOVEMENT_SPEED, SPEED_ID);
			PowerToggles.clearModifier(player, Attributes.JUMP_STRENGTH, JUMP_ID);
		}
		com.projecthero.mod.combat.HeroNaturalArmour.reconcile(player); // now, not on the next server tick
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}
}
