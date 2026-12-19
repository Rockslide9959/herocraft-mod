package com.projecthero.mod.client.asta;

import com.projecthero.mod.asta.AstaScenes;
import com.projecthero.mod.cinematic.CinematicScript;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.cinematic.CinematicFx;

/**
 * v0.18.8 the client half of Asta's two cutscenes ({@link AstaScenes}): the sky darkens as the grimoire turns black (the awakening) and
 * burns a dark red as he and the Devil become one (Devil Union). Everything else is the server's particles, sounds and the form's own model.
 */
public final class AstaSceneFx {
	private AstaSceneFx() {
	}

	public static void initialize() {
		CinematicClient.register(AstaScenes.AWAKEN.id, new CinematicFx() {
			@Override
			public float[] sky(CinematicClient.Playing s, float t) {
				float k = CinematicScript.ramp(t, 10f, AstaScenes.AWAKEN_WING) * (1f - 0.4f * CinematicScript.ramp(t, AstaScenes.AWAKEN_WING + 10f, AstaScenes.AWAKEN_TICKS));
				return new float[] { 0.06f, 0.05f, 0.08f, 0.85f * k };
			}
		});
		CinematicClient.register(AstaScenes.UNION.id, new CinematicFx() {
			@Override
			public float[] sky(CinematicClient.Playing s, float t) {
				float dark = CinematicScript.ramp(t, 0f, 40f);
				float red = CinematicScript.ramp(t, AstaScenes.UNION_MERGE, AstaScenes.UNION_FORM);
				return new float[] { 0.08f + 0.35f * red, 0.03f, 0.05f, 0.8f * dark };
			}
		});
	}
}
