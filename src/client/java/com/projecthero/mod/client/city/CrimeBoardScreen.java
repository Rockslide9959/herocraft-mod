package com.projecthero.mod.client.city;

import java.util.List;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** v0.18.11 City v2 part 4: the police's Crime Board: the week in numbers, who is wanted, and what is going on where. */
final class CrimeBoardScreen extends CityOfficeScreen {
	private static final int W = 580;
	private static final int H = 307;
	private static final int PAPER = 0xFFF4EFDF;
	private static final int INK = 0xFF38332C;
	private static final int FADED = 0xFF7A7365;
	private static final int RED = 0xFFC33A2C;
	private static final int GREEN = 0xFF4E9140;
	private static final int BROWN = 0xFF6B2A20;
	private static final int THREAD = 0xFFB03A2E;

	CrimeBoardScreen(CompoundTag data) {
		super(Component.translatable("block.projecthero.crime_board"), data, W, H);
	}

	private static Component tr(String key, Object... args) {
		return Component.translatable("screen.projecthero.crime_board." + key, args);
	}

	private void paper(double x, double y, double w, double h, int color, boolean pinned) {
		box(x + 1.6, y + 1.6, w, h, 0x60402008);
		box(x, y, w, h, color);
		if (pinned) {
			pin(x + w / 2, y + 0.7);
		}
	}

	private void pin(double x, double y) {
		box(x - 2, y - 2, 5, 5, 0x50000000);
		box(x - 2.6, y - 2.6, 5, 5, 0xFF9A2419);
		box(x - 1.9, y - 1.9, 3.4, 3.4, 0xFFE05A48);
	}

	@Override
	protected Component sheet(double mx, double my) {
		box(-1, -1, W + 2, H + 2, 0xFF1C0F07);
		box(0, 0, W, H, 0xFF3E2412);
		box(5, 5, W - 10, H - 10, 0xFFC48E59);
		for (int j = 0; j < 27; j++) { // cork
			for (int i = 0; i < 51; i++) {
				int r = (i * 73856093 ^ j * 19349663) >>> 5 & 7;
				if (r < 4) {
					box(5 + i * 11.18, 5 + j * 11, 5.6 + r, 3.6, r < 2 ? 0x14FFFFFF : 0x12602800);
				}
			}
		}
		paper(11, 11, 557, 18, PAPER, false);
		pin(17, 20);
		pin(562, 20);
		text(tr("title"), 26, 14.6, 4 / 3.0, 200, 0, BROWN, false);
		text(tr("station", data.getString("Name"), data.getLong("Today") + 1), 554, 16, 1, 300, 1, FADED, false);

		int[] stopped = data.getIntArray("Stopped");
		int[] succeeded = data.getIntArray("Succeeded");
		int won = 0;
		int lost = 0;
		for (int i = 0; i < stopped.length; i++) {
			won += stopped[i];
			lost += succeeded[i];
		}
		figure(0, number(won + lost), "crimes", INK);
		figure(1, number(won), "stopped", GREEN);
		figure(2, number(lost), "succeeded", RED);
		figure(3, won + lost == 0 ? Component.literal("-") : Component.translatable("screen.projecthero.city_table.percent", Math.round(lost * 100f / (won + lost))), "rate", 0xFFA9691F);
		week(stopped, succeeded);
		wanted();

		paper(213, 36, 233, 260, PAPER, true);
		map(217.6, 40.6, 223.8, 250.8);
		active();
		paper(453.5, 172, 114.5, 124, 0xFFDFD0F4, true);
		text(tr("clues"), 510.7, 179, 1, 108, 0.5, 0xFF56398C, false);
		clues();
		return null;
	}

