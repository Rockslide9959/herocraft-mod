package com.projecthero.mod.city.metro;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.city.CityDamageTracker;
import com.projecthero.mod.city.CityMapFeed;
import com.projecthero.mod.city.big.BigCities;
import com.projecthero.mod.city.big.CityPlan;
import com.projecthero.mod.city.big.MetroStations;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.11: the big City's metro really runs. Two trains on each line go back and forth by {@link MetroSchedule}, each on its own
 * track. There is only something of a train in the world while somebody is near enough to see it or rides it; the timetable goes on
 * by itself. No chunk is kept loaded for it.
 */
public final class Metro {
	private static final int SEEN = 112;
	private static final int DEEP = 26;
	/** Where the platform gates open: along the platform from its middle. */
	private static final int[] GATES = {-12, -11, -7, -6, -3, -2, 2, 3, 6, 7, 11, 12};
	/** Changing trains is free for this long after getting out where the lines cross. */
	private static final int CHANGE = 20 * 90;

	/** One train on its track. */
	static final class Track {
		final MetroStations.Line line;
		final int side;
		final MetroSchedule schedule;
		final long first;
		long delay;
		long now;
		boolean held;
		long heldUntil;
		int heldAt = -1;
		MetroTrainEntity entity;
		/** Which station's gates stand open, or -1. */
		int open = -1;

		Track(MetroStations.Line line, int side) {
			this.line = line;
			this.side = side;
			this.schedule = new MetroSchedule(line.stops());
			this.first = (side < 0 ? 0 : schedule.cycle() / 2) + line.index() * 97L;
		}

		double clock() {
			return Math.floorMod(now - delay + first, (long) schedule.cycle());
		}
	}

	private static final Map<ResourceKey<Level>, Map<Long, List<Track>>> RUNNING = new HashMap<>();
	private static final Map<UUID, Long> CHANGING = new HashMap<>();
	private static final Map<UUID, Long> REFUSED = new HashMap<>();

	private Metro() {
	}

