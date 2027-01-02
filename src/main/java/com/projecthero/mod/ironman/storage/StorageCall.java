package com.projecthero.mod.ironman.storage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.LegionCalls;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.IronManSuitPartEntity;
import com.projecthero.mod.ironman.entity.SentryDuty;
import com.projecthero.mod.ironman.entity.SentrySend;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;
import com.projecthero.mod.ironman.suit.StarboundCall;
import com.projecthero.mod.ironman.suit.flight.SuitFlight;
import com.projecthero.mod.network.IronManSuitListPayload;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * v0.18.11 (user: "Iron Man armours should be able to fly to you from storage boxes like chests and things"): a suit out of a container. Its land
 * is loaded if need be, the lid opens, the pieces shoot out one after the other and stand together beside it; from then on it is a suit in Sentry
 * Mode like any other, and does whatever it was called for ({@link Job}): so every way of flying there is stays the one it always was.
 *
 * <p>Each piece is in exactly one place all along: in the container, in a flying part ({@link IronManSuitPartEntity}, saved with its land), or on
 * the suit. A part whose call is over (log-out, death, a restart, a change of mind) puts itself back ({@link #giveBack}).
 */
public final class StorageCall {
	/** Boots first: it builds itself up from the ground. */
	private static final ArmorItem.Type[] ORDER = { ArmorItem.Type.BOOTS, ArmorItem.Type.LEGGINGS, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.HELMET };
	private static final int LOAD_TICKS = 240, LID = 8, GAP = 7, SETTLE = 9;
	/** Without its chestplate (the reactor) nothing flies. */
	private static final int CHEST = 2;

	/** What a suit is wanted for once it stands. */
	public interface Job {
		/** Asked every tick until then; false = everything back into the container. */
		boolean wanted(ServerPlayer p, ServerLevel box);

		/** Off it goes. False = it can't: back into the container. */
		boolean go(ServerPlayer p, IronManSentryEntity s);

		/** The share of its charge it needs. */
		float cost(ServerPlayer p, BlockPos from);

		default boolean toOwner() {
			return false;
		}

		default boolean joins() {
			return false;
		}

		default long party() {
			return -1;
		}
	}

	private static final class Launch {
		final UUID owner;
		final StoredSuits.Note note;
		final Job job;
		final List<ArmorItem.Type> types = new ArrayList<>();
		final List<UUID> parts = new ArrayList<>();
		int waited, age = -1, next;
		Vec3 spot, mouth;
		float yaw;

		Launch(UUID owner, StoredSuits.Note note, Job job) {
			this.owner = owner;
			this.note = note;
			this.job = job;
		}
	}

	/** Ids, places and numbers only. */
	private static final List<Launch> LAUNCHES = new ArrayList<>();
	/** Parts in the air that still belong to one of them. */
	private static final Set<UUID> HELD = new HashSet<>();
	private static final Map<UUID, String> SAID = new HashMap<>();

	private StorageCall() {
	}

	public static void initialize() {
		BoxWatch.initialize();
		ServerTickEvents.END_SERVER_TICK.register(StorageCall::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (Launch l : List.copyOf(LAUNCHES)) {
				stop(server, l);
			}
		});
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		LAUNCHES.clear();
		HELD.clear();
		SAID.clear();
		BoxWatch.clearSessionState();
	}

	// ------------------------------------------------------------------ which there are

	/** Era I goes on in a Stark Gantry, Hulkbuster I waits in orbit; everything from the Mk VI on may come. With Extremis: every suit. */
	public static boolean mayCome(ServerPlayer p, String suitId) {
		return SentrySend.kind(suitId) || com.projecthero.mod.ironman.endosym.EndoSymSuit.SUIT.equals(suitId) || EraThree.HULKBUSTER.equals(suitId) || com.projecthero.mod.ironman.extremis.EveryMark.byVirus(p, suitId);
	}

	private static boolean leaving(StoredSuits.Note n) {
		return LAUNCHES.stream().anyMatch(l -> l.note.same(n.owner(), n.at(), n.suitId()));
	}

	/** {@code p}'s suits in containers of {@code level}: whole ones first, then the one put away last. Notes only, nothing is loaded. */
	public static List<StoredSuits.Note> in(ServerPlayer p, ServerLevel level) {
		return StoredSuits.get(p.server).of(p.getUUID()).stream().filter(n -> n.at().dimension() == level.dimension() && (n.mask() & CHEST) != 0
				&& mayCome(p, n.suitId()) && !leaving(n)).sorted(Comparator.comparing(n -> !n.whole())).toList();
	}

	/** v0.18.12: the living Mk XVIII out of a container of {@code p}'s in any dimension, however far off: its four pieces at once, or null. {@code at}: where that was. */
	public static List<ItemStack> takeWhole(ServerPlayer p, String suitId, java.util.function.Consumer<net.minecraft.core.GlobalPos> at) {
		for (StoredSuits.Note n : StoredSuits.get(p.server).of(p.getUUID())) {
			ServerLevel level = p.server.getLevel(n.at().dimension());
			if (!n.suitId().equals(suitId) || !n.whole() || leaving(n) || level == null) {
				continue;
			}
			BlockPos pos = n.at().pos();
			com.projecthero.mod.ironman.suit.IronManChunkTickets.hold(level, pos);
			SuitBox.Pieces now = SuitBox.look(level, pos);
			BoxWatch.forget(StoredSuits.get(p.server), n.at(), now);
			if (now.mask(suitId) != 15 || !SuitBox.opens(level, pos, p)) {
				continue;
			}
			List<ItemStack> out = new ArrayList<>();
			for (int i = ORDER.length - 1; i >= 0; i--) { // (the helmet first)
				ItemStack piece = SuitBox.take(level, pos, suitId, ORDER[i]);
				if (!piece.isEmpty()) {
					out.add(piece);
				}
			}
			BoxWatch.forget(StoredSuits.get(p.server), n.at(), SuitBox.look(level, pos));
			if (out.size() == 4) {
				at.accept(n.at());
				return out;
			}
			out.forEach(s -> giveBack(level, pos, p.getUUID(), s)); // (a container that won't give one of them)
		}
		return null;
	}

	/** As {@link #in}, where they are, with a look into those whose land is loaded: what is gone from there is forgotten. */
	public static List<StoredSuits.Note> here(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		StoredSuits notes = StoredSuits.get(p.server);
		List<StoredSuits.Note> out = new ArrayList<>();
		for (StoredSuits.Note n : in(p, level)) {
			if (!level.isLoaded(n.at().pos())) {
				out.add(n);
				continue;
			}
			SuitBox.Pieces now = SuitBox.look(level, n.at().pos());
			BoxWatch.forget(notes, n.at(), now);
			int mask = n.mask() & now.mask(n.suitId());
			if ((mask & CHEST) != 0) {
				out.add(new StoredSuits.Note(n.owner(), n.at(), n.suitId(), mask, now.charge(n.suitId()), now.integrity(n.suitId()), n.since()));
			}
		}
		out.sort(Comparator.comparing(n -> !n.whole()));
		return out;
	}

	private static StoredSuits.Note pick(ServerPlayer p, String suitId, boolean whole) {
		return here(p).stream().filter(n -> n.suitId().equals(suitId) && (n.whole() || !whole)).findFirst().orElse(null);
	}

	private static double distance(ServerPlayer p, StoredSuits.Note n) {
		return Math.sqrt(n.at().pos().distSqr(p.blockPosition()));
	}

	/** Does it come in twelve parts to them? */
	private static boolean inParts(ServerPlayer p, StoredSuits.Note n) {
		return n.at().dimension() == p.level().dimension() && n.whole() && MicroRepeaterCall.may(p, n.suitId());
	}

	private static boolean canCome(ServerPlayer p, StoredSuits.Note n) {
		return n.integrity() > 0f && n.charge() >= CALL.cost(p, n.at().pos()) - 1.0e-4f;
	}

	/** The cards for the call menu, one per suit. */
	public static List<IronManSuitListPayload.Option> options(ServerPlayer p) {
		List<IronManSuitListPayload.Option> out = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		for (StoredSuits.Note n : here(p)) {
			if (!living(n) && seen.add(n.suitId())) {
				out.add(new IronManSuitListPayload.Option(n.suitId(), IronManSuitListPayload.SOURCE_STORED, n.charge(), n.integrity(), (int) distance(p, n)));
			}
		}
		return out;
	}

	/** Is there one a tap of H would bring? (Asked often: only the notes are read.) */
	public static boolean any(ServerPlayer p) {
		return in(p, p.serverLevel()).stream().anyMatch(n -> !living(n) && canCome(p, n));
	}

	/** v0.18.12: the Endo-Sym comes its own way ({@link #takeWhole}), not in pieces and not for charge. */
	private static boolean living(StoredSuits.Note n) {
		return com.projecthero.mod.ironman.endosym.EndoSymSuit.SUIT.equals(n.suitId());
	}

	/** v0.18.12: is all of {@code suitId} in a container of theirs, in any dimension? */
	public static boolean whole(ServerPlayer p, String suitId) {
		return StoredSuits.get(p.server).of(p.getUUID()).stream().anyMatch(n -> n.suitId().equals(suitId) && n.whole() && n.integrity() > 0f && !leaving(n));
	}

	// ------------------------------------------------------------------ calling

	private static final Job CALL = new Job() {
		@Override
		public boolean wanted(ServerPlayer p, ServerLevel box) {
			return p.level() == box && TonyStark.hasPower(p) && !IronManArmor.wearingAnyIronMan(p) && !IronManSuitUpManager.inTransition(p) && !MicroRepeaterCall.active(p);
		}

		@Override
		public boolean go(ServerPlayer p, IronManSentryEntity s) {
			if (s.pieceCount() == 4 && MicroRepeaterCall.may(p, s.suitId())) {
				return MicroRepeaterCall.callSentry(p, s);
			}
			if (s.pieceCount() == 4 && com.projecthero.mod.ironman.extremis.EveryMark.byVirus(p, s.suitId()) && com.projecthero.mod.ironman.extremis.EveryMark.ownWay(s.suitId())) {
				return com.projecthero.mod.ironman.extremis.EveryMark.setOff(p, s, cost(p, s.blockPosition()));
			}
			EraThreeCall.bring(p, s);
			return s.calledIn() || EraThreeCall.onItsWay(p, s.getUUID());
		}

		@Override
		public float cost(ServerPlayer p, BlockPos from) {
			return EraThree.callCost(Math.sqrt(from.distSqr(p.blockPosition())));
		}

		@Override
		public boolean toOwner() {
			return true;
		}
	};

	/** The menu's pick. */
	public static boolean call(ServerPlayer p, String suitId) {
		if (EraThreeCall.coming(p) || !CALL.wanted(p, p.serverLevel())) {
			return false;
		}
		StoredSuits.Note n = pick(p, suitId, false);
		return n == null ? no(p, "gone", suitId) : start(p, n, CALL);
	}

	/** H, with nothing standing anywhere and nothing in the pack: the favourite for this kind of place, else the one put away last. */
	public static boolean callAny(ServerPlayer p) {
		if (EraThreeCall.coming(p) || !CALL.wanted(p, p.serverLevel())) {
			return false;
		}
		List<StoredSuits.Note> all = here(p).stream().filter(n -> !living(n)).toList();
		if (all.isEmpty()) {
			return false;
		}
		Map<String, String> liked = com.projecthero.mod.ironman.data.SuitOrders.of(p).favourites();
		for (String what : List.of(com.projecthero.mod.ironman.suit.SuitErrands.need(p), "normal")) {
			for (StoredSuits.Note n : all) {
				if (n.suitId().equals(liked.get(what)) && canCome(p, n)) {
					return start(p, n, CALL);
				}
			}
		}
		start(p, all.stream().filter(n -> canCome(p, n)).findFirst().orElse(all.get(0)), CALL); // (with none that can: a line says why)
		return true;
	}

	/** {@code suitId} out of a container for {@code job}; only whole ones. False = there is none (a line has been said only if there is one that can't). */
	public static boolean send(ServerPlayer p, String suitId, Job job) {
		StoredSuits.Note n = pick(p, suitId, true);
		return n != null && start(p, n, job);
	}

	public static boolean has(ServerPlayer p, String suitId) {
		return pick(p, suitId, true) != null;
	}

	public static boolean start(ServerPlayer p, StoredSuits.Note n, Job job) {
		if (leaving(n) || refuses(p, n, job)) {
			return false;
		}
		Launch l = new Launch(p.getUUID(), n, job);
		LAUNCHES.add(l);
		ServerLevel level = p.server.getLevel(n.at().dimension());
		LegionCalls.ticket(level, n.at().pos());
		return level.isPositionEntityTicking(n.at().pos()) ? open(p, level, l) : true;
	}

	private static boolean refuses(ServerPlayer p, StoredSuits.Note n, Job job) {
		if (n.integrity() <= 0f) {
			return !no(p, "wrecked", n.suitId());
		}
		float cost = job.toOwner() && inParts(p, n) ? MicroRepeaterCall.costFraction(IronManSuits.byId(n.suitId()), distance(p, n)) : job.cost(p, n.at().pos());
		return n.charge() < cost - 1.0e-4f && !no(p, "low_charge", n.suitId());
	}

	/** Is one being got out for {@code p} to put on? */
	public static boolean coming(ServerPlayer p) {
		return LAUNCHES.stream().anyMatch(l -> l.job.toOwner() && l.owner.equals(p.getUUID()));
	}

	/** Is {@code suitId} being got out for {@code p}, for whatever? */
	public static boolean leaving(ServerPlayer p, String suitId) {
		return LAUNCHES.stream().anyMatch(l -> l.owner.equals(p.getUUID()) && l.note.suitId().equals(suitId));
	}

	/** How many are being got out for {@code owner}'s party of {@code id}. */
	public static int toParty(UUID owner) {
		return (int) LAUNCHES.stream().filter(l -> l.job.party() >= 0 && l.owner.equals(owner)).count();
	}

	/** How many are being got out for {@code owner}'s squad. */
	public static int joining(UUID owner) {
		return (int) LAUNCHES.stream().filter(l -> l.job.joins() && l.owner.equals(owner)).count();
	}

	public static void partyOver(MinecraftServer server, UUID owner) {
		for (Launch l : List.copyOf(LAUNCHES)) {
			if (l.job.party() >= 0 && l.owner.equals(owner)) {
				stop(server, l);
			}
		}
	}

	/** On {@code duty} straight from the container. */
	public static Job duty(SentryDuty duty) {
		return new Job() {
			@Override
			public boolean wanted(ServerPlayer p, ServerLevel box) {
				return p.level() == box && TonyStark.hasPower(p);
			}

			@Override
			public boolean go(ServerPlayer p, IronManSentryEntity s) {
				s.giveDuty(duty, cost(p, s.blockPosition()));
				com.projecthero.mod.ironman.suit.SuitErrands.said(p, duty, s.suitId());
				return true;
			}

			@Override
			public float cost(ServerPlayer p, BlockPos from) {
				return duty.cost(from, p);
			}

			@Override
			public long party() {
				return duty.job() == SentryDuty.Job.PARTY ? duty.partyId() : -1;
			}
		};
	}

	// ------------------------------------------------------------------ out of it

	private static void tick(MinecraftServer server) {
		for (Launch l : List.copyOf(LAUNCHES)) {
			ServerPlayer p = StarboundCall.owner(server, l.owner);
			ServerLevel level = server.getLevel(l.note.at().dimension());
			if (!LAUNCHES.contains(l)) {
				continue;
			}
			if (p == null || level == null || !p.isAlive() || !l.job.wanted(p, level)) {
				stop(server, l);
				continue;
			}
			BlockPos box = l.note.at().pos();
			if (++l.waited % 40 == 39) {
				LegionCalls.ticket(level, box);
			}
			if (l.age >= 0) {
				run(p, level, l);
			} else if (level.isPositionEntityTicking(box)) {
				open(p, level, l);
			} else if (l.waited > LOAD_TICKS) {
				stop(server, l);
				no(p, "gone", l.note.suitId());
			}
		}
	}

	/** Its land is there: is the suit, and can it leave? Then the lid goes up. */
	private static boolean open(ServerPlayer p, ServerLevel level, Launch l) {
		StoredSuits.Note n = l.note;
		BlockPos box = n.at().pos();
		SuitBox.Pieces now = SuitBox.look(level, box);
		int mask = n.mask() & now.mask(n.suitId());
		if ((mask & CHEST) == 0) {
			BoxWatch.forget(StoredSuits.get(p.server), n.at(), now);
			return refuse(p, l, "gone");
		}
		StoredSuits.Note real = new StoredSuits.Note(n.owner(), n.at(), n.suitId(), mask, now.charge(n.suitId()), now.integrity(n.suitId()), n.since());
		if (refuses(p, real, l.job)) {
			LAUNCHES.remove(l);
			return false;
		}
		if (!SuitBox.opens(level, box, p)) {
			return refuse(p, l, "locked");
		}
		if (!place(p, level, l, real)) {
			return false;
		}
		for (ArmorItem.Type t : ORDER) {
			if ((mask & 1 << SuitBox.index(t)) != 0) {
				l.types.add(t);
			}
		}
		l.age = 0;
		SuitBox.lid(level, box, true);
		return true;
	}

	private static boolean refuse(ServerPlayer p, Launch l, String why) {
		LAUNCHES.remove(l);
		return no(p, why, l.note.suitId());
	}

	/** Where it stands together: in front of the container, else beside it, else on top. */
	private static boolean place(ServerPlayer p, ServerLevel level, Launch l, StoredSuits.Note n) {
		BlockPos box = n.at().pos();
		boolean big = EraThree.HULKBUSTER.equals(n.suitId());
		EntityDimensions size = IronManEntityTypes.SENTRY.getDimensions().scale(big ? 2f : 1f);
		Direction front = SuitBox.front(level.getBlockState(box));
		boolean room = false;
		for (Direction d : new Direction[] { front, front.getClockWise(), front.getCounterClockWise(), front.getOpposite(), Direction.UP }) {
			for (int up = 0; up <= 2; up++) {
				double out = d == Direction.UP ? 0 : 0.8 + size.width() / 2;
				Vec3 feet = Vec3.atBottomCenterOf(box).add(d.getStepX() * out, d == Direction.UP ? 1.0 + up : up == 2 ? -1 : up, d.getStepZ() * out);
				Vec3 mouth = Vec3.atCenterOf(box).add(d.getStepX() * 0.62, d == Direction.UP ? 0.62 : 0.2, d.getStepZ() * 0.62);
				if (!level.noCollision(size.makeBoundingBox(feet).deflate(0.02)) || level.clip(new ClipContext(mouth, feet.add(0, 1, 0), ClipContext.Block.COLLIDER,
						ClipContext.Fluid.NONE, CollisionContext.empty())).getType() != HitResult.Type.MISS) {
					continue;
				}
				room = true;
				if (!big && p.level() == level && l.job.toOwner() && inParts(p, n) && SuitFlight.sealedIn(p, feet, feet)) { // (a whole suit always gets out in the end)
					continue;
				}
				l.spot = feet;
				l.mouth = mouth;
				l.yaw = d == Direction.UP ? front.toYRot() : d.toYRot();
				return true;
			}
		}
		return refuse(p, l, room ? "sealed" : "no_room");
	}

	private static void run(ServerPlayer p, ServerLevel level, Launch l) {
		BlockPos box = l.note.at().pos();
		int t = l.age++ - LID;
		if (t >= 0 && t % GAP == 0 && l.next < l.types.size()) {
			ArmorItem.Type type = l.types.get(l.next);
			ItemStack piece = SuitBox.opens(level, box, p) ? SuitBox.take(level, box, l.note.suitId(), type) : ItemStack.EMPTY;
			if (!piece.isEmpty()) {
				StoredSuits.get(p.server).drop(l.owner, l.note.at(), l.note.suitId(), 1 << SuitBox.index(type));
				IronManSuitPartEntity e = IronManSuitPartEntity.outOfBox(level, p, piece, box, l.mouth, l.spot, l.yaw);
				HELD.add(e.getUUID());
				l.parts.add(e.getUUID());
				level.sendParticles(ParticleTypes.CLOUD, l.mouth.x, l.mouth.y, l.mouth.z, 2, 0.12, 0.08, 0.12, 0.03);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, l.mouth.x, l.mouth.y, l.mouth.z, 6, 0.12, 0.08, 0.12, 0.1);
				IronManSuitUpSounds.playAt(level, l.mouth.x, l.mouth.y, l.mouth.z, IronManSuitUpSounds.THRUSTER, 0.6f, 1.2f + l.next * 0.1f);
			}
			l.next++;
		}
		int last = LID + (l.types.size() - 1) * GAP;
		if (l.age == last + 6) {
			SuitBox.lid(level, box, false);
		}
		if (l.age >= last + IronManSuitPartEntity.BOX_FLY + SETTLE) {
			finish(p, level, l);
		}
	}

	/** All of it stands there: from here on it is a suit like any other. */
	private static void finish(ServerPlayer p, ServerLevel level, Launch l) {
		LAUNCHES.remove(l);
		String suit = l.note.suitId();
		List<ItemStack> pieces = new ArrayList<>();
		boolean chest = false;
		for (UUID id : l.parts) {
			HELD.remove(id);
			if (level.getEntity(id) instanceof IronManSuitPartEntity e && !e.isRemoved()) {
				ItemStack st = e.handOver();
				chest |= st.getItem() instanceof ArmorItem a && a.getType() == ArmorItem.Type.CHESTPLATE;
				pieces.add(st);
			}
		}
		if (!chest) { // (somebody was quicker)
			pieces.forEach(st -> giveBack(level, l.note.at().pos(), l.owner, st));
			no(p, "gone", suit);
			return;
		}
		IronManSentryEntity s = IronManSentryEntity.outOfBox(level, p, suit, pieces, l.spot, l.yaw, l.note.at().pos());
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, l.spot.x, l.spot.y + 1, l.spot.z, 16, 0.3, 0.5, 0.3, 0.08);
		IronManSuitUpSounds.playAt(level, l.spot.x, l.spot.y + 1, l.spot.z, IronManSuitUpSounds.LOCK_HEAVY, 0.8f, 1.0f);
		if (!l.job.go(p, s) && !s.isRemoved()) {
			for (ItemStack st : s.packIntoCrate()) {
				giveBack(level, l.note.at().pos(), l.owner, st);
			}
		}
	}

	/** It is off: what is out goes back in. */
	private static void stop(MinecraftServer server, Launch l) {
		LAUNCHES.remove(l);
		ServerLevel level = server.getLevel(l.note.at().dimension());
		for (UUID id : l.parts) {
			HELD.remove(id);
			if (level != null && level.getEntity(id) instanceof IronManSuitPartEntity e && !e.isRemoved()) {
				giveBack(level, l.note.at().pos(), l.owner, e.handOver());
			}
		}
		if (level != null && l.age >= 0 && level.isLoaded(l.note.at().pos())) {
			SuitBox.lid(level, l.note.at().pos(), false);
		}
	}

	/** Does the part {@code id} still belong to a call? (With a restart in between it doesn't.) */
	public static boolean holds(UUID id) {
		return HELD.contains(id);
	}

	/** {@code piece} into the container it came from; if that is gone or full, to its owner; if they aren't there, on the ground beside it. */
	public static void giveBack(ServerLevel level, BlockPos box, UUID owner, ItemStack piece) {
		if (piece.isEmpty()) {
			return;
		}
		if (piece.getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem a && SuitBox.put(level, box, piece.copy())) {
			SuitBox.Pieces now = SuitBox.look(level, box);
			StoredSuits.get(level.getServer()).add(owner, GlobalPos.of(level.dimension(), SuitBox.main(level, box)), a.suitId(), 1 << SuitBox.index(a.getType()),
					now.charge(a.suitId()), now.integrity(a.suitId()), level.getGameTime());
			return;
		}
		ServerPlayer p = StarboundCall.owner(level.getServer(), owner);
		if (p != null && p.isAlive()) {
			IronManSuitUpManager.giveBack(p, piece);
			return;
		}
		Vec3 at = Vec3.atBottomCenterOf(box).add(0, 1.1, 0);
		level.addFreshEntity(new ItemEntity(level, at.x, at.y, at.z, piece, 0, 0.1, 0));
	}

	// ------------------------------------------------------------------ words

	/** {@code key}'s line about the suit, in red; always false. */
	private static boolean no(ServerPlayer p, String key, String suitId) {
		SAID.put(p.getUUID(), key);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.stored." + key, EraThreeCall.name(suitId)).withStyle(ChatFormatting.RED), true);
		return false;
	}

	/** Gametests: the last line's key a player was shown, cleared by reading it. */
	public static String takeLastSaid(ServerPlayer p) {
		return SAID.remove(p.getUUID());
	}
}
