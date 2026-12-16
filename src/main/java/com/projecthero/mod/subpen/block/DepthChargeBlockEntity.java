package com.projecthero.mod.subpen.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * v0.18.7: the depth-charge rack's brain. Every {@link #SCAN_TICKS} it looks for a survival / adventure player within
 * {@link #REACH} horizontally and {@link #DROP} below it; on a find it marks the floor under that player and ticks for
 * {@link #FUSE_TICKS}, then the charge drops and bursts on the mark: up to {@link #DAMAGE} within {@link #BLAST_RADIUS}
 * (less with distance), a throw and Slowness; no block damage. Rests {@link #REST_TICKS}. All transient.
 */
public class DepthChargeBlockEntity extends BlockEntity {
	public static final double REACH = 3.5;
	public static final int DROP = 7;
	public static final int SCAN_TICKS = 5;
	public static final int FUSE_TICKS = 26;
	public static final int REST_TICKS = 80;
	public static final double BLAST_RADIUS = 3.5;
	public static final float DAMAGE = 9f;
	private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1f, 0.15f, 0.1f), 1.4f);

	private int cooldown = 20;
	private int fuse = -1;
	private Vec3 mark;
	private int bursts;

	public DepthChargeBlockEntity(BlockPos pos, BlockState state) {
		super(SubPenBlocks.CHARGE_BE, pos, state);
	}

	/** Test seam: charges burst since load. */
	public int bursts() {
		return bursts;
	}

	public boolean armed() {
		return fuse >= 0;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, DepthChargeBlockEntity be) {
		if (level instanceof ServerLevel server) {
			be.tick(server);
		}
	}

	void tick(ServerLevel level) {
		if (fuse >= 0) {
			if (mark != null && fuse % 3 == 0) {
				for (int i = 0; i < 10; i++) {
					double a = i * Math.PI * 2 / 10 + fuse * 0.1;
					level.sendParticles(RED, mark.x + Math.cos(a) * 1.6, mark.y + 0.1, mark.z + Math.sin(a) * 1.6, 1, 0, 0, 0, 0);
				}
			}
			if (fuse % 6 == 0) {
				level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, 1.4f, 1.0f + (FUSE_TICKS - fuse) * 0.03f);
			}
			if (fuse == 6 && mark != null) {
				level.playSound(null, worldPosition, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.2f, 0.6f);
			}
			if (fuse < 6 && mark != null) {
				Vec3 top = Vec3.atBottomCenterOf(worldPosition);
				Vec3 p = top.lerp(mark, (6 - fuse) / 6.0);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0.0);
			}
			if (--fuse < 0) {
				if (mark != null) {
					burst(level, mark);
				}
				mark = null;
				cooldown = REST_TICKS;
			}
			return;
		}
		if (cooldown > 0) {
			cooldown--;
			return;
		}
		if (level.getGameTime() % SCAN_TICKS != 0) {
			return;
		}
		AABB zone = new AABB(worldPosition).inflate(REACH, 0, REACH).expandTowards(0, -DROP, 0);
		for (ServerPlayer p : level.players()) {
			if (p.gameMode.isSurvival() && p.isAlive() && zone.contains(p.position())) {
				armAt(level, p.position());
				return;
			}
		}
	}

	/** Arms the charge on the floor under {@code at} (tests / the harness). */
	public void armAt(ServerLevel level, Vec3 at) {
		BlockPos.MutableBlockPos m = BlockPos.containing(at).mutable();
		for (int i = 0; i < DROP + 2 && !level.getBlockState(m.below()).isFaceSturdy(level, m.below(), Direction.UP); i++) {
			m.move(Direction.DOWN);
		}
		mark = new Vec3(at.x, m.getY(), at.z);
		fuse = FUSE_TICKS;
		level.playSound(null, worldPosition, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1.0f, 0.7f);
	}

	/** A depth charge bursts at {@code at}. Returns how many were caught. */
	public int burst(ServerLevel level, Vec3 at) {
		bursts++;
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.2f, 0.6f);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y + 0.5, at.z, 40, 1.4, 0.8, 1.4, 0.1);
		int n = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(BLAST_RADIUS),
				e -> e.isAlive() && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			double d = e.position().distanceTo(at);
			if (d > BLAST_RADIUS) {
				continue;
			}
			float dmg = (float) Math.max(2.0, DAMAGE * (1.0 - d / (BLAST_RADIUS + 1.0)));
			e.hurt(level.damageSources().explosion(null, null), dmg);
			e.push(0, 0.7, 0);
			e.hurtMarked = true;
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
			n++;
		}
		return n;
	}
}
