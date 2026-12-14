package com.projecthero.mod.arthur;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.arthur.network.StoneTrialPayload;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 (user: "you need to beat a minigame to pull it out of the stone"): the Trial of the Stone. Right-click the Sword in the
 * Stone with an empty hand and you grip the hilt; a Worthiness bar shows (client: {@code StoneTrialHud}) with a gold zone and a
 * marker sweeping back and forth. Right-click while the marker is in the gold: the sword rises a step out of the stone (block state
 * {@code rise}), the stone cracks and a chime rings. {@link #STEPS} hits in a row and the sword comes out ({@link ArthurItems#pull}:
 * the pillar of light and the bell, Caliburn). Each step the zone shrinks and the marker speeds up. A miss: the sword sinks back
 * with a dull clang, "Not yet.", and that player waits {@link #COOLDOWN} ticks. Walking away, taking damage, changing dimension or
 * standing still for {@link #IDLE} ticks lets go (no wait). One player at a time per stone. The server decides every press: the
 * client sends where it saw the marker, and the press counts if that matches the server's marker within the last {@link #LATENCY}
 * ticks (lag) and lies in the zone. {@code /projecthero power grant arthur} skips all of this.
 */
public final class StoneTrial {
	private StoneTrial() {
	}

	public static final int STEPS = 3;
	/** The gold zone's width (fraction of the bar) at each step. */
	static final float[] ZONE = { 0.26f, 0.19f, 0.13f };
	/** Ticks for the marker to cross the bar and come back, at each step. */
	static final int[] PERIOD = { 50, 40, 32 };
	public static final int COOLDOWN = 10 * 20;
	/** Ticks with no press before he lets go. */
	static final int IDLE = 30 * 20;
	/** How far from the stone's centre he may stand. */
	static final double REACH = 3.5;
	static final int LATENCY = 6;
	static final float SLACK = 0.08f;

	/** A player's attempt: the stone, the step, this step's zone and speed. */
	public static final class Attempt {
		final ResourceKey<Level> dim;
		public final BlockPos pos;
		public int step;
		public long stepStart;
		public float zone;
		public float width;
		public int period;
		long lastPress = Long.MIN_VALUE;

		Attempt(ResourceKey<Level> dim, BlockPos pos) {
			this.dim = dim;
			this.pos = pos.immutable();
		}
	}

	private static final Map<UUID, Attempt> ATTEMPTS = new HashMap<>();
	private static final Map<UUID, Long> COOLDOWNS = new HashMap<>();

	public static void initialize() {
		PayloadTypeRegistry.playS2C().register(StoneTrialPayload.TYPE, StoneTrialPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(StoneTrialPayload.Grip.TYPE, StoneTrialPayload.Grip.CODEC);
		PayloadTypeRegistry.playC2S().register(StoneTrialPayload.Press.TYPE, StoneTrialPayload.Press.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(StoneTrialPayload.Press.TYPE,
				(payload, context) -> context.server().execute(() -> press(context.player(), payload.marker())));
		ServerTickEvents.END_SERVER_TICK.register(StoneTrial::tick);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, dealt, blocked) -> {
			if (entity instanceof ServerPlayer p && dealt > 0f && ATTEMPTS.containsKey(p.getUUID())) {
				letGo(p, true);
			}
		});
	}

	/** Server stop / world switch ({@code ServerStateReset} through {@link ArthurMod#clearSessionState}). */
	public static void clear() {
		ATTEMPTS.clear();
		COOLDOWNS.clear();
	}

	/** The marker, 0..1 across the bar, {@code elapsed} ticks into a step with this period (there and back). Shared with the client. */
	public static float marker(double elapsed, int period) {
		double t = Math.floorMod((long) Math.floor(elapsed * 1000.0), (long) period * 1000L) / (period * 1000.0);
		return (float) (t < 0.5 ? t * 2.0 : 2.0 - t * 2.0);
	}

	public static Attempt attempt(ServerPlayer player) {
		return ATTEMPTS.get(player.getUUID());
	}

	public static boolean onCooldown(ServerPlayer player) {
		Long until = COOLDOWNS.get(player.getUUID());
		return until != null && player.serverLevel().getGameTime() < until;
	}

	/** Whether someone other than {@code player} is mid-attempt on this stone. */
	public static boolean busy(ServerPlayer player, BlockPos pos) {
		for (Map.Entry<UUID, Attempt> e : ATTEMPTS.entrySet()) {
			if (!e.getKey().equals(player.getUUID()) && e.getValue().pos.equals(pos) && e.getValue().dim == player.level().dimension()) {
				return true;
			}
		}
		return false;
	}

	/** Right-click on the stone (sword still in it): start the trial, or nothing if this player is already at it. */
	public static boolean use(ServerPlayer player, BlockPos pos) {
		Attempt a = ATTEMPTS.get(player.getUUID());
		if (a != null) {
			return false;
		}
		return start(player, pos);
	}

	/** Starts the trial at {@code pos}. False (with a line) if he can't try now. Public for the tests. */
	public static boolean start(ServerPlayer player, BlockPos pos) {
		ServerLevel level = player.serverLevel();
		BlockState state = level.getBlockState(pos);
		if (!state.is(ArthurItems.SWORD_IN_STONE) || state.getValue(ArthurItems.SwordInStoneBlock.PULLED)) {
			return false;
		}
		if (Arthur.hasPower(player)) {
			say(player, "message.projecthero.arthur.already");
			return false;
		}
		if (com.projecthero.mod.hero.ReleaseGate.hidesHero(Arthur.KEY)) {
			say(player, "message.projecthero.arthur.stone_refuses");
			return false;
		}
		if (com.projecthero.mod.hero.UniquePowers.refuse(player, Arthur.KEY)) {
			return false;
		}
		if (!player.getMainHandItem().isEmpty()) {
			say(player, "message.projecthero.arthur.stone_hands");
			return false;
		}
		if (busy(player, pos)) {
			say(player, "message.projecthero.arthur.stone_busy");
			return false;
		}
		if (onCooldown(player)) {
			long left = COOLDOWNS.get(player.getUUID()) - level.getGameTime();
			player.displayClientMessage(Component.translatable("message.projecthero.arthur.stone_wait", (left + 19) / 20).withStyle(ChatFormatting.GRAY), true);
			return false;
		}
		Attempt a = new Attempt(level.dimension(), pos);
		ATTEMPTS.put(player.getUUID(), a);
		newStep(player, a);
		Vec3 c = Vec3.atBottomCenterOf(pos);
		level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.8f, 0.7f);
		level.sendParticles(Arthur.dust(Arthur.GOLD, 1.0f), c.x, c.y + 1.4, c.z, 12, 0.1, 0.3, 0.1, 0.0);
		player.displayClientMessage(Component.translatable("message.projecthero.arthur.stone_grip").withStyle(ChatFormatting.GOLD), true);
		grip(player, a);
		return true;
	}

	private static void newStep(ServerPlayer player, Attempt a) {
		int i = Mth.clamp(a.step, 0, STEPS - 1);
		a.width = ZONE[i];
		a.period = PERIOD[i];
		float margin = a.width / 2f + 0.05f;
		a.zone = margin + player.getRandom().nextFloat() * (1f - 2f * margin);
		a.stepStart = player.serverLevel().getGameTime();
		sync(player, a, StoneTrialPayload.NONE);
	}

	/** A press from the client, {@code reported} being where it saw the marker. Public for the tests. */
	public static void press(ServerPlayer player, float reported) {
		Attempt a = ATTEMPTS.get(player.getUUID());
		if (a == null) {
			return;
		}
		long now = player.serverLevel().getGameTime();
		if (a.lastPress == now) {
			return;
		}
		a.lastPress = now;
		if (hit(a, now, reported)) {
			stepUp(player, a);
		} else {
			miss(player, a);
		}
	}

	/** The server's call on a press: the reported marker matches its own (within lag) and lies in the gold. */
	static boolean hit(Attempt a, long now, float reported) {
		if (Math.abs(reported - a.zone) > a.width / 2f) {
			return false;
		}
		for (int k = -2; k <= LATENCY; k++) {
			if (Math.abs(marker(now - k - a.stepStart, a.period) - reported) <= SLACK) {
				return true;
			}
		}
		return false;
	}

	private static void stepUp(ServerPlayer player, Attempt a) {
		ServerLevel level = player.serverLevel();
		a.step++;
		Vec3 c = Vec3.atBottomCenterOf(a.pos);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSSY_COBBLESTONE.defaultBlockState()), c.x, c.y + 0.55, c.z,
				18 + a.step * 6, 0.35, 0.05, 0.35, 0.1);
		level.playSound(null, a.pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.0f, 0.9f + a.step * 0.3f);
		level.playSound(null, a.pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.7f, 0.7f + a.step * 0.1f);
		if (a.step >= STEPS) {
			ATTEMPTS.remove(player.getUUID());
			setRise(level, a.pos, 0);
			sync(player, null, StoneTrialPayload.WON);
			grip(player, null);
			ArthurItems.pull(player, a.pos);
			return;
		}
		setRise(level, a.pos, a.step);
		level.sendParticles(Arthur.dust(Arthur.GOLD, 1.2f), c.x, c.y + 1.2 + a.step * 0.1, c.z, 10, 0.1, 0.4, 0.1, 0.0);
		a.lastPress = Long.MIN_VALUE;
		newStep(player, a);
		sync(player, a, StoneTrialPayload.HIT);
	}

	private static void miss(ServerPlayer player, Attempt a) {
		ServerLevel level = player.serverLevel();
		ATTEMPTS.remove(player.getUUID());
		setRise(level, a.pos, 0);
		COOLDOWNS.put(player.getUUID(), level.getGameTime() + COOLDOWN);
		level.playSound(null, a.pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5f, 0.5f);
		level.playSound(null, a.pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 1.0f, 0.6f);
		Vec3 c = Vec3.atBottomCenterOf(a.pos);
		level.sendParticles(ParticleTypes.SMOKE, c.x, c.y + 0.6, c.z, 8, 0.25, 0.05, 0.25, 0.01);
		player.displayClientMessage(Component.translatable("message.projecthero.arthur.stone_not_yet").withStyle(ChatFormatting.GRAY), true);
		sync(player, null, StoneTrialPayload.MISSED);
		grip(player, null);
	}

	/** Lets go without a wait: walked off, hurt, left, or idle. */
	static void letGo(ServerPlayer player, boolean tell) {
		Attempt a = ATTEMPTS.remove(player.getUUID());
		if (a == null) {
			return;
		}
		ServerLevel level = player.server.getLevel(a.dim);
		if (level != null) {
			setRise(level, a.pos, 0);
			level.playSound(null, a.pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.7f, 0.8f);
		}
		if (tell) {
			player.displayClientMessage(Component.translatable("message.projecthero.arthur.stone_let_go").withStyle(ChatFormatting.GRAY), true);
		}
		sync(player, null, StoneTrialPayload.NONE);
		grip(player, null);
	}

	private static void tick(MinecraftServer server) {
		if (ATTEMPTS.isEmpty()) {
			return;
		}
		for (Iterator<Map.Entry<UUID, Attempt>> it = ATTEMPTS.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Attempt> e = it.next();
			Attempt a = e.getValue();
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (p == null) {
				ServerLevel level = server.getLevel(a.dim);
				if (level != null) {
					setRise(level, a.pos, 0);
				}
				it.remove();
			}
		}
		for (ServerPlayer p : java.util.List.copyOf(server.getPlayerList().getPlayers())) {
			Attempt a = ATTEMPTS.get(p.getUUID());
			if (a == null) {
				continue;
			}
			BlockState state = p.serverLevel().getBlockState(a.pos);
			boolean stoneGone = !state.is(ArthurItems.SWORD_IN_STONE) || state.getValue(ArthurItems.SwordInStoneBlock.PULLED);
			if (!p.isAlive() || p.level().dimension() != a.dim || stoneGone || Arthur.hasPower(p)
					|| p.position().distanceTo(Vec3.atBottomCenterOf(a.pos)) > REACH
					|| p.serverLevel().getGameTime() - a.stepStart > IDLE) {
				letGo(p, p.isAlive() && !stoneGone);
			}
		}
	}

	private static void setRise(ServerLevel level, BlockPos pos, int rise) {
		BlockState state = level.getBlockState(pos);
		if (state.is(ArthurItems.SWORD_IN_STONE) && state.getValue(ArthurItems.SwordInStoneBlock.RISE) != rise) {
			level.setBlock(pos, state.setValue(ArthurItems.SwordInStoneBlock.RISE, Mth.clamp(rise, 0, STEPS - 1)), Block.UPDATE_CLIENTS);
		}
	}

	private static void sync(ServerPlayer player, Attempt a, int result) {
		if (player.connection == null) {
			return;
		}
		StoneTrialPayload payload = a == null
				? new StoneTrialPayload(false, BlockPos.ZERO, 0, 0f, 0f, 1, 0L, result)
				: new StoneTrialPayload(true, a.pos, a.step, a.zone, a.width, a.period, a.stepStart, result);
		if (ServerPlayNetworking.canSend(player, StoneTrialPayload.TYPE)) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	/** Tells him and everyone watching whether he holds the hilt (the two-handed grip pose). */
	private static void grip(ServerPlayer player, Attempt a) {
		StoneTrialPayload.Grip payload = new StoneTrialPayload.Grip(player.getId(), a != null, a == null ? BlockPos.ZERO : a.pos);
		if (player.connection != null && ServerPlayNetworking.canSend(player, StoneTrialPayload.Grip.TYPE)) {
			ServerPlayNetworking.send(player, payload);
		}
		for (ServerPlayer other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, StoneTrialPayload.Grip.TYPE)) {
				ServerPlayNetworking.send(other, payload);
			}
		}
	}

	private static void say(ServerPlayer player, String key) {
		player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY), true);
	}

	/**
	 * For the tests and the film: sets the current step's clock so the marker is in the middle of the gold now ({@code inZone}) or
	 * far from it, and returns that marker.
	 */
	public static float aim(ServerPlayer player, boolean inZone) {
		Attempt a = ATTEMPTS.get(player.getUUID());
		if (a == null) {
			return -1f;
		}
		float target = inZone ? a.zone : (a.zone > 0.5f ? a.zone - 0.4f : a.zone + 0.4f);
		long now = player.serverLevel().getGameTime();
		a.stepStart = now - Math.round(target * a.period / 2f);
		a.lastPress = Long.MIN_VALUE;
		sync(player, a, StoneTrialPayload.NONE);
		return marker(now - a.stepStart, a.period);
	}
}
