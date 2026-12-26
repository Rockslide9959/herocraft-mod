package com.projecthero.mod.dampener;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** v0.18.11: Power Cuffs, held on somebody for two seconds ({@link Cuffs#useOn} starts it). Moving off them or looking away lets go. */
public class CuffsItem extends Item {
	/** Who is being cuffed, by entity id. */
	private static final Map<UUID, Integer> AIMS = new HashMap<>();
	private static final double REACH = 4.0;

	public CuffsItem(Properties properties) {
		super(properties);
	}

	static void aim(ServerPlayer by, LivingEntity target) {
		AIMS.put(by.getUUID(), target.getId());
	}

	static void clear() {
		AIMS.clear();
	}

	private static LivingEntity target(ServerPlayer by) {
		Integer id = AIMS.get(by.getUUID());
		return id != null && by.level().getEntity(id) instanceof LivingEntity e ? e : null;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return Math.max(1, (int) (DampenerConfig.cuffs().holdSeconds * 20));
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.BLOCK;
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
		if (!(user instanceof ServerPlayer by)) {
			return;
		}
		LivingEntity e = target(by);
		String no = e == null ? "projecthero.cuffs.cant" : Cuffs.refusalWhileCuffing(by, e);
		boolean away = e == null || by.distanceTo(e) > REACH + e.getBbWidth() * 0.5
				|| by.getLookAngle().dot(e.getBoundingBox().getCenter().subtract(by.getEyePosition()).normalize()) < 0.6;
		if (no != null || away) {
			by.stopUsingItem();
			if (e != null) {
				by.displayClientMessage(Component.translatable(no != null ? no : "projecthero.cuffs.moved", e.getDisplayName()).withStyle(ChatFormatting.RED), true);
			}
			return;
		}
		int all = getUseDuration(stack, user);
		by.displayClientMessage(Component.translatable("projecthero.cuffs.cuffing", e.getDisplayName(), (all - left) * 100 / all), true);
		if (e instanceof ServerPlayer p) {
			p.displayClientMessage(Component.translatable("projecthero.cuffs.being_cuffed", by.getDisplayName()).withStyle(ChatFormatting.RED), true);
		}
		if (left % 10 == 0) {
			level.playSound(null, e.getX(), e.getY() + 1, e.getZ(), SoundEvents.CHAIN_STEP, SoundSource.PLAYERS, 0.8f, 1.3f);
		}
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
		if (user instanceof ServerPlayer by) {
			LivingEntity e = target(by);
			AIMS.remove(by.getUUID());
			if (e != null && Cuffs.refusalWhileCuffing(by, e) == null) {
				Cuffs.put(by, e);
				stack.consume(1, by);
			}
		}
		return stack;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero.power_cuffs.desc").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("item.projecthero.power_cuffs.desc_lead").withStyle(ChatFormatting.DARK_GRAY));
	}
}
