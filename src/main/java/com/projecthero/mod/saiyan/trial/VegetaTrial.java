package com.projecthero.mod.saiyan.trial;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.saiyan.SaiyanSounds;
import com.projecthero.mod.saiyan.item.SaiyanBloodItem;
import com.projecthero.mod.saiyan.item.SaiyanItems;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 (user): <b>Vegeta's trial</b>, the way to the Saiyan power. Drinking Saiyan Blood ({@link SaiyanBloodItem}) no longer makes a
 * Saiyan: with the bottle at their lips, Vegeta appears, grabs their wrist ("You? A Saiyan?..."), speed-blitzes them and snatches the
 * bottle, and makes them prove it: land {@link #GOAL} damage on him in {@link #FIGHT_TICKS} (25 s). Two boss bars show the damage and the
 * clock. He never attacks; he holds his ground round a home spot with short dashes and speed blitzes (afterimages), blitzing back near
 * the player if they run off, and {@link #DODGE} (40%) of the hits that would land are blink-dodged. Win: a grudging word, the bottle
 * tossed back, the drink, "come find me on New Vegeta", and the power granted the normal way ({@link SaiyanBloodItem#drink}). Lose: "Pathetic." and he leaves with
 * the bottle -- craft another.
 *
 * <p>Rules (decided for the user, listed in the v0.18.7 report): one trial a player; only the trial player's hits count (melee,
 * projectiles they own, power moves whose damage names them as the attacker), everyone else's do nothing and he ignores them; the
 * trial needs a safe spot (standing on solid ground, not in water or lava, room for Vegeta 3.5 blocks out), otherwise it is refused
 * and the bottle kept; dying, logging out or leaving the dimension mid-fight fails it (the bottle is already his, nothing else is
 * taken); cut short before he takes the bottle, nothing is lost; cut short after a win, the power is still given. The running trials
 * are static scratch state, cleared by {@code ServerStateReset} ({@link #clearSessionState}).
 */
public final class VegetaTrial {
	public static final float GOAL = 65f; // v0.18.7 (user: "deal 50 damage to vegeta in 25 seconds", then "make it 65 damage instead"): was 75
	public static final int FIGHT_TICKS = 500; // v0.18.7 (user): 25 s, was 20
	public static final float DODGE = 0.4f; // v0.18.7 (user: "vegetas dodge chance is 40%"): was 60%
	/** Like a mob's own hurt time: one counted hit (or dodge) at most this often. */
	public static final int HIT_COOLDOWN = 10;
	/** How far out he blitzes back in when the player runs off. */
	private static final double LEASH = 7.0, CLOSE_IN = 3.0, HOME_RADIUS = 3.0;

	public static final EntityType<VegetaEntity> VEGETA = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id("vegeta")),
			EntityType.Builder.<VegetaEntity>of(VegetaEntity::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.62f).noSave().noSummon()
					.clientTrackingRange(10).updateInterval(1).build("vegeta"));

	public enum Phase {
		INTRO, FIGHT, WIN, FAIL
	}

	public enum Result {
		STARTED, UNSAFE, BUSY, FAILED
	}

	static final class Trial {
		final UUID player;
		final ResourceKey<Level> level;
		final InteractionHand hand;
		Phase phase = Phase.INTRO;
		UUID vegeta;
		Vec3 anchor, home;
		float yaw;
		boolean snatched;
		float dealt;
		int hits, dodges;
		long fightStart, lastHit = Long.MIN_VALUE / 2, nextMove;
		// a dash in progress: from, to, start tick, length
		Vec3 dashFrom, dashTo;
		long dashStart;
		int dashTicks;
		ServerBossEvent damageBar, timeBar;

		Trial(ServerPlayer p, InteractionHand hand) {
			this.player = p.getUUID();
			this.level = p.level().dimension();
			this.hand = hand;
		}
	}

	private static final Map<UUID, Trial> TRIALS = new LinkedHashMap<>();

	private VegetaTrial() {
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(VEGETA, VegetaEntity.createAttributes());
		VegetaScenes.init();
		ServerTickEvents.END_SERVER_TICK.register(VegetaTrial::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Trial t = TRIALS.get(handler.getPlayer().getUUID());
			if (t != null && t.phase == Phase.FIGHT) {
				failQuietly(server, t, handler.getPlayer());
			}
		});
	}

	// ---------------------------------------------------------------- starting

	/** Where the trial plays: the player's feet, the scene's facing, and Vegeta's spot 3.5 blocks out (on the ground). */
	public record Spot(Vec3 anchor, float yaw, Vec3 stand) {
	}

	/**
	 * A safe place for the trial round {@code p}, or null: they stand on solid ground (not in mid-air, water or lava), and there is a
	 * standable spot 3.5 blocks out in some direction (their facing first, then round the compass) with room beside them for the grab.
	 */
	public static Spot findSpot(net.minecraft.world.entity.player.Player p) {
		Level level = p.level();
		if (p.isInWater() || p.isInLava() || p.isPassenger() || p.isFallFlying() || p.isSpectator()) {
			return null;
		}
		BlockPos feet = BlockPos.containing(p.getX(), p.getY() + 0.05, p.getZ());
		if (!level.getFluidState(feet).isEmpty() || !level.getFluidState(feet.above()).isEmpty()) {
			return null;
		}
		double floor = floorUnder(level, p.position(), 0.6);
		if (Double.isNaN(floor)) {
			return null; // mid-air
		}
		Vec3 anchor = new Vec3(p.getX(), floor, p.getZ());
		float base = Mth.wrapDegrees(p.getYRot());
		int[] tries = { 0, 45, -45, 90, -90, 135, -135, 180 };
		for (int d : tries) {
			float yaw = base + d;
			Vec3 stand = standable(level, anchor.add(VegetaScenes.at(yaw, VegetaScenes.STAND_FORWARD, 0)));
			Vec3 grab = anchor.add(VegetaScenes.at(yaw, VegetaScenes.GRAB_FORWARD, VegetaScenes.GRAB_RIGHT));
			if (stand != null && open(level, grab) && Math.abs(stand.y - anchor.y) <= 1.01) {
				return new Spot(anchor, yaw, stand);
			}
		}
		return null;
	}

	/**
	 * The player drinks: the trial begins, or it's refused (an unsafe spot, a trial already running) with a message and the bottle
	 * kept. {@code hand} is the hand holding the bottle.
	 */
	public static Result begin(ServerPlayer p, InteractionHand hand) {
		if (TRIALS.containsKey(p.getUUID())) {
			p.displayClientMessage(Component.translatable("message.projecthero.vegeta.busy").withStyle(ChatFormatting.GRAY), true);
			return Result.BUSY;
		}
		Spot s = findSpot(p);
		if (s == null) {
			p.displayClientMessage(Component.translatable("message.projecthero.vegeta.unsafe").withStyle(ChatFormatting.GOLD), true);
			return Result.UNSAFE;
		}
		Trial t = new Trial(p, hand);
		t.anchor = s.anchor;
		t.yaw = s.yaw;
		t.home = s.stand;
		TRIALS.put(p.getUUID(), t);
		HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? p.getMainArm() : p.getMainArm().getOpposite();
		if (!Cinematics.play(p, VegetaScenes.INTRO, s.anchor, s.yaw, s.anchor, arm == HumanoidArm.LEFT ? 1f : 0f, null, intro(t))) {
			TRIALS.remove(p.getUUID());
			return Result.FAILED;
		}
		p.stopUsingItem(); // the bottle stays at the lips in the scene (the pose), not in a drink that could finish
		return Result.STARTED;
	}

	private static Cinematics.Director intro(Trial t) {
		return new Cinematics.Director() {
			@Override
			public void tick(ServerPlayer p, int time) {
				introTick(p, t, time);
			}

			@Override
			public void finish(ServerPlayer p) {
				if (TRIALS.get(t.player) == t) {
					beginFight(p, t);
				}
			}

			@Override
			public void abort(ServerPlayer p, Cinematics.Reason why) {
				if (TRIALS.get(t.player) != t) {
					return;
				}
				MinecraftServer server = p != null ? p.server : null;
				// before the snatch nothing is lost; after it the bottle is his
				end(server, t, p, t.snatched ? "message.projecthero.vegeta.lost" : null);
			}
		};
	}

	private static void introTick(ServerPlayer p, Trial t, int time) {
		ServerLevel level = p.serverLevel();
		float yaw = t.yaw;
		Vec3 a = t.anchor;
		Vec3 hand = a.add(VegetaScenes.at(yaw, 0.3, 0.25)).add(0, 1.45, 0);
		if (time == VegetaScenes.I_FLASH) {
			VegetaEntity v = VEGETA.create(level);
			if (v == null) {
				return;
			}
			v.place(a.add(VegetaScenes.at(yaw, VegetaScenes.GRAB_FORWARD, VegetaScenes.GRAB_RIGHT)), hand);
			v.setArmPose(VegetaEntity.POSE_GRAB);
			level.addFreshEntity(v);
			t.vegeta = v.getUUID();
			burst(level, v.position().add(0, 1, 0), true);
			sound(level, v.position(), SaiyanSounds.APPEAR, 1.2f, 1f);
			sound(level, v.position(), SaiyanSounds.VANISH, 0.6f, 1.3f);
			return;
		}
		VegetaEntity v = vegeta(level, t);
		if (v == null) {
			return;
		}
		if (time > VegetaScenes.I_FLASH && time < VegetaScenes.I_BLITZ) {
			v.face(hand);
		}
		if (time == VegetaScenes.I_BLITZ) {
			v.setArmPose(VegetaEntity.POSE_BLITZ);
			sound(level, v.position(), SaiyanSounds.KI_DASH, 1f, 1.2f);
		}
		if (time >= VegetaScenes.I_BLITZ && time <= VegetaScenes.I_SNATCH) {
			// round behind them, past their left and out to the front: afterimages the whole way (client)
			Vec3[] path = { a.add(VegetaScenes.at(yaw, VegetaScenes.GRAB_FORWARD, VegetaScenes.GRAB_RIGHT)), a.add(VegetaScenes.at(yaw, -1.3, 0.9)),
					a.add(VegetaScenes.at(yaw, -0.6, -1.4)), a.add(VegetaScenes.at(yaw, 1.4, -1.2)), t.home };
			float k = (time - VegetaScenes.I_BLITZ) / (float) (VegetaScenes.I_SNATCH - VegetaScenes.I_BLITZ) * (path.length - 1);
			int i = Math.min(path.length - 2, (int) k);
			Vec3 at = path[i].lerp(path[i + 1], k - i);
			v.place(new Vec3(at.x, Mth.lerp((float) (k / (path.length - 1)), (float) a.y, (float) t.home.y), at.z), a.add(0, 1.5, 0));
			if (time % 2 == 0) {
				level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.2, at.z, 2, 0.2, 0.05, 0.2, 0.01);
			}
		}
		if (time == VegetaScenes.I_SNATCH) {
			if (!snatch(p, t)) {
				p.displayClientMessage(Component.translatable("message.projecthero.vegeta.no_blood").withStyle(ChatFormatting.GRAY), true);
				Cinematics.stop(p); // abort: nothing was taken
				return;
			}
			v.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(SaiyanItems.SAIYAN_BLOOD));
			v.setArmPose(VegetaEntity.POSE_HOLD);
			v.place(t.home, a.add(0, 1.5, 0));
			sound(level, v.position(), SoundEvents.ITEM_PICKUP, 0.8f, 0.8f);
			sound(level, p.position(), SaiyanSounds.PUNCH, 0.5f, 1.6f);
		}
		if (time == VegetaScenes.I_LINE3) {
			sound(level, v.position(), SaiyanSounds.KI_CHARGE_START, 0.35f, 1.15f); // a low crackle of Ki
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, v.getX(), v.getY() + 1.1, v.getZ(), 12, 0.35, 0.6, 0.35, 0.05);
		}
		if (time > VegetaScenes.I_SNATCH) {
			v.face(p.getEyePosition());
		}
	}

	/** Takes one Saiyan Blood from {@code p}: the hand it was drunk from, else anywhere in the inventory. */
	private static boolean snatch(ServerPlayer p, Trial t) {
		ItemStack held = p.getItemInHand(t.hand);
		if (!held.is(SaiyanItems.SAIYAN_BLOOD)) {
			held = ItemStack.EMPTY;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				if (p.getInventory().getItem(i).is(SaiyanItems.SAIYAN_BLOOD)) {
					held = p.getInventory().getItem(i);
					break;
				}
			}
		}
		if (held.isEmpty()) {
			return false;
		}
		p.stopUsingItem();
		held.shrink(1); // also in creative: he really takes it
		p.getInventory().setChanged();
		t.snatched = true;
		return true;
	}

	private static void beginFight(ServerPlayer p, Trial t) {
		t.phase = Phase.FIGHT;
		t.fightStart = p.serverLevel().getGameTime();
		t.nextMove = t.fightStart + 30;
		VegetaEntity v = vegeta(p.serverLevel(), t);
		if (v == null) {
			failQuietly(p.server, t, p);
			return;
		}
		v.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY); // tucked away until he gives it back (or doesn't)
		v.setArmPose(VegetaEntity.POSE_CROSSED);
		t.home = v.position();
		t.damageBar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
		t.timeBar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
		t.damageBar.addPlayer(p);
		t.timeBar.addPlayer(p);
		bars(p.serverLevel(), t);
		p.displayClientMessage(Component.translatable("message.projecthero.vegeta.go", (int) GOAL, FIGHT_TICKS / 20).withStyle(ChatFormatting.GOLD,
				ChatFormatting.BOLD), true);
		sound(p.serverLevel(), v.position(), SaiyanSounds.TRANSFORM_BURST, 0.25f, 1.6f);
	}

	// ---------------------------------------------------------------- the fight

	private static void tick(MinecraftServer server) {
		if (TRIALS.isEmpty()) {
			return;
		}
		for (Trial t : new ArrayList<>(TRIALS.values())) {
			if (t.phase != Phase.FIGHT) {
				continue;
			}
			ServerPlayer p = server.getPlayerList().getPlayer(t.player);
			if (p == null || !p.isAlive() || p.isRemoved() || p.level().dimension() != t.level) {
				failQuietly(server, t, p);
				continue;
			}
			ServerLevel level = p.serverLevel();
			VegetaEntity v = vegeta(level, t);
			if (v == null) {
				failQuietly(server, t, p);
				continue;
			}
			long now = level.getGameTime();
			if (t.dealt >= GOAL) {
				win(p, t, v);
				continue;
			}
			if (now - t.fightStart >= FIGHT_TICKS) {
				fail(p, t, v);
				continue;
			}
			move(p, t, v, now);
			bars(level, t);
		}
	}

	/** Holds his ground round home: a short dash or a blitz past every 1.5-3 s, and blitzes back in if they run off. Never attacks. */
	private static void move(ServerPlayer p, Trial t, VegetaEntity v, long now) {
		ServerLevel level = p.serverLevel();
		if (t.dashTo != null) {
			float k = Math.min(1f, (now - t.dashStart) / (float) t.dashTicks);
			Vec3 at = t.dashFrom.lerp(t.dashTo, k);
			v.place(at, p.getEyePosition());
			if (k >= 1f) {
				t.dashTo = null;
				v.setArmPose(VegetaEntity.POSE_CROSSED);
			}
			return;
		}
		v.face(p.getEyePosition());
		if (now < t.nextMove) {
			return;
		}
		RandomSource r = p.getRandom();
		Vec3 pp = p.position();
		double d = v.position().distanceTo(pp);
		Vec3 to = null;
		int ticks = 3;
		SoundEvent s = SaiyanSounds.UI_DODGE;
		if (d > LEASH) {
			// they ran: a speed blitz back to a few blocks off them, and that is home now
			Vec3 dir = v.position().subtract(pp).multiply(1, 0, 1).normalize();
			to = spotNear(level, pp.add(dir.scale(CLOSE_IN)), r);
			ticks = 4;
			s = SaiyanSounds.KI_DASH;
			if (to != null) {
				t.home = to;
			}
		} else if (r.nextFloat() < 0.2f && d < 5.0) {
			// a blitz past them to their other side
			Vec3 dir = pp.subtract(v.position()).multiply(1, 0, 1).normalize();
			to = spotNear(level, pp.add(dir.scale(2.6)), r);
			ticks = 4;
			s = SaiyanSounds.KI_DASH;
			if (to != null) {
				t.home = to;
			}
		} else {
			for (int i = 0; i < 8 && to == null; i++) {
				double ang = r.nextDouble() * Math.PI * 2, rad = 1.5 + r.nextDouble() * (HOME_RADIUS - 1.5);
				Vec3 c = standable(level, t.home.add(Math.cos(ang) * rad, 0, Math.sin(ang) * rad));
				if (c != null && c.distanceTo(pp) >= 2.0 && Math.abs(c.y - v.getY()) <= 1.01) {
					to = c;
				}
			}
		}
		t.nextMove = now + 30 + r.nextInt(31);
		if (to != null) {
			dash(level, t, v, to, ticks, now, s);
		}
	}

	private static void dash(ServerLevel level, Trial t, VegetaEntity v, Vec3 to, int ticks, long now, SoundEvent s) {
		t.dashFrom = v.position();
		t.dashTo = to;
		t.dashStart = now;
		t.dashTicks = ticks;
		v.setArmPose(ticks > 3 ? VegetaEntity.POSE_BLITZ : VegetaEntity.POSE_CROSSED);
		sound(level, v.position(), s, ticks > 3 ? 0.8f : 0.6f, 1.0f + level.random.nextFloat() * 0.2f);
		level.sendParticles(ParticleTypes.CLOUD, v.getX(), v.getY() + 0.15, v.getZ(), 4, 0.25, 0.05, 0.25, 0.02);
	}

	/** From {@link VegetaEntity#hurt}: a hit on him. Only the trial player's count, at most one every {@link #HIT_COOLDOWN} ticks. */
	static void onHit(VegetaEntity v, DamageSource source, float amount) {
		Trial t = byVegeta(v);
		if (t == null || t.phase != Phase.FIGHT || amount <= 0f) {
			return;
		}
		Entity by = source.getEntity();
		if (by == null || !by.getUUID().equals(t.player) || !(by instanceof ServerPlayer p)) {
			return; // someone else: he ignores them
		}
		long now = v.level().getGameTime();
		if (now - t.lastHit < HIT_COOLDOWN) {
			return;
		}
		t.lastHit = now;
		land(p, t, v, amount, source.getSourcePosition() != null ? source.getSourcePosition() : p.position(), source);
	}

	/** A hit that would land: 40% blink-dodged, otherwise counted. True = dodged. */
	private static boolean land(ServerPlayer p, Trial t, VegetaEntity v, float amount, Vec3 from, DamageSource source) {
		ServerLevel level = p.serverLevel();
		if (p.getRandom().nextFloat() < DODGE) {
			t.dodges++;
			// a blink sideways (an afterimage stays behind on the client), else a sway on the spot
			Vec3 away = v.position().subtract(from).multiply(1, 0, 1);
			Vec3 side = away.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : new Vec3(-away.z, 0, away.x).normalize();
			if (p.getRandom().nextBoolean()) {
				side = side.scale(-1);
			}
			Vec3 to = standable(level, v.position().add(side.scale(1.6)));
			if (to == null) {
				to = standable(level, v.position().add(side.scale(-1.6)));
			}
			if (to != null && t.dashTo == null) {
				v.place(to, p.getEyePosition());
			}
			sound(level, v.position(), SaiyanSounds.UI_DODGE, 0.9f, 0.9f + p.getRandom().nextFloat() * 0.3f);
			level.sendParticles(ParticleTypes.CLOUD, v.getX(), v.getY() + 1.0, v.getZ(), 3, 0.2, 0.4, 0.2, 0.01);
			return true;
		}
		t.hits++;
		t.dealt = Math.min(GOAL * 4, t.dealt + amount);
		if (source != null) {
			level.broadcastDamageEvent(v, source); // the red flash and the hurt sound, no health lost
		}
		sound(level, v.position(), SaiyanSounds.PUNCH, 0.7f, 1.1f);
		level.sendParticles(ParticleTypes.CRIT, v.getX(), v.getY() + 1.2, v.getZ(), 6, 0.25, 0.3, 0.25, 0.1);
		return false;
	}

	private static void bars(ServerLevel level, Trial t) {
		if (t.damageBar == null) {
			return;
		}
		long left = Math.max(0, FIGHT_TICKS - (level.getGameTime() - t.fightStart));
		t.damageBar.setName(Component.translatable("bossbar.projecthero.vegeta_trial.damage", Mth.floor(Math.min(GOAL, t.dealt)), (int) GOAL));
		t.damageBar.setProgress(Mth.clamp(t.dealt / GOAL, 0f, 1f));
		t.timeBar.setName(Component.translatable("bossbar.projecthero.vegeta_trial.time", (left + 19) / 20));
		t.timeBar.setProgress(Mth.clamp(left / (float) FIGHT_TICKS, 0f, 1f));
		if (level.getGameTime() % 20 == 0) { // watchers near by see the bars too
			for (ServerPlayer o : level.players()) {
				if (!o.getUUID().equals(t.player) && t.home != null && o.position().distanceToSqr(t.home) < 32 * 32) {
					t.damageBar.addPlayer(o);
					t.timeBar.addPlayer(o);
				}
			}
		}
	}

	private static void dropBars(Trial t) {
		if (t.damageBar != null) {
			t.damageBar.removeAllPlayers();
			t.timeBar.removeAllPlayers();
			t.damageBar = t.timeBar = null;
		}
	}

	// ---------------------------------------------------------------- the end

	private static void win(ServerPlayer p, Trial t, VegetaEntity v) {
		t.phase = Phase.WIN;
		t.dashTo = null;
		dropBars(t);
		Vec3 anchor = ground(p);
		Vec3 toV = v.position().subtract(anchor);
		float yaw = (float) Math.toDegrees(Math.atan2(-toV.x, toV.z));
		Vec3 stand = standable(p.level(), anchor.add(VegetaScenes.at(yaw, VegetaScenes.STAND_FORWARD, 0)));
		if (stand != null) {
			v.place(stand, p.getEyePosition());
		}
		v.setArmPose(VegetaEntity.POSE_CROSSED);
		v.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(SaiyanItems.SAIYAN_BLOOD));
		Cinematics.Director d = new Cinematics.Director() {
			@Override
			public void tick(ServerPlayer pl, int time) {
				winTick(pl, t, time);
			}

			@Override
			public void finish(ServerPlayer pl) {
				won(pl, t);
			}

			@Override
			public void abort(ServerPlayer pl, Cinematics.Reason why) {
				won(pl, t); // they earned it
			}
		};
		if (!Cinematics.play(p, VegetaScenes.WIN, anchor, yaw, anchor, 0f, null, d)) {
			won(p, t);
		}
	}

	private static void winTick(ServerPlayer p, Trial t, int time) {
		ServerLevel level = p.serverLevel();
		VegetaEntity v = vegeta(level, t);
		if (v != null && time < VegetaScenes.W_FLASH) {
			v.face(p.getEyePosition());
		}
		if (v != null && time == VegetaScenes.W_TOSS) {
			v.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY); // in the air now (drawn by the client)
			v.setArmPose(VegetaEntity.POSE_TOSS);
			sound(level, v.position(), SaiyanSounds.SWING, 0.6f, 1.2f);
		}
		if (v != null && time == VegetaScenes.W_TOSS + 8) {
			v.setArmPose(VegetaEntity.POSE_CROSSED);
		}
		if (time == VegetaScenes.W_CATCH) {
			sound(level, p.position(), SoundEvents.ITEM_PICKUP, 0.8f, 1.1f);
		}
		if (time >= VegetaScenes.W_DRINK && time < VegetaScenes.W_DRINK_END && (time - VegetaScenes.W_DRINK) % 7 == 0) {
			sound(level, p.position(), SoundEvents.GENERIC_DRINK, 0.7f, 0.9f + level.random.nextFloat() * 0.2f);
		}
		if (time == VegetaScenes.W_DRINK_END) {
			sound(level, p.position(), SaiyanSounds.TRANSFORM_BURST, 0.6f, 1.2f);
			level.sendParticles(new DustParticleOptions(new org.joml.Vector3f(1f, 0.82f, 0.25f), 1.6f), p.getX(), p.getY() + 1.0, p.getZ(), 30, 0.45,
					0.8, 0.45, 0.0);
		}
		if (v != null && time == VegetaScenes.W_FLASH) {
			vanish(level, v);
		}
	}

	private static void won(ServerPlayer p, Trial t) {
		if (TRIALS.get(t.player) != t) {
			return;
		}
		end(p != null ? p.server : null, t, null, null);
		if (p != null && SaiyanBloodItem.drink(p)) {
			com.projecthero.mod.saiyan.SaiyanPath.offer(p); // v0.18.7: Kakarot's path or the Prince's
		}
	}

	private static void fail(ServerPlayer p, Trial t, VegetaEntity v) {
		t.phase = Phase.FAIL;
		t.dashTo = null;
		dropBars(t);
		Vec3 anchor = ground(p);
		Vec3 toV = v.position().subtract(anchor);
		float yaw = (float) Math.toDegrees(Math.atan2(-toV.x, toV.z));
		Vec3 stand = standable(p.level(), anchor.add(VegetaScenes.at(yaw, VegetaScenes.STAND_FORWARD, 0)));
		if (stand != null) {
			v.place(stand, p.getEyePosition());
		}
		v.setArmPose(VegetaEntity.POSE_HOLD);
		v.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(SaiyanItems.SAIYAN_BLOOD)); // he shows he keeps it
		Cinematics.Director d = new Cinematics.Director() {
			@Override
			public void tick(ServerPlayer pl, int time) {
				VegetaEntity ve = vegeta(pl.serverLevel(), t);
				if (ve != null && time < VegetaScenes.F_FLASH) {
					ve.face(pl.getEyePosition());
				}
				if (ve != null && time == VegetaScenes.F_FLASH) {
					vanish(pl.serverLevel(), ve);
				}
			}

			@Override
			public void finish(ServerPlayer pl) {
				end(pl.server, t, pl, "message.projecthero.vegeta.lost");
			}

			@Override
			public void abort(ServerPlayer pl, Cinematics.Reason why) {
				end(pl != null ? pl.server : null, t, pl, "message.projecthero.vegeta.lost");
			}
		};
		if (!Cinematics.play(p, VegetaScenes.FAIL, anchor, yaw, anchor, 0f, null, d)) {
			end(p.server, t, p, "message.projecthero.vegeta.lost");
		}
	}

	/** Lost without a scene (died, logged out, left, or he was taken away): he leaves with the bottle. */
	private static void failQuietly(MinecraftServer server, Trial t, ServerPlayer p) {
		end(server, t, p != null && p.isAlive() && !p.isRemoved() ? p : null, "message.projecthero.vegeta.lost");
	}

	/** The trial is over: the bars go, he goes (with a flash), and {@code p} (if given) is told {@code message}. */
	private static void end(MinecraftServer server, Trial t, ServerPlayer p, String message) {
		if (TRIALS.get(t.player) != t) {
			return;
		}
		TRIALS.remove(t.player);
		dropBars(t);
		if (server != null && t.vegeta != null) {
			ServerLevel level = server.getLevel(t.level);
			Entity e = level == null ? null : level.getEntity(t.vegeta);
			if (e instanceof VegetaEntity v && !v.isRemoved()) {
				vanish(level, v);
			}
		}
		if (p != null && message != null) {
			p.displayClientMessage(Component.translatable(message).withStyle(ChatFormatting.GOLD), false);
		}
	}

	private static void vanish(ServerLevel level, VegetaEntity v) {
		burst(level, v.position().add(0, 1, 0), false);
		sound(level, v.position(), SaiyanSounds.VANISH, 1f, 1f);
		v.discard();
	}

	/** {@link VegetaEntity#hurt} with /kill or the void. */
	static void vegetaGone(VegetaEntity v) {
		// the next tick sees him missing and fails the trial (no scene)
	}

	// ---------------------------------------------------------------- places

	/** The ground under {@code at} within {@code reach} blocks down (the top of the highest solid block), or NaN. */
	static double floorUnder(Level level, Vec3 at, double reach) {
		BlockPos start = BlockPos.containing(at.x, at.y + 0.05, at.z);
		for (int dy = 0; dy <= Math.ceil(reach) + 1; dy++) {
			BlockPos b = start.below(dy);
			BlockState s = level.getBlockState(b);
			if (!s.getCollisionShape(level, b).isEmpty()) {
				double top = b.getY() + s.getCollisionShape(level, b).max(Direction.Axis.Y);
				return at.y - top <= reach + 1.0e-3 && top <= at.y + 0.6 ? top : Double.NaN;
			}
		}
		return Double.NaN;
	}

	/** Where {@code p} stands: their feet dropped to the ground below (up to 4 blocks), for a scene's anchor. */
	private static Vec3 ground(ServerPlayer p) {
		double f = floorUnder(p.level(), p.position(), 4.0);
		return new Vec3(p.getX(), Double.isNaN(f) ? p.getY() : f, p.getZ());
	}

	/** A spot near {@code at} he can stand on (on a sturdy block, two blocks of air, no fluid), a block up or down, or null. */
	static Vec3 standable(Level level, Vec3 at) {
		BlockPos base = BlockPos.containing(at.x, at.y + 0.05, at.z);
		for (int dy : new int[] { 0, 1, -1 }) {
			BlockPos f = base.above(dy);
			if (level.getBlockState(f.below()).isFaceSturdy(level, f.below(), Direction.UP) && open(level, f)
					&& level.getFluidState(f.below()).isEmpty()) {
				return new Vec3(at.x, f.getY(), at.z);
			}
		}
		return null;
	}

	/** Two blocks of air from {@code at}'s block up, no fluid, no fire. */
	private static boolean open(Level level, Vec3 at) {
		return open(level, BlockPos.containing(at.x, at.y + 0.05, at.z));
	}

	private static boolean open(Level level, BlockPos f) {
		for (BlockPos b : new BlockPos[] { f, f.above() }) {
			BlockState s = level.getBlockState(b);
			if (!s.getCollisionShape(level, b).isEmpty() || !s.getFluidState().isEmpty() || s.is(net.minecraft.tags.BlockTags.FIRE)) {
				return false;
			}
		}
		return true;
	}

	private static Vec3 spotNear(Level level, Vec3 at, RandomSource r) {
		Vec3 s = standable(level, at);
		for (int i = 0; s == null && i < 6; i++) {
			s = standable(level, at.add(r.nextDouble() * 2 - 1, 0, r.nextDouble() * 2 - 1));
		}
		return s;
	}

	// ---------------------------------------------------------------- helpers

	private static VegetaEntity vegeta(ServerLevel level, Trial t) {
		return t.vegeta != null && level.getEntity(t.vegeta) instanceof VegetaEntity v && !v.isRemoved() ? v : null;
	}

	private static Trial byVegeta(VegetaEntity v) {
		for (Trial t : TRIALS.values()) {
			if (v.getUUID().equals(t.vegeta)) {
				return t;
			}
		}
		return null;
	}

	/** This Vegeta belongs to a running trial (else he's removed). */
	static boolean owns(VegetaEntity v) {
		return byVegeta(v) != null;
	}

	private static void burst(ServerLevel level, Vec3 at, boolean in) {
		level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 24, 0.25, 0.6, 0.25, in ? 0.12 : 0.2);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 16, 0.4, 0.8, 0.4, 0.2);
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y - 0.9, at.z, 10, 0.5, 0.05, 0.5, 0.04);
	}

	private static void sound(ServerLevel level, Vec3 at, SoundEvent s, float vol, float pitch) {
		level.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
	}

	// ---------------------------------------------------------------- reads (the HUD has the bars; these are for the tests)

	public static boolean active(ServerPlayer p) {
		return TRIALS.containsKey(p.getUUID());
	}

	public static Phase phase(ServerPlayer p) {
		Trial t = TRIALS.get(p.getUUID());
		return t == null ? null : t.phase;
	}

	public static float dealt(ServerPlayer p) {
		Trial t = TRIALS.get(p.getUUID());
		return t == null ? 0f : t.dealt;
	}

	public static int dodges(ServerPlayer p) {
		Trial t = TRIALS.get(p.getUUID());
		return t == null ? 0 : t.dodges;
	}

	public static int hits(ServerPlayer p) {
		Trial t = TRIALS.get(p.getUUID());
		return t == null ? 0 : t.hits;
	}

	public static VegetaEntity vegeta(ServerPlayer p) {
		Trial t = TRIALS.get(p.getUUID());
		return t == null ? null : vegeta(p.serverLevel(), t);
	}

	public static int count() {
		return TRIALS.size();
	}

	/** Tests: straight into the fight (no intro): Vegeta in front of them, holding a bottle that is already his. */
	public static boolean startFightForTest(ServerPlayer p) {
		if (TRIALS.containsKey(p.getUUID())) {
			return false;
		}
		Spot s = findSpot(p);
		Trial t = new Trial(p, InteractionHand.MAIN_HAND);
		t.anchor = s != null ? s.anchor : p.position();
		t.yaw = s != null ? s.yaw : p.getYRot();
		t.home = s != null ? s.stand : p.position().add(VegetaScenes.at(p.getYRot(), 3, 0));
		VegetaEntity v = VEGETA.create(p.serverLevel());
		v.place(t.home, p.getEyePosition());
		p.serverLevel().addFreshEntity(v);
		t.vegeta = v.getUUID();
		t.snatched = true;
		TRIALS.put(p.getUUID(), t);
		beginFight(p, t);
		return true;
	}

	/** Tests: one hit that would land, without the hit cooldown. True = dodged. */
	public static boolean landForTest(ServerPlayer p, float amount) {
		Trial t = TRIALS.get(p.getUUID());
		VegetaEntity v = t == null ? null : vegeta(p.serverLevel(), t);
		return t != null && v != null && land(p, t, v, amount, p.position(), null);
	}

	/** Tests: the 25 s are up. */
	public static void timeUpForTest(ServerPlayer p) {
		Trial t = TRIALS.get(p.getUUID());
		if (t != null) {
			t.fightStart -= FIGHT_TICKS;
		}
	}

	public static void clearSessionState() {
		for (Trial t : TRIALS.values()) {
			dropBars(t);
		}
		TRIALS.clear();
	}
}
