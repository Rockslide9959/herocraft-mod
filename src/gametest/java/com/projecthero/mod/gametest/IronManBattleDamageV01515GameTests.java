package com.projecthero.mod.gametest;

import java.awt.image.BufferedImage;
import java.io.InputStream;

import javax.imageio.ImageIO;

import com.projecthero.mod.ironman.IronManDamageTiers;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** v0.15.15: the nine Iron Man battle-damage tiers (45 / 40 / ... / 5 %), each strictly worse than the last. */
public class IronManBattleDamageV01515GameTests implements FabricGameTest {
	@GameTest(template = EMPTY_STRUCTURE)
	public void damageTiersStepEveryFivePercent(GameTestHelper h) {
		h.assertTrue(IronManDamageTiers.tier(1f) == 0, "a full suit is clean");
		h.assertTrue(IronManDamageTiers.tier(0.46f) == 0, "46% is still clean");
		float[] at = { 0.45f, 0.40f, 0.35f, 0.30f, 0.25f, 0.20f, 0.15f, 0.10f, 0.05f };
		for (int i = 0; i < at.length; i++) {
			int want = i + 1;
			h.assertTrue(IronManDamageTiers.tier(at[i]) == want, (int) (at[i] * 100) + "% is tier " + want
					+ ", got " + IronManDamageTiers.tier(at[i]));
			h.assertTrue(IronManDamageTiers.tier(at[i] + 0.01f) == want - 1, "just above " + (int) (at[i] * 100) + "% is tier " + (want - 1));
		}
		h.assertTrue(IronManDamageTiers.tier(0f) == IronManDamageTiers.MAX_TIER, "a wrecked suit is the last tier");
		int last = -1;
		for (int p = 100; p >= 0; p--) {
			int t = IronManDamageTiers.tier(p / 100f);
			h.assertTrue(t >= last, "tiers never get better as integrity drops (" + p + "%)");
			last = t;
		}
		h.assertTrue(IronManDamageTiers.SPARK_TIER == IronManDamageTiers.tier(0.25f), "sparks start at 25%");
		h.assertTrue(IronManDamageTiers.SMOKE_TIER == IronManDamageTiers.tier(0.15f), "smoke starts at 15%");
		h.assertTrue(IronManDamageTiers.MAX_TIER == IronManDamageTiers.tier(0.05f), "the wrecked effects start at 5%");
		h.succeed();
	}

	/** Every suit the battle damage draws on (the ten marks + the Hulkbuster body). */
	private static final String[] DAMAGED_SETS = { "mark_1", "mark_1_v2", "mark_iii", "mark_4", "mark_v", "mark_2", "mark_6", "mark_vii",
			"mark_9", "mark_8", "hulkbuster_body", "mark_11", "mark_12", "mark_14", "mark_15", "hulkbuster_2" };
	/** The PMC suits whose lifted faceplate has its own texture corner (u 56-63, v 0-7), composited from the face + hat front. */
	private static final String[] PLATE_SETS = { "mark_1", "mark_1_v2", "mark_iii", "mark_4", "mark_v", "mark_2", "mark_6", "mark_vii", "mark_9",
			"mark_11", "mark_12", "mark_14", "mark_15", "hulkbuster_2" };

	private static BufferedImage png(String path) throws Exception {
		try (InputStream in = IronManBattleDamageV01515GameTests.class.getResourceAsStream(path)) {
			if (in == null) {
				throw new IllegalStateException("missing " + path);
			}
			return ImageIO.read(in);
		}
	}

	/**
	 * v0.17.7 redesign: the damage tiers come from scratchpad/v0177/make_im_battle_damage.js -- every suit has its three atlases
	 * (nine 2x tiers stacked), each tier is further from the clean suit than the one before, and the helmet's base layer stays
	 * opaque at every tier (a broken plate shows the dark under-suit, never the wearer's head).
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void battleDamageTexturesExistForEverySuitAndOnlyGetWorse(GameTestHelper h) throws Exception {
		for (String set : DAMAGED_SETS) {
			BufferedImage src = png("/assets/projecthero/textures/armor/" + set + ".png");
			BufferedImage base = png("/assets/projecthero/textures/armor/damage/" + set + ".png");
			BufferedImage glow = png("/assets/projecthero/textures/armor/damage/" + set + "_glow.png");
			BufferedImage hot = png("/assets/projecthero/textures/armor/damage/" + set + "_hot.png");
			int w = base.getWidth();
			int k = w / src.getWidth();
			h.assertTrue(k >= 1 && w == src.getWidth() * k && base.getHeight() == w * IronManDamageTiers.MAX_TIER,
					set + ": damage atlas is " + IronManDamageTiers.MAX_TIER + " square tiers at a whole multiple of the suit texture");
			h.assertTrue(glow.getWidth() == w && glow.getHeight() == base.getHeight() && hot.getWidth() == w && hot.getHeight() == base.getHeight(),
					set + ": glow / hot atlases match the base atlas");
			long last = 0;
			for (int t = 1; t <= IronManDamageTiers.MAX_TIER; t++) {
				long changed = 0; // total colour distance from the clean suit
				for (int y = 0; y < w; y++) {
					for (int x = 0; x < w; x++) {
						int d = base.getRGB(x, (t - 1) * w + y);
						int c = src.getRGB(x / k, y / k);
						for (int sh = 0; sh <= 24; sh += 8) {
							changed += Math.abs(((d >>> sh) & 0xFF) - ((c >>> sh) & 0xFF));
						}
					}
				}
				h.assertTrue(changed > last, set + " tier " + t + " is worse than tier " + (t - 1) + " (" + changed + " vs " + last + ")");
				last = changed;
				for (int y = 0; y < 16 * k; y++) {
					for (int x = 0; x < 32 * k; x++) {
						boolean headBase = (y < 8 * k && x >= 8 * k && x < 24 * k) || y >= 8 * k;
						if (headBase && (src.getRGB(x / k, y / k) >>> 24) == 255) {
							h.assertTrue((base.getRGB(x, (t - 1) * w + y) >>> 24) == 255, set + " tier " + t + ": see-through helmet base texel at " + x + "," + y);
						}
					}
				}
			}
		}
		h.succeed();
	}

	/** v0.17.7: the lifted faceplate shows exactly the damage of the closed head (its corner = damaged face + hat front). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void damagedFaceplateMatchesTheClosedHead(GameTestHelper h) throws Exception {
		for (String set : PLATE_SETS) {
			BufferedImage base = png("/assets/projecthero/textures/armor/damage/" + set + ".png");
			int w = base.getWidth();
			int k = w / 64;
			for (int t = 1; t <= IronManDamageTiers.MAX_TIER; t++) {
				int y0 = (t - 1) * w;
				for (int y = 0; y < 8 * k; y++) {
					for (int x = 0; x < 8 * k; x++) {
						int o = base.getRGB(40 * k + x, y0 + 8 * k + y);
						int b = base.getRGB(8 * k + x, y0 + 8 * k + y);
						int p = base.getRGB(56 * k + x, y0 + y);
						float a = (o >>> 24) / 255f;
						for (int sh = 0; sh <= 16; sh += 8) {
							int want = Math.round(((o >> sh) & 0xFF) * a + ((b >> sh) & 0xFF) * (1 - a));
							h.assertTrue(Math.abs(((p >> sh) & 0xFF) - want) <= 1, set + " tier " + t + ": faceplate texel " + x + "," + y
									+ " differs from the closed head");
						}
					}
				}
			}
		}
		h.succeed();
	}
}
