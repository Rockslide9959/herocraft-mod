package com.projecthero.mod.client.cyborg;

import static com.projecthero.mod.client.cyborg.CyborgTech.BLACK;
import static com.projecthero.mod.client.cyborg.CyborgTech.CORE;
import static com.projecthero.mod.client.cyborg.CyborgTech.CYAN;
import static com.projecthero.mod.client.cyborg.CyborgTech.DARK;
import static com.projecthero.mod.client.cyborg.CyborgTech.LIGHT;
import static com.projecthero.mod.client.cyborg.CyborgTech.MID;
import static com.projecthero.mod.client.cyborg.CyborgTech.RED;
import static com.projecthero.mod.client.cyborg.CyborgTech.SILVER;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.cyborg.CyborgTech.Voxel;
import com.projecthero.mod.cyborg.CyborgConfig;
import com.projecthero.mod.cyborg.CyborgTools;
import com.projecthero.mod.cyborg.data.CyborgState;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 Cyborg revamp (user: "the arm visibly re-forms into each tool, built from the forearm"): the arm tools in voxels on the
 * {@link CyborgTech} palette, built from the elbow out (the newest voxels glow cyan) when a tool comes out or is used, folded back
 * the same way when it goes away. The Arm Saw is {@link CyborgTech}'s own disc; the rest are here:
 * <ul>
 *   <li><b>Arm Drill</b> -- the hand closes into a fluted cone on a collared housing, spinning.</li>
 *   <li><b>Welding Torch</b> -- a nozzle past the fist with a fuel cell on the forearm and a blue-white jet.</li>
 *   <li><b>Medical Arm</b> -- an emitter ring round the wrist, three prongs, a red-cross panel; a soft cyan glow.</li>
 *   <li><b>Scanner</b> -- a small dish on the back of the wrist (shown while the Scan is used).</li>
 *   <li><b>Circuit Link</b> -- a plug with two prongs on a cable (shown while it is used).</li>
 *   <li><b>Boom Tube</b> -- a little emitter block with glowing seams (shown while it is used).</li>
 *   <li><b>Arm Laser</b> -- a slim emitter along the forearm with a red lens at the fist (while Z is held).</li>
 * </ul>
 * Arm space: x across the arm cube ({@code x0}..{@code x0 + w}), y from the shoulder (-2) to the fist (10), -z the front.
 */
public final class CyborgToolsRender {
	private static final Map<String, List<Voxel>> CACHE = new ConcurrentHashMap<>();

	private CyborgToolsRender() {
	}

	private static CyborgState state(Player p) {
		return p.getAttachedOrElse(ModAttachments.CYBORG_STATE, null);
	}

	/**
	 * How built {@code tool} is on the forearm, 0..1. A hand tool builds while it is out and folds after it is put away; the three
	 * used tools (Scanner, Circuit Link, Boom Tube) build, hold a second and fold after each use.
	 */
	public static float built(Player player, int tool, float partial) {
		CyborgState s = state(player);
		if (s == null || !s.hasPower || player.level() == null || Math.floorMod(s.kit.tool, CyborgTools.COUNT) != tool
				|| com.projecthero.mod.cyborg.Cyborg.hologram(player)) {
			return 0f;
		}
		float age = player.level().getGameTime() - s.kit.toolChange + partial;
		if (age < 0f) {
			return 0f;
		}
		float form = CyborgConfig.TOOL_FORM_TICKS;
		if (CyborgTools.handTool(tool)) {
			return s.kit.toolOut ? Mth.clamp(age / form, 0f, 1f) : Mth.clamp(1f - age / form, 0f, 1f);
		}
		float hold = tool == CyborgTools.CIRCUIT && com.projecthero.mod.cyborg.Cyborg.hasPower(player) ? 30f : 22f;
		if (age < form) {
			return age / form;
		}
		if (age < form + hold) {
			return 1f;
		}
		return Mth.clamp(1f - (age - form - hold) / form, 0f, 1f);
	}

