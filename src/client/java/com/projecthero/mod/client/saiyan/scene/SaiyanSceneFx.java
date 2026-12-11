package com.projecthero.mod.client.saiyan.scene;

import static com.projecthero.mod.saiyan.scene.SaiyanScenes.*;
import static com.projecthero.mod.cinematic.CinematicScript.ramp;
import static com.projecthero.mod.cinematic.CinematicScript.window;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.cinematic.CinematicClient.Playing;
import com.projecthero.mod.client.cinematic.CinematicFx;
import com.projecthero.mod.client.cinematic.SceneDraw;
import com.projecthero.mod.client.saiyan.aura.SaiyanAuraRenderType;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.SaiyanLook;
import com.projecthero.mod.saiyan.scene.RitualRingPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: what the two Saiyan cutscenes look like, shot by shot from the storyboards, for everyone near by: the God ritual's helper
 * lines, gold beam, gold sky and swirling clouds, the light column, the helpers' streams, the 10-block aura, the red orb and its wisps,
 * the shockwave; the Blue awakening's knock-down dust, pebbles, ground cracks (only drawn, they fade), the colour-cycling dome,
 * lightning, orbiting rocks, shock rings, the column into the sky, the starburst, the crystal shell over the player model and its
 * shards. The owner's screen gets the flashes and the title. The player's own aura and tail follow {@link #look} / {@link #tailColour}
 * (read by {@code SaiyanFx} and {@code SaiyanTailRenderer}). A ritual that couldn't start shows its ring ({@link RitualRingPayload}).
 */
public final class SaiyanSceneFx {

	private static final int GOLD = 0xFFC83A, GOLD_HOT = 0xFFF0B0, RED = 0xFF2236, CRIMSON = 0xD81E3C, WHITE = 0xFFFFFF;
	private static final int B_CRIM = 0xDC1E3C, B_GOLD = 0xFFCD3C, B_GREEN = 0x5AEB64, B_CYAN = 0x46D2FF, B_BLUE_C = 0x3CAAFF, B_PALE = 0xCFEFFF;
	/** The giant auras' size (times the normal aura): the God ritual's 10-block Super Saiyan aura, then the God aura round the red orb. */
	private static final float G_AURA_SCALE = 8.5f, G_ORB_SCALE = 4.6f, B_DOME_SCALE = 3.6f;
	/** The shell's last piece (the hair's tips) is off by about then. */
	private static final int SHELL_END = B_CRACK + B_SWEEP;
	/** The red-to-green crossfade inside the colours shot (ticks from B_COLOURS); God's gold-to-red crossfade at the orb. */
	static final int B_GREEN_FROM = 30, B_GREEN_TO = 100, G_RED_FADE = 16;
	/** The strain's green (the user's Broly clip). */
	private static final int B_STRAIN_GREEN = 0x5CF040;

	private record Ring(BlockPos at, long until, int[] helpers) {
	}

	private static final List<Ring> RINGS = new ArrayList<>();

	private SaiyanSceneFx() {
	}

	public static void initialize() {
		CinematicClient.register(GOD.id, new God());
		CinematicClient.register(BLUE.id, new Blue());
		SceneScore.initialize(); // v0.18.5: the scenes' scores
		SceneShell.initialize(); // v0.18.5: the shell's painted skins
		ClientPlayNetworking.registerGlobalReceiver(RitualRingPayload.TYPE, (p, ctx) -> ctx.client().execute(() -> {
			if (ctx.client().level != null) {
				RINGS.add(new Ring(p.beacon(), ctx.client().level.getGameTime() + p.ticks(), p.helpers()));
			}
		}));
		WorldRenderEvents.AFTER_TRANSLUCENT.register(SaiyanSceneFx::rings);
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(RINGS::clear));
	}

	// ---------------------------------------------------------------- the player's own aura and tail

	private static float time(Playing s) {
		return s.time(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
	}

	/** The look a cutscene puts on {@code p}'s aura and tail now, or null. */
	public static SaiyanLook look(Player p) {
		Playing s = CinematicClient.of(p.getId());
		if (s == null) {
			return null;
		}
		float t = time(s);
		if (s.script == GOD) {
			return t >= G_ORB && t < G_CHANGE ? SaiyanLook.SSG : null;
		}
		if (s.script == BLUE) {
			if (t >= B_COLOURS && t < B_BOOM) {
				return SaiyanLook.SSG; // God's flame, crossfading into the strain's green (greenMix) and staying green to the explosion
			}
			if (t >= B_BOOM && t < SHELL_END) {
				return SaiyanLook.BASE; // under the shell: no aura
			}
		}
		return null;
	}

	/** The cutscene's say on whether {@code p} is powering up (a bigger aura), or null. */
	public static Boolean charging(Player p) {
		Playing s = CinematicClient.of(p.getId());
		if (s == null) {
			return null;
		}
		float t = time(s);
		if (s.script == GOD) {
			return t >= G_GROW && t < G_CHANGE ? Boolean.TRUE : null;
		}
		if (s.script == BLUE) {
			return t >= B_STIR + 20 && t < B_BOOM ? Boolean.TRUE : t >= B_BOOM && t < SHELL_END ? Boolean.FALSE : null;
		}
		return null;
	}

	/** The tail's colour a cutscene asks for now (the crystal shell, the flashes of blue), or null. */
	public static Integer tailColour(Player p) {
		Playing s = CinematicClient.of(p.getId());
		if (s == null || s.script != BLUE) {
			return null;
		}
		float t = time(s);
		if (SceneShell.on(t) && t < SceneShell.breakAt(0.8f, 99)) {
			return SceneShell.CRYSTAL; // under the shell like the rest of him
		}
		return null;
	}

	/** v0.18.5: how much bigger than normal the cutscene wants p's aura now (1 = as it is): the giant auras are the real aura. */
	public static float auraScale(Player p, float partial) {
		Playing s = CinematicClient.of(p.getId());
		if (s == null) {
			return 1f;
		}
		float t = s.time(partial);
		if (s.script == GOD) {
			if (t >= G_GROW && t < G_ORB) {
				return Mth.lerp(ramp(t, G_GROW, G_GROW + 90), 1f, G_AURA_SCALE) * (1f + 0.025f * Mth.sin(t * 0.7f));
			}
			if (t >= G_ORB && t < G_CHANGE) {
				return Mth.lerp(ramp(t, G_ORB, G_ORB + 14), G_AURA_SCALE, G_ORB_SCALE) * (1f + 0.03f * Mth.sin(t * 0.9f));
			}
			if (t >= G_CHANGE && t < G_GOD) {
				return Mth.lerp(ramp(t, G_CHANGE, G_GOD - 10), G_ORB_SCALE, 1f);
			}
		}
		if (s.script == BLUE && t >= B_COLOURS && t < B_BOOM) {
			float pulse = t >= B_STRAIN ? 1f + 0.06f * Mth.sin(t * 1.3f) * ramp(t, B_STRAIN, B_BOOM) : 1f;
			return Mth.lerp(ramp(t, B_COLOURS, B_COLOURS + 80), 1f, B_DOME_SCALE) * pulse;
		}
		return 1f;
	}

	/** The scaled aura grows up from the feet (the Blue dome on the ground) rather than round the body (the God ritual, in the air). */
	public static boolean auraFromFeet(Player p) {
		Playing s = CinematicClient.of(p.getId());
		return s != null && s.script == BLUE;
	}

	/**
	 * v0.18.5 (user): straining for Blue the aura burns the green of the reference clip -- 0..1. It crossfades from God's red through the
	 * colours shot (no other colour on the way) and stays green across the cut into the strain until the explosion.
	 */
	public static float greenMix(Player p, float partial) {
		Playing s = CinematicClient.of(p.getId());
		if (s == null || s.script != BLUE) {
			return 0f;
		}
		float t = s.time(partial);
		return t >= B_COLOURS && t < B_BOOM ? greenK(t) : 0f;
	}

	/** The Blue scene's red-to-green crossfade at scene time t. */
	static float greenK(float t) {
		return ramp(t, B_COLOURS + B_GREEN_FROM, B_COLOURS + B_GREEN_TO);
	}

	/** A look the aura is still crossfading from (with {@link #auraFromMix}), or null: God's gold to the orb's red. */
	public static SaiyanLook auraFrom(Player p) {
		Playing s = CinematicClient.of(p.getId());
		if (s == null || s.script != GOD) {
			return null;
		}
		float t = time(s);
		return t >= G_ORB && t < G_ORB + G_RED_FADE ? (SaiyanForms.has(p, SaiyanForms.FULL) ? SaiyanLook.SSJ_FULL_POWER : SaiyanLook.SSJ) : null;
	}

	/** How far the aura has come from {@link #auraFrom}, 0..1. */
	public static float auraFromMix(Player p, float partial) {
		Playing s = CinematicClient.of(p.getId());
		return s == null ? 1f : ramp(s.time(partial), G_ORB, G_ORB + G_RED_FADE);
	}

	/** The hair the Blue awakening puts on him, or null: God's through the colours, Blue's shape from the strain on. */
	public static SaiyanLook hairLook(Player p) {
		Playing s = CinematicClient.of(p.getId());
		if (s == null || s.script != BLUE) {
			return null;
		}
		float t = time(s);
		if (t >= B_STIR && t < B_STRAIN + 8) {
			return SaiyanLook.SSG;
		}
		return t >= B_STRAIN + 8 ? SaiyanLook.SSB : null;
	}

	/** The Blue hair's shape still wears God's colours (the strain, until the explosion). */
	public static boolean hairGodTint(Player p, float partial) {
		Playing s = CinematicClient.of(p.getId());
		if (s == null || s.script != BLUE) {
			return false;
		}
		float t = s.time(partial);
		return t >= B_STRAIN && t < B_BOOM;
	}

	/** Blue hair's colours mapped onto God's crimson by brightness. */
	public static int godHair(int rgb) {
		float lum = (0.3f * ((rgb >> 16) & 0xFF) + 0.59f * ((rgb >> 8) & 0xFF) + 0.11f * (rgb & 0xFF)) / 255f;
		float k = Mth.clamp((lum - 0.25f) / 0.65f, 0f, 1f);
		return SceneDraw.mix(0x5C0A1C, 0xFF6070, k);
	}

	/** The Blue scene's time while the crystal shell is on p, else -1. */
	public static float shellTime(Player p, float partial) {
		Playing s = CinematicClient.of(p.getId());
		if (s == null || s.script != BLUE) {
			return -1f;
		}
		float t = s.time(partial);
		return SceneShell.on(t) ? t : -1f;
	}

	/** The Blue awakening's crystal shell, fitted to the player model (SceneShell). */
	public static void shell(PoseStack pose, MultiBufferSource buffers, Player player, PlayerModel<?> model, float partial) {
		Playing s = CinematicClient.of(player.getId());
		if (s != null && s.script == BLUE && player instanceof net.minecraft.client.player.AbstractClientPlayer cp) {
			SceneShell.render(pose, buffers, cp, model, s.time(partial));
		}
	}

	// ---------------------------------------------------------------- shared pieces

	private static Vec3 cam(WorldRenderContext ctx) {
		return ctx.camera().getPosition();
	}

	private static SceneDraw glow(WorldRenderContext ctx) {
		return new SceneDraw(ctx.consumers().getBuffer(SaiyanAuraRenderType.GLOW), ctx.matrixStack().last().pose(), cam(ctx));
	}

	private static SceneDraw tint(WorldRenderContext ctx) {
		return new SceneDraw(ctx.consumers().getBuffer(SaiyanAuraRenderType.TINT), ctx.matrixStack().last().pose(), cam(ctx));
	}

	/** The scene's side axis (for clouds rolling in from both sides). */
	private static Vec3 side(Playing s) {
		double a = Math.toRadians(s.yaw);
		return new Vec3(Math.cos(a), 0, Math.sin(a));
	}

	private static Vec3 chest(Entity e, float partial) {
		return e.getPosition(partial).add(0, e.getBbHeight() * 0.6, 0);
	}

	private static void title(GuiGraphics g, String key, int rgb, float alpha) {
		if (alpha < 0.04f) {
			return;
		}
		Font font = Minecraft.getInstance().font;
		Component c = Component.translatable(key).withStyle(ChatFormatting.BOLD);
		int w = g.guiWidth(), h = g.guiHeight(), tw = font.width(c);
		float scale = Math.min(3.2f, w * 0.8f / Math.max(1, tw));
		g.pose().pushPose();
		g.pose().translate(w / 2f, h * 0.66f, 0);
		g.pose().scale(scale, scale, 1f);
		g.drawString(font, c, -tw / 2, -4, ((int) (alpha * 255) << 24) | rgb, true);
		g.pose().popPose();
	}

	private static void flash(GuiGraphics g, int rgb, float alpha) {
		if (alpha > 0.01f) {
			g.fill(0, 0, g.guiWidth(), g.guiHeight(), ((int) (Mth.clamp(alpha, 0f, 1f) * 255) << 24) | rgb);
		}
	}

	private static Entity owner(Playing s) {
		ClientLevel level = Minecraft.getInstance().level;
		return level == null ? null : level.getEntity(s.owner);
	}

	/** The body's centre this frame: the real player if this client has them, else the script's path. */
	private static Vec3 core(Playing s, float t, float partial) {
		Entity o = owner(s);
		return o != null ? o.getPosition(partial).add(0, 1.0, 0) : s.body(t).add(0, 1.0, 0);
	}

	// ---------------------------------------------------------------- Super Saiyan God

	private static final class God implements CinematicFx {
		@Override
		public float[] sky(Playing s, float t) {
			if (t < G_ORB) {
				return new float[] { 1.0f, 0.70f, 0.22f, 0.85f * ramp(t, G_SKY, G_SKY + 60) };
			}
			if (t < G_ORB + 6) {
				return new float[] { 1.0f, 0.95f, 0.9f, 0.95f };
			}
			float fade = 1f - ramp(t, G_GOD + 10, G_BACK + 50);
			return new float[] { 0.42f, 0.02f, 0.05f, 0.9f * fade * ramp(t, G_ORB + 4, G_ORB + 16) };
		}

		@Override
		public float headPitch(Playing s, float t) {
			return t >= G_SUN && t < G_RISE ? -25f * window(t, G_SUN + 10, G_RISE - 10, 10) : 0f;
		}

		@Override
		public void tick(Playing s, int t) {
			ClientLevel level = Minecraft.getInstance().level;
			if (level == null) {
				return;
			}
			var rand = level.random;
			// specks of light drifting up the sunlight column
			if (t >= G_SUN && t < G_GOD + 20) {
				for (int i = 0; i < 3; i++) {
					double a = rand.nextDouble() * Math.PI * 2, r = rand.nextDouble() * 3.2;
					level.addParticle(ParticleTypes.END_ROD, s.anchor.x + Math.cos(a) * r, s.anchor.y + rand.nextDouble() * 30, s.anchor.z + Math.sin(a) * r, 0,
							0.04 + rand.nextDouble() * 0.06, 0);
				}
			}
			// shot 6: loose blocks and dust lift off the ground under the aura
			if (t >= G_GROW + 10 && t < G_ORB) {
				float r = Mth.lerp(ramp(t, G_GROW, G_GROW + 90), 2f, G_AURA_RADIUS);
				for (int i = 0; i < 5; i++) {
					double a = rand.nextDouble() * Math.PI * 2, d = rand.nextDouble() * r;
					BlockPos at = BlockPos.containing(s.anchor.x + Math.cos(a) * d, s.anchor.y - 0.5, s.anchor.z + Math.sin(a) * d);
					BlockState st = level.getBlockState(at);
					if (st.isAir()) {
						st = level.getBlockState(at.below());
					}
					if (!st.isAir()) {
						level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, st), at.getX() + 0.5, s.anchor.y + 0.1, at.getZ() + 0.5, 0, 0.5 + rand.nextDouble() * 0.4, 0);
					}
					level.addParticle(ParticleTypes.CLOUD, s.anchor.x + Math.cos(a) * d, s.anchor.y + 0.2, s.anchor.z + Math.sin(a) * d, 0, 0.12, 0);
				}
			}
			// shot 7: red sparks off the orb
			if (t >= G_ORB + 4 && t < G_CHANGE + 40) {
				Vec3 c = s.body(t).add(0, 1, 0);
				for (int i = 0; i < 4; i++) {
					Vec3 dir = new Vec3(rand.nextGaussian(), rand.nextGaussian(), rand.nextGaussian()).normalize();
					Vec3 p = c.add(dir.scale(G_ORB_RADIUS * (t < G_CHANGE ? 1f : 1f - ramp(t, G_CHANGE, G_CHANGE + 40))));
					level.addParticle(new DustParticleOptions(new org.joml.Vector3f(1f, 0.15f, 0.2f), 1.2f), p.x, p.y, p.z, dir.x * 0.1, dir.y * 0.1, dir.z * 0.1);
				}
			}
		}

		@Override
		public void world(WorldRenderContext ctx, Playing s, float t) {
			if (ctx.consumers() == null) {
				return;
			}
			float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
			ClientLevel level = Minecraft.getInstance().level;
			// the gold-lit clouds roll in, open round the sunbeam, turn red, and are blown away (drawn first: solid, the light tests against them)
			int cloud = t < G_ORB ? 0xFFD98A : SceneDraw.mix(0xFFE8D8, 0xB02838, ramp(t, G_ORB, G_ORB + 16));
			// (user) the sky fills: an overcast deck of the vanilla shapes, thickened, and a second, higher one drifting the other way
			SceneClouds.draw(ctx.consumers(), ctx.matrixStack().last().pose(), cam(ctx), s.anchor, side(s), 32, ramp(t, G_SKY, G_SKY + 70),
					16f * ramp(t, G_SUN, G_SUN + 30), ramp(t, G_GOD, G_GOD + 40), t * 0.05f, cloud, 37, 101, true);
			SceneClouds.draw(ctx.consumers(), ctx.matrixStack().last().pose(), cam(ctx), s.anchor, side(s), 52, ramp(t, G_SKY + 20, G_SKY + 90),
					24f * ramp(t, G_SUN, G_SUN + 30), ramp(t, G_GOD + 6, G_GOD + 46), -t * 0.035f, SceneDraw.shade(cloud, 0.88f), 211, 59, true);
			SceneDraw g = glow(ctx);
			Vec3 core = core(s, t, partial);
			double sky = s.anchor.y + 42;
			// shot 1: a gold line from each helper to the beacon; the helpers glow until God
			for (int id : s.ids) {
				Entity h = level == null ? null : level.getEntity(id);
				if (h == null) {
					continue;
				}
				Vec3 hc = chest(h, partial);
				float line = window(t, 8, G_RISE - 20, 10);
				if (line > 0f) {
					g.beam(hc, s.focus, 0.07, 0.07, GOLD, 0.8f * line, 0.8f * line);
				}
				float halo = window(t, 6, G_GOD, 10) * (0.55f + 0.2f * Mth.sin(t * 0.3f + id));
				g.billboard(hc, h.getBbHeight() * 0.75, GOLD, 0.35f * halo, t * 0.02);
				g.billboard(hc, h.getBbHeight() * 0.4, GOLD_HOT, 0.4f * halo, -t * 0.03);
				// shot 4: a stream of gold energy from each helper into the player
				float stream = window(t, G_RISE + 6, G_SSJ, 8);
				if (stream > 0f) {
					Vec3 prev = hc;
					for (int k = 1; k <= 10; k++) {
						double f = k / 10.0;
						Vec3 p = hc.lerp(core, f).add(0, Math.sin(f * Math.PI) * 2.5 + Math.sin(t * 0.4 + k + id) * 0.25 * Math.sin(f * Math.PI), 0);
						g.beam(prev, p, 0.16, 0.16, GOLD, 0.75f * stream, 0.75f * stream);
						g.beam(prev, p, 0.05, 0.05, GOLD_HOT, 0.9f * stream, 0.9f * stream);
						prev = p;
					}
				}
			}
			// the beacon's gold beam into the sky
			float beam = window(t, 12, G_GOD, 20);
			if (beam > 0f) {
				g.cylinder(s.focus, 0.3, s.focus.y, s.focus.y + 220, GOLD_HOT, 0.85f * beam, 0.3f * beam, 12);
				g.cylinder(s.focus, 0.75, s.focus.y, s.focus.y + 220, GOLD, 0.35f * beam, 0.1f * beam, 16);
			}
			// shot 3: the column of sunlight round the player
			float sun = window(t, G_SUN + 20, G_GOD + 10, 20);
			if (sun > 0f) {
				double r = 3.5 * ramp(t, G_SUN, G_SUN + 25);
				// v0.18.5 (user): soft and see-through -- thin nested layers make a gradient edge instead of one solid tube, a few thin
				// shafts drift inside, and it dims further once the aura surges so the player and the aura read clearly in it
				float soft = sun * (1f - 0.65f * ramp(t, G_SSJ - 10, G_SSJ + 20));
				for (int k = 0; k < 4; k++) {
					double rk = r * (1.0 - k * 0.2);
					g.cylinder(s.anchor, rk, s.anchor.y - 1, sky, 0xFFE9B0, 0.035f * soft, 0f, 28);
				}
				for (int k = 0; k < 5; k++) {
					double a = k * 1.2566 + t * 0.004 * (k % 2 == 0 ? 1 : -1), off = r * (0.25 + 0.12 * k);
					float flick = 0.6f + 0.4f * Mth.sin(t * 0.05f + k * 1.7f);
					g.cylinder(s.anchor.add(Math.cos(a) * off, 0, Math.sin(a) * off), 0.12 + 0.05 * k, s.anchor.y - 1, sky, 0xFFF4D8, 0.07f * soft * flick, 0f, 8);
				}
				g.ring(s.anchor.add(0, 0.05, 0), 0, r + 1.5, 0xFFF2C8, 0.18f * soft, 28);
			}
			// shot 6: the aura grows into a ball of flame 10 blocks across -- the player's own aura, scaled up (auraScale)
			// shot 7: the white flash, then the red orb crackling with sparks
			if (t >= G_ORB && t < G_ORB + 8) {
				g.sphere(core, G_AURA_RADIUS, 1.0, WHITE, 0.55f * (1f - (t - G_ORB) / 8f), 24, 0f, t);
			}
			float orb = window(t, G_ORB + 2, G_CHANGE, 2) * (t < G_CHANGE ? 1f : 1f - ramp(t, G_CHANGE, G_CHANGE + 60));
			if (orb > 0f) {
				float r = t < G_CHANGE ? Mth.lerp(ramp(t, G_ORB, G_ORB + 14), G_AURA_RADIUS, G_ORB_RADIUS)
						: Mth.lerp(ramp(t, G_CHANGE, G_GOD - 10), G_ORB_RADIUS, 1.1f);
				// the orb is the God aura itself, scaled (auraScale); only its crackle is drawn here
				long seed = (long) (t / 2);
				for (int i = 0; i < 6; i++) {
					Vec3 dir = new Vec3(SceneDraw.hash(seed * 31 + i) - 0.5, SceneDraw.hash(seed * 37 + i) - 0.5, SceneDraw.hash(seed * 41 + i) - 0.5).normalize();
					g.bolt(core.add(dir.scale(r * 0.3)), core.add(dir.scale(r * 1.05)), seed * 7 + i, 0.05, 0xFF8070, 0.9f * orb);
				}
			}
			// shot 8: slow red wisps wrapping round the player as the orb comes apart
			float wisps = window(t, G_CHANGE + 5, G_GOD + 30, 15);
			if (wisps > 0f) {
				float rr = Mth.lerp(ramp(t, G_CHANGE, G_GOD), 3.5f, 0.75f);
				for (int i = 0; i < 9; i++) {
					Vec3 prev = null;
					for (int k = 0; k <= 12; k++) {
						double h = k / 12.0;
						double ang = i * (Math.PI * 2 / 9) + t * 0.05 + h * 2.4;
						double r = rr * (0.8 + 0.3 * Math.sin(t * 0.07 + i));
						Vec3 p = s.body(t).add(Math.cos(ang) * r, h * 2.6 + Math.sin(t * 0.05 + i) * 0.2, Math.sin(ang) * r);
						if (prev != null) {
							float a = (float) Math.sin(h * Math.PI) * 0.55f * wisps;
							g.beam(prev, p, 0.12, 0.12, CRIMSON, a, a);
						}
						prev = p;
					}
				}
			}
			// shot 9: a red shockwave across the sky
			if (t >= G_GOD && t < G_GOD + 44) {
				float k = (t - G_GOD) / 44f;
				double r = 2 + 95 * (1 - (1 - k) * (1 - k));
				g.ring(core.add(0, -0.5, 0), r - 3, r + 1.5, RED, 0.8f * (1 - k), 64);
				g.ring(new Vec3(s.anchor.x, sky - 2, s.anchor.z), r * 1.3 - 5, r * 1.3 + 2, 0xFF5060, 0.6f * (1 - k), 64);
			}
		}

		@Override
		public void hud(GuiGraphics g, Playing s, float t) {
			if (t >= G_ORB && t < G_ORB + 16) {
				flash(g, 0xFFFFFF, 1f - (t - G_ORB) / 16f);
			}
			title(g, "projecthero.saiyan.scene.god.title", 0xFF4A5A, window(t, G_GOD + 14, G_BACK + 30, 14));
		}
	}

	// ---------------------------------------------------------------- Super Saiyan Blue

	private static final class Blue implements CinematicFx {
		private static int dome(float t) {
			// v0.18.5 (user): God's red straight into the strain's green, no colour in between, then whitening into the explosion
			return SceneDraw.mix(SceneDraw.mix(B_CRIM, B_STRAIN_GREEN, greenK(t)), WHITE, ramp(t, B_BREAK - 20, B_BOOM) * 0.75f);
		}

		@Override
		public float[] sky(Playing s, float t) {
			if (t < B_COLOURS) {
				return new float[] { 0.20f, 0.25f, 0.37f, 0.5f * ramp(t, 0, 60) };
			}
			if (t < B_BOOM) {
				return new float[] { 0.03f, 0.04f, 0.08f, Mth.lerp(ramp(t, B_COLOURS, B_COLOURS + 100), 0.5f, 0.92f) };
			}
			if (t < B_BOOM + 6) {
				return new float[] { 0.9f, 0.97f, 1f, 1f };
			}
			if (t < B_BLUE) {
				return new float[] { 0.05f, 0.15f, 0.34f, 0.9f };
			}
			float k = ramp(t, B_BLUE, B_BLUE + 60);
			return new float[] { Mth.lerp(k, 0.05f, 0.23f), Mth.lerp(k, 0.15f, 0.53f), Mth.lerp(k, 0.34f, 0.89f), 0.9f * (1f - ramp(t, B_BLUE + 80, B_END - 10)) };
		}

		@Override
		public boolean crouch(Playing s, float t) {
			return t >= B_LAND && t < B_RISE || t >= B_STRAIN + 4 && t < B_BREAK; // shot 1-2: down on one knee
		}

		@Override
		public float headPitch(Playing s, float t) {
			if (t >= B_STIR && t < B_CHARGE) {
				return 35f; // looking down at the fist
			}
			return t >= B_BREAK && t < B_BOOM + 10 ? -55f * ramp(t, B_BREAK, B_BREAK + 15) : 0f;
		}

		@Override
		public void tick(Playing s, int t) {
			ClientLevel level = Minecraft.getInstance().level;
			if (level == null) {
				return;
			}
			var rand = level.random;
			// shot 1: knocked down -- the hit's flash and crack, a dust trail as they're thrown back, a skid of dust where the knee lands
			if (t <= 2) {
				Vec3 hit = s.body(0f).add(0, 1.1, 0);
				level.addParticle(ParticleTypes.EXPLOSION, hit.x, hit.y, hit.z, 0, 0, 0);
				for (int i = 0; i < 12; i++) {
					level.addParticle(ParticleTypes.CRIT, hit.x, hit.y, hit.z, rand.nextGaussian() * 0.5, rand.nextGaussian() * 0.4, rand.nextGaussian() * 0.5);
				}
			}
			if (t < B_LAND) {
				Vec3 b = s.body(t).add(0, 0.8, 0);
				level.addParticle(ParticleTypes.POOF, b.x, b.y, b.z, 0, 0.02, 0);
			}
			if (t >= B_LAND && t < B_LAND + 6) {
				for (int i = 0; i < 8; i++) {
					double a = rand.nextDouble() * Math.PI * 2;
					level.addParticle(ParticleTypes.CLOUD, s.anchor.x + Math.cos(a) * 0.6, s.anchor.y + 0.1, s.anchor.z + Math.sin(a) * 0.6,
							Math.cos(a) * 0.08, 0.01, Math.sin(a) * 0.08);
				}
			}
			// the explosion's dust settling
			if (t >= B_BOOM && t < B_BOOM + 30) {
				for (int i = 0; i < 10; i++) {
					double a = rand.nextDouble() * Math.PI * 2, r = 2 + rand.nextDouble() * 14;
					level.addParticle(ParticleTypes.CLOUD, s.anchor.x + Math.cos(a) * r, s.anchor.y + 0.3, s.anchor.z + Math.sin(a) * r, Math.cos(a) * 0.3, 0.02,
							Math.sin(a) * 0.3);
				}
			}
		}

		@Override
		public void world(WorldRenderContext ctx, Playing s, float t) {
			if (ctx.consumers() == null) {
				return;
			}
			float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
			// the storm clouds gather over him, split open round the column and are blown away (first: solid, the flashes test against them)
			SceneClouds.draw(ctx.consumers(), ctx.matrixStack().last().pose(), cam(ctx), s.anchor, side(s), 22, ramp(t, B_CHARGE, B_COLOURS + 40),
					14f + 18f * ramp(t, B_BREAK + 6, B_BREAK + 40), ramp(t, B_BOOM, B_BOOM + 30), t * 0.04f,
					SceneDraw.mix(0x4A5468, dome(t), 0.12f * ramp(t, B_COLOURS, B_BOOM)), 83, 12);
			Vec3 core = core(s, t, partial);
			Vec3 ground = s.anchor.add(0, 0.04, 0);
			double sky = s.anchor.y + 34;
			int col = t < B_COLOURS ? B_CRIM : t < B_BOOM ? dome(t) : B_BLUE_C;

			// shots 2-3: pebbles tremble, then lift and drift (shot 5: rocks circle him)
			SceneDraw stone = tint(ctx);
			float pebbles = window(t, B_STIR + 10, B_BOOM, 4);
			if (pebbles > 0f) {
				for (int i = 0; i < 30; i++) {
					double a0 = SceneDraw.hash(i * 7L + 3) * Math.PI * 2, r0 = 1.2 + SceneDraw.hash(i * 11L + 5) * 5.5;
					double lift = ramp(t, B_CHARGE + 10 + i, B_CHARGE + 70 + i) * (0.4 + SceneDraw.hash(i * 13L) * 1.6);
					double orbit = ramp(t, B_STRAIN - 20, B_STRAIN + 20);
					double ang = a0 + orbit * (t - B_STRAIN + 20) * 0.04 * (4.0 / r0);
					double r = Mth.lerp(orbit, r0, 3.2 + SceneDraw.hash(i * 17L) * 1.2);
					double jit = t < B_CHARGE ? 0.03 * Math.sin(t * 2.3 + i) : 0;
					Vec3 p = ground.add(Math.cos(ang) * r + jit, 0.08 + lift + orbit * (0.6 + SceneDraw.hash(i * 19L) * 1.6) + Math.sin(t * 0.1 + i) * 0.08 * lift,
							Math.sin(ang) * r);
					double size = 0.05 + SceneDraw.hash(i * 23L) * 0.07 + orbit * 0.12;
					stone.cube(p, size, i % 2 == 0 ? 0x7A5A3A : 0x6F6F6F, pebbles);
				}
			}
			// shot 3: cracks run out through the ground (only drawn: they fade, no block breaks)
			float cracks = ramp(t, B_CHARGE + 5, B_CHARGE + 60) * (1f - ramp(t, B_SHELL, B_SHELL + 60));
			if (cracks > 0f) {
				for (int i = 0; i < 9; i++) {
					Vec3 prev = ground.add(0, 0.01, 0);
					double a = i * (Math.PI * 2 / 9) + SceneDraw.hash(i * 5L) * 0.5;
					double len = 7.5 * cracks * (0.6 + SceneDraw.hash(i * 3L) * 0.6);
					for (int k = 1; k <= 7; k++) {
						double f = k / 7.0;
						double wig = (SceneDraw.hash(i * 31L + k) - 0.5) * 0.9;
						Vec3 p = ground.add(Math.cos(a + wig * 0.4) * len * f, 0.01, Math.sin(a + wig * 0.4) * len * f);
						stone.quad(prev.add(-0.06, 0, -0.06), prev.add(0.06, 0, 0.06), p.add(0.05, 0, 0.05), p.add(-0.05, 0, -0.05), 0x140C06, 0.85f * cracks);
						prev = p;
					}
				}
			}
			SceneDraw g = glow(ctx);
			if (cracks > 0f) {
				for (int i = 0; i < 9; i++) {
					double a = i * (Math.PI * 2 / 9) + SceneDraw.hash(i * 5L) * 0.5;
					double len = 7.5 * cracks * (0.6 + SceneDraw.hash(i * 3L) * 0.6);
					g.quad(ground.add(-0.03, 0.02, -0.03), ground.add(0.03, 0.02, 0.03), ground.add(Math.cos(a) * len + 0.02, 0.02, Math.sin(a) * len + 0.02),
							ground.add(Math.cos(a) * len - 0.02, 0.02, Math.sin(a) * len - 0.02), col, 0.5f * cracks);
				}
			}
			// shot 4: the aura swells into a dome running red, gold, green, cyan; the ground glows its colour
			float dome = window(t, B_COLOURS, B_BOOM, 6);
			if (dome > 0f) {
				float r = Mth.lerp(ramp(t, B_COLOURS, B_COLOURS + 80), 1.6f, 5.5f) * (1f + 0.04f * Mth.sin(t * 0.9f));
				// the dome is his own aura scaled up from the feet (auraScale); the ground glows its colour
				g.ring(ground, 0, r * 1.3, col, 0.35f * dome, 32);
			}
			// shot 5: lightning off the aura, a shock ring along the ground every second
			float strain = window(t, B_STRAIN, B_BOOM, 4);
			if (strain > 0f) {
				long seed = (long) (t / 2);
				for (int i = 0; i < 6; i++) {
					Vec3 dir = new Vec3(SceneDraw.hash(seed * 13 + i) - 0.5, SceneDraw.hash(seed * 17 + i) * 0.8, SceneDraw.hash(seed * 19 + i) - 0.5).normalize();
					g.bolt(core.add(dir.scale(1.2)), core.add(dir.scale(6.5)), seed * 29 + i, 0.05, 0xDDEEFF, 0.9f * strain);
				}
				float k = ((t - B_STRAIN) % 20f) / 20f;
				g.ring(ground.add(0, 0.02, 0), 10 * k, 10 * k + 0.8, col, 0.7f * (1 - k) * strain, 48);
			}
			// shot 6: the aura shoots up into the sky as a column and splits the clouds
			float column = window(t, B_BREAK + 6, B_BOOM, 3);
			if (column > 0f) {
				double top = sky + 160 * ramp(t, B_BREAK + 6, B_BREAK + 26);
				g.cylinder(core, 1.7, core.y - 1, top, SceneDraw.mix(col, WHITE, 0.5f), 0.45f * column, 0.15f * column, 20);
				g.cylinder(core, 0.7, core.y - 1, top, WHITE, 0.6f * column, 0.25f * column, 12);
				g.sphere(core, 3.5, 1.2, WHITE, 0.3f * column * ramp(t, B_BREAK + 30, B_BOOM), 20, 0.05f, t);
			}
			// shot 7: the white-blue starburst and the blue shockwave across ground and sky
			if (t >= B_BOOM && t < B_SHELL) {
				float k = (t - B_BOOM) / (B_SHELL - B_BOOM);
				float out = 1f - (1f - Math.min(1f, k * 3f)) * (1f - Math.min(1f, k * 3f));
				for (int i = 0; i < 28; i++) {
					Vec3 dir = new Vec3(SceneDraw.hash(i * 7L + 1) - 0.5, SceneDraw.hash(i * 11L + 2) - 0.35, SceneDraw.hash(i * 13L + 3) - 0.5).normalize();
					double len = 34 * out * (0.5 + SceneDraw.hash(i * 17L) * 0.5);
					g.beam(core, core.add(dir.scale(len)), 0.6 * (1 - k), 0.02, i % 3 == 0 ? WHITE : 0xA8DCFF, 0.9f * (1 - k), 0f);
				}
				g.sphere(core, 3 + 26 * out, 1.0, 0xBFE6FF, 0.35f * (1 - k), 24, 0f, t);
				double r = 2 + 70 * out;
				g.ring(ground.add(0, 0.05, 0), r - 3, r + 1.2, B_BLUE_C, 0.85f * (1 - k), 64);
				g.ring(new Vec3(s.anchor.x, sky - 1, s.anchor.z), r * 1.6 - 6, r * 1.6 + 2, 0x7CC8FF, 0.6f * (1 - k), 64);
			}
		}

		@Override
		public void hud(GuiGraphics g, Playing s, float t) {
			if (t >= B_BREAK && t < B_BOOM) {
				flash(g, 0xFFF8F0, 0.85f * ramp(t, B_BREAK + 20, B_BOOM));
			} else if (t >= B_BOOM && t < B_BOOM + 24) {
				flash(g, 0xF0F8FF, 1f - (t - B_BOOM) / 24f);
			}
			title(g, "projecthero.saiyan.scene.blue.title", 0x5AD2FF, window(t, B_BLUE + 14, B_BLUE + 120, 14));
		}
	}

	// ---------------------------------------------------------------- a ritual that couldn't start

	private static void rings(WorldRenderContext ctx) {
		ClientLevel level = Minecraft.getInstance().level;
		if (RINGS.isEmpty() || level == null || ctx.consumers() == null) {
			return;
		}
		long now = level.getGameTime();
		RINGS.removeIf(r -> now >= r.until);
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		SceneDraw g = glow(ctx);
		for (Ring r : RINGS) {
			float left = (r.until - now - partial) / 20f;
			float a = Math.min(1f, left) * (0.75f + 0.25f * Mth.sin((now + partial) * 0.3f));
			Vec3 c = Vec3.atBottomCenterOf(r.at).add(0, 0.06, 0);
			g.ring(c, com.projecthero.mod.saiyan.scene.GodRitual.RANGE - 0.35, com.projecthero.mod.saiyan.scene.GodRitual.RANGE + 0.35, GOLD, 0.9f * a, 96);
			g.ring(c, com.projecthero.mod.saiyan.scene.GodRitual.RANGE - 1.4, com.projecthero.mod.saiyan.scene.GodRitual.RANGE - 0.35, GOLD, 0.25f * a, 96);
			for (int id : r.helpers) {
				Entity e = level.getEntity(id);
				if (e != null) {
					Vec3 top = e.getPosition(partial).add(0, e.getBbHeight() + 0.6 + 0.1 * Mth.sin((now + partial) * 0.2f + id), 0);
					g.billboard(top, 0.28, GOLD, a, Math.PI / 4);
					g.billboard(top, 0.14, GOLD_HOT, a, Math.PI / 4);
				}
			}
		}
	}
}
