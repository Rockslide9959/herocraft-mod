package com.projecthero.mod.dinocharge.trial;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.dinocharge.DinoCharge;
import com.projecthero.mod.dinocharge.DinoChargeEntities;
import com.projecthero.mod.dinocharge.DinoChargeItems;
import com.projecthero.mod.dinocharge.entity.VivixEntity;
import com.projecthero.mod.dinocharge.temple.DinoTempleWorldgen;
import com.projecthero.mod.dinocharge.temple.EnergemAltarBlock;
import com.projecthero.mod.dinocharge.temple.EnergemAltarBlockEntity;
import com.projecthero.mod.event.EventBossBar;
import com.projecthero.mod.hero.UniquePowers;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.Rangers;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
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
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * v0.18.2 (user: "bonding with the energem player must pass a hard minigame and then do a quest like protecting a certain
 * villager or something for a certain amount of time"): the Energem Trial at a temple's altar.
 *
 * <ol>
 * <li>Right-click the altar ({@link #tryStart}): the Energem Resonance screen opens (client {@code ResonanceScreen}). Three
 * lost runs and the Energem goes dark for 5 minutes.</li>
 * <li>Won: the Keeper's Messenger steps out at the temple's doorway. Keep them alive {@link #QUEST_TICKS} (3 minutes) through
 * three Vivix waves (4 / 6 / 8, the last with a Brute). A boss bar shows the time left and the Messenger's health.</li>
 * <li>The Messenger lives: the Energem bonds ({@link Miraculous#grant}, or a bonded Energem item if the grant is refused),
 * and the altar goes empty for good. The Messenger dies, or the player dies, leaves or goes more than 48 blocks away: the
 * trial fails, and that player can try again after 2 minutes.</li>
 * </ol>
 * One trial per altar at a time. Squadmates can fight; only the player who started it bonds.
 */
public final class EnergemTrial {
	public static final int QUEST_TICKS = 3 * 60 * 20;
	public static final int[] WAVE_AT = { 40, 60 * 20, 120 * 20 };
	public static final int[] WAVE_SIZE = { 4, 6, 8 };
	public static final int RETRY_TICKS = 2 * 60 * 20;
	public static final double LEASH = 48.0;
	/** The fastest a real 8-hit Resonance run can be won (anything quicker is not a real run). */
	public static final int MIN_GAME_TICKS = 50;
	/** The Messenger's health (they also heal slowly, Regeneration I, through the quest). */
	public static final double MESSENGER_HEALTH = 100.0;

	private record Pending(ResourceKey<Level> dim, BlockPos altar, long openedAt) {
	}

	/** One running quest. */
	public static final class Quest {
		final UUID player;
		final ResourceKey<Level> dim;
		final BlockPos altar;
		final Energem ranger;
		final UUID messenger;
		final List<UUID> vivix = new ArrayList<>();
		final EventBossBar bar = new EventBossBar(UUID.randomUUID(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS, false);
		int age;
		int wave;

		Quest(UUID player, ResourceKey<Level> dim, BlockPos altar, Energem ranger, UUID messenger) {
			this.player = player;
			this.dim = dim;
			this.altar = altar;
			this.ranger = ranger;
			this.messenger = messenger;
		}

		public int age() {
			return age;
		}

		public int wave() {
			return wave;
		}
	}

	private static final Map<UUID, Pending> PENDING = new HashMap<>();
	private static final Map<UUID, Quest> QUESTS = new HashMap<>();
	private static final Map<UUID, Long> RETRY_AT = new HashMap<>();

	private EnergemTrial() {
	}

	public static void initialize() {
		PayloadTypeRegistry.playS2C().register(ResonancePayloads.Open.TYPE, ResonancePayloads.Open.CODEC);
		PayloadTypeRegistry.playC2S().register(ResonancePayloads.Result.TYPE, ResonancePayloads.Result.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ResonancePayloads.Result.TYPE,
				(payload, context) -> context.server().execute(() -> onResult(context.player(), payload)));
		ServerTickEvents.END_SERVER_TICK.register(EnergemTrial::tick);
	}

	public static void clearSessionState() {
		for (Quest q : QUESTS.values()) {
			q.bar.clear();
		}
		PENDING.clear();
		QUESTS.clear();
		RETRY_AT.clear();
	}

	// ---------------------------------------------------------------- reads (tests, HUD)

	public static @Nullable Quest questOf(ServerPlayer player) {
		return QUESTS.get(player.getUUID());
	}

	public static boolean pending(ServerPlayer player) {
		return PENDING.containsKey(player.getUUID());
	}

	private static boolean busy(ResourceKey<Level> dim, BlockPos altar, UUID except) {
		for (Map.Entry<UUID, Quest> e : QUESTS.entrySet()) {
			if (!e.getKey().equals(except) && e.getValue().dim.equals(dim) && e.getValue().altar.equals(altar)) {
				return true;
			}
		}
		for (Map.Entry<UUID, Pending> e : PENDING.entrySet()) {
			if (!e.getKey().equals(except) && e.getValue().dim.equals(dim) && e.getValue().altar.equals(altar)) {
				return true;
			}
		}
		return false;
	}

	private static void say(ServerPlayer p, String key, ChatFormatting colour, Object... args) {
		p.displayClientMessage(Component.translatable(key, args).withStyle(colour), true);
	}

	// ---------------------------------------------------------------- part 1: the minigame

	/** Right-click on an altar. */
	public static void tryStart(ServerPlayer p, BlockPos altar) {
		ServerLevel level = p.serverLevel();
		BlockState state = level.getBlockState(altar);
		if (!(state.getBlock() instanceof EnergemAltarBlock)) {
			return;
		}
		int phase = state.getValue(EnergemAltarBlock.PHASE);
		if (phase == EnergemAltarBlock.EMPTY) {
			say(p, "message.projecthero.dinocharge.trial.empty", ChatFormatting.GRAY);
			return;
		}
		if (phase == EnergemAltarBlock.DARK) {
			long left = level.getBlockEntity(altar) instanceof EnergemAltarBlockEntity be ? be.darkUntil() - level.getGameTime() : 0L;
			say(p, "message.projecthero.dinocharge.trial.dark", ChatFormatting.DARK_GRAY, Math.max(1, (int) Math.ceil(left / 20.0)));
			return;
		}
		if (QUESTS.containsKey(p.getUUID())) {
			return;
		}
		if (DinoCharge.ranger(p) != null) {
			say(p, "message.projecthero.dinocharge.trial.already", ChatFormatting.GRAY);
			return;
		}
		Long retry = RETRY_AT.get(p.getUUID());
		if (retry != null && retry > level.getGameTime()) {
			say(p, "message.projecthero.dinocharge.trial.retry", ChatFormatting.GRAY, (int) Math.ceil((retry - level.getGameTime()) / 20.0));
			return;
		}
		if (busy(level.dimension(), altar, p.getUUID())) {
			say(p, "message.projecthero.dinocharge.trial.busy", ChatFormatting.GRAY);
			return;
		}
		// unique powers: an altar never offers an Energem someone else already holds
		state = reroll(p, level, altar, state);
		if (state == null) {
			say(p, "message.projecthero.dinocharge.trial.all_taken", ChatFormatting.GRAY);
			return;
		}
		PENDING.put(p.getUUID(), new Pending(level.dimension(), altar.immutable(), level.getGameTime()));
		level.playSound(null, altar, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1f, 0.8f);
		ServerPlayNetworking.send(p, new ResonancePayloads.Open(altar, DinoTempleWorldgen.colorOf(state)));
	}

	private static @Nullable BlockState reroll(ServerPlayer p, ServerLevel level, BlockPos altar, BlockState state) {
		Energem k = DinoTempleWorldgen.rangerOf(state);
		if (UniquePowers.blockingHolder(p, k.heroKey) == null) {
			return state;
		}
		List<Energem> free = new ArrayList<>();
		for (Energem o : DinoTempleWorldgen.order()) {
			if (UniquePowers.blockingHolder(p, o.heroKey) == null) {
				free.add(o);
			}
		}
		if (free.isEmpty()) {
			return null;
		}
		BlockState next = state.setValue(EnergemAltarBlock.COLOR, DinoTempleWorldgen.indexOf(free.get(level.random.nextInt(free.size()))));
		level.setBlock(altar, next, 3);
		return next;
	}

	static void onResult(ServerPlayer p, ResonancePayloads.Result r) {
		Pending pend = PENDING.remove(p.getUUID());
		if (pend == null || !pend.altar.equals(r.pos()) || !pend.dim.equals(p.level().dimension())) {
			return;
		}
		ServerLevel level = p.serverLevel();
		if (!(level.getBlockEntity(pend.altar) instanceof EnergemAltarBlockEntity be)) {
			return;
		}
		boolean fair = level.getGameTime() - pend.openedAt >= MIN_GAME_TICKS && p.distanceToSqr(pend.altar.getCenter()) <= 12 * 12;
		if (!r.success() || !fair) {
			int runs = Math.max(0, Math.min(EnergemAltarBlockEntity.FAILS_TO_DARK, r.failedRuns()));
			boolean dark = false;
			for (int i = 0; i < runs && !dark; i++) {
				dark = be.fail(level);
			}
			if (dark) {
				level.playSound(null, pend.altar, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1f, 0.6f);
				say(p, "message.projecthero.dinocharge.trial.went_dark", ChatFormatting.DARK_GRAY);
			}
			return;
		}
		startQuest(p, level, pend.altar, DinoTempleWorldgen.rangerOf(level.getBlockState(pend.altar)), be);
	}

	// ---------------------------------------------------------------- part 2: the Messenger

	/** Starts the Messenger quest (also the gametests' / commands' way in, skipping the minigame). */
	public static @Nullable Quest startQuest(ServerPlayer p, ServerLevel level, BlockPos altar, Energem ranger, @Nullable EnergemAltarBlockEntity be) {
		BlockPos spot = be != null && be.entrance() != null ? surface(level, be.entrance()) : open(level, altar.south(2));
		Villager m = EntityType.VILLAGER.create(level);
		if (m == null) {
			return null;
		}
		m.setVillagerData(m.getVillagerData().setType(VillagerType.DESERT).setProfession(VillagerProfession.CLERIC).setLevel(5));
		m.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0f, 0f);
		m.setCustomName(Component.translatable("entity.projecthero.messenger").withStyle(ChatFormatting.GOLD));
		m.setCustomNameVisible(true);
		m.setNoAi(true);
		m.setPersistenceRequired();
		m.addTag("projecthero_messenger");
		// (playtest: 40 health fell to the first wave in ~6 s, before an unpowered player could do much)
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MESSENGER_HEALTH);
		m.setHealth((float) MESSENGER_HEALTH);
		m.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, QUEST_TICKS + 200, 0, false, true));
		level.addFreshEntity(m);
		level.sendParticles(ParticleTypes.END_ROD, m.getX(), m.getY() + 1, m.getZ(), 30, 0.3, 0.8, 0.3, 0.05);
		level.playSound(null, m.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.NEUTRAL, 1f, 1.2f);
		Quest q = new Quest(p.getUUID(), level.dimension(), altar.immutable(), ranger, m.getUUID());
		QUESTS.put(p.getUUID(), q);
		p.displayClientMessage(Component.translatable("message.projecthero.dinocharge.trial.quest_start").withStyle(ChatFormatting.GOLD), false);
		return q;
	}

	/** The top of the ground at {@code pos}'s column. */
	private static BlockPos surface(ServerLevel level, BlockPos pos) {
		level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
		return new BlockPos(pos.getX(), y, pos.getZ());
	}

	/** An open standing spot near {@code pos} (2 blocks of air over something solid), else {@code pos}. */
	private static BlockPos open(ServerLevel level, BlockPos pos) {
		for (int dy = 0; dy <= 4; dy++) {
			for (int s = -1; s <= 1; s += 2) {
				BlockPos t = pos.above(dy * s);
				if (level.getBlockState(t).isAir() && level.getBlockState(t.above()).isAir() && !level.getBlockState(t.below()).isAir()) {
					return t;
				}
			}
		}
		return pos;
	}

	private static void tick(MinecraftServer server) {
		if (QUESTS.isEmpty()) {
			return;
		}
		for (Iterator<Map.Entry<UUID, Quest>> it = QUESTS.entrySet().iterator(); it.hasNext();) {
			Quest q = it.next().getValue();
			ServerLevel level = server.getLevel(q.dim);
			ServerPlayer p = server.getPlayerList().getPlayer(q.player);
			if (level == null) {
				it.remove();
				q.bar.clear();
				continue;
			}
			String outcome = step(level, p, q);
			if (outcome != null) {
				it.remove();
				finish(level, p, q, outcome);
			}
		}
	}

	/** One tick; null while it runs, else "won" or the failure's lang suffix. */
	private static @Nullable String step(ServerLevel level, @Nullable ServerPlayer p, Quest q) {
		q.age++;
		Villager m = level.getEntity(q.messenger) instanceof Villager v ? v : null;
		if (m == null || !m.isAlive()) {
			return "messenger_died";
		}
		if (p == null || !p.isAlive() || p.level() != level) {
			return "you_fell";
		}
		if (p.distanceToSqr(m) > LEASH * LEASH) {
			return "too_far";
		}
		if (q.wave < WAVE_AT.length && q.age >= WAVE_AT[q.wave]) {
			spawnWave(level, m, q, WAVE_SIZE[q.wave], q.wave == WAVE_AT.length - 1);
			q.wave++;
		}
		if (q.age % 10 == 0) {
			int left = Math.max(0, (QUEST_TICKS - q.age) / 20);
			q.bar.update(level, m.blockPosition(), 64.0, Component.translatable("event.projecthero.energem_trial.bar", String.format("%d:%02d", left / 60, left % 60),
					Math.round(m.getHealth()), Math.round(m.getMaxHealth())), m.getHealth() / m.getMaxHealth());
		}
		if (q.age % 40 == 0) {
			q.vivix.removeIf(id -> !(level.getEntity(id) instanceof VivixEntity v) || !v.isAlive());
		}
		return q.age >= QUEST_TICKS ? "won" : null;
	}

	private static void spawnWave(ServerLevel level, Villager m, Quest q, int count, boolean brute) {
		boolean outside = level.canSeeSky(m.blockPosition());
		for (int i = 0; i < count; i++) {
			VivixEntity v = DinoChargeEntities.VIVIX.create(level);
			if (v == null) {
				continue;
			}
			BlockPos at = null;
			for (int tries = 0; tries < 10 && at == null; tries++) {
				double a = level.random.nextDouble() * Math.PI * 2;
				double r = outside ? 8 + level.random.nextDouble() * 5 : 3 + level.random.nextDouble() * 3;
				BlockPos col = BlockPos.containing(m.getX() + Math.cos(a) * r, m.getY(), m.getZ() + Math.sin(a) * r);
				BlockPos t = outside ? surface(level, col) : open(level, col);
				// on the ground near the Messenger's height, never on the temple roof
				if (Math.abs(t.getY() - m.getBlockY()) <= 3 && level.getBlockState(t).isAir() && level.getBlockState(t.above()).isAir()) {
					at = t;
				}
			}
			if (at == null) {
				at = m.blockPosition();
			}
			v.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360f, 0f);
			v.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
			if (brute && i == count - 1) {
				v.makeBrute();
			}
			v.hunt(m);
			level.addFreshEntity(v);
			q.vivix.add(v.getUUID());
			// they climb out of the sand
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), v.getX(), v.getY() + 0.3, v.getZ(),
					25, 0.4, 0.3, 0.4, 0.1);
		}
		level.playSound(null, m.blockPosition(), SoundEvents.HUSK_AMBIENT, SoundSource.HOSTILE, 1.2f, 0.7f);
		ServerPlayer p = level.getServer().getPlayerList().getPlayer(q.player);
		if (p != null) {
			say(p, brute ? "message.projecthero.dinocharge.trial.wave_brute" : "message.projecthero.dinocharge.trial.wave", ChatFormatting.RED,
					q.wave + 1, count);
		}
	}

	private static void finish(ServerLevel level, @Nullable ServerPlayer p, Quest q, String outcome) {
		q.bar.clear(level);
		for (UUID id : q.vivix) {
			if (level.getEntity(id) instanceof VivixEntity v) {
				level.sendParticles(ParticleTypes.POOF, v.getX(), v.getY() + 1, v.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
				v.discard();
			}
		}
		Villager m = level.getEntity(q.messenger) instanceof Villager v ? v : null;
		if (m != null) {
			level.sendParticles(ParticleTypes.FLASH, m.getX(), m.getY() + 1, m.getZ(), 1, 0, 0, 0, 0);
			level.sendParticles(ParticleTypes.END_ROD, m.getX(), m.getY() + 1, m.getZ(), 30, 0.3, 0.8, 0.3, 0.08);
			m.discard();
		}
		EnergemAltarBlockEntity be = level.getBlockEntity(q.altar) instanceof EnergemAltarBlockEntity a ? a : null;
		if (!"won".equals(outcome)) {
			RETRY_AT.put(q.player, level.getGameTime() + RETRY_TICKS);
			if (be != null) {
				be.fail(level);
			}
			if (p != null) {
				p.displayClientMessage(Component.translatable("message.projecthero.dinocharge.trial.failed",
						Component.translatable("message.projecthero.dinocharge.trial." + outcome)).withStyle(ChatFormatting.RED), false);
			}
			return;
		}
		if (be != null) {
			be.succeed(level);
		}
		if (p == null) {
			return;
		}
		level.playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1.2f);
		p.displayClientMessage(Component.translatable("message.projecthero.dinocharge.trial.won",
				Component.translatable("projecthero.hero_tier." + q.ranger.heroKey)).withStyle(ChatFormatting.GOLD), false);
		if (!Rangers.grant(p, q.ranger)) {
			// refused (unique powers, the Omnitrix): the Energem is still theirs, bonded, to use later
			ItemStack gem = new ItemStack(DinoChargeItems.energemOf(q.ranger));
			DinoChargeItems.bond(gem, p);
			if (!p.getInventory().add(gem)) {
				p.drop(gem, false);
			}
		}
	}

	/** Test hook: ends a running quest right now as if its time were up. */
	public static void forceWin(ServerPlayer p) {
		Quest q = QUESTS.get(p.getUUID());
		if (q != null) {
			q.age = QUEST_TICKS - 1;
			q.wave = WAVE_AT.length;
		}
	}
}