	/** The tools on {@code arm} (the main arm), third or first person. */
	static void render(PoseStack pose, MultiBufferSource buffers, int light, Player player, ModelPart arm, boolean right, boolean slim, float partial,
			float age) {
		CyborgState s = state(player);
		if (s == null || !s.hasPower) {
			return;
		}
		int w = slim ? 3 : 4;
		float x0 = right ? (slim ? -2f : -3f) : -1f;
		float cx = x0 + w / 2f;
		float out = right ? x0 - 0.5f : x0 + w; // the outside face of the forearm
		for (int tool : new int[] { CyborgTools.DRILL, CyborgTools.TORCH, CyborgTools.MEDICAL, CyborgTools.SCANNER, CyborgTools.CIRCUIT,
				CyborgTools.BOOM }) {
			float b = built(player, tool, partial);
			if (b <= 0f) {
				continue;
			}
			pose.pushPose();
			arm.translateAndRotate(pose);
			String key = tool + (right ? "r" : "l") + (slim ? "s" : "w");
			switch (tool) {
				case CyborgTools.DRILL -> {
					CyborgTech.voxels(pose, buffers, light, CACHE.computeIfAbsent("hs" + key, k -> drillHousing(x0, w)), b, true);
					// the bit spins about the arm's axis
					pose.translate(cx / 16f, 0f, 0f);
					pose.mulPose(Axis.YP.rotation(age * (player.swinging ? 2.4f : 0.9f)));
					CyborgTech.voxels(pose, buffers, light, CACHE.computeIfAbsent("bit", k -> drillBit()), Mth.clamp(b * 1.4f - 0.4f, 0f, 1f), true);
				}
				case CyborgTools.TORCH -> {
					CyborgTech.voxels(pose, buffers, light, CACHE.computeIfAbsent(key, k -> torch(x0, w, out)), b, true);
					if (b >= 1f) {
						CyborgTech.jet(pose, buffers, cx, 14.2f, 0f, 0.7f, 0.18f + 0.04f * Mth.sin(age * 2.3f), age);
					}
				}
				case CyborgTools.MEDICAL -> CyborgTech.voxels(pose, buffers, light, CACHE.computeIfAbsent(key, k -> medical(x0, w, out)), b, true);
				case CyborgTools.SCANNER -> CyborgTech.voxels(pose, buffers, light, CACHE.computeIfAbsent(key, k -> scanner(x0, w, out, right)), b, true);
				case CyborgTools.CIRCUIT -> CyborgTech.voxels(pose, buffers, light, CACHE.computeIfAbsent(key, k -> plug(x0, w)), b, true);
				default -> CyborgTech.voxels(pose, buffers, light, CACHE.computeIfAbsent(key, k -> boom(x0, w)), b, true);
			}
			pose.popPose();
		}
		// the Arm Laser's emitter
		if (player.level() != null && s.kit.laserUntil > player.level().getGameTime() - 4) {
			float b = Mth.clamp((s.kit.laserUntil - player.level().getGameTime() + 4 - partial) / 4f, 0f, 1f);
			pose.pushPose();
			arm.translateAndRotate(pose);
			CyborgTech.voxels(pose, buffers, light, CACHE.computeIfAbsent("laser" + (right ? "r" : "l") + (slim ? "s" : "w"), k -> laser(x0, w, out)),
					b, true);
			pose.popPose();
		}
	}

	// ---------------------------------------------------------------- the voxel models

	/** Built from the elbow (y 4) out to the tip. */
	private static List<Voxel> fromElbow(List<Voxel> v, float tip) {
		List<Voxel> out = new ArrayList<>();
		for (Voxel a : v) {
			float o = Mth.clamp(((a.y() - 4f) / Math.max(1f, tip - 4f)) * 0.85f + 0.15f * CyborgTech.hash(a), 0f, 1f);
			out.add(new Voxel(a.x(), a.y(), a.z(), a.size(), a.colour(), o));
		}
		out.sort(Comparator.comparingDouble(Voxel::order));
		return out;
	}

	/** A collar of plates round the forearm from y0 to y1 (the arm cube is x0..x0+w by -2..2). */
	private static void collar(List<Voxel> v, float x0, int w, float y0, float y1, int colour, int band) {
		float h = 0.5f;
		float lo = x0 - 0.5f, hi = x0 + w;
		for (float y = y0; y < y1; y += h) {
			for (float x = lo; x <= hi; x += h) {
				for (float z = -2.5f; z <= 2f; z += h) {
					boolean edge = x == lo || x == hi || z == -2.5f || z == 2f;
					if (edge) {
						v.add(new Voxel(x, y, z, h, y == y1 - h ? band : colour, 0f));
					}
				}
			}
		}
	}

