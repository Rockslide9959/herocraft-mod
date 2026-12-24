// Offline viewer for the cape solver (no Minecraft). From the worktree:
//   javac -d build/clothview src/main/java/com/projecthero/mod/cloth/*.java scratchpad/capes/ClothViewer.java
//   java -cp build/clothview ClothViewer <out dir> [scenario ...]
// Writes one frame sheet per scenario (side view over three-quarter back view) and prints stretch, speed, jitter and cost.
import com.projecthero.mod.cloth.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

public class ClothViewer {
	static final int TPS = 20;
	/** One 20-per-second state of the player, as the game would have it. */
	static class S { double x, y, z; double vy, fv; float yaw, lean, walk, amt, crouch; boolean ground = true; }
	interface Script { void tick(S s, int t); }

	static Map<String, Script> all = new LinkedHashMap<>();
	static Map<String, int[]> span = new LinkedHashMap<>(); // ticks, first shown tick, sheet step in 60ths
	static void add(String n, int ticks, int from, int step, Script s) { all.put(n, s); span.put(n, new int[] { ticks, from, step }); }
	static void walk(S s, double sp) { s.fv += (sp - s.fv) * 0.45; s.z -= s.fv; s.walk += (float) (sp * 4 * 0.6662f); s.amt += (Math.min(1, sp * 4) - s.amt) * 0.4f; }
	static void still(S s) { s.fv *= 0.546; s.z -= s.fv; s.amt *= 0.6f; }

	public static void main(String[] a) throws Exception {
		File out = new File(a[0]);
		out.mkdirs();
		add("idle", 120, 40, 40, (s, t) -> still(s));
		add("walk", 90, 0, 24, (s, t) -> { if (t > 10) walk(s, 0.2158); });
		add("run_stop", 110, 20, 24, (s, t) -> { if (t > 10 && t < 60) walk(s, 0.2806); else still(s); });
		add("spin", 90, 8, 12, (s, t) -> { if (t >= 10 && t < 26) s.yaw += 45; });
		add("turn", 90, 8, 12, (s, t) -> { if (t >= 10 && t < 50) s.yaw += 18; });
		add("flick", 60, 8, 6, (s, t) -> { if (t == 10) s.yaw += 90; if (t == 11) s.yaw += 90; });
		add("jump", 50, 8, 5, (s, t) -> jump(s, t, 10, 0));
		add("fall_land", 90, 8, 12, (s, t) -> { if (t >= 10 && s.y > -30) { s.vy = (s.vy - 0.08) * 0.98; s.y = Math.max(-30, s.y + s.vy); } });
		add("fly", 160, 6, 24, (s, t) -> { double v = t < 10 ? 0 : t < 60 ? 0.7 : t < 110 ? 2.4 : 0; s.fv += (v - s.fv) * 0.25; s.z -= s.fv;
			float l = v > 0 ? 90 : 0; s.lean += (l - s.lean) * 0.22f; });
		add("fly_back", 80, 6, 16, (s, t) -> { double v = t < 10 ? 0 : 0.5; s.fv += (v - s.fv) * 0.25; s.z += s.fv; s.lean += ((v > 0 ? -12 : 0) - s.lean) * 0.22f; });
		add("fly_up_down", 120, 6, 24, (s, t) -> { double v = t < 10 ? 0 : t < 55 ? 0.8 : -0.8; s.fv += (v - s.fv) * 0.25; s.y += s.fv; });
		add("strafe", 70, 6, 16, (s, t) -> { double v = t < 10 ? 0 : t < 50 ? 0.7 : 0; s.fv += (v - s.fv) * 0.3; s.x += s.fv; });
		add("crouch", 70, 6, 16, (s, t) -> s.crouch = t > 10 && t < 50 ? 1 : 0);
		if (a.length > 1 && a[1].equals("bench")) { bench(); return; }
		List<String> want = a.length > 1 ? Arrays.asList(a).subList(1, a.length) : new ArrayList<>(all.keySet());
		want.parallelStream().forEach(n -> { try { run(out, n, all.get(n), span.get(n)); } catch (Exception e) { e.printStackTrace(); } });
	}
	static void jump(S s, int t, int at, double f) { if (t == at) s.vy = 0.42; if (t >= at && (s.vy > 0 || s.y > 0)) { s.y = Math.max(0, s.y + s.vy); s.vy = (s.vy - 0.08) * 0.98; if (s.y == 0) s.vy = 0; } }

