# Saiyan hair v2 (v0.18.2): PREVIEW ONLY

User: "create hair models but show me them first then Ill tell you whether or not to add them to the mod, for now just keep it the tail".
Nothing here ships. Preview sheets: `docs/screenshots/v0.18.2/saiyan_looks/hair_preview/`.

| File | What it is |
|---|---|
| `HairLab.java` | Builds the models and the sheets: `java HairLab.java steve.png alex.png outDir [styles]`, run from this folder |
| `models/*.bin` | The eight models: ssj, ssj2, ssj3, ssj4, ssg, ssb, ui_sign, ui (Full Power uses ssj, SSB Kaioken ssb) |
| `SaiyanHairRenderer.java.txt` | Draws them on the head in game (wide and slim skins) |

See them in game without adding them: `node scratchpad/saiyan_aura_v2/harness.js install hair`, then `remove`.

## Adding them once the user says yes

1. Copy `SaiyanHairRenderer.java.txt` to `src/client/java/com/projecthero/mod/client/saiyan/hair/SaiyanHairRenderer.java`.
2. Copy `models/*.bin` to `src/main/resources/assets/projecthero/saiyan_hair/`.
3. In `client/saiyan/SaiyanLayer.render`, before the `SaiyanTailRenderer.render(` call:
   `SaiyanHairRenderer.render(pose, buffers, light, player, getParentModel(), partialTick, ageInTicks);`
4. Hide the skin's hat layer under the hair: add the `PlayerModelMixin` injection from `scratchpad/saiyan_hair_stash/README.md` step 3,
   calling `SaiyanHairRenderer.hideHat` instead.
5. Only some forms approved: leave the others out in `SaiyanHairRenderer.shows`.
6. Say it in the Guidebook (`projecthero.guide.saiyan.*`) and check it with helmets on and in the inventory screen.
