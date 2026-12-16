package com.projecthero.mod.prison.block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.prison.item.PrisonKeycardItem;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7 Supervillain Prison: a <b>Security Gate</b> -- heavy steel panels that seal a wing. Unbreakable. A whole gate
 * (every touching panel of the same lock, up to {@link #MAX_PANELS}) opens at once and is gone for good:
 * <ul>
 * <li>{@link Lock#SECURITY} -- the Security Wing; a Security Keycard (the Guard Captain carries it) or a Warden's Keycard.</li>
 * <li>{@link Lock#WARDEN} -- the Warden's Office; only the Warden's Keycard (the Warden carries it).</li>
 * <li>{@link Lock#CONTAINMENT} -- Special Containment; no card opens it. The Containment Relay opens it once the three
 * breakers are back on ({@link ContainmentRelayBlock}).</li>
 * <li>{@link Lock#VAULT} -- the evidence vault; opens when Subject Zero is stopped.</li>
 * </ul>
 * No alarm code: this is the prison's own lock (the old alarm Blast Doors are not used here).
 */
public class SecurityGateBlock extends Block {
	public enum Lock implements StringRepresentable {
		SECURITY("security", 0x4FA3FF), WARDEN("warden", 0xE8B04A), CONTAINMENT("containment", 0xFF5A3C), VAULT("vault", 0xB35CFF);

		private final String name;
		private final int colour;

		Lock(String name, int colour) {
			this.name = name;
			this.colour = colour;
		}

		@Override
		public String getSerializedName() {
			return name;
		}

		public int colour() {
			return colour;
		}

		/** Whether a keycard can open this lock at all. */
		public boolean takesCard() {
			return this == SECURITY || this == WARDEN;
		}
	}

	public static final MapCodec<SecurityGateBlock> CODEC = simpleCodec(SecurityGateBlock::new);
	public static final EnumProperty<Lock> LOCK = EnumProperty.create("lock", Lock.class);
	public static final int MAX_PANELS = 96;

	public SecurityGateBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(LOCK, Lock.SECURITY));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LOCK);
	}

	@Override
	protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		if (!(stack.getItem() instanceof PrisonKeycardItem card)) {
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (level instanceof ServerLevel server) {
			Lock lock = state.getValue(LOCK);
			if (card.opens(lock)) {
				int n = open(server, pos);
				player.displayClientMessage(Component.translatable("block.projecthero.security_gate.opened",
						Component.translatable("block.projecthero.security_gate.lock." + lock.getSerializedName()))
						.withStyle(s -> s.withColor(lock.colour())), true);
				return n > 0 ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
			}
			server.playSound(null, pos, SoundEvents.VAULT_INSERT_ITEM_FAIL, SoundSource.BLOCKS, 1f, 0.8f);
			player.displayClientMessage(Component.translatable(lock.takesCard() ? "block.projecthero.security_gate.wrong_card"
					: "block.projecthero.security_gate.no_card." + lock.getSerializedName()).withStyle(ChatFormatting.RED), true);
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			Lock lock = state.getValue(LOCK);
			player.displayClientMessage(Component.translatable("block.projecthero.security_gate.locked." + lock.getSerializedName())
					.withStyle(s -> s.withColor(lock.colour())), true);
			level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.6f, 0.6f);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	/** Every panel of the gate at {@code start} (same lock, touching), at most {@link #MAX_PANELS}. */
	public static List<BlockPos> panels(Level level, BlockPos start) {
		BlockState first = level.getBlockState(start);
		List<BlockPos> out = new ArrayList<>();
		if (!(first.getBlock() instanceof SecurityGateBlock)) {
			return out;
		}
		Lock lock = first.getValue(LOCK);
		Set<BlockPos> seen = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		queue.add(start.immutable());
		seen.add(start.immutable());
		while (!queue.isEmpty() && out.size() < MAX_PANELS) {
			BlockPos p = queue.poll();
			out.add(p);
			for (Direction d : Direction.values()) {
				BlockPos n = p.relative(d);
				if (seen.add(n)) {
					BlockState s = level.getBlockState(n);
					if (s.getBlock() instanceof SecurityGateBlock && s.getValue(LOCK) == lock) {
						queue.add(n);
					}
				}
			}
		}
		return out;
	}

	/** Opens (removes) the whole gate at {@code start}. Returns how many panels went. */
	public static int open(ServerLevel level, BlockPos start) {
		List<BlockPos> door = panels(level, start);
		for (BlockPos p : door) {
			level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
			level.sendParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.01);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.05);
		}
		if (!door.isEmpty()) {
			level.playSound(null, start, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.4f, 0.5f);
			level.playSound(null, start, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.2f, 0.6f);
			level.playSound(null, start, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1f, 1.6f);
		}
		return door.size();
	}
}
