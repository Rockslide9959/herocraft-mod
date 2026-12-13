package com.projecthero.mod.space;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.oxygen.SpaceOxygen;
import com.projecthero.mod.space.worldgen.PlanetChunkGenerator;
import com.projecthero.mod.space.worldgen.SpaceChunkGenerator;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space travel: the Moon, Mars, a ringed giant with an icy moon, and the asteroid belt (docs/SPACE_DESIGN.md; the code
 * map for later phases is docs/SPACE_REFERENCE.md). One entry point for the whole feature.
 *
 * <p>The op command {@code /phspace <place>} jumps straight to a place for testing: {@code moon}, {@code mars}, {@code icy_moon},
 * {@code giant} (outside the storm), {@code ring}, {@code belt}, {@code space} (just above Earth), {@code climb} (overworld Y 9,900
 * over where you are), {@code earth} (overworld Y 9,992), {@code storm} / {@code calm} (start / end a Mars dust storm).
 */
public final class SpaceMod {
	/**
	 * Gate while phase 1 lands piece by piece: until the skies, the HUD and the hand-offs are all in, the transitions, the
	 * oxygen drain and {@code /phspace} stay off (the blocks and items work regardless).
	 */
	public static final boolean TRAVEL_OPEN = true;

	private SpaceMod() {
	}

	public static void initialize() {
		SpaceBlocks.initialize();
		SpaceItems.initialize();
		com.projecthero.mod.space.suit.SpaceSuit.initialize(); // v0.18.2: the Space Suit and the Oxygen Filler
		com.projecthero.mod.space.filler.OxygenFiller.initialize();
		com.projecthero.mod.space.block.SpaceBlockEntities.initialize(); // phase 2: Cryo Geyser + structure markers
		com.projecthero.mod.space.structure.SpaceStructures.initialize(); // phase 2: planet biome source, template structures
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, ProjectHeroMod.id("space"), SpaceChunkGenerator.CODEC);
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, ProjectHeroMod.id("planet"), PlanetChunkGenerator.CODEC);
		PayloadTypeRegistry.playS2C().register(SpaceSeamlessPayload.TYPE, SpaceSeamlessPayload.CODEC);
		SpaceOxygen.initialize();
		touch(SpaceOxygen.AIR, SpaceTravel.ENTRY);
		SpaceTravel.initialize();
		com.projecthero.mod.space.loot.SquadLoot.initialize(); // v0.18.5: space structure chests roll per squad
		SpaceSpawnRules.initialize();
		com.projecthero.mod.space.weather.MarsDustStorm.initialize(); // phase 2: Mars dust storms
		com.projecthero.mod.space.ares.AresPhase3.initialize(); // v0.17.7 phase 3: the space mobs, the Ares Colossus, Star Alloy gear
		com.projecthero.mod.space.eclipsetoad.EclipseToads.initialize(); // v0.18.2: the Eclipse Toad, the boss under the Maw
		com.projecthero.mod.space.village.MoonVillageSounds.initialize(); // v0.18.2: the Moon villages and the Moonfolk
		com.projecthero.mod.space.village.MoonVillageBlocks.initialize();
		com.projecthero.mod.space.village.MoonVillages.initialize();
		com.projecthero.mod.space.moonfolk.MoonfolkMod.initialize();
		com.projecthero.mod.space.rocket.Rockets.initialize(); // v0.18.2: the rocket, its pad, parts and fuel
		com.projecthero.mod.space.mars.MarsMod.initialize(); // v0.18.2: Mars and the Trials of Ares
		com.projecthero.mod.space.belt.BeltWorm.initialize(); // v0.18.2: the Voidmaw, the asteroid belt's space worm
		com.projecthero.mod.space.viltrum.ViltrumMod.initialize(); // v0.18.7: Planet Viltrum, the Star Chart, the Imperial Arena
		if (!TRAVEL_OPEN) {
			return;
		}
		CommandRegistrationCallback.EVENT.register((dispatcher, ctx, env) -> dispatcher.register(Commands.literal("phspace")
				.requires(s -> s.hasPermission(2))
				.then(Commands.argument("place", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(new String[] { "moon", "mars", "icy_moon", "viltrum", "giant", "ring", "belt",
								"space", "climb", "earth", "storm", "calm" }, b))
						.executes(c -> {
							ServerPlayer p = c.getSource().getPlayerOrException();
							String place = StringArgumentType.getString(c, "place");
							if (!jump(p, place)) {
								c.getSource().sendFailure(Component.literal("Unknown place: " + place));
								return 0;
							}
							return 1;
						}))));
	}

	private static void touch(Object... o) {
		// class-loads the attachment holders during mod init (attachments must be registered before any world loads)
	}

	/** {@code /phspace}: moves the player to a test spot. */
	public static boolean jump(ServerPlayer p, String place) {
		var server = p.getServer();
		long t = server.overworld().getGameTime();
		ServerLevel space = server.getLevel(SpaceDimensions.SPACE);
		Vec3 at;
		switch (place) {
			case "moon", "mars", "icy_moon", "viltrum" -> {
				SpaceBodies.Body b = place.equals("moon") ? SpaceBodies.MOON : place.equals("mars") ? SpaceBodies.MARS
						: place.equals("viltrum") ? SpaceBodies.VILTRUM : SpaceBodies.ICY_MOON;
				Vec3 c = b.centre(t);
				at = c.add(0, b.atmosphere() + 60, 0);
			}
			case "giant" -> at = SpaceBodies.GIANT_CENTRE.add(-300, -SpaceBodies.GIANT.atmosphere() - 30, 0); // under the storm cube at any spin
			case "ring" -> at = SpaceBodies.GIANT_CENTRE.add(-(SpaceBodies.RING_INNER + SpaceBodies.RING_OUTER) / 2, 6, 0);
			case "belt" -> at = new Vec3((SpaceBodies.BELT_INNER + SpaceBodies.BELT_OUTER) / 2, 600, 0);
			case "space" -> at = SpaceMath.earthToSpacePos(new Vec3(p.getX(), SpaceMath.EARTH_SPACE_Y, p.getZ()));
			case "climb" -> {
				SpaceTravel.seamless(p, server.overworld(), new Vec3(p.getX(), 9_900, p.getZ()), Vec3.ZERO, t);
				return true;
			}
			case "storm", "calm" -> {
				// phase 2: start or end a Mars dust storm
				com.projecthero.mod.space.weather.MarsDustStorm.force(place.equals("storm"), 3_600);
				return true;
			}
			case "earth" -> {
				SpaceTravel.seamless(p, server.overworld(), new Vec3(p.getX(), SpaceMath.EARTH_ARRIVAL_Y, p.getZ()), Vec3.ZERO, t);
				return true;
			}
			default -> {
				return false;
			}
		}
		if (p.level().dimension() == Level.OVERWORLD) {
			p.setAttached(SpaceTravel.ENTRY, new SpaceTravel.Entry(p.getX(), p.getZ()));
		}
		SpaceTravel.seamless(p, space, at, Vec3.ZERO, t);
		return true;
	}
}
