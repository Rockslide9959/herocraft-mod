package com.projecthero.mod.combat;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.ThrownPotion;

/**
 * v0.18.7 (Asta, Black Clover): the small shared registry of what is <em>magic</em> and who <em>cuts</em> it. Any power can join.
 *
 * <h2>Anti-magic wielders</h2>
 * {@link #registerWielder} adds a rule "this hit is an anti-magic blow". Shields and barriers built from magic -- Green Lantern's bubble
 * and dome, Doctor Fate's shield and Ward of Order, Doctor Doom's sorcery shield -- ask {@link #pierces} and let such a hit straight
 * through (Doom's shatters). A power can also wrap its own hits in {@link #strike}, which marks every hit inside as anti-magic.
 *
 * <h2>Magic</h2>
 * {@link #isMagic(DamageSource)}: vanilla magic, the wither, dragon breath, fireballs and sonic booms, anything fired by a registered
 * {@link #registerMagicProjectile magic projectile}, and any hit dealt by a registered {@link #registerCaster caster} (sorcerers, ki users).
 * {@link #isMagicProjectile(Entity)} is what Asta's parry slices apart instead of reflecting.
 *
 * <p>The lists hold functions, never entities or worlds, so nothing here needs clearing between worlds. The {@link #STRIKING} flag is a
 * thread-local set only for the length of one {@link #strike}.
 */
public final class AntiMagic {
	private static final List<BiPredicate<LivingEntity, DamageSource>> WIELDERS = new CopyOnWriteArrayList<>();
	private static final List<Predicate<Entity>> MAGIC_PROJECTILES = new CopyOnWriteArrayList<>();
	private static final List<Predicate<Entity>> CASTERS = new CopyOnWriteArrayList<>();
	/** v0.18.8: told whenever a hit is found to cut through a magic shield ({@link #pierces} said yes). */
	private static final List<java.util.function.Consumer<DamageSource>> PIERCE_LISTENERS = new CopyOnWriteArrayList<>();
	private static final ThreadLocal<Integer> STRIKING = ThreadLocal.withInitial(() -> 0);

	static {
		// vanilla spell-like projectiles: ghast / blaze fireballs, dragon fireballs, wither skulls, wind charges, shulker bullets, potions
		MAGIC_PROJECTILES.add(e -> e instanceof AbstractHurtingProjectile);
		MAGIC_PROJECTILES.add(e -> e instanceof ShulkerBullet || e instanceof ThrownPotion);
	}

	private AntiMagic() {
	}

	// ---------------------------------------------------------------- joining

	/** A rule that makes {@code (attacker, source)} an anti-magic hit. */
	public static void registerWielder(BiPredicate<LivingEntity, DamageSource> rule) {
		WIELDERS.add(rule);
	}

	/** Projectiles that are spells (sliced apart by an anti-magic parry; their hits are magic). */
	public static void registerMagicProjectile(Predicate<Entity> rule) {
		MAGIC_PROJECTILES.add(rule);
	}

	/**
	 * v0.18.8: {@code listener} hears of every hit that cuts through a magic shield (each shield asks {@link #pierces} only when it is
	 * up, so a yes there is a shield broken). Asta counts these toward his unlocks. Register once, at init.
	 */
	public static void onPierce(java.util.function.Consumer<DamageSource> listener) {
		PIERCE_LISTENERS.add(listener);
	}

	/** Attackers whose every hit is magic (sorcerers, ki users, magic mobs). */
	public static void registerCaster(Predicate<Entity> rule) {
		CASTERS.add(rule);
	}

	// ---------------------------------------------------------------- asking

	/** Every hit {@code hit} lands counts as an anti-magic blow. */
	public static void strike(Runnable hit) {
		STRIKING.set(STRIKING.get() + 1);
		try {
			hit.run();
		} finally {
			STRIKING.set(STRIKING.get() - 1);
		}
	}

	/** True inside {@link #strike}. */
	public static boolean striking() {
		return STRIKING.get() > 0;
	}

	/** This hit cuts through magic shields and barriers. Ask it only when a shield is up: a yes is reported to {@link #onPierce}. */
	public static boolean pierces(DamageSource source) {
		boolean yes = piercesQuietly(source);
		if (yes) {
			for (java.util.function.Consumer<DamageSource> l : PIERCE_LISTENERS) {
				l.accept(source);
			}
		}
		return yes;
	}

	private static boolean piercesQuietly(DamageSource source) {
		if (striking()) {
			return true;
		}
		if (source == null || !(source.getEntity() instanceof LivingEntity attacker)) {
			return false;
		}
		for (BiPredicate<LivingEntity, DamageSource> r : WIELDERS) {
			if (r.test(attacker, source)) {
				return true;
			}
		}
		return false;
	}

	public static boolean isMagicProjectile(Entity e) {
		if (e == null) {
			return false;
		}
		for (Predicate<Entity> r : MAGIC_PROJECTILES) {
			if (r.test(e)) {
				return true;
			}
		}
		return false;
	}

	public static boolean isCaster(Entity e) {
		if (e == null) {
			return false;
		}
		for (Predicate<Entity> r : CASTERS) {
			if (r.test(e)) {
				return true;
			}
		}
		return false;
	}

	/** This hit is magic. Never true for {@code /kill}, the void or anything that bypasses invulnerability. */
	public static boolean isMagic(DamageSource source) {
		if (source == null || HeroToughness.bypasses(source)) {
			return false;
		}
		if (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC) || source.is(DamageTypes.WITHER) || source.is(DamageTypes.WITHER_SKULL)
				|| source.is(DamageTypes.DRAGON_BREATH) || source.is(DamageTypes.SONIC_BOOM) || source.is(DamageTypes.FIREBALL)
				|| source.is(DamageTypes.UNATTRIBUTED_FIREBALL) || source.is(DamageTypeTags.WITCH_RESISTANT_TO)) {
			return true;
		}
		if (isMagicProjectile(source.getDirectEntity())) {
			return true;
		}
		return isCaster(source.getEntity());
	}
}
