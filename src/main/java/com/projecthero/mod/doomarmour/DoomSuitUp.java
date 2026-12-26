package com.projecthero.mod.doomarmour;

import com.projecthero.mod.cinematic.CameraKey;
import com.projecthero.mod.cinematic.CinematicScript;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doomarmour.data.DoomArmourState;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: Doom's suit-up, a ritual: the mask rises, green fire climbs him and leaves the armour behind it, the cape cracks open, the mask
 * slams on, the eyes light. The shared cinematic holds and guards him; the body itself is drawn by the clients from
 * {@link DoomArmour#progress}. The quick version is the same beats squeezed into {@link DoomArmourConfig#QUICK_UP_TICKS}, no camera.
 */
public final class DoomSuitUp {
	/** The beats, as fractions of the whole: fire starts, plates start, cape, slam, eyes. */
	public static final float FIRE = 14f / 80f, PLATES = 34f / 80f, CAPE = 54f / 80f, SLAM = 68f / 80f, EYES = 72f / 80f;

	public static final CinematicScript SCRIPT = CinematicScript.register(new CinematicScript("doom_armour_suit_up", DoomArmourConfig.SUIT_UP_TICKS) {
		{
			keys(CameraKey.at(0, 2.6, 1.3, 20f, 1.3), CameraKey.at(14, 2.4, 1.4, 5f, 1.35), CameraKey.at(15, 4.2, 0.5, 35f, 0.8).cut(),
					CameraKey.at(34, 4.0, 0.9, -10f, 1.0), CameraKey.at(35, 2.8, 1.5, -40f, 1.25).cut().shake(0.08f), CameraKey.at(53, 3.0, 1.5, -15f, 1.3).shake(0.08f),
					CameraKey.at(54, 5.5, 1.6, 150f, 1.2).cut(), CameraKey.at(63, 5.0, 1.4, 130f, 1.3), CameraKey.at(64, 1.9, 1.65, 0f, 1.6).cut(),
					CameraKey.at(68, 1.7, 1.65, 0f, 1.6).shake(0.9f), CameraKey.at(71, 1.8, 1.65, 0f, 1.6).shake(0.2f), CameraKey.at(72, 4.6, -0.3, 12f, 1.5).cut().shake(0.25f),
					CameraKey.at(80, 5.4, -0.3, 0f, 1.6));
		}

		@Override
		public Vec3 body(float t, float extra) {
			return Vec3.ZERO;
		}
	});

	private DoomSuitUp() {
	}

	/** Starts the camera. False: it can't play now (another scene runs). */
	static boolean play(ServerPlayer player) {
		return Cinematics.play(player, SCRIPT, player.position(), player.getYRot(), player.position(), 0f, null, null);
	}

	/** The sounds and sparks of the running change. */
	static void tick(ServerPlayer player) {
		DoomArmourState s = DoomArmour.state(player);
		int len = DoomArmour.changeTicks(s);
		long t = player.level().getGameTime() - s.changeAt;
		if (s.changeAt <= 0L || t < 0 || t > len || !(player.level() instanceof ServerLevel level)) {
			return;
		}
		Vec3 feet = player.position();
		if (!s.worn) {
			double y = 1.9 * (1.0 - t / (double) len);
			DoomFx.ring(level, ParticleTypes.SOUL_FIRE_FLAME, feet.add(0, y, 0), 0.5, 8);
			return;
		}
		float f = t / (float) len, before = (t - 1) / (float) len;
		if (t == 0) {
			DoomArmour.sound(player, SoundEvents.BELL_BLOCK, 1.2f, 0.5f);
		}
		if (f < FIRE && t % 3 == 0) {
			DoomFx.runes(level, feet, 1.2, level.getGameTime());
		}
		if (f >= FIRE && f < PLATES && t % 2 == 0) {
			double y = 1.9 * (f - FIRE) / (PLATES - FIRE);
			DoomFx.ring(level, ParticleTypes.SOUL_FIRE_FLAME, feet.add(0, y, 0), 0.55, 10);
			DoomFx.forced(level, DoomFx.GREEN, feet.x, feet.y + y, feet.z, 6, 0.3, 0.1, 0.3, 0.0);
		}
		if (crossed(before, f, FIRE)) {
			DoomArmour.sound(player, SoundEvents.FIRECHARGE_USE, 0.9f, 0.6f);
		}
		for (int k = 0; k < 4; k++) { // the plates: four clangs, each lower
			if (crossed(before, f, PLATES + (CAPE - PLATES) * k / 4f)) {
				DoomArmour.sound(player, SoundEvents.ANVIL_PLACE, 0.55f, 1.1f - 0.13f * k);
				DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, feet.x, feet.y + 1.1, feet.z, 10, 0.4, 0.4, 0.4, 0.1);
				DoomFx.forced(level, ParticleTypes.SMOKE, feet.x, feet.y + 1.0, feet.z, 8, 0.4, 0.4, 0.4, 0.02);
			}
		}
		if (crossed(before, f, CAPE)) {
			DoomArmour.sound(player, SoundEvents.ENDER_DRAGON_FLAP, 0.9f, 1.3f);
		}
		if (crossed(before, f, SLAM)) {
			DoomArmour.sound(player, SoundEvents.ANVIL_LAND, 1.0f, 0.5f);
			DoomFx.forced(level, ParticleTypes.FLASH, feet.x, feet.y + 1.6, feet.z, 1, 0, 0, 0, 0);
		}
		if (crossed(before, f, EYES)) {
			DoomArmour.sound(player, SoundEvents.LIGHTNING_BOLT_THUNDER, s.quick ? 0.4f : 1.2f, 0.8f);
			DoomFx.forced(level, DoomFx.GREEN_BIG, feet.x, feet.y + 1.0, feet.z, 40, 0.6, 0.8, 0.6, 0.1);
			if (!s.quick) {
				com.projecthero.mod.doctordoom.entity.DoctorDoomEntity.title(player,
						Component.translatable("message.projecthero.doom_armour.title").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD),
						Component.empty());
			}
		}
	}

	private static boolean crossed(float before, float now, float at) {
		return before < at && now >= at;
	}
}
