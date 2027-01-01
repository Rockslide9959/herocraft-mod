package com.projecthero.mod.client.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.lwjgl.glfw.GLFW;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.hero.visual.MutationMeters;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.ability.IronManAbilities;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.ui.IronManUiLayout;
import com.projecthero.mod.ironman.ui.IronManUiLayout.Rect;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;

/**
 * The Iron Man helmet HUD (v0.14.21 redesign; spec sections 29 / 34, "changes 8" onwards).
 *
 * <ul>
 *   <li><b>Visor</b> (v0.17.7, user picked concept "A - JARVIS visor (movie look)") -- while the faceplate is closed: curved
 *       dark visor edges top / bottom with a faint cyan rim, thin cyan side arcs, the curved telemetry strip across the top
 *       (ALT, heading, SPD; clock and X / Z when they fit) and a minimal centre reticle ({@link IronManVisorHud}). Mark I: its
 *       heavier amber eye-slit band.</li>
 *   <li><b>Top-left</b> (v0.17.7 user) -- a live paper doll of the player in a holographic frame, the worn suit's name, Meter
 *       bars "[bar] Integrity (82%)" / "[bar] Reactor (64%)", the Hulkbuster's six parts, dim notes (exact values, absorb,
 *       regen), then the status pills (CRITICAL / BROWNOUT / LOW POWER, mob highlight, weapon-wheel binding, blades, entity
 *       scan, missiles ready, Protocol Phoenix cooldown, VISOR OPEN). Stays with the faceplate open.</li>
 *   <li><b>Bottom-right</b> (v0.17.3, user: "I really like the Minecraft-style HUD and ability keybinds ... apply this to all
 *       the powers") -- the shared Minecraft-style column ({@link VanillaHud.Stack}): the six keys (R G Z X C V, read from
 *       the worn suit's {@code abilityInSlot()}, each with its item icon) and the Meter bars that matter right now (AIR, HEAT,
 *       HEAT SINK, FLIGHT burst, OVERLOAD, WRIST LASER, MISSILE reload) with their words after the bar, the Mark II ceiling
 *       warning. Hold Left Alt for the move list.</li>
 *   <li><b>Target scanner</b> -- a holographic reticle on the target and a threat card beside the crosshair.</li>
 *   <li>Unarmoured Tony Stark: the CALL ARMOUR chip and the Phoenix timer.</li>
 * </ul>
 * Mark I keeps its stripped-down retro HUD ({@code minimalHud}): amber cells, no telemetry / chips except its own
 * mob-highlight timer and the flamethrower heat. Every value comes from the synced {@link TonyStarkState}.
 */
public final class IronManHud {
	/** Cooldown sweep bookkeeping: key -> {readyAt, remaining when first seen}. */
	private static final Map<String, long[]> CD_SEEN = new HashMap<>();
	/** v0.17.7 round 3: the Mk III Oil bar's colour (a dark oil amber). */
	private static final int OIL_COLOUR = 0xFFB08A48;
	/** v0.17.7 (user) Mk VII Absorb Meter. */
	private static final int ABSORB_COLOUR = 0xFF8FD8FF;
	/** v0.17.7 (user) the unified kit: the Energy Shield / charge Meter colour (arc-reactor cyan). */
	private static final int SHIELD_COLOUR = 0xFF5FD8FF;
	/** v0.17.7 (user) Mk IX: the skin's pink-red (White-Hot). */
	private static final int MK9_PINK = 0xFFFF6A80;

	/** v0.18.11: what the suit's own HUD takes along the top edge: the block on the left, the heading strip / boss bars in the middle. */
	public record TopEdge(int blockRight, int blockBottom, int stripBottom) {
	}

	private static TopEdge edge, edgeNow;

	private static int under = -1, underNow = -1;

	/** The y under everything in the suit's top-left block (its pills too), or -1 with no suit HUD on the screen. */
	public static int underBlock() {
		return under;
	}

	/** The top edge as it was drawn last, or null with no suit HUD on the screen. */
	public static TopEdge topEdge() {
		return edge;
	}

	private IronManHud() {
	}

	/**
	 * v0.17.7 (user: "if helmet is destroyed make it so that the HUD flickers instead of full on disappears"): a Hulkbuster with its
	 * head piece destroyed or ejected draws the HUD through {@link HudGlitch} -- cut-outs, a sideways jitter, scanlines and static. It is
	 * read from the worn chestplate every frame, so it comes back the moment a new head docks (also after a relog or a respawn).
	 */
	public static void render(GuiGraphics g, DeltaTracker delta) {
		Player pl = Minecraft.getInstance().player;
		if (pl != null && !Minecraft.getInstance().options.hideGui && (com.projecthero.mod.ironman.HulkbusterParts.wearing(pl)
				&& !com.projecthero.mod.ironman.HulkbusterParts.helmetWorks(pl) || com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.blind(pl))) {
			long ms = net.minecraft.Util.getMillis();
			if (HudGlitch.cut(ms)) {
				HudGlitch.overlay(g, ms, true);
				return;
			}
			g.pose().pushPose();
			g.pose().translate(HudGlitch.jitter(ms), 0f, 0f);
			drawHud(g, delta);
			g.pose().popPose();
			HudGlitch.overlay(g, ms, false);
			return;
		}
		drawHud(g, delta);
	}

	private static void drawHud(GuiGraphics g, DeltaTracker delta) {
		edgeNow = null;
		underNow = -1;
		HudFlyIn.begin(); // v0.18.11: only this HUD's parts fly in after a suit-up
		try {
			renderHud(g, delta);
		} finally {
			HudFlyIn.end();
		}
		edge = edgeNow;
		under = underNow;
	}

	/** v0.18.11: with the Extremis virus and no suit on: what N does, and the inner suit's two keys. */
	private static int extremisLines(GuiGraphics g, Font font, Player p, TonyStarkState state, long now, int x, int y, int w) {
		if (!com.projecthero.mod.ironman.extremis.Extremis.active(p)) {
			return IronManGui.chips(g, font, x, y, w, Component.translatable("message.projecthero.extremis.cut"), 0xFFFF7A5A);
		}
		Component n = ModKeyBindings.MAX_STEEL_TRANSFORM.getTranslatedKeyMessage();
		boolean out = com.projecthero.mod.ironman.extremis.Undersheath.out(p);
		if (out) {
			String[] ids = { com.projecthero.mod.ironman.extremis.Undersheath.BLAST, com.projecthero.mod.ironman.extremis.Undersheath.DASH_KEY };
			Component[] keys = { ModKeyBindings.ABILITY_1.getTranslatedKeyMessage(), ModKeyBindings.ABILITY_3.getTranslatedKeyMessage() };
			for (int i = 0; i < 2; i++) {
				Long ready = state.abilityReadyAt.get(com.projecthero.mod.ironman.extremis.Extremis.SUIT + "/" + ids[i]);
				y = IronManGui.chips(g, font, x, y, w, Component.translatable("hud.projecthero.extremis." + ids[i], keys[i]), ready != null && ready > now ? 0xFF7A8494 : 0xFFFFC850);
			}
		}
		if (out) {
			y = IronManGui.chips(g, font, x, y, w, Component.translatable("hud.projecthero.extremis.air_jump", Minecraft.getInstance().options.keyJump.getTranslatedKeyMessage()), 0xFFFFC850);
		}
		y = IronManGui.chips(g, font, x, y, w, Component.translatable("hud.projecthero.extremis.tap_" + (out ? "in" : "out"), n), IronManGui.CYAN);
		return IronManGui.chips(g, font, x, y, w, Component.translatable("hud.projecthero.extremis.hold", n), IronManGui.CYAN);
	}

	private static void renderHud(GuiGraphics g, DeltaTracker delta) {
		// v0.17.5 (user): a Secondary power with the keys (Power Armour, Falcon gear, the Symbiote suit over a Primary) owns the HUD
		if (com.projecthero.mod.client.gui.VanillaHud.secondaryOwnsHud()) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		Player player = client.player;
		if (player == null || client.options.hideGui || com.projecthero.mod.client.ironman.IronManDroneClient.piloting() // (the other suit's own panel)
				|| com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterBuildView.helmetDark(player)
				|| com.projecthero.mod.client.ironman.hulkbuster1.WorkshopView.dark(player)) { // v0.18.11: no suit HUD before its eyes are lit
			return;
		}
		TonyStarkState state = player.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		if (state == null || !state.hasPower) {
			return;
		}
		Font font = client.font;
		long now = client.level != null ? client.level.getGameTime() : 0L;
		int x = IronManUiLayout.rightColumnX(g.guiWidth()); // v0.16.7 (user): the HUD is on the left; this column (strip, meters, chips) is top-right
		int w = IronManUiLayout.HUD_W;

		ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
		if (!(helmet.getItem() instanceof IronManArmorItem helmetPiece)) {
			// no helmet: one of the wearer's suits standing somewhere, and what H would do now (v0.18.11: the small panel)
			int y = com.projecthero.mod.client.ironman.SentryPanel.render(g, font, (net.minecraft.client.player.LocalPlayer) player);
			if (!wearingAnyIronMan(player) && com.projecthero.mod.ironman.extremis.Extremis.has(player)) {
				extremisLines(g, font, player, state, now, x, SquadLocatorBarHud.clear(g.guiWidth(), x, y, w), w);
			}
			return;
		}
		String suitId = helmetPiece.suitId();
		IronManSuit suit = IronManSuits.byId(suitId);
		if (suit == null) {
			return;
		}
		if (HudFlyIn.waiting((net.minecraft.client.player.LocalPlayer) player)) {
			return; // v0.18.11: a suit-up is not done yet; the HUD flies in once the helmet lights up
		}
		HudFlyIn.piece(g, HudFlyIn.Piece.SIDE, 0, g.guiWidth() - 100, 6, 96, 24, false, () -> HulkbusterUplinkHud.render(g, font, player)); // v0.17.7 (user): the Hulkbuster Uplink line, top right (not inside the Hulkbuster)
		if (com.projecthero.mod.ironman.gantry.StarkGantryFloorBlockEntity.visorDark(player)) {
			// v0.15.15, explicit user request: on a Stark Gantry the HUD goes off the moment the arms lift the faceplate
			// away (and comes on once it is fitted) -- the display lives in the faceplate, not the helmet
			return;
		}

		// v0.16.1 comic rework: no suit energy -- integrity is THE bar; at 0 the suit is disabled and the visor goes dark
		float maxIntegrity = IronManEnergy.maxIntegrity(suitId);
		float integrity = state.suitIntegrity.getOrDefault(suitId, maxIntegrity);
		float integrityFrac = IronManUiLayout.clamp01(integrity / maxIntegrity);
		boolean overloaded = state.overloadUntil > now;
		boolean nanotech = com.projecthero.mod.ironman.suit.EraFour.nano(suitId); // v0.18.11: an empty nanotech suit is not disabled, it has one hand left
		boolean disabled = integrity <= 0.001f && !nanotech;
		boolean offline = disabled || overloaded || state.brownout.contains(suitId); // v0.16.7: an Era I brownout too

		// v0.11.12, explicit user request: Mark 1's HUD is deliberately stripped down to ENERGY, INTEGRITY, the
		// ability list and its own mob-highlight duration -- no altitude, speed, clock, target readout or Phoenix.
		boolean minimalHud = "mark_1".equals(suitId);
		if (com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.cloaked(player)) {
			// v0.17.7 (user): the Mk V's Cloak -- no visor, telemetry, paper doll or scanner; one chip with how much the cloak can
			// still take, and the keys
			float left = Math.max(0f, com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.BREAK_DAMAGE
					- com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.taken(player));
			String chip = Component.translatable("hud.projecthero.ironman.e1mk5.cloaked_chip", (int) Math.ceil(left),
					(int) com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.BREAK_DAMAGE).getString();
			if (font.width(chip) > w - 8) {
				chip = font.plainSubstrByWidth(chip, w - 8); // never sprawl past the chip
			}
			String words = chip;
			int cy = SquadLocatorBarHud.clear(g.guiWidth(), x, IronManUiLayout.HUD_Y, w);
			HudFlyIn.lids(g, IronManGui.CYAN);
			HudFlyIn.piece(g, HudFlyIn.Piece.SIDE, 1, x, cy, w, 11, false, () -> IronManGui.chip(g, font, x, cy, w, words, IronManGui.CYAN));
			column(g, font, player, state, suit, suitId, now, minimalHud, offline, overloaded);
			return;
		}
		boolean visorClosed = !player.getAttachedOrElse(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false)
				&& !com.projecthero.mod.client.ironman.extremis.ExtremisSuitUp.visorOff(player) && !com.projecthero.mod.client.ironman.nano.NanoView.visorOff(player) && !com.projecthero.mod.client.ironman.nanite.NaniteView.visorOff(player)
				&& com.projecthero.mod.client.ironman.IronManFoldingHelmetClient.sealed(player); // v0.18.11: a folding helmet lights up once it is shut
		if (visorClosed && disabled) {
			// v0.16.1: a disabled suit -- the visor is dark, only the failure readout flickers through
			HudFlyIn.stop();
			darkVisor(g, font, now, minimalHud);
			com.projecthero.mod.client.ironman.IronManBattleDamage.renderVisorCracks(g, 0f, minimalHud);
			return;
		}
		// v0.17.7 (user picked concept "A - JARVIS visor (movie look)"): curved visor edges, the curved telemetry strip across the
		// top, a minimal centre reticle and the target card -- only while the faceplate is closed. Faceplate open: no visor, but
		// the top-left block and the keys stay (it used to blank the whole HUD behind a "visor up" chip).
		int bossBars = IronManVisorHud.bossBars(client);
		if (visorClosed) {
			int light = minimalHud ? IronManGui.AMBER : IronManGui.CYAN;
			HudFlyIn.lids(g, light); // v0.18.11: after a suit-up it is dark first, and the view opens
			if (minimalHud) {
				HudFlyIn.fade(g, 0.35f, 0.5f, () -> retroVisor(g)); // Mark I keeps its heavier amber eye-slit band
			} else {
				IronManVisorHud.visorArcs(g, offline, now, true);
			}
			HudFlyIn.stage(g, player, light, minimalHud); // v0.18.12: the rings and scales that are only there while it starts
			HudFlyIn.fade(g, 0.95f, 0.6f, () -> com.projecthero.mod.client.ironman.IronManBattleDamage.renderVisorCracks(g,
					com.projecthero.mod.client.ironman.nanite.NaniteView.damageShare(suitId, integrityFrac), minimalHud)); // v0.14.29 agent F
			if (!minimalHud) {
				HudFlyIn.piece(g, HudFlyIn.Piece.RETICLE, 0, g.guiWidth() / 2f - 20, g.guiHeight() / 2f - 20, 40, 40, false,
						() -> IronManVisorHud.reticle(g, offline, now));
			}
		}

		// ---- top-left: the paper doll, the suit's name, "[bar] Integrity (82%)" / "[bar] Reactor (64%)", the notes, the pills
		// (and the telemetry strip, which shares the top edge with it)
		topLeft(g, font, client, player, state, suit, suitId, now, minimalHud, offline, visorClosed, integrity, maxIntegrity, bossBars);
		if (visorClosed) {
			HudFlyIn.fade(g, 2.6f, 0.3f, () -> boostTag(g, font, player, state, suit, now));
		}

		// ---- the target scanner (Mark II+, visor closed): v0.16.7 (user) holographic reticle + threat card
		boolean hbBlind = com.projecthero.mod.ironman.HulkbusterParts.SUIT_ID.equals(suit.id())
				&& com.projecthero.mod.ironman.HulkbusterParts.broken(com.projecthero.mod.ironman.HulkbusterParts.of(player)[0])
				|| com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.blind(player); // v0.18.11
		// v0.16.7 (user): a Hulkbuster with its head broken has no targeting HUD
		if (!minimalHud && visorClosed && !hbBlind && !MoveListOverlay.held()) { // the Left-Alt move list takes the space while held
			HudFlyIn.piece(g, HudFlyIn.Piece.CARD, 0, g.guiWidth() / 2f + 24, g.guiHeight() / 2f - 40, 150, 80, false,
					() -> com.projecthero.mod.client.ironman.IronManTargetScanner.renderPanel(g, font, player, suit, delta.getGameTimeDeltaPartialTick(false)));
		}

		column(g, font, player, state, suit, suitId, now, minimalHud, offline, overloaded);
	}

