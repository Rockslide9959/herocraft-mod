package com.projecthero.mod.viltrumite;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.cinematic.Cinematics;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the return home and the <b>Viltrumite Scout</b>.
 *
 * <ol>
 * <li>A rocket heading for Earth with an informed rider ({@link ViltrumClears}) on board: in its cruise the riders see a small dark
 * figure trailing it ({@link ViltrumNet.Shadow}, client only, nobody else). Stage {@link ViltrumState.Scout#FOLLOWED}.</li>
 * <li>It lands on Earth: 60 s later the riders still online in the overworld are put in a cutscene ({@link ViltrumScenes#SCOUT}): the
 * scout floats above them, stares and talks (three original lines, subtitles).</li>
 * <li>The fight: his boss bar plus a 3:00 timer bar. Beaten: he dies; the next scout comes about 7 days later (straight to the
 * cutscene, for an informed player). Not beaten in time: he flies up and away ("I'll be back... with friends.") and the
 * {@link ViltrumInvasion invasion} starts.</li>
 * </ol>
 * The timer bar is the one static here (players): cleared in {@code ServerStateReset} ({@link #clearStatics}).
 */
public final class ViltrumScout {
	public static final int LANDING_DELAY = 60 * 20;
	public static final int FIGHT_TICKS = 3 * 60 * 20;
	public static final long NEXT_SCOUT_TICKS = 7L * 24000L;

	private static ServerBossEvent timerBar;

	private ViltrumScout() {
	}

	public static void clearStatics() {
		if (timerBar != null) {
			timerBar.removeAllPlayers();
		}
		timerBar = null;
	}

	/** The rocket hook: a crew bound for Earth (in the cruise). */
	public static void homeward(List<ServerPlayer> riders) {
		if (riders.isEmpty() || ViltrumiteMod.held()) { // v0.18.7: held back from the public release

			return;
		}
		MinecraftServer server = riders.get(0).server;
		ViltrumState st = ViltrumState.get(server);
		if (st.stage != ViltrumState.Stage.NONE || st.scout == ViltrumState.Scout.FIGHT || st.scout == ViltrumState.Scout.INCOMING
				|| st.nextScoutAt >= 0) {
			return;
		}
		boolean any = false;
		for (ServerPlayer p : riders) {
			any |= st.informed.contains(p.getUUID());
		}
		if (!any) {
			return;
		}
		st.scout = ViltrumState.Scout.FOLLOWED;
		st.scoutPlayers.clear();
		riders.forEach(p -> st.scoutPlayers.add(p.getUUID()));
		st.setDirty();
		for (ServerPlayer p : riders) {
			ServerPlayNetworking.send(p, new ViltrumNet.Shadow(true));
		}
	}

	/** The rocket hook: landed on Earth. */
	public static void landed(ServerLevel level, List<ServerPlayer> crew) {
		if (ViltrumiteMod.held()) {
			return; // v0.18.7: held back from the public release
		}
		ViltrumState st = ViltrumState.get(level);
		if (st.scout != ViltrumState.Scout.FOLLOWED) {
			return;
		}
		boolean ours = false;
		for (ServerPlayer p : crew) {
			ours |= st.scoutPlayers.contains(p.getUUID());
			ServerPlayNetworking.send(p, new ViltrumNet.Shadow(false));
		}
		if (!ours) {
			return;
		}
		st.scout = ViltrumState.Scout.INCOMING;
		st.scoutAt = level.getServer().overworld().getGameTime() + LANDING_DELAY;
		st.setDirty();
	}

	/** For the command and tests: the scout comes now for {@code p}. */
	public static void sendNow(ServerPlayer p) {
		ViltrumState st = ViltrumState.get(p.server);
		st.informed.add(p.getUUID());
		st.scout = ViltrumState.Scout.INCOMING;
		st.scoutPlayers.clear();
		st.scoutPlayers.add(p.getUUID());
		st.scoutAt = p.server.overworld().getGameTime();
		st.nextScoutAt = -1;
		st.setDirty();
	}

	// ---------------------------------------------------------------- the tick

	public static void tick(MinecraftServer server) {
		ServerLevel level = server.overworld();
		if (level.getGameTime() % 10 != 0) {
			return;
		}
		ViltrumState st = ViltrumState.get(server);
		long now = level.getGameTime();
		switch (st.scout) {
			case NONE -> {
				if (st.nextScoutAt >= 0 && now >= st.nextScoutAt && st.stage == ViltrumState.Stage.NONE) {
					ServerPlayer p = informedPlayer(level, st);
					if (p != null) {
						st.nextScoutAt = -1;
						st.scout = ViltrumState.Scout.INCOMING;
						st.scoutPlayers.clear();
						st.scoutPlayers.add(p.getUUID());
						st.scoutAt = now;
						st.setDirty();
					}
				}
			}
			case INCOMING -> {
				if (now >= st.scoutAt) {
					List<ServerPlayer> here = here(level, st);
					if (!here.isEmpty()) {
						arrive(level, st, here);
					}
				}
			}
			case FIGHT -> tickFight(level, st, now);
			default -> {
			}
		}
	}

	private static ServerPlayer informedPlayer(ServerLevel level, ViltrumState st) {
		for (ServerPlayer p : level.players()) {
			if (st.informed.contains(p.getUUID()) && fit(p)) {
				return p;
			}
		}
		return null;
	}

	private static boolean fit(ServerPlayer p) {
		return p.isAlive() && !p.isSpectator() && !p.isCreative() && !Cinematics.playing(p);
	}

	private static List<ServerPlayer> here(ServerLevel level, ViltrumState st) {
		List<ServerPlayer> out = new ArrayList<>();
		for (UUID u : st.scoutPlayers) {
			if (level.getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer p && p.level() == level && fit(p)) {
				out.add(p);
			}
		}
		return out;
	}

	/** The scout floats in front of the first of them, the cutscene plays for everyone of them within 48 blocks, then the fight. */
	static void arrive(ServerLevel level, ViltrumState st, List<ServerPlayer> players) {
		ServerPlayer lead = players.get(0);
		Vec3 ahead = Vec3.directionFromRotation(0, lead.getYRot());
		Vec3 spot = lead.position().add(ahead.scale(9)).add(0, 5, 0);
		for (int i = 0; i < 10 && !level.noCollision(boxAt(spot)); i++) {
			spot = spot.add(0, 1, 0);
		}
		ViltrumiteBossEntity scout = ViltrumiteMod.boss(ViltrumKind.SCOUT).create(level);
		if (scout == null) {
			return;
		}
		// v0.18.8: he drops out of the sky (40 up), brakes into the hover, folds his arms; the fight opens with his Dash Strike
		scout.moveTo(spot.x, spot.y + ViltrumScenes.SCOUT_DROP, spot.z, 0, 0);
		scout.addTag(ViltrumiteEntity.TAG);
		scout.freeze(ViltrumScenes.END + 2);
		scout.script(spot, ViltrumScenes.SCOUT_DESCEND, ViltrumiteEntity.POSE_DIVE, ViltrumiteEntity.POSE_CROSSED);
		scout.openWithDash();
		faceTo(scout, lead.getEyePosition());
		level.addFreshEntity(scout);
		level.playSound(null, spot.x, spot.y + ViltrumScenes.SCOUT_DROP, spot.z, SoundEvents.FIREWORK_ROCKET_BLAST_FAR, SoundSource.HOSTILE, 4f, 0.5f);
		st.scout = ViltrumState.Scout.FIGHT;
		st.scoutId = scout.getUUID();
		st.scoutAt = level.getGameTime() + ViltrumScenes.END + FIGHT_TICKS;
		st.setDirty();
		level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.PHANTOM_SWOOP, SoundSource.HOSTILE, 3f, 0.5f);
		for (ServerPlayer p : players) {
			if (p.distanceToSqr(lead) > 48 * 48) {
				continue;
			}
			Vec3 feet = p.position();
			double dx = spot.x - feet.x, dz = spot.z - feet.z;
			float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
			float extra = ViltrumScenes.pack(Math.sqrt(dx * dx + dz * dz), spot.y - feet.y);
			Cinematics.play(p, ViltrumScenes.SCOUT, feet, yaw, feet, extra, new int[] { scout.getId() }, null);
		}
	}

	private static net.minecraft.world.phys.AABB boxAt(Vec3 v) {
		return new net.minecraft.world.phys.AABB(v.x - 0.4, v.y, v.z - 0.4, v.x + 0.4, v.y + 1.9, v.z + 0.4);
	}

	private static void faceTo(Entity e, Vec3 at) {
		double dx = at.x - e.getX(), dz = at.z - e.getZ();
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		e.setYRot(yaw);
		e.setYHeadRot(yaw);
		if (e instanceof net.minecraft.world.entity.LivingEntity l) {
			l.setYBodyRot(yaw);
		}
	}

	private static void tickFight(ServerLevel level, ViltrumState st, long now) {
		Entity scout = st.scoutId == null ? null : level.getEntity(st.scoutId);
		long left = st.scoutAt - now;
		if (timerBar == null) {
			timerBar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);
		}
		boolean scene = left > FIGHT_TICKS;
		if (scene && scout instanceof ViltrumiteBossEntity b) {
			long elapsed = ViltrumScenes.END + FIGHT_TICKS - left;
			if (elapsed >= ViltrumScenes.LINE5) {
				b.restPose(ViltrumiteEntity.POSE_HOVER); // the arms come uncrossed on the last line
			}
			if (elapsed >= ViltrumScenes.SCOUT_DESCEND && elapsed < ViltrumScenes.SCOUT_DESCEND + 10) {
				level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION, b.getX(), b.getY() + 1, b.getZ(), 1, 0, 0, 0, 0);
			}
		}
		timerBar.setVisible(!scene);
		long secs = Math.max(0, Math.min(FIGHT_TICKS, left)) / 20;
		timerBar.setName(Component.translatable("boss.projecthero.viltrumite_scout.timer", String.format("%d:%02d", secs / 60, secs % 60)));
		timerBar.setProgress(Math.max(0f, Math.min(1f, left / (float) FIGHT_TICKS)));
		for (ServerPlayer p : level.players()) {
			if (scout != null && p.distanceToSqr(scout) < 96 * 96 || st.scoutPlayers.contains(p.getUUID())) {
				timerBar.addPlayer(p);
			} else {
				timerBar.removePlayer(p);
			}
		}
		if (left <= 0) {
			escape(level, st, scout);
		}
	}

	/** Out of time: he leaves to bring friends, and the invasion begins. */
	static void escape(ServerLevel level, ViltrumState st, Entity scout) {
		if (scout instanceof ViltrumiteBossEntity b) {
			b.leave();
		}
		for (ServerPlayer p : level.players()) {
			if (scout != null && p.distanceToSqr(scout) < 128 * 128 || st.scoutPlayers.contains(p.getUUID())) {
				p.sendSystemMessage(Component.translatable("chat.projecthero.viltrumite_scout.leaves").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
			}
		}
		endFight(st);
		ViltrumInvasion.start(level);
	}

	/** The scout died. */
	static void onScoutDied(ServerLevel level, ViltrumiteBossEntity scout) {
		ViltrumState st = ViltrumState.get(level);
		if (st.scout != ViltrumState.Scout.FIGHT || !scout.getUUID().equals(st.scoutId)) {
			return;
		}
		endFight(st);
		st.scoutsBeaten++;
		st.nextScoutAt = level.getServer().overworld().getGameTime() + NEXT_SCOUT_TICKS;
		st.setDirty();
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(scout) < 128 * 128 || st.scoutPlayers.contains(p.getUUID())) {
				p.sendSystemMessage(Component.translatable("chat.projecthero.viltrumite_scout.dies").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
				p.sendSystemMessage(Component.translatable("chat.projecthero.viltrumite_scout.beaten").withStyle(ChatFormatting.GOLD));
			}
		}
	}

	private static void endFight(ViltrumState st) {
		st.scout = ViltrumState.Scout.NONE;
		st.scoutId = null;
		st.setDirty();
		clearStatics();
	}

	/** Ends any scout business (the {@code end} command). */
	public static void reset(ServerLevel level) {
		ViltrumState st = ViltrumState.get(level);
		if (st.scoutId != null && level.getEntity(st.scoutId) instanceof ViltrumiteBossEntity b) {
			b.discard();
		}
		st.scout = ViltrumState.Scout.NONE;
		st.scoutId = null;
		st.nextScoutAt = -1;
		st.setDirty();
		clearStatics();
	}

}
