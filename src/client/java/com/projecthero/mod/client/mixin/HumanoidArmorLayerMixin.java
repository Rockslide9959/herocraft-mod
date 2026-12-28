package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.hero.power.p15.InvisibilityLightHandlers;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Light Manipulation's cloaking hides the whole player, armour included. Vanilla keeps rendering
 * worn armour on an invisible player, so this cancels the armour layer entirely while the wearer is
 * cloaked or dissolved into light by Sparkling Flight, and while a Density Manipulation player is
 * phased (see
 * {@link InvisibilityLightHandlers#hideArmor}). Purely cosmetic; server-side gameplay is untouched.
 */
@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerMixin {
	@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
			at = @At("HEAD"), cancellable = true)
	private void projecthero$hideArmorWhileCloaked(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
			LivingEntity entity, float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
			float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player && com.projecthero.mod.client.ironman.IronManSentryClient.lent(player) == null // v0.18.11: a lent suit shows on anyone
				&& (InvisibilityLightHandlers.hideArmor(player)
				// v0.11.18: the Symbiote's sneak-cloak -- the GeckoLib suit would otherwise stay visible on an invisible host
				|| (player.isInvisible() && com.projecthero.mod.symbiote.Symbiote.isActive(player))
				// v0.16.1: the Iron Man Chameleon Cloak / Chameleon Effect (Mark 5 Stealth, Mark 6 Centurion) hides the suit too
				|| (player.isInvisible() && com.projecthero.mod.ironman.IronManArmor.wearingAnyIronMan(player))
				// v0.17.7 (user): the Mk V's Cloak -- the suit is still worn, but every viewer sees a normal player
				|| com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.cloaked(player)
				// v0.18.2: in the Adamantium Chamber the metal running over him is the scene
				|| (player instanceof net.minecraft.client.player.AbstractClientPlayer cp && com.projecthero.mod.client.wolverine.WolverineSkinLayer.hidesArmour(cp))
				// v0.10.10: and while phasing -- opaque armour floating around a see-through body
				// (see LivingEntityPhaseMixin) looks like a bug rather than a power.
				|| com.projecthero.mod.hero.power.p18.DensityManipulationHandlers.phasing(player)
				// v0.15.13: Nova's uniform is drawn over the body itself -- worn armour would cover it
				|| com.projecthero.mod.client.nova.NovaSuitRender.hidesSkinOverlay(player)
				// v0.16.5: and Ghost Rider's
				|| com.projecthero.mod.client.ghostrider.GhostRiderRender.hidesSkinOverlay(player)
				// v0.16.6: and the Miraculous suits
				|| com.projecthero.mod.client.miraculous.MiraculousClient.hidesSkinOverlay(player)
				|| com.projecthero.mod.client.dinocharge.RangerClient.hidesSkinOverlay(player) // v0.18.7
				|| com.projecthero.mod.client.cyborg.CyborgRender.hidesSkinOverlay(player)
				|| com.projecthero.mod.client.arthur.ArthurFormRender.hidesArmour(player) // v0.18.5 the Arthur Pendragon form
				|| com.projecthero.mod.client.blackpanther.BlackPantherRender.hidesSkinOverlay(player) // v0.17.3
				|| com.projecthero.mod.client.doomarmour.DoomArmourRender.hidesSkinOverlay(player) // v0.18.11
				|| com.projecthero.mod.client.bluebeetle.BlueBeetleRender.hidesSkinOverlay(player)
				// v0.17.1: and the Falcon's suit (the full gear set is drawn as the suit, not as armour)
				|| com.projecthero.mod.client.falcon.FalconRender.hidesSkinOverlay(player)
				|| com.projecthero.mod.client.ironman.extremis.UndersheathView.previewing() // v0.18.11 the colour tab shows the inner suit alone
				|| com.projecthero.mod.client.ironman.nano.NanoView.hidesArmour(player) // v0.18.11 the Mk XII growing out of its chest unit
				|| com.projecthero.mod.client.sentry.SentrySuitLayer.hidesArmour(player) // v0.18.11 the Sentry's suit of light
				|| com.projecthero.mod.client.antman.AntManRender.hidesSkinOverlay(player))) { // v0.18.11 the Ant-Man suit
			ci.cancel();
		}
	}
}
