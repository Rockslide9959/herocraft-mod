package com.projecthero.mod.space.mars.trials;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.quirk.fx.QuirkCamera;
import com.projecthero.mod.space.mars.api.TrialCast;
import com.projecthero.mod.space.mars.trials.place.TrialsPlan;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Trials of Ares: the kidnapping. <b>One clock for the whole group</b>, kept here on the server; every client just draws the
 * stage it is told. From the first tick everybody in it is a member of the team in {@link TrialsData}, so nothing that happens to a
 * player on the way (dying, flying off, changing dimension, logging out, the server stopping) can leave them behind: whoever is
 * offline wakes up in their cell when they come back.
 *
 * <pre>
 *   OMEN   the light dies, drums, eyes in the dark
 *   ATTACK 20 s of Martians with nets; you can fight, they keep coming, and nobody dies
 *   PULSE  the powers go out and everybody drops, then black
 *   LOAD   everybody is moved in the same tick, behind the black; it waits until every client has drawn the place (10 s at most)
 *   DRAG   through the tunnel to the cells (can be skipped together)
 *   WAKE   the eyes open in the cell
 * </pre>
 */
public final class Abduction {
	public enum Stage {
		OMEN(70), ATTACK(400), PULSE(46), LOAD(200), DRAG(230), WAKE(90);

		public final int length;

		Stage(int length) {
			this.length = length;
		}
	}

	/** Black for at least this long in {@link Stage#LOAD}. */
	private static final int MIN_LOAD = 24;
	private static final int MAX_CAPTORS = 18;

	final TrialTeam team;
	Stage stage;
	int ticks;
	final Set<UUID> ready = new HashSet<>();
	final Set<UUID> skips = new HashSet<>();
	private final List<Entity> captors = new ArrayList<>();
	private final Map<UUID, Integer> nextNet = new HashMap<>();

	Abduction(TrialTeam team, Stage from) {
		this.team = team;
		this.stage = from;
	}

	/** Is this player's power off and their body limp? */
	boolean outCold() {
		return stage.ordinal() >= Stage.PULSE.ordinal();
	}

	boolean moved() {
		return stage.ordinal() >= Stage.LOAD.ordinal();
	}

	void tick(MinecraftServer server) {
		List<ServerPlayer> online = team.online(server);
		if (online.isEmpty()) {
			finish(server);
			return;
		}
		if (ticks == 0) {
			enter(server, online);
			online = team.online(server); // a dimension change keeps the entity, but be sure
		}
		switch (stage) {
			case OMEN -> omen(online);
			case ATTACK -> attack(online);
			case PULSE -> pulse(online);
			default -> {
			}
		}
		for (ServerPlayer p : online) {
			hold(p);
		}
		ticks++;
		if (ticks % 20 == 0) {
			sync(online);
		}
		ServerLevel trials = TrialsWorld.level(server);
		if (trials != null && ticks % 40 == 1 && stage != Stage.OMEN) {
			TrialsWorld.keepLoaded(trials, team.slot, new Vec3(0, 0, 135), 5); // ready before anybody gets there
		}
		boolean over = ticks >= stage.length;
		if (stage == Stage.LOAD) {
			over = over || ticks >= MIN_LOAD && online.stream().allMatch(p -> ready.contains(p.getUUID()));
		} else if (stage == Stage.DRAG) {
			over = over || ticks > 10 && skips.size() >= needed(online);
		}
		if (over) {
			if (stage == Stage.WAKE) {
				finish(server);
				return;
			}
			stage = Stage.values()[stage.ordinal() + 1];
			ticks = 0;
		}
	}

	private static int needed(List<ServerPlayer> online) {
		return online.size();
	}

	private void sync(List<ServerPlayer> online) {
		for (ServerPlayer p : online) {
			syncTo(p, online);
		}
	}

	void syncTo(ServerPlayer p, List<ServerPlayer> online) {
		skips.removeIf(id -> online.stream().noneMatch(o -> o.getUUID().equals(id)));
		TrialsNet.send(p, new TrialsNet.Scene(stage.ordinal(), ticks, team.slot, online.stream().map(Entity::getUUID).toList(), skips.size(), needed(online)));
	}

