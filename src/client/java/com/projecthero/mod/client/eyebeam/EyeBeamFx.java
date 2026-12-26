package com.projecthero.mod.client.eyebeam;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.5 (user: "change how heat vision in the mod looks, like laser vision in general, i want it to look better in third
 * person and in first person"), v0.18.11 (user: "make every laser vision look as good as the kryptonian laser vision please"): the
 * one look every eye beam shares, heroes, aliens, mobs and bosses. Each renderer still decides <i>when</i> its beam is live and where
 * it lands; it hands the beam here every frame ({@link #twin}, {@link #brow}, {@link #from}, {@link #path}, or the server-sent
 * {@link #twinAt} / {@link #sent}) with its own {@link Style}, and this class draws everything in one pass at the end of
 * {@code AFTER_ENTITIES} ({@link #init} registers last).
 *
 * <p>A style with a {@link Look} is a <b>solid</b> beam ({@link Frame#solid}): a wide solid white centre with a thin bright edge and
 * a big soft glow in its own colour, dead steady while held; it swells up in place and fades out in place. Where it lands it glows
 * white-hot, throws sparks and melts a scorch that cools. Every eye beam is one; {@link #HEAT}'s numbers are the pattern.
 *
 * <p><b>Third person.</b> The beams leave the drawn eyes whatever the pose: the player model's head matrix is captured as it is drawn
 * ({@code EyeBeamHeadCaptureMixin}); a head-pivot estimate stands in when the model was not drawn this frame. <b>First person.</b>
 * Pinned to the screen: in from past the side edges (the brow beam from past the top edge) to the crosshair.
 *
 * <p>A style without a {@link Look} is the older layered beam ({@link Frame#layered}: haze, glow, core, white-hot centre, pulses). Only
 * beams that do <i>not</i> come from the eyes use it (Doctor Doom, Doom's Armour, the Kree), through {@link #twinFrom}.
 *
 * <p>Beam clashes are unchanged: callers still skip beams {@code BeamClashClient.hides(...)}.
 */
public final class EyeBeamFx {
	/**
	 * A beam's colours from the outer haze in to the white-hot centre, its half-widths in blocks ({@code glowW}, {@code coreW}) and how
	 * long it swells up and fades out. {@code spark} / {@code ember} are the layered beam's particles; {@code look}: a solid beam.
	 */
	public record Style(int haze, int glow, int core, int hot, float glowW, float coreW, ParticleOptions spark, ParticleOptions ember, float rampTicks,
			float fadeTicks, Look look) {
		public Style(int haze, int glow, int core, int hot, float glowW, float coreW, ParticleOptions spark, ParticleOptions ember, float rampTicks,
				float fadeTicks) {
			this(haze, glow, core, hot, glowW, coreW, spark, ember, rampTicks, fadeTicks, null);
		}

		/** A solid beam of Heat Vision's shape and timing in another colour. */
		public static Style solid(int glow, Look look) {
			return new Style(glow, glow, mix(glow, 0xFFFFFF, 0.12f), 0xFFFFFF, 0.115f, 0.017f, look.flame(), look.drip(), 5f, 5f, look);
		}

		/** The same beam with other timing (a one-shot swells and fades faster). */
		public Style timed(float ramp, float fade) {
			return new Style(haze, glow, core, hot, glowW, coreW, spark, ember, ramp, fade, look);
		}

		public boolean solid() {
			return look != null;
		}
	}

	/**
	 * What makes a solid beam its own. {@code stops}: across its centre, {share of the centre's half-width, colour, alpha}.
	 * {@code hitGlow} / {@code hitMid}: the light round the hit point. {@code scorch} / {@code molten} / {@code melt}: the mark it leaves,
	 * from the burnt rim to the hottest middle. Then what flies off the hit: {@code flame} (often), {@code lick} (always), {@code spark},
	 * {@code drip}, and {@code smoke} or none.
	 */
	public record Look(float[][] stops, int hitGlow, int hitMid, int scorch, int molten, int melt, ParticleOptions flame, ParticleOptions lick,
			ParticleOptions spark, ParticleOptions drip, boolean smoke) {
		/** Solid white, then a thin bright edge of {@code glow}, as Heat Vision's red one. */
		public static Look of(int glow, int hitMid, int scorch, int molten, int melt, ParticleOptions flame, ParticleOptions lick, ParticleOptions drip,
				boolean smoke) {
			float[][] stops = { { 0f, 0xFFFFFF, 1f }, { 0.74f, 0xFFFFFF, 1f }, { 1f, mix(glow, 0xFFFFFF, 0.72f), 0.95f },
					{ 1.28f, mix(glow, 0xFFFFFF, 0.24f), 0.72f }, { 1.6f, mix(glow, 0xFFFFFF, 0.05f), 0.4f }, { 2.3f, glow, 0f } };
			return new Look(stops, glow, hitMid, scorch, molten, melt, flame, lick, ParticleTypes.ELECTRIC_SPARK, drip, smoke);
		}

		/** A beam of coloured light: the scorch and sparks in its own colour. */
		public static Look light(int glow, ParticleOptions drip) {
			return of(glow, mix(glow, 0xFFFFFF, 0.45f), 0x0C0A08, mix(glow, 0x000000, 0.12f), mix(glow, 0xFFFFFF, 0.55f), dust(glow, 0.8f), dust(glow, 0.55f), drip, true);
		}
	}

	private static ParticleOptions dust(int rgb, float size) {
		return new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), size);
	}

	/** {@code a} blended {@code t} of the way to {@code b}. */
	private static int mix(int a, int b, float t) {
		int out = 0;
		for (int sh = 0; sh <= 16; sh += 8) {
			out |= Math.round(Mth.lerp(t, a >> sh & 255, b >> sh & 255)) << sh;
		}
		return out;
	}

	/**
	 * Heat Vision (the Kryptonian). v0.18.11 (user: "make the heat vision in my mod look like that", from a showcase video): the first
	 * solid beam, and the pattern for all the others.
	 */
	public static final Style HEAT = new Style(0xFF2C24, 0xFF2C24, 0xFF3A2E, 0xFFFFFF, 0.115f, 0.017f, ParticleTypes.FLAME, ParticleTypes.LAVA,
			5f, 5f, new Look(new float[][] { { 0f, 0xFFFFFF, 1f }, { 0.74f, 0xFFFFFF, 1f }, { 1f, 0xFFC4BC, 0.95f }, { 1.28f, 0xFF6258, 0.72f },
					{ 1.6f, 0xFF3A30, 0.4f }, { 2.3f, 0xFF2C24, 0f } }, 0xFF2C1C, 0xFF7A28, 0x120603, 0xFF3A08, 0xFFB43C, ParticleTypes.FLAME,
					ParticleTypes.SMALL_FLAME, ParticleTypes.ELECTRIC_SPARK, ParticleTypes.LAVA, true));
	/** Laser Vision (and the Laser Vision boss): a purer, redder laser. */
	public static final Style LASER = Style.solid(0xFF1410, Look.of(0xFF1410, 0xFF6838, 0x120404, 0xFF2606, 0xFF9A3C, ParticleTypes.SMALL_FLAME,
			dust(0xFF3020, 0.7f), ParticleTypes.LAVA, true));
	/** Laser Vision's one-shots (Piercing Blast, Recoil Blast, Ignite, Sweeping Arc): there at once. */
	public static final Style LASER_SHOT = LASER.timed(1f, 3f);
	/** The Sentry's Solar Gaze, warming up. */
	public static final Style SOLAR = Style.solid(0xFFB020, Look.of(0xFFB020, 0xFFE27A, 0x140B03, 0xFF9A14, 0xFFF0A0, ParticleTypes.WAX_ON,
			ParticleTypes.SMALL_FLAME, ParticleTypes.LAVA, true));
	/** The Solar Gaze once it runs hot. */
	public static final Style SOLAR_HOT = Style.solid(0xFF7A10, Look.of(0xFF7A10, 0xFFC050, 0x140803, 0xFF6A08, 0xFFD870, ParticleTypes.FLAME,
			ParticleTypes.WAX_ON, ParticleTypes.LAVA, true));
	/** Starfire's green starbolt eyes. */
	public static final Style STARFIRE = Style.solid(0x2CF52C, Look.of(0x2CF52C, 0xA8FF88, 0x061004, 0x1ED820, 0xC8FFA0, dust(0x4CFF44, 0.9f),
			dust(0x9CFF8C, 0.6f), ParticleTypes.GLOW, true));
	/** Vision's Mind Stone: gold-yellow. */
	public static final Style MIND = Style.solid(0xFFC61E, Look.of(0xFFC61E, 0xFFEE98, 0x120C03, 0xFFB01A, 0xFFF4B0, ParticleTypes.WAX_ON,
			dust(0xFFD84A, 0.6f), ParticleTypes.END_ROD, true));
	/** Doomsday's heat vision: deeper, angrier red. */
	public static final Style DOOMSDAY = Style.solid(0xEE1206, Look.of(0xEE1206, 0xFF6A20, 0x100302, 0xF02C04, 0xFFA030, ParticleTypes.FLAME,
			ParticleTypes.SMALL_FLAME, ParticleTypes.LAVA, true));
	/** The Ares Colossus's eye crystal. */
	public static final Style ARES = Style.solid(0xFF2616, Look.of(0xFF2616, 0xFF8048, 0x120503, 0xFF3408, 0xFFB050, ParticleTypes.FLAME,
			dust(0xFF4A30, 1.2f), ParticleTypes.LAVA, true));
	/** Master Mold's Purge Beam: magenta. */
	public static final Style PURGE = Style.solid(0xE82CC4, Look.light(0xE82CC4, ParticleTypes.END_ROD));
	/** Darkseid's Omega Beams: blood red. */
	public static final Style OMEGA = Style.solid(0xE40A00, Look.of(0xE40A00, 0xFF5A20, 0x100202, 0xE82000, 0xFF8A30, ParticleTypes.FLAME,
			dust(0xFF1408, 1.2f), ParticleTypes.LAVA, true));
	/** Galactus: the Power Cosmic. */
	public static final Style COSMIC = Style.solid(0xA43CFF, Look.light(0xA43CFF, ParticleTypes.END_ROD));
	/** Eye Guy's Freeze Beam: it frosts what it hits instead of burning it. */
	public static final Style ICE = Style.solid(0x58C8FF, Look.of(0x58C8FF, 0xD0F4FF, 0xBFE6FF, 0x8CD8FF, 0xF4FCFF, ParticleTypes.SNOWFLAKE,
			dust(0xBFEFFF, 0.6f), ParticleTypes.SNOWFLAKE, false));

	private static final Map<Integer, Style> COLOURED = new HashMap<>();

	/** A solid beam of plain coloured light ({@code rgb}: a fixed colour of the caller's, the styles are kept). */
	public static Style coloured(int rgb) {
		return COLOURED.computeIfAbsent(rgb & 0xFFFFFF, c -> Style.solid(c, Look.light(c, ParticleTypes.GLOW)));
	}

	/** Where a beam lands: the point, the block face it burns ({@code null} for a creature or open air). */
	public record Hit(Vec3 pos, Direction face, boolean entity) {
		public static Hit at(Vec3 pos) {
			return new Hit(pos, null, false);
		}
	}

	private static final int TWIN = 0, BROW = 1, RAW = 2, POINTS = 3, PATH = 4;

	/**
	 * One beam this frame. {@code owner}: who fires it (its first-person view, a clash or his leaving end it), {@code null} for a
	 * server-sent one. {@code from}: where it leaves ({@code RAW}, {@code POINTS}) or its whole course ({@code PATH}). {@code screen}:
	 * where a {@code POINTS} beam comes in from in the owner's own first-person view.
	 */
	private record Req(int mode, long key, Entity owner, Style style, Vec3 dir, Hit hit, float width, float alpha, boolean halo, Vec3[] from,
			double[][] screen) {
	}

	private static final class State {
		float start;
		float lastSeen;
		long frame;
		Req last;
		long sparkTick = -1;
		long decalTick = -1;
	}

	private record Head(Matrix4f m, Vec3 cam, long frame) {
	}

	private static final class Decal {
		final Vec3 pos;
		final Direction face;
		final Style style;
		float born;
		final float size;

		Decal(Vec3 pos, Direction face, Style style, float born, float size) {
			this.pos = pos;
			this.face = face;
			this.style = style;
			this.born = born;
			this.size = size;
		}
	}

	private static final List<Req> REQS = new ArrayList<>();
	private static final Map<Long, State> STATES = new HashMap<>();
	private static final Map<Integer, Head> HEADS = new HashMap<>();
	private static final List<Decal> DECALS = new ArrayList<>();
	private static final Set<Long> SPARKED = new HashSet<>();
	private static final int MAX_DECALS = 96;
	private static final float DECAL_LIFE = 80f;
	private static final int MAX_PARTICLES_PER_TICK = 18;
	private static final float GROW_TICKS = 2f;
	/** First person: the beams start this far (blocks) in front of the camera, pinned to the screen. */
	private static final double FP_EYE_FORWARD = 0.12;
	private static long frameNo;
	private static long particleTick = -1;
	private static int particlesThisTick;
	private static final RandomSource RNG = RandomSource.create();

	/** Player id -> the last frame a beam of theirs from the head (not Heat Vision, which has its own pose) was live. */
	private static final Map<Integer, Long> FIRING = new HashMap<>();
	/** The last frame your own held beam was live in first person, and how far it has lowered your hand (last tick, this tick). */
	private static long handsFrame = -10;
	private static float handsWas, handsNow;

	// the layers collected this frame (camera-relative points), drawn glow -> add
	private static final List<Quad> GLOW_Q = new ArrayList<>();
	private static final List<Quad> ADD_Q = new ArrayList<>();
	/** The solid beams' white centres and red edges: over every glow, so one beam's glow never tints the other's centre. */
	private static final List<Quad> CORE_Q = new ArrayList<>();
	/** The solid beams' glows. Drawn with {@link #CORE_Q} after the water, which would otherwise paint over a beam in front of it. */
	private static final List<Quad> HALO_Q = new ArrayList<>();
	/** Some of this frame's solid beams reach into water: they are drawn before it too, so that part shows through the surface. */
	private static boolean solidInWater;

	/** One quad, camera-relative: four points and their ARGB colours. */
	private static final class Quad {
		final float[] xyz = new float[12];
		final int[] argb = new int[4];
	}

	private EyeBeamFx() {
	}

	/** Call once, after every renderer that hands beams in has registered its own {@code AFTER_ENTITIES} listener. */
	public static void init() {
		WorldRenderEvents.START.register(ctx -> frameNo++);
		WorldRenderEvents.AFTER_ENTITIES.register(EyeBeamFx::render);
		WorldRenderEvents.AFTER_TRANSLUCENT.register(EyeBeamFx::renderSolid);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			handsWas = handsNow;
			handsNow = Mth.clamp(handsNow + (frameNo - handsFrame <= 1 ? 1f : -1f) / HANDS_TICKS, 0f, 1f);
		});
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(EyeBeamFx::clear));
	}

	public static void clear() {
		REQS.clear();
		STATES.clear();
		HEADS.clear();
		DECALS.clear();
		SPARKED.clear();
		GLOW_Q.clear();
		ADD_Q.clear();
		CORE_Q.clear();
		HALO_Q.clear();
		FIRING.clear();
		solidInWater = false;
		handsFrame = -10;
		handsWas = handsNow = 0f;
	}

	// ================================================================ the API the beam renderers call every frame

	/** Twin beams from {@code shooter}'s eyes, along {@code dir}, landing at {@code hit}. {@code channel} tells a player's beams apart. */
	public static void twin(Player shooter, int channel, Style style, Vec3 dir, Hit hit, float width, float alpha) {
		twin(shooter, channel, style, dir, hit, width, alpha, false);
	}

	/** As {@link #twin(Player, int, Style, Vec3, Hit, float, float)}; {@code halo} adds a wide white-hot centre between the eyes. */
	public static void twin(Player shooter, int channel, Style style, Vec3 dir, Hit hit, float width, float alpha, boolean halo) {
		REQS.add(new Req(TWIN, key(shooter.getId(), channel), shooter, style, dir, hit, width, alpha, halo, null, null));
	}

	/** One beam from the middle of {@code shooter}'s brow (Vision's Mind Stone). */
	public static void brow(Player shooter, int channel, Style style, Vec3 dir, Hit hit, float width, float alpha) {
		REQS.add(new Req(BROW, key(shooter.getId(), channel), shooter, style, dir, hit, width, alpha, false, null, null));
	}

	/** Twin beams with nobody to follow (server-sent beams, bosses): from either side of {@code start} to {@code end}. */
	public static void twinAt(Vec3 start, Vec3 end, Style style, float width, float alpha) {
		Vec3 d = end.subtract(start);
		if (d.lengthSqr() < 1.0e-6) {
			return;
		}
		Vec3 dir = d.normalize();
		Vec3 right = rightOf(dir);
		Vec3 a = start.add(dir.scale(0.25)).add(right.scale(0.088));
		Vec3 b = start.add(dir.scale(0.25)).add(right.scale(-0.088));
		twinFrom(start, a, b, faceAt(end, dir), style, width, alpha);
	}

	/** Where first-person beams come in from: screen points (-1..1 across and up) past the edges. */
	public static final double[][] SCREEN_SIDES = { { 1.3, -0.1365 }, { -1.3, -0.1365 } }, SCREEN_TOP = { { 0, 1.3 } }, SCREEN_BOTTOM = { { 0, -1.3 } };

	/**
	 * A beam from every point of {@code from} (world: a boss's own eyes, Eye Guy's eyes, a crystal) to {@code hit}, swelling up when it
	 * starts and fading out when it is no longer handed in. {@code keyedBy} + {@code channel} tell the beams apart; {@code owner} is the
	 * one firing. {@code screen}: where it comes in from in the owner's own first-person view ({@code null}: it has none).
	 */
	public static void from(Entity keyedBy, int channel, Entity owner, Style style, Vec3[] from, double[][] screen, Hit hit, float width, float alpha) {
		Vec3 d = hit.pos().subtract(from[0]);
		if (d.lengthSqr() > 1.0e-6) {
			REQS.add(new Req(POINTS, key(keyedBy.getId(), channel) | 1L << 60, owner, style, d.normalize(), hit, width, alpha, false, from, screen));
		}
	}

	/**
	 * A server-sent beam ({@code id}: the same for as long as it burns): twin beams {@code spread} blocks either side of {@code start}
	 * (0 = one beam), swelling and fading like any other. {@code halo}: a wide one between them.
	 */
	public static void sent(int id, Vec3 start, Vec3 end, Style style, double spread, float width, float alpha, boolean halo) {
		Vec3 d = end.subtract(start);
		if (d.lengthSqr() < 1.0e-6) {
			return;
		}
		Vec3 dir = d.normalize(), c = start.add(dir.scale(Math.min(0.25, d.length() * 0.5))), side = rightOf(dir).scale(spread);
		Vec3[] from = spread <= 0 ? new Vec3[] { c } : new Vec3[] { c.add(side), c.subtract(side) };
		REQS.add(new Req(POINTS, 1L << 61 | id, null, style, dir, faceAt(end, dir), width, alpha, halo, from, null));
	}

	/** A bending beam along {@code course}, brightest at its head ({@code course[0]}) and running out at its tail. */
	public static void path(Style style, Vec3[] course, float width) {
		if (course.length > 1) {
			REQS.add(new Req(PATH, 0L, null, style, Vec3.ZERO, Hit.at(course[0]), width, 1f, false, course, null));
		}
	}

	/** 0..1, eased: how far your own held beam has lowered your first-person hand out of its way (Heat Vision has its own). */
	public static float hands(float partial) {
		float t = Mth.lerp(partial, handsWas, handsNow);
		return t * t * (3f - 2f * t);
	}

	private static final float HANDS_TICKS = 3f;

	/** The head leans into the beam a touch while it burns, as the Kryptonian's does. */
	public static void pose(Player p, HumanoidModel<?> m) {
		Long f = FIRING.get(p.getId());
		if (f != null && frameNo - f <= 1) {
			m.head.xRot -= 0.05f;
		}
	}

	/** Twin beams from two given eye points (a boss's own eye positions) to {@code hit}. {@code id} keys its sparks. */
	public static void twinFrom(Vec3 id, Vec3 eyeA, Vec3 eyeB, Hit hit, Style style, float width, float alpha) {
		Vec3 d = hit.pos().subtract(eyeA.add(eyeB).scale(0.5));
		if (d.lengthSqr() < 1.0e-6) {
			return;
		}
		long k = 0x7F00000000000000L ^ (Mth.floor(id.x * 2) * 73856093L) ^ (Mth.floor(id.y * 2) * 19349663L) ^ (Mth.floor(id.z * 2) * 83492791L);
		REQS.add(new Req(RAW, k, null, style, d.normalize(), hit, width, alpha, false, new Vec3[] { eyeA, eyeB }, null));
	}

	/** The ray every eye beam uses: first block (collider) within {@code range}, then optionally the first creature before it. */
	public static Hit ray(Level level, Entity shooter, Vec3 from, Vec3 dir, double range, boolean entities) {
		Vec3 to = from.add(dir.scale(range));
		BlockHitResult bhr = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
		boolean block = bhr.getType() != HitResult.Type.MISS;
		Vec3 end = block ? bhr.getLocation() : to;
		if (entities) {
			EntityHitResult ehr = ProjectileUtil.getEntityHitResult(shooter, from, end, new AABB(from, end).inflate(1.0),
					e -> e != shooter && e.isPickable() && e instanceof LivingEntity && !(e instanceof ArmorStand) && !e.isSpectator(),
					from.distanceToSqr(end));
			if (ehr != null) {
				// v0.17.7: the hit-box is where the creature is this tick, but it is drawn between ticks -- move the end with the
				// drawn body so the beam doesn't jitter on a moving target
				Entity e = ehr.getEntity();
				float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
				return new Hit(ehr.getLocation().add(e.getPosition(pt).subtract(e.position())), null, true);
			}
		}
		return new Hit(end, block ? bhr.getDirection() : null, false);
	}

	/** A block hit at {@code end} along {@code dir}, the face found by a tiny probe (server-sent beams carry no face). */
	public static Hit faceAt(Vec3 end, Vec3 dir) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return Hit.at(end);
		}
		BlockHitResult b = level.clip(new ClipContext(end.subtract(dir.scale(0.3)), end.add(dir.scale(0.3)), ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
		return b.getType() == HitResult.Type.MISS ? Hit.at(end) : new Hit(end, b.getDirection(), false);
	}

	/** Captures a player's head transform as the model is drawn ({@code EyeBeamHeadCaptureMixin}). */
	public static void captureHead(LivingEntity e, EntityModel<?> model, PoseStack pose) {
		if (!(e instanceof Player) || !(model instanceof HumanoidModel<?> hm) || !hm.head.visible) {
			return;
		}
		PoseStack ps = new PoseStack();
		ps.last().pose().set(pose.last().pose());
		hm.head.translateAndRotate(ps);
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		HEADS.put(e.getId(), new Head(new Matrix4f(ps.last().pose()), cam, frameNo));
	}

	private static long key(int id, int channel) {
		return ((long) id << 8) | (channel & 0xFF);
	}

	// ================================================================ the frame

	private static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		PoseStack poseStack = context.matrixStack();
		MultiBufferSource consumers = context.consumers();
		if (level == null || poseStack == null || consumers == null) {
			REQS.clear();
			return;
		}
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		float now = level.getGameTime() + partial;
		Camera camera = context.camera();
		Vec3 cam = camera.getPosition();
		if (level.getGameTime() != particleTick) {
			particleTick = level.getGameTime();
			particlesThisTick = 0;
			SPARKED.clear();
		}
		GLOW_Q.clear();
		ADD_Q.clear();
		CORE_Q.clear();
		HALO_Q.clear();
		solidInWater = false;
		Frame f = new Frame(mc, level, camera, cam, partial, now);
		// the view rotation lives in positionMatrix (the pose stack here is only the identity the quads are drawn with)
		f.screen(context.projectionMatrix(), new Matrix4f(context.positionMatrix()).mul(poseStack.last().pose()));

		for (Req r : REQS) {
			if (r.mode() == RAW) {
				f.draw(r, 1f, 0f);
				spawnAt(r.hit(), r.dir(), r.style(), r.width()); // at most once a tick per spot (SPARKED)
				if (r.hit().face() != null) {
					addDecal(r.hit(), r.style(), r.width());
				}
				continue;
			}
			if (r.mode() == PATH) {
				f.path(r);
				continue;
			}
			State st = STATES.get(r.key());
			if (r.mode() == POINTS && st != null && st.frame == frameNo) {
				continue; // handed in twice this frame (a shader pack's shadow pass draws the bosses too)
			}
			if (st == null) {
				st = new State();
				st.start = now;
				STATES.put(r.key(), st);
			} else if (st.frame != frameNo) {
				float since = now - st.lastSeen;
				if (since > r.style().fadeTicks() + 1f) {
					st.start = now; // a fresh beam: ramp and shoot out again
				} else if (since > 1.5f) {
					// re-fired while still fading: pick up from the fade's brightness instead of popping
					float s = 1f - Mth.clamp(since / r.style().fadeTicks(), 0f, 1f);
					st.start = now - s * r.style().rampTicks();
				}
			}
			st.lastSeen = now;
			st.frame = frameNo;
			st.last = r;
			float age = now - st.start;
			f.draw(r, Mth.clamp(age / Math.max(0.5f, r.style().rampTicks()), 0f, 1f), 0f);
			f.sparks(r, st);
		}
		REQS.clear();

		// beams that stopped: fade out in place over a few ticks
		for (Iterator<Map.Entry<Long, State>> it = STATES.entrySet().iterator(); it.hasNext();) {
			State st = it.next().getValue();
			if (st.frame == frameNo) {
				continue;
			}
			float t = (now - st.lastSeen) / st.last.style().fadeTicks();
			if (t >= 1f || t < 0f || gone(st.last, level)) {
				it.remove();
				continue;
			}
			f.draw(st.last, 1f, t);
		}

		// scorches cooling on the blocks
		DECALS.removeIf(d -> now - d.born > DECAL_LIFE || now < d.born - 40f);
		for (Decal d : DECALS) {
			f.decal(d);
		}
		if (CORE_Q.isEmpty() && GLOW_Q.isEmpty() && ADD_Q.isEmpty()) {
			return;
		}
		poseStack.pushPose();
		Matrix4f m = poseStack.last().pose();
		flush(consumers.getBuffer(EyeBeamRenderType.GLOW), m, GLOW_Q);
		if (solidInWater) {
			flush(consumers.getBuffer(EyeBeamRenderType.GLOW), m, HALO_Q);
			flush(consumers.getBuffer(EyeBeamRenderType.GLOW), m, CORE_Q);
		}
		flush(consumers.getBuffer(EyeBeamRenderType.ADD), m, ADD_Q);
		poseStack.popPose();
		if (HEADS.size() > 64) {
			HEADS.values().removeIf(h -> frameNo - h.frame > 200);
			FIRING.values().removeIf(h -> frameNo - h > 200);
		}
	}

	/** A stopped beam that must not fade out: its owner left or its beam is locked in a clash. */
	private static boolean gone(Req r, ClientLevel level) {
		Entity e = r.owner();
		if (e == null) {
			return com.projecthero.mod.client.beamclash.BeamClashClient.hidesFrom(r.from()[0]);
		}
		return e.isRemoved() || e.level() != level || com.projecthero.mod.client.beamclash.BeamClashClient.hides(e);
	}

	/** The solid beams, over the water and the particles (depth-tested: what stands in front still hides them). */
	private static void renderSolid(WorldRenderContext context) {
		if (CORE_Q.isEmpty() || context.consumers() == null || context.matrixStack() == null) {
			return;
		}
		Matrix4f m = context.matrixStack().last().pose();
		VertexConsumer vc = context.consumers().getBuffer(EyeBeamRenderType.GLOW);
		flush(vc, m, HALO_Q);
		flush(vc, m, CORE_Q);
		if (context.consumers() instanceof MultiBufferSource.BufferSource now) {
			now.endBatch(EyeBeamRenderType.GLOW); // before the hand clears the depth
		}
		HALO_Q.clear();
		CORE_Q.clear();
	}

	private static void flush(VertexConsumer vc, Matrix4f m, List<Quad> quads) {
		for (Quad q : quads) {
			for (int v = 0; v < 4; v++) {
				vc.addVertex(m, q.xyz[v * 3], q.xyz[v * 3 + 1], q.xyz[v * 3 + 2]).setColor(q.argb[v]);
			}
		}
	}

	/** One frame's drawing context: camera, partial tick, and the geometry helpers (camera-relative points). */
	private static final class Frame {
		final Minecraft mc;
		final ClientLevel level;
		final Vec3 cam;
		final float partial;
		final float now;
		final Vec3 camLeft;
		final Vec3 camUp;
		final Vec3 camLook;
		/** v0.17.7: screen (clip space) -> camera-relative world, this frame's projection x view, view bobbing and hurt tilt included. */
		Matrix4f unproject;

		Frame(Minecraft mc, ClientLevel level, Camera camera, Vec3 cam, float partial, float now) {
			this.mc = mc;
			this.level = level;
			this.cam = cam;
			this.partial = partial;
			this.now = now;
			Vector3f l = camera.getLeftVector();
			Vector3f u = camera.getUpVector();
			this.camLeft = new Vec3(l.x(), l.y(), l.z());
			this.camUp = new Vec3(u.x(), u.y(), u.z());
			Vector3f k = camera.getLookVector();
			this.camLook = new Vec3(k.x(), k.y(), k.z());
		}

		void screen(Matrix4f projection, Matrix4f view) {
			Matrix4f m = new Matrix4f(projection).mul(view);
			unproject = Math.abs(m.determinant()) > 1.0e-12f ? m.invert() : null;
		}

		/**
		 * v0.17.7 (user: "in first person when player is using laser vision the laser vision wobbles around"): the world point that
		 * draws at screen position ({@code ndcX}, {@code ndcY}) (-1..1, up positive), {@code fwd} blocks in front of the camera. Built
		 * from this frame's own projection, so view bobbing, the hurt tilt and the FOV changing (sprinting, slowness, flying) leave it
		 * fixed on screen. The old point, placed in the world 0.12 blocks ahead, was swung across the screen by all three.
		 */
		Vec3 onScreen(double ndcX, double ndcY, double fwd) {
			if (unproject == null) {
				return null;
			}
			Vector4f a = unproject.transform(new Vector4f((float) ndcX, (float) ndcY, -1f, 1f));
			Vector4f b = unproject.transform(new Vector4f((float) ndcX, (float) ndcY, 0.5f, 1f));
			if (Math.abs(a.w) < 1.0e-9f || Math.abs(b.w) < 1.0e-9f) {
				return null;
			}
			Vec3 na = new Vec3(a.x / a.w, a.y / a.w, a.z / a.w);
			Vec3 nb = new Vec3(b.x / b.w, b.y / b.w, b.z / b.w);
			Vec3 d = nb.subtract(na);
			double along = d.dot(camLook);
			if (Math.abs(along) < 1.0e-9) {
				return null;
			}
			double t = (fwd - na.dot(camLook)) / along;
			return cam.add(na.add(d.scale(t)));
		}

		/** One beam request at {@code strength} (ramp 0..1) and {@code fade} (0 while live, rising to 1 as it goes out). */
		void draw(Req r, float strength, float fade) {
			if (!r.style().solid()) {
				layered(r);
				return;
			}
			Entity e = r.owner();
			boolean own = e != null && e == mc.getCameraEntity();
			boolean fp = own && mc.options.getCameraType().isFirstPerson();
			boolean ownBack = own && !fp && !mc.options.getCameraType().isMirrored();
			Head head = null;
			Vec3[] eyes = r.from();
			if (eyes == null) {
				Player p = (Player) e;
				Head h = HEADS.get(p.getId());
				head = h != null && h.frame == frameNo && !fp ? h : null;
				eyes = eyeOrigins(p, head, r.mode() == BROW);
			}
			if (fade <= 0f && r.style() != HEAT && r.style().rampTicks() >= 3f && r.mode() <= BROW) {
				FIRING.put(e.getId(), frameNo);
				if (fp) {
					handsFrame = frameNo;
				}
			}
			solid(r, eyes, head, fp, ownBack, strength, fade);
		}

		/** The older layered look (beams that are not from the eyes): one beam from each of the two points. */
		private void layered(Req r) {
			float a = r.alpha();
			if (a <= 0.01f) {
				return;
			}
			float seed = (r.key() & 0xFF) * 0.37f + (r.key() >> 8 & 0xFFFF) * 0.11f;
			for (int i = 0; i < r.from().length; i++) {
				body(r.from()[i], r.hit().pos(), r.style(), r.width(), a, seed + i * 2.3f);
			}
			impact(r.hit().pos(), r.hit().face(), r.style(), r.width(), a);
		}

		// ------------------------------------------------------------ v0.18.11: the solid beam

		/** Across a solid beam's glow: {share of the glow's half-width, alpha}, falling away smoothly to nothing. */
		private static final float[][] GLOW_STOPS = { { 0f, 0.74f }, { 0.16f, 0.7f }, { 0.3f, 0.5f }, { 0.48f, 0.29f }, { 0.68f, 0.13f }, { 0.85f, 0.045f }, { 1f, 0f } };
		/**
		 * First person: where the beams cross the side edges of the screen, below the crosshair (share of the half-height), and how thick
		 * the white centre and the glow are there (half-heights). From there everything narrows in a straight line to the crosshair, the
		 * perspective of a beam leaving either eye.
		 */
		private static final double FP_SOLID_CORE = 0.088, FP_SOLID_GLOW = 0.66;
		/** First person: beams wider than this (Mind Stone Unleashed) are drawn no wider, or they would fill the screen. */
		private static final float FP_MAX_SIZE = 1.9f;

		/** Solid beams, one from each eye: swell up in place over the ramp, hold dead steady, fade in place. */
		void solid(Req r, Vec3[] eyes, Head head, boolean fp, boolean ownBack, float strength, float fade) {
			Style s = r.style();
			Vec3 end = r.hit().pos();
			float up = strength * strength * (3f - 2f * strength);
			float live = 1f - fade;
			float size = r.width() * (0.3f + 0.7f * up) * (0.6f + 0.4f * live);
			float coreA = r.alpha() * (0.3f + 0.7f * up) * live;
			float glowA = r.alpha() * (0.12f + 0.88f * up) * (float) Math.pow(live, 1.5);
			if (coreA <= 0.01f) {
				return;
			}
			solidInWater |= !level.getFluidState(net.minecraft.core.BlockPos.containing(end)).isEmpty()
					|| !level.getFluidState(net.minecraft.core.BlockPos.containing(eyes[0])).isEmpty();
			if (fp) {
				double[][] in = r.mode() == TWIN ? SCREEN_SIDES : r.mode() == BROW ? SCREEN_TOP : r.screen();
				if (in == null) {
					return;
				}
				for (double[] at : in) {
					fpSolid(at[0], at[1], end, s, Math.min(size, FP_MAX_SIZE), coreA, glowA);
				}
			} else {
				for (Vec3 eye : eyes) {
					tpSolid(eye, end, s, size, coreA, glowA);
				}
				if (r.halo()) {
					tpSolid(mid(eyes), end, s, size * 1.35f, coreA, glowA); // Maximum Output: a third, wider beam between the two
				}
				if (ownBack) {
					// your own beams from behind are end-on, hidden by your head: their light shows round it
					disc(GLOW_Q, mid(eyes), camLeft, camUp, 0.75f * (s == HEAT ? size : Math.min(size, 1.15f)), s.glow(), 0.75f * glowA); // a wide beam must not drown him in it
				}
				if (r.mode() != RAW) {
					eyeGlow(r.owner(), head, eyes, s, coreA, r.width());
				}
			}
			solidImpact(end, s, fp ? Math.min(size, FP_MAX_SIZE) : size, coreA, fp);
		}

		private static Vec3 mid(Vec3[] eyes) {
			Vec3 m = Vec3.ZERO;
			for (Vec3 e : eyes) {
				m = m.add(e.scale(1.0 / eyes.length));
			}
			return m;
		}

		/** A bending solid beam: full at its head, thinning and fading towards its tail. */
		void path(Req r) {
			Vec3[] at = r.from();
			Style s = r.style();
			int n = at.length;
			Vec3 prevSide = null;
			float pc = 0f, pg = 0f, pa = 0f;
			for (int i = 0; i < n; i++) {
				Vec3 along = at[Math.min(n - 1, i + 1)].subtract(at[Math.max(0, i - 1)]);
				Vec3 side = along.lengthSqr() < 1.0e-8 ? prevSide : sideOf(along.normalize(), at[i]);
				if (side == null) {
					side = camLeft;
				}
				if (prevSide != null && side.dot(prevSide) < 0) {
					side = side.scale(-1);
				}
				float k = 1f - i / (float) (n - 1);
				double dist = at[i].distanceTo(cam);
				float w = r.width() * (0.45f + 0.55f * k);
				float c = (float) Math.max(s.coreW() * w, 0.0015 * dist), g = (float) Math.max(s.glowW() * w, 0.006 * dist);
				float a = r.alpha() * Math.min(1f, k * 1.6f);
				if (i > 0) {
					band(at[i - 1], at[i], prevSide, side, pc, c, pg, g, pa, a, pa * pa, a * a, s);
				}
				prevSide = side;
				pc = c;
				pg = g;
				pa = a;
			}
			solidImpact(at[0], s, r.width() * 0.5f, r.alpha(), false);
		}

		/** First person: in from screen point ({@code sx}, {@code sy}) past the edge, pinned through this frame's projection so it never wobbles. */
		private void fpSolid(double sx, double sy, Vec3 end, Style s, float size, float coreA, float glowA) {
			double k = Math.max(Math.abs(sx), Math.abs(sy));
			Vec3 a = onScreen(sx, sy, FP_EYE_FORWARD);
			Vec3 up = onScreen(sx, sy + 1.0, FP_EYE_FORWARD);
			if (a == null || up == null) {
				return;
			}
			double unit = up.distanceTo(a) * k; // one half-screen height at the beam's start, in blocks
			Vec3 d = end.subtract(a);
			double len = d.length();
			if (len < 0.02) {
				return;
			}
			Vec3 dir = d.scale(1.0 / len);
			Vec3 side = sideOf(dir, a);
			double[] at = { 0.0, 0.1, 0.3, 0.8, 2.0, 5.0, 12.0, len };
			Vec3 prev = null;
			float pc = 0f, pg = 0f;
			double pd = -1.0;
			for (double raw : at) {
				double dk = Math.min(raw, len);
				if (dk <= pd + 1.0e-4) {
					continue;
				}
				Vec3 p = a.add(dir.scale(dk));
				// the same width all the way (perspective narrows it), but never thinner than a couple of pixels at the far end
				float c = size * (float) Math.max(FP_SOLID_CORE * unit, 0.0022 * dk);
				float g = size * (float) Math.max(FP_SOLID_GLOW * unit, 0.011 * dk);
				if (prev != null) {
					band(prev, p, side, side, pc, c, pg, g, coreA, coreA, glowA, glowA, s);
				}
				prev = p;
				pc = c;
				pg = g;
				pd = dk;
			}
		}

		/**
		 * Third person: a straight beam from one eye. It keeps at least a pixel or so of width far away, and slims down right next to the
		 * camera, where it is also eased off the camera's axis -- so beams coming at you flare out to the sides of the screen, as in
		 * the video, instead of being cut off by the near plane or flooding the view.
		 */
		private void tpSolid(Vec3 a, Vec3 end, Style s, float size, float coreA, float glowA) {
			Vec3 d = end.subtract(a);
			double len = d.length();
			if (len < 0.02) {
				return;
			}
			Vec3 dir = d.scale(1.0 / len);
			Vec3 side = sideOf(dir, a);
			double near = cam.subtract(a).dot(dir);
			Vec3 off = a.add(dir.scale(near)).subtract(cam);
			double offLen = off.length();
			java.util.TreeSet<Double> at = new java.util.TreeSet<>(List.of(0.0, Math.min(0.12, len), len));
			for (double o : new double[] { 0.0, 0.06, 0.15, 0.3, 0.6, 1.0, 2.0, 5.0, 12.0 }) {
				for (int sgn = -1; sgn <= 1; sgn += 2) {
					double t = near + sgn * o;
					if (t > 0.0 && t < len) {
						at.add(t);
					}
				}
			}
			Vec3 prev = null;
			float pc = 0f, pg = 0f;
			for (double t : at) {
				Vec3 p = a.add(dir.scale(t));
				if (offLen > 0.01 && offLen < NEAR_CLEAR) {
					double w = 1.0 - Mth.clamp(Math.abs(t - near) / 1.2, 0.0, 1.0);
					p = p.add(off.scale((NEAR_CLEAR / offLen - 1.0) * w * w * Mth.clamp(t / 0.6, 0.0, 1.0)));
				}
				double dist = p.distanceTo(cam);
				float slim = (float) Mth.clamp(0.2 + 0.8 * Math.sqrt(dist), 0.0, 1.0);
				float c = size * (float) Math.max(s.coreW() * slim, 0.0015 * dist);
				float g = size * (float) Math.max(s.glowW() * slim, 0.006 * dist);
				if (size > 1.2f) {
					// a wide beam passing close by (a boss aiming at you) must not flood the screen
					c = Math.min(c, (float) Math.max(s.coreW() * slim, 0.06 * dist));
					g = Math.min(g, (float) Math.max(s.glowW() * slim, 0.35 * dist));
				}
				if (t < 0.1) {
					c *= 0.7f;
					g *= 0.45f; // leaving the eye, not a slab in front of the face
				}
				if (prev != null) {
					band(prev, p, side, side, pc, c, pg, g, coreA, coreA, glowA, glowA, s);
				}
				prev = p;
				pc = c;
				pg = g;
			}
		}

		/** How far (blocks) a beam passing the camera is held off its axis: enough to leave the screen's sides before the near plane. */
		private static final double NEAR_CLEAR = 0.2;

		private Vec3 sideOf(Vec3 dir, Vec3 on) {
			Vec3 side = dir.cross(cam.subtract(on));
			if (side.lengthSqr() < 1.0e-10) {
				side = dir.cross(camUp);
			}
			return side.lengthSqr() < 1.0e-10 ? camLeft : side.normalize();
		}

		/** One stretch of a solid beam: the glow under, the centre over, each a run of strips across the beam. */
		private void band(Vec3 a, Vec3 b, Vec3 sideA, Vec3 sideB, float ca, float cb, float ga, float gb, float coreA, float coreB, float glowA, float glowB,
				Style s) {
			float[][] core = s.look().stops();
			for (int sgn = -1; sgn <= 1; sgn += 2) {
				Vec3 na = sideA.scale(sgn), nb = sideB == sideA ? na : sideB.scale(sgn);
				for (int k = 1; k < GLOW_STOPS.length; k++) {
					float[] p = GLOW_STOPS[k - 1], q = GLOW_STOPS[k];
					strip(HALO_Q, a, b, na, nb, p[0] * ga, q[0] * ga, p[0] * gb, q[0] * gb, s.glow(), s.glow(), p[1] * glowA, q[1] * glowA, p[1] * glowB, q[1] * glowB);
				}
				for (int k = 1; k < core.length; k++) {
					float[] p = core[k - 1], q = core[k];
					strip(CORE_Q, a, b, na, nb, p[0] * ca, q[0] * ca, p[0] * cb, q[0] * cb, (int) p[1], (int) q[1], p[2] * coreA, q[2] * coreA, p[2] * coreB, q[2] * coreB);
				}
			}
		}

		/** One quad of a band, from its inner to its outer edge, {@code a} to {@code b}. */
		private void strip(List<Quad> out, Vec3 a, Vec3 b, Vec3 na, Vec3 nb, float ai, float ao, float bi, float bo, int rgbI, int rgbO, float aIn, float aOut,
				float bIn, float bOut) {
			Quad q = new Quad();
			put(q, 0, a.add(na.scale(ai)), aIn, rgbI);
			put(q, 1, a.add(na.scale(ao)), aOut, rgbO);
			put(q, 2, b.add(nb.scale(bo)), bOut, rgbO);
			put(q, 3, b.add(nb.scale(bi)), bIn, rgbI);
			out.add(q);
		}

		/** Where a solid beam lands: a soft glow round a small white-hot point (the melting scorch is {@link #decal}). */
		private void solidImpact(Vec3 end, Style s, float size, float alpha, boolean fp) {
			Vec3 toCam = cam.subtract(end);
			double dist = toCam.length();
			Vec3 c = dist > 0.3 ? end.add(toCam.scale(0.12 / dist)) : end;
			float r = size * (float) Math.min(0.3, 0.05 + 0.07 * dist); // never fills the view when the wall is in your face
			disc(GLOW_Q, c, camLeft, camUp, r * 1.7f, s.look().hitGlow(), 0.5f * alpha);
			disc(ADD_Q, c, camLeft, camUp, r * 0.75f, s.look().hitMid(), 0.7f * alpha);
			disc(ADD_Q, c, camLeft, camUp, r * 0.3f, 0xFFFFFF, (fp ? 0.6f : 0.9f) * alpha);
		}

		/** One layered beam: haze, glow, core, white-hot centre, pulses running out along it. */
		void body(Vec3 a, Vec3 b, Style s, float w, float alpha, float seed) {
			Vec3 d = b.subtract(a);
			double len = d.length();
			if (len < 0.02) {
				return;
			}
			Vec3 dir = d.scale(1.0 / len);
			float fl = flicker(seed);
			float haze = s.glowW() * w * 2.1f * fl;
			float glow = s.glowW() * w * fl;
			float core = s.coreW() * w * 1.5f * (0.94f + 0.06f * fl);
			float hot = s.coreW() * w * 0.55f;
			// a hair narrower right at its start so it reads as leaving there, not a slab
			double t1 = Math.min(0.4, 0.6 / len);
			Vec3 m = a.add(dir.scale(len * t1));
			layer(a, m, haze * 0.25f, haze, glow * 0.45f, glow, core * 0.6f, core, hot * 0.8f, hot, s, alpha * 0.9f, alpha);
			layer(m, b, haze, haze * 1.15f, glow, glow * 1.1f, core, core, hot, hot, s, alpha, alpha);
			shimmer(a, dir, s, w, alpha, seed);
			if (len > 1.5) {
				double speed = 3.2; // blocks a tick
				double plen = Math.min(1.4, len * 0.12);
				for (int k = 0; k < 2; k++) {
					double along = ((now * speed + k * len * 0.5 + seed * 7.0) % len + len) % len;
					if (along + plen <= len) {
						soft(ADD_Q, a.add(dir.scale(along)), a.add(dir.scale(along + plen)), core * 1.2f, core * 1.6f, s.core(), 0f, 0.5f * alpha);
					}
				}
			}
		}

		private void layer(Vec3 a, Vec3 b, float hazeA, float hazeB, float glowA, float glowB, float coreA, float coreB, float hotA, float hotB,
				Style s, float alA, float alB) {
			soft(GLOW_Q, a, b, hazeA, hazeB, s.haze(), 0.14f * alA, 0.14f * alB);
			soft(GLOW_Q, a, b, glowA, glowB, s.glow(), 0.42f * alA, 0.42f * alB);
			soft(ADD_Q, a, b, coreA, coreB, s.core(), 0.85f * alA, 0.85f * alB);
			soft(ADD_Q, a, b, hotA, hotB, s.hot(), alA, alB);
		}

		/** A faint wavering of the air just in front of the eyes. */
		void shimmer(Vec3 a, Vec3 dir, Style s, float w, float alpha, float seed) {
			Vec3 side = dir.cross(cam.subtract(a));
			if (side.lengthSqr() < 1.0e-8) {
				return;
			}
			side = side.normalize();
			Vec3 prev = a;
			for (int k = 1; k <= 4; k++) {
				double t = k * 0.22;
				double off = Math.sin(now * 1.9 + k * 1.7 + seed) * 0.018 * k;
				Vec3 p = a.add(dir.scale(t)).add(side.scale(off));
				soft(GLOW_Q, prev, p, 0.05f * w, 0.07f * w, s.hot(), 0.10f * alpha * (1f - k * 0.2f), 0.08f * alpha * (1f - k * 0.2f));
				prev = p;
			}
		}

		/** The hit point: soft layered flare, rotating rays, a molten spot on the block (and a scorch that stays a while). */
		void impact(Vec3 end, Direction face, Style s, float w, float al) {
			Vec3 toCam = cam.subtract(end);
			double dist = toCam.length();
			Vec3 c = dist > 0.3 ? end.add(toCam.scale(0.12 / dist)) : end;
			float pulse = 0.88f + 0.12f * Mth.sin(now * 2.1f);
			float r = 0.6f * w * pulse;
			disc(GLOW_Q, c, camLeft, camUp, r * 2.0f, s.haze(), 0.28f * al);
			disc(GLOW_Q, c, camLeft, camUp, r * 1.1f, s.glow(), 0.5f * al);
			disc(ADD_Q, c, camLeft, camUp, r * 0.6f, s.core(), 0.95f * al);
			disc(ADD_Q, c, camLeft, camUp, r * 0.3f, s.hot(), al);
			for (int k = 0; k < 6; k++) {
				double ang = now * 0.11 + k * (Math.PI / 3.0) + (k % 2) * 0.3;
				float len = r * (k % 2 == 0 ? 2.3f : 1.5f) * (0.75f + 0.25f * Mth.sin(now * 3.1f + k * 1.9f));
				Vec3 rd = camLeft.scale(Math.cos(ang)).add(camUp.scale(Math.sin(ang)));
				soft(ADD_Q, c, c.add(rd.scale(len)), r * 0.1f, 0f, s.core(), 0.7f * al, 0f);
			}
			if (face != null) {
				Vec3 n = Vec3.atLowerCornerOf(face.getNormal());
				Vec3[] uv = faceAxes(face);
				Vec3 at = end.add(n.scale(0.012));
				disc(ADD_Q, at, uv[0], uv[1], r * 0.75f, s.core(), 0.75f * al);
				disc(ADD_Q, at, uv[0], uv[1], r * 0.35f, s.hot(), 0.8f * al);
			}
		}

		/** Sparks, embers and a little smoke at the hit (once a tick per beam, capped across all beams), and the scorch decal. */
		void sparks(Req r, State st) {
			long t = level.getGameTime();
			if (st.sparkTick == t || particlesThisTick >= MAX_PARTICLES_PER_TICK) {
				return;
			}
			if (now - st.start < GROW_TICKS) {
				return;
			}
			st.sparkTick = t;
			spawnAt(r.hit(), r.dir(), r.style(), r.width());
			if (r.hit().face() != null && st.decalTick != t && t % 2 == 0) {
				st.decalTick = t;
				addDecal(r.hit(), r.style(), r.width());
			}
		}

		void decal(Decal d) {
			float age = now - d.born;
			float life = 1f - age / DECAL_LIFE;
			Vec3 n = Vec3.atLowerCornerOf(d.face.getNormal());
			Vec3[] uv = faceAxes(d.face);
			Vec3 at = d.pos.add(n.scale(0.006));
			if (d.style.solid()) {
				// it melts: a glowing blot, cooling through the beam's own colour to a dark scorch
				Look l = d.style.look();
				float hot = Mth.clamp(1f - age / 55f, 0f, 1f);
				disc(GLOW_Q, at, uv[0], uv[1], d.size * 1.35f, l.scorch(), 0.75f * life);
				disc(GLOW_Q, at.add(n.scale(0.002)), uv[0], uv[1], d.size * 1.25f, l.molten(), 0.9f * hot);
				disc(GLOW_Q, at.add(n.scale(0.004)), uv[0], uv[1], d.size * 0.8f, l.melt(), hot * hot);
				return;
			}
			disc(GLOW_Q, at, uv[0], uv[1], d.size, 0x140804, 0.6f * life);
			float molten = 1f - age / 30f;
			if (molten > 0f) {
				disc(ADD_Q, at.add(n.scale(0.002)), uv[0], uv[1], d.size * 0.7f, d.style.glow(), 0.55f * molten * molten);
			}
		}

		// ------------------------------------------------------------ where the beams leave

		/** Third person: each eye from the drawn head (exact for every pose), or a head-pivot estimate if it wasn't drawn. */
		Vec3[] eyeOrigins(Player p, Head h, boolean brow) {
			if (h != null) {
				if (brow) {
					return new Vec3[] { headPoint(h, 0f, -6.2f, -4.4f) };
				}
				return new Vec3[] { headPoint(h, -1.5f, -3.5f, -4.4f), headPoint(h, 1.5f, -3.5f, -4.4f) };
			}
			Vec3 eye = p.getEyePosition(partial);
			Vec3 look = p.getViewVector(partial);
			Vec3 right = rightOf(look);
			Vec3 up = right.cross(look).normalize();
			double s = p.getScale() * 0.9375 / 16.0;
			Vec3 pivot = eye.subtract(0, 3.5 * s, 0);
			if (brow) {
				return new Vec3[] { pivot.add(up.scale(6.2 * s)).add(look.scale(4.4 * s)) };
			}
			Vec3 c = pivot.add(up.scale(3.5 * s)).add(look.scale(4.4 * s));
			return new Vec3[] { c.add(right.scale(1.5 * s)), c.add(right.scale(-1.5 * s)) };
		}

		Vec3 headPoint(Head h, float x, float y, float z) {
			Vector3f v = h.m.transformPosition(new Vector3f(x / 16f, y / 16f, z / 16f), new Vector3f());
			return h.cam.add(v.x(), v.y(), v.z());
		}

		/** Soft glowing eyes on the face while firing (and a small flare in front of each). */
		void eyeGlow(Entity p, Head h, Vec3[] eyes, Style s, float alpha, float w) {
			if (p != null && p.isInvisible()) {
				return;
			}
			float fl = 0.85f + 0.15f * Mth.sin(now * 2.7f);
			if (h != null) {
				Vec3 o = headPoint(h, 0f, 0f, 0f);
				Vec3 ux = headPoint(h, 1f, 0f, 0f).subtract(o);
				Vec3 uy = headPoint(h, 0f, 1f, 0f).subtract(o);
				float[] xs = eyes.length == 1 ? new float[] { 0f } : new float[] { -1.5f, 1.5f };
				float y = eyes.length == 1 ? -6.2f : -3.5f;
				for (float x : xs) {
					Vec3 c = headPoint(h, x, y, -4.06f);
					disc(ADD_Q, c, ux, uy, 1.6f, s.core(), 0.8f * alpha * fl);
					disc(ADD_Q, c, ux, uy, 0.8f, s.hot(), alpha);
				}
			}
			for (Vec3 e : eyes) {
				disc(GLOW_Q, e, camLeft, camUp, 0.13f * Math.max(0.8f, w), s.glow(), 0.35f * alpha * fl);
				disc(ADD_Q, e, camLeft, camUp, 0.05f * Math.max(0.8f, w), s.hot(), 0.9f * alpha);
			}
		}

		// ------------------------------------------------------------ geometry (camera-relative)

		/** A ribbon from {@code a} to {@code b} facing the camera, bright down the middle and fading to nothing at its edges. */
		void soft(List<Quad> out, Vec3 a, Vec3 b, float wa, float wb, int rgb, float aa, float ab) {
			if (aa <= 0.003f && ab <= 0.003f) {
				return;
			}
			Vec3 d = b.subtract(a);
			if (d.lengthSqr() < 1.0e-8) {
				return;
			}
			Vec3 mid = a.add(b).scale(0.5);
			Vec3 side = d.cross(cam.subtract(mid));
			if (side.lengthSqr() < 1.0e-10) {
				side = d.cross(new Vec3(0, 1, 0));
				if (side.lengthSqr() < 1.0e-10) {
					side = new Vec3(1, 0, 0);
				}
			}
			side = side.normalize();
			Vec3 a1 = a.add(side.scale(wa)), a2 = a.subtract(side.scale(wa));
			Vec3 b1 = b.add(side.scale(wb)), b2 = b.subtract(side.scale(wb));
			quad(out, a1, 0f, a, aa, b, ab, b1, 0f, rgb);
			quad(out, a, aa, a2, 0f, b2, 0f, b, ab, rgb);
		}

		/** A soft disc (bright centre, fading rim) in the plane of {@code u}/{@code v}. */
		void disc(List<Quad> out, Vec3 c, Vec3 u, Vec3 v, float r, int rgb, float alpha) {
			if (alpha <= 0.003f || r <= 0f) {
				return;
			}
			int n = 10;
			Vec3 prev = c.add(u.scale(r));
			for (int i = 1; i <= n; i++) {
				double ang = i * (Math.PI * 2.0 / n);
				Vec3 cur = c.add(u.scale(Math.cos(ang) * r)).add(v.scale(Math.sin(ang) * r));
				quad(out, c, alpha, prev, 0f, cur, 0f, cur, 0f, rgb);
				prev = cur;
			}
		}

		void quad(List<Quad> out, Vec3 p0, float a0, Vec3 p1, float a1, Vec3 p2, float a2, Vec3 p3, float a3, int rgb) {
			Quad q = new Quad();
			put(q, 0, p0, a0, rgb);
			put(q, 1, p1, a1, rgb);
			put(q, 2, p2, a2, rgb);
			put(q, 3, p3, a3, rgb);
			out.add(q);
		}

		void put(Quad q, int v, Vec3 p, float a, int rgb) {
			q.xyz[v * 3] = (float) (p.x - cam.x);
			q.xyz[v * 3 + 1] = (float) (p.y - cam.y);
			q.xyz[v * 3 + 2] = (float) (p.z - cam.z);
			q.argb[v] = (Mth.clamp((int) (a * 255f), 0, 255) << 24) | (rgb & 0xFFFFFF);
		}

		float flicker(float seed) {
			return 0.9f + 0.065f * Mth.sin(now * 2.9f + seed * 1.7f) + 0.045f * Mth.sin(now * 7.7f + seed * 3.1f);
		}
	}

	// ================================================================ particles and scorches

	private static void spawnAt(Hit hit, Vec3 dir, Style s, float width) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null || particlesThisTick >= MAX_PARTICLES_PER_TICK) {
			return;
		}
		long k = Mth.floor(hit.pos().x * 3) * 73856093L ^ Mth.floor(hit.pos().y * 3) * 19349663L ^ Mth.floor(hit.pos().z * 3) * 83492791L;
		if (!SPARKED.add(k)) {
			return; // two beams on one spot (both eyes, or two shooters): one spray
		}
		Vec3 n = hit.face() != null ? Vec3.atLowerCornerOf(hit.face().getNormal()) : dir.scale(-1);
		Vec3 at = hit.pos().add(n.scale(0.05));
		if (s.solid()) {
			solidSparks(level, hit, s.look(), n, at);
			return;
		}
		int sparks = width > 1.6f ? 3 : 2;
		for (int i = 0; i < sparks && particlesThisTick < MAX_PARTICLES_PER_TICK; i++, particlesThisTick++) {
			Vec3 v = n.scale(0.06 + RNG.nextDouble() * 0.08).add((RNG.nextDouble() - 0.5) * 0.16, RNG.nextDouble() * 0.1, (RNG.nextDouble() - 0.5) * 0.16);
			level.addParticle(s.spark(), at.x, at.y, at.z, v.x, v.y, v.z);
		}
		if (RNG.nextFloat() < 0.12f && particlesThisTick < MAX_PARTICLES_PER_TICK) {
			particlesThisTick++;
			level.addParticle(s.ember(), at.x, at.y, at.z, n.x * 0.05, 0.04, n.z * 0.05);
		}
		if (RNG.nextFloat() < 0.1f && particlesThisTick < MAX_PARTICLES_PER_TICK) {
			particlesThisTick++;
			level.addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, n.x * 0.02, 0.03, n.z * 0.02);
		}
	}

	/** A solid beam's hit: flames licking off it, white sparks, dripping embers, and bits of the block it burns (Heat Vision's mix). */
	private static void solidSparks(ClientLevel level, Hit hit, Look l, Vec3 n, Vec3 at) {
		// a hit right in your face only glows: its flames, sparks and block bits filled the screen
		if (at.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) < 6.25) {
			return;
		}
		if (RNG.nextFloat() < 0.6f) {
			solidSpark(level, l.flame(), at, n, 0.05, 0.06);
		}
		solidSpark(level, l.lick(), at, n, 0.08, 0.14);
		if (RNG.nextFloat() < 0.5f) {
			solidSpark(level, l.spark(), at, n, 0.3, 0.5);
		}
		if (RNG.nextFloat() < 0.3f) {
			solidSpark(level, l.drip(), at, n, 0.05, 0.05);
		}
		if (l.smoke() && RNG.nextFloat() < 0.35f) {
			solidSpark(level, ParticleTypes.SMOKE, at, n, 0.03, 0.04);
		}
		if (hit.face() != null) {
			var state = level.getBlockState(net.minecraft.core.BlockPos.containing(hit.pos().subtract(n.scale(0.05))));
			if (!state.isAir()) {
				solidSpark(level, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, state), at, n, 0.12, 0.2);
				solidSpark(level, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, state), at, n, 0.12, 0.2);
			}
		}
	}

	private static void solidSpark(ClientLevel level, ParticleOptions type, Vec3 at, Vec3 n, double out, double spread) {
		if (particlesThisTick >= MAX_PARTICLES_PER_TICK) {
			return;
		}
		particlesThisTick++;
		Vec3 v = n.scale(out * (0.6 + 0.8 * RNG.nextDouble())).add((RNG.nextDouble() - 0.5) * spread, RNG.nextDouble() * spread * 0.6,
				(RNG.nextDouble() - 0.5) * spread);
		level.addParticle(type, at.x, at.y, at.z, v.x, v.y, v.z);
	}

	private static void addDecal(Hit hit, Style s, float width) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		float now = mc.level.getGameTime();
		float size = 0.16f + 0.06f * Math.min(2.5f, width) + 0.05f * Mth.clamp(width - 2.5f, 0f, 16f); // a giant's beam burns a giant mark
		double same = Math.max(0.12, size * 0.35);
		for (Decal d : DECALS) {
			if (d.face == hit.face() && d.pos.distanceToSqr(hit.pos()) < same * same) {
				d.born = now; // still burning the same spot: keep it hot
				return;
			}
		}
		if (DECALS.size() >= MAX_DECALS) {
			DECALS.remove(0);
		}
		DECALS.add(new Decal(hit.pos(), hit.face(), s, now, size));
	}

	private static Vec3[] faceAxes(Direction face) {
		return switch (face.getAxis()) {
			case X -> new Vec3[] { new Vec3(0, 0, 1), new Vec3(0, 1, 0) };
			case Y -> new Vec3[] { new Vec3(1, 0, 0), new Vec3(0, 0, 1) };
			case Z -> new Vec3[] { new Vec3(1, 0, 0), new Vec3(0, 1, 0) };
		};
	}

	private static Vec3 rightOf(Vec3 dir) {
		Vec3 right = dir.cross(new Vec3(0, 1, 0));
		return right.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : right.normalize();
	}
}
