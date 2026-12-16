package com.projecthero.mod.hideout.puzzle;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the hidden mechanism behind a hideout's secret room. Its block entity watches the puzzle's inputs and, once
 * the puzzle is solved, clears the gate (a wall section or a bookcase) for good. Kinds ({@link Kind}):
 * <ul>
 * <li>{@code LEVERS}: every lever in the right position (lit candle = up);</li>
 * <li>{@code LIGHTS}: each lever flips its lamp and the next one; light all four;</li>
 * <li>{@code PLATES}: step on the plates in order (by their candle counts); a wrong step resets it and fires arrows;</li>
 * <li>{@code POWER}: any redstone signal reaching the lock -- a hidden button on it, or a target block beside it.</li>
 * </ul>
 * It looks like a chiseled bookshelf, so the hidden-switch kind hides among real ones.
 */
public class PuzzleLockBlock extends BaseEntityBlock {
	public static final MapCodec<PuzzleLockBlock> CODEC = simpleCodec(PuzzleLockBlock::new);
	public static final BooleanProperty SOLVED = BooleanProperty.create("solved");

	public enum Kind {
		LEVERS, LIGHTS, PLATES, POWER
	}

	public PuzzleLockBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(SOLVED, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(SOLVED);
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
		return level.isClientSide() || state.getValue(SOLVED) ? null
				: createTickerHelper(type, PuzzleBlocks.PUZZLE_LOCK_ENTITY, (l, p, s, be) -> be.serverTick((ServerLevel) l, p, s));
	}

	public static class Entity extends BlockEntity {
		public Kind kind = Kind.POWER;
		/** Lever / plate positions (world). */
		public final List<BlockPos> inputs = new ArrayList<>();
		/** LEVERS: 1 = must be up; PLATES: the step index of each plate. */
		public int[] values = new int[0];
		/** LIGHTS: the lamps (world), lamp i flipped by levers i and i-1. */
		public final List<BlockPos> lamps = new ArrayList<>();
		/** LIGHTS: the starting lamp pattern (bit i = lamp i lit with every lever down). */
		public int lampStart;
		/** PLATES: where a wrong step's arrows come from (world). */
		public final List<BlockPos> arrowSlits = new ArrayList<>();
		/** The gate cleared when solved (world, inclusive). */
		public BlockPos gateMin = BlockPos.ZERO;
		public BlockPos gateMax = BlockPos.ZERO;
		public int progress;
		private int lastMask;
		private int clock;

		public Entity(BlockPos pos, BlockState state) {
			super(PuzzleBlocks.PUZZLE_LOCK_ENTITY, pos, state);
		}

		void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
			if (++clock % 4 != 0) {
				return;
			}
			if (check(level, pos)) {
				solve(level, pos, state);
			}
		}

		/** True if the puzzle is solved right now (PLATES also advances / resets its sequence here). */
		public boolean check(ServerLevel level, BlockPos pos) {
			switch (kind) {
				case POWER -> {
					return level.hasNeighborSignal(pos);
				}
				case LEVERS -> {
					for (int i = 0; i < inputs.size(); i++) {
						if (leverUp(level, inputs.get(i)) != (values[i] == 1)) {
							return false;
						}
					}
					return !inputs.isEmpty();
				}
				case LIGHTS -> {
					int lit = lights(level);
					for (int i = 0; i < lamps.size(); i++) {
						BlockPos lp = lamps.get(i);
						BlockState ls = level.getBlockState(lp);
						boolean on = ((lit >> i) & 1) == 1;
						if (ls.hasProperty(RedstoneLampBlock.LIT) && ls.getValue(RedstoneLampBlock.LIT) != on) {
							level.setBlock(lp, ls.setValue(RedstoneLampBlock.LIT, on), 2);
						}
					}
					return !lamps.isEmpty() && lit == (1 << lamps.size()) - 1;
				}
				case PLATES -> {
					int mask = 0;
					for (int i = 0; i < inputs.size(); i++) {
						BlockPos p = inputs.get(i);
						if (!level.getEntitiesOfClass(Player.class, new AABB(p).setMaxY(p.getY() + 0.6), pl -> !pl.isSpectator()).isEmpty()) {
							mask |= 1 << i;
						}
					}
					int fresh = mask & ~lastMask;
					lastMask = mask;
					for (int i = 0; i < inputs.size(); i++) {
						if (((fresh >> i) & 1) == 0) {
							continue;
						}
						if (values[i] == progress) {
							progress++;
							level.playSound(null, inputs.get(i), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.0f, 0.7f + 0.2f * progress);
						} else {
							wrong(level, inputs.get(i));
						}
					}
					return progress >= inputs.size() && !inputs.isEmpty();
				}
			}
			return false;
		}

