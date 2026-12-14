package com.projecthero.mod.combat;

import java.util.List;
import java.util.function.Predicate;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.7 (user: "i just want some of the other S tier powers to take 80% less damage such as Sentry/Void, Ghost Rider, Vision,
 * Silver Surfer, Doctor Fate, make all these powers also not take fall damage, powers that can freely fly shouldnt take fall damage"):
 * the one place the S-tier toughness and the free fliers' fall rule live.
 *
 * <h2>The 80% cut</h2>
 * {@link #DAMAGE_TAKEN_FACTOR} is Thor's and the Kryptonian's 20%. Each S-tier power already cancels and re-issues its own hits (with its
 * own weaknesses, shields and phasing), so each uses this factor as its <em>base</em> cut in place of the smaller one it had -- never a
 * second cut on top of it. Sentry (and the Void) and Vision take 20% whenever they hold the power, Ghost Rider while transformed and
 * Doctor Fate with the helmet on (or possessed) -- those powers' active states; the Silver
 * Surfer keeps his bigger 90%. {@link #bypasses} damage ({@code /kill}, the void, anything that bypasses invulnerability) is never cut.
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

	private HeroToughness() {
	}

	public static void initialize() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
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
