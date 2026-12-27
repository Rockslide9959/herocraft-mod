package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.projecthero.mod.city.CityLayout.Part;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/** City v2 part 6: a way for a car through the avenues, round everything that is parked there. Read from the plan, on a worker thread. */
public final class CityRoute {
	private static final int LANE = 2;

	private final CityPlan p;
	private final java.util.Random random;

	private CityRoute(CityPlan p, long seed) {
		this.p = p;
		this.random = new java.util.Random(seed);
	}

	/** Points to drive through, a block or two apart, from the avenue nearest to {@code from} on. Empty if there is no way. */
	public static CompletableFuture<List<Vec3>> plan(CityPlan p, BlockPos from, int length, long seed) {
		return CompletableFuture.supplyAsync(() -> new CityRoute(p, seed).find(from, length), net.minecraft.Util.backgroundExecutor());
	}

	/** Here and now (tests). */
	public static List<Vec3> now(CityPlan p, BlockPos from, int length, long seed) {
		return new CityRoute(p, seed).find(from, length);
	}

	private Part at(int u, int y, int v) {
		int x = u + p.cx;
		int z = v + p.cz;
		if (!p.covers(x >> 4, z >> 4, 0) || BigCityPiece.wild(p, new ChunkPos(x >> 4, z >> 4))) {
			return null;
		}
		Drawings.Drawn d = Drawings.get(p, x >> 4, z >> 4, null);
		return d.at(y - d.minY, (z & 15) << 4 | x & 15);
	}

	/** The road under a wheel here, no more than a step from {@code y}, with room above it; or MIN_VALUE. */
	private int road(int u, int y, int v) {
		for (int dy : new int[] {0, 1, -1}) {
			Part g = at(u, y + dy, v);
			if (g != null && g.state().blocksMotion() && free(u, y + dy + 1, v) && free(u, y + dy + 2, v)) {
				return y + dy;
			}
		}
		return Integer.MIN_VALUE;
	}

	private boolean free(int u, int y, int v) {
		Part s = at(u, y, v);
		return s == null || !s.state().blocksMotion();
	}

	/** Height of the road where the car's middle is, if all three blocks of its width are clear. */
	private int lane(int u, int y, int v, boolean alongU, int across) {
		int m = Integer.MIN_VALUE;
		for (int w = -1; w <= 1; w++) {
			int h = road(alongU ? u : u + across + w, y, alongU ? v + across + w : v);
			if (h == Integer.MIN_VALUE) {
				return h;
			}
			m = Math.max(m, h);
		}
		return m;
	}

	private List<Vec3> find(BlockPos from, int length) {
		int u = from.getX() - p.cx;
		int v = from.getZ() - p.cz;
		int iu = near(p.laneU, u);
		int iv = near(p.laneV, v);
		for (int attempt = 0; attempt < 6; attempt++) {
			List<Vec3> out = new ArrayList<>();
			// start on the avenue nearest by, driving towards one of its crossings
			boolean alongU = Math.abs(v - p.laneV[iv]) < Math.abs(u - p.laneU[iu]) != (attempt >= 4);
			int[] lanes = alongU ? p.laneU : p.laneV;
			int pos = alongU ? u : v;
			int way = (random.nextBoolean() ? 1 : -1) * (attempt % 2 == 0 ? 1 : -1);
			int next = -1;
			for (int i = 0; i < lanes.length; i++) {
				if ((lanes[i] - pos) * way > 6 && (next < 0 || Math.abs(lanes[i] - pos) < Math.abs(lanes[next] - pos))) {
					next = i;
				}
			}
			if (next < 0) {
				continue;
			}
			int cu = alongU ? pos : p.laneU[iu];
			int cv = alongU ? p.laneV[iv] : pos;
			int a = alongU ? next : iu;
			int b = alongU ? iv : next;
			if (!stretch(out, cu, cv, p.laneU[a], p.laneV[b])) {
				continue;
			}
			java.util.Set<Long> used = new java.util.HashSet<>();
			int pa = a - (alongU ? way : 0);
			int pb = b - (alongU ? 0 : way);
			while (out.size() < length) {
				List<int[]> ways = new ArrayList<>(List.of(new int[] {1, 0}, new int[] {-1, 0}, new int[] {0, 1}, new int[] {0, -1}));
				java.util.Collections.shuffle(ways, random);
				boolean on = false;
				for (int[] w : ways) {
					int na = a + w[0];
					int nb = b + w[1];
					if (na < 0 || nb < 0 || na >= p.laneU.length || nb >= p.laneV.length || na == pa && nb == pb) {
						continue;
					}
					long key = (long) (Math.min(a, na) * 64 + Math.min(b, nb)) * 2 + (w[0] != 0 ? 1 : 0);
					if (used.contains(key)) {
						continue;
					}
					used.add(key);
					if (stretch(out, p.laneU[a], p.laneV[b], p.laneU[na], p.laneV[nb])) {
						pa = a;
						pb = b;
						a = na;
						b = nb;
						on = true;
						break;
					}
				}
				if (!on) {
					break;
				}
			}
			if (out.size() > 40) {
				return smooth(out);
			}
		}
		return List.of();
	}

