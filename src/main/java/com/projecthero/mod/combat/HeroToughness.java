package com.projecthero.mod.combat;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.7 (user: "i just want some of the other S tier powers to take 80% less damage such as Sentry/Void, Ghost Rider, Vision,
 * Silver Surfer, Doctor Fate, make all these powers also not take fall damage, powers that can freely fly shouldnt take fall damage"):
 * the one place the S-tier toughness and the free fliers' fall rule live.
 *
 * <h2>The 80% cut</h2>
 * {@link #DAMAGE_TAKEN_FACTOR} is Thor's and the Kryptonian's 20%. Each S-tier power already cancels and re-issues its own hits (with its
 * own weaknesses, shields and phasing), so each uses this factor as its <em>base</em> cut in place of the smaller one it had -- never a
 * second cut on top of it. Sentry (and the Void), Vision and the Silver Surfer (v0.18.11, user; was 90% off) take 20% whenever they hold the power, Ghost Rider while transformed and
 * Doctor Fate with the helmet on (or possessed) -- those powers' active states.
 * {@link #bypasses} damage ({@code /kill}, the void, anything that bypasses invulnerability) is never cut.
 *
 * <h2>No fall damage</h2>
 * {@link #FALL_IMMUNE} lists every power that flies at will and had no rule of its own (or only a partial one), checked here in one
 * {@code ALLOW_DAMAGE} listener. A power that only flies in one form, mode or alien is listed with that form, so its grounded forms still
 * take falls. Powers whose own damage code already cancels every fall (Thor, Kryptonian, Saiyan, Vision, Silver Surfer, Adam Warlock,
 * Iron Man, Nova, Cyborg, Blue Beetle, Falcon, Raven, Starfire, Shazam, Jetray, Stinkfly, Big Chill, Ghostfreak...) are left to it.
 * The list holds functions, not players, so nothing here needs clearing between worlds.
 */
public final class HeroToughness {
	/** The share of a hit an S-tier power still takes: 20% (80% less), as Thor's and the Kryptonian's. */
	public static final float DAMAGE_TAKEN_FACTOR = 0.2f;
	/** The same as a resistance (1 - {@link #DAMAGE_TAKEN_FACTOR}), for the powers whose config is written that way. */
	public static final float DAMAGE_RESIST = 1f - DAMAGE_TAKEN_FACTOR;

	private record Rule(String power, Predicate<Player> applies) {
	}

	/** Every power that never takes fall damage through this listener, and when. Public names for the tests and the docs. */
	private static final List<Rule> FALL_IMMUNE = List.of(
			// the S tier: whenever the power is held
			new Rule("sentry", com.projecthero.mod.sentry.Sentry::hasPower),
			new Rule("ghost_rider", com.projecthero.mod.ghostrider.GhostRider::hasPower),
			new Rule("doctor_fate", com.projecthero.mod.doctorfate.DoctorFate::hasPower),
			new Rule("asta", com.projecthero.mod.asta.Asta::hasPower), // v0.18.7
			new Rule("doctor_doom", com.projecthero.mod.doomarmour.DoomArmour::worn), // v0.18.11
			// free fliers
			new Rule("undead", com.projecthero.mod.undead.Undead::hasPower), // double-tap flight, any time
			new Rule("max_steel_flight", p -> com.projecthero.mod.maxsteel.MaxSteel.isTransformed(p)
					&& com.projecthero.mod.maxsteel.MaxSteel.mode(p) == com.projecthero.mod.maxsteel.MaxSteelMode.FLIGHT),
			new Rule("worthy_flight", p -> com.projecthero.mod.worthy.WorthyLending.lentWeapon(p) != null), // a lent Mjolnir / Stormbreaker in hand
			new Rule("chromastone", p -> isAlien(p, com.projecthero.mod.omnitrix.alien.chromastone.ChromastoneKit.ID)),
			new Rule("buzzshock", com.projecthero.mod.omnitrix.alien.buzzshock.BuzzshockKit::isBuzzshock),
			new Rule("hellflame", p -> com.projecthero.mod.quirk.Quirks.activeAs(p, com.projecthero.mod.quirk.Quirk.HELLFLAME))); // hold-X Fire Jet Flight, free
	// Left to their own rules on purpose: Feedback (his flight burns Charge; no fall damage while flying and until he lands) and
	// Explosion (Propulsion burns Sweat; a blast under him breaks a fall only while he has the Sweat for it).

	/** v0.18.7 A tier (Luffy, Asta): 60% less damage (take 40%). */
	public static final float A_TIER_FACTOR = 0.4f;
	/** v0.18.7 the "lower S tier" (Luffy's Gear 5): 70% less damage (take 30%). */
	public static final float LOWER_S_FACTOR = 0.3f;

	/**
	 * v0.18.7 per-power, per-form toughness. A power registers a function giving the share of a hit the player still takes right now
	 * (1 = no cut: not this power, or the cut is off). {@link #initialize}'s listener, in the late {@link #CUT_PHASE} (after every power's
	 * own vetoes: immunities, dodges, bounces), cancels the hit and re-issues it times the smallest factor that applies -- one combined
	 * cut a hit, never two stacked. {@link #bypasses} damage is never cut. Armour still applies to the re-issued hit. The powers that
	 * already cut their own hits (Thor, Kryptonian, Sentry, Vision, Ghost Rider, Doctor Fate, Silver Surfer) stay on their own code.
	 */
	public record Tier(String power, ToDoubleFunction<Player> factor) {
	}

	private static final List<Tier> TIERS = new CopyOnWriteArrayList<>();
	/** Runs after the default phase, so a power's own "no damage at all" rules are checked first. */
	public static final ResourceLocation CUT_PHASE = ResourceLocation.fromNamespaceAndPath("projecthero", "toughness_cut");
	/** True while the cut hit is being re-issued (a power's own listener should let it straight through). */
	private static final ThreadLocal<Boolean> REISSUING = ThreadLocal.withInitial(() -> false);

	/** Registers {@code power}'s toughness: {@code factor} gives the share taken now (1 = none). Call once, at init. */
	public static void registerTier(String power, ToDoubleFunction<Player> factor) {
		TIERS.removeIf(t -> t.power().equals(power));
		TIERS.add(new Tier(power, factor));
	}

	/** The share of a hit {@code player} takes right now from the registered tiers: the smallest that applies, 1 when none does. */
	public static float takenFactor(Player player) {
		double best = 1.0;
		for (Tier t : TIERS) {
			double f = t.factor().applyAsDouble(player);
			if (f > 0.0 && f < best) {
				best = f;
			}
		}
		return (float) best;
	}

	/** Is a cut hit being re-issued right now? Power listeners return {@code true} for it, so nothing is rolled twice. */
	public static boolean reissuing() {
		return REISSUING.get();
	}

	/** Cancel-and-reissue: {@code amount * factor} through the same source. Returns the ALLOW_DAMAGE answer for the original hit. */
	public static boolean cut(LivingEntity entity, DamageSource source, float amount, float factor) {
		if (REISSUING.get() || factor >= 1f || amount <= 0f || bypasses(source)) {
			return true;
		}
		REISSUING.set(true);
		try {
			entity.hurt(source, preDifficulty(entity, source, amount * factor));
		} finally {
			REISSUING.set(false);
		}
		return false;
	}

	/**
	 * v0.18.7 fix: the amount to hand {@code hurt()} so a re-issued hit lands as {@code landed}. {@code Player#hurt} scales a mob's hit
	 * by the difficulty (Easy {@code min(a/2+1, a)}, Hard x1.5) <em>before</em> ALLOW_DAMAGE sees it, and would scale the re-issued
	 * amount a second time: on Hard every cut let in 1.5x what it should, on Easy a little less. This takes the scaling back off so it
	 * lands once. Only players are scaled, and only sources that {@code scalesWithDifficulty()}; anything else comes back unchanged.
	 * Every cancel-and-reissue cut on a player should send its amount through here ({@link #cut}, Thor, the Kryptonian).
	 */
	public static float preDifficulty(LivingEntity entity, DamageSource source, float landed) {
		if (!(entity instanceof Player) || !source.scalesWithDifficulty()) {
			return landed;
		}
		return switch (entity.level().getDifficulty()) {
			case HARD -> landed / 1.5f;
			case EASY -> landed > 2f ? 2f * (landed - 1f) : landed;
			default -> landed;
		};
	}

	private HeroToughness() {
	}

	/** v0.18.7 (user: "S tier powers ... diamond level armour naturally"): the seven S-tier powers' natural 20 armour / 8 toughness,
	 *  in the same states as their 80% cut. Their armour items are cosmetic now (0 armour) apart from a +30% meter refill. */
	public static final List<String> S_TIER = List.of("thor", "kryptonian", "sentry", "vision", "doctor_fate", "ghost_rider", "silver_surfer");

	private static void registerNaturalArmour() {
		HeroNaturalArmour.register("thor", com.projecthero.mod.power.ThorPassives::hasPowerOfThor);
		HeroNaturalArmour.register("kryptonian", com.projecthero.mod.kryptonian.Kryptonian::empowered); // kryptonite takes it, as it takes the cut
		HeroNaturalArmour.register("sentry", com.projecthero.mod.sentry.Sentry::hasPower); // Void Form too
		HeroNaturalArmour.register("vision", com.projecthero.mod.vision.Vision::hasPower);
		HeroNaturalArmour.register("doctor_fate", p -> com.projecthero.mod.doctorfate.DoctorFate.wearsHelmet(p)
				|| com.projecthero.mod.doctorfate.DoctorFate.possessed(p)); // Kent with the helmet off: none
		HeroNaturalArmour.register("ghost_rider", com.projecthero.mod.ghostrider.GhostRider::fullSpirit);
		// the Half Spirit (A tier) already had the same built-in diamond armour; kept, through the same helper
		HeroNaturalArmour.register("ghost_rider_half", com.projecthero.mod.ghostrider.GhostRider::halfSpirit);
		HeroNaturalArmour.register("silver_surfer", com.projecthero.mod.silversurfer.SilverSurfer::hasPower);
	}

	public static void initialize() {
		registerNaturalArmour();
		ServerLivingEntityEvents.ALLOW_DAMAGE.addPhaseOrdering(Event.DEFAULT_PHASE, CUT_PHASE);
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(CUT_PHASE, (entity, source, amount) -> {
			if (!(entity instanceof Player p) || TIERS.isEmpty() || REISSUING.get()) {
				return true;
			}
			float taken = takenFactor(p);
			if (com.projecthero.mod.viltrumite.gear.ViltrumiteWeaponItem.struck(source) && com.projecthero.mod.viltrumitepower.ViltrumitePower.hasPower(p)) {
				taken = Math.min(1f, taken * com.projecthero.mod.viltrumite.gear.ViltrumiteWeaponItem.VERSUS_POWER); // v0.18.11
			}
			return cut(entity, source, amount, taken);
		});
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer p && source.is(DamageTypeTags.IS_FALL) && fallImmune(p)) {
				p.resetFallDistance();
				return false;
			}
			return true;
		});
	}

	/** {@code /kill}, the void and anything that bypasses invulnerability: never cut, never cancelled. */
	public static boolean bypasses(DamageSource source) {
		return source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
	}

	/** Does any listed power keep {@code player} from fall damage right now? */
	public static boolean fallImmune(Player player) {
		return fallRule(player) != null;
	}

	/** The name of the rule that keeps {@code player} from fall damage right now, or null. For the tests. */
	public static String fallRule(Player player) {
		for (Rule r : FALL_IMMUNE) {
			if (r.applies().test(player)) {
				return r.power();
			}
		}
		return null;
	}

	private static boolean isAlien(Player p, String id) {
		return com.projecthero.mod.omnitrix.Omnitrix.hasPower(p) && com.projecthero.mod.omnitrix.Omnitrix.state(p).transformed()
				&& id.equals(com.projecthero.mod.omnitrix.Omnitrix.state(p).active);
	}
}
