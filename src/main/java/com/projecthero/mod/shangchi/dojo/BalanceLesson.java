package com.projecthero.mod.shangchi.dojo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** The second lesson, <b>Balance</b>: over the nine poles, one by one, to the bell. Water or ground: back to the start, and again. */
public final class BalanceLesson extends Lesson {
	/** The last pole they stood on, 0 = the start. */
	private int on = -1, clock;

	BalanceLesson(MartialArtist teacher, ServerPlayer p) {
		super(teacher, p);
	}

	public int pole() {
		return on;
	}

	@Override
	protected void tick() {
		clock++;
		if (clock % 6 == 0) { // which one is next, for their eyes only
			BlockPos n = on < 0 ? teacher.at(DojoBuilder.START) : on >= DojoBuilder.POLES.length ? teacher.at(DojoBuilder.GOAL) : teacher.at(DojoBuilder.POLES[on]);
			((ServerLevel) trialLevel()).sendParticles(p, ParticleTypes.WAX_ON, true, n.getX() + 0.5, n.getY() + 1.15, n.getZ() + 0.5, 4, 0.25, 0.05, 0.25, 0.1);
		}
		if (on < 0) {
			if (clock % 40 == 1) {
				bar("balance_start");
			}
			if (over(DojoBuilder.START, 1.6) && p.onGround()) {
				on = 0;
				bar("balance_go", 0, DojoBuilder.POLES.length);
				note(SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), p.blockPosition(), 1, 0.8f);
			}
			return;
		}
		if (on == DojoBuilder.POLES.length && over(DojoBuilder.GOAL, 1.7) && p.onGround()) {
			trialLevel().playSound(null, teacher.at(DojoBuilder.GOAL), SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.BLOCKS, 1.2f, 1);
			passed();
			return;
		}
		if (p.onGround()) {
			for (int i = 0; i < DojoBuilder.POLES.length; i++) {
				if (over(DojoBuilder.POLES[i], 0.85)) {
					if (i == on) {
						on++;
						bar("balance_go", on, DojoBuilder.POLES.length);
						note(SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), p.blockPosition(), 1, 0.8f + 0.1f * on);
					} else if (i > on) {
						back("balance_order");
					}
					return;
				}
			}
			if (on == 0 && over(DojoBuilder.START, 2.6)) {
				return;
			}
			back("balance_fell");
		} else if (p.isInWater() || p.getY() < teacher.at(DojoBuilder.START).getY() + 0.4) {
			back("balance_fell");
		}
	}

	/** Do their feet stand on the block at local {@code b}? */
	private boolean over(BlockPos b, double wide) {
		Vec3 d = p.position().subtract(Vec3.atBottomCenterOf(teacher.at(b)));
		return Math.abs(d.x) < wide && Math.abs(d.z) < wide && d.y > 0.4 && d.y < 1.3;
	}

	private void back(String why) {
		on = -1;
		clock = 1;
		bar(why);
		note(SoundEvents.PLAYER_SPLASH, p.blockPosition(), 0.5f, 1.2f);
		Vec3 to = Vec3.atBottomCenterOf(teacher.at(DojoBuilder.START)).add(0, 1, 0), look = Vec3.atCenterOf(teacher.at(DojoBuilder.POLES[1])).subtract(to);
		p.teleportTo((ServerLevel) trialLevel(), to.x, to.y, to.z, (float) Math.toDegrees(Math.atan2(-look.x, look.z)), 15);
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		p.resetFallDistance();
	}
}
