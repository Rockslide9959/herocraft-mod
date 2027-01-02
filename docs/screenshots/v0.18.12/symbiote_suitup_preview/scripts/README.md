# Symbiote suit-up previews (nothing here is in the mod)
- `node make.js <1|2|3> film`, `node make.js 2 first` (first person), `node make.js <n> 1.2,2.4` (stills into TMP_OUT), `node join.js`, `node check.js`. `FILMS` = where the films go. Keep `scripts` five folders below the project root: `suit.js` reads the mod's geo and textures from there.
- `suit.js` the real suit (symbiote_host_lethal geo + tint mask, Classic colours) cut into 6528 half-pixel squares; `ideas.js` timing, goo height per square, poses, strands; `host.js` bones, goo, mouth; `draw.js` lights and rasteriser.
- To build one: goo = a height per square (top face plus side walls where the neighbour is lower), strands = GooMesh.tube. At most about 15,000 (Swallow) to 20,500 (From inside) flat faces while it plays; not measured in the game.
- Known difference: the finished suit's raised layer is solid here, in the game it is a hollow shell.
