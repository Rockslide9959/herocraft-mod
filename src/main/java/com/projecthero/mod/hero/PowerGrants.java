package com.projecthero.mod.hero;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.maxsteel.MaxSteel;
import com.projecthero.mod.spider.SpiderMan;
import com.projecthero.mod.worthiness.Worthiness;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Granting a power without a command in the way. v0.13.18: lifted out of {@code HeroCommand} so the admin
 * {@code /projecthero power grant|stack} and the new random-power serums share exactly one implementation of "give
 * this player that Hero-Tier power" -- including each hero's prerequisites (Spider-Man's Spider Adhesion) and the Primary-slot rule ({@link HeroTiers#claimPrimary}).
 */
public final class PowerGrants {
	/**
	 * Every Hero-Tier key a grant accepts: the {@link HeroTiers#HERO_KEYS} Primary heroes plus the two Secondary powers a grant
	 * can hand out -- the Symbiote and (v0.17.5) the Falcon gear ({@link #SECONDARY_KEYS}).
	 */
	public static final List<String> HERO_TIER_KEYS = List.of(
			"thor", "iron_man", "spider_man", "max_steel", "punisher", "green_lantern", "wolverine", "titan_shifter",
			"all_might", "hulk", "moon_knight", "super_soldier", "kryptonian", "nova", "ghost_rider", "cyborg", "blue_beetle", "black_panther", "doctor_doom", "undead", "saiyan",
			"spin", // v0.17.3: the Spin (the Spin)
			"starfire", // v0.17.3: Starfire
			"raven", // v0.17.3: Raven (Teen Titans)
			"beast_boy", // v0.17.3: Beast Boy
			"shazam", // v0.17.3: Shazam
			"doctor_fate", // v0.17.3: Doctor Fate
			"vision", // v0.17.3: Vision
			"rogue", // v0.18.2: Rogue
			"adam_warlock", // v0.18.2: Adam Warlock
			"gambit", // v0.18.2: Gambit
			"shang_chi", // v0.18.11: Shang-Chi
			"viltrumite", // v0.18.11
			"arthur", // v0.18.2: Arthur Pendragon
			"luffy", // v0.18.7: Luffy (the Gum-Gum Fruit)
			"asta", // v0.18.7: Asta
			"sentry", // v0.17.5: Sentry & the Void
			"falcon", "silver_surfer", // v0.17.1
			"speed_force_speedster", // v0.17.1
			"omnitrix", // v0.17.1
			"stand_star_platinum", // v0.17.2: a JoJo Stand
			"stand_the_world", "stand_tusk", "stand_mandom", // v0.18.2
			"ladybug", "cat_noir", "rena_rouge", "hawk_moth", "carapace", "pegasus", "viperion", "multimouse", "queen_bee", "ryuko", "red_ranger", "black_ranger", "blue_ranger", "green_ranger", "pink_ranger",
			// v0.16.7: the seven Quirks
			"quirk_hellflame", "quirk_overhaul", "quirk_engine", "quirk_dark_shadow", "quirk_erasure", "quirk_explosion", "quirk_zero_gravity",
			"symbiote");

	/**
	 * v0.17.5: grant keys for Secondary powers -- an admin "grant" of one adds it on top of what the player holds instead of
	 * replacing everything (HeroCommand), and it never claims the Primary slot.
	 */
	public static final java.util.Set<String> SECONDARY_KEYS = java.util.Set.of("falcon",
			"symbiote"); // v0.17.5: the Symbiote stacks on any Primary too

	/**
	 * v0.13.19: Hero-Tier powers still being built in phases. Grantable by an operator for testing, but the random
	 * serums never roll them -- players should not be handed a half-finished hero.
	 */
	public static final java.util.Set<String> IN_DEVELOPMENT = java.util.Set.of();

	/** What a grant did, with the line to show whoever asked for it. */
	public record Result(boolean ok, Component message) {
		static Result ok(String text) {
			return new Result(true, Component.literal(text));
		}