	static void run(File out, String name, Script sc, int[] sp) throws Exception {
		ClothFabric fab = ClothFabric.MEDIUM;
		ClothSim sim = new ClothSim(11, 14, fab, 3.7f);
		ClothBody body = new ClothBody();
		S cur = new S(), prev = new S();
		int fps = 60, per = fps / TPS, W = 230, H = 270, cols = 8;
		List<BufferedImage> shots = new ArrayList<>();
		float worstS = 0, worstV = 0, jit = 0; long ns = 0; int frames = 0;
		float[] l1 = new float[sim.n], l2 = new float[sim.n];
		for (int t = 0; t < sp[0]; t++) {
			copy(cur, prev);
			sc.tick(cur, t);
			for (int f = 0; f < per; f++) {
				float pt = (float) f / per;
				double px = l(pt, prev.x, cur.x), py = l(pt, prev.y, cur.y), pz = l(pt, prev.z, cur.z);
				float yaw = (float) Math.toRadians(l(pt, prev.yaw, cur.yaw)), lean = (float) Math.toRadians(l(pt, prev.lean, cur.lean));
				pose(body, (float) l(pt, prev.walk, cur.walk), (float) l(pt, prev.amt, cur.amt), (float) l(pt, prev.crouch, cur.crouch), lean);
				// model (y down, z behind) -> world: flip y and x, tip forward about the feet, turn. Facing -z, "behind" is +z
				float[] flip = { -1, 0, 0, 0, -1, 0, 0, 0, 1 }, tip = rx(-lean), turn = ry(yaw);
				float[] m = mul(turn, mul(tip, flip));
				float[] c = new float[3];
				ClothSim.collar(body, c);
				float[] w = app(m, c[0], c[1] - 1.5f, c[2]);
				sim.boxes = new float[] { -9 - w[0], (float) (floorY(name) - 5 - (py + w[1])), -9 - w[2], 9 - w[0], (float) (floorY(name) + 0.02 - (py + w[1])), 9 - w[2] };
				sim.boxFaces = new byte[] { 16 };
				sim.boxCount = 1;
				long t0 = System.nanoTime();
				sim.frame(body, m, px + w[0], py + w[1], pz + w[2], 1f, 1f / fps);
				ns += System.nanoTime() - t0;
				frames++;
				worstS = Math.max(worstS, sim.stretch());
				worstV = Math.max(worstV, sim.speed());
				float j = 0;
				for (int k = sim.cols; k < sim.n; k++) { j = Math.max(j, Math.abs(sim.mz[k] - 2 * l1[k] + l2[k])); }
				if (frames > 3) jit = Math.max(jit, j);
				System.arraycopy(l1, 0, l2, 0, sim.n);
				System.arraycopy(sim.mz, 0, l1, 0, sim.n);
				int ff = t * per + f;
				if (t >= sp[1] && (ff - sp[1] * per) % sp[2] == 0) shots.add(draw(sim, body, m, W, H, String.format("%.2fs", ff / 60.0)));
			}
		}
		int rows = (shots.size() + cols - 1) / cols;
		BufferedImage sheet = new BufferedImage(W * cols, H * 2 * rows, BufferedImage.TYPE_INT_RGB);
		for (int i = 0; i < shots.size(); i++) sheet.getGraphics().drawImage(shots.get(i), i % cols * W, i / cols * H * 2, null);
		ImageIO.write(sheet, "png", new File(out, name + ".png"));
		System.out.printf("%-12s stretch %.3f  speed %.1f  jerk %.3f  %.1f us/frame%n", name, worstS, worstV, jit, ns / 1000.0 / frames);
	}
	static void bench() {
		for (int[] g : new int[][] { { 11, 14 }, { 7, 9 } }) { ClothSim[] s = new ClothSim[30]; ClothBody b = new ClothBody(); for (int i = 0; i < 30; i++) s[i] = new ClothSim(g[0], g[1], ClothFabric.MEDIUM, i); float[] m = { -1, 0, 0, 0, -1, 0, 0, 0, 1 };
			for (int r = 0; r < 4; r++) { long t0 = System.nanoTime(); for (int f = 0; f < 600; f++) for (ClothSim c : s) c.frame(b, m, 0, 0, -f * 0.1, 1f, 1 / 60f); System.out.printf("%dx%d %.1f us per cape per frame at 60 fps%n", g[0], g[1], (System.nanoTime() - t0) / 18000 / 1000.0); } }
	}
	static double floorY(String n) { return n.startsWith("fall") ? -30 : n.startsWith("fly") || n.equals("strafe") ? -900 : 0; }
	static void copy(S a, S b) { b.x = a.x; b.y = a.y; b.z = a.z; b.yaw = a.yaw; b.lean = a.lean; b.walk = a.walk; b.amt = a.amt; b.crouch = a.crouch; }
	static double l(double t, double a, double b) { return a + (b - a) * t; }
	static void pose(ClothBody b, float walk, float amt, float crouch, float lean) {
		b.standing();
		amt *= 1 - Math.min(1, Math.abs(lean));
		float ca = (float) Math.cos(crouch * .5f), sa = (float) Math.sin(crouch * .5f);
		b.rot[4] = ca; b.rot[5] = -sa; b.rot[7] = sa; b.rot[8] = ca; b.y = 0.2f * crouch;
		for (int i = 0; i < 2; i++) {
			float ph = i == 0 ? 0 : (float) Math.PI, sw = (float) Math.cos(walk + ph) * 1.4f * amt, ar = (float) Math.cos(walk + ph + Math.PI) * amt;
			b.legRot[i] = sw; b.legZ[i] = 0.25f * crouch; b.legY[i] = 0.75f + .0125f * crouch;
			float s = i == 0 ? -1 : 1;
			b.arm(i, s * .375f, .06f + .2f * crouch, 0, s * .375f, .06f + .2f * crouch + .62f * (float) Math.cos(ar), .62f * (float) Math.sin(ar));
		}
	}
	static float[] rx(float a) { float c = (float) Math.cos(a), s = (float) Math.sin(a); return new float[] { 1, 0, 0, 0, c, -s, 0, s, c }; }
	static float[] ry(float a) { float c = (float) Math.cos(a), s = (float) Math.sin(a); return new float[] { c, 0, s, 0, 1, 0, -s, 0, c }; }
	static float[] mul(float[] a, float[] b) { float[] o = new float[9]; for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) for (int k = 0; k < 3; k++) o[i * 3 + j] += a[i * 3 + k] * b[k * 3 + j]; return o; }
	static float[] app(float[] m, float[] v) { return app(m, v[0], v[1], v[2]); }
	static float[] app(float[] m, float x, float y, float z) { return new float[] { m[0] * x + m[1] * y + m[2] * z, m[3] * x + m[4] * y + m[5] * z, m[6] * x + m[7] * y + m[8] * z }; }

	// ---- a tiny painter's-algorithm renderer
	record Q(float[][] p, Color c, float d) {}
	static BufferedImage draw(ClothSim s, ClothBody b, float[] m, int W, int H, String label) {
		BufferedImage im = new BufferedImage(W, H * 2, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = im.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(new Color(0x9fb8c8)); g.fillRect(0, 0, W, H * 2);
		for (int v = 0; v < 2; v++) {
			float[] view = v == 0 ? mul(rx(0.12f), ry((float) Math.toRadians(90))) : mul(rx(0.25f), ry((float) Math.toRadians(35)));
			List<Q> qs = new ArrayList<>();
			box(qs, m, view, null, 0, 0, 0, b, -.25f, 0, -.125f, .25f, .75f, .125f, new Color(0x2a4fa0));
			box(qs, m, view, null, 0, 0, 0, null, -.25f, -.5f, -.25f, .25f, 0, .25f, new Color(0xc99a78));
			for (int i = 0; i < 2; i++) box(qs, m, view, rx(b.legRot[i]), b.legX[i], b.legY[i], b.legZ[i], null, -.125f, 0, -.125f, .125f, .75f, .125f, new Color(i == 0 ? 0x23408a : 0x2c4c9c));
			for (int i = 0; i < 2; i++) { float ar = (float) Math.atan2(b.armB[i * 3 + 2] - b.armA[i * 3 + 2], b.armB[i * 3 + 1] - b.armA[i * 3 + 1]);
				box(qs, m, view, rx(ar), b.armA[i * 3], b.armA[i * 3 + 1], b.armA[i * 3 + 2], null, -.125f, -.06f, -.125f, .125f, .69f, .125f, new Color(0x3a62b8)); }
			for (int i = 0; i < s.rows - 1; i++) for (int c = 0; c < s.cols - 1; c++) {
				int k = i * s.cols + c; int[] id = { k, k + 1, k + s.cols + 1, k + s.cols };
				float[][] p = new float[4][]; float nx = 0, ny = 0, nz = 0;
				for (int e = 0; e < 4; e++) { p[e] = app(view, app(m, s.mx[id[e]], s.my[id[e]] - 1.5f, s.mz[id[e]])); nx += s.mnx[id[e]]; ny += s.mny[id[e]]; nz += s.mnz[id[e]]; }
				float[] n = app(m, nx / 4, ny / 4, nz / 4), vn = app(view, n);
				boolean outer = vn[2] > 0; float sg = outer ? 1 : -1;
				float li = Math.min(1, .45f + .5f * Math.max(0, sg * (n[0] * .2f + n[1] * .85f + n[2] * .5f)) + .35f * Math.max(0, sg * (-n[0] * .4f + n[1] * .3f + n[2] * .85f)));
				Color base = outer ? new Color(0xd02020) : new Color(0xb08a20);
				if (outer && i > 2 && i < 8 && c > 3 && c < 6) base = new Color(0xe8c030);
				qs.add(new Q(p, new Color((int) (base.getRed() * li), (int) (base.getGreen() * li), (int) (base.getBlue() * li)), (p[0][2] + p[1][2] + p[2][2] + p[3][2]) / 4));
			}
			qs.sort(Comparator.comparingDouble(q -> q.d));
			g.setClip(0, v * H, W, H); float[] o = app(view, app(m, 0, .55f - 1.5f, .15f));
			for (Q q : qs) { int[] xs = new int[4], ys = new int[4]; for (int e = 0; e < 4; e++) { xs[e] = Math.round(W / 2f + (q.p[e][0] - o[0]) * 80); ys[e] = Math.round(v * H + H * .5f - (q.p[e][1] - o[1]) * 80) ; }
				g.setColor(q.c); g.fillPolygon(xs, ys, 4); g.setStroke(new BasicStroke(.6f)); g.drawPolygon(xs, ys, 4); }
			g.setClip(null);
		}
		g.setColor(Color.BLACK); g.drawString(label, 4, 12);
		return im;
	}
	static void box(List<Q> qs, float[] m, float[] view, float[] rot, float ox, float oy, float oz, ClothBody torso, float x0, float y0, float z0, float x1, float y1, float z1, Color c) {
		float[][] v = new float[8][];
		for (int i = 0; i < 8; i++) { float x = (i & 1) == 0 ? x0 : x1, y = (i & 2) == 0 ? y0 : y1, z = (i & 4) == 0 ? z0 : z1; float[] p = { x, y, z };
			if (rot != null) p = app(rot, x, y, z);
			if (torso != null) { p = app(torso.rot, x, y, z); p[0] += torso.x; p[1] += torso.y; p[2] += torso.z; }
			v[i] = app(view, app(m, p[0] + ox, p[1] + oy - 1.5f, p[2] + oz)); }
		int[][] f = { { 0, 1, 3, 2 }, { 4, 5, 7, 6 }, { 0, 1, 5, 4 }, { 2, 3, 7, 6 }, { 0, 2, 6, 4 }, { 1, 3, 7, 5 } }; float[] sh = { .8f, .95f, .7f, 1f, .75f, .85f };
		for (int i = 0; i < 6; i++) { float[][] p = { v[f[i][0]], v[f[i][1]], v[f[i][2]], v[f[i][3]] };
			// split the faces small so the painter's order holds
			int N = 4; for (int a = 0; a < N; a++) for (int b = 0; b < N; b++) { float[][] o = new float[4][]; float[][] uv = { { a, b }, { a + 1, b }, { a + 1, b + 1 }, { a, b + 1 } };
				for (int e = 0; e < 4; e++) { float u = uv[e][0] / N, w = uv[e][1] / N; o[e] = new float[3]; for (int k = 0; k < 3; k++) o[e][k] = (p[0][k] * (1 - u) + p[1][k] * u) * (1 - w) + (p[3][k] * (1 - u) + p[2][k] * u) * w; }
				qs.add(new Q(o, new Color((int) (c.getRed() * sh[i]), (int) (c.getGreen() * sh[i]), (int) (c.getBlue() * sh[i])), (o[0][2] + o[1][2] + o[2][2] + o[3][2]) / 4)); } }
	}
}
