package com.projecthero.mod.client.stand;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.stand.StandSounds;
import com.projecthero.mod.stand.Stands;
import com.projecthero.mod.stand.Tusk;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

/** v0.18.2 The awakening scene's track: one piece from start to end, at his side; cut short (a skip, a death) it fades out in half a second. */
final class TuskAwakeningMusic extends AbstractTickableSoundInstance {
	private static final Map<UUID, TuskAwakeningMusic> PLAYING = new HashMap<>();
	private static final float FADE = 10f;
	private final Player player;
	private final boolean own;

	private TuskAwakeningMusic(Player player, boolean own) {
		super(StandSounds.TUSK_AWAKENING, SoundSource.PLAYERS, RandomSource.create());
		this.player = player;
		this.own = own;
		relative = own; // his own cameras cut about: it stays where it is
		attenuation = own ? SoundInstance.Attenuation.NONE : SoundInstance.Attenuation.LINEAR;
		follow();
	}

	private void follow() {
		if (!own) {
			x = player.getX();
			y = player.getY() + 0.5;
			z = player.getZ();
		}
	}

	@Override
	public void tick() {
		follow();
		if (Tusk.awakenAge(player, 0f) < 0f || player.isRemoved()) {
			volume -= 1f / FADE;
			if (volume <= 0f) {
				stop();
			}
		}
	}

	static void tick(Minecraft mc) {
		PLAYING.values().removeIf(s -> s.isStopped() || Tusk.awakenAge(s.player, 0f) < 0f || s.player.isRemoved());
		if (mc.player == null || mc.level == null || !Stands.seesStands(mc.player)) {
			return;
		}
		for (Player p : mc.level.players()) {
			float age = Tusk.awakenAge(p, 0f);
			if (age >= 0f && age < 10f && !PLAYING.containsKey(p.getUUID())) {
				TuskAwakeningMusic s = new TuskAwakeningMusic(p, p == mc.player);
				PLAYING.put(p.getUUID(), s);
				if (s.own) {
					mc.getMusicManager().stopPlaying();
				}
				mc.getSoundManager().play(s);
			}
		}
	}

	static void reset() {
		PLAYING.clear();
	}
}
