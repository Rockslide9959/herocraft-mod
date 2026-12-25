package com.projecthero.mod.ironman.ability.era1.sneakc;

import java.util.List;

import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManBlockBreak;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves;
import com.projecthero.mod.network.EraTwoSneakCPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user) Mk VIII Space, Sneak + tap C: <b>Asteroid Throw</b>. A chunk of the ground in front tears loose in a purple-white
 * gravity hold, floats up over the raised hand, and is hurled along the aim; it breaks apart on the first thing it meets, hard on what
 * it struck and lighter round it. The chunk is only drawn. The ground keeps its blocks unless mobGriefing and the mod's terrain switch
 * are both on.
 */
public final class Mk8AsteroidThrow {
	public static final String ID = "e2mk8_asteroid_throw";
	public static final float DAMAGE = 20f;
	public static final float SPLASH_DAMAGE = 11f;
	public static final double SPLASH_RADIUS = 3.5;
	public static final double KNOCK = 1.3;
	public static final double SPEED = 1.6;
	public static final double RANGE = 48.0;
	/** How wide it sweeps. */
	public static final double WIDTH = 0.9;
	/** The ground has to be within this many blocks below. */
	public static final double REACH_DOWN = 16.0;
	/** Up out of the ground, then let go. */
	public static final int RISE_TICKS = 12;
	public static final int HURL_TICK = 18;
	/** The hole, with mobGriefing. */
	public static final int HOLE_RADIUS = 1;
	public static final int COOLDOWN_TICKS = 8 * 20;
	public static final float ENERGY = 18f;
	public static final int POSE_TICKS = 28;

	private Mk8AsteroidThrow() {
	}

	public static void registerSneakC() {
		IronManSneakC.register(EraTwoMk8Moves.SUIT, IronManSneakC.tap(ID, COOLDOWN_TICKS, DAMAGE, Items.CHISELED_DEEPSLATE, ENERGY), (p, pressed) -> {
			if (pressed && rip(p)) {
				IronManSneakC.wentOff(p, EraTwoMk8Moves.SUIT);
			}
		});
	}

	/** Where the chunk hangs for a wearer at {@code feet} facing {@code yaw}. Both sides. */
	public static Vec3 hold(Vec3 feet, float yaw, double height) {
		Vec3 f = Vec3.directionFromRotation(0f, yaw);
		return feet.add(f.scale(0.9)).add(f.cross(new Vec3(0, 1, 0)).scale(0.5)).add(0, height + 1.35, 0);
	}

