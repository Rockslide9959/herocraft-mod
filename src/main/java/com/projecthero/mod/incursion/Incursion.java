package com.projecthero.mod.incursion;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.incursion.entity.HeliodorEntity;
import com.projecthero.mod.incursion.latveria.LatveriaScenes;
import com.projecthero.mod.incursion.network.BrokenMindPayload;
import com.projecthero.mod.incursion.network.IncursionPayload;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: <b>The Incursion</b>, part 1: the opening. Somebody builds the {@link MultiverseGateBlock Multiverse Gate} and presses it twice;
 * Doom comes through, says what he thinks of it and leaves for a world of his own ({@link GateTimes}, drawn by the client). From then on
 * the other Earth grows in the sky for four days that only pass while somebody is online (on the last one it hangs over everybody like the ground upside down,
 * and space is closed all the time: {@link ClosedSpace}), {@link HeliodorEntity Heliodor} waits where the
 * gate stood, and beating her gives the {@link LatverianShardItem Latverian Shard}. Latveria and the other Earth come in later parts, so
 * the countdown ends harmlessly for now. See {@code docs/INCURSION_REFERENCE.md}.
 */
public final class Incursion {
	public static final int DAY = 24000;
	/** Players this near the machine are part of the scene; this near they are lined up beside it. */
	public static final double SCENE_RANGE = 48, LINE_RANGE = 12;
	/** How long the first press stays good, and how long after it the second one counts (a held key repeats every 4 ticks). */
	static final int ARMED = 300, GAP = 12;
	/** Where she comes out, and where the portals stand, in blocks in front of the machine. */
	public static final double WITCH_AHEAD = 7.1, PORTAL_AHEAD = 9;
	private static final double WITCH_NEAR = 36, WITCH_AWAY = 64;
	/** Beside the machine: to its right, behind its middle. */
	private static final double[][] SPOTS = { { 2.3, 0.6 }, { -3.0, 0.5 }, { 3.7, -0.3 }, { -4.4, 0.2 }, { 3.5, 1.9 }, { -4.2, 1.9 }, { 5.0, 0.8 }, { -5.7, 1.0 } };

	/** Has seen the opening to the end or skipped it: next time they get the short one (if everybody there has). */
	public static final AttachmentType<Boolean> SEEN = AttachmentRegistry.create(ProjectHeroMod.id("incursion_gate_seen"),
			b -> b.persistent(Codec.BOOL).copyOnDeath().initializer(() -> false));

	private record Armed(long first, long last) {
	}

	/** Machines pressed once. Positions only. */
	private static final Map<BlockPos, Armed> ARMED_GATES = new HashMap<>();
	/** The scene runs right now (false after a restart: then it counts as over). */
	private static boolean live;
	private static UUID witch;
	private static int nextTremor;

	private Incursion() {
	}

