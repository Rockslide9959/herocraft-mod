package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.armor.SuperheroArmorItem;
import com.projecthero.mod.ironman.IronManFaceplate;
import com.projecthero.mod.ironman.item.IronManArmorItem;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Hides the wearer's skin <em>second layer</em> (the outer overlay -- hat, jacket, sleeves, trousers)
 * on any body region covered by a custom {@link SuperheroArmorItem}. The shared GeckoLib suit model
 * (crimson_vanguard) is a fitted humanoid shell; the vanilla overlay sits a fraction proud of the
 * base skin and otherwise showed through it as a translucent fringe around the arms and torso, which
 * made the suit read as scruffy.
 *
 * <p>Applied per body region, keyed off which armour slot actually holds a superhero piece -- a lone
 * helmet still leaves the body overlay intact. The base (first) skin layer is untouched.
 *
 * <p>Runs at {@code setupAnim} TAIL, i.e. after vanilla's {@code setModelProperties} has switched the
 * overlay parts on from the player's skin-customisation options, so this reliably wins. It fires in
 * third person and -- because {@code PlayerRenderer.renderHand} also routes through {@code setupAnim}
 * -- suppresses the first-person sleeve too, leaving the field clear for the armoured forearm drawn
 * by {@link com.projecthero.mod.client.render.SuperheroFirstPersonArm}. Cosmetic only.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin<T extends LivingEntity> {
	/** v0.18.2: another suit's or costume's head covers the wearer's own, so a Saiyan's hair must not poke out of it. */
	@Unique
	private static boolean projecthero$headCovered;

	/** v0.18.11: this model's head is drawn at a Hulkbuster pilot's own size right now. */
	@Unique
	private boolean projecthero$pilotHead;

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$hideSkinOverlayUnderArmor(T entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (!(entity instanceof Player player)) {
			return;
		}
		// Access the overlay parts by casting rather than @Shadow: "hat" is declared on the SUPERclass
		// HumanoidModel, and Mixin resolves @Shadow fields only against the target class itself, so
		// shadowing it threw "@Shadow field hat was not located in the target class" at APPLY time and
		// took the whole client down during the resource reload. The fields are all public, so a plain
		// cast reaches every one of them (inherited or not) with no Mixin involvement.
		PlayerModel<?> model = (PlayerModel<?>) (Object) this;
		com.projecthero.mod.client.antman.AntManRender.pose(player, model); // v0.18.11 round 10: the suit-up's hand to the chest, the Giant Fist
		com.projecthero.mod.client.antman.AntManRender.hideCovered(player, model);
		// v0.15.11: the shared model's hat part is drawn whole unless an open Iron Man faceplate says otherwise (below)
		com.projecthero.mod.client.render.FrontFaceOnlyPart.set(model.hat, false);
		// v0.16.7: a worn Quirk hero suit piece hides the wearer's outer layer only on the parts it covers (and the
		// Dark Shadow bird head the hat layer)
		boolean hat = model.hat.visible;
		model.hat.visible = true;
		com.projecthero.mod.client.quirk.QuirkCostume.hideCoveredOverlay(player, model);
		// v0.17.7 (user): a Micro-Repeaters part latched on covers the outer layer under it
		com.projecthero.mod.client.ironman.MicroRepeaterClient.hideOverlays(player, model);
		com.projecthero.mod.client.space.suit.SpaceSuitRenderer.hideOverlays(player, model); // v0.18.2
		com.projecthero.mod.client.space.mars.fighters.GladiatorArmorRenderer.hideOverlays(player, model); // v0.18.2
		if (com.projecthero.mod.client.ironman.IronManSentryClient.lent(player) != null) { // v0.18.11: in a suit a squad mate sent them
			model.hat.visible = model.jacket.visible = model.leftSleeve.visible = model.rightSleeve.visible = false;
			model.leftPants.visible = model.rightPants.visible = false;
		}
		projecthero$headCovered = !model.hat.visible;
		model.hat.visible &= hat;
		if (com.projecthero.mod.client.ironman.extremis.ExtremisSuitUp.pressed(player)) { // v0.18.11: his clothes lie flat under the Extremis inner suit; his hair stays until the helmet is there
			model.jacket.visible = model.leftSleeve.visible = model.rightSleeve.visible = model.leftPants.visible = model.rightPants.visible = false;
			if (com.projecthero.mod.client.ironman.extremis.ExtremisSuitUp.active(player) || com.projecthero.mod.client.ironman.extremis.UndersheathView.previewing()) {
				return;
			}
		}
		// Max Steel's suit-up / suit-down is a pixel-by-pixel reveal -- the player's own skin (second
		// layer included) must stay visible underneath while the suit forms, so do not suppress it
		// until the reveal has settled.
		// v0.15.13: Nova's uniform is a second skin drawn a hair over the first -- the wearer's own overlay layer (hair, hat,
		// jacket, sleeves, trousers) would poke through it, so it is hidden whenever any of the uniform is on
		if (com.projecthero.mod.client.nova.NovaSuitRender.hidesSkinOverlay(player)
				// v0.16.5: Ghost Rider is drawn the same way
				|| com.projecthero.mod.client.ghostrider.GhostRiderRender.hidesSkinOverlay(player)
				|| com.projecthero.mod.client.miraculous.MiraculousClient.hidesSkinOverlay(player)
				|| com.projecthero.mod.client.dinocharge.RangerClient.hidesSkinOverlay(player) // v0.18.7
				|| com.projecthero.mod.client.quirk.QuirkClient.hidesSkinOverlay(player)
				|| com.projecthero.mod.client.blackpanther.BlackPantherRender.hidesSkinOverlay(player) // v0.17.3
				|| com.projecthero.mod.client.doomarmour.DoomArmourRender.hidesSkinOverlay(player) // v0.18.11 Doom's Armour
				|| com.projecthero.mod.client.bluebeetle.BlueBeetleRender.hidesSkinOverlay(player)
				|| com.projecthero.mod.client.falcon.FalconRender.hidesSkinOverlay(player) // v0.17.1
				|| com.projecthero.mod.client.antman.AntManRender.hidesSkinOverlay(player) // v0.18.11
				|| com.projecthero.mod.client.doctorfate.FateSuitLayer.hidesSkinOverlay(player) // v0.17.3 the DCEU skin suit
				|| com.projecthero.mod.client.vision.VisionSuitLayer.hidesSkinOverlay(player) // v0.17.3 Vision (not under the whole Human Hologram)
				|| com.projecthero.mod.client.adamwarlock.AdamWarlockSuitLayer.hidesSkinOverlay(player) // v0.18.2 Adam Warlock
				|| com.projecthero.mod.client.arthur.ArthurFormRender.hidesSkinOverlay(player)) { // v0.18.2 Arthur Pendragon (v0.18.7: under the uniform, and while it forms)
			projecthero$headCovered = true;
			model.hat.visible = false;
			model.jacket.visible = false;
			model.leftSleeve.visible = false;
			model.rightSleeve.visible = false;
			model.leftPants.visible = false;
			model.rightPants.visible = false;
			if (com.projecthero.mod.client.ghostrider.GhostRiderRender.hidesHead(player)) {
				model.head.visible = false; // v0.18.11: his face is melting off -- GhostRiderLayer draws what is left of it
			}
			// v0.17.3 tester round: Black Panther unmasked (Shift+N) -- the suit's head isn't drawn, so the wearer's hat / hair shows
			if (com.projecthero.mod.client.blackpanther.BlackPantherRender.showsWearerHat(player)
					|| com.projecthero.mod.client.adamwarlock.AdamWarlockSuitLayer.showsWearerHat(player) // v0.18.2: his own (gold-tinted) hair
					|| com.projecthero.mod.client.arthur.ArthurFormRender.showsWearerHat(player) // v0.18.7: the Arthur uniform has no head
					|| com.projecthero.mod.client.antman.AntManRender.showsWearerHat(player)) { // v0.18.11: the Ant-Man helmet folded away
				// helmet v2: only if his own skin settings show the hat layer
				model.hat.visible = !(player instanceof net.minecraft.client.player.AbstractClientPlayer hp) || hp.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.HAT);
				projecthero$headCovered = false;
			}
			return;
		}
		// v0.17.7 round 2 (user: Cyborg at the player's normal size): a Cyborg player is drawn with one skin made of his own and
		// Cyborg's (CyborgSkins), second layer included -- it already leaves out his own hair / jacket over Cyborg's parts and the
		// overlay parts he switched off, so every overlay part whose base part shows is drawn (at vanilla's own size)
		if (player instanceof net.minecraft.client.player.AbstractClientPlayer acp && com.projecthero.mod.client.cyborg.CyborgSkins.active(acp)) {
			projecthero$headCovered = true;
			model.hat.visible = model.head.visible;
			model.jacket.visible = model.body.visible;
			model.leftSleeve.visible = model.leftArm.visible;
			model.rightSleeve.visible = model.rightArm.visible;
			model.leftPants.visible = model.leftLeg.visible;
			model.rightPants.visible = model.rightLeg.visible;
			return;
		}
		// v0.17.5: Sentry's suit keeps the wearer's hat / hair (each piece hides only its own parts); the bare Void Form and the
		// takeover's all-black body cover the head too
		if (com.projecthero.mod.client.sentry.SentrySuitLayer.hideOverlay(player, model)) {
			return;
		}
		// v0.17.3: Shazam's suit (the user's skin, cut out where his own skin shows) keeps the wearer's hat / hair; the rest of
		// the wearer's outer layer would poke through the suit's mostly-clear outer layer, so it goes
		if (com.projecthero.mod.client.shazam.ShazamSuitLayer.hidesSkinOverlay(player)) {
			if (com.projecthero.mod.client.shazam.ShazamSuitLayer.hidesHat(player)) {
				model.hat.visible = false; // v0.18.11: the hood is the head's second layer now
			}
			model.jacket.visible = false;
			model.leftSleeve.visible = false;
			model.rightSleeve.visible = false;
			model.leftPants.visible = false;
			model.rightPants.visible = false;
			return;
		}
		if (com.projecthero.mod.client.maxsteel.MaxSteelNano.skinShows(player)
				|| com.projecthero.mod.client.ironman.nano.NanoView.skinShows(player)) { // v0.18.11: the picture itself leaves out what is covered
			return;
		}
		// Same reasoning for the Symbiote's chest -> limbs -> head reveal: the real armour is stowed and
		// the black suit's bones are still hidden bone-by-bone while this runs, so suppressing the skin
		// overlay too made the wearer flash bare-skinned-and-unarmoured for the whole animation instead
		// of looking like the suit is spreading over their normal clothed body.
		if (com.projecthero.mod.client.symbiote.SymbioteReveal.isRevealing(player)) {
			// v0.18.12: the goo runs over the wearer's own outer skin layer, which goes part by part once it is all covered
			model.hat.visible &= !com.projecthero.mod.client.symbiote.suitup.SymbioteSuitUpView.covered(player, 0);
			model.jacket.visible &= !com.projecthero.mod.client.symbiote.suitup.SymbioteSuitUpView.covered(player, 1);
			model.rightSleeve.visible &= !com.projecthero.mod.client.symbiote.suitup.SymbioteSuitUpView.covered(player, 2);
			model.leftSleeve.visible &= !com.projecthero.mod.client.symbiote.suitup.SymbioteSuitUpView.covered(player, 3);
			model.rightPants.visible &= !com.projecthero.mod.client.symbiote.suitup.SymbioteSuitUpView.covered(player, 4);
			model.leftPants.visible &= !com.projecthero.mod.client.symbiote.suitup.SymbioteSuitUpView.covered(player, 5);
			return;
		}
		// v0.18.11: same for Moon Knight, until the wrapping has covered his head
		if (com.projecthero.mod.client.moonknight.MoonKnightReveal.skinShows(player)) {
			if (com.projecthero.mod.client.moonknight.MoonKnightReveal.bodyCovered(player)) { // Steven's mask comes long after his suit
				model.jacket.visible = false;
				model.leftSleeve.visible = false;
				model.rightSleeve.visible = false;
				model.leftPants.visible = false;
				model.rightPants.visible = false;
			}
			return;
		}
		// v0.14.11: and through the Flash Suit pouring out of / back into the ring
		if (com.projecthero.mod.client.flash.FlashSuitReveal.progress(player, 0.0f) < 1.0f) {
			return;
		}
		// v0.15.15: the Mark 5 suitcase build / fold and the Marks 2-7 C retract keep their pieces in the slots while the
		// texels come and go -- a region whose texels are all gone shows the skin's outer layer again (IronManSkinOverlay)
		if (player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof SuperheroArmorItem
				&& !com.projecthero.mod.rogue.RogueItems.wornIn(player, EquipmentSlot.HEAD) // v0.18.7: her head piece draws nothing; your own hair shows
				&& !helmetRetracted(player)
				&& !com.projecthero.mod.client.ironman.IronManSkinOverlay.bare(player, com.projecthero.mod.client.ironman.IronManSkinOverlay.HAT)) {
			model.hat.visible = false;
		}
		// v0.15.11, explicit user request: an open Iron Man faceplate only bares the FACE -- the rest of the helmet shell is
		// still on, so only the front face of the skin's hat layer shows (its top / sides / back used to poke through)
		if (player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof IronManArmorItem && IronManFaceplate.isOpen(player)
				&& !com.projecthero.mod.ironman.SuitCloak.hides(player) // v0.18.11: his whole hat layer shows with the armour cloaked
				&& !com.projecthero.mod.client.ironman.IronManFoldingHelmetClient.wears(player) // v0.18.11: nothing of it is left on the head
				&& !com.projecthero.mod.client.ironman.IronManPortableClient.active(player) // v0.16.7 (user): shut in a fold / deploy
				&& model.hat.visible) {
			com.projecthero.mod.client.render.FrontFaceOnlyPart.set(model.hat, true);
		}
		// v0.18.11: Classic Thor's painted helmet comes with the chestplate, so the head slot above is empty -- the wearer's hat layer
		// goes once it has formed. Infinity War and 2012 have no helmet: hair and hats stay
		if (com.projecthero.mod.client.thor.ThorSuitReveal.helmetCovers(player)) {
			model.hat.visible = false;
		}
		if (player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof SuperheroArmorItem) {
			if (!com.projecthero.mod.client.ironman.IronManSkinOverlay.bare(player, com.projecthero.mod.client.ironman.IronManSkinOverlay.JACKET)) {
				model.jacket.visible = false;
			}
			if (!com.projecthero.mod.client.ironman.IronManSkinOverlay.bare(player, com.projecthero.mod.client.ironman.IronManSkinOverlay.SLEEVES)) {
				model.leftSleeve.visible = false;
				model.rightSleeve.visible = false;
			}
		}
		if (player.getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof SuperheroArmorItem
				&& !com.projecthero.mod.client.ironman.IronManSkinOverlay.bare(player, com.projecthero.mod.client.ironman.IronManSkinOverlay.PANTS)) {
			model.leftPants.visible = false;
			model.rightPants.visible = false;
		}
	}

	/** v0.18.11: the pilot of a Hulkbuster V2 looks out of its folded-back helmet with a head of their own size, not the suit's. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$pilotHeadSize(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
			CallbackInfo ci) {
		float k = entity instanceof Player player ? com.projecthero.mod.client.ironman.IronManFoldingHelmetClient.headScale(player) : 1f;
		PlayerModel<?> model = (PlayerModel<?>) (Object) this;
		if (k != 1f || projecthero$pilotHead) { // only ever undoes its own scaling
			model.head.xScale = model.head.yScale = model.head.zScale = k;
			model.hat.xScale = model.hat.yScale = model.hat.zScale = k;
			if (k != 1f) { // v0.18.12: clear of the new body's collar
				model.head.y += com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterBody.headUp((Player) entity, ageInTicks - entity.tickCount);
				model.hat.y = model.head.y;
			}
			projecthero$pilotHead = k != 1f;
		}
	}

	/** v0.18.2: a Super Saiyan's model hair replaces the skin's hat layer. Declared second, so it runs after the rules above. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$saiyanHairHidesHat(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
			CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.saiyan.hair.SaiyanHairRenderer.hideHat(player, (PlayerModel<?>) (Object) this, projecthero$headCovered);
		}
	}

	/**
	 * True while an Iron Man helmet is worn but retracted by the H-key faceplate toggle
	 * ("changes 20"). The overlay suppression above exists because the fitted suit shell would
	 * otherwise show a translucent fringe of the skin's second layer through it -- but once
	 * {@link com.projecthero.mod.client.render.SuperheroArmorRenderer#setHelmetHidden} has taken the
	 * helmet away there is no shell left to clash with, and keeping the hat layer off would strip the
	 * wearer's hair, hat or glasses off the very face the toggle just exposed.
	 */
	private static boolean helmetRetracted(Player player) {
		if (com.projecthero.mod.client.ironman.IronManFoldingHelmetClient.wears(player)) { // v0.18.11: once its slices stand clear of the hair
			return com.projecthero.mod.client.ironman.IronManFoldingHelmetClient.hairFree(player);
		}
		if (player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof IronManArmorItem
				&& IronManFaceplate.isOpen(player)
				&& !com.projecthero.mod.client.ironman.IronManPortableClient.active(player)) { // v0.16.7 (user) Era II fold polish
			return true;
		}
		if (player.getItemBySlot(EquipmentSlot.HEAD).getItem()
				instanceof com.projecthero.mod.maxsteel.item.MaxSteelArmorItem
				&& com.projecthero.mod.maxsteel.MaxSteelFaceplate.isOpen(player)) {
			return true;
		}
		if (player.getItemBySlot(EquipmentSlot.HEAD).getItem()
				instanceof com.projecthero.mod.spider.item.SpiderManArmorItem
				&& com.projecthero.mod.client.spider.SpiderMaskAnim.coverage(player) <= 0.001f) {
			// v0.6.20: Spider-Man costume mask pulled off -- show the wearer's hair/face overlay. (v0.16.2: only once it is
			// all the way off -- the hair would poke through the part of the mask still on the head.)
			return true;
		}
		// v0.11.3: the Green Lantern suit has no helmet geometry at all (geo/green_lantern.geo.json's
		// armorHead bone is empty) -- unlike the other three cases above, this is not a toggle, it is
		// permanent for as long as the head slot holds a Green Lantern piece, so the wearer's own
		// hat/hair layer should always show through it.
		return player.getItemBySlot(EquipmentSlot.HEAD).getItem()
				instanceof com.projecthero.mod.greenlantern.item.GreenLanternArmorItem;
	}
}
