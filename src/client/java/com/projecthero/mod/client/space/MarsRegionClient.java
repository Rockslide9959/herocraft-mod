package com.projecthero.mod.client.space;

import java.util.ArrayDeque;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceDimensions;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.2 Mars update, client side: what each region does to the sky, the haze and the dust storms ({@link Look}, faded from one to the next
 * as you cross over), ash and embers over Olympus, glints in the Crystal Canyons, and the dunes' moving sand: footprints that fill in again,
 * sand sliding down from them and blowing off the crests. Nothing here touches a block.
 */
public final class MarsRegionClient {
	/**
	 * A region's look. sky / haze: colours mixed into the day sky and the horizon by {@code tint}; far: the haze's distance (1 = all the way
	 * out); dust: the storm's colour; stormFog: how far you see in a full storm; glow: light on the night horizon.
	 */
	private enum Look {
		PLAINS(0xB88557, 0xDBAD80, 0f, 0.85f, 0x9E5E33, 28, 0x000000),
		DUNES(0xB9643C, 0xCF6B42, 0.8f, 0.7f, 0xA03A20, 20, 0x100402),
		OLYMPUS(0x6E4A3E, 0x8A5244, 0.9f, 0.8f, 0x3C302E, 24, 0x4A1606),
		CRYSTAL(0xC07A62, 0xD88474, 0.6f, 1f, 0xB04A48, 46, 0x3A0A16),
		POLAR(0xC8B09C, 0xE6DCD2, 0.5f, 0.95f, 0xCFC4BC, 24, 0x060608);

		final float[] v;

		Look(int sky, int haze, float tint, float far, int dust, float stormFog, int glow) {
			v = new float[] { r(sky), g(sky), b(sky), r(haze), g(haze), b(haze), tint, far, r(dust), g(dust), b(dust), stormFog, r(glow), g(glow), b(glow) };
		}

		private static float r(int c) {
			return (c >> 16 & 255) / 255f;
		}

		private static float g(int c) {
			return (c >> 8 & 255) / 255f;
		}

		private static float b(int c) {
			return (c & 255) / 255f;
		}
	}

	private static final ResourceLocation PRINT = ProjectHeroMod.id("textures/effect/sand_print.png");
	private static final int PRINT_LIFE = 500, MAX_PRINTS = 400;

	/** A footprint on top of a sand block. */
	private record Print(double x, double y, double z, float yaw, boolean left, long born) {
	}

	private static float[] now = Look.PLAINS.v.clone();
	private static Look look = Look.PLAINS;
	private static final ArrayDeque<Print> PRINTS = new ArrayDeque<>();
	private static final java.util.Map<Integer, Vec3> LAST_STEP = new java.util.HashMap<>();
	private static final java.util.Map<Integer, Boolean> LAST_FOOT = new java.util.HashMap<>();
	private static ClientLevel in;

	private MarsRegionClient() {
	}

