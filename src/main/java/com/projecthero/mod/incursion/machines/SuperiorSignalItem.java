package com.projecthero.mod.incursion.machines;

import java.util.List;

import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.incursion.other.SuperiorEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: his friendship, for whoever saved both Earths with the machines: he comes and fights beside them for three minutes. */
public class SuperiorSignalItem extends Item {
	public static final int STAYS = 3600, WAIT = 24000;

	public SuperiorSignalItem(Properties p) {
		super(p);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
		ItemStack stack = p.getItemInHand(hand);
		if (level instanceof ServerLevel l) {
			if (level.dimension() == com.projecthero.mod.incursion.other.OtherEarth.DIMENSION || com.projecthero.mod.server.HeroBorders.borderless(level.dimension())) {
				p.displayClientMessage(Component.translatable("message.projecthero.superior_signal.not_here").withStyle(ChatFormatting.RED), true);
				return InteractionResultHolder.fail(stack);
			}
			Vec3 at = p.position().add(Vec3.directionFromRotation(0, p.getYRot() + 40).scale(3));
			double y = DoombotEntity.groundAt(l, at.x, at.z, p.getY());
			SuperiorEntity s = SuperiorEntity.spawn(l, new Vec3(at.x, Math.abs(y - p.getY()) < 4 ? y : p.getY(), at.z), p.getYRot(), 1, SuperiorEntity.ALLY);
			if (s == null) {
				return InteractionResultHolder.fail(stack);
			}
			s.visits(p, STAYS);
			s.say("called");
			DoomFx.sound(l, s.position(), SoundEvents.COBWEB_PLACE, 1.4f, 1.4f);
			p.getCooldowns().addCooldown(this, WAIT);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.superior_signal.hint").withStyle(ChatFormatting.GRAY));
	}
}
