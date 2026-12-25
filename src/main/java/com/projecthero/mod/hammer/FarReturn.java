package com.projecthero.mod.hammer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.entity.MjolnirEntity;
import com.projecthero.mod.item.ModDataComponents;
import com.projecthero.mod.ironman.suit.flight.SoloFlight;
import com.projecthero.mod.ironman.suit.flight.SuitFlight;
import com.projecthero.mod.stormbreaker.StormbreakerEntity;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: a Mjolnir / Stormbreaker on its way home through land nobody is near. An entity can't tick there, so the weapon flies as
 * numbers only, along the same real, open way, and is an entity again as soon as it comes to where players are.
 *
 * <p>Nothing can be lost: the weapon's record is in {@link MjolnirRegistry} the whole time (place noted every second and when the server
 * stops), and a call rebuilds a weapon that is nowhere else. Nothing can be doubled: there is one of these per weapon id, and a weapon in
 * here is in no world and no inventory. When its owner is gone it is set down where it is.
 */
public final class FarReturn {
	private enum Phase {
		/** Waiting for the land where it lies. */
		LOAD,
		FLY,
		/** To be set down where it is. */
		REST
	}

	/** Keeps the land where one is set down ticking for a moment. */
	private static final TicketType<ChunkPos> SET_DOWN = TicketType.create("projecthero_weapon_set_down", Comparator.comparingLong(ChunkPos::toLong), 100);
	/** A player this near sees it as an entity. */
	private static final double SEEN = 90;
	/** Blocks a tick with nobody about, and near home. */
	private static final double FAST = 5.0, SLOW = 2.86;
	/** From further off than this it skips the open sky in between and comes in from this far. */
	private static final double LONG = 1200, SHORT = 1000;

	private static final Map<UUID, FarReturn> OUT = new LinkedHashMap<>();

	private final UUID id;
	private final ThorWeapon weapon;
	private final ItemStack stack;
	private final UUID owner;
	private final ServerLevel level;
	private Vec3 at;
	private SoloFlight flight;
	private double speed = 1.2;
	private InteractionHand thrownFrom;
	private boolean recalled = true;
	private Phase phase;
	private int ticks;

