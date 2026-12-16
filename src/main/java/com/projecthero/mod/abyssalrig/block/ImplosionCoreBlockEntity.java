package com.projecthero.mod.abyssalrig.block;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.abyssalrig.RigMobs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Abyssal Research Rig: the <b>imploding corridor</b> (the glass tube between the hull and the labs). The tube
 * runs along {@code along}; this core sits in its floor; the bulkhead rows are {@code back} cells behind and {@code fwd}
 * cells ahead, the tube is {@code 2 * half + 1} across and {@code height} tall above the floor.
 * <ol>
 * <li><b>Idle</b>: a survival player inside starts it.</li>
 * <li><b>Strain</b> {@link #TELL} ticks: the glass groans and spits bubbles, "HULL STRESS". Sprint for a bulkhead.</li>
 * <li><b>Implosion</b>: both bulkheads slam shut, the tube floods; everyone still inside takes {@link #DAMAGE} with
 * Slowness II and Mining Fatigue.</li>
 * <li><b>Flooded</b> {@link #FLOODED} ticks, then the pumps drain it and the bulkheads open; {@link #COOLDOWN} ticks of
 * rest.</li>
 * </ol>
 * The phase is saved; a tube that was flooded when its chunk unloaded drains on the first tick after loading.
 */
public class ImplosionCoreBlockEntity extends BlockEntity {
	public static final int TELL = 45;
	public static final int FLOODED = 120;
	public static final int COOLDOWN = 300;
	public static final float DAMAGE = 7.0f;

	public enum Phase {
		IDLE, STRAIN, FLOODED, COOLDOWN
	}

	private Direction along = Direction.EAST;
	private int back = 5;
	private int fwd = 6;
	private int half = 1;
	private int height = 3;
	private Phase phase = Phase.IDLE;
	private int timer;
	private boolean fresh = true;
	public int runs;

	public ImplosionCoreBlockEntity(BlockPos pos, BlockState state) {
		super(RigBlocks.IMPLOSION_CORE_BE, pos, state);
	}

	/** Builders set the tube's shape (world directions). */
	public void configure(Direction along, int back, int fwd, int half, int height) {
		this.along = along.getAxis().isHorizontal() ? along : Direction.EAST;
		this.back = back;
		this.fwd = fwd;
		this.half = half;
		this.height = height;
		setChanged();
	}

	public Phase phase() {
		return phase;
	}

	public int timer() {
		return timer;
	}

	private Direction across() {
		return along.getClockWise();
	}

	/** World cell at row {@code r} (along), column {@code c} (across), height {@code h} above the floor. */
	private BlockPos cell(int r, int c, int h) {
		return worldPosition.relative(along, r).relative(across(), c).above(h);
	}

	/** The air the tube holds (between the bulkheads). */
	public List<BlockPos> interior() {
		List<BlockPos> out = new ArrayList<>();
		for (int r = -back + 1; r <= fwd - 1; r++) {
			for (int c = -half; c <= half; c++) {
				for (int h = 1; h <= height; h++) {
					out.add(cell(r, c, h));
				}
			}
		}
		return out;
	}

	/** The two bulkhead planes. */
	public List<BlockPos> bulkheads() {
		List<BlockPos> out = new ArrayList<>();
		for (int r : new int[] { -back, fwd }) {
			for (int c = -half; c <= half; c++) {
				for (int h = 1; h <= height; h++) {
					out.add(cell(r, c, h));
				}
			}
		}
		return out;
	}

	public AABB interiorBox() {
		BlockPos a = cell(-back + 1, -half, 1);
		BlockPos b = cell(fwd - 1, half, height);
		return AABB.encapsulatingFullBlocks(a, b);
	}

	public static void serverTick(net.minecraft.world.level.Level l, BlockPos pos, BlockState state, ImplosionCoreBlockEntity be) {
		if (l instanceof ServerLevel level) {
			be.tick(level);
		}
	}

	private void tick(ServerLevel level) {
		if (fresh) {
			fresh = false;
			if (phase == Phase.STRAIN || phase == Phase.FLOODED) {
				drain(level);
				phase = Phase.COOLDOWN;
				timer = COOLDOWN;
				setChanged();
			}
		}
		switch (phase) {
			case IDLE -> {
				if (level.getGameTime() % 5 == 0 && !victims(level).isEmpty()) {
					start(level);
				}
			}
			case STRAIN -> {
				timer--;
				strainFx(level);
				if (timer <= 0) {
					implode(level);
				}
			}
			case FLOODED -> {
				if (--timer <= 0) {
					drain(level);
					phase = Phase.COOLDOWN;
					timer = COOLDOWN;
					setChanged();
				}
			}
			case COOLDOWN -> {
				if (--timer <= 0) {
					phase = Phase.IDLE;
					setChanged();
				}
			}
		}
	}

	private List<Player> victims(ServerLevel level) {
		return level.getEntitiesOfClass(Player.class, interiorBox(), p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
	}

	/** Starts the strain (public for tests). */
	public void start(ServerLevel level) {
		phase = Phase.STRAIN;
		timer = TELL;
		runs++;
		setChanged();
		Component warn = Component.translatable("projecthero.abyssal_rig.implosion.warn").withStyle(c -> c.withColor(0xFF5A3C).withBold(true));
		for (ServerPlayer p : level.getPlayers(p -> interiorBox().inflate(6).contains(p.position()))) {
			p.displayClientMessage(warn, true);
		}
		level.playSound(null, worldPosition, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.9f, 0.4f);
	}

	private void strainFx(ServerLevel level) {
		if (timer % 6 == 0) {
			level.playSound(null, worldPosition.above(2), SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.4f, 0.3f + (TELL - timer) * 0.01f);
			level.playSound(null, worldPosition.above(2), SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 1.2f, 0.5f);
		}
		if (timer % 3 == 0) {
			for (int r = -back + 1; r <= fwd - 1; r += 2) {
				for (int side : new int[] { -half - 1, half + 1 }) {
					BlockPos w = cell(r, side, 1 + level.random.nextInt(height));
					level.sendParticles(ParticleTypes.BUBBLE, w.getX() + 0.5, w.getY() + 0.5, w.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.05);
					level.sendParticles(ParticleTypes.CRIT, w.getX() + 0.5, w.getY() + 0.5, w.getZ() + 0.5, 1, 0.3, 0.3, 0.3, 0.02);
				}
			}
		}
	}

	/** The glass gives (public for tests): bulkheads shut, the tube floods, whoever is inside is hurt. */
	public void implode(ServerLevel level) {
		for (BlockPos b : bulkheads()) {
			if (level.getBlockState(b).isAir() || level.getBlockState(b).is(Blocks.WATER)) {
				level.setBlock(b, RigBlocks.BULKHEAD.defaultBlockState(), 3);
			}
		}
		for (BlockPos c : interior()) {
			if (level.getBlockState(c).isAir()) {
				level.setBlock(c, Blocks.WATER.defaultBlockState(), 3);
			}
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, interiorBox(), e -> e.isAlive() && !RigMobs.isRigMob(e)
				&& !(e instanceof Player p && (p.isSpectator() || p.isCreative())))) {
			e.hurt(level.damageSources().generic(), DAMAGE);
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
			e.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 80, 1));
			e.setDeltaMovement(e.getDeltaMovement().add(0, -0.4, 0));
			e.hurtMarked = true;
		}
		Vec3 mid = interiorBox().getCenter();
		level.sendParticles(ParticleTypes.EXPLOSION, mid.x, mid.y, mid.z, 4, 2.5, 0.8, 0.8, 0.0);
		level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, mid.x, mid.y, mid.z, 80, 4.0, 1.0, 1.0, 0.2);
		level.playSound(null, worldPosition.above(2), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2.0f, 0.5f);
		level.playSound(null, worldPosition.above(2), SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2.0f, 0.6f);
		phase = Phase.FLOODED;
		timer = FLOODED;
		setChanged();
	}

	/** The pumps (public for tests): water out, bulkheads open. */
	public void drain(ServerLevel level) {
		for (BlockPos c : interior()) {
			BlockState s = level.getBlockState(c);
			if (s.is(Blocks.WATER) || s.is(Blocks.BUBBLE_COLUMN)) {
				level.setBlock(c, Blocks.AIR.defaultBlockState(), 3);
			}
		}
		for (BlockPos b : bulkheads()) {
			if (level.getBlockState(b).is(RigBlocks.BULKHEAD)) {
				level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
			}
		}
		level.playSound(null, worldPosition.above(2), SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.5f, 0.5f);
		level.playSound(null, worldPosition.above(2), SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.2f, 0.6f);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putInt("Along", along.get3DDataValue());
		tag.putInt("Back", back);
		tag.putInt("Fwd", fwd);
		tag.putInt("Half", half);
		tag.putInt("Height", height);
		tag.putInt("Phase", phase.ordinal());
		tag.putInt("Timer", timer);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		if (tag.contains("Along")) {
			Direction d = Direction.from3DDataValue(tag.getInt("Along"));
			along = d.getAxis().isHorizontal() ? d : Direction.EAST;
			back = tag.getInt("Back");
			fwd = tag.getInt("Fwd");
			half = tag.getInt("Half");
			height = tag.getInt("Height");
		}
		Phase[] all = Phase.values();
		int p = tag.getInt("Phase");
		phase = p >= 0 && p < all.length ? all[p] : Phase.IDLE;
		timer = tag.getInt("Timer");
	}
}
