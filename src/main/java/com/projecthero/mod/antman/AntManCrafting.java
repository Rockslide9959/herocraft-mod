package com.projecthero.mod.antman;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.hero.ReleaseGate;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.joml.Vector3f;

/**
 * v0.18.11: what the Pym Workbench makes. Right-click: Hank Pym's suit from the inventory; holding Hank's suit: the upgrade into
 * Scott Lang's (the suit's wear carries over). Missing anything, it lists what (one short line per item, so it wraps).
 */
public final class AntManCrafting {
	private AntManCrafting() {
	}

	/** {item, count} for Hank Pym's suit. */
	public static Object[][] hankRecipe() {
		return new Object[][] { { Items.LEATHER, 6 }, { Items.IRON_INGOT, 4 }, { AntManItems.RED_PYM_PARTICLES, 3 }, { AntManItems.BLUE_PYM_PARTICLES, 1 },
				{ Items.GLASS_PANE, 1 } };
	}

	/** {item, count} to upgrade Hank's suit into Scott Lang's (Hank's suit itself is held). */
	public static Object[][] scottRecipe() {
		return new Object[][] { { Items.DIAMOND, 2 }, { Items.GOLD_INGOT, 4 }, { AntManItems.RED_PYM_PARTICLES, 4 }, { AntManItems.BLUE_PYM_PARTICLES, 4 } };
	}

	public static void use(ServerPlayer player, BlockPos bench) {
		if (ReleaseGate.hidesFeature(ReleaseGate.ANT_MAN)) {
			player.displayClientMessage(Component.translatable("message.projecthero.antman.bench_dormant").withStyle(ChatFormatting.GRAY), true);
			return;
		}
		ItemStack held = player.getMainHandItem();
		boolean upgrade = held.is(AntManItems.HANK_SUIT);
		Object[][] recipe = upgrade ? scottRecipe() : hankRecipe();
		List<Component> missing = new ArrayList<>();
		for (Object[] row : recipe) {
			Item item = (Item) row[0];
			int need = (Integer) row[1];
			int have = player.getAbilities().instabuild ? need : player.getInventory().countItem(item);
			if (have < need) {
				missing.add(Component.translatable("message.projecthero.antman.bench_need", need - have, new ItemStack(item).getHoverName()));
			}
		}
		if (!missing.isEmpty()) {
			player.sendSystemMessage(Component.translatable(upgrade ? "message.projecthero.antman.bench_missing_scott" : "message.projecthero.antman.bench_missing_hank")
					.withStyle(ChatFormatting.RED));
			for (Component c : missing) {
				player.sendSystemMessage(Component.literal(" - ").append(c).withStyle(ChatFormatting.GRAY));
			}
			if (!upgrade) {
				player.sendSystemMessage(Component.translatable("message.projecthero.antman.bench_upgrade_hint").withStyle(ChatFormatting.DARK_GRAY));
			}
			return;
		}
		if (!player.getAbilities().instabuild) {
			for (Object[] row : recipe) {
				take(player, (Item) row[0], (Integer) row[1]);
			}
		}
		ItemStack made;
		if (upgrade) {
			made = new ItemStack(AntManItems.SCOTT_SUIT);
			made.setDamageValue(Math.min(made.getMaxDamage() - 1, held.getDamageValue()));
			held.shrink(1);
		} else {
			made = new ItemStack(AntManItems.HANK_SUIT);
		}
		if (!player.getInventory().add(made)) {
			player.drop(made, false);
		}
		ServerLevel level = player.serverLevel();
		double x = bench.getX() + 0.5, y = bench.getY() + 1.1, z = bench.getZ() + 0.5;
		level.sendParticles(new DustParticleOptions(new Vector3f(1f, 0.2f, 0.25f), 1f), x, y, z, 20, 0.3, 0.2, 0.3, 0);
		level.sendParticles(new DustParticleOptions(new Vector3f(0.3f, 0.55f, 1f), 1f), x, y, z, 20, 0.3, 0.2, 0.3, 0);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 12, 0.3, 0.2, 0.3, 0.1);
		level.playSound(null, bench, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1f, 1.1f);
		level.playSound(null, bench, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.5f, 1.8f);
		player.displayClientMessage(Component.translatable(upgrade ? "message.projecthero.antman.bench_made_scott" : "message.projecthero.antman.bench_made_hank")
				.withStyle(ChatFormatting.RED, ChatFormatting.BOLD), false);
	}

	private static void take(ServerPlayer player, Item item, int count) {
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize() && count > 0; i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(item)) {
				int n = Math.min(count, s.getCount());
				s.shrink(n);
				count -= n;
			}
		}
	}
}
