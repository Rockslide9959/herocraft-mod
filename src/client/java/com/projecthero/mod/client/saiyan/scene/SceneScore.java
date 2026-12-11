package com.projecthero.mod.client.saiyan.scene;

import java.util.HashMap;
import java.util.Map;

import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.cinematic.CinematicClient.Playing;
import com.projecthero.mod.saiyan.scene.SaiyanScenes;
import com.projecthero.mod.saiyan.scene.SceneSounds;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 (user: "fill in the silence ... use the aura sound effects more"): plays the God ritual's / Blue awakening's score
 * ({@link SceneSounds}) in step with the scene, for the Saiyan and anyone near. The track is stereo, so it isn't placed in the world:
 * its volume follows the listener's distance from the scene by hand (full within {@link #NEAR}, nothing past {@link #FAR}). A scene cut
 * short fades it out over half a second; at the scene's natural end its own tail rings out. Started only at a scene's very beginning
 * (a sound can't be joined part way). Client state, cleared on disconnect.
 */
public final class SceneScore {
	private static final double NEAR = 24, FAR = 80;
	/** Within this many ticks of its start a scene still gets its score. */
	private static final int LATE = 12;
	/** By scene (one player can play God, then Blue). */
	private static final Map<Playing, Score> PLAYING = new HashMap<>();

	private SceneScore() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(SceneScore::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(SceneScore::clear));
	}

	/** For tests and film harnesses: each score now playing, and whether the sound engine has it on a channel. */
	public static String state() {
		Minecraft mc = Minecraft.getInstance();
		StringBuilder b = new StringBuilder();
		PLAYING.forEach((id, s) -> b.append(s.getLocation()).append(" active=").append(mc.getSoundManager().isActive(s)).append(" vol=").append(s.getVolume()).append("; "));
		return b.length() == 0 ? "none" : b.toString();
	}

	private static void clear() {
		Minecraft mc = Minecraft.getInstance();
		PLAYING.values().forEach(s -> mc.getSoundManager().stop(s));
		PLAYING.clear();
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			if (!PLAYING.isEmpty()) {
				clear();
			}
			return;
		}
		for (Playing s : CinematicClient.all()) {
			SoundEvent track = s.script == SaiyanScenes.GOD ? SceneSounds.GOD_SCORE : s.script == SaiyanScenes.BLUE ? SceneSounds.BLUE_SCORE : null;
			if (track == null || PLAYING.containsKey(s) || s.time(0f) > LATE) {
				continue;
			}
			Score score = new Score(track, s);
			PLAYING.put(s, score);
			mc.getSoundManager().play(score);
		}
		// done with: stopped, or its scene over and the track finished
		PLAYING.entrySet().removeIf(e -> e.getValue().isStopped()
				|| CinematicClient.of(e.getKey().owner) != e.getKey() && !mc.getSoundManager().isActive(e.getValue()));
	}

	private static final class Score extends AbstractTickableSoundInstance {
		private final Playing scene;
		private float fade = 1f;
		private boolean finished;

		Score(SoundEvent track, Playing scene) {
			super(track, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
			this.scene = scene;
			this.relative = true;
			this.attenuation = SoundInstance.Attenuation.NONE;
			this.looping = false;
			this.x = 0;
			this.y = 0;
			this.z = 0;
			this.volume = reach();
		}

		/** 1 near the scene, falling to 0 far from it. */
		private float reach() {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null) {
				return 0f;
			}
			if (scene.owner == mc.player.getId()) {
				return 1f;
			}
			Vec3 at = scene.body(scene.time(0f));
			double d = mc.gameRenderer.getMainCamera().getPosition().distanceTo(at);
			float k = (float) Mth.clamp((d - NEAR) / (FAR - NEAR), 0, 1);
			return 1f - k * k * (3 - 2 * k);
		}

		@Override
		public void tick() {
			if (!finished && CinematicClient.of(scene.owner) != scene) {
				// ended: at its natural end the track's own tail rings out; cut short, fade
				finished = true;
				if (scene.time(0f) < scene.script.length - 4) {
					fade = 0.999f;
				}
			}
			if (fade < 1f) {
				fade -= 0.1f;
				if (fade <= 0f) {
					stop();
					return;
				}
			}
			volume = Math.max(0.0001f, reach() * fade);
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}
	}
}
