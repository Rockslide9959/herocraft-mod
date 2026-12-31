package com.projecthero.mod.symbiote.trial;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.symbiote.Symbiote;
import com.projecthero.mod.symbiote.SymbioteBonding;
import com.projecthero.mod.symbiote.SymbioteSounds;
import com.projecthero.mod.symbiote.entity.SymbioteEntity;
import com.projecthero.mod.symbiote.entity.SymbioteEntityTypes;
import com.projecthero.mod.symbiote.item.SymbioteVialItem;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): "redo the symbiote bonding, the current minigame is too difficult, maybe it can be a mindscape trial". Touching a free
 * Symbiote (or using a filled vial) pulls the player into their own mind, a dark place of living Symbiote that is theirs alone, while their
 * body kneels behind ({@link TrialBodyEntity}). Three short parts, one bar of will-power:
 * <ol>
 *   <li><b>Run</b>: reach the light over broken ground before the black tide does.</li>
 *   <li><b>Face it</b>: beat a dark copy of yourself ({@link ShadowSelfEntity}) with your hands.</li>
 *   <li><b>Hold on</b>: stay in the light while tendrils ({@link GripEntity}) drag at you.</li>
 * </ol>
 * All three done, it bonds as before. Will-power gone, they wake up with nothing used up, and a new try soon after goes on from the last
 * part they reached.
 *
 * <p>Powers rest in there ({@code PowersOff.MIND}), nothing can be hurt, built or used, and dropped items come back. Logging out ends the
 * trial without a winner: the saved {@link TrialReturn} brings the player home at the next login.
 */
