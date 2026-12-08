import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * v0.18.2: paints textures/entity/saiyan/aura_flames.png, the Saiyan aura's flame flipbook (SaiyanFlame).
 *   java FlameTex.java <out.png>
 * 32 x 8 cells of 48 x 96. Cell = shape * 48 + layer * 16 + frame. Shapes: 0, 1 fire, 2 heavy fire, 3 spike, 4 wisp.
 * Layers: 0 the whole tongue, 1 its body, 2 its hot core. Frames run through a tongue's life (it erodes, splits and breaks up).
 * Cell 240 = a soft round glow. Root at the BOTTOM of the cell. White; the shape is all in the alpha.
 */
public class FlameTex {
	static final int CW = 48, CH = 96, SS = 3;

	public static void main(String[] a) throws Exception {
		BufferedImage im = new BufferedImage(CW * 32, CH * 8, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < im.getHeight(); y++) for (int x = 0; x < im.getWidth(); x++) im.setRGB(x, y, 0xFFFFFF);
		for (int c = 0; c <= 240; c++) {
			int ox = c % 32 * CW, oy = c / 32 * CH;
			for (int y = 1; y < CH - 1; y++) for (int x = 1; x < CW - 1; x++) {
				double s = 0;
				for (int i = 0; i < SS * SS; i++) {
					double u = ((x + (i % SS + .5) / SS) / CW) * 2 - 1, v = 1 - (y + (i / SS + .5) / SS) / CH;
					s += c == 240 ? glow(u, v * 2 - 1) : mask(c / 48, c / 16 % 3, c % 16 / 15.0, u, v);
				}
				im.setRGB(ox + x, oy + y, (int) Math.round(255 * Math.min(1, s / (SS * SS))) << 24 | 0xFFFFFF);
			}
		}
		ImageIO.write(im, "png", new File(a[0]));
	}

	static double glow(double u, double v) {
		double d = Math.max(0, 1 - Math.sqrt(u * u + v * v));
		return d * d * (3 - 2 * d);
	}

	static double mask(int shape, int layer, double k, double u, double v) {
		double val = field(shape, k, u, v);
		double[] cut = shape == 4 ? new double[] { .04, .26, .52 } : shape == 3 ? new double[] { .04, .36, .74 } : new double[] { .04, .30, .74 };
		double soft = layer == 0 ? .09 : layer == 1 ? .10 : .16;
		double m = sm(cut[layer], cut[layer] + soft, val);
		// the cell's edges and the root are always clear, so nothing is ever cut off in a straight line
		m *= sm(1, .86, Math.abs(u)) * sm(0, shape == 4 ? .22 : .13, v) * sm(1, .95, v);
		return m;
	}

	static double field(int shape, double k, double u, double v) {
		double ph = shape * 17.31;
		double die = sm(.45, 1, k);
		if (shape <= 2) {
			double heavy = shape == 2 ? 1.2 : 1;
			double c = (.10 + .24 * v) * Math.sin(v * 5.2 - k * 5.5 + ph) * Math.pow(v, .8);
			double w = .74 * heavy * Math.pow(1 - v, .72) * Math.sqrt(sm(-.02, .2, v));
			double wx = u + .16 * (fbm(u * 1.6 + ph, v * 2.6 - k * 2.4, 3) - .5);
			double d = 1 - Math.abs(wx - c) / Math.max(w, .02);
			// two tongues of noise climbing faster than the flame itself: they bite in from the tip and split it
			double n = fbm(wx * 2.3 + ph * 2, v * 3.6 - k * 4.2, 4), n2 = fbm(wx * 4.6 - ph, v * 5.5 - k * 6.0, 3);
			return d + (n - .52) * (.5 + 2.3 * v) + (n2 - .5) * (.25 + .9 * v) - die * (.25 + .9 * v) - Math.pow(die, 3) * .7;
		}
		if (shape == 3) {
			double c = .10 * Math.sin(v * 3.4 - k * 4 + ph) * v;
			double w = .70 * Math.pow(1 - v, .95) * Math.sqrt(sm(-.02, .16, v));
			double d = 1 - Math.abs(u - c) / Math.max(w, .015);
			// long upright strokes, like a drawn speed flame
			double n = fbm(u * 5.5 + ph, v * 1.3 - k * 2.6, 3);
			return d + (n - .5) * (.5 + 1.5 * v) - die * (.2 + .8 * v) - Math.pow(die, 3) * .7;
		}
		// wisp: thin silk strands folding over each other
		double c = .26 * Math.sin(v * 4.4 - k * 3.2 + ph) * v;
		double env = 1 - Math.abs(u - c) / (.82 * Math.pow(Math.max(0, Math.sin(Math.PI * Math.min(1, .2 + v * .8))), .9) + .02);
		double bend = u - c + .35 * (fbm(u * 1.2 + ph, v * 2.0 - k * 1.6, 3) - .5);
		double r = 1 - Math.abs(Math.sin(bend * 7.5 + 2.2 * Math.sin(v * 3 - k * 2.4 + ph)));
		return Math.min(env, 1) * (.06 + 1.08 * Math.pow(r, 1.6)) - die * .5;
	}

	static double sm(double a, double b, double x) {
		double t = Math.max(0, Math.min(1, (x - a) / (b - a)));
		return t * t * (3 - 2 * t);
	}

	static double fbm(double x, double y, int o) {
		double s = 0, a = .5, t = 0;
		for (int i = 0; i < o; i++) {
			s += a * noise(x, y);
			t += a;
			a *= .5;
			x = x * 2.03 + 11.7;
			y = y * 2.03 + 5.3;
		}
		return s / t;
	}

	static double noise(double x, double y) {
		int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
		double fx = x - xi, fy = y - yi;
		fx = fx * fx * (3 - 2 * fx);
		fy = fy * fy * (3 - 2 * fy);
		return (h(xi, yi) * (1 - fx) + h(xi + 1, yi) * fx) * (1 - fy) + (h(xi, yi + 1) * (1 - fx) + h(xi + 1, yi + 1) * fx) * fy;
	}

	static double h(int x, int y) {
		int n = x * 374761393 + y * 668265263;
		n = (n ^ (n >>> 13)) * 1274126177;
		return ((n ^ (n >>> 16)) & 0xFFFF) / 65535.0;
	}
}