	/** What is known of the hidden bases: how many clues, then the district, then where. */
	private void clues() {
		List<CompoundTag> all = list(data, "Bases");
		int faint = 0xFF5B4C78;
		if (all.isEmpty()) {
			wrapped(tr("clues.none"), 462, 194, SMALL, 98, 9, 0, faint);
			return;
		}
		double step = 10 * size(SMALL);
		for (int i = 0; i < Math.min(2, all.size()); i++) {
			CompoundTag t = all.get(i);
			double y = 192 + i * 51;
			boolean known = t.getBoolean("Known") || t.getBoolean("Beaten");
			int[] found = t.getIntArray("Clues");
			box(460, y, 2.4, 45, t.getBoolean("Beaten") ? GREEN : known ? 0xFF9A5CE0 : 0xFFB9A6D8);
			Component head = t.contains("Kind") ? Component.translatable("event.projecthero.lair.kind." + t.getString("Kind")) : tr("clues.count", found.length, 3);
			text(head, 465, y, 1, 99, 0, 0xFF56398C, false);
			double at = y + 11;
			if (t.getBoolean("Beaten")) {
				text(tr("clues.beaten"), 465, at, SMALL, 99, 0, GREEN, false);
			} else if (known) {
				text(address(t), 465, at, SMALL, 99, 0, faint, false);
				text(Component.literal(t.getInt("X") + ", " + t.getInt("Z")), 465, at + step, SMALL, 99, 0, faint, false);
				if (t.getInt("Prisoners") > 0) {
					text(tr("clues.prisoners", t.getInt("Prisoners")), 465, at + 2 * step, SMALL, 99, 0, RED, false);
				}
			} else {
				at = wrapped(t.getString("District").isEmpty() ? tr("clues.unknown") : tr("clues.district", Component.translatable(t.getString("District"))), 465, at, SMALL, 99, 2, 0, faint);
				if (found.length > 0) {
					wrapped(Component.translatable("event.projecthero.lair.clue." + found[found.length - 1]), 465, at, SMALL, 99, (int) ((y + 47 - at) / step), 0, FADED);
				}
			}
		}
	}

	private void figure(int i, Component n, String key, int color) {
		double s = size(SMALL);
		if (s >= 1) { // no small letters in a small window: two and two, with the words beside the number
			double x = 11 + i % 2 * 98.5;
			double y = 36 + i / 2 * 19;
			paper(x, y, 96.5, 17, PAPER, i < 2);
			text(n, x + 13, y + 5, 1, 24, 0.5, color, false);
			text(tr(key + ".short"), x + 28, y + 5, 1, 68, 0, FADED, false);
			return;
		}
		double x = 11 + i * 49.7;
		paper(x, 36, 46, 36, PAPER, true);
		text(n, x + 23, 41.5, BIG, 43, 0.5, color, false);
		List<?> lines = font.split(tr(key), (int) (44 / s));
		wrapped(tr(key), x + 23, lines.size() > 1 ? 56 : 59, SMALL, 44, 2, 0.5, FADED);
	}

	private void week(int[] stopped, int[] succeeded) {
		paper(11, 79, 195, 96, PAPER, true);
		text(tr("week"), 17, 85, 1, 70, 0, INK, false);
		double w = text(tr("legend.succeeded"), 201, 86, SMALL, 60, 1, FADED, false);
		box(201 - w - 6, 86.5, 4, 4, RED);
		double v = text(tr("legend.stopped"), 201 - w - 12, 86, SMALL, 46, 1, FADED, false);
		box(201 - w - 12 - v - 6, 86.5, 4, 4, GREEN);
		int most = 1;
		for (int i = 0; i < stopped.length; i++) {
			most = Math.max(most, stopped[i] + succeeded[i]);
		}
		double one = Math.min(11, 55.0 / most);
		long today = data.getLong("Today");
		double s = size(SMALL);
		for (int i = 0; i < stopped.length; i++) {
			double x = 21 + i * 26.3;
			long day = today - stopped.length + 1 + i;
			box(x, 160.5, 17, 0.7, 0xFFCFC7B2);
			column(x, 160.5, stopped[i], one, GREEN, s);
			column(x, 160.5 - stopped[i] * one - (stopped[i] > 0 ? 0.7 : 0), succeeded[i], one, RED, s);
			if (day >= 0) {
				text(tr("day." + Math.floorMod(day, 7)), x + 8.5, 163.5, SMALL, 25, 0.5, i == stopped.length - 1 ? INK : FADED, false);
			}
		}
	}

	private void column(double x, double bottom, int n, double one, int color, double s) {
		if (n <= 0) {
			return;
		}
		box(x, bottom - n * one, 17, n * one, color);
		if (n * one >= 9 * s) {
			text(number(n), x + 8.7, bottom - n * one / 2 - 3.6 * s, SMALL, 16, 0.5, 0xFFFFFFFF, true);
		}
	}