public final class SymbioteTrial {
	public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, ProjectHeroMod.id("symbiote_mind"));

	// ---------------------------------------------------------------- the numbers, all in one place
	/** Sinking in, before the first part starts. */
	public static final int SINK_TICKS = 70;
	/** The black tide: how far behind it starts, how long it waits, and how fast it comes (blocks a tick; walking is 0.216, running 0.28). */
	public static final double TIDE_START = -13.0;
	public static final int TIDE_WAIT = 80;
	public static final float TIDE_SPEED = 0.165f;
	/** What each mishap takes from the will (100 is full). */
	public static final float TIDE_COST = 14f, FALL_COST = 8f, SWIPE_COST = 8f, LEAP_COST = 9f;
	/** Will handed back between two parts. */
	public static final float REST = 35f;
	/** Blows the dark copy takes (one while it stands open after a miss counts double). */
	public static final int SHADOW_HITS = 14;
	/** After this long the fight itself wears the player down, a second at a time. */
	public static final int SHADOW_PATIENCE = 20 * 90;
	/** Time to spend in the light; most tendrils at once; how often one comes. */
	public static final int HOLD_TICKS = 20 * 26, MOST_GRIPS = 4, GRIP_EVERY = 46;
	/** Time in the light each torn tendril is worth. */
	public static final int TORN_WORTH = 14;
	/** A spark on the way: will it gives back, and blocks it drives the tide back. */
	public static final float SPARK_WILL = 5f, SPARK_TIDE = 4f;
	/** Will lost each tick out of the light. */
	public static final float DARK_COST = 5f / 20f;
	/** The last look at the light (won) or the dark (lost) before waking. */
	public static final int END_TICKS = 40;
	/** After a trial that was lost or broken off: this long before the next try. */
	public static final int WAIT_TICKS = 20 * 8;
	/** A new try within this long goes on from the last part reached. */
	public static final int REMEMBER_TICKS = 20 * 60 * 5;

	public static final AttachmentType<TrialState> STATE = AttachmentRegistry.create(ProjectHeroMod.id("symbiote_trial"),
			b -> b.syncWith(TrialState.STREAM_CODEC.cast(), AttachmentSyncPredicate.targetOnly()));
	public static final AttachmentType<TrialReturn> RETURN = AttachmentRegistry.create(ProjectHeroMod.id("symbiote_trial_return"),
			b -> b.persistent(TrialReturn.CODEC));

	private static final int SLOT_SPACING = 2000;
	private static final TicketType<ChunkPos> BODY_TICKET = TicketType.create("projecthero_symbiote_trial_body",
			Comparator.comparingLong(ChunkPos::toLong), 60);

	private static final class Session {
		final UUID player;
		final int slot;
		final ServerLevel mind;
		final BlockPos origin;
		UUID body;
		ResourceKey<Level> bodyDimension;
		/** The free Symbiote that was touched, or null: it came out of a vial. */
		UUID blob;
		/** Started by a command: nothing was touched and no vial is used up. */
		boolean free;
		int part = TrialState.SINK;
		long partAt;
		float will = 100f;
		float progress;
		float tide;
		long tideAt;
		int safePad;
		UUID shadow;
		int held;
		final List<UUID> grips = new ArrayList<>();
		int nextGrip;
		int sparks;
		/** Furthest part reached, and the one it begins with after the sinking. */
		int reached = TrialState.RUN, from = TrialState.RUN;
		int line;
		long lineAt;
		long hurtAt;
		long safeUntil;
		boolean dirty = true;

		Session(UUID player, int slot, ServerLevel mind, BlockPos origin) {
			this.player = player;
			this.slot = slot;
			this.mind = mind;
			this.origin = origin;
		}
	}

	private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();
	/** How far a player came, for the next try. */
	private record Reached(int part, long at) {
	}

	private static final Map<UUID, Reached> REACHED = new ConcurrentHashMap<>();
	/** Players who have to wait before trying again (game time). */
	private static final Map<UUID, Long> WAIT = new ConcurrentHashMap<>();

	private SymbioteTrial() {
	}

	public static void clearSessionState() {
		SESSIONS.clear();
		REACHED.clear();
		WAIT.clear();
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(SymbioteTrial::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Session s = SESSIONS.get(handler.getPlayer().getUUID());
			if (s != null) {
				giveBackDrops(handler.getPlayer(), s);
				close(server, s);
				handler.getPlayer().removeAttached(STATE);
				notWon(s, now(server));
			}
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> inMind(player) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseItemCallback.EVENT.register((player, level, hand) -> inMind(player) ? InteractionResultHolder.fail(player.getItemInHand(hand))
				: InteractionResultHolder.pass(player.getItemInHand(hand)));
		AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) -> inMind(player) ? InteractionResult.FAIL : InteractionResult.PASS);
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> level.dimension() != DIMENSION);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
				|| entity.level().dimension() != DIMENSION && !(entity instanceof ServerPlayer p && inTrial(p)));
	}

	private static boolean inMind(Entity player) {
		return player.level().dimension() == DIMENSION || player instanceof ServerPlayer p && inTrial(p);
	}

	private static long now(MinecraftServer server) {
		return server.overworld().getGameTime();
	}

	// ---------------------------------------------------------------- questions

	public static boolean inTrial(Entity player) {
		return player != null && SESSIONS.containsKey(player.getUUID());
	}

	/** Is {@code body} the body {@code owner} left behind? */
	public static boolean bodyLive(UUID owner, UUID body) {
		Session s = owner == null ? null : SESSIONS.get(owner);
		return s != null && body.equals(s.body);
	}

	/** Does this copy or tendril belong to {@code owner}'s running trial? */
	static boolean live(UUID owner, UUID thing) {
		Session s = owner == null ? null : SESSIONS.get(owner);
		return s != null && (thing.equals(s.shadow) || s.grips.contains(thing));
	}

	/** Seconds {@code player} still has to wait before a Symbiote tries their mind again. */
	public static int waitSeconds(ServerPlayer player) {
		long left = WAIT.getOrDefault(player.getUUID(), 0L) - now(player.server);
		return left <= 0 || left > WAIT_TICKS ? 0 : (int) Math.ceil(left / 20.0);
	}

	public static void makeWait(ServerPlayer player, int ticks) {
		WAIT.put(player.getUUID(), now(player.server) + Math.min(ticks, WAIT_TICKS));
	}

	// ---------------------------------------------------------------- touching one

	/**
	 * A player touched {@code blob}, or used a filled vial ({@code blob} null): the trial starts. Where there is no mind to go to (a server whose data pack lost the dimension) it simply bonds.
	 */
	public static void touch(ServerPlayer player, SymbioteEntity blob) {
		if (inTrial(player)) {
			return;
		}
		int wait = waitSeconds(player);
		if (wait > 0) {
			player.displayClientMessage(Component.translatable("message.projecthero.symbiote_trial.wait", wait).withStyle(ChatFormatting.GRAY), true);
			return;
		}
		if (busy(player)) {
			player.displayClientMessage(Component.translatable("message.projecthero.symbiote_trial.not_now").withStyle(ChatFormatting.GRAY), true);
			return;
		}
		start(player, blob);
	}

	/** In another scene that must not be left halfway. */
	private static boolean busy(ServerPlayer p) {
		return p.isSpectator() || !p.isAlive() || p.isSleeping() || com.projecthero.mod.space.mars.api.MarsTrials.captive(p)
				|| com.projecthero.mod.hulk.HulkMind.inSession(p) || com.projecthero.mod.space.rocket.Rockets.inFlight(p)
				|| com.projecthero.mod.shazam.journey.ShazamJourney.inJourney(p) || com.projecthero.mod.blackpanther.plane.AncestralPlane.inPlane(p)
				|| com.projecthero.mod.server.HeroBorders.borderless(p.level().dimension())
						&& p.level().dimension() != com.projecthero.mod.space.SpaceDimensions.SPACE;
	}

	/** Straight into the trial. */
	public static boolean start(ServerPlayer player, SymbioteEntity blob) {
		ServerLevel mind = player.server.getLevel(DIMENSION);
		if (mind == null) {
			ProjectHeroMod.LOGGER.warn("[symbiote] no {} dimension: bonding without the trial", DIMENSION.location());
			if (blob != null) {
				SymbioteBonding.bondNow(player, blob);
			} else if (SymbioteVialItem.consumeFilledVial(player)) {
				SymbioteBonding.bondFromVialNow(player);
			}
			return false;
		}
		int slot = freeSlot();
		return start(player, blob, mind, slot, new BlockPos(slot * SLOT_SPACING, 100, 0), true);
	}

	/** The operators' command: a trial with nothing at stake but the bond. */
	public static boolean startFree(ServerPlayer player) {
		boolean ok = player.server.getLevel(DIMENSION) != null && !player.isSpectator() && player.isAlive() && start(player, null);
		Session s = SESSIONS.get(player.getUUID());
		if (ok && s != null) {
			s.free = true;
		}
		return ok;
	}

	/** {@code build} false: the rules without the place (tests, where the dimension does not exist). */
	public static boolean start(ServerPlayer player, SymbioteEntity blob, ServerLevel mind, int slot, BlockPos origin, boolean build) {
		if (inTrial(player) || Symbiote.hasSymbiote(player)) {
			return false;
		}
		if (blob != null && !blob.claimBond(player, 20 * 60 * 10)) {
			player.displayClientMessage(Component.translatable("message.projecthero.symbiote.entity_busy"), true);
			return false;
		}
		ServerLevel home = player.serverLevel();
		player.closeContainer();
		player.stopRiding();
		player.ejectPassengers();
		player.setAttached(RETURN, new TrialReturn(home.dimension().location().toString(), player.getX(), player.getY(), player.getZ(),
				player.getYRot(), player.getXRot(), player.getFoodData().getFoodLevel(), player.getFoodData().getSaturationLevel()));
		Session s = new Session(player.getUUID(), slot, mind, origin);
		s.partAt = now(player.server);
		s.blob = blob == null ? null : blob.getUUID();
		Reached r = REACHED.get(player.getUUID());
		if (r != null && s.partAt - r.at >= 0 && s.partAt - r.at < REMEMBER_TICKS) {
			s.from = s.reached = r.part;
		}
		SESSIONS.put(player.getUUID(), s);
		// the body stays, on its knees
		TrialBodyEntity body = SymbioteEntityTypes.TRIAL_BODY.create(home);
		if (body != null) {
			body.setOwner(player.getUUID());
			body.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0f);
			body.yBodyRot = body.yBodyRotO = body.yHeadRot = body.yHeadRotO = player.yBodyRot;
			s.body = body.getUUID();
			s.bodyDimension = home.dimension();
			home.addFreshEntity(body);
			holdChunk(home, body.blockPosition());
		}
		SymbioteSounds.organic(home, player.getX(), player.getY() + 1, player.getZ(), 1.3f, 0.4f);
		if (build) {
			TrialCourse.build(mind, origin);
		}
		// hunger never stops the run
		player.getFoodData().setFoodLevel(20);
		int empty = emptySlot(player);
		if (empty >= 0) {
			player.getInventory().selected = empty;
			player.connection.send(new ClientboundSetCarriedItemPacket(empty));
		}
		Vec3 at = TrialCourse.at(origin, 0, 0, TrialCourse.START_Z);
		send(player, s, at, 0f);
		say(s, 1);
		sync(player, s);
		return true;
	}

	private static int emptySlot(ServerPlayer p) {
		for (int i = 0; i < 9; i++) {
			if (p.getInventory().getItem(i).isEmpty()) {
				return i;
			}
		}
		return -1;
	}

	private static int freeSlot() {
		for (int i = 0;; i++) {
			int n = i;
			if (SESSIONS.values().stream().noneMatch(s -> s.slot == n)) {
				return i;
			}
		}
	}

	private static void send(ServerPlayer p, Session s, Vec3 at, float yaw) {
		holdRoom(s, at);
		p.teleportTo(s.mind, at.x, at.y, at.z, yaw, 0f);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
	}

	private static void holdChunk(ServerLevel level, BlockPos at) {
		ChunkPos c = new ChunkPos(at);
		level.getChunkSource().addRegionTicket(BODY_TICKET, c, 1, c);
	}

	/** Keeps the room they are in awake, however slow the server loads: a sleeping one would swallow the dark copy and the tendrils. */
	private static void holdRoom(Session s, Vec3 at) {
		ChunkPos c = new ChunkPos(BlockPos.containing(at));
		s.mind.getChunkSource().addRegionTicket(BODY_TICKET, c, 4, c);
	}

	// ---------------------------------------------------------------- every tick

	private static void tick(MinecraftServer server) {
		long now = now(server);
		for (Session s : SESSIONS.values()) {
			ServerPlayer p = server.getPlayerList().getPlayer(s.player);
			if (p == null) {
				close(server, s);
				continue;
			}
			if (!p.isAlive() || p.level() != s.mind) { // killed or sent away by a command: over, nobody won
				close(server, s);
				p.removeAttached(STATE);
				restoreFood(p);
				p.removeAttached(RETURN);
				notWon(s, now);
				continue;
			}
			if (now % 20 == 0) {
				holdRoom(s, p.position());
			}
			if (now % 20 == 0 && s.bodyDimension != null) {
				ServerLevel home = server.getLevel(s.bodyDimension);
				Entity body = home == null || s.body == null ? null : home.getEntity(s.body);
				if (body != null) {
					holdChunk(home, body.blockPosition());
				}
			}
			tick(p, s, now);
			if (s.dirty && (now % 3 == 0 || now == s.partAt || now == s.hurtAt)) {
				sync(p, s);
			}
		}
		if (now % 10 == 0) {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				stray(p);
			}
		}
	}

	/** Logged back in from the mind, or somehow standing in someone's: home. */
	private static void stray(ServerPlayer p) {
		if (inTrial(p) || !p.isAlive()) {
			return;
		}
		if (p.level().dimension() == DIMENSION) {
			goHome(p, null);
		} else if (p.hasAttached(RETURN)) {
			restoreFood(p);
			p.removeAttached(RETURN);
		}
		if (p.hasAttached(STATE)) {
			p.removeAttached(STATE);
		}
	}

	private static void tick(ServerPlayer p, Session s, long now) {
		int t = (int) (now - s.partAt);
		p.getFoodData().setFoodLevel(20);
		p.clearFire();
		if (t % 32 == 0) {
			s.mind.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.8f, 0.6f);
		}
		switch (s.part) {
			case TrialState.SINK -> {
				if (t >= SINK_TICKS) {
					begin(p, s, s.from);
				}
			}
			case TrialState.RUN -> run(p, s, now, t);
			case TrialState.FACE -> face(p, s, t);
			case TrialState.HOLD -> hold(p, s, t);
			case TrialState.WON -> {
				if (t >= END_TICKS) {
					win(p, s);
				}
			}
			default -> {
				if (t >= END_TICKS) {
					lose(p, s);
				}
			}
		}
	}

	private static void begin(ServerPlayer p, Session s, int part) {
		long now = now(p.server);
		s.part = part;
		s.partAt = now;
		s.progress = 0;
		s.dirty = true;
		s.safeUntil = now + 30;
		if (part <= TrialState.HOLD) {
			s.reached = Math.max(s.reached, part);
		}
		clearThings(s);
		switch (part) {
			case TrialState.RUN -> {
				s.tide = (float) TIDE_START;
				s.tideAt = now + TIDE_WAIT;
				s.safePad = 0;
				s.sparks = 0;
				say(s, 2);
			}
			case TrialState.FACE -> {
				s.will = Math.min(100f, s.will + REST);
				send(p, s, TrialCourse.at(s.origin, 0, 0, TrialCourse.ARENA_Z - 6), 0f);
				ShadowSelfEntity shadow = SymbioteEntityTypes.SHADOW_SELF.create(s.mind);
				if (shadow != null) {
					shadow.setOwner(p.getUUID());
					Vec3 at = TrialCourse.at(s.origin, 0, 0, TrialCourse.ARENA_Z + 3.5);
					shadow.moveTo(at.x, at.y, at.z, 180f, 0f);
					shadow.yBodyRot = shadow.yBodyRotO = shadow.yHeadRot = shadow.yHeadRotO = 180f;
					s.shadow = shadow.getUUID();
					s.mind.addFreshEntity(shadow);
				}
				say(s, 5);
			}
			case TrialState.HOLD -> {
				s.will = Math.min(100f, s.will + REST);
				send(p, s, TrialCourse.at(s.origin, 0, 0, TrialCourse.LIGHT_Z), 0f);
				s.held = 0;
				s.nextGrip = 40;
				say(s, 8);
			}
			case TrialState.WON -> say(s, 11);
			case TrialState.LOST -> say(s, 12);
			default -> {
			}
		}
		if (part == TrialState.WON) {
			s.mind.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 0.6f);
		} else {
			SymbioteSounds.organic(s.mind, p.getX(), p.getY() + 1, p.getZ(), 1.2f, part == TrialState.LOST ? 0.3f : 0.5f);
		}
		sync(p, s);
	}

	// ---- 1: run

	private static void run(ServerPlayer p, Session s, long now, int t) {
		double x = p.getX() - s.origin.getX() - 0.5, y = p.getY() - s.origin.getY() - 1, z = p.getZ() - s.origin.getZ();
		int pad = TrialCourse.padAt(x, z);
		if (pad >= 0 && p.onGround() && y > TrialCourse.PADS[pad].y() - 0.6) {
			s.safePad = pad;
		}
		double goal = TrialCourse.GOAL_Z;
		setProgress(s, (float) Math.max(0, Math.min(1, (z - TrialCourse.START_Z) / (goal - TrialCourse.START_Z))));
		if (z >= goal - 1.5 && y > TrialCourse.PADS[TrialCourse.PADS.length - 1].y() - 1) {
			begin(p, s, TrialState.FACE);
			return;
		}
		for (int i = 0; i < TrialCourse.SPARKS.length; i++) {
			if ((s.sparks & 1 << i) == 0 && TrialCourse.spark(s.origin, i).distanceToSqr(p.position().add(0, 1, 0)) < 1.9) {
				s.sparks |= 1 << i;
				s.will = Math.min(100f, s.will + SPARK_WILL);
				moveTide(s, now, tideNow(s, now) - SPARK_TIDE);
				s.mind.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.4f,
						0.8f + 0.08f * Integer.bitCount(s.sparks));
			}
		}
		float tide = tideNow(s, now);
		if (y < TrialCourse.PADS[s.safePad].y() - TrialCourse.FALL) {
			Vec3 back = TrialCourse.padStart(s.origin, s.safePad);
			send(p, s, back, 0f);
			moveTide(s, now, Math.min(tide, (float) (back.z - s.origin.getZ()) - 9f));
			hurt(p, s, FALL_COST);
			if (s.part == TrialState.RUN) {
				say(s, 4);
			}
		} else if (z < tide && now >= s.safeUntil) {
			// it washes over them and throws them on
			s.safeUntil = now + 20;
			AbilityHelpers.launchSelf(p, new Vec3(0, 0.42, 0.75));
			moveTide(s, now, (float) z - 9f);
			hurt(p, s, TIDE_COST);
			if (s.part == TrialState.RUN) {
				say(s, 3);
			}
		}
		if (t % 40 == 0 && t > TIDE_WAIT) {
			s.mind.playSound(null, p.getX(), p.getY(), s.origin.getZ() + tide, SoundEvents.SCULK_CLICKING, SoundSource.HOSTILE, 1.6f, 0.4f);
			SymbioteSounds.organic(s.mind, p.getX(), p.getY(), s.origin.getZ() + tide, 1.0f, 0.45f);
		}
	}

	private static float tideNow(Session s, long now) {
		return s.tide + Math.max(0, now - s.tideAt) * TIDE_SPEED;
	}

	private static void moveTide(Session s, long now, float z) {
		s.tide = Math.max((float) TIDE_START, z);
		s.tideAt = Math.max(now, s.tideAt);
		s.dirty = true;
	}

	// ---- 2: face it

	private static void face(ServerPlayer p, Session s, int t) {
		Vec3 middle = TrialCourse.at(s.origin, 0, 0, TrialCourse.ARENA_Z);
		if (!(s.shadow != null && s.mind.getEntity(s.shadow) instanceof ShadowSelfEntity shadow)) {
			if (t > 20) {
				begin(p, s, TrialState.FACE); // it went missing: again, from the start of this part
			}
			return;
		}
		if (p.getY() < middle.y - TrialCourse.FALL || p.position().multiply(1, 0, 1).distanceTo(middle.multiply(1, 0, 1)) > TrialCourse.ARENA_R + 6) {
			send(p, s, middle, p.getYRot());
		}
		shadow.fight(p, middle, TrialCourse.ARENA_R);
		if (t > SHADOW_PATIENCE && t % 20 == 0 && s.part == TrialState.FACE) {
			hurt(p, s, 3f);
		}
	}

	/** {@code p}'s blow landed on the dark copy. */
	static void shadowHit(ServerPlayer p, ShadowSelfEntity shadow) {
		Session s = SESSIONS.get(p.getUUID());
		if (s == null || s.part != TrialState.FACE || !shadow.getUUID().equals(s.shadow)) {
			return;
		}
		SymbioteSounds.organic(s.mind, shadow.getX(), shadow.getY() + 1, shadow.getZ(), 1f, 1.1f);
		s.mind.playSound(null, shadow.getX(), shadow.getY(), shadow.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1f, 0.8f);
		float half = s.progress;
		setProgress(s, Math.min(1f, shadow.hits() / (float) SHADOW_HITS));
		if (half < 0.5f && s.progress >= 0.5f) {
			say(s, 7);
		}
		if (shadow.hits() >= SHADOW_HITS) {
			shadow.fallApart();
			begin(p, s, TrialState.HOLD);
		}
	}

	/** The dark copy hit them. */
	static void struck(ServerPlayer p, ShadowSelfEntity by, float cost) {
		Session s = SESSIONS.get(p.getUUID());
		if (s == null || s.part != TrialState.FACE) {
			return;
		}
		Vec3 away = p.position().subtract(by.position()).multiply(1, 0, 1);
		away = away.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : away.normalize();
		AbilityHelpers.launchSelf(p, new Vec3(away.x * 0.55, 0.3, away.z * 0.55));
		hurt(p, s, cost);
		if (s.part == TrialState.FACE && s.line != 6) {
			say(s, 6);
		}
	}

	// ---- 3: hold on

	private static void hold(ServerPlayer p, Session s, int t) {
		Vec3 middle = TrialCourse.at(s.origin, 0, 0, TrialCourse.LIGHT_Z);
		double far = p.position().subtract(middle).multiply(1, 0, 1).length();
		if (p.getY() < middle.y - TrialCourse.FALL || far > TrialCourse.DARK_R + 5) {
			send(p, s, middle, p.getYRot());
			far = 0;
		}
		int pulling = 0;
		for (int i = s.grips.size() - 1; i >= 0; i--) {
			if (s.mind.getEntity(s.grips.get(i)) instanceof GripEntity g) {
				if (g.damage() < GripEntity.TOUGH) {
					g.follow(p);
					pulling++;
				}
			} else {
				s.grips.remove(i);
			}
		}
		if (--s.nextGrip <= 0 && pulling < MOST_GRIPS) {
			s.nextGrip = s.held * 2 >= HOLD_TICKS ? GRIP_EVERY * 3 / 4 : GRIP_EVERY;
			grip(p, s, middle);
		}
		if (far <= TrialCourse.LIGHT_R + 0.3) {
			s.held++;
			setProgress(s, s.held / (float) HOLD_TICKS);
			if (s.held >= HOLD_TICKS / 2 && s.line != 10 && s.line != 9) {
				say(s, 10);
			}
			if (s.held >= HOLD_TICKS) {
				begin(p, s, TrialState.WON);
			}
		} else {
			if (s.line != 9 && t > 40) {
				say(s, 9);
			}
			hurt(p, s, DARK_COST);
		}
	}

	private static void grip(ServerPlayer p, Session s, Vec3 middle) {
		GripEntity g = SymbioteEntityTypes.GRIP.create(s.mind);
		if (g == null) {
			return;
		}
		// the first one comes from straight ahead, so everybody sees what it is
		double a = s.held < GRIP_EVERY && s.grips.isEmpty() ? Math.toRadians(p.getYRot() + 90) : s.mind.random.nextDouble() * Math.PI * 2;
		g.set(p, middle.add(Math.cos(a) * TrialCourse.DARK_R, 0.6 + s.mind.random.nextDouble() * 2.2, Math.sin(a) * TrialCourse.DARK_R));
		s.grips.add(g.getUUID());
		s.mind.addFreshEntity(g);
		SymbioteSounds.lash(p, 0.9f, 0.7f);
	}

	static void gripHit(ServerPlayer p, GripEntity g, boolean torn) {
		Session s = SESSIONS.get(p.getUUID());
		if (s != null) {
			SymbioteSounds.organic(s.mind, g.getX(), g.getY(), g.getZ(), 1f, torn ? 0.8f : 1.4f);
			if (torn) {
				s.held = Math.min(HOLD_TICKS - 1, s.held + TORN_WORTH);
				s.mind.playSound(null, g.getX(), g.getY(), g.getZ(), SoundEvents.SLIME_BLOCK_BREAK, SoundSource.PLAYERS, 1f, 0.6f);
			}
		}
	}

	// ---------------------------------------------------------------- will

	private static void setProgress(Session s, float v) {
		if (Math.abs(v - s.progress) > 0.002f) {
			s.progress = v;
			s.dirty = true;
		}
	}

	private static void hurt(ServerPlayer p, Session s, float cost) {
		s.will -= cost;
		s.dirty = true;
		if (cost >= 2f) {
			s.hurtAt = now(p.server);
			s.mind.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 0.7f, 0.6f);
		}
		if (s.will <= 0) {
			s.will = 0;
			begin(p, s, TrialState.LOST);
		}
	}

	private static void say(Session s, int line) {
		s.line = line;
		s.lineAt = now(s.mind.getServer());
		s.dirty = true;
	}

	private static void sync(ServerPlayer p, Session s) {
		s.dirty = false;
		p.setAttached(STATE, new TrialState(s.part, s.partAt, s.will, s.progress, s.tide, s.tideAt, TIDE_SPEED, s.line, s.lineAt, s.hurtAt, s.origin, s.sparks));
	}

	// ---------------------------------------------------------------- out again

	/** Lost or broken off: a short rest, and the next try goes on from where this one came to. */
	private static void notWon(Session s, long now) {
		WAIT.put(s.player, now + WAIT_TICKS);
		REACHED.put(s.player, new Reached(s.reached, now));
	}

	private static void win(ServerPlayer p, Session s) {
		REACHED.remove(p.getUUID());
		SymbioteEntity blob = wake(p, s);
		if (Symbiote.hasSymbiote(p)) {
			return;
		}
		if (s.blob == null && !s.free && !SymbioteVialItem.consumeFilledVial(p)) {
			p.displayClientMessage(Component.translatable("message.projecthero.symbiote_trial.lost").withStyle(ChatFormatting.GRAY), true);
			return;
		}
		com.projecthero.mod.grave.GraveboundCurse.award(p, "symbiote_mind");
		if (blob != null) {
			SymbioteBonding.bondNow(p, blob);
		} else {
			SymbioteBonding.bondFromVialNow(p); // out of the vial, or a free one that is gone: it is in them already
		}
	}

	/** Awake again, dizzy; the Symbiote is still there, or still in its vial. */
	private static void lose(ServerPlayer p, Session s) {
		wake(p, s);
		notWon(s, now(p.server));
		p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.CONFUSION, 100, 0, false, false, true));
		p.displayClientMessage(Component.translatable("message.projecthero.symbiote_trial.failed").withStyle(ChatFormatting.LIGHT_PURPLE), false);
		SymbioteSounds.organic(p.serverLevel(), p.getX(), p.getY(), p.getZ(), 0.8f, 0.5f);
	}

	/** Back into the body. Gives back the free Symbiote this was about, if it is still there. */
	private static SymbioteEntity wake(ServerPlayer p, Session s) {
		giveBackDrops(p, s);
		ServerLevel home = s.bodyDimension == null ? null : p.server.getLevel(s.bodyDimension);
		Entity body = home == null || s.body == null ? null : home.getEntity(s.body);
		goHome(p, body);
		SymbioteEntity blob = home != null && s.blob != null && home.getEntity(s.blob) instanceof SymbioteEntity b && b.isAlive() ? b : null;
		close(p.server, s);
		p.removeAttached(STATE);
		return blob;
	}

	/** To the body, else to where they stood, else to the world's spawn. */
	private static void goHome(ServerPlayer p, Entity body) {
		TrialReturn r = p.getAttached(RETURN);
		restoreFood(p);
		p.removeAttached(RETURN);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		if (body != null && body.level() instanceof ServerLevel l) {
			p.teleportTo(l, body.getX(), body.getY(), body.getZ(), r == null ? body.getYRot() : r.yRot(), r == null ? 0f : r.xRot());
			return;
		}
		ResourceLocation id = r == null ? null : ResourceLocation.tryParse(r.dimension());
		ServerLevel l = id == null ? null : p.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
		if (l != null) {
			p.teleportTo(l, r.x(), r.y(), r.z(), r.yRot(), r.xRot());
		} else {
			ServerLevel w = p.server.overworld();
			BlockPos at = w.getSharedSpawnPos();
			p.teleportTo(w, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 0f, 0f);
		}
	}

	private static void restoreFood(ServerPlayer p) {
		TrialReturn r = p.getAttached(RETURN);
		if (r != null) {
			p.getFoodData().setFoodLevel(r.food());
			p.getFoodData().setSaturation(r.saturation());
		}
	}

	/** Things dropped in the mind belong to the player still. */
	private static void giveBackDrops(ServerPlayer p, Session s) {
		if (s.mind.dimension() != DIMENSION) {
			return;
		}
		AABB all = new AABB(s.origin).inflate(60, 60, 300);
		for (ItemEntity e : s.mind.getEntitiesOfClass(ItemEntity.class, all)) {
			if (!p.getInventory().add(e.getItem())) {
				TrialReturn r = p.getAttached(RETURN);
				ResourceLocation id = r == null ? null : ResourceLocation.tryParse(r.dimension());
				ServerLevel l = id == null ? null : p.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
				if (l != null) {
					l.addFreshEntity(new ItemEntity(l, r.x(), r.y() + 0.5, r.z(), e.getItem().copy()));
				}
			}
			e.discard();
		}
	}

	private static void clearThings(Session s) {
		if (s.shadow != null) {
			UUID old = s.shadow;
			s.shadow = null;
			if (s.part != TrialState.HOLD && s.mind.getEntity(old) instanceof ShadowSelfEntity e) {
				e.discard(); // (a beaten one is seen coming apart first; it goes by itself)
			}
		}
		for (UUID g : s.grips) {
			if (s.mind.getEntity(g) instanceof GripEntity e) {
				e.discard();
			}
		}
		s.grips.clear();
	}

	private static void close(MinecraftServer server, Session s) {
		SESSIONS.remove(s.player, s);
		clearThings(s);
		ServerLevel home = s.bodyDimension == null ? null : server.getLevel(s.bodyDimension);
		if (home == null) {
			return;
		}
		if (s.body != null && home.getEntity(s.body) instanceof TrialBodyEntity b) {
			b.discard();
		}
		if (s.blob != null && home.getEntity(s.blob) instanceof SymbioteEntity b) {
			b.releaseBond();
		}
	}

	/** The operators' command: end it now, won or lost. False if {@code p} is in no trial. */
	public static boolean finish(ServerPlayer p, boolean won) {
		Session s = SESSIONS.get(p.getUUID());
		if (s == null) {
			return false;
		}
		if (won) {
			win(p, s);
		} else {
			lose(p, s);
		}
		return true;
	}

	/** The operators' command and the film: jump to a part. */
	public static boolean skipTo(ServerPlayer p, int part) {
		Session s = SESSIONS.get(p.getUUID());
		if (s == null) {
			return false;
		}
		begin(p, s, part);
		return true;
	}

	public static TrialState state(net.minecraft.world.entity.player.Player p) {
		return p.getAttached(STATE);
	}
}
