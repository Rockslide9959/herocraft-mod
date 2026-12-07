// the red eyes drawn over the player's own face before the change (skin layout, 64x64)
const { encodePng } = require('./lib.js');
const px = Buffer.alloc(64 * 64 * 4);
for (const [x, c] of [[9, [255, 40, 30]], [10, [255, 120, 90]], [13, [255, 120, 90]], [14, [255, 40, 30]]]) px.set([...c, 255], (12 * 64 + x) * 4);
require('fs').writeFileSync('src/main/resources/assets/projecthero/textures/entity/saiyan/great_ape_eyes.png', encodePng(64, 64, px));
