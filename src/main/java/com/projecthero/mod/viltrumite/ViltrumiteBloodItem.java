package com.projecthero.mod.viltrumite;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.UniquePowers;
import com.projecthero.mod.viltrumitepower.ViltrumitePower;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * v0.18.7: <b>Viltrumite Blood</b>, Thragg's reward (every fighter who hurt him gets one, on Earth or on Viltrum). v0.18.11: held for two
 * seconds it gives the Viltrumite power ({@link ViltrumitePower}). Somebody who has a power already is asked first: the first use only
 * warns, a sneaking use within ten seconds of it goes through. The Blood is used up only when the power is really given.
 */
public class ViltrumiteBloodItem extends Item {
	public static final int USE_TICKS = 40, CONFIRM_TICKS = 200;
	/** Who was warned that his own power goes, and when. */
	private static final Map<UUID, Long> WARNED = new ConcurrentHashMap<>();

	public ViltrumiteBloodItem(Properties properties) {
		super(properties);
	}

	public static void clearSessionState() {
		WARNED.clear();
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player instanceof ServerPlayer p && !mayUse(p)) {
			return InteractionResultHolder.fail(stack);
		}
		return ItemUtils.startUsingInstantly(level, player, hand);
	}

	/** Says why not. Public for the tests. */
	public static boolean mayUse(ServerPlayer p) {
		if (ViltrumitePower.hasPower(p)) {
			say(p, "already", ChatFormatting.GRAY);
			return false;
		}
		if (UniquePowers.refuse(p, ViltrumitePower.KEY)) {
			return false;
		}
		if (!HeroTiers.hasAnyPower(p)) {
			return true;
		}
		long now = p.level().getGameTime();
		Long at = WARNED.get(p.getUUID());
		if (p.isShiftKeyDown() && at != null && now >= at && now - at <= CONFIRM_TICKS) {
			return true;
		}
		WARNED.put(p.getUUID(), now);
		say(p, "replaces", ChatFormatting.YELLOW);
		return false;
	}

	private static void say(ServerPlayer p, String key, ChatFormatting colour) {
		p.displayClientMessage(Component.translatable("message.projecthero.viltrumite_blood." + key).withStyle(colour), false);
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return USE_TICKS;
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.BOW;
	}

	@Override
	public void onUseTick(Level level, LivingEntity e, ItemStack stack, int remaining) {
		if (level instanceof ServerLevel sl && remaining % 10 == 0) {
			sl.sendParticles(ParticleTypes.DAMAGE_INDICATOR, e.getX(), e.getY() + 1.1, e.getZ(), 2, 0.2, 0.3, 0.2, 0.02);
			sl.playSound(null, e.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, net.minecraft.sounds.SoundSource.PLAYERS, 1.2f, 0.7f);
		}
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		if (entity instanceof ServerPlayer p && ViltrumitePower.grant(p)) {
			WARNED.remove(p.getUUID());
			ViltrumitePower.awaken(p);
			if (!p.getAbilities().instabuild) {
				stack.shrink(1);
			}
		}
		return stack;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero.viltrumite_blood.desc").withStyle(ChatFormatting.DARK_RED));
		lines.add(Component.translatable("item.projecthero.viltrumite_blood.use").withStyle(ChatFormatting.GRAY));
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}
}
