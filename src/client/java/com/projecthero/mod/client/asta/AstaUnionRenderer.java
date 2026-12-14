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
	}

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
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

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