	/** False (and nothing spent) with no ground in reach. */
	static boolean rip(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		Vec3 from = p.position().add(0, 1, 0), over = from.add(EraTwoSneakC.flat(p).scale(2.6));
		BlockHitResult wall = level.clip(new ClipContext(from, over, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (wall.getType() != HitResult.Type.MISS) {
			over = from.lerp(wall.getLocation(), 0.7);
		}
		BlockHitResult hit = level.clip(new ClipContext(over, over.subtract(0, REACH_DOWN + 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (hit.getType() == HitResult.Type.MISS) {
			EraTwoSneakC.say(p, "no_ground");
			return false;
		}
		BlockPos pos = hit.getBlockPos();
		BlockState block = level.getBlockState(pos);
		if (block.getRenderShape() != RenderShape.MODEL) {
			block = Blocks.STONE.defaultBlockState();
		}
		Vec3 at = hit.getLocation();
		if (AbilityHelpers.canGrief() && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
			IronManBlockBreak.breakCluster(level, p, pos, HOLE_RADIUS);
		}
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block), at.x, at.y + 0.1, at.z, 50, 0.7, 0.15, 0.7, 0.2);
		IronManAbilityFx.play(p, EraTwoSneakC.POSE_ASTEROID, POSE_TICKS);
		EraTwoSneakC.fx(p, EraTwoSneakCPayload.RIP, at, Vec3.ZERO, Block.getId(block));
		EraOneMk34Access.soundAt(level, at, block.getSoundType().getBreakSound(), 1.4f, 0.5f);
		EraOneMk34Access.soundAt(level, at, SoundEvents.WARDEN_DIG, 0.7f, 1.3f);
		EraOneMk34Access.sound(p, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.7f);
		EraTwoSneakC.start(p, new Rock(p, block));
		return true;
	}

	private static final class Rock extends EraTwoSneakC.Run {
		private final BlockState block;
		private Vec3 pos, way;
		private double flown;

		Rock(ServerPlayer p, BlockState block) {
			super(p, EraTwoMk8Moves.SUIT);
			this.block = block;
		}

		@Override
		boolean needsSuit() {
			return pos == null; // thrown, it flies on
		}

		@Override
		boolean tick(ServerPlayer p, ServerLevel level) {
			if (age < HURL_TICK) {
				return true;
			}
			if (pos == null) {
				hurl(p, level);
				return true;
			}
			Vec3 next = pos.add(way.scale(SPEED));
			BlockHitResult wall = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			boolean blocked = wall.getType() != HitResult.Type.MISS;
			Vec3 end = blocked ? wall.getLocation() : next;
			List<LivingEntity> met = EraOneMk34Access.along(p, pos, end, WIDTH);
			flown += SPEED;
			if (met.isEmpty() && !blocked && flown < RANGE) {
				pos = next;
				return true;
			}
			LivingEntity struck = met.isEmpty() ? null : met.get(0);
			shatter(p, level, struck != null ? EraOneMk34Access.centre(struck) : end.subtract(way.scale(0.3)), struck);
			return false;
		}

		private void hurl(ServerPlayer p, ServerLevel level) {
			Vec3 eye = p.getEyePosition();
			pos = hold(p.position(), p.getYRot(), p.getBbHeight());
			BlockHitResult roof = level.clip(new ClipContext(eye, pos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			if (roof.getType() != HitResult.Type.MISS) {
				pos = eye;
			}
			LivingEntity aimed = EraOneMk34Access.target(p, RANGE);
			Vec3 to = aimed != null ? EraOneMk34Access.centre(aimed) : EraOneMk34Access.aimPoint(p, RANGE);
			way = to.distanceTo(pos) < 0.5 ? p.getLookAngle() : to.subtract(pos).normalize(); // onto the crosshair, from over the shoulder
			EraTwoSneakC.fx(p, EraTwoSneakCPayload.HURL, pos, way.scale(SPEED), Block.getId(block));
			EraOneMk34Access.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.6f, 1.7f);
			EraOneMk34Access.sound(p, SoundEvents.TRIDENT_THROW.value(), 1.2f, 0.5f);
		}

		private void shatter(ServerPlayer p, ServerLevel level, Vec3 at, LivingEntity struck) {
			if (struck != null && EraOneMk34Access.hit(p, struck, DAMAGE)) {
				EraOneMk34Access.shove(struck, struck.position().subtract(way), KNOCK, 0.35);
			}
			for (LivingEntity e : EraOneMk34Access.around(p, at, SPLASH_RADIUS)) {
				if (e != struck && EraOneMk34Access.hit(p, e, SPLASH_DAMAGE)) {
					EraOneMk34Access.shove(e, at, KNOCK * 0.6, 0.25);
				}
			}
			EraTwoSneakC.fx(p, EraTwoSneakCPayload.SHATTER, at, way, Block.getId(block));
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block), at.x, at.y, at.z, 90, 0.7, 0.7, 0.7, 0.3);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 40, 0.4, 0.4, 0.4, 0.15);
			EraOneMk34Access.soundAt(level, at, block.getSoundType().getBreakSound(), 1.6f, 0.45f);
			EraOneMk34Access.soundAt(level, at, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 1.2f);
			EraOneMk34Access.soundAt(level, at, IronManSounds.ENERGY_IMPACT, 0.7f, 0.6f);
		}
	}
}
