// v0.18.5 Ultron rework: bakes every Ultron robot's player skin + its _eyes glow texture from the borrowed source skins in
// scratchpad/ultron_skins_v0185/ (sources credited in UltronSkin.java and docs/ULTRON_REFERENCE.md).
//   java scratchpad/GenUltronSkinsV0185.java [repoRoot] [previewPng]
// Thugs come from two bases -- A (NameMC 547ca2c9e1e2f630, white/red) and B (Skindex 24488754, dark/orange) -- each unit
// with its own tint and arm type; Prime, Sentry and Omega use their own skins as they are.
import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class GenUltronSkinsV0185 {
	interface Recolor { int[] apply(int r, int g, int b, boolean glow); }

	record Unit(String name, String source, boolean slim, Recolor recolor) {}

	public static void main(String[] args) throws Exception {
		String root = args.length > 0 ? args[0] : ".";
		String preview = args.length > 1 ? args[1] : null;
		String src = root + "/scratchpad/ultron_skins_v0185/";
		String out = root + "/src/main/resources/assets/projecthero/textures/entity/ultron/";
		String A = "namemc_547ca2c9e1e2f630.png", B = "skindex_24488754.png";
		List<Unit> units = List.of(
				new Unit("drone", A, true, (r, g, b, glow) -> new int[] { r, g, b }),
				new Unit("sniper", A, false, (r, g, b, glow) -> glow ? new int[] { r, g, b } : mul(r, g, b, 0.78, 0.86, 1.0)),
				new Unit("lancer", A, false, (r, g, b, glow) -> glow ? new int[] { 255, g / 2, b / 2 } : mul(r, g, b, 0.95, 0.9, 0.86)),
				new Unit("grunt", A, false, (r, g, b, glow) -> glow ? new int[] { r, g, b } : mul(desat(r, g, b, 0.75), 0.68)),
				new Unit("sentinel_drone", B, false, (r, g, b, glow) -> glow ? new int[] { r, g / 4, b / 3 } : mul(r, g, b, 1.1, 0.95, 0.95)),
				new Unit("heavy", B, false, (r, g, b, glow) -> glow ? new int[] { r, (int) (g * 0.45), b / 3 } : new int[] { r, g, b }),
				new Unit("hijacker", B, true, (r, g, b, glow) -> glow ? new int[] { r, g / 5, b / 4 } : mul(r, g, b, 0.62, 0.6, 0.66)),
				new Unit("enforcer", B, false, (r, g, b, glow) -> glow ? new int[] { r, g / 5, b / 4 } : mul(desat(r, g, b, 0.6), 1.45)),
				new Unit("prime", "novaskin_6143780930453504_prime.png", false, (r, g, b, glow) -> new int[] { r, g, b }),
				new Unit("sentry", "pmc_ultron_prime_mcu_sentry.png", false, (r, g, b, glow) -> new int[] { r, g, b }),
				new Unit("omega", "novaskin_1609993074_omega.png", false, (r, g, b, glow) -> new int[] { r, g, b }));
		List<BufferedImage> sheet = new ArrayList<>();
		List<String> names = new ArrayList<>();
		for (Unit u : units) {
			BufferedImage in = argb(ImageIO.read(new File(src + u.source)));
			BufferedImage skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
			BufferedImage eyes = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
			for (int y = 0; y < 64; y++) {
				for (int x = 0; x < 64; x++) {
					int c = in.getRGB(x, y);
					int a = c >>> 24;
					if (a == 0) {
						continue;
					}
					int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
					boolean glow = isGlow(r, g, b);
					int[] o = u.recolor.apply(r, g, b, glow);
					int rgb = (a << 24) | (clamp(o[0]) << 16) | (clamp(o[1]) << 8) | clamp(o[2]);
					skin.setRGB(x, y, rgb);
					if (glow && a > 100) {
						eyes.setRGB(x, y, rgb | 0xFF000000);
					}
				}
			}
			if (u.slim) {
				skin = slim(skin);
				eyes = slim(eyes);
			}
			ImageIO.write(skin, "png", new File(out + u.name + ".png"));
			ImageIO.write(eyes, "png", new File(out + u.name + "_eyes.png"));
			sheet.add(skin);
			names.add(u.name + (u.slim ? " (slim)" : ""));
			System.out.println(u.name + " <- " + u.source + (u.slim ? " slim" : ""));
		}
		if (preview != null) {
			int s = 4;
			BufferedImage p = new BufferedImage(sheet.size() * (64 * s + 8), 64 * s + 18, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g = p.createGraphics();
			g.setColor(new Color(80, 120, 80));
			g.fillRect(0, 0, p.getWidth(), p.getHeight());
			for (int i = 0; i < sheet.size(); i++) {
				g.drawImage(sheet.get(i), i * (64 * s + 8), 18, 64 * s, 64 * s, null);
				g.setColor(Color.WHITE);
				g.drawString(names.get(i), i * (64 * s + 8), 13);
			}
			ImageIO.write(p, "png", new File(preview));
		}
	}

	/** Bright, saturated red or orange: Ultron's eyes, mouth and seams. */
	static boolean isGlow(int r, int g, int b) {
		return r > 160 && r - g > 80 && r - b > 80 || r > 200 && g > 60 && g < 210 && b < 90 && r - b > 140;
	}

	/** Wide (4 px) arms to slim (3 px): front/back/top/bottom lose their third column, the side faces shift in. */
	static BufferedImage slim(BufferedImage w) {
		BufferedImage s = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
		s.getGraphics().drawImage(w, 0, 0, null);
		int[][] arms = { { 40, 16 }, { 40, 32 }, { 32, 48 }, { 48, 48 } };
		for (int[] arm : arms) {
			int bx = arm[0], by = arm[1];
			for (int y = by; y < by + 16; y++) {
				for (int x = bx; x < bx + 16; x++) {
					s.setRGB(x, y, 0);
				}
			}
			int[] keep = { 0, 1, 3 };
			for (int y = 0; y < 4; y++) {
				for (int i = 0; i < 3; i++) {
					s.setRGB(bx + 4 + i, by + y, w.getRGB(bx + 4 + keep[i], by + y)); // top
					s.setRGB(bx + 7 + i, by + y, w.getRGB(bx + 8 + keep[i], by + y)); // bottom
				}
			}
			for (int y = 4; y < 16; y++) {
				for (int i = 0; i < 4; i++) {
					s.setRGB(bx + i, by + y, w.getRGB(bx + i, by + y)); // outer side
					s.setRGB(bx + 7 + i, by + y, w.getRGB(bx + 8 + i, by + y)); // inner side
				}
				for (int i = 0; i < 3; i++) {
					s.setRGB(bx + 4 + i, by + y, w.getRGB(bx + 4 + keep[i], by + y)); // front
					s.setRGB(bx + 11 + i, by + y, w.getRGB(bx + 12 + keep[i], by + y)); // back
				}
			}
		}
		return s;
	}

	static BufferedImage argb(BufferedImage in) {
		BufferedImage o = new BufferedImage(in.getWidth(), in.getHeight(), BufferedImage.TYPE_INT_ARGB);
		o.getGraphics().drawImage(in, 0, 0, null);
		return o;
	}

	static int[] mul(int r, int g, int b, double kr, double kg, double kb) {
		return new int[] { (int) (r * kr), (int) (g * kg), (int) (b * kb) };
	}

	static int[] mul(int[] c, double k) {
		return mul(c[0], c[1], c[2], k, k, k);
	}

	static int[] desat(int r, int g, int b, double amount) {
		double l = 0.3 * r + 0.59 * g + 0.11 * b;
		return new int[] { (int) (r + (l - r) * amount), (int) (g + (l - g) * amount), (int) (b + (l - b) * amount) };
	}

	static int clamp(int v) {
		return Math.max(0, Math.min(255, v));
	}
}
