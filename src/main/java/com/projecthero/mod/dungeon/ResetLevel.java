package com.projecthero.mod.dungeon;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.loot.HeroVaultBlockEntity;
import com.projecthero.mod.loot.LootItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.7 dungeon resets: a {@link WorldGenLevel} that stands in for a live {@link ServerLevel} while a dungeon's own
 * structure pieces are run again (exactly as worldgen ran them, chunk by chunk). It lets through only what a reset is
 * allowed to bring back:
 *
 * <ul>
 * <li><b>Mobs</b> -- every entity the builder adds is added for real (tagged {@link DungeonReset#MOB_TAG}).</li>
 * <li><b>Puzzle, trap, gate and seal blocks</b> (block tag {@code projecthero:dungeon_reset}) -- placed again only
 * where the spot is now empty (air or water), already holds the same block (its state and block entity start over),
 * or holds the Hero Vault a seal turned into (the vault is sealed again).</li>
 * <li>A <b>Hero Vault</b> the builder places open is not replaced: its "who has looted" list is cleared instead.</li>
 * </ul>
 *
 * Every other block write is dropped, so walls, floors, water and player builds are never touched ("blocks never
 * regenerate"). Writes of ordinary blocks into now-empty cells are remembered in {@link #held} so a puzzle gate that was
 * made of plain blocks (a hideout puzzle wing's gate) can be put back by {@link DungeonReset} afterwards.
 *
 * <p>A {@link Proxy} rather than a subclass: {@code WorldGenLevel} is an interface with dozens of methods, and every
 * call that isn't a write goes straight to the real level. Methods are matched by signature, never by name, because
 * names differ between the dev and production (intermediary) mappings.
 */
public final class ResetLevel implements InvocationHandler {
	/** Blocks a reset may put back. */
	public static final TagKey<Block> RESETTABLE = TagKey.create(Registries.BLOCK, ProjectHeroMod.id("dungeon_reset"));
	/** Seal blocks: placed over the Hero Vault they turned into. */
	public static final TagKey<Block> SEALS = TagKey.create(Registries.BLOCK, ProjectHeroMod.id("dungeon_reset_seals"));

	private final ServerLevel real;
	/** Ordinary blocks the builder wanted in cells that are now empty: position -> state. */
	final Map<Long, BlockState> held = new HashMap<>();
	int placed;
	int spawned;
	int vaultsReset;

	private ResetLevel(ServerLevel real) {
		this.real = real;
	}

	/** The proxy plus its handler (for {@link #held} and the counters). */
	public record Wrapped(WorldGenLevel level, ResetLevel handler) {
	}

	public static Wrapped wrap(ServerLevel real) {
		ResetLevel h = new ResetLevel(real);
		WorldGenLevel proxy = (WorldGenLevel) Proxy.newProxyInstance(ResetLevel.class.getClassLoader(), new Class<?>[] {WorldGenLevel.class}, h);
		return new Wrapped(proxy, h);
	}

	@Override
	public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
		Class<?>[] p = method.getParameterTypes();
		Class<?> r = method.getReturnType();
		Class<?> owner = method.getDeclaringClass();
		boolean writer = owner == net.minecraft.world.level.LevelWriter.class || owner == net.minecraft.world.level.ServerLevelAccessor.class;
		// setBlock(BlockPos, BlockState, int) and setBlock(BlockPos, BlockState, int, int)
		if (writer && r == boolean.class && p.length >= 3 && p[0] == BlockPos.class && p[1] == BlockState.class && p[2] == int.class) {
			return setBlock((BlockPos) args[0], (BlockState) args[1], (Integer) args[2]);
		}
		// removeBlock / destroyBlock (BlockPos, boolean, ...): a reset never removes anything
		if (writer && r == boolean.class && p.length >= 2 && p[0] == BlockPos.class && p[1] == boolean.class) {
			return false;
		}
		// addFreshEntity(Entity) -> boolean, addFreshEntityWithPassengers(Entity) -> void
		if (writer && p.length == 1 && p[0] == Entity.class && (r == boolean.class || r == void.class)) {
			Entity e = (Entity) args[0];
			for (Entity part : e.getSelfAndPassengers().toList()) {
				part.addTag(DungeonReset.MOB_TAG);
			}
			if (r == void.class) {
				real.tryAddFreshEntityWithPassengers(e);
				spawned++;
				return null;
			}
			spawned++;
			return real.addFreshEntity(e);
		}
		if (method.getDeclaringClass() == Object.class) {
			return switch (p.length) {
				case 0 -> method.getName().equals("hashCode") ? System.identityHashCode(proxy) : "ResetLevel[" + real + "]";
				default -> proxy == args[0];
			};
		}
		try {
			return method.invoke(real, args);
		} catch (InvocationTargetException e) {
			throw e.getCause();
		}
	}

	private boolean setBlock(BlockPos pos, BlockState state, int flags) {
		BlockState now = real.getBlockState(pos);
		if (state.is(LootItems.HERO_VAULT)) {
			// an open vault from worldgen: refill it for everyone, never replace it
			if (real.getBlockEntity(pos) instanceof HeroVaultBlockEntity vault) {
				vault.reset();
				vaultsReset++;
			}
			return false;
		}
		boolean empty = now.isAir() || (now.getBlock() == net.minecraft.world.level.block.Blocks.WATER) || now.canBeReplaced() && !now.getFluidState().isEmpty();
		if (!state.is(RESETTABLE)) {
			if (empty && !state.isAir() && state.getFluidState().isEmpty()) {
				held.put(pos.asLong(), state);
			} else {
				held.remove(pos.asLong()); // a later write (a doorway carved through) wins
			}
			return false;
		}
		boolean same = now.is(state.getBlock());
		boolean resealing = state.is(SEALS) && now.is(LootItems.HERO_VAULT);
		if (!empty && !same && !resealing) {
			return false;
		}
		if (same || resealing) {
			// the old block entity (solved flags, progress, a looted list) must not carry over
			real.removeBlockEntity(pos);
			if (resealing) {
				real.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
			}
		}
		placed++;
		return real.setBlock(pos, state, (flags | 2) & ~1);
	}

	/** Puts back the held plain blocks inside {@code min..max} (a puzzle gate), where the cell is still empty. */
	int restore(BlockPos min, BlockPos max) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(min, max)) {
			BlockState s = held.remove(p.asLong());
			if (s == null) {
				continue;
			}
			BlockState now = real.getBlockState(p);
			if (now.isAir() || now.getBlock() == net.minecraft.world.level.block.Blocks.WATER) {
				real.setBlock(p, s, 2);
				n++;
			}
		}
		return n;
	}
}
