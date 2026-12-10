package com.projecthero.mod.client.stand;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;
import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.omnitrix.OmnitrixFxRenderType;
import com.projecthero.mod.stand.TuskFinale;
import com.projecthero.mod.stand.data.SpinCharge;
import com.projecthero.mod.stand.data.TuskFinaleLook;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.projecthero.mod.stand.data.TuskFinaleLook.AIR;
import static com.projecthero.mod.stand.data.TuskFinaleLook.AIR_END;
import static com.projecthero.mod.stand.data.TuskFinaleLook.END;
import static com.projecthero.mod.stand.data.TuskFinaleLook.FINAL;
import static com.projecthero.mod.stand.data.TuskFinaleLook.FLY;
import static com.projecthero.mod.stand.data.TuskFinaleLook.GROUND_END;
import static com.projecthero.mod.stand.data.TuskFinaleLook.LAND;
import static com.projecthero.mod.stand.data.TuskFinaleLook.THROW;
import static com.projecthero.mod.stand.data.TuskFinaleLook.WIND;

/**
 * v0.18.3 Tusk Act 4's Infinite Rotation on screen (user: "This entire ultimate should be a cutscene ability for the target, make it look
 * really cool"). Everything is worked out from the scene clock ({@link TuskFinaleLook}), the same sums the server holds the victim with:
 * <ul>
 *   <li>the <b>camera</b>: the victim gets its own shots, its own eyes on Tusk's face and fists among them; the caster the same scene from
 *       outside. Black bars top and bottom, the gold flash of the last punch.</li>
 *   <li>the <b>victim</b>, drawn exactly where the scene has it (not where the last position packet left it), forced onto its knees, thrown,
 *       shaken by the blows, flat on its back in the crater.</li>
 *   <li>the <b>effects</b>: Tusk's flight trail, the spin in his grip, rings off every blow, the golden rectangle round his last fist, the
 *       shockwave; ORA ORA ORA in the air.</li>
 *   <li>the <b>Spin Charge</b>: a golden spiral climbing whoever carries it, flaring each time it bites.</li>
 * </ul>
 * Everyone sees the ultimate (Tusk too), Stand user or not: it is the one Stand move meant to be watched.
 */
public final class TuskFinaleClient {
	private TuskFinaleClient() {
	}

	/** Ticks into {@code caster}'s scene (-1: none). */
	static float age(Player caster, float partial) {
		TuskFinaleLook l = TuskFinale.look(caster);
		return l.active() ? l.age(caster.level().getGameTime(), partial) : -1f;
	}

