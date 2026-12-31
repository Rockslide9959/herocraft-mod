package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.armor.SuperheroArmorItem;
import com.projecthero.mod.ironman.item.IronManArmorItem;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * v0.14.21 round two: the Iron Man suits' emissive details -- eye slits, arc reactor, palm repulsors (Mark 1: its dim
 * reactor dot) -- glow in the dark. Re-renders the piece with {@code textures/armor/<mark>_glowmask.png}
 * (generated from each mark's own cyan texels by {@code scratchpad/gen_v01421_ironman_round2.js}) in the additive,
 * fullbright {@link RenderType#eyes} pass, the way spider / enderman eyes glow.
 *
 * <p>Deliberately <b>not</b> GeckoLib's {@code AutoGlowingGeoLayer}: that one cuts the glow texels out of the base
 * texture in GPU memory, and the same {@code mark_*.png} is also sampled by the first-person arm, the suit-up
 * {@code ArmorSweepReveal} copies and the item previews -- they would all get holes. This layer leaves the base alone.
 *
 * <p>Follows the self-assembly: a bone that has not snapped home yet does not glow -- its lights come on the moment it
 * locks into place ({@link IronManAssemblyClient#glowPass}); the eyes go dark while the faceplate is raised. Hidden bones (open faceplate, slot
 * visibility) stay hidden because the re-render goes through the same bone-visibility pass.
 */
public class IronManSuitGlowLayer extends GeoRenderLayer<SuperheroArmorItem> {
	public static final Set<String> MARKS = Set.of("mark_1", "mark_1_v2", "mark_2", "mark_iii", "mark_4", "mark_v", "mark_6", "mark_vii", "mark_8", "mark_9",
			"mark_11", "mark_12", "mark_14", "mark_15", "hulkbuster_2", "mark_16", "mark_17", "mark_18", "mark_19", "mark_20"); // v0.16.7: + Mk IX
	private static final Map<String, ResourceLocation> GLOWMASKS = new HashMap<>();
	/** v0.16.7 (user): marks whose eyes / reactor / palms glow orange (their flash passes stay orange, see render). */
	private static final Set<String> ORANGE_GLOW = Set.of(); // v0.17.7 (user): the Mk IX now glows its skin's own pink-red

	public IronManSuitGlowLayer(GeoRenderer<SuperheroArmorItem> renderer) {
		super(renderer);
	}

	/** {@code textures/armor/<set>_glowmask.png} for an Iron Man mark, else null. */
	public static @Nullable ResourceLocation glowmask(String setId) {
		if (!MARKS.contains(setId)) {
			return null;
		}
		return GLOWMASKS.computeIfAbsent(setId, s -> ProjectHeroMod.id("textures/armor/" + s + "_glowmask.png"));
	}

	/** Is the Gantry (or a case) still putting this piece on or taking it off? */
	public static boolean building(Entity wearer, @Nullable net.minecraft.world.entity.EquipmentSlot slot, String set, float partialTick) {
		return IronManSuitReveal.standFlow < 1f || !Float.isNaN(IronManGantryBuild.standMk5Frame) || IronManGantryBuild.standForm != null || wearer instanceof Player gp && slot != null
				&& (IronManGantryBuild.incomplete(gp, slot, set, partialTick) || IronManGantryBuild.mk5Incomplete(gp, slot, set, partialTick)
						|| IronManPortableClient.incomplete(gp, slot, set, partialTick)
						|| IronManGantryBuild.retracting(gp)); // v0.15.15: powered down while it retracts
	}

	@Override
	public void render(PoseStack poseStack, SuperheroArmorItem animatable, BakedGeoModel bakedModel,
			@Nullable RenderType renderType, MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
			float partialTick, int packedLight, int packedOverlay) {
		if (!(animatable instanceof IronManArmorItem item) || !(getRenderer() instanceof GeoArmorRenderer<?> armor)) {
			return;
		}
		ResourceLocation mask = glowmask(item.armorSetId());
		Entity wearer = armor.getCurrentEntity();
		if (mask == null || wearer == null) {
			return;
		}
		if (IronManSentryClient.dead && !(wearer instanceof Player)) { // (first: the stand that wears it is an invisible one)
			// v0.18.11 (user: "in their powered down ... state"): a fallen suit's own bright texels go dark too
			RenderType out = RenderType.armorCutoutNoCull(mask); // (as far forward as the armour itself)
			IronManAssemblyClient.glowPass = true;
			try {
				getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, out, bufferSource.getBuffer(out), partialTick, packedLight, OverlayTexture.NO_OVERLAY,
						0xFF1C242A);
			} finally {
				IronManAssemblyClient.glowPass = false;
			}
			return;
		}
		if (wearer.isInvisible() && (Minecraft.getInstance().player == null || wearer.isInvisibleTo(Minecraft.getInstance().player))) {
			return;
		}
		// v0.15.5: a piece the gantry is still building on / taking off, stays dark
		if (building(wearer, armor.getCurrentSlot(), item.armorSetId(), partialTick)) {
			return;
		}
		// v0.15.9: a powered-down Sentry Mode suit (no energy / no integrity) stands dark
		if ((IronManSentryClient.dark || IronManSentryClient.eyesOut && armor.getCurrentSlot() == net.minecraft.world.entity.EquipmentSlot.HEAD)
				&& !(wearer instanceof Player)) {
			return;
		}
		// v0.15.15: a damaged suit's lenses / reactor crack, dim and flicker, and torn plate edges glow orange-hot
		mask = IronManBattleDamage.glowmask(wearer, armor.getCurrentStack(), item, mask);
		if (mask == null) {
			return;
		}
		// v0.14.21 self-assembly: per bone, not per piece -- IronManAssemblyClient keeps a bone dark (skips it in this
		// pass) until it has snapped home, and the eyes off while the faceplate is raised. The arc reactor (chest done)
		// and the eyes (faceplate snapped / sealed) flash: extra additive passes.
		// v0.18.11: a plain eyes pass lies a hair behind the armour and is never seen (SymbioteFxTypes). Put right on the nanotech suits, whose own
		// reactor has to shine where their chest unit goes in; the older marks still wait for the user's word, it changes how they all look
		String set = item.armorSetId();
		RenderType glow = "mark_12".equals(set) || com.projecthero.mod.ironman.suit.EraFour.is(set) ? com.projecthero.mod.client.symbiote.SymbioteFxTypes.glow(mask) : RenderType.eyes(mask);
		int passes = 1;
		float lamp = wearer instanceof Player plated && com.projecthero.mod.ironman.extremis.Extremis.SUIT.equals(set) && armor.getCurrentSlot() != null
				? com.projecthero.mod.client.ironman.extremis.ExtremisSuitUp.lamp(plated, armor.getCurrentSlot()) : 1f; // v0.18.11: its lights come on once its plates are shut
		if (lamp <= 0f) {
			return;
		}
		if (wearer instanceof Player p && armor.getCurrentSlot() != null) {
			float flash = IronManAssemblyClient.flash(p, armor.getCurrentSlot(), partialTick);
			passes += flash > 0.66f ? 3 : flash > 0.33f ? 2 : flash > 0f ? 1 : 0;
		} else if (!(wearer instanceof Player) && IronManSentryClient.flash > 0.05f) {
			// v0.15.9: a Sentry Mode suit's eyes flash as it switches mode
			passes += IronManSentryClient.flash > 0.66f ? 3 : IronManSentryClient.flash > 0.33f ? 2 : 1;
		}
		IronManAssemblyClient.glowPass = true;
		// v0.16.1: an Iron Legion suit Ultron has hijacked glows Ultron red
		int tint = com.projecthero.mod.client.ultron.contagion.HijackedMarkRenderer.legion ? 0xFFFF2414 : 0xFF000000 | Math.round(lamp * 255) * 0x010101;
		tint = "mark_18".equals(item.armorSetId()) ? com.projecthero.mod.client.ironman.endosym.EndoTint.lights(wearer, tint) : EraFourWorldRenderer.lights(wearer, tint); // v0.18.11: red in a fight, Reactor Overdrive
		// v0.16.7 (user) Era II fold polish: the Mk IX's lights are ORANGE. The flash passes are additive, so stacking its
		// orange mask three more times saturated it to yellow-white -- its extra passes add red / a little green only.
		boolean living = "mark_18".equals(item.armorSetId());
		int flashTint = ORANGE_GLOW.contains(item.armorSetId()) && tint == 0xFFFFFFFF ? 0xFFFF5000 : tint;
		try {
			if (living) { // light added to its pale blue lamps stays pale: they are first painted over in their colour of the moment, so red is red
				RenderType solid = RenderType.armorCutoutNoCull(mask);
				getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, solid, bufferSource.getBuffer(solid), partialTick, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, tint);
				tint = com.projecthero.mod.client.ironman.endosym.EndoTint.mix(0xFF000000, tint, .6f);
			}
			for (int i = 0; i < passes; i++) {
				getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glow, bufferSource.getBuffer(glow),
						partialTick, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, i == 0 ? tint : flashTint);
			}
		} finally {
			IronManAssemblyClient.glowPass = false;
		}
	}
}
