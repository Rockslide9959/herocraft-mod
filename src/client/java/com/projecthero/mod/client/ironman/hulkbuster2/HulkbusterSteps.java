package com.projecthero.mod.client.ironman.hulkbuster2;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManSuitUpSounds;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.11 Hulkbuster V2: every step is heard and throws up a little of what it lands on, on the frame the foot of {@link HulkbusterPose#gait} comes down. */
final class HulkbusterSteps {
	/** Which half stride each walker was on. */
	private static final Map<UUID, Integer> HALF = new HashMap<>();

	/** How much each wearer's legs are their own (last tick, this tick): 0 in flight and through a landing. */
	private static final Map<UUID, float[]> FREE = new HashMap<>();
	private static final int LANDING_TICKS = 14;

	private HulkbusterSteps() {
	}

	static float weight(net.minecraft.world.entity.player.Player p, float partial) {
		float[] f = FREE.get(p.getUUID());
		return f == null ? 0f : HulkbusterPose.smooth(Mth.lerp(partial, f[0], f[1]));
	}

	private static void free(AbstractClientPlayer p) {
		boolean walks = HulkbusterPose.walks(p);
		if (!walks && !FREE.containsKey(p.getUUID())) {
			return;
		}
		var a = com.projecthero.mod.client.ironman.IronManFlightPose.anim(p);
		boolean lands = a != null && p.level().getGameTime() - a.landStart < LANDING_TICKS;
		float[] f = FREE.computeIfAbsent(p.getUUID(), k -> new float[] { 1f, 1f }); // just stepped out of the suit-up: standing already
		f[0] = f[1];
		f[1] = Mth.clamp(f[1] + (walks && !lands ? 0.14f : -0.34f), 0f, 1f);
		if (!com.projecthero.mod.ironman.suit.EraThree.HULKBUSTER.equals(com.projecthero.mod.ironman.IronManArmor.wornSuitId(p))) {
			FREE.remove(p.getUUID());
		}
	}

	static void clear() {
		HALF.clear();
		FREE.clear();
	}

	static void tick(Minecraft mc, AbstractClientPlayer p) {
		free(p);
		if (!HulkbusterPose.walks(p) || !p.onGround() || p.isInvisible() || p.walkAnimation.speed(1f) < 0.12f) {
			HALF.remove(p.getUUID());
			return;
		}
		int half = Mth.floor(HulkbusterPose.phase(p, 1f) / Mth.PI);
		Integer was = HALF.put(p.getUUID(), half);
		if (was == null || was == half) {
			return;
		}
		boolean right = (half & 1) == 0;
		float yaw = p.yBodyRot * Mth.DEG_TO_RAD, side = right ? -0.45f : 0.45f;
		double x = p.getX() + Mth.cos(yaw) * side - Mth.sin(yaw) * 0.5, z = p.getZ() + Mth.sin(yaw) * side + Mth.cos(yaw) * 0.5;
		boolean me = p == mc.player;
		p.clientLevel.playLocalSound(x, p.getY(), z, IronManSuitUpSounds.HB_STEP, SoundSource.PLAYERS, me ? 0.35f : 0.55f, 0.92f + p.getRandom().nextFloat() * 0.12f, false);
		BlockState on = p.clientLevel.getBlockState(BlockPos.containing(x, p.getY() - 0.2, z));
		if (on.getRenderShape() != RenderShape.INVISIBLE) {
			for (int i = 0; i < 10; i++) {
				p.clientLevel.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, on), x + (p.getRandom().nextDouble() - 0.5) * 0.9, p.getY() + 0.1,
						z + (p.getRandom().nextDouble() - 0.5) * 0.9, 0, 0.1, 0);
			}
		}
	}
}
