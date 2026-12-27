package com.projecthero.mod.client.city;

import java.util.List;

import com.projecthero.mod.city.CityOfficePayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;

/** v0.18.11 City v2 part 4: the mayor's City Table. How the City is doing, projects to pay for, and every builder team's four steps. */
final class CityTableScreen extends CityOfficeScreen {
	private static final int W = 538;
	private static final int H = 300;
	private static final int DARK = 0xFF404040;
	private static final int GREY = 0xFF7B7B7B;
	private static final String[] STEPS = {"hole", "ground", "street", "walls"};
	private static final String[] RANKS = {"newcomer", "known", "trusted", "respected", "hero"};
	private static final int[] RANK_FROM = {0, 150, 400, 750, 1000};
	private static final double CARDS = 169;
	private static final double CARD = 40.4;
	private static final ResourceLocation VILLAGER = ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png");

	private double scrolled;
	private long clicked;

	CityTableScreen(CompoundTag data) {
		super(Component.translatable("block.projecthero.city_table"), data, W, H);
	}

	@Override
	protected void start() {
		List<CompoundTag> teams = list(data, "Teams");
		if (!teams.isEmpty()) {
			lookAt(teams.stream().mapToInt(t -> t.getInt("X") - data.getInt("X0")).average().orElse(0), teams.stream().mapToInt(t -> t.getInt("Z") - data.getInt("Z0")).average().orElse(0));
		}
	}

	@Override
	void refresh(CompoundTag fresh) {
		super.refresh(fresh);
		clicked = 0;
	}

	private static Component tr(String key, Object... args) {
		return Component.translatable("screen.projecthero.city_table." + key, args);
	}

	@Override
	protected Component sheet(double mx, double my) {
		double l = line();
		box(-3 * l, -2 * l, W + 6 * l, H + 4 * l, 0xFF000000);
		box(-2 * l, -3 * l, W + 4 * l, H + 6 * l, 0xFF000000);
		box(0, 0, W, H, 0xFF555555);
		box(0, 0, W - 1, H - 1, 0xFFFFFFFF);
		box(1, 1, W - 2, H - 2, 0xFFC6C6C6);
		text(Component.translatable("screen.projecthero.city_table.title", data.getString("Name")), 9, 9, BIG, 400, 0, DARK, false);
		text(tr("place"), W - 10, 12, 1, 110, 1, GREY, false);
		boolean known = data.contains("People");
		Component unknown = tr(data.getBoolean("Big") ? "unknown" : "older");
		int full = Math.max(1, data.getInt("Full"));
		bar(31, tr("villagers"), known ? tr("of", number(data.getInt("People")), number(full)) : unknown, known ? data.getInt("People") / (double) full : 0, 0xFF5DBB46);
		bar(58, tr("safety"), known ? tr("percent", data.getInt("Safety")) : unknown, data.getInt("Safety") / 100.0, 0xFF4A92DC);
		int rep = data.getInt("Reputation");
		int rank = 0;
		while (rank < 4 && rep >= RANK_FROM[rank + 1]) {
			rank++;
		}
		bar(85, tr("reputation"), tr("reputation.value", rep, tr("rank." + RANKS[rank])), rep / 1000.0, 0xFFDFA437);
		int still = data.getInt("Left");
		int rebuilt = data.getInt("Rebuilt");
		bar(112, tr("damage"), still == 0 ? tr("damage.none") : tr("damage.left", number(still)), still == 0 ? 1 : rebuilt / (double) (rebuilt + still), 0xFFC87E4B);
		text(tr("week"), 9, 144, 1, 200, 0, DARK, false);
		int[] week = data.getIntArray("Week");
		tile(9, "born", known ? week[0] : -1, 0xFF5DBB46);
		tile(90, "moved_in", known ? week[1] : -1, 0xFF4A92DC);
		tile(171, "died", known ? week[2] : -1, 0xFFCF4B3C);
		text(tr("projects"), 9, 199, 1, 200, 0, DARK, false);
		Component hint = null;
		List<CompoundTag> projects = list(data, "Projects");
		if (projects.isEmpty()) {
			inset(9, 211, 240, 76, 0xFF8B8B8B);
			wrapped(tr(data.getBoolean("Big") ? "unknown.long" : "older.long"), 129, 226, 1, 220, 4, 0.5, 0xFFFFFFFF);
		}
		for (int i = 0; i < projects.size(); i++) {
			Component h = project(projects.get(i), 211 + i * 26.4, mx, my);
			hint = h == null ? hint : h;
		}
		box(261, 32, 267, 120, 0xFF373737);
		box(262, 33, 266, 119, 0xFFFFFFFF);
		map(262, 33, 265, 118);
		teams();
		return hint;
	}

