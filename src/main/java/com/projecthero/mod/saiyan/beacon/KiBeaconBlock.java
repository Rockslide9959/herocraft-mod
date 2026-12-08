package com.projecthero.mod.saiyan.beacon;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.saiyan.network.KiBeaconNamePayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Ki Beacon: a Saiyan can travel to it from the Instant Transmission menu (hold X). Anyone may place one, up to
 * {@link KiBeacons#MAX_EACH} each; its owner names it when it goes down and by right-clicking it. Only the owner or an op can break it
 * ({@link KiTransmission}), and it comes away quickly for them: the hardness is for everything else that breaks blocks.
 */
public class KiBeaconBlock extends Block {
	public static final MapCodec<KiBeaconBlock> CODEC = simpleCodec(KiBeaconBlock::new);
	private static final VoxelShape SHAPE = Shapes.or(box(1, 0, 1, 15, 3, 15), box(3, 3, 3, 13, 5, 13), box(4, 5, 4, 12, 15, 12));
	private static final DustParticleOptions KI = new DustParticleOptions(new Vector3f(0.31f, 0.71f, 1f), 0.7f);

	public KiBeaconBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	/** A second and a half with anything. */
	@Override
	protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
		return 1f / 30f;
	}

	@Nullable
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		if (context.getPlayer() instanceof ServerPlayer p && full(p)) {
			p.inventoryMenu.sendAllDataToRemote(); // their client already took one off the stack
			return null;
		}
		return super.getStateForPlacement(context);
	}

	private static boolean full(ServerPlayer p) {
		if (KiBeacons.get(p.server).count(p.getUUID()) < KiBeacons.MAX_EACH) {
			return false;
		}
		p.displayClientMessage(Component.translatable("message.projecthero.ki_beacon.full", KiBeacons.MAX_EACH).withStyle(ChatFormatting.RED), true);
		return true;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		if (placer instanceof ServerPlayer p) {
			claim(p, GlobalPos.of(level.dimension(), pos.immutable()));
		}
	}

	private static void claim(ServerPlayer p, GlobalPos at) {
		ask(p, KiBeacons.get(p.server).add(at, p), true);
	}

	private static void ask(ServerPlayer p, KiBeacons.Beacon b, boolean fresh) {
		if (p.connection != null) {
			ServerPlayNetworking.send(p, new KiBeaconNamePayload(b.at().pos(), b.name(), fresh));
		}
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer p) {
			GlobalPos at = GlobalPos.of(level.dimension(), pos.immutable());
			KiBeacons.Beacon b = KiBeacons.get(p.server).at(at);
			if (b == null) { // set down by a command: the first to touch it gets it
				if (!full(p)) {
					claim(p, at);
				}
			} else if (KiBeacons.mayChange(b, p)) {
				ask(p, b, false);
			} else {
				p.displayClientMessage(Component.translatable("message.projecthero.ki_beacon.other", b.name(), b.ownerName()).withStyle(ChatFormatting.AQUA), true);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
		if (!state.is(now.getBlock()) && level instanceof ServerLevel sl) {
			KiBeacons.get(sl.getServer()).remove(GlobalPos.of(level.dimension(), pos.immutable()));
		}
		super.onRemove(state, level, pos, now, moved);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		for (int i = 0; i < 2; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			level.addParticle(KI, pos.getX() + 0.5 + Math.cos(a) * 0.45, pos.getY() + 0.3 + random.nextDouble() * 0.5, pos.getZ() + 0.5 + Math.sin(a) * 0.45, 0, 0.05, 0);
		}
		if (random.nextInt(4) == 0) {
			level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 0, 0.06, 0);
		}
	}
}