	/** The first tick of a stage. */
	private void enter(MinecraftServer server, List<ServerPlayer> online) {
		switch (stage) {
			case OMEN -> {
				for (ServerPlayer p : online) {
					p.closeContainer();
					p.stopSleeping();
					sound(p, SoundEvents.CANDLE_EXTINGUISH, 1f, 0.5f);
					sound(p, SoundEvents.AMBIENT_CAVE.value(), 1f, 0.6f);
				}
			}
			case PULSE -> {
				for (ServerPlayer p : online) {
					p.closeContainer();
					p.stopUsingItem();
					com.projecthero.mod.space.mars.rover.Rovers.release(p);
					p.stopRiding(); // a rocket, a rover, a horse: it stays where it is
					p.ejectPassengers();
					com.projecthero.mod.squad.SquadKnockdown.clear(p);
					TrialsGuard.toBase(p); // they wake up as themselves
					p.serverLevel().sendParticles(ParticleTypes.SONIC_BOOM, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);
					sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.8f, 0.6f);
					sound(p, SoundEvents.BEACON_DEACTIVATE, 1f, 0.5f);
					QuirkCamera.shake(p, 4f, 20);
				}
			}
			case LOAD -> {
				leaveCaptors();
				for (ServerPlayer p : online) {
					TrialTeam.Member m = team.members.get(p.getUUID());
					Vec3 c = TrialsPlan.cell(m.cell);
					Trials.move(p, team.slot, c, TrialsPlan.cellYaw(m.cell));
					restoreBody(p);
					TrialsMilestones.taken(p);
				}
			}
			case DRAG -> online.forEach(p -> sound(p, SoundEvents.CHAIN_PLACE, 1f, 0.6f));
			case WAKE -> online.forEach(p -> sound(p, SoundEvents.CHAIN_FALL, 0.8f, 0.7f));
			default -> {
			}
		}
		sync(online);
	}

	static void restoreBody(ServerPlayer p) {
		p.setHealth(p.getMaxHealth());
		p.clearFire();
		p.setAirSupply(p.getMaxAirSupply());
		p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
		p.removeEffect(MobEffects.LEVITATION);
		p.setTicksFrozen(0);
		p.fallDistance = 0;
	}

	private static void sound(ServerPlayer p, net.minecraft.sounds.SoundEvent s, float volume, float pitch) {
		p.playNotifySound(s, SoundSource.HOSTILE, volume, pitch);
	}

	/** Drums: a low note block, twice. */
	static void drum(ServerPlayer p, float volume, float pitch) {
		sound(p, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), volume, pitch);
		sound(p, SoundEvents.WARDEN_HEARTBEAT, volume * 0.8f, pitch + 0.1f);
	}

	// ---------------------------------------------------------------- the stages

	private void omen(List<ServerPlayer> online) {
		if (ticks % 18 == 0 || ticks % 18 == 5) {
			online.forEach(p -> drum(p, 0.5f + ticks / 90f, 0.5f));
		}
		if (ticks == 40) {
			online.forEach(p -> p.displayClientMessage(Component.translatable("projecthero.trials.taken.omen").withStyle(net.minecraft.ChatFormatting.DARK_RED), true));
		}
	}

	private void attack(List<ServerPlayer> online) {
		int beat = ticks > 280 ? 9 : 13;
		if (ticks % beat == 0) {
			online.forEach(p -> drum(p, 1f, ticks % (beat * 2) == 0 ? 0.5f : 0.6f));
		}
		captors.removeIf(e -> e.isRemoved() || !e.isAlive());
		for (ServerPlayer p : online) {
			if (p.isPassenger() && ticks > 30) {
				com.projecthero.mod.space.mars.rover.Rovers.release(p);
				p.stopRiding();
			}
			if (ticks % 12 == 0) {
				int mine = 0;
				for (Entity e : captors) {
					if (e.level() == p.level() && e.distanceToSqr(p) < 40 * 40) {
						mine++;
					}
				}
				if (mine < 5 && captors.size() < MAX_CAPTORS) {
					captor(p);
				}
			}
			// the nets
			int at = nextNet.computeIfAbsent(p.getUUID(), k -> 50 + p.getRandom().nextInt(30));
			if (ticks >= at) {
				nextNet.put(p.getUUID(), ticks + 75 - ticks / 10 + p.getRandom().nextInt(25));
				net(p);
			}
			if (TrialsGuard.netted(p) && !p.onGround()) {
				Vec3 v = p.getDeltaMovement();
				p.setDeltaMovement(v.x * 0.6, Math.min(v.y, -0.45), v.z * 0.6);
				p.hurtMarked = true;
			}
		}
		for (Entity e : captors) {
			if (e instanceof Mob m && (m.getTarget() == null || !m.getTarget().isAlive() || ticks % 60 == 0)) {
				ServerPlayer near = null;
				for (ServerPlayer p : online) {
					if (p.level() == m.level() && (near == null || p.distanceToSqr(m) < near.distanceToSqr(m))) {
						near = p;
					}
				}
				m.setTarget(near);
			}
		}
	}

	private void net(ServerPlayer p) {
		Entity from = null;
		for (Entity e : captors) {
			if (e.level() == p.level() && e.distanceToSqr(p) < 30 * 30 && (from == null || p.getRandom().nextBoolean())) {
				from = e;
			}
		}
		ServerLevel level = p.serverLevel();
		if (from != null) {
			Vec3 a = from.getEyePosition(), b = p.position().add(0, 1, 0);
			for (int i = 1; i < 14; i++) {
				Vec3 q = a.lerp(b, i / 14.0).add(0, Math.sin(i / 14.0 * Math.PI) * 1.6, 0);
				level.sendParticles(ParticleTypes.WHITE_ASH, q.x, q.y, q.z, 5, 0.1, 0.1, 0.1, 0);
				level.sendParticles(ParticleTypes.CRIT, q.x, q.y, q.z, 1, 0.1, 0.1, 0.1, 0);
			}
			if (from instanceof Mob m) {
				m.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			}
		}
		TrialsGuard.net(p, 45 + ticks / 8);
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 45 + ticks / 8, 3, true, false, false));
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.HOSTILE, 1f, 0.6f);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHAIN_HIT, SoundSource.HOSTILE, 1f, 0.8f);
	}

	private void captor(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		RandomSource r = p.getRandom();
		Mob m = Trials.cast(TrialCast.Role.CAPTOR, level, r.nextInt(8));
		if (m == null) {
			return;
		}
		for (int tries = 0; tries < 14; tries++) {
			double a = r.nextDouble() * Math.PI * 2, d = 5 + r.nextDouble() * 9;
			BlockPos b = BlockPos.containing(p.getX() + Math.cos(a) * d, p.getY() + 2, p.getZ() + Math.sin(a) * d);
			for (int dy = 0; dy < 8; dy++) {
				BlockPos q = b.below(dy);
				if (level.isLoaded(q) && level.getBlockState(q.below()).isFaceSturdy(level, q.below(), net.minecraft.core.Direction.UP)) {
					m.moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, r.nextFloat() * 360, 0);
					if (level.noCollision(m)) {
						m.addTag(TrialsGuard.OURS);
						m.setPersistenceRequired();
						m.setTarget(p);
						TrialsGuard.adopt(m);
						level.addFreshEntity(m);
						level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, m.getX(), m.getY() + 1, m.getZ(), 8, 0.4, 0.8, 0.4, 0.01);
						captors.add(m);
						return;
					}
					break;
				}
			}
		}
		m.discard();
	}

	private void pulse(List<ServerPlayer> online) {
		if (ticks == 12) {
			online.forEach(p -> sound(p, SoundEvents.PLAYER_BIG_FALL, 1f, 0.6f));
		}
	}

	/** Held still once they're out, wherever they are. */
	private void hold(ServerPlayer p) {
		if (!outCold()) {
			return;
		}
		p.setSprinting(false);
		p.fallDistance = 0;
		if (stage == Stage.PULSE) {
			if (p.getAbilities().flying && !p.isCreative()) {
				p.getAbilities().flying = false;
				p.onUpdateAbilities();
			}
			p.stopFallFlying();
			return;
		}
		TrialTeam.Member m = team.members.get(p.getUUID());
		Vec3 c = TrialsPlan.world(team.slot, TrialsPlan.cell(m.cell).x, TrialsPlan.cell(m.cell).y, TrialsPlan.cell(m.cell).z);
		if (p.level().dimension() != TrialsPlan.TRIALS || p.position().distanceToSqr(c) > 4) {
			Trials.move(p, team.slot, TrialsPlan.cell(m.cell), TrialsPlan.cellYaw(m.cell));
		}
	}

	void leaveCaptors() {
		captors.forEach(Entity::discard);
		captors.clear();
	}

	private void finish(MinecraftServer server) {
		leaveCaptors();
		team.abduction = null;
		team.phase(TrialTeam.Phase.PRISON);
		for (ServerPlayer p : team.online(server)) {
			TrialsNet.send(p, new TrialsNet.Scene(-1, 0, team.slot, List.of(), 0, 0));
			Trials.place(p, team);
			Trials.greet(p, team);
		}
	}

	/** Test and film hook. */
	public Stage stage() {
		return stage;
	}
}
