package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.dinocharge.zord.MegazordEntity;
import com.projecthero.mod.entity.GiantTracking;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;

/**
 * v0.18.8 fix ("Galactus is invisible the whole raid"): performance mods cull entities by distance at the head of
 * {@code EntityRenderDispatcher.shouldRender}, before the entity's own renderer is asked. Chloride (in the user's
 * modpack) does it by default: nothing more than 64 blocks away across or 32 blocks up or down is drawn. Galactus
 * always stands 80-160 blocks out and 100+ blocks tall, so he vanished in every stage and cutscene, however the raid
 * itself behaved. The Worldship and the other {@link GiantTracking.AlwaysTracked} giants went the same way.
 *
 * <p>This runs first (a low priority applies first, so its callback sits ahead of theirs) and answers for those giants
 * from their own renderer's {@code shouldRender} (which keeps its own rules), so no distance cull ever sees them.
 * Everything else is left to the other mods and vanilla.
 */
@Mixin(value = EntityRenderDispatcher.class, priority = 500)
public abstract class EntityRenderDispatcherGiantMixin {
	@Shadow
	public abstract <T extends Entity> EntityRenderer<? super T> getRenderer(T entity);

	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private <E extends Entity> void projecthero$giantsSkipDistanceCulls(E entity, Frustum frustum, double camX, double camY, double camZ,
			CallbackInfoReturnable<Boolean> cir) {
		if (entity instanceof GiantTracking.AlwaysTracked || entity instanceof MegazordEntity) { // v0.18.8: the 19.5-block Megazord too
			cir.setReturnValue(getRenderer(entity).shouldRender(entity, frustum, camX, camY, camZ));
		}
	}
}