	private static List<Voxel> drillHousing(float x0, int w) {
		List<Voxel> v = new ArrayList<>();
		collar(v, x0, w, 5f, 9.5f, MID, CYAN);
		// the motor ring at the wrist
		float cx = x0 + w / 2f;
		for (float a = 0; a < 360; a += 22.5f) {
			double r = Math.toRadians(a);
			v.add(new Voxel(cx + (float) Math.cos(r) * 2.6f - 0.25f, 9.5f, (float) Math.sin(r) * 2.6f - 0.25f, 0.5f, SILVER, 0f));
		}
		return fromElbow(v, 10f);
	}

	/** The fluted cone, centred on the arm's axis (x 0), y 10..17, spinning. */
	private static List<Voxel> drillBit() {
		List<Voxel> v = new ArrayList<>();
		float h = 0.5f;
		for (float y = 10f; y < 17f; y += h) {
			float r = 2.4f * (1f - (y - 10f) / 7.2f);
			for (float x = -2.5f; x <= 2.5f; x += h) {
				for (float z = -2.5f; z <= 2.5f; z += h) {
					float d = (float) Math.sqrt((x + h / 2) * (x + h / 2) + (z + h / 2) * (z + h / 2));
					if (d > r || d < r - 0.9f) {
						continue;
					}
					double ang = Math.atan2(z + h / 2, x + h / 2);
					// two spiral flutes
					boolean flute = ((int) Math.floor((ang / Math.PI + (y - 10f) * 0.35f) * 2f) & 1) == 0;
					v.add(new Voxel(x, y, z, h, y > 16f ? SILVER : flute ? LIGHT : DARK, 0f));
				}
			}
		}
		return fromElbow(v, 17f);
	}

	private static List<Voxel> torch(float x0, int w, float out) {
		List<Voxel> v = new ArrayList<>();
		float h = 0.5f;
		float cx = x0 + w / 2f;
		collar(v, x0, w, 7.5f, 9.5f, DARK, SILVER);
		// the nozzle: a tapered tube past the fist
		for (float y = 9.5f; y < 14f; y += h) {
			float r = y < 12f ? 1.2f : 0.8f;
			for (float x = -1.5f; x <= 1.5f; x += h) {
				for (float z = -1.5f; z <= 1.5f; z += h) {
					float d = (float) Math.sqrt((x + h / 2) * (x + h / 2) + (z + h / 2) * (z + h / 2));
					if (d <= r && d > r - 0.6f) {
						v.add(new Voxel(cx + x, y, z, h, y >= 13.5f ? CORE : y < 10.5f ? SILVER : MID, 0f));
					}
				}
			}
		}
		// the fuel cell on the outside of the forearm, with its feed line
		for (float y = 3.5f; y < 7.5f; y += h) {
			for (float z = -1.5f; z < 1.5f; z += h) {
				v.add(new Voxel(out + (out < x0 ? -0.5f : 0.5f), y, z, h, y == 5f ? CYAN : RED, 0f));
			}
		}
		return fromElbow(v, 14f);
	}

	private static List<Voxel> medical(float x0, int w, float out) {
		List<Voxel> v = new ArrayList<>();
		float h = 0.5f;
		float cx = x0 + w / 2f;
		collar(v, x0, w, 6f, 8f, LIGHT, CYAN);
		// the emitter ring round the wrist
		for (float a = 0; a < 360; a += 15f) {
			double r = Math.toRadians(a);
			v.add(new Voxel(cx + (float) Math.cos(r) * 3f - 0.25f, 9.5f, (float) Math.sin(r) * 3f - 0.25f, 0.5f, (int) a % 45 == 0 ? CORE : LIGHT, 0f));
		}
		// three prongs reaching past the fist, glowing tips
		for (int i = 0; i < 3; i++) {
			double r = Math.toRadians(90 + i * 120);
			float px = cx + (float) Math.cos(r) * 1.6f - 0.25f, pz = (float) Math.sin(r) * 1.6f - 0.25f;
			for (float y = 10f; y < 13f; y += h) {
				v.add(new Voxel(px, y, pz, h, y >= 12.5f ? CORE : SILVER, 0f));
			}
		}
		// the red-cross panel on the outside of the forearm
		float px = out + (out < x0 ? -0.5f : 0.5f);
		for (float y = 2.5f; y < 5.5f; y += h) {
			for (float z = -1.5f; z < 1.5f; z += h) {
				boolean cross = (y >= 3.5f && y < 4.5f) || (z >= -0.5f && z < 0.5f);
				v.add(new Voxel(px, y, z, h, cross ? RED : LIGHT, 0f));
			}
		}
		return fromElbow(v, 13f);
	}