	private FarReturn(ServerPlayer owner, ThorWeapon weapon, ItemStack stack, ServerLevel level, Vec3 at, Phase phase) {
		this.id = stack.get(ModDataComponents.HAMMER_ID);
		this.weapon = weapon;
		this.stack = stack;
		this.owner = owner.getUUID();
		this.level = level;
		this.at = at;
		this.phase = phase;
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(FarReturn::tickAll);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> OUT.values().forEach(FarReturn::note));
	}

	/** They hold their level: cleared when the server has stopped. */
	public static void clearSessionState() {
		OUT.clear();
	}

	/** It sets off from {@code at}, wherever that is in the owner's dimension. The stack must carry its id. */
	static void start(ServerPlayer owner, ThorWeapon weapon, ItemStack stack, Vec3 at) {
		FarReturn f = new FarReturn(owner, weapon, stack, owner.serverLevel(), at, Phase.LOAD);
		OUT.put(f.id, f);
		f.note();
	}

	/** A flying entity comes to where entities don't tick: it goes on as one of these. The caller discards the entity. */
	public static void carryOn(ServerPlayer owner, ThorWeapon weapon, ItemStack stack, SoloFlight flight, double speed, boolean recalled,
			InteractionHand thrownFrom) {
		FarReturn f = new FarReturn(owner, weapon, stack.copy(), flight.level(), flight.pos(), Phase.FLY);
		f.flight = flight;
		f.speed = speed;
		f.recalled = recalled;
		f.thrownFrom = thrownFrom;
		OUT.put(f.id, f);
		f.note();
	}

	public static FarReturn of(UUID id) {
		return id == null ? null : OUT.get(id);
	}

	/** Takes it out of the air, to be sent somewhere else. */
	ItemStack take() {
		OUT.remove(id);
		return stack;
	}

	boolean isFor(ServerPlayer p) {
		return phase != Phase.REST && owner.equals(p.getUUID()) && level == p.level();
	}

	public boolean waiting() {
		return phase == Phase.LOAD ? ticks > 100 : phase == Phase.FLY && flight.waiting();
	}

	/** Set it down where it is. */
	public void rest() {
		phase = Phase.REST;
		ticks = 0;
	}

	public String report() {
		return phase + " " + ticks + " at " + at + " " + (flight == null ? "no flight yet" : flight.report());
	}

	public Vec3 pos() {
		return at;
	}

	ServerLevel level() {
		return level;
	}

	ItemStack stack() {
		return stack;
	}

	// ------------------------------------------------------------------ the tick

	private static void tickAll(MinecraftServer server) {
		if (OUT.isEmpty()) {
			return;
		}
		for (FarReturn f : new ArrayList<>(OUT.values())) {
			if (OUT.get(f.id) == f && f.tick(server)) {
				OUT.remove(f.id, f);
			}
		}
	}

	private void note() {
		MjolnirRegistry.get(level).noteFlying(stack, level, BlockPos.containing(at), phase == Phase.REST ? MjolnirStatus.RESTING : MjolnirStatus.RETURNING);
	}

	/** True when it is done in here. */
	private boolean tick(MinecraftServer server) {
		ticks++;
		if (MjolnirRegistry.get(level).isStale(stack)) {
			return true;
		}
		if (ticks % 20 == 0) {
			note();
		}
		ServerPlayer p = server.getPlayerList().getPlayer(owner);
		if (phase != Phase.REST && (p == null || !p.isAlive() || p.isSpectator() || p.level() != level)) {
			rest();
		}
		return switch (phase) {
			case LOAD -> load(p);
			case FLY -> fly(p);
			case REST -> setDown();
		};
	}

	private boolean load(ServerPlayer p) {
		if (SuitFlight.landThere(level, at) && ticks % 10 == 1) {
			flight = SoloFlight.from(level, p, at, List.of());
			if (flight != null) {
				phase = Phase.FLY;
				ticks = 0;
				return false;
			}
		}
		if (ticks > 100) { // no land yet, or no room to move where it lies: it can't come
			sign(p);
		}
		return false;
	}

	private boolean fly(ServerPlayer p) {
		flight.look(p, SoloFlight.inside(p));
		if (ticks % 8 == 1) {
			flight.askForLand(p);
		}
		double far = at.distanceTo(p.position());
		if (flight.waiting()) {
			speed = 1.2;
		} else {
			speed = Math.min(far > 160 ? FAST : Math.max(SLOW, speed - 0.3), speed + 0.14);
		}
		if (flight.direct()) {
			flight.straight(speed);
		} else {
			flight.follow(p, speed);
		}
		at = flight.pos();
		if (level.isPositionEntityTicking(BlockPos.containing(at)) && seen()) {
			Entity e = weapon == ThorWeapon.STORMBREAKER ? StormbreakerEntity.comingHome(level, p, stack, flight, speed, recalled, thrownFrom)
					: MjolnirEntity.comingHome(level, p, stack, flight, speed, recalled, thrownFrom);
			return level.addFreshEntity(e);
		}
		if (far > LONG && flight.outside() && !seen()) {
			Vec3 d = new Vec3(at.x - p.getX(), 0, at.z - p.getZ()).normalize().scale(SHORT);
			at = new Vec3(p.getX() + d.x, level.getMaxBuildHeight() + 3, p.getZ() + d.z);
			flight = SoloFlight.from(level, p, at, List.of());
			ticks = 0;
		}
		sign(p);
		return false;
	}

	private void sign(ServerPlayer p) {
		if (ticks % 4 == 0) {
			WeaponFlightPayload.show(p, weapon, at, waiting());
		}
	}

	private boolean seen() {
		for (ServerPlayer v : level.players()) {
			if (v.distanceToSqr(at) < SEEN * SEEN) {
				return true;
			}
		}
		return false;
	}

	/** Its land is brought in for a moment and it lies there as the ordinary resting weapon. */
	private boolean setDown() {
		ChunkPos c = new ChunkPos(BlockPos.containing(at));
		if (ticks % 20 == 1) {
			level.getChunkSource().addRegionTicket(SET_DOWN, c, 2, c);
		}
		if (level.isPositionEntityTicking(BlockPos.containing(at))) {
			Entity e = weapon == ThorWeapon.STORMBREAKER ? StormbreakerEntity.createResting(level, null, stack, at, Vec3.ZERO)
					: MjolnirEntity.createResting(level, null, stack, at, Vec3.ZERO);
			return level.addFreshEntity(e);
		}
		return ticks > 1200; // (never seen: then only its record is left, and a call brings it back)
	}
}
