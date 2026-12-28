package com.projecthero.mod.incursion.battleworld;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.ThroneWorld;
import com.projecthero.mod.incursion.Incursion;
import com.projecthero.mod.incursion.IncursionConfig;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 The Incursion, part 4: the other Earth arrives, both worlds break, and Doom makes a new one of the pieces. {@link ClosedWorld} shuts
 * the old world and gives it back; {@link War} is what the days here are about; {@link Sources} are the three power sources that open the way to
 * the throne ({@link GodThrone}). Land: {@link Lands}. See {@code docs/INCURSION_REFERENCE.md}.
 */
public final class Battleworld {
	/** Ticks with somebody online until the first war, and from one to the next. */
	public static final int DAY = 24000, FIRST_WAR = DAY, WAR_EVERY = 3 * DAY;
	private static boolean crashing;

	private Battleworld() {
	}

	public static void initialize() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, ProjectHeroMod.id("battleworld"), BattleworldGenerator.CODEC);
		BattleworldBlocks.initialize();
		BattleworldItems.initialize();
		BattleworldScenes.initialize();
		ClosedWorld.initialize();
		GodThrone.register();
		CampNet.initialize();
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> {
			if (level.isClientSide || !guarded(level, pos) || player.isCreative()) {
				return true;
			}
			player.displayClientMessage(Component.translatable("message.projecthero.battleworld.guarded").withStyle(ChatFormatting.GREEN), true);
			return false;
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (ClosedWorld.open(level.dimension()) && level.getBlockState(hit.getBlockPos()).is(Blocks.ENDER_CHEST)) {
				if (player instanceof ServerPlayer p) {
					p.displayClientMessage(Component.translatable("message.projecthero.battleworld.ender").withStyle(ChatFormatting.GREEN), true);
				}
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> leaves(h.getPlayer()));
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> stopping = !ClosedWorld.closed(s) && s.overworld() != null && BattleworldState.get(s).epoch > 0);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			if (stopping) {
				sweep(s.getWorldPath(LevelResource.ROOT));
			}
			stopping = false;
		});
	}

	private static boolean stopping;

	public static void clearStatics() {
		crashing = false;
		ClosedWorld.clear();
		War.clear();
		Sources.clear();
		GodThrone.clear();
		WarSoldiers.clear();
		CampNet.clear();
		LAND.clear();
	}

	/** Nobody lives in Battleworld any more: its chunks needn't stay on the disk. Only files that can't be anything else are touched. */
	private static void sweep(Path root) {
		Path at = root.resolve("dimensions").resolve(ProjectHeroMod.MOD_ID).resolve("battleworld");
		for (String part : new String[] { "region", "entities", "poi" }) {
			Path dir = at.resolve(part);
			if (!Files.isDirectory(dir)) {
				continue;
			}
			try (Stream<Path> files = Files.list(dir)) {
				for (Path f : files.filter(f -> f.getFileName().toString().matches("r\\.-?\\d+\\.-?\\d+\\.mca")).toList()) {
					Files.deleteIfExists(f);
				}
			} catch (IOException e) {
				ProjectHeroMod.LOGGER.warn("[ProjectHero] old Battleworld files stay: {}", e.toString());
			}
		}
	}

	// ================================================================ what may be changed

	private static int writing;

	/** Runs {@code r} with leave to change what is guarded. */
	static void allowed(Runnable r) {
		writing++;
		try {
			r.run();
		} finally {
			writing--;
		}
	}

	/** Part of a camp, a vault, a battlefield, a pit, the hill or the castle. */
	public static boolean guarded(Level level, BlockPos pos) {
		return level.dimension() == ClosedWorld.BATTLEWORLD && Lands.guarded(pos.getX() - Lands.originX(Lands.epoch(pos.getX())), pos.getZ());
	}

	/** {@code Level.setBlock}: may this change happen? Crops may be harvested and grow, doors open; the rest stands. */
	public static boolean denies(Level level, BlockPos pos, BlockState to) {
		if (writing > 0 || level.isClientSide || level.dimension() != ClosedWorld.BATTLEWORLD || !level.getServer().isSameThread() || !guarded(level, pos)) {
			return false;
		}
		BlockState is = level.getBlockState(pos);
		return is.getBlock() != to.getBlock() && !is.is(BlockTags.CROPS) && !to.is(BlockTags.CROPS) && !is.is(BlockTags.FIRE) && !(is.is(Blocks.FARMLAND) || to.is(Blocks.FARMLAND));
	}

	/** An explosion: guarded places stand. */
	public static void explosion(Level level, List<BlockPos> blow) {
		if (level.dimension() == ClosedWorld.BATTLEWORLD) {
			blow.removeIf(p -> guarded(level, p));
		}
	}

	// ================================================================ the crash

	/** The countdown is over. True: this is the end of the old world (otherwise the other Earth drifts past). */
	public static boolean crash(MinecraftServer server) {
		if (!IncursionConfig.get().battleworld || ClosedWorld.level(server) == null) {
			return false;
		}
		crashing = true;
		com.projecthero.mod.incursion.machines.Machines.ended(server);
		int i = 0;
		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			if (p.isAlive()) {
				p.stopRiding();
				Cinematics.play(p, BattleworldScenes.CRASH, p.position(), p.getYRot(), p.position(), i++, null, null);
			}
		}
		return true;
	}

	/** Runs before {@code Incursion}'s own tick. */
	public static void serverTick(MinecraftServer server) {
		BattleworldState st = BattleworldState.get(server);
		if (crashing) {
			if (server.getPlayerList().getPlayers().stream().noneMatch(p -> BattleworldScenes.CRASH.id.equals(Cinematics.scene(p)))) {
				crashing = false;
				begin(server);
			}
			return;
		}
		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			if ((server.getTickCount() + p.getId()) % 5 == 0 || p.level().dimension() == ClosedWorld.BATTLEWORLD != st.closed) {
				ClosedWorld.settle(p, st);
			}
		}
		if (!st.closed || server.getPlayerList().getPlayers().isEmpty() || !server.tickRateManager().runsNormally()) {
			return;
		}
		ServerLevel level = ClosedWorld.level(server);
		if (level == null) {
			return;
		}
		if (++st.age % 100 == 0) {
			st.setDirty();
		}
		if (st.age % DAY == 0) {
			st.fed.clear();
		}
		if (level.getGameTime() % 10 == 0) {
			for (ServerPlayer p : List.copyOf(level.players())) {
				guide(level, st, p);
			}
		}
		War.tick(level, st);
		Sources.tick(level, st);
		WarSoldiers.tick(level, st);
		GodThrone.tick(server, st);
		CampNet.tick(level, st);
	}

	/** Whether the Earths are meeting right now. */
	public static boolean crashing() {
		return crashing;
	}

	/** Closes the old world and opens this one. */
	public static void begin(MinecraftServer server) {
		ClosedWorld.close(server);
		BattleworldState st = BattleworldState.get(server);
		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			Cinematics.stop(p);
			ClosedWorld.settle(p, st);
		}
		com.projecthero.mod.incursion.Incursion.sync(server);
	}

	/** Doom is beaten (or an operator says so): everybody goes home. */
	public static void finish(MinecraftServer server) {
		BattleworldState st = BattleworldState.get(server);
		War.stop();
		Sources.clear();
		GodThrone.clear();
		WarSoldiers.clear();
		if (!IncursionConfig.get().oldWorldReturns) {
			return;
		}
		ClosedWorld.reopen(server);
		Incursion.home(server);
		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			if (ClosedWorld.settle(p, st) && p.level().dimension() != ClosedWorld.BATTLEWORLD) {
				Cinematics.play(p, BattleworldScenes.HOME, p.position(), p.getYRot(), p.position(), 0, null, null);
			}
		}
	}

	// ================================================================ arriving

	/** Where {@code p} opens their eyes: on the piece of home before the castle. */
	static Vec3 wake(ServerLevel level, BattleworldState st, ServerPlayer p) {
		int i = Math.floorMod(p.getUUID().hashCode(), 8);
		double a = i * Math.PI / 4;
		return new Vec3(Lands.originX(st.epoch) + 0.5 + Math.cos(a) * 2.2, Lands.LEDGE_Y, Lands.LEDGE_Z + 0.5 + Math.sin(a) * 2.2);
	}

	/** Where {@code p} wakes after they fell: among the tents of the camp. */
	static Vec3 camp(ServerLevel level, BattleworldState st, ServerPlayer p) {
		int i = Math.floorMod(p.getUUID().hashCode(), 8);
		return Vec3.atBottomCenterOf(Lands.feet(st.epoch, Lands.CAMPS[st.faction], i % 4 * 2 - 3, 11 + i / 4 * 2));
	}

	static void arrived(ServerPlayer p, BattleworldState st) {
		if (!BattleworldScenes.arrival(p, st, () -> welcome(p, BattleworldState.get(p.server)))) {
			welcome(p, st);
		}
	}

	/** To the camp, with the news. */
	private static void welcome(ServerPlayer p, BattleworldState st) {
		if (!st.closed || p.level().dimension() != ClosedWorld.BATTLEWORLD) {
			return;
		}
		Vec3 at = camp(p.serverLevel(), st, p);
		p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 180, 0);
		p.resetFallDistance();
		title(p, Component.translatable("title.projecthero.battleworld.land." + Lands.NAMES[st.faction]).withStyle(ChatFormatting.GOLD), Component.translatable("title.projecthero.battleworld.yours"));
		for (int i = 1; i <= 4; i++) {
			p.sendSystemMessage(Component.translatable("message.projecthero.battleworld.welcome" + i).withStyle(i == 1 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
		}
	}

	/** {@code p} leaves this world, by the way home or by leaving the game. */
	static void leaves(ServerPlayer p) {
		Sources.left(p);
		War.left(p);
		LAND.remove(p.getUUID());
	}

	private static final java.util.Map<java.util.UUID, Integer> LAND = new java.util.HashMap<>();

	/** Says whose land it is, and catches those who fall off the edge. */
	private static void guide(ServerLevel level, BattleworldState st, ServerPlayer p) {
		if (Cinematics.playing(p) || p.isSpectator()) {
			return;
		}
		double x = p.getX() - Lands.originX(st.epoch), z = p.getZ();
		if (p.getY() < 8 || Math.hypot(x, z) > Lands.RADIUS + 400) {
			Vec3 at = camp(level, st, p);
			p.stopRiding();
			p.teleportTo(level, at.x, at.y, at.z, 180, 0);
			p.resetFallDistance();
			p.displayClientMessage(Component.translatable("message.projecthero.battleworld.edge").withStyle(ChatFormatting.GREEN), true);
			return;
		}
		int land = Math.hypot(x, z) < 110 ? 4 : Lands.quarter(x, z);
		Integer before = LAND.put(p.getUUID(), land);
		if (before != null && before != land && land < 4) {
			p.displayClientMessage(Component.translatable("title.projecthero.battleworld.land." + Lands.NAMES[land]).withStyle(land == st.faction ? ChatFormatting.GREEN : ChatFormatting.RED), true);
		}
	}

	// ================================================================ using things

	static void used(ServerPlayer p, BlockPos pos, String part) {
		MinecraftServer server = p.server;
		BattleworldState st = BattleworldState.get(server);
		if (!st.closed || p.level().dimension() != ClosedWorld.BATTLEWORLD) {
			return;
		}
		double x = pos.getX() - Lands.originX(st.epoch), z = pos.getZ();
		boolean mine = Lands.CAMPS[st.faction].away(x, z) < 50;
		switch (part) {
			case "war", "supplies", "market" -> {
				if (mine) {
					CampNet.open(p, st, part);
				} else {
					p.displayClientMessage(Component.translatable("message.projecthero.battleworld.enemy_camp").withStyle(ChatFormatting.RED), true);
				}
			}
			case "pedestal" -> Sources.pedestal(p, st, pos);
			case "pit" -> WarSoldiers.pit(p, st, pos);
			case "lock" -> WarSoldiers.unlock(p, st, pos);
			case "catapult" -> War.catapult(p, st, pos);
			case "door" -> GodThrone.door(p, st);
			default -> {
			}
		}
	}

	// ================================================================ small helpers

	static BlockPos ground(ServerLevel level, double x, double z) {
		return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(x, 0, z));
	}

	public static void title(ServerPlayer p, Component title, Component sub) {
		p.connection.send(new ClientboundSetTitlesAnimationPacket(8, 50, 16));
		p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
		p.connection.send(new ClientboundSetTitleTextPacket(title));
	}

	/** To everybody in Battleworld and on the throne. */
	static void tell(MinecraftServer server, Component text) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (ClosedWorld.open(p.level().dimension())) {
				p.sendSystemMessage(text);
			}
		}
	}

	static void sound(MinecraftServer server, net.minecraft.sounds.SoundEvent s, float volume, float pitch) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (ClosedWorld.open(p.level().dimension())) {
				p.playNotifySound(s, net.minecraft.sounds.SoundSource.HOSTILE, volume, pitch);
			}
		}
	}

	static Component land(int land) {
		return Component.translatable("title.projecthero.battleworld.land." + Lands.NAMES[land]);
	}
}