	/**
	 * v0.17.7 (user: "have the integrity and reactor on the top left also with which armour is being worn, have those bars be
	 * meter style bars, make them slightly long and also tell the player what it is after the bar ... have a paper doll view
	 * of the player in the top left aswell"): builds the block's rows, notes and pills and hands them to
	 * {@link IronManVisorHud#topLeft}.
	 */
	private static void topLeft(GuiGraphics g, Font font, Minecraft client, Player player, TonyStarkState state, IronManSuit suit, String suitId,
			long now, boolean retro, boolean offline, boolean visorClosed, float integrity, float maxIntegrity, int bossBars) {
		int label = retro ? IronManGui.AMBER : IronManGui.TEXT;
		boolean reactor = suit.hasReactor();
		float iFrac = IronManUiLayout.clamp01(integrity / Math.max(1f, maxIntegrity));
		float cap = Math.max(1f, IronManEnergy.capacity(player, suit.id())); // v0.17.7: + Helium-3 Reactor Cells
		float en = reactor ? Math.max(0f, Math.min(cap, state.suitEnergy.getOrDefault(suit.id(), cap))) : 0f;
		float eFrac = en / cap;
		boolean brownout = state.brownout.contains(suit.id());
		boolean low = reactor && !brownout && eFrac < IronManEnergy.LOW_POWER;
		boolean critical = iFrac < 0.35f;
		boolean blink = (now % 20) < 12;

		List<IronManVisorHud.Row> rows = new ArrayList<>();
		int iColour = IronManVisorHud.integrityColour(iFrac, retro);
		if (com.projecthero.mod.ironman.suit.EraFour.nano(suitId)) { // v0.18.11 Era IV: what the body has, and lighter behind it what is out in a weapon or a shield
			float body = com.projecthero.mod.ironman.nanite.Nanites.freeShare(state, suitId);
			int nColour = IronManVisorHud.integrityColour(body, false);
			rows.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.nanites"), pctText(body), body, nColour, label,
					body < com.projecthero.mod.ironman.nanite.Nanites.BARE && !blink ? 0xFFFF9090 : nColour, iFrac));
		} else {
		rows.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.integrity"), pctText(iFrac), iFrac, iColour,
				label, critical && !blink ? 0xFFFF9090 : iColour));
		}
		if (reactor) {
			int eColour = brownout ? ((now / 6) % 2 == 0 ? IronManGui.RED : 0xFF601010) : low ? IronManGui.ORANGE
					: retro ? IronManGui.AMBER : IronManGui.GOLD;
			rows.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.reactor"), pctText(eFrac), eFrac, eColour,
					label, brownout ? IronManGui.RED : eColour));
		}
		// v0.17.7 (user: "Add a heat bar to the suit ... only make the bar show up [when it has heat]"): the Mk I's Heat, a third
		// Meter row only while it is above 0 (amber, orange from 60%, red from 85%, blinking red while overheated)
		boolean mk1 = com.projecthero.mod.ironman.ability.era1.EraOneMk1Heat.SUIT.equals(suitId);
		boolean overheated = mk1 && com.projecthero.mod.ironman.ability.era1.EraOneMk1Heat.overheated(state);
		if (mk1 && com.projecthero.mod.ironman.ability.era1.EraOneMk1Heat.showsBar(state.flamethrowerHeat)) {
			float hFrac = IronManUiLayout.clamp01(state.flamethrowerHeat / com.projecthero.mod.ironman.ability.era1.EraOneMk1Heat.MAX);
			int hColour = overheated ? ((now / 6) % 2 == 0 ? IronManGui.RED : 0xFF601010) : hFrac >= 0.85f ? IronManGui.RED
					: hFrac >= 0.6f ? IronManGui.ORANGE : IronManGui.AMBER;
			rows.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.heat"), pctText(hFrac), hFrac, hColour, label,
					overheated ? IronManGui.RED : hColour));
		}
		// v0.17.7 round 3 (user: "player has oil reserves in this armour, max 100"): the Mk III's Oil, a Meter row under Reactor
		// only while the reserve is below full (oil amber, red under 15%)
		// v0.17.7 (user) the unified kit: every suit with the Oil Slick on its wheel shares the reserve
		if (com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(suitId) != null
				&& com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(suitId).has(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_OIL)) {
			float oil = com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.oilSynced(state);
			if (oil < com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.OIL_MAX) {
				float oFrac = IronManUiLayout.clamp01(oil / com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.OIL_MAX);
				int oColour = oFrac < 0.15f ? IronManGui.RED : OIL_COLOUR;
				rows.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.oil"), pctText(oFrac), oFrac, oColour, label,
						oColour));
			}
		}

		// v0.18.11 Mk XVIII: the spare metal its Hulkbuster Form and Cannon Arms are made of, always shown in the suit
		boolean endoSym = com.projecthero.mod.ironman.endosym.EndoSymSuit.SUIT.equals(suitId);
		var living = com.projecthero.mod.ironman.endosym.EndoSymState.of(player);
		if (endoSym) {
			float mFrac = IronManUiLayout.clamp01(living.metal() / 100f);
			int mColour = living.metal() < com.projecthero.mod.ironman.ability.era1.EndoSymMoves.BUSTER_NEEDS ? IronManGui.TEXT_DIM : 0xFFB8C8DC;
			rows.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.spare_metal"), metalText(player.getId(), living.metal()), mFrac,
					mColour, label, metalGained > 0 ? METAL_GAIN_COLOUR : mColour));
		}

		// v0.17.7 (user) Mk VII Silver Centurion: the Absorb Meter (energy damage its passive / shield blocked, max 50 -- Shift+G fires it
		// as the Energy Redirect), always shown in the suit, ice blue, pulsing white when full
		if (com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SUIT.equals(suitId)) {
			float ab = com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.absorbSynced(state);
			float aFrac = IronManUiLayout.clamp01(ab / com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.ABSORB_MAX);
			int aColour = aFrac >= 0.999f && blink ? 0xFFFFFFFF : ABSORB_COLOUR;
			rows.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.absorb"),
					String.valueOf(Math.round(ab)), aFrac, aColour, label, aColour));
		}

		// v0.17.7 (user-approved) Mk IX Inferno: the Heat Meter under Reactor, always shown in the suit -- amber, orange from 50%, red
		// from 85%; WHITE-HOT: a pulsing white-pink bar draining over its 10 s with the seconds left; OVERHEAT: blinking red with the
		// lockout's seconds
		if (com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.SUIT.equals(suitId)) {
			long wh = com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.whiteHotUntil(state) - now;
			long oh = com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.overheatUntil(state) - now;
			float heat = com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.syncedHeat(player);
			float hFrac = IronManUiLayout.clamp01(heat / com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.HEAT_MAX);
			String hText;
			int hColour;
			if (wh > 0L) {
				hFrac = IronManUiLayout.clamp01(wh / (float) com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.WHITE_HOT_TICKS);
				hText = IronManUiLayout.secs(wh);
				hColour = (now / 4) % 2 == 0 ? 0xFFFFFFFF : MK9_PINK;
			} else if (oh > 0L) {
				hFrac = IronManUiLayout.clamp01(oh / (float) com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.OVERHEAT_TICKS);
				hText = IronManUiLayout.secs(oh);
				hColour = (now / 6) % 2 == 0 ? IronManGui.RED : 0xFF601010;
			} else {
				hText = pctText(hFrac);
				hColour = hFrac >= 0.85f ? IronManGui.RED : hFrac >= 0.5f ? IronManGui.ORANGE : IronManGui.AMBER;
			}
			rows.add(new IronManVisorHud.Row(Component.translatable(wh > 0L ? "hud.projecthero.vanilla.ironman.e2mk9.white_hot"
					: oh > 0L ? "hud.projecthero.vanilla.ironman.e2mk9.overheat" : "hud.projecthero.vanilla.ironman.heat"),
					hText, hFrac, hColour, label, hColour));
		}

		// v0.17.7 (user) the unified kit: the Unibeam / Wrist Lasers VENT (shown while above 0: yellow -> orange -> red, blinking red while
		// locked until it is all expelled), the Energy SHIELD's durability (shown while up, damaged or broken), the charge of both palms
		// (hold R) and the Unibeam's 1 s charge
		var aSpec = com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(suitId);
		// v0.17.7 (user): the Mk IX's energy accents are its repulsors' pink-red
		final int energyColour = com.projecthero.mod.ironman.ability.era1.IronManArmoury.pink(suitId) ? 0xFFFF5A6A : SHIELD_COLOUR;
		if (aSpec != null) {
			float vent = com.projecthero.mod.ironman.ability.era1.IronManArmoury.ventSynced(state, suitId);
			boolean vLock = com.projecthero.mod.ironman.ability.era1.IronManArmoury.ventLockedSynced(state, suitId);
			if (vent > 0f || vLock) {
				float vFrac = IronManUiLayout.clamp01(vent / com.projecthero.mod.ironman.ability.era1.ArmourySpec.VENT_MAX);
				int vColour = vLock ? ((now / 6) % 2 == 0 ? IronManGui.RED : 0xFF601010) : vFrac > 0.8f ? IronManGui.RED
						: vFrac > 0.5f ? IronManGui.ORANGE : 0xFFFFC23C;
				rows.add(new IronManVisorHud.Row(Component.translatable(vLock ? "hud.projecthero.vanilla.ironman.armoury.vent_locked"
						: "hud.projecthero.vanilla.ironman.armoury.vent"), Math.round(vent) + "", vFrac, vColour, label, vColour));
			}
			if (aSpec.shieldMax() > 0f && aSpec.has(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_SHIELD)) {
				float hp = com.projecthero.mod.ironman.ability.era1.IronManArmoury.shieldSynced(state, suitId);
				long broken = com.projecthero.mod.ironman.ability.era1.IronManArmoury.shieldBrokenSynced(state, suitId) - now;
				boolean up = com.projecthero.mod.ironman.ability.era1.IronManArmoury.shieldUpSynced(state, suitId);
				if (up || broken > 0L || hp < aSpec.shieldMax() - 0.5f) {
					float sFrac = broken > 0L ? 1f - IronManUiLayout.clamp01(broken / (float) com.projecthero.mod.ironman.ability.era1.ArmourySpec.SHIELD_BROKEN_TICKS)
							: IronManUiLayout.clamp01(hp / aSpec.shieldMax());
					int sColour = broken > 0L ? 0xFF7A3030 : sFrac < 0.34f ? IronManGui.RED : sFrac < 0.67f ? IronManGui.AMBER : energyColour;
					rows.add(new IronManVisorHud.Row(Component.translatable(broken > 0L ? "hud.projecthero.vanilla.ironman.armoury.shield_broken"
							: "hud.projecthero.vanilla.ironman.armoury.shield"), broken > 0L ? IronManUiLayout.secs(broken) : Math.round(hp) + "",
							sFrac, sColour, label, sColour));
				}
			}
			long charge = com.projecthero.mod.ironman.ability.era1.IronManArmoury.chargeSynced(state, suitId);
			if (charge > 0L && charge <= now) {
				float cFrac = IronManUiLayout.clamp01((now - charge) / (float) com.projecthero.mod.ironman.ability.era1.ArmourySpec.CHARGE_FULL_TICKS);
				int cColour = cFrac >= 0.999f && blink ? 0xFFFFFFFF : energyColour;
				rows.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.armoury.charge"), pctText(cFrac), cFrac,
						cColour, label, cColour));
			}
			long ub = com.projecthero.mod.ironman.ability.era1.IronManArmoury.unibeamChargeSynced(state, suitId);
			if (ub > 0L && ub <= now && com.projecthero.mod.ironman.ability.era1.IronManArmoury.unibeamFireSynced(state, suitId) == 0L) {
				float uFrac = IronManUiLayout.clamp01((now - ub) / (float) com.projecthero.mod.ironman.ability.era1.ArmourySpec.UNIBEAM_CHARGE_TICKS);
				int uColour = com.projecthero.mod.ironman.ability.era1.IronManArmoury.pink(suitId) ? 0xFFFF5A6A : 0xFFBFEFFF;
				rows.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.armoury.unibeam"), pctText(uFrac), uFrac,
						uColour, label, uColour));
			}
		}

		// v0.18.11 (user) Mk XIV Legion Command: a row for each suit in the squad -- what it does, its charge, red when it is nearly broken
		if (com.projecthero.mod.ironman.ability.era1.EraThreeLegion.SUIT.equals(suitId)) {
			var roster = player.getAttached(ModAttachments.LEGION_ROSTER);
			if (roster != null) {
				for (var mate : roster.mates()) {
					IronManSuit led = IronManSuits.byId(mate.suitId());
					boolean hurt = mate.integrity() < 30, coming = mate.state() == 0;
					int mColour = hurt ? IronManGui.RED : mate.charge() < 20 ? IronManGui.ORANGE : coming ? IronManGui.TEXT_DIM : IronManGui.CYAN;
					rows.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.ironman.e3mk15.squad." + mate.state(),
							led == null ? mate.suitId() : Component.translatable("projecthero.ironman.suit." + led.id() + ".short")),
							mate.charge() + "%", mate.charge() / 100f, mColour, label, mColour));
				}
			}
		}

		// ---- notes: exact values, the absorb share, the reactor's regen
		List<VanillaHud.Tag> notes = new ArrayList<>();
		int dim = retro ? IronManGui.AMBER_DIM : IronManGui.TEXT_DIM;
		notes.add(new VanillaHud.Tag(Component.translatable(com.projecthero.mod.ironman.suit.EraFour.nano(suitId) ? "hud.projecthero.vanilla.ironman.nanites_exact" : "hud.projecthero.vanilla.ironman.integrity_exact", Math.round(integrity),
				Math.round(maxIntegrity)).getString(), dim));
		if (reactor) {
			notes.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.vanilla.ironman.reactor_exact", Math.round(en), Math.round(cap))
					.getString(), dim));
		}
		if (endoSym && living.tuned() > 0) {
			notes.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.vanilla.ironman.tuned_to", Component.translatable("hud.projecthero.ironman.endo_sym.kind."
					+ com.projecthero.mod.ironman.ability.era1.EndoSymMoves.kindName(living.tuned()))).getString(), IronManGui.CYAN));
		}
		// v0.18.11 (user): what C does while looking up, lit when it would do it now
		if (com.projecthero.mod.ironman.ability.era1.EraThreeLegion.SUIT.equals(suitId)) {
			var squad = player.getAttached(ModAttachments.LEGION_ROSTER);
			if (squad != null && squad.up() > 0) {
				boolean up = player.getXRot() <= com.projecthero.mod.ironman.ability.era1.EraThreeLegion.ORDER_UP_PITCH;
				notes.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ironman.e3mk15.up." + squad.up(),
						keyLabel(5), squad.count()).getString(), up ? IronManGui.CYAN : dim));
			}
		}
		// v0.17.7 (user, with a screenshot of "abs 15%": "remove that for all armour huds"): no absorb share on any suit's HUD
		if (reactor && !brownout && !low) {
			// v0.17.7 (user: "remove the +whatever from every HUD please and the gantry +50 ... from every iron man armour HUD"): the
			// reactor's regen ("+1/s") and the gantry's charge ("Gantry +50/s") are no longer shown
		}

		// ---- the status pills (the old chips)
		List<VanillaHud.Tag> pills = new ArrayList<>();
		// v0.18.11 (user): what the suit spares its wearer right now, apart from the integrity it loses itself
		var resists = player.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE);
		int spares = offline ? 0 : !suit.mirrorsDamage() && com.projecthero.mod.ironman.IronManArmor.wearingFullSuit(player, suitId) ? 100
				: resists == null ? 0 : com.projecthero.mod.ironman.suit.SuitDefence.percent(resists.getAmplifier() + 1);
		if (spares > 0) {
			pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ironman.mitigation", spares).getString(), IronManGui.CYAN));
		}
		if (critical && !offline) {
			pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ironman.status.critical").getString(),
					blink ? IronManGui.RED : 0xFFFF9090));
		}
		if (brownout) {
			pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ironman.status.brownout").getString(),
					(now / 10) % 2 == 0 ? IronManGui.RED : 0xFFFF9090));
		} else if (low) {
			pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ironman.status.low_power").getString(), IronManGui.GOLD));
		}
		if (overheated) {
			pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ironman.status.overheated").getString(),
					(now / 10) % 2 == 0 ? IronManGui.RED : 0xFFFF9090));
		}
		// v0.17.7 (user) Mk IX: a WHITE-HOT pill while it lasts (fire moves x1.5), an OVERHEAT pill through the lockout
		if (com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.SUIT.equals(suitId)) {
			if (com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.whiteHotUntil(state) > now) {
				pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ironman.e2mk9.white_hot_tag").getString(),
						blink ? 0xFFFFFFFF : MK9_PINK));
			} else if (com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.overheatUntil(state) > now) {
				pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ironman.status.overheated").getString(),
						(now / 10) % 2 == 0 ? IronManGui.RED : 0xFFFF9090));
			}
		}
		// v0.17.7 (user) Mk VIII Solar Cells: a sun marker while they charge at the sunlight rate (x2)
		if (com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.solarOn(player)) {
			pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ironman.e2mk8.solar_tag").getString(), IronManGui.GOLD));
		}
		if (!visorClosed && !com.projecthero.mod.client.ironman.extremis.ExtremisSuitUp.active(player)) {
			pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ironman.chip.visor_open").getString(), IronManGui.TEXT_DIM));
		}
		if (hasAbility(suit, IronManAbilities.MOB_HIGHLIGHT_TOGGLE)) {
			boolean on = player.getAttachedOrElse(ModAttachments.IRON_MAN_HIGHLIGHT_ON, false); // v0.15.4: wearer-only sync
			String t = Component.translatable(on ? "hud.projecthero.ironman.chip.highlight_on"
					: "hud.projecthero.ironman.chip.highlight_off").getString();
			if (on && retro) {
				long until = IronManAbilities.mark1MobHighlightUntil(state, suitId);
				if (until > now) {
					t += " " + IronManUiLayout.secs(until - now);
				}
			}
			pills.add(new VanillaHud.Tag(t, on ? (retro ? IronManGui.AMBER : IronManGui.GREEN) : IronManGui.TEXT_DIM));
		}
		if (!retro) {
			if (suit.passiveHighlightRange() > 0.0) {
				pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ironman.chip.scan", (int) suit.passiveHighlightRange()).getString(),
						IronManGui.TEXT_DIM));
			}
			if (suit.hasWeaponWheel()) {
				pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ironman.chip.wheel",
						Component.translatable("hud.projecthero.ironman.ability." + state.weaponWheelChoice)).getString(), IronManGui.GOLD));
			}
			if (player.getAttachedOrElse(ModAttachments.IRON_MAN_BLADES, false)) {
				pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ironman.chip.blades").getString(), IronManGui.CYAN));
			}
			if (suit.missileCount() > 0 && !com.projecthero.mod.ironman.ability.IronManMark3.isKitSuit(suitId)
					&& !com.projecthero.mod.ironman.ability.IronManMark6.isKitSuit(suitId)) {
				Long readyAt = state.abilityReadyAt.get(suitId + "/" + IronManAbilities.MICRO_MISSILES);
				if (readyAt == null || readyAt <= now) {
					pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ironman.missiles", suit.missileCount()).getString(),
							IronManGui.GOLD));
				}
			}
		}

		boolean hulkbuster = com.projecthero.mod.ironman.HulkbusterParts.SUIT_ID.equals(suit.id());
		boolean parts = com.projecthero.mod.ironman.HulkbusterHealth.worn(player) != null; // v0.18.11: six parts that can break
		Component name = Component.translatable(suit.nameKey());

		// ---- sharing the top edge: the telemetry strip (visor closed, Mark II+) keeps clear of the block, and on a screen too
		// narrow for the block beside the boss bars the block moves down under them (the strip is then left off)
		int sw = g.guiWidth();
		int infoX = IronManUiLayout.HUD_X + IronManUiLayout.VISOR_DOLL_W + IronManUiLayout.VISOR_GAP;
		int textW = IronManVisorHud.rowsTextWidth(font, rows);
		int oneLine = IronManUiLayout.VISOR_BAR_MIN + 4 + textW;
		boolean moved = bossBars > 0 && sw / 2 - 95 - infoX < oneLine;
		int y0 = moved ? 19 * bossBars + 4 : IronManUiLayout.HUD_Y;
		int arcHalf = 0;
		if (visorClosed && !retro && !moved) {
			int keepLeft = infoX + oneLine + 6; // v0.17.7: no name line any more -- keep the strip clear of the bars
			int[] half = new int[1];
			HudFlyIn.piece(g, HudFlyIn.Piece.COMPASS, 0, sw / 2f - 60, IronManUiLayout.visorArcTop(bossBars, g.guiHeight()), 120, 18, false,
					() -> half[0] = IronManVisorHud.telemetry(g, font, client, player, bossBars, keepLeft));
			arcHalf = half[0];
		}
		// v0.17.7 (user, with screenshots of "Mk I" and "Mk III Classic": "remove this part from every iron man hud please, the mark
		// number and name of the suit"): no name line on any suit -- the paper doll and the bars say enough

		underNow = IronManVisorHud.topLeft(g, font, player, retro, hulkbuster, null, null, rows, parts, notes, pills,
				moved ? 0 : bossBars, arcHalf, y0, now);
		int strip = arcHalf > 0 ? IronManUiLayout.visorArcTop(bossBars, g.guiHeight()) + 13 + IronManUiLayout.VISOR_ARC_DEPTH : bossBars > 0 ? 19 * bossBars : 0;
		edgeNow = new TopEdge(IronManVisorHud.blockRight, IronManVisorHud.blockBottom, strip);
	}

	/** v0.17.7: the helmet-less Hulkbuster HUD's dropouts -- off a few ticks in every couple of seconds, irregularly. */
	static boolean hudFlickerOff(long now) {
		long k = now % 47;
		return k < 3 || k >= 20 && k < 22 || now % 113 < 6;
	}

	/**
	 * v0.17.3 (user: "I really like the Minecraft-style HUD and ability keybinds ... apply this to all the powers"): the
	 * suit's corner block on the shared Minecraft-style column ({@link VanillaHud.Stack}), bottom-right. v0.17.7 (user:
	 * "Keep the ability Keys at the bottom right ... change out the bars for meter style bars"): every bar is a Meter with its
	 * words after it; INTEGRITY / REACTOR, the suit's name and the status tags moved to the top-left block.
	 * <pre>
	 *   Altitude warning / SYSTEMS FROZEN          warnings (wrapped)
	 *   [Meter ====--] Missiles (4s)               the contextual meters, only while relevant (AIR, HEAT, HEAT SINK,
	 *   [Meter ======] Flight (12s)                FLIGHT, OVERLOAD / WRIST LASER, MISSILES reload), one bar length for all
	 *   +--+--+--+--+--+--+                        R G Z X C V: each move's item icon, the key in the cell's corner, cooldown
	 *   |R |G |Z |X |C |V |                        sweep + seconds, the Shift move's cooldown on the durability bar, a running
	 *   +--+--+--+--+--+--+                        toggle framed, greyed + red while the suit is offline
	 * </pre>
	 * Mark I keeps its stripped-down set (HEAT) in amber.
	 */
	private static void column(GuiGraphics g, Font font, Player player, TonyStarkState state, IronManSuit suit, String suitId, long now,
			boolean retro, boolean offline, boolean overloaded) {
		VanillaHud.Stack s = VanillaHud.Stack.bottomRight(g, 6).keys(6);
		List<MoveListOverlay.Row> rows = keys(s, font, player, state, suit, suitId, now, retro, offline);
		HudFlyIn.panel(g, 2, s.stripX() - 1, s.stripY() - 1, VanillaHud.width(6) + 2, VanillaHud.HEIGHT + 2, retro ? IronManGui.AMBER : IronManGui.CYAN, 0); // v0.18.12 (user): a border like the figure's
		int label = retro ? IronManGui.AMBER : VanillaHud.WHITE;

		// ---- contextual meters, only while relevant
		List<IronManVisorHud.Row> meters = new ArrayList<>();
		if (!retro && suit.airTankSeconds() > 0 && state.suitAir < 0.999f) {
			float airFrac = IronManUiLayout.clamp01(state.suitAir);
			int c = airFrac < 0.25f ? IronManGui.RED : 0xFF5BC8FF;
			meters.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.air"),
					Math.round(airFrac * suit.airTankSeconds()) + "s", airFrac, c, label, c));
		}
		float maxHeat = IronManAbilities.flamethrowerMaxHeat(suit);
		if (!com.projecthero.mod.ironman.ability.era1.EraOneMk1Heat.SUIT.equals(suitId) // v0.17.7: the Mk I's Heat is top-left
				&& (hasAbility(suit, IronManAbilities.FLAMETHROWER) || suit.hasWeaponWheel() || com.projecthero.mod.ironman.ability.IronManMark6.isKitSuit(suitId)) // v0.15.4
				&& state.flamethrowerHeat > 0.5f) {
			float heatFrac = IronManUiLayout.clamp01(state.flamethrowerHeat / maxHeat);
			int c = heatFrac > 0.8f ? IronManGui.RED : 0xFFFFA23C;
			meters.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.heat"), pctText(heatFrac), heatFrac, c,
					label, retro ? IronManGui.AMBER : c));
		}
		// v0.17.7 (user) Mk VI: the Repulsor Overcharge's x2 window counting down (a blue-white Meter)
		long mk6Over = com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SUIT.equals(suitId)
				? com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.overchargeUntil(state) - now : 0L;
		if (mk6Over > 0L) {
			meters.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.e2mk6.overcharge"), IronManUiLayout.secs(mk6Over),
					mk6Over / (float) com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.OVERCHARGE_TICKS, 0xFF9FE8FF, label, 0xFFCFF4FF));
		}
		// v0.17.7 (user) Mk VIII: the Solar Supernova's charge, then its 90 s cooldown (like the Mk VI Overcharge's Meter); the Particle
		// Cannon's charge and the Satellite Drone's time left
		if (com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SUIT.equals(suitId)) {
			long novaAt = com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.novaSynced(state);
			String novaKey = suitId + "/" + com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SUPERNOVA_ID;
			Long novaReady = state.abilityReadyAt.get(novaKey);
			if (novaAt > 0L) {
				float k = IronManUiLayout.clamp01((now - novaAt) / (float) com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SUPERNOVA_CHARGE_TICKS);
				meters.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.e2mk8.supernova_charge"), pctText(k), k,
						k >= 1f && (now / 4) % 2 == 0 ? 0xFFFFFFFF : 0xFFFFC844, label, 0xFFFFE7A0));
			} else if (novaReady != null && novaReady > now) {
				long left = novaReady - now;
				meters.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.e2mk8.supernova"), IronManUiLayout.secs(left),
						cooldownFrac(novaKey, novaReady, now), 0xFFFFC844, label, 0xFFFFE7A0));
			}
			long cannonAt = com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.cannonSynced(state);
			if (cannonAt > 0L) {
				float k = IronManUiLayout.clamp01((now - cannonAt) / (float) com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.CANNON_CHARGE_TICKS);
				meters.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.e2mk8.cannon"), pctText(k), k, 0xFFB48CFF,
						label, 0xFFD8C4FF));
			}
			long drone = com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.droneLeft(state, now);
			if (drone > 0L) {
				meters.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.e2mk8.drone"), IronManUiLayout.secs(drone),
						drone / (float) com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.DRONE_TICKS, 0xFF5AA8FF, label, 0xFFB8DCFF));
			}
		}
		if (!retro && state.timedFlightUntil > now) {
			long left = state.timedFlightUntil - now;
			meters.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.flight"), IronManUiLayout.secs(left),
					left / (float) IronManAbilities.TIMED_FLIGHT_TICKS, IronManGui.BLUE, label, IronManGui.BLUE));
		}
		if (!retro && overloaded) {
			long left = state.overloadUntil - now;
			meters.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.overload"), IronManUiLayout.secs(left),
					left / (float) IronManAbilities.OVERLOAD_TICKS, IronManGui.RED, VanillaHud.RED, IronManGui.RED));
		} else if (!retro && state.wristLaserUntil > now) {
			long left = state.wristLaserUntil - now;
			meters.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.wrist_laser"), IronManUiLayout.secs(left),
					left / (float) IronManAbilities.WRIST_LASER_TICKS, 0xFFFF3344, label, 0xFFFF6070));
		}
		if (!retro && suit.missileCount() > 0 && !com.projecthero.mod.ironman.ability.IronManMark3.isKitSuit(suitId)
				&& !com.projecthero.mod.ironman.ability.IronManMark6.isKitSuit(suitId)) {
			String key = suitId + "/" + IronManAbilities.MICRO_MISSILES;
			Long readyAt = state.abilityReadyAt.get(key);
			long left = readyAt == null ? 0 : readyAt - now;
			if (left > 0) {
				meters.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.vanilla.ironman.missiles"), IronManUiLayout.secs(left),
						1f - cooldownFrac(key, readyAt, now), IronManGui.GOLD, label, IronManGui.GOLD));
			}
		}
		// one bar length for the whole column (the words line up), as long as the longest "Label (value)" allows
		int textW = 0;
		for (IronManVisorHud.Row r : meters) {
			String v = r.value() == null || r.value().isEmpty() ? "" : " (" + r.value() + ")";
			textW = Math.max(textW, font.width(r.label()) + font.width(v));
		}
		int barW = Math.max(COLUMN_BAR_MIN, Math.min(COLUMN_BAR_MAX, s.width - textW - 4));
		for (IronManVisorHud.Row r : meters) {
			HudFlyIn.piece(g, HudFlyIn.Piece.METER, 0, s.x0, s.top() - 14, s.width, 9, r.colour() == IronManGui.RED,
					() -> s.meterAfter(barW, r.label(), r.value(), r.frac(), r.colour(), r.labelColour(), r.valueColour()));
		}

		// ---- warnings (wrapped to the column width; nothing may run off the side)
		if (!retro && suit.altitudeCeiling() > 0.0) {
			double ceiling = suit.altitudeCeiling();
			if (player.getY() >= ceiling) {
				s.wrapped(Component.translatable("hud.projecthero.ironman.systems_frozen"), VanillaHud.RED);
			} else if (player.getY() >= ceiling - 20.0) {
				s.wrapped(Component.translatable("hud.projecthero.ironman.altitude_warning", (int) ceiling), VanillaHud.GOLD);
			}
		}
		// v0.16.7 (user): no SUIT CRITICAL banner / SUIT OFFLINE line -- the top-left Integrity value blinks, a CRITICAL pill
		// shows, and the keys grey out (red wash) while the suit is offline

		if (MoveListOverlay.held()) {
			s.moveList(rows); // v0.16.6: the shared move list
		}
	}

	/** v0.17.7: the bottom-right column's Meter bars -- 40 to 72 px, the words after them. */
	private static final int COLUMN_BAR_MIN = 40;
	private static final int COLUMN_BAR_MAX = 72;

	/**
	 * v0.16.7 (user): the Mk VIII Flight Boost tag, centred under the crosshair -- "BOOST x2" pulsing orange-white while it
	 * runs, a dim cyan "BOOST ARMED" while it waits for sprint flight.
	 */
	private static void boostTag(GuiGraphics g, Font font, Player player, TonyStarkState state, IronManSuit suit, long now) {
		// v0.17.7 round 2 (user): the Mk IV Hydro Boost (underwater, sprint flight + a double tap of sprint) shows the same tag
		boolean hydro = com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.waterBoosting(player);
		// v0.17.7 (user): the Mk VI Flight Boost ("BOOST") and the per-suit double-tap sprint boost (Mk III, "FLIGHT BOOST")
		boolean mk6 = com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.boosting(player);
		boolean sprintBoost = !hydro && !mk6 && (player.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.IRON_MAN_FLYING, false) && com.projecthero.mod.flight.FlightBoost.on(player));
		if (!hydro && !mk6 && !sprintBoost) {
			return;
		}
		boolean on = true;
		String tag = IronManGui.fit(font, Component.translatable(hydro ? "hud.projecthero.ironman.e1mk4.boost_tag"
				: mk6 ? "hud.projecthero.ironman.e2mk6.boost_tag" : sprintBoost ? (com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SUIT.equals(suit.id()) ? "hud.projecthero.ironman.e2mk7.afterburner_tag"
						// v0.17.7 (user): the Mk VIII's sprint boost is Escape Velocity
						: com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SUIT.equals(suit.id()) ? "hud.projecthero.ironman.e2mk8.escape_tag"
						: "hud.projecthero.ironman.sprint_boost_tag")
				: "hud.projecthero.ironman.sprint_boost_tag").getString(), Math.min(IronManUiLayout.HUD_W, g.guiWidth() - 32) - 12);
		int w = font.width(tag) + 12;
		int h = 13;
		// centred just under the crosshair, clear of the corner readouts at any window size
		int x = (g.guiWidth() - w) / 2;
		int y = g.guiHeight() / 2 + 14;
		int line = on ? IronManGui.ORANGE : IronManGui.CYAN_DIM;
		g.fill(x, y, x + w, y + h, on ? 0xB0281204 : 0xA0040C14);
		g.renderOutline(x, y, w, h, IronManGui.alpha(line, 0.55f));
		IronManGui.brackets(g, x, y, w, h, 3, IronManGui.alpha(on ? 0xFFFFD8A0 : IronManGui.CYAN, 0.9f));
		// a little chevron that pulses while the boost runs
		int pulse = on ? (int) (now % 10) : 0;
		int chev = on ? (pulse < 5 ? 0xFFFFFFFF : IronManGui.ORANGE) : IronManGui.CYAN_DIM;
		g.fill(x + 3, y + 4, x + 5, y + 9, chev);
		g.fill(x + 5, y + 5, x + 6, y + 8, chev);
		int text = on ? (pulse < 5 ? 0xFFFFF2E0 : 0xFFFFB060) : IronManGui.TEXT_DIM;
		g.drawString(font, tag, x + 9, y + 3, text, true);
	}

	private static final int METAL_GAIN_COLOUR = 0xFF8DF0A8;
	private static int metalOf = -1, metalWas, metalGained;
	private static long metalShownUntil;

	/** v0.18.12 Mk XVIII: its spare metal, and for a moment what it just ate instead ("+8"; gains close together add up). Never wider than "100%": the block would jump. */
	private static String metalText(int player, int metal) {
		long now = net.minecraft.Util.getMillis();
		if (player != metalOf || now > metalShownUntil) {
			metalGained = 0;
		}
		if (player == metalOf && metal > metalWas) {
			metalGained += metal - metalWas;
			metalShownUntil = now + 1800;
		}
		metalOf = player;
		metalWas = metal;
		return metalGained > 0 ? "+" + metalGained : metal + "%";
	}

	private static String pctText(float frac) {
		return Math.round(IronManUiLayout.clamp01(frac) * 100f) + "%";
	}

	private static String fmt1(float v) {
		return v == Math.floor(v) ? String.valueOf((int) v) : String.format(java.util.Locale.ROOT, "%.1f", v);
	}

	/** The gantry floor check, at most twice a second (it walks block entities). */
	private static long gantryCheckedAt = -100L;
	private static boolean gantryOn;

	private static boolean gantryCached(Player player, long now) {
		if (now - gantryCheckedAt >= 10L || now < gantryCheckedAt) {
			gantryCheckedAt = now;
			gantryOn = com.projecthero.mod.ironman.ability.era1.EraOneGantry.onGantryFloor(player);
		}
		return gantryOn;
	}

	/** v0.16.1: the visor of a disabled (0 integrity) suit -- near-black, a flickering red failure readout. */
	private static void darkVisor(GuiGraphics g, Font font, long now, boolean retro) {
		int sw = g.guiWidth();
		int sh = g.guiHeight();
		g.fill(0, 0, sw, sh, 0xC8020204);
		if ((now % 30) < 22) {
			Component title = Component.translatable("hud.projecthero.ironman.disabled_title");
			int tw = font.width(title);
			g.drawString(font, title, (sw - tw) / 2, sh / 2 - 20, retro ? IronManGui.AMBER : IronManGui.RED, true);
		}
		int y = sh / 2 - 6;
		for (FormattedCharSequence line : font.split(Component.translatable("hud.projecthero.ironman.disabled_hint"), Math.min(220, sw - 32))) {
			g.drawString(font, line, (sw - font.width(line)) / 2, y, IronManGui.TEXT_DIM, true);
			y += 10;
		}
	}

	/** Mark I's visor (faceplate closed): its heavier amber eye-slit band -- edge gradients top / bottom and down the sides. */
	private static void retroVisor(GuiGraphics g) {
		int sw = g.guiWidth();
		int sh = g.guiHeight();
		int tint = 0x00140A00;
		int edge = 0x70000000;
		int band = Math.max(14, sh / 9);
		g.fillGradient(0, 0, sw, band, edge | tint, tint);
		g.fillGradient(0, sh - band, sw, sh, tint, edge | tint);
		int side = Math.max(18, sw / 12);
		int steps = 8;
		for (int i = 0; i < steps; i++) {
			int a = Math.round(((edge >>> 24) & 0xFF) * (1f - i / (float) steps));
			int c = (a << 24) | tint;
			int x0 = side * i / steps;
			int x1 = side * (i + 1) / steps;
			g.fill(x0, 0, x1, sh, c);
			g.fill(sw - x1, 0, sw - x0, sh, c);
		}
	}

	/** Fraction of the cooldown still to run (1 = just started), tracking each new ready-at the first time it is seen. */
	private static float cooldownFrac(String key, Long readyAt, long now) {
		if (readyAt == null || readyAt <= now) {
			CD_SEEN.remove(key);
			return 0f;
		}
		long[] seen = CD_SEEN.get(key);
		if (seen == null || seen[0] != readyAt) {
			seen = new long[] { readyAt, readyAt - now };
			CD_SEEN.put(key, seen);
		}
		return IronManUiLayout.cooldownFraction(readyAt, seen[1], now);
	}

	/**
	 * v0.17.3: the six keys on the Minecraft-style strip (R G Z X C V), read from the worn suit's {@code abilityInSlot()}: each
	 * move's item icon where a hotbar item sits, the key letter in the cell's corner (yellow while Shift picks the Shift moves),
	 * the cooldown sweep + seconds, a running toggle framed, a weapon-wheel key's small gold notch, and -- while the suit is
	 * offline -- greyed keys under a red wash. Returns the move-list rows.
	 */
	private static List<MoveListOverlay.Row> keys(VanillaHud.Stack s, Font font, Player player, TonyStarkState state, IronManSuit suit,
			String suitId, long now, boolean retro, boolean offline) {
		boolean shiftHeld = player.isShiftKeyDown();
		List<MoveListOverlay.Row> rows = new ArrayList<>();
		for (int i = 0; i < VanillaHud.ORDER.length; i++) {
			int n = i;
			MoveListOverlay.Row[] row = new MoveListOverlay.Row[1];
			HudFlyIn.piece(s.g, HudFlyIn.Piece.KEY, i, VanillaHudExtras.cellX(s, i) - 2, s.stripY(), VanillaHud.SLOT, VanillaHud.HEIGHT, false, () -> {
				if (HudFlyIn.on()) {
					VanillaHud.stripCell(s.g, s.stripX(), s.stripY(), VanillaHud.ORDER.length, n);
				}
				row[0] = key(s, font, player, state, suit, suitId, now, offline, shiftHeld, n);
			});
			if (row[0] != null) {
				rows.add(row[0]);
			}
		}
		if (com.projecthero.mod.ironman.ability.IronManComicKit.kit(suitId) != null) { // v0.18.11: H, a line in the list and no box
			rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(6), com.projecthero.mod.client.ironman.IronManHClient.moveLine(suitId),
					com.projecthero.mod.client.ironman.IronManHClient.moveLineShift(suitId)));
		}
		return rows;
	}

	/** Key {@code i} of the strip; returns its line in the move list, or null. */
	private static MoveListOverlay.Row key(VanillaHud.Stack s, Font font, Player player, TonyStarkState state, IronManSuit suit, String suitId,
			long now, boolean offline, boolean shiftHeld, int i) {
		com.projecthero.mod.hero.AbilitySlot slot = VanillaHud.ORDER[i];
		int o = slot.ordinal();
		String key = VanillaHud.keyLabel(slot);
		String abilityId = suit.abilityInSlot(o + 1);
		if (abilityId == null) {
			VanillaHudExtras.iconSlot(s, i, key, false, false, 0f, 0, 0f, false);
			return null;
		}
		// v0.16.1: the comic kit -- the slot shows the move Shift would fire while Shift is held, else the tap move
		if (com.projecthero.mod.ironman.ability.IronManComicKit.isKitSlot(abilityId)) {
			return comicSlot(s, font, player, state, suitId, i, slot, now, offline);
		}
		boolean wheel = IronManAbilities.WEAPON_WHEEL_SLOT.equals(abilityId);
		// v0.14.27: the Mark III G key shows the weapon picked on its wheel (and that weapon's cooldown)
		boolean mk3Arsenal = com.projecthero.mod.ironman.ability.IronManMark3.ARSENAL.equals(abilityId)
				|| com.projecthero.mod.ironman.ability.IronManMark6.WEAPON.equals(abilityId); // v0.15.4: the Mark 6 / 7 G key too
		String effectiveId = wheel ? state.weaponWheelChoice
				: com.projecthero.mod.ironman.ability.IronManMark6.WEAPON.equals(abilityId) ? com.projecthero.mod.ironman.ability.IronManMark6.selectedWeapon(state, suitId)
				: mk3Arsenal ? com.projecthero.mod.ironman.ability.IronManMark3.selectedWeapon(state, suitId) : abilityId;
		// v0.15.4: the Mark 6 / 7 V key reads the shield's cooldown, X the flares'
		String cdKey = suitId + "/" + com.projecthero.mod.ironman.ability.IronManMark6.hudCooldownId(effectiveId);
		Long readyAt = state.abilityReadyAt.get(cdKey);
		long left = readyAt == null ? 0 : Math.max(0, readyAt - now);
		boolean active = isActive(player, state, abilityId, now)
				|| (com.projecthero.mod.ironman.ability.IronManMark3.WHEEL.equals(abilityId)
						&& com.projecthero.mod.ironman.ability.IronManMark3.shieldOn(state, suitId)); // v0.14.29: Mark 4 shield

		VanillaHudExtras.icon(s, i, icon(effectiveId, suit));
		VanillaHudExtras.iconSlot(s, i, key, !offline, shiftHeld, left > 0 ? cooldownFrac(cdKey, readyAt, now) : 0f,
				IronManUiLayout.ceilSecs(left), 0f, active && !offline);
		if (offline && left <= 0) {
			VanillaHudExtras.tint(s, i, 0x70500000);
		}
		if (wheel || mk3Arsenal) {
			// a small gold corner notch marks the weapon-wheel key
			goldNotch(s, i);
		}
		return MoveListOverlay.inline(MoveListOverlay.key(slot), Component.translatable(nameKey(suit, abilityId, effectiveId)));
	}

	/** The weapon-wheel key's gold notch, in the top-right corner of its cell. */
	private static void goldNotch(VanillaHud.Stack s, int i) {
		int x = VanillaHudExtras.cellX(s, i) + 16;
		int y = VanillaHudExtras.cellY(s);
		s.g.pose().pushPose();
		s.g.pose().translate(0, 0, 200);
		s.g.fill(x - 4, y, x, y + 1, IronManGui.GOLD);
		s.g.fill(x - 1, y, x, y + 4, IronManGui.GOLD);
		s.g.pose().popPose();
	}

	/** A hold / charge fill on key {@code i}, lifted over its item icon. */
	private static void hold(VanillaHud.Stack s, int i, float progress) {
		s.g.pose().pushPose();
		s.g.pose().translate(0, 0, 200);
		s.hold(i, progress);
		s.g.pose().popPose();
	}

	/**
	 * v0.16.1: one comic-kit key. The slot shows the move Shift would fire while Shift is held (else the tap move): its icon,
	 * cooldown sweep + seconds, the other variant's cooldown on the durability bar. The Mk VIII Flight Boost key is framed
	 * while armed (an orange wash while it runs); a move a broken Hulkbuster part has taken offline is greyed with a red cross.
	 * Returns the move-list row ("[R] Tap / Shift  cooldown").
	 */
	private static MoveListOverlay.Row comicSlot(VanillaHud.Stack s, Font font, Player player, TonyStarkState state, String suitId, int i,
			com.projecthero.mod.hero.AbilitySlot slot, long now, boolean offline) {
		int o = slot.ordinal();
		var kitKey = com.projecthero.mod.ironman.ability.IronManComicKit.kit(suitId) == null ? null
				: com.projecthero.mod.ironman.ability.IronManComicKit.kit(suitId).key(o + 1);
		if (kitKey == null) {
			VanillaHudExtras.iconSlot(s, i, VanillaHud.keyLabel(slot), false, false, 0f, 0, 0f, false);
			return null;
		}
		boolean shift = player.isShiftKeyDown();
		if (kitKey.shift() == null) {
			// the C key: its tap move, and with Shift held the suit's Sneak+C move
			return cSlot(s, font, player, state, suitId, kitKey.tap(), i, slot, now, offline, shift);
		}
		var shown = kitKey.get(shift);
		var other = kitKey.get(!shift);
		// v0.17.7 (user) Mk VIII: the Z key fires the weapon-wheel pick -- its icon, name and cooldown stand in for the kit's "Fire Weapon"
		boolean mk8 = com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SUIT.equals(suitId);
		var mk8Weapon = mk8 && o + 1 == 4 ? com.projecthero.mod.ironman.ability.IronManComicKit.byId(
				com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.selectedWeapon(state)) : null;
		// v0.17.7 (user) the unified kit: the V box shows the equipped wheel weapon (its icon, name and cooldown)
		var aWeapon = o + 1 == 5 && com.projecthero.mod.ironman.ability.era1.ArmourySpec.isArmoury(suitId)
				? com.projecthero.mod.ironman.ability.IronManComicKit.byId(com.projecthero.mod.ironman.ability.era1.IronManArmoury.selectedWeapon(state, suitId)) : null;
		if (aWeapon != null && !shift) {
			shown = aWeapon;
		} else if (aWeapon != null) {
			other = aWeapon;
		}
		if (mk8Weapon != null && !shift) {
			shown = mk8Weapon;
		} else if (mk8Weapon != null) {
			other = mk8Weapon;
		}
		// v0.18.11 Mk XVI to XX: G or Z held is a move of its own; its cooldown is the lower bar, and the hold fills the cell
		String heldId = shift ? null : com.projecthero.mod.ironman.ability.era1.EraFourHold.heldMove(suitId, o + 1);
		if (heldId != null) {
			other = com.projecthero.mod.ironman.ability.IronManComicKit.byId(heldId);
			if (Minecraft.getInstance().screen == null && ModKeyBindings.ABILITY_SLOTS[o].isDown()) {
				HELD_SINCE[o] = HELD_SINCE[o] < 0L ? now : HELD_SINCE[o];
				hold(s, i, Math.min(1f, (now - HELD_SINCE[o]) / (float) com.projecthero.mod.ironman.ability.era1.EraFourHold.holdTicks(suitId, o + 1)));
			} else {
				HELD_SINCE[o] = -1L;
			}
		}
		String cdKey = suitId + "/" + shown.cooldownKey();
		Long readyAt = state.abilityReadyAt.get(cdKey);
		long left = readyAt == null ? 0 : Math.max(0, readyAt - now);
		String otherKey = suitId + "/" + other.cooldownKey();
		Long otherAt = state.abilityReadyAt.get(otherKey);
		long otherLeft = otherAt == null ? 0 : Math.max(0, otherAt - now);
		boolean boostArmed = false; // (v0.17.7: the Mk VIII's old Flight Boost toggle is gone -- Escape Velocity is the shared sprint boost)
		// v0.17.7 (user) Mk VIII: the Z box lit while the Coolant Spray / Particle Cannon run, the R box while the Solar Lance does, the G
		// box while the Unibeam does (all need reactor left)
		boolean mk8Powered = mk8 && !state.brownout.contains(suitId) && state.suitEnergy.getOrDefault(suitId, 1f) > 0f
				&& Minecraft.getInstance().screen == null;
		boolean mk8Lit = mk8Powered && (o + 1 == 4 && !shift && (com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.cannonSynced(state) > 0L
				|| com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.W_COOLANT.equals(shown.id()) && ModKeyBindings.ABILITY_SLOTS[3].isDown())
				|| o + 1 == 1 && shift && ModKeyBindings.ABILITY_SLOTS[0].isDown()
				|| o + 1 == 2 && !shift && ModKeyBindings.ABILITY_SLOTS[1].isDown());
		boolean blocked = com.projecthero.mod.ironman.HulkbusterParts.SUIT_ID.equals(suitId) && com.projecthero.mod.ironman.HulkbusterParts
				.blockedBy(shown.id(), com.projecthero.mod.ironman.HulkbusterParts.of(player)) != null
				|| com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.SUIT.equals(suitId) && com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.blockedBy(shown.id(), com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.of(player)) != null;

		// v0.17.7 (user) Mk II: the X box lit (+ a small SKATES tag) while the Jet Skates are out, the Z box while the searchlight is on
		boolean mk2Skates = com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.SUIT.equals(suitId) && o + 1 == 3
				&& com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.skatesOn(player);
		// v0.17.7 (user) the unified kit: the V box lit while the equipped weapon is running (searchlight on, oil spraying, beam holding,
		// lasers firing, shield up, blades out), tagged with the weapon; R lit while both palms charge; Shift+Z lit while the Unibeam
		// fires; the Z box washed red with a VENT tag while the heat vent is locked
		boolean armoury = com.projecthero.mod.ironman.ability.era1.ArmourySpec.isArmoury(suitId);
		String aPick = armoury ? com.projecthero.mod.ironman.ability.era1.IronManArmoury.selectedWeapon(state, suitId) : null;
		boolean aV = armoury && o + 1 == 5;
		boolean vDown = Minecraft.getInstance().screen == null && ModKeyBindings.ABILITY_SLOTS[4].isDown();
		boolean mk2Light = aV && com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_SEARCHLIGHT.equals(aPick)
				&& com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.searchlightOn(state, suitId);
		boolean aLit = aV && (com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_LASERS.equals(aPick) && com.projecthero.mod.ironman.ability.era1.IronManArmoury.lasersSynced(state, suitId)
				|| com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_MINIGUNS.equals(aPick) && com.projecthero.mod.ironman.ability.era1.IronManArmoury.minigunSynced(state, suitId) > 0L
				|| com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_SHIELD.equals(aPick) && com.projecthero.mod.ironman.ability.era1.IronManArmoury.shieldUpSynced(state, suitId)
				|| com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_BLADES.equals(aPick) && (com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.moduleOutSynced(state) || player.getAttachedOrElse(ModAttachments.IRON_MAN_BLADES, false))
				|| com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_POWER_TAP.equals(aPick) && com.projecthero.mod.ironman.ability.era1.IronManArmoury.tapSynced(state, suitId) > 0L)
				|| armoury && o + 1 == 1 && com.projecthero.mod.ironman.ability.era1.IronManArmoury.chargeSynced(state, suitId) > 0L
				|| armoury && o + 1 == 4 && shift && com.projecthero.mod.ironman.ability.era1.IronManArmoury.unibeamChargeSynced(state, suitId) > 0L;
		boolean aVent = armoury && o + 1 == 4 && com.projecthero.mod.ironman.ability.era1.IronManArmoury.ventLockedSynced(state, suitId);
		// v0.17.7 round 3 (user) Mk III: the Z box lit (an oil-brown wash) while Z is held spraying with oil left (the Hover Lock /
		// radar flags went with those moves)
		boolean mk3Lit = aV && !shift && com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_OIL.equals(aPick) && vDown
				&& com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.oilSynced(state) >= com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.OIL_MIN_TO_SPRAY;
		// v0.17.7 (user) Mk V: the X box lit (a cold cyan wash + CAMO tag) while Active Camo is on; the V box shows how many
		// Surveillance Scan marks are live (the Phantom Strike's targets)
		boolean mk5 = com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.SUIT.equals(suitId);
		boolean mk5Camo = mk5 && o + 1 == 3 && com.projecthero.mod.ironman.ability.era1.EraOneMk5Stealth.camoSynced(state);
		int mk5Marks = mk5 && o + 1 == 5 ? com.projecthero.mod.ironman.ability.era1.EraOneMk5Stealth.marksSynced(state) : 0;
		// v0.17.7 (user) Mk IV: the V box lit (an aqua wash + the hold distance, "12m") while the Tractor Beam holds something
		float mk4Tractor = o + 1 == 5 && (com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.SUIT.equals(suitId)
				|| com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_TRACTOR.equals(aPick)) // v0.17.7 (user): + the unified kit's wheel Tractor Beam
				? com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.tractorSynced(state) : -1f;
		// v0.17.7 round 2 (user) Mk IV: the Z box lit (a steel-blue wash + REEL) while the harpoon is stuck in something -- Z reels it in
		int mk4Harpoon = o + 1 == 4 && !shift && com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.SUIT.equals(suitId)
				? com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.harpoonSynced(state) : 0;
		// v0.17.7 (user) Mk IX: the R box lit (an orange wash) while the Inferno Stream burns; the Shift+Z box lit with a NOVA tag once
		// the Heat bar is half full (or White-Hot); every box washed red through the overheat lockout
		// v0.18.11 Era III: a cell lit by its suit (the Wraith's cloak), or showing a count
		long e3Lit = com.projecthero.mod.ironman.suit.EraThree.is(suitId) || com.projecthero.mod.ironman.suit.EraFour.is(suitId) ? com.projecthero.mod.ironman.ability.era1.EraThreeCommon.lit(state, suitId, o + 1) : 0L;
		boolean mk9 = com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.SUIT.equals(suitId);
		boolean mk9WhiteHot = mk9 && com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.whiteHotUntil(state) > now;
		boolean mk9Over = mk9 && com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.overheatUntil(state) > now;
		net.minecraft.world.item.Item cellIcon = shown.icon();
		VanillaHudExtras.icon(s, i, new ItemStack(cellIcon));
		VanillaHudExtras.iconSlot(s, i, VanillaHud.keyLabel(slot), !offline && !blocked, shift,
				left > 0 ? cooldownFrac(cdKey, readyAt, now) : 0f, IronManUiLayout.ceilSecs(left),
				otherLeft > 0 ? cooldownFrac(otherKey, otherAt, now) : 0f, (boostArmed || mk2Skates || mk2Light || mk3Lit || mk5Camo || mk4Tractor >= 0f || mk4Harpoon >= 2
						|| aLit || e3Lit == Long.MAX_VALUE) && !offline);
		if (mk9 && !offline) {
			if (mk9Over) {
				VanillaHudExtras.tint(s, i, 0x60FF2010);
			}
		}
		if (aVent && !offline) {
			VanillaHudExtras.tint(s, i, 0x60FF2010);
			cellTag(s, font, i, Component.translatable("hud.projecthero.ironman.e2mk6.vent_tag").getString());
		}
		if (aLit && !offline) {
			VanillaHudExtras.tint(s, i, com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_LASERS.equals(aPick) && aV ? 0x40FF3020 : com.projecthero.mod.ironman.ability.era1.IronManArmoury.pink(suitId) ? 0x40FF5A6A : 0x305FD8FF);
		}
		if (aV && aPick != null && !shift && !offline) {
			cellTag(s, font, i, Component.translatable("hud.projecthero.ironman.armoury.tag." + aPick).getString());
		}
		if (mk8Weapon != null && !shift && !offline) {
			// v0.17.7 (user) Mk VIII: the equipped wheel weapon's name along the Z cell
			cellTag(s, font, i, Component.translatable("hud.projecthero.ironman.e2mk8.weapon_tag."
					+ com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.weaponTag(mk8Weapon.id())).getString());
		}
		if (mk4Harpoon >= 2 && !offline) {
			VanillaHudExtras.tint(s, i, 0x3070A0D0);
			cellTag(s, font, i, Component.translatable(mk4Harpoon == 2 ? "hud.projecthero.ironman.e1mk4.harpoon_tag"
					: "hud.projecthero.ironman.e1mk4.reeling_tag").getString());
		}
		if (mk3Lit && !offline) {
			VanillaHudExtras.tint(s, i, 0x40A07838);
		}
		if (e3Lit > 0L && !offline) {
			if (e3Lit == Long.MAX_VALUE) {
				VanillaHudExtras.tint(s, i, 0x3060D0FF);
			}
			cellTag(s, font, i, Component.translatable("hud.projecthero.ironman.e3." + suitId + "." + (o + 1), e3Lit).getString());
		}
		if (mk5Camo && !offline) {
			VanillaHudExtras.tint(s, i, 0x3060D0FF);
			cellTag(s, font, i, Component.translatable("hud.projecthero.ironman.e1mk5.camo_tag").getString());
		}
		if (mk4Tractor >= 0f && !offline) {
			VanillaHudExtras.tint(s, i, 0x3060FFE0);
			float shownDist = player instanceof net.minecraft.client.player.LocalPlayer lp
					? com.projecthero.mod.client.ironman.IronManMk4TractorClient.distance(lp) : mk4Tractor;
			cellTag(s, font, i, Component.translatable("hud.projecthero.ironman.e1mk4.tractor_tag", Math.round(Math.max(0f, shownDist))).getString());
		}
		if (mk5Marks > 0 && !offline) {
			cellTag(s, font, i, Component.translatable("hud.projecthero.ironman.e1mk5.marks_tag", mk5Marks).getString());
		}
		if ((mk2Skates || mk2Light) && !offline) {
			VanillaHudExtras.tint(s, i, mk2Skates ? 0x30FFC040 : 0x30FFF0B0);
			if (mk2Skates) {
				cellTag(s, font, i, Component.translatable("hud.projecthero.ironman.e1mk2.skates_tag").getString());
			}
		}
		// v0.17.7 round 2 (user) Mk II: Shift+X held fills the X cell over the 2 s to the Jet Skates toggle (like hold-C); a quick
		// Shift+X (the Magnetic Swing) never shows it
		if (com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.SUIT.equals(suitId) && o + 1 == 3) {
			boolean xDown = Minecraft.getInstance().screen == null && ModKeyBindings.ABILITY_SLOTS[2].isDown();
			if (!xDown) {
				mk2XHeldSince = -1L;
			} else if (mk2XHeldSince < 0L && shift || mk2XHeldSince > now) {
				mk2XHeldSince = now;
			}
			long held = mk2XHeldSince < 0L ? 0L : now - mk2XHeldSince;
			if (held >= 4 && !offline) {
				hold(s, i, Math.min(1f, held / (float) com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.SKATES_HOLD_TICKS));
			}
		}
		if (offline && left <= 0) {
			VanillaHudExtras.tint(s, i, 0x70500000);
		}
		if (blocked) {
			// v0.16.7 (user) Veronica: a move a broken Hulkbuster part has taken offline -- greyed, with a red cross
			VanillaHudExtras.tint(s, i, 0xB0303030);
			int cx = VanillaHudExtras.cellX(s, i) + 7, cy = VanillaHudExtras.cellY(s) + 7, r = 5;
			s.g.pose().pushPose();
			s.g.pose().translate(0, 0, 210);
			for (int k = -r; k <= r; k++) {
				s.g.fill(cx + k, cy + k, cx + k + 2, cy + k + 2, 0xFFFF3A3A);
				s.g.fill(cx + k, cy - k - 1, cx + k + 2, cy - k + 1, 0xFFFF3A3A);
			}
			s.g.pose().popPose();
		}
		// v0.16.7: a row of the shared move list (tap move, its Shift move, the cooldown)
		// v0.17.7 round 2 (user) Mk II X: "Boot Jets | Magnetic Swing / hold 2 s: Jet Skates"
		Component shiftName = com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.SWING_ID.equals(kitKey.shift().id())
				? Component.translatable("hud.projecthero.ironman.e1mk2.x_shift_move", Component.translatable(kitKey.shift().nameKey()),
						Component.translatable("hud.projecthero.ironman.comic." + com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.SKATES_ID))
				: Component.translatable(kitKey.shift().nameKey());
		return MoveListOverlay.Row.of(MoveListOverlay.key(slot), Component.translatable(mk8Weapon != null ? mk8Weapon.nameKey() : kitKey.tap().nameKey()),
				shiftName, left > 0 ? Component.literal(IronManUiLayout.secs(left)) : null);
	}

	/** v0.17.7 round 2 (user): the game time this client started holding Shift+X on the Mk II, or -1. */
	private static long mk2XHeldSince = -1L;

	/**
	 * v0.16.7 (user) Era I / II: the C key. Plain: the tap move (icon, cooldown sweep) like any kit key, the cell filling while C is held
	 * toward the Reactor Overload. Shift held: the suit's own Sneak+C move (v0.18.11), an empty cell when it has none.
	 */
	private static MoveListOverlay.Row cSlot(VanillaHud.Stack s, Font font, Player player, TonyStarkState state, String suitId,
			com.projecthero.mod.ironman.ability.IronManComicKit.Move tap, int i, com.projecthero.mod.hero.AbilitySlot slot, long now,
			boolean offline, boolean shift) {
		String cdKey = suitId + "/" + tap.cooldownKey();
		Long readyAt = state.abilityReadyAt.get(cdKey);
		long left = readyAt == null ? 0 : Math.max(0, readyAt - now);
		// v0.16.7 (user): the Hulkbuster / Silver Centurion C has a hold move -- the cell fills while C is held
		boolean holdKey = tap.input() == com.projecthero.mod.ironman.ability.IronManComicKit.Input.HOLD;
		boolean cDown = holdKey && !shift && Minecraft.getInstance().screen == null && ModKeyBindings.ABILITY_SLOTS[5].isDown();
		if (!cDown) {
			cHeldSince = -1L;
		} else if (cHeldSince < 0L || cHeldSince > now) {
			cHeldSince = now;
		}
		String key = VanillaHud.keyLabel(slot);
		// v0.18.11 (user): the suit's own Sneak+C move
		com.projecthero.mod.ironman.ability.IronManComicKit.Move sneakC = com.projecthero.mod.ironman.ability.IronManSneakC.move(suitId);
		if (shift && sneakC != null) {
			String sKey = suitId + "/" + sneakC.cooldownKey();
			Long sAt = state.abilityReadyAt.get(sKey);
			long sLeft = sAt == null ? 0 : Math.max(0, sAt - now);
			VanillaHudExtras.icon(s, i, new ItemStack(sneakC.icon()));
			VanillaHudExtras.iconSlot(s, i, key, !offline, true, sLeft > 0 ? cooldownFrac(sKey, sAt, now) : 0f, IronManUiLayout.ceilSecs(sLeft),
					left > 0 ? cooldownFrac(cdKey, readyAt, now) : 0f, false);
			if (offline && sLeft <= 0) {
				VanillaHudExtras.tint(s, i, 0x70500000);
			}
		} else if (shift) {
			VanillaHudExtras.iconSlot(s, i, key, false, false, 0f, 0, 0f, false); // nothing on Shift+C in this suit
		} else {
			// v0.18.11 Era III: a count on the C cell (the suits the Legion Command leads)
			long led = com.projecthero.mod.ironman.suit.EraThree.is(suitId) ? com.projecthero.mod.ironman.ability.era1.EraThreeCommon.lit(state, suitId, 6) : 0L;
			if (led > 0L && !offline) {
				cellTag(s, font, i, Component.translatable("hud.projecthero.ironman.e3." + suitId + ".6", led).getString());
			}
			// v0.17.7 (user): the Mk I's C -- tap = Smoke Screen, hold 1 s = Reactor Overload; the overload's own cooldown rides on
			// the cell's lower bar
			boolean mk1 = "mark_1".equals(suitId);
			// v0.17.7 (user): the Mk II's C the same way -- tap = Ground Pound, hold 1 s = Reactor Overload
			boolean mk2 = com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.SUIT.equals(suitId);
			// v0.17.7 (user): the Mk III's C too -- tap = Turbo Ram, hold 1 s = Reactor Overload
			boolean mk3 = com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.SUIT.equals(suitId);
			// v0.17.7 (user): the Mk V's C too -- tap = Smoke Pellet, hold 1 s = Reactor Overload
			boolean mk5 = com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.SUIT.equals(suitId);
			// v0.17.7 (user): the Mk IV's C too -- tap = Sonar Ping, hold 1 s = Reactor Overload
			boolean mk4 = com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.SUIT.equals(suitId);
			// v0.17.7 (user): the Mk VI's C too -- tap = Turbo Ram, hold 1 s = Reactor Overload
			boolean mk6 = com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SUIT.equals(suitId);
			float otherFrac = 0f;
			boolean mk7 = com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SUIT.equals(suitId); // v0.17.7 (user): tap = Sentry Mode, hold = Reactor Overload
			boolean mk8 = com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SUIT.equals(suitId); // v0.17.7 (user): tap = Zero-G Field, hold = Reactor Overload
			boolean mk9 = com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.SUIT.equals(suitId); // v0.17.7 (user): hold = Reactor Overload
			boolean hbm = com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.SUIT.equals(suitId); // v0.17.7: tap = Mega-Beam, hold = Reactor Overload
			boolean era3 = com.projecthero.mod.ironman.suit.EraThree.is(suitId) || com.projecthero.mod.ironman.suit.EraFour.is(suitId); // v0.18.11: tap = the suit's signature move, hold = Reactor Overload
			if (mk1 || mk2 || mk3 || mk4 || mk5 || mk6 || mk7 || mk8 || mk9 || hbm || era3) {
				String oKey = suitId + "/" + (era3 ? overloadId(suitId) : hbm ? com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.OVERLOAD_ID : mk9 ? com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.OVERLOAD_ID
						: mk8 ? com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.OVERLOAD_ID
						: mk7 ? com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.OVERLOAD_ID : mk6 ? com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.OVERLOAD_ID
						: mk5 ? com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.OVERLOAD_ID
						: mk4 ? com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.OVERLOAD_ID
						: mk3 ? com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.OVERLOAD_ID : mk2 ? com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.OVERLOAD_ID
						: com.projecthero.mod.ironman.ability.era1.EraOneMk1Moves.OVERLOAD_ID);
				Long oAt = state.abilityReadyAt.get(oKey);
				otherFrac = oAt != null && oAt > now ? cooldownFrac(oKey, oAt, now) : 0f;
			}
			VanillaHudExtras.icon(s, i, new ItemStack(tap.icon()));
			VanillaHudExtras.iconSlot(s, i, key, !offline, false, left > 0 ? cooldownFrac(cdKey, readyAt, now) : 0f,
					IronManUiLayout.ceilSecs(left), otherFrac, false);
			if (cDown) {
				int holdTicks = era3 ? com.projecthero.mod.ironman.ability.era1.EraThreeCommon.OVERLOAD_HOLD_TICKS : mk1 ? com.projecthero.mod.ironman.ability.era1.EraOneMk1Moves.OVERLOAD_HOLD_TICKS
						: mk2 ? com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.OVERLOAD_HOLD_TICKS
						: mk3 ? com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.OVERLOAD_HOLD_TICKS
						: mk4 ? com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.OVERLOAD_HOLD_TICKS
						: mk5 ? com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.OVERLOAD_HOLD_TICKS
						: mk8 ? com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.OVERLOAD_HOLD_TICKS
						: mk9 ? com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.OVERLOAD_HOLD_TICKS
						: mk7 ? com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.OVERLOAD_HOLD_TICKS
						: mk6 ? com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.OVERLOAD_HOLD_TICKS
						: com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.OVERLOAD_HOLD_TICKS;
				hold(s, i, Math.min(1f, (now - cHeldSince) / (float) holdTicks));
			}
			if (offline && left <= 0) {
				VanillaHudExtras.tint(s, i, 0x70500000);
			}
		}
		// v0.17.7 (user): the Mk I's C row names both halves (tap Smoke Screen, hold Reactor Overload)
		Component plain = com.projecthero.mod.ironman.suit.EraThree.is(suitId) || com.projecthero.mod.ironman.suit.EraFour.is(suitId) // v0.18.11 Era III and IV
				? Component.translatable("hud.projecthero.ironman.era1.mk1_c_move", Component.translatable(tap.nameKey()),
						Component.translatable("hud.projecthero.ironman.comic." + overloadId(suitId)))
				: "mark_1".equals(suitId)
				? Component.translatable("hud.projecthero.ironman.era1.mk1_c_move", Component.translatable(tap.nameKey()),
						Component.translatable("hud.projecthero.ironman.comic." + com.projecthero.mod.ironman.ability.era1.EraOneMk1Moves.OVERLOAD_ID))
				: com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.SUIT.equals(suitId) // v0.17.7 (user): Ground Pound / hold Overload
						? Component.translatable("hud.projecthero.ironman.era1.mk1_c_move", Component.translatable(tap.nameKey()),
								Component.translatable("hud.projecthero.ironman.comic." + com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.OVERLOAD_ID))
				: com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.SUIT.equals(suitId) // v0.17.7 (user): Turbo Ram / hold Overload
						? Component.translatable("hud.projecthero.ironman.era1.mk1_c_move", Component.translatable(tap.nameKey()),
								Component.translatable("hud.projecthero.ironman.comic." + com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.OVERLOAD_ID))
				: com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.SUIT.equals(suitId) // v0.17.7 (user): Sonar Ping / hold Overload
						? Component.translatable("hud.projecthero.ironman.era1.mk1_c_move", Component.translatable(tap.nameKey()),
								Component.translatable("hud.projecthero.ironman.comic." + com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.OVERLOAD_ID))
				: com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.SUIT.equals(suitId) // v0.17.7 (user): Smoke Pellet / hold Overload
						? Component.translatable("hud.projecthero.ironman.era1.mk1_c_move", Component.translatable(tap.nameKey()),
								Component.translatable("hud.projecthero.ironman.comic." + com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.OVERLOAD_ID))
				: com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SUIT.equals(suitId) // v0.17.7 Mk VII round (user): hold Overload only
						? Component.translatable("hud.projecthero.ironman.e2mk7.c_move",
								Component.translatable("hud.projecthero.ironman.comic." + com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.OVERLOAD_ID))
				: com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.SUIT.equals(suitId) // v0.17.7 (user) Mk IX: hold Overload only
						? Component.translatable("hud.projecthero.ironman.e2mk7.c_move",
								Component.translatable("hud.projecthero.ironman.comic." + com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.OVERLOAD_ID))
				: com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SUIT.equals(suitId) // v0.17.7 (user): Turbo Ram / hold Overload
						? Component.translatable("hud.projecthero.ironman.era1.mk1_c_move", Component.translatable(tap.nameKey()),
								Component.translatable("hud.projecthero.ironman.comic." + com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.OVERLOAD_ID))
				: com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SUIT.equals(suitId) // v0.17.7 (user): Zero-G Field / hold Overload
						? Component.translatable("hud.projecthero.ironman.era1.mk1_c_move", Component.translatable(tap.nameKey()),
								Component.translatable("hud.projecthero.ironman.comic." + com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.OVERLOAD_ID))
				: Component.translatable(tap.nameKey());
		return MoveListOverlay.Row.of(MoveListOverlay.key(slot), plain, sneakC != null ? Component.translatable(sneakC.nameKey()) : null,
				left > 0 ? Component.literal(IronManUiLayout.secs(left)) : null);
	}

	/** v0.18.11 Era III: {@code e3mk11_reactor_overload} for {@code mark_11}. */
	private static String overloadId(String suitId) {
		return com.projecthero.mod.ironman.ability.era1.EraThreeCommon.overloadId(suitId);
	}

	/** v0.17.7 (user): a word in small (x0.6, fitted to the cell) gold letters along the bottom of key cell {@code i}. */
	private static void cellTag(VanillaHud.Stack s, Font font, int i, String word) {
		float sc = Math.min(0.6f, 16f / Math.max(1, font.width(word)));
		s.g.pose().pushPose();
		s.g.pose().translate(VanillaHudExtras.cellX(s, i) + 8f, VanillaHudExtras.cellY(s) + 11f, 220f);
		s.g.pose().scale(sc, sc, 1f);
		s.g.drawString(font, word, -font.width(word) / 2, 0, VanillaHud.GOLD, true);
		s.g.pose().popPose();
	}

	/** v0.16.7 (user): the game time this client started holding plain C on a hold-C suit (Hulkbuster / Mk VII), or -1. */
	private static long cHeldSince = -1L;
	private static final long[] HELD_SINCE = { -1L, -1L, -1L, -1L, -1L, -1L, -1L };

	private static boolean isActive(Player player, TonyStarkState state, String abilityId, long now) {
		if (IronManAbilities.MOB_HIGHLIGHT_TOGGLE.equals(abilityId)) {
			return player.getAttachedOrElse(ModAttachments.IRON_MAN_HIGHLIGHT_ON, false); // v0.15.4: wearer-only sync
		}
		if (IronManAbilities.BLADE.equals(abilityId)) {
			return player.getAttachedOrElse(ModAttachments.IRON_MAN_BLADES, false);
		}
		if (IronManAbilities.TIMED_FLIGHT.equals(abilityId)) {
			return state.timedFlightUntil > now;
		}
		// v0.15.4: the Mark 6 / 7 X box lights while its supersonic boost runs
		if (com.projecthero.mod.ironman.ability.IronManMark6.FLARES.equals(abilityId)) {
			String worn = suitIdOf(player);
			return worn != null && com.projecthero.mod.ironman.ability.IronManFlares.boosting(state, worn, now);
		}
		if (com.projecthero.mod.ironman.ability.IronManMark3.WHEEL.equals(abilityId)) {
			return com.projecthero.mod.ironman.ability.IronManMark3.shieldOn(state); // v0.14.27: Sneak+V shield is up
		}
		return false;
	}

	/** v0.15.4: the id of the Iron Man suit whose helmet the player wears, or null. */
	private static String suitIdOf(Player player) {
		return player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof IronManArmorItem a ? a.suitId() : null;
	}

	/** The HUD name key for a slot -- the same per-suit variants the old text list used. */
	static String nameKey(IronManSuit suit, String abilityId, String effectiveId) {
		if (IronManAbilities.REPULSOR_BLAST.equals(abilityId) && suit.hasDash()) {
			return "hud.projecthero.ironman.ability.repulsor_blast.dash"; // v0.14.27: hold = charged, Shift = dash
		}
		if (IronManAbilities.REPULSOR_BLAST.equals(abilityId) && suit.repulsorWindupTicks() > 0) {
			return "hud.projecthero.ironman.ability.repulsor_blast_windup"; // Mark 2: no charged variant
		}
		if (IronManAbilities.MOB_HIGHLIGHT_TOGGLE.equals(abilityId) && suit.hasWristLaser()) {
			return "hud.projecthero.ironman.ability.mob_highlight_toggle.wristlaser"; // Mark 4: sneak + V
		}
		return "hud.projecthero.ironman.ability." + effectiveId;
	}

	/** A recognisable item icon for each ability. */
	static ItemStack icon(String abilityId, IronManSuit suit) {
		return switch (abilityId) {
			case IronManAbilities.REPULSOR_BLAST, IronManAbilities.CHARGED_REPULSOR -> new ItemStack(IronManItems.REPULSOR);
			case IronManAbilities.REPULSOR_BARRIER -> new ItemStack(Items.SHIELD);
			case IronManAbilities.MICRO_MISSILES -> new ItemStack(Items.FIREWORK_STAR);
			case IronManAbilities.HOMING_MISSILES -> new ItemStack(Items.TARGET); // v0.14.21 round two
			case IronManAbilities.UNIBEAM -> new ItemStack(IronManItems.ARC_REACTOR);
			case IronManAbilities.SUIT_TOGGLE -> suit.armor(net.minecraft.world.item.ArmorItem.Type.HELMET) != null
					? new ItemStack(suit.armor(net.minecraft.world.item.ArmorItem.Type.HELMET)) : new ItemStack(Items.ARMOR_STAND);
			case IronManAbilities.STRONG_PUNCH -> new ItemStack(Items.PISTON);
			case IronManAbilities.FLAMETHROWER -> new ItemStack(Items.FIRE_CHARGE);
			case IronManAbilities.ROCKET -> new ItemStack(Items.FIREWORK_ROCKET);
			case IronManAbilities.FLARE -> new ItemStack(Items.GLOWSTONE_DUST);
			case IronManAbilities.SONIC_CLAP -> new ItemStack(Items.BELL); // v0.14.27
			case IronManAbilities.BLADE -> new ItemStack(Items.IRON_SWORD);
			case IronManAbilities.MOB_HIGHLIGHT_TOGGLE -> new ItemStack(Items.ENDER_EYE);
			case IronManAbilities.TIMED_FLIGHT -> new ItemStack(Items.FEATHER);
			case IronManAbilities.WRIST_LASER -> new ItemStack(Items.BLAZE_ROD);
			case IronManAbilities.WEAPON_WHEEL -> new ItemStack(Items.COMPASS);
			case IronManAbilities.SUPERSONIC_FLIGHT -> new ItemStack(Items.ELYTRA);
			case IronManAbilities.ENTITY_GLOW_TOGGLE -> new ItemStack(Items.GLOW_INK_SAC);
			// v0.14.27: Mark III kit
			case com.projecthero.mod.ironman.ability.IronManMark3.ROCKETS -> new ItemStack(Items.FIREWORK_ROCKET);
			case com.projecthero.mod.ironman.ability.IronManMark3.MINIGUN -> new ItemStack(Items.CROSSBOW);
			case com.projecthero.mod.ironman.ability.IronManMark3.MICRO_MISSILES -> new ItemStack(Items.TARGET);
			case com.projecthero.mod.ironman.ability.IronManMark3.ARSENAL -> new ItemStack(Items.FIREWORK_ROCKET);
			case com.projecthero.mod.ironman.ability.IronManMark3.FLARES -> new ItemStack(Items.GLOWSTONE_DUST);
			case com.projecthero.mod.ironman.ability.IronManMark3.UNIBEAM -> new ItemStack(IronManItems.ARC_REACTOR);
			case com.projecthero.mod.ironman.ability.IronManMark3.WHEEL -> new ItemStack(Items.COMPASS);
			// v0.14.29: Mark 6 / Mark 7 kits
			// v0.15.4: the Mark 6 / Mark 7 modern kit
			case com.projecthero.mod.ironman.ability.IronManMark6.WEAPON, com.projecthero.mod.ironman.ability.IronManMark6.BARRAGE -> new ItemStack(Items.TARGET);
			case com.projecthero.mod.ironman.ability.IronManMark6.FLARES -> new ItemStack(Items.GLOWSTONE_DUST);
			case com.projecthero.mod.ironman.ability.IronManMark6.UNIBEAM, com.projecthero.mod.ironman.ability.IronManMark7.UNIBEAM -> new ItemStack(IronManItems.ARC_REACTOR);
			case com.projecthero.mod.ironman.ability.IronManMark6.WHEEL -> new ItemStack(Items.COMPASS);
			case com.projecthero.mod.ironman.ability.IronManMark7.LASER -> new ItemStack(Items.REDSTONE_TORCH);
			case com.projecthero.mod.ironman.ability.IronManMark8.SENTRY -> new ItemStack(Items.ARMOR_STAND); // v0.15.9
			default -> ItemStack.EMPTY;
		};
	}

	/** The key actually bound to slot {@code i} (tracks rebinds), at most two characters. */
	private static String keyLabel(int i) {
		String text = ModKeyBindings.ABILITY_SLOTS[i].getTranslatedKeyMessage().getString();
		return text.length() > 2 ? text.substring(0, 2) : text;
	}

	private static boolean hasAbility(IronManSuit suit, String abilityId) {
		for (int slot = 1; slot <= 6; slot++) {
			if (abilityId.equals(suit.abilityInSlot(slot))) {
				return true;
			}
		}
		return false;
	}

	private static boolean wearingAnyIronMan(Player player) {
		for (EquipmentSlot slot : new EquipmentSlot[] {
				EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
			if (player.getItemBySlot(slot).getItem() instanceof IronManArmorItem) {
				return true;
			}
		}
		return false;
	}
}
