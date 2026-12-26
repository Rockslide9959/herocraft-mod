package com.projecthero.mod.client.ironman.nano;

import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.nano.NanoClip;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.List;

/**
 * v0.18.11 Mk XII nanotech: the sounds of the approved preview at the same clip times, from the film reel. They follow the wearer, and
 * everyone near hears them from the synced clip, so a sped-up suit-up stays in step.
 */
final class NanoSounds {
	private record Cue(double at, SoundEvent sound, float volume, float pitch) {
	}

	private static final List<Cue> UP = new ArrayList<>(), DOWN = new ArrayList<>();

	private NanoSounds() {
	}

	private static void up(double at, SoundEvent s, double volume, double pitch) {
		UP.add(new Cue(at, s, (float) volume, (float) pitch));
	}

	private static void down(double at, SoundEvent s, double volume, double pitch) {
		DOWN.add(new Cue(at, s, (float) volume, (float) pitch));
	}

	static void load() {
		if (!UP.isEmpty()) {
			return;
		}
		up(.355, IronManSuitUpSounds.NANO_TAP, 1, 1);
		up(.39, IronManSuitUpSounds.NANO_WAKE, .5, 1);
		up(.42, IronManSuitUpSounds.REACTOR_ON, .28, 1);
		up(.56, IronManSuitUpSounds.NANO_SPREAD_A, .8, 1);
		up(1.50, IronManSuitUpSounds.NANO_CRAWL_A, .75, 1);
		up(1.72, IronManSuitUpSounds.NANO_CRAWL_C, .55, .92);
		up(2.12, IronManSuitUpSounds.NANO_CRAWL_B, .5, 1);
		up(2.40, IronManSuitUpSounds.NANO_FORM, .55, 1);
		up(2.46, IronManSuitUpSounds.NANO_SPREAD_B, .55, 1);
		up(2.86, IronManSuitUpSounds.NANO_CRAWL_A, .45, 1.08);
		up(3.30, IronManSuitUpSounds.NANO_CRAWL_C, .45, 1.1);
		up(3.60, IronManSuitUpSounds.LOCK, .30, 1);
		up(3.80, IronManSuitUpSounds.LOCK_HEAVY, .34, 1);
		up(3.86, IronManSuitUpSounds.NANO_OFF_A, .4, 1.15);
		up(4.02, IronManSuitUpSounds.NANO_HELMET, 1, 1);
		up(4.19, IronManSuitUpSounds.FACEPLATE_SHUT, .5, 1);
		up(4.42, IronManSuitUpSounds.REACTOR_ON, .5, 1);
		up(4.72, IronManSuitUpSounds.NANO_FORM, .32, .6);
		up(4.76, IronManSuitUpSounds.NANO_OFF_B, .3, .8);
		double[] seats = { 2.74, 2.82, 2.90, 2.96, 3.02, 3.10, 3.16, 3.23, 3.29, 3.36, 3.41, 3.48, 3.55, 3.62, 3.68, 3.73, 3.79, 3.84, 3.90, 3.96, 4.02, 4.08, 4.26 };
		for (int n = 0; n < seats.length; n++) { // the suit's pixels seating, all the way up
			up(seats[n], IronManSuitUpSounds.NANO_PLATE, n % 4 == 0 ? .42 : .30, new double[] { 1, 1.12, .9, 1.05 }[n % 4]);
		}
		down(.06, IronManSuitUpSounds.REACTOR_OFF, .22, 1);
		down(.16, IronManSuitUpSounds.NANO_OFF_A, .95, 1);
		down(.42, IronManSuitUpSounds.NANO_CRAWL_A, .75, 1);
		down(.70, IronManSuitUpSounds.NANO_CRAWL_C, .7, .95);
		down(.95, IronManSuitUpSounds.NANO_SPREAD_B, .7, 1);
		down(1.28, IronManSuitUpSounds.NANO_CRAWL_B, .6, 1);
		down(1.44, IronManSuitUpSounds.NANO_SPREAD_REV, .7, 1);
		down(2.40, IronManSuitUpSounds.NANO_WAKE_REV, .4, 1);
		down(2.47, IronManSuitUpSounds.NANO_TAP, .95, 1);
		down(2.50, IronManSuitUpSounds.LOCK, .35, 1);
		down(2.56, IronManSuitUpSounds.REACTOR_OFF, .2, .8);
	}

	/** Every cue the clip has passed since the last tick. */
	static void play(AbstractClientPlayer p, NanoClip clip, float from, float to) {
		float pitch = clip.rush() != 0L ? 1.12f : 1f;
		for (Cue c : clip.up() ? UP : DOWN) {
			if (c.at >= from && c.at < to) {
				Minecraft.getInstance().getSoundManager().play(new EntityBoundSoundInstance(c.sound, SoundSource.PLAYERS, c.volume, c.pitch * pitch, p,
						p.getRandom().nextLong()));
			}
		}
	}
}