	private void wanted() {
		List<CompoundTag> all = list(data, "Wanted");
		if (all.isEmpty()) {
			paper(11, 182, 195, 114, 0xFFE8DAB0, true);
			text(tr("wanted"), 108.5, 192, BIG, 180, 0.5, BROWN, false);
			wrapped(tr("wanted.none"), 108.5, 222, 1, 170, 4, 0.5, FADED);
			return;
		}
		for (int i = 0; i < Math.min(3, all.size()); i++) {
			CompoundTag t = all.get(i);
			double x = 11 + i * 66.5;
			paper(x, 182, 62, 114, 0xFFE8DAB0, true);
			text(tr("wanted"), x + 31, 188, 1, 58, 0.5, BROWN, false);
			box(x + 12, 199, 38, 38, 0xFFB19A62);
			skin(crook(t.getInt("Face")), x + 14, 201, 34, 34, 8, 8, 8, 8);
			skin(crook(t.getInt("Face")), x + 14, 201, 34, 34, 40, 8, 8, 8);
			text(Component.literal(t.getString("Name")), x + 31, 241, 1, 59, 0.5, INK, false);
			boolean wide = size(SMALL) >= 1;
			wrapped(tr("wanted.for", Component.translatable(t.getString("Crime")), address(t)), x + 3, 251.5, SMALL, 58, wide ? 3 : 4, 0, FADED);
			double w = width(number(t.getInt("Bounty")), size(1)) + 13;
			emerald(x + 31 - w / 2, 282, 11);
			text(number(t.getInt("Bounty")), x + 31 - w / 2 + 13, 284, 1, 40, 0, 0xFF2F7D33, false);
		}
	}

	private void active() {
		List<CompoundTag> all = list(data, "Active");
		paper(453.5, 36, 114.5, 129, 0xFFFDF2A0, true);
		text(tr("active"), 510.7, 43, 1, 108, 0.5, INK, false);
		double s = size(SMALL);
		CompoundTag attack = data.getCompound("Attack"); // part 7: a supervillain comes before everything else
		int first = attack.contains("Villain") ? 1 : 0;
		if (first > 0) {
			Component villain = Component.translatable("entity.projecthero.city_villain." + attack.getString("Villain"));
			int minutes = Math.max(1, Math.round(attack.getInt("Seconds") / 60f));
			box(462, 56, 3, 29, 0xFFB31020);
			text(villain, 469.5, 57, 1, 94, 0, 0xFFB31020, false);
			text(attack.getString("District").isEmpty() ? address(attack) : Component.translatable(attack.getString("District")), 469.5, 67, SMALL, 94, 0, 0xFF746B3A, false);
			text(attack.getBoolean("Here") ? tr("attack.now") : tr("attack.soon", minutes), 469.5, 76.4, SMALL, 94, 0, RED, false);
			marker(attack, villain, 0xFFB31020);
		} else if (all.isEmpty()) {
			wrapped(attack.getInt("Shaken") > 0 ? tr("attack.shaken", attack.getInt("Shaken")) : tr("active.none"), 462, 60, SMALL, 98, 9, 0, 0xFF746B3A);
		}
		for (int i = 0; i < all.size(); i++) {
			CompoundTag t = all.get(i);
			Component name = Component.translatable(t.getString("Crime"));
			if (i + first < 3) {
				double y = 56 + (i + first) * 35.5;
				int minutes = t.getInt("Seconds") / 60;
				box(462, y, 3, 29, i == 0 ? 0xFFF0584A : 0xFFF2A83A);
				text(name, 469.5, y + 1, 1, 94, 0, INK, false);
				text(address(t), 469.5, y + 11, SMALL, 94, 0, 0xFF746B3A, false);
				text(minutes == 0 ? tr("active.now") : tr("active.since", minutes), 469.5, y + 20.4, SMALL, 94, 0, RED, false);
			}
			marker(t, name, 0xFFE84A3C);
		}
		for (CompoundTag t : list(data, "Bases")) {
			if (t.getBoolean("Known") && !t.getBoolean("Beaten")) {
				marker(t, Component.translatable("event.projecthero.lair.kind." + t.getString("Kind")), 0xFF9A5CE0);
			}
		}
		markers();
		if (all.size() + first > 3) {
			text(tr("active.more", all.size() + first - 3), 564, 157, SMALL, 80, 1, FADED, false);
		}
		// a thread from the first note to its place on the map, and a ring round it
		if (!all.isEmpty() && data.getBoolean("Big") && CityMapTexture.of(data.getLong("City")) != null) {
			double[] at = onMap(all.get(0));
			if (in(at[0], at[1], 230, 53, 199, 226)) {
				for (int i = 0; i < 260; i++) {
					double a = i * Math.PI / 130;
					double r = 14 + Math.sin(a * 2 + 1) * 1.2;
					box(at[0] + Math.cos(a) * r - 0.7, at[1] + Math.sin(a) * r * 0.92 - 0.7, 1.5, 1.5, 0xFFD6281C);
				}
				double x0 = at[0] + 13;
				double y0 = at[1] - 5;
				double x1 = 455;
				double y1 = 70;
				int n = (int) (Math.hypot(x1 - x0, y1 - y0) * 1.6);
				for (int i = 0; i <= n; i++) {
					double k = i / (double) n;
					box(x0 + (x1 - x0) * k, y0 + (y1 - y0) * k + 36 * k * (1 - k), 1.2, 1.2, THREAD);
				}
				pin(x1, y1);
			}
		}
	}
}