	public static void initialize() {
		GateTimes.initialize();
		IncursionItems.initialize();
		com.projecthero.mod.incursion.battleworld.Battleworld.initialize();
		com.projecthero.mod.incursion.other.OtherEarth.initialize();
		com.projecthero.mod.incursion.machines.Machines.initialize();
		com.projecthero.mod.incursion.hold.Holding.initialize();
		PayloadTypeRegistry.playS2C().register(IncursionPayload.TYPE, IncursionPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(BrokenMindPayload.TYPE, BrokenMindPayload.CODEC);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.getPlayer(), IncursionState.get(server)));
	}

	// ================================================================ the machine

	public static void press(ServerPlayer p, BlockPos pos, BlockState state) {
		ServerLevel level = p.serverLevel();
		if (state.getValue(MultiverseGateBlock.ACTIVE)) {
			return;
		}
		if (p.isShiftKeyDown() && com.projecthero.mod.incursion.other.OtherEarth.visiting(p.server)) {
			com.projecthero.mod.incursion.other.OtherEarth.openWay(p);
			return;
		}
		Component no = refusal(level, pos, state.getValue(HorizontalDirectionalBlock.FACING), true);
		if (no != null) {
			ARMED_GATES.remove(pos);
			p.displayClientMessage(no, false);
			DoomFx.sound(level, Vec3.atCenterOf(pos), SoundEvents.DISPENSER_FAIL, 0.8f, 0.7f);
			return;
		}
		long now = level.getGameTime();
		Armed a = ARMED_GATES.get(pos);
		if (a == null || now - a.first > ARMED || now < a.last) {
			ARMED_GATES.put(pos.immutable(), new Armed(now, now));
			p.displayClientMessage(Component.translatable("message.projecthero.incursion.warning").withStyle(ChatFormatting.GOLD), false);
			p.displayClientMessage(Component.translatable("message.projecthero.incursion.warning2").withStyle(ChatFormatting.RED), false);
			p.displayClientMessage(Component.translatable("message.projecthero.incursion.warning3").withStyle(ChatFormatting.RED), false);
			DoomFx.sound(level, Vec3.atCenterOf(pos), SoundEvents.BEACON_ACTIVATE, 1f, 0.6f);
			DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, Vec3.atCenterOf(pos).add(0, 0.6, 0), 16, 0.3, 0.1);
			return;
		}
		if (now - a.last < GAP) {
			ARMED_GATES.put(pos.immutable(), new Armed(a.first, now)); // the same press, held
			return;
		}
		ARMED_GATES.remove(pos);
		start(level, pos, state.getValue(HorizontalDirectionalBlock.FACING));
	}

	/** Why the machine at {@code pos} can't be started, or null. {@code show}: also mark what is in the way. */
	public static Component refusal(ServerLevel level, BlockPos pos, Direction facing, boolean show) {
		MinecraftServer server = level.getServer();
		if (!IncursionConfig.get().enabled) {
			return grey("message.projecthero.incursion.off");
		}
		if (level.dimension() != Level.OVERWORLD) {
			return grey("message.projecthero.incursion.overworld");
		}
		IncursionState st = IncursionState.get(server);
		if (st.running()) {
			return grey("message.projecthero.incursion.running");
		}
		String other = WorldEnding.other(server);
		if (other != null) {
			return grey(other);
		}
		if (st.rest > 0) {
			return Component.translatable("message.projecthero.incursion.rest", (st.rest + DAY - 1) / DAY).withStyle(ChatFormatting.GRAY);
		}
		List<BlockPos> bad = blocked(level, pos, facing);
		if (!bad.isEmpty()) {
			if (show) {
				for (BlockPos b : bad.subList(0, Math.min(40, bad.size()))) {
					DoomFx.forced(level, DoomFx.RED, Vec3.atCenterOf(b), 3, 0.3, 0);
				}
			}
			return grey("message.projecthero.incursion.space");
		}
		return null;
	}

	private static Component grey(String key) {
		return Component.translatable(key).withStyle(ChatFormatting.GRAY);
	}

	/** What stands in the seven by twelve blocks in front of the machine, and where its floor is missing. */
	static List<BlockPos> blocked(Level level, BlockPos pos, Direction facing) {
		List<BlockPos> bad = new ArrayList<>();
		Direction right = facing.getClockWise();
		for (int f = 1; f <= 12; f++) {
			for (int r = -3; r <= 3; r++) {
				BlockPos base = pos.relative(facing, f).relative(right, r);
				for (int y = 0; y < 6; y++) {
					BlockPos at = base.above(y);
					if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty() || !level.getFluidState(at).isEmpty()) {
						bad.add(at);
					}
				}
				BlockPos floor = base.below();
				if (Math.abs(r) <= 1 && f <= 10 && level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()) {
					bad.add(floor);
				}
			}
		}
		return bad;
	}

	/** {@code ahead} blocks in front of the machine and {@code right} beside its middle, on its floor. */
	public static Vec3 spot(BlockPos gate, Direction facing, double right, double ahead) {
		Direction r = facing.getClockWise();
		return Vec3.atBottomCenterOf(gate).add(facing.getStepX() * ahead + r.getStepX() * right, 0, facing.getStepZ() * ahead + r.getStepZ() * right);
	}

	// ================================================================ the scene

	/** Starts it with the machine at {@code pos}, without asking whether it may. */
	public static void start(ServerLevel level, BlockPos pos, Direction facing) {
		MinecraftServer server = level.getServer();
		IncursionState st = IncursionState.get(server);
		List<ServerPlayer> in = new ArrayList<>();
		Vec3 machine = Vec3.atBottomCenterOf(pos);
		for (ServerPlayer p : level.players()) {
			if (p.isAlive() && !p.isSpectator() && !Cinematics.playing(p) && p.distanceToSqr(machine) < SCENE_RANGE * SCENE_RANGE) {
				in.add(p);
			}
		}
		in.sort(Comparator.comparingDouble(p -> p.distanceToSqr(machine)));
		boolean brief = !in.isEmpty() && in.stream().allMatch(p -> Boolean.TRUE.equals(p.getAttached(SEEN)));
		GateTimes.Reel reel = GateTimes.reel(brief);
		st.phase = IncursionState.Phase.SCENE;
		st.gate = pos.immutable();
		st.facing = facing;
		st.sceneStart = level.getGameTime();
		st.shortScene = brief;
		st.witchBeaten = false;
		st.castle = 0;
		st.doomLeft = 0;
		st.started++;
		st.setDirty();
		BlockState s = level.getBlockState(pos);
		if (s.getBlock() instanceof MultiverseGateBlock) {
			level.setBlock(pos, s.setValue(MultiverseGateBlock.ACTIVE, true), 3);
		}
		int next = 0;
		for (ServerPlayer p : in) {
			Vec3 at = p.position();
			if (at.distanceToSqr(machine) < LINE_RANGE * LINE_RANGE || inStrip(st, at)) {
				p.stopRiding();
				for (; next < SPOTS.length; next++) {
					Vec3 want = spot(pos, facing, SPOTS[next][0], -SPOTS[next][1]);
					if (level.noCollision(p, p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(want.add(0, 0.01, 0)).expandTowards(0, 0.7, 0))) {
						at = want;
						next++;
						break;
					}
				}
				if (inStrip(st, at)) { // no room beside it: behind it, wherever there is any
					at = spot(pos, facing, 0, -2);
				}
				p.teleportTo(level, at.x, at.y, at.z, facing.toYRot(), 0);
			}
			Cinematics.play(p, reel, at, facing.toYRot(), machine, facing.toYRot(), null, new Cinematics.Director() {
				@Override
				public void finish(ServerPlayer who) {
					who.setAttached(SEEN, true);
				}
			});
		}
		live = true;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!in.contains(p)) {
				p.sendSystemMessage(Component.translatable("message.projecthero.incursion.elsewhere").withStyle(ChatFormatting.DARK_GREEN));
			}
		}
		ProjectHeroMod.LOGGER.info("[ProjectHero] the Incursion begins ({} players in the scene)", in.size());
	}

	private static boolean inStrip(IncursionState st, Vec3 at) {
		Vec3 d = at.subtract(Vec3.atBottomCenterOf(st.gate));
		double f = d.x * st.facing.getStepX() + d.z * st.facing.getStepZ();
		Direction r = st.facing.getClockWise();
		return f > -0.4 && f < 14 && Math.abs(d.x * r.getStepX() + d.z * r.getStepZ()) < 3.8 && Math.abs(d.y) < 8;
	}

	private static void sceneTick(ServerLevel level, IncursionState st) {
		long t = level.getGameTime() - st.sceneStart;
		GateTimes.Reel reel = GateTimes.reel(st.shortScene);
		boolean watching = false;
		for (ServerPlayer p : level.players()) {
			watching |= reel.id.equals(Cinematics.scene(p));
		}
		if (!live || t < 0 || t > reel.length + 2 || t > 2 && !watching) {
			sceneOver(level, st);
		}
	}

	/** The machine is gone, she stands there, and the days begin to count. */
	static void sceneOver(ServerLevel level, IncursionState st) {
		live = false;
		if (level.getBlockState(st.gate).getBlock() instanceof MultiverseGateBlock) {
			level.setBlock(st.gate, Blocks.AIR.defaultBlockState(), 3);
		}
		for (ServerPlayer p : List.copyOf(level.players())) {
			String s = Cinematics.scene(p);
			if (GateTimes.FULL.id.equals(s) || GateTimes.SHORT.id.equals(s)) {
				Cinematics.stop(p);
			}
		}
		st.phase = IncursionState.Phase.COUNTDOWN;
		st.total = st.remaining = IncursionConfig.get().countdownTicks();
		st.setDirty();
		st.pace = 1;
		st.lift = 0;
		nextTremor = 0;
		for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
			sync(p, st);
			title(p, Component.translatable("title.projecthero.incursion.days", st.days()).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
					Component.translatable("title.projecthero.incursion.sub"));
			p.sendSystemMessage(Component.translatable("message.projecthero.incursion.countdown").withStyle(ChatFormatting.GREEN));
		}
		if (!skyScene(level, st)) {
			summonWitch(level, st);
		}
	}

	/** Scene 2: whoever saw the whole opening looks up. She comes when they look down again ({@link #watchWitch}). */
	private static boolean skyScene(ServerLevel level, IncursionState st) {
		boolean any = false;
		if (!st.shortScene) {
			int i = 0;
			for (ServerPlayer p : List.copyOf(level.players())) {
				if (p.isAlive() && !p.isSpectator() && p.distanceToSqr(Vec3.atCenterOf(st.gate)) < SCENE_RANGE * SCENE_RANGE) {
					p.stopRiding();
					any |= Cinematics.play(p, LatveriaScenes.SKY, p.position(), 60, spot(st.gate, st.facing, 0, 0), i++, null, null);
				}
			}
		}
		return any;
	}

	// ================================================================ the days

	public static void serverTick(MinecraftServer server) {
		IncursionState st = IncursionState.get(server);
		com.projecthero.mod.incursion.battleworld.Battleworld.serverTick(server);
		com.projecthero.mod.incursion.other.OtherEarth.serverTick(server);
		com.projecthero.mod.incursion.machines.Defence.strays(server);
		com.projecthero.mod.incursion.hold.Holding.serverTick(server);
		if (com.projecthero.mod.incursion.battleworld.Battleworld.crashing() || com.projecthero.mod.incursion.battleworld.ClosedWorld.closed(server)) {
			return; // the days don't count while there is no world for them
		}
		com.projecthero.mod.incursion.latveria.LatveriaDefence.serverTick(server);
		boolean online = !server.getPlayerList().getPlayers().isEmpty();
		if (!online || !server.tickRateManager().runsNormally()) {
			return;
		}
		if (st.quiet > 0 && --st.quiet % 100 == 0) {
			st.setDirty();
		}
		if (st.phase == IncursionState.Phase.NONE) {
			if (st.rest > 0) {
				st.rest--;
				if (st.rest % 100 == 0) {
					st.setDirty();
				}
			}
			return;
		}
		ServerLevel level = server.overworld();
		if (st.phase == IncursionState.Phase.SCENE) {
			sceneTick(level, st);
			return;
		}
		com.projecthero.mod.incursion.machines.Machines.serverTick(server);
		if (st.machines.running() || st.phase != IncursionState.Phase.COUNTDOWN) {
			return; // they hold it off
		}
		int before = st.day();
		if (!st.pass()) {
			return;
		}
		st.setDirty();
		if (st.remaining <= 0) {
			if (com.projecthero.mod.incursion.battleworld.Battleworld.crash(server)) {
				return;
			}
			end(server, "message.projecthero.incursion.passed");
			return;
		}
		if (st.day() != before) {
			dawn(server, st);
		}
		if (st.remaining % 200 == 0) {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				sync(p, st);
			}
		}
		if (st.remaining % 20 == 0) {
			if (!st.witchBeaten) {
				watchWitch(level, st);
			}
			if (IncursionConfig.get().tremors && st.remaining < DAY && --nextTremor <= 0) {
				tremor(level);
				nextTremor = 45 + level.random.nextInt(75);
			}
		}
	}

	/** Another day is gone. */
	private static void dawn(MinecraftServer server, IncursionState st) {
		int left = st.days() - st.day() + 1;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			sync(p, st);
			title(p, left == 1 ? Component.translatable("title.projecthero.incursion.last").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
					: Component.translatable("title.projecthero.incursion.days", left).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
					Component.translatable(left == 1 ? "title.projecthero.incursion.last.sub" : "title.projecthero.incursion.sub"));
		}
		if (left == 1 && st.days() > 1) {
			tremor(server.overworld());
		}
	}

	/** The last day: the ground shakes now and then. Nobody is hurt and nothing breaks. */
	static void tremor(ServerLevel level) {
		for (ServerPlayer p : level.players()) {
			if (Cinematics.playing(p)) {
				continue;
			}
			DoomFx.shake(level, p.position(), 0.5f, 50, 8);
			p.playNotifySound(SoundEvents.WARDEN_ROAR, SoundSource.AMBIENT, 0.5f, 0.5f);
			p.playNotifySound(SoundEvents.GENERIC_EXPLODE.value(), SoundSource.AMBIENT, 0.35f, 0.5f);
		}
	}

	/** It is over: the other Earth drifts past. */
	public static void end(MinecraftServer server, String key) {
		IncursionState st = IncursionState.get(server);
		if (!st.running()) {
			return;
		}
		ServerLevel level = server.overworld();
		if (st.phase == IncursionState.Phase.SCENE) {
			sceneOver(level, st);
		}
		if (find(level) instanceof HeliodorEntity h) {
			h.slipAway();
		}
		witch = null;
		com.projecthero.mod.incursion.machines.Machines.ended(server);
		boolean won = key.equals("message.projecthero.machines.saved") || key.equals("message.projecthero.incursion.stopped");
		com.projecthero.mod.incursion.other.OtherEarth.leave(server);
		st.phase = IncursionState.Phase.NONE;
		st.remaining = st.total = 0;
		st.castle = 0;
		st.doomLeft = 0;
		st.rest = IncursionConfig.get().restTicks();
		st.setDirty();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			sync(p, st);
			p.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GREEN));
			if (won && !st.visits) {
				p.sendSystemMessage(Component.translatable("message.projecthero.other_earth.visits").withStyle(ChatFormatting.AQUA));
			}
		}
		st.visits |= won;
		st.setDirty();
	}

	/** Battleworld is over: the other Earth went with it. */
	public static void home(MinecraftServer server) {
		end(server, "message.projecthero.battleworld.home");
	}

	/** Everybody's countdown, now: gone while Battleworld stands. */
	public static void sync(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			sync(p, IncursionState.get(server));
		}
	}

	private static void sync(ServerPlayer p, IncursionState st) {
		if (ServerPlayNetworking.canSend(p, IncursionPayload.TYPE)) {
			boolean on = st.phase == IncursionState.Phase.COUNTDOWN && !com.projecthero.mod.incursion.battleworld.ClosedWorld.closed(p.server);
			ServerPlayNetworking.send(p, new IncursionPayload(on ? st.remaining : 0, on ? st.total : 0, st.machines.running() ? 0 : st.pace, st.lift));
		}
	}

	private static void title(ServerPlayer p, Component title, Component sub) {
		p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
		p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
		p.connection.send(new ClientboundSetTitleTextPacket(title));
	}

	// ================================================================ Heliodor

	private static HeliodorEntity find(ServerLevel level) {
		return witch != null && level.getEntity(witch) instanceof HeliodorEntity h && h.isAlive() ? h : null;
	}

	/** She is never saved: she is there while somebody is near where the gate stood, and whole again when they come back. */
	private static void watchWitch(ServerLevel level, IncursionState st) {
		HeliodorEntity h = find(level);
		Vec3 gate = Vec3.atCenterOf(st.gate);
		if (h != null) {
			double far = WITCH_AWAY;
			if (level.players().stream().noneMatch(p -> !p.isSpectator() && (p.distanceToSqr(h) < far * far || p.distanceToSqr(gate) < WITCH_NEAR * WITCH_NEAR))) {
				h.slipAway();
				witch = null;
			}
			return;
		}
		if (level.players().stream().anyMatch(p -> p.isAlive() && !p.isSpectator() && !Cinematics.playing(p) && p.distanceToSqr(gate) < WITCH_NEAR * WITCH_NEAR)) {
			summonWitch(level, st);
		}
	}

	static HeliodorEntity summonWitch(ServerLevel level, IncursionState st) {
		HeliodorEntity h = IncursionItems.HELIODOR.create(level);
		if (h == null || !level.isLoaded(st.gate)) {
			return null;
		}
		h.setHome(stand(level, spot(st.gate, st.facing, 0.4, WITCH_AHEAD), h), st.facing.getOpposite().toYRot());
		level.addFreshEntity(h);
		witch = h.getUUID();
		return h;
	}

	/** The nearest free ground to {@code at}: somebody may have built there since. */
	private static Vec3 stand(ServerLevel level, Vec3 at, HeliodorEntity h) {
		for (int i = 0; i < 10; i++) {
			double y = at.y + (i % 2 == 0 ? i / 2 : -(i + 1) / 2);
			Vec3 v = new Vec3(at.x, y, at.z);
			AABB box = h.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(v.add(0, 0.01, 0));
			if (level.noCollision(box) && !level.noCollision(box.move(0, -0.6, 0))) {
				return v;
			}
		}
		BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(at));
		return Vec3.atBottomCenterOf(top);
	}

	/** She lost: she flees and leaves the shard behind. */
	public static void witchBeaten(ServerLevel level, UUID who) {
		if (!who.equals(witch)) {
			return; // one from a spawn egg
		}
		IncursionState st = IncursionState.get(level.getServer());
		witch = null;
		if (st.running()) {
			st.witchBeaten = true;
			st.setDirty();
		}
	}

	// ================================================================ commands and tests

	/** {@code /projecthero raid <verb> incursion}. */
	public static int command(CommandContext<CommandSourceStack> c, String verb) throws CommandSyntaxException {
		MinecraftServer server = c.getSource().getServer();
		IncursionState st = IncursionState.get(server);
		switch (verb) {
			case "start" -> {
				ServerPlayer p = c.getSource().getPlayerOrException();
				st.rest = 0;
				Direction facing = p.getDirection();
				BlockPos pos = p.blockPosition().relative(facing);
				Component no = refusal(p.serverLevel(), pos, facing, true);
				if (no != null) {
					c.getSource().sendFailure(no);
					return 0;
				}
				p.serverLevel().setBlock(pos, IncursionItems.GATE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing), 3);
				start(p.serverLevel(), pos, facing);
				c.getSource().sendSuccess(() -> Component.literal("The Incursion has begun."), true);
				return 1;
			}
			case "end" -> {
				boolean was = st.running();
				end(server, "message.projecthero.incursion.passed");
				c.getSource().sendSuccess(() -> Component.literal(was ? "The Incursion has ended." : "No Incursion running."), true);
				return was ? 1 : 0;
			}
			case "advancetimer" -> {
				if (!st.running()) {
					c.getSource().sendFailure(Component.literal("No Incursion running."));
					return 0;
				}
				if (st.phase == IncursionState.Phase.SCENE) {
					sceneOver(server.overworld(), st);
				} else {
					int day = st.day();
					st.remaining = Math.max(1, st.total - day * DAY);
					dawn(server, st);
				}
				st.setDirty();
				c.getSource().sendSuccess(() -> Component.literal("The Incursion: day " + st.day() + " of " + st.days()), true);
				return 1;
			}
			default -> {
				st.rest = 0;
				st.setDirty();
				c.getSource().sendSuccess(() -> Component.literal("The Multiverse Gate can be used again."), true);
				return 1;
			}
		}
	}

	public static void clearStatics() {
		ARMED_GATES.clear();
		live = false;
		witch = null;
		nextTremor = 0;
		com.projecthero.mod.incursion.latveria.Latveria.clearStatics();
		com.projecthero.mod.incursion.battleworld.Battleworld.clearStatics();
		com.projecthero.mod.incursion.other.OtherEarth.clearStatics();
		com.projecthero.mod.incursion.machines.Machines.clearStatics();
		com.projecthero.mod.incursion.hold.Holding.clearStatics();
	}
}
