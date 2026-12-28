import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** The chest units old and new:  java UnitSheet <textures> <wearer.png> <out dir>   -> one cell per picture, <row>_<mark>.png, and close.png. */
public final class UnitSheet extends EraPreview {
	static final int CW = 400, CH = 400;
	public static void main(String[] a) throws Exception {
		mark = 17; DUR = 2.5; skin = ImageIO.read(new File(a[1])); surface(); times(); EraPreview e = new EraPreview(); new File(a[2]).mkdirs(); double r = Math.toRadians(1);
		int[] marks = { 12, 16, 17, 18, 19, 20 }; String only = a.length > 3 ? a[3] : "old new oldside newside suit close";
		for (int m : marks) for (String row : only.split(" ")) {
			if (row.equals("close") && m != 17) continue; boolean worn = row.equals("suit"), old = row.startsWith("old"), side = row.endsWith("side");
			suit = ImageIO.read(new File(a[0], "mark_" + m + ".png")); glow = ImageIO.read(new File(a[0], "mark_" + m + "_glowmask.png")); mark = 17; look(17);
			e.begin(worn ? 9 : 0, row.equals("close") ? new double[] { 0, 20.4, -2, 0, 0, 17, 30 * r } : new double[] { 0, 20, 0, side ? 74 * r : 14 * r, 5 * r, 38, 30 * r });
			e.bleedingEdge();
			if (m == 12) HOT = new float[] { 1.0f, .035f, .03f }; else { mark = m; look(m); }
			if (old) { if (m == 12) e.unit(); else e.chestUnitOld(); } else e.unit2(m, worn ? .62 : .24, 0, worn ? 1 : .85, worn ? .0 : 0); mark = 17;
			byte[] b = e.end(); BufferedImage o = new BufferedImage(CW, CH, 1); int x0 = (W - CW) / 2, y0 = (H - CH) / 2; if (row.equals("close")) { o = new BufferedImage(H, H, 1); x0 = (W - H) / 2; y0 = 0; }
			for (int y = 0; y < o.getHeight(); y++) for (int x = 0; x < o.getWidth(); x++) { int p = ((y + y0) * W + x + x0) * 3; o.setRGB(x, y, (b[p] & 255) << 16 | (b[p + 1] & 255) << 8 | b[p + 2] & 255); }
			ImageIO.write(o, "png", new File(a[2], row + "_" + m + ".png"));
		}
	}
}
