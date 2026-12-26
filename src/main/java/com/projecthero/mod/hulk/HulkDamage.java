package com.projecthero.mod.hulk;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Where the Hulk touches the rest of the game (v0.13.11, Phase 1):
 * <ul>
 *   <li><b>Rage</b> -- every hit a Gamma player takes (and, as Banner, every hit he deals) feeds
 *       {@link Hulk#onHurt} / {@link Hulk#onDealt}.</li>
 *   <li><b>Fists only</b> -- the Hulk cannot use tools, weapons or bows: attacking with one, drawing a bow /
 *       crossbow / trident, and breaking blocks with a tool are all refused (bare hands and everything else
 *       -- food, blocks, potions -- still work). Firearms are refused in {@code ModNetworking}'s fire
 *       receiver, since firing is its own packet.</li>
 * </ul>
 */
public final class HulkDamage {
	private HulkDamage() {
	}

	private static final ThreadLocal<Boolean> REENTRANT = ThreadLocal.withInitial(() -> false);

	public static void initialize() {
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(HulkDamage::allowDamage);
		// v0.16.4 (user): Banner's death brings the Hulk out (every time); v0.17.7: the Hulk's death downs him -- a fall, the
		// slow change back, and Banner gets up spent (Hulk#tryDeathSave)
		com.projecthero.mod.dampener.PowerHooks.DEATH.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer p && Hulk.tryDeathSave(p, source)));
		// v0.18.7: a squad knockdown changes a Hulk back to Banner and ends any rampage or takeover
		com.projecthero.mod.squad.SquadKnockdown.KNOCKED_DOWN.register(Hulk::knockedDown);
		// v0.13.14: a squad-mate right-clicks the Hulk to climb onto his back (one rider at a time)
		com.projecthero.mod.dampener.PowerHooks.USE_ENTITY.register((player, world, hand, entity, hit) -> {
			if (!world.isClientSide() && player instanceof ServerPlayer rider && entity instanceof ServerPlayer hulk
					&& HulkRiding.tryMount(rider, hulk)) {
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
		com.projecthero.mod.dampener.PowerHooks.AFTER.register((entity, source, base, taken, blocked) -> {
			if (taken <= 0.0f) {
				return;
			}
			if (entity instanceof ServerPlayer hurt && Hulk.hasPower(hurt)) {
				Hulk.onHurt(hurt, taken);
			}
			if (source.getEntity() instanceof ServerPlayer attacker && attacker != entity && Hulk.hasPower(attacker)
					&& entity instanceof LivingEntity) {
				Hulk.onDealt(attacker, taken);
			}
		});

		com.projecthero.mod.dampener.PowerHooks.ATTACK.register((player, world, hand, entity, hit) -> {
			// v0.16.4 (user, "he struggles to hit things"): Fabric fires this from ServerPlayer.attack itself, so it used to cancel
			// the rampage AI's own punches too -- only the player's clicks are refused now, the AI's (driven) punches land
			boolean aiPunch = player instanceof ServerPlayer sp && HulkAbilities.drivenNow(sp);
			if (Hulk.changing(player) || (HulkControl.rampaging(player) && !aiPunch)) {
				return InteractionResult.FAIL; // mid-change, dying -- or (v0.16.4) rampaging: the Hulk picks who he hits
			}
			if (Hulk.isHulk(player) && isForbidden(player.getMainHandItem())) {
				refuse(player);
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
		com.projecthero.mod.dampener.PowerHooks.USE_ITEM.register((player, world, hand) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (Hulk.dying(player)) {
				return InteractionResultHolder.fail(stack); // v0.17.7: downed -- no bows, potions or pearls from the ground
			}
			if (Hulk.isHulk(player) && isForbidden(stack)) {
				refuse(player);
				return InteractionResultHolder.fail(stack);
			}
			return InteractionResultHolder.pass(stack);
		});
		PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
			if (Hulk.isHulk(player) && isForbidden(player.getMainHandItem())) {
				refuse(player);
				return false;
			}
			return true;
		});
	}

	/**
	 * v0.13.14: what hurts the Hulk. Falls, fire and arrows: nothing. Lava: a quarter. Explosions: half. Everything else
	 * in full (his armour, health and regeneration are the defence). ALLOW_DAMAGE is a veto, so a reduction cancels the
	 * hit and re-applies a smaller one behind a re-entrancy guard -- the pattern every power here uses.
	 */
	public static boolean allowDamage(LivingEntity entity, net.minecraft.world.damagesource.DamageSource source, float amount) {
		// v0.13.17: a squad-mate the Hulk just carried or threw lands unhurt
		if (entity instanceof ServerPlayer mate && source.is(net.minecraft.tags.DamageTypeTags.IS_FALL) && HulkGrab.safeLanding(mate)) {
			mate.resetFallDistance();
			return false;
		}
		if (REENTRANT.get() || amount <= 0.0f) {
			return true;
		}
		// v0.17.7: a downed Hulk's Banner just got up -- a moment's protection (only /kill and the void get through)
		if (entity instanceof ServerPlayer up && Hulk.getUpShielded(up)
				&& !source.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)
				&& !source.is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD)) {
			return false;
		}
		// v0.16.4 (user): every hit the Hulk deals is worth +0% (0 rage) to +66.7% (100 rage) more (punch 15 -> 25) -- punches, abilities, anything
		// he is credited with
		float mult = source.getEntity() instanceof ServerPlayer dealer && dealer != entity ? Hulk.damageMultiplier(dealer) : 1.0f;
		if (!(entity instanceof ServerPlayer player) || !Hulk.hasPower(player)
				|| (!Hulk.isHulk(player) && !Hulk.dying(player))) {
			return mult > 1.0001f ? reapply(entity, source, amount * mult) : true;
		}
		if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return true;
		}
		if (Hulk.changing(player)) {
			return false; // nothing gets through while he is changing (v0.16.4: or dying, flat on his back)
		}
		amount *= mult;
		if (source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) {
			player.resetFallDistance();
			return false;
		}
		float factor;
		if (source.is(net.minecraft.world.damagesource.DamageTypes.LAVA)) {
			factor = HulkConfig.LAVA_FACTOR;
		} else if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {
			player.clearFire();
			return false;
		} else if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow) {
			if (player.level() instanceof net.minecraft.server.level.ServerLevel level) {
				level.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, player.getX(), player.getY() + player.getBbHeight() * 0.6,
						player.getZ(), 4, 0.3, 0.3, 0.3, 0.1);
			}
			return false; // arrows bounce off
		} else if (source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {
			factor = HulkConfig.EXPLOSION_FACTOR;
		} else if (com.projecthero.mod.hulk.gladiator.GladiatorGear.isGladiator(player)) {
			factor = 1.0f; // v0.15.3: re-applied below with Gladiator Hulk's 10% cut
		} else {
			return mult > 1.0001f ? reapply(player, source, amount) : true;
		}
		// v0.15.3: Gladiator Hulk (full kit) takes 10% less on top of the Hulk's own rules
		float reduced = com.projecthero.mod.hulk.gladiator.GladiatorGear.reduce(player, amount * factor);
		if (reduced < 0.1f) {
			return false;
		}
		return reapply(player, source, reduced);
	}

	/** Cancels the hit in hand and lands {@code amount} instead, behind the re-entrancy guard. Always false (the veto). */
	private static boolean reapply(LivingEntity entity, net.minecraft.world.damagesource.DamageSource source, float amount) {
		REENTRANT.set(true);
		try {
			entity.hurt(source, amount);
		} finally {
			REENTRANT.set(false);
		}
		return false;
	}

	/** Tools, swords, axes, the mace, bows, crossbows, tridents and the mod's firearms. */
	public static boolean isForbidden(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		var item = stack.getItem();
		return item instanceof net.minecraft.world.item.TieredItem
				|| item instanceof net.minecraft.world.item.ProjectileWeaponItem
				|| item instanceof net.minecraft.world.item.TridentItem
				|| item instanceof net.minecraft.world.item.MaceItem
				|| item instanceof com.projecthero.mod.firearm.item.FirearmItem;
	}

	private static void refuse(Player player) {
		if (player instanceof ServerPlayer sp) {
			Hulk.say(sp, "message.projecthero.hulk.fists_only", ChatFormatting.GREEN);
		}
	}
}
