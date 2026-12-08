const ed = require('./ed.js'), F = 'src/client/java/com/projecthero/mod/client/';
ed(F + 'ProjectHeroModClient.java', [
[`						registrationHelper.register(new com.projecthero.mod.client.wolverine.WolverineLegFleshLayer(playerRenderer));
`, `						registrationHelper.register(new com.projecthero.mod.client.wolverine.WolverineLegFleshLayer(playerRenderer));
						registrationHelper.register(new com.projecthero.mod.client.wolverine.WolverineSkinLayer(playerRenderer)); // v0.18.2 wounds + metal
`],
[`		// Wolverine senses: the per-viewer orange hunter glow + the N-key sniff highlight.
`, `		com.projecthero.mod.client.wolverine.WolverineTrackClient.initialize(); // v0.18.2: Scent Track
		com.projecthero.mod.client.wolverine.chamber.ChamberClient.initialize(); // v0.18.2: the Adamantium Chamber

		// Wolverine senses: the per-viewer orange hunter glow + the N-key sniff highlight.
`],
[`		boolean down = ModKeyBindings.MAX_STEEL_TRANSFORM.isDown();
		// v0.17.1 (user: "make the detransform keybind N")`, `		boolean down = ModKeyBindings.MAX_STEEL_TRANSFORM.isDown();
		com.projecthero.mod.client.wolverine.WolverineNKey.tick(down); // v0.18.2: Wolverine's tap / hold
		// v0.17.1 (user: "make the detransform keybind N")`],
[/			\/\/ Wolverine: Utility 2 \(N\) sniffs[^\n]*\n[^;]*;\n/, `			// v0.18.2 (user): Wolverine -- tap N sniffs, hold N focuses, Shift+N tracks a scent
			com.projecthero.mod.client.wolverine.WolverineNKey.pressed();
`]]);
ed(F + 'mixin/PlayerRendererFleshHandMixin.java', [[`			return;
		}
		float alpha = WolverineFlesh.skinAlpha(player, 1.0f);
		if (alpha <= 0.01f || alpha >= 1.0f) {
			return;
		}`, `			return;
		}
		float alpha = WolverineFlesh.skinAlpha(player, 1.0f);
		if (alpha <= 0.01f || alpha >= 1.0f) {
			com.projecthero.mod.client.wolverine.WolverineSkinLayer.hand(pose, buffers, light, player, arm, sleeve); // v0.18.2
			return;
		}`]]);
ed(F + 'wolverine/WolverineClawsModel.java', [[`		return s.clawsOut || player`, `		return s.clawsOut || s.revamp.focusing() || player`]]);
