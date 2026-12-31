package com.projecthero.mod.city.big;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.city.CityDoorFixes;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Reads v0.16.2's City buildings ({@code structure/city/building/*.nbt}) as {@link Model}s, so the big City can use them too. */
final class Templates {
	private Templates() {
	}

	/** As it is now, or, for an older {@link CityLook}, with the blocks that stood in front of its doors. */
	static Model load(String name) {
		CompoundTag t;
		try (InputStream in = Templates.class.getResourceAsStream("/data/projecthero/structure/city/building/" + name + ".nbt")) {
			if (in == null) {
				throw new IllegalStateException("no City building template " + name);
			}
			t = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
		} catch (java.io.IOException e) {
			throw new IllegalStateException("can't read the City building template " + name, e);
		}
		ListTag size = t.getList("size", Tag.TAG_INT);
		int w = size.getInt(0);
		int h = size.getInt(1);
		int d = size.getInt(2);
		List<BlockState> states = new ArrayList<>();
		ListTag pal = t.getList("palette", Tag.TAG_COMPOUND);
		int[] id = new int[pal.size()];
		for (int i = 0; i < pal.size(); i++) {
			BlockState s = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), pal.getCompound(i));
			if (s.is(Blocks.STRUCTURE_VOID) || s.is(Blocks.STRUCTURE_BLOCK)) {
				continue;
			}
			states.add(s);
			id[i] = states.size();
		}
		short[] cells = new short[w * h * d];
		Map<Integer, CompoundTag> data = new HashMap<>();
		List<int[]> villagers = new ArrayList<>();
		List<int[]> golems = new ArrayList<>();
		int ground = 0;
		ListTag blocks = t.getList("blocks", Tag.TAG_COMPOUND);
		for (int i = 0; i < blocks.size(); i++) {
			CompoundTag b = blocks.getCompound(i);
			ListTag pos = b.getList("pos", Tag.TAG_INT);
			int x = pos.getInt(0);
			int y = pos.getInt(1);
			int z = pos.getInt(2);
			int k = id[b.getInt("state")];
			if (k == 0) {
				continue;
			}
			BlockState s = states.get(k - 1);
			CompoundTag nbt = b.contains("nbt") ? b.getCompound("nbt") : null;
			if (s.getBlock() instanceof JigsawBlock) {
				Direction front = s.getValue(JigsawBlock.ORIENTATION).front();
				if (nbt != null && front.getAxis().isHorizontal() && z == d - 1) {
					ground = y - 1; // the connector to the street stands on the ground
				} else if (nbt != null) {
					(nbt.getString("pool").contains("golem") ? golems : villagers).add(new int[] {x, y + 1, z});
				}
				BlockState end = nbt == null ? Blocks.AIR.defaultBlockState() : parse(nbt.getString("final_state"));
				if (end == null) {
					continue;
				}
				int at = states.indexOf(end);
				if (at < 0) {
					states.add(end);
					at = states.size() - 1;
				}
				k = at + 1;
			}
			int c = Model.index(x, y, z, w, d);
			cells[c] = (short) k;
			if (nbt != null && !(s.getBlock() instanceof JigsawBlock)) {
				data.put(c, nbt);
			}
		}
		List<Model.Spot> spots = new ArrayList<>();
		for (int[] v : villagers) {
			spots.add(new Model.Spot(Model.Mark.VILLAGER, v[0], v[1] - ground, v[2], 0, 0, 0));
		}
		for (int[] v : golems) {
			spots.add(new Model.Spot(Model.Mark.IRON_GOLEM, v[0], v[1] - ground, v[2], 0, 0, 0));
		}
		if (!CityLook.since(CityLook.DOORS)) {
			for (CityDoorFixes.Fix f : CityDoorFixes.of(name)) {
				int at = states.indexOf(f.was());
				if (at < 0) {
					states.add(f.was());
					at = states.size() - 1;
				}
				cells[Model.index(f.pos().getX(), f.pos().getY(), f.pos().getZ(), w, d)] = (short) (at + 1);
			}
		}
		if (CityLook.since(CityLook.CARS)) {
			for (TemplateCars.Car c : TemplateCars.of(name)) {
				int air = states.indexOf(Blocks.AIR.defaultBlockState());
				if (air < 0) {
					states.add(Blocks.AIR.defaultBlockState());
					air = states.size() - 1;
				}
				for (net.minecraft.core.BlockPos p : c.blocks().keySet()) {
					cells[Model.index(p.getX(), p.getY(), p.getZ(), w, d)] = (short) (air + 1);
				}
				spots.add(new Model.Spot(Model.Mark.CAR, c.at().getX(), c.at().getY() - ground, c.at().getZ(), c.nose().get2DDataValue(), c.kind().ordinal() + 1, c.reach()));
			}
		}
		return new Model(w, h, d, ground, cells, states, spots, data);
	}

	private static BlockState parse(String s) {
		if (s.contains("structure_void")) {
			return null;
		}
		try {
			return net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), s, false).blockState();
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			return Blocks.AIR.defaultBlockState();
		}
	}
}
