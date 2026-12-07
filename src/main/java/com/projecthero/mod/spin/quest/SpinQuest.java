package com.projecthero.mod.spin.quest;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.spin.Spin;
import com.projecthero.mod.spin.SpinConfig;
import com.projecthero.mod.spin.SpinSounds;
import com.projecthero.mod.spin.network.SpinFxPayload;
import com.projecthero.mod.spin.quest.entity.GyroHorseEntity;
import com.projecthero.mod.spin.quest.entity.QuestEntities;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the <b>Steel Ball Run</b>, the quest line that is the only survival way to the Spin (user-approved, see
 * {@code docs/SPIN_DESIGN.md}). A desert leatherworker's Entry Ticket starts it; six quests later Gyro hands over the Zeppeli Steel
 * Balls. This class owns the progress ({@link QuestState}) and quests 1-5; {@link GyroVisit} is Gyro's lesson, {@link SpinRace} the race
 * and {@link QuestHorses} the horse it was all done on. The player's own power is never touched until he uses the Steel Balls.
 *
 * <p>Quests 2, 3, 4 and 6 count on any saddled horse he tamed himself ({@link #ownHorse}), so losing one costs nothing.
 */
public final class SpinQuest {
	/** A ride being watched: where the horse was last tick, where it last stood, the fence it is over. */
	private static final class Ride {
		UUID horse;
		Vec3 last;
		Vec3 takeoff;
		BlockPos fence;
	}

	private static final Map<UUID, Ride> RIDES = new ConcurrentHashMap<>();

	private SpinQuest() {
	}

	public static void initialize() {
		QuestEntities.initialize();
		QuestNet.initialize();
		TicketTrade.initialize();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				tick(p);
			}
			GyroVisit.tickAll();
			SpinRace.tickAll();
			if (server.getTickCount() % 20 == 0) {
				QuestHorses.refreshAll(server);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof Enemy && source.getEntity() instanceof ServerPlayer p) {
				onKill(p);
			}
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			QuestHorses.onLoad(entity);
			if (entity instanceof ItemEntity item && item.getItem().is(QuestItems.PRACTICE_BALL)) {
				item.discard(); // lent, not given: a dropped one is gone (Gyro brings another)
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> QuestHorses.onUnload(entity));
		ServerLifecycleEvents.BEFORE_SAVE.register((server, flush, force) -> QuestHorses.refreshAll(server));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			SpinRace.stopAll();
			GyroVisit.stopAll();
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ServerPlayer p = handler.getPlayer();
			RIDES.remove(p.getUUID());
			SpinRace.cancel(p);
			GyroVisit.end(p.getUUID());
		});
		// a quest horse running off after a dismissal: its gear is saved already, nobody may take it off the body
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> QuestHorses.isQuestHorse(entity)
				&& entity.getTags().contains(SpinConfig.VALKYRIE_LEAVING_TAG) ? InteractionResult.FAIL : InteractionResult.PASS);
	}

	public static void clearSessionState() {
		RIDES.clear();
		GyroVisit.clearSessionState();
		SpinRace.clearSessionState();
	}

	// ---------------------------------------------------------------- the progress

	public static QuestState peek(Player p) {
		return p.getAttachedOrElse(ModAttachments.SPIN_QUEST, null);
	}

	private static QuestState state(ServerPlayer p) {
		return p.getAttachedOrCreate(ModAttachments.SPIN_QUEST);
	}

	/** The quest he is on (0 = no ticket yet, 7 = all done). Server only. */
	public static int stage(Player p) {
		QuestState s = peek(p);
		return s == null ? QuestConfig.NOT_STARTED : s.stage;
	}

	/** A ticket reached his inventory: quest 1 (once; a second ticket changes nothing). */
	public static void begin(ServerPlayer p) {
		if (stage(p) == QuestConfig.NOT_STARTED) {
			state(p).stage = QuestConfig.HORSE;
			p.displayClientMessage(Component.translatable("message.projecthero.spin_quest.started").withStyle(ChatFormatting.GOLD), false);
		}
	}

	/** The admin command: jump to a quest with its own count at zero (0 wipes everything, the quest horse included). */
	public static void setStage(ServerPlayer p, int stage) {
		SpinRace.cancel(p);
		GyroVisit.end(p.getUUID());
		QuestState s = new QuestState();
		s.stage = stage;
		s.wins = stage == QuestConfig.DONE ? 1 : 0;
		p.setAttached(ModAttachments.SPIN_QUEST, s);
		if (stage == QuestConfig.NOT_STARTED) {
			QuestHorses.forgetHorse(p);
		}
		if (stage != QuestConfig.RECTANGLE) {
			QuestItems.takePracticeBalls(p);
		}
	}

	/** The quest he is on is done: the next one, with a fanfare. */
	static void advance(ServerPlayer p) {
		QuestState s = state(p);
		int done = s.stage;
		s.stage = done + 1;
		p.displayClientMessage(Component.translatable("message.projecthero.spin_quest.done", Component.translatable("projecthero.spin_quest.q" + done))
				.withStyle(ChatFormatting.GOLD), false);
		if (s.stage <= QuestConfig.RACE) {
			p.displayClientMessage(Component.translatable("message.projecthero.spin_quest.next", Component.translatable("projecthero.spin_quest.q" + s.stage),
					Component.translatable("projecthero.spin_quest.q" + s.stage + ".goal")).withStyle(ChatFormatting.YELLOW), false);
		}
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.2f);
		if (s.stage == QuestConfig.RECTANGLE && !GyroVisit.call(p)) {
			say(p, "gyro_wait");
		}
	}

	private static void progress(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.spin_quest." + key, args).withStyle(ChatFormatting.GOLD), true);
	}

	/** A line from Gyro in chat. */
	static void say(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.spin_quest.gyro",
				Component.translatable("message.projecthero.spin_quest." + key, args).withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.GREEN), false);
	}

	/** The quest screen's numbers to its owner ({@code open}: show the screen). */
	public static void sendInfo(ServerPlayer p, boolean open) {
		QuestState s = state(p);
		Horse horse = ownHorse(p);
		QuestNet.send(p, new QuestNet.Info(open, s.stage, (int) s.distance, s.biomes.size(), s.fences, s.kills, s.perfects,
				horse == null ? "" : horse.getDisplayName().getString(200), SpinRace.has(p), Spin.hasPower(p)));
	}

	/** The quest screen's button. */
	static void action(ServerPlayer p, int action) {
		int stage = stage(p);
		if (stage == QuestConfig.NOT_STARTED) {
			return;
		}
		if (action == QuestNet.Action.QUIT) {
			SpinRace.quit(p);
		} else if (action == QuestNet.Action.GYRO && p.isAlive() && !p.isSpectator()) {
			if (stage == QuestConfig.RECTANGLE) {
				if (!GyroVisit.call(p)) {
					progress(p, "no_room");
				}
			} else if (stage >= QuestConfig.RACE) {
				SpinRace.request(p);
			}
		}
		sendInfo(p, false);
	}

	// ---------------------------------------------------------------- the horse

	/** Valkyrie and Slow Dancer come from powers: nobody tamed them. */
	private static boolean summoned(Horse h) {
		if (h instanceof GyroHorseEntity || h.getTags().contains(SpinConfig.VALKYRIE_TAG)) {
			return true;
		}
		return h.getCustomName() != null && h.getCustomName().getContents() instanceof TranslatableContents t
				&& (t.getKey().equals("entity.projecthero.slow_dancer") || t.getKey().equals("entity.projecthero.valkyrie"));
	}

	/** The saddled horse he is riding, if he tamed it himself (null otherwise). */
	public static Horse ownHorse(ServerPlayer p) {
		return p.getVehicle() instanceof Horse h && h.isAlive() && h.isTamed() && h.isSaddled() && p.getUUID().equals(h.getOwnerUUID()) && !h.isPassenger()
				&& !summoned(h) ? h : null;
	}

	// ---------------------------------------------------------------- quests 1-4

	public static void tick(ServerPlayer p) {
		int stage = stage(p);
		Horse h = stage < QuestConfig.HORSE || stage > QuestConfig.FENCES || p.isSpectator() ? null : ownHorse(p);
		if (h == null) {
			RIDES.remove(p.getUUID());
			return;
		}
		if (stage == QuestConfig.HORSE) {
			advance(p);
			return;
		}
		Ride r = RIDES.computeIfAbsent(p.getUUID(), k -> new Ride());
		Vec3 at = h.position();
		if (r.last == null || !h.getUUID().equals(r.horse) || at.distanceTo(r.last) > QuestConfig.MAX_STEP) {
			r.horse = h.getUUID();
			r.takeoff = null;
			r.fence = null;
		} else if (stage == QuestConfig.RIDE) {
			ride(p, h, at.subtract(r.last).horizontalDistance());
		} else {
			jump(p, h, r, at);
		}
		r.last = at;
	}

	private static void ride(ServerPlayer p, Horse h, double moved) {
		if (moved < 0.01) {
			return;
		}
		QuestState s = state(p);
		int before = (int) (s.distance / 100);
		int biomes = s.biomes.size();
		s.distance = Math.min(QuestConfig.RIDE_BLOCKS, s.distance + moved);
		if (biomes < QuestConfig.RIDE_BIOMES) {
			p.level().getBiome(h.blockPosition()).unwrapKey().map(k -> k.location().toString()).filter(b -> !s.biomes.contains(b))
					.ifPresent(s.biomes::add);
		}
		if (s.distance >= QuestConfig.RIDE_BLOCKS && s.biomes.size() >= QuestConfig.RIDE_BIOMES) {
			advance(p);
		} else if ((int) (s.distance / 100) != before || s.biomes.size() != biomes) {
			progress(p, "ride", (int) s.distance, QuestConfig.RIDE_BLOCKS, s.biomes.size(), QuestConfig.RIDE_BIOMES);
		}
	}

	private static boolean isFence(BlockState b) {
		return b.is(BlockTags.FENCES) || b.is(BlockTags.WALLS) || b.getBlock() instanceof FenceGateBlock && !b.getValue(FenceGateBlock.OPEN);
	}

	/** A jump counts when the horse leaves the ground below the fence's top, passes over it and lands on its far side. */
	private static void jump(ServerPlayer p, Horse h, Ride r, Vec3 at) {
		ServerLevel level = p.serverLevel();
		boolean grounded = h.isInWater() || level.getBlockCollisions(h, h.getBoundingBox().move(0, -0.06, 0)).iterator().hasNext();
		BlockPos rail = grounded ? railUnder(level, h, at) : null;
		if (rail != null && r.takeoff != null) { // hooves on the top rail: still the same jump
			r.fence = rail;
			return;
		}
		if (!grounded) {
			if (r.takeoff != null && r.fence == null) {
				r.fence = fenceUnder(level, r.last, at);
			}
			return;
		}
		if (r.takeoff != null && r.fence != null) {
			Vec3 way = at.subtract(r.takeoff).multiply(1, 0, 1);
			Vec3 to = Vec3.atBottomCenterOf(r.fence).subtract(r.takeoff).multiply(1, 0, 1);
			double along = way.lengthSqr() < 1.0e-4 ? -1 : to.dot(way) / way.lengthSqr();
			if (along > 0 && along < 1 && r.takeoff.y < r.fence.getY() + 0.95 && at.y < r.fence.getY() + 0.95) {
				countFence(p, r.fence);
			}
		}
		r.takeoff = at;
		r.fence = null;
	}

	/** The fence whose top the horse stands on or brushes, or null. */
	private static BlockPos railUnder(ServerLevel level, Horse h, Vec3 at) {
		var box = h.getBoundingBox();
		int y = (int) Math.floor(at.y - 1.4);
		if (Math.abs(y + 1.5 - at.y) > 0.1) {
			return null;
		}
		for (BlockPos q : BlockPos.betweenClosed((int) Math.floor(box.minX), y, (int) Math.floor(box.minZ), (int) Math.floor(box.maxX), y,
				(int) Math.floor(box.maxZ))) {
			if (isFence(level.getBlockState(q))) {
				return q.immutable();
			}
		}
		return null;
	}

	private static BlockPos fenceUnder(ServerLevel level, Vec3 from, Vec3 to) {
		int steps = Math.max(1, (int) Math.ceil(from.distanceTo(to) / 0.4));
		for (int i = 0; i <= steps; i++) {
			BlockPos feet = BlockPos.containing(from.lerp(to, i / (double) steps));
			for (int down = 0; down <= 2; down++) {
				BlockPos q = feet.below(down);
				if (isFence(level.getBlockState(q))) {
					return q;
				}
			}
		}
		return null;
	}

	private static void countFence(ServerPlayer p, BlockPos fence) {
		QuestState s = state(p);
		for (long l : s.lastFences) {
			if (Math.sqrt(BlockPos.of(l).distSqr(fence)) < QuestConfig.FENCE_APART) {
				progress(p, "same_fence");
				return;
			}
		}
		s.lastFences.add(fence.asLong());
		while (s.lastFences.size() > QuestConfig.FENCE_MEMORY) {
			s.lastFences.remove(0);
		}
		s.fences++;
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5f, 1.2f);
		if (s.fences >= QuestConfig.FENCES_GOAL) {
			advance(p);
		} else {
			progress(p, "fences", s.fences, QuestConfig.FENCES_GOAL);
		}
	}

	static void onKill(ServerPlayer p) {
		if (stage(p) != QuestConfig.SADDLE_FIGHT || ownHorse(p) == null) {
			return;
		}
		QuestState s = state(p);
		s.kills++;
		if (s.kills >= QuestConfig.KILLS_GOAL) {
			advance(p);
		} else {
			progress(p, "kills", s.kills, QuestConfig.KILLS_GOAL);
		}
	}

	// ---------------------------------------------------------------- quest 5: the practice ball

	public static void lendBall(ServerPlayer p) {
		if (stage(p) != QuestConfig.RECTANGLE || QuestItems.hasPracticeBall(p)) {
			return;
		}
		ItemStack ball = QuestItems.bound(QuestItems.PRACTICE_BALL, p);
		if (p.getMainHandItem().isEmpty()) {
			p.setItemInHand(InteractionHand.MAIN_HAND, ball);
		} else if (!p.getInventory().add(ball)) {
			say(p, "full_pack");
		}
	}

	/** The practice ball let go after {@code held} ticks. Same close time and same Perfect window as the Golden Spin. */
	public static boolean practice(ServerPlayer p, int held) {
		if (stage(p) != QuestConfig.RECTANGLE) {
			return false;
		}
		boolean perfect = Spin.isPerfect(held, Spin.chargeTicksFor(p));
		p.getCooldowns().addCooldown(QuestItems.PRACTICE_BALL, 10);
		QuestNet.send(p, new SpinFxPayload(SpinFxPayload.PERFECT, -1, p.position(), Vec3.ZERO, 0, perfect, new int[0]));
		if (!perfect) {
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.5f, 0.9f);
			return false;
		}
		Vec3 from = Spin.handPos(p);
		SpinFxPayload line = new SpinFxPayload(SpinFxPayload.GOLDEN_LINE, -1, from, from.add(p.getViewVector(1f).scale(20)), 10, true, new int[0]);
		for (ServerPlayer near : p.serverLevel().players()) {
			if (near.distanceToSqr(p) < 64 * 64) {
				QuestNet.send(near, line); // light only: it hits nothing
			}
		}
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SpinSounds.GOLDEN_RELEASE, SoundSource.PLAYERS, 0.8f, 1.25f);
		QuestState s = state(p);
		s.perfects++;
		if (s.perfects >= QuestConfig.PERFECTS_GOAL) {
			QuestItems.takePracticeBalls(p);
			say(p, "lesson_over");
			advance(p);
			GyroVisit.leave(p.getUUID());
		} else {
			progress(p, "perfects", s.perfects, QuestConfig.PERFECTS_GOAL);
		}
		return true;
	}

	// ---------------------------------------------------------------- quest 6: the prize

	/** He beat Gyro on {@code horse}. The Steel Balls are his (only he can use them); a Spin user gets none, but the horse counts. */
	static void won(ServerPlayer p, AbstractHorse horse) {
		state(p).wins++;
		if (!QuestHorses.has(p)) {
			QuestHorses.bind(p, horse);
		}
		if (stage(p) == QuestConfig.RACE) {
			advance(p);
		}
		if (Spin.hasPower(p)) {
			say(p, "won_spin");
			return;
		}
		say(p, "won");
		ItemStack prize = QuestItems.bound(com.projecthero.mod.spin.SpinItems.ZEPPELI_STEEL_BALLS, p);
		if (!p.getInventory().add(prize)) {
			ItemEntity drop = p.drop(prize, false);
			if (drop != null) {
				drop.setNoPickUpDelay();
				drop.setTarget(p.getUUID());
			}
		}
	}

	// ---------------------------------------------------------------- the command

	/** {@code /projecthero power tune spin quest (set <0-7> | complete | reset)}. */
	public static LiteralArgumentBuilder<CommandSourceStack> command() {
		return Commands.literal("quest")
				.then(Commands.literal("set").then(Commands.argument("stage", IntegerArgumentType.integer(0, QuestConfig.DONE))
						.executes(c -> command(c.getSource(), IntegerArgumentType.getInteger(c, "stage")))))
				.then(Commands.literal("complete").executes(c -> command(c.getSource(),
						Math.min(QuestConfig.DONE, stage(c.getSource().getPlayerOrException()) + 1))))
				.then(Commands.literal("reset").executes(c -> command(c.getSource(), QuestConfig.NOT_STARTED)));
	}

	private static int command(CommandSourceStack source, int stage) throws CommandSyntaxException {
		setStage(source.getPlayerOrException(), stage);
		source.sendSuccess(() -> Component.literal("Steel Ball Run: " + (stage == 0 ? "reset" : stage == QuestConfig.DONE ? "finished" : "on quest " + stage)),
				false);
		return 1;
	}
}
