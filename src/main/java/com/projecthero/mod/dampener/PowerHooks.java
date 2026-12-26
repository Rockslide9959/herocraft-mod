package com.projecthero.mod.dampener;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: the Fabric events, for a power's own hooks. A power registers here instead of on the event itself and its hook is then skipped while
 * the powers behind it are off ({@link PowersOff}): the hurt player's (toughness, dodges, death saves), or the attacker's when a mob is hit
 * (on-hit effects, drain). A powered player hit by a dampened one keeps their own defence.
 */
public final class PowerHooks {
	public static final AllowDamage DAMAGE = new AllowDamage();
	public static final AllowDeath DEATH = new AllowDeath();
	public static final AfterDamage AFTER = new AfterDamage();
	public static final Attack ATTACK = new Attack();
	public static final AttackBlock ATTACK_BLOCK = new AttackBlock();
	public static final UseItem USE_ITEM = new UseItem();
	public static final UseBlock USE_BLOCK = new UseBlock();
	public static final UseEntity USE_ENTITY = new UseEntity();

	private PowerHooks() {
	}

	private static boolean skips(LivingEntity victim, DamageSource source) {
		return PowersOff.off(victim) || !(victim instanceof Player) && PowersOff.off(source.getEntity());
	}

	public static final class AllowDamage {
		public void register(ServerLivingEntityEvents.AllowDamage hook) {
			ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, s, a) -> skips(e, s) || hook.allowDamage(e, s, a));
		}

		public void register(ResourceLocation phase, ServerLivingEntityEvents.AllowDamage hook) {
			ServerLivingEntityEvents.ALLOW_DAMAGE.register(phase, (e, s, a) -> skips(e, s) || hook.allowDamage(e, s, a));
		}
	}

	public static final class AllowDeath {
		public void register(ServerLivingEntityEvents.AllowDeath hook) {
			ServerLivingEntityEvents.ALLOW_DEATH.register((e, s, a) -> skips(e, s) || hook.allowDeath(e, s, a));
		}

		public void register(ResourceLocation phase, ServerLivingEntityEvents.AllowDeath hook) {
			ServerLivingEntityEvents.ALLOW_DEATH.register(phase, (e, s, a) -> skips(e, s) || hook.allowDeath(e, s, a));
		}
	}

	public static final class AfterDamage {
		public void register(ServerLivingEntityEvents.AfterDamage hook) {
			ServerLivingEntityEvents.AFTER_DAMAGE.register((e, s, base, taken, blocked) -> {
				if (!skips(e, s) && !PowersOff.off(s.getEntity())) {
					hook.afterDamage(e, s, base, taken, blocked);
				}
			});
		}
	}

	public static final class Attack {
		public void register(AttackEntityCallback hook) {
			AttackEntityCallback.EVENT.register((p, l, h, e, hit) -> PowersOff.off(p) ? InteractionResult.PASS : hook.interact(p, l, h, e, hit));
		}
	}

	public static final class AttackBlock {
		public void register(AttackBlockCallback hook) {
			AttackBlockCallback.EVENT.register((p, l, h, pos, dir) -> PowersOff.off(p) ? InteractionResult.PASS : hook.interact(p, l, h, pos, dir));
		}
	}

	public static final class UseItem {
		public void register(UseItemCallback hook) {
			UseItemCallback.EVENT.register((p, l, h) -> PowersOff.off(p) ? InteractionResultHolder.pass(p.getItemInHand(h)) : hook.interact(p, l, h));
		}
	}

	public static final class UseBlock {
		public void register(UseBlockCallback hook) {
			UseBlockCallback.EVENT.register((p, l, h, hit) -> PowersOff.off(p) ? InteractionResult.PASS : hook.interact(p, l, h, hit));
		}
	}

	public static final class UseEntity {
		public void register(UseEntityCallback hook) {
			UseEntityCallback.EVENT.register((p, l, h, e, hit) -> PowersOff.off(p) ? InteractionResult.PASS : hook.interact(p, l, h, e, hit));
		}
	}
}
