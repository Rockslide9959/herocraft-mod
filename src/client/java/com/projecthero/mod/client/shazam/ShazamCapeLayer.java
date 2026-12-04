package com.projecthero.mod.client.shazam;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.render.FlowingCapeLayer;
import com.projecthero.mod.shazam.Shazam;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.client.model.geom.ModelPart;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Quaternionf;

/**
 * v0.17.3 Shazam: the short white cape with a gold hem, on the shared {@link FlowingCapeLayer} (the Superman cape's cloth): it hangs
 * to the belt ({@link #unfurl}) and streams out behind him in flight. Shown only while transformed. Its look follows the cape painted
 * on the user's chosen skin (off-white, a lavender-grey shadow down the middle, gold hem), which was taken off the suit
 * ({@code scratchpad/shazam/make_shazam_suit.js}) so this model is the only cape.
 */
public class ShazamCapeLayer extends FlowingCapeLayer {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/shazam/shazam_cape.png");
	/**
	 * The short cape: this much of the full cloth's length (1.25 blocks). v0.17.7 (user: "make shazams cape as long as his torso"):
	 * from the collar just above the shoulders to the bottom of the torso (12 px + the 0.035 lift), down to the belt line.
	 */
	private static final float SHORT = 0.63f;

	public ShazamCapeLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	protected boolean wearsCape(AbstractClientPlayer player) {
		return Shazam.transformed(player);
	}

	@Override
	protected ResourceLocation texture(AbstractClientPlayer player) {
		return TEXTURE;
	}

	@Override
	protected boolean isFlying(AbstractClientPlayer player) {
		return Shazam.isFlying(player) || Shazam.eternityAge(player) >= 0;
	}

	/**
	 * v0.17.7 animation pass: the cape rides on his posed torso. Every move clip turns the body (the hook, the cross), leans it from the
	 * hips (slam, blitz, hurl, the ultimate) or drops it into a crouch, and the cape used to stay put at the model root: the torso
	 * swung through it, or it floated above the shoulders. Only the part of the pose that differs from vanilla's own is applied
	 * (the shared cape already handles vanilla's crouch), turned about the neck, where the collar hangs.
	 */
	@Override
	protected float followBody(AbstractClientPlayer player, PoseStack pose) {
		PlayerModel<AbstractClientPlayer> m = getParentModel();
		ModelPart b = m.body;
		float dx = b.xRot - (m.crouching ? 0.5f : 0f);
		float dy = b.y - (m.crouching ? 3.2f : 0f);
		if (Math.abs(dx) < 1.0e-4f && Math.abs(dy) < 1.0e-4f && Math.abs(b.z) < 1.0e-4f && Math.abs(b.yRot) < 1.0e-4f && Math.abs(b.zRot) < 1.0e-4f) {
			return 0f;
		}
		pose.translate(0f, dy / 16f, b.z / 16f);
		pose.mulPose(new Quaternionf().rotationZYX(b.zRot, b.yRot, dx));
		return dx * Mth.RAD_TO_DEG;
	}

	@Override
	protected float unfurl(AbstractClientPlayer player, float partialTick) {
		return SHORT;
	}
}