	private void bar(double y, Component name, Component value, double full, int color) {
		double w = text(name, 9, y, 1, 110, 0, DARK, false);
		text(value, 249, y, 1, 236 - w, 1, DARK, false);
		box(9, y + 11, 240, 9, 0xFF000000);
		box(10, y + 12, 238, 7, 0xFF262B33);
		double f = Mth.clamp(full, 0, 1) * 238;
		if (f > 0) {
			box(10, y + 12, f, 7, color);
			box(10, y + 12, f, 1.6, light(color));
		}
	}

	private static int light(int c) {
		return 0xFF000000 | Math.min(255, (c >> 16 & 255) + 34) << 16 | Math.min(255, (c >> 8 & 255) + 34) << 8 | Math.min(255, (c & 255) + 34);
	}

	private void inset(double x, double y, double w, double h, int color) {
		box(x, y, w, h, 0xFFFFFFFF);
		box(x, y, w - 1, h - 1, 0xFF373737);
		box(x + 1, y + 1, w - 2, h - 2, color);
	}

	private void tile(double x, String key, int n, int color) {
		inset(x, 155, 77, 36, 0xFF8B8B8B);
		box(x, 155, 76, 2, color);
		text(n < 0 ? Component.literal("-") : number(n), x + 38.5, 160, BIG, 72, 0.5, 0xFFFFFFFF, true);
		text(tr(key), x + 38.5, 179, SMALL, 72, 0.5, 0xFFFFFFFF, true);
	}

	private static Component title(CompoundTag p) {
		return switch (p.getInt("Id")) {
			case 0 -> tr("project.officers");
			case 1 -> p.getString("District").isEmpty() ? tr("project.lights_all") : tr("project.lights", Component.translatable("city.projecthero.district." + p.getString("District")));
			default -> tr("project.hospital");
		};
	}

	private static String key(CompoundTag p) {
		return new String[] {"officers", "lights", "hospital"}[Mth.clamp(p.getInt("Id"), 0, 2)];
	}

	private boolean affords(CompoundTag p) {
		return minecraft.player.getAbilities().instabuild || minecraft.player.getInventory().countItem(Items.EMERALD) >= p.getInt("Cost");
	}

	private Component project(CompoundTag p, double y, double mx, double my) {
		boolean done = p.getBoolean("Done");
		inset(9, y, 240, 24.4, 0xFF8B8B8B);
		text(title(p), 14, y + 3.5, 1, done ? 180 : 158, 0, 0xFFFFFFFF, true);
		text(tr("project." + key(p) + ".effect"), 14, y + 14, SMALL, done ? 180 : 158, 0, 0xFFF0E9B0, true);
		if (done) {
			text(tr("done"), 244, y + 8, 1, 46, 1, 0xFFB6F09C, true);
		} else {
			emerald(175, y + 6, 12);
			text(number(p.getInt("Cost")), 189, y + 8, 1, 24, 0, 0xFFFFFFFF, true);
			boolean can = affords(p) && clicked == 0;
			boolean over = in(mx, my, 215, y + 4, 29, 16.4);
			box(214.4, y + 3.4, 30.2, 17.6, 0xFF1E1E1E);
			box(215, y + 4, 29, 16.4, can ? 0xFF3F6A2E : 0xFF4A4A4A);
			box(215, y + 4, 28, 15.4, can ? 0xFFB4DE94 : 0xFF8C8C8C);
			box(216, y + 5, 27, 14.4, can ? over ? 0xFF90C46C : 0xFF77AB55 : 0xFF6C6C6C);
			text(tr("pay"), 229.5, y + 8.4, 1, 27, 0.5, can ? 0xFFFFFFFF : 0xFFB0B0B0, true);
			if (over && !affords(p)) {
				return tr("too_little", p.getInt("Cost"), minecraft.player.getInventory().countItem(Items.EMERALD));
			}
		}
		return in(mx, my, 9, y, 200, 24.4) ? tr("project." + key(p) + ".long", p.getInt("Count")) : null;
	}

