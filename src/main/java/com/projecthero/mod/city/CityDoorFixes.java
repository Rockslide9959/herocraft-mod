package com.projecthero.mod.city;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.big.TemplateCars;
import com.projecthero.mod.city.cars.CarPark;

import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * v0.18.11: v0.16.2's City buildings had blocks standing in front of some doors (the police precinct's window sills ran
 * across its entrance). The templates are right now; this knows what was changed in them, and takes the same blocks out of
 * Cities that were built before, once per chunk and only where the template's own block still stands.
 */
public final class CityDoorFixes {
	/** One changed block of a template: what stood there and what belongs there. */
	public record Fix(BlockPos pos, BlockState was, BlockState now) {
	}

	private static final String FILE = "/data/projecthero/city/door_fixes.txt";
	/** 1: the doors; 2: real vehicles instead of those made of blocks. */
	private static final int LOOK = 2;
	/** On a chunk of a template City: the fixes it has had. */
	public static final AttachmentType<Integer> DONE = AttachmentRegistry.create(ProjectHeroMod.id("city_door_fixes"), b -> b.persistent(Codec.INT));
	private static final Map<ResourceKey<Level>, LongLinkedOpenHashSet> WAITING = new ConcurrentHashMap<>();
	private static Map<String, List<Fix>> fixes;

	private CityDoorFixes() {
	}

	/** What was changed in the building template {@code name} ("police_precinct"). */
	public static List<Fix> of(String name) {
		return all().getOrDefault(name, List.of());
	}

	public static Set<String> templates() {
		return all().keySet();
	}

	private static synchronized Map<String, List<Fix>> all() {
		if (fixes == null) {
			Map<String, List<Fix>> out = new HashMap<>();
			try (InputStream in = CityDoorFixes.class.getResourceAsStream(FILE)) {
				if (in != null) {
					BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
					for (String line; (line = r.readLine()) != null;) {
						String[] f = line.trim().split(" ");
						if (f.length == 6) {
							out.computeIfAbsent(f[0], k -> new ArrayList<>()).add(new Fix(
									new BlockPos(Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3])), state(f[4]), state(f[5])));
						}
					}
				}
			} catch (IOException | CommandSyntaxException e) {
				throw new IllegalStateException("can't read " + FILE, e);
			}
			fixes = out;
		}
		return fixes;
	}

	private static BlockState state(String s) throws CommandSyntaxException {
		return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), s, false).blockState();
	}

	static void initialize() {
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
			if (CityLocator.isCityChunk(level, chunk.getPos().toLong()) && chunk.getAttachedOrElse(DONE, 0) < LOOK) {
				WAITING.computeIfAbsent(level.dimension(), k -> new LongLinkedOpenHashSet()).add(chunk.getPos().toLong());
			}
		});
		ServerTickEvents.END_WORLD_TICK.register(level -> {
			LongLinkedOpenHashSet w = WAITING.get(level.dimension());
			for (int i = 0; w != null && i < 4 && !w.isEmpty(); i++) {
				LevelChunk c = level.getChunkSource().getChunkNow(ChunkPos.getX(w.firstLong()), ChunkPos.getZ(w.firstLong()));
				w.removeFirstLong();
				if (c != null) {
					repair(level, c);
				}
			}
		});
	}

	/** Takes what blocked the doors out of one chunk, if that wasn't done before. */
	public static void repair(ServerLevel level, LevelChunk chunk) {
		if (chunk.getAttachedOrElse(DONE, 0) >= LOOK) {
			return;
		}
		ChunkPos at = chunk.getPos();
		BoundingBox here = new BoundingBox(at.getMinBlockX(), level.getMinBuildHeight(), at.getMinBlockZ(), at.getMaxBlockX(), level.getMaxBuildHeight(), at.getMaxBlockZ());
		CitySavedData data = CitySavedData.get(level);
		boolean any = false;
		for (CityArea city : CityLocator.citiesInChunk(level, at)) {
			for (StructurePiece piece : city.pieces()) {
				if (piece instanceof PoolElementStructurePiece pe && piece.getBoundingBox().intersects(here)) {
					repair(level, chunk, data, city, pe);
					any = true;
				}
			}
		}
		if (any) {
			chunk.setAttached(DONE, LOOK);
		}
	}

	private static void repair(ServerLevel level, LevelChunk chunk, CitySavedData data, CityArea city, PoolElementStructurePiece piece) {
		ResourceLocation id = CityBlueprint.templateId(piece);
		if (id == null || !id.getPath().startsWith("city/building/")) {
			return;
		}
		String template = id.getPath().substring("city/building/".length());
		cars(level, chunk, data, city, piece, template);
		for (Fix f : of(template)) {
			BlockPos p = StructureTemplate.transform(f.pos, Mirror.NONE, piece.getRotation(), BlockPos.ZERO).offset(piece.getPosition());
			if (p.getX() >> 4 != chunk.getPos().x || p.getZ() >> 4 != chunk.getPos().z || data.isByHand(city.id(), p)
					|| chunk.getBlockState(p).getBlock() != f.was.getBlock()) {
				continue;
			}
			CityDamageTracker.suppressed(() -> level.setBlock(p, f.now.rotate(piece.getRotation()), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
			data.removeDamage(city.id(), p);
		}
	}

	private static void cars(ServerLevel level, LevelChunk chunk, CitySavedData data, CityArea city, PoolElementStructurePiece piece, String template) {
		for (TemplateCars.Car car : TemplateCars.of(template)) {
			Map<BlockPos, BlockState> here = new HashMap<>();
			boolean theirs = false;
			for (Map.Entry<BlockPos, BlockState> e : car.blocks().entrySet()) {
				BlockPos p = place(e.getKey(), piece);
				theirs |= data.isByHand(city.id(), p) || data.isOptedOut(city.id(), p);
				if (p.getX() >> 4 == chunk.getPos().x && p.getZ() >> 4 == chunk.getPos().z) {
					here.put(p, e.getValue());
					BlockState there = chunk.getBlockState(p);
					theirs |= !there.isAir() && !there.is(e.getValue().getBlock());
				}
			}
			if (theirs || here.isEmpty()) {
				continue;
			}
			CityDamageTracker.suppressed(() -> here.keySet().forEach(p -> level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)));
			here.keySet().forEach(p -> data.removeDamage(city.id(), p));
			BlockPos at = place(car.at(), piece);
			if (at.getX() >> 4 == chunk.getPos().x && at.getZ() >> 4 == chunk.getPos().z) {
				CarPark.get(level).expect(at, piece.getRotation().rotate(car.nose()).toYRot(), car.kind());
			}
		}
	}

	private static BlockPos place(BlockPos p, PoolElementStructurePiece piece) {
		return StructureTemplate.transform(p, Mirror.NONE, piece.getRotation(), BlockPos.ZERO).offset(piece.getPosition());
	}

	public static void clearSessionState() {
		WAITING.clear();
	}
}
