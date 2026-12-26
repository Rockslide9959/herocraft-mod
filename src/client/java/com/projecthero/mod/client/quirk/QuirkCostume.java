package com.projecthero.mod.client.quirk;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.quirk.Quirk;
import com.projecthero.mod.quirk.Quirks;
import com.projecthero.mod.quirk.item.QuirkSuits;

import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.16.7 (user: "getting the quirks shouldn't change your character model"): the Quirk hero suits drawn from WORN
 * suit pieces ({@link QuirkSuits}) -- holding a Quirk changes nothing. Each suit's look is its 64x64 costume skin
 * ({@code textures/entity/quirk/<quirk>_wide.png} or {@code _slim.png}, picked by the wearer's skin model; costume only,
 * transparent where the wearer's own skin shows), drawn OVER the wearer: the base layer a hair over the body
 * ({@link #BASE_INFLATE}), the outer layer at vanilla's overlay offsets. Each piece draws only its own parts:
 * <ul>
 *   <li>helmet: head + hat layer;</li>
 *   <li>chestplate: body + jacket, both arms + sleeves (and the first-person sleeve, {@link #renderArm});</li>
 *   <li>leggings: the legs + trousers above {@link #BOOT_ROW} (thighs, knees);</li>
 *   <li>boots: the legs + trousers from {@link #BOOT_ROW} down, and the soles.</li>
 * </ul>
 * The leg split is two masked copies of the skin built once per texture ({@link DynamicTexture}s). The wearer's own
 * outer layer is hidden only where a piece covers it ({@link #hideCoveredOverlay}); a helmet whose costume has an empty
 * hat region (u 32-63, v 0-15) keeps the wearer's own hat layer (hair). The vanilla armour model is never drawn for
 * these pieces ({@code QuirkSuitArmourMixin}).
 *
 * <p>The one exception to "a Quirk never changes your look" (user): holding <b>Dark Shadow</b> turns the head into a
 * bird's ({@link #DARK_SHADOW_HEAD}, head + hat only) for every viewer -- a mutation, so it stays while Erased -- and
 * it wins over any Quirk suit helmet.
 *
 * <p>A missing texture draws nothing (and hides nothing). Textures are cached and re-read on every resource reload.
 */
public final class QuirkCostume {
	/** The base layer's inflation (model pixels): a hair over the body, never bulky. */
	public static final float BASE_INFLATE = 0.02f;
	/** The first leg-side texel row (0 = top of the thigh, 11 = the ankle) drawn by the boots; above it, the leggings. */
	public static final int BOOT_ROW = 7;
	public static final ResourceLocation DARK_SHADOW_HEAD = ProjectHeroMod.id("textures/entity/quirk/dark_shadow_head.png");

	/** One costume texture: the id, its hat region has any pixel, and the leggings / boots masked copies. */
	private record Tex(ResourceLocation id, boolean hasHat, ResourceLocation legs, ResourceLocation boots) {
	}

	private static final Map<ResourceLocation, Optional<Tex>> CACHE = new HashMap<>();
	private static final List<ResourceLocation> DYNAMIC = new ArrayList<>();

	private static PlayerModel<LivingEntity> slimBase;
	private static PlayerModel<LivingEntity> wideBase;
	private static PlayerModel<LivingEntity> slimOver;
	private static PlayerModel<LivingEntity> wideOver;

	private QuirkCostume() {
	}

	public static void initialize() {
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public ResourceLocation getFabricId() {
				return ProjectHeroMod.id("quirk_costumes");
			}

			@Override
			public void onResourceManagerReload(ResourceManager manager) {
				CACHE.clear();
				for (ResourceLocation id : DYNAMIC) {
					Minecraft.getInstance().getTextureManager().release(id);
				}
				DYNAMIC.clear();
			}
		});
	}

	public static ResourceLocation textureId(Quirk q, boolean slim) {
		return ProjectHeroMod.id("textures/entity/quirk/" + q.id + (slim ? "_slim.png" : "_wide.png"));
	}

	private static @Nullable Tex tex(Quirk q, boolean slim) {
		return tex(textureId(q, slim));
	}

	private static @Nullable Tex tex(ResourceLocation id) {
		Optional<Tex> t = CACHE.get(id);
		if (t == null) {
			t = load(id);
			CACHE.put(id, t);
		}
		return t.orElse(null);
	}

	private static Optional<Tex> load(ResourceLocation id) {
		Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(id);
		if (res.isEmpty()) {
			return Optional.empty();
		}
		try (InputStream in = res.get().open(); NativeImage img = NativeImage.read(in)) {
			int s = img.getWidth() / 64;
			boolean hat = false;
			for (int y = 0; y < 16 * s && !hat; y++) {
				for (int x = 32 * s; x < 64 * s; x++) {
					if (((img.getPixelRGBA(x, y) >>> 24) & 0xFF) != 0) {
						hat = true;
						break;
					}
				}
			}
			ResourceLocation legs = masked(img, s, false);
			ResourceLocation boots = masked(img, s, true);
			return Optional.of(new Tex(id, hat, legs, boots));
		} catch (Exception e) {
			ProjectHeroMod.LOGGER.warn("Quirk costume {} unreadable: {}", id, e.toString());
			return Optional.empty();
		}
	}

	/** The four leg boxes of a skin (right leg, left leg, right trousers, left trousers): their unwrap origins. */
	private static final int[][] LEG_BOXES = { { 0, 16 }, { 16, 48 }, { 0, 32 }, { 0, 48 } };

	/**
	 * A copy of the skin with only the leggings' (upper legs + leg tops) or the boots' (lower legs + soles) texels of the
	 * four leg boxes; everything else transparent. A 4x12x4 box unwraps at (ox, oy): top face (ox+4, oy), bottom face
	 * (ox+8, oy), the four sides in the 16x12 strip at (ox, oy+4).
	 */
	private static ResourceLocation masked(NativeImage src, int s, boolean boots) {
		NativeImage out = new NativeImage(src.getWidth(), src.getHeight(), true);
		for (int[] b : LEG_BOXES) {
			int ox = b[0] * s, oy = b[1] * s;
			// top / bottom faces
			int fx = (boots ? b[0] + 8 : b[0] + 4) * s;
			copy(src, out, fx, oy, 4 * s, 4 * s);
			int from = boots ? BOOT_ROW : 0, to = boots ? 12 : BOOT_ROW;
			copy(src, out, ox, oy + (4 + from) * s, 16 * s, (to - from) * s);
		}
		ResourceLocation id = Minecraft.getInstance().getTextureManager().register("projecthero_quirk_suit_" + (boots ? "boots" : "legs"),
				new DynamicTexture(out));
		DYNAMIC.add(id);
		return id;
	}

	private static void copy(NativeImage src, NativeImage dst, int x0, int y0, int w, int h) {
		for (int y = y0; y < y0 + h; y++) {
			for (int x = x0; x < x0 + w; x++) {
				dst.setPixelRGBA(x, y, src.getPixelRGBA(x, y));
			}
		}
	}

	private static boolean slim(LivingEntity entity) {
		return entity instanceof AbstractClientPlayer acp && acp.getSkin().model() == PlayerSkin.Model.SLIM;
	}

	/** The bird head is drawn on this player (holds Dark Shadow: a mutation, so Erased or not). */
	public static boolean birdHead(LivingEntity entity) {
		return entity instanceof Player p && Quirks.holds(p, Quirk.DARK_SHADOW);
	}

	/** The worn suit piece's texture in this slot (null: no Quirk suit there, or no texture). */
	private static @Nullable Tex worn(LivingEntity entity, EquipmentSlot slot) {
		// v0.17.3: Undead's Suit is drawn the same way, from its own skin
		if (com.projecthero.mod.undead.item.UndeadSuitItem.wornIn(entity, slot)) {
			return tex(com.projecthero.mod.undead.item.UndeadSuitItem.texture(slim(entity)));
		}
		// v0.18.7: Rogue's suit (the PlanetMinecraft skin, no face or hair), gloves on or off
		if (com.projecthero.mod.rogue.RogueItems.wornIn(entity, slot)) {
			return tex(com.projecthero.mod.rogue.RogueItems.texture(slim(entity),
					entity instanceof Player p && com.projecthero.mod.rogue.Rogue.bare(p)));
		}
		// v0.18.2: Gambit's suit (v0.18.7: the user's PlanetMinecraft pick, https://www.planetminecraft.com/skin/gambit-mcu/, with no
		// head or bare skin so the wearer's own skin shows); its cowl, collar, cuffs and flowing skirt are GambitSuitLayer
		if (com.projecthero.mod.gambit.item.GambitSuitItem.wornIn(entity, slot)) {
			return tex(com.projecthero.mod.gambit.item.GambitSuitItem.texture(slim(entity)));
		}
		// v0.18.11: Shang-Chi's two outfits; the headband is a strip of cloth of its own (ShangHeadband), over the wearer's hair
		if (slot != EquipmentSlot.HEAD && com.projecthero.mod.shangchi.item.ShangOutfitItem.wornIn(entity, slot)) {
			return tex(com.projecthero.mod.shangchi.item.ShangOutfitItem.texture(
					com.projecthero.mod.shangchi.item.ShangOutfitItem.filmIn(entity, slot), slim(entity)));
		}
		// v0.17.4: Gyro's suit (the Spin), from its costume skin
		if (com.projecthero.mod.spin.GyroSuitItem.wornIn(entity, slot)) {
			return tex(com.projecthero.mod.spin.GyroSuitItem.texture(slim(entity)));
		}
		// v0.17.5: the Captain America Battle Suit -- the user's (held-back) NameMC skin when the build has it, else the original suit
		if (com.projecthero.mod.supersoldier.item.CapBattleSuitItem.wornIn(entity, slot)) {
			boolean slim = slim(entity);
			Tex borrowed = tex(com.projecthero.mod.supersoldier.item.CapBattleSuitItem.texture(slim));
			return borrowed != null ? borrowed : tex(com.projecthero.mod.supersoldier.item.CapBattleSuitItem.originalTexture(slim));
		}
		// v0.17.7: the Captain America suit (was a bulky GeckoLib model), skin-tight from its PlanetMinecraft skin
		if (com.projecthero.mod.supersoldier.item.SuperSoldierArmorItem.wornIn(entity, slot)) {
			return tex(com.projecthero.mod.supersoldier.item.SuperSoldierArmorItem.texture(slim(entity)));
		}
		// v0.18.2: the Saiyan outfits (Goku, Vegeta): clothes only, so the helmet draws nothing and the wearer's hair stays
		com.projecthero.mod.saiyan.item.SaiyanOutfitItem.Outfit outfit = com.projecthero.mod.saiyan.item.SaiyanOutfitItem.wornIn(entity, slot);
		if (outfit != null) {
			return tex(com.projecthero.mod.saiyan.item.SaiyanOutfitItem.texture(outfit, slim(entity)));
		}
		// v0.18.5: the Potara fusion suit (Vegito's), clothes only, over the fused skin and hair
		if (com.projecthero.mod.saiyan.potara.PotaraSuitItem.wornIn(entity, slot)) {
			return tex(com.projecthero.mod.saiyan.potara.PotaraSuitItem.texture(slim(entity)));
		}
		Quirk q = QuirkSuits.wornIn(entity, slot);
		return q == null ? null : tex(q, slim(entity));
	}

	/**
	 * From {@code PlayerModelMixin} (setupAnim TAIL): hide the wearer's own outer layer only on the parts a worn Quirk
	 * suit piece covers (and the hat under the Dark Shadow bird head).
	 */
	public static void hideCoveredOverlay(Player player, PlayerModel<?> model) {
		Tex head = worn(player, EquipmentSlot.HEAD);
		if (birdHead(player) || (head != null && head.hasHat())) {
			model.hat.visible = false;
		}
		if (worn(player, EquipmentSlot.CHEST) != null) {
			model.jacket.visible = false;
			model.leftSleeve.visible = false;
			model.rightSleeve.visible = false;
		}
		if (worn(player, EquipmentSlot.LEGS) != null || worn(player, EquipmentSlot.FEET) != null) {
			model.leftPants.visible = false;
			model.rightPants.visible = false;
		}
	}

	// ---------------------------------------------------------------- the models

	private static PlayerModel<LivingEntity> base(boolean slim) {
		if (slim) {
			if (slimBase == null) {
				slimBase = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(BASE_INFLATE), true), 64, 64).bakeRoot(), true);
			}
			return slimBase;
		}
		if (wideBase == null) {
			wideBase = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(BASE_INFLATE), false), 64, 64).bakeRoot(), false);
		}
		return wideBase;
	}

	private static PlayerModel<LivingEntity> over(boolean slim) {
		if (slim) {
			if (slimOver == null) {
				slimOver = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, true), 64, 64).bakeRoot(), true);
			}
			return slimOver;
		}
		if (wideOver == null) {
			wideOver = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot(), false);
		}
		return wideOver;
	}

	/** {@code m} posed like {@code parent}, with only the chosen parts (base or outer layer) visible. */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static PlayerModel<LivingEntity> posed(PlayerModel<LivingEntity> m, HumanoidModel<?> parent, boolean baseParts,
			boolean head, boolean body, boolean legs) {
		((HumanoidModel) parent).copyPropertiesTo(m);
		m.jacket.copyFrom(m.body);
		m.leftSleeve.copyFrom(m.leftArm);
		m.rightSleeve.copyFrom(m.rightArm);
		m.leftPants.copyFrom(m.leftLeg);
		m.rightPants.copyFrom(m.rightLeg);
		m.hat.copyFrom(m.head);
		boolean vHead = vis(parent.head, com.projecthero.mod.undead.data.UndeadState.HEAD);
		boolean vBody = vis(parent.body, com.projecthero.mod.undead.data.UndeadState.BODY);
		boolean vRA = vis(parent.rightArm, com.projecthero.mod.undead.data.UndeadState.RIGHT_ARM);
		boolean vLA = vis(parent.leftArm, com.projecthero.mod.undead.data.UndeadState.LEFT_ARM);
		vRA |= standSleeves;
		vLA |= standSleeves;
		boolean vRL = vis(parent.rightLeg, com.projecthero.mod.undead.data.UndeadState.RIGHT_LEG);
		boolean vLL = vis(parent.leftLeg, com.projecthero.mod.undead.data.UndeadState.LEFT_LEG);
		// v0.17.3: a chestplate sleeve torn off with its shoulder pad (UndeadArmour) is gone until the piece is repaired
		if (body) {
			vRA &= (undeadLostPads & com.projecthero.mod.undead.UndeadArmour.PAD_RIGHT) == 0;
			vLA &= (undeadLostPads & com.projecthero.mod.undead.UndeadArmour.PAD_LEFT) == 0;
		}
		head &= vHead;
		body &= vBody;
		legs &= vRL || vLL;
		m.head.visible = baseParts && head;
		m.body.visible = baseParts && body;
		m.rightArm.visible = baseParts && body && vRA;
		m.leftArm.visible = baseParts && body && vLA;
		m.rightLeg.visible = baseParts && legs && vRL;
		m.leftLeg.visible = baseParts && legs && vLL;
		m.hat.visible = !baseParts && head;
		m.jacket.visible = !baseParts && body;
		m.rightSleeve.visible = !baseParts && body && vRA;
		m.leftSleeve.visible = !baseParts && body && vLA;
		m.rightPants.visible = !baseParts && legs && vRL;
		m.leftPants.visible = !baseParts && legs && vLL;
		return m;
	}

	/**
	 * v0.17.3: for an Undead, which of his six parts may wear a suit piece (bit per UndeadState part; -1 = not an Undead, follow the
	 * parent model) and which shoulder pads his chestplate has lost. The same rule as worn armour (UndeadArmorPartsMixin): nothing on a
	 * part that is gone or regrowing, while a part with only its hand or foot cut keeps its piece (the parent model hides those for
	 * Undead's own cut drawing, so his own state is read instead).
	 */
	private static int undeadParts = -1, undeadLostPads = 0;
	/** v0.18.11: Shang-Chi's top on an armour stand: its sleeves show although the stand has no arms, as a vanilla chestplate's do. */
	private static boolean standSleeves;

	private static boolean vis(ModelPart parentPart, int undeadPart) {
		return undeadParts < 0 ? parentPart.visible : (undeadParts & (1 << undeadPart)) != 0;
	}

	/** Sets {@link #undeadParts} / {@link #undeadLostPads} for this wearer (cleared with {@link #endUndead}). */
	private static void beginUndead(LivingEntity entity) {
		undeadParts = -1;
		undeadLostPads = 0;
		if (entity instanceof Player p) {
			com.projecthero.mod.undead.data.UndeadState s = com.projecthero.mod.undead.Undead.peek(p);
			if (s != null && s.hasPower) {
				int mask = 0;
				for (int i = 0; i < com.projecthero.mod.undead.data.UndeadState.PARTS; i++) {
					if (!s.broken(i)) {
						mask |= 1 << i;
					}
				}
				undeadParts = mask;
			}
		}
		undeadLostPads = com.projecthero.mod.undead.UndeadArmour.wornLostPads(entity);
	}

	private static void endUndead() {
		undeadParts = -1;
		undeadLostPads = 0;
	}

	private static void draw(PoseStack pose, MultiBufferSource buffers, int light, int overlay, HumanoidModel<?> parent, boolean slim,
			ResourceLocation texture, boolean head, boolean body, boolean legs) {
		RenderType type = RenderType.entityTranslucent(texture);
		posed(base(slim), parent, true, head, body, legs).renderToBuffer(pose, buffers.getBuffer(type), light, overlay, 0xFFFFFFFF);
		com.projecthero.mod.client.shangchi.RingFit.note(texture, base(slim)); // v0.18.11
		posed(over(slim), parent, false, head, body, legs).renderToBuffer(pose, buffers.getBuffer(type), light, overlay, 0xFFFFFFFF);
		com.projecthero.mod.client.shangchi.RingFit.note(texture, over(slim));
	}

	// ---------------------------------------------------------------- drawing

	/** The leggings' texels: to the knee and boots from there, but Shang-Chi's film trousers have no boots to them and reach the ankle. */
	private static ResourceLocation leggings(LivingEntity entity, Tex legs, @Nullable Tex feet) {
		return feet == null && com.projecthero.mod.shangchi.item.ShangOutfitItem.filmIn(entity, EquipmentSlot.LEGS) ? legs.id() : legs.legs();
	}

	/** Third person (every viewer; players, armour stands, mannequins, any humanoid): the worn suit pieces + the bird head. */
	public static void render(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, HumanoidModel<?> parent) {
		if (entity instanceof Player && entity.isInvisible()) {
			return;
		}
		boolean bird = birdHead(entity);
		if (!bird && !QuirkSuits.anyWorn(entity) && !com.projecthero.mod.undead.item.UndeadSuitItem.anyWorn(entity)
				&& !com.projecthero.mod.spin.GyroSuitItem.anyWorn(entity)
				&& !com.projecthero.mod.gambit.item.GambitSuitItem.anyWorn(entity)
				&& !com.projecthero.mod.shangchi.item.ShangOutfitItem.anyWorn(entity) // v0.18.11
				&& !com.projecthero.mod.rogue.RogueItems.anyWorn(entity) // v0.18.7
				&& !com.projecthero.mod.supersoldier.item.CapBattleSuitItem.anyWorn(entity)
				&& !com.projecthero.mod.supersoldier.item.SuperSoldierArmorItem.anyWorn(entity)
				&& !com.projecthero.mod.saiyan.item.SaiyanOutfitItem.anyWorn(entity)
				&& !com.projecthero.mod.saiyan.potara.PotaraSuitItem.anyWorn(entity)) {
			return;
		}
		beginUndead(entity);
		try {
			renderPieces(pose, buffers, light, entity, parent, bird);
		} finally {
			endUndead();
		}
	}

	private static void renderPieces(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, HumanoidModel<?> parent, boolean bird) {
		boolean slim = slim(entity);
		int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0f);
		Tex head = worn(entity, EquipmentSlot.HEAD);
		Tex chest = worn(entity, EquipmentSlot.CHEST);
		Tex legs = worn(entity, EquipmentSlot.LEGS);
		Tex feet = worn(entity, EquipmentSlot.FEET);
		if (bird) {
			draw(pose, buffers, light, overlay, parent, slim, DARK_SHADOW_HEAD, true, false, false);
		} else if (head != null) {
			draw(pose, buffers, light, overlay, parent, slim, head.id(), true, false, false);
		} else if (com.projecthero.mod.shangchi.item.ShangOutfitItem.wornIn(entity, EquipmentSlot.HEAD)) {
			com.projecthero.mod.client.shangchi.ShangHeadband.render(pose, buffers, light, overlay, entity, parent.head);
		}
		if (chest != null && !com.projecthero.mod.client.saiyan.SaiyanSsj4Fur.hidesChest(entity)) { // v0.18.5 SSJ4 fur: no chest piece over the fur
			standSleeves = entity instanceof net.minecraft.world.entity.decoration.ArmorStand
					&& com.projecthero.mod.shangchi.item.ShangOutfitItem.wornIn(entity, EquipmentSlot.CHEST);
			draw(pose, buffers, light, overlay, parent, slim, chest.id(), false, true, false);
			standSleeves = false;
		}
		if (legs != null) {
			draw(pose, buffers, light, overlay, parent, slim, leggings(entity, legs, feet), false, false, true);
		}
		if (feet != null) {
			draw(pose, buffers, light, overlay, parent, slim, feet.boots(), false, false, true);
		}
		if (entity instanceof AbstractClientPlayer p) { // v0.18.11
			com.projecthero.mod.client.shangchi.ShangBareSkin.arms(pose, buffers, light, overlay, p, parent.rightArm, parent.leftArm);
			com.projecthero.mod.client.shangchi.ShangBareSkin.ankles(pose, buffers, light, overlay, p, parent.rightLeg, parent.leftLeg);
		}
	}

	/**
	 * v0.16.7: only the legs (worn leggings / boots) on {@code parent}'s posed legs -- the Engine Quirk's first-person legs
	 * ({@code EngineFirstPersonLegs}).
	 */
	public static void renderLegs(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, HumanoidModel<?> parent) {
		beginUndead(entity);
		try {
			renderLegPieces(pose, buffers, light, entity, parent);
		} finally {
			endUndead();
		}
	}

	private static void renderLegPieces(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, HumanoidModel<?> parent) {
		boolean slim = slim(entity);
		Tex legs = worn(entity, EquipmentSlot.LEGS);
		Tex feet = worn(entity, EquipmentSlot.FEET);
		if (legs != null) {
			draw(pose, buffers, light, OverlayTexture.NO_OVERLAY, parent, slim, leggings(entity, legs, feet), false, false, true);
		}
		if (feet != null) {
			draw(pose, buffers, light, OverlayTexture.NO_OVERLAY, parent, slim, feet.boots(), false, false, true);
		}
		if (entity instanceof AbstractClientPlayer p) { // v0.18.11
			com.projecthero.mod.client.shangchi.ShangBareSkin.ankles(pose, buffers, light, OverlayTexture.NO_OVERLAY, p, parent.rightLeg, parent.leftLeg);
		}
	}

	/** First person: the worn chestplate's sleeve over the bare arm vanilla just drew. */
	public static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, boolean right) {
		Tex chest = worn(player, EquipmentSlot.CHEST);
		if (chest == null || com.projecthero.mod.client.saiyan.SaiyanSsj4Fur.hidesChest(player)) { // v0.18.5 SSJ4 fur
			return;
		}
		// v0.17.3: not on a torn-off shoulder pad's arm, nor on an arm Undead hasn't got
		int lost = com.projecthero.mod.undead.UndeadArmour.wornLostPads(player);
		if ((lost & (right ? com.projecthero.mod.undead.UndeadArmour.PAD_RIGHT : com.projecthero.mod.undead.UndeadArmour.PAD_LEFT)) != 0) {
			return;
		}
		com.projecthero.mod.undead.data.UndeadState s = com.projecthero.mod.undead.Undead.peek(player);
		if (s != null && s.hasPower && s.broken(right ? com.projecthero.mod.undead.data.UndeadState.RIGHT_ARM : com.projecthero.mod.undead.data.UndeadState.LEFT_ARM)) {
			return;
		}
		boolean slim = slim(player);
		ModelPart a = right ? base(slim).rightArm : base(slim).leftArm;
		ModelPart sleeve = right ? over(slim).rightSleeve : over(slim).leftSleeve;
		a.copyFrom(arm);
		sleeve.copyFrom(arm);
		a.visible = true;
		sleeve.visible = true;
		a.render(pose, buffers.getBuffer(RenderType.entityTranslucent(chest.id())), light, OverlayTexture.NO_OVERLAY);
		sleeve.render(pose, buffers.getBuffer(RenderType.entityTranslucent(chest.id())), light, OverlayTexture.NO_OVERLAY);
		com.projecthero.mod.client.shangchi.RingFit.note(chest.id(), a, right); // v0.18.11
		com.projecthero.mod.client.shangchi.RingFit.note(chest.id(), sleeve, right);
		com.projecthero.mod.client.shangchi.ShangBareSkin.arms(pose, buffers, light, OverlayTexture.NO_OVERLAY, player, right ? arm : null, right ? null : arm); // v0.18.11
	}
}
