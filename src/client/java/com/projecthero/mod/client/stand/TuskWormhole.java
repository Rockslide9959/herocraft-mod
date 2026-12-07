package com.projecthero.mod.client.stand;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.stand.StandMove;
import com.projecthero.mod.stand.StandType;
import com.projecthero.mod.stand.Stands;
import com.projecthero.mod.stand.Tusk;
import com.projecthero.mod.stand.TuskMoves;
import com.projecthero.mod.stand.TuskTravel;
import com.projecthero.mod.stand.data.StandState;
import com.projecthero.mod.stand.data.TuskLook;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Wormhole Travel as it looks: he fires into his own chest, the hollow opens there and moves down his body while he is spun into
 * it, it slides over floors, walls and ceilings to where he aimed, and he spins out of it. Everyone sees him go and come back; the hole is a Stand
 * thing. His own view follows the hole. The timeline is {@link TuskTravel}'s.
 */
public final class TuskWormhole {
	private static final int DARK = 0x07040C;
	private static final int PINK = 0xFF7FC8;
	private static final Vec3 UP = new Vec3(0, 1, 0);

	private record Trip(long at, TuskTravel.Way way) {
	}

	private static final Map<Integer, Trip> WAYS = new ConcurrentHashMap<>();
	private static boolean pov;
	private static Vec3 focus, facing;
	private static float focusAt;

	private TuskWormhole() {
	}

	static void reset() {
		WAYS.clear();
		focus = null;
	}

