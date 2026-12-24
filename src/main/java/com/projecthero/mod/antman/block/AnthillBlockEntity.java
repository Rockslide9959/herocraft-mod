package com.projecthero.mod.antman.block;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.antman.AntManConfig;
import com.projecthero.mod.antman.AntManItems;
import com.projecthero.mod.antman.entity.AntEntity;
import com.projecthero.mod.antman.entity.AntKind;
import com.projecthero.mod.hero.ReleaseGate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.11: an anthill's colony. Every {@link AntManConfig#ANTHILL_SPAWN_INTERVAL} ticks, with a player within 48 blocks and fewer
 * than {@link AntManConfig#ANTHILL_WILD_ANTS} of its ants about (or inside), one more ant comes out.
 * <p>
 * Round 10 (user: "make the ant go inside the ant hill to put the food inside and then he comes back out a little later similar to how
 * bees act ... dont make 1 mushroom spawn for every food item given, an ant saturation bar must be filled for a mushroom to spawn"):
 * an ant bringing food {@link #enter}s, like a bee into its hive: it is saved in here for 20-30 s and comes back out. The food fills the
 * hill's <b>saturation bar</b> (0-{@link AntManConfig#ANTHILL_SATURATION_MAX}: sweets about 20, other food about 10, more for more
 * filling food). A full bar grows ONE Red Shrink or Blue Grow mushroom (red more likely the more of the bar was sweet) and empties.
 * Ants inside count toward the colony, are saved with the block, and come out angry at whoever breaks the anthill.
 */
public class AnthillBlockEntity extends BlockEntity {
	/** Mushrooms owed and not sprouted yet: {red, due game time}. */
	private final List<long[]> pending = new ArrayList<>();
	/** The ants inside: their saved data and the time each comes out. */
	private final List<Inside> inside = new ArrayList<>();
	private long nextSpawn;
	private int saturation;
	/** How much of the current bar came from sweet food and from the rest. */
	private int sweetPoints, otherPoints;

	private record Inside(CompoundTag data, long exitAt) {
	}

	public AnthillBlockEntity(BlockPos pos, BlockState state) {
		super(AntManItems.ANTHILL_BE, pos, state);
	}

	public int saturation() {
		return saturation;
	}

	public int insideCount() {
		return inside.size();
	}

	public int pendingCount() {
		return pending.size();
	}

	/** How much one food fills the bar: sweets about 20, the rest about 10, both a little more the more filling the food. */
	public static int points(ItemStack food) {
		FoodProperties f = food.get(DataComponents.FOOD);
		int nutrition = f == null ? 0 : f.nutrition();
		if (AntEntity.sweet(food)) {
			return Math.min(26, 18 + nutrition / 2);
		}
		return Math.max(6, Math.min(16, 6 + nutrition));
	}

	/** Food carried in: fills the bar; a full bar owes one mushroom. */
	public void feed(ItemStack food) {
		if (level == null || food.isEmpty()) {
			return;
		}
		int pts = points(food);
		saturation += pts;
		if (AntEntity.sweet(food)) {
			sweetPoints += pts;
		} else {
			otherPoints += pts;
		}
		if (saturation >= AntManConfig.ANTHILL_SATURATION_MAX) {
			float share = sweetPoints / (float) Math.max(1, sweetPoints + otherPoints);
			boolean red = level.random.nextFloat() < 0.15f + 0.7f * share;
			pending.add(new long[] { red ? 1L : 0L, level.getGameTime() + AntManConfig.ANTHILL_SPROUT_DELAY });
			saturation = 0;
			sweetPoints = 0;
			otherPoints = 0;
			level.playSound(null, worldPosition, SoundEvents.ROOTED_DIRT_PLACE, SoundSource.BLOCKS, 0.8f, 1.1f);
		}
		sync();
	}

	/** An ant goes in (with the food it carried, if any) and stays a while. */
	public void enter(AntEntity ant) {
		if (!(level instanceof ServerLevel sl)) {
			return;
		}
		ItemStack food = ant.carried();
		if (!food.isEmpty()) {
			feed(food);
		}
		ant.dropCarried();
		CompoundTag data = new CompoundTag();
		if (!ant.save(data)) {
			return;
		}
		data.remove("UUID");
		data.remove("Passengers");
		data.remove("Leash");
		int stay = AntManConfig.ANT_INSIDE_MIN + sl.random.nextInt(AntManConfig.ANT_INSIDE_MAX - AntManConfig.ANT_INSIDE_MIN + 1);
		inside.add(new Inside(data, sl.getGameTime() + stay));
		sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState()), worldPosition.getX() + 0.5,
				worldPosition.getY() + 0.7, worldPosition.getZ() + 0.5, 6, 0.1, 0.05, 0.1, 0);
		ant.discard();
		setChanged();
	}

	/** Every ant inside comes out (angry at {@code angryAt} when there is one). */
	public void releaseAll(@Nullable LivingEntity angryAt) {
		if (!(level instanceof ServerLevel sl)) {
			return;
		}
		for (Inside in : List.copyOf(inside)) {
			AntEntity a = release(sl, in);
			if (a != null && angryAt != null && !(angryAt instanceof net.minecraft.world.entity.player.Player pl && pl.getAbilities().instabuild)) {
				a.setTarget(angryAt);
				a.setLastHurtByMob(angryAt);
			}
		}
		inside.clear();
		setChanged();
	}

	private @Nullable AntEntity release(ServerLevel sl, Inside in) {
		Entity e = EntityType.loadEntityRecursive(in.data(), sl, en -> {
			en.moveTo(worldPosition.getX() + 0.5 + (sl.random.nextDouble() - 0.5) * 0.5, worldPosition.getY() + 0.72,
					worldPosition.getZ() + 0.5 + (sl.random.nextDouble() - 0.5) * 0.5, sl.random.nextFloat() * 360f, 0f);
			return en;
		});
		if (!(e instanceof AntEntity a)) {
			return null;
		}
		a.comeOut(worldPosition);
		sl.addFreshEntity(a);
		sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState()), worldPosition.getX() + 0.5,
				worldPosition.getY() + 0.7, worldPosition.getZ() + 0.5, 6, 0.1, 0.05, 0.1, 0);
		return a;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, AnthillBlockEntity be) {
		if (!(level instanceof ServerLevel sl) || ReleaseGate.hidesFeature(ReleaseGate.ANT_MAN)) {
			return;
		}
		long now = level.getGameTime();
		// the ants inside come out when their time is up (checked every tick, cheap)
		if (!be.inside.isEmpty()) {
			for (int i = be.inside.size() - 1; i >= 0; i--) {
				Inside in = be.inside.get(i);
				if (now >= in.exitAt()) {
					be.inside.remove(i);
					be.release(sl, in);
					be.setChanged();
				}
			}
		}
		if ((now + pos.asLong()) % 20 != 0) {
			return;
		}
		if (now >= be.nextSpawn) {
			be.nextSpawn = now + AntManConfig.ANTHILL_SPAWN_INTERVAL;
			if (sl.getNearestPlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 48, false) != null
					&& colony(sl, pos).size() + be.inside.size() < AntManConfig.ANTHILL_WILD_ANTS) {
				RandomSource r = sl.random;
				AntKind kind = r.nextInt(8) == 0 ? AntKind.BULLET : r.nextInt(4) == 0 ? AntKind.CRAZY : AntKind.FIRE;
				AntEntity.spawnWild(sl, kind, pos);
			}
		}
		if (!be.pending.isEmpty()) {
			long[] next = be.pending.get(0);
			if (now >= next[1]) {
				if (sprout(sl, pos, next[0] == 1L)) {
					be.pending.remove(0);
				} else {
					next[1] = now + 100; // no room: try again in five seconds
				}
				be.setChanged();
			}
		}
	}

	/** The wild ants that live here and are out. */
	public static List<AntEntity> colony(ServerLevel level, BlockPos pos) {
		return level.getEntitiesOfClass(AntEntity.class, new AABB(pos).inflate(AntManConfig.WILD_ANT_LEASH + 8),
				a -> a.isAlive() && pos.equals(a.home()));
	}

	private static boolean sprout(ServerLevel level, BlockPos pos, boolean red) {
		int r = AntManConfig.ANTHILL_MUSHROOM_RADIUS;
		int around = 0;
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-r, -2, -r), pos.offset(r, 2, r))) {
			if (level.getBlockState(p).getBlock() instanceof PymMushroomBlock) {
				around++;
			}
		}
		if (around >= AntManConfig.ANTHILL_MAX_MUSHROOMS) {
			return false;
		}
		Block block = red ? AntManItems.RED_MUSHROOM_BLOCK : AntManItems.BLUE_MUSHROOM_BLOCK;
		RandomSource rnd = level.random;
		for (int tries = 0; tries < 24; tries++) {
			BlockPos p = pos.offset(rnd.nextInt(2 * r + 1) - r, rnd.nextInt(5) - 2, rnd.nextInt(2 * r + 1) - r);
			if (p.closerThan(pos, 1.5) || !level.getBlockState(p).isAir() || !PymMushroomBlock.grows(level.getBlockState(p.below()))) {
				continue;
			}
			level.setBlockAndUpdate(p, block.defaultBlockState());
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.4, p.getZ() + 0.5, 8, 0.25, 0.2, 0.25, 0);
			level.playSound(null, p, SoundEvents.MOSS_PLACE, SoundSource.BLOCKS, 0.8f, 1.2f);
			return true;
		}
		return false;
	}

	private void sync() {
		setChanged();
		if (level != null && !level.isClientSide) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	/** The client only needs the bar. */
	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag t = new CompoundTag();
		t.putInt("saturation", saturation);
		return t;
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		ListTag list = new ListTag();
		for (long[] p : pending) {
			CompoundTag t = new CompoundTag();
			t.putBoolean("red", p[0] == 1L);
			t.putLong("due", p[1]);
			list.add(t);
		}
		tag.put("pending", list);
		tag.putLong("next_spawn", nextSpawn);
		tag.putInt("saturation", saturation);
		tag.putInt("sweet_points", sweetPoints);
		tag.putInt("other_points", otherPoints);
		ListTag ants = new ListTag();
		long now = level == null ? 0L : level.getGameTime();
		for (Inside in : inside) {
			CompoundTag t = new CompoundTag();
			t.put("ant", in.data());
			t.putLong("left", Math.max(0L, in.exitAt() - now)); // ticks left, so a reload never strands one
			ants.add(t);
		}
		tag.put("inside", ants);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		pending.clear();
		for (Tag t : tag.getList("pending", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) t;
			pending.add(new long[] { c.getBoolean("red") ? 1L : 0L, c.getLong("due") });
		}
		nextSpawn = tag.getLong("next_spawn");
		saturation = tag.getInt("saturation");
		sweetPoints = tag.getInt("sweet_points");
		otherPoints = tag.getInt("other_points");
		if (tag.contains("inside")) {
			inside.clear();
			long now = level == null ? 0L : level.getGameTime();
			for (Tag t : tag.getList("inside", Tag.TAG_COMPOUND)) {
				CompoundTag c = (CompoundTag) t;
				inside.add(new Inside(c.getCompound("ant"), now + c.getLong("left")));
			}
		}
	}
}
