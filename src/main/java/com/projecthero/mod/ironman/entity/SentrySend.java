package com.projecthero.mod.ironman.entity;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.flight.SuitFlight;
import com.projecthero.mod.squad.Squads;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "you can send them a suit as long as they are within 100 blocks of you and it calls the closest suit in sentry mode to
 * you, you shift and hold H to send a suit to a friend or dog"): who Shift + hold H is about to send a suit to, and which suit. Wearing
 * one, that one goes, straight off you (user: "yes, make it fly straight to them please"). The server picks and tells the client
 * ({@link ModAttachments#IRON_MAN_SEND_TO}), which only marks them, so what is marked is what happens.
 */
public final class SentrySend {
	/** A squad mate or pet may be this far from the sender. */
	public static final double RANGE = 100.0;
	/** This close to the crosshair counts as pointing at somebody (degrees), on top of their own size. */
	public static final double AIM = 7.0;
	/** Room round small ones, so a parrot can be pointed at too (blocks). */
	private static final double MARGIN = 0.6;
	private static final int LOAD_TICKS = 160;
	/** ... and this many ms: a server catching up runs those ticks off before the land is there. */
	private static final long LOAD_MS = 8000;

	/** Synced to the sender while they hold the keys: entity id, name, and the middle of them (their client may not have them loaded). */
	public record To(int id, String name, float x, float y, float z) {
		public static final StreamCodec<FriendlyByteBuf, To> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, To::id,
				ByteBufCodecs.STRING_UTF8, To::name, ByteBufCodecs.FLOAT, To::x, ByteBufCodecs.FLOAT, To::y, ByteBufCodecs.FLOAT, To::z, To::new);
	}

	/** A suit in land that isn't loaded, asked for before it can set off (ids and numbers only). */
	private static final class Pending {
		final UUID to;
		final Set<UUID> tried = new HashSet<>();
		UUID sentry;
		BlockPos pos;
		String suitId;
		int ticks;
		long since;

		Pending(UUID to) {
			this.to = to;
		}
	}

	private record Suit(IronManSentryEntity loaded, UUID id, String suitId, BlockPos pos, double distance) {
	}

	private static final Map<UUID, Pending> PENDING = new HashMap<>();
	/** The suits that turned out to have no way out of where they stand, for whom they were sent to: not picked again for a while (ids only). */
	private static final Map<UUID, Stuck> STUCK = new HashMap<>();
	private static final int STUCK_TICKS = 1200;

	private record Stuck(UUID to, Set<UUID> suits, long until) {
	}

	private SentrySend() {
	}

	/** {@code ServerStateReset}, through {@link SentryLend}. */
	static void clearSessionState() {
		PENDING.clear();
		STUCK.clear();
	}

	// ------------------------------------------------------------------ who

	/** May {@code who} get a suit from {@code owner} at all: a squad mate, or an animal of their own that can wear one? */
	static boolean mine(ServerPlayer owner, LivingEntity who) {
		if (who == owner || !who.isAlive() || who.isRemoved() || who.level() != owner.level()) {
			return false;
		}
		return who instanceof ServerPlayer mate ? !mate.isSpectator() && Squads.areAllies(owner, mate)
				: SentryPet.kind(who) && SentryLend.mine(owner, who);
	}

	/**
	 * Whoever is nearest the crosshair; with {@code any}, nobody there, the closest one in range (an animal they ride comes first).
	 * Nothing has to be in sight: at this range there is always a hill in between.
	 */
	public static LivingEntity pick(ServerPlayer owner, boolean any) {
		if (any && owner.getVehicle() instanceof LivingEntity mount && mine(owner, mount)) {
			return mount;
		}
		Vec3 eye = owner.getEyePosition(), look = owner.getLookAngle();
		LivingEntity aimed = null, near = null;
		double bestOff = AIM, bestDist = RANGE * RANGE;
		java.util.List<LivingEntity> all = new java.util.ArrayList<>(owner.serverLevel().getEntitiesOfClass(LivingEntity.class,
				owner.getBoundingBox().inflate(RANGE), x -> !(x instanceof ServerPlayer) && mine(owner, x)));
		owner.serverLevel().players().stream().filter(x -> mine(owner, x)).forEach(all::add);
		for (LivingEntity e : all) {
			double d = e.distanceToSqr(owner);
			if (d > RANGE * RANGE) {
				continue;
			}
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			double dist = Math.max(0.5, to.length());
			double size = Math.toDegrees(Math.atan((Math.max(e.getBbWidth(), e.getBbHeight()) * 0.5 + MARGIN) / dist));
			double off = Math.toDegrees(Math.acos(Mth.clamp(to.dot(look) / to.length(), -1.0, 1.0))) - size;
			if (off < bestOff) {
				bestOff = off;
				aimed = e;
			}
			if (d < bestDist) {
				bestDist = d;
				near = e;
			}
		}
		return aimed != null ? aimed : any ? near : null;
	}

	/** Who the held key would send one to right now; shown to the sender. */
	public static LivingEntity aim(ServerPlayer owner, boolean any) {
		LivingEntity to = pick(owner, any);
		show(owner, to);
		return to;
	}

	/** Let go, or done. */
	public static void show(ServerPlayer owner, LivingEntity to) {
		To now = to == null ? null : new To(to.getId(), SentryLend.who(to).getString(), (float) to.getX(), (float) to.getY(0.5), (float) to.getZ());
		if (!java.util.Objects.equals(now, owner.getAttached(ModAttachments.IRON_MAN_SEND_TO))) {
			if (now == null) {
				owner.removeAttached(ModAttachments.IRON_MAN_SEND_TO);
			} else {
				owner.setAttached(ModAttachments.IRON_MAN_SEND_TO, now);
			}
		}
	}

	// ------------------------------------------------------------------ which suit

	/** Can this kind of suit be sent to somebody? */
	public static boolean kind(String suitId) {
		return suitId != null && EraOneMk7Moves.MODE_SENTRY_SUITS.contains(suitId) && !EraThree.HULKBUSTER.equals(suitId); // (twice their size)
	}

	/** v0.18.12: {@code suitId} stays where it is, and a line says why: a Hulkbuster is too big, the rest have no Sentry Mode. */
	static void refuse(ServerPlayer owner, String suitId, LivingEntity to) {
		boolean big = EraThree.HULKBUSTER.equals(suitId) || com.projecthero.mod.ironman.HulkbusterParts.SUIT_ID.equals(suitId);
		SentryLend.say(owner, ChatFormatting.RED, to == null || to instanceof ServerPlayer ? "wrong_suit" : big ? "pet_big" : "pet_no_sentry", EraThreeCall.name(suitId));
	}

	/** One of theirs standing here that can never be sent (a Hulkbuster), or null. */
	private static String unfit(ServerPlayer owner) {
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(owner.server).ownedBy(owner.getUUID())) {
			if (!kind(e.suitId()) && e.dimension() == owner.level().dimension()) {
				return e.suitId();
			}
		}
		return null;
	}

	/** The held key went off. True when a suit is on its way (or its land is being asked for); a line has said why otherwise. */
	public static boolean send(ServerPlayer owner, LivingEntity to) {
		if (!TonyStark.hasPower(owner)) {
			return false;
		}
		if (IronManArmor.wearingAnyIronMan(owner)) { // v0.18.11 (user): it only ever leaves you for somebody
			String worn = IronManArmor.wornSuitId(owner);
			if (worn != null && !kind(worn)) {
				refuse(owner, worn, to);
				return false;
			}
			if (to == null) {
				SentryLend.say(owner, ChatFormatting.RED, "aim", (int) RANGE);
				return false;
			}
		}
		if (to == null || !mine(owner, to) || to.distanceToSqr(owner) > RANGE * RANGE) {
			SentryLend.say(owner, ChatFormatting.RED, "nobody", (int) RANGE);
			return false;
		}
		if (SentryLend.sentTo(to) != null) {
			SentryLend.say(owner, ChatFormatting.RED, "has_one", SentryLend.who(to));
			return false;
		}
		if (!fits(to)) {
			SentryLend.say(owner, ChatFormatting.RED, to instanceof ServerPlayer ? "cant_wear" : "pet_small", SentryLend.who(to));
			return false;
		}
		if (IronManArmor.wearingAnyIronMan(owner)) {
			return sendWorn(owner, to);
		}
		Pending p = new Pending(to.getUUID());
		p.tried.addAll(stuck(owner, to));
		if (!next(owner, to, p)) {
			String big = unfit(owner);
			if (big != null) {
				refuse(owner, big, to);
			} else {
				SentryLend.say(owner, ChatFormatting.RED, "no_suit");
			}
			return false;
		}
		return true;
	}

	private static Set<UUID> stuck(ServerPlayer owner, LivingEntity to) {
		Stuck s = STUCK.get(owner.getUUID());
		return s == null || !s.to().equals(to.getUUID()) || s.until() < owner.level().getGameTime() ? Set.of() : s.suits();
	}

	/** {@code s} has no way out of where it stands (it is back there by now): the next closest one goes, however far they have walked since. */
	static void cantGo(IronManSentryEntity s, LivingEntity to) {
		ServerPlayer owner = s.ownerInWorld();
		if (owner == null || to == null) {
			return;
		}
		if (s.picked()) { // v0.18.12: this one was chosen in the menu: no other goes in its place
			SentryLend.say(owner, ChatFormatting.RED, "shut_in", SentryLend.name(s));
			return;
		}
		Set<UUID> tried = new HashSet<>(stuck(owner, to));
		tried.add(s.getUUID());
		STUCK.put(owner.getUUID(), new Stuck(to.getUUID(), tried, owner.level().getGameTime() + STUCK_TICKS));
		Pending p = new Pending(to.getUUID());
		p.tried.addAll(tried);
		if (!mine(owner, to) || SentryLend.sentTo(to) != null || !fits(to) || PENDING.containsKey(owner.getUUID()) || !next(owner, to, p)) {
			SentryLend.say(owner, ChatFormatting.RED, "cant_reach", SentryLend.who(to));
		}
	}

	/** v0.18.12: the pets of {@code owner}'s in range, for the menu's list. */
	public static java.util.List<LivingEntity> pets(ServerPlayer owner) {
		return java.util.List.copyOf(owner.serverLevel().getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(RANGE),
				x -> !(x instanceof ServerPlayer) && x.distanceToSqr(owner) <= RANGE * RANGE && mine(owner, x)));
	}

	/** v0.18.12 (user): the suit picked in the Armour menu, to whomever was picked there, for {@code cost} of its charge. */
	public static boolean sendPicked(ServerPlayer owner, IronManSentryEntity s, LivingEntity to, float cost) {
		if (SentryLend.sentTo(to) != null || !fits(to) || s.level() != to.level() || !s.makeReady()) {
			return false;
		}
		s.pickedFor(to, cost);
		tell(owner, s, to);
		return true;
	}

	public static boolean fits(LivingEntity to) {
		return to instanceof ServerPlayer mate ? SentryLend.fits(mate) : SentryPet.fits(to);
	}

	/** The suit they wear comes straight off them. */
	public static boolean sendWorn(ServerPlayer owner, LivingEntity to) {
		String suitId = IronManArmor.wornSuitId(owner);
		if (suitId == null || !IronManArmor.wearingFullSuit(owner, suitId)) {
			owner.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.ironman.sentry.need_full").withStyle(ChatFormatting.RED), true);
			return false;
		}
		if (!kind(suitId)) {
			refuse(owner, suitId, to);
			return false;
		}
		if (IronManSuitUpManager.inTransition(owner)) {
			return false;
		}
		if (IronManFlight.isFlying(owner) || owner.isPassenger() || owner.isFallFlying() || !owner.onGround() && !owner.isInWater()) {
			owner.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.ironman.sentry.land_first").withStyle(ChatFormatting.RED), true);
			return false;
		}
		if (IronManEnergy.energy(owner, suitId) <= 0f || IronManEnergy.integrity(owner, suitId) <= 0f) {
			SentryLend.say(owner, ChatFormatting.RED, "no_energy");
			return false;
		}
		IronManSentryEntity s = IronManSentryEntity.shed(owner, to);
		if (s == null) {
			return false;
		}
		tell(owner, s, to);
		return true;
	}

	/** The next closest suit there is (loaded, or known to stand in land that isn't). False with none left. */
	private static boolean next(ServerPlayer owner, LivingEntity to, Pending p) {
		Suit best = closest(owner, p.tried);
		if (best == null) {
			PENDING.remove(owner.getUUID());
			return false;
		}
		if (best.loaded() != null && best.loaded().awake()) {
			PENDING.remove(owner.getUUID());
			go(owner, best.loaded(), to);
			return true;
		}
		p.sentry = best.id();
		p.pos = best.pos();
		p.suitId = best.suitId();
		p.ticks = 0;
		p.since = net.minecraft.Util.getMillis();
		SentryLend.ticket(owner.serverLevel(), p.pos);
		PENDING.put(owner.getUUID(), p);
		SentryLend.say(owner, ChatFormatting.GOLD, "sent", EraThreeCall.name(p.suitId), SentryLend.who(to));
		return true;
	}

	/** Closest to its owner of the suits in Sentry Mode, whole and charged, that nobody has. */
	private static Suit closest(ServerPlayer owner, Set<UUID> tried) {
		java.util.List<Suit> all = new java.util.ArrayList<>();
		for (IronManSentryEntity s : owner.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class),
				e -> !e.isRemoved() && e.isOwner(owner) && e.canLend() && !tried.contains(e.getUUID()))) {
			all.add(new Suit(s, s.getUUID(), s.suitId(), s.blockPosition(), s.distanceTo(owner)));
		}
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(owner.server).ownedBy(owner.getUUID())) {
			if (kind(e.suitId()) && e.dimension() == owner.level().dimension() && !tried.contains(e.sentry()) && owner.serverLevel().getEntity(e.sentry()) == null) {
				all.add(new Suit(null, e.sentry(), e.suitId(), e.pos(), Math.sqrt(e.pos().distSqr(owner.blockPosition()))));
			}
		}
		return all.stream().min(Comparator.comparingDouble(Suit::distance)).orElse(null);
	}

	static boolean any(ServerPlayer owner) {
		return closest(owner, Set.of()) != null;
	}

	private static void go(ServerPlayer owner, IronManSentryEntity s, LivingEntity to) {
		if (to instanceof ServerPlayer mate) {
			s.lendTo(mate);
		} else {
			s.lendToPet(to);
		}
		tell(owner, s, to);
	}

	private static void tell(ServerPlayer owner, IronManSentryEntity s, LivingEntity to) {
		SentryLend.say(owner, ChatFormatting.GOLD, "sent", SentryLend.name(s), SentryLend.who(to));
		if (to instanceof ServerPlayer mate) {
			SentryLend.say(mate, ChatFormatting.GOLD, "coming", SentryLend.who(owner), SentryLend.name(s));
		}
	}

	/** Every server tick: suits whose land is still loading. */
	static void tick(MinecraftServer server) {
		for (UUID id : PENDING.isEmpty() ? java.util.List.<UUID>of() : java.util.List.copyOf(PENDING.keySet())) {
			ServerPlayer owner = server.getPlayerList().getPlayer(id);
			Pending p = PENDING.get(id);
			LivingEntity to = owner != null && owner.serverLevel().getEntity(p.to) instanceof LivingEntity e && mine(owner, e) ? e : null;
			if (to == null || SentryLend.sentTo(to) != null || !fits(to)) { // they left, or got one some other way: it stays where it stands
				PENDING.remove(id);
				continue;
			}
			ServerLevel level = owner.serverLevel();
			if (p.ticks++ % 40 == 0) {
				SentryLend.ticket(level, p.pos);
			}
			if (level.getEntity(p.sentry) instanceof IronManSentryEntity s && !s.isRemoved()) {
				if (!s.canLend() || !s.awake()) {
					// just loaded, it needs a few ticks to settle
				} else if (SuitFlight.landThere(level, s.position())) {
					PENDING.remove(id);
					go(owner, s, to);
					continue;
				}
			}
			if (p.ticks > LOAD_TICKS && net.minecraft.Util.getMillis() - p.since > LOAD_MS) { // broken, empty or gone: the next one
				p.tried.add(p.sentry);
				if (!next(owner, to, p)) {
					SentryLend.say(owner, ChatFormatting.RED, "no_suit");
				}
			}
		}
	}
}