	static void initialize() {
		BlockRenderLayerMap.INSTANCE.putBlock(SpaceBlocks.CANYON_CRYSTAL_CLUSTER, RenderType.cutout());
		ClientTickEvents.END_CLIENT_TICK.register(MarsRegionClient::tick);
		WorldRenderEvents.AFTER_ENTITIES.register(MarsRegionClient::prints);
	}

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level != in) {
			in = level;
			PRINTS.clear();
			LAST_STEP.clear();
			LAST_FOOT.clear();
			now = Look.PLAINS.v.clone();
		}
		if (level == null || mc.player == null || level.dimension() != SpaceDimensions.MARS || mc.isPaused()) {
			return;
		}
		Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
		look = lookAt(level, BlockPos.containing(eye));
		for (int i = 0; i < now.length; i++) {
			now[i] += (look.v[i] - now[i]) * 0.03f;
		}
		RandomSource r = level.random;
		boolean open = eye.y > level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(eye.x), Mth.floor(eye.z)) - 24;
		if (look == Look.OLYMPUS && open) {
			for (int i = 0; i < 4; i++) {
				level.addParticle(i == 0 && r.nextInt(3) == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.ASH, eye.x + (r.nextDouble() - 0.5) * 36, eye.y + (r.nextDouble() - 0.3) * 18,
						eye.z + (r.nextDouble() - 0.5) * 36, 0, i == 0 ? 0.03 : 0, 0);
			}
		} else if (look == Look.CRYSTAL && open && r.nextInt(3) == 0) {
			level.addParticle(new DustParticleOptions(new Vector3f(1f, 0.45f, 0.4f), 0.6f), eye.x + (r.nextDouble() - 0.5) * 24, eye.y + (r.nextDouble() - 0.5) * 14,
					eye.z + (r.nextDouble() - 0.5) * 24, 0, 0.02, 0);
		} else if (look == Look.DUNES && open) {
			crestSand(level, eye, r);
		}
		long t = level.getGameTime();
		while (!PRINTS.isEmpty() && (t - PRINTS.peekFirst().born > PRINT_LIFE || PRINTS.size() > MAX_PRINTS)) {
			PRINTS.pollFirst();
		}
		for (AbstractClientPlayer p : level.players()) {
			step(level, p, t, r);
		}
	}

	private static Look lookAt(ClientLevel level, BlockPos at) {
		return level.getBiome(at).unwrapKey().map(k -> switch (k.location().getPath()) {
			case "mars_dunes" -> Look.DUNES;
			case "mars_olympus" -> Look.OLYMPUS;
			case "mars_crystal" -> Look.CRYSTAL;
			case "mars_polar" -> Look.POLAR;
			default -> Look.PLAINS;
		}).orElse(Look.PLAINS);
	}

	// ---------------------------------------------------------------- the dunes' sand

	private static boolean sand(ClientLevel level, BlockPos at) {
		return level.getBlockState(at).is(SpaceBlocks.CRIMSON_SAND);
	}

	private static int top(ClientLevel level, double x, double z) {
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
	}

	/** Every stride on dune sand leaves a print, kicks up a trail and lets sand slide off downhill. */
	private static void step(ClientLevel level, AbstractClientPlayer p, long t, RandomSource r) {
		Vec3 last = LAST_STEP.get(p.getId());
		if (!p.onGround() || p.isSpectator() || p.isPassenger()) {
			return;
		}
		if (last != null && last.distanceToSqr(p.position()) < 0.75 * 0.75) {
			return;
		}
		LAST_STEP.put(p.getId(), p.position());
		BlockPos under = BlockPos.containing(p.getX(), p.getY() - 0.3, p.getZ());
		if (last == null || !sand(level, under)) {
			return;
		}
		float yaw = (float) Math.atan2(p.getZ() - last.z, p.getX() - last.x);
		boolean left = !LAST_FOOT.getOrDefault(p.getId(), false);
		LAST_FOOT.put(p.getId(), left);
		double side = (left ? -0.17 : 0.17) * p.getScale(), px = p.getX() - Math.sin(yaw) * side, pz = p.getZ() + Math.cos(yaw) * side;
		PRINTS.addLast(new Print(px, under.getY() + 1.012, pz, yaw, left, t));
		BlockParticleOption grain = new BlockParticleOption(ParticleTypes.BLOCK, SpaceBlocks.CRIMSON_SAND.defaultBlockState());
		DustParticleOptions dust = new DustParticleOptions(new Vector3f(0.72f, 0.27f, 0.17f), 1.1f);
		for (int i = 0; i < (p.isSprinting() ? 6 : 3); i++) {
			level.addParticle(i % 2 == 0 ? dust : grain, px, under.getY() + 1.05, pz, -Math.cos(yaw) * 0.08 + (r.nextDouble() - 0.5) * 0.06, 0.06, -Math.sin(yaw) * 0.08 + (r.nextDouble() - 0.5) * 0.06);
		}
		// downhill: the steepest way within 3 blocks
		double hx = top(level, px - 3, pz) - top(level, px + 3, pz), hz = top(level, px, pz - 3) - top(level, px, pz + 3), l = Math.hypot(hx, hz);
		if (l >= 1.5) {
			hx /= l;
			hz /= l;
			for (int i = 0; i < 10; i++) {
				double k = r.nextDouble() * 4.5, off = (r.nextDouble() - 0.5) * (0.5 + k * 0.4), x = px + hx * k - hz * off, z = pz + hz * k + hx * off;
				level.addParticle(i % 3 == 0 ? dust : grain, x, top(level, x, z) + 0.06, z, hx * 0.16, 0.01, hz * 0.16);
			}
		}
	}

	/** Sand smoking off the dune crests round the camera, on the wind. */
	private static void crestSand(ClientLevel level, Vec3 eye, RandomSource r) {
		float a = MarsWeatherClient.windAngle(level.getGameTime());
		double wx = Math.cos(a), wz = Math.sin(a);
		DustParticleOptions dust = new DustParticleOptions(new Vector3f(0.78f, 0.36f, 0.22f), 1.8f);
		for (int i = 0; i < 24; i++) {
			double x = eye.x + (r.nextDouble() - 0.5) * 76, z = eye.z + (r.nextDouble() - 0.5) * 76;
			int y = top(level, x, z);
			if (y <= level.getMinBuildHeight() || Math.abs(y - eye.y) > 40 || top(level, x - wx * 5, z - wz * 5) > y || top(level, x + wx * 6, z + wz * 6) > y - 3) {
				continue; // not a crest with the wind coming over it
			}
			for (int k = 0; k < 3; k++) {
				level.addParticle(k == 0 ? new BlockParticleOption(ParticleTypes.BLOCK, SpaceBlocks.CRIMSON_SAND.defaultBlockState()) : dust, x + wx * k * 0.8, y + 0.15 + k * 0.12, z + wz * k * 0.8,
						wx * 0.3, 0.03, wz * 0.3);
			}
		}
	}

	private static void prints(WorldRenderContext ctx) {
		ClientLevel level = Minecraft.getInstance().level;
		if (PRINTS.isEmpty() || level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		Vec3 cam = ctx.camera().getPosition();
		PoseStack ps = ctx.matrixStack();
		VertexConsumer vc = ctx.consumers().getBuffer(RenderType.entityTranslucent(PRINT));
		long t = level.getGameTime();
		for (Print q : PRINTS) {
			BlockPos under = BlockPos.containing(q.x, q.y - 0.5, q.z);
			if (cam.distanceToSqr(q.x, q.y, q.z) > 40 * 40 || !sand(level, under)) {
				continue;
			}
			int alpha = (int) (245 * Mth.clamp((PRINT_LIFE - (t - q.born)) / (float) PRINT_LIFE * 1.4f, 0f, 1f));
			int light = LevelRenderer.getLightColor(level, under.above());
			ps.pushPose();
			ps.translate(q.x - cam.x, q.y - cam.y, q.z - cam.z);
			float c = Mth.cos(q.yaw), s = Mth.sin(q.yaw), l = 0.28f, w = q.left ? -0.15f : 0.15f;
			for (float[] v : new float[][] { { -l, -w, 0, 0 }, { -l, w, 0, 1 }, { l, w, 1, 1 }, { l, -w, 1, 0 } }) {
				vc.addVertex(ps.last(), v[0] * c - v[1] * s, 0, v[0] * s + v[1] * c).setColor(255, 255, 255, alpha).setUv(v[2], v[3]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
						.setNormal(ps.last(), 0, 1, 0);
			}
			ps.popPose();
		}
	}

	// ---------------------------------------------------------------- what the sky, the fog and the storm read

	/** Mixes the region into a sky colour (0 = overhead, 3 = the horizon), by day or night. */
	static void sky(float[] rgb, int part, float day) {
		for (int i = 0; i < 3; i++) {
			rgb[i] = Mth.lerp(now[6] * day, rgb[i], now[part + i]) + now[12 + i] * (1 - day) * (part == 0 ? 0.35f : 1f);
		}
	}

	/** Mixes the region into the fog. {@code day}: 0..1. */
	public static void fog(float[] rgb, float day) {
		sky(rgb, 3, day);
	}

	/** The haze's far end, as a share of the render distance. */
	public static float far() {
		return now[7];
	}

	public static float stormFog() {
		return now[11];
	}

	/** The storm's dust colour: 0 red, 1 green, 2 blue. */
	static float dust(int i) {
		return now[8 + i];
	}

	/** What a storm throws about here. */
	static Block stormBlock() {
		return switch (look) {
			case DUNES, CRYSTAL -> SpaceBlocks.CRIMSON_SAND;
			case OLYMPUS -> Blocks.BASALT;
			case POLAR -> Blocks.SNOW_BLOCK;
			default -> SpaceBlocks.MARTIAN_SAND;
		};
	}

	/** Embers in Olympus's ash storms, crystal glitter in the canyons'. */
	static void stormExtra(ClientLevel level, double x, double y, double z, double wx, double wz) {
		if (look == Look.OLYMPUS) {
			level.addParticle(ParticleTypes.FLAME, x, y, z, wx * 0.5, 0.02, wz * 0.5);
		} else if (look == Look.CRYSTAL) {
			level.addParticle(new DustParticleOptions(new Vector3f(1f, 0.55f, 0.5f), 0.8f), x, y, z, wx, 0, wz);
		}
	}
}
