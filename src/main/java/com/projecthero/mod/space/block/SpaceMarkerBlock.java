package com.projecthero.mod.space.block;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.17.7 space travel, phase 2: an invisible, unbreakable marker that the structures leave where phase 3 puts something.
 *
 * <pre>
 *   projecthero:ares_colossus_marker   inside the sealed dais at the centre of the Martian Ruins arena: where the Ares Colossus sleeps
 *   projecthero:pirate_spawner_marker  in the Pirate Outpost's spawner room, on the pedestal: where the Space Pirate spawner goes
 *   projecthero:moon_maw_marker        the centre of the Maw's floor (v0.18.2): where the Moon's boss rises
 * </pre>
 * The contract (docs/SPACE_REFERENCE.md, "Markers"): while {@link #AWAKE} is false, the marker's block entity checks every
 * second for a survival/adventure player within {@link Kind#radius} blocks and calls every listener registered with
 * {@link #onPlayerNear} for its kind. A listener spawns its thing and calls {@link #wake} so it fires only once (or removes the
 * marker). With no listener registered nothing happens, so the marker is safe to ship before phase 3.
 * <p>
 * v0.18.5 (space replayable for every team): a kind can instead have an {@link #onSecond} hook, which runs every second whether or not
 * the marker is AWAKE and owns everything itself (the Ares Colossus re-arms when it dies; the outpost's guards come back a day after the
 * last one falls). Its state lives in the block entity's {@link SpaceMarkerBlockEntity#data()}.
 */
public final class SpaceMarkerBlock extends BaseEntityBlock {
	public static final BooleanProperty AWAKE = BooleanProperty.create("awake");

	public enum Kind {
		ARES_COLOSSUS(40), PIRATE_SPAWNER(24),
		/** v0.18.2: the centre of the Maw's floor. No listener: the Moon's boss wakes from the Bone Horn, not from a player coming near. */
		MOON_MAW(48);

		public final int radius;
		final List<Listener> listeners = new CopyOnWriteArrayList<>();
		final List<SecondHook> seconds = new CopyOnWriteArrayList<>();

		Kind(int radius) {
			this.radius = radius;
		}
	}

	@FunctionalInterface
	public interface Listener {
		void playerNear(ServerLevel level, BlockPos marker, ServerPlayer player);
	}

	/** v0.18.5: the every-second hook of a re-arming marker kind. */
	@FunctionalInterface
	public interface SecondHook {
		void second(ServerLevel level, BlockPos marker, BlockState state, SpaceMarkerBlockEntity be);
	}

	private final Kind kind;

	public SpaceMarkerBlock(Kind kind, Properties props) {
		super(props);
		this.kind = kind;
		registerDefaultState(stateDefinition.any().setValue(AWAKE, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return simpleCodec(p -> new SpaceMarkerBlock(kind, p));
	}

	public Kind kind() {
		return kind;
	}

	/** Phase 3's hook: called when a player comes near a sleeping marker of this kind. */
	public static void onPlayerNear(Kind kind, Listener listener) {
		kind.listeners.add(listener);
	}

	public static void removeListener(Kind kind, Listener listener) {
		kind.listeners.remove(listener);
	}

	/** v0.18.5: a hook that runs every second for every loaded marker of this kind, awake or not (the player-near listeners are then skipped). */
	public static void onSecond(Kind kind, SecondHook hook) {
		kind.seconds.add(hook);
	}

	/** The nearest survival/adventure player within {@code radius} of the marker, or null. */
	public static ServerPlayer nearestPlayer(ServerLevel level, BlockPos pos, double radius) {
		ServerPlayer near = null;
		double best = radius * radius;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || p.isCreative()) {
				continue;
			}
			double d = p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
			if (d <= best) {
				best = d;
				near = p;
			}
		}
		return near;
	}

	/** Once a second from the block entity. */
	static void second(ServerLevel level, BlockPos pos, BlockState state, SpaceMarkerBlockEntity be) {
		if (!(state.getBlock() instanceof SpaceMarkerBlock m)) {
			return;
		}
		if (!m.kind.seconds.isEmpty()) {
			for (SecondHook h : m.kind.seconds) {
				h.second(level, pos, state, be);
			}
			return;
		}
		fire(level, pos, state);
	}

	/** Marks the marker at {@code pos} as used (its listeners stop firing). */
	public static void wake(Level level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		if (s.getBlock() instanceof SpaceMarkerBlock && !s.getValue(AWAKE)) {
			level.setBlock(pos, s.setValue(AWAKE, true), Block.UPDATE_CLIENTS);
		}
	}

	static void fire(ServerLevel level, BlockPos pos, BlockState state) {
		if (!(state.getBlock() instanceof SpaceMarkerBlock m) || state.getValue(AWAKE) || m.kind.listeners.isEmpty()) {
			return;
		}
		ServerPlayer near = nearestPlayer(level, pos, m.kind.radius);
		if (near == null) {
			return;
		}
		for (Listener l : m.kind.listeners) {
			l.playerNear(level, pos, near);
			if (level.getBlockState(pos) != state) {
				return; // woken or removed by a listener
			}
		}
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(AWAKE);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return Shapes.empty();
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SpaceMarkerBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		// v0.18.5: awake markers keep ticking (a re-arming kind's hook needs them; old-style listeners still stop at AWAKE in fire)
		return level.isClientSide ? null : createTickerHelper(type, SpaceBlockEntities.MARKER, SpaceMarkerBlockEntity::serverTick);
	}
}
