package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.IntFunction;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.data.StarkPlatformRegistry;
import com.projecthero.mod.ironman.data.StarkSuitReturnQueue;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManPlatformReturn;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "it needs to be able to call in suits from suit platforms like the mark 11-13, then the suits should be able to fight with
 * ai"): the Mk XIV's order fills an incomplete squad with whole suits off the wearer's Suit Platforms, however far in the dimension. The land of
 * the platform is loaded first (short tickets); the pieces stay racked until the suit really lifts off. It then is a sentry like any other, that
 * remembers its platform and racks itself when its orders end ({@code IronManSentryEntity.fromDock}).
 */
public final class LegionCalls {
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	/** Ticks a platform's land has to turn up. */
	private static final int LOAD_TICKS = 240;
	/** A suit called off a platform goes home below this share of its charge / integrity. */
	public static final float LOW = 0.06f;
	public static final float WORN = 0.10f;
	/** One this worn stays on its rack. */
	private static final float FIT = 0.25f;

	/** A racked suit whose land is loading (ids and numbers only). */
	private record Call(String suitId, BlockPos pos, ResourceKey<Level> level, long since, EraThreeLegion.Command order) {
	}

	/** One line of the squad on its commander's HUD: 0 = on its way, 1 = with them, 2 = fighting, 3 = holding a spot. */
	public record Mate(String suitId, int state, int charge, int integrity) {
		static final StreamCodec<RegistryFriendlyByteBuf, Mate> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Mate::suitId, ByteBufCodecs.VAR_INT,
				Mate::state, ByteBufCodecs.VAR_INT, Mate::charge, ByteBufCodecs.VAR_INT, Mate::integrity, Mate::new);
	}

	/** What a tap of C does while its wearer looks up. */
	public enum Up { NONE, CALL, REGROUP, DISMISS }

	/** The squad, and what looking up and tapping C does next ({@code up}: an {@link Up}'s ordinal; {@code count}: to how many suits). */
	public record Roster(List<Mate> mates, int up, int count) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Roster> STREAM_CODEC = StreamCodec.composite(Mate.CODEC.apply(ByteBufCodecs.list(8)),
				Roster::mates, ByteBufCodecs.VAR_INT, Roster::up, ByteBufCodecs.VAR_INT, Roster::count, Roster::new);
	}

	private static final Map<UUID, List<Call>> CALLS = new HashMap<>();
	/** Racks whose suit could not leave just now, and until when they are not asked again (else C would say "call in" for ever). */
	private static final Map<UUID, Map<BlockPos, Long>> STUCK = new HashMap<>();
	private static final int STUCK_TICKS = 600;

	private LegionCalls() {
	}

	public static void clearSessionState() {
		CALLS.clear();
		STUCK.clear();
	}

	static void forget(UUID player) {
		CALLS.remove(player);
		STUCK.remove(player);
	}

	/** Suits still on their racks whose land is loading. */
	static int waiting(ServerPlayer p) {
		return CALLS.getOrDefault(p.getUUID(), List.of()).size() + com.projecthero.mod.ironman.storage.StorageCall.joining(p.getUUID());
	}

	/** The waiting ones get the new order too ({@code order}: by slot); with {@code null} they stay on their racks. */
	static void retask(ServerPlayer p, IntFunction<EraThreeLegion.Command> order) {
		List<Call> calls = CALLS.get(p.getUUID());
		if (calls == null) {
			return;
		}
		if (order == null) {
			CALLS.remove(p.getUUID());
			return;
		}
		calls.replaceAll(c -> new Call(c.suitId(), c.pos(), c.level(), c.since(), order.apply(c.order().slot())));
	}

	/** Lift off up to {@code room} racked suits: the most charge and integrity first, the nearer of two alike. How many are coming. */
	static int fill(ServerPlayer p, int room, IntFunction<EraThreeLegion.Command> order) {
		if (room <= 0) {
			return 0;
		}
		List<StarkPlatformRegistry.Entry> ready = ready(p);
		ServerLevel level = p.serverLevel();
		List<Call> calls = CALLS.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
		int n = 0;
		for (StarkPlatformRegistry.Entry e : ready) {
			if (n >= room) {
				break;
			}
			Call c = new Call(e.suitId(), e.blockPos().immutable(), level.dimension(), level.getGameTime(), order.apply(freeSlot(p, calls)));
			calls.add(c);
			ticket(level, c.pos());
			n++;
		}
		for (com.projecthero.mod.ironman.storage.StoredSuits.Note s : stored(p)) { // v0.18.11 (user): then out of chests
			if (n < room && com.projecthero.mod.ironman.storage.StorageCall.start(p, s, new Joins(order.apply(freeSlot(p, calls))))) {
				n++;
			}
		}
		tick(p); // (a platform nearby: at once)
		return n;
	}

	/** A suit out of a chest, for the squad. */
	private record Joins(EraThreeLegion.Command order) implements com.projecthero.mod.ironman.storage.StorageCall.Job {
		@Override
		public boolean wanted(ServerPlayer p, ServerLevel box) {
			return p.level() == box && EraThree.LEGION.equals(com.projecthero.mod.ironman.IronManArmor.wornSuitId(p));
		}

		@Override
		public boolean go(ServerPlayer p, IronManSentryEntity s) {
			s.setEnergy(Math.max(0f, s.reactorCharge() - IronManEnergy.capacity(s.suitId()) * EraThree.callCost(s.position().distanceTo(p.position()))));
			s.setCommand(order);
			s.joinSquad();
			return true;
		}

		@Override
		public boolean joins() {
			return true;
		}

		@Override
		public float cost(ServerPlayer p, BlockPos from) {
			return EraThree.callCost(Math.sqrt(from.distSqr(p.blockPosition()))) + LOW;
		}
	}

	/** Their whole suits in chests that could join now, the best charged first. */
	static List<com.projecthero.mod.ironman.storage.StoredSuits.Note> stored(ServerPlayer p) {
		return com.projecthero.mod.ironman.storage.StorageCall.here(p).stream().filter(n -> n.whole() && EraThreeLegion.mayJoin(n.suitId()) && n.integrity() >= FIT
				&& n.charge() >= EraThree.callCost(Math.sqrt(n.at().pos().distSqr(p.blockPosition()))) + LOW).sorted(Comparator.comparingDouble(n -> -n.charge())).toList();
	}

	/** v0.18.11 (user): their whole racked suits in this dimension with the charge to get to them. */
	public static List<StarkPlatformRegistry.Entry> whole(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		return StarkPlatformRegistry.get(level).platformsFor(p.getUUID(), level.dimension()).stream().filter(e -> e.pieceMask() == 15 && e.ownedBy(p.getUUID())
				&& !StarkSuitReturnQueue.get(level).hasPendingFor(level, e.blockPos()) && integrity(e) >= FIT && charge(e) >= cost(p, e) + LOW).toList();
	}

	/** Their racked suits that could join now, the best first. */
	static List<StarkPlatformRegistry.Entry> ready(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		List<Call> calls = CALLS.getOrDefault(p.getUUID(), List.of());
		Map<BlockPos, Long> stuck = STUCK.getOrDefault(p.getUUID(), Map.of());
		List<StarkPlatformRegistry.Entry> ready = new ArrayList<>();
		for (StarkPlatformRegistry.Entry e : StarkPlatformRegistry.get(level).platformsFor(p.getUUID(), level.dimension())) {
			if (e.pieceMask() == 15 && stuck.getOrDefault(e.blockPos(), 0L) <= level.getGameTime() && EraThreeLegion.mayJoin(e.suitId()) && calls.stream().noneMatch(c -> c.pos().equals(e.blockPos()))
					&& !StarkSuitReturnQueue.get(level).hasPendingFor(level, e.blockPos()) && integrity(e) >= FIT && charge(e) >= cost(p, e) + LOW) {
				ready.add(e);
			}
		}
		ready.sort(Comparator.comparingDouble((StarkPlatformRegistry.Entry e) -> -Math.round((charge(e) + integrity(e)) * 20))
				.thenComparingDouble(e -> e.blockPos().distSqr(p.blockPosition())));
		return ready;
	}

	private static float charge(StarkPlatformRegistry.Entry e) {
		return e.suitEnergy() / Math.max(1f, IronManEnergy.capacity(e.suitId()));
	}

	private static float integrity(StarkPlatformRegistry.Entry e) {
		return e.suitIntegrity() / Math.max(1f, IronManEnergy.maxIntegrity(e.suitId()));
	}

	private static float cost(ServerPlayer p, StarkPlatformRegistry.Entry e) {
		return EraThree.callCost(Math.sqrt(e.blockPos().distSqr(p.blockPosition())));
	}

	private static int freeSlot(ServerPlayer p, List<Call> calls) {
		for (int i = 0; i < EraThreeLegion.SQUAD; i++) {
			int slot = i;
			if (calls.stream().noneMatch(c -> c.order().slot() == slot)
					&& EraThreeLegion.commanded(p, p.getUUID()).stream().noneMatch(s -> s.command().slot() == slot)) {
				return i;
			}
		}
		return 0;
	}

	public static void ticket(ServerLevel level, BlockPos pos) {
		ChunkPos cp = new ChunkPos(pos);
		level.getChunkSource().addRegionTicket(MicroRepeaterCall.SENTRY_TICKET, cp, 2, cp);
		level.resetEmptyTime(); // (the game stops everything in a dimension with nobody in it after 15 seconds)
	}

	/** While the Legion is worn: lift off whichever suits' land has come. */
	static void tick(ServerPlayer p) {
		List<Call> calls = CALLS.get(p.getUUID());
		if (calls == null) {
			return;
		}
		ServerLevel level = p.serverLevel();
		calls.removeIf(c -> {
			if (c.level() != level.dimension()) {
				return true; // (they went through a portal: it never left its rack)
			}
			long waited = level.getGameTime() - c.since();
			if (level.isPositionEntityTicking(c.pos())) {
				if (!liftOff(p, level, c)) {
					stuck(p, level, c);
				}
				return true;
			}
			if (waited > LOAD_TICKS) {
				stuck(p, level, c);
				return true;
			}
			if (waited % 40 == 39) {
				ticket(level, c.pos());
			}
			return false;
		});
		if (calls.isEmpty()) {
			CALLS.remove(p.getUUID());
		}
	}

	private static void stuck(ServerPlayer p, ServerLevel level, Call c) {
		STUCK.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(c.pos(), level.getGameTime() + STUCK_TICKS);
		say(p, "rack_blocked", c.suitId());
	}

	private static void say(ServerPlayer p, String key, String suitId) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e3mk15." + key, EraThreeCall.name(suitId)).withStyle(ChatFormatting.GOLD), true);
	}

	/** The four pieces off the rack and into the air, in one tick: never both, never neither. */
	private static boolean liftOff(ServerPlayer p, ServerLevel level, Call c) {
		IronManSentryEntity s = offRack(p, level, c.pos(), c.suitId(), EraThree.callCost(Math.sqrt(c.pos().distSqr(p.blockPosition()))));
		if (s == null) {
			return false;
		}
		s.setCommand(c.order());
		s.joinSquad();
		return true;
	}

	/** {@code suitId} whole off {@code p}'s platform at {@code pos} (its land is there and ticking), {@code cost} of its charge spent. Null = it stays on it. */
	public static IronManSentryEntity offRack(ServerPlayer p, ServerLevel level, BlockPos pos, String suitId, float cost) {
		if (!(level.getBlockEntity(pos) instanceof IronManSuitPlatformBlockEntity be) || be.locked() || be.intaking() || !be.isFull()
				|| !suitId.equals(be.storedSuitId()) || be.owner().isPresent() && !be.owner().get().equals(p.getUUID())) {
			return null;
		}
		Vec3 at = Vec3.atBottomCenterOf(pos.above());
		if (!IronManSentryEntity.roomAt(level, at)) {
			return null;
		}
		float energy = be.suitEnergy(), integrity = be.suitIntegrity(), spent = IronManEnergy.capacity(suitId) * cost;
		if (energy < spent || integrity <= 0f) {
			return null;
		}
		if (be.owner().isEmpty()) {
			be.bindTo(p.getUUID());
		}
		List<ItemStack> pieces = new ArrayList<>();
		for (ArmorItem.Type type : TYPES) {
			ItemStack st = be.takePieceStack(suitId, type);
			IronManPlatformReturn.tagHome(st, level, pos);
			pieces.add(st);
		}
		return IronManSentryEntity.offPlatform(level, p, suitId, pieces, at, energy - spent, integrity, pos);
	}

	// ------------------------------------------------------------------ the HUD

	/** What the wearer sees of their squad, every half second and only when it changed. */
	static void roster(ServerPlayer p, List<IronManSentryEntity> led, Up up, int count) {
		List<Mate> mates = new ArrayList<>();
		for (IronManSentryEntity s : led) {
			mates.add(new Mate(s.suitId(), s.joiningSquad() ? 0 : s.fighting() ? 2 : s.command().kind() == EraThreeLegion.Kind.HOLD ? 3 : 1,
					percent(s.reactorCharge() / Math.max(1f, IronManEnergy.capacity(s.suitId()))),
					percent(s.integrity() / Math.max(1f, IronManEnergy.maxIntegrity(s.suitId())))));
		}
		for (Call c : CALLS.getOrDefault(p.getUUID(), List.of())) {
			mates.add(new Mate(c.suitId(), 0, 100, 100));
		}
		Roster now = mates.isEmpty() && up == Up.NONE ? null
				: new Roster(List.copyOf(mates.subList(0, Math.min(8, mates.size()))), up.ordinal(), count);
		if (!Objects.equals(p.getAttached(ModAttachments.LEGION_ROSTER), now)) {
			if (now == null) {
				p.removeAttached(ModAttachments.LEGION_ROSTER);
			} else {
				p.setAttached(ModAttachments.LEGION_ROSTER, now);
			}
		}
	}

	private static int percent(float f) {
		return Math.max(0, Math.min(100, Math.round(f * 100)));
	}
}
