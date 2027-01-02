package com.projecthero.mod.client.symbiote.suitup;

import static com.projecthero.mod.client.symbiote.suitup.Goo.cl;
import static com.projecthero.mod.client.symbiote.suitup.Goo.hash;

import com.projecthero.mod.client.fpbody.FirstPersonBody;
import com.projecthero.mod.client.symbiote.SymbioteSuitTint;
import com.projecthero.mod.symbiote.SymbioteParticles;
import com.projecthero.mod.symbiote.SymbioteState;
import com.projecthero.mod.symbiote.SymbioteSuitUps;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.12: what goes with a Symbiote suit-up besides the body: its sounds, flying drops, and the goo closing over the wearer's own eyes. */
public final class SuitUpClient {
	private SuitUpClient() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(SuitUpClient::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.isPaused()) {
			return;
		}
		Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
		for (Player p : mc.level.players()) {
			SymbioteState s = p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.SYMBIOTE_STATE, null);
			if (s != null && s.hasSymbiote) {
				SuitUpFilm.prepare(); // worked out long before the first H
			}
			if (!SymbioteSuitUpView.running(p) || p.distanceToSqr(eye) > 40 * 40) {
				continue;
			}
			SymbioteSuitUpView view = SymbioteSuitUpView.of(p);
			if (view == null || s == null) {
				continue;
			}
			float t = SymbioteSuitUpView.time(p, 0f);
			boolean up = s.transformDir == SymbioteState.DIR_UP;
			if (view.start != s.transformStartTick || view.dir != s.transformDir) {
				view.start = s.transformStartTick;
				view.dir = s.transformDir;
				// someone who comes into view halfway through gets no burst of everything he has missed
				view.heard = mc.level.getGameTime() - s.transformStartTick < 5 ? up ? -1f : 99f : t;
			}
			sounds(mc, p, view, view.heard, t, up);
			if (!p.isInvisible()) {
				drops(mc, p, view, view.heard, t, up);
			}
			view.heard = t;
		}
		if (mc.level.getGameTime() % 20 == 0) {
			SymbioteSuitUpView.sweep(mc.level.getGameTime());
		}
	}

	private static void sounds(Minecraft mc, Player p, SymbioteSuitUpView view, float last, float t, boolean up) {
		for (SuitUpFilm.Beat b : view.film.beats) {
			if (up ? last < b.t() && t >= b.t() : b.off() && last > b.t() && t <= b.t()) {
				play(mc, p, b.sound(), b.volume(), up ? b.pitch() : b.pitch() * 1.25f);
			}
		}
		if (!up) {
			return;
		}
		if (last < view.film.eyes && t >= view.film.eyes) {
			play(mc, p, SoundEvents.WARDEN_TENDRIL_CLICKS, .8f, 1.35f);
		}
		if (view.skin.maw && last < view.film.jaw && t >= view.film.jaw) {
			play(mc, p, SoundEvents.WARDEN_AGITATED, .45f, 1.25f);
			play(mc, p, SoundEvents.HONEY_BLOCK_BREAK, .8f, .6f);
		}
		float grow = view.film.jaw + .1f;
		if (view.skin.kind == SuitSkin.Kind.HOST && last < grow && t >= grow) {
			play(mc, p, SoundEvents.WARDEN_HEARTBEAT, .9f, .75f);
		}
	}

	private static void play(Minecraft mc, Player p, SoundEvent sound, float volume, float pitch) {
		mc.level.playLocalSound(p.getX(), p.getY() + 1, p.getZ(), sound, SoundSource.PLAYERS, volume, pitch, false);
	}

	private static void drops(Minecraft mc, Player p, SymbioteSuitUpView view, float last, float t, boolean up) {
		if (!view.posed) {
			return;
		}
		GooCells c = view.c;
		float yaw = p.yBodyRot * Mth.DEG_TO_RAD, sin = Mth.sin(yaw), cos = Mth.cos(yaw), k = p.getScale() / 16f;
		int rgb = view.skin.kind == SuitSkin.Kind.HOST ? SymbioteSuitTint.colours(p).primary() : 0x14161F;
		for (SuitUpFilm.Drop d : view.film.drops) {
			if (up ? last >= d.t() || t < d.t() : last <= d.t() || t > d.t()) {
				continue;
			}
			float[] at = view.rig.on(d.cell(), 1f), n = GooCells.NORMAL[c.face[d.cell()]], o = view.rig.dir(c.part[d.cell()], n[0], n[1], n[2]);
			float out = up ? d.out() : 3f, rise = up ? d.up() : 1f; // on the way off they only fall
			float vx = o[0] * out + (hash(d.cell(), 1) - .5f) * 9, vy = o[1] * out + rise, vz = o[2] * out + (hash(d.cell(), 2) - .5f) * 9;
			mc.level.addParticle(new SymbioteParticles.Goo(rgb, d.size() / 16f * 2f * p.getScale()), p.getX() + (cos * at[0] + sin * at[2]) * k, p.getY() + at[1] * k,
					p.getZ() + (sin * at[0] - cos * at[2]) * k, (cos * vx + sin * vz) / 200, vy / 200, (sin * vx - cos * vz) / 200);
		}
	}

	// ------------------------------------------------------------------ over the wearer's own eyes

	/** How much goo is on block (x, y) of the view, 0..1. */
	private static float cover(float t, float open, float x, float y, float nx, float ny) {
		float u = (x + .5f) / nx * 2 - 1, v = (y + .5f) / ny * 2 - 1, r = Math.max(Math.abs(u), Math.abs(v));
		float n = .34f * (Goo.vn(x * .35f, y * .35f, 1) - .5f) + .12f * (hash(x, y) - .5f);
		float h = (t - open + .75f) / .55f * 1.25f - (1 - r) + n > 0 ? 1 : 0;
		if (t > open) {
			float k = (t - open) / .34f, sx = Math.abs(u) - .42f, sy = v + .05f + sx * .55f;
			float l = Goo.len(sx / .52f, sy / (.05f + .55f * cl(k)), 0), wide = k > 1 ? 3 * (k - 1) : 0;
			if (l < cl(k * 2.5f) + wide * 1.2f + n * .3f) {
				h = 0;
			}
		}
		return h;
	}

	/** Goo closes over the view, then the two lenses tear open in it. Only when the wearer put the suit on themself: never in a fight. */
	public static void overlay(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		Player p = mc.player;
		if (p == null || !FirstPersonBody.active() || !SymbioteSuitUpView.running(p)) {
			return;
		}
		SymbioteState s = p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.SYMBIOTE_STATE, null);
		SymbioteSuitUps.Look look = SymbioteSuitUps.look(p);
		float open = SymbioteSuitUps.eyesAt(look.style()), t = SymbioteSuitUpView.time(p, SymbioteSuitUpView.partial());
		if (s == null || s.transformDir != SymbioteState.DIR_UP || look.auto() || t < open - .78f || t > open + .75f) {
			return;
		}
		SymbioteSuitUpView view = SymbioteSuitUpView.of(p);
		if (view == null) {
			return;
		}
		int width = mc.getWindow().getWidth(), height = mc.getWindow().getHeight(), b = Math.max(6, Mth.ceil(width / 80f));
		int w = Mth.ceil(width / (float) b), h = Mth.ceil(height / (float) b);
		float[] has = new float[(w + 2) * (h + 2)];
		for (int y = -1; y <= h; y++) {
			for (int x = -1; x <= w; x++) {
				has[(y + 1) * (w + 2) + x + 1] = cover(t, open, x, y, w, h);
			}
		}
		float one = 1f / (float) mc.getWindow().getGuiScale();
		g.pose().pushPose();
		g.pose().scale(one, one, 1f);
		g.drawManaged(() -> {
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					int i = (y + 1) * (w + 2) + x + 1;
					if (has[i] <= 0) {
						continue;
					}
					float[] n = Goo.nrm((has[i - 1] - has[i + 1]) * -.9f + (hash(x, y, 5) - .5f) * .5f,
							(has[i + w + 2] - has[i - w - 2]) * .9f + .15f + (hash(x, y, 6) - .5f) * .5f, -1);
					g.fill(x * b, y * b, x * b + b, y * b + b, view.skin.tones[Goo.tone(n[0], n[1], n[2])]);
				}
			}
		});
		g.pose().popPose();
	}
}
