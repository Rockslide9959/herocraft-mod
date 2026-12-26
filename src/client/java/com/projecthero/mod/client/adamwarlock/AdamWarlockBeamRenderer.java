package com.projecthero.mod.client.adamwarlock;

import com.projecthero.mod.adamwarlock.AdamWarlock;
import com.projecthero.mod.adamwarlock.AdamWarlockConfig;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.client.eyebeam.EyeBeamFx;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.2 Adam Warlock's Soul Gem Beam (Shift+R held): one green beam from the gem on his brow, drawn by the shared eye-beam look
 * ({@link EyeBeamFx#brow}) in the Soul Gem's {@link #SOUL} style. Driven by the synced state, so every player sees everyone's; each
 * client ray-casts the far end along the shooter's interpolated look. Hidden while the beam is locked in a clash
 * ({@link BeamClashClient#hides}).
 */
public final class AdamWarlockBeamRenderer {
	/** The Soul Gem: green with a pale-green core, soul sparks. */
	public static final EyeBeamFx.Style SOUL = EyeBeamFx.Style.solid(0x22E068, EyeBeamFx.Look.of(0x22E068, 0x9CFFC0, 0x04100A, 0x14B850, 0xC0FFD4,
			new DustParticleOptions(new Vector3f(0.2f, 0.9f, 0.4f), 0.9f), new DustParticleOptions(new Vector3f(0.6f, 1f, 0.75f), 0.6f), ParticleTypes.SOUL, true));

	private AdamWarlockBeamRenderer() {
	}

	static void render(WorldRenderContext context) {
		Minecraft client = Minecraft.getInstance();
		ClientLevel level = client.level;
		if (level == null) {
			return;
		}
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		for (Player player : level.players()) {
			if (!AdamWarlock.beaming(player) || BeamClashClient.hides(player)) {
				continue;
			}
			Vec3 eye = player.getEyePosition(partial);
			Vec3 dir = player.getViewVector(partial);
			EyeBeamFx.brow(player, 0, SOUL, dir, EyeBeamFx.ray(level, player, eye, dir, AdamWarlockConfig.BEAM_RANGE, true), 1.25f, 1f);
		}
	}
}