		static Result fail(String text) {
			return new Result(false, Component.literal(text));
		}
	}

	private PowerGrants() {
	}

	/** Whether {@code player} currently holds the Hero-Tier power {@code key}. */
	public static boolean holdsHeroTier(ServerPlayer player, String key) {
		if ("symbiote".equals(key)) {
			return com.projecthero.mod.symbiote.Symbiote.hasSymbiote(player);
		}
		return HeroTiers.holdsHero(player, key);
	}

	/**
	 * v0.17.1: heroes no random serum gives -- Falcon's gear is crafted (v0.17.5: and it is a Secondary power, a suit you wear,
	 * not something a serum makes you), the Silver Surfer comes from his board.
	 */
	public static final java.util.Set<String> NOT_FROM_SERUMS = java.util.Set.of("falcon", "silver_surfer",
			"black_panther", // v0.17.3: only the Heart-Shaped Herb Soup
			"doctor_doom", // v0.18.11: only the burning Mask of Doom
			"undead", // v0.17.3: only the Undead Card
			"spin", // v0.17.3: only the Zeppeli Steel Balls (v0.18.2: won in the Steel Ball Run quests)
			"starfire", // v0.17.3: only the Tamaranean Starstone (End Cities, meteor craters)
			"raven", // v0.17.3: only the Book of Azarath, read at night
			"beast_boy", // v0.17.3: only the green ocelot's bite or the Sakutia Serum
			"shazam", // v0.17.3: only Wizard Shazam (a thunderstorm visitor near villages)
			"doctor_fate", // v0.17.3: only the Helmet of Fate (the Tomb of Nabu)
			"vision", // v0.17.3: only the Mind Stone in the Synthezoid Cradle
			"adam_warlock", // v0.18.2: only the Sovereign Birthing Pod
			"gambit", // v0.18.2: only the X-Gene
			"shang_chi", // v0.18.11: only the martial artist's three lessons (his dojo)
			"viltrumite", // v0.18.11: only Viltrumite Blood (Thragg)
			"arthur", // v0.18.2: only the Sword in the Stone
			"luffy", // v0.18.7: only the Gum-Gum Fruit (shipwrecks, buried treasure, big bosses)
			"asta", // v0.18.7: only the five-leaf grimoire in the Lost Grimoire Tower
			"sentry", // v0.17.5: only the Sentry Serum (v0.18.12: crafted with the essence from The Vault's O.X.E. vat)
			"speed_force_speedster", // v0.17.1: the Speed Force takes a Speedster (the upgrade), never a serum
			"omnitrix", // v0.17.1: the Omnitrix falls from the sky (a meteor), never from a serum
			"stand_star_platinum", "stand_the_world", "stand_tusk", "stand_mandom"); // v0.17.2: only the Stand Arrow awakens a Stand

	/** Hero-Tier keys the player does not hold yet. */
	public static List<String> missingHeroTiers(ServerPlayer player) {
		List<String> out = new ArrayList<>();
		for (String key : HERO_TIER_KEYS) {
			if (!holdsHeroTier(player, key) && !IN_DEVELOPMENT.contains(key) && !NOT_FROM_SERUMS.contains(key) && !ReleaseGate.hidesHero(key)) {
				out.add(key);
			}
		}
		return out;
	}

	/** Experimental powers the player does not own yet. */
	public static List<Power> missingExperimental(ServerPlayer player) {
		List<Power> out = new ArrayList<>();
		for (Power p : Powers.mutations()) {
			if (!ExperimentalPowers.owns(player, p)) {
				out.add(p);
			}
		}
		return out;
	}

