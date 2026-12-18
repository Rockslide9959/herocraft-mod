package com.projecthero.mod.client.space.rocket;

import com.projecthero.mod.client.gui.VanillaBars;
import com.projecthero.mod.space.rocket.RocketEntity;
import com.projecthero.mod.space.rocket.RocketMath;
import com.projecthero.mod.space.rocket.RocketMath.Phase;
import com.projecthero.mod.space.rocket.RocketMath.Place;
import com.projecthero.mod.space.rocket.RocketNet;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** v0.18.2: the flight computer: pick a place, see the fuel and who has air for outside, launch. Doesn't pause the game. */
public class RocketScreen extends Screen {
	private static final int W = 300, H = 222, PAD = 10, LIST = 158, ROW = 32;
	private static final int BACK = 0xF41D2950, INNER = 0xFF141B3B, EDGE = 0xFFE2A12E, CREAM = 0xFFEBDFBD, FAINT = 0xFF8FA0C8, GREEN = 0xFF8FE08A, RED = 0xFFFF7A5C, GOLD = 0xFFF0BF4C;

	private RocketNet.Info info;
	private Place pick;
	private Button launch, refuel;

	public RocketScreen(RocketNet.Info info) {
		super(Component.translatable("screen.projecthero.rocket.title"));
		this.info = info;
	}

	void refresh(RocketNet.Info i) {
		info = i;
	}

	private RocketEntity rocket() {
		return minecraft != null && minecraft.level != null && minecraft.level.getEntity(info.rocket()) instanceof RocketEntity r ? r : null;
	}

	/** v0.18.7: Viltrum before the Viltrum Star Chart: "Unknown coordinates", can't be picked. */
	private boolean locked(Place p) {
		return p == Place.VILTRUM && !com.projecthero.mod.space.viltrum.ViltrumUnlock.known(minecraft.player);
	}

	private Place here() {
		return Place.of(minecraft.level.dimension());
	}

	private int left() {
		return (width - W) / 2;
	}

	private int top() {
		return (height - H) / 2;
	}

	@Override
	protected void init() {
		int x = left() + PAD + LIST + 8, w = W - LIST - 2 * PAD - 8, y = top() + H - PAD - 20;
		launch = addRenderableWidget(Button.builder(Component.translatable("screen.projecthero.rocket.launch"), b -> {
			RocketEntity r = rocket();
			if (r != null && pick != null) {
				RocketClient.send(r, RocketNet.Action.LAUNCH, pick.ordinal());
				onClose();
			}
		}).bounds(x, y, w, 20).build());
		refuel = addRenderableWidget(Button.builder(Component.translatable("screen.projecthero.rocket.refuel", info.carried()), b -> {
			RocketEntity r = rocket();
			if (r != null) {
				RocketClient.send(r, RocketNet.Action.REFUEL, 0);
			}
		}).bounds(x, top() + 54, w, 16).build());
		tick();
	}

	@Override
	public void tick() {
		RocketEntity r = rocket();
		if (r == null || r.phase() != Phase.PARKED || minecraft.player.getVehicle() != r) {
			onClose();
			return;
		}
		launch.active = info.pilot() && pick != null && r.fuel() >= RocketMath.needed(here(), pick);
		refuel.active = info.pilot() && info.carried() > 0 && r.fuel() < RocketMath.TANK;
		refuel.setMessage(Component.translatable("screen.projecthero.rocket.refuel", info.carried()));
	}

