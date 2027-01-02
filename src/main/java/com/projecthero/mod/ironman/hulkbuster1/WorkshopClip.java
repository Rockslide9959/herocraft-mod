package com.projecthero.mod.ironman.hulkbuster1;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * v0.18.11 Hulkbuster I: its suit-up, exactly as the approved preview plays it -- the baked pieces, pod and clips
 * ({@code assets/projecthero/hulkbuster_1/workshop.bin}, written by {@code scratchpad/v01812/hb_classic/export_workshop.js}). Pure numbers (no client
 * classes), so the gametests can play it too.
 *
 * <p>Space: model pixels (1/16 block), y up, the suit faces -z and its right hand is at -x; the origin is the pilot's feet. Time: ticks.
 */
public final class WorkshopClip {
	/** The clips: on level ground, flying, hovering over ground the pod can't stand on, and the short one with no pod at all. */
	public static final int GROUND = 0, AIR = 1, HOVER = 2, BARE = 3;
	/** Shapeless tracks: where the pilot is, how their limbs are held, and where their eyes are. */
	public static final String PILOT = "~pilot", HEAD = "~head", ARM_R = "~arm_r", ARM_L = "~arm_l", LEG_R = "~leg_r", LEG_L = "~leg_l", EYE = "~eye",
			BODY = "~body";
	/** The pod has its arms on the pilot after this and before that on the way back (clips with a pod). */
	public static final float REACH = 28.5f;

	/** One face. {@code light}: 0 eyes, 1 the suit's other lights, 2 the pod's lamps, 3 always on, 4 nothing on it glows. */
	public record Quad(boolean skin, boolean twoSided, int light, float[] pos, float[] normal, float[] uv) {
	}

	/** One thing that moves as one: a suit piece, a part of the pod, a bone of the closed suit. */
	public record Shape(String name, List<Quad> quads) {
		public boolean pod() {
			return name.startsWith("pod_");
		}

		public boolean helmet() {
			return name.startsWith("helm") || name.equals("visor") || name.equals("suit_head") || name.equals("collar");
		}
	}

	/** A landing piece: when, where, how hard (0..1), what kind (slam, step, heavy, clank). */
	public record Hit(float at, float[] pos, float power, String kind) {
	}

	/** A sound: when, its slot, where, how loud. */
	public record Cue(float at, String slot, float[] pos, float volume) {
	}

	private record Span(int[] times, float[][] matrices) {
	}

	/** {@code shape} -1 = one of the shapeless tracks. */
	private record Mover(int shape, Span[] spans) {
		float[] at(float quarter) {
			for (Span s : spans) {
				int n = s.times.length;
				if (quarter < s.times[0] || quarter > s.times[n - 1] + 0.999f) {
					continue; // a piece stays until the next sample has it gone
				}
				if (n == 1 || quarter >= s.times[n - 1]) {
					return s.matrices[n - 1];
				}
				int lo = 0, hi = n - 1;
				while (hi - lo > 1) {
					int mid = lo + hi >>> 1;
					if (s.times[mid] <= quarter) {
						lo = mid;
					} else {
						hi = mid;
					}
				}
				float u = (quarter - s.times[lo]) / (s.times[hi] - s.times[lo]);
				float[] a = s.matrices[lo], b = s.matrices[hi], out = new float[12];
				for (int i = 0; i < 12; i++) {
					out[i] = a[i] + (b[i] - a[i]) * u;
				}
				return out;
			}
			return null;
		}
	}

	/** Something to draw: its shape and its 3x4 matrix (row major). */
	public record Placed(Shape shape, float[] matrix) {
	}

	/** One clip. */
	public final class Track {
		public final String name;
		/** Its whole length; when the suit is the pilot's; when it is shut round them; when reactor and eyes come on. */
		public final float length, end, visor, light, eyes;
		private final Mover[] movers;
		private final Map<String, Mover> pilot = new HashMap<>();
		private final byte[] lights;
		public final List<Hit> hits;
		public final List<Cue> cues;

		private Track(DataInputStream in) throws IOException {
			name = in.readUTF();
			length = in.readFloat();
			end = in.readFloat();
			visor = in.readFloat();
			light = in.readFloat();
			eyes = in.readFloat();
			List<Mover> list = new ArrayList<>();
			for (int n = in.readUnsignedShort(); n > 0; n--) {
				String id = in.readUTF();
				int shape = in.readShort();
				Span[] spans = new Span[in.readUnsignedShort()];
				for (int s = 0; s < spans.length; s++) {
					int k = in.readUnsignedShort();
					int[] times = new int[k];
					float[][] m = new float[k][12];
					for (int i = 0; i < k; i++) {
						times[i] = in.readUnsignedShort();
						for (int j = 0; j < 12; j++) {
							m[i][j] = Float.float16ToFloat(in.readShort());
						}
					}
					spans[s] = new Span(times, m);
				}
				Mover mover = new Mover(shape, spans);
				if (shape < 0) {
					pilot.put(id, mover);
				} else {
					list.add(mover);
				}
			}
			movers = list.toArray(Mover[]::new);
			lights = in.readNBytes(in.readUnsignedShort() * 3);
			List<Hit> hs = new ArrayList<>();
			for (int n = in.readUnsignedShort(); n > 0; n--) {
				hs.add(new Hit(in.readFloat(), floats(in, 3), in.readFloat(), in.readUTF()));
			}
			hits = List.copyOf(hs);
			List<Cue> cs = new ArrayList<>();
			for (int n = in.readUnsignedShort(); n > 0; n--) {
				float at = in.readFloat();
				String slot = in.readUTF();
				cs.add(new Cue(at, slot, floats(in, 3), in.readFloat()));
			}
			cues = List.copyOf(cs);
		}

