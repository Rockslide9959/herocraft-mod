package com.projecthero.mod.hero.power;

import java.util.ArrayList;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.ExperimentalPowers;
import com.projecthero.mod.hero.Power;
import com.projecthero.mod.hero.Powers;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

/**
 * Passive damage rules from experimental powers (fall/fire/explosion/lightning/freeze resistances).
 * One global {@code ALLOW_DAMAGE} listener keyed off the player's <em>active</em> power. Never
 * touches Thor -- {@code ThorPassives.onAllowDamage} is a separate listener.
 *
 * <p>Fabric's {@code ALLOW_DAMAGE} is a boolean veto with no "reduce amount", so partial reductions
 * are done by cancelling the hit and re-applying a smaller one, guarded by a thread-local flag so
 * the re-applied hit passes straight through.
 */
public final class HeroDamageRules {
	private static final ThreadLocal<Boolean> REENTRANT = ThreadLocal.withInitial(() -> false);

	private HeroDamageRules() {
	}

	public static void initialize() {
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(HeroDamageRules::onAllowDamage);
	}

	private static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (REENTRANT.get() || !(entity instanceof ServerPlayer player)) {
			return true;
		}
		java.util.Set<String> owned = ExperimentalPowers.state(player).ownedPowers;
		if (owned.isEmpty()) {
			return true;
		}

		// v0.9.3 -- persistent power stacking: EVERY owned Experimental Tier power's passive damage rule
		// applies at once, not just the selected one's. Immunities from any power cancel the hit
		// outright; partial reductions from several powers multiply together and are applied in one
		// re-issued hit at the end.
		boolean cancel = false;
		float factor = 1.0f;
		for (String key : new ArrayList<>(owned)) {
			Power active = Powers.byKey(key);
			if (active == null) {
				continue;
			}
			Verdict v = ruleFor(player, active, source, amount);
			if (v.cancel) {
				cancel = true;
			}
			factor *= v.factor;
		}

