package com.projecthero.mod.client.saiyan.scene;

import static com.projecthero.mod.cinematic.CinematicScript.ramp;
import static com.projecthero.mod.cinematic.CinematicScript.window;
import static com.projecthero.mod.saiyan.scene.SaiyanScenes.*;

import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.cinematic.CinematicClient.Playing;
import com.projecthero.mod.client.cinematic.CinematicFx;
import com.projecthero.mod.client.cinematic.SceneDraw;
import com.projecthero.mod.client.saiyan.aura.SaiyanAuraRenderType;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: the Power Ball cutscene's effects (all three lengths: Great Ape, on to Golden, on to Super Saiyan 4). The ball of light in
 * the raised hand, its flight up, the burst into an artificial moon that hangs over the scene (turning gold for Golden), red eyes and
 * a night sky for the change, a gold flare, then the red-gold storm of Super Saiyan 4; the titles and flashes on the owner's screen.
 */
public final class ApeSceneFx implements CinematicFx {
	private final int stage;

	private ApeSceneFx(int stage) {
		this.stage = stage;
	}

	public static void initialize() {
		CinematicClient.register(APE.id, new ApeSceneFx(0));
		CinematicClient.register(APE_GOLD.id, new ApeSceneFx(1));
		CinematicClient.register(APE_SSJ4.id, new ApeSceneFx(2));
	}

	private static Entity owner(Playing s) {
		ClientLevel level = Minecraft.getInstance().level;
		return level == null ? null : level.getEntity(s.owner);
	}

	private static Vec3 forward(Playing s) {
		double a = Math.toRadians(s.yaw);
		return new Vec3(-Math.sin(a), 0, Math.cos(a));
	}

	/** Where the ball is: in the raised right hand, flying up, then the moon. */
	private static Vec3 hand(Playing s, float partial) {
		Entity o = owner(s);
		Vec3 base = o != null ? o.getPosition(partial) : s.anchor;
		Vec3 f = forward(s);
		Vec3 right = new Vec3(-f.z, 0, f.x);
		return base.add(f.scale(0.35)).add(right.scale(-0.35)).add(0, 2.15, 0);
	}

	private int length() {
		return stage >= 2 ? A_SSJ4_END : stage == 1 ? A_GOLD_END : A_END;
	}

	private int moonColour(float t) {
		int white = 0xE6EEFF;
		return stage >= 1 ? SceneDraw.mix(white, 0xFFD040, ramp(t, A_GOLD, A_GOLD + 40)) : white;
	}

	@Override
	public float[] sky(Playing s, float t) {
		if (stage >= 2 && t >= A_SHRINK) {
			return new float[] { 0.35f, 0.04f, 0.04f, 0.7f * ramp(t, A_SHRINK, A_SHRINK + 30) * (1f - ramp(t, A_SSJ4_END - 30, A_SSJ4_END)) };
		}
		if (stage >= 1 && t >= A_GOLD) {
			return new float[] { 0.40f, 0.28f, 0.05f, 0.65f * (1f - ramp(t, length() - 30, length())) };
		}
		return new float[] { 0.04f, 0.06f, 0.16f, 0.75f * ramp(t, A_BURST - 10, A_BURST + 30) * (1f - ramp(t, length() - 30, length())) };
	}

	@Override
	public float headPitch(Playing s, float t) {
		if (t >= A_THROW && t < A_BURST + 20) {
			return -55f * window(t, A_THROW + 4, A_BURST + 10, 8);
		}
		return t >= A_GAZE && t < A_GROW ? -40f * window(t, A_GAZE + 6, A_GROW - 4, 6) : 0f;
	}