	/** His own view is following the hole (no first-person hands). */
	public static boolean active() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && Tusk.travelAge(mc.player, 0f) >= 0f;
	}

	public static boolean pov() {
		return pov;
	}

	private static float smooth(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	private static TuskTravel.Way path(Player p, TuskLook l) {
		Trip w = WAYS.get(p.getId());
		if (w == null || w.at != l.travelAt()) {
			w = new Trip(l.travelAt(), TuskTravel.path(p.level(), l.from(), l.to(), l.side()));
			WAYS.put(p.getId(), w);
		}
		return w.way;
	}

	private static Vec3 side(net.minecraft.core.Direction d) {
		return Vec3.atLowerCornerOf(d.getNormal());
	}

	/** Come up again: the teleport has reached this client. */
	private static boolean arrived(Player p, TuskLook l, float partial) {
		return p.getPosition(partial).distanceToSqr(l.exit()) < 1.0;
	}

	/** He is inside the hole: nothing of him to draw. */
	public static boolean hidden(Player p, float partial) {
		float age = Tusk.travelAge(p, partial);
		return age >= TuskTravel.IN && (age < TuskTravel.IN + Tusk.look(p).travel() || !arrived(p, Tusk.look(p), partial));
	}

	/** How much of him is there: 1 whole, 0 gone (Tusk itself goes and comes with him). */
	static float whole(Player p, float partial) {
		float age = Tusk.travelAge(p, partial);
		if (age < 0f) {
			return 1f;
		}
		if (age < TuskTravel.IN) {
			return 1f - smooth((age - TuskTravel.SHOT - 6f) / (TuskTravel.IN - TuskTravel.SHOT - 6f));
		}
		return hidden(p, partial) ? 0f : smooth((age - TuskTravel.IN - Tusk.look(p).travel()) / (TuskTravel.OUT - 1f));
	}

	private static float spin(Player p, float partial) {
		float w = 1f - whole(p, partial);
		return (w * 0.35f + w * w * 0.65f) * 1080f;
	}

	private static Vec3 ahead(Player p, float partial) {
		float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
		return new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
	}

	/** Where the hollow is on his body, from his position: the chest, then down to the feet. */
	private static Vec3 onBody(Player p, TuskLook l, float age, float partial) {
		float down = smooth((age - TuskTravel.SHOT - 6f) / (TuskTravel.IN - TuskTravel.SHOT - 8f));
		Vec3 feet = l.from().subtract(p.getPosition(partial)).add(0, 0.03, 0);
		Vec3 chest = TuskCrawlPose.lying(p) ? ahead(p, partial).scale(0.12).add(0, 0.42, 0) : new Vec3(0, 1.2, 0);
		return chest.lerp(feet, down);
	}

	/** From the start of {@code PlayerRenderer.setupRotations}: spun round the hole and drawn into it. */
	public static void body(Player p, PoseStack pose, float partial) {
		float age = Tusk.travelAge(p, partial), w = whole(p, partial);
		if (age < 0f || w >= 1f) {
			return;
		}
		TuskLook l = Tusk.look(p);
		boolean in = age < TuskTravel.IN;
		// out of the hole, wherever it is: the floor, a wall, the ceiling over his head
		Vec3 c = in ? onBody(p, l, age, partial) : l.to().subtract(p.getPosition(partial)).add(side(l.side()).scale(0.02));
		float s = 0.03f + 0.97f * w;
		pose.translate(c.x, c.y, c.z);
		pose.mulPose(Axis.of(side(in ? net.minecraft.core.Direction.UP : l.side()).toVector3f()).rotationDegrees(spin(p, partial)));
		pose.scale(s, s, s);
		pose.translate(-c.x, -c.y, -c.z);
	}

	// ================================================================ the hole

	private static void hole(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 n, Vec3 eye, float r, float time, float a) {
		if (r < 0.01f || a <= 0f) {
			return;
		}
		TuskFx.disc(vc, m, c, n, r * 1.35f, TuskFx.GOLD, a * 0.35f, 0f);
		TuskFx.disc(vc, m, c, n, r, DARK, a, a);
		Vec3 top = c.add(n.scale(0.008));
		TuskFx.swirl(vc, m, top, n.scale(0.02), eye, 3, r * 0.92f, -time * 0.9f, PINK, a * 0.55f);
		TuskFx.ring(vc, m, top, n, r * 1.03f, r * 0.2f, TuskFx.GOLD, a);
		TuskFx.ring(vc, m, top, n, r * 1.03f, r * 0.07f, TuskFx.HOT, a);
	}

	static void render(VertexConsumer vc, Matrix4f m, Player p, TuskLook l, float partial, float time, Vec3 eye) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !Stands.seesStands(mc.player)) {
			return;
		}
		float age = Tusk.travelAge(p, partial);
		if (age < 0f) {
			if (p == mc.player) {
				aim(vc, m, p, l, eye, time);
			}
			return;
		}
		Vec3 at = p.getPosition(partial);
		int there = TuskTravel.IN + l.travel();
		if (p == mc.player && age < there) {
			marker(vc, m, l.to(), side(l.side()), eye, time, Math.min(1f, age / 4f));
		}
		if (age < TuskTravel.IN) {
			if (age < TuskTravel.SHOT) {
				return;
			}
			float open = smooth((age - TuskTravel.SHOT) / 6f), down = smooth((age - TuskTravel.SHOT - 6f) / (TuskTravel.IN - TuskTravel.SHOT - 8f));
			Vec3 c = at.add(onBody(p, l, age, partial));
			boolean lying = TuskCrawlPose.lying(p);
			Vec3 f = ahead(p, partial).yRot(spin(p, partial) * Mth.DEG_TO_RAD);
			Vec3 n = (lying ? UP.add(f.scale(-0.7)).normalize() : f).lerp(UP, smooth(down * 1.4f)).normalize();
			float r = open * Mth.lerp(down, lying ? 0.2f : 0.22f, 0.55f), w = whole(p, partial);
			// the hollow goes right through him: one mouth on each side, closing up as he does
			double half = (lying ? 0.17 : 0.16) * w + 0.004;
			hole(vc, m, c.add(n.scale(half)), n, eye, r, time, 1f);
			if (!lying && down < 0.7f) {
				hole(vc, m, c.subtract(n.scale(half)), n.scale(-1), eye, r, time, 1f);
			}
			float flash = (age - TuskTravel.SHOT) / 7f;
			if (flash < 1f) {
				TuskFx.muzzle(vc, m, c.add(n.scale(half)), n, eye, flash, l.act(), false, 1, 0.8f);
			}
			return;
		}
		if (age < there) {
			float x = (age - TuskTravel.IN) / l.travel();
			TuskTravel.Way path = path(p, l);
			Vec3 c = path.along(x), n = path.normal(x); // flat on whatever it is sliding over
			List<Vec3> tail = new ArrayList<>();
			double len = Math.max(0.1, path.length()), gap = 0.16 * Mth.clamp(len / l.travel(), 1.0, 1.5);
			for (int i = 0; i <= 12; i++) {
				double b = x - i * gap / len;
				Vec3 q = path.along(b).add(path.normal(b).scale(0.03));
				if (i > 1 && q.distanceToSqr(eye) < 1.0) {
					break; // not across his own eyes
				}
				tail.add(q);
			}
			TuskFx.ribbon(vc, m, tail, eye, 0.3f, 0f, TuskFx.GOLD, PINK, 0.4f, 0f);
			TuskFx.ribbon(vc, m, tail, eye, 0.07f, 0f, TuskFx.HOT, TuskFx.GOLD, 0.8f, 0f);
			hole(vc, m, c.add(n.scale(0.03)), n, eye, 0.55f, time, 1f);
			return;
		}
		float x = (age - there) / TuskTravel.OUT;
		hole(vc, m, l.to().add(side(l.side()).scale(0.03)), side(l.side()), eye, 0.6f * (1f - smooth((x - 0.55f) / 0.45f)), time, 1f);
	}

	/** Shift held with the move ready: a small mark where he would come out. */
	private static void aim(VertexConsumer vc, Matrix4f m, Player p, TuskLook l, Vec3 eye, float time) {
		if (l.act() < 3 || !l.out() || !p.isShiftKeyDown() || Tusk.rooted(p) || Minecraft.getInstance().screen != null) {
			return;
		}
		StandState s = Stands.peek(p);
		if (s == null || !StandType.TUSK.id().equals(s.standId) || s.stamina < TuskMoves.TRAVEL_COST || s.abilityReadyAt.getOrDefault(StandMove.WORMHOLE_TRAVEL, 0L) > p.level().getGameTime()) {
			return;
		}
		TuskTravel.Spot to = TuskTravel.spot(p, TuskMoves.TRAVEL_RANGE[Math.min(4, l.act())]);
		if (to != null) {
			marker(vc, m, to.hole(), side(to.side()), eye, time, 0.55f);
		}
	}

	private static void marker(VertexConsumer vc, Matrix4f m, Vec3 at, Vec3 n, Vec3 eye, float time, float a) {
		double far = at.distanceTo(eye);
		float s = Mth.clamp((float) far / 14f, 1f, 4f);
		Vec3 c = at.add(n.scale(0.03 + far * 0.0015));
		TuskFx.ring(vc, m, c, n, 0.5f * s, 0.08f * s, TuskFx.GOLD, a);
		TuskFx.ring(vc, m, c, n, (0.28f + 0.04f * Mth.sin(time * 0.3f)) * s, 0.04f * s, TuskFx.HOT, a);
		TuskFx.swirl(vc, m, c, n.scale(0.02), eye, 2, 0.3f * s, time * 0.2f, TuskFx.GOLD, a * 0.6f);
		// a short spike out of the surface: which side of it the mark is on
		TuskFx.ribbon(vc, m, List.of(c, c.add(n.scale(0.7 * s))), eye, 0.05f * s, 0f, TuskFx.HOT, TuskFx.GOLD, a, 0f);
	}

	// ================================================================ his own view

	/** The view pulls back, follows the hole, and comes home as he gets out: {x, y, z, yaw, pitch}, or null. */
	public static double[] camera(Player p, float partial) {
		float age = Tusk.travelAge(p, partial);
		if (age < 0f) {
			focus = null;
			return null;
		}
		TuskLook l = Tusk.look(p);
		int there = TuskTravel.IN + l.travel();
		Vec3 eye = p.getEyePosition(partial), want, n = UP;
		boolean first = Minecraft.getInstance().options.getCameraType().isFirstPerson();
		float home = smooth((age - there - 2f) / (TuskTravel.OUT - 3f)), out = first ? smooth(age / 5f) * (1f - home) : 1f;
		if (age < TuskTravel.IN) {
			want = eye.lerp(l.from().add(0, 0.5, 0), smooth((age - 12f) / (TuskTravel.IN - 12f)));
		} else if (age < there) {
			float x = (age - TuskTravel.IN) / l.travel();
			TuskTravel.Way way = path(p, l);
			n = way.normal(x);
			want = way.along(x).add(n.scale(0.6));
		} else {
			n = side(l.side());
			want = l.to().add(n.scale(0.6));
		}
		// steps, corners and walls are sudden for the hole, not for the eye
		float dt = Mth.clamp(age - focusAt, 0f, 3f);
		focusAt = age;
		if (focus == null || focus.distanceToSqr(want) > 144) {
			focus = want;
			facing = n;
		} else {
			focus = focus.lerp(want, age < TuskTravel.IN ? 1.0 : 1.0 - Math.exp(-dt * 0.9));
			facing = facing.lerp(n, 1.0 - Math.exp(-dt * 0.35));
			HitResult cut = see(p, want, focus); // it never drags through the corner of a block
			if (cut.getType() != HitResult.Type.MISS) {
				focus = cut.getLocation().lerp(want, 0.15);
			}
		}
		Vec3 f = age >= there && arrived(p, l, partial) ? focus.lerp(eye, home) : focus;
		Vec3 look = p.getViewVector(partial), over = over(look, facing);
		look = look.lerp(over, out);
		look = look.lengthSqr() < 1.0e-4 ? over : look.normalize();
		Vec3 back = look.scale(-3.6 * out);
		HitResult hit = see(p, f, f.add(back));
		Vec3 cam = hit.getType() == HitResult.Type.MISS ? f.add(back) : hit.getLocation().lerp(f, 0.1);
		pov = first && out < 0.2f;
		double flat = Math.sqrt(look.x * look.x + look.z * look.z);
		float yaw = flat < 0.02 ? p.getViewYRot(partial) : (float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90f;
		return new double[] { cam.x, cam.y, cam.z, yaw, (float) -(Mth.atan2(look.y, flat) * Mth.RAD_TO_DEG) };
	}

	private static HitResult see(Player p, Vec3 from, Vec3 to) {
		return p.level().clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
	}

	/** His look, turned so that it falls on a surface facing {@code n} from outside: down on a floor, up at a ceiling, never from inside the wall. */
	private static Vec3 over(Vec3 look, Vec3 n) {
		if (n.lengthSqr() < 0.01) {
			return look;
		}
		n = n.normalize();
		double into = Mth.clamp(-look.dot(n), 0.38, 0.87);
		Vec3 flat = look.add(n.scale(-look.dot(n)));
		flat = flat.lengthSqr() < 1.0e-3 ? Vec3.ZERO : flat.normalize().scale(Math.sqrt(1 - into * into));
		return flat.subtract(n.scale(into)).normalize();
	}
}