		if (cancel) {
			return false;
		}
		// v0.17.7 City tier: however many owned mutations stack their reductions, together they take at most half a hit
		// off (HeroConfig.mutationMaxDamageReduction). Immunities above (phasing, dodges) and fall damage (movement
		// utility) are left alone.
		if (!source.is(DamageTypeTags.IS_FALL)) factor = Math.max(factor, 1.0f - (float) com.projecthero.mod.hero.HeroConfig.get().mutationMaxDamageReduction);
		if (Math.abs(factor - 1.0f) > 0.001f) { // v0.16.5: also > 1 (Elasticity's fire weakness)
			return reduce(player, source, amount, factor);
		}
		return true;
	}

	/** The multiplicative reduction / immunity a single owned power contributes for this hit. */
	private record Verdict(boolean cancel, float factor) {
		static final Verdict NONE = new Verdict(false, 1.0f);

		static Verdict immune() {
			return new Verdict(true, 1.0f);
		}

		static Verdict mult(float f) {
			return new Verdict(false, f);
		}
	}

	private static Verdict ruleFor(ServerPlayer player, Power active, DamageSource source, float amount) {
		boolean fall = source.is(DamageTypeTags.IS_FALL);

		// Sonic Jump / Recoil Jump: a short window of fall immunity after the launch.
		if (fall) {
			long noFallUntil = (long) ExperimentalPowers.getResource(player, active, "no_fall_until");
			if (noFallUntil > player.level().getGameTime()) {
				player.resetFallDistance();
				return Verdict.immune();
			}
		}

		switch (active.key()) {
			case "power_01_super_strength" -> {
				// v0.14.5: no passive mitigation any more -- only Maximum Effort hardens the body (30% less
				// damage from everything but falls) while it runs.
				if (!fall && com.projecthero.mod.hero.power.p01.SuperStrengthHandlers.maxEffortActive(player)) {
					return Verdict.mult(0.7f);
				}
			}
			case "power_03_flight" -> {
				// v0.16.5 rework: no fall damage; projectiles miss during a Barrel Roll
				if (com.projecthero.mod.hero.power.p03.FlightHandlers.damageFactor(player, source) < 0.0f) {
					return Verdict.immune();
				}
			}
			case "power_16_spider_climbing_adhesion" -> {
				if (fall) {
					player.resetFallDistance();
					return Verdict.immune();
				}
			}
			case "power_17_elasticity" -> {
				// v0.16.5 rework: no fall damage; the balloon / ball bounce projectiles off; blunt hits (melee,
				// explosions) -25%, fire and lava +25% (the one rule here that RAISES damage), the balloon -60%
				float elasticFactor = com.projecthero.mod.hero.power.p17.ElasticityHandlers.damageFactor(player, source);
				if (elasticFactor < 0.0f) {
					return Verdict.immune();
				}
				if (Math.abs(elasticFactor - 1.0f) > 0.001f) {
					return Verdict.mult(elasticFactor);
				}
			}
			case "power_24_wind_manipulation" -> {
				// v0.16.5 rework: no fall damage at all
				if (fall && com.projecthero.mod.hero.power.p24.WindHandlers.fallImmune(player)) {
					player.resetFallDistance();
					return Verdict.immune();
				}
			}
			case "power_18_density_manipulation" -> {
				// Phasing makes you completely intangible -- nothing but the void or a command can hurt you.
				// v0.13.22: so does the half-second Intangible Dodge (H).
				if ((com.projecthero.mod.hero.power.p18.DensityManipulationHandlers.phasing(player)
						|| com.projecthero.mod.hero.power.p18.DensityManipulationHandlers.intangible(player))
						&& !source.is(DamageTypes.GENERIC_KILL) && !source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
					return Verdict.immune();
				}
				// v0.10.13: the density chart's damage-taken column, plus Density Anchor's 60% reduction.
				float densityFactor = com.projecthero.mod.hero.power.p18.DensityManipulationHandlers.damageTakenFactor(player);
				if (densityFactor < 0.999f) {
					return Verdict.mult(densityFactor);
				}
			}
			case "power_27_size_manipulation" -> {
				if (fall) {
					return Verdict.mult(0.35f); // every form takes reduced fall damage
				}
			}
			case "power_25_water_manipulation" -> {
				// v0.16.5 rework: fire and lava -30%; no fall damage just after a Riptide / during a Wave Ride; the
				// shield swallows projectiles
				float waterFactor = com.projecthero.mod.hero.power.p25.WaterHandlers.damageFactor(player, source);
				if (waterFactor < 0.0f) {
					return Verdict.immune();
				}
				if (Math.abs(waterFactor - 1.0f) > 0.001f) {
					return Verdict.mult(waterFactor);
				}
			}
			case "power_22_plant_manipulation_chlorokinesis" -> {
				if (fall && player.level() instanceof net.minecraft.server.level.ServerLevel sl
						&& com.projecthero.mod.hero.power.p22.PlantManipulationHandlers.onNatureGround(sl, player.blockPosition())) {
					player.resetFallDistance();
					return Verdict.immune();
				}
			}
			case "power_05_geokinesis" -> {
				// v0.16.5 rework: no fall damage onto natural ground (or landing off your own pillar / surf); Earth Armor -50%
				float geoFactor = com.projecthero.mod.hero.power.p05.GeokinesisHandlers.damageFactor(player, source);
				if (geoFactor < 0.0f) {
					return Verdict.immune();
				}
				if (Math.abs(geoFactor - 1.0f) > 0.001f) {
					return Verdict.mult(geoFactor);
				}
			}
			case "power_08_pyrokinesis" -> {
				// v0.16.5 rework: fire and lava immune; no fall damage straight after a Flame Dash or the jets; Flame Body
				// takes 30% less from melee
				float pyroFactor = com.projecthero.mod.hero.power.p08.PyrokinesisHandlers.damageFactor(player, source);
				if (pyroFactor < 0.0f) {
					return Verdict.immune();
				}
				if (Math.abs(pyroFactor - 1.0f) > 0.001f) {
					return Verdict.mult(pyroFactor);
				}
			}
			case "power_09_cryokinesis" -> {
				if (source.is(DamageTypes.FREEZE)) {
					return Verdict.immune();
				}
				// v0.16.5: no fall damage on the Ice Slide or for 3 s after it / an Ice Pillar launch
				if (source.is(DamageTypes.FALL) && com.projecthero.mod.hero.power.p09.CryokinesisHandlers.fallSafe(player)) {
					player.resetFallDistance();
					return Verdict.immune();
				}
			}
			case "power_11_teleportation" -> {
				// v0.16.5: Spatial Fold -- a projectile that still reaches you is sent back at its shooter instead
				if (com.projecthero.mod.hero.power.p11.TeleportationHandlers.foldActive(player)
						&& source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile proj
						&& proj.getOwner() != player && player.level() instanceof net.minecraft.server.level.ServerLevel sl) {
					com.projecthero.mod.hero.power.p11.TeleportationHandlers.foldBack(player, sl, proj);
					return Verdict.immune();
				}
				// v0.16.5: no fall damage for the first second after any jump
				if (source.is(DamageTypes.FALL) && com.projecthero.mod.hero.power.p11.TeleportationHandlers.inJumpGrace(player)) {
					player.resetFallDistance();
					return Verdict.immune();
				}
				if (source.is(DamageTypes.FALL) && amount < 8.0f) {
					player.resetFallDistance();
					return Verdict.immune(); // reduced ender-pearl / short-fall damage
				}
			}
			case "power_07_electrokinesis" -> {
				if (source.is(DamageTypes.LIGHTNING_BOLT)) {
					return Verdict.immune(); // v0.10.14: an electrokinetic is untouched by lightning
				}
			}
			case "power_14_sonic_scream" -> {
				// A sonic screamer's own ears and body are tuned out -- sonic booms and resonance barely
				// register.
				if (source.is(DamageTypes.SONIC_BOOM)) {
					return Verdict.mult(0.25f);
				}
				// v0.13.22: a projectile flying through your own Sound Barrier is shredded before it lands
				if (source.is(DamageTypeTags.IS_PROJECTILE) && source.getDirectEntity() != null) {
					var barrier = com.projecthero.mod.hero.power.p14.SonicScreamHandlers.barrier(player);
					if (barrier != null && barrier.contains(source.getDirectEntity().position())) {
						return Verdict.immune();
					}
				}
			}
			case "power_10_telekinesis" -> {
				// v0.10.12: a telekinetic catches their own fall -- no fall damage ever -- but the reflex
				// draws on the Psi reserve in proportion to the fall it just absorbed.
				if (fall) {
					com.projecthero.mod.hero.power.p10.TelekinesisHandlers.absorbFall(player, amount);
					player.resetFallDistance();
					return Verdict.immune();
				}
				// v0.10.10: the Telekinetic Barrier stops everything outright while it is up -- but every
				// blow it eats is charged to the Psi meter, so a heavy enough hit collapses the barrier by
				// emptying it (and empty means a 10 s burnout).
				if (!source.is(DamageTypes.GENERIC_KILL) && !source.is(DamageTypes.FELL_OUT_OF_WORLD)
						&& com.projecthero.mod.hero.power.p10.TelekinesisHandlers.barrierAbsorbs(player, amount)) {
					return Verdict.immune();
				}
			}
			case "power_15_invisibility_light_manipulation" -> {
				// v0.13.22: the Prism Shield refracts projectiles and beams coming at your front back at the sender.
				if (!source.is(DamageTypes.GENERIC_KILL) && !source.is(DamageTypes.FELL_OUT_OF_WORLD)
						&& com.projecthero.mod.hero.power.p15.InvisibilityLightHandlers.prismReflects(player, source, amount)) {
					return Verdict.immune();
				}
			}
			case "power_19_shadow_manipulation" -> {
				// v0.13.22: a Shadow Walker is a puddle on the floor -- no fall damage, and half of everything else.
				if (com.projecthero.mod.hero.power.p19.ShadowManipulationHandlers.shadowWalking(player)) {
					if (fall) {
						player.resetFallDistance();
						return Verdict.immune();
					}
					return Verdict.mult(0.5f);
				}
			}
			case "power_04_super_speed" -> {
				// v0.14.5: Shift+C Phase -- nothing touches a vibrating speedster (except /kill and the void)
				// v0.14.7: ... and nothing touches one mid Speed Sweep either
				if ((com.projecthero.mod.hero.power.p04.SuperSpeedHandlers.phasing(player)
						|| com.projecthero.mod.hero.power.p04.SuperSpeedMoves.sweeping(player))
						&& !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
					player.resetFallDistance();
					return Verdict.immune();
				}
			}
			case "power_23_gravity_manipulation" -> {
				if (fall) {
					return Verdict.mult(0.2f);
				}
			}
			case "power_21_shockwave_manipulation" -> {
				// v0.13.22 kinetic storage: melee hits, falls and explosions are partly dampened and the blocked
				// force is banked in the Kinetic gauge; an open Kinetic Parry negates a melee hit outright.
				if (fall) {
					player.resetFallDistance();
				}
				float kinetic = com.projecthero.mod.hero.power.p21.ShockwaveHandlers.onIncoming(player, source, amount);
				if (kinetic < 0.0f) {
					return Verdict.immune();
				}
				if (kinetic < 0.999f) {
					return Verdict.mult(kinetic);
				}
			}
			case "power_20_energy_absorption" -> {
				// v0.13.22: Redirect catches the next projectile / melee hit and fires it back; otherwise elemental
				// damage (fire, lightning, explosion, magic) soaks 60% into the meter and sets its element, plain
				// hits 25% (80% / 40% in Absorption Mode).
				if (com.projecthero.mod.hero.power.p20.EnergyAbsorptionHandlers.tryRedirect(player, source, amount)) {
					return Verdict.immune();
				}
				float left = com.projecthero.mod.hero.power.p20.EnergyAbsorptionHandlers.absorb(player, source, amount);
				if (left < 0.999f) {
					return Verdict.mult(left);
				}
			}
			default -> {
			}
		}
		return Verdict.NONE;
	}

	/** True when the damage originates from within the player's frontal 180-degree arc. */
	private static boolean isFrontal(ServerPlayer player, DamageSource source) {
		net.minecraft.world.phys.Vec3 sp = source.getSourcePosition();
		if (sp == null) {
			return false;
		}
		net.minecraft.world.phys.Vec3 look = player.getLookAngle();
		net.minecraft.world.phys.Vec3 to = sp.subtract(player.getEyePosition());
		return look.x * to.x + look.z * to.z > 0.0;
	}

	private static boolean reduce(ServerPlayer player, DamageSource source, float amount, float factor) {
		float reduced = amount * factor;
		if (reduced < 0.5f) {
			return false;
		}
		REENTRANT.set(true);
		try {
			player.hurt(source, reduced);
		} finally {
			REENTRANT.set(false);
		}
		return false;
	}
}