	public static void initialize() {
		MetroContent.initialize();
		PayloadTypeRegistry.playC2S().register(MetroPayloads.Walk.TYPE, MetroPayloads.Walk.CODEC);
		PayloadTypeRegistry.playC2S().register(MetroPayloads.Buy.TYPE, MetroPayloads.Buy.CODEC);
		PayloadTypeRegistry.playS2C().register(MetroPayloads.Info.TYPE, MetroPayloads.Info.CODEC);
		PayloadTypeRegistry.playS2C().register(MetroPayloads.Machine.TYPE, MetroPayloads.Machine.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(MetroPayloads.Walk.TYPE, (p, c) -> {
			if (c.player().getVehicle() instanceof MetroTrainEntity t && t.getId() == p.train()) {
				t.walked(c.player(), p.a(), p.s(), p.pose());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(MetroPayloads.Buy.TYPE, (p, c) -> buy(c.player(), p.machine(), p.count()));
		ServerTickEvents.END_WORLD_TICK.register(Metro::tick);
		CityMapFeed.stations((level, plan) -> { // on the City Map; both lines share the way down at City Centre
			Map<BlockPos, CityMapFeed.Station> out = new LinkedHashMap<>();
			for (MetroStations.Station s : MetroStations.of(plan)) {
				if (s.hasEntrance()) {
					out.putIfAbsent(s.entrance(), new CityMapFeed.Station(s.entrance(), Component.literal(s.name())));
				}
			}
			return List.copyOf(out.values());
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> out(h.player));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> server.getPlayerList().getPlayers().forEach(Metro::out));
		ServerPlayConnectionEvents.JOIN.register((h, sender, server) -> server.execute(() -> rescue(h.player)));
	}

	private static void out(ServerPlayer p) {
		if (p.getVehicle() instanceof MetroTrainEntity t && t.track != null) {
			t.emptyOut(p);
		}
	}

	/** The game went down while this player was in a train: they come to on a platform, not in the tunnel. */
	private static void rescue(ServerPlayer p) {
		if (!p.getAttachedOrElse(MetroContent.RIDING, false)) {
			return;
		}
		p.removeAttached(MetroContent.RIDING);
		CityPlan plan = BigCities.at(p.serverLevel(), p.blockPosition());
		MetroStations.Station best = plan == null ? null : MetroStations.of(plan).stream().min(java.util.Comparator.comparingDouble(s -> s.platform().distSqr(p.blockPosition()))).orElse(null);
		if (best != null) {
			p.teleportTo(best.platform().getX() + 0.5, best.platform().getY(), best.platform().getZ() + 0.5);
		}
	}

	// ---------------------------------------------------------------- running

	private static List<Track> tracks(ServerLevel level, CityPlan p) {
		return RUNNING.computeIfAbsent(level.dimension(), k -> new HashMap<>()).computeIfAbsent(p.id(), k -> {
			List<Track> out = new ArrayList<>();
			for (MetroStations.Line l : MetroStations.lines(p)) {
				if (l.stops().length > 1) {
					out.add(new Track(l, -1));
					out.add(new Track(l, 1));
				}
			}
			return out;
		});
	}

	private static void tick(ServerLevel level) {
		Map<Long, CityPlan> near = new HashMap<>();
		for (ServerPlayer p : level.players()) {
			CityPlan c = BigCities.at(level, p.blockPosition());
			if (c != null) {
				near.put(c.id(), c);
			}
		}
		for (CityPlan c : near.values()) {
			tracks(level, c);
		}
		Map<Long, List<Track>> all = RUNNING.get(level.dimension());
		if (all == null) {
			return;
		}
		all.forEach((id, ts) -> {
			for (Track t : ts) {
				run(level, t, near.containsKey(id));
			}
		});
		if (level.getGameTime() % 20 == 0) {
			near.values().forEach(c -> inform(level, c));
		}
	}

	private static void run(ServerLevel level, Track t, boolean lively) {
		long time = level.getGameTime();
		if (t.now == 0) {
			t.now = time;
		}
		long passed = time - t.now;
		t.now = time;
		if (!lively && t.entity == null) {
			return;
		}
		MetroSchedule.At at = t.schedule.at(t.clock());
		boolean wait = t.heldUntil > time && at.docked() && at.stop() == t.heldAt && at.tick() > MetroSchedule.OPENING + 20 && at.left() > MetroSchedule.SHUT + 20;
		if (!wait && t.entity != null && t.entity.isVehicle() && !at.docked()) { // the land ahead isn't there yet
			int ahead = (int) Math.floor(at.along() + Math.signum(at.speed()) * (MetroTrainEntity.HALF_LENGTH + 20));
			BlockPos b = t.line.at(ahead, t.line.walk(), 2 * t.side);
			wait = !level.hasChunk(b.getX() >> 4, b.getZ() >> 4);
		}
		t.held = wait;
		if (wait) {
			t.delay += Math.max(1, passed);
			at = t.schedule.at(t.clock());
		}
		BlockPos mid = t.line.at((int) Math.floor(at.along()), t.line.walk(), 2 * t.side);
		boolean seen = seen(level, mid, SEEN);
		if (t.entity != null && t.entity.isRemoved()) {
			t.entity = null;
		}
		if (t.entity == null) {
			if (seen && level.isPositionEntityTicking(mid)) {
				MetroTrainEntity e = new MetroTrainEntity(MetroContent.TRAIN, level);
				t.entity = e;
				e.setUp(t);
				if (!level.addFreshEntity(e)) {
					t.entity = null;
				}
			}
		} else if (!seen && !t.entity.isVehicle()) {
			t.entity.discard();
			t.entity = null;
		} else if (!level.isPositionEntityTicking(t.entity.blockPosition())) {
			t.entity.serverRun();
		}
		int open = at.docked() && at.doors() > 0.4 || wait && at.docked() ? at.stop() : -1;
		if (open != t.open) {
			gates(level, t, t.open, false);
			gates(level, t, open, true);
			t.open = open;
		} else if (time % 40 == 0) { // land that has just come in may still have them the other way
			for (int i = 0; i < t.line.stops().length; i++) {
				gates(level, t, i, i == open);
			}
		}
	}

	private static boolean seen(ServerLevel level, BlockPos at, int far) {
		for (ServerPlayer p : level.players()) {
			if (Math.abs(p.getY() - at.getY()) < DEEP && Math.abs(p.getX() - at.getX()) < far && Math.abs(p.getZ() - at.getZ()) < far) {
				return true;
			}
		}
		return false;
	}

	private static void gates(ServerLevel level, Track t, int stop, boolean open) {
		if (stop < 0) {
			return;
		}
		int mid = t.line.stops()[stop];
		if (!level.hasChunk(t.line.at(mid, 0, 0).getX() >> 4, t.line.at(mid, 0, 0).getZ() >> 4)) {
			return;
		}
		CityDamageTracker.suppressed(() -> {
			for (int a : GATES) {
				BlockPos b = t.line.at(mid + a, t.line.walk(), 4 * t.side);
				if (level.hasChunk(b.getX() >> 4, b.getZ() >> 4)) {
					BlockState s = level.getBlockState(b);
					if (s.is(MetroContent.GATE) && s.getValue(MetroBlocks.Gate.OPEN) != open) {
						level.setBlock(b, s.setValue(MetroBlocks.Gate.OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
					}
				}
			}
		});
	}

	/** Keeps the train that stands (or stops next) at this platform there for a while longer: something is going on in it. */
	public static void hold(ServerLevel level, BlockPos platform, int ticks) {
		CityPlan p = BigCities.at(level, platform);
		if (p == null) {
			return;
		}
		for (Track t : tracks(level, p)) {
			int along = t.line.alongX() ? platform.getX() : platform.getZ();
			int across = (t.line.alongX() ? platform.getZ() : platform.getX()) - t.line.mid();
			for (int i = 0; i < t.line.stops().length; i++) {
				if (Math.abs(platform.getY() - t.line.walk()) < 3 && Math.abs(along - t.line.stops()[i]) <= 17 && Math.signum(across) == t.side) {
					t.heldAt = i;
					t.heldUntil = level.getGameTime() + ticks;
				}
			}
		}
	}

	// ---------------------------------------------------------------- what is said

	private static void inform(ServerLevel level, CityPlan p) {
		List<Track> ts = tracks(level, p);
		List<MetroStations.Line> lines = MetroStations.lines(p);
		List<List<String>> names = lines.stream().map(l -> l.stations().stream().map(MetroStations.Station::name).toList()).toList();
		for (ServerPlayer q : level.players()) {
			List<MetroPayloads.Stop> stops = new ArrayList<>();
			for (MetroStations.Line l : lines) {
				for (int i = 0; i < l.stops().length; i++) {
					BlockPos m = l.at(l.stops()[i], l.walk(), 0);
					if (m.distSqr(q.blockPosition()) > 72 * 72) {
						continue;
					}
					List<MetroPayloads.Call> calls = new ArrayList<>();
					for (Track t : ts) {
						if (t.line == l) {
							int next = t.schedule.after(t.clock(), i);
							calls.add(new MetroPayloads.Call(t.schedule.end(i, next), next, t.schedule.until(t.clock(), i), t.side, t.held));
						}
					}
					calls.sort(java.util.Comparator.comparingInt(MetroPayloads.Call::ticks));
					stops.add(new MetroPayloads.Stop(m, l.index(), i, calls));
				}
			}
			if (!stops.isEmpty()) {
				ServerPlayNetworking.send(q, new MetroPayloads.Info(names, stops));
			}
		}
	}

	private static Component name(String stop) {
		return Component.literal(stop).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD);
	}

	static void arrived(MetroTrainEntity t, MetroSchedule.At at) {
		if (at.tick() > 40) {
			return; // (it only just came into sight)
		}
		boolean change = t.track.line.stops().length / 2 == at.stop();
		for (Entity e : t.getPassengers()) {
			if (e instanceof ServerPlayer p) {
				p.displayClientMessage(Component.translatable(change ? "city.projecthero.metro.this_is_change" : "city.projecthero.metro.this_is", name(t.stopName(at.stop()))).withStyle(ChatFormatting.AQUA), true);
			}
		}
	}

	static void left(MetroTrainEntity t, MetroSchedule.At at) {
		t.level().playSound(null, t, MetroContent.CHIME, SoundSource.NEUTRAL, 1.2f, 1);
		for (Entity e : t.getPassengers()) {
			if (e instanceof ServerPlayer p) {
				p.displayClientMessage(Component.translatable("city.projecthero.metro.next", name(t.stopName(at.next()))).withStyle(ChatFormatting.AQUA), true);
			}
		}
	}

	static void boarded(MetroTrainEntity t, ServerPlayer p, MetroSchedule.At at) {
		p.displayClientMessage(Component.translatable("city.projecthero.metro.to", name(t.stopName(at.next()))).withStyle(ChatFormatting.AQUA), true);
	}

	static void alighted(ServerPlayer p, MetroSchedule.At at) {
		CityPlan c = BigCities.at(p.serverLevel(), p.blockPosition());
		if (c != null && at.stop() == c.n / 2) {
			CHANGING.put(p.getUUID(), p.level().getGameTime() + CHANGE);
		}
	}

	// ---------------------------------------------------------------- money

	private static int emeralds(ServerPlayer p) {
		return p.getInventory().countItem(Items.EMERALD);
	}

	private static void take(ServerPlayer p, net.minecraft.world.item.Item item, int n) {
		p.getInventory().clearOrCountMatchingItems(s -> s.is(item), n, p.inventoryMenu.getCraftSlots());
		p.containerMenu.broadcastChanges();
	}

	/** A ticket, or two emeralds on board. False if the player has neither. */
	static boolean pays(ServerPlayer p, int line, int stop) {
		long now = p.level().getGameTime();
		Long free = CHANGING.remove(p.getUUID());
		if (p.isCreative() || free != null && now <= free && free - now <= CHANGE) {
			return true;
		}
		if (p.getInventory().countItem(MetroContent.TICKET) > 0) {
			take(p, MetroContent.TICKET, 1);
			return true;
		}
		if (emeralds(p) >= 2) {
			take(p, Items.EMERALD, 2);
			p.sendSystemMessage(Component.translatable("city.projecthero.metro.paid_on_board").withStyle(ChatFormatting.GRAY));
			return true;
		}
		if (Math.abs(now - REFUSED.getOrDefault(p.getUUID(), -100L)) > 30) {
			REFUSED.put(p.getUUID(), now);
			p.displayClientMessage(Component.translatable("city.projecthero.metro.no_ticket").withStyle(ChatFormatting.RED), true);
		}
		return false;
	}

	/** What this many tickets cost. */
	public static int price(int tickets) {
		return tickets >= 5 ? tickets - tickets / 5 : tickets;
	}

	private static void buy(ServerPlayer p, BlockPos machine, int count) {
		if (count != 1 && count != 5 || !p.level().isLoaded(machine) || !p.level().getBlockState(machine).is(MetroContent.TICKET_MACHINE) || machine.distSqr(p.blockPosition()) > 64) {
			return;
		}
		int price = price(count);
		if (!p.isCreative()) {
			if (emeralds(p) < price) {
				p.displayClientMessage(Component.translatable("city.projecthero.metro.too_dear", price).withStyle(ChatFormatting.RED), true);
				return;
			}
			take(p, Items.EMERALD, price);
		}
		ItemStack s = new ItemStack(MetroContent.TICKET, count);
		if (!p.getInventory().add(s)) {
			p.drop(s, false);
		}
		p.level().playSound(null, machine, net.minecraft.sounds.SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.BLOCKS, 0.8f, 1.3f);
	}

	public static void clearSessionState() {
		RUNNING.clear();
		CHANGING.clear();
		REFUSED.clear();
	}
}
