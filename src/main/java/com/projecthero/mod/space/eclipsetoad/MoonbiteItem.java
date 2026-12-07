package com.projecthero.mod.space.eclipsetoad;

import java.util.List;

import com.projecthero.mod.space.gear.SpaceGear;
import com.projecthero.mod.combat.HeroTargets;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: <b>Moonbite</b>, a cleaver made from one of the Eclipse Toad's teeth. Slow and heavy (a netherite axe's 10 damage, swung a
 * little faster); right-click breathes in: hostile mobs in front of you are dragged to you.
 */
public class MoonbiteItem extends SwordItem {
	public static final double RANGE = 12;
	public static final int COOLDOWN = 12 * 20;

	public MoonbiteItem(Item.Properties props) {
		super(SpaceGear.STAR_ALLOY_TIER, props);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel server) {
			Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
			for (LivingEntity v : server.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RANGE), e -> pulls(player, e))) {
				Vec3 to = v.position().add(0, v.getBbHeight() * 0.5, 0).subtract(eye);
				if (to.length() > RANGE || to.normalize().dot(look) < 0.5) {
					continue;
				}
				double k = 1 - v.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
				Vec3 pull = to.normalize().scale(-Math.min(1.5, 0.35 + to.length() * 0.12) * k);
				v.setDeltaMovement(pull.x, 0.25 * k + pull.y * 0.5, pull.z);
				v.hurtMarked = true;
			}
			for (int i = 0; i < 26; i++) {
				Vec3 p = eye.add(look.scale(2 + server.random.nextDouble() * (RANGE - 3))).add((server.random.nextDouble() - 0.5) * 5, (server.random.nextDouble() - 0.5) * 3,
						(server.random.nextDouble() - 0.5) * 5), d = eye.subtract(p).normalize();
				server.sendParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 0, d.x, d.y, d.z, 0.5);
			}
			server.playSound(null, player, EclipseToads.CROAK, SoundSource.PLAYERS, 0.9f, 1.35f);
			stack.hurtAndBreak(2, player, LivingEntity.getSlotForHand(hand));
		}
		player.getCooldowns().addCooldown(this, COOLDOWN);
		player.swing(hand);
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	public static boolean pulls(Player player, LivingEntity e) {
		return e != player && e.isAlive() && e instanceof net.minecraft.world.entity.monster.Enemy && HeroTargets.ownerOf(e) == null;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero.moonbite.desc").withStyle(ChatFormatting.GRAY));
	}
}
