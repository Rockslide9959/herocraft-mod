package com.projecthero.mod.client.ironman.nano;
import java.awt.image.BufferedImage; import java.io.File; import javax.imageio.ImageIO;
/** Paints the Mk XII under-armour as a skin of 128 x 128, wide and slim arms: base layer = finished, second layer's place = the bare mesh that comes first. Clear = the wearer's own skin (eyes). See paint.sh. */
final class PaintUndersuit {
	static final double BRIGHT = 2.35;
	static int enc(double x) { return (int) Math.round(255 * Math.pow(Math.max(0, Math.min(1, x * BRIGHT)), 1 / 2.2)); }
	static int grey(double s, double red) { return 0xFF000000 | enc(s * .96 + red) << 16 | enc(s + red * .06) << 8 | enc(s * 1.1 + red * .04); }
	public static void main(String[] a) throws Exception {
		NanoRig.load(); NanoUndersuit.load();
		for (int slim = 0; slim < 2; slim++) {
			BufferedImage img = new BufferedImage(128, 128, 2);
			for (NanoRig.Part p : NanoRig.PARTS) for (int f = 0; f < 6; f++) {
				boolean arm = slim == 1 && (p.id() == 2 || p.id() == 3), sq = arm && f != 0 && f != 2;
				int off = !arm ? p.texU(f, false) - p.bu() : f == 0 ? 0 : f == 3 ? 11 : f == 2 || f == 5 ? 7 : 4, w = (sq ? 3 : p.fw(f)) * 2, h = p.fh(f) * 2;
				for (int i = 0; i < w; i++) for (int j = 0; j < h; j++) {
					int si = sq ? (int) ((i + .5) * 4 / 3) : i; NanoRig.Cell c = NanoRig.CELLS.get(NanoRig.AT[p.id()][f][si][j]);
					if (NanoUndersuit.open(c)) continue;
					NanoRig.Cell weave = NanoRig.CELLS.get(NanoRig.AT[p.id()][f][Math.min(p.fw(f) * 2 - 1, i)][j]);
					double mesh = NanoUndersuit.MESH * (((i + j) & 1) == 0 ? Math.max(1.25, NanoUndersuit.weave(weave)) : .45), s = NanoUndersuit.SEAMS.get(c.id) ? NanoUndersuit.MESH * .3 : mesh, red = 0;
					for (NanoUndersuit.Piece q : NanoUndersuit.PIECES) if (q.part == p.id() && q.f == f && q.shows[si][j]) { s = q.shade[si][j]; red = q.light[si][j]; if (q.kind == NanoUndersuit.LAMP) red *= 2.2; }
					img.setRGB((p.bu() + off) * 2 + i, p.texV(f, false) * 2 + j, grey(s, red)); img.setRGB((p.ou() + off) * 2 + i, p.texV(f, true) * 2 + j, grey(mesh, 0));
				}
			}
			ImageIO.write(img, "png", new File(a[0] + "/underarmour" + (slim == 1 ? "_slim" : "") + ".png"));
			if (a.length > 1) preview(img, slim == 1, a[1] + "/look" + slim + ".png");
		}
	}
	/** Front, right side and back, 10 times as large. */
	static void preview(BufferedImage t, boolean slim, String to) throws Exception {
		BufferedImage o = new BufferedImage(1000, 680, 1); java.awt.Graphics2D g = o.createGraphics(); g.setColor(new java.awt.Color(150, 170, 200)); g.fillRect(0, 0, 1000, 680); int aw = slim ? 3 : 4;
		int[][] front = { { 8, 8, 8, 8, 4, 0 }, { 20, 20, 8, 12, 4, 8 }, { 44, 20, aw, 12, 4 - aw, 8 }, { 36, 52, aw, 12, 12, 8 }, { 4, 20, 4, 12, 4, 20 }, { 20, 52, 4, 12, 8, 20 } };
		int[][] back = { { 24, 8, 8, 8, 4, 0 }, { 32, 20, 8, 12, 4, 8 }, { 44 + aw + 4, 20, aw, 12, 12, 8 }, { 36 + aw + 4, 52, aw, 12, 4 - aw, 8 }, { 12, 20, 4, 12, 8, 20 }, { 28, 52, 4, 12, 4, 20 } };
		int[][] side = { { 0, 8, 8, 8, 4, 0 }, { 40, 20, 4, 12, 6, 8 }, { 0, 20, 4, 12, 6, 20 } };
		int k = 0; for (int[][] v : new int[][][] { front, side, back }) { for (int[] r : v) g.drawImage(t, 10 + k * 330 + r[4] * 20, 20 + r[5] * 20, 10 + k * 330 + (r[4] + r[2]) * 20, 20 + (r[5] + r[3]) * 20, r[0] * 2, r[1] * 2, (r[0] + r[2]) * 2, (r[1] + r[3]) * 2, null); k++; }
		ImageIO.write(o, "png", new File(to));
	}
}
