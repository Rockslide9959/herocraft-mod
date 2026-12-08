package com.projecthero.mod.client.mutant;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;

/**
 * v0.18.2 the awakening scene on the client. A Mutant that draws its own burst registers it here; anything made of sounds and
 * particles belongs in the server-side {@code Mutants.Burst} instead.
 */
public final class MutantAwakeningClient {
	/** Drawn on the player (the player model's space, as a render layer) from the burst on; {@code age} in ticks since it. */
	@FunctionalInterface
	public interface Burst {
		void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidModel<?> model, float age);
	}

	private static final Map<String, Burst> BURSTS = new HashMap<>();

	private MutantAwakeningClient() {
	}

	public static void register(String key, Burst burst) {
		BURSTS.put(key, burst);
	}

	static Burst burst(String key) {
		return BURSTS.get(key);
	}
}
