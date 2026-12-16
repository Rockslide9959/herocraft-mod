package com.projecthero.mod.coraltemple.block;

import java.util.List;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the <b>Urchin Trap</b> -- a spiny wall block that watches {@value #RANGE} blocks straight out of its face (one
 * block either side of its row) and fires a poisoned urchin spine (an arrow with Poison I, 4 s) at the first player it
 * sees, then rests {@value #COOLDOWN} ticks. Breaking it (pickaxe) disarms it. The ticker is a block entity because
 * worldgen can't schedule block ticks.
 */
public class UrchinTrapBlock extends BaseEntityBlock {
	public static final MapCodec<UrchinTrapBlock> CODEC = simpleCodec(UrchinTrapBlock::new);
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
	public static final int RANGE = 9;
	public static final int COOLDOWN = 30;

	public UrchinTrapBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new Entity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, CoralTempleBlocks.URCHIN_TRAP_BE, Entity::serverTick);
	}

	/** The watched box in front of a trap at {@code pos} facing {@code f}. */
	public static AABB watch(BlockPos pos, Direction f) {
		BlockPos a = pos.relative(f, 1).below();
		BlockPos b = pos.relative(f, RANGE).above();
		return AABB.encapsulatingFullBlocks(a, b);
	}

	/** True when {@code p} is in the lane in front of the trap with nothing solid between them. */
	public static boolean canSee(ServerLevel level, BlockPos pos, Direction f, Player p) {
		if (!watch(pos, f).intersects(p.getBoundingBox())) {
			return false;
		}
		Vec3 from = Vec3.atCenterOf(pos).add(f.getStepX() * 0.7, 0, f.getStepZ() * 0.7);
		return level.clip(new ClipContext(from, p.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p))
				.getType() == HitResult.Type.MISS;
	}

	/** Fires one spine at {@code target} (test hook too). */
	public static Arrow fire(ServerLevel level, BlockPos pos, Direction f, Player target) {
		Vec3 from = Vec3.atCenterOf(pos).add(f.getStepX() * 0.7, 0, f.getStepZ() * 0.7);
		Arrow spine = new Arrow(level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
		spine.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
		spine.pickup = AbstractArrow.Pickup.DISALLOWED;
		spine.setBaseDamage(1.5);
		Vec3 aim = target.getEyePosition().subtract(0, 0.4, 0).subtract(from);
		spine.shoot(aim.x, aim.y, aim.z, 2.2f, 1.5f);
		level.addFreshEntity(spine);
		level.playSound(null, pos, SoundEvents.TRIDENT_THROW.value(), SoundSource.BLOCKS, 0.9f, 1.6f);
		level.sendParticles(ParticleTypes.BUBBLE_POP, from.x, from.y, from.z, 6, 0.15, 0.15, 0.15, 0.05);
		return spine;
	}

	public static class Entity extends BlockEntity {
		private int cooldown;

		public Entity(BlockPos pos, BlockState state) {
			super(CoralTempleBlocks.URCHIN_TRAP_BE, pos, state);
		}

		/** Ticks left before it can fire again (above 0 right after a shot). */
		public int cooldown() {
			return cooldown;
		}

		public static void serverTick(Level level, BlockPos pos, BlockState state, Entity be) {
			if (be.cooldown > 0) {
				be.cooldown--;
				return;
			}
			if (level.getGameTime() % 5 != 0 || !(level instanceof ServerLevel server)) {
				return;
			}
			scan(server, pos, state, be);
		}

		/** One look down the lane: fires at the first visible survival player and starts the cooldown (test hook too). */
		public static boolean scan(ServerLevel server, BlockPos pos, BlockState state, Entity be) {
			Direction f = state.getValue(FACING);
			List<Player> seen = server.getEntitiesOfClass(Player.class, watch(pos, f),
					p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
			for (Player p : seen) {
				if (canSee(server, pos, f, p)) {
					fire(server, pos, f, p);
					be.cooldown = COOLDOWN;
					return true;
				}
			}
			return false;
		}
	}
}
