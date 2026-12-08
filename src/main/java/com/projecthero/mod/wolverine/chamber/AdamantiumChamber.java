package com.projecthero.mod.wolverine.chamber;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.wolverine.Wolverine;
import com.projecthero.mod.wolverine.WolverineRuns;
import com.projecthero.mod.wolverine.data.WolverineState.ChamberRun;
import com.projecthero.mod.wolverine.item.WolverineItems;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 (user: "players then need to create an adamantium chamber and step inside, it will then drain all their remaining healing factor
 * and make them play a minigame in order to survive it"): a bone-claw Wolverine with a Liquid Adamantium steps in (or right-clicks it),
 * reads the warning and begins. The lid shuts, the needles go in and {@link ChamberTrial} runs for 30 s.
 *
 * <ul>
 *   <li><b>He lasts</b>: adamantium claws, the Liquid Adamantium is used up, the Healing Factor is at 0 whatever was left, the tank bursts.</li>
 *   <li><b>It runs out</b>: a real death -- no Death Surge, totem or knockdown. The bone claws and the Liquid Adamantium stay his.</li>
 * </ul>
 *
 * <p><b>Fair under lag:</b> the server only runs its copy as far as the player's screen says it has got (up to {@link #MAX_LAG_MS} behind its own
 * clock), so a late packet is never a miss. <b>No way out:</b> the run is saved on the player, so after a logout, a crash or a server stop it
 * carries on from the same beat; teleports inside the world pull him back; nothing outside can hurt him and the tank cannot be broken. If the
 * tank is gone anyway (creative, commands) or he is taken to another world, the run ends with an empty bar and one heart, nothing used up.
 */
