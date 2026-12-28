package com.projecthero.mod.client.ironman.nano;

import com.projecthero.mod.ironman.IronManSuitUpSounds;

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
	private record Cue(double at, SoundEvent sound, float volume, float pitch, int plate) {
	}

	private static final List<Cue> UP = new ArrayList<>(), DOWN = new ArrayList<>();

	private NanoSounds() {
	}

	private static void up(double at, SoundEvent s, double volume, double pitch) {
		UP.add(new Cue(at, s, (float) volume, (float) pitch, 0));
	}

	private static void down(double at, SoundEvent s, double volume, double pitch) {
		DOWN.add(new Cue(at, s, (float) volume, (float) pitch, 0));
	}

	static void load() {
		if (!UP.isEmpty()) {
			return;
		}
		up(.25, IronManSuitUpSounds.NANO_TAP, 1, 1);
		up(.28, IronManSuitUpSounds.NANO_WAKE, .5, 1);
		up(.30, IronManSuitUpSounds.REACTOR_ON, .28, 1);
		up(.34, IronManSuitUpSounds.NANO_SPREAD_A, .8, 1);
		// the under-armour
		up(1.30, IronManSuitUpSounds.NANO_CRAWL_A, .75, 1);
		up(1.54, IronManSuitUpSounds.NANO_CRAWL_C, .55, .92);
		up(1.92, IronManSuitUpSounds.NANO_CRAWL_B, .5, 1);
		// the plates and the helmet
		up(2.40, IronManSuitUpSounds.NANO_FORM, .55, 1);
		up(2.44, IronManSuitUpSounds.NANO_SPREAD_B, .55, 1);
		up(2.72, IronManSuitUpSounds.NANO_CRAWL_A, .45, 1.08);
		up(3.02, IronManSuitUpSounds.NANO_CRAWL_C, .45, 1.1);
		up(3.20, IronManSuitUpSounds.LOCK, .30, 1);
		up(3.33, IronManSuitUpSounds.LOCK_HEAVY, .34, 1);
		up(3.36, IronManSuitUpSounds.NANO_OFF_A, .4, 1.15);
		up(3.46, IronManSuitUpSounds.NANO_HELMET, 1, 1);
		up(3.58, IronManSuitUpSounds.FACEPLATE_SHUT, .5, 1);
		up(3.73, IronManSuitUpSounds.REACTOR_ON, .5, 1);
		double[] seats = NanoRig.PLATES.stream().mapToDouble(p -> p.t() + p.grow() + p.settle() * .5).sorted().toArray();
		double last = -1;
		int n = 0;
		for (double at : seats) {
			if (at - last > .06) {
				UP.add(new Cue(at, IronManSuitUpSounds.NANO_PLATE, n % 4 == 0 ? .42f : .30f, new float[] { 1f, 1.12f, .9f, 1.05f }[n % 4], n));
				n++;
				last = at;
			}
		}
		down(.06, IronManSuitUpSounds.REACTOR_OFF, .22, 1);
		down(.16, IronManSuitUpSounds.NANO_OFF_A, .95, 1);
		down(.42, IronManSuitUpSounds.NANO_CRAWL_A, .75, 1);
		down(.70, IronManSuitUpSounds.NANO_CRAWL_C, .7, .95);
		down(.95, IronManSuitUpSounds.NANO_SPREAD_B, .7, 1);
		// the under-armour
		down(1.78, IronManSuitUpSounds.NANO_CRAWL_B, .6, 1);
		down(2.12, IronManSuitUpSounds.NANO_CRAWL_C, .5, .9);
		// the skeleton
		down(2.62, IronManSuitUpSounds.NANO_SPREAD_REV, .7, 1);
		down(3.52, IronManSuitUpSounds.NANO_WAKE_REV, .4, 1);
		down(3.59, IronManSuitUpSounds.NANO_TAP, .95, 1);
		down(3.62, IronManSuitUpSounds.LOCK, .35, 1);
		down(3.68, IronManSuitUpSounds.REACTOR_OFF, .2, .8);
	}

	/** Every cue the clip has passed since the last tick. */
	static void play(AbstractClientPlayer p, NanoShow clip, float from, float to) {
		float pitch = clip.clip().rush() != 0L ? 1.12f : 1f + .06f * (clip.speed() - 1f);
		int each = (int) Math.ceil(clip.speed()); // a faster suit: not all of the plates' clicks in one breath
		for (Cue c : clip.up() ? UP : DOWN) {
			if (c.at >= from && c.at < to && c.plate % each == 0) {
				Minecraft.getInstance().getSoundManager().play(new EntityBoundSoundInstance(c.sound, SoundSource.PLAYERS, c.volume, c.pitch * pitch, p,
						p.getRandom().nextLong()));
			}
		}
	}
}
