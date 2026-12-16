package com.projecthero.mod.prison.item;

import java.util.List;

import com.projecthero.mod.prison.block.SecurityGateBlock;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * v0.18.7 Supervillain Prison: a <b>keycard</b> (the prison's own, not the old alarm keycard). The Security Keycard
 * (carried by the Guard Captain) opens Security gates; the Warden's Keycard (carried by the Warden) opens Security and
 * Warden gates. Any prison's card opens any prison's matching gate. Right-click a Security Gate with it.
 */
public class PrisonKeycardItem extends Item {
	private final SecurityGateBlock.Lock level;

	public PrisonKeycardItem(SecurityGateBlock.Lock level, Properties props) {
		super(props);
		this.level = level;
	}

	public SecurityGateBlock.Lock level() {
		return level;
	}

	/** Whether this card opens a gate with {@code lock}. */
	public boolean opens(SecurityGateBlock.Lock lock) {
		return switch (lock) {
			case SECURITY -> level == SecurityGateBlock.Lock.SECURITY || level == SecurityGateBlock.Lock.WARDEN;
			case WARDEN -> level == SecurityGateBlock.Lock.WARDEN;
			default -> false;
		};
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
	}
}
