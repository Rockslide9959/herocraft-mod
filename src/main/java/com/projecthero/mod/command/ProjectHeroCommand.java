package com.projecthero.mod.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * v0.12.16: {@code /projecthero} now has exactly three subcommands (all op-only):
 *
 * <table>
 *   <tr><td>{@code /projecthero power grant|remove|stack <power> [player]}</td><td>every power in the mod</td></tr>
 *   <tr><td>{@code /projecthero locate <structure>}</td><td>every structure the mod adds</td></tr>
 *   <tr><td>{@code /projecthero raid start|end|removetimer|advancetimer <raid>}</td><td>the mod's raids</td></tr>
 * </table>
 *
 * Every per-hero, event and survival command that used to hang off this root (thor, ironman, spiderman,
 * symbiote, maxsteel, punisher, greenlantern, wolverine, titan, hero, supervillainraid, zombieraid) is no
 * longer registered -- their classes remain, unreachable. The one deliberate exception is the bare
 * player-facing {@code /squad}, which is gameplay, not admin tooling.
 */
public final class ProjectHeroCommand {
	private ProjectHeroCommand() {
	}

	public static void initialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("projecthero")
				.requires(source -> source.hasPermission(2))
				.executes(ctx -> {
					ctx.getSource().sendSuccess(() -> Component.literal("Project Hero")
							.withStyle(ChatFormatting.LIGHT_PURPLE)
							.append(Component.literal("  /projecthero <power|locate|raid|meteor|uniquepowers|crime|city>")
									.withStyle(ChatFormatting.GRAY)), false);
					return 1;
				});

		// v0.16.5 (user: the powers should not be listed under /projecthero -- power grant gives them): each hero's own
		// test tools (set Solar Energy, Nova Force, Hellfire, Power Core, Scarab Energy...) live under ONE entry,
		// /projecthero power tune <hero> ...
		root.then(HeroCommand.buildAdmin().then(Commands.literal("tune")
				.then(com.projecthero.mod.kryptonian.KryptonianCommand.buildKryptonian())
				.then(com.projecthero.mod.nova.NovaCommand.build())
				.then(com.projecthero.mod.ghostrider.GhostRiderCommand.build())
				.then(com.projecthero.mod.omnitrix.OmnitrixCommand.build()) // v0.17.2 (user): Master Control, recalibration, timers
				.then(com.projecthero.mod.stand.StandCommand.build()) // v0.17.2
				.then(com.projecthero.mod.cyborg.CyborgCommand.build())
				.then(com.projecthero.mod.bluebeetle.BlueBeetleMod.command())
				.then(com.projecthero.mod.blackpanther.BlackPantherMod.command())
				.then(com.projecthero.mod.doomarmour.DoomArmourMod.command()) // v0.18.11
				.then(com.projecthero.mod.undead.UndeadMod.command())
				.then(com.projecthero.mod.saiyan.SaiyanMod.command()) // v0.17.3
				.then(com.projecthero.mod.spin.SpinMod.command()) // v0.17.3
				.then(com.projecthero.mod.starfire.StarfireMod.command()) // v0.17.3
				.then(com.projecthero.mod.raven.RavenMod.command()) // v0.17.3: Raven
				.then(com.projecthero.mod.beastboy.BeastBoyMod.command()) // v0.17.3
				.then(com.projecthero.mod.shazam.ShazamMod.command()) // v0.17.3
				.then(com.projecthero.mod.doctorfate.DoctorFateMod.command()) // v0.17.3
				.then(com.projecthero.mod.vision.VisionMod.command()) // v0.17.3
				.then(com.projecthero.mod.rogue.RogueMod.command()) // v0.18.2: Rogue
				.then(com.projecthero.mod.adamwarlock.AdamWarlockMod.command()) // v0.18.2
				.then(com.projecthero.mod.gambit.GambitMod.command()) // v0.18.2
				.then(com.projecthero.mod.arthur.ArthurMod.command()) // v0.18.2
				.then(com.projecthero.mod.luffy.LuffyMod.command()) // v0.18.7
				.then(com.projecthero.mod.asta.AstaMod.command()) // v0.18.7
				.then(com.projecthero.mod.sentry.SentryMod.command()) // v0.17.5
				.then(com.projecthero.mod.titanshifter.TitanShifterCommand.build()) // v0.17.5: Titan charges
				.then(com.projecthero.mod.miraculous.MiraculousCommand.build())
				.then(com.projecthero.mod.quirk.QuirkCommand.build())
				// v0.17.2 (user: "the greenlantern rank command doesnt work"): it was never registered -- rank 1-5, energy, status, dismiss
				.then(com.projecthero.mod.command.GreenLanternCommand.build())
				// v0.17.5: the Symbiote's own tools (bond / activate / status / colour / style) had not been registered since the
				// v0.12.16 single-command change -- now /projecthero power tune symbiote ...
				.then(com.projecthero.mod.command.SymbioteCommand.build())));
		// v0.16.7: /projecthero quirk costume | meter <0-100> | erase <seconds> | info (also under power tune quirk)
		root.then(com.projecthero.mod.quirk.QuirkCommand.build());
		root.then(LocateCommand.build());
		root.then(RaidAdminCommand.build());
		// v0.14.8: /projecthero meteor [here] -- the Kryptonite Meteor world event (op only)
		root.then(com.projecthero.mod.kryptonian.KryptonianCommand.buildMeteor());
		// v0.16.1: /projecthero uniquepowers list | release <power> (the projectheroUniquePowers gamerule)
		root.then(com.projecthero.mod.hero.UniquePowers.buildCommand());
		// v0.16.2: /projecthero crime start <type> | end | trigger | status (street crime)
		root.then(com.projecthero.mod.crime.Crimes.buildCommand());
		// v0.16.2 City part B: /projecthero city status | repair | sweep | optout <r> | reset <r>
		root.then(com.projecthero.mod.city.CityCommands.build());
		// v0.18.8: /projecthero locatorclaims [clear] -- how many places Locators have claimed; clear frees them all (op only)
		root.then(Commands.literal("locatorclaims")
				.executes(ctx -> {
					int n = com.projecthero.mod.loot.LocatorClaims.get(ctx.getSource().getServer()).count();
					ctx.getSource().sendSuccess(() -> Component.translatable("commands.projecthero.locatorclaims.count", n), false);
					return n;
				})
				.then(Commands.literal("clear").executes(ctx -> {
					int n = com.projecthero.mod.loot.LocatorClaims.get(ctx.getSource().getServer()).clear();
					ctx.getSource().sendSuccess(() -> Component.translatable("commands.projecthero.locatorclaims.cleared", n), true);
					return n;
				})));

		dispatcher.register(root);
		// v0.13.11: Hulk Phase 1 test commands (op-only; removed / locked down in Phase 4)
		dispatcher.register(HulkCommand.build());
		// v0.13.19: Moon Knight debug / test commands (op only), as the user asked: /moonknight ...
		dispatcher.register(MoonKnightCommand.build());
		SquadCommand.initialize(dispatcher);
	}
}
