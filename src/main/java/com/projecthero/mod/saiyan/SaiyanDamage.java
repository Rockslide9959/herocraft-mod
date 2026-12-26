package com.projecthero.mod.saiyan;

import com.projecthero.mod.saiyan.kit.SaiyanKit;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * The Saiyan's hits, both ways (v0.18.2: nothing multiplies what a Saiyan deals any more; a move's damage is set by Power %).
 * <ul>
 *   <li><b>Taken</b>: none in the second after transforming, none from falls during a move or flight, the Ultra Instinct dodge,
 *   and what does land is cut by the form's toughness ({@link #toughen}).</li>
 *   <li><b>After</b> a hit lands: the fight watch ({@link Saiyan#onHurt}, {@link Saiyan#onHitLanded}).</li>
 * </ul>
 * Left click on a creature is the kit's combo; charging Ki or being held by a move cancels the swing.
 */
public final class SaiyanDamage {
	private SaiyanDamage() {
	}

	public static void initialize() {
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(SaiyanDamage::allowDamage);
		com.projecthero.mod.dampener.PowerHooks.AFTER.register(SaiyanDamage::afterDamage);
		com.projecthero.mod.dampener.PowerHooks.ATTACK.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || !(player instanceof ServerPlayer sp) || !Saiyan.hasPower(sp)) {
				return InteractionResult.PASS;
			}
			if (Saiyan.charging(sp) || SaiyanKit.busy(sp)) {
				return InteractionResult.FAIL;
			}
			if (entity instanceof LivingEntity) {
				SaiyanAbilityManager.attack(sp);
				return InteractionResult.FAIL; // the combo hit is the whole punch
			}
			return InteractionResult.PASS;
		});
	}

	public static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.IS_FALL) && SaiyanKit.landsFromThrow(entity)) {
			return false;
		}
		if (amount <= 0.0f || !(entity instanceof ServerPlayer victim) || !Saiyan.hasPower(victim)
				|| source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return true;
		}
		if (SaiyanForms.invulnerable(victim)) {
			return false;
		}
		boolean flying = Saiyan.isFlying(victim);
		// v0.18.3 (user): no fall damage for a Saiyan, ever -- any height, any form, the Great Ape too (it was under 20 blocks, or in flight / a move)
		if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.FLY_INTO_WALL) && flying) {
			victim.resetFallDistance();
			return false;
		}
		return !SaiyanUltraInstinct.tryDodge(victim, source);
	}

	private static void afterDamage(LivingEntity entity, DamageSource source, float base, float dealt, boolean blocked) {
		if (dealt <= 0f) {
			return;
		}
		LivingEntity attacker = source.getEntity() instanceof LivingEntity l && l != entity ? l : null;
		if (attacker instanceof ServerPlayer p && Saiyan.hasPower(p)) {
			Saiyan.onHitLanded(p, entity);
		}
		if (!(entity instanceof ServerPlayer victim) || !Saiyan.hasPower(victim)) {
			return;
		}
		com.projecthero.mod.saiyan.beacon.KiTransmission.interrupt(victim);
		Saiyan.onHurt(victim, attacker);
		SaiyanUltraEgo.hit(victim, source); // v0.18.7 Vegeta path: every blow taken in Ultra Ego is a stack
	}

	/** The tail is cut off (by a heavy sword or axe blow, {@code SaiyanApe.onTailCut}): an ape ends with it. It grows back after a day. */
	public static void loseTail(ServerPlayer p) {
		if (Saiyan.hasTail(p)) {
			SaiyanMoon.setTail(p, false);
			p.displayClientMessage(Component.translatable("message.projecthero.saiyan.tail_lost").withStyle(ChatFormatting.RED), true);
		}
	}

	/** What a landed hit is worth to a Saiyan in their form. From {@code Player.actuallyHurt}, which each hit reaches exactly once. */
	public static float toughen(Player victim, DamageSource source, float amount) {
		if (com.projecthero.mod.dampener.PowersOff.off(victim)) { // v0.18.11: powers off
			return amount;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !Saiyan.hasPower(victim)) {
			return amount;
		}
		SaiyanForm form = Saiyan.form(victim);
		// v0.18.7: Ultra Ego toughens with its stacks (70% bare, 90% at 10). This runs after the difficulty scaling, once a hit, like every form.
		return amount * (1f - (form == SaiyanForm.ULTRA_EGO ? SaiyanUltraEgo.tough(victim) : form.tough));
	}
}
