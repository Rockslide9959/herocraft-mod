package com.projecthero.mod.client.squad;

import com.mojang.blaze3d.systems.RenderSystem;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.network.SquadInfoPayload;
import com.projecthero.mod.squad.SquadKnockdown;
import com.projecthero.mod.squad.SquadKnockdownGiveUpPayload;
import com.projecthero.mod.squad.SquadKnockdownHudPayload;
import com.projecthero.mod.squad.SquadReviveHoldPayload;
import com.projecthero.mod.undead.UndeadFlight;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.5 squad knockdown, client half. Deliberately minimal (user: "the only indication for being knocked on the screen
 * should be a minecraft bar slowly depleting on the top of the screen"):
 * <ul>
 *   <li>The top bar is a real vanilla boss bar the server owns (red, draining over the countdown, white while paused), so it
 *       stacks with raid and boss bars like any other. Nothing else is drawn for a knocked player -- no vignette, no text.</li>
 *   <li>The middle bar, drawn here in the same boss-bar sprites, only appears while something is in progress: green
 *       "Being revived" / "Reviving &lt;name&gt;" while a squadmate holds right-click, red "Giving up" while the knocked player
 *       holds jump (which is also how they discover it: jumping is the first thing anyone tries).</li>
 *   <li>Knocked squadmates get a soft red outline, for squadmates only (see {@link #outlined}).</li>
 * </ul>
 * Jumping, sneaking and sprinting are locked by {@code SquadKnockdownInputMixin} and here; the crawl itself is vanilla's.
 */
public final class SquadKnockdownClient {
	private static final ResourceLocation GREEN_BG = ResourceLocation.withDefaultNamespace("boss_bar/green_background");
	private static final ResourceLocation GREEN_FILL = ResourceLocation.withDefaultNamespace("boss_bar/green_progress");
	private static final ResourceLocation RED_BG = ResourceLocation.withDefaultNamespace("boss_bar/red_background");
	private static final ResourceLocation RED_FILL = ResourceLocation.withDefaultNamespace("boss_bar/red_progress");
	private static final ResourceLocation WHITE_BG = ResourceLocation.withDefaultNamespace("boss_bar/white_background");
	private static final ResourceLocation WHITE_FILL = ResourceLocation.withDefaultNamespace("boss_bar/white_progress");
	private static final int BAR_W = 182;
	private static final int BAR_H = 5;
	/** Where the first label starts: just below the crosshair (which reaches 7 px under the centre). */
	private static final int BAR_BELOW_CENTRE = 12;
	/** The outline knocked squadmates get (squadmates only). */
	public static final int OUTLINE_COLOR = 0xE84A4A;
	/** A HUD state the server has stopped refreshing for this long is dropped. */
	private static final int STALE_TICKS = 10;

	private static SquadKnockdownHudPayload hud = SquadKnockdownHudPayload.none();
	private static long clientTicks;
	private static long hudAt;
	private static int giveUpHeld;
	private static boolean giveUpSent;

	private SquadKnockdownClient() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(SquadKnockdownHudPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					hud = payload;
					hudAt = clientTicks;
				}));
		ClientTickEvents.END_CLIENT_TICK.register(SquadKnockdownClient::tick);
		HudRenderCallback.EVENT.register(SquadKnockdownClient::render);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(SquadKnockdownClient::clear));
	}

	private static void clear() {
		hud = SquadKnockdownHudPayload.none();
		giveUpHeld = 0;
		giveUpSent = false;
	}

	/** Is this client's own player knocked down? */
	public static boolean selfKnocked() {
		Player self = Minecraft.getInstance().player;
		return self != null && SquadKnockdown.isKnocked(self);
	}

	private static void tick(Minecraft client) {
		clientTicks++;
		if (hud.mode() != SquadKnockdownHudPayload.MODE_NONE && clientTicks - hudAt > STALE_TICKS) {
			hud = SquadKnockdownHudPayload.none();
		}
		Player self = client.player;
		if (self == null || !SquadKnockdown.isKnocked(self)) {
			giveUpHeld = 0;
			giveUpSent = false;
			return;
		}
		if (self.isSprinting()) {
			self.setSprinting(false);
		}
		// hold jump to give up (the key itself does nothing while knocked -- see SquadKnockdownInputMixin)
		boolean beingRevived = hud.mode() == SquadKnockdownHudPayload.MODE_KNOCKED && hud.progress() > 0;
		if (client.screen == null && client.options.keyJump.isDown() && !beingRevived) {
			giveUpHeld = Math.min(giveUpHeld + 1, SquadKnockdown.GIVE_UP_TICKS);
			if (giveUpHeld >= SquadKnockdown.GIVE_UP_TICKS && !giveUpSent && ClientPlayNetworking.canSend(SquadKnockdownGiveUpPayload.TYPE)) {
				ClientPlayNetworking.send(SquadKnockdownGiveUpPayload.INSTANCE);
				giveUpSent = true;
			}
		} else {
			giveUpHeld = 0;
			giveUpSent = false;
		}
	}

	private static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		if (client.options.hideGui || client.player == null) {
			return;
		}
		float partial = delta.getGameTimeDeltaPartialTick(false);
		boolean knocked = SquadKnockdown.isKnocked(client.player);
		int y = g.guiHeight() / 2 + BAR_BELOW_CENTRE;
		boolean live = clientTicks - hudAt <= STALE_TICKS;
		if (knocked && live && hud.mode() == SquadKnockdownHudPayload.MODE_KNOCKED && hud.total() > 0) {
			// v0.18.2 (user): the countdown sits right under the crosshair (it was a boss bar at the top): red and draining,
			// white while a squadmate's revive pauses it
			boolean paused = hud.progress() > 0;
			float left = paused ? hud.ticksLeft() : Math.max(0.0f, hud.ticksLeft() - partial);
			Component label = Component.translatable("projecthero.knockdown.bar_time", Mth.ceil(hud.ticksLeft() / 20.0f));
			y = drawBar(g, client.font, label, Mth.clamp(left / hud.total(), 0.0f, 1.0f), paused ? WHITE_BG : RED_BG,
					paused ? WHITE_FILL : RED_FILL, y);
		}
		Component label = null;
		float frac = 0.0f;
		boolean green = true;
		if (hud.mode() == SquadKnockdownHudPayload.MODE_REVIVING && hud.progress() > 0) {
			label = Component.translatable("projecthero.knockdown.reviving", hud.name());
			frac = hud.progress() / (float) Math.max(1, hud.needed()); // the server sends the shared bar every tick
		} else if (knocked && hud.mode() == SquadKnockdownHudPayload.MODE_KNOCKED && hud.progress() > 0) {
			label = Component.translatable("projecthero.knockdown.being_revived");
			frac = hud.progress() / (float) Math.max(1, hud.needed()); // the server sends the shared bar every tick
		} else if (knocked && giveUpHeld > 0) {
			label = Component.translatable("projecthero.knockdown.giving_up");
			frac = (giveUpHeld + (giveUpSent ? 0.0f : partial)) / SquadKnockdown.GIVE_UP_TICKS;
			green = false;
		}
		if (knocked && live && hud.mode() == SquadKnockdownHudPayload.MODE_KNOCKED && hud.progress() == 0 && !hud.name().isEmpty()) {
			// v0.18.11 (user): an Iron Man suit is on its way
			for (net.minecraft.util.FormattedCharSequence line : client.font.split(Component.translatable("projecthero.knockdown.suit_coming", hud.name()), BAR_W)) {
				g.drawString(client.font, line, (g.guiWidth() - client.font.width(line)) / 2, y, 0x7FE9FF, true);
				y += client.font.lineHeight + 1;
			}
			y += 3;
		}
		if (label == null) {
			return;
		}
		drawBar(g, client.font, label, Mth.clamp(frac, 0.0f, 1.0f), green ? GREEN_BG : RED_BG, green ? GREEN_FILL : RED_FILL, y);
	}

	/**
	 * A vanilla boss-bar-style bar, centred, its label wrapped to the bar's width above it, starting at {@code top} (the label's
	 * first line). Returns where the next bar's label may start.
	 */
	private static int drawBar(GuiGraphics g, Font font, Component label, float frac, ResourceLocation bg, ResourceLocation fg, int top) {
		java.util.List<net.minecraft.util.FormattedCharSequence> lines = font.split(label, BAR_W);
		int y = top;
		for (net.minecraft.util.FormattedCharSequence line : lines) {
			g.drawString(font, line, (g.guiWidth() - font.width(line)) / 2, y, 0xFFFFFF, true);
			y += font.lineHeight + 1;
		}
		int x = (g.guiWidth() - BAR_W) / 2;
		RenderSystem.enableBlend();
		g.blitSprite(bg, x, y, BAR_W, BAR_H);
		int fill = Math.round(frac * BAR_W);
		if (fill > 0) {
			g.blitSprite(fg, BAR_W, BAR_H, 0, 0, x, y, fill, BAR_H);
		}
		RenderSystem.disableBlend();
		return y + BAR_H + 5;
	}

	// ---------------------------------------------------------------- the revive click

	/** What a normal player's hand reaches: the least anyone gets on a knocked squadmate, however small they are. */
	private static final double PICK_RANGE = 3.0;
	/** A tall body sees the knocked one small and far below: this much easier to look at per block of extra eye height. */
	private static final double AIM_HELP = 0.15;
	private static final double AIM_HELP_MAX = 2.0;

	/**
	 * v0.18.2: right-click (pressed or held), before any power or item sees it. On a knocked squadmate it is always the revive
	 * hold, sent as our own packet: vanilla's crosshair and interact check stop at a fixed few blocks, which a body with eyes
	 * ten blocks up (a Titan) never reaches the ground with.
	 */
	public static boolean onUse(Minecraft mc) {
		LocalPlayer self = mc.player;
		if (self == null || mc.level == null || mc.getCameraEntity() != self || self.isSpectator() || SquadKnockdown.isKnocked(self)
				|| SquadKnockdown.bodyTaken(self) || BeamClashClient.inClash() || UndeadFlight.isFlying(self)
				|| !ClientPlayNetworking.canSend(SquadReviveHoldPayload.TYPE)) {
			return false;
		}
		Player target = reviveTarget(mc, self);
		if (target == null) {
			return false;
		}
		ClientPlayNetworking.send(new SquadReviveHoldPayload(target.getId()));
		return true;
	}

	/** The knocked squadmate {@code self} is looking at: under the crosshair, or further off for a body with higher eyes. */
	private static Player reviveTarget(Minecraft mc, LocalPlayer self) {
		// (inside a Titan or a mech the crosshair is always on that body itself: look past it)
		if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity().getRootVehicle() != self.getRootVehicle()) {
			// something else in the way gets the click, as ever
			return hit.getEntity() instanceof Player p && outlined(p) ? p : null;
		}
		double extra = SquadKnockdown.extraEyeHeight(self);
		double range = Math.max(self.entityInteractionRange(), PICK_RANGE + extra);
		double help = Math.min(AIM_HELP_MAX, extra * AIM_HELP);
		Vec3 eye = self.getEyePosition();
		Vec3 end = eye.add(self.getViewVector(1.0f).scale(range));
		HitResult block = self.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, self));
		double best = block.getType() == HitResult.Type.MISS ? range * range : block.getLocation().distanceToSqr(eye);
		Player found = null;
		for (Player p : self.level().players()) {
			if (!outlined(p) || !SquadKnockdown.inReach(self, p)) {
				continue;
			}
			AABB box = p.getBoundingBox().inflate(help);
			double d = box.contains(eye) ? 0.0 : box.clip(eye, end).map(at -> at.distanceToSqr(eye)).orElse(Double.MAX_VALUE);
			if (d <= best) {
				best = d;
				found = p;
			}
		}
		return found;
	}

	// ---------------------------------------------------------------- squadmates

	/** Draw the squad-only outline on {@code entity}: a knocked player in this client's squad (never yourself). */
	public static boolean outlined(Entity entity) {
		if (!(entity instanceof Player p) || p == Minecraft.getInstance().player || p.level() == null || !p.level().isClientSide()
				|| !SquadKnockdown.isKnocked(p)) {
			return false;
		}
		for (SquadInfoPayload.Member m : SquadClient.get().members()) {
			if (m.id().equals(p.getUUID())) {
				return true;
			}
		}
		return false;
	}
}
