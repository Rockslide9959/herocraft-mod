package com.projecthero.mod.squad;

import com.projecthero.mod.hero.ExperimentalPowers;
import com.projecthero.mod.hero.Power;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * "What is this player, right now?" -- a one-line description of whichever hero identity or mutation
 * currently owns a player's six ability slots, for the squad screen's roster.
 *
 * <p>The order matches {@link com.projecthero.mod.hero.AbilityRouter}'s own context priority, so what
 * this reports is genuinely what pressing R would do, not merely what the player owns. The result is a
 * translation key so the screen reads in the player's own language.
 */
public final class HeroIdentity {
	private HeroIdentity() {
	}

	/** A translation key naming this player's active identity, or {@code ""} for an ordinary human. */
	public static String describe(ServerPlayer player) {
		if (com.projecthero.mod.hero.AbilityRouter.hasThorContext(player)) {
			return "projecthero.squad.identity.thor";
		}
		if (com.projecthero.mod.ironman.ability.IronManAbilityManager.hasContext(player)) {
			return "projecthero.squad.identity.iron_man";
		}
		if (com.projecthero.mod.spider.SpiderManAbilityManager.hasContext(player)) {
			return "projecthero.squad.identity.spider_man";
		}
		if (com.projecthero.mod.maxsteel.MaxSteelAbilityManager.hasContext(player)) {
			return "projecthero.squad.identity.max_steel";
		}
		if (com.projecthero.mod.punisher.PunisherAbilityManager.hasContext(player)
				&& com.projecthero.mod.symbiote.SymbioteAgentVenomAbilities.agentVenom(player)) {
			return "projecthero.squad.identity.agent_venom";
		}
		if (com.projecthero.mod.punisher.PunisherAbilityManager.hasContext(player)) {
			return "projecthero.squad.identity.punisher";
		}
		if (com.projecthero.mod.greenlantern.GreenLantern.hasPower(player)) {
			return "projecthero.squad.identity.green_lantern";
		}
		if (com.projecthero.mod.titanshifter.TitanShifter.isShifter(player)) {
			return "projecthero.squad.identity.titan_shifter";
		}
		if (com.projecthero.mod.allmight.AllMightAbilityManager.hasContext(player)) {
			return "projecthero.squad.identity.all_might";
		}
		if (com.projecthero.mod.moonknight.MoonKnight.isTransformed(player)) {
			return "projecthero.squad.identity.moon_knight";
		}
		if (com.projecthero.mod.hulk.Hulk.hasPower(player)) {
			return com.projecthero.mod.hulk.Hulk.isHulk(player) ? "projecthero.squad.identity.hulk" : "projecthero.squad.identity.banner";
		}
		if (com.projecthero.mod.supersoldier.SuperSoldierAbilityManager.hasContext(player)) {
			return "projecthero.squad.identity.super_soldier";
		}
		if (com.projecthero.mod.kryptonian.Kryptonian.hasPower(player)) {
			return "projecthero.squad.identity.kryptonian";
		}
		if (com.projecthero.mod.nova.Nova.hasPower(player)) {
			return "projecthero.squad.identity.nova";
		}
		if (com.projecthero.mod.ghostrider.GhostRider.hasPower(player)) {
			return "projecthero.squad.identity.ghost_rider";
		}
		if (com.projecthero.mod.stand.Stands.hasPower(player)) {
			return "projecthero.squad.identity.stand"; // v0.17.2
		}
		if (com.projecthero.mod.silversurfer.SilverSurfer.hasPower(player)) {
			return "projecthero.squad.identity.silver_surfer";
		}
		if (com.projecthero.mod.speedforce.SpeedForceSpeedster.hasPower(player)) {
			return "projecthero.squad.identity.speed_force_speedster";
		}
		if (com.projecthero.mod.cyborg.Cyborg.hasPower(player)) {
			return "projecthero.squad.identity.cyborg";
		}
		if (com.projecthero.mod.undead.Undead.hasPower(player)) {
			return "projecthero.squad.identity.undead"; // v0.17.3
		}
		if (com.projecthero.mod.saiyan.Saiyan.hasPower(player)) {
			return "projecthero.squad.identity.saiyan"; // v0.17.3
		}
		if (com.projecthero.mod.starfire.Starfire.hasPower(player)) {
			return "projecthero.squad.identity.starfire"; // v0.17.3
		}
		if (com.projecthero.mod.raven.Raven.hasPower(player)) {
			return "projecthero.squad.identity.raven"; // v0.17.3
		}
		if (com.projecthero.mod.spin.Spin.hasPower(player)) {
			return "projecthero.squad.identity.spin"; // v0.17.3
		}
		if (com.projecthero.mod.beastboy.BeastBoy.hasPower(player)) {
			return "projecthero.squad.identity.beast_boy"; // v0.17.3
		}

		if (com.projecthero.mod.shazam.Shazam.hasPower(player)) {
			return "projecthero.squad.identity.shazam"; // v0.17.3
		}

		if (com.projecthero.mod.doctorfate.DoctorFate.hasPower(player)) {
			return "projecthero.squad.identity.doctor_fate"; // v0.17.3
		}
		if (com.projecthero.mod.asta.Asta.hasPower(player)) {
			return "projecthero.squad.identity.asta"; // v0.18.7
		}
		if (com.projecthero.mod.viltrumitepower.ViltrumitePower.hasPower(player)) {
			return "projecthero.squad.identity.viltrumite"; // v0.18.11
		}
		if (com.projecthero.mod.shangchi.ShangChi.hasPower(player)) {
			return "projecthero.squad.identity.shang_chi"; // v0.18.11
		}
		if (com.projecthero.mod.arthur.Arthur.hasPower(player)) {
			return "projecthero.squad.identity.arthur"; // v0.18.2
		}
		if (com.projecthero.mod.vision.Vision.hasPower(player)) {
			return "projecthero.squad.identity.vision"; // v0.17.3
		}
		if (com.projecthero.mod.gambit.Gambit.hasPower(player)) {
			return "projecthero.squad.identity.gambit"; // v0.18.2
		}
		if (com.projecthero.mod.rogue.Rogue.hasPower(player)) {
			return "projecthero.squad.identity.rogue"; // v0.18.2: Rogue
		}
		if (com.projecthero.mod.adamwarlock.AdamWarlock.hasPower(player)) {
			return "projecthero.squad.identity.adam_warlock"; // v0.18.2
		}
		if (com.projecthero.mod.sentry.Sentry.hasPower(player)) {
			return "projecthero.squad.identity.sentry"; // v0.17.5
		}
		if (com.projecthero.mod.doomarmour.DoomArmour.hasPower(player)) {
			return "projecthero.squad.identity.doctor_doom"; // v0.18.11
		}
		if (com.projecthero.mod.blackpanther.BlackPanther.hasPower(player)) {
			return "projecthero.squad.identity.black_panther"; // v0.17.3
		}
		if (com.projecthero.mod.bluebeetle.BlueBeetle.hasPower(player)) {
			return "projecthero.squad.identity.blue_beetle";
		}
		if (com.projecthero.mod.falcon.Falcon.hasPower(player)) {
			return "projecthero.squad.identity.falcon"; // v0.17.1
		}
		// v0.16.6: Ladybug / Cat Noir / Rena Rouge (by the Kwami held)
		com.projecthero.mod.miraculous.Kwami kwami = com.projecthero.mod.miraculous.Miraculous.kwami(player);
		if (kwami != null) {
			return "projecthero.squad.identity." + kwami.heroKey;
		}
		// v0.18.7: a Dino Charge Ranger (their own core)
		com.projecthero.mod.dinocharge.Energem energem = com.projecthero.mod.dinocharge.Rangers.energem(player);
		if (energem != null) {
			return "projecthero.squad.identity." + energem.heroKey;
		}
		// v0.16.7: a Quirk holder (by the hero name: Endeavor, Uravity...)
		com.projecthero.mod.quirk.Quirk quirk = com.projecthero.mod.quirk.Quirks.quirk(player);
		if (quirk != null) {
			return "projecthero.quirk." + quirk.id + ".hero";
		}
		if (com.projecthero.mod.wolverine.WolverineAbilityManager.hasContext(player)) {
			return "projecthero.squad.identity.wolverine";
		}
		if (com.projecthero.mod.symbiote.SymbioteAbilityManager.hasContext(player)) {
			return "projecthero.squad.identity.symbiote";
		}
		Power active = ExperimentalPowers.getActive(player);
		if (active != null && ExperimentalPowers.owns(player, active)) {
			return active.nameKey();
		}
		return "";
	}

	/**
	 * v0.18.11: what other players are told ({@link #describe} is what the player really is): somebody in a cloaked Iron Man suit is an
	 * ordinary human, on the squad screen and on every scanner.
	 */
	public static String shown(ServerPlayer player) {
		return com.projecthero.mod.ironman.SuitCloak.hides(player) ? "" : describe(player);
	}

	/** Render a key from {@link #describe} for display, falling back to a plain "no powers" line. */
	public static Component render(String key) {
		return key == null || key.isEmpty()
				? Component.translatable("projecthero.squad.identity.none")
				: Component.translatable(key);
	}
}