public final class AdamantiumChamber {
	public static final ResourceKey<DamageType> ADAMANTIUM_POISONING = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectHeroMod.id("adamantium_poisoning"));
	/** How far behind the server's clock a lagging screen may fall before the server plays on without it, and how far ahead it may be. */
	private static final int MAX_LAG_MS = 10_000;
	private static final int MAX_LEAD_MS = 3_000;
	/** After the last beat the metal sets for this long, then the tank bursts. */
	public static final int SETTING_TICKS = 45;
	/** The blown-out glass is back after this long. */
	public static final int GLASS_TICKS = 200;

	public static AdamantiumChamberBlock BLOCK;
	public static Item ITEM;
	public static BlockEntityType<AdamantiumChamberBlockEntity> BLOCK_ENTITY;

	private static final class Session {
		final BlockPos pos;
		final Direction facing;
		final ChamberTrial trial;
		long lastNano = System.nanoTime();
		double elapsed;
		int reported;
		int savedBeat = -1;
		/** Ticks since he lasted, counting to the burst (-1 = still running). */
		int setting = -1;

		Session(BlockPos pos, Direction facing, ChamberTrial trial) {
			this.pos = pos;
			this.facing = facing;
			this.trial = trial;
			this.elapsed = trial.clock();
			this.reported = trial.clock();
		}
	}

	private static final Map<UUID, Session> SESSIONS = new HashMap<>();

	private AdamantiumChamber() {
	}

	public static void initialize() {
		BLOCK = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("adamantium_chamber"), new AdamantiumChamberBlock(BlockBehaviour.Properties.of()
				.mapColor(MapColor.METAL).strength(5.0f, 1200.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK)
				.isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).isValidSpawn((s, l, p, t) -> false)
				.lightLevel(s -> s.getValue(AdamantiumChamberBlock.CLOSED) ? 9 : 5)));
		ITEM = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("adamantium_chamber"), new BlockItem(BLOCK, new Item.Properties().rarity(Rarity.EPIC)) {
			@Override
			public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> tooltip, TooltipFlag flag) {
				tooltip.add(Component.translatable("block.projecthero.adamantium_chamber.tip").withStyle(ChatFormatting.GRAY));
				tooltip.add(Component.translatable("block.projecthero.adamantium_chamber.tip2").withStyle(ChatFormatting.RED));
			}
		});
		BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("adamantium_chamber"),
				BlockEntityType.Builder.of(AdamantiumChamberBlockEntity::new, BLOCK).build(null));
		PayloadTypeRegistry.playS2C().register(ChamberPayload.TYPE, ChamberPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ChamberInputPayload.TYPE, ChamberInputPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ChamberInputPayload.TYPE, (payload, context) -> {
			if (payload.begin()) {
				begin(context.player(), payload.pos());
			} else {
				report(context.player(), payload.ms(), payload.presses());
			}
		});
	}

	public static void clearSessionState() {
		SESSIONS.clear();
	}

	/** Is a run (or the burst after it) going on in the tank at {@code master}? */
	public static boolean busy(Level level, BlockPos master) {
		for (Map.Entry<UUID, Session> e : SESSIONS.entrySet()) {
			if (e.getValue().pos.equals(master) && level.getPlayerByUUID(e.getKey()) != null) {
				return true;
			}
		}
		return false;
	}

	// ---------------- starting ----------------

	public static boolean hasLiquid(ServerPlayer player) {
		return player.getAbilities().instabuild || player.getInventory().countItem(WolverineItems.ADAMANTIUM_SERUM) > 0;
	}

	/** Why this player cannot start a run here (a lang key), or null if he can. */
	public static String refusal(ServerPlayer player, BlockPos master) {
		if (!Wolverine.hasPower(player)) {
			return "message.projecthero.adamantium_chamber.no_claws";
		}
		if (Wolverine.adamantium(player)) {
			return "message.projecthero.adamantium_chamber.already";
		}
		if (busy(player.level(), master) || Wolverine.inChamber(player)) {
			return "message.projecthero.adamantium_chamber.busy";
		}
		return hasLiquid(player) ? null : "message.projecthero.adamantium_chamber.no_liquid";
	}

	private static BlockState chamberAt(Level level, BlockPos master) {
		BlockState s = level.isLoaded(master) ? level.getBlockState(master) : Blocks.AIR.defaultBlockState();
		return s.is(BLOCK) && s.getValue(AdamantiumChamberBlock.PART) == AdamantiumChamberBlock.MASTER ? s : null;
	}

	/** He stepped in or right-clicked it: the warning, or why not. */
	public static void offer(ServerPlayer player, BlockPos master) {
		if (Wolverine.inChamber(player) || chamberAt(player.level(), master) == null) {
			return;
		}
		String no = refusal(player, master);
		if (no != null) {
			player.displayClientMessage(Component.translatable(no).withStyle(ChatFormatting.GRAY), true);
			return;
		}
		ServerPlayNetworking.send(player, new ChamberPayload(ChamberPayload.Kind.WARN, master, 0L, 0, Wolverine.state(player).healPool));
	}

	/** "Begin" on the warning. Everything is checked again. */
	public static boolean begin(ServerPlayer player, BlockPos master) {
		BlockState state = chamberAt(player.level(), master);
		if (state == null || !player.isAlive() || player.isSpectator() || Wolverine.inChamber(player)
				|| player.distanceToSqr(Vec3.atCenterOf(master)) > 64.0) {
			return false;
		}
		String no = refusal(player, master);
		if (no != null) {
			player.displayClientMessage(Component.translatable(no).withStyle(ChatFormatting.GRAY), true);
			return false;
		}
		Wolverine.clearTransient(player);
		Wolverine.setClaws(player, false);
		float pool = Wolverine.state(player).healPool;
		long seed = player.getRandom().nextLong();
		WolverineRuns.set(player, new ChamberRun(true, player.level().dimension().location().toString(), master.asLong(), seed, 0, pool), pool);
		open(player, master, state, new ChamberTrial(seed, pool, 0));
		return true;
	}

	private static void open(ServerPlayer player, BlockPos master, BlockState state, ChamberTrial trial) {
		Direction facing = state.getValue(AdamantiumChamberBlock.FACING);
		Vec3 c = AdamantiumChamberBlock.centre(master, facing);
		for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(c.x - 0.9, c.y - 0.2, c.z - 0.9, c.x + 0.9, c.y + 2.1, c.z + 0.9),
				e -> e != player && !e.isSpectator())) { // only one fits
			e.teleportTo(c.x + facing.getStepX() * 2.0, c.y, c.z + facing.getStepZ() * 2.0);
		}
		Session s = new Session(master, facing, trial);
		SESSIONS.put(player.getUUID(), s);
		player.closeContainer();
		hold(player, s, true);
		AdamantiumChamberBlock.setClosed(player.level(), master, true);
		if (player.level().getBlockEntity(master) instanceof AdamantiumChamberBlockEntity be) {
			be.occupant(player.getUUID());
		}
		ServerPlayNetworking.send(player, new ChamberPayload(ChamberPayload.Kind.START, master, Wolverine.state(player).revamp.chamber().seed(),
				trial.clock() + ChamberTrial.LEAD_MS, trial.pool()));
		sound(player, SoundEvents.PISTON_EXTEND, 0.9f, 0.6f);
		sound(player, SoundEvents.IRON_DOOR_CLOSE, 1.0f, 0.6f);
	}

	/** Keeps him standing in the middle, facing out. */
	private static void hold(ServerPlayer player, Session s, boolean force) {
		Vec3 c = AdamantiumChamberBlock.centre(s.pos, s.facing);
		player.stopRiding();
		player.fallDistance = 0.0f;
		if (force || player.distanceToSqr(c) > 0.09) {
			player.connection.teleport(c.x, c.y, c.z, s.facing.toYRot(), 0.0f);
			player.setDeltaMovement(Vec3.ZERO);
		}
	}

	// ---------------- running ----------------

	private static void report(ServerPlayer player, int ms, int[] presses) {
		Session s = SESSIONS.get(player.getUUID());
		if (s == null || s.setting >= 0) {
			return;
		}
		int limit = (int) s.elapsed + MAX_LEAD_MS;
		for (int i = 0; i + 1 < presses.length; i += 2) {
			if (presses[i] <= limit) {
				s.trial.press(presses[i], presses[i + 1]);
			}
		}
		s.reported = Math.max(s.reported, ms);
	}

	/** Every tick for a Wolverine: run his session, or pick up the run he logged out of. */
	public static void tickPlayer(ServerPlayer player) {
		ChamberRun run = Wolverine.state(player).revamp.chamber();
		Session s = SESSIONS.get(player.getUUID());
		if (s == null) {
			if (run.active() && player.isAlive()) {
				resume(player, run);
			}
			return;
		}
		if (s.setting >= 0) {
			tickSetting(player, s);
			return;
		}
		if (!run.active() || !player.isAlive()) {
			release(player);
			return;
		}
		if (!player.level().dimension().location().toString().equals(run.dimension()) || chamberAt(player.level(), s.pos) == null
				|| player.isSpectator() || !hasLiquid(player)) {
			abort(player);
			return;
		}
		hold(player, s, false);
		long nano = System.nanoTime();
		s.elapsed += Math.min(250.0, (nano - s.lastNano) / 1.0e6); // a paused or frozen server stands still with him
		s.lastNano = nano;
		s.trial.advance(Math.max(Math.min(s.reported, (int) s.elapsed + MAX_LEAD_MS), (int) s.elapsed - MAX_LAG_MS));
		after(player, s);
	}

	/** Tests: play the run on to {@code ms} as if the player's screen had reported it, hitting every beat ({@code skilled}) or none. */
	public static void playTo(ServerPlayer player, int ms, boolean skilled) {
		Session s = SESSIONS.get(player.getUUID());
		if (s == null) {
			return;
		}
		ChamberTrial t = s.trial;
		while (skilled && !t.over() && t.index() < t.beatMs.length && t.beatMs[t.index()] <= ms) {
			t.press(t.beatMs[t.index()], t.beatLane[t.index()]);
		}
		t.advance(ms);
		after(player, s);
	}

	private static void after(ServerPlayer player, Session s) {
		ChamberTrial t = s.trial;
		if (t.dead()) {
			die(player);
			return;
		}
		if (t.won()) {
			win(player, s);
			return;
		}
		if (t.index() != s.savedBeat || player.tickCount % 10 == 0) {
			if (s.savedBeat >= 0 && t.index() > s.savedBeat && t.lastResult() == ChamberTrial.Result.MISS) {
				sound(player, SoundEvents.PLAYER_HURT, 0.8f, 0.8f);
			}
			s.savedBeat = t.index();
			ChamberRun run = Wolverine.state(player).revamp.chamber();
			WolverineRuns.set(player, run.at(Math.max(run.ms(), t.clock()), t.pool()), t.pool());
		}
		if (player.tickCount % 30 == 0) {
			sound(player, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 0.6f, 0.7f);
			sound(player, SoundEvents.LAVA_AMBIENT, 0.5f, 0.6f);
		}
	}

	private static void resume(ServerPlayer player, ChamberRun run) {
		BlockPos master = BlockPos.of(run.pos());
		BlockState state = player.level().dimension().location().toString().equals(run.dimension()) ? chamberAt(player.level(), master) : null;
		if (state == null || busy(player.level(), master)) {
			abort(player);
			return;
		}
		open(player, master, state, new ChamberTrial(run.seed(), run.pool(), run.ms()));
	}

	// ---------------- ending ----------------

	private static void die(ServerPlayer player) {
		release(player);
		WolverineRuns.set(player, ChamberRun.NONE, 0.0f);
		if (player.getAbilities().instabuild) {
			player.displayClientMessage(Component.translatable("message.projecthero.adamantium_chamber.creative_fail").withStyle(ChatFormatting.GRAY), true);
			return;
		}
		player.hurt(player.damageSources().source(ADAMANTIUM_POISONING), Float.MAX_VALUE);
	}

	/** The run cannot go on (the tank is gone, another world, the Liquid Adamantium is gone): he crawls out with an empty bar and one heart. */
	private static void abort(ServerPlayer player) {
		release(player);
		WolverineRuns.set(player, ChamberRun.NONE, 0.0f);
		if (!player.getAbilities().invulnerable && player.getHealth() > 2.0f) {
			player.setHealth(2.0f);
		}
		player.displayClientMessage(Component.translatable("message.projecthero.adamantium_chamber.aborted").withStyle(ChatFormatting.RED), false);
	}

	/** Opens the tank and lets go of him, whatever state the run is in (also called when he dies, respawns or loses the power). */
	public static void release(ServerPlayer player) {
		Session s = SESSIONS.remove(player.getUUID());
		if (s == null) {
			return;
		}
		if (chamberAt(player.level(), s.pos) != null && player.level().getBlockEntity(s.pos) instanceof AdamantiumChamberBlockEntity be) {
			AdamantiumChamberBlock.setClosed(player.level(), s.pos, false);
			be.occupant(null);
		}
		if (player.connection != null) {
			ServerPlayNetworking.send(player, new ChamberPayload(ChamberPayload.Kind.ENDED, s.pos, 0L, 0, 0.0f));
		}
	}

	/** Leaving the game: the run stays saved on him ({@link #resume}); the tank opens behind him. */
	public static void onDisconnect(ServerPlayer player) {
		Session s = SESSIONS.remove(player.getUUID());
		if (s != null && s.setting < 0) {
			ChamberRun run = Wolverine.state(player).revamp.chamber();
			WolverineRuns.set(player, run.at(Math.max(run.ms(), s.trial.clock()), s.trial.pool()), s.trial.pool());
		}
	}

	private static void win(ServerPlayer player, Session s) {
		if (!player.getAbilities().instabuild) {
			player.getInventory().clearOrCountMatchingItems(i -> i.is(WolverineItems.ADAMANTIUM_SERUM), 1, player.inventoryMenu.getCraftSlots());
			player.containerMenu.broadcastChanges();
		}
		WolverineRuns.bond(player);
		com.projecthero.mod.grave.GraveboundCurse.award(player, "wolverine/bone_claws");
		com.projecthero.mod.grave.GraveboundCurse.award(player, "wolverine/adamantium");
		s.setting = 0;
		player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, SETTING_TICKS + 60, 4, true, false, false));
		ServerPlayNetworking.send(player, new ChamberPayload(ChamberPayload.Kind.WON, s.pos, 0L, 0, 0.0f));
		sound(player, SoundEvents.WARDEN_HEARTBEAT, 1.0f, 0.5f);
	}

	private static void tickSetting(ServerPlayer player, Session s) {
		if (!player.isAlive() || chamberAt(player.level(), s.pos) == null) {
			release(player);
			return;
		}
		s.setting++;
		if (s.setting < SETTING_TICKS) {
			hold(player, s, false);
			if (s.setting % 8 == 0) {
				sound(player, s.setting < SETTING_TICKS / 2 ? SoundEvents.LAVA_EXTINGUISH : SoundEvents.GLASS_HIT, 0.5f, 0.5f + s.setting * 0.015f);
			}
			return;
		}
		burst(player, s);
	}

	private static void burst(ServerPlayer player, Session s) {
		if (player.level().getBlockEntity(s.pos) instanceof AdamantiumChamberBlockEntity be) {
			be.burst();
		}
		release(player);
		ServerLevel level = player.serverLevel();
		Vec3 c = AdamantiumChamberBlock.centre(s.pos, s.facing).add(0, 1.0, 0);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), c.x, c.y, c.z, 160, 0.8, 0.9, 0.8, 0.35);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState()), c.x, c.y, c.z, 50, 0.6, 0.8, 0.6, 0.3);
		level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 50, 0.8, 0.9, 0.8, 0.12);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 40, 0.5, 0.8, 0.5, 0.5);
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 2, 0.3, 0.3, 0.3, 0.0);
		sound(player, SoundEvents.GLASS_BREAK, 1.2f, 0.7f);
		sound(player, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.3f);
		sound(player, SoundEvents.RAVAGER_ROAR, 0.8f, 1.2f);
		float health = player.getHealth();
		Wolverine.setClaws(player, true);
		player.setHealth(health); // he has paid enough: these claws come out for free
		Wolverine.markAction(player, com.projecthero.mod.wolverine.WolverineShiftAbilities.ACT_ROAR);
		player.setDeltaMovement(s.facing.getStepX() * 0.75, 0.32, s.facing.getStepZ() * 0.75);
		player.hurtMarked = true;
		player.displayClientMessage(Component.translatable("message.projecthero.wolverine.evolved").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
		player.displayClientMessage(Component.translatable("message.projecthero.wolverine.adamantium_hint").withStyle(ChatFormatting.YELLOW), false);
	}

	private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
		player.level().playSound(null, player.getX(), player.getY() + 1.0, player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}
}