	private int rowY(int i) {
		return top() + 38 + i * (ROW + 3);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (here() != null && mx >= left() + PAD && mx < left() + PAD + LIST) {
			for (Place p : Place.values()) {
				if (p == Place.VILTRUM && com.projecthero.mod.viltrumite.ViltrumiteMod.held()) {
					continue; // v0.18.7: held back from the public release (ReleaseGate)
				}
				int y = rowY(p.ordinal());
				if (my >= y && my < y + ROW && p != here() && info.pilot() && !locked(p)) {
					pick = p;
					minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.2f));
					tick();
					return true;
				}
			}
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
		int x = left(), y = top();
		g.fill(x - 3, y - 3, x + W + 3, y + H + 3, 0xFF0C1028);
		g.fill(x - 2, y - 2, x + W + 2, y + H + 2, EDGE);
		g.fill(x, y, x + W, y + H, BACK);
		g.fill(x, y, x + W, y + 22, 0xFFA32A28);
		g.fill(x, y + 22, x + W, y + 24, EDGE);
		for (int i = 0; i < 4; i++) { // corner bolts
			int bx = x + (i % 2 == 0 ? 4 : W - 7), by = y + (i < 2 ? 4 : H - 7);
			g.fill(bx, by, bx + 3, by + 3, 0xFF5D4B4A);
			g.fill(bx, by, bx + 2, by + 2, CREAM);
		}
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		RocketEntity r = rocket();
		Place here = here();
		if (r == null || here == null) {
			return;
		}
		int x = left() + PAD;
		g.drawString(font, title, x + 4, top() + 7, CREAM, true);
		Component at = Component.translatable("screen.projecthero.rocket.at", info.at().getX(), info.at().getZ());
		g.drawString(font, at, left() + W - PAD - 4 - font.width(at), top() + 7, GOLD, false);
		g.drawString(font, Component.translatable("screen.projecthero.rocket.where"), x, top() + 28, FAINT, false);
		for (Place p : Place.values()) {
			if (p == Place.VILTRUM && com.projecthero.mod.viltrumite.ViltrumiteMod.held()) {
				continue; // v0.18.7: held back from the public release (ReleaseGate)
			}
			int y = rowY(p.ordinal());
			boolean lock = locked(p);
			boolean hover = mx >= x && mx < x + LIST && my >= y && my < y + ROW && p != here && !lock, chosen = p == pick;
			g.fill(x, y, x + LIST, y + ROW, chosen ? EDGE : hover ? FAINT : lock ? 0xFF4A2228 : 0xFF283A68);
			g.fill(x + 1, y + 1, x + LIST - 1, y + ROW - 1, chosen ? 0xFF2F3F74 : INNER);
			if (lock) {
				// v0.18.7: an unknown world -- a dark cube with a question mark, no distance, no fuel
				g.fill(x + 6, y + 6, x + 26, y + 26, 0xFF2A1416);
				g.fill(x + 6, y + 6, x + 21, y + 26, 0xFF4A1E1E);
				g.drawString(font, "?", x + 13, y + 12, RED, false);
				g.drawString(font, Component.translatable("screen.projecthero.rocket.unknown_world"), x + 34, y + 6, FAINT, false);
				g.drawString(font, Component.translatable("screen.projecthero.rocket.unknown_coords"), x + 34, y + 18, RED, false);
				continue;
			}
			planet(g, x + 6, y + 6, p);
			g.drawString(font, Component.translatable(p.langKey()), x + 34, y + 6, p == here ? FAINT : CREAM, false);
			if (p == here) {
				g.drawString(font, Component.translatable("screen.projecthero.rocket.here"), x + 34, y + 18, FAINT, false);
				continue;
			}
			int need = RocketMath.needed(here, p);
			String d = String.format("%,d m", Math.round(RocketMath.distance(here, p, minecraft.level.getGameTime())));
			g.drawString(font, d, x + 34, y + 18, FAINT, false);
			Component f = Component.translatable("screen.projecthero.rocket.need", need);
			g.drawString(font, f, x + LIST - 6 - font.width(f), y + 18, r.fuel() >= need ? GREEN : RED, false);
		}
		// the right side: the tank, then the crew
		int rx = x + LIST + 8, rw = W - LIST - 2 * PAD - 8;
		g.drawString(font, Component.translatable("projecthero.rocket.fuel", r.fuel(), RocketMath.TANK), rx, top() + 28, GOLD, false);
		VanillaBars.bar(g, rx, top() + 42, rw, r.fuel() / (float) RocketMath.TANK, GOLD);
		if (pick != null && pick != here) {
			int nx = rx + 1 + (rw - 2) * RocketMath.needed(here, pick) / RocketMath.TANK;
			g.fill(Math.min(nx, rx + rw - 2) - 1, top() + 40, Math.min(nx, rx + rw - 2) + 1, top() + 49, CREAM); // what this trip needs, there and home
		}
		int y = top() + 77;
		g.drawString(font, Component.translatable("screen.projecthero.rocket.crew"), rx, y, FAINT, false);
		y += 11;
		for (RocketNet.Crew c : info.crew()) {
			g.drawString(font, font.plainSubstrByWidth(c.name(), rw - 34), rx, y, CREAM, false);
			Component a = c.air() < 0 ? Component.translatable("screen.projecthero.rocket.air_own") : c.air() == 0 ? Component.translatable("screen.projecthero.rocket.air_none")
					: Component.literal(String.format("%d:%02d", c.air() / 60, c.air() % 60));
			g.drawString(font, a, rx + rw - font.width(a), y, c.air() == 0 ? RED : GREEN, false);
			y += 10;
		}
		y = top() + 131;
		Component note = !info.pilot() ? Component.translatable("screen.projecthero.rocket.passenger") : pick == null ? Component.translatable("screen.projecthero.rocket.pick")
				: r.fuel() < RocketMath.needed(here, pick) ? Component.translatable("screen.projecthero.rocket.short", RocketMath.needed(here, pick) - r.fuel())
						: pick != Place.EARTH && info.crew().stream().anyMatch(c -> c.air() == 0) ? Component.translatable("screen.projecthero.rocket.no_air") : pick == Place.EARTH
								? Component.translatable("screen.projecthero.rocket.go_home") : Component.translatable("screen.projecthero.rocket.go");
		for (FormattedCharSequence s : font.split(note, rw)) {
			g.drawString(font, s, rx, y, launch.active ? CREAM : GOLD, false);
			y += 9;
		}
	}

	/** A little cube planet. */
	private static void planet(GuiGraphics g, int x, int y, Place p) {
		int c = 0xFF000000 | p.colour, dark = 0xFF000000 | (p.colour >> 1 & 0x7F7F7F);
		int mark = switch (p) {
			case EARTH -> 0xFF5DAA4C;
			case MOON -> 0xFF9A9A9A;
			case MARS -> 0xFFB0482A;
			case ICY_MOON -> 0xFFEFFBFF;
			case VILTRUM -> 0xFF2A1A1A;
		};
		g.fill(x, y, x + 20, y + 20, dark);
		g.fill(x, y, x + 15, y + 20, c);
		g.fill(x + 2, y + 3, x + 7, y + 8, mark);
		g.fill(x + 5, y + 6, x + 10, y + 11, mark);
		g.fill(x + 3, y + 14, x + 6, y + 17, mark);
		g.fill(x + 11, y + 13, x + 14, y + 18, mark);
		g.fill(x, y, x + 15, y + 1, 0x60FFFFFF);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
