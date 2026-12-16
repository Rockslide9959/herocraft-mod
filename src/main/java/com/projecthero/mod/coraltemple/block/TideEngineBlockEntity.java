package com.projecthero.mod.coraltemple.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.7: the tide chamber's cycle -- an airlock between the flooded temple and the Priestess's dry sanctum.
 *
 * <pre>
 *   FLOODED (8 s)   outer gate open (water), inner gate shut
 *   DRAINING        outer gate shuts, the water falls one layer every 0.6 s (5 layers)
 *   DRY (6 s)       inner gate open -- the only time you can reach the sanctum
 *   FILLING         inner gate shuts, the water rises a layer every 0.6 s and a current sweeps everyone back
 *                   towards the outer gate (over the spike coral); then the outer gate opens again
 * </pre>
 *
 * Turning both Tide Wheels holds the tide back: the chamber stays dry for 30 s at a time and refills without a current.
 *
 * <p>Geometry, in the engine's frame (forward = {@link TideEngineBlock#FACING}, right = clockwise of it, up = +y):
 * the chamber is forward 1..{@value #LENGTH}, right -2..2, up -5..-1 (only air / water cells are ever touched, so walls,
 * pillars and spike coral stay put); the outer gate is forward 0, the inner gate forward {@value #LENGTH}+1, both
 * right -1..1, up -4..-2. Instance state only (saved), nothing static.
 */
public class TideEngineBlockEntity extends BlockEntity {
	public enum Phase { FLOODED, DRAINING, DRY, FILLING }

	public static final int LENGTH = 20;
	public static final int HALF_WIDTH = 2;
	public static final int TOP = -1;
	public static final int BOTTOM = -5;
	public static final int LAYERS = TOP - BOTTOM + 1;
	public static final int FLOODED_TICKS = 160;
	public static final int LAYER_TICKS = 12;
	public static final int DRY_TICKS = 120;
	public static final int DRY_TICKS_HELD = 600;
	public static final double CURRENT = 0.09;

	private Phase phase = Phase.FLOODED;
	private int timer;
	private int wheels;

	public TideEngineBlockEntity(BlockPos pos, BlockState state) {
		super(CoralTempleBlocks.TIDE_ENGINE_BE, pos, state);
	}

	public Phase phase() {
		return phase;
	}

	public int wheels() {
		return wheels;
	}

	/** Both wheels turned: the tide is held back. */
	public boolean held() {
		return wheels >= 2;
	}

	/** A Tide Wheel nearby was turned. */
	public void addWheel() {
		if (wheels < 2) {
			wheels++;
			setChanged();
		}
	}

	private Direction forward() {
		BlockState s = getBlockState();
		return s.hasProperty(TideEngineBlock.FACING) ? s.getValue(TideEngineBlock.FACING) : Direction.SOUTH;
	}

	/** World position of (forward, right, up) in the engine's frame. */
	public BlockPos cell(int f, int r, int u) {
		Direction fw = forward();
		Direction rt = fw.getClockWise();
		return worldPosition.relative(fw, f).relative(rt, r).above(u);
	}

	/** The chamber's interior box (world), for currents and tests. */
	public AABB chamberBox() {
		BlockPos a = cell(1, -HALF_WIDTH, BOTTOM);
		BlockPos b = cell(LENGTH, HALF_WIDTH, TOP);
		return AABB.encapsulatingFullBlocks(a, b);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, TideEngineBlockEntity be) {
		if (level instanceof ServerLevel server) {
			be.tick(server);
		}
	}

	private void tick(ServerLevel level) {
		timer++;
		switch (phase) {
			case FLOODED -> {
				if (timer >= FLOODED_TICKS) {
					enter(level, Phase.DRAINING);
				}
			}
			case DRAINING -> {
				if (timer % LAYER_TICKS == 0) {
					int layer = timer / LAYER_TICKS; // 1..LAYERS, top down
					setLayer(level, TOP - (layer - 1), false);
					if (layer >= LAYERS) {
						enter(level, Phase.DRY);
					}
				}
				if (timer % 4 == 0) {
					bubbles(level, ParticleTypes.BUBBLE_COLUMN_UP);
				}
			}
			case DRY -> {
				if (timer >= (held() ? DRY_TICKS_HELD : DRY_TICKS)) {
					enter(level, Phase.FILLING);
				}
			}
			case FILLING -> {
				if (!held()) {
					current(level);
				}
				if (timer % LAYER_TICKS == 0) {
					int layer = timer / LAYER_TICKS; // 1..LAYERS, bottom up
					setLayer(level, BOTTOM + (layer - 1), true);
					if (layer >= LAYERS) {
						enter(level, Phase.FLOODED);
					}
				}
			}
		}
		if (timer % 20 == 0) {
			setChanged();
		}
	}

	private void enter(ServerLevel level, Phase next) {
		phase = next;
		timer = 0;
		BlockPos mid = cell(LENGTH / 2, 0, -3);
		switch (next) {
			case DRAINING -> {
				setGate(level, 0, false, true);
				level.playSound(null, mid, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, SoundSource.BLOCKS, 2.0f, 0.6f);
			}
			case DRY -> {
				setGate(level, LENGTH + 1, true, false);
				level.playSound(null, cell(LENGTH + 1, 0, -3), SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 1.6f, 1.2f);
			}
			case FILLING -> {
				setGate(level, LENGTH + 1, false, false);
				level.playSound(null, mid, SoundEvents.AMBIENT_UNDERWATER_ENTER, SoundSource.BLOCKS, 2.5f, 0.7f);
				level.playSound(null, mid, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 2.0f, 0.5f);
			}
			case FLOODED -> {
				setGate(level, 0, true, true);
				level.playSound(null, cell(0, 0, -3), SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 1.6f, 0.8f);
			}
		}
		setChanged();
	}

	/** Fills (water) or empties (air) every free cell of one horizontal layer {@code u}. */
	private void setLayer(ServerLevel level, int u, boolean water) {
		for (int f = 1; f <= LENGTH; f++) {
			for (int r = -HALF_WIDTH; r <= HALF_WIDTH; r++) {
				BlockPos p = cell(f, r, u);
				BlockState s = level.getBlockState(p);
				if (water && s.isAir()) {
					level.setBlock(p, Blocks.WATER.defaultBlockState(), 3);
				} else if (!water && s.is(Blocks.WATER)) {
					level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}
	}

	/**
	 * Opens / shuts a gate plane at forward {@code f}. Open = water on the flooded side ({@code wet}) or air on the dry
	 * side; shut = Tide Gate blocks. Anyone standing in a gate as it shuts is nudged out of it, away from the chamber.
	 */
	private void setGate(ServerLevel level, int f, boolean open, boolean wet) {
		for (int r = -1; r <= 1; r++) {
			for (int u = -4; u <= -2; u++) {
				BlockPos p = cell(f, r, u);
				BlockState s = level.getBlockState(p);
				if (open) {
					if (s.is(CoralTempleBlocks.TIDE_GATE)) {
						level.setBlock(p, wet ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
					}
				} else if (s.isAir() || s.is(Blocks.WATER)) {
					level.setBlock(p, CoralTempleBlocks.TIDE_GATE.defaultBlockState(), 3);
				}
			}
		}
		if (!open) {
			BlockPos a = cell(f, -1, -4);
			BlockPos b = cell(f, 1, -2);
			AABB gate = AABB.encapsulatingFullBlocks(a, b);
			Direction out = f == 0 ? forward().getOpposite() : forward();
			for (Entity e : level.getEntitiesOfClass(Entity.class, gate, Entity::isAlive)) {
				e.teleportTo(e.getX() + out.getStepX() * 1.2, e.getY(), e.getZ() + out.getStepZ() * 1.2);
			}
		}
	}

	/** While it refills, the tide sweeps everything in the chamber back towards the outer gate. */
	private void current(ServerLevel level) {
		Direction back = forward().getOpposite();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, chamberBox(), LivingEntity::isAlive)) {
			if (e instanceof Player p && (p.isCreative() || p.isSpectator())) {
				continue;
			}
			e.push(back.getStepX() * CURRENT, 0.0, back.getStepZ() * CURRENT);
			e.hurtMarked = true;
		}
		if (timer % 3 == 0) {
			bubbles(level, ParticleTypes.BUBBLE);
		}
	}

	private void bubbles(ServerLevel level, net.minecraft.core.particles.SimpleParticleType type) {
		for (int i = 0; i < 4; i++) {
			BlockPos p = cell(1 + level.random.nextInt(LENGTH), level.random.nextInt(5) - 2, BOTTOM);
			level.sendParticles(type, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 3, 0.4, 0.3, 0.4, 0.05);
		}
	}

	/** Test / harness hook: jumps straight to {@code next}, laying every layer and gate the way that phase has them. */
	public void forcePhase(ServerLevel level, Phase next) {
		boolean water = next == Phase.FLOODED || next == Phase.FILLING;
		for (int u = BOTTOM; u <= TOP; u++) {
			setLayer(level, u, water);
		}
		setGate(level, 0, next == Phase.FLOODED, true);
		setGate(level, LENGTH + 1, next == Phase.DRY, false);
		phase = next;
		timer = 0;
		setChanged();
	}

	/** Test hook: ticks the cycle {@code n} times. */
	public void tickFor(ServerLevel level, int n) {
		for (int i = 0; i < n; i++) {
			tick(level);
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putString("Phase", phase.name());
		tag.putInt("Timer", timer);
		tag.putInt("Wheels", wheels);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		try {
			phase = Phase.valueOf(tag.getString("Phase"));
		} catch (IllegalArgumentException ex) {
			phase = Phase.FLOODED;
		}
		timer = tag.getInt("Timer");
		wheels = tag.getInt("Wheels");
	}
}
