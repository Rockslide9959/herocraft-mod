package com.projecthero.mod.sentry;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.sentry.data.SentryState;
import com.projecthero.mod.sentry.network.SentryFxPayload;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.5: <b>the Void takes over</b> at 100 Void. The body is not the player's any more:
 * <ul>
 *   <li>The Void flies it on its own and attacks <b>everything living</b> around it -- mobs, players, squadmates and pets (user
 *   decision) -- with the Void kit at full strength ({@link VoidMoves}) and its own fists, but (moveset 2, user: "when the void takes
 *   control only make him attack once every 2 seconds with an ability or an M1"; v0.18.11: every 1.2 s) never more than one attack at a time: one shared
 *   cooldown for every move and fist swing ({@link SentryConfig#TAKEOVER_ATTACK_INTERVAL}). Rework 2 (2026-11-17): it rises 50
 *   blocks above the ground and hangs there looking down at the world it is eating ({@link #hover}); it comes down -- slowly -- only for
 *   players and strong enemies ({@link #isStrong}) within 64 ({@link #engage}), and goes back up when there are none. Weak mobs are left
 *   to the spreading destruction (void damage every second). It flies by direct steering and never gets stuck: walls in its way and
 *   dead ends are decayed ({@link #steer}), and it climbs out of its own crater before crossing to a target up on the ground. Kills are
 *   absorbed.</li>
 *   <li><b>v0.18.11: it can't be killed</b> (only {@code /kill}). Nothing lowers its health and falling out of the world lifts it back up; a big
 *   hit staggers it for 3 s ({@link #struck}). The one way to beat it is its <b>control</b> of the body ({@code SentryState.grip}, 100 .. 0,
 *   shown to everybody near as a boss bar): at 0 the player is back.</li>
 *   <li>It eats the world ({@link VoidMatter}); the sky goes dark and the clock shows midnight near it (client only).</li>
 *   <li>Getting control back: nothing for the first 30 s; then the Shame Rooms mind screen ({@link ShameRooms}) -- three rooms, each
 *   worth a third of its control; a failed one sends you back a room and adds 20 s. Other players can reach you: holding right click on the
 *   body with an empty hand drains its control ({@link #help}), twice as fast while it is staggered. Daylight weakens it, night strengthens it.</li>
 *   <li>No control left throws the Void out: a golden flash, the kneel, Void 40, Let It Out locked for 5 minutes, half health at most, and the
 *   eaten world comes back. After 10 minutes of it its control runs out by itself. Logging out, a server stop or another dimension don't end
 *   it ({@link #suspend}, {@link #resume}, {@link #changedWorld}): the world left behind heals, and it goes on with the control it had.</li>
 * </ul>
 * The player's keys are dead meanwhile ({@code SentryAbilityManager}), his own clicks are refused ({@code SentryMod}), and his client
 * pulls the camera out behind the body. Session data (the brain) is keyed by player id only and cleared on server stop.
 */
public final class VoidTakeover {
	/** Why a takeover ended. */
	public enum End {
		/** FORCED: something bigger takes him out of it (the Trials of Ares). */
		WON, DIED, FORCED, REVOKED, COMMAND
	}

	/** What the Void is doing (tests, the camera): rising / hanging over the destruction, or down fighting a strong target. */
	public enum Mode {
		HOVER, ENGAGE
	}

	/** What the Void remembers between ticks. */
	static final class Brain {
		final Map<String, Long> ready = new HashMap<>();
		long nextLook;
		long nextSwing;
		long nextWander;
		Vec3 wanderTo;
		UUID helper;
		long helpedAt;
		/** The last move it used (tests). */
		String lastMove;
		int hits;
		/** Moveset 2: the one shared attack cooldown (a Void move or a fist), and when each attack went (tests; the last 64). */
		long nextAttack;
		final java.util.ArrayDeque<Long> attacks = new java.util.ArrayDeque<>();
		/** The last attack was a fist (up close it alternates fists and moves). */
		boolean lastWasFist;
		// rework 2: hovering, drifting, unsticking
		Mode mode = Mode.HOVER;
		/** The point (x/z) it hangs over; drifts slowly toward players / villages. */
		Vec3 anchor;
		double orbit;
		float lookYaw = Float.NaN;
		double hoverY = Double.NaN;
		Vec3 lastPos;
		long lastProgressAt;
		long nextCarve;
		long nextAheadCarve;
		/** How many times it decayed its way out (tests). */
		int unsticks;
		int carved;
		// v0.18.11: control, staggering
		/** Everybody near sees its control (the owner has his own bar); made on the first tick. */
		net.minecraft.server.level.ServerBossEvent bar;
		/** Helper -> the last click that counted. */
		final Map<UUID, Long> clicks = new HashMap<>();
		/** Attacker entity id -> {when, how hard}: like vanilla's hurt time, only what is above the last hit counts within half a second. */
		final Map<Integer, float[]> hurts = new HashMap<>();
		final java.util.ArrayDeque<float[]> pain = new java.util.ArrayDeque<>();
		long lastFlash;
	}

	private static final Map<UUID, Brain> BRAINS = new ConcurrentHashMap<>();

	/**
	 * The takeover's own per-move cooldowns (ticks), separate from the player's -- and on top of the one shared attack cooldown
	 * ({@link SentryConfig#TAKEOVER_ATTACK_INTERVAL}: a Void move or a fist alike).
	 */
	private static final Map<String, Integer> COOLDOWNS = Map.of(
			SentryAbilityManager.TENDRIL_FIELD, SentryConfig.FIELD_COOLDOWN,
			SentryAbilityManager.TENDRIL_LASH, 40,
			SentryAbilityManager.ERASE, 240,
			SentryAbilityManager.SHADOW_POOL, 200,
			SentryAbilityManager.SWALLOW, 300,
			SentryAbilityManager.NIGHTMARE, 400,
			SentryAbilityManager.BLOT_OUT, 300,
			SentryAbilityManager.SHADOW_CLONES, 600,
			SentryAbilityManager.SHADOW_ECLIPSE, 1200);

	private VoidTakeover() {
	}

	static void clearSessionState() {
		BRAINS.values().forEach(VoidTakeover::hideBar);
		BRAINS.clear();
	}

	private static void hideBar(Brain b) {
		if (b.bar != null) {
			b.bar.removeAllPlayers();
			b.bar = null;
		}
	}

	/** The brain goes, and its bar off everybody's screen. */
	private static void dropBrain(UUID id) {
		Brain b = BRAINS.remove(id);
		if (b != null) {
			hideBar(b);
		}
	}

	static Brain brain(ServerPlayer p) {
		return BRAINS.computeIfAbsent(p.getUUID(), k -> new Brain());
	}

	/** The last move the Void used for this player (tests). */
	public static String lastMove(ServerPlayer p) {
		Brain b = BRAINS.get(p.getUUID());
		return b == null ? null : b.lastMove;
	}

	/** When each of the Void's attacks went this takeover (game times, the last 64; tests). */
	public static java.util.List<Long> attackTimes(ServerPlayer p) {
		Brain b = BRAINS.get(p.getUUID());
		return b == null ? java.util.List.of() : new java.util.ArrayList<>(b.attacks);
	}

	/** How many hits the Void has landed this takeover (tests). */
	public static int hits(ServerPlayer p) {
		Brain b = BRAINS.get(p.getUUID());
		return b == null ? 0 : b.hits;
	}

	/** Whom the Void may hurt: everything living -- squadmates and pets too -- but never the body itself, a spectator or a creative player. */
	public static boolean canHit(ServerPlayer owner, Entity target) {
		return target != owner && HeroTargets.canHarm(null, target);
	}

	// ---------------------------------------------------------------- begin / end

	/** The Void reached 100: it takes the body (not for creative players, nor inside spawn protection). True if it began. */
	public static boolean tryBegin(ServerPlayer p) {
		SentryState s = Sentry.state(p);
		if (!s.hasPower || s.inTakeover() || !p.isAlive() || p.isSpectator() || Sentry.free(p) || SentryReform.reforming(p)) {
			return false;
		}
		if (p.getServer() != null && p.getServer().isUnderSpawnProtection(p.serverLevel(), p.blockPosition(), p)) {
			SentryState n = s.copy();
			n.voidLevel = Math.min(n.voidLevel, SentryConfig.VOID_MAX - 1f);
			Sentry.save(p, n);
			Sentry.say(p, "message.projecthero.sentry.spawn_held", ChatFormatting.DARK_GRAY);
			return false;
		}
		begin(p);
		return true;
	}

	/** Starts a takeover outright (the command, the tests). */
	public static void begin(ServerPlayer p) {
		long now = p.level().getGameTime();
		SentryStrikes.stop(p);
		SentryMoves.forget(p.getUUID());
		SentryFlight.stop(p);
		SentryState n = Sentry.state(p).copy();
		n.takeoverStart = Math.max(1L, now);
		n.voidLevel = SentryConfig.VOID_MAX;
		if (!n.voidForm) {
			n.formChangedAt = now;
		}
		n.voidForm = true;
		n.letOutTrialStart = 0L;
		n.sunTrialStart = 0L;
		n.kneelUntil = 0L;
		n.flying = false;
		n.calming = false;
		n.beamStart = 0L;
		n.sunsStart = 0L;
		n.room = 0;
		n.roomStartedAt = n.takeoverStart + SentryConfig.MIND_DELAY_TICKS;
		n.mindLockedUntil = n.takeoverStart + SentryConfig.MIND_DELAY_TICKS;
		n.grip = 100f;
		n.takeoverTarget = -1;
		n.takeoverSeen = n.takeoverStart;
		n.staggerUntil = 0L;
		n.staggerReadyAt = 0L;
		n.reformUntil = 0L;
		Sentry.save(p, n);
		dropBrain(p.getUUID());
		Sentry.reconcile(p);
		if (!p.getAbilities().instabuild) {
			p.getAbilities().mayfly = true;
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		}
		ServerLevel level = p.serverLevel();
		level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1.0, p.getZ(), 80, 0.8, 1.2, 0.8, 0.08);
		level.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1.0, p.getZ(), 60, 0.8, 1.2, 0.8, 0.08);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_ROAR, net.minecraft.sounds.SoundSource.PLAYERS, 2.0f, 0.5f);
		p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 20));
		p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.projecthero.sentry.takeover.title")
				.withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.BOLD)));
		p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.projecthero.sentry.takeover.sub")
				.withStyle(ChatFormatting.GOLD)));
		Component warn = Component.translatable("message.projecthero.sentry.takeover.warn", p.getDisplayName()).withStyle(ChatFormatting.DARK_RED);
		for (ServerPlayer other : level.players()) {
			if (other != p && other.distanceToSqr(p) < 96 * 96) {
				other.displayClientMessage(warn, false);
			}
		}
	}

	/** The takeover ends ({@code why}); the eaten world is scheduled to come back. */
	public static void end(ServerPlayer p, End why) {
		SentryState s = Sentry.state(p);
		if (!s.inTakeover()) {
			return;
		}
		long now = p.level().getGameTime();
		SentryState n = s.copy();
		n.takeoverStart = 0L;
		n.voidForm = false;
		n.formChangedAt = now; // the suit fades back from the Void suit
		if (n.suitAuto) { // v0.18.11: the Void suit that came with merging goes with it
			n.suitOn = false;
			n.suitAuto = false;
		}
		n.suitChangedAt = 0L;
		n.flying = false;
		n.takeoverTarget = -1;
		n.room = 0;
		n.grip = 100f;
		n.roomStartedAt = 0L;
		n.mindLockedUntil = 0L;
		n.nightfallUntil = 0L;
		n.takeoverSeen = 0L;
		n.staggerUntil = 0L;
		n.staggerReadyAt = 0L;
		switch (why) {
			case WON, COMMAND -> {
				n.voidLevel = SentryConfig.VOID_AFTER_WIN;
				n.letOutLockedUntil = now + SentryConfig.LET_OUT_LOCK_TICKS;
				n.kneelUntil = now + SentryConfig.KNEEL_TICKS;
			}
			default -> n.voidLevel = SentryConfig.VOID_AFTER_DEATH;
		}
		Sentry.save(p, n);
		dropBrain(p.getUUID());
		VoidMoves.forget(p.getUUID());
		if (!p.getAbilities().instabuild && !p.isSpectator()) {
			p.getAbilities().mayfly = false;
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		}
		Sentry.reconcile(p);
		if (why != End.DIED && why != End.COMMAND && p.getHealth() > p.getMaxHealth() * 0.5f) {
			p.setHealth(p.getMaxHealth() * 0.5f); // v0.18.11: the Void's full health isn't his: the takeover is no way to heal
		}
		ServerLevel level = p.serverLevel();
		VoidMatter.scheduleRestore(level, p);
		if (why == End.WON || why == End.COMMAND) {
			Vec3 c = p.position().add(0, 1.0, 0);
			SentryFx.send(level, SentryFxPayload.THROWN_OUT, c, 8f, 30, null, p.getId());
			level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 2, 0.2, 0.2, 0.2, 0.0);
			level.sendParticles(Sentry.dust(Sentry.GOLD, 2.2f), c.x, c.y, c.z, 80, 1.0, 1.2, 1.0, 0.0);
			level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 60, 0.8, 1.0, 0.8, 0.15);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_ACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS, 2.0f, 1.2f);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.TOTEM_USE, net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1.4f);
			p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 40, 20));
			p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.projecthero.sentry.won.title")
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
			p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.projecthero.sentry.won.sub")
					.withStyle(ChatFormatting.GRAY)));
			AbilityHelpers.launchSelf(p, new Vec3(0, -0.3, 0));
		}
	}

	// ---------------------------------------------------------------- away and back (v0.18.11)

	/** He logs out (or the server stops) in the Void's hands: it is saved as it is; the world it ate starts to heal meanwhile. */
	public static void suspend(ServerPlayer p) {
		dropBrain(p.getUUID());
		VoidMoves.forget(p.getUUID());
		VoidMatter.scheduleRestore(p.serverLevel(), p);
	}

	/** He is back: it goes on where it was, the time away taken out of it. */
	public static void resume(ServerPlayer p) {
		long now = p.level().getGameTime();
		SentryState n = Sentry.state(p).copy();
		long away = n.takeoverSeen > 0L ? Math.max(0L, now - n.takeoverSeen) : 0L;
		n.takeoverStart += away;
		n.roomStartedAt += away;
		n.mindLockedUntil += away;
		n.takeoverSeen = now;
		n.takeoverTarget = -1;
		n.staggerUntil = 0L;
		Sentry.save(p, n);
		dropBrain(p.getUUID());
		VoidMatterData.get(p.serverLevel()).unschedule(p.getUUID());
		Sentry.say(p, "message.projecthero.sentry.takeover.back", ChatFormatting.DARK_RED);
	}

	/** A portal or a teleport takes the body to another world: the one it left heals, it goes on in the new one. */
	static void changedWorld(ServerPlayer p, ServerLevel from, ServerLevel to) {
		VoidMatter.scheduleRestore(from, p);
		VoidMatterData.get(to).unschedule(p.getUUID());
		dropBrain(p.getUUID());
		VoidMoves.forget(p.getUUID());
		SentryState n = Sentry.state(p).copy();
		n.takeoverTarget = -1;
		Sentry.save(p, n);
	}

	// ---------------------------------------------------------------- control (v0.18.11)

	/** Below this it has none left. */
	static final float NO_CONTROL = 0.05f;

	/** The most control the Void can have with this many rooms cleared (each takes a third for good). Client-safe. */
	public static float ceiling(int room) {
		return Math.max(0f, 100f - SentryConfig.ROOM_CONTROL * room);
	}

	/** Its control right now, 0..100. Client-safe. */
	public static float control(Player p) {
		SentryState s = Sentry.peek(p);
		return s == null || !s.inTakeover() ? 0f : s.grip;
	}

	/** Reeling from a big hit. Client-safe. */
	public static boolean staggered(Player p) {
		SentryState s = Sentry.peek(p);
		return s != null && s.inTakeover() && s.staggerUntil > p.level().getGameTime();
	}

	/** Control creeps back, runs out after 10 minutes, and the bar shows it. False: it was the end. */
	private static boolean tickControl(ServerPlayer p, Brain b, long now, long ticks) {
		SentryState s = Sentry.state(p);
		float grip = s.grip;
		if (grip > NO_CONTROL && p.tickCount % 20 == 0 && s.staggerUntil <= now && now - b.helpedAt > SentryConfig.GRIP_REGEN_DELAY) {
			// it creeps back (night more than day), never above what the cleared rooms left it
			float top = ceiling(s.room);
			grip = grip >= top ? top : Math.min(top, grip + (p.level().isDay() ? SentryConfig.GRIP_REGEN_DAY : SentryConfig.GRIP_REGEN_NIGHT));
		}
		long left = SentryConfig.TAKEOVER_MAX_TICKS - ticks;
		grip = Math.min(grip, limit(ticks));
		if (left == SentryConfig.TAKEOVER_FADE_TICKS) {
			Sentry.say(p, "message.projecthero.sentry.control_fading", ChatFormatting.GOLD);
		}
		if (grip != s.grip && (p.tickCount % 10 == 0 || grip <= NO_CONTROL)) {
			SentryState n = s.copy();
			n.grip = grip;
			Sentry.save(p, n);
		}
		if (grip <= NO_CONTROL) {
			end(p, End.WON);
			return false;
		}
		if (b.bar == null || p.tickCount % 10 == 0) {
			showBar(p, b, grip, s.staggerUntil > now);
		}
		return true;
	}

	/** The most control it can have after {@code ticks}: all of it, then a line down to nothing at ten minutes. */
	public static float limit(long ticks) {
		return 100f * Mth.clamp((SentryConfig.TAKEOVER_MAX_TICKS - ticks) / (float) SentryConfig.TAKEOVER_FADE_TICKS, 0f, 1f);
	}

	/** Everybody near sees how much of him it holds. */
	private static void showBar(ServerPlayer p, Brain b, float grip, boolean staggered) {
		if (b.bar == null) {
			b.bar = new net.minecraft.server.level.ServerBossEvent(Component.translatable("bossbar.projecthero.sentry.control", p.getDisplayName()),
					net.minecraft.world.BossEvent.BossBarColor.PURPLE, net.minecraft.world.BossEvent.BossBarOverlay.PROGRESS);
		}
		b.bar.setProgress(Mth.clamp(grip / 100f, 0f, 1f));
		b.bar.setColor(staggered ? net.minecraft.world.BossEvent.BossBarColor.YELLOW : net.minecraft.world.BossEvent.BossBarColor.PURPLE);
		double r = SentryConfig.CONTROL_BAR_RANGE;
		for (ServerPlayer o : new java.util.ArrayList<>(b.bar.getPlayers())) {
			if (o.level() != p.level() || o.isRemoved() || o.distanceToSqr(p) > (r + 8) * (r + 8)) {
				b.bar.removePlayer(o);
			}
		}
		for (ServerPlayer o : p.serverLevel().players()) {
			if (o != p && o.distanceToSqr(p) <= r * r) {
				b.bar.addPlayer(o);
			}
		}
	}

	/** Who sees the control bar now (tests). */
	public static int barViewers(ServerPlayer p) {
		Brain b = BRAINS.get(p.getUUID());
		return b == null || b.bar == null ? 0 : b.bar.getPlayers().size();
	}

	// ---------------------------------------------------------------- staggering it (v0.18.11)

	/**
	 * Something hit it ({@code amount} after its resistance): it isn't hurt, but {@link SentryConfig#STAGGER_DAMAGE} within
	 * {@link SentryConfig#STAGGER_WINDOW} ticks from living attackers staggers it, then not again for {@link SentryConfig#STAGGER_IMMUNE_TICKS}.
	 */
	static void struck(ServerPlayer p, net.minecraft.world.damagesource.DamageSource source, float amount) {
		Entity by = source.getEntity();
		if (amount <= 0f || by == null || by == p) {
			return;
		}
		long now = p.level().getGameTime();
		Brain b = brain(p);
		if (now - b.lastFlash >= 10) {
			b.lastFlash = now;
			p.level().broadcastDamageEvent(p, source); // it flinches and flashes, no more than that
		}
		float[] last = b.hurts.get(by.getId());
		float counted = last != null && now - (long) last[0] < 10 ? amount - last[1] : amount;
		if (counted <= 0f) {
			return;
		}
		if (last == null || now - (long) last[0] >= 10) {
			b.hurts.put(by.getId(), new float[] { now, amount });
		} else {
			last[1] = amount;
		}
		SentryState s = Sentry.state(p);
		if (now < s.staggerReadyAt) {
			return;
		}
		b.pain.addLast(new float[] { now, counted });
		float sum = 0f;
		for (java.util.Iterator<float[]> it = b.pain.iterator(); it.hasNext();) {
			float[] h = it.next();
			if (now - (long) h[0] > SentryConfig.STAGGER_WINDOW) {
				it.remove();
			} else {
				sum += h[1];
			}
		}
		if (sum >= SentryConfig.STAGGER_DAMAGE) {
			stagger(p);
		}
	}

	/** It reels: no attack, no move, its darkness lets go, and everybody holding on counts double. */
	public static void stagger(ServerPlayer p) {
		long now = p.level().getGameTime();
		Brain b = brain(p);
		b.pain.clear();
		b.hurts.clear();
		SentryState n = Sentry.state(p).copy();
		n.staggerUntil = now + SentryConfig.STAGGER_TICKS;
		n.staggerReadyAt = n.staggerUntil + SentryConfig.STAGGER_IMMUNE_TICKS;
		n.pose = 0;
		n.shroudUntil = 0L;
		Sentry.save(p, n);
		VoidMoves.forget(p.getUUID());
		b.nextAttack = n.staggerUntil + 10;
		ServerLevel level = p.serverLevel();
		SentryFx.send(level, SentryFxPayload.STAGGER, p.position(), p.getBbHeight(), SentryConfig.STAGGER_TICKS, null, p.getId());
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_HURT, net.minecraft.sounds.SoundSource.PLAYERS, 2.0f, 0.6f);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, 1.6f, 0.6f);
	}

	// ---------------------------------------------------------------- outside help

	/**
	 * {@code helper} holds right click on {@code body} with an empty hand: the Void's control drains (more by day, less by night, twice as
	 * fast while it is staggered), and the Void turns on them. True if it counted.
	 */
	public static boolean help(ServerPlayer helper, ServerPlayer body) {
		if (helper == body || !Sentry.inTakeover(body) || !helper.getMainHandItem().isEmpty() || helper.isSpectator() || !helper.isAlive()) {
			return false;
		}
		if (helper.distanceToSqr(body) > 6.0 * 6.0) {
			return false;
		}
		SentryState s = Sentry.state(body);
		Brain b = brain(body);
		long now = body.level().getGameTime();
		Long click = b.clicks.get(helper.getUUID());
		if (click != null && now - click < SentryConfig.HELP_INTERVAL && now >= click) {
			return true; // still holding on: a held click counts once
		}
		b.clicks.put(helper.getUUID(), now);
		float amount = SentryConfig.HELP_PER_CLICK * (body.level().isDay() ? 1.2f : 0.8f) * (staggered(body) ? SentryConfig.HELP_STAGGERED : 1f);
		b.helper = helper.getUUID();
		b.helpedAt = now;
		SentryState n = s.copy();
		n.grip = Math.max(0f, s.grip - amount);
		Sentry.save(body, n);
		ServerLevel level = body.serverLevel();
		if (body.tickCount % 4 == 0) {
			SentryFx.send(level, SentryFxPayload.REACH, helper.getEyePosition().add(0, -0.3, 0), 0.2f, 6,
					body.position().add(0, 1.0, 0), helper.getId());
		}
		level.sendParticles(Sentry.dust(Sentry.GOLD, 1.0f), body.getX(), body.getY() + 1.0, body.getZ(), 3, 0.3, 0.5, 0.3, 0.0);
		if (n.grip <= NO_CONTROL) {
			end(body, End.WON);
		}
		return true;
	}

	/** A kill by the Void: it absorbs it (heals). */
	static void absorb(ServerPlayer body, LivingEntity victim) {
		body.heal(SentryConfig.ABSORB_HEAL);
		ServerLevel level = body.serverLevel();
		Vec3 c = victim.position().add(0, victim.getBbHeight() * 0.5, 0);
		level.sendParticles(ParticleTypes.SCULK_SOUL, c.x, c.y, c.z, 8, 0.3, 0.4, 0.3, 0.02);
		SentryFx.send(level, SentryFxPayload.TENDRIL, c, 0.2f, 10, body.position().add(0, 1.0, 0), body.getId());
	}

	// ---------------------------------------------------------------- the tick

	public static void tick(ServerPlayer p) {
		SentryState s = Sentry.state(p);
		long now = p.level().getGameTime();
		long ticks = now - s.takeoverStart;
		Brain b = brain(p);
		p.getFoodData().setExhaustion(0f);
		if (!p.getAbilities().instabuild && (!p.getAbilities().mayfly || !p.getAbilities().flying)) {
			p.getAbilities().mayfly = true;
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		}
		p.resetFallDistance();
		s.takeoverSeen = now; // (in place: saved with him, nobody needs it synced)
		// v0.18.11: nothing kills it -- its health is always full, and the bottom of the world gives it back
		if (p.getHealth() < p.getMaxHealth()) {
			p.setHealth(p.getMaxHealth());
		}
		p.setAirSupply(p.getMaxAirSupply());
		int bottom = p.level().getMinBuildHeight();
		if (p.getY() < bottom) {
			double up = Math.max(groundUnder(p.serverLevel(), p.getX(), p.getZ()), bottom + 64.0) + 10.0;
			p.teleportTo(p.getX(), up, p.getZ());
			b.anchor = null;
		}
		if (!tickControl(p, b, now, ticks)) {
			return;
		}
		s = Sentry.state(p);
		boolean reeling = s.staggerUntil > now;
		if (p.tickCount % 20 == 0) {
			Sentry.reconcile(p);
		}
		if (!reeling) {
			VoidMoves.tick(p);
		}
		boolean disc = !p.getTags().contains(TEST_NO_DISC);
		if (disc) {
			VoidMatter.tickRing(p, ticks);
		}
		if (disc && !reeling && ticks > 0 && ticks % 20 == 0) {
			consumeWeak(p, VoidMatter.radius(ticks));
		}
		if (reeling) {
			AbilityHelpers.launchSelf(p, new Vec3(0, -0.03, 0)); // it sags where it is
		} else {
			fight(p, b, now);
		}
		if (p.tickCount % 2 == 0) {
			ServerLevel level = p.serverLevel();
			level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1.0, p.getZ(), 2, 0.3, 0.8, 0.3, 0.01);
			level.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 0.5, p.getZ(), 1, 0.4, 0.4, 0.4, 0.0);
		}
	}

	/** Gametests: a body with this tag eats no disc and consumes no weak mobs (parallel tests share the world). */
	public static final String TEST_NO_DISC = "projecthero_test_no_disc";

	/** Worth hunting: hurtable, strong, and not a creative player (mock players report creative too). */
	static boolean huntable(ServerPlayer p, LivingEntity e) {
		return canHit(p, e) && isStrong(e) && !(e instanceof Player pl && pl.isCreative());
	}

	/**
	 * Rework 2: "strong" -- worth coming down for. Any player, a {@code #c:bosses} mob, or max health at least
	 * {@link SentryConfig#TAKEOVER_STRONG_HEALTH} (iron golems, endermen, ravagers, wardens, the mod's bosses) or armour at least
	 * {@link SentryConfig#TAKEOVER_STRONG_ARMOR} (a fully iron-clad mob). Weak ones are left to the spreading destruction.
	 */
	public static boolean isStrong(LivingEntity e) {
		return e instanceof Player || e.getMaxHealth() >= SentryConfig.TAKEOVER_STRONG_HEALTH
				|| e.getType().is(ConventionalEntityTypeTags.BOSSES) || e.getArmorValue() >= SentryConfig.TAKEOVER_STRONG_ARMOR;
	}

	/** What the Void is doing (tests). */
	public static Mode mode(ServerPlayer p) {
		Brain b = BRAINS.get(p.getUUID());
		return b == null ? Mode.HOVER : b.mode;
	}

	/** The height it is rising to / hanging at (NaN before the first tick; tests). */
	public static double hoverY(ServerPlayer p) {
		Brain b = BRAINS.get(p.getUUID());
		return b == null ? Double.NaN : b.hoverY;
	}

	/** Gametests: one tick of the hover alone (strong mobs of other tests may be in range of the real brain). */
	public static void hoverTick(ServerPlayer p) {
		hover(p, brain(p), p.level().getGameTime());
	}

	/** How many times it decayed its way out of a dead end (tests). */
	public static int unsticks(ServerPlayer p) {
		Brain b = BRAINS.get(p.getUUID());
		return b == null ? 0 : b.unsticks;
	}

	private static boolean inEngageRange(ServerPlayer p, LivingEntity e, double scale) {
		double dx = e.getX() - p.getX();
		double dz = e.getZ() - p.getZ();
		double dy = e.getY() - p.getY();
		double r = SentryConfig.TAKEOVER_ENGAGE_RANGE * scale;
		return dx * dx + dz * dz <= r * r && dy >= -80.0 * scale && dy <= 40.0 * scale;
	}

	/** The target: whoever is reaching for it (it takes hits for that), else the nearest strong living thing in range. */
	static LivingEntity pickTarget(ServerPlayer p, Brain b, long now) {
		ServerLevel level = p.serverLevel();
		if (b.helper != null && now - b.helpedAt < 60) {
			Player h = level.getPlayerByUUID(b.helper);
			if (h != null && canHit(p, h) && h.distanceToSqr(p) < 16 * 16) {
				return h;
			}
		}
		double r = SentryConfig.TAKEOVER_ENGAGE_RANGE;
		LivingEntity best = null;
		double bestD = Double.MAX_VALUE;
		AABB box = new AABB(p.getX() - r, p.getY() - 80.0, p.getZ() - r, p.getX() + r, p.getY() + 40.0, p.getZ() + r);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> huntable(p, e))) {
			double d = e.distanceToSqr(p);
			if (inEngageRange(p, e, 1.0) && d < bestD) {
				best = e;
				bestD = d;
			}
		}
		return best;
	}

	private static void fight(ServerPlayer p, Brain b, long now) {
		SentryState s = Sentry.state(p);
		LivingEntity target = s.takeoverTarget >= 0 && p.level().getEntity(s.takeoverTarget) instanceof LivingEntity le && le.isAlive()
				&& canHit(p, le) && (huntable(p, le) || le.getUUID().equals(b.helper)) && inEngageRange(p, le, 1.25) ? le : null;
		if (now >= b.nextLook || target == null) {
			LivingEntity next = pickTarget(p, b, now);
			b.nextLook = now + 10;
			if (next != target) {
				target = next;
				SentryState n = Sentry.state(p).copy();
				n.takeoverTarget = target == null ? -1 : target.getId();
				Sentry.save(p, n);
			}
		}
		if (target == null) {
			hover(p, b, now);
			return;
		}
		engage(p, b, target, now);
	}

	// ---------------------------------------------------------------- hanging over the destruction

	/** The original ground under x/z (the crater doesn't pull it down: the disc's column record is used when it has one). */
	static double groundUnder(ServerLevel level, double x, double z) {
		return VoidMatter.surface(level, VoidMatterData.get(level), Mth.floor(x), Mth.floor(z)) + 1.0;
	}

	/**
	 * No strong target: it rises to {@link SentryConfig#TAKEOVER_HOVER_HEIGHT} above the ground and hangs there looking down at what it is
	 * eating -- a slow 3-block orbit and a slow turn so it feels alive; the point it hangs over drifts slowly toward the nearest player
	 * within 128 or a village (so the destruction finds them), else a random heading.
	 */
	private static void hover(ServerPlayer p, Brain b, long now) {
		ServerLevel level = p.serverLevel();
		if (b.mode != Mode.HOVER || b.anchor == null) {
			b.anchor = p.position();
			b.orbit = p.getRandom().nextDouble() * Math.PI * 2.0;
		}
		b.mode = Mode.HOVER;
		pickWander(p, b, now);
		if (b.wanderTo != null) {
			double dx = b.wanderTo.x - b.anchor.x;
			double dz = b.wanderTo.z - b.anchor.z;
			double flat = Math.sqrt(dx * dx + dz * dz);
			if (flat > 2.0) {
				b.anchor = b.anchor.add(dx / flat * 0.02, 0, dz / flat * 0.02); // 0.4 b/s: the disc follows, it doesn't smear
			} else {
				b.nextWander = now;
			}
		}
		b.orbit += 0.012;
		double x = b.anchor.x + Math.cos(b.orbit) * 3.0;
		double z = b.anchor.z + Math.sin(b.orbit) * 3.0;
		b.hoverY = Math.min(level.getMaxBuildHeight() - 3.0, groundUnder(level, x, z) + SentryConfig.TAKEOVER_HOVER_HEIGHT);
		steer(p, b, new Vec3(x, b.hoverY, z), 0.2, now);
		// looking down at the destruction, turning slowly
		if (Float.isNaN(b.lookYaw)) {
			b.lookYaw = p.getYRot();
		}
		b.lookYaw += 0.35f;
		Vec3 ahead = Vec3.directionFromRotation(0f, b.lookYaw);
		face(p, p.getEyePosition().add(ahead.x * 25.0, -45.0, ahead.z * 25.0));
	}

	/** Where the hover point drifts: a player within 128, else a village meeting point, else a random heading (every 10 s). */
	private static void pickWander(ServerPlayer p, Brain b, long now) {
		if (now < b.nextWander && b.wanderTo != null) {
			return;
		}
		ServerLevel level = p.serverLevel();
		b.nextWander = now + 200;
		b.wanderTo = null;
		double r = SentryConfig.TAKEOVER_WANDER_RANGE;
		ServerPlayer near = null;
		double best = r * r;
		for (ServerPlayer o : level.players()) {
			if (o != p && canHit(p, o) && o.distanceToSqr(p) < best) {
				near = o;
				best = o.distanceToSqr(p);
			}
		}
		if (near != null) {
			b.wanderTo = near.position();
			return;
		}
		Optional<BlockPos> village = level.getPoiManager().findClosest(VoidTakeover::meeting, p.blockPosition(), (int) r,
				PoiManager.Occupancy.ANY);
		if (village.isPresent()) {
			b.wanderTo = Vec3.atCenterOf(village.get());
		} else {
			float yaw = p.getRandom().nextFloat() * 360f;
			b.wanderTo = (b.anchor == null ? p.position() : b.anchor).add(Vec3.directionFromRotation(0f, yaw).scale(24.0));
		}
	}

	// ---------------------------------------------------------------- coming down to fight

	/**
	 * A strong target: it drifts down to it (slowly: {@link SentryConfig#TAKEOVER_DESCEND_SPEED}) and fights with its fists and the Void
	 * kit. When the target stands up on terrain higher than the body (it is in its own crater), it climbs out first and only then closes
	 * in across.
	 */
	private static void engage(ServerPlayer p, Brain b, LivingEntity target, long now) {
		b.mode = Mode.ENGAGE;
		b.anchor = null;
		Vec3 at = target.position().add(0, target.getBbHeight() * 0.5, 0);
		face(p, at);
		double dist = Math.sqrt(target.distanceToSqr(p));
		Vec3 want = target.position().add(0, Math.max(1.0, target.getBbHeight() * 0.6), 0);
		want = new Vec3(want.x, Math.max(want.y, p.level().getMinBuildHeight() + 3.0), want.z); // never after somebody falling out of the world
		Vec3 to = want.subtract(p.position());
		double len = to.length();
		want = len > 3.0 ? p.position().add(to.scale((len - 3.0) / len)) : new Vec3(p.getX(), want.y, p.getZ());
		double hSpeed = SentryConfig.TAKEOVER_SPEED;
		double climb = climbHeight(p, target);
		if (!Double.isNaN(climb)) {
			want = new Vec3(want.x, Math.max(want.y, climb + 1.5), want.z);
			hSpeed = 0.08; // up out of the pit first, then across
		}
		b.hoverY = want.y;
		steer(p, b, want, hSpeed, now);
		// moveset 2: one attack at a time (v0.18.11: every 1.2 s) -- a Void move or a fist swing, the same shared cooldown
		if (now < b.nextAttack) {
			return;
		}
		boolean melee = dist <= SentryConfig.TAKEOVER_FIST_REACH;
		String move = melee && !b.lastWasFist ? null : pickMove(p, b, target, dist, now);
		if (move != null) {
			face(p, at);
			if (VoidMoves.fire(p, move, target)) {
				b.ready.put(move, now + COOLDOWNS.getOrDefault(move, 100));
				b.lastMove = move;
				b.hits++;
				attacked(b, now, false);
				return;
			}
			b.ready.put(move, now + 20); // (it couldn't: something else next tick)
		}
		if (melee) {
			// its fists (an M1)
			p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
			if (Sentry.hit(p, target, SentryConfig.TAKEOVER_FIST_DAMAGE, true)) {
				b.hits++;
			}
			b.lastMove = "fist";
			attacked(b, now, true);
		}
	}

	/** An attack went: the shared cooldown starts. */
	private static void attacked(Brain b, long now, boolean fist) {
		b.nextAttack = now + SentryConfig.TAKEOVER_ATTACK_INTERVAL;
		b.lastWasFist = fist;
		b.attacks.addLast(now);
		while (b.attacks.size() > 64) {
			b.attacks.removeFirst();
		}
	}

	/** The Void move it wants now, by range and the scene (null: none ready / none fits). */
	static String pickMove(ServerPlayer p, Brain b, LivingEntity target, double dist, long now) {
		int crowd = crowd(p);
		boolean sight = p.hasLineOfSight(target);
		long ticks = now - Sentry.state(p).takeoverStart;
		if (ready(b, SentryAbilityManager.SHADOW_ECLIPSE, now) && ticks >= 600 && (crowd >= 3 || target instanceof Player
				|| target.getType().is(ConventionalEntityTypeTags.BOSSES)) && dist <= SentryConfig.ECLIPSE_RADIUS * 0.7) {
			return SentryAbilityManager.SHADOW_ECLIPSE;
		}
		if (ready(b, SentryAbilityManager.BLOT_OUT, now) && Sentry.state(p).grip < 70f && dist <= SentryConfig.BLOT_RADIUS) {
			return SentryAbilityManager.BLOT_OUT;
		}
		if (ready(b, SentryAbilityManager.ERASE, now) && sight && dist <= 20.0) {
			return SentryAbilityManager.ERASE;
		}
		if (ready(b, SentryAbilityManager.TENDRIL_FIELD, now) && dist <= SentryConfig.FIELD_RANGE && dist > 3.0 && sight) {
			return SentryAbilityManager.TENDRIL_FIELD;
		}
		if (ready(b, SentryAbilityManager.SHADOW_CLONES, now) && crowd >= 2) {
			return SentryAbilityManager.SHADOW_CLONES;
		}
		if (ready(b, SentryAbilityManager.NIGHTMARE, now) && crowd >= 2 && dist <= SentryConfig.NIGHTMARE_RADIUS) {
			return SentryAbilityManager.NIGHTMARE;
		}
		if (dist <= SentryConfig.IMPALE_RANGE && ready(b, SentryAbilityManager.TENDRIL_LASH, now)) {
			return SentryAbilityManager.TENDRIL_LASH;
		}
		if (dist > 4.0 && dist <= SentryConfig.SPHERE_RANGE && sight && ready(b, SentryAbilityManager.SWALLOW, now)) {
			return SentryAbilityManager.SWALLOW;
		}
		if (dist <= SentryConfig.POOL_RANGE && target.onGround() && ready(b, SentryAbilityManager.SHADOW_POOL, now)) {
			return SentryAbilityManager.SHADOW_POOL;
		}
		return null;
	}

	/**
	 * The height it must climb to before crossing to {@code target}: the highest ground on the straight line between them, when that is
	 * above the body and the target stands up on it (not in a cave under it). NaN: no climb needed.
	 */
	static double climbHeight(ServerPlayer p, LivingEntity target) {
		ServerLevel level = p.serverLevel();
		double dx = target.getX() - p.getX();
		double dz = target.getZ() - p.getZ();
		double flat = Math.sqrt(dx * dx + dz * dz);
		int steps = Math.min(96, Mth.ceil(flat));
		double top = Double.NEGATIVE_INFINITY;
		for (int i = 0; i <= steps; i++) {
			double k = steps == 0 ? 0.0 : i / (double) steps;
			int x = Mth.floor(p.getX() + dx * k);
			int z = Mth.floor(p.getZ() + dz * k);
			if (!level.hasChunk(x >> 4, z >> 4)) {
				continue;
			}
			top = Math.max(top, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
		}
		if (top == Double.NEGATIVE_INFINITY || p.getY() >= top - 0.5 || target.getY() < top - 3.0) {
			return Double.NaN;
		}
		return top;
	}

	// ---------------------------------------------------------------- flying, never stuck

	/**
	 * Direct steering flight (no gravity, no pathing): toward {@code want}, horizontal at most {@code hSpeed}, up at most
	 * {@link SentryConfig#TAKEOVER_RISE_SPEED} (easing in over the last ~10 blocks), down at most {@link SentryConfig#TAKEOVER_DESCEND_SPEED}.
	 * Never stuck: a wall right in its way is decayed (the fast fade) before it gets there, and if it still hasn't moved for
	 * {@link SentryConfig#TAKEOVER_STUCK_TICKS} it decays a sphere around itself toward where it wants to go.
	 */
	static void steer(ServerPlayer p, Brain b, Vec3 want, double hSpeed, long now) {
		Vec3 pos = p.position();
		Vec3 to = want.subtract(pos);
		double flat = Math.sqrt(to.x * to.x + to.z * to.z);
		double vy = to.y > 0 ? Math.min(SentryConfig.TAKEOVER_RISE_SPEED, to.y * 0.06 + 0.02)
				: Math.max(-SentryConfig.TAKEOVER_DESCEND_SPEED, to.y * 0.06);
		if (Math.abs(to.y) < 0.15) {
			vy = 0.0;
		}
		double h = flat > 0.4 ? Math.min(hSpeed, flat * 0.15) : 0.0;
		Vec3 v = new Vec3(flat > 1.0e-4 ? to.x / flat * h : 0.0, vy, flat > 1.0e-4 ? to.z / flat * h : 0.0);
		double speed = v.length();
		if (speed > 0.05) {
			Vec3 dir = v.scale(1.0 / speed);
			// a wall (or a ceiling) right in the way: decay it before getting there
			AABB next = p.getBoundingBox().move(dir.scale(1.0)).deflate(0.05);
			if (now >= b.nextAheadCarve && !p.serverLevel().noCollision(p, next)) {
				b.nextAheadCarve = now + 4;
				b.carved += VoidMatter.carveBox(p, next.inflate(0.3), 32);
			}
		}
		// no progress while it wants to move: decay a sphere toward where it wants to go
		if (speed < 0.08 || b.lastPos == null || pos.distanceToSqr(b.lastPos) > 0.6 * 0.6) {
			b.lastPos = pos;
			b.lastProgressAt = now;
		} else if (now - b.lastProgressAt >= SentryConfig.TAKEOVER_STUCK_TICKS && now >= b.nextCarve) {
			b.nextCarve = now + 10;
			Vec3 c = p.getBoundingBox().getCenter().add(v.scale(1.0 / Math.max(1.0e-4, speed)).scale(1.2));
			int n = VoidMatter.carve(p, c, SentryConfig.TAKEOVER_CARVE_RADIUS, SentryConfig.TAKEOVER_CARVE_MAX);
			b.carved += n;
			b.unsticks++;
		}
		AbilityHelpers.launchSelf(p, v);
	}

	/** Weak mobs inside the spreading destruction (under the body) are consumed: void damage every second; kills are absorbed. */
	public static int consumeWeak(ServerPlayer p, double r) {
		ServerLevel level = p.serverLevel();
		double ground = groundUnder(level, p.getX(), p.getZ());
		AABB box = new AABB(p.getX() - r, ground - 14.0, p.getZ() - r, p.getX() + r, Math.max(p.getY() + 2.0, ground + 4.0), p.getZ() + r);
		int n = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> canHit(p, e) && !isStrong(e))) {
			if (n >= 24) {
				break;
			}
			double dx = e.getX() - p.getX();
			double dz = e.getZ() - p.getZ();
			if (dx * dx + dz * dz > r * r) {
				continue;
			}
			if (Sentry.hit(p, e, SentryConfig.TAKEOVER_CONSUME_DAMAGE, true)) {
				level.sendParticles(ParticleTypes.SQUID_INK, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 4, 0.3, 0.3, 0.3, 0.02);
				n++;
			}
		}
		return n;
	}

	private static boolean ready(Brain b, String id, long now) {
		return b.ready.getOrDefault(id, Long.MIN_VALUE) <= now;
	}

	private static int crowd(ServerPlayer p) {
		double r = SentryConfig.NIGHTMARE_RADIUS;
		return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> canHit(p, e) && e.distanceToSqr(p) <= r * r).size();
	}

	static void face(ServerPlayer p, Vec3 at) {
		Vec3 d = at.subtract(p.getEyePosition());
		double flat = Math.sqrt(d.x * d.x + d.z * d.z);
		float yaw = flat < 1.0e-4 ? p.getYRot() : (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0f;
		float pitch = (float) (-Mth.atan2(d.y, Math.max(1.0e-4, flat)) * Mth.RAD_TO_DEG);
		p.setYRot(yaw);
		p.setYHeadRot(yaw);
		p.yBodyRot = yaw;
		p.setXRot(Mth.clamp(pitch, -80f, 80f));
	}

	private static boolean meeting(Holder<PoiType> type) {
		return type.is(PoiTypes.MEETING);
	}
}