	/**
	 * Add one experimental power alongside what the player has (fails when mutation capacity is full). v0.13.22: goes
	 * through the same rules as a mutation from a serum -- the capacity check comes first (nothing is lost when full),
	 * then the mutation group claims its Primary slot ({@link HeroTiers#claimExperimental}), and the research
	 * stages / advancements are recorded. It used to skip the slot rule, so a random serum could leave a player with
	 * two heroes, the Symbiote AND mutations.
	 */
	public static boolean grantExperimental(ServerPlayer target, Power power) {
		// v0.14.12: Super Speed replaces other mutations -- but a player whose slots are all full still keeps everything
		// (v0.14.13-0.14.20 Super Speed was Hero-Tier; v0.14.21 it is a mutation again and goes through here)
		if (!Powers.isMutation(power) || ExperimentalPowers.owns(target, power) || ExperimentalPowers.atCapacity(target)) {
			return false;
		}
		if (com.projecthero.mod.omnitrix.Omnitrix.rejectsAny(target)) {
			return false; // v0.17.1: the Omnitrix lock
		}
		HeroTiers.claimMutation(target, power);
		boolean ok = ExperimentalPowers.grant(target, power);
		if (ok) {
			PowerPassives.reconcileActive(target);
			com.projecthero.mod.hero.mutation.MutationManager.recordConfirmed(target, power);
		}
		return ok;
	}

	/**
	 * Grant the Hero-Tier power {@code hero}. Claims the Primary slot (v0.14.4: replaces whatever was held), exactly as the
	 * admin command always has.
	 */
	public static Result grantHero(ServerPlayer target, String hero) {
		return grantHero(target, hero, true);
	}

