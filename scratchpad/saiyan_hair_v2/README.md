# Saiyan hair v2 (v0.18.2): IN THE MOD

User: "create hair models but show me them first then Ill tell you whether or not to add them to the mod, for now just keep it the tail".
The user approved all eight on 2026-12-08; the renderer is `client/saiyan/hair/` now and the shipped models are copies of `models/`. Preview sheets: `docs/screenshots/v0.18.2/saiyan_looks/hair_preview/`.

| File | What it is |
|---|---|
| `HairLab.java` | Builds the models and the sheets: `java HairLab.java steve.png alex.png outDir [styles]`, run from this folder |
| `models/*.bin` | The eight models: ssj, ssj2, ssj3, ssj4, ssg, ssb, ui_sign, ui (Full Power uses ssj, SSB Kaioken ssb) |

After changing a model: run HairLab, copy `models/*.bin` to `src/main/resources/assets/projecthero/saiyan_hair/`.
