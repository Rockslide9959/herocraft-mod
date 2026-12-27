package com.projecthero.mod.city.lair;

import java.util.List;

import com.projecthero.mod.city.big.CityStreets;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** City v2 part 6: what traders know about the hidden bases: a torn scrap is one clue, a whole map leads there. */
public final class LairMapItem extends Item {
	private final boolean whole;

	public LairMapItem(boolean whole, Properties p) {
		super(p);
		this.whole = whole;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack s = player.getItemInHand(hand);
		if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer p)) {
			return InteractionResultHolder.success(s);
		}
		long city = CityStreets.cityOf(server, p.blockPosition());
		if (whole && lair(server, s) != null) {
			return InteractionResultHolder.pass(s); // it is open already
		}
		Lair about = whole ? Lairs.pointer(server, city) : null;
		if (whole ? about == null : !Lairs.tip(server, city, Lairs.MAP, p)) {
			p.displayClientMessage(Component.translatable("item.projecthero." + (whole ? "base_map" : "torn_base_map") + ".nothing").withStyle(ChatFormatting.GRAY), true);
			return InteractionResultHolder.fail(s);
		}
		p.playNotifySound(SoundEvents.BOOK_PAGE_TURN, net.minecraft.sounds.SoundSource.PLAYERS, 1, 0.9f);
		if (whole) {
			Lairs.reveal(server, about, p);
			CompoundTag t = new CompoundTag();
			t.putInt("Base", about.id);
			s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
		} else {
			s.consume(1, p);
		}
		return InteractionResultHolder.consume(s);
	}

	private static Lair lair(ServerLevel level, ItemStack s) {
		CustomData d = s.get(DataComponents.CUSTOM_DATA);
		return d == null || !d.contains("Base") ? null : Lairs.get(level).byId(d.copyTag().getInt("Base"));
	}

	/** In the hand it says how far and which way. */
	@Override
	public void inventoryTick(ItemStack s, Level level, Entity e, int slot, boolean selected) {
		if (!whole || !(e instanceof ServerPlayer p) || level.getGameTime() % 10 != 0 || !(selected || p.getOffhandItem() == s)) {
			return;
		}
		if (!s.has(DataComponents.CUSTOM_DATA)) {
			return;
		}
		Lair l = lair(p.serverLevel(), s);
		if (l == null) {
			p.displayClientMessage(Component.translatable("item.projecthero.base_map.old").withStyle(ChatFormatting.GRAY), true);
			return;
		}
		double dx = l.site.near().getX() + 0.5 - p.getX();
		double dz = l.site.near().getZ() + 0.5 - p.getZ();
		int far = (int) Math.hypot(dx, dz);
		// which way to turn, seen from where they look
		double turn = net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(Math.atan2(-dx, dz)) - p.getYRot());
		String arrow = far < 4 ? "\u2022" : new String[] {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"}[(int) Math.floorMod(Math.round(turn / 45), 8L)];
		int dy = l.doorstep().getY() - p.getBlockY();
		Component level_ = Math.abs(dy) < 4 ? Component.empty() : Component.literal("  " + (dy < 0 ? "\u25BC " : "\u25B2 ") + Math.abs(dy));
		p.displayClientMessage(Component.translatable("item.projecthero.base_map.way", arrow, Lairs.address(p.serverLevel(), l), far).append(level_).withStyle(ChatFormatting.GOLD), true);
	}

	@Override
	public void appendHoverText(ItemStack s, TooltipContext c, List<Component> lines, TooltipFlag f) {
		lines.add(Component.translatable("item.projecthero." + (whole ? "base_map" : "torn_base_map") + ".tip").withStyle(ChatFormatting.GRAY));
	}
}
