const ed = require('./ed.js');
ed('src/main/java/com/projecthero/mod/ProjectHeroMod.java', [['			com.projecthero.mod.wolverine.Wolverine.clearTransient(handler.getPlayer());\n', '			com.projecthero.mod.wolverine.chamber.AdamantiumChamber.onDisconnect(handler.getPlayer()); // v0.18.2: the run stays saved on him\n			com.projecthero.mod.wolverine.Wolverine.clearTransient(handler.getPlayer());\n']]);
ed('src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json', [[/"values": \[\s*/, m => m + '"projecthero:adamantium_chamber",\n    ']]);
