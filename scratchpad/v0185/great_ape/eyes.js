// the red eyes drawn over the player's own face before the change (skin layout, 64x64)
const { encodePng } = require('./lib.js');
const px = Buffer.alloc(64 * 64 * 4);
for (const [x, c] of [[9, [235, 10, 10]], [10, [255, 70, 45]], [13, [255, 70, 45]], [14, [235, 10, 10]]]) px.set([...c, 255], (12 * 64 + x) * 4);
require('fs').writeFileSync('src/main/resources/assets/projecthero/textures/entity/saiyan/great_ape_eyes.png', encodePng(64, 64, px));
