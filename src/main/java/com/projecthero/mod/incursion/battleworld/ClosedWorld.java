package com.projecthero.mod.incursion.battleworld;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.ThroneWorld;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 The Incursion, part 4: the old world is <b>closed, not deleted</b>. Nothing is copied and nothing is written: while
 * {@link BattleworldState#closed}, no other dimension ticks ({@code ClosedWorldLevelMixin}), nobody can go there
 * ({@code ClosedWorldPlayerMixin}), and everybody who is online stands in Battleworld. Two rules, asked again and again and at every
 * login, do all the moving, so a crash of the game or a player who was away changes nothing:
 * <ul>
 * <li>closed, and a player is somewhere else: remember where ({@link #HOME}) and bring them to the camp;</li>
 * <li>open, and a player still has a {@link #HOME}: bring them back to it.</li>
 * </ul>
 */
public final class ClosedWorld {
	public static final ResourceKey<Level> BATTLEWORLD = ResourceKey.create(Registries.DIMENSION, ProjectHeroMod.id("battleworld"));

	/** Where somebody stood when the Earths met, and where they would have woken up. */
	public record Home(int epoch, ResourceKey<Level> dim, Vec3 pos, float yaw, Optional<ResourceKey<Level>> bedDim, Optional<BlockPos> bed, float bedYaw, boolean forced, boolean fresh) {
		static final Codec<Home> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("epoch").forGetter(Home::epoch), Level.RESOURCE_KEY_CODEC.fieldOf("dim").forGetter(Home::dim), Vec3.CODEC.fieldOf("pos").forGetter(Home::pos),
				Codec.FLOAT.fieldOf("yaw").forGetter(Home::yaw), Level.RESOURCE_KEY_CODEC.optionalFieldOf("bed_dim").forGetter(Home::bedDim), BlockPos.CODEC.optionalFieldOf("bed").forGetter(Home::bed),
				Codec.FLOAT.fieldOf("bed_yaw").forGetter(Home::bedYaw), Codec.BOOL.fieldOf("forced").forGetter(Home::forced), Codec.BOOL.fieldOf("fresh").forGetter(Home::fresh)).apply(i, Home::new));
	}

	public static final AttachmentType<Home> HOME = AttachmentRegistry.create(ProjectHeroMod.id("battleworld_home"), b -> b.persistent(Home.CODEC).copyOnDeath());
	private static final double PETS = 24;
	/** Our own moves, which the travel rule lets through. */
	private static int moving;

	private ClosedWorld() {
	}

	static void initialize() {
		// the field registers it
	}

	private static net.minecraft.world.level.GameRules rules;
	private static int rulesOf = -1;

	/** The server's own rules, but the fallen keep what they carry. Read anew every tick, so /gamerule works there too. */
	public static net.minecraft.world.level.GameRules rules(ServerLevel level, net.minecraft.world.level.GameRules own) {
		if (own.getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY) || !level.getServer().isSameThread()) {
			return own;
		}
		int now = level.getServer().getTickCount();
		if (rules == null || rulesOf != now) {
			rules = own.copy();
			rules.getRule(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY).set(true, null);
			rulesOf = now;
		}
		return rules;
	}

	static void clear() {
		moving = 0;
		rules = null;
		rulesOf = -1;
	}

	public static boolean closed(MinecraftServer server) {
		return server != null && server.overworld() != null && BattleworldState.get(server).closed;
	}

	/** Battleworld and the throne above it; everything else is shut. */
	public static boolean open(ResourceKey<Level> dim) {
		return dim == BATTLEWORLD || dim == ThroneWorld.DIMENSION;
	}

	/** Does nothing move in this level now? */
	public static boolean frozen(ServerLevel level) {
		return !open(level.dimension()) && closed(level.getServer());
	}

	/** {@code ServerPlayer.changeDimension}: may {@code p} go there? */
	public static boolean refuses(ServerPlayer p, ServerLevel to) {
		if (moving > 0 || to == null || to == p.level()) {
			return false;
		}
		boolean closed = closed(p.server);
		if (closed ? open(to.dimension()) && (to.dimension() == p.level().dimension() || to.dimension() == BATTLEWORLD) : to.dimension() != BATTLEWORLD) {
			return false;
		}
		p.displayClientMessage(Component.translatable(closed ? "message.projecthero.battleworld.closed" : "message.projecthero.battleworld.gone").withStyle(ChatFormatting.GREEN), true);
		return true;
	}

	/** {@code Entity.changeDimension}: the same for everything that isn't a player. */
	public static boolean refuses(Entity e, ServerLevel to) {
		return moving == 0 && to != null && e.level() instanceof ServerLevel from && from != to && open(from.dimension()) != open(to.dimension()) && closed(from.getServer());
	}

	/** Runs {@code r} with leave to cross. */
	static void moving(Runnable r) {
		moving++;
		try {
			r.run();
		} finally {
			moving--;
		}
	}

	static ServerLevel level(MinecraftServer server) {
		return server.getLevel(BATTLEWORLD);
	}

	// ================================================================ closing and opening

	/** The Earths have met. From here on everybody belongs to Battleworld; {@link #tick} brings them there. */
	static void close(MinecraftServer server) {
		BattleworldState st = BattleworldState.get(server);
		ServerLevel over = server.overworld();
		st.begin(over.random.nextInt(4), over.getDayTime());
		server.getPlayerList().saveAll();
		ProjectHeroMod.LOGGER.info("[ProjectHero] the old world is closed, Battleworld {} begins (land {})", st.epoch, st.faction);
	}

	/** Doom's world is over: the old one goes on where it stopped. */
	static void reopen(MinecraftServer server) {
		BattleworldState st = BattleworldState.get(server);
		if (!st.closed) {
			return;
		}
		st.closed = false;
		st.setDirty();
		server.overworld().setDayTime(st.dayTime);
		ProjectHeroMod.LOGGER.info("[ProjectHero] the old world is open again");
	}

	/** The two rules. Returns true if {@code p} was moved. */
	static boolean settle(ServerPlayer p, BattleworldState st) {
		if (!p.isAlive() || p.hasDisconnected() || Cinematics.playing(p)) {
			return false;
		}
		Home home = p.getAttached(HOME);
		if (st.closed) {
			if (open(p.level().dimension()) && home != null && home.epoch == st.epoch) {
				return false;
			}
			enter(p, st, home);
			return true;
		}
		if (home != null || p.level().dimension() == BATTLEWORLD) {
			leave(p, st, home);
			return true;
		}
		return false;
	}

	private static void enter(ServerPlayer p, BattleworldState st, Home old) {
		ServerLevel to = level(p.server);
		if (to == null) {
			return;
		}
		if (old == null || !open(p.level().dimension())) { // somebody who missed the way home between two Battleworlds keeps the first
			Home h = old != null ? new Home(st.epoch, old.dim, old.pos, old.yaw, old.bedDim, old.bed, old.bedYaw, old.forced, old.fresh)
					: new Home(st.epoch, p.level().dimension(), p.position(), p.getYRot(), p.getRespawnPosition() == null ? Optional.empty() : Optional.of(p.getRespawnDimension()), Optional.ofNullable(p.getRespawnPosition()), p.getRespawnAngle(), p.isRespawnForced(),
							p.getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.PLAY_TIME)) < 100);
			p.setAttached(HOME, h);
		} else {
			p.setAttached(HOME, new Home(st.epoch, old.dim, old.pos, old.yaw, old.bedDim, old.bed, old.bedYaw, old.forced, old.fresh));
		}
		st.away.add(p.getUUID());
		st.setDirty();
		p.setRespawnPosition(Level.OVERWORLD, null, 0, false, false);
		Vec3 at = Battleworld.wake(to, st, p);
		cross(p, to, at, 180);
		Battleworld.arrived(p, st);
	}

	private static void leave(ServerPlayer p, BattleworldState st, Home home) {
		Battleworld.leaves(p);
		ServerLevel to = home == null ? null : p.server.getLevel(home.dim);
		Vec3 at = home == null ? null : home.pos;
		if (to == null || home.fresh || home.dim == BATTLEWORLD) { // came to this server in Doom's time: the ordinary beginning
			to = p.server.overworld();
			BlockPos spawn = p.adjustSpawnLocation(to, to.getSharedSpawnPos());
			at = Vec3.atBottomCenterOf(spawn);
		}
		if (p.level() != to) {
			cross(p, to, at, home == null ? 0 : home.yaw);
		}
		if (home != null) {
			p.setRespawnPosition(home.bedDim.orElse(Level.OVERWORLD), home.bed.orElse(null), home.bedYaw, home.forced, false);
			p.removeAttached(HOME);
		}
		st.away.remove(p.getUUID());
		st.setDirty();
	}

	/** Takes {@code p} and the animals of theirs that are close along. */
	static void cross(ServerPlayer p, ServerLevel to, Vec3 at, float yaw) {
		p.stopRiding();
		p.ejectPassengers();
		p.stopSleeping();
		List<Entity> pets = p.level().getEntities(p, p.getBoundingBox().inflate(PETS), e -> e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID()) && e.isAlive());
		moving(() -> {
			p.teleportTo(to, at.x, at.y, at.z, yaw, 0);
			for (Entity e : pets) {
				e.stopRiding();
				e.ejectPassengers();
				e.changeDimension(new DimensionTransition(to, at.add(to.random.nextDouble() - 0.5, 0.1, to.random.nextDouble() - 0.5), Vec3.ZERO, e.getYRot(), e.getXRot(), DimensionTransition.DO_NOTHING));
			}
		});
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
	}

	/** {@code ServerPlayer.findRespawnPositionAndUseSpawnBlock}: where somebody wakes who fell in Battleworld without a bed there; null: as always. */
	public static DimensionTransition respawn(ServerPlayer p, DimensionTransition.PostDimensionTransition after) {
		if (!closed(p.server) || p.getRespawnDimension() == BATTLEWORLD && p.getRespawnPosition() != null) {
			return null;
		}
		ServerLevel to = level(p.server);
		return to == null ? null : new DimensionTransition(to, Battleworld.camp(to, BattleworldState.get(p.server), p), Vec3.ZERO, 180, 0, after);
	}
}
