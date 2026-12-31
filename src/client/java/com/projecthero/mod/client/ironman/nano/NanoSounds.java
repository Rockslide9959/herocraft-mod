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

	/** The Mk XVI to XX, on and off, in seconds of their own clip from its start. */
	@SuppressWarnings("unchecked")
	private static final List<Cue>[] ERA_UP = new List[5], ERA_DOWN = new List[5];

	private NanoSounds() {
	}

	private static void era(int mark, boolean up, double at, SoundEvent s, double volume, double pitch) {
		(up ? ERA_UP : ERA_DOWN)[mark - 16].add(new Cue(at, s, (float) volume, (float) pitch, 0));
	}

	private static void eras() {
		for (int i = 0; i < 5; i++) {
			ERA_UP[i] = new ArrayList<>();
			ERA_DOWN[i] = new ArrayList<>();
		}
		// Extremis: a hum under the skin, the gold crawling, the armour swelling out and locking
		era(16, true, .02, IronManSuitUpSounds.NANO_WAKE, .6, .8);
		era(16, true, .10, IronManSuitUpSounds.REACTOR_HUM, .35, .8);
		era(16, true, .80, IronManSuitUpSounds.NANO_CRAWL_A, .7, .85);
		era(16, true, 1.25, IronManSuitUpSounds.NANO_CRAWL_B, .55, .9);
		era(16, true, 1.72, IronManSuitUpSounds.NANO_FORM, .7, .8);
		era(16, true, 1.95, IronManSuitUpSounds.NANO_SPREAD_B, .55, .85);
		era(16, true, 2.50, IronManSuitUpSounds.LOCK_HEAVY, .35, .9);
		era(16, true, 2.72, IronManSuitUpSounds.NANO_HELMET, .9, .9);
		era(16, true, 3.18, IronManSuitUpSounds.REACTOR_ON, .5, 1);
		era(16, false, .05, IronManSuitUpSounds.REACTOR_OFF, .25, .9);
		era(16, false, .30, IronManSuitUpSounds.NANO_OFF_A, .8, .85);
		era(16, false, 1.10, IronManSuitUpSounds.NANO_CRAWL_C, .6, .85);
		era(16, false, 1.80, IronManSuitUpSounds.NANO_CRAWL_A, .55, .8);
		era(16, false, 2.50, IronManSuitUpSounds.NANO_SPREAD_REV, .6, .85);
		era(16, false, 3.30, IronManSuitUpSounds.NANO_WAKE_REV, .45, .9);
		// Bleeding Edge: the tap, one long wave, the helmet
		era(17, true, .23, IronManSuitUpSounds.NANO_TAP, 1, 1);
		era(17, true, .28, IronManSuitUpSounds.NANO_WAKE, .5, 1.1);
		era(17, true, .34, IronManSuitUpSounds.NANO_SPREAD_A, .9, 1);
		era(17, true, .75, IronManSuitUpSounds.NANO_CRAWL_A, .7, 1.05);
		era(17, true, 1.15, IronManSuitUpSounds.NANO_CRAWL_C, .55, 1.05);
		era(17, true, 1.55, IronManSuitUpSounds.LOCK, .3, 1);
		era(17, true, 1.80, IronManSuitUpSounds.NANO_HELMET, 1, 1.05);
		era(17, true, 2.20, IronManSuitUpSounds.REACTOR_ON, .5, 1);
		era(17, false, .05, IronManSuitUpSounds.REACTOR_OFF, .22, 1);
		era(17, false, .20, IronManSuitUpSounds.NANO_OFF_A, .95, 1);
		era(17, false, .75, IronManSuitUpSounds.NANO_CRAWL_A, .7, 1);
		era(17, false, 1.25, IronManSuitUpSounds.NANO_CRAWL_C, .6, .95);
		era(17, false, 1.60, IronManSuitUpSounds.NANO_SPREAD_REV, .7, 1);
		era(17, false, 2.20, IronManSuitUpSounds.NANO_TAP, .8, 1);
		// Endo-Sym: liquid, soft and low, and it sets with a click
		era(18, true, .02, IronManSuitUpSounds.NANO_WAKE, .45, .7);
		era(18, true, .12, IronManSuitUpSounds.NANO_CRAWL_B, .85, .65);
		era(18, true, .95, IronManSuitUpSounds.NANO_CRAWL_B, .7, .8);
		era(18, true, 1.85, IronManSuitUpSounds.NANO_CRAWL_C, .5, .7);
		era(18, true, 2.85, IronManSuitUpSounds.LOCK, .35, 1.2);
		era(18, true, 3.30, IronManSuitUpSounds.REACTOR_ON, .5, 1.15);
		era(18, false, .04, IronManSuitUpSounds.REACTOR_OFF, .22, 1.1);
		era(18, false, .25, IronManSuitUpSounds.NANO_CRAWL_B, .85, .75);
		era(18, false, 1.05, IronManSuitUpSounds.NANO_CRAWL_B, .75, .65);
		era(18, false, 1.95, IronManSuitUpSounds.NANO_SPREAD_REV, .5, .75);
		era(18, false, 2.65, IronManSuitUpSounds.NANO_WAKE_REV, .4, .8);
		// Model Prime: a quick rattle of plates over a rising sweep
		era(19, true, .02, IronManSuitUpSounds.NANO_WAKE, .5, 1.25);
		era(19, true, .08, IronManSuitUpSounds.NANO_SPREAD_A, .75, 1.3);
		era(19, false, .04, IronManSuitUpSounds.REACTOR_OFF, .22, 1.2);
		era(19, false, .10, IronManSuitUpSounds.NANO_OFF_A, .75, 1.3);
		era(19, false, .85, IronManSuitUpSounds.NANO_SPREAD_REV, .6, 1.3);
		for (int i = 0; i < 12; i++) {
			era(19, true, .20 + i * .075, IronManSuitUpSounds.NANO_PLATE, .30 + .10 * (i % 3), 1.05 + .035 * i);
			era(19, false, .25 + i * .08, IronManSuitUpSounds.NANO_PLATE, .30 + .10 * (i % 3), 1.45 - .035 * i);
		}
		era(19, true, 1.08, IronManSuitUpSounds.FACEPLATE_SHUT, .4, 1.25);
		era(19, true, 1.25, IronManSuitUpSounds.REACTOR_ON, .5, 1.25);
		// Godkiller: a pulse, and everything lands at once
		era(20, true, .01, IronManSuitUpSounds.NANO_WAKE, .8, .8);
		era(20, true, .28, IronManSuitUpSounds.SLIDE, .5, 1.5);
		era(20, true, .45, IronManSuitUpSounds.LOCK_HEAVY, 1, .85);
		era(20, true, .46, IronManSuitUpSounds.PIECE_HIT, .7, .8);
		era(20, true, .49, IronManSuitUpSounds.NANO_PLATE, .7, .8);
		era(20, true, .70, IronManSuitUpSounds.REACTOR_ON, .7, .9);
		era(20, false, .04, IronManSuitUpSounds.REACTOR_OFF, .3, .9);
		era(20, false, .50, IronManSuitUpSounds.UNLOCK, .9, .85);
		era(20, false, .53, IronManSuitUpSounds.SLIDE, .5, 1.3);
		era(20, false, .72, IronManSuitUpSounds.NANO_WAKE_REV, .6, .9);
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
		eras();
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
		if (EraPainter.draws(clip.look())) {
			double k = EraPainter.length(clip.look()) / com.projecthero.mod.ironman.nano.NanoClip.UP_DONE; // onto the suit's own clock
			float quick = clip.speed() * k > 1.5 ? 1.12f : 1f; // in a fight it goes twice as fast
			List<Cue> all = (clip.up() ? ERA_UP : ERA_DOWN)[clip.look().mark - 16];
			for (Cue c : all == null ? List.<Cue>of() : all) {
				if (c.at >= from * k && c.at < to * k) {
					play(p, c, quick);
				}
			}
			return;
		}
		float pitch = clip.clip().rush() != 0L ? 1.12f : 1f + .06f * (clip.speed() - 1f);
		int each = (int) Math.ceil(clip.speed()); // a faster suit: not all of the plates' clicks in one breath
		for (Cue c : clip.up() ? UP : DOWN) {
			if (c.at >= from && c.at < to && c.plate % each == 0) {
				play(p, c, pitch);
			}
		}
	}

	private static void play(AbstractClientPlayer p, Cue c, float pitch) {
		Minecraft.getInstance().getSoundManager().play(new EntityBoundSoundInstance(c.sound, SoundSource.PLAYERS, c.volume, c.pitch * pitch, p, p.getRandom().nextLong()));
	}
}
