package com.projecthero.mod.ironman.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.StarkPlatformRegistry;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.data.StarkSuitReturnQueue;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.HouseParty;
import com.projecthero.mod.ironman.suit.IronManPlatformReturn;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.EntityTypeTest;

/**
 * v0.18.11 (user: "make it so that you are able to send an armour in sentry mode back to the armour platform by right clicking the armour in
 * the suit selection menu"): a parked suit takes off, really flies to a Suit Platform of its owner's and racks itself. Its own old platform
 * comes first when it has room, then the nearest that fits; one that another suit is already flying to is taken.
 *
 * <p>The suit stays a real sentry until it is on the rack. Where it is going is on record ({@link StarkSentryRegistry}), so one that was in
 * the air when the server stopped is woken up afterwards and flies on.
 */
public final class SentrySendHome {
	/** Ticks a far suit has to turn up once its land is asked for. */
	private static final int LOCATE_TICKS = 120;
	/** Nearer than this its owner sees it go: no line needed. */
	private static final double IN_SIGHT = 48;

	/** A far suit whose land is being loaded before it can set off (ids and numbers only). */
	private record Wait(UUID owner, String suitId, BlockPos pos, long start) {
	}

	private static final Map<UUID, Wait> WAITS = new HashMap<>();
	private static final Map<UUID, String> SAID = new HashMap<>();

	private SentrySendHome() {
	}

	/** {@code ServerStateReset}, through {@link SentryLend}. */
	static void clearSessionState() {
		WAITS.clear();
		SAID.clear();
		MISSED.clear();
	}

	// ------------------------------------------------------------------ the order