	private static int near(int[] lanes, int at) {
		int best = 0;
		for (int i = 1; i < lanes.length; i++) {
			if (Math.abs(lanes[i] - at) < Math.abs(lanes[best] - at)) {
				best = i;
			}
		}
		return best;
	}

	/** One straight stretch, or false (and nothing added) if a car can't get through. */
	private boolean stretch(List<Vec3> out, int u0, int v0, int u1, int v1) {
		boolean alongU = v0 == v1;
		int d = Integer.signum(alongU ? u1 - u0 : v1 - v0);
		int n = Math.abs(alongU ? u1 - u0 : v1 - v0);
		int right = LANE * (alongU ? d : -d); // the right-hand side of the road
		int y = out.isEmpty() ? (int) Math.floor(p.groundAt(u0, v0)) : (int) Math.round(out.get(out.size() - 1).y) - 1;
		int[] h = new int[] {y, y};
		int[][] lanes = new int[2][n + 1];
		for (int k = 0; k < 2; k++) {
			for (int i = 0; i <= n; i++) {
				int now = lane(alongU ? u0 + d * i : u0, h[k], alongU ? v0 : v0 + d * i, alongU, k == 0 ? right : -right);
				lanes[k][i] = now;
				if (now != Integer.MIN_VALUE) {
					h[k] = now;
				}
			}
		}
		// on the right where it is clear, over to the left in time where it isn't
		int[] side = new int[n + 1];
		java.util.Arrays.fill(side, -1);
		int cur = 0;
		for (int i = 0; i <= n; i++) {
			boolean ok = clear(lanes[cur], i, 7);
			boolean other = clear(lanes[1 - cur], i, 7);
			if (cur == 1 && clear(lanes[0], i - 2, 12)) {
				cur = 0;
			} else if (!ok && other && clear(lanes[1 - cur], i - 5, 5)) {
				cur = 1 - cur;
			}
			if (lanes[cur][i] == Integer.MIN_VALUE) {
				return false;
			}
			side[i] = cur;
		}
		for (int i = 0; i <= n; i += 2) {
			int across = side[i] == 0 ? right : -right;
			out.add(new Vec3(p.cx + (alongU ? u0 + d * i : u0 + across) + 0.5, lanes[side[i]][i] + 1, p.cz + (alongU ? v0 + across : v0 + d * i) + 0.5));
		}
		return true;
	}

	private static boolean clear(int[] lane, int from, int n) {
		for (int i = Math.max(0, from); i < Math.min(lane.length, from + n); i++) {
			if (lane[i] == Integer.MIN_VALUE) {
				return false;
			}
		}
		return true;
	}

	private static List<Vec3> smooth(List<Vec3> in) {
		List<Vec3> out = new ArrayList<>(in.size());
		for (int i = 0; i < in.size(); i++) {
			double x = 0;
			double z = 0;
			int n = 0;
			for (int k = Math.max(0, i - 2); k <= Math.min(in.size() - 1, i + 2); k++) {
				x += in.get(k).x;
				z += in.get(k).z;
				n++;
			}
			out.add(new Vec3(x / n, in.get(i).y, z / n));
		}
		return out;
	}
}
