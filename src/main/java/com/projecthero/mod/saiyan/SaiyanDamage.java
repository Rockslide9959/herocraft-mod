package com.projecthero.mod.saiyan;

import com.projecthero.mod.saiyan.kit.SaiyanKit;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * The Saiyan's hits, both ways (v0.18.2: nothing multiplies what a Saiyan deals any more; a move's damage is set by Power %).
 * <ul>
 *   <li><b>Taken</b>: none in the second after transforming, none from falls during a move or flight, the Ultra Instinct dodge,
 *   and +20% in Blue Kaioken (a changed hit is cancelled and re-issued behind a guard, vanilla's difficulty scaling undone
 *   first).</li>
 *   <li><b>After</b> a hit lands: the fight watch ({@link Saiyan#onHurt}, {@link Saiyan#onHitLanded}), and a Great Ape's tail
 *   cut by a heavy sword or axe blow.</li>
 * </ul>
 * Left click on a creature is the kit's combo; charging Ki or being held by a move cancels the swing.
 */
public final class SaiyanDamage {
	private static final ThreadLocal<Boolean> REENTRANT = ThreadLocal.withInitial(() -> false);

	private SaiyanDamage() {
	}

	public static void initialize() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(SaiyanDamage::allowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register(SaiyanDamage::afterDamage);
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || !(player instanceof ServerPlayer sp) || !Saiyan.hasPower(sp)) {
				return InteractionResult.PASS;
			}
			if (Saiyan.charging(sp) || SaiyanKit.busy(sp) || Saiyan.form(sp).ape()) {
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
		if (REENTRANT.get() || amount <= 0.0f || !(entity instanceof ServerPlayer victim) || !Saiyan.hasPower(victim)
				|| source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return true;
		}
		if (SaiyanForms.invulnerable(victim)) {
			return false;
		}
		boolean flying = Saiyan.isFlying(victim);
		if (source.is(DamageTypeTags.IS_FALL) && (flying || SaiyanKit.fallSafe(victim)) || source.is(DamageTypes.FLY_INTO_WALL) && flying) {
			victim.resetFallDistance();
			return false;
		}
		if (SaiyanUltraInstinct.tryDodge(victim, source)) {
			return false;
		}
		if (Saiyan.form(victim) == SaiyanForm.SSB_KAIOKEN && victim.invulnerableTime <= 10) {
			reissue(victim, source, amount * SaiyanConfig.SSBK_TAKEN);
			return false;
		}
		return true;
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
		Saiyan.onHurt(victim, attacker);
		if (!blocked && attacker != null && source.getDirectEntity() == attacker && base >= SaiyanConfig.TAIL_CUT_DAMAGE && Saiyan.form(victim).ape()) {
			ItemStack weapon = attacker.getMainHandItem();
			if (weapon.is(ItemTags.SWORDS) || weapon.is(ItemTags.AXES)) {
				loseTail(victim);
			}
		}
	}

	/** The tail is cut off: an ape ends with it. It grows back after a day. */
	public static void loseTail(ServerPlayer p) {
		if (Saiyan.hasTail(p)) {
			SaiyanMoon.setTail(p, false);
			p.displayClientMessage(Component.translatable("message.projecthero.saiyan.tail_lost").withStyle(ChatFormatting.RED), true);
		}
	}

	private static void reissue(LivingEntity target, DamageSource source, float amount) {
		if (source.scalesWithDifficulty()) {
			amount = switch (target.level().getDifficulty()) {
				case HARD -> amount / 1.5f;
				case EASY -> amount >= 2f ? 2f * (amount - 1f) : amount;
				default -> amount;
			};
		}
		REENTRANT.set(true);
		try {
			target.hurt(source, amount);
		} finally {
			REENTRANT.set(false);
		}
	}
}
