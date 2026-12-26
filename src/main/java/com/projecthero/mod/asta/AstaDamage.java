package com.projecthero.mod.asta;

import com.projecthero.mod.combat.AntiMagic;
import com.projecthero.mod.combat.HeroToughness;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.7 Asta's damage rules, one {@code ALLOW_DAMAGE} listener:
 * <ul>
 *   <li>Ki Sense Dodge / Devil Step: untouchable for half a second.</li>
 *   <li>C Parry: a hit from the front is stopped; a melee attacker eats the counter; a spell is cut apart.</li>
 *   <li>Demon-Dweller soaks up half of every magic hit as stored magic (fired back by hold G).</li>
 *   <li>v0.18.8 revamp, registered with {@link HeroToughness#registerTier}: Base 30% less (a Super Soldier), Black Form 45%, the
 *   evolved Black Form 55%, Devil Union 60% (the A tier). A magic hit in a Black Form lands at its own share instead, as one combined
 *   factor and one re-issued hit (0.2 with one wing; 0.15 evolved and in Devil Union).
 *   ({@code /kill}, the void) is never cut. Armour still works on top (the re-issued hit goes through vanilla's armour as usual).</li>
 * </ul>
 * Falls are {@code HeroToughness}'s rule ("asta"). v0.18.8: the unlock hooks too -- boss contact, the awakening under 25% health in a
 * boss fight (a killing blow from a boss is turned aside into it), kills, the Archivist falling near a Black-form Asta, and his
 * anti-magic breaking a magic shield ({@link AntiMagic#onPierce}).
 */
public final class AstaDamage {

	private AstaDamage() {
	}

	public static void initialize() {
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(AstaDamage::onAllowDamage);
		// v0.18.8 (user): per form -- Base 30% less, Black 45%, evolved 55%, Devil Union 60% -- on the shared tier cut
		HeroToughness.registerTier("asta", p -> Asta.hasPower(p) ? tierFactor(Asta.form(p)) : 1.0);
		com.projecthero.mod.dampener.PowerHooks.AFTER.register((entity, source, base, taken, blocked) -> {
			if (taken > 0f && source.getEntity() instanceof ServerPlayer p && source.getDirectEntity() == p && Asta.hasPower(p)
					&& AstaItems.isSword(p.getMainHandItem()) && !AntiMagic.striking()) {
				if (Asta.isBoss(entity)) {
					AstaUnlocks.bossContact(p);
				}
				if (AntiMagic.isCaster(entity)) {
					AstaUnlocks.antiMagic(p);
				}
				if (Asta.sword(p) == AstaSword.DESTROYER) {
					Asta.cleanse(p, 8.0, false);
				}
			}
			// v0.18.8: the awakening -- under 25% health in a boss fight, once the 100 kills are done
			if (taken > 0f && entity instanceof ServerPlayer p && Asta.hasPower(p) && p.isAlive()
					&& p.getHealth() <= p.getMaxHealth() * AstaConfig.BLACK_HEALTH && AstaUnlocks.awakeningDue(p)) {
				AstaScenes.awaken(p);
			}
		});
		// v0.18.8: a killing blow in a boss fight with the awakening due becomes the awakening
		com.projecthero.mod.dampener.PowerHooks.DEATH.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer p && Asta.hasPower(p) && !AstaHeart.inSession(p) && AstaUnlocks.awakeningDue(p)) {
				p.setHealth(1f);
				return !AstaScenes.awaken(p);
			}
			return true;
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (source.getEntity() instanceof ServerPlayer p && p != entity && Asta.hasPower(p)
					&& !(entity instanceof net.minecraft.world.entity.decoration.ArmorStand)) {
				AstaUnlocks.kill(p);
			}
			if (entity instanceof com.projecthero.mod.asta.entity.ArchivistBoss && entity.level() instanceof net.minecraft.server.level.ServerLevel level) {
				for (ServerPlayer p : level.players()) {
					if (Asta.hasPower(p) && (p == source.getEntity() || p.distanceToSqr(entity) < 32 * 32)) {
						AstaUnlocks.archivistDown(p);
					}
				}
			}
		});
		// v0.18.8: his anti-magic broke a magic shield
		AntiMagic.onPierce(source -> {
			if (source != null && source.getEntity() instanceof ServerPlayer p && Asta.hasPower(p)) {
				AstaUnlocks.pierced(p);
			}
		});
		// a left click with one of his swords is an anti-magic blow too
		AntiMagic.registerWielder((attacker, source) -> attacker instanceof Player p && Asta.hasPower(p) && source.getDirectEntity() == p
				&& AstaItems.isSword(p.getMainHandItem()));
	}

	/** v0.18.8: the share of a hit that lands in a form: 0.7 Base, 0.55 Black, 0.45 evolved, 0.4 Devil Union. */
	public static float tierFactor(AstaForm form) {
		return switch (form) {
			case BASE -> AstaConfig.BASE_TAKEN;
			case BLACK_PARTIAL -> AstaConfig.BLACK_TAKEN;
			case BLACK_FULL -> AstaConfig.EVOLVED_TAKEN;
			case DEVIL_UNION -> AstaConfig.UNION_TAKEN;
		};
	}

	/** v0.18.8: the share of a magic hit that lands in a form: as {@link #tierFactor} in Base, 0.2 Black, 0.15 evolved and Devil Union. */
	public static float magicTaken(AstaForm form) {
		return switch (form) {
			case BASE -> AstaConfig.BASE_TAKEN;
			case BLACK_PARTIAL -> AstaConfig.BLACK_MAGIC_TAKEN;
			case BLACK_FULL -> AstaConfig.EVOLVED_MAGIC_TAKEN;
			case DEVIL_UNION -> AstaConfig.UNION_MAGIC_TAKEN;
		};
	}

	/** The share of a hit that lands on him (1 for bypass damage): the tier, times the form's magic cut for a magic hit. One factor. Public for the tests. */
	public static float factor(Player player, DamageSource source) {
		if (HeroToughness.bypasses(source)) {
			return 1f;
		}
		AstaForm form = Asta.form(player);
		return AntiMagic.isMagic(source) ? Math.min(tierFactor(form), magicTaken(form)) : tierFactor(form);
	}

	static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (HeroToughness.reissuing() || !(entity instanceof ServerPlayer player) || !Asta.hasPower(player)) {
			return true;
		}
		if (HeroToughness.bypasses(source) || amount <= 0f) {
			return true;
		}
		if (Asta.orbing(player)) {
			return false; // v0.18.10: the transformation orb shields him for its 2 s (the void and /kill still get through)
		}
		if (source.is(DamageTypeTags.IS_FALL)) {
			player.resetFallDistance();
			return false;
		}
		if (AstaMoves.dodging(player)) {
			return false;
		}
		boolean magic = AntiMagic.isMagic(source);
		Entity attacker = source.getEntity();
		Entity direct = source.getDirectEntity();
		if (attacker instanceof LivingEntity boss && Asta.isBoss(boss)) {
			AstaUnlocks.bossContact(player);
		}
		if (Asta.parrying(player)) {
			Entity from = direct != null ? direct : attacker;
			if (from != null && AstaMoves.inFrontOf(player, from)) {
				if (direct instanceof LivingEntity melee && direct == attacker && melee.distanceTo(player) < 6.0) {
					AstaMoves.counter(player, melee);
				} else {
					if (direct != null && direct != attacker && magic) {
						Asta.slice(player, direct);
					} else if (magic) {
						AstaUnlocks.cancelled(player); // a spell turned aside by the blade
					}
					AstaMoves.parried(player);
				}
				if (magic && Asta.sword(player) == AstaSword.DWELLER) {
					AstaMoves.soak(player, amount * AstaConfig.DWELLER_SOAK);
				}
				return false;
			}
		}
		if (magic && Asta.sword(player) == AstaSword.DWELLER) {
			AstaMoves.soak(player, amount * AstaConfig.DWELLER_SOAK);
		}
		if (magic && Asta.form(player).black()) {
			// the tier and the Black Form's magic cut as ONE re-issued hit (the shared cut phase then lets the re-issue through)
			return HeroToughness.cut(player, source, amount, factor(player, source));
		}
		return true; // HeroToughness's cut phase applies the tier
	}
}