	/** Whoever has {@code e} in their scene right now, or null. */
	public static Player casterOf(Entity e) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || e == null) {
			return null;
		}
		for (Player p : mc.level.players()) {
			TuskFinaleLook l = TuskFinale.look(p);
			if (l.active() && l.target() == e.getId()) {
				float a = l.age(p.level().getGameTime(), 0f);
				if (a >= 0f && a < END) {
					return p;
				}
			}
		}
		return null;
	}

	public static boolean localTarget() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && casterOf(mc.player) != null;
	}

	public static boolean localCaster() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return false;
		}
		float a = age(mc.player, 0f);
		return a >= 0f && a < END;
	}

	/** In a scene either way: no keys, no walking. */
	public static boolean localLocked() {
		return localTarget() || localCaster();
	}

	// ================================================================ the camera

	private static boolean pov;

	/** The last {@link #camera} was the victim's own eyes (its body is not drawn). */
	public static boolean pov() {
		return pov;
	}

	private static double[] lookAt(Vec3 from, Vec3 to) {
		Vec3 d = to.subtract(from);
		double yaw = Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG, pitch = -Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG;
		return new double[] { from.x, from.y, from.z, yaw, pitch };
	}

	/** x, y, z, yaw, pitch of the cutscene camera for {@code viewer} (the local player; the film harness passes a victim mob), or null. */
	public static double[] camera(Entity viewer, float partial) {
		Player caster = casterOf(viewer);
		boolean victim = caster != null;
		if (!victim) {
			if (!(viewer instanceof Player self)) {
				pov = false;
				return null;
			}
			caster = self;
		}
		float t = age(caster, partial);
		if (t < 0f || t >= END - 1f) {
			pov = false;
			return null;
		}
		TuskFinaleLook l = TuskFinale.look(caster);
		Vec3 d = l.d(), r = l.right(), up = new Vec3(0, 1, 0);
		Vec3 c = l.chest(t), face = l.face(t), tusk = l.tuskFeet(t).add(0, 1.5, 0), a = l.anchor();
		float s = 1f + Math.min(3f, l.tall() / 2f); // bigger victims, wider shots
		pov = false;
		double[] cam;
		if (t < FLY) {
			if (victim) { // its own eyes: Tusk coming at it
				pov = true;
				cam = lookAt(face.add(d.scale(0.25)), tusk);
			} else { // over the caster's shoulder
				cam = lookAt(l.from().add(d.scale(2.4)).add(r.scale(-0.9)).add(0, 2.0, 0), face);
			}
		} else if (t < THROW) {
			if (victim) { // looking up into Tusk's face, its hand on the throat
				pov = true;
				Vec3 eye = face.add(d.scale(0.2));
				cam = lookAt(eye, tusk.add(0, 0.05 * Mth.sin(t * 0.3f), 0));
			} else { // side on: the two of them, close
				Vec3 mid = face.lerp(tusk, 0.5);
				cam = lookAt(mid.add(r.scale(2.6 * s)).add(d.scale(0.4)).add(0, 0.1, 0), mid);
			}
		} else if (t < AIR) { // low and wide: thrown into the sky
			cam = lookAt(a.add(r.scale(5.5 * s)).add(d.scale(0.5)).add(0, 1.0, 0), c);
		} else if (t < AIR_END) {
			boolean close = t >= AIR + 50 && t < AIR + 74;
			if (close && victim) { // its eyes: nothing but fists
				pov = true;
				cam = lookAt(face.add(d.scale(0.2)), tusk.add(0, -0.2, 0));
			} else if (close) { // behind the victim, Tusk's face over its shoulder
				cam = lookAt(c.subtract(d.scale(2.3 * s)).add(r.scale(0.8)).add(0, 0.4, 0), tusk);
			} else { // circling the two of them in the air
				double ang = (t - AIR) * 0.03 + (t >= AIR + 74 ? Math.PI : 0.0);
				Vec3 mid = c.lerp(tusk, 0.5);
				cam = lookAt(mid.add(r.scale(Math.cos(ang) * 4.4 * s)).add(d.scale(Math.sin(ang) * 4.4 * s)).add(0, 0.8, 0), mid);
			}
		} else if (t < LAND) { // from the ground: here it comes
			cam = lookAt(a.add(r.scale(3.2 * s)).add(d.scale(-1.0)).add(0, 0.4, 0), c);
		} else if (t < WIND) { // over the crater, looking down into it
			cam = lookAt(a.add(r.scale(2.4 * s)).add(d.scale(1.6 * s)).add(0, 5.2 * s, 0), c);
		} else if (t < FINAL) { // low, side on: the wind-up
			Vec3 mid = c.lerp(tusk, 0.5);
			cam = lookAt(a.add(r.scale(5.0 * s)).add(d.scale(2.0)).add(0, 0.7, 0), mid);
		} else { // the explosion, pulling back
			float k = TuskFinaleLook.ease((t - FINAL) / (END - FINAL));
			cam = lookAt(a.add(r.scale((5.0 + 3.5 * k) * s)).add(d.scale(2.0 + 1.5 * k)).add(0, 0.7 + 2.3 * k, 0), c);
		}
		float shake = shake(t);
		if (shake > 0f) {
			cam[0] += Mth.sin(t * 13.1f) * 0.06f * shake;
			cam[1] += Mth.sin(t * 17.3f + 1f) * 0.06f * shake;
			cam[2] += Mth.sin(t * 11.7f + 2f) * 0.06f * shake;
			cam[3] += Mth.sin(t * 9.1f) * 0.8f * shake;
			cam[4] += Mth.sin(t * 10.3f + 3f) * 0.8f * shake;
		}
		return cam;
	}

	private static float shake(float t) {
		if (t >= FLY && t < FLY + 4f) {
			return 1.2f * (1f - (t - FLY) / 4f);
		}
		if (t >= AIR && t < AIR_END) {
			return 0.35f;
		}
		if (t >= LAND && t < GROUND_END) {
			return 0.3f + Math.max(0f, 1f - ((t - LAND) % 4f) / 2f) * 0.9f + (t < LAND + 6f ? 2f * (1f - (t - LAND) / 6f) : 0f);
		}
		if (t >= FINAL && t < FINAL + 14f) {
			return 3.5f * (1f - (t - FINAL) / 14f);
		}
		return 0f;
	}

	// ================================================================ the victim

	/**
	 * Draws the victim where the scene has it (called round its renderer by {@code TuskWhirlMixin}). True if {@code pose} was pushed (the
	 * caller pops it).
	 */
	public static boolean pushVictim(Entity e, PoseStack pose, float partial) {
		if (!(e instanceof LivingEntity)) {
			return false;
		}
		Player caster = casterOf(e);
		if (caster == null) {
			return false;
		}
		float t = age(caster, partial);
		if (t < 0f) {
			return false;
		}
		TuskFinaleLook l = TuskFinale.look(caster);
		Vec3 want = l.targetFeet(Math.min(t, END)), shown = e.getPosition(partial);
		pose.pushPose();
		pose.translate(want.x - shown.x, want.y - shown.y, want.z - shown.z);
		Vec3 d = l.d();
		float kneel = l.kneel(t), lie = l.lie(t);
		if (kneel > 0f) {
			pose.translate(0, -l.tall() * 0.3f * kneel, 0);
		}
		// tipped back (its head away from Tusk): a little on its knees, more in the air, flat in the crater
		float tilt = lie * 90f + kneel * 14f;
		if (t >= AIR && t < AIR_END) {
			tilt += Mth.sin(t * 2.3f) * 6f; // every blow rocks it
		}
		if (t >= LAND && t < GROUND_END) {
			tilt -= Math.max(0f, 1f - ((t - LAND) % 4f) / 1.5f) * 4f;
		}
		Quaternionf q = new Quaternionf().rotateAxis(tilt * Mth.DEG_TO_RAD, (float) -d.z, 0f, (float) d.x);
		pose.mulPose(q);
		if (t >= AIR && t < AIR_END) {
			pose.mulPose(new Quaternionf().rotateAxis(Mth.sin(t * 3.1f) * 0.08f, (float) d.x, 0f, (float) d.z));
		}
		return true;
	}

	// ================================================================ the effects

	/** From {@code TuskFx.render} (its matrix is in world space). */
	static void render(WorldRenderContext ctx, Matrix4f m, float partial, Vec3 eye) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		VertexConsumer vc = ctx.consumers().getBuffer(OmnitrixFxRenderType.FLAT);
		float time = mc.level.getGameTime() % 24000L + partial;
		for (Player p : mc.level.players()) {
			float t = age(p, partial);
			if (t < 0f || t > END || p.distanceToSqr(eye) > 128 * 128) {
				continue;
			}
			scene(vc, m, TuskFinale.look(p), t, time, eye);
		}
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof LivingEntity le && le.isAlive() && e.distanceToSqr(eye) < 64 * 64) {
				SpinCharge c = le.getAttachedOrElse(ModAttachments.SPIN_CHARGE, null);
				if (c != null) {
					charge(vc, m, le, c, partial, time, eye, e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson());
				}
			}
		}
	}

	/** ORA ORA ORA round the victim while the fists fly (after {@code TuskFx.render} has popped its own matrix: camera-relative here). */
	static void text(WorldRenderContext ctx, float partial, Vec3 eye) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ctx.matrixStack() == null) {
			return;
		}
		for (Player p : mc.level.players()) {
			float t = age(p, partial);
			boolean air = t >= AIR && t < AIR_END, ground = t >= LAND && t < GROUND_END;
			if (!air && !ground) {
				continue;
			}
			TuskFinaleLook l = TuskFinale.look(p);
			Vec3 c = l.chest(t);
			long slot = (long) (t / 3f);
			PoseStack pose = ctx.matrixStack();
			for (int i = 0; i < 5; i++) {
				long seed = (slot + i * 7919L) * 2654435761L;
				double ox = ((seed >> 8) & 255) / 255.0 - 0.5, oy = ((seed >> 16) & 255) / 255.0, oz = ((seed >> 24) & 255) / 255.0 - 0.5;
				Vec3 at = c.add(ox * 3.2, 0.4 + oy * 2.0, oz * 3.2);
				StandRender.drawText(pose, ctx.consumers(), mc.font, Component.literal("ORA").withStyle(ChatFormatting.BOLD), at, eye, 0.045f,
						i % 2 == 0 ? 0xFFFFE066 : 0xFFFFFFFF);
			}
		}
	}

	private static void scene(VertexConsumer vc, Matrix4f m, TuskFinaleLook l, float t, float time, Vec3 eye) {
		Vec3 up = new Vec3(0, 1, 0), d = l.d();
		Vec3 tusk = l.tuskFeet(t).add(0, 1.0, 0), c = l.chest(t), face = l.face(t);
		if (t < FLY + 3f) { // the flight: a golden streak behind him
			List<Vec3> path = new ArrayList<>();
			for (int k = 0; k < 9; k++) {
				path.add(l.tuskFeet(Math.max(0f, t - k * 0.8f)).add(0, 1.0, 0));
			}
			float a = t < FLY ? 1f : 1f - (t - FLY) / 3f;
			TuskFx.ribbon(vc, m, path, eye, 0.35f, 0f, TuskFx.GOLD, TuskFx.GOLD, 0.6f * a, 0f);
			TuskFx.ribbon(vc, m, path, eye, 0.12f, 0f, TuskFx.WHITE, TuskFx.HOT, 0.9f * a, 0f);
		}
		if (t >= FLY && t < THROW + 4f) { // the spin in his grip, round its throat
			Vec3 throat = face.subtract(0, 0.3, 0).add(d.scale(0.12));
			float a = Mth.clamp((t - FLY) / 4f, 0f, 1f) * (t > THROW ? 1f - (t - THROW) / 4f : 1f);
			TuskFx.swirl(vc, m, throat, up, eye, 4, 0.35f + 0.05f * Mth.sin(time), -time * 1.2f, TuskFx.GOLD, 0.8f * a);
			TuskFx.ring(vc, m, throat, up, 0.3f, 0.04f, TuskFx.GOLD, 0.7f * a);
			// the stare: Tusk's eyes, two hot points over its face
			if (t > FLY + 10f) {
				Vec3 stare = l.tuskFeet(t).add(0, 1.5, 0).add(d.scale(-0.25));
				Vec3 side = l.right().scale(0.09);
				float g = Mth.clamp((t - FLY - 10f) / 8f, 0f, 1f) * (0.8f + 0.2f * Mth.sin(time * 0.8f));
				TuskFx.glint(vc, m, stare.add(side), eye, 0.07f * g, time * 0.2f, TuskFx.HOT, 0.9f * g);
				TuskFx.glint(vc, m, stare.subtract(side), eye, 0.07f * g, time * 0.2f + 1f, TuskFx.HOT, 0.9f * g);
			}
		}
		boolean air = t >= AIR && t < AIR_END, ground = t >= LAND && t < GROUND_END;
		if (air || ground) { // rings off every blow, and the gold of the spin hanging round it
			Vec3 from = ground ? up : c.subtract(tusk).normalize();
			for (int k = 0; k < 3; k++) {
				float f = ((t * (ground ? 0.25f : 0.9f)) + k / 3f) % 1f;
				TuskFx.ring(vc, m, c.add(from.scale(-0.2 * f)), from, (0.4f + 1.6f * f) * Math.max(1f, l.width()), 0.06f * (1f - f), k % 2 == 0 ? TuskFx.GOLD : TuskFx.WHITE,
						0.75f * (1f - f));
			}
			TuskFx.swirl(vc, m, c, from, eye, 5, 0.9f * Math.max(1f, l.width()), time * 0.9f, TuskFx.GOLD, 0.45f);
		}
		if (t >= WIND && t < FINAL + 2f) { // the golden rectangle drawing itself round the last fist
			float w = Mth.clamp((t - WIND) / (FINAL - WIND), 0f, 1f);
			Vec3 fist = tusk.lerp(c, 0.45);
			Vec3 n = eye.subtract(fist).normalize();
			Vec3[] pl = TuskFx.plane(n);
			float g = time * 0.35f;
			Vec3 u = pl[0].scale(Math.cos(g)).add(pl[1].scale(Math.sin(g))), v = pl[0].scale(-Math.sin(g)).add(pl[1].scale(Math.cos(g)));
			TuskFx.goldenSpiral(vc, m, fist.add(n.scale(0.3)), u, v, eye, 0.5f + 1.1f * w, w * 1.2f, 0.95f);
			TuskFx.swirl(vc, m, fist, n, eye, 6, 1.3f * (1.2f - w), -time * 1.8f, TuskFx.GOLD, w);
			TuskFx.glint(vc, m, fist, eye, 1.1f * w, time * 0.5f, TuskFx.GOLD, w);
		}
		if (t >= FINAL && t < END) { // the explosion: a flash, a sphere of spin and a shockwave over the ground
			float k = (t - FINAL) / (END - FINAL);
			float fade = 1f - k;
			Vec3 ground0 = l.anchor().add(0, 0.12 - l.sink(t), 0);
			TuskFx.ring(vc, m, ground0, up, 0.8f + 16f * TuskFinaleLook.ease(Math.min(1f, k * 1.6f)), 0.5f * fade, TuskFx.GOLD, 0.9f * fade);
			TuskFx.ring(vc, m, ground0, up, 0.5f + 10f * TuskFinaleLook.ease(Math.min(1f, k * 2.2f)), 0.3f * fade, TuskFx.WHITE, 0.8f * fade);
			TuskFx.glint(vc, m, c, eye, 4f * Math.max(0f, 1f - k * 3f), time * 0.3f, TuskFx.HOT, 1f);
			TuskFx.swirl(vc, m, c, up, eye, 8, 1.5f + 5f * k, time * 1.4f, TuskFx.GOLD, 0.8f * fade);
			Vec3[] pl = TuskFx.plane(eye.subtract(c).normalize());
			TuskFx.goldenSpiral(vc, m, c, pl[0], pl[1], eye, 1.2f + 3.5f * k, 1.2f, 0.9f * fade);
		}
	}

	/** The Spin Charge: a golden spiral climbing it, flaring each time it bites. */
	private static void charge(VertexConsumer vc, Matrix4f m, LivingEntity e, SpinCharge c, float partial, float time, Vec3 eye, boolean self) {
		long now = e.level().getGameTime();
		float left = c.due() - now - partial, since = TuskFinale.CURSE_EVERY - left;
		float flare = since < 10f && since >= 0f ? 1f - since / 10f : 0f;
		float warn = left < 20f ? 1f - left / 20f : 0f;
		Vec3 at = e.getPosition(partial);
		float h = e.getBbHeight(), w = Math.max(0.5f, e.getBbWidth());
		Vec3 up = new Vec3(0, 1, 0);
		if (self) {
			return; // first person: the HUD tells it
		}
		for (int k = 0; k < 3; k++) {
			float y = ((time * 0.03f) + k / 3f) % 1f;
			Vec3 ring = at.add(0, y * h, 0);
			TuskFx.swirl(vc, m, ring, up, eye, 3, w * (0.65f + 0.2f * warn), time * 0.5f + k * 2f, TuskFx.GOLD, (0.55f + 0.4f * warn) * Mth.sin(y * Mth.PI));
		}
		TuskFx.ring(vc, m, at.add(0, h * 0.5, 0), up, w * (0.7f + 1.4f * flare), 0.05f + 0.1f * flare, TuskFx.GOLD, 0.35f + 0.6f * flare);
		if (flare > 0f) {
			TuskFx.glint(vc, m, at.add(0, h * 0.55, 0), eye, w * 1.4f * flare, time * 0.3f, TuskFx.HOT, flare);
		}
	}

	// ================================================================ the HUD

	public static void hud(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			return;
		}
		float partial = delta.getGameTimeDeltaPartialTick(false);
		int w = g.guiWidth(), h = g.guiHeight();
		Player caster = casterOf(mc.player);
		if (caster == null && localCaster()) {
			caster = mc.player;
		}
		if (caster != null) { // the cinema bars
			float t = age(caster, partial);
			float k = TuskFinaleLook.ease(Math.min(t / 6f, (END - t) / 6f));
			int bar = (int) (h * 0.11f * k);
			g.fill(0, 0, w, bar, 0xFF000000);
			g.fill(0, h - bar, w, h, 0xFF000000);
		}
		// the gold flash of the last punch, for everyone close enough to see it
		for (Player p : mc.level.players()) {
			float t = age(p, partial);
			if (t >= FINAL && t < FINAL + 10f) {
				TuskFinaleLook l = TuskFinale.look(p);
				double dist = mc.gameRenderer.getMainCamera().getPosition().distanceTo(l.chest(t));
				float a = (1f - (t - FINAL) / 10f) * (float) Mth.clamp(1.0 - dist / 48.0, 0.0, 1.0);
				int alpha = (int) (a * 0.85f * 255f);
				if (alpha > 2) {
					g.fill(0, 0, w, h, alpha << 24 | 0xFFF2B8);
				}
			}
		}
		// your own Spin Charge: how long until it bites
		SpinCharge c = mc.player.getAttachedOrElse(ModAttachments.SPIN_CHARGE, null);
		if (c != null && caster == null) {
			long left = Math.max(0L, c.due() - mc.level.getGameTime());
			Component line = Component.translatable("hud.projecthero.tusk.spin_charge", (left + 19) / 20).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
			int tw = mc.font.width(line);
			g.drawString(mc.font, line, (w - tw) / 2, 34, 0xFFFFFFFF, true);
			if (left < 10) {
				int alpha = (int) ((1f - left / 10f) * 0.25f * 255f);
				g.fill(0, 0, w, h, alpha << 24 | 0xF2C230);
			}
		}
	}
}
