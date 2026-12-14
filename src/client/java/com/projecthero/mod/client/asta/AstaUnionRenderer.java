package com.projecthero.mod.client.asta;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.asta.Asta;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.animatable.GeoReplacedEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * v0.18.7 Devil Union: Asta drawn as his GeckoLib Devil Union body in place of the player ({@code AstaPlayerRenderMixin}): all black,
 * two horns, tattered wings, red eyes (glowmask). Clips: idle, walk, fly, attack (while the arm swings).
 */
public class AstaUnionRenderer extends GeoReplacedEntityRenderer<AbstractClientPlayer, AstaUnionRenderer.Animatable> {
	private static AstaUnionRenderer instance;

	public AstaUnionRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(), Animatable.INSTANCE);
		addRenderLayer(new AutoGlowingGeoLayer<>(this));
		// v0.18.7 rework: his drawn sword in the right hand, held out ahead of the fist when the arm hangs
		addRenderLayer(new software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer<>(this) {
			@Override
			protected net.minecraft.world.item.ItemStack getStackForBone(software.bernie.geckolib.cache.object.GeoBone bone, Animatable a) {
				return "right_arm".equals(bone.getName()) && getCurrentEntity() != null ? getCurrentEntity().getMainHandItem() : null;
			}

			@Override
			public void renderForBone(com.mojang.blaze3d.vertex.PoseStack pose, Animatable a, software.bernie.geckolib.cache.object.GeoBone bone,
					net.minecraft.client.renderer.RenderType type, net.minecraft.client.renderer.MultiBufferSource buffers, com.mojang.blaze3d.vertex.VertexConsumer vc,
					float partial, int light, int overlay) {
				net.minecraft.world.item.ItemStack stack = getStackForBone(bone, a);
				com.projecthero.mod.asta.AstaSword w = stack == null ? null : AstaPose.sword(stack);
				if (w == null) {
					return;
				}
				float size = w == com.projecthero.mod.asta.AstaSword.SLAYER ? 1.7f : 1.4f;
				pose.pushPose();
				software.bernie.geckolib.util.RenderUtil.translateToPivotPoint(pose, bone);
				pose.translate(FIST_X / 16f, -10.5f / 16f, 0f); // the fist
				// round 5: the blade set by direction (as in his other forms), not by wrist turns: out of the fist ahead of him and up
				AstaPose.drawSword(getCurrentEntity(), stack, w, new org.joml.Vector3f(UNION_BLADE), new org.joml.Vector3f(UNION_FACE), size, pose, buffers, light);
				pose.popPose();
			}
		});
	}

	/**
	 * Round 5: the Union sword in the arm bone's own space (GeckoLib: -Z ahead of him, +Y up the arm, +X out from his right side). The blade
	 * leaves the fist ahead and up, a little out; its flat faces half out, half forward, so it reads from the front and the side alike.
	 */
	static final org.joml.Vector3f UNION_BLADE = new org.joml.Vector3f(0.28f, 0.55f, -0.79f).normalize();
	static final org.joml.Vector3f UNION_FACE = new org.joml.Vector3f(0.75f, 0f, 0.66f).normalize();
	/** The fist across the arm from its pivot, in pixels (the arm's middle). */
	static final float FIST_X = 1f;

	public static void rebuild(EntityRendererProvider.Context ctx) {
		instance = new AstaUnionRenderer(ctx);
	}

	public static AstaUnionRenderer get() {
		return instance;
	}

	public static final class Animatable implements GeoReplacedEntity {
		public static final Animatable INSTANCE = new Animatable();
		private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.devil_union.idle");
		private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.devil_union.walk");
		private static final RawAnimation FLY = RawAnimation.begin().thenLoop("animation.devil_union.fly");
		private static final RawAnimation ATTACK = RawAnimation.begin().thenLoop("animation.devil_union.attack");
		private static final RawAnimation CHOP = RawAnimation.begin().thenLoop("animation.devil_union.chop");
		private static final RawAnimation RAISE = RawAnimation.begin().thenLoop("animation.devil_union.raise");
		private static final RawAnimation SPIN = RawAnimation.begin().thenLoop("animation.devil_union.spin");
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
		/** Entity id -> the clip start last played (a new move restarts its clip). Ids only. */
		private static final java.util.Map<Integer, Long> STARTED = new java.util.HashMap<>();

		private Animatable() {
		}

		@Override
		public EntityType<?> getReplacingEntityType() {
			return EntityType.PLAYER;
		}

		@Override
		public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
			controllers.add(new AnimationController<>(this, "main", 3, this::main));
		}

		private PlayState main(AnimationState<Animatable> state) {
			if (!(state.getData(DataTickets.ENTITY) instanceof Player p)) {
				return PlayState.STOP;
			}
			// v0.18.7 rework: each move's clip ({@code AstaAnim}) as the body's own cut
			com.projecthero.mod.asta.data.AstaState s = Asta.peek(p);
			if (s != null && s.anim != com.projecthero.mod.asta.AstaAnim.NONE
					&& p.level().getGameTime() - s.animAt < com.projecthero.mod.asta.AstaAnim.length(s.anim)) {
				RawAnimation clip = switch (s.anim) {
					case com.projecthero.mod.asta.AstaAnim.OVERHEAD, com.projecthero.mod.asta.AstaAnim.BIG_CHOP, com.projecthero.mod.asta.AstaAnim.PLUNGE -> CHOP;
					case com.projecthero.mod.asta.AstaAnim.RAISE, com.projecthero.mod.asta.AstaAnim.GUARD -> RAISE;
					case com.projecthero.mod.asta.AstaAnim.SPIN -> SPIN;
					default -> ATTACK;
				};
				Long seen = STARTED.put(p.getId(), s.animAt);
				if (seen == null || seen != s.animAt) {
					state.getController().forceAnimationReset();
				}
				if (STARTED.size() > 256) {
					STARTED.clear();
				}
				return state.setAndContinue(clip);
			}
			if (p.swinging) {
				return state.setAndContinue(ATTACK);
			}
			if (Asta.isFlying(p)) {
				return state.setAndContinue(FLY);
			}
			return state.setAndContinue(state.getLimbSwingAmount() > 0.05f ? WALK : IDLE);
		}

		@Override
		public AnimatableInstanceCache getAnimatableInstanceCache() {
			return cache;
		}
	}

	static final class Model extends GeoModel<Animatable> {
		private static final ResourceLocation GEO = ProjectHeroMod.id("geo/asta_devil_union.geo.json");
		private static final ResourceLocation ANIM = ProjectHeroMod.id("animations/asta_devil_union.animation.json");
		private static final ResourceLocation TEX = ProjectHeroMod.id("textures/entity/asta/asta_devil_union.png");

		@Override
		public ResourceLocation getModelResource(Animatable a) {
			return GEO;
		}

		@Override
		public ResourceLocation getTextureResource(Animatable a) {
			return TEX;
		}

		@Override
		public ResourceLocation getAnimationResource(Animatable a) {
			return ANIM;
		}

		@Override
		public void setCustomAnimations(Animatable a, long id, AnimationState<Animatable> state) {
			EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
			if (data == null) {
				return;
			}
			getBone("head").ifPresent(head -> {
				head.setRotX(data.headPitch() * Mth.DEG_TO_RAD);
				head.setRotY(Mth.clamp(data.netHeadYaw(), -70f, 70f) * Mth.DEG_TO_RAD);
			});
		}
	}
}