	/** The menu's right-click on a suit in Sentry Mode. True when it goes (or its land is being loaded first); else a line has said why not. */
	public static boolean send(ServerPlayer p, String suitId) {
		if (!TonyStark.hasPower(p)) {
			return false;
		}
		ServerLevel level = p.serverLevel();
		IronManSentryEntity ready = null, other = null;
		for (IronManSentryEntity s : level.getEntities(EntityTypeTest.forClass(IronManSentryEntity.class),
				e -> e.isOwner(p) && !e.isRemoved() && e.pieceCount() > 0 && e.suitId().equals(suitId))) {
			if (s.phase() == IronManSentryEntity.PHASE_IDLE && !s.busy()) {
				ready = ready == null || s.tickCount < ready.tickCount ? s : ready; // (the one the card shows: the last one parked)
			} else {
				other = s;
			}
		}
		if (ready == null && other == null) {
			for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(p.getServer()).ownedBy(p.getUUID())) {
				if (e.suitId().equals(suitId) && e.dimension() == level.dimension() && level.getEntity(e.sentry()) == null) {
					if (e.dock().isPresent() || WAITS.containsKey(e.sentry())) {
						return no(p, "already", suitId);
					}
					if (EraThreeCall.onItsWay(p)) {
						return no(p, "coming", suitId);
					}
					if (dock(level, p.getUUID(), suitId, null, e.pos(), e.sentry()) == null) {
						return no(p, "no_platform", suitId);
					}
					SentryLend.ticket(level, e.pos());
					WAITS.put(e.sentry(), new Wait(p.getUUID(), suitId, e.pos(), level.getGameTime()));
					say(p, ChatFormatting.AQUA, "going", suitId);
					return true;
				}
			}
			return no(p, "lost", suitId);
		}
		if (ready == null && other.fall() != null) { // v0.18.11 (user): it lies there: the recovery drones
			if (!other.fall().rests() || HouseParty.running(p)) {
				return no(p, HouseParty.running(p) ? "after_party" : "already", suitId);
			}
			if (dock(level, p.getUUID(), suitId, other, other.blockPosition(), other.getUUID()) == null) {
				return no(p, "no_platform", suitId);
			}
			other.fall().bringHome(level, p);
			say(p, ChatFormatting.AQUA, "drones", suitId);
			return true;
		}
		if (ready == null) {
			return no(p, other.homebound() ? "already" : other.phase() == IronManSentryEntity.PHASE_LEND ? "lent"
					: other.phase() == IronManSentryEntity.PHASE_EJECT || other.phase() == IronManSentryEntity.PHASE_IDLE ? "not_ready" : "coming", suitId);
		}
		if (EraThreeCall.onItsWay(p, ready.getUUID())) {
			return no(p, "coming", suitId);
		}
		return go(p, ready);
	}

	private static boolean go(ServerPlayer p, IronManSentryEntity s) {
		String suitId = s.suitId();
		if (s.integrity() <= 0f || s.wrecked()) {
			return no(p, "wrecked", suitId);
		}
		if (!s.powered() && !s.canWake()) {
			return no(p, "no_charge", suitId);
		}
		BlockPos dock = dock((ServerLevel) s.level(), p.getUUID(), suitId, s, s.blockPosition(), s.getUUID());
		if (dock == null) {
			return no(p, "no_platform", suitId);
		}
		if (!s.flyHome(dock)) {
			return no(p, "no_sky", suitId);
		}
		if (s.distanceTo(p) > IN_SIGHT) {
			say(p, ChatFormatting.AQUA, "going", suitId);
		} else {
			SAID.put(p.getUUID(), "going");
		}
		return true;
	}

	// ------------------------------------------------------------------ where to

	/** Every platform something is already on its way to (but for {@code but}'s own). */
	private static Set<BlockPos> taken(ServerLevel level, UUID but) {
		Set<BlockPos> out = new HashSet<>(com.projecthero.mod.ironman.extremis.SuitSpots.get(level.getServer()).docks(level));
		out.addAll(com.projecthero.mod.ironman.extremis.EveryMark.docks());
		out.addAll(com.projecthero.mod.ironman.endosym.EndoSymSuit.docks(level));
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(level.getServer()).homebound()) {
			if (e.dimension() == level.dimension() && !e.sentry().equals(but)) {
				e.dock().ifPresent(out::add);
			}
		}
		return out;
	}

	/** A platform nobody owns only counts this near. */
	private static final double NOBODYS = 96;

	/**
	 * The platform a suit goes home to: the one it was called off, if that has room for all of it, else the nearest to {@code near} that has
	 * (one bound to its owner before an unclaimed one). {@code s} may be null (its land isn't loaded): then without its own old one.
	 */
	static BlockPos dock(ServerLevel level, UUID owner, String suitId, IronManSentryEntity s, BlockPos near, UUID sentry) {
		Set<BlockPos> taken = taken(level, sentry);
		StarkPlatformRegistry platforms = StarkPlatformRegistry.get(level);
		if (s != null) {
			for (int i = 0; i < 4; i++) {
				Optional<GlobalPos> own = IronManPlatformReturn.homeOf(s.stack(i));
				if (own.isPresent() && own.get().dimension() == level.dimension() && !taken.contains(own.get().pos())
						&& platforms.at(level, own.get().pos()).filter(e -> fits(level, e, owner, suitId)).isPresent()) {
					return own.get().pos();
				}
			}
		}
		for (IronManSentryEntity other : level.getEntities(EntityTypeTest.forClass(IronManSentryEntity.class), // v0.18.11: nor the one another of the party came off
				x -> x != s && !x.isRemoved() && owner != null && owner.equals(x.ownerId()) && (x.fallen() || x.duty() != null && x.duty().heavyDuty()))) {
			for (int i = 0; i < 4; i++) {
				IronManPlatformReturn.homeOf(other.stack(i)).filter(g -> g.dimension() == level.dimension()).ifPresent(g -> taken.add(g.pos()));
			}
		}
		StarkPlatformRegistry.Entry best = null;
		for (StarkPlatformRegistry.Entry e : platforms.docks(owner, level.dimension())) {
			if (e.owner().isEmpty() && e.blockPos().distSqr(near) > NOBODYS * NOBODYS) {
				continue; // it would stand on some stranger's rack at the other end of the world
			}
			if (!taken.contains(e.blockPos()) && fits(level, e, owner, suitId) && (best == null || e.ownedBy(owner) && !best.ownedBy(owner)
					|| e.ownedBy(owner) == best.ownedBy(owner) && e.blockPos().distSqr(near) < best.blockPos().distSqr(near))) {
				best = e;
			}
		}
		return best == null ? null : best.blockPos();
	}

	/** v0.18.12: {@link #dock} in the suit's own dimension, else a platform bound to its owner in another one; null = none anywhere. {@code s} may be null. */
	public static GlobalPos anyDock(ServerLevel first, UUID owner, String suitId, IronManSentryEntity s, BlockPos near, UUID sentry) {
		BlockPos here = dock(first, owner, suitId, s, near, sentry);
		if (here != null) {
			return GlobalPos.of(first.dimension(), here);
		}
		for (ServerLevel level : first.getServer().getAllLevels()) {
			BlockPos there = level == first ? null : dock(level, owner, suitId, null, near, sentry);
			if (there != null && StarkPlatformRegistry.get(level).at(level, there).filter(e -> e.ownedBy(owner)).isPresent()) {
				return GlobalPos.of(level.dimension(), there);
			}
		}
		return null;
	}

	/** The nearest platform to {@code near} with room, for a suit that is no sentry. */
	public static BlockPos dockFor(ServerLevel level, UUID owner, String suitId, BlockPos near) {
		return dock(level, owner, suitId, null, near, new UUID(0L, 0L));
	}

	/** A line of this class's in red: {@code message.projecthero.ironman.send_home.<key>}. */
	public static void tell(ServerPlayer p, String key, String suitId) {
		say(p, ChatFormatting.RED, key, suitId);
	}

	private static boolean fits(ServerLevel level, StarkPlatformRegistry.Entry e, UUID owner, String suitId) {
		if (e.owner().isPresent() && !e.ownedBy(owner) || StarkSuitReturnQueue.get(level).hasPendingFor(level, e.blockPos())) {
			return false;
		}
		return level.isLoaded(e.blockPos()) ? takes(level, e.blockPos(), owner, suitId) : e.pieceMask() == 0;
	}

	/** Can the (loaded) platform at {@code pos} take the whole suit right now? */
	public static boolean takes(ServerLevel level, BlockPos pos, UUID owner, String suitId) {
		return level.getBlockEntity(pos) instanceof IronManSuitPlatformBlockEntity be && !be.locked() && be.isEmptyPlatform()
				&& (be.owner().isEmpty() || be.owner().get().equals(owner)) && be.canAccept(suitId, 15);
	}

	// ------------------------------------------------------------------ tick

	private static final Map<UUID, Integer> MISSED = new HashMap<>();

	/** Every server tick: suits whose land is still loading, and now and then those that were in the air when the server stopped. */
	static void tick(MinecraftServer server) {
		if (!WAITS.isEmpty()) {
			for (UUID id : new ArrayList<>(WAITS.keySet())) {
				Wait w = WAITS.get(id);
				ServerPlayer p = server.getPlayerList().getPlayer(w.owner());
				if (p == null) {
					WAITS.remove(id); // (it stays where it stands)
				} else {
					tickWait(p, id, w);
				}
			}
		}
		if (server.getTickCount() % 100 == 0) {
			wakeHomebound(server);
		}
	}

	/** Public for the gametests (their mock players are not on the server's list). */
	public static void tickWaits(ServerPlayer p) {
		for (Map.Entry<UUID, Wait> e : List.copyOf(WAITS.entrySet())) {
			if (e.getValue().owner().equals(p.getUUID())) {
				tickWait(p, e.getKey(), e.getValue());
			}
		}
	}

	private static void tickWait(ServerPlayer p, UUID id, Wait w) {
		ServerLevel level = p.serverLevel();
		StarkSentryRegistry reg = StarkSentryRegistry.get(p.getServer());
		if (reg.get(id).filter(e -> e.dimension() == level.dimension()).isEmpty()) {
			WAITS.remove(id); // they went through a portal: it stays where it stands
			return;
		}
		long waited = level.getGameTime() - w.start();
		if (level.getEntity(id) instanceof IronManSentryEntity s && !s.isRemoved()) {
			WAITS.remove(id);
			if (s.phase() == IronManSentryEntity.PHASE_IDLE && !s.busy()) {
				go(p, s);
			} else {
				no(p, "not_ready", w.suitId());
			}
		} else if (waited >= LOCATE_TICKS) {
			WAITS.remove(id);
			if (level.areEntitiesLoaded(new ChunkPos(w.pos()).toLong())) {
				reg.remove(id); // its land is here and it isn't: a stale record
			}
			no(p, "lost", w.suitId());
		} else if (waited % 40 == 39) {
			SentryLend.ticket(level, w.pos());
		}
	}

	/** One that was on its way home when the server stopped lies in land nobody loads: it is woken up, and flies on. */
	public static void wakeHomebound(MinecraftServer server) {
		StarkSentryRegistry reg = StarkSentryRegistry.get(server);
		List<StarkSentryRegistry.Entry> all = reg.homebound();
		if (all.isEmpty()) {
			MISSED.clear();
			return;
		}
		for (StarkSentryRegistry.Entry e : all) {
			ServerLevel level = server.getLevel(e.dimension());
			if (level == null || level.getEntity(e.sentry()) != null) {
				MISSED.remove(e.sentry());
				continue;
			}
			SentryLend.ticket(level, e.pos());
			if (level.areEntitiesLoaded(new ChunkPos(e.pos()).toLong()) && MISSED.merge(e.sentry(), 1, Integer::sum) >= 4) {
				MISSED.remove(e.sentry());
				reg.undock(e.sentry()); // not there: its platform is free again (a call finds out the rest)
			}
		}
	}

	// ------------------------------------------------------------------ words

	private static boolean no(ServerPlayer p, String key, String suitId) {
		say(p, ChatFormatting.RED, key, suitId);
		return false;
	}

	public static void say(ServerPlayer p, ChatFormatting colour, String key, String suitId) {
		SAID.put(p.getUUID(), key);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.send_home." + key, EraThreeCall.name(suitId)).withStyle(colour), true);
	}

	/** Gametests: the last line's key a player was shown, cleared by reading it. */
	public static String takeLastSaid(ServerPlayer p) {
		return SAID.remove(p.getUUID());
	}

	/** Room to stand beside a platform that can't take it, or null. */
	static net.minecraft.world.phys.Vec3 beside(ServerLevel level, IronManSentryEntity s, BlockPos dock) {
		var dims = s.getDimensions(s.getPose());
		net.minecraft.world.phys.Vec3 best = null;
		double near = Double.MAX_VALUE;
		for (BlockPos b : BlockPos.betweenClosed(dock.offset(-4, -2, -4), dock.offset(4, 2, 4))) {
			if (Math.max(Math.abs(b.getX() - dock.getX()), Math.abs(b.getZ() - dock.getZ())) < 2) {
				continue;
			}
			net.minecraft.world.phys.Vec3 at = net.minecraft.world.phys.Vec3.atBottomCenterOf(b);
			double d = b.distSqr(dock);
			if (d < near && level.getBlockState(b.below()).isFaceSturdy(level, b.below(), net.minecraft.core.Direction.UP)
					&& level.getFluidState(b).isEmpty() && level.noCollision(s, dims.makeBoundingBox(at).deflate(0.01))) {
				near = d;
				best = at;
			}
		}
		return best;
	}

	/** For the tests: the stacks a rack holds. */
	public static List<ItemStack> racked(IronManSuitPlatformBlockEntity be) {
		return be.pieces();
	}
}
