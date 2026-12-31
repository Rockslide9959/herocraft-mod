package com.projecthero.mod.shangchi;

import java.util.List;

import com.projecthero.mod.shangchi.data.ShangState;
import com.projecthero.mod.shangchi.rings.RingPaths;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.Rings;
import com.projecthero.mod.shangchi.rings.RingsState;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): "hold up the world aswell by sending his rings into the sky and making them rotate in gigantic circles agains the planet and
 * pushing it away". He stands on the ground and all ten go up; who may do it, the game and what it is good for are everybody's
 * ({@code incursion.hold}). This is only what his rings and his body do meanwhile. The circles are drawn by {@code SkyRings}.
 */
public final class RingSky {
	/** How high over his feet they grow and shrink; ticks the giant circles take to be small again before the rings fly home. */
	public static final int UP = 24, SHRINK = 14;
	/** When he throws them (a clip's tick), and when they are up there and begin to grow. */
	public static final int THROW = 9, GROW = 21;

	private RingSky() {
	}

	/** All ten on his arms. Client-safe. */
	public static boolean ready(Player p) {
		return ShangChi.ringed(p) && Rings.onArms(p) == RingsState.COUNT;
	}

	/** They are up there: no move of his works. Client-safe. */
	public static boolean up(Player p) {
		return Rings.peek(p).shape(RingShape.SKY) != null;
	}

	public static int colour(Player p) {
		ShangState s = ShangChi.peek(p);
		return s == null ? RingColour.ORANGE : s.ringColour;
	}

	public static boolean start(ServerPlayer p) {
		if (!ready(p)) {
			return false;
		}
		ShangMoves.breakOff(p);
		List<Integer> all = Rings.gather(p, RingsState.COUNT);
		if (all.size() < RingsState.COUNT) {
			return false;
		}
		Vec3 up = p.position().add(0, UP, 0);
		Rings.form(p, new RingShape(RingShape.SKY, ShangChi.now(p), 0L, up, Vec3.ZERO, -1, 0f, RingsState.COUNT), all, 0);
		ShangChi.anim(p, ShangAnim.SKY_HOLD);
		ShangChi.sound(p, SoundEvents.CHAIN_BREAK, 1.2f, 0.7f);
		ShangChi.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.6f);
		return true;
	}

	public static void tick(ServerPlayer p, int ticks, float push) {
		if (ticks == THROW) {
			ShangChi.sound(p, SoundEvents.BREEZE_SHOOT, 2f, 0.6f);
			ShangChi.sound(p, SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.6f, 0.7f);
			p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 24, 0.7, 0.05, 0.7, 0.08);
		} else if (ticks == GROW + 6) {
			ShangChi.sound(p.serverLevel(), p.position().add(0, UP, 0), SoundEvents.BELL_RESONATE, 5f, 0.5f);
			ShangChi.sound(p.serverLevel(), p.position().add(0, UP, 0), SoundEvents.CHAIN_PLACE, 5f, 0.5f);
		} else if (ticks > GROW && ticks % Math.max(10, 26 - (int) (push * 16)) == 0) { // the faster they turn
			ShangChi.sound(p.serverLevel(), p.position().add(0, UP * 0.5, 0), SoundEvents.BREEZE_WHIRL, 2.4f, 0.5f + push * 0.5f);
		}
	}

	/** Let go, or {@code thrown}: his strength is gone. The rings shrink and fly back to his arms. */
	public static void end(ServerPlayer p, boolean thrown) {
		if (!up(p)) {
			return; // dead or gone: they are back on his arms already
		}
		Rings.end(p, RingShape.SKY, SHRINK);
		if (ShangChi.state(p).anim == ShangAnim.SKY_HOLD) {
			ShangChi.anim(p, thrown ? ShangAnim.SKY_FALL : ShangAnim.CALL);
		}
		ShangChi.sound(p.serverLevel(), p.position().add(0, UP * 0.6, 0), SoundEvents.TRIDENT_RETURN, 3f, 0.6f);
	}

	/** Where ring {@code idx} waits. */
	public static Vec3 place(RingShape s, int idx) {
		return RingPaths.sky(s.a(), idx);
	}
}
