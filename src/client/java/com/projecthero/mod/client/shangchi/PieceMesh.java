package com.projecthero.mod.client.shangchi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.shangchi.temple.MasterArena;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi: a piece of the sky arena (or a lump of one) that moves in a cutscene: the same blocks as the real one, as one shape. */
final class PieceMesh {
	private static final int LUMPS = 9;
	private static final PieceMesh[] WHOLE = new PieceMesh[MasterArena.COUNT];
	private static final List<?>[] BROKEN = new List<?>[MasterArena.COUNT];

	/** Its middle, from the middle of the piece's top. */
	final Vec3 middle;
	/** x y z u v nx ny nz for each corner. */
	private final float[] at;
	private final int[] rgb;

	private PieceMesh(ClientLevel level, BlockPos where, Map<BlockPos, BlockState> blocks, Vec3 middle) {
		this.middle = middle;
		Minecraft mc = Minecraft.getInstance();
		RandomSource random = RandomSource.create();
		float[] v = new float[1 << 14];
		int[] c = new int[1 << 11];
		int n = 0;
		for (var e : blocks.entrySet()) {
			BlockPos p = e.getKey();
			BlockState s = e.getValue();
			BakedModel m = mc.getBlockRenderer().getBlockModel(s);
			for (int d = 0; d < 7; d++) {
				Direction side = d < 6 ? Direction.from3DDataValue(d) : null;
				if (side != null) {
					BlockState next = blocks.get(p.relative(side));
					if (next != null && next.canOcclude()) {
						continue;
					}
				}
				random.setSeed(s.getSeed(p));
				for (BakedQuad q : m.getQuads(s, side, random)) {
					int[] raw = q.getVertices();
					float shade = level.getShade(q.getDirection(), q.isShade());
					int tint = q.isTinted() ? mc.getBlockColors().getColor(s, level, where, q.getTintIndex()) : 0xFFFFFF, colour = 0xFF000000 | part(tint >> 16, shade) << 16 | part(tint >> 8, shade) << 8
							| part(tint, shade);
					if (n * 8 + 32 > v.length) {
						v = java.util.Arrays.copyOf(v, v.length * 2);
						c = java.util.Arrays.copyOf(c, c.length * 2);
					}
					for (int i = 0; i < 4; i++, n++) {
						int o = i * 8, to = n * 8;
						v[to] = (float) (p.getX() - 0.5 + Float.intBitsToFloat(raw[o]) - middle.x);
						v[to + 1] = (float) (p.getY() - 1 + Float.intBitsToFloat(raw[o + 1]) - middle.y);
						v[to + 2] = (float) (p.getZ() - 0.5 + Float.intBitsToFloat(raw[o + 2]) - middle.z);
						v[to + 3] = Float.intBitsToFloat(raw[o + 4]);
						v[to + 4] = Float.intBitsToFloat(raw[o + 5]);
						v[to + 5] = q.getDirection().getStepX();
						v[to + 6] = q.getDirection().getStepY();
						v[to + 7] = q.getDirection().getStepZ();
						c[n] = colour;
					}
				}
			}
		}
		at = java.util.Arrays.copyOf(v, n * 8);
		rgb = java.util.Arrays.copyOf(c, n);
	}

	private static int part(int c, float shade) {
		return Math.round((c & 255) * shade);
	}

	/** After a resource pack change, or out of the world. */
	static void forget() {
		java.util.Arrays.fill(WHOLE, null);
		java.util.Arrays.fill(BROKEN, null);
	}

	private static Map<BlockPos, BlockState> blocks(int i) {
		Map<BlockPos, BlockState> all = new HashMap<>();
		int w = Mth.ceil(MasterArena.radius(i)) + 1;
		MasterArena.cells(i, -w, w, (x, y, z, s) -> {
			if (!s.isAir()) {
				all.put(new BlockPos(x, y, z), s);
			}
		});
		return all;
	}

	static PieceMesh whole(ClientLevel l, BlockPos where, int i) {
		if (WHOLE[i] == null) {
			WHOLE[i] = new PieceMesh(l, where, blocks(i), Vec3.ZERO);
		}
		return WHOLE[i];
	}

	/** The same piece in lumps. */
	@SuppressWarnings("unchecked")
	static List<PieceMesh> lumps(ClientLevel l, BlockPos where, int i) {
		if (BROKEN[i] == null) {
			double r = MasterArena.radius(i);
			Vec3[] seeds = new Vec3[LUMPS];
			for (int k = 0; k < LUMPS; k++) {
				double a = k * 2.4 + Stage.hash(i, k + 60), d = r * 0.85 * Math.sqrt((k + 0.3) / LUMPS);
				seeds[k] = new Vec3(Math.cos(a) * d, -r * 0.55 * Stage.hash(k, i + 61), Math.sin(a) * d);
			}
			List<Map<BlockPos, BlockState>> parts = new ArrayList<>();
			for (int k = 0; k < LUMPS; k++) {
				parts.add(new HashMap<>());
			}
			blocks(i).forEach((p, s) -> {
				BlockPos under = s.canOcclude() ? p : p.below();
				int best = 0;
				double least = 1.0e9;
				for (int k = 0; k < LUMPS; k++) {
					double d = seeds[k].distanceToSqr(under.getX(), under.getY(), under.getZ()) + 3 * Stage.hash(under.getX() * 31 + under.getZ(), under.getY() + 62);
					if (d < least) {
						least = d;
						best = k;
					}
				}
				parts.get(best).put(p, s);
			});
			List<PieceMesh> all = new ArrayList<>();
			for (Map<BlockPos, BlockState> m : parts) {
				if (!m.isEmpty()) {
					double x = 0, y = 0, z = 0;
					for (BlockPos p : m.keySet()) {
						x += p.getX();
						y += p.getY() - 0.5;
						z += p.getZ();
					}
					all.add(new PieceMesh(l, where, m, new Vec3(x / m.size(), y / m.size(), z / m.size())));
				}
			}
			BROKEN[i] = all;
		}
		return (List<PieceMesh>) BROKEN[i];
	}

	/** Its middle at {@code p}, tipped. {@code size}: a hair over 1 hides the real one it stands in. */
	void draw(Stage s, Vec3 p, double rx, double ry, double rz, float size, int light) {
		if (s.flat != 0) {
			return;
		}
		s.push(p);
		s.pose.mulPose(new Quaternionf().rotateXYZ((float) rx, (float) ry, (float) rz));
		s.pose.scale(size, size, size);
		VertexConsumer vc = s.buffers.getBuffer(RenderType.cutoutMipped());
		PoseStack.Pose m = s.pose.last();
		for (int i = 0, o = 0; i < rgb.length; i++, o += 8) {
			vc.addVertex(m, at[o], at[o + 1], at[o + 2]).setColor(rgb[i]).setUv(at[o + 3], at[o + 4]).setLight(light).setNormal(m, at[o + 5], at[o + 6], at[o + 7]);
		}
		s.pose.popPose();
	}
}