		/** LIGHTS: the lamp pattern for the current lever positions. */
		public int lights(Level level) {
			int n = lamps.size();
			int lit = lampStart;
			for (int i = 0; i < inputs.size() && n > 0; i++) {
				if (leverUp(level, inputs.get(i))) {
					lit ^= 1 << (i % n);
					lit ^= 1 << ((i + 1) % n);
				}
			}
			return lit & ((1 << n) - 1);
		}

		private void wrong(ServerLevel level, BlockPos plate) {
			progress = 0;
			level.playSound(null, plate, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.0f, 0.5f);
			Player target = level.getNearestPlayer(plate.getX() + 0.5, plate.getY(), plate.getZ() + 0.5, 6, false);
			if (target == null) {
				return;
			}
			for (BlockPos slit : arrowSlits) {
				Vec3 from = Vec3.atCenterOf(slit);
				Vec3 to = target.getEyePosition().subtract(0, 0.4, 0);
				Vec3 d = to.subtract(from).normalize();
				Arrow a = new Arrow(level, from.x + d.x * 0.7, from.y + d.y * 0.7, from.z + d.z * 0.7, new ItemStack(Items.ARROW), null);
				a.pickup = AbstractArrow.Pickup.DISALLOWED;
				a.shoot(d.x, d.y, d.z, 1.6f, 1.0f);
				level.addFreshEntity(a);
				level.playSound(null, slit, SoundEvents.DISPENSER_LAUNCH, SoundSource.BLOCKS, 1.0f, 1.2f);
			}
		}

		/** Opens the gate for good. */
		public void solve(ServerLevel level, BlockPos pos, BlockState state) {
			level.setBlock(pos, state.setValue(SOLVED, true), 3);
			int minX = Math.min(gateMin.getX(), gateMax.getX()), maxX = Math.max(gateMin.getX(), gateMax.getX());
			int minY = Math.min(gateMin.getY(), gateMax.getY()), maxY = Math.max(gateMin.getY(), gateMax.getY());
			int minZ = Math.min(gateMin.getZ(), gateMax.getZ()), maxZ = Math.max(gateMin.getZ(), gateMax.getZ());
			for (BlockPos p : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
				if (!level.getBlockState(p).isAir() && !p.equals(pos)) {
					level.sendParticles(ParticleTypes.POOF, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.02);
					level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
				}
			}
			Vec3 c = new Vec3((minX + maxX) / 2.0 + 0.5, (minY + maxY) / 2.0 + 0.5, (minZ + maxZ) / 2.0 + 0.5);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.0f, 0.5f);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.CHISELED_BOOKSHELF_PICKUP_ENCHANTED, SoundSource.BLOCKS, 1.0f, 0.8f);
			for (ServerPlayer p : level.getPlayers(pl -> pl.distanceToSqr(c) < 24 * 24)) {
				p.displayClientMessage(Component.translatable("projecthero.puzzle.solved").withStyle(s -> s.withColor(0xE8C060)), true);
			}
			setChanged();
		}

		private static boolean leverUp(Level level, BlockPos p) {
			BlockState s = level.getBlockState(p);
			return s.getBlock() instanceof LeverBlock && s.getValue(LeverBlock.POWERED);
		}

		@Override
		protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
			super.saveAdditional(tag, registries);
			tag.putString("Kind", kind.name());
			tag.put("Inputs", longs(inputs));
			tag.putIntArray("Values", values);
			tag.put("Lamps", longs(lamps));
			tag.putInt("LampStart", lampStart);
			tag.put("Slits", longs(arrowSlits));
			tag.putLong("GateMin", gateMin.asLong());
			tag.putLong("GateMax", gateMax.asLong());
			tag.putInt("Progress", progress);
		}

		@Override
		protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
			super.loadAdditional(tag, registries);
			try {
				kind = Kind.valueOf(tag.getString("Kind"));
			} catch (IllegalArgumentException e) {
				kind = Kind.POWER;
			}
			read(tag.getList("Inputs", Tag.TAG_LONG), inputs);
			values = tag.getIntArray("Values");
			read(tag.getList("Lamps", Tag.TAG_LONG), lamps);
			lampStart = tag.getInt("LampStart");
			read(tag.getList("Slits", Tag.TAG_LONG), arrowSlits);
			gateMin = BlockPos.of(tag.getLong("GateMin"));
			gateMax = BlockPos.of(tag.getLong("GateMax"));
			progress = tag.getInt("Progress");
		}

		private static ListTag longs(List<BlockPos> list) {
			ListTag l = new ListTag();
			for (BlockPos p : list) {
				l.add(LongTag.valueOf(p.asLong()));
			}
			return l;
		}

		private static void read(ListTag l, List<BlockPos> into) {
			into.clear();
			for (int i = 0; i < l.size(); i++) {
				into.add(BlockPos.of(((LongTag) l.get(i)).getAsLong()));
			}
		}
	}
}