	/**
	 * @param allowWipe whether Spider-Man may clear the player's mutations to make room for its Spider Adhesion
	 *                  prerequisite (the admin command does; a serum must not quietly delete powers, so with
	 *                  {@code false} the grant simply fails when there is no room)
	 */
	public static Result grantHero(ServerPlayer target, String hero, boolean allowWipe) {
		String name = target.getGameProfile().getName();
		if (!HERO_TIER_KEYS.contains(hero)) {
			return Result.fail("Unknown Hero-Tier power (" + String.join(", ", HERO_TIER_KEYS) + ")");
		}
		// v0.18.2: held back from the public release (ReleaseGate)
		if (ReleaseGate.hidesHero(hero)) {
			return Result.fail("Unknown Hero-Tier power");
		}
		// v0.17.1: the Omnitrix lock -- refused before anything is touched (an operator's force passes)
		if (com.projecthero.mod.omnitrix.Omnitrix.rejects(target, hero)) {
			return new Result(false, com.projecthero.mod.omnitrix.Omnitrix.rejectMessage());
		}
		// v0.16.1: the projectheroUniquePowers gamerule -- refused before anything (prerequisites, wipes) is touched
		String holder = UniquePowers.blockingHolder(target, hero);
		if (holder != null) {
			return new Result(false, UniquePowers.takenMessage(hero, holder));
		}
		// Spider-Man needs the mutations cleared for its Spider Adhesion prerequisite.
		if ("spider_man".equals(hero) && allowWipe) {
			HeroTiers.wipeExperimental(target);
		}
		switch (hero) {
			case "thor" -> {
				HeroTiers.claimPrimary(target, "thor");
				Worthiness.setScore(target, Worthiness.TEST_WORTHY_SCORE);
				return Result.ok("Made " + name + " worthy of Mjolnir (grab the hammer to wield Thor's power)");
			}
			case "iron_man" -> {
				boolean ok = TonyStark.grant(target);
				return new Result(ok, Component.literal((ok ? "Granted Tony Stark to " : "Already had Tony Stark: ") + name));
			}
			case "spider_man" -> {
				if (SpiderMan.hasPower(target)) {
					return Result.fail(name + " is already Spider-Man");
				}
				if (!SpiderMan.hasSpiderAdhesion(target)) {
					Power adhesion = Powers.byKey(SpiderMan.SPIDER_ADHESION_KEY);
					if (adhesion == null || !ExperimentalPowers.grant(target, adhesion)) {
						return Result.fail("Could not give " + name + " the Spider Adhesion prerequisite (mutation slots full?)");
					}
				}
				return SpiderMan.evolveFromAdhesion(target) ? Result.ok("Evolved " + name + " into Spider-Man")
						: Result.fail("Could not evolve " + name + " into Spider-Man");
			}
			case "max_steel" -> {
				boolean ok = MaxSteel.bond(target);
				return new Result(ok, Component.literal(ok ? "Bonded " + name + " with Steel (Max Steel)" : name + " is already Max Steel"));
			}
			case "punisher" -> {
				boolean ok = com.projecthero.mod.punisher.Punisher.grant(target);
				return new Result(ok, Component.literal(ok ? "Granted the Punisher to " + name : name + " is already the Punisher"));
			}
			case "green_lantern" -> {
				boolean ok = com.projecthero.mod.greenlantern.GreenLantern.bond(target);
				return new Result(ok, Component.literal(ok ? "Bonded " + name + " with a Power Ring (Green Lantern)"
						: name + " is already Green Lantern"));
			}
			case "wolverine" -> {
				// v0.18.2: the admin command (allowWipe) gives adamantium claws; a random serum gives the bone tier, so the Chamber is still to come
				boolean ok = com.projecthero.mod.wolverine.Wolverine.grant(target, allowWipe);
				return new Result(ok, Component.literal(ok ? "Made " + name + " Wolverine (" + (allowWipe ? "adamantium" : "bone") + " claws)"
						: name + " is already Wolverine"));
			}
			case "titan_shifter" -> {
				// v0.17.3: the admin command (allowWipe) keeps granting the Attack Titan; a random serum (the only
				// allowWipe=false caller) rolls a weighted random Titan, so the other three are not command-only
				boolean ok = allowWipe ? com.projecthero.mod.titanshifter.TitanShifter.grant(target)
						: com.projecthero.mod.titanshifter.TitanShifter.grantNatural(target);
				return new Result(ok, Component.literal(ok ? "Granted Titan Shifting to " + name : name + " already has Titan Shifting"));
			}
			case "all_might" -> {
				boolean ok = com.projecthero.mod.allmight.AllMight.grant(target);
				return new Result(ok, Component.literal(ok ? "Granted One For All to " + name : name + " already has One For All"));
			}
			case "hulk" -> {
				boolean ok = com.projecthero.mod.hulk.Hulk.grant(target);
				return new Result(ok, Component.literal(ok ? "Gave " + name + " the Gamma power (Hulk)" : name + " already has the Gamma power"));
			}
			case "moon_knight" -> {
				boolean ok = com.projecthero.mod.moonknight.MoonKnight.grant(target);
				return new Result(ok, Component.literal(ok ? "Sealed " + name + "'s pact with Khonshu (Moon Knight)" : name + " already serves Khonshu"));
			}
			case "super_soldier" -> {
				boolean ok = com.projecthero.mod.supersoldier.SuperSoldier.grant(target);
				return new Result(ok, Component.literal(ok ? "Gave " + name + " the Super Soldier Serum" : name + " is already a Super Soldier"));
			}
			case "kryptonian" -> {
				boolean ok = com.projecthero.mod.kryptonian.Kryptonian.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " a Kryptonian" : name + " is already a Kryptonian"));
			}
			case "saiyan" -> {
				boolean ok = com.projecthero.mod.saiyan.Saiyan.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " a Saiyan" : name + " is already a Saiyan"));
			}
			case "starfire" -> { // v0.17.3
				boolean ok = com.projecthero.mod.starfire.Starfire.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " Starfire" : name + " is already Starfire"));
			}
			case "spin" -> { // v0.17.3
				boolean ok = com.projecthero.mod.spin.Spin.grant(target);
				return new Result(ok, Component.literal(ok ? "Taught " + name + " the Spin" : name + " already knows the Spin"));
			}
			case "raven" -> { // v0.17.3
				boolean ok = com.projecthero.mod.raven.Raven.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " Raven" : name + " is already Raven"));
			}

			case "beast_boy" -> { // v0.17.3
				boolean ok = com.projecthero.mod.beastboy.BeastBoy.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " Beast Boy" : name + " is already Beast Boy"));
			}

			case "shazam" -> { // v0.17.3
				boolean ok = com.projecthero.mod.shazam.Shazam.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " Shazam's champion" : name + " is already Shazam"));
			}

			case "doctor_fate" -> { // v0.17.3
				boolean ok = com.projecthero.mod.doctorfate.DoctorFate.grant(target);
				return new Result(ok, Component.literal(ok ? name + " now serves Nabu (Doctor Fate)" : name + " already wears the Helmet of Fate"));
			}
			case "viltrumite" -> { // v0.18.11
				boolean ok = com.projecthero.mod.viltrumitepower.ViltrumitePower.grant(target);
				return new Result(ok, Component.literal(ok ? "Gave " + name + " the Viltrumite power" : name + " can't get the Viltrumite power (already has it, or someone else does)"));
			}
			case "shang_chi" -> { // v0.18.11
				boolean ok = com.projecthero.mod.shangchi.ShangChi.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " Shang-Chi" : name + " can't become Shang-Chi (already is, or someone else is)"));
			}
			case "arthur" -> { // v0.18.2
				boolean ok = com.projecthero.mod.arthur.Arthur.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " Arthur Pendragon" : name + " is already Arthur Pendragon"));
			}
			case "luffy" -> { // v0.18.7
				boolean ok = com.projecthero.mod.luffy.Luffy.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " Luffy (Gum-Gum Fruit)" : name + " is already Luffy"));
			}
			case "asta" -> { // v0.18.7
				boolean ok = com.projecthero.mod.asta.Asta.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " Asta (the five-leaf grimoire)" : name + " can't be made Asta (already Asta, or the world's Asta is taken)"));
			}
			case "vision" -> { // v0.17.3
				boolean ok = com.projecthero.mod.vision.Vision.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " Vision" : name + " is already Vision"));
			}
			case "gambit" -> { // v0.18.2
				boolean ok = com.projecthero.mod.gambit.Gambit.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " Gambit" : name + " is already Gambit"));
			}
			case "rogue" -> { // v0.18.2: Rogue
				boolean ok = com.projecthero.mod.rogue.Rogue.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " Rogue" : name + " is already Rogue"));
			}
			case "adam_warlock" -> { // v0.18.2
				boolean ok = com.projecthero.mod.adamwarlock.AdamWarlock.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " Adam Warlock" : name + " is already Adam Warlock"));
			}
			case "sentry" -> { // v0.17.5
				boolean ok = com.projecthero.mod.sentry.Sentry.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " the Sentry" : name + " is already the Sentry"));
			}
			case "undead" -> {
				boolean ok = com.projecthero.mod.undead.Undead.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " the Undead (Undead)" : name + " is already the Undead"));
			}
			case "doctor_doom" -> { // v0.18.11: with the armour already on
				boolean ok = com.projecthero.mod.doomarmour.DoomArmour.grant(target);
				if (ok) {
					com.projecthero.mod.doomarmour.DoomArmour.suitUp(target, true);
				}
				return new Result(ok, Component.literal(ok ? "Gave " + name + " Doom's Armour" : name + " already has Doom's Armour"));
			}
			case "black_panther" -> {
				boolean ok = com.projecthero.mod.blackpanther.BlackPanther.grant(target);
				return new Result(ok, Component.literal(ok ? "Made " + name + " the Black Panther" : name + " is already the Black Panther"));
			}
			case "blue_beetle" -> {
				boolean ok = com.projecthero.mod.bluebeetle.BlueBeetle.grant(target);
				return new Result(ok, Component.literal(ok ? "Bonded " + name + " with the Scarab (Blue Beetle)" : name + " already carries the Scarab"));
			}
			case "speed_force_speedster" -> {
				boolean ok = com.projecthero.mod.speedforce.SpeedForceSpeedster.grant(target);
				return new Result(ok, Component.literal(ok ? "The Speed Force took " + name + " (Speed Force Speedster)" : name + " already runs with the Speed Force"));
			}
			case "silver_surfer" -> {
				boolean ok = com.projecthero.mod.silversurfer.SilverSurfer.grant(target);
				return new Result(ok, Component.literal(ok ? "Gave " + name + " the Power Cosmic (Silver Surfer)" : name + " already wields the Power Cosmic"));
			}
			case "cyborg" -> {
				boolean ok = com.projecthero.mod.cyborg.Cyborg.grant(target);
				return new Result(ok, Component.literal(ok ? "Fused " + name + " with a Mother Box (Cyborg)" : name + " is already Cyborg"));
			}
			case "falcon" -> {
				// v0.17.1: the power is the gear -- it goes on (whatever was worn goes into the inventory) and the set grants it.
				// v0.17.5: a Secondary power -- the kit rides on top of their Primary, nothing is replaced
				if (com.projecthero.mod.falcon.Falcon.hasPower(target)) {
					return Result.fail(name + " already has the Falcon gear on");
				}
				com.projecthero.mod.falcon.item.FalconItems.equipFullSet(target);
				com.projecthero.mod.falcon.Falcon.clearBlock(target);
				if (com.projecthero.mod.falcon.Falcon.dormant(target)) {
					return Result.ok("Suited " + name + " up in the Falcon gear (the kit comes online when their other suit / form ends)");
				}
				boolean ok = com.projecthero.mod.falcon.Falcon.grant(target);
				return new Result(ok, Component.literal(ok ? "Suited " + name + " up in the Falcon gear (Falcon, a Secondary power on top of their Primary)"
						: name + " could not take the Falcon gear"));
			}
			case "stand_star_platinum", "stand_the_world", "stand_tusk", "stand_mandom" -> {
				// v0.17.2: the Stand Arrow's pool (v0.18.2: Star Platinum, The World, Tusk, Mandom)
				com.projecthero.mod.stand.StandType st = com.projecthero.mod.stand.StandType.byId(hero.substring("stand_".length()));
				boolean ok = st != null && com.projecthero.mod.stand.Stands.grant(target, st);
				return new Result(ok, Component.literal(ok ? "Awakened " + name + "'s Stand (" + Component.translatable(st.nameKey()).getString() + ")"
						: name + " already has a Stand"));
			}
			case "ghost_rider" -> {
				boolean ok = com.projecthero.mod.ghostrider.GhostRider.grant(target);
				return new Result(ok, Component.literal(ok ? "Bound " + name + " to the Spirit of Vengeance (Ghost Rider)" : name + " already carries the Spirit of Vengeance"));
			}
			case "red_ranger", "black_ranger", "blue_ranger", "green_ranger", "pink_ranger" -> {
				// v0.18.7: a Dino Charge Ranger (their own core: the Energem bonds, no Trial)
				com.projecthero.mod.dinocharge.Energem e = com.projecthero.mod.dinocharge.Energem.byHeroKey(hero);
				boolean ok = com.projecthero.mod.dinocharge.Rangers.grant(target, e);
				return new Result(ok, Component.literal(ok ? "Bonded " + name + " to the " + e.rangerName() + "'s Energem"
						: name + " already holds that Energem"));
			}
			case "ladybug", "cat_noir", "rena_rouge", "hawk_moth", "carapace", "pegasus", "viperion", "multimouse", "queen_bee", "ryuko" -> {
				// v0.16.6: the Miraculous -- the jewel's Kwami pops out and introduces itself
				com.projecthero.mod.miraculous.Kwami k = com.projecthero.mod.miraculous.Kwami.byHeroKey(hero);
				boolean ok = com.projecthero.mod.miraculous.Miraculous.grant(target, k);
				String heroName = com.projecthero.mod.miraculous.MiraculousPhrases.heroName(k);
				return new Result(ok, Component.literal(ok ? "Gave " + name + " the Miraculous of " + heroName
						: name + " already holds that Miraculous"));
			}
			case "quirk_hellflame", "quirk_overhaul", "quirk_engine", "quirk_dark_shadow", "quirk_erasure", "quirk_explosion", "quirk_zero_gravity" -> {
				// v0.16.7: a Quirk (one Primary: Quirks.grant claims the slot)
				com.projecthero.mod.quirk.Quirk q = com.projecthero.mod.quirk.Quirk.byHeroKey(hero);
				boolean ok = com.projecthero.mod.quirk.Quirks.grant(target, q);
				return new Result(ok, Component.literal(ok ? "Gave " + name + " the " + q.quirkName + " Quirk (" + q.heroName + ")"
						: name + " already has the " + q.quirkName + " Quirk"));
			}
			case "omnitrix" -> {
				// v0.17.1: the watch jumps onto the wrist (and locks)
				if (!com.projecthero.mod.omnitrix.OmnitrixFeature.enabled()) {
					return new Result(false, Component.literal("The Omnitrix is not available yet"));
				}
				boolean ok = com.projecthero.mod.omnitrix.Omnitrix.grant(target);
				return new Result(ok, Component.literal(ok ? "Put the Omnitrix on " + name : name + " already wears the Omnitrix"));
			}
			case "nova" -> {
				boolean ok = com.projecthero.mod.nova.Nova.grant(target);
				return new Result(ok, Component.literal(ok ? "Gave " + name + " the Nova Force (Nova)" : name + " already carries the Nova Force"));
			}
			default -> {
				boolean ok = com.projecthero.mod.symbiote.Symbiote.grant(target);
				return new Result(ok, Component.literal(ok ? "Bonded " + name + " with the Symbiote" : name + " already has the Symbiote"));
			}
		}
	}

	/** v0.16.1: tear one Hero-Tier power (or the Symbiote) down through its own revoke; false for an unknown key. */
	public static boolean revokeHeroTier(ServerPlayer target, String hero) {
		switch (hero) {
			case "thor" -> com.projecthero.mod.power.ThorPowers.revokePower(target);
			case "iron_man" -> TonyStark.revoke(target);
			case "spider_man" -> SpiderMan.revoke(target);
			case "max_steel" -> MaxSteel.revoke(target);
			case "punisher" -> com.projecthero.mod.punisher.Punisher.revoke(target);
			case "green_lantern" -> com.projecthero.mod.greenlantern.GreenLantern.revoke(target);
			case "wolverine" -> com.projecthero.mod.wolverine.Wolverine.revoke(target);
			case "titan_shifter" -> com.projecthero.mod.titanshifter.TitanShifter.revoke(target);
			case "all_might" -> com.projecthero.mod.allmight.AllMight.revoke(target);
			case "hulk" -> com.projecthero.mod.hulk.Hulk.revoke(target);
			case "moon_knight" -> com.projecthero.mod.moonknight.MoonKnight.revoke(target);
			case "super_soldier" -> com.projecthero.mod.supersoldier.SuperSoldier.revoke(target);
			case "kryptonian" -> com.projecthero.mod.kryptonian.Kryptonian.revoke(target);
			case "nova" -> com.projecthero.mod.nova.Nova.revoke(target);
			case "ghost_rider" -> com.projecthero.mod.ghostrider.GhostRider.revoke(target);
			case "stand_star_platinum", "stand_the_world", "stand_tusk", "stand_mandom" -> com.projecthero.mod.stand.Stands.revoke(target); // v0.17.2
			case "silver_surfer" -> com.projecthero.mod.silversurfer.SilverSurfer.revoke(target);
			case "speed_force_speedster" -> com.projecthero.mod.speedforce.SpeedForceSpeedster.revoke(target);
			case "cyborg" -> com.projecthero.mod.cyborg.Cyborg.revoke(target);
			case "falcon" -> com.projecthero.mod.falcon.Falcon.revoke(target);
			case "blue_beetle" -> com.projecthero.mod.bluebeetle.BlueBeetle.revoke(target);
			case "black_panther" -> com.projecthero.mod.blackpanther.BlackPanther.revoke(target); // v0.17.3
			case "doctor_doom" -> com.projecthero.mod.doomarmour.DoomArmour.revoke(target); // v0.18.11
			case "undead" -> com.projecthero.mod.undead.Undead.revoke(target); // v0.17.3
			case "saiyan" -> com.projecthero.mod.saiyan.Saiyan.revoke(target); // v0.17.3
			case "spin" -> com.projecthero.mod.spin.Spin.revoke(target); // v0.17.3
			case "starfire" -> com.projecthero.mod.starfire.Starfire.revoke(target); // v0.17.3
			case "raven" -> com.projecthero.mod.raven.Raven.revoke(target); // v0.17.3
			case "beast_boy" -> com.projecthero.mod.beastboy.BeastBoy.revoke(target); // v0.17.3
			case "shazam" -> com.projecthero.mod.shazam.Shazam.revoke(target); // v0.17.3
			case "doctor_fate" -> com.projecthero.mod.doctorfate.DoctorFate.revoke(target); // v0.17.3
			case "vision" -> com.projecthero.mod.vision.Vision.revoke(target); // v0.17.3
			case "rogue" -> com.projecthero.mod.rogue.Rogue.revoke(target); // v0.18.2: Rogue
			case "adam_warlock" -> com.projecthero.mod.adamwarlock.AdamWarlock.revoke(target); // v0.18.2
			case "gambit" -> com.projecthero.mod.gambit.Gambit.revoke(target); // v0.18.2
			case "shang_chi" -> com.projecthero.mod.shangchi.ShangChi.revoke(target); // v0.18.11
			case "viltrumite" -> com.projecthero.mod.viltrumitepower.ViltrumitePower.revoke(target); // v0.18.11
			case "arthur" -> com.projecthero.mod.arthur.Arthur.revoke(target); // v0.18.2
			case "luffy" -> com.projecthero.mod.luffy.Luffy.revoke(target); // v0.18.7
			case "asta" -> com.projecthero.mod.asta.Asta.revoke(target); // v0.18.7
			case "sentry" -> com.projecthero.mod.sentry.Sentry.revoke(target); // v0.17.5
			case "omnitrix" -> com.projecthero.mod.omnitrix.Omnitrix.revoke(target); // v0.17.1
			case "ladybug", "cat_noir", "rena_rouge", "hawk_moth", "carapace", "pegasus", "viperion", "multimouse", "queen_bee", "ryuko" -> {
				if (HeroTiers.holdsHero(target, hero)) {
					com.projecthero.mod.miraculous.Miraculous.revoke(target);
				}
			}
			case "red_ranger", "black_ranger", "blue_ranger", "green_ranger", "pink_ranger" -> {
				if (HeroTiers.holdsHero(target, hero)) {
					com.projecthero.mod.dinocharge.Rangers.revoke(target); // v0.18.7
				}
			}
			case "quirk_hellflame", "quirk_overhaul", "quirk_engine", "quirk_dark_shadow", "quirk_erasure", "quirk_explosion", "quirk_zero_gravity" -> {
				if (HeroTiers.holdsHero(target, hero)) {
					com.projecthero.mod.quirk.Quirks.revoke(target);
				}
			}
			case "symbiote" -> com.projecthero.mod.symbiote.Symbiote.remove(target);
			default -> {
				return false;
			}
		}
		PowerPassives.reconcileActive(target);
		return true;
	}
}