	private void teams() {
		List<CompoundTag> teams = list(data, "Teams");
		double w = text(tr("builders", data.getInt("AtWork"), data.getInt("Builders")), 262, 156, 1, 266, 0, DARK, false);
		if (teams.size() > 3) {
			text(tr("scroll"), 528, 157, SMALL, 258 - w, 1, GREY, false);
		}
		for (int i = 0; i < teams.size(); i++) {
			marker(teams.get(i), tr("team", i + 1), 0xFFFFC84A);
		}
		markers();
		if (teams.isEmpty()) {
			inset(262, CARDS, 266, 118, 0xFF9A9A9A);
			wrapped(tr(data.getInt("Left") == 0 ? "quiet" : "waiting"), 395, CARDS + 44, 1, 236, 4, 0.5, 0xFFFFFFFF);
			return;
		}
		scrolled = Mth.clamp(scrolled, 0, Math.max(0, teams.size() - 3) * CARD);
		clip(262, CARDS, 266, 3 * CARD);
		for (int i = 0; i < teams.size(); i++) {
			double y = CARDS + i * CARD - scrolled;
			if (y > CARDS - CARD && y < CARDS + 3 * CARD) {
				card(teams.get(i), i + 1, y);
			}
		}
		g.disableScissor();
	}

	private void card(CompoundTag t, int n, double y) {
		double x = 262;
		int step = Mth.clamp(t.getInt("Step"), 0, 3);
		inset(x, y, 266, 38.4, 0xFFA0A0A0);
		skin(VILLAGER, x + 5, y + 5, 16, 16, 8, 9, 8, 8);
		skin(VILLAGER, x + 11, y + 15, 4, 6, 26, 2, 2, 3);
		box(x + 5, y + 4, 16, 5, 0xFFF1D21C);
		box(x + 4, y + 9, 18, 1.6, 0xFFD4B210);
		text(tr("team.at", n, address(t)), x + 26, y + 4, 1, 136, 0, 0xFFFFFFFF, true);
		text(tr("step." + STEPS[step] + ".doing"), x + 26, y + 13.6, SMALL, 136, 0, 0xFFF0E9B0, true);
		int percent = t.getInt("Percent");
		box(x + 165, y + 7, 66, 9, 0xFF000000);
		box(x + 166, y + 8, 64, 7, 0xFF262B33);
		box(x + 166, y + 8, 64 * percent / 100.0, 7, 0xFFDFA437);
		text(tr("percent", percent), x + 262, y + 7.6, 1, 30, 1, 0xFFFFFFFF, true);
		for (int i = 0; i < 4; i++) {
			double sx = x + 5 + i * 64.6;
			box(sx, y + 24, 61.6, 10.6, 0xFF3A3A3A);
			box(sx + 1, y + 25, 59.6, 8.6, i < step ? 0xFF4C9A3B : i == step ? 0xFFD98718 : 0xFF7C7C7C);
			int c = i <= step ? 0xFFFFFFFF : 0xFFC8C8C8;
			if (i < step) { // a tick
				for (int k = 0; k < 6; k++) {
					box(sx + 5 + k, y + 28.6 + (k < 2 ? k : 4 - k) - 0.6 * 0, 1.2, 1.4, c);
				}
			} else if (i == step) {
				for (int k = 0; k < 3; k++) {
					box(sx + 5 + k * 2.6, y + 28.6, 1.5, 1.5, c);
				}
			} else {
				box(sx + 5, y + 27.3, 4, 4, c);
				box(sx + 5.8, y + 28.1, 2.4, 2.4, 0xFF7C7C7C);
			}
			double s = size(SMALL);
			text(tr("step." + STEPS[i]), sx + 35, y + 29.6 - 4 * s, SMALL, 46, 0.5, c, true);
		}
	}

	@Override
	protected boolean click(double x, double y) {
		List<CompoundTag> projects = list(data, "Projects");
		for (int i = 0; i < projects.size(); i++) {
			CompoundTag p = projects.get(i);
			if (!p.getBoolean("Done") && affords(p) && clicked == 0 && in(x, y, 215, 211 + i * 26.4 + 4, 29, 16.4)) {
				clicked = 1; // until the server has answered
				clickSound();
				ClientPlayNetworking.send(new CityOfficePayload.Action(p.getInt("Id")));
				return true;
			}
		}
		return false;
	}

	@Override
	protected boolean wheel(double x, double y, double by) {
		if (in(x, y, 262, CARDS, 266, 3 * CARD)) {
			scrolled -= by * CARD / 2;
			return true;
		}
		return false;
	}
}
