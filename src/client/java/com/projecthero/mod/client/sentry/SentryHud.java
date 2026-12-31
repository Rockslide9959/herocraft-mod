package com.projecthero.mod.client.sentry;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.client.gui.MeterMarks;
import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.visual.MutationMeters;
import com.projecthero.mod.sentry.Sentry;
import com.projecthero.mod.sentry.SentryAbilityManager;
import com.projecthero.mod.sentry.SentryConfig;
import com.projecthero.mod.sentry.data.SentryState;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * v0.17.5 Sentry HUD, bottom-right, on the shared Minecraft-style column ({@link VanillaHud.Stack}):
 * <pre>
 *   Flying  Boost  Shield 0:04  Sense  Suit  Trial    status tags (wrap)
 *   THE SENTRY / THE VOID
 *   Sun  [Meter, yellow]  82   fuels the Sentry moves (v0.17.7: the shared Meter; {@link #xpBar} stays for Thor's bar)
 *   Void [Meter, red]     47   the danger; 50/75/90 marks, the number reddens past 50 and again past 90
 *   +----+----+----+----+----+----+           R G Z X C V: cooldowns; greyed when the Sun can't pay; yellow while Shift shows Shift
 *                                             (round 3: X shows the Flight Boost while flying, its seconds left while it runs;
 *                                             H = Let It Out / Return and 2x Space = flight are in the move list, no H box)
 * </pre>
 * The Void's thresholds also draw here, over the whole view: black veins creeping in from the screen edges from 50 Void (thicker at
 * 75), and from 90 a heartbeat pulse of darkness. Hold Left-Alt for the move list. The takeover's own view is
 * {@link VoidTakeoverClient}'s (this HUD steps aside then).
 */
public final class SentryHud {
	private static final AbilitySlot[] SLOTS = VanillaHud.ORDER;
	private static final int GOLD_TEXT = 0xFFFFC83A;
	private static final int VOID_TEXT = 0xFFB088FF;

	/** Set only by the client screenshot harness: the HUD draws as if the player were sneaking. */
	public static volatile boolean forceShift;

	private SentryHud() {
	}

	static String clock(long ticks) {
		long s = (ticks + 19) / 20;
		return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		// v0.17.5 (user): a Secondary power with the keys (Power Armour, Falcon gear, the Symbiote suit over a Primary) owns the HUD
		if (com.projecthero.mod.client.gui.VanillaHud.secondaryOwnsHud()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null) {
			return;
		}
		SentryState s = Sentry.peek(p);
		if (s == null || !s.hasPower) {
			return;
		}
		float partial = delta.getGameTimeDeltaPartialTick(false);
		if (!s.inTakeover()) {
			thresholds(g, mc, s, partial);
		}
		if (mc.options.hideGui || s.inTakeover()) {
			return;
		}
		var exp = p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.EXPERIMENTAL_STATE, null);
		if (exp != null && !exp.activePower.isEmpty()) {
			return;
		}
		long now = mc.level.getGameTime();
		boolean dark = s.voidForm;
		VanillaHud.Stack hud = VanillaHud.Stack.bottomRight(g, SLOTS.length);
		hud.keys(SLOTS.length);
		keys(hud, p, s, dark);
		voidLine(hud, s, now, partial);
		sunLine(hud, s, now, partial);
		hud.title(Component.translatable(dark ? "hud.projecthero.sentry.title_void" : "hud.projecthero.sentry.title"), dark ? VOID_TEXT : GOLD_TEXT);
		float hold = SentryClient.holdFraction(partial);
		if (hold > 0f) { // v0.18.11: H held -- the second it takes, filling
			hud.meter(Component.translatable("projecthero.sentry.ability." + (dark ? SentryAbilityManager.RETURN : SentryAbilityManager.LET_IT_OUT)), hold,
					dark ? 0xFFC83A : 0xB01830, "H", VanillaHud.WHITE, BAR);
		}
		List<VanillaHud.Tag> tags = new ArrayList<>();
		if (s.flying) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.sentry.flying").getString(), VanillaHud.WHITE));
		}
		if (com.projecthero.mod.flight.FlightBoost.on(p)) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.sentry.boost").getString(), GOLD_TEXT));
		}
		if (!dark && s.chaseUntil > now) { // v0.18.11: R goes after what the Haymaker launched
			tags.add(new VanillaHud.Tag(VanillaHud.keyLabel(AbilitySlot.SLOT_1) + ": " + ability(SentryAbilityManager.CHASE).getString(), GOLD_TEXT));
		}
		if (s.senseUntil > now) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.sentry.sense").getString() + " " + clock(s.senseUntil - now), GOLD_TEXT));
		}
		if (s.shroudUntil > now) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.sentry.shroud").getString() + " " + clock(s.shroudUntil - now), VOID_TEXT));
		}
		if (s.meldUntil > now) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.sentry.meld").getString() + " " + clock(s.meldUntil - now), VOID_TEXT));
		}
		if (s.shieldUntil > now) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.sentry.shield").getString() + " " + clock(s.shieldUntil - now), GOLD_TEXT));
		}
		if (s.nightfallUntil > now) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.sentry.eclipse").getString() + " " + clock(s.nightfallUntil - now), VOID_TEXT));
		}
		if (s.sunsStart != 0L) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.sentry.suns").getString(), GOLD_TEXT));
		}
		if (Sentry.suitWorn(p)) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.sentry.suit").getString(), 0xFF7FA8FF));
		}
		if (!dark) { // v0.18.11: a killing blow would be a Reform -- ready, what it lacks, or the time to it
			int cd = Sentry.cooldownRemaining(p, SentryAbilityManager.REFORM);
			boolean ready = com.projecthero.mod.sentry.SentryReform.ready(p);
			String reform = Component.translatable("hud.projecthero.sentry.reform").getString();
			tags.add(new VanillaHud.Tag(cd > 0 ? reform + " " + clock(cd) : ready ? reform
					: Component.translatable("hud.projecthero.sentry.reform_sun", Math.round(SentryConfig.REFORM_SUN)).getString(), ready ? GOLD_TEXT : 0xFFAAAAAA));
		}
		if (s.letOutTrialStart != 0L) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.sentry.trial").getString(), VOID_TEXT));
		}
		if (s.letOutLockedUntil > now) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.sentry.locked").getString() + " " + clock(s.letOutLockedUntil - now), 0xFFAAAAAA));
		}
		tags.addAll(SentryClocHud.tags(p, partial));
		hud.tags(tags);
		List<MoveListOverlay.Row> rows = new ArrayList<>();
		if (MoveListOverlay.held()) {
			// v0.18.11: H tapped is the suit, held Let It Out (merged: Return); Shift+H stays the power wheel
			rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(6), Component.translatable("hud.projecthero.sentry.h_keys", Component.translatable(
					"projecthero.sentry.ability." + (dark ? SentryAbilityManager.RETURN : SentryAbilityManager.LET_IT_OUT))), null));
			for (AbilitySlot slot : SLOTS) {
				String[] ids = SentryAbilityManager.idsOf(slot, dark);
				if (ids.length == 0) {
					continue;
				}
				if (slot == AbilitySlot.SLOT_3 && !dark) {
					rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), Component.translatable("hud.projecthero.sentry.x_ground"),
							Component.translatable("projecthero.sentry.ability." + SentryAbilityManager.LIGHT_STEP)));
					continue;
				}
				String held = dark ? null : SentryAbilityManager.holdMoveFor(slot, false), heldShift = dark ? null : SentryAbilityManager.holdMoveFor(slot, true);
				rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), ability(ids[0]), ids.length > 1 ? ability(ids[1]) : null,
						held == null || heldShift != null ? null : Component.translatable("hud.projecthero.sentry.hold", ability(held))));
				if (heldShift != null) { // (G has a hold with Shift too: a line of its own)
					rows.add(MoveListOverlay.Row.of(Component.translatable("hud.projecthero.sentry.hold_key", MoveListOverlay.key(slot)).getString(), ability(held), ability(heldShift)));
				}
			}
			// v0.17.5 rework: flight is double-tap Space (both forms)
			rows.add(MoveListOverlay.inline(Component.translatable("hud.projecthero.sentry.key_space").getString(),
					Component.translatable("projecthero.sentry.ability.flight")));
		}
		hud.moveList(rows);
	}

	private static Component ability(String id) {
		return Component.translatable("projecthero.sentry.ability." + id);
	}

	private static void keys(VanillaHud.Stack hud, LocalPlayer p, SentryState s, boolean dark) {
		boolean shift = forceShift || p.isShiftKeyDown();
		long now = p.level().getGameTime();
		for (int i = 0; i < SLOTS.length; i++) {
			AbilitySlot slot = SLOTS[i];
			String[] ids = SentryAbilityManager.idsOf(slot, dark);
			if (ids.length == 0) {
				hud.slot(i, VanillaHud.keyLabel(slot), false, false, 0f, 0, 0f, false);
				continue;
			}
			String shown = ids[shift && ids.length > 1 ? 1 : 0];
			String other = ids.length > 1 ? ids[shift ? 0 : 1] : null;
			if (SentryAbilityManager.DASH.equals(shown) && s.flying) {
				shown = SentryAbilityManager.COMET; // v0.18.11: X in the air
			}
			int cd = SentryAbilityManager.cooldownRemaining(p, shown);
			float frac = Math.min(1f, cd / (float) Math.max(1, SentryAbilityManager.maxCooldown(shown)));
			float otherFrac = other == null ? 0f
					: Math.min(1f, SentryAbilityManager.cooldownRemaining(p, other) / (float) Math.max(1, SentryAbilityManager.maxCooldown(other)));
			String held = dark ? null : SentryAbilityManager.holdMoveFor(slot, shift);
			if (held != null) { // the thin bar: whichever of the key's other moves is further from ready
				otherFrac = Math.max(otherFrac, Math.min(1f, SentryAbilityManager.cooldownRemaining(p, held) / (float) Math.max(1, SentryAbilityManager.maxCooldown(held))));
			}
			boolean usable = SentryAbilityManager.allowed(p, shown);
			boolean active = (slot == AbilitySlot.SLOT_2 && !dark && (s.beamStart != 0L || twin(s, now)))
					|| (slot == AbilitySlot.SLOT_1 && !dark && (s.chargeStart != 0L || s.chaseUntil > now))
					|| (slot == AbilitySlot.SLOT_6 && s.heldId >= 0)
					|| (SentryAbilityManager.GOLDEN_SENSE.equals(shown) && s.senseUntil > now)
					|| (SentryAbilityManager.UMBRAL_SHROUD.equals(shown) && s.shroudUntil > now)
					|| (SentryAbilityManager.SHADOW_MELD.equals(shown) && s.meldUntil > now)
					|| (SentryAbilityManager.MOLECULAR_SHIELD.equals(shown) && s.shieldUntil > now)
					|| (SentryAbilityManager.MILLION_SUNS.equals(shown) && s.sunsStart != 0L)
					|| (SentryAbilityManager.SHADOW_ECLIPSE.equals(shown) && s.nightfallUntil > now);
			hud.slot(i, VanillaHud.keyLabel(slot), usable, shift, frac, cd > 0 ? (cd + 19) / 20 : 0, otherFrac, active);
		}
		if (s.chargeStart != 0L) {
			hud.hold(0, com.projecthero.mod.sentry.SentryStrikes.charge(s, now)); // R: Sun Breaker filling
		}
		if (s.sunsStart != 0L) {
			hud.hold(2, Mth.clamp((now - s.sunsStart) / (float) SentryConfig.SUNS_CHARGE_TICKS, 0f, 1f)); // Z: the charge rising
		}
		if (twin(s, now)) {
			hud.hold(1, Mth.clamp((now - s.animAt) / (float) SentryConfig.TWIN_HIT_TICKS, 0f, 1f)); // G: Light and Shadow about to meet
		}
	}

	private static boolean twin(SentryState s, float now) {
		return s.anim == com.projecthero.mod.sentry.SentryAnim.TWIN && now - s.animAt <= SentryConfig.TWIN_HIT_TICKS;
	}

	// ---------------------------------------------------------------- the two bars (round 3: the vanilla XP bar itself)

	private static final net.minecraft.resources.ResourceLocation XP_BACKGROUND = net.minecraft.resources.ResourceLocation.withDefaultNamespace("hud/experience_bar_background");
	private static final net.minecraft.resources.ResourceLocation XP_PROGRESS = net.minecraft.resources.ResourceLocation.withDefaultNamespace("hud/experience_bar_progress");
	/** The XP bar sprites' size. */
	private static final int XP_W = 182, XP_H = 5;
	/** A grey copy of the vanilla progress sprite (its shading as brightness, the body at 1.0), made once from the resource pack. */
	private static net.minecraft.resources.ResourceLocation xpGrey;
	private static boolean xpGreyTried;

	/**
	 * Round 3 (user: "Make the bars look like experience bars and not these square bars please"): the real vanilla XP bar -- its
	 * background sprite (untouched) and its progress sprite turned grey ({@link #xpGrey}: each pixel's brightness relative to the green
	 * body, so the highlight row, the dark edge and the notches all stay) and tinted by the shader colour to {@code rgb} (Sun yellow, the
	 * Void's darkening red). Both are cropped from the left to {@code w} (at most 182) with the right-hand end cap kept, so the notches keep
	 * vanilla's spacing; 5 px tall like the XP bar. {@code marks}: extra notches (0..1) a shade stronger (the Void's 50 / 75 / 90).
	 */
	// v0.17.7: public -- Thor's Storm Energy bar is the same XP bar in blue (ThorHud#stormBar)
	public static void xpBar(GuiGraphics g, int x, int y, int w, float frac, int rgb, float brighten, float[] marks) {
		w = Math.max(4, Math.min(XP_W, w));
		com.mojang.blaze3d.systems.RenderSystem.enableBlend();
		g.blitSprite(XP_BACKGROUND, XP_W, XP_H, 0, 0, x, y, w - 1, XP_H);
		g.blitSprite(XP_BACKGROUND, XP_W, XP_H, XP_W - 1, 0, x + w - 1, y, 1, XP_H);
		int fill = Math.round(w * Mth.clamp(frac, 0f, 1f));
		if (fill > 0) {
			float k = grey0() ? brighten / 0.8f : brighten;
			float r = ((rgb >> 16) & 0xFF) / 255f * k;
			float gg = ((rgb >> 8) & 0xFF) / 255f * k;
			float b = (rgb & 0xFF) / 255f * k;
			net.minecraft.resources.ResourceLocation grey = xpGrey();
			g.flush();
			com.mojang.blaze3d.systems.RenderSystem.setShaderColor(r, gg, b, 1f);
			if (grey != null) {
				if (fill >= w) {
					g.blit(grey, x, y, 0, 0, w - 1, XP_H, XP_W, XP_H);
					g.blit(grey, x + w - 1, y, XP_W - 1, 0, 1, XP_H, XP_W, XP_H);
				} else {
					g.blit(grey, x, y, 0, 0, fill, XP_H, XP_W, XP_H);
				}
			} else if (fill >= w) {
				g.blitSprite(XP_PROGRESS, XP_W, XP_H, 0, 0, x, y, w - 1, XP_H);
				g.blitSprite(XP_PROGRESS, XP_W, XP_H, XP_W - 1, 0, x + w - 1, y, 1, XP_H);
			} else {
				g.blitSprite(XP_PROGRESS, XP_W, XP_H, 0, 0, x, y, fill, XP_H);
			}
			g.flush();
			com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
		}
		for (float m : marks) {
			int nx = x + Math.round(w * m);
			g.fill(nx, y + 1, nx + 1, y + XP_H - 1, nx < x + fill ? 0xB0000000 : 0x70FFFFFF);
		}
	}

	/**
	 * The grey progress sprite: read once from the active resource pack's {@code textures/gui/sprites/hud/experience_bar_progress.png}; every
	 * pixel's brightness = its largest channel over the sprite's most common largest channel (the body), with the body at 0.8 (so the highlight keeps headroom), as
	 * grey with the alpha kept. Null (the green sprite is used, tinted) if the image can't be read.
	 */
	private static boolean grey0() {
		return xpGrey() != null;
	}

	private static net.minecraft.resources.ResourceLocation xpGrey() {
		if (xpGreyTried) {
			return xpGrey;
		}
		xpGreyTried = true;
		var mc = Minecraft.getInstance();
		var res = mc.getResourceManager().getResource(net.minecraft.resources.ResourceLocation.withDefaultNamespace("textures/gui/sprites/hud/experience_bar_progress.png"));
		if (res.isEmpty()) {
			return null;
		}
		try (var in = res.get().open(); var src = com.mojang.blaze3d.platform.NativeImage.read(in)) {
			int[] hist = new int[256];
			for (int y = 0; y < src.getHeight(); y++) {
				for (int x = 0; x < src.getWidth(); x++) {
					int c = src.getPixelRGBA(x, y); // ABGR
					if ((c >>> 24) > 0) {
						hist[Math.max(c & 0xFF, Math.max((c >> 8) & 0xFF, (c >> 16) & 0xFF))]++;
					}
				}
			}
			int body = 1;
			for (int i = 1; i < 256; i++) {
				if (hist[i] > hist[body]) {
					body = i;
				}
			}
			var out = new com.mojang.blaze3d.platform.NativeImage(src.getWidth(), src.getHeight(), true);
			for (int y = 0; y < src.getHeight(); y++) {
				for (int x = 0; x < src.getWidth(); x++) {
					int c = src.getPixelRGBA(x, y);
					int m = Math.max(c & 0xFF, Math.max((c >> 8) & 0xFF, (c >> 16) & 0xFF));
					int v = Math.min(255, Math.round(204f * m / (float) body)); // the body at 0.8: the highlight keeps its headroom
					v = Math.min(255, v);
					out.setPixelRGBA(x, y, (c & 0xFF000000) | (v << 16) | (v << 8) | v);
				}
			}
			xpGrey = mc.getTextureManager().register("projecthero_sentry_xp_grey", new net.minecraft.client.renderer.texture.DynamicTexture(out));
		} catch (Exception e) {
			xpGrey = null;
		}
		return xpGrey;
	}

	/** v0.17.7 (user: "Sentry: change his bars to meter style bars please"): every Sentry bar is the shared Meter. */
	private static final MutationMeters.Style BAR = MutationMeters.Style.METER;

	/** The Sun: a yellow Meter. */
	private static void sunLine(VanillaHud.Stack hud, SentryState s, long now, float partial) {
		float frac = Mth.clamp(s.sun / SentryConfig.SUN_MAX, 0f, 1f);
		hud.meter(Component.translatable("hud.projecthero.sentry.sun"), frac, 0xF5C518, String.valueOf(Math.round(s.sun)), 0xFFFFE14D, BAR);
	}

	/** The Void: a red Meter with its 50 / 75 / 90 thresholds marked; the number turns pink past 50 and red past 90. */
	private static void voidLine(VanillaHud.Stack hud, SentryState s, long now, float partial) {
		float frac = Mth.clamp(s.voidLevel / SentryConfig.VOID_MAX, 0f, 1f);
		int valueColour = s.voidLevel >= SentryConfig.VOID_DIMMING ? 0xFFFF5555 : s.voidLevel >= SentryConfig.VOID_WHISPERS ? 0xFFFF8A8A : VanillaHud.WHITE;
		Component label = Component.translatable("hud.projecthero.sentry.void");
		String value = String.valueOf(Math.round(s.voidLevel));
		if (!s.voidForm && s.voidLevel >= SentryConfig.VOID_WHISPERS) { // v0.18.11: what the Void tempts him with
			value += " +" + Math.round(((s.voidLevel >= SentryConfig.VOID_MISFIRE ? SentryConfig.TEMPT_DAMAGE_HIGH : SentryConfig.TEMPT_DAMAGE) - 1f) * 100f) + "%";
		}
		hud.meter(label, frac, 0xE23030, value, valueColour, BAR);
		MeterMarks.marks(hud, label, value, 0xFF1A0000, SentryConfig.VOID_WHISPERS / SentryConfig.VOID_MAX,
				SentryConfig.VOID_MISFIRE / SentryConfig.VOID_MAX, SentryConfig.VOID_DIMMING / SentryConfig.VOID_MAX);
	}

	/** The Void's thresholds over the view: veins from the edges (50+), a heartbeat of darkness (90+). */
	private static void thresholds(GuiGraphics g, Minecraft mc, SentryState s, float partial) {
		float v = s.voidLevel;
		if (v < SentryConfig.VOID_WHISPERS) {
			return;
		}
		int w = g.guiWidth();
		int h = g.guiHeight();
		long now = mc.level.getGameTime();
		float t = now + partial;
		float k = Mth.clamp((v - SentryConfig.VOID_WHISPERS) / (SentryConfig.VOID_MAX - SentryConfig.VOID_WHISPERS), 0f, 1f);
		// black veins creeping in from the edges: branching jagged lines, fixed per vein, growing with the Void
		int veins = 10 + Math.round(k * 14);
		int reach = Math.round(Math.min(w, h) * (0.10f + 0.30f * k));
		for (int i = 0; i < veins; i++) {
			long seed = i * 977L + 13L;
			int side = i % 4;
			float along = ((seed * 31L) % 1000L) / 1000f;
			int x = side == 0 ? 0 : side == 1 ? w - 1 : Math.round(along * w);
			int y = side == 2 ? 0 : side == 3 ? h - 1 : Math.round(along * h);
			int dx = side == 0 ? 1 : side == 1 ? -1 : 0;
			int dy = side == 2 ? 1 : side == 3 ? -1 : 0;
			int len = Math.round(reach * (0.5f + 0.5f * (((seed * 17L) % 100L) / 100f)) * (0.85f + 0.15f * Mth.sin(t * 0.05f + i)));
			int thick = v >= SentryConfig.VOID_MISFIRE ? 3 : 2;
			for (int j = 0; j < len; j += 2) {
				int wob = Math.round(Mth.sin(j * 0.18f + i * 1.7f) * 4f);
				int px = x + dx * j + (dx == 0 ? wob : 0);
				int py = y + dy * j + (dy == 0 ? wob : 0);
				int a = (int) (200 * (1f - j / (float) Math.max(1, len)));
				int tw = Math.max(1, Math.round(thick * (1f - j / (float) Math.max(1, len))));
				g.fill(px, py, px + tw, py + tw, (a << 24) | 0x080410);
				if (j == len / 2 && v >= SentryConfig.VOID_MISFIRE) {
					// a branch
					for (int b = 0; b < len / 3; b += 2) {
						int bx = px + (dx == 0 ? b / 2 : dx * b);
						int bys = py + (dy == 0 ? b / 2 : dy * b);
						g.fill(bx, bys, bx + 1, bys + 1, ((a / 2) << 24) | 0x080410);
					}
				}
			}
		}
		if (v >= SentryConfig.VOID_DIMMING) {
			// the heartbeat: two quick pulses, a pause
			float beat = (t % 24f) / 24f;
			float pulse = beat < 0.12f ? beat / 0.12f : beat < 0.24f ? 1f - (beat - 0.12f) / 0.12f
					: beat < 0.34f ? (beat - 0.24f) / 0.10f * 0.7f : beat < 0.46f ? 0.7f - (beat - 0.34f) / 0.12f * 0.7f : 0f;
			int a = (int) (90 * pulse);
			if (a > 0) {
				int band = Math.min(w, h) / 5;
				g.fillGradient(0, 0, w, band, (a << 24) | 0x05000A, 0x0005000A);
				g.fillGradient(0, h - band, w, h, 0x0005000A, (a << 24) | 0x05000A);
			}
		}
	}
}
