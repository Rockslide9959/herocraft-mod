package com.projecthero.mod.squad;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;

import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryRevive;
import com.projecthero.mod.ironman.suit.EraThreeCall;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.5 (user): squad knockdowns. A player in a squad who takes a killing blow is <b>knocked down</b> instead of dying --
 * as long as someone in their squad is still standing to pick them up -- and a squadmate brings them back by holding
 * right-click on them for 5 seconds. The full rule set (and the improvements on the user's idea) is in
 * {@code docs/SQUAD_KNOCKDOWN_REFERENCE.md}; in short:
 * <ul>
 *   <li>The knockdown is the <em>last</em> death check: every power's death save and a held Totem of Undying go first, and
 *       nothing that bypasses invulnerability ({@code /kill}, the void, a serum rejection) is ever turned into one.</li>
 *   <li>Knocked: 1 health, no damage taken or dealt, invisible to every mob's and boss's targeting (and to {@code BossThreat}),
 *       crawling (vanilla's 0.6-block swim/crawl pose, at vanilla's crawl speed), no jumping, sprinting, attacking, using,
 *       placing, breaking or opening anything, and no power keys (their packets are dropped, see
 *       {@code SquadKnockdownPayloadMixin}). Hunger and air are frozen.</li>
 *   <li>75 s on the clock, paused while being revived; a quick re-knock (within 60 s of being revived) gets 45 s, then 25 s.</li>
 *   <li>Nobody left standing for 5 s (everyone else knocked, dead, offline or in another dimension) = everyone knocked bleeds
 *       out. Holding jump for 3 s gives up. Logging out while knocked counts as bleeding out, except for the single-player /
 *       LAN host and a server shutting down: those resume the knockdown on the next join.</li>
 *   <li>Revived: stands up with 6 hearts, Resistance II and Regeneration I for 5 s, and 2 s in which nothing can hurt them.</li>
 * </ul>
 *
 * <p>State: the server's live table is {@link #KNOCKED_PLAYERS} (concurrent, because the payload filter asks it from the
 * network thread); every client learns who is knocked from the synced {@link #KNOCKED} attachment, which is what the crawl
 * pose, the input lock and the squad-only glow read on that side. All static tables are dropped by
 * {@link #clearSessionState} via {@code ServerStateReset}.
 */
public final class SquadKnockdown {
	// ---------------------------------------------------------------- tuning

	/** The knockdown's countdown: 75 s (user). */
	public static final int KNOCK_TICKS = 75 * 20;
	/** A re-knock within {@link #CHAIN_WINDOW_TICKS} of being revived shortens the countdown: 75 s, then 45 s, then 25 s. */
	public static final int[] CHAIN_TICKS = {KNOCK_TICKS, 45 * 20, 25 * 20};
	public static final int CHAIN_WINDOW_TICKS = 60 * 20;
	/** Hold right-click for 5 s straight (user): one reviver. */
	public static final int REVIVE_TICKS = 5 * 20;
	/** A revive is done at this much progress (a whole number every reviver count divides into). */
	public static final int REVIVE_UNITS = 600;
	/**
	 * v0.18.2 (user: "extra players reviving you should make it go faster"): progress per tick for 1, 2, and 3 or more revivers
	 * holding at once -- 5 s, 3.3 s, and 2.5 s at most (a crowd is not instant).
	 */
	private static final int[] REVIVE_STEP = {6, 9, 12};
	/**
	 * Holding right-click on an entity makes the vanilla client send an interact packet every 4 ticks, so a hold counts as
	 * unbroken while the last one is at most this old. Letting go or looking away stops the packets and resets the revive.
	 */
	public static final int HOLD_GRACE_TICKS = 6;
	/** How far a normal-sized reviver's eyes may be from the knocked player's body (bigger bodies: {@link #reviveReach}). */
	public static final double REVIVE_REACH = 3.5;
	/** A normal player's standing eye height: every block of eye height above it is a block more reach. */
	private static final double NORMAL_EYE = 1.62f;
	/** Hold jump this long to give up. */
	public static final int GIVE_UP_TICKS = 3 * 20;
	/** Nobody left who could revive for this long = bleed out (5 s, so a squadmate stepping through a portal is not fatal). */
	public static final int NO_REVIVER_GRACE_TICKS = 5 * 20;
	/** After a resume (the host reloading the world), friends get 30 s to join before the "nobody left" rule applies. */
	public static final int RESUME_NO_REVIVER_GRACE_TICKS = 30 * 20;
	public static final float KNOCKED_HEALTH = 1.0f;
	/** Revived with 6 hearts. */
	public static final float REVIVE_HEALTH = 12.0f;
	public static final int REVIVE_BUFF_TICKS = 5 * 20;
	/** 2 s in which nothing can hurt a revived player. */
	public static final int REVIVE_SHIELD_TICKS = 2 * 20;
	/** How far round a knocked player mobs are told to forget them. */
	private static final double FORGET_RADIUS = 64.0;

	public static final ResourceKey<DamageType> BLED_OUT = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectHeroMod.id("bled_out"));

	private static final ResourceLocation NO_JUMP = ProjectHeroMod.id("squad_knocked_no_jump");
	private static final ResourceLocation EARLY = ProjectHeroMod.id("squad_knockdown_early");
	private static final ResourceLocation LATE = ProjectHeroMod.id("squad_knockdown_late");

	/** Synced to every client (self and trackers): is this player knocked down? Not saved -- see {@link #SAVED}. */
	public static final AttachmentType<Boolean> KNOCKED = AttachmentRegistry.create(ProjectHeroMod.id("squad_knocked"),
			builder -> builder.initializer(() -> false).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** A knockdown the player left mid-way without it counting as a death (host leaving, server stopping): resumed on join. */
	public record Saved(int ticksLeft, int total) {
		public static final Codec<Saved> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("ticks_left").forGetter(Saved::ticksLeft),
				Codec.INT.fieldOf("total").forGetter(Saved::total)
		).apply(i, Saved::new));
	}

	public static final AttachmentType<Saved> SAVED = AttachmentRegistry.create(ProjectHeroMod.id("squad_knocked_saved"),
			builder -> builder.persistent(Saved.CODEC));

	// ---------------------------------------------------------------- the knocked-down event

	/**
	 * v0.18.7 (user: "for the powers where players lose control of themselves when they get downed they should go back down into
	 * their base form"): fired once, on the server, the moment a player is knocked down (a fresh knockdown and a resumed one),
	 * after they are in {@link #KNOCKED_PLAYERS} (so {@link #isKnocked} is already true) and before the 1 health, the crawl and
	 * the rest are put on them. Every power that takes the body away from its player (an AI driving it, a forced rampage, a giant
	 * form that can't be left) registers here from its own setup and ends that state through its own normal end path, so a
	 * downed player is back in base form, in control, at normal size, and the crawl pose and 0.6-block box apply to the base
	 * body. Each of those powers also refuses to start again while {@link #isKnocked}. One listener throwing never stops the
	 * knockdown or the other listeners.
	 */
	@FunctionalInterface
	public interface KnockedDown {
		void onKnockedDown(ServerPlayer player);
	}

	public static final Event<KnockedDown> KNOCKED_DOWN = EventFactory.createArrayBacked(KnockedDown.class, listeners -> player -> {
		for (KnockedDown l : listeners) {
			try {
				l.onKnockedDown(player);
			} catch (RuntimeException e) {
				ProjectHeroMod.LOGGER.error("A knocked-down listener failed for {}", player.getGameProfile().getName(), e);
			}
		}
	});

	// ---------------------------------------------------------------- state

	/** One live knockdown. */
	static final class Knock {
		final UUID id;
		final int total;
		int ticksLeft;
		/** v0.18.2: every squadmate holding right-click on them -> the server tick of their last hold packet (oldest first). */
		final Map<UUID, Integer> revivers = new java.util.LinkedHashMap<>();
		int progress;
		/** v0.18.11 (user): an Iron Man suit kneels by them: one more reviver. */
		boolean suit;
		int noReviverTicks;
		int noReviverGrace = NO_REVIVER_GRACE_TICKS;

		Knock(UUID id, int total, int ticksLeft) {
			this.id = id;
			this.total = total;
			this.ticksLeft = ticksLeft;
		}
	}

	/** Knocked player id -> their knockdown. Read from the network thread too (the payload filter). */
	private static final Map<UUID, Knock> KNOCKED_PLAYERS = new ConcurrentHashMap<>();
	/** Player id -> {server tick they were last revived, chain step of that knockdown}: shortens a quick re-knock. */
	private static final Map<UUID, long[]> RECENT = new HashMap<>();
	/** Player id -> server tick their post-revive protection ends. */
	private static final Map<UUID, Integer> SHIELD_UNTIL = new HashMap<>();

	private SquadKnockdown() {
	}

	// ---------------------------------------------------------------- setup

	public static void initialize() {
		PayloadTypeRegistry.playS2C().register(SquadKnockdownHudPayload.TYPE, SquadKnockdownHudPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SquadKnockdownGiveUpPayload.TYPE, SquadKnockdownGiveUpPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SquadKnockdownGiveUpPayload.TYPE,
				(payload, context) -> giveUp(context.player()));
		PayloadTypeRegistry.playC2S().register(SquadReviveHoldPayload.TYPE, SquadReviveHoldPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SquadReviveHoldPayload.TYPE, (payload, context) -> {
			if (context.player().serverLevel().getEntity(payload.targetId()) instanceof ServerPlayer target) {
				holdRevive(context.player(), target);
			}
		});

		// The knockdown is the last word before a death: after every death save (DEFAULT phase), before the orbit grave.
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(Event.DEFAULT_PHASE, LATE);
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(LATE, com.projecthero.mod.galactus.orbit.GalactusOrbit.GRAVE_PHASE);
		ServerLivingEntityEvents.ALLOW_DEATH.register(LATE, SquadKnockdown::allowDeath);
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) {
				Knock k = KNOCKED_PLAYERS.get(p.getUUID());
				if (k != null) {
					end(p, k);
				}
				RECENT.remove(p.getUUID());
				SHIELD_UNTIL.remove(p.getUUID());
			}
		});

		// Knocked players take no damage and deal none; nothing else gets to react to a hit that will not land.
		ServerLivingEntityEvents.ALLOW_DAMAGE.addPhaseOrdering(EARLY, Event.DEFAULT_PHASE);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(EARLY, SquadKnockdown::allowDamage);
		// v0.18.2 (user): a reviver who gets hurt keeps their grip -- only letting go, looking away or stepping out of reach breaks it.

		// Hands off: knocked players cannot attack, use, place, break or open anything (both sides, so nothing flickers).
		AttackEntityCallback.EVENT.addPhaseOrdering(EARLY, Event.DEFAULT_PHASE);
		AttackEntityCallback.EVENT.register(EARLY, (player, level, hand, entity, hit) ->
				isKnocked(player) || (!level.isClientSide() && isReviving(player)) ? InteractionResult.FAIL : InteractionResult.PASS);
		AttackBlockCallback.EVENT.addPhaseOrdering(EARLY, Event.DEFAULT_PHASE);
		AttackBlockCallback.EVENT.register(EARLY, (player, level, hand, pos, dir) ->
				isKnocked(player) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseBlockCallback.EVENT.addPhaseOrdering(EARLY, Event.DEFAULT_PHASE);
		UseBlockCallback.EVENT.register(EARLY, (player, level, hand, hit) ->
				isKnocked(player) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseItemCallback.EVENT.addPhaseOrdering(EARLY, Event.DEFAULT_PHASE);
		UseItemCallback.EVENT.register(EARLY, (player, level, hand) -> isKnocked(player)
				? InteractionResultHolder.fail(player.getItemInHand(hand)) : InteractionResultHolder.pass(player.getItemInHand(hand)));
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> !isKnocked(player));
		// Right-click on a knocked squadmate: the revive hold. Early, so no other "use a player" action (piggyback seats,
		// heals, ...) takes the click first.
		UseEntityCallback.EVENT.addPhaseOrdering(EARLY, Event.DEFAULT_PHASE);
		UseEntityCallback.EVENT.register(EARLY, (player, level, hand, entity, hit) -> {
			if (isKnocked(player)) {
				return InteractionResult.FAIL;
			}
			if (!(entity instanceof Player target) || !isKnocked(target)) {
				return InteractionResult.PASS;
			}
			if (level.isClientSide()) {
				return InteractionResult.CONSUME; // the server decides; CONSUME sends the packet without swinging the arm
			}
			return player instanceof ServerPlayer sp && target instanceof ServerPlayer st ? holdRevive(sp, st) : InteractionResult.PASS;
		});

		// the Void cannot keep a body that is down (the other lose-control powers register from their own setup)
		KNOCKED_DOWN.register(p -> {
			if (com.projecthero.mod.sentry.Sentry.inTakeover(p)) {
				com.projecthero.mod.sentry.VoidTakeover.end(p, com.projecthero.mod.sentry.VoidTakeover.End.DIED);
			}
		});

		ServerTickEvents.END_SERVER_TICK.register(SquadKnockdown::tick);
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("revive").requires(source -> source.hasPermission(2))
						.executes(ctx -> reviveCommand(ctx.getSource(), java.util.List.of(ctx.getSource().getPlayerOrException())))
						.then(Commands.argument("players", EntityArgument.players())
								.executes(ctx -> reviveCommand(ctx.getSource(), EntityArgument.getPlayers(ctx, "players"))))));

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> onDisconnect(handler.getPlayer(), server));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> onJoin(handler.getPlayer())));
	}

	/** {@code ServerStateReset}: the live tables hold boss bars that hold players. */
	public static void clearSessionState() {
		KNOCKED_PLAYERS.clear();
		SentryRevive.clearSessionState();
		RECENT.clear();
		SHIELD_UNTIL.clear();
	}

	// ---------------------------------------------------------------- queries

	/** Side-aware: the server's table on the server, the synced attachment on a client. */
	public static boolean isKnocked(Entity entity) {
		if (!(entity instanceof Player player)) {
			return false;
		}
		if (player.level() != null && player.level().isClientSide()) {
			return player.getAttachedOrElse(KNOCKED, false);
		}
		return KNOCKED_PLAYERS.containsKey(player.getUUID());
	}

	/** Server: ticks left on {@code player}'s countdown, 0 when not knocked. */
	public static int ticksLeft(Player player) {
		Knock k = KNOCKED_PLAYERS.get(player.getUUID());
		return k == null ? 0 : k.ticksLeft;
	}

	/** Server: the full length of {@code player}'s current countdown, 0 when not knocked. */
	public static int totalTicks(Player player) {
		Knock k = KNOCKED_PLAYERS.get(player.getUUID());
		return k == null ? 0 : k.total;
	}

	/** Server: revive ticks held on {@code player} so far. */
	public static int reviveProgress(Player player) {
		Knock k = KNOCKED_PLAYERS.get(player.getUUID());
		return k == null ? 0 : k.progress;
	}

	/** Server: is {@code player} holding right-click on a knocked squadmate right now? */
	public static boolean isReviving(Player player) {
		if (player.getServer() == null) {
			return false;
		}
		int now = player.getServer().getTickCount();
		for (Knock k : KNOCKED_PLAYERS.values()) {
			Integer last = k.revivers.get(player.getUUID());
			if (last != null && now - last <= HOLD_GRACE_TICKS) {
				return true;
			}
		}
		return false;
	}

	/** Server: is the post-revive protection still up? */
	public static boolean shielded(Player player) {
		Integer until = SHIELD_UNTIL.get(player.getUUID());
		return until != null && player.getServer() != null && player.getServer().getTickCount() < until;
	}

	/**
	 * The packet filter (network thread): a knocked player's power-key and ability packets are dropped. Only this mod's own
	 * packets are touched, and the squad screen's friendly-fire switch and the give-up hold still get through.
	 */
	public static boolean blocksPayload(ServerPlayer player, ResourceLocation id) {
		if (player == null || id == null || !ProjectHeroMod.MOD_ID.equals(id.getNamespace())
				|| !KNOCKED_PLAYERS.containsKey(player.getUUID())) {
			return false;
		}
		return !id.getPath().startsWith("squad_");
	}

	/**
	 * Could {@code mate} pick {@code downed} up at all (not counting reach): a different player in the same squad, alive,
	 * not a spectator, not knocked themselves, in charge of their own body ({@link #bodyTaken}), in the same dimension.
	 */
	public static boolean standingFor(ServerPlayer mate, ServerPlayer downed) {
		return mate != null && !com.projecthero.mod.space.mars.trials.TrialsGuard.collared(mate) && mate != downed && !mate.getUUID().equals(downed.getUUID()) && mate.isAlive() && !mate.isDeadOrDying()
				&& !mate.isSpectator() && !mate.hasDisconnected() && !KNOCKED_PLAYERS.containsKey(mate.getUUID()) && !bodyTaken(mate)
				&& mate.level() == downed.level() && SquadManager.get(downed.server).sameSquad(mate.getUUID(), downed.getUUID());
	}

	/**
	 * Something else is driving {@code player}'s body (a Hulk rampage, the Void, Khaji-Da, Nabu), so they can't revive anyone.
	 * Both sides.
	 */
	public static boolean bodyTaken(Player player) {
		return com.projecthero.mod.hulk.HulkControl.rampaging(player) || com.projecthero.mod.sentry.Sentry.inTakeover(player)
				|| com.projecthero.mod.bluebeetle.KhajiDaTakeover.active(player) || com.projecthero.mod.doctorfate.DoctorFate.possessed(player);
	}

	/**
	 * v0.18.2: how much higher than a normal player's {@code player}'s eyes sit above the feet of the body they control: 0 for a
	 * normal or small body, about 3.8 for a 6-block Hulk. A Titan Shifter and a Hard-Light Mech pilot ride their big body, so
	 * theirs is measured from its feet. Both sides.
	 */
	public static double extraEyeHeight(Player player) {
		double eye = player.getEyeHeight();
		if (com.projecthero.mod.titanshifter.entity.TitanFormEntity.isOwnerRider(player)
				|| com.projecthero.mod.greenlantern.mech.HardLightMechEntity.isPilot(player)) {
			eye = player.getEyeY() - player.getVehicle().getY();
		}
		return Math.max(0.0, eye - NORMAL_EYE);
	}

	/** How far {@code player}'s eyes may be from a knocked body to revive it: {@link #REVIVE_REACH}, more for a tall body. */
	public static double reviveReach(Player player) {
		return REVIVE_REACH + extraEyeHeight(player);
	}

	/** Is anyone in {@code player}'s squad still standing to revive them? */
	public static boolean hasStandingSquadmate(ServerPlayer player) {
		for (ServerPlayer mate : com.projecthero.mod.space.mars.trials.Trials.teammates(player)) { // v0.18.2: strangers caught together
			if (standingFor(mate, player)) {
				return true;
			}
		}
		Squad squad = SquadManager.get(player.server).squadOf(player.getUUID());
		if (squad == null) {
			return false;
		}
		for (UUID id : squad.members()) {
			if (!id.equals(player.getUUID()) && standingFor(player.server.getPlayerList().getPlayer(id), player)) {
				return true;
			}
		}
		return false;
	}

	// ---------------------------------------------------------------- hooks

	/** {@code ALLOW_DEATH}, last phase: a killing blow on a squad member with a squadmate standing knocks them down instead. */
	private static boolean allowDeath(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayer p) || !wouldKnock(p, source)) {
			return true;
		}
		knock(p);
		return false;
	}

	/**
	 * Would a killing blow from {@code source} knock {@code p} down (rather than kill them)? v0.18.7: public so a takeover's own
	 * death hold (Nabu's possession) can step aside for the knockdown.
	 */
	public static boolean wouldKnock(ServerPlayer p, DamageSource source) {
		if (p.isSpectator() || KNOCKED_PLAYERS.containsKey(p.getUUID())) {
			return false; // a knocked player dying (/kill, the void, bleeding out) just dies
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(BLED_OUT)) {
			return false; // /kill, the void, serum rejection: nothing to crawl away from
		}
		if (com.projecthero.mod.galactus.orbit.GalactusOrbit.totemWillSave(p, source)) {
			return false; // vanilla fires the held totem right after this hook
		}
		return hasStandingSquadmate(p) || SentryRevive.wouldHelp(p); // nobody to pick you up (v0.18.11: no Iron Man suit either) = a death
	}

	/**
	 * v0.18.7: a move that finishes off whatever lived through its blow ({@code setHealth(0)} + {@code die}, or {@code kill()}) asks this
	 * first. True if {@code t} is a player the knockdown has taken (a knocked player is alive at 1 health and takes no damage, so the
	 * finish would kill them outright) or would take: a player some other death save kept alive while a squadmate stands is knocked down
	 * here instead. The move must then leave them be. False (finish as before) for mobs and for players with nobody to pick them up.
	 */
	public static boolean sparedFromFinish(LivingEntity t, DamageSource source) {
		if (!(t instanceof ServerPlayer p)) {
			return false;
		}
		if (KNOCKED_PLAYERS.containsKey(p.getUUID())) {
			return true;
		}
		if (p.isAlive() && wouldKnock(p, source)) {
			knock(p);
			return true;
		}
		return false;
	}

	private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(BLED_OUT)) {
			return true;
		}
		if (entity instanceof Player p && (KNOCKED_PLAYERS.containsKey(p.getUUID()) || shielded(p))) {
			return false;
		}
		return !(source.getEntity() instanceof Player dealer && KNOCKED_PLAYERS.containsKey(dealer.getUUID()));
	}

	private static void onDisconnect(ServerPlayer p, MinecraftServer server) {
		Knock k = KNOCKED_PLAYERS.get(p.getUUID());
		if (k == null) {
			return;
		}
		if (!server.isRunning() || server.isSingleplayerOwner(p.getGameProfile())) {
			// the world is closing under them: not a death -- the knockdown carries on when they are back
			p.setAttached(SAVED, new Saved(Math.max(1, k.ticksLeft), k.total));
			end(p, k);
			return;
		}
		bleedOut(p); // logging out while knocked counts as bleeding out
	}

	private static void onJoin(ServerPlayer p) {
		Saved saved = p.getAttached(SAVED);
		if (saved == null) {
			return;
		}
		p.removeAttached(SAVED);
		if (!p.isAlive() || p.isDeadOrDying()) {
			return;
		}
		Knock k = new Knock(p.getUUID(), Math.max(1, saved.total()), Math.max(1, saved.ticksLeft()));
		k.noReviverGrace = RESUME_NO_REVIVER_GRACE_TICKS;
		start(p, k, false);
	}

	// ---------------------------------------------------------------- knock / revive / bleed out

	/** Knock {@code p} down now (the death hook, and the tests). The countdown is shortened for a quick re-knock. */
	public static void knock(ServerPlayer p) {
		if (KNOCKED_PLAYERS.containsKey(p.getUUID())) {
			return;
		}
		long now = p.server.getTickCount();
		long[] rec = RECENT.get(p.getUUID());
		int step = 0;
		if (rec != null && now - rec[0] <= CHAIN_WINDOW_TICKS) {
			step = (int) Math.min(rec[1] + 1, CHAIN_TICKS.length - 1);
		}
		RECENT.put(p.getUUID(), new long[] {Long.MIN_VALUE / 2, step});
		int total = CHAIN_TICKS[step];
		start(p, new Knock(p.getUUID(), total, total), true);
	}

	private static void start(ServerPlayer p, Knock k, boolean fresh) {
		KNOCKED_PLAYERS.put(p.getUUID(), k);
		p.setAttached(KNOCKED, true);
		// v0.18.7: every lose-control power lets go and drops back to base form first (Great Ape, Hulk, Khaji-Da, ...)
		KNOCKED_DOWN.invoker().onKnockedDown(p);
		p.setHealth(KNOCKED_HEALTH);
		p.setAbsorptionAmount(0.0f);
		p.clearFire();
		p.setSprinting(false);
		p.stopUsingItem();
		p.stopFallFlying();
		p.stopRiding();
		p.ejectPassengers();
		p.fallDistance = 0.0f;
		if (p.getAbilities().flying && !p.isCreative()) {
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		}
		AttributeInstance jump = p.getAttribute(Attributes.JUMP_STRENGTH);
		if (jump != null) {
			jump.addOrUpdateTransientModifier(new AttributeModifier(NO_JUMP, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		forgetAsTarget(p);
		if (fresh) {
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_BIG_FALL, SoundSource.PLAYERS, 0.9f, 0.7f);
			tellSquad(p, Component.translatable("projecthero.knockdown.down", p.getDisplayName())
					.withStyle(ChatFormatting.RED), false);
		}
	}

	/** Every mob that was after {@code p} lets go (bosses drop them through {@code BossTargets}). */
	private static void forgetAsTarget(ServerPlayer p) {
		AABB box = p.getBoundingBox().inflate(FORGET_RADIUS);
		for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, box, m -> true)) {
			if (mob.getTarget() == p) {
				mob.setTarget(null);
			}
			Brain<?> brain = mob.getBrain();
			if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET) && brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == p) {
				brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
			}
			if (brain.hasMemoryValue(MemoryModuleType.ANGRY_AT) && p.getUUID().equals(brain.getMemory(MemoryModuleType.ANGRY_AT).orElse(null))) {
				brain.eraseMemory(MemoryModuleType.ANGRY_AT);
			}
		}
	}

	/** The revive hold, called for every {@link SquadReviveHoldPayload} or interact packet (every 4 ticks while right-click is held on the knocked player). */
	public static InteractionResult holdRevive(ServerPlayer reviver, ServerPlayer target) {
		Knock k = KNOCKED_PLAYERS.get(target.getUUID());
		if (k == null || !SquadManager.get(target.server).sameSquad(reviver.getUUID(), target.getUUID())) {
			return InteractionResult.PASS; // only squadmates can revive
		}
		if (!standingFor(reviver, target) || !inReach(reviver, target)) {
			return InteractionResult.CONSUME;
		}
		int now = reviver.server.getTickCount();
		if (!k.revivers.containsKey(reviver.getUUID())) {
			// several squadmates may revive one player together, but each reviver helps one player at a time
			for (Knock other : KNOCKED_PLAYERS.values()) {
				if (other != k) {
					dropReviver(reviver.server, other, reviver.getUUID());
				}
			}
		}
		k.revivers.put(reviver.getUUID(), now);
		return InteractionResult.CONSUME;
	}

	/** Both sides: is {@code target}'s body within {@code reviver}'s {@link #reviveReach}? */
	public static boolean inReach(Player reviver, Player target) {
		Vec3 eye = reviver.getEyePosition();
		AABB b = target.getBoundingBox();
		double dx = Math.max(Math.max(b.minX - eye.x, 0.0), eye.x - b.maxX);
		double dy = Math.max(Math.max(b.minY - eye.y, 0.0), eye.y - b.maxY);
		double dz = Math.max(Math.max(b.minZ - eye.z, 0.0), eye.z - b.maxZ);
		double reach = reviveReach(reviver);
		return dx * dx + dy * dy + dz * dz <= reach * reach;
	}

	/** Progress per tick with {@code revivers} squadmates holding at once (0 with nobody). */
	public static int reviveStep(int revivers) {
		return revivers <= 0 ? 0 : REVIVE_STEP[Math.min(revivers, REVIVE_STEP.length) - 1];
	}

	/** {@code id} stops reviving {@code k}: their bar goes, and the revive starts over once nobody is left holding. */
	private static void dropReviver(MinecraftServer server, Knock k, UUID id) {
		if (k.revivers.remove(id) == null) {
			return;
		}
		ServerPlayer r = server.getPlayerList().getPlayer(id);
		if (r != null) {
			sendHud(r, SquadKnockdownHudPayload.none());
		}
		if (k.revivers.isEmpty() && !k.suit) {
			k.progress = 0;
		}
	}

	/** The give-up hold finished (client), re-checked here: still knocked and nobody mid-revive. */
	public static boolean giveUp(ServerPlayer p) {
		Knock k = KNOCKED_PLAYERS.get(p.getUUID());
		if (k == null || ((!k.revivers.isEmpty() || k.suit) && k.progress > 0)) {
			return false;
		}
		bleedOut(p);
		return true;
	}

	/**
	 * v0.18.2 (user): {@code /revive [players]} (cheats): every knocked one stands up exactly as after a squadmate's revive. Not
	 * knocked (alive and standing, or already dead) = a message and nothing else. Returns how many stood up.
	 */
	public static int reviveCommand(CommandSourceStack source, java.util.Collection<ServerPlayer> players) {
		int done = 0;
		for (ServerPlayer p : players) {
			if (!KNOCKED_PLAYERS.containsKey(p.getUUID())) {
				source.sendFailure(Component.translatable("commands.projecthero.revive.not_knocked", p.getGameProfile().getName()));
				continue;
			}
			revive(p, null);
			done++;
			source.sendSuccess(() -> Component.translatable("commands.projecthero.revive.done", p.getGameProfile().getName()), true);
		}
		return done;
	}

	/** Stand {@code p} up: 6 hearts, Resistance II and Regeneration I for 5 s, 2 s untouchable. */
	public static void revive(ServerPlayer p, ServerPlayer reviver) {
		Knock k = KNOCKED_PLAYERS.get(p.getUUID());
		if (k == null) {
			return;
		}
		end(p, k);
		int now = p.server.getTickCount();
		long[] rec = RECENT.get(p.getUUID());
		RECENT.put(p.getUUID(), new long[] {now, rec == null ? 0 : rec[1]});
		SHIELD_UNTIL.put(p.getUUID(), now + REVIVE_SHIELD_TICKS);
		p.setHealth(Math.min(p.getMaxHealth(), REVIVE_HEALTH));
		p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, REVIVE_BUFF_TICKS, 1));
		p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, REVIVE_BUFF_TICKS, 0));
		p.serverLevel().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 0.6, p.getZ(), 24, 0.35, 0.45, 0.35, 0.22);
		p.serverLevel().sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.2, p.getZ(), 4, 0.4, 0.3, 0.4, 0.0);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.3f, 1.6f);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.35f, 1.4f);
		if (reviver != null) {
			tellSquad(p, Component.translatable("projecthero.knockdown.revived", reviver.getDisplayName(),
					p.getDisplayName()).withStyle(ChatFormatting.GREEN), true);
		}
	}

	/** The countdown ran out, they gave up, nobody was left, or they logged out: a real death ("bled out"). */
	public static void bleedOut(ServerPlayer p) {
		Knock k = KNOCKED_PLAYERS.get(p.getUUID());
		if (k != null) {
			end(p, k);
		}
		RECENT.remove(p.getUUID());
		DamageSource source = new DamageSource(p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(BLED_OUT));
		boolean landed = p.hurt(source, 1.0e6f);
		if (!landed && p.isAlive() && !p.isDeadOrDying()) {
			// something vetoed the damage itself (an immunity window): the knockdown is over all the same
			p.setHealth(0.0f);
			p.die(source);
		}
	}

	/** Lift the knockdown (revive, death, logout): table, attachment, jump lock, bar, HUDs. */
	private static void end(ServerPlayer p, Knock k) {
		KNOCKED_PLAYERS.remove(k.id);
		SentryRevive.over(p);
		p.setAttached(KNOCKED, false);
		AttributeInstance jump = p.getAttribute(Attributes.JUMP_STRENGTH);
		if (jump != null) {
			jump.removeModifier(NO_JUMP);
		}
		sendHud(p, SquadKnockdownHudPayload.none());
		for (UUID id : k.revivers.keySet()) {
			ServerPlayer r = p.server.getPlayerList().getPlayer(id);
			if (r != null) {
				sendHud(r, SquadKnockdownHudPayload.none());
			}
		}
	}

	/** Test/command hook: drop a knockdown with no death and no revive. */
	public static void clear(ServerPlayer p) {
		Knock k = KNOCKED_PLAYERS.get(p.getUUID());
		if (k != null) {
			end(p, k);
		}
		RECENT.remove(p.getUUID());
		SHIELD_UNTIL.remove(p.getUUID());
	}

	/** Test hook: set the countdown. */
	public static void setTicksLeft(ServerPlayer p, int ticks) {
		Knock k = KNOCKED_PLAYERS.get(p.getUUID());
		if (k != null) {
			k.ticksLeft = ticks;
		}
	}

	// ---------------------------------------------------------------- tick

	private static void tick(MinecraftServer server) {
		if (KNOCKED_PLAYERS.isEmpty()) {
			if (!SHIELD_UNTIL.isEmpty() && server.getTickCount() % 200 == 0) {
				int now = server.getTickCount();
				SHIELD_UNTIL.values().removeIf(until -> until <= now);
			}
			return;
		}
		int now = server.getTickCount();
		for (Knock k : new ArrayList<>(KNOCKED_PLAYERS.values())) {
			ServerPlayer p = server.getPlayerList().getPlayer(k.id);
			if (p == null) {
				KNOCKED_PLAYERS.remove(k.id);
				continue;
			}
			tickOne(server, p, k, now);
		}
	}

	private static void tickOne(MinecraftServer server, ServerPlayer p, Knock k, int now) {
		if (!p.isAlive() || p.isDeadOrDying()) {
			end(p, k);
			return;
		}
		// the body holds still at a sliver: no regen, no hunger, no drowning, no fire, no fall
		if (p.getHealth() != KNOCKED_HEALTH) {
			p.setHealth(KNOCKED_HEALTH);
		}
		p.setAirSupply(p.getMaxAirSupply());
		p.getFoodData().setExhaustion(0.0f);
		if (p.isOnFire()) {
			p.clearFire();
		}
		if (p.isSprinting()) {
			p.setSprinting(false);
		}
		p.fallDistance = 0.0f;

		IronManSentryEntity suit = SentryRevive.helper(p); // v0.18.11 (user): on its way, or kneeling already
		k.suit = SentryRevive.holds(suit);
		java.util.List<ServerPlayer> revivers = new ArrayList<>();
		for (Map.Entry<UUID, Integer> e : new ArrayList<>(k.revivers.entrySet())) {
			ServerPlayer r = server.getPlayerList().getPlayer(e.getKey());
			if (r == null || now - e.getValue() > HOLD_GRACE_TICKS || !standingFor(r, p) || !inReach(r, p)) {
				dropReviver(server, k, e.getKey());
			} else {
				revivers.add(r);
			}
		}
		ServerPlayer reviver = revivers.isEmpty() ? null : revivers.get(0);
		if (reviver == null && !k.suit) {
			k.progress = 0;
		}
		if (reviver != null || k.suit) {
			k.progress += reviveStep(revivers.size() + (k.suit ? 1 : 0));
			k.noReviverTicks = 0;
			if (k.progress >= REVIVE_UNITS) {
				revive(p, reviver);
				if (k.suit) {
					SentryRevive.paid(suit, p);
					if (reviver == null) {
						tellSquad(p, Component.translatable("projecthero.knockdown.revived", EraThreeCall.name(suit.suitId()), p.getDisplayName())
								.withStyle(ChatFormatting.GREEN), false);
					}
				}
				return;
			}
		} else {
			if (suit != null || hasStandingSquadmate(p)) {
				k.noReviverTicks = 0;
			} else if (++k.noReviverTicks >= k.noReviverGrace) {
				bleedOut(p); // the whole squad is down (or gone): nobody is coming
				return;
			}
			k.ticksLeft--;
			if (k.ticksLeft <= 0) {
				bleedOut(p);
				return;
			}
		}

		// the countdown bar under the knocked player's crosshair drains with this, and turns white while a revive pauses it
		sendHud(p, new SquadKnockdownHudPayload(SquadKnockdownHudPayload.MODE_KNOCKED, k.ticksLeft, k.total, k.progress, REVIVE_UNITS,
				reviver != null ? reviver.getDisplayName().getString() : suit != null ? EraThreeCall.name(suit.suitId()).getString() : ""));
		for (ServerPlayer r : revivers) {
			// every reviver sees the one shared bar
			sendHud(r, new SquadKnockdownHudPayload(SquadKnockdownHudPayload.MODE_REVIVING, k.ticksLeft, k.total, k.progress,
					REVIVE_UNITS, p.getDisplayName().getString()));
		}
	}

	// ---------------------------------------------------------------- messaging

	private static void sendHud(ServerPlayer p, SquadKnockdownHudPayload payload) {
		if (ServerPlayNetworking.canSend(p, SquadKnockdownHudPayload.TYPE)) {
			ServerPlayNetworking.send(p, payload);
		}
	}

	/** Chat line to the squad; the knocked player themselves only when {@code includeSelf} (their screen shows just the bar). */
	private static void tellSquad(ServerPlayer p, Component message, boolean includeSelf) {
		Squad squad = SquadManager.get(p.server).squadOf(p.getUUID());
		if (squad == null) {
			return;
		}
		for (UUID id : squad.members()) {
			if (!includeSelf && id.equals(p.getUUID())) {
				continue;
			}
			ServerPlayer member = p.server.getPlayerList().getPlayer(id);
			if (member != null) {
				member.sendSystemMessage(message);
			}
		}
	}
}
