package com.projecthero.mod.space.mars.rover;

import com.projecthero.mod.space.SpaceDimensions;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the rover wrecks on Mars: one in every {@link #CELL}-block cell, at a spot that only depends on the world seed. The wreck itself
 * appears the first time somebody comes near, once ever per cell, so chunks from before the update have them too. Nothing to place in the
 * generator; {@link #site} says where they are, for anyone who wants to put scrap around one.
 */
public final class RoverWrecks {
	public static final int CELL = 640;
	private static final int NEAR = 110;

	private RoverWrecks() {
	}

	/** Pure: where cell ({@code i}, {@code k})'s wreck lies (its first choice; a steep spot moves it up to 48 blocks). Y is 0. */
	public static BlockPos site(long seed, int i, int k) {
		RandomSource r = RandomSource.create(seed ^ i * 341873128712L ^ k * 132897987541L ^ 0x524F564552L);
		r.nextInt();
		return new BlockPos(i * CELL + 60 + r.nextInt(CELL - 120), 0, k * CELL + 60 + r.nextInt(CELL - 120));
	}

	static void tick(MinecraftServer server) {
		ServerLevel mars = server.getLevel(SpaceDimensions.MARS);
		if (mars == null) {
			return;
		}
		RoverData data = RoverData.get(server);
		for (ServerPlayer p : mars.players()) {
			int ci = Math.floorDiv(p.getBlockX(), CELL), ck = Math.floorDiv(p.getBlockZ(), CELL);
			for (int i = ci - 1; i <= ci + 1; i++) {
				for (int k = ck - 1; k <= ck + 1; k++) {
					long key = ChunkPos.asLong(i, k);
					if (!data.claimed(key)) {
						BlockPos at = site(mars.getSeed(), i, k);
						if (Math.hypot(at.getX() - p.getX(), at.getZ() - p.getZ()) < NEAR && mars.isPositionEntityTicking(at)) {
							place(mars, data, key, at);
						}
					}
				}
			}
		}
	}

	private static void place(ServerLevel mars, RoverData data, long key, BlockPos site) {
		RandomSource r = RandomSource.create(key);
		for (int n = 0; n < 60; n++) {
			int x = site.getX() + (n == 0 ? 0 : r.nextInt(97) - 48), z = site.getZ() + (n == 0 ? 0 : r.nextInt(97) - 48);
			if (!mars.isPositionEntityTicking(new BlockPos(x, 0, z))) {
				continue;
			}
			BlockPos top = flat(mars, x, z);
			if (top != null) {
				data.claim(key);
				Rovers.wreck(mars, Vec3.atBottomCenterOf(top), r.nextFloat() * 360);
				return;
			}
		}
		// nowhere flat among the chunks that are up: try again in a second, from wherever the player is then
	}

	/** Dry ground no steeper than a block across the rover's width. Null if it isn't. */
	private static BlockPos flat(ServerLevel mars, int x, int z) {
		int y = mars.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), top = y;
		for (int i = -2; i <= 2; i += 2) {
			for (int k = -2; k <= 2; k += 2) {
				int h = mars.getHeight(Heightmap.Types.MOTION_BLOCKING, x + i, z + k);
				BlockPos under = new BlockPos(x + i, h - 1, z + k);
				if (Math.abs(h - y) > 1 || !mars.getBlockState(under).isSolidRender(mars, under)) {
					return null;
				}
				top = Math.max(top, h);
			}
		}
		return new BlockPos(x, top, z);
	}
}
