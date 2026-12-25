package com.projecthero.mod.client.gui;

import com.projecthero.mod.client.squad.SquadLocatorClient;
import com.projecthero.mod.client.squad.SquadClient;
import com.projecthero.mod.network.SquadInfoPayload;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A Bedrock Edition-style locator bar (v0.13.4, reworked into a hairline bar in v0.13.5): a thin line
 * across the top of the screen with every online, same-dimension squadmate's face sitting on it, sliding
 * left/right as you turn to face them (clamped to the bar's edges once they are behind you) and growing
 * or shrinking with distance. Squad members only -- see {@link SquadLocatorClient} for the toggle (a
 * button on the P/roster screen).
 *
 * <p>Purely a client-side render over data the client already has ({@link SquadClient}'s cached
 * roster, refreshed a few times a second by the server): no new networking of its own.
 */
public final class SquadLocatorBarHud {
	/** Thickness of the hairline itself. Faces sit centred on it, well outside these thin bounds. */
	private static final int HAIRLINE_HEIGHT = 3;
	/** v0.13.5: the baseline face size is triple the hairline's thickness; distance then scales a face
	 * up or down around this baseline (see {@link #sizeForDistance}) rather than using it as a fixed
	 * size. */
	private static final int BASE_ICON_SIZE = HAIRLINE_HEIGHT * 3;
	private static final int MIN_ICON_SIZE = Math.round(BASE_ICON_SIZE * 0.7f);
	private static final int MAX_ICON_SIZE = BASE_ICON_SIZE * 2;
	/** Distance range the size scaling is stretched across: at or under this many blocks a face is at
	 * its largest, at or beyond this many blocks it's at its smallest. */
	private static final double NEAR_DISTANCE = 6.0;
	private static final double FAR_DISTANCE = 100.0;

	private static final int BAR_WIDTH = 220;
	private static final int BAR_TOP = 16;
	/** Degrees of turn mapped across the full width of the bar; beyond this the icon just pins to the
	 * nearest edge, exactly like Bedrock's own locator bar does for a target behind you. */
	private static final float HALF_FOV_DEGREES = 70.0f;

	private static final int COLOR_HAIRLINE_BG = 0x80000000;
	private static final int COLOR_BORDER_FRONT = 0xFFE8E8F6;
	private static final int COLOR_BORDER_BEHIND = 0x90888888;
	/** v0.17.5: RGB of a knocked squadmate's frame. */
	private static final int COLOR_KNOCKED = 0xE84A4A;

	private SquadLocatorBarHud() {
	}

	/** Half a face hangs over each end of the bar; and the gap kept to whatever is beside it. */
	private static final int OVERHANG = MAX_ICON_SIZE / 2 + 1, GAP = 6;
	/** The bar stays in the middle while it can be this long there; shorter than that and it moves aside instead. */
	private static final int CENTRED_MIN = 120;

	/** Where the bar is: its middle, the top of its row (faces included) and its length. */
	private record Place(int centerX, int top, int width) {
	}

	/**
	 * v0.18.11: in the middle at the top, as ever -- except under an Iron Man helmet, whose suit block and heading strip are there: then under
	 * the strip (or the boss bars) and right of the block, shorter if it has to be.
	 */
	private static Place place(int guiWidth) {
		IronManHud.TopEdge taken = IronManHud.topEdge();
		if (taken == null) {
			Minecraft client = Minecraft.getInstance();
			// Tony Stark out of his suit: under the boss bars too, as his sentry panel starts under this bar
			int bosses = com.projecthero.mod.ironman.TonyStark.hasPower(client.player) ? IronManVisorHud.bossBars(client) : 0;
			return new Place(guiWidth / 2, bosses > 0 ? Math.max(BAR_TOP, 19 * bosses + 2) : BAR_TOP, BAR_WIDTH);
		}
		int top = Math.max(BAR_TOP, taken.stripBottom() + 2);
		int left = (top < taken.blockBottom() ? taken.blockRight() + GAP : GAP) + OVERHANG;
		int icons = top < HulkbusterUplinkHud.effectsBottom(Minecraft.getInstance().player) ? 25 * mostEffects() : 0;
		int right = guiWidth - icons - GAP - OVERHANG, mid = guiWidth / 2;
		int centred = Math.min(BAR_WIDTH, 2 * Math.min(mid - left, right - mid));
		if (centred >= CENTRED_MIN) {
			return new Place(mid, top, centred);
		}
		int width = Math.max(40, Math.min(BAR_WIDTH, right - left));
		return new Place(left + width / 2, top, width);
	}

	/** The longer of the game's two rows of effect icons in the top right corner. */
	private static int mostEffects() {
		int good = 0, bad = 0;
		for (var e : Minecraft.getInstance().player.getActiveEffects()) {
			if (e.showIcon()) {
				if (e.getEffect().value().isBeneficial()) {
					good++;
				} else {
					bad++;
				}
			}
		}
		return Math.max(good, bad);
	}

	/** v0.18.11: where a panel {@code w} wide at ({@code x}, {@code y}) in the top row has to start: under the bar if it would run into it. */
	public static int clear(int guiWidth, int x, int y, int w) {
		Place at = place(guiWidth);
		int half = at.width() / 2 + OVERHANG + 2;
		return x < at.centerX() + half && x + w > at.centerX() - half && y < at.top() + MAX_ICON_SIZE + 5 && showing() ? at.top() + MAX_ICON_SIZE + 5 : y;
	}

	/** Is the bar on the screen right now? */
	private static boolean showing() {
		Minecraft client = Minecraft.getInstance();
		Player player = client.player;
		if (!SquadLocatorClient.isEnabled() || player == null || client.options.hideGui || !SquadClient.inSquad()
				|| com.projecthero.mod.squad.SquadKnockdown.isKnocked(player)) {
			return false;
		}
		String myDimension = player.level().dimension().location().getPath();
		for (SquadInfoPayload.Member m : SquadClient.get().members()) {
			if (isLocatable(m, player, myDimension)) {
				return true;
			}
		}
		return false;
	}

	public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
		// v0.17.5: knocked down, the top of the screen is the knockdown bar's alone (user: the only indication on screen)
		if (!showing()) {
			return;
		}
		Player player = Minecraft.getInstance().player;
		SquadInfoPayload squad = SquadClient.get();
		String myDimension = player.level().dimension().location().getPath();

		Place at = place(graphics.guiWidth());
		int centerX = at.centerX();
		int halfBar = at.width() / 2;
		int hairlineY = at.top() + MAX_ICON_SIZE / 2 - HAIRLINE_HEIGHT / 2;
		VanillaBars.locator(graphics, centerX, hairlineY + HAIRLINE_HEIGHT / 2, at.width());

		Vec3 look = player.getViewVector(1.0f);
		Vec3 flatLook = new Vec3(look.x, 0.0, look.z);
		if (flatLook.lengthSqr() < 1.0E-6) {
			flatLook = new Vec3(0.0, 0.0, 1.0);
		} else {
			flatLook = flatLook.normalize();
		}
		int hairlineCenterY = hairlineY + HAIRLINE_HEIGHT / 2;

		for (SquadInfoPayload.Member m : squad.members()) {
			if (!isLocatable(m, player, myDimension)) {
				continue;
			}
			double dx = m.x() - player.getX();
			double dz = m.z() - player.getZ();
			double distance = Math.sqrt(dx * dx + dz * dz);

			Vec3 toMember = distance < 1.0E-3 ? flatLook : new Vec3(dx, 0.0, dz).normalize();
			// Signed horizontal angle from the look direction to the member (2D cross/dot trick), so
			// this never has to reverse-engineer Minecraft's yaw-to-world convention by hand.
			double cross = flatLook.x * toMember.z - flatLook.z * toMember.x;
			double dot = flatLook.dot(toMember);
			double relativeDegrees = Math.toDegrees(Math.atan2(cross, dot));

			boolean behind = Math.abs(relativeDegrees) > HALF_FOV_DEGREES;
			double clamped = Math.max(-HALF_FOV_DEGREES, Math.min(HALF_FOV_DEGREES, relativeDegrees));
			float t = (float) (clamped / HALF_FOV_DEGREES);
			int iconSize = sizeForDistance(distance);
			int iconX = centerX + Math.round(t * halfBar) - iconSize / 2;
			int iconY = hairlineCenterY - iconSize / 2;

			PlayerSkin skin = resolveSkin(m.id());
			if (skin != null) {
				PlayerFaceRenderer.draw(graphics, skin, iconX, iconY, iconSize);
			} else {
				graphics.fill(iconX, iconY, iconX + iconSize, iconY + iconSize, 0xFF888888);
			}
			int borderColor = behind ? COLOR_BORDER_BEHIND : COLOR_BORDER_FRONT;
			if (m.knocked()) {
				// v0.17.5: a knocked squadmate's face is washed red with a slowly pulsing red frame
				graphics.fill(iconX, iconY, iconX + iconSize, iconY + iconSize, 0x70C81E1E);
				float pulse = 0.5f + 0.5f * Mth.sin((net.minecraft.Util.getMillis() % 100000L) / 220.0f);
				borderColor = ((int) (0x90 + 0x6F * pulse) << 24) | COLOR_KNOCKED;
			}
			graphics.renderOutline(iconX - 1, iconY - 1, iconSize + 2, iconSize + 2, borderColor);
			// v0.17.5 (user: "if a teammate is further than 150 blocks away from you have a tiny number that shows their distance
			// from you appear below their head if your looking in their direction"): far squadmates you are facing get their
			// distance in blocks, half-size, centred under their face
			if (!behind && Math.abs(relativeDegrees) <= LOOK_CONE_DEGREES) {
				double dy = m.y() - player.getY();
				int blocks = (int) Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz));
				if (blocks > DISTANCE_LABEL_BLOCKS) {
					String label = blocks + "m";
					var font = net.minecraft.client.Minecraft.getInstance().font;
					float scale = 0.5f;
					graphics.pose().pushPose();
					graphics.pose().translate(iconX + iconSize / 2f - font.width(label) * scale / 2f, iconY + iconSize + 2f, 0f);
					graphics.pose().scale(scale, scale, 1f);
					graphics.drawString(font, label, 0, 0, 0xFFE8E8F6, true);
					graphics.pose().popPose();
				}
			}
		}
	}

	/** v0.17.5: a squadmate further than this (blocks) gets a distance label when you face them. */
	private static final int DISTANCE_LABEL_BLOCKS = 150;
	/** v0.17.5: "looking in their direction" -- within this many degrees of straight ahead. */
	private static final double LOOK_CONE_DEGREES = 25.0;

	/** Bigger up close, smaller far away, clamped to a sane size range around {@link #BASE_ICON_SIZE}. */
	private static int sizeForDistance(double distance) {
		double t = Mth.clamp((distance - NEAR_DISTANCE) / (FAR_DISTANCE - NEAR_DISTANCE), 0.0, 1.0);
		return Math.round((float) Mth.lerp(t, MAX_ICON_SIZE, MIN_ICON_SIZE));
	}

	private static boolean isLocatable(SquadInfoPayload.Member m, Player self, String myDimension) {
		return m.online() && !m.id().equals(self.getUUID()) && myDimension.equals(m.dimension());
	}

	private static PlayerSkin resolveSkin(java.util.UUID id) {
		Minecraft client = Minecraft.getInstance();
		if (client.getConnection() == null) {
			return null;
		}
		PlayerInfo info = client.getConnection().getPlayerInfo(id);
		return info == null ? null : info.getSkin();
	}
}
