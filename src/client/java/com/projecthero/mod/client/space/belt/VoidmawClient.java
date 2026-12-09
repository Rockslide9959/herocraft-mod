package com.projecthero.mod.client.space.belt;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.space.belt.BeltWorm;
import com.projecthero.mod.space.belt.VoidmawEntity;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/** v0.18.2: the Voidmaw on the client. Called once from {@code SpaceClient}. */
public final class VoidmawClient {
	/** Paths that arrived before their worm did (cleared on disconnect). */
	private static final Map<Integer, List<Vector3f>> PATHS = new HashMap<>();

	private VoidmawClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(BeltWorm.VOIDMAW, VoidmawRenderer::new);
		EntityRendererRegistry.register(BeltWorm.PART, NoopRenderer::new);
		EntityRendererRegistry.register(BeltWorm.DEBRIS, ctx -> new ThrownItemRenderer<>(ctx, 2.4f, true));
		ClientPlayNetworking.registerGlobalReceiver(BeltWorm.Path.TYPE, (p, ctx) -> PATHS.put(p.id(), p.points()));
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(PATHS::clear));
		ClientTickEvents.START_CLIENT_TICK.register(VoidmawClient::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null || PATHS.isEmpty()) {
			return;
		}
		PATHS.entrySet().removeIf(e -> {
			if (mc.level.getEntity(e.getKey()) instanceof VoidmawEntity w) {
				w.spine.load(e.getValue().stream().map(Vec3::new).toList());
				return true;
			}
			return PATHS.size() > 16;
		});
	}
}
