package com.projecthero.mod.incursion.machines;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.incursion.entity.DoombotCaptainEntity;
import com.projecthero.mod.incursion.entity.HexEntity;
import com.projecthero.mod.incursion.latveria.LatveriaDefence;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "make doombots appear to fight the player when guarding the machine"): waves of Doombots at both machines, from the first seconds
 * to the last, bigger towards the end and with more players. Most hunt the players; every third goes for the machine and tears at it until somebody
 * hits it. With nobody to hunt they all do. Whoever holds up the other Earth is left alone (they are no victim for anything of Doom's).
 */
public final class Bots {
	public static final String TAG = "projecthero.machine_bot";
	/** So many alive on one side at most. */
	public static final int MOST = 12;
	public static final int FIRST = 200;
	private static final double AT_IT = 2.8;
	/** What one blow does to the machine ({@link Defence#BREAKS} break it), and how much of that counts in one second. */
	private static final int BLOW = 2, MOST_A_SECOND = 8;

	private static final List<Set<UUID>> ALIVE = List.of(new HashSet<>(), new HashSet<>());
	private static final int[] NEXT = new int[2], WAVE = new int[2], HARM = new int[2], SECOND = new int[2], SEEN = new int[2], TOLD = new int[2];

	private Bots() {
	}

	static void initialize() {
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e instanceof DoombotEntity && e.getTags().contains(TAG) && ALIVE.stream().noneMatch(s -> s.contains(e.getUUID()))) {
				LatveriaDefence.later(level, 1, e::discard); // from before a restart
			}
		});
	}

	static void clear() {
		ALIVE.forEach(Set::clear);
		for (int i = 0; i < 2; i++) {
			NEXT[i] = FIRST;
			WAVE[i] = HARM[i] = SECOND[i] = 0;
			SEEN[i] = TOLD[i] = -10000;
		}
	}

	static int alive(int side) {
		return ALIVE.get(side).size();
	}

	/** Somebody tore at that side's machine a moment ago. */
	static boolean at(int side) {
		return SEEN[side] > -10000 && SEEN[side]-- > 0;
	}

	/** What they did to it since the last tick. */
	static int harm(int side) {
		int h = HARM[side];
		HARM[side] = 0;
		return h;
	}

	/** How many come at once: {@code late} 0 at the start, 1 at the end. */
	public static int size(int players, float late) {
		return Math.min(MOST, 3 + Math.max(1, players) + Math.round(late * 4));
	}

	/** How many there may be at a time. */
	public static int most(int players, float late) {
		return Math.min(MOST, 5 + 2 * Math.max(1, players) + Math.round(late * 4));
	}

	/** Ticks from one wave to the next. */
	public static int pause(float late) {
		return Math.round(900 - 400 * late);
	}

	/** Every tick, for each side that is loaded. */
	static void tick(ServerLevel level, int side, Vec3 at, List<ServerPlayer> here, float late, boolean guard) {
		Set<UUID> all = ALIVE.get(side);
		if (level.getGameTime() % 20 == 0) {
			SECOND[side] = 0;
			all.removeIf(id -> !(level.getEntity(id) instanceof Entity e) || !e.isAlive());
			for (UUID id : List.copyOf(all)) { // left behind somewhere: back to the machine
				if (level.getEntity(id) instanceof DoombotEntity b && b.distanceToSqr(at) > 90 * 90 && here.stream().noneMatch(p -> p.distanceToSqr(b) < 48 * 48)) {
					Vec3 to = LatveriaDefence.beside(level, at, 18);
					HexEntity.open(level, HexEntity.DOOR, to, LatveriaDefence.yaw(to, at), 1.2f, 34, null);
					b.teleportTo(to.x, to.y + 0.5, to.z);
				}
			}
		}
		if (here.isEmpty()) {
			NEXT[side] = Math.max(NEXT[side], 60);
			if (guard && level.getGameTime() % 50 == 0 && !all.isEmpty() && level.getEntity(all.iterator().next()) instanceof DoombotEntity b) { // the Superior Spider-Man sees to them
				DoomFx.blast(level, b.position().add(0, 1, 0), 1);
				all.remove(b.getUUID());
				b.discard();
			}
			return;
		}
		if (--NEXT[side] > 0 && !(all.isEmpty() && WAVE[side] > 0 && NEXT[side] > 160)) {
			return;
		}
		if (NEXT[side] > 160) { // all of them are down: a breath, then the next
			NEXT[side] = 160;
			return;
		}
		int n = Math.min(size(here.size(), late), most(here.size(), late) - all.size());
		NEXT[side] = pause(late);
		if (n <= 0) {
			return;
		}
		int wave = WAVE[side]++;
		for (int i = 0; i < n; i++) {
			byte role = i == 0 && late > 0.4f ? DoombotEntity.SENTINEL : i == 1 && wave > 0 || i == 4 && late > 0.6f ? DoombotEntity.BRUISER : DoombotEntity.BLASTER;
			arrive(level, at, 17 + level.random.nextInt(9), role, i % 3 == 2);
		}
		boolean captain = wave % 4 == 3 && all.stream().noneMatch(id -> level.getEntity(id) instanceof DoombotCaptainEntity);
		if (captain) {
			Vec3 to = LatveriaDefence.beside(level, at, 16);
			HexEntity.open(level, HexEntity.DOOR, to, LatveriaDefence.yaw(to, at), 1.7f, 50, null);
			LatveriaDefence.later(level, HexEntity.OPENS + 4, () -> {
				if (Defence.running(level.getServer())) {
					track(DoombotCaptainEntity.spawn(level, to.add(0, 0.6, 0), here.size()), side, false);
				}
			});
		}
		for (ServerPlayer p : here) {
			Machines.say(p, side == 0 ? "bots_home" : "bots_there", ChatFormatting.RED);
			if (captain) {
				Machines.say(p, "captain", ChatFormatting.RED);
			}
			p.playNotifySound(SoundEvents.RAID_HORN.value(), net.minecraft.sounds.SoundSource.HOSTILE, 8, 1.3f);
		}
	}

	/** One steps out of a green portal about {@code away} blocks from {@code from}. {@code breaks}: it goes for the machine first. */
	public static void arrive(ServerLevel level, Vec3 from, double away, byte role, boolean breaks) {
		int side = level.dimension() == net.minecraft.world.level.Level.OVERWORLD ? 0 : 1;
		if (alive(side) >= MOST) {
			return;
		}
		Vec3 at = LatveriaDefence.beside(level, from, away);
		HexEntity.open(level, HexEntity.DOOR, at, LatveriaDefence.yaw(at, from), 1.2f, 44, null);
		LatveriaDefence.later(level, HexEntity.OPENS + level.random.nextInt(8), () -> {
			if (Defence.running(level.getServer()) && alive(side) < MOST) {
				track(DoombotEntity.spawn(level, at.add(0, 0.4, 0), role), side, breaks);
			}
		});
	}

	private static void track(DoombotEntity b, int side, boolean breaks) {
		if (b == null) {
			return;
		}
		ALIVE.get(side).add(b.getUUID());
		b.addTag(TAG);
		b.setPersistenceRequired();
		b.job = (level, bot, t) -> goes(level, bot, t, side, breaks);
	}

	/** At the machine, unless there is somebody to fight and it isn't its task, or somebody has just hit it. */
	private static boolean goes(ServerLevel level, DoombotEntity b, LivingEntity t, int side, boolean breaks) {
		if (t != null && (!breaks || b.getLastHurtByMob() instanceof net.minecraft.world.entity.player.Player && b.tickCount - b.getLastHurtByMobTimestamp() < 160)) {
			return false;
		}
		MachineState m = Machines.state(level.getServer());
		if (m.on(side) < 0 || m.beaten[side]) {
			return false;
		}
		Vec3 at = Vec3.atBottomCenterOf(m.at[m.on(side)]);
		double a = (b.getId() * 2.4) % (Math.PI * 2);
		DoombotEntity.steer(b, at.add(Math.cos(a) * 1.7, 0.5 + 0.2 * Math.sin(b.tickCount * 0.1), Math.sin(a) * 1.7), 0.34, at.add(0, 1, 0));
		if (b.distanceToSqr(at) < AT_IT * AT_IT) {
			SEEN[side] = 30;
			if ((b.tickCount + b.getId()) % 20 == 0) {
				b.swing(InteractionHand.MAIN_HAND);
				DoomFx.sound(level, at, SoundEvents.ANVIL_LAND, 0.7f, 0.7f + level.random.nextFloat() * 0.3f);
				DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, at.add(0, 1, 0), 10, 0.4, 0.25);
				int by = Math.min(BLOW, MOST_A_SECOND - SECOND[side]);
				SECOND[side] += by;
				HARM[side] += by;
				if (level.getServer().getTickCount() - TOLD[side] > 400) {
					TOLD[side] = level.getServer().getTickCount();
					Machines.tell(level.getServer(), side == 0 ? "hit_home" : "hit_there", ChatFormatting.RED);
				}
			}
		}
		return true;
	}

	/** All of them go. */
	static void away(MinecraftServer server) {
		for (int side = 0; side < 2; side++) {
			ServerLevel level = Machines.level(server, side);
			for (UUID id : new ArrayList<>(ALIVE.get(side))) {
				if (level != null && level.getEntity(id) instanceof Entity e) {
					DoomFx.poof(level, e.position());
					e.discard();
				}
			}
			ALIVE.get(side).clear();
		}
	}
}