	@Override
	public void tick(Playing s, int t) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		var rand = level.random;
		Vec3 h = hand(s, 1f);
		if (t >= A_BALL + 6 && t < A_THROW) {
			// light gathering into the palm
			for (int i = 0; i < 3; i++) {
				Vec3 d = new Vec3(rand.nextGaussian(), rand.nextGaussian(), rand.nextGaussian()).normalize().scale(1.2);
				level.addParticle(ParticleTypes.END_ROD, h.x + d.x, h.y + d.y, h.z + d.z, -d.x * 0.08, -d.y * 0.08, -d.z * 0.08);
			}
		}
		if (t >= A_THROW && t < A_BURST) {
			Vec3 b = ball(s, t, 1f);
			level.addParticle(ParticleTypes.END_ROD, b.x, b.y, b.z, 0, -0.02, 0);
		}
		Entity o = owner(s);
		if (o != null && t >= A_GAZE + 20 && t < A_GROW + 10 && t % 2 == 0) {
			// red eyes
			Vec3 eye = o.getEyePosition().add(forward(s).scale(0.3));
			level.addParticle(new DustParticleOptions(new org.joml.Vector3f(1f, 0.05f, 0.05f), 0.6f), eye.x, eye.y, eye.z, 0, 0, 0);
		}
		if (o != null && t >= A_GROW && t < A_ROAR + 30) {
			// fur and dust thrown off as it grows
			for (int i = 0; i < 4; i++) {
				double a = rand.nextDouble() * Math.PI * 2, r = 1 + rand.nextDouble() * 4;
				level.addParticle(ParticleTypes.CLOUD, s.anchor.x + Math.cos(a) * r, s.anchor.y + 0.2, s.anchor.z + Math.sin(a) * r, Math.cos(a) * 0.15, 0.05, Math.sin(a) * 0.15);
			}
		}
		if (stage >= 1 && o != null && t >= A_GOLD_FLASH && t < A_GOLD_FLASH + 40) {
			for (int i = 0; i < 8; i++) {
				level.addParticle(new DustParticleOptions(new org.joml.Vector3f(1f, 0.82f, 0.25f), 2.0f), o.getX() + rand.nextGaussian() * 2,
						o.getY() + rand.nextDouble() * o.getBbHeight(), o.getZ() + rand.nextGaussian() * 2, 0, 0.1, 0);
			}
		}
		if (stage >= 2 && o != null && t >= A_SSJ4 - 10 && t < A_SSJ4 + 60) {
			for (int i = 0; i < 6; i++) {
				boolean red = rand.nextBoolean();
				level.addParticle(new DustParticleOptions(red ? new org.joml.Vector3f(1f, 0.2f, 0.15f) : new org.joml.Vector3f(1f, 0.8f, 0.3f), 1.4f),
						o.getX() + rand.nextGaussian() * 1.2, o.getY() + rand.nextDouble() * 2.2, o.getZ() + rand.nextGaussian() * 1.2, 0, 0.12, 0);
			}
		}
	}

	private Vec3 ball(Playing s, float t, float partial) {
		Vec3 h = hand(s, partial);
		Vec3 m = moon(s.anchor, s.yaw);
		float k = ramp(t, A_THROW + 4, A_BURST);
		return h.lerp(m, k).add(0, Math.sin(k * Math.PI) * 4, 0);
	}

	@Override
	public void world(WorldRenderContext ctx, Playing s, float t) {
		if (ctx.consumers() == null) {
			return;
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		SceneDraw g = new SceneDraw(ctx.consumers().getBuffer(SaiyanAuraRenderType.GLOW), ctx.matrixStack().last().pose(), ctx.camera().getPosition());
		if (t < A_THROW) {
			float r = Mth.lerp(ramp(t, A_BALL, A_THROW - 10), 0.06f, 0.3f);
			Vec3 h = hand(s, partial);
			g.sphere(h, r * 1.8, 1.0, 0x9FC0FF, 0.25f, 12, 0.1f, t);
			g.sphere(h, r, 1.0, 0xF4F8FF, 0.9f, 12, 0f, t);
		} else if (t < A_BURST) {
			Vec3 b = ball(s, t, partial);
			g.sphere(b, 0.6, 1.0, 0x9FC0FF, 0.3f, 12, 0.1f, t);
			g.sphere(b, 0.35, 1.0, 0xF4F8FF, 0.95f, 12, 0f, t);
		} else {
			Vec3 m = moon(s.anchor, s.yaw);
			float grow = ramp(t, A_BURST, A_BURST + 18);
			float fade = 1f - ramp(t, length() - 24, length());
			double r = Mth.lerp(grow, 0.4, A_MOON_RADIUS);
			int c = moonColour(t);
			g.sphere(m, r * 1.6, 1.0, c, 0.12f * fade, 20, 0f, t);
			g.sphere(m, r * 1.25, 1.0, c, 0.2f * fade, 20, 0f, t);
			g.sphere(m, r, 1.0, c, 0.85f * fade, 24, 0f, t);
			float burst = 1f - ramp(t, A_BURST, A_BURST + 14);
			if (burst > 0f) {
				g.sphere(m, A_MOON_RADIUS * (1.0 + 2.0 * (1f - burst)), 1.0, 0xFFFFFF, 0.5f * burst, 20, 0f, t);
			}
		}
		Entity o = owner(s);
		if (o != null && stage >= 1 && t >= A_GOLD_FLASH - 2 && t < A_GOLD_FLASH + 30) {
			float k = 1f - ramp(t, A_GOLD_FLASH, A_GOLD_FLASH + 30);
			Vec3 c = o.getPosition(partial).add(0, o.getBbHeight() * 0.5, 0);
			g.sphere(c, o.getBbHeight() * (0.6 + 0.8 * (1f - k)), 1.1, 0xFFD24A, 0.45f * k, 20, 0.2f, t);
		}
		if (o != null && stage >= 2 && t >= A_SSJ4 - 4 && t < A_SSJ4 + 50) {
			float k = 1f - ramp(t, A_SSJ4, A_SSJ4 + 50);
			Vec3 c = o.getPosition(partial).add(0, 1.0, 0);
			g.sphere(c, 1.6 + 5.0 * (1f - k), 1.2, 0xFF3A28, 0.4f * k, 20, 0.25f, t);
			g.sphere(c, 1.2 + 3.0 * (1f - k), 1.2, 0xFFC040, 0.3f * k, 20, 0.2f, t);
		}
	}

	@Override
	public void hud(GuiGraphics g, Playing s, float t) {
		flash(g, 0xFFFFFF, 0.85f * (1f - ramp(t, A_BURST, A_BURST + 12)) * (t >= A_BURST ? 1f : 0f));
		if (t >= A_ROAR && t < A_END) {
			title(g, "screen.projecthero.saiyan.scene.great_ape", 0xE8B060, window(t, A_ROAR + 8, A_END - 16, 8));
		}
		if (stage >= 1 && t >= A_GOLD_FLASH) {
			flash(g, 0xFFD040, 0.8f * (1f - ramp(t, A_GOLD_FLASH, A_GOLD_FLASH + 14)));
			if (t < A_GOLD_END) {
				title(g, "screen.projecthero.saiyan.scene.golden_ape", 0xFFD24A, window(t, A_GOLD_FLASH + 14, A_GOLD_END - 12, 8));
			}
		}
		if (stage >= 2 && t >= A_SSJ4) {
			flash(g, 0xFF3020, 0.75f * (1f - ramp(t, A_SSJ4, A_SSJ4 + 14)));
			title(g, "screen.projecthero.saiyan.scene.ssj4", 0xFF5A40, window(t, A_SSJ4 + 20, A_SSJ4_END - 10, 8));
		}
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
}
