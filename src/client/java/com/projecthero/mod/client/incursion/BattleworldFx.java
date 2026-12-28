package com.projecthero.mod.client.incursion;

import static com.projecthero.mod.client.incursion.GateScene.k;
import static com.projecthero.mod.client.incursion.GateScene.keys;
import static com.projecthero.mod.client.incursion.GateScene.on;
import static com.projecthero.mod.client.incursion.Hex.clamp;
import static com.projecthero.mod.client.incursion.Hex.hash;
import static com.projecthero.mod.client.incursion.Hex.inOut;
import static com.projecthero.mod.client.incursion.Hex.n1;
import static com.projecthero.mod.client.incursion.Hex.out;
import static com.projecthero.mod.client.incursion.Hex.smooth;
import static com.projecthero.mod.client.incursion.ScenePose.v;
import static com.projecthero.mod.incursion.battleworld.BattleworldScenes.*;

import java.util.List;

import org.joml.Vector3f;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.cinematic.CinematicClient.Playing;
import com.projecthero.mod.client.cinematic.CinematicFx;
import com.projecthero.mod.incursion.battleworld.ClosedWorld;
import com.projecthero.mod.incursion.battleworld.GodArena;
import com.projecthero.mod.incursion.battleworld.Lands;
import com.projecthero.mod.incursion.entity.IncursionDoomEntity;
import com.projecthero.mod.incursion.latveria.LatveriaScenes.Cut;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: Battleworld's scenes as the user approved them in the previews 15 (The crash), 16 (Battleworld), 18 (The castle door) and 17 (The world
 * returns), in the previews' own seconds; and the sky over Battleworld: the two broken Earths and the light that stands on Doom's castle.
 */
public final class BattleworldFx implements CinematicFx {
	static final ResourceLocation GOD_SKIN = ProjectHeroMod.id("textures/entity/incursion/god_emperor.png"), GOD_CAPE = ProjectHeroMod.id("textures/entity/incursion/god_emperor_cape.png");
	private static final Vec3 UP = new Vec3(0, 1, 0), SOUTH = new Vec3(0, 0, 1);
	private static final Vector3f SUN = new Vector3f(-.75f, .28f, .6f).normalize();
	/** The colours of the sources in the door, from left to right, and of the four lands' own. */
	static final Hex.Ink TEAL = new Hex.Ink(new float[] { .1f, .75f, 1 }, new float[] { .6f, 1, 1.2f }), FIRE = new Hex.Ink(new float[] { 1, .2f, .06f }, new float[] { 1.2f, .5f, .3f }), BONE = new Hex.Ink(new float[] { .3f, 1, .75f }, new float[] { .7f, 1.2f, 1 });
	private static final Hex.Ink[] SOURCE = { TEAL, FIRE, Hex.VIOLET };
	private static final float SPACE_UP = 3000, SPACE_SCALE = .3f, R0 = 62;
	/** The tower of the castle the light stands on. */
	private static final Vec3 SPIRE = new Vec3(.5, 200, -64);

	private final Hex hex = new Hex();
	private SceneFigure doom;
	private int owner = -1;
	/** Blocks that come home, for the last scene: where, what, how far off they begin. */
	private record Piece(Vec3 at, BlockState state, float r, Vec3 from) {
	}

	private List<Piece> pieces;

	private static boolean there;
	private static int hold;
	private static Object held;

	/** From one of the scenes to the next nothing else is seen, not even for a moment. */
	static void between(GuiGraphics g) {
		if (hold > 0 && CinematicClient.mine() == null) {
			g.fill(net.minecraft.client.renderer.RenderType.guiOverlay(), 0, 0, g.guiWidth(), g.guiHeight(), held == DOOR || held == RETURN ? 0xFFFFFFFF : 0xFF000000);
		}
	}

	/** Every tick: between the worlds it stays dark instead of showing "Loading terrain". */
	static void remember(Minecraft mc) {
		Playing s = CinematicClient.mine();
		if (s != null) {
			hold = s.script instanceof Cut c && (c == DOOR || c == RETURN || c == FALLS || c == CRASH || c == WAKE || land(s) >= 0) && s.time(0) >= c.length - 3 ? 30 : 0;
			held = s.script;
		} else if (hold > 0) {
			hold--;
		}
		if (mc.level == null) {
			there = false;
		} else if (!(mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen)) {
			there = com.projecthero.mod.incursion.battleworld.ClosedWorld.open(mc.level.dimension());
		}
	}

	public static int loadingCover() {
		Minecraft mc = Minecraft.getInstance();
		return there || mc.level != null && com.projecthero.mod.incursion.battleworld.ClosedWorld.open(mc.level.dimension()) ? 0xFF000000 : 0;
	}

	private static float at(Playing s, float tick) {
		return s.script instanceof Cut c ? c.at(tick) : 0;
	}

	private static boolean waits(Playing s, float tick) {
		return s.script instanceof Cut c && tick < c.lead;
	}

	@Override
	public boolean vacuum(Playing s, float tick) {
		return space(s, at(s, tick));
	}

	private static boolean space(Playing s, float t) {
		return s.script == CRASH && t >= 5.4f;
	}

	private static int land(Playing s) {
		for (int i = 0; i < 4; i++) {
			if (s.script == LANDS[i]) {
				return i;
			}
		}
		return -1;
	}

	/** x to the player's right, z behind them. */
	private static Vec3 turn(Playing s, double x, double y, double z) {
		Vec3 f = Vec3.directionFromRotation(0, s.yaw);
		return new Vec3(-f.z * x - f.x * z, y, f.x * x - f.z * z);
	}

	/** The middle of the ground they stood on, high over everything. */
	private static Vec3 out(Playing s) {
		return new Vec3(s.anchor.x, SPACE_UP, s.anchor.z);
	}

	private static Vec3 shake(float t, float[]... hits) {
		double x = 0, y = 0, z = 0;
		for (float[] h : hits) {
			float u = (t - h[0]) / h[2];
			if (u >= 0 && u < 1) {
				float a = h[1] * .28f * (1 - u) * (1 - u);
				x += a * n1(t * 23, 1);
				y += a * n1(t * 25, 2);
				z += a * n1(t * 21, 3);
			}
		}
		return new Vec3(x, y, z);
	}

	private static float[] h(float when, float how, float long_) {
		return new float[] { when, how, long_ };
	}

	// ================================================================ the camera

	private static double[] aim(Vec3 eye, Vec3 way, double fov) {
		Vec3 at = eye.add(way.normalize().scale(.4));
		return new double[] { eye.x, eye.y, eye.z, at.x, at.y, at.z, fov };
	}

	private static double[] see(Vec3 o, double[] q, Vec3 jolt) {
		Vec3 eye = o.add(q[1], q[2], q[3]).add(jolt);
		return aim(eye, o.add(q[4], q[5], q[6]).add(jolt.scale(.6)).subtract(eye), q[7]);
	}

