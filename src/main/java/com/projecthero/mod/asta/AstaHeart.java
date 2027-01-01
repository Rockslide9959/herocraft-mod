package com.projecthero.mod.asta;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.asta.data.AstaAttachments;
import com.projecthero.mod.asta.data.AstaState;
import com.projecthero.mod.asta.entity.GrimoireDevil;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 the Inner Devil fight: once Asta has spent 30 minutes in the evolved Black Form (v0.18.8, {@link AstaUnlocks#heartOpen}),
 * picking Devil Union on the H wheel pulls him
 * into a dark arena inside himself ({@code projecthero:asta_heart}, one slot per player {@link #SLOT_SPACING} blocks apart along X) to
 * face the Devil in his grimoire ({@link GrimoireDevil} with {@code inner = true}).
 * <ul>
 *   <li>Win: Devil Union unlocks and he is sent back where he stood, where the Union cutscene plays (v0.18.8, {@link AstaScenes#union}).</li>
 *   <li>Lose (he would have died): the death is cancelled, he goes home at half health and may try again after
 *   {@link AstaConfig#HEART_RETRY} ticks. Logging off or a crash mid-fight sends him home on his next join, also as a loss.</li>
 * </ul>
 * Where he came from lives in {@link AstaAttachments#HEART_RETURN} ("dimension|x|y|z") so a restart never strands him.
 */
public final class AstaHeart {
	public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, ProjectHeroMod.id("asta_heart"));
	public static final int SLOT_SPACING = 1000, FLOOR_Y = 64, RADIUS = 14;

	private record Session(UUID player, int slot, UUID devil) {
	}

	private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

	private AstaHeart() {
	}

	public static void clearSessionState() {
		SESSIONS.clear();
	}

	public static boolean inSession(ServerPlayer player) {
		return SESSIONS.containsKey(player.getUUID());
	}

	static void initialize() {
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer p && SESSIONS.containsKey(p.getUUID())) {
				p.setHealth(Math.max(1f, p.getMaxHealth() * 0.5f));
				lose(p);
				return false;
			}
			return true;
		});
		ServerTickEvents.END_SERVER_TICK.register(AstaHeart::tick);
	}

	private static int freeSlot() {
		for (int i = 0;; i++) {
			int n = i;
			if (SESSIONS.values().stream().noneMatch(s -> s.slot == n)) {
				return i;
			}
		}
	}

	public static BlockPos origin(int slot) {
		return new BlockPos(slot * SLOT_SPACING, FLOOR_Y, 0);
	}

	/** Pulls him into the arena and wakes the Devil inside. False if he can't go (already there, a captive, no dimension). */
	public static boolean begin(ServerPlayer player) {
		if (SESSIONS.containsKey(player.getUUID()) || player.level().dimension() == DIMENSION) {
			return false;
		}
		if (com.projecthero.mod.space.mars.api.MarsTrials.captive(player)) {
			return false;
		}
		MinecraftServer server = player.getServer();
		ServerLevel heart = server == null ? null : server.getLevel(DIMENSION);
		if (heart == null) {
			return false;
		}
		ServerLevel home = player.serverLevel();
		player.stopRiding();
		player.ejectPassengers();
		player.setAttached(AstaAttachments.HEART_RETURN,
				home.dimension().location() + "|" + player.getX() + "|" + player.getY() + "|" + player.getZ());
		int slot = freeSlot();
		BlockPos o = origin(slot);
		buildArena(heart, o);
		GrimoireDevil devil = AstaItems.GRIMOIRE_DEVIL.create(heart);
		UUID devilId = null;
		if (devil != null) {
			devil.moveTo(o.getX() + 0.5, o.getY() + 1, o.getZ() - 9.5, 0f, 0f);
			devil.finalizeSpawn(heart, heart.getCurrentDifficultyAt(o), MobSpawnType.EVENT, null);
			devil.bind(player.getUUID(), null, true);
			devil.setPersistenceRequired();
			heart.addFreshEntity(devil);
			devilId = devil.getUUID();
		}
		SESSIONS.put(player.getUUID(), new Session(player.getUUID(), slot, devilId));
		player.teleportTo(heart, o.getX() + 0.5, o.getY() + 1, o.getZ() + 9.5, 180f, 0f);
		player.fallDistance = 0f;
		player.setDeltaMovement(Vec3.ZERO);
		if (devil != null) {
			devil.setTarget(player);
		}
		heart.playSound(null, o, SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 2.0f, 0.5f);
		player.displayClientMessage(Component.translatable("message.projecthero.asta.heart.enter").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), false);
		return true;
	}

	/** A round black arena under a red-black sky, ringed by broken pillars; rebuilt fresh for every visit. Nothing outside the slot. */
	static void buildArena(ServerLevel level, BlockPos o) {
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState floor = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
		BlockState crack = Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
		BlockState rim = Blocks.CRYING_OBSIDIAN.defaultBlockState();
		BlockState pillar = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
		BlockState barrier = Blocks.BARRIER.defaultBlockState();
		int flags = Block.UPDATE_CLIENTS;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int r = RADIUS;
		for (int x = -r - 2; x <= r + 2; x++) {
			for (int z = -r - 2; z <= r + 2; z++) {
				double d = Math.sqrt(x * x + z * z);
				for (int y = -1; y <= 16; y++) {
					BlockState s = air;
					if (d <= r + 0.5) {
						if (y == -1) {
							s = Blocks.BLACKSTONE.defaultBlockState();
						} else if (y == 0) {
							s = d > r - 0.6 ? rim : ((x * 7 + z * 13) & 7) == 0 ? crack : floor;
						}
					} else if (d <= r + 1.6 && y >= 0 && y <= 15) {
						s = barrier; // an invisible wall: nobody walks off the edge of his own heart
					}
					level.setBlock(p.set(o.getX() + x, o.getY() + y, o.getZ() + z), s, flags);
				}
			}
		}
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4 + Math.PI / 8;
			int px = (int) Math.round(Math.cos(a) * (r - 2)), pz = (int) Math.round(Math.sin(a) * (r - 2));
			int h = 3 + (i * 5) % 5;
			for (int y = 1; y <= h; y++) {
				level.setBlock(p.set(o.getX() + px, o.getY() + y, o.getZ() + pz), pillar, flags);
			}
			level.setBlock(p.set(o.getX() + px, o.getY() + h + 1, o.getZ() + pz), Blocks.SOUL_LANTERN.defaultBlockState(), flags);
		}
		for (int[] l : new int[][] {{0, 0}, {6, 6}, {-6, 6}, {6, -6}, {-6, -6}}) {
			level.setBlock(p.set(o.getX() + l[0], o.getY() + 6, o.getZ() + l[1]), Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 9), flags);
		}
	}

	/** He beat the Devil inside: Devil Union unlocks and he goes home. */
	public static void win(ServerPlayer player) {
		Session s = SESSIONS.remove(player.getUUID());
		Asta.unlockDevilUnion(player); // his at once; the scene below is the moment
		player.displayClientMessage(Component.translatable("message.projecthero.asta.heart.win").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), false);
		returnHome(player);
		cleanup(player.getServer(), s);
		// v0.18.8: the Union cutscene once he's home and the world has loaded round him
		AstaMoves.at(player, 20, AstaScenes::union);
	}

	/** The Devil won (or he left): home at half health, retry later. */
	public static void lose(ServerPlayer player) {
		Session s = SESSIONS.remove(player.getUUID());
		if (!com.projecthero.mod.hero.ReleaseGate.hidesHero(Asta.KEY)) { // v0.18.11: held back -- he is only sent home, his save stays
			AstaState n = Asta.state(player).copy();
			n.heartReadyAt = player.level().getGameTime() + AstaConfig.HEART_RETRY;
			Asta.save(player, n);
			player.displayClientMessage(Component.translatable("message.projecthero.asta.heart.lose").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), false);
		}
		returnHome(player);
		cleanup(player.getServer(), s);
	}

	private static void cleanup(MinecraftServer server, Session s) {
		if (server == null || s == null || s.devil == null) {
			return;
		}
		ServerLevel heart = server.getLevel(DIMENSION);
		Entity e = heart == null ? null : heart.getEntity(s.devil);
		if (e != null && e.isAlive()) {
			e.discard();
		}
	}

	/** Sends him back to the saved spot (or world spawn) and clears the save. */
	public static void returnHome(ServerPlayer player) {
		MinecraftServer server = player.getServer();
		if (server == null) {
			return;
		}
		String saved = player.getAttachedOrElse(AstaAttachments.HEART_RETURN, "");
		player.removeAttached(AstaAttachments.HEART_RETURN);
		ServerLevel level = null;
		Vec3 at = null;
		String[] parts = saved.split("\\|");
		if (parts.length == 4) {
			ResourceLocation id = ResourceLocation.tryParse(parts[0]);
			level = id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
			try {
				at = new Vec3(Double.parseDouble(parts[1]), Double.parseDouble(parts[2]), Double.parseDouble(parts[3]));
			} catch (NumberFormatException ignored) {
				at = null;
			}
		}
		if (level == null || level.dimension() == DIMENSION || at == null) {
			level = server.overworld();
			BlockPos sp = level.getSharedSpawnPos();
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sp.getX(), sp.getZ());
			at = new Vec3(sp.getX() + 0.5, Math.max(y, level.getMinBuildHeight() + 1), sp.getZ() + 0.5);
		}
		if (player.level().dimension() == DIMENSION || !saved.isEmpty()) {
			player.teleportTo(level, at.x, at.y, at.z, player.getYRot(), player.getXRot());
		}
		player.fallDistance = 0f;
		player.setDeltaMovement(Vec3.ZERO);
		player.clearFire();
		level.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.5f, 0.6f);
	}

	/** Join: a fight left behind by a crash or log-off counts as a loss. */
	public static void onJoin(ServerPlayer player) {
		String saved = player.getAttachedOrElse(AstaAttachments.HEART_RETURN, "");
		if (!SESSIONS.containsKey(player.getUUID()) && (!saved.isEmpty() || player.level().dimension() == DIMENSION)) {
			lose(player);
		}
	}

	public static void onDisconnect(ServerPlayer player) {
		Session s = SESSIONS.remove(player.getUUID());
		cleanup(player.getServer(), s);
	}

	private static void tick(MinecraftServer server) {
		if (SESSIONS.isEmpty() || server.getTickCount() % 10 != 0) {
			return;
		}
		for (Session s : SESSIONS.values()) {
			ServerPlayer p = server.getPlayerList().getPlayer(s.player);
			if (p == null) {
				SESSIONS.remove(s.player);
				cleanup(server, s);
			} else if (p.level().dimension() != DIMENSION) {
				// he left by other means (a command): the fight is off, no penalty
				SESSIONS.remove(s.player);
				p.removeAttached(AstaAttachments.HEART_RETURN);
				cleanup(server, s);
			}
		}
	}
}
