package com.projecthero.mod.client.city;

import java.util.List;

import com.projecthero.mod.city.jobs.CityJob;
import com.projecthero.mod.city.jobs.JobItems;
import com.projecthero.mod.city.jobs.JobPayloads;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

/** v0.18.11 City v2 part 5: the Job Board. Seven jobs on the left; the chosen one's ranks, gear and shift on the right. */
final class JobBoardScreen extends CityOfficeScreen {
	private static final int W = 480;
	private static final int H = 282;
	private static final double LEFT = 150;
	private static final double CARD = 34;
	private static final double RX = 168;
	private static final double RW = W - RX - 9;
	private static final double ROWS = 97;
	private static final double ROW = 27.5;

	private int chosen;
	private long clicked;

	private JobBoardScreen(CompoundTag data) {
		super(Component.translatable("block.projecthero.job_board"), data, W, H);
		chosen = Math.max(0, data.getInt("Job"));
	}

	static void show(JobPayloads.Board p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.screen instanceof JobBoardScreen s) {
			s.refresh(p.data());
		} else if (p.open()) {
			mc.setScreen(new JobBoardScreen(p.data()));
		}
	}

	/** (for the films) */
	void choose(int job) {
		chosen = job;
	}

	@Override
	void refresh(CompoundTag fresh) {
		super.refresh(fresh);
		clicked = 0;
	}

	@Override
	protected void closed() {
		send(JobPayloads.Action.CLOSE, 0, 0);
	}

	private static void send(int what, int job, int rank) {
		ClientPlayNetworking.send(new JobPayloads.Action(what, job, rank));
	}

	private static MutableComponent tr(String key, Object... args) {
		return Component.translatable("screen.projecthero.job_board." + key, args);
	}

	private int tasks(CityJob j) {
		int[] all = data.getIntArray("Tasks");
		return j.ordinal() < all.length ? all[j.ordinal()] : 0;
	}

	/** Why not, or "". */
	private String refused(CityJob j) {
		return data.getList("Refused", Tag.TAG_STRING).getString(j.ordinal());
	}

	private static ItemStack icon(CityJob j) {
		Item tool = JobItems.toolOf(j);
		return new ItemStack(tool != null ? tool : j == CityJob.POLICE ? Items.SHIELD : j == CityJob.COURIER ? JobItems.PARCEL : Items.CROSSBOW);
	}

	private int purse() {
		return minecraft.player.getAbilities().instabuild ? Integer.MAX_VALUE : minecraft.player.getInventory().countItem(Items.EMERALD);
	}

	@Override
	protected Component sheet(double mx, double my) {
		window(W, H);
		text(tr("title", data.getString("Name")), 9, 9, BIG, 300, 0, DARK, false);
		text(tr("reputation", data.getInt("Reputation")), W - 10, 12, 1, 150, 1, GREY, false);
		Component hint = null;
		int on = data.getInt("Job");
		for (CityJob j : CityJob.values()) {
			card(j, 32 + j.ordinal() * CARD, j.ordinal() == on, mx, my);
		}
		CityJob job = CityJob.of(chosen);
		inset(RX, 32, RW, H - 41, 0xFFA0A0A0);
		box(RX + 1, 33, RW - 2, 3, job.colour);
		text(job.title(), RX + 7, 41, BIG, 180, 0, 0xFFFFFFFF, true);
		text(Component.translatable("job.projecthero." + job.id() + ".pay"), RX + RW - 7, 44, 1, 125, 1, 0xFFB6F09C, true);
		wrapped(Component.translatable("job.projecthero." + job.id() + ".desc"), RX + 7, 59, 1, RW - 14, 3, 0, 0xFF2E2E2E);
		int rank = CityJob.rank(tasks(job));
		List<CompoundTag> gear = list(data, "Gear").stream().filter(t -> t.getInt("Job") == chosen).toList();
		for (int r = 0; r < CityJob.RANKS; r++) {
			Component h = row(job, r, rank, gear, ROWS + r * ROW, mx, my);
			hint = h == null ? hint : h;
		}
		Component h = shift(job, on, mx, my);
		return h == null ? hint : h;
	}

	private void card(CityJob j, double y, boolean on, double mx, double my) {
		boolean over = in(mx, my, 9, y, LEFT, CARD - 2);
		boolean no = !refused(j).isEmpty();
		inset(9, y, LEFT, CARD - 2, j.ordinal() == chosen ? 0xFFB9C7DD : over ? 0xFFABABAB : 0xFF8B8B8B);
		box(10, y + 1, 3, CARD - 4, j.colour);
		item(icon(j), 17, y + 8, 16);
		text(j.title(), 38, y + 4, 1, 117, 0, 0xFFFFFFFF, true);
		int n = tasks(j);
		int r = CityJob.rank(n);
		text(on ? tr("on_shift") : no ? tr("locked") : j.rankName(r), 38, y + 14, SMALL, 117, 0, on ? 0xFFB6F09C : no ? 0xFFFFC0B0 : 0xFFF0E9B0, true);
		double f = r == CityJob.RANKS - 1 ? 1 : (n - CityJob.from(r)) / (double) (CityJob.from(r + 1) - CityJob.from(r));
		box(38, y + 23, 116, 5, 0xFF000000);
		box(39, y + 24, 114, 3, 0xFF262B33);
		if (f > 0) {
			box(39, y + 24, 114 * f, 3, 0xFF5DBB46);
		}
	}

	private Component row(CityJob job, int r, int rank, List<CompoundTag> gear, double y, double mx, double my) {
		boolean has = r <= rank;
		inset(RX + 6, y, RW - 12, ROW - 2, r == rank ? 0xFF7E93B4 : has ? 0xFF8B8B8B : 0xFF767676);
		int c = has ? 0xFFFFFFFF : 0xFFC2C2C2;
		text(job.rankName(r), RX + 11, y + 4, 1, 104, 0, c, true);
		text(r == 0 ? tr("rank.first") : tr("rank.needs", CityJob.from(r), String.format(java.util.Locale.ROOT, "%.0f%%", CityJob.pay(r) * 100)), RX + 11, y + 15, SMALL, 104, 0, has ? 0xFFF0E9B0 : 0xFFB0B0A0, true);
		CompoundTag g = gear.stream().filter(t -> t.getInt("Rank") == r).findFirst().orElse(null);
		if (g == null) {
			text(tr("rank.tool"), RX + 122, y + 9, 1, RW - 134, 0, c, true);
			return null;
		}
		ItemStack s = ItemStack.parseOptional(minecraft.level.registryAccess(), g.getCompound("Item"));
		int cost = g.getInt("Cost");
		item(s, RX + 120, y + 5, 16);
		text(s.getHoverName(), RX + 141, y + 9, 1, RW - 141 - (has ? 76 : 10), 0, c, true);
		if (has) {
			emerald(RX + RW - 72, y + 7, 12);
			text(number(cost), RX + RW - 59, y + 9, 1, 18, 0, 0xFFFFFFFF, true);
			button(RX + RW - 41, y + 4.5, 30, tr("buy"), purse() >= cost && clicked == 0, mx, my);
		}
		if (in(mx, my, RX + 118, y, RW - 118 - 76, ROW - 2)) {
			MutableComponent all = Component.empty();
			List<Component> lines = s.getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL);
			for (int i = 0; i < lines.size(); i++) {
				all.append(i == 0 ? Component.empty() : Component.literal("\n")).append(lines.get(i));
			}
			return all;
		}
		return null;
	}

	private void button(double x, double y, double w, Component name, boolean can, double mx, double my) {
		boolean over = in(mx, my, x, y, w, 16.4);
		box(x - 0.6, y - 0.6, w + 1.2, 17.6, 0xFF1E1E1E);
		box(x, y, w, 16.4, can ? 0xFF3F6A2E : 0xFF4A4A4A);
		box(x, y, w - 1, 15.4, can ? 0xFFB4DE94 : 0xFF8C8C8C);
		box(x + 1, y + 1, w - 2, 14.4, can ? over ? 0xFF90C46C : 0xFF77AB55 : 0xFF6C6C6C);
		text(name, x + w / 2, y + 4.4, 1, w - 4, 0.5, can ? 0xFFFFFFFF : 0xFFB0B0B0, true);
	}

	private static final double BUTTON = H - 9 - 24;

	private Component shift(CityJob job, int on, double mx, double my) {
		String no = refused(job);
		Component line;
		if (on == chosen) {
			line = tr("status", time(data.getInt("Left")), data.getInt("Done"), data.getInt("Earned"));
		} else if (on >= 0) {
			line = tr("status.other", CityJob.of(on).title());
		} else {
			line = no.isEmpty() ? tr("status.off", data.getInt("Minutes")) : tr("refused." + no, CityJob.DETECTIVE_REPUTATION);
		}
		wrapped(line, RX + 7, BUTTON - 1, 1, RW - 110, 2, 0, no.isEmpty() || on >= 0 ? 0xFF2E2E2E : 0xFF7A1D12);
		button(RX + RW - 93, BUTTON, 86, tr(on >= 0 ? "stop" : "start"), clicked == 0 && (on >= 0 ? on == chosen : no.isEmpty()), mx, my);
		return null;
	}

	static String time(int seconds) {
		return String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
	}

	@Override
	protected boolean click(double x, double y) {
		if (in(x, y, 9, 32, LEFT, CARD * CityJob.values().length)) {
			chosen = Math.min(CityJob.values().length - 1, (int) ((y - 32) / CARD));
			clickSound();
			return true;
		}
		if (clicked != 0) {
			return false;
		}
		CityJob job = CityJob.of(chosen);
		int on = data.getInt("Job");
		if (in(x, y, RX + RW - 93, BUTTON, 86, 16.4) && (on >= 0 ? on == chosen : refused(job).isEmpty())) {
			clicked = 1; // until the server has answered
			clickSound();
			send(on >= 0 ? JobPayloads.Action.STOP : JobPayloads.Action.START, chosen, 0);
			if (on < 0) {
				onClose(); // to work
			}
			return true;
		}
		for (CompoundTag g : list(data, "Gear")) {
			int r = g.getInt("Rank");
			if (g.getInt("Job") == chosen && r <= CityJob.rank(tasks(job)) && purse() >= g.getInt("Cost") && in(x, y, RX + RW - 41, ROWS + r * ROW + 4.5, 30, 16.4)) {
				clicked = 1;
				send(JobPayloads.Action.BUY, chosen, r);
				return true;
			}
		}
		return false;
	}
}