	/** In front of a wall between the player's head and {@code eye}. */
	private static Vec3 clip(Playing s, Vec3 eye) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) {
			return eye;
		}
		Vec3 head = s.anchor.add(0, 1.6, 0);
		HitResult hit = mc.level.clip(new ClipContext(head, eye, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
		double d = head.distanceTo(eye);
		return hit.getType() == HitResult.Type.MISS ? eye : head.lerp(eye, Math.max(.6, hit.getLocation().distanceTo(head) - .3) / d);
	}

	private static double[] near(Playing s, double[] q, Vec3 jolt) {
		Vec3 eye = clip(s, s.anchor.add(turn(s, q[1], q[2], q[3])).add(jolt));
		return aim(eye, s.anchor.add(turn(s, q[4], q[5], q[6])).subtract(eye), q[7]);
	}

	@Override
	public double[] view(Playing s, float tick) {
		float t = at(s, tick);
		if (s.script == CRASH) {
			Vec3 q = shake(t, h(0, .1f, 3), h(3.2f, .35f, 2.4f), h(HIT, .9f, 3.5f));
			if (t < 3.2f) {
				return near(s, keys(t, "s", k(0, 2.2, 1.0, 6.2, 0, 3.4, -5, 62), k(3.2, 1.6, 1.1, 4.8, -.3, 6.4, -9, 66)), q);
			}
			if (t < 5.4f) {
				return near(s, keys(t - 3.2f, "s", k(0, 1.4, .55, -3.1, .1, 1.6, 1, 52), k(2.2, 1.2, .5, -3.7, 0, 2, 1, 60)), q);
			}
			if (t < 11.6f) {
				double[] c = keys(t - 5.4f, "s", k(0, -30, 50, 215, 0, 0, 0, 54), k(2, 0, 34, 200, 0, 0, 0, 54), k(4.4, 26, 30, 188, 0, 0, 0, 53), k(6.2, 30, 34, 250, 0, 0, 0, 52));
				for (int i = 1; i < 7; i++) {
					c = c.clone();
					c[i] *= SPACE_SCALE;
				}
				return see(out(s), c, q);
			}
			return see(out(s), keys(t - 11.6f, "s", k(0, 0, 1.75, 6.2, 0, 1.75, 0, 40), k(3.4, 0, 1.8, 4.2, 0, 1.75, 0, 34)), Vec3.ZERO);
		}
		if (s.script == WAKE) {
			float up = smooth(2.1f, 3.5f, t), br = Mth.sin(t * 2.6f) * .012f;
			Vec3 eye = s.anchor.add(0, Mth.lerp(up, .28f, 1.62f) + br, Mth.lerp(up, .6f, -.9f));
			double yaw = keys(t, "s", k(0, .55), k(1.6, .4), k(2.4, .1), k(3.4, 0))[1], pitch = keys(t, "s", k(0, .04), k(1.6, .06), k(2.3, -.55), k(3.2, .02), k(4.2, .07))[1];
			return aim(eye, new Vec3(-Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), -Math.cos(yaw) * Math.cos(pitch)), 70);
		}
		int l = land(s);
		if (l >= 0) {
			float u = (t - ((Cut) s.script).from) / 1.4f;
			double high = l == Lands.CITY || l == Lands.COLONY ? 15 : 12;
			Vec3 eye = s.anchor.add(9 - 6 * u, high - 3 * u, -3 - 12 * u);
			return aim(eye, s.anchor.add(-3, high + 9, -110).subtract(eye), l == Lands.COLONY ? 64 : 60);
		}
		if (s.script == SIGHT) {
			return see(s.anchor, keys(t - 9.8f, "s", k(0, 4.5, 2.2, 11, 0, 16, -76, 60), k(2.2, 7, 9, 22, 0, 26, -96, 64)), Vec3.ZERO);
		}
		if (s.script == FALLS) {
			return see(s.anchor, keys(t - 5.4f, "s", k(0, 6, 8, 18, 0, 16, -96, 60), k(3.2, 10, 30, 32, 0, 34, -116, 64)), shake(t, h(5.4f, .35f, 3), h(6.9f, .8f, .7f)));
		}
		if (s.script == DOOR) {
			Vec3 o = door(s), q = shake(t, h(SOCKETS[0], .3f, .4f), h(SOCKETS[1], .35f, .4f), h(SOCKETS[2], .45f, .5f), h(5.6f, .25f, 1), h(BREAK, 1.6f, .9f));
			double[] c = t < 2.9f ? keys(t, "s", k(0, 2.4, .7, 25, 0, 9, 2, 66), k(2.9, 1.6, 1, 22.6, 0, 11, 2, 62)) : t < 5.5f ? keys(t - 2.9f, "s", k(0, -7, 7, 20, 0, 12, 1, 62), k(2.6, -3, 12, 19, 0, 16, 1, 60))
					: keys(t - 5.5f, "s", k(0, 1.2, 1.3, 27, 0, 13, 2, 64), k(2.2, .8, 1.5, 29, 0, 12, 2, 64));
			return see(o, c, q);
		}
		if (s.script == GOD) {
			Vec3 o = s.focus.add(GodArena.SEAT);
			return t < 10 ? see(o, keys(t - 7.7f, "s", k(0, 4, -6.8, 24.6, 0, 3, -2.4, 56), k(2.3, 1.8, 1.4, 8.6, 0, 2, -.4, 38)), Vec3.ZERO)
					: see(o, keys(t - 10, "s", k(0, -1.8, .4, 8.8, 0, 2.5, .1, 50), k(2, -2.6, -.8, 10.6, 0, 5.2, 1.1, 54)), shake(t, h(10.3f, .5f, 1)));
		}
		if (s.script == RETURN) {
			Vec3 o = beatenAt(s), q = shake(t, h(.5f, .7f, .5f), h(2.9f, .25f, 1.8f), h(BLOW, 1.2f, .8f));
			return t < 2.4f ? see(o, keys(t, "s", k(0, 4.3, .9, 7.9, -.1, 2.6, 0, 54), k(.8, 4, 1, 7.6, -.1, 1.8, 0, 52), k(2.4, 3.1, 1.2, 6.9, -.1, 1.6, 0, 48)), q)
					: see(o, keys(t - 2.4f, "s", k(0, -.9, 1.2, 5.1, 0, 1.6, 0, 44), k(2.1, -.75, 1.4, 5.9, 0, 2.1, 0, 40), k(3, -.6, 1.7, 6.7, 0, 2.6, 0, 60)), q);
		}
		// home
		return t < 11.3f ? near(s, keys(t - 8.6f, "s", k(0, 1.8, 1.9, 5.6, -.6, 2.4, -9, 60), k(2.7, 1.4, 2.1, 4.6, -.6, 2.6, -9, 56)), Vec3.ZERO)
				: near(s, keys(t - 11.3f, "s", k(0, 1.7, 1.1, -3.2, 0, 1.6, .2, 50), k(3.7, 2.6, 1.8, -4.6, -.2, 2.2, .2, 54)), Vec3.ZERO);
	}

	@Override
	public float roll(Playing s, float tick) {
		return s.script == WAKE ? (float) keys(at(s, tick), "s", k(0, 1.25), k(1.7, 1.1), k(2.5, .2), k(3.3, 0))[1] : 0;
	}

	@Override
	public boolean hides(Playing s, Entity e, float tick) {
		if ((s.script == GOD || s.script == RETURN) && e instanceof IncursionDoomEntity) {
			return true;
		}
		return e.getId() == s.owner && (s.script == WAKE || land(s) >= 0 || s.script == GOD || space(s, at(s, tick)));
	}

	// ================================================================ light

	@Override
	public float[] sky(Playing s, float tick) {
		float t = at(s, tick);
		if (space(s, t)) {
			return new float[] { .004f, .006f, .013f, 1 };
		}
		if (s.script == CRASH) {
			float r = smooth(0, 5, t);
			return new float[] { Mth.lerp(r, .3f, .5f), Mth.lerp(r, .2f, .2f), Mth.lerp(r, .22f, .14f), .92f };
		}
		return s.script == GOD || s.script == RETURN ? new float[] { .1f, .05f, .19f, 1 } : null;
	}

	@Override
	public float dim(Playing s, float tick) {
		float t = at(s, tick);
		return s.script == CRASH && t < 5.4f ? .35f : s.script == DOOR ? .3f * (1 - smooth(BREAK, BREAK + .6f, t)) : 0;
	}

	// ================================================================ the people

	private static final ScenePose STAND = ScenePose.REST.arms(v(.14, -1, .06), v(-.14, -1, .06)).legs(v(.09, -1, .03), v(-.09, -1, -.04)),
			GUARD = ScenePose.REST.arms(v(.2, -.45, .75), v(-.1, -.3, .85)).legs(v(.16, -1, -.3), v(-.12, -1, .3)).body(-.25, .08, 0),
			SHIELD = ScenePose.REST.arms(v(-.35, .25, .9), v(.2, .1, .9)).legs(v(.14, -1, -.45), v(-.12, -1, .35)).body(0, .12, 0).head(-.15, 0, 0),
			COVER = ScenePose.REST.arms(v(-.3, .75, .8), v(.25, .6, .85)).legs(v(.2, -1, -.3), v(-.2, -1, .25)).body(0, -.06, 0).head(.35, 0, 0),
			BRACE = GUARD.arms(v(.5, -.6, .4), v(-.5, -.5, .4)).body(-.25, -.05, 0).head(.5, .1, 0),
			LIFT = ScenePose.REST.arms(v(.12, .75, .7), v(-.25, -1, .1)).legs(v(.12, -1, .1), v(-.12, -1, -.12)).head(.35, 0, 0),
			PUNCH = ScenePose.REST.arms(v(.05, .15, 1), v(-.45, -.6, -.4)).legs(v(.16, -1, -.5), v(-.12, -.9, .5)).body(.5, .2, 0),
			SITS = ScenePose.REST.arms(v(.42, -.85, .42), v(-.42, -.85, .42)).legs(v(.5, .02, .86), v(-.5, .02, .86)).body(0, -.1, 0).head(-.12, 0, 0),
			RISES = ScenePose.REST.arms(v(.85, -.25, .3), v(-.85, -.25, .3)).legs(v(.1, -1, .06), v(-.1, -.95, -.2)).head(-.12, 0, 0),
			ONE = GUARD.head(.2, 0, 0).body(0, -.1, 0), HURT = ScenePose.REST.arms(v(.7, .1, .5), v(-.7, .2, .5)).legs(v(.2, -.9, .3), v(-.2, -.9, .3)).body(0, -.3, 0).head(.35, 0, 0),
			BEATEN = ScenePose.REST.arms(v(.5, -1, .3), v(-.35, -.9, .6)).legs(v(.14, -.1, -1), v(-.14, -.1, -1)).body(0, .36, 0).head(-.4, 0, 0),
			BURSTS = BEATEN.arms(v(.8, -.2, -.1), v(-.8, -.2, -.1)).body(0, -.25, 0).head(.55, 0, 0),
			DOOM = ScenePose.REST.arms(v(.34, -1, .2), v(-.34, -1, .16)).legs(v(.1, -1, .05), v(-.1, -1, -.05)).body(0, -.02, 0);

	@Override
	public void pose(PlayerModel<?> m, Playing s, float tick) {
		float t = at(s, tick);
		int i = (int) s.extra;
		ScenePose p = STAND;
		if (s.script == CRASH) {
			p = t < 3.2f ? ScenePose.mix(STAND.head(.5, 0, 0), BRACE, smooth(.8f, 1.8f, t)) : ScenePose.mix(BRACE, COVER, smooth(3.7f + i * .15f, 4.3f + i * .15f, t));
		} else if (s.script == SIGHT || s.script == FALLS) {
			p = STAND.head(.18, i % 3 == 1 ? -.2 : i % 3 == 2 ? .2 : 0, 0);
		} else if (s.script == DOOR) {
			float up = smooth(.5f + i * .15f, 1.5f + i * .15f, t), sent = i < 3 ? smooth(SOCKETS[i], SOCKETS[i] + .1f, t) : 1;
			p = ScenePose.mix(ScenePose.mix(STAND.head(.4, 0, 0), LIFT, up * (1 - sent)), SHIELD, Math.max(t > BREAK ? smooth(BREAK, BREAK + .15f, t) : 0, smooth(5.8f, 6.2f, t) * .8f));
		} else if (s.script == RETURN) {
			p = ScenePose.mix(ScenePose.mix(GUARD, PUNCH, smooth(.25f, .42f, t) * (1 - smooth(.9f, 1.4f, t))), SHIELD, smooth(4.1f, 4.5f, t));
		} else if (s.script == HOME) {
			p = t < 11.3f ? STAND.head(.2, 0, 0) : STAND.head(-.1 + .4 * smooth(11.9f, 12.6f, t), .3 * (1 - smooth(11.9f, 12.6f, t)), 0);
		}
		p.apply(m, false);
	}

	private static Vec3 beatenAt(Playing s) {
		return s.focus.add(.5, 0, -6.5);
	}

	/** The door's threshold, middle. */
	private static Vec3 door(Playing s) {
		return s.focus.add(.5, 122, Lands.DOOR_Z - .5);
	}

	private static boolean doomThere(Playing s, float t) {
		return s.script == CRASH && t > 11.6f || s.script == GOD || s.script == RETURN && t < BLOW + .25f;
	}

	private static float risen(float t) {
		return smooth(RISE, RISE + 1.1f, t);
	}

	private static Vec3 doomAt(Playing s, float t) {
		if (s.script == CRASH) {
			return out(s);
		}
		if (s.script == GOD) {
			return s.focus.add(GodArena.SEAT).add(0, Mth.lerp(risen(t), -1.1, 2), Mth.lerp(risen(t), .25, 1.4));
		}
		return beatenAt(s).add(0, .35 * smooth(3.6f, BLOW, t), 0);
	}

	private static float talks(float t, float a, float b) {
		return .025f * inOut(t, a, a + .1f, b - .2f, b) * Mth.sin(t * 5.2f) * Mth.sin(t * 1.4f);
	}

	private static ScenePose doomPose(Playing s, float t) {
		if (s.script == CRASH) {
			return DOOM.head(Mth.lerp(smooth(12, 13, t), -.35f, -.02f) + talks(t, 12.6f, 14.7f), 0, 0);
		}
		if (s.script == GOD) {
			ScenePose p = ScenePose.mix(SITS, RISES, risen(t));
			return p.head(p.head()[0] + talks(t, 8.4f, 11.5f), 0, 0);
		}
		return GateScene.steps(t, "oosss", new float[] { 0, .45f, 1.3f, 2.7f, 3.7f }, new ScenePose[] { ONE, HURT, BEATEN, BEATEN, BURSTS });
	}

	// ================================================================ every tick

	@Override
	public void tick(Playing s, int tick) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || !CinematicClient.draws(s)) {
			return;
		}
		if (s.script == HOME && pieces == null) {
			gather(mc, s);
		}
		if (waits(s, tick)) {
			return;
		}
		float t = at(s, tick), b = at(s, tick - 1);
		if (owner != s.owner) {
			doom = null;
			owner = s.owner;
		}
		if (doomThere(s, t)) {
			Vec3 at = doomAt(s, t);
			if (doom == null) {
				boolean god = s.script != CRASH;
				doom = new SceneFigure(mc.level, god ? GOD_SKIN : GateScene.DOOM, god ? GOD_CAPE : GateScene.DOOM_CAPE, false, god ? 1.9f : 1.2f, at);
			}
			doom.tick(at, 0);
		}
		Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
		if (s.script == CRASH) {
			on(b, t, .1f, mc, eye, SoundEvents.WARDEN_AMBIENT, 1.4f, .5f);
			for (float f : new float[] { .1f, 1.1f, 2.1f }) {
				on(b, t, f, mc, eye, SoundEvents.BELL_BLOCK, 1.3f, .5f);
			}
			on(b, t, 2.4f, mc, eye, SoundEvents.LIGHTNING_BOLT_THUNDER, 1, .5f);
			on(b, t, 3.3f, mc, eye, SoundEvents.ELYTRA_FLYING, .8f, .6f);
			on(b, t, 4.4f, mc, eye, SoundEvents.WARDEN_SONIC_CHARGE, 1.5f, .5f);
			on(b, t, HIT, mc, eye, SoundEvents.GENERIC_EXPLODE.value(), 1.6f, .5f);
			on(b, t, HIT + .3f, mc, eye, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4f, .5f);
			on(b, t, HIT + 1.3f, mc, eye, SoundEvents.DRAGON_FIREBALL_EXPLODE, 1.4f, .5f);
			on(b, t, 9.7f, mc, eye, SoundEvents.END_PORTAL_SPAWN, 1, .5f);
			on(b, t, 12.4f, mc, eye, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 1, .5f);
			on(b, t, 13, mc, eye, SoundEvents.FIRECHARGE_USE, 1, .5f);
		} else if (s.script == WAKE) {
			on(b, t, .3f, mc, eye, SoundEvents.WARDEN_HEARTBEAT, 1.5f, .8f);
			on(b, t, 1.3f, mc, eye, SoundEvents.WARDEN_HEARTBEAT, 1.5f, .8f);
			on(b, t, 2.3f, mc, eye, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1, .8f);
			on(b, t, 2.6f, mc, eye, SoundEvents.AMBIENT_CAVE.value(), 1, .7f);
		} else if (land(s) >= 0) {
			on(b, t, ((Cut) s.script).from + .06f, mc, eye, SoundEvents.ELYTRA_FLYING, .3f, .8f);
		} else if (s.script == SIGHT) {
			on(b, t, 10, mc, eye, SoundEvents.BELL_BLOCK, 1.3f, .5f);
			on(b, t, 10, mc, eye, SoundEvents.WITHER_SPAWN, .3f, .6f);
		} else if (s.script == DOOR) {
			for (int i = 0; i < 3; i++) {
				on(b, t, SOCKETS[i] - .55f, mc, eye, SoundEvents.TRIDENT_THROW.value(), 1, .7f);
				on(b, t, SOCKETS[i], mc, eye, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.4f, .7f + .15f * i);
				on(b, t, SOCKETS[i], mc, eye, SoundEvents.ANVIL_LAND, .5f, .6f);
			}
			on(b, t, 5.1f, mc, eye, SoundEvents.WARDEN_SONIC_CHARGE, 1.4f, .6f);
			on(b, t, BREAK, mc, eye, SoundEvents.GENERIC_EXPLODE.value(), 1.6f, .6f);
			on(b, t, BREAK, mc, eye, SoundEvents.IRON_GOLEM_DEATH, 1.2f, .5f);
		} else if (s.script == GOD) {
			on(b, t, 7.8f, mc, eye, SoundEvents.BEACON_AMBIENT, 1.4f, .5f);
			on(b, t, RISE, mc, eye, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.2f, .5f);
			on(b, t, RISE + .3f, mc, eye, SoundEvents.WITHER_SPAWN, .6f, 1.2f);
			on(b, t, RISE + .3f, mc, eye, SoundEvents.BEACON_POWER_SELECT, 1.4f, .6f);
		} else if (s.script == RETURN) {
			on(b, t, .45f, mc, eye, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.5f, .8f);
			on(b, t, 1.3f, mc, eye, SoundEvents.IRON_GOLEM_DAMAGE, 1.3f, .5f);
			on(b, t, 2.8f, mc, eye, SoundEvents.BEACON_ACTIVATE, 1.4f, 1.3f);
			on(b, t, 3.6f, mc, eye, SoundEvents.WARDEN_SONIC_CHARGE, 1.4f, 1);
			on(b, t, BLOW, mc, eye, SoundEvents.GENERIC_EXPLODE.value(), 1.6f, .9f);
			on(b, t, BLOW, mc, eye, SoundEvents.TOTEM_USE, 1, .7f);
		} else if (s.script == FALLS) {
			on(b, t, 5.5f, mc, eye, SoundEvents.END_PORTAL_SPAWN, .8f, .8f);
			on(b, t, 6.9f, mc, eye, SoundEvents.GENERIC_EXPLODE.value(), 1.2f, .5f);
			on(b, t, 7.6f, mc, eye, SoundEvents.DEEPSLATE_BREAK, 1.4f, .5f);
		} else if (s.script == HOME) {
			for (float f = 8.9f; f < 11; f += .24f) {
				on(b, t, f, mc, eye, SoundEvents.WOOD_PLACE, .7f, .8f + .4f * hash((int) (f * 10), 1, 1));
			}
			on(b, t, 12.2f, mc, eye, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, .8f, 1);
		}
	}

	/** Real blocks in front of the player, which will come flying home onto their own places. */
	private void gather(Minecraft mc, Playing s) {
		pieces = new java.util.ArrayList<>();
		BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
		for (int i = 0; i < 900 && pieces.size() < 340; i++) {
			Vec3 g = s.anchor.add(turn(s, (hash(i, 1, 9) - .5) * 26, 0, -3 - 19 * hash(i, 2, 9)));
			int top = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(g.x), Mth.floor(g.z)) - 1, y = Math.max(top - (int) (hash(i, 3, 9) * 5), Mth.floor(s.anchor.y) - 2);
			q.set(Mth.floor(g.x), Math.min(top, y), Mth.floor(g.z));
			BlockState b = mc.level.getBlockState(q);
			if (b.isAir() || b.getRenderShape() != RenderShape.MODEL || !b.getFluidState().isEmpty()) {
				continue;
			}
			pieces.add(new Piece(Vec3.atLowerCornerOf(q), b, hash(i, 4, 9), new Vec3((hash(i, 5, 9) - .5) * 26, 12 + 20 * hash(i, 6, 9), (hash(i, 7, 9) - .5) * 26)));
		}
	}

	@Override
	public void end(Playing s) {
		if (owner == s.owner) {
			doom = null;
			owner = -1;
		}
		if (s.script == HOME) {
			pieces = null;
		}
	}

	// ================================================================ the Earths

	static void earths(java.util.function.Consumer<BufferBuilder> what) {
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
		RenderSystem.disableCull();
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		what.accept(b);
		MeshData d = b.build();
		if (d != null) {
			BufferUploader.drawWithShader(d);
		}
		RenderSystem.enableCull();
	}

	private static boolean fallsBack;

	/** The crash begins with what hung over them all day: it comes down and burns. Drawn before the world. */
	static void overhead(WorldRenderContext ctx, Playing s, float partial) {
		float t = at(s, s.time(partial));
		if (t < 5.4f) {
			fallsBack = !IncursionClient.meets(ctx, Math.max(0, t), partial);
		}
	}

	/** The other Earth fills half the sky and begins to burn (while the ground isn't made yet). */
	private static void looming(Playing s, float t) {
		Minecraft mc = Minecraft.getInstance();
		float far = Math.max(32, mc.gameRenderer.getRenderDistance()), sc = far * .0068f, red = smooth(0, 5, t);
		Vec3 c = turn(s, -74, 385, -440).scale(sc);
		earths(b -> BlockEarth.of(true).draw(b, c.toVector3f(), Mth.lerp(t / 5.4f, 330, 372) * sc, .3f, 1.1f + t * .015f - s.yaw * Mth.DEG_TO_RAD, null, .5f, null,
				(q, r) -> clamp((-q.y * .5f + (float) Vec3.directionFromRotation(0, s.yaw).dot(new Vec3(q)) * -.55f - .45f) * 1.6f + (r - .6f) * .7f) * .8f * red, new float[] { .22f, .09f, .06f }, .4f, 1));
	}

	/** Two worlds, and then none. */
	private static void meeting(Vec3 cam, Vec3 o, float t) {
		float k = t < HIT ? 0 : t - HIT, d = t < HIT ? Mth.lerp((float) Math.pow((t - 5.4f) / 2, 1.5), 104, R0) : R0 - 26 * (1 - (float) Math.exp(-k * .75f)), blow = smooth(9.6f, 11.6f, t), lim = d / R0;
		earths(b -> {
			for (int sg = -1; sg <= 1; sg += 2) {
				int g = sg;
				BlockEarth.Push push = (q, r, to) -> {
					float ax = -g * q.x, over = ax - lim, rad = (float) Math.hypot(q.y, q.z) + .001f;
					if (k > 0) {
						float near = clamp(1 - (lim - ax) / .5f);
						if (r < .3f * near * smooth(0, .5f, k - r)) {
							float u = (k - r * .6f) * (.35f + r * 1.2f);
							if (u > 0) {
								to.set(g * (.25f + .5f * r) * u + (over > 0 ? g * over : 0), q.y / rad * u * (.5f + r), q.z / rad * u * (.6f + r));
								return true;
							}
						}
						if (over > 0) {
							to.set(g * over, q.y / rad * over * .75f, q.z / rad * over * .75f);
						}
						if (blow > 0) {
							float u = blow * blow * (.6f + r * 2.2f);
							to.add(q.x * u + g * .2f * u, q.y * u, q.z * u);
						}
					}
					return true;
				};
				BlockEarth.Heat heat = (q, r) -> k <= 0 ? 0 : clamp(1.25f - (lim + g * q.x) / (.18f + k * .42f) + (r - .5f) * .5f) * smooth(0, .3f, k);
				Vector3f c = o.subtract(cam).add(g * d * SPACE_SCALE, 0, 0).toVector3f();
				BlockEarth.of(g > 0).draw(b, c, R0 * SPACE_SCALE, g > 0 ? -.25f : .3f, (g > 0 ? .5f : 2.1f) + t * .03f, SUN, g > 0 ? 1.1f : 1.5f, push, heat, null, 0, 1);
			}
		});
	}

	private static VertexBuffer wreck;

	/** The two broken Earths over Battleworld: baked once. */
	private static void bake() {
		wreck = new VertexBuffer(VertexBuffer.Usage.STATIC);
		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		for (int sg = 1; sg >= -1; sg -= 2) {
			int g = sg;
			BlockEarth.Push push = (q, r, to) -> {
				float a = (float) (q.x * g + Hex.noise2(q.y * 4 + 5, q.z * 4 + 3) * .5 - .2);
				if (a > .5f) {
					to.set(g * (a * .7f + r * .3f), q.y * .4f * r, q.z * .5f * r);
					return r >= .55f;
				}
				return true;
			};
			BlockEarth.Heat heat = (q, r) -> clamp((float) (q.x * g + Hex.noise2(q.y * 4 + 5, q.z * 4 + 3) * .5 - .32) * 2.6f) * .55f * (.5f + r);
			BlockEarth.of(g < 0).draw(b, g > 0 ? new Vector3f(-31, 40, -78) : new Vector3f(24, 43, -82), g > 0 ? 17 : 14.5f, g > 0 ? .5f : -.4f, g > 0 ? 2.1f : .6f, new Vector3f(-.55f, .38f, .7f).normalize(), .8f, push, heat, new float[] { .06f, .13f, .13f }, .5f, 1);
		}
		MeshData d = b.build();
		wreck.bind();
		if (d != null) {
			wreck.upload(d);
		}
		VertexBuffer.unbind();
	}

	/** Every frame in Battleworld, behind everything: called from {@link IncursionClient}. */
	static void battleSky(WorldRenderContext ctx, Hex h, float fall) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.level.dimension() != ClosedWorld.BATTLEWORLD || ctx.matrixStack() == null) {
			return;
		}
		if (wreck == null) {
			bake();
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false), time = (mc.level.getGameTime() % 72000 + partial) / 20, sc = Math.max(1, mc.gameRenderer.getRenderDistance() * 1.35f / 60);
		RenderSystem.enableDepthTest();
		RenderSystem.disableBlend();
		RenderSystem.disableCull();
		wreck.bind();
		wreck.drawWithShader(new org.joml.Matrix4f(RenderSystem.getModelViewMatrix()).scale(sc), ctx.projectionMatrix(), GameRenderer.getPositionColorShader());
		VertexBuffer.unbind();
		RenderSystem.enableCull();
		// sparks between them
		Camera cam = ctx.camera();
		Vec3 eye = cam.getPosition(), o = new Vec3(Lands.originX(Lands.epoch(eye.x)), 0, 0);
		h.begin(eye, cam.getLeftVector(), cam.getUpVector(), time);
		for (int i = 0; i < 90; i++) {
			float u = (hash(i, 1, 21) + time * .004f) % 1, a = hash(i, 2, 21) * Mth.TWO_PI;
			h.glow(eye.add(new Vec3(-16 + 26 * hash(i, 3, 21) + Mth.cos(a) * 5 * u, 41 + Mth.sin(a) * 13 * hash(i, 4, 21), -80).scale(sc)), sc * (.35f + .4f * hash(i, 5, 21)), Hex.GOLD.hot(), .9f, inOut(u, 0, .2f, .7f, 1));
		}
		// the light on his castle
		Vec3 p = o.add(SPIRE), up = p.add(0, 700, 0);
		double away = eye.subtract(p).horizontalDistance(), reach = mc.gameRenderer.getRenderDistance() * 3;
		if (away > reach) { // farther than this eye can see: bring it nearer, as small as it would look
			Vec3 w = p.subtract(eye);
			double f = reach / away;
			p = eye.add(w.scale(f));
			up = p.add(0, 700 * f, 0);
		}
		float w = (float) (3.2 * Math.min(1, reach / Math.max(1, away))) * (1 + 4 * fall), beat = .9f + .1f * Mth.sin(time * 9);
		Hex.Ink ink = fall > .05f ? Hex.GOLD : Hex.GREEN;
		Vec3[] way = { p, p.lerp(up, .3), up };
		h.ribbon(way, 3, q -> w * 2.6f, ink.mid(), .4f, q -> beat * (1 - .7f * q));
		h.ribbon(way, 3, q -> w, ink.mid(), .9f, q -> beat * (1 - .6f * q));
		h.ribbon(way, 3, q -> w * .35f, ink.hot(), 1.6f, q -> beat * (1 - .5f * q));
		h.glow(p, w * 9, ink.mid(), .5f, 1);
		h.flush(ctx.matrixStack(), mc.renderBuffers().bufferSource());
	}

	/** How far Battleworld has come apart, for its sky. */
	static float falling(Playing s, float partial) {
		return s != null && s.script == FALLS && !waits(s, s.time(partial)) ? smooth(5.4f, 7, at(s, s.time(partial))) : 0;
	}

	// ================================================================ what is solid

	@Override
	public void solid(WorldRenderContext ctx, Playing s, float tick) {
		if (ctx.matrixStack() == null || waits(s, tick) || !CinematicClient.draws(s)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		float t = at(s, tick), partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		PoseStack stack = ctx.matrixStack();
		Vec3 cam = ctx.camera().getPosition();
		if (s.mine() && s.script == CRASH && t < 11.4f) {
			if (t < 5.4f) {
				if (fallsBack) {
					looming(s, t);
				}
			} else {
				meeting(cam, out(s), t);
			}
		}
		MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
		if (doom != null && doomThere(s, t) && (s.script != CRASH || s.mine())) {
			float down = s.script == RETURN ? smooth(.7f, 1.3f, t) : 0, sits = s.script == GOD ? 1 - risen(t) : 0, r = risen(t);
			doom.shins(down > 0 ? v(.1, -.06, -1) : sits > 0 ? v(.1, -1, .05) : null, down > 0 ? v(-.1, -.06, -1) : sits > 0 ? v(-.12, -1, -.08) : null, down > 0 ? down : sits);
			doom.render(stack, buffers, cam, doomAt(s, t), 0, doomPose(s, t), s.script == CRASH ? 1 - .85f * smooth(12.9f, 14.4f, t) : 0, s.script == GOD ? .04f + .5f * r : s.script == CRASH ? .2f : .1f + .6f * smooth(2.7f, BLOW, t), 11, partial);
		}
		if (s.script == CRASH && t < 5.4f) {
			loose(mc, stack, buffers, cam, s, t);
		} else if (s.script == DOOR && t > BREAK) {
			shards(mc, stack, buffers, cam, s, t - BREAK);
		} else if (s.script == FALLS) {
			rising(mc, stack, buffers, cam, s, t - 5.4f);
		} else if (s.script == HOME && pieces != null && t < 11.6f) {
			for (Piece p : pieces) {
				float u = clamp((t - 8.6f - (float) Math.max(0, p.at.y - s.anchor.y) * .085f - p.r * .9f) / .75f), z = 1 - Hex.out(u);
				if (u > 0 && u < 1) {
					block(mc, stack, buffers, cam, p.at.add(p.from.scale(z)), p.state, 1, z * 5 * p.r, z * 4);
				}
			}
		}
		buffers.endBatch();
	}

	private static void block(Minecraft mc, PoseStack stack, MultiBufferSource buffers, Vec3 cam, Vec3 at, BlockState b, float size, float turn, float roll) {
		int light = net.minecraft.client.renderer.LevelRenderer.getLightColor(mc.level, BlockPos.containing(at.add(0, 1.2, 0)));
		stack.pushPose();
		stack.translate(at.x - cam.x + .5, at.y - cam.y + .5, at.z - cam.z + .5);
		stack.mulPose(new org.joml.Quaternionf().rotationYXZ(turn, roll, roll * .6f));
		stack.scale(size, size, size);
		stack.translate(-.5, -.5, -.5);
		mc.getBlockRenderer().renderSingleBlock(b, stack, buffers, LightTexture.pack(LightTexture.block(light), Math.max(6, LightTexture.sky(light))), OverlayTexture.NO_OVERLAY);
		stack.popPose();
	}

	/** The ground lets go. */
	private static void loose(Minecraft mc, PoseStack stack, MultiBufferSource buffers, Vec3 cam, Playing s, float t) {
		for (int i = 0; i < 90; i++) {
			float u = t - hash(i, 1, 81) * 4.6f;
			if (u < 0) {
				continue;
			}
			double x = s.anchor.x + (hash(i, 2, 81) - .5) * 44, z = s.anchor.z + (hash(i, 3, 81) - .5) * 44;
			if (Math.hypot(x - cam.x, z - cam.z) < 3) {
				continue;
			}
			int y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
			BlockState b = mc.level.getBlockState(BlockPos.containing(x, y - 1, z));
			if (Math.abs(y - s.anchor.y) > 14 || b.isAir() || b.getRenderShape() != RenderShape.MODEL) {
				continue;
			}
			block(mc, stack, buffers, cam, new Vec3(x - .5 + n1(u + i, 1) * .5, y + .4 + .5 * u * u * (.6 + hash(i, 4, 81)), z - .5 + n1(u + i, 2) * .5), b, .55f + .45f * hash(i, 5, 81), u * .7f + i, u * .5f);
		}
	}

	/** The door flies apart. (The real one stands behind the light.) */
	private static void shards(Minecraft mc, PoseStack stack, MultiBufferSource buffers, Vec3 cam, Playing s, float u) {
		Vec3 o = door(s);
		BlockState[] kinds = { Blocks.GREEN_CONCRETE.defaultBlockState(), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Blocks.IRON_BLOCK.defaultBlockState(), Blocks.GREEN_CONCRETE.defaultBlockState(), Blocks.GOLD_BLOCK.defaultBlockState() };
		for (int i = 0; i < 420; i++) {
			float x = (hash(i, 1, 5) - .5f) * 22, y = hash(i, 2, 5) * 34, q = hash(i, 3, 5), v2 = u - q * .12f;
			if (v2 < 0) {
				continue;
			}
			float e = (1 - (float) Math.exp(-v2 * .5f)) * 2;
			Vec3 at = o.add(x + (x * .5 + (q - .5) * 8) * e, y + (5 + (y - 12) * .35 + q * 6) * e - 7 * v2 * v2, 1 + (9 + 15 * q) * e);
			if (at.y > o.y - 1) {
				block(mc, stack, buffers, cam, at.add(-.5, 0, -.5), kinds[i % 5], 1, v2 * (4 * q + 1), v2 * 5 * (q - .5f));
			}
		}
	}

	/** Battleworld goes up in pieces. */
	private static void rising(Minecraft mc, PoseStack stack, MultiBufferSource buffers, Vec3 cam, Playing s, float u) {
		for (int i = 0; i < 700; i++) {
			float a = u - hash(i, 1, 8) * 2.2f;
			if (a < 0) {
				continue;
			}
			double x = s.focus.x + (hash(i, 2, 8) - .5) * 300, z = -110 + hash(i, 3, 8) * 270;
			int y0 = mc.level.getHeight(Heightmap.Types.WORLD_SURFACE, Mth.floor(x), Mth.floor(z));
			BlockState b = mc.level.getBlockState(BlockPos.containing(x, y0 - 1, z));
			if (b.isAir() || b.getRenderShape() != RenderShape.MODEL) {
				b = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
				y0 = Math.max(y0, 70);
			}
			float size = .9f + 3.6f * hash(i, 4, 8) * hash(i, 4, 8);
			block(mc, stack, buffers, cam, new Vec3(x, y0 - hash(i, 5, 8) * 20 + 9 * a + 16 * a * a, z), b, size, a * 1.4f + i, a);
		}
	}

	// ================================================================ light and smoke

	@Override
	public void world(WorldRenderContext ctx, Playing s, float tick) {
		if (ctx.matrixStack() == null || waits(s, tick) || !CinematicClient.draws(s)) {
			return;
		}
		float t = at(s, tick);
		Hex g = hex;
		Camera cam = ctx.camera();
		Vec3 eye = cam.getPosition();
		g.begin(eye, cam.getLeftVector(), cam.getUpVector(), t);
		if (s.script == CRASH) {
			if (t < 5.4f) {
				g.flakesUp((i, a, b, z) -> s.anchor.add((a - .5) * 26, b * 8, (z - .5) * 24), 90, 2.6f, .06f, new Vec3(.6, 2.4, -.4), -99, 99, FIRE);
			} else if (s.mine() && t < 11.6f) {
				crash(g, out(s), eye, t);
			} else if (s.mine() && doom != null) {
				float k = smooth(11.8f, 14.6f, t);
				doom.eyes(g, smooth(12.4f, 12.8f, t), Hex.GREEN);
				g.flakesUp((i, a, b, z) -> out(s).add((a - .5) * 7, -.6 + b * 3, 1 + (z - .5) * 6), Math.round(170 * k), 3, .045f, new Vec3(.1, .7, .1), -99, 99, Hex.GREEN);
				g.flame(out(s).add(0, -.4, -1), 1.4f, .7f * k, 1.4f, 60, 7, 20, 3, Hex.GREEN);
			}
		} else if (s.script == DOOR) {
			opening(g, s, t);
		} else if (s.script == GOD) {
			enthroned(g, s, t);
		} else if (s.script == RETURN) {
			beaten(g, s, t);
		} else if (s.script == FALLS) {
			float u = t - 5.4f, k = smooth(0, 3, u);
			for (int i = 0; i < 7; i++) {
				Vec3 a = s.focus.add(i == 0 ? .5 : (hash(i, 1, 4) - .5) * 260, 40, i == 0 ? -20 : (hash(i, 2, 4) - .5) * 220);
				float al = smooth(i * .22f, i * .22f + .4f, u), w = (i == 0 ? 17 : 5 + 5 * hash(i, 3, 4)) * (.6f + 1.2f * k);
				g.ribbon(new Vec3[] { a, a.add(0, 260, 0), a.add(0, 600, 0) }, 3, q -> w * 2.4f, Hex.GOLD.mid(), .35f, q -> al * .8f);
				g.ribbon(new Vec3[] { a, a.add(0, 260, 0), a.add(0, 600, 0) }, 3, q -> w, Hex.GOLD.hot(), .9f, q -> al);
			}
			for (int i = 0; i < 120; i++) {
				float a = u - hash(i, 1, 18) * 2.2f;
				if (a > 0) {
					g.glow(s.focus.add((hash(i, 2, 18) - .5) * 260, 80 + hash(i, 3, 18) * 60 + 14 * a * a, -100 + hash(i, 4, 18) * 260), 1.5f + 3 * hash(i, 5, 18), Hex.GOLD.mid(), .9f, clamp(a));
				}
			}
		} else if (s.script == HOME && pieces != null && t < 11.6f) {
			for (Piece p : pieces) {
				float u = clamp((t - 8.6f - (float) Math.max(0, p.at.y - s.anchor.y) * .085f - p.r * .9f) / .75f), z = 1 - Hex.out(u);
				if (u > 0 && u < 1) {
					g.glow(p.at.add(p.from.scale(z)).add(.5, .5, .5), .9f, Hex.GOLD.mid(), .8f, z + .2f);
				}
			}
		} else if (s.mine()) {
			g.flakesUp((i, a, b, z) -> eye.add((a - .5) * 22, (b - .5) * 12, (z - .5) * 22), 90, 3, .05f, new Vec3(.6, .8, .2), -99, 99, Hex.GREEN);
			if (land(s) == Lands.FROST) {
				for (int i = 0; i < 260; i++) {
					double x = Mth.positiveModulo(hash(i, 1, 88) * 28 + 2.4 * t - eye.x, 28) - 14, y = Mth.positiveModulo(hash(i, 2, 88) * 28 - 1.8 * t - eye.y, 28) - 14, z = Mth.positiveModulo(hash(i, 3, 88) * 28 + .6 * t - eye.z, 28) - 14;
					g.puff(eye.add(x, y, z), .04f + .05f * hash(i, 5, 88), new float[] { .85f, .9f, .95f }, .8f);
				}
			}
		}
		g.flush(ctx.matrixStack(), Minecraft.getInstance().renderBuffers().bufferSource());
	}

	private static void crash(Hex g, Vec3 o, Vec3 eye, float t) {
		for (int i = 0; i < 260; i++) {
			double z = hash(i, 1, 77) * 2 - 1, a = hash(i, 2, 77) * Math.PI * 2, r = Math.sqrt(1 - z * z);
			float b = hash(i, 3, 77);
			g.glow(eye.add(Math.cos(a) * r * 100, z * 100, Math.sin(a) * r * 100), .3f + .3f * b, new float[] { .8f, .88f, 1 }, .3f + 1.2f * b * b, 1);
		}
		float u = t - HIT;
		if (u <= 0) {
			return;
		}
		double d = R0 - 26 * (1 - Math.exp(-u * .75));
		float rr = (float) Math.sqrt(R0 * R0 - d * d) * SPACE_SCALE, sc = SPACE_SCALE;
		for (int i = 0; i < 40; i++) {
			double a = i / 40.0 * Math.PI * 2;
			g.glow(o.add(0, Math.cos(a) * rr, Math.sin(a) * rr), (16 + 10 * hash(i, 1, 3)) * sc, new float[] { 1, .5f, .16f }, .8f, .8f);
		}
		g.glow(o, (60 + 60 * u) * sc, new float[] { 1, .6f, .25f }, .6f, 1);
		g.glow(o, (20 + 40 * u) * sc, new float[] { 1.3f, 1.1f, .8f }, 1.2f, 1);
		for (int i = 0; i < 3; i++) {
			float w = clamp((u - i * .5f) / 2.6f);
			if (w > 0) {
				g.shock(o, new Vec3(1, 0, 0), rr + (30 + 95 * Hex.out(w)) * sc, (6 - i) * sc, new float[] { 1, .5f, .16f }, 1.1f * (1 - w));
			}
		}
		g.sparks(o, u, 200, 26, 3, Hex.GOLD, 3);
		g.sparks(o, u - .6f, 160, 18, 3, FIRE, 4);
	}

	private void source(Hex g, Vec3 p, Hex.Ink ink, float size, float k) {
		g.glow(p, size * 5.5f * k, ink.mid(), .8f, 1);
		g.glow(p, size * 2 * k, ink.hot(), 1.5f, 1);
		g.glow(p, size * 1.1f, new float[] { 1.4f, 1.4f, 1.4f }, 1.5f, 1);
	}

	private void opening(Hex g, Playing s, float t) {
		Vec3 o = door(s);
		int i = (int) s.extra;
		float crack = smooth(5, BREAK, t), op = clamp((t - BREAK) / 1.2f);
		if (s.extra == 0) { // each socket once, whoever stands there
			for (int j = 0; j < 3; j++) {
				Vec3 to = o.add((j - 1) * 6, j == 1 ? 21 : 13, .4), hand = s.anchor.add((j - 1) * 1.4, 2.3, .4);
				float u = clamp((t - SOCKETS[j] + .55f) / .55f), e = u * u * u;
				Hex.Ink ink = SOURCE[j];
				if (t < SOCKETS[j]) {
					Vec3 at = hand.lerp(to, e).add(0, 3.5 * Math.sin(e * Math.PI), 0);
					source(g, at, ink, Mth.lerp(e, .16f, .5f), 1);
					if (u > 0) {
						Vec3[] tail = new Vec3[6];
						for (int q = 0; q < 6; q++) {
							float w = Math.max(0, u - q * .05f), f = w * w * w;
							tail[q] = hand.lerp(to, f).add(0, 3.5 * Math.sin(f * Math.PI), 0);
						}
						g.ribbon(tail, 6, q -> .3f * (1 - q), ink.mid(), .9f, q -> .8f);
					}
				} else if (t < BREAK + .1f) {
					float w = t - SOCKETS[j];
					source(g, to, ink, .62f, 1 + .3f * Mth.sin(t * 9 + j));
					g.shock(to.add(0, 0, .2), SOUTH, .05f + 8 * Hex.out(clamp(w / .6f)), .5f, ink.mid(), 1.2f * (1 - clamp(w / .6f)));
					g.sparks(to, w, 60, 9, .8f, ink, j);
					for (int q = 0; q < 6; q++) {
						double a = q * 1.05 + .3, f = clamp(w * 2.2f);
						g.ribbon(new Vec3[] { to, to.add(Math.cos(a) * 2.5 * f + .3, Math.sin(a) * 2.5 * f + .3, .1), to.add(Math.cos(a) * 5 * f, Math.sin(a) * 5 * f, .1) }, 3, z -> .13f, ink.mid(), 1.1f, z -> 1);
					}
				}
			}
			if (crack > 0 && op < .3f) {
				for (int q = 0; q < 13; q++) {
					Vec3 a = o.add((q % 3 - 1) * 6, q % 3 == 1 ? 21 : 13, .5);
					double an = q * 2.4;
					Vec3 b = new Vec3(Mth.clamp(a.x + Math.cos(an) * 9, o.x - 11, o.x + 11), Mth.clamp(a.y + Math.sin(an) * 9, o.y, o.y + 34), a.z);
					g.bolt(a, a.lerp(b, crack), .09f * crack, 2.2f, Hex.GOLD, 1, q, 9);
				}
			}
			if (crack > 0) {
				float k = crack * crack;
				g.glow(o.add(0, 15, 1), 16 * k + 30 * Math.min(1, op * 3), new float[] { 1, .82f, .5f }, .8f * k, 1);
				if (op > 0) { // the way is open: light fills it
					Vec3 a = o.add(-11, 0, .35), b = o.add(11, 0, .35), c = o.add(11, 34, .35), d = o.add(-11, 34, .35);
					g.paint(a, b, c, d, new float[] { 1, .96f, .86f }, Math.min(1, op * 8), Math.min(1, op * 8), Math.min(1, op * 8), Math.min(1, op * 8));
					for (int q = 0; q < 9; q++) {
						Vec3 f = o.add((q - 4) * 2.3, 4 + q * 7 % 26, 0);
						g.ribbon(new Vec3[] { f, f.add((q - 4) * 2.2, (q * 7 % 26 - 12) * .4, 40) }, 2, z -> 1.6f, Hex.GOLD.hot(), .4f, z -> .6f * smooth(0, .25f, op) * (1 - z));
					}
					g.dust(o.add(0, .5, 3), t - BREAK, 16, 90, 2.4f, .5f, new float[] { .5f, .47f, .4f });
				}
			}
		}
	}

	private void enthroned(Hex g, Playing s, float t) {
		if (doom == null) {
			return;
		}
		float r = risen(t), u = t - RISE - .3f;
		Vec3 seat = s.focus.add(GodArena.SEAT), p = doomAt(s, t);
		doom.eyes(g, smooth(8.3f, 8.6f, t), Hex.GREEN);
		for (int i = 0; i < 3; i++) {
			double a = t * .8 + i * 2.09;
			source(g, seat.add(Math.cos(a) * 4.4, 7.5 + 2 * r + Math.sin(t * 1.3 + i) * .4, -.9 + Math.sin(a) * 2.4), SOURCE[i], .3f, 1);
		}
		if (r > 0) {
			g.glow(p.add(0, 2, -1.4), 7 * r, Hex.GOLD.mid(), .6f, 1);
			g.flame(doom.rightHand(), .22f * r + .01f, .7f * r, 1, 50, 5, 12, 1, Hex.GOLD);
			g.flame(doom.leftHand(), .22f * r + .01f, .7f * r, 1, 50, 5, 12, 2, Hex.GOLD);
			if (u > 0) {
				g.shock(seat.add(0, -1, 1.6), UP, .05f + 24 * Hex.out(clamp(u / 1.1f)), 1, Hex.GOLD.mid(), 1 - clamp(u / 1.1f));
			}
		}
	}

	private void beaten(Hex g, Playing s, float t) {
		Vec3 o = beatenAt(s);
		float u = clamp((t - 2.7f) / (BLOW - 2.7f)), w = t - BLOW;
		if (doom != null && t < BLOW) {
			doom.eyes(g, .4f + .6f * smooth(3, 3.6f, t), Hex.GREEN);
		}
		for (int i = 0; i < 16; i++) {
			float q = smooth(2.8f + i * .09f, 3.2f + i * .09f, t);
			if (q > 0) {
				double an = i * 2.399, el = (hash(i, 1, 5) - .3) * 1.7;
				Vec3 way = new Vec3(Math.cos(an) * Math.cos(el), Math.sin(el), Math.sin(an) * Math.cos(el)), a = o.add(way.x * .4, 1.6 + way.y * .7, way.z * .4);
				g.ribbon(new Vec3[] { a, a.add(way.scale(3 + 8 * q)) }, 2, z -> .09f + .16f * u, Hex.GOLD.mid(), 1, z -> q * .6f * (1 - z));
				g.ribbon(new Vec3[] { a, a.add(way.scale(2 + 6 * q)) }, 2, z -> .035f + .06f * u, Hex.GOLD.hot(), 1.6f, z -> q * (1 - z));
			}
		}
		g.glow(o.add(0, 1.6, 0), 6 * u, Hex.GOLD.mid(), .5f, 1);
		if (w > 0) {
			g.shock(o.add(0, 1, 0), UP, .05f + 30 * Hex.out(clamp(w / .8f)), 1.6f, Hex.GOLD.hot(), 1.4f * (1 - clamp(w / .8f)));
			g.glow(o.add(0, 2, 0), 22 * (1 - .4f * w), Hex.GOLD.hot(), 1, 1);
		}
		g.sparks(o.add(0, 2.2, .5), t - .45f, 90, 12, .8f, Hex.GOLD, 2);
		if (t > .45f && t < 1) {
			g.shock(o.add(0, 2, .4), SOUTH, .05f + 8 * Hex.out(clamp((t - .45f) / .5f)), .5f, Hex.GOLD.mid(), 1 - clamp((t - .45f) / .5f));
		}
		for (int i = 0; i < 160; i++) {
			float a = t - (i < 60 ? 3 + hash(i, 1, 6) * 1.5f : BLOW + hash(i, 1, 6) * .25f);
			if (a > 0 && a < 2) {
				double an = hash(i, 2, 6) * Math.PI * 2, r = .5 + 2.6 * hash(i, 3, 6) * a * (i < 60 ? .5 : 2.4);
				g.glow(o.add(Math.cos(an) * r, 1 + 1.4 * hash(i, 4, 6) + a * a * 1.6 + a, Math.sin(an) * r), .16f + .16f * hash(i, 5, 6), Hex.GOLD.hot(), 1.3f, 1);
			}
		}
	}

	// ================================================================ the screen

	private static void fill(GuiGraphics g, int w, int h, float a, int rgb) {
		if (a > .004f) {
			g.fill(0, 0, w, h, (int) (Math.min(1, a) * 255) << 24 | rgb);
		}
	}

	private static float blink(float t, float when, float speed) {
		return Math.max(0, 1 - Math.abs(t - when) * speed);
	}

	@Override
	public void hud(GuiGraphics g, Playing s, float tick) {
		float t = at(s, tick);
		int w = g.guiWidth(), h = g.guiHeight();
		boolean wait = waits(s, tick);
		Cut c = (Cut) s.script;
		float since = wait ? 0 : (tick - c.lead) / 20;
		if (s.script == CRASH) {
			fill(g, w, h, Math.max(t < 5.4f ? smooth(4.9f, 5.4f, t) * .8f : 0, Math.max(blink(t, HIT, 4) * .6f, t < 11.6f ? smooth(10.3f, 11.3f, t) : 0)), 0xFFFFFF);
			fill(g, w, h, Math.max(1 - smooth(0, .4f, since), t > 11.6f ? Math.max(1 - smooth(11.9f, 12.3f, t), smooth(14.6f, 14.95f, t)) : 0), 0);
			Minecraft mc = Minecraft.getInstance();
			for (int i = 0; i < 3; i++) { // the last three seconds
				int a = (int) (255 * inOut(t, i * 1.05f, i * 1.05f + .15f, i * 1.05f + .85f, i * 1.05f + 1.05f));
				if (a > 8) {
					g.pose().pushPose();
					g.pose().translate(w / 2f, h * .5f, 0);
					g.pose().scale(3, 3, 1);
					String n = "0:0" + (2 - i);
					g.drawString(mc.font, n, -mc.font.width(n) / 2, 0, a << 24 | (i == 2 ? 0xFF5A4A : 0xFFFFFF), true);
					g.pose().popPose();
				}
			}
			GateScene.line(g, w, h, t, 12.6f, 14.7f, "subtitle.projecthero.battleworld.ash");
		} else if (s.script == WAKE) {
			lids(g, w, h, wait || t < .5f ? 0 : (float) keys(t, "s", k(.5, 0), k(.85, .35), k(1, .3), k(1.2, 0), k(1.45, 0), k(1.9, .8), k(2.2, 1))[1]);
			GateScene.line(g, w, h, t, 2.7f, 4.1f, "subtitle.projecthero.battleworld.wake");
			fill(g, w, h, smooth(4.05f, 4.2f, t), 0);
		} else if (land(s) >= 0) {
			fill(g, w, h, Math.max(wait ? 1 : 1 - smooth(0, .15f, since), smooth(c.to - .12f, c.to, t)), 0);
			LatveriaFx.headline(g, w, h, .72f, wait ? smooth(2, 8, tick) : 1 - smooth(1.2f, 1.4f, t - c.from), Component.translatable("title.projecthero.battleworld.land." + Lands.NAMES[land(s)]), null);
		} else if (s.script == SIGHT) {
			fill(g, w, h, Math.max(wait ? 1 : 1 - smooth(0, .2f, since), smooth(11.6f, 11.95f, t)), 0);
			LatveriaFx.headline(g, w, h, .2f, inOut(t, 10, 10.4f, 11.3f, 11.7f), Component.translatable("title.projecthero.battleworld"), Component.translatable("title.projecthero.battleworld.sub"));
		} else if (s.script == DOOR) {
			fill(g, w, h, 1 - smooth(0, .4f, since), 0);
			fill(g, w, h, Math.max(blink(t, BREAK, 9) * .45f, smooth(7.2f, 7.65f, t)), 0xFFFFFF);
		} else if (s.script == GOD) {
			fill(g, w, h, wait ? 1 : 1 - smooth(7.7f, 8.25f, t), 0xFFFFFF);
			fill(g, w, h, smooth(11.6f, 11.95f, t), 0);
			says(g, w, h, t, 8.5f, 9.95f, "subtitle.projecthero.battleworld.late");
			says(g, w, h, t, 10.2f, 11.7f, "subtitle.projecthero.battleworld.kneel");
		} else if (s.script == RETURN) {
			fill(g, w, h, 1 - smooth(0, .3f, since), 0);
			fill(g, w, h, Math.max(blink(t, .45f, 14) * .3f, smooth(4.75f, 5.35f, t)), 0xFFFFFF);
			says(g, w, h, t, 1.4f, 3.5f, "subtitle.projecthero.battleworld.paradise");
		} else if (s.script == FALLS) {
			fill(g, w, h, wait ? 1 : Math.max(Math.max(1 - smooth(5.4f, 5.9f, t), smooth(8, 8.55f, t)), blink(t, 6.9f, 5) * .9f), 0xFFFFFF);
		} else {
			fill(g, w, h, wait ? 1 : 1 - smooth(8.6f, 9.2f, t), 0xFFFFFF);
			fill(g, w, h, smooth(14.5f, 14.95f, t), 0);
			LatveriaFx.headline(g, w, h, .22f, inOut(t, 12.3f, 12.7f, 14.3f, 14.7f), Component.translatable("title.projecthero.battleworld.back"), Component.translatable("title.projecthero.battleworld.back.sub"));
		}
	}

	/** Eyelids: {@code open} 0 to 1, with a curved edge. */
	private static void lids(GuiGraphics g, int w, int h, float open) {
		if (open >= 1) {
			return;
		}
		for (int x = 0; x < w; x += 2) {
			float u = 2f * x / w - 1;
			int y = Math.round(h / 2f * (1 - open) * (1 - .2f * u * u * Math.min(1, open * 8)));
			g.fill(x, 0, x + 2, y + 1, 0xFF000000);
			g.fill(x, h - y - 1, x + 2, h, 0xFF000000);
		}
	}

	/** What the God Emperor says. */
	private static void says(GuiGraphics g, int w, int h, float t, float from, float to, String key) {
		int a = (int) (255 * inOut(t, from, from + .15f, to - .2f, to));
		if (a < 8) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		List<FormattedCharSequence> rows = mc.font.split(Component.translatable(key), Math.min(w - 40, 320));
		int y = Math.round(h * .88f) - 8 - rows.size() * 11;
		Component name = Component.translatable("entity.projecthero.god_doom").withStyle(ChatFormatting.BOLD);
		g.drawString(mc.font, name, (w - mc.font.width(name)) / 2, y - 13, a << 24 | 0xFFD977, true);
		for (FormattedCharSequence r : rows) {
			g.drawString(mc.font, r, (w - mc.font.width(r)) / 2, y, a << 24 | 0xFFFFFF, true);
			y += 11;
		}
	}
}
