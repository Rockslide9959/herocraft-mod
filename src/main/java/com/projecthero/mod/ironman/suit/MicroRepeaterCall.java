package com.projecthero.mod.ironman.suit;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlock;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;
import com.projecthero.mod.ironman.suit.flight.SuitFlight;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user): the <b>Subdermal Micro-Repeaters</b> suit call (server half). Worn in the Stark Gear slot (Shift + N), they
 * let a Mk VI or later suit ({@link #SUITS}) be called; the call ({@link IronManSuitCall#deliver}) then runs this instead of the
 * couriers: the suit steps off its platform (when that platform is loaded and in range, else its parts come in from the
 * platform's bearing), breaks into twelve parts ({@link MicroRepeaterSchedule}) that fly in one by one in a random order --
 * faceplate always last -- and build themselves onto the wearer. Each real armour piece goes on the tick its last part has
 * finished building ({@link MicroRepeaterSchedule.Timing#equipAt}).
 *
 * <p>The four real stacks ride on the player ({@link ModAttachments#MICRO_REPEATER_STACKS}, persistent) from the moment they
 * leave the rack until they are worn, so nothing can be lost or duplicated: logging out or changing dimension finishes the call
 * at once (everything goes on), death drops what was still on its way where the player died (kept with keepInventory) like the
 * rest of the suit, and a call saved mid-way (a crash) finishes on the next join. The timetable rides in
 * {@link ModAttachments#MICRO_REPEATER_CALL}, synced to every viewer. While it runs the usual suit-up transition holds the
 * abilities, flight and armour slots.
 *
 * <p>The Hulkbuster ({@code mark_8}) is not on the list: it keeps its own Veronica orbital call, and its 3-block body does not
 * split into these twelve player-sized parts.
 */
public final class MicroRepeaterCall {
	/** Mk VI ({@code mark_2}), Mk VII Centurion ({@code mark_6}), Mk VIII Space ({@code mark_vii}), Mk IX Inferno ({@code mark_9}). */
	public static final Set<String> SUITS = java.util.stream.Stream.concat(java.util.stream.Stream.of("mark_2", "mark_6", "mark_vii", "mark_9"),
			java.util.stream.Stream.concat(EraThree.SUITS.stream(), java.util.stream.Stream.of(EraFour.EXTREMIS))).collect(java.util.stream.Collectors.toUnmodifiableSet()); // v0.18.11: + Era III
	/** How far in front of the pad's centre the suit stands once it has stepped off (blocks). */
	public static final double STEP_DISTANCE = 1.1;
	/**
	 * The timetable stays synced this long after the faceplate has shut, so viewers keep drawing the last parts until the real
	 * helmet is showing (a fresh piece waits a few ticks for its clock, {@code IronManSuitReveal}).
	 */
	public static final int LINGER_TICKS = 8;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };

	private MicroRepeaterCall() {
	}

	/**
	 * One call, as every viewer knows it. {@code kind} ({@link MicroRepeaterSchedule#KIND_PLATFORM} / {@code KIND_SENTRY}) says what the
	 * suit stood on; {@code platform} is the pad it walked off, {@code origin} where it comes apart; {@code equipped} has a bit per slot
	 * (0 head .. 3 feet) once its real piece is worn. {@code dock}: the age at which the first part began its last stretch onto the body
	 * (-1 = none has yet). {@code landed}: per part the age it locked on at, times two, plus one if it came as a rescue part; -1 = still in
	 * the air. Where the ones in the air are is not here: that comes every tick ({@code flight.SuitFlightPayload}).
	 */
	public record State(String suitId, long start, long seed, int kind, Optional<BlockPos> platform, double ox, double oy, double oz,
			float facingYaw, int equipped, int situation, boolean rush, int dock, List<Integer> landed) {
		public static final List<Integer> NONE = java.util.Collections.nCopies(MicroRepeaterSchedule.COUNT, -1);
		public static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("suit").forGetter(State::suitId),
				Codec.LONG.fieldOf("start").forGetter(State::start),
				Codec.LONG.fieldOf("seed").forGetter(State::seed),
				Codec.INT.optionalFieldOf("kind", MicroRepeaterSchedule.KIND_PLATFORM).forGetter(State::kind),
				BlockPos.CODEC.optionalFieldOf("platform").forGetter(State::platform),
				Codec.DOUBLE.fieldOf("ox").forGetter(State::ox),
				Codec.DOUBLE.fieldOf("oy").forGetter(State::oy),
				Codec.DOUBLE.fieldOf("oz").forGetter(State::oz),
				Codec.FLOAT.fieldOf("yaw").forGetter(State::facingYaw),
				Codec.INT.fieldOf("equipped").forGetter(State::equipped),
				Codec.INT.optionalFieldOf("situation", MicroRepeaterSchedule.CALM).forGetter(State::situation),
				Codec.BOOL.optionalFieldOf("rush", false).forGetter(State::rush),
				Codec.INT.optionalFieldOf("dock", -1).forGetter(State::dock),
				Codec.INT.listOf().optionalFieldOf("landed", NONE).forGetter(State::landed)).apply(i, State::new));

		public static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = StreamCodec.of(State::write, State::read);

		public State {
			landed = landed.size() == MicroRepeaterSchedule.COUNT ? List.copyOf(landed) : NONE;
		}

		private static void write(RegistryFriendlyByteBuf buf, State s) {
			buf.writeUtf(s.suitId);
			buf.writeLong(s.start);
			buf.writeLong(s.seed);
			buf.writeVarInt(s.kind);
			buf.writeOptional(s.platform, (b, p) -> b.writeBlockPos(p));
			buf.writeDouble(s.ox);
			buf.writeDouble(s.oy);
			buf.writeDouble(s.oz);
			buf.writeFloat(s.facingYaw);
			buf.writeVarInt(s.equipped);
			buf.writeVarInt(s.situation);
			buf.writeBoolean(s.rush);
			buf.writeVarInt(s.dock + 1);
			for (int v : s.landed) {
				buf.writeVarInt(v + 1);
			}
		}

		private static State read(RegistryFriendlyByteBuf buf) {
			String suit = buf.readUtf();
			long start = buf.readLong(), seed = buf.readLong();
			int kind = buf.readVarInt();
			Optional<BlockPos> pad = buf.readOptional(b -> b.readBlockPos());
			double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
			float yaw = buf.readFloat();
			int equipped = buf.readVarInt(), sit = buf.readVarInt();
			boolean rush = buf.readBoolean();
			int dock = buf.readVarInt() - 1;
			List<Integer> landed = new ArrayList<>();
			for (int i = 0; i < MicroRepeaterSchedule.COUNT; i++) {
				landed.add(buf.readVarInt() - 1);
			}
			return new State(suit, start, seed, kind, pad, x, y, z, yaw, equipped, sit, rush, dock, landed);
		}

		public boolean sentry() {
			return kind == MicroRepeaterSchedule.KIND_SENTRY;
		}

		public Vec3 origin() {
			return new Vec3(ox, oy, oz);
		}

		public MicroRepeaterSchedule.Timing timing() {
			int[] at = new int[MicroRepeaterSchedule.COUNT];
			boolean[] fast = new boolean[MicroRepeaterSchedule.COUNT];
			for (int i = 0; i < at.length; i++) {
				int v = landed.get(i);
				at[i] = v < 0 ? -1 : v >> 1;
				fast[i] = v >= 0 && (v & 1) != 0;
			}
			return new MicroRepeaterSchedule.Timing(kind, rush, at, fast, MicroRepeaterSchedule.plates(suitId));
		}

		/** Has part {@code p} finished building on at {@code age}? (Both sides: what is online.) */
		public boolean built(MicroRepeaterSchedule.Part p, float age) {
			return age >= timing().done(p);
		}

		/** Is part {@code p} on the body (locked on, whether or not it has unfolded yet)? */
		public boolean on(MicroRepeaterSchedule.Part p) {
			return landed.get(p.ordinal()) >= 0;
		}

		public boolean allOn() {
			for (int v : landed) {
				if (v < 0) {
					return false;
				}
			}
			return true;
		}

		public boolean worn(EquipmentSlot slot) {
			return (equipped & (1 << bit(slot))) != 0;
		}

		State withEquipped(int mask) {
			return new State(suitId, start, seed, kind, platform, ox, oy, oz, facingYaw, mask, situation, rush, dock, landed);
		}

		State withSituation(int sit) {
			return new State(suitId, start, seed, kind, platform, ox, oy, oz, facingYaw, equipped, sit, rush, dock, landed);
		}

		public State withDock(int at) {
			return new State(suitId, start, seed, kind, platform, ox, oy, oz, facingYaw, equipped, situation, rush, at, landed);
		}

		public State withLanded(MicroRepeaterSchedule.Part p, int age, boolean fast) {
			List<Integer> l = new ArrayList<>(landed);
			l.set(p.ordinal(), age << 1 | (fast ? 1 : 0));
			return new State(suitId, start, seed, kind, platform, ox, oy, oz, facingYaw, equipped, situation, rush, dock, l);
		}
	}

	/** When the next part may start its last stretch, and since when its turn has been waited for. */
	public static class Turn {
		long nextAt, turnSince = -1;
	}

	/** What a running call needs beyond the synced {@link State}: its flight. Rebuilt never -- a call without one finishes at once. */
	private static final class Run extends Turn {
		SuitFlight flight;
		/** The pad's middle: where the parts start if the suit's own place is walled in. */
		Vec3 pad;
		/** How the suit was moving when it was called. */
		Vec3 drift = Vec3.ZERO;
		int stuckIn;
		/** v0.18.11: whoever it is coming off, or null. */
		net.minecraft.world.entity.LivingEntity wearer;
		/** v0.18.11: they have flown in this call, by themselves or caught: from here on only their own double-tap starts it. */
		boolean flew;
		long caughtAt = Long.MIN_VALUE / 2;
		/** The highest they have been since they last stood on something (NaN = they are). */
		double top = Double.NaN;
	}

	private static final java.util.Map<UUID, Run> RUNS = new java.util.HashMap<>();

	public static void initialize() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> com.projecthero.mod.ironman.suit.flight.FlightDoors.tick());
		net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents.TAGS_LOADED.register((r, client) -> com.projecthero.mod.ironman.suit.flight.WorldSnapshot.forget());
		// (this event comes on the network's own thread while the server may be handing over a piece or saving the player: a hand-over
		// here made a fifth piece. The pieces are safe on the player; if there is no time left, JOIN puts them on)
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ServerPlayer p = handler.player;
			if (!server.isStopped()) {
				server.execute(() -> loggedOut(server, p));
			}
		});
		// home from the End through the credits: a new player object, and no "changed world" event
		net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((old, now, alive) -> {
			if (alive) {
				finishNow(now);
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> finishNow(handler.player)); // saved mid-call
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> finishNow(player));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) {
				onDeath(p);
			}
		});
	}

	// ---------------------------------------------------------------- queries

	public static State state(net.minecraft.world.entity.player.Player player) {
		return player.getAttached(ModAttachments.MICRO_REPEATER_CALL);
	}

	/** v0.18.11: whose parts are on their way to {@code e}, their own called suit's or a lent one's ({@code LentParts})? For the screen. */
	public static State shown(net.minecraft.world.entity.Entity e) {
		State own = e instanceof net.minecraft.world.entity.player.Player p ? state(p) : null;
		return own != null ? own : e.getAttached(ModAttachments.LENT_PARTS);
	}

	/** Is a Micro-Repeaters call running for this player? (Both sides.) */
	public static boolean active(net.minecraft.world.entity.player.Player player) {
		return state(player) != null;
	}

	/** Is {@code suitId} a suit the Micro-Repeaters can call (Mk VI or later, not the Hulkbuster)? */
	public static boolean callable(String suitId) {
		return suitId != null && SUITS.contains(suitId) && !EraThree.HULKBUSTER.equals(suitId); // (too big: Veronica brings that one)
	}

	/** Is {@code suitId} one that can travel in parts at all: what the Micro-Repeaters call, and by the virus the Mk I to V as well? */
	public static boolean travels(String suitId) {
		return callable(suitId) || MicroRepeaterSchedule.plates(suitId);
	}

	/** Does {@code suitId} come to {@code p} in parts: by the Micro-Repeaters, or the Mk XVI and the Mk I to V by the virus? */
	public static boolean may(net.minecraft.world.entity.player.Player p, String suitId) {
		return callable(suitId) && StarkGear.hasRepeaters(p) || MicroRepeaterSchedule.plates(suitId) && com.projecthero.mod.ironman.extremis.Extremis.active(p);
	}

	/**
	 * v0.18.11 (user: "it needs to break up into all its pieces first and then travel to the player"): the Mk XVI, called by the virus, never
	 * flies over in one piece. True when that is how it comes (or why it can't has been said); false: call it the ordinary way.
	 */
	public static boolean plates(ServerPlayer p, IronManSentryEntity s) {
		if (!MicroRepeaterSchedule.plates(s.suitId()) || !may(p, s.suitId()) || active(p) || IronManSuitUpManager.inTransition(p)
				|| IronManArmor.wearingAnyIronMan(p) || !sentryCallable(p, s)) {
			return false;
		}
		callSentry(p, s);
		return true;
	}

	/** The real stacks still on their way (a copy, head / chest / legs / feet). */
	public static List<ItemStack> inFlight(ServerPlayer player) {
		List<ItemStack> list = player.getAttached(ModAttachments.MICRO_REPEATER_STACKS);
		List<ItemStack> out = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			out.add(list != null && i < list.size() ? list.get(i).copy() : ItemStack.EMPTY);
		}
		return out;
	}

	/**
	 * Does a call of {@code suit} off {@code be} go the Micro-Repeaters way? The repeaters are worn, the suit is on the list and
	 * the platform holds all four of its pieces and is idle (not mid intake / fold -- a partial or busy rack, or pieces
	 * from the pack, go the ordinary way).
	 */
	public static boolean applies(ServerPlayer player, IronManSuit suit, IronManSuitPlatformBlockEntity be) {
		if (suit == null || be == null || !may(player, suit.id()) || StarkGear.plainCallForTests(player) || !travels(suit.id())
				|| active(player)
				|| !suit.id().equals(be.storedSuitId()) || be.intaking()) {
			return false;
		}
		for (ArmorItem.Type t : TYPES) {
			if (!be.holds(suit.id(), t)) {
				return false;
			}
		}
		return true;
	}

	/** Can this sentry suit be called back as twelve parts right now (owned, Mk VI+, whole, standing idle)? */
	public static boolean sentryCallable(ServerPlayer player, IronManSentryEntity s) {
		return s != null && !s.isRemoved() && s.isOwner(player) && travels(s.suitId()) && s.pieceCount() == 4 && !s.crated()
				&& !s.wrecked() && (s.phase() == IronManSentryEntity.PHASE_IDLE && !s.busy() || s.homebound()) && s.level() == player.level();
	}

	/** This player's sentry suits the repeaters could call, youngest (most recently stepped out of) first. */
	public static List<IronManSentryEntity> sentries(ServerPlayer player) {
		List<IronManSentryEntity> out = new ArrayList<>();
		for (IronManSentryEntity s : player.serverLevel().getEntities(
				net.minecraft.world.level.entity.EntityTypeTest.forClass(IronManSentryEntity.class), e -> sentryCallable(player, e))) {
			out.add(s);
		}
		out.sort(java.util.Comparator.comparing(IronManSentryEntity::homebound).thenComparingInt(e -> e.tickCount)); // (v0.18.11: one sent home comes last)
		return out;
	}

	// ---------------------------------------------------------------- v0.17.7 (user): sentries in unloaded chunks

	/** Ticks a far sentry's chunk has to load and the sentry to turn up before the recall gives up. */
	public static final int LOCATE_TICKS = 120;
	/** Our own ticket (level 31: entity-ticking, so the sentry entity loads) on a far sentry's chunk while it is being located. */
	public static final net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> SENTRY_TICKET =
			net.minecraft.server.level.TicketType.create("projecthero_sentry_call", java.util.Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong), 200);

	/** A sentry recall waiting for the sentry's chunk to load (server only, cleared by ServerStateReset; nothing is taken until found). */
	private record Locating(Optional<UUID> sentry, BlockPos pos, long since, String suitId) {
	}

	private static final java.util.Map<UUID, Locating> LOCATING = new java.util.HashMap<>();

	/** Is a far sentry being located for this player (gametests / the key routing)? */
	public static boolean locating(ServerPlayer player) {
		return LOCATING.containsKey(player.getUUID());
	}

	/**
	 * This player's sentry records in their dimension the repeaters could call whose entity is NOT loaded right now (newest first) --
	 * the ones a recall has to load first.
	 */
	public static List<com.projecthero.mod.ironman.data.StarkSentryRegistry.Entry> farSentries(ServerPlayer player) {
		List<com.projecthero.mod.ironman.data.StarkSentryRegistry.Entry> out = new ArrayList<>();
		for (var e : com.projecthero.mod.ironman.data.StarkSentryRegistry.get(player.getServer()).ownedBy(player.getUUID())) {
			if (e.dimension() == player.level().dimension() && callable(e.suitId()) && player.serverLevel().getEntity(e.sentry()) == null) {
				out.add(e);
			}
		}
		return out;
	}

	/**
	 * Recall a sentry standing in an unloaded chunk: put a short ticket on its chunk (entities load a tick or two after the chunk),
	 * then {@link #tickLocating} finds it by UUID and hands it to {@link #callSentry} -- its parts come in from its bearing after the
	 * distance's travel time. False if the repeaters cannot start a call now.
	 */
	public static boolean recallFarSentry(ServerPlayer player, com.projecthero.mod.ironman.data.StarkSentryRegistry.Entry e) {
		if (!may(player, e.suitId()) || active(player) || locating(player) || IronManSuitUpManager.inTransition(player)
				|| IronManArmor.wearingAnyIronMan(player) || !callable(e.suitId())) {
			return false;
		}
		if (e.dimension() != player.level().dimension()) {
			player.displayClientMessage(Component.translatable("message.projecthero.micro_repeaters.other_dimension")
					.withStyle(ChatFormatting.RED), true);
			return false;
		}
		net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(e.pos());
		player.serverLevel().getChunkSource().addRegionTicket(SENTRY_TICKET, cp, 2, cp);
		LOCATING.put(player.getUUID(), new Locating(Optional.of(e.sentry()), e.pos(), player.level().getGameTime(), e.suitId()));
		heard(player);
		return true;
	}

	/** v0.18.11: call the suit off a platform that isn't loaded -- its land is asked for and the call starts once it is there. */
	public static void callFarPlatform(ServerPlayer player, IronManSuit suit, BlockPos pad) {
		LOCATING.put(player.getUUID(), new Locating(Optional.empty(), pad.immutable(), player.level().getGameTime(), suit.id()));
		if (!tickPlatform(player, LOCATING.get(player.getUUID()))) {
			heard(player);
		}
	}

	/** The repeaters answer the key: a small tone, no words. */
	static void heard(ServerPlayer player) {
		player.playNotifySound(SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.4f, 1.6f);
	}

	/** True once the wait is over (the call has started, or there is nothing there). */
	private static boolean tickPlatform(ServerPlayer player, Locating loc) {
		ServerLevel level = player.serverLevel();
		net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(loc.pos());
		boolean here = true;
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				here &= level.getChunkSource().getChunkNow(cp.x + x, cp.z + z) != null;
			}
		}
		long waited = level.getGameTime() - loc.since();
		if (!here && waited < LOCATE_TICKS * 2) {
			if (waited % 20 == 0) {
				level.getChunkSource().addRegionTicket(SENTRY_TICKET, cp, 1, cp);
			}
			return false;
		}
		LOCATING.remove(player.getUUID());
		IronManSuit suit = IronManSuits.byId(loc.suitId());
		if (IronManSuitUpManager.inTransition(player) || IronManArmor.wearingAnyIronMan(player)) {
			return true;
		}
		IronManSuitPlatformBlockEntity be = here ? IronManChunkTickets.loadPlatform(level, loc.pos()) : null;
		if (be == null || !applies(player, suit, be)) {
			lost(player, loc.suitId());
			return true;
		}
		start(player, suit, be);
		return true;
	}

	private static void lost(ServerPlayer player, String suitId) {
		IronManSuit suit = IronManSuits.byId(suitId);
		player.displayClientMessage(Component.translatable("message.projecthero.micro_repeaters.lost",
				suit == null ? Component.literal(suitId) : Component.translatable(suit.nameKey())).withStyle(ChatFormatting.RED), true);
	}

	private static void tickLocating(ServerPlayer player) {
		Locating loc = LOCATING.get(player.getUUID());
		if (loc == null) {
			return;
		}
		if (loc.sentry().isEmpty()) {
			tickPlatform(player, loc);
			return;
		}
		ServerLevel level = player.serverLevel();
		UUID id = loc.sentry().get();
		net.minecraft.world.entity.Entity ent = level.getEntity(id);
		if (ent instanceof IronManSentryEntity s && sentryCallable(player, s)) {
			LOCATING.remove(player.getUUID());
			callSentry(player, s); // (says why when it can't)
			return;
		}
		long waited = level.getGameTime() - loc.since();
		net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(loc.pos());
		if (waited % 40 == 39) {
			level.getChunkSource().addRegionTicket(SENTRY_TICKET, cp, 2, cp); // keep the chunk while we wait
		}
		if (waited >= LOCATE_TICKS) {
			LOCATING.remove(player.getUUID());
			if (ent == null && level.getChunkSource().getChunkNow(cp.x, cp.z) != null) {
				// the chunk is here and the sentry is not: the record is stale (it was taken some other way)
				com.projecthero.mod.ironman.data.StarkSentryRegistry.get(player.getServer()).remove(id);
			}
			lost(player, loc.suitId());
		}
	}

	/** Does this player have a suit the repeaters could call, but only in another dimension (platform or sentry)? */
	public static boolean suitsOnlyInOtherDimensions(ServerPlayer player) {
		var here = player.level().dimension();
		for (var e : com.projecthero.mod.ironman.data.StarkSentryRegistry.get(player.getServer()).ownedBy(player.getUUID())) {
			if (e.dimension() != here && callable(e.suitId())) {
				return true;
			}
		}
		for (var level : player.getServer().getAllLevels()) {
			if (level.dimension() == here) {
				continue;
			}
			for (var e : com.projecthero.mod.ironman.data.StarkPlatformRegistry.get(player.getServer()).platformsFor(player.getUUID(), level.dimension())) {
				if (callable(e.suitId())) {
					return true;
				}
			}
		}
		return false;
	}

	/** The energy share a call from {@code distance} blocks costs this suit (none for a suit without a reactor). */
	public static float costFraction(IronManSuit suit, double distance) {
		return suit == null || suit.energyCapacity() <= 0f ? 0f : MicroRepeaterSchedule.costFraction(distance);
	}

	/** Refuse (with the action-bar line) when {@code energyFrac} cannot pay for a call from {@code distance}. */
	public static boolean refuseLowPower(ServerPlayer player, IronManSuit suit, float energyFrac, double distance) {
		float cost = costFraction(suit, distance);
		if (cost <= 0f || energyFrac >= cost - 1.0e-4f) {
			return false;
		}
		player.displayClientMessage(Component.translatable("message.projecthero.micro_repeaters.low_power",
				Component.translatable(suit.nameKey()), Math.round(cost * 100f), (int) distance).withStyle(ChatFormatting.RED), true);
		return true;
	}

	// ---------------------------------------------------------------- start

	/**
	 * Start the call off a platform: the four real stacks leave {@code be} for the player's in-flight store and the timetable
	 * starts. Its chunk is loaded. Refused (false, nothing moved) when the suit cannot pay the distance's energy cost or stands
	 * somewhere with no way out.
	 */
	public static boolean start(ServerPlayer player, IronManSuit suit, IronManSuitPlatformBlockEntity be) {
		ServerLevel level = player.serverLevel();
		String suitId = suit.id();
		BlockPos pad = be.getBlockPos();
		double dist = Vec3.atCenterOf(pad).distanceTo(player.position());
		float energyFrac = be.suitEnergy() / Math.max(1f, suit.energyCapacity());
		if (refuseLowPower(player, suit, energyFrac, dist)) {
			return false;
		}
		Direction facing = be.getBlockState().hasProperty(IronManSuitPlatformBlock.FACING)
				? be.getBlockState().getValue(IronManSuitPlatformBlock.FACING) : Direction.NORTH;
		Vec3 stand = new Vec3(pad.getX() + 0.5 + facing.getStepX() * STEP_DISTANCE, pad.getY() + 0.2,
				pad.getZ() + 0.5 + facing.getStepZ() * STEP_DISTANCE);
		Vec3 over = new Vec3(pad.getX() + 0.5, pad.getY() + 0.3, pad.getZ() + 0.5);
		if (MicroRepeaterSchedule.plates(suitId)) {
			stand = over; // v0.18.11 (user): it wastes no time on a step off the pad
		}
		if (refuseSealed(player, suit, stand, over)) {
			return false;
		}
		if (be.owner().isEmpty()) {
			be.bindTo(player.getUUID());
		}
		float integrity = be.suitIntegrity();
		List<ItemStack> taken = new ArrayList<>();
		for (ArmorItem.Type t : TYPES) {
			ItemStack stack = be.takePieceStack(suitId, t);
			if (!stack.isEmpty()) {
				IronManPlatformReturn.tagHome(stack, level, pad);
				IronManEnergy.stampStack(stack, energyFrac * suit.energyCapacity(), integrity);
			}
			taken.add(stack);
		}
		begin(player, suit, taken, energyFrac, integrity, Vec3.atCenterOf(pad), MicroRepeaterSchedule.KIND_PLATFORM, Optional.of(pad), stand,
				over, facing.toYRot());
		return true;
	}

	/**
	 * v0.17.7 (user): call a suit standing in Sentry Mode back as twelve parts -- it comes apart where it stands. The sentry's own charge
	 * and integrity come with it. False (nothing moved) if it cannot be called, cannot pay the distance's energy cost or has no way out.
	 */
	public static boolean callSentry(ServerPlayer player, IronManSentryEntity s) {
		return callSentry(player, s, null);
	}

	/** v0.18.11: as above, but the suit is still on {@code wearer} (a squad mate or a dog) and comes off them, part by part. */
	public static boolean callSentry(ServerPlayer player, IronManSentryEntity s, net.minecraft.world.entity.LivingEntity wearer) {
		if (!may(player, s.suitId()) || active(player) || IronManSuitUpManager.inTransition(player)
				|| IronManArmor.wearingAnyIronMan(player) || !sentryCallable(player, s)) {
			return false;
		}
		IronManSuit suit = s.suit();
		double dist = s.position().distanceTo(player.position());
		float energyFrac = s.reactorCharge() / Math.max(1f, suit.energyCapacity());
		if (refuseLowPower(player, suit, energyFrac, dist)) {
			return false;
		}
		float integrity = s.integrity();
		Vec3 feet = s.position();
		if (refuseSealed(player, suit, feet, feet)) {
			return false;
		}
		float yaw = s.getYRot();
		Vec3 drift = s.onGround() ? Vec3.ZERO : s.getDeltaMovement(); // in the air it flies on while it comes apart
		List<ItemStack> taken = new ArrayList<>(s.packIntoCrate()); // the four stamped stacks; the sentry is gone
		while (taken.size() < 4) {
			taken.add(ItemStack.EMPTY);
		}
		begin(player, suit, taken, energyFrac, integrity, feet,
				wearer == null ? MicroRepeaterSchedule.KIND_SENTRY : MicroRepeaterSchedule.KIND_WORN, Optional.empty(), feet, feet, yaw);
		RUNS.get(player.getUUID()).drift = drift;
		RUNS.get(player.getUUID()).wearer = wearer;
		return true;
	}

	/** v0.18.11 Extremis: a Mk I to V left standing somewhere ({@code crate.StandingSuitEntity}), called by the virus. As {@link #callSentry}. */
	public static boolean callStanding(ServerPlayer player, com.projecthero.mod.ironman.crate.StandingSuitEntity s) {
		IronManSuit suit = IronManSuits.byId(s.suitId());
		if (suit == null || !may(player, suit.id()) || active(player) || IronManSuitUpManager.inTransition(player) || IronManArmor.wearingAnyIronMan(player)
				|| !s.free(player)) {
			return false;
		}
		float energyFrac = s.energy() / Math.max(1f, suit.energyCapacity()), integrity = s.integrity(), yaw = s.getYRot();
		Vec3 feet = s.position();
		if (refuseLowPower(player, suit, energyFrac, feet.distanceTo(player.position())) || refuseSealed(player, suit, feet, feet)) {
			return false;
		}
		begin(player, suit, new ArrayList<>(s.takeAll()), energyFrac, integrity, feet, MicroRepeaterSchedule.KIND_SENTRY, Optional.empty(), feet, feet, yaw);
		return true;
	}

	/** Refuse when the suit stands somewhere closed all round: it could never set off (its door has to be open). */
	private static boolean refuseSealed(ServerPlayer player, IronManSuit suit, Vec3 stand, Vec3 over) {
		if (!SuitFlight.sealedIn(player, stand, over)) {
			return false;
		}
		player.displayClientMessage(Component.translatable("message.projecthero.micro_repeaters.sealed_in",
				Component.translatable(suit.nameKey())).withStyle(ChatFormatting.RED), true);
		return true;
	}

	/** The shared start: store the stacks, pay the energy, and let the suit set off. */
	private static void begin(ServerPlayer player, IronManSuit suit, List<ItemStack> taken, float energyFrac, float integrity, Vec3 source,
			int kind, Optional<BlockPos> pad, Vec3 stand, Vec3 over, float yaw) {
		ServerLevel level = player.serverLevel();
		String suitId = suit.id();
		double dist = source.distanceTo(player.position());
		int situation = situation(player);
		State st = new State(suitId, level.getGameTime(), level.random.nextLong(), kind, pad, stand.x, stand.y, stand.z, yaw, 0, situation,
				situation == MicroRepeaterSchedule.FALLING, -1, State.NONE);
		player.setAttached(ModAttachments.MICRO_REPEATER_STACKS, taken);
		player.setAttached(ModAttachments.MICRO_REPEATER_CALL, st);
		Run run = new Run();
		run.pad = over;
		RUNS.put(player.getUUID(), run);

		// v0.17.7 (user): the call drains the called suit by distance (3 % + 1 % per 40 blocks, at most 30 %)
		float cap = suit.energyCapacity();
		IronManEnergy.setEnergy(player, suitId, Math.max(0f, (energyFrac - costFraction(suit, dist)) * cap));
		IronManEnergy.setIntegrity(player, suitId, integrity);

		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6f, 1.6f);
		level.playSound(null, stand.x, stand.y, stand.z, SoundEvents.NETHERITE_BLOCK_STEP, SoundSource.PLAYERS, 1.0f, 0.8f);
	}

	/**
	 * The first part is on its last stretch: the suit-up proper begins (arms out, abilities and other suit-ups held). Until then the player
	 * was simply waiting for a suit.
	 */
	private static State receive(ServerPlayer player, State st, int age) {
		TonyStarkState s = TonyStark.state(player);
		s.transitionSuit = st.suitId();
		s.transitionUp = true;
		s.transitionTotal = 40;
		s.transitionTicks = 40;
		s.transitionMask = 0;
		s.transitionReleaseMask = 0;
		s.transitionPlan = 0;
		s.transitionBracelet = false;
		IronManSuitFx.startPose(player, IronManSuitFx.POSE_RECEIVE, 200, IronManSuitFx.STYLE_PLATES, 0);
		State next = st.withDock(age);
		player.setAttached(ModAttachments.MICRO_REPEATER_CALL, next);
		return next;
	}

	// ---------------------------------------------------------------- tick

	/** Every server tick for every player (from {@code IronManSuitTicker}): latch sounds, and each piece on at its tick. */
	public static void tick(ServerPlayer player) {
		tickLocating(player);
		State st = state(player);
		if (st == null) {
			return;
		}
		if (!player.isAlive()) {
			return; // AFTER_DEATH resolves it
		}
		Run run = RUNS.get(player.getUUID());
		if (run == null || !st.allOn() && (player.isSpectator() || IronManArmor.wornSuitId(player) != null
				&& !st.suitId().equals(IronManArmor.wornSuitId(player)))) {
			if (run == null) {
				finishNow(player); // (a call whose flight is gone: never keep the armour waiting on nothing)
			} else {
				callOff(player, false); // they put on another suit: this one goes home
			}
			return;
		}
		int age = (int) (player.level().getGameTime() - st.start());
		ServerLevel level = player.serverLevel();
		st = resituate(player, st);
		MicroRepeaterSchedule.Timing t = st.timing();
		earlyAbilities(player, st, t, age);
		if (run.flight == null && age >= t.walk && SuitFlight.landThere(level, st.origin())) { // (its land may have been let go meanwhile)
			// the suit comes apart
			Vec3 o = st.origin();
			run.flight = SuitFlight.burst(player, o, st.facingYaw(), run.pad, st.seed(), run.drift, st.rush());
			if (run.flight == null) {
				failSealed(player, st);
				return;
			}
			if (MicroRepeaterSchedule.plates(st.suitId())) {
				run.flight.plates(st.rush());
			}
			if (run.wearer != null) {
				com.projecthero.mod.ironman.entity.SentryLend.comesOff(run.wearer, player, st.suitId(), run.flight);
			}
			if (!MicroRepeaterSchedule.plates(st.suitId())) { // v0.18.11 (user): nothing glints on a suit in plates
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, o.x, o.y + 1.0, o.z, 14, 0.3, 0.5, 0.3, 0.08);
			}
		}
		if (run.flight != null && !st.allOn()) {
			if (st.situation() == MicroRepeaterSchedule.FALLING && situation(player) == MicroRepeaterSchedule.FALLING) {
				run.flight.rescue(player);
			}
			run.flight.tick(player, new Turns(player, run, age));
			st = state(player); // (parts that landed this tick)
			t = st.timing();
			if (st.dock() < 0 && run.flight.docking()) {
				st = receive(player, st, age);
			}
			run.flight.send(player, st.suitId());
			if (run.flight.shutIn() && st.dock() < 0 && ++run.stuckIn > 100) {
				failSealed(player, st);
				return;
			}
		}
		if (st.dock() >= 0) {
			TonyStarkState s = TonyStark.state(player);
			if (st.suitId().equals(s.transitionSuit) && !(st.allOn() && age >= t.total())) {
				s.transitionTicks = 3; // the suit-up runs until the last part has built itself on, however long they take
				s.transitionTotal = 3 + age - st.dock();
			}
		}
		for (Part p : MicroRepeaterSchedule.PARTS) {
			if (age == t.arrive(p) + t.latch(p)) {
				IronManSuitUpSounds.playAt(level, player.getX(), player.getY() + partHeight(p) * player.getScale(), player.getZ(), IronManSuitUpSounds.LOCK, 0.7f,
						0.9f + level.random.nextFloat() * 0.3f);
			}
		}
		if (age == t.done(Part.FACEPLATE)) {
			IronManSuitUpSounds.faceplateShut(player, 1.0f);
		}
		int mask = st.equipped();
		for (int i = 0; i < 4; i++) {
			if ((mask & (1 << i)) == 0 && age >= t.equipAt(SLOTS[i])) {
				equip(player, i);
				mask |= 1 << i;
			}
		}
		if (mask != st.equipped()) {
			st = st.withEquipped(mask);
			player.setAttached(ModAttachments.MICRO_REPEATER_CALL, st);
		}
		// v0.17.7 (user: "when repulsor flight comes online then make it actual cruising repulsor flight instead of just the player
		// floating doing the armour calling pose"): boots worn while airborne -> the suit's real flight (the shared directional flight,
		// flight pose and thrusters); the rest of the parts keep coming in onto the flying wearer. v0.18.11: on the boot jets alone until
		// the gauntlets are on -- slower and wobblier (client DirectionalFlight, MicroRepeaterClient), and no palm lights up before its gauntlet is there
		// v0.18.11 (user: "you start flying accidentally sometimes and then you cadnt stop flying"): only a real fall does that, once a call
		// v0.18.11 (user: "they need to automatically start flying"): and so does being in mid-air, in Creative as well
		boolean falling = falls(player, run);
		if (!run.flew && falling && flightOnline(player)) {
			IronManSuit flier = IronManSuits.byId(st.suitId());
			if (flier != null && flier.manualFlight() && !IronManEnergy.brownedOut(player, st.suitId())) {
				run.caughtAt = player.level().getGameTime();
				IronManFlight.caught(player);
			}
		}
		if (mask == 15 && st.allOn() && age >= t.total() + LINGER_TICKS) {
			clear(player);
		}
	}

	/** Fallen this far, with this much still to go, is a real fall: no jump, step down, knock or slope is. Twice as far is one whatever is below. */
	public static final double CAUGHT_AFTER = 3.0;

	/** Each tick of a call: are they in mid-air? Coming down with nothing under them for {@link #CAUGHT_AFTER} blocks, or a long way down already. */
	private static boolean falls(ServerPlayer p, Run run) {
		if (com.projecthero.mod.ironman.IronManGround.standing(p) || p.isInWater() || p.isInLava() || p.isPassenger() || p.isFallFlying() || p.onClimbable()
				|| p.getAbilities().flying || IronManFlight.isFlying(p)) {
			run.top = Double.NaN;
			return false;
		}
		run.top = Double.isNaN(run.top) ? p.getY() + p.fallDistance : Math.max(run.top, p.getY());
		return Integer.valueOf(MicroRepeaterSchedule.FALLING).equals(FORCED.get(p.getUUID()))
				|| run.top - p.getY() >= 2 * CAUGHT_AFTER || run.top - p.getY() > 0.05 && aloft(p);
	}

	/** Nothing under their whole body for {@link #CAUGHT_AFTER} blocks. */
	private static boolean aloft(ServerPlayer p) {
		net.minecraft.world.phys.AABB below = p.getBoundingBox().expandTowards(0, -CAUGHT_AFTER, 0);
		return p.level().noCollision(p, below) && !p.level().containsAnyLiquid(below);
	}

	/** Flight has started, whoever started it. */
	public static void flew(ServerPlayer p) {
		Run run = RUNS.get(p.getUUID());
		if (run != null) {
			run.flew = true;
		}
	}

	/** The call has only just caught them: a double-tap now was meant to start flying, not to stop. */
	public static boolean justCaught(ServerPlayer p) {
		Run run = RUNS.get(p.getUUID());
		return run != null && p.level().getGameTime() - run.caughtAt < 8;
	}

	/**
	 * The suit-up has finished ({@code IronManSuitUpManager.finish}): the faceplate already swung shut as the last part, so only the
	 * seal and power-up sound, the sparks for everyone else and the "online" line -- no second visor swing.
	 */
	public static void sealed(ServerPlayer player, String suitId) {
		if (!IronManArmor.wearingFullSuit(player, suitId)) {
			return;
		}
		player.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		IronManSuitUpSounds.reactor(player, 0.7f, 1.0f);
		ServerLevel level = player.serverLevel();
		for (ServerPlayer viewer : level.players()) {
			if (viewer != player && !MicroRepeaterSchedule.plates(suitId)) {
				level.sendParticles(viewer, ParticleTypes.ELECTRIC_SPARK, false, player.getX(), player.getY() + 1.6, player.getZ(), 8, 0.2, 0.1,
						0.2, 0.05);
			}
		}
	}

	// ---------------------------------------------------------------- v0.18.11: whose turn it is, and calling it off

	/**
	 * Whose turn it is on {@code st}'s body: the situation's order, one after another, the faceplate last. Null while it is nobody's. A suit in
	 * plates takes no turns ({@link #anyPart}).
	 */
	public static Part nextPart(State st, int age, Turn turn, SuitFlight flight, java.util.function.Predicate<Part> ready) {
		if (st != null && MicroRepeaterSchedule.plates(st.suitId())) {
			return anyPart(st, age, flight, ready);
		}
		if (st == null || age < turn.nextAt) {
			return null;
		}
		MicroRepeaterSchedule.Timing t = st.timing();
		boolean falling = st.situation() == MicroRepeaterSchedule.FALLING;
		boolean first = true;
		for (Part p : MicroRepeaterSchedule.situationalOrder(st.situation(), st.seed())) {
			if (st.on(p)) {
				continue;
			}
			if (p == Part.FACEPLATE) {
				for (Part o : MicroRepeaterSchedule.PARTS) {
					if (o != p && !st.on(o)) {
						return null;
					}
				}
				if (age < t.done(Part.HELMET) + MicroRepeaterSchedule.FACEPLATE_AFTER_SHELL - 6) {
					return null;
				}
			}
			if (ready.test(p)) {
				if (first || turn.turnSince >= 0 && age - turn.turnSince > 10) {
					boolean flier = falling && (p.slot == EquipmentSlot.FEET || p == Part.RIGHT_GAUNTLET || p == Part.LEFT_GAUNTLET);
					turn.nextAt = age + (flier ? MicroRepeaterSchedule.RESCUE_GAP : falling ? MicroRepeaterSchedule.RUSH_GAP
							: MicroRepeaterSchedule.ARRIVAL_GAP);
					turn.turnSince = -1;
					return p;
				}
				if (turn.turnSince < 0) {
					turn.turnSince = age; // it isn't its turn yet: give the one before it half a second to turn up
				}
				return null;
			}
			if (flight != null && flight.held(p)) {
				turn.turnSince = -1; // still on the suit: it goes on in its turn all the same, the others wait round the player for it
				if (age - turn.nextAt < 60) {
					return null;
				}
			}
			first = false;
		}
		return null;
	}

	/** v0.18.11 (user): whatever is there goes on, in any order and several at a time; only the faceplate waits, for the helmet to be shut. */
	private static Part anyPart(State st, int age, SuitFlight flight, java.util.function.Predicate<Part> ready) {
		for (Part p : MicroRepeaterSchedule.situationalOrder(st.situation(), st.seed())) {
			if (!st.on(p) && (flight == null || !flight.docking(p)) && ready.test(p)
					&& (p != Part.FACEPLATE || age >= st.timing().done(Part.HELMET) - 1)) {
				return p;
			}
		}
		return null;
	}

	/** Which part goes on next: the situation's order among those that are there, one after another, the faceplate last. */
	private record Turns(ServerPlayer player, Run run, int age) implements SuitFlight.Host {
		@Override
		public Part next(java.util.function.Predicate<Part> ready) {
			return nextPart(state(player), age, run, run.flight, ready);
		}

		@Override
		public void landed(Part p, boolean fast) {
			State st = state(player);
			ServerLevel level = player.serverLevel();
			player.setAttached(ModAttachments.MICRO_REPEATER_CALL, st.withLanded(p, age, fast));
			clank(level, player, partHeight(p) * player.getScale(), st.suitId());
		}
	}

	/** The latch: a clank, a jolt of sparks at the body part (not on the Mk XVI: nothing glints there, user). */
	public static void clank(ServerLevel level, net.minecraft.world.entity.Entity who, double up, String suitId) {
		double y = who.getY() + up;
		IronManSuitUpSounds.playAt(level, who.getX(), y, who.getZ(), IronManSuitUpSounds.PIECE_HIT, 0.9f, 0.9f + level.random.nextFloat() * 0.3f);
		if (!MicroRepeaterSchedule.plates(suitId)) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, who.getX(), y, who.getZ(), 6, 0.2, 0.1, 0.2, 0.05);
		}
	}

	/** The flight of this player's call, or null (the harness and gametests read it). */
	public static SuitFlight flight(ServerPlayer player) {
		Run run = RUNS.get(player.getUUID());
		return run == null ? null : run.flight;
	}

	/** The suit turned out to have no way to set off: it stays / goes back, and the player is told. */
	private static void failSealed(ServerPlayer player, State st) {
		callOff(player, false);
		IronManSuit suit = IronManSuits.byId(st.suitId());
		player.displayClientMessage(Component.translatable("message.projecthero.micro_repeaters.sealed_in",
				Component.translatable(suit.nameKey())).withStyle(ChatFormatting.RED), true);
	}

	/**
	 * C while the parts can't get in: call it off. True when that is what the key did. Only while no part is on yet and they really are
	 * waiting outside -- a suit on its way is never turned round by an impatient second press.
	 */
	public static boolean callOffKey(ServerPlayer player) {
		State st = state(player);
		SuitFlight f = flight(player);
		if (st == null || f == null || st.dock() >= 0 || !f.waiting() && !f.shutIn()) {
			return false;
		}
		callOff(player, true);
		return true;
	}

	/**
	 * End the call with the armour whole: pieces that came off a platform go back to it; a suit that stood in Sentry Mode stands again,
	 * where its parts are now. Pieces already worn stay on.
	 */
	private static void callOff(ServerPlayer player, boolean key) {
		State st = state(player);
		SuitFlight f = flight(player);
		Vec3 at = f == null ? st.origin() : f.pos(Part.CHEST);
		List<ItemStack> left = inFlight(player);
		clear(player);
		TonyStarkState s = TonyStark.state(player);
		if (st.suitId().equals(s.transitionSuit)) {
			s.transitionTicks = Math.min(s.transitionTicks, 1);
		}
		List<ItemStack> homeless = sendHome(player, left);
		if (homeless.size() == 4 && com.projecthero.mod.ironman.ability.era1.IronManEraOne.isEraOne(st.suitId())) {
			com.projecthero.mod.ironman.extremis.EveryMark.stand(player, homeless, at, st.facingYaw());
			homeless = List.of();
		}
		if (homeless.size() == 4 && IronManSentryEntity.standAgain(player, st.suitId(), homeless, at, st.facingYaw(),
				IronManEnergy.integrity(player, st.suitId())) != null) {
			homeless = List.of();
		}
		for (ItemStack stack : homeless) {
			IronManSuitUpManager.giveBack(player, stack);
		}
		if (key) {
			player.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.5f, 1.6f);
		}
	}

	// ---------------------------------------------------------------- v0.17.7 (user): situations + early abilities

	/** Gametests: what {@link #situation} reports for a player, when set (cleared with null). */
	private static final java.util.Map<java.util.UUID, Integer> FORCED = new java.util.HashMap<>();

	/** Gametests only: make {@link #situation} report {@code sit} for this player ({@code null} clears it). */
	public static void forceSituation(ServerPlayer player, Integer sit) {
		if (sit == null) {
			FORCED.remove(player.getUUID());
		} else {
			FORCED.put(player.getUUID(), sit);
		}
	}

	/** Server shutdown: drop the gametest overrides (ServerStateReset). */
	public static void clearSessionState() {
		FORCED.clear();
		LOCATING.clear();
		RUNS.clear();
		com.projecthero.mod.ironman.suit.flight.WorldSnapshot.forget();
		com.projecthero.mod.ironman.suit.flight.FlightDoors.clearSessionState();
	}

	/** Ticks since the last hit by a mob that still count as "in combat". */
	public static final int COMBAT_MEMORY_TICKS = 200;
	/** A hostile targeting you within this range counts as combat. */
	public static final double COMBAT_RANGE = 16.0;

	/**
	 * What the wearer is doing right now ({@link MicroRepeaterSchedule#FALLING} > {@code UNDERWATER} > {@code COMBAT} > {@code CALM}):
	 * falling = airborne (not riding, gliding, swimming or flying) and 1.5+ blocks into the fall, or with no ground in
	 * the 3 blocks below (never an ordinary jump); underwater = head under water; combat = hit by a mob in the last 10 s, or a hostile within 16 blocks has you
	 * as its target.
	 */
	public static int situation(ServerPlayer p) {
		Integer forced = FORCED.get(p.getUUID());
		if (forced != null) {
			return forced;
		}
		if (!p.onGround() && !p.isInWater() && !p.isInLava() && !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying
				&& !IronManFlight.isFlying(p)
				&& (p.fallDistance >= 1.5f || noGroundBelow(p, 3))) {
			return MicroRepeaterSchedule.FALLING;
		}
		if (p.isUnderWater()) {
			return MicroRepeaterSchedule.UNDERWATER;
		}
		if (p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < COMBAT_MEMORY_TICKS) {
			return MicroRepeaterSchedule.COMBAT;
		}
		for (net.minecraft.world.entity.Mob m : p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
				p.getBoundingBox().inflate(COMBAT_RANGE), m -> m instanceof net.minecraft.world.entity.monster.Enemy && m.isAlive())) {
			if (m.getTarget() == p) {
				return MicroRepeaterSchedule.COMBAT;
			}
		}
		return MicroRepeaterSchedule.CALM;
	}

	private static boolean noGroundBelow(ServerPlayer p, int depth) {
		BlockPos at = p.blockPosition();
		for (int i = 0; i <= depth; i++) {
			BlockPos b = at.below(i);
			if (!p.level().getBlockState(b).getCollisionShape(p.level(), b).isEmpty() || !p.level().getFluidState(b).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/** Each tick: a more urgent situation (calm -> combat -> underwater -> falling) changes which of the parts still out goes on next. */
	private static State resituate(ServerPlayer player, State st) {
		int now = situation(player);
		if (now <= st.situation()) {
			return st;
		}
		State next = st.withSituation(now);
		player.setAttached(ModAttachments.MICRO_REPEATER_CALL, next);
		return next;
	}

	/** Is any part on, or on its last stretch? (Both sides: from here on the player is suiting up, before it only waiting.) */
	public static boolean receiving(net.minecraft.world.entity.player.Player player) {
		State st = state(player);
		return st != null && st.dock() >= 0;
	}

	/** One gauntlet has locked on: only then does that palm have a repulsor (its jet, glow, sound and light). */
	public static boolean palmOn(net.minecraft.world.entity.player.Player player, boolean right) {
		State st = state(player);
		return st == null ? wornPart(player, EquipmentSlot.CHEST) : st.on(right ? Part.RIGHT_GAUNTLET : Part.LEFT_GAUNTLET);
	}

	/** How unsteady flight is for want of jets: 1 with two of the four missing, less with one, 0 with all (or no call). */
	public static float unsteady(net.minecraft.world.entity.player.Player player) {
		return Math.min(1f, (palmOn(player, true) ? 0f : 0.5f) + (palmOn(player, false) ? 0f : 0.5f) + (bootOn(player, true) ? 0f : 0.5f) + (bootOn(player, false) ? 0f : 0.5f));
	}

	/** One boot has locked on. */
	public static boolean bootOn(net.minecraft.world.entity.player.Player player, boolean right) {
		State st = state(player);
		return st == null ? wornPart(player, EquipmentSlot.FEET) : st.on(right ? Part.RIGHT_BOOT : Part.LEFT_BOOT);
	}

	/** No call: is that piece of the suit they wear on them? (True for everybody without a suit: not ours to say.) */
	private static boolean wornPart(net.minecraft.world.entity.player.Player player, EquipmentSlot slot) {
		String worn = IronManArmor.wornSuitId(player);
		return worn == null || IronManArmor.isPieceWorn(player, slot, worn);
	}

	/** Both gauntlets have built on: Repulsor Blast works before the rest of the suit. */
	public static boolean gauntletsOnline(net.minecraft.world.entity.player.Player player) {
		State st = state(player);
		float age = age(player, st);
		return st != null && st.built(Part.RIGHT_GAUNTLET, age) && st.built(Part.LEFT_GAUNTLET, age);
	}

	/** Both boots have built on: they soften a fall (no fall damage). */
	public static boolean bootsOnline(net.minecraft.world.entity.player.Player player) {
		State st = state(player);
		float age = age(player, st);
		return st != null && st.built(Part.RIGHT_BOOT, age) && st.built(Part.LEFT_BOOT, age);
	}

	/**
	 * v0.17.7: repulsor flight is online mid-call -- v0.18.11 (user): as soon as one boot and one gauntlet are on, or both boots; the others
	 * add their jets one by one. Real flight starts by itself only out of a real fall, and the double-tap take-off works from here on.
	 */
	public static boolean flightOnline(net.minecraft.world.entity.player.Player player) {
		State st = state(player);
		if (st == null) {
			return false;
		}
		boolean rb = st.on(Part.RIGHT_BOOT), lb = st.on(Part.LEFT_BOOT);
		return rb && lb || (rb || lb) && (st.on(Part.RIGHT_GAUNTLET) || st.on(Part.LEFT_GAUNTLET));
	}

	/** Chest and back plates have built on: their share of protection (Resistance I until the chestplate itself is worn). */
	public static boolean chestOnline(net.minecraft.world.entity.player.Player player) {
		State st = state(player);
		float age = age(player, st);
		return st != null && st.built(Part.CHEST, age) && st.built(Part.BACK, age);
	}

	/** The helmet shell has built on: air (Water Breathing until the helmet itself is worn). */
	public static boolean helmetOnline(net.minecraft.world.entity.player.Player player) {
		State st = state(player);
		return st != null && st.built(Part.HELMET, age(player, st));
	}

	private static float age(net.minecraft.world.entity.player.Player player, State st) {
		return st == null || player.level() == null ? -1f : player.level().getGameTime() - st.start();
	}

	/** Effects the early parts give: short, hidden-particle, non-ambient (so the full suit's own Resistance never mistakes them). */
	public static final int EARLY_EFFECT_TICKS = 30;

	private static void earlyAbilities(ServerPlayer player, State st, MicroRepeaterSchedule.Timing t, int age) {
		if ((st.on(Part.RIGHT_BOOT) || st.on(Part.LEFT_BOOT)) && !player.onGround()) {
			player.fallDistance = 0f; // the boots, one of them already, soften the fall (the braking itself is the client's, MicroRepeaterClient)
		}
		if (st.built(Part.CHEST, age) && st.built(Part.BACK, age) && !st.worn(EquipmentSlot.CHEST)) {
			net.minecraft.world.effect.MobEffectInstance res = player.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE);
			if (res == null || res.getAmplifier() <= 0 && res.getDuration() <= EARLY_EFFECT_TICKS - 10) {
				player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,
						EARLY_EFFECT_TICKS, 0, false, false, true));
			}
		}
		if (st.built(Part.HELMET, age) && !st.worn(EquipmentSlot.HEAD)) {
			net.minecraft.world.effect.MobEffectInstance wb = player.getEffect(net.minecraft.world.effect.MobEffects.WATER_BREATHING);
			if (wb == null || wb.getDuration() <= EARLY_EFFECT_TICKS - 10) {
				player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WATER_BREATHING,
						EARLY_EFFECT_TICKS, 0, false, false, true));
			}
		}
	}

	/**
	 * R mid-call: with a gauntlet built on, the suit's own Repulsor Blast (damage and cooldown from its ArmourySpec) fires from the
	 * bare-shouldered wearer. True when the key was the call's (so nothing else handles it).
	 */
	public static boolean repulsorKey(ServerPlayer player, boolean pressed) {
		State st = state(player);
		if (st == null || !SuitParts.has(player, st.suitId(), SuitParts.Need.HAND)) {
			return false;
		}
		if (!pressed) {
			return true;
		}
		com.projecthero.mod.ironman.ability.era1.ArmourySpec.Spec spec = com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(st.suitId());
		if (spec == null || !TonyStark.abilityReady(player, st.suitId(), spec.repulsorId())) {
			return true;
		}
		com.projecthero.mod.ironman.ability.era1.IronManArmoury.repulsorBlast(player, spec);
		TonyStark.triggerCooldown(player, st.suitId(), spec.repulsorId(), spec.repulsorCooldown());
		return true;
	}

	/** Rough height of a part on a standing player (blocks), for its latch sparks. */
	public static double partHeight(Part p) {
		return switch (p) {
			case HELMET, FACEPLATE -> 1.65;
			case CHEST, BACK, RIGHT_SHOULDER, LEFT_SHOULDER -> 1.25;
			case RIGHT_GAUNTLET, LEFT_GAUNTLET -> 0.85;
			case RIGHT_HIP, LEFT_HIP -> 0.6;
			case RIGHT_BOOT, LEFT_BOOT -> 0.15;
		};
	}

	/** Put the real piece for slot index {@code i} on (whole -- its parts already built it). */
	private static void equip(ServerPlayer player, int i) {
		List<ItemStack> list = new ArrayList<>(inFlight(player));
		ItemStack stack = list.get(i);
		if (stack.isEmpty()) {
			return;
		}
		list.set(i, ItemStack.EMPTY);
		player.setAttached(ModAttachments.MICRO_REPEATER_STACKS, list);
		if (!IronManSuitUpManager.receivePart(player, stack, false)) {
			IronManSuitUpManager.giveBack(player, stack);
		}
	}

	private static void clear(ServerPlayer player) {
		RUNS.remove(player.getUUID());
		player.removeAttached(ModAttachments.MICRO_REPEATER_CALL);
		player.removeAttached(ModAttachments.MICRO_REPEATER_STACKS);
	}

	// ---------------------------------------------------------------- safety

	/** On the server's thread: finish the call of a player who is leaving -- but only before they were saved and gone, never on what is left of them. */
	public static void loggedOut(net.minecraft.server.MinecraftServer server, ServerPlayer player) {
		if (!server.isSameThread()) {
			return; // (the server stopped just now and ran this where it was asked)
		}
		ServerPlayer there = server.getPlayerList().getPlayer(player.getUUID());
		if (there == player) {
			finishNow(player);
		} else if (there == null) {
			LOCATING.remove(player.getUUID());
			RUNS.remove(player.getUUID());
		}
	}

	/** Logout, a dimension change or a join with a call saved mid-way: everything still on its way goes on now. */
	public static void finishNow(ServerPlayer player) {
		LOCATING.remove(player.getUUID());
		if (!active(player) && player.getAttached(ModAttachments.MICRO_REPEATER_STACKS) == null) {
			return;
		}
		for (int i = 0; i < 4; i++) {
			equip(player, i);
		}
		clear(player);
		TonyStarkState s = TonyStark.state(player);
		if (!s.transitionSuit.isEmpty() && s.transitionUp) {
			s.transitionTicks = Math.min(s.transitionTicks, 1); // the suit-up finishes next tick (faceplate seal, pose off)
		}
	}

	/**
	 * Death mid-call: what was still on its way drops where the player died like the worn pieces do (vanilla rule since
	 * v0.15.19), or goes into the inventory that keepInventory carries over.
	 */
	public static void onDeath(ServerPlayer player) {
		LOCATING.remove(player.getUUID()); // a sentry still being located: nothing was taken yet
		if (!active(player) && player.getAttached(ModAttachments.MICRO_REPEATER_STACKS) == null) {
			return;
		}
		List<ItemStack> left = inFlight(player);
		clear(player);
		// v0.17.7 (user): the call is cancelled and the suit flies back to the platform it came off (each piece remembers it)
		List<ItemStack> homeless = sendHome(player, left);
		boolean keep = player.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
		for (ItemStack stack : homeless) {
			if (keep && player.getInventory().add(stack)) {
				continue;
			}
			ItemEntity item = new ItemEntity(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), stack);
			item.setDefaultPickUpDelay();
			player.level().addFreshEntity(item);
		}
	}

	/** Put the pieces back on the platforms they came off; what has none is returned. */
	private static List<ItemStack> sendHome(ServerPlayer player, List<ItemStack> left) {
		java.util.Map<net.minecraft.core.GlobalPos, List<ItemStack>> home = new java.util.LinkedHashMap<>();
		List<ItemStack> homeless = new ArrayList<>();
		for (ItemStack stack : left) {
			if (stack.isEmpty()) {
				continue;
			}
			Optional<net.minecraft.core.GlobalPos> at = IronManPlatformReturn.homeOf(stack);
			if (at.isPresent()) {
				home.computeIfAbsent(at.get(), k -> new ArrayList<>()).add(stack);
			} else {
				homeless.add(stack);
			}
		}
		for (var e : home.entrySet()) {
			if (!IronManPlatformReturn.depositNow(player.getServer(), player.getUUID(), e.getKey(), e.getValue())) {
				homeless.addAll(e.getValue());
			}
		}
		return homeless;
	}

	public static int bit(EquipmentSlot slot) {
		return switch (slot) {
			case HEAD -> 0;
			case CHEST -> 1;
			case LEGS -> 2;
			case FEET -> 3;
			default -> -1;
		};
	}
}
