package com.projecthero.mod.client.space.mars.worm;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.space.mars.worm.MarsWorm;
import com.projecthero.mod.space.mars.worm.SandwormEntity;
import com.projecthero.mod.space.mars.worm.WormToothBlade;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/** v0.18.2 Mars: the Sandworm on the client, and the Worm Tooth Blade's dash. Called once from {@code MarsClient}. */
public final class MarsWormClient {
	/** Paths that arrived before their worm did. */
	private static final Map<Integer, List<Vector3f>> PATHS = new HashMap<>();

	private MarsWormClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(MarsWorm.SANDWORM, SandwormRenderer::new);
		EntityRendererRegistry.register(MarsWorm.PART, NoopRenderer::new);
		EntityRendererRegistry.register(MarsWorm.SPIT, ctx -> new ThrownItemRenderer<>(ctx, 2.6f, true));
		BlockRenderLayerMap.INSTANCE.putBlock(MarsWorm.THUMPER, RenderType.cutout());
		ClientPlayNetworking.registerGlobalReceiver(MarsWorm.Path.TYPE, (p, ctx) -> PATHS.put(p.id(), p.points()));
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(PATHS::clear));
		ClientTickEvents.START_CLIENT_TICK.register(MarsWormClient::tick);
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.isPaused()) {
			return;
		}
		PATHS.entrySet().removeIf(e -> {
			if (mc.level.getEntity(e.getKey()) instanceof SandwormEntity w) {
				w.spine.load(e.getValue().stream().map(Vec3::new).toList());
				return true;
			}
			return false;
		});
		int dash = p.getAttachedOrElse(WormToothBlade.DASH, 0);
		if (dash != 0 && !p.isPassenger()) {
			double a = Math.toRadians(p.getYRot());
			p.setDeltaMovement(-Math.sin(a) * WormToothBlade.SPEED, dash == WormToothBlade.UNDER ? Math.min(p.getDeltaMovement().y, 0) - 0.15 : Math.max(0, p.getDeltaMovement().y), Math.cos(a) * WormToothBlade.SPEED);
		}
	}
}
