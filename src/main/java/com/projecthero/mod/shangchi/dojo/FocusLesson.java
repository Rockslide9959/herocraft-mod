package com.projecthero.mod.shangchi.dojo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The first lesson, <b>Focus</b>: the posts light up one after another, then they are hit in the same order. Three rounds, of three, four and five.
 * A wrong one, or waiting too long: the same round again, in another order. Only this player sees their posts light up.
 */
public final class FocusLesson extends Lesson {
	private static final int ON = 13, STEP = 20, FIRST = 3, LAST = 5, PATIENCE = 300;
	private int length = FIRST, at, clock = -30, lit = -1, litFor;
	private int[] order;
	private boolean turn;

	FocusLesson(MartialArtist teacher, ServerPlayer p) {
		super(teacher, p);
		deal();
	}

	/** Never the same one twice running. */
	private void deal() {
		order = new int[length];
		for (int i = 0; i < length; i++) {
			do {
				order[i] = p.getRandom().nextInt(DojoBuilder.POSTS.length);
			} while (i > 0 && order[i] == order[i - 1]);
		}
	}

	/** Public for the tests: what is to be hit now, or null while they are still being shown. */
	public BlockPos wanted() {
		return turn ? teacher.post(order[at]) : null;
	}

	int round() {
		return length - FIRST + 1;
	}

	@Override
	protected void tick() {
		if (lit >= 0 && --litFor <= 0) {
			show(lit, false);
			lit = -1;
		}
		clock++;
		if (turn) {
			if (clock > PATIENCE) {
				again("focus_slow");
			} else if (clock % 40 == 0) {
				bar("focus_turn", at, length);
			}
			return;
		}
		if (clock < 0) {
			if (clock % 20 == -10) {
				bar("focus_watch", round(), LAST - FIRST + 1);
			}
			return;
		}
		int k = clock / STEP;
		if (k >= length) {
			turn = true;
			at = clock = 0;
			bar("focus_turn", 0, length);
		} else if (clock % STEP == 0) {
			light(order[k], ON);
		}
	}

	private void light(int post, int ticks) {
		if (lit >= 0) {
			show(lit, false);
		}
		lit = post;
		litFor = ticks;
		show(post, true);
		BlockPos b = teacher.post(post);
		note(SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), b, 1.2f, (float) Math.pow(2, (new int[] { -5, -3, 0, 2, 4 }[post]) / 12.0));
		((ServerLevel) trialLevel()).sendParticles(p, ParticleTypes.WAX_ON, true, b.getX() + 0.5, b.getY() + 0.6, b.getZ() + 0.5, 5, 0.3, 0.3, 0.3, 0.3);
	}

	private void show(int post, boolean on) {
		BlockPos b = teacher.post(post);
		BlockState s = trialLevel().getBlockState(b);
		p.connection.send(new ClientboundBlockUpdatePacket(b, on && s.is(TrainingPostBlock.BLOCK) ? s.setValue(TrainingPostBlock.LIT, true) : s));
	}

	/** They hit the block at {@code pos}. True: it was a post (the blow is ours, nothing breaks). */
	public boolean struck(BlockPos pos) {
		int post = -1;
		for (int i = 0; i < DojoBuilder.POSTS.length; i++) {
			BlockPos b = teacher.post(i);
			if (pos.equals(b) || pos.equals(b.below())) {
				post = i;
			}
		}
		if (post < 0) {
			return false;
		}
		if (!turn || ended) {
			return true;
		}
		if (post != order[at]) {
			note(SoundEvents.VILLAGER_NO, teacher.post(post), 0.7f, 0.9f);
			again("focus_wrong");
			return true;
		}
		light(post, 8);
		note(SoundEvents.PLAYER_ATTACK_STRONG, teacher.post(post), 0.9f, 1.1f);
		clock = 0;
		if (++at < length) {
			bar("focus_turn", at, length);
			return true;
		}
		note(SoundEvents.PLAYER_LEVELUP, p.blockPosition(), 0.5f, 1.4f);
		if (++length > LAST) {
			passed();
			return true;
		}
		turn = false;
		clock = -34;
		deal();
		return true;
	}

	private void again(String why) {
		bar(why);
		turn = false;
		clock = -40;
		deal();
	}

	@Override
	protected void clean() {
		if (lit >= 0) {
			show(lit, false);
			lit = -1;
		}
	}
}
