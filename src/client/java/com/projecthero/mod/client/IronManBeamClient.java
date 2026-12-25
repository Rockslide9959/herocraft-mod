package com.projecthero.mod.client;

import com.projecthero.mod.network.IronManBeamPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the repulsor / Unibeam beam client-side from an {@link IronManBeamPayload}. A client particle
 * line is visible from the shooter's own eyes (a server-spawned line starting at the eye is not),
 * which is what makes the first-person beam work.
 */
public final class IronManBeamClient {
	private IronManBeamClient() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(IronManBeamPayload.TYPE, (payload, context) ->
				context.client().execute(() -> draw(context.client(), payload)));
	}

	/**
	 * v0.16.7 (user) Hulkbuster fixes: the mega-beam (kind 11) is VFX only now -- no beam cube on the model -- so it starts
	 * at the reactor where the shooting Hulkbuster body is actually drawn ({@code beam_fx}, {@link
	 * com.projecthero.mod.client.ironman.HulkbusterLocators}). The nearest Hulkbuster within 3 blocks of the server's start
	 * point is the shooter; with none drawn (first person) the server's point is kept.
	 */
	private static Vec3 hulkbusterReactor(ClientLevel level, Vec3 start) {
		Vec3 best = start;
		double bestD = 9.0;
		for (net.minecraft.world.entity.player.Player p : level.players()) {
			com.projecthero.mod.client.ironman.HulkbusterLocators.Frame f = com.projecthero.mod.client.ironman.HulkbusterLocators.fresh(p);
			if (f == null) {
				continue;
			}
			Vec3 at = p.position().add(f.pos[com.projecthero.mod.client.ironman.HulkbusterLocators.BEAM]);
			double d = at.distanceToSqr(start);
			if (d < bestD) {
				bestD = d;
				best = at;
			}
		}
		return best;
	}

	private static void draw(Minecraft client, IronManBeamPayload beam) {
		ClientLevel level = client.level;
		if (level == null) {
			return;
		}
		// v0.17.7 round 3: the held chest beams (the Mk III Unibeam, the mega-beam) go hidden while a beam clash draws them
		if ((beam.kind() == 16 || beam.kind() == 11 || beam.kind() == 19 || beam.kind() == 22
				|| beam.kind() == com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.BEAM_TRI)
				&& com.projecthero.mod.client.beamclash.BeamClashClient.hidesFrom(beam.start())) {
			return; // v0.17.7 (user): + the Mk IV Tractor Beam (kind 19), the Mk VI Wrist Lasers (kind 22), the Mk VII Tri-Beam (kind 30)
		}
		if (com.projecthero.mod.ironman.ability.era1.sneakc.EraOneSneakC.isBeam(beam.kind())) {
			// v0.18.11 (user): the Mk I-V Sneak+C arcs and bursts are drawn whole (no repulsor sparks or flash)
			com.projecthero.mod.client.ironman.IronManAbilityVisuals.addBeam(beam.start(), beam.end(), beam.kind());
			return;
		}
		// v0.17.7 (user) Mk VIII Space: the Solar Lance (31) and the Unibeam (32) hide while a beam clash draws them; the orbital column
		// (33), the Particle Cannon (34) and the drone's bolts (35) are drawn whole by IronManAbilityVisuals (no repulsor sparks)
		if (beam.kind() >= com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.BEAM_LANCE
				&& beam.kind() <= com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.BEAM_DRONE) {
			boolean held = beam.kind() == com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.BEAM_LANCE
					|| beam.kind() == com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.BEAM_UNIBEAM;
			if (held && com.projecthero.mod.client.beamclash.BeamClashClient.hidesFrom(beam.start())) {
				return;
			}
			com.projecthero.mod.client.ironman.IronManAbilityVisuals.addBeam(beam.start(), beam.end(), beam.kind());
			if (beam.kind() == com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.BEAM_ORBITAL) {
				level.addParticle(ParticleTypes.FLASH, beam.end().x, beam.end().y + 0.5, beam.end().z, 0, 0, 0);
			}
			return;
		}
		// v0.17.7 (user) Mk IX Inferno: the Fire Blast bolt (36) and the held Inferno Stream (37, hidden while a beam clash draws it);
		// drawn whole by IronManAbilityVisuals, a few flames where they land
		if (beam.kind() == com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.BEAM_BLAST
				|| beam.kind() == com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.BEAM_STREAM) {
			boolean held = beam.kind() == com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.BEAM_STREAM;
			if (held && com.projecthero.mod.client.beamclash.BeamClashClient.hidesFrom(beam.start())) {
				return;
			}
			com.projecthero.mod.client.ironman.IronManAbilityVisuals.addBeam(beam.start(), beam.end(), beam.kind());
			level.addParticle(ParticleTypes.FLAME, beam.end().x, beam.end().y, beam.end().z, 0, 0.02, 0);
			return;
		}
		// v0.17.7 (user) Mk IX pink-red energy: the Charged Repulsor bolt (38), the held Unibeam (39) and Wrist Lasers (40); the held two
		// hide while a beam clash draws them
		if (beam.kind() >= com.projecthero.mod.ironman.ability.era1.IronManArmoury.BEAM_MK9_CHARGED
				&& beam.kind() <= com.projecthero.mod.ironman.ability.era1.IronManArmoury.BEAM_MK9_LASER) {
			boolean held = beam.kind() != com.projecthero.mod.ironman.ability.era1.IronManArmoury.BEAM_MK9_CHARGED;
			if (held && com.projecthero.mod.client.beamclash.BeamClashClient.hidesFrom(beam.start())) {
				return;
			}
			com.projecthero.mod.client.ironman.IronManAbilityVisuals.addBeam(beam.start(), beam.end(), beam.kind());
			return;
		}
		if (beam.kind() == com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.BEAM_TRI) {
			// v0.17.7 (user) Mk VII Tri-Beam: drawn whole by IronManMk7Visuals, a few sparks where it lands
			com.projecthero.mod.client.ironman.IronManAbilityVisuals.addBeam(beam.start(), beam.end(), beam.kind());
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, beam.end().x, beam.end().y, beam.end().z, 0, 0, 0);
			return;
		}
		// v0.17.7 (user) Mk VI Wrist Lasers (kind 22): drawn steady, re-sent every 2 ticks -- no flash / spark spam at the muzzle
		if (beam.kind() == 22) {
			com.projecthero.mod.client.ironman.IronManAbilityVisuals.addBeam(beam.start(), beam.end(), beam.kind());
			return;
		}
		// v0.17.7 (user) Mk IV Hydro (kinds 17-21): drawn whole by IronManMk4Visuals -- no repulsor sparks or flash (the air blasts
		// must read as clear air, the cable as steel)
		if (beam.kind() >= 17 && beam.kind() <= 21) {
			com.projecthero.mod.client.ironman.IronManAbilityVisuals.addBeam(beam.start(), beam.end(), beam.kind());
			if (beam.kind() == 18) {
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, beam.end().x, beam.end().y, beam.end().z, 0, 0, 0);
			}
			return;
		}
		Vec3 a = beam.kind() == 11 ? hulkbusterReactor(level, beam.start()) : beam.start();
		Vec3 b = beam.end();
		double length = a.distanceTo(b);
		// v0.14.27: kind 4 = a Mark III minigun tracer -- just the streak and a spark where it lands (no flash spam)
		if (beam.kind() == 4) {
			com.projecthero.mod.client.ironman.IronManAbilityVisuals.addBeam(a, b, 4);
			level.addParticle(ParticleTypes.CRIT, b.x, b.y, b.z, 0, 0, 0);
			return;
		}
		// kind 3 = the Mark 4 wrist laser: a thin, dense red line.
		boolean redLaser = beam.kind() == 3;
		int steps = Math.max(2, (int) (length * (beam.kind() == 2 ? 8 : redLaser ? 12 : 5)));
		ParticleOptions core = redLaser
				? new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1.0f, 0.05f, 0.05f), 0.7f)
				: ParticleTypes.END_ROD;
		ParticleOptions spark = redLaser ? ParticleTypes.FLAME
				: beam.kind() == 0 ? ParticleTypes.ELECTRIC_SPARK : beam.kind() == 12 ? ParticleTypes.FLAME // v0.16.7: Mk IX Fire Blast
				// v0.17.7 (user): the Mk V's red Repulsor Blast throws red sparks
				: beam.kind() == com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.BEAM_RED_REPULSOR
						? new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1.0f, 0.15f, 0.1f), 0.8f)
				: ParticleTypes.GLOW;

		// v0.14.26: a real rendered beam (IronManAbilityVisuals) instead of a dense particle line -- a few sparks remain
		com.projecthero.mod.client.ironman.IronManAbilityVisuals.addBeam(a, b, beam.kind());
		for (int i = 0; i <= steps; i += Math.max(4, steps / 6)) {
			Vec3 p = a.lerp(b, (double) i / steps);
			level.addParticle(spark, p.x, p.y, p.z, 0, 0, 0);
		}
		// impact flash
		level.addParticle(beam.kind() == 2 || redLaser ? ParticleTypes.EXPLOSION : beam.kind() == 16 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.FLASH,
				b.x, b.y, b.z, 0, 0, 0);
		if (beam.kind() == 2) {
			level.playLocalSound(a.x, a.y, a.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8f, 0.6f, false);
		}
	}
}
