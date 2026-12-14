package com.projecthero.mod.client.saiyan.kit;

import static com.projecthero.mod.client.saiyan.kit.SaiyanKitDraw.B;
import static com.projecthero.mod.client.saiyan.kit.SaiyanKitDraw.G;
import static com.projecthero.mod.client.saiyan.kit.SaiyanKitDraw.S;
import static com.projecthero.mod.client.saiyan.kit.SaiyanKitDraw.b;
import static com.projecthero.mod.client.saiyan.kit.SaiyanKitDraw.g;
import static com.projecthero.mod.client.saiyan.kit.SaiyanKitDraw.r;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.client.mutation.v0145.GhostArmour;
import com.projecthero.mod.client.mutation.v0145.GhostCopies;
import com.projecthero.mod.client.saiyan.SaiyanFx;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.saiyan.kit.SaiyanKitFxPayload;
import com.projecthero.mod.saiyan.kit.SaiyanKitSounds;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The move kit's look for every viewer, from {@link SaiyanKitFxPayload}s: homing Ki spheres, the Kamehameha (a ball gathering
 * between the cupped hands, then the beam; it hides in a clash, {@link BeamClashClient#hides}), punch impacts, skinned afterimages,
 * Ki trails, the Kiai Burst's dome, slam craters (nothing is broken), the Solar Flare, and each form's own: the shockwave of a
 * transformation, Super Saiyan 2's lightning, Super Saiyan 3's dragon, Super Saiyan 4's claws, Ultra Instinct's silver dragon.
 * Keeps the poses' clock ({@link SaiyanKitPose}).
 */
public final class SaiyanKitClient {
	private SaiyanKitClient() {
	}

	/** entity id -> {anim, start game time}. */
	private static final Map<Integer, long[]> ANIMS = new HashMap<>();

	/** v0.18.5: {@code edge} = the beam's rim colour (0 = none: Kaioken red, the Super's gold...), {@code pierce} = drawn through blocks (God). */
	/** v0.18.7: {@code style} = the pose (0 the Kamehameha's, 1 the Galick Gun's, 2 Final Flash's; {@code VegetaKit.style}). */
	private record BeamState(long start, float maxCharge, int rgb, long fired, float charge, int fireTicks, float width, float range, int edge, boolean pierce,
			int style) {
	}

	/** {@code born}: when it was fired; {@code start}: when it last turned. */
	private record Shot(int owner, Vec3 from, Vec3 vel, float size, int rgb, long start, long born) {
	}

	private record Timed(Vec3 pos, Vec3 dir, float size, int rgb, long start, int extra) {
	}

	/** A skinned afterimage of player {@code entity}, standing as they stood. {@code squeeze}: it vanishes by Instant Transmission. */
	private record Ghost(int entity, Vec3 from, Vec3 to, float yaw, float head, float pitch, float limb, float limbSpeed, int anim, float animAge, int rgb, long start,
			int life, boolean squeeze) {
	}

	/** Two points and a seed: lightning, claw marks, the dragon. */
	private record Span(int kind, Vec3 a, Vec3 b, float size, int extra, long start, int seed) {
	}

	/** A block of the ground thrown up by Earth Breaker's wave. */
	private record Chunk(BlockState state, BlockPos pos, double x, double y, double z, float delay, float height, float tilt, float yaw, long start) {
	}

	private static final int GHOST_LIFE = 14;

	private static final class Trail {
		final int rgb;
		final long until;
		/** Leaves afterimages too (a dash). */
		final boolean ghosts;
		final ArrayDeque<Vec3> points = new ArrayDeque<>();

		Trail(int rgb, long until, boolean ghosts) {
			this.rgb = rgb;
			this.until = until;
			this.ghosts = ghosts;
		}
	}

	private static final Map<Integer, BeamState> BEAMS = new HashMap<>();
	/** v0.18.5 the Silver Kamehameha's bend: entity id -> {the aim before, the aim now} and when it came. */
	private static final Map<Integer, Vec3[]> AIMS = new HashMap<>();
	private static final Map<Integer, Long> AIM_AT = new HashMap<>();
	/** v0.18.5 Silver Kamehameha: shooter -> the entity its beam is locked onto (-1: none). */
	private static final Map<Integer, Integer> LOCKS = new HashMap<>();
	/** v0.18.5 Power Poles: pos = his feet, dir = flat ahead, size = reach, extra = the ticks it lasts. */
	private static final List<Timed> POLES = new ArrayList<>();
	/** v0.18.5 Blitz streaks: pos = from, dir = to. */
	private static final List<Timed> BLITZES = new ArrayList<>();
	private static final Map<Integer, Shot> SHOTS = new HashMap<>();
	private static final List<Timed> BURSTS = new ArrayList<>();
	private static final List<Timed> IMPACTS = new ArrayList<>();
	private static final List<Timed> DOMES = new ArrayList<>();
	private static final List<Timed> CRATERS = new ArrayList<>();
	private static final List<Timed> FLASHES = new ArrayList<>();
	/** v0.18.3 Ki Explosions: pos = the eyes, dir = flat forward, size = length, extra = width x 10. */
	private static final List<Timed> EXPLOSIONS = new ArrayList<>();
	private static final List<Timed> BOOSTS = new ArrayList<>();
	private static final List<Timed> SHOCKS = new ArrayList<>();
	private static final List<Span> SPANS = new ArrayList<>();
	private static final List<Chunk> CHUNKS = new ArrayList<>();
	/** entity id -> {charging stance 0..1 last tick, now}. */
	private static final Map<Integer, float[]> STANCE = new HashMap<>();
	private static final List<Ghost> GHOSTS = new ArrayList<>();
	private static final Map<Integer, Trail> TRAILS = new HashMap<>();

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(SaiyanKitFxPayload.TYPE, (payload, context) -> context.client().execute(() -> receive(payload)));
		GhostCopies.initialize();
		WorldRenderEvents.AFTER_ENTITIES.register(SaiyanKitClient::render);
		ClientTickEvents.END_CLIENT_TICK.register(SaiyanKitClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> reset());
	}

	static void reset() {
		ANIMS.clear();
		BEAMS.clear();
		AIMS.clear();
		AIM_AT.clear();
		LOCKS.clear();
		POLES.clear();
		BLITZES.clear();
		SHOTS.clear();
		BURSTS.clear();
		IMPACTS.clear();
		DOMES.clear();
		CRATERS.clear();
		FLASHES.clear();
		EXPLOSIONS.clear();
		BOOSTS.clear();
		SHOCKS.clear();
		SPANS.clear();
		CHUNKS.clear();
		STANCE.clear();
		GHOSTS.clear();
		TRAILS.clear();
	}

	private static long now() {
		ClientLevel l = Minecraft.getInstance().level;
		return l == null ? 0L : l.getGameTime();
	}

	// ---------------------------------------------------------------- the payloads

	static void receive(SaiyanKitFxPayload p) {
		long now = now();
		switch (p.kind()) {
			case SaiyanKitFxPayload.ANIM -> {
				if (p.extra() == 0) {
					ANIMS.remove(p.entity());
				} else {
					ANIMS.put(p.entity(), new long[] { p.extra(), now });
				}
			}
			case SaiyanKitFxPayload.BEAM_CHARGE -> BEAMS.put(p.entity(), new BeamState(now, p.f(), p.rgb(), -1L, 0f, 0, (float) p.a().x, 0f, (int) p.b().x, false,
					(int) Math.round(p.b().y)));
			case SaiyanKitFxPayload.BEAM_FIRE -> {
				BeamState b = BEAMS.get(p.entity());
				AIMS.remove(p.entity());
				BEAMS.put(p.entity(), new BeamState(b == null ? now : b.start(), b == null ? 60f : b.maxCharge(), p.rgb(), now, p.f(), p.extra(),
						(float) p.a().x, (float) p.a().y, (int) p.b().x, p.b().y > 0.5, (int) Math.round(p.b().z)));
				Entity shooter = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(p.entity());
				if (shooter != null) {
					Minecraft.getInstance().getSoundManager().play(new BeamLoop(shooter, 1.0f - 0.08f * p.f()));
				}
			}
			case SaiyanKitFxPayload.BEAM_END -> {
				BEAMS.remove(p.entity());
				AIMS.remove(p.entity());
			}
			case SaiyanKitFxPayload.BEAM_AIM -> {
				// v0.18.5: the Silver Kamehameha's tip (a point) and who it's locked onto, every tick
				Vec3[] old = AIMS.get(p.entity());
				Vec3 was = old == null ? p.a() : tipOf(p.entity(), now);
				AIMS.put(p.entity(), new Vec3[] { was, p.a() });
				AIM_AT.put(p.entity(), now);
				LOCKS.put(p.entity(), (int) p.b().x);
			}
			case SaiyanKitFxPayload.POLE -> POLES.add(new Timed(p.a(), p.b(), p.f(), p.rgb(), now, p.extra()));
			case SaiyanKitFxPayload.BLITZ -> {
				BLITZES.add(new Timed(p.a(), p.b(), p.f(), p.rgb(), now, p.extra()));
				// afterimages left along the way, fading one after another
				Vec3 d = p.b().subtract(p.a());
				int n = Math.max(2, (int) (d.length() / 5.0));
				for (int k = 0; k < n; k++) {
					Vec3 at = p.a().add(d.scale(k / (double) n));
					ghost(p.entity(), at, at, p.f(), p.rgb(), GHOST_LIFE + k * 2, false);
				}
				sparks(p.a().add(0, 1, 0), p.rgb(), 10, 0.3);
				sparks(p.b().add(0, 1, 0), p.rgb(), 10, 0.3);
			}
			case SaiyanKitFxPayload.SHOT -> {
				Shot old = SHOTS.get(p.extra());
				SHOTS.put(p.extra(), new Shot(p.entity(), p.a(), p.b(), p.f(), p.rgb(), now, old == null ? now : old.born()));
			}
			case SaiyanKitFxPayload.BOOST -> {
				BOOSTS.add(new Timed(p.a(), p.b(), p.f(), p.rgb(), now, 0));
				sparks(p.a(), p.rgb(), 16, 0.4);
				particles(ParticleTypes.CLOUD, p.a(), 12, 0.2);
			}
			case SaiyanKitFxPayload.SHOT_END -> {
				SHOTS.remove(p.extra());
				BURSTS.add(new Timed(p.a(), Vec3.ZERO, p.f(), p.rgb(), now, 0));
				sparks(p.a(), p.rgb(), (int) (5 + p.f() * 6), 0.12 + p.f() * 0.12);
				if (p.f() > 1.2f) {
					particles(ParticleTypes.POOF, p.a(), 3, 0.05);
				}
			}
			case SaiyanKitFxPayload.IMPACT -> {
				IMPACTS.add(new Timed(p.a(), p.b(), p.f(), p.rgb(), now, 0));
				sparks(p.a(), p.rgb(), (int) (6 + p.f() * 8), 0.25 + p.f() * 0.15);
			}
			case SaiyanKitFxPayload.GHOST -> {
				boolean squeeze = p.a().distanceToSqr(p.b()) < 1.0e-4;
				ghost(p.entity(), p.a(), p.b(), p.f(), p.rgb(), GHOST_LIFE, squeeze);
				sparks(p.a().add(0, 1, 0), p.rgb(), squeeze ? 6 : 12, 0.3);
			}
			case SaiyanKitFxPayload.TRAIL -> TRAILS.put(p.entity(), new Trail(p.rgb(), now + Math.max(4, p.extra()), p.f() > 0f));
			case SaiyanKitFxPayload.DOME -> {
				DOMES.add(new Timed(p.a(), Vec3.ZERO, p.f(), p.rgb(), now, p.extra()));
				groundBlast(p.a().add(0, -0.9, 0), p.rgb(), p.f(), 40);
				if (p.extra() == 1) {
					SPANS.add(new Span(SaiyanKitFxPayload.DOME, p.a().add(0, -0.8, 0), Vec3.ZERO, p.f(), 24, now, 0));
				}
			}
			case SaiyanKitFxPayload.CRATER -> {
				CRATERS.add(new Timed(p.a(), Vec3.ZERO, p.f(), p.rgb(), now, p.extra()));
				crater(p.a(), p.f());
				if (p.extra() == 2) {
					heave(p.a(), p.f(), now);
				}
			}
			case SaiyanKitFxPayload.KI_EXPLOSION -> {
				Timed x = new Timed(p.a(), p.b(), p.f(), p.rgb(), now, p.extra());
				EXPLOSIONS.add(x);
				explosionBurst(x);
			}
			case SaiyanKitFxPayload.FLASH -> {
				FLASHES.add(new Timed(p.a(), Vec3.ZERO, p.f(), p.rgb(), now, 0));
				ClientLevel level = Minecraft.getInstance().level;
				if (level != null) {
					level.addParticle(ParticleTypes.FLASH, p.a().x, p.a().y, p.a().z, 0, 0, 0);
					particles(ParticleTypes.END_ROD, p.a(), 24, 0.35);
				}
			}
			case SaiyanKitFxPayload.SHOCKWAVE -> {
				SHOCKS.add(new Timed(p.a(), Vec3.ZERO, p.f(), p.rgb(), now, p.extra()));
				groundBlast(p.a(), p.rgb(), p.f() * 1.3f, 36);
				ANIMS.put(p.entity(), new long[] { p.extra() == 1 ? SaiyanKitPose.ANIM_TRANSFORM_ULTRA : SaiyanKitPose.ANIM_TRANSFORM, now });
			}
			case SaiyanKitFxPayload.LIGHTNING, SaiyanKitFxPayload.CLAW, SaiyanKitFxPayload.DRAGON -> {
				SPANS.add(new Span(p.kind(), p.a(), p.b(), p.f(), p.extra(), now, (int) (Math.random() * 10000)));
				if (p.kind() == SaiyanKitFxPayload.LIGHTNING) {
					particles(ParticleTypes.ELECTRIC_SPARK, p.b(), 8, 0.35);
				}
			}
			default -> {
			}
		}
	}

	/** An afterimage of a player as they stand this moment. */
	private static void ghost(int id, Vec3 from, Vec3 to, float yaw, int rgb, int life, boolean squeeze) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null || GHOSTS.size() > 40 || !(level.getEntity(id) instanceof AbstractClientPlayer p) || p.isInvisible()) {
			return;
		}
		long[] a = ANIMS.get(id);
		GHOSTS.add(new Ghost(id, from, to, yaw, p.getYHeadRot() - p.yBodyRot, p.getXRot(), p.walkAnimation.position(), p.walkAnimation.speed(), a == null ? 0 : (int) a[0],
				a == null ? 0f : now() - a[1], rgb, now(), life, squeeze));
	}

	/** Earth Breaker: a ring of the ground itself rolls outward, block by block. Only drawn; nothing moves. */
	private static void heave(Vec3 at, float radius, long now) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		java.util.Random rnd = new java.util.Random(now);
		java.util.Set<BlockPos> seen = new java.util.HashSet<>();
		for (float d = 1.6f; d <= radius; d += 0.9f) {
			int n = Math.round(d * 4.2f);
			for (int i = 0; i < n; i++) {
				double a = (i + rnd.nextDouble() * 0.6) * Math.PI * 2 / n;
				BlockPos top = BlockPos.containing(at.x + Math.cos(a) * d, at.y + 1.5, at.z + Math.sin(a) * d);
				for (int down = 0; down < 5; down++) {
					BlockPos q = top.below(down);
					BlockState st = level.getBlockState(q);
					if (!st.isAir() && st.isCollisionShapeFullBlock(level, q)) {
						if (st.getRenderShape() == net.minecraft.world.level.block.RenderShape.MODEL && !level.getBlockState(q.above()).isCollisionShapeFullBlock(level, q.above())
								&& seen.add(q)) {
							CHUNKS.add(new Chunk(st, q, q.getX() + 0.5, q.getY(), q.getZ() + 0.5, d * 1.1f, 0.45f + rnd.nextFloat() * 0.55f, 10f + rnd.nextFloat() * 22f,
									(float) Math.toDegrees(-a), now));
						}
						break;
					}
				}
			}
		}
	}

	private static DustParticleOptions dust(int rgb, float size) {
		return new DustParticleOptions(new Vector3f(r(rgb), g(rgb), b(rgb)), size);
	}

	/** Ki sparks thrown out from a point. */
	private static void sparks(Vec3 at, int rgb, int count, double speed) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		DustParticleOptions dust = dust(rgb, 0.65f);
		for (int i = 0; i < count; i++) {
			double vx = (Math.random() - 0.5) * 2 * speed, vy = (Math.random() - 0.3) * 2 * speed, vz = (Math.random() - 0.5) * 2 * speed;
			level.addParticle(i % 3 == 0 ? ParticleTypes.ELECTRIC_SPARK : dust, at.x, at.y, at.z, vx, vy, vz);
		}
	}

	private static void particles(net.minecraft.core.particles.ParticleOptions type, Vec3 at, int count, double speed) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		for (int i = 0; i < count; i++) {
			level.addParticle(type, at.x, at.y, at.z, (Math.random() - 0.5) * 2 * speed, (Math.random() - 0.2) * 2 * speed, (Math.random() - 0.5) * 2 * speed);
		}
	}

	/** v0.18.3: the Ki Explosion's burst: Ki dust and blasts all through its box. */
	private static void explosionBurst(Timed x) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		Vec3 side = new Vec3(-x.dir().z, 0, x.dir().x);
		double half = x.extra() / 20.0;
		DustParticleOptions dust = dust(x.rgb(), 1.6f);
		for (int i = 0; i < 160; i++) {
			Vec3 at = x.pos().add(x.dir().scale(0.8 + Math.random() * (x.size() - 0.8))).add(side.scale((Math.random() * 2 - 1) * half))
					.add(0, (Math.random() * 2 - 1) * 1.8, 0);
			level.addParticle(i % 4 == 0 ? ParticleTypes.ELECTRIC_SPARK : dust, at.x, at.y, at.z, x.dir().x * 0.15, 0.02, x.dir().z * 0.15);
		}
		for (int i = 0; i < 9; i++) {
			Vec3 at = x.pos().add(x.dir().scale(2.0 + i * (x.size() - 2.0) / 8.0)).add(side.scale((Math.random() * 2 - 1) * half * 0.6)).add(0, -0.5, 0);
			level.addParticle(i % 3 == 0 ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION, at.x, at.y, at.z, 0, 0, 0);
		}
	}

	/** v0.18.3: the whole box flashes the form's colour, brightest near the Saiyan, then fades. */
	private static void drawExplosion(PoseStack pose, Vec3 cam, Timed x, float t) {
		float age = t - x.start();
		float a = age < 2f ? age / 2f : Mth.clamp(1f - (age - 2f) / 12f, 0f, 1f);
		if (a <= 0f) {
			return;
		}
		Vec3 side = new Vec3(-x.dir().z, 0, x.dir().x);
		float half = x.extra() / 20f;
		float reach = Mth.clamp(age / 3f, 0f, 1f); // it rolls out along the box in 3 ticks
		int n = 10;
		for (int i = 0; i <= n; i++) {
			float k = i / (float) n;
			if (k > reach) {
				break;
			}
			Vec3 c = x.pos().add(x.dir().scale(1.2 + k * (x.size() - 1.2)));
			float fade = a * (1f - 0.45f * k);
			SaiyanKitDraw.glare(pose, cam, c, half * 1.15f, x.rgb(), 0.55f * fade);
			SaiyanKitDraw.glare(pose, cam, c, half * 0.45f, 0xFFFFFF, 0.5f * fade);
		}
		SaiyanKitDraw.glare(pose, cam, x.pos().add(x.dir().scale(1.0)), 1.6f + 1.4f * reach, 0xFFFFFF, 0.8f * a);
		for (int k = 0; k < 14; k++) {
			float h1 = SaiyanKitPose.hash(k * 7 + 3), h2 = SaiyanKitPose.hash(k * 11 + 5);
			Vec3 from = x.pos().add(x.dir().scale(1.0)).add(side.scale((h1 * 2 - 1) * half * 0.3));
			Vec3 to = x.pos().add(x.dir().scale(x.size() * reach * (0.6 + 0.4 * h2))).add(side.scale((h2 * 2 - 1) * half)).add(0, (h1 - 0.5) * 2.5, 0);
			SaiyanKitDraw.streak(pose, cam, to, from, 0.35f, x.rgb(), 0.5f, 0.6f * a);
		}
	}

	/** A ring of dust and Ki rushing out along the ground. */
	private static void groundBlast(Vec3 at, int rgb, float radius, int count) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		DustParticleOptions dust = dust(rgb, 1.0f);
		for (int i = 0; i < count; i++) {
			double a = i * Math.PI * 2 / count + Math.random() * 0.2;
			double sp = radius * 0.11 * (0.8 + Math.random() * 0.4);
			double cx = Math.cos(a), cz = Math.sin(a);
			level.addParticle(i % 2 == 0 ? ParticleTypes.CLOUD : dust, at.x + cx * 0.6, at.y + 0.15, at.z + cz * 0.6, cx * sp, 0.02 + Math.random() * 0.05,
					cz * sp);
		}
	}

	/** A slam's crater: chips of the floor block thrown up, dust rolling out. Nothing is broken. */
	private static void crater(Vec3 at, float radius) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		BlockPos below = BlockPos.containing(at.x, at.y - 0.2, at.z);
		BlockState st = level.getBlockState(below);
		if (!st.isAir()) {
			BlockParticleOption chips = new BlockParticleOption(ParticleTypes.BLOCK, st);
			for (int i = 0; i < 46; i++) {
				double a = Math.random() * Math.PI * 2, d = Math.random() * radius * 0.7;
				level.addParticle(chips, at.x + Math.cos(a) * d, at.y + 0.1, at.z + Math.sin(a) * d, Math.cos(a) * 0.25, 0.3 + Math.random() * 0.45,
						Math.sin(a) * 0.25);
			}
		}
		for (int i = 0; i < 18; i++) {
			double a = i * Math.PI * 2 / 18;
			level.addParticle(ParticleTypes.CLOUD, at.x + Math.cos(a) * 0.5, at.y + 0.2, at.z + Math.sin(a) * 0.5, Math.cos(a) * 0.22, 0.03,
					Math.sin(a) * 0.22);
		}
		level.addParticle(ParticleTypes.EXPLOSION, at.x, at.y + 0.4, at.z, 0, 0, 0);
	}

	// ---------------------------------------------------------------- the tick

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null) {
			return;
		}
		long now = level.getGameTime();
		ANIMS.entrySet().removeIf(e -> now - e.getValue()[1] > 200 || now < e.getValue()[1]);
		BURSTS.removeIf(t -> now - t.start() > 8);
		IMPACTS.removeIf(t -> now - t.start() > 8);
		DOMES.removeIf(t -> now - t.start() > 18);
		CRATERS.removeIf(t -> now - t.start() > 20);
		FLASHES.removeIf(t -> now - t.start() > 14);
		EXPLOSIONS.removeIf(t -> now - t.start() > 16);
		BOOSTS.removeIf(t -> now - t.start() > 12);
		SHOCKS.removeIf(t -> now - t.start() > 16);
		POLES.removeIf(t -> now - t.start() > t.extra() + 2);
		BLITZES.removeIf(t -> now - t.start() > 15);
		SPANS.removeIf(x -> now - x.start() > (x.kind() == SaiyanKitFxPayload.LIGHTNING ? 7 : x.kind() == SaiyanKitFxPayload.CLAW ? 10 : x.extra() + 10));
		CHUNKS.removeIf(c -> now - c.start() > 26);
		GHOSTS.removeIf(g -> now - g.start() > g.life());
		STANCE.keySet().removeIf(id -> level.getEntity(id) == null);
		for (Player p : level.players()) {
			float[] st = STANCE.get(p.getId());
			boolean on = SaiyanFx.charging(p);
			if (st != null || on) {
				st = st == null ? new float[3] : st;
				if (on && st[1] <= 0.001f) {
					st[2] = now; // a fresh power-up: its one surge starts now (v0.18.2: played once, then held)
				}
				st[0] = st[1];
				st[1] = Mth.clamp(st[1] + (on ? 0.25f : -0.2f), 0f, 1f);
				STANCE.put(p.getId(), st);
			}
			long[] an = ANIMS.get(p.getId());
			if (an != null && an[0] == SaiyanKit.ANIM_FLURRY && now - an[1] < 15) {
				// the silver flurry: he is in three places at once
				double side = now % 2 == 0 ? 0.5 : -0.5;
				Vec3 right = Vec3.directionFromRotation(0f, p.getYRot() + 90f).scale(side * (0.6 + Math.random() * 0.6));
				Vec3 at = p.position().add(right);
				ghost(p.getId(), at, at.add(0, 0.01, 0), p.yBodyRot, 0xE8F0FF, 4, false);
			}
		}
		SHOTS.entrySet().removeIf(e -> now - e.getValue().start() > 60);
		BEAMS.entrySet().removeIf(e -> now - e.getValue().start() > 600); // v0.18.5: up to 10 s charging and 10 s firing
		AIMS.keySet().removeIf(id -> !BEAMS.containsKey(id));
		LOCKS.keySet().removeIf(id -> !AIMS.containsKey(id));
		for (Iterator<Map.Entry<Integer, Trail>> it = TRAILS.entrySet().iterator(); it.hasNext();) {
			Map.Entry<Integer, Trail> e = it.next();
			Trail t = e.getValue();
			Entity ent = level.getEntity(e.getKey());
			if (now <= t.until && ent != null) {
				t.points.addLast(ent.position().add(0, ent.getBbHeight() * 0.55, 0));
				if (t.ghosts && ent instanceof Player pl) {
					ghost(pl.getId(), pl.position(), pl.position().add(0, 0.01, 0), pl.yBodyRot, t.rgb, 8, false);
				}
			}
			if (t.points.size() > 10 || (now > t.until && !t.points.isEmpty())) {
				t.points.pollFirst();
			}
			if (now > t.until && t.points.isEmpty()) {
				it.remove();
			}
		}
		// sparks drawn into a charging Kamehameha (not in his own first-person view: blobs that close to the eye)
		for (Map.Entry<Integer, BeamState> e : BEAMS.entrySet()) {
			if (!(level.getEntity(e.getKey()) instanceof Player p) || e.getValue().fired() >= 0) {
				continue;
			}
			if (p == mc.player && mc.options.getCameraType().isFirstPerson()) {
				continue;
			}
			Vec3 at = chargeOrb(p, 1f);
			for (int i = 0; i < 2; i++) {
				Vec3 from = at.add((Math.random() - 0.5) * 1.8, (Math.random() - 0.5) * 1.8, (Math.random() - 0.5) * 1.8);
				Vec3 v = at.subtract(from).scale(0.18);
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, from.x, from.y, from.z, v.x, v.y, v.z);
			}
		}
	}

	// ---------------------------------------------------------------- the pose's view

	/** How far into the Ki charge's stance this player is, 0..1. */
	static float chargeStance(Player p, float partial) {
		float[] st = STANCE.get(p.getId());
		return st == null ? 0f : Mth.lerp(partial, st[0], st[1]);
	}

	/** Ticks since this player's power-up (V) began, for its one-off wind-up; 0 if none. */
	static float chargeAge(Player p, float partial) {
		float[] st = STANCE.get(p.getId());
		return st == null ? 0f : Math.max(0f, p.level().getGameTime() + partial - st[2]);
	}

	/** Set while an afterimage is drawn: the pose it was left in. */
	private static float[] frozen;

	/** The kit pose running on this player and its age in ticks, or null. */
	static float[] anim(Player p, float partial) {
		if (frozen != null) {
			return frozen[0] == 0f ? null : frozen;
		}
		long[] a = ANIMS.get(p.getId());
		if (a == null) {
			return null;
		}
		return new float[] { a[0], p.level().getGameTime() - a[1] + partial };
	}

	/** v0.18.3: ticks from full charge to the 10 s auto-fire. */
	private static final float OVER_TICKS = com.projecthero.mod.saiyan.kit.SaiyanKitConfig.BEAM_MAX_TOTAL - com.projecthero.mod.saiyan.kit.SaiyanKitConfig.BEAM_FULL_CHARGE;

	/** v0.18.3: how far a charging Kamehameha is held past full, 0..1 (1 = the 10 s auto-fire). */
	static float beamOver(Player p, float partial) {
		BeamState s = BEAMS.get(p.getId());
		return s == null || s.fired() >= 0 ? 0f : Mth.clamp((p.level().getGameTime() - s.start() + partial - s.maxCharge()) / OVER_TICKS, 0f, 1f);
	}

	static boolean beamFiring(Player p) {
		BeamState s = BEAMS.get(p.getId());
		return s != null && s.fired() >= 0;
	}

	static boolean beamCharging(Player p) {
		BeamState s = BEAMS.get(p.getId());
		return s != null && s.fired() < 0;
	}

	/** v0.18.7: the running beam's pose: 0 the Kamehameha's, 1 the Galick Gun's, 2 Final Flash's. */
	public static int beamStyle(Player p) {
		BeamState s = BEAMS.get(p.getId());
		return s == null ? 0 : s.style();
	}

	static float beamAge(Player p, float partial) {
		BeamState s = BEAMS.get(p.getId());
		return s == null ? 0f : p.level().getGameTime() - s.start() + partial;
	}

	/** v0.17.4: ticks since the Kamehameha fired (the first-person thrust and recoil), 0 when not firing. */
	static float beamFireAge(Player p, float partial) {
		BeamState s = BEAMS.get(p.getId());
		return s == null || s.fired() < 0 ? 0f : p.level().getGameTime() - s.fired() + partial;
	}

	/** v0.17.4: how long the Kamehameha fires (ticks). */
	static int beamFireTicks(Player p) {
		BeamState s = BEAMS.get(p.getId());
		return s == null || s.fireTicks() <= 0 ? com.projecthero.mod.saiyan.kit.SaiyanKitConfig.BEAM_FIRE_MIN : s.fireTicks();
	}

	/** v0.18.3: the colour of this player's Kamehameha (the form's). */
	static int beamRgb(Player p) {
		BeamState s = BEAMS.get(p.getId());
		return s == null ? 0x7FD8FF : s.rgb();
	}

	/** v0.18.3: how much a charging Kamehameha flares this player's aura (as a charge level, 0.15 rising to 0.75; 0 when not
	 * charging one, or in Base, where there is no aura to flare). */
	public static float kameShake(Player p, float partial) {
		float t = p.tickCount + partial;
		if (beamCharging(p)) {
			float k = Mth.clamp((beamCharge(p, partial) - 0.6f) / 0.4f, 0f, 1f);
			return k * k * 0.7f * (Mth.sin(t * 7.3f) + 0.5f * Mth.sin(t * 13.1f));
		}
		if (beamFiring(p)) {
			float fa = beamFireAge(p, partial);
			float k = Mth.clamp((beamFireTicks(p) - fa) / 5f, 0f, 1f) * Mth.clamp(fa / 2f, 0f, 1f);
			return 0.35f * k * Mth.sin(t * 9.7f);
		}
		return 0f;
	}

	/**
	 * v0.18.3: light rays streaming out of a charging Kamehameha's ball (user's reference art), turning slowly, longer and brighter as
	 * it fills. {@code reach} is the longest ray's length, {@code w} its width at full charge.
	 */
	static void kameRays(PoseStack pose, Vec3 cam, Vec3 at, float rad, float reach, float w, int rgb, float c, float t) {
		for (int k = 0; k < 9; k++) {
			float spin = k * Mth.TWO_PI / 9f + t * 0.015f + SaiyanKitPose.hash(k * 3 + 1) * 0.5f;
			float tilt = (SaiyanKitPose.hash(k * 7 + 2) - 0.5f) * 2.2f;
			Vec3 dir = new Vec3(Mth.cos(spin) * Mth.cos(tilt), Mth.sin(tilt), Mth.sin(spin) * Mth.cos(tilt));
			float pulse = 0.65f + 0.35f * Mth.sin(t * (0.6f + 0.5f * SaiyanKitPose.hash(k * 5 + 4)) + k * 1.7f);
			float len = reach * (0.45f + 0.55f * SaiyanKitPose.hash(k * 11 + 6)) * (0.35f + 0.65f * c) * pulse;
			SaiyanKitDraw.streak(pose, cam, at.add(dir.scale(rad * 0.8f + len)), at.add(dir.scale(rad * 0.8f)), w * (0.4f + 0.6f * c), rgb, 0.75f,
					(0.25f + 0.5f * c) * pulse);
		}
	}

	public static float kameFlare(Player p) {
		return beamCharging(p) && (SaiyanFx.look(p) != com.projecthero.mod.saiyan.SaiyanLook.BASE || SaiyanFx.kaioken(p)) ? 0.15f + 0.6f * beamCharge(p, 1f) : 0f;
	}

	static float beamCharge(Player p, float partial) {
		BeamState s = BEAMS.get(p.getId());
		return s == null ? 0f : Mth.clamp(beamAge(p, partial) / s.maxCharge(), 0f, 1f);
	}

	private static float side(Player p) {
		return p.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
	}

	/** The Kamehameha's gathering ball: between the cupped hands at his main-hand hip (his own view: low at the screen's edge). */
	static Vec3 chargeOrb(Player p, float partial) {
		Minecraft mc = Minecraft.getInstance();
		if (p == mc.player && mc.options.getCameraType().isFirstPerson()) {
			float yaw = (float) Math.toRadians(p.getViewYRot(partial));
			Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
			Vec3 flat = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
			return p.getEyePosition(partial).add(flat.scale(0.95)).add(right.scale(0.36 * side(p))).add(0, -0.5, 0);
		}
		float by = (float) Math.toRadians(Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot));
		Vec3 right = new Vec3(-Math.cos(by), 0, -Math.sin(by));
		Vec3 fwd = new Vec3(-Math.sin(by), 0, Math.cos(by));
		// v0.18.3: between the hands as the body was posed this frame (model space: px, +y down, -z forward; scaled 15/16, feet at 1.501)
		float[] b = SaiyanKitPose.kameBall(p, p.tickCount + partial);
		if (b != null) {
			double k = 0.9375 / 16.0;
			double up = 0.9375 * (1.501 - b[1] / 16.0) + com.projecthero.mod.client.FlightPoseHelper.bob(p, partial);
			return p.getPosition(partial).add(0, up, 0).add(right.scale(-b[0] * k)).add(fwd.scale(-b[2] * k));
		}
		return p.getPosition(partial).add(0, 0.9, 0).add(right.scale(0.3 * side(p))).add(fwd.scale(0.1));
	}

	// ---------------------------------------------------------------- drawing

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		float t = mc.level.getGameTime() + partial;
		Vec3 cam = ctx.camera().getPosition();
		PoseStack pose = ctx.matrixStack();
		SaiyanKitDraw.buffers = ctx.consumers();

		for (Map.Entry<Integer, BeamState> e : BEAMS.entrySet()) {
			if (mc.level.getEntity(e.getKey()) instanceof Player p && !BeamClashClient.hides(p)) {
				drawBeam(pose, cam, p, e.getValue(), partial, t);
			}
		}
		for (Shot s : SHOTS.values()) {
			float age = t - s.start();
			Vec3 at = s.from().add(s.vel().scale(age));
			float flick = 0.9f + 0.1f * Mth.sin(t * 4.1f + s.start());
			SaiyanKitDraw.orb(pose, cam, at, s.size() * flick, s.rgb(), 1f);
			Vec3 tail = at.subtract(s.vel().scale(Math.min(t - s.born(), 2.2f)));
			SaiyanKitDraw.streak(pose, cam, tail, at, s.size() * 0.95f, s.rgb(), 0.15f, 0.7f);
			SaiyanKitDraw.streak(pose, cam, tail.lerp(at, 0.4), at, s.size() * 0.4f, s.rgb(), 1f, 0.8f);
		}
		for (Timed x : POLES) {
			drawPole(pose, cam, x, t);
		}
		for (Timed x : BLITZES) {
			drawBlitz(pose, cam, x, t);
		}
		for (Timed x : BOOSTS) {
			// rings punched through the air behind him, and a flash where he was
			float age = t - x.start();
			for (int k = 0; k < 3; k++) {
				float w = Mth.clamp((age - k * 1.5f) / 7f, 0f, 1f);
				if (w > 0f && w < 1f) {
					Vec3 at = x.pos().add(x.dir().scale(k * 2.2));
					SaiyanKitDraw.ringFacing(pose, cam, B(), at, x.dir(), 0.6f + (3.2f - k * 0.7f) * (1f - (1f - w) * (1f - w)), 0.3f, r(x.rgb()), g(x.rgb()), b(x.rgb()), 0.8f * (1f - w));
				}
			}
			if (age < 6f) {
				SaiyanKitDraw.glow(pose, cam, x.pos(), 1.4f + age * 0.25f, x.rgb(), 0.8f * (1f - age / 6f));
			}
		}
		for (Timed x : BURSTS) {
			float age = t - x.start();
			float k = Mth.clamp(age / 8f, 0f, 1f);
			float ease = 1f - (1f - k) * (1f - k);
			SaiyanKitDraw.glow(pose, cam, x.pos(), x.size() * (0.9f + 1.1f * ease), x.rgb(), (1f - k) * (1f - k));
			SaiyanKitDraw.shell(pose, cam, G(), x.pos(), x.size() * (0.4f + 1.0f * ease), -1000f, x.rgb(), 0.3f, 0.55f * (1f - k), 2.2f);
		}
		for (Timed i : IMPACTS) {
			drawImpact(pose, cam, i, t);
		}
		for (Timed d : DOMES) {
			float age = t - d.start();
			float grow = Mth.clamp(age / 6f, 0f, 1f);
			float ease = 1f - (1f - grow) * (1f - grow);
			float fade = Mth.clamp(1f - (age - 4f) / 14f, 0f, 1f);
			float rad = d.size() * ease;
			int c = d.rgb();
			SaiyanKitDraw.shell(pose, cam, B(), d.pos(), rad, -0.85f, c, 0.1f, 0.75f * fade, 2.6f);
			SaiyanKitDraw.shell(pose, cam, G(), d.pos(), rad * 0.97f, -0.85f, c, 0.6f, 0.5f * fade, 4.5f);
			if (age > 2f) {
				float k2 = Mth.clamp((age - 2f) / 6f, 0f, 1f);
				SaiyanKitDraw.shell(pose, cam, G(), d.pos(), d.size() * 0.7f * (1f - (1f - k2) * (1f - k2)), -0.85f, c, 0.3f, 0.35f * (1f - k2), 3f);
			}
			if (age < 6f) {
				SaiyanKitDraw.glow(pose, cam, d.pos(), 1.2f + age * 0.35f, c, 0.8f * (1f - age / 6f));
			}
			Vec3 ground = d.pos().add(0, -0.85, 0);
			SaiyanKitDraw.ring(pose, cam, B(), ground, rad * 1.1f, 0.6f, r(c), g(c), b(c), 0.8f * fade);
			SaiyanKitDraw.ring(pose, cam, G(), ground, rad * 1.08f, 0.22f, 1f, 1f, 1f, 0.6f * fade);
			// the shout itself: three fast rings at chest height
			for (int k = 0; k < 3; k++) {
				float w = Mth.clamp((age - k * 1.6f) / 7f, 0f, 1f);
				SaiyanKitDraw.ring(pose, cam, G(), d.pos().add(0, 0.5 - k * 0.45, 0), d.size() * 1.05f * w, 0.16f, 1f, 1f, 1f, 0.55f * (1f - w));
			}
		}
		for (Timed c : CRATERS) {
			float age = t - c.start();
			float k = Mth.clamp(age / 10f, 0f, 1f);
			float a = 1f - Mth.clamp(age / 20f, 0f, 1f);
			Vec3 at = c.pos().add(0, 0.06, 0);
			int col = c.rgb();
			float wide = 1f - (1f - k) * (1f - k);
			SaiyanKitDraw.ring(pose, cam, B(), at, c.size() * (0.3f + 0.9f * wide), 0.45f, r(col), g(col), b(col), 0.8f * a * a);
			SaiyanKitDraw.ring(pose, cam, G(), at, c.size() * (0.3f + 0.88f * wide), 0.16f, 1f, 1f, 1f, 0.6f * a * a);
			SaiyanKitDraw.ring(pose, cam, G(), at, c.size() * (0.2f + 0.6f * wide), 0.14f, r(col), g(col), b(col), 0.45f * a * a);
			if (age < 6f) {
				SaiyanKitDraw.glow(pose, cam, at.add(0, 0.4, 0), 1.2f + c.size() * 0.3f * (age / 6f), col, 0.9f * (1f - age / 6f));
			}
		}
		for (Timed x : EXPLOSIONS) {
			drawExplosion(pose, cam, x, t);
		}
		for (Timed f : FLASHES) {
			float age = t - f.start();
			float rad = age < 3f ? f.size() * 0.45f * (age / 3f) : f.size() * 0.45f;
			float a = age < 3f ? 1f : Mth.clamp(1f - (age - 3f) / 11f, 0f, 1f);
			SaiyanKitDraw.glare(pose, cam, f.pos(), rad * 1.5f, 0xFFF6C0, a);
			SaiyanKitDraw.glare(pose, cam, f.pos(), 1f + rad * 0.5f, 0xFFFFFF, a);
			SaiyanKitDraw.shell(pose, cam, G(), f.pos(), f.size() * 0.95f * (1f - (1f - Mth.clamp(age / 9f, 0f, 1f)) * (1f - Mth.clamp(age / 9f, 0f, 1f))), -1.6f, 0xFFF0B0, 0.4f,
					0.4f * a, 3.5f);
			// rays turning slowly round the source
			for (int k = 0; k < 18; k++) {
				float spin = k * Mth.TWO_PI / 18f + age * 0.02f, up = (SaiyanKitPose.hash(k * 5 + 1) - 0.35f) * 1.5f;
				Vec3 dir = new Vec3(Mth.cos(spin), up, Mth.sin(spin)).normalize();
				float len = rad * (1.1f + 0.9f * SaiyanKitPose.hash(k * 3 + 7));
				SaiyanKitDraw.streak(pose, cam, f.pos().add(dir.scale(len)), f.pos().add(dir.scale(0.3)), 0.28f, 0xFFF3B8, 0.5f, 0.55f * a);
			}
		}
		for (Timed w : SHOCKS) {
			drawShock(pose, cam, w, t);
		}
		for (Span x : SPANS) {
			switch (x.kind()) {
				case SaiyanKitFxPayload.LIGHTNING -> drawLightning(pose, cam, x, t);
				case SaiyanKitFxPayload.CLAW -> drawClaw(pose, cam, x, t);
				case SaiyanKitFxPayload.DRAGON -> drawDragonFist(pose, cam, x, t);
				default -> drawSilverDragon(pose, cam, x, t);
			}
		}
		for (Chunk c : CHUNKS) {
			drawChunk(pose, cam, c, t);
		}
		for (Ghost gh : GHOSTS) {
			drawGhost(mc, pose, cam, gh, t, partial);
		}
		for (Trail tr : TRAILS.values()) {
			drawTrail(pose, cam, tr);
		}
	}

	/** v0.18.5 the Power Pole: red with gold ends, growing overhead, then slammed down ahead (the server's tick 9) and shrunk away. */
	private static void drawPole(PoseStack pose, Vec3 cam, Timed x, float t) {
		float age = t - x.start();
		float end = x.extra();
		if (age > end + 1f) {
			return;
		}
		float slam = com.projecthero.mod.saiyan.kit.SaiyanKitSignature.POWER_POLE_SLAM;
		Vec3 pivot = x.pos().add(0, 1.35, 0).add(x.dir().scale(0.25));
		double reach = x.size();
		double full = Math.sqrt(reach * reach + 1.35 * 1.35);
		double grow = Mth.clamp(age / 5f, 0f, 1f), shrink = Mth.clamp((end - age) / 5f, 0f, 1f);
		double len = 0.8 + (full - 0.8) * (1 - (1 - grow) * (1 - grow)) * shrink;
		// the swing: straight up until just before the slam, then down to the ground ahead in 1.5 ticks
		double down = Math.atan2(reach, -1.35);
		float k = Mth.clamp((age - (slam - 1.5f)) / 1.5f, 0f, 1f);
		double th = down * k * k;
		Vec3 dir = new Vec3(0, Math.cos(th), 0).add(x.dir().scale(Math.sin(th)));
		Vec3 base = pivot.subtract(dir.scale(0.6)), tip = pivot.add(dir.scale(len));
		float a = Mth.clamp((end + 1f - age) / 2f, 0f, 1f);
		int red = x.rgb(), gold = 0xFFC83A;
		SaiyanKitDraw.line(pose, cam, S(), base, tip, 0.085f, 8, r(red), g(red), b(red), a);
		SaiyanKitDraw.line(pose, cam, S(), base.subtract(dir.scale(0.05)), base.add(dir.scale(0.35)), 0.1f, 8, r(gold), g(gold), b(gold), a);
		SaiyanKitDraw.line(pose, cam, S(), tip.subtract(dir.scale(0.35)), tip.add(dir.scale(0.05)), 0.1f, 8, r(gold), g(gold), b(gold), a);
		SaiyanKitDraw.line(pose, cam, G(), base, tip, 0.2f, 6, r(red), g(red), b(red), 0.25f * a);
		if (age >= slam && age < slam + 8f) {
			float w = (age - slam) / 8f;
			Vec3 hit = x.pos().add(x.dir().scale(reach)).add(0, 0.1, 0);
			SaiyanKitDraw.glow(pose, cam, hit, 1.5f + 2.5f * w, gold, 0.9f * (1f - w));
			SaiyanKitDraw.ring(pose, cam, G(), hit, 0.5f + 3f * w, 0.3f, 1f, 0.85f, 0.4f, 0.8f * (1f - w));
		}
	}

	/** v0.18.5 Blitz: a silver line where he went, bright at once, fading over half a second. */
	private static void drawBlitz(PoseStack pose, Vec3 cam, Timed x, float t) {
		float age = t - x.start();
		if (age > 14f) {
			return;
		}
		float a = 1f - age / 14f;
		Vec3 from = x.pos().add(0, 1.0, 0), to = x.dir().add(0, 1.0, 0);
		SaiyanKitDraw.streak(pose, cam, from, to, 0.35f * a + 0.05f, x.rgb(), 0.9f, a);
		SaiyanKitDraw.streak(pose, cam, from, to, 1.1f * a, x.rgb(), 0.2f, 0.35f * a);
		if (age < 4f) {
			SaiyanKitDraw.glow(pose, cam, to, 1.6f, x.rgb(), 1f - age / 4f);
		}
	}

	/** The Silver Kamehameha's tip this moment (eased between the last two the server sent), or null: not a bent beam. */
	private static Vec3 tipOf(int entity, double t) {
		Vec3[] a = AIMS.get(entity);
		if (a == null) {
			return null;
		}
		float k = (float) Mth.clamp(t - AIM_AT.getOrDefault(entity, 0L), 0.0, 1.0);
		return a[0].lerp(a[1], k);
	}

	/** Where a client-side beam stops: the first block on the look line (it passes through creatures, as the server's). */
	private static Vec3[] beamSeg(Player p, float partial, double range) {
		return beamSeg(p, partial, range, null, false);
	}

	/** v0.18.5: along {@code aim} (null = the look), and through blocks if {@code pierce}. */
	private static Vec3[] beamSeg(Player p, float partial, double range, Vec3 aim, boolean pierce) {
		Vec3 look = aim != null ? aim : p.getViewVector(partial);
		Vec3 from = p.getPosition(partial).add(0, p.getEyeHeight() - 0.45, 0).add(look.scale(0.8));
		Vec3 far = from.add(look.scale(range));
		if (pierce) {
			return new Vec3[] { from, far };
		}
		BlockHitResult bhr = p.level().clip(new ClipContext(from, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 end = bhr.getType() == HitResult.Type.MISS ? far : bhr.getLocation();
		return new Vec3[] { from, end };
	}

	private static void drawBeam(PoseStack pose, Vec3 cam, Player p, BeamState s, float partial, float t) {
		int rgb = s.rgb();
		Minecraft mc = Minecraft.getInstance();
		boolean ownFp = p == mc.player && mc.options.getCameraType().isFirstPerson();
		if (s.fired() < 0) {
			if (ownFp) {
				return; // v0.18.3: your own ball is drawn between your first-person hands (SaiyanKitHandFx)
			}
				// v0.18.3: a bright ball cupped between the palms, growing with the charge, in a soft glow that spills over the hands,
			// crackling, light rays streaming out of it
			float charge = Mth.clamp((t - s.start()) / s.maxCharge(), 0f, 1f);
			float born = Mth.clamp((t - s.start() - 2f) / 5f, 0f, 1f);
			float flick = 0.88f + 0.12f * Mth.sin(t * 2.3f) + 0.04f * Mth.sin(t * 7.1f);
			float over = Mth.clamp((t - s.start() - s.maxCharge()) / OVER_TICKS, 0f, 1f); // v0.18.3: held past full it keeps swelling
			float rad = (0.07f + 0.17f * Math.min(1.4f, s.width()) * charge) * (1f + 0.5f * over) * flick * born;
			Vec3 at = chargeOrb(p, partial);
			SaiyanKitDraw.glow(pose, cam, at, rad * 3.4f + 0.2f * born, rgb, (0.35f + 0.5f * charge) * born);
			SaiyanKitDraw.glow(pose, cam, at, rad * 1.7f, 0xFFFFFF, 0.35f * charge * born);
			SaiyanKitDraw.orb(pose, cam, at, rad, rgb, born);
			kameRays(pose, cam, at, rad, 1.1f + 1.6f * charge, 0.07f, rgb, charge * born, t);
			for (int k = 0; k < 3; k++) {
				// sparks jumping off it, each a short life
				float life = (t * 0.25f + SaiyanKitPose.hash(k * 11 + 3)) % 1f;
				int n = (int) (t * 0.25f + SaiyanKitPose.hash(k * 11 + 3));
				float a1 = SaiyanKitPose.hash(n * 7 + k) * Mth.TWO_PI, a2 = (SaiyanKitPose.hash(n * 13 + k) - 0.5f) * 2.4f;
				Vec3 out = new Vec3(Mth.cos(a1) * Mth.cos(a2), Mth.sin(a2), Mth.sin(a1) * Mth.cos(a2));
				SaiyanKitDraw.streak(pose, cam, at.add(out.scale(rad * (1.1f + 1.4f * life))), at.add(out.scale(rad * (1.7f + 2.6f * life))), rad * 0.2f, rgb, 0.9f,
						(1f - life) * charge * born);
			}
			if (born > 0f) {
				// little arcs crawling round the ball
				pose.pushPose();
				pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
				Matrix4f m = pose.last().pose();
				for (int k = 0; k < 3; k++) {
					float ph = t * 0.7f + k * 2.1f;
					Vector3f dir = new Vector3f(Mth.cos(ph), Mth.sin(ph * 1.3f), Mth.sin(ph)).normalize();
					Vector3f aa = SaiyanKitDraw.perp(dir), bb = new Vector3f(dir).cross(aa).normalize();
					SaiyanKitDraw.helix(G(), m, dir, aa, bb, rad * 1.7f, rad * 0.55f, ph, 0.012f, 0.85f, 0.95f, 1f, 0.6f * charge);
				}
				pose.popPose();
			}
			return;
		}
		Vec3 tip = tipOf(p.getId(), t);
		if (tip != null) {
			drawSilver(pose, cam, p, s, partial, t, tip, ownFp);
			return;
		}
		Vec3[] seg = beamSeg(p, partial, s.range(), null, s.pierce());
		if (ownFp) {
			// his own beam: a little further out and lower so it doesn't fill the view
			seg[0] = seg[0].add(p.getViewVector(partial).scale(2.4)).add(0, -0.12, 0);
		}
		Vec3 d = seg[1].subtract(seg[0]);
		float len = (float) d.length();
		if (len < 0.05f) {
			return;
		}
		float age = t - s.fired();
		float grow = Mth.clamp(age / 3f, 0f, 1f);
		float fade = Mth.clamp((s.fireTicks() - age) / 5f, 0f, 1f);
		float width = s.width() * 1.45f * fade * (ownFp ? 0.5f : 1f);
		float reach = len * grow;
		Vec3 dir = d.normalize();
		// a wide glow, the coloured body with waves of energy running down it, a white-hot heart
		int rim = s.edge() != 0 ? s.edge() : rgb;
		SaiyanKitDraw.flow(pose, cam, G(), seg[0], dir, reach, 0.95f * width, 0.05f, t, rim, 0f, s.edge() != 0 ? 0.3f : 0.16f, 1.6f);
		if (s.edge() != 0) {
			// v0.18.5: the rim (Kaioken red, Super gold, God gold...) wrapped round the body
			SaiyanKitDraw.flow(pose, cam, B(), seg[0], dir, reach, 0.74f * width, 0.08f, t + 0.9f, rim, 0.1f, 0.55f, 1.2f);
		}
		SaiyanKitDraw.flow(pose, cam, B(), seg[0], dir, reach, 0.62f * width, 0.1f, t, rgb, 0.05f, 0.62f, 1.1f);
		SaiyanKitDraw.flow(pose, cam, B(), seg[0], dir, reach, 0.44f * width, 0.12f, t + 1.7f, rgb, 0.45f, 0.6f, 0.9f);
		SaiyanKitDraw.flow(pose, cam, B(), seg[0], dir, reach, 0.28f * width, 0.14f, t + 0.6f, rgb, 1f, 0.95f, 0.5f);
		// sheets of Ki torn back along the beam
		Vector3f u = SaiyanKitDraw.perp(SaiyanKitDraw.f(dir));
		Vec3 uu = new Vec3(u.x, u.y, u.z), vv = dir.cross(uu);
		for (int k = 0; k < 14; k++) {
			float run = (t * (1.5f + SaiyanKitPose.hash(k) * 1.2f) + SaiyanKitPose.hash(k * 9 + 2) * 40f) % Math.max(2f, len);
			if (run > reach || ownFp && run < 2.5f) {
				continue;
			}
			float ph = k * 2.4f + t * 0.25f;
			Vec3 off = uu.scale(Math.cos(ph)).add(vv.scale(Math.sin(ph))).scale(0.68 * width);
			Vec3 head = seg[0].add(dir.scale(run)).add(off);
			SaiyanKitDraw.streak(pose, cam, head.subtract(dir.scale(Math.min(run, 2.2))), head, 0.09f * width, rgb, 0.55f, 0.8f * fade);
		}
		float boil = 0.88f + 0.12f * Mth.sin(t * 4.7f);
		Vec3 end = seg[0].add(dir.scale(Math.max(0, reach - 0.2f * width)));
		SaiyanKitDraw.orb(pose, cam, end, 0.8f * width * boil, rgb, fade);
		SaiyanKitDraw.glow(pose, cam, end, 2.4f * width * boil, rgb, 0.55f * fade);
		for (int k = 0; k < 10; k++) {
			// spray where it strikes, thrown back toward the shooter
			float life = (t * 0.16f + SaiyanKitPose.hash(k * 13 + 5)) % 1f, ph = SaiyanKitPose.hash(k * 7 + (int) (t * 0.16f + SaiyanKitPose.hash(k * 13 + 5)) * 31) * Mth.TWO_PI;
			Vec3 out = uu.scale(Math.cos(ph)).add(vv.scale(Math.sin(ph))).subtract(dir.scale(0.35)).normalize();
			SaiyanKitDraw.streak(pose, cam, end.add(out.scale((0.5 + 1.2 * life) * width)), end.add(out.scale((0.9 + 2.2 * life) * width)), 0.1f * width, rgb, 0.6f, (1f - life) * fade);
		}
		if (!ownFp) {
			SaiyanKitDraw.orb(pose, cam, seg[0], 0.5f * width, rgb, fade);
			SaiyanKitDraw.ringFacing(pose, cam, G(), seg[0].add(dir.scale(0.5)), dir, (0.7f + 0.5f * ((t * 0.2f) % 1f)) * width, 0.16f * width, r(rgb), g(rgb), b(rgb),
					0.6f * fade * (1f - (t * 0.2f) % 1f));
		}
		if (Math.random() < 0.6) {
			mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, (Math.random() - 0.5) * 0.6, Math.random() * 0.4,
					(Math.random() - 0.5) * 0.6);
		}
	}

	/**
	 * v0.18.5 the Silver Kamehameha, bent: the same curve the server hurts along ({@link SaiyanKitSignature#silverPath}), from the hands
	 * along the look round to the tip, drawn piece by piece and stopped by the first block; a silver lock-on ring turns on the target.
	 */
	private static void drawSilver(PoseStack pose, Vec3 cam, Player p, BeamState s, float partial, float t, Vec3 tip, boolean ownFp) {
		int rgb = s.rgb();
		Vec3 look = p.getViewVector(partial);
		Vec3 from = beamSeg(p, partial, 1.0)[0];
		if (ownFp) {
			from = from.add(look.scale(2.4)).add(0, -0.12, 0);
		}
		int n = com.projecthero.mod.saiyan.kit.SaiyanKitSignature.SILVER_SEGMENTS + 4;
		Vec3[] path = com.projecthero.mod.saiyan.kit.SaiyanKitSignature.silverPath(from, look, tip, n);
		int last = n;
		for (int i = 0; i < n; i++) {
			BlockHitResult bhr = p.level().clip(new ClipContext(path[i], path[i + 1], ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			if (bhr.getType() != HitResult.Type.MISS) {
				path[i + 1] = bhr.getLocation();
				last = i + 1;
				break;
			}
		}
		float age = t - s.fired();
		float grow = Mth.clamp(age / 3f, 0f, 1f);
		float fade = Mth.clamp((s.fireTicks() - age) / 5f, 0f, 1f);
		float width = s.width() * 1.45f * fade * (ownFp ? 0.5f : 1f);
		int rim = s.edge() != 0 ? s.edge() : rgb;
		int shown = Math.max(1, Math.round(last * grow));
		Vec3 end = path[shown];
		for (int i = 0; i < shown; i++) {
			Vec3 d = path[i + 1].subtract(path[i]);
			float len = (float) d.length();
			if (len < 0.01f) {
				continue;
			}
			Vec3 dir = d.normalize();
			float l = len + 0.08f; // a hair of overlap so the joints don't show
			float ph = t + i * 0.37f;
			SaiyanKitDraw.flow(pose, cam, G(), path[i], dir, l, 0.95f * width, 0.05f, ph, rim, 0f, 0.3f, 1.6f);
			SaiyanKitDraw.flow(pose, cam, B(), path[i], dir, l, 0.74f * width, 0.08f, ph + 0.9f, rim, 0.1f, 0.5f, 1.2f);
			SaiyanKitDraw.flow(pose, cam, B(), path[i], dir, l, 0.5f * width, 0.11f, ph + 1.7f, rgb, 0.4f, 0.65f, 0.9f);
			SaiyanKitDraw.flow(pose, cam, B(), path[i], dir, l, 0.28f * width, 0.14f, ph + 0.6f, rgb, 1f, 0.95f, 0.5f);
		}
		// silver motes streaming along the bend
		for (int k = 0; k < 10; k++) {
			float run = (t * 0.06f * (1f + SaiyanKitPose.hash(k)) + SaiyanKitPose.hash(k * 9 + 2)) % 1f;
			int i = Math.min(shown - 1, (int) (run * shown));
			float f = run * shown - i;
			Vec3 at = path[i].lerp(path[i + 1], f);
			Vec3 dir = path[i + 1].subtract(path[i]).normalize();
			SaiyanKitDraw.streak(pose, cam, at.subtract(dir.scale(1.2)), at, 0.08f * width, 0xFFFFFF, 0.8f, 0.7f * fade);
		}
		float boil = 0.88f + 0.12f * Mth.sin(t * 4.7f);
		SaiyanKitDraw.orb(pose, cam, end, 0.8f * width * boil, rgb, fade);
		SaiyanKitDraw.glow(pose, cam, end, 2.4f * width * boil, rgb, 0.55f * fade);
		if (!ownFp) {
			SaiyanKitDraw.orb(pose, cam, path[0], 0.5f * width, rgb, fade);
		}
		if (Math.random() < 0.6) {
			Minecraft.getInstance().level.addParticle(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, (Math.random() - 0.5) * 0.6, Math.random() * 0.4,
					(Math.random() - 0.5) * 0.6);
		}
		// the lock-on: a silver ring turning round the target's feet and a smaller one at its chest, facing the viewer
		int id = LOCKS.getOrDefault(p.getId(), -1);
		if (id >= 0 && Minecraft.getInstance().level.getEntity(id) instanceof net.minecraft.world.entity.LivingEntity e && e.isAlive()) {
			Vec3 feet = e.getPosition(partial).add(0, 0.05, 0);
			float rad = e.getBbWidth() * 0.9f + 0.35f;
			float pulse = 0.5f + 0.5f * Mth.sin(t * 0.5f);
			SaiyanKitDraw.ring(pose, cam, G(), feet, rad * (1f + 0.12f * pulse), 0.09f, 0.92f, 0.95f, 1f, 0.75f * fade);
			Vec3 chest = feet.add(0, e.getBbHeight() * 0.55, 0);
			Vec3 face = cam.subtract(chest);
			SaiyanKitDraw.ringFacing(pose, cam, G(), chest, face.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : face.normalize(), rad * 0.75f, 0.05f,
					0.92f, 0.95f, 1f, (0.3f + 0.35f * pulse) * fade);
		}
	}

	private static void drawImpact(PoseStack pose, Vec3 cam, Timed i, float t) {
		float age = t - i.start();
		float k = Mth.clamp(age / 8f, 0f, 1f);
		float ease = 1f - (1f - k) * (1f - k);
		float s = i.size() * (0.4f + 0.9f * ease);
		float a = (1f - k) * (1f - k);
		int rgb = i.rgb();
		Vec3 view = cam.subtract(i.pos());
		double near = Math.max(0.1, view.length());
		Vec3 at = i.pos().add(view.scale(Math.min(0.45, near * 0.25) / near)); // in front of the body it struck
		float close = (float) Mth.clamp((near - 0.8) / 2.0, 0.15, 1.0); // gentler right in front of the eye
		SaiyanKitDraw.glow(pose, cam, at, (0.45f + 0.5f * s) * (0.5f + 0.5f * close), rgb, a * close);
		if (i.size() > 1f) {
			SaiyanKitDraw.ringFacing(pose, cam, G(), at, view.normalize(), s * 1.05f, 0.14f * i.size(), r(rgb), g(rgb), b(rgb), 0.8f * a * close);
		}
		java.util.Random rnd = new java.util.Random((long) (i.pos().x * 31 + i.pos().y * 17 + i.pos().z * 7));
		for (int n = 0; n < 8; n++) {
			Vec3 dir = new Vec3(rnd.nextFloat() - 0.5f, rnd.nextFloat() - 0.4f, rnd.nextFloat() - 0.5f).normalize();
			float far = 0.7f + rnd.nextFloat() * 0.7f;
			SaiyanKitDraw.streak(pose, cam, at.add(dir.scale(s * far * (0.15 + 0.6 * ease))), at.add(dir.scale(s * far)), 0.045f * (0.6f + 0.4f * i.size()), rgb, 0.65f, a * close);
		}
	}

	private static void drawGhost(Minecraft mc, PoseStack pose, Vec3 cam, Ghost gh, float t, float partial) {
		float k = Mth.clamp((t - gh.start()) / gh.life(), 0f, 1f);
		if (gh.from().distanceToSqr(gh.to()) > 0.01 && k < 0.45f) {
			SaiyanKitDraw.streak(pose, cam, gh.from().add(0, 1, 0), gh.to().add(0, 1, 0), 0.14f, gh.rgb(), 0.6f, (1f - k / 0.45f) * 0.7f);
		}
		boolean own = mc.player != null && mc.player.getId() == gh.entity() && mc.options.getCameraType().isFirstPerson();
		if (k >= 1f || own && gh.from().add(0, 1, 0).distanceToSqr(cam) < 2.6 || !(mc.level.getEntity(gh.entity()) instanceof AbstractClientPlayer p)
				|| !(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer pr)) {
			return;
		}
		int alpha = Math.round(GhostCopies.ALPHA * (1f - k) * 255f);
		if (alpha < 8) {
			return;
		}
		int rgb = (Math.round(Mth.lerp(0.5f, 1f, r(gh.rgb())) * 255f) << 16) | (Math.round(Mth.lerp(0.5f, 1f, g(gh.rgb())) * 255f) << 8)
				| Math.round(Mth.lerp(0.5f, 1f, b(gh.rgb())) * 255f);
		int color = (alpha << 24) | rgb;
		ResourceLocation skin = p.getSkin().texture();
		boolean armour = GhostArmour.wearsAny(p);
		pose.pushPose();
		pose.translate(gh.from().x - cam.x, gh.from().y - cam.y, gh.from().z - cam.z);
		if (gh.squeeze()) {
			// Instant Transmission: drawn up into a thin line and gone
			float thin = (1f - k) * (1f - k);
			pose.scale(thin, 1f + 0.5f * k, thin);
		}
		pose.mulPose(Axis.YP.rotationDegrees(180f - gh.yaw()));
		pose.scale(-0.9375f, -0.9375f, 0.9375f);
		pose.translate(0f, -1.501f, 0f);
		float age = p.tickCount + partial;
		float[] held = { gh.anim(), gh.animAge() };
		GhostCopies.add(pose, (ps, pass, out) -> {
			PlayerModel<AbstractClientPlayer> model = pr.getModel();
			model.attackTime = 0f;
			model.riding = false;
			model.young = false;
			model.crouching = false;
			frozen = held;
			try {
				model.setupAnim(p, gh.limb(), gh.limbSpeed(), age, gh.head(), gh.pitch());
				model.renderToBuffer(ps, out.getBuffer(pass.type(skin)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
				if (armour) {
					GhostArmour.render(pr, p, ps, out, pass::type, color, gh.limb(), gh.limbSpeed(), age, gh.head(), gh.pitch(), partial);
				}
			} finally {
				frozen = null;
			}
		});
		pose.popPose();
	}

	/** A form begins: two rings tear out along the ground and streaks of Ki stand up round him. Ultra Instinct's is one calm ripple. */
	private static void drawShock(PoseStack pose, Vec3 cam, Timed w, float t) {
		float age = t - w.start();
		int c = w.rgb();
		Vec3 at = w.pos().add(0, 0.06, 0);
		boolean calm = w.extra() == 1;
		float k = Mth.clamp(age / (calm ? 15f : 8f), 0f, 1f);
		float out = 1f - (1f - k) * (1f - k);
		SaiyanKitDraw.ring(pose, cam, G(), at, w.size() * 1.15f * out, calm ? 0.25f : 0.6f, r(c), g(c), b(c), 0.7f * (1f - k));
		SaiyanKitDraw.ring(pose, cam, G(), at.add(0, 0.02, 0), w.size() * (calm ? 0.7f : 1.15f) * out, 0.12f, 1f, 1f, 1f, 0.8f * (1f - k));
		if (calm) {
			return;
		}
		float k2 = Mth.clamp((age - 3f) / 10f, 0f, 1f);
		SaiyanKitDraw.ring(pose, cam, G(), at, w.size() * 1.4f * k2, 0.25f, r(c), g(c), b(c), 0.45f * (1f - k2));
		for (int i = 0; i < 14; i++) {
			float a = i * Mth.TWO_PI / 14f + SaiyanKitPose.hash(i + (int) w.start()) * 0.4f;
			float h = (1.4f + 2.2f * SaiyanKitPose.hash(i * 7 + 3)) * Mth.sin(Math.min(1f, age / 11f) * Mth.PI);
			float d = 0.9f + w.size() * 0.55f * out;
			Vec3 foot = at.add(Mth.cos(a) * d, 0, Mth.sin(a) * d);
			SaiyanKitDraw.streak(pose, cam, foot.add(Mth.cos(a) * 0.35 * h, h, Mth.sin(a) * 0.35 * h), foot, 0.11f, c, 0.35f, 0.75f * (1f - k2));
		}
	}

	/** A jagged bolt that jumps to a new shape every tick, with a side branch. */
	private static void drawLightning(PoseStack pose, Vec3 cam, Span x, float t) {
		float a = Mth.clamp(1f - (t - x.start()) / 7f, 0f, 1f);
		java.util.Random rnd = new java.util.Random(x.seed() * 31L + (long) t);
		Vec3 d = x.b().subtract(x.a());
		int n = Math.max(4, (int) (d.length() * 2.5));
		Vec3 prev = x.a();
		for (int i = 1; i <= n; i++) {
			double off = i == n ? 0.0 : 0.28;
			Vec3 next = x.a().add(d.scale(i / (double) n)).add((rnd.nextDouble() - 0.5) * off * 2, (rnd.nextDouble() - 0.5) * off * 2, (rnd.nextDouble() - 0.5) * off * 2);
			bolt(pose, cam, prev, next, 0.035f * a, a);
			if (i == n / 2) {
				Vec3 fork = next.add((rnd.nextDouble() - 0.5) * 1.4, (rnd.nextDouble() - 0.2) * 1.2, (rnd.nextDouble() - 0.5) * 1.4);
				bolt(pose, cam, next, fork, 0.02f * a, a * 0.8f);
			}
			prev = next;
		}
	}

	private static void bolt(PoseStack pose, Vec3 cam, Vec3 a, Vec3 z, float w, float alpha) {
		SaiyanKitDraw.line(pose, cam, S(), a, z, w, 4, 0.95f, 0.98f, 1f, 1f);
		SaiyanKitDraw.line(pose, cam, G(), a, z, w * 2.2f, 5, 0.45f, 0.75f, 1f, 0.3f * alpha);
		SaiyanKitDraw.glow(pose, cam, z, w * 7f, 0x73BFFF, 0.3f * alpha);
	}

	/** Super Saiyan 4's rake: four curved red gashes that tear across, white-hot at first. */
	private static void drawClaw(PoseStack pose, Vec3 cam, Span x, float t) {
		float age = t - x.start();
		float sweep = Mth.clamp(age / 2.2f, 0f, 1f);
		float fade = Mth.clamp((10f - age) / 6f, 0f, 1f);
		Vec3 look = x.b().normalize();
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 up = right.cross(look).normalize();
		float hot = Mth.clamp(1f - age / 4f, 0f, 1f);
		pose.pushPose();
		Vec3 o = x.a().subtract(look.scale(0.45)).subtract(cam);
		pose.translate(o.x, o.y, o.z);
		Matrix4f m = pose.last().pose();
		for (int hand = 0; hand < 2; hand++) {
			if (x.extra() != 2 && x.extra() != hand) {
				continue;
			}
			double side = hand == 0 ? 1 : -1; // the right hand rakes from upper right to lower left
			for (int claw = 0; claw < 4; claw++) {
				double gap = (claw - 1.5) * 0.24 * x.size();
				Vector3f p0 = null, p1 = null;
				int n = 14;
				for (int i = 0; i <= n; i++) {
					float k = i / (float) n * sweep;
					double along = (0.5 - k) * 1.9 * x.size(), bow = Math.sin(k * Math.PI) * 0.24 * x.size();
					// along the diagonal, bowed toward him, the four side by side
					Vec3 mid = right.scale(side * (along * 0.75 - gap * 0.6)).add(up.scale(along * 0.75 + gap * 0.6)).subtract(look.scale(bow));
					double w = 0.062 * x.size() * Math.sin(Math.max(0.02, k) * Math.PI) * fade;
					Vec3 across = right.scale(side * -w).add(up.scale(w));
					Vector3f q0 = SaiyanKitDraw.f(mid.add(across)), q1 = SaiyanKitDraw.f(mid.subtract(across));
					if (p0 != null) {
						SaiyanKitDraw.quad(S(), m, p0, p1, q1, q0, 1f, 0.16f + 0.84f * hot, 0.1f + 0.85f * hot, 0.95f * fade);
					}
					p0 = q0;
					p1 = q1;
				}
			}
		}
		pose.popPose();
		SaiyanKitDraw.glow(pose, cam, x.a().subtract(look.scale(0.4)), 0.8f * x.size() * (0.6f + sweep), 0xFF4026, 0.35f * hot);
	}

	/** The Dragon Fist: out of the fist, weaving round the line of the punch, and away. */
	private static void drawDragonFist(PoseStack pose, Vec3 cam, Span x, float t) {
		float age = t - x.start();
		Vec3 d = x.b().subtract(x.a());
		double len = Math.max(2.0, d.length());
		Vec3 dir = d.normalize();
		Vector3f u = SaiyanKitDraw.perp(SaiyanKitDraw.f(dir));
		Vec3 uu = new Vec3(u.x, u.y, u.z), vv = dir.cross(uu);
		double life = x.extra();
		// a burst of speed that eases off but never stops: he soars on, up and away, thinning out
		double head = len * 1.2 * (1.0 - Math.exp(-age / (life * 0.42))) + age * 0.22;
		double past = Math.max(0.0, head - len);
		float fade = Mth.clamp((float) ((life + 6 - age) / 10.0), 0f, 1f);
		SaiyanDragon.draw(pose, cam, s -> {
			double wide = Math.min(1.0, Math.max(0.0, s) / 3.0) * x.size() * 0.75;
			double over = Math.max(0.0, s - len * 0.9);
			return x.a().add(dir.scale(s)).add(uu.scale(Math.cos(s * 0.75 - age * 0.3) * wide)).add(vv.scale(Math.sin(s * 0.75 - age * 0.3) * wide)).add(0, over * over * 0.07, 0);
		}, head, 11.0 - Math.min(4.0, past * 0.6), (float) x.size() * 0.42f, SaiyanDragon.GOLD, fade, t);
		if (age < 6f) {
			SaiyanKitDraw.glow(pose, cam, x.a().add(dir.scale(0.9)), 0.9f + age * 0.3f, 0xFFD966, 0.8f * (1f - age / 6f));
			SaiyanKitDraw.ringFacing(pose, cam, G(), x.a().add(dir.scale(1.2)), dir, 0.5f + age * 0.4f, 0.3f, 1f, 0.8f, 0.35f, 0.7f * (1f - age / 6f));
		}
		if (Math.random() < 0.7 && head < len + 2) {
			sparks(x.a().add(dir.scale(Math.max(0, head - Math.random() * 4))), 0xFFC832, 2, 0.15);
		}
	}

	/** The Silver Dragon Flash: the dragon uncoils round him, climbing, as the shout goes out. */
	private static void drawSilverDragon(PoseStack pose, Vec3 cam, Span x, float t) {
		float age = t - x.start();
		float life = x.extra();
		float fade = Mth.clamp((life + 4 - age) / 9f, 0f, 1f);
		SaiyanDragon.draw(pose, cam, s -> {
			double rad = 1.5 + s * 0.17;
			double a = s * 0.62;
			return x.a().add(Math.cos(a) * rad, 0.3 + s * 0.2, Math.sin(a) * rad);
		}, 23.0 * Math.sin(Math.min(1f, age / (life * 0.8f)) * Math.PI / 2), 12.0, 0.42f, SaiyanDragon.SILVER, fade, t);
	}

	/** One block of Earth Breaker's wave: up with a tilt as the ring passes under it, then back where it belongs. */
	private static void drawChunk(PoseStack pose, Vec3 cam, Chunk c, float t) {
		float k = (t - c.start() - c.delay()) / 9f;
		if (k <= 0f || k >= 1f) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		float up = Mth.sin(k * Mth.PI);
		pose.pushPose();
		pose.translate(c.x() - cam.x, c.y() - cam.y + up * c.height() + 0.01, c.z() - cam.z);
		pose.mulPose(Axis.YP.rotationDegrees(c.yaw()));
		pose.mulPose(Axis.ZP.rotationDegrees(-c.tilt() * up));
		pose.mulPose(Axis.YP.rotationDegrees(-c.yaw()));
		pose.translate(-0.5, 0, -0.5);
		int light = net.minecraft.client.renderer.LevelRenderer.getLightColor(mc.level, c.pos().above());
		int tint = mc.getBlockColors().getColor(c.state(), mc.level, c.pos(), 0);
		var model = mc.getBlockRenderer().getBlockModel(c.state());
		mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), SaiyanKitDraw.buffers.getBuffer(net.minecraft.client.renderer.Sheets.cutoutBlockSheet()), c.state(), model,
				r(tint), g(tint), b(tint), light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}

	private static void drawTrail(PoseStack pose, Vec3 cam, Trail tr) {
		Vec3 prev = null;
		int i = 0, n = tr.points.size();
		for (Vec3 pt : tr.points) {
			if (prev != null) {
				float a = (i / (float) n) * 0.6f;
				SaiyanKitDraw.line(pose, cam, G(), prev, pt, 0.04f + 0.1f * i / n, 8, r(tr.rgb), g(tr.rgb), b(tr.rgb), a * 0.35f);
				SaiyanKitDraw.line(pose, cam, G(), prev, pt, 0.02f + 0.04f * i / n, 6, r(tr.rgb), g(tr.rgb), b(tr.rgb), a * 0.7f);
			}
			prev = pt;
			i++;
		}
	}

	/** The Kamehameha's roar: loops on the shooter while the beam fires, fading in and out (quiet). */
	private static final class BeamLoop extends AbstractTickableSoundInstance {
		private final Entity shooter;
		private int fade;

		BeamLoop(Entity shooter, float pitch) {
			super(SaiyanKitSounds.BEAM_LOOP, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
			this.shooter = shooter;
			this.looping = true;
			this.delay = 0;
			this.volume = 0.01f;
			this.pitch = pitch;
			this.x = shooter.getX();
			this.y = shooter.getY() + 1.2;
			this.z = shooter.getZ();
		}

		@Override
		public void tick() {
			BeamState s = BEAMS.get(shooter.getId());
			boolean live = shooter.isAlive() && s != null && s.fired() >= 0;
			fade = live ? Math.min(4, fade + 1) : fade - 1;
			if (fade < 0) {
				stop();
				return;
			}
			this.volume = 0.6f * fade / 4f;
			this.x = shooter.getX();
			this.y = shooter.getY() + 1.2;
			this.z = shooter.getZ();
		}
	}

}
