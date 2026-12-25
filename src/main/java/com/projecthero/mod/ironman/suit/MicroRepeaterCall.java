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
			EraThree.SUITS.stream()).collect(java.util.stream.Collectors.toUnmodifiableSet()); // v0.18.11: + Era III
	/** A loaded platform within this range lets its suit visibly step off (the couriers' straight-flight range). */
	public static final double STEP_OFF_RANGE = IronManSuitCall.STRAIGHT_FLIGHT_RANGE;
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
	 * The synced timetable of one call. {@code kind} ({@link MicroRepeaterSchedule#KIND_FAR} / {@code KIND_PLATFORM} /
	 * {@code KIND_SENTRY}) says where the parts come from; {@code platform} is the pad the suit walked off (platform kind only),
	 * {@code origin} the point the parts leave from (the stepped-off / standing suit's feet, or the far point on the source's
	 * bearing); {@code travel} the unseen ticks a far source's parts take before they appear. {@code equipped} has a bit per slot
	 * (0 head .. 3 feet) once its real piece is worn.
	 */
	public record State(String suitId, long start, long seed, int flight, int kind, int travel, Optional<BlockPos> platform,
			double ox, double oy, double oz, float facingYaw, int equipped, long order, int situation, boolean rush, int rescue) {
		public static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("suit").forGetter(State::suitId),
				Codec.LONG.fieldOf("start").forGetter(State::start),
				Codec.LONG.fieldOf("seed").forGetter(State::seed),
				Codec.INT.fieldOf("flight").forGetter(State::flight),
				Codec.INT.optionalFieldOf("kind", MicroRepeaterSchedule.KIND_FAR).forGetter(State::kind),
				Codec.INT.optionalFieldOf("travel", 0).forGetter(State::travel),
				BlockPos.CODEC.optionalFieldOf("platform").forGetter(State::platform),
				Codec.DOUBLE.fieldOf("ox").forGetter(State::ox),
				Codec.DOUBLE.fieldOf("oy").forGetter(State::oy),
				Codec.DOUBLE.fieldOf("oz").forGetter(State::oz),
				Codec.FLOAT.fieldOf("yaw").forGetter(State::facingYaw),
				Codec.INT.fieldOf("equipped").forGetter(State::equipped),
				Codec.LONG.optionalFieldOf("order", -1L).forGetter(State::order),
				Codec.INT.optionalFieldOf("situation", MicroRepeaterSchedule.CALM).forGetter(State::situation),
				Codec.BOOL.optionalFieldOf("rush", false).forGetter(State::rush),
				Codec.INT.optionalFieldOf("rescue", -1).forGetter(State::rescue)).apply(i, State::new));

		public static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = StreamCodec.of(State::write, State::read);

		private static void write(RegistryFriendlyByteBuf buf, State s) {
			buf.writeUtf(s.suitId);
			buf.writeLong(s.start);
			buf.writeLong(s.seed);
			buf.writeVarInt(s.flight);
			buf.writeVarInt(s.kind);
			buf.writeVarInt(s.travel);
			buf.writeOptional(s.platform, (b, p) -> b.writeBlockPos(p));
			buf.writeDouble(s.ox);
			buf.writeDouble(s.oy);
			buf.writeDouble(s.oz);
			buf.writeFloat(s.facingYaw);
			buf.writeVarInt(s.equipped);
			buf.writeLong(s.order);
			buf.writeVarInt(s.situation);
			buf.writeBoolean(s.rush);
			buf.writeVarInt(s.rescue + 1);
		}

		private static State read(RegistryFriendlyByteBuf buf) {
			return new State(buf.readUtf(), buf.readLong(), buf.readLong(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
					buf.readOptional(b -> b.readBlockPos()), buf.readDouble(), buf.readDouble(), buf.readDouble(),
					buf.readFloat(), buf.readVarInt(), buf.readLong(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt() - 1);
		}

		/** The parts leave a source in sight (a walking platform suit or a standing sentry), not a far point. */
		public boolean stepOff() {
			return kind != MicroRepeaterSchedule.KIND_FAR;
		}

		public boolean sentry() {
			return kind == MicroRepeaterSchedule.KIND_SENTRY;
		}

		public Vec3 origin() {
			return new Vec3(ox, oy, oz);
		}

		/** The arrival order: the situational one ({@code order}), or -- a call saved before it existed -- the seed's shuffle. */
		public MicroRepeaterSchedule.Part[] parts() {
			return order >= 0 ? MicroRepeaterSchedule.unpack(order) : MicroRepeaterSchedule.order(seed);
		}

		public MicroRepeaterSchedule.Timing timing() {
			return new MicroRepeaterSchedule.Timing(parts(), flight, kind, travel, rush, rescue);
		}

		/** Has part {@code p} finished building on at {@code age}? (Both sides: what is online.) */
		public boolean built(MicroRepeaterSchedule.Part p, float age) {
			return age >= timing().done(p);
		}

		public boolean worn(EquipmentSlot slot) {
			return (equipped & (1 << bit(slot))) != 0;
		}

		State withEquipped(int mask) {
			return new State(suitId, start, seed, flight, kind, travel, platform, ox, oy, oz, facingYaw, mask, order, situation, rush, rescue);
		}

		State withOrder(MicroRepeaterSchedule.Part[] parts, int sit) {
			return new State(suitId, start, seed, flight, kind, travel, platform, ox, oy, oz, facingYaw, equipped,
					MicroRepeaterSchedule.pack(parts), sit, rush, rescue);
		}

		State withRescue(int at) {
			return new State(suitId, start, seed, flight, kind, travel, platform, ox, oy, oz, facingYaw, equipped, order, situation, rush, at);
		}
	}

	public static void initialize() {
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> finishNow(handler.player));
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

	/** Is a Micro-Repeaters call running for this player? (Both sides.) */
	public static boolean active(net.minecraft.world.entity.player.Player player) {
		return state(player) != null;
	}

	/** Is {@code suitId} a suit the Micro-Repeaters can call (Mk VI or later, not the Hulkbuster)? */
	public static boolean callable(String suitId) {
		return suitId != null && SUITS.contains(suitId);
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
		if (suit == null || be == null || !StarkGear.hasRepeaters(player) || StarkGear.plainCallForTests(player) || !callable(suit.id())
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
		return s != null && !s.isRemoved() && s.isOwner(player) && callable(s.suitId()) && s.pieceCount() == 4 && !s.crated()
				&& !s.wrecked() && s.phase() == IronManSentryEntity.PHASE_IDLE && !s.busy() && s.level() == player.level();
	}

	/** This player's sentry suits the repeaters could call, youngest (most recently stepped out of) first. */
	public static List<IronManSentryEntity> sentries(ServerPlayer player) {
		List<IronManSentryEntity> out = new ArrayList<>();
		for (IronManSentryEntity s : player.serverLevel().getEntities(
				net.minecraft.world.level.entity.EntityTypeTest.forClass(IronManSentryEntity.class), e -> sentryCallable(player, e))) {
			out.add(s);
		}
		out.sort(java.util.Comparator.comparingInt(e -> e.tickCount));
		return out;
	}

	// ---------------------------------------------------------------- v0.17.7 (user): sentries in unloaded chunks

	/** Ticks a far sentry's chunk has to load and the sentry to turn up before the recall gives up. */
	public static final int LOCATE_TICKS = 120;
	/** Our own ticket (level 31: entity-ticking, so the sentry entity loads) on a far sentry's chunk while it is being located. */
	public static final net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> SENTRY_TICKET =
			net.minecraft.server.level.TicketType.create("projecthero_sentry_call", java.util.Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong), 200);

	/** A sentry recall waiting for the sentry's chunk to load (server only, cleared by ServerStateReset; nothing is taken until found). */
	private record Locating(UUID sentry, BlockPos pos, long since, String suitId) {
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
		if (!StarkGear.hasRepeaters(player) || active(player) || locating(player) || IronManSuitUpManager.inTransition(player)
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
		LOCATING.put(player.getUUID(), new Locating(e.sentry(), e.pos(), player.level().getGameTime(), e.suitId()));
		IronManSuit suit = IronManSuits.byId(e.suitId());
		player.displayClientMessage(Component.translatable("message.projecthero.micro_repeaters.locating",
				suit == null ? Component.literal(e.suitId()) : Component.translatable(suit.nameKey()),
				(int) Math.sqrt(e.pos().distSqr(player.blockPosition()))).withStyle(ChatFormatting.AQUA), true);
		return true;
	}

	private static void tickLocating(ServerPlayer player) {
		Locating loc = LOCATING.get(player.getUUID());
		if (loc == null) {
			return;
		}
		ServerLevel level = player.serverLevel();
		net.minecraft.world.entity.Entity ent = level.getEntity(loc.sentry());
		if (ent instanceof IronManSentryEntity s && sentryCallable(player, s)) {
			LOCATING.remove(player.getUUID());
			if (!callSentry(player, s)) {
				IronManSuit suit = s.suit();
				if (!active(player)) { // (callSentry says why when it is the power)
					player.displayClientMessage(Component.translatable("message.projecthero.micro_repeaters.lost",
							suit == null ? Component.literal(loc.suitId()) : Component.translatable(suit.nameKey())).withStyle(ChatFormatting.RED), true);
				}
			}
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
				com.projecthero.mod.ironman.data.StarkSentryRegistry.get(player.getServer()).remove(loc.sentry());
			}
			IronManSuit suit = IronManSuits.byId(loc.suitId());
			player.displayClientMessage(Component.translatable("message.projecthero.micro_repeaters.lost",
					suit == null ? Component.literal(loc.suitId()) : Component.translatable(suit.nameKey())).withStyle(ChatFormatting.RED), true);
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
	 * starts. {@code straight}: the platform is loaded, entity-ticking and in range, so the suit walks off it where it stands;
	 * otherwise its parts travel unseen for a time set by the real distance and come in from its bearing. Refused (false, nothing
	 * moved) when the suit cannot pay the distance's energy cost.
	 */
	public static boolean start(ServerPlayer player, IronManSuit suit, IronManSuitPlatformBlockEntity be, boolean straight) {
		ServerLevel level = player.serverLevel();
		String suitId = suit.id();
		BlockPos pad = be.getBlockPos();
		double dist = Vec3.atCenterOf(pad).distanceTo(player.position());
		float energyFrac = be.suitEnergy() / Math.max(1f, suit.energyCapacity());
		if (refuseLowPower(player, suit, energyFrac, dist)) {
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
		Direction facing = be.getBlockState().hasProperty(IronManSuitPlatformBlock.FACING)
				? be.getBlockState().getValue(IronManSuitPlatformBlock.FACING) : Direction.NORTH;
		Vec3 stand = new Vec3(pad.getX() + 0.5 + facing.getStepX() * STEP_DISTANCE, pad.getY() + 0.2,
				pad.getZ() + 0.5 + facing.getStepZ() * STEP_DISTANCE);
		begin(player, suit, taken, energyFrac, integrity, Vec3.atCenterOf(pad), straight ? MicroRepeaterSchedule.KIND_PLATFORM
				: MicroRepeaterSchedule.KIND_FAR, straight ? Optional.of(pad) : Optional.empty(), stand, facing.toYRot());
		return true;
	}

	/**
	 * v0.17.7 (user): call a suit standing in Sentry Mode back as twelve parts -- it bursts apart where it stands (in sight) or its
	 * parts travel in from its bearing (far / not ticking). The sentry's own charge and integrity come with it. False (nothing
	 * moved) if it cannot be called or cannot pay the distance's energy cost.
	 */
	public static boolean callSentry(ServerPlayer player, IronManSentryEntity s) {
		if (!StarkGear.hasRepeaters(player) || active(player) || IronManSuitUpManager.inTransition(player)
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
		boolean inSight = dist <= MicroRepeaterSchedule.NEAR_RANGE && IronManChunkTickets.entityTicking(player.serverLevel(), s.position());
		Vec3 feet = s.position();
		float yaw = s.getYRot();
		List<ItemStack> taken = new ArrayList<>(s.packIntoCrate()); // the four stamped stacks; the sentry is gone
		while (taken.size() < 4) {
			taken.add(ItemStack.EMPTY);
		}
		begin(player, suit, taken, energyFrac, integrity, feet, inSight ? MicroRepeaterSchedule.KIND_SENTRY : MicroRepeaterSchedule.KIND_FAR,
				Optional.empty(), feet, yaw);
		return true;
	}

	/** The shared start: store the stacks, pay the energy, set up the timetable and the suit-up transition. */
	private static void begin(ServerPlayer player, IronManSuit suit, List<ItemStack> taken, float energyFrac, float integrity, Vec3 source,
			int kind, Optional<BlockPos> pad, Vec3 stand, float yaw) {
		ServerLevel level = player.serverLevel();
		String suitId = suit.id();
		double dist = source.distanceTo(player.position());
		Vec3 origin;
		int travel = 0;
		if (kind != MicroRepeaterSchedule.KIND_FAR) {
			origin = stand;
		} else {
			Vec3 d = new Vec3(source.x - player.getX(), 0, source.z - player.getZ());
			if (d.lengthSqr() < 1.0e-4) {
				double ang = level.random.nextDouble() * Math.PI * 2;
				d = new Vec3(Math.cos(ang), 0, Math.sin(ang));
			}
			origin = player.position().add(d.normalize().scale(MicroRepeaterSchedule.FAR_ORIGIN_DISTANCE))
					.add(0, MicroRepeaterSchedule.FAR_ORIGIN_HEIGHT, 0);
			travel = MicroRepeaterSchedule.travelTicks(dist);
		}
		int flight = MicroRepeaterSchedule.flightTicks(origin.distanceTo(player.position()));
		long seed = level.random.nextLong();
		int situation = situation(player);
		boolean rush = situation == MicroRepeaterSchedule.FALLING; // falling: burst at once, parts close together
		State st = new State(suitId, level.getGameTime(), seed, flight, kind, travel, pad, origin.x, origin.y, origin.z,
				yaw, 0, MicroRepeaterSchedule.pack(MicroRepeaterSchedule.situationalOrder(situation, seed)), situation, rush, rush ? 0 : -1);
		player.setAttached(ModAttachments.MICRO_REPEATER_STACKS, taken);
		player.setAttached(ModAttachments.MICRO_REPEATER_CALL, st);

		// v0.17.7 (user): the call drains the called suit by distance (3 % + 1 % per 40 blocks, at most 30 %)
		float cap = suit.energyCapacity();
		IronManEnergy.setEnergy(player, suitId, Math.max(0f, (energyFrac - costFraction(suit, dist)) * cap));
		IronManEnergy.setIntegrity(player, suitId, integrity);

		int total = st.timing().total() + 2;
		TonyStarkState s = TonyStark.state(player);
		s.transitionSuit = suitId;
		s.transitionUp = true;
		s.transitionTotal = total;
		s.transitionTicks = total;
		s.transitionMask = 0;
		s.transitionReleaseMask = 0;
		s.transitionPlan = 0;
		s.transitionBracelet = false;
		// arms out to receive the parts (every viewer sees it); the parts' own build is drawn by MicroRepeaterClient
		IronManSuitFx.startPose(player, IronManSuitFx.POSE_RECEIVE, total, IronManSuitFx.STYLE_PLATES, 0);

		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6f, 1.6f);
		if (kind != MicroRepeaterSchedule.KIND_FAR) {
			level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.NETHERITE_BLOCK_STEP, SoundSource.PLAYERS, 1.0f, 0.8f);
		}
		player.displayClientMessage(Component.translatable("message.projecthero.micro_repeaters.incoming_eta",
				Component.translatable(suit.nameKey()), (int) dist, Math.max(1, Math.round(total / 20f)),
				Math.round(costFraction(suit, dist) * 100f)).withStyle(ChatFormatting.AQUA), true);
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
		long age = player.level().getGameTime() - st.start();
		ServerLevel level = player.serverLevel();
		st = resituate(player, st, age);
		MicroRepeaterSchedule.Timing t = st.timing();
		MicroRepeaterSchedule.Timing t0 = t;
		earlyAbilities(player, st, t0, age);
		if (st.stepOff() && age == t0.walk) {
			// the suit comes apart in front of its platform
			Vec3 o = st.origin();
			level.playSound(null, o.x, o.y + 1, o.z, IronManSuitUpSounds.SUIT_OPEN, SoundSource.PLAYERS, 0.9f, 1.0f);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, o.x, o.y + 1.0, o.z, 14, 0.3, 0.5, 0.3, 0.08);
		}
		for (Part p : MicroRepeaterSchedule.PARTS) {
			if (age == t.launch(p)) {
				Vec3 o = st.origin();
				IronManSuitUpSounds.playAt(level, o.x, o.y + 1, o.z, IronManSuitUpSounds.THRUSTER, 0.7f, 1.0f);
			}
			if (age == t.arrive(p)) {
				// the latch: a clank, a jolt of sparks at the body part
				double y = player.getY() + partHeight(p) * player.getScale();
				IronManSuitUpSounds.playAt(level, player.getX(), y, player.getZ(), IronManSuitUpSounds.PIECE_HIT, 0.9f, 0.9f + level.random.nextFloat() * 0.3f);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), y, player.getZ(), 6, 0.2, 0.1, 0.2, 0.05);
			}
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
		// floating doing the armour calling pose"): boots worn + gauntlets built while airborne -> the suit's real flight (the shared
		// directional flight, flight pose and thrusters); the rest of the parts keep coming in onto the flying wearer
		if (!IronManFlight.isFlying(player) && flightOnline(player) && !player.onGround() && !player.isInWater() && !player.isPassenger()
				&& !player.isFallFlying() && !player.getAbilities().instabuild) {
			IronManSuit flier = IronManSuits.byId(st.suitId());
			if (flier != null && flier.manualFlight() && IronManEnergy.has(player, st.suitId(), 1.0f)) {
				IronManFlight.setFlying(player, true);
			}
		}
		if (mask == 15 && age >= t.total() + LINGER_TICKS) {
			clear(player);
			// still in the air when the suit is on (a falling call): it is flying now, not dropping
			IronManSuit suit = IronManSuits.byId(st.suitId());
			if (!player.onGround() && !player.isInWater() && suit != null && suit.manualFlight() && !IronManFlight.isFlying(player)
					&& IronManArmor.wearingFullSuit(player, st.suitId())) {
				IronManFlight.setFlying(player, true);
			}
		}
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
			if (viewer != player) {
				level.sendParticles(viewer, ParticleTypes.ELECTRIC_SPARK, false, player.getX(), player.getY() + 1.6, player.getZ(), 8, 0.2, 0.1,
						0.2, 0.05);
			}
		}
		player.displayClientMessage(Component.translatable("message.projecthero.ironman.suit_online",
				Component.translatable("projecthero.ironman.suit." + suitId + ".name")).withStyle(ChatFormatting.AQUA), true);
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
	}

	/** Ticks since the last hit by a mob that still count as "in combat". */
	public static final int COMBAT_MEMORY_TICKS = 200;
	/** A hostile targeting you within this range counts as combat. */
	public static final double COMBAT_RANGE = 16.0;

	/**
	 * What the wearer is doing right now ({@link MicroRepeaterSchedule#FALLING} > {@code UNDERWATER} > {@code COMBAT} > {@code CALM}):
	 * falling = airborne (not riding, gliding, swimming or flying) and dropping fast, 1.5+ blocks into the fall, or with no ground in
	 * the 3 blocks below; underwater = head under water; combat = hit by a mob in the last 10 s, or a hostile within 16 blocks has you
	 * as its target.
	 */
	public static int situation(ServerPlayer p) {
		Integer forced = FORCED.get(p.getUUID());
		if (forced != null) {
			return forced;
		}
		if (!p.onGround() && !p.isInWater() && !p.isInLava() && !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying
				&& !IronManFlight.isFlying(p)
				&& (p.fallDistance >= 1.5f || p.getDeltaMovement().y < -0.35 || noGroundBelow(p, 3))) {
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
			if (!p.level().getBlockState(b).getCollisionShape(p.level(), b).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Each tick: if the situation has become more urgent (calm -> combat -> underwater -> falling), the parts still waiting re-plan
	 * behind the ones already in the air -- jump off something mid-call and the boots and gauntlets come next.
	 */
	private static State resituate(ServerPlayer player, State st, long age) {
		int now = situation(player);
		if (now <= st.situation()) {
			return st;
		}
		MicroRepeaterSchedule.Timing t = st.timing();
		java.util.Set<Part> launched = java.util.EnumSet.noneOf(Part.class);
		for (Part p : MicroRepeaterSchedule.PARTS) {
			if (age >= t.launch(p)) {
				launched.add(p);
			}
		}
		State next = st.withOrder(MicroRepeaterSchedule.reorder(st.parts(), launched, now, st.seed()), now);
		if (now == MicroRepeaterSchedule.FALLING && next.rescue() < 0) {
			next = next.withRescue((int) age); // v0.17.7 (user): a fall mid-call rushes the boots and gauntlets in (RESCUE_FLIGHT)
		}
		player.setAttached(ModAttachments.MICRO_REPEATER_CALL, next);
		return next;
	}

	/** Both gauntlets have built on: Repulsor Blast works before the rest of the suit. */
	public static boolean gauntletsOnline(net.minecraft.world.entity.player.Player player) {
		State st = state(player);
		float age = age(player, st);
		return st != null && st.built(Part.RIGHT_GAUNTLET, age) && st.built(Part.LEFT_GAUNTLET, age);
	}

	/** Both boots have built on: you hover (no fall damage), and fly once the suit is on. */
	public static boolean bootsOnline(net.minecraft.world.entity.player.Player player) {
		State st = state(player);
		float age = age(player, st);
		return st != null && st.built(Part.RIGHT_BOOT, age) && st.built(Part.LEFT_BOOT, age);
	}

	/**
	 * v0.17.7: repulsor flight is online mid-call -- the boots are worn (their real piece is on) and both gauntlets have built on. Real
	 * flight starts by itself if airborne, and the double-tap take-off works from here on.
	 */
	public static boolean flightOnline(net.minecraft.world.entity.player.Player player) {
		State st = state(player);
		return st != null && st.worn(EquipmentSlot.FEET) && gauntletsOnline(player);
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

	private static void earlyAbilities(ServerPlayer player, State st, MicroRepeaterSchedule.Timing t, long age) {
		if (st.built(Part.RIGHT_BOOT, age) && st.built(Part.LEFT_BOOT, age) && !player.onGround()) {
			player.fallDistance = 0f; // the boots hold you up (the hover itself is the client's, MicroRepeaterClient)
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
	 * R mid-call: with both gauntlets built on, the suit's own Repulsor Blast (damage and cooldown from its ArmourySpec) fires from the
	 * bare-shouldered wearer. True when the key was the call's (so nothing else handles it).
	 */
	public static boolean repulsorKey(ServerPlayer player, boolean pressed) {
		State st = state(player);
		if (st == null || !gauntletsOnline(player)) {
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
		player.removeAttached(ModAttachments.MICRO_REPEATER_CALL);
		player.removeAttached(ModAttachments.MICRO_REPEATER_STACKS);
	}

	// ---------------------------------------------------------------- safety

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
