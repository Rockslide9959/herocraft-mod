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
 *   <li>A tier (user, 2026-12-14): registered with {@link HeroToughness#registerTier} -- 60% less in Base and both Black Forms, 70% ("lower
 *   S") in Devil Union. A magic hit in a Black Form also takes its magic cut, as one combined factor and one re-issued hit (0.2; 0.15 in
 *   the evolved two-wing form).
 *   ({@code /kill}, the void) is never cut. Armour still works on top (the re-issued hit goes through vanilla's armour as usual).</li>
 * </ul>
 * Falls are {@code HeroToughness}'s rule ("asta"). Also: his melee hits with a drawn sword train him ({@code AFTER_DAMAGE}).
 */
public final class AstaDamage {

	private AstaDamage() {
	}

	public static void initialize() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(AstaDamage::onAllowDamage);
		// v0.18.7 (user): A tier -- 60% less in Base and both Black Forms, 70% ("lower S") in Devil Union, on the shared tier cut
		HeroToughness.registerTier("asta", p -> Asta.hasPower(p) ? tierFactor(Asta.form(p)) : 1.0);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (taken > 0f && source.getEntity() instanceof ServerPlayer p && source.getDirectEntity() == p && Asta.hasPower(p)
					&& AstaItems.isSword(p.getMainHandItem()) && !AntiMagic.striking()) {
				Asta.train(p, Asta.isBoss(entity) ? AstaConfig.MASTERY_BOSS_HIT : AstaConfig.MASTERY_HIT);
				if (Asta.sword(p) == AstaSword.DESTROYER) {
					Asta.cleanse(p, 8.0, false);
				}
			}
		});
		// a left click with one of his swords is an anti-magic blow too
		AntiMagic.registerWielder((attacker, source) -> attacker instanceof Player p && Asta.hasPower(p) && source.getDirectEntity() == p
				&& AstaItems.isSword(p.getMainHandItem()));
	}

	/** The tier share for a form: 0.4, or 0.3 in Devil Union. */
	public static float tierFactor(AstaForm form) {
		return form == AstaForm.DEVIL_UNION ? AstaConfig.UNION_TAKEN_FACTOR : AstaConfig.TAKEN_FACTOR;
	}

	/** The extra magic cut of a form (1 = none): Black Form 0.5, the evolved two-wing Black Form 0.375, Devil Union 0.5. */
	public static float magicFactor(AstaForm form) {
		return form == AstaForm.BLACK_FULL ? AstaConfig.EVOLVED_MAGIC_FACTOR : form.black() ? AstaConfig.BLACK_MAGIC_FACTOR : 1f;
	}

	/** The share of a hit that lands on him (1 for bypass damage): the tier, times the form's magic cut for a magic hit. One factor. Public for the tests. */
	public static float factor(Player player, DamageSource source) {
		if (HeroToughness.bypasses(source)) {
			return 1f;
		}
		AstaForm form = Asta.form(player);
		float f = tierFactor(form);
		if (AntiMagic.isMagic(source)) {
			f *= magicFactor(form);
		}
		return f;
	}

	static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (HeroToughness.reissuing() || !(entity instanceof ServerPlayer player) || !Asta.hasPower(player)) {
			return true;
		}
		if (HeroToughness.bypasses(source) || amount <= 0f) {
			return true;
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
		if (Asta.parrying(player)) {
			Entity from = direct != null ? direct : attacker;
			if (from != null && AstaMoves.inFrontOf(player, from)) {
				if (direct instanceof LivingEntity melee && direct == attacker && melee.distanceTo(player) < 6.0) {
					AstaMoves.counter(player, melee);
				} else {
					if (direct != null && direct != attacker && magic) {
						Asta.slice((net.minecraft.server.level.ServerLevel) player.level(), direct);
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
