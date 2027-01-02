package com.projecthero.mod.ironman;

import com.projecthero.mod.attachment.ModAttachments;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * "changes 19": the openable helmet faceplate. Pressing <b>H</b> while wearing any Iron Man armour
 * retracts the helmet to reveal the pilot's face; pressing it again closes it. Purely cosmetic --
 * {@code IRON_MAN_FACEPLATE_OPEN} is a synced-to-everyone, non-persistent boolean attachment, read on
 * the client by {@code SuperheroArmorRenderer.setHelmetHidden} (which hides the GeckoLib helmet's
 * {@code helmet} shell <em>and</em> {@code faceplate} visor bones) and by {@code PlayerModelMixin}
 * (which stops suppressing the wearer's skin overlay while the head is bare).
 *
 * <p>"changes 20": hiding the visor bone alone used to leave the solid helmet boxes covering the
 * face, so the toggle appeared to do nothing -- see {@code SuperheroArmorRenderer.setHelmetHidden}.
 */
public final class IronManFaceplate {
	private IronManFaceplate() {
	}

	public static boolean isOpen(Player player) {
		return player.getAttachedOrElse(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
	}

	/**
	 * v0.16.7 / v0.17.7 (user): the Mk IV Hydro's helmet is sealed under its glass dome -- the faceplate never opens. Either side:
	 * the client then leaves H to its normal power-selector job instead of asking for the visor.
	 */
	public static boolean sealed(Player player) {
		return player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem helm
				&& com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.SUIT.equals(helm.armorSetId());
	}

	/** v0.18.11: does H fold this player's whole helmet away ({@link IronManFoldingHelmet}) instead of only lifting the faceplate? */
	public static boolean folds(Player player) {
		return player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem helm
				&& IronManFoldingHelmet.folds(helm.armorSetId());
	}

	/** v0.18.12 (user: "Yes, hide them"): does a lifted faceplate turn the display off like a helmet that is gone? One switch for the HUD, the outlines and the lock-on. */
	public static final boolean OPEN_FACEPLATE_HIDES_DISPLAY = true;

	/**
	 * v0.18.12 (user: "you should lose your iron man hud and entity glow when not wearing a helmet"): is there a working helmet in front of
	 * the player's eyes? Without one there is no HUD, no outline and no lock-on. Either side; the client also waits for a helmet that is
	 * still on its way ({@code HudFlyIn#up}).
	 */
	public static boolean displayUp(Player player) {
		return player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem
				&& !(isOpen(player) && (OPEN_FACEPLATE_HIDES_DISPLAY || folds(player)))
				&& HulkbusterParts.helmetWorks(player) && !com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.blind(player);
	}

	/** H key. Toggles the visor while any Iron Man armour is worn. Returns whether it moved. */
	public static boolean toggle(ServerPlayer player) {
		if (!IronManArmor.wearingAnyIronMan(player)) {
			return false;
		}
		if (com.projecthero.mod.ironman.entity.HulkbusterPodEntity.building(player)
				|| HulkbusterParts.wearing(player) && com.projecthero.mod.ironman.entity.HulkbusterPodEntity.activePart(player) != null
				|| com.projecthero.mod.ironman.nano.NanoUnit.running(player) || com.projecthero.mod.ironman.nanite.EraFourUnit.running(player) || com.projecthero.mod.ironman.extremis.ExtremisPlates.running(player)
				|| com.projecthero.mod.ironman.hulkbuster2.HulkbusterBuild.of(player).active()) {
			return false; // v0.18.11: a Hulkbuster is still going on round them, or coming off
		}
		if (com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.swap(player).part() == com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.HEAD) {
			return false; // v0.18.11: its helmet is being replaced
		}
		boolean open = !isOpen(player);
		if (open && sealed(player)) {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.hydro_sealed"), true);
			return false;
		}
		player.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, open);
		// v0.14.21: the visor now swings (helmet_open / helmet_close clips) instead of popping -- every viewer gets the clock
		com.projecthero.mod.ironman.suit.IronManSuitFx.faceplateMoved(player);
		boolean folds = folds(player); // v0.18.11: Mk X to XV fold the whole helmet away; the client plays each beat's sound as it passes
		if (player.level() instanceof ServerLevel && !folds) {
			IronManSuitUpSounds.play(player, open ? IronManSuitUpSounds.FACEPLATE_OPEN : IronManSuitUpSounds.FACEPLATE_SHUT, 0.7f, 1.0f);
		}
		player.displayClientMessage(Component.translatable(folds ? open
				? "message.projecthero.ironman.helmet_open" : "message.projecthero.ironman.helmet_closed" : open
				? "message.projecthero.ironman.faceplate_open" : "message.projecthero.ironman.faceplate_closed"), true);
		return true;
	}

	/**
	 * v0.15.3, explicit user request: an open faceplate snaps shut on its own the moment the wearer takes off, uses an
	 * Iron Man ability or takes damage -- the same swing clip and seal sound as pressing H. No-op when it is already
	 * closed, and never during a suit-up (a Suit Platform deploy holds the visor up on purpose until the suit is online).
	 * Returns true if it closed.
	 */
	public static boolean autoClose(ServerPlayer player) {
		if (!isOpen(player) || com.projecthero.mod.ironman.suit.IronManSuitUpManager.assembling(player)) {
			return false;
		}
		player.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		com.projecthero.mod.ironman.suit.IronManSuitFx.faceplateMoved(player);
		if (player.level() instanceof ServerLevel && !folds(player)) {
			IronManSuitUpSounds.play(player, IronManSuitUpSounds.FACEPLATE_SHUT, 0.7f, 1.0f);
		}
		return true;
	}

	/**
	 * v0.15.11, explicit user request: a regular melee hit (left-click attack) on a living thing also snaps an open
	 * faceplate shut, exactly like taking off or using an ability. Wired to {@code AttackEntityCallback} in
	 * {@link #register}; public so the gametests can drive it (mock players never send the attack packet).
	 * Returns true if it closed.
	 */
	public static boolean onMeleeHit(ServerPlayer player, net.minecraft.world.entity.Entity target) {
		if (player.isSpectator() || !(target instanceof net.minecraft.world.entity.LivingEntity living) || !living.isAlive()
				|| target instanceof net.minecraft.world.entity.decoration.ArmorStand
				|| !IronManArmor.wearingAnyIronMan(player)) {
			return false;
		}
		return autoClose(player);
	}

	/** v0.15.11: hooks {@link #onMeleeHit} into the server's attack event (never cancels the attack). */
	public static void register() {
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (!world.isClientSide() && player instanceof ServerPlayer sp) {
				onMeleeHit(sp, entity);
			}
			return net.minecraft.world.InteractionResult.PASS;
		});
	}

	/** Called each tick from {@link IronManSuitTicker}: a faceplate can't stay "open" once the armour is off. */
	public static void reconcile(ServerPlayer player) {
		if (isOpen(player) && !IronManArmor.wearingAnyIronMan(player)) {
			player.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		}
	}
}