		public boolean pod() {
			return !"bare".equals(name);
		}

		/** Everything there is to see at clip time {@code t}. */
		public List<Placed> play(float t) {
			List<Placed> out = new ArrayList<>(64);
			for (Mover m : movers) {
				float[] at = m.at(t * 4f);
				if (at != null) {
					out.add(new Placed(shapes.get(m.shape), at));
				}
			}
			return out;
		}

		/** A shape's last moment in the clip. */
		public record Last(Shape shape, float at, float[] matrix) {
		}

		/** When and where every shape whose name has {@code tag} in it is seen last. */
		public List<Last> ends(String tag) {
			List<Last> out = new ArrayList<>();
			for (Mover m : movers) {
				Shape s = shapes.get(m.shape);
				if (s.name().contains(tag)) {
					Span span = m.spans[m.spans.length - 1];
					int n = span.times.length - 1;
					out.add(new Last(s, span.times[n] / 4f, span.matrices[n]));
				}
			}
			return out;
		}

		/** One of the pilot's tracks ({@link #PILOT}, {@link #EYE}, a limb), or null while the suit is shut. */
		public float[] pilot(String id, float t) {
			Mover m = pilot.get(id);
			return m == null ? null : m.at(net.minecraft.util.Mth.clamp(t, 0f, length) * 4f);
		}

		/** How bright light group {@code group} is (0..1). */
		public float light(int group, float t) {
			int n = lights.length / 3, i = net.minecraft.util.Mth.clamp((int) (t * 4f), 0, n - 1);
			return group > 2 ? group == 3 ? 1f : 0f : lights[i * 3 + group] / 100f;
		}
	}

	public final List<Shape> shapes;
	private final Track[] tracks;

	private static WorkshopClip instance, repairs;

	/** The baked suit-up (read once from the mod's own files). */
	public static synchronized WorkshopClip get() {
		if (instance == null) {
			instance = read("workshop.bin");
		}
		return instance;
	}

	/** v0.18.11: the drone repairing a part of a worn suit, in the chest bone's own space (written by {@code export_repair.js}). */
	public static synchronized Track repair(int part) {
		if (repairs == null) {
			repairs = read("repair.bin");
		}
		return repairs.tracks[part == com.projecthero.mod.ironman.HulkbusterParts.HEAD ? 1 : part == com.projecthero.mod.ironman.HulkbusterParts.TORSO ? 0 : part];
	}

	private static WorkshopClip read(String file) {
		try (InputStream raw = WorkshopClip.class.getResourceAsStream("/assets/projecthero/hulkbuster_1/" + file)) {
			if (raw == null) {
				throw new IllegalStateException("Missing " + file);
			}
			return new WorkshopClip(new DataInputStream(new BufferedInputStream(raw)));
		} catch (IOException e) {
			throw new IllegalStateException("Could not read " + file, e);
		}
	}

	public static Track track(int variant) {
		Track[] t = get().tracks;
		return t[net.minecraft.util.Mth.clamp(variant, 0, t.length - 1)];
	}

	private WorkshopClip(DataInputStream in) throws IOException {
		if (in.readUnsignedShort() != 0x4831) {
			throw new IOException("Not a workshop clip");
		}
		List<Shape> ss = new ArrayList<>();
		for (int n = in.readUnsignedShort(); n > 0; n--) {
			String name = in.readUTF();
			List<Quad> quads = new ArrayList<>();
			for (int q = in.readUnsignedShort(); q > 0; q--) {
				int flags = in.readByte(), light = in.readByte();
				quads.add(new Quad((flags & 1) != 0, (flags & 2) != 0, light, floats(in, 12), floats(in, 3), floats(in, 8)));
			}
			ss.add(new Shape(name, List.copyOf(quads)));
		}
		shapes = List.copyOf(ss);
		tracks = new Track[in.readUnsignedShort()];
		for (int i = 0; i < tracks.length; i++) {
			tracks[i] = new Track(in);
		}
	}

	private static float[] floats(DataInputStream in, int n) throws IOException {
		float[] out = new float[n];
		for (int i = 0; i < n; i++) {
			out[i] = in.readFloat();
		}
		return out;
	}

	public static float[] apply(float[] m, float x, float y, float z) {
		return new float[] { m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11] };
	}
}
