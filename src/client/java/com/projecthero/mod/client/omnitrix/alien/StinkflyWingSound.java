package com.projecthero.mod.client.omnitrix.alien;

import java.util.Map;
import java.util.WeakHashMap;

import com.projecthero.mod.omnitrix.Omnitrix;
import com.projecthero.mod.omnitrix.OmnitrixSounds;
import com.projecthero.mod.omnitrix.alien.stinkfly.StinkflyKit;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/**
 * Stinkfly's wings while he flies: v0.18.2 vanilla's bee hum, looped on him (the old 0.85 s synthesised buzz was replayed by the
 * server; a bee loop runs for seconds and would outlast the flight). Higher and a touch louder the faster he goes.
 */
final class StinkflyWingSound extends AbstractTickableSoundInstance {
	private static final Map<AbstractClientPlayer, StinkflyWingSound> PLAYING = new WeakHashMap<>();

	private final AbstractClientPlayer player;

	private StinkflyWingSound(AbstractClientPlayer player) {
		super(OmnitrixSounds.STINKFLY_WINGS, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
		this.player = player;
		this.looping = true;
		this.delay = 0;
		this.volume = 0.05f;
		follow();
	}

	static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.level == null) {
				PLAYING.clear();
				return;
			}
			for (AbstractClientPlayer p : mc.level.players()) {
				if (flying(p) && (PLAYING.get(p) == null || !mc.getSoundManager().isActive(PLAYING.get(p))) && near(mc, p) && p.tickCount % 5 == 0) {
					StinkflyWingSound s = new StinkflyWingSound(p);
					PLAYING.put(p, s);
					mc.getSoundManager().play(s);
				}
			}
		});
	}

	private static boolean near(Minecraft mc, AbstractClientPlayer p) {
		return mc.player != null && mc.player.distanceToSqr(p) < 24 * 24;
	}

	private static boolean flying(AbstractClientPlayer p) {
		var s = Omnitrix.state(p);
		return p.isAlive() && StinkflyKit.ID.equals(s.active) && (s.kitFlags & StinkflyKit.F_FLYING) != 0;
	}

	private void follow() {
		x = player.getX();
		y = player.getY() + 1.0;
		z = player.getZ();
	}

	@Override
	public void tick() {
		boolean on = !player.isRemoved() && flying(player);
		if (player.isRemoved() || !on && volume <= 0.06f) {
			stop();
			return;
		}
		float speed = (float) Math.min(1.0, Math.sqrt(Mth.square(player.getX() - player.xo) + Mth.square(player.getY() - player.yo) + Mth.square(player.getZ() - player.zo)) / 1.2);
		volume = Mth.approach(volume, on ? 0.55f + 0.25f * speed : 0f, 0.12f);
		pitch += (0.95f + 0.2f * speed - pitch) * 0.3f;
		follow();
	}
}
