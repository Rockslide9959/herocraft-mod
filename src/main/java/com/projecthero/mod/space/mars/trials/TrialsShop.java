package com.projecthero.mod.space.mars.trials;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import com.projecthero.mod.space.mars.api.TrialRewards;
import com.projecthero.mod.space.mars.trials.TrialTeam.Member;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/** v0.18.2 Trials of Ares: the quartermaster (Marks) and the warden (surrender, skipping). The list is worked out anew for every click. */
final class TrialsShop {
	static final int MAX_UPGRADE = 3;

	/** Price -1: nothing to buy here now. */
	private record Entry(ItemStack icon, Component name, Component note, int price, BooleanSupplier buy) {
	}

	private TrialsShop() {
	}

	private static MutableComponent text(String key, Object... args) {
		return Component.translatable("projecthero.trials.shop." + key, args);
	}

	private static List<Entry> entries(ServerPlayer p, TrialTeam t, Member m) {
		List<Entry> out = new ArrayList<>();
		ItemStack held = p.getMainHandItem();
		boolean worn = held.isDamaged();
		out.add(new Entry(worn ? held.copy() : new ItemStack(Items.ANVIL), text("repair"), worn ? held.getHoverName() : text("repair.none"), worn ? 15 : -1, () -> {
			held.setDamageValue(0);
			p.playNotifySound(SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.6f, 1f);
			return true;
		}));
		out.add(new Entry(new ItemStack(Items.IRON_SWORD), text("strength", m.strength, MAX_UPGRADE), text("strength.note"), m.strength >= MAX_UPGRADE ? -1 : 25 * (m.strength + 1),
				() -> ++m.strength > 0));
		out.add(new Entry(new ItemStack(Items.GOLDEN_CHESTPLATE), text("vitality", m.vitality, MAX_UPGRADE), text("vitality.note"), m.vitality >= MAX_UPGRADE ? -1 : 25 * (m.vitality + 1),
				() -> ++m.vitality > 0));
		item(out, p, PotionContents.createItemStack(Items.POTION, Potions.STRONG_HEALING), 6);
		item(out, p, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_HEALING), 8);
		item(out, p, new ItemStack(Items.GOLDEN_APPLE), 10);
		item(out, p, new ItemStack(Items.ARROW, 32), 5);
		if (t.match >= 5) {
			item(out, p, new ItemStack(Items.TOTEM_OF_UNDYING), 45);
		}
		for (TrialRewards.Offer o : TrialRewards.offers()) {
			if (t.match >= o.fromMatch()) {
				item(out, p, o.item().get(), o.marks());
			}
		}
		return out;
	}

	private static void item(List<Entry> out, ServerPlayer p, ItemStack s, int price) {
		Component name = s.getCount() > 1 ? Component.literal(s.getCount() + " ").append(s.getHoverName()) : s.getHoverName();
		out.add(new Entry(s, name, Component.empty(), price, () -> {
			Trials.give(p, s.copy());
			return true;
		}));
	}

	static void open(ServerPlayer p, TrialTeam t, boolean shop) {
		send(p, t, shop, true);
	}

	private static void send(ServerPlayer p, TrialTeam t, boolean shop, boolean open) {
		Member m = t.members.get(p.getUUID());
		if (m == null) {
			return;
		}
		List<TrialsNet.Menu.Line> lines = new ArrayList<>();
		if (shop) {
			entries(p, t, m).forEach(e -> lines.add(new TrialsNet.Menu.Line(e.icon, e.name, e.note, e.price)));
		}
		TrialsNet.send(p, new TrialsNet.Menu(shop, open, m.marks, t.match, t.champion, Trials.canSkip(t), t.skipVotes.size(), t.online(p.server).size(),
				t.phase != TrialTeam.Phase.PRISON, m.leaving, lines));
	}

	static void buy(ServerPlayer p, TrialTeam t, Member m, int i) {
		List<Entry> list = entries(p, t, m);
		if (i < 0 || i >= list.size()) {
			return;
		}
		Entry e = list.get(i);
		if (e.price < 0 || m.marks < e.price) {
			p.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.6f, 0.7f);
			if (e.price >= 0) {
				p.displayClientMessage(text("poor").withStyle(ChatFormatting.RED), true);
			}
		} else if (e.buy.getAsBoolean()) {
			m.marks -= e.price;
			TrialsData.get(p.server).setDirty();
			p.playNotifySound(SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.7f, 1.4f);
		}
		send(p, t, true, false);
	}
}
