package com.projecthero.mod.client.ironman;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.Mk3OilSpray;
import com.projecthero.mod.network.IronManOilPayload;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.17.7 round 3 (user: "give the oil a model/vfx that looks like oil on the ground") -- the Mk III's sprayed oil, drawn from
 * {@link IronManOilPayload}.
 *
 * <p><b>Round 4</b> (user, with a screenshot of overlapping dark discs crossed by bright green / purple / orange bands: "the oil
 * also has disconnects in it, please fix that"; "make the oil spray power better"). Rebuilt as one continuous surface:
 * <ul>
 *   <li><b>One mesh per height.</b> Puddles at the same ground height share a {@link #G}-block grid. Every puddle adds a soft
 *   disc (its slightly irregular edge, seeded by its id, plus a fixed world-space wobble) into each grid point as
 *   {@code exp(K * (edge - distance))}; the point's field is {@code ln(sum) / K} -- a smooth union, so overlaps melt into one blob
 *   with no seams, no double-darkening and one consistent soft edge ({@link #FEATHER}). Points over no floor at that height (a
 *   ledge, the face of a step, inside a block) are dropped, so oil never hangs in the air. The mesh is rebuilt only when the
 *   puddles change (or every {@link #REBUILD_TICKS} for the light); each frame only recolours it.</li>
 *   <li><b>The look.</b> A dark glossy black-brown pool, thicker and darker inside, thinner and browner at the rim; a faint
 *   thin-film iridescence (low alpha, smooth, mostly near the thin edges) whose hue drifts with world position, the view angle
 *   and time; a sky reflection at grazing angles (Fresnel) and a small sun / moon specular highlight; all scaled by the light
 *   so it never glows at night. Burning oil scorches redder under a flickering additive fire glow, with flames / smoke / lava
 *   pops thrown up across the burning area. The last second fades out.</li>
 *   <li><b>Ghosts.</b> The server's puddles reach a client a few ticks after the oil lands -- several blocks at sprint-flight
 *   speed -- so each client also lays short-lived discs along every stream's landing path itself (the server's own maths and
 *   new-puddle size), merged into the same surface: the slick starts right where the stream hits.</li>
 *   <li><b>The spray stream.</b> Every Mk III spraying (the synced {@code MK3_OIL_SLICK} pose) gets a thin dark curved stream
 *   from the palm nozzle to where the oil really lands ({@link Mk3OilSpray#landing}, the server's own maths), droplets running
 *   down it and fanning out toward the ground, and a splatter where it hits. Drawn geometry, not particles.</li>
 * </ul>
 * The server's puddles are plain discs ({@code EraOneMk3Moves.inSlick}); the drawn edge wobbles round the same radius, so what
 * slows and burns is what you see.
 */
public final class IronManOilRenderer {
	private IronManOilRenderer() {
	}

	/** A puddle as last heard of, with the game time it dries up. */
	private record Seen(IronManOilPayload.Puddle p, long expires) {
	}

	private static final List<Seen> PUDDLES = new ArrayList<>();
	private static long lastPacket = -1L;
	/** Nothing heard for this long (the server sends every 5 ticks while there is oil): the list is dropped. */
	private static final int STALE_TICKS = 40;
	/** The surface grid (blocks; a third, so grid lines fall on block edges). */
	static final float G = 1f / 3f;
	/** The surface sits this far above the floor (no z-fighting). */
	private static final double LIFT = 0.02;
	/** The width of the soft outer edge (blocks). */
	private static final float FEATHER = 0.55f;
	/** Smooth-union sharpness: higher = closer to a plain union of discs. */
	private static final float K = 4f;

	/** The mesh is rebuilt at least this often (the light under it changes with the time of day / torches). */
	private static final int REBUILD_TICKS = 40;
	private static final double DRAW_RANGE = 128.0;

	/** One grid point of the surface: built once per rebuild, recoloured each frame. */
	private static final class Vert {
		final int ix;
		final int iz;
		final float x;
		final float z;
		final double y;
		/** World-fixed noise: the film's hue drift, its patchiness, the edge wobble. */
		final float n1;
		final float n2;
		final float edgeNoise;
		double sum;
		double burnSum;
		long expires;
		float cover;
		float thick;
		float burn;
		float light;
		// per frame
		long frame = Long.MIN_VALUE;
		int r;
		int g;
		int b;
		int a;
		int fireA;
		int fireG;

		Vert(int ix, int iz, double y) {
			this.ix = ix;
			this.iz = iz;
			this.x = ix * G;
			this.z = iz * G;
			this.y = y;
			this.n1 = noise(x / 2.6, z / 2.6);
			this.n2 = noise(x / 1.1 + 37.0, z / 1.1 + 11.0);
			this.edgeNoise = (noise(x / 1.4 + 5.0, z / 1.4 + 9.0) - 0.5f) * 0.24f;
		}
	}

	/** All puddles at one ground height: their grid points and the cells that have any oil. */
	private static final class Layer {
		final double y;
		final Long2ObjectOpenHashMap<Vert> verts = new Long2ObjectOpenHashMap<>();
		final LongOpenHashSet cells = new LongOpenHashSet();
		final Long2ByteOpenHashMap support = new Long2ByteOpenHashMap();

		Layer(double y) {
			this.y = y;
		}
	}

	private static final List<Layer> LAYERS = new ArrayList<>();
	/** Grid points well inside burning oil (where the client throws flames). */
	private static final List<Vert> BURNING = new ArrayList<>();
	private static long signature;
	private static boolean dirty;
	private static long builtAt = -100000L;
	private static long frameId;

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(IronManOilPayload.TYPE, (payload, context) -> context.client().execute(() -> {
			ClientLevel level = context.client().level;
			long now = level == null ? 0L : level.getGameTime();
			PUDDLES.clear();
			long sig = 17L;
			for (IronManOilPayload.Puddle p : payload.puddles()) {
				PUDDLES.add(new Seen(p, now + p.ticksLeft()));
				sig = sig * 31L + p.id();
				sig = sig * 31L + Float.floatToIntBits(p.radius());
				sig = sig * 31L + (p.burning() ? 1 : 0);
				sig = sig * 31L + Math.round(p.centre().y * 16.0);
			}
			if (sig != signature || PUDDLES.isEmpty()) {
				signature = sig;
				dirty = true;
			} else {
				patchExpiry();
			}
			lastPacket = now;
		}));
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> clear());
		ClientTickEvents.END_CLIENT_TICK.register(IronManOilRenderer::tick);
		WorldRenderEvents.AFTER_ENTITIES.register(IronManOilRenderer::render);
	}

	private static void clear() {
		PUDDLES.clear();
		LAYERS.clear();
		BURNING.clear();
		GHOSTS.clear();
		LAST_GHOST.clear();
		signature = 0L;
		dirty = false;
	}

	// ---------------------------------------------------------------- tick: staleness, rebuilds, flames

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null) {
			clear();
			return;
		}
		long now = level.getGameTime();
		if (!PUDDLES.isEmpty() && (now - lastPacket > STALE_TICKS || now < lastPacket)) {
			clear();
			return;
		}
		if (!mc.isPaused()) {
			tickGhosts(level, now);
		}
		if (dirty || !PUDDLES.isEmpty() && now - builtAt >= REBUILD_TICKS) {
			rebuild(level);
			builtAt = now;
			dirty = false;
		}
		if (mc.isPaused() || BURNING.isEmpty()) {
			return;
		}
		// burning oil: flames all across the burning area (spread over the grid points, not per puddle, so overlaps do not pile up)
		RandomSource rand = level.getRandom();
		int n = Math.min(28, 2 + BURNING.size() / 14);
		for (int i = 0; i < n; i++) {
			Vert v = BURNING.get(rand.nextInt(BURNING.size()));
			if (v.expires <= now) {
				continue;
			}
			double x = v.x + (rand.nextDouble() - 0.5) * G * 2;
			double z = v.z + (rand.nextDouble() - 0.5) * G * 2;
			level.addParticle(ParticleTypes.FLAME, x, v.y + 0.05, z, 0, 0.02 + rand.nextDouble() * 0.03, 0);
			if (rand.nextInt(8) == 0) {
				level.addParticle(ParticleTypes.SMALL_FLAME, x, v.y + 0.3 + rand.nextDouble() * 0.4, z, 0, 0.04, 0);
			}
			if (rand.nextInt(60) == 0) {
				level.addParticle(ParticleTypes.LARGE_SMOKE, x, v.y + 0.6, z, 0, 0.05, 0);
			} else if (rand.nextInt(20) == 0) {
				level.addParticle(ParticleTypes.SMOKE, x, v.y + 0.5, z, 0, 0.03, 0);
			}
			if (rand.nextInt(40) == 0) {
				level.addParticle(ParticleTypes.LAVA, x, v.y + 0.1, z, 0, 0, 0);
			}
		}
	}

	// ---------------------------------------------------------------- the surface

	private static long key(int ix, int iz) {
		return ((long) ix << 32) ^ (iz & 0xFFFFFFFFL);
	}

	/**
	 * One disc of oil for the surface: a server puddle, or a ghost (see {@link #tickGhosts}). Its edge wobbles round {@code r}
	 * as {@code r * (1 + sum a_n sin(n theta + phase_n))} for n = 3, 5, 9 -- kept as sin / cos amplitudes so the build needs no
	 * trigonometry per grid point (powers of the unit direction give cos / sin of n theta).
	 */
	private record Disc(Vec3 c, float r, boolean burning, long expires, double s3, double c3, double s5, double c5, double s9, double c9) {
		static Disc of(Vec3 c, float r, int id, boolean burning, long expires) {
			double p3 = id * 1.7, p5 = id * 0.9, p9 = id * 2.3;
			return new Disc(c, r, burning, expires, 0.05 * Math.cos(p3), 0.05 * Math.sin(p3), 0.035 * Math.cos(p5), 0.035 * Math.sin(p5),
					0.02 * Math.cos(p9), 0.02 * Math.sin(p9));
		}

		/** The edge radius toward the unit direction (co, si). */
		double edge(double co, double si) {
			double c2 = co * co - si * si, s2 = 2 * co * si;
			double c3 = c2 * co - s2 * si, s3 = c2 * si + s2 * co;
			double c4 = c2 * c2 - s2 * s2, s4 = 2 * c2 * s2;
			double c5 = c4 * co - s4 * si, s5 = c4 * si + s4 * co;
			double c9 = c5 * c4 - s5 * s4, s9 = c5 * s4 + s5 * c4;
			// sin(n t + p) = sin(n t) cos p + cos(n t) sin p
			return r * (1.0 + s3 * this.s3 + c3 * this.c3 + s5 * this.s5 + c5 * this.c5 + s9 * this.s9 + c9 * this.c9);
		}
	}

	// ---------------------------------------------------------------- ghosts: the oil under the stream before the server's catches up

	/** A disc of oil drawn where a stream lands right now, until the server's own puddles (a few ticks behind) arrive. */
	private record Ghost(Vec3 at, int id, long until) {
	}

	private static final List<Ghost> GHOSTS = new ArrayList<>();
	private static final Map<Integer, Vec3> LAST_GHOST = new HashMap<>();
	/** How long a ghost is drawn (longer than the server's sync lag at sprint-flight speed). */
	private static final int GHOST_TICKS = 16;

	/**
	 * Round 4: sprint-flying, the server's puddles reach a client a few ticks after the oil lands (several blocks at that speed),
	 * so the slick's front would trail behind the stream. Every client lays short-lived ghost discs along each stream's landing
	 * path -- the same {@link Mk3OilSpray#landing} / {@link Mk3OilSpray#trail} the server uses, the server's new-puddle radius --
	 * merged into the same surface, so the slick starts right where the stream hits.
	 */
	private static void tickGhosts(ClientLevel level, long now) {
		boolean changed = GHOSTS.removeIf(g -> g.until() <= now);
		Minecraft mc = Minecraft.getInstance();
		for (Player pl : level.players()) {
			if (spraying(pl) == null || mc.player == null || pl.distanceToSqr(mc.player) > 96.0 * 96.0) {
				LAST_GHOST.remove(pl.getId());
				continue;
			}
			Vec3 land = Mk3OilSpray.landing(level, pl, pl.position(), pl.getLookAngle(), pl.getYRot(), pl.getEyeHeight());
			if (land == null) {
				LAST_GHOST.remove(pl.getId());
				continue;
			}
			Vec3 from = LAST_GHOST.get(pl.getId());
			if (from != null && from.distanceTo(land) > 16.0) {
				from = null;
			}
			List<Vec3> path = Mk3OilSpray.trail(from, land, 1.0);
			for (int i = 0; i < path.size(); i++) {
				Vec3 q = path.get(i);
				Vec3 g = i == path.size() - 1 ? land : Mk3OilSpray.groundBelow(level, pl, q);
				if (g != null && Math.abs(g.y - q.y) <= 2.5) {
					GHOSTS.add(new Ghost(g, (int) (Double.doubleToLongBits(g.x * 31.0 + g.z) ^ pl.getId()), now + GHOST_TICKS));
					changed = true;
				}
			}
			if (GHOSTS.size() > 256) {
				GHOSTS.subList(0, GHOSTS.size() - 256).clear();
			}
			LAST_GHOST.put(pl.getId(), land);
		}
		if (changed) {
			dirty = true;
		}
	}

	private static void rebuild(ClientLevel level) {
		LAYERS.clear();
		BURNING.clear();
		Map<Long, Layer> byHeight = new HashMap<>();
		List<Disc> discs = new ArrayList<>(PUDDLES.size() + GHOSTS.size());
		for (Seen s : PUDDLES) {
			discs.add(Disc.of(s.p().centre(), s.p().radius(), s.p().id(), s.p().burning(), s.expires()));
		}
		long far = level.getGameTime() + 400L; // a ghost never fades (it goes when the server's oil is there)
		for (Ghost g : GHOSTS) {
			discs.add(Disc.of(g.at(), (float) com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.OIL_PATCH_RADIUS, g.id(), false, far));
		}
		for (Disc p : discs) {
			Layer layer = byHeight.computeIfAbsent(Math.round(p.c().y * 16.0), k -> {
				Layer l = new Layer(p.c().y);
				LAYERS.add(l);
				return l;
			});
			double cx = p.c().x;
			double cz = p.c().z;
			double reach = p.r() * 1.11 + FEATHER;
			int ix0 = Mth.floor((cx - reach) / G), ix1 = Mth.ceil((cx + reach) / G);
			int iz0 = Mth.floor((cz - reach) / G), iz1 = Mth.ceil((cz + reach) / G);
			for (int ix = ix0; ix <= ix1; ix++) {
				double dx = ix * G - cx;
				for (int iz = iz0; iz <= iz1; iz++) {
					double dz = iz * G - cz;
					double d = Math.sqrt(dx * dx + dz * dz);
					if (d > reach) {
						continue;
					}
					long k = key(ix, iz);
					Vert v = layer.verts.get(k);
					if (v == null) {
						v = new Vert(ix, iz, layer.y);
						layer.verts.put(k, v);
					}
					double sd = (d < 1.0e-6 ? p.r() : p.edge(dx / d, dz / d)) - d + v.edgeNoise;
					double e = Math.exp(K * sd);
					v.sum += e;
					if (p.burning()) {
						v.burnSum += e;
					}
					if (sd > -FEATHER) {
						v.expires = Math.max(v.expires, p.expires());
					}
				}
			}
		}
		for (Layer layer : LAYERS) {
			for (Vert v : layer.verts.values()) {
				double f = v.sum <= 0.0 ? -10.0 : Math.log(v.sum) / K;
				float cover = smooth((float) ((f + FEATHER * 0.5) / FEATHER));
				if (cover < 0.01f || !supported(level, layer, v)) {
					v.cover = 0f;
					continue;
				}
				v.cover = cover;
				v.thick = Mth.clamp((float) (f / 1.2), 0f, 1f);
				v.burn = (float) (v.burnSum / v.sum);
				v.light = 0.25f + 0.75f * (level.getMaxLocalRawBrightness(BlockPos.containing(v.x, v.y + 0.1, v.z)) / 15f);
				for (int ox = -1; ox <= 0; ox++) {
					for (int oz = -1; oz <= 0; oz++) {
						layer.cells.add(key(v.ix + ox, v.iz + oz));
					}
				}
				if (v.burn > 0.5f && v.cover > 0.5f) {
					BURNING.add(v);
				}
			}
		}
	}

	/** Only the expiries changed (a puddle was sprayed again at full size): push them out without rebuilding. */
	private static void patchExpiry() {
		if (LAYERS.isEmpty()) {
			return;
		}
		Map<Long, Layer> byHeight = new HashMap<>();
		for (Layer l : LAYERS) {
			byHeight.put(Math.round(l.y * 16.0), l);
		}
		for (Seen s : PUDDLES) {
			IronManOilPayload.Puddle p = s.p();
			Layer layer = byHeight.get(Math.round(p.centre().y * 16.0));
			if (layer == null) {
				continue;
			}
			double reach = p.radius() * 1.11;
			int ix0 = Mth.floor((p.centre().x - reach) / G), ix1 = Mth.ceil((p.centre().x + reach) / G);
			int iz0 = Mth.floor((p.centre().z - reach) / G), iz1 = Mth.ceil((p.centre().z + reach) / G);
			for (int ix = ix0; ix <= ix1; ix++) {
				for (int iz = iz0; iz <= iz1; iz++) {
					Vert v = layer.verts.get(key(ix, iz));
					if (v != null && v.expires < s.expires()) {
						double dx = v.x - p.centre().x, dz = v.z - p.centre().z;
						if (dx * dx + dz * dz <= reach * reach) {
							v.expires = s.expires();
						}
					}
				}
			}
		}
	}

	/**
	 * Is there floor right at this layer's height under the grid point, with nothing solid on top of it? All four blocks touching
	 * the point must agree, so the oil stops at a ledge or a step instead of hanging over it.
	 */
	private static boolean supported(ClientLevel level, Layer layer, Vert v) {
		for (int ox = -1; ox <= 1; ox += 2) {
			for (int oz = -1; oz <= 1; oz += 2) {
				int bx = Mth.floor(v.x + ox * 0.01);
				int bz = Mth.floor(v.z + oz * 0.01);
				long k = key(bx, bz);
				byte c = layer.support.getOrDefault(k, (byte) -1);
				if (c < 0) {
					c = column(level, bx, bz, layer.y) ? (byte) 1 : (byte) 0;
					layer.support.put(k, c);
				}
				if (c == 0) {
					return false;
				}
			}
		}
		return true;
	}

	private static boolean column(ClientLevel level, int bx, int bz, double y) {
		BlockPos below = BlockPos.containing(bx + 0.5, y - 0.02, bz + 0.5);
		BlockState floor = level.getBlockState(below);
		VoxelShape shape = floor.getCollisionShape(level, below);
		if (shape.isEmpty() || Math.abs(below.getY() + shape.max(net.minecraft.core.Direction.Axis.Y) - y) > 0.07) {
			return false;
		}
		BlockPos above = BlockPos.containing(bx + 0.5, y + 0.02, bz + 0.5);
		if (above.equals(below)) {
			return true;
		}
		VoxelShape top = level.getBlockState(above).getCollisionShape(level, above);
		return top.isEmpty() || above.getY() + top.min(net.minecraft.core.Direction.Axis.Y) > y + 0.05;
	}

	// ---------------------------------------------------------------- render

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		boolean oil = !LAYERS.isEmpty();
		boolean anySpray = false;
		for (Player pl : level.players()) {
			if (spraying(pl) != null) {
				anySpray = true;
				break;
			}
		}
		if (!oil && !anySpray) {
			return;
		}
		MultiBufferSource buffers = ctx.consumers();
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		long tick = level.getGameTime();
		float now = tick + pt;
		Camera camera = ctx.camera();
		Vec3 cam = camera.getPosition();
		PoseStack pose = ctx.matrixStack();
		pose.pushPose();
		pose.translate(-cam.x, -cam.y, -cam.z);
		Matrix4f m = pose.last().pose();
		VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
		if (oil) {
			frameId++;
			Shade sh = new Shade(level, cam, pt, now);
			boolean anyFire = false;
			for (Layer layer : LAYERS) {
				float y = (float) (layer.y + LIFT);
				for (long c : layer.cells) {
					int ix = (int) (c >> 32);
					int iz = (int) c;
					Vert v00 = shade(layer, ix, iz, sh);
					Vert v10 = shade(layer, ix + 1, iz, sh);
					Vert v11 = shade(layer, ix + 1, iz + 1, sh);
					Vert v01 = shade(layer, ix, iz + 1, sh);
					if (alpha(v00) + alpha(v10) + alpha(v11) + alpha(v01) == 0) {
						continue;
					}
					double ddx = ix * G - cam.x, ddz = iz * G - cam.z;
					if (ddx * ddx + ddz * ddz > DRAW_RANGE * DRAW_RANGE) {
						continue;
					}
					corner(vc, m, ix, iz, y, v00);
					corner(vc, m, ix, iz + 1, y, v01);
					corner(vc, m, ix + 1, iz + 1, y, v11);
					corner(vc, m, ix + 1, iz, y, v10);
					anyFire |= fire(v00) + fire(v10) + fire(v11) + fire(v01) > 0;
				}
			}
			if (anyFire) {
				VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
				for (Layer layer : LAYERS) {
					float y = (float) (layer.y + LIFT + 0.004);
					for (long c : layer.cells) {
						int ix = (int) (c >> 32);
						int iz = (int) c;
						Vert v00 = layer.verts.get(key(ix, iz));
						Vert v10 = layer.verts.get(key(ix + 1, iz));
						Vert v11 = layer.verts.get(key(ix + 1, iz + 1));
						Vert v01 = layer.verts.get(key(ix, iz + 1));
						if (fire(v00) + fire(v10) + fire(v11) + fire(v01) == 0) {
							continue;
						}
						fireCorner(glow, m, ix, iz, y, v00);
						fireCorner(glow, m, ix, iz + 1, y, v01);
						fireCorner(glow, m, ix + 1, iz + 1, y, v11);
						fireCorner(glow, m, ix + 1, iz, y, v10);
					}
				}
				vc = buffers.getBuffer(RenderType.debugQuads());
			}
		}
		if (anySpray) {
			for (Player pl : level.players()) {
				IronManAbilityPose.Play play = spraying(pl);
				if (play != null && !pl.isInvisible() && pl.distanceToSqr(cam) <= 64.0 * 64.0) {
					stream(vc, m, level, camera, pl, play, pt, now);
				}
			}
		}
		pose.popPose();
	}

	private static int alpha(Vert v) {
		return v == null ? 0 : v.a;
	}

	private static int fire(Vert v) {
		return v == null ? 0 : v.fireA;
	}

	private static void corner(VertexConsumer vc, Matrix4f m, int ix, int iz, float y, Vert v) {
		if (v == null) {
			vc.addVertex(m, ix * G, y, iz * G).setColor(12, 9, 7, 0);
		} else {
			vc.addVertex(m, v.x, y, v.z).setColor(v.r, v.g, v.b, v.a);
		}
	}

	private static void fireCorner(VertexConsumer vc, Matrix4f m, int ix, int iz, float y, Vert v) {
		if (v == null) {
			vc.addVertex(m, ix * G, y, iz * G).setColor(255, 120, 30, 0);
		} else {
			vc.addVertex(m, v.x, y, v.z).setColor(255, v.fireG, 30, v.fireA);
		}
	}

	/** Per-frame lighting inputs: the camera, the sun / moon direction and strength, the sky colour, the time. */
	private record Shade(Vec3 cam, double sx, double sy, double sz, float sun, float skyR, float skyG, float skyB, long tick, float now) {
		Shade(ClientLevel level, Vec3 cam, float pt, float now) {
			this(cam, level, level.getSunAngle(pt), level.getSkyColor(cam, pt), now);
		}

		private Shade(Vec3 cam, ClientLevel level, float a, Vec3 sky, float now) {
			// the sun's direction as the sky renderer places it; at night the moon, weaker
			this(cam, Math.cos(a) >= 0 ? -Math.sin(a) : Math.sin(a), Math.abs(Math.cos(a)), 0.0, Math.cos(a) >= 0 ? 1f : 0.25f,
					(float) sky.x, (float) sky.y, (float) sky.z, level.getGameTime(), now);
		}
	}

	/** The grid point (or null), coloured for this frame. */
	private static Vert shade(Layer layer, int ix, int iz, Shade sh) {
		Vert v = layer.verts.get(key(ix, iz));
		if (v == null || v.frame == frameId) {
			return v;
		}
		v.frame = frameId;
		float fade = v.cover <= 0f ? 0f : Mth.clamp((v.expires - sh.now()) / 20f, 0f, 1f);
		if (fade <= 0f) {
			v.a = 0;
			v.fireA = 0;
			return v;
		}
		// the view: from the oil to the eye (the surface normal is straight up)
		double vx = sh.cam().x - v.x, vy = sh.cam().y - v.y, vz = sh.cam().z - v.z;
		double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
		if (len < 1.0e-4) {
			len = 1.0e-4;
		}
		vx /= len;
		vy /= len;
		vz /= len;
		float cos = (float) Mth.clamp(vy, 0.0, 1.0);
		float burn = v.burn;
		float t = v.thick;
		// base: near black and glossy inside, thinner / browner at the rim; burning oil scorched redder
		float br = Mth.lerp(t, 44f, 10f), bg = Mth.lerp(t, 32f, 8f), bb = Mth.lerp(t, 22f, 7f);
		br = Mth.lerp(burn, br, Mth.lerp(t, 58f, 30f));
		bg = Mth.lerp(burn, bg, Mth.lerp(t, 20f, 11f));
		bb = Mth.lerp(burn, bb, Mth.lerp(t, 8f, 5f));
		// thin-film iridescence: a faint, smooth rainbow whose hue drifts with place, view angle and time -- strongest where the
		// film is thin (the edges), never bright
		float hue = (v.n1 * 2.1f + (1f - cos) * 1.5f + sh.now() * 0.0025f + v.n2 * 0.5f) % 1f;
		int film = Mth.hsvToRgb(hue < 0 ? hue + 1f : hue, 0.5f, 1f);
		float fs = v.light * (0.05f + 0.11f * (1f - t)) * (0.5f + 0.5f * v.n2) * (1f - 0.75f * burn);
		// the sky mirrored at grazing angles (Fresnel) and a small sun / moon highlight
		float fres = (float) Math.pow(1f - cos, 5) * 0.5f * v.light;
		double rx = -vx, ry = vy, rz = -vz;
		double dot = Math.max(0.0, rx * sh.sx() + ry * sh.sy() + rz * sh.sz());
		// a tight glint (the sun's own reflection, only where the mirror angle lines up) over a faint broad gloss
		float spec = (float) (Math.pow(dot, 600) * 0.8 + Math.pow(dot, 24) * 0.05) * sh.sun() * v.light * (1f - 0.6f * burn);
		float r = br + ((film >> 16) & 0xFF) * fs + sh.skyR() * 255f * fres + 255f * spec;
		float g = bg + ((film >> 8) & 0xFF) * fs + sh.skyG() * 255f * fres + 245f * spec;
		float b = bb + (film & 0xFF) * fs + sh.skyB() * 255f * fres + 230f * spec;
		v.r = Math.min(255, (int) r);
		v.g = Math.min(255, (int) g);
		v.b = Math.min(255, (int) b);
		v.a = (int) (255f * v.cover * (0.8f + 0.15f * t) * fade);
		if (burn > 0.02f) {
			float fl = 0.6f + 0.4f * Mth.sin(sh.now() * 0.7f + v.n1 * 23f) * Mth.sin(sh.now() * 0.33f + v.n2 * 17f);
			v.fireA = (int) (255f * burn * v.cover * fade * (0.3f + 0.22f * fl));
			v.fireG = (int) (110f + 60f * fl);
		} else {
			v.fireA = 0;
		}
		return v;
	}

	// ---------------------------------------------------------------- the spray stream

	/** The pose {@code pl} is spraying oil with right now, or null. */
	private static IronManAbilityPose.Play spraying(Player pl) {
		IronManAbilityPose.Play play = IronManAbilityPose.current(pl);
		return play != null && play.anim() == IronManAbilityFx.MK3_OIL_SLICK ? play : null;
	}

	private static Vec3 bezier(Vec3 a, Vec3 c, Vec3 b, double k) {
		double u = 1.0 - k;
		return a.scale(u * u).add(c.scale(2 * u * k)).add(b.scale(k * k));
	}

	/**
	 * A thin dark stream from the palm nozzle (where the server's {@code EraOneMk34Access.palm} puts it) curving down to where the
	 * oil lands, droplets running along it and fanning out near the ground, and a splatter at the landing spot.
	 */
	private static void stream(VertexConsumer vc, Matrix4f m, ClientLevel level, Camera camera, Player pl, IronManAbilityPose.Play play,
			float pt, float now) {
		float t = IronManAbilityPose.age(play);
		float w = Mth.clamp(Math.min(t / 2f, (play.ticks() - t) / 2f), 0f, 1f);
		if (w <= 0f) {
			return;
		}
		Vec3 feet = pl.getPosition(pt);
		Vec3 look = pl.getViewVector(pt);
		float yRot = pl.getViewYRot(pt);
		double s = pl.getScale();
		Vec3 flat = Mk3OilSpray.flatLook(look, yRot);
		Vec3 right = new Vec3(-flat.z, 0, flat.x);
		Vec3 eye = feet.add(0, pl.getEyeHeight(), 0);
		Vec3 nozzle = eye.add(look.scale(0.6 * s)).add(right.scale(0.35 * s)).add(0, -0.35 * s - 0.25, 0);
		Vec3 land = Mk3OilSpray.landing(level, pl, feet, look, yRot, pl.getEyeHeight());
		Vec3 end = land != null ? land.add(0, 0.03, 0) : nozzle.add(flat.scale(Mk3OilSpray.AHEAD_MAX)).subtract(0, 2.0, 0);
		double dist = nozzle.distanceTo(end);
		Vec3 ctrl = nozzle.add(look.scale(dist * 0.45));
		Vec3 cam = camera.getPosition();
		int alpha = (int) (215 * w);
		// the stream: a camera-facing ribbon, thin at the nozzle and a little wider where it lands
		int segs = 16;
		Vec3 prev = nozzle;
		for (int i = 1; i <= segs; i++) {
			double k = (double) i / segs;
			Vec3 q = bezier(nozzle, ctrl, end, k);
			double w0 = 0.022 + 0.03 * (k - 1.0 / segs), w1 = 0.022 + 0.03 * k;
			ribbon(vc, m, prev, q, cam, w0, w1, 18, 13, 10, alpha, alpha);
			// a faint glossy line down the middle
			ribbon(vc, m, prev.add(0, 0.004, 0), q.add(0, 0.004, 0), cam, w0 * 0.3, w1 * 0.3, 92, 82, 70, (int) (alpha * 0.25f),
					(int) (alpha * 0.25f));
			prev = q;
		}
		// droplets running down it, spreading into a fan toward the ground
		Vector3f left = camera.getLeftVector();
		Vector3f up = camera.getUpVector();
		int seed = pl.getId() * 31;
		for (int j = 0; j < 22; j++) {
			float h1 = hash(seed + j, 7), h2 = hash(seed + j, 13), h3 = hash(seed + j, 29);
			double k = (j / 22.0 + now * 0.11 + h1 * 0.3) % 1.0;
			Vec3 q = bezier(nozzle, ctrl, end, k);
			double spread = 0.05 + 0.3 * k * k;
			q = q.add(right.scale((h2 - 0.5) * 2 * spread)).add(flat.scale((h3 - 0.5) * spread));
			float size = (float) (0.03 + 0.035 * k) * (0.7f + 0.6f * h1);
			int a = (int) (alpha * Math.min(1.0, Math.min(k * 6.0, (1.0 - k) * 8.0 + 0.3)));
			dot(vc, m, q, left, up, size, 16, 12, 9, a);
		}
		// the splatter where it lands: drops hopping up off the pool
		if (land != null) {
			for (int j = 0; j < 8; j++) {
				float h1 = hash(seed + j, 41), h2 = hash(seed + j, 53);
				double ang = h1 * Math.PI * 2;
				double ph = (now * 0.18 + h2) % 1.0;
				double rad = 0.15 + 0.45 * ph;
				Vec3 q = land.add(Math.cos(ang) * rad, 0.04 + Math.sin(ph * Math.PI) * (0.12 + 0.1 * h2), Math.sin(ang) * rad);
				dot(vc, m, q, left, up, 0.035f, 16, 12, 9, (int) (alpha * (1.0 - ph)));
			}
		}
	}

	private static void ribbon(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 cam, double wa, double wb, int r, int g, int bl, int aa,
			int ab) {
		Vec3 dir = b.subtract(a);
		Vec3 toCam = cam.subtract(a.add(b).scale(0.5));
		Vec3 side = dir.cross(toCam);
		if (side.lengthSqr() < 1.0e-10) {
			return;
		}
		side = side.normalize();
		Vec3 a0 = a.add(side.scale(wa)), a1 = a.subtract(side.scale(wa));
		Vec3 b0 = b.add(side.scale(wb)), b1 = b.subtract(side.scale(wb));
		vc.addVertex(m, (float) a0.x, (float) a0.y, (float) a0.z).setColor(r, g, bl, aa);
		vc.addVertex(m, (float) a1.x, (float) a1.y, (float) a1.z).setColor(r, g, bl, aa);
		vc.addVertex(m, (float) b1.x, (float) b1.y, (float) b1.z).setColor(r, g, bl, ab);
		vc.addVertex(m, (float) b0.x, (float) b0.y, (float) b0.z).setColor(r, g, bl, ab);
	}

	/** A small camera-facing droplet (a diamond-cornered square). */
	private static void dot(VertexConsumer vc, Matrix4f m, Vec3 c, Vector3f left, Vector3f up, float size, int r, int g, int b, int a) {
		if (a <= 0) {
			return;
		}
		float lx = left.x() * size, ly = left.y() * size, lz = left.z() * size;
		float ux = up.x() * size, uy = up.y() * size, uz = up.z() * size;
		float x = (float) c.x, y = (float) c.y, z = (float) c.z;
		vc.addVertex(m, x + lx, y + ly, z + lz).setColor(r, g, b, a);
		vc.addVertex(m, x + ux, y + uy, z + uz).setColor(r, g, b, a);
		vc.addVertex(m, x - lx, y - ly, z - lz).setColor(r, g, b, a);
		vc.addVertex(m, x - ux, y - uy, z - uz).setColor(r, g, b, a);
	}

	// ---------------------------------------------------------------- noise

	private static float hash(int x, int z) {
		int h = x * 374761393 + z * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		return ((h ^ (h >>> 16)) & 0xFFFFFF) / (float) 0xFFFFFF;
	}

	private static float smooth(float t) {
		t = Mth.clamp(t, 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	/** Smooth value noise in 0..1. */
	private static float noise(double x, double z) {
		int x0 = Mth.floor(x), z0 = Mth.floor(z);
		float fx = smooth((float) (x - x0)), fz = smooth((float) (z - z0));
		float a = Mth.lerp(fx, hash(x0, z0), hash(x0 + 1, z0));
		float b = Mth.lerp(fx, hash(x0, z0 + 1), hash(x0 + 1, z0 + 1));
		return Mth.lerp(fz, a, b);
	}
}