	private static List<Voxel> scanner(float x0, int w, float out, boolean right) {
		List<Voxel> v = new ArrayList<>();
		float h = 0.5f;
		float base = out + (out < x0 ? -0.5f : 0.5f);
		float dir = out < x0 ? -1f : 1f;
		// a stalk out from the back of the wrist
		for (float i = 0; i < 1.5f; i += h) {
			v.add(new Voxel(base + dir * i, 8f, -0.25f, h, DARK, 0f));
		}
		// the dish, facing forward (-z), radius 2.5
		float dx = base + dir * 1.5f;
		for (float y = 5.5f; y <= 10.5f; y += h) {
			for (float x = -2.5f; x <= 2.5f; x += h) {
				float d = (float) Math.sqrt(x * x + (y - 8f) * (y - 8f));
				if (d > 2.6f) {
					continue;
				}
				float z = -1.5f + d * 0.3f; // cupped
				v.add(new Voxel(dx + x * 0.0f + dir * 0f + (x * 0.25f), y, z + x * 0f, h, d < 0.6f ? CORE : d > 2.1f ? SILVER : MID, 0f));
			}
		}
		// the antenna with a red tip
		for (float z = -2f; z > -4.5f; z -= h) {
			v.add(new Voxel(dx, 8f, z, h, z <= -4f ? RED : SILVER, 0f));
		}
		return fromElbow(v, 11f);
	}

	private static List<Voxel> plug(float x0, int w) {
		List<Voxel> v = new ArrayList<>();
		float h = 0.5f;
		float cx = x0 + w / 2f;
		collar(v, x0, w, 8f, 9.5f, DARK, CYAN);
		// the plug body past the fist
		for (float y = 10f; y < 12f; y += h) {
			for (float x = cx - 1f; x < cx + 1f; x += h) {
				for (float z = -1f; z < 1f; z += h) {
					v.add(new Voxel(x, y, z, h, y == 11f ? CYAN : BLACK, 0f));
				}
			}
		}
		// two prongs
		for (float y = 12f; y < 14f; y += h) {
			v.add(new Voxel(cx - 0.75f, y, -0.25f, h, SILVER, 0f));
			v.add(new Voxel(cx + 0.25f, y, -0.25f, h, SILVER, 0f));
		}
		return fromElbow(v, 14f);
	}

	private static List<Voxel> boom(float x0, int w) {
		List<Voxel> v = new ArrayList<>();
		float h = 0.5f;
		float cx = x0 + w / 2f;
		collar(v, x0, w, 7.5f, 9.5f, MID, CYAN);
		// a little emitter block, its seams glowing, a core on the front
		for (float y = 9.5f; y < 12.5f; y += h) {
			for (float x = cx - 1.5f; x < cx + 1.5f; x += h) {
				for (float z = -1.5f; z < 1.5f; z += h) {
					boolean edge = x == cx - 1.5f || x == cx + 1f || z == -1.5f || z == 1f || y == 9.5f || y == 12f;
					if (!edge) {
						continue;
					}
					boolean seam = y == 11f || Math.abs(x - cx + 0.25f) < 0.3f;
					v.add(new Voxel(x, y, z, h, z == -1.5f && y == 11f && Math.abs(x - cx + 0.25f) < 0.6f ? CORE : seam ? CYAN : DARK, 0f));
				}
			}
		}
		return fromElbow(v, 12.5f);
	}

	private static List<Voxel> laser(float x0, int w, float out) {
		List<Voxel> v = new ArrayList<>();
		float h = 0.5f;
		float cx = x0 + w / 2f;
		// a slim emitter rail along the top (front, -z) of the forearm, the red lens at the fist
		for (float y = 4f; y < 11f; y += h) {
			v.add(new Voxel(cx - 0.5f, y, -2.5f, h, y >= 10f ? RED : y == 7f ? CYAN : DARK, 0f));
			v.add(new Voxel(cx, y, -2.5f, h, y >= 10f ? RED : SILVER, 0f));
		}
		for (float x = cx - 1f; x < cx + 1f; x += h) {
			v.add(new Voxel(x, 10.5f, -3f, h, RED, 0f));
		}
		return fromElbow(v, 11f);
	}
}
