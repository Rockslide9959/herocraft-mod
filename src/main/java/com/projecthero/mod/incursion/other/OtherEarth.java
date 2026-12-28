package com.projecthero.mod.incursion.other;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.incursion.IncursionConfig;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.battleworld.Battleworld;
import com.projecthero.mod.incursion.battleworld.ClosedWorld;
import com.projecthero.mod.incursion.entity.HexEntity;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceTravel;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11, The Incursion part 5: the other Earth. While it is on its way one can go there, through space or with the Latverian Shard: a City on an
 * island ({@link OtherPlan}), in the rain, with the laboratory of the Superior Spider-Man on its highest roof. Whoever finds him hears his answer,
 * which is thrown once per Incursion and is the same for everybody ({@code IncursionState.answer}): he helps, or he attacks and throws everybody
 * out. When the Incursion ends, everybody who is still there goes home, and his Earth is gone with everything on it.
 */
public final class OtherEarth {
	public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, ProjectHeroMod.id("other_earth"));
	/** Where each of them goes when they leave. */
	public static final AttachmentType<GlobalPos> BACK = AttachmentRegistry.create(ProjectHeroMod.id("other_earth_back"), b -> b.persistent(GlobalPos.CODEC).copyOnDeath());
	/** The roof glows for them: they are here, and he hasn't answered yet. */
	public static final AttachmentType<Boolean> GUIDED = AttachmentRegistry.create(ProjectHeroMod.id("other_earth_guided"),
			b -> b.initializer(() -> false).syncWith(net.minecraft.network.codec.ByteBufCodecs.BOOL, net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate.targetOnly()));
	/** His Earth as seen from space: its middle, and how big it is. */
	public static final Vec3 IN_SPACE = new Vec3(0, 1400, 0);
	public static final double RADIUS = 260;
	/** Who has just gone through one of the ways there or back (server tick). */
	private static final Map<UUID, Integer> CROSSED = new HashMap<>();
	/** Out of its sky again. */
	public static final double CEILING = 900;
	public static final int YES = 1, NO = 2;
	/** How long he stays down, and how long somebody he threw out can't come back. */
	public static final int DOWN = 24000, SHUT_OUT = 1200;
	private static final TicketType<ChunkPos> TICKET = TicketType.create("projecthero_other_earth", Comparator.comparingLong(ChunkPos::toLong), 400);

	private static UUID superior;
	/** Until when (server ticks) who can't come back. */
	private static final Map<UUID, Integer> OUT = new HashMap<>();
	/** On the lift since; who has just used it stands on it without being taken back. */
	private static final Map<UUID, Integer> LIFTS = new HashMap<>();
	private static final int TELL_AFTER = 50;
	/** When they were first seen here; they are told a moment later, once their screen is there. */
	private static final Map<UUID, Integer> TOLD = new HashMap<>();
	private static int alone;

	private OtherEarth() {
	}

	public static void initialize() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, ProjectHeroMod.id("other_earth"), OtherGenerator.CODEC);
		OtherItems.initialize();
		OtherScenes.initialize();
		SuperiorGear.initialize();
		commands();
		WebTrap.initialize();
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> !(e instanceof ServerPlayer p && source.is(DamageTypeTags.IS_FALL) && Boolean.TRUE.equals(p.getAttached(FALLING))));
		ResourceLocation first = ProjectHeroMod.id("other_earth_fall");
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(first, Event.DEFAULT_PHASE);
		ServerLivingEntityEvents.ALLOW_DEATH.register(first, (e, source, amount) -> !(e instanceof ServerPlayer p && here(p) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !Cinematics.playing(p) && thrown(p)));
		net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.register((level, p, pos, state, be) -> {
			if (level.isClientSide || !guarded(level, pos) || p.isCreative()) {
				return true;
			}
			p.displayClientMessage(Component.translatable("message.projecthero.other_earth.guarded").withStyle(ChatFormatting.RED), true);
			return false;
		});
	}

	public static void clearStatics() {
		superior = null;
		OUT.clear();
		LIFTS.clear();
		CROSSED.clear();
		TOLD.clear();
		alone = 0;
		SuperiorGear.clear();
		WebTrap.clear();
		OtherPlan.clear();
	}

	public static ServerLevel level(MinecraftServer server) {
		return server.getLevel(DIMENSION);
	}

	public static boolean here(ServerPlayer p) {
		return p.level().dimension() == DIMENSION;
	}

	/** There is another Earth to go to. */
	public static boolean open(MinecraftServer server) {
		return IncursionConfig.get().otherEarth && level(server) != null && IncursionState.get(server).phase == IncursionState.Phase.COUNTDOWN && !ClosedWorld.closed(server) && !Battleworld.crashing();
	}

	/** No Incursion, but the way over has been free since the first win: just a visit. */
	public static boolean visiting(MinecraftServer server) {
		IncursionState st = IncursionState.get(server);
		return IncursionConfig.get().otherEarth && level(server) != null && st.visits && st.phase == IncursionState.Phase.NONE && !ClosedWorld.closed(server) && !Battleworld.crashing();
	}

	public static OtherPlan plan(MinecraftServer server) {
		return OtherPlan.of(IncursionState.get(server).started);
	}

	/** The laboratory, the deck and the square stay as they are. */
	public static boolean guarded(Level level, BlockPos pos) {
		return level.dimension() == DIMENSION && OtherPlan.of(OtherPlan.numberAt(pos.getX())).guarded(pos);
	}

	/** {@code Level.setBlock}. */
	public static boolean denies(Level level, BlockPos pos, BlockState to) {
		return !level.isClientSide && level.dimension() == DIMENSION && level.getServer().isSameThread() && guarded(level, pos) && level.getBlockState(pos).getBlock() != to.getBlock();
	}

	// ================================================================ there and back

	/** With the shard: a red gate to his Earth, or from there back. False: not from here, or not now. */
	public static boolean openWay(ServerPlayer p) {
		MinecraftServer server = p.server;
		boolean back = here(p);
		if (Cinematics.playing(p) || !back && (!open(server) && !(visiting(server) && p.isShiftKeyDown()) || com.projecthero.mod.server.HeroBorders.borderless(p.level().dimension()) || shutOut(p))) {
			return false;
		}
		ServerLevel from = p.serverLevel();
		Vec3 at = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(3)), ground = new Vec3(at.x, com.projecthero.mod.doctordoom.entity.DoombotEntity.groundAt(from, at.x, at.z, p.getY()), at.z);
		if (Math.abs(ground.y - p.getY()) > 3) {
			ground = new Vec3(at.x, p.getY(), at.z);
		}
		HexEntity gate = HexEntity.open(from, HexEntity.GATE, ground, p.getYRot(), 1.6f, 400, p);
		if (gate == null) {
			return false;
		}
		if (!back) {
			hold(level(server), plan(server).square);
		}
		gate.into(e -> {
			if (e instanceof ServerPlayer who) {
				who.stopRiding();
				if (here(who)) {
					home(who);
				} else if ((open(who.server) || visiting(who.server)) && !shutOut(who)) {
					arrive(who);
				}
				DoomFx.sound(who.serverLevel(), who.position(), SoundEvents.PORTAL_TRAVEL, 0.3f, 1.4f);
			}
		});
		return true;
	}

	private static boolean shutOut(ServerPlayer p) {
		int left = OUT.getOrDefault(p.getUUID(), 0) - p.server.getTickCount();
		if (left > 0) {
			p.displayClientMessage(Component.translatable("message.projecthero.other_earth.shut_out", (left + 19) / 20).withStyle(ChatFormatting.RED), true);
		}
		return left > 0;
	}

	private static void hold(ServerLevel level, BlockPos at) {
		ChunkPos c = new ChunkPos(at);
		level.getChunkSource().addRegionTicket(TICKET, c, 5, c);
	}

	/** They step through a way a machine may be carried through. */
	public static void crosses(ServerPlayer p) {
		CROSSED.put(p.getUUID(), p.server.getTickCount());
	}

	public static boolean crossing(ServerPlayer p) {
		return p.server.getTickCount() - CROSSED.getOrDefault(p.getUUID(), -100) < 5;
	}

	/** Remembers where they were before they went over. */
	public static void leaves(ServerPlayer p) {
		crosses(p);
		p.setAttached(BACK, GlobalPos.of(p.level().dimension(), p.blockPosition()));
	}

	/** He comes to {@code at}, as friend or enemy, wherever he was. Null: he is down, or nobody is near enough to see it. */
	public static SuperiorEntity comes(ServerLevel level, Vec3 at, int fighters) {
		IncursionState st = IncursionState.get(level.getServer());
		if (st.answer == 0 || st.superiorDown > 0 || !level.isPositionEntityTicking(BlockPos.containing(at))) {
			return null;
		}
		boolean ally = st.answer == YES;
		SuperiorEntity s = superior(level);
		if (s != null && s.mood() == SuperiorEntity.DOWNED) {
			return s;
		}
		double a = level.random.nextDouble() * Math.PI * 2;
		Vec3 by = at.add(Math.cos(a) * 7, 1, Math.sin(a) * 7);
		by = SuperiorEntity.floor(level, by);
		if (s != null && s.hostile() != ally) {
			s.teleportTo(by.x, by.y, by.z);
		} else {
			if (s != null) {
				s.discard();
			}
			s = SuperiorEntity.spawn(level, by, 0, Math.max(1, fighters), ally ? SuperiorEntity.ALLY : SuperiorEntity.FOE);
			if (s != null && !ally && st.superiorLeft > 0) {
				s.setHealth(Math.max(1, s.getMaxHealth() * Math.min(1, st.superiorLeft)));
			}
			superior = s == null ? null : s.getUUID();
		}
		DoomFx.sound(level, by, SoundEvents.COBWEB_PLACE, 1.4f, 1.4f);
		return s;
	}

	/** On the square in the middle of his City. */
	public static void arrive(ServerPlayer p) {
		ServerLevel level = level(p.server);
		BlockPos s = plan(p.server).square;
		Vec3 to = plan(p.server).onRoof(0, 0, 0).subtract(s.getCenter()); // they look at the light over the houses
		leaves(p);
		p.teleportTo(level, s.getX() + 0.5 + level.random.nextInt(5) - 2, s.getY(), s.getZ() + 0.5 + level.random.nextInt(5) - 2, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), -14);
		p.resetFallDistance();
	}

	/** To where they came from, or to the spawn. */
	public static void home(ServerPlayer p) {
		crosses(p);
		GlobalPos was = p.getAttached(BACK);
		ServerLevel to = was == null || was.dimension() == DIMENSION || com.projecthero.mod.server.DimensionLocks.blocks(p.server, p, was.dimension()) ? null : p.server.getLevel(was.dimension());
		if (to == null || to.dimension() == SpaceDimensions.SPACE || ClosedWorld.closed(p.server) != (to.dimension() == ClosedWorld.BATTLEWORLD)) {
			to = p.server.overworld();
			BlockPos s = to.getSharedSpawnPos();
			to.getChunk(s);
			was = GlobalPos.of(to.dimension(), to.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, s));
		}
		p.stopRiding();
		p.teleportTo(to, was.pos().getX() + 0.5, was.pos().getY(), was.pos().getZ() + 0.5, p.getYRot(), 0);
		p.resetFallDistance();
	}

	/** Fell out of one sky into the other: the landing doesn't hurt. Saved, because one can log out on the way down. */
	public static final AttachmentType<Boolean> FALLING = AttachmentRegistry.create(ProjectHeroMod.id("other_earth_falling"), b -> b.persistent(com.mojang.serialization.Codec.BOOL));
	/** How high over the ground they come out when they climbed over: under the thin air. */
	private static final double OUT_OF_SKY = 1500;

	/**
	 * While space is closed (user: "you only go to the other planet"): past the top of our sky one falls out of the other one, and the other way
	 * round. True: they were moved, or are about to be.
	 */
	public static boolean over(ServerPlayer p, Vec3 pos, Vec3 vel, long now, boolean cooling) {
		if (Boolean.TRUE.equals(p.getAttached(FALLING))) {
			p.resetFallDistance();
			if (p.onGround() || p.isInWater() || p.getAbilities().flying && !com.projecthero.mod.incursion.hold.Holding.falls(p) && !com.projecthero.mod.incursion.hold.Holding.holds(p)) {
				p.removeAttached(FALLING);
			}
		}
		boolean there = here(p);
		if (p.isSpectator() || !there && p.level().dimension() != Level.OVERWORLD || pos.y < top(there) || !com.projecthero.mod.incursion.ClosedSpace.closed(p.server) || !open(p.server)) {
			return false;
		}
		if (cooling) {
			return true;
		}
		if (there) {
			Vec3 to = under(p);
			crosses(p);
			SpaceTravel.seamless(p, p.server.overworld(), new Vec3(to.x, OUT_OF_SKY, to.z), down(vel), now);
			p.removeAttached(BACK);
		} else {
			if (shutOut(p)) {
				return false;
			}
			crosses(p);
			p.setAttached(BACK, GlobalPos.of(Level.OVERWORLD, p.serverLevel().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, p.blockPosition())));
			BlockPos s = plan(p.server).square;
			SpaceTravel.seamless(p, level(p.server), new Vec3(s.getX() + 0.5 + p.getRandom().nextInt(41) - 20, CEILING - 40, s.getZ() + 0.5 + p.getRandom().nextInt(41) - 20), down(vel), now);
		}
		if (here(p) != there) {
			p.setAttached(FALLING, true);
		}
		return true;
	}

	/** Where the sky ends, on the other Earth and on ours (a little under where space is capped). */
	public static double top(boolean there) {
		return there ? CEILING : com.projecthero.mod.server.DimensionLocks.spaceCap(Level.OVERWORLD) - 4;
	}

	private static Vec3 down(Vec3 vel) {
		return new Vec3(0, -Math.min(2, Math.max(0.6, vel.length())), 0);
	}

	/** Over which place at home they come out: where they left, else where they once left for space, else the spawn. */
	static Vec3 under(ServerPlayer p) {
		GlobalPos was = p.getAttached(BACK);
		if (was != null && was.dimension() == Level.OVERWORLD) {
			return Vec3.atBottomCenterOf(was.pos());
		}
		SpaceTravel.Entry e = p.getAttached(SpaceTravel.ENTRY);
		return e != null ? new Vec3(e.x(), 0, e.z()) : Vec3.atBottomCenterOf(p.server.overworld().getSharedSpawnPos());
	}

	/** Through space: into its air, or out of its sky. True: they were moved. */
	public static boolean travel(ServerPlayer p, Vec3 pos, Vec3 vel, long now, boolean cooling) {
		if (p.level().dimension() == DIMENSION) {
			if (!cooling && pos.y > CEILING) {
				OtherPlan plan = OtherPlan.of(OtherPlan.numberAt(pos.x));
				Vec3 out = new Vec3((pos.x - plan.middleX()) / OtherPlan.EDGE * 0.6, 1, pos.z / OtherPlan.EDGE * 0.6).normalize();
				SpaceTravel.seamless(p, p.server.getLevel(SpaceDimensions.SPACE), IN_SPACE.add(out.scale(RADIUS + 40)), out.scale(Math.max(0.6, vel.length())), now);
			}
			return true; // nothing else of space goes for it
		}
		if (p.level().dimension() != SpaceDimensions.SPACE || cooling || pos.distanceToSqr(IN_SPACE) > (RADIUS + 12) * (RADIUS + 12) || !open(p.server)) {
			return false;
		}
		if (shutOut(p)) {
			p.setDeltaMovement(pos.subtract(IN_SPACE).normalize().scale(1.4));
			p.hurtMarked = true;
			return true;
		}
		OtherPlan plan = plan(p.server);
		Vec3 off = pos.subtract(IN_SPACE).scale(1 / RADIUS);
		p.removeAttached(BACK); // from space one goes home to the spawn, or flies
		SpaceTravel.seamless(p, level(p.server), new Vec3(plan.square.getX() + off.x * 60, CEILING - 40, plan.square.getZ() + off.z * 60), new Vec3(0, -Math.min(2, Math.max(0.6, vel.length())), 0), now);
		p.setAttached(FALLING, true);
		return true;
	}

	/** He would have killed them: they are thrown out instead, with all they have, and must wait a minute. */
	public static boolean thrown(ServerPlayer p) {
		if (!(superior(level(p.server)) instanceof SuperiorEntity s) || !s.hostile() || s.distanceToSqr(p) > 96 * 96) {
			return false;
		}
		WebTrap.free(p);
		com.projecthero.mod.incursion.machines.Machines.fell(p);
		p.stopRiding();
		p.setHealth(Math.min(6, p.getMaxHealth()));
		p.clearFire();
		p.removeEffect(MobEffects.POISON);
		p.removeEffect(MobEffects.WITHER);
		OUT.put(p.getUUID(), p.server.getTickCount() + SHUT_OUT);
		s.say("out");
		home(p);
		title(p, Component.translatable("title.projecthero.other_earth.out").withStyle(ChatFormatting.RED), Component.translatable("title.projecthero.other_earth.out.sub"));
		return true;
	}

	/** What somebody is told who arrives: under an empty title, and in the chat. Only where to go. */
	public static final String[] ARRIVAL = { "title.projecthero.other_earth.sub", "message.projecthero.other_earth.look" };

	private static void title(ServerPlayer p, Component title, Component sub) {
		p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
		p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
		p.connection.send(new ClientboundSetTitleTextPacket(title));
	}

	// ================================================================ every tick

	public static SuperiorEntity superior(ServerLevel level) {
		return level != null && superior != null && level.getEntity(superior) instanceof SuperiorEntity s && s.isAlive() ? s : null;
	}

	public static void serverTick(MinecraftServer server) {
		SuperiorGear.tick(server);
		WebTrap.tick(server);
		ServerLevel level = level(server);
		if (level == null || Battleworld.crashing() || ClosedWorld.closed(server)) {
			return;
		}
		IncursionState st = IncursionState.get(server);
		boolean visit = visiting(server), open = open(server) || visit;
		if (open && st.superiorDown > 0 && server.tickRateManager().runsNormally() && !server.getPlayerList().getPlayers().isEmpty()) {
			if (--st.superiorDown == 0) {
				st.superiorLeft = 0;
			}
			if (st.superiorDown % 100 == 0) {
				st.setDirty();
			}
		}
		if (level.players().isEmpty()) {
			if (superior != null && ++alone > 100) {
				gone(level);
			}
			return;
		}
		alone = 0;
		for (ServerPlayer p : List.copyOf(level.players())) {
			if (!p.isAlive() || Cinematics.playing(p)) {
				continue;
			}
			if (!open || OtherPlan.numberAt(p.getX()) != st.started) {
				if (!p.isCreative() || open) {
					home(p);
				}
				continue;
			}
			edge(p, plan(server));
			lift(p, plan(server));
			boolean guide = guides(server);
			if (p.getAttachedOrElse(GUIDED, false) != guide) {
				p.setAttached(GUIDED, guide);
			}
			int since = guide ? TOLD.computeIfAbsent(p.getUUID(), id -> server.getTickCount()) : -1; // -1: told already
			if (since >= 0 && server.getTickCount() - since >= TELL_AFTER) {
				TOLD.put(p.getUUID(), -1);
				title(p, Component.empty(), Component.translatable(ARRIVAL[0]).withStyle(ChatFormatting.RED));
				p.sendSystemMessage(Component.translatable(ARRIVAL[1]).withStyle(ChatFormatting.GRAY));
			}
		}
		if (visit && server.getTickCount() % 400 == 0) { // the way back stands open
			HexEntity gate = HexEntity.open(level, HexEntity.GATE, plan(server).square.getBottomCenter().add(7, 0, 0), 90, 1.6f, 398, null);
			if (gate != null) {
				gate.into(e -> {
					if (e instanceof ServerPlayer who) {
						who.stopRiding();
						home(who);
						DoomFx.sound(who.serverLevel(), who.position(), SoundEvents.PORTAL_TRAVEL, 0.3f, 1.4f);
					}
				});
			}
		}
		if (open && server.getTickCount() % 10 == 0) {
			watch(level, st, plan(server));
		}
	}

	/** There is somebody on that roof they haven't heard yet: it glows until he has given his answer. */
	public static boolean guides(MinecraftServer server) {
		return open(server) && IncursionState.get(server).answer == 0;
	}

	private static void edge(ServerPlayer p, OtherPlan plan) {
		double x = p.getX() - plan.middleX(), z = p.getZ(), r = Math.max(Math.abs(x), Math.abs(z));
		if (p.getY() < -60) {
			Vec3 s = Vec3.atBottomCenterOf(plan.square);
			p.teleportTo(s.x, s.y, s.z);
			p.resetFallDistance();
		} else if (r > OtherPlan.EDGE && p.getY() < CEILING) {
			double k = (OtherPlan.EDGE - 6) / r;
			p.teleportTo(plan.middleX() + x * k, Math.max(p.getY(), OtherPlan.SEA + 1), z * k);
			p.displayClientMessage(Component.translatable("message.projecthero.other_earth.edge").withStyle(ChatFormatting.GRAY), true);
		}
	}

	private static void lift(ServerPlayer p, OtherPlan plan) {
		boolean on = p.onGround() && p.level().getBlockState(p.blockPosition().below()).is(OtherItems.LIFT);
		if (!on) {
			LIFTS.remove(p.getUUID());
			return;
		}
		int n = LIFTS.merge(p.getUUID(), 1, Integer::sum);
		if (n == 6) {
			p.playNotifySound(SoundEvents.BEACON_POWER_SELECT, net.minecraft.sounds.SoundSource.BLOCKS, 0.7f, 1.4f);
		}
		if (n == 24) {
			boolean up = p.getY() < plan.liftHigh.getY() - 8;
			Vec3 to = Vec3.atBottomCenterOf(up ? plan.liftHigh : plan.liftLow);
			p.teleportTo(p.serverLevel(), to.x, to.y, to.z, up ? 215 : p.getYRot(), 0);
			p.resetFallDistance();
			DoomFx.sound(p.serverLevel(), to, SoundEvents.PISTON_EXTEND, 1, 0.7f);
		}
	}

	/** Who can meet him or fight him. */
	static List<ServerPlayer> visitors(ServerLevel level, Vec3 at, double range) {
		List<ServerPlayer> l = new ArrayList<>(level.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && !Cinematics.playing(p) && p.distanceToSqr(at) < range * range).toList());
		l.sort(Comparator.comparingDouble(p -> p.distanceToSqr(at)));
		return l;
	}

	private static void watch(ServerLevel level, IncursionState st, OtherPlan plan) {
		Vec3 roof = plan.onRoof(0, 0, 0);
		List<ServerPlayer> at = visitors(level, roof, 64);
		boolean onDeck = at.stream().anyMatch(p -> Math.abs(p.getX() - roof.x) < 14 && Math.abs(p.getZ() - roof.z) < 20 && Math.abs(p.getY() - roof.y) < 9);
		if (level.players().stream().anyMatch(Cinematics::playing) || !level.isLoaded(plan.roof) || at.isEmpty()) {
			return;
		}
		SuperiorEntity s = superior(level);
		if (visiting(level.getServer())) { // he lets them, grumbling
			if (s == null) {
				s = SuperiorEntity.spawn(level, roof, 0, 1, SuperiorEntity.ALLY);
				superior = s == null ? null : s.getUUID();
			}
			return;
		}
		if (st.answer == 0) {
			if (onDeck) {
				answer(level, st, plan, at);
			}
			return;
		}
		if (s == null) {
			boolean ally = st.answer == YES;
			if (com.projecthero.mod.incursion.machines.Machines.away(level.getServer())) {
				return; // he has other things to do
			}
			if (st.superiorDown > 0) {
				s = SuperiorEntity.spawn(level, roof, 0, at.size(), SuperiorEntity.BEATEN);
			} else if (ally || onDeck) {
				s = SuperiorEntity.spawn(level, roof, 0, at.size(), ally ? SuperiorEntity.ALLY : SuperiorEntity.FOE);
				if (s != null && !ally && st.superiorLeft > 0) {
					s.setHealth(Math.max(1, s.getMaxHealth() * Math.min(1, st.superiorLeft + 0.15f)));
				}
			}
			superior = s == null ? null : s.getUUID();
		} else if (s.mood() == SuperiorEntity.BEATEN && st.superiorDown <= 0) {
			s.getsUp();
		}
	}

	/** For operators: {@code /otherearth go|home|yes|no|ask|rise}: over and back, his answer, asking him afresh, and getting him up at once. */
	private static void commands() {
		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d, access, env) -> {
			var root = net.minecraft.commands.Commands.literal("otherearth").requires(s -> s.hasPermission(2));
			for (String verb : new String[] { "go", "home", "yes", "no", "ask", "rise" }) {
				root.then(net.minecraft.commands.Commands.literal(verb).executes(c -> {
					MinecraftServer server = c.getSource().getServer();
					IncursionState st = IncursionState.get(server);
					switch (verb) {
						case "go", "home" -> {
							ServerPlayer p = c.getSource().getPlayerOrException();
							if (verb.equals("home") ? !here(p) : !open(server)) {
								c.getSource().sendFailure(Component.literal(verb.equals("home") ? "You are not there." : "The other Earth is only there while an Incursion runs."));
								return 0;
							}
							if (verb.equals("go")) {
								arrive(p);
							} else {
								home(p);
							}
						}
						case "rise" -> st.superiorDown = 0;
						default -> {
							gone(level(server));
							st.answer = verb.equals("yes") ? YES : verb.equals("no") ? NO : 0;
							st.superiorDown = 0;
							st.superiorLeft = 0;
						}
					}
					st.setDirty();
					c.getSource().sendSuccess(() -> Component.literal("The other Earth: answer " + (st.answer == YES ? "yes" : st.answer == NO ? "no" : "open") + ", down for " + st.superiorDown / 20 + " s."), true);
					return 1;
				}));
			}
			d.register(root);
		});
	}

	/** They have found him. His answer, for everybody near. */
	private static void answer(ServerLevel level, IncursionState st, OtherPlan plan, List<ServerPlayer> at) {
		st.answer = level.random.nextDouble() < IncursionConfig.get().superiorHelpsChance ? YES : NO;
		st.setDirty();
		boolean yes = st.answer == YES;
		Vec3 roof = plan.onRoof(0, 0, 0);
		int n = 0;
		for (ServerPlayer p : at) {
			double[] spot = OtherScenes.PARTY[n % OtherScenes.PARTY.length];
			Vec3 stand = plan.onRoof(spot[0], 0, spot[1]);
			p.stopRiding();
			p.teleportTo(level, stand.x, stand.y, stand.z, 180, 0);
			p.resetFallDistance();
			met(st, p);
			boolean first = n == 0;
			Cinematics.Director end = new Cinematics.Director() {
				@Override
				public void finish(ServerPlayer who) {
					over(level, who, yes, first);
				}

				@Override
				public void abort(ServerPlayer who, Cinematics.Reason why) {
					if (first) {
						over(level, null, yes, true);
					}
				}
			};
			if (!Cinematics.play(p, yes ? OtherScenes.HELPS : OtherScenes.REFUSES, stand, 180, roof, n, null, end)) {
				end.finish(p);
			}
			n++;
		}
	}

	static void met(IncursionState st, ServerPlayer p) {
		if (st.met.add(p.getUUID())) {
			st.setDirty();
		}
	}

	private static void over(ServerLevel level, ServerPlayer p, boolean yes, boolean first) {
		if (p != null) {
			p.sendSystemMessage(Component.translatable(yes ? "message.projecthero.superior.yes" : "message.projecthero.superior.no").withStyle(ChatFormatting.GRAY));
		}
		if (first && superior(level) == null) {
			OtherPlan plan = plan(level.getServer());
			SuperiorEntity s = SuperiorEntity.spawn(level, plan.onRoof(0, 0, yes ? 0 : -2), 0, Math.max(1, visitors(level, plan.onRoof(0, 0, 0), 64).size()), yes ? SuperiorEntity.ALLY : SuperiorEntity.FOE);
			superior = s == null ? null : s.getUUID();
		}
	}

	private static void gone(ServerLevel level) {
		if (superior(level) instanceof SuperiorEntity s) {
			if (s.mood() == SuperiorEntity.FOE) {
				IncursionState st = IncursionState.get(level.getServer());
				st.superiorLeft = s.getHealth() / s.getMaxHealth();
				st.setDirty();
			}
			s.discard();
		}
		superior = null;
	}

	/** He is beaten: he kneels, and everybody who fought gets his things. */
	static void beaten(ServerLevel level, SuperiorEntity s, Set<UUID> fought) {
		IncursionState st = IncursionState.get(level.getServer());
		st.superiorDown = DOWN;
		st.superiorLeft = 0;
		st.setDirty();
		for (ServerPlayer p : level.players()) {
			WebTrap.free(p);
			if (fought.contains(p.getUUID()) || p.distanceToSqr(s) < 48 * 48 && !p.isSpectator()) {
				SuperiorGear.reward(p);
				p.sendSystemMessage(Component.translatable("message.projecthero.superior.beaten").withStyle(ChatFormatting.GRAY));
			}
		}
	}

	/** Both Earths are saved: if he was on our side, whoever met him gets his things now. */
	public static void saved(MinecraftServer server) {
		IncursionState st = IncursionState.get(server);
		if (st.answer != YES) {
			return;
		}
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (st.met.contains(p.getUUID()) && !p.getAttachedOrElse(SuperiorGear.REWARDED, false)) {
				p.sendSystemMessage(SuperiorEntity.words("thanks"));
				SuperiorGear.reward(p);
			}
		}
	}

	/** The Incursion is over, one way or another: nobody stays on an Earth that isn't there. */
	public static void leave(MinecraftServer server) {
		ServerLevel level = level(server);
		if (level != null) {
			gone(level);
			for (ServerPlayer p : List.copyOf(level.players())) {
				if (Cinematics.playing(p)) {
					Cinematics.stop(p);
				}
				home(p);
			}
		}
		IncursionState st = IncursionState.get(server);
		st.answer = st.superiorDown = 0;
		st.superiorLeft = 0;
		st.met.clear();
		st.setDirty();
		OUT.clear();
		TOLD.clear();
	}
}
