package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.armor.SuperheroArmorItem;
import com.projecthero.mod.client.render.SuperheroFirstPersonArm;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * First-person: when the local player wears any {@link SuperheroArmorItem} chestplate, draw the
 * suit's armoured forearm <b>over</b> the bare player hand so the player actually sees the gauntlet
 * (the sleeve / second skin layer is already hidden by {@link PlayerModelMixin}). Injected at the
 * TAIL of {@code renderHand}, where {@code arm} still holds vanilla's fully-animated pose and the
 * pose stack is exactly where the bare arm was just drawn -- so the armour forearm sheathes the hand
 * and tracks every swing / bob / place animation for free.
 *
 * <p>The geometry and texture come from {@link SuperheroFirstPersonArm}, a rebuild of the shared
 * {@code crimson_vanguard} arm bones, so the first-person view matches the in-world GeckoLib model.
 */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererHandMixin {
	/** v0.15.9: tells the Repulsor Boots flight pose that this setupAnim is for the first-person hand (see IronManFlightPose). */
	@Inject(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At("HEAD"))
	private void projecthero$firstPersonHandStart(PoseStack pose, MultiBufferSource buffers, int light,
			AbstractClientPlayer player, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
		com.projecthero.mod.client.ironman.IronManFlightPose.firstPersonHand = true;
	}

	/**
	 * v0.16.7 (user) Mk V Active Camo: the faint first-person arm ({@code ItemInHandRendererCamoMixin}) -- no skin arm, no
	 * sleeve, only the gauntlet drawn translucent in the arm's posed space (the vanilla hand set-up, then cancel).
	 */
	@Inject(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At("HEAD"), cancellable = true)
	private void projecthero$faintCamoHand(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
		if (!com.projecthero.mod.client.ironman.IronManFirstPersonGauntlets.faint
				|| !(player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof SuperheroArmorItem piece)) {
			return;
		}
		PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer) (Object) this).getModel();
		model.attackTime = 0.0f;
		model.crouching = false;
		model.swimAmount = 0.0f;
		model.setupAnim(player, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
		arm.xRot = 0.0f;
		com.projecthero.mod.client.ironman.IronManFlightPose.firstPersonHand = false;
		com.projecthero.mod.client.ironman.IronManFirstPersonGauntlets.render(pose, buffers, light, arm, arm == model.rightArm,
				piece.armorSetId(), player, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
		ci.cancel();
	}

	@Inject(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At("TAIL"))
	private void projecthero$armorOverArm(PoseStack pose, MultiBufferSource buffers, int light,
			AbstractClientPlayer player, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
		com.projecthero.mod.client.ironman.IronManFlightPose.firstPersonHand = false;
		if (player != Minecraft.getInstance().player) {
			return;
		}
		// v0.16.1: record where this drawn first-person wrist is on screen, so web lines leave exactly from it
		com.projecthero.mod.client.spider.FirstPersonWebAnchor.captureArm(pose, arm,
				arm == ((PlayerRenderer) (Object) this).getModel().rightArm);
		// v0.16.7 (user): the Mk VII Silver Centurion's blade on the first-person arm
		com.projecthero.mod.client.ironman.CenturionBladeLayer.renderFirstPerson(pose, buffers, light, player, arm,
				arm == ((PlayerRenderer) (Object) this).getModel().rightArm, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
		// v0.17.7 (user): Micro-Repeaters call -- the shoulder / gauntlet parts building onto your own arm
		com.projecthero.mod.client.ironman.MicroRepeaterClient.renderFirstPersonArm(pose, buffers, light, player, arm,
				arm == ((PlayerRenderer) (Object) this).getModel().rightArm);
		com.projecthero.mod.client.space.suit.SpaceSuitRenderer.renderHand(pose, buffers, light, player, arm,
				arm == ((PlayerRenderer) (Object) this).getModel().rightArm); // v0.18.2
		com.projecthero.mod.client.space.mars.fighters.GladiatorArmorRenderer.renderHand(pose, buffers, light, player, arm,
				arm == ((PlayerRenderer) (Object) this).getModel().rightArm); // v0.18.2
		com.projecthero.mod.client.ironman.extremis.UndersheathView.renderFirstPersonArm(pose, buffers, light, player, ((PlayerRenderer) (Object) this).getModel(),
				arm == ((PlayerRenderer) (Object) this).getModel().rightArm, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)); // v0.18.11: the Extremis inner suit
		ItemStack chest = com.projecthero.mod.client.ironman.IronManSentryClient.drawnPiece(player, EquipmentSlot.CHEST,
				player.getItemBySlot(EquipmentSlot.CHEST)); // v0.18.11: a squad mate's suit round you
		chest = com.projecthero.mod.client.ironman.IronManSentryClient.sleeve(player, arm == ((PlayerRenderer) (Object) this).getModel().rightArm,
				chest, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)); // v0.18.11: the suit catching you out of the air
		if (!(chest.getItem() instanceof SuperheroArmorItem piece)) {
			return;
		}
		if (com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.cloaked(player)) {
			return; // v0.17.7 (user): the Mk V's Cloak -- your own bare arm and sleeve, no gauntlet
		}
		// The Punisher tactical vest is deliberately "clothing only" -- bare forearms, no gauntlet.
		// Its texture has no data at the shared crimson_vanguard arm UVs, so drawing the armoured
		// forearm here was rendering a flat grey sleeve over the hand. Let the vanilla hand show.
		if ("wolverine".equals(piece.armorSetId())
				&& com.projecthero.mod.client.wolverine.WolverineFlesh.active(player, 1.0f)) {
			return; // flesh (or fading-in skin) hand: no suit sleeve over it
		}
		if ("punisher".equals(piece.armorSetId())) {
			return;
		}
		if ("rogue".equals(piece.armorSetId())) {
			return; // v0.18.7: her sleeve is the costume skin's (QuirkFirstPersonArmMixin), gloves on or off
		}
		PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer) (Object) this).getModel();
		boolean rightArm = arm == model.rightArm;
		if (piece instanceof com.projecthero.mod.maxsteel.item.MaxSteelArmorItem) {
			// v0.14.2: Max Steel's own 128x128 sleeve (nanotech reveal included) + the charge orb / arm cannon
			if (com.projecthero.mod.client.maxsteel.MaxSteelReveal.isStealthed(player)) {
				return;
			}
			com.projecthero.mod.armor.ArmorRenderContext.set(player);
			String set;
			try {
				set = piece.armorSetId();
			} finally {
				com.projecthero.mod.armor.ArmorRenderContext.clear();
			}
			com.projecthero.mod.client.render.MaxSteelFirstPersonArm.render(pose, buffers, light, arm, rightArm, set, player);
			if (rightArm) {
				com.projecthero.mod.client.maxsteel.MaxSteelGearLayer.renderFirstPerson(pose, buffers, light, player, arm);
			}
			return;
		}
		// v0.17.4: resolve the set with the wearer known, like the third-person armour renderer does -- Moon Knight's set follows
		// the alter (Mr. Knight's / Jake's sleeve, not always Marc's)
		com.projecthero.mod.armor.ArmorRenderContext.set(player);
		String setId;
		try {
			setId = piece.armorSetId();
		} finally {
			com.projecthero.mod.armor.ArmorRenderContext.clear();
		}
		SuperheroFirstPersonArm.render(pose, buffers, light, arm, rightArm, setId);
	}
}
