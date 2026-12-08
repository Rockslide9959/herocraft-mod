const ed = require('./ed.js'), C = 'src/client/java/com/projecthero/mod/client/';
ed('src/main/java/com/projecthero/mod/wolverine/chamber/AdamantiumChamber.java', [['		Wolverine.setClaws(player, true);\n', '		float health = player.getHealth();\n		Wolverine.setClaws(player, true);\n		player.setHealth(health); // he has paid enough: these claws come out for free\n']]);
ed(C + 'wolverine/chamber/ChamberScreen.java', [['width / 2, height - 40, 0xFFE8F2F6', 'width / 2, height - 78, 0xFFE8F2F6']]);
ed(C + 'wolverine/chamber/ChamberClient.java', [
	['		ClientTickEvents.END_CLIENT_TICK.register(ChamberClient::tick);\n', '		ClientTickEvents.END_CLIENT_TICK.register(ChamberClient::tick);\n		net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.BLOCK_OUTLINE.register((ctx, outline) -> !active());\n'],
	['		if (after > 0 && --after == 0) {\n', `		if (mc.level != null) {
			for (net.minecraft.world.entity.player.Player p : mc.level.players()) {
				if (com.projecthero.mod.wolverine.Wolverine.inChamber(p)) { // the needles hold him square to the glass
					p.yBodyRot = p.yBodyRotO = p.yHeadRot = p.yHeadRotO = p.getYRot();
				}
			}
		}
		if (after > 0 && --after == 0) {
`]]);
ed('scratchpad/wolverine_v0182/script.java.txt', [
	['			at(t + 28, () -> {\n				orbitYaw = null;', '			at(t + 27, () -> server(mc, srv -> me(srv).serverLevel().getGameRules().getRule(GameRules.RULE_DO_IMMEDIATE_RESPAWN).set(win, srv)));\n			at(t + 28, () -> {\n				orbitYaw = null;'],
	['win ? 800 : 420', 'win ? 800 : 300'], ['win ? 836 : 456', 'win ? 836 : 336'], ['win ? 850 : 470', 'win ? 850 : 350']]);
