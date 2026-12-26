package com.projecthero.mod.client.shangchi;

/** v0.18.11 Shang-Chi: the comfort setting: no stark flashes, and a calmer camera, in the cutscenes of the Temple Master's fight. */
final class ShangComfort {
	private ShangComfort() {
	}

	/** The vanilla accessibility options say it: "Hide Lightning Flashes" on, or the distortion effects turned down. */
	static boolean calm() {
		net.minecraft.client.Options o = net.minecraft.client.Minecraft.getInstance().options;
		return o.hideLightningFlash().get() || o.screenEffectScale().get() < 0.5;
	}
}
