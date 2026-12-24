const C='src/client/java/com/projecthero/mod/client/',R=C+'ironman/IronManSentryRenderer.java',A=C+'render/SuperheroArmorRenderer.java';
const fs=require('fs');const t=fs.readFileSync(R,'utf8').replace(/\r\n/g,'\n');
const i=t.indexOf('	private static final java.util.regex.Pattern TEXTURE'),j=t.indexOf('	/** v0.18.11 Era III: the five suits');
module.exports=[
[R,t.slice(i,j),''],
[R,'pose, sentry.isInvisible() ? ghost(buffers) : buffers, packedLight','pose, buffers, packedLight'],
[R,'		IronManSentryClient.dark = !powered;\n','		IronManSentryClient.dark = !powered;\n		IronManSentryClient.ghost = sentry.isInvisible();\n'],
[R,'			IronManSentryClient.dark = false;\n','			IronManSentryClient.dark = false;\n			IronManSentryClient.ghost = false;\n'],
[C+'ironman/IronManSentryClient.java','	public static boolean dark','	/** v0.18.11 Mk XII Wraith: the parked, cloaked suit as its owner sees it -- see-through, a violet cast (SuperheroArmorRenderer). */\n	public static boolean ghost;\n	public static boolean dark'],
[C+'ironman/IronManHoloDecoyRenderer.java','	static final class Tinted','	private static final class Tinted'],
[A,'		return super.getRenderType(animatable, texture, bufferSource, partialTick);\n	}\n',`		if (com.projecthero.mod.client.ironman.IronManSentryClient.ghost) {
			return net.minecraft.client.renderer.RenderType.entityTranslucent(texture); // v0.18.11: a parked Wraith
		}
		return super.getRenderType(animatable, texture, bufferSource, partialTick);
	}

	@Override
	public software.bernie.geckolib.util.Color getRenderColor(SuperheroArmorItem animatable, float partialTick, int packedLight) {
		return com.projecthero.mod.client.ironman.IronManSentryClient.ghost ? software.bernie.geckolib.util.Color.ofRGBA(190, 170, 255, 95)
				: super.getRenderColor(animatable, partialTick, packedLight);
	}
`]];
